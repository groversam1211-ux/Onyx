package com.example.player

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import java.io.EOFException
import java.io.File
import android.media.AudioManager
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.SurfaceView
import android.webkit.CookieManager
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RendererCapabilities
import androidx.media3.exoplayer.ScrubbingModeParameters
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.text.SubtitleDecoderFactory
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.text.TextRenderer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultAllocator
import androidx.media3.exoplayer.video.VideoFrameMetadataListener
import androidx.media3.exoplayer.video.VideoRendererEventListener
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.metadata.Chapter
import androidx.media3.extractor.metadata.id3.ChapterFrame
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.mp4.Mp4Extractor
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.extractor.ts.TsExtractor
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegLibrary
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegMediaSourceFactory
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import io.github.anilbeesetti.nextlib.media3ext.renderer.NextTextRenderer
import io.github.anilbeesetti.nextlib.media3ext.renderer.subtitleDelayMilliseconds
import io.github.anilbeesetti.nextlib.media3ext.renderer.subtitleSpeed
import io.github.peerless2012.ass.media.AssHandler
import io.github.peerless2012.ass.media.parser.AssSubtitleParserFactory
import io.github.peerless2012.ass.media.type.AssRenderType
import com.example.data.NetworkStreamResolver
import com.example.data.NocturnePrefs
import com.example.model.AspectRatioMode
import com.example.model.AudioOutputChannelMode
import com.example.model.DecoderMode
import com.example.model.EqBand
import com.example.model.EqPreset
import com.example.model.LiveDecoderTelemetry
import com.example.model.LoopMode
import com.example.model.NocturneGlobalSettings
import com.example.model.OnyxMediaLanguages
import com.example.model.PlayerStatsSnapshot
import com.example.model.RememberStateConfig
import com.example.model.ResumeMode
import com.example.model.SavedSubtitleMode
import com.example.model.SavedVideoAudioPreference
import com.example.model.SavedVideoSubtitlePreference
import com.example.model.StereoMode
import com.example.model.StreamQualityOption
import com.example.model.SubtitleCue
import com.example.model.SubtitleCustomization
import com.example.model.TrackItem
import com.example.model.VideoChapter
import com.example.model.VideoItem
import com.example.model.isPendingOrIncompleteFileName
import com.example.ui.player.OnyxMappedPlaybackError
import com.example.ui.player.buildCustomStreamHeaders
import com.example.ui.player.buildHardenedHttpDataSourceFactory
import com.example.ui.player.createWebpagePlaybackError
import com.example.ui.player.isHttpStreamUrl
import com.example.ui.player.isPendingOrIncompleteDownload
import com.example.ui.player.mapPlaybackError
import com.example.ui.player.probeRemoteStreamUrl
import com.example.ui.player.resolveEffectiveVideoMimeType
import com.example.ui.player.tryResolveReadableLocalFile
import com.example.model.formatDuration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedReader
import java.io.InputStreamReader
import java.lang.ref.WeakReference
import java.nio.ByteBuffer
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlin.random.Random

internal fun quantizePlaybackSpeed(speed: Float): Float {
    if (!speed.isFinite()) return 1.0f
    return ((speed * 20f).roundToInt() / 20f).coerceIn(0.1f, 5.0f)
}

internal fun isolateScopedQueue(
    rawQueue: List<VideoItem>,
    targetVideo: VideoItem?,
    isVaultItem: (VideoItem) -> Boolean
): List<VideoItem> {
    if (rawQueue.isEmpty()) {
        return if (targetVideo != null) listOf(targetVideo) else emptyList()
    }
    if (targetVideo == null) return rawQueue
    val targetIsVault = isVaultItem(targetVideo)
    val isolated = if (targetIsVault) {
        rawQueue.filter(isVaultItem)
    } else {
        rawQueue.filterNot(isVaultItem)
    }
    return when {
        isolated.isEmpty() -> listOf(targetVideo)
        isolated.any { it.uri == targetVideo.uri } -> isolated
        else -> listOf(targetVideo) + isolated
    }
}

internal fun resolveSequentialNextQueueIndex(
    queueSize: Int,
    currentIdx: Int,
    loopMode: LoopMode
): Int? {
    if (queueSize <= 0) return null
    val safeIdx = currentIdx.coerceIn(0, queueSize - 1)
    if (queueSize <= 1) {
        return if (loopMode == LoopMode.LOOP_FOLDER) 0 else null
    }
    val candidate = safeIdx + 1
    return if (candidate > queueSize - 1) {
        if (loopMode == LoopMode.LOOP_FOLDER) 0 else null
    } else {
        candidate
    }
}

internal fun resolveSequentialPreviousQueueIndex(
    queueSize: Int,
    currentIdx: Int,
    loopMode: LoopMode
): Int? {
    if (queueSize <= 0) return null
    val safeIdx = currentIdx.coerceIn(0, queueSize - 1)
    if (loopMode == LoopMode.LOOP_FOLDER && safeIdx == 0 && queueSize > 1) {
        return queueSize - 1
    }
    return (safeIdx - 1).coerceAtLeast(0)
}

/**
 * Tracks unplayed indices and played history strictly within the active playback queue
 * so Shuffle never repeats immediately, never jumps outside the scoped queue (Search results,
 * single Folder, or Private Vault), and handles 1-item queues and Loop modes cleanly.
 */
internal class OnyxQueueShuffleTracker {
    private var trackedKeys: List<String> = emptyList()
    private val unplayedIndices: MutableList<Int> = mutableListOf()
    private val historyIndices: MutableList<Int> = mutableListOf()

    fun syncQueue(queueKeys: List<String>, currentIdx: Int) {
        if (queueKeys != trackedKeys) {
            trackedKeys = queueKeys.toList()
            historyIndices.clear()
            unplayedIndices.clear()
            for (i in queueKeys.indices) {
                if (i != currentIdx) {
                    unplayedIndices.add(i)
                }
            }
        } else if (currentIdx in queueKeys.indices) {
            unplayedIndices.remove(currentIdx)
        }
    }

    fun onShuffleToggled(enabled: Boolean, queueKeys: List<String>, currentIdx: Int) {
        trackedKeys = queueKeys.toList()
        historyIndices.clear()
        unplayedIndices.clear()
        if (enabled) {
            for (i in queueKeys.indices) {
                if (i != currentIdx) {
                    unplayedIndices.add(i)
                }
            }
        }
    }

    fun onQueueItemMoved(newQueueKeys: List<String>, fromIndex: Int, toIndex: Int) {
        fun remap(idx: Int): Int = when {
            idx == fromIndex -> toIndex
            fromIndex < toIndex && idx in (fromIndex + 1)..toIndex -> idx - 1
            fromIndex > toIndex && idx in toIndex until fromIndex -> idx + 1
            else -> idx
        }
        trackedKeys = newQueueKeys.toList()
        val remappedUnplayed = unplayedIndices.map(::remap).filter { it in newQueueKeys.indices }.distinct()
        unplayedIndices.clear()
        unplayedIndices.addAll(remappedUnplayed)
        val remappedHistory = historyIndices.map(::remap).filter { it in newQueueKeys.indices }
        historyIndices.clear()
        historyIndices.addAll(remappedHistory)
    }

    fun onQueueItemRemovedKeys(newQueueKeys: List<String>, removedIndex: Int, currentIdx: Int) {
        fun shift(idx: Int): Int? = when {
            idx == removedIndex -> null
            idx > removedIndex -> idx - 1
            else -> idx
        }
        trackedKeys = newQueueKeys.toList()
        val shiftedUnplayed = unplayedIndices.mapNotNull(::shift)
            .filter { it in newQueueKeys.indices && it != currentIdx }
            .distinct()
        unplayedIndices.clear()
        unplayedIndices.addAll(shiftedUnplayed)
        val shiftedHistory = historyIndices.mapNotNull(::shift)
            .filter { it in newQueueKeys.indices }
        historyIndices.clear()
        historyIndices.addAll(shiftedHistory)
    }

    fun nextShuffledIndex(
        queueKeys: List<String>,
        currentIdx: Int,
        allowRefill: Boolean,
        randomPick: (Int) -> Int
    ): Int? {
        if (queueKeys.isEmpty()) return null
        if (queueKeys.size == 1) {
            return if (allowRefill) 0 else null
        }
        syncQueue(queueKeys, currentIdx)
        unplayedIndices.remove(currentIdx)
        if (unplayedIndices.isEmpty()) {
            if (!allowRefill) return null
            for (i in queueKeys.indices) {
                if (i != currentIdx) {
                    unplayedIndices.add(i)
                }
            }
            if (unplayedIndices.isEmpty()) return null
        }
        val chosenPos = randomPick(unplayedIndices.size).coerceIn(0, unplayedIndices.lastIndex)
        val nextIdx = unplayedIndices.removeAt(chosenPos)
        if (currentIdx in queueKeys.indices && currentIdx != nextIdx) {
            historyIndices.add(currentIdx)
        }
        return nextIdx
    }

    fun previousShuffledIndex(queueKeys: List<String>, currentIdx: Int): Int? {
        if (queueKeys.size <= 1) return null
        syncQueue(queueKeys, currentIdx)
        while (historyIndices.isNotEmpty()) {
            val prevIdx = historyIndices.removeAt(historyIndices.lastIndex)
            if (prevIdx in queueKeys.indices && prevIdx != currentIdx) {
                if (currentIdx in queueKeys.indices && currentIdx !in unplayedIndices) {
                    unplayedIndices.add(currentIdx)
                }
                return prevIdx
            }
        }
        return null
    }

    fun hasHistory(queueKeys: List<String>, currentIdx: Int): Boolean {
        if (queueKeys != trackedKeys) return false
        return historyIndices.any { it in queueKeys.indices && it != currentIdx }
    }
}

internal const val LOCAL_BUFFER_FOR_PLAYBACK_MS = 250
internal const val LOCAL_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 500

internal data class LocalLoadControlConfig(
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForPlaybackAfterRebufferMs: Int,
    val backBufferDurationMs: Int,
    val retainBackBufferFromKeyframe: Boolean,
    val prioritizeTimeOverSizeThresholds: Boolean,
    val targetBufferBytes: Int
)

internal fun resolveLocalLoadControlConfig(
    isLowRam: Boolean,
    isHighRam: Boolean
): LocalLoadControlConfig = LocalLoadControlConfig(
    minBufferMs = if (isLowRam) 3_000 else 5_000,
    maxBufferMs = if (isLowRam) 10_000 else 20_000,
    bufferForPlaybackMs = LOCAL_BUFFER_FOR_PLAYBACK_MS,
    bufferForPlaybackAfterRebufferMs = LOCAL_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS,
    backBufferDurationMs = if (isLowRam) 4_000 else 8_000,
    retainBackBufferFromKeyframe = true,
    prioritizeTimeOverSizeThresholds = !isLowRam,
    targetBufferBytes = when {
        isLowRam -> 24 * 1024 * 1024
        isHighRam -> 128 * 1024 * 1024
        else -> 64 * 1024 * 1024
    }
)

/**
 * Adaptive RAM-aware local-storage DefaultLoadControl tuned for high-bitrate 4K UHD Blu-ray
 * Remuxes (60-120+ Mbps) on flagship/mid-range devices while staying OOM-safe on low-RAM devices:
 * - High-RAM (>= 6 GB): 5s/20s/250ms/500ms, 8s back-buffer, prioritizeTimeOverSize = true, 128 MB
 * - Mid-RAM (4-6 GB):   5s/20s/250ms/500ms, 8s back-buffer, prioritizeTimeOverSize = true, 64 MB
 * - Low-RAM (< 4 GB or isLowRamDevice): 3s/10s/250ms/500ms, 4s back-buffer, prioritizeTimeOverSize = false, 24 MB
 */
// LOCKED INVARIANT (DO NOT MODIFY WITHOUT EXPLICIT USER APPROVAL)
@OptIn(UnstableApi::class)
internal fun buildFastLocalLoadControl(context: Context? = null): DefaultLoadControl {
    val am = context?.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val totalRamBytes = if (am != null) {
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        memInfo.totalMem
    } else {
        0L
    }
    val gbBytes = 1024L * 1024L * 1024L
    val isLowRam = am != null && (
        am.isLowRamDevice ||
            (totalRamBytes > 0L && totalRamBytes < 4L * gbBytes) ||
            (totalRamBytes <= 0L && am.memoryClass <= 192)
        )
    val isHighRam = !isLowRam && (
        totalRamBytes >= 6L * gbBytes ||
            (totalRamBytes <= 0L && (am?.memoryClass ?: 0) >= 384)
        )
    val config = resolveLocalLoadControlConfig(isLowRam = isLowRam, isHighRam = isHighRam)

    return DefaultLoadControl.Builder()
        .setAllocator(DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE))
        .setBackBuffer(
            /* backBufferDurationMs = */ config.backBufferDurationMs,
            /* retainBackBufferFromKeyframe = */ config.retainBackBufferFromKeyframe
        )
        .setBufferDurationsMs(
            /* minBufferMs = */ config.minBufferMs,
            /* maxBufferMs = */ config.maxBufferMs,
            /* bufferForPlaybackMs = */ config.bufferForPlaybackMs,
            /* bufferForPlaybackAfterRebufferMs = */ config.bufferForPlaybackAfterRebufferMs
        )
        .setPrioritizeTimeOverSizeThresholds(config.prioritizeTimeOverSizeThresholds)
        .setTargetBufferBytes(config.targetBufferBytes)
        .build()
}

// LOCKED INVARIANT (DO NOT MODIFY WITHOUT EXPLICIT USER APPROVAL)
internal fun resolveScrubFractionalSeekTolerance(fastKeyframeScrubbing: Boolean): Double? =
    if (fastKeyframeScrubbing) 1.0 else null

// LOCKED INVARIANT (DO NOT MODIFY WITHOUT EXPLICIT USER APPROVAL)
@OptIn(UnstableApi::class)
internal fun buildScrubbingModeParameters(tolerance: Double?): ScrubbingModeParameters {
    val sanitized = tolerance?.takeIf { it.isFinite() }?.coerceIn(0.0, 1.0)
    return ScrubbingModeParameters.DEFAULT
        .buildUpon()
        .setDisabledTrackTypes(
            setOf(
                C.TRACK_TYPE_AUDIO,
                C.TRACK_TYPE_METADATA,
                C.TRACK_TYPE_TEXT
            )
        )
        .setFractionalSeekTolerance(sanitized, sanitized)
        .setShouldIncreaseCodecOperatingRate(true)
        .setAllowSkippingMediaCodecFlush(true)
        .setShouldEnableDynamicScheduling(true)
        .build()
}

@OptIn(UnstableApi::class)
internal fun buildLocalLoadControl(context: Context): DefaultLoadControl {
    return buildFastLocalLoadControl(context)
}

internal const val REMOTE_NETWORK_MIN_BUFFER_MS = 90_000
internal const val REMOTE_NETWORK_MAX_BUFFER_MS = 120_000
internal const val REMOTE_NETWORK_BUFFER_FOR_PLAYBACK_MS = 2_500
internal const val REMOTE_NETWORK_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 5_000
internal const val REMOTE_NETWORK_BACK_BUFFER_MS = 15_000
internal const val REMOTE_NETWORK_MIN_TARGET_BUFFER_BYTES = 64 * 1024 * 1024
internal const val REMOTE_NETWORK_MAX_TARGET_BUFFER_BYTES = 144 * 1024 * 1024

internal fun isRemoteNetworkUri(uri: Uri?): Boolean {
    val scheme = uri?.scheme?.lowercase(Locale.ROOT)
    return scheme == "http" || scheme == "https"
}

internal fun resolveActivePlaybackUri(
    video: VideoItem?,
    streamQuality: StreamQualityOption? = null
): Uri? {
    val overrideUrl = streamQuality?.streamUrl?.trim()?.takeIf { it.isNotEmpty() }
    return if (overrideUrl != null) {
        runCatching { Uri.parse(overrideUrl) }.getOrNull()
    } else {
        video?.uri
    }
}

internal fun isRemoteNetworkLoadControlTarget(
    video: VideoItem?,
    streamQuality: StreamQualityOption? = null
): Boolean {
    return isRemoteNetworkUri(resolveActivePlaybackUri(video, streamQuality))
}

internal fun computeRemoteNetworkTargetBufferBytes(memoryClassMb: Int): Int {
    val rawHeapBytes = memoryClassMb.coerceAtLeast(0).toLong() * 1024L * 1024L
    val scaledBytes = (rawHeapBytes * 28L) / 100L
    return scaledBytes
        .coerceIn(
            REMOTE_NETWORK_MIN_TARGET_BUFFER_BYTES.toLong(),
            REMOTE_NETWORK_MAX_TARGET_BUFFER_BYTES.toLong()
        )
        .toInt()
}

/**
 * Aggressive RAM-capped DefaultLoadControl for remote HTTP/HTTPS network streams only:
 * - Forward buffer: minBufferMs = 90_000, maxBufferMs = 120_000
 * - Fast startup/rebuffer: bufferForPlaybackMs = 2_500, bufferForPlaybackAfterRebufferMs = 5_000
 * - Back-buffer: backBufferDurationMs = 15_000, retainBackBufferFromKeyframe = true
 * - prioritizeTimeOverSizeThresholds = false so targetBufferBytes enforces a hard OOM-safe RAM ceiling
 * - targetBufferBytes: ~28% of ActivityManager.memoryClass clamped strictly to [64 MB, 144 MB]
 */
@OptIn(UnstableApi::class)
internal fun buildNetworkLoadControl(context: Context? = null): DefaultLoadControl {
    val am = context?.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memoryClassMb = am?.memoryClass ?: 0
    val targetBufferBytes = computeRemoteNetworkTargetBufferBytes(memoryClassMb)
    return DefaultLoadControl.Builder()
        .setAllocator(DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE))
        .setBufferDurationsMs(
            /* minBufferMs = */ REMOTE_NETWORK_MIN_BUFFER_MS,
            /* maxBufferMs = */ REMOTE_NETWORK_MAX_BUFFER_MS,
            /* bufferForPlaybackMs = */ REMOTE_NETWORK_BUFFER_FOR_PLAYBACK_MS,
            /* bufferForPlaybackAfterRebufferMs = */ REMOTE_NETWORK_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS
        )
        .setBackBuffer(
            /* backBufferDurationMs = */ REMOTE_NETWORK_BACK_BUFFER_MS,
            /* retainBackBufferFromKeyframe = */ true
        )
        .setPrioritizeTimeOverSizeThresholds(false)
        .setTargetBufferBytes(targetBufferBytes)
        .build()
}

/**
 * Zero-allocation multichannel (3ch..8ch, including 5.1 / 7.1 BluRay DTS, TrueHD, E-AC-3, AC-3, MLP, FLAC)
 * downmixer and real-time StereoMode (Stereo / Mono / Left Only / Right Only) PCM processor.
 * - Honors [outputChannelMode]:
 *   - AUTO + STEREO bypasses 3ch..8ch multichannel PCM untouched for native output.
 *   - STEREO downmixes 3ch..8ch cleanly to 2.0 stereo.
 *   - DOWNMIX_5_1 applies full surround + LFE downmix weights to 2.0 stereo.
 * - Pure zero-overhead passthrough (`isActive() == false`) whenever outputChannelMode is AUTO
 *   and stereoMode is STEREO (default) so DefaultAudioSink never copies or touches PCM buffers.
 */
@OptIn(UnstableApi::class)
private class MultichannelStereoDownmixProcessor : BaseAudioProcessor() {

    @Volatile
    var outputChannelMode: AudioOutputChannelMode = AudioOutputChannelMode.AUTO

    @Volatile
    var stereoMode: StereoMode = StereoMode.STEREO

    @Volatile
    var lastConfiguredInputChannels: Int = 0

    override fun isActive(): Boolean {
        if (outputChannelMode == AudioOutputChannelMode.AUTO && stereoMode == StereoMode.STEREO) {
            return false
        }
        return super.isActive()
    }

    fun requiresProcessing(channelCount: Int): Boolean {
        if (channelCount < 2) return false
        if (stereoMode != StereoMode.STEREO) return true
        return channelCount > 2 && outputChannelMode != AudioOutputChannelMode.AUTO
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        lastConfiguredInputChannels = inputAudioFormat.channelCount
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        if (!requiresProcessing(inputAudioFormat.channelCount)) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return AudioProcessor.AudioFormat(
            inputAudioFormat.sampleRate,
            /* channelCount = */ 2,
            inputAudioFormat.encoding
        )
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val position = inputBuffer.position()
        val limit = inputBuffer.limit()
        if (position >= limit) return
        val inChannels = inputAudioFormat.channelCount
        val isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val bytesPerSample = if (isFloat) 4 else 2
        val inputFrameBytes = inChannels * bytesPerSample
        if (inChannels < 2 || inputFrameBytes <= 0) {
            inputBuffer.position(limit)
            return
        }
        val frameCount = (limit - position) / inputFrameBytes
        if (frameCount <= 0) {
            inputBuffer.position(limit)
            return
        }

        val currentStereoMode = stereoMode
        val currentChannelMode = outputChannelMode
        val end = position + frameCount * inputFrameBytes

        // Fast bulk passthrough if switched back to 2ch STEREO before next reconfigure
        if (inChannels == 2 && currentStereoMode == StereoMode.STEREO) {
            val remainingBytes = frameCount * inputFrameBytes
            val outputBuffer = replaceOutputBuffer(remainingBytes)
            val oldLimit = inputBuffer.limit()
            inputBuffer.limit(end)
            outputBuffer.put(inputBuffer)
            inputBuffer.limit(oldLimit)
            inputBuffer.position(limit)
            outputBuffer.flip()
            return
        }

        val outputBuffer = replaceOutputBuffer(frameCount * 2 * bytesPerSample)
        var idx = position
        val includeLfeAndFullSurround = currentChannelMode != AudioOutputChannelMode.STEREO

        if (!isFloat) {
            while (idx < end) {
                var left: Float
                var right: Float
                when (inChannels) {
                    2 -> {
                        left = inputBuffer.getShort(idx).toFloat()
                        right = inputBuffer.getShort(idx + 2).toFloat()
                    }
                    3 -> {
                        val fl = inputBuffer.getShort(idx).toFloat()
                        val fr = inputBuffer.getShort(idx + 2).toFloat()
                        val c = inputBuffer.getShort(idx + 4).toFloat()
                        left = fl * 0.70f + c * 0.50f
                        right = fr * 0.70f + c * 0.50f
                    }
                    4 -> {
                        val fl = inputBuffer.getShort(idx).toFloat()
                        val fr = inputBuffer.getShort(idx + 2).toFloat()
                        val bl = inputBuffer.getShort(idx + 4).toFloat()
                        val br = inputBuffer.getShort(idx + 6).toFloat()
                        val rearWeight = if (includeLfeAndFullSurround) 0.50f else 0.38f
                        left = fl * 0.65f + bl * rearWeight
                        right = fr * 0.65f + br * rearWeight
                    }
                    5 -> {
                        val fl = inputBuffer.getShort(idx).toFloat()
                        val fr = inputBuffer.getShort(idx + 2).toFloat()
                        val fc = inputBuffer.getShort(idx + 4).toFloat()
                        val bl = inputBuffer.getShort(idx + 6).toFloat()
                        val br = inputBuffer.getShort(idx + 8).toFloat()
                        val rearWeight = if (includeLfeAndFullSurround) 0.42f else 0.34f
                        left = fl * 0.60f + fc * 0.45f + bl * rearWeight
                        right = fr * 0.60f + fc * 0.45f + br * rearWeight
                    }
                    6 -> {
                        // 5.1: FL, FR, FC, LFE, BL/SL, BR/SR
                        val fl = inputBuffer.getShort(idx).toFloat()
                        val fr = inputBuffer.getShort(idx + 2).toFloat()
                        val fc = inputBuffer.getShort(idx + 4).toFloat()
                        val lfe = inputBuffer.getShort(idx + 6).toFloat()
                        val bl = inputBuffer.getShort(idx + 8).toFloat()
                        val br = inputBuffer.getShort(idx + 10).toFloat()
                        if (includeLfeAndFullSurround) {
                            left = fl * 0.62f + fc * 0.48f + lfe * 0.14f + bl * 0.42f
                            right = fr * 0.62f + fc * 0.48f + lfe * 0.14f + br * 0.42f
                        } else {
                            left = fl * 0.66f + fc * 0.46f + bl * 0.34f
                            right = fr * 0.66f + fc * 0.46f + br * 0.34f
                        }
                    }
                    7 -> {
                        // 6.1: FL, FR, FC, LFE, BC, SL, SR
                        val fl = inputBuffer.getShort(idx).toFloat()
                        val fr = inputBuffer.getShort(idx + 2).toFloat()
                        val fc = inputBuffer.getShort(idx + 4).toFloat()
                        val lfe = inputBuffer.getShort(idx + 6).toFloat()
                        val bc = inputBuffer.getShort(idx + 8).toFloat()
                        val sl = inputBuffer.getShort(idx + 10).toFloat()
                        val sr = inputBuffer.getShort(idx + 12).toFloat()
                        if (includeLfeAndFullSurround) {
                            left = fl * 0.58f + fc * 0.45f + lfe * 0.12f + bc * 0.34f + sl * 0.38f
                            right = fr * 0.58f + fc * 0.45f + lfe * 0.12f + bc * 0.34f + sr * 0.38f
                        } else {
                            left = fl * 0.64f + fc * 0.45f + bc * 0.26f + sl * 0.30f
                            right = fr * 0.64f + fc * 0.45f + bc * 0.26f + sr * 0.30f
                        }
                    }
                    8 -> {
                        // 7.1: FL, FR, FC, LFE, BL, BR, SL, SR
                        val fl = inputBuffer.getShort(idx).toFloat()
                        val fr = inputBuffer.getShort(idx + 2).toFloat()
                        val fc = inputBuffer.getShort(idx + 4).toFloat()
                        val lfe = inputBuffer.getShort(idx + 6).toFloat()
                        val bl = inputBuffer.getShort(idx + 8).toFloat()
                        val br = inputBuffer.getShort(idx + 10).toFloat()
                        val sl = inputBuffer.getShort(idx + 12).toFloat()
                        val sr = inputBuffer.getShort(idx + 14).toFloat()
                        if (includeLfeAndFullSurround) {
                            left = fl * 0.56f + fc * 0.45f + lfe * 0.12f + bl * 0.34f + sl * 0.34f
                            right = fr * 0.56f + fc * 0.45f + lfe * 0.12f + br * 0.34f + sr * 0.34f
                        } else {
                            left = fl * 0.62f + fc * 0.45f + bl * 0.28f + sl * 0.28f
                            right = fr * 0.62f + fc * 0.45f + br * 0.28f + sr * 0.28f
                        }
                    }
                    else -> {
                        var lSum = 0f
                        var rSum = 0f
                        var lCount = 0
                        var rCount = 0
                        for (ch in 0 until inChannels) {
                            val sample = inputBuffer.getShort(idx + ch * 2).toFloat()
                            if (ch % 2 == 0) {
                                lSum += sample
                                lCount++
                            } else {
                                rSum += sample
                                rCount++
                            }
                        }
                        left = if (lCount > 0) lSum / lCount else 0f
                        right = if (rCount > 0) rSum / rCount else 0f
                    }
                }
                val outLeft: Float
                val outRight: Float
                when (currentStereoMode) {
                    StereoMode.STEREO -> {
                        outLeft = left
                        outRight = right
                    }
                    StereoMode.MONO -> {
                        val mono = (left + right) * 0.5f
                        outLeft = mono
                        outRight = mono
                    }
                    StereoMode.LEFT_ONLY -> {
                        outLeft = left
                        outRight = left
                    }
                    StereoMode.RIGHT_ONLY -> {
                        outLeft = right
                        outRight = right
                    }
                }
                outputBuffer.putShort(outLeft.coerceIn(-32768f, 32767f).toInt().toShort())
                outputBuffer.putShort(outRight.coerceIn(-32768f, 32767f).toInt().toShort())
                idx += inputFrameBytes
            }
        } else {
            while (idx < end) {
                var left: Float
                var right: Float
                when (inChannels) {
                    2 -> {
                        left = inputBuffer.getFloat(idx)
                        right = inputBuffer.getFloat(idx + 4)
                    }
                    3 -> {
                        val fl = inputBuffer.getFloat(idx)
                        val fr = inputBuffer.getFloat(idx + 4)
                        val c = inputBuffer.getFloat(idx + 8)
                        left = fl * 0.70f + c * 0.50f
                        right = fr * 0.70f + c * 0.50f
                    }
                    4 -> {
                        val fl = inputBuffer.getFloat(idx)
                        val fr = inputBuffer.getFloat(idx + 4)
                        val bl = inputBuffer.getFloat(idx + 8)
                        val br = inputBuffer.getFloat(idx + 12)
                        val rearWeight = if (includeLfeAndFullSurround) 0.50f else 0.38f
                        left = fl * 0.65f + bl * rearWeight
                        right = fr * 0.65f + br * rearWeight
                    }
                    5 -> {
                        val fl = inputBuffer.getFloat(idx)
                        val fr = inputBuffer.getFloat(idx + 4)
                        val fc = inputBuffer.getFloat(idx + 8)
                        val bl = inputBuffer.getFloat(idx + 12)
                        val br = inputBuffer.getFloat(idx + 16)
                        val rearWeight = if (includeLfeAndFullSurround) 0.42f else 0.34f
                        left = fl * 0.60f + fc * 0.45f + bl * rearWeight
                        right = fr * 0.60f + fc * 0.45f + br * rearWeight
                    }
                    6 -> {
                        val fl = inputBuffer.getFloat(idx)
                        val fr = inputBuffer.getFloat(idx + 4)
                        val fc = inputBuffer.getFloat(idx + 8)
                        val lfe = inputBuffer.getFloat(idx + 12)
                        val bl = inputBuffer.getFloat(idx + 16)
                        val br = inputBuffer.getFloat(idx + 20)
                        if (includeLfeAndFullSurround) {
                            left = fl * 0.62f + fc * 0.48f + lfe * 0.14f + bl * 0.42f
                            right = fr * 0.62f + fc * 0.48f + lfe * 0.14f + br * 0.42f
                        } else {
                            left = fl * 0.66f + fc * 0.46f + bl * 0.34f
                            right = fr * 0.66f + fc * 0.46f + br * 0.34f
                        }
                    }
                    7 -> {
                        val fl = inputBuffer.getFloat(idx)
                        val fr = inputBuffer.getFloat(idx + 4)
                        val fc = inputBuffer.getFloat(idx + 8)
                        val lfe = inputBuffer.getFloat(idx + 12)
                        val bc = inputBuffer.getFloat(idx + 16)
                        val sl = inputBuffer.getFloat(idx + 20)
                        val sr = inputBuffer.getFloat(idx + 24)
                        if (includeLfeAndFullSurround) {
                            left = fl * 0.58f + fc * 0.45f + lfe * 0.12f + bc * 0.34f + sl * 0.38f
                            right = fr * 0.58f + fc * 0.45f + lfe * 0.12f + bc * 0.34f + sr * 0.38f
                        } else {
                            left = fl * 0.64f + fc * 0.45f + bc * 0.26f + sl * 0.30f
                            right = fr * 0.64f + fc * 0.45f + bc * 0.26f + sr * 0.30f
                        }
                    }
                    8 -> {
                        val fl = inputBuffer.getFloat(idx)
                        val fr = inputBuffer.getFloat(idx + 4)
                        val fc = inputBuffer.getFloat(idx + 8)
                        val lfe = inputBuffer.getFloat(idx + 12)
                        val bl = inputBuffer.getFloat(idx + 16)
                        val br = inputBuffer.getFloat(idx + 20)
                        val sl = inputBuffer.getFloat(idx + 24)
                        val sr = inputBuffer.getFloat(idx + 28)
                        if (includeLfeAndFullSurround) {
                            left = fl * 0.56f + fc * 0.45f + lfe * 0.12f + bl * 0.34f + sl * 0.34f
                            right = fr * 0.56f + fc * 0.45f + lfe * 0.12f + br * 0.34f + sr * 0.34f
                        } else {
                            left = fl * 0.62f + fc * 0.45f + bl * 0.28f + sl * 0.28f
                            right = fr * 0.62f + fc * 0.45f + br * 0.28f + sr * 0.28f
                        }
                    }
                    else -> {
                        var lSum = 0f
                        var rSum = 0f
                        var lCount = 0
                        var rCount = 0
                        for (ch in 0 until inChannels) {
                            val sample = inputBuffer.getFloat(idx + ch * 4)
                            if (ch % 2 == 0) {
                                lSum += sample
                                lCount++
                            } else {
                                rSum += sample
                                rCount++
                            }
                        }
                        left = if (lCount > 0) lSum / lCount else 0f
                        right = if (rCount > 0) rSum / rCount else 0f
                    }
                }
                val outLeft: Float
                val outRight: Float
                when (currentStereoMode) {
                    StereoMode.STEREO -> {
                        outLeft = left
                        outRight = right
                    }
                    StereoMode.MONO -> {
                        val mono = (left + right) * 0.5f
                        outLeft = mono
                        outRight = mono
                    }
                    StereoMode.LEFT_ONLY -> {
                        outLeft = left
                        outRight = left
                    }
                    StereoMode.RIGHT_ONLY -> {
                        outLeft = right
                        outRight = right
                    }
                }
                outputBuffer.putFloat(outLeft.coerceIn(-1.0f, 1.0f))
                outputBuffer.putFloat(outRight.coerceIn(-1.0f, 1.0f))
                idx += inputFrameBytes
            }
        }

        inputBuffer.position(limit)
        outputBuffer.flip()
    }

    override fun onFlush() {
        super.onFlush()
    }

    override fun onReset() {
        super.onReset()
        lastConfiguredInputChannels = 0
    }
}

/**
 * Point 7: Comprehensive ISO-639-1 & ISO-639-2/B Language Resolver (Matching MX Player Pro).
 */
fun resolveLanguageName(rawLang: String?): String? {
    val normalized = rawLang?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() } ?: return null
    val baseCode = normalized.substringBefore('-').substringBefore('_').trim()
    if (baseCode.isEmpty() || baseCode == "und" || baseCode == "unk" || baseCode == "unknown" || baseCode == "mul" || baseCode == "zxx") {
        return null
    }

    val explicitIsoMap = mapOf(
        // 2-letter ISO 639-1
        "hi" to "Hindi",
        "ta" to "Tamil",
        "te" to "Telugu",
        "kn" to "Kannada",
        "ml" to "Malayalam",
        "en" to "English",
        "ja" to "Japanese",
        "ko" to "Korean",
        "es" to "Spanish",
        "fr" to "French",
        "de" to "German",
        "ru" to "Russian",
        "ar" to "Arabic",
        "bn" to "Bengali",
        "mr" to "Marathi",
        "gu" to "Gujarati",
        "pa" to "Punjabi",
        "ur" to "Urdu",
        "zh" to "Chinese",
        "pt" to "Portuguese",
        "it" to "Italian",
        "tr" to "Turkish",
        "th" to "Thai",
        "vi" to "Vietnamese",
        "id" to "Indonesian",
        "ms" to "Malay",
        "pl" to "Polish",
        "nl" to "Dutch",
        "sv" to "Swedish",
        "uk" to "Ukrainian",
        "fa" to "Persian",
        // 3-letter ISO 639-2/T & 639-2/B Bibliographic codes common in MKV/MP4 containers
        "hin" to "Hindi",
        "tam" to "Tamil",
        "tel" to "Telugu",
        "kan" to "Kannada",
        "mal" to "Malayalam",
        "ben" to "Bengali",
        "mar" to "Marathi",
        "guj" to "Gujarati",
        "pan" to "Punjabi",
        "urd" to "Urdu",
        "eng" to "English",
        "jpn" to "Japanese",
        "kor" to "Korean",
        "spa" to "Spanish",
        "fre" to "French",
        "fra" to "French",
        "ger" to "German",
        "deu" to "German",
        "rus" to "Russian",
        "ara" to "Arabic",
        "chi" to "Chinese",
        "zho" to "Chinese",
        "por" to "Portuguese",
        "ita" to "Italian",
        "tur" to "Turkish",
        "tha" to "Thai",
        "vie" to "Vietnamese",
        "ind" to "Indonesian",
        "may" to "Malay",
        "msa" to "Malay",
        "pol" to "Polish",
        "dut" to "Dutch",
        "nld" to "Dutch",
        "swe" to "Swedish",
        "ukr" to "Ukrainian",
        "per" to "Persian",
        "fas" to "Persian"
    )

    explicitIsoMap[baseCode]?.let { return it }
    explicitIsoMap[normalized]?.let { return it }

    val localeDisplay = Locale.forLanguageTag(baseCode).getDisplayLanguage(Locale.ENGLISH).trim()
    if (
        localeDisplay.isNotEmpty() &&
        !localeDisplay.equals(baseCode, ignoreCase = true) &&
        !localeDisplay.equals("und", ignoreCase = true) &&
        !localeDisplay.equals("unknown", ignoreCase = true)
    ) {
        return localeDisplay.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ENGLISH) else it.toString() }
    }
    return null
}

private val STANDALONE_AD_AUDIO_REGEX = Regex("""(?:^|[^a-z0-9])ad(?:$|[^a-z0-9])""")

@OptIn(UnstableApi::class)
internal fun isCommentaryOrDescriptiveAudio(format: Format): Boolean {
    val descriptiveRoleMask =
        C.ROLE_FLAG_COMMENTARY or
            C.ROLE_FLAG_DESCRIBES_VIDEO or
            C.ROLE_FLAG_DESCRIBES_MUSIC_AND_SOUND
    if ((format.roleFlags and descriptiveRoleMask) != 0) return true
    val label = format.label.orEmpty().lowercase(Locale.ROOT)
    if (label.isEmpty()) return false
    return label.contains("commentary") ||
        label.contains("director") ||
        label.contains("interview") ||
        label.contains("cast") ||
        label.contains("crew") ||
        label.contains("audio description") ||
        label.contains("descriptive") ||
        label.contains("narration") ||
        label.contains("visually impaired") ||
        label.contains("for the blind") ||
        label.contains("(ad)") ||
        label.contains("[ad]") ||
        STANDALONE_AD_AUDIO_REGEX.containsMatchIn(label)
}

@OptIn(UnstableApi::class)
internal fun audioQualityTier(format: Format): Int {
    val mime = format.sampleMimeType?.trim()?.lowercase(Locale.ROOT).orEmpty()
    val codecs = format.codecs?.trim()?.lowercase(Locale.ROOT).orEmpty()
    return when {
        mime == MimeTypes.AUDIO_TRUEHD ||
            mime == "audio/mlp" ||
            mime == "audio/mlpa" ||
            mime == MimeTypes.AUDIO_DTS_HD ||
            mime == MimeTypes.AUDIO_DTS_X ||
            mime.startsWith("audio/vnd.dts.hd") ||
            mime.startsWith("audio/vnd.dts.uhd") ||
            mime == MimeTypes.AUDIO_FLAC ||
            mime == MimeTypes.AUDIO_ALAC ||
            mime == MimeTypes.AUDIO_RAW ||
            mime == "audio/g711-alaw" ||
            mime == "audio/g711-mlaw" ||
            mime == "audio/pcm" ||
            mime.startsWith("audio/l16") ||
            mime.startsWith("audio/l24") ||
            codecs.contains("truehd") ||
            codecs.contains("mlpa") ||
            codecs.contains("dtshd") ||
            codecs.contains("dts-hd") -> 4
        mime == MimeTypes.AUDIO_DTS ||
            mime == MimeTypes.AUDIO_DTS_EXPRESS ||
            mime == MimeTypes.AUDIO_E_AC3 ||
            mime == MimeTypes.AUDIO_E_AC3_JOC ||
            codecs.contains("ec-3") ||
            codecs.contains("eac3") -> 3
        mime == MimeTypes.AUDIO_AC3 ||
            mime == MimeTypes.AUDIO_OPUS ||
            codecs.contains("ac-3") ||
            codecs.contains("opus") -> 2
        else -> 1
    }
}

@OptIn(UnstableApi::class)
class PlayerEngineManager(
    private val context: Context,
    private val prefs: NocturnePrefs,
    private val onProgressSaved: () -> Unit = {},
    private val eagerInitExoPlayer: Boolean = true,
    private val onMetadataHealed: (video: VideoItem, resolvedDurationMs: Long, resolvedFps: Float) -> Unit = { _, _, _ -> }
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _exoPlayerFlow = MutableStateFlow<ExoPlayer?>(null)
    val exoPlayerFlow: StateFlow<ExoPlayer?> = _exoPlayerFlow.asStateFlow()

    val exoPlayer: ExoPlayer?
        get() = _exoPlayerFlow.value

    private val equalizerProcessor = OnyxEqualizerAudioProcessor()
    private var activeAudioProcessor: MultichannelStereoDownmixProcessor? = null
    @Volatile
    private var lastDetectedAudioChannelCount: Int = 2

    private var positionPollerJob: Job? = null
    private var partialMkvPollerJob: Job? = null
    @Volatile
    private var activePartialMkvHandle: PartialMkvSeekMapHandle? = null
    private var sleepTimerJob: Job? = null
    private var sleepFadeSavedVolume: Float? = null
    private var toastDismissJob: Job? = null
    private var pendingRemoteProbeJob: Job? = null
    private var activeHttpRequestHeaders: Map<String, String> = emptyMap()
    private enum class ExtractionRetryStage {
        DEFAULT,
        NO_CUES_MKV,
        FFMPEG_EXTRACTOR,
        ERROR
    }

    private var detectedRemoteMimeType: String? = null
    private var fallbackRetryCount: Int = 0
    private var extractionRetryStage: ExtractionRetryStage = ExtractionRetryStage.DEFAULT
    private var hasAttemptedPendingFileUriFallback: Boolean = false
    private var lastRequestedSeekTargetMs: Long = -1L
    private var hasAttemptedNearEofRecovery: Boolean = false
    private var lastHealedMetadataKey: String? = null
    @Volatile
    private var probedContainerFps: Float = 0f
    @Volatile
    private var lastMeasuredVideoFps: Float = 0f
    private val framePtsLock = Any()
    private val framePtsRingUs = LongArray(12)
    private val frameDeltaScratchUs = LongArray(11)
    private var framePtsCount: Int = 0
    private var lastFramePtsUs: Long = C.TIME_UNSET

    private fun resetMeasuredFps() {
        synchronized(framePtsLock) {
            framePtsCount = 0
            lastFramePtsUs = C.TIME_UNSET
            lastMeasuredVideoFps = 0f
        }
    }

    private fun resolveBestVideoFps(formatFps: Float): Float {
        if (formatFps in 1f..240f) return formatFps
        val probed = probedContainerFps
        if (probed in 1f..240f) return probed
        val measured = lastMeasuredVideoFps
        if (measured in 1f..240f) return measured
        val cached = _currentVideo.value?.frameRate ?: 0f
        if (cached in 1f..240f && kotlin.math.abs(cached - 60f) > 0.05f) return cached
        return 0f
    }

    private fun maybeHealCurrentVideoMetadata(resolvedDurationMs: Long, resolvedFps: Float) {
        val current = _currentVideo.value ?: return
        if (isNetworkSource(current, activeStreamQuality)) return
        val validDur = resolvedDurationMs.takeIf { it > 0L } ?: 0L
        val validFps = resolvedFps.takeIf { it in 1f..240f } ?: 0f

        val durationImproved = validDur > 0L && kotlin.math.abs(validDur - current.durationMs) > 5_000L
        val fpsImproved = validFps > 0f && (
            current.frameRate <= 0f ||
                (kotlin.math.abs(current.frameRate - 60f) < 0.05f && kotlin.math.abs(validFps - 60f) > 0.5f)
            )
        if (!durationImproved && !fpsImproved) return

        val nextDur = if (durationImproved) validDur else current.durationMs
        val nextFps = if (fpsImproved) validFps else current.frameRate
        val healKey = "${current.uri}|$nextDur|${(nextFps * 100f).toInt()}"
        if (lastHealedMetadataKey == healKey) return
        lastHealedMetadataKey = healKey

        _currentVideo.value = current.copy(durationMs = nextDur, frameRate = nextFps)
        onMetadataHealed(current, nextDur, nextFps)
    }

    private fun isBenignNearEofIoError(error: PlaybackException): Boolean {
        if (error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE
        ) {
            return true
        }
        var cur: Throwable? = error.cause
        var depth = 0
        while (cur != null && depth < 16) {
            if (cur is EOFException) return true
            if (cur is DataSourceException && cur.reason == DataSourceException.POSITION_OUT_OF_RANGE) {
                return true
            }
            val next = cur.cause
            if (next === cur) break
            cur = next
            depth++
        }
        return false
    }

    private val videoFrameMetadataListener = VideoFrameMetadataListener { presentationTimeUs, _, format, _ ->
        val fmtFps = format.frameRate
        if (fmtFps in 1f..240f) {
            if (lastMeasuredVideoFps != fmtFps) {
                lastMeasuredVideoFps = fmtFps
                scope.launch {
                    _liveTelemetry.value = _liveTelemetry.value.copy(fps = fmtFps)
                    maybeHealCurrentVideoMetadata(0L, fmtFps)
                }
            }
            return@VideoFrameMetadataListener
        }
        var newlyResolvedFps = 0f
        synchronized(framePtsLock) {
            if (lastMeasuredVideoFps in 1f..240f && framePtsCount >= framePtsRingUs.size) {
                return@VideoFrameMetadataListener
            }
            val prevPts = lastFramePtsUs
            if (prevPts != C.TIME_UNSET && presentationTimeUs < prevPts) {
                // Seek or loop discontinuity: restart measurement window
                framePtsCount = 0
                lastFramePtsUs = presentationTimeUs
                return@VideoFrameMetadataListener
            }
            lastFramePtsUs = presentationTimeUs
            if (prevPts == C.TIME_UNSET) return@VideoFrameMetadataListener
            val delta = presentationTimeUs - prevPts
            if (delta <= 0L || delta > 1_000_000L) return@VideoFrameMetadataListener

            if (framePtsCount < framePtsRingUs.size) {
                framePtsRingUs[framePtsCount++] = presentationTimeUs
            }
            if (framePtsCount >= 7) {
                val deltaCount = framePtsCount - 1
                var valid = 0
                for (i in 0 until deltaCount) {
                    val d = framePtsRingUs[i + 1] - framePtsRingUs[i]
                    if (d in 4_000L..1_000_000L) {
                        frameDeltaScratchUs[valid++] = d
                    }
                }
                if (valid >= 6) {
                    // Zero-allocation insertion sort (valid <= 11)
                    for (i in 1 until valid) {
                        val key = frameDeltaScratchUs[i]
                        var j = i - 1
                        while (j >= 0 && frameDeltaScratchUs[j] > key) {
                            frameDeltaScratchUs[j + 1] = frameDeltaScratchUs[j]
                            j--
                        }
                        frameDeltaScratchUs[j + 1] = key
                    }
                    val medianUs = frameDeltaScratchUs[valid / 2]
                    if (medianUs > 0L) {
                        val candidate = (1_000_000.0 / medianUs.toDouble()).toFloat()
                        if (candidate in 1f..240f) {
                            val prevMeasured = lastMeasuredVideoFps
                            lastMeasuredVideoFps = candidate
                            if (prevMeasured <= 0f || framePtsCount == framePtsRingUs.size) {
                                newlyResolvedFps = candidate
                            }
                        }
                    }
                }
            }
        }
        if (newlyResolvedFps in 1f..240f) {
            scope.launch {
                val best = resolveBestVideoFps(0f)
                if (best in 1f..240f) {
                    _liveTelemetry.value = _liveTelemetry.value.copy(fps = best)
                    maybeHealCurrentVideoMetadata(0L, best)
                }
            }
        }
    }

    // Synchronized Fallback Audio Engine for AC3 / EAC3 / DTS / TrueHD / external audio files
    private var externalAudioPlayer: MediaPlayer? = null
    private var externalAudioActive: Boolean = false

    private var lastKnownIsLandscape: Boolean = true

    private var baseUserPlaybackSpeed: Float = 1.0f
    private var isSpeedHoldActive: Boolean = false
    private var parsedExternalSubtitles: List<SubtitleCue> = emptyList()
    private var exoNativeCueText: String? = null
    private var exoNativeCueMarkup: String? = null

    private val _currentVideo = MutableStateFlow<VideoItem?>(null)
    val currentVideo: StateFlow<VideoItem?> = _currentVideo.asStateFlow()

    private val _playlistQueue = MutableStateFlow<List<VideoItem>>(emptyList())
    val playlistQueue: StateFlow<List<VideoItem>> = _playlistQueue.asStateFlow()
    private val shuffleTracker = OnyxQueueShuffleTracker()

    private val _activeDecoder = MutableStateFlow(prefs.defaultDecoderMode)
    val activeDecoder: StateFlow<DecoderMode> = _activeDecoder.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isEffectivelyPlaying = MutableStateFlow(false)
    val isEffectivelyPlaying: StateFlow<Boolean> = _isEffectivelyPlaying.asStateFlow()

    private val _playbackError = MutableStateFlow<OnyxMappedPlaybackError?>(null)
    val playbackError: StateFlow<OnyxMappedPlaybackError?> = _playbackError.asStateFlow()

    private val _playbackErrorMessage = MutableStateFlow<String?>(null)
    val playbackErrorMessage: StateFlow<String?> = _playbackErrorMessage.asStateFlow()

    private fun clearPlaybackError() {
        _playbackError.value = null
        _playbackErrorMessage.value = null
    }

    private fun reportPlaybackError(error: OnyxMappedPlaybackError) {
        _playbackError.value = error
        _playbackErrorMessage.value = error.friendlyMessage
    }

    private val _currentPositionMs = MutableStateFlow(0L)
    val currentPositionMs: StateFlow<Long> = _currentPositionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    // Non-null ONLY when playing a partially downloaded local MKV/WebM via PartialMkvSeekMap fallback
    private val _partialDownloadedTimeMs = MutableStateFlow<Long?>(null)
    val partialDownloadedTimeMs: StateFlow<Long?> = _partialDownloadedTimeMs.asStateFlow()

    private val _partialSafeMaxSeekMs = MutableStateFlow<Long?>(null)
    val partialSafeMaxSeekMs: StateFlow<Long?> = _partialSafeMaxSeekMs.asStateFlow()

    private val _videoWidth = MutableStateFlow(1920)
    val videoWidth: StateFlow<Int> = _videoWidth.asStateFlow()

    private val _videoHeight = MutableStateFlow(1080)
    val videoHeight: StateFlow<Int> = _videoHeight.asStateFlow()

    private val _pixelWidthHeightRatio = MutableStateFlow(1.0f)
    val pixelWidthHeightRatio: StateFlow<Float> = _pixelWidthHeightRatio.asStateFlow()

    private val _videoUnappliedRotationDegrees = MutableStateFlow(0)
    val videoUnappliedRotationDegrees: StateFlow<Int> = _videoUnappliedRotationDegrees.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(
        if (prefs.globalSettings.rememberState.playbackSpeedAllVideos) {
            prefs.globalPlaybackSpeed.coerceIn(0.1f, 5.0f)
        } else {
            1.0f
        }
    )
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _aspectRatioMode = MutableStateFlow(
        if (prefs.globalSettings.rememberState.aspectRatio) {
            prefs.getOrientationAspectRatio(isLandscape = true)
        } else {
            AspectRatioMode.FIT
        }
    )
    val aspectRatioMode: StateFlow<AspectRatioMode> = _aspectRatioMode.asStateFlow()

    private val _loopMode = MutableStateFlow(
        if (prefs.globalSettings.rememberState.loopMode) prefs.savedLoopMode else LoopMode.OFF
    )
    val loopMode: StateFlow<LoopMode> = _loopMode.asStateFlow()

    private val _isShuffleEnabled = MutableStateFlow(
        if (prefs.globalSettings.rememberState.shuffle) prefs.savedShuffleEnabled else false
    )
    val isShuffleEnabled: StateFlow<Boolean> = _isShuffleEnabled.asStateFlow()

    private val _isMuted = MutableStateFlow(
        if (prefs.globalSettings.rememberState.mute) prefs.savedMuteEnabled else false
    )
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    @Volatile
    private var transitionVolumeScale: Float = 1.0f
    private var smoothSwitchFadeJob: Job? = null

    private val _isMusicOnlyMode = MutableStateFlow(false)
    val isMusicOnlyMode: StateFlow<Boolean> = _isMusicOnlyMode.asStateFlow()

    private val _isAudioTrackDisabled = MutableStateFlow(false)
    val isAudioTrackDisabled: StateFlow<Boolean> = _isAudioTrackDisabled.asStateFlow()

    private val _swAudioPreferred = MutableStateFlow(prefs.swAudioPreferred)
    val swAudioPreferred: StateFlow<Boolean> = _swAudioPreferred.asStateFlow()

    private val _externalAudioName = MutableStateFlow<String?>(null)
    val externalAudioName: StateFlow<String?> = _externalAudioName.asStateFlow()

    private val _stereoMode = MutableStateFlow(prefs.stereoMode)
    val stereoMode: StateFlow<StereoMode> = _stereoMode.asStateFlow()

    private val _audioSyncOffsetMs = MutableStateFlow(prefs.audioSyncOffsetMs)
    val audioSyncOffsetMs: StateFlow<Long> = _audioSyncOffsetMs.asStateFlow()

    private val _avSyncEnabled = MutableStateFlow(prefs.avSyncEnabled)
    val avSyncEnabled: StateFlow<Boolean> = _avSyncEnabled.asStateFlow()

    private val _dialogueDrcEnabled = MutableStateFlow(prefs.dialogueDrcEnabled)
    val dialogueDrcEnabled: StateFlow<Boolean> = _dialogueDrcEnabled.asStateFlow()

    private val _subtitlesEnabled = MutableStateFlow(true)
    val subtitlesEnabled: StateFlow<Boolean> = _subtitlesEnabled.asStateFlow()

    private val _externalSubtitleName = MutableStateFlow<String?>(null)
    val externalSubtitleName: StateFlow<String?> = _externalSubtitleName.asStateFlow()

    var onEmbeddedSubtitleTagDetected: ((videoUri: String, tag: String) -> Unit)? = null
    var onManualSubtitleTagChanged: ((videoUri: String, tag: String) -> Unit)? = null

    private val _subtitleSyncOffsetMs = MutableStateFlow(prefs.subtitleSyncOffsetMs)
    val subtitleSyncOffsetMs: StateFlow<Long> = _subtitleSyncOffsetMs.asStateFlow()

    private val _subtitleSpeedMultiplier = MutableStateFlow(prefs.subtitleSpeedMultiplier)
    val subtitleSpeedMultiplier: StateFlow<Float> = _subtitleSpeedMultiplier.asStateFlow()

    private val _activeSubtitleText = MutableStateFlow<String?>(null)
    val activeSubtitleText: StateFlow<String?> = _activeSubtitleText.asStateFlow()

    private val _activeSubtitleMarkup = MutableStateFlow<String?>(null)
    val activeSubtitleMarkup: StateFlow<String?> = _activeSubtitleMarkup.asStateFlow()

    private val _activeBitmapCues = MutableStateFlow<List<Cue>>(emptyList())
    val activeBitmapCues: StateFlow<List<Cue>> = _activeBitmapCues.asStateFlow()

    @Volatile
    private var cachedRawExoCues: List<Cue> = emptyList()

    @Volatile
    private var latestBitmapCustomization: SubtitleCustomization = prefs.subtitleCustomization

    @Volatile
    private var isBitmapHudControlsVisible: Boolean = false

    @Volatile
    private var bitmapHudBottomClearanceFraction: Float =
        OnyxBitmapCueTransformer.DEFAULT_HUD_BOTTOM_CLEARANCE_FRACTION

    private fun clearBitmapCueState() {
        cachedRawExoCues = emptyList()
        _activeBitmapCues.value = emptyList()
    }

    private fun recomputeActiveBitmapCuesFromCache() {
        if (!_subtitlesEnabled.value ||
            parsedExternalSubtitles.isNotEmpty() ||
            _isActiveAssTrackRenderedByLibass.value
        ) {
            _activeBitmapCues.value = emptyList()
            return
        }
        val raw = cachedRawExoCues
        if (raw.none { it.bitmap != null }) {
            _activeBitmapCues.value = emptyList()
            return
        }
        val transformed = OnyxBitmapCueTransformer.transformBitmapCues(
            cues = raw,
            customization = latestBitmapCustomization,
            isHudVisible = isBitmapHudControlsVisible,
            hudBottomClearanceFraction = bitmapHudBottomClearanceFraction
        )
        _activeBitmapCues.value = transformed.filter { it.bitmap != null }
    }

    fun updateBitmapSubtitlePresentation(
        customization: SubtitleCustomization = prefs.subtitleCustomization,
        isHudVisible: Boolean = isBitmapHudControlsVisible,
        hudBottomClearanceFraction: Float = bitmapHudBottomClearanceFraction
    ) {
        latestBitmapCustomization = customization
        isBitmapHudControlsVisible = isHudVisible
        bitmapHudBottomClearanceFraction = hudBottomClearanceFraction
        // Strict bitmap-only gate: skip completely when no raw bitmap cues are currently cached
        if (cachedRawExoCues.none { it.bitmap != null }) return
        if (!_subtitlesEnabled.value ||
            parsedExternalSubtitles.isNotEmpty() ||
            _isActiveAssTrackRenderedByLibass.value
        ) {
            return
        }
        recomputeActiveBitmapCuesFromCache()
    }

    private val _assHandlerFlow = MutableStateFlow<AssHandler?>(null)
    val assHandlerFlow: StateFlow<AssHandler?> = _assHandlerFlow.asStateFlow()

    private val _isActiveAssTrackRenderedByLibass = MutableStateFlow(false)
    val isActiveAssTrackRenderedByLibass: StateFlow<Boolean> = _isActiveAssTrackRenderedByLibass.asStateFlow()

    private val _assOverlayRebindGeneration = MutableStateFlow(0L)
    val assOverlayRebindGeneration: StateFlow<Long> = _assOverlayRebindGeneration.asStateFlow()

    private val _surfaceResetGeneration = MutableStateFlow(0L)
    val surfaceResetGeneration: StateFlow<Long> = _surfaceResetGeneration.asStateFlow()

    private val _audioTracks = MutableStateFlow<List<TrackItem>>(emptyList())
    val audioTracks: StateFlow<List<TrackItem>> = _audioTracks.asStateFlow()

    private val _subtitleTracks = MutableStateFlow<List<TrackItem>>(emptyList())
    val subtitleTracks: StateFlow<List<TrackItem>> = _subtitleTracks.asStateFlow()

    private val _abLoopStartMs = MutableStateFlow<Long?>(null)
    val abLoopStartMs: StateFlow<Long?> = _abLoopStartMs.asStateFlow()
    val abPointAMs: StateFlow<Long?> = abLoopStartMs

    private val _abLoopEndMs = MutableStateFlow<Long?>(null)
    val abLoopEndMs: StateFlow<Long?> = _abLoopEndMs.asStateFlow()
    val abPointBMs: StateFlow<Long?> = abLoopEndMs

    private val _isAbLoopActive = MutableStateFlow(false)
    val isAbLoopActive: StateFlow<Boolean> = _isAbLoopActive.asStateFlow()

    private var abLoopPollerJob: Job? = null
    private var lastAbLoopJumpRealtimeMs: Long = 0L

    private val _sleepTimerRemainingSec = MutableStateFlow<Int?>(null)
    val sleepTimerRemainingSec: StateFlow<Int?> = _sleepTimerRemainingSec.asStateFlow()

    private val _sleepAtEndOfVideo = MutableStateFlow(false)
    val sleepAtEndOfVideo: StateFlow<Boolean> = _sleepAtEndOfVideo.asStateFlow()

    private val _sleepTimerPauseNonce = MutableStateFlow(0L)
    val sleepTimerPauseNonce: StateFlow<Long> = _sleepTimerPauseNonce.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _eqBands = MutableStateFlow(
        buildDefaultEqBands(loadSaved = prefs.globalSettings.rememberState.equalizer)
    )
    val eqBands: StateFlow<List<EqBand>> = _eqBands.asStateFlow()

    private val _eqEnabled = MutableStateFlow(
        if (prefs.globalSettings.rememberState.equalizer) prefs.eqEnabled else false
    )
    val eqEnabled: StateFlow<Boolean> = _eqEnabled.asStateFlow()

    private val _eqPreset = MutableStateFlow(
        if (prefs.globalSettings.rememberState.equalizer) prefs.eqPreset else EqPreset.FLAT
    )
    val eqPreset: StateFlow<EqPreset> = _eqPreset.asStateFlow()

    private val _bassBoostStrength = MutableStateFlow(
        if (prefs.globalSettings.rememberState.equalizer) prefs.bassBoostStrength else 0
    )
    val bassBoostStrength: StateFlow<Int> = _bassBoostStrength.asStateFlow()

    // Virtual volume 0.0f .. 2.0f (where 1.0f = 100%, 2.0f = 200% boost)
    private val _virtualVolume = MutableStateFlow(readHardwareMusicVolumeFraction())
    val virtualVolume: StateFlow<Float> = _virtualVolume.asStateFlow()

    private val _isVolumeBoostEnabled = MutableStateFlow(prefs.volumeBoostEnabled)
    val isVolumeBoostEnabled: StateFlow<Boolean> = _isVolumeBoostEnabled.asStateFlow()

    private val _liveTelemetry = MutableStateFlow(LiveDecoderTelemetry())
    val liveTelemetry: StateFlow<LiveDecoderTelemetry> = _liveTelemetry.asStateFlow()

    private val _statsForNerdsEnabled = MutableStateFlow(false)
    val statsForNerdsEnabled: StateFlow<Boolean> = _statsForNerdsEnabled.asStateFlow()

    private val _playerStatsSnapshot = MutableStateFlow(PlayerStatsSnapshot())
    val playerStatsSnapshot: StateFlow<PlayerStatsSnapshot> = _playerStatsSnapshot.asStateFlow()

    private val _chapters = MutableStateFlow<List<VideoChapter>>(emptyList())
    val chapters: StateFlow<List<VideoChapter>> = _chapters.asStateFlow()

    private val _pendingResumePromptPositionMs = MutableStateFlow<Long?>(null)
    val pendingResumePromptPositionMs: StateFlow<Long?> = _pendingResumePromptPositionMs.asStateFlow()

    private val _firstFrameRenderedSignal = MutableStateFlow(0L)
    val firstFrameRenderedSignal: StateFlow<Long> = _firstFrameRenderedSignal.asStateFlow()

    private val _hasRenderedFirstFrame = MutableStateFlow(false)
    val hasRenderedFirstFrame: StateFlow<Boolean> = _hasRenderedFirstFrame.asStateFlow()

    private val _hasVideoTrack = MutableStateFlow(false)
    val hasVideoTrack: StateFlow<Boolean> = _hasVideoTrack.asStateFlow()

    private val _playbackState = MutableStateFlow(Player.STATE_IDLE)
    val playbackState: StateFlow<Int> = _playbackState.asStateFlow()

    private val _playWhenReady = MutableStateFlow(false)
    val playWhenReady: StateFlow<Boolean> = _playWhenReady.asStateFlow()

    private data class StagedVideoLaunch(
        val video: VideoItem,
        val queue: List<VideoItem>,
        val overrideDecoder: DecoderMode?,
        val startFromBeginning: Boolean,
        val streamQuality: StreamQualityOption?,
        val isNewPlayerSession: Boolean
    )

    @Volatile
    private var stagedVideoLaunch: StagedVideoLaunch? = null

    private var activeStreamQuality: StreamQualityOption? = null
    private var fallbackStreamQualities: List<StreamQualityOption> = emptyList()
    private var warmLoadedVideoUri: Uri? = null
    private var currentPlayerUsesNetworkLoadControl: Boolean = false
    private val inMemoryProgressCache = ConcurrentHashMap<String, Pair<Long, Long>>()

    private val _isCurrentVideoHdr = MutableStateFlow(false)
    val isCurrentVideoHdr: StateFlow<Boolean> = _isCurrentVideoHdr.asStateFlow()

    private var isUserScrubbing: Boolean = false
    private var isLiveScrubbingModeActive: Boolean = false
    private var lastDispatchedScrubMs: Long = -1L
    private var preScrubPositionMs: Long = -1L
    private var playWhenReadyBeforeScrub: Boolean? = null
    private var activeScrubbingToleranceFraction: Double? = null
    private var lastAppliedScrubbingParams: androidx.media3.exoplayer.ScrubbingModeParameters? = null
    private var lastAppliedScrubbingPlayer: ExoPlayer? = null
    @Volatile
    private var fastKeyframeScrubbingEnabled: Boolean = prefs.globalSettings.fastKeyframeScrubbing
    private var lastAppliedVolumeStepInt: Int = -1
    private var hasRestoredSubtitlesForCurrentVideo: Boolean = false
    private var pendingSavedSubtitlePref: SavedVideoSubtitlePreference? = null
    private var currentExternalSubtitleUriString: String? = null
    private var activeAssHandler: AssHandler? = null
    private var activeAssSubtitleParserFactory: AssSubtitleParserFactory? = null
    @Volatile
    private var nativeAssStylingEnabled: Boolean = prefs.subtitleCustomization.nativeAssStylingEnabled
    private var currentPlayerNativeAssEnabled: Boolean = prefs.subtitleCustomization.nativeAssStylingEnabled
    private var hasRestoredSavedAudioTrackForCurrentMedia: Boolean = false
    private var hasVerifiedAudioTrackForCurrentMedia: Boolean = false
    private var lastAppliedPauseOnAudioFocusLoss: Boolean? = null
    private var lastAppliedPreferredAudioLang: String? = null
    private var lastAppliedPreferredSubtitleLang: String? = null
    private var pendingSavedAudioPref: SavedVideoAudioPreference? = null
    private var activeSessionAudioPref: SavedVideoAudioPreference? = null
    private var isRebuildAudioRestore: Boolean = false
    private var pendingRestorePreviousSyncAfterReady: Boolean = false
    private var currentLaunchId: Long = 0L
    private var pendingInitialKeyframeResumeMs: Long = C.TIME_UNSET
    private var pendingInitialKeyframeResumeLaunchId: Long = -1L

    private fun clearPendingInitialKeyframeResume() {
        pendingInitialKeyframeResumeMs = C.TIME_UNSET
        pendingInitialKeyframeResumeLaunchId = -1L
    }
    private var hasAttemptedCodecReclamationRecovery: Boolean = false
    private var hasAutoFallenBackToSoftwareVideo: Boolean = false
    private var sessionAutoSwFallbackActive: Boolean = false
    private var currentPlayerForceSoftwareVideo: Boolean = false
    private var lastVideoUsedSwDecoder: Boolean = false
    private var lastVideoUsedCpuFfmpegSurface: Boolean = false
    private var activeVideoDecoderName: String? = null
    private var activeAudioDecoderName: String? = null
    private var totalDroppedVideoFrames: Long = 0L
    private var statsPollerJob: Job? = null
    private var firstFrameSurfaceWatchdogJob: Job? = null
    private var boundSurfaceViewRef: WeakReference<SurfaceView>? = null
    private var isStoppingMediaForCloseOrSwap: Boolean = false
    private var lastAsyncSavedUri: String? = null
    private var lastAsyncSavedPosMs: Long = -1L
    private var lastAsyncSavedRealtimeMs: Long = 0L

    private fun cancelFirstFrameSurfaceWatchdog() {
        firstFrameSurfaceWatchdogJob?.cancel()
        firstFrameSurfaceWatchdogJob = null
    }

    private fun scheduleFirstFrameSurfaceWatchdog(expectedPlayer: ExoPlayer) {
        if (_hasRenderedFirstFrame.value) return
        if (firstFrameSurfaceWatchdogJob?.isActive == true) return
        val expectedUri = _currentVideo.value?.uri
        firstFrameSurfaceWatchdogJob = scope.launch {
            delay(1_600L)
            val livePlayer = _exoPlayerFlow.value
            if (livePlayer !== expectedPlayer ||
                _currentVideo.value?.uri != expectedUri ||
                _hasRenderedFirstFrame.value ||
                !_hasVideoTrack.value ||
                livePlayer.playbackState != Player.STATE_READY ||
                !livePlayer.playWhenReady ||
                isUserScrubbing
            ) {
                return@launch
            }
            if (OnyxPipSessionHolder.isPipSessionActive || OnyxFloatingPopupManager.isShowing) {
                return@launch
            }
            val sv = boundSurfaceViewRef?.get()
            if (sv != null && sv.holder.surface?.isValid == true) {
                runCatching {
                    livePlayer.clearVideoSurfaceView(sv)
                    livePlayer.setVideoSurfaceView(sv)
                }
            }
            val vs = livePlayer.videoSize
            if (vs.width > 0 && vs.height > 0) {
                _videoWidth.value = vs.width
                _videoHeight.value = vs.height
                _hasRenderedFirstFrame.value = true
            }
        }
    }

    fun registerBoundSurfaceView(surfaceView: SurfaceView?) {
        val prev = boundSurfaceViewRef?.get()
        if (surfaceView !== prev) {
            cancelFirstFrameSurfaceWatchdog()
        }
        boundSurfaceViewRef = surfaceView?.let { WeakReference(it) }
    }

    private fun detachSurfaceFromPlayer(player: ExoPlayer?) {
        if (player == null) return
        val sv = boundSurfaceViewRef?.get()
        if (sv != null) {
            runCatching { player.clearVideoSurfaceView(sv) }
        }
        runCatching { player.clearVideoSurface() }
    }

    private fun applyNativeSubtitleTimingToPlayer(player: ExoPlayer?) {
        if (player == null) return
        runCatching { player.subtitleDelayMilliseconds = _subtitleSyncOffsetMs.value }
        runCatching { player.subtitleSpeed = _subtitleSpeedMultiplier.value }
    }

    private fun shouldRenderAssNow(): Boolean {
        return activeAssHandler != null &&
            nativeAssStylingEnabled &&
            _subtitlesEnabled.value &&
            !isUserScrubbing &&
            parsedExternalSubtitles.isEmpty() &&
            _isActiveAssTrackRenderedByLibass.value
    }

    private fun refreshActiveAssTrackFlag(tracks: Tracks?) {
        val assActive = activeAssHandler != null &&
            nativeAssStylingEnabled &&
            _subtitlesEnabled.value &&
            parsedExternalSubtitles.isEmpty() &&
            OnyxAssSupport.hasSelectedAssSubtitleTrack(tracks)
        _isActiveAssTrackRenderedByLibass.value = assActive
        if (!assActive) {
            OnyxAssSupport.pushImmediateAssVideoTime(activeAssHandler, -1L)
        } else {
            pushCurrentAssVideoTime(forceImmediate = true)
        }
    }

    fun pushCurrentAssVideoTime(
        positionMsOverride: Long? = null,
        forceImmediate: Boolean = true
    ) {
        val handler = activeAssHandler ?: return
        val targetUs = if (shouldRenderAssNow()) {
            val posMs = positionMsOverride
                ?: _exoPlayerFlow.value?.currentPosition?.takeIf { it >= 0L }
                ?: _currentPositionMs.value
            OnyxAssSupport.computeEffectiveAssTimeUs(
                mediaTimeUs = posMs.coerceAtLeast(0L) * 1_000L,
                syncOffsetMs = _subtitleSyncOffsetMs.value,
                speedMultiplier = _subtitleSpeedMultiplier.value
            )
        } else {
            -1L
        }
        if (forceImmediate) {
            OnyxAssSupport.pushImmediateAssVideoTime(handler, targetUs)
        } else {
            handler.videoTime = targetUs
        }
    }

    fun requestAssOverlayRebind() {
        _assOverlayRebindGeneration.value = _assOverlayRebindGeneration.value + 1L
        pushCurrentAssVideoTime(forceImmediate = true)
    }

    fun setNativeAssStylingEnabled(enabled: Boolean) {
        if (nativeAssStylingEnabled == enabled &&
            currentPlayerNativeAssEnabled == enabled
        ) {
            return
        }
        nativeAssStylingEnabled = enabled
        val current = _currentVideo.value
        val player = _exoPlayerFlow.value
        if (current != null && player != null && hasLoadedMediaItem()) {
            val playerPos = player.currentPosition.takeIf { it != C.TIME_UNSET && it >= 0L }
            val savedPos = when {
                playerPos != null && playerPos > 0L -> playerPos
                player.playbackState == Player.STATE_READY && playerPos == 0L -> 0L
                else -> _currentPositionMs.value.coerceAtLeast(0L)
            }
            val wasPlaying = _playWhenReady.value || _isPlaying.value || player.playWhenReady
            rebuildPlayerAndResume(
                video = current,
                positionMs = savedPos,
                playWhenReady = wasPlaying
            )
        } else {
            if (player != null && !hasLoadedMediaItem()) {
                // Warm-standby or idle ExoPlayer has no active media item (currentPosition == 0L);
                // release it cleanly instead of rebuilding at 0:00 so saved progress remains intact.
                releasePlayerInternal()
            } else if (!enabled) {
                _isActiveAssTrackRenderedByLibass.value = false
                OnyxAssSupport.pushImmediateAssVideoTime(activeAssHandler, -1L)
            }
        }
    }

    private fun classifyVideoDecoderHwSwTag(decoderName: String?): String {
        if (decoderName.isNullOrBlank()) {
            return if (currentPlayerForceSoftwareVideo || _activeDecoder.value == DecoderMode.SW) "SW" else "HW"
        }
        val lower = decoderName.lowercase(Locale.ROOT)
        val isSw = lower.contains("ffmpeg") ||
            lower.contains("dav1d") ||
            lower.contains("nextlib") ||
            lower.startsWith("c2.android.") ||
            lower.startsWith("omx.google.") ||
            lower.contains("software") ||
            lower.contains(".sw.")
        return if (isSw) "SW" else "HW"
    }

    private val analyticsListener = object : AnalyticsListener {
        override fun onVideoDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long
        ) {
            activeVideoDecoderName = decoderName
            val hwSwTag = classifyVideoDecoderHwSwTag(decoderName)
            lastVideoUsedSwDecoder = (hwSwTag == "SW")
            val lower = decoderName.lowercase(Locale.ROOT)
            lastVideoUsedCpuFfmpegSurface = lower.contains("ffmpeg") ||
                lower.contains("dav1d") ||
                lower.contains("nextlib")
            _liveTelemetry.value = _liveTelemetry.value.copy(
                videoCodecName = "$decoderName ($hwSwTag)"
            )
            if (isSoftwareAv1Active() &&
                !pendingRestorePreviousSyncAfterReady &&
                pendingInitialKeyframeResumeMs == C.TIME_UNSET
            ) {
                _exoPlayerFlow.value?.setSeekParameters(preferredNonScrubSeekParameters())
            }
            refreshPlayerStatsSnapshotNow()
        }

        override fun onAudioDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long
        ) {
            activeAudioDecoderName = decoderName
            _liveTelemetry.value = _liveTelemetry.value.copy(
                audioCodecName = decoderName
            )
            refreshPlayerStatsSnapshotNow()
        }

        override fun onDroppedVideoFrames(
            eventTime: AnalyticsListener.EventTime,
            droppedFrames: Int,
            elapsedMs: Long
        ) {
            if (droppedFrames > 0) {
                totalDroppedVideoFrames += droppedFrames.toLong()
                _liveTelemetry.value = _liveTelemetry.value.copy(
                    droppedFrames = totalDroppedVideoFrames.toInt()
                )
                refreshPlayerStatsSnapshotNow()
            }
        }

        override fun onVideoDisabled(
            eventTime: AnalyticsListener.EventTime,
            decoderCounters: DecoderCounters
        ) {
            activeVideoDecoderName = null
            refreshPlayerStatsSnapshotNow()
        }

        override fun onAudioDisabled(
            eventTime: AnalyticsListener.EventTime,
            decoderCounters: DecoderCounters
        ) {
            activeAudioDecoderName = null
            refreshPlayerStatsSnapshotNow()
        }
    }

    private fun isScrubSuppressionActive(player: Player?): Boolean {
        return isUserScrubbing ||
            player?.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_SCRUBBING
    }

    private fun updateEffectivePlayingState(player: ExoPlayer?) {
        if (isScrubSuppressionActive(player)) {
            _isEffectivelyPlaying.value = playWhenReadyBeforeScrub
                ?: player?.let { !Util.shouldShowPlayButton(it) }
                ?: false
            return
        }
        if (player == null) {
            _isEffectivelyPlaying.value = false
            return
        }
        _isEffectivelyPlaying.value = !Util.shouldShowPlayButton(player)
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val player = _exoPlayerFlow.value
            if (isScrubSuppressionActive(player)) {
                stopPositionPolling()
                syncExternalAudioPlayState(play = false)
                if (!isPlaying) {
                    // Ignore temporary isPlaying == false flips caused by PLAYBACK_SUPPRESSION_REASON_SCRUBBING
                    val steadyPlaying = playWhenReadyBeforeScrub ?: (player?.playWhenReady == true)
                    _isPlaying.value = steadyPlaying
                    _isEffectivelyPlaying.value = steadyPlaying
                    return
                }
            }
            _isPlaying.value = isPlaying
            updateEffectivePlayingState(player)
            if (isPlaying) {
                startPositionPolling()
                syncExternalAudioPlayState(play = true)
            } else {
                stopPositionPolling()
                if (!isStoppingMediaForCloseOrSwap && warmLoadedVideoUri != null) {
                    saveCurrentProgressSnapshot()
                }
                syncExternalAudioPlayState(play = false)
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            val player = _exoPlayerFlow.value
            if (playWhenReady && !isUserScrubbing && player?.isScrubbingModeEnabled == true) {
                player.setScrubbingModeEnabled(false)
            }
            if (isScrubSuppressionActive(player)) {
                val steadyPlaying = playWhenReadyBeforeScrub ?: playWhenReady
                _isPlaying.value = steadyPlaying
                _isEffectivelyPlaying.value = steadyPlaying
                return
            }
            _playWhenReady.value = playWhenReady
            updateEffectivePlayingState(player)
        }

        override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
            val player = _exoPlayerFlow.value ?: return
            if (isUserScrubbing || playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_SCRUBBING) {
                val steadyPlaying = playWhenReadyBeforeScrub ?: player.playWhenReady
                _isPlaying.value = steadyPlaying
                _isEffectivelyPlaying.value = steadyPlaying
                return
            }
            _isPlaying.value = player.isPlaying
            _playWhenReady.value = player.playWhenReady
            updateEffectivePlayingState(player)
            if (player.isPlaying) {
                startPositionPolling()
                syncExternalAudioPlayState(play = true)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (isUserScrubbing) {
                // Suppress rapid READY<->BUFFERING StateFlow churn and STATE_ENDED auto-advance while scrubbing
                return
            }
            _playbackState.value = playbackState
            val player = _exoPlayerFlow.value ?: return
            updateEffectivePlayingState(player)
            if (playbackState == Player.STATE_READY) {
                clearPendingInitialKeyframeResume()
                if (pendingRestorePreviousSyncAfterReady) {
                    pendingRestorePreviousSyncAfterReady = false
                    player.setSeekParameters(preferredNonScrubSeekParameters())
                }
                val dur = player.duration
                if (dur != C.TIME_UNSET && dur > 0L) {
                    _durationMs.value = dur
                    maybeHealCurrentVideoMetadata(resolvedDurationMs = dur, resolvedFps = 0f)
                }
                val readyPosMs = player.currentPosition.coerceAtLeast(0L)
                if (dur != C.TIME_UNSET && dur > 5_000L && readyPosMs < dur - 15_000L) {
                    hasAttemptedNearEofRecovery = false
                }
                _currentPositionMs.value = readyPosMs
                val hasVideo = player.currentTracks.containsType(C.TRACK_TYPE_VIDEO)
                _hasVideoTrack.value = hasVideo
                if (hasVideo && !_hasRenderedFirstFrame.value) {
                    val vs = player.videoSize
                    if (vs.width > 0 && vs.height > 0) {
                        _videoWidth.value = vs.width
                        _videoHeight.value = vs.height
                    }
                    scheduleFirstFrameSurfaceWatchdog(player)
                }
                syncEqualizerProcessorState()
                verifyAndRecoverMissingAudioTrack(player)
                updateTelemetrySnapshot(player)
                extractChaptersFromTracks(player.currentTracks, _durationMs.value)
                refreshPlayerStatsSnapshotNow()
            } else if (playbackState == Player.STATE_ENDED) {
                val abStart = _abLoopStartMs.value
                val abEnd = _abLoopEndMs.value
                if (abStart != null && abEnd != null && abEnd > abStart) {
                    executeAbLoopJumpToStart(player, abStart, forcePlay = true)
                    return
                }
                handlePlaybackEnded()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            clearScrubbingStateAndTolerance(_exoPlayerFlow.value)
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
                if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION ||
                    reason == Player.DISCONTINUITY_REASON_SEEK
                ) {
                    val newPos = newPosition.positionMs.coerceAtLeast(0L)
                    if (!isUserScrubbing) {
                        _currentPositionMs.value = newPos
                        pushCurrentAssVideoTime(positionMsOverride = newPos, forceImmediate = true)
                    }
                    if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION && externalAudioActive) {
                        try {
                            externalAudioPlayer?.seekTo(newPos.toInt())
                        } catch (_: Exception) {
                        }
                    }
                }
            }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId > 0) {
                syncEqualizerProcessorState()
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                _videoWidth.value = videoSize.width
                _videoHeight.value = videoSize.height
                @Suppress("DEPRECATION")
                _videoUnappliedRotationDegrees.value = videoSize.unappliedRotationDegrees
                _pixelWidthHeightRatio.value = if (videoSize.pixelWidthHeightRatio > 0f) {
                    videoSize.pixelWidthHeightRatio
                } else {
                    1.0f
                }
            }
        }

        override fun onRenderedFirstFrame() {
            cancelFirstFrameSurfaceWatchdog()
            clearPendingInitialKeyframeResume()
            if (pendingRestorePreviousSyncAfterReady) {
                pendingRestorePreviousSyncAfterReady = false
                _exoPlayerFlow.value?.setSeekParameters(preferredNonScrubSeekParameters())
            }
            updateCurrentVideoHdrState(_exoPlayerFlow.value)
            fallbackRetryCount = 0
            hasAttemptedCodecReclamationRecovery = false
            val renderedPlayer = _exoPlayerFlow.value
            val renderedDurMs = maxOf(
                renderedPlayer?.duration?.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L,
                _durationMs.value.coerceAtLeast(0L)
            )
            val renderedPosMs = renderedPlayer?.currentPosition?.takeIf { it >= 0L } ?: _currentPositionMs.value
            if (renderedDurMs <= 5_000L || renderedPosMs < renderedDurMs - 15_000L) {
                hasAttemptedNearEofRecovery = false
            }
            clearPlaybackError()
            _hasRenderedFirstFrame.value = true
            _firstFrameRenderedSignal.value = _firstFrameRenderedSignal.value + 1L
        }

        override fun onTracksChanged(tracks: Tracks) {
            if (isUserScrubbing) return
            val player = _exoPlayerFlow.value
            val snapPosMs = pendingInitialKeyframeResumeMs
            if (player != null &&
                snapPosMs != C.TIME_UNSET &&
                pendingInitialKeyframeResumeLaunchId == currentLaunchId &&
                !_hasRenderedFirstFrame.value &&
                player.playbackState == Player.STATE_BUFFERING &&
                !tracks.isEmpty
            ) {
                clearPendingInitialKeyframeResume()
                player.setSeekParameters(SeekParameters.PREVIOUS_SYNC)
                player.seekTo(snapPosMs)
            }
            _hasVideoTrack.value = tracks.containsType(C.TRACK_TYPE_VIDEO)
            parseTracks(tracks)
            val activeVid = _currentVideo.value
            if (activeVid != null && !activeVid.isExternalIntent && currentExternalSubtitleUriString.isNullOrBlank()) {
                val detectedTrack = _subtitleTracks.value.firstOrNull { it.isSelected }
                    ?: _subtitleTracks.value.firstOrNull()
                val detectedTag = detectedTrack?.let { tr ->
                    OnyxSubtitleTagResolver.normalizeMimeToTag(tr.mimeType)
                        ?: OnyxSubtitleTagResolver.normalizeMimeToTag(tr.codecInfo)
                }
                if (detectedTag != null) {
                    val key = activeVid.uri.toString()
                    if (prefs.saveCachedEmbeddedSubtitleTag(key, detectedTag)) {
                        onEmbeddedSubtitleTagDetected?.invoke(key, detectedTag)
                    }
                }
            }
            refreshActiveAssTrackFlag(tracks)
            updateCurrentVideoHdrState(player)
            extractChaptersFromTracks(tracks, _durationMs.value)
            maybeRestoreSavedSubtitleTrack(tracks)
            maybeRestoreSavedAudioTrack(tracks)
            refreshPlayerStatsSnapshotNow()
        }

        override fun onCues(cueGroup: CueGroup) {
            if (isUserScrubbing) return
            if (_isActiveAssTrackRenderedByLibass.value && parsedExternalSubtitles.isEmpty()) {
                clearBitmapCueState()
                exoNativeCueText = null
                exoNativeCueMarkup = null
                _activeSubtitleText.value = null
                _activeSubtitleMarkup.value = null
                return
            }
            cachedRawExoCues = cueGroup.cues
            latestBitmapCustomization = prefs.subtitleCustomization
            recomputeActiveBitmapCuesFromCache()
            exoNativeCueText = OnyxAssSupport.formatSanitizedFallbackCuesText(cueGroup.cues)
            exoNativeCueMarkup = OnyxAssSupport.formatSanitizedFallbackCuesMarkup(cueGroup.cues)
            updateActiveSubtitleCue(_currentPositionMs.value)
        }

        override fun onPlayerError(error: PlaybackException) {
            val player = _exoPlayerFlow.value
            Log.e(
                "OnyxPlayer",
                "onPlayerError code=${error.errorCodeName} pos=${player?.currentPosition ?: -1L} buf=${player?.bufferedPosition ?: -1L} dur=${player?.duration ?: -1L} loop=${_loopMode.value}",
                error
            )
            clearScrubbingStateAndTolerance(player)
            val mappedError = mapPlaybackError(error)
            val current = _currentVideo.value
            if (current == null) {
                reportPlaybackError(mappedError)
                return
            }
            val livePos = player?.currentPosition?.takeIf { it > 0L } ?: 0L
            val currentPos = maxOf(livePos, _currentPositionMs.value).coerceAtLeast(0L)

            // Clean end-of-playback fallback if a benign tail IO_UNSPECIFIED / EOFException
            // ever bypasses the extractor tail-EOF guards. Never re-prepare at -00:01,
            // never cycle decoders, and never surface "Unable to Play Video".
            val knownDurMs = maxOf(
                player?.duration?.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L,
                _durationMs.value.coerceAtLeast(0L)
            )
            val bufferedPosMs = player?.bufferedPosition?.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
            val probePosMs = maxOf(currentPos, lastRequestedSeekTargetMs.coerceAtLeast(0L))
            val hasLoadedValidFile = knownDurMs > 5_000L && (_hasRenderedFirstFrame.value || currentPos > 1_000L)
            val isNearTail = bufferedPosMs >= knownDurMs - 15_000L || probePosMs >= knownDurMs - 10_000L
            if (!hasAttemptedNearEofRecovery &&
                hasLoadedValidFile &&
                isNearTail &&
                isBenignNearEofIoError(error)
            ) {
                hasAttemptedNearEofRecovery = true
                clearPlaybackError()
                when (_loopMode.value) {
                    LoopMode.LOOP_ONE -> {
                        if (player != null) {
                            _currentPositionMs.value = 0L
                            player.seekTo(0L)
                            player.playWhenReady = true
                            _playWhenReady.value = true
                            player.prepare()
                            updateEffectivePlayingState(player)
                        }
                    }
                    LoopMode.LOOP_FOLDER -> {
                        handlePlaybackEnded()
                    }
                    LoopMode.OFF -> {
                        handlePlaybackEnded()
                        if (!_isPlaying.value) {
                            player?.playWhenReady = false
                            _playWhenReady.value = false
                            if (player != null) {
                                updateEffectivePlayingState(player)
                            }
                        }
                    }
                }
                return
            }

            // Point 1D.3: If an adaptive MergingMediaSource throws onPlayerError, automatically fall back
            // to the backup muxed progressive MP4 or HLS manifest URL so playback starts smoothly.
            val currentQuality = activeStreamQuality
            if (currentQuality != null && fallbackStreamQualities.isNotEmpty()) {
                val nextFallback = fallbackStreamQualities.firstOrNull { candidate ->
                    candidate.streamUrl != currentQuality.streamUrl &&
                        (candidate.audioStreamUrl == null || candidate.isHlsManifest)
                } ?: fallbackStreamQualities.firstOrNull { candidate ->
                    candidate.streamUrl != currentQuality.streamUrl
                }
                if (nextFallback != null) {
                    fallbackStreamQualities = fallbackStreamQualities.filterNot { it.streamUrl == nextFallback.streamUrl }
                    activeStreamQuality = nextFallback
                    val updatedVideo = current.copy(uri = Uri.parse(nextFallback.streamUrl))
                    _currentVideo.value = updatedVideo
                    rebuildPlayerAndResume(updatedVideo, currentPos, true)
                    return
                }
            }

            // MediaStore content:// fallback for actively downloading (.pending- / .part / etc.) files:
            // If ContentResolver fails to open a pending row while Onyx has direct File read access,
            // fall back once to Uri.fromFile(file) and retry seamlessly.
            val isLocalProgressive = !isNetworkSource(current, activeStreamQuality)
            val isContentOpenFailure =
                error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NO_PERMISSION ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE
            if (isLocalProgressive &&
                current.uri.scheme.equals("content", ignoreCase = true) &&
                !hasAttemptedPendingFileUriFallback &&
                isContentOpenFailure
            ) {
                val fallbackFile = tryResolveReadableLocalFile(context, current.uri, current.path)
                if (fallbackFile != null &&
                    (isPendingOrIncompleteVideo(current) || isPendingOrIncompleteFileName(fallbackFile.name))
                ) {
                    hasAttemptedPendingFileUriFallback = true
                    val updatedVideo = current.copy(
                        uri = Uri.fromFile(fallbackFile),
                        path = fallbackFile.absolutePath,
                        displayName = if (current.displayName.isBlank() || current.displayName == "External Video") {
                            fallbackFile.name
                        } else {
                            current.displayName
                        }
                    )
                    _currentVideo.value = updatedVideo
                    if (extractionRetryStage == ExtractionRetryStage.DEFAULT) {
                        extractionRetryStage = ExtractionRetryStage.NO_CUES_MKV
                    }
                    clearPlaybackError()
                    rebuildPlayerAndResume(
                        video = updatedVideo,
                        positionMs = currentPos,
                        playWhenReady = _playWhenReady.value || _isPlaying.value
                    )
                    return
                }
            }

            // Layered extraction fallback for incomplete / unindexed local progressive files:
            // DEFAULT -> NO_CUES_MKV (FLAG_DISABLE_SEEK_FOR_CUES) -> FFMPEG_EXTRACTOR (NextLib) -> ERROR
            val isNoCuesTrigger =
                error.errorCode == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE ||
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED
            val isContainerOrRangeFailure =
                isNoCuesTrigger ||
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED

            if (isLocalProgressive && isContainerOrRangeFailure) {
                when (extractionRetryStage) {
                    ExtractionRetryStage.DEFAULT -> {
                        extractionRetryStage = if (isNoCuesTrigger) {
                            ExtractionRetryStage.NO_CUES_MKV
                        } else {
                            ExtractionRetryStage.FFMPEG_EXTRACTOR
                        }
                        clearPlaybackError()
                        rebuildPlayerAndResume(
                            video = current,
                            positionMs = currentPos,
                            playWhenReady = _playWhenReady.value || _isPlaying.value
                        )
                        return
                    }
                    ExtractionRetryStage.NO_CUES_MKV -> {
                        extractionRetryStage = ExtractionRetryStage.FFMPEG_EXTRACTOR
                        clearPlaybackError()
                        rebuildPlayerAndResume(
                            video = current,
                            positionMs = currentPos,
                            playWhenReady = _playWhenReady.value || _isPlaying.value
                        )
                        return
                    }
                    ExtractionRetryStage.FFMPEG_EXTRACTOR -> {
                        extractionRetryStage = ExtractionRetryStage.ERROR
                        reportPlaybackError(mappedError)
                        return
                    }
                    ExtractionRetryStage.ERROR -> {
                        reportPlaybackError(mappedError)
                        return
                    }
                }
            }

            // One-shot automatic runtime fallback for exotic legacy codecs (WMV/DivX/MPEG-2/Hi10P):
            // If HW / HW+ fails with a real video decoder error, rebuild this session ONCE with
            // forceSoftwareVideo = true (re-enabling FfmpegVideoRenderer + software MediaCodecs)
            // at the exact current position.
            if (!currentPlayerForceSoftwareVideo &&
                isVideoDecoderFailure(error) &&
                !hasAutoFallenBackToSoftwareVideo
            ) {
                hasAutoFallenBackToSoftwareVideo = true
                sessionAutoSwFallbackActive = true
                clearPlaybackError()
                _activeDecoder.value = DecoderMode.SW
                rebuildPlayerAndResume(
                    video = current,
                    positionMs = currentPos,
                    playWhenReady = _playWhenReady.value || _isPlaying.value,
                    forceFreshSurfaceView = true
                )
                showGlassToast("Switched to SW decoder for compatibility", isCritical = true)
                return
            }

            // Hardware MediaCodec reclamation recovery (e.g., returning from YouTube after OS reclaimed codec):
            // Perform ONE clean release-and-recreate of ExoPlayer at the exact last known position
            // preserving current hardware decoder mode before attempting decoder-mode fallback or surfacing error.
            if (isHardwareCodecReclamationError(error) && !hasAttemptedCodecReclamationRecovery) {
                hasAttemptedCodecReclamationRecovery = true
                clearPlaybackError()
                rebuildPlayerAndResume(current, currentPos, _playWhenReady.value || _isPlaying.value)
                return
            }

            val isNonDecoderStreamError =
                error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE ||
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED

            if (!isNonDecoderStreamError && fallbackRetryCount < 2 && !hasAutoFallenBackToSoftwareVideo) {
                fallbackRetryCount++
                val nextMode = when (_activeDecoder.value) {
                    DecoderMode.HW_PLUS -> DecoderMode.HW
                    DecoderMode.HW -> DecoderMode.SW
                    DecoderMode.SW -> DecoderMode.HW_PLUS
                }
                _activeDecoder.value = nextMode
                rebuildPlayerAndResume(
                    video = current,
                    positionMs = currentPos,
                    playWhenReady = _playWhenReady.value || _isPlaying.value,
                    forceFreshSurfaceView = true
                )
            } else {
                reportPlaybackError(mappedError)
            }
        }
    }

    private fun isVideoDecoderFailure(error: PlaybackException): Boolean {
        val isDecoderErrorCode = error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
            error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES
        if (!isDecoderErrorCode) return false
        val exoError = error as? ExoPlaybackException ?: return true
        if (exoError.type != ExoPlaybackException.TYPE_RENDERER) return false
        val mime = exoError.rendererFormat?.sampleMimeType?.lowercase(Locale.ROOT)
        if (mime != null) {
            return mime.startsWith("video/")
        }
        val rendererName = exoError.rendererName?.lowercase(Locale.ROOT) ?: return true
        return !rendererName.contains("audio") && !rendererName.contains("text")
    }

    private fun isHardwareCodecReclamationError(error: PlaybackException): Boolean {
        if (error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED
        ) {
            return true
        }
        var cause: Throwable? = error.cause
        var depth = 0
        while (cause != null && depth < 6) {
            if (cause is android.media.MediaCodec.CodecException) return true
            cause = cause.cause
            depth++
        }
        return false
    }

    init {
        if (eagerInitExoPlayer) {
            initializeExoPlayer(_activeDecoder.value, useNetworkLoadControl = false)
        }
    }

    private fun readHardwareMusicVolumeFraction(): Float {
        return try {
            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            (curVol.toFloat() / maxVol.toFloat()).coerceIn(0f, 1.0f)
        } catch (_: Exception) {
            0.75f
        }
    }

    private fun buildDefaultEqBands(loadSaved: Boolean = true): List<EqBand> {
        val defaultFreqs = listOf(60, 230, 910, 3600, 14000)
        val presetLevels = if (loadSaved) prefs.eqPreset.bandLevelsMb else EqPreset.FLAT.bandLevelsMb
        return defaultFreqs.mapIndexed { idx, freq ->
            val savedMb = if (loadSaved) {
                prefs.getSavedEqBandLevel(idx, presetLevels.getOrElse(idx) { 0 })
            } else {
                0
            }
            EqBand(
                index = idx,
                centerFreqHz = freq,
                minLevelMb = -1500,
                maxLevelMb = 1500,
                currentLevelMb = savedMb
            )
        }
    }

    /**
     * OnyxRenderersFactory — Strict Hardware-First Video + Full NextLib Audio:
     * - Keeps EXTENSION_RENDERER_MODE_ON (or EXTENSION_RENDERER_MODE_PREFER when forceSoftwareVideo == true)
     *   so NextLib's FfmpegAudioRenderer stays 100% active for AC-3 / DD 5.1 / E-AC-3 / DTS / TrueHD / FLAC.
     * - When !forceSoftwareVideo (normal HW / HW+ Auto mode):
     *   1) Removes NextLib's FfmpegVideoRenderer from buildVideoRenderers() so DefaultTrackSelector can
     *      NEVER silently hijack 4K 10-bit HEVC Main10 High Tier / Level 5.1-5.2 onto CPU FFmpeg.
     *   2) Uses a strict hardware-only MediaCodecSelector for modern video MIME types (HEVC, H.264,
     *      VP9, AV1, Dolby Vision) that returns ONLY !softwareOnly hardware decoders (with hardware
     *      HEVC fallback for Dolby Vision) and NEVER appends c2.android.* / OMX.google.* behind them.
     * - When forceSoftwareVideo == true (explicit SW mode or one-shot PlaybackException fallback for
     *   legacy WMV/DivX/MPEG-2/Hi10P): re-enables FfmpegVideoRenderer + software MediaCodecs.
     */
    private inner class OnyxRenderersFactory(
        context: Context,
        private val forceSoftwareVideo: Boolean,
        private val preferSwAudioOnly: Boolean
    ) : NextRenderersFactory(context) {

        init {
            val extMode = if (forceSoftwareVideo) {
                DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
            } else {
                DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
            }
            setExtensionRendererMode(extMode)
            setEnableDecoderFallback(true)
            // LOCKED INVARIANT (DO NOT MODIFY WITHOUT EXPLICIT USER APPROVAL)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                forceEnableMediaCodecAsynchronousQueueing()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                experimentalSetEnableMediaCodecBufferDecodeOnlyFlag(true)
            }
            setMediaCodecSelector(buildOnyxMediaCodecSelector(forceSoftwareVideo))
        }

        override fun buildVideoRenderers(
            context: Context,
            extensionRendererMode: Int,
            mediaCodecSelector: MediaCodecSelector,
            enableDecoderFallback: Boolean,
            eventHandler: Handler,
            eventListener: VideoRendererEventListener,
            allowedVideoJoiningTimeMs: Long,
            out: ArrayList<Renderer>
        ) {
            super.buildVideoRenderers(
                context,
                extensionRendererMode,
                mediaCodecSelector,
                enableDecoderFallback,
                eventHandler,
                eventListener,
                allowedVideoJoiningTimeMs,
                out
            )
            if (!forceSoftwareVideo) {
                val useNextLibAv1 = shouldUseNextLibAv1Renderer()
                if (!useNextLibAv1) {
                    out.removeAll { renderer ->
                        renderer.javaClass.name.contains("FfmpegVideoRenderer", ignoreCase = true)
                    }
                } else {
                    // Wrap FfmpegVideoRenderer strictly for AV1 (bundled libdav1d) so H.264/HEVC/VP9/DV
                    // can NEVER be hijacked onto CPU FFmpeg.
                    for (i in out.indices) {
                        val candidate = out[i]
                        if (candidate.javaClass.name.contains("FfmpegVideoRenderer", ignoreCase = true)) {
                            out[i] = Av1OnlyFfmpegVideoRenderer(candidate)
                        }
                    }
                }
            }
        }

        override fun buildAudioRenderers(
            context: Context,
            extensionRendererMode: Int,
            mediaCodecSelector: MediaCodecSelector,
            enableDecoderFallback: Boolean,
            audioSink: AudioSink,
            eventHandler: Handler,
            eventListener: AudioRendererEventListener,
            out: ArrayList<Renderer>
        ) {
            val effectiveAudioExtMode = if (preferSwAudioOnly) {
                DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
            } else {
                extensionRendererMode
            }
            super.buildAudioRenderers(
                context,
                effectiveAudioExtMode,
                mediaCodecSelector,
                enableDecoderFallback,
                audioSink,
                eventHandler,
                eventListener,
                out
            )
        }

        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioTrackPlaybackParams: Boolean
        ): AudioSink {
            val processor = MultichannelStereoDownmixProcessor().apply {
                outputChannelMode = prefs.globalSettings.audioOutputChannelMode
                stereoMode = _stereoMode.value
            }
            activeAudioProcessor = processor
            syncEqualizerProcessorState()
            return DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(arrayOf(processor, equalizerProcessor))
                .build()
        }

        override fun buildTextRenderers(
            context: Context,
            output: TextOutput,
            outputLooper: Looper,
            extensionRendererMode: Int,
            out: ArrayList<Renderer>
        ) {
            super.buildTextRenderers(context, output, outputLooper, extensionRendererMode, out)
            val decoderFactory = activeAssHandler?.let { handler ->
                buildOnyxSubtitleDecoderFactory(
                    assHandler = handler,
                    assParserFactory = activeAssSubtitleParserFactory
                )
            } ?: SubtitleDecoderFactory.DEFAULT
            val legacyTextRenderer = TextRenderer(output, outputLooper, decoderFactory).apply {
                experimentalSetLegacyDecodingEnabled(true)
            }
            var replaced = false
            for (i in out.indices) {
                if (out[i] is NextTextRenderer) {
                    out[i] = NextTextRenderer(output, outputLooper, decoderFactory, legacyTextRenderer)
                    replaced = true
                    break
                }
            }
            if (!replaced) {
                out.add(legacyTextRenderer)
            }
        }

        override fun buildMiscellaneousRenderers(
            context: Context,
            eventHandler: Handler,
            extensionRendererMode: Int,
            out: ArrayList<Renderer>
        ) {
            super.buildMiscellaneousRenderers(context, eventHandler, extensionRendererMode, out)
            val assHandler = activeAssHandler ?: return
            out.add(
                OnyxAssRenderer(
                    assHandler = assHandler,
                    shouldRenderAss = { shouldRenderAssNow() },
                    getSyncOffsetMs = { _subtitleSyncOffsetMs.value },
                    getSpeedMultiplier = { _subtitleSpeedMultiplier.value }
                )
            )
        }
    }

    /**
     * Restricts NextLib's FfmpegVideoRenderer (bundled libdav1d in 0.19.0) strictly to AV1
     * when a device has neither hardware AV1 nor a system c2.android.av1-dav1d.decoder.
     * Every other video MIME type (H.264, HEVC, VP9, Dolby Vision, etc.) reports unsupported.
     */
    private class Av1OnlyFfmpegVideoRenderer(
        delegate: Renderer
    ) : ForwardingRenderer(delegate) {
        private val delegateCaps = delegate.capabilities
        private val av1OnlyCaps = object : RendererCapabilities {
            override fun getName(): String = delegateCaps.name
            override fun getTrackType(): Int = delegateCaps.trackType
            override fun supportsFormat(format: Format): Int {
                return if (format.sampleMimeType == MimeTypes.VIDEO_AV1) {
                    delegateCaps.supportsFormat(format)
                } else {
                    RendererCapabilities.create(C.FORMAT_UNSUPPORTED_SUBTYPE)
                }
            }
            override fun supportsMixedMimeTypeAdaptation(): Int =
                delegateCaps.supportsMixedMimeTypeAdaptation()
            override fun setListener(listener: RendererCapabilities.Listener) =
                delegateCaps.setListener(listener)
            override fun clearListener() = delegateCaps.clearListener()
        }

        override fun getCapabilities(): RendererCapabilities = av1OnlyCaps
    }

    private fun isSoftwareVideoCodecName(name: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        return lower.startsWith("c2.android.") ||
            lower.startsWith("omx.google.") ||
            lower.contains(".sw.")
    }

    private fun filterHardwareVideoDecoders(
        decoders: List<androidx.media3.exoplayer.mediacodec.MediaCodecInfo>
    ): List<androidx.media3.exoplayer.mediacodec.MediaCodecInfo> {
        val nonSw = decoders.filter { !it.softwareOnly }
        val vendorHw = nonSw.filter { !isSoftwareVideoCodecName(it.name) }
        val chosen = if (vendorHw.isNotEmpty()) vendorHw else nonSw
        return chosen.sortedBy { info ->
            if (info.hardwareAccelerated) 0 else 1
        }
    }

    private fun prioritizeDav1dDecoders(
        decoders: List<androidx.media3.exoplayer.mediacodec.MediaCodecInfo>
    ): List<androidx.media3.exoplayer.mediacodec.MediaCodecInfo> {
        return decoders.sortedBy { info ->
            when {
                !info.softwareOnly && !isSoftwareVideoCodecName(info.name) -> 0 // Hardware AV1
                info.name.contains("dav1d", ignoreCase = true) -> 1             // System dav1d
                else -> 2                                                       // libgav1 / other SW
            }
        }
    }

    private data class Av1DeviceCapabilities(
        val hasHardwareAv1: Boolean,
        val hasSystemDav1d: Boolean,
        val nextLibSupportsAv1: Boolean
    ) {
        val useNextLibAv1: Boolean
            get() = !hasHardwareAv1 && !hasSystemDav1d && nextLibSupportsAv1
    }

    @Volatile
    private var cachedAv1Capabilities: Av1DeviceCapabilities? = null

    private fun getAv1DeviceCapabilities(): Av1DeviceCapabilities {
        cachedAv1Capabilities?.let { return it }
        val av1Decoders = runCatching {
            MediaCodecSelector.DEFAULT.getDecoderInfos(MimeTypes.VIDEO_AV1, false, false)
        }.getOrDefault(emptyList())
        val hasHw = filterHardwareVideoDecoders(av1Decoders).isNotEmpty()
        val hasSysDav1d = av1Decoders.any { it.name.contains("dav1d", ignoreCase = true) }
        val nextLibAv1 = if (!hasHw && !hasSysDav1d) {
            runCatching { FfmpegLibrary.supportsFormat(MimeTypes.VIDEO_AV1) }.getOrDefault(false)
        } else {
            false
        }
        return Av1DeviceCapabilities(hasHw, hasSysDav1d, nextLibAv1).also {
            cachedAv1Capabilities = it
        }
    }

    private fun shouldUseNextLibAv1Renderer(): Boolean = getAv1DeviceCapabilities().useNextLibAv1

    private fun isSoftwareAv1Active(): Boolean {
        val player = _exoPlayerFlow.value ?: return false
        val mime = try {
            player.videoFormat?.sampleMimeType
        } catch (_: Throwable) {
            null
        } ?: return false
        if (mime != MimeTypes.VIDEO_AV1) return false
        if (lastVideoUsedSwDecoder || lastVideoUsedCpuFfmpegSurface) return true
        val decName = activeVideoDecoderName
        if (decName.isNullOrBlank()) {
            return currentPlayerForceSoftwareVideo || !getAv1DeviceCapabilities().hasHardwareAv1
        }
        return classifyVideoDecoderHwSwTag(decName) == "SW"
    }

    private fun buildOnyxMediaCodecSelector(forceSoftwareVideo: Boolean): MediaCodecSelector {
        val strictHardwareVideoMimes = setOf(
            MimeTypes.VIDEO_H265,
            MimeTypes.VIDEO_H264,
            MimeTypes.VIDEO_VP9,
            MimeTypes.VIDEO_AV1,
            MimeTypes.VIDEO_DOLBY_VISION
        )

        return MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            val allDecoders = MediaCodecSelector.DEFAULT.getDecoderInfos(
                mimeType,
                requiresSecureDecoder,
                requiresTunnelingDecoder
            )
            // Leave audio MIME types completely untouched so Media3 + NextLib FfmpegAudioRenderer
            // keep full hardware & FFmpeg audio compatibility.
            if (forceSoftwareVideo || mimeType.startsWith("audio/")) {
                if (mimeType == MimeTypes.VIDEO_AV1) {
                    prioritizeDav1dDecoders(allDecoders)
                } else {
                    allDecoders
                }
            } else if (mimeType in strictHardwareVideoMimes) {
                val hwDecoders = filterHardwareVideoDecoders(allDecoders)
                if (mimeType == MimeTypes.VIDEO_DOLBY_VISION) {
                    val hevcHwDecoders = filterHardwareVideoDecoders(
                        MediaCodecSelector.DEFAULT.getDecoderInfos(
                            MimeTypes.VIDEO_H265,
                            requiresSecureDecoder,
                            requiresTunnelingDecoder
                        )
                    )
                    if (hwDecoders.isEmpty()) {
                        // Device lacks a hardware DV decoder: play smoothly via hardware HDR10 HEVC
                        hevcHwDecoders.ifEmpty { allDecoders }
                    } else {
                        // Hardware DV decoders first, followed ONLY by hardware 10-bit HEVC fallback
                        // (zero softwareOnly / c2.android.* decoders ever appended).
                        val seen = HashSet<String>(hwDecoders.size + hevcHwDecoders.size)
                        buildList {
                            for (info in hwDecoders) if (seen.add(info.name)) add(info)
                            for (info in hevcHwDecoders) if (seen.add(info.name)) add(info)
                        }
                    }
                } else if (hwDecoders.isNotEmpty()) {
                    // CRITICAL: Return ONLY hardware decoders so MediaCodecVideoRenderer never skips
                    // the hardware chip on Level 5.2 / High Tier tags to pick c2.android.hevc.decoder.
                    hwDecoders
                } else if (mimeType == MimeTypes.VIDEO_AV1) {
                    // No hardware AV1 decoder on device:
                    // 1) System c2.android.av1-dav1d.decoder strictly ahead of libgav1
                    // 2) NextLib bundled libdav1d (Av1OnlyFfmpegVideoRenderer) if no system dav1d exists
                    // 3) Safe fallback to libgav1 (c2.android.av1.decoder)
                    val sorted = prioritizeDav1dDecoders(allDecoders)
                    val hasSystemDav1d = sorted.any { it.name.contains("dav1d", ignoreCase = true) }
                    if (!hasSystemDav1d && !requiresSecureDecoder && shouldUseNextLibAv1Renderer()) {
                        emptyList()
                    } else {
                        sorted
                    }
                } else {
                    allDecoders
                }
            } else {
                allDecoders
            }
        }
    }

    private fun buildRenderersFactory(forceSoftwareVideo: Boolean): DefaultRenderersFactory {
        return OnyxRenderersFactory(
            context = context,
            forceSoftwareVideo = forceSoftwareVideo,
            preferSwAudioOnly = _swAudioPreferred.value
        )
    }

    private fun buildExtractorsFactory(disableMkvCuesSeek: Boolean = false): ExtractorsFactory {
        val mkvFlags = MatroskaExtractor.FLAG_EMIT_RAW_SUBTITLE_DATA or
            (if (disableMkvCuesSeek) MatroskaExtractor.FLAG_DISABLE_SEEK_FOR_CUES else 0)
        @Suppress("DEPRECATION")
        val baseFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(false)
            .setMp4ExtractorFlags(Mp4Extractor.FLAG_WORKAROUND_IGNORE_EDIT_LISTS)
            .setTsExtractorFlags(
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS
            )
            .setTsExtractorTimestampSearchBytes(1500 * TsExtractor.TS_PACKET_SIZE)
            .setMatroskaExtractorFlags(mkvFlags)
            .experimentalSetTextTrackTranscodingEnabled(false)
        val assHandler = activeAssHandler
        val assParserFactory = activeAssSubtitleParserFactory
        val resolvedDelegate: ExtractorsFactory = if (assHandler != null && assParserFactory != null) {
            OnyxAssExtractorsFactory(
                delegate = baseFactory,
                assSubtitleParserFactory = assParserFactory,
                assHandler = assHandler,
                matroskaFlags = mkvFlags,
                isScrubbingActive = { isUserScrubbing }
            )
        } else {
            baseFactory
        }
        val fmp4AwareDelegate = SeekableFmp4ExtractorsFactory(
            context = context,
            delegate = resolvedDelegate,
            onFmp4MetadataResolved = { uri, resolvedDurMs, resolvedFps ->
                scope.launch {
                    val active = _currentVideo.value ?: return@launch
                    if (active.uri != uri && resolveFastLocalPlaybackUri(active) != uri) {
                        return@launch
                    }
                    if (resolvedFps in 1f..240f) {
                        probedContainerFps = resolvedFps
                        _liveTelemetry.value = _liveTelemetry.value.copy(fps = resolvedFps)
                    }
                    if (resolvedDurMs > 0L && resolvedDurMs > _durationMs.value) {
                        _durationMs.value = resolvedDurMs
                    }
                    maybeHealCurrentVideoMetadata(resolvedDurMs, resolvedFps)
                }
            }
        )
        return SeekableMkvExtractorsFactory(
            context = context,
            delegate = fmp4AwareDelegate,
            onPartialMkvSeekMapChanged = { handle ->
                handlePartialMkvSeekMapChanged(handle)
            }
        )
    }

    private fun buildLocalDataSourceFactory(): DataSource.Factory {
        val httpDataSourceFactory = buildHardenedHttpDataSourceFactory(activeHttpRequestHeaders)
        val baseDataSourceFactory = DefaultDataSource.Factory(context, httpDataSourceFactory)
        val bufferedFactory = BufferedLocalDataSource.Factory(baseDataSourceFactory)
        return OnyxVaultDataSource.Factory(bufferedFactory) { uri ->
            com.example.data.OnyxVaultHeaderLock.resolveHeaderLockedVaultId(uri, prefs)
        }
    }

    private fun isPendingOrIncompleteVideo(video: VideoItem?): Boolean {
        if (video == null) return false
        return isPendingOrIncompleteDownload(
            uri = video.uri,
            displayName = video.displayName,
            path = video.path
        )
    }

    private fun initialExtractionRetryStageFor(
        video: VideoItem?,
        streamQuality: StreamQualityOption?
    ): ExtractionRetryStage {
        if (video == null) return ExtractionRetryStage.DEFAULT
        if (isNetworkSource(video, streamQuality)) return ExtractionRetryStage.DEFAULT
        return if (isPendingOrIncompleteVideo(video)) {
            ExtractionRetryStage.NO_CUES_MKV
        } else {
            ExtractionRetryStage.DEFAULT
        }
    }

    private fun resolveEffectiveLocalMimeType(
        video: VideoItem,
        detectedMimeType: String?
    ): String? {
        if (!detectedMimeType.isNullOrBlank()) return detectedMimeType
        if (!isPendingOrIncompleteVideo(video)) return null
        return resolveEffectiveVideoMimeType(
            uri = video.uri,
            displayName = video.displayName,
            path = video.path,
            rawMimeType = video.mimeType
        )
    }

    private fun applyPartialMkvProgressState(state: PartialMkvProgressState?) {
        if (state != null && state.isPartialFile && state.maxDownloadedTimeMs > 0L) {
            _partialDownloadedTimeMs.value = state.maxDownloadedTimeMs
            _partialSafeMaxSeekMs.value = state.safeMaxSeekTimeMs.coerceAtLeast(0L)
        } else {
            _partialDownloadedTimeMs.value = null
            _partialSafeMaxSeekMs.value = null
        }
    }

    private fun handlePartialMkvSeekMapChanged(handle: PartialMkvSeekMapHandle?) {
        activePartialMkvHandle = handle
        val snapshot = handle?.currentProgressState()
        applyPartialMkvProgressState(snapshot)
        scope.launch {
            partialMkvPollerJob?.cancel()
            partialMkvPollerJob = null
            if (handle == null) return@launch
            partialMkvPollerJob = scope.launch(Dispatchers.IO) {
                while (isActive && activePartialMkvHandle === handle) {
                    val refreshed = runCatching { handle.refreshOnIo() }.getOrNull()
                    if (activePartialMkvHandle !== handle) break
                    applyPartialMkvProgressState(refreshed)
                    if (refreshed != null && !refreshed.isPartialFile) {
                        // Download completed 100%; stop background polling cleanly
                        break
                    }
                    delay(2_000L)
                }
            }
        }
    }

    private fun clearPartialMkvTrackingState() {
        partialMkvPollerJob?.cancel()
        partialMkvPollerJob = null
        val prev = activePartialMkvHandle
        activePartialMkvHandle = null
        runCatching { prev?.close() }
        _partialDownloadedTimeMs.value = null
        _partialSafeMaxSeekMs.value = null
    }

    private fun isNetworkSource(
        video: VideoItem?,
        streamQuality: StreamQualityOption? = activeStreamQuality
    ): Boolean {
        if (streamQuality != null) return true
        if (video == null) return false
        if (video.isSampleStream) return true
        val uriStr = video.uri.toString()
        return uriStr.startsWith("http://", ignoreCase = true) ||
            uriStr.startsWith("https://", ignoreCase = true) ||
            uriStr.startsWith("rtsp://", ignoreCase = true)
    }

    private fun buildLoadControl(useNetworkLoadControl: Boolean): DefaultLoadControl {
        return if (useNetworkLoadControl) {
            buildNetworkLoadControl(context)
        } else {
            buildFastLocalLoadControl(context)
        }
    }

    private fun initializeExoPlayer(
        mode: DecoderMode,
        useNetworkLoadControl: Boolean = false
    ) {
        releasePlayerInternal()
        currentPlayerUsesNetworkLoadControl = useNetworkLoadControl
        val forceSoftwareVideo = (mode == DecoderMode.SW) || hasAutoFallenBackToSoftwareVideo
        currentPlayerForceSoftwareVideo = forceSoftwareVideo
        nativeAssStylingEnabled = prefs.subtitleCustomization.nativeAssStylingEnabled
        currentPlayerNativeAssEnabled = nativeAssStylingEnabled

        val assHandler = if (nativeAssStylingEnabled) {
            AssHandler(AssRenderType.OVERLAY_CANVAS)
        } else {
            null
        }
        val assParserFactory = assHandler?.let { AssSubtitleParserFactory(it) }
        activeAssHandler = assHandler
        activeAssSubtitleParserFactory = assParserFactory
        _assHandlerFlow.value = assHandler
        _isActiveAssTrackRenderedByLibass.value = false

        val renderersFactory = buildRenderersFactory(forceSoftwareVideo = forceSoftwareVideo)
        val initialGlobalSettings = prefs.globalSettings
        val initialAudioLangs = OnyxMediaLanguages.resolveMedia3LanguageTags(initialGlobalSettings.preferredAudioLanguage)
        val initialSubLangs = OnyxMediaLanguages.resolveMedia3LanguageTags(initialGlobalSettings.preferredSubtitleLanguage)
        val trackSelector = DefaultTrackSelector(context).apply {
            val paramsBuilder = buildUponParameters()
                .setExceedRendererCapabilitiesIfNecessary(true)
                .setExceedAudioConstraintsIfNecessary(true)
                .setExceedVideoConstraintsIfNecessary(true)
                .setMaxAudioChannelCount(Int.MAX_VALUE)
            if (initialAudioLangs.isNotEmpty()) {
                paramsBuilder.setPreferredAudioLanguages(*initialAudioLangs)
            } else {
                paramsBuilder.setPreferredAudioLanguages()
            }
            if (initialSubLangs.isNotEmpty()) {
                paramsBuilder.setPreferredTextLanguages(*initialSubLangs)
            } else {
                paramsBuilder.setPreferredTextLanguages()
            }
            setParameters(paramsBuilder)
        }
        val loadControl = buildLoadControl(useNetworkLoadControl)
        val extractorsFactory = buildExtractorsFactory()
        val dataSourceFactory = buildLocalDataSourceFactory()
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory).apply {
            experimentalParseSubtitlesDuringExtraction(false)
            if (assParserFactory != null) {
                setSubtitleParserFactory(assParserFactory)
            }
        }

        val frameRateStrategy = C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS

        val player = ExoPlayer.Builder(context)
            .setRenderersFactory(renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(mediaSourceFactory)
            .setVideoChangeFrameRateStrategy(frameRateStrategy)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                prefs.globalSettings.pauseOnAudioFocusLoss
            )
            .setHandleAudioBecomingNoisy(prefs.globalSettings.autoPauseOnHeadphoneDisconnect)
            .setSeekParameters(SeekParameters.PREVIOUS_SYNC)
            .build()

        lastAppliedScrubbingParams = null
        lastAppliedScrubbingPlayer = null
        applyScrubbingModeParametersIfChanged(player, activeScrubbingToleranceFraction)

        player.videoChangeFrameRateStrategy = C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS

        // Spec 4: Gapless, Zero-Jitter Video Looping (Repeat Mode)
        player.pauseAtEndOfMediaItems = false
        player.repeatMode = if (_loopMode.value == LoopMode.LOOP_ONE) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }

        assHandler?.init(player)
        player.addListener(playerListener)
        player.addAnalyticsListener(analyticsListener)
        player.setVideoFrameMetadataListener(videoFrameMetadataListener)
        applyNativeSubtitleTimingToPlayer(player)
        lastAppliedPauseOnAudioFocusLoss = initialGlobalSettings.pauseOnAudioFocusLoss
        lastAppliedPreferredAudioLang = initialGlobalSettings.preferredAudioLanguage
        lastAppliedPreferredSubtitleLang = initialGlobalSettings.preferredSubtitleLanguage
        _exoPlayerFlow.value = player
        OnyxMediaSessionBridge.updateActivePlayer(owner = this, player = player)
        OnyxFloatingPopupManager.reattachPlayerIfShowing(player)
    }

    private fun isVaultVideo(video: VideoItem): Boolean {
        val uriStr = video.uri.toString()
        val path = video.path
        val locked = prefs.lockedVaultUris
        return com.example.data.OnyxVaultHeaderLock.isVaultPath(uriStr) ||
            com.example.data.OnyxVaultHeaderLock.isVaultPath(path) ||
            uriStr in locked ||
            (path.isNotBlank() && path in locked)
    }

    private fun resolveFastLocalPlaybackUri(video: VideoItem): Uri {
        if (isVaultVideo(video)) return video.uri
        if (!video.uri.scheme.equals("content", ignoreCase = true)) return video.uri
        val rawPath = video.path
        if (rawPath.isBlank()) return video.uri
        return runCatching {
            val file = File(rawPath)
            if (file.exists() && file.isFile && file.canRead()) {
                Uri.fromFile(file)
            } else {
                video.uri
            }
        }.getOrDefault(video.uri)
    }

    private fun stripVideoFileExtension(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "Onyx Video"
        val stripped = trimmed.replace(
            Regex("\\.(mp4|mkv|webm|avi|mov|m4v|ts|m2ts|3gp|flv|wmv|mpg|mpeg|m3u8|mpd)$", RegexOption.IGNORE_CASE),
            ""
        ).trim()
        return stripped.ifEmpty { trimmed }
    }

    private fun buildMediaMetadataForVideo(video: VideoItem): MediaMetadata {
        if (isVaultVideo(video)) {
            return MediaMetadata.Builder()
                .setTitle("Private Video")
                .setDisplayTitle("Private Video")
                .setArtworkUri(null)
                .setArtworkData(null, null)
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .build()
        }
        val cleanTitle = stripVideoFileExtension(video.title.ifBlank { video.displayName })
        return MediaMetadata.Builder()
            .setTitle(cleanTitle)
            .setDisplayTitle(cleanTitle)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .build()
    }

    private fun setScopedPlaylistQueue(rawQueue: List<VideoItem>, currentVideo: VideoItem?) {
        val targetVideo = currentVideo ?: _currentVideo.value
        val sanitizedQueue = isolateScopedQueue(
            rawQueue = rawQueue,
            targetVideo = targetVideo,
            isVaultItem = ::isVaultVideo
        )
        _playlistQueue.value = sanitizedQueue
        val keys = sanitizedQueue.map { it.uri.toString() }
        val activeIdx = targetVideo?.let { vid -> sanitizedQueue.indexOfFirst { it.uri == vid.uri } } ?: -1
        shuffleTracker.syncQueue(keys, activeIdx)
    }

    fun clearPlaylistQueue() {
        _playlistQueue.value = emptyList()
        shuffleTracker.syncQueue(emptyList(), -1)
    }

    private fun hasQueueNext(): Boolean {
        val queue = _playlistQueue.value
        if (queue.size <= 1) return false
        if (_isShuffleEnabled.value || _loopMode.value == LoopMode.LOOP_FOLDER) return true
        val currentIdx = queue.indexOfFirst { it.uri == _currentVideo.value?.uri }
        return currentIdx >= 0 && currentIdx < queue.lastIndex
    }

    private fun hasQueuePrevious(): Boolean {
        val queue = _playlistQueue.value
        if (queue.isEmpty()) return false
        if (_currentPositionMs.value > 4_000L) return true
        val currentIdx = queue.indexOfFirst { it.uri == _currentVideo.value?.uri }
        if (_isShuffleEnabled.value && queue.size > 1) {
            val keys = queue.map { it.uri.toString() }
            if (shuffleTracker.hasHistory(keys, currentIdx)) return true
        }
        return currentIdx > 0
    }

    private fun syncMediaSessionForVideo(video: VideoItem, connectService: Boolean) {
        val vault = isVaultVideo(video)
        OnyxMediaSessionBridge.setPlaybackContext(
            owner = this,
            isVaultVideo = vault,
            isExternalSession = video.isExternalIntent,
            onSkipNext = { playNext() },
            onSkipPrevious = { playPrevious() },
            hasNext = { hasQueueNext() },
            hasPrevious = { hasQueuePrevious() }
        )
        val player = _exoPlayerFlow.value
        if (player != null) {
            OnyxMediaSessionBridge.updateActivePlayer(owner = this, player = player)
        }
        val shouldUseService = !vault && connectService &&
            (OnyxMediaSessionBridge.shouldKeepSessionAliveInForeground() ||
                OnyxMediaSessionBridge.isSessionAllowedNow())
        if (shouldUseService) {
            OnyxMediaSessionBridge.ensureServiceConnected(context)
        } else {
            if (vault) {
                OnyxMediaSessionBridge.stopSessionService(
                    context = context,
                    owner = this,
                    clearActivePlayer = false,
                    keepForegroundSession = false
                )
            }
            if (player != null) {
                OnyxMediaSessionBridge.ensureForegroundSession(
                    context = context,
                    owner = this,
                    player = player
                )
            }
        }
    }

    /**
     * Called by OnyxPlayerCoordinator when another Activity (e.g. ExternalPlayerActivity) takes
     * hardware MediaCodec ownership. Saves progress and releases ExoPlayer cleanly while preserving
     * currentVideo/playlistQueue so returning to MainActivity in Recents gracefully re-prepares.
     */
    fun releaseForCoordinatorHandoff() {
        saveCurrentProgressSnapshot()
        OnyxMediaSessionBridge.stopSessionService(context, owner = this, clearActivePlayer = true)
        releasePlayerInternal()
    }

    private fun resolvePublicFolderSpeedKey(video: VideoItem): String? {
        if (video.isExternalIntent || video.isSampleStream || isVaultVideo(video)) return null
        val uriStr = video.uri.toString()
        if (isHttpStreamUrl(uriStr)) return null
        val bucket = video.bucketId.trim()
        if (bucket.isEmpty()) return null
        if (bucket == "network_stream_transient" ||
            bucket == "external_intent_isolated" ||
            bucket == "restored_session"
        ) {
            return null
        }
        return bucket
    }

    private fun resolveTargetPlaybackSpeed(video: VideoItem, rem: RememberStateConfig): Float {
        return when {
            rem.playbackSpeedPerVideo -> {
                prefs.getVideoPlaybackSpeed(video.uri.toString()) ?: 1.0f
            }
            rem.playbackSpeedPerFolder -> {
                val folderKey = resolvePublicFolderSpeedKey(video)
                if (folderKey != null) {
                    prefs.getFolderPlaybackSpeed(folderKey) ?: 1.0f
                } else {
                    1.0f
                }
            }
            rem.playbackSpeedAllVideos -> prefs.globalPlaybackSpeed.coerceIn(0.1f, 5.0f)
            else -> 1.0f
        }
    }

    private fun applyRememberedStatesBeforePlayback(
        video: VideoItem,
        isNewPlayerSession: Boolean
    ) {
        val rem = prefs.globalSettings.rememberState
        val videoUriStr = video.uri.toString()

        // 1. Loop Mode
        if (rem.loopMode) {
            _loopMode.value = prefs.savedLoopMode
        } else if (isNewPlayerSession) {
            _loopMode.value = LoopMode.OFF
        }

        // 2. Playback Speed (All Videos / Per Folder / Per Video -> else 1.0x)
        val targetSpeed = resolveTargetPlaybackSpeed(video, rem)
        baseUserPlaybackSpeed = targetSpeed
        isSpeedHoldActive = false
        _playbackSpeed.value = targetSpeed

        // 3. Aspect Ratio
        _aspectRatioMode.value = if (rem.aspectRatio) {
            prefs.getOrientationAspectRatio(lastKnownIsLandscape)
        } else {
            AspectRatioMode.FIT
        }

        // 6. Shuffle
        val prevShuffle = _isShuffleEnabled.value
        if (rem.shuffle) {
            _isShuffleEnabled.value = prefs.savedShuffleEnabled
        } else if (isNewPlayerSession) {
            _isShuffleEnabled.value = false
        }
        if (_isShuffleEnabled.value != prevShuffle) {
            val queue = _playlistQueue.value
            val currentIdx = queue.indexOfFirst { it.uri == video.uri }
            shuffleTracker.onShuffleToggled(
                enabled = _isShuffleEnabled.value,
                queueKeys = queue.map { it.uri.toString() },
                currentIdx = currentIdx
            )
        }

        // 7. Mute
        if (rem.mute) {
            _isMuted.value = prefs.savedMuteEnabled
        } else if (isNewPlayerSession) {
            _isMuted.value = false
        }

        // 9. A-B Repeat: restore saved per-video A-B points when ON; clear when OFF
        clearAbRepeat(showToast = false, persistClear = false)
        if (rem.abRepeat && !video.isExternalIntent) {
            val savedA = prefs.getVideoAbPointA(videoUriStr)
            val savedB = prefs.getVideoAbPointB(videoUriStr)
            if (savedA != null && savedA >= 0L) {
                val maxDur = video.durationMs
                val validA = if (maxDur > 0L) savedA.coerceIn(0L, maxDur) else savedA
                val validB = savedB?.takeIf { b ->
                    b > validA && (maxDur <= 0L || b <= maxDur + 1_000L)
                }
                _abLoopStartMs.value = validA
                _abLoopEndMs.value = validB
                ensureAbLoopPollerState()
            }
        }

        // 10. Equalizer
        if (rem.equalizer) {
            _eqEnabled.value = prefs.eqEnabled
            _eqPreset.value = prefs.eqPreset
            _bassBoostStrength.value = prefs.bassBoostStrength
            _eqBands.value = buildDefaultEqBands(loadSaved = true)
            syncEqualizerProcessorState()
        } else if (isNewPlayerSession) {
            _eqEnabled.value = false
            _eqPreset.value = EqPreset.FLAT
            _bassBoostStrength.value = 0
            _eqBands.value = buildDefaultEqBands(loadSaved = false)
            syncEqualizerProcessorState()
        }
    }

    fun applyRememberStateConfig(config: RememberStateConfig) {
        val current = _currentVideo.value
        if (config.loopMode) {
            prefs.savedLoopMode = _loopMode.value
        }
        if (config.shuffle) {
            prefs.savedShuffleEnabled = _isShuffleEnabled.value
        }
        if (config.mute) {
            prefs.savedMuteEnabled = _isMuted.value
        }
        if (config.playbackSpeedPerVideo && current != null) {
            prefs.setVideoPlaybackSpeed(current.uri.toString(), baseUserPlaybackSpeed)
        } else if (config.playbackSpeedPerFolder && current != null) {
            resolvePublicFolderSpeedKey(current)?.let { folderKey ->
                prefs.setFolderPlaybackSpeed(folderKey, baseUserPlaybackSpeed)
            }
        } else if (config.playbackSpeedAllVideos) {
            prefs.globalPlaybackSpeed = baseUserPlaybackSpeed
        }
        if (config.aspectRatio) {
            prefs.setOrientationAspectRatio(lastKnownIsLandscape, _aspectRatioMode.value)
        }
        if (config.equalizer) {
            prefs.eqEnabled = _eqEnabled.value
            prefs.eqPreset = _eqPreset.value
            prefs.bassBoostStrength = _bassBoostStrength.value
            _eqBands.value.forEach { band ->
                prefs.setSavedEqBandLevel(band.index, band.currentLevelMb)
            }
        }
        if (config.abRepeat && current != null && !current.isExternalIntent) {
            prefs.saveVideoAbPoints(current.uri.toString(), _abLoopStartMs.value, _abLoopEndMs.value)
        }
        if (config.audioTrack && current != null) {
            activeSessionAudioPref?.let { manualPref ->
                prefs.saveVideoAudioPreference(current.uri.toString(), manualPref)
            }
        }
    }

    fun updateScopedQueueIfNeeded(scopedQueue: List<VideoItem>) {
        if (scopedQueue.isEmpty()) return
        val currentVid = _currentVideo.value ?: return
        if (scopedQueue.any { it.uri == currentVid.uri }) {
            setScopedPlaylistQueue(scopedQueue, currentVid)
        }
    }

    /**
     * Explicitly bypasses and releases ANY existing WarmStandby / Recents ExoPlayer & hardware MediaCodec
     * handle so external ACTION_VIEW launches never inherit a stale Surface or codec state.
     */
    fun releaseAndResetForFreshExternalSession() {
        stagedVideoLaunch = null
        saveCurrentProgressSnapshot()
        releasePlayerInternal()
        hasAutoFallenBackToSoftwareVideo = false
        if (sessionAutoSwFallbackActive) {
            sessionAutoSwFallbackActive = false
            _activeDecoder.value = prefs.defaultDecoderMode
        }
        lastVideoUsedSwDecoder = false
        activeVideoDecoderName = null
        activeAudioDecoderName = null
        totalDroppedVideoFrames = 0L
        _liveTelemetry.value = _liveTelemetry.value.copy(
            droppedFrames = 0,
            videoCodecName = "Initializing...",
            audioCodecName = "--"
        )
        clearAbRepeat(showToast = false)
        _chapters.value = emptyList()
        clearBitmapCueState()
        pendingRemoteProbeJob?.cancel()
        pendingRemoteProbeJob = null
        clearPlaybackError()
        _hasRenderedFirstFrame.value = false
        _hasVideoTrack.value = false
        _playbackState.value = Player.STATE_IDLE
        _playWhenReady.value = false
        _isPlaying.value = false
        _isEffectivelyPlaying.value = false
        activeStreamQuality = null
        fallbackStreamQualities = emptyList()
    }

    /**
     * Full cold-start teardown & rebuild for external ACTION_VIEW sessions (both cold and warm onNewIntent):
     * 1. Releases any previous ExoPlayer + hardware MediaCodec completely.
     * 2. Creates a 100% FRESH idle ExoPlayer instance for the fresh PlayerView to bind to.
     * 3. Stages the external VideoItem WITHOUT calling setMediaItem/prepare yet so NocturnePlayerScreen
     *    waits until Lifecycle.State.RESUMED + 1 frame settle before decoding Frame 1.
     */
    fun stageFreshExternalSessionForResumedPrepare(
        video: VideoItem,
        queue: List<VideoItem> = listOf(video),
        startFromBeginning: Boolean = false,
        streamQuality: StreamQualityOption? = null
    ) {
        releaseAndResetForFreshExternalSession()
        fallbackRetryCount = 0
        hasAutoFallenBackToSoftwareVideo = false
        hasAttemptedPendingFileUriFallback = false
        lastRequestedSeekTargetMs = -1L
        hasAttemptedNearEofRecovery = false
        lastHealedMetadataKey = null
        probedContainerFps = 0f
        resetMeasuredFps()
        extractionRetryStage = initialExtractionRetryStageFor(video, streamQuality)
        parsedExternalSubtitles = emptyList()
        exoNativeCueText = null
        exoNativeCueMarkup = null
        clearBitmapCueState()
        _externalSubtitleName.value = null
        _externalAudioName.value = null
        _activeSubtitleText.value = null
        _activeSubtitleMarkup.value = null
        _pendingResumePromptPositionMs.value = null
        activeHttpRequestHeaders = (streamQuality?.httpHeaders?.takeIf { it.isNotEmpty() } ?: streamQuality?.requestHeaders)
            .orEmpty()
        detectedRemoteMimeType = null

        initializeExoPlayer(
            mode = _activeDecoder.value,
            useNetworkLoadControl = isRemoteNetworkLoadControlTarget(video, streamQuality)
        )

        _currentVideo.value = video
        setScopedPlaylistQueue(queue, video)
        activeStreamQuality = streamQuality
        if (video.width > 0 && video.height > 0) {
            _videoWidth.value = video.width
            _videoHeight.value = video.height
        }
        if (video.durationMs > 0L) {
            _durationMs.value = video.durationMs
        }
        _currentPositionMs.value = video.lastPositionMs.coerceAtLeast(0L)

        stagedVideoLaunch = StagedVideoLaunch(
            video = video,
            queue = if (queue.isNotEmpty()) queue else listOf(video),
            overrideDecoder = null,
            startFromBeginning = startFromBeginning,
            streamQuality = streamQuality,
            isNewPlayerSession = true
        )
    }

    /**
     * Cleanly stops and releases the external playback ExoPlayer instance when backing out of an
     * external ACTION_VIEW session so zero stale MediaCodec or audio focus lingers.
     */
    fun stopAndReleaseExternalPlayback() {
        stagedVideoLaunch = null
        pendingRemoteProbeJob?.cancel()
        pendingRemoteProbeJob = null
        saveCurrentProgressSnapshot()
        OnyxMediaSessionBridge.stopSessionService(context, owner = this, clearActivePlayer = true)
        releasePlayerInternal()
        hasAutoFallenBackToSoftwareVideo = false
        if (sessionAutoSwFallbackActive) {
            sessionAutoSwFallbackActive = false
            _activeDecoder.value = prefs.defaultDecoderMode
        }
        lastVideoUsedSwDecoder = false
        totalDroppedVideoFrames = 0L
        clearAbRepeat(showToast = false)
        _chapters.value = emptyList()
        clearBitmapCueState()
        clearPlaybackError()
        _hasRenderedFirstFrame.value = false
        _hasVideoTrack.value = false
        _playbackState.value = Player.STATE_IDLE
        _playWhenReady.value = false
        _currentVideo.value = null
        activeStreamQuality = null
        activeHttpRequestHeaders = emptyMap()
        detectedRemoteMimeType = null
        fallbackStreamQualities = emptyList()
        extractionRetryStage = ExtractionRetryStage.DEFAULT
        hasAttemptedPendingFileUriFallback = false
    }

    /**
     * Stages a video launch (e.g. from Activity.onNewIntent while the Activity may still be STOPPED)
     * without calling ExoPlayer.prepare() yet. NocturnePlayerScreen commits the prepare once the
     * Activity reaches Lifecycle.State.RESUMED and a valid Window Surface is available.
     */
    fun stageVideoForStartedPrepare(
        video: VideoItem,
        queue: List<VideoItem> = listOf(video),
        overrideDecoder: DecoderMode? = null,
        startFromBeginning: Boolean = false,
        streamQuality: StreamQualityOption? = null,
        isNewPlayerSession: Boolean = true
    ) {
        if (warmLoadedVideoUri != null || (_exoPlayerFlow.value?.mediaItemCount ?: 0) > 0) {
            saveCurrentProgressSnapshot()
        }
        stopPositionPolling()
        stopExternalAudioFallback()
        clearScrubbingStateAndTolerance(_exoPlayerFlow.value)
        fallbackRetryCount = 0
        hasAutoFallenBackToSoftwareVideo = false
        hasAttemptedPendingFileUriFallback = false
        extractionRetryStage = initialExtractionRetryStageFor(video, streamQuality)
        parsedExternalSubtitles = emptyList()
        exoNativeCueText = null
        exoNativeCueMarkup = null
        totalDroppedVideoFrames = 0L
        clearAbRepeat(showToast = false)
        _chapters.value = emptyList()
        clearBitmapCueState()
        _externalSubtitleName.value = null
        _externalAudioName.value = null
        _activeSubtitleText.value = null
        _activeSubtitleMarkup.value = null
        _pendingResumePromptPositionMs.value = null
        _hasRenderedFirstFrame.value = false
        _hasVideoTrack.value = false
        _playbackState.value = Player.STATE_IDLE
        _playWhenReady.value = false
        _isPlaying.value = false
        _isEffectivelyPlaying.value = false

        _exoPlayerFlow.value?.let { player ->
            isStoppingMediaForCloseOrSwap = true
            try {
                detachSurfaceFromPlayer(player)
                if (player.isScrubbingModeEnabled) {
                    player.setScrubbingModeEnabled(false)
                }
                if (player.playWhenReady) {
                    player.playWhenReady = false
                }
                if (player.playbackState != Player.STATE_IDLE || player.mediaItemCount > 0) {
                    player.stop()
                    player.clearMediaItems()
                }
            } finally {
                isStoppingMediaForCloseOrSwap = false
            }
        }
        warmLoadedVideoUri = null

        _currentVideo.value = video
        setScopedPlaylistQueue(queue, video)
        activeStreamQuality = streamQuality
        _videoUnappliedRotationDegrees.value = 0
        if (video.width > 0 && video.height > 0) {
            _videoWidth.value = video.width
            _videoHeight.value = video.height
        } else {
            _videoWidth.value = 0
            _videoHeight.value = 0
        }
        if (video.durationMs > 0L) {
            _durationMs.value = video.durationMs
        }
        _currentPositionMs.value = video.lastPositionMs.coerceAtLeast(0L)

        stagedVideoLaunch = StagedVideoLaunch(
            video = video,
            queue = if (queue.isNotEmpty()) queue else listOf(video),
            overrideDecoder = overrideDecoder,
            startFromBeginning = startFromBeginning,
            streamQuality = streamQuality,
            isNewPlayerSession = isNewPlayerSession
        )
    }

    fun hasStagedVideoLaunchFor(uri: Uri? = null): Boolean {
        val staged = stagedVideoLaunch ?: return false
        return uri == null || staged.video.uri == uri
    }

    fun commitStagedVideoPrepare(expectedUri: Uri? = null): Boolean {
        val staged = stagedVideoLaunch ?: return false
        if (expectedUri != null && staged.video.uri != expectedUri) return false
        stagedVideoLaunch = null
        loadAndPlayVideo(
            video = staged.video,
            queue = staged.queue,
            overrideDecoder = staged.overrideDecoder,
            startFromBeginning = staged.startFromBeginning,
            streamQuality = staged.streamQuality,
            isNewPlayerSession = staged.isNewPlayerSession
        )
        return true
    }

    fun loadAndPlayVideo(
        video: VideoItem,
        queue: List<VideoItem> = listOf(video),
        overrideDecoder: DecoderMode? = null,
        startFromBeginning: Boolean = false,
        streamQuality: StreamQualityOption? = null,
        isNewPlayerSession: Boolean = false
    ) {
        currentLaunchId++
        clearPendingInitialKeyframeResume()
        stagedVideoLaunch = null
        if (warmLoadedVideoUri != null || (_exoPlayerFlow.value?.mediaItemCount ?: 0) > 0) {
            saveCurrentProgressSnapshot()
        }
        stopExternalAudioFallback()
        clearScrubbingStateAndTolerance(_exoPlayerFlow.value)
        fallbackRetryCount = 0
        hasAttemptedCodecReclamationRecovery = false
        hasAutoFallenBackToSoftwareVideo = false
        hasAttemptedPendingFileUriFallback = false
        extractionRetryStage = initialExtractionRetryStageFor(video, streamQuality)
        parsedExternalSubtitles = emptyList()
        exoNativeCueText = null
        exoNativeCueMarkup = null
        totalDroppedVideoFrames = 0L
        _liveTelemetry.value = _liveTelemetry.value.copy(
            droppedFrames = 0,
            videoCodecName = "Initializing...",
            audioCodecName = "--"
        )
        clearAbRepeat(showToast = false)
        _chapters.value = emptyList()
        clearBitmapCueState()
        _isActiveAssTrackRenderedByLibass.value = false
        OnyxAssSupport.pushImmediateAssVideoTime(activeAssHandler, -1L)
        _externalSubtitleName.value = null
        _externalAudioName.value = null
        _activeSubtitleText.value = null
        _activeSubtitleMarkup.value = null
        _pendingResumePromptPositionMs.value = null
        pendingRemoteProbeJob?.cancel()
        pendingRemoteProbeJob = null
        detectedRemoteMimeType = null
        clearPlaybackError()
        cancelFirstFrameSurfaceWatchdog()
        _hasRenderedFirstFrame.value = false
        _hasVideoTrack.value = false

        val previousUsedCpuFfmpeg = lastVideoUsedCpuFfmpegSurface ||
            currentPlayerForceSoftwareVideo
        if (overrideDecoder == null && sessionAutoSwFallbackActive) {
            sessionAutoSwFallbackActive = false
            _activeDecoder.value = prefs.defaultDecoderMode
        }

        applyRememberedStatesBeforePlayback(video = video, isNewPlayerSession = isNewPlayerSession)

        _currentVideo.value = video
        setScopedPlaylistQueue(queue, video)
        activeStreamQuality = streamQuality
        _videoUnappliedRotationDegrees.value = 0
        if (video.width > 0 && video.height > 0) {
            _videoWidth.value = video.width
            _videoHeight.value = video.height
        } else {
            _videoWidth.value = 0
            _videoHeight.value = 0
        }
        _isCurrentVideoHdr.value = false
        if (video.durationMs > 0L) {
            _durationMs.value = video.durationMs
        }

        val targetDecoder = overrideDecoder ?: _activeDecoder.value
        val desiredForceSoftwareVideo = (targetDecoder == DecoderMode.SW)
        val decoderChanged = _activeDecoder.value != targetDecoder ||
            currentPlayerForceSoftwareVideo != desiredForceSoftwareVideo
        val needsSurfaceRebind = previousUsedCpuFfmpeg || decoderChanged
        lastVideoUsedSwDecoder = false
        lastVideoUsedCpuFfmpegSurface = false
        activeVideoDecoderName = null
        activeAudioDecoderName = null

        val uriString = streamQuality?.streamUrl?.takeIf { it.isNotBlank() } ?: video.uri.toString()
        val isRemoteHttpUrl = isHttpStreamUrl(uriString)
        val isHttpOrStream = video.isSampleStream || isRemoteHttpUrl
        val effectiveStreamHeaders = if (isRemoteHttpUrl) {
            (streamQuality?.httpHeaders?.takeIf { it.isNotEmpty() } ?: streamQuality?.requestHeaders)
                ?.filterValues { it.isNotBlank() }
                .orEmpty()
        } else {
            emptyMap()
        }
        activeHttpRequestHeaders = effectiveStreamHeaders

        val existingPlayer = _exoPlayerFlow.value
        val needsNetworkLoadControl = isRemoteNetworkLoadControlTarget(video, streamQuality)
        val loadControlChanged = existingPlayer != null &&
            currentPlayerUsesNetworkLoadControl != needsNetworkLoadControl
        val assModeChanged = existingPlayer != null &&
            currentPlayerNativeAssEnabled != prefs.subtitleCustomization.nativeAssStylingEnabled

        if (existingPlayer != null && (decoderChanged || loadControlChanged || assModeChanged)) {
            detachSurfaceFromPlayer(existingPlayer)
        }

        if (existingPlayer == null || decoderChanged || loadControlChanged || assModeChanged) {
            _activeDecoder.value = targetDecoder
            initializeExoPlayer(targetDecoder, useNetworkLoadControl = needsNetworkLoadControl)
        }

        val player = _exoPlayerFlow.value ?: return

        val videoUriKey = video.uri.toString()
        val cachedProgress = if (video.isExternalIntent) null else inMemoryProgressCache[videoUriKey]
        val savedProgress = if (video.isExternalIntent || cachedProgress != null) {
            null
        } else {
            prefs.getVideoProgress(videoUriKey)
        }
        val savedPos = cachedProgress?.first ?: savedProgress?.positionMs ?: video.lastPositionMs
        val effectiveDurationMs = maxOf(
            video.durationMs,
            cachedProgress?.second ?: 0L,
            savedProgress?.durationMs ?: 0L
        )
        val resumeMode = prefs.globalSettings.resumeMode
        val hasValidResume = !startFromBeginning &&
            savedPos > 2_000L &&
            (effectiveDurationMs <= 0L || savedPos < effectiveDurationMs - 5_000L)

        val startPosMs = when {
            !hasValidResume -> 0L
            resumeMode == ResumeMode.START_FROM_BEGINNING -> 0L
            resumeMode == ResumeMode.ASK_EVERY_TIME -> {
                _pendingResumePromptPositionMs.value = savedPos
                0L
            }
            else -> savedPos
        }

        if (isHttpOrStream && NetworkStreamResolver.isUnsupportedWebpageUrl(uriString)) {
            reportPlaybackError(createWebpagePlaybackError(uriString))
            return
        }

        // Synchronously stop & clear the previous MediaItem, then cleanly cycle SurfaceView binding
        // BEFORE setMediaItem() + prepare() so strict OEM hardware decoders (MediaTek / Exynos / MIUI)
        // cleanly reinitialize the video codec and surface across resolution, codec, or HDR/SDR switches.
        val hadPreviousMedia = player.playbackState != Player.STATE_IDLE || player.mediaItemCount > 0
        if (hadPreviousMedia) {
            isStoppingMediaForCloseOrSwap = true
            try {
                player.stop()
                player.clearMediaItems()
            } finally {
                isStoppingMediaForCloseOrSwap = false
            }
        }
        if (!OnyxFloatingPopupManager.isShowing) {
            val sv = boundSurfaceViewRef?.get()
            if (sv != null && sv.holder.surface?.isValid == true) {
                if (hadPreviousMedia || needsSurfaceRebind) {
                    runCatching { player.clearVideoSurfaceView(sv) }
                }
                runCatching { player.setVideoSurfaceView(sv) }
            }
        }

        // Single-Pass Fast Seek with PREVIOUS_SYNC on initial resume (startPosMs > 0L)
        // BEFORE prepare() so large 4K HEVC MKVs jump straight to the preceding keyframe
        // without scanning ahead to compare two sync samples, then restore
        // preferredNonScrubSeekParameters() on STATE_READY / onRenderedFirstFrame().
        val currentGlobalSettings = prefs.globalSettings
        fastKeyframeScrubbingEnabled = currentGlobalSettings.fastKeyframeScrubbing
        clearScrubbingStateAndTolerance(player)

        // 13. Restore per-video Audio Track preference if enabled in Remember State (Priority 1),
        // falling back to Global Preferred Audio Language (Priority 2), then container default (Priority 3).
        val remAudio = currentGlobalSettings.rememberState.audioTrack
        val savedAudioPref = if (remAudio) prefs.getVideoAudioPreference(video.uri.toString()) else null
        pendingSavedAudioPref = savedAudioPref
        activeSessionAudioPref = null
        isRebuildAudioRestore = false
        hasRestoredSavedAudioTrackForCurrentMedia = false
        hasVerifiedAudioTrackForCurrentMedia = false
        _isAudioTrackDisabled.value = false
        val preferredAudioLangs = OnyxMediaLanguages.resolveMedia3LanguageTags(currentGlobalSettings.preferredAudioLanguage)
        val audioParamsBuilder = player.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
        if (preferredAudioLangs.isNotEmpty()) {
            audioParamsBuilder.setPreferredAudioLanguages(*preferredAudioLangs)
        } else {
            audioParamsBuilder.setPreferredAudioLanguages()
        }
        player.trackSelectionParameters = audioParamsBuilder.build()
        lastAppliedPreferredAudioLang = currentGlobalSettings.preferredAudioLanguage

        // Point 1: Restore per-video subtitle state (Priority 1) or apply Global Preferred Subtitle Language (Priority 2)
        hasRestoredSubtitlesForCurrentVideo = false
        currentExternalSubtitleUriString = null
        val savedSubPref = if (video.isExternalIntent) null else prefs.getVideoSubtitlePreference(video.uri.toString())
        pendingSavedSubtitlePref = savedSubPref
        var deferredExternalSubtitleUri: Uri? = null
        val prefSubCode = currentGlobalSettings.preferredSubtitleLanguage.trim().lowercase(Locale.US)
        val preferredSubLangs = OnyxMediaLanguages.resolveMedia3LanguageTags(prefSubCode)

        when {
            savedSubPref != null && (!savedSubPref.enabled || savedSubPref.mode == SavedSubtitleMode.OFF) -> {
                _subtitlesEnabled.value = false
                exoNativeCueText = null
                exoNativeCueMarkup = null
                parsedExternalSubtitles = emptyList()
                _externalSubtitleName.value = null
                _activeSubtitleText.value = null
                _activeSubtitleMarkup.value = null
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .apply {
                        if (preferredSubLangs.isNotEmpty()) setPreferredTextLanguages(*preferredSubLangs)
                        else setPreferredTextLanguages()
                    }
                    .build()
                hasRestoredSubtitlesForCurrentVideo = true
            }
            savedSubPref != null && savedSubPref.enabled && savedSubPref.mode == SavedSubtitleMode.EXTERNAL && !savedSubPref.externalUri.isNullOrBlank() -> {
                val parsedUri = runCatching { Uri.parse(savedSubPref.externalUri) }.getOrNull()
                if (parsedUri != null) {
                    deferredExternalSubtitleUri = parsedUri
                    currentExternalSubtitleUriString = savedSubPref.externalUri
                }
                _subtitlesEnabled.value = true
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .apply {
                        if (preferredSubLangs.isNotEmpty()) setPreferredTextLanguages(*preferredSubLangs)
                        else setPreferredTextLanguages()
                    }
                    .build()
                hasRestoredSubtitlesForCurrentVideo = true
            }
            savedSubPref != null && savedSubPref.enabled && savedSubPref.mode == SavedSubtitleMode.EMBEDDED -> {
                _subtitlesEnabled.value = true
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .apply {
                        if (preferredSubLangs.isNotEmpty()) setPreferredTextLanguages(*preferredSubLangs)
                        else setPreferredTextLanguages()
                    }
                    .build()
            }
            prefSubCode == OnyxMediaLanguages.CODE_OFF -> {
                _subtitlesEnabled.value = false
                exoNativeCueText = null
                exoNativeCueMarkup = null
                parsedExternalSubtitles = emptyList()
                _externalSubtitleName.value = null
                _activeSubtitleText.value = null
                _activeSubtitleMarkup.value = null
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setPreferredTextLanguages()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
                hasRestoredSubtitlesForCurrentVideo = true
            }
            preferredSubLangs.isNotEmpty() -> {
                _subtitlesEnabled.value = true
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setPreferredTextLanguages(*preferredSubLangs)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .build()
                hasRestoredSubtitlesForCurrentVideo = true
            }
            else -> {
                val defaultEnabled = currentGlobalSettings.autoLoadMatchingSrt
                _subtitlesEnabled.value = defaultEnabled
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setPreferredTextLanguages()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !defaultEnabled)
                    .build()
                hasRestoredSubtitlesForCurrentVideo = true
            }
        }
        lastAppliedPreferredSubtitleLang = currentGlobalSettings.preferredSubtitleLanguage

        // Spec 4: Bind repeatMode and pauseAtEndOfMediaItems = false
        player.pauseAtEndOfMediaItems = false
        player.repeatMode = if (_loopMode.value == LoopMode.LOOP_ONE) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }

        _currentPositionMs.value = startPosMs
        player.setPlaybackParameters(PlaybackParameters(_playbackSpeed.value))
        applyVolumeAndUltraSlowAudioGuard()

        if (isRemoteHttpUrl) {
            // Lightweight HTTP HEAD pre-check strictly for http:// and https:// URLs.
            // Local file://, content://, and Private Vault URIs never enter this branch.
            pendingRemoteProbeJob = scope.launch {
                val probe = probeRemoteStreamUrl(uriString, effectiveStreamHeaders)
                if (_currentVideo.value?.uri != video.uri || _exoPlayerFlow.value !== player) {
                    return@launch
                }
                if (probe.isHtmlWebpage) {
                    reportPlaybackError(createWebpagePlaybackError(uriString))
                    _playWhenReady.value = false
                    _isEffectivelyPlaying.value = false
                    return@launch
                }
                detectedRemoteMimeType = probe.detectedMimeType
                commitPreparedMediaToPlayer(
                    player = player,
                    video = video,
                    streamQuality = streamQuality,
                    detectedMimeType = probe.detectedMimeType,
                    startPosMs = startPosMs,
                    deferredExternalSubtitleUri = deferredExternalSubtitleUri,
                    savedSubPref = savedSubPref,
                    prefSubCode = prefSubCode,
                    currentGlobalSettings = currentGlobalSettings
                )
            }
        } else {
            // Local & Private Vault playback: zero extra steps, identical synchronous startup path.
            commitPreparedMediaToPlayer(
                player = player,
                video = video,
                streamQuality = streamQuality,
                detectedMimeType = null,
                startPosMs = startPosMs,
                deferredExternalSubtitleUri = deferredExternalSubtitleUri,
                savedSubPref = savedSubPref,
                prefSubCode = prefSubCode,
                currentGlobalSettings = currentGlobalSettings
            )
        }
    }

    private fun commitPreparedMediaToPlayer(
        player: ExoPlayer,
        video: VideoItem,
        streamQuality: StreamQualityOption?,
        detectedMimeType: String?,
        startPosMs: Long,
        deferredExternalSubtitleUri: Uri?,
        savedSubPref: SavedVideoSubtitlePreference?,
        prefSubCode: String,
        currentGlobalSettings: NocturneGlobalSettings
    ) {
        clearPartialMkvTrackingState()
        val effectiveMimeType = resolveEffectiveLocalMimeType(video, detectedMimeType)
        val mediaSource = buildMediaSourceForVideo(video, streamQuality, effectiveMimeType)
        if (mediaSource != null) {
            player.setMediaSource(mediaSource, startPosMs)
        } else {
            val playbackUri = resolveFastLocalPlaybackUri(video)
            val mediaItem = MediaItem.Builder()
                .setUri(playbackUri)
                .setMediaId(video.uri.toString())
                .apply {
                    if (!effectiveMimeType.isNullOrBlank()) {
                        setMimeType(effectiveMimeType)
                    }
                }
                .setMediaMetadata(buildMediaMetadataForVideo(video))
                .build()
            player.setMediaItem(mediaItem, startPosMs)
        }
        warmLoadedVideoUri = video.uri

        // Single-pass prepare + immediate playWhenReady so Frame 1 & audio start together cleanly
        OnyxPlayerCoordinator.registerActivePlayer(owner = this) {
            releaseForCoordinatorHandoff()
        }
        if (startPosMs > 0L) {
            pendingRestorePreviousSyncAfterReady = true
            player.setSeekParameters(SeekParameters.PREVIOUS_SYNC)
            if (startPosMs > 2_000L && fastKeyframeScrubbingEnabled) {
                pendingInitialKeyframeResumeMs = startPosMs
                pendingInitialKeyframeResumeLaunchId = currentLaunchId
            } else {
                clearPendingInitialKeyframeResume()
            }
        } else {
            pendingRestorePreviousSyncAfterReady = false
            clearPendingInitialKeyframeResume()
            player.setSeekParameters(preferredNonScrubSeekParameters())
        }
        _playWhenReady.value = true
        player.playWhenReady = true
        player.prepare()
        _isEffectivelyPlaying.value = true

        // Defer all non-critical startup work until AFTER prepare() is dispatched
        // so nothing delays Frame #1 or the open transition animation.
        syncMediaSessionForVideo(
            video,
            connectService = OnyxMediaSessionBridge.shouldKeepSessionAliveInForeground() ||
                OnyxMediaSessionBridge.isSessionAllowedNow()
        )

        // Attach external or matching sibling subtitles asynchronously AFTER prepare() so zero I/O blocks Frame 1
        if (deferredExternalSubtitleUri != null) {
            val subUri = deferredExternalSubtitleUri
            val expectedVideoUri = video.uri
            scope.launch(Dispatchers.IO) {
                if (canReadContentUri(subUri)) {
                    withContext(Dispatchers.Main) {
                        if (_currentVideo.value?.uri == expectedVideoUri) {
                            loadExternalSubtitleFile(subUri, persistSelection = false)
                        }
                    }
                }
            }
        } else if (
            savedSubPref == null &&
            prefSubCode != OnyxMediaLanguages.CODE_OFF &&
            currentGlobalSettings.autoLoadMatchingSrt &&
            video.path.isNotBlank()
        ) {
            autoLoadMatchingSidecarSubtitle(video)
        }
    }

    fun isWarmReadyFor(uri: Uri): Boolean {
        val player = _exoPlayerFlow.value ?: return false
        if (currentPlayerNativeAssEnabled != prefs.subtitleCustomization.nativeAssStylingEnabled) {
            return false
        }
        return warmLoadedVideoUri == uri &&
            player.mediaItemCount > 0 &&
            (player.playbackState == Player.STATE_READY || player.playbackState == Player.STATE_BUFFERING)
    }

    fun pauseForWarmStandby() {
        if (warmLoadedVideoUri != null || (_exoPlayerFlow.value?.mediaItemCount ?: 0) > 0) {
            saveCurrentProgressSnapshot()
        }
        stopPositionPolling()
        cancelSmoothSwitchAudioFadeImmediate()
        clearScrubbingStateAndTolerance(_exoPlayerFlow.value)
        _exoPlayerFlow.value?.let { player ->
            isStoppingMediaForCloseOrSwap = true
            try {
                if (player.isScrubbingModeEnabled) {
                    player.setScrubbingModeEnabled(false)
                }
                if (player.playWhenReady) {
                    player.playWhenReady = false
                }
                if (player.playbackState != Player.STATE_IDLE || player.mediaItemCount > 0) {
                    player.stop()
                    player.clearMediaItems()
                }
                detachSurfaceFromPlayer(player)
            } finally {
                isStoppingMediaForCloseOrSwap = false
            }
        }
        warmLoadedVideoUri = null
        syncExternalAudioPlayState(play = false)
        _playbackState.value = Player.STATE_IDLE
        _playWhenReady.value = false
        _hasRenderedFirstFrame.value = false
        _isPlaying.value = false
        _isEffectivelyPlaying.value = false
        OnyxMediaSessionBridge.stopSessionService(context, owner = this, clearActivePlayer = false)
    }

    fun resumeFromWarmStandby(queue: List<VideoItem> = emptyList()): Boolean {
        val player = _exoPlayerFlow.value ?: return false
        if (player.mediaItemCount <= 0 ||
            player.playbackState == Player.STATE_IDLE ||
            player.playbackState == Player.STATE_ENDED
        ) {
            return false
        }
        if (queue.isNotEmpty()) {
            setScopedPlaylistQueue(queue, _currentVideo.value)
        }
        _currentVideo.value?.let { vid ->
            applyRememberedStatesBeforePlayback(video = vid, isNewPlayerSession = true)
            val warmGlobalSettings = prefs.globalSettings
            val remAudio = warmGlobalSettings.rememberState.audioTrack
            val warmPreferredAudioLangs = OnyxMediaLanguages.resolveMedia3LanguageTags(warmGlobalSettings.preferredAudioLanguage)
            if (!remAudio) {
                pendingSavedAudioPref = null
                activeSessionAudioPref = null
                isRebuildAudioRestore = false
                hasRestoredSavedAudioTrackForCurrentMedia = true
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                    .apply {
                        if (warmPreferredAudioLangs.isNotEmpty()) setPreferredAudioLanguages(*warmPreferredAudioLangs)
                        else setPreferredAudioLanguages()
                    }
                    .build()
            } else {
                val savedAudio = prefs.getVideoAudioPreference(vid.uri.toString())
                if (savedAudio != null) {
                    pendingSavedAudioPref = savedAudio
                    isRebuildAudioRestore = false
                    hasRestoredSavedAudioTrackForCurrentMedia = false
                    maybeRestoreSavedAudioTrack(player.currentTracks)
                } else {
                    player.trackSelectionParameters = player.trackSelectionParameters
                        .buildUpon()
                        .apply {
                            if (warmPreferredAudioLangs.isNotEmpty()) setPreferredAudioLanguages(*warmPreferredAudioLangs)
                            else setPreferredAudioLanguages()
                        }
                        .build()
                }
            }
        }
        player.pauseAtEndOfMediaItems = false
        player.repeatMode = if (_loopMode.value == LoopMode.LOOP_ONE) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }
        player.setPlaybackParameters(PlaybackParameters(_playbackSpeed.value))
        applyVolumeAndUltraSlowAudioGuard()
        syncEqualizerProcessorState()
        val pos = player.currentPosition.coerceAtLeast(0L)
        _currentPositionMs.value = pos
        val dur = player.duration
        if (dur != C.TIME_UNSET && dur > 0L) {
            _durationMs.value = dur
        }
        resetScrubTrackingFields()
        if (player.isScrubbingModeEnabled) {
            player.setScrubbingModeEnabled(false)
        }
        player.setSeekParameters(SeekParameters.PREVIOUS_SYNC)
        player.playWhenReady = true
        player.play()
        _isEffectivelyPlaying.value = true
        syncExternalAudioPlayState(play = true)
        startPositionPolling()
        _currentVideo.value?.let { vid ->
            syncMediaSessionForVideo(
                vid,
                connectService = OnyxMediaSessionBridge.shouldKeepSessionAliveInForeground() ||
                    OnyxMediaSessionBridge.isSessionAllowedNow()
            )
        }
        return true
    }

    fun hasLoadedMediaItem(): Boolean {
        val player = _exoPlayerFlow.value ?: return false
        return player.mediaItemCount > 0 && player.playbackState != Player.STATE_IDLE
    }

    /**
     * Point 6B/6C: Silently re-prepare a video in PAUSED exact-frame mode at [exactPosMs].
     * Uses SeekParameters.EXACT momentarily for this single frame restoration, then restores
     * SeekParameters.PREVIOUS_SYNC on STATE_READY so subsequent user swipes remain instant & zero-freeze.
     */
    fun preparePausedAtExactFrame(
        video: VideoItem,
        exactPosMs: Long,
        queue: List<VideoItem> = emptyList()
    ) {
        stagedVideoLaunch = null
        stopPositionPolling()
        stopExternalAudioFallback()
        clearScrubbingStateAndTolerance(_exoPlayerFlow.value)
        fallbackRetryCount = 0
        if (warmLoadedVideoUri != video.uri) {
            hasAutoFallenBackToSoftwareVideo = false
            hasAttemptedPendingFileUriFallback = false
            lastRequestedSeekTargetMs = -1L
            hasAttemptedNearEofRecovery = false
            lastHealedMetadataKey = null
            probedContainerFps = 0f
            resetMeasuredFps()
            extractionRetryStage = initialExtractionRetryStageFor(video, activeStreamQuality)
            _chapters.value = emptyList()
        } else if (extractionRetryStage == ExtractionRetryStage.ERROR) {
            extractionRetryStage = initialExtractionRetryStageFor(video, activeStreamQuality)
        }
        totalDroppedVideoFrames = 0L
        parsedExternalSubtitles = emptyList()
        exoNativeCueText = null
        exoNativeCueMarkup = null
        clearBitmapCueState()
        _externalSubtitleName.value = null
        _externalAudioName.value = null
        _activeSubtitleText.value = null
        _activeSubtitleMarkup.value = null
        _pendingResumePromptPositionMs.value = null
        clearPlaybackError()
        _hasRenderedFirstFrame.value = false

        applyRememberedStatesBeforePlayback(video = video, isNewPlayerSession = true)
        _currentVideo.value = video
        if (queue.isNotEmpty()) {
            setScopedPlaylistQueue(queue, video)
        } else if (_playlistQueue.value.isEmpty()) {
            setScopedPlaylistQueue(listOf(video), video)
        }
        if (video.width > 0 && video.height > 0) {
            _videoWidth.value = video.width
            _videoHeight.value = video.height
        }
        if (video.durationMs > 0L) {
            _durationMs.value = video.durationMs
        }

        val needsNetworkLoadControl = isRemoteNetworkLoadControlTarget(video, activeStreamQuality)
        val assModeChanged = currentPlayerNativeAssEnabled != prefs.subtitleCustomization.nativeAssStylingEnabled
        if (_exoPlayerFlow.value == null || currentPlayerUsesNetworkLoadControl != needsNetworkLoadControl || assModeChanged) {
            detachSurfaceFromPlayer(_exoPlayerFlow.value)
            initializeExoPlayer(_activeDecoder.value, useNetworkLoadControl = needsNetworkLoadControl)
        }
        val player = _exoPlayerFlow.value ?: return
        val clampedPos = exactPosMs.coerceAtLeast(0L)

        // Restore per-video Audio Track preference if enabled in Remember State (Priority 1),
        // falling back to Global Preferred Audio Language (Priority 2), then container default (Priority 3).
        val stagedGlobalSettings = prefs.globalSettings
        val remAudio = stagedGlobalSettings.rememberState.audioTrack
        val savedAudioPref = if (remAudio) prefs.getVideoAudioPreference(video.uri.toString()) else null
        pendingSavedAudioPref = savedAudioPref
        activeSessionAudioPref = null
        isRebuildAudioRestore = false
        hasRestoredSavedAudioTrackForCurrentMedia = false
        hasVerifiedAudioTrackForCurrentMedia = false
        _isAudioTrackDisabled.value = false
        val stagedPreferredAudioLangs = OnyxMediaLanguages.resolveMedia3LanguageTags(stagedGlobalSettings.preferredAudioLanguage)
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .apply {
                if (stagedPreferredAudioLangs.isNotEmpty()) setPreferredAudioLanguages(*stagedPreferredAudioLangs)
                else setPreferredAudioLanguages()
            }
            .build()
        lastAppliedPreferredAudioLang = stagedGlobalSettings.preferredAudioLanguage

        // Restore per-video subtitle preference (Priority 1) or Global Preferred Subtitle Language (Priority 2)
        hasRestoredSubtitlesForCurrentVideo = false
        currentExternalSubtitleUriString = null
        val savedSubPref = prefs.getVideoSubtitlePreference(video.uri.toString())
        pendingSavedSubtitlePref = savedSubPref
        var restoredExternalSubtitleUri: Uri? = null
        val stagedPrefSubCode = stagedGlobalSettings.preferredSubtitleLanguage.trim().lowercase(Locale.US)
        val stagedPreferredSubLangs = OnyxMediaLanguages.resolveMedia3LanguageTags(stagedPrefSubCode)

        when {
            savedSubPref != null && (!savedSubPref.enabled || savedSubPref.mode == SavedSubtitleMode.OFF) -> {
                _subtitlesEnabled.value = false
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .apply {
                        if (stagedPreferredSubLangs.isNotEmpty()) setPreferredTextLanguages(*stagedPreferredSubLangs)
                        else setPreferredTextLanguages()
                    }
                    .build()
                hasRestoredSubtitlesForCurrentVideo = true
            }
            savedSubPref != null && savedSubPref.enabled && savedSubPref.mode == SavedSubtitleMode.EXTERNAL && !savedSubPref.externalUri.isNullOrBlank() -> {
                val parsedUri = runCatching { Uri.parse(savedSubPref.externalUri) }.getOrNull()
                if (parsedUri != null) {
                    restoredExternalSubtitleUri = parsedUri
                    currentExternalSubtitleUriString = savedSubPref.externalUri
                }
                _subtitlesEnabled.value = true
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .apply {
                        if (stagedPreferredSubLangs.isNotEmpty()) setPreferredTextLanguages(*stagedPreferredSubLangs)
                        else setPreferredTextLanguages()
                    }
                    .build()
                hasRestoredSubtitlesForCurrentVideo = true
            }
            savedSubPref != null && savedSubPref.enabled && savedSubPref.mode == SavedSubtitleMode.EMBEDDED -> {
                _subtitlesEnabled.value = true
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .apply {
                        if (stagedPreferredSubLangs.isNotEmpty()) setPreferredTextLanguages(*stagedPreferredSubLangs)
                        else setPreferredTextLanguages()
                    }
                    .build()
            }
            stagedPrefSubCode == OnyxMediaLanguages.CODE_OFF -> {
                _subtitlesEnabled.value = false
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setPreferredTextLanguages()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
                hasRestoredSubtitlesForCurrentVideo = true
            }
            stagedPreferredSubLangs.isNotEmpty() -> {
                _subtitlesEnabled.value = true
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setPreferredTextLanguages(*stagedPreferredSubLangs)
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .build()
                hasRestoredSubtitlesForCurrentVideo = true
            }
            else -> {
                val defaultEnabled = stagedGlobalSettings.autoLoadMatchingSrt
                _subtitlesEnabled.value = defaultEnabled
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .setPreferredTextLanguages()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !defaultEnabled)
                    .build()
                hasRestoredSubtitlesForCurrentVideo = true
            }
        }
        lastAppliedPreferredSubtitleLang = stagedGlobalSettings.preferredSubtitleLanguage

        player.stop()
        player.clearMediaItems()
        resetScrubTrackingFields()
        if (player.isScrubbingModeEnabled) {
            player.setScrubbingModeEnabled(false)
        }
        pendingRestorePreviousSyncAfterReady = false
        fastKeyframeScrubbingEnabled = stagedGlobalSettings.fastKeyframeScrubbing
        if (clampedPos > 0L && fastKeyframeScrubbingEnabled) {
            player.setSeekParameters(SeekParameters.PREVIOUS_SYNC)
        } else {
            player.setSeekParameters(preferredNonScrubSeekParameters())
        }
        player.pauseAtEndOfMediaItems = false
        player.repeatMode = if (_loopMode.value == LoopMode.LOOP_ONE) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }
        player.setPlaybackParameters(PlaybackParameters(_playbackSpeed.value))
        applyVolumeAndUltraSlowAudioGuard()

        clearPartialMkvTrackingState()
        val effectiveMimeType = resolveEffectiveLocalMimeType(video, detectedRemoteMimeType)
        val mediaSource = buildMediaSourceForVideo(video, activeStreamQuality, effectiveMimeType)
        if (mediaSource != null) {
            player.setMediaSource(mediaSource, clampedPos)
        } else {
            val mediaItem = MediaItem.Builder()
                .setUri(video.uri)
                .setMediaId(video.uri.toString())
                .apply {
                    if (!effectiveMimeType.isNullOrBlank()) {
                        setMimeType(effectiveMimeType)
                    }
                }
                .setMediaMetadata(buildMediaMetadataForVideo(video))
                .build()
            player.setMediaItem(mediaItem, clampedPos)
        }
        warmLoadedVideoUri = video.uri

        OnyxPlayerCoordinator.registerActivePlayer(owner = this) {
            releaseForCoordinatorHandoff()
        }
        player.playWhenReady = false
        player.prepare()
        _currentPositionMs.value = clampedPos
        _isPlaying.value = false
        _isEffectivelyPlaying.value = false
        syncMediaSessionForVideo(video, connectService = false)

        if (restoredExternalSubtitleUri != null) {
            val subUri = restoredExternalSubtitleUri
            val expectedVideoUri = video.uri
            scope.launch(Dispatchers.IO) {
                if (canReadContentUri(subUri)) {
                    withContext(Dispatchers.Main) {
                        if (_currentVideo.value?.uri == expectedVideoUri) {
                            loadExternalSubtitleFile(subUri, persistSelection = false)
                        }
                    }
                }
            }
        }
    }

    /**
     * Point 6B: Called on ON_START / ON_RESUME while the fullscreen player is open.
     * Re-prepares paused at the exact saved frame if ExoPlayer lost decoder/media state or hit a
     * MediaCodec reclamation error in background (e.g., returning from YouTube), or cleanly rebinds
     * the SurfaceView and paints the keyframe if the decoder stayed alive.
     */
    fun ensureForegroundExactFrameRestored(
        video: VideoItem,
        savedExactPosMs: Long,
        surfaceView: android.view.SurfaceView?
    ) {
        if (stagedVideoLaunch != null) return
        if (surfaceView != null) {
            registerBoundSurfaceView(surfaceView)
        }
        val player = _exoPlayerFlow.value
        val hasPlayerError = player?.playerError != null
        val needsRePrepare = player == null ||
            hasPlayerError ||
            player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_IDLE ||
            player.playbackState == Player.STATE_ENDED ||
            warmLoadedVideoUri != video.uri

        if (needsRePrepare) {
            if (hasPlayerError) {
                // Flush dead/reclaimed hardware MediaCodec completely before re-preparing
                initializeExoPlayer(
                    mode = _activeDecoder.value,
                    useNetworkLoadControl = isRemoteNetworkLoadControlTarget(video, activeStreamQuality)
                )
            }
            hasAttemptedCodecReclamationRecovery = false
            preparePausedAtExactFrame(
                video = video,
                exactPosMs = savedExactPosMs,
                queue = _playlistQueue.value
            )
            if (surfaceView != null && surfaceView.holder.surface?.isValid == true) {
                _exoPlayerFlow.value?.setVideoSurfaceView(surfaceView)
            }
        } else {
            if (surfaceView != null && surfaceView.holder.surface?.isValid == true) {
                player.clearVideoSurfaceView(surfaceView)
                player.setVideoSurfaceView(surfaceView)
            }
            if (!player.isPlaying && !player.playWhenReady && player.playbackState == Player.STATE_READY) {
                val targetPos = player.currentPosition.takeIf { it > 0L } ?: savedExactPosMs.coerceAtLeast(0L)
                pendingRestorePreviousSyncAfterReady = false
                player.setSeekParameters(SeekParameters.PREVIOUS_SYNC)
                player.seekTo(targetPos)
                player.playWhenReady = false
                _currentPositionMs.value = targetPos
            }
        }
    }

    /**
     * Forces a clean clearVideoSurfaceView + setVideoSurfaceView rebind when resuming from background
     * (e.g., after YouTube took fullscreen) so a recreated SurfaceView immediately renders frames.
     */
    fun rebindSurfaceViewAfterForegroundResume(surfaceView: android.view.SurfaceView?) {
        if (surfaceView != null) {
            registerBoundSurfaceView(surfaceView)
        }
        val player = _exoPlayerFlow.value ?: return
        if (surfaceView != null && surfaceView.holder.surface?.isValid == true) {
            player.clearVideoSurfaceView(surfaceView)
            player.setVideoSurfaceView(surfaceView)
        }
    }

    /**
     * Called when the player SurfaceView creates a fresh Surface (e.g., returning after hours in background)
     * so a paused ExoPlayer immediately paints its keyframe onto the newly attached Surface.
     */
    fun refreshPausedSurfaceFrameIfNeeded(surfaceView: android.view.SurfaceView) {
        registerBoundSurfaceView(surfaceView)
        val player = _exoPlayerFlow.value ?: return
        player.setVideoSurfaceView(surfaceView)
        if (!player.isPlaying &&
            !player.playWhenReady &&
            player.mediaItemCount > 0 &&
            player.playbackState == Player.STATE_READY
        ) {
            val pos = player.currentPosition.coerceAtLeast(0L)
            pendingRestorePreviousSyncAfterReady = false
            player.setSeekParameters(SeekParameters.PREVIOUS_SYNC)
            player.seekTo(pos)
            player.playWhenReady = false
        }
    }

    /**
     * Re-synchronizes a paused SurfaceView after an orientation/screen-size change so Hardware
     * Composer / SurfaceFlinger immediately re-renders the paused frame centered at the new
     * dimensions instead of keeping it clipped in the previous orientation's top-left rectangle.
     * Never interrupts active playback or alters play/pause state.
     */
    fun resyncSurfaceAfterOrientationChange(surfaceView: android.view.SurfaceView?) {
        if (surfaceView != null) {
            registerBoundSurfaceView(surfaceView)
        }
        val player = _exoPlayerFlow.value ?: return
        if (surfaceView == null || surfaceView.holder.surface?.isValid != true) return
        val isPausedReady = !player.playWhenReady &&
            !player.isPlaying &&
            !isUserScrubbing &&
            player.mediaItemCount > 0 &&
            player.playbackState == Player.STATE_READY
        if (isPausedReady) {
            runCatching {
                player.clearVideoSurfaceView(surfaceView)
                player.setVideoSurfaceView(surfaceView)
            }
            val pos = player.currentPosition.coerceAtLeast(0L)
            if (player.isScrubbingModeEnabled) {
                player.setScrubbingModeEnabled(false)
            }
            pendingRestorePreviousSyncAfterReady = false
            player.setSeekParameters(preferredNonScrubSeekParameters())
            player.seekTo(pos)
            player.playWhenReady = false
        }
    }

    fun setFallbackStreamQualities(qualities: List<StreamQualityOption>) {
        fallbackStreamQualities = qualities
    }

    fun prepareForImmediateMediaSwap() {
        stagedVideoLaunch = null
        if (warmLoadedVideoUri != null || (_exoPlayerFlow.value?.mediaItemCount ?: 0) > 0) {
            saveCurrentProgressSnapshot()
        }
        stopPositionPolling()
        stopExternalAudioFallback()
        clearScrubbingStateAndTolerance(_exoPlayerFlow.value)
        _hasRenderedFirstFrame.value = false
        _playbackState.value = Player.STATE_IDLE
        _playWhenReady.value = false
        _exoPlayerFlow.value?.let { player ->
            isStoppingMediaForCloseOrSwap = true
            try {
                detachSurfaceFromPlayer(player)
                if (player.isScrubbingModeEnabled) {
                    player.setScrubbingModeEnabled(false)
                }
                if (player.playWhenReady) {
                    player.playWhenReady = false
                }
                if (player.playbackState != Player.STATE_IDLE || player.mediaItemCount > 0) {
                    player.stop()
                    player.clearMediaItems()
                }
            } finally {
                isStoppingMediaForCloseOrSwap = false
            }
        }
        warmLoadedVideoUri = null
        _isPlaying.value = false
        _isEffectivelyPlaying.value = false
    }

    fun stopAndClearCurrentVideo() {
        clearPendingInitialKeyframeResume()
        stagedVideoLaunch = null
        stopPositionPolling()
        stopExternalAudioFallback()
        clearScrubbingStateAndTolerance(_exoPlayerFlow.value)
        hasAutoFallenBackToSoftwareVideo = false
        if (sessionAutoSwFallbackActive) {
            sessionAutoSwFallbackActive = false
            _activeDecoder.value = prefs.defaultDecoderMode
        }
        lastVideoUsedSwDecoder = false
        totalDroppedVideoFrames = 0L
        _chapters.value = emptyList()
        clearBitmapCueState()
        _hasRenderedFirstFrame.value = false
        _playbackState.value = Player.STATE_IDLE
        _playWhenReady.value = false
        _exoPlayerFlow.value?.let { player ->
            isStoppingMediaForCloseOrSwap = true
            try {
                detachSurfaceFromPlayer(player)
                if (player.isScrubbingModeEnabled) {
                    player.setScrubbingModeEnabled(false)
                }
                if (player.playWhenReady) {
                    player.playWhenReady = false
                }
                if (player.playbackState != Player.STATE_IDLE || player.mediaItemCount > 0) {
                    player.stop()
                    player.clearMediaItems()
                }
            } finally {
                isStoppingMediaForCloseOrSwap = false
            }
        }
        warmLoadedVideoUri = null
        _isPlaying.value = false
        _isEffectivelyPlaying.value = false
        _currentVideo.value = null
        clearPlaylistQueue()
        activeStreamQuality = null
        fallbackStreamQualities = emptyList()
        OnyxMediaSessionBridge.stopSessionService(context, owner = this, clearActivePlayer = false)
    }

    /**
     * Section 3C: Native ExoPlayer Playback with Exact Header Forwarding & Real Error Diagnostics:
     * 1. Build DefaultHttpDataSource.Factory() using the exact httpHeaders map from the selected VideoFormat (or VideoInfo):
     *    - Extract val ua = headers["User-Agent"] ?: headers["user-agent"] ?: "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36"
     *    - Pass .setUserAgent(ua), .setDefaultRequestProperties(headers), and .setAllowCrossProtocolRedirects(true).
     * 2. Build the MediaSource:
     *    - If the selected video URL contains .m3u8 or its protocol contains m3u8:
     *      Use HlsMediaSource.Factory(httpFactory).createMediaSource(MediaItem.Builder().setUri(videoUrl).setMimeType(MimeTypes.APPLICATION_M3U8).build()).
     *    - Else if hasAudio == false and audioUrl != null (Adaptive Video + Audio):
     *      Use MergingMediaSource(true, vSource, aSource).
     *    - Else (Muxed Progressive MP4, e.g., Instagram Reel or YouTube muxed format 18):
     *      Use ProgressiveMediaSource.Factory(httpFactory).createMediaSource(MediaItem.fromUri(videoUrl)).
     */
    private fun buildMediaSourceForVideo(
        video: VideoItem,
        streamQuality: StreamQualityOption?,
        detectedMimeType: String? = null,
        subtitleConfigurations: List<MediaItem.SubtitleConfiguration> = emptyList()
    ): MediaSource? {
        val videoUrl = streamQuality?.streamUrl?.takeIf { it.isNotBlank() } ?: video.uri.toString()
        val isHttp = isHttpStreamUrl(videoUrl)

        if (!isHttp && streamQuality == null) {
            val effectiveMimeType = resolveEffectiveLocalMimeType(video, detectedMimeType)
            val metadata = buildMediaMetadataForVideo(video)
            val playbackUri = resolveFastLocalPlaybackUri(video)
            val mediaItem = MediaItem.Builder()
                .setUri(playbackUri)
                .setMediaId(video.uri.toString())
                .apply {
                    if (!effectiveMimeType.isNullOrBlank()) {
                        setMimeType(effectiveMimeType)
                    }
                    if (subtitleConfigurations.isNotEmpty()) {
                        setSubtitleConfigurations(subtitleConfigurations)
                    }
                }
                .setMediaMetadata(metadata)
                .build()

            return when (extractionRetryStage) {
                ExtractionRetryStage.NO_CUES_MKV -> {
                    ProgressiveMediaSource.Factory(
                        buildLocalDataSourceFactory(),
                        buildExtractorsFactory(disableMkvCuesSeek = true)
                    ).createMediaSource(mediaItem)
                }
                ExtractionRetryStage.FFMPEG_EXTRACTOR -> {
                    FfmpegMediaSourceFactory(buildLocalDataSourceFactory())
                        .createMediaSource(mediaItem)
                }
                ExtractionRetryStage.DEFAULT,
                ExtractionRetryStage.ERROR -> null
            }
        }

        val rawHeaders = (streamQuality?.httpHeaders?.takeIf { it.isNotEmpty() } ?: streamQuality?.requestHeaders)
            ?.filterValues { it.isNotBlank() }
            .orEmpty()
        val mergedHeaders = buildCustomStreamHeaders(
            userAgent = streamQuality?.userAgent.orEmpty().takeIf {
                rawHeaders.keys.none { k -> k.equals("User-Agent", ignoreCase = true) }
            }.orEmpty(),
            extraHeaders = rawHeaders
        )
        val httpFactory = buildHardenedHttpDataSourceFactory(mergedHeaders)

        val videoExt = streamQuality?.ext?.lowercase() ?: ""
        val protocol = streamQuality?.protocol?.lowercase() ?: ""
        val cleanPath = videoUrl.substringBefore('?').substringBefore('#').lowercase()

        val isHls = detectedMimeType == MimeTypes.APPLICATION_M3U8 ||
            cleanPath.endsWith(".m3u8") ||
            videoUrl.contains(".m3u8", ignoreCase = true) ||
            protocol.contains("m3u8", ignoreCase = true) ||
            streamQuality?.isHlsManifest == true ||
            videoExt == "m3u8"

        val isDash = detectedMimeType == MimeTypes.APPLICATION_MPD ||
            cleanPath.endsWith(".mpd") ||
            videoUrl.contains(".mpd", ignoreCase = true) ||
            protocol.contains("dash", ignoreCase = true) ||
            videoExt == "mpd"

        val metadata = buildMediaMetadataForVideo(video)

        // 1. HLS (.m3u8 or Content-Type detected mpegurl)
        if (isHls) {
            return HlsMediaSource.Factory(httpFactory)
                .createMediaSource(
                    MediaItem.Builder()
                        .setUri(videoUrl)
                        .setMimeType(MimeTypes.APPLICATION_M3U8)
                        .apply {
                            if (subtitleConfigurations.isNotEmpty()) {
                                setSubtitleConfigurations(subtitleConfigurations)
                            }
                        }
                        .setMediaMetadata(metadata)
                        .build()
                )
        }

        // 2. DASH (.mpd or Content-Type detected dash+xml)
        if (isDash) {
            return DashMediaSource.Factory(httpFactory)
                .createMediaSource(
                    MediaItem.Builder()
                        .setUri(videoUrl)
                        .setMimeType(MimeTypes.APPLICATION_MPD)
                        .apply {
                            if (subtitleConfigurations.isNotEmpty()) {
                                setSubtitleConfigurations(subtitleConfigurations)
                            }
                        }
                        .setMediaMetadata(metadata)
                        .build()
                )
        }

        // 3. Direct Progressive Stream (.mp4, .mkv, .webm, .ts, or direct HTTP video URL)
        return ProgressiveMediaSource.Factory(httpFactory, buildExtractorsFactory())
            .createMediaSource(
                MediaItem.Builder()
                    .setUri(videoUrl)
                    .apply {
                        if (!detectedMimeType.isNullOrBlank()) {
                            setMimeType(detectedMimeType)
                        }
                        if (subtitleConfigurations.isNotEmpty()) {
                            setSubtitleConfigurations(subtitleConfigurations)
                        }
                    }
                    .setMediaMetadata(metadata)
                    .build()
            )
    }

    private fun rebuildPlayerAndResume(
        video: VideoItem,
        positionMs: Long,
        playWhenReady: Boolean,
        forceFreshSurfaceView: Boolean = false
    ) {
        cancelFirstFrameSurfaceWatchdog()
        lastVideoUsedSwDecoder = false
        lastVideoUsedCpuFfmpegSurface = false
        activeVideoDecoderName = null
        activeAudioDecoderName = null
        _hasRenderedFirstFrame.value = false

        val oldPlayer = _exoPlayerFlow.value
        val safePos = positionMs.coerceAtLeast(0L)
        val preservedPlaybackParameters = oldPlayer?.playbackParameters
            ?: PlaybackParameters(_playbackSpeed.value)
        val preservedSubSyncOffsetMs = _subtitleSyncOffsetMs.value
        val preservedSubSpeedMultiplier = _subtitleSpeedMultiplier.value
        val preservedSubtitlesEnabled = _subtitlesEnabled.value
        val preservedExternalSubtitleUri = currentExternalSubtitleUriString

        val preservedAudioPref = activeSessionAudioPref
            ?: captureCurrentlySelectedAudioFingerprint(oldPlayer)
            ?: if (prefs.globalSettings.rememberState.audioTrack) {
                prefs.getVideoAudioPreference(video.uri.toString())
            } else {
                null
            }
        pendingSavedAudioPref = preservedAudioPref
        isRebuildAudioRestore = preservedAudioPref != null
        hasRestoredSavedAudioTrackForCurrentMedia = false
        hasVerifiedAudioTrackForCurrentMedia = false

        val preservedSubtitlePref = captureCurrentlySelectedSubtitlePreference(
            player = oldPlayer,
            subtitlesEnabled = preservedSubtitlesEnabled,
            externalSubtitleUri = preservedExternalSubtitleUri
        ) ?: pendingSavedSubtitlePref
        pendingSavedSubtitlePref = preservedSubtitlePref
        hasRestoredSubtitlesForCurrentVideo = !preservedSubtitlesEnabled

        val existingSubConfigs = oldPlayer
            ?.currentMediaItem
            ?.localConfiguration
            ?.subtitleConfigurations
            .orEmpty()
        val preservedSubtitleConfigs = if (
            existingSubConfigs.isEmpty() &&
            preservedSubtitlesEnabled &&
            !preservedExternalSubtitleUri.isNullOrBlank() &&
            parsedExternalSubtitles.isEmpty()
        ) {
            runCatching { Uri.parse(preservedExternalSubtitleUri) }.getOrNull()?.let { parsedExtUri ->
                listOf(buildSubtitleConfigurationForUri(parsedExtUri))
            }.orEmpty()
        } else {
            existingSubConfigs
        }

        _currentPositionMs.value = safePos

        // Explicitly detach the current SurfaceView before releasing/rebuilding so Android's
        // Surface BufferQueue never hits a CPU/MediaCodec ownership conflict.
        detachSurfaceFromPlayer(oldPlayer)
        initializeExoPlayer(
            mode = _activeDecoder.value,
            useNetworkLoadControl = isRemoteNetworkLoadControlTarget(video, activeStreamQuality)
        )
        val player = _exoPlayerFlow.value ?: return
        _subtitleSyncOffsetMs.value = preservedSubSyncOffsetMs
        _subtitleSpeedMultiplier.value = preservedSubSpeedMultiplier
        applyNativeSubtitleTimingToPlayer(player)
        _subtitlesEnabled.value = preservedSubtitlesEnabled
        if (_isAudioTrackDisabled.value) {
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                .build()
        }
        if (!preservedSubtitlesEnabled) {
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
        } else {
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .build()
        }
        if (!OnyxFloatingPopupManager.isShowing) {
            val sv = boundSurfaceViewRef?.get()
            if (sv != null && sv.holder.surface?.isValid == true) {
                runCatching { player.setVideoSurfaceView(sv) }
            }
        }
        clearScrubbingStateAndTolerance(player)
        fastKeyframeScrubbingEnabled = prefs.globalSettings.fastKeyframeScrubbing
        if (safePos > 0L) {
            player.setSeekParameters(SeekParameters.EXACT)
            pendingRestorePreviousSyncAfterReady = true
        } else {
            player.setSeekParameters(preferredNonScrubSeekParameters())
            pendingRestorePreviousSyncAfterReady = false
        }
        clearPartialMkvTrackingState()
        val effectiveMimeType = resolveEffectiveLocalMimeType(video, detectedRemoteMimeType)
        val source = buildMediaSourceForVideo(
            video = video,
            streamQuality = activeStreamQuality,
            detectedMimeType = effectiveMimeType,
            subtitleConfigurations = preservedSubtitleConfigs
        )
        if (source != null) {
            player.setMediaSource(source, safePos)
        } else {
            val mediaItem = MediaItem.Builder()
                .setUri(video.uri)
                .setMediaId(video.uri.toString())
                .apply {
                    if (!effectiveMimeType.isNullOrBlank()) {
                        setMimeType(effectiveMimeType)
                    }
                    if (preservedSubtitleConfigs.isNotEmpty()) {
                        setSubtitleConfigurations(preservedSubtitleConfigs)
                    }
                }
                .setMediaMetadata(buildMediaMetadataForVideo(video))
                .build()
            player.setMediaItem(mediaItem, safePos)
        }
        warmLoadedVideoUri = video.uri
        _currentPositionMs.value = safePos
        _playbackSpeed.value = preservedPlaybackParameters.speed
        player.setPlaybackParameters(preservedPlaybackParameters)
        applyVolumeAndUltraSlowAudioGuard()
        OnyxPlayerCoordinator.registerActivePlayer(owner = this) {
            releaseForCoordinatorHandoff()
        }
        _playWhenReady.value = playWhenReady
        player.playWhenReady = playWhenReady
        player.prepare()
        pushCurrentAssVideoTime(positionMsOverride = safePos, forceImmediate = true)
        updateActiveSubtitleCue(safePos)
        syncMediaSessionForVideo(
            video,
            connectService = OnyxMediaSessionBridge.shouldKeepSessionAliveInForeground() ||
                OnyxMediaSessionBridge.isSessionAllowedNow()
        )
    }

    fun switchDecoder(newMode: DecoderMode) {
        sessionAutoSwFallbackActive = false
        hasAutoFallenBackToSoftwareVideo = false
        _activeDecoder.value = newMode
        prefs.defaultDecoderMode = newMode
        val current = _currentVideo.value ?: return
        val pos = _exoPlayerFlow.value?.currentPosition?.coerceAtLeast(0L) ?: 0L
        val wasPlaying = _isPlaying.value
        rebuildPlayerAndResume(
            video = current,
            positionMs = pos,
            playWhenReady = wasPlaying,
            forceFreshSurfaceView = true
        )
    }

    fun setMusicOnlyMode(enabled: Boolean) {
        _isMusicOnlyMode.value = enabled
        OnyxMediaSessionBridge.setMusicOnlyMode(enabled)
        if (!enabled && !OnyxMediaSessionBridge.shouldKeepSessionAliveInForeground()) {
            OnyxMediaSessionBridge.stopSessionService(
                context = context,
                owner = this,
                clearActivePlayer = false,
                keepForegroundSession = hasLoadedMediaItem()
            )
        }
    }

    fun showGlassToast(message: String, isCritical: Boolean = false) {
        if (!isCritical) {
            // Suppress non-essential snackbars; only show critical alerts (Locked/Unlocked/Screenshot)
            val lower = message.lowercase()
            val allowed = lower.contains("locked") ||
                lower.contains("unlocked") ||
                lower.contains("screenshot") ||
                lower.contains("press back again")
            if (!allowed) return
        }
        toastDismissJob?.cancel()
        _toastMessage.value = message
        toastDismissJob = scope.launch {
            delay(1_800L)
            _toastMessage.value = null
        }
    }

    fun dismissGlassToast() {
        toastDismissJob?.cancel()
        toastDismissJob = null
        _toastMessage.value = null
    }

    fun confirmResumeFromPrompt() {
        val pos = _pendingResumePromptPositionMs.value ?: return
        _pendingResumePromptPositionMs.value = null
        seekTo(pos, preferPreviousSync = false)
    }

    fun dismissResumePromptAndStartOver() {
        _pendingResumePromptPositionMs.value = null
        seekTo(0L, preferPreviousSync = false)
    }

    fun nudgeKeyframeRenderAtCurrentPosition() {
        val player = _exoPlayerFlow.value ?: return
        if (player.playbackState == Player.STATE_READY) {
            player.setSeekParameters(preferredNonScrubSeekParameters())
            player.seekTo(player.currentPosition.coerceAtLeast(0L))
        }
    }

    fun togglePlayPause() {
        val player = _exoPlayerFlow.value ?: return
        // Strictly key off playWhenReady (NEVER isPlaying, which is false during buffering/resume stalls)
        val willPlay = player.playbackState == Player.STATE_ENDED ||
            player.playbackState == Player.STATE_IDLE ||
            !player.playWhenReady
        if (willPlay) {
            play()
        } else {
            pause()
        }
    }

    fun pause() {
        _exoPlayerFlow.value?.let { player ->
            player.playWhenReady = false
            player.pause()
            _playWhenReady.value = false
            _isPlaying.value = false
            updateEffectivePlayingState(player)
        }
        syncExternalAudioPlayState(play = false)
        saveCurrentProgressSnapshot()
    }

    fun play() {
        _exoPlayerFlow.value?.let { player ->
            resetScrubTrackingFields()
            if (player.isScrubbingModeEnabled) {
                player.setScrubbingModeEnabled(false)
            }
            player.setSeekParameters(preferredNonScrubSeekParameters())
            if (player.playbackState == Player.STATE_IDLE) {
                player.prepare()
            } else if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
                syncExternalAudioSeek(0L)
            }
            player.play()
            _playWhenReady.value = true
            updateEffectivePlayingState(player)
            if (_currentVideo.value != null && !OnyxMediaSessionBridge.isSessionAllowedNow()) {
                OnyxMediaSessionBridge.ensureForegroundSession(
                    context = context,
                    owner = this,
                    player = player
                )
            }
        }
        syncExternalAudioPlayState(play = true)
    }

    fun enforceBackgroundPauseIfRequired(
        isBackgroundPlayEnabled: Boolean,
        isInPipMode: Boolean
    ) {
        if (!isBackgroundPlayEnabled && !_isMusicOnlyMode.value && !isInPipMode) {
            pause()
            OnyxMediaSessionBridge.releaseForegroundSession(owner = this)
        }
    }

    fun silenceImmediate() {
        _exoPlayerFlow.value?.playWhenReady = false
        syncExternalAudioPlayState(play = false)
    }

    fun stopAndClearAfterExit() {
        clearPendingInitialKeyframeResume()
        if (warmLoadedVideoUri != null || (_exoPlayerFlow.value?.mediaItemCount ?: 0) > 0) {
            saveCurrentProgressSnapshot()
        }
        stopPositionPolling()
        cancelSmoothSwitchAudioFadeImmediate()
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        restoreSleepFadeVolumeIfNeeded()
        _sleepTimerRemainingSec.value = null
        _sleepAtEndOfVideo.value = false
        clearAbRepeat(showToast = false)
        stopExternalAudioFallback()
        clearScrubbingStateAndTolerance(_exoPlayerFlow.value)
        _exoPlayerFlow.value?.let { player ->
            isStoppingMediaForCloseOrSwap = true
            try {
                if (player.isScrubbingModeEnabled) {
                    player.setScrubbingModeEnabled(false)
                }
                if (player.playWhenReady) {
                    player.playWhenReady = false
                }
                if (player.playbackState != Player.STATE_IDLE || player.mediaItemCount > 0) {
                    player.stop()
                    player.clearMediaItems()
                }
                detachSurfaceFromPlayer(player)
            } finally {
                isStoppingMediaForCloseOrSwap = false
            }
        }
        warmLoadedVideoUri = null
        OnyxPlayerCoordinator.unregisterActivePlayer(this)
        OnyxMediaSessionBridge.stopSessionService(context, owner = this, clearActivePlayer = false)
        pendingRemoteProbeJob?.cancel()
        pendingRemoteProbeJob = null
        clearPlaybackError()
        _isPlaying.value = false
        _isEffectivelyPlaying.value = false
    }

    private fun preferredNonScrubSeekParameters(): SeekParameters {
        if (isSoftwareAv1Active()) {
            return if (fastKeyframeScrubbingEnabled) {
                SeekParameters.CLOSEST_SYNC
            } else {
                SeekParameters.PREVIOUS_SYNC
            }
        }
        return if (fastKeyframeScrubbingEnabled) {
            SeekParameters.CLOSEST_SYNC
        } else {
            SeekParameters.EXACT
        }
    }

    private fun resetScrubTrackingFields() {
        isUserScrubbing = false
        isLiveScrubbingModeActive = false
        lastDispatchedScrubMs = -1L
        preScrubPositionMs = -1L
        playWhenReadyBeforeScrub = null
    }

    @OptIn(UnstableApi::class)
    private fun clearScrubbingStateAndTolerance(player: ExoPlayer?) {
        resetScrubTrackingFields()
        activeScrubbingToleranceFraction = null
        if (player != null) {
            runCatching {
                if (player.isScrubbingModeEnabled) {
                    player.setScrubbingModeEnabled(false)
                }
            }
            runCatching {
                applyScrubbingModeParametersIfChanged(player, null)
            }
        }
    }

    private fun isAbLoopBoundsActive(): Boolean {
        val a = _abLoopStartMs.value
        val b = _abLoopEndMs.value
        return a != null && b != null && b > a
    }

    /**
     * Resolves a seek target against the active A-B loop bounds.
     * - When only Point A is set or the loop is cleared, returns [targetPositionMs] unrestricted.
     * - When both Point A and Point B are active (`b > a`), positions inside `[a, b)` seek
     *   normally, while any out-of-bounds target (`< a` or `>= b`) snaps cleanly to `a`.
     */
    fun resolveAbLoopSeekTargetMs(targetPositionMs: Long): Long {
        val a = _abLoopStartMs.value
        val b = _abLoopEndMs.value
        if (a != null && b != null && b > a) {
            return if (targetPositionMs in a until b) targetPositionMs else a
        }
        return targetPositionMs
    }

    /**
     * When playing a partially downloaded local MKV/WebM via [PartialMkvSeekMap], clamps any seek
     * target beyond the currently downloaded safe frontier so scrubbing, tapping, or double-tap
     * skipping past what is on disk lands cleanly at the latest downloaded Cluster instead of EOF.
     * For all normal completed videos this is a zero-cost pass-through.
     */
    fun clampSeekTargetForPartialDownloadMs(targetPositionMs: Long): Long {
        val liveState = activePartialMkvHandle?.currentProgressState()
        val safeMax = when {
            liveState != null && liveState.isPartialFile -> liveState.safeMaxSeekTimeMs
            liveState != null && !liveState.isPartialFile -> return targetPositionMs
            else -> _partialSafeMaxSeekMs.value ?: return targetPositionMs
        }
        return targetPositionMs.coerceIn(0L, safeMax.coerceAtLeast(0L))
    }

    fun resolveEffectiveSeekTargetMs(targetPositionMs: Long): Long {
        val partialClamped = clampSeekTargetForPartialDownloadMs(targetPositionMs)
        return resolveAbLoopSeekTargetMs(partialClamped)
    }

    private fun clampLiveScrubPosition(positionMs: Long): Long {
        val playerDur = _exoPlayerFlow.value?.duration?.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
        val dur = if (playerDur > 0L) playerDur else _durationMs.value.takeIf { it > 0L } ?: 0L
        val bounded = if (dur > 0L) {
            val safeMaxMs = if (dur > 1_000L) (dur - 250L).coerceAtLeast(0L) else dur.coerceAtLeast(0L)
            positionMs.coerceIn(0L, safeMaxMs)
        } else {
            positionMs.coerceAtLeast(0L)
        }
        return clampSeekTargetForPartialDownloadMs(bounded)
    }

    @OptIn(UnstableApi::class)
    fun canUseLiveFullScreenScrubbing(): Boolean {
        val player = _exoPlayerFlow.value ?: return false
        if (!player.isCurrentMediaItemSeekable || player.isCurrentMediaItemLive) return false
        val dur = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: _durationMs.value
        if (dur <= 0L) return false
        val video = _currentVideo.value ?: return false
        if (isNetworkSource(video, activeStreamQuality)) return false
        val scheme = video.uri.scheme?.lowercase(Locale.ROOT)
        if (scheme == "http" || scheme == "https" || scheme == "rtsp" || scheme == "rtmp") {
            return false
        }
        return true
    }

    @OptIn(UnstableApi::class)
    private fun applyScrubbingModeParametersIfChanged(player: ExoPlayer, tolerance: Double?) {
        val nextParams = buildScrubbingModeParameters(tolerance)
        if (lastAppliedScrubbingPlayer === player && lastAppliedScrubbingParams == nextParams) {
            return
        }
        player.scrubbingModeParameters = nextParams
        lastAppliedScrubbingParams = nextParams
        lastAppliedScrubbingPlayer = player
    }

    @OptIn(UnstableApi::class)
    fun setScrubbingToleranceFraction(tolerance: Double?) {
        val sanitized = tolerance?.takeIf { it.isFinite() }?.coerceIn(0.0, 1.0)
        activeScrubbingToleranceFraction = sanitized
        val player = _exoPlayerFlow.value ?: return
        applyScrubbingModeParametersIfChanged(player, sanitized)
    }

    @OptIn(UnstableApi::class)
    fun startScrubbing(positionMs: Long, fractionalTolerance: Double? = null) {
        val player = _exoPlayerFlow.value ?: return
        val isInitialScrubStart = !isUserScrubbing
        if (isInitialScrubStart) {
            clearPendingInitialKeyframeResume()
            preScrubPositionMs = player.currentPosition.coerceAtLeast(0L)
            playWhenReadyBeforeScrub = player.playWhenReady
            isUserScrubbing = true
            OnyxAssSupport.pushImmediateAssVideoTime(activeAssHandler, -1L)
            lastDispatchedScrubMs = -1L
            stopPositionPolling()
            val frozenPlaying = !Util.shouldShowPlayButton(player)
            _isEffectivelyPlaying.value = frozenPlaying
            _isPlaying.value = frozenPlaying
            syncExternalAudioPlayState(play = false)

            // Sync non-scrub SeekParameters before entering scrubbing mode so scrubbing right
            // after playback init never gets stuck on initial PREVIOUS_SYNC.
            player.setSeekParameters(preferredNonScrubSeekParameters())
            setScrubbingToleranceFraction(fractionalTolerance)
            val liveSupported = canUseLiveFullScreenScrubbing()
            isLiveScrubbingModeActive = liveSupported
            if (liveSupported && !player.isScrubbingModeEnabled) {
                player.setScrubbingModeEnabled(true)
            }
        }
        if (isLiveScrubbingModeActive) {
            val resolved = resolveEffectiveSeekTargetMs(clampLiveScrubPosition(positionMs))
            lastDispatchedScrubMs = resolved
            val skipRedundantTouchDownSeek = isInitialScrubStart &&
                preScrubPositionMs >= 0L &&
                kotlin.math.abs(resolved - preScrubPositionMs) < 150L
            if (!skipRedundantTouchDownSeek) {
                player.seekTo(resolved)
            }
        }
    }

    @OptIn(UnstableApi::class)
    fun updateScrubbing(positionMs: Long) {
        if (!isUserScrubbing) {
            startScrubbing(positionMs, activeScrubbingToleranceFraction)
            return
        }
        if (!isLiveScrubbingModeActive) return
        val player = _exoPlayerFlow.value ?: return
        if (!player.isScrubbingModeEnabled) return
        val resolved = resolveEffectiveSeekTargetMs(clampLiveScrubPosition(positionMs))
        if (resolved == lastDispatchedScrubMs) return
        lastDispatchedScrubMs = resolved
        player.seekTo(resolved)
    }

    @OptIn(UnstableApi::class)
    fun stopScrubbing(
        positionMs: Long,
        canceled: Boolean = false,
        exactFinalSeek: Boolean = false
    ) {
        val player = _exoPlayerFlow.value
        val wasLiveScrubbing = isLiveScrubbingModeActive || (player?.isScrubbingModeEnabled == true)
        val prePos = preScrubPositionMs
        val prevDispatchedScrubMs = lastDispatchedScrubMs
        val wasPlayingBefore = playWhenReadyBeforeScrub ?: player?.playWhenReady ?: _playWhenReady.value
        resetScrubTrackingFields()

        val dur = player?.duration?.takeIf { it != C.TIME_UNSET && it > 0L }
            ?: _durationMs.value.takeIf { it > 0L }
            ?: 0L
        val safeMaxMs = if (dur > 1_000L) (dur - 250L).coerceAtLeast(0L) else dur.coerceAtLeast(0L)
        val bounded = if (dur > 0L) positionMs.coerceIn(0L, safeMaxMs) else positionMs.coerceAtLeast(0L)
        val abActive = isAbLoopBoundsActive()
        val finalPos = resolveEffectiveSeekTargetMs(bounded)
        val restorePos = if (prePos >= 0L) resolveEffectiveSeekTargetMs(prePos) else -1L

        if (player != null) {
            if (wasLiveScrubbing) {
                if (!canceled) {
                    if (abActive) {
                        lastAbLoopJumpRealtimeMs = android.os.SystemClock.elapsedRealtime()
                    }
                    if (fastKeyframeScrubbingEnabled) {
                        // Keep ScrubbingMode active through the final seek ONLY if finalPos was not
                        // already dispatched, then restore non-scrub SeekParameters and exit scrubbing
                        // mode so 4K playback resumes without a redundant decoder flush or jump.
                        if (finalPos != prevDispatchedScrubMs) {
                            player.seekTo(finalPos)
                        }
                        player.setSeekParameters(preferredNonScrubSeekParameters())
                        if (player.isScrubbingModeEnabled) {
                            player.setScrubbingModeEnabled(false)
                        }
                    } else {
                        player.setSeekParameters(preferredNonScrubSeekParameters())
                        if (player.isScrubbingModeEnabled) {
                            player.setScrubbingModeEnabled(false)
                        }
                        player.seekTo(finalPos)
                    }
                } else {
                    player.setSeekParameters(preferredNonScrubSeekParameters())
                    if (restorePos >= 0L) {
                        player.seekTo(restorePos)
                    }
                    if (player.isScrubbingModeEnabled) {
                        player.setScrubbingModeEnabled(false)
                    }
                }
            } else if (!canceled) {
                // Remote / non-live-scrubbing stream: seek cleanly once on release
                if (abActive) {
                    lastAbLoopJumpRealtimeMs = android.os.SystemClock.elapsedRealtime()
                }
                player.setSeekParameters(preferredNonScrubSeekParameters())
                player.seekTo(finalPos)
            }
            _playWhenReady.value = player.playWhenReady
            _playbackState.value = player.playbackState
            updateEffectivePlayingState(player)
            if (player.isPlaying || wasPlayingBefore) {
                startPositionPolling()
            }
            refreshPlayerStatsSnapshotNow()
        }

        // Reset cached tolerance without mutating player.scrubbingModeParameters mid-resync;
        // startScrubbing() always reapplies fractionalTolerance fresh before enabling scrub mode.
        activeScrubbingToleranceFraction = null

        if (!canceled) {
            syncExternalAudioSeek(finalPos)
            _currentPositionMs.value = finalPos
            updateActiveSubtitleCue(finalPos)
            pushCurrentAssVideoTime(positionMsOverride = finalPos, forceImmediate = true)
        } else {
            val settledPos = if (restorePos >= 0L) {
                restorePos
            } else {
                player?.currentPosition?.coerceAtLeast(0L) ?: _currentPositionMs.value
            }
            syncExternalAudioSeek(settledPos)
            _currentPositionMs.value = settledPos
            updateActiveSubtitleCue(settledPos)
            pushCurrentAssVideoTime(positionMsOverride = settledPos, forceImmediate = true)
        }
        syncExternalAudioPlayState(play = wasPlayingBefore)
    }

    @OptIn(UnstableApi::class)
    fun disableScrubbingMode() {
        if (isUserScrubbing) {
            val fallbackPos = preScrubPositionMs.takeIf { it >= 0L }
                ?: _exoPlayerFlow.value?.currentPosition?.coerceAtLeast(0L)
                ?: _currentPositionMs.value
            stopScrubbing(fallbackPos, canceled = true, exactFinalSeek = false)
            return
        }
        resetScrubTrackingFields()
        _exoPlayerFlow.value?.let { player ->
            if (player.isScrubbingModeEnabled) {
                player.setScrubbingModeEnabled(false)
            }
            player.setSeekParameters(preferredNonScrubSeekParameters())
            _playbackState.value = player.playbackState
            updateEffectivePlayingState(player)
            if (player.isPlaying) {
                startPositionPolling()
            }
            refreshPlayerStatsSnapshotNow()
        }
        setScrubbingToleranceFraction(null)
    }

    fun seekTo(positionMs: Long, preferPreviousSync: Boolean = false) {
        clearPendingInitialKeyframeResume()
        val dur = _durationMs.value
        val safeMaxMs = if (dur > 1_000L) (dur - 250L).coerceAtLeast(0L) else dur.coerceAtLeast(0L)
        val bounded = if (dur > 0L) positionMs.coerceIn(0L, safeMaxMs) else positionMs.coerceAtLeast(0L)
        val abActive = isAbLoopBoundsActive()
        val clamped = resolveEffectiveSeekTargetMs(bounded)
        lastRequestedSeekTargetMs = clamped
        if (dur > 5_000L && clamped < dur - 3_000L) {
            hasAttemptedNearEofRecovery = false
        }
        _currentPositionMs.value = clamped
        updateActiveSubtitleCue(clamped)
        pushCurrentAssVideoTime(positionMsOverride = clamped, forceImmediate = true)

        _exoPlayerFlow.value?.let { player ->
            resetScrubTrackingFields()
            if (player.isScrubbingModeEnabled) {
                player.setScrubbingModeEnabled(false)
            }
            if (abActive) {
                lastAbLoopJumpRealtimeMs = android.os.SystemClock.elapsedRealtime()
                player.setSeekParameters(SeekParameters.EXACT)
                try {
                    player.seekTo(clamped)
                } finally {
                    player.setSeekParameters(preferredNonScrubSeekParameters())
                }
            } else {
                val seekParams = when {
                    isSoftwareAv1Active() -> if (preferPreviousSync || !fastKeyframeScrubbingEnabled) {
                        SeekParameters.PREVIOUS_SYNC
                    } else {
                        SeekParameters.CLOSEST_SYNC
                    }
                    !fastKeyframeScrubbingEnabled -> SeekParameters.EXACT
                    preferPreviousSync -> SeekParameters.PREVIOUS_SYNC
                    else -> SeekParameters.CLOSEST_SYNC
                }
                player.setSeekParameters(seekParams)
                player.seekTo(clamped)
            }
        }
        syncExternalAudioSeek(clamped)
    }

    /**
     * Single direct keyframe seek for quick (<350ms) horizontal screen flicks.
     * Never toggles ScrubbingMode or tears down the audio renderer.
     */
    fun seekQuickSwipe(positionMs: Long, preferPreviousSync: Boolean = false) {
        clearPendingInitialKeyframeResume()
        val dur = _durationMs.value
        val safeMaxMs = if (dur > 1_000L) (dur - 250L).coerceAtLeast(0L) else dur.coerceAtLeast(0L)
        val bounded = if (dur > 0L) positionMs.coerceIn(0L, safeMaxMs) else positionMs.coerceAtLeast(0L)
        val abActive = isAbLoopBoundsActive()
        val clamped = resolveEffectiveSeekTargetMs(bounded)
        lastRequestedSeekTargetMs = clamped
        if (dur > 5_000L && clamped < dur - 3_000L) {
            hasAttemptedNearEofRecovery = false
        }
        _currentPositionMs.value = clamped
        updateActiveSubtitleCue(clamped)
        pushCurrentAssVideoTime(positionMsOverride = clamped, forceImmediate = true)

        _exoPlayerFlow.value?.let { player ->
            if (abActive) {
                lastAbLoopJumpRealtimeMs = android.os.SystemClock.elapsedRealtime()
                player.setSeekParameters(SeekParameters.EXACT)
                try {
                    player.seekTo(clamped)
                } finally {
                    player.setSeekParameters(preferredNonScrubSeekParameters())
                }
            } else {
                val seekParams = when {
                    !fastKeyframeScrubbingEnabled -> preferredNonScrubSeekParameters()
                    preferPreviousSync -> SeekParameters.PREVIOUS_SYNC
                    else -> SeekParameters.CLOSEST_SYNC
                }
                player.setSeekParameters(seekParams)
                player.seekTo(clamped)
            }
        }
        syncExternalAudioSeek(clamped)
    }

    fun seekRelative(deltaMs: Long) {
        val basePosMs = _exoPlayerFlow.value?.currentPosition?.takeIf { it >= 0L }
            ?: _currentPositionMs.value
        seekTo(
            positionMs = basePosMs + deltaMs,
            preferPreviousSync = deltaMs < 0L
        )
    }

    fun seekToChapter(chapter: VideoChapter) {
        seekTo(
            positionMs = chapter.startMs.coerceAtLeast(0L),
            preferPreviousSync = true
        )
    }

    fun seekToPreviousChapter(): VideoChapter? {
        val list = _chapters.value
        if (list.isEmpty()) return null
        val livePos = _exoPlayerFlow.value?.currentPosition?.takeIf { it >= 0L } ?: _currentPositionMs.value
        var activeIdx = 0
        for (i in list.indices) {
            if (livePos >= list[i].startMs) activeIdx = i else break
        }
        val active = list[activeIdx]
        val target = if (activeIdx > 0 && (livePos - active.startMs) <= 3_000L) {
            list[activeIdx - 1]
        } else {
            active
        }
        seekToChapter(target)
        return target
    }

    fun seekToNextChapter(): VideoChapter? {
        val list = _chapters.value
        if (list.isEmpty()) return null
        val livePos = _exoPlayerFlow.value?.currentPosition?.takeIf { it >= 0L } ?: _currentPositionMs.value
        var activeIdx = 0
        for (i in list.indices) {
            if (livePos >= list[i].startMs) activeIdx = i else break
        }
        val nextIdx = activeIdx + 1
        if (nextIdx >= list.size) return null
        val target = list[nextIdx]
        seekToChapter(target)
        return target
    }

    fun setStatsForNerdsEnabled(enabled: Boolean) {
        if (_statsForNerdsEnabled.value == enabled && (!enabled || statsPollerJob?.isActive == true)) {
            return
        }
        _statsForNerdsEnabled.value = enabled
        statsPollerJob?.cancel()
        statsPollerJob = null
        if (enabled) {
            if (!isUserScrubbing) {
                _playerStatsSnapshot.value = buildPlayerStatsSnapshot(_exoPlayerFlow.value)
            }
            statsPollerJob = scope.launch {
                while (_statsForNerdsEnabled.value) {
                    delay(1_000L)
                    if (!_statsForNerdsEnabled.value) break
                    if (!isUserScrubbing) {
                        _playerStatsSnapshot.value = buildPlayerStatsSnapshot(_exoPlayerFlow.value)
                    }
                }
            }
        }
    }

    fun toggleStatsForNerds() {
        setStatsForNerdsEnabled(!_statsForNerdsEnabled.value)
    }

    private fun refreshPlayerStatsSnapshotNow() {
        if (_statsForNerdsEnabled.value && !isUserScrubbing) {
            _playerStatsSnapshot.value = buildPlayerStatsSnapshot(_exoPlayerFlow.value)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val rounded = quantizePlaybackSpeed(speed)
        baseUserPlaybackSpeed = rounded
        val rem = prefs.globalSettings.rememberState
        if (rem.playbackSpeedPerVideo) {
            _currentVideo.value?.uri?.toString()?.let { uriStr ->
                prefs.setVideoPlaybackSpeed(uriStr, rounded)
            }
        } else if (rem.playbackSpeedPerFolder) {
            _currentVideo.value?.let { current ->
                resolvePublicFolderSpeedKey(current)?.let { folderKey ->
                    prefs.setFolderPlaybackSpeed(folderKey, rounded)
                }
            }
        } else if (rem.playbackSpeedAllVideos) {
            prefs.globalPlaybackSpeed = rounded
        }
        if (!isSpeedHoldActive) {
            _playbackSpeed.value = rounded
            _exoPlayerFlow.value?.setPlaybackParameters(PlaybackParameters(rounded))
            applyVolumeAndUltraSlowAudioGuard()
        }
    }

    fun setSpeedHold(active: Boolean, multiplier: Float) {
        isSpeedHoldActive = active
        val target = if (active) multiplier.coerceIn(0.1f, 5.0f) else baseUserPlaybackSpeed
        _playbackSpeed.value = target
        _exoPlayerFlow.value?.setPlaybackParameters(PlaybackParameters(target))
        applyVolumeAndUltraSlowAudioGuard()
    }

    /**
     * Smooth Switch Audio Fade: applies a brief, silky volume dip-and-ramp envelope across
     * Fullscreen <-> PiP <-> Background Audio transitions so there are zero harsh pops or clicks.
     */
    fun triggerSmoothSwitchAudioFade(
        dipDurationMs: Long = 70L,
        holdDurationMs: Long = 35L,
        recoverDurationMs: Long = 220L
    ) {
        if (!prefs.globalSettings.smoothSwitchAudioFade) return
        if (_isMuted.value || _isAudioTrackDisabled.value) return
        val player = _exoPlayerFlow.value ?: return
        if (!player.playWhenReady && !player.isPlaying) return

        smoothSwitchFadeJob?.cancel()
        smoothSwitchFadeJob = scope.launch {
            try {
                val minScale = 0.22f
                val stepMs = 16L
                val dipSteps = (dipDurationMs / stepMs).toInt().coerceAtLeast(2)
                for (i in 1..dipSteps) {
                    val t = i.toFloat() / dipSteps.toFloat()
                    val eased = 1f - (1f - t) * (1f - t)
                    transitionVolumeScale = 1f - (1f - minScale) * eased
                    applyVolumeAndUltraSlowAudioGuard()
                    delay(stepMs)
                }
                transitionVolumeScale = minScale
                applyVolumeAndUltraSlowAudioGuard()
                if (holdDurationMs > 0L) {
                    delay(holdDurationMs)
                }
                val recoverSteps = (recoverDurationMs / stepMs).toInt().coerceAtLeast(4)
                for (i in 1..recoverSteps) {
                    val t = i.toFloat() / recoverSteps.toFloat()
                    val eased = t * t * (3f - 2f * t)
                    transitionVolumeScale = minScale + (1f - minScale) * eased
                    applyVolumeAndUltraSlowAudioGuard()
                    delay(stepMs)
                }
            } finally {
                transitionVolumeScale = 1.0f
                applyVolumeAndUltraSlowAudioGuard()
            }
        }
    }

    private fun cancelSmoothSwitchAudioFadeImmediate() {
        smoothSwitchFadeJob?.cancel()
        smoothSwitchFadeJob = null
        if (transitionVolumeScale != 1.0f) {
            transitionVolumeScale = 1.0f
            applyVolumeAndUltraSlowAudioGuard()
        }
    }

    private fun applyVolumeAndUltraSlowAudioGuard() {
        val player = _exoPlayerFlow.value
        val isUltraSlow = _playbackSpeed.value < 0.25f
        val fadeScale = transitionVolumeScale.coerceIn(0f, 1.0f)
        val effectivePlayerVol = when {
            externalAudioActive -> 0f
            _isAudioTrackDisabled.value -> 0f
            _isMuted.value -> 0f
            isUltraSlow -> 0f
            else -> (_virtualVolume.value.coerceIn(0f, 1.0f) * fadeScale).coerceIn(0f, 1.0f)
        }
        player?.volume = effectivePlayerVol
        applyAudioEffectsGain()

        if (externalAudioActive) {
            val extVol = if (_isMuted.value || _isAudioTrackDisabled.value || isUltraSlow) {
                0f
            } else {
                (_virtualVolume.value.coerceIn(0f, 1.0f) * fadeScale).coerceIn(0f, 1.0f)
            }
            try {
                externalAudioPlayer?.setVolume(extVol, extVol)
                if (!isUltraSlow && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    externalAudioPlayer?.let { mp ->
                        mp.playbackParams = mp.playbackParams.setSpeed(_playbackSpeed.value)
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Spec 9: Remember Last-Played Aspect Ratio Separately for Landscape vs. Portrait (gated by Remember State).
     */
    fun applyOrientationAspectRatio(isLandscape: Boolean) {
        lastKnownIsLandscape = isLandscape
        _aspectRatioMode.value = if (prefs.globalSettings.rememberState.aspectRatio) {
            prefs.getOrientationAspectRatio(isLandscape)
        } else {
            AspectRatioMode.FIT
        }
    }

    /**
     * Spec 9 & Spec 10: Cycle strictly through enabled aspect ratios from `Settings -> Player & Gestures`
     * and save the choice to the active orientation's preference when Remember State -> Aspect Ratio is ON.
     */
    fun cycleAspectRatio(isLandscape: Boolean = lastKnownIsLandscape): AspectRatioMode {
        lastKnownIsLandscape = isLandscape
        val enabledSet = prefs.globalSettings.enabledAspectRatios
        val enabledModes = AspectRatioMode.entries.filter {
            enabledSet.contains(it.label) || enabledSet.contains(it.name)
        }.ifEmpty { listOf(AspectRatioMode.FIT) }

        val currentIdx = enabledModes.indexOf(_aspectRatioMode.value)
        val next = if (currentIdx >= 0) {
            enabledModes[(currentIdx + 1) % enabledModes.size]
        } else {
            enabledModes.first()
        }
        _aspectRatioMode.value = next
        if (prefs.globalSettings.rememberState.aspectRatio) {
            prefs.setOrientationAspectRatio(isLandscape, next)
        }
        return next
    }

    fun setAspectRatioMode(mode: AspectRatioMode, isLandscape: Boolean = lastKnownIsLandscape) {
        lastKnownIsLandscape = isLandscape
        _aspectRatioMode.value = mode
        if (prefs.globalSettings.rememberState.aspectRatio) {
            prefs.setOrientationAspectRatio(isLandscape, mode)
        }
    }

    /**
     * Spec 4: Gapless, Zero-Jitter Video Looping (Repeat Mode).
     * Binds Loop toggle directly to `exoPlayer.repeatMode = Player.REPEAT_MODE_ONE` and `pauseAtEndOfMediaItems = false`.
     */
    fun cycleLoopMode(): LoopMode {
        val modes = LoopMode.entries
        val next = modes[(_loopMode.value.ordinal + 1) % modes.size]
        _loopMode.value = next
        if (prefs.globalSettings.rememberState.loopMode) {
            prefs.savedLoopMode = next
        }
        _exoPlayerFlow.value?.let { player ->
            player.pauseAtEndOfMediaItems = false
            player.repeatMode = if (next == LoopMode.LOOP_ONE) {
                Player.REPEAT_MODE_ONE
            } else {
                Player.REPEAT_MODE_OFF
            }
        }
        return next
    }

    fun toggleShuffle(): Boolean {
        val next = !_isShuffleEnabled.value
        _isShuffleEnabled.value = next
        if (prefs.globalSettings.rememberState.shuffle) {
            prefs.savedShuffleEnabled = next
        }
        val queue = _playlistQueue.value
        val currentUri = _currentVideo.value?.uri
        val currentIdx = queue.indexOfFirst { it.uri == currentUri }
        shuffleTracker.onShuffleToggled(
            enabled = next,
            queueKeys = queue.map { it.uri.toString() },
            currentIdx = currentIdx
        )
        return next
    }

    fun toggleMute(): Boolean {
        val next = !_isMuted.value
        _isMuted.value = next
        if (prefs.globalSettings.rememberState.mute) {
            prefs.savedMuteEnabled = next
        }
        applyVolumeAndUltraSlowAudioGuard()
        return next
    }

    fun setVirtualVolume(volume: Float) {
        val maxAllowed = if (_isVolumeBoostEnabled.value) 2.0f else 1.0f
        val clamped = volume.coerceIn(0f, maxAllowed)
        _virtualVolume.value = clamped
        val nowMuted = (clamped <= 0.001f)
        _isMuted.value = nowMuted
        if (prefs.globalSettings.rememberState.mute) {
            prefs.savedMuteEnabled = nowMuted
        }
        prefs.virtualVolume = clamped

        // Point 6: Throttle synchronous Binder IPC `audioManager.setStreamVolume` so it ONLY fires
        // when the integer hardware volume step actually changes — eliminating 144Hz drag stutter.
        val maxHw = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val hwFraction = clamped.coerceAtMost(1.0f)
        val targetHwIndex = (hwFraction * maxHw).roundToInt().coerceIn(0, maxHw)
        if (targetHwIndex != lastAppliedVolumeStepInt) {
            lastAppliedVolumeStepInt = targetHwIndex
            try {
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetHwIndex, 0)
            } catch (_: SecurityException) {
            }
        }

        applyVolumeAndUltraSlowAudioGuard()
        applyAudioEffectsGain()
    }

    fun syncWithSystemVolume(forceEvenIfBoosted: Boolean = false) {
        val hwFraction = readHardwareMusicVolumeFraction()
        val maxHw = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        lastAppliedVolumeStepInt = (hwFraction * maxHw).roundToInt().coerceIn(0, maxHw)
        if (forceEvenIfBoosted || _virtualVolume.value <= 1.0f || hwFraction < 1.0f) {
            _virtualVolume.value = hwFraction
            val keepPersistedMute = prefs.globalSettings.rememberState.mute && prefs.savedMuteEnabled
            _isMuted.value = if (keepPersistedMute) true else (hwFraction <= 0.001f)
            applyVolumeAndUltraSlowAudioGuard()
            applyAudioEffectsGain()
        }
    }

    fun toggleVolumeBoostEnabled(enabled: Boolean) {
        _isVolumeBoostEnabled.value = enabled
        prefs.volumeBoostEnabled = enabled
        if (!enabled && _virtualVolume.value > 1.0f) {
            setVirtualVolume(1.0f)
        } else {
            applyAudioEffectsGain()
        }
    }

    fun toggleDialogueDrc(enabled: Boolean) {
        _dialogueDrcEnabled.value = enabled
        prefs.dialogueDrcEnabled = enabled
        applyAudioEffectsGain()
    }

    fun setAudioTrackDisabled(disabled: Boolean) {
        _isAudioTrackDisabled.value = disabled
        val player = _exoPlayerFlow.value
        if (player != null) {
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, disabled)
                .build()
        }
        applyVolumeAndUltraSlowAudioGuard()
    }

    fun toggleSwAudioPreferred(enabled: Boolean) {
        _swAudioPreferred.value = enabled
        prefs.swAudioPreferred = enabled
        val current = _currentVideo.value ?: return
        val pos = _exoPlayerFlow.value?.currentPosition?.coerceAtLeast(0L) ?: 0L
        rebuildPlayerAndResume(current, pos, _isPlaying.value)
    }

    fun loadExternalAudioFile(uri: Uri) {
        val name = uri.lastPathSegment?.substringAfterLast('/') ?: "External_Audio"
        _externalAudioName.value = name
        startExternalAudioFallback(uri, _currentPositionMs.value)
    }

    fun clearExternalAudioFile() {
        _externalAudioName.value = null
        stopExternalAudioFallback()
        applyVolumeAndUltraSlowAudioGuard()
    }

    fun setStereoMode(mode: StereoMode) {
        if (_stereoMode.value == mode) return
        val processor = activeAudioProcessor
        val channelCount = maxOf(lastDetectedAudioChannelCount, processor?.lastConfiguredInputChannels ?: 0)
        val prevRequired = processor?.requiresProcessing(channelCount) ?: false
        _stereoMode.value = mode
        prefs.stereoMode = mode
        if (processor != null) {
            processor.stereoMode = mode
            val nextRequired = processor.requiresProcessing(channelCount)
            if (channelCount >= 2 && prevRequired != nextRequired) {
                val current = _currentVideo.value
                if (current != null && hasLoadedMediaItem()) {
                    val pos = _exoPlayerFlow.value?.currentPosition?.coerceAtLeast(0L) ?: _currentPositionMs.value
                    val wasPlaying = _exoPlayerFlow.value?.playWhenReady ?: _playWhenReady.value
                    rebuildPlayerAndResume(
                        video = current,
                        positionMs = pos,
                        playWhenReady = wasPlaying,
                        forceFreshSurfaceView = false
                    )
                }
            }
        }
    }

    fun adjustAudioSyncOffset(deltaMs: Long) {
        val next = (_audioSyncOffsetMs.value + deltaMs).coerceIn(-5_000L, 5_000L)
        _audioSyncOffsetMs.value = next
        prefs.audioSyncOffsetMs = next
    }

    fun resetAudioSyncOffset() {
        _audioSyncOffsetMs.value = 0L
        prefs.audioSyncOffsetMs = 0L
    }

    fun toggleAvSync(enabled: Boolean) {
        _avSyncEnabled.value = enabled
        prefs.avSyncEnabled = enabled
    }

    fun toggleSubtitlesEnabled(enabled: Boolean) {
        _subtitlesEnabled.value = enabled
        if (!enabled) {
            _activeBitmapCues.value = emptyList()
        } else {
            recomputeActiveBitmapCuesFromCache()
        }
        hasRestoredSubtitlesForCurrentVideo = true
        val player = _exoPlayerFlow.value
        if (player != null) {
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
                .build()
        }
        val videoKey = _currentVideo.value?.uri?.toString()
        if (!videoKey.isNullOrBlank()) {
            if (!enabled) {
                pendingSavedSubtitlePref = SavedVideoSubtitlePreference(
                    enabled = false,
                    mode = SavedSubtitleMode.OFF
                )
                prefs.saveVideoSubtitlePreference(videoKey, pendingSavedSubtitlePref!!)
            } else {
                val extUri = currentExternalSubtitleUriString
                if (!extUri.isNullOrBlank()) {
                    val pref = SavedVideoSubtitlePreference(
                        enabled = true,
                        mode = SavedSubtitleMode.EXTERNAL,
                        externalUri = extUri
                    )
                    pendingSavedSubtitlePref = pref
                    prefs.saveVideoSubtitlePreference(videoKey, pref)
                } else {
                    val selectedTrack = _subtitleTracks.value.firstOrNull { it.isSelected }
                        ?: _subtitleTracks.value.firstOrNull()
                    val pref = SavedVideoSubtitlePreference(
                        enabled = true,
                        mode = SavedSubtitleMode.EMBEDDED,
                        trackId = selectedTrack?.formatId,
                        trackLang = selectedTrack?.rawLanguage,
                        trackLabel = selectedTrack?.rawLabel,
                        trackIndex = selectedTrack?.textTrackIndex ?: -1
                    )
                    pendingSavedSubtitlePref = pref
                    prefs.saveVideoSubtitlePreference(videoKey, pref)
                }
            }
        }
        refreshActiveAssTrackFlag(player?.currentTracks)
        updateActiveSubtitleCue(_currentPositionMs.value)
        pushCurrentAssVideoTime(forceImmediate = true)
    }

    private fun autoLoadMatchingSidecarSubtitle(video: VideoItem) {
        val videoPath = video.path
        if (videoPath.isBlank()) return
        val expectedVideoUri = video.uri
        val initialFrameSignal = _firstFrameRenderedSignal.value
        scope.launch(Dispatchers.IO) {
            // Wait for the first rendered frame (max 1500ms) so sibling file checks never compete with Frame 1 decode
            if (!_hasRenderedFirstFrame.value) {
                withTimeoutOrNull(1_500L) {
                    _firstFrameRenderedSignal.first { it > initialFrameSignal }
                }
            }
            val sidecar = withTimeoutOrNull(400L) {
                val videoFile = File(videoPath)
                val parent = videoFile.parentFile ?: return@withTimeoutOrNull null
                val baseName = videoFile.nameWithoutExtension
                if (baseName.isBlank()) return@withTimeoutOrNull null
                listOf("srt", "vtt", "ass", "ssa")
                    .asSequence()
                    .map { ext -> File(parent, "$baseName.$ext") }
                    .firstOrNull { it.exists() && it.isFile && it.canRead() }
            } ?: return@launch
            withContext(Dispatchers.Main) {
                if (_currentVideo.value?.uri == expectedVideoUri &&
                    currentExternalSubtitleUriString == null &&
                    _subtitlesEnabled.value
                ) {
                    loadExternalSubtitleFile(Uri.fromFile(sidecar), persistSelection = false)
                }
            }
        }
    }

    fun loadExternalSubtitleFile(uri: Uri, persistSelection: Boolean = true) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {
        }
        val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Subtitles.srt"
        val targetVideoUri = _currentVideo.value?.uri
        currentExternalSubtitleUriString = uri.toString()
        _externalSubtitleName.value = name
        _subtitlesEnabled.value = true
        _exoPlayerFlow.value?.let { player ->
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .build()
        }
        if (persistSelection && _currentVideo.value?.isExternalIntent != true) {
            hasRestoredSubtitlesForCurrentVideo = true
            val videoKey = _currentVideo.value?.uri?.toString()
            if (!videoKey.isNullOrBlank()) {
                val pref = SavedVideoSubtitlePreference(
                    enabled = true,
                    mode = SavedSubtitleMode.EXTERNAL,
                    externalUri = uri.toString()
                )
                pendingSavedSubtitlePref = pref
                prefs.saveVideoSubtitlePreference(videoKey, pref)
                OnyxSubtitleTagResolver.resolveExternalTag(uri.toString(), name)?.let { tag ->
                    onManualSubtitleTagChanged?.invoke(videoKey, tag)
                }
            }
        }
        scope.launch(Dispatchers.IO) {
            val normalizedUri = normalizeSubtitleToUtf8Uri(context, uri)
            val cues = parseSrtOrVttSubtitleFile(normalizedUri)
            val isAssFormat = normalizedUri.toString().lowercase().let {
                it.endsWith(".ass") || it.endsWith(".ssa")
            }
            withContext(Dispatchers.Main) {
                if (targetVideoUri != null && _currentVideo.value?.uri != targetVideoUri) return@withContext
                parsedExternalSubtitles = cues
                if (cues.isNotEmpty()) {
                    _activeBitmapCues.value = emptyList()
                    _isActiveAssTrackRenderedByLibass.value = false
                    OnyxAssSupport.pushImmediateAssVideoTime(activeAssHandler, -1L)
                }
                if (cues.isEmpty() || isAssFormat) {
                    val player = _exoPlayerFlow.value
                    val currentMediaItem = player?.currentMediaItem
                    val alreadyAttached = currentMediaItem?.localConfiguration?.subtitleConfigurations
                        .orEmpty()
                        .any { it.uri == normalizedUri || it.uri == uri }
                    if (player != null && currentMediaItem != null && !alreadyAttached) {
                        val resumePos = player.currentPosition.takeIf { it > 0L }
                            ?: _currentPositionMs.value.coerceAtLeast(0L)
                        val wasPlaying = player.playWhenReady
                        val subConfig = buildSubtitleConfigurationForUri(normalizedUri)
                        val updatedItem = currentMediaItem.buildUpon()
                            .setSubtitleConfigurations(listOf(subConfig))
                            .build()
                        if (resumePos > 0L) {
                            pendingRestorePreviousSyncAfterReady = true
                            player.setSeekParameters(SeekParameters.PREVIOUS_SYNC)
                        }
                        player.setMediaItem(updatedItem, resumePos)
                        player.prepare()
                        player.playWhenReady = wasPlaying
                    }
                }
                updateActiveSubtitleCue(_currentPositionMs.value)
            }
        }
    }

    /**
     * Hot-attaches a downloaded online subtitle (.srt) as a MediaItem.SubtitleConfiguration on the
     * active MediaItem (preserving any existing external subtitle configurations), seamlessly
     * re-preparing at the exact current playback position and play/pause state, and persisting the
     * subtitle in the video's remembered subtitle preference.
     */
    fun attachOnlineSubtitleFile(
        uri: Uri,
        displayLabel: String,
        language: String? = null,
        persistSelection: Boolean = true
    ) {
        val cleanLabel = displayLabel.trim().ifEmpty {
            uri.lastPathSegment?.substringAfterLast('/') ?: "Online Subtitle.srt"
        }
        val cleanLang = language?.trim()?.takeIf { it.isNotEmpty() }
        val targetVideoUri = _currentVideo.value?.uri

        currentExternalSubtitleUriString = uri.toString()
        _externalSubtitleName.value = cleanLabel
        _subtitlesEnabled.value = true

        if (persistSelection) {
            hasRestoredSubtitlesForCurrentVideo = true
            val videoKey = _currentVideo.value?.uri?.toString()
            if (!videoKey.isNullOrBlank()) {
                val pref = SavedVideoSubtitlePreference(
                    enabled = true,
                    mode = SavedSubtitleMode.EXTERNAL,
                    trackLang = cleanLang,
                    trackLabel = cleanLabel,
                    externalUri = uri.toString()
                )
                pendingSavedSubtitlePref = pref
                prefs.saveVideoSubtitlePreference(videoKey, pref)
                OnyxSubtitleTagResolver.resolveExternalTag(uri.toString(), cleanLabel)?.let { tag ->
                    onManualSubtitleTagChanged?.invoke(videoKey, tag)
                }
            }
        }

        scope.launch(Dispatchers.IO) {
            val normalizedUri = normalizeSubtitleToUtf8Uri(context, uri)
            val cues = parseSrtOrVttSubtitleFile(normalizedUri)
            withContext(Dispatchers.Main) {
                if (targetVideoUri != null && _currentVideo.value?.uri != targetVideoUri) return@withContext
                parsedExternalSubtitles = cues
                if (cues.isNotEmpty()) {
                    _activeBitmapCues.value = emptyList()
                    _isActiveAssTrackRenderedByLibass.value = false
                    OnyxAssSupport.pushImmediateAssVideoTime(activeAssHandler, -1L)
                }

                val player = _exoPlayerFlow.value
                val currentMediaItem = player?.currentMediaItem
                if (player != null && currentMediaItem != null) {
                    val resumePos = player.currentPosition.takeIf { it > 0L }
                        ?: _currentPositionMs.value.coerceAtLeast(0L)
                    val wasPlaying = player.playWhenReady
                    val subConfig = buildSubtitleConfigurationForUri(
                        uri = normalizedUri,
                        overrideLabel = cleanLabel,
                        overrideLanguage = cleanLang
                    )
                    val existingConfigs = currentMediaItem.localConfiguration?.subtitleConfigurations
                        .orEmpty()
                        .filterNot { it.uri == normalizedUri || it.uri == uri }
                    val mergedConfigs = existingConfigs + subConfig
                    val updatedItem = currentMediaItem.buildUpon()
                        .setSubtitleConfigurations(mergedConfigs)
                        .build()

                    player.trackSelectionParameters = player.trackSelectionParameters
                        .buildUpon()
                        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        .build()
                    if (resumePos > 0L) {
                        pendingRestorePreviousSyncAfterReady = true
                        player.setSeekParameters(SeekParameters.PREVIOUS_SYNC)
                    }
                    player.setMediaItem(updatedItem, resumePos)
                    player.prepare()
                    player.playWhenReady = wasPlaying
                    _currentPositionMs.value = resumePos
                    updateActiveSubtitleCue(resumePos)
                } else {
                    updateActiveSubtitleCue(_currentPositionMs.value)
                }
                showGlassToast("Subtitle loaded")
            }
        }
    }

    private fun canReadContentUri(uri: Uri): Boolean {
        if (uri.scheme.equals("file", ignoreCase = true)) {
            val path = uri.path ?: return false
            val f = File(path)
            return f.exists() && f.canRead()
        }
        return try {
            context.contentResolver.openInputStream(uri)?.use { true } ?: false
        } catch (_: Exception) {
            false
        }
    }

    private fun buildSubtitleConfigurationForUri(
        uri: Uri,
        overrideLabel: String? = null,
        overrideLanguage: String? = null
    ): MediaItem.SubtitleConfiguration {
        val path = uri.toString().lowercase()
        val mimeType = when {
            path.endsWith(".vtt") -> MimeTypes.TEXT_VTT
            path.endsWith(".ass") || path.endsWith(".ssa") -> MimeTypes.TEXT_SSA
            else -> MimeTypes.APPLICATION_SUBRIP
        }
        val label = overrideLabel?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "External Subtitle"
        val builder = MediaItem.SubtitleConfiguration.Builder(uri)
            .setMimeType(mimeType)
            .setLabel(label)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
        if (!overrideLanguage.isNullOrBlank()) {
            builder.setLanguage(overrideLanguage)
        }
        return builder.build()
    }

    private fun maybeRestoreSavedSubtitleTrack(tracks: Tracks) {
        if (hasRestoredSubtitlesForCurrentVideo) return
        val saved = pendingSavedSubtitlePref ?: return
        val player = _exoPlayerFlow.value ?: return

        if (!saved.enabled || saved.mode == SavedSubtitleMode.OFF) {
            _subtitlesEnabled.value = false
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
            hasRestoredSubtitlesForCurrentVideo = true
            return
        }

        data class CandidateTextTrack(
            val group: Tracks.Group,
            val trackIndex: Int,
            val format: Format,
            val sequentialTextIndex: Int
        )

        val textCandidates = mutableListOf<CandidateTextTrack>()
        var seqIdx = 0
        tracks.groups.forEach { group ->
            if (group.type == C.TRACK_TYPE_TEXT) {
                for (tIdx in 0 until group.length) {
                    textCandidates.add(
                        CandidateTextTrack(
                            group = group,
                            trackIndex = tIdx,
                            format = group.getTrackFormat(tIdx),
                            sequentialTextIndex = seqIdx++
                        )
                    )
                }
            }
        }
        if (textCandidates.isEmpty()) return

        val matched: CandidateTextTrack? = when (saved.mode) {
            SavedSubtitleMode.EXTERNAL -> {
                val extLabel = saved.externalUri?.substringAfterLast('/')
                textCandidates.firstOrNull { candidate ->
                    !extLabel.isNullOrBlank() &&
                        candidate.format.label?.equals(extLabel, ignoreCase = true) == true
                } ?: textCandidates.lastOrNull()
            }
            SavedSubtitleMode.EMBEDDED -> {
                // Priority 1: exact format.id
                val byId = saved.trackId?.takeIf { it.isNotBlank() }?.let { savedId ->
                    textCandidates.firstOrNull { it.format.id == savedId }
                }
                // Priority 2: exact language + label
                val byLangLabel = if (byId == null && (!saved.trackLang.isNullOrBlank() || !saved.trackLabel.isNullOrBlank())) {
                    textCandidates.firstOrNull { candidate ->
                        val langMatch = (candidate.format.language?.trim() ?: "")
                            .equals(saved.trackLang?.trim() ?: "", ignoreCase = true)
                        val labelMatch = (candidate.format.label?.trim() ?: "")
                            .equals(saved.trackLabel?.trim() ?: "", ignoreCase = true)
                        langMatch && labelMatch
                    }
                } else {
                    null
                }
                // Priority 3: fallback saved text track index
                val byIndex = if (byId == null && byLangLabel == null && saved.trackIndex >= 0) {
                    textCandidates.firstOrNull { it.sequentialTextIndex == saved.trackIndex }
                } else {
                    null
                }
                byId ?: byLangLabel ?: byIndex
            }
            SavedSubtitleMode.OFF -> null
        }

        if (matched != null) {
            val override = TrackSelectionOverride(matched.group.mediaTrackGroup, listOf(matched.trackIndex))
            _subtitlesEnabled.value = true
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(override)
                .build()
        }
        hasRestoredSubtitlesForCurrentVideo = true
    }

    private fun parseSrtOrVttSubtitleFile(uri: Uri): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        try {
            val stream = if (uri.scheme.equals("file", ignoreCase = true)) {
                uri.path?.let { File(it).takeIf { f -> f.exists() && f.canRead() }?.inputStream() }
            } else {
                context.contentResolver.openInputStream(uri)
            }
            stream?.use { input ->
                val text = BufferedReader(InputStreamReader(input, Charsets.UTF_8))
                    .readText()
                    .removePrefix("\uFEFF")
                val blocks = text.replace("\r\n", "\n").split(Regex("\n\n+"))
                val timeRegex = Regex("""(\d{1,2}):(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{3})""")
                for (block in blocks) {
                    val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
                    val timeIdx = lines.indexOfFirst { timeRegex.containsMatchIn(it) }
                    if (timeIdx >= 0) {
                        val m = timeRegex.find(lines[timeIdx]) ?: continue
                        val startMs = parseTimestampMs(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4])
                        val endMs = parseTimestampMs(m.groupValues[5], m.groupValues[6], m.groupValues[7], m.groupValues[8])
                        val rawBody = lines.drop(timeIdx + 1).joinToString("\n")
                        val markup = OnyxAssSupport.sanitizeFallbackCueMarkup(rawBody)
                        val plain = OnyxAssSupport.stripSubtitleMarkupTags(markup)
                        if (!plain.isNullOrEmpty() && !markup.isNullOrEmpty() && endMs > startMs) {
                            cues.add(
                                SubtitleCue(
                                    startTimeMs = startMs,
                                    endTimeMs = endMs,
                                    text = plain,
                                    markupText = markup
                                )
                            )
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
        return cues
    }

    private fun parseTimestampMs(h: String, m: String, s: String, ms: String): Long {
        return (h.toLongOrNull() ?: 0L) * 3_600_000L +
            (m.toLongOrNull() ?: 0L) * 60_000L +
            (s.toLongOrNull() ?: 0L) * 1_000L +
            (ms.toLongOrNull() ?: 0L)
    }

    private fun updateActiveSubtitleCue(positionMs: Long) {
        if (!_subtitlesEnabled.value) {
            _activeSubtitleText.value = null
            _activeSubtitleMarkup.value = null
            _activeBitmapCues.value = emptyList()
            return
        }
        if (parsedExternalSubtitles.isNotEmpty()) {
            _activeBitmapCues.value = emptyList()
            val effectiveMs = ((positionMs - _subtitleSyncOffsetMs.value) * _subtitleSpeedMultiplier.value).toLong()
            val match = parsedExternalSubtitles.firstOrNull {
                effectiveMs in it.startTimeMs..it.endTimeMs
            }
            _activeSubtitleText.value = match?.text
            _activeSubtitleMarkup.value = match?.markupText
        } else if (_isActiveAssTrackRenderedByLibass.value) {
            _activeBitmapCues.value = emptyList()
            _activeSubtitleText.value = null
            _activeSubtitleMarkup.value = null
        } else {
            _activeSubtitleText.value = exoNativeCueText
            _activeSubtitleMarkup.value = exoNativeCueMarkup
        }
    }

    fun adjustSubtitleSyncOffset(deltaMs: Long) {
        val next = (_subtitleSyncOffsetMs.value + deltaMs).coerceIn(-10_000L, 10_000L)
        _subtitleSyncOffsetMs.value = next
        prefs.subtitleSyncOffsetMs = next
        applyNativeSubtitleTimingToPlayer(_exoPlayerFlow.value)
        updateActiveSubtitleCue(_currentPositionMs.value)
        pushCurrentAssVideoTime(forceImmediate = true)
    }

    fun resetSubtitleSyncOffset() {
        _subtitleSyncOffsetMs.value = 0L
        prefs.subtitleSyncOffsetMs = 0L
        applyNativeSubtitleTimingToPlayer(_exoPlayerFlow.value)
        updateActiveSubtitleCue(_currentPositionMs.value)
        pushCurrentAssVideoTime(forceImmediate = true)
    }

    fun setSubtitleSpeedMultiplier(multiplier: Float) {
        val clamped = multiplier.coerceIn(0.5f, 2.0f)
        _subtitleSpeedMultiplier.value = clamped
        prefs.subtitleSpeedMultiplier = clamped
        applyNativeSubtitleTimingToPlayer(_exoPlayerFlow.value)
        updateActiveSubtitleCue(_currentPositionMs.value)
        pushCurrentAssVideoTime(forceImmediate = true)
    }

    fun selectTrack(track: TrackItem) {
        val player = _exoPlayerFlow.value ?: return
        val groups = player.currentTracks.groups
        if (track.groupIndex !in groups.indices) return
        val group = groups[track.groupIndex]
        if (track.trackIndex !in 0 until group.length) return
        val isSub = group.type == C.TRACK_TYPE_TEXT
        val builder = player.trackSelectionParameters.buildUpon()
        if (isSub) {
            val override = TrackSelectionOverride(group.mediaTrackGroup, listOf(track.trackIndex))
            builder.setOverrideForType(override)
            _subtitlesEnabled.value = true
            parsedExternalSubtitles = emptyList()
            exoNativeCueText = null
            exoNativeCueMarkup = null
            _activeSubtitleText.value = null
            _activeSubtitleMarkup.value = null
            clearBitmapCueState()
            _externalSubtitleName.value = null
            currentExternalSubtitleUriString = null
            hasRestoredSubtitlesForCurrentVideo = true
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            val selectedFormat = group.getTrackFormat(track.trackIndex)
            if (activeAssHandler == null ||
                !nativeAssStylingEnabled ||
                !OnyxAssSupport.isAssSubtitleFormat(selectedFormat)
            ) {
                _isActiveAssTrackRenderedByLibass.value = false
                OnyxAssSupport.pushImmediateAssVideoTime(activeAssHandler, -1L)
            }

            val videoKey = _currentVideo.value?.uri?.toString()
            if (!videoKey.isNullOrBlank()) {
                val format = group.getTrackFormat(track.trackIndex)
                var seqTextIndex = 0
                var resolvedSeqIndex = track.textTrackIndex
                if (resolvedSeqIndex < 0) {
                    outer@ for (gIdx in groups.indices) {
                        val g = groups[gIdx]
                        if (g.type == C.TRACK_TYPE_TEXT) {
                            for (tIdx in 0 until g.length) {
                                if (gIdx == track.groupIndex && tIdx == track.trackIndex) {
                                    resolvedSeqIndex = seqTextIndex
                                    break@outer
                                }
                                seqTextIndex++
                            }
                        }
                    }
                }
                val pref = SavedVideoSubtitlePreference(
                    enabled = true,
                    mode = SavedSubtitleMode.EMBEDDED,
                    trackId = format.id,
                    trackLang = format.language,
                    trackLabel = format.label,
                    trackIndex = resolvedSeqIndex
                )
                pendingSavedSubtitlePref = pref
                prefs.saveVideoSubtitlePreference(videoKey, pref)
            }
        } else {
            if (externalAudioActive) {
                _externalAudioName.value = null
                stopExternalAudioFallback()
            }
            _isAudioTrackDisabled.value = false
            hasRestoredSavedAudioTrackForCurrentMedia = true
            isRebuildAudioRestore = false
            builder
                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                .addOverride(TrackSelectionOverride(group.mediaTrackGroup, track.trackIndex))
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            applyVolumeAndUltraSlowAudioGuard()

            val format = group.getTrackFormat(track.trackIndex)
            var seqAudioIndex = 0
            var resolvedAudioIndex = -1
            outerAudio@ for (gIdx in groups.indices) {
                val g = groups[gIdx]
                if (g.type == C.TRACK_TYPE_AUDIO) {
                    for (tIdx in 0 until g.length) {
                        if (gIdx == track.groupIndex && tIdx == track.trackIndex) {
                            resolvedAudioIndex = seqAudioIndex
                            break@outerAudio
                        }
                        seqAudioIndex++
                    }
                }
            }
            val fingerprint = buildAudioFingerprint(format = format, audioIndex = resolvedAudioIndex)
            activeSessionAudioPref = fingerprint
            pendingSavedAudioPref = fingerprint
            if (prefs.globalSettings.rememberState.audioTrack) {
                val videoKey = _currentVideo.value?.uri?.toString()
                if (!videoKey.isNullOrBlank()) {
                    prefs.saveVideoAudioPreference(videoKey, fingerprint)
                }
            }
            _audioTracks.value = _audioTracks.value.map { item ->
                item.copy(isSelected = item.groupIndex == track.groupIndex && item.trackIndex == track.trackIndex)
            }
        }
        player.trackSelectionParameters = builder.build()
    }

    private fun normalizeAudioLanguageCode(rawLang: String?): String? {
        val trimmed = rawLang?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() && it != "und" }
            ?: return null
        val primary = trimmed.substringBefore('-').substringBefore('_')
        return primary.takeIf { it.isNotEmpty() && it != "und" }
    }

    private fun canonicalIso3Language(rawLang: String?): String? {
        val primary = normalizeAudioLanguageCode(rawLang) ?: return null
        return runCatching {
            val iso3 = Locale(primary).isO3Language
            iso3.takeIf { it.isNotBlank() }?.lowercase(Locale.ROOT) ?: primary
        }.getOrDefault(primary)
    }

    private fun audioLanguagesMatch(a: String?, b: String?): Boolean {
        val normA = normalizeAudioLanguageCode(a) ?: return false
        val normB = normalizeAudioLanguageCode(b) ?: return false
        if (normA == normB) return true
        val iso3A = canonicalIso3Language(normA)
        val iso3B = canonicalIso3Language(normB)
        return iso3A != null && iso3A == iso3B
    }

    private fun buildAudioFingerprint(
        format: Format,
        audioIndex: Int
    ): SavedVideoAudioPreference {
        return SavedVideoAudioPreference(
            trackId = format.id?.trim()?.takeIf { it.isNotEmpty() },
            language = normalizeAudioLanguageCode(format.language),
            label = format.label?.trim()?.takeIf { it.isNotEmpty() },
            channelCount = format.channelCount.takeIf { it > 0 } ?: -1,
            mimeType = format.sampleMimeType?.trim()?.takeIf { it.isNotEmpty() },
            audioIndex = audioIndex
        )
    }

    private fun captureCurrentlySelectedAudioFingerprint(player: ExoPlayer?): SavedVideoAudioPreference? {
        val tracks = player?.currentTracks ?: return null
        var seqAudioIdx = 0
        tracks.groups.forEach { group ->
            if (group.type == C.TRACK_TYPE_AUDIO) {
                for (tIdx in 0 until group.length) {
                    if (group.isTrackSelected(tIdx)) {
                        return buildAudioFingerprint(group.getTrackFormat(tIdx), seqAudioIdx)
                    }
                    seqAudioIdx++
                }
            }
        }
        return null
    }

    private fun captureCurrentlySelectedSubtitlePreference(
        player: ExoPlayer?,
        subtitlesEnabled: Boolean,
        externalSubtitleUri: String?
    ): SavedVideoSubtitlePreference? {
        if (!subtitlesEnabled) {
            return SavedVideoSubtitlePreference(
                enabled = false,
                mode = SavedSubtitleMode.OFF
            )
        }
        if (!externalSubtitleUri.isNullOrBlank()) {
            return SavedVideoSubtitlePreference(
                enabled = true,
                mode = SavedSubtitleMode.EXTERNAL,
                externalUri = externalSubtitleUri
            )
        }
        val tracks = player?.currentTracks ?: return null
        var seqTextIdx = 0
        tracks.groups.forEach { group ->
            if (group.type == C.TRACK_TYPE_TEXT) {
                for (tIdx in 0 until group.length) {
                    if (group.isTrackSelected(tIdx)) {
                        val format = group.getTrackFormat(tIdx)
                        return SavedVideoSubtitlePreference(
                            enabled = true,
                            mode = SavedSubtitleMode.EMBEDDED,
                            trackId = format.id,
                            trackLang = format.language,
                            trackLabel = format.label,
                            trackIndex = seqTextIdx
                        )
                    }
                    seqTextIdx++
                }
            }
        }
        return null
    }

    private fun maybeRestoreSavedAudioTrack(tracks: Tracks) {
        if (hasRestoredSavedAudioTrackForCurrentMedia) return
        if (_isAudioTrackDisabled.value) {
            hasRestoredSavedAudioTrackForCurrentMedia = true
            return
        }
        val player = _exoPlayerFlow.value ?: return

        data class CandidateAudioTrack(
            val group: Tracks.Group,
            val groupIndex: Int,
            val trackIndex: Int,
            val format: Format,
            val sequentialAudioIndex: Int
        )

        val candidates = mutableListOf<CandidateAudioTrack>()
        var seqIdx = 0
        tracks.groups.forEachIndexed { groupIdx, group ->
            if (group.type == C.TRACK_TYPE_AUDIO) {
                for (tIdx in 0 until group.length) {
                    candidates.add(
                        CandidateAudioTrack(
                            group = group,
                            groupIndex = groupIdx,
                            trackIndex = tIdx,
                            format = group.getTrackFormat(tIdx),
                            sequentialAudioIndex = seqIdx++
                        )
                    )
                }
            }
        }
        // Wait for the next onTracksChanged callback when audio tracks are not yet populated
        if (candidates.isEmpty()) return

        hasRestoredSavedAudioTrackForCurrentMedia = true
        val restoreForRebuild = isRebuildAudioRestore
        isRebuildAudioRestore = false

        val saved = if (restoreForRebuild || prefs.globalSettings.rememberState.audioTrack) {
            pendingSavedAudioPref
        } else {
            null
        }
        val savedId = saved?.trackId?.trim()?.takeIf { it.isNotEmpty() }
        val savedLang = normalizeAudioLanguageCode(saved?.language)
        val savedLabel = saved?.label?.trim()?.takeIf { it.isNotEmpty() }
        val savedChannels = saved?.channelCount ?: -1
        val savedMime = saved?.mimeType?.trim()?.takeIf { it.isNotEmpty() }
        val savedAudioIdx = saved?.audioIndex ?: -1

        // Priority (a): Exact format.id match (disambiguated by language/channelCount/mimeType if multiple)
        val matched: CandidateAudioTrack? = if (saved == null) {
            null
        } else run {
            val byId = if (savedId != null) {
                candidates.filter { it.format.id?.trim() == savedId }
            } else {
                emptyList()
            }
            if (byId.isNotEmpty()) {
                if (byId.size == 1) {
                    val only = byId.first()
                    // Sanity-check: if both saved and candidate have explicit non-und languages that disagree,
                    // fall through to language matching rather than binding a mismatched track ID.
                    val candLang = normalizeAudioLanguageCode(only.format.language)
                    if (savedLang == null || candLang == null || audioLanguagesMatch(savedLang, candLang)) {
                        return@run only
                    }
                } else {
                    byId.firstOrNull {
                        (savedLang == null || audioLanguagesMatch(it.format.language, savedLang)) &&
                            (savedChannels <= 0 || it.format.channelCount == savedChannels)
                    } ?: byId.firstOrNull {
                        savedLang != null && audioLanguagesMatch(it.format.language, savedLang)
                    } ?: byId.firstOrNull {
                        savedChannels > 0 && it.format.channelCount == savedChannels
                    } ?: byId.firstOrNull {
                        savedAudioIdx >= 0 && it.sequentialAudioIndex == savedAudioIdx
                    } ?: byId.first()
                }
            }

            // Priority (b): Matching normalized language + label + channelCount
            if (savedLang != null && savedLabel != null) {
                candidates.firstOrNull {
                    audioLanguagesMatch(it.format.language, savedLang) &&
                        it.format.label?.trim().equals(savedLabel, ignoreCase = true) &&
                        (savedChannels <= 0 || it.format.channelCount == savedChannels)
                }?.let { return@run it }
                candidates.firstOrNull {
                    audioLanguagesMatch(it.format.language, savedLang) &&
                        it.format.label?.trim().equals(savedLabel, ignoreCase = true)
                }?.let { return@run it }
            }

            // Priority (c): Matching normalized language (2-letter & 3-letter ISO equivalents) + channelCount / audioIndex / mimeType
            if (savedLang != null) {
                val langMatches = candidates.filter { audioLanguagesMatch(it.format.language, savedLang) }
                if (langMatches.isNotEmpty()) {
                    langMatches.firstOrNull {
                        savedChannels > 0 &&
                            it.format.channelCount == savedChannels &&
                            (savedMime == null || it.format.sampleMimeType.equals(savedMime, ignoreCase = true))
                    }?.let { return@run it }
                    langMatches.firstOrNull {
                        savedChannels > 0 && it.format.channelCount == savedChannels
                    }?.let { return@run it }
                    langMatches.firstOrNull {
                        savedAudioIdx >= 0 && it.sequentialAudioIndex == savedAudioIdx
                    }?.let { return@run it }
                    return@run langMatches.first()
                }
            }

            // Label-only match when language metadata is absent
            if (savedLabel != null) {
                candidates.firstOrNull {
                    it.format.label?.trim().equals(savedLabel, ignoreCase = true) &&
                        (savedChannels <= 0 || it.format.channelCount == savedChannels)
                }?.let { return@run it }
                candidates.firstOrNull {
                    it.format.label?.trim().equals(savedLabel, ignoreCase = true)
                }?.let { return@run it }
            }

            // Priority (d): Exact audioIndex fallback (strictly within bounds)
            if (savedAudioIdx in candidates.indices) {
                candidates[savedAudioIdx]
            } else {
                null
            }
        }

        if (matched != null) {
            if (!matched.group.isTrackSelected(matched.trackIndex)) {
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                    .addOverride(TrackSelectionOverride(matched.group.mediaTrackGroup, matched.trackIndex))
                    .build()
            }
            activeSessionAudioPref = buildAudioFingerprint(matched.format, matched.sequentialAudioIndex)
            _audioTracks.value = _audioTracks.value.map { item ->
                item.copy(isSelected = item.groupIndex == matched.groupIndex && item.trackIndex == matched.trackIndex)
            }
            return
        }

        // Auto-start master audio selection when no saved track was restored
        val supported = candidates.filter { it.group.isTrackSupported(it.trackIndex) }
            .ifEmpty { candidates }
        val nonCommentary = supported.filter { !isCommentaryOrDescriptiveAudio(it.format) }
        val selectionPool = nonCommentary.ifEmpty { supported }

        val preferredLangSetting = prefs.globalSettings.preferredAudioLanguage.trim().lowercase(Locale.ROOT)
        val preferredTags = OnyxMediaLanguages.resolveMedia3LanguageTags(preferredLangSetting)
        val langMatches = if (preferredTags.isNotEmpty()) {
            selectionPool.filter { cand ->
                preferredTags.any { tag -> audioLanguagesMatch(cand.format.language, tag) }
            }
        } else {
            emptyList()
        }

        val winner = if (langMatches.isNotEmpty()) {
            langMatches.sortedWith(
                compareByDescending<CandidateAudioTrack> { it.format.channelCount.coerceAtLeast(0) }
                    .thenByDescending { audioQualityTier(it.format) }
                    .thenByDescending { it.format.bitrate.coerceAtLeast(0) }
                    .thenBy { it.sequentialAudioIndex }
            ).first()
        } else {
            val systemLang = normalizeAudioLanguageCode(Locale.getDefault().language)
            selectionPool.sortedWith(
                compareByDescending<CandidateAudioTrack> { it.format.channelCount.coerceAtLeast(0) }
                    .thenByDescending { audioQualityTier(it.format) }
                    .thenByDescending { it.format.bitrate.coerceAtLeast(0) }
                    .thenByDescending {
                        if (systemLang != null && audioLanguagesMatch(it.format.language, systemLang)) 1 else 0
                    }
                    .thenByDescending {
                        if ((it.format.selectionFlags and C.SELECTION_FLAG_DEFAULT) != 0) 1 else 0
                    }
                    .thenBy { it.sequentialAudioIndex }
            ).first()
        }

        if (winner.group.isTrackSelected(winner.trackIndex)) {
            return
        }

        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .addOverride(TrackSelectionOverride(winner.group.mediaTrackGroup, winner.trackIndex))
            .build()
        _audioTracks.value = _audioTracks.value.map { item ->
            item.copy(isSelected = item.groupIndex == winner.groupIndex && item.trackIndex == winner.trackIndex)
        }
    }

    private fun currentLivePlayerPositionMs(): Long {
        val player = _exoPlayerFlow.value
        val livePos = player?.currentPosition?.takeIf { it != C.TIME_UNSET && it >= 0L }
            ?: _currentPositionMs.value
        val dur = _durationMs.value
        return if (dur > 0L) livePos.coerceIn(0L, dur) else livePos.coerceAtLeast(0L)
    }

    private fun executeAbLoopJumpToStart(
        player: ExoPlayer,
        startMs: Long,
        forcePlay: Boolean
    ) {
        lastAbLoopJumpRealtimeMs = android.os.SystemClock.elapsedRealtime()
        player.setSeekParameters(SeekParameters.EXACT)
        try {
            player.seekTo(startMs)
            if (forcePlay) {
                player.playWhenReady = true
                if (player.playbackState == Player.STATE_ENDED) {
                    player.play()
                }
            }
        } finally {
            player.setSeekParameters(preferredNonScrubSeekParameters())
        }
        syncExternalAudioSeek(startMs)
        _currentPositionMs.value = startMs
        updateActiveSubtitleCue(startMs)
    }

    private fun ensureAbLoopPollerState() {
        val startMs = _abLoopStartMs.value
        val endMs = _abLoopEndMs.value
        val active = startMs != null && endMs != null && endMs > startMs
        _isAbLoopActive.value = active
        if (!active) {
            abLoopPollerJob?.cancel()
            abLoopPollerJob = null
            lastAbLoopJumpRealtimeMs = 0L
            return
        }
        if (abLoopPollerJob?.isActive == true) return
        abLoopPollerJob = scope.launch {
            while (true) {
                val a = _abLoopStartMs.value
                val b = _abLoopEndMs.value
                if (a == null || b == null || b <= a) {
                    _isAbLoopActive.value = false
                    break
                }
                val player = _exoPlayerFlow.value
                if (player != null && !isUserScrubbing) {
                    val state = player.playbackState
                    val nowMs = android.os.SystemClock.elapsedRealtime()
                    val cooldownElapsed = (nowMs - lastAbLoopJumpRealtimeMs) >= 350L
                    if (state == Player.STATE_ENDED && cooldownElapsed) {
                        executeAbLoopJumpToStart(player, a, forcePlay = true)
                    } else if (state == Player.STATE_READY && cooldownElapsed) {
                        val pos = player.currentPosition.coerceAtLeast(0L)
                        val shouldKeepPlaying = player.isPlaying || player.playWhenReady
                        if (pos >= b) {
                            executeAbLoopJumpToStart(player, a, forcePlay = shouldKeepPlaying)
                        } else if (pos < (a - 500L)) {
                            executeAbLoopJumpToStart(player, a, forcePlay = shouldKeepPlaying)
                        }
                    }
                }
                delay(85L)
            }
        }
    }

    private fun persistAbPointsIfRemembered() {
        if (!prefs.globalSettings.rememberState.abRepeat) return
        val current = _currentVideo.value ?: return
        if (current.isExternalIntent) return
        prefs.saveVideoAbPoints(current.uri.toString(), _abLoopStartMs.value, _abLoopEndMs.value)
    }

    fun setAbPointA() {
        val currentPos = currentLivePlayerPositionMs()
        val existingEnd = _abLoopEndMs.value
        if (existingEnd != null) {
            if (kotlin.math.abs(existingEnd - currentPos) >= 500L) {
                val start = minOf(currentPos, existingEnd)
                val end = maxOf(currentPos, existingEnd)
                _abLoopStartMs.value = start
                _abLoopEndMs.value = end
                lastAbLoopJumpRealtimeMs = 0L
                ensureAbLoopPollerState()
                persistAbPointsIfRemembered()
                showGlassToast(
                    "A-B Loop active: ${formatDuration(start)} → ${formatDuration(end)}",
                    isCritical = true
                )
            } else {
                _abLoopStartMs.value = currentPos
                _abLoopEndMs.value = null
                ensureAbLoopPollerState()
                persistAbPointsIfRemembered()
                showGlassToast(
                    "A-B Loop: Point A set at ${formatDuration(currentPos)}",
                    isCritical = true
                )
            }
        } else {
            _abLoopStartMs.value = currentPos
            _abLoopEndMs.value = null
            ensureAbLoopPollerState()
            persistAbPointsIfRemembered()
            showGlassToast(
                "A-B Loop: Point A set at ${formatDuration(currentPos)}",
                isCritical = true
            )
        }
    }

    fun setAbPointB() {
        val currentPos = currentLivePlayerPositionMs()
        val a = _abLoopStartMs.value
        if (a == null) {
            _abLoopStartMs.value = currentPos
            _abLoopEndMs.value = null
            ensureAbLoopPollerState()
            persistAbPointsIfRemembered()
            showGlassToast(
                "A-B Loop: Point A set at ${formatDuration(currentPos)}",
                isCritical = true
            )
            return
        }
        if (kotlin.math.abs(currentPos - a) >= 500L) {
            val start = minOf(a, currentPos)
            val end = maxOf(a, currentPos)
            _abLoopStartMs.value = start
            _abLoopEndMs.value = end
            lastAbLoopJumpRealtimeMs = 0L
            ensureAbLoopPollerState()
            persistAbPointsIfRemembered()
            showGlassToast(
                "A-B Loop active: ${formatDuration(start)} → ${formatDuration(end)}",
                isCritical = true
            )
            val player = _exoPlayerFlow.value
            if (player != null && (player.isPlaying || player.playWhenReady) && currentPos >= end) {
                executeAbLoopJumpToStart(player, start, forcePlay = true)
            }
        } else {
            showGlassToast("Move at least 1s from Point A to set Point B", isCritical = true)
        }
    }

    fun clearAbRepeat(showToast: Boolean = false, persistClear: Boolean = showToast) {
        val hadAny = _abLoopStartMs.value != null || _abLoopEndMs.value != null
        _abLoopStartMs.value = null
        _abLoopEndMs.value = null
        _isAbLoopActive.value = false
        abLoopPollerJob?.cancel()
        abLoopPollerJob = null
        lastAbLoopJumpRealtimeMs = 0L
        if (persistClear) {
            persistAbPointsIfRemembered()
        }
        if (showToast && hadAny) {
            showGlassToast("A-B Loop cleared", isCritical = true)
        }
    }

    fun cycleAbRepeatQuickAction(): Boolean {
        val a = _abLoopStartMs.value
        val b = _abLoopEndMs.value
        return when {
            a == null -> {
                val currentPos = currentLivePlayerPositionMs()
                _abLoopStartMs.value = currentPos
                _abLoopEndMs.value = null
                ensureAbLoopPollerState()
                persistAbPointsIfRemembered()
                showGlassToast(
                    "A-B Loop: Point A set at ${formatDuration(currentPos)}",
                    isCritical = true
                )
                true
            }
            b == null -> {
                val currentPos = currentLivePlayerPositionMs()
                if (kotlin.math.abs(currentPos - a) >= 500L) {
                    val start = minOf(a, currentPos)
                    val end = maxOf(a, currentPos)
                    _abLoopStartMs.value = start
                    _abLoopEndMs.value = end
                    lastAbLoopJumpRealtimeMs = 0L
                    ensureAbLoopPollerState()
                    persistAbPointsIfRemembered()
                    showGlassToast(
                        "A-B Loop active: ${formatDuration(start)} → ${formatDuration(end)}",
                        isCritical = true
                    )
                    val player = _exoPlayerFlow.value
                    if (player != null && (player.isPlaying || player.playWhenReady) && currentPos >= end) {
                        executeAbLoopJumpToStart(player, start, forcePlay = true)
                    }
                } else {
                    showGlassToast("Move at least 1s from Point A to set Point B", isCritical = true)
                }
                true
            }
            else -> {
                clearAbRepeat(showToast = true, persistClear = true)
                false
            }
        }
    }

    private fun restoreSleepFadeVolumeIfNeeded() {
        val saved = sleepFadeSavedVolume ?: return
        sleepFadeSavedVolume = null
        if (!_isMuted.value && !_isAudioTrackDisabled.value) {
            if (externalAudioActive) {
                try {
                    externalAudioPlayer?.setVolume(saved, saved)
                } catch (_: Exception) {
                }
            } else {
                _exoPlayerFlow.value?.volume = saved
            }
        }
    }

    fun startSleepTimer(minutes: Int?, endOfVideo: Boolean = false) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        restoreSleepFadeVolumeIfNeeded()
        _sleepAtEndOfVideo.value = endOfVideo
        if (endOfVideo) {
            _sleepTimerRemainingSec.value = null
            return
        }
        if (minutes == null || minutes <= 0) {
            _sleepTimerRemainingSec.value = null
            return
        }
        val totalSec = minutes * 60
        _sleepTimerRemainingSec.value = totalSec
        sleepTimerJob = scope.launch {
            var rem = totalSec
            while (rem > 3) {
                delay(1_000L)
                rem -= 1
                _sleepTimerRemainingSec.value = rem
            }
            val wasAudioSilenced = _isMuted.value || _isAudioTrackDisabled.value
            val savedVolume = if (wasAudioSilenced) {
                0f
            } else {
                ((if (externalAudioActive) null else _exoPlayerFlow.value?.volume)
                    ?: _virtualVolume.value.coerceIn(0f, 1.0f))
                    .coerceIn(0.01f, 1.0f)
            }
            if (!wasAudioSilenced) {
                sleepFadeSavedVolume = savedVolume
            }
            val fadeSteps = 30
            val fadeStepMs = 100L
            for (step in 1..fadeSteps) {
                delay(fadeStepMs)
                if (!wasAudioSilenced) {
                    val t = step.toFloat() / fadeSteps.toFloat()
                    val easeOutFactor = (1f - t) * (1f - t)
                    val fadedVol = (savedVolume * easeOutFactor).coerceIn(0f, savedVolume)
                    if (!_isMuted.value && !_isAudioTrackDisabled.value) {
                        if (externalAudioActive) {
                            try {
                                externalAudioPlayer?.setVolume(fadedVol, fadedVol)
                            } catch (_: Exception) {
                            }
                        } else {
                            _exoPlayerFlow.value?.volume = fadedVol
                        }
                    }
                }
                if (step % 10 == 0) {
                    rem = (rem - 1).coerceAtLeast(0)
                    _sleepTimerRemainingSec.value = rem
                }
            }
            _sleepTimerRemainingSec.value = null
            pause()
            restoreSleepFadeVolumeIfNeeded()
            _sleepTimerPauseNonce.value += 1L
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val current = _playlistQueue.value.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        val item = current.removeAt(fromIndex)
        current.add(toIndex, item)
        _playlistQueue.value = current
        shuffleTracker.onQueueItemMoved(
            newQueueKeys = current.map { it.uri.toString() },
            fromIndex = fromIndex,
            toIndex = toIndex
        )
    }

    fun removeFromQueue(index: Int) {
        val current = _playlistQueue.value.toMutableList()
        if (index !in current.indices || current.size <= 1) return
        current.removeAt(index)
        _playlistQueue.value = current
        val currentUri = _currentVideo.value?.uri
        val currentIdx = current.indexOfFirst { it.uri == currentUri }
        shuffleTracker.onQueueItemRemovedKeys(
            newQueueKeys = current.map { it.uri.toString() },
            removedIndex = index,
            currentIdx = currentIdx
        )
    }

    fun playNext() {
        playNextInternal(fromAutoAdvance = false)
    }

    private fun playNextInternal(fromAutoAdvance: Boolean) {
        val queue = _playlistQueue.value
        if (queue.isEmpty()) {
            if (fromAutoAdvance) _isPlaying.value = false
            return
        }
        val currentUri = _currentVideo.value?.uri
        val currentIdx = queue.indexOfFirst { it.uri == currentUri }.coerceAtLeast(0)
        val nextIdx = if (_isShuffleEnabled.value && queue.size > 1) {
            val allowRefill = (_loopMode.value == LoopMode.LOOP_FOLDER) || !fromAutoAdvance
            val picked = shuffleTracker.nextShuffledIndex(
                queueKeys = queue.map { it.uri.toString() },
                currentIdx = currentIdx,
                allowRefill = allowRefill,
                randomPick = { bound -> Random.nextInt(bound) }
            )
            if (picked == null) {
                if (fromAutoAdvance) _isPlaying.value = false
                return
            }
            picked
        } else {
            val resolved = resolveSequentialNextQueueIndex(
                queueSize = queue.size,
                currentIdx = currentIdx,
                loopMode = _loopMode.value
            )
            if (resolved == null) {
                if (fromAutoAdvance) _isPlaying.value = false
                return
            }
            resolved
        }
        // Spec 3: Reset speed to 1.0f when advancing to next video
        loadAndPlayVideo(
            video = queue[nextIdx],
            queue = queue,
            startFromBeginning = true
        )
    }

    fun playPrevious() {
        val queue = _playlistQueue.value
        if (queue.isEmpty()) return
        if (_currentPositionMs.value > 4_000L) {
            seekTo(0L, preferPreviousSync = true)
            return
        }
        val currentUri = _currentVideo.value?.uri
        val currentIdx = queue.indexOfFirst { it.uri == currentUri }.coerceAtLeast(0)
        val prevIdx = if (_isShuffleEnabled.value && queue.size > 1) {
            shuffleTracker.previousShuffledIndex(
                queueKeys = queue.map { it.uri.toString() },
                currentIdx = currentIdx
            ) ?: resolveSequentialPreviousQueueIndex(
                queueSize = queue.size,
                currentIdx = currentIdx,
                loopMode = _loopMode.value
            ) ?: return
        } else {
            resolveSequentialPreviousQueueIndex(
                queueSize = queue.size,
                currentIdx = currentIdx,
                loopMode = _loopMode.value
            ) ?: return
        }
        loadAndPlayVideo(
            video = queue[prevIdx],
            queue = queue,
            startFromBeginning = true
        )
    }

    private fun handlePlaybackEnded() {
        val current = _currentVideo.value
        if (current != null) {
            val endDurationMs = _durationMs.value
            if (!current.isExternalIntent) {
                inMemoryProgressCache[current.uri.toString()] = endDurationMs to endDurationMs
                scope.launch(Dispatchers.IO) {
                    prefs.saveVideoProgress(
                        uri = current.uri,
                        title = current.title,
                        folderName = current.bucketName,
                        positionMs = endDurationMs,
                        durationMs = endDurationMs,
                        incrementPlayCount = true,
                        displayName = current.displayName,
                        sizeBytes = current.sizeBytes
                    )
                    withContext(Dispatchers.Main) {
                        onProgressSaved()
                    }
                }
            } else {
                persistProgressSnapshot(current, endDurationMs, endDurationMs)
            }
        }

        if (_sleepAtEndOfVideo.value) {
            _sleepAtEndOfVideo.value = false
            pause()
            _sleepTimerPauseNonce.value += 1L
            return
        }

        when (_loopMode.value) {
            LoopMode.LOOP_ONE -> {
                // ExoPlayer Player.REPEAT_MODE_ONE loops natively without STATE_ENDED.
                seekTo(0L, preferPreviousSync = true)
                play()
            }
            LoopMode.LOOP_FOLDER -> {
                playNextInternal(fromAutoAdvance = true)
            }
            LoopMode.OFF -> {
                playNextInternal(fromAutoAdvance = true)
            }
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        _eqEnabled.value = enabled
        if (prefs.globalSettings.rememberState.equalizer) {
            prefs.eqEnabled = enabled
        }
        equalizerProcessor.eqEnabled = enabled
    }

    fun applyEqPreset(preset: EqPreset) {
        _eqPreset.value = preset
        val saveEq = prefs.globalSettings.rememberState.equalizer
        if (saveEq) {
            prefs.eqPreset = preset
        }
        if (preset != EqPreset.CUSTOM) {
            val updatedBands = _eqBands.value.mapIndexed { idx, band ->
                val level = preset.bandLevelsMb.getOrElse(idx) { 0 }
                if (saveEq) {
                    prefs.setSavedEqBandLevel(idx, level)
                }
                band.copy(currentLevelMb = level)
            }
            _eqBands.value = updatedBands
        }
        syncEqualizerProcessorState()
    }

    fun setEqBandLevel(bandIndex: Int, levelMb: Int) {
        val clamped = levelMb.coerceIn(-1500, 1500)
        val saveEq = prefs.globalSettings.rememberState.equalizer
        if (saveEq) {
            prefs.setSavedEqBandLevel(bandIndex, clamped)
            prefs.eqPreset = EqPreset.CUSTOM
        }
        _eqPreset.value = EqPreset.CUSTOM
        val updated = _eqBands.value.map { band ->
            if (band.index == bandIndex) band.copy(currentLevelMb = clamped) else band
        }
        _eqBands.value = updated
        equalizerProcessor.setBandGainDb(bandIndex, clamped / 100f)
        equalizerProcessor.nightModeEnabled = _dialogueDrcEnabled.value
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        _bassBoostStrength.value = clamped
        if (prefs.globalSettings.rememberState.equalizer) {
            prefs.bassBoostStrength = clamped
        }
        equalizerProcessor.bassBoostPercent = clamped / 10
    }

    fun resetEqualizer() {
        applyEqPreset(EqPreset.FLAT)
        setBassBoost(0)
        setEqualizerEnabled(false)
    }

    fun applyMaxVideoResolutionHeight(maxHeight: Int?) {
        val player = _exoPlayerFlow.value ?: return
        val builder = player.trackSelectionParameters.buildUpon()
        if (maxHeight != null && maxHeight > 0) {
            builder.setMaxVideoSize(Int.MAX_VALUE, maxHeight)
        } else {
            builder.clearVideoSizeConstraints()
        }
        player.trackSelectionParameters = builder.build()
    }

    fun applyGlobalSettingsToPlayer(settings: NocturneGlobalSettings) {
        fastKeyframeScrubbingEnabled = settings.fastKeyframeScrubbing
        val processor = activeAudioProcessor
        val channelCount = maxOf(lastDetectedAudioChannelCount, processor?.lastConfiguredInputChannels ?: 0)
        val prevRequired = processor?.requiresProcessing(channelCount) ?: false
        if (processor != null && processor.outputChannelMode != settings.audioOutputChannelMode) {
            processor.outputChannelMode = settings.audioOutputChannelMode
            val nextRequired = processor.requiresProcessing(channelCount)
            if (channelCount > 2 && prevRequired != nextRequired) {
                val current = _currentVideo.value
                if (current != null && hasLoadedMediaItem()) {
                    val pos = _exoPlayerFlow.value?.currentPosition?.coerceAtLeast(0L) ?: _currentPositionMs.value
                    val wasPlaying = _exoPlayerFlow.value?.playWhenReady ?: _playWhenReady.value
                    rebuildPlayerAndResume(
                        video = current,
                        positionMs = pos,
                        playWhenReady = wasPlaying,
                        forceFreshSurfaceView = false
                    )
                    return
                }
            }
        }
        val player = _exoPlayerFlow.value ?: return
        if (lastAppliedPauseOnAudioFocusLoss != settings.pauseOnAudioFocusLoss) {
            lastAppliedPauseOnAudioFocusLoss = settings.pauseOnAudioFocusLoss
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                settings.pauseOnAudioFocusLoss
            )
        }
        player.setHandleAudioBecomingNoisy(settings.autoPauseOnHeadphoneDisconnect)
        if (!isUserScrubbing) {
            player.setSeekParameters(preferredNonScrubSeekParameters())
        }
        // Update TrackSelectionParameters cleanly in-place when Preferred Audio/Subtitle Language changes
        // without rebuilding ExoPlayer, clearing per-video overrides, or affecting pause/resume state.
        val audioLangChanged = lastAppliedPreferredAudioLang != settings.preferredAudioLanguage
        val subLangChanged = lastAppliedPreferredSubtitleLang != settings.preferredSubtitleLanguage
        if (audioLangChanged || subLangChanged) {
            lastAppliedPreferredAudioLang = settings.preferredAudioLanguage
            lastAppliedPreferredSubtitleLang = settings.preferredSubtitleLanguage
            val builder = player.trackSelectionParameters.buildUpon()
            if (audioLangChanged) {
                val audioTags = OnyxMediaLanguages.resolveMedia3LanguageTags(settings.preferredAudioLanguage)
                if (audioTags.isNotEmpty()) builder.setPreferredAudioLanguages(*audioTags)
                else builder.setPreferredAudioLanguages()
            }
            if (subLangChanged) {
                val subTags = OnyxMediaLanguages.resolveMedia3LanguageTags(settings.preferredSubtitleLanguage)
                if (subTags.isNotEmpty()) builder.setPreferredTextLanguages(*subTags)
                else builder.setPreferredTextLanguages()
            }
            player.trackSelectionParameters = builder.build()
        }
    }

    fun setVideoTrackEnabled(enabled: Boolean) {
        val player = _exoPlayerFlow.value ?: return
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, !enabled)
            .build()
    }

    private fun parseTracks(tracks: Tracks) {
        data class ParsedAudioEntry(
            val item: TrackItem,
            val isCommentary: Boolean,
            val channelCount: Int,
            val qualityTier: Int,
            val bitrate: Int,
            val originalOrder: Int
        )

        val audioEntries = mutableListOf<ParsedAudioEntry>()
        val subList = mutableListOf<TrackItem>()
        var videoCodecLabel = "c2.qti.avc.decoder (${_activeDecoder.value.badge})"
        var audioCodecLabel = "c2.android.aac.decoder"
        var detectedFps = 0f
        var detectedBitrateKbps = 8450

        tracks.groups.forEachIndexed { groupIdx, group ->
            val trackType = group.type
            for (trackIdx in 0 until group.length) {
                val format: Format = group.getTrackFormat(trackIdx)
                val isSelected = group.isTrackSelected(trackIdx)
                when (trackType) {
                    C.TRACK_TYPE_VIDEO -> {
                        if (isSelected) {
                            val mime = format.sampleMimeType ?: "video/avc"
                            videoCodecLabel = "$mime (${_activeDecoder.value.badge})"
                            if (format.frameRate > 0f) detectedFps = format.frameRate
                            if (format.bitrate > 0) detectedBitrateKbps = format.bitrate / 1000
                        }
                    }
                    C.TRACK_TYPE_AUDIO -> {
                        if (isSelected) {
                            audioCodecLabel = format.sampleMimeType ?: "audio/mp4a-latm"
                            if (format.channelCount > 0) {
                                lastDetectedAudioChannelCount = format.channelCount
                            }
                        }
                        val rawLabel = format.label?.trim()?.takeIf { it.isNotEmpty() }
                        val langName = resolveLanguageName(format.language)
                        val trackIndexNumber = audioEntries.size + 1
                        val formattedTitle = when {
                            rawLabel != null && langName != null -> {
                                if (rawLabel.contains(langName, ignoreCase = true)) {
                                    rawLabel
                                } else {
                                    "$rawLabel - $langName"
                                }
                            }
                            langName != null -> langName
                            rawLabel != null -> rawLabel
                            else -> "Audio Track $trackIndexNumber"
                        }
                        val lang = langName ?: (format.language?.trim()?.takeIf { it.isNotEmpty() } ?: "und")
                        val codec = formatAudioCodecLabel(format.sampleMimeType)
                        val ch = when (format.channelCount) {
                            6 -> "5.1"
                            8 -> "7.1"
                            in 1..Int.MAX_VALUE -> "${format.channelCount}ch"
                            else -> "2ch"
                        }
                        val item = TrackItem(
                            groupIndex = groupIdx,
                            trackIndex = trackIdx,
                            id = "${groupIdx}_$trackIdx",
                            label = formattedTitle,
                            language = lang,
                            codecInfo = "$codec • $ch",
                            isSelected = isSelected
                        )
                        audioEntries.add(
                            ParsedAudioEntry(
                                item = item,
                                isCommentary = isCommentaryOrDescriptiveAudio(format),
                                channelCount = format.channelCount.coerceAtLeast(0),
                                qualityTier = audioQualityTier(format),
                                bitrate = format.bitrate.coerceAtLeast(0),
                                originalOrder = audioEntries.size
                            )
                        )
                    }
                    C.TRACK_TYPE_TEXT -> {
                        val rawLabel = format.label?.trim()?.takeIf { it.isNotEmpty() }
                        val langName = resolveLanguageName(format.language)
                        val subIndexNumber = subList.size + 1
                        val formattedTitle = when {
                            rawLabel != null && langName != null -> {
                                if (rawLabel.contains(langName, ignoreCase = true)) {
                                    rawLabel
                                } else {
                                    "$rawLabel - $langName"
                                }
                            }
                            langName != null -> langName
                            rawLabel != null -> rawLabel
                            else -> "Subtitle $subIndexNumber"
                        }
                        val lang = langName ?: (format.language?.trim()?.takeIf { it.isNotEmpty() } ?: "und")
                        val effectiveMime = OnyxAssSupport.resolveEffectiveSubtitleMimeType(format)
                        val codec = OnyxAssSupport.formatSubtitleFormatLabel(effectiveMime)
                        val textSeqIndex = subList.size
                        subList.add(
                            TrackItem(
                                groupIndex = groupIdx,
                                trackIndex = trackIdx,
                                id = "${groupIdx}_$trackIdx",
                                label = formattedTitle,
                                language = lang,
                                codecInfo = codec,
                                isSelected = isSelected,
                                formatId = format.id,
                                rawLanguage = format.language,
                                rawLabel = format.label,
                                textTrackIndex = textSeqIndex,
                                mimeType = effectiveMime
                            )
                        )
                    }
                }
            }
        }

        val audioList = audioEntries
            .sortedWith(
                compareBy<ParsedAudioEntry> { it.isCommentary }
                    .thenByDescending { it.channelCount }
                    .thenByDescending { it.qualityTier }
                    .thenByDescending { it.bitrate }
                    .thenBy { it.originalOrder }
            )
            .map { it.item }
        _audioTracks.value = audioList
        _subtitleTracks.value = subList
        val resolvedFps = resolveBestVideoFps(detectedFps)
        _liveTelemetry.value = _liveTelemetry.value.copy(
            fps = resolvedFps,
            videoCodecName = activeVideoDecoderName?.let { "$it (${classifyVideoDecoderHwSwTag(it)})" } ?: videoCodecLabel,
            audioCodecName = activeAudioDecoderName ?: audioCodecLabel,
            videoBitrateKbps = detectedBitrateKbps
        )
        if (resolvedFps in 1f..240f) {
            maybeHealCurrentVideoMetadata(0L, resolvedFps)
        }
    }

    private fun updateTelemetrySnapshot(player: ExoPlayer) {
        val runtime = Runtime.getRuntime()
        val usedMb = ((runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)).toInt().coerceAtLeast(24)
        val effectiveBufferedPos = maxOf(
            player.bufferedPosition,
            _partialDownloadedTimeMs.value ?: 0L
        )
        val currentFormatFps = player.videoFormat?.frameRate ?: 0f
        val bestFps = resolveBestVideoFps(currentFormatFps)
        _liveTelemetry.value = _liveTelemetry.value.copy(
            fps = bestFps,
            bufferedDurationMs = (effectiveBufferedPos - player.currentPosition).coerceAtLeast(0L),
            ramAllocatedMb = usedMb
        )
    }

    private fun buildPlayerStatsSnapshot(player: ExoPlayer?): PlayerStatsSnapshot {
        val videoFormat = player?.videoFormat ?: findSelectedTrackFormat(player, C.TRACK_TYPE_VIDEO)
        val audioFormat = player?.audioFormat ?: findSelectedTrackFormat(player, C.TRACK_TYPE_AUDIO)

        val videoCodecLabel = if (videoFormat != null) {
            formatVideoCodecLabel(videoFormat.sampleMimeType, videoFormat.codecs)
        } else {
            "--"
        }

        val liveSize = player?.videoSize
        val resW = when {
            liveSize != null && liveSize.width > 0 -> liveSize.width
            videoFormat != null && videoFormat.width > 0 -> videoFormat.width
            _videoWidth.value > 0 -> _videoWidth.value
            else -> 0
        }
        val resH = when {
            liveSize != null && liveSize.height > 0 -> liveSize.height
            videoFormat != null && videoFormat.height > 0 -> videoFormat.height
            _videoHeight.value > 0 -> _videoHeight.value
            else -> 0
        }
        val resolutionLabel = if (resW > 0 && resH > 0) "${resW}x${resH}" else "--"

        val fps = when {
            videoFormat != null && videoFormat.frameRate > 0f -> videoFormat.frameRate
            _liveTelemetry.value.fps > 0f -> _liveTelemetry.value.fps
            else -> 0f
        }

        val rawBitrate = when {
            videoFormat != null && videoFormat.bitrate > 0 -> videoFormat.bitrate
            videoFormat != null && videoFormat.averageBitrate > 0 -> videoFormat.averageBitrate
            videoFormat != null && videoFormat.peakBitrate > 0 -> videoFormat.peakBitrate
            else -> Format.NO_VALUE
        }
        val videoBitrateFormatted = when {
            rawBitrate >= 1_000_000 -> String.format(Locale.US, "%.1f Mbps", rawBitrate / 1_000_000f)
            rawBitrate > 0 -> "${(rawBitrate / 1000).coerceAtLeast(1)} Kbps"
            else -> "--"
        }

        val dynamicRangeLabel = resolveDynamicRangeLabel(videoFormat)
        val vDecName = activeVideoDecoderName ?: "Initializing..."
        val vDecBadge = classifyDecoderBadge(activeVideoDecoderName, isVideo = true)

        val audioCodecLabel = if (audioFormat != null) {
            formatAudioCodecLabel(audioFormat.sampleMimeType)
        } else {
            "--"
        }
        val audioChannelLayout = when (audioFormat?.channelCount ?: Format.NO_VALUE) {
            8 -> "7.1"
            7 -> "6.1"
            6 -> "5.1"
            2 -> "Stereo"
            1 -> "Mono"
            in 1..Int.MAX_VALUE -> "${audioFormat?.channelCount}ch"
            else -> "--"
        }
        val sr = audioFormat?.sampleRate ?: Format.NO_VALUE
        val audioSampleRateLabel = when {
            sr <= 0 -> "--"
            sr % 1000 == 0 -> "${sr / 1000} kHz"
            else -> String.format(Locale.US, "%.1f kHz", sr / 1000f)
        }
        val aDecName = activeAudioDecoderName ?: if (audioFormat == null) "None" else "Initializing..."
        val aDecBadge = if (activeAudioDecoderName != null) {
            classifyDecoderBadge(activeAudioDecoderName, isVideo = false)
        } else {
            "--"
        }

        val bufferedAheadMs = if (player != null) {
            val effectiveBufferedPos = maxOf(
                player.bufferedPosition,
                _partialDownloadedTimeMs.value ?: 0L
            )
            (effectiveBufferedPos - player.currentPosition).coerceAtLeast(0L)
        } else {
            0L
        }
        val speed = player?.playbackParameters?.speed ?: _playbackSpeed.value

        return PlayerStatsSnapshot(
            videoCodecLabel = videoCodecLabel,
            videoResolution = resolutionLabel,
            videoFps = fps,
            videoBitrateFormatted = videoBitrateFormatted,
            dynamicRangeLabel = dynamicRangeLabel,
            videoDecoderBadge = vDecBadge,
            videoDecoderName = vDecName,
            audioCodecLabel = audioCodecLabel,
            audioChannelLayout = audioChannelLayout,
            audioSampleRateLabel = audioSampleRateLabel,
            audioDecoderBadge = aDecBadge,
            audioDecoderName = aDecName,
            droppedVideoFrames = totalDroppedVideoFrames,
            playbackSpeed = speed,
            bufferedAheadMs = bufferedAheadMs
        )
    }

    private fun findSelectedTrackFormat(player: ExoPlayer?, trackType: Int): Format? {
        val tracks = player?.currentTracks ?: return null
        for (group in tracks.groups) {
            if (group.type == trackType) {
                for (i in 0 until group.length) {
                    if (group.isTrackSelected(i)) {
                        return group.getTrackFormat(i)
                    }
                }
            }
        }
        return null
    }

    private fun formatVideoCodecLabel(sampleMimeType: String?, codecs: String?): String {
        val mime = sampleMimeType?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val codecStr = codecs?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return when {
            mime == MimeTypes.VIDEO_DOLBY_VISION ||
                codecStr.startsWith("dvhe") || codecStr.startsWith("dvh1") ||
                codecStr.startsWith("dvav") || codecStr.startsWith("dva1") -> "Dolby Vision"
            mime == MimeTypes.VIDEO_H265 || codecStr.startsWith("hvc1") || codecStr.startsWith("hev1") -> "HEVC"
            mime == MimeTypes.VIDEO_H264 || codecStr.startsWith("avc1") || codecStr.startsWith("avc3") -> "H.264"
            mime == MimeTypes.VIDEO_AV1 || codecStr.startsWith("av01") -> "AV1"
            mime == MimeTypes.VIDEO_VP9 || codecStr.startsWith("vp09") -> "VP9"
            mime == MimeTypes.VIDEO_VP8 -> "VP8"
            mime == MimeTypes.VIDEO_MP4V -> "MPEG-4"
            mime == MimeTypes.VIDEO_MPEG2 -> "MPEG-2"
            mime == MimeTypes.VIDEO_MPEG -> "MPEG-1"
            mime == MimeTypes.VIDEO_H263 -> "H.263"
            mime.isNotEmpty() -> mime.substringAfter('/').removePrefix("x-").uppercase(Locale.ROOT)
            else -> "--"
        }
    }

    private fun updateCurrentVideoHdrState(player: ExoPlayer?) {
        val videoFormat = player?.videoFormat ?: findSelectedTrackFormat(player, C.TRACK_TYPE_VIDEO)
        val isHdr = if (videoFormat != null) {
            ColorInfo.isTransferHdr(videoFormat.colorInfo) ||
                resolveDynamicRangeLabel(videoFormat) != "SDR"
        } else {
            false
        }
        _isCurrentVideoHdr.value = isHdr
    }

    private fun resolveDynamicRangeLabel(format: Format?): String {
        if (format == null) return "SDR"
        val mime = format.sampleMimeType?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val codecs = format.codecs?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (mime == MimeTypes.VIDEO_DOLBY_VISION ||
            codecs.contains("dvhe") || codecs.contains("dvh1") ||
            codecs.contains("dvav") || codecs.contains("dva1") ||
            codecs.contains("dav1")
        ) {
            return "Dolby Vision"
        }
        val colorInfo = format.colorInfo
        return when (colorInfo?.colorTransfer) {
            C.COLOR_TRANSFER_ST2084 -> "HDR10 / PQ"
            C.COLOR_TRANSFER_HLG -> "HLG HDR"
            else -> "SDR"
        }
    }

    private fun classifyDecoderBadge(decoderName: String?, isVideo: Boolean): String {
        if (decoderName.isNullOrBlank()) {
            return if (isVideo && _activeDecoder.value == DecoderMode.SW) "SW (NextLib)" else "HW"
        }
        val lower = decoderName.lowercase(Locale.ROOT)
        return when {
            lower.contains("ffmpeg") || lower.contains("dav1d") || lower.contains("nextlib") -> "SW (NextLib)"
            lower.contains("c2.android") || lower.contains("omx.google") ||
                lower.contains("software") || lower.contains(".sw.") -> "SW"
            else -> "HW"
        }
    }

    private fun extractChaptersFromTracks(tracks: Tracks, durationMs: Long) {
        val expectedUri = _currentVideo.value?.uri
        val fallbackDuration = _durationMs.value
        scope.launch(Dispatchers.IO) {
            data class RawChapter(
                val startMs: Long,
                val rawEndMs: Long,
                val title: String?
            )

            val candidates = mutableListOf<RawChapter>()
            for (group in tracks.groups) {
                for (trackIdx in 0 until group.length) {
                    val metadata = group.getTrackFormat(trackIdx).metadata ?: continue
                    for (i in 0 until metadata.length()) {
                        val entry = metadata.get(i)
                        if (entry is Chapter) {
                            if (entry !is ChapterFrame && entry.isHidden) continue
                            val startMs = entry.startTimeMs
                            if (startMs == C.TIME_UNSET || startMs < 0L) continue
                            val rawEndMs = entry.endTimeMs.takeIf { it != C.TIME_UNSET && it > startMs }
                                ?: C.TIME_UNSET
                            var title = entry.title?.value?.trim()?.takeIf { it.isNotEmpty() }
                            if (title == null && entry is ChapterFrame) {
                                var fallbackSubTitle: String? = null
                                for (subIdx in 0 until entry.subFrameCount) {
                                    val subFrame = entry.getSubFrame(subIdx)
                                    if (subFrame is TextInformationFrame) {
                                        val candidateText = subFrame.values.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
                                        if (candidateText != null) {
                                            if (subFrame.id.equals("TIT2", ignoreCase = true)) {
                                                title = candidateText
                                                break
                                            } else if (fallbackSubTitle == null) {
                                                fallbackSubTitle = candidateText
                                            }
                                        }
                                    }
                                }
                                if (title == null) {
                                    title = fallbackSubTitle ?: entry.chapterId.trim()
                                        .takeIf { it.isNotEmpty() && !it.startsWith("chp", ignoreCase = true) }
                                }
                            }
                            candidates.add(RawChapter(startMs = startMs, rawEndMs = rawEndMs, title = title))
                        }
                    }
                }
            }

            if (candidates.isEmpty()) return@launch

            val sorted = candidates.sortedBy { it.startMs }
            val deduped = mutableListOf<RawChapter>()
            for (candidate in sorted) {
                val prev = deduped.lastOrNull()
                if (prev != null && kotlin.math.abs(candidate.startMs - prev.startMs) <= 50L) {
                    val mergedTitle = prev.title ?: candidate.title
                    val mergedEnd = if (prev.rawEndMs != C.TIME_UNSET) prev.rawEndMs else candidate.rawEndMs
                    deduped[deduped.lastIndex] = prev.copy(rawEndMs = mergedEnd, title = mergedTitle)
                } else {
                    deduped.add(candidate)
                }
            }

            val resolvedDuration = durationMs.takeIf { it > 0L } ?: fallbackDuration.takeIf { it > 0L } ?: 0L
            val finalChapters = deduped.mapIndexed { idx, raw ->
                val nextStartMs = deduped.getOrNull(idx + 1)?.startMs
                val computedEndMs = when {
                    raw.rawEndMs != C.TIME_UNSET && raw.rawEndMs > raw.startMs -> {
                        if (nextStartMs != null && raw.rawEndMs > nextStartMs) nextStartMs else raw.rawEndMs
                    }
                    nextStartMs != null && nextStartMs > raw.startMs -> nextStartMs
                    resolvedDuration > raw.startMs -> resolvedDuration
                    else -> raw.startMs
                }
                val indexOneBased = idx + 1
                VideoChapter(
                    index = indexOneBased,
                    title = raw.title ?: "Chapter $indexOneBased",
                    startMs = raw.startMs,
                    endMs = computedEndMs
                )
            }

            withContext(Dispatchers.Main) {
                if (_currentVideo.value?.uri == expectedUri && _chapters.value != finalChapters) {
                    _chapters.value = finalChapters
                }
            }
        }
    }

    private fun formatAudioCodecLabel(sampleMimeType: String?): String {
        val normalized = sampleMimeType?.trim()?.lowercase(Locale.ROOT) ?: return "AAC"
        return when {
            normalized == MimeTypes.AUDIO_AC3 -> "AC-3"
            normalized == MimeTypes.AUDIO_E_AC3 -> "E-AC-3"
            normalized == MimeTypes.AUDIO_E_AC3_JOC -> "E-AC-3 Atmos"
            normalized == MimeTypes.AUDIO_AC4 -> "AC-4"
            normalized == MimeTypes.AUDIO_TRUEHD -> "TrueHD"
            normalized == MimeTypes.AUDIO_DTS -> "DTS"
            normalized == MimeTypes.AUDIO_DTS_HD -> "DTS-HD"
            normalized == MimeTypes.AUDIO_DTS_X || normalized.startsWith("audio/vnd.dts.uhd") -> "DTS:X"
            normalized == MimeTypes.AUDIO_DTS_EXPRESS -> "DTS Express"
            normalized == "audio/mlp" || normalized == "audio/mlpa" -> "MLP"
            normalized == MimeTypes.AUDIO_FLAC -> "FLAC"
            normalized == MimeTypes.AUDIO_ALAC -> "ALAC"
            normalized == MimeTypes.AUDIO_OPUS -> "Opus"
            normalized == MimeTypes.AUDIO_VORBIS -> "Vorbis"
            normalized == MimeTypes.AUDIO_AAC -> "AAC"
            normalized == MimeTypes.AUDIO_MPEG -> "MP3"
            normalized == MimeTypes.AUDIO_MPEG_L2 -> "MP2"
            normalized == MimeTypes.AUDIO_RAW -> "PCM"
            else -> normalized.substringAfter('/').uppercase(Locale.ROOT)
        }
    }

    private fun formatSubtitleCodecLabel(sampleMimeType: String?): String {
        return OnyxAssSupport.formatSubtitleFormatLabel(mimeType = sampleMimeType)
    }

    private fun verifyAndRecoverMissingAudioTrack(player: ExoPlayer) {
        if (hasVerifiedAudioTrackForCurrentMedia) return
        if (isUserScrubbing || player.isScrubbingModeEnabled) return
        val current = _currentVideo.value ?: return
        val uriStr = current.uri.toString()
        if (current.isSampleStream || uriStr.startsWith("http://") || uriStr.startsWith("https://")) {
            hasVerifiedAudioTrackForCurrentMedia = true
            return
        }

        val allGroups = player.currentTracks.groups
        if (allGroups.isEmpty()) return
        hasVerifiedAudioTrackForCurrentMedia = true

        val audioGroups = allGroups.filter { it.type == C.TRACK_TYPE_AUDIO }
        val anyAudioSelected = audioGroups.any { it.isSelected }
        val hasPendingAudioOverride = player.trackSelectionParameters.overrides.values.any {
            it.type == C.TRACK_TYPE_AUDIO
        }
        if (anyAudioSelected || _isAudioTrackDisabled.value || hasPendingAudioOverride) return

        if (audioGroups.isNotEmpty()) {
            val targetGroup = audioGroups.firstOrNull { it.isSupported } ?: audioGroups.first()
            if (targetGroup.length > 0) {
                val targetTrackIdx = (0 until targetGroup.length).firstOrNull {
                    targetGroup.isTrackSupported(it)
                } ?: 0
                val override = TrackSelectionOverride(targetGroup.mediaTrackGroup, listOf(targetTrackIdx))
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                    .setOverrideForType(override)
                    .build()
                return
            }
        }

        scope.launch(Dispatchers.IO) {
            val hasContainerAudio = checkContainerHasAudioTrack(current.uri)
            withContext(Dispatchers.Main) {
                val nowSelected = _exoPlayerFlow.value?.currentTracks?.groups
                    ?.filter { it.type == C.TRACK_TYPE_AUDIO }
                    ?.any { it.isSelected } ?: false
                if (hasContainerAudio && !nowSelected && !externalAudioActive && !_isAudioTrackDisabled.value) {
                    startExternalAudioFallback(current.uri, _exoPlayerFlow.value?.currentPosition ?: 0L)
                }
            }
        }
    }

    private fun checkContainerHasAudioTrack(uri: Uri): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) return true
            }
            false
        } catch (_: Exception) {
            false
        } finally {
            try {
                extractor.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun startExternalAudioFallback(uri: Uri, currentPosMs: Long) {
        stopExternalAudioFallback()
        try {
            val mp = MediaPlayer()
            mp.setDataSource(context, uri)
            mp.setOnPreparedListener { preparedMp ->
                externalAudioActive = true
                applyVolumeAndUltraSlowAudioGuard()
                preparedMp.seekTo(currentPosMs.toInt())
                if (_isPlaying.value) {
                    preparedMp.start()
                }
            }
            mp.prepareAsync()
            externalAudioPlayer = mp
        } catch (_: Exception) {
            externalAudioActive = false
        }
    }

    private fun syncExternalAudioPlayState(play: Boolean) {
        if (!externalAudioActive) return
        val mp = externalAudioPlayer ?: return
        try {
            if (play && !mp.isPlaying) {
                val exoPos = _exoPlayerFlow.value?.currentPosition ?: 0L
                mp.seekTo(exoPos.toInt())
                mp.start()
            } else if (!play && mp.isPlaying) {
                mp.pause()
            }
        } catch (_: Exception) {
        }
    }

    private fun syncExternalAudioSeek(positionMs: Long) {
        if (!externalAudioActive) return
        try {
            externalAudioPlayer?.seekTo(positionMs.toInt())
        } catch (_: Exception) {
        }
    }

    private fun stopExternalAudioFallback() {
        externalAudioActive = false
        try {
            externalAudioPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            externalAudioPlayer?.release()
        } catch (_: Exception) {
        }
        externalAudioPlayer = null
    }

    private fun computeEffectiveVolumeBoostPercent(): Int {
        val boostActive = _isVolumeBoostEnabled.value &&
            !_isMuted.value &&
            !_isAudioTrackDisabled.value &&
            _playbackSpeed.value >= 0.25f &&
            _virtualVolume.value > 1.0f
        return if (boostActive) {
            (_virtualVolume.value * 100f).roundToInt().coerceIn(100, 200)
        } else {
            100
        }
    }

    private fun syncEqualizerProcessorState() {
        val bands = _eqBands.value
        val gainsDb = FloatArray(5) { idx ->
            (bands.getOrNull(idx)?.currentLevelMb ?: 0) / 100f
        }
        equalizerProcessor.updateAll(
            enabled = _eqEnabled.value,
            bandGainsDb = gainsDb,
            bassBoostPercent = (_bassBoostStrength.value.coerceIn(0, 1000) / 10).coerceIn(0, 100),
            volumeBoostPercent = computeEffectiveVolumeBoostPercent(),
            nightModeEnabled = _eqPreset.value.enablesNightModeDrc || _dialogueDrcEnabled.value
        )
    }

    private fun applyAudioEffectsGain() {
        equalizerProcessor.volumeBoostPercent = computeEffectiveVolumeBoostPercent()
        equalizerProcessor.nightModeEnabled = _eqPreset.value.enablesNightModeDrc || _dialogueDrcEnabled.value
    }

    private var isOverlayMenuOpen: Boolean = false

    fun setOverlayMenuOpen(isOpen: Boolean) {
        isOverlayMenuOpen = isOpen
    }

    /**
     * Spec 2.2: Poll exoPlayer.currentPosition directly for external subtitle cues and A-B repeat loop points
     * without spamming StateFlow emissions while TimelineClockState handles isolated bottom timeline UI polling.
     */
    fun syncFramePositionFromUi() {
        if (isUserScrubbing || isOverlayMenuOpen) return

        val player = _exoPlayerFlow.value ?: return
        val pos = player.currentPosition.coerceAtLeast(0L)
        val rawDur = player.duration
        if (rawDur != C.TIME_UNSET && rawDur > 0L && _durationMs.value != rawDur) {
            _durationMs.value = rawDur.coerceAtLeast(1L)
        }
        val dur = _durationMs.value.coerceAtLeast(1L)
        val clampedPos = pos.coerceIn(0L, dur)
        if (parsedExternalSubtitles.isNotEmpty() || exoNativeCueText != null) {
            updateActiveSubtitleCue(clampedPos)
        }
    }

    private fun startPositionPolling() {
        positionPollerJob?.cancel()
        positionPollerJob = scope.launch {
            var lastSnapshotSaveRealtimeMs = android.os.SystemClock.elapsedRealtime()
            while (true) {
                val player = _exoPlayerFlow.value
                val playing = player?.isPlaying == true
                val hasExternalSubtitles = parsedExternalSubtitles.isNotEmpty() && _subtitlesEnabled.value
                val telemetryEnabled = prefs.globalSettings.liveDecoderDebugOverlay

                if (playing && !isUserScrubbing && !isOverlayMenuOpen) {
                    if (hasExternalSubtitles || exoNativeCueText != null) {
                        syncFramePositionFromUi()
                    }
                    val now = android.os.SystemClock.elapsedRealtime()
                    val saveIntervalMs = if (telemetryEnabled) 5_000L else 8_000L
                    if (now - lastSnapshotSaveRealtimeMs >= saveIntervalMs) {
                        lastSnapshotSaveRealtimeMs = now
                        val current = _currentVideo.value
                        val livePos = player.currentPosition.coerceAtLeast(0L)
                        val liveDur = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
                            ?: _durationMs.value
                        _currentPositionMs.value = livePos
                        if (telemetryEnabled) {
                            updateTelemetrySnapshot(player)
                        }
                        if (current != null && livePos > 1_000L) {
                            val safeDur = liveDur.coerceAtLeast(current.durationMs)
                            withContext(Dispatchers.IO) {
                                persistProgressSnapshotDiskOnly(current, livePos, safeDur)
                            }
                            onProgressSaved()
                        }
                    }
                }

                val nextDelayMs = when {
                    !playing || isUserScrubbing || isOverlayMenuOpen -> 500L
                    hasExternalSubtitles -> 66L
                    telemetryEnabled -> 1_000L
                    else -> 8_000L
                }
                delay(nextDelayMs)
            }
        }
    }

    private fun persistProgressSnapshotDiskOnly(current: VideoItem, safePos: Long, safeDur: Long) {
        if (current.isExternalIntent) {
            val matchedUri = current.matchedInternalUriString
            if (!matchedUri.isNullOrBlank()) {
                prefs.saveMatchedInternalProgressOnly(
                    uriString = matchedUri,
                    positionMs = safePos,
                    durationMs = safeDur,
                    displayName = current.displayName,
                    sizeBytes = current.sizeBytes
                )
            }
            prefs.saveExternalFallbackPosition(
                displayName = current.displayName,
                sizeBytes = current.sizeBytes,
                positionMs = safePos,
                durationMs = safeDur
            )
            return
        }

        prefs.saveVideoProgress(
            uri = current.uri,
            title = current.title,
            folderName = current.bucketName,
            positionMs = safePos,
            durationMs = safeDur,
            incrementPlayCount = false,
            displayName = current.displayName,
            sizeBytes = current.sizeBytes
        )
    }

    private fun stopPositionPolling() {
        positionPollerJob?.cancel()
        positionPollerJob = null
    }

    fun persistProgressSnapshot(video: VideoItem?, positionMs: Long, durationMs: Long) {
        val current = video ?: return
        val safePos = positionMs.coerceAtLeast(0L)
        val safeDur = durationMs.coerceAtLeast(current.durationMs)
        if (safePos <= 1_000L) return

        val uriStr = current.uri.toString()
        if (!current.isExternalIntent) {
            inMemoryProgressCache[uriStr] = safePos to safeDur
        } else if (!current.matchedInternalUriString.isNullOrBlank()) {
            inMemoryProgressCache[current.matchedInternalUriString] = safePos to safeDur
        }

        val nowRealtimeMs = SystemClock.elapsedRealtime()
        if (uriStr == lastAsyncSavedUri &&
            kotlin.math.abs(safePos - lastAsyncSavedPosMs) < 500L &&
            nowRealtimeMs - lastAsyncSavedRealtimeMs < 1_500L
        ) {
            return
        }
        lastAsyncSavedUri = uriStr
        lastAsyncSavedPosMs = safePos
        lastAsyncSavedRealtimeMs = nowRealtimeMs

        val shouldNotifySaved = !current.isExternalIntent || !current.matchedInternalUriString.isNullOrBlank()
        scope.launch(Dispatchers.IO) {
            persistProgressSnapshotDiskOnly(current, safePos, safeDur)
            if (shouldNotifySaved) {
                withContext(Dispatchers.Main) {
                    onProgressSaved()
                }
            }
        }
    }

    fun saveCurrentProgressSnapshot() {
        val current = _currentVideo.value ?: return
        val liveExoPos = _exoPlayerFlow.value?.currentPosition?.takeIf { it >= 0L }
        val pos = (liveExoPos ?: _currentPositionMs.value).coerceAtLeast(0L)
        _currentPositionMs.value = pos
        val liveExoDur = _exoPlayerFlow.value?.duration?.takeIf { it != C.TIME_UNSET && it > 0L }
        val dur = (liveExoDur ?: _durationMs.value).coerceAtLeast(current.durationMs)
        persistProgressSnapshot(current, pos, dur)
    }

    private fun releasePlayerInternal() {
        clearPendingInitialKeyframeResume()
        cancelFirstFrameSurfaceWatchdog()
        stopPositionPolling()
        clearPartialMkvTrackingState()
        stopExternalAudioFallback()
        lastAppliedPauseOnAudioFocusLoss = null
        lastAppliedPreferredAudioLang = null
        lastAppliedPreferredSubtitleLang = null
        val oldAssHandler = activeAssHandler
        activeAssHandler = null
        activeAssSubtitleParserFactory = null
        _assHandlerFlow.value = null
        _isActiveAssTrackRenderedByLibass.value = false
        val oldPlayer = _exoPlayerFlow.value
        _exoPlayerFlow.value = null
        clearScrubbingStateAndTolerance(oldPlayer)
        if (oldPlayer != null) {
            detachSurfaceFromPlayer(oldPlayer)
            if (oldAssHandler != null) {
                runCatching { oldPlayer.removeListener(oldAssHandler) }
            }
            try {
                oldPlayer.removeAnalyticsListener(analyticsListener)
            } catch (_: Exception) {
            }
            try {
                oldPlayer.clearVideoFrameMetadataListener(videoFrameMetadataListener)
            } catch (_: Exception) {
            }
            try {
                oldPlayer.removeListener(playerListener)
            } catch (_: Exception) {
            }
            try {
                oldPlayer.stop()
            } catch (_: Exception) {
            }
            try {
                oldPlayer.clearMediaItems()
            } catch (_: Exception) {
            }
            try {
                oldPlayer.release()
            } catch (_: Exception) {
            }
        }
        runCatching { oldAssHandler?.release() }
        OnyxPlayerCoordinator.unregisterActivePlayer(this)
        activeAudioProcessor = null
        warmLoadedVideoUri = null
        activeVideoDecoderName = null
        activeAudioDecoderName = null
        totalDroppedVideoFrames = 0L
        lastRequestedSeekTargetMs = -1L
        hasAttemptedNearEofRecovery = false
        lastHealedMetadataKey = null
        probedContainerFps = 0f
        resetMeasuredFps()
        _chapters.value = emptyList()
        clearBitmapCueState()
        _hasRenderedFirstFrame.value = false
        _hasVideoTrack.value = false
        _playbackState.value = Player.STATE_IDLE
        _playWhenReady.value = false
        _isPlaying.value = false
        _isEffectivelyPlaying.value = false
    }

    fun release() {
        saveCurrentProgressSnapshot()
        cancelSmoothSwitchAudioFadeImmediate()
        clearAbRepeat(showToast = false)
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        restoreSleepFadeVolumeIfNeeded()
        _sleepTimerRemainingSec.value = null
        _sleepAtEndOfVideo.value = false
        toastDismissJob?.cancel()
        statsPollerJob?.cancel()
        statsPollerJob = null
        _isCurrentVideoHdr.value = false
        OnyxMediaSessionBridge.stopSessionService(context, owner = this, clearActivePlayer = true)
        releasePlayerInternal()
    }
}
