package com.example.player

import android.content.Context
import android.media.AudioManager
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaPlayer
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.webkit.CookieManager
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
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
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mp4.Mp4Extractor
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.extractor.ts.TsExtractor
import com.example.data.NetworkStreamResolver
import com.example.data.NocturnePrefs
import com.example.model.AspectRatioMode
import com.example.model.DecoderMode
import com.example.model.EqBand
import com.example.model.EqPreset
import com.example.model.LiveDecoderTelemetry
import com.example.model.LoopMode
import com.example.model.NocturneGlobalSettings
import com.example.model.ResumeMode
import com.example.model.StereoMode
import com.example.model.StreamQualityOption
import com.example.model.SubtitleCue
import com.example.model.TrackItem
import com.example.model.VideoItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
class PlayerEngineManager(
    private val context: Context,
    private val prefs: NocturnePrefs,
    private val onProgressSaved: () -> Unit = {}
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _exoPlayerFlow = MutableStateFlow<ExoPlayer?>(null)
    val exoPlayerFlow: StateFlow<ExoPlayer?> = _exoPlayerFlow.asStateFlow()

    val exoPlayer: ExoPlayer?
        get() = _exoPlayerFlow.value

    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var systemEqualizer: Equalizer? = null
    private var systemBassBoost: BassBoost? = null

    private var positionPollerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var toastDismissJob: Job? = null
    private var fallbackRetryCount: Int = 0

    // Synchronized Fallback Audio Engine for AC3 / EAC3 / DTS / TrueHD / external audio files
    private var externalAudioPlayer: MediaPlayer? = null
    private var externalAudioActive: Boolean = false

    // Sub-Frame Timeline Interpolation state (Spec 2 & Spec 4)
    private var lastPlayerPositionMs: Long = 0L
    private var lastPositionReadRealtimeMs: Long = 0L
    private var lastKnownIsLandscape: Boolean = true

    private var baseUserPlaybackSpeed: Float = 1.0f
    private var isSpeedHoldActive: Boolean = false
    private var parsedExternalSubtitles: List<SubtitleCue> = emptyList()
    private var exoNativeCueText: String? = null

    private val _currentVideo = MutableStateFlow<VideoItem?>(null)
    val currentVideo: StateFlow<VideoItem?> = _currentVideo.asStateFlow()

    private val _playlistQueue = MutableStateFlow<List<VideoItem>>(emptyList())
    val playlistQueue: StateFlow<List<VideoItem>> = _playlistQueue.asStateFlow()

    private val _activeDecoder = MutableStateFlow(prefs.defaultDecoderMode)
    val activeDecoder: StateFlow<DecoderMode> = _activeDecoder.asStateFlow()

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

    private val _pixelWidthHeightRatio = MutableStateFlow(1.0f)
    val pixelWidthHeightRatio: StateFlow<Float> = _pixelWidthHeightRatio.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _aspectRatioMode = MutableStateFlow(prefs.getOrientationAspectRatio(isLandscape = true))
    val aspectRatioMode: StateFlow<AspectRatioMode> = _aspectRatioMode.asStateFlow()

    private val _loopMode = MutableStateFlow(LoopMode.OFF)
    val loopMode: StateFlow<LoopMode> = _loopMode.asStateFlow()

    private val _isShuffleEnabled = MutableStateFlow(false)
    val isShuffleEnabled: StateFlow<Boolean> = _isShuffleEnabled.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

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

    private val _subtitleSyncOffsetMs = MutableStateFlow(prefs.subtitleSyncOffsetMs)
    val subtitleSyncOffsetMs: StateFlow<Long> = _subtitleSyncOffsetMs.asStateFlow()

    private val _subtitleSpeedMultiplier = MutableStateFlow(prefs.subtitleSpeedMultiplier)
    val subtitleSpeedMultiplier: StateFlow<Float> = _subtitleSpeedMultiplier.asStateFlow()

    private val _activeSubtitleText = MutableStateFlow<String?>(null)
    val activeSubtitleText: StateFlow<String?> = _activeSubtitleText.asStateFlow()

    private val _audioTracks = MutableStateFlow<List<TrackItem>>(emptyList())
    val audioTracks: StateFlow<List<TrackItem>> = _audioTracks.asStateFlow()

    private val _subtitleTracks = MutableStateFlow<List<TrackItem>>(emptyList())
    val subtitleTracks: StateFlow<List<TrackItem>> = _subtitleTracks.asStateFlow()

    private val _abPointAMs = MutableStateFlow<Long?>(null)
    val abPointAMs: StateFlow<Long?> = _abPointAMs.asStateFlow()

    private val _abPointBMs = MutableStateFlow<Long?>(null)
    val abPointBMs: StateFlow<Long?> = _abPointBMs.asStateFlow()

    private val _sleepTimerRemainingSec = MutableStateFlow<Int?>(null)
    val sleepTimerRemainingSec: StateFlow<Int?> = _sleepTimerRemainingSec.asStateFlow()

    private val _sleepAtEndOfVideo = MutableStateFlow(false)
    val sleepAtEndOfVideo: StateFlow<Boolean> = _sleepAtEndOfVideo.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _eqBands = MutableStateFlow(buildDefaultEqBands())
    val eqBands: StateFlow<List<EqBand>> = _eqBands.asStateFlow()

    private val _eqEnabled = MutableStateFlow(prefs.eqEnabled)
    val eqEnabled: StateFlow<Boolean> = _eqEnabled.asStateFlow()

    private val _eqPreset = MutableStateFlow(prefs.eqPreset)
    val eqPreset: StateFlow<EqPreset> = _eqPreset.asStateFlow()

    private val _bassBoostStrength = MutableStateFlow(prefs.bassBoostStrength)
    val bassBoostStrength: StateFlow<Int> = _bassBoostStrength.asStateFlow()

    // Virtual volume 0.0f .. 2.0f (where 1.0f = 100%, 2.0f = 200% boost)
    private val _virtualVolume = MutableStateFlow(readHardwareMusicVolumeFraction())
    val virtualVolume: StateFlow<Float> = _virtualVolume.asStateFlow()

    private val _isVolumeBoostEnabled = MutableStateFlow(prefs.volumeBoostEnabled)
    val isVolumeBoostEnabled: StateFlow<Boolean> = _isVolumeBoostEnabled.asStateFlow()

    private val _liveTelemetry = MutableStateFlow(LiveDecoderTelemetry())
    val liveTelemetry: StateFlow<LiveDecoderTelemetry> = _liveTelemetry.asStateFlow()

    private val _pendingResumePromptPositionMs = MutableStateFlow<Long?>(null)
    val pendingResumePromptPositionMs: StateFlow<Long?> = _pendingResumePromptPositionMs.asStateFlow()

    // Spec 1C: Engine B (`OnyxChromelessWebVideoEngine`) state
    private val _isChromelessWebEngineActive = MutableStateFlow(false)
    val isChromelessWebEngineActive: StateFlow<Boolean> = _isChromelessWebEngineActive.asStateFlow()

    private val _chromelessWebUrl = MutableStateFlow<String?>(null)
    val chromelessWebUrl: StateFlow<String?> = _chromelessWebUrl.asStateFlow()

    private val _seekRequestGeneration = MutableStateFlow(0L)
    val seekRequestGeneration: StateFlow<Long> = _seekRequestGeneration.asStateFlow()

    private var activeStreamQuality: StreamQualityOption? = null
    private var isUserScrubbing: Boolean = false
    private var lastContinuousSeekRealtimeMs: Long = 0L

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (_isChromelessWebEngineActive.value) return
            _isPlaying.value = isPlaying
            if (isPlaying) {
                lastPlayerPositionMs = _exoPlayerFlow.value?.currentPosition?.coerceAtLeast(0L) ?: _currentPositionMs.value
                lastPositionReadRealtimeMs = SystemClock.elapsedRealtime()
                startPositionPolling()
                syncExternalAudioPlayState(play = true)
            } else {
                stopPositionPolling()
                saveCurrentProgressSnapshot()
                syncExternalAudioPlayState(play = false)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (_isChromelessWebEngineActive.value) return
            val player = _exoPlayerFlow.value ?: return
            if (playbackState == Player.STATE_READY) {
                val dur = player.duration
                if (dur != C.TIME_UNSET && dur > 0L) {
                    _durationMs.value = dur
                }
                lastPlayerPositionMs = player.currentPosition.coerceAtLeast(0L)
                lastPositionReadRealtimeMs = SystemClock.elapsedRealtime()
                attachAudioEffectsIfReady(player.audioSessionId)
                verifyAndRecoverMissingAudioTrack(player)
                updateTelemetrySnapshot(player)
            } else if (playbackState == Player.STATE_ENDED) {
                handlePlaybackEnded()
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            if (_isChromelessWebEngineActive.value) return
            // Spec 4: Gapless, Zero-Jitter Video Looping (Repeat Mode)
            // When REPEAT_MODE_ONE transitions automatically back to 00:00, snap _currentPositionMs
            // and reset the sub-frame interpolation clock immediately.
            if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION ||
                reason == Player.DISCONTINUITY_REASON_SEEK
            ) {
                val newPos = newPosition.positionMs.coerceAtLeast(0L)
                _currentPositionMs.value = newPos
                lastPlayerPositionMs = newPos
                lastPositionReadRealtimeMs = SystemClock.elapsedRealtime()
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
                attachAudioEffectsIfReady(audioSessionId)
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (_isChromelessWebEngineActive.value) return
            if (videoSize.width > 0 && videoSize.height > 0) {
                _videoWidth.value = videoSize.width
                _videoHeight.value = videoSize.height
                _pixelWidthHeightRatio.value = if (videoSize.pixelWidthHeightRatio > 0f) {
                    videoSize.pixelWidthHeightRatio
                } else {
                    1.0f
                }
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            if (_isChromelessWebEngineActive.value) return
            parseTracks(tracks)
        }

        override fun onCues(cueGroup: CueGroup) {
            if (_isChromelessWebEngineActive.value) return
            val joined = cueGroup.cues.mapNotNull { it.text?.toString()?.trim() }
                .filter { it.isNotEmpty() }
                .joinToString("\n")
            exoNativeCueText = joined.ifBlank { null }
            updateActiveSubtitleCue(_currentPositionMs.value)
        }

        override fun onPlayerError(error: PlaybackException) {
            val current = _currentVideo.value
            val currentPos = _exoPlayerFlow.value?.currentPosition?.coerceAtLeast(0L) ?: _currentPositionMs.value

            // Spec 1C: If this is a network stream (or http/https URL) and ExoPlayer triggers onPlayerError
            // for ANY reason (`ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED`, HTTP 403, etc.),
            // suppress the error message completely and immediately render `OnyxChromelessWebVideoEngine` (Engine B)!
            val rawUri = current?.uri?.toString().orEmpty()
            val isNetworkItem = current?.isSampleStream == true ||
                rawUri.startsWith("http://", ignoreCase = true) ||
                rawUri.startsWith("https://", ignoreCase = true)

            if (current != null && isNetworkItem) {
                val fallbackWebUrl = activeStreamQuality?.originalWebUrl?.takeIf { it.isNotBlank() }
                    ?: current.path.takeIf { it.startsWith("http", ignoreCase = true) }
                    ?: rawUri
                activateChromelessWebEngine(fallbackWebUrl, startPositionMs = currentPos)
                return
            }

            if (fallbackRetryCount < 2 && current != null) {
                fallbackRetryCount++
                val nextMode = when (_activeDecoder.value) {
                    DecoderMode.HW_PLUS -> DecoderMode.HW
                    DecoderMode.HW -> DecoderMode.SW
                    DecoderMode.SW -> DecoderMode.HW_PLUS
                }
                _activeDecoder.value = nextMode
                rebuildPlayerAndResume(current, currentPos, _isPlaying.value)
            }
        }
    }

    init {
        initializeExoPlayer(_activeDecoder.value)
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

    private fun buildDefaultEqBands(): List<EqBand> {
        val defaultFreqs = listOf(60, 230, 910, 3600, 14000)
        val presetLevels = prefs.eqPreset.bandLevelsMb
        return defaultFreqs.mapIndexed { idx, freq ->
            val savedMb = prefs.getSavedEqBandLevel(idx, presetLevels.getOrElse(idx) { 0 })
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
     * Spec 2: Silky-Smooth Slow-Motion Playback (`0.1x`, `0.2x`, `0.3x` to `5.0x`).
     * Force ExoPlayer's `SonicAudioProcessor` by setting `.setEnableAudioTrackPlaybackParams(false)`
     * on both `DefaultRenderersFactory` and `DefaultAudioSink.Builder`.
     */
    private fun buildRenderersFactory(mode: DecoderMode): DefaultRenderersFactory {
        val codecSelector = MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            val defaultDecoders = MediaCodecSelector.DEFAULT.getDecoderInfos(
                mimeType,
                requiresSecureDecoder,
                requiresTunnelingDecoder
            )
            if (defaultDecoders.isEmpty()) {
                defaultDecoders
            } else {
                val preferSw = (mode == DecoderMode.SW) ||
                    (_swAudioPreferred.value && mimeType.startsWith("audio/"))
                if (preferSw) {
                    defaultDecoders.sortedBy { info ->
                        val name = info.name.lowercase()
                        val isSw = name.startsWith("c2.android.") ||
                            name.startsWith("omx.google.") ||
                            name.contains(".sw.") ||
                            !info.hardwareAccelerated
                        if (isSw) 0 else 1
                    }
                } else {
                    defaultDecoders.sortedBy { info ->
                        if (info.hardwareAccelerated) 0 else 1
                    }
                }
            }
        }

        return object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink? {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(true)
                    .setEnableAudioTrackPlaybackParams(false)
                    .build()
            }
        }.apply {
            setMediaCodecSelector(codecSelector)
            setEnableDecoderFallback(true)
            setEnableAudioFloatOutput(true)
            setEnableAudioTrackPlaybackParams(false)
            setExtensionRendererMode(
                when (mode) {
                    DecoderMode.HW_PLUS -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                    DecoderMode.HW -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                    DecoderMode.SW -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
                }
            )
        }
    }

    private fun buildExtractorsFactory(): DefaultExtractorsFactory {
        return DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(true)
            .setMp4ExtractorFlags(Mp4Extractor.FLAG_WORKAROUND_IGNORE_EDIT_LISTS)
            .setTsExtractorFlags(
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS
            )
            .setTsExtractorTimestampSearchBytes(1500 * TsExtractor.TS_PACKET_SIZE)
    }

    private fun buildLoadControl(): DefaultLoadControl {
        return DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                15_000,
                60_000,
                1_000,
                2_200
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
    }

    private fun initializeExoPlayer(mode: DecoderMode) {
        releasePlayerInternal()

        val renderersFactory = buildRenderersFactory(mode)
        val extractorsFactory = buildExtractorsFactory()
        val dataSourceFactory = DefaultDataSource.Factory(context)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)

        val player = ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(buildLoadControl())
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                prefs.globalSettings.pauseOnAudioFocusLoss
            )
            .setHandleAudioBecomingNoisy(prefs.globalSettings.autoPauseOnHeadphoneDisconnect)
            .setSeekParameters(SeekParameters.EXACT)
            .build()

        // Spec 4: Gapless, Zero-Jitter Video Looping (Repeat Mode)
        player.pauseAtEndOfMediaItems = false
        player.repeatMode = if (_loopMode.value == LoopMode.LOOP_ONE) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }

        player.addListener(playerListener)
        _exoPlayerFlow.value = player
    }

    fun loadAndPlayVideo(
        video: VideoItem,
        queue: List<VideoItem> = listOf(video),
        overrideDecoder: DecoderMode? = null,
        startFromBeginning: Boolean = false,
        streamQuality: StreamQualityOption? = null
    ) {
        saveCurrentProgressSnapshot()
        stopExternalAudioFallback()
        fallbackRetryCount = 0
        parsedExternalSubtitles = emptyList()
        exoNativeCueText = null
        _externalSubtitleName.value = null
        _externalAudioName.value = null
        _activeSubtitleText.value = null
        _abPointAMs.value = null
        _abPointBMs.value = null
        _pendingResumePromptPositionMs.value = null

        // Spec 3: Smart Playback Speed Persistence:
        // When opening or advancing to another video, reset playback speed to 1.0f.
        baseUserPlaybackSpeed = 1.0f
        isSpeedHoldActive = false
        _playbackSpeed.value = 1.0f

        // Spec 9: Remember Last-Played Aspect Ratio Separately for Landscape vs. Portrait
        _aspectRatioMode.value = prefs.getOrientationAspectRatio(lastKnownIsLandscape)

        _currentVideo.value = video
        _playlistQueue.value = if (queue.isNotEmpty()) queue else listOf(video)
        activeStreamQuality = streamQuality
        if (video.width > 0 && video.height > 0) {
            _videoWidth.value = video.width
            _videoHeight.value = video.height
        }
        if (video.durationMs > 0L) {
            _durationMs.value = video.durationMs
        }

        val targetDecoder = overrideDecoder ?: _activeDecoder.value
        if (_exoPlayerFlow.value == null || _activeDecoder.value != targetDecoder) {
            _activeDecoder.value = targetDecoder
            initializeExoPlayer(targetDecoder)
        }

        val player = _exoPlayerFlow.value ?: return
        val uriString = streamQuality?.streamUrl?.takeIf { it.isNotBlank() } ?: video.uri.toString()
        val isHttpOrStream = video.isSampleStream ||
            uriString.startsWith("http://", ignoreCase = true) ||
            uriString.startsWith("https://", ignoreCase = true)

        val savedProgress = prefs.getVideoProgress(video.uri.toString())
        val savedPos = savedProgress?.positionMs ?: video.lastPositionMs
        val resumeMode = prefs.globalSettings.resumeMode
        val hasValidResume = !startFromBeginning &&
            savedPos > 3_000L &&
            (video.durationMs <= 0L || savedPos < video.durationMs - 3_000L)

        val startPosMs = when {
            !hasValidResume -> 0L
            resumeMode == ResumeMode.START_FROM_BEGINNING -> 0L
            resumeMode == ResumeMode.ASK_EVERY_TIME -> {
                _pendingResumePromptPositionMs.value = savedPos
                0L
            }
            else -> savedPos
        }

        // Spec 1A & 1C: STRICT RULE — NEVER pass an HTML webpage URL directly to ExoPlayer.setMediaItem()!
        val shouldUseChromelessWebEngine = isHttpOrStream && (
            streamQuality?.isWebEmbedFallback == true ||
                !NetworkStreamResolver.isDirectPlayableMediaUrl(uriString)
            )

        if (shouldUseChromelessWebEngine) {
            val webTargetUrl = streamQuality?.originalWebUrl?.takeIf { it.isNotBlank() }
                ?: video.path.takeIf { it.startsWith("http", ignoreCase = true) }
                ?: video.uri.toString()
            activateChromelessWebEngine(webTargetUrl, startPositionMs = startPosMs)
            return
        }

        // Engine A: Native ExoPlayer Direct Stream
        _isChromelessWebEngineActive.value = false
        _chromelessWebUrl.value = null

        val mediaSource = buildMediaSourceForVideo(video, streamQuality)
        if (mediaSource != null) {
            player.setMediaSource(mediaSource)
        } else {
            if (isHttpOrStream && !NetworkStreamResolver.isDirectPlayableMediaUrl(uriString)) {
                val webTargetUrl = streamQuality?.originalWebUrl?.takeIf { it.isNotBlank() }
                    ?: video.path.takeIf { it.startsWith("http", ignoreCase = true) }
                    ?: uriString
                activateChromelessWebEngine(webTargetUrl, startPositionMs = startPosMs)
                return
            }
            val mediaItem = MediaItem.Builder()
                .setUri(video.uri)
                .setMediaId(video.uri.toString())
                .build()
            player.setMediaItem(mediaItem)
        }

        // Spec 4: Bind repeatMode and pauseAtEndOfMediaItems = false
        player.pauseAtEndOfMediaItems = false
        player.repeatMode = if (_loopMode.value == LoopMode.LOOP_ONE) {
            Player.REPEAT_MODE_ONE
        } else {
            Player.REPEAT_MODE_OFF
        }

        player.prepare()
        if (startPosMs > 0L) {
            player.seekTo(startPosMs)
            _currentPositionMs.value = startPosMs
            lastPlayerPositionMs = startPosMs
            lastPositionReadRealtimeMs = SystemClock.elapsedRealtime()
        } else {
            _currentPositionMs.value = 0L
            lastPlayerPositionMs = 0L
            lastPositionReadRealtimeMs = SystemClock.elapsedRealtime()
        }
        player.setPlaybackParameters(PlaybackParameters(_playbackSpeed.value))
        applyVolumeAndUltraSlowAudioGuard()
        player.playWhenReady = true
    }

    /**
     * Spec 1C: Switches seamlessly to Engine B (`OnyxChromelessWebVideoEngine`) without showing any error toast.
     */
    private fun activateChromelessWebEngine(webUrl: String, startPositionMs: Long = 0L) {
        try {
            _exoPlayerFlow.value?.playWhenReady = false
            _exoPlayerFlow.value?.stop()
        } catch (_: Exception) {
        }
        _chromelessWebUrl.value = webUrl
        _isChromelessWebEngineActive.value = true
        _currentPositionMs.value = startPositionMs.coerceAtLeast(0L)
        lastPlayerPositionMs = _currentPositionMs.value
        lastPositionReadRealtimeMs = SystemClock.elapsedRealtime()
        _isPlaying.value = true
    }

    fun onChromelessWebBridgeSynced(positionMs: Long, durationMs: Long, isPlayingNow: Boolean) {
        if (!_isChromelessWebEngineActive.value) return
        if (!isUserScrubbing) {
            _currentPositionMs.value = positionMs
            lastPlayerPositionMs = positionMs
            lastPositionReadRealtimeMs = SystemClock.elapsedRealtime()
        }
        if (durationMs > 0L) {
            _durationMs.value = durationMs
        }
        _isPlaying.value = isPlayingNow
    }

    fun onChromelessWebDimensions(width: Int, height: Int) {
        if (!_isChromelessWebEngineActive.value) return
        if (width > 0 && height > 0) {
            _videoWidth.value = width
            _videoHeight.value = height
            _pixelWidthHeightRatio.value = 1.0f
        }
    }

    fun onChromelessWebEnded() {
        if (!_isChromelessWebEngineActive.value) return
        handlePlaybackEnded()
    }

    private fun buildMediaSourceForVideo(
        video: VideoItem,
        streamQuality: StreamQualityOption?
    ): MediaSource? {
        val uriString = streamQuality?.streamUrl?.takeIf { it.isNotBlank() } ?: video.uri.toString()
        val isHttp = uriString.startsWith("http://", ignoreCase = true) ||
            uriString.startsWith("https://", ignoreCase = true)

        if (!isHttp && streamQuality == null) {
            return null
        }

        // Spec 1A Guard: Never build an ExoPlayer MediaSource for a raw webpage HTML URL
        if (isHttp && !NetworkStreamResolver.isDirectPlayableMediaUrl(uriString)) {
            return null
        }

        val userAgent = streamQuality?.userAgent?.takeIf { it.isNotBlank() }
            ?: if (uriString.contains("googlevideo.com", ignoreCase = true)) {
                NetworkStreamResolver.ANDROID_VR_USER_AGENT
            } else {
                NetworkStreamResolver.MOBILE_SAFARI_USER_AGENT
            }

        val defaultHeaders = mutableMapOf<String, String>()
        if (uriString.contains("googlevideo.com", ignoreCase = true) ||
            uriString.contains("youtube.com", ignoreCase = true)
        ) {
            defaultHeaders["Origin"] = "https://www.youtube.com"
            defaultHeaders["Referer"] = "https://www.youtube.com/"
            val ytCookie = try {
                CookieManager.getInstance().getCookie("https://www.youtube.com").orEmpty()
            } catch (_: Throwable) {
                ""
            }
            if (ytCookie.isNotBlank()) {
                defaultHeaders["Cookie"] = ytCookie
            }
        } else if (uriString.contains("cdninstagram.com", ignoreCase = true) ||
            uriString.contains("fbcdn.net", ignoreCase = true) ||
            uriString.contains("instagram.com", ignoreCase = true)
        ) {
            defaultHeaders["Referer"] = "https://www.instagram.com/"
            val igCookie = try {
                CookieManager.getInstance().getCookie("https://www.instagram.com").orEmpty()
            } catch (_: Throwable) {
                ""
            }
            if (igCookie.isNotBlank()) {
                defaultHeaders["Cookie"] = igCookie
            }
        }
        streamQuality?.requestHeaders?.forEach { (k, v) ->
            defaultHeaders[k] = v
        }

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(userAgent)
            .setDefaultRequestProperties(defaultHeaders)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(8_000)
            .setReadTimeoutMs(12_000)

        val dataSourceFactory = DefaultDataSource.Factory(context, httpDataSourceFactory)
        val extractorsFactory = buildExtractorsFactory()

        val isHls = streamQuality?.isHlsManifest == true ||
            uriString.contains(".m3u8", ignoreCase = true) ||
            uriString.contains("/manifest/hls", ignoreCase = true)

        if (isHls) {
            val hlsItem = MediaItem.Builder()
                .setUri(Uri.parse(uriString))
                .setMimeType(MimeTypes.APPLICATION_M3U8)
                .setMediaId(video.uri.toString())
                .build()
            return HlsMediaSource.Factory(dataSourceFactory)
                .setAllowChunklessPreparation(true)
                .createMediaSource(hlsItem)
        }

        val videoItem = MediaItem.Builder()
            .setUri(Uri.parse(uriString))
            .setMediaId(video.uri.toString())
            .build()
        val videoSource = ProgressiveMediaSource.Factory(dataSourceFactory, extractorsFactory)
            .createMediaSource(videoItem)

        val audioUrl = streamQuality?.audioStreamUrl
        if (!audioUrl.isNullOrBlank()) {
            val audioItem = MediaItem.Builder()
                .setUri(Uri.parse(audioUrl))
                .setMediaId("${video.uri}_audio")
                .build()
            val audioSource = ProgressiveMediaSource.Factory(dataSourceFactory, extractorsFactory)
                .createMediaSource(audioItem)
            return MergingMediaSource(true, videoSource, audioSource)
        }

        return videoSource
    }

    private fun rebuildPlayerAndResume(video: VideoItem, positionMs: Long, playWhenReady: Boolean) {
        initializeExoPlayer(_activeDecoder.value)
        val player = _exoPlayerFlow.value ?: return
        val source = buildMediaSourceForVideo(video, activeStreamQuality)
        if (source != null) {
            player.setMediaSource(source)
        } else {
            val mediaItem = MediaItem.Builder()
                .setUri(video.uri)
                .setMediaId(video.uri.toString())
                .build()
            player.setMediaItem(mediaItem)
        }
        player.prepare()
        if (positionMs > 0L) {
            player.seekTo(positionMs)
        }
        player.setPlaybackParameters(PlaybackParameters(_playbackSpeed.value))
        applyVolumeAndUltraSlowAudioGuard()
        player.playWhenReady = playWhenReady
    }

    fun switchDecoder(newMode: DecoderMode) {
        _activeDecoder.value = newMode
        prefs.defaultDecoderMode = newMode
        val current = _currentVideo.value ?: return
        if (_isChromelessWebEngineActive.value) return
        val pos = _exoPlayerFlow.value?.currentPosition?.coerceAtLeast(0L) ?: 0L
        val wasPlaying = _isPlaying.value
        rebuildPlayerAndResume(current, pos, wasPlaying)
    }

    fun setMusicOnlyMode(enabled: Boolean) {
        _isMusicOnlyMode.value = enabled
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

    fun confirmResumeFromPrompt() {
        val pos = _pendingResumePromptPositionMs.value ?: return
        _pendingResumePromptPositionMs.value = null
        seekTo(pos)
    }

    fun dismissResumePromptAndStartOver() {
        _pendingResumePromptPositionMs.value = null
        seekTo(0L)
    }

    fun togglePlayPause() {
        if (_isChromelessWebEngineActive.value) {
            _isPlaying.value = !_isPlaying.value
            return
        }
        val player = _exoPlayerFlow.value ?: return
        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0L)
            syncExternalAudioSeek(0L)
            player.playWhenReady = true
        } else {
            player.playWhenReady = !player.playWhenReady
        }
    }

    fun pause() {
        if (_isChromelessWebEngineActive.value) {
            _isPlaying.value = false
            saveCurrentProgressSnapshot()
            return
        }
        _exoPlayerFlow.value?.let { player ->
            player.playWhenReady = false
            player.pause()
        }
        syncExternalAudioPlayState(play = false)
        saveCurrentProgressSnapshot()
    }

    fun play() {
        if (_isChromelessWebEngineActive.value) {
            _isPlaying.value = true
            return
        }
        _exoPlayerFlow.value?.let { player ->
            player.playWhenReady = true
            player.play()
        }
        syncExternalAudioPlayState(play = true)
    }

    fun enforceBackgroundPauseIfRequired(
        isBackgroundPlayEnabled: Boolean,
        isInPipMode: Boolean
    ) {
        if (!isBackgroundPlayEnabled && !_isMusicOnlyMode.value && !isInPipMode) {
            pause()
        }
    }

    fun beginScrubbing() {
        isUserScrubbing = true
    }

    fun updateScrubPreviewPosition(targetPosMs: Long, shouldHardwareSeek: Boolean) {
        isUserScrubbing = true
        val dur = _durationMs.value
        val clamped = if (dur > 0L) targetPosMs.coerceIn(0L, dur) else targetPosMs.coerceAtLeast(0L)
        _currentPositionMs.value = clamped
        lastPlayerPositionMs = clamped
        lastPositionReadRealtimeMs = SystemClock.elapsedRealtime()
        updateActiveSubtitleCue(clamped)

        if (!shouldHardwareSeek) return

        val now = SystemClock.elapsedRealtime()
        if (_isChromelessWebEngineActive.value) {
            if (now - lastContinuousSeekRealtimeMs >= 60L) {
                lastContinuousSeekRealtimeMs = now
                _seekRequestGeneration.value = _seekRequestGeneration.value + 1L
            }
            return
        }

        if (now - lastContinuousSeekRealtimeMs >= 45L) {
            lastContinuousSeekRealtimeMs = now
            val player = _exoPlayerFlow.value ?: return
            player.setSeekParameters(
                if (prefs.globalSettings.fastKeyframeScrubbing) SeekParameters.CLOSEST_SYNC
                else SeekParameters.EXACT
            )
            player.seekTo(clamped)
        }
    }

    fun endScrubbing(finalPosMs: Long) {
        val dur = _durationMs.value
        val clamped = if (dur > 0L) finalPosMs.coerceIn(0L, dur) else finalPosMs.coerceAtLeast(0L)
        _currentPositionMs.value = clamped
        lastPlayerPositionMs = clamped
        lastPositionReadRealtimeMs = SystemClock.elapsedRealtime()
        updateActiveSubtitleCue(clamped)

        if (_isChromelessWebEngineActive.value) {
            _seekRequestGeneration.value = _seekRequestGeneration.value + 1L
            isUserScrubbing = false
            return
        }

        val player = _exoPlayerFlow.value
        if (player != null) {
            player.setSeekParameters(SeekParameters.EXACT)
            player.seekTo(clamped)
        }
        syncExternalAudioSeek(clamped)
        isUserScrubbing = false
    }

    fun seekTo(positionMs: Long) {
        val dur = _durationMs.value
        val clamped = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        _currentPositionMs.value = clamped
        lastPlayerPositionMs = clamped
        lastPositionReadRealtimeMs = SystemClock.elapsedRealtime()
        updateActiveSubtitleCue(clamped)

        if (_isChromelessWebEngineActive.value) {
            _seekRequestGeneration.value = _seekRequestGeneration.value + 1L
            return
        }

        _exoPlayerFlow.value?.let { player ->
            player.setSeekParameters(SeekParameters.EXACT)
            player.seekTo(clamped)
        }
        syncExternalAudioSeek(clamped)
    }

    fun seekRelative(deltaMs: Long) {
        seekTo(_currentPositionMs.value + deltaMs)
    }

    /**
     * Spec 2: Silky-Smooth Slow-Motion Playback (`0.1x`, `0.2x`, `0.3x` to `5.0x`)
     * - Clamps speed in `0.1f..5.0f`.
     * - Ultra-Slow Audio Guard (`< 0.25f`): mutes audio output at `0.1x` and `0.2x` so audio buffer underflows
     *   never freeze or stall video frame decoding; restores audio automatically at `>= 0.25f`.
     */
    fun setPlaybackSpeed(speed: Float) {
        val rounded = ((speed * 10f).roundToInt() / 10f).coerceIn(0.1f, 5.0f)
        if (!_isChromelessWebEngineActive.value) {
            val playerPos = _exoPlayerFlow.value?.currentPosition?.coerceAtLeast(0L)
            if (playerPos != null) {
                lastPlayerPositionMs = playerPos
                lastPositionReadRealtimeMs = SystemClock.elapsedRealtime()
            }
        }
        baseUserPlaybackSpeed = rounded
        if (!isSpeedHoldActive) {
            _playbackSpeed.value = rounded
            _exoPlayerFlow.value?.setPlaybackParameters(PlaybackParameters(rounded))
            applyVolumeAndUltraSlowAudioGuard()
        }
    }

    fun setSpeedHold(active: Boolean, multiplier: Float) {
        if (!_isChromelessWebEngineActive.value) {
            val playerPos = _exoPlayerFlow.value?.currentPosition?.coerceAtLeast(0L)
            if (playerPos != null) {
                lastPlayerPositionMs = playerPos
                lastPositionReadRealtimeMs = SystemClock.elapsedRealtime()
            }
        }
        isSpeedHoldActive = active
        val target = if (active) multiplier.coerceIn(0.1f, 5.0f) else baseUserPlaybackSpeed
        _playbackSpeed.value = target
        _exoPlayerFlow.value?.setPlaybackParameters(PlaybackParameters(target))
        applyVolumeAndUltraSlowAudioGuard()
    }

    private fun applyVolumeAndUltraSlowAudioGuard() {
        val player = _exoPlayerFlow.value
        val isUltraSlow = _playbackSpeed.value < 0.25f
        val effectivePlayerVol = when {
            externalAudioActive -> 0f
            _isAudioTrackDisabled.value -> 0f
            _isMuted.value -> 0f
            isUltraSlow -> 0f
            else -> _virtualVolume.value.coerceIn(0f, 1.0f)
        }
        player?.volume = effectivePlayerVol

        if (externalAudioActive) {
            val extVol = if (_isMuted.value || _isAudioTrackDisabled.value || isUltraSlow) {
                0f
            } else {
                _virtualVolume.value.coerceIn(0f, 1.0f)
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
     * Spec 9: Remember Last-Played Aspect Ratio Separately for Landscape vs. Portrait.
     */
    fun applyOrientationAspectRatio(isLandscape: Boolean) {
        lastKnownIsLandscape = isLandscape
        _aspectRatioMode.value = prefs.getOrientationAspectRatio(isLandscape)
    }

    /**
     * Spec 9 & Spec 10: Cycle strictly through enabled aspect ratios from `Settings -> Player & Gestures`
     * and save the choice to the active orientation's preference (`player_aspect_landscape` vs `player_aspect_portrait`).
     */
    fun cycleAspectRatio(isLandscape: Boolean = lastKnownIsLandscape): AspectRatioMode {
        lastKnownIsLandscape = isLandscape
        val enabledSet = prefs.globalSettings.enabledAspectRatios
        val enabledModes = AspectRatioMode.entries.filter { enabledSet.contains(it.name) }
            .ifEmpty { listOf(AspectRatioMode.FIT) }

        val currentIdx = enabledModes.indexOf(_aspectRatioMode.value)
        val next = if (currentIdx >= 0) {
            enabledModes[(currentIdx + 1) % enabledModes.size]
        } else {
            enabledModes.first()
        }
        _aspectRatioMode.value = next
        prefs.setOrientationAspectRatio(isLandscape, next)
        return next
    }

    fun setAspectRatioMode(mode: AspectRatioMode, isLandscape: Boolean = lastKnownIsLandscape) {
        lastKnownIsLandscape = isLandscape
        _aspectRatioMode.value = mode
        prefs.setOrientationAspectRatio(isLandscape, mode)
    }

    /**
     * Spec 4: Gapless, Zero-Jitter Video Looping (Repeat Mode).
     * Binds Loop toggle directly to `exoPlayer.repeatMode = Player.REPEAT_MODE_ONE` and `pauseAtEndOfMediaItems = false`.
     */
    fun cycleLoopMode(): LoopMode {
        val modes = LoopMode.entries
        val next = modes[(_loopMode.value.ordinal + 1) % modes.size]
        _loopMode.value = next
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
        return next
    }

    fun toggleMute(): Boolean {
        val next = !_isMuted.value
        _isMuted.value = next
        applyVolumeAndUltraSlowAudioGuard()
        return next
    }

    fun setVirtualVolume(volume: Float) {
        val maxAllowed = if (_isVolumeBoostEnabled.value) 2.0f else 1.0f
        val clamped = volume.coerceIn(0f, maxAllowed)
        _virtualVolume.value = clamped
        _isMuted.value = (clamped <= 0.001f)
        prefs.virtualVolume = clamped

        val maxHw = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val hwFraction = clamped.coerceAtMost(1.0f)
        val targetHwIndex = (hwFraction * maxHw).roundToInt().coerceIn(0, maxHw)
        try {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetHwIndex, 0)
        } catch (_: SecurityException) {
        }

        applyVolumeAndUltraSlowAudioGuard()
        applyAudioEffectsGain()
    }

    fun syncWithSystemVolume(forceEvenIfBoosted: Boolean = false) {
        val hwFraction = readHardwareMusicVolumeFraction()
        if (forceEvenIfBoosted || _virtualVolume.value <= 1.0f || hwFraction < 1.0f) {
            _virtualVolume.value = hwFraction
            _isMuted.value = (hwFraction <= 0.001f)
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
        if (_isChromelessWebEngineActive.value) return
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
        _stereoMode.value = mode
        prefs.stereoMode = mode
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
        val player = _exoPlayerFlow.value
        if (player != null) {
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
                .build()
        }
        updateActiveSubtitleCue(_currentPositionMs.value)
    }

    fun loadExternalSubtitleFile(uri: Uri) {
        val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Subtitles.srt"
        _externalSubtitleName.value = name
        _subtitlesEnabled.value = true
        scope.launch(Dispatchers.IO) {
            val cues = parseSrtOrVttSubtitleFile(uri)
            withContext(Dispatchers.Main) {
                parsedExternalSubtitles = cues
                updateActiveSubtitleCue(_currentPositionMs.value)
            }
        }
    }

    private fun parseSrtOrVttSubtitleFile(uri: Uri): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val text = BufferedReader(InputStreamReader(stream)).readText()
                val blocks = text.replace("\r\n", "\n").split(Regex("\n\n+"))
                val timeRegex = Regex("""(\d{1,2}):(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{3})""")
                for (block in blocks) {
                    val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
                    val timeIdx = lines.indexOfFirst { timeRegex.containsMatchIn(it) }
                    if (timeIdx >= 0) {
                        val m = timeRegex.find(lines[timeIdx]) ?: continue
                        val startMs = parseTimestampMs(m.groupValues[1], m.groupValues[2], m.groupValues[3], m.groupValues[4])
                        val endMs = parseTimestampMs(m.groupValues[5], m.groupValues[6], m.groupValues[7], m.groupValues[8])
                        val cueText = lines.drop(timeIdx + 1).joinToString("\n")
                            .replace(Regex("<[^>]*>"), "")
                            .trim()
                        if (cueText.isNotEmpty() && endMs > startMs) {
                            cues.add(SubtitleCue(startTimeMs = startMs, endTimeMs = endMs, text = cueText))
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
            return
        }
        if (parsedExternalSubtitles.isNotEmpty()) {
            val effectiveMs = ((positionMs - _subtitleSyncOffsetMs.value) * _subtitleSpeedMultiplier.value).toLong()
            val match = parsedExternalSubtitles.firstOrNull {
                effectiveMs in it.startTimeMs..it.endTimeMs
            }
            _activeSubtitleText.value = match?.text
        } else {
            _activeSubtitleText.value = exoNativeCueText
        }
    }

    fun adjustSubtitleSyncOffset(deltaMs: Long) {
        val next = (_subtitleSyncOffsetMs.value + deltaMs).coerceIn(-10_000L, 10_000L)
        _subtitleSyncOffsetMs.value = next
        prefs.subtitleSyncOffsetMs = next
        updateActiveSubtitleCue(_currentPositionMs.value)
    }

    fun resetSubtitleSyncOffset() {
        _subtitleSyncOffsetMs.value = 0L
        prefs.subtitleSyncOffsetMs = 0L
        updateActiveSubtitleCue(_currentPositionMs.value)
    }

    fun setSubtitleSpeedMultiplier(multiplier: Float) {
        val clamped = multiplier.coerceIn(0.5f, 2.0f)
        _subtitleSpeedMultiplier.value = clamped
        prefs.subtitleSpeedMultiplier = clamped
        updateActiveSubtitleCue(_currentPositionMs.value)
    }

    fun selectTrack(track: TrackItem) {
        val player = _exoPlayerFlow.value ?: return
        val groups = player.currentTracks.groups
        if (track.groupIndex !in groups.indices) return
        val group = groups[track.groupIndex]
        val override = TrackSelectionOverride(group.mediaTrackGroup, listOf(track.trackIndex))
        val isSub = group.type == C.TRACK_TYPE_TEXT
        val builder = player.trackSelectionParameters.buildUpon()
            .setOverrideForType(override)
        if (isSub) {
            _subtitlesEnabled.value = true
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        } else {
            _isAudioTrackDisabled.value = false
            builder.setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            applyVolumeAndUltraSlowAudioGuard()
        }
        player.trackSelectionParameters = builder.build()
    }

    fun setAbPointA() {
        _abPointAMs.value = _currentPositionMs.value
        val b = _abPointBMs.value
        if (b != null && b <= (_abPointAMs.value ?: 0L)) {
            _abPointBMs.value = null
        }
    }

    fun setAbPointB() {
        val current = _currentPositionMs.value
        val a = _abPointAMs.value ?: 0L
        if (current > a + 300L) {
            _abPointBMs.value = current
        }
    }

    fun clearAbRepeat() {
        _abPointAMs.value = null
        _abPointBMs.value = null
    }

    fun cycleAbRepeatQuickAction(): Boolean {
        return when {
            _abPointAMs.value == null -> {
                setAbPointA()
                true
            }
            _abPointBMs.value == null -> {
                setAbPointB()
                true
            }
            else -> {
                clearAbRepeat()
                false
            }
        }
    }

    fun startSleepTimer(minutes: Int?, endOfVideo: Boolean = false) {
        sleepTimerJob?.cancel()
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
            while (rem > 0) {
                delay(1_000L)
                rem -= 1
                _sleepTimerRemainingSec.value = rem
            }
            _sleepTimerRemainingSec.value = null
            pause()
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val current = _playlistQueue.value.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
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

    fun playNext() {
        val queue = _playlistQueue.value
        if (queue.isEmpty()) return
        val currentUri = _currentVideo.value?.uri
        val currentIdx = queue.indexOfFirst { it.uri == currentUri }.coerceAtLeast(0)
        val nextIdx = if (_isShuffleEnabled.value && queue.size > 1) {
            queue.indices.filter { it != currentIdx }.random()
        } else {
            val candidate = currentIdx + 1
            if (candidate > queue.lastIndex) {
                if (_loopMode.value == LoopMode.LOOP_FOLDER) 0 else return
            } else {
                candidate
            }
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
            seekTo(0L)
            return
        }
        val currentUri = _currentVideo.value?.uri
        val currentIdx = queue.indexOfFirst { it.uri == currentUri }.coerceAtLeast(0)
        val prevIdx = (currentIdx - 1).coerceAtLeast(0)
        loadAndPlayVideo(
            video = queue[prevIdx],
            queue = queue,
            startFromBeginning = true
        )
    }

    private fun handlePlaybackEnded() {
        val current = _currentVideo.value
        if (current != null) {
            prefs.saveVideoProgress(
                uri = current.uri,
                title = current.title,
                folderName = current.bucketName,
                positionMs = _durationMs.value,
                durationMs = _durationMs.value,
                incrementPlayCount = true
            )
            onProgressSaved()
        }

        if (_sleepAtEndOfVideo.value) {
            _sleepAtEndOfVideo.value = false
            pause()
            return
        }

        when (_loopMode.value) {
            LoopMode.LOOP_ONE -> {
                // Spec 4: When Engine A (ExoPlayer) is active, Player.REPEAT_MODE_ONE loops natively without STATE_ENDED.
                // This branch only runs if Engine B (Chromeless WebView) reports ended.
                if (_isChromelessWebEngineActive.value) {
                    seekTo(0L)
                    play()
                }
            }
            LoopMode.LOOP_FOLDER -> {
                playNext()
            }
            LoopMode.OFF -> {
                val queue = _playlistQueue.value
                val currentIdx = queue.indexOfFirst { it.uri == current?.uri }
                if (currentIdx in 0 until queue.lastIndex) {
                    playNext()
                } else {
                    _isPlaying.value = false
                }
            }
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        _eqEnabled.value = enabled
        prefs.eqEnabled = enabled
        try {
            systemEqualizer?.enabled = enabled
            systemBassBoost?.enabled = enabled && _bassBoostStrength.value > 0
        } catch (_: Exception) {
        }
    }

    fun applyEqPreset(preset: EqPreset) {
        _eqPreset.value = preset
        prefs.eqPreset = preset
        val updatedBands = _eqBands.value.mapIndexed { idx, band ->
            val level = preset.bandLevelsMb.getOrElse(idx) { 0 }
            prefs.setSavedEqBandLevel(idx, level)
            band.copy(currentLevelMb = level)
        }
        _eqBands.value = updatedBands
        applyBandsToSystemEqualizer(updatedBands)
    }

    fun setEqBandLevel(bandIndex: Int, levelMb: Int) {
        val clamped = levelMb.coerceIn(-1500, 1500)
        prefs.setSavedEqBandLevel(bandIndex, clamped)
        _eqPreset.value = EqPreset.CUSTOM
        prefs.eqPreset = EqPreset.CUSTOM
        val updated = _eqBands.value.map { band ->
            if (band.index == bandIndex) band.copy(currentLevelMb = clamped) else band
        }
        _eqBands.value = updated
        applyBandsToSystemEqualizer(updated)
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        _bassBoostStrength.value = clamped
        prefs.bassBoostStrength = clamped
        try {
            systemBassBoost?.setStrength(clamped.toShort())
            systemBassBoost?.enabled = _eqEnabled.value && clamped > 0
        } catch (_: Exception) {
        }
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
        val player = _exoPlayerFlow.value ?: return
        player.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            settings.pauseOnAudioFocusLoss
        )
        player.setHandleAudioBecomingNoisy(settings.autoPauseOnHeadphoneDisconnect)
    }

    fun setVideoTrackEnabled(enabled: Boolean) {
        val player = _exoPlayerFlow.value ?: return
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, !enabled)
            .build()
    }

    private fun parseTracks(tracks: Tracks) {
        val audioList = mutableListOf<TrackItem>()
        val subList = mutableListOf<TrackItem>()
        var videoCodecLabel = "c2.qti.avc.decoder (${_activeDecoder.value.badge})"
        var audioCodecLabel = "c2.android.aac.decoder"
        var detectedFps = 60f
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
                        }
                        val lang = format.language ?: "und"
                        val label = format.label ?: "Audio Track ${audioList.size + 1}"
                        val codec = format.sampleMimeType?.substringAfter('/')?.uppercase() ?: "AAC"
                        val ch = if (format.channelCount > 0) "${format.channelCount}ch" else "2ch"
                        audioList.add(
                            TrackItem(
                                groupIndex = groupIdx,
                                trackIndex = trackIdx,
                                id = "${groupIdx}_$trackIdx",
                                label = label,
                                language = lang,
                                codecInfo = "$codec • $ch",
                                isSelected = isSelected
                            )
                        )
                    }
                    C.TRACK_TYPE_TEXT -> {
                        val lang = format.language ?: "und"
                        val label = format.label ?: "Subtitle ${subList.size + 1}"
                        val codec = format.sampleMimeType?.substringAfter('/')?.uppercase() ?: "SRT"
                        subList.add(
                            TrackItem(
                                groupIndex = groupIdx,
                                trackIndex = trackIdx,
                                id = "${groupIdx}_$trackIdx",
                                label = label,
                                language = lang,
                                codecInfo = codec,
                                isSelected = isSelected
                            )
                        )
                    }
                }
            }
        }

        _audioTracks.value = audioList
        _subtitleTracks.value = subList
        _liveTelemetry.value = _liveTelemetry.value.copy(
            fps = detectedFps,
            videoCodecName = videoCodecLabel,
            audioCodecName = audioCodecLabel,
            videoBitrateKbps = detectedBitrateKbps
        )
    }

    private fun updateTelemetrySnapshot(player: ExoPlayer) {
        val runtime = Runtime.getRuntime()
        val usedMb = ((runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)).toInt().coerceAtLeast(24)
        _liveTelemetry.value = _liveTelemetry.value.copy(
            bufferedDurationMs = (player.bufferedPosition - player.currentPosition).coerceAtLeast(0L),
            ramAllocatedMb = usedMb
        )
    }

    private fun verifyAndRecoverMissingAudioTrack(player: ExoPlayer) {
        val current = _currentVideo.value ?: return
        val uriStr = current.uri.toString()
        if (current.isSampleStream || uriStr.startsWith("http://") || uriStr.startsWith("https://")) return

        val audioGroups = player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
        val anyAudioSelected = audioGroups.any { it.isSelected }

        if (audioGroups.isNotEmpty() && !anyAudioSelected && !_isAudioTrackDisabled.value) {
            val firstGroup = audioGroups.first()
            if (firstGroup.length > 0) {
                val override = TrackSelectionOverride(firstGroup.mediaTrackGroup, listOf(0))
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                    .setOverrideForType(override)
                    .build()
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

    private fun attachAudioEffectsIfReady(audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId <= 0) return
        try {
            loudnessEnhancer?.release()
            loudnessEnhancer = LoudnessEnhancer(audioSessionId).apply {
                enabled = true
            }
            applyAudioEffectsGain()
        } catch (_: Exception) {
        }

        try {
            systemEqualizer?.release()
            val eq = Equalizer(0, audioSessionId)
            eq.enabled = _eqEnabled.value
            systemEqualizer = eq
            applyBandsToSystemEqualizer(_eqBands.value)
        } catch (_: Exception) {
        }

        try {
            systemBassBoost?.release()
            val bb = BassBoost(0, audioSessionId)
            bb.setStrength(_bassBoostStrength.value.coerceIn(0, 1000).toShort())
            bb.enabled = _eqEnabled.value && _bassBoostStrength.value > 0
            systemBassBoost = bb
        } catch (_: Exception) {
        }
    }

    private fun applyAudioEffectsGain() {
        val enhancer = loudnessEnhancer ?: return
        try {
            val boostFraction = (_virtualVolume.value - 1.0f).coerceAtLeast(0f)
            val boostGainMb = if (_isVolumeBoostEnabled.value) (boostFraction * 1400f).roundToInt() else 0
            val drcGainMb = if (_dialogueDrcEnabled.value) 500 else 0
            val totalGainMb = boostGainMb + drcGainMb
            enhancer.setTargetGain(totalGainMb)
            enhancer.enabled = totalGainMb > 0 && !_isMuted.value && _playbackSpeed.value >= 0.25f
        } catch (_: Exception) {
        }
    }

    private fun applyBandsToSystemEqualizer(bands: List<EqBand>) {
        val eq = systemEqualizer ?: return
        try {
            val count = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            for (i in 0 until minOf(count, bands.size)) {
                val target = bands[i].currentLevelMb.coerceIn(minMb, maxMb).toShort()
                eq.setBandLevel(i.toShort(), target)
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Spec 2: High-precision 144Hz frame-synced position updater with continuous sub-frame time interpolation:
     * `val smoothPositionMs = lastPlayerPositionMs + ((SystemClock.elapsedRealtime() - lastPositionReadRealtimeMs) * playbackSpeed).toLong()`
     * so at `0.1x` or `0.2x` the seekbar thumb glides smoothly across the screen without stepping once per video frame.
     */
    fun syncFramePositionFromUi() {
        if (isUserScrubbing) return
        if (_isChromelessWebEngineActive.value) {
            if (_isPlaying.value) {
                val nowRealtime = SystemClock.elapsedRealtime()
                val elapsed = (nowRealtime - lastPositionReadRealtimeMs).coerceIn(0L, 120L)
                val smoothPositionMs = lastPlayerPositionMs + (elapsed * _playbackSpeed.value).toLong()
                val dur = _durationMs.value
                _currentPositionMs.value = if (dur > 0L) smoothPositionMs.coerceIn(0L, dur) else smoothPositionMs
            }
            return
        }

        val player = _exoPlayerFlow.value ?: return
        val nowRealtime = SystemClock.elapsedRealtime()
        val rawPlayerPos = player.currentPosition.coerceAtLeast(0L)
        if (rawPlayerPos != lastPlayerPositionMs) {
            lastPlayerPositionMs = rawPlayerPos
            lastPositionReadRealtimeMs = nowRealtime
        }
        val smoothPositionMs = if (player.isPlaying) {
            val elapsed = (nowRealtime - lastPositionReadRealtimeMs).coerceIn(0L, 250L)
            lastPlayerPositionMs + (elapsed * _playbackSpeed.value).toLong()
        } else {
            rawPlayerPos
        }
        val dur = _durationMs.value
        val clampedPos = if (dur > 0L) smoothPositionMs.coerceIn(0L, dur) else smoothPositionMs
        _currentPositionMs.value = clampedPos
        updateActiveSubtitleCue(clampedPos)

        val a = _abPointAMs.value
        val b = _abPointBMs.value
        if (a != null && b != null && b > a && rawPlayerPos >= b) {
            player.seekTo(a)
            syncExternalAudioSeek(a)
            lastPlayerPositionMs = a
            lastPositionReadRealtimeMs = nowRealtime
            _currentPositionMs.value = a
        }
    }

    private fun startPositionPolling() {
        positionPollerJob?.cancel()
        positionPollerJob = scope.launch {
            var tickCount = 0
            while (true) {
                syncFramePositionFromUi()
                tickCount++
                if (tickCount % 60 == 0) {
                    saveCurrentProgressSnapshot()
                    _exoPlayerFlow.value?.let { updateTelemetrySnapshot(it) }
                }
                delay(16L)
            }
        }
    }

    private fun stopPositionPolling() {
        positionPollerJob?.cancel()
        positionPollerJob = null
    }

    fun saveCurrentProgressSnapshot() {
        val current = _currentVideo.value ?: return
        val pos = _currentPositionMs.value.coerceAtLeast(0L)
        val dur = _durationMs.value.coerceAtLeast(current.durationMs)
        if (pos > 1_000L) {
            prefs.saveVideoProgress(
                uri = current.uri,
                title = current.title,
                folderName = current.bucketName,
                positionMs = pos,
                durationMs = dur,
                incrementPlayCount = false
            )
            onProgressSaved()
        }
    }

    private fun releasePlayerInternal() {
        stopPositionPolling()
        stopExternalAudioFallback()
        try {
            loudnessEnhancer?.release()
        } catch (_: Exception) {
        }
        loudnessEnhancer = null
        try {
            systemEqualizer?.release()
        } catch (_: Exception) {
        }
        systemEqualizer = null
        try {
            systemBassBoost?.release()
        } catch (_: Exception) {
        }
        systemBassBoost = null
        _exoPlayerFlow.value?.removeListener(playerListener)
        _exoPlayerFlow.value?.release()
        _exoPlayerFlow.value = null
    }

    fun release() {
        saveCurrentProgressSnapshot()
        sleepTimerJob?.cancel()
        toastDismissJob?.cancel()
        releasePlayerInternal()
    }
}
