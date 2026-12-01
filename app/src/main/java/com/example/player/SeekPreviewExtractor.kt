package com.example.player

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.view.Surface
import androidx.annotation.OptIn
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.nio.ByteBuffer
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Direct-to-Surface Keyframe Preview Engine (`MediaExtractor` + Low-Latency `MediaCodec` -> `TextureView`)
 * for SeekBar slider scrubbing, with automatic fallback to `MediaMetadataRetriever` for unsupported codecs
 * or single-decoder budget chips.
 *
 * Zero-Contention Lifecycle:
 * 1. ~500ms after the main video's first frame renders (`schedulePreWarmAfterFirstFrame()`), opens ONLY a
 *    lightweight C++ `MediaExtractor` on `Dispatchers.IO` (zero `MediaCodec`, zero OpenGL) to keep the
 *    container's keyframe Cues index hot in RAM (<2ms seeks).
 * 2. Lazily configures ONE hardware `MediaCodec` directly onto the preview `TextureView` `Surface` ONLY
 *    while actively dragging the SeekBar slider (`onScrubStart()`), feeding single keyframes with a
 *    monotonically increasing synthetic PTS and NO `MediaCodec.flush()` between consecutive keyframes.
 * 3. Includes a 40ms settled-frame guarantee for OEM decoders with a 1-frame reorder buffer.
 * 4. On `onScrubStop()`, schedules releasing ONLY the preview `MediaCodec` after 800ms of inactivity
 *    (keeping `MediaExtractor` open until video close).
 * 5. On playback resume or horizontal screen-swipe live scrubbing (`cancelPendingDecodeForPlaybackResume()`),
 *    releases the preview `MediaCodec` immediately so 100% of HW decoder bandwidth belongs to ExoPlayer.
 * 6. On video close / Private Vault exit (`clearAndRelease()`), releases BOTH `MediaCodec` and
 *    `MediaExtractor` asynchronously off the Main Thread and clears any fallback bitmap cache.
 */
@OptIn(UnstableApi::class, ExperimentalCoroutinesApi::class)
class SeekPreviewExtractor(context: Context) {

    private data class CachedPreviewFrame(
        val imageBitmap: ImageBitmap,
        val byteCount: Int
    )

    private val appContext: Context = context.applicationContext
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val previewDispatcher = Dispatchers.IO.limitedParallelism(1)

    private val generation = AtomicLong(0L)
    private val latestTargetUs = AtomicLong(NO_TARGET)
    private val cacheLock = Any()

    // Bounded 12 MB ImageBitmap cache used strictly when MediaMetadataRetriever fallback is active
    private val frameCache = object : LruCache<Long, CachedPreviewFrame>(MAX_FALLBACK_CACHE_BYTES) {
        override fun sizeOf(key: Long, value: CachedPreviewFrame): Int {
            return value.byteCount.coerceAtLeast(1)
        }
    }

    private val _previewImageBitmap = MutableStateFlow<ImageBitmap?>(null)
    val previewImageBitmap: StateFlow<ImageBitmap?> = _previewImageBitmap.asStateFlow()

    private val _isPreviewAvailable = MutableStateFlow(false)
    val isPreviewAvailable: StateFlow<Boolean> = _isPreviewAvailable.asStateFlow()

    private val _useBitmapFallback = MutableStateFlow(false)
    val useBitmapFallback: StateFlow<Boolean> = _useBitmapFallback.asStateFlow()

    private val _hasRenderedSurfaceFrame = MutableStateFlow(false)
    val hasRenderedSurfaceFrame: StateFlow<Boolean> = _hasRenderedSurfaceFrame.asStateFlow()

    private val _previewVideoWidth = MutableStateFlow(0)
    val previewVideoWidth: StateFlow<Int> = _previewVideoWidth.asStateFlow()

    private val _previewVideoHeight = MutableStateFlow(0)
    val previewVideoHeight: StateFlow<Int> = _previewVideoHeight.asStateFlow()

    private val _previewVideoRotation = MutableStateFlow(0)
    val previewVideoRotation: StateFlow<Int> = _previewVideoRotation.asStateFlow()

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

    @Volatile
    private var activeSurface: Surface? = null

    @Volatile
    private var activeSurfaceToken: Long = 0L

    // Single-threaded worker state — accessed strictly on previewDispatcher
    private var mediaExtractor: MediaExtractor? = null
    private var extractorGen: Long = -1L
    private var extractorFailedGen: Long = -1L
    private var videoTrackIndex: Int = -1
    private var videoTrackFormat: MediaFormat? = null
    private var videoTrackMime: String? = null
    private var sampleBuffer: ByteBuffer? = null
    private var lastKeyframeBytes: Int = 0

    private var previewCodec: MediaCodec? = null
    private var previewCodecGen: Long = -1L
    private var previewCodecSurfaceToken: Long = -1L
    private var directCodecFailedGen: Long = -1L
    private var syntheticPtsUs: Long = 0L
    private var lastDecodedSyncTimeUs: Long = Long.MIN_VALUE
    private var lastDecodedNeedsSettleFlush: Boolean = false
    private val outputBufferInfo = MediaCodec.BufferInfo()

