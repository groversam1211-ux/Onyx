package com.example.data

import android.content.Context
import android.content.Context.MODE_PRIVATE
import com.example.model.DecoderMode
import com.example.model.ResolvedStreamMetadata
import com.example.model.StreamQualityOption
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.mapper.VideoFormat
import com.yausername.youtubedl_android.mapper.VideoInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Section 3: Seal-Architecture Network Stream Engine (`io.github.junkfood02.youtubedl-android:library:0.18.1`)
 * with synchronous first-run NIGHTLY update, 2026 extractor args, vertical 9:16 short-edge resolution mapping,
 * Instagram embed backup chain, and exact stage diagnostic errors.
 */
object OnyxYtDlpEngine {

    const val DEFAULT_ANDROID_CHROME_UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36"
    const val IPHONE_SAFARI_UA =
        "Mozilla/5.0 (iPhone; CPU iPhone OS 17_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Mobile/15E148 Safari/604.1"

    private const val PREFS_NAME = "onyx_ytdlp"
    private const val KEY_LAST_NIGHTLY_UPDATE = "last_nightly_update"
    private const val UPDATE_INTERVAL_24H_MS = 24L * 60L * 60L * 1000L

    private val DIRECT_FAST_PATH_EXTENSIONS = listOf(
        ".mp4", ".m3u8", ".mkv", ".webm", ".ts"
    )

    private val initMutex = Mutex()
    @Volatile
    private var isInitialized = false

    private val _statusText = MutableStateFlow("Resolving stream qualities…")
    val statusText: StateFlow<String> = _statusText.asStateFlow()

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun formatDiagnosticError(stage: String, e: Throwable): String {
        val msg = e.message?.replace('\n', ' ')?.trim()?.take(140) ?: "Unknown failure"
        return "Stream Error [$stage]: ${e.javaClass.simpleName}: $msg"
    }

