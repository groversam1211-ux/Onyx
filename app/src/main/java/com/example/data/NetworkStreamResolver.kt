package com.example.data

import android.content.Context
import android.net.Uri
import com.example.model.DecoderMode
import com.example.model.ResolvedStreamMetadata
import com.example.model.StreamQualityOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * High-speed native Network Stream Engine for Onyx:
 * - Parallel Innertube extraction (`ANDROID_VR` 1.62.27 & `IOS` 20.03.02) for YouTube watch/shorts/embed/youtu.be links.
 * - Parallel `ddinstagram.com` TelegramBot + `/embed/captioned/` extraction for Instagram Reels/Posts.
 * - Accurate horizontal (16:9) & vertical (9:16 Reels/Shorts) short-edge resolution parser (`2160p 4K`, `1440p 2K`,
 *   `1080p Full HD`, `720p HD`, `480p`, `360p`), `requestHeaders` capture, and direct playable URL support.
 */
object NetworkStreamResolver {

    const val DEFAULT_STREAM_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36"

    const val ANDROID_VR_USER_AGENT =
        "com.google.android.apps.youtube.vr.oculus/1.62.27 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"

    const val IOS_YOUTUBE_USER_AGENT =
        "com.google.ios.youtube/20.03.02 (iPhone16,2; U; CPU iOS 18_2 like Mac OS X;)"

    private const val TELEGRAM_BOT_USER_AGENT = "TelegramBot (like TwitterBot)"

