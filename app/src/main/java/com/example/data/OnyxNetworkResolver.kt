package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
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
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 100% Kotlin API-Driven Meta-Extraction Architecture (`OnyxNetworkResolver`).
 * Relies strictly on [OkHttpClient] and Headless [WebView] with zero native NDK/Python dependencies.
 *
 * Waterfall stages on [Dispatchers.IO]:
 * - Stage 1: Direct File Check (.mp4, .m3u8, .mkv, .webm, .ts, .mpd, .mov)
 * - Stage 2: Cobalt API (Primary Extractor for YouTube & Instagram)
 * - Stage 3: Piped API (YouTube Backup)
 * - Stage 4: Headless WebView Sniffer (Instagram Backup)
 */
object OnyxNetworkResolver {

    const val DESKTOP_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64)"
    const val MOBILE_CHROME_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

    private val DIRECT_MEDIA_EXTENSIONS = listOf(
        ".mp4", ".m3u8", ".mkv", ".webm", ".ts", ".mpd", ".mov"
    )

    private val COBALT_ENDPOINTS = listOf(
        "https://api.cobalt.tools/api/json",
        "https://api.cobalt.tools/",
        "https://cobalt-api.kwiatekmiki.com/api/json"
    )

    private val PIPED_ENDPOINTS = listOf(
        "https://pipedapi.kavin.rocks",
        "https://pipedapi.tokhmi.xyz",
        "https://pipedapi.moomoo.me"
    )

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    /**
     * Stage 1: Direct File Check.
     * If the URL path ends with .mp4, .m3u8, .mkv, .webm, .ts, .mpd, or .mov (ignoring query parameters),
     * it is already a direct playable media stream.
     */
    fun isDirectPlayableMediaUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return false
        val pathOnly = trimmed.substringBefore('?').substringBefore('#').lowercase()
        if (DIRECT_MEDIA_EXTENSIONS.any { pathOnly.endsWith(it) }) {
            return true
        }
        val lower = trimmed.lowercase()
        return lower.contains(".m3u8") ||
            lower.contains("mime=video%2f") ||
            lower.contains("mime=video/") ||
            lower.contains("googlevideo.com/videoplayback") ||
            lower.contains("cdninstagram.com")
    }

    fun isMultiQualityCandidate(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return false
        return !isDirectPlayableMediaUrl(trimmed)
    }

    /**
     * Extracts the 11-character YouTube video ID from standard watch, short, embed, or youtu.be URLs.
     */
    fun extractYoutubeVideoId(url: String): String? {
        val trimmed = url.trim()
        val patterns = listOf(
            Regex("""(?:youtu\.be/|youtube\.com/(?:shorts/|embed/|live/|v/))([A-Za-z0-9_-]{11})"""),
            Regex("""[?&]v=([A-Za-z0-9_-]{11})""")
        )
        for (regex in patterns) {
            val match = regex.find(trimmed)
            if (match != null) return match.groupValues[1]
        }
        return null
    }

    fun extractInstagramShortcode(url: String): String? {
        val regex = Regex("""instagram\.com/(?:reel|reels|p|tv)/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
        return regex.find(url)?.groupValues?.getOrNull(1)
    }

    private fun isYouTubeUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("youtube.com") || lower.contains("youtu.be")
    }

    private fun isInstagramUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("instagram.com") || lower.contains("instagr.am")
    }

    /**
     * Normalizes social share links by stripping tracking parameters (`?igsh=...`, `?si=...`)
     * while preserving essential query parameters like `?v=` on YouTube watch URLs.
     */
    fun sanitizeInputUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        val ytId = extractYoutubeVideoId(trimmed)
        if (ytId != null && isYouTubeUrl(trimmed)) {
            return "https://www.youtube.com/watch?v=$ytId"
        }
        val igShortcode = extractInstagramShortcode(trimmed)
        if (igShortcode != null && isInstagramUrl(trimmed)) {
            return "https://www.instagram.com/reel/$igShortcode/"
        }
        return trimmed
    }

    /**
     * Convenience suspend resolver returning the direct playable URL string via the 4-stage waterfall.
     */
    suspend fun resolveStreamUrl(rawUrl: String, context: Context? = null): String? = withContext(Dispatchers.IO) {
        val resolved = resolveStream(rawUrl = rawUrl, context = context)
        resolved.qualities.firstOrNull()?.streamUrl
    }

    /**
     * Full 4-Stage Waterfall Resolver running on [Dispatchers.IO].
     */
    suspend fun resolveStream(
        rawUrl: String,
        customTitle: String = "",
        overrideDecoder: DecoderMode? = null,
        context: Context? = null
    ): ResolvedStreamMetadata = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        val cleanUrl = sanitizeInputUrl(trimmed)
        val defaultHeaders = mapOf("User-Agent" to DESKTOP_USER_AGENT)

        // =========================================================================
        // STAGE 1: Direct File Check
        // =========================================================================
        val pathOnly = trimmed.substringBefore('?').substringBefore('#').lowercase()
        if (DIRECT_MEDIA_EXTENSIONS.any { pathOnly.endsWith(it) } || isDirectPlayableMediaUrl(trimmed)) {
            val isHls = pathOnly.endsWith(".m3u8") || trimmed.contains(".m3u8", ignoreCase = true)
            val isWebm = pathOnly.endsWith(".webm")
            val ext = when {
                isHls -> "m3u8"
                isWebm -> "webm"
                else -> "mp4"
            }
            val mime = when {
                isHls -> "application/x-mpegURL"
                isWebm -> "video/webm"
                else -> "video/mp4"
            }
            val inferredTitle = customTitle.trim().ifBlank {
                trimmed.substringAfterLast('/').substringBefore('?').replace("%20", " ").ifBlank { "Network Stream" }
            }
            val directOption = StreamQualityOption(
                label = if (isHls) "Auto HLS Stream" else "Direct Stream (1080p)",
                resolutionHeight = 1080,
                streamUrl = trimmed,
                userAgent = DESKTOP_USER_AGENT,
                isHlsManifest = isHls,
                mimeType = mime,
                ext = ext,
                requestHeaders = defaultHeaders,
                httpHeaders = defaultHeaders,
                originalWebUrl = trimmed
            )
            return@withContext ResolvedStreamMetadata(
                originalUrl = trimmed,
                title = inferredTitle,
                thumbnailUrl = "",
                qualities = listOf(directOption),
                overrideDecoder = overrideDecoder,
                durationSec = 0L
            )
        }

        // =========================================================================
        // STAGE 2: Cobalt API (Primary Extractor for YouTube & Instagram)
        // =========================================================================
        val cobaltStreamUrl = extractViaCobaltApi(cleanUrl, "1080")
        if (!cobaltStreamUrl.isNullOrBlank()) {
            val cobalt720Url = extractViaCobaltApi(cleanUrl, "720")
            val qualities = mutableListOf<StreamQualityOption>()
            val isHls1080 = cobaltStreamUrl.contains(".m3u8", ignoreCase = true)
            qualities.add(
                StreamQualityOption(
                    label = "1080p Full HD",
                    resolutionHeight = 1080,
                    streamUrl = cobaltStreamUrl,
                    userAgent = DESKTOP_USER_AGENT,
                    isHlsManifest = isHls1080,
                    mimeType = if (isHls1080) "application/x-mpegURL" else "video/mp4",
                    ext = if (isHls1080) "m3u8" else "mp4",
                    requestHeaders = defaultHeaders,
                    httpHeaders = defaultHeaders,
                    originalWebUrl = trimmed
                )
            )
            if (!cobalt720Url.isNullOrBlank() && cobalt720Url != cobaltStreamUrl) {
                val isHls720 = cobalt720Url.contains(".m3u8", ignoreCase = true)
                qualities.add(
                    StreamQualityOption(
                        label = "720p HD",
                        resolutionHeight = 720,
                        streamUrl = cobalt720Url,
                        userAgent = DESKTOP_USER_AGENT,
                        isHlsManifest = isHls720,
                        mimeType = if (isHls720) "application/x-mpegURL" else "video/mp4",
                        ext = if (isHls720) "m3u8" else "mp4",
                        requestHeaders = defaultHeaders,
                        httpHeaders = defaultHeaders,
                        originalWebUrl = trimmed
                    )
                )
            }
            val ytId = extractYoutubeVideoId(cleanUrl)
            val fallbackTitle = when {
                customTitle.isNotBlank() -> customTitle.trim()
                ytId != null -> "YouTube Stream ($ytId)"
                isInstagramUrl(cleanUrl) -> "Instagram Stream"
                else -> "Network Stream"
            }
            val thumb = if (ytId != null) "https://i.ytimg.com/vi/$ytId/hqdefault.jpg" else ""
            return@withContext ResolvedStreamMetadata(
                originalUrl = trimmed,
                title = fallbackTitle,
                thumbnailUrl = thumb,
                youtubeVideoId = ytId,
                qualities = qualities,
                overrideDecoder = overrideDecoder,
                durationSec = 0L
            )
        }

        // =========================================================================
        // STAGE 3: Piped API (YouTube Backup)
        // =========================================================================
        if (isYouTubeUrl(cleanUrl)) {
            val videoId = extractYoutubeVideoId(cleanUrl)
            if (!videoId.isNullOrBlank()) {
                val pipedMetadata = extractViaPipedApi(
                    videoId = videoId,
                    originalUrl = trimmed,
                    customTitle = customTitle,
                    overrideDecoder = overrideDecoder
                )
                if (pipedMetadata != null && pipedMetadata.qualities.isNotEmpty()) {
                    return@withContext pipedMetadata
                }

                // Secondary YouTube backup via Innertube JSON API if all Piped mirrors time out
                val innertubeMetadata = extractViaYoutubeInnertubeBackup(
                    videoId = videoId,
                    originalUrl = trimmed,
                    customTitle = customTitle,
                    overrideDecoder = overrideDecoder
                )
                if (innertubeMetadata != null && innertubeMetadata.qualities.isNotEmpty()) {
                    return@withContext innertubeMetadata
                }
            }
        }

        // =========================================================================
        // STAGE 4: Headless WebView Sniffer (Instagram & Web Backup)
        // =========================================================================
        if (isInstagramUrl(cleanUrl) || context != null) {
            val sniffedUrl = if (context != null) {
                sniffStreamWithHeadlessWebView(context, cleanUrl)
            } else {
                null
            } ?: extractInstagramEmbedFallback(cleanUrl)

            if (!sniffedUrl.isNullOrBlank()) {
                val isHls = sniffedUrl.contains(".m3u8", ignoreCase = true)
                val option = StreamQualityOption(
                    label = if (isInstagramUrl(cleanUrl)) "1080p HD (MP4)" else "1080p Stream",
                    resolutionHeight = 1080,
                    streamUrl = sniffedUrl,
                    userAgent = DESKTOP_USER_AGENT,
                    isHlsManifest = isHls,
                    mimeType = if (isHls) "application/x-mpegURL" else "video/mp4",
                    ext = if (isHls) "m3u8" else "mp4",
                    requestHeaders = defaultHeaders,
                    httpHeaders = defaultHeaders,
                    originalWebUrl = trimmed
                )
                return@withContext ResolvedStreamMetadata(
                    originalUrl = trimmed,
                    title = customTitle.trim().ifBlank {
                        if (isInstagramUrl(cleanUrl)) "Instagram Reel" else "Network Stream"
                    },
                    thumbnailUrl = "",
                    qualities = listOf(option),
                    overrideDecoder = overrideDecoder,
                    durationSec = 0L
                )
            }
        }

        ResolvedStreamMetadata(
            originalUrl = trimmed,
            title = customTitle.trim().ifBlank { "Network Stream" },
            thumbnailUrl = "",
            qualities = emptyList(),
            overrideDecoder = overrideDecoder,
            durationSec = 0L
        )
    }

    /**
     * Stage 2 implementation:
     * Sends an HTTP POST request via [OkHttpClient] to Cobalt API with:
     * - Accept: application/json
     * - Content-Type: application/json
     * - User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64)
     * Body: `{"url": "$cleanUrl", "videoQuality": "1080"}`
     * Checks if `status` == "stream" or "redirect" (or "tunnel") and extracts `url`.
     */
    private fun extractViaCobaltApi(cleanUrl: String, videoQuality: String = "1080"): String? {
        val jsonMediaType = "application/json; charset=utf-8".toMediaType()
        val payload = JSONObject().apply {
            put("url", cleanUrl)
            put("videoQuality", videoQuality)
        }.toString()

        for (endpoint in COBALT_ENDPOINTS) {
            try {
                val requestBody = payload.toRequestBody(jsonMediaType)
                val request = Request.Builder()
                    .url(endpoint)
                    .post(requestBody)
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/json")
                    .header("User-Agent", DESKTOP_USER_AGENT)
                    .build()

                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val bodyStr = response.body?.string().orEmpty()
                    if (bodyStr.isBlank()) return@use
                    val json = JSONObject(bodyStr)
                    val status = json.optString("status").lowercase()
                    if (status == "stream" || status == "redirect" || status == "tunnel") {
                        val streamUrl = json.optString("url").trim()
                        if (streamUrl.startsWith("http://", ignoreCase = true) ||
                            streamUrl.startsWith("https://", ignoreCase = true)
                        ) {
                            return streamUrl
                        }
                    }
                }
            } catch (_: Throwable) {
                // Continue to next Cobalt endpoint or Stage 3
            }
        }
        return null
    }

    /**
     * Stage 3 implementation:
     * Sends an HTTP GET via [OkHttpClient] to `https://pipedapi.kavin.rocks/streams/$videoId`.
     * Parses `videoStreams`, prioritising `quality == "1080p"` and `videoOnly == false` (muxed stream),
     * plus collecting other muxed or adaptive streams with paired audio.
     */
    private fun extractViaPipedApi(
        videoId: String,
        originalUrl: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? {
        val headers = mapOf("User-Agent" to DESKTOP_USER_AGENT)

        for (baseEndpoint in PIPED_ENDPOINTS) {
            try {
                val url = "$baseEndpoint/streams/$videoId"
                val request = Request.Builder()
                    .url(url)
                    .get()
                    .header("Accept", "application/json")
                    .header("User-Agent", DESKTOP_USER_AGENT)
                    .build()

                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val bodyStr = response.body?.string().orEmpty()
                    if (bodyStr.isBlank()) return@use

                    val json = JSONObject(bodyStr)
                    val title = customTitle.trim().ifBlank {
                        json.optString("title").trim().ifBlank { "YouTube Stream ($videoId)" }
                    }
                    val durationSec = json.optLong("duration", 0L)
                    val thumbnailUrl = json.optString("thumbnailUrl")
                        .ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" }
                    val hlsUrl = json.optString("hls").trim()

                    // Find best audio stream in case we also include high-res adaptive streams
                    var bestAudioUrl: String? = null
                    var bestAudioMime = "audio/mp4"
                    var bestAudioExt = "m4a"
                    var bestAudioBitrate = -1
                    val audioStreams = json.optJSONArray("audioStreams") ?: JSONArray()
                    for (i in 0 until audioStreams.length()) {
                        val aObj = audioStreams.optJSONObject(i) ?: continue
                        val aUrl = aObj.optString("url").trim()
                        if (aUrl.isBlank()) continue
                        val bitrate = aObj.optInt("bitrate", 0)
                        val mimeType = aObj.optString("mimeType", "audio/mp4")
                        val isM4a = mimeType.contains("mp4", ignoreCase = true)
                        val score = bitrate + (if (isM4a) 50_000 else 0)
                        if (score > bestAudioBitrate) {
                            bestAudioBitrate = score
                            bestAudioUrl = aUrl
                            bestAudioMime = if (mimeType.contains("webm", ignoreCase = true)) "audio/webm" else "audio/mp4"
                            bestAudioExt = if (mimeType.contains("webm", ignoreCase = true)) "webm" else "m4a"
                        }
                    }

                    val muxedByHeight = linkedMapOf<Int, StreamQualityOption>()
                    val adaptiveByHeight = linkedMapOf<Int, StreamQualityOption>()

                    val videoStreams = json.optJSONArray("videoStreams") ?: JSONArray()
                    // First explicitly inspect for quality == "1080p" && videoOnly == false per spec
                    for (i in 0 until videoStreams.length()) {
                        val vObj = videoStreams.optJSONObject(i) ?: continue
                        val sUrl = vObj.optString("url").trim()
                        if (sUrl.isBlank()) continue
                        val qualityStr = vObj.optString("quality").trim()
                        val videoOnly = vObj.optBoolean("videoOnly", false)
                        val height = vObj.optInt("height", 0).takeIf { it > 0 }
                            ?: Regex("""(\d{3,4})p""").find(qualityStr)?.groupValues?.getOrNull(1)?.toIntOrNull()
                            ?: 0
                        if (height < 144) continue
                        val mimeType = vObj.optString("mimeType", "video/mp4")
                        val isWebm = mimeType.contains("webm", ignoreCase = true) ||
                            vObj.optString("format").contains("WEBM", ignoreCase = true)
                        val ext = if (isWebm) "webm" else "mp4"
                        val normalizedMime = if (isWebm) "video/webm" else "video/mp4"

                        if (!videoOnly) {
                            val existing = muxedByHeight[height]
                            // Prefer 1080p or MP4 container
                            if (existing == null || (qualityStr.equals("1080p", ignoreCase = true)) || (!isWebm && existing.ext == "webm")) {
                                muxedByHeight[height] = StreamQualityOption(
                                    label = formatQualityLabel(height),
                                    resolutionHeight = height,
                                    streamUrl = sUrl,
                                    userAgent = DESKTOP_USER_AGENT,
                                    isHlsManifest = false,
                                    mimeType = normalizedMime,
                                    ext = ext,
                                    requestHeaders = headers,
                                    httpHeaders = headers,
                                    originalWebUrl = originalUrl
                                )
                            }
                        } else if (!bestAudioUrl.isNullOrBlank()) {
                            val existing = adaptiveByHeight[height]
                            if (existing == null || (!isWebm && existing.ext == "webm")) {
                                adaptiveByHeight[height] = StreamQualityOption(
                                    label = formatQualityLabel(height),
                                    resolutionHeight = height,
                                    streamUrl = sUrl,
                                    audioStreamUrl = bestAudioUrl,
                                    userAgent = DESKTOP_USER_AGENT,
                                    isHlsManifest = false,
                                    mimeType = normalizedMime,
                                    audioMimeType = bestAudioMime,
                                    ext = ext,
                                    audioExt = bestAudioExt,
                                    requestHeaders = headers,
                                    httpHeaders = headers,
                                    originalWebUrl = originalUrl
                                )
                            }
                        }
                    }

                    // Combine qualities: prioritize muxed 1080p first if present, then sorted descending by height
                    val combinedByHeight = linkedMapOf<Int, StreamQualityOption>()
                    for ((h, opt) in muxedByHeight) {
                        combinedByHeight[h] = opt
                    }
                    for ((h, opt) in adaptiveByHeight) {
                        if (!combinedByHeight.containsKey(h)) {
                            combinedByHeight[h] = opt
                        }
                    }

                    val sortedQualities = combinedByHeight.values
                        .sortedWith(
                            compareByDescending<StreamQualityOption> { it.resolutionHeight == 1080 && it.audioStreamUrl == null }
                                .thenByDescending { it.resolutionHeight }
                        )
                        .toMutableList()

                    if (hlsUrl.startsWith("http", ignoreCase = true)) {
                        sortedQualities.add(
                            StreamQualityOption(
                                label = if (sortedQualities.isEmpty()) "1080p Auto (HLS)" else "Auto HLS Stream",
                                resolutionHeight = if (sortedQualities.isEmpty()) 1080 else 0,
                                streamUrl = hlsUrl,
                                userAgent = DESKTOP_USER_AGENT,
                                isHlsManifest = true,
                                mimeType = "application/x-mpegURL",
                                ext = "m3u8",
                                requestHeaders = headers,
                                httpHeaders = headers,
                                originalWebUrl = originalUrl
                            )
                        )
                    }

                    if (sortedQualities.isNotEmpty()) {
                        return ResolvedStreamMetadata(
                            originalUrl = originalUrl,
                            title = title,
                            thumbnailUrl = thumbnailUrl,
                            youtubeVideoId = videoId,
                            qualities = sortedQualities,
                            overrideDecoder = overrideDecoder,
                            durationSec = durationSec.coerceAtLeast(0L)
                        )
                    }
                }
            } catch (_: Throwable) {
                // Try next Piped instance
            }
        }
        return null
    }

    /**
     * Secondary YouTube JSON fallback if public Piped instances are unreachable.
     */
    private fun extractViaYoutubeInnertubeBackup(
        videoId: String,
        originalUrl: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? {
        try {
            val jsonMediaType = "application/json; charset=utf-8".toMediaType()
            val payload = JSONObject().apply {
                put("videoId", videoId)
                put("racyCheckOk", true)
                put("contentCheckOk", true)
                put(
                    "context",
                    JSONObject().apply {
                        put(
                            "client",
                            JSONObject().apply {
                                put("clientName", "IOS")
                                put("clientVersion", "19.29.1")
                                put("deviceMake", "Apple")
                                put("deviceModel", "iPhone16,2")
                                put("osName", "iPhone")
                                put("osVersion", "17.5.1.21F90")
                                put("hl", "en")
                                put("gl", "US")
                            }
                        )
                    }
                )
            }.toString()

            val request = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
                .post(payload.toRequestBody(jsonMediaType))
                .header("Content-Type", "application/json")
                .header("User-Agent", "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X;)")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val bodyStr = response.body?.string().orEmpty()
                if (bodyStr.isBlank()) return null

                val root = JSONObject(bodyStr)
                val videoDetails = root.optJSONObject("videoDetails")
                val title = customTitle.trim().ifBlank {
                    videoDetails?.optString("title")?.takeIf { it.isNotBlank() } ?: "YouTube Stream ($videoId)"
                }
                val lengthSeconds = videoDetails?.optString("lengthSeconds")?.toLongOrNull() ?: 0L
                val streamingData = root.optJSONObject("streamingData") ?: return null
                val headers = mapOf("User-Agent" to DESKTOP_USER_AGENT)
                val qualities = mutableListOf<StreamQualityOption>()

                val hlsManifestUrl = streamingData.optString("hlsManifestUrl").trim()
                val formats = streamingData.optJSONArray("formats") ?: JSONArray()
                for (i in 0 until formats.length()) {
                    val fmt = formats.optJSONObject(i) ?: continue
                    val url = fmt.optString("url").trim()
                    if (url.isBlank()) continue
                    val height = fmt.optInt("height", 720).coerceAtLeast(360)
                    qualities.add(
                        StreamQualityOption(
                            label = formatQualityLabel(height),
                            resolutionHeight = height,
                            streamUrl = url,
                            userAgent = DESKTOP_USER_AGENT,
                            isHlsManifest = false,
                            mimeType = "video/mp4",
                            ext = "mp4",
                            requestHeaders = headers,
                            httpHeaders = headers,
                            originalWebUrl = originalUrl
                        )
                    )
                }

                if (hlsManifestUrl.startsWith("http", ignoreCase = true)) {
                    qualities.add(
                        0,
                        StreamQualityOption(
                            label = "1080p Full HD (HLS)",
                            resolutionHeight = 1080,
                            streamUrl = hlsManifestUrl,
                            userAgent = DESKTOP_USER_AGENT,
                            isHlsManifest = true,
                            mimeType = "application/x-mpegURL",
                            ext = "m3u8",
                            requestHeaders = headers,
                            httpHeaders = headers,
                            originalWebUrl = originalUrl
                        )
                    )
                }

                if (qualities.isNotEmpty()) {
                    return ResolvedStreamMetadata(
                        originalUrl = originalUrl,
                        title = title,
                        thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                        youtubeVideoId = videoId,
                        qualities = qualities.distinctBy { it.resolutionHeight to it.isHlsManifest },
                        overrideDecoder = overrideDecoder,
                        durationSec = lengthSeconds.coerceAtLeast(0L)
                    )
                }
            }
        } catch (_: Throwable) {
        }
        return null
    }

    /**
     * Stage 4 implementation:
     * Switches to [Dispatchers.Main] and spins up an invisible [WebView]
     * (`javaScriptEnabled = true`, `mediaPlaybackRequiresUserGesture = false`, mobile User-Agent).
     * In `WebViewClient.shouldInterceptRequest(view, request)`: if `request.url.toString()` contains
     * `".mp4"` or `"cdninstagram.com"`, captures the URL via a [CompletableDeferred].
     * Times out after 4000ms, calls `destroy()` on the WebView, and returns the `.mp4` link.
     */
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun sniffStreamWithHeadlessWebView(
        context: Context,
        targetUrl: String
    ): String? = withContext(Dispatchers.Main) {
        val capturedDeferred = CompletableDeferred<String>()
        var webView: WebView? = null

        try {
            webView = WebView(context.applicationContext).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                settings.userAgentString = MOBILE_CHROME_USER_AGENT

                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val reqUrl = request?.url?.toString().orEmpty()
                        if (reqUrl.isNotBlank() && isSniffableMediaUrl(reqUrl)) {
                            if (!capturedDeferred.isCompleted) {
                                capturedDeferred.complete(reqUrl)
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
                                    if (v.src && v.src.indexOf('http') === 0) {
                                        fetch(v.src, { mode: 'no-cors' });
                                    }
                                    v.muted = true;
                                    v.play();
                                }
                            })();
                            """.trimIndent(),
                            null
                        )
                    }
                }
            }

            val shortcode = extractInstagramShortcode(targetUrl)
            val loadTarget = if (shortcode != null) {
                "https://www.instagram.com/reel/$shortcode/embed/captioned/"
            } else {
                targetUrl
            }
            webView.loadUrl(loadTarget)

            withTimeoutOrNull(4_000L) {
                capturedDeferred.await()
            }
        } catch (_: Throwable) {
            null
        } finally {
            try {
                webView?.stopLoading()
                webView?.loadUrl("about:blank")
                webView?.destroy()
            } catch (_: Throwable) {
            }
        }
    }

    private fun isSniffableMediaUrl(url: String): Boolean {
        val lower = url.lowercase()
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") ||
            lower.endsWith(".webp") || lower.endsWith(".css") || lower.endsWith(".js") ||
            lower.endsWith(".woff2") || lower.endsWith(".svg")
        ) {
            return false
        }
        return lower.contains(".mp4") ||
            (lower.contains("cdninstagram.com") && !lower.contains(".jpg") && !lower.contains(".webp")) ||
            lower.contains(".m3u8")
    }

    /**
     * Secondary Instagram fallback via OkHttp on the embed/ddinstagram page if WebView times out.
     */
    private fun extractInstagramEmbedFallback(cleanUrl: String): String? {
        val shortcode = extractInstagramShortcode(cleanUrl) ?: return null
        val embedUrl = "https://www.instagram.com/p/$shortcode/embed/captioned/"
        try {
            val request = Request.Builder()
                .url(embedUrl)
                .get()
                .header("User-Agent", MOBILE_CHROME_USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .build()
            okHttpClient.newCall(request).execute().use { response ->
                val html = response.body?.string().orEmpty()
                if (html.isNotBlank()) {
                    val patterns = listOf(
                        Regex(""""video_url"\s*:\s*"([^"]+)""""),
                        Regex("""video_url\\?":\\?"([^"\\]+)"""),
                        Regex("""<meta[^>]+property=["']og:video["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    )
                    for (regex in patterns) {
                        val match = regex.find(html)
                        if (match != null) {
                            val rawMatch = match.groupValues[1]
                                .replace("\\/", "/")
                                .replace("\\u0026", "&")
                                .replace("&amp;", "&")
                            if (rawMatch.startsWith("http", ignoreCase = true)) {
                                return rawMatch
                            }
                        }
                    }
                }
            }
        } catch (_: Throwable) {
        }
        return null
    }

    private fun formatQualityLabel(height: Int): String = when {
        height >= 2160 -> "2160p 4K"
        height >= 1440 -> "1440p QHD"
        height >= 1080 -> "1080p Full HD"
        height >= 720 -> "720p HD"
        height >= 480 -> "480p SD"
        height >= 360 -> "360p"
        height >= 240 -> "240p"
        else -> "${height}p"
    }
}
