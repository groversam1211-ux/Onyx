package com.example.player

import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * TEMPORARY read-only diagnostic probe measuring exact millisecond startup latency
 * and horizontal screen-swipe decoding counters on-device.
 *
 * Designed to live in one self-contained file with minimal 1-line call-site hooks so
 * it can be deleted cleanly right after diagnosis. Zero playback behavior changes.
 */
@OptIn(UnstableApi::class)
object PlaybackPerfProbe {

    data class PerfSnapshot(
        // A. Startup / Resume timeline (all deltas relative to t0TapMs, or -1L if not yet recorded)
        val launchGeneration: Int = 0,
        val t0TapMs: Long = 0L,
        val loadStartDeltaMs: Long = -1L,
        val prepareDeltaMs: Long = -1L,
        val sniffDoneDeltaMs: Long = -1L,
        val firstReadDeltaMs: Long = -1L,
        val seekMapDeltaMs: Long = -1L,
        val seekMapSeekable: Boolean? = null,
        val seekMapDurationMs: Long = -1L,
        val extractorReadsToSeekMap: Long = 0L,
        val upstreamReadsToSeekMap: Long = 0L,
        val bytesReadToSeekMap: Long = 0L,
        val surfaceBoundDeltaMs: Long = -1L,
        val tracksDeltaMs: Long = -1L,
        val videoDecDeltaMs: Long = -1L,
        val videoDecoderInitMs: Long = -1L,
        val videoDecoderName: String = "",
        val audioDecDeltaMs: Long = -1L,
        val audioDecoderName: String = "",
        val readyDeltaMs: Long = -1L,
        val frame1DeltaMs: Long = -1L,
        // Environment & pipeline facts
        val playbackScheme: String = "",
        val allFilesAccess: Boolean = false,
        val usesAssExtractor: Boolean = false,
        val startPosMs: Long = 0L,
        val surfaceClearCount: Int = 0,
        val surfaceResizeCount: Int = 0,
        val videoMime: String = "",
        val videoCodecs: String = "",
        val videoResolution: String = "",
        val videoColorInfo: String = "",
        // B. Horizontal screen-swipe telemetry
        val swipeActive: Boolean = false,
        val swipeDurationMs: Long = -1L,
        val swipeDispatchedSeeks: Int = 0,
        val swipeRenderedFrames: Int = 0,
        val swipeDroppedFrames: Int = 0,
        val swipeSkippedInput: Int = 0,
        val swipeScrubModeActive: Boolean = false,
        val liftToReadyMs: Long = -1L,
        val liftToNextFrameMs: Long = -1L,
        val postLift2sRendered: Int = -1,
        val postLift2sDropped: Int = -1
    ) {
        fun formatCompactHud(): String {
            fun fmt(v: Long): String = if (v >= 0L) "${v}ms" else "--"
            val decShort = videoDecoderName.ifBlank { "--" }
                .removePrefix("c2.")
                .removePrefix("OMX.")
            return buildString {
                append("OPEN ").append(playbackScheme.ifBlank { "?" })
                append(" MANAGE=").append(if (allFilesAccess) "Y" else "N")
                append(" ASS=").append(if (usesAssExtractor) "Y" else "N")
                append(" start=").append(startPosMs).append("ms\n")
                append("load=").append(fmt(loadStartDeltaMs))
                append(" prep=").append(fmt(prepareDeltaMs))
                append(" surf=").append(fmt(surfaceBoundDeltaMs))
                append(" trk=").append(fmt(tracksDeltaMs)).append('\n')
                append("snf=").append(fmt(sniffDoneDeltaMs))
                append(" rd=").append(fmt(firstReadDeltaMs))
                append(" map=").append(fmt(seekMapDeltaMs))
                append(" skbl=").append(when (seekMapSeekable) { true -> "Y"; false -> "N"; null -> "?" }).append('\n')
                append("io=").append(extractorReadsToSeekMap)
                append("/").append(upstreamReadsToSeekMap)
                append(" ").append(bytesReadToSeekMap / 1024L).append("KB\n")
                append("vDec=").append(fmt(videoDecDeltaMs))
                append("(").append(fmt(videoDecoderInitMs)).append(") ")
                append("aDec=").append(fmt(audioDecDeltaMs)).append('\n')
                append("rdy=").append(fmt(readyDeltaMs))
                append(" F1=").append(fmt(frame1DeltaMs))
                append(" clr=").append(surfaceClearCount)
                append(" rsz=").append(surfaceResizeCount).append('\n')
                append(decShort)
                if (videoResolution.isNotBlank()) append(" ").append(videoResolution)
                append('\n')
                append("SWP ")
                if (swipeActive) append("[LIVE] ")
                append("dur=").append(fmt(swipeDurationMs))
                append(" sk=").append(swipeDispatchedSeeks)
                append(" rnd=").append(swipeRenderedFrames)
                append(" drp=").append(swipeDroppedFrames).append('\n')
                append("skip=").append(swipeSkippedInput)
                append(" scrub=").append(if (swipeScrubModeActive) "Y" else "N")
                append(" l2r=").append(fmt(liftToReadyMs))
                append(" l2f2=").append(fmt(liftToNextFrameMs))
                append(" p2s=")
                if (postLift2sRendered >= 0 && postLift2sDropped >= 0) {
                    append(postLift2sRendered).append('/').append(postLift2sDropped)
                } else {
                    append("--")
                }
            }
        }

        fun formatReport(): String {
            fun fmt(v: Long): String = if (v >= 0L) "${v}ms" else "--"
            return buildString {
                appendLine("=== Onyx Playback Perf Probe ===")
                appendLine("[Startup / Resume] gen=#$launchGeneration")
                appendLine("  scheme=${playbackScheme.ifBlank { "?" }} allFilesAccess=$allFilesAccess usesAssExtractor=$usesAssExtractor startPosMs=$startPosMs")
                appendLine("  tLoadStart=${fmt(loadStartDeltaMs)} tPrepare=${fmt(prepareDeltaMs)} tSurfaceBound=${fmt(surfaceBoundDeltaMs)} tTracks=${fmt(tracksDeltaMs)}")
                appendLine("  tSniff=${fmt(sniffDoneDeltaMs)} tFirstRead=${fmt(firstReadDeltaMs)} tSeekMap=${fmt(seekMapDeltaMs)} (seekable=${seekMapSeekable ?: "?"}, dur=${fmt(seekMapDurationMs)})")
                appendLine("  ioToSeekMap: extractorReads=$extractorReadsToSeekMap upstreamReads=$upstreamReadsToSeekMap bytes=${bytesReadToSeekMap / 1024L}KB")
                appendLine("  tVideoDec=${fmt(videoDecDeltaMs)} (init=${fmt(videoDecoderInitMs)}) vDecoder=${videoDecoderName.ifBlank { "--" }}")
                appendLine("  tAudioDec=${fmt(audioDecDeltaMs)} aDecoder=${audioDecoderName.ifBlank { "--" }}")
                appendLine("  tReady=${fmt(readyDeltaMs)} tFrame1=${fmt(frame1DeltaMs)} surfaceClears=$surfaceClearCount surfaceResizes=$surfaceResizeCount")
                appendLine("  videoMime=${videoMime.ifBlank { "--" }} codecs=${videoCodecs.ifBlank { "--" }} res=${videoResolution.ifBlank { "--" }} color=${videoColorInfo.ifBlank { "--" }}")
                appendLine("[Last Horizontal Swipe]")
                appendLine("  swipeDuration=${fmt(swipeDurationMs)} dispatchedSeeks=$swipeDispatchedSeeks scrubModeActive=$swipeScrubModeActive")
                appendLine("  renderedFrames=$swipeRenderedFrames droppedFrames=$swipeDroppedFrames skippedInput=$swipeSkippedInput")
                appendLine("  liftToReady=${fmt(liftToReadyMs)} liftToNext2Frames=${fmt(liftToNextFrameMs)}")
                appendLine("  postLift2s: rendered=${if (postLift2sRendered >= 0) postLift2sRendered else "--"} dropped=${if (postLift2sDropped >= 0) postLift2sDropped else "--"}")
            }.trimEnd()
        }
    }

