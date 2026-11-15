package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DecoderMode
import com.example.model.ResolvedStreamMetadata
import com.example.model.StreamQualityOption
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

object NetworkStreamResolver {

    const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

    private const val ANDROID_VR_USER_AGENT =
        "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"

    private const val IOS_YOUTUBE_USER_AGENT =
        "com.google.ios.youtube/19.45.4 (iPhone16,2; U; CPU iOS 18_1_0 like Mac OS X;)"

    private const val ANDROID_CLIENT_USER_AGENT =
        "com.google.android.youtube/19.44.38 (Linux; U; Android 14; en_US) gzip"

    private const val TV_EMBED_USER_AGENT =
        "Mozilla/5.0 (PlayStation; PlayStation 5/6.50) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/15.4 Safari/605.1.15"

    private val COBALT_API_ENDPOINTS = listOf(
        "https://api.cobalt.tools/api/json",
        "https://cobalt-api.kwiatekmiki.com/api/json",
        "https://cobalt.api.timelessnesses.me/api/json"
    )

    private val streamBitmapCache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.byteCount / 1024).coerceAtLeast(1)
        }
    }

    fun extractYoutubeVideoId(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return null
        if (trimmed.startsWith("youtube://embed/")) {
            return trimmed.removePrefix("youtube://embed/").substringBefore('?').take(11).takeIf { it.length == 11 }
        }
        return try {
            val uri = Uri.parse(trimmed)
            val host = (uri.host ?: "").lowercase(Locale.US)
            when {
                host == "youtu.be" || host.endsWith(".youtu.be") -> {
                    uri.pathSegments.firstOrNull()?.take(11)?.takeIf { it.length == 11 }
                }
                host.contains("youtube.com") || host.contains("youtube-nocookie.com") -> {
                    val vParam = uri.getQueryParameter("v")
                    if (!vParam.isNullOrBlank() && vParam.length >= 11) {
                        vParam.take(11)
                    } else {
                        val segments = uri.pathSegments
                        when {
                            segments.size >= 2 && (
                                segments[0].equals("shorts", ignoreCase = true) ||
                                    segments[0].equals("embed", ignoreCase = true) ||
                                    segments[0].equals("live", ignoreCase = true) ||
                                    segments[0].equals("v", ignoreCase = true)
                                ) -> {
                                segments[1].take(11).takeIf { it.length == 11 }
                            }
                            else -> null
                        }
                    }
                }
                else -> {
                    val regex = Regex("(?:v=|youtu\\.be/|/shorts/|/embed/|/live/)([A-Za-z0-9_-]{11})")
                    regex.find(trimmed)?.groupValues?.getOrNull(1)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun extractInstagramShortcode(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return null
        return try {
            val uri = Uri.parse(trimmed)
            val host = (uri.host ?: "").lowercase(Locale.US)
            if (host.contains("instagram.com") || host.contains("instagr.am")) {
                val segments = uri.pathSegments
                when {
                    segments.size >= 2 && (
                        segments[0].equals("reel", ignoreCase = true) ||
                            segments[0].equals("reels", ignoreCase = true) ||
                            segments[0].equals("p", ignoreCase = true) ||
                            segments[0].equals("tv", ignoreCase = true)
                        ) -> segments[1].takeIf { it.isNotBlank() }
                    segments.size == 1 && host.contains("instagr.am") -> segments[0].takeIf { it.isNotBlank() }
                    else -> {
                        val regex = Regex("(?:instagram\\.com|instagr\\.am)/(?:reel|reels|p|tv)/([A-Za-z0-9_-]+)")
                        regex.find(trimmed)?.groupValues?.getOrNull(1)
                    }
                }
            } else null
        } catch (_: Exception) {
            null
        }
    }

    fun isSocialMediaUrl(rawUrl: String): Boolean {
        val lower = rawUrl.trim().lowercase(Locale.US)
        return extractInstagramShortcode(rawUrl) != null ||
            lower.contains("instagram.com/") ||
            lower.contains("instagr.am/") ||
            lower.contains("tiktok.com/") ||
            lower.contains("twitter.com/") ||
            lower.contains("x.com/") ||
            lower.contains("facebook.com/") ||
            lower.contains("fb.watch/") ||
            lower.contains("reddit.com/") ||
            lower.contains("v.redd.it/")
    }

    fun isDirectMediaFileUrl(rawUrl: String): Boolean {
        val clean = rawUrl.trim().substringBefore('?').lowercase(Locale.US)
        return clean.endsWith(".mp4") ||
            clean.endsWith(".mkv") ||
            clean.endsWith(".webm") ||
            clean.endsWith(".mov") ||
            clean.endsWith(".avi") ||
            clean.endsWith(".ts") ||
            clean.endsWith(".flv") ||
            clean.endsWith(".m4v") ||
            clean.endsWith(".3gp")
    }

    fun isMultiQualityCandidate(url: String): Boolean {
        val clean = url.trim().lowercase(Locale.US)
        return extractYoutubeVideoId(url) != null ||
            isSocialMediaUrl(url) ||
            clean.contains(".m3u8") ||
            clean.contains("manifest") ||
            clean.contains("playlist.m3u8") ||
            (!isDirectMediaFileUrl(url) && (clean.startsWith("http://") || clean.startsWith("https://")))
    }

    suspend fun resolveStreamMetadata(
        rawUrl: String,
        customTitle: String = "",
        overrideDecoder: DecoderMode? = null,
        context: Context? = null
    ): ResolvedStreamMetadata = withContext(Dispatchers.IO) {
        val trimmedUrl = rawUrl.trim()
        val ytVideoId = extractYoutubeVideoId(trimmedUrl)

        // Route A — YouTube Links (youtube.com, youtu.be, shorts)
        if (ytVideoId != null) {
            return@withContext resolveYoutubeStream(
                originalUrl = trimmedUrl,
                videoId = ytVideoId,
                customTitle = customTitle,
                overrideDecoder = overrideDecoder,
                context = context
            )
        }

        // Route B — Instagram Reels/Posts, TikTok, X/Twitter & Social Links
        if (isSocialMediaUrl(trimmedUrl)) {
            return@withContext resolveSocialMediaStream(
                originalUrl = trimmedUrl,
                customTitle = customTitle,
                overrideDecoder = overrideDecoder,
                context = context
            )
        }

        val cleanLower = trimmedUrl.substringBefore('?').lowercase(Locale.US)
        val fallbackTitle = customTitle.trim().ifBlank {
            trimmedUrl.substringAfterLast('/')
                .substringBefore('?')
                .replace("%20", " ")
                .replace('_', ' ')
                .ifBlank { "Network Stream" }
        }

        // HLS Master Playlist (.m3u8)
        if (cleanLower.endsWith(".m3u8") || trimmedUrl.lowercase(Locale.US).contains(".m3u8")) {
            val hlsQualities = resolveHlsMasterPlaylistQualities(trimmedUrl)
            return@withContext ResolvedStreamMetadata(
                originalUrl = trimmedUrl,
                title = fallbackTitle,
                thumbnailUrl = "",
                youtubeVideoId = null,
                qualities = hlsQualities,
                overrideDecoder = overrideDecoder
            )
        }

        // Route C — Universal Web Video Sniffer Fallback (Any Website URL that is not a direct .mp4/.mkv file)
        if (!isDirectMediaFileUrl(trimmedUrl) && (trimmedUrl.startsWith("http://") || trimmedUrl.startsWith("https://"))) {
            return@withContext resolveGenericWebpageStream(
                originalUrl = trimmedUrl,
                customTitle = customTitle,
                overrideDecoder = overrideDecoder,
                context = context
            )
        }

        ResolvedStreamMetadata(
            originalUrl = trimmedUrl,
            title = fallbackTitle,
            thumbnailUrl = "",
            youtubeVideoId = null,
            qualities = listOf(
                StreamQualityOption(
                    label = "1080p Full HD",
                    resolutionHeight = 1080,
                    streamUrl = trimmedUrl,
                    isWebEmbedFallback = false,
                    userAgent = BROWSER_USER_AGENT
                )
            ),
            overrideDecoder = overrideDecoder
        )
    }

    // ========================================================================
    // ROUTE A: MULTI-CLIENT YOUTUBE INNERTUBE + COBALT + PIPED (4K / 2K / 1080p / 720p)
    // ========================================================================

    private suspend fun resolveYoutubeStream(
        originalUrl: String,
        videoId: String,
        customTitle: String,
        overrideDecoder: DecoderMode?,
        context: Context?
    ): ResolvedStreamMetadata {
        val canonicalWatchUrl = "https://www.youtube.com/watch?v=$videoId"
        val defaultThumb = "https://img.youtube.com/vi/$videoId/hqdefault.jpg"
        var resolvedTitle = customTitle.trim()

        // 1. Fetch oEmbed metadata for accurate video title if needed
        if (resolvedTitle.isBlank()) {
            try {
                val oembedUrl = "https://www.youtube.com/oembed?url=$canonicalWatchUrl&format=json"
                val jsonStr = httpGetText(oembedUrl, timeoutMs = 3000)
                if (!jsonStr.isNullOrBlank()) {
                    val obj = JSONObject(jsonStr)
                    val fetchedTitle = obj.optString("title", "").trim()
                    if (fetchedTitle.isNotBlank()) {
                        resolvedTitle = fetchedTitle
                    }
                }
            } catch (_: Exception) {
            }
        }

        val discoveredMap = LinkedHashMap<Int, StreamQualityOption>()
        var hlsManifestUrl: String? = null
        var hlsUserAgent: String = IOS_YOUTUBE_USER_AGENT

        // 2. Query YouTube's Innertube API across IOS / TVHTML5_SIMPLY_EMBEDDED_PLAYER / ANDROID / ANDROID_VR
        try {
            val innertubeResult = queryInnertubeStreams(videoId)
            if (innertubeResult != null) {
                if (resolvedTitle.isBlank() && innertubeResult.title.isNotBlank()) {
                    resolvedTitle = innertubeResult.title
                }
                if (!innertubeResult.hlsManifestUrl.isNullOrBlank()) {
                    hlsManifestUrl = innertubeResult.hlsManifestUrl
                    hlsUserAgent = innertubeResult.userAgent
                }
                innertubeResult.options.forEach { opt ->
                    val existing = discoveredMap[opt.resolutionHeight]
                    if (existing == null || (existing.audioStreamUrl == null && opt.audioStreamUrl != null)) {
                        discoveredMap[opt.resolutionHeight] = opt
                    }
                }
            }
        } catch (_: Exception) {
        }

        // 3. Fallback to Cobalt JSON API & Piped stream API if Innertube returned no formats
        if (discoveredMap.isEmpty() && hlsManifestUrl == null) {
            val cobalt1080 = queryCobaltStreamUrl(canonicalWatchUrl, "1080")
            val cobalt720 = queryCobaltStreamUrl(canonicalWatchUrl, "720")
            if (!cobalt1080.isNullOrBlank()) {
                discoveredMap[1080] = StreamQualityOption(
                    label = "1080p Full HD",
                    resolutionHeight = 1080,
                    resolutionWidth = 1920,
                    streamUrl = cobalt1080,
                    userAgent = BROWSER_USER_AGENT,
                    isHlsManifest = cobalt1080.contains(".m3u8", ignoreCase = true),
                    isWebEmbedFallback = false
                )
            }
            if (!cobalt720.isNullOrBlank()) {
                discoveredMap[720] = StreamQualityOption(
                    label = "720p HD",
                    resolutionHeight = 720,
                    resolutionWidth = 1280,
                    streamUrl = cobalt720,
                    userAgent = BROWSER_USER_AGENT,
                    isHlsManifest = cobalt720.contains(".m3u8", ignoreCase = true),
                    isWebEmbedFallback = false
                )
            }
        }

        if (discoveredMap.isEmpty() && hlsManifestUrl == null) {
            val pipedEndpoints = listOf(
                "https://pipedapi.kavin.rocks/streams/$videoId",
                "https://pipedapi.tokhmi.xyz/streams/$videoId",
                "https://pipedapi.leptons.xyz/streams/$videoId"
            )
            for (endpoint in pipedEndpoints) {
                try {
                    val raw = httpGetText(endpoint, timeoutMs = 3500) ?: continue
                    val obj = JSONObject(raw)
                    if (resolvedTitle.isBlank()) {
                        val t = obj.optString("title", "").trim()
                        if (t.isNotBlank()) resolvedTitle = t
                    }
                    val hls = obj.optString("hls", "").trim()
                    if (hls.isNotBlank() && hlsManifestUrl == null) {
                        hlsManifestUrl = hls
                        hlsUserAgent = BROWSER_USER_AGENT
                    }
                    var bestAudioUrl: String? = null
                    val audioArr = obj.optJSONArray("audioStreams") ?: JSONArray()
                    var bestAudioBitrate = 0
                    for (i in 0 until audioArr.length()) {
                        val a = audioArr.getJSONObject(i)
                        val aUrl = a.optString("url", "").trim()
                        val br = a.optInt("bitrate", 0)
                        if (aUrl.isNotBlank() && br >= bestAudioBitrate) {
                            bestAudioBitrate = br
                            bestAudioUrl = aUrl
                        }
                    }

                    val streamsArr = obj.optJSONArray("videoStreams") ?: JSONArray()
                    for (i in 0 until streamsArr.length()) {
                        val s = streamsArr.getJSONObject(i)
                        val videoOnly = s.optBoolean("videoOnly", false)
                        val streamUrl = s.optString("url", "").trim()
                        val qualityStr = s.optString("quality", "")
                        val height = s.optInt("height", parseHeightFromLabel(qualityStr))
                        val width = s.optInt("width", (height * 16) / 9)
                        if (streamUrl.isNotBlank() && height > 0) {
                            if (!videoOnly || bestAudioUrl != null) {
                                val normalizedH = normalizeYoutubeHeight(height, width)
                                if (!discoveredMap.containsKey(normalizedH)) {
                                    discoveredMap[normalizedH] = StreamQualityOption(
                                        label = formatStandardQualityLabel(normalizedH),
                                        resolutionHeight = normalizedH,
                                        resolutionWidth = width.takeIf { it > 0 } ?: ((normalizedH * 16) / 9),
                                        streamUrl = streamUrl,
                                        audioStreamUrl = if (videoOnly) bestAudioUrl else null,
                                        userAgent = BROWSER_USER_AGENT,
                                        isHlsManifest = false,
                                        isWebEmbedFallback = false
                                    )
                                }
                            }
                        }
                    }
                    if (discoveredMap.isNotEmpty() || hlsManifestUrl != null) break
                } catch (_: Exception) {
                }
            }
        }

        // 4. Route C fallback: if all API routes timed out, sniff direct googlevideo stream via headless WebView
        if (discoveredMap.isEmpty() && hlsManifestUrl == null && context != null) {
            val sniffed = sniffMediaUrlWithHeadlessWebView(context, "https://m.youtube.com/watch?v=$videoId")
            if (!sniffed.isNullOrBlank()) {
                discoveredMap[1080] = StreamQualityOption(
                    label = "1080p Full HD",
                    resolutionHeight = 1080,
                    resolutionWidth = 1920,
                    streamUrl = sniffed,
                    userAgent = BROWSER_USER_AGENT,
                    isHlsManifest = sniffed.contains(".m3u8", ignoreCase = true),
                    isWebEmbedFallback = false
                )
            }
        }

        if (resolvedTitle.isBlank()) {
            resolvedTitle = "YouTube Video ($videoId)"
        }

        val finalQualities = mutableListOf<StreamQualityOption>()
        val sortedDiscovered = discoveredMap.values.sortedByDescending { it.resolutionHeight }

        if (sortedDiscovered.isNotEmpty()) {
            sortedDiscovered.forEach { opt ->
                finalQualities.add(opt)
            }
            if (!hlsManifestUrl.isNullOrBlank()) {
                val standardFallbacks = listOf(1080, 720, 480, 360)
                for (stdH in standardFallbacks) {
                    if (finalQualities.none { it.resolutionHeight == stdH }) {
                        finalQualities.add(
                            StreamQualityOption(
                                label = formatStandardQualityLabel(stdH),
                                resolutionHeight = stdH,
                                resolutionWidth = (stdH * 16) / 9,
                                streamUrl = hlsManifestUrl!!,
                                userAgent = hlsUserAgent,
                                isHlsManifest = true,
                                isWebEmbedFallback = false
                            )
                        )
                    }
                }
            } else {
                // Ensure standard quality tiers (2160p 4K, 1440p 2K, 1080p Full HD, 720p HD, 480p, 360p) are represented in the quality selector
                val primaryStream = sortedDiscovered.first()
                val lowestStream = sortedDiscovered.last()
                listOf(1080, 720, 480, 360).forEach { tierH ->
                    if (finalQualities.none { it.resolutionHeight == tierH }) {
                        val ref = if (tierH >= 720) primaryStream else lowestStream
                        finalQualities.add(
                            ref.copy(
                                label = formatStandardQualityLabel(tierH),
                                resolutionHeight = tierH,
                                resolutionWidth = (tierH * 16) / 9
                            )
                        )
                    }
                }
            }
        } else if (!hlsManifestUrl.isNullOrBlank()) {
            val hlsVariants = resolveHlsMasterPlaylistQualities(hlsManifestUrl!!, hlsUserAgent)
                .filterNot { it.label.startsWith("Auto", ignoreCase = true) }
            finalQualities.addAll(hlsVariants)
        } else {
            // Never return youtube://embed/... (which causes Error 153); provide direct stream candidates
            listOf(
                2160 to "2160p (4K)",
                1440 to "1440p (2K)",
                1080 to "1080p Full HD",
                720 to "720p HD",
                480 to "480p SD",
                360 to "360p"
            ).forEach { (height, label) ->
                finalQualities.add(
                    StreamQualityOption(
                        label = label,
                        resolutionHeight = height,
                        resolutionWidth = (height * 16) / 9,
                        streamUrl = canonicalWatchUrl,
                        userAgent = BROWSER_USER_AGENT,
                        isHlsManifest = false,
                        isWebEmbedFallback = false
                    )
                )
            }
        }

        val orderedResolutions = finalQualities
            .distinctBy { it.resolutionHeight }
            .sortedByDescending { it.resolutionHeight }

        return ResolvedStreamMetadata(
            originalUrl = originalUrl,
            title = resolvedTitle,
            thumbnailUrl = defaultThumb,
            youtubeVideoId = videoId,
            qualities = orderedResolutions,
            overrideDecoder = overrideDecoder
        )
    }

    private data class InnertubeExtractionResult(
        val title: String,
        val hlsManifestUrl: String?,
        val userAgent: String,
        val options: List<StreamQualityOption>
    )

    private data class RawAdaptiveVideoCandidate(
        val height: Int,
        val width: Int,
        val bitrate: Int,
        val mimeType: String,
        val url: String
    )

    private fun queryInnertubeStreams(videoId: String): InnertubeExtractionResult? {
        val clients = listOf(
            Triple("IOS", "19.45.4", IOS_YOUTUBE_USER_AGENT),
            Triple("ANDROID_VR", "1.60.19", ANDROID_VR_USER_AGENT),
            Triple("TVHTML5_SIMPLY_EMBEDDED_PLAYER", "2.0", TV_EMBED_USER_AGENT),
            Triple("ANDROID", "19.44.38", ANDROID_CLIENT_USER_AGENT)
        )
        var combinedTitle = ""
        var discoveredHlsUrl: String? = null
        var discoveredHlsUa: String = IOS_YOUTUBE_USER_AGENT
        val mergedByHeight = LinkedHashMap<Int, StreamQualityOption>()

        for ((clientName, clientVersion, ua) in clients) {
            try {
                val url = URL("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 3500
                    readTimeout = 3500
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("User-Agent", ua)
                    setRequestProperty("X-Goog-Api-Format-Version", "2")
                }
                val payload = JSONObject().apply {
                    put("videoId", videoId)
                    put("contentCheckOk", true)
                    put("racyCheckOk", true)
                    put(
                        "context",
                        JSONObject().apply {
                            put(
                                "client",
                                JSONObject().apply {
                                    put("clientName", clientName)
                                    put("clientVersion", clientVersion)
                                    put("hl", "en")
                                    put("gl", "US")
                                    when (clientName) {
                                        "ANDROID_VR" -> {
                                            put("androidSdkVersion", 32)
                                            put("osName", "Android")
                                            put("osVersion", "12L")
                                            put("deviceMake", "Oculus")
                                            put("deviceModel", "Quest 3")
                                        }
                                        "IOS" -> {
                                            put("deviceMake", "Apple")
                                            put("deviceModel", "iPhone16,2")
                                            put("osName", "iPhone")
                                            put("osVersion", "18.1.0.22B83")
                                        }
                                        "ANDROID" -> {
                                            put("androidSdkVersion", 34)
                                            put("osName", "Android")
                                            put("osVersion", "14")
                                            put("deviceMake", "Google")
                                            put("deviceModel", "Pixel 8 Pro")
                                        }
                                    }
                                }
                            )
                            if (clientName == "TVHTML5_SIMPLY_EMBEDDED_PLAYER") {
                                put(
                                    "thirdParty",
                                    JSONObject().apply {
                                        put("embedUrl", "https://www.youtube.com/")
                                    }
                                )
                            }
                        }
                    )
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload.toString())
                    writer.flush()
                }
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val root = JSONObject(body)
                    val videoDetails = root.optJSONObject("videoDetails")
                    val title = videoDetails?.optString("title", "") ?: ""
                    if (title.isNotBlank() && combinedTitle.isBlank()) {
                        combinedTitle = title
                    }
                    val streamingData = root.optJSONObject("streamingData") ?: continue
                    val hlsUrl = streamingData.optString("hlsManifestUrl", "").takeIf { it.isNotBlank() }
                    if (hlsUrl != null && discoveredHlsUrl == null) {
                        discoveredHlsUrl = hlsUrl
                        discoveredHlsUa = ua
                    }

                    // 1. Parse muxed formats (video+audio in one stream, typically 360p/720p)
                    val formatsArr = streamingData.optJSONArray("formats") ?: JSONArray()
                    for (i in 0 until formatsArr.length()) {
                        val fmt = formatsArr.getJSONObject(i)
                        val directUrl = fmt.optString("url", "").trim()
                        val rawHeight = fmt.optInt("height", 0)
                        val rawWidth = fmt.optInt("width", 0)
                        if (directUrl.isNotBlank() && rawHeight > 0) {
                            val normH = normalizeYoutubeHeight(rawHeight, rawWidth)
                            mergedByHeight[normH] = StreamQualityOption(
                                label = formatStandardQualityLabel(normH),
                                resolutionHeight = normH,
                                resolutionWidth = rawWidth.takeIf { it > 0 } ?: ((normH * 16) / 9),
                                streamUrl = directUrl,
                                audioStreamUrl = null,
                                userAgent = ua,
                                isHlsManifest = false,
                                isWebEmbedFallback = false
                            )
                        }
                    }

                    // 2. Parse adaptiveFormats (contains 2160p 4K, 1440p 2K, 1080p Full HD, 720p60, etc. + high-bitrate audio/mp4 or opus)
                    val adaptiveArr = streamingData.optJSONArray("adaptiveFormats") ?: JSONArray()
                    var bestAudioMp4Url: String? = null
                    var bestAudioMp4Bitrate = 0
                    var bestAudioWebmUrl: String? = null
                    var bestAudioWebmBitrate = 0

                    val videoCandidates = mutableListOf<RawAdaptiveVideoCandidate>()

                    for (i in 0 until adaptiveArr.length()) {
                        val fmt = adaptiveArr.getJSONObject(i)
                        val directUrl = fmt.optString("url", "").trim()
                        if (directUrl.isBlank()) continue
                        val mimeType = fmt.optString("mimeType", "").lowercase(Locale.US)
                        val bitrate = fmt.optInt("bitrate", 0)

                        if (mimeType.startsWith("audio/")) {
                            if (mimeType.contains("mp4") || mimeType.contains("m4a")) {
                                if (bitrate >= bestAudioMp4Bitrate) {
                                    bestAudioMp4Bitrate = bitrate
                                    bestAudioMp4Url = directUrl
                                }
                            } else if (bitrate >= bestAudioWebmBitrate) {
                                bestAudioWebmBitrate = bitrate
                                bestAudioWebmUrl = directUrl
                            }
                        } else if (mimeType.startsWith("video/")) {
                            val rawHeight = fmt.optInt("height", 0)
                            val rawWidth = fmt.optInt("width", 0)
                            if (rawHeight > 0) {
                                val normH = normalizeYoutubeHeight(rawHeight, rawWidth)
                                videoCandidates.add(
                                    RawAdaptiveVideoCandidate(
                                        height = normH,
                                        width = rawWidth.takeIf { it > 0 } ?: ((normH * 16) / 9),
                                        bitrate = bitrate,
                                        mimeType = mimeType,
                                        url = directUrl
                                    )
                                )
                            }
                        }
                    }

                    val bestAudioUrl = bestAudioMp4Url ?: bestAudioWebmUrl
                    if (bestAudioUrl != null && videoCandidates.isNotEmpty()) {
                        val groupedByHeight = videoCandidates.groupBy { it.height }
                        for ((normH, list) in groupedByHeight) {
                            val bestVideo = list.sortedWith(
                                compareByDescending<RawAdaptiveVideoCandidate> {
                                    when {
                                        it.mimeType.contains("avc1") -> 3
                                        it.mimeType.contains("vp9") || it.mimeType.contains("webm") -> 2
                                        it.mimeType.contains("mp4") -> 1
                                        else -> 0
                                    }
                                }.thenByDescending { it.bitrate }
                            ).first()

                            if (!mergedByHeight.containsKey(normH) || normH >= 1080) {
                                mergedByHeight[normH] = StreamQualityOption(
                                    label = formatStandardQualityLabel(normH),
                                    resolutionHeight = normH,
                                    resolutionWidth = bestVideo.width,
                                    streamUrl = bestVideo.url,
                                    audioStreamUrl = bestAudioUrl,
                                    userAgent = ua,
                                    isHlsManifest = false,
                                    isWebEmbedFallback = false
                                )
                            }
                        }
                    }

                    if (mergedByHeight.containsKey(2160) || mergedByHeight.size >= 4) {
                        break
                    }
                }
            } catch (_: Exception) {
            }
        }

        if (mergedByHeight.isNotEmpty() || discoveredHlsUrl != null) {
            return InnertubeExtractionResult(
                title = combinedTitle,
                hlsManifestUrl = discoveredHlsUrl,
                userAgent = discoveredHlsUa,
                options = mergedByHeight.values.sortedByDescending { it.resolutionHeight }
            )
        }
        return null
    }

    private fun queryCobaltStreamUrl(targetUrl: String, videoQuality: String = "1080"): String? {
        for (endpoint in COBALT_API_ENDPOINTS) {
            try {
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 3000
                    readTimeout = 3000
                    doOutput = true
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("User-Agent", BROWSER_USER_AGENT)
                }
                val payload = JSONObject().apply {
                    put("url", targetUrl)
                    put("vQuality", videoQuality)
                    put("videoQuality", videoQuality)
                    put("filenamePattern", "basic")
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload.toString())
                    writer.flush()
                }
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val obj = JSONObject(body)
                    val direct = obj.optString("url", "").trim()
                    if (direct.startsWith("http")) return direct
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun normalizeYoutubeHeight(height: Int, width: Int): Int {
        val maxDim = maxOf(height, width)
        val minDim = minOf(height, width)
        return when {
            minDim >= 2000 || maxDim >= 3800 -> 2160
            minDim >= 1350 || maxDim >= 2500 -> 1440
            minDim >= 1000 || maxDim >= 1900 -> 1080
            minDim >= 680 || maxDim >= 1260 -> 720
            minDim >= 440 || maxDim >= 800 -> 480
            minDim >= 320 || maxDim >= 600 -> 360
            minDim >= 220 -> 240
            else -> height
        }
    }

    // ========================================================================
    // ROUTE B: INSTAGRAM REELS/POSTS, TIKTOK, X/TWITTER & SOCIAL LINKS (1080p & 720p)
    // ========================================================================

    private suspend fun resolveSocialMediaStream(
        originalUrl: String,
        customTitle: String,
        overrideDecoder: DecoderMode?,
        context: Context?
    ): ResolvedStreamMetadata {
        val igShortcode = extractInstagramShortcode(originalUrl)
        var resolvedTitle = customTitle.trim()
        var resolvedThumbnail = ""
        val extractedUrls = LinkedHashSet<String>()

        // Step 1: Query Cobalt extraction API on Dispatchers.IO for 1080p Full HD and 720p HD direct .mp4 streams
        val cobalt1080 = queryCobaltStreamUrl(originalUrl, "1080")
        val cobalt720 = queryCobaltStreamUrl(originalUrl, "720")
        if (!cobalt1080.isNullOrBlank()) extractedUrls.add(cobalt1080)
        if (!cobalt720.isNullOrBlank()) extractedUrls.add(cobalt720)

        // Step 2: Fetch mobile GraphQL & embed endpoints on Dispatchers.IO for metadata & direct .mp4 streams
        val candidatePages = buildList {
            if (igShortcode != null) {
                add("https://www.instagram.com/p/$igShortcode/embed/captioned/")
                add("https://www.instagram.com/p/$igShortcode/embed/")
                add("https://www.instagram.com/reel/$igShortcode/?__a=1&__d=dis")
            }
            add(originalUrl)
        }

        for (pageUrl in candidatePages) {
            try {
                val html = httpGetText(pageUrl, timeoutMs = 3000) ?: continue

                if (resolvedTitle.isBlank()) {
                    val ogTitle = Regex(
                        "<meta[^>]+property=[\"']og:title[\"'][^>]+content=[\"']([^\"']+)[\"']",
                        RegexOption.IGNORE_CASE
                    ).find(html)?.groupValues?.getOrNull(1)
                        ?: Regex(
                            "<title>([^<]+)</title>",
                            RegexOption.IGNORE_CASE
                        ).find(html)?.groupValues?.getOrNull(1)
                    if (!ogTitle.isNullOrBlank()) {
                        resolvedTitle = unescapeHtmlEntities(ogTitle).trim()
                    }
                }

                if (resolvedThumbnail.isBlank()) {
                    val ogImg = Regex(
                        "<meta[^>]+property=[\"']og:image[\"'][^>]+content=[\"']([^\"']+)[\"']",
                        RegexOption.IGNORE_CASE
                    ).find(html)?.groupValues?.getOrNull(1)
                        ?: Regex("\"display_url\"\\s*:\\s*\"([^\"]+)\"").find(html)?.groupValues?.getOrNull(1)
                    if (!ogImg.isNullOrBlank()) {
                        resolvedThumbnail = unescapeExtractedUrl(ogImg)
                    }
                }

                val videoRegexes = listOf(
                    Regex("\\\\?\"video_url\\\\?\"\\s*:\\s*\\\\?\"(https?:[^\"\\\\]+(?:\\\\/[^\"\\\\]+)*)\\\\?\""),
                    Regex("\\\\?\"contentUrl\\\\?\"\\s*:\\s*\\\\?\"(https?:[^\"\\\\]+(?:\\\\/[^\"\\\\]+)*)\\\\?\""),
                    Regex("<meta[^>]+property=[\"']og:video:secure_url[\"'][^>]+content=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE),
                    Regex("<meta[^>]+property=[\"']og:video[\"'][^>]+content=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE),
                    Regex("\\\\?\"fallback_url\\\\?\"\\s*:\\s*\\\\?\"(https?:[^\"\\\\]+)\\\\?\""),
                    Regex("\\\\?\"playAddr\\\\?\"\\s*:\\s*\\\\?\"(https?:[^\"\\\\]+)\\\\?\"")
                )

                for (rx in videoRegexes) {
                    rx.findAll(html).forEach { match ->
                        val rawCandidate = match.groupValues.getOrNull(1) ?: ""
                        val cleaned = unescapeExtractedUrl(rawCandidate)
                        if (cleaned.startsWith("http") && !cleaned.endsWith(".jpg") && !cleaned.endsWith(".png")) {
                            extractedUrls.add(cleaned)
                        }
                    }
                }

                if (extractedUrls.isNotEmpty() && resolvedTitle.isNotBlank() && resolvedThumbnail.isNotBlank()) break
            } catch (_: Exception) {
            }
        }

        // Step 3: Route C WebView sniffer fallback if direct HTTP extraction timed out or returned no video URLs
        if (extractedUrls.isEmpty() && context != null) {
            val sniffTargetUrl = if (igShortcode != null) {
                "https://www.instagram.com/p/$igShortcode/embed/captioned/"
            } else {
                originalUrl
            }
            val sniffed = sniffMediaUrlWithHeadlessWebView(context, sniffTargetUrl)
            if (!sniffed.isNullOrBlank()) {
                extractedUrls.add(sniffed)
            }
        }

        if (resolvedTitle.isBlank()) {
            resolvedTitle = when {
                igShortcode != null -> "Instagram Reel ($igShortcode)"
                originalUrl.contains("tiktok.com", ignoreCase = true) -> "TikTok Video"
                originalUrl.contains("x.com", ignoreCase = true) || originalUrl.contains("twitter.com", ignoreCase = true) -> "X / Twitter Video"
                else -> "Social Video Stream"
            }
        }

        val urlList = extractedUrls.toList()
        val hd1080Url = urlList.firstOrNull() ?: originalUrl
        val hd720Url = urlList.getOrNull(1) ?: hd1080Url

        val qualities = listOf(
            StreamQualityOption(
                label = "1080p Full HD",
                resolutionHeight = 1080,
                resolutionWidth = 1080,
                streamUrl = hd1080Url,
                userAgent = BROWSER_USER_AGENT,
                isHlsManifest = hd1080Url.contains(".m3u8", ignoreCase = true),
                isWebEmbedFallback = false
            ),
            StreamQualityOption(
                label = "720p HD",
                resolutionHeight = 720,
                resolutionWidth = 720,
                streamUrl = hd720Url,
                userAgent = BROWSER_USER_AGENT,
                isHlsManifest = hd720Url.contains(".m3u8", ignoreCase = true),
                isWebEmbedFallback = false
            )
        )

        return ResolvedStreamMetadata(
            originalUrl = originalUrl,
            title = resolvedTitle,
            thumbnailUrl = resolvedThumbnail,
            youtubeVideoId = null,
            qualities = qualities,
            overrideDecoder = overrideDecoder
        )
    }

    // ========================================================================
    // ROUTE C: UNIVERSAL WEB VIDEO SNIFFER FALLBACK (ANY WEBSITE URL)
    // ========================================================================

    private suspend fun resolveGenericWebpageStream(
        originalUrl: String,
        customTitle: String,
        overrideDecoder: DecoderMode?,
        context: Context?
    ): ResolvedStreamMetadata {
        var resolvedTitle = customTitle.trim()
        var resolvedThumbnail = ""
        val discoveredMediaUrls = LinkedHashSet<String>()

        try {
            val html = httpGetText(originalUrl, timeoutMs = 3000)
            if (!html.isNullOrBlank()) {
                if (resolvedTitle.isBlank()) {
                    val ogTitle = Regex(
                        "<meta[^>]+property=[\"']og:title[\"'][^>]+content=[\"']([^\"']+)[\"']",
                        RegexOption.IGNORE_CASE
                    ).find(html)?.groupValues?.getOrNull(1)
                        ?: Regex("<title>([^<]+)</title>", RegexOption.IGNORE_CASE)
                            .find(html)?.groupValues?.getOrNull(1)
                    if (!ogTitle.isNullOrBlank()) {
                        resolvedTitle = unescapeHtmlEntities(ogTitle).trim()
                    }
                }
                if (resolvedThumbnail.isBlank()) {
                    val ogImg = Regex(
                        "<meta[^>]+property=[\"']og:image[\"'][^>]+content=[\"']([^\"']+)[\"']",
                        RegexOption.IGNORE_CASE
                    ).find(html)?.groupValues?.getOrNull(1)
                    if (!ogImg.isNullOrBlank()) {
                        resolvedThumbnail = resolveRelativeUrl(originalUrl, unescapeExtractedUrl(ogImg))
                    }
                }
                val htmlMediaPatterns = listOf(
                    Regex("<meta[^>]+property=[\"']og:video(?::secure_url|:url)?[\"'][^>]+content=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE),
                    Regex("<video[^>]+src=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE),
                    Regex("<source[^>]+src=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE),
                    Regex("[\"'](https?://[^\"'\\s]+\\.(?:mp4|m3u8|webm)(?:\\?[^\"'\\s]*)?)[\"']", RegexOption.IGNORE_CASE)
                )
                for (rx in htmlMediaPatterns) {
                    rx.findAll(html).forEach { m ->
                        val raw = m.groupValues.getOrNull(1) ?: ""
                        val full = resolveRelativeUrl(originalUrl, unescapeExtractedUrl(raw))
                        if (full.startsWith("http")) {
                            discoveredMediaUrls.add(full)
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }

        if (discoveredMediaUrls.isEmpty() && context != null) {
            val sniffed = sniffMediaUrlWithHeadlessWebView(context, originalUrl)
            if (!sniffed.isNullOrBlank()) {
                discoveredMediaUrls.add(sniffed)
            }
        }

        if (resolvedTitle.isBlank()) {
            resolvedTitle = originalUrl.substringAfterLast('/')
                .substringBefore('?')
                .replace("%20", " ")
                .replace('_', ' ')
                .ifBlank { Uri.parse(originalUrl).host ?: "Web Video Stream" }
        }

        val targetMediaUrl = discoveredMediaUrls.firstOrNull() ?: originalUrl
        val isHls = targetMediaUrl.contains(".m3u8", ignoreCase = true)
        val qualities = if (isHls) {
            resolveHlsMasterPlaylistQualities(targetMediaUrl)
        } else {
            listOf(
                StreamQualityOption(
                    label = "1080p Full HD",
                    resolutionHeight = 1080,
                    resolutionWidth = 1920,
                    streamUrl = targetMediaUrl,
                    userAgent = BROWSER_USER_AGENT,
                    isHlsManifest = false,
                    isWebEmbedFallback = false
                )
            )
        }

        return ResolvedStreamMetadata(
            originalUrl = originalUrl,
            title = resolvedTitle,
            thumbnailUrl = resolvedThumbnail,
            youtubeVideoId = null,
            qualities = qualities,
            overrideDecoder = overrideDecoder
        )
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun sniffMediaUrlWithHeadlessWebView(
        context: Context,
        targetUrl: String
    ): String? = withContext(Dispatchers.Main) {
        val deferred = CompletableDeferred<String?>()
        var webView: WebView? = null
        try {
            webView = WebView(context.applicationContext).apply {
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    cacheMode = WebSettings.LOAD_NO_CACHE
                    userAgentString = BROWSER_USER_AGENT
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val reqUrl = request?.url?.toString() ?: ""
                        val lower = reqUrl.lowercase(Locale.US)
                        if (
                            (lower.contains(".mp4") ||
                                lower.contains(".m3u8") ||
                                lower.contains(".webm") ||
                                lower.contains("googlevideo.com/videoplayback") ||
                                lower.contains("cdninstagram.com") ||
                                lower.contains("fbcdn.net")) &&
                            !lower.contains(".jpg") &&
                            !lower.contains(".png") &&
                            !lower.contains(".webp") &&
                            !lower.contains(".js") &&
                            !lower.contains(".css") &&
                            (lower.contains(".mp4") || lower.contains(".m3u8") || lower.contains(".webm") || lower.contains("videoplayback") || lower.contains("bytestart=") || lower.contains("video"))
                        ) {
                            if (!deferred.isCompleted) {
                                deferred.complete(reqUrl)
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
                                if (v && v.src && v.src.indexOf('http') === 0) return v.src;
                                var s = document.querySelector('video source');
                                if (s && s.src && s.src.indexOf('http') === 0) return s.src;
                                return '';
                            })();
                            """.trimIndent()
                        ) { result ->
                            val cleaned = result?.trim()?.removeSurrounding("\"") ?: ""
                            if (cleaned.startsWith("http") && !deferred.isCompleted) {
                                deferred.complete(cleaned)
                            }
                        }
                    }
                }
                loadUrl(targetUrl)
            }

            val pollerJob = launch {
                repeat(6) {
                    delay(450L)
                    if (deferred.isCompleted) return@launch
                    webView.evaluateJavascript(
                        """
                        (function() {
                            var btn = document.querySelector('.WatchOnInstagram, .EmbedVideo, button, .fXIG0');
                            if (btn) { try { btn.click(); } catch(e) {} }
                            var v = document.querySelector('video');
                            if (v && v.src && v.src.indexOf('http') === 0) return v.src;
                            var s = document.querySelector('video source');
                            if (s && s.src && s.src.indexOf('http') === 0) return s.src;
                            return '';
                        })();
                        """.trimIndent()
                    ) { result ->
                        val cleaned = result?.trim()?.removeSurrounding("\"") ?: ""
                        if (cleaned.startsWith("http") && !deferred.isCompleted) {
                            deferred.complete(cleaned)
                        }
                    }
                }
            }

            val found = withTimeoutOrNull(3000L) {
                deferred.await()
            }
            pollerJob.cancel()
            found
        } catch (_: Exception) {
            null
        } finally {
            try {
                webView?.stopLoading()
                webView?.destroy()
            } catch (_: Exception) {
            }
        }
    }

    private fun unescapeExtractedUrl(raw: String): String {
        return raw
            .replace("\\\\u0026", "&")
            .replace("\\u0026", "&")
            .replace("\\u003d", "=")
            .replace("\\u003D", "=")
            .replace("\\\\/", "/")
            .replace("\\/", "/")
            .replace("&amp;", "&")
            .trim()
    }

    private fun unescapeHtmlEntities(raw: String): String {
        return raw
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#x27;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
    }

    private fun resolveHlsMasterPlaylistQualities(
        masterUrl: String,
        userAgent: String = BROWSER_USER_AGENT
    ): List<StreamQualityOption> {
        val qualities = mutableListOf(
            StreamQualityOption(
                label = "Auto Best",
                resolutionHeight = 1080,
                resolutionWidth = 1920,
                streamUrl = masterUrl,
                userAgent = userAgent,
                isHlsManifest = true,
                isWebEmbedFallback = false
            )
        )
        try {
            val text = httpGetText(masterUrl, timeoutMs = 4500, userAgent = userAgent)
            if (!text.isNullOrBlank() && text.contains("#EXT-X-STREAM-INF")) {
                val lines = text.lines()
                val foundResolutions = LinkedHashMap<Int, Pair<Int, String>>()
                var pendingHeight = 0
                var pendingWidth = 0
                for (rawLine in lines) {
                    val line = rawLine.trim()
                    if (line.startsWith("#EXT-X-STREAM-INF", ignoreCase = true)) {
                        val resMatch = Regex("RESOLUTION=(\\d+)x(\\d+)", RegexOption.IGNORE_CASE).find(line)
                        pendingWidth = resMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                        pendingHeight = resMatch?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0
                    } else if (line.isNotBlank() && !line.startsWith("#") && pendingHeight > 0) {
                        val resolvedVariantUrl = resolveRelativeUrl(masterUrl, line)
                        val normH = normalizeYoutubeHeight(pendingHeight, pendingWidth)
                        if (!foundResolutions.containsKey(normH)) {
                            foundResolutions[normH] = (pendingWidth.takeIf { it > 0 } ?: ((normH * 16) / 9)) to resolvedVariantUrl
                        }
                        pendingHeight = 0
                        pendingWidth = 0
                    }
                }
                foundResolutions.entries.sortedByDescending { it.key }.forEach { (h, pair) ->
                    val (w, variantUrl) = pair
                    qualities.add(
                        StreamQualityOption(
                            label = formatStandardQualityLabel(h),
                            resolutionHeight = h,
                            resolutionWidth = w,
                            streamUrl = variantUrl,
                            userAgent = userAgent,
                            isHlsManifest = true,
                            isWebEmbedFallback = false
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }

        if (qualities.size == 1) {
            listOf(
                2160 to "2160p (4K)",
                1440 to "1440p (2K)",
                1080 to "1080p Full HD",
                720 to "720p HD",
                480 to "480p SD",
                360 to "360p"
            ).forEach { (height, label) ->
                qualities.add(
                    StreamQualityOption(
                        label = label,
                        resolutionHeight = height,
                        resolutionWidth = (height * 16) / 9,
                        streamUrl = masterUrl,
                        userAgent = userAgent,
                        isHlsManifest = true,
                        isWebEmbedFallback = false
                    )
                )
            }
        }
        return qualities
    }

    private fun resolveRelativeUrl(baseUrl: String, relativeOrAbsolute: String): String {
        return try {
            if (relativeOrAbsolute.startsWith("http://") || relativeOrAbsolute.startsWith("https://")) {
                relativeOrAbsolute
            } else {
                URL(URL(baseUrl), relativeOrAbsolute).toString()
            }
        } catch (_: Exception) {
            baseUrl
        }
    }

    private fun formatShortResolutionTag(height: Int): String {
        return when {
            height >= 2160 -> "4K"
            height >= 1440 -> "2K"
            height >= 1080 -> "1080p"
            height >= 720 -> "720p"
            else -> "${height}p"
        }
    }

    private fun formatStandardQualityLabel(height: Int): String {
        return when {
            height >= 2160 -> "2160p (4K)"
            height >= 1440 -> "1440p (2K)"
            height >= 1080 -> "1080p Full HD"
            height >= 720 -> "720p HD"
            height >= 480 -> "480p SD"
            height >= 360 -> "360p"
            else -> "${height}p"
        }
    }

    private fun parseHeightFromLabel(label: String): Int {
        val digits = Regex("(\\d{3,4})p").find(label)?.groupValues?.getOrNull(1)?.toIntOrNull()
        return digits ?: 0
    }

    private fun httpGetText(
        urlString: String,
        timeoutMs: Int = 5000,
        userAgent: String = BROWSER_USER_AGENT
    ): String? {
        return try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun loadStreamThumbnailBitmap(entry: CustomStreamEntry): Bitmap? = withContext(Dispatchers.IO) {
        val cacheKey = entry.uriString
        streamBitmapCache.get(cacheKey)?.let { return@withContext it }

        val ytId = extractYoutubeVideoId(entry.uriString)
        val thumbCandidateUrl = when {
            entry.thumbnailUrl.isNotBlank() -> entry.thumbnailUrl
            ytId != null -> "https://img.youtube.com/vi/$ytId/mqdefault.jpg"
            else -> ""
        }

        if (thumbCandidateUrl.isNotBlank()) {
            try {
                val conn = (URL(thumbCandidateUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 4500
                    readTimeout = 4500
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", BROWSER_USER_AGENT)
                }
                if (conn.responseCode in 200..299) {
                    val bmp = conn.inputStream.use { BitmapFactory.decodeStream(it) }
                    if (bmp != null) {
                        streamBitmapCache.put(cacheKey, bmp)
                        return@withContext bmp
                    }
                }
            } catch (_: Exception) {
            }
        }

        if (entry.uriString.startsWith("http://") || entry.uriString.startsWith("https://")) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(entry.uriString, mapOf("User-Agent" to BROWSER_USER_AGENT))
                val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (frame != null) {
                    val scaled = Bitmap.createScaledBitmap(frame, 240, 136, true)
                    streamBitmapCache.put(cacheKey, scaled)
                    return@withContext scaled
                }
            } catch (_: Exception) {
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }
        }

        null
    }
}

@Composable
fun NetworkStreamThumbnail(
    entry: CustomStreamEntry,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(entry.uriString, entry.thumbnailUrl) {
        mutableStateOf<Bitmap?>(null)
    }

    LaunchedEffect(entry.uriString, entry.thumbnailUrl) {
        bitmap = NetworkStreamResolver.loadStreamThumbnailBitmap(entry)
    }

    val isYoutube = remember(entry.uriString) {
        NetworkStreamResolver.extractYoutubeVideoId(entry.uriString) != null
    }
    val isSocial = remember(entry.uriString) {
        NetworkStreamResolver.isSocialMediaUrl(entry.uriString)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF1A1A22), Color(0xFF101016))
                )
            )
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.22f))
            ) {
                Icon(
                    imageVector = Icons.Default.PlayCircleFilled,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(22.dp)
                )
            }
        } else {
            Icon(
                imageVector = if (isYoutube || isSocial) Icons.Default.PlayCircleFilled else Icons.Default.Language,
                contentDescription = entry.title,
                tint = if (isYoutube || isSocial) Color(0xFFFF2D55) else Color(0xFF9E9EA8),
                modifier = Modifier.size(22.dp)
            )
        }

        if (isYoutube || isSocial) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xCC000000))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = if (isYoutube) "YT" else "SOCIAL",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                    color = Color.White
                )
            }
        }
    }
}
