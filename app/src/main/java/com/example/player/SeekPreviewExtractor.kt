package com.example.player

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.LruCache
import androidx.annotation.OptIn
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.inspector.frame.FrameExtractor
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ExecutionException
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * On-demand GPU-accelerated scrubbing thumbnail extractor powered by Media3 [FrameExtractor]
 * (`androidx.media3:media3-inspector-frame:1.11.1`) with automatic fallback to a single-instance
 * [MediaMetadataRetriever] on unsupported containers/codecs.
 *
 * Decoder starvation protection:
 * - NEVER pre-warms or holds [FrameExtractor] open during normal playback or pause.
 * - Instantiates [FrameExtractor] (or fallback [MediaMetadataRetriever]) ONLY while actively
 *   scrubbing (`onScrubStart()`).
 * - On `onScrubStop()`, retains the decoded `16 MB` [ImageBitmap] RAM cache (evicted on video
 *   switch / Vault exit) and closes [FrameExtractor] after a `1500ms` idle delay (cancelled if
 *   the user resumes scrubbing within 1.5s).
 * - On `cancelPendingDecodeForPlaybackResume()`, immediately cancels any in-flight decode and
 *   closes idle extractors so 100% of HW MediaCodec & GPU capacity belongs exclusively to ExoPlayer.
 */
@OptIn(UnstableApi::class, ExperimentalCoroutinesApi::class)
class SeekPreviewExtractor(context: Context) {

    private data class CachedPreviewFrame(
        val imageBitmap: ImageBitmap,
        val byteCount: Int
    )

    private val appContext: Context = context.applicationContext
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val ioFallbackDispatcher = Dispatchers.IO.limitedParallelism(1)

    private val generation = AtomicLong(0L)
    private val cacheLock = Any()