    private val lock = Any()
    private val launchCounter = AtomicInteger(0)

    private val _snapshot = MutableStateFlow(PerfSnapshot())
    val snapshot: StateFlow<PerfSnapshot> = _snapshot.asStateFlow()

    @Volatile
    private var currentT0Ms: Long = 0L

    @Volatile
    private var hasPreparedCurrentLaunch: Boolean = false

    @Volatile
    private var hasFirstFrameForLaunch: Boolean = false
    @Volatile
    private var hasSniffDoneForLaunch: Boolean = false
    @Volatile
    private var hasFirstReadForLaunch: Boolean = false
    @Volatile
    private var hasSeekMapForLaunch: Boolean = false
    private val extractorReadsCounter = AtomicLong(0L)
    private val upstreamReadsCounter = AtomicLong(0L)
    private val bytesReadCounter = AtomicLong(0L)

    // Swipe tracking (in-memory, zero allocations on hot drag path)
    @Volatile
    private var swipeInProgress: Boolean = false
    @Volatile
    private var swipeStartRealtimeMs: Long = 0L
    @Volatile
    private var swipeStartRendered: Int = 0
    @Volatile
    private var swipeStartDropped: Int = 0
    @Volatile
    private var swipeStartSkippedInput: Int = 0
    @Volatile
    private var swipeSeekCount: Int = 0
    @Volatile
    private var swipeScrubSeenActive: Boolean = false
    @Volatile
    private var awaitingLiftReady: Boolean = false
    @Volatile
    private var awaitingLiftFrames: Boolean = false
    @Volatile
    private var liftRealtimeMs: Long = 0L
    @Volatile
    private var liftStartRendered: Int = 0
    @Volatile
    private var trackedPlayerForLift: ExoPlayer? = null
    private val postLiftToken = AtomicInteger(0)
    private val mainHandler: Handler? by lazy {
        try {
            Looper.getMainLooper()?.let { Handler(it) }
        } catch (_: Throwable) {
            null
        }
    }
    @Volatile
    private var postLiftStartRunnable: Runnable? = null
    @Volatile
    private var postLiftEndRunnable: Runnable? = null

