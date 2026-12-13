package com.example.ui.player

import android.content.Intent
import androidx.annotation.OptIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import com.example.data.NetworkStreamResolver
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

const val DEFAULT_ONYX_STREAM_USER_AGENT: String = NetworkStreamResolver.DEFAULT_STREAM_USER_AGENT
const val ONYX_HTTP_CONNECT_TIMEOUT_MS: Int = 15_000
const val ONYX_HTTP_READ_TIMEOUT_MS: Int = 15_000
private const val ONYX_HEAD_PROBE_TIMEOUT_MS: Int = 3_500
private const val MAX_CUSTOM_HEADER_COUNT: Int = 32
private const val MAX_HEADER_VALUE_LENGTH: Int = 2048
private const val MAX_EXTERNAL_TITLE_LENGTH: Int = 200

private val VALID_HTTP_HEADER_NAME_REGEX = Regex("^[A-Za-z0-9!#$%&'*+\\-.^_`|~]+$")

@Immutable
data class OnyxMappedPlaybackError(
    val friendlyMessage: String,
    val technicalDetails: String,
    val title: String = "Unable to Play Video"
)

@Immutable
data class OnyxRemoteStreamProbeResult(
    val isHtmlWebpage: Boolean = false,
    val detectedMimeType: String? = null,
    val contentType: String? = null
)

fun isHttpStreamUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val trimmed = url.trim()
    return trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
}

/**
 * Strips CR/LF and control characters from header names/values and enforces safe HTTP header syntax.
 */
fun sanitizeHttpHeaders(rawHeaders: Map<String, String>): Map<String, String> {
    if (rawHeaders.isEmpty()) return emptyMap()
    val sanitized = LinkedHashMap<String, String>(rawHeaders.size.coerceAtMost(MAX_CUSTOM_HEADER_COUNT))
    for ((rawKey, rawValue) in rawHeaders) {
        if (sanitized.size >= MAX_CUSTOM_HEADER_COUNT) break
        val key = rawKey
            .replace("\r", "")
            .replace("\n", "")
            .trim()
        val value = rawValue
            .replace("\r", "")
            .replace("\n", "")
            .filter { it >= ' ' && it != '\u007F' }
            .trim()
            .take(MAX_HEADER_VALUE_LENGTH)
        if (key.isEmpty() || value.isEmpty()) continue
        if (!VALID_HTTP_HEADER_NAME_REGEX.matches(key)) continue
        sanitized[key] = value
    }
    return sanitized
}

fun buildCustomStreamHeaders(
    userAgent: String = "",
    referer: String = "",
    extraHeaders: Map<String, String> = emptyMap()
): Map<String, String> {
    val merged = LinkedHashMap<String, String>()
    merged.putAll(sanitizeHttpHeaders(extraHeaders))
    val cleanUa = userAgent
        .replace("\r", "")
        .replace("\n", "")
        .filter { it >= ' ' && it != '\u007F' }
        .trim()
    if (cleanUa.isNotEmpty()) {
        merged.keys.removeAll { it.equals("User-Agent", ignoreCase = true) }
        merged["User-Agent"] = cleanUa
    }
    val cleanReferer = referer
        .replace("\r", "")
        .replace("\n", "")
        .filter { it >= ' ' && it != '\u007F' }
        .trim()
    if (cleanReferer.isNotEmpty()) {
        merged.keys.removeAll { it.equals("Referer", ignoreCase = true) }
        merged["Referer"] = cleanReferer
    }
    return sanitizeHttpHeaders(merged)
}

/**
 * Parses the optional `title` extra from external `ACTION_VIEW` intents (VLC / MX Player / Stremio / Jellyfin).
 */
fun parseExternalIntentTitle(intent: Intent?): String? {
    val raw = intent?.getStringExtra("title") ?: return null
    val clean = raw
        .replace("\r", " ")
        .replace("\n", " ")
        .filter { it >= ' ' && it != '\u007F' }
        .trim()
        .take(MAX_EXTERNAL_TITLE_LENGTH)
    return clean.takeIf { it.isNotEmpty() }
}

/**
 * Parses the optional `headers` extra from external `ACTION_VIEW` intents:
 * supports the standard MX Player / Jellyfin / Stremio alternating `String[]` format
 * `[key0, val0, key1, val1, ...]` as well as a fallback `Bundle` of string entries.
 */
