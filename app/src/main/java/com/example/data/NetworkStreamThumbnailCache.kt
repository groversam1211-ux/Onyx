package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Local-only disk cache for Network Stream thumbnails captured directly from active
 * ExoPlayer playback frames via PixelCopy / TextureView (zero extra network bandwidth).
 *
 * Files are stored strictly under `context.cacheDir/stream_thumbs/<sha256_of_url>.jpg`.
 */
object NetworkStreamThumbnailCache {
    private const val CACHE_DIR_NAME = "stream_thumbs"
    private const val MAX_WIDTH_PX = 320
    private const val MAX_HEIGHT_PX = 180
    private const val MIN_DIM_PX = 64
    private const val JPEG_QUALITY = 80

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _cacheVersion = MutableStateFlow(0L)
    val cacheVersion: StateFlow<Long> = _cacheVersion.asStateFlow()

    fun isRemoteHttpUrl(url: String?): Boolean {
        val trimmed = url?.trim().orEmpty()
        return trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
    }

    fun detectStreamFormatLabel(url: String): String {
        val cleanPath = url.trim().substringBefore('?').substringBefore('#').lowercase(Locale.US)
        val lowerFull = url.trim().lowercase(Locale.US)
        return when {
            cleanPath.endsWith(".m3u8") || lowerFull.contains(".m3u8") || lowerFull.contains("/hls/") -> "HLS"
            cleanPath.endsWith(".mp4") || cleanPath.endsWith(".m4v") -> "MP4"
            cleanPath.endsWith(".mkv") -> "MKV"
            cleanPath.endsWith(".webm") -> "WEBM"
            cleanPath.endsWith(".mpd") || lowerFull.contains(".mpd") -> "DASH"
            else -> "STREAM"
        }
    }

    fun getThumbnailFile(context: Context, url: String): File {
        val dir = File(context.cacheDir, CACHE_DIR_NAME)
        val hash = sha256Hex(url.trim())
        return File(dir, "$hash.jpg")
    }

    fun hasCachedThumbnail(context: Context, url: String): Boolean {
        if (url.isBlank()) return false
        return runCatching {
            val f = getThumbnailFile(context, url)
            f.exists() && f.length() > 512L
        }.getOrDefault(false)
    }

    fun loadCachedBitmap(context: Context, url: String): Bitmap? {
        if (url.isBlank()) return null
        return runCatching {
            val file = getThumbnailFile(context, url)
            if (!file.exists() || file.length() <= 0L) return null
            BitmapFactory.decodeFile(file.absolutePath)
        }.getOrNull()
    }

    fun deleteCachedThumbnail(context: Context, url: String) {
        if (url.isBlank()) return
        val appCtx = context.applicationContext
        ioScope.launch {
            runCatching {
                val file = getThumbnailFile(appCtx, url)
                if (file.exists() && file.delete()) {
                    _cacheVersion.value = _cacheVersion.value + 1L
                }
            }
        }
    }

    /**
     * Safely captures one downscaled (~320x180) frame directly from the active [PlayerView]'s
     * SurfaceView (via PixelCopy on API 26+) or TextureView and persists it off the main thread.
     */
    fun captureFromPlayerView(
        context: Context,
        playerView: PlayerView?,
        url: String,
        onFinished: ((Boolean) -> Unit)? = null
    ) {
        if (!isRemoteHttpUrl(url) || playerView == null) {
            onFinished?.invoke(false)
            return
        }
        val appCtx = context.applicationContext
        val surfaceView = playerView.videoSurfaceView as? SurfaceView
        val textureView = playerView.videoSurfaceView as? TextureView

        if (surfaceView != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val holderSurface = surfaceView.holder?.surface
                val srcW = surfaceView.width
                val srcH = surfaceView.height
                if (holderSurface == null || !holderSurface.isValid || srcW <= 0 || srcH <= 0) {
                    onFinished?.invoke(false)
                    return
                }
                val (targetW, targetH) = computeTargetSize(srcW, srcH)
                val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                PixelCopy.request(
                    surfaceView,
                    bitmap,
                    { copyResult ->
                        if (copyResult == PixelCopy.SUCCESS) {
                            persistBitmapAsync(appCtx, url, bitmap, onFinished)
                        } else {
                            runCatching { bitmap.recycle() }
                            onFinished?.invoke(false)
                        }
                    },
                    mainHandler
                )
            }.onFailure {
                onFinished?.invoke(false)
            }
            return
        }

        if (textureView != null && textureView.isAvailable && textureView.width > 0 && textureView.height > 0) {
            runCatching {
                val (targetW, targetH) = computeTargetSize(textureView.width, textureView.height)
                val bitmap = textureView.getBitmap(targetW, targetH)
                if (bitmap != null) {
                    persistBitmapAsync(appCtx, url, bitmap, onFinished)
                } else {
                    onFinished?.invoke(false)
                }
            }.onFailure {
                onFinished?.invoke(false)
            }
            return
        }

        onFinished?.invoke(false)
    }

    private fun computeTargetSize(srcWidth: Int, srcHeight: Int): Pair<Int, Int> {
        val aspect = (srcWidth.toFloat() / srcHeight.toFloat().coerceAtLeast(1f)).coerceIn(0.4f, 2.6f)
        val maxAspect = MAX_WIDTH_PX.toFloat() / MAX_HEIGHT_PX.toFloat()
        return if (aspect >= maxAspect) {
            val w = MAX_WIDTH_PX
            val h = (w / aspect).roundToInt().coerceIn(MIN_DIM_PX, MAX_HEIGHT_PX)
            w to h
        } else {
            val h = MAX_HEIGHT_PX
            val w = (h * aspect).roundToInt().coerceIn(MIN_DIM_PX, MAX_WIDTH_PX)
            w to h
        }
    }

    private fun persistBitmapAsync(
        appContext: Context,
        url: String,
        bitmap: Bitmap,
        onFinished: ((Boolean) -> Unit)?
    ) {
        ioScope.launch {
            var saved = false
            try {
                val targetFile = getThumbnailFile(appContext, url)
                val parent = targetFile.parentFile
                if (parent != null && !parent.exists()) {
                    parent.mkdirs()
                }
                val tmpFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
                FileOutputStream(tmpFile).use { fos ->
                    saved = bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
                    fos.flush()
                }
                if (saved && tmpFile.length() > 512L) {
                    if (targetFile.exists()) targetFile.delete()
                    saved = tmpFile.renameTo(targetFile)
                    if (saved) {
                        _cacheVersion.value = _cacheVersion.value + 1L
                    }
                } else {
                    tmpFile.delete()
                    saved = false
                }
            } catch (_: Throwable) {
                saved = false
            } finally {
                runCatching { bitmap.recycle() }
                onFinished?.invoke(saved)
            }
        }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
        val hex = StringBuilder(digest.size * 2)
        for (b in digest) {
            hex.append(String.format(Locale.US, "%02x", b))
        }
        return hex.toString()
    }
}
