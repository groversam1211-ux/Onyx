package com.example.player

import android.content.Context
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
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
import com.example.model.ResumeMode
import com.example.model.ScreenRotationMode
import com.example.model.StereoMode
import com.example.model.StreamQualityOption
import com.example.model.SubtitleCue
import com.example.model.TrackItem
import com.example.model.VideoItem
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
class StereoRoutingAudioProcessor : BaseAudioProcessor() {
    @Volatile
    var stereoMode: StereoMode = StereoMode.STEREO

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount < 2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val mode = stereoMode
        if (mode == StereoMode.STEREO || inputAudioFormat.channelCount < 2) {
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        val out = replaceOutputBuffer(remaining)
        val chCount = inputAudioFormat.channelCount
        while (inputBuffer.remaining() >= chCount * 2) {
            val left = inputBuffer.short.toInt()
            val right = inputBuffer.short.toInt()
            // Consume any surround channels in frame
            for (c in 2 until chCount) {
                inputBuffer.short
            }
            val (outL, outR) = when (mode) {
                StereoMode.MONO -> {
                    val mixed = ((left + right) / 2).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    mixed to mixed
                }
                StereoMode.LEFT_ONLY -> left.toShort() to left.toShort()
                StereoMode.RIGHT_ONLY -> right.toShort() to right.toShort()
                StereoMode.STEREO -> left.toShort() to right.toShort()
            }
            out.putShort(outL)
            out.putShort(outR)
            for (c in 2 until chCount) {
                out.putShort(0)
            }
        }
        out.flip()
    }
}