fun parseExternalIntentHeaders(intent: Intent?): Map<String, String> {
    if (intent == null) return emptyMap()
    val rawMap = LinkedHashMap<String, String>()

    val arrayExtra = runCatching { intent.getStringArrayExtra("headers") }.getOrNull()
    if (arrayExtra != null && arrayExtra.size >= 2) {
        var i = 0
        while (i + 1 < arrayExtra.size) {
            val k = arrayExtra[i]
            val v = arrayExtra[i + 1]
            if (!k.isNullOrBlank() && !v.isNullOrBlank()) {
                rawMap[k] = v
            }
            i += 2
        }
    } else {
        val bundleExtra = runCatching { intent.getBundleExtra("headers") }.getOrNull()
        if (bundleExtra != null) {
            for (key in bundleExtra.keySet()) {
                val value = bundleExtra.getString(key)
                if (!key.isNullOrBlank() && !value.isNullOrBlank()) {
                    rawMap[key] = value
                }
            }
        }
    }

    return sanitizeHttpHeaders(rawMap)
}

/**
 * Builds a hardened Media3 [DefaultHttpDataSource.Factory] with cross-protocol redirects,
 * 15s connect/read timeouts, a clean default User-Agent, and optional custom request headers.
 */
@OptIn(UnstableApi::class)
fun buildHardenedHttpDataSourceFactory(
    headers: Map<String, String> = emptyMap()
): DefaultHttpDataSource.Factory {
    val sanitizedHeaders = sanitizeHttpHeaders(headers)
    val customUserAgent = sanitizedHeaders.entries
        .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
        ?.value
        ?.takeIf { it.isNotBlank() }
    val effectiveUserAgent = customUserAgent ?: DEFAULT_ONYX_STREAM_USER_AGENT
    val requestProps = LinkedHashMap<String, String>()
    for ((k, v) in sanitizedHeaders) {
        if (!k.equals("User-Agent", ignoreCase = true)) {
            requestProps[k] = v
        }
    }

    return DefaultHttpDataSource.Factory()
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(ONYX_HTTP_CONNECT_TIMEOUT_MS)
        .setReadTimeoutMs(ONYX_HTTP_READ_TIMEOUT_MS)
        .setUserAgent(effectiveUserAgent)
        .apply {
            if (requestProps.isNotEmpty()) {
                setDefaultRequestProperties(requestProps)
            }
        }
}

fun createWebpagePlaybackError(url: String): OnyxMappedPlaybackError {
    val cleanUrl = url.trim().take(180)
    return OnyxMappedPlaybackError(
        friendlyMessage = "This link opens a webpage, not a direct video stream. Use a direct video (.mp4, .mkv, .webm) or stream (.m3u8, .mpd) URL.",
        technicalDetails = "Content-Type: text/html\nURL: $cleanUrl"
    )
}

/**
 * Maps Media3 [PlaybackException] codes into concise, human-readable messages so minified
 * ProGuard/R8 extractor dumps never surface in the default UI, while preserving raw technical
 * diagnostics behind an opt-in collapsible section.
 */
@OptIn(UnstableApi::class)
fun mapPlaybackError(error: PlaybackException): OnyxMappedPlaybackError {
    val friendlyMessage = when (error.errorCode) {
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED -> {
            "This link doesn't point to a direct video or stream. Make sure it's a direct video file (.mp4, .mkv, .webm) or stream (.m3u8, .mpd), not a webpage."
        }

        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> {
            val httpStatus = findInvalidHttpResponseCode(error)
            when (httpStatus) {
                403 -> "Server refused playback (HTTP 403). Try adding custom Referer / User-Agent headers."
                401 -> "Server requires authorization (HTTP 401). Try adding custom headers."
                404 -> "Video not found or link expired (HTTP 404)."
                410 -> "Video link has expired or been removed (HTTP 410)."
                null -> "Stream server returned an HTTP error response."
                else -> "Stream server returned HTTP $httpStatus."
            }
        }

        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> {
            "Couldn't reach the stream server. Check your internet connection or verify the URL."
        }

        else -> {
            "Unable to play this video. The file may be corrupted or use an unsupported format."
        }
    }

    val rawCauseMessage = error.cause?.message?.trim()?.takeIf { it.isNotEmpty() }
        ?: error.message?.trim()?.takeIf { it.isNotEmpty() }
    val technicalDetails = buildString {
        append(error.errorCodeName)
        if (!rawCauseMessage.isNullOrBlank() && rawCauseMessage != error.errorCodeName) {
            append("\n")
            append(rawCauseMessage.take(360))
        }
    }

    return OnyxMappedPlaybackError(
        friendlyMessage = friendlyMessage,
        technicalDetails = technicalDetails
    )
}

