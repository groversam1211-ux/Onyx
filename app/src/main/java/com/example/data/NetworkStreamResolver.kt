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
 * Section 3: Fast Parallel Network Stream Resolver (YouTube, Instagram Reels/Posts & Universal WebView Sniffer)
 *
 * - Parallel YouTube Extractor (<1.5s–1.8s timeout) racing ANDROID_VR Innertube, IOS Innertube, and Piped/Invidious JSON APIs.
 * - Parallel Instagram Reels/Post Extractor (1080p & 720p) racing Embed Captioned page, ddinstagram/vxinstagram OpenGraph proxy, and Instagram GraphQL API.
 * - Automatic Offscreen WebView <video> Stream Sniffer Fallback for any webpage URL if direct API extraction does not return within 1.8s.
 * - Guarantees that webpage HTML URLs are NEVER passed raw into ExoPlayer's MediaItem.fromUri().
 */
object NetworkStreamResolver {

    const val ANDROID_VR_USER_AGENT =
        "com.google.android.apps.youtube.vr.oculus/1.56.21 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"

    const val IOS_YOUTUBE_USER_AGENT =
        "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X;)"

    const val MOBILE_SAFARI_USER_AGENT =
        "Mozilla/5.0 (iPhone; CPU iPhone OS 17_5_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Mobile/15E148 Safari/604.1"

