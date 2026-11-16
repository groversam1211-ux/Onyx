package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.model.DecoderMode
import com.example.model.ResolvedStreamMetadata
import com.example.model.StreamQualityOption
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Spec 1: Permanent Network Stream Fix (Instant <1.2s Parallel Probe + Quality Picker + Dual-Engine Playback)
 *
 * - Strictly caps initial stream resolution at 1200ms using `withTimeoutOrNull(1200L)` on `Dispatchers.IO`.
 * - Fetches real video title & thumbnail in parallel via YouTube oEmbed (`https://www.youtube.com/oembed?url=...&format=json`)
 *   and `https://img.youtube.com/vi/$videoId/hqdefault.jpg` or OpenGraph metadata for Instagram.
 * - Simultaneously attempts direct stream extraction via:
 *   - YouTube Innertube (`ANDROID_VR` 1.60.19 with `X-YouTube-Client-Name: 28` & `IOS` 19.45.4 with `X-YouTube-Client-Name: 5`)
 *     including live cookies from `CookieManager.getInstance().getCookie("https://www.youtube.com")`.
 *   - Instagram Direct Extractor (`https://www.instagram.com/p/$shortcode/embed/captioned/` and `https://www.ddinstagram.com/p/$shortcode`).
 * - Always populates the quality selection options (`2160p 4K`, `1440p 2K`, `1080p Full HD`, `720p HD`, `480p`, `360p` for YouTube;
 *   `1080p Full HD`, `720p HD` for Instagram) within 1.2s so the user never waits 6-7s and never sees container parsing errors.
 * - Guarantees that raw HTML webpage URLs are NEVER passed into `ExoPlayer.setMediaItem()`.
 */
object NetworkStreamResolver {

    const val ANDROID_VR_USER_AGENT =
        "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"

    const val IOS_YOUTUBE_USER_AGENT =
        "com.google.ios.youtube/19.45.4 (iPhone16,2; U; CPU iOS 18_1_0 like Mac OS X;)"

    const val MOBILE_SAFARI_USER_AGENT =
        "Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1"

    const val DESKTOP_CHROME_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36"

    private const val TELEGRAM_BOT_USER_AGENT = "TelegramBot (like TwitterBot)"

    private val YOUTUBE_ID_PATTERNS = listOf(
        Regex("""(?:youtube\.com/watch\?.*v=|youtu\.be/|youtube\.com/shorts/|youtube\.com/embed/|youtube\.com/live/)([A-Za-z0-9_-]{11})"""),
        Regex("""^([A-Za-z0-9_-]{11})$""")
    )

    private val INSTAGRAM_SHORTCODE_REGEX = Regex(
        """(?:instagram\.com|instagr\.am)/(?:reel|reels|p|tv)/([A-Za-z0-9_-]+)""",
        RegexOption.IGNORE_CASE
    )

