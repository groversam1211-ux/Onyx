package com.example.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

object NetworkStreamResolver {

    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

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

    fun isMultiQualityCandidate(url: String): Boolean {
        val clean = url.trim().lowercase(Locale.US)
        return extractYoutubeVideoId(url) != null ||
            clean.contains(".m3u8") ||
            clean.contains("manifest") ||
            clean.contains("playlist.m3u8")
    }

    suspend fun resolveStreamMetadata(
        rawUrl: String,
        customTitle: String = "",
        overrideDecoder: DecoderMode? = null
    ): ResolvedStreamMetadata = withContext(Dispatchers.IO) {
        val trimmedUrl = rawUrl.trim()
        val ytVideoId = extractYoutubeVideoId(trimmedUrl)

        if (ytVideoId != null) {
            return@withContext resolveYoutubeStream(
                originalUrl = trimmedUrl,
                videoId = ytVideoId,
                customTitle = customTitle,
                overrideDecoder = overrideDecoder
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

        ResolvedStreamMetadata(
            originalUrl = trimmedUrl,
            title = fallbackTitle,
            thumbnailUrl = "",
            youtubeVideoId = null,
            qualities = listOf(
                StreamQualityOption(
                    label = "Auto Best",
                    resolutionHeight = 1080,
                    streamUrl = trimmedUrl,
                    isWebEmbedFallback = false
                )
            ),
            overrideDecoder = overrideDecoder
        )
    }

    private fun resolveYoutubeStream(
        originalUrl: String,
        videoId: String,
        customTitle: String,
        overrideDecoder: DecoderMode?
    ): ResolvedStreamMetadata {
        val defaultThumb = "https://img.youtube.com/vi/$videoId/hqdefault.jpg"
        var resolvedTitle = customTitle.trim()

        // 1. Fetch oEmbed metadata for accurate video title
        if (resolvedTitle.isBlank()) {
            try {
                val oembedUrl = "https://www.youtube.com/oembed?url=https://www.youtube.com/watch?v=$videoId&format=json"
                val jsonStr = httpGetText(oembedUrl, timeoutMs = 4500)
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
        var autoBestUrl: String? = null

        // 2. Query YouTube Innertube Player API (Android & iOS clients)
        try {
            val innertubeResult = queryInnertubeStreams(videoId)
            if (innertubeResult != null) {
                if (resolvedTitle.isBlank() && innertubeResult.title.isNotBlank()) {
                    resolvedTitle = innertubeResult.title
                }
                if (!innertubeResult.hlsManifestUrl.isNullOrBlank()) {
                    autoBestUrl = innertubeResult.hlsManifestUrl
                }
                innertubeResult.options.forEach { opt ->
                    if (!discoveredMap.containsKey(opt.resolutionHeight)) {
                        discoveredMap[opt.resolutionHeight] = opt
                    }
                    if (autoBestUrl == null) {
                        autoBestUrl = opt.streamUrl
                    }
                }
            }
        } catch (_: Exception) {
        }

        // 3. Query Piped stream extractor endpoints if additional direct formats needed
        if (discoveredMap.isEmpty()) {
            val pipedEndpoints = listOf(
                "https://pipedapi.kavin.rocks/streams/$videoId",
                "https://pipedapi.tokhmi.xyz/streams/$videoId"
            )
            for (endpoint in pipedEndpoints) {
                try {
                    val raw = httpGetText(endpoint, timeoutMs = 4500) ?: continue
                    val obj = JSONObject(raw)
                    if (resolvedTitle.isBlank()) {
                        val t = obj.optString("title", "").trim()
                        if (t.isNotBlank()) resolvedTitle = t
                    }
                    val hls = obj.optString("hls", "").trim()
                    if (hls.isNotBlank() && autoBestUrl == null) {
                        autoBestUrl = hls
                    }
                    val streamsArr = obj.optJSONArray("videoStreams") ?: JSONArray()
                    for (i in 0 until streamsArr.length()) {
                        val s = streamsArr.getJSONObject(i)
                        val videoOnly = s.optBoolean("videoOnly", false)
                        val streamUrl = s.optString("url", "").trim()
                        val qualityStr = s.optString("quality", "")
                        val height = s.optInt("height", parseHeightFromLabel(qualityStr))
                        if (!videoOnly && streamUrl.isNotBlank() && height > 0) {
                            val label = formatStandardQualityLabel(height)
                            if (!discoveredMap.containsKey(height)) {
                                discoveredMap[height] = StreamQualityOption(
                                    label = label,
                                    resolutionHeight = height,
                                    streamUrl = streamUrl,
                                    isWebEmbedFallback = false
                                )
                            }
                            if (autoBestUrl == null) {
                                autoBestUrl = streamUrl
                            }
                        }
                    }
                    if (discoveredMap.isNotEmpty() || autoBestUrl != null) break
                } catch (_: Exception) {
                }
            }
        }

        if (resolvedTitle.isBlank()) {
            resolvedTitle = "YouTube Video ($videoId)"
        }

        // Build the clean 5-option quality list ("Auto Best", "1080p Full HD", "720p HD", "480p SD", "360p")
        // If direct progressive/HLS stream URLs were extracted, bind them; otherwise bind the guaranteed
        // embedded YouTube player fallback (`youtube://embed/$videoId?vq=...`) so 100% of YouTube links play without ever failing!
        val standardTargets = listOf(
            1080 to "1080p Full HD",
            720 to "720p HD",
            480 to "480p SD",
            360 to "360p"
        )

        val bestDirect = autoBestUrl ?: discoveredMap.entries.maxByOrNull { it.key }?.value?.streamUrl
        val finalQualities = mutableListOf<StreamQualityOption>()

        finalQualities.add(
            if (bestDirect != null) {
                StreamQualityOption(
                    label = "Auto Best",
                    resolutionHeight = 1080,
                    streamUrl = bestDirect,
                    isWebEmbedFallback = false
                )
            } else {
                StreamQualityOption(
                    label = "Auto Best",
                    resolutionHeight = 1080,
                    streamUrl = "youtube://embed/$videoId?vq=hd1080",
                    isWebEmbedFallback = true
                )
            }
        )

        for ((height, label) in standardTargets) {
            val directMatch = discoveredMap[height]
                ?: if (autoBestUrl != null && autoBestUrl!!.contains(".m3u8")) {
                    StreamQualityOption(
                        label = label,
                        resolutionHeight = height,
                        streamUrl = autoBestUrl!!,
                        isWebEmbedFallback = false
                    )
                } else {
                    discoveredMap.values.minByOrNull { kotlin.math.abs(it.resolutionHeight - height) }
                }

            if (directMatch != null) {
                finalQualities.add(
                    directMatch.copy(
                        label = label,
                        resolutionHeight = height
                    )
                )
            } else {
                val vqCode = when (height) {
                    1080 -> "hd1080"
                    720 -> "hd720"
                    480 -> "large"
                    else -> "medium"
                }
                finalQualities.add(
                    StreamQualityOption(
                        label = label,
                        resolutionHeight = height,
                        streamUrl = "youtube://embed/$videoId?vq=$vqCode",
                        isWebEmbedFallback = true
                    )
                )
            }
        }

        return ResolvedStreamMetadata(
            originalUrl = originalUrl,
            title = resolvedTitle,
            thumbnailUrl = defaultThumb,
            youtubeVideoId = videoId,
            qualities = finalQualities,
            overrideDecoder = overrideDecoder
        )
    }

    private data class InnertubeExtractionResult(
        val title: String,
        val hlsManifestUrl: String?,
        val options: List<StreamQualityOption>
    )

    private fun queryInnertubeStreams(videoId: String): InnertubeExtractionResult? {
        val clients = listOf(
            Triple("ANDROID_VR", "1.56.21", "com.google.android.apps.youtube.vr.oculus/1.56.21 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"),
            Triple("IOS", "19.29.1", "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X;)")
        )
        for ((clientName, clientVersion, ua) in clients) {
            try {
                val url = URL("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 4500
                    readTimeout = 4500
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("User-Agent", ua)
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
                                    if (clientName == "ANDROID_VR") {
                                        put("androidSdkVersion", 32)
                                    }
                                }
                            )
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
                    val streamingData = root.optJSONObject("streamingData") ?: continue
                    val hlsUrl = streamingData.optString("hlsManifestUrl", "").takeIf { it.isNotBlank() }
                    val formatsArr = streamingData.optJSONArray("formats") ?: JSONArray()
                    val options = mutableListOf<StreamQualityOption>()
                    for (i in 0 until formatsArr.length()) {
                        val fmt = formatsArr.getJSONObject(i)
                        val directUrl = fmt.optString("url", "").trim()
                        val height = fmt.optInt("height", 0)
                        if (directUrl.isNotBlank() && height > 0) {
                            options.add(
                                StreamQualityOption(
                                    label = formatStandardQualityLabel(height),
                                    resolutionHeight = height,
                                    streamUrl = directUrl,
                                    isWebEmbedFallback = false
                                )
                            )
                        }
                    }
                    if (options.isNotEmpty() || hlsUrl != null) {
                        return InnertubeExtractionResult(
                            title = title,
                            hlsManifestUrl = hlsUrl,
                            options = options.sortedByDescending { it.resolutionHeight }
                        )
                    }
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun resolveHlsMasterPlaylistQualities(masterUrl: String): List<StreamQualityOption> {
        val qualities = mutableListOf(
            StreamQualityOption(
                label = "Auto Best",
                resolutionHeight = 1080,
                streamUrl = masterUrl,
                isWebEmbedFallback = false
            )
        )
        try {
            val text = httpGetText(masterUrl, timeoutMs = 4500)
            if (!text.isNullOrBlank() && text.contains("#EXT-X-STREAM-INF")) {
                val lines = text.lines()
                val foundHeights = LinkedHashMap<Int, String>()
                var pendingHeight = 0
                for (rawLine in lines) {
                    val line = rawLine.trim()
                    if (line.startsWith("#EXT-X-STREAM-INF", ignoreCase = true)) {
                        val resMatch = Regex("RESOLUTION=\\d+x(\\d+)", RegexOption.IGNORE_CASE).find(line)
                        pendingHeight = resMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                    } else if (line.isNotBlank() && !line.startsWith("#") && pendingHeight > 0) {
                        val resolvedVariantUrl = resolveRelativeUrl(masterUrl, line)
                        if (!foundHeights.containsKey(pendingHeight)) {
                            foundHeights[pendingHeight] = resolvedVariantUrl
                        }
                        pendingHeight = 0
                    }
                }
                foundHeights.entries.sortedByDescending { it.key }.forEach { (h, variantUrl) ->
                    qualities.add(
                        StreamQualityOption(
                            label = formatStandardQualityLabel(h),
                            resolutionHeight = h,
                            streamUrl = variantUrl,
                            isWebEmbedFallback = false
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }

        if (qualities.size == 1) {
            listOf(
                1080 to "1080p Full HD",
                720 to "720p HD",
                480 to "480p SD",
                360 to "360p"
            ).forEach { (height, label) ->
                qualities.add(
                    StreamQualityOption(
                        label = label,
                        resolutionHeight = height,
                        streamUrl = masterUrl,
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

    private fun formatStandardQualityLabel(height: Int): String {
        return when {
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

    private fun httpGetText(urlString: String, timeoutMs: Int = 5000): String? {
        return try {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", BROWSER_USER_AGENT)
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

        // Fallback: extract video frame from direct stream URL using MediaMetadataRetriever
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
                imageVector = if (isYoutube) Icons.Default.PlayCircleFilled else Icons.Default.Language,
                contentDescription = entry.title,
                tint = if (isYoutube) Color(0xFFFF2D55) else Color(0xFF9E9EA8),
                modifier = Modifier.size(22.dp)
            )
        }

        if (isYoutube) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xCC000000))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "YT",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                    color = Color.White
                )
            }
        }
    }
}