    // Bounded 16 MB ImageBitmap cache keyed by quantized bucket timestamp (ms)
    private val frameCache = object : LruCache<Long, CachedPreviewFrame>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: Long, value: CachedPreviewFrame): Int {
            return value.byteCount.coerceAtLeast(1)
        }
    }

    private val _previewImageBitmap = MutableStateFlow<ImageBitmap?>(null)
    val previewImageBitmap: StateFlow<ImageBitmap?> = _previewImageBitmap.asStateFlow()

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

    @Volatile
    private var isScrubbingActive: Boolean = false

    // Primary engine state — accessed strictly on Dispatchers.Main.immediate
    private var frameExtractor: FrameExtractor? = null
    private var frameExtractorGen: Long = -1L
    private var frameExtractorFailedGen: Long = -1L
    private var inFlightFuture: ListenableFuture<FrameExtractor.Frame>? = null
    private var inFlightSnappedMs: Long = -1L
    private var inFlightStartRealtimeMs: Long = 0L

    // Fallback engine state — accessed strictly on ioFallbackDispatcher
    private var fallbackRetriever: MediaMetadataRetriever? = null
    private var fallbackRetrieverGen: Long = -1L
    private var fallbackRetrieverFailedGen: Long = -1L
    private var consecutiveFallbackNulls: Int = 0

    private var requestChannel: Channel<Long>? = null
    private var workerJob: Job? = null
    private var workerGen: Long = -1L
    private var idleReleaseJob: Job? = null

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

        generation.incrementAndGet()
        currentUri = uri
        currentFilePath = cleanPath
        currentDurationMs = durationMs.coerceAtLeast(0L)
        sourceSupported = true
        isScrubbingActive = false

        synchronized(cacheLock) {
            frameCache.evictAll()
        }
        _previewImageBitmap.value = null
        _isPreviewAvailable.value = true

        // Tear down any previous video's extractor immediately; do NOT open a new FrameExtractor
        // until the user actually begins scrubbing via onScrubStart().
        stopWorkerAndReleaseExtractors()
    }

    fun updateDuration(durationMs: Long) {
        if (durationMs > 0L) {
            currentDurationMs = durationMs
        }
    }

    /**
     * Called when the user begins dragging the SeekBar or horizontal scrub gesture.
     * Cancels any pending 1500ms idle close and activates on-demand extraction.
     */
    fun onScrubStart() {
        if (!sourceSupported || !_isPreviewAvailable.value) return
        idleReleaseJob?.cancel()
        idleReleaseJob = null
        isScrubbingActive = true
        ensureWorkerRunningForCurrentSource()
    }

    /**
     * Called when scrubbing finishes or is canceled.
     * Immediately cancels any trailing in-flight decode so ExoPlayer's single-commit seek has
     * full HW decoder priority, keeps the decoded 16 MB [ImageBitmap] cache warm in RAM, and
     * releases [FrameExtractor] / fallback retriever after a `1500ms` idle delay.
     */
    fun onScrubStop() {
        isScrubbingActive = false
        cancelInFlightAndDrainChannel()
        val expectedGen = generation.get()
        idleReleaseJob?.cancel()
        idleReleaseJob = mainScope.launch {
            delay(IDLE_RELEASE_DELAY_MS)
            if (!isScrubbingActive && generation.get() == expectedGen) {
                stopWorkerAndReleaseExtractors()
            }
        }
    }

    /**
     * Called whenever playback resumes (`play()` / `togglePlayPause()`).
     * Immediately aborts any pending preview frame decode and closes idle extractors so 100% of
     * the hardware decoder and GPU belongs exclusively to ExoPlayer (while keeping the RAM cache).
     */
    fun cancelPendingDecodeForPlaybackResume() {
        isScrubbingActive = false
        idleReleaseJob?.cancel()
        idleReleaseJob = null
        cancelInFlightAndDrainChannel()
        stopWorkerAndReleaseExtractors()
    }

    fun requestFrame(targetPosMs: Long) {
        if (!sourceSupported || !_isPreviewAvailable.value || !isScrubbingActive) return
        val bucketMs = computeBucketMs()
        val snappedMs = quantizeTimestampMs(targetPosMs, bucketMs)

        // 1. Instant synchronous RAM cache hit (0ms latency when scrubbing back & forth)
        val cached = synchronized(cacheLock) { frameCache.get(snappedMs) }
        if (cached != null) {
            _previewImageBitmap.value = cached.imageBitmap
            return
        }

        ensureWorkerRunningForCurrentSource()

        // 2. Smart cancellation: abort an in-flight FrameExtractor decode ONLY if the user jumped
        // far away (> 10 buckets) AND the decode has already been running > 90ms; otherwise let
        // the current frame finish painting so fast drags stream continuous frames without starving.
        val activeFuture = inFlightFuture
        if (activeFuture != null && inFlightSnappedMs >= 0L) {
            val jumpedFar = abs(snappedMs - inFlightSnappedMs) > (bucketMs * 10L)
            val elapsedMs = SystemClock.elapsedRealtime() - inFlightStartRealtimeMs
            if (jumpedFar && elapsedMs > 90L) {
                runCatching { activeFuture.cancel(false) }
                inFlightFuture = null
                inFlightSnappedMs = -1L
            }
        }

        // 3. Conflated latest-target delivery (zero stale backlog)
        requestChannel?.trySend(snappedMs)
    }

    /**
     * Immediately evicts all cached thumbnails from RAM (critical for Private Vault privacy),
     * cancels any active decode worker, closes [FrameExtractor] on its owning thread, and
     * releases any fallback [MediaMetadataRetriever].
     */
    fun clearAndRelease() {
        generation.incrementAndGet()
        currentUri = null
        currentFilePath = null
        currentDurationMs = 0L
        sourceSupported = false
        isScrubbingActive = false

        synchronized(cacheLock) {
            frameCache.evictAll()
        }
        _previewImageBitmap.value = null
        _isPreviewAvailable.value = false

        stopWorkerAndReleaseExtractors()
    }

    private fun computeBucketMs(): Long {
        val dur = currentDurationMs.coerceAtLeast(1L)
        return (dur / 260L).coerceIn(1_000L, 3_000L)
    }

    private fun quantizeTimestampMs(targetPosMs: Long, bucketMs: Long): Long {
        val dur = currentDurationMs.coerceAtLeast(1L)
        val safeMaxMs = (dur - 250L).coerceAtLeast(0L)
        val clamped = targetPosMs.coerceIn(0L, safeMaxMs)
        return (clamped / bucketMs) * bucketMs
    }

    private fun isRemoteUri(uri: Uri?): Boolean {
        if (uri == null) return true
        val scheme = uri.scheme?.lowercase() ?: ""
        return scheme == "http" || scheme == "https" || scheme == "rtsp" || scheme == "rtmp"
    }

    private fun cancelInFlightAndDrainChannel() {
        val activeFuture = inFlightFuture
        inFlightFuture = null
        inFlightSnappedMs = -1L
        if (activeFuture != null) {
            runCatching { activeFuture.cancel(false) }
        }
        requestChannel?.tryReceive()
    }

    private fun ensureWorkerRunningForCurrentSource() {
        val uri = currentUri ?: return
        val cleanPath = currentFilePath
        val gen = generation.get()
        if (workerJob?.isActive == true && workerGen == gen && requestChannel != null) {
            return
        }
        startWorkerForGeneration(gen, uri, cleanPath)
    }

    private fun stopWorkerAndReleaseExtractors() {
        idleReleaseJob?.cancel()
        idleReleaseJob = null
        workerJob?.cancel()
        workerJob = null
        workerGen = -1L
        requestChannel?.close()
        requestChannel = null

        mainScope.launch {
            closeFrameExtractorOnMain()
            withContext(ioFallbackDispatcher) {
                releaseFallbackRetrieverOnIo()
            }
        }
    }

    private fun startWorkerForGeneration(
        gen: Long,
        uri: Uri,
        filePath: String?
    ) {
        workerJob?.cancel()
        requestChannel?.close()
        val channel = Channel<Long>(Channel.CONFLATED)
        requestChannel = channel
        workerGen = gen
        workerJob = mainScope.launch {
            try {
                for (snappedMs in channel) {
                    if (generation.get() != gen) break
                    if (!isScrubbingActive) continue

                    // Re-check cache in case an earlier request populated this bucket
                    val cached = synchronized(cacheLock) { frameCache.get(snappedMs) }
                    if (cached != null) {
                        if (generation.get() == gen && isScrubbingActive) {
                            _previewImageBitmap.value = cached.imageBitmap
                        }
                        continue
                    }

                    // Primary path: GPU-accelerated Media3 FrameExtractor (created strictly on-demand)
                    var decodedBitmap: Bitmap? = null
                    var wasJumpCancelled = false

                    if (frameExtractorFailedGen != gen) {
                        val extractor = ensureFrameExtractorReadyOnMain(gen, uri, filePath)
                        if (extractor != null) {
                            try {
                                val future = extractor.getFrame(snappedMs)
                                inFlightFuture = future
                                inFlightSnappedMs = snappedMs
                                inFlightStartRealtimeMs = SystemClock.elapsedRealtime()
                                val frame = future.awaitResult()
                                if (inFlightFuture === future) {
                                    inFlightFuture = null
                                    inFlightSnappedMs = -1L
                                }
                                decodedBitmap = frame.bitmap
                            } catch (ce: CancellationException) {
                                // Distinguish intentional jump/stop cancellation vs worker teardown
                                if (generation.get() != gen) throw ce
                                inFlightFuture = null
                                inFlightSnappedMs = -1L
                                wasJumpCancelled = true
                            } catch (_: Throwable) {
                                inFlightFuture = null
                                inFlightSnappedMs = -1L
                                frameExtractorFailedGen = gen
                                closeFrameExtractorOnMain()
                            }
                        }
                    }

                    if (wasJumpCancelled || !isScrubbingActive) {
                        continue
                    }
                    if (generation.get() != gen) break

                    // Automatic fallback: single-instance MediaMetadataRetriever (360x202 CLOSEST_SYNC)
                    if (decodedBitmap == null && frameExtractorFailedGen == gen) {
                        val fallbackResult = withContext(ioFallbackDispatcher) {
                            if (!isScrubbingActive || generation.get() != gen) {
                                null
                            } else {
                                decodeWithFallbackRetrieverOnIo(gen, uri, filePath, snappedMs)
                            }
                        }
                        if (generation.get() != gen) break
                        if (!isScrubbingActive) continue
                        if (fallbackResult != null) {
                            decodedBitmap = fallbackResult
                        } else if (_previewImageBitmap.value == null && consecutiveFallbackNulls >= 2) {
                            _isPreviewAvailable.value = false
                            withContext(ioFallbackDispatcher) { releaseFallbackRetrieverOnIo() }
                            break
                        }
                    }

                    val bmp = decodedBitmap
                    if (bmp != null && !bmp.isRecycled && generation.get() == gen) {
                        val cachedEntry = withContext(Dispatchers.Default) {
                            CachedPreviewFrame(
                                imageBitmap = bmp.asImageBitmap(),
                                byteCount = bmp.allocationByteCount.coerceAtLeast(1)
                            )
                        }
                        if (generation.get() == gen) {
                            synchronized(cacheLock) {
                                if (generation.get() == gen) {
                                    frameCache.put(snappedMs, cachedEntry)
                                }
                            }
                            if (isScrubbingActive) {
                                _previewImageBitmap.value = cachedEntry.imageBitmap
                            }
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                if (generation.get() == gen && _previewImageBitmap.value == null) {
                    _isPreviewAvailable.value = false
                }
            }
        }
    }

    private fun ensureFrameExtractorReadyOnMain(
        gen: Long,
        uri: Uri,
        filePath: String?
    ): FrameExtractor? {
        if (frameExtractorFailedGen == gen || !isScrubbingActive) return null
        if (frameExtractor != null && frameExtractorGen == gen) return frameExtractor

        closeFrameExtractorOnMain()
        if (generation.get() != gen || !isScrubbingActive) return null

        return try {
            val readableFile = filePath?.let { File(it) }?.takeIf { it.exists() && it.canRead() }
            val mediaUri = if (readableFile != null) Uri.fromFile(readableFile) else uri
            val mediaItem = MediaItem.fromUri(mediaUri)
            val created = FrameExtractor.Builder(appContext, mediaItem)
                .setSeekParameters(SeekParameters.CLOSEST_SYNC)
                .setEffects(listOf(Presentation.createForHeight(GPU_PREVIEW_HEIGHT_PX)))
                .build()
            if (generation.get() != gen || !isScrubbingActive) {
                runCatching { created.close() }
                null
            } else {
                frameExtractor = created
                frameExtractorGen = gen
                created
            }
        } catch (_: Throwable) {
            frameExtractorFailedGen = gen
            null
        }
    }

    private fun closeFrameExtractorOnMain() {
        val activeFuture = inFlightFuture
        inFlightFuture = null
        inFlightSnappedMs = -1L
        if (activeFuture != null) {
            runCatching { activeFuture.cancel(false) }
        }
        val old = frameExtractor
        frameExtractor = null
        frameExtractorGen = -1L
        if (old != null) {
            runCatching { old.close() }
        }
    }

    private fun decodeWithFallbackRetrieverOnIo(
        gen: Long,
        uri: Uri,
        filePath: String?,
        snappedMs: Long
    ): Bitmap? {
        val activeRetriever = ensureFallbackRetrieverReadyOnIo(gen, uri, filePath)
        if (activeRetriever == null) {
            consecutiveFallbackNulls++
            return null
        }
        val timeUs = snappedMs.coerceAtLeast(0L) * 1_000L
        val decoded = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                activeRetriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    FALLBACK_WIDTH_PX,
                    FALLBACK_HEIGHT_PX
                )
            } else {
                val raw = activeRetriever.getFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                )
                raw?.let { scaleBitmapToBounds(it, FALLBACK_WIDTH_PX, FALLBACK_HEIGHT_PX) }
            }
        } catch (_: Throwable) {
            null
        }
        if (decoded != null && !decoded.isRecycled) {
            consecutiveFallbackNulls = 0
            return decoded
        }
        consecutiveFallbackNulls++
        return null
    }

    private fun ensureFallbackRetrieverReadyOnIo(
        gen: Long,
        uri: Uri,
        filePath: String?
    ): MediaMetadataRetriever? {
        if (fallbackRetrieverFailedGen == gen || !isScrubbingActive) return null
        if (fallbackRetriever != null && fallbackRetrieverGen == gen) return fallbackRetriever

        releaseFallbackRetrieverOnIo()
        if (generation.get() != gen || !isScrubbingActive) return null

        val instance = MediaMetadataRetriever()
        return try {
            val readableFile = filePath?.let { File(it) }?.takeIf { it.exists() && it.canRead() }
            when {
                readableFile != null -> instance.setDataSource(readableFile.absolutePath)
                uri.scheme.equals("file", ignoreCase = true) && !uri.path.isNullOrBlank() -> {
                    instance.setDataSource(uri.path)
                }
                else -> instance.setDataSource(appContext, uri)
            }
            if (generation.get() != gen || !isScrubbingActive) {
                runCatching { instance.release() }
                null
            } else {
                fallbackRetriever = instance
                fallbackRetrieverGen = gen
                instance
            }
        } catch (_: Throwable) {
            runCatching { instance.release() }
            fallbackRetrieverFailedGen = gen
            null
        }
    }

    private fun releaseFallbackRetrieverOnIo() {
        val old = fallbackRetriever
        fallbackRetriever = null
        fallbackRetrieverGen = -1L
        consecutiveFallbackNulls = 0
        if (old != null) {
            runCatching { old.release() }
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

    private suspend fun <T> ListenableFuture<T>.awaitResult(): T =
        suspendCancellableCoroutine { cont ->
            addListener(
                {
                    if (!cont.isActive) return@addListener
                    try {
                        cont.resume(get())
                    } catch (e: ExecutionException) {
                        cont.resumeWithException(e.cause ?: e)
                    } catch (t: Throwable) {
                        cont.resumeWithException(t)
                    }
                },
                { runnable -> runnable.run() }
            )
            cont.invokeOnCancellation {
                cancel(false)
            }
        }

    companion object {
        private const val GPU_PREVIEW_HEIGHT_PX = 180
        private const val FALLBACK_WIDTH_PX = 360
        private const val FALLBACK_HEIGHT_PX = 202
        private const val MAX_CACHE_BYTES = 16 * 1024 * 1024 // 16 MB bounded RAM cache
        private const val IDLE_RELEASE_DELAY_MS = 1_500L
    }
}
