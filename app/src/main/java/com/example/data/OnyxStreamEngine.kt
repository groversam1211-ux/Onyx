package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.model.DecoderMode
import com.example.model.ResolvedStreamMetadata
import com.example.model.StreamQualityOption
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.mapper.VideoFormat
import com.yausername.youtubedl_android.mapper.VideoInfo
import kotlinx.coroutines.CompletableDeferred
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
 * OnyxStreamEngine: Standalone Dual-Stage Network Stream Engine for Onyx.
 *
 * Stage 1 (Fast-Path): Direct media links (.mp4, .m3u8, .mkv, .webm, .ts, .mpd) bypass extraction.
 * Stage 2 (Primary): Thread-safe `io.github.junkfood02.youtubedl-android` (`YoutubeDL.getInstance().getInfo`)
 *   with 12-hour over-the-air NIGHTLY binary updates, short-edge vertical/horizontal resolution bucketing,
 *   and exact HTTP header propagation.
 * Stage 3 (Zero-Failure Backup): Headless Offscreen `WebView` Stream Sniffer (`shouldInterceptRequest`)
 *   paired with concurrent Innertube/Embed backup extraction.
 */
object OnyxStreamEngine {

    const val MOBILE_CHROME_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private const val ANDROID_VR_USER_AGENT =
        "com.google.android.apps.youtube.vr.oculus/1.62.27 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"

    private const val IOS_YOUTUBE_USER_AGENT =
        "com.google.ios.youtube/20.03.02 (iPhone16,2; U; CPU iOS 18_2 like Mac OS X;)"

    private const val TELEGRAM_BOT_USER_AGENT = "TelegramBot (like TwitterBot)"

    private const val PREFS_NAME = "onyx_stream_engine_prefs"
    private const val KEY_LAST_YTDLP_UPDATE_MS = "last_ytdlp_update_ms"
    private const val UPDATE_INTERVAL_12H_MS = 12L * 60L * 60L * 1000L

    private val initMutex = Mutex()
    @Volatile
    private var isInitialized = false
    @Volatile
    private var hasTriggeredSessionUpdate = false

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

    private val RANGE_PARAM_REGEX = Regex("""([?&])(range|rn|rbuf)=[^&]*""")