    private val YOUTUBE_ID_PATTERNS = listOf(
        Regex("(?:v=|youtu\\.be/|shorts/|embed/)([a-zA-Z0-9_-]{11})"),
        Regex(
            """(?:youtube\.com/watch\?(?:[^#]*&)?v=|m\.youtube\.com/watch\?(?:[^#]*&)?v=|youtu\.be/|youtube\.com/shorts/|m\.youtube\.com/shorts/|youtube\.com/embed/|youtube\.com/live/)([A-Za-z0-9_-]{11})""",
            RegexOption.IGNORE_CASE
        ),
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
                val id = match.groupValues[1].substringBefore('?').substringBefore('&').substringBefore('#')
                if (id.length == 11) return id
            }
        }
        return try {
            val uri = Uri.parse(trimmed)
            val host = uri.host?.lowercase(Locale.US) ?: ""
            when {
                host.contains("youtu.be") -> {
                    uri.pathSegments.firstOrNull()
                        ?.substringBefore('?')
                        ?.substringBefore('&')
                        ?.takeIf { it.length == 11 }
                }
                host.contains("youtube.com") -> {
                    uri.getQueryParameter("v")
                        ?.substringBefore('?')
                        ?.substringBefore('&')
                        ?.takeIf { it.length == 11 }
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun extractInstagramShortcode(url: String): String? {
        val match = INSTAGRAM_SHORTCODE_REGEX.find(url.trim())
        return match?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
    }

    fun isDirectPlayableMediaUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return false
        val lower = trimmed.lowercase(Locale.US)
        val pathOnly = lower.substringBefore('?').substringBefore('#')

        if (lower.contains("googlevideo.com/videoplayback") ||
            lower.contains("manifest.googlevideo.com") ||
            lower.contains("cdninstagram.com")
        ) {
            return true
        }

        if (extractYoutubeVideoId(trimmed) != null || extractInstagramShortcode(trimmed) != null) {
            return false
        }

        if (lower.contains("instagram.com/") ||
            lower.contains("instagr.am/") ||
            lower.contains("twitter.com/") ||
            lower.contains("x.com/") ||
            lower.contains("tiktok.com/") ||
            lower.contains("vimeo.com/") ||
            lower.contains("dailymotion.com/") ||
            lower.contains("twitch.tv/") ||
            lower.contains("facebook.com/") ||
            lower.contains("fb.watch/")
        ) {
            return false
        }

        return pathOnly.endsWith(".mp4") ||
            pathOnly.endsWith(".m3u8") ||
            pathOnly.endsWith(".webm") ||
            pathOnly.endsWith(".mkv") ||
            pathOnly.endsWith(".mov") ||
            pathOnly.endsWith(".ts") ||
            pathOnly.endsWith(".mpd")
    }

    fun isMultiQualityCandidate(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return false
        return !isDirectPlayableMediaUrl(trimmed)
    }

    suspend fun resolveStream(
        rawUrl: String,
        customTitle: String = "",
        overrideDecoder: DecoderMode? = null,
        context: Context? = null
    ): ResolvedStreamMetadata = withContext(Dispatchers.IO) {
        val trimmedUrl = rawUrl.trim()
        val ytId = extractYoutubeVideoId(trimmedUrl)
        val igShortcode = extractInstagramShortcode(trimmedUrl)

        if (ytId != null) {
            val ytResolved = extractYoutubeViaInnertube(
                videoId = ytId,
                originalUrl = trimmedUrl,
                customTitle = customTitle,
                overrideDecoder = overrideDecoder
            )
            if (ytResolved != null && ytResolved.qualities.isNotEmpty()) {
                return@withContext ytResolved
            }
        }

        if (igShortcode != null) {
            val igResolved = extractInstagramViaEmbedAndBot(
                shortcode = igShortcode,
                originalUrl = trimmedUrl,
                customTitle = customTitle,
                overrideDecoder = overrideDecoder
            )
            if (igResolved != null && igResolved.qualities.isNotEmpty()) {
                return@withContext igResolved
            }
        }

        val fallbackQualities = if (isDirectPlayableMediaUrl(trimmedUrl)) {
            val isHls = trimmedUrl.contains(".m3u8", ignoreCase = true)
            val isWebm = trimmedUrl.substringBefore('?').endsWith(".webm", ignoreCase = true)
            listOf(
                StreamQualityOption(
                    label = if (isHls) "HLS Stream" else "Direct Stream",
                    resolutionHeight = 1080,
                    resolutionWidth = 1920,
                    streamUrl = trimmedUrl,
                    userAgent = DEFAULT_STREAM_USER_AGENT,
                    isHlsManifest = isHls,
                    mimeType = when {
                        isHls -> "application/x-mpegURL"
                        isWebm -> "video/webm"
                        else -> "video/mp4"
                    },
                    originalWebUrl = trimmedUrl
                )
            )
        } else {
            emptyList()
        }

        ResolvedStreamMetadata(
            originalUrl = trimmedUrl,
            title = customTitle.trim().ifBlank { "Network Stream" },
            thumbnailUrl = if (ytId != null) "https://i.ytimg.com/vi/$ytId/hqdefault.jpg" else "",
            youtubeVideoId = ytId,
            qualities = fallbackQualities,
            overrideDecoder = overrideDecoder
        )
    }

    private suspend fun extractYoutubeViaInnertube(
        videoId: String,
        originalUrl: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? = coroutineScope {
        val vrDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(4_500L) {
                queryYoutubeInnertubeClient(
                    videoId = videoId,
                    clientName = "ANDROID_VR",
                    clientVersion = "1.62.27",
                    clientIdHeader = "28",
                    userAgent = ANDROID_VR_USER_AGENT,
                    deviceMake = "Oculus",
                    deviceModel = "Quest 3",
                    osName = "Android",
                    osVersion = "12L",
                    androidSdkVersion = 32,
                    originalUrl = originalUrl,
                    customTitle = customTitle,
                    overrideDecoder = overrideDecoder
                )
            }
        }
        val iosDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(4_500L) {
                queryYoutubeInnertubeClient(
                    videoId = videoId,
                    clientName = "IOS",
                    clientVersion = "20.03.02",
                    clientIdHeader = "5",
                    userAgent = IOS_YOUTUBE_USER_AGENT,
                    deviceMake = "Apple",
                    deviceModel = "iPhone16,2",
                    osName = "iPhone",
                    osVersion = "18.2.22C152",
                    androidSdkVersion = null,
                    originalUrl = originalUrl,
                    customTitle = customTitle,
                    overrideDecoder = overrideDecoder
                )
            }
        }

        val vrRes = vrDeferred.await()
        if (vrRes != null && vrRes.qualities.isNotEmpty()) {
            iosDeferred.cancel()
            return@coroutineScope vrRes
        }
        val iosRes = iosDeferred.await()
        if (iosRes != null && iosRes.qualities.isNotEmpty()) {
            return@coroutineScope iosRes
        }
        null
    }

    private fun queryYoutubeInnertubeClient(
        videoId: String,
        clientName: String,
        clientVersion: String,
        clientIdHeader: String,
        userAgent: String,
        deviceMake: String,
        deviceModel: String,
        osName: String,
        osVersion: String,
        androidSdkVersion: Int?,
        originalUrl: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? {
        var conn: HttpURLConnection? = null
        return try {
            val endpoint = URL("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            conn = (endpoint.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 4_000
                readTimeout = 4_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("X-YouTube-Client-Name", clientIdHeader)
                setRequestProperty("X-YouTube-Client-Version", clientVersion)
                setRequestProperty("Origin", "https://www.youtube.com")
            }

            val clientObj = JSONObject().apply {
                put("clientName", clientName)
                put("clientVersion", clientVersion)
                put("deviceMake", deviceMake)
                put("deviceModel", deviceModel)
                put("osName", osName)
                put("osVersion", osVersion)
                if (androidSdkVersion != null) {
                    put("androidSdkVersion", androidSdkVersion)
                }
                put("hl", "en")
                put("gl", "US")
            }
            val payload = JSONObject().apply {
                put("videoId", videoId)
                put("context", JSONObject().put("client", clientObj))
                put("contentCheckOk", true)
                put("racyCheckOk", true)
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            if (conn.responseCode !in 200..299) return null
            val responseText = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            val root = JSONObject(responseText)
            val videoDetails = root.optJSONObject("videoDetails")
            val streamingData = root.optJSONObject("streamingData") ?: return null

            val title = customTitle.trim().ifBlank {
                videoDetails?.optString("title")?.takeIf { it.isNotBlank() } ?: "YouTube Stream"
            }
            val author = videoDetails?.optString("author").orEmpty()
            val durationSec = videoDetails?.optString("lengthSeconds")?.toLongOrNull() ?: 0L

            val formatsArr = streamingData.optJSONArray("formats")
            val adaptiveArr = streamingData.optJSONArray("adaptiveFormats")
            val hlsManifestUrl = streamingData.optString("hlsManifestUrl", "")

            // Find best audio stream from adaptiveFormats (prefer itag 140 m4a, then 251 opus/webm)
            var bestAudioUrl: String? = null
            var bestAudioMime = "audio/mp4"
            var bestAudioScore = -1
            if (adaptiveArr != null) {
                for (i in 0 until adaptiveArr.length()) {
                    val item = adaptiveArr.optJSONObject(i) ?: continue
                    val mime = item.optString("mimeType", "")
                    val url = item.optString("url", "")
                    if (url.isBlank() || !mime.startsWith("audio/", ignoreCase = true)) continue
                    val itag = item.optInt("itag", 0)
                    val bitrate = item.optInt("bitrate", 0)
                    val score = when (itag) {
                        140 -> 1_000_000 + bitrate
                        251 -> 900_000 + bitrate
                        else -> bitrate
                    }
                    if (score > bestAudioScore) {
                        bestAudioScore = score
                        bestAudioUrl = url
                        bestAudioMime = if (mime.contains("webm", ignoreCase = true)) "audio/webm" else "audio/mp4"
                    }
                }
            }

            data class ParsedYtVideo(
                val height: Int,
                val width: Int,
                val fps: Int,
                val url: String,
                val mimeType: String,
                val hasMuxedAudio: Boolean,
                val bitrate: Int
            )

            val parsedVideos = mutableListOf<ParsedYtVideo>()

            if (formatsArr != null) {
                for (i in 0 until formatsArr.length()) {
                    val item = formatsArr.optJSONObject(i) ?: continue
                    val url = item.optString("url", "")
                    if (url.isBlank()) continue
                    val w = item.optInt("width", 0)
                    val h = item.optInt("height", 0)
                    val shortEdge = if (w > 0 && h > 0) minOf(w, h) else maxOf(w, h)
                    val bucket = normalizeResolutionBucket(shortEdge)
                    if (bucket <= 0) continue
                    val mime = item.optString("mimeType", "video/mp4")
                    parsedVideos.add(
                        ParsedYtVideo(
                            height = bucket,
                            width = maxOf(w, h).coerceAtLeast((bucket * 16) / 9),
                            fps = item.optInt("fps", 30),
                            url = url,
                            mimeType = if (mime.contains("webm", ignoreCase = true)) "video/webm" else "video/mp4",
                            hasMuxedAudio = true,
                            bitrate = item.optInt("bitrate", 0)
                        )
                    )
                }
            }

            if (adaptiveArr != null && !bestAudioUrl.isNullOrBlank()) {
                for (i in 0 until adaptiveArr.length()) {
                    val item = adaptiveArr.optJSONObject(i) ?: continue
                    val mime = item.optString("mimeType", "")
                    val url = item.optString("url", "")
                    if (url.isBlank() || !mime.startsWith("video/", ignoreCase = true)) continue
                    val w = item.optInt("width", 0)
                    val h = item.optInt("height", 0)
                    val shortEdge = if (w > 0 && h > 0) minOf(w, h) else maxOf(w, h)
                    val bucket = normalizeResolutionBucket(shortEdge)
                    if (bucket <= 0) continue
                    parsedVideos.add(
                        ParsedYtVideo(
                            height = bucket,
                            width = maxOf(w, h).coerceAtLeast((bucket * 16) / 9),
                            fps = item.optInt("fps", 30),
                            url = url,
                            mimeType = if (mime.contains("webm", ignoreCase = true)) "video/webm" else "video/mp4",
                            hasMuxedAudio = false,
                            bitrate = item.optInt("bitrate", 0)
                        )
                    )
                }
            }

            val reqHeaders = mapOf("User-Agent" to userAgent)
            val qualities = mutableListOf<StreamQualityOption>()

            for ((bucketHeight, listForHeight) in parsedVideos.groupBy { it.height }.entries.sortedByDescending { it.key }) {
                val chosen = listForHeight.maxWithOrNull(
                    compareBy<ParsedYtVideo>(
                        { if (it.hasMuxedAudio) 1 else 0 },
                        { if (it.mimeType == "video/mp4") 1 else 0 },
                        { it.fps },
                        { it.bitrate }
                    )
                ) ?: continue

                qualities.add(
                    StreamQualityOption(
                        label = formatQualityLabel(bucketHeight, chosen.fps),
                        resolutionHeight = bucketHeight,
                        resolutionWidth = chosen.width,
                        streamUrl = chosen.url,
                        audioStreamUrl = if (chosen.hasMuxedAudio) null else bestAudioUrl,
                        userAgent = userAgent,
                        isHlsManifest = false,
                        mimeType = chosen.mimeType,
                        audioMimeType = bestAudioMime,
                        fps = chosen.fps,
                        requestHeaders = reqHeaders,
                        originalWebUrl = originalUrl
                    )
                )
            }

            if (hlsManifestUrl.isNotBlank()) {
                qualities.add(
                    StreamQualityOption(
                        label = if (qualities.isEmpty()) "1080p Auto HLS" else "Auto HLS Adaptive",
                        resolutionHeight = if (qualities.isEmpty()) 1080 else 0,
                        resolutionWidth = 1920,
                        streamUrl = hlsManifestUrl,
                        audioStreamUrl = null,
                        userAgent = userAgent,
                        isHlsManifest = true,
                        mimeType = "application/x-mpegURL",
                        requestHeaders = reqHeaders,
                        originalWebUrl = originalUrl
                    )
                )
            }

            if (qualities.isEmpty()) return null

            ResolvedStreamMetadata(
                originalUrl = originalUrl,
                title = title,
                thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                youtubeVideoId = videoId,
                qualities = qualities,
                overrideDecoder = overrideDecoder,
                author = author,
                durationSec = durationSec
            )
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private suspend fun extractInstagramViaEmbedAndBot(
        shortcode: String,
        originalUrl: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? = coroutineScope {
        val ddDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(4_000L) {
                fetchDdInstagramMp4(shortcode)
            }
        }
        val embedDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(4_000L) {
                fetchInstagramEmbedMp4(shortcode)
            }
        }

        val mp4Url = ddDeferred.await() ?: embedDeferred.await() ?: return@coroutineScope null
        val headers = mapOf(
            "User-Agent" to DEFAULT_STREAM_USER_AGENT,
            "Referer" to "https://www.instagram.com/"
        )

        val qualities = listOf(
            StreamQualityOption(
                label = "1080p Full HD",
                resolutionHeight = 1080,
                resolutionWidth = 1080,
                streamUrl = mp4Url,
                userAgent = DEFAULT_STREAM_USER_AGENT,
                isHlsManifest = false,
                mimeType = "video/mp4",
                requestHeaders = headers,
                originalWebUrl = originalUrl
            ),
            StreamQualityOption(
                label = "720p HD",
                resolutionHeight = 720,
                resolutionWidth = 720,
                streamUrl = mp4Url,
                userAgent = DEFAULT_STREAM_USER_AGENT,
                isHlsManifest = false,
                mimeType = "video/mp4",
                requestHeaders = headers,
                originalWebUrl = originalUrl
            )
        )

        ResolvedStreamMetadata(
            originalUrl = originalUrl,
            title = customTitle.trim().ifBlank { "Instagram Reel ($shortcode)" },
            thumbnailUrl = "",
            youtubeVideoId = null,
            qualities = qualities,
            overrideDecoder = overrideDecoder
        )
    }

    private fun fetchDdInstagramMp4(shortcode: String): String? {
        val endpoints = listOf(
            "https://www.ddinstagram.com/p/$shortcode",
            "https://ddinstagram.com/reel/$shortcode"
        )
        val ogVideoRegex = Regex(
            """<meta\s+(?:property|name)=["'](?:og:video|og:video:secure_url|twitter:player:stream)["']\s+content=["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        )
        for (urlStr in endpoints) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = true
                    connectTimeout = 3_500
                    readTimeout = 3_500
                    setRequestProperty("User-Agent", TELEGRAM_BOT_USER_AGENT)
                }
                if (conn.responseCode in 200..299) {
                    val html = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
                    val match = ogVideoRegex.find(html)
                    val videoUrl = match?.groupValues?.getOrNull(1)
                        ?.replace("&amp;", "&")
                        ?.trim()
                    if (!videoUrl.isNullOrBlank() && videoUrl.startsWith("http")) {
                        return videoUrl
                    }
                }
            } catch (_: Exception) {
            } finally {
                conn?.disconnect()
            }
        }
        return null
    }

    private fun fetchInstagramEmbedMp4(shortcode: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL("https://www.instagram.com/p/$shortcode/embed/captioned/")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 3_500
                readTimeout = 3_500
                setRequestProperty("User-Agent", DEFAULT_STREAM_USER_AGENT)
            }
            if (conn.responseCode !in 200..299) return null
            val html = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            val videoUrlRegex = Regex(""""video_url"\s*:\s*"([^"]+)"""")
            val rawMatch = videoUrlRegex.find(html)?.groupValues?.getOrNull(1) ?: return null
            rawMatch
                .replace("\\u0026", "&")
                .replace("\\/", "/")
                .replace("&amp;", "&")
                .trim()
                .takeIf { it.startsWith("http") }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun normalizeResolutionBucket(rawShortEdge: Int): Int {
        return when {
            rawShortEdge >= 1900 -> 2160
            rawShortEdge in 1260..1899 -> 1440
            rawShortEdge in 900..1259 -> 1080
            rawShortEdge in 600..899 -> 720
            rawShortEdge in 420..599 -> 480
            rawShortEdge in 300..419 -> 360
            rawShortEdge in 200..299 -> 240
            rawShortEdge in 100..199 -> 144
            else -> 0
        }
    }

    private fun formatQualityLabel(height: Int, fps: Int): String {
        val fpsSuffix = if (fps >= 50) " ${fps}fps" else ""
        return when {
            height >= 2160 -> "2160p 4K$fpsSuffix"
            height >= 1440 -> "1440p 2K$fpsSuffix"
            height >= 1080 -> "1080p Full HD$fpsSuffix"
            height >= 720 -> "720p HD$fpsSuffix"
            else -> "${height}p$fpsSuffix"
        }
    }
}