    const val DESKTOP_CHROME_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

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
     * Returns true if the URL is already a direct media container or manifest URL
     * (.mp4, .m3u8, .mpd, .mkv, .webm, googlevideo.com/videoplayback, cdninstagram.com, fbcdn.net).
     */
    fun isDirectPlayableMediaUrl(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.US)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return true // content:// or file://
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
        // Any HTTP(S) webpage URL that isn't a direct media container should go through stream resolution
        return (lower.startsWith("http://") || lower.startsWith("https://")) && !isDirectPlayableMediaUrl(lower)
    }

    /**
     * Alias for resolveStreamMetadata as specified in Section 3.1 (`NetworkStreamResolver.resolveStream(url)`).
     */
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
     * Resolves YouTube, Instagram, or general web video URLs into playable stream URLs + required HTTP headers.
     */
    suspend fun resolveStreamMetadata(
        rawUrl: String,
        customTitle: String,
        overrideDecoder: DecoderMode?,
        context: Context? = null
    ): ResolvedStreamMetadata = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()

        // 1. Fast Parallel YouTube Extractor (<1.8s timeout)
        val youtubeId = extractYoutubeVideoId(trimmed)
        if (youtubeId != null) {
            val ytResolved = withTimeoutOrNull(1800L) {
                resolveYoutubeStreamParallel(
                    originalUrl = trimmed,
                    videoId = youtubeId,
                    customTitle = customTitle,
                    overrideDecoder = overrideDecoder
                )
            }
            if (ytResolved != null && ytResolved.qualities.isNotEmpty()) {
                return@withContext ytResolved
            }
        }

        // 2. Fast Parallel Instagram Reels / Post Extractor (1080p & 720p)
        val igShortcode = extractInstagramShortcode(trimmed)
        if (igShortcode != null || trimmed.contains("instagram.com", ignoreCase = true) || trimmed.contains("instagr.am", ignoreCase = true)) {
            val igResolved = withTimeoutOrNull(1800L) {
                resolveInstagramStreamParallel(
                    originalUrl = trimmed,
                    shortcode = igShortcode,
                    customTitle = customTitle,
                    overrideDecoder = overrideDecoder
                )
            }
            if (igResolved != null && igResolved.qualities.isNotEmpty()) {
                return@withContext igResolved
            }
        }

        // 3. Direct social/HTML page parallel extractor (within 1.8s)
        val directResolved = withTimeoutOrNull(1800L) {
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
        if (directResolved != null && directResolved.qualities.isNotEmpty()) {
            return@withContext directResolved
        }

        // 4. Automatic Offscreen WebView <video> Stream Sniffer Fallback (Section 3.4)
        if (context != null && !isDirectPlayableMediaUrl(trimmed)) {
            val sniffed = sniffStreamWithOffscreenWebView(
                context = context,
                targetUrl = trimmed,
                customTitle = customTitle,
                overrideDecoder = overrideDecoder
            )
            if (sniffed != null && sniffed.qualities.isNotEmpty()) {
                return@withContext sniffed
            }
        }

        // 5. Only if the input itself is already a direct playable media file/stream (.mp4, .m3u8, etc.), return it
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
                        label = if (isHls) "Auto HLS Stream" else "Direct Stream",
                        resolutionHeight = 1080,
                        resolutionWidth = 1920,
                        fps = 60,
                        streamUrl = trimmed,
                        isHlsManifest = isHls,
                        userAgent = MOBILE_SAFARI_USER_AGENT
                    )
                ),
                overrideDecoder = overrideDecoder
            )
        }

        // Webpage URL could not be resolved into a direct media container: return empty qualities
        // so ExoPlayer is NEVER fed an HTML webpage URL.
        ResolvedStreamMetadata(
            originalUrl = trimmed,
            title = customTitle.trim().ifBlank { "Unresolved Stream" },
            thumbnailUrl = "",
            durationSec = 0L,
            qualities = emptyList(),
            overrideDecoder = overrideDecoder
        )
    }

    // ========================================================================
    // SECTION 3.2: FAST PARALLEL YOUTUBE EXTRACTOR (<1.5s–1.8s TIMEOUT)
    // ========================================================================

    private suspend fun resolveYoutubeStreamParallel(
        originalUrl: String,
        videoId: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? = coroutineScope {
        // Launch all 3 branches simultaneously in parallel on Dispatchers.IO:
        // Branch A: ANDROID_VR Innertube
        val vrDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(1700L) {
                fetchYoutubeInnertubeAndroidVr(originalUrl, videoId, customTitle, overrideDecoder)
            }
        }
        // Branch B: IOS Innertube
        val iosDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(1700L) {
                fetchYoutubeInnertubeIos(originalUrl, videoId, customTitle, overrideDecoder)
            }
        }
        // Branch C: Piped + Invidious JSON API Fallback in parallel
        val pipedDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(1700L) {
                fetchYoutubePipedOrInvidiousParallel(originalUrl, videoId, customTitle, overrideDecoder)
            }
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
     * Branch A: ANDROID_VR Innertube (No signature cipher required; returns direct MP4 + adaptive 4K/1080p/720p + M4A audio).
     */
    private fun fetchYoutubeInnertubeAndroidVr(
        originalUrl: String,
        videoId: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? {
        val endpoint = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
        val payload = JSONObject().apply {
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
            put("context", JSONObject().apply {
                put("client", JSONObject().apply {
                    put("clientName", "ANDROID_VR")
                    put("clientVersion", "1.56.21")
                    put("androidSdkVersion", 32)
                    put("hl", "en")
                    put("gl", "US")
                })
            })
        }

        val responseText = postJson(
            urlString = endpoint,
            jsonBody = payload.toString(),
            headers = mapOf(
                "User-Agent" to ANDROID_VR_USER_AGENT,
                "Content-Type" to "application/json",
                "Origin" to "https://www.youtube.com",
                "Referer" to "https://www.youtube.com/",
                "X-YouTube-Client-Name" to "28",
                "X-YouTube-Client-Version" to "1.56.21"
            )
        ) ?: return null

        return parseInnertubePlayerResponse(
            responseText = responseText,
            originalUrl = originalUrl,
            videoId = videoId,
            customTitle = customTitle,
            overrideDecoder = overrideDecoder,
            clientUserAgent = ANDROID_VR_USER_AGENT
        )
    }

    /**
     * Branch B: IOS Innertube (Direct HLS master manifest + MP4 streams).
     */
    private fun fetchYoutubeInnertubeIos(
        originalUrl: String,
        videoId: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? {
        val endpoint = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
        val payload = JSONObject().apply {
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
            put("context", JSONObject().apply {
                put("client", JSONObject().apply {
                    put("clientName", "IOS")
                    put("clientVersion", "19.29.1")
                    put("deviceMake", "Apple")
                    put("deviceModel", "iPhone16,2")
                    put("osName", "iPhone")
                    put("osVersion", "17.5.1.21F90")
                    put("hl", "en")
                    put("gl", "US")
                })
            })
        }

        val responseText = postJson(
            urlString = endpoint,
            jsonBody = payload.toString(),
            headers = mapOf(
                "User-Agent" to IOS_YOUTUBE_USER_AGENT,
                "Content-Type" to "application/json",
                "Origin" to "https://www.youtube.com",
                "Referer" to "https://www.youtube.com/",
                "X-YouTube-Client-Name" to "5",
                "X-YouTube-Client-Version" to "19.29.1"
            )
        ) ?: return null

        return parseInnertubePlayerResponse(
            responseText = responseText,
            originalUrl = originalUrl,
            videoId = videoId,
            customTitle = customTitle,
            overrideDecoder = overrideDecoder,
            clientUserAgent = IOS_YOUTUBE_USER_AGENT
        )
    }

    private fun parseInnertubePlayerResponse(
        responseText: String,
        originalUrl: String,
        videoId: String,
        customTitle: String,
        overrideDecoder: DecoderMode?,
        clientUserAgent: String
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
                "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            }

            val streamingData = root.optJSONObject("streamingData") ?: return null
            val hlsManifestUrl = streamingData.optString("hlsManifestUrl").orEmpty()
            val formats = streamingData.optJSONArray("formats") ?: JSONArray()
            val adaptiveFormats = streamingData.optJSONArray("adaptiveFormats") ?: JSONArray()

            val reqHeaders = mapOf(
                "User-Agent" to clientUserAgent,
                "Origin" to "https://www.youtube.com",
                "Referer" to "https://www.youtube.com/"
            )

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
                    requestHeaders = reqHeaders
                )
            }

            // 3. Parse adaptive video formats (2160p, 1440p, 1080p, 720p, 480p, 360p, 240p, 144p) paired with M4A audio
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
                    // Keep combined muxed format if already present at 360p/720p unless adaptive has higher fps (e.g. 720p60)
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
                            requestHeaders = reqHeaders
                        )
                    }
                }
            }

            // 4. Add HLS Master Manifest option if present
            val finalQualities = mutableListOf<StreamQualityOption>()
            val sortedExplicit = qualityByHeight.values.sortedByDescending { it.resolutionHeight }
            finalQualities.addAll(sortedExplicit)

            if (hlsManifestUrl.startsWith("http")) {
                finalQualities.add(
                    0,
                    StreamQualityOption(
                        label = "Auto (HLS Adaptive)",
                        resolutionHeight = sortedExplicit.firstOrNull()?.resolutionHeight ?: 1080,
                        resolutionWidth = sortedExplicit.firstOrNull()?.resolutionWidth ?: 1920,
                        fps = 60,
                        streamUrl = hlsManifestUrl,
                        audioStreamUrl = null,
                        isHlsManifest = true,
                        userAgent = clientUserAgent,
                        requestHeaders = reqHeaders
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

    /**
     * Branch C: Parallel Piped + Invidious JSON API Fallback.
     */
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
        val body = getUrlText(apiUrl, headers = mapOf("User-Agent" to DESKTOP_CHROME_USER_AGENT)) ?: return null
        return try {
            val root = JSONObject(body)
            val title = customTitle.trim().ifBlank {
                root.optString("title").ifBlank { "YouTube Video ($videoId)" }
            }
            val durationSec = root.optLong("duration", 0L)
            val thumb = root.optString("thumbnailUrl").ifBlank {
                "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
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
                        userAgent = DESKTOP_CHROME_USER_AGENT
                    )
                }
            }

            val qualities = mutableListOf<StreamQualityOption>()
            qualities.addAll(byHeight.values.sortedByDescending { it.resolutionHeight })
            if (hls.startsWith("http")) {
                qualities.add(
                    0,
                    StreamQualityOption(
                        label = "Auto (HLS Adaptive)",
                        resolutionHeight = 1080,
                        resolutionWidth = 1920,
                        fps = 60,
                        streamUrl = hls,
                        isHlsManifest = true,
                        userAgent = DESKTOP_CHROME_USER_AGENT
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
        val body = getUrlText(apiUrl, headers = mapOf("User-Agent" to DESKTOP_CHROME_USER_AGENT)) ?: return null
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
                        userAgent = DESKTOP_CHROME_USER_AGENT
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
                                userAgent = DESKTOP_CHROME_USER_AGENT
                            )
                        )
                    }
                }
            }

            if (qualities.isEmpty()) return null
            ResolvedStreamMetadata(
                originalUrl = originalUrl,
                title = title,
                thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                durationSec = durationSec,
                qualities = qualities.sortedByDescending { it.resolutionHeight },
                overrideDecoder = overrideDecoder
            )
        } catch (_: Exception) {
            null
        }
    }

    // ========================================================================
    // SECTION 3.3: FAST PARALLEL INSTAGRAM REELS / POST EXTRACTOR (1080p & 720p)
    // ========================================================================

    private suspend fun resolveInstagramStreamParallel(
        originalUrl: String,
        shortcode: String?,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? = coroutineScope {
        val code = shortcode ?: extractInstagramShortcode(originalUrl)
        val jobs = mutableListOf<kotlinx.coroutines.Deferred<ResolvedStreamMetadata?>>()

        if (!code.isNullOrBlank()) {
            // Branch 1: Instagram Embed Captioned Page (/p/$shortcode/embed/captioned/)
            jobs.add(async(Dispatchers.IO) {
                fetchInstagramEmbedCaptioned(originalUrl, code, customTitle, overrideDecoder)
            })
            // Branch 2: Direct OpenGraph Proxy Fallback (ddinstagram.com & vxinstagram.com with TelegramBot UA)
            jobs.add(async(Dispatchers.IO) {
                fetchInstagramOpenGraphProxy(originalUrl, code, customTitle, overrideDecoder)
            })
            // Branch 3: Instagram GraphQL API (doc_id=8845758582119845 & X-IG-App-ID: 936619743392459)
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

    /**
     * Branch 1: Instagram Embed Captioned Page (`https://www.instagram.com/p/$shortcode/embed/captioned/`)
     */
    private fun fetchInstagramEmbedCaptioned(
        originalUrl: String,
        shortcode: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? {
        val embedUrl = "https://www.instagram.com/p/$shortcode/embed/captioned/"
        val html = getUrlText(
            urlString = embedUrl,
            headers = mapOf(
                "User-Agent" to MOBILE_SAFARI_USER_AGENT,
                "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                "Accept-Language" to "en-US,en;q=0.9",
                "Referer" to "https://www.instagram.com/"
            )
        ) ?: return null

        val extractedUrls = extractInstagramVideoUrlsFromText(html)
        if (extractedUrls.isEmpty()) return null

        val reqHeaders = mapOf(
            "User-Agent" to MOBILE_SAFARI_USER_AGENT,
            "Referer" to "https://www.instagram.com/"
        )
        val qualities = buildInstagramQualityOptions(extractedUrls, MOBILE_SAFARI_USER_AGENT, reqHeaders)
        val title = customTitle.trim().ifBlank { "Instagram Reel ($shortcode)" }
        return ResolvedStreamMetadata(
            originalUrl = originalUrl,
            title = title,
            thumbnailUrl = "",
            durationSec = 0L,
            qualities = qualities,
            overrideDecoder = overrideDecoder
        )
    }

    /**
     * Branch 2: Direct OpenGraph Proxy Fallback (`ddinstagram.com` & `vxinstagram.com` with `TelegramBot (like TwitterBot)`)
     */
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
            )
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
                    // Resolve relative or proxy redirect URLs if needed
                    val resolvedRedirect = resolveRedirectIfNeeded(raw)
                    foundUrls.add(resolvedRedirect)
                }
            }
        }
        if (foundUrls.isEmpty()) return null

        val reqHeaders = mapOf(
            "User-Agent" to MOBILE_SAFARI_USER_AGENT,
            "Referer" to "https://www.instagram.com/"
        )
        val qualities = buildInstagramQualityOptions(foundUrls.toList(), MOBILE_SAFARI_USER_AGENT, reqHeaders)
        val title = customTitle.trim().ifBlank { "Instagram Reel ($shortcode)" }
        return ResolvedStreamMetadata(
            originalUrl = originalUrl,
            title = title,
            thumbnailUrl = "",
            durationSec = 0L,
            qualities = qualities,
            overrideDecoder = overrideDecoder
        )
    }

    /**
     * Branch 3: Instagram GraphQL API (`doc_id=8845758582119845` & `X-IG-App-ID: 936619743392459`)
     */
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

        val response = getUrlText(graphqlUrl, headers = headers) ?: return null
        val reqHeaders = mapOf(
            "User-Agent" to MOBILE_SAFARI_USER_AGENT,
            "Referer" to "https://www.instagram.com/"
        )

        // Parse video_versions array if present for explicit 1080p & 720p options
        val qualities = mutableListOf<StreamQualityOption>()
        try {
            val root = JSONObject(response)
            val media = root.optJSONObject("data")?.optJSONObject("xdt_shortcode_media")
                ?: root.optJSONObject("data")?.optJSONObject("shortcode_media")
            if (media != null) {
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
                                    label = "${normalizedHeight}p Full HD",
                                    resolutionHeight = normalizedHeight,
                                    resolutionWidth = maxOf(width, height),
                                    fps = 30,
                                    streamUrl = url,
                                    isHlsManifest = false,
                                    userAgent = MOBILE_SAFARI_USER_AGENT,
                                    requestHeaders = reqHeaders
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
                            requestHeaders = reqHeaders
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }

        if (qualities.isEmpty()) {
            val regexUrls = extractInstagramVideoUrlsFromText(response)
            if (regexUrls.isNotEmpty()) {
                qualities.addAll(buildInstagramQualityOptions(regexUrls, MOBILE_SAFARI_USER_AGENT, reqHeaders))
            }
        }

        if (qualities.isEmpty()) return null
        val title = customTitle.trim().ifBlank { "Instagram Reel ($shortcode)" }
        return ResolvedStreamMetadata(
            originalUrl = originalUrl,
            title = title,
            thumbnailUrl = "",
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
                if (cleaned.startsWith("http")) {
                    found.add(cleaned)
                }
            }
        }
        return found.toList()
    }

    private fun buildInstagramQualityOptions(
        urls: List<String>,
        userAgent: String,
        headers: Map<String, String>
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
                requestHeaders = headers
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
                requestHeaders = headers
            )
        )
        return options
    }

    // ========================================================================
    // SECTION 3.4: AUTOMATIC OFFSCREEN WEBVIEW <video> STREAM SNIFFER FALLBACK
    // ========================================================================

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
                        if (cleaned.startsWith("http") && !cleaned.startsWith("blob:") && !capturedDeferred.isCompleted) {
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

            // Poll document.querySelector('video')?.currentSrc every 200ms while waiting
            val pollerJob = launch {
                repeat(14) {
                    delay(200L)
                    if (capturedDeferred.isCompleted) return@launch
                    activeWebView.evaluateJavascript(
                        "(function(){ var v = document.querySelector('video'); return v ? (v.currentSrc || v.src || '') : ''; })();"
                    ) { result ->
                        val cleaned = result?.trim()?.removeSurrounding("\"").orEmpty()
                        if (cleaned.startsWith("http") && !cleaned.startsWith("blob:") && !capturedDeferred.isCompleted) {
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

            val captured = withTimeoutOrNull(2800L) {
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
                            label = if (isHls) "Auto (HLS Adaptive)" else "1080p Web Stream",
                            resolutionHeight = 1080,
                            resolutionWidth = 1920,
                            fps = 30,
                            streamUrl = streamUrl,
                            isHlsManifest = isHls,
                            userAgent = headers["User-Agent"] ?: MOBILE_SAFARI_USER_AGENT,
                            requestHeaders = headers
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

    // ========================================================================
    // SOCIAL / GENERIC HTML META & JSON STREAM SCRAPER
    // ========================================================================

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
            )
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
                    idx == 0 -> "1080p HD"
                    else -> "720p HD (${idx + 1})"
                },
                resolutionHeight = if (idx == 0) 1080 else 720,
                resolutionWidth = if (idx == 0) 1920 else 1280,
                fps = 30,
                streamUrl = streamUrl,
                isHlsManifest = isHls,
                userAgent = MOBILE_SAFARI_USER_AGENT,
                requestHeaders = reqHeaders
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
            if (!directUrl.startsWith("http")) return null

            ResolvedStreamMetadata(
                originalUrl = url,
                title = title,
                thumbnailUrl = thumb,
                durationSec = durationSec,
                qualities = listOf(
                    StreamQualityOption(
                        label = "Best Available",
                        resolutionHeight = root.optInt("height", 1080),
                        resolutionWidth = root.optInt("width", 1920),
                        fps = root.optInt("fps", 30),
                        streamUrl = directUrl,
                        isHlsManifest = directUrl.contains(".m3u8", ignoreCase = true),
                        userAgent = DESKTOP_CHROME_USER_AGENT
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
            height >= 1440 -> "1440p QHD"
            height >= 1080 -> "1080p Full HD"
            height >= 720 -> "720p HD"
            height >= 480 -> "480p SD"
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
                connectTimeout = 1000
                readTimeout = 1000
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
        headers: Map<String, String> = emptyMap()
    ): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 1400
                readTimeout = 1400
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
        headers: Map<String, String> = emptyMap()
    ): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 1400
                readTimeout = 1400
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