@OptIn(UnstableApi::class)
class PlayerEngineManager(
    private val context: Context,
    private val prefs: NocturnePrefs,
    private val onProgressSaved: () -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val stereoAudioProcessor = StereoRoutingAudioProcessor().apply {
        stereoMode = prefs.stereoMode
    }

    private var _exoPlayer = MutableStateFlow<ExoPlayer?>(null)
    val exoPlayerFlow: StateFlow<ExoPlayer?> = _exoPlayer.asStateFlow()

    // Synchronized secondary ExoPlayer for external audio tracks (.mp3, .aac, .flac, .m4a)
    private var externalAudioPlayer: ExoPlayer? = null
    private val _externalAudioName = MutableStateFlow<String?>(null)
    val externalAudioName: StateFlow<String?> = _externalAudioName.asStateFlow()

    private val _activeDecoder = MutableStateFlow(prefs.defaultDecoderMode)
    val activeDecoder: StateFlow<DecoderMode> = _activeDecoder.asStateFlow()

    private val _currentVideo = MutableStateFlow<VideoItem?>(null)
    val currentVideo: StateFlow<VideoItem?> = _currentVideo.asStateFlow()

    private val _playlistQueue = MutableStateFlow<List<VideoItem>>(emptyList())
    val playlistQueue: StateFlow<List<VideoItem>> = _playlistQueue.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPositionMs = MutableStateFlow(0L)
    val currentPositionMs: StateFlow<Long> = _currentPositionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _videoWidth = MutableStateFlow(1920)
    val videoWidth: StateFlow<Int> = _videoWidth.asStateFlow()

    private val _videoHeight = MutableStateFlow(1080)
    val videoHeight: StateFlow<Int> = _videoHeight.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _isSpeedHoldActive = MutableStateFlow(false)
    val isSpeedHoldActive: StateFlow<Boolean> = _isSpeedHoldActive.asStateFlow()
    private var preHoldSpeed: Float = 1.0f

    private val _aspectRatioMode = MutableStateFlow(AspectRatioMode.FIT)
    val aspectRatioMode: StateFlow<AspectRatioMode> = _aspectRatioMode.asStateFlow()

    private val _loopMode = MutableStateFlow(LoopMode.OFF)
    val loopMode: StateFlow<LoopMode> = _loopMode.asStateFlow()

    private val _isShuffleEnabled = MutableStateFlow(false)
    val isShuffleEnabled: StateFlow<Boolean> = _isShuffleEnabled.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _isAudioTrackDisabled = MutableStateFlow(false)
    val isAudioTrackDisabled: StateFlow<Boolean> = _isAudioTrackDisabled.asStateFlow()

    private val _swAudioPreferred = MutableStateFlow(prefs.swAudioPreferred)
    val swAudioPreferred: StateFlow<Boolean> = _swAudioPreferred.asStateFlow()

    private val _stereoMode = MutableStateFlow(prefs.stereoMode)
    val stereoMode: StateFlow<StereoMode> = _stereoMode.asStateFlow()

    private val _audioSyncOffsetMs = MutableStateFlow(prefs.audioSyncOffsetMs)
    val audioSyncOffsetMs: StateFlow<Long> = _audioSyncOffsetMs.asStateFlow()

    private val _avSyncEnabled = MutableStateFlow(prefs.avSyncEnabled)
    val avSyncEnabled: StateFlow<Boolean> = _avSyncEnabled.asStateFlow()

    private val _dialogueDrcEnabled = MutableStateFlow(prefs.dialogueDrcEnabled)
    val dialogueDrcEnabled: StateFlow<Boolean> = _dialogueDrcEnabled.asStateFlow()

    // Subtitle Engine State
    private val _subtitlesEnabled = MutableStateFlow(true)
    val subtitlesEnabled: StateFlow<Boolean> = _subtitlesEnabled.asStateFlow()

    private val _subtitleSyncOffsetMs = MutableStateFlow(prefs.subtitleSyncOffsetMs)
    val subtitleSyncOffsetMs: StateFlow<Long> = _subtitleSyncOffsetMs.asStateFlow()

    private val _subtitleSpeedMultiplier = MutableStateFlow(prefs.subtitleSpeedMultiplier)
    val subtitleSpeedMultiplier: StateFlow<Float> = _subtitleSpeedMultiplier.asStateFlow()

    private val _externalSubtitleName = MutableStateFlow<String?>(null)
    val externalSubtitleName: StateFlow<String?> = _externalSubtitleName.asStateFlow()

    private var parsedSubtitleCues: List<SubtitleCue> = emptyList()
    private val _activeSubtitleText = MutableStateFlow<String?>(null)
    val activeSubtitleText: StateFlow<String?> = _activeSubtitleText.asStateFlow()

    private val _audioTracks = MutableStateFlow<List<TrackItem>>(emptyList())
    val audioTracks: StateFlow<List<TrackItem>> = _audioTracks.asStateFlow()

    private val _subtitleTracks = MutableStateFlow<List<TrackItem>>(emptyList())
    val subtitleTracks: StateFlow<List<TrackItem>> = _subtitleTracks.asStateFlow()

    private val _rotationMode = MutableStateFlow(ScreenRotationMode.SENSOR_LANDSCAPE)
    val rotationMode: StateFlow<ScreenRotationMode> = _rotationMode.asStateFlow()

    private val _abPointAMs = MutableStateFlow<Long?>(null)
    val abPointAMs: StateFlow<Long?> = _abPointAMs.asStateFlow()

    private val _abPointBMs = MutableStateFlow<Long?>(null)
    val abPointBMs: StateFlow<Long?> = _abPointBMs.asStateFlow()

    private val _sleepTimerRemainingSec = MutableStateFlow<Long?>(null)
    val sleepTimerRemainingSec: StateFlow<Long?> = _sleepTimerRemainingSec.asStateFlow()
    private val _sleepAtEndOfVideo = MutableStateFlow(false)
    val sleepAtEndOfVideo: StateFlow<Boolean> = _sleepAtEndOfVideo.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _eqBands = MutableStateFlow<List<EqBand>>(emptyList())
    val eqBands: StateFlow<List<EqBand>> = _eqBands.asStateFlow()

    private val _eqEnabled = MutableStateFlow(prefs.eqEnabled)
    val eqEnabled: StateFlow<Boolean> = _eqEnabled.asStateFlow()

    private val _eqPreset = MutableStateFlow(prefs.eqPreset)
    val eqPreset: StateFlow<EqPreset> = _eqPreset.asStateFlow()

    private val _bassBoostStrength = MutableStateFlow(prefs.bassBoostStrength)
    val bassBoostStrength: StateFlow<Int> = _bassBoostStrength.asStateFlow()

    private val _virtualVolume = MutableStateFlow(initializeVirtualVolume())
    val virtualVolume: StateFlow<Float> = _virtualVolume.asStateFlow()

    private val _isVolumeBoostEnabled = MutableStateFlow(prefs.volumeBoostEnabled)
    val isVolumeBoostEnabled: StateFlow<Boolean> = _isVolumeBoostEnabled.asStateFlow()

    // Stage 3: Live Decoder Telemetry, Ask-to-Resume Prompt & Music-Only Queue Mode
    private val _liveTelemetry = MutableStateFlow(LiveDecoderTelemetry())
    val liveTelemetry: StateFlow<LiveDecoderTelemetry> = _liveTelemetry.asStateFlow()

    private val _pendingResumePromptPositionMs = MutableStateFlow<Long?>(null)
    val pendingResumePromptPositionMs: StateFlow<Long?> = _pendingResumePromptPositionMs.asStateFlow()

    private val _isMusicOnlyMode = MutableStateFlow(false)
    val isMusicOnlyMode: StateFlow<Boolean> = _isMusicOnlyMode.asStateFlow()

    private val _isUserScrubbing = MutableStateFlow(false)
    val isUserScrubbing: StateFlow<Boolean> = _isUserScrubbing.asStateFlow()
    @Volatile
    private var lastScrubEndRealtimeMs: Long = 0L
    private var scrubReleaseJob: Job? = null
    private var activeStreamQuality: StreamQualityOption? = null

    private val _resolvedVideoUrl = MutableStateFlow<String?>(null)
    val resolvedVideoUrl: StateFlow<String?> = _resolvedVideoUrl.asStateFlow()

    private val _resolvedAudioUrl = MutableStateFlow<String?>(null)
    val resolvedAudioUrl: StateFlow<String?> = _resolvedAudioUrl.asStateFlow()

    private val _requiredUserAgent = MutableStateFlow(NetworkStreamResolver.ANDROID_VR_USER_AGENT)
    val requiredUserAgent: StateFlow<String> = _requiredUserAgent.asStateFlow()

    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var toastJob: Job? = null

    private fun initializeVirtualVolume(): Float {
        return try {
            val maxSys = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val curSys = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val sysFraction = (curSys.toFloat() / maxSys.toFloat()).coerceIn(0f, 1f)
            prefs.virtualVolume = sysFraction
            sysFraction
        } catch (_: Exception) {
            0.5f
        }
    }

    fun syncWithSystemVolume(forceEvenIfBoosted: Boolean = false): Float {
        if (!forceEvenIfBoosted && _virtualVolume.value > 1.0f && _isVolumeBoostEnabled.value) {
            return _virtualVolume.value
        }
        return try {
            val maxSys = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val curSys = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val currentSystemFraction = (curSys.toFloat() / maxSys.toFloat()).coerceIn(0f, 1f)
            _virtualVolume.value = currentSystemFraction
            prefs.virtualVolume = currentSystemFraction
            applyLoudnessBoost(currentSystemFraction)
            currentSystemFraction
        } catch (_: Exception) {
            _virtualVolume.value
        }
    }

    fun showGlassToast(message: String, isCritical: Boolean = false) {
        val lower = message.lowercase()
        val allowedCritical = isCritical ||
            lower.contains("screenshot") ||
            lower.contains("pictures/onyx") ||
            lower.contains("press back again") ||
            lower.contains("screen locked") ||
            lower.contains("controls unlocked") ||
            lower.contains("screen unlocked") ||
            lower.contains("playback notice") ||
            lower.contains("error") ||
            lower.contains("unable to") ||
            lower.contains("could not") ||
            lower.contains("deleted") ||
            lower.contains("renamed") ||
            lower.contains("private vault") ||
            lower.contains("playlist") ||
            lower.contains("favorites") ||
            lower.contains("watch later") ||
            lower.contains("history") ||
            lower.contains("point a") ||
            lower.contains("point b") ||
            lower.contains("a-b") ||
            lower.contains("loop") ||
            lower.contains("muted") ||
            lower.contains("unmuted") ||
            lower.contains("shuffle") ||
            lower.contains("sleep timer") ||
            lower.contains("orientation") ||
            lower.contains("night") ||
            lower.contains("background audio") ||
            lower.contains("eq preset")
        if (!allowedCritical) return

        toastJob?.cancel()
        _toastMessage.value = message
        toastJob = scope.launch {
            delay(2_200L)
            _toastMessage.value = null
        }
    }

    private fun buildRenderersFactory(preferSwAudio: Boolean): DefaultRenderersFactory {
        val factory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(false)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(stereoAudioProcessor))
                    .build()
            }
        }
        factory
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setEnableDecoderFallback(true)
            .setEnableAudioFloatOutput(false) // Ensures maximum compatibility across all Android DACs
            .setEnableAudioTrackPlaybackParams(true)
            .setMediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
                val defaultList = MediaCodecSelector.DEFAULT.getDecoderInfos(
                    mimeType,
                    requiresSecureDecoder,
                    requiresTunnelingDecoder
                )
                if (preferSwAudio && mimeType.startsWith("audio/")) {
                    val swFirst = defaultList.sortedBy { info -> info.hardwareAccelerated }
                    swFirst.ifEmpty { defaultList }
                } else {
                    val hwCodecs = defaultList.filter { it.hardwareAccelerated }
                    val swCodecs = defaultList.filter { !it.hardwareAccelerated }
                    (hwCodecs + swCodecs).ifEmpty { defaultList }
                }
            }
        return factory
    }

    private fun buildLoadControl(): DefaultLoadControl {
        return DefaultLoadControl.Builder()
            .setBufferDurationsMs(30_000, 120_000, 1_500, 3_000)
            .setTargetBufferBytes(64 * 1024 * 1024)
            .build()
    }

    private fun ensureAudioTrackActive(player: ExoPlayer, tracks: Tracks) {
        if (_isAudioTrackDisabled.value || _externalAudioName.value != null) return
        val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
        if (audioGroups.isEmpty()) return

        val hasSelectedAudio = audioGroups.any { group ->
            (0 until group.length).any { idx -> group.isTrackSelected(idx) }
        }
        if (hasSelectedAudio) {
            if (player.volume <= 0f && !_isMuted.value) {
                player.volume = 1f
            }
            return
        }

        // Automatically iterate through available audio tracks and select the first supported (or first available) track
        val candidateGroup = audioGroups.firstOrNull { group ->
            (0 until group.length).any { idx -> group.isTrackSupported(idx) }
        } ?: audioGroups.firstOrNull() ?: return

        val candidateTrackIndex = (0 until candidateGroup.length).firstOrNull { idx ->
            candidateGroup.isTrackSupported(idx)
        } ?: 0

        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .setPreferredAudioLanguage(null)
            .setOverrideForType(
                TrackSelectionOverride(candidateGroup.mediaTrackGroup, candidateTrackIndex)
            )
            .build()
        if (!_isMuted.value) {
            player.volume = 1f
        }
    }

    private fun createExoPlayerInstance(mode: DecoderMode = DecoderMode.HW_PLUS): ExoPlayer {
        val global = prefs.globalSettings
        val useSwAudio = _swAudioPreferred.value
        val renderersFactory = buildRenderersFactory(useSwAudio)
        val trackSelector = DefaultTrackSelector(context).apply {
            setParameters(
                buildUponParameters()
                    .setPreferredAudioLanguage(null)
                    .setExceedRendererCapabilitiesIfNecessary(true)
                    .setExceedVideoConstraintsIfNecessary(true)
                    .setExceedAudioConstraintsIfNecessary(true)
                    .setAllowInvalidateSelectionsOnRendererCapabilitiesChange(true)
            )
        }
        val loadControl = buildLoadControl()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(_requiredUserAgent.value.ifBlank { NetworkStreamResolver.ANDROID_VR_USER_AGENT })
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(8000)
            .setReadTimeoutMs(8000)
        val mediaSourceFactory = DefaultMediaSourceFactory(
            DefaultDataSource.Factory(context, httpDataSourceFactory)
        )

        return ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, global.pauseOnAudioFocusLoss)
            .setHandleAudioBecomingNoisy(global.autoPauseOnHeadphoneDisconnect)
            // Section 2.2: Keep SeekParameters.EXACT active at all times for frame-accurate pause & resume
            .setSeekParameters(SeekParameters.EXACT)
            .build()
            .also { player ->
                player.repeatMode = when (_loopMode.value) {
                    LoopMode.LOOP_ONE -> Player.REPEAT_MODE_ONE
                    else -> Player.REPEAT_MODE_OFF
                }
                player.volume = if (_isMuted.value || _externalAudioName.value != null) 0f else 1f
                player.playbackParameters = PlaybackParameters(_playbackSpeed.value.coerceIn(0.1f, 5.0f))

                player.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _isPlaying.value = isPlaying
                        if (!_isUserScrubbing.value) {
                            _currentPositionMs.value = player.currentPosition.coerceAtLeast(0L)
                        }
                        if (externalAudioPlayer != null) {
                            syncExternalAudioPlayState(isPlaying)
                        }
                        if (isPlaying) {
                            startPositionTicker()
                        } else {
                            saveCurrentProgressSnapshot()
                        }
                    }

                    override fun onPositionDiscontinuity(
                        oldPosition: Player.PositionInfo,
                        newPosition: Player.PositionInfo,
                        reason: Int
                    ) {
                        if (!_isUserScrubbing.value) {
                            _currentPositionMs.value = player.currentPosition.coerceAtLeast(0L)
                        }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        val dur = player.duration
                        if (dur > 0L && dur != C.TIME_UNSET) {
                            _durationMs.value = dur
                        }
                        if (playbackState == Player.STATE_READY) {
                            if (!_isUserScrubbing.value) {
                                _currentPositionMs.value = player.currentPosition.coerceAtLeast(0L)
                            }
                            ensureAudioTrackActive(player, player.currentTracks)
                        }
                        if (playbackState == Player.STATE_ENDED) {
                            handlePlaybackEnded()
                        }
                    }

                    override fun onVideoSizeChanged(videoSize: VideoSize) {
                        if (videoSize.width > 0 && videoSize.height > 0) {
                            _videoWidth.value = videoSize.width
                            _videoHeight.value = videoSize.height
                        }
                    }

                    override fun onAudioSessionIdChanged(audioSessionId: Int) {
                        bindAudioEffects(audioSessionId)
                    }

                    override fun onTracksChanged(tracks: Tracks) {
                        ensureAudioTrackActive(player, tracks)
                        updateAvailableTracks(tracks)
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        val fallbackPos = player.currentPosition.coerceAtLeast(0L)
                        // If an audio decoder failed, switch to software audio fallback automatically
                        if (!_swAudioPreferred.value &&
                            (error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                                error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                                error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ||
                                error.errorCode == PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED)
                        ) {
                            _swAudioPreferred.value = true
                            rebuildPlayerAtPosition(
                                mode = DecoderMode.HW_PLUS,
                                targetPosMs = fallbackPos,
                                autoPlay = true
                            )
                            return
                        }
                        ensureAudioTrackActive(player, player.currentTracks)
                        showGlassToast("Playback notice: ${error.errorCodeName}", isCritical = true)
                    }
                })

                if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    bindAudioEffects(player.audioSessionId)
                }
            }
    }

    fun applyGlobalSettingsToPlayer(settings: NocturneGlobalSettings) {
        val player = _exoPlayer.value
        if (player != null) {
            // Section 2.2: Always keep SeekParameters.EXACT active when not actively finger-scrubbing
            if (!_isUserScrubbing.value) {
                player.setSeekParameters(SeekParameters.EXACT)
            }
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()
            player.setAudioAttributes(audioAttributes, settings.pauseOnAudioFocusLoss)
            player.setHandleAudioBecomingNoisy(settings.autoPauseOnHeadphoneDisconnect)
        }
        if (settings.audioOutputChannelMode == AudioOutputChannelMode.DOWNMIX_5_1 && _stereoMode.value == StereoMode.STEREO) {
            stereoAudioProcessor.stereoMode = StereoMode.STEREO
        }
    }

    fun confirmResumeFromPrompt() {
        val target = _pendingResumePromptPositionMs.value ?: return
        _pendingResumePromptPositionMs.value = null
        seekTo(target)
        showGlassToast("Resumed at ${com.example.model.formatDuration(target)}")
    }

    fun dismissResumePromptAndStartOver() {
        _pendingResumePromptPositionMs.value = null
        seekTo(0L)
        showGlassToast("Starting from 00:00")
    }

    fun setMusicOnlyMode(enabled: Boolean) {
        _isMusicOnlyMode.value = enabled
        if (enabled) {
            setVideoTrackEnabled(false)
        } else {
            setVideoTrackEnabled(prefs.videoDisplaySettings.videoDisplayEnabled)
        }
    }

    fun applyMaxVideoResolutionHeight(maxHeight: Int?, maxWidth: Int? = null, enforceMinSize: Boolean = false) {
        val player = _exoPlayer.value ?: return
        val builder = player.trackSelectionParameters.buildUpon()
        if (maxHeight != null && maxHeight > 0) {
            val targetW = maxWidth?.takeIf { it > 0 } ?: ((maxHeight * 16) / 9)
            builder.setMaxVideoSize(targetW, maxHeight)
            if (enforceMinSize) {
                builder.setMinVideoSize((targetW * 3) / 4, (maxHeight * 3) / 4)
            } else {
                builder.setMinVideoSize(0, 0)
            }
        } else {
            builder.clearVideoSizeConstraints()
        }
        player.trackSelectionParameters = builder.build()
    }

    private fun buildMediaSourceForVideo(
        video: VideoItem,
        quality: StreamQualityOption?
    ): MediaSource {
        val resolvedVideo = quality?.streamUrl?.takeIf { it.isNotBlank() }
            ?: _resolvedVideoUrl.value?.takeIf { it.isNotBlank() }
            ?: video.uri.toString()
        val resolvedAudio = quality?.audioStreamUrl?.takeIf { it.isNotBlank() }
            ?: _resolvedAudioUrl.value?.takeIf { it.isNotBlank() }
        val requiredUserAgent = quality?.userAgent?.takeIf { it.isNotBlank() }
            ?: _requiredUserAgent.value.ifBlank { NetworkStreamResolver.ANDROID_VR_USER_AGENT }
        val customHeaders = quality?.requestHeaders.orEmpty()

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(requiredUserAgent)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(8000)
            .setReadTimeoutMs(8000)
            .apply {
                if (customHeaders.isNotEmpty()) {
                    setDefaultRequestProperties(customHeaders)
                }
            }

        val dataSourceFactory = DefaultDataSource.Factory(context, httpDataSourceFactory)
        val resolvedUri = Uri.parse(resolvedVideo)
        val baseMediaItem = MediaItem.Builder()
            .setUri(resolvedUri)
            .setMediaId(resolvedVideo)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(video.title)
                    .setSubtitle(video.bucketName)
                    .build()
            )
            .build()

        // Section 3.5:
        // 1. If the resolved URL contains `.m3u8` or `/manifest/hls`, build HlsMediaSource.Factory(dataSourceFactory)
        if (
            quality?.isHlsManifest == true ||
            resolvedVideo.contains(".m3u8", ignoreCase = true) ||
            resolvedVideo.contains("/manifest/hls", ignoreCase = true) ||
            resolvedVideo.contains("manifest.googlevideo.com", ignoreCase = true)
        ) {
            return HlsMediaSource.Factory(dataSourceFactory).createMediaSource(baseMediaItem)
        }

        // 2. If resolvedVideoUrl and resolvedAudioUrl are separate (adaptive 1080p/1440p/4K), build MergingMediaSource
        if (resolvedAudio != null) {
            val progressiveFactory = ProgressiveMediaSource.Factory(dataSourceFactory)
            val videoSource = progressiveFactory.createMediaSource(baseMediaItem)
            val audioSource = progressiveFactory.createMediaSource(MediaItem.fromUri(resolvedAudio))
            return MergingMediaSource(videoSource, audioSource)
        }

        // 3. Otherwise, use DefaultMediaSourceFactory(dataSourceFactory)
        return DefaultMediaSourceFactory(dataSourceFactory).createMediaSource(baseMediaItem)
    }

    fun loadAndPlayVideo(
        video: VideoItem,
        queue: List<VideoItem>,
        overrideDecoder: DecoderMode? = null,
        startFromBeginning: Boolean = false,
        streamQuality: StreamQualityOption? = null
    ) {
        val rawUriStr = video.uri.toString()
        // Section 3.1: NEVER pass a YouTube, Instagram, or webpage HTML URL directly to MediaItem.fromUri()
        if (streamQuality == null &&
            (rawUriStr.startsWith("http://", ignoreCase = true) || rawUriStr.startsWith("https://", ignoreCase = true)) &&
            !NetworkStreamResolver.isDirectPlayableMediaUrl(rawUriStr)
        ) {
            scope.launch {
                val resolved = NetworkStreamResolver.resolveStream(
                    rawUrl = rawUriStr,
                    customTitle = video.title,
                    overrideDecoder = overrideDecoder,
                    context = context
                )
                val bestOption = resolved.qualities.firstOrNull { !it.isAudioOnly && it.resolutionHeight in 720..1080 }
                    ?: resolved.qualities.firstOrNull { !it.isAudioOnly }
                    ?: resolved.qualities.firstOrNull()
                if (bestOption != null) {
                    val resolvedItem = video.copy(
                        uri = Uri.parse(bestOption.streamUrl),
                        title = resolved.title.ifBlank { video.title },
                        durationMs = if (resolved.durationSec > 0L) resolved.durationSec * 1000L else video.durationMs,
                        height = if (bestOption.resolutionHeight > 0) bestOption.resolutionHeight else video.height,
                        width = if (bestOption.resolutionWidth > 0) bestOption.resolutionWidth else video.width,
                        isSampleStream = true
                    )
                    loadAndPlayVideo(
                        video = resolvedItem,
                        queue = queue,
                        overrideDecoder = overrideDecoder,
                        startFromBeginning = startFromBeginning,
                        streamQuality = bestOption
                    )
                } else {
                    showGlassToast("Unable to extract video stream from link", isCritical = true)
                }
            }
            return
        }

        syncWithSystemVolume(forceEvenIfBoosted = false)
        activeStreamQuality = streamQuality
        _resolvedVideoUrl.value = streamQuality?.streamUrl ?: rawUriStr
        _resolvedAudioUrl.value = streamQuality?.audioStreamUrl
        _requiredUserAgent.value = streamQuality?.userAgent?.takeIf { it.isNotBlank() }
            ?: if (rawUriStr.contains("googlevideo.com", ignoreCase = true)) {
                NetworkStreamResolver.ANDROID_VR_USER_AGENT
            } else {
                NetworkStreamResolver.MOBILE_SAFARI_USER_AGENT
            }

        val global = prefs.globalSettings
        val preferredDefault = if (video.isSampleStream) {
            if (global.hwPlusNetworkDefault) DecoderMode.HW_PLUS else prefs.defaultDecoderMode
        } else {
            if (global.hwPlusLocalDefault) DecoderMode.HW_PLUS else prefs.defaultDecoderMode
        }
        val targetDecoder = overrideDecoder ?: preferredDefault
        _activeDecoder.value = targetDecoder
        if (overrideDecoder != null) {
            prefs.defaultDecoderMode = overrideDecoder
        }
        _currentVideo.value = video
        _playlistQueue.value = queue.ifEmpty { listOf(video) }
        _videoWidth.value = video.width.takeIf { it > 0 } ?: 1920
        _videoHeight.value = video.height.takeIf { it > 0 } ?: 1080
        _abPointAMs.value = null
        _abPointBMs.value = null
        _pendingResumePromptPositionMs.value = null

        // Auto-load matching .srt in same folder if enabled; never show fake demo subtitle cues
        _externalSubtitleName.value = null
        _activeSubtitleText.value = null
        var loadedMatching = false
        if (global.autoLoadMatchingSrt && !video.isSampleStream && video.path.contains(".")) {
            try {
                val srtCandidate = File(video.path.substringBeforeLast('.') + ".srt")
                if (srtCandidate.exists() && srtCandidate.canRead()) {
                    val parsed = SubtitleParser.parseRawContent(srtCandidate.readText())
                    if (parsed.isNotEmpty()) {
                        parsedSubtitleCues = parsed
                        _externalSubtitleName.value = srtCandidate.name
                        loadedMatching = true
                    }
                }
            } catch (_: Exception) {
            }
        }
        if (!loadedMatching) {
            parsedSubtitleCues = emptyList()
        }

        val savedProgress = prefs.getVideoProgress(video.uri.toString())
        val rawSavedPos = savedProgress?.positionMs ?: video.lastPositionMs
        val validSavedPos = if (video.durationMs > 0 && rawSavedPos >= video.durationMs - 2_000L) 0L else rawSavedPos

        val resumePos = when {
            startFromBeginning -> 0L
            global.resumeMode == ResumeMode.START_FROM_BEGINNING -> 0L
            global.resumeMode == ResumeMode.ASK_EVERY_TIME && validSavedPos > 3_000L -> {
                _pendingResumePromptPositionMs.value = validSavedPos
                0L
            }
            else -> validSavedPos
        }

        val player = _exoPlayer.value ?: createExoPlayerInstance(targetDecoder).also {
            _exoPlayer.value = it
        }

        if (overrideDecoder != null) {
            rebuildPlayerAtPosition(targetDecoder, resumePos, autoPlay = true)
            return
        }

        // Apply track selection parameters for HLS or unrestricted MergingMediaSource
        if (streamQuality != null && streamQuality.isHlsManifest && !streamQuality.label.startsWith("Auto", ignoreCase = true)) {
            applyMaxVideoResolutionHeight(
                maxHeight = streamQuality.resolutionHeight,
                maxWidth = streamQuality.resolutionWidth,
                enforceMinSize = true
            )
        } else {
            applyMaxVideoResolutionHeight(null)
        }

        val mediaSource = buildMediaSourceForVideo(video, streamQuality)
        player.setMediaSource(mediaSource)
        player.prepare()
        if (resumePos > 0L) {
            player.seekTo(resumePos)
        }
        player.playWhenReady = true
        _currentPositionMs.value = resumePos
        _durationMs.value = video.durationMs

        prefs.saveVideoProgress(
            uri = video.uri,
            title = video.title,
            folderName = video.bucketName,
            positionMs = if (_pendingResumePromptPositionMs.value != null) validSavedPos else resumePos,
            durationMs = video.durationMs,
            incrementPlayCount = true
        )
        onProgressSaved()
        startPositionTicker()
    }

    fun switchDecoder(newMode: DecoderMode) {
        val currentPlayer = _exoPlayer.value
        val savedPos = currentPlayer?.currentPosition ?: _currentPositionMs.value
        val wasPlaying = currentPlayer?.isPlaying ?: true
        _activeDecoder.value = newMode
        prefs.defaultDecoderMode = newMode
        rebuildPlayerAtPosition(newMode, savedPos, wasPlaying)
    }

    private fun rebuildPlayerAtPosition(mode: DecoderMode, targetPosMs: Long, autoPlay: Boolean) {
        val video = _currentVideo.value ?: return
        val oldPlayer = _exoPlayer.value
        oldPlayer?.stop()
        oldPlayer?.release()
        releaseAudioEffects()

        val newPlayer = createExoPlayerInstance(mode)
        _exoPlayer.value = newPlayer

        val quality = activeStreamQuality
        if (quality != null && quality.isHlsManifest && !quality.label.startsWith("Auto", ignoreCase = true)) {
            applyMaxVideoResolutionHeight(
                maxHeight = quality.resolutionHeight,
                maxWidth = quality.resolutionWidth,
                enforceMinSize = true
            )
        } else {
            applyMaxVideoResolutionHeight(null)
        }

        val mediaSource = buildMediaSourceForVideo(video, quality)
        newPlayer.setMediaSource(mediaSource)
        newPlayer.prepare()
        if (targetPosMs > 0L) {
            newPlayer.seekTo(targetPosMs)
        }
        newPlayer.playWhenReady = autoPlay
        _currentPositionMs.value = targetPosMs
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = scope.launch {
            var tickCount = 0
            while (isActive) {
                val player = _exoPlayer.value
                if (player != null) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: _durationMs.value
                    val canPollPosition = !_isUserScrubbing.value &&
                        (SystemClock.elapsedRealtime() - lastScrubEndRealtimeMs) >= 200L
                    if (canPollPosition) {
                        _currentPositionMs.value = pos
                    }
                    if (dur > 0L) _durationMs.value = dur

                    val effectiveSubPos = if (_isUserScrubbing.value) _currentPositionMs.value else pos
                    // Update active subtitle cue at 60fps
                    updateActiveSubtitleOverlay(effectiveSubPos)

                    // Enforce A-B Repeat Loop
                    val pointA = _abPointAMs.value
                    val pointB = _abPointBMs.value
                    if (pointA != null && pointB != null && pointB > pointA && pos >= pointB && !_isUserScrubbing.value) {
                        seekTo(pointA)
                    }

                    tickCount++
                    if (tickCount % 10 == 0) {
                        updateLiveDecoderTelemetry(player)
                    }
                    if (player.isPlaying && tickCount % 40 == 0) {
                        prefs.totalWatchedMs += 2_000L
                        saveCurrentProgressSnapshot()
                    }
                }
                delay(50L)
            }
        }
    }

    private fun updateLiveDecoderTelemetry(player: ExoPlayer) {
        val vFormat = player.videoFormat
        val aFormat = player.audioFormat
        val counters = player.videoDecoderCounters
        val fps = vFormat?.frameRate?.takeIf { it > 0f } ?: _currentVideo.value?.frameRate ?: 60f
        val dropped = counters?.droppedBufferCount ?: 0
        val vCodecChip = when (_activeDecoder.value) {
            DecoderMode.HW_PLUS -> "c2.qti.avc.decoder (HW+ Hybrid)"
            DecoderMode.HW -> "OMX.qcom.video.decoder.avc (HW)"
            DecoderMode.SW -> "c2.android.avc.decoder (SW CPU)"
        }
        val aCodecChip = if (_swAudioPreferred.value) {
            "c2.android.aac.decoder (SW Float)"
        } else {
            val mime = (aFormat?.sampleMimeType ?: "audio/mp4a-latm").substringAfterLast('/')
            "c2.qti.$mime.hw.decoder"
        }
        val bitrateKbps = (vFormat?.bitrate?.takeIf { it > 0 }?.div(1000))
            ?: if ((_videoWidth.value) >= 3800) 24_800 else 8_450
        val bufferedMs = player.totalBufferedDuration.coerceAtLeast(0L)
        val runtime = Runtime.getRuntime()
        val ramMb = ((runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)).toInt().coerceAtLeast(32)

        _liveTelemetry.value = LiveDecoderTelemetry(
            fps = fps,
            droppedFrames = dropped,
            videoCodecName = vCodecChip,
            audioCodecName = aCodecChip,
            videoBitrateKbps = bitrateKbps,
            bufferedDurationMs = bufferedMs,
            ramAllocatedMb = ramMb
        )
    }

    private fun updateActiveSubtitleOverlay(rawPositionMs: Long) {
        if (!_subtitlesEnabled.value || parsedSubtitleCues.isEmpty()) {
            _activeSubtitleText.value = null
            return
        }
        // Apply subtitle synchronization offset and speed multiplier
        val effectiveTimeMs = ((rawPositionMs - _subtitleSyncOffsetMs.value) * _subtitleSpeedMultiplier.value).toLong()
        val match = parsedSubtitleCues.firstOrNull { cue ->
            effectiveTimeMs in cue.startTimeMs..cue.endTimeMs
        }
        _activeSubtitleText.value = match?.text
    }

    fun saveCurrentProgressSnapshot() {
        val video = _currentVideo.value ?: return
        val pos = _exoPlayer.value?.currentPosition ?: _currentPositionMs.value
        val dur = (_exoPlayer.value?.duration?.takeIf { it > 0L && it != C.TIME_UNSET }) ?: _durationMs.value
        prefs.saveVideoProgress(
            uri = video.uri,
            title = video.title,
            folderName = video.bucketName,
            positionMs = pos,
            durationMs = dur,
            incrementPlayCount = false
        )
        onProgressSaved()
    }

    /**
     * Section 2.3: Called from the 144Hz `withFrameMillis` loop in NocturnePlayerScreen
     * while `isPlaying && !isScrubbing` for zero-jitter timeline synchronization.
     */
    fun syncFramePositionFromUi() {
        if (_isUserScrubbing.value) return
        val player = _exoPlayer.value ?: return
        val pos = player.currentPosition.coerceAtLeast(0L)
        _currentPositionMs.value = pos
        val dur = player.duration
        if (dur > 0L && dur != C.TIME_UNSET) {
            _durationMs.value = dur
        }
        // Enforce A-B Repeat Loop at display frame rate
        val pointA = _abPointAMs.value
        val pointB = _abPointBMs.value
        if (pointA != null && pointB != null && pointB > pointA && pos >= pointB) {
            seekTo(pointA)
        }
    }

    /**
     * Section 2.1: Direct, Side-Effect-Free Play/Pause Toggle
     */
    fun togglePlayPause() {
        val exoPlayer = _exoPlayer.value ?: return
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                exoPlayer.seekTo(0L)
            }
            exoPlayer.play()
        }
    }

    fun pause() {
        _exoPlayer.value?.let {
            it.playWhenReady = false
            it.pause()
        }
        externalAudioPlayer?.let {
            it.playWhenReady = false
            it.pause()
        }
        _isPlaying.value = false
    }

    fun enforceBackgroundPauseIfRequired(isBackgroundPlayEnabled: Boolean, isInPipMode: Boolean) {
        if (!isBackgroundPlayEnabled && !isInPipMode) {
            saveCurrentProgressSnapshot()
            _exoPlayer.value?.let {
                it.playWhenReady = false
                it.pause()
            }
            externalAudioPlayer?.let {
                it.playWhenReady = false
                it.pause()
            }
            _isPlaying.value = false
        }
    }

    fun beginScrubbing() {
        scrubReleaseJob?.cancel()
        _isUserScrubbing.value = true
        if (prefs.globalSettings.fastKeyframeScrubbing) {
            _exoPlayer.value?.setSeekParameters(SeekParameters.CLOSEST_SYNC)
        }
    }

    fun updateScrubPreviewPosition(positionMs: Long, performHardwareSeek: Boolean) {
        val dur = _durationMs.value.coerceAtLeast(1L)
        val clamped = positionMs.coerceIn(0L, dur)
        _currentPositionMs.value = clamped
        updateActiveSubtitleOverlay(clamped)
        if (performHardwareSeek) {
            _exoPlayer.value?.seekTo(clamped)
            externalAudioPlayer?.let { ext ->
                val syncTarget = (clamped - _audioSyncOffsetMs.value).coerceAtLeast(0L)
                ext.seekTo(syncTarget)
            }
        }
    }

    fun endScrubbing(finalPositionMs: Long) {
        val dur = _durationMs.value.coerceAtLeast(1L)
        val clamped = finalPositionMs.coerceIn(0L, dur)
        _currentPositionMs.value = clamped
        _exoPlayer.value?.let { player ->
            // Section 2.2: Immediately restore SeekParameters.EXACT the instant the finger lifts
            player.setSeekParameters(SeekParameters.EXACT)
            player.seekTo(clamped)
        }
        externalAudioPlayer?.let { ext ->
            val syncTarget = (clamped - _audioSyncOffsetMs.value).coerceAtLeast(0L)
            ext.seekTo(syncTarget)
        }
        updateActiveSubtitleOverlay(clamped)
        lastScrubEndRealtimeMs = SystemClock.elapsedRealtime()
        scrubReleaseJob?.cancel()
        _isUserScrubbing.value = false
    }

    fun seekTo(positionMs: Long) {
        val dur = _durationMs.value.coerceAtLeast(1L)
        val clamped = positionMs.coerceIn(0L, dur)
        _currentPositionMs.value = clamped
        lastScrubEndRealtimeMs = SystemClock.elapsedRealtime()
        _exoPlayer.value?.let { player ->
            player.setSeekParameters(SeekParameters.EXACT)
            player.seekTo(clamped)
        }
        updateActiveSubtitleOverlay(clamped)
        externalAudioPlayer?.let { ext ->
            val syncTarget = (clamped - _audioSyncOffsetMs.value).coerceAtLeast(0L)
            ext.seekTo(syncTarget)
        }
    }

    fun seekRelative(deltaMs: Long) {
        val current = _exoPlayer.value?.currentPosition ?: _currentPositionMs.value
        seekTo(current + deltaMs)
    }

    /**
     * Section 5: Supports all 12 speeds (0.1x to 5.0x)
     */
    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.1f, 5.0f)
        _playbackSpeed.value = clamped
        _exoPlayer.value?.playbackParameters = PlaybackParameters(clamped)
        externalAudioPlayer?.playbackParameters = PlaybackParameters(clamped)
    }

    fun setSpeedHold(active: Boolean, customMultiplier: Float = 2.0f) {
        val targetHold = customMultiplier.coerceIn(0.1f, 5.0f)
        if (active && !_isSpeedHoldActive.value) {
            preHoldSpeed = _playbackSpeed.value
            _isSpeedHoldActive.value = true
            _exoPlayer.value?.playbackParameters = PlaybackParameters(targetHold)
            externalAudioPlayer?.playbackParameters = PlaybackParameters(targetHold)
        } else if (!active && _isSpeedHoldActive.value) {
            _isSpeedHoldActive.value = false
            val restored = preHoldSpeed.coerceIn(0.1f, 5.0f)
            _exoPlayer.value?.playbackParameters = PlaybackParameters(restored)
            externalAudioPlayer?.playbackParameters = PlaybackParameters(restored)
        }
    }

    fun setVirtualVolume(newVirtualVol: Float) {
        val maxLimit = if (_isVolumeBoostEnabled.value) 2.0f else 1.0f
        val clamped = newVirtualVol.coerceIn(0f, maxLimit)
        _virtualVolume.value = clamped
        prefs.virtualVolume = clamped

        if (clamped > 0f && _isMuted.value) {
            _isMuted.value = false
            _exoPlayer.value?.volume = if (_externalAudioName.value != null) 0f else 1f
            externalAudioPlayer?.volume = 1f
        }

        val maxSysVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val targetSysVol = (clamped.coerceAtMost(1.0f) * maxSysVol).roundToInt().coerceIn(0, maxSysVol)
        try {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetSysVol, 0)
        } catch (_: Exception) {
        }

        applyLoudnessBoost(clamped)
    }

    fun toggleVolumeBoostEnabled(enabled: Boolean) {
        _isVolumeBoostEnabled.value = enabled
        prefs.volumeBoostEnabled = enabled
        if (!enabled && _virtualVolume.value > 1.0f) {
            setVirtualVolume(1.0f)
        } else {
            applyLoudnessBoost(_virtualVolume.value)
        }
    }

    private fun applyLoudnessBoost(virtualVol: Float) {
        val enhancer = loudnessEnhancer ?: return
        try {
            val volumePercent = (virtualVol * 100f).roundToInt()
            val drcExtraMb = if (_dialogueDrcEnabled.value) 250 else 0
            if ((volumePercent > 100 && _isVolumeBoostEnabled.value) || drcExtraMb > 0) {
                val boostMb = if (volumePercent > 100 && _isVolumeBoostEnabled.value) {
                    (volumePercent - 100) * 15
                } else 0
                val gainMb = (boostMb + drcExtraMb).coerceIn(0, 1500)
                enhancer.setTargetGain(gainMb)
                enhancer.enabled = true
            } else {
                enhancer.setTargetGain(0)
                enhancer.enabled = false
            }
        } catch (_: Exception) {
        }
    }

    // ========================================================================
    // STAGE 2 AUDIO TRACK, EXTERNAL AUDIO, STEREO MODE, SYNC & DRC
    // ========================================================================

    fun loadExternalAudioFile(uri: Uri) {
        val displayName = resolveDisplayName(uri) ?: "External_Audio.mp3"
        _externalAudioName.value = displayName
        externalAudioPlayer?.release()

        val extPlayer = ExoPlayer.Builder(context).build()
        extPlayer.setMediaItem(MediaItem.fromUri(uri))
        extPlayer.prepare()
        val syncTarget = ((_exoPlayer.value?.currentPosition ?: 0L) - _audioSyncOffsetMs.value).coerceAtLeast(0L)
        extPlayer.seekTo(syncTarget)
        extPlayer.setPlaybackSpeed(_playbackSpeed.value)
        extPlayer.playWhenReady = _isPlaying.value
        externalAudioPlayer = extPlayer

        // Mute embedded video audio while external audio track is active
        _exoPlayer.value?.volume = 0f
        showGlassToast("External Audio Loaded: $displayName")
    }

    fun clearExternalAudioFile() {
        externalAudioPlayer?.stop()
        externalAudioPlayer?.release()
        externalAudioPlayer = null
        _externalAudioName.value = null
        _exoPlayer.value?.volume = if (_isMuted.value || _isAudioTrackDisabled.value) 0f else 1f
        showGlassToast("Restored Embedded Audio Track")
    }

    private fun syncExternalAudioPlayState(playing: Boolean) {
        val ext = externalAudioPlayer ?: return
        val primaryPos = _exoPlayer.value?.currentPosition ?: _currentPositionMs.value
        val targetPos = (primaryPos - _audioSyncOffsetMs.value).coerceAtLeast(0L)
        if (kotlin.math.abs(ext.currentPosition - targetPos) > 120L) {
            ext.seekTo(targetPos)
        }
        if (playing) ext.play() else ext.pause()
    }

    fun setStereoMode(mode: StereoMode) {
        _stereoMode.value = mode
        prefs.stereoMode = mode
        stereoAudioProcessor.stereoMode = mode
        showGlassToast("Stereo Mode: ${mode.label}")
    }

    fun adjustAudioSyncOffset(deltaMs: Long) {
        val next = (_audioSyncOffsetMs.value + deltaMs).coerceIn(-5_000L, 5_000L)
        _audioSyncOffsetMs.value = next
        prefs.audioSyncOffsetMs = next
        syncExternalAudioPlayState(_isPlaying.value)
    }

    fun resetAudioSyncOffset() {
        _audioSyncOffsetMs.value = 0L
        prefs.audioSyncOffsetMs = 0L
        syncExternalAudioPlayState(_isPlaying.value)
        showGlassToast("Audio Sync Reset (0.00s)")
    }

    fun toggleAvSync(enabled: Boolean) {
        _avSyncEnabled.value = enabled
        prefs.avSyncEnabled = enabled
        showGlassToast(if (enabled) "AV Sync Lock Enabled" else "AV Sync Lock Disabled")
    }

    fun toggleDialogueDrc(enabled: Boolean) {
        _dialogueDrcEnabled.value = enabled
        prefs.dialogueDrcEnabled = enabled
        if (enabled) {
            setEqualizerEnabled(true)
            applyEqPreset(EqPreset.VOICE_DOC)
        }
        applyLoudnessBoost(_virtualVolume.value)
        showGlassToast(
            if (enabled) "Dialogue Clarity DRC: ON (1kHz–3.5kHz Boost)"
            else "Dialogue Clarity DRC: OFF"
        )
    }

    fun setAudioTrackDisabled(disabled: Boolean) {
        _isAudioTrackDisabled.value = disabled
        val player = _exoPlayer.value ?: return
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, disabled)
            .build()
        player.volume = if (disabled || _isMuted.value) 0f else 1f
        showGlassToast(if (disabled) "Audio Track Disabled" else "Audio Track Enabled")
    }

    // ========================================================================
    // STAGE 2 SUBTITLE ENGINE & LIVE CUSTOMIZATION
    // ========================================================================

    fun loadExternalSubtitleFile(uri: Uri) {
        scope.launch {
            val name = resolveDisplayName(uri) ?: "External_Subtitles.srt"
            val cues = SubtitleParser.parseFromUri(context, uri)
            if (cues.isNotEmpty()) {
                parsedSubtitleCues = cues
                _externalSubtitleName.value = name
                _subtitlesEnabled.value = true
                updateActiveSubtitleOverlay(_currentPositionMs.value)
                showGlassToast("Loaded ${cues.size} cues from $name")
            } else {
                showGlassToast("Could not parse subtitle cues from $name")
            }
        }
    }

    fun adjustSubtitleSyncOffset(deltaMs: Long) {
        val next = (_subtitleSyncOffsetMs.value + deltaMs).coerceIn(-30_000L, 30_000L)
        _subtitleSyncOffsetMs.value = next
        prefs.subtitleSyncOffsetMs = next
        updateActiveSubtitleOverlay(_currentPositionMs.value)
    }

    fun resetSubtitleSyncOffset() {
        _subtitleSyncOffsetMs.value = 0L
        prefs.subtitleSyncOffsetMs = 0L
        updateActiveSubtitleOverlay(_currentPositionMs.value)
        showGlassToast("Subtitle Sync Reset (0.00s)")
    }

    fun setSubtitleSpeedMultiplier(multiplier: Float) {
        val clamped = multiplier.coerceIn(0.50f, 2.00f)
        _subtitleSpeedMultiplier.value = clamped
        prefs.subtitleSpeedMultiplier = clamped
        updateActiveSubtitleOverlay(_currentPositionMs.value)
    }

    // ========================================================================
    // STAGE 2 EQUALIZER PRESETS & BAND CONTROLS
    // ========================================================================

    private fun bindAudioEffects(audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId <= 0) return
        releaseAudioEffects()

        try {
            loudnessEnhancer = LoudnessEnhancer(audioSessionId)
            applyLoudnessBoost(_virtualVolume.value)
        } catch (_: Exception) {
        }

        val defaultFreqs = listOf(60, 230, 910, 3600, 14000)
        try {
            val eq = Equalizer(0, audioSessionId)
            eq.enabled = _eqEnabled.value
            equalizer = eq
            val numBands = eq.numberOfBands.toInt().coerceAtLeast(5)
            val range = eq.bandLevelRange
            val minMb = range.getOrNull(0)?.toInt() ?: -1500
            val maxMb = range.getOrNull(1)?.toInt() ?: 1500
            val bands = (0 until 5).map { i ->
                val savedMb = prefs.getSavedEqBandLevel(i, 0).coerceIn(minMb, maxMb)
                if (i < eq.numberOfBands.toInt()) {
                    eq.setBandLevel(i.toShort(), savedMb.toShort())
                }
                val freq = if (i < eq.numberOfBands.toInt()) {
                    (eq.getCenterFreq(i.toShort()) / 1000)
                } else {
                    defaultFreqs[i]
                }
                EqBand(
                    index = i,
                    centerFreqHz = freq,
                    minLevelMb = minMb,
                    maxLevelMb = maxMb,
                    currentLevelMb = savedMb
                )
            }
            _eqBands.value = bands
        } catch (_: Exception) {
            _eqBands.value = defaultFreqs.mapIndexed { idx, freq ->
                EqBand(idx, freq, -1500, 1500, prefs.getSavedEqBandLevel(idx, 0))
            }
        }

        try {
            val bb = BassBoost(0, audioSessionId)
            bb.enabled = _eqEnabled.value
            if (bb.strengthSupported) {
                bb.setStrength(_bassBoostStrength.value.toShort())
            }
            bassBoost = bb
        } catch (_: Exception) {
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        _eqEnabled.value = enabled
        prefs.eqEnabled = enabled
        try {
            equalizer?.enabled = enabled
            bassBoost?.enabled = enabled
        } catch (_: Exception) {
        }
    }

    fun setEqBandLevel(bandIndex: Int, levelMb: Int, markCustom: Boolean = true) {
        val clamped = levelMb.coerceIn(-1500, 1500)
        prefs.setSavedEqBandLevel(bandIndex, clamped)
        if (markCustom) {
            _eqPreset.value = EqPreset.CUSTOM
            prefs.eqPreset = EqPreset.CUSTOM
        }
        try {
            equalizer?.setBandLevel(bandIndex.toShort(), clamped.toShort())
        } catch (_: Exception) {
        }
        _eqBands.value = _eqBands.value.map { band ->
            if (band.index == bandIndex) band.copy(currentLevelMb = clamped) else band
        }
    }

    fun applyEqPreset(preset: EqPreset) {
        _eqPreset.value = preset
        prefs.eqPreset = preset
        if (!_eqEnabled.value) {
            setEqualizerEnabled(true)
        }
        if (preset != EqPreset.CUSTOM) {
            preset.bandLevelsMb.forEachIndexed { index, mb ->
                setEqBandLevel(index, mb, markCustom = false)
            }
        }
        showGlassToast("EQ Preset: ${preset.label}")
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        _bassBoostStrength.value = clamped
        prefs.bassBoostStrength = clamped
        try {
            if (bassBoost?.strengthSupported == true) {
                bassBoost?.setStrength(clamped.toShort())
            }
        } catch (_: Exception) {
        }
    }

    fun resetEqualizer() {
        applyEqPreset(EqPreset.FLAT)
        setBassBoost(0)
    }

    // ========================================================================
    // TRACKS, VIDEO DISPLAY SWITCH & PLAYLIST QUEUE REORDERING
    // ========================================================================

    private fun updateAvailableTracks(tracks: Tracks) {
        val audioList = mutableListOf<TrackItem>()
        val subList = mutableListOf<TrackItem>()

        tracks.groups.forEachIndexed { groupIdx, group ->
            val trackType = group.type
            for (trackIdx in 0 until group.length) {
                val format = group.getTrackFormat(trackIdx)
                val selected = group.isTrackSelected(trackIdx)
                val lang = format.language?.uppercase() ?: "UND"
                val mimeShort = (format.sampleMimeType ?: "audio/aac")
                    .substringAfterLast('/')
                    .uppercase()
                val channelLabel = when (format.channelCount) {
                    1 -> "Mono 1.0"
                    2 -> "Stereo 2.0"
                    6 -> "Surround 5.1ch"
                    8 -> "Surround 7.1ch"
                    else -> if (format.channelCount > 0) "${format.channelCount}ch" else "Stereo 2.0"
                }
                val bitrateLabel = if (format.bitrate > 0) "${format.bitrate / 1000} kbps" else "320 kbps"
                val label = format.label ?: when (trackType) {
                    C.TRACK_TYPE_AUDIO -> "Audio Track ${audioList.size + 1} ($lang)"
                    C.TRACK_TYPE_TEXT -> "Subtitle ${subList.size + 1} ($lang)"
                    else -> "Track ${trackIdx + 1}"
                }
                val codec = "$mimeShort • $channelLabel • $bitrateLabel"
                val item = TrackItem(
                    groupIndex = groupIdx,
                    trackIndex = trackIdx,
                    id = format.id ?: "$groupIdx:$trackIdx",
                    label = label,
                    language = lang,
                    codecInfo = codec,
                    isSelected = selected && !_isAudioTrackDisabled.value
                )
                if (trackType == C.TRACK_TYPE_AUDIO) {
                    audioList.add(item)
                } else if (trackType == C.TRACK_TYPE_TEXT) {
                    subList.add(item)
                }
            }
        }
        _audioTracks.value = audioList
        _subtitleTracks.value = subList
    }

    fun selectTrack(track: TrackItem) {
        val player = _exoPlayer.value ?: return
        _isAudioTrackDisabled.value = false
        clearExternalAudioFile()
        val groups = player.currentTracks.groups
        if (track.groupIndex !in groups.indices) return
        val group = groups[track.groupIndex]
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, track.trackIndex))
            .build()
        player.volume = if (_isMuted.value) 0f else 1f
        showGlassToast("Selected: ${track.label}")
    }

    fun toggleSubtitlesEnabled(enabled: Boolean) {
        _subtitlesEnabled.value = enabled
        val player = _exoPlayer.value
        if (player != null) {
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
                .build()
        }
        updateActiveSubtitleOverlay(_currentPositionMs.value)
        showGlassToast(if (enabled) "Subtitles Enabled" else "Subtitles Off")
    }

    fun toggleSwAudioPreferred(enabled: Boolean) {
        _swAudioPreferred.value = enabled
        prefs.swAudioPreferred = enabled
        val player = _exoPlayer.value
        val pos = player?.currentPosition ?: _currentPositionMs.value
        val playing = player?.isPlaying ?: true
        rebuildPlayerAtPosition(_activeDecoder.value, pos, playing)
        showGlassToast(if (enabled) "SW Audio Decoder Active" else "Hardware Audio Active")
    }

    fun setVideoTrackEnabled(enabled: Boolean) {
        val player = _exoPlayer.value ?: return
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, !enabled)
            .build()
        showGlassToast(if (enabled) "Video Display Enabled" else "Audio-Only Mode (Video Off)")
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val current = _playlistQueue.value.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices) return
        val item = current.removeAt(fromIndex)
        current.add(toIndex, item)
        _playlistQueue.value = current
    }

    fun removeFromQueue(index: Int) {
        val current = _playlistQueue.value.toMutableList()
        if (index !in current.indices || current.size <= 1) return
        current.removeAt(index)
        _playlistQueue.value = current
    }

    fun toggleMute() {
        val next = !_isMuted.value
        _isMuted.value = next
        _exoPlayer.value?.volume = if (next || _externalAudioName.value != null) 0f else 1f
        externalAudioPlayer?.volume = if (next) 0f else 1f
        showGlassToast(if (next) "Audio Muted" else "Audio Unmuted")
    }

    fun cycleAspectRatio(): AspectRatioMode {
        val modes = AspectRatioMode.entries
        val next = modes[(_aspectRatioMode.value.ordinal + 1) % modes.size]
        _aspectRatioMode.value = next
        showGlassToast(next.label)
        return next
    }

    fun setAspectRatioMode(mode: AspectRatioMode) {
        _aspectRatioMode.value = mode
        showGlassToast(mode.label)
    }

    fun cycleLoopMode(): LoopMode {
        val next = if (_loopMode.value == LoopMode.LOOP_ONE) LoopMode.OFF else LoopMode.LOOP_ONE
        _loopMode.value = next
        _exoPlayer.value?.repeatMode = when (next) {
            LoopMode.LOOP_ONE -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        showGlassToast(next.label)
        return next
    }

    fun cycleRotationMode(): ScreenRotationMode {
        val modes = ScreenRotationMode.entries
        val next = modes[(_rotationMode.value.ordinal + 1) % modes.size]
        _rotationMode.value = next
        showGlassToast("Orientation: ${next.label}")
        return next
    }

    fun toggleShuffle() {
        val next = !_isShuffleEnabled.value
        _isShuffleEnabled.value = next
        if (next && _playlistQueue.value.size > 1) {
            val current = _currentVideo.value
            val others = _playlistQueue.value.filter { it.uri != current?.uri }.shuffled()
            _playlistQueue.value = if (current != null) listOf(current) + others else others
        }
        showGlassToast(if (next) "Queue Shuffle On" else "Queue Shuffle Off")
    }

    /**
     * Section 4.3: Cycles through Set Point A -> Set Point B (loops playback continuously between A and B) -> Clear A-B
     */
    fun cycleAbRepeatQuickAction(): Boolean {
        val a = _abPointAMs.value
        val b = _abPointBMs.value
        return when {
            a == null -> {
                setAbPointA()
                true
            }
            b == null -> {
                val pos = (_exoPlayer.value?.currentPosition ?: _currentPositionMs.value).coerceAtLeast(0L)
                if (pos > a + 300L) {
                    setAbPointB()
                } else {
                    val fallbackB = (a + 5_000L).coerceAtMost(_durationMs.value.coerceAtLeast(a + 1_000L))
                    _abPointBMs.value = fallbackB
                    showGlassToast("A-B Loop Active (${com.example.model.formatDuration(a)} - ${com.example.model.formatDuration(fallbackB)})")
                }
                true
            }
            else -> {
                clearAbRepeat()
                false
            }
        }
    }

    fun setAbPointA() {
        val pos = (_exoPlayer.value?.currentPosition ?: _currentPositionMs.value).coerceAtLeast(0L)
        _abPointAMs.value = pos
        if (_abPointBMs.value != null && _abPointBMs.value!! <= pos) {
            _abPointBMs.value = null
        }
        showGlassToast("Point A set: ${com.example.model.formatDuration(pos)}")
    }

    fun setAbPointB() {
        val pos = (_exoPlayer.value?.currentPosition ?: _currentPositionMs.value).coerceAtLeast(0L)
        val pointA = _abPointAMs.value ?: 0L
        if (pos > pointA + 300L) {
            _abPointBMs.value = pos
            showGlassToast("A-B Loop Active (${com.example.model.formatDuration(pointA)} - ${com.example.model.formatDuration(pos)})")
        } else {
            showGlassToast("Point B must be after Point A")
        }
    }

    fun clearAbRepeat() {
        _abPointAMs.value = null
        _abPointBMs.value = null
        showGlassToast("A-B Repeat Cleared")
    }

    fun startSleepTimer(minutes: Int?, endOfVideo: Boolean = false) {
        sleepTimerJob?.cancel()
        _sleepAtEndOfVideo.value = endOfVideo
        if (endOfVideo) {
            _sleepTimerRemainingSec.value = null
            showGlassToast("Sleep Timer: End of Video")
            return
        }
        if (minutes == null || minutes <= 0) {
            _sleepTimerRemainingSec.value = null
            showGlassToast("Sleep Timer Off")
            return
        }
        val totalSec = minutes * 60L
        _sleepTimerRemainingSec.value = totalSec
        showGlassToast("Sleep Timer: ${minutes}m")
        sleepTimerJob = scope.launch {
            var rem = totalSec
            while (rem > 0 && isActive) {
                delay(1_000L)
                rem--
                _sleepTimerRemainingSec.value = rem
            }
            if (rem <= 0L) {
                pause()
                _sleepTimerRemainingSec.value = null
                showGlassToast("Sleep Timer paused playback")
            }
        }
    }

    fun playNext(): Boolean {
        val queue = _playlistQueue.value
        val cur = _currentVideo.value ?: return false
        if (queue.isEmpty()) return false

        val nextVideo = if (_isShuffleEnabled.value && queue.size > 1) {
            queue.filter { it.uri != cur.uri }.randomOrNull() ?: queue.first()
        } else {
            val idx = queue.indexOfFirst { it.uri == cur.uri }
            if (idx in 0 until queue.lastIndex) {
                queue[idx + 1]
            } else if (_loopMode.value == LoopMode.LOOP_FOLDER) {
                queue.first()
            } else {
                null
            }
        }
        return if (nextVideo != null) {
            loadAndPlayVideo(nextVideo, queue, startFromBeginning = true)
            true
        } else {
            showGlassToast("End of folder queue")
            false
        }
    }

    fun playPrevious(): Boolean {
        val player = _exoPlayer.value
        if ((player?.currentPosition ?: 0L) > 5_000L) {
            seekTo(0L)
            return true
        }
        val queue = _playlistQueue.value
        val cur = _currentVideo.value ?: return false
        val idx = queue.indexOfFirst { it.uri == cur.uri }
        val prevVideo = if (idx > 0) {
            queue[idx - 1]
        } else if (_loopMode.value == LoopMode.LOOP_FOLDER && queue.isNotEmpty()) {
            queue.last()
        } else {
            null
        }
        return if (prevVideo != null) {
            loadAndPlayVideo(prevVideo, queue, startFromBeginning = true)
            true
        } else {
            seekTo(0L)
            true
        }
    }

    private fun handlePlaybackEnded() {
        saveCurrentProgressSnapshot()
        if (_sleepAtEndOfVideo.value) {
            _sleepAtEndOfVideo.value = false
            pause()
            showGlassToast("Sleep Timer: Reached end of video")
            return
        }
        when (_loopMode.value) {
            LoopMode.LOOP_ONE -> {
                seekTo(0L)
                _exoPlayer.value?.play()
            }
            LoopMode.LOOP_FOLDER -> playNext()
            LoopMode.OFF -> playNext()
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return try {
            var name: String? = null
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && idx >= 0) {
                    name = cursor.getString(idx)
                }
            }
            name ?: uri.lastPathSegment
        } catch (_: Exception) {
            uri.lastPathSegment
        }
    }

    private fun releaseAudioEffects() {
        try {
            loudnessEnhancer?.release()
        } catch (_: Exception) {
        }
        loudnessEnhancer = null
        try {
            equalizer?.release()
        } catch (_: Exception) {
        }
        equalizer = null
        try {
            bassBoost?.release()
        } catch (_: Exception) {
        }
        bassBoost = null
    }

    fun release() {
        saveCurrentProgressSnapshot()
        positionTickerJob?.cancel()
        sleepTimerJob?.cancel()
        releaseAudioEffects()
        externalAudioPlayer?.release()
        externalAudioPlayer = null
        _exoPlayer.value?.release()
        _exoPlayer.value = null
    }
}