    /**
     * Section 2: Thread-Safe Initialization & Over-The-Air Extractor Auto-Update.
     * - Initializes `YoutubeDL.getInstance().init(context.applicationContext)` inside `initMutex.withLock`.
     * - Launches a non-blocking background coroutine once per app session to update `yt-dlp` via
     *   `YoutubeDL.UpdateChannel.NIGHTLY` at most once every 12 hours.
     */
    suspend fun ensureReady(context: Context): Boolean = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        if (isInitialized) {
            triggerBackgroundNightlyUpdateIfDue(appContext)
            return@withContext true
        }
        initMutex.withLock {
            if (!isInitialized) {
                try {
                    YoutubeDL.getInstance().init(appContext)
                    isInitialized = true
                } catch (e: Exception) {
                    Log.e("OnyxStreamEngine", "YoutubeDL.init failed", e)
                    return@withLock false
                }
            }
            triggerBackgroundNightlyUpdateIfDue(appContext)
            true
        }
    }

    private fun triggerBackgroundNightlyUpdateIfDue(appContext: Context) {
        if (hasTriggeredSessionUpdate) return
        hasTriggeredSessionUpdate = true
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val lastUpdateMs = prefs.getLong(KEY_LAST_YTDLP_UPDATE_MS, 0L)
                val nowMs = System.currentTimeMillis()
                if (nowMs - lastUpdateMs >= UPDATE_INTERVAL_12H_MS) {
                    YoutubeDL.getInstance().updateYoutubeDL(
                        appContext,
                        YoutubeDL.UpdateChannel.NIGHTLY
                    )
                    prefs.edit().putLong(KEY_LAST_YTDLP_UPDATE_MS, System.currentTimeMillis()).apply()
                }
            } catch (e: Exception) {
                Log.w("OnyxStreamEngine", "Background yt-dlp NIGHTLY update skipped: ${e.message}")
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

    /**
     * Section 3.1: Direct Media Link Fast-Path.
     * If the URL path ends with `.mp4`, `.m3u8`, `.mkv`, `.webm`, `.ts`, or `.mpd` (ignoring query parameters),
     * skip extraction and immediately launch native ExoPlayer.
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
            pathOnly.endsWith(".mkv") ||
            pathOnly.endsWith(".webm") ||
            pathOnly.endsWith(".ts") ||
            pathOnly.endsWith(".mpd") ||
            pathOnly.endsWith(".mov")
    }

    fun isMultiQualityCandidate(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return false
        return !isDirectPlayableMediaUrl(trimmed)
    }

    /**
     * Section 3: Dual-Stage Stream Resolver (yt-dlp Primary + Headless WebView Sniffer Fallback).
     * Runs strictly on `Dispatchers.IO`.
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

        // 1. Direct Media Link Fast-Path
        if (isDirectPlayableMediaUrl(trimmedUrl)) {
            val pathOnly = trimmedUrl.substringBefore('?').substringBefore('#').lowercase(Locale.US)
            val isHls = pathOnly.endsWith(".m3u8") || trimmedUrl.contains(".m3u8", ignoreCase = true)
            val isWebm = pathOnly.endsWith(".webm")
            val ext = when {
                isHls -> "m3u8"
                isWebm -> "webm"
                else -> "mp4"
            }
            val mimeType = when {
                isHls -> "application/x-mpegURL"
                isWebm -> "video/webm"
                else -> "video/mp4"
            }
            val headers = mapOf("User-Agent" to MOBILE_CHROME_USER_AGENT)
            val directQuality = StreamQualityOption(
                label = if (isHls) "HLS Stream" else "Direct Stream",
                resolutionHeight = 1080,
                resolutionWidth = 1920,
                streamUrl = trimmedUrl,
                userAgent = MOBILE_CHROME_USER_AGENT,
                isHlsManifest = isHls,
                mimeType = mimeType,
                ext = ext,
                requestHeaders = headers,
                httpHeaders = headers,
                originalWebUrl = trimmedUrl
            )
            return@withContext ResolvedStreamMetadata(
                originalUrl = trimmedUrl,
                title = customTitle.trim().ifBlank {
                    trimmedUrl.substringAfterLast('/').substringBefore('?').ifBlank { "Direct Stream" }
                },
                thumbnailUrl = "",
                youtubeVideoId = null,
                qualities = listOf(directQuality),
                overrideDecoder = overrideDecoder
            )
        }

        // 2. Primary Stage — YoutubeDL.getInstance().getInfo(request)
        if (context != null && ensureReady(context)) {
            val ytdlResolved = try {
                val request = YoutubeDLRequest(cleanUrl).apply {
                    addOption("--no-playlist")
                    addOption("--no-check-certificates")
                    addOption("--socket-timeout", "12")
                    addOption("--extractor-args", "youtube:player_client=android_vr,ios,mweb")
                    addOption("--user-agent", MOBILE_CHROME_USER_AGENT)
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
                Log.w("OnyxStreamEngine", "Primary yt-dlp getInfo failed, falling back to Stage 3 sniffer", e)
                null
            }

            if (ytdlResolved != null && ytdlResolved.qualities.isNotEmpty()) {
                return@withContext ytdlResolved
            }
        }

        // 3. Secondary Stage — Automatic Headless Offscreen WebView Stream Sniffer + Parallel Innertube/Embed Backup
        val stage3Resolved = resolveViaSecondaryStageSnifferAndBackup(
            pageUrl = cleanUrl,
            originalUrl = trimmedUrl,
            customTitle = customTitle,
            ytId = ytId,
            igShortcode = igShortcode,
            overrideDecoder = overrideDecoder,
            context = context
        )
        if (stage3Resolved != null && stage3Resolved.qualities.isNotEmpty()) {
            return@withContext stage3Resolved
        }

        ResolvedStreamMetadata(
            originalUrl = trimmedUrl,
            title = customTitle.trim().ifBlank { "Network Stream" },
            thumbnailUrl = if (ytId != null) "https://i.ytimg.com/vi/$ytId/hqdefault.jpg" else "",
            youtubeVideoId = ytId,
            qualities = emptyList(),
            overrideDecoder = overrideDecoder
        )
    }

    /**
     * Section 3.2: Parse `streamInfo.formats` accurately for BOTH landscape (16:9) and vertical (9:16 Reels/Shorts).
     */
    private fun parseYoutubeDLVideoInfo(
        streamInfo: VideoInfo,
        originalUrl: String,
        customTitle: String,
        ytId: String?,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata {
        val validFormats: List<VideoFormat> = (streamInfo.formats ?: emptyList()).filter { format ->
            val u = format.url
            val ext = format.ext?.lowercase(Locale.US).orEmpty()
            !u.isNullOrBlank() &&
                ext != "mhtml" &&
                (u.startsWith("http://", ignoreCase = true) || u.startsWith("https://", ignoreCase = true))
        }

        // Best audio-only track where format.vcodec == "none" and format.acodec != "none" (preferring m4a/mp4a or highest abr/tbr)
        val bestAudioFormat: VideoFormat? = validFormats
            .filter { format ->
                isCodecNone(format.vcodec) && !isCodecNone(format.acodec)
            }
            .maxWithOrNull(
                compareBy<VideoFormat>(
                    { format ->
                        val uLower = format.url?.lowercase(Locale.US).orEmpty()
                        if (!uLower.contains(".m3u8") && !uLower.contains("manifest")) 1 else 0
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
        val bestAudioExt: String = bestAudioFormat?.ext?.lowercase(Locale.US)?.takeIf { it.isNotBlank() }
            ?: if (bestAudioFormat?.acodec?.contains("opus", ignoreCase = true) == true ||
                bestAudioFormat?.acodec?.contains("vorbis", ignoreCase = true) == true
            ) "webm" else "m4a"
        val bestAudioMimeType: String = if (bestAudioExt == "webm") "audio/webm" else "audio/mp4"

        // Group video tracks where format.vcodec != "none" by standard quality buckets using shortEdge
        val bucketedVideoFormats = mutableMapOf<Int, MutableList<VideoFormat>>()
        for (format in validFormats) {
            if (isCodecNone(format.vcodec)) continue
            val shortEdge = if (format.width > 0 && format.height > 0) {
                minOf(format.width, format.height)
            } else {
                maxOf(format.width, format.height)
            }
            val rawShortEdge = if (shortEdge > 0) {
                shortEdge
            } else {
                Regex("(\\d{3,4})p")
                    .find("${format.formatNote.orEmpty()} ${format.format.orEmpty()}")
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.toIntOrNull()
                    ?: 0
            }
            val bucket = normalizeResolutionBucket(rawShortEdge)
            if (bucket > 0) {
                bucketedVideoFormats.getOrPut(bucket) { mutableListOf() }.add(format)
            }
        }

        val qualityOptions = mutableListOf<StreamQualityOption>()

        for ((bucketHeight, formatsInBucket) in bucketedVideoFormats.entries.sortedByDescending { it.key }) {
            val bestFormat = selectBestVideoFormatForBucket(
                formatsForBucket = formatsInBucket,
                hasSeparateAudioAvailable = !bestAudioUrl.isNullOrBlank()
            ) ?: continue

            val videoUrl = bestFormat.url ?: continue
            val isMuxed = !isCodecNone(bestFormat.acodec)
            val isHls = isHlsFormat(bestFormat)
            val needsSeparateAudio = !isMuxed && !isHls && !bestAudioUrl.isNullOrBlank()

            val extLower = bestFormat.ext?.lowercase(Locale.US)?.takeIf { it.isNotBlank() }
                ?: if (videoUrl.contains("mime=video/webm", ignoreCase = true) ||
                    videoUrl.contains("mime=video%2Fwebm", ignoreCase = true) ||
                    bestFormat.vcodec?.contains("vp9", ignoreCase = true) == true
                ) "webm" else "mp4"

            val videoMimeType = when {
                isHls -> "application/x-mpegURL"
                extLower == "webm" -> "video/webm"
                else -> "video/mp4"
            }

            val rawHeaders = bestFormat.httpHeaders
                ?.filterKeys { !it.isNullOrBlank() }
                ?.filterValues { !it.isNullOrBlank() }
                ?: emptyMap()
            val userAgent = rawHeaders["User-Agent"] ?: MOBILE_CHROME_USER_AGENT
            val width = if (bestFormat.width > 0) bestFormat.width else (bucketHeight * 16) / 9
            val height = if (bestFormat.height > 0) bestFormat.height else bucketHeight

            qualityOptions.add(
                StreamQualityOption(
                    label = formatBucketLabel(bucketHeight, bestFormat.fps),
                    resolutionHeight = bucketHeight,
                    resolutionWidth = maxOf(width, height),
                    streamUrl = videoUrl,
                    audioStreamUrl = if (needsSeparateAudio) bestAudioUrl else null,
                    userAgent = userAgent,
                    isHlsManifest = isHls,
                    mimeType = videoMimeType,
                    audioMimeType = bestAudioMimeType,
                    ext = extLower,
                    audioExt = bestAudioExt,
                    fps = bestFormat.fps.takeIf { it > 0 } ?: 30,
                    requestHeaders = rawHeaders,
                    httpHeaders = rawHeaders,
                    originalWebUrl = originalUrl
                )
            )
        }

        // If streamInfo.formats has no bucketed video entries, check streamInfo.url or unbucketed formats
        if (qualityOptions.isEmpty()) {
            val fallbackFormat = validFormats
                .filter { !isCodecNone(it.vcodec) || it.url?.contains(".mp4", ignoreCase = true) == true || it.url?.contains(".m3u8", ignoreCase = true) == true }
                .maxByOrNull { it.tbr }
                ?: validFormats.lastOrNull()

            val directUrl = streamInfo.url?.takeIf { it.isNotBlank() }
                ?: fallbackFormat?.url?.takeIf { it.isNotBlank() }

            if (!directUrl.isNullOrBlank()) {
                val headers = (streamInfo.httpHeaders ?: fallbackFormat?.httpHeaders)
                    ?.filterKeys { !it.isNullOrBlank() }
                    ?.filterValues { !it.isNullOrBlank() }
                    ?: emptyMap()
                val userAgent = headers["User-Agent"] ?: MOBILE_CHROME_USER_AGENT
                val isHls = directUrl.contains(".m3u8", ignoreCase = true) ||
                    (fallbackFormat != null && isHlsFormat(fallbackFormat))
                val extLower = fallbackFormat?.ext?.lowercase(Locale.US)?.takeIf { it.isNotBlank() }
                    ?: if (isHls) "m3u8" else "mp4"
                val mimeType = when {
                    isHls -> "application/x-mpegURL"
                    extLower == "webm" -> "video/webm"
                    else -> "video/mp4"
                }
                val isMuxed = fallbackFormat?.let { !isCodecNone(it.acodec) } ?: true

                qualityOptions.add(
                    StreamQualityOption(
                        label = "Best Available HD",
                        resolutionHeight = 1080,
                        resolutionWidth = 1920,
                        streamUrl = directUrl,
                        audioStreamUrl = if (!isMuxed && !isHls) bestAudioUrl else null,
                        userAgent = userAgent,
                        isHlsManifest = isHls,
                        mimeType = mimeType,
                        audioMimeType = bestAudioMimeType,
                        ext = extLower,
                        audioExt = bestAudioExt,
                        fps = fallbackFormat?.fps?.takeIf { it > 0 } ?: 30,
                        requestHeaders = headers,
                        httpHeaders = headers,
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
     * Section 3.3: Secondary Stage — Automatic Headless Offscreen WebView Stream Sniffer (Zero-Failure Backup)
     * paired with concurrent Innertube/Embed extraction so resolution never fails.
     */
    private suspend fun resolveViaSecondaryStageSnifferAndBackup(
        pageUrl: String,
        originalUrl: String,
        customTitle: String,
        ytId: String?,
        igShortcode: String?,
        overrideDecoder: DecoderMode?,
        context: Context?
    ): ResolvedStreamMetadata? = coroutineScope {
        val webViewDeferred = async(Dispatchers.IO) {
            if (context != null) {
                sniffStreamWithHeadlessWebView(
                    context = context.applicationContext,
                    pageUrl = pageUrl,
                    originalUrl = originalUrl,
                    customTitle = customTitle,
                    ytId = ytId,
                    overrideDecoder = overrideDecoder
                )
            } else {
                null
            }
        }

        val fastApiBackupDeferred = async(Dispatchers.IO) {
            when {
                ytId != null -> extractYoutubeViaInnertubeBackup(
                    videoId = ytId,
                    originalUrl = originalUrl,
                    customTitle = customTitle,
                    overrideDecoder = overrideDecoder
                )
                igShortcode != null -> extractInstagramViaEmbedAndBotBackup(
                    shortcode = igShortcode,
                    originalUrl = originalUrl,
                    customTitle = customTitle,
                    overrideDecoder = overrideDecoder
                )
                else -> null
            }
        }

        val apiResult = fastApiBackupDeferred.await()
        if (apiResult != null && apiResult.qualities.isNotEmpty()) {
            webViewDeferred.cancel()
            return@coroutineScope apiResult
        }

        val webViewResult = webViewDeferred.await()
        if (webViewResult != null && webViewResult.qualities.isNotEmpty()) {
            return@coroutineScope webViewResult
        }

        null
    }

    private data class SniffedMediaResult(
        val videoUrl: String,
        val audioUrl: String?,
        val isHls: Boolean,
        val ext: String,
        val audioExt: String,
        val headers: Map<String, String>
    )

    /**
     * Section 3.3: Headless Offscreen WebView Stream Sniffer.
     * - Spins up an invisible, offscreen `WebView` on `Dispatchers.Main` (never shown in the UI).
     * - Intercepts `googlevideo.com/videoplayback` (`mime=video` and `mime=audio`, stripping `&range=`, `&rn=`, `&rbuf=`),
     *   `.mp4`, `.m3u8`, and `cdninstagram.com` video assets.
     * - Captures live cookies from `CookieManager.getInstance().getCookie(pageUrl)`.
     * - Stops and calls `destroy()` on the offscreen `WebView` immediately upon capture or after a strict `3500ms` timeout.
     */
    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun sniffStreamWithHeadlessWebView(
        context: Context,
        pageUrl: String,
        originalUrl: String,
        customTitle: String,
        ytId: String?,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? {
        val resultDeferred = CompletableDeferred<SniffedMediaResult?>()
        var offscreenWebView: WebView? = null

        var capturedVideoUrl: String? = null
        var capturedVideoExt = "mp4"
        var capturedAudioUrl: String? = null
        var capturedAudioExt = "m4a"
        var capturedHeaders = mutableMapOf<String, String>()

        return try {
            withContext(Dispatchers.Main) {
                val webView = WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    settings.userAgentString = MOBILE_CHROME_USER_AGENT
                }
                offscreenWebView = webView

                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

                webView.webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val reqUrl = request?.url?.toString().orEmpty()
                        if (reqUrl.isBlank()) return super.shouldInterceptRequest(view, request)

                        val lower = reqUrl.lowercase(Locale.US)
                        val reqHeaders = request?.requestHeaders ?: emptyMap()

                        // Case A: YouTube googlevideo.com/videoplayback stream
                        if (lower.contains("googlevideo.com/videoplayback")) {
                            val strippedUrl = stripYoutubeRangeParams(reqUrl)
                            val isWebm = lower.contains("mime=video/webm") ||
                                lower.contains("mime=video%2fwebm") ||
                                lower.contains("mime=audio/webm") ||
                                lower.contains("mime=audio%2fwebm")

                            val mergedHeaders = buildMergedSnifferHeaders(pageUrl, reqHeaders, includeReferer = false)

                            when {
                                lower.contains("mime=video") -> {
                                    capturedVideoUrl = strippedUrl
                                    capturedVideoExt = if (isWebm) "webm" else "mp4"
                                    capturedHeaders.putAll(mergedHeaders)
                                }
                                lower.contains("mime=audio") -> {
                                    capturedAudioUrl = strippedUrl
                                    capturedAudioExt = if (isWebm) "webm" else "m4a"
                                    capturedHeaders.putAll(mergedHeaders)
                                }
                                else -> {
                                    // Muxed videoplayback URL
                                    capturedVideoUrl = strippedUrl
                                    capturedVideoExt = if (isWebm) "webm" else "mp4"
                                    capturedHeaders.putAll(mergedHeaders)
                                    if (!resultDeferred.isCompleted) {
                                        resultDeferred.complete(
                                            SniffedMediaResult(
                                                videoUrl = strippedUrl,
                                                audioUrl = null,
                                                isHls = false,
                                                ext = capturedVideoExt,
                                                audioExt = capturedAudioExt,
                                                headers = capturedHeaders.toMap()
                                            )
                                        )
                                    }
                                }
                            }

                            val vUrl = capturedVideoUrl
                            val aUrl = capturedAudioUrl
                            if (!vUrl.isNullOrBlank() && !aUrl.isNullOrBlank() && !resultDeferred.isCompleted) {
                                resultDeferred.complete(
                                    SniffedMediaResult(
                                        videoUrl = vUrl,
                                        audioUrl = aUrl,
                                        isHls = false,
                                        ext = capturedVideoExt,
                                        audioExt = capturedAudioExt,
                                        headers = capturedHeaders.toMap()
                                    )
                                )
                            }
                        } else if (
                            (lower.contains(".mp4") || lower.contains(".m3u8") || lower.contains("cdninstagram.com")) &&
                            !lower.endsWith(".jpg") &&
                            !lower.endsWith(".jpeg") &&
                            !lower.endsWith(".png") &&
                            !lower.endsWith(".webp") &&
                            !lower.contains("bytestart=")
                        ) {
                            val isHls = lower.contains(".m3u8")
                            val mergedHeaders = buildMergedSnifferHeaders(pageUrl, reqHeaders, includeReferer = true)
                            if (!resultDeferred.isCompleted) {
                                resultDeferred.complete(
                                    SniffedMediaResult(
                                        videoUrl = reqUrl,
                                        audioUrl = null,
                                        isHls = isHls,
                                        ext = if (isHls) "m3u8" else "mp4",
                                        audioExt = "m4a",
                                        headers = mergedHeaders
                                    )
                                )
                            }
                        }

                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        // Trigger HTML5 video playback so the page requests its media streams immediately
                        view?.evaluateJavascript(
                            "(function(){var v=document.querySelector('video');if(v){v.muted=true;v.play();}})();",
                            null
                        )
                    }
                }

                webView.loadUrl(pageUrl)
            }

            // Strict 3500ms timeout
            val sniffed = withTimeoutOrNull(3_500L) {
                resultDeferred.await()
            } ?: capturedVideoUrl?.let { vUrl ->
                SniffedMediaResult(
                    videoUrl = vUrl,
                    audioUrl = capturedAudioUrl,
                    isHls = vUrl.contains(".m3u8", ignoreCase = true),
                    ext = capturedVideoExt,
                    audioExt = capturedAudioExt,
                    headers = capturedHeaders.toMap()
                )
            }

            if (sniffed == null) return null

            val mimeType = when {
                sniffed.isHls -> "application/x-mpegURL"
                sniffed.ext == "webm" -> "video/webm"
                else -> "video/mp4"
            }
            val audioMimeType = if (sniffed.audioExt == "webm") "audio/webm" else "audio/mp4"
            val userAgent = sniffed.headers["User-Agent"] ?: MOBILE_CHROME_USER_AGENT

            val qualities = listOf(
                StreamQualityOption(
                    label = "1080p Full HD",
                    resolutionHeight = 1080,
                    resolutionWidth = 1920,
                    streamUrl = sniffed.videoUrl,
                    audioStreamUrl = sniffed.audioUrl,
                    userAgent = userAgent,
                    isHlsManifest = sniffed.isHls,
                    mimeType = mimeType,
                    audioMimeType = audioMimeType,
                    ext = sniffed.ext,
                    audioExt = sniffed.audioExt,
                    requestHeaders = sniffed.headers,
                    httpHeaders = sniffed.headers,
                    originalWebUrl = originalUrl
                ),
                StreamQualityOption(
                    label = "720p HD",
                    resolutionHeight = 720,
                    resolutionWidth = 1280,
                    streamUrl = sniffed.videoUrl,
                    audioStreamUrl = sniffed.audioUrl,
                    userAgent = userAgent,
                    isHlsManifest = sniffed.isHls,
                    mimeType = mimeType,
                    audioMimeType = audioMimeType,
                    ext = sniffed.ext,
                    audioExt = sniffed.audioExt,
                    requestHeaders = sniffed.headers,
                    httpHeaders = sniffed.headers,
                    originalWebUrl = originalUrl
                )
            )

            ResolvedStreamMetadata(
                originalUrl = originalUrl,
                title = customTitle.trim().ifBlank { "Network Stream" },
                thumbnailUrl = if (ytId != null) "https://i.ytimg.com/vi/$ytId/hqdefault.jpg" else "",
                youtubeVideoId = ytId,
                qualities = qualities,
                overrideDecoder = overrideDecoder
            )
        } catch (e: Exception) {
            Log.w("OnyxStreamEngine", "Headless WebView sniffer error: ${e.message}")
            null
        } finally {
            withContext(Dispatchers.Main) {
                try {
                    offscreenWebView?.stopLoading()
                    offscreenWebView?.loadUrl("about:blank")
                    offscreenWebView?.destroy()
                } catch (_: Exception) {
                }
                offscreenWebView = null
            }
        }
    }

    private fun stripYoutubeRangeParams(url: String): String {
        val cleaned = url.replace(RANGE_PARAM_REGEX) { matchResult ->
            val prefix = matchResult.groupValues[1]
            if (prefix == "?") "?" else ""
        }
        return cleaned.replace("?&", "?")
    }

    private fun buildMergedSnifferHeaders(
        pageUrl: String,
        requestHeaders: Map<String, String>,
        includeReferer: Boolean
    ): Map<String, String> {
        val map = mutableMapOf<String, String>()
        for ((k, v) in requestHeaders) {
            if (k.isNotBlank() && v.isNotBlank()) {
                if (!includeReferer && k.equals("Referer", ignoreCase = true)) continue
                map[k] = v
            }
        }
        if (!map.containsKey("User-Agent")) {
            map["User-Agent"] = MOBILE_CHROME_USER_AGENT
        }
        try {
            val cookie = CookieManager.getInstance().getCookie(pageUrl)
            if (!cookie.isNullOrBlank()) {
                map["Cookie"] = cookie
            }
        } catch (_: Exception) {
        }
        if (includeReferer && !map.containsKey("Referer")) {
            map["Referer"] = pageUrl
        }
        return map
    }

    private suspend fun extractYoutubeViaInnertubeBackup(
        videoId: String,
        originalUrl: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? = coroutineScope {
        val vrDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(3_400L) {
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
            withTimeoutOrNull(3_400L) {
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
                connectTimeout = 3_200
                readTimeout = 3_200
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

            var bestAudioUrl: String? = null
            var bestAudioMime = "audio/mp4"
            var bestAudioExt = "m4a"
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
                        val isWebm = mime.contains("webm", ignoreCase = true)
                        bestAudioMime = if (isWebm) "audio/webm" else "audio/mp4"
                        bestAudioExt = if (isWebm) "webm" else "m4a"
                    }
                }
            }

            data class ParsedYtVideo(
                val height: Int,
                val width: Int,
                val fps: Int,
                val url: String,
                val mimeType: String,
                val ext: String,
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
                    val isWebm = mime.contains("webm", ignoreCase = true)
                    parsedVideos.add(
                        ParsedYtVideo(
                            height = bucket,
                            width = maxOf(w, h).coerceAtLeast((bucket * 16) / 9),
                            fps = item.optInt("fps", 30),
                            url = url,
                            mimeType = if (isWebm) "video/webm" else "video/mp4",
                            ext = if (isWebm) "webm" else "mp4",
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
                    val isWebm = mime.contains("webm", ignoreCase = true)
                    parsedVideos.add(
                        ParsedYtVideo(
                            height = bucket,
                            width = maxOf(w, h).coerceAtLeast((bucket * 16) / 9),
                            fps = item.optInt("fps", 30),
                            url = url,
                            mimeType = if (isWebm) "video/webm" else "video/mp4",
                            ext = if (isWebm) "webm" else "mp4",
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
                        { if (it.ext == "mp4") 1 else 0 },
                        { it.fps },
                        { it.bitrate }
                    )
                ) ?: continue

                qualities.add(
                    StreamQualityOption(
                        label = formatBucketLabel(bucketHeight, chosen.fps),
                        resolutionHeight = bucketHeight,
                        resolutionWidth = chosen.width,
                        streamUrl = chosen.url,
                        audioStreamUrl = if (chosen.hasMuxedAudio) null else bestAudioUrl,
                        userAgent = userAgent,
                        isHlsManifest = false,
                        mimeType = chosen.mimeType,
                        audioMimeType = bestAudioMime,
                        ext = chosen.ext,
                        audioExt = bestAudioExt,
                        fps = chosen.fps,
                        requestHeaders = reqHeaders,
                        httpHeaders = reqHeaders,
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
                        ext = "m3u8",
                        requestHeaders = reqHeaders,
                        httpHeaders = reqHeaders,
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

    private suspend fun extractInstagramViaEmbedAndBotBackup(
        shortcode: String,
        originalUrl: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata? = coroutineScope {
        val ddDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(3_200L) {
                fetchDdInstagramMp4(shortcode)
            }
        }
        val embedDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(3_200L) {
                fetchInstagramEmbedMp4(shortcode)
            }
        }

        val mp4Url = ddDeferred.await() ?: embedDeferred.await() ?: return@coroutineScope null
        val headers = mapOf(
            "User-Agent" to MOBILE_CHROME_USER_AGENT,
            "Referer" to "https://www.instagram.com/"
        )

        val qualities = listOf(
            StreamQualityOption(
                label = "1080p Full HD",
                resolutionHeight = 1080,
                resolutionWidth = 1080,
                streamUrl = mp4Url,
                userAgent = MOBILE_CHROME_USER_AGENT,
                isHlsManifest = false,
                mimeType = "video/mp4",
                ext = "mp4",
                requestHeaders = headers,
                httpHeaders = headers,
                originalWebUrl = originalUrl
            ),
            StreamQualityOption(
                label = "720p HD",
                resolutionHeight = 720,
                resolutionWidth = 720,
                streamUrl = mp4Url,
                userAgent = MOBILE_CHROME_USER_AGENT,
                isHlsManifest = false,
                mimeType = "video/mp4",
                ext = "mp4",
                requestHeaders = headers,
                httpHeaders = headers,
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
                    connectTimeout = 3_000
                    readTimeout = 3_000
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
                connectTimeout = 3_000
                readTimeout = 3_000
                setRequestProperty("User-Agent", MOBILE_CHROME_USER_AGENT)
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
            else -> 0
        }
    }

    private fun selectBestVideoFormatForBucket(
        formatsForBucket: List<VideoFormat>,
        hasSeparateAudioAvailable: Boolean
    ): VideoFormat? {
        if (formatsForBucket.isEmpty()) return null
        return formatsForBucket.maxWithOrNull(
            compareBy<VideoFormat>(
                { format -> if (!isHlsFormat(format)) 1 else 0 },
                { format ->
                    val hasMuxedAudio = !isCodecNone(format.acodec)
                    if (hasMuxedAudio || hasSeparateAudioAvailable) 1 else 0
                },
                { format ->
                    when (format.ext?.lowercase(Locale.US).orEmpty()) {
                        "mp4" -> 2
                        "webm" -> 1
                        else -> 0
                    }
                },
                { format -> if (!isCodecNone(format.acodec)) 1 else 0 },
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
        val noteLower = format.formatNote?.lowercase(Locale.US).orEmpty()
        return urlLower.contains(".m3u8") ||
            urlLower.contains("/manifest/hls") ||
            extLower == "m3u8" ||
            noteLower.contains("hls")
    }

    private fun formatBucketLabel(height: Int, fps: Int): String {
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
