package com.example.data

import android.content.Context
import android.net.Uri
import com.example.model.DecoderMode
import com.example.model.ResolvedStreamMetadata
import com.example.model.StreamQualityOption
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

typealias ResolvedNetworkStream = ResolvedStreamMetadata

/**
 * Lightweight parallel network stream extractor for Onyx.
 * Launches Innertube (`ANDROID_VR` and `IOS`) and fallback stream extractors concurrently in parallel
 * using `supervisorScope` + `async(Dispatchers.IO)` with a strict 2200ms timeout per branch, returning
 * the first successful stream list immediately (~1 second) with exact client User-Agents to prevent HTTP 403.
 */
object NetworkStreamResolver {

    const val IOS_INNERTUBE_USER_AGENT =
        "com.google.ios.youtube/19.45.4 (iPhone16,2; U; CPU iOS 18_1_0 like Mac OS X;)"
    const val ANDROID_VR_USER_AGENT =
        "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
    const val TV_EMBED_USER_AGENT =
        "Mozilla/5.0 (PlayStation; PlayStation 4/11.50) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/15.4 Safari/605.1.15"
    const val DEFAULT_BROWSER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    const val BROWSER_USER_AGENT = DEFAULT_BROWSER_USER_AGENT

    private val YOUTUBE_ID_REGEXES = listOf(
        Regex("""(?:youtube\.com/watch\?.*v=|youtu\.be/|youtube\.com/shorts/|youtube\.com/embed/|youtube\.com/live/)([a-zA-Z0-9_-]{11})"""),
        Regex("""^([a-zA-Z0-9_-]{11})$""")
    )