    private fun cancelPostLift2sCheck() {
        postLiftToken.incrementAndGet()
        val handler = mainHandler ?: return
        postLiftStartRunnable?.let { handler.removeCallbacks(it) }
        postLiftEndRunnable?.let { handler.removeCallbacks(it) }
        postLiftStartRunnable = null
        postLiftEndRunnable = null
    }

    private fun schedulePostLift2sCheck(player: ExoPlayer?) {
        cancelPostLift2sCheck()
        val handler = mainHandler ?: return
        val token = postLiftToken.get()
        var baselineRendered = 0
        var baselineDropped = 0
        var hasBaseline = false
        val startCheck = Runnable {
            if (postLiftToken.get() != token) return@Runnable
            val targetPlayer = player ?: trackedPlayerForLift ?: return@Runnable
            val counters = readCounters(targetPlayer) ?: return@Runnable
            baselineRendered = counters.renderedOutputBufferCount
            baselineDropped = counters.droppedBufferCount
            hasBaseline = true
        }
        val endCheck = Runnable {
            if (postLiftToken.get() != token || !hasBaseline) return@Runnable
            val targetPlayer = player ?: trackedPlayerForLift ?: return@Runnable
            val counters = readCounters(targetPlayer) ?: return@Runnable
            val rndDelta = (counters.renderedOutputBufferCount - baselineRendered).coerceAtLeast(0)
            val drpDelta = (counters.droppedBufferCount - baselineDropped).coerceAtLeast(0)
            postLiftStartRunnable = null
            postLiftEndRunnable = null
            update { s ->
                s.copy(
                    postLift2sRendered = rndDelta,
                    postLift2sDropped = drpDelta
                )
            }
        }
        postLiftStartRunnable = startCheck
        postLiftEndRunnable = endCheck
        handler.postDelayed(startCheck, 200L)
        handler.postDelayed(endCheck, 2000L)
    }