@OptIn(UnstableApi::class)
private fun findInvalidHttpResponseCode(error: Throwable?): Int? {
    var cursor: Throwable? = error
    var depth = 0
    while (cursor != null && depth < 10) {
        if (cursor is HttpDataSource.InvalidResponseCodeException) {
            return cursor.responseCode
        }
        cursor = cursor.cause
        depth++
    }
    return null
}

/**
 * Lightweight remote `HEAD` pre-check on [Dispatchers.IO] strictly for `http://` and `https://` URLs.
 * NEVER touches `file://`, `content://`, or Private Vault URIs, and fails open cleanly on any
 * network/timeout/non-HEAD server error so ExoPlayer can still attempt playback normally.
 */
suspend fun probeRemoteStreamUrl(
    url: String,
    headers: Map<String, String> = emptyMap()
): OnyxRemoteStreamProbeResult {
    if (!isHttpStreamUrl(url)) {
        return OnyxRemoteStreamProbeResult()
    }
    return withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val sanitizedHeaders = sanitizeHttpHeaders(headers)
            val parsedUrl = URL(url.trim())
            val conn = (parsedUrl.openConnection() as? HttpURLConnection)
                ?: return@withContext OnyxRemoteStreamProbeResult()
            connection = conn
            conn.requestMethod = "HEAD"
            conn.connectTimeout = ONYX_HEAD_PROBE_TIMEOUT_MS
            conn.readTimeout = ONYX_HEAD_PROBE_TIMEOUT_MS
            conn.instanceFollowRedirects = true

            var hasCustomUa = false
            for ((k, v) in sanitizedHeaders) {
                if (k.equals("User-Agent", ignoreCase = true)) {
                    hasCustomUa = true
                }
                conn.setRequestProperty(k, v)
            }
            if (!hasCustomUa) {
                conn.setRequestProperty("User-Agent", DEFAULT_ONYX_STREAM_USER_AGENT)
            }

            conn.connect()
            val rawContentType = conn.contentType?.trim()?.takeIf { it.isNotEmpty() }
            val normalizedType = rawContentType?.lowercase(Locale.ROOT).orEmpty()

            when {
                normalizedType.startsWith("text/html") -> OnyxRemoteStreamProbeResult(
                    isHtmlWebpage = true,
                    contentType = rawContentType
                )
                normalizedType.contains("mpegurl") -> OnyxRemoteStreamProbeResult(
                    detectedMimeType = MimeTypes.APPLICATION_M3U8,
                    contentType = rawContentType
                )
                normalizedType.contains("dash+xml") -> OnyxRemoteStreamProbeResult(
                    detectedMimeType = MimeTypes.APPLICATION_MPD,
                    contentType = rawContentType
                )
                else -> OnyxRemoteStreamProbeResult(contentType = rawContentType)
            }
        } catch (_: Throwable) {
            // Fail open: servers rejecting HEAD or timing out still play normally through ExoPlayer.
            OnyxRemoteStreamProbeResult()
        } finally {
            runCatching { connection?.disconnect() }
        }
    }
}

/**
 * Smoked translucent monochrome glass playback error dialog showing a concise human-readable
 * message by default, with an opt-in collapsible "Technical details" panel.
 */
@Composable
fun OnyxPlaybackErrorDialog(
    error: OnyxMappedPlaybackError,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showTechnicalDetails by remember(error) { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(24.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .padding(24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .widthIn(min = 300.dp, max = 380.dp)
                .clip(cardShape)
                .background(Color.Black.copy(alpha = 0.88f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), cardShape)
                .padding(horizontal = 24.dp, vertical = 22.dp)
                .testTag("playback_error_card")
        ) {
            Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = "Playback error",
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(34.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = error.title,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = error.friendlyMessage,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
                color = Color.White.copy(alpha = 0.84f),
                textAlign = TextAlign.Center
            )

            if (error.technicalDetails.isNotBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                        .clickable { showTechnicalDetails = !showTechnicalDetails }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("playback_error_technical_toggle")
                ) {
                    Text(
                        text = "Technical details",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.5.sp,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = if (showTechnicalDetails) {
                            Icons.Default.ExpandLess
                        } else {
                            Icons.Default.ExpandMore
                        },
                        contentDescription = if (showTechnicalDetails) {
                            "Hide technical details"
                        } else {
                            "Show technical details"
                        },
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showTechnicalDetails,
                    enter = fadeIn(tween(160)) + expandVertically(tween(180)),
                    exit = fadeOut(tween(140)) + shrinkVertically(tween(160))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                            .heightIn(max = 120.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("playback_error_technical_details")
                    ) {
                        Text(
                            text = error.technicalDetails,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = Color.White.copy(alpha = 0.68f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("playback_error_close_button")
            ) {
                Text(
                    text = "Close",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
            }
        }
    }
}