    fun extractYoutubeVideoId(url: String): String? {
        val trimmed = url.trim()
        for (regex in YOUTUBE_ID_REGEXES) {
            val match = regex.find(trimmed)
            if (match != null && match.groupValues.size > 1) {
                return match.groupValues[1]
            }
        }
        return try {
            val parsed = Uri.parse(trimmed)
            val host = parsed.host?.lowercase(Locale.US) ?: ""
            when {
                host.contains("youtu.be") -> parsed.lastPathSegment?.takeIf { it.length == 11 }
                host.contains("youtube.com") -> {
                    parsed.getQueryParameter("v")?.takeIf { it.length == 11 }
                        ?: parsed.pathSegments.lastOrNull()?.takeIf { it.length == 11 }
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun isMultiQualityCandidate(url: String): Boolean {
        val trimmed = url.trim()
        return extractYoutubeVideoId(trimmed) != null ||
            isSocialPlatformUrl(trimmed) ||
            trimmed.contains(".m3u8", ignoreCase = true) ||
            trimmed.contains(".mpd", ignoreCase = true)
    }

    fun isRawWebpageWatchUrl(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.US)
        if (
            lower.contains("googlevideo.com/videoplayback") ||
            lower.contains("manifest.googlevideo.com") ||
            lower.contains(".m3u8") ||
            lower.contains(".mp4") ||
            lower.contains(".webm") ||
            lower.contains(".mkv")
        ) {
            return false
        }
        return extractYoutubeVideoId(url) != null || isSocialPlatformUrl(url)
    }

    fun isSocialPlatformUrl(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.US)
        return lower.contains("instagram.com/") ||
            lower.contains("instagr.am/") ||
            lower.contains("facebook.com/") ||
            lower.contains("fb.watch/") ||
            lower.contains("tiktok.com/") ||
            lower.contains("twitter.com/") ||
            lower.contains("x.com/") ||
            lower.contains("vimeo.com/") ||
            lower.contains("dailymotion.com/") ||
            lower.contains("reddit.com/") ||
            lower.contains("twitch.tv/")
    }

    fun isSocialMediaUrl(url: String): Boolean = isSocialPlatformUrl(url)

    suspend fun resolveStreamMetadata(
        rawUrl: String,
        customTitle: String = "",
        overrideDecoder: DecoderMode? = null,
        context: Context? = null
    ): ResolvedStreamMetadata {
        return resolveStream(rawUrl, customTitle, overrideDecoder)
    }

    suspend fun resolveStream(
        rawUrl: String,
        customTitle: String = "",
        overrideDecoder: DecoderMode? = null
    ): ResolvedStreamMetadata = withContext(Dispatchers.IO) {
        val cleanedUrl = rawUrl.trim()
        val ytId = extractYoutubeVideoId(cleanedUrl)
        if (ytId != null) {
            return@withContext resolveYoutubeStream(cleanedUrl, ytId, customTitle, overrideDecoder)
        }
        if (isSocialPlatformUrl(cleanedUrl)) {
            return@withContext resolveSocialMediaStream(cleanedUrl, customTitle, overrideDecoder)
        }

        val guessedTitle = customTitle.trim().ifBlank {
            try {
                val pathSeg = Uri.parse(cleanedUrl).lastPathSegment
                if (!pathSeg.isNullOrBlank()) pathSeg else "Network Stream"
            } catch (_: Exception) {
                "Network Stream"
            }
        }
        val isHls = cleanedUrl.contains(".m3u8", ignoreCase = true)
        val isDash = cleanedUrl.contains(".mpd", ignoreCase = true)
        val mime = when {
            isHls -> "application/x-mpegURL"
            isDash -> "application/dash+xml"
            cleanedUrl.contains(".webm", ignoreCase = true) -> "video/webm"
            cleanedUrl.contains(".mkv", ignoreCase = true) -> "video/x-matroska"
            else -> "video/mp4"
        }

        val qualities = if (isHls) {
            listOf(
                StreamQualityOption(
                    label = "Auto Adaptive (HLS)",
                    resolutionHeight = 1080,
                    streamUrl = cleanedUrl,
                    mimeType = mime,
                    isAudioOnly = false,
                    isHlsManifest = true,
                    userAgent = DEFAULT_BROWSER_USER_AGENT
                ),
                StreamQualityOption(
                    label = "2160p 4K UHD",
                    resolutionHeight = 2160,
                    streamUrl = cleanedUrl,
                    mimeType = mime,
                    isAudioOnly = false,
                    isHlsManifest = true,
                    userAgent = DEFAULT_BROWSER_USER_AGENT
                ),
                StreamQualityOption(
                    label = "1080p Full HD",
                    resolutionHeight = 1080,
                    streamUrl = cleanedUrl,
                    mimeType = mime,
                    isAudioOnly = false,
                    isHlsManifest = true,
                    userAgent = DEFAULT_BROWSER_USER_AGENT
                ),
                StreamQualityOption(
                    label = "720p HD",
                    resolutionHeight = 720,
                    streamUrl = cleanedUrl,
                    mimeType = mime,
                    isAudioOnly = false,
                    isHlsManifest = true,
                    userAgent = DEFAULT_BROWSER_USER_AGENT
                )
            )
        } else {
            listOf(
                StreamQualityOption(
                    label = "Direct Original Stream",
                    resolutionHeight = 1080,
                    streamUrl = cleanedUrl,
                    mimeType = mime,
                    isAudioOnly = false,
                    isHlsManifest = false,
                    userAgent = DEFAULT_BROWSER_USER_AGENT
                )
            )
        }

        ResolvedStreamMetadata(
            originalUrl = cleanedUrl,
            title = guessedTitle,
            thumbnailUrl = "",
            youtubeVideoId = null,
            qualities = qualities,
            overrideDecoder = overrideDecoder,
            author = "Direct Stream",
            durationSec = 0L,
            isYoutube = false
        )
    }

    private data class InnertubeExtractionResult(
        val title: String = "",
        val author: String = "",
        val durationSec: Long = 0L,
        val qualities: List<StreamQualityOption> = emptyList()
    )

    private data class InnertubeClientSpec(
        val clientName: String,
        val clientVersion: String,
        val clientIdHeader: String,
        val userAgent: String,
        val extraClientFields: Map<String, Any> = emptyMap(),
        val useTvEmbeddedContext: Boolean = false
    )

    private val ANDROID_VR_SPEC = InnertubeClientSpec(
        clientName = "ANDROID_VR",
        clientVersion = "1.60.19",
        clientIdHeader = "28",
        userAgent = ANDROID_VR_USER_AGENT,
        extraClientFields = mapOf(
            "androidSdkVersion" to 32,
            "osName" to "Android",
            "osVersion" to "12L",
            "deviceMake" to "Oculus",
            "deviceModel" to "Quest 3"
        )
    )

    private val IOS_SPEC = InnertubeClientSpec(
        clientName = "IOS",
        clientVersion = "19.45.4",
        clientIdHeader = "5",
        userAgent = IOS_INNERTUBE_USER_AGENT,
        extraClientFields = mapOf(
            "deviceMake" to "Apple",
            "deviceModel" to "iPhone16,2",
            "osName" to "iPhone",
            "osVersion" to "18.1.0.22B83"
        )
    )

    private val TV_EMBED_SPEC = InnertubeClientSpec(
        clientName = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
        clientVersion = "2.0",
        clientIdHeader = "85",
        userAgent = TV_EMBED_USER_AGENT,
        useTvEmbeddedContext = true
    )

    /**
     * Section 1.1: Parallel Extraction Race (`supervisorScope` + `async(Dispatchers.IO)`)
     * Launches `ANDROID_VR`, `IOS`, `TVHTML5_SIMPLY_EMBEDDED_PLAYER`, Cobalt, and Piped concurrently
     * with a strict 2200ms timeout per branch and returns the first successful stream list immediately.
     */
    private suspend fun resolveYoutubeStream(
        originalUrl: String,
        videoId: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata = supervisorScope {
        val defaultThumb = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
        val firstWinner = CompletableDeferred<InnertubeExtractionResult>()

        val vrDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(2200L) {
                querySingleInnertubeClient(videoId, ANDROID_VR_SPEC)
            }?.also { res ->
                if (res.qualities.isNotEmpty()) firstWinner.complete(res)
            }
        }

        val iosDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(2200L) {
                querySingleInnertubeClient(videoId, IOS_SPEC)
            }?.also { res ->
                if (res.qualities.isNotEmpty()) firstWinner.complete(res)
            }
        }

        val tvDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(2200L) {
                querySingleInnertubeClient(videoId, TV_EMBED_SPEC)
            }?.also { res ->
                if (res.qualities.isNotEmpty()) firstWinner.complete(res)
            }
        }

        val pipedDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(2200L) {
                queryPipedSingleInstance("https://pipedapi.kavin.rocks/streams/$videoId")
            }?.also { res ->
                if (res.qualities.isNotEmpty()) firstWinner.complete(res)
            }
        }