    private fun nowMs(): Long = try {
        SystemClock.elapsedRealtime()
    } catch (_: Throwable) {
        System.nanoTime() / 1_000_000L
    }

    private fun checkAllFilesAccess(): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    } catch (_: Throwable) {
        false
    }

    private fun deltaSinceT0(now: Long): Long {
        val t0 = currentT0Ms
        return if (t0 > 0L) (now - t0).coerceAtLeast(0L) else -1L
    }

    private fun update(transform: (PerfSnapshot) -> PerfSnapshot) {
        synchronized(lock) {
            _snapshot.value = transform(_snapshot.value)
        }
    }

    private fun readCounters(player: ExoPlayer?): DecoderCounters? = try {
        player?.videoDecoderCounters?.also { it.ensureUpdated() }
    } catch (_: Throwable) {
        null
    }

    private fun describeColorInfo(colorInfo: ColorInfo?): String {
        if (colorInfo == null) return ""
        val space = when (colorInfo.colorSpace) {
            Format.NO_VALUE -> "?"
            1 -> "BT709"
            2 -> "BT601"
            6 -> "BT2020"
            else -> colorInfo.colorSpace.toString()
        }
        val transfer = when (colorInfo.colorTransfer) {
            Format.NO_VALUE -> "?"
            3 -> "SDR"
            6 -> "PQ"
            7 -> "HLG"
            else -> colorInfo.colorTransfer.toString()
        }
        val range = when (colorInfo.colorRange) {
            Format.NO_VALUE -> "?"
            1 -> "FULL"
            2 -> "LIM"
            else -> colorInfo.colorRange.toString()
        }
        return "$space/$transfer/$range"
    }

    private fun populateVideoFormatFields(snap: PerfSnapshot, player: ExoPlayer?): PerfSnapshot {
        val fmt = try {
            player?.videoFormat
        } catch (_: Throwable) {
            null
        } ?: return snap
        val res = if (fmt.width > 0 && fmt.height > 0) "${fmt.width}x${fmt.height}" else snap.videoResolution
        return snap.copy(
            videoMime = fmt.sampleMimeType.orEmpty().ifBlank { snap.videoMime },
            videoCodecs = fmt.codecs.orEmpty().ifBlank { snap.videoCodecs },
            videoResolution = res,
            videoColorInfo = describeColorInfo(fmt.colorInfo).ifBlank { snap.videoColorInfo }
        )
    }

    fun onLaunchTapped(startPosHintMs: Long) {
        val now = nowMs()
        val gen = launchCounter.incrementAndGet()
        currentT0Ms = now
        hasPreparedCurrentLaunch = false
        hasFirstFrameForLaunch = false
        hasSniffDoneForLaunch = false
        hasFirstReadForLaunch = false
        hasSeekMapForLaunch = false
        extractorReadsCounter.set(0L)
        upstreamReadsCounter.set(0L)
        bytesReadCounter.set(0L)
        swipeInProgress = false
        awaitingLiftReady = false
        awaitingLiftFrames = false
        cancelPostLift2sCheck()
        val manage = checkAllFilesAccess()
        synchronized(lock) {
            _snapshot.value = PerfSnapshot(
                launchGeneration = gen,
                t0TapMs = now,
                allFilesAccess = manage,
                startPosMs = startPosHintMs.coerceAtLeast(0L)
            )
        }
    }

    fun onLoadStart() {
        val now = nowMs()
        if (currentT0Ms == 0L) {
            onLaunchTapped(0L)
        }
        val d = deltaSinceT0(now)
        update { s -> if (s.loadStartDeltaMs < 0L) s.copy(loadStartDeltaMs = d) else s }
    }

    fun onPrepareCalled(
        playbackScheme: String,
        usesAssExtractor: Boolean,
        startPosMs: Long
    ) {
        val now = nowMs()
        if (currentT0Ms == 0L) {
            currentT0Ms = now
        }
        hasPreparedCurrentLaunch = true
        hasFirstFrameForLaunch = false
        hasSniffDoneForLaunch = false
        hasFirstReadForLaunch = false
        hasSeekMapForLaunch = false
        extractorReadsCounter.set(0L)
        upstreamReadsCounter.set(0L)
        bytesReadCounter.set(0L)
        val d = deltaSinceT0(now)
        val manage = checkAllFilesAccess()
        update { s ->
            s.copy(
                prepareDeltaMs = if (s.prepareDeltaMs < 0L) d else s.prepareDeltaMs,
                playbackScheme = playbackScheme,
                allFilesAccess = manage,
                usesAssExtractor = usesAssExtractor,
                startPosMs = startPosMs.coerceAtLeast(0L)
            )
        }
    }

    fun onSniffDone() {
        if (!hasPreparedCurrentLaunch || hasSniffDoneForLaunch) return
        hasSniffDoneForLaunch = true
        val d = deltaSinceT0(nowMs())
        if (d < 0L) return
        update { s -> if (s.sniffDoneDeltaMs < 0L) s.copy(sniffDoneDeltaMs = d) else s }
    }

    fun onFirstRead() {
        if (!hasPreparedCurrentLaunch || hasFirstReadForLaunch) return
        hasFirstReadForLaunch = true
        val d = deltaSinceT0(nowMs())
        if (d < 0L) return
        update { s -> if (s.firstReadDeltaMs < 0L) s.copy(firstReadDeltaMs = d) else s }
    }

    fun onExtractorReadCall() {
        if (!hasPreparedCurrentLaunch || hasSeekMapForLaunch) return
        extractorReadsCounter.incrementAndGet()
    }

    fun onUpstreamRead(bytesRead: Int) {
        if (!hasPreparedCurrentLaunch || hasSeekMapForLaunch || bytesRead <= 0) return
        upstreamReadsCounter.incrementAndGet()
        bytesReadCounter.addAndGet(bytesRead.toLong())
    }

    fun onSeekMapEmitted(isSeekable: Boolean, durationUs: Long) {
        if (!hasPreparedCurrentLaunch || hasSeekMapForLaunch) return
        hasSeekMapForLaunch = true
        val d = deltaSinceT0(nowMs())
        val durMs = if (durationUs > 0L) durationUs / 1_000L else -1L
        val extReads = extractorReadsCounter.get()
        val upReads = upstreamReadsCounter.get()
        val upBytes = bytesReadCounter.get()
        update { s ->
            if (s.seekMapDeltaMs < 0L) {
                s.copy(
                    seekMapDeltaMs = d,
                    seekMapSeekable = isSeekable,
                    seekMapDurationMs = durMs,
                    extractorReadsToSeekMap = extReads,
                    upstreamReadsToSeekMap = upReads,
                    bytesReadToSeekMap = upBytes
                )
            } else {
                s
            }
        }
    }

    fun onSurfaceBound() {
        val d = deltaSinceT0(nowMs())
        if (d < 0L) return
        update { s -> if (s.surfaceBoundDeltaMs < 0L) s.copy(surfaceBoundDeltaMs = d) else s }
    }

    fun onClearVideoSurfaceView() {
        if (currentT0Ms <= 0L || hasFirstFrameForLaunch) return
        update { s -> s.copy(surfaceClearCount = s.surfaceClearCount + 1) }
    }

    fun onSwipeStart(player: ExoPlayer?) {
        val now = nowMs()
        val counters = readCounters(player)
        swipeInProgress = true
        awaitingLiftReady = false
        awaitingLiftFrames = false
        swipeStartRealtimeMs = now
        swipeStartRendered = counters?.renderedOutputBufferCount ?: 0
        swipeStartDropped = counters?.droppedBufferCount ?: 0
        swipeStartSkippedInput = counters?.skippedInputBufferCount ?: 0
        swipeSeekCount = 0
        swipeScrubSeenActive = try {
            player?.isScrubbingModeEnabled == true
        } catch (_: Throwable) {
            false
        }
        trackedPlayerForLift = player
        cancelPostLift2sCheck()
        update { s ->
            s.copy(
                swipeActive = true,
                swipeDurationMs = -1L,
                swipeDispatchedSeeks = 0,
                swipeRenderedFrames = 0,
                swipeDroppedFrames = 0,
                swipeSkippedInput = 0,
                swipeScrubModeActive = swipeScrubSeenActive,
                liftToReadyMs = -1L,
                liftToNextFrameMs = -1L,
                postLift2sRendered = -1,
                postLift2sDropped = -1
            )
        }
    }

    fun onSwipeDispatchedSeek(player: ExoPlayer?) {
        if (!swipeInProgress) return
        swipeSeekCount += 1
        if (!swipeScrubSeenActive) {
            swipeScrubSeenActive = try {
                player?.isScrubbingModeEnabled == true
            } catch (_: Throwable) {
                false
            }
        }
        val seeks = swipeSeekCount
        val scrubActive = swipeScrubSeenActive
        update { s ->
            s.copy(
                swipeDispatchedSeeks = seeks,
                swipeScrubModeActive = scrubActive
            )
        }
    }

    fun onSwipeStop(player: ExoPlayer?, fullSwipeDurationMs: Long = -1L) {
        if (!swipeInProgress) return
        val now = nowMs()
        swipeInProgress = false
        val counters = readCounters(player)
        val curRendered = counters?.renderedOutputBufferCount ?: swipeStartRendered
        val curDropped = counters?.droppedBufferCount ?: swipeStartDropped
        val curSkipped = counters?.skippedInputBufferCount ?: swipeStartSkippedInput
        val duration = if (fullSwipeDurationMs >= 0L) {
            fullSwipeDurationMs
        } else {
            (now - swipeStartRealtimeMs).coerceAtLeast(0L)
        }
        val alreadyReady = try {
            player?.playbackState == Player.STATE_READY
        } catch (_: Throwable) {
            false
        }
        liftRealtimeMs = now
        liftStartRendered = curRendered
        trackedPlayerForLift = player
        awaitingLiftReady = !alreadyReady
        awaitingLiftFrames = true
        val seeks = swipeSeekCount
        val scrubActive = swipeScrubSeenActive
        val rndDelta = (curRendered - swipeStartRendered).coerceAtLeast(0)
        val drpDelta = (curDropped - swipeStartDropped).coerceAtLeast(0)
        val skipDelta = (curSkipped - swipeStartSkippedInput).coerceAtLeast(0)
        update { s ->
            s.copy(
                swipeActive = false,
                swipeDurationMs = duration,
                swipeDispatchedSeeks = seeks,
                swipeRenderedFrames = rndDelta,
                swipeDroppedFrames = drpDelta,
                swipeSkippedInput = skipDelta,
                swipeScrubModeActive = scrubActive,
                liftToReadyMs = if (alreadyReady) 0L else -1L,
                liftToNextFrameMs = -1L,
                postLift2sRendered = -1,
                postLift2sDropped = -1
            )
        }
        schedulePostLift2sCheck(player)
    }

    fun overrideLastSwipeDuration(fullSwipeDurationMs: Long) {
        if (fullSwipeDurationMs < 0L) return
        update { s -> s.copy(swipeDurationMs = fullSwipeDurationMs) }
    }

    fun onQuickFlickSeek(player: ExoPlayer?, swipeDurationMs: Long) {
        val now = nowMs()
        val counters = readCounters(player)
        val alreadyReady = try {
            player?.playbackState == Player.STATE_READY
        } catch (_: Throwable) {
            false
        }
        swipeInProgress = false
        liftRealtimeMs = now
        liftStartRendered = counters?.renderedOutputBufferCount ?: 0
        trackedPlayerForLift = player
        awaitingLiftReady = !alreadyReady
        awaitingLiftFrames = true
        cancelPostLift2sCheck()
        update { s ->
            s.copy(
                swipeActive = false,
                swipeDurationMs = swipeDurationMs.coerceAtLeast(0L),
                swipeDispatchedSeeks = 1,
                swipeRenderedFrames = 0,
                swipeDroppedFrames = 0,
                swipeSkippedInput = 0,
                swipeScrubModeActive = false,
                liftToReadyMs = if (alreadyReady) 0L else -1L,
                liftToNextFrameMs = -1L,
                postLift2sRendered = -1,
                postLift2sDropped = -1
            )
        }
    }

    fun samplePostLiftFramesIfNeeded(player: ExoPlayer?) {
        if (!awaitingLiftFrames) return
        val targetPlayer = player ?: trackedPlayerForLift ?: return
        val counters = readCounters(targetPlayer) ?: return
        val renderedDelta = counters.renderedOutputBufferCount - liftStartRendered
        if (renderedDelta >= 2) {
            awaitingLiftFrames = false
            val l2f = (nowMs() - liftRealtimeMs).coerceAtLeast(0L)
            update { s -> s.copy(liftToNextFrameMs = l2f) }
        }
    }

    fun createAnalyticsListener(playerProvider: () -> ExoPlayer?): AnalyticsListener {
        return object : AnalyticsListener {
            override fun onTracksChanged(eventTime: AnalyticsListener.EventTime, tracks: Tracks) {
                if (!hasPreparedCurrentLaunch) return
                val d = deltaSinceT0(nowMs())
                val player = playerProvider()
                update { s ->
                    val next = if (s.tracksDeltaMs < 0L && d >= 0L) s.copy(tracksDeltaMs = d) else s
                    populateVideoFormatFields(next, player)
                }
            }

            override fun onVideoDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long
            ) {
                if (!hasPreparedCurrentLaunch) return
                val d = deltaSinceT0(nowMs())
                val player = playerProvider()
                update { s ->
                    val next = if (s.videoDecDeltaMs < 0L && d >= 0L) {
                        s.copy(
                            videoDecDeltaMs = d,
                            videoDecoderInitMs = initializationDurationMs.coerceAtLeast(0L),
                            videoDecoderName = decoderName
                        )
                    } else {
                        s
                    }
                    populateVideoFormatFields(next, player)
                }
            }

            override fun onAudioDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long
            ) {
                if (!hasPreparedCurrentLaunch) return
                val d = deltaSinceT0(nowMs())
                update { s ->
                    if (s.audioDecDeltaMs < 0L && d >= 0L) {
                        s.copy(audioDecDeltaMs = d, audioDecoderName = decoderName)
                    } else {
                        s
                    }
                }
            }

            override fun onPlaybackStateChanged(eventTime: AnalyticsListener.EventTime, state: Int) {
                val now = nowMs()
                if (state == Player.STATE_READY) {
                    if (hasPreparedCurrentLaunch) {
                        val d = deltaSinceT0(now)
                        val player = playerProvider()
                        update { s ->
                            val next = if (s.readyDeltaMs < 0L && d >= 0L) s.copy(readyDeltaMs = d) else s
                            populateVideoFormatFields(next, player)
                        }
                    }
                    if (awaitingLiftReady) {
                        awaitingLiftReady = false
                        val l2r = (now - liftRealtimeMs).coerceAtLeast(0L)
                        update { s -> s.copy(liftToReadyMs = l2r) }
                    }
                    samplePostLiftFramesIfNeeded(playerProvider())
                }
            }

            override fun onRenderedFirstFrame(
                eventTime: AnalyticsListener.EventTime,
                output: Any,
                renderTimeMs: Long
            ) {
                val now = nowMs()
                val player = playerProvider()
                if (hasPreparedCurrentLaunch && !hasFirstFrameForLaunch) {
                    hasFirstFrameForLaunch = true
                    val d = deltaSinceT0(now)
                    update { s ->
                        val next = if (s.frame1DeltaMs < 0L && d >= 0L) s.copy(frame1DeltaMs = d) else s
                        populateVideoFormatFields(next, player)
                    }
                }
                samplePostLiftFramesIfNeeded(player)
            }

            override fun onSurfaceSizeChanged(
                eventTime: AnalyticsListener.EventTime,
                width: Int,
                height: Int
            ) {
                if (currentT0Ms <= 0L || hasFirstFrameForLaunch) return
                update { s -> s.copy(surfaceResizeCount = s.surfaceResizeCount + 1) }
            }

            override fun onDroppedVideoFrames(
                eventTime: AnalyticsListener.EventTime,
                droppedFrames: Int,
                elapsedMs: Long
            ) {
                samplePostLiftFramesIfNeeded(playerProvider())
            }
        }
    }
}