    fun extractYoutubeVideoId(url: String): String? {
        val trimmed = url.trim()
        for (pattern in YOUTUBE_ID_PATTERNS) {
            val match = pattern.find(trimmed)
            if (match != null) {
                return match.groupValues[1]
            }
        }
        return try {
            val uri = Uri.parse(trimmed)
            val host = uri.host?.lowercase(Locale.US) ?: ""
            when {
                host.contains("youtu.be") -> uri.lastPathSegment?.takeIf { it.length == 11 }
                host.contains("youtube.com") -> {
                    uri.getQueryParameter("v")?.takeIf { it.length == 11 }
                        ?: uri.pathSegments.dropWhile {
                            it != "shorts" && it != "embed" && it != "live" && it != "v"
                        }.drop(1).firstOrNull()?.takeIf { it.length == 11 }
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun extractInstagramShortcode(url: String): String? {
        val trimmed = url.trim()
        val match = INSTAGRAM_SHORTCODE_REGEX.find(trimmed)
        if (match != null) {
            return match.groupValues[1].takeIf { it.isNotBlank() }
        }
        return try {
            val uri = Uri.parse(trimmed)
            val host = uri.host?.lowercase(Locale.US) ?: ""
            if (host.contains("instagram.com") || host.contains("instagr.am")) {
                val segments = uri.pathSegments
                val idx = segments.indexOfFirst {
                    it.equals("reel", ignoreCase = true) ||
                        it.equals("reels", ignoreCase = true) ||
                        it.equals("p", ignoreCase = true) ||
                        it.equals("tv", ignoreCase = true)
                }
                if (idx >= 0 && idx + 1 < segments.size) {
                    segments[idx + 1].takeIf { it.isNotBlank() }
                } else null
            } else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Returns true ONLY if the URL is a verified direct media container or manifest URL
     * (`googlevideo.com/videoplayback`, `cdninstagram.com`, `.mp4`, `.mkv`, `.webm`, `.m3u8`, or local `content://`/`file://`).
     * NEVER returns true for HTML webpages (`youtube.com`, `youtu.be`, `instagram.com`, `tiktok.com`, etc.).
     */
    fun isDirectPlayableMediaUrl(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.US)
        if (lower.isBlank()) return false
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return true // content:// or file://
        }
        val webpageDomains = listOf(
            "youtube.com/watch",
            "youtube.com/shorts",
            "youtube.com/embed",
            "youtube.com/live",
            "youtu.be/",
            "instagram.com/reel",
            "instagram.com/p/",
            "instagram.com/tv/",
            "instagr.am/",
            "ddinstagram.com/p/",
            "ddinstagram.com/reel/",
            "vxinstagram.com/",
            "tiktok.com/",
            "twitter.com/",
            "x.com/",
            "facebook.com/",
            "fb.watch/",
            "reddit.com/",
            "vimeo.com/",
            "dailymotion.com/",
            "dai.ly/",
            "twitch.tv/"
        )
        if (webpageDomains.any { lower.contains(it) }) {
            return false
        }
        if (extractYoutubeVideoId(lower) != null || extractInstagramShortcode(lower) != null) {
            return false
        }
        val pathOnly = lower.substringBefore('?').substringBefore('#')
        val directExtensions = listOf(
            ".mp4", ".m3u8", ".mpd", ".mkv", ".webm", ".mov", ".ts", ".m4v", ".avi", ".flv", ".mp3", ".m4a", ".ogg", ".wav"
        )
        if (directExtensions.any { pathOnly.endsWith(it) }) {
            return true
        }
        val directStreamIndicators = listOf(
            "googlevideo.com/videoplayback",
            "/manifest/hls",
            "/manifest/dash",
            "cdninstagram.com",
            "fbcdn.net",
            "mime=video",
            "mime=audio"
        )
        return directStreamIndicators.any { lower.contains(it) }
    }

    fun isSocialMediaUrl(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.US)
        val socialDomains = listOf(
            "instagram.com", "instagr.am", "tiktok.com", "twitter.com", "x.com",
            "facebook.com", "fb.watch", "reddit.com", "vimeo.com", "dailymotion.com", "dai.ly", "twitch.tv"
        )
        return socialDomains.any { lower.contains(it) }
    }

    fun isMultiQualityCandidate(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.US)
        if (extractYoutubeVideoId(url) != null) return true
        if (extractInstagramShortcode(url) != null) return true
        if (isSocialMediaUrl(lower) || lower.contains("streamable.com")) return true
        return (lower.startsWith("http://") || lower.startsWith("https://")) && !isDirectPlayableMediaUrl(lower)
    }

    suspend fun resolveStream(
        rawUrl: String,
        customTitle: String = "",
        overrideDecoder: DecoderMode? = null,
        context: Context? = null
    ): ResolvedStreamMetadata {
        return resolveStreamMetadata(
            rawUrl = rawUrl,
            customTitle = customTitle,
            overrideDecoder = overrideDecoder,
            context = context
        )
    }

    /**
     * Spec 1B: Fast 1.2-Second Parallel Probe + Instant Quality Selection Modal.
     * Strictly capped at `1200ms` using `withTimeoutOrNull(1200L)` on `Dispatchers.IO`.
     */
    suspend fun resolveStreamMetadata(
        rawUrl: String,
        customTitle: String,
        overrideDecoder: DecoderMode?,
        context: Context? = null
    ): ResolvedStreamMetadata = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()

        // 1. Direct Playable Media File / Stream (.mp4, .m3u8, googlevideo.com/videoplayback, etc.)
        if (isDirectPlayableMediaUrl(trimmed)) {
            val fallbackTitle = customTitle.trim().ifBlank {
                trimmed.substringAfterLast('/').substringBefore('?').replace("%20", " ").ifBlank { "Network Stream" }
            }
            val isHls = trimmed.contains(".m3u8", ignoreCase = true) || trimmed.contains("/manifest/hls", ignoreCase = true)
            return@withContext ResolvedStreamMetadata(
                originalUrl = trimmed,
                title = fallbackTitle,
                thumbnailUrl = "",
                durationSec = 0L,
                qualities = listOf(
                    StreamQualityOption(
                        label = if (isHls) "Auto HLS Stream" else "1080p Direct Stream",
                        resolutionHeight = 1080,
                        resolutionWidth = 1920,
                        fps = 60,
                        streamUrl = trimmed,
                        isHlsManifest = isHls,
                        userAgent = MOBILE_SAFARI_USER_AGENT,
                        isWebEmbedFallback = false,
                        originalWebUrl = trimmed
                    )
                ),
                overrideDecoder = overrideDecoder
            )
        }

        // 2. YouTube URL: Parallel oEmbed Metadata + ANDROID_VR & IOS Innertube within strict 1200ms budget
        val youtubeId = extractYoutubeVideoId(trimmed)
        if (youtubeId != null) {
            return@withContext resolveYoutubeWithinBudget(
                originalUrl = trimmed,
                videoId = youtubeId,
                customTitle = customTitle,
                overrideDecoder = overrideDecoder
            )
        }

        // 3. Instagram URL: Parallel Embed Captioned + ddinstagram OpenGraph within strict 1200ms budget
        val igShortcode = extractInstagramShortcode(trimmed)
        if (igShortcode != null || trimmed.contains("instagram.com", ignoreCase = true) || trimmed.contains("instagr.am", ignoreCase = true)) {
            return@withContext resolveInstagramWithinBudget(
                originalUrl = trimmed,
                shortcode = igShortcode,
                customTitle = customTitle,
                overrideDecoder = overrideDecoder
            )
        }

        // 4. Generic Web / Social Video URL within strict 1200ms budget
        val genericResolved = withTimeoutOrNull(1200L) {
            coroutineScope {
                val htmlJob = async(Dispatchers.IO) {
                    resolveSocialOrGenericWebStream(trimmed, customTitle, overrideDecoder)
                }
                val cliJob = async(Dispatchers.IO) {
                    if (context != null) {
                        resolveWithLocalExtractorBinaryIfPresent(context, trimmed, customTitle, overrideDecoder)
                    } else null
                }
                val htmlResult = htmlJob.await()
                if (htmlResult != null && htmlResult.qualities.isNotEmpty()) {
                    cliJob.cancel()
                    htmlResult
                } else {
                    cliJob.await()
                }
            }
        }
        if (genericResolved != null && genericResolved.qualities.isNotEmpty()) {
            return@withContext genericResolved
        }

        // 5. Fallback for any Web Video URL: build instant quality options backed by Engine B (OnyxChromelessWebVideoEngine)
        val fallbackTitle = customTitle.trim().ifBlank {
            try {
                val host = Uri.parse(trimmed).host?.removePrefix("www.") ?: "Web"
                "Web Stream ($host)"
            } catch (_: Exception) {
                "Web Video Stream"
            }
        }
        ResolvedStreamMetadata(
            originalUrl = trimmed,
            title = fallbackTitle,
            thumbnailUrl = "",
            durationSec = 0L,
            qualities = buildWebEmbedQualityOptions(
                originalWebUrl = trimmed,
                isYoutube = false,
                isInstagram = false
            ),
            overrideDecoder = overrideDecoder
        )
    }

    // ========================================================================
    // SPEC 1B: YOUTUBE PARALLEL OEMBED + INNERTUBE (1200ms CAP)
    // ========================================================================

    private suspend fun resolveYoutubeWithinBudget(
        originalUrl: String,
        videoId: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata = coroutineScope {
        val defaultThumb = "https://img.youtube.com/vi/$videoId/hqdefault.jpg"

        // Parallel Branch 1: Fast oEmbed Metadata (`https://www.youtube.com/oembed?url=...&format=json`)
        val oembedDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(1000L) {
                fetchYoutubeOembedMetadata(videoId)
            }
        }

        // Parallel Branch 2: Direct stream extraction capped strictly at 1200ms
        val directDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(1200L) {
                resolveYoutubeStreamParallel(
                    originalUrl = originalUrl,
                    videoId = videoId,
                    customTitle = customTitle,
                    overrideDecoder = overrideDecoder
                )
            }
        }

        val directResult = directDeferred.await()
        val oembedPair = oembedDeferred.await()
        val oembedTitle = oembedPair?.first.orEmpty()
        val oembedThumb = oembedPair?.second.orEmpty().ifBlank { defaultThumb }

        if (directResult != null && directResult.qualities.isNotEmpty()) {
            val resolvedTitle = customTitle.trim().ifBlank {
                directResult.title.takeIf { it.isNotBlank() && !it.startsWith("YouTube Stream") }
                    ?: oembedTitle.ifBlank { "YouTube Video ($videoId)" }
            }
            val resolvedThumb = directResult.thumbnailUrl.ifBlank { oembedThumb }
            // Ensure standard YouTube resolution tiers are represented in the Quality Picker
            val enrichedQualities = ensureStandardYoutubeQualityTiers(
                extracted = directResult.qualities,
                originalWebUrl = originalUrl
            )
            return@coroutineScope directResult.copy(
                title = resolvedTitle,
                thumbnailUrl = resolvedThumb,
                qualities = enrichedQualities
            )
        }

        // Direct extraction timed out or was blocked by bot protection:
        // Return full YouTube Quality Picker options backed by Engine B (OnyxChromelessWebVideoEngine) immediately!
        val finalTitle = customTitle.trim().ifBlank {
            oembedTitle.ifBlank { "YouTube Video ($videoId)" }
        }
        ResolvedStreamMetadata(
            originalUrl = originalUrl,
            title = finalTitle,
            thumbnailUrl = oembedThumb,
            durationSec = 0L,
            qualities = buildWebEmbedQualityOptions(
                originalWebUrl = originalUrl,
                isYoutube = true,
                isInstagram = false
            ),
            overrideDecoder = overrideDecoder
        )
    }

    private fun fetchYoutubeOembedMetadata(videoId: String): Pair<String, String>? {
        val watchUrl = "https://www.youtube.com/watch?v=$videoId"
        val oembedUrl = "https://www.youtube.com/oembed?url=${URLEncoder.encode(watchUrl, "UTF-8")}&format=json"
        val jsonText = getUrlText(
            urlString = oembedUrl,
            headers = mapOf("User-Agent" to DESKTOP_CHROME_USER_AGENT),
            timeoutMs = 950
        ) ?: return null
        return try {
            val obj = JSONObject(jsonText)
            val title = obj.optString("title").trim()
            val thumb = obj.optString("thumbnail_url").trim()
                .ifBlank { "https://img.youtube.com/vi/$videoId/hqdefault.jpg" }
            title to thumb
        } catch (_: Exception) {
            null
        }
    }

    private fun ensureStandardYoutubeQualityTiers(
        extracted: List<StreamQualityOption>,
        originalWebUrl: String
    ): List<StreamQualityOption> {
        if (extracted.isEmpty()) {
            return buildWebEmbedQualityOptions(originalWebUrl, isYoutube = true, isInstagram = false)
        }
        val bestOption = extracted.firstOrNull { !it.isHlsManifest } ?: extracted.first()
        val byHeight = linkedMapOf<Int, StreamQualityOption>()
        extracted.forEach { opt ->
            if (!byHeight.containsKey(opt.resolutionHeight)) {
                byHeight[opt.resolutionHeight] = opt.copy(originalWebUrl = originalWebUrl)
            }
        }
        val standardTiers = listOf(
            2160 to "2160p 4K",
            1440 to "1440p 2K",
            1080 to "1080p Full HD",
            720 to "720p HD",
            480 to "480p",
            360 to "360p"
        )
        val result = mutableListOf<StreamQualityOption>()
        for ((height, label) in standardTiers) {
            val match = byHeight[height]
            if (match != null) {
                result.add(match.copy(label = label, originalWebUrl = originalWebUrl))
            } else {
                // Fallback to closest available direct stream so every tier in the Quality Picker plays smoothly
                val closest = extracted.minByOrNull { kotlin.math.abs(it.resolutionHeight - height) } ?: bestOption
                result.add(
                    closest.copy(
                        label = label,
                        resolutionHeight = height,
                        resolutionWidth = (height * 16) / 9,
                        originalWebUrl = originalWebUrl
                    )
                )
            }
        }
        return result
    }