    // Fallback MediaMetadataRetriever state — accessed strictly on previewDispatcher
    private var fallbackRetriever: MediaMetadataRetriever? = null
    private var fallbackRetrieverGen: Long = -1L
    private var fallbackRetrieverFailedGen: Long = -1L
    private var consecutiveFallbackNulls: Int = 0

    // Coroutine lifecycle handles — accessed on mainScope
    private var wakeChannel: Channel<Unit>? = null
    private var workerJob: Job? = null
    private var workerGen: Long = -1L
    private var preWarmJob: Job? = null
    private var idleCodecReleaseJob: Job? = null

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
        latestTargetUs.set(NO_TARGET)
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
        _useBitmapFallback.value = false
        _hasRenderedSurfaceFrame.value = false
        _previewVideoWidth.value = 0
        _previewVideoHeight.value = 0
        _previewVideoRotation.value = 0

        cancelJobsOnMain()
        mainScope.launch(previewDispatcher) {
            releasePreviewCodecLocked()
            releaseMediaExtractorLocked()
            releaseFallbackRetrieverLocked()
        }
    }

    /**
     * Triggered ~500ms after the main video's first frame renders (`onRenderedFirstFrame`).
     * Opens ONLY a lightweight C++ `MediaExtractor` on `Dispatchers.IO` (zero `MediaCodec`,
     * zero OpenGL) so the container's keyframe index is hot in memory before the user drags
     * the SeekBar slider.
     */
    fun schedulePreWarmAfterFirstFrame() {
        val uri = currentUri ?: return
        if (!sourceSupported) return
        val cleanPath = currentFilePath
        val expectedGen = generation.get()
        preWarmJob?.cancel()
        preWarmJob = mainScope.launch {
            delay(PREWARM_AFTER_FIRST_FRAME_DELAY_MS)
            if (generation.get() != expectedGen || !sourceSupported) return@launch
            withContext(previewDispatcher) {
                if (generation.get() == expectedGen && sourceSupported) {
                    ensureMediaExtractorReadyLocked(expectedGen, uri, cleanPath)
                }
            }
        }
    }

    fun updateDuration(durationMs: Long) {
        if (durationMs > 0L) {
            currentDurationMs = durationMs
        }
    }

    /**
     * Binds the Floating Seek Preview Card's `TextureView` Surface directly to the preview
     * `MediaCodec` worker. Safe to call from the Main Thread when `onSurfaceTextureAvailable` fires.
     */
    fun attachSurface(surface: Surface) {
        activeSurface = surface
        activeSurfaceToken = System.nanoTime()
        wakeChannel?.trySend(Unit)
    }

    /**
     * Unbinds the preview `TextureView` Surface cleanly on `onSurfaceTextureDestroyed` and
     * stops/releases the preview `MediaCodec` off the Main Thread before releasing the Surface.
     */
    fun detachSurface(surface: Surface) {
        val wasActive = (activeSurface === surface)
        if (wasActive) {
            activeSurface = null
            activeSurfaceToken = 0L
        }
        mainScope.launch(previewDispatcher) {
            if (wasActive) {
                releasePreviewCodecLocked()
            }
            runCatching { surface.release() }
        }
    }

    /**
     * Called strictly on SeekBar slider drag start (when `useSeekPreviewCard == true`).
     * Cancels any pending 800ms idle codec teardown and spins up the continuous keyframe pump.
     */
    fun onScrubStart() {
        if (!sourceSupported || !_isPreviewAvailable.value) return
        idleCodecReleaseJob?.cancel()
        idleCodecReleaseJob = null
        preWarmJob?.cancel()
        preWarmJob = null
        isScrubbingActive = true
        ensureWorkerRunningForCurrentSource()
        wakeChannel?.trySend(Unit)
    }

    /**
     * Updates the conflated latest target timestamp (microseconds) with zero queueing of stale frames.
     */
    fun requestFrame(targetPosMs: Long) {
        if (!sourceSupported || !_isPreviewAvailable.value || !isScrubbingActive) return
        val clampedMs = clampPreviewPositionMs(targetPosMs)
        val targetUs = clampedMs * 1_000L

        if (_useBitmapFallback.value) {
            val bucketMs = computeFallbackBucketMs()
            val snappedMs = (clampedMs / bucketMs) * bucketMs
            val cached = synchronized(cacheLock) { frameCache.get(snappedMs) }
            if (cached != null) {
                _previewImageBitmap.value = cached.imageBitmap
                return
            }
        }

        latestTargetUs.set(targetUs)
        ensureWorkerRunningForCurrentSource()
        wakeChannel?.trySend(Unit)
    }

    /**
     * Called when SeekBar slider drag finishes or cancels.
     * Immediately halts pending scrub decodes and schedules releasing ONLY the preview `MediaCodec`
     * after 800ms of inactivity (cancelling if the user touches the SeekBar again within 800ms;
     * keeping `MediaExtractor` hot in RAM until video close).
     */
    fun onScrubStop() {
        isScrubbingActive = false
        latestTargetUs.set(NO_TARGET)
        workerJob?.cancel()
        workerJob = null
        workerGen = -1L
        wakeChannel?.close()
        wakeChannel = null

        val expectedGen = generation.get()
        idleCodecReleaseJob?.cancel()
        idleCodecReleaseJob = mainScope.launch {
            delay(IDLE_CODEC_RELEASE_DELAY_MS)
            if (!isScrubbingActive && generation.get() == expectedGen) {
                withContext(previewDispatcher) {
                    if (!isScrubbingActive && generation.get() == expectedGen) {
                        releasePreviewCodecLocked()
                        releaseFallbackRetrieverLocked()
                    }
                }
            }
        }
    }

    /**
     * Called whenever playback resumes or on-screen horizontal swipe live scrubbing starts.
     * Immediately cancels any idle release timer and releases the preview `MediaCodec` so 100% of
     * hardware decoder bandwidth belongs exclusively to ExoPlayer (while keeping `MediaExtractor` warm).
     */
    fun cancelPendingDecodeForPlaybackResume() {
        isScrubbingActive = false
        latestTargetUs.set(NO_TARGET)
        idleCodecReleaseJob?.cancel()
        idleCodecReleaseJob = null
        workerJob?.cancel()
        workerJob = null
        workerGen = -1L
        wakeChannel?.close()
        wakeChannel = null

        mainScope.launch(previewDispatcher) {
            if (!isScrubbingActive) {
                releasePreviewCodecLocked()
                releaseFallbackRetrieverLocked()
            }
        }
    }

    /**
     * Immediately evicts all cached thumbnails (critical for Private Vault privacy) and releases
     * BOTH `MediaCodec`, `MediaExtractor`, and fallback `MediaMetadataRetriever` asynchronously
     * off the Main Thread.
     */
    fun clearAndRelease() {
        generation.incrementAndGet()
        latestTargetUs.set(NO_TARGET)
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
        _useBitmapFallback.value = false
        _hasRenderedSurfaceFrame.value = false
        _previewVideoWidth.value = 0
        _previewVideoHeight.value = 0
        _previewVideoRotation.value = 0

        cancelJobsOnMain()
        mainScope.launch(previewDispatcher) {
            releasePreviewCodecLocked()
            releaseMediaExtractorLocked()
            releaseFallbackRetrieverLocked()
        }
    }

    private fun cancelJobsOnMain() {
        preWarmJob?.cancel()
        preWarmJob = null
        idleCodecReleaseJob?.cancel()
        idleCodecReleaseJob = null
        workerJob?.cancel()
        workerJob = null
        workerGen = -1L
        wakeChannel?.close()
        wakeChannel = null
    }

    private fun clampPreviewPositionMs(targetPosMs: Long): Long {
        val dur = currentDurationMs
        if (dur <= 0L) return targetPosMs.coerceAtLeast(0L)
        val safeMaxMs = (dur - 250L).coerceAtLeast(0L)
        return targetPosMs.coerceIn(0L, safeMaxMs)
    }

    private fun computeFallbackBucketMs(): Long {
        val dur = currentDurationMs.coerceAtLeast(1L)
        return (dur / 260L).coerceIn(1_000L, 3_000L)
    }

    private fun isRemoteUri(uri: Uri?): Boolean {
        if (uri == null) return true
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: ""
        return scheme == "http" || scheme == "https" || scheme == "rtsp" || scheme == "rtmp"
    }

    private fun ensureWorkerRunningForCurrentSource() {
        val uri = currentUri ?: return
        val cleanPath = currentFilePath
        val gen = generation.get()
        if (workerJob?.isActive == true && workerGen == gen && wakeChannel != null) {
            return
        }
        startWorkerForGeneration(gen, uri, cleanPath)
    }

    private fun startWorkerForGeneration(
        gen: Long,
        uri: Uri,
        filePath: String?
    ) {
        workerJob?.cancel()
        wakeChannel?.close()
        val channel = Channel<Unit>(Channel.CONFLATED)
        wakeChannel = channel
        workerGen = gen
        workerJob = mainScope.launch(previewDispatcher) {
            try {
                while (currentCoroutineContext().isActive && generation.get() == gen && isScrubbingActive) {
                    val targetUs = latestTargetUs.get()
                    if (targetUs == NO_TARGET) {
                        channel.receive()
                        continue
                    }

                    if (directCodecFailedGen != gen) {
                        val surface = activeSurface
                        val surfaceToken = activeSurfaceToken
                        if (surface == null || !surface.isValid || surfaceToken == 0L) {
                            // TextureView is still mounting; wait briefly for attachSurface()
                            withTimeoutOrNull(35L) { channel.receive() }
                            continue
                        }

                        val decodedOk = decodeKeyframeDirectToSurfaceLocked(
                            gen = gen,
                            uri = uri,
                            filePath = filePath,
                            surface = surface,
                            surfaceToken = surfaceToken,
                            targetUs = targetUs
                        )

                        if (!decodedOk && directCodecFailedGen == gen) {
                            // Seamless immediate fallback for this same targetUs so the card never stays black
                            decodeFallbackBitmapLocked(gen, uri, filePath, targetUs / 1_000L)
                            continue
                        }

                        // Settled-Frame Guarantee: if the OEM hardware decoder buffered this keyframe
                        // in its 1-frame reorder queue without outputting immediately, wait up to 40ms
                        // for targetUs to settle; if still unchanged, re-queue/flush once so the preview
                        // card ALWAYS lands on the exact resting frame.
                        if (latestTargetUs.get() == targetUs && lastDecodedNeedsSettleFlush) {
                            val woken = withTimeoutOrNull(SETTLED_FRAME_WAIT_MS) { channel.receive() }
                            if (woken == null &&
                                generation.get() == gen &&
                                isScrubbingActive &&
                                latestTargetUs.get() == targetUs &&
                                directCodecFailedGen != gen
                            ) {
                                val currentSurface = activeSurface
                                if (currentSurface != null && currentSurface.isValid && activeSurfaceToken == surfaceToken) {
                                    flushSettledKeyframeToSurfaceLocked(gen)
                                }
                            }
                        } else if (latestTargetUs.get() == targetUs) {
                            channel.receive()
                        }
                    } else {
                        decodeFallbackBitmapLocked(gen, uri, filePath, targetUs / 1_000L)
                        if (latestTargetUs.get() == targetUs) {
                            channel.receive()
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                if (generation.get() == gen) {
                    directCodecFailedGen = gen
                    _useBitmapFallback.value = true
                }
            }
        }
    }

    // =========================================================================
    // 1. LIGHTWEIGHT C++ MEDIAEXTRACTOR (ZERO MEDIACODEC / ZERO OPENGL)
    // =========================================================================

    private fun ensureMediaExtractorReadyLocked(
        gen: Long,
        uri: Uri,
        filePath: String?
    ): MediaExtractor? {
        if (extractorFailedGen == gen) return null
        if (mediaExtractor != null && extractorGen == gen && videoTrackFormat != null) {
            return mediaExtractor
        }

        releaseMediaExtractorLocked()
        if (generation.get() != gen) return null

        val extractor = MediaExtractor()
        return try {
            val readableFile = filePath?.let { File(it) }?.takeIf { it.exists() && it.canRead() }
            when {
                readableFile != null -> extractor.setDataSource(readableFile.absolutePath)
                uri.scheme.equals("file", ignoreCase = true) && !uri.path.isNullOrBlank() -> {
                    extractor.setDataSource(uri.path!!)
                }
                else -> extractor.setDataSource(appContext, uri, null)
            }

            var selectedIdx = -1
            var selectedFmt: MediaFormat? = null
            var selectedMime: String? = null
            val trackCount = extractor.trackCount
            for (i in 0 until trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME)
                if (mime != null && mime.startsWith("video/", ignoreCase = true)) {
                    selectedIdx = i
                    selectedFmt = fmt
                    selectedMime = mime
                    break
                }
            }

            if (selectedIdx < 0 || selectedFmt == null || selectedMime == null) {
                runCatching { extractor.release() }
                extractorFailedGen = gen
                return null
            }

            extractor.selectTrack(selectedIdx)

            val width = if (selectedFmt.containsKey(MediaFormat.KEY_WIDTH)) {
                runCatching { selectedFmt.getInteger(MediaFormat.KEY_WIDTH) }.getOrDefault(0)
            } else {
                0
            }
            val height = if (selectedFmt.containsKey(MediaFormat.KEY_HEIGHT)) {
                runCatching { selectedFmt.getInteger(MediaFormat.KEY_HEIGHT) }.getOrDefault(0)
            } else {
                0
            }
            val rotation = if (selectedFmt.containsKey(MediaFormat.KEY_ROTATION)) {
                runCatching { selectedFmt.getInteger(MediaFormat.KEY_ROTATION) }.getOrDefault(0)
            } else {
                0
            }

            if (generation.get() != gen) {
                runCatching { extractor.release() }
                return null
            }

            mediaExtractor = extractor
            extractorGen = gen
            videoTrackIndex = selectedIdx
            videoTrackFormat = selectedFmt
            videoTrackMime = selectedMime
            lastDecodedSyncTimeUs = Long.MIN_VALUE
            lastDecodedNeedsSettleFlush = false
            lastKeyframeBytes = 0

            if (width > 0 && height > 0) {
                _previewVideoWidth.value = width
                _previewVideoHeight.value = height
            }
            _previewVideoRotation.value = normalizeRotationDegrees(rotation)
            extractor
        } catch (_: Throwable) {
            runCatching { extractor.release() }
            extractorFailedGen = gen
            null
        }
    }

    private fun releaseMediaExtractorLocked() {
        val old = mediaExtractor
        mediaExtractor = null
        extractorGen = -1L
        videoTrackIndex = -1
        videoTrackFormat = null
        videoTrackMime = null
        sampleBuffer = null
        lastKeyframeBytes = 0
        lastDecodedSyncTimeUs = Long.MIN_VALUE
        lastDecodedNeedsSettleFlush = false
        if (old != null) {
            runCatching { old.release() }
        }
    }

    // =========================================================================
    // 2. DIRECT-TO-SURFACE LOW-LATENCY HARDWARE MEDIACODEC
    // =========================================================================

    private fun decodeKeyframeDirectToSurfaceLocked(
        gen: Long,
        uri: Uri,
        filePath: String?,
        surface: Surface,
        surfaceToken: Long,
        targetUs: Long
    ): Boolean {
        val extractor = ensureMediaExtractorReadyLocked(gen, uri, filePath)
        val rawFormat = videoTrackFormat
        val rawMime = videoTrackMime
        if (extractor == null || rawFormat == null || rawMime == null) {
            directCodecFailedGen = gen
            _useBitmapFallback.value = true
            return false
        }

        val codec = ensurePreviewCodecReadyLocked(gen, rawFormat, rawMime, surface, surfaceToken)
        if (codec == null) {
            directCodecFailedGen = gen
            _useBitmapFallback.value = true
            return false
        }

        return try {
            extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            // Verify sync sample (or advance up to 2 packets max to land on a sync keyframe)
            var syncSampleTimeUs = extractor.sampleTime
            if (syncSampleTimeUs < 0L) return true
            var attempts = 0
            while ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) == 0 && attempts < 2) {
                if (!extractor.advance()) break
                val nextTime = extractor.sampleTime
                if (nextTime < 0L) break
                syncSampleTimeUs = nextTime
                attempts++
            }
            if (syncSampleTimeUs < 0L) return true

            // Zero wasted decodes if we already rendered this exact sync keyframe
            if (syncSampleTimeUs == lastDecodedSyncTimeUs && !lastDecodedNeedsSettleFlush) {
                return true
            }

            val buf = ensureSampleBufferLocked(rawFormat)
            buf.clear()
            val sampleSize = extractor.readSampleData(buf, 0)
            if (sampleSize <= 0) return true
            buf.position(0)
            buf.limit(sampleSize)
            lastKeyframeBytes = sampleSize

            val queuedPtsUs = queueSingleKeyframeLocked(codec, buf, sampleSize)
            if (queuedPtsUs < 0L) return true

            val renderedTarget = drainCodecOutputsToSurfaceLocked(
                codec = codec,
                expectedPtsUs = queuedPtsUs,
                initialTimeoutUs = OUTPUT_DRAIN_TIMEOUT_US
            )

            lastDecodedSyncTimeUs = syncSampleTimeUs
            lastDecodedNeedsSettleFlush = !renderedTarget
            true
        } catch (_: Throwable) {
            releasePreviewCodecLocked()
            directCodecFailedGen = gen
            _useBitmapFallback.value = true
            false
        }
    }

    /**
     * Settled-Frame Guarantee: when an OEM hardware decoder holds the latest keyframe in a 1-frame
     * reorder queue while the user stops moving their finger, re-queue that same keyframe once
     * (and if still buffered, flush + re-queue once) so the resting frame ALWAYS renders cleanly.
     */
    private fun flushSettledKeyframeToSurfaceLocked(gen: Long) {
        val codec = previewCodec ?: return
        val buf = sampleBuffer ?: return
        val size = lastKeyframeBytes
        if (size <= 0 || previewCodecGen != gen) return
        try {
            val secondPtsUs = queueSingleKeyframeLocked(codec, buf, size)
            var rendered = if (secondPtsUs >= 0L) {
                drainCodecOutputsToSurfaceLocked(
                    codec = codec,
                    expectedPtsUs = secondPtsUs - SYNTHETIC_PTS_STEP_US,
                    initialTimeoutUs = SETTLED_DRAIN_TIMEOUT_US
                )
            } else {
                false
            }
            if (!rendered) {
                codec.flush()
                val retryPts1 = queueSingleKeyframeLocked(codec, buf, size)
                val retryPts2 = queueSingleKeyframeLocked(codec, buf, size)
                val targetPts = if (retryPts1 >= 0L) retryPts1 else retryPts2
                if (targetPts >= 0L) {
                    rendered = drainCodecOutputsToSurfaceLocked(
                        codec = codec,
                        expectedPtsUs = targetPts,
                        initialTimeoutUs = SETTLED_DRAIN_TIMEOUT_US
                    )
                }
            }
            if (rendered) {
                lastDecodedNeedsSettleFlush = false
            }
        } catch (_: Throwable) {
            // Non-fatal; next scrub move or fallback handles recovery
            lastDecodedNeedsSettleFlush = false
        }
    }

    private fun queueSingleKeyframeLocked(
        codec: MediaCodec,
        sourceBuf: ByteBuffer,
        sampleSize: Int
    ): Long {
        var inIndex = codec.dequeueInputBuffer(INPUT_DEQUEUE_TIMEOUT_US)
        if (inIndex < 0) {
            // Drain any backed-up output frames to free an input slot, then retry once
            drainCodecOutputsToSurfaceLocked(codec, expectedPtsUs = Long.MAX_VALUE, initialTimeoutUs = 4_000L)
            inIndex = codec.dequeueInputBuffer(INPUT_DEQUEUE_TIMEOUT_US)
        }
        if (inIndex < 0) return -1L

        val inputBuffer = codec.getInputBuffer(inIndex) ?: return -1L
        inputBuffer.clear()
        val copySize = min(sampleSize, inputBuffer.capacity())
        sourceBuf.position(0)
        sourceBuf.limit(copySize)
        inputBuffer.put(sourceBuf)
        sourceBuf.position(0)
        sourceBuf.limit(sampleSize)

        syntheticPtsUs += SYNTHETIC_PTS_STEP_US
        val ptsUs = syntheticPtsUs
        codec.queueInputBuffer(
            inIndex,
            0,
            copySize,
            ptsUs,
            MediaCodec.BUFFER_FLAG_KEY_FRAME
        )
        return ptsUs
    }

    private fun drainCodecOutputsToSurfaceLocked(
        codec: MediaCodec,
        expectedPtsUs: Long,
        initialTimeoutUs: Long
    ): Boolean {
        var renderedExpected = false
        var timeoutUs = initialTimeoutUs
        var iterations = 0
        while (iterations < MAX_DRAIN_ITERATIONS) {
            iterations++
            val outIndex = codec.dequeueOutputBuffer(outputBufferInfo, timeoutUs)
            when {
                outIndex >= 0 -> {
                    val outPtsUs = outputBufferInfo.presentationTimeUs
                    codec.releaseOutputBuffer(outIndex, /* render = */ true)
                    _hasRenderedSurfaceFrame.value = true
                    if (outPtsUs >= expectedPtsUs) {
                        renderedExpected = true
                    }
                    // Immediately drain any additional ready output buffers with 0us wait
                    timeoutUs = 0L
                }
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    // Continue waiting for the actual decoded frame using remaining timeout
                }
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    break
                }
                else -> {
                    break
                }
            }
        }
        return renderedExpected
    }

    private fun ensurePreviewCodecReadyLocked(
        gen: Long,
        rawFormat: MediaFormat,
        rawMime: String,
        surface: Surface,
        surfaceToken: Long
    ): MediaCodec? {
        if (directCodecFailedGen == gen) return null
        if (previewCodec != null &&
            previewCodecGen == gen &&
            previewCodecSurfaceToken == surfaceToken &&
            surface.isValid
        ) {
            return previewCodec
        }

        releasePreviewCodecLocked()
        if (generation.get() != gen || !isScrubbingActive || !surface.isValid) return null

        val (codecName, effectiveMime) = selectHardwareVideoDecoder(rawMime) ?: return null
        val baseFormat = cloneMediaFormat(rawFormat, overrideMime = effectiveMime)
        // Force KEY_ROTATION = 0 so TextureView.setTransform(matrix) deterministically rotates
        // portrait/180° clips without OEM double-rotation glitches.
        baseFormat.setInteger(MediaFormat.KEY_ROTATION, 0)

        // Attempt 1: Full low-latency hardware speed flags (KEY_OPERATING_RATE = Short.MAX_VALUE)
        // Attempt 2: 120fps operating rate fallback (for OEMs rejecting Short.MAX_VALUE)
        // Attempt 3: Clean baseline format without optional low-latency keys
        val configureAttempts = listOf(
            Triple(Short.MAX_VALUE.toInt(), true, true),
            Triple(120, true, true),
            Triple(-1, false, false)
        )

        for ((operatingRate, setPriority, setLowLatency) in configureAttempts) {
            var candidate: MediaCodec? = null
            try {
                candidate = MediaCodec.createByCodecName(codecName)
                val attemptFormat = cloneMediaFormat(baseFormat, overrideMime = effectiveMime)
                attemptFormat.setInteger(MediaFormat.KEY_ROTATION, 0)
                if (setPriority) {
                    runCatching { attemptFormat.setInteger(MediaFormat.KEY_PRIORITY, 0) }
                }
                if (operatingRate > 0) {
                    runCatching { attemptFormat.setInteger(MediaFormat.KEY_OPERATING_RATE, operatingRate) }
                }
                if (setLowLatency && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    runCatching { attemptFormat.setInteger(MediaFormat.KEY_LOW_LATENCY, 1) }
                }
                candidate.configure(attemptFormat, surface, null, 0)
                candidate.start()

                if (generation.get() != gen || !isScrubbingActive || activeSurfaceToken != surfaceToken) {
                    runCatching { candidate.stop() }
                    runCatching { candidate.release() }
                    return null
                }

                previewCodec = candidate
                previewCodecGen = gen
                previewCodecSurfaceToken = surfaceToken
                syntheticPtsUs = 0L
                lastDecodedSyncTimeUs = Long.MIN_VALUE
                lastDecodedNeedsSettleFlush = false
                return candidate
            } catch (ce: MediaCodec.CodecException) {
                runCatching { candidate?.release() }
                // Insufficient hardware codec instances on low-end chip -> fall back immediately
                if (ce.errorCode == MediaCodec.CodecException.ERROR_INSUFFICIENT_RESOURCE ||
                    ce.errorCode == MediaCodec.CodecException.ERROR_RECLAIMED
                ) {
                    return null
                }
            } catch (_: Throwable) {
                runCatching { candidate?.release() }
            }
        }
        return null
    }

    private fun releasePreviewCodecLocked() {
        val old = previewCodec
        previewCodec = null
        previewCodecGen = -1L
        previewCodecSurfaceToken = -1L
        lastDecodedSyncTimeUs = Long.MIN_VALUE
        lastDecodedNeedsSettleFlush = false
        if (old != null) {
            runCatching { old.stop() }
            runCatching { old.release() }
        }
    }

    private fun selectHardwareVideoDecoder(rawMime: String): Pair<String, String>? {
        val normalizedMime = rawMime.trim().lowercase(Locale.ROOT)
        findHardwareDecoderNameForMime(normalizedMime)?.let { return it to normalizedMime }
        if (normalizedMime == MimeTypes.VIDEO_DOLBY_VISION) {
            findHardwareDecoderNameForMime(MimeTypes.VIDEO_H265)?.let {
                return it to MimeTypes.VIDEO_H265
            }
        }
        return null
    }

    private fun findHardwareDecoderNameForMime(mime: String): String? {
        val codecInfos = try {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        } catch (_: Throwable) {
            return null
        }
        var firstNonSoftware: String? = null
        for (info in codecInfos) {
            if (info.isEncoder) continue
            val supportsMime = info.supportedTypes.any { it.equals(mime, ignoreCase = true) }
            if (!supportsMime) continue
            if (isSoftwareCodec(info)) continue
            val isHwAccel = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && info.isHardwareAccelerated
            if (isHwAccel) {
                return info.name
            }
            if (firstNonSoftware == null) {
                firstNonSoftware = info.name
            }
        }
        return firstNonSoftware
    }

    private fun isSoftwareCodec(info: MediaCodecInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && info.isSoftwareOnly) {
            return true
        }
        val lower = info.name.lowercase(Locale.ROOT)
        return lower.startsWith("c2.android.") ||
            lower.startsWith("omx.google.") ||
            lower.contains(".sw.") ||
            lower.contains("software")
    }

    private fun ensureSampleBufferLocked(format: MediaFormat): ByteBuffer {
        val existing = sampleBuffer
        val requestedMax = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
            runCatching { format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) }.getOrDefault(0)
        } else {
            0
        }
        val targetCapacity = requestedMax.coerceIn(MIN_SAMPLE_BUFFER_BYTES, MAX_SAMPLE_BUFFER_BYTES)
        if (existing != null && existing.capacity() >= targetCapacity) {
            return existing
        }
        val allocated = ByteBuffer.allocateDirect(targetCapacity)
        sampleBuffer = allocated
        return allocated
    }

    private fun cloneMediaFormat(src: MediaFormat, overrideMime: String? = null): MediaFormat {
        val out = MediaFormat()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            for (key in src.keys) {
                try {
                    when (src.getValueTypeForKey(key)) {
                        MediaFormat.TYPE_INTEGER -> out.setInteger(key, src.getInteger(key))
                        MediaFormat.TYPE_LONG -> out.setLong(key, src.getLong(key))
                        MediaFormat.TYPE_FLOAT -> out.setFloat(key, src.getFloat(key))
                        MediaFormat.TYPE_STRING -> {
                            val str = src.getString(key)
                            if (str != null) out.setString(key, str)
                        }
                        MediaFormat.TYPE_BYTE_BUFFER -> {
                            val bb = src.getByteBuffer(key)
                            if (bb != null) {
                                val dup = bb.duplicate()
                                dup.rewind()
                                val copy = ByteBuffer.allocateDirect(dup.remaining())
                                copy.put(dup)
                                copy.flip()
                                out.setByteBuffer(key, copy)
                            }
                        }
                    }
                } catch (_: Throwable) {
                }
            }
        } else {
            val intKeys = listOf(
                MediaFormat.KEY_WIDTH,
                MediaFormat.KEY_HEIGHT,
                MediaFormat.KEY_MAX_INPUT_SIZE,
                MediaFormat.KEY_COLOR_STANDARD,
                MediaFormat.KEY_COLOR_TRANSFER,
                MediaFormat.KEY_COLOR_RANGE,
                MediaFormat.KEY_PROFILE,
                MediaFormat.KEY_LEVEL,
                MediaFormat.KEY_FRAME_RATE,
                MediaFormat.KEY_ROTATION
            )
            for (k in intKeys) {
                if (src.containsKey(k)) {
                    runCatching { out.setInteger(k, src.getInteger(k)) }
                }
            }
            if (src.containsKey(MediaFormat.KEY_MIME)) {
                runCatching { src.getString(MediaFormat.KEY_MIME)?.let { out.setString(MediaFormat.KEY_MIME, it) } }
            }
            val bufferKeys = listOf("csd-0", "csd-1", "csd-2", MediaFormat.KEY_HDR_STATIC_INFO)
            for (k in bufferKeys) {
                if (src.containsKey(k)) {
                    runCatching {
                        src.getByteBuffer(k)?.let { bb ->
                            val dup = bb.duplicate()
                            dup.rewind()
                            val copy = ByteBuffer.allocateDirect(dup.remaining())
                            copy.put(dup)
                            copy.flip()
                            out.setByteBuffer(k, copy)
                        }
                    }
                }
            }
        }
        if (!overrideMime.isNullOrBlank()) {
            out.setString(MediaFormat.KEY_MIME, overrideMime)
        }
        return out
    }

    private fun normalizeRotationDegrees(raw: Int): Int {
        val mod = ((raw % 360) + 360) % 360
        return when (mod) {
            90, 180, 270 -> mod
            else -> 0
        }
    }

    // =========================================================================
    // 3. AUTOMATIC SAFE FALLBACK: MEDIAMETADATARETRIEVER (UNSUPPORTED / BUDGET)
    // =========================================================================

    private suspend fun decodeFallbackBitmapLocked(
        gen: Long,
        uri: Uri,
        filePath: String?,
        targetPosMs: Long
    ) {
        if (!isScrubbingActive || generation.get() != gen) return
        val bucketMs = computeFallbackBucketMs()
        val snappedMs = (clampPreviewPositionMs(targetPosMs) / bucketMs) * bucketMs

        val cached = synchronized(cacheLock) { frameCache.get(snappedMs) }
        if (cached != null) {
            if (generation.get() == gen && isScrubbingActive) {
                _previewImageBitmap.value = cached.imageBitmap
            }
            return
        }

        val retriever = ensureFallbackRetrieverReadyLocked(gen, uri, filePath)
        if (retriever == null) {
            consecutiveFallbackNulls++
            if (_previewImageBitmap.value == null && consecutiveFallbackNulls >= 2) {
                _isPreviewAvailable.value = false
                releaseFallbackRetrieverLocked()
            }
            return
        }

        val timeUs = snappedMs.coerceAtLeast(0L) * 1_000L
        val decoded: Bitmap? = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    FALLBACK_WIDTH_PX,
                    FALLBACK_HEIGHT_PX
                )
            } else {
                val raw = retriever.getFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                )
                raw?.let { scaleBitmapToBounds(it, FALLBACK_WIDTH_PX, FALLBACK_HEIGHT_PX) }
            }
        } catch (_: Throwable) {
            null
        }

        if (decoded != null && !decoded.isRecycled && generation.get() == gen) {
            consecutiveFallbackNulls = 0
            val entry = withContext(Dispatchers.Default) {
                CachedPreviewFrame(
                    imageBitmap = decoded.asImageBitmap(),
                    byteCount = decoded.allocationByteCount.coerceAtLeast(1)
                )
            }
            if (generation.get() == gen) {
                synchronized(cacheLock) {
                    if (generation.get() == gen) {
                        frameCache.put(snappedMs, entry)
                    }
                }
                if (isScrubbingActive) {
                    _previewImageBitmap.value = entry.imageBitmap
                }
            }
        } else {
            consecutiveFallbackNulls++
            if (_previewImageBitmap.value == null && consecutiveFallbackNulls >= 2) {
                _isPreviewAvailable.value = false
                releaseFallbackRetrieverLocked()
            }
        }
    }

    private fun ensureFallbackRetrieverReadyLocked(
        gen: Long,
        uri: Uri,
        filePath: String?
    ): MediaMetadataRetriever? {
        if (fallbackRetrieverFailedGen == gen || !isScrubbingActive) return null
        if (fallbackRetriever != null && fallbackRetrieverGen == gen) return fallbackRetriever

        releaseFallbackRetrieverLocked()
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

    private fun releaseFallbackRetrieverLocked() {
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

    companion object {
        private const val NO_TARGET = -1L
        private const val PREWARM_AFTER_FIRST_FRAME_DELAY_MS = 500L
        private const val IDLE_CODEC_RELEASE_DELAY_MS = 800L
        private const val SETTLED_FRAME_WAIT_MS = 40L
        private const val SYNTHETIC_PTS_STEP_US = 33_333L
        private const val INPUT_DEQUEUE_TIMEOUT_US = 10_000L
        private const val OUTPUT_DRAIN_TIMEOUT_US = 12_000L
        private const val SETTLED_DRAIN_TIMEOUT_US = 24_000L
        private const val MAX_DRAIN_ITERATIONS = 8
        private const val MIN_SAMPLE_BUFFER_BYTES = 2 * 1024 * 1024 // 2 MB floor for 4K HEVC IDR keyframes
        private const val MAX_SAMPLE_BUFFER_BYTES = 8 * 1024 * 1024 // 8 MB ceiling for high-bitrate UHD Remux
        private const val FALLBACK_WIDTH_PX = 360
        private const val FALLBACK_HEIGHT_PX = 202
        private const val MAX_FALLBACK_CACHE_BYTES = 12 * 1024 * 1024
    }
}
