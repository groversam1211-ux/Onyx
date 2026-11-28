package com.example.player

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Dedicated, leak-free scrubbing thumbnail extractor backed by ONE persistent
 * [MediaMetadataRetriever] per loaded video, a single-threaded conflated IO worker
 * (zero backlog on high-Hz drags), and a bounded 16 MB [LruCache].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SeekPreviewExtractor(context: Context) {

    private val appContext: Context = context.applicationContext
    private val decodeDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + decodeDispatcher)

    private val generation = AtomicLong(0L)
    private val cacheLock = Any()

    // Bounded 16 MB bitmap cache keyed by quantized bucket timestamp (ms)
    private val bitmapCache = object : LruCache<Long, Bitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: Long, value: Bitmap): Int {
            return value.allocationByteCount.coerceAtLeast(1)
        }
    }

    private val _previewBitmap = MutableStateFlow<Bitmap?>(null)
    val previewBitmap: StateFlow<Bitmap?> = _previewBitmap.asStateFlow()

    private val _isPreviewAvailable = MutableStateFlow(false)
    val isPreviewAvailable: StateFlow<Boolean> = _isPreviewAvailable.asStateFlow()

    @Volatile
    private var currentUri: Uri? = null

    @Volatile
    private var currentFilePath: String? = null

    @Volatile
    private var currentDurationMs: Long = 0L

    @Volatile
    private var sourceSupported: Boolean = false

    // Accessed strictly on decodeDispatcher
    private var retriever: MediaMetadataRetriever? = null
    private var retrieverInitializedForGen: Long = -1L
    private var retrieverFailedForGen: Long = -1L
    private var consecutiveNullDecodes: Int = 0

    private var requestChannel: Channel<Long>? = null
    private var workerJob: Job? = null

    fun setMediaSource(
        uri: Uri?,
        filePath: String?,
        durationMs: Long,
        isNetwork: Boolean
    ) {
        val cleanPath = filePath?.takeIf { it.isNotBlank() }
        val isRemote = isNetwork || isRemoteUri(uri)
        if (uri == null || isRemote) {
            clearAndRelease()
            return
        }

        val sameSource = currentUri == uri && currentFilePath == cleanPath && sourceSupported
        if (sameSource) {
            if (durationMs > 0L) {
                currentDurationMs = durationMs
            }
            return
        }

        val nextGen = generation.incrementAndGet()
        currentUri = uri
        currentFilePath = cleanPath
        currentDurationMs = durationMs.coerceAtLeast(0L)
        sourceSupported = true

        synchronized(cacheLock) {
            bitmapCache.evictAll()
        }
        _previewBitmap.value = null
        _isPreviewAvailable.value = true

        // Tear down any previous worker/retriever on the single-threaded IO dispatcher
        stopWorkerAndScheduleRetrieverRelease()
        startWorkerForGeneration(nextGen, uri, cleanPath)
    }

    fun updateDuration(durationMs: Long) {
        if (durationMs > 0L) {
            currentDurationMs = durationMs
        }
    }

    fun requestFrame(targetPosMs: Long) {
        if (!sourceSupported || !_isPreviewAvailable.value) return
        val snappedMs = quantizeTimestampMs(targetPosMs)

        // Instant synchronous RAM cache hit (zero coroutine / IO latency when scrubbing back & forth)
        val cached = synchronized(cacheLock) { bitmapCache.get(snappedMs) }
        if (cached != null && !cached.isRecycled) {
            _previewBitmap.value = cached
            return
        }

        // Conflated send: overwrites any unconsumed older target so the worker decodes ONLY the latest finger position
        requestChannel?.trySend(snappedMs)
    }

    /**
     * Immediately evicts all cached thumbnails from RAM (critical for Private Vault privacy),
     * cancels any active decode worker, and releases the underlying MediaMetadataRetriever.
     */
    fun clearAndRelease() {
        generation.incrementAndGet()
        currentUri = null
        currentFilePath = null
        currentDurationMs = 0L
        sourceSupported = false

        synchronized(cacheLock) {
            bitmapCache.evictAll()
        }
        _previewBitmap.value = null
        _isPreviewAvailable.value = false

        stopWorkerAndScheduleRetrieverRelease()
    }

    private fun quantizeTimestampMs(targetPosMs: Long): Long {
        val dur = currentDurationMs.coerceAtLeast(1L)
        val safeMaxMs = (dur - 250L).coerceAtLeast(0L)
        val clamped = targetPosMs.coerceIn(0L, safeMaxMs)
        val bucketMs = (dur / 240L).coerceIn(1_000L, 4_000L)
        return (clamped / bucketMs) * bucketMs
    }

    private fun isRemoteUri(uri: Uri?): Boolean {
        if (uri == null) return true
        val scheme = uri.scheme?.lowercase() ?: ""
        return scheme == "http" || scheme == "https" || scheme == "rtsp" || scheme == "rtmp"
    }

    private fun stopWorkerAndScheduleRetrieverRelease() {
        workerJob?.cancel()
        workerJob = null
        requestChannel?.close()
        requestChannel = null
        scope.launch {
            releaseRetrieverOnIoThread()
        }
    }

    private fun startWorkerForGeneration(
        gen: Long,
        uri: Uri,
        filePath: String?
    ) {
        val channel = Channel<Long>(Channel.CONFLATED)
        requestChannel = channel
        workerJob = scope.launch {
            // Ensure previous retriever is released before opening a new one
            releaseRetrieverOnIoThread()
            consecutiveNullDecodes = 0
            try {
                for (snappedMs in channel) {
                    if (generation.get() != gen) break

                    // Re-check cache in case an earlier request populated this bucket
                    val cached = synchronized(cacheLock) { bitmapCache.get(snappedMs) }
                    if (cached != null && !cached.isRecycled) {
                        if (generation.get() == gen) {
                            _previewBitmap.value = cached
                        }
                        continue
                    }

                    val activeRetriever = ensureRetrieverReadyOnIoThread(gen, uri, filePath)
                    if (activeRetriever == null) {
                        if (generation.get() == gen) {
                            _isPreviewAvailable.value = false
                            _previewBitmap.value = null
                        }
                        break
                    }

                    val bitmap = decodeScaledKeyframeOnIoThread(activeRetriever, snappedMs)
                    if (generation.get() != gen) {
                        break
                    }

                    if (bitmap != null && !bitmap.isRecycled) {
                        consecutiveNullDecodes = 0
                        synchronized(cacheLock) {
                            if (generation.get() == gen) {
                                bitmapCache.put(snappedMs, bitmap)
                            }
                        }
                        if (generation.get() == gen) {
                            _previewBitmap.value = bitmap
                        }
                    } else {
                        consecutiveNullDecodes++
                        val hasAnyValidFrame = _previewBitmap.value != null
                        if (!hasAnyValidFrame && consecutiveNullDecodes >= 2) {
                            _isPreviewAvailable.value = false
                            releaseRetrieverOnIoThread()
                            break
                        }
                    }
                }
            } catch (_: Throwable) {
                if (generation.get() == gen && _previewBitmap.value == null) {
                    _isPreviewAvailable.value = false
                }
            }
        }
    }

    private fun ensureRetrieverReadyOnIoThread(
        gen: Long,
        uri: Uri,
        filePath: String?
    ): MediaMetadataRetriever? {
        if (retrieverFailedForGen == gen) return null
        if (retriever != null && retrieverInitializedForGen == gen) return retriever

        releaseRetrieverOnIoThread()
        if (generation.get() != gen) return null

        val instance = MediaMetadataRetriever()
        return try {
            val readableFile = filePath?.let { File(it) }?.takeIf { it.exists() && it.canRead() }
            when {
                readableFile != null -> {
                    // Covers standard local files AND Private Vault `.onyx_vault/*.bin` files
                    instance.setDataSource(readableFile.absolutePath)
                }
                uri.scheme.equals("file", ignoreCase = true) && !uri.path.isNullOrBlank() -> {
                    instance.setDataSource(uri.path)
                }
                else -> {
                    instance.setDataSource(appContext, uri)
                }
            }
            if (generation.get() != gen) {
                runCatching { instance.release() }
                null
            } else {
                retriever = instance
                retrieverInitializedForGen = gen
                instance
            }
        } catch (_: Throwable) {
            runCatching { instance.release() }
            retrieverFailedForGen = gen
            null
        }
    }

    private fun decodeScaledKeyframeOnIoThread(
        activeRetriever: MediaMetadataRetriever,
        snappedMs: Long
    ): Bitmap? {
        val timeUs = snappedMs.coerceAtLeast(0L) * 1_000L
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                activeRetriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    TARGET_WIDTH_PX,
                    TARGET_HEIGHT_PX
                )
            } else {
                val raw = activeRetriever.getFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                ) ?: return null
                scaleBitmapToBounds(raw, TARGET_WIDTH_PX, TARGET_HEIGHT_PX)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun scaleBitmapToBounds(source: Bitmap, maxWidth: Int, maxHeight: Int): Bitmap {
        val srcW = source.width
        val srcH = source.height
        if (srcW <= 0 || srcH <= 0) return source
        if (srcW <= maxWidth && srcH <= maxHeight) return source
        val scale = min(maxWidth.toFloat() / srcW.toFloat(), maxHeight.toFloat() / srcH.toFloat())
        val dstW = (srcW * scale).roundToInt().coerceAtLeast(1)
        val dstH = (srcH * scale).roundToInt().coerceAtLeast(1)
        return try {
            val scaled = Bitmap.createScaledBitmap(source, dstW, dstH, true)
            if (scaled !== source) {
                source.recycle()
            }
            scaled
        } catch (_: Throwable) {
            source
        }
    }

    private fun releaseRetrieverOnIoThread() {
        val old = retriever
        retriever = null
        retrieverInitializedForGen = -1L
        if (old != null) {
            runCatching { old.release() }
        }
    }

    companion object {
        private const val TARGET_WIDTH_PX = 480
        private const val TARGET_HEIGHT_PX = 270
        private const val MAX_CACHE_BYTES = 16 * 1024 * 1024 // 16 MB bounded RAM cache
    }
}