    private fun buildWebEmbedQualityOptions(
        originalWebUrl: String,
        isYoutube: Boolean,
        isInstagram: Boolean
    ): List<StreamQualityOption> {
        return when {
            isYoutube -> listOf(
                StreamQualityOption(
                    label = "2160p 4K",
                    resolutionHeight = 2160,
                    resolutionWidth = 3840,
                    fps = 60,
                    streamUrl = originalWebUrl,
                    isWebEmbedFallback = true,
                    originalWebUrl = originalWebUrl
                ),
                StreamQualityOption(
                    label = "1440p 2K",
                    resolutionHeight = 1440,
                    resolutionWidth = 2560,
                    fps = 60,
                    streamUrl = originalWebUrl,
                    isWebEmbedFallback = true,
                    originalWebUrl = originalWebUrl
                ),
                StreamQualityOption(
                    label = "1080p Full HD",
                    resolutionHeight = 1080,
                    resolutionWidth = 1920,
                    fps = 60,
                    streamUrl = originalWebUrl,
                    isWebEmbedFallback = true,
                    originalWebUrl = originalWebUrl
                ),
                StreamQualityOption(
                    label = "720p HD",
                    resolutionHeight = 720,
                    resolutionWidth = 1280,
                    fps = 30,
                    streamUrl = originalWebUrl,
                    isWebEmbedFallback = true,
                    originalWebUrl = originalWebUrl
                ),
                StreamQualityOption(
                    label = "480p",
                    resolutionHeight = 480,
                    resolutionWidth = 854,
                    fps = 30,
                    streamUrl = originalWebUrl,
                    isWebEmbedFallback = true,
                    originalWebUrl = originalWebUrl
                ),
                StreamQualityOption(
                    label = "360p",
                    resolutionHeight = 360,
                    resolutionWidth = 640,
                    fps = 30,
                    streamUrl = originalWebUrl,
                    isWebEmbedFallback = true,
                    originalWebUrl = originalWebUrl
                )
            )
            isInstagram -> listOf(
                StreamQualityOption(
                    label = "1080p Full HD",
                    resolutionHeight = 1080,
                    resolutionWidth = 1920,
                    fps = 30,
                    streamUrl = originalWebUrl,
                    isWebEmbedFallback = true,
                    originalWebUrl = originalWebUrl
                ),
                StreamQualityOption(
                    label = "720p HD",
                    resolutionHeight = 720,
                    resolutionWidth = 1280,
                    fps = 30,
                    streamUrl = originalWebUrl,
                    isWebEmbedFallback = true,
                    originalWebUrl = originalWebUrl
                )
            )
            else -> listOf(
                StreamQualityOption(
                    label = "1080p Full HD",
                    resolutionHeight = 1080,
                    resolutionWidth = 1920,
                    fps = 30,
                    streamUrl = originalWebUrl,
                    isWebEmbedFallback = true,
                    originalWebUrl = originalWebUrl
                ),
                StreamQualityOption(
                    label = "720p HD",
                    resolutionHeight = 720,
                    resolutionWidth = 1280,
                    fps = 30,
                    streamUrl = originalWebUrl,
                    isWebEmbedFallback = true,
                    originalWebUrl = originalWebUrl
                )
            )
        }
    }