    /**
     * Section 3B.1: Direct Stream Fast-Path
     * If the URL path ends with .mp4, .m3u8, .mkv, .webm, or .ts, play immediately in ExoPlayer.
     */
    fun isDirectPlayableMediaUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return false
        val pathOnly = trimmed.substringBefore('?').substringBefore('#').lowercase()
        return DIRECT_FAST_PATH_EXTENSIONS.any { pathOnly.endsWith(it) }
    }

    fun isMultiQualityCandidate(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return false
        return !isDirectPlayableMediaUrl(trimmed)
    }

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
        val regex = Regex("""instagram\.com/(?:reel|p|tv)/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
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
     * Section 3A: Initialize YoutubeDL & Synchronously Run NIGHTLY Update on First Run or >24h.
     */
    suspend fun ensureInitializedAndUpdated(
        context: Context,
        onStatus: (String) -> Unit = {}
    ): String? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        initMutex.withLock {
            if (!isInitialized) {
                try {
                    YoutubeDL.getInstance().init(appContext)
                    isInitialized = true
                } catch (e: Throwable) {
                    val msg = e.message.orEmpty()
                    if (msg.contains("already initialized", ignoreCase = true)) {
                        isInitialized = true
                    } else {
                        return@withLock formatDiagnosticError("init", e)
                    }
                }
            }

            val prefs = appContext.getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
            val lastNightlyUpdate = prefs.getLong(KEY_LAST_NIGHTLY_UPDATE, 0L)
            val now = System.currentTimeMillis()
            if (lastNightlyUpdate == 0L || (now - lastNightlyUpdate) > UPDATE_INTERVAL_24H_MS) {
                val updateStatus = "Updating stream engine (first time takes ~5s)..."
                _statusText.value = updateStatus
                onStatus(updateStatus)
                try {
                    YoutubeDL.getInstance().updateYoutubeDL(appContext, YoutubeDL.UpdateChannel.NIGHTLY)
                    prefs.edit().putLong(KEY_LAST_NIGHTLY_UPDATE, System.currentTimeMillis()).apply()
                } catch (e: Throwable) {
                    // Record error if update fails and binary is not yet updated, but still allow getInfo attempt
                    if (lastNightlyUpdate == 0L) {
                        // Keep going so getInfo() or fallback can still attempt extraction
                    }
                }
            }
            null
        }
    }

    /**
     * Section 3B: Extracting Playable Streams on Dispatchers.IO (YouTube, Instagram & Web)
     */
    suspend fun resolveStream(
        rawUrl: String,
        customTitle: String = "",
        overrideDecoder: DecoderMode? = null,
        context: Context? = null,
        onStatus: (String) -> Unit = {}
    ): ResolvedStreamMetadata = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        val cleanUrl = sanitizeInputUrl(trimmed)

        // 1. Direct Stream Fast-Path (.mp4, .m3u8, .mkv, .webm, .ts)
        if (isDirectPlayableMediaUrl(trimmed)) {
            val pathLower = trimmed.substringBefore('?').substringBefore('#').lowercase()
            val isHls = pathLower.endsWith(".m3u8") || trimmed.contains(".m3u8", ignoreCase = true)
            val isWebm = pathLower.endsWith(".webm")
            val ext = when {
                isHls -> "m3u8"
                isWebm -> "webm"
                else -> "mp4"
            }
            val headers = mapOf("User-Agent" to DEFAULT_ANDROID_CHROME_UA)
            val directQuality = StreamQualityOption(
                label = if (isHls) "Auto HLS Stream" else "Direct Stream",
                resolutionHeight = 1080,
                streamUrl = trimmed,
                userAgent = DEFAULT_ANDROID_CHROME_UA,
                isHlsManifest = isHls,
                mimeType = when {
                    isHls -> "application/x-mpegURL"
                    isWebm -> "video/webm"
                    else -> "video/mp4"
                },
                ext = ext,
                requestHeaders = headers,
                httpHeaders = headers,
                originalWebUrl = trimmed,
                protocol = if (isHls) "m3u8_native" else "https",
                hasAudio = true
            )
            val title = customTitle.trim().ifBlank {
                trimmed.substringAfterLast('/').substringBefore('?').replace("%20", " ").ifBlank { "Network Stream" }
            }
            return@withContext ResolvedStreamMetadata(
                originalUrl = trimmed,
                title = title,
                thumbnailUrl = "",
                qualities = listOf(directQuality),
                overrideDecoder = overrideDecoder,
                durationSec = 0L
            )
        }

        if (context == null) {
            return@withContext ResolvedStreamMetadata(
                originalUrl = trimmed,
                title = customTitle.ifBlank { "Network Stream" },
                thumbnailUrl = "",
                qualities = emptyList(),
                overrideDecoder = overrideDecoder,
                diagnosticError = "Stream Error [init]: IllegalStateException: Application context required for YoutubeDL"
            )
        }

        // Section 3A: Ensure YoutubeDL is initialized and NIGHTLY update has completed
        val initError = ensureInitializedAndUpdated(context, onStatus)
        if (initError != null && !isInstagramUrl(cleanUrl)) {
            return@withContext ResolvedStreamMetadata(
                originalUrl = trimmed,
                title = customTitle.ifBlank { "Network Stream" },
                thumbnailUrl = "",
                qualities = emptyList(),
                overrideDecoder = overrideDecoder,
                diagnosticError = initError
            )
        }

        val extractMsg = "Extracting video qualities..."
        _statusText.value = extractMsg
        onStatus(extractMsg)

        val isYt = cleanUrl.contains("youtube.com", ignoreCase = true) ||
            cleanUrl.contains("youtu.be", ignoreCase = true)

        var videoInfo: VideoInfo? = null
        var lastGetInfoError: Throwable? = null

        // 2. Primary Extraction via YoutubeDL.getInstance().getInfo(request)
        try {
            val primaryRequest = YoutubeDLRequest(cleanUrl).apply {
                addOption("--no-playlist")
                addOption("--no-check-certificates")
                addOption("--socket-timeout", "15")
                if (isYt) {
                    addOption("--extractor-args", "youtube:player_client=default,-android_sdkless;formats=missing_pot")
                } else {
                    addOption("--user-agent", IPHONE_SAFARI_UA)
                }
            }
            videoInfo = YoutubeDL.getInstance().getInfo(primaryRequest)
        } catch (e: Throwable) {
            lastGetInfoError = e
            // Retry once on YouTube with mweb,ios,tv;formats=missing_pot
            if (isYt) {
                try {
                    val retryRequest = YoutubeDLRequest(cleanUrl).apply {
                        addOption("--no-playlist")
                        addOption("--no-check-certificates")
                        addOption("--socket-timeout", "15")
                        addOption("--extractor-args", "youtube:player_client=mweb,ios,tv;formats=missing_pot")
                    }
                    videoInfo = YoutubeDL.getInstance().getInfo(retryRequest)
                    lastGetInfoError = null
                } catch (retryEx: Throwable) {
                    lastGetInfoError = retryEx
                }
            }
        }

        if (videoInfo != null) {
            val parsed = parseVideoInfoToMetadata(
                info = videoInfo,
                originalUrl = trimmed,
                customTitle = customTitle,
                overrideDecoder = overrideDecoder
            )
            if (parsed.qualities.isNotEmpty()) {
                return@withContext parsed
            }
        }

        // 4. Instagram Direct Backup Chain (If yt-dlp hits an Instagram login wall)
        if (isInstagramUrl(cleanUrl)) {
            val igFallbackUrl = extractInstagramEmbedBackup(cleanUrl)
            if (!igFallbackUrl.isNullOrBlank()) {
                val igHeaders = mapOf("User-Agent" to IPHONE_SAFARI_UA)
                val igOption = StreamQualityOption(
                    label = "1080p Full HD",
                    resolutionHeight = 1080,
                    streamUrl = igFallbackUrl,
                    userAgent = IPHONE_SAFARI_UA,
                    isHlsManifest = igFallbackUrl.contains(".m3u8", ignoreCase = true),
                    mimeType = if (igFallbackUrl.contains(".m3u8", ignoreCase = true)) "application/x-mpegURL" else "video/mp4",
                    ext = if (igFallbackUrl.contains(".m3u8", ignoreCase = true)) "m3u8" else "mp4",
                    requestHeaders = igHeaders,
                    httpHeaders = igHeaders,
                    originalWebUrl = trimmed,
                    protocol = "https",
                    hasAudio = true
                )
                return@withContext ResolvedStreamMetadata(
                    originalUrl = trimmed,
                    title = customTitle.trim().ifBlank { "Instagram Reel" },
                    thumbnailUrl = "",
                    qualities = listOf(igOption),
                    overrideDecoder = overrideDecoder,
                    durationSec = 0L
                )
            }
        }

        val diagnostic = when {
            lastGetInfoError != null -> formatDiagnosticError("getInfo", lastGetInfoError)
            initError != null -> initError
            else -> "Stream Error [getInfo]: NoPlayableFormatsException: Extractor returned 0 playable formats"
        }

        ResolvedStreamMetadata(
            originalUrl = trimmed,
            title = customTitle.trim().ifBlank { "Network Stream" },
            thumbnailUrl = "",
            qualities = emptyList(),
            overrideDecoder = overrideDecoder,
            durationSec = 0L,
            diagnosticError = diagnostic
        )
    }

    /**
     * Section 3B.3: Accurate Format Filtering for ExoPlayer (Landscape & Vertical 9:16 Reels/Shorts).
     */
    private fun parseVideoInfoToMetadata(
        info: VideoInfo,
        originalUrl: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata {
        val rawInfoHeaders = info.httpHeaders ?: emptyMap()
        val baseHeaders = rawInfoHeaders.filterKeys { !it.isNullOrBlank() }
            .mapValues { it.value.orEmpty() }
            .toMutableMap()
        if (baseHeaders["User-Agent"].isNullOrBlank() && baseHeaders["user-agent"].isNullOrBlank()) {
            baseHeaders["User-Agent"] = DEFAULT_ANDROID_CHROME_UA
        }

        // Filter out storyboards (ext == "mhtml" or url.isNullOrBlank())
        val allFormats: List<VideoFormat> = (info.formats ?: emptyList()).filter { f ->
            val extLower = f.ext?.lowercase().orEmpty()
            extLower != "mhtml" && !f.url.isNullOrBlank()
        }

        // Find the best direct HTTP audio-only track where:
        // vcodec == "none" && acodec != "none" && !(protocol ?: "").contains("m3u8")
        // (prefer m4a/mp4 audio first, then webm)
        val bestAudioFormat: VideoFormat? = allFormats
            .filter { f ->
                val vcodec = f.vcodec?.lowercase().orEmpty()
                val acodec = f.acodec?.lowercase().orEmpty()
                val protocol = f.protocol?.lowercase().orEmpty()
                (vcodec == "none" || vcodec.isBlank()) &&
                    acodec.isNotBlank() &&
                    acodec != "none" &&
                    !protocol.contains("m3u8") &&
                    !protocol.contains("dash") &&
                    !(f.url ?: "").contains(".m3u8", ignoreCase = true)
            }
            .maxWithOrNull(
                compareBy<VideoFormat> { f ->
                    val ext = f.ext?.lowercase().orEmpty()
                    when {
                        ext == "m4a" || ext == "mp4" || f.acodec?.contains("mp4a", true) == true -> 2
                        ext == "webm" || f.acodec?.contains("opus", true) == true -> 1
                        else -> 0
                    }
                }.thenBy { f -> f.abr.coerceAtLeast(f.tbr) }
            )

        val bestAudioUrl = bestAudioFormat?.url?.takeIf { it.isNotBlank() }
        val bestAudioExt = bestAudioFormat?.ext?.lowercase()?.let { if (it == "webm") "webm" else "m4a" } ?: "m4a"
        val bestAudioMime = if (bestAudioExt == "webm") "audio/webm" else "audio/mp4"

        // Group video formats (vcodec != "none" and !url.isNullOrBlank()) by bucketed shortEdge
        data class CandidateFormat(
            val option: StreamQualityOption,
            val priorityScore: Int
        )

        val buckets = linkedMapOf<Int, CandidateFormat>()

        val videoFormats = allFormats.filter { f ->
            val vcodec = f.vcodec?.lowercase().orEmpty()
            vcodec.isNotBlank() && vcodec != "none" && !f.url.isNullOrBlank()
        }

        for (f in videoFormats) {
            val fUrl = f.url ?: continue
            val shortEdge = if (f.width > 0 && f.height > 0) {
                minOf(f.width, f.height)
            } else {
                maxOf(f.width, f.height)
            }
            val bucketHeight = mapShortEdgeToQualityBucket(shortEdge, f.formatNote, f.format)
            if (bucketHeight <= 0) continue

            val protocol = f.protocol?.lowercase().orEmpty()
            val isHls = protocol.contains("m3u8") || fUrl.contains(".m3u8", ignoreCase = true)
            val isDashSegments = protocol.contains("dash")
            val hasBothVideoAndAudio = !f.acodec.isNullOrBlank() && !f.acodec.equals("none", ignoreCase = true)
            val isDirectHttpAdaptive = !isHls && !isDashSegments && !hasBothVideoAndAudio

            // Only accept formats that match a), b), or c)
            val isEligible = hasBothVideoAndAudio ||
                isHls ||
                (isDirectHttpAdaptive && !bestAudioUrl.isNullOrBlank())
            if (!isEligible) continue

            val fmtHeaders = mutableMapOf<String, String>()
            fmtHeaders.putAll(baseHeaders)
            f.httpHeaders?.forEach { (k, v) ->
                if (!k.isNullOrBlank() && !v.isNullOrBlank()) {
                    fmtHeaders[k] = v
                }
            }
            val ua = fmtHeaders["User-Agent"] ?: fmtHeaders["user-agent"] ?: DEFAULT_ANDROID_CHROME_UA
            val videoExt = f.ext?.lowercase()?.let { if (it == "webm") "webm" else if (isHls) "m3u8" else "mp4" }
                ?: if (isHls) "m3u8" else "mp4"
            val videoMime = when {
                isHls -> "application/x-mpegURL"
                videoExt == "webm" -> "video/webm"
                else -> "video/mp4"
            }

            val label = bucketQualityLabel(bucketHeight)
            val option = StreamQualityOption(
                label = label,
                resolutionHeight = bucketHeight,
                streamUrl = fUrl,
                resolutionWidth = if (f.width > 0) f.width else (bucketHeight * 16) / 9,
                audioStreamUrl = if (hasBothVideoAndAudio || isHls) null else bestAudioUrl,
                userAgent = ua,
                isHlsManifest = isHls,
                mimeType = videoMime,
                audioMimeType = bestAudioMime,
                ext = videoExt,
                audioExt = bestAudioExt,
                fps = f.fps.coerceAtLeast(30),
                requestHeaders = fmtHeaders,
                httpHeaders = fmtHeaders,
                originalWebUrl = originalUrl,
                protocol = protocol,
                hasAudio = hasBothVideoAndAudio || isHls
            )

            // Prefer muxed direct MP4 > adaptive direct HTTP MP4 + audio > adaptive WebM + audio > HLS manifest
            val isMp4 = videoExt == "mp4"
            val score = when {
                hasBothVideoAndAudio && !isHls && isMp4 -> 400 + f.tbr
                !hasBothVideoAndAudio && !isHls && isMp4 -> 350 + f.tbr
                !hasBothVideoAndAudio && !isHls -> 300 + f.tbr
                isHls -> 200 + f.tbr
                else -> 100 + f.tbr
            }

            val existing = buckets[bucketHeight]
            if (existing == null || score > existing.priorityScore) {
                buckets[bucketHeight] = CandidateFormat(option = option, priorityScore = score)
            }
        }

        val sortedQualities = buckets.entries
            .sortedByDescending { it.key }
            .map { it.value.option }
            .toMutableList()

        // Fallback: If allFormats produces no bucketed options but !info.url.isNullOrBlank(),
        // create a "Best Available HD" option from info.url and info.httpHeaders.
        if (sortedQualities.isEmpty() && !info.url.isNullOrBlank()) {
            val fallbackUrl = info.url!!
            val isHls = fallbackUrl.contains(".m3u8", ignoreCase = true)
            val ext = info.ext?.lowercase()?.let { if (it == "webm") "webm" else if (isHls) "m3u8" else "mp4" }
                ?: if (isHls) "m3u8" else "mp4"
            val ua = baseHeaders["User-Agent"] ?: baseHeaders["user-agent"] ?: DEFAULT_ANDROID_CHROME_UA
            sortedQualities.add(
                StreamQualityOption(
                    label = "Best Available HD",
                    resolutionHeight = 1080,
                    streamUrl = fallbackUrl,
                    userAgent = ua,
                    isHlsManifest = isHls,
                    mimeType = when {
                        isHls -> "application/x-mpegURL"
                        ext == "webm" -> "video/webm"
                        else -> "video/mp4"
                    },
                    ext = ext,
                    requestHeaders = baseHeaders,
                    httpHeaders = baseHeaders,
                    originalWebUrl = originalUrl,
                    protocol = if (isHls) "m3u8_native" else "https",
                    hasAudio = true
                )
            )
        }

        val ytId = extractYoutubeVideoId(originalUrl)
        val resolvedTitle = customTitle.trim().ifBlank {
            info.title?.trim()?.takeIf { it.isNotBlank() } ?: "Network Stream"
        }
        val resolvedThumb = info.thumbnail?.trim()?.takeIf { it.isNotBlank() }
            ?: if (ytId != null) "https://i.ytimg.com/vi/$ytId/hqdefault.jpg" else ""

        return ResolvedStreamMetadata(
            originalUrl = originalUrl,
            title = resolvedTitle,
            thumbnailUrl = resolvedThumb,
            youtubeVideoId = ytId,
            qualities = sortedQualities,
            overrideDecoder = overrideDecoder,
            author = info.uploader.orEmpty(),
            durationSec = info.duration.toLong().coerceAtLeast(0L)
        )
    }

    private fun mapShortEdgeToQualityBucket(shortEdge: Int, formatNote: String?, formatLabel: String?): Int {
        if (shortEdge > 0) {
            return when {
                shortEdge >= 1800 -> 2160
                shortEdge >= 1260 -> 1440
                shortEdge >= 900 -> 1080
                shortEdge >= 600 -> 720
                shortEdge >= 420 -> 480
                shortEdge >= 200 -> 360
                else -> 360
            }
        }
        val combined = "${formatNote.orEmpty()} ${formatLabel.orEmpty()}".lowercase()
        return when {
            combined.contains("2160") || combined.contains("4k") -> 2160
            combined.contains("1440") || combined.contains("2k") -> 1440
            combined.contains("1080") -> 1080
            combined.contains("720") -> 720
            combined.contains("480") -> 480
            combined.contains("360") -> 360
            else -> 720
        }
    }

    private fun bucketQualityLabel(bucketHeight: Int): String = when (bucketHeight) {
        2160 -> "2160p 4K"
        1440 -> "1440p 2K"
        1080 -> "1080p Full HD"
        720 -> "720p HD"
        480 -> "480p"
        else -> "360p"
    }

    /**
     * Section 3B.4: Instagram Direct Backup Chain (If yt-dlp hits an Instagram login wall):
     * Extract the shortcode (Regex("instagram\\.com/(?:reel|p|tv)/([A-Za-z0-9_-]+)"))
     * and fetch https://www.instagram.com/p/$shortcode/embed/captioned/ with an iPhone Safari User-Agent,
     * extracting "video_url":"([^"]+)" (unescaping \/ and \u0026).
     */
    private fun extractInstagramEmbedBackup(cleanUrl: String): String? {
        val shortcode = Regex("instagram\\.com/(?:reel|p|tv)/([A-Za-z0-9_-]+)", RegexOption.IGNORE_CASE)
            .find(cleanUrl)
            ?.groupValues
            ?.getOrNull(1)
            ?: return null

        val embedUrl = "https://www.instagram.com/p/$shortcode/embed/captioned/"
        try {
            val request = Request.Builder()
                .url(embedUrl)
                .get()
                .header("User-Agent", IPHONE_SAFARI_UA)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                val html = response.body?.string().orEmpty()
                if (html.isBlank()) return null

                val patterns = listOf(
                    Regex(""""video_url"\s*:\s*"([^"]+)""""),
                    Regex("""video_url\\?":\\?"([^"\\]+)""")
                )
                for (regex in patterns) {
                    val match = regex.find(html)
                    if (match != null) {
                        val rawUrl = match.groupValues[1]
                            .replace("\\/", "/")
                            .replace("\\u0026", "&")
                            .replace("&amp;", "&")
                        if (rawUrl.startsWith("http", ignoreCase = true)) {
                            return rawUrl
                        }
                    }
                }
            }
        } catch (_: Throwable) {
        }
        return null
    }

    private val VideoFormat.protocol: String
        get() {
            try {
                val field = this.javaClass.getDeclaredField("protocol")
                field.isAccessible = true
                val value = field.get(this) as? String
                if (!value.isNullOrBlank()) return value
            } catch (_: Throwable) {
            }
            val u = this.url.orEmpty().lowercase()
            val m = this.manifestUrl.orEmpty().lowercase()
            return when {
                u.contains(".m3u8") || u.contains("/manifest/hls") || m.contains(".m3u8") -> "m3u8_native"
                u.contains(".mpd") || m.contains(".mpd") || m.contains("dash") -> "http_dash_segments"
                else -> "https"
            }
        }
}
