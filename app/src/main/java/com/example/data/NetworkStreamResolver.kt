package com.example.data

import android.content.Context
import android.net.Uri
import com.example.model.DecoderMode
import com.example.model.ResolvedStreamMetadata
import com.example.model.StreamQualityOption
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.mapper.VideoFormat
import com.yausername.youtubedl_android.mapper.VideoInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Exclusive `youtubedl-android` (yt-dlp) Network Stream Engine for Onyx.
 *
 * - Runs strictly on `Dispatchers.IO` so the 144Hz UI never freezes.
 * - Uses `YoutubeDL.getInstance().getInfo(YoutubeDLRequest(url))` to extract real formats
 *   from YouTube, Instagram, X, and web streams.
 * - Groups available video formats by their `height` property (e.g., 2160, 1440, 1080, 720)
 *   and populates the "Select Video Quality" dialog ONLY with the heights that actually exist
 *   in `streamInfo.formats` for that specific video.
 * - Pairs adaptive video-only streams (`vcodec != "none"` and `acodec == "none"`) with the
 *   best audio-only format (`vcodec == "none"`) for `MergingMediaSource` playback in ExoPlayer.
 */
object NetworkStreamResolver {

    const val DEFAULT_STREAM_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64)"

    private val YOUTUBE_ID_PATTERNS = listOf(
        Regex("(?:v=|youtu\\.be/|shorts/|embed/)([a-zA-Z0-9_-]{11})"),
        Regex(
            """(?:youtube\.com/watch\?(?:[^#]*&)?v=|m\.youtube\.com/watch\?(?:[^#]*&)?v=|youtu\.be/|youtube\.com/shorts/|m\.youtube\.com/shorts/|youtube\.com/embed/|youtube\.com/live/)([A-Za-z0-9_-]{11})""",
            RegexOption.IGNORE_CASE
        ),
        Regex("""^([A-Za-z0-9_-]{11})$""")
    )

    private val initMutex = Mutex()
    @Volatile
    private var isEngineInitialized = false

    /**
     * Step 2: Background Initialization of `YoutubeDL` and `FFmpeg` on `Dispatchers.IO`.
     */
    suspend fun initializeEngine(context: Context, updateBinary: Boolean = true) = withContext(Dispatchers.IO) {
        initMutex.withLock {
            if (!isEngineInitialized) {
                try {
                    val appContext = context.applicationContext
                    YoutubeDL.getInstance().init(appContext)
                    FFmpeg.getInstance().init(appContext)
                    isEngineInitialized = true
                    if (updateBinary) {
                        try {
                            YoutubeDL.getInstance().updateYoutubeDL(appContext, YoutubeDL.UpdateChannel.STABLE)
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    /**
     * Extracts the 11-character YouTube video ID when present for metadata/thumbnail lookups.
     */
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

    /**
     * Returns true if the URL isalready a direct media file URL (.mp4, .m3u8, .webm, .mkv, googlevideo, etc.)
     * rather than a web page URL that needs `YoutubeDL.getInstance().getInfo(...)`.
     */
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

        if (extractYoutubeVideoId(trimmed) != null) {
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
     * Step 3: Stream Extraction on `Dispatchers.IO` (Zero UI Lag).
     * Calls `YoutubeDL.getInstance().getInfo(YoutubeDLRequest(url))` and parses `streamInfo.formats`:
     * - Filters out formats that don't have a valid `url`.
     * - Groups available video formats by their `height` property (e.g., 2160, 1440, 1080, 720).
     * - Populates the "Select Video Quality" UI dialog ONLY with the heights that actually exist in `streamInfo.formats`.
     * - Pairs adaptive video-only formats (`vcodec != "none"` and `acodec == "none"`) with the best audio-only format (`vcodec == "none"`).
     */
    suspend fun resolveStream(
        rawUrl: String,
        customTitle: String = "",
        overrideDecoder: DecoderMode? = null,
        context: Context? = null
    ): ResolvedStreamMetadata = withContext(Dispatchers.IO) {
        val trimmedUrl = rawUrl.trim()
        val ytId = extractYoutubeVideoId(trimmedUrl)

        if (context != null) {
            initializeEngine(context, updateBinary = false)
        }

        try {
            val request = YoutubeDLRequest(trimmedUrl)
            val streamInfo: VideoInfo = YoutubeDL.getInstance().getInfo(request)

            val allFormats: List<VideoFormat> = (streamInfo.formats ?: emptyList())
                .filter { format ->
                    val u = format.url
                    !u.isNullOrBlank() &&
                        (u.startsWith("http://", ignoreCase = true) || u.startsWith("https://", ignoreCase = true))
                }

            // Find the best audio-only format from streamInfo.formats (highest bitrate/quality where vcodec == "none")
            val bestAudioFormat: VideoFormat? = allFormats
                .filter { format ->
                    isCodecNone(format.vcodec) && !isCodecNone(format.acodec)
                }
                .maxWithOrNull(
                    compareBy<VideoFormat>(
                        { format ->
                            val ext = format.ext?.lowercase(Locale.US).orEmpty()
                            // Prefer direct non-HLS audio streams (m4a / mp4 / webm) for MergingMediaSource
                            val urlLower = format.url?.lowercase(Locale.US).orEmpty()
                            if (!urlLower.contains(".m3u8") && !urlLower.contains("manifest")) 1 else 0
                        },
                        { format ->
                            val ext = format.ext?.lowercase(Locale.US).orEmpty()
                            when {
                                ext == "m4a" || ext == "mp4" -> 2
                                ext == "webm" || ext == "opus" -> 1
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
                bestAudioFormat?.acodec?.contains("opus", ignoreCase = true) == true
            ) {
                "audio/webm"
            } else {
                "audio/mp4"
            }

            // Filter video formats that have video (vcodec != "none") and height > 0
            val videoFormatsWithHeight = allFormats.filter { format ->
                !isCodecNone(format.vcodec) && format.height > 0
            }

            // Group the available video formats by their height property (e.g., 2160, 1440, 1080, 720)
            val groupedByHeight: Map<Int, List<VideoFormat>> = videoFormatsWithHeight.groupBy { it.height }

            val qualityOptions = mutableListOf<StreamQualityOption>()

            for ((height, formatsForHeight) in groupedByHeight.entries.sortedByDescending { it.key }) {
                val chosenFormat = selectBestVideoFormatForHeight(
                    formatsForHeight = formatsForHeight,
                    hasSeparateAudioAvailable = !bestAudioUrl.isNullOrBlank()
                ) ?: continue

                val videoUrl = chosenFormat.url ?: continue
                val hasMuxedAudio = !isCodecNone(chosenFormat.acodec)
                val needsSeparateAudio = !hasMuxedAudio && !bestAudioUrl.isNullOrBlank()
                val isHls = isHlsFormat(chosenFormat)

                val width = if (chosenFormat.width > 0) {
                    chosenFormat.width
                } else {
                    (height * 16) / 9
                }

                val extLower = chosenFormat.ext?.lowercase(Locale.US).orEmpty()
                val vcodecLower = chosenFormat.vcodec?.lowercase(Locale.US).orEmpty()
                val videoMimeType = when {
                    isHls -> "application/x-mpegURL"
                    extLower == "webm" || vcodecLower.contains("vp9") || vcodecLower.contains("vp8") -> "video/webm"
                    else -> "video/mp4"
                }

                val headers = chosenFormat.httpHeaders?.filterValues { !it.isNullOrBlank() } ?: emptyMap()
                val userAgent = headers["User-Agent"] ?: DEFAULT_STREAM_USER_AGENT

                qualityOptions.add(
                    StreamQualityOption(
                        label = formatQualityLabel(height, chosenFormat.fps),
                        resolutionHeight = height,
                        resolutionWidth = width,
                        streamUrl = videoUrl,
                        audioStreamUrl = if (needsSeparateAudio && !isHls) bestAudioUrl else null,
                        userAgent = userAgent,
                        isHlsManifest = isHls,
                        mimeType = videoMimeType,
                        audioMimeType = bestAudioMimeType,
                        fps = chosenFormat.fps.takeIf { it > 0 } ?: 30,
                        requestHeaders = headers,
                        originalWebUrl = trimmedUrl
                    )
                )
            }

            // If a stream (such as a direct web clip) has formats without explicit height metadata or a direct streamInfo.url:
            if (qualityOptions.isEmpty()) {
                val fallbackVideoFormat = allFormats
                    .filter { !isCodecNone(it.vcodec) }
                    .maxByOrNull { it.tbr }
                    ?: allFormats.lastOrNull()

                val directUrl = fallbackVideoFormat?.url?.takeIf { it.isNotBlank() }
                    ?: streamInfo.url?.takeIf { it.isNotBlank() }

                if (!directUrl.isNullOrBlank()) {
                    val hasMuxedAudio = fallbackVideoFormat?.let { !isCodecNone(it.acodec) } ?: true
                    val isHls = fallbackVideoFormat?.let { isHlsFormat(it) }
                        ?: directUrl.contains(".m3u8", ignoreCase = true)
                    val height = (fallbackVideoFormat?.height?.takeIf { it > 0 } ?: streamInfo.height).coerceAtLeast(720)
                    val width = (fallbackVideoFormat?.width?.takeIf { it > 0 } ?: streamInfo.width).coerceAtLeast(1280)
                    val headers = fallbackVideoFormat?.httpHeaders?.filterValues { !it.isNullOrBlank() } ?: emptyMap()

                    qualityOptions.add(
                        StreamQualityOption(
                            label = if (height > 0) formatQualityLabel(height, fallbackVideoFormat?.fps ?: 30) else "Best Quality",
                            resolutionHeight = height,
                            resolutionWidth = width,
                            streamUrl = directUrl,
                            audioStreamUrl = if (!hasMuxedAudio && !isHls) bestAudioUrl else null,
                            userAgent = headers["User-Agent"] ?: DEFAULT_STREAM_USER_AGENT,
                            isHlsManifest = isHls,
                            mimeType = if (isHls) "application/x-mpegURL" else "video/mp4",
                            audioMimeType = bestAudioMimeType,
                            fps = fallbackVideoFormat?.fps?.takeIf { it > 0 } ?: 30,
                            requestHeaders = headers,
                            originalWebUrl = trimmedUrl
                        )
                    )
                }
            }

            val resolvedTitle = customTitle.trim().ifBlank {
                streamInfo.title?.trim()?.takeIf { it.isNotBlank() }
                    ?: "Network Stream"
            }

            val resolvedThumbnail = streamInfo.thumbnail?.trim().orEmpty().ifBlank {
                if (ytId != null) "https://i.ytimg.com/vi/$ytId/hqdefault.jpg" else ""
            }

            ResolvedStreamMetadata(
                originalUrl = trimmedUrl,
                title = resolvedTitle,
                thumbnailUrl = resolvedThumbnail,
                youtubeVideoId = ytId,
                qualities = qualityOptions,
                overrideDecoder = overrideDecoder,
                author = streamInfo.uploader.orEmpty(),
                durationSec = streamInfo.duration.toLong().coerceAtLeast(0L)
            )
        } catch (e: Exception) {
            e.printStackTrace()
            // If the input URL itself is a direct playable media link, allow direct ExoPlayer playback
            val fallbackQualities = if (isDirectPlayableMediaUrl(trimmedUrl)) {
                val isHls = trimmedUrl.contains(".m3u8", ignoreCase = true)
                listOf(
                    StreamQualityOption(
                        label = if (isHls) "HLS Stream" else "Direct Stream",
                        resolutionHeight = 1080,
                        resolutionWidth = 1920,
                        streamUrl = trimmedUrl,
                        userAgent = DEFAULT_STREAM_USER_AGENT,
                        isHlsManifest = isHls,
                        mimeType = if (isHls) "application/x-mpegURL" else "video/mp4",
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
                // 4. Prefer muxed stream if same height & similar quality (e.g. Instagram 1080p/720p)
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
            height >= 2160 -> "${height}p 4K UHD$fpsSuffix"
            height >= 1440 -> "${height}p 2K QHD$fpsSuffix"
            height >= 1080 -> "${height}p Full HD$fpsSuffix"
            height >= 720 -> "${height}p HD$fpsSuffix"
            else -> "${height}p$fpsSuffix"
        }
    }
}