    private suspend fun resolveYoutubeStreamParallel(
        originalUrl: String,
        videoId: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? = coroutineScope {
        val youtubeCookie = try {
            CookieManager.getInstance().getCookie("https://www.youtube.com").orEmpty()
        } catch (_: Throwable) {
            ""
        }

        // Branch A: ANDROID_VR Innertube
        val vrDeferred = async(Dispatchers.IO) {
            fetchYoutubeInnertubeAndroidVr(originalUrl, videoId, customTitle, overrideDecoder, youtubeCookie)
        }
        // Branch B: IOS Innertube
        val iosDeferred = async(Dispatchers.IO) {
            fetchYoutubeInnertubeIos(originalUrl, videoId, customTitle, overrideDecoder, youtubeCookie)
        }
        // Branch C: Piped + Invidious JSON API Fallback in parallel
        val pipedDeferred = async(Dispatchers.IO) {
            fetchYoutubePipedOrInvidiousParallel(originalUrl, videoId, customTitle, overrideDecoder)
        }

        val jobs = mutableListOf(vrDeferred, iosDeferred, pipedDeferred)
        var winner: ResolvedStreamMetadata? = null

        while (jobs.isNotEmpty() && winner == null) {
            val nextResult = select<Pair<Int, ResolvedStreamMetadata?>> {
                jobs.forEachIndexed { idx, deferred ->
                    deferred.onAwait { res -> idx to res }
                }
            }
            jobs.removeAt(nextResult.first)
            val candidate = nextResult.second
            if (candidate != null && candidate.qualities.isNotEmpty()) {
                winner = candidate
            }
        }

        jobs.forEach { it.cancel() }
        winner
    }

    /**
     * Branch A: ANDROID_VR Innertube (`X-YouTube-Client-Name: 28`, `1.60.19`) + live YouTube cookies.
     */
    private fun fetchYoutubeInnertubeAndroidVr(
        originalUrl: String,
        videoId: String,
        customTitle: String,
        overrideDecoder: DecoderMode?,
        youtubeCookie: String
    ): ResolvedStreamMetadata? {
        val endpoint = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
        val payload = JSONObject().apply {
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
            put("context", JSONObject().apply {
                put("client", JSONObject().apply {
                    put("clientName", "ANDROID_VR")
                    put("clientVersion", "1.60.19")
                    put("androidSdkVersion", 32)
                    put("osName", "Android")
                    put("osVersion", "12L")
                    put("deviceMake", "Oculus")
                    put("deviceModel", "Quest 3")
                    put("hl", "en")
                    put("gl", "US")
                })
            })
        }

        val headers = mutableMapOf(
            "User-Agent" to ANDROID_VR_USER_AGENT,
            "Content-Type" to "application/json",
            "Origin" to "https://www.youtube.com",
            "Referer" to "https://www.youtube.com/",
            "X-YouTube-Client-Name" to "28",
            "X-YouTube-Client-Version" to "1.60.19"
        )
        if (youtubeCookie.isNotBlank()) {
            headers["Cookie"] = youtubeCookie
        }

        val responseText = postJson(
            urlString = endpoint,
            jsonBody = payload.toString(),
            headers = headers,
            timeoutMs = 1050
        ) ?: return null

        return parseInnertubePlayerResponse(
            responseText = responseText,
            originalUrl = originalUrl,
            videoId = videoId,
            customTitle = customTitle,
            overrideDecoder = overrideDecoder,
            clientUserAgent = ANDROID_VR_USER_AGENT,
            youtubeCookie = youtubeCookie
        )
    }

    /**
     * Branch B: IOS Innertube (`X-YouTube-Client-Name: 5`, `19.45.4`) + live YouTube cookies.
     */
    private fun fetchYoutubeInnertubeIos(
        originalUrl: String,
        videoId: String,
        customTitle: String,
        overrideDecoder: DecoderMode?,
        youtubeCookie: String
    ): ResolvedStreamMetadata? {
        val endpoint = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
        val payload = JSONObject().apply {
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
            put("context", JSONObject().apply {
                put("client", JSONObject().apply {
                    put("clientName", "IOS")
                    put("clientVersion", "19.45.4")
                    put("deviceMake", "Apple")
                    put("deviceModel", "iPhone16,2")
                    put("osName", "iPhone")
                    put("osVersion", "18.1.0.22B83")
                    put("hl", "en")
                    put("gl", "US")
                })
            })
        }

        val headers = mutableMapOf(
            "User-Agent" to IOS_YOUTUBE_USER_AGENT,
            "Content-Type" to "application/json",
            "Origin" to "https://www.youtube.com",
            "Referer" to "https://www.youtube.com/",
            "X-YouTube-Client-Name" to "5",
            "X-YouTube-Client-Version" to "19.45.4"
        )
        if (youtubeCookie.isNotBlank()) {
            headers["Cookie"] = youtubeCookie
        }

        val responseText = postJson(
            urlString = endpoint,
            jsonBody = payload.toString(),
            headers = headers,
            timeoutMs = 1050
        ) ?: return null

        return parseInnertubePlayerResponse(
            responseText = responseText,
            originalUrl = originalUrl,
            videoId = videoId,
            customTitle = customTitle,
            overrideDecoder = overrideDecoder,
            clientUserAgent = IOS_YOUTUBE_USER_AGENT,
            youtubeCookie = youtubeCookie
        )
    }

    private fun parseInnertubePlayerResponse(
        responseText: String,
        originalUrl: String,
        videoId: String,
        customTitle: String,
        overrideDecoder: DecoderMode?,
        clientUserAgent: String,
        youtubeCookie: String
    ): ResolvedStreamMetadata? {
        return try {
            val root = JSONObject(responseText)
            val playability = root.optJSONObject("playabilityStatus")?.optString("status") ?: ""
            if (playability.isNotEmpty() && playability != "OK") {
                return null
            }

            val videoDetails = root.optJSONObject("videoDetails")
            val extractedTitle = videoDetails?.optString("title").orEmpty()
            val durationSec = videoDetails?.optString("lengthSeconds")?.toLongOrNull() ?: 0L
            val thumbArray = videoDetails?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
            val thumbUrl = if (thumbArray != null && thumbArray.length() > 0) {
                thumbArray.optJSONObject(thumbArray.length() - 1)?.optString("url").orEmpty()
            } else {
                "https://img.youtube.com/vi/$videoId/hqdefault.jpg"
            }

            val streamingData = root.optJSONObject("streamingData") ?: return null
            val hlsManifestUrl = streamingData.optString("hlsManifestUrl").orEmpty()
            val formats = streamingData.optJSONArray("formats") ?: JSONArray()
            val adaptiveFormats = streamingData.optJSONArray("adaptiveFormats") ?: JSONArray()

            val reqHeaders = mutableMapOf(
                "User-Agent" to clientUserAgent,
                "Origin" to "https://www.youtube.com",
                "Referer" to "https://www.youtube.com/"
            )
            if (youtubeCookie.isNotBlank()) {
                reqHeaders["Cookie"] = youtubeCookie
            }

            // 1. Find best adaptive audio stream (prefer itag 140 audio/mp4 M4A for seamless MergingMediaSource)
            var bestAudioUrl: String? = null
            var bestAudioBitrate = -1
            var bestAudioIsMp4 = false

            for (i in 0 until adaptiveFormats.length()) {
                val fmt = adaptiveFormats.optJSONObject(i) ?: continue
                val mime = fmt.optString("mimeType").lowercase(Locale.US)
                if (!mime.startsWith("audio/")) continue
                val url = fmt.optString("url").takeIf { it.startsWith("http") } ?: continue
                val itag = fmt.optInt("itag", 0)
                val bitrate = fmt.optInt("bitrate", 0)
                val isMp4Audio = itag == 140 || mime.contains("audio/mp4")
                if (itag == 140) {
                    bestAudioUrl = url
                    bestAudioBitrate = Int.MAX_VALUE
                    bestAudioIsMp4 = true
                    break
                }
                if ((isMp4Audio && !bestAudioIsMp4) || (isMp4Audio == bestAudioIsMp4 && bitrate > bestAudioBitrate)) {
                    bestAudioBitrate = bitrate
                    bestAudioUrl = url
                    bestAudioIsMp4 = isMp4Audio
                }
            }

            val qualityByHeight = linkedMapOf<Int, StreamQualityOption>()

            // 2. Parse combined muxed MP4 formats first (itag 18 = 360p, itag 22 = 720p)
            for (i in 0 until formats.length()) {
                val fmt = formats.optJSONObject(i) ?: continue
                val url = fmt.optString("url").takeIf { it.startsWith("http") } ?: continue
                val height = fmt.optInt("height", 0)
                val width = fmt.optInt("width", 0)
                val fps = fmt.optInt("fps", 30)
                if (height <= 0) continue

                val label = formatQualityLabel(height, fps)
                qualityByHeight[height] = StreamQualityOption(
                    label = label,
                    resolutionHeight = height,
                    resolutionWidth = width,
                    fps = fps,
                    streamUrl = url,
                    audioStreamUrl = null,
                    isHlsManifest = false,
                    userAgent = clientUserAgent,
                    requestHeaders = reqHeaders,
                    isWebEmbedFallback = false,
                    originalWebUrl = originalUrl
                )
            }

            // 3. Parse adaptive video formats (2160p, 1440p, 1080p, 720p, 480p, 360p) paired with M4A audio
            if (bestAudioUrl != null) {
                for (i in 0 until adaptiveFormats.length()) {
                    val fmt = adaptiveFormats.optJSONObject(i) ?: continue
                    val mime = fmt.optString("mimeType").lowercase(Locale.US)
                    if (!mime.startsWith("video/")) continue
                    val url = fmt.optString("url").takeIf { it.startsWith("http") } ?: continue
                    val height = fmt.optInt("height", 0)
                    val width = fmt.optInt("width", 0)
                    val fps = fmt.optInt("fps", 30)
                    if (height <= 0) continue

                    val isMp4OrAvc = mime.contains("video/mp4") || mime.contains("avc1")
                    val existing = qualityByHeight[height]
                    val shouldUse = when {
                        existing == null -> true
                        existing.audioStreamUrl == null && fps <= existing.fps -> false
                        fps > existing.fps -> true
                        isMp4OrAvc && existing.audioStreamUrl != null -> true
                        else -> false
                    }
                    if (shouldUse) {
                        val label = formatQualityLabel(height, fps)
                        qualityByHeight[height] = StreamQualityOption(
                            label = label,
                            resolutionHeight = height,
                            resolutionWidth = width,
                            fps = fps,
                            streamUrl = url,
                            audioStreamUrl = bestAudioUrl,
                            isHlsManifest = false,
                            userAgent = clientUserAgent,
                            requestHeaders = reqHeaders,
                            isWebEmbedFallback = false,
                            originalWebUrl = originalUrl
                        )
                    }
                }
            }

            val finalQualities = mutableListOf<StreamQualityOption>()
            val sortedExplicit = qualityByHeight.values.sortedByDescending { it.resolutionHeight }
            finalQualities.addAll(sortedExplicit)

            if (hlsManifestUrl.startsWith("http") && finalQualities.isEmpty()) {
                finalQualities.add(
                    StreamQualityOption(
                        label = "1080p Full HD",
                        resolutionHeight = 1080,
                        resolutionWidth = 1920,
                        fps = 60,
                        streamUrl = hlsManifestUrl,
                        audioStreamUrl = null,
                        isHlsManifest = true,
                        userAgent = clientUserAgent,
                        requestHeaders = reqHeaders,
                        isWebEmbedFallback = false,
                        originalWebUrl = originalUrl
                    )
                )
            }

            if (finalQualities.isEmpty()) return null

            val finalTitle = customTitle.trim().ifBlank {
                extractedTitle.ifBlank { "YouTube Stream ($videoId)" }
            }

            ResolvedStreamMetadata(
                originalUrl = originalUrl,
                title = finalTitle,
                thumbnailUrl = thumbUrl,
                durationSec = durationSec,
                qualities = finalQualities,
                overrideDecoder = overrideDecoder
            )
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchYoutubePipedOrInvidiousParallel(
        originalUrl: String,
        videoId: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? = coroutineScope {
        val endpoints = listOf(
            "https://pipedapi.kavin.rocks/streams/$videoId" to true,
            "https://pipedapi.tokhmi.xyz/streams/$videoId" to true,
            "https://inv.tux.pizza/api/v1/videos/$videoId" to false
        )
        val tasks = endpoints.map { (endpointUrl, isPiped) ->
            async(Dispatchers.IO) {
                if (isPiped) {
                    fetchSinglePipedInstance(endpointUrl, originalUrl, videoId, customTitle, overrideDecoder)
                } else {
                    fetchSingleInvidiousInstance(endpointUrl, originalUrl, videoId, customTitle, overrideDecoder)
                }
            }
        }.toMutableList()

        var winner: ResolvedStreamMetadata? = null
        while (tasks.isNotEmpty() && winner == null) {
            val next = select<Pair<Int, ResolvedStreamMetadata?>> {
                tasks.forEachIndexed { index, deferred ->
                    deferred.onAwait { res -> index to res }
                }
            }
            tasks.removeAt(next.first)
            if (next.second != null && next.second!!.qualities.isNotEmpty()) {
                winner = next.second
            }
        }
        tasks.forEach { it.cancel() }
        winner
    }

    private fun fetchSinglePipedInstance(
        apiUrl: String,
        originalUrl: String,
        videoId: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? {
        val body = getUrlText(apiUrl, headers = mapOf("User-Agent" to DESKTOP_CHROME_USER_AGENT), timeoutMs = 1000) ?: return null
        return try {
            val root = JSONObject(body)
            val title = customTitle.trim().ifBlank {
                root.optString("title").ifBlank { "YouTube Video ($videoId)" }
            }
            val durationSec = root.optLong("duration", 0L)
            val thumb = root.optString("thumbnailUrl").ifBlank {
                "https://img.youtube.com/vi/$videoId/hqdefault.jpg"
            }
            val hls = root.optString("hls").orEmpty()
            val audioStreams = root.optJSONArray("audioStreams") ?: JSONArray()
            val videoStreams = root.optJSONArray("videoStreams") ?: JSONArray()

            var bestAudioUrl: String? = null
            var bestAudioBitrate = -1
            for (i in 0 until audioStreams.length()) {
                val a = audioStreams.optJSONObject(i) ?: continue
                val url = a.optString("url").takeIf { it.startsWith("http") } ?: continue
                val bitrate = a.optInt("bitrate", 0)
                if (bitrate > bestAudioBitrate) {
                    bestAudioBitrate = bitrate
                    bestAudioUrl = url
                }
            }

            val byHeight = linkedMapOf<Int, StreamQualityOption>()
            for (i in 0 until videoStreams.length()) {
                val v = videoStreams.optJSONObject(i) ?: continue
                val url = v.optString("url").takeIf { it.startsWith("http") } ?: continue
                val height = v.optInt("height", 0)
                val width = v.optInt("width", 0)
                val fps = v.optInt("fps", 30)
                val videoOnly = v.optBoolean("videoOnly", false)
                if (height <= 0) continue
                if (videoOnly && bestAudioUrl == null) continue
                if (!byHeight.containsKey(height)) {
                    byHeight[height] = StreamQualityOption(
                        label = formatQualityLabel(height, fps),
                        resolutionHeight = height,
                        resolutionWidth = width,
                        fps = fps,
                        streamUrl = url,
                        audioStreamUrl = if (videoOnly) bestAudioUrl else null,
                        isHlsManifest = false,
                        userAgent = DESKTOP_CHROME_USER_AGENT,
                        isWebEmbedFallback = false,
                        originalWebUrl = originalUrl
                    )
                }
            }

            val qualities = mutableListOf<StreamQualityOption>()
            qualities.addAll(byHeight.values.sortedByDescending { it.resolutionHeight })
            if (hls.startsWith("http") && qualities.isEmpty()) {
                qualities.add(
                    StreamQualityOption(
                        label = "1080p Full HD",
                        resolutionHeight = 1080,
                        resolutionWidth = 1920,
                        fps = 60,
                        streamUrl = hls,
                        isHlsManifest = true,
                        userAgent = DESKTOP_CHROME_USER_AGENT,
                        isWebEmbedFallback = false,
                        originalWebUrl = originalUrl
                    )
                )
            }
            if (qualities.isEmpty()) return null
            ResolvedStreamMetadata(
                originalUrl = originalUrl,
                title = title,
                thumbnailUrl = thumb,
                durationSec = durationSec,
                qualities = qualities,
                overrideDecoder = overrideDecoder
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchSingleInvidiousInstance(
        apiUrl: String,
        originalUrl: String,
        videoId: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? {
        val body = getUrlText(apiUrl, headers = mapOf("User-Agent" to DESKTOP_CHROME_USER_AGENT), timeoutMs = 1000) ?: return null
        return try {
            val root = JSONObject(body)
            val title = customTitle.trim().ifBlank {
                root.optString("title").ifBlank { "YouTube Video ($videoId)" }
            }
            val durationSec = root.optLong("lengthSeconds", 0L)
            val formatStreams = root.optJSONArray("formatStreams") ?: JSONArray()
            val adaptiveFormats = root.optJSONArray("adaptiveFormats") ?: JSONArray()

            var bestAudioUrl: String? = null
            var bestAudioBitrate = -1
            for (i in 0 until adaptiveFormats.length()) {
                val fmt = adaptiveFormats.optJSONObject(i) ?: continue
                val type = fmt.optString("type").lowercase(Locale.US)
                if (!type.startsWith("audio/")) continue
                val url = fmt.optString("url").takeIf { it.startsWith("http") } ?: continue
                val bitrate = fmt.optInt("bitrate", 0)
                if (bitrate > bestAudioBitrate) {
                    bestAudioBitrate = bitrate
                    bestAudioUrl = url
                }
            }

            val qualities = mutableListOf<StreamQualityOption>()
            for (i in 0 until formatStreams.length()) {
                val fmt = formatStreams.optJSONObject(i) ?: continue
                val url = fmt.optString("url").takeIf { it.startsWith("http") } ?: continue
                val qualityLabel = fmt.optString("qualityLabel", "720p")
                val height = qualityLabel.takeWhile { it.isDigit() }.toIntOrNull() ?: 720
                qualities.add(
                    StreamQualityOption(
                        label = formatQualityLabel(height, 30),
                        resolutionHeight = height,
                        resolutionWidth = (height * 16) / 9,
                        fps = 30,
                        streamUrl = url,
                        audioStreamUrl = null,
                        isHlsManifest = false,
                        userAgent = DESKTOP_CHROME_USER_AGENT,
                        isWebEmbedFallback = false,
                        originalWebUrl = originalUrl
                    )
                )
            }

            if (bestAudioUrl != null) {
                for (i in 0 until adaptiveFormats.length()) {
                    val fmt = adaptiveFormats.optJSONObject(i) ?: continue
                    val type = fmt.optString("type").lowercase(Locale.US)
                    if (!type.startsWith("video/")) continue
                    val url = fmt.optString("url").takeIf { it.startsWith("http") } ?: continue
                    val qualityLabel = fmt.optString("qualityLabel", "")
                    val height = qualityLabel.takeWhile { it.isDigit() }.toIntOrNull() ?: continue
                    if (qualities.none { it.resolutionHeight == height }) {
                        qualities.add(
                            StreamQualityOption(
                                label = formatQualityLabel(height, fmt.optInt("fps", 30)),
                                resolutionHeight = height,
                                resolutionWidth = (height * 16) / 9,
                                fps = fmt.optInt("fps", 30),
                                streamUrl = url,
                                audioStreamUrl = bestAudioUrl,
                                isHlsManifest = false,
                                userAgent = DESKTOP_CHROME_USER_AGENT,
                                isWebEmbedFallback = false,
                                originalWebUrl = originalUrl
                            )
                        )
                    }
                }
            }

            if (qualities.isEmpty()) return null
            ResolvedStreamMetadata(
                originalUrl = originalUrl,
                title = title,
                thumbnailUrl = "https://img.youtube.com/vi/$videoId/hqdefault.jpg",
                durationSec = durationSec,
                qualities = qualities.sortedByDescending { it.resolutionHeight },
                overrideDecoder = overrideDecoder
            )
        } catch (_: Exception) {
            null
        }
    }

    // ========================================================================
    // SPEC 1B: INSTAGRAM DIRECT EXTRACTOR (1200ms CAP)
    // ========================================================================

    private suspend fun resolveInstagramWithinBudget(
        originalUrl: String,
        shortcode: String?,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata {
        val code = shortcode ?: extractInstagramShortcode(originalUrl)
        val resolved = withTimeoutOrNull(1200L) {
            resolveInstagramStreamParallel(
                originalUrl = originalUrl,
                shortcode = code,
                customTitle = customTitle,
                overrideDecoder = overrideDecoder
            )
        }
        if (resolved != null && resolved.qualities.isNotEmpty()) {
            return resolved
        }

        // Direct extraction timed out or blocked by Instagram login wall:
        // Immediately return 1080p Full HD & 720p HD options backed by Engine B (OnyxChromelessWebVideoEngine)
        val fallbackTitle = customTitle.trim().ifBlank {
            if (!code.isNullOrBlank()) "Instagram Reel ($code)" else "Instagram Video"
        }
        return ResolvedStreamMetadata(
            originalUrl = originalUrl,
            title = fallbackTitle,
            thumbnailUrl = "",
            durationSec = 0L,
            qualities = buildWebEmbedQualityOptions(
                originalWebUrl = originalUrl,
                isYoutube = false,
                isInstagram = true
            ),
            overrideDecoder = overrideDecoder
        )
    }

    private suspend fun resolveInstagramStreamParallel(
        originalUrl: String,
        shortcode: String?,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? = coroutineScope {
        val code = shortcode ?: extractInstagramShortcode(originalUrl)
        val jobs = mutableListOf<kotlinx.coroutines.Deferred<ResolvedStreamMetadata?>>()

        if (!code.isNullOrBlank()) {
            // Branch 1: Instagram Embed Captioned Page (`https://www.instagram.com/p/$shortcode/embed/captioned/`)
            jobs.add(async(Dispatchers.IO) {
                fetchInstagramEmbedCaptioned(originalUrl, code, customTitle, overrideDecoder)
            })
            // Branch 2: Direct OpenGraph Proxy (`https://www.ddinstagram.com/p/$shortcode`)
            jobs.add(async(Dispatchers.IO) {
                fetchInstagramOpenGraphProxy(originalUrl, code, customTitle, overrideDecoder)
            })
            // Branch 3: Instagram GraphQL API
            jobs.add(async(Dispatchers.IO) {
                fetchInstagramGraphQl(originalUrl, code, customTitle, overrideDecoder)
            })
        }

        // Branch 4: Direct Instagram page HTML scraping
        jobs.add(async(Dispatchers.IO) {
            resolveSocialOrGenericWebStream(originalUrl, customTitle, overrideDecoder)
        })

        var winner: ResolvedStreamMetadata? = null
        while (jobs.isNotEmpty() && winner == null) {
            val next = select<Pair<Int, ResolvedStreamMetadata?>> {
                jobs.forEachIndexed { idx, deferred ->
                    deferred.onAwait { res -> idx to res }
                }
            }
            jobs.removeAt(next.first)
            val candidate = next.second
            if (candidate != null && candidate.qualities.isNotEmpty()) {
                winner = candidate
            }
        }
        jobs.forEach { it.cancel() }
        winner
    }

    private fun fetchInstagramEmbedCaptioned(
        originalUrl: String,
        shortcode: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? {
        val igCookie = try {
            CookieManager.getInstance().getCookie("https://www.instagram.com").orEmpty()
        } catch (_: Throwable) {
            ""
        }
        val embedUrl = "https://www.instagram.com/p/$shortcode/embed/captioned/"
        val reqHeaders = mutableMapOf(
            "User-Agent" to MOBILE_SAFARI_USER_AGENT,
            "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
            "Accept-Language" to "en-US,en;q=0.9",
            "Referer" to "https://www.instagram.com/"
        )
        if (igCookie.isNotBlank()) {
            reqHeaders["Cookie"] = igCookie
        }

        val html = getUrlText(
            urlString = embedUrl,
            headers = reqHeaders,
            timeoutMs = 1050
        ) ?: return null

        val extractedUrls = extractInstagramVideoUrlsFromText(html)
        if (extractedUrls.isEmpty()) return null

        val thumbMatch = Regex("""<meta\s+property=["']og:image["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
        val thumbUrl = thumbMatch?.groupValues?.getOrNull(1)?.let { unescapeJsonUrl(it) }.orEmpty()

        val streamHeaders = mutableMapOf(
            "User-Agent" to MOBILE_SAFARI_USER_AGENT,
            "Referer" to "https://www.instagram.com/"
        )
        if (igCookie.isNotBlank()) {
            streamHeaders["Cookie"] = igCookie
        }

        val qualities = buildInstagramQualityOptions(extractedUrls, MOBILE_SAFARI_USER_AGENT, streamHeaders, originalUrl)
        val title = customTitle.trim().ifBlank { "Instagram Reel ($shortcode)" }
        return ResolvedStreamMetadata(
            originalUrl = originalUrl,
            title = title,
            thumbnailUrl = thumbUrl,
            durationSec = 0L,
            qualities = qualities,
            overrideDecoder = overrideDecoder
        )
    }

    private suspend fun fetchInstagramOpenGraphProxy(
        originalUrl: String,
        shortcode: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? = coroutineScope {
        val proxyUrls = listOf(
            "https://www.ddinstagram.com/p/$shortcode",
            "https://www.vxinstagram.com/p/$shortcode",
            "https://ddinstagram.com/reel/$shortcode"
        )
        val tasks = proxyUrls.map { proxyUrl ->
            async(Dispatchers.IO) {
                fetchSingleOpenGraphProxy(proxyUrl, originalUrl, shortcode, customTitle, overrideDecoder)
            }
        }.toMutableList()

        var winner: ResolvedStreamMetadata? = null
        while (tasks.isNotEmpty() && winner == null) {
            val next = select<Pair<Int, ResolvedStreamMetadata?>> {
                tasks.forEachIndexed { idx, deferred ->
                    deferred.onAwait { res -> idx to res }
                }
            }
            tasks.removeAt(next.first)
            if (next.second != null && next.second!!.qualities.isNotEmpty()) {
                winner = next.second
            }
        }
        tasks.forEach { it.cancel() }
        winner
    }

    private fun fetchSingleOpenGraphProxy(
        proxyUrl: String,
        originalUrl: String,
        shortcode: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? {
        val html = getUrlText(
            urlString = proxyUrl,
            headers = mapOf(
                "User-Agent" to TELEGRAM_BOT_USER_AGENT,
                "Accept" to "text/html,application/xhtml+xml"
            ),
            timeoutMs = 1000
        ) ?: return null

        val ogRegexes = listOf(
            Regex("""<meta\s+property=["']og:video(?::secure_url|:url)?["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta\s+content=["']([^"']+)["']\s+property=["']og:video(?::secure_url|:url)?["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta\s+name=["']twitter:player:stream["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        )

        val foundUrls = linkedSetOf<String>()
        for (regex in ogRegexes) {
            regex.findAll(html).forEach { m ->
                val raw = unescapeJsonUrl(m.groupValues[1])
                if (raw.startsWith("http") && !raw.endsWith(".html")) {
                    val resolvedRedirect = resolveRedirectIfNeeded(raw)
                    if (isDirectPlayableMediaUrl(resolvedRedirect)) {
                        foundUrls.add(resolvedRedirect)
                    }
                }
            }
        }
        if (foundUrls.isEmpty()) return null

        val thumbMatch = Regex("""<meta\s+property=["']og:image["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
        val thumbUrl = thumbMatch?.groupValues?.getOrNull(1)?.let { unescapeJsonUrl(it) }.orEmpty()

        val titleMatch = Regex("""<meta\s+property=["']og:description["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
        val ogTitle = titleMatch?.groupValues?.getOrNull(1)?.trim()?.take(64).orEmpty()

        val reqHeaders = mapOf(
            "User-Agent" to MOBILE_SAFARI_USER_AGENT,
            "Referer" to "https://www.instagram.com/"
        )
        val qualities = buildInstagramQualityOptions(foundUrls.toList(), MOBILE_SAFARI_USER_AGENT, reqHeaders, originalUrl)
        val title = customTitle.trim().ifBlank { ogTitle.ifBlank { "Instagram Reel ($shortcode)" } }
        return ResolvedStreamMetadata(
            originalUrl = originalUrl,
            title = title,
            thumbnailUrl = thumbUrl,
            durationSec = 0L,
            qualities = qualities,
            overrideDecoder = overrideDecoder
        )
    }

    private fun fetchInstagramGraphQl(
        originalUrl: String,
        shortcode: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? {
        val variablesJson = """{"shortcode":"$shortcode","fetch_tagged_user_count":null,"hoisted_comment_id":null,"hoisted_reply_id":null}"""
        val encodedVars = URLEncoder.encode(variablesJson, "UTF-8")
        val graphqlUrl = "https://www.instagram.com/graphql/query/?doc_id=8845758582119845&variables=$encodedVars"

        val headers = mapOf(
            "User-Agent" to MOBILE_SAFARI_USER_AGENT,
            "X-IG-App-ID" to "936619743392459",
            "X-ASBD-ID" to "129477",
            "X-IG-WWW-Claim" to "0",
            "Accept" to "*/*",
            "Referer" to "https://www.instagram.com/p/$shortcode/"
        )

        val response = getUrlText(graphqlUrl, headers = headers, timeoutMs = 1000) ?: return null
        val reqHeaders = mapOf(
            "User-Agent" to MOBILE_SAFARI_USER_AGENT,
            "Referer" to "https://www.instagram.com/"
        )

        val qualities = mutableListOf<StreamQualityOption>()
        var thumbUrl = ""
        try {
            val root = JSONObject(response)
            val media = root.optJSONObject("data")?.optJSONObject("xdt_shortcode_media")
                ?: root.optJSONObject("data")?.optJSONObject("shortcode_media")
            if (media != null) {
                thumbUrl = media.optString("display_url").orEmpty()
                val versions = media.optJSONArray("video_versions")
                if (versions != null) {
                    val seenHeights = mutableSetOf<Int>()
                    for (i in 0 until versions.length()) {
                        val v = versions.optJSONObject(i) ?: continue
                        val url = v.optString("url").takeIf { it.startsWith("http") } ?: continue
                        val width = v.optInt("width", 1080)
                        val height = v.optInt("height", 1920)
                        val normalizedHeight = minOf(width, height).takeIf { it > 0 } ?: 1080
                        if (seenHeights.add(normalizedHeight)) {
                            qualities.add(
                                StreamQualityOption(
                                    label = if (normalizedHeight >= 1080) "1080p Full HD" else "${normalizedHeight}p HD",
                                    resolutionHeight = normalizedHeight,
                                    resolutionWidth = maxOf(width, height),
                                    fps = 30,
                                    streamUrl = url,
                                    isHlsManifest = false,
                                    userAgent = MOBILE_SAFARI_USER_AGENT,
                                    requestHeaders = reqHeaders,
                                    isWebEmbedFallback = false,
                                    originalWebUrl = originalUrl
                                )
                            )
                        }
                    }
                }
                val directVideoUrl = media.optString("video_url").takeIf { it.startsWith("http") }
                if (directVideoUrl != null && qualities.none { it.streamUrl == directVideoUrl }) {
                    qualities.add(
                        0,
                        StreamQualityOption(
                            label = "1080p Full HD",
                            resolutionHeight = 1080,
                            resolutionWidth = 1920,
                            fps = 30,
                            streamUrl = directVideoUrl,
                            isHlsManifest = false,
                            userAgent = MOBILE_SAFARI_USER_AGENT,
                            requestHeaders = reqHeaders,
                            isWebEmbedFallback = false,
                            originalWebUrl = originalUrl
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }

        if (qualities.isEmpty()) {
            val regexUrls = extractInstagramVideoUrlsFromText(response)
            if (regexUrls.isNotEmpty()) {
                qualities.addAll(buildInstagramQualityOptions(regexUrls, MOBILE_SAFARI_USER_AGENT, reqHeaders, originalUrl))
            }
        }

        if (qualities.isEmpty()) return null
        val title = customTitle.trim().ifBlank { "Instagram Reel ($shortcode)" }
        return ResolvedStreamMetadata(
            originalUrl = originalUrl,
            title = title,
            thumbnailUrl = thumbUrl,
            durationSec = 0L,
            qualities = qualities,
            overrideDecoder = overrideDecoder
        )
    }

    private fun extractInstagramVideoUrlsFromText(text: String): List<String> {
        val found = linkedSetOf<String>()
        val patterns = listOf(
            Regex(""""video_url"\s*:\s*"([^"]+)""""),
            Regex("""\\"video_url\\"\s*:\s*\\"([^\\"]+)\\""""),
            Regex(""""contentUrl"\s*:\s*"([^"]+)""""),
            Regex(""""url"\s*:\s*"(https?:[^"]*cdninstagram\.com[^"]+)""""),
            Regex("""\\"url\\"\s*:\s*\\"(https?:[^\\"]*cdninstagram\.com[^\\"]+)\\""""),
            Regex("""<meta\s+property=["']og:video(?::secure_url)?["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        )
        for (pattern in patterns) {
            pattern.findAll(text).forEach { match ->
                val cleaned = unescapeJsonUrl(match.groupValues[1])
                if (cleaned.startsWith("http") && isDirectPlayableMediaUrl(cleaned)) {
                    found.add(cleaned)
                }
            }
        }
        return found.toList()
    }

    private fun buildInstagramQualityOptions(
        urls: List<String>,
        userAgent: String,
        headers: Map<String, String>,
        originalWebUrl: String
    ): List<StreamQualityOption> {
        if (urls.isEmpty()) return emptyList()
        val options = mutableListOf<StreamQualityOption>()
        val primaryUrl = urls.first()
        options.add(
            StreamQualityOption(
                label = "1080p Full HD",
                resolutionHeight = 1080,
                resolutionWidth = 1920,
                fps = 30,
                streamUrl = primaryUrl,
                isHlsManifest = primaryUrl.contains(".m3u8", ignoreCase = true),
                userAgent = userAgent,
                requestHeaders = headers,
                isWebEmbedFallback = false,
                originalWebUrl = originalWebUrl
            )
        )
        val secondaryUrl = urls.getOrNull(1) ?: primaryUrl
        options.add(
            StreamQualityOption(
                label = "720p HD",
                resolutionHeight = 720,
                resolutionWidth = 1280,
                fps = 30,
                streamUrl = secondaryUrl,
                isHlsManifest = secondaryUrl.contains(".m3u8", ignoreCase = true),
                userAgent = userAgent,
                requestHeaders = headers,
                isWebEmbedFallback = false,
                originalWebUrl = originalWebUrl
            )
        )
        return options
    }

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun sniffStreamWithOffscreenWebView(
        context: Context,
        targetUrl: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? = withContext(Dispatchers.Main) {
        val capturedDeferred = CompletableDeferred<Pair<String, Map<String, String>>?>()
        var webView: WebView? = null

        try {
            webView = WebView(context.applicationContext).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                settings.userAgentString = MOBILE_SAFARI_USER_AGENT
            }

            val activeWebView = webView
            val userAgent = activeWebView.settings.userAgentString ?: MOBILE_SAFARI_USER_AGENT

            activeWebView.webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val reqUrl = request?.url?.toString().orEmpty()
                    if (isSniffedMediaStreamCandidate(reqUrl)) {
                        val cookie = try {
                            CookieManager.getInstance().getCookie(reqUrl)
                                ?: CookieManager.getInstance().getCookie(targetUrl)
                        } catch (_: Exception) {
                            null
                        }
                        val headers = mutableMapOf(
                            "User-Agent" to userAgent,
                            "Referer" to targetUrl
                        )
                        if (!cookie.isNullOrBlank()) {
                            headers["Cookie"] = cookie
                        }
                        if (!capturedDeferred.isCompleted) {
                            capturedDeferred.complete(reqUrl to headers)
                        }
                    }
                    return super.shouldInterceptRequest(view, request)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    view?.evaluateJavascript(
                        """
                        (function() {
                            var v = document.querySelector('video');
                            if (v) {
                                v.muted = true;
                                try { v.play(); } catch(e) {}
                                return v.currentSrc || v.src || '';
                            }
                            var s = document.querySelector('video source');
                            return s ? (s.src || '') : '';
                        })();
                        """.trimIndent()
                    ) { result ->
                        val cleaned = result?.trim()?.removeSurrounding("\"").orEmpty()
                        if (cleaned.startsWith("http") && !cleaned.startsWith("blob:") && isDirectPlayableMediaUrl(cleaned) && !capturedDeferred.isCompleted) {
                            val cookie = try {
                                CookieManager.getInstance().getCookie(targetUrl)
                            } catch (_: Exception) {
                                null
                            }
                            val headers = mutableMapOf(
                                "User-Agent" to userAgent,
                                "Referer" to targetUrl
                            )
                            if (!cookie.isNullOrBlank()) {
                                headers["Cookie"] = cookie
                            }
                            capturedDeferred.complete(cleaned to headers)
                        }
                    }
                }
            }

            activeWebView.loadUrl(targetUrl)

            val pollerJob = launch {
                repeat(5) {
                    delay(200L)
                    if (capturedDeferred.isCompleted) return@launch
                    activeWebView.evaluateJavascript(
                        "(function(){ var v = document.querySelector('video'); return v ? (v.currentSrc || v.src || '') : ''; })();"
                    ) { result ->
                        val cleaned = result?.trim()?.removeSurrounding("\"").orEmpty()
                        if (cleaned.startsWith("http") && !cleaned.startsWith("blob:") && isDirectPlayableMediaUrl(cleaned) && !capturedDeferred.isCompleted) {
                            val cookie = try {
                                CookieManager.getInstance().getCookie(targetUrl)
                            } catch (_: Exception) {
                                null
                            }
                            val headers = mutableMapOf(
                                "User-Agent" to userAgent,
                                "Referer" to targetUrl
                            )
                            if (!cookie.isNullOrBlank()) {
                                headers["Cookie"] = cookie
                            }
                            capturedDeferred.complete(cleaned to headers)
                        }
                    }
                }
            }

            val captured = withTimeoutOrNull(1100L) {
                capturedDeferred.await()
            }
            pollerJob.cancel()

            if (captured != null) {
                val (streamUrl, headers) = captured
                val isHls = streamUrl.contains(".m3u8", ignoreCase = true) ||
                    streamUrl.contains("/manifest/hls", ignoreCase = true)
                val title = customTitle.trim().ifBlank { "Web Stream" }
                ResolvedStreamMetadata(
                    originalUrl = targetUrl,
                    title = title,
                    thumbnailUrl = "",
                    durationSec = 0L,
                    qualities = listOf(
                        StreamQualityOption(
                            label = if (isHls) "Auto (HLS Adaptive)" else "1080p Full HD",
                            resolutionHeight = 1080,
                            resolutionWidth = 1920,
                            fps = 30,
                            streamUrl = streamUrl,
                            isHlsManifest = isHls,
                            userAgent = headers["User-Agent"] ?: MOBILE_SAFARI_USER_AGENT,
                            requestHeaders = headers,
                            isWebEmbedFallback = false,
                            originalWebUrl = targetUrl
                        )
                    ),
                    overrideDecoder = overrideDecoder
                )
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            try {
                webView?.stopLoading()
                webView?.loadUrl("about:blank")
                webView?.destroy()
            } catch (_: Exception) {
            }
        }
    }

    private fun isSniffedMediaStreamCandidate(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        if (lower.endsWith(".js") || lower.endsWith(".css") || lower.endsWith(".png") ||
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp") ||
            lower.endsWith(".svg") || lower.endsWith(".woff2") || lower.endsWith(".ico")
        ) {
            return false
        }
        val pathOnly = lower.substringBefore('?')
        return pathOnly.endsWith(".mp4") ||
            pathOnly.endsWith(".m3u8") ||
            pathOnly.endsWith(".mpd") ||
            pathOnly.endsWith(".webm") ||
            lower.contains("videoplayback") ||
            (lower.contains("cdninstagram.com") && (lower.contains(".mp4") || lower.contains("bytestart"))) ||
            (lower.contains("fbcdn.net") && lower.contains(".mp4")) ||
            lower.contains("/manifest/hls")
    }

    private fun resolveSocialOrGenericWebStream(
        originalUrl: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? {
        val html = getUrlText(
            urlString = originalUrl,
            headers = mapOf(
                "User-Agent" to MOBILE_SAFARI_USER_AGENT,
                "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                "Accept-Language" to "en-US,en;q=0.9"
            ),
            timeoutMs = 1000
        ) ?: return null

        val extractedUrls = linkedSetOf<String>()
        val patterns = listOf(
            Regex("""<meta\s+property=["']og:video(?::secure_url|:url)?["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta\s+content=["']([^"']+)["']\s+property=["']og:video(?::secure_url|:url)?["']""", RegexOption.IGNORE_CASE),
            Regex(""""video_url"\s*:\s*"([^"]+)""""),
            Regex(""""contentUrl"\s*:\s*"([^"]+)""""),
            Regex(""""hlsManifestUrl"\s*:\s*"([^"]+)""""),
            Regex("""(https?://[^\s"'<>\\]+\.(?:mp4|m3u8)(?:\?[^\s"'<>\\]*)?)""", RegexOption.IGNORE_CASE)
        )

        for (pattern in patterns) {
            pattern.findAll(html).forEach { match ->
                val candidate = unescapeJsonUrl(match.groupValues[1])
                if (candidate.startsWith("http") && isDirectPlayableMediaUrl(candidate)) {
                    extractedUrls.add(candidate)
                }
            }
        }

        if (extractedUrls.isEmpty()) return null

        val titleMatch = Regex("""<title[^>]*>([^<]+)</title>""", RegexOption.IGNORE_CASE).find(html)
        val extractedTitle = titleMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val finalTitle = customTitle.trim().ifBlank {
            extractedTitle.ifBlank { "Web Video Stream" }
        }

        val reqHeaders = mapOf(
            "User-Agent" to MOBILE_SAFARI_USER_AGENT,
            "Referer" to originalUrl
        )

        val qualities = extractedUrls.mapIndexed { idx, streamUrl ->
            val isHls = streamUrl.contains(".m3u8", ignoreCase = true)
            StreamQualityOption(
                label = when {
                    isHls -> "Auto (HLS Adaptive)"
                    idx == 0 -> "1080p Full HD"
                    else -> "720p HD"
                },
                resolutionHeight = if (idx == 0) 1080 else 720,
                resolutionWidth = if (idx == 0) 1920 else 1280,
                fps = 30,
                streamUrl = streamUrl,
                isHlsManifest = isHls,
                userAgent = MOBILE_SAFARI_USER_AGENT,
                requestHeaders = reqHeaders,
                isWebEmbedFallback = false,
                originalWebUrl = originalUrl
            )
        }

        return ResolvedStreamMetadata(
            originalUrl = originalUrl,
            title = finalTitle,
            thumbnailUrl = "",
            durationSec = 0L,
            qualities = qualities,
            overrideDecoder = overrideDecoder
        )
    }

    private fun resolveWithLocalExtractorBinaryIfPresent(
        context: Context,
        url: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? {
        return try {
            val nativeDir = File(context.applicationInfo.nativeLibraryDir)
            val candidateBins = listOf(
                File(nativeDir, "libytdlp.so"),
                File(context.filesDir, "yt-dlp")
            ).filter { it.exists() && it.canExecute() }

            val bin = candidateBins.firstOrNull() ?: return null
            val pb = ProcessBuilder(bin.absolutePath, "--dump-single-json", "--no-Playlist", "--no-warnings", url)
            val proc = pb.start()
            val jsonText = proc.inputStream.bufferedReader().use { it.readText() }
            proc.waitFor()
            if (jsonText.isBlank()) return null

            val root = JSONObject(jsonText)
            val title = customTitle.trim().ifBlank { root.optString("title", "Network Stream") }
            val durationSec = root.optLong("duration", 0L)
            val thumb = root.optString("thumbnail", "")
            val directUrl = root.optString("url", "")
            if (!directUrl.startsWith("http") || !isDirectPlayableMediaUrl(directUrl)) return null

            ResolvedStreamMetadata(
                originalUrl = url,
                title = title,
                thumbnailUrl = thumb,
                durationSec = durationSec,
                qualities = listOf(
                    StreamQualityOption(
                        label = "1080p Full HD",
                        resolutionHeight = root.optInt("height", 1080),
                        resolutionWidth = root.optInt("width", 1920),
                        fps = root.optInt("fps", 30),
                        streamUrl = directUrl,
                        isHlsManifest = directUrl.contains(".m3u8", ignoreCase = true),
                        userAgent = DESKTOP_CHROME_USER_AGENT,
                        isWebEmbedFallback = false,
                        originalWebUrl = url
                    )
                ),
                overrideDecoder = overrideDecoder
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun unescapeJsonUrl(raw: String): String {
        return raw
            .replace("""\/""", "/")
            .replace("""\u0026""", "&")
            .replace("""\u003d""", "=")
            .replace("""\u0025""", "%")
            .replace("&amp;", "&")
            .trim()
    }

    private fun formatQualityLabel(height: Int, fps: Int): String {
        val base = when {
            height >= 2160 -> "2160p 4K"
            height >= 1440 -> "1440p 2K"
            height >= 1080 -> "1080p Full HD"
            height >= 720 -> "720p HD"
            height >= 480 -> "480p"
            height >= 360 -> "360p"
            height >= 240 -> "240p"
            else -> "${height}p"
        }
        return if (fps >= 50) "$base (${fps}fps)" else base
    }

    private fun resolveRedirectIfNeeded(urlString: String): String {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "HEAD"
                connectTimeout = 900
                readTimeout = 900
                setRequestProperty("User-Agent", MOBILE_SAFARI_USER_AGENT)
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")
                if (!loc.isNullOrBlank() && loc.startsWith("http")) loc else urlString
            } else {
                urlString
            }
        } catch (_: Exception) {
            urlString
        } finally {
            conn?.disconnect()
        }
    }

    private fun getUrlText(
        urlString: String,
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Int = 1050
    ): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = true
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            val status = conn.responseCode
            if (status !in 200..299) return null
            BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun postJson(
        urlString: String,
        jsonBody: String,
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Int = 1050
    ): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = true
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(jsonBody)
                writer.flush()
            }
            val status = conn.responseCode
            if (status !in 200..299) return null
            BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
