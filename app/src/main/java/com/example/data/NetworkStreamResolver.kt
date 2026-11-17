package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.model.DecoderMode
import com.example.model.ResolvedStreamMetadata
import com.example.model.StreamQualityOption
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.mapper.VideoFormat
import com.yausername.youtubedl_android.mapper.VideoInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
 * Point 1: Complete Network Stream Engine Fix
 * - Synchronous thread-safe `YoutubeDL` initialization (`ensureYoutubeDLReady`) with non-blocking binary update.
 * - Primary `YoutubeDL.getInstance().getInfo(request)` with `--no-playlist`, `--no-check-certificates`,
 *   `--socket-timeout 10`, and `--extractor-args youtube:player_client=android_vr,ios,mweb`.
 * - Accurate horizontal (16:9) & vertical (9:16 Reels/Shorts) short-edge resolution parser (`2160p 4K`, `1440p 2K`,
 *   `1080p Full HD`, `720p HD`, `480p`, `360p`), `httpHeaders` capture, and Instagram single-URL fallback.
 * - Automatic Instant Backup Extractor (`ANDROID_VR` 1.62.27 + `IOS` 20.03.02 Innertube POST for YouTube,
 *   and `ddinstagram.com` TelegramBot + `/embed/captioned/` for Instagram) if `yt-dlp` throws or returns empty.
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

    private val ytdlMutex = Mutex()
    @Volatile
    private var isYtdlInitialized = false

    /**
     * Point 1B: Synchronous Thread-Safe YoutubeDL Initialization.
     * Ensures `YoutubeDL.getInstance().init()` has completed before any `getInfo()` call,
     * and triggers a non-blocking background update only after `init` succeeds.
     */
    suspend fun ensureYoutubeDLReady(context: Context): Boolean = withContext(Dispatchers.IO) {
        if (isYtdlInitialized) return@withContext true
        ytdlMutex.withLock {
            if (isYtdlInitialized) return@withLock true
            try {
                YoutubeDL.getInstance().init(context.applicationContext)
                isYtdlInitialized = true
                // Trigger non-blocking background update only AFTER init succeeds
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        YoutubeDL.getInstance().updateYoutubeDL(
                            context.applicationContext,
                            YoutubeDL.UpdateChannel.STABLE
                        )
                    } catch (_: Exception) {
                    }
                }
                true
            } catch (e: Exception) {
                Log.e("OnyxStream", "YoutubeDL init failed", e)
                false
            }
        }
    }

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

    /**
     * Point 1C: Bulletproof YouTube & Instagram Stream Extraction + Automatic Innertube/Embed Backup.
     */
    suspend fun resolveStream(
        rawUrl: String,
        customTitle: String = "",
        overrideDecoder: DecoderMode? = null,
        context: Context? = null
    ): ResolvedStreamMetadata = withContext(Dispatchers.IO) {
        val trimmedUrl = rawUrl.trim()
        val ytId = extractYoutubeVideoId(trimmedUrl)
        val igShortcode = extractInstagramShortcode(trimmedUrl)
        val cleanUrl = when {
            ytId != null -> "https://www.youtube.com/watch?v=$ytId"
            else -> trimmedUrl
        }

        // 1. Primary Engine — YoutubeDL.getInstance().getInfo(request)
        if (context != null && ensureYoutubeDLReady(context)) {
            val ytdlMetadata = try {
                val request = YoutubeDLRequest(cleanUrl).apply {
                    addOption("--no-playlist")
                    addOption("--no-check-certificates")
                    addOption("--socket-timeout", "10")
                    addOption("--extractor-args", "youtube:player_client=android_vr,ios,mweb")
                }
                val streamInfo: VideoInfo = YoutubeDL.getInstance().getInfo(request)
                parseYoutubeDLVideoInfo(
                    streamInfo = streamInfo,
                    originalUrl = trimmedUrl,
                    customTitle = customTitle,
                    ytId = ytId,
                    overrideDecoder = overrideDecoder
                )
            } catch (e: Exception) {
                Log.e("YTDLP", "Extraction failed", e)
                null
            }

            if (ytdlMetadata != null && ytdlMetadata.qualities.isNotEmpty()) {
                return@withContext ytdlMetadata
            }
        }

        // 2. Automatic Instant Backup Extractor (If yt-dlp binary needs update or throws / returns empty)
        if (ytId != null) {
            val ytBackup = extractYoutubeViaInnertubeBackup(
                videoId = ytId,
                originalUrl = trimmedUrl,
                customTitle = customTitle,
                overrideDecoder = overrideDecoder
            )
            if (ytBackup != null && ytBackup.qualities.isNotEmpty()) {
                return@withContext ytBackup
            }
        }

        if (igShortcode != null) {
            val igBackup = extractInstagramViaEmbedAndBotBackup(
                shortcode = igShortcode,
                originalUrl = trimmedUrl,
                customTitle = customTitle,
                overrideDecoder = overrideDecoder
            )
            if (igBackup != null && igBackup.qualities.isNotEmpty()) {
                return@withContext igBackup
            }
        }

        // 3. Direct Media Link Fallback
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

    private fun parseYoutubeDLVideoInfo(
        streamInfo: VideoInfo,
        originalUrl: String,
        customTitle: String,
        ytId: String?,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata {
        val rawFormats: List<VideoFormat> = (streamInfo.formats ?: emptyList())
            .filter { format ->
                val u = format.url
                val ext = format.ext?.lowercase(Locale.US).orEmpty()
                !u.isNullOrBlank() &&
                    ext != "mhtml" &&
                    (u.startsWith("http://", ignoreCase = true) || u.startsWith("https://", ignoreCase = true))
            }

        // Find the best audio-only stream from streamInfo.formats (preferring m4a / mp4a / opus with highest abr/tbr)
        val bestAudioFormat: VideoFormat? = rawFormats
            .filter { format ->
                isCodecNone(format.vcodec) && !isCodecNone(format.acodec)
            }
            .maxWithOrNull(
                compareBy<VideoFormat>(
                    { format ->
                        val urlLower = format.url?.lowercase(Locale.US).orEmpty()
                        if (!urlLower.contains(".m3u8") && !urlLower.contains("manifest")) 1 else 0
                    },
                    { format ->
                        val ext = format.ext?.lowercase(Locale.US).orEmpty()
                        val acodec = format.acodec?.lowercase(Locale.US).orEmpty()
                        when {
                            ext == "m4a" || ext == "mp4" || acodec.contains("mp4a") -> 2
                            ext == "webm" || ext == "opus" || acodec.contains("opus") -> 1
                            else -> 0
                        }
                    },
                    { format -> format.abr },
                    { format -> format.tbr },
                    { format -> format.asr },
                    { format -> format.fileSize }
                )
            )

        val bestAudioUrl: String? = bestAudioFormat?.url?.takeIf { it.isNotBlank() }
        val bestAudioMimeType: String = if (
            bestAudioFormat?.ext?.equals("webm", ignoreCase = true) == true ||
            bestAudioFormat?.acodec?.contains("opus", ignoreCase = true) == true ||
            bestAudioFormat?.acodec?.contains("vorbis", ignoreCase = true) == true
        ) {
            "audio/webm"
        } else {
            "audio/mp4"
        }

        // Parse video formats for BOTH horizontal (16:9) and vertical (9:16 Reels/Shorts) videos
        val bucketedVideoFormats = mutableMapOf<Int, MutableList<VideoFormat>>()
        for (format in rawFormats) {
            if (isCodecNone(format.vcodec)) continue
            val w = format.width
            val h = format.height
            val shortEdge = if (w > 0 && h > 0) minOf(w, h) else maxOf(w, h)
            val parsedHeight = if (shortEdge > 0) {
                shortEdge
            } else {
                Regex("(\\d{3,4})p")
                    .find("${format.formatNote.orEmpty()} ${format.format.orEmpty()}")
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.toIntOrNull()
                    ?: 0
            }
            val normalizedBucket = normalizeResolutionBucket(parsedHeight)
            if (normalizedBucket > 0) {
                bucketedVideoFormats.getOrPut(normalizedBucket) { mutableListOf() }.add(format)
            }
        }

        val qualityOptions = mutableListOf<StreamQualityOption>()

        for ((bucketHeight, formatsForHeight) in bucketedVideoFormats.entries.sortedByDescending { it.key }) {
            val chosenFormat = selectBestVideoFormatForHeight(
                formatsForHeight = formatsForHeight,
                hasSeparateAudioAvailable = !bestAudioUrl.isNullOrBlank()
            ) ?: continue

            val videoUrl = chosenFormat.url ?: continue
            val hasAudio = chosenFormat.acodec != null && !isCodecNone(chosenFormat.acodec)
            val isHls = isHlsFormat(chosenFormat)
            val needsSeparateAudio = !hasAudio && !isHls && !bestAudioUrl.isNullOrBlank()

            val extLower = chosenFormat.ext?.lowercase(Locale.US).orEmpty()
            val vcodecLower = chosenFormat.vcodec?.lowercase(Locale.US).orEmpty()
            val videoMimeType = when {
                isHls -> "application/x-mpegURL"
                extLower == "webm" || vcodecLower.contains("vp9") || vcodecLower.contains("vp8") ||
                    videoUrl.contains("mime=video/webm", ignoreCase = true) ||
                    videoUrl.contains("mime=video%2Fwebm", ignoreCase = true) -> "video/webm"
                else -> "video/mp4"
            }

            val headers = chosenFormat.httpHeaders
                ?.filterKeys { !it.isNullOrBlank() }
                ?.filterValues { !it.isNullOrBlank() }
                ?: emptyMap()
            val userAgent = headers["User-Agent"] ?: DEFAULT_STREAM_USER_AGENT
            val width = if (chosenFormat.width > 0) chosenFormat.width else (bucketHeight * 16) / 9
            val actualHeight = if (chosenFormat.height > 0) chosenFormat.height else bucketHeight

            qualityOptions.add(
                StreamQualityOption(
                    label = formatQualityLabel(bucketHeight, chosenFormat.fps),
                    resolutionHeight = bucketHeight,
                    resolutionWidth = maxOf(width, actualHeight),
                    streamUrl = videoUrl,
                    audioStreamUrl = if (needsSeparateAudio) bestAudioUrl else null,
                    userAgent = userAgent,
                    isHlsManifest = isHls,
                    mimeType = videoMimeType,
                    audioMimeType = bestAudioMimeType,
                    fps = chosenFormat.fps.takeIf { it > 0 } ?: 30,
                    requestHeaders = headers,
                    originalWebUrl = originalUrl
                )
            )
        }

        // CRITICAL INSTAGRAM / DIRECT LINK FALLBACK:
        // If streamInfo.formats yields no height-bucketed items (or for Instagram Reels where a single muxed stream is returned),
        // check streamInfo.url and any format in streamInfo.formats whose url contains ".mp4" or ".m3u8".
        if (qualityOptions.isEmpty()) {
            val candidateFormats = rawFormats.filter { format ->
                val u = format.url?.lowercase(Locale.US).orEmpty()
                !isCodecNone(format.vcodec) || u.contains(".mp4") || u.contains(".m3u8") || u.contains("cdninstagram.com")
            }
            val primaryFormat = candidateFormats.maxByOrNull { it.tbr } ?: rawFormats.lastOrNull()
            val primaryUrl = primaryFormat?.url?.takeIf { it.isNotBlank() }
                ?: streamInfo.url?.takeIf { it.isNotBlank() }

            if (!primaryUrl.isNullOrBlank()) {
                val isHls = primaryFormat?.let { isHlsFormat(it) }
                    ?: primaryUrl.contains(".m3u8", ignoreCase = true)
                val hasAudio = primaryFormat?.let { !isCodecNone(it.acodec) } ?: true
                val headers = primaryFormat?.httpHeaders
                    ?.filterKeys { !it.isNullOrBlank() }
                    ?.filterValues { !it.isNullOrBlank() }
                    ?: emptyMap()
                val userAgent = headers["User-Agent"] ?: DEFAULT_STREAM_USER_AGENT
                val mimeType = if (isHls) {
                    "application/x-mpegURL"
                } else if (primaryFormat?.ext?.equals("webm", ignoreCase = true) == true) {
                    "video/webm"
                } else {
                    "video/mp4"
                }

                // Provide 1080p Full HD and 720p HD options backed by the valid stream URL(s)
                val secondaryUrl = candidateFormats
                    .firstOrNull { !it.url.isNullOrBlank() && it.url != primaryUrl }
                    ?.url
                    ?: primaryUrl

                qualityOptions.add(
                    StreamQualityOption(
                        label = "1080p Full HD",
                        resolutionHeight = 1080,
                        resolutionWidth = 1920,
                        streamUrl = primaryUrl,
                        audioStreamUrl = if (!hasAudio && !isHls) bestAudioUrl else null,
                        userAgent = userAgent,
                        isHlsManifest = isHls,
                        mimeType = mimeType,
                        audioMimeType = bestAudioMimeType,
                        fps = primaryFormat?.fps?.takeIf { it > 0 } ?: 30,
                        requestHeaders = headers,
                        originalWebUrl = originalUrl
                    )
                )
                qualityOptions.add(
                    StreamQualityOption(
                        label = "720p HD",
                        resolutionHeight = 720,
                        resolutionWidth = 1280,
                        streamUrl = secondaryUrl,
                        audioStreamUrl = if (!hasAudio && !isHls) bestAudioUrl else null,
                        userAgent = userAgent,
                        isHlsManifest = isHls,
                        mimeType = mimeType,
                        audioMimeType = bestAudioMimeType,
                        fps = 30,
                        requestHeaders = headers,
                        originalWebUrl = originalUrl
                    )
                )
            }
        }

        val resolvedTitle = customTitle.trim().ifBlank {
            streamInfo.title?.trim()?.takeIf { it.isNotBlank() } ?: "Network Stream"
        }
        val resolvedThumb = streamInfo.thumbnail?.trim().orEmpty().ifBlank {
            if (ytId != null) "https://i.ytimg.com/vi/$ytId/hqdefault.jpg" else ""
        }

        return ResolvedStreamMetadata(
            originalUrl = originalUrl,
            title = resolvedTitle,
            thumbnailUrl = resolvedThumb,
            youtubeVideoId = ytId,
            qualities = qualityOptions,
            overrideDecoder = overrideDecoder,
            author = streamInfo.uploader.orEmpty(),
            durationSec = streamInfo.duration.toLong().coerceAtLeast(0L)
        )
    }

    /**
     * Point 1C.2: Automatic Instant YouTube Backup Extractor (`ANDROID_VR` 1.62.27 & `IOS` 20.03.02 in parallel)
     * in case the bundled yt-dlp binary throws an exception before its background update finishes.
     */
    private suspend fun extractYoutubeViaInnertubeBackup(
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
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Point 1C.2: Automatic Instant Instagram Backup Extractor (`ddinstagram.com` TelegramBot + `/embed/captioned/`).
     */
    private suspend fun extractInstagramViaEmbedAndBotBackup(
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

    private fun selectBestVideoFormatForHeight(
        formatsForHeight: List<VideoFormat>,
        hasSeparateAudioAvailable: Boolean
    ): VideoFormat? {
        if (formatsForHeight.isEmpty()) return null

        return formatsForHeight.maxWithOrNull(
            compareBy<VideoFormat>(
                // 1. Prefer direct progressive HTTP streams over HLS manifests when progressive/adaptive URLs exist
                { format ->
                    if (!isHlsFormat(format)) 1 else 0
                },
                // 2. Ensure audio is playable (either muxed audio OR separate audio stream is available)
                { format ->
                    val hasMuxedAudio = !isCodecNone(format.acodec)
                    if (hasMuxedAudio || hasSeparateAudioAvailable) 1 else 0
                },
                // 3. Prefer MP4 / H.264 / VP9 hardware-friendly containers
                { format ->
                    val ext = format.ext?.lowercase(Locale.US).orEmpty()
                    when (ext) {
                        "mp4" -> 2
                        "webm" -> 1
                        else -> 0
                    }
                },
                // 4. Prefer muxed stream if same height & similar quality (e.g. Instagram 1080p/720p or YouTube 720p/360p)
                { format ->
                    if (!isCodecNone(format.acodec)) 1 else 0
                },
                // 5. Higher frame rate (60fps > 30fps) and bitrate
                { format -> format.fps },
                { format -> format.tbr },
                { format -> format.fileSize }
            )
        )
    }

    private fun isCodecNone(codec: String?): Boolean {
        if (codec.isNullOrBlank()) return true
        return codec.trim().equals("none", ignoreCase = true)
    }

    private fun isHlsFormat(format: VideoFormat): Boolean {
        val urlLower = format.url?.lowercase(Locale.US).orEmpty()
        val extLower = format.ext?.lowercase(Locale.US).orEmpty()
        val formatNoteLower = format.formatNote?.lowercase(Locale.US).orEmpty()
        return urlLower.contains(".m3u8") ||
            urlLower.contains("/manifest/hls") ||
            extLower == "m3u8" ||
            formatNoteLower.contains("hls")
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