        val cobaltDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(2200L) {
                val list = queryCobaltStream("https://www.youtube.com/watch?v=$videoId")
                if (list.isNotEmpty()) InnertubeExtractionResult(qualities = list) else null
            }?.also { res ->
                if (res.qualities.isNotEmpty()) firstWinner.complete(res)
            }
        }

        val oEmbedDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(1200L) {
                fetchYoutubeOEmbed(videoId)
            }
        }

        val fastResult = withTimeoutOrNull(2200L) {
            firstWinner.await()
        }

        val completedResults = listOfNotNull(
            fastResult,
            if (vrDeferred.isCompleted) runCatching { vrDeferred.getCompleted() }.getOrNull() else null,
            if (iosDeferred.isCompleted) runCatching { iosDeferred.getCompleted() }.getOrNull() else null,
            if (tvDeferred.isCompleted) runCatching { tvDeferred.getCompleted() }.getOrNull() else null,
            if (pipedDeferred.isCompleted) runCatching { pipedDeferred.getCompleted() }.getOrNull() else null,
            if (cobaltDeferred.isCompleted) runCatching { cobaltDeferred.getCompleted() }.getOrNull() else null
        ).ifEmpty {
            listOfNotNull(
                vrDeferred.await(),
                iosDeferred.await(),
                tvDeferred.await(),
                pipedDeferred.await(),
                cobaltDeferred.await()
            )
        }

        vrDeferred.cancel()
        iosDeferred.cancel()
        tvDeferred.cancel()
        pipedDeferred.cancel()
        cobaltDeferred.cancel()

        val oEmbedMeta = if (oEmbedDeferred.isCompleted) {
            runCatching { oEmbedDeferred.getCompleted() }.getOrNull()
        } else {
            withTimeoutOrNull(300L) { oEmbedDeferred.await() }
        }
        oEmbedDeferred.cancel()

        var resolvedTitle = customTitle.trim().ifBlank { oEmbedMeta?.first ?: "" }
        var resolvedAuthor = oEmbedMeta?.second ?: "YouTube"
        var resolvedDurationSec = 0L

        val mergedMap = linkedMapOf<String, StreamQualityOption>()
        for (res in completedResults) {
            if (resolvedTitle.isBlank() && res.title.isNotBlank()) resolvedTitle = res.title
            if ((resolvedAuthor.isBlank() || resolvedAuthor == "YouTube") && res.author.isNotBlank()) {
                resolvedAuthor = res.author
            }
            if (resolvedDurationSec <= 0L && res.durationSec > 0L) {
                resolvedDurationSec = res.durationSec
            }
            for (q in res.qualities) {
                if (q.streamUrl.isNotBlank() && !isRawWebpageWatchUrl(q.streamUrl)) {
                    mergedMap.putIfAbsent("${q.label}_${q.isAudioOnly}_${q.isHlsManifest}", q)
                }
            }
        }

        val finalQualities = mergedMap.values.sortedWith(
            compareByDescending<StreamQualityOption> { !it.isAudioOnly }
                .thenByDescending { it.resolutionHeight }
                .thenByDescending { it.fps }
        )

        ResolvedStreamMetadata(
            originalUrl = originalUrl,
            title = resolvedTitle.ifBlank { "YouTube Stream ($videoId)" },
            thumbnailUrl = defaultThumb,
            youtubeVideoId = videoId,
            qualities = finalQualities,
            overrideDecoder = overrideDecoder,
            author = resolvedAuthor,
            durationSec = resolvedDurationSec,
            isYoutube = true
        )
    }

    private suspend fun resolveSocialMediaStream(
        url: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata = supervisorScope {
        val hostLabel = try {
            val h = Uri.parse(url).host?.lowercase(Locale.US) ?: "Social"
            when {
                h.contains("instagram") || h.contains("instagr.am") -> "Instagram"
                h.contains("facebook") || h.contains("fb.watch") -> "Facebook"
                h.contains("tiktok") -> "TikTok"
                h.contains("twitter") || h.contains("x.com") -> "X / Twitter"
                h.contains("vimeo") -> "Vimeo"
                h.contains("reddit") -> "Reddit"
                else -> "Web Stream"
            }
        } catch (_: Exception) {
            "Social Video"
        }

        val firstWinner = CompletableDeferred<List<StreamQualityOption>>()

        val cobaltDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(2200L) {
                queryCobaltStream(url)
            }?.also { list ->
                if (list.isNotEmpty()) firstWinner.complete(list)
            }
        }

        val openGraphDeferred = async(Dispatchers.IO) {
            withTimeoutOrNull(2200L) {
                extractOpenGraphVideoUrl(url)
            }?.also { (_, directUrl) ->
                if (!directUrl.isNullOrBlank()) {
                    firstWinner.complete(
                        listOf(
                            StreamQualityOption(
                                label = "HD Direct ($hostLabel)",
                                resolutionHeight = 1080,
                                streamUrl = directUrl,
                                mimeType = if (directUrl.contains(".m3u8")) "application/x-mpegURL" else "video/mp4",
                                isAudioOnly = false,
                                isHlsManifest = directUrl.contains(".m3u8"),
                                userAgent = DEFAULT_BROWSER_USER_AGENT
                            )
                        )
                    )
                }
            }
        }

        val fastQualities = withTimeoutOrNull(2200L) {
            firstWinner.await()
        } ?: emptyList()

        val ogMeta = if (openGraphDeferred.isCompleted) {
            runCatching { openGraphDeferred.getCompleted() }.getOrNull()
        } else null

        cobaltDeferred.cancel()
        openGraphDeferred.cancel()

        val finalTitle = customTitle.trim().ifBlank {
            ogMeta?.first?.takeIf { it.isNotBlank() } ?: "$hostLabel Video Stream"
        }

        val validQualities = fastQualities.filter {
            it.streamUrl.isNotBlank() && !isRawWebpageWatchUrl(it.streamUrl)
        }

        ResolvedStreamMetadata(
            originalUrl = url,
            title = finalTitle,
            thumbnailUrl = "",
            youtubeVideoId = null,
            qualities = validQualities,
            overrideDecoder = overrideDecoder,
            author = hostLabel,
            durationSec = 0L,
            isYoutube = false
        )
    }

    private fun fetchYoutubeOEmbed(videoId: String): Pair<String, String>? {
        val endpoint = "https://www.youtube.com/oembed?url=https://www.youtube.com/watch?v=$videoId&format=json"
        return try {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 1200
                readTimeout = 1200
                setRequestProperty("User-Agent", DEFAULT_BROWSER_USER_AGENT)
            }
            if (conn.responseCode in 200..299) {
                val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                val json = JSONObject(body)
                val title = json.optString("title", "")
                val author = json.optString("author_name", "YouTube")
                title to author
            } else null
        } catch (_: Exception) {
            null
        }
    }

    private fun querySingleInnertubeClient(
        videoId: String,
        spec: InnertubeClientSpec
    ): InnertubeExtractionResult? {
        return try {
            val endpoint = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 2000
                readTimeout = 2000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("User-Agent", spec.userAgent)
                setRequestProperty("X-YouTube-Client-Name", spec.clientIdHeader)
                setRequestProperty("X-YouTube-Client-Version", spec.clientVersion)
                setRequestProperty("Origin", "https://www.youtube.com")
            }

            val clientJson = JSONObject().apply {
                put("clientName", spec.clientName)
                put("clientVersion", spec.clientVersion)
                put("hl", "en")
                put("gl", "US")
                spec.extraClientFields.forEach { (k, v) -> put(k, v) }
            }

            val contextJson = JSONObject().apply {
                put("client", clientJson)
                if (spec.useTvEmbeddedContext) {
                    put(
                        "thirdParty",
                        JSONObject().apply {
                            put("embedUrl", "https://www.youtube.com/")
                        }
                    )
                }
            }

            val payload = JSONObject().apply {
                put("videoId", videoId)
                put("context", contextJson)
                put("contentCheckOk", true)
                put("racyCheckOk", true)
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            if (conn.responseCode !in 200..299) return null

            val responseBody = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
            val root = JSONObject(responseBody)
            val videoDetails = root.optJSONObject("videoDetails")
            val parsedTitle = videoDetails?.optString("title", "") ?: ""
            val parsedAuthor = videoDetails?.optString("author", "") ?: ""
            val parsedDurationSec = videoDetails?.optString("lengthSeconds", "0")?.toLongOrNull() ?: 0L

            val streamingData = root.optJSONObject("streamingData") ?: return null
            val qualities = mutableListOf<StreamQualityOption>()

            // 1. Direct progressive muxed formats (video+audio together, e.g. 720p / 360p)
            val formats = streamingData.optJSONArray("formats") ?: JSONArray()
            for (i in 0 until formats.length()) {
                val fmt = formats.optJSONObject(i) ?: continue
                val url = fmt.optString("url", "")
                if (url.isBlank()) continue
                val mimeRaw = fmt.optString("mimeType", "video/mp4")
                val cleanMime = mimeRaw.substringBefore(";").trim().ifBlank { "video/mp4" }
                val height = fmt.optInt("height", 0)
                val fps = fmt.optInt("fps", 30)
                val qualityLabel = when {
                    height >= 2160 -> "2160p 4K"
                    height >= 1440 -> "1440p QHD"
                    height >= 1080 -> "1080p Full HD"
                    height >= 720 -> "720p HD"
                    height >= 480 -> "480p SD"
                    height > 0 -> "${height}p"
                    else -> fmt.optString("qualityLabel", "720p HD").ifBlank { "720p HD" }
                }
                qualities.add(
                    StreamQualityOption(
                        label = qualityLabel,
                        resolutionHeight = if (height > 0) height else 720,
                        streamUrl = url,
                        audioStreamUrl = null,
                        mimeType = cleanMime,
                        isAudioOnly = false,
                        isHlsManifest = false,
                        fps = fps,
                        userAgent = spec.userAgent
                    )
                )
            }

            // 2. Adaptive formats: find best M4A / WebM audio stream & pair with 1080p / 1440p / 2160p 4K video streams
            val adaptive = streamingData.optJSONArray("adaptiveFormats") ?: JSONArray()
            var bestAudioUrl: String? = null
            var bestAudioMime = "audio/mp4"
            var bestAudioBitrate = -1

            for (i in 0 until adaptive.length()) {
                val fmt = adaptive.optJSONObject(i) ?: continue
                val url = fmt.optString("url", "")
                if (url.isBlank()) continue
                val mimeRaw = fmt.optString("mimeType", "")
                if (mimeRaw.startsWith("audio/")) {
                    val bitrate = fmt.optInt("bitrate", 0)
                    val prefersMp4 = mimeRaw.contains("mp4", ignoreCase = true)
                    val score = bitrate + if (prefersMp4) 50_000 else 0
                    if (score > bestAudioBitrate) {
                        bestAudioBitrate = score
                        bestAudioUrl = url
                        bestAudioMime = mimeRaw.substringBefore(";").trim().ifBlank { "audio/mp4" }
                    }
                }
            }

            if (bestAudioUrl != null) {
                for (i in 0 until adaptive.length()) {
                    val fmt = adaptive.optJSONObject(i) ?: continue
                    val url = fmt.optString("url", "")
                    if (url.isBlank()) continue
                    val mimeRaw = fmt.optString("mimeType", "")
                    if (!mimeRaw.startsWith("video/")) continue
                    val height = fmt.optInt("height", 0)
                    if (height < 360) continue
                    val fps = fmt.optInt("fps", 30)
                    val cleanMime = mimeRaw.substringBefore(";").trim().ifBlank { "video/mp4" }
                    val label = when {
                        height >= 2160 -> if (fps >= 50) "2160p 4K 60fps" else "2160p 4K"
                        height >= 1440 -> if (fps >= 50) "1440p QHD 60fps" else "1440p QHD"
                        height >= 1080 -> if (fps >= 50) "1080p Full HD 60fps" else "1080p Full HD"
                        height >= 720 -> if (fps >= 50) "720p HD 60fps" else "720p HD"
                        height >= 480 -> "480p SD"
                        else -> "${height}p"
                    }
                    if (qualities.none { it.resolutionHeight == height && !it.isAudioOnly }) {
                        qualities.add(
                            StreamQualityOption(
                                label = label,
                                resolutionHeight = height,
                                streamUrl = url,
                                audioStreamUrl = bestAudioUrl,
                                mimeType = cleanMime,
                                isAudioOnly = false,
                                isHlsManifest = false,
                                fps = fps,
                                userAgent = spec.userAgent
                            )
                        )
                    }
                }

                qualities.add(
                    StreamQualityOption(
                        label = "Audio Only (${(bestAudioBitrate.coerceAtLeast(128_000) / 1000)} kbps)",
                        resolutionHeight = 0,
                        streamUrl = bestAudioUrl,
                        audioStreamUrl = null,
                        mimeType = bestAudioMime,
                        isAudioOnly = true,
                        isHlsManifest = false,
                        userAgent = spec.userAgent
                    )
                )
            }

            // 3. HLS Manifest URL (from IOS client or Live streams)
            val hlsManifestUrl = streamingData.optString("hlsManifestUrl", "")
            if (hlsManifestUrl.isNotBlank()) {
                qualities.add(
                    StreamQualityOption(
                        label = "Auto Adaptive (HLS 1080p/4K)",
                        resolutionHeight = 1080,
                        streamUrl = hlsManifestUrl,
                        audioStreamUrl = null,
                        mimeType = "application/x-mpegURL",
                        isAudioOnly = false,
                        isHlsManifest = true,
                        userAgent = spec.userAgent
                    )
                )
            }

            if (qualities.isEmpty()) null else InnertubeExtractionResult(
                title = parsedTitle,
                author = parsedAuthor,
                durationSec = parsedDurationSec,
                qualities = qualities
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun queryCobaltStream(targetUrl: String): List<StreamQualityOption> {
        val result = mutableListOf<StreamQualityOption>()
        val endpoints = listOf("https://api.cobalt.tools/api/json", "https://api.cobalt.tools/")
        for (endpoint in endpoints) {
            try {
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 1900
                    readTimeout = 1900
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("User-Agent", DEFAULT_BROWSER_USER_AGENT)
                }
                val payload = JSONObject().apply {
                    put("url", targetUrl)
                    put("vQuality", "1080")
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
                    it.write(payload.toString())
                    it.flush()
                }
                if (conn.responseCode in 200..299) {
                    val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                    val json = JSONObject(body)
                    val directUrl = json.optString("url", "")
                    if (directUrl.isNotBlank() && !isRawWebpageWatchUrl(directUrl)) {
                        result.add(
                            StreamQualityOption(
                                label = "1080p Full HD (Direct)",
                                resolutionHeight = 1080,
                                streamUrl = directUrl,
                                mimeType = "video/mp4",
                                isAudioOnly = false,
                                isHlsManifest = directUrl.contains(".m3u8"),
                                userAgent = DEFAULT_BROWSER_USER_AGENT
                            )
                        )
                        return result
                    }
                }
            } catch (_: Exception) {
            }
        }
        return result
    }

    private fun extractOpenGraphVideoUrl(targetUrl: String): Pair<String, String?>? {
        return try {
            val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 1900
                readTimeout = 1900
                setRequestProperty("User-Agent", DEFAULT_BROWSER_USER_AGENT)
            }
            if (conn.responseCode !in 200..299) return null
            val html = BufferedReader(InputStreamReader(conn.inputStream)).use { reader ->
                val sb = StringBuilder()
                val buf = CharArray(8192)
                var total = 0
                while (total < 180_000) {
                    val n = reader.read(buf)
                    if (n <= 0) break
                    sb.append(buf, 0, n)
                    total += n
                }
                sb.toString()
            }
            val titleMatch = Regex("""<meta\s+property=["']og:title["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
            val videoMatch =
                Regex("""<meta\s+property=["']og:video(?::secure_url|:url)?["']\s+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(html)
                    ?: Regex("""["']video_url["']\s*:\s*["']([^"']+)["']""").find(html)
                    ?: Regex("""["']contentUrl["']\s*:\s*["']([^"']+\.mp4[^"']*)["']""").find(html)

            val rawTitle = titleMatch?.groupValues?.getOrNull(1)?.replace("&amp;", "&") ?: ""
            val rawVideo = videoMatch?.groupValues?.getOrNull(1)
                ?.replace("\\u0026", "&")
                ?.replace("\\/", "/")
                ?.replace("&amp;", "&")

            rawTitle to rawVideo
        } catch (_: Exception) {
            null
        }
    }

    private fun queryPipedSingleInstance(endpoint: String): InnertubeExtractionResult? {
        return try {
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 1900
                readTimeout = 1900
                setRequestProperty("User-Agent", DEFAULT_BROWSER_USER_AGENT)
            }
            if (conn.responseCode !in 200..299) return null
            val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
            val json = JSONObject(body)
            val title = json.optString("title", "")
            val uploader = json.optString("uploader", "YouTube")
            val duration = json.optLong("duration", 0L)
            val hls = json.optString("hls", "")
            val qualities = mutableListOf<StreamQualityOption>()
            if (hls.isNotBlank()) {
                qualities.add(
                    StreamQualityOption(
                        label = "Auto Adaptive (HLS)",
                        resolutionHeight = 1080,
                        streamUrl = hls,
                        mimeType = "application/x-mpegURL",
                        isAudioOnly = false,
                        isHlsManifest = true,
                        userAgent = DEFAULT_BROWSER_USER_AGENT
                    )
                )
            }
            val videoStreams = json.optJSONArray("videoStreams") ?: JSONArray()
            for (i in 0 until videoStreams.length()) {
                val vs = videoStreams.optJSONObject(i) ?: continue
                val videoOnly = vs.optBoolean("videoOnly", false)
                if (videoOnly) continue
                val url = vs.optString("url", "")
                if (url.isBlank()) continue
                val qLabel = vs.optString("quality", "720p")
                val height = qLabel.filter { it.isDigit() }.toIntOrNull() ?: 720
                qualities.add(
                    StreamQualityOption(
                        label = "$qLabel HD",
                        resolutionHeight = height,
                        streamUrl = url,
                        mimeType = vs.optString("mimeType", "video/mp4"),
                        isAudioOnly = false,
                        isHlsManifest = false,
                        userAgent = DEFAULT_BROWSER_USER_AGENT
                    )
                )
            }
            if (qualities.isEmpty()) null else InnertubeExtractionResult(title, uploader, duration, qualities)
        } catch (_: Exception) {
            null
        }
    }
}
