package com.example.ui.player

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.TextureView
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import android.view.WindowManager
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PanToolAlt
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Stable
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.NetworkStreamResolver
import com.example.model.AspectRatioMode
import com.example.model.CutoutMode
import com.example.model.DefaultOrientationOption
import com.example.model.HudAutoHideDelay
import com.example.model.HudSlotPosition
import com.example.model.LiveDecoderTelemetry
import com.example.model.LoopMode
import com.example.model.PlayerControlsTheme
import com.example.model.PlayerSliderTheme
import com.example.model.QuickActionItem
import com.example.model.ScreenRotationMode
import com.example.model.SubtitleBorderStyle
import com.example.model.SubtitleCustomization
import com.example.model.formatDuration
import com.example.player.resolveLanguageName
import kotlin.math.PI
import kotlin.math.sin
import com.example.ui.NocturneViewModel
import com.example.ui.components.OnyxStyledSubtitleCue
import com.example.ui.library.UrlStreamDialog
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneAmber
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.NocturneCyan
import com.example.ui.theme.NocturneEmerald
import com.example.ui.theme.NocturneGlassStrong
import com.example.ui.theme.NocturneViolet
import com.example.ui.theme.OledBlack
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.vault.VaultPinPadLockView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun NocturnePlayerScreen(
    viewModel: NocturneViewModel,
    onBackToLibrary: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val parentOnyxTheme = LocalOnyxThemeState.current
    val onyxTheme = remember(parentOnyxTheme) { parentOnyxTheme.asCinemaPlayerTheme() }
    val playerEngine = viewModel.playerEngine

    val exoPlayer by playerEngine.exoPlayerFlow.collectAsState()
    val currentVideo by playerEngine.currentVideo.collectAsState()
    val playlistQueue by playerEngine.playlistQueue.collectAsState()
    val activeDecoder by playerEngine.activeDecoder.collectAsState()
    val isPlaying by playerEngine.isPlaying.collectAsState()
    val isEffectivelyPlaying by playerEngine.isEffectivelyPlaying.collectAsState()
    val durationMs by playerEngine.durationMs.collectAsState()
    val videoWidth by playerEngine.videoWidth.collectAsState()
    val videoHeight by playerEngine.videoHeight.collectAsState()
    val pixelWidthHeightRatio by playerEngine.pixelWidthHeightRatio.collectAsState()
    val playbackSpeed by playerEngine.playbackSpeed.collectAsState()
    val aspectRatioMode by playerEngine.aspectRatioMode.collectAsState()
    val loopMode by playerEngine.loopMode.collectAsState()
    val isShuffleEnabled by playerEngine.isShuffleEnabled.collectAsState()
    val isMuted by playerEngine.isMuted.collectAsState()
    val isAudioTrackDisabled by playerEngine.isAudioTrackDisabled.collectAsState()
    val swAudioPreferred by playerEngine.swAudioPreferred.collectAsState()
    val externalAudioName by playerEngine.externalAudioName.collectAsState()
    val stereoMode by playerEngine.stereoMode.collectAsState()
    val audioSyncOffsetMs by playerEngine.audioSyncOffsetMs.collectAsState()
    val avSyncEnabled by playerEngine.avSyncEnabled.collectAsState()
    val dialogueDrcEnabled by playerEngine.dialogueDrcEnabled.collectAsState()

    val subtitlesEnabled by playerEngine.subtitlesEnabled.collectAsState()
    val externalSubtitleName by playerEngine.externalSubtitleName.collectAsState()
    val subtitleSyncOffsetMs by playerEngine.subtitleSyncOffsetMs.collectAsState()
    val subtitleSpeedMultiplier by playerEngine.subtitleSpeedMultiplier.collectAsState()

    val rawAudioTracks by playerEngine.audioTracks.collectAsState()
    val rawSubtitleTracks by playerEngine.subtitleTracks.collectAsState()

    // Point 3.2: Pre-compute & remember Audio Track and Subtitle Track lists outside composition scroll frames
    val audioTracks = remember(rawAudioTracks) {
        rawAudioTracks.mapIndexed { idx, track ->
            val resolvedLang = resolveLanguageName(track.language)
            val displayLabel = when {
                track.label.isNotBlank() && resolvedLang != null && !track.label.contains(resolvedLang, ignoreCase = true) ->
                    "${track.label} - $resolvedLang"
                track.label.isNotBlank() -> track.label
                resolvedLang != null -> resolvedLang
                else -> "Audio Track ${idx + 1}"
            }
            track.copy(label = displayLabel)
        }
    }
    val subtitleTracks = remember(rawSubtitleTracks) {
        rawSubtitleTracks.mapIndexed { idx, track ->
            val resolvedLang = resolveLanguageName(track.language)
            val displayLabel = when {
                track.label.isNotBlank() && resolvedLang != null && !track.label.contains(resolvedLang, ignoreCase = true) ->
                    "${track.label} - $resolvedLang"
                track.label.isNotBlank() -> track.label
                resolvedLang != null -> resolvedLang
                else -> "Subtitle ${idx + 1}"
            }
            track.copy(label = displayLabel)
        }
    }

    val abPointAMs by playerEngine.abPointAMs.collectAsState()
    val abPointBMs by playerEngine.abPointBMs.collectAsState()
    val sleepTimerRemainingSec by playerEngine.sleepTimerRemainingSec.collectAsState()
    val sleepAtEndOfVideo by playerEngine.sleepAtEndOfVideo.collectAsState()
    val toastMessage by playerEngine.toastMessage.collectAsState()
    val eqBands by playerEngine.eqBands.collectAsState()
    val eqEnabled by playerEngine.eqEnabled.collectAsState()
    val eqPreset by playerEngine.eqPreset.collectAsState()
    val bassBoostStrength by playerEngine.bassBoostStrength.collectAsState()
    val virtualVolume by playerEngine.virtualVolume.collectAsState()
    val isBoostEnabled by playerEngine.isVolumeBoostEnabled.collectAsState()

    val virtualBrightness by viewModel.virtualBrightness.collectAsState()
    val isBackgroundPlay by viewModel.isBackgroundPlayEnabled.collectAsState()
    val isNightMode by viewModel.isNightModeEnabled.collectAsState()
    val pinnedRibbonItems by viewModel.pinnedRibbonItems.collectAsState()
    val hudSlotAssignments by viewModel.hudSlotAssignments.collectAsState()
    val isInAppPipActive by viewModel.isInAppPipActive.collectAsState()
    val subtitleCustomization by viewModel.subtitleCustomization.collectAsState()
    val displaySettings by viewModel.videoDisplaySettings.collectAsState()
    val gestureConfig by viewModel.gestureConfig.collectAsState()
    val currentBookmarks by viewModel.currentVideoBookmarks.collectAsState()
    val globalSettings by viewModel.globalSettings.collectAsState()
    val pendingResumePromptPosMs by playerEngine.pendingResumePromptPositionMs.collectAsState()
    val isPlayingFromVault by viewModel.isPlayingFromVault.collectAsState()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsState()
    val isVaultPinConfigured by viewModel.isVaultPinConfigured.collectAsState()
    val playbackSessionId by viewModel.playbackSessionId.collectAsState()

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Spec 9: Automatically apply orientation-specific aspect ratio when opening or rotating the player
    LaunchedEffect(isLandscape) {
        playerEngine.applyOrientationAspectRatio(isLandscape)
    }

    var isHudVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showLockedPadlock by remember { mutableStateOf(false) }
    var isRibbonExpanded by remember { mutableStateOf(false) }
    var isHudCustomizeMode by remember { mutableStateOf(false) }
    var selectedEmptySlot by remember { mutableStateOf<HudSlotPosition?>(null) }
    var draftHudSlots by remember(hudSlotAssignments, isHudCustomizeMode) {
        mutableStateOf(hudSlotAssignments)
    }
    var draftRibbonOrder by remember(pinnedRibbonItems, hudSlotAssignments, isHudCustomizeMode) {
        mutableStateOf(normalizeRibbonOrder(pinnedRibbonItems, hudSlotAssignments))
    }
    var showAbControls by remember { mutableStateOf(false) }
    var activeModal by remember { mutableStateOf(ActivePlayerModal.NONE) }
    var activeRightDrawer by remember { mutableStateOf(ActiveRightDrawer.NONE) }
    var showNetworkStreamDialog by remember { mutableStateOf(false) }
    var lastBackPressTimeMs by remember { mutableLongStateOf(0L) }
    var lastHudHiddenTimeMs by remember { mutableLongStateOf(0L) }
    // Point 4.1: Track lastOverlayDismissRealtimeMs to enforce 350ms double-tap cooldown after closing any menu
    var lastOverlayDismissRealtimeMs by remember { mutableLongStateOf(0L) }
    var isSystemPipMode by remember { mutableStateOf(false) }

    val isAudioMenuOpen = activeRightDrawer == ActiveRightDrawer.AUDIO_TRACK
    val isSubtitleMenuOpen = activeRightDrawer == ActiveRightDrawer.SUBTITLE
    val isToolsMenuOpen = activeRightDrawer != ActiveRightDrawer.NONE &&
        activeRightDrawer != ActiveRightDrawer.AUDIO_TRACK &&
        activeRightDrawer != ActiveRightDrawer.SUBTITLE
    val isAnyOverlayMenuOpen = activeRightDrawer != ActiveRightDrawer.NONE ||
        activeModal != ActivePlayerModal.NONE ||
        showNetworkStreamDialog

    LaunchedEffect(isAnyOverlayMenuOpen) {
        playerEngine.setOverlayMenuOpen(isAnyOverlayMenuOpen)
    }

    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var zoomOffsetX by remember { mutableFloatStateOf(0f) }
    var zoomOffsetY by remember { mutableFloatStateOf(0f) }

    // Point 1A & 1B: Dedicated @Stable TimelineClockState — NEVER read timelineClock.positionMs inside NocturnePlayerScreen!
    val uiScope = rememberCoroutineScope()
    val timelineClock = remember {
        TimelineClockState(
            initialPositionMs = (exoPlayer?.currentPosition ?: 0L).coerceAtLeast(0L),
            initialDurationMs = durationMs.coerceAtLeast(1L)
        )
    }
    var isUserScrubbing by remember { mutableStateOf(false) }
    val scrubPreviewPositionMsState = remember { mutableLongStateOf(0L) }
    val calibrationOffsetMs = (globalSettings.calibratePlaybackPositionSec * 1000f).roundToInt().toLong()

    val lockTimelineSeek: (Long) -> Unit = { rawTarget ->
        val safeMax = maxOf(durationMs, timelineClock.durationMs, 1L)
        val clamped = rawTarget.coerceIn(0L, safeMax)
        scrubPreviewPositionMsState.longValue = clamped
        timelineClock.positionMs = clamped
        timelineClock.pendingSeekTargetMs = clamped
        timelineClock.seekLockUntilRealtimeMs = android.os.SystemClock.elapsedRealtime() + 500L
    }

    LaunchedEffect(durationMs) {
        if (durationMs > 0L) {
            timelineClock.durationMs = durationMs.coerceAtLeast(1L)
        }
    }

    // Point 4: Key playback session validation & timeline reset on both video URI and monotonic playbackSessionId
    LaunchedEffect(currentVideo?.uri, playbackSessionId) {
        timelineClock.pendingSeekTargetMs = -1L
        timelineClock.seekLockUntilRealtimeMs = 0L
        val activeVid = currentVideo
        if (activeVid != null && !playerEngine.hasLoadedMediaItem()) {
            playerEngine.loadAndPlayVideo(
                video = activeVid,
                queue = playlistQueue.ifEmpty { viewModel.allVideos.value }
            )
        }
        val pos = (exoPlayer?.currentPosition?.takeIf { it > 0L }
            ?: playerEngine.currentPositionMs.value).coerceAtLeast(0L)
        timelineClock.positionMs = pos
        val dur = (exoPlayer?.duration?.takeIf { it > 0L } ?: durationMs).coerceAtLeast(1L)
        timelineClock.durationMs = dur
    }

    val isAspectRatioSheetOpen = false
    val isSpeedSheetOpen = activeModal == ActivePlayerModal.PLAYBACK_SPEED
    val shouldPollTimeline = isPlaying &&
        isHudVisible &&
        !isLocked &&
        !isHudCustomizeMode &&
        !isSystemPipMode &&
        !isInAppPipActive &&
        !isUserScrubbing &&
        !isAudioMenuOpen &&
        !isSubtitleMenuOpen &&
        !isToolsMenuOpen &&
        !isAspectRatioSheetOpen &&
        !isSpeedSheetOpen &&
        activeRightDrawer == ActiveRightDrawer.NONE

    LaunchedEffect(exoPlayer, shouldPollTimeline) {
        val player = exoPlayer
        if (!shouldPollTimeline || player == null) return@LaunchedEffect
        while (isActive) {
            val realPos = player.currentPosition.coerceAtLeast(0L)
            val now = android.os.SystemClock.elapsedRealtime()
            val pending = timelineClock.pendingSeekTargetMs
            if (pending >= 0L && now < timelineClock.seekLockUntilRealtimeMs) {
                if (kotlin.math.abs(realPos - pending) <= 1_500L) {
                    timelineClock.pendingSeekTargetMs = -1L
                    timelineClock.positionMs = realPos
                } else {
                    timelineClock.positionMs = pending
                }
            } else {
                timelineClock.pendingSeekTargetMs = -1L
                timelineClock.positionMs = realPos
            }
            val liveDur = player.duration
            if (liveDur > 0L) {
                timelineClock.durationMs = liveDur.coerceAtLeast(1L)
            }
            delay(33L)
        }
    }

    // Section 5.4: Top-level floating drag icon state in root Box
    var activeDraggedHudItem by remember { mutableStateOf<QuickActionItem?>(null) }
    var activeDragFingerRootOffset by remember { mutableStateOf(Offset.Zero) }

    // Section 4.1: Hardware SurfaceView reference + 120ms white camera-shutter flash state for real frame capture
    var activeVideoSurfaceView by remember { mutableStateOf<android.view.SurfaceView?>(null) }
    var showScreenshotFlash by remember { mutableStateOf(false) }

    // Section 4.2: Track manual rotation override so defaultOrientation LaunchedEffect never overwrites user tap
    var hasManualOrientationOverride by remember(currentVideo?.uri) { mutableStateOf(false) }

    // Section 7: Synchronize player volume with device's actual AudioManager.STREAM_MUSIC volume when player opens
    LaunchedEffect(Unit) {
        playerEngine.syncWithSystemVolume(forceEvenIfBoosted = false)
    }

    // Section 2: Stop Audio Immediately on App Exit / Home / Screen Lock When "BG Play" Is OFF
    val lifecycleOwner = LocalLifecycleOwner.current
    val isBackgroundPlayState by rememberUpdatedState(isBackgroundPlay)
    val isInAppPipState by rememberUpdatedState(isInAppPipActive)
    val isSystemPipState by rememberUpdatedState(isSystemPipMode)

    DisposableEffect(lifecycleOwner, isBackgroundPlay, isSystemPipMode, isInAppPipActive) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                val activity = context as? Activity
                val inPip = isSystemPipState ||
                    isInAppPipState ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity?.isInPictureInPictureMode == true)
                if (!isBackgroundPlayState && !inPip) {
                    exoPlayer?.let { player ->
                        player.playWhenReady = false
                        player.pause()
                    }
                    playerEngine.enforceBackgroundPauseIfRequired(
                        isBackgroundPlayEnabled = false,
                        isInPipMode = false
                    )
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val restoreSystemBrightness: () -> Unit = {
        val activity = context as? Activity
        activity?.window?.let { win ->
            val lp = win.attributes
            lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            win.attributes = lp
        }
    }

    val handleExitPlayer: () -> Unit = {
        // Point 2.2: Frame 0 instant exit — restore system bars & silence audio (<1ms),
        // then flip isPlayerOpen = false immediately before any stop/clear or disk I/O runs.
        restoreSystemBrightness()
        val activity = context as? Activity
        val window = activity?.window
        if (window != null && !view.isInEditMode) {
            WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars())
        }
        if (!isBackgroundPlay && !isInAppPipActive) {
            exoPlayer?.playWhenReady = false
        }
        onBackToLibrary()
    }

    // Poll Android System Picture-in-Picture mode so 100% of the full-screen HUD hides immediately in PiP
    LaunchedEffect(context) {
        val activity = context as? Activity ?: return@LaunchedEffect
        while (true) {
            val inPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                activity.isInPictureInPictureMode
            } else false
            if (isSystemPipMode != inPip) {
                isSystemPipMode = inPip
                if (inPip) {
                    isHudVisible = false
                    activeRightDrawer = ActiveRightDrawer.NONE
                }
            }
            delay(200L)
        }
    }

    // External Audio File Picker (audio/*)
    val externalAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            playerEngine.loadExternalAudioFile(uri)
        }
    }

    // External Subtitle File Picker (.srt, .vtt, .ass, .ssa)
    val externalSubtitleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            playerEngine.loadExternalSubtitleFile(uri)
        }
    }

    // Point 3 & Point 4: Strictly 2 Back Swipes to Exit Player in Fullscreen, or immediate Home redirect on locked Vault PIN screen
    BackHandler(enabled = true) {
        when {
            isPlayingFromVault && isVaultPinConfigured && !isVaultUnlocked -> {
                restoreSystemBrightness()
                viewModel.exitVaultPinLockToHome()
            }
            isLocked -> {
                showLockedPadlock = true
                playerEngine.showGlassToast("Screen Locked — tap padlock to unlock", isCritical = true)
            }
            isHudCustomizeMode -> {
                isHudCustomizeMode = false
                selectedEmptySlot = null
                activeDraggedHudItem = null
            }
            activeRightDrawer != ActiveRightDrawer.NONE -> {
                activeRightDrawer = ActiveRightDrawer.NONE
                lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
            }
            activeModal != ActivePlayerModal.NONE -> {
                activeModal = ActivePlayerModal.NONE
                lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
            }
            else -> {
                val now = android.os.SystemClock.elapsedRealtime()
                val systemBarJustSwiped = !isHudVisible || (now - lastHudHiddenTimeMs < 2_200L)
                if (!gestureConfig.doubleTapBackToExit || systemBarJustSwiped || (now - lastBackPressTimeMs <= 2_500L)) {
                    handleExitPlayer()
                } else {
                    lastBackPressTimeMs = now
                    playerEngine.showGlassToast("Press back again to exit", isCritical = true)
                }
            }
        }
    }

    // Dynamic HUD Auto-Hide based on gestureConfig.hudAutoHideDelay (paused during Customize Mode)
    LaunchedEffect(
        isHudVisible,
        isPlaying,
        isRibbonExpanded,
        isHudCustomizeMode,
        activeModal,
        activeRightDrawer,
        isLocked,
        gestureConfig.hudAutoHideDelay
    ) {
        val delayOpt = gestureConfig.hudAutoHideDelay
        if (
            isHudVisible &&
            isPlaying &&
            !isRibbonExpanded &&
            !isHudCustomizeMode &&
            activeModal == ActivePlayerModal.NONE &&
            activeRightDrawer == ActiveRightDrawer.NONE &&
            !isLocked &&
            delayOpt != HudAutoHideDelay.NEVER
        ) {
            delay(delayOpt.delayMs)
            isHudVisible = false
        }
    }

    LaunchedEffect(showLockedPadlock) {
        if (showLockedPadlock) {
            delay(2_800L)
            showLockedPadlock = false
        }
    }

    // Point 1.1, Section 4 & Point 6.1: Auto-hide the system status bar whenever any player menu
    // (isAudioMenuOpen || isSubtitleMenuOpen || isToolsMenuOpen) is open or during fullscreen video playback,
    // and when Vault locks after 5s in background, immediately pause playback and restore status bars!
    val isVaultLockedOverPlayer = isPlayingFromVault && isVaultPinConfigured && !isVaultUnlocked
    LaunchedEffect(
        isHudVisible,
        isAudioMenuOpen,
        isSubtitleMenuOpen,
        isToolsMenuOpen,
        activeRightDrawer,
        isVaultLockedOverPlayer,
        view
    ) {
        if (!isHudVisible) {
            lastHudHiddenTimeMs = android.os.SystemClock.elapsedRealtime()
        }
        val activity = context as? Activity ?: return@LaunchedEffect
        val window = activity.window ?: return@LaunchedEffect
        if (isVaultLockedOverPlayer) {
            playerEngine.pause()
            if (!view.isInEditMode) {
                WindowInsetsControllerCompat(window, view).show(WindowInsetsCompat.Type.statusBars())
            }
            return@LaunchedEffect
        }
        if (!view.isInEditMode) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isAudioMenuOpen || isSubtitleMenuOpen || isToolsMenuOpen || activeRightDrawer != ActiveRightDrawer.NONE || !isHudVisible) {
                controller.hide(WindowInsetsCompat.Type.statusBars())
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(globalSettings.defaultOrientation, currentVideo?.uri) {
        if (hasManualOrientationOverride) return@LaunchedEffect
        val activity = context as? Activity ?: return@LaunchedEffect
        when (globalSettings.defaultOrientation) {
            DefaultOrientationOption.SENSOR_LANDSCAPE -> {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
            DefaultOrientationOption.LOCKED_PORTRAIT -> {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            DefaultOrientationOption.SYSTEM_DEFAULT -> {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            DefaultOrientationOption.AUTO_VIDEO_ASPECT -> {
                if (videoWidth > 0 && videoHeight > 0) {
                    activity.requestedOrientation = if (videoWidth >= videoHeight) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    }
                }
            }
        }
    }

    LaunchedEffect(globalSettings.cutoutMode) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val activity = context as? Activity ?: return@LaunchedEffect
            val window = activity.window ?: return@LaunchedEffect
            val lp = window.attributes
            lp.layoutInDisplayCutoutMode = when (globalSettings.cutoutMode) {
                CutoutMode.EXTEND_INTO_CUTOUT -> WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                CutoutMode.LETTERBOX_CUTOUT -> WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER
            }
            window.attributes = lp
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            playerEngine.disableScrubbingMode()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            playerEngine.disableScrubbingMode()
            playerEngine.setOverlayMenuOpen(false)
            restoreSystemBrightness()
            val activity = context as? Activity
            val window = activity?.window
            if (window != null && !view.isInEditMode) {
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
            // Defer orientation reset past Frame 0 so Back navigation renders Library instantaneously
            view.post {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    // Bounds tracking for Section 5 Smooth Tap-and-Drag HUD & Ribbon Customization
    val hudSlotBounds = remember { mutableStateMapOf<HudSlotPosition, Rect>() }
    val ribbonItemBounds = remember { mutableStateMapOf<QuickActionItem, Rect>() }
    var ribbonContainerBounds by remember { mutableStateOf<Rect?>(null) }
    var collapsedRibbonMaxWidthPx by remember { mutableFloatStateOf(0f) }

    val hoveredHudSlot: HudSlotPosition? = remember(
        activeDraggedHudItem,
        activeDragFingerRootOffset,
        hudSlotBounds.toMap()
    ) {
        if (activeDraggedHudItem == null) {
            null
        } else {
            hudSlotBounds.entries.firstOrNull { (_, rect) ->
                rect.inflate(26f).contains(activeDragFingerRootOffset)
            }?.key
        }
    }

    // Helper function to execute any QuickActionItem (whether triggered from the Ribbon or a main HUD slot)
    val executeQuickOrHudAction: (QuickActionItem) -> Unit = { action ->
        when (action) {
            QuickActionItem.SPEED -> activeModal = ActivePlayerModal.PLAYBACK_SPEED
            QuickActionItem.SCREENSHOT -> {
                // Spec 6 & Point 4.1: Capture True Video Aspect Ratio via PixelCopy (on SurfaceView) or MediaMetadataRetriever
                val positionUs = ((exoPlayer?.currentPosition ?: playerEngine.currentPositionMs.value).coerceAtLeast(0L)) * 1000L
                val videoUri = currentVideo?.uri
                val rawWidth = exoPlayer?.videoSize?.width?.takeIf { it > 0 }
                    ?: videoWidth.takeIf { it > 0 }
                    ?: 1920
                val rawHeight = exoPlayer?.videoSize?.height?.takeIf { it > 0 }
                    ?: videoHeight.takeIf { it > 0 }
                    ?: 1080
                val pixelRatio = exoPlayer?.videoSize?.pixelWidthHeightRatio?.takeIf { it > 0f }
                    ?: pixelWidthHeightRatio.takeIf { it > 0f }
                    ?: 1f
                val targetWidth = (rawWidth * pixelRatio).toInt().coerceAtLeast(1)
                val targetHeight = rawHeight.coerceAtLeast(1)
                val surfaceViewRef = activeVideoSurfaceView

                uiScope.launch {
                    showScreenshotFlash = true
                    launch {
                        delay(120L)
                        showScreenshotFlash = false
                    }
                    val pixelCopyBitmap: Bitmap? = if (
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                        surfaceViewRef != null &&
                        surfaceViewRef.holder.surface?.isValid == true
                    ) {
                        try {
                            withTimeoutOrNull(450L) {
                                kotlinx.coroutines.suspendCancellableCoroutine<Bitmap?> { cont ->
                                    val bmp = Bitmap.createBitmap(
                                        targetWidth.coerceIn(1, 3840),
                                        targetHeight.coerceIn(1, 2160),
                                        Bitmap.Config.ARGB_8888
                                    )
                                    android.view.PixelCopy.request(
                                        surfaceViewRef,
                                        bmp,
                                        { copyResult ->
                                            if (cont.isActive) {
                                                if (copyResult == android.view.PixelCopy.SUCCESS) {
                                                    cont.resume(bmp, null)
                                                } else {
                                                    cont.resume(null, null)
                                                }
                                            }
                                        },
                                        android.os.Handler(android.os.Looper.getMainLooper())
                                    )
                                }
                            }
                        } catch (_: Exception) {
                            null
                        }
                    } else null

                    val savedOk = withContext(Dispatchers.IO) {
                        val retrievedFrame: Bitmap? = pixelCopyBitmap ?: try {
                            if (videoUri != null) {
                                val retriever = MediaMetadataRetriever()
                                try {
                                    if (videoUri.scheme == "http" || videoUri.scheme == "https") {
                                        retriever.setDataSource(videoUri.toString(), HashMap<String, String>())
                                    } else {
                                        retriever.setDataSource(context, videoUri)
                                    }
                                    val rawFrame = retriever.getFrameAtTime(positionUs, MediaMetadataRetriever.OPTION_CLOSEST)
                                        ?: retriever.getFrameAtTime(positionUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                                    if (rawFrame != null && (rawFrame.width != targetWidth || rawFrame.height != targetHeight)) {
                                        Bitmap.createScaledBitmap(rawFrame, targetWidth, targetHeight, true)
                                    } else {
                                        rawFrame
                                    }
                                } finally {
                                    try {
                                        retriever.release()
                                    } catch (_: Exception) {
                                    }
                                }
                            } else null
                        } catch (_: Exception) {
                            null
                        }

                        val finalBitmap = retrievedFrame ?: Bitmap.createBitmap(
                            targetWidth.coerceAtMost(1920),
                            targetHeight.coerceAtMost(1080),
                            Bitmap.Config.ARGB_8888
                        )

                        try {
                            val fileName = "Onyx_Frame_${System.currentTimeMillis()}.png"
                            val values = ContentValues().apply {
                                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Onyx")
                                    put(MediaStore.Images.Media.IS_PENDING, 1)
                                }
                            }
                            val resolver = context.contentResolver
                            val insertedUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                            if (insertedUri != null) {
                                resolver.openOutputStream(insertedUri)?.use { outStream ->
                                    finalBitmap.compress(Bitmap.CompressFormat.PNG, 100, outStream)
                                    outStream.flush()
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    val completeValues = ContentValues().apply {
                                        put(MediaStore.Images.Media.IS_PENDING, 0)
                                    }
                                    resolver.update(insertedUri, completeValues, null, null)
                                }
                                true
                            } else {
                                false
                            }
                        } catch (_: Exception) {
                            false
                        }
                    }
                    if (savedOk) {
                        playerEngine.showGlassToast("Screenshot saved to Pictures/Onyx", isCritical = true)
                    } else {
                        playerEngine.showGlassToast("Screenshot captured", isCritical = true)
                    }
                }
            }
            QuickActionItem.BACKGROUND_PLAY -> viewModel.toggleBackgroundPlay()
            QuickActionItem.SCREEN_ROTATION -> {
                // Section 4.2: 100% Deterministic Toggle on Every Tap based on live configuration.orientation
                hasManualOrientationOverride = true
                val activity = context as? Activity
                val isCurrentlyLandscape =
                    context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                if (isCurrentlyLandscape) {
                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    playerEngine.showGlassToast("Orientation: Portrait")
                } else {
                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    playerEngine.showGlassToast("Orientation: Landscape")
                }
            }
            QuickActionItem.LOOP -> playerEngine.cycleLoopMode()
            QuickActionItem.NIGHT_MODE -> viewModel.toggleNightMode()
            QuickActionItem.CUSTOMISE_ITEMS -> {
                draftHudSlots = hudSlotAssignments
                draftRibbonOrder = normalizeRibbonOrder(pinnedRibbonItems, hudSlotAssignments)
                isHudCustomizeMode = !isHudCustomizeMode
                if (isHudCustomizeMode) {
                    isHudVisible = true
                } else {
                    selectedEmptySlot = null
                }
            }
            QuickActionItem.PLAYLISTS -> {
                activeRightDrawer = if (activeRightDrawer == ActiveRightDrawer.PLAYLISTS) {
                    ActiveRightDrawer.NONE
                } else {
                    ActiveRightDrawer.PLAYLISTS
                }
            }
            QuickActionItem.SHUFFLE -> playerEngine.toggleShuffle()
            QuickActionItem.MUTE -> playerEngine.toggleMute()
            QuickActionItem.SLEEP_TIMER -> activeModal = ActivePlayerModal.SLEEP_TIMER
            QuickActionItem.AB_REPEAT -> {
                val active = playerEngine.cycleAbRepeatQuickAction()
                showAbControls = active
            }
            QuickActionItem.EQUALIZER -> {
                activeRightDrawer = ActiveRightDrawer.PRO_EQUALIZER
            }
            QuickActionItem.AUDIO_TRACK -> {
                activeRightDrawer = if (activeRightDrawer == ActiveRightDrawer.AUDIO_TRACK) {
                    ActiveRightDrawer.NONE
                } else {
                    ActiveRightDrawer.AUDIO_TRACK
                }
            }
            QuickActionItem.SUBTITLES -> {
                activeRightDrawer = if (activeRightDrawer == ActiveRightDrawer.SUBTITLE) {
                    ActiveRightDrawer.NONE
                } else {
                    ActiveRightDrawer.SUBTITLE
                }
            }
            QuickActionItem.DECODER_BADGE -> {}
            QuickActionItem.SCREEN_LOCK -> {
                isLocked = true
                isHudVisible = false
                showLockedPadlock = true
                activeRightDrawer = ActiveRightDrawer.NONE
                playerEngine.showGlassToast("Screen Locked", isCritical = true)
            }
            QuickActionItem.ASPECT_RATIO -> {
                playerEngine.cycleAspectRatio(isLandscape)
            }
            QuickActionItem.PIP_MODE -> {
                isHudVisible = false
                activeRightDrawer = ActiveRightDrawer.NONE
                viewModel.enterInAppPipMode()
            }
        }
    }

    val effectiveHudSlots = if (isHudCustomizeMode) draftHudSlots else hudSlotAssignments

    // Section 2.1 & Section 9: Auto-hide main player HUD whenever a right-side overlay is open, or in System/In-App PiP
    val showFullHud = isHudVisible && !isLocked && !isSystemPipMode && !isInAppPipActive && activeRightDrawer == ActiveRightDrawer.NONE

    CompositionLocalProvider(LocalOnyxThemeState provides onyxTheme) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .testTag("nocturne_player_root")
    ) {
        val containerW = maxWidth
        val containerH = maxHeight
        val containerRatio = if (containerH.value > 0f) containerW.value / containerH.value else 1.77f
        val safeVideoRatio = if (videoHeight > 0 && videoWidth > 0) {
            (videoWidth.toFloat() * pixelWidthHeightRatio.coerceAtLeast(0.1f)) / videoHeight.toFloat()
        } else {
            16f / 9f
        }

        val (aspectScaleX, aspectScaleY) = remember(aspectRatioMode, containerRatio, safeVideoRatio) {
            when (aspectRatioMode) {
                AspectRatioMode.FIT -> {
                    if (containerRatio > safeVideoRatio) {
                        (safeVideoRatio / containerRatio) to 1f
                    } else {
                        1f to (containerRatio / safeVideoRatio)
                    }
                }
                AspectRatioMode.FILL_CROP -> {
                    if (containerRatio > safeVideoRatio) {
                        1f to (containerRatio / safeVideoRatio)
                    } else {
                        (safeVideoRatio / containerRatio) to 1f
                    }
                }
                AspectRatioMode.STRETCH -> 1f to 1f
                AspectRatioMode.RATIO_16_9 -> {
                    val target = 16f / 9f
                    if (containerRatio > target) (target / containerRatio) to 1f else 1f to (containerRatio / target)
                }
                AspectRatioMode.RATIO_4_3 -> {
                    val target = 4f / 3f
                    if (containerRatio > target) (target / containerRatio) to 1f else 1f to (containerRatio / target)
                }
                AspectRatioMode.RATIO_21_9 -> {
                    val target = 21f / 9f
                    if (containerRatio > target) (target / containerRatio) to 1f else 1f to (containerRatio / target)
                }
                AspectRatioMode.RATIO_18_9 -> {
                    val target = 18f / 9f
                    if (containerRatio > target) (target / containerRatio) to 1f else 1f to (containerRatio / target)
                }
                AspectRatioMode.RATIO_1_1 -> {
                    val target = 1f
                    if (containerRatio > target) (target / containerRatio) to 1f else 1f to (containerRatio / target)
                }
                AspectRatioMode.ORIGINAL_100 -> {
                    (safeVideoRatio / containerRatio).coerceIn(0.4f, 1f) to 0.85f
                }
            }
        }

        val mirrorSign = if (displaySettings.mirrorHorizontally) -1f else 1f

        // 1. NATIVE MEDIA3 EXOPLAYER VIDEO SURFACE (Point 4.1: Hardware-Accelerated SurfaceView for Zero-Copy 4K 60fps HWC Rendering)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .zIndex(0f)
                .graphicsLayer {
                    scaleX = aspectScaleX * zoomScale * mirrorSign
                    scaleY = aspectScaleY * zoomScale
                    translationX = zoomOffsetX
                    translationY = zoomOffsetY
                    rotationZ = displaySettings.canvasRotationDeg.toFloat()
                }
        ) {
            if (exoPlayer != null && displaySettings.videoDisplayEnabled) {
                AndroidView(
                    factory = { ctx ->
                        android.view.SurfaceView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            keepScreenOn = true
                            activeVideoSurfaceView = this
                        }
                    },
                    update = { surfaceView ->
                        activeVideoSurfaceView = surfaceView
                        exoPlayer?.setVideoSurfaceView(surfaceView)
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else if (!displaySettings.videoDisplayEnabled) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.Headphones,
                        contentDescription = "Audio Only Mode",
                        tint = NocturneCyan,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Audio-Only OLED Battery Saver",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = TextPrimary
                    )
                }
            }
        }

        // 1B. SECTION 4.1: BRIEF WHITE CAMERA-SHUTTER FLASH OVERLAY (120ms) ON SCREENSHOT CAPTURE
        AnimatedVisibility(
            visible = showScreenshotFlash,
            enter = fadeIn(tween(40)),
            exit = fadeOut(tween(120)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.72f))
                    .testTag("screenshot_shutter_flash_overlay")
            )
        }

        // 2. DISPLAY COLOR CALIBRATION & WARMTH OVERLAY
        val brightnessFilterAlpha = if (displaySettings.brightnessOffset < 0f) {
            (-displaySettings.brightnessOffset / 80f).coerceIn(0f, 0.6f)
        } else 0f

        val warmthAlpha = (displaySettings.warmthTint / 220f).coerceIn(0f, 0.42f) +
            if (isNightMode) 0.25f else 0f

        if (brightnessFilterAlpha > 0f || warmthAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Color(
                            red = if (warmthAlpha > 0f) 0.14f else 0f,
                            green = if (warmthAlpha > 0f) 0.05f else 0f,
                            blue = 0f,
                            alpha = (brightnessFilterAlpha + warmthAlpha).coerceIn(0f, 0.85f)
                        )
                    )
            )
        }

        // 3. LIVE 60FPS BUILT-IN SUBTITLE OVERLAY LAYER (Scoped leaf composable for zero parent recompositions)
        if (subtitlesEnabled && !isSystemPipMode) {
            val density = LocalDensity.current
            val minBottomMarginDp = 12.dp
            val maxVerticalLiftPx = with(density) {
                (containerH * 0.65f - minBottomMarginDp).coerceAtLeast(0.dp).toPx()
            }
            LiveSubtitleOverlayLeaf(
                playerEngine = playerEngine,
                customization = subtitleCustomization,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        bottom = minBottomMarginDp,
                        start = 24.dp,
                        end = 24.dp
                    )
                    .graphicsLayer {
                        val pos = subtitleCustomization.subtitleVerticalPosition.coerceIn(0f, 1.0f)
                        translationY = -(maxVerticalLiftPx * pos)
                    }
            )
        }

        // 4. UNIFIED ZERO-BUG CROSS-SCREEN GESTURE ENGINE LAYER
        CrossScreenGestureLayer(
            isLocked = isLocked,
            isPlaying = isPlaying,
            isRibbonZoneActive = showFullHud && displaySettings.showQuickShortcutsRibbon,
            isRibbonExpanded = isRibbonExpanded,
            collapsedRibbonMaxWidthPx = collapsedRibbonMaxWidthPx,
            isAnyOverlayMenuOpen = isAnyOverlayMenuOpen,
            lastOverlayDismissRealtimeMsExternal = lastOverlayDismissRealtimeMs,
            onDismissOverlayMenu = {
                activeRightDrawer = ActiveRightDrawer.NONE
                activeModal = ActivePlayerModal.NONE
                showNetworkStreamDialog = false
                lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
            },
            currentPositionMsProvider = {
                val now = android.os.SystemClock.elapsedRealtime()
                when {
                    isUserScrubbing -> scrubPreviewPositionMsState.longValue
                    timelineClock.pendingSeekTargetMs >= 0L && now < timelineClock.seekLockUntilRealtimeMs ->
                        timelineClock.pendingSeekTargetMs
                    else -> (exoPlayer?.currentPosition ?: playerEngine.currentPositionMs.value).coerceAtLeast(0L)
                }
            },
            durationMs = durationMs,
            virtualVolume = virtualVolume,
            isBoostEnabled = isBoostEnabled,
            virtualBrightness = virtualBrightness,
            gestureConfig = gestureConfig,
            playerControlsTheme = globalSettings.playerControlsTheme,
            accentColor = parentOnyxTheme.accentColor,
            quickZoomEnabled = globalSettings.quickZoomEnabled,
            zoomScale = zoomScale,
            zoomOffsetX = zoomOffsetX,
            zoomOffsetY = zoomOffsetY,
            onZoomChange = { scale, offX, offY ->
                zoomScale = scale
                zoomOffsetX = offX
                zoomOffsetY = offY
            },
            onResetZoom = {
                zoomScale = 1.0f
                zoomOffsetX = 0f
                zoomOffsetY = 0f
            },
            onToggleFitCropZoom = {
                val next = if (aspectRatioMode == AspectRatioMode.FIT) {
                    AspectRatioMode.FILL_CROP
                } else {
                    AspectRatioMode.FIT
                }
                playerEngine.setAspectRatioMode(next)
            },
            onQuickLockScreen = {
                isLocked = true
                isHudVisible = false
                showLockedPadlock = true
                activeRightDrawer = ActiveRightDrawer.NONE
                playerEngine.showGlassToast("Screen Locked")
            },
            onSingleTapHudToggle = {
                if (activeRightDrawer != ActiveRightDrawer.NONE || activeModal != ActivePlayerModal.NONE || showNetworkStreamDialog) {
                    activeRightDrawer = ActiveRightDrawer.NONE
                    activeModal = ActivePlayerModal.NONE
                    showNetworkStreamDialog = false
                    lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                } else if (isLocked) {
                    showLockedPadlock = !showLockedPadlock
                } else if (!isHudCustomizeMode) {
                    isHudVisible = !isHudVisible
                }
            },
            onTogglePlayPause = { playerEngine.togglePlayPause() },
            onSeekTo = { target ->
                lockTimelineSeek(target)
                playerEngine.seekTo(target)
            },
            onSeekRelative = { delta ->
                val now = android.os.SystemClock.elapsedRealtime()
                val base = if (timelineClock.pendingSeekTargetMs >= 0L && now < timelineClock.seekLockUntilRealtimeMs) {
                    timelineClock.pendingSeekTargetMs
                } else {
                    (exoPlayer?.currentPosition ?: playerEngine.currentPositionMs.value).coerceAtLeast(0L)
                }
                val safeMax = maxOf(durationMs, timelineClock.durationMs, 1L)
                val target = (base + delta).coerceIn(0L, safeMax)
                lockTimelineSeek(target)
                playerEngine.seekTo(target)
            },
            onScrubStart = { initialPos ->
                isUserScrubbing = true
                scrubPreviewPositionMsState.longValue = initialPos
                timelineClock.positionMs = initialPos
                playerEngine.beginScrubbing()
            },
            onScrubMove = { targetPos, shouldHwSeek ->
                isUserScrubbing = true
                scrubPreviewPositionMsState.longValue = targetPos
                timelineClock.positionMs = targetPos
                playerEngine.updateScrubPreviewPosition(targetPos, shouldHardwareSeek = shouldHwSeek)
            },
            onScrubEnd = { finalPos ->
                // Point 3: Lock timeline target BEFORE calling seekTo and clearing isUserScrubbing
                lockTimelineSeek(finalPos)
                playerEngine.endScrubbing(finalPos)
                isUserScrubbing = false
            },
            onVolumeChange = { vol -> playerEngine.setVirtualVolume(vol) },
            onBrightnessChange = { bright -> viewModel.setVirtualBrightness(bright) },
            onSpeedHoldChange = { active, mult -> playerEngine.setSpeedHold(active, mult) },
            modifier = Modifier.fillMaxSize()
        )

        // 5. Point 3: REPOSITIONED & REDESIGNED ONYX SMOKED-OBSIDIAN & PLATINUM SCREEN LOCK MEDALLION
        AnimatedVisibility(
            visible = isLocked && showLockedPadlock && !isSystemPipMode,
            enter = fadeIn(spring(dampingRatio = 0.82f, stiffness = 380f)),
            exit = fadeOut(spring(dampingRatio = 0.82f, stiffness = 380f)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .displayCutoutPadding()
                .padding(start = 36.dp)
        ) {
            val medallionScale = remember { androidx.compose.animation.core.Animatable(1.0f) }
            val medallionScope = rememberCoroutineScope()

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(50.dp)
                    .graphicsLayer {
                        scaleX = medallionScale.value
                        scaleY = medallionScale.value
                    }
                    .clip(CircleShape)
                    .background(Color(0xD90D0F14))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0x28FFFFFF),
                                Color(0x0AFFFFFF),
                                Color.Transparent
                            )
                        )
                    )
                    .border(
                        width = 1.2.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xB3FFFFFF),
                                Color(0x26FFFFFF),
                                Color(0x80FFFFFF)
                            )
                        ),
                        shape = CircleShape
                    )
                    .clickable {
                        medallionScope.launch {
                            medallionScale.animateTo(
                                targetValue = 0.88f,
                                animationSpec = tween(durationMillis = 55)
                            )
                            medallionScale.animateTo(
                                targetValue = 1.08f,
                                animationSpec = spring(dampingRatio = 0.55f, stiffness = 550f)
                            )
                            medallionScale.animateTo(
                                targetValue = 1.0f,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f)
                            )
                            isLocked = false
                            showLockedPadlock = false
                            isHudVisible = true
                            playerEngine.showGlassToast("Controls Unlocked")
                        }
                    }
                    .testTag("unlock_padlock_button")
            ) {
                // 40.dp Concentric Hairline Inner Ring (0.8.dp, Color(0x22FFFFFF))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .border(0.8.dp, Color(0x22FFFFFF), CircleShape)
                ) {
                    // Custom crisp monochrome platinum vector Lock icon (22.dp) with subtle glowing silver keyhole accent
                    Canvas(modifier = Modifier.size(22.dp)) {
                        val w = size.width
                        val h = size.height
                        val plat = Color(0xFFF5F7FA)

                        // Padlock shackle arch
                        val shackleW = w * 0.46f
                        val shackleH = h * 0.38f
                        val shackleLeft = (w - shackleW) / 2f
                        val shackleTop = h * 0.11f
                        drawArc(
                            color = plat,
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = Offset(shackleLeft, shackleTop),
                            size = Size(shackleW, shackleH * 1.45f),
                            style = Stroke(width = 1.85.dp.toPx(), cap = StrokeCap.Round)
                        )
                        // Shackle vertical legs
                        val legStartY = shackleTop + shackleH * 0.72f
                        val bodyTop = h * 0.45f
                        drawLine(
                            color = plat,
                            start = Offset(shackleLeft, legStartY),
                            end = Offset(shackleLeft, bodyTop),
                            strokeWidth = 1.85.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = plat,
                            start = Offset(shackleLeft + shackleW, legStartY),
                            end = Offset(shackleLeft + shackleW, bodyTop),
                            strokeWidth = 1.85.dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        // Precision beveled rounded lock body
                        val bodyW = w * 0.70f
                        val bodyH = h * 0.44f
                        val bodyLeft = (w - bodyW) / 2f
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFFFFFFFF), Color(0xFFD5DBE6))
                            ),
                            topLeft = Offset(bodyLeft, bodyTop),
                            size = Size(bodyW, bodyH),
                            cornerRadius = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx())
                        )

                        // Subtle glowing silver keyhole accent
                        val keyCx = w / 2f
                        val keyCy = bodyTop + bodyH * 0.44f
                        drawCircle(
                            color = Color(0xFF141820),
                            radius = 1.8.dp.toPx(),
                            center = Offset(keyCx, keyCy)
                        )
                        drawCircle(
                            color = Color(0x66FFFFFF),
                            radius = 3.2.dp.toPx(),
                            center = Offset(keyCx, keyCy),
                            style = Stroke(width = 0.7.dp.toPx())
                        )
                        drawLine(
                            color = Color(0xFF141820),
                            start = Offset(keyCx, keyCy + 1.2.dp.toPx()),
                            end = Offset(keyCx, bodyTop + bodyH * 0.76f),
                            strokeWidth = 1.4.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }

        // 5B. STAGE 3 LIVE DECODER & FRAME RATE DEBUG OVERLAY (Scoped leaf composable)
        AnimatedVisibility(
            visible = globalSettings.liveDecoderDebugOverlay && !isSystemPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(
                    top = if (showFullHud) 124.dp else 14.dp,
                    start = 16.dp
                )
        ) {
            LiveDecoderTelemetryLeaf(
                playerEngine = playerEngine,
                decoderBadge = activeDecoder.badge,
                resolutionBadge = "${videoWidth}x${videoHeight}"
            )
        }

        // 5C. STAGE 3 ASK EVERY TIME RESUME BANNER
        AnimatedVisibility(
            visible = pendingResumePromptPosMs != null && !isSystemPipMode,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = if (showFullHud) 124.dp else 18.dp)
        ) {
            val resumeMs = pendingResumePromptPosMs ?: 0L
            AskEveryTimeResumeBanner(
                positionMs = resumeMs,
                onConfirmResume = { playerEngine.confirmResumeFromPrompt() },
                onStartOver = { playerEngine.dismissResumePromptAndStartOver() }
            )
        }

        // 6. TOP GRADIENT GLASS BAR + INDEPENDENT FLOATING QUICK-ACTION RIBBON (SECTIONS 7 & 8)
        AnimatedVisibility(
            visible = showFullHud,
            enter = slideInVertically(
                initialOffsetY = { -it },
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
            ) + fadeIn(),
            exit = slideOutVertically(
                targetOffsetY = { -it },
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
            ) + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            val hudAlpha = globalSettings.hudGlassStyle.alpha
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                OledBlack.copy(alpha = hudAlpha),
                                OledBlack.copy(alpha = hudAlpha * 0.48f),
                                Color.Transparent
                            )
                        )
                    )
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                // Top Row: Locked Back Button (←) + Video Title + 3 Swappable Top HUD Slots + Locked Three Dots (⋮)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Permanently locked Back button (NO (-) badge in Customize Mode)
                    IconButton(
                        onClick = handleExitPlayer,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("player_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Clean Top-Left Video Title ONLY
                    Text(
                        text = currentVideo?.title ?: "Onyx",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )

                    // Top-Right Customizable HUD Slots: TOP_SLOT_1 (Audio ♪), TOP_SLOT_2 (Subtitles)
                    val topSlots = listOf(
                        HudSlotPosition.TOP_SLOT_1,
                        HudSlotPosition.TOP_SLOT_2
                    )
                    topSlots.forEach { slotPos ->
                        val assignedItem = effectiveHudSlots[slotPos]
                        CustomizableHudSlotView(
                            slotPosition = slotPos,
                            assignedItem = assignedItem,
                            isCustomizeMode = isHudCustomizeMode,
                            isSelectedTargetSlot = selectedEmptySlot == slotPos,
                            isHoveredByDrag = hoveredHudSlot == slotPos,
                            activeDecoderBadge = activeDecoder.badge,
                            playbackSpeed = playbackSpeed,
                            loopMode = loopMode,
                            isMuted = isMuted,
                            isHighlighted = assignedItem != null && isQuickActionHighlighted(
                                item = assignedItem,
                                playbackSpeed = playbackSpeed,
                                isBackgroundPlay = isBackgroundPlay,
                                loopMode = loopMode,
                                isNightMode = isNightMode,
                                isShuffle = isShuffleEnabled,
                                isMuted = isMuted,
                                sleepActive = sleepTimerRemainingSec != null || sleepAtEndOfVideo,
                                abActive = abPointAMs != null,
                                eqEnabled = eqEnabled,
                                audioDrawerOpen = activeRightDrawer == ActiveRightDrawer.AUDIO_TRACK || virtualVolume > 1f,
                                subtitleDrawerOpen = activeRightDrawer == ActiveRightDrawer.SUBTITLE || subtitlesEnabled
                            ),
                            buttonSize = 38.dp,
                            iconSize = 19.dp,
                            onBoundsChanged = { rect -> hudSlotBounds[slotPos] = rect },
                            onExecuteItem = { item -> executeQuickOrHudAction(item) },
                            onRemoveToRibbon = {
                                draftHudSlots = draftHudSlots.toMutableMap().apply { put(slotPos, null) }
                                selectedEmptySlot = slotPos
                            },
                            onSelectEmptySlot = {
                                selectedEmptySlot = slotPos
                            },
                            onDragStartInRoot = { item, rootPos ->
                                activeDraggedHudItem = item
                                activeDragFingerRootOffset = rootPos
                            },
                            onDragMoveInRoot = { rootPos ->
                                activeDragFingerRootOffset = rootPos
                            },
                            onDropAtRootPosition = { rootPoint ->
                                activeDraggedHudItem = null
                                val targetSlot = hudSlotBounds.entries.firstOrNull { (_, rect) ->
                                    rect.inflate(26f).contains(rootPoint)
                                }?.key
                                when {
                                    targetSlot != null && targetSlot != slotPos -> {
                                        val mutable = draftHudSlots.toMutableMap()
                                        val cur = mutable[slotPos]
                                        val dest = mutable[targetSlot]
                                        mutable[targetSlot] = cur
                                        mutable[slotPos] = dest
                                        draftHudSlots = mutable
                                        selectedEmptySlot = null
                                    }
                                    rootPoint.y > (hudSlotBounds[slotPos]?.bottom ?: 0f) + 32f -> {
                                        draftHudSlots = draftHudSlots.toMutableMap().apply { put(slotPos, null) }
                                        selectedEmptySlot = slotPos
                                    }
                                }
                            }
                        )
                    }

                    // Permanently locked 3-Dots (⋮) Power Grid Popover Trigger
                    IconButton(
                        onClick = {
                            activeRightDrawer = if (activeRightDrawer == ActiveRightDrawer.MORE_POWER_GRID) {
                                ActiveRightDrawer.NONE
                            } else {
                                ActiveRightDrawer.MORE_POWER_GRID
                            }
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("player_more_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More Controls",
                            tint = if (activeRightDrawer == ActiveRightDrawer.MORE_POWER_GRID) Color.White else Color(0xFFD0D0D6),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                // SECTION 1: QUICK RIBBON — 1:1 LEFT-TO-RIGHT ORDER SYNC WITH CUSTOMIZATION MODAL
                // - Single unified `orderedRibbonTools` list (active ribbon tools only; HUD slot icons excluded)
                // - Collapsed (`!isRibbonExpanded`): shows indices `0..4` (`primaryTools`) left-to-right + `>` expand button
                // - Expanded (`isRibbonExpanded`): renders remaining indices `5..lastIndex` (`secondaryTools`) AFTER (to the right of)
                //   indices `0..4` in strict `0, 1, 2, ..., lastIndex` left-to-right order + `<` collapse button
                if (displaySettings.showQuickShortcutsRibbon) {
                    Spacer(modifier = Modifier.height(8.dp))

                    val activeRibbonSource = if (isHudCustomizeMode) draftRibbonOrder else pinnedRibbonItems
                    val orderedRibbonTools = remember(activeRibbonSource, effectiveHudSlots) {
                        normalizeRibbonOrder(activeRibbonSource, effectiveHudSlots)
                    }

                    val collapsedCount = 5
                    val primaryTools = remember(orderedRibbonTools) {
                        orderedRibbonTools.take(collapsedCount)
                    }
                    val secondaryTools = remember(orderedRibbonTools) {
                        orderedRibbonTools.drop(collapsedCount)
                    }

                    val scrollState = rememberScrollState()
                    val expandProgress by animateFloatAsState(
                        targetValue = if (isRibbonExpanded) 1f else 0f,
                        animationSpec = tween(
                            durationMillis = 280,
                            easing = FastOutSlowInEasing
                        ),
                        label = "quick_ribbon_expand_progress"
                    )

                    LaunchedEffect(isRibbonExpanded) {
                        if (!isRibbonExpanded && scrollState.value > 0) {
                            scrollState.animateScrollTo(
                                value = 0,
                                animationSpec = tween(
                                    durationMillis = 220,
                                    easing = FastOutSlowInEasing
                                )
                            )
                        }
                    }

                    val density = LocalDensity.current

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.ModulateAlpha
                            }
                            .onGloballyPositioned { coords ->
                                ribbonContainerBounds = coords.boundsInRoot()
                            }
                    ) {
                        val ribbonViewportWidthDp = maxWidth
                        // 5 primary items (48dp each) + gaps (8dp each) + 40dp `>` button + 8dp horizontal row padding
                        val collapsedClusterWidthDp =
                            (primaryTools.size * 48).dp + (primaryTools.size * 8).dp + 40.dp + 8.dp
                        val collapsedClusterWidthPx = with(density) { collapsedClusterWidthDp.toPx() }
                        LaunchedEffect(collapsedClusterWidthPx) {
                            collapsedRibbonMaxWidthPx = collapsedClusterWidthPx + with(density) { 16.dp.toPx() }
                        }
                        // When collapsed, restrict the Row width to collapsedClusterWidthDp on the left side only
                        // so swiping on the empty right side triggers normal player gestures instead of scrolling the ribbon
                        val activeRowWidthDp = if (isRibbonExpanded || expandProgress > 0.01f) {
                            ribbonViewportWidthDp
                        } else {
                            collapsedClusterWidthDp.coerceAtMost(ribbonViewportWidthDp)
                        }

                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .width(activeRowWidthDp)
                                .align(Alignment.CenterStart)
                                .then(
                                    if (!isRibbonExpanded && secondaryTools.isNotEmpty()) {
                                        Modifier.pointerInput(Unit) {
                                            detectHorizontalDragGestures { _, dragAmount ->
                                                if (dragAmount > 14f) {
                                                    isRibbonExpanded = true
                                                }
                                            }
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                                .horizontalScroll(
                                    state = scrollState,
                                    enabled = isRibbonExpanded
                                )
                                .padding(horizontal = 4.dp)
                                .testTag(
                                    if (isRibbonExpanded) "quick_ribbon_expanded_container"
                                    else "quick_ribbon_collapsed_row"
                                )
                        ) {
                            // 1. Primary 5 tools (indices 0..4) in exact left-to-right order
                            primaryTools.forEach { item ->
                                key(item) {
                                    val isActive = isQuickActionHighlighted(
                                        item = item,
                                        playbackSpeed = playbackSpeed,
                                        isBackgroundPlay = isBackgroundPlay,
                                        loopMode = loopMode,
                                        isNightMode = isNightMode,
                                        isShuffle = isShuffleEnabled,
                                        isMuted = isMuted,
                                        sleepActive = sleepTimerRemainingSec != null || sleepAtEndOfVideo,
                                        abActive = abPointAMs != null,
                                        eqEnabled = eqEnabled,
                                        audioDrawerOpen = activeRightDrawer == ActiveRightDrawer.AUDIO_TRACK,
                                        subtitleDrawerOpen = activeRightDrawer == ActiveRightDrawer.SUBTITLE || subtitlesEnabled
                                    )
                                    ContinuousRibbonToolItem(
                                        item = item,
                                        isActive = isActive,
                                        expandProgress = expandProgress,
                                        isSecondaryItem = false,
                                        isAccentHighlighted = (item == QuickActionItem.BACKGROUND_PLAY && isBackgroundPlay) ||
                                            (item == QuickActionItem.CUSTOMISE_ITEMS && isHudCustomizeMode),
                                        controlsTheme = globalSettings.playerControlsTheme,
                                        userAccentColor = parentOnyxTheme.accentColor,
                                        playbackSpeed = playbackSpeed,
                                        activeDecoderBadge = activeDecoder.badge,
                                        loopMode = loopMode,
                                        isMuted = isMuted,
                                        onClick = {
                                            if (item == QuickActionItem.CUSTOMISE_ITEMS) {
                                                draftHudSlots = hudSlotAssignments
                                                draftRibbonOrder = normalizeRibbonOrder(pinnedRibbonItems, hudSlotAssignments)
                                                isHudCustomizeMode = true
                                                isHudVisible = true
                                            } else {
                                                executeQuickOrHudAction(item)
                                            }
                                        },
                                        modifier = Modifier
                                            .onGloballyPositioned { coords ->
                                                ribbonItemBounds[item] = coords.boundsInRoot()
                                            }
                                            .testTag(
                                                when {
                                                    item == QuickActionItem.CUSTOMISE_ITEMS -> "ribbon_expanded_customise"
                                                    isRibbonExpanded -> "ribbon_expanded_${item.id}"
                                                    else -> "ribbon_collapsed_${item.id}"
                                                }
                                            )
                                    )
                                }
                            }

                            // 2. Remaining tools (indices 5..lastIndex) smoothly expand AFTER (to the right of) indices 0..4
                            AnimatedVisibility(
                                visible = isRibbonExpanded && secondaryTools.isNotEmpty(),
                                enter = expandHorizontally(
                                    expandFrom = Alignment.Start,
                                    animationSpec = tween(
                                        durationMillis = 280,
                                        easing = FastOutSlowInEasing
                                    )
                                ) + fadeIn(tween(durationMillis = 220)),
                                exit = shrinkHorizontally(
                                    shrinkTowards = Alignment.Start,
                                    animationSpec = tween(
                                        durationMillis = 240,
                                        easing = FastOutSlowInEasing
                                    )
                                ) + fadeOut(tween(durationMillis = 160))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    secondaryTools.forEach { item ->
                                        key(item) {
                                            val isActive = isQuickActionHighlighted(
                                                item = item,
                                                playbackSpeed = playbackSpeed,
                                                isBackgroundPlay = isBackgroundPlay,
                                                loopMode = loopMode,
                                                isNightMode = isNightMode,
                                                isShuffle = isShuffleEnabled,
                                                isMuted = isMuted,
                                                sleepActive = sleepTimerRemainingSec != null || sleepAtEndOfVideo,
                                                abActive = abPointAMs != null,
                                                eqEnabled = eqEnabled,
                                                audioDrawerOpen = activeRightDrawer == ActiveRightDrawer.AUDIO_TRACK,
                                                subtitleDrawerOpen = activeRightDrawer == ActiveRightDrawer.SUBTITLE || subtitlesEnabled
                                            )
                                            ContinuousRibbonToolItem(
                                                item = item,
                                                isActive = isActive,
                                                expandProgress = expandProgress,
                                                isSecondaryItem = true,
                                                isAccentHighlighted = (item == QuickActionItem.BACKGROUND_PLAY && isBackgroundPlay) ||
                                                    (item == QuickActionItem.CUSTOMISE_ITEMS && isHudCustomizeMode),
                                                controlsTheme = globalSettings.playerControlsTheme,
                                                userAccentColor = parentOnyxTheme.accentColor,
                                                playbackSpeed = playbackSpeed,
                                                activeDecoderBadge = activeDecoder.badge,
                                                loopMode = loopMode,
                                                isMuted = isMuted,
                                                onClick = {
                                                    if (item == QuickActionItem.CUSTOMISE_ITEMS) {
                                                        draftHudSlots = hudSlotAssignments
                                                        draftRibbonOrder = normalizeRibbonOrder(pinnedRibbonItems, hudSlotAssignments)
                                                        isHudCustomizeMode = true
                                                        isHudVisible = true
                                                    } else {
                                                        executeQuickOrHudAction(item)
                                                    }
                                                },
                                                modifier = Modifier
                                                    .onGloballyPositioned { coords ->
                                                        ribbonItemBounds[item] = coords.boundsInRoot()
                                                    }
                                                    .testTag(
                                                        when {
                                                            item == QuickActionItem.CUSTOMISE_ITEMS -> "ribbon_expanded_customise"
                                                            else -> "ribbon_expanded_${item.id}"
                                                        }
                                                    )
                                            )
                                        }
                                    }
                                }
                            }

                            // 3. Persistent `>` / `<` Expand-Collapse toggle chevron button
                            if (secondaryTools.isNotEmpty()) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xCC16161B))
                                        .border(0.7.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                                        .clickable {
                                            if (isRibbonExpanded) {
                                                uiScope.launch {
                                                    if (scrollState.value > 0) {
                                                        scrollState.animateScrollTo(
                                                            value = 0,
                                                            animationSpec = tween(
                                                                durationMillis = 200,
                                                                easing = FastOutSlowInEasing
                                                            )
                                                        )
                                                    }
                                                    isRibbonExpanded = false
                                                }
                                            } else {
                                                isRibbonExpanded = true
                                            }
                                        }
                                        .testTag("ribbon_expand_button")
                                ) {
                                    Icon(
                                        imageVector = if (isRibbonExpanded) Icons.Default.ChevronLeft else Icons.Default.ChevronRight,
                                        contentDescription = if (isRibbonExpanded) "Collapse Quick Tools" else "Expand Quick Tools",
                                        tint = TextPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Floating A-B Repeat Controller Pill
                AnimatedVisibility(visible = showAbControls || abPointAMs != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .padding(top = 8.dp, start = 6.dp)
                            .clip(CircleShape)
                            .background(NocturneGlassStrong)
                            .border(1.dp, NocturneViolet, CircleShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "A-B Loop:",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = NocturneCyan
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (abPointAMs != null) NocturneViolet else Color.White.copy(alpha = 0.12f))
                                .clickable { playerEngine.setAbPointA() }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = abPointAMs?.let { "A: ${formatDuration(it)}" } ?: "Set A",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = TextPrimary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (abPointBMs != null) NocturneViolet else Color.White.copy(alpha = 0.12f))
                                .clickable { playerEngine.setAbPointB() }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = abPointBMs?.let { "B: ${formatDuration(it)}" } ?: "Set B",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = TextPrimary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .clickable {
                                    playerEngine.clearAbRepeat()
                                    showAbControls = false
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("Clear", fontSize = 11.sp, color = TextSecondary)
                        }
                    }
                }
            }
        }

        // 7. BOTTOM TIMELINE & TRANSPORT CONTROL BAR
        // Section 6: Placed inside the exact same full-bleed root Box(modifier = Modifier.fillMaxSize())
        // with symmetric padding(horizontal = 24.dp, vertical = 18.dp) and ZERO asymmetric horizontal cutout padding
        // so the bottom Play button (60.dp) and Center Play/Pause Feedback Circle (76.dp) share the exact same X = screenWidth / 2f
        AnimatedVisibility(
            visible = showFullHud,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
            ) + fadeIn(),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
            ) + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                OledBlack.copy(alpha = 0.65f),
                                OledBlack.copy(alpha = 0.92f)
                            )
                        )
                    )
                    .padding(horizontal = 24.dp, vertical = 18.dp)
            ) {
                // Point 1A: Standalone leaf composable IsolatedBottomTimelineBar so ONLY the bottom slider bar
                // reads timelineClock.positionMs and recomposes during playback!
                IsolatedBottomTimelineBar(
                    timelineClock = timelineClock,
                    isUserScrubbing = isUserScrubbing,
                    scrubPreviewPositionMsState = scrubPreviewPositionMsState,
                    fallbackDurationMs = durationMs,
                    calibrationOffsetMs = calibrationOffsetMs,
                    sliderTheme = globalSettings.playerSliderTheme,
                    isPlaying = isPlaying,
                    playedTrackColor = if (globalSettings.playerControlsTheme == PlayerControlsTheme.DYNAMIC_ACCENT_GLOW) {
                        parentOnyxTheme.accentColor
                    } else {
                        Color.White.copy(alpha = 0.92f)
                    },
                    accentColor = parentOnyxTheme.accentColor,
                    showRemainingTimeOnTimeline = displaySettings.showRemainingTimeOnTimeline,
                    onToggleRemainingTime = {
                        viewModel.updateVideoDisplaySettings {
                            it.copy(showRemainingTimeOnTimeline = !it.showRemainingTimeOnTimeline)
                        }
                    },
                    onScrubStart = { startMs ->
                        isUserScrubbing = true
                        scrubPreviewPositionMsState.longValue = startMs
                        timelineClock.positionMs = startMs
                        playerEngine.beginScrubbing()
                    },
                    onScrubMove = { targetMs ->
                        isUserScrubbing = true
                        scrubPreviewPositionMsState.longValue = targetMs
                        timelineClock.positionMs = targetMs
                        playerEngine.updateScrubPreviewPosition(targetMs, shouldHardwareSeek = true)
                    },
                    onScrubEnd = { finalMs ->
                        lockTimelineSeek(finalMs)
                        playerEngine.endScrubbing(finalMs)
                        isUserScrubbing = false
                    },
                    onSeekTo = { targetMs ->
                        lockTimelineSeek(targetMs)
                        playerEngine.seekTo(targetMs)
                    }
                )

                Spacer(modifier = Modifier.height(6.dp))

                val isPortrait = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT

                if (isPortrait) {
                    // PORTRAIT 2-ROW BOTTOM CONTROL LAYOUT (7 PlayerControlsTheme Styles):
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        ThemedTransportCluster(
                            theme = globalSettings.playerControlsTheme,
                            isPlaying = isEffectivelyPlaying,
                            isPortrait = true,
                            accentColor = parentOnyxTheme.accentColor,
                            onPrevious = { playerEngine.playPrevious() },
                            onPlayPause = { playerEngine.togglePlayPause() },
                            onNext = { playerEngine.playNext() },
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    // PORTRAIT MODE BOTTOM ROW: 4 SYMMETRICAL ICONS INCLUDING PiP MODE
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Slot 1 (Far Left): Screen Lock
                        if (globalSettings.showScreenLockButton || isHudCustomizeMode) {
                            val slot1Item = effectiveHudSlots[HudSlotPosition.BOTTOM_LEFT_SLOT] ?: QuickActionItem.SCREEN_LOCK
                            CustomizableHudSlotView(
                                slotPosition = HudSlotPosition.BOTTOM_LEFT_SLOT,
                                assignedItem = slot1Item,
                                isCustomizeMode = isHudCustomizeMode,
                                isSelectedTargetSlot = selectedEmptySlot == HudSlotPosition.BOTTOM_LEFT_SLOT,
                                isHoveredByDrag = hoveredHudSlot == HudSlotPosition.BOTTOM_LEFT_SLOT,
                                activeDecoderBadge = activeDecoder.badge,
                                playbackSpeed = playbackSpeed,
                                loopMode = loopMode,
                                isMuted = isMuted,
                                isHighlighted = false,
                                buttonSize = 42.dp,
                                iconSize = 22.dp,
                                onBoundsChanged = { rect ->
                                    hudSlotBounds[HudSlotPosition.BOTTOM_LEFT_SLOT] = rect
                                },
                                onExecuteItem = { item -> executeQuickOrHudAction(item) },
                                onRemoveToRibbon = {
                                    draftHudSlots = draftHudSlots.toMutableMap().apply {
                                        put(HudSlotPosition.BOTTOM_LEFT_SLOT, null)
                                    }
                                    selectedEmptySlot = HudSlotPosition.BOTTOM_LEFT_SLOT
                                },
                                onSelectEmptySlot = {
                                    selectedEmptySlot = HudSlotPosition.BOTTOM_LEFT_SLOT
                                },
                                onDragStartInRoot = { item, rootPos ->
                                    activeDraggedHudItem = item
                                    activeDragFingerRootOffset = rootPos
                                },
                                onDragMoveInRoot = { rootPos ->
                                    activeDragFingerRootOffset = rootPos
                                },
                                onDropAtRootPosition = { rootPoint ->
                                    activeDraggedHudItem = null
                                    val targetSlot = hudSlotBounds.entries.firstOrNull { (_, rect) ->
                                        rect.inflate(26f).contains(rootPoint)
                                    }?.key
                                    if (targetSlot != null && targetSlot != HudSlotPosition.BOTTOM_LEFT_SLOT) {
                                        val mutable = draftHudSlots.toMutableMap()
                                        val cur = mutable[HudSlotPosition.BOTTOM_LEFT_SLOT]
                                        val dest = mutable[targetSlot]
                                        mutable[targetSlot] = cur
                                        mutable[HudSlotPosition.BOTTOM_LEFT_SLOT] = dest
                                        draftHudSlots = mutable
                                        selectedEmptySlot = null
                                    }
                                }
                            )
                        } else {
                            Spacer(modifier = Modifier.size(42.dp))
                        }

                        // Slot 2 (Middle-Left): Popup Window / PiP Mode
                        val slot2Item = effectiveHudSlots[HudSlotPosition.BOTTOM_RIGHT_SLOT_1] ?: QuickActionItem.PIP_MODE
                        CustomizableHudSlotView(
                            slotPosition = HudSlotPosition.BOTTOM_RIGHT_SLOT_1,
                            assignedItem = slot2Item,
                            isCustomizeMode = isHudCustomizeMode,
                            isSelectedTargetSlot = selectedEmptySlot == HudSlotPosition.BOTTOM_RIGHT_SLOT_1,
                            isHoveredByDrag = hoveredHudSlot == HudSlotPosition.BOTTOM_RIGHT_SLOT_1,
                            activeDecoderBadge = activeDecoder.badge,
                            playbackSpeed = playbackSpeed,
                            loopMode = loopMode,
                            isMuted = isMuted,
                            isHighlighted = false,
                            buttonSize = 42.dp,
                            iconSize = 22.dp,
                            onBoundsChanged = { rect ->
                                hudSlotBounds[HudSlotPosition.BOTTOM_RIGHT_SLOT_1] = rect
                            },
                            onExecuteItem = { item -> executeQuickOrHudAction(item) },
                            onRemoveToRibbon = {
                                draftHudSlots = draftHudSlots.toMutableMap().apply {
                                    put(HudSlotPosition.BOTTOM_RIGHT_SLOT_1, null)
                                }
                                selectedEmptySlot = HudSlotPosition.BOTTOM_RIGHT_SLOT_1
                            },
                            onSelectEmptySlot = {
                                selectedEmptySlot = HudSlotPosition.BOTTOM_RIGHT_SLOT_1
                            },
                            onDragStartInRoot = { item, rootPos ->
                                activeDraggedHudItem = item
                                activeDragFingerRootOffset = rootPos
                            },
                            onDragMoveInRoot = { rootPos ->
                                activeDragFingerRootOffset = rootPos
                            },
                            onDropAtRootPosition = { rootPoint ->
                                activeDraggedHudItem = null
                                val targetSlot = hudSlotBounds.entries.firstOrNull { (_, rect) ->
                                    rect.inflate(26f).contains(rootPoint)
                                }?.key
                                if (targetSlot != null && targetSlot != HudSlotPosition.BOTTOM_RIGHT_SLOT_1) {
                                    val mutable = draftHudSlots.toMutableMap()
                                    val cur = mutable[HudSlotPosition.BOTTOM_RIGHT_SLOT_1]
                                    val dest = mutable[targetSlot]
                                    mutable[targetSlot] = cur
                                    mutable[HudSlotPosition.BOTTOM_RIGHT_SLOT_1] = dest
                                    draftHudSlots = mutable
                                    selectedEmptySlot = null
                                }
                            }
                        )

                        // Slot 3 (Middle-Right): Screen Rotation
                        val slot3Item = effectiveHudSlots[HudSlotPosition.BOTTOM_RIGHT_SLOT_2] ?: QuickActionItem.SCREEN_ROTATION
                        CustomizableHudSlotView(
                            slotPosition = HudSlotPosition.BOTTOM_RIGHT_SLOT_2,
                            assignedItem = slot3Item,
                            isCustomizeMode = isHudCustomizeMode,
                            isSelectedTargetSlot = selectedEmptySlot == HudSlotPosition.BOTTOM_RIGHT_SLOT_2,
                            isHoveredByDrag = hoveredHudSlot == HudSlotPosition.BOTTOM_RIGHT_SLOT_2,
                            activeDecoderBadge = activeDecoder.badge,
                            playbackSpeed = playbackSpeed,
                            loopMode = loopMode,
                            isMuted = isMuted,
                            isHighlighted = false,
                            buttonSize = 42.dp,
                            iconSize = 22.dp,
                            onBoundsChanged = { rect ->
                                hudSlotBounds[HudSlotPosition.BOTTOM_RIGHT_SLOT_2] = rect
                            },
                            onExecuteItem = { item -> executeQuickOrHudAction(item) },
                            onRemoveToRibbon = {
                                draftHudSlots = draftHudSlots.toMutableMap().apply {
                                    put(HudSlotPosition.BOTTOM_RIGHT_SLOT_2, null)
                                }
                                selectedEmptySlot = HudSlotPosition.BOTTOM_RIGHT_SLOT_2
                            },
                            onSelectEmptySlot = {
                                selectedEmptySlot = HudSlotPosition.BOTTOM_RIGHT_SLOT_2
                            },
                            onDragStartInRoot = { item, rootPos ->
                                activeDraggedHudItem = item
                                activeDragFingerRootOffset = rootPos
                            },
                            onDragMoveInRoot = { rootPos ->
                                activeDragFingerRootOffset = rootPos
                            },
                            onDropAtRootPosition = { rootPoint ->
                                activeDraggedHudItem = null
                                val targetSlot = hudSlotBounds.entries.firstOrNull { (_, rect) ->
                                    rect.inflate(26f).contains(rootPoint)
                                }?.key
                                if (targetSlot != null && targetSlot != HudSlotPosition.BOTTOM_RIGHT_SLOT_2) {
                                    val mutable = draftHudSlots.toMutableMap()
                                    val cur = mutable[HudSlotPosition.BOTTOM_RIGHT_SLOT_2]
                                    val dest = mutable[targetSlot]
                                    mutable[targetSlot] = cur
                                    mutable[HudSlotPosition.BOTTOM_RIGHT_SLOT_2] = dest
                                    draftHudSlots = mutable
                                    selectedEmptySlot = null
                                }
                            }
                        )

                        // Slot 4 (Far Right): Aspect Ratio / Zoom
                        val slot4Item = effectiveHudSlots[HudSlotPosition.BOTTOM_RIGHT_SLOT_3] ?: QuickActionItem.ASPECT_RATIO
                        CustomizableHudSlotView(
                            slotPosition = HudSlotPosition.BOTTOM_RIGHT_SLOT_3,
                            assignedItem = slot4Item,
                            isCustomizeMode = isHudCustomizeMode,
                            isSelectedTargetSlot = selectedEmptySlot == HudSlotPosition.BOTTOM_RIGHT_SLOT_3,
                            isHoveredByDrag = hoveredHudSlot == HudSlotPosition.BOTTOM_RIGHT_SLOT_3,
                            activeDecoderBadge = activeDecoder.badge,
                            playbackSpeed = playbackSpeed,
                            loopMode = loopMode,
                            isMuted = isMuted,
                            isHighlighted = false,
                            buttonSize = 42.dp,
                            iconSize = 22.dp,
                            onBoundsChanged = { rect ->
                                hudSlotBounds[HudSlotPosition.BOTTOM_RIGHT_SLOT_3] = rect
                            },
                            onExecuteItem = { item -> executeQuickOrHudAction(item) },
                            onRemoveToRibbon = {
                                draftHudSlots = draftHudSlots.toMutableMap().apply {
                                    put(HudSlotPosition.BOTTOM_RIGHT_SLOT_3, null)
                                }
                                selectedEmptySlot = HudSlotPosition.BOTTOM_RIGHT_SLOT_3
                            },
                            onSelectEmptySlot = {
                                selectedEmptySlot = HudSlotPosition.BOTTOM_RIGHT_SLOT_3
                            },
                            onDragStartInRoot = { item, rootPos ->
                                activeDraggedHudItem = item
                                activeDragFingerRootOffset = rootPos
                            },
                            onDragMoveInRoot = { rootPos ->
                                activeDragFingerRootOffset = rootPos
                            },
                            onDropAtRootPosition = { rootPoint ->
                                activeDraggedHudItem = null
                                val targetSlot = hudSlotBounds.entries.firstOrNull { (_, rect) ->
                                    rect.inflate(26f).contains(rootPoint)
                                }?.key
                                if (targetSlot != null && targetSlot != HudSlotPosition.BOTTOM_RIGHT_SLOT_3) {
                                    val mutable = draftHudSlots.toMutableMap()
                                    val cur = mutable[HudSlotPosition.BOTTOM_RIGHT_SLOT_3]
                                    val dest = mutable[targetSlot]
                                    mutable[targetSlot] = cur
                                    mutable[HudSlotPosition.BOTTOM_RIGHT_SLOT_3] = dest
                                    draftHudSlots = mutable
                                    selectedEmptySlot = null
                                }
                            }
                        )
                    }
                } else {
                    // LANDSCAPE MODE (90° & 270° 180-Degree Symmetric Full-Bleed Container):
                    Box(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Left Slot (Alignment.CenterStart): Screen Lock button
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.align(Alignment.CenterStart)
                        ) {
                            if (globalSettings.showScreenLockButton || isHudCustomizeMode) {
                                val bottomLeftItem = effectiveHudSlots[HudSlotPosition.BOTTOM_LEFT_SLOT]
                                CustomizableHudSlotView(
                                    slotPosition = HudSlotPosition.BOTTOM_LEFT_SLOT,
                                    assignedItem = bottomLeftItem,
                                    isCustomizeMode = isHudCustomizeMode,
                                    isSelectedTargetSlot = selectedEmptySlot == HudSlotPosition.BOTTOM_LEFT_SLOT,
                                    isHoveredByDrag = hoveredHudSlot == HudSlotPosition.BOTTOM_LEFT_SLOT,
                                    activeDecoderBadge = activeDecoder.badge,
                                    playbackSpeed = playbackSpeed,
                                    loopMode = loopMode,
                                    isMuted = isMuted,
                                    isHighlighted = false,
                                    buttonSize = 42.dp,
                                    iconSize = 22.dp,
                                    onBoundsChanged = { rect ->
                                        hudSlotBounds[HudSlotPosition.BOTTOM_LEFT_SLOT] = rect
                                    },
                                    onExecuteItem = { item -> executeQuickOrHudAction(item) },
                                    onRemoveToRibbon = {
                                        draftHudSlots = draftHudSlots.toMutableMap().apply {
                                            put(HudSlotPosition.BOTTOM_LEFT_SLOT, null)
                                        }
                                        selectedEmptySlot = HudSlotPosition.BOTTOM_LEFT_SLOT
                                    },
                                    onSelectEmptySlot = {
                                        selectedEmptySlot = HudSlotPosition.BOTTOM_LEFT_SLOT
                                    },
                                    onDragStartInRoot = { item, rootPos ->
                                        activeDraggedHudItem = item
                                        activeDragFingerRootOffset = rootPos
                                    },
                                    onDragMoveInRoot = { rootPos ->
                                        activeDragFingerRootOffset = rootPos
                                    },
                                    onDropAtRootPosition = { rootPoint ->
                                        activeDraggedHudItem = null
                                        val targetSlot = hudSlotBounds.entries.firstOrNull { (_, rect) ->
                                            rect.inflate(26f).contains(rootPoint)
                                        }?.key
                                        when {
                                            targetSlot != null && targetSlot != HudSlotPosition.BOTTOM_LEFT_SLOT -> {
                                                val mutable = draftHudSlots.toMutableMap()
                                                val cur = mutable[HudSlotPosition.BOTTOM_LEFT_SLOT]
                                                val dest = mutable[targetSlot]
                                                mutable[targetSlot] = cur
                                                mutable[HudSlotPosition.BOTTOM_LEFT_SLOT] = dest
                                                draftHudSlots = mutable
                                                selectedEmptySlot = null
                                            }
                                            rootPoint.y < (hudSlotBounds[HudSlotPosition.BOTTOM_LEFT_SLOT]?.top ?: 0f) - 48f -> {
                                                draftHudSlots = draftHudSlots.toMutableMap().apply {
                                                    put(HudSlotPosition.BOTTOM_LEFT_SLOT, null)
                                                }
                                                selectedEmptySlot = HudSlotPosition.BOTTOM_LEFT_SLOT
                                            }
                                        }
                                    }
                                )
                            } else {
                                Spacer(modifier = Modifier.size(42.dp))
                            }
                        }

                        // Center Transport Cluster: Strictly Modifier.align(Alignment.Center) with 7 PlayerControlsTheme styles
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            ThemedTransportCluster(
                                theme = globalSettings.playerControlsTheme,
                                isPlaying = isEffectivelyPlaying,
                                isPortrait = false,
                                accentColor = parentOnyxTheme.accentColor,
                                onPrevious = { playerEngine.playPrevious() },
                                onPlayPause = { playerEngine.togglePlayPause() },
                                onNext = { playerEngine.playNext() }
                            )
                        }

                        // Spec 8: Right Slot (Alignment.CenterEnd): 3 Symmetrical Icons (PiP Mode, Screen Rotation, Aspect Ratio / Zoom)
                        Row(
                            modifier = Modifier.align(Alignment.CenterEnd),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val bottomRightSlots = listOf(
                                HudSlotPosition.BOTTOM_RIGHT_SLOT_1,
                                HudSlotPosition.BOTTOM_RIGHT_SLOT_2,
                                HudSlotPosition.BOTTOM_RIGHT_SLOT_3
                            )
                            bottomRightSlots.forEach { slotPos ->
                                val assignedItem = effectiveHudSlots[slotPos]
                                CustomizableHudSlotView(
                                    slotPosition = slotPos,
                                    assignedItem = assignedItem,
                                    isCustomizeMode = isHudCustomizeMode,
                                    isSelectedTargetSlot = selectedEmptySlot == slotPos,
                                    isHoveredByDrag = hoveredHudSlot == slotPos,
                                    activeDecoderBadge = activeDecoder.badge,
                                    playbackSpeed = playbackSpeed,
                                    loopMode = loopMode,
                                    isMuted = isMuted,
                                    isHighlighted = false,
                                    buttonSize = 42.dp,
                                    iconSize = 22.dp,
                                    onBoundsChanged = { rect -> hudSlotBounds[slotPos] = rect },
                                    onExecuteItem = { item -> executeQuickOrHudAction(item) },
                                    onRemoveToRibbon = {
                                        draftHudSlots = draftHudSlots.toMutableMap().apply {
                                            put(slotPos, null)
                                        }
                                        selectedEmptySlot = slotPos
                                    },
                                    onSelectEmptySlot = {
                                        selectedEmptySlot = slotPos
                                    },
                                    onDragStartInRoot = { item, rootPos ->
                                        activeDraggedHudItem = item
                                        activeDragFingerRootOffset = rootPos
                                    },
                                    onDragMoveInRoot = { rootPos ->
                                        activeDragFingerRootOffset = rootPos
                                    },
                                    onDropAtRootPosition = { rootPoint ->
                                        activeDraggedHudItem = null
                                        val targetSlot = hudSlotBounds.entries.firstOrNull { (_, rect) ->
                                            rect.inflate(26f).contains(rootPoint)
                                        }?.key
                                        when {
                                            targetSlot != null && targetSlot != slotPos -> {
                                                val mutable = draftHudSlots.toMutableMap()
                                                val cur = mutable[slotPos]
                                                val dest = mutable[targetSlot]
                                                mutable[targetSlot] = cur
                                                mutable[slotPos] = dest
                                                draftHudSlots = mutable
                                                selectedEmptySlot = null
                                            }
                                            rootPoint.y < (hudSlotBounds[slotPos]?.top ?: 0f) - 48f -> {
                                                draftHudSlots = draftHudSlots.toMutableMap().apply {
                                                    put(slotPos, null)
                                                }
                                                selectedEmptySlot = slotPos
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Point 3.1: Clean Separation When Any Menu/Sheet Is Open:
        // Dedicated dismiss overlay that ONLY closes the open menu and consumes the touch event
        // so closing a menu never triggers a double-tap seek or play/pause.
        if ((isAudioMenuOpen || isSubtitleMenuOpen || isToolsMenuOpen || isAspectRatioSheetOpen || isSpeedSheetOpen) && !isLocked && !isSystemPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                activeRightDrawer = ActiveRightDrawer.NONE
                                activeModal = ActivePlayerModal.NONE
                                showNetworkStreamDialog = false
                                lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                            }
                        )
                    }
                    .testTag("menu_dismiss_scrim_overlay")
            )
        }

        // 8. RIGHT-SIDE UNIFIED 80%-HEIGHT FLOATING GLASS TILE DRAWERS (SECTION 6)
        AnimatedVisibility(
            visible = activeRightDrawer != ActiveRightDrawer.NONE && !isLocked && !isSystemPipMode,
            enter = slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
            ) + fadeIn(spring(dampingRatio = 0.82f, stiffness = 380f)),
            exit = slideOutHorizontally(
                targetOffsetX = { it },
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
            ) + fadeOut(spring(dampingRatio = 0.82f, stiffness = 380f)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
        ) {
            SwipeToDismissRightDrawerContainer(
                activeDrawer = activeRightDrawer,
                menuDismissSensitivity = gestureConfig.menuDismissSensitivity,
                onDismiss = {
                    activeRightDrawer = ActiveRightDrawer.NONE
                    lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                }
            ) {
            when (activeRightDrawer) {
                ActiveRightDrawer.AUDIO_TRACK -> {
                    AudioTrackRightDrawer(
                        tracks = audioTracks,
                        isAudioDisabled = isAudioTrackDisabled,
                        swAudioPreferred = swAudioPreferred,
                        externalAudioName = externalAudioName,
                        stereoMode = stereoMode,
                        audioSyncOffsetMs = audioSyncOffsetMs,
                        avSyncEnabled = avSyncEnabled,
                        virtualVolume = virtualVolume,
                        isBoostEnabled = isBoostEnabled,
                        dialogueDrcEnabled = dialogueDrcEnabled,
                        onSelectTrack = { playerEngine.selectTrack(it) },
                        onSetAudioDisabled = { playerEngine.setAudioTrackDisabled(it) },
                        onToggleSwAudio = { playerEngine.toggleSwAudioPreferred(it) },
                        onOpenExternalAudio = { externalAudioLauncher.launch(arrayOf("audio/*")) },
                        onClearExternalAudio = { playerEngine.clearExternalAudioFile() },
                        onSelectStereoMode = { playerEngine.setStereoMode(it) },
                        onAdjustAudioSync = { playerEngine.adjustAudioSyncOffset(it) },
                        onResetAudioSync = { playerEngine.resetAudioSyncOffset() },
                        onToggleAvSync = { playerEngine.toggleAvSync(it) },
                        onVolumeChange = { playerEngine.setVirtualVolume(it) },
                        onToggleBoostEnabled = { playerEngine.toggleVolumeBoostEnabled(it) },
                        onToggleDialogueDrc = { playerEngine.toggleDialogueDrc(it) },
                        onClose = {
                            activeRightDrawer = ActiveRightDrawer.NONE
                            lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                        }
                    )
                }

                ActiveRightDrawer.SUBTITLE -> {
                    SubtitleRightDrawer(
                        tracks = subtitleTracks,
                        subtitlesEnabled = subtitlesEnabled,
                        externalSubtitleName = externalSubtitleName,
                        subtitleSyncOffsetMs = subtitleSyncOffsetMs,
                        subtitleSpeedMultiplier = subtitleSpeedMultiplier,
                        customization = subtitleCustomization,
                        onToggleSubtitles = { playerEngine.toggleSubtitlesEnabled(it) },
                        onSelectTrack = { playerEngine.selectTrack(it) },
                        onOpenExternalSubtitle = { externalSubtitleLauncher.launch(arrayOf("*/*")) },
                        onAdjustSubtitleSync = { playerEngine.adjustSubtitleSyncOffset(it) },
                        onResetSubtitleSync = { playerEngine.resetSubtitleSyncOffset() },
                        onSubtitleSpeedChange = { playerEngine.setSubtitleSpeedMultiplier(it) },
                        onUpdateCustomization = { viewModel.updateSubtitleCustomization(it) },
                        onClose = {
                            activeRightDrawer = ActiveRightDrawer.NONE
                            lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                        }
                    )
                }

                ActiveRightDrawer.MORE_POWER_GRID -> {
                    MorePowerGridRightDrawer(
                        activeDecoder = activeDecoder,
                        playbackSpeed = playbackSpeed,
                        aspectRatioMode = aspectRatioMode,
                        longPressSpeedMultiplier = gestureConfig.longPressSpeedMultiplier,
                        displaySettings = displaySettings,
                        bookmarkCount = currentBookmarks.size,
                        isBackgroundPlay = isBackgroundPlay,
                        onSelectDecoder = { playerEngine.switchDecoder(it) },
                        onCycleAspectRatio = { playerEngine.cycleAspectRatio() },
                        onOpenPlaybackSpeed = {
                            activeRightDrawer = ActiveRightDrawer.NONE
                            activeModal = ActivePlayerModal.PLAYBACK_SPEED
                        },
                        onCycleLongPressSpeed = {
                            val speeds = listOf(1.5f, 2.0f, 2.5f, 3.0f, 4.0f)
                            val curIdx = speeds.indexOfFirst { kotlin.math.abs(it - gestureConfig.longPressSpeedMultiplier) < 0.05f }
                            val nextSpeed = speeds[(curIdx + 1) % speeds.size]
                            viewModel.updateGestureConfig { it.copy(longPressSpeedMultiplier = nextSpeed) }
                            playerEngine.showGlassToast("Long-Press Speed FF: ${nextSpeed}X")
                        },
                        onOpenEqualizer = { activeRightDrawer = ActiveRightDrawer.PRO_EQUALIZER },
                        onOpenSubtitleStyle = { activeRightDrawer = ActiveRightDrawer.SUBTITLE },
                        onOpenSleepTimer = {
                            activeRightDrawer = ActiveRightDrawer.NONE
                            activeModal = ActivePlayerModal.SLEEP_TIMER
                        },
                        onOpenCustomizeRibbon = {
                            activeRightDrawer = ActiveRightDrawer.NONE
                            draftHudSlots = hudSlotAssignments
                            draftRibbonOrder = normalizeRibbonOrder(pinnedRibbonItems, hudSlotAssignments)
                            isHudCustomizeMode = true
                            isHudVisible = true
                        },
                        onOpenDisplaySettings = { activeRightDrawer = ActiveRightDrawer.DISPLAY_SETTINGS },
                        onOpenPlaylists = { activeRightDrawer = ActiveRightDrawer.PLAYLISTS },
                        onLockInVault = {
                            val video = currentVideo
                            if (video != null) {
                                viewModel.moveVideosToPrivateVault(listOf(video.uri.toString()))
                                activeRightDrawer = ActiveRightDrawer.NONE
                                lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                            }
                        },
                        onOpenNetworkStream = {
                            activeRightDrawer = ActiveRightDrawer.NONE
                            showNetworkStreamDialog = true
                        },
                        onOpenMediaInfo = { activeRightDrawer = ActiveRightDrawer.MEDIA_INFO },
                        onShareCurrentVideo = {
                            val video = currentVideo ?: return@MorePowerGridRightDrawer
                            try {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, video.title)
                                    putExtra(Intent.EXTRA_TEXT, "${video.title}\n${video.uri}")
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Video"))
                            } catch (_: Exception) {
                                playerEngine.showGlassToast("Share sheet opened")
                            }
                        },
                        onCutSnapshot = { viewModel.saveCutSnapshotMarker() },
                        onOpenBookmarks = {
                            viewModel.refreshCurrentBookmarks()
                            activeRightDrawer = ActiveRightDrawer.BOOKMARKS
                        },
                        onOpenControlsGestures = { activeRightDrawer = ActiveRightDrawer.CONTROLS_GESTURES },
                        onToggleAbRepeat = {
                            showAbControls = !showAbControls
                            if (!showAbControls) playerEngine.clearAbRepeat()
                            activeRightDrawer = ActiveRightDrawer.NONE
                            lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                        },
                        onOpenAudioBoost = {
                            activeRightDrawer = ActiveRightDrawer.AUDIO_TRACK
                        },
                        onToggleBackgroundPlay = {
                            viewModel.toggleBackgroundPlay()
                        },
                        onToggleVideoDisplay = { enabled ->
                            viewModel.updateVideoDisplaySettings { it.copy(videoDisplayEnabled = enabled) }
                        },
                        onToggleShortcutsRibbon = { show ->
                            viewModel.updateVideoDisplaySettings { it.copy(showQuickShortcutsRibbon = show) }
                        },
                        onClose = {
                            activeRightDrawer = ActiveRightDrawer.NONE
                            lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                        }
                    )
                }

                ActiveRightDrawer.DISPLAY_SETTINGS -> {
                    DisplaySettingsRightDrawer(
                        settings = displaySettings,
                        onUpdate = { viewModel.updateVideoDisplaySettings(it) },
                        onResetColors = { viewModel.resetVideoColorFilters() },
                        onClose = { activeRightDrawer = ActiveRightDrawer.MORE_POWER_GRID }
                    )
                }

                ActiveRightDrawer.PLAYLISTS -> {
                    PlaylistsQueueRightDrawer(
                        queue = playlistQueue,
                        currentVideo = currentVideo,
                        onSelectVideo = { selected ->
                            playerEngine.loadAndPlayVideo(selected, playlistQueue, startFromBeginning = true)
                        },
                        onMoveItem = { from, to -> playerEngine.moveQueueItem(from, to) },
                        onRemoveItem = { idx -> playerEngine.removeFromQueue(idx) },
                        onClose = { activeRightDrawer = ActiveRightDrawer.MORE_POWER_GRID }
                    )
                }

                ActiveRightDrawer.BOOKMARKS -> {
                    BookmarksRightDrawer(
                        currentPositionMs = (exoPlayer?.currentPosition ?: playerEngine.currentPositionMs.value).coerceAtLeast(0L),
                        bookmarks = currentBookmarks,
                        onAddBookmark = { label -> viewModel.addBookmarkAtCurrentPosition(label) },
                        onSeekToBookmark = { pos -> playerEngine.seekTo(pos) },
                        onDeleteBookmark = { id -> viewModel.deleteBookmark(id) },
                        onClose = { activeRightDrawer = ActiveRightDrawer.MORE_POWER_GRID }
                    )
                }

                ActiveRightDrawer.MEDIA_INFO -> {
                    MediaInformationRightDrawer(
                        video = currentVideo,
                        videoWidth = videoWidth,
                        videoHeight = videoHeight,
                        activeDecoder = activeDecoder,
                        audioTracks = audioTracks,
                        onClose = { activeRightDrawer = ActiveRightDrawer.MORE_POWER_GRID }
                    )
                }

                ActiveRightDrawer.CONTROLS_GESTURES -> {
                    ControlsAndGesturesRightDrawer(
                        config = gestureConfig,
                        onUpdateConfig = { viewModel.updateGestureConfig(it) },
                        onClose = { activeRightDrawer = ActiveRightDrawer.MORE_POWER_GRID }
                    )
                }

                ActiveRightDrawer.PRO_EQUALIZER -> {
                    ProEqualizerRightDrawer(
                        enabled = eqEnabled,
                        activePreset = eqPreset,
                        bands = eqBands,
                        bassBoostStrength = bassBoostStrength,
                        virtualVolume = virtualVolume,
                        onToggleEnabled = { playerEngine.setEqualizerEnabled(it) },
                        onSelectPreset = { playerEngine.applyEqPreset(it) },
                        onBandChange = { idx, mb -> playerEngine.setEqBandLevel(idx, mb) },
                        onBassBoostChange = { playerEngine.setBassBoost(it) },
                        onLoudnessBoostChange = { vol ->
                            if (vol > 1.0f && !isBoostEnabled) {
                                playerEngine.toggleVolumeBoostEnabled(true)
                            }
                            playerEngine.setVirtualVolume(vol)
                        },
                        onReset = { playerEngine.resetEqualizer() },
                        onClose = {
                            activeRightDrawer = ActiveRightDrawer.NONE
                            lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                        }
                    )
                }

                ActiveRightDrawer.NONE -> {}
            }
            }
        }

        // 8B. SECTION 5: CENTERED "CUSTOMIZE HUD" MODAL WINDOW (SHORTER HEIGHT, 2 SWIPEABLE ROWS, TINY `›` ARROW)
        AnimatedVisibility(
            visible = isHudCustomizeMode && !isSystemPipMode,
            enter = fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.92f),
            exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.92f),
            modifier = Modifier
                .align(Alignment.Center)
                .zIndex(25f)
        ) {
            CenteredCustomizeHudModalCard(
                draftSlots = draftHudSlots,
                draftRibbonOrder = draftRibbonOrder,
                selectedEmptySlot = selectedEmptySlot,
                hudSlotBounds = hudSlotBounds,
                activeDecoderBadge = activeDecoder.badge,
                playbackSpeed = playbackSpeed,
                loopMode = loopMode,
                isMuted = isMuted,
                onReorderRibbon = { newOrder ->
                    draftRibbonOrder = normalizeRibbonOrder(newOrder, draftHudSlots)
                },
                onToggleItemOnHud = { item ->
                    val currentMap = draftHudSlots.toMutableMap()
                    val currentRibbon = normalizeRibbonOrder(draftRibbonOrder, currentMap).toMutableList()
                    val existingSlot = currentMap.entries.firstOrNull { it.value == item }?.key
                    if (existingSlot != null) {
                        // Remove from HUD -> append to end of active ribbonOrder (just before trailing green block)
                        currentMap[existingSlot] = null
                        if (item != QuickActionItem.DECODER_BADGE && item !in currentRibbon) {
                            currentRibbon.add(item)
                        }
                        selectedEmptySlot = existingSlot
                    } else {
                        val slotToFill = selectedEmptySlot
                            ?: HudSlotPosition.entries.firstOrNull { currentMap[it] == null }
                            ?: HudSlotPosition.TOP_SLOT_2
                        val displacedHudTool = currentMap[slotToFill]
                        val vacatedIdx = currentRibbon.indexOf(item)
                        if (vacatedIdx >= 0) {
                            currentRibbon.removeAt(vacatedIdx)
                        }
                        currentMap[slotToFill] = item
                        if (displacedHudTool != null &&
                            displacedHudTool != item &&
                            displacedHudTool != QuickActionItem.DECODER_BADGE &&
                            displacedHudTool !in currentRibbon
                        ) {
                            val insertIdx = if (vacatedIdx >= 0) vacatedIdx.coerceIn(0, currentRibbon.size) else currentRibbon.size
                            currentRibbon.add(insertIdx, displacedHudTool)
                        }
                        selectedEmptySlot = null
                    }
                    draftHudSlots = currentMap
                    draftRibbonOrder = normalizeRibbonOrder(currentRibbon, currentMap)
                },
                onDragStartInRoot = { item, rootPoint ->
                    activeDraggedHudItem = item
                    activeDragFingerRootOffset = rootPoint
                },
                onDragMoveInRoot = { rootPoint ->
                    activeDragFingerRootOffset = rootPoint
                },
                onDragEndInRoot = {
                    activeDraggedHudItem = null
                },
                onDropItemOnSlot = { item, targetSlot ->
                    activeDraggedHudItem = null
                    val currentMap = draftHudSlots.toMutableMap()
                    val currentRibbon = normalizeRibbonOrder(draftRibbonOrder, currentMap).toMutableList()
                    val existingSlot = currentMap.entries.firstOrNull { it.value == item }?.key
                    val displacedHudTool = currentMap[targetSlot]

                    if (existingSlot != null) {
                        // Dragging a green on-screen HUD icon onto another HUD slot -> swap slots cleanly
                        if (existingSlot != targetSlot) {
                            currentMap[existingSlot] = displacedHudTool
                            currentMap[targetSlot] = item
                        }
                    } else {
                        // Dragging an active Ribbon icon onto a HUD slot -> remove from ribbon & insert displaced HUD tool at vacated index
                        val vacatedIdx = currentRibbon.indexOf(item)
                        if (vacatedIdx >= 0) {
                            currentRibbon.removeAt(vacatedIdx)
                        }
                        currentMap[targetSlot] = item
                        if (displacedHudTool != null &&
                            displacedHudTool != item &&
                            displacedHudTool != QuickActionItem.DECODER_BADGE &&
                            displacedHudTool !in currentRibbon
                        ) {
                            val insertIdx = if (vacatedIdx >= 0) vacatedIdx.coerceIn(0, currentRibbon.size) else currentRibbon.size
                            currentRibbon.add(insertIdx, displacedHudTool)
                        }
                    }
                    draftHudSlots = currentMap
                    draftRibbonOrder = normalizeRibbonOrder(currentRibbon, currentMap)
                    selectedEmptySlot = null
                },
                onCancel = {
                    activeDraggedHudItem = null
                    draftHudSlots = hudSlotAssignments
                    draftRibbonOrder = normalizeRibbonOrder(pinnedRibbonItems, hudSlotAssignments)
                    isHudCustomizeMode = false
                    selectedEmptySlot = null
                },
                onApply = {
                    activeDraggedHudItem = null
                    val finalRibbonOrder = normalizeRibbonOrder(draftRibbonOrder, draftHudSlots)
                    viewModel.applyHudSlotAssignments(draftHudSlots, finalRibbonOrder)
                    isHudCustomizeMode = false
                    selectedEmptySlot = null
                }
            )
        }

        // 8C. SECTION 5.4: VISIBLE TOP-LEVEL FLOATING GHOST ICON DURING DRAG-AND-DROP (zIndex = 200f)
        val draggedItem = activeDraggedHudItem
        if (draggedItem != null && isHudCustomizeMode) {
            val density = LocalDensity.current
            val halfSizePx = with(density) { 26.dp.toPx() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .zIndex(200f)
                    .offset {
                        IntOffset(
                            x = (activeDragFingerRootOffset.x - halfSizePx).roundToInt(),
                            y = (activeDragFingerRootOffset.y - halfSizePx).roundToInt()
                        )
                    }
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color(0xF222222C))
                    .border(2.dp, Color(0xFF4ADE80), CircleShape)
                    .testTag("floating_drag_hud_ghost_icon")
            ) {
                when (draggedItem) {
                    QuickActionItem.DECODER_BADGE -> {
                        Text(
                            text = activeDecoder.badge,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                    }
                    QuickActionItem.SPEED -> {
                        Text(
                            text = formatSpeedLabel(playbackSpeed),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = iconForQuickAction(draggedItem, loopMode, isMuted),
                            contentDescription = draggedItem.label,
                            tint = Color(0xFF4ADE80),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }

        // 9. SECTION 4: COMPACT, LOWERED ON-SCREEN NOTIFICATION PILL NEAR TIMELINE SCRUBBER
        val isPortraitForToast = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT
        AnimatedVisibility(
            visible = toastMessage != null && !isSystemPipMode,
            enter = fadeIn(tween(180)) + slideInVertically { it / 2 },
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (isPortraitForToast) 148.dp else 96.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xE018181E))
                    .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = toastMessage ?: "",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = TextPrimary
                )
            }
        }

        // 10. CENTER MODALS
        when (activeModal) {
            ActivePlayerModal.PLAYBACK_SPEED -> {
                PlaybackSpeedDialog(
                    currentSpeed = playbackSpeed,
                    onSpeedChange = { playerEngine.setPlaybackSpeed(it) },
                    onDismiss = {
                        activeModal = ActivePlayerModal.NONE
                        lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                    }
                )
            }
            ActivePlayerModal.SLEEP_TIMER -> {
                SleepTimerDialog(
                    remainingSec = sleepTimerRemainingSec?.toLong(),
                    sleepAtEnd = sleepAtEndOfVideo,
                    onSelectMinutes = { mins, end -> playerEngine.startSleepTimer(mins, end) },
                    onDismiss = {
                        activeModal = ActivePlayerModal.NONE
                        lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                    }
                )
            }
            ActivePlayerModal.CUSTOMISE_RIBBON -> {
                CustomiseRibbonDialog(
                    pinnedItems = pinnedRibbonItems,
                    onToggleItem = { viewModel.togglePinnedRibbonItem(it) },
                    onMoveItem = { item, dir -> viewModel.movePinnedRibbonItem(item, dir) },
                    onDismiss = {
                        activeModal = ActivePlayerModal.NONE
                        lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                    }
                )
            }
            else -> {}
        }

        if (showNetworkStreamDialog) {
            UrlStreamDialog(
                onPlayStream = { url, title ->
                    viewModel.addAndPlayStreamUrl(url, title)
                },
                onDismiss = {
                    showNetworkStreamDialog = false
                    lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                }
            )
        }

        // Point 6: Vault PIN Lock overlay over paused player when returning from background after > 5 seconds
        if (isPlayingFromVault && isVaultPinConfigured && !isVaultUnlocked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF090A0E))
                    .zIndex(99f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                VaultPinPadLockView(
                    hasRecoveryPhrase = viewModel.prefs.hasVaultRecoveryPhrase,
                    onVerifyPin = { pin ->
                        val unlocked = viewModel.attemptUnlockVaultWithPin(pin)
                        if (unlocked) {
                            exoPlayer?.play()
                        }
                        unlocked
                    },
                    onVerifyRecoveryPhrase = { phrase ->
                        val unlocked = viewModel.attemptUnlockVaultWithRecovery(phrase)
                        if (unlocked) {
                            exoPlayer?.play()
                        }
                        unlocked
                    },
                    onBackClick = {
                        restoreSystemBrightness()
                        viewModel.exitVaultPinLockToHome()
                    },
                    showTopBackArrow = true
                )
            }
        }
    }
    }
}

@Composable
private fun LiveSubtitleOverlayLeaf(
    playerEngine: com.example.player.PlayerEngineManager,
    customization: SubtitleCustomization,
    modifier: Modifier = Modifier
) {
    val activeSubtitleText by playerEngine.activeSubtitleText.collectAsState()
    AnimatedVisibility(
        visible = !activeSubtitleText.isNullOrBlank(),
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        LiveSubtitleOverlayCueBox(
            text = activeSubtitleText ?: "",
            customization = customization
        )
    }
}

@Composable
private fun LiveDecoderTelemetryLeaf(
    playerEngine: com.example.player.PlayerEngineManager,
    decoderBadge: String,
    resolutionBadge: String
) {
    val liveTelemetry by playerEngine.liveTelemetry.collectAsState()
    LiveDecoderTelemetryHud(
        telemetry = liveTelemetry,
        decoderBadge = decoderBadge,
        resolutionBadge = resolutionBadge
    )
}

/**
 * Point 1A: Dedicated @Stable state holder for the isolated bottom timeline bar.
 * Never read timelineClock.positionMs inside NocturnePlayerScreen so only IsolatedBottomTimelineBar recomposes on ticks.
 */
@Stable
class TimelineClockState(initialPositionMs: Long = 0L, initialDurationMs: Long = 1L) {
    var positionMs by mutableLongStateOf(initialPositionMs)
    var durationMs by mutableLongStateOf(initialDurationMs)
    var pendingSeekTargetMs: Long = -1L
    var seekLockUntilRealtimeMs: Long = 0L
}

@Composable
fun IsolatedBottomTimelineBar(
    timelineClock: TimelineClockState,
    isUserScrubbing: Boolean,
    scrubPreviewPositionMsState: androidx.compose.runtime.LongState,
    fallbackDurationMs: Long,
    calibrationOffsetMs: Long,
    sliderTheme: PlayerSliderTheme,
    isPlaying: Boolean,
    playedTrackColor: Color,
    accentColor: Color,
    showRemainingTimeOnTimeline: Boolean,
    onToggleRemainingTime: () -> Unit,
    onScrubStart: (Long) -> Unit,
    onScrubMove: (Long) -> Unit,
    onScrubEnd: (Long) -> Unit,
    onSeekTo: (Long) -> Unit
) {
    val safeDur = maxOf(fallbackDurationMs, timelineClock.durationMs, 1L)
    val activePositionMs = if (isUserScrubbing) {
        scrubPreviewPositionMsState.longValue
    } else {
        timelineClock.positionMs
    }
    val displayedPositionMs = if (isUserScrubbing) {
        scrubPreviewPositionMsState.longValue
    } else {
        (activePositionMs + calibrationOffsetMs).coerceIn(0L, safeDur)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = formatDuration(displayedPositionMs),
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = TextPrimary
        )

        OnyxCapsuleTimelineScrubber(
            currentPositionMs = activePositionMs,
            durationMs = safeDur,
            sliderTheme = sliderTheme,
            isPlaying = isPlaying,
            playedTrackColor = playedTrackColor,
            accentColor = accentColor,
            onScrubStart = onScrubStart,
            onScrubMove = { targetMs, _ -> onScrubMove(targetMs) },
            onScrubEnd = { finalMs ->
                timelineClock.positionMs = finalMs
                onScrubEnd(finalMs)
            },
            onSeekTo = { targetMs ->
                timelineClock.positionMs = targetMs
                onSeekTo(targetMs)
            },
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        )

        val rightTimeText = if (showRemainingTimeOnTimeline) {
            formatDuration((safeDur - displayedPositionMs).coerceAtLeast(0L), prefixNegative = true)
        } else {
            formatDuration(safeDur)
        }
        Text(
            text = rightTimeText,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = TextSecondary,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onToggleRemainingTime)
                .padding(horizontal = 4.dp, vertical = 2.dp)
                .testTag("toggle_remaining_time")
        )
    }
}

@Composable
private fun ThemedTransportCluster(
    theme: PlayerControlsTheme,
    isPlaying: Boolean,
    isPortrait: Boolean,
    accentColor: Color,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val playIcon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow
    val playContentDesc = if (isPlaying) "Pause" else "Play"
    // Section 6: Prev and Next are identical 44.dp buttons with symmetric 18.dp spacing around the 60.dp Play/Pause button
    val centerSize = 60.dp
    val spacing = 18.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
    ) {
    when (theme) {
        PlayerControlsTheme.DEFAULT_ONYX_CLASSIC -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(0.7.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                        .testTag("previous_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Previous Video",
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(centerSize)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(onClick = onPlayPause)
                        .testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = playIcon,
                        contentDescription = playContentDesc,
                        tint = OledBlack,
                        modifier = Modifier.size(30.dp)
                    )
                }

                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(0.7.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                        .testTag("next_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next Video",
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        PlayerControlsTheme.FROSTED_SQUIRCLE -> {
            val squircle = RoundedCornerShape(14.dp)
            val specularBorder = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.10f))
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(squircle)
                        .background(Color(0xDD1A1C24))
                        .border(0.9.dp, specularBorder, squircle)
                        .clickable(onClick = onPrevious)
                        .testTag("previous_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Previous Video",
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(centerSize)
                        .clip(squircle)
                        .background(Color(0xF0252834))
                        .border(1.2.dp, specularBorder, squircle)
                        .clickable(onClick = onPlayPause)
                        .testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = playIcon,
                        contentDescription = playContentDesc,
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(squircle)
                        .background(Color(0xDD1A1C24))
                        .border(0.9.dp, specularBorder, squircle)
                        .clickable(onClick = onNext)
                        .testTag("next_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next Video",
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        PlayerControlsTheme.MINIMAL_WIREFRAME -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Transparent)
                        .border(1.3.dp, Color.White.copy(alpha = 0.72f), CircleShape)
                        .clickable(onClick = onPrevious)
                        .testTag("previous_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Previous Video",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(centerSize)
                        .clip(CircleShape)
                        .background(Color.Transparent)
                        .border(1.5.dp, accentColor, CircleShape)
                        .clickable(onClick = onPlayPause)
                        .testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = playIcon,
                        contentDescription = playContentDesc,
                        tint = accentColor,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Transparent)
                        .border(1.3.dp, Color.White.copy(alpha = 0.72f), CircleShape)
                        .clickable(onClick = onNext)
                        .testTag("next_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next Video",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        PlayerControlsTheme.CINEMA_DOCK -> {
            // Unified floating smoked-glass stadium dock capsule (height = 66.dp, RoundedCornerShape(33.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(66.dp)
                    .clip(RoundedCornerShape(33.dp))
                    .background(Color(0xE814161E))
                    .border(1.dp, accentColor.copy(alpha = 0.42f), RoundedCornerShape(33.dp))
                    .padding(horizontal = 16.dp)
            ) {
                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .testTag("previous_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Previous Video",
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(centerSize)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(onClick = onPlayPause)
                        .testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = playIcon,
                        contentDescription = playContentDesc,
                        tint = OledBlack,
                        modifier = Modifier.size(28.dp)
                    )
                }

                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .testTag("next_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next Video",
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        PlayerControlsTheme.SEGMENTED_PILL -> {
            // Symmetric Prev & Next buttons (44.dp x 44.dp) with 18.dp spacing around 60.dp center Play/Pause pill
            val leftPill = RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp, topEnd = 10.dp, bottomEnd = 10.dp)
            val rightPill = RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 22.dp, bottomEnd = 22.dp)
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(leftPill)
                        .background(Color(0xDD1C1E28))
                        .border(0.8.dp, Color.White.copy(alpha = 0.20f), leftPill)
                        .clickable(onClick = onPrevious)
                        .testTag("previous_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Previous Video",
                        tint = TextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(centerSize)
                        .clip(RoundedCornerShape(30.dp))
                        .background(Color.White)
                        .clickable(onClick = onPlayPause)
                        .testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = playIcon,
                        contentDescription = playContentDesc,
                        tint = OledBlack,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(rightPill)
                        .background(Color(0xDD1C1E28))
                        .border(0.8.dp, Color.White.copy(alpha = 0.20f), rightPill)
                        .clickable(onClick = onNext)
                        .testTag("next_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next Video",
                        tint = TextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }

        PlayerControlsTheme.TACTILE_MATTE -> {
            // Deep opaque carbon-matte (#0B0B0E) buttons with dual concentric bevel rings (1.5dp outer dark border + 0.8dp inner accent ring)
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0B0B0E))
                        .border(1.5.dp, Color(0xFF282A34), CircleShape)
                        .padding(3.dp)
                        .border(0.8.dp, accentColor.copy(alpha = 0.55f), CircleShape)
                        .clickable(onClick = onPrevious)
                        .testTag("previous_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Previous Video",
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(centerSize)
                        .clip(CircleShape)
                        .background(Color(0xFF0B0B0E))
                        .border(1.5.dp, Color(0xFF2C2E3A), CircleShape)
                        .padding(4.dp)
                        .border(0.9.dp, accentColor, CircleShape)
                        .clickable(onClick = onPlayPause)
                        .testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = playIcon,
                        contentDescription = playContentDesc,
                        tint = accentColor,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0B0B0E))
                        .border(1.5.dp, Color(0xFF282A34), CircleShape)
                        .padding(3.dp)
                        .border(0.8.dp, accentColor.copy(alpha = 0.55f), CircleShape)
                        .clickable(onClick = onNext)
                        .testTag("next_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next Video",
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        PlayerControlsTheme.DYNAMIC_ACCENT_GLOW -> {
            // Center Play/Pause button adopts active Curated Accent Color with soft radial outer glow
            val onAccentIconColor = if (
                (0.299f * accentColor.red + 0.587f * accentColor.green + 0.114f * accentColor.blue) > 0.58f
            ) OledBlack else Color.White

            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.18f))
                        .border(1.1.dp, accentColor.copy(alpha = 0.65f), CircleShape)
                        .clickable(onClick = onPrevious)
                        .testTag("previous_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Previous Video",
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .shadow(
                            elevation = 18.dp,
                            shape = CircleShape,
                            ambientColor = accentColor,
                            spotColor = accentColor
                        )
                        .size(centerSize)
                        .clip(CircleShape)
                        .background(accentColor)
                        .border(1.4.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                        .clickable(onClick = onPlayPause)
                        .testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = playIcon,
                        contentDescription = playContentDesc,
                        tint = onAccentIconColor,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.18f))
                        .border(1.1.dp, accentColor.copy(alpha = 0.65f), CircleShape)
                        .clickable(onClick = onNext)
                        .testTag("next_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next Video",
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
    }
}

// ============================================================================
// SECTION 4: ZERO-JITTER SINGLE-AXIS CANVAS TIMELINE SCRUBBER (7 STYLES)
// ============================================================================

@Composable
private fun OnyxCapsuleTimelineScrubber(
    currentPositionMs: Long,
    durationMs: Long,
    sliderTheme: PlayerSliderTheme = PlayerSliderTheme.DEFAULT,
    isPlaying: Boolean = false,
    playedTrackColor: Color,
    accentColor: Color = Color.White,
    onScrubStart: (Long) -> Unit = {},
    onScrubMove: (Long, Boolean) -> Unit = { _, _ -> },
    onScrubEnd: (Long) -> Unit = {},
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeDur = durationMs.coerceAtLeast(1L)
    var isDragging by remember { mutableStateOf(false) }
    var scrubPositionFloat by remember { mutableFloatStateOf(0f) }
    var lastPreviewSeekRealtimeMs by remember { mutableLongStateOf(0L) }

    val liveFraction = (currentPositionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
    val dragFraction = (scrubPositionFloat / safeDur.toFloat()).coerceIn(0f, 1f)
    val displayFraction = if (isDragging) dragFraction else liveFraction

    // Smooth wave phase driven by withInfiniteAnimationFrameMillis ONLY when isPlaying && !isDragging
    var wavePhase by remember { mutableFloatStateOf(0f) }
    val animateWave = isPlaying && !isDragging &&
        (sliderTheme == PlayerSliderTheme.WAVY || sliderTheme == PlayerSliderTheme.SQUIGGLY)

    LaunchedEffect(animateWave) {
        if (animateWave) {
            var prevMillis = -1L
            while (true) {
                withInfiniteAnimationFrameMillis { frameMillis ->
                    if (prevMillis >= 0L) {
                        val dtSec = (frameMillis - prevMillis).coerceIn(0L, 64L) / 1000f
                        wavePhase = (wavePhase + dtSec * 4.2f) % (2f * PI.toFloat())
                    }
                    prevMillis = frameMillis
                }
            }
        }
    }

    val slimThicknessDp by animateFloatAsState(
        targetValue = if (isDragging) 10f else 7f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
        label = "slimThickness"
    )

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .pointerInput(safeDur) {
                detectTapGestures { offset ->
                    val widthPx = size.width.toFloat().coerceAtLeast(1f)
                    val tapFrac = (offset.x / widthPx).coerceIn(0f, 1f)
                    val targetMs = (tapFrac * safeDur.toFloat()).toLong().coerceIn(0L, safeDur)
                    onSeekTo(targetMs)
                }
            }
            .pointerInput(safeDur) {
                detectHorizontalDragGestures(
                    onDragStart = { startOffset ->
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        val startFrac = (startOffset.x / widthPx).coerceIn(0f, 1f)
                        scrubPositionFloat = (startFrac * safeDur.toFloat()).coerceIn(0f, safeDur.toFloat())
                        val startTargetMs = scrubPositionFloat.toLong().coerceIn(0L, safeDur)
                        isDragging = true
                        onScrubStart(startTargetMs)
                        onScrubMove(startTargetMs, false)
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        val msPerPixel = safeDur.toFloat() / widthPx
                        scrubPositionFloat = (scrubPositionFloat + dragAmount * msPerPixel).coerceIn(0f, safeDur.toFloat())
                        val targetMs = scrubPositionFloat.toLong().coerceIn(0L, safeDur)
                        onScrubMove(targetMs, false)
                    },
                    onDragEnd = {
                        val finalMs = scrubPositionFloat.toLong().coerceIn(0L, safeDur)
                        isDragging = false
                        onScrubEnd(finalMs)
                    },
                    onDragCancel = {
                        val finalMs = scrubPositionFloat.toLong().coerceIn(0L, safeDur)
                        isDragging = false
                        onScrubEnd(finalMs)
                    }
                )
            }
            .testTag("custom_capsule_scrubber")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .testTag("scrubber_vertical_pill_thumb")
        ) {
            val centerY = size.height / 2f
            val totalW = size.width.coerceAtLeast(1f)
            val thumbX = (totalW * displayFraction).coerceIn(0f, totalW)
            val unplayedColor = Color.White.copy(alpha = 0.24f)

            when (sliderTheme) {
                PlayerSliderTheme.DEFAULT -> {
                    val trackH = 6.dp.toPx()
                    drawRoundRect(
                        color = unplayedColor,
                        topLeft = Offset(0f, centerY - trackH / 2f),
                        size = Size(totalW, trackH),
                        cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                    )
                    if (thumbX > 0f) {
                        drawRoundRect(
                            color = playedTrackColor,
                            topLeft = Offset(0f, centerY - trackH / 2f),
                            size = Size(thumbX, trackH),
                            cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                        )
                    }
                    // Tiny end-dot on unplayed side
                    if (thumbX < totalW - 6.dp.toPx()) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.55f),
                            radius = 1.8.dp.toPx(),
                            center = Offset(totalW - 3.dp.toPx(), centerY)
                        )
                    }
                    // Crisp 4dp x 18dp vertical rounded pill thumb strictly centered at (thumbX, centerY)
                    val tw = 4.dp.toPx()
                    val th = 18.dp.toPx()
                    val clampedThumbX = thumbX.coerceIn(tw / 2f, totalW - tw / 2f)
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(clampedThumbX - tw / 2f, centerY - th / 2f),
                        size = Size(tw, th),
                        cornerRadius = CornerRadius(tw / 2f, tw / 2f)
                    )
                }

                PlayerSliderTheme.WAVY -> {
                    val amp = 3.5.dp.toPx()
                    val waveLen = 28.dp.toPx().coerceAtLeast(4f)
                    val strokeW = 3.dp.toPx()

                    // Unplayed straight line with end-dot
                    if (thumbX < totalW) {
                        drawLine(
                            color = unplayedColor,
                            start = Offset(thumbX, centerY),
                            end = Offset(totalW, centerY),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.55f),
                            radius = 2.dp.toPx(),
                            center = Offset(totalW - 2.dp.toPx(), centerY)
                        )
                    }

                    // Played wave clipped cleanly between 0f and thumbX
                    if (thumbX > 1f) {
                        clipRect(left = 0f, top = 0f, right = thumbX, bottom = size.height) {
                            val wavePath = Path().apply {
                                val startY = centerY + amp * sin(wavePhase)
                                moveTo(0f, startY)
                                var x = 2f
                                while (x <= thumbX + 2f) {
                                    val y = centerY + amp * sin((2f * PI.toFloat() * x) / waveLen + wavePhase)
                                    lineTo(x, y)
                                    x += 2f
                                }
                            }
                            drawPath(
                                path = wavePath,
                                color = playedTrackColor,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }
                    }

                    // 13dp solid circular thumb centered at (thumbX, centerY)
                    val radiusPx = 6.5.dp.toPx()
                    val clampedX = thumbX.coerceIn(radiusPx, totalW - radiusPx)
                    drawCircle(
                        color = Color.White,
                        radius = radiusPx,
                        center = Offset(clampedX, centerY)
                    )
                }

                PlayerSliderTheme.SLIM -> {
                    // Clean thumb-less 7dp continuous rounded capsule bar (expanding to 10dp while scrubbing)
                    val barH = slimThicknessDp.dp.toPx()
                    drawRoundRect(
                        color = unplayedColor,
                        topLeft = Offset(0f, centerY - barH / 2f),
                        size = Size(totalW, barH),
                        cornerRadius = CornerRadius(barH / 2f, barH / 2f)
                    )
                    if (thumbX > 0f) {
                        drawRoundRect(
                            color = playedTrackColor,
                            topLeft = Offset(0f, centerY - barH / 2f),
                            size = Size(thumbX.coerceAtLeast(barH), barH),
                            cornerRadius = CornerRadius(barH / 2f, barH / 2f)
                        )
                    }
                }

                PlayerSliderTheme.SQUIGGLY -> {
                    val amp = 4.dp.toPx()
                    val waveLen = 16.dp.toPx().coerceAtLeast(4f)
                    val strokeW = 3.dp.toPx()

                    if (thumbX < totalW) {
                        drawLine(
                            color = unplayedColor,
                            start = Offset(thumbX, centerY),
                            end = Offset(totalW, centerY),
                            strokeWidth = 2.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    if (thumbX > 1f) {
                        clipRect(left = 0f, top = 0f, right = thumbX, bottom = size.height) {
                            val squigglePath = Path().apply {
                                val startY = centerY + amp * sin(wavePhase)
                                moveTo(0f, startY)
                                var x = 1.5f
                                while (x <= thumbX + 1.5f) {
                                    val y = centerY + amp * sin((2f * PI.toFloat() * x) / waveLen + wavePhase)
                                    lineTo(x, y)
                                    x += 1.5f
                                }
                            }
                            drawPath(
                                path = squigglePath,
                                color = playedTrackColor,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }
                    }

                    // Crisp 3.5dp x 18dp vertical bar thumb centered at (thumbX, centerY)
                    val tw = 3.5.dp.toPx()
                    val th = 18.dp.toPx()
                    val clampedX = thumbX.coerceIn(tw / 2f, totalW - tw / 2f)
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(clampedX - tw / 2f, centerY - th / 2f),
                        size = Size(tw, th),
                        cornerRadius = CornerRadius(tw / 2f, tw / 2f)
                    )
                }

                PlayerSliderTheme.PRECISION_RING -> {
                    val trackH = 4.dp.toPx()
                    val ringRadius = 7.dp.toPx() // 14dp diameter
                    val clampedX = thumbX.coerceIn(ringRadius, totalW - ringRadius)

                    // Played line stops cleanly at left outer edge of ring
                    val playedEnd = (clampedX - ringRadius).coerceAtLeast(0f)
                    if (playedEnd > 0f) {
                        drawLine(
                            color = playedTrackColor,
                            start = Offset(0f, centerY),
                            end = Offset(playedEnd, centerY),
                            strokeWidth = trackH,
                            cap = StrokeCap.Round
                        )
                    }

                    // Unplayed line starts cleanly at right outer edge of ring
                    val unplayedStart = (clampedX + ringRadius).coerceAtMost(totalW)
                    if (unplayedStart < totalW) {
                        drawLine(
                            color = unplayedColor,
                            start = Offset(unplayedStart, centerY),
                            end = Offset(totalW, centerY),
                            strokeWidth = trackH,
                            cap = StrokeCap.Round
                        )
                    }

                    // Hollow circular target-ring thumb (14dp diameter, 3dp stroke width, dark inner core)
                    drawCircle(
                        color = Color(0xFF0A0A0E),
                        radius = ringRadius,
                        center = Offset(clampedX, centerY)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = ringRadius,
                        center = Offset(clampedX, centerY),
                        style = Stroke(width = 3.dp.toPx())
                    )
                }

                PlayerSliderTheme.SEGMENTED -> {
                    // 5dp track divided into subtle equal micro-segments (2dp gaps every 24dp)
                    val trackH = 5.dp.toPx()
                    val segLen = 24.dp.toPx()
                    val gapLen = 2.dp.toPx()
                    var x = 0f
                    while (x < totalW) {
                        val segEnd = (x + segLen).coerceAtMost(totalW)
                        if (segEnd <= thumbX) {
                            drawLine(
                                color = playedTrackColor,
                                start = Offset(x, centerY),
                                end = Offset(segEnd, centerY),
                                strokeWidth = trackH,
                                cap = StrokeCap.Butt
                            )
                        } else if (x >= thumbX) {
                            drawLine(
                                color = unplayedColor,
                                start = Offset(x, centerY),
                                end = Offset(segEnd, centerY),
                                strokeWidth = trackH,
                                cap = StrokeCap.Butt
                            )
                        } else {
                            drawLine(
                                color = playedTrackColor,
                                start = Offset(x, centerY),
                                end = Offset(thumbX, centerY),
                                strokeWidth = trackH,
                                cap = StrokeCap.Butt
                            )
                            drawLine(
                                color = unplayedColor,
                                start = Offset(thumbX, centerY),
                                end = Offset(segEnd, centerY),
                                strokeWidth = trackH,
                                cap = StrokeCap.Butt
                            )
                        }
                        x += segLen + gapLen
                    }

                    // 12dp rounded-diamond/squircle thumb centered at (thumbX, centerY)
                    val sq = 12.dp.toPx()
                    val clampedX = thumbX.coerceIn(sq / 2f, totalW - sq / 2f)
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(clampedX - sq / 2f, centerY - sq / 2f),
                        size = Size(sq, sq),
                        cornerRadius = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx())
                    )
                }

                PlayerSliderTheme.LASER_FILAMENT -> {
                    // Ultra-thin 2.5dp high-contrast filament line with soft accent halo glow along played path + 16dp x 6dp glider thumb
                    val filamentH = 2.5.dp.toPx()
                    drawLine(
                        color = unplayedColor,
                        start = Offset(thumbX, centerY),
                        end = Offset(totalW, centerY),
                        strokeWidth = filamentH,
                        cap = StrokeCap.Round
                    )
                    if (thumbX > 0f) {
                        // Soft accent halo glow along played path
                        drawLine(
                            color = accentColor.copy(alpha = 0.34f),
                            start = Offset(0f, centerY),
                            end = Offset(thumbX, centerY),
                            strokeWidth = 9.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = playedTrackColor,
                            start = Offset(0f, centerY),
                            end = Offset(thumbX, centerY),
                            strokeWidth = filamentH,
                            cap = StrokeCap.Round
                        )
                    }
                    // 16dp x 6dp horizontal capsule glider thumb centered at (thumbX, centerY)
                    val gw = 16.dp.toPx()
                    val gh = 6.dp.toPx()
                    val clampedX = thumbX.coerceIn(gw / 2f, totalW - gw / 2f)
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.45f),
                        topLeft = Offset(clampedX - (gw + 4.dp.toPx()) / 2f, centerY - (gh + 4.dp.toPx()) / 2f),
                        size = Size(gw + 4.dp.toPx(), gh + 4.dp.toPx()),
                        cornerRadius = CornerRadius((gh + 4.dp.toPx()) / 2f)
                    )
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(clampedX - gw / 2f, centerY - gh / 2f),
                        size = Size(gw, gh),
                        cornerRadius = CornerRadius(gh / 2f, gh / 2f)
                    )
                }
            }
        }
    }
}

// ============================================================================
// SECTION 1 & 3: RIGHT-ANCHORED CONTINUOUS RIBBON TOOL ITEM (CONSTANT 48DP WIDTH, 7 STYLES)
// ============================================================================

@Composable
private fun ContinuousRibbonToolItem(
    item: QuickActionItem,
    isActive: Boolean,
    expandProgress: Float,
    isSecondaryItem: Boolean = false,
    isAccentHighlighted: Boolean = false,
    controlsTheme: PlayerControlsTheme = PlayerControlsTheme.DEFAULT_ONYX_CLASSIC,
    userAccentColor: Color = Color.White,
    playbackSpeed: Float,
    activeDecoderBadge: String,
    loopMode: LoopMode,
    isMuted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = if (controlsTheme == PlayerControlsTheme.DYNAMIC_ACCENT_GLOW) {
        userAccentColor
    } else {
        LocalOnyxThemeState.current.accentColor
    }
    val isLit = isActive || isAccentHighlighted

    val buttonShape = when (controlsTheme) {
        PlayerControlsTheme.FROSTED_SQUIRCLE -> RoundedCornerShape(14.dp)
        PlayerControlsTheme.SEGMENTED_PILL -> RoundedCornerShape(17.dp)
        else -> CircleShape
    }
    val btnWidth = if (controlsTheme == PlayerControlsTheme.SEGMENTED_PILL) 44.dp else 40.dp
    val btnHeight = if (controlsTheme == PlayerControlsTheme.SEGMENTED_PILL) 34.dp else 40.dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(48.dp)
            .graphicsLayer {
                if (isSecondaryItem) {
                    translationX = -(1f - expandProgress.coerceIn(0f, 1f)) * 10f
                    alpha = (0.35f + 0.65f * expandProgress.coerceIn(0f, 1f)).coerceIn(0f, 1f)
                }
            }
            .clickable(onClick = onClick)
            .testTag("ribbon_item_${item.id}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(btnWidth)
                .height(btnHeight)
                .then(
                    if (controlsTheme == PlayerControlsTheme.DYNAMIC_ACCENT_GLOW && isLit) {
                        Modifier.shadow(
                            elevation = 10.dp,
                            shape = buttonShape,
                            ambientColor = userAccentColor,
                            spotColor = userAccentColor
                        )
                    } else if (controlsTheme == PlayerControlsTheme.CINEMA_DOCK && isLit) {
                        Modifier.border(2.2.dp, userAccentColor.copy(alpha = 0.45f), buttonShape)
                    } else {
                        Modifier
                    }
                )
                .clip(buttonShape)
                .background(
                    when (controlsTheme) {
                        PlayerControlsTheme.MINIMAL_WIREFRAME -> Color.Transparent
                        PlayerControlsTheme.TACTILE_MATTE -> Color(0xFF0B0B0E)
                        PlayerControlsTheme.DYNAMIC_ACCENT_GLOW -> {
                            if (isLit) userAccentColor.copy(alpha = 0.30f) else Color(0xCC16161B)
                        }
                        else -> {
                            when {
                                isAccentHighlighted -> accentColor.copy(alpha = 0.28f)
                                isActive -> Color(0xE62E2E38)
                                else -> Color(0xCC16161B)
                            }
                        }
                    }
                )
                .border(
                    width = when (controlsTheme) {
                        PlayerControlsTheme.MINIMAL_WIREFRAME -> 1.3.dp
                        PlayerControlsTheme.TACTILE_MATTE -> 1.4.dp
                        else -> if (isLit) 1.2.dp else 0.7.dp
                    },
                    color = when (controlsTheme) {
                        PlayerControlsTheme.MINIMAL_WIREFRAME -> {
                            if (isLit) userAccentColor else Color.White.copy(alpha = 0.55f)
                        }
                        PlayerControlsTheme.TACTILE_MATTE -> {
                            if (isLit) userAccentColor else Color(0xFF282A34)
                        }
                        PlayerControlsTheme.DYNAMIC_ACCENT_GLOW -> {
                            if (isLit) userAccentColor else userAccentColor.copy(alpha = 0.35f)
                        }
                        else -> {
                            when {
                                isAccentHighlighted -> accentColor
                                isActive -> Color.White.copy(alpha = 0.65f)
                                else -> Color.White.copy(alpha = 0.16f)
                            }
                        }
                    },
                    shape = buttonShape
                )
        ) {
            when (item) {
                QuickActionItem.SPEED -> {
                    Text(
                        text = formatSpeedLabel(playbackSpeed),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (controlsTheme == PlayerControlsTheme.DYNAMIC_ACCENT_GLOW && isLit) {
                            userAccentColor
                        } else {
                            Color.White
                        }
                    )
                }
                QuickActionItem.DECODER_BADGE -> {
                    Text(
                        text = activeDecoderBadge,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = Color.White
                    )
                }
                else -> {
                    Icon(
                        imageVector = iconForQuickAction(item, loopMode, isMuted),
                        contentDescription = item.label,
                        tint = when {
                            controlsTheme == PlayerControlsTheme.DYNAMIC_ACCENT_GLOW && isLit -> userAccentColor
                            isAccentHighlighted -> accentColor
                            isActive -> Color.White
                            else -> Color(0xFFE2E2EA)
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .height(17.dp)
                .graphicsLayer {
                    alpha = expandProgress.coerceIn(0f, 1f)
                }
        ) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = shortRibbonLabel(item),
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 10.sp,
                color = when {
                    controlsTheme == PlayerControlsTheme.DYNAMIC_ACCENT_GLOW && isLit -> userAccentColor
                    isAccentHighlighted -> accentColor
                    isActive -> Color.White
                    else -> Color(0xFFD0D0DC)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun shortRibbonLabel(item: QuickActionItem): String {
    return when (item) {
        QuickActionItem.SPEED -> "Speed"
        QuickActionItem.SCREENSHOT -> "Shot"
        QuickActionItem.BACKGROUND_PLAY -> "BG Play"
        QuickActionItem.SCREEN_ROTATION -> "Rotate"
        QuickActionItem.LOOP -> "Loop"
        QuickActionItem.NIGHT_MODE -> "Night"
        QuickActionItem.CUSTOMISE_ITEMS -> "Customize"
        QuickActionItem.SHUFFLE -> "Shuffle"
        QuickActionItem.MUTE -> "Mute"
        QuickActionItem.SLEEP_TIMER -> "Timer"
        QuickActionItem.AB_REPEAT -> "A-B"
        QuickActionItem.EQUALIZER -> "Equalizer"
        QuickActionItem.AUDIO_TRACK -> "Audio"
        QuickActionItem.SUBTITLES -> "Subtitle"
        QuickActionItem.DECODER_BADGE -> "HW+"
        QuickActionItem.SCREEN_LOCK -> "Lock"
        QuickActionItem.ASPECT_RATIO -> "Zoom"
        QuickActionItem.PIP_MODE -> "PiP"
        QuickActionItem.PLAYLISTS -> "Playlist"
    }
}

// ============================================================================
// SECTION 5.3: EMERALD GREEN DASHED OUTLINES (#22C55E) ON REPLACEABLE HUD SLOTS
// ============================================================================

private fun Modifier.dashedHudSlotOutline(
    enabled: Boolean = true,
    isHighlighted: Boolean = false
): Modifier {
    if (!enabled) return this
    return this.drawBehind {
        // Crisp Emerald Green (#22C55E) default dashed border; brightens to #4ADE80 when hovered/highlighted
        val strokeColor = if (isHighlighted) Color(0xFF4ADE80) else Color(0xFF22C55E)
        val strokeWidthPx = if (isHighlighted) 1.8.dp.toPx() else 1.2.dp.toPx()
        drawRoundRect(
            color = strokeColor,
            style = Stroke(
                width = strokeWidthPx,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            ),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
        )
    }
}

@Composable
private fun CustomizableHudSlotView(
    slotPosition: HudSlotPosition,
    assignedItem: QuickActionItem?,
    isCustomizeMode: Boolean,
    isSelectedTargetSlot: Boolean,
    isHoveredByDrag: Boolean = false,
    activeDecoderBadge: String,
    playbackSpeed: Float,
    loopMode: LoopMode,
    isMuted: Boolean,
    isHighlighted: Boolean,
    buttonSize: androidx.compose.ui.unit.Dp,
    iconSize: androidx.compose.ui.unit.Dp,
    onBoundsChanged: (Rect) -> Unit = {},
    onExecuteItem: (QuickActionItem) -> Unit,
    onRemoveToRibbon: () -> Unit,
    onSelectEmptySlot: () -> Unit,
    onDragStartInRoot: (QuickActionItem, Offset) -> Unit = { _, _ -> },
    onDragMoveInRoot: (Offset) -> Unit = {},
    onDropAtRootPosition: (Offset) -> Unit = {}
) {
    val testTagName = when (assignedItem) {
        QuickActionItem.AUDIO_TRACK -> "audio_tracks_button"
        QuickActionItem.SUBTITLES -> "subtitle_tracks_button"
        QuickActionItem.DECODER_BADGE -> "decoder_badge_button"
        QuickActionItem.SCREEN_LOCK -> "lock_screen_button"
        QuickActionItem.ASPECT_RATIO -> "aspect_ratio_button"
        QuickActionItem.PIP_MODE -> "pip_button"
        QuickActionItem.PLAYLISTS -> "playlists_hud_button"
        null -> "empty_hud_slot_${slotPosition.name.lowercase()}"
        else -> "hud_slot_${assignedItem.id}"
    }

    var slotBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    var dragOffset by remember(slotPosition, assignedItem, isCustomizeMode) { mutableStateOf(Offset.Zero) }
    var isDraggingSlot by remember(slotPosition, assignedItem, isCustomizeMode) { mutableStateOf(false) }

    val targetScale by animateFloatAsState(
        targetValue = when {
            isHoveredByDrag -> 1.15f
            isDraggingSlot -> 1.15f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "hudSlotScale"
    )
    val isSlotEmphasized = isSelectedTargetSlot || isHoveredByDrag

    if (assignedItem == null) {
        if (isCustomizeMode) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .size(buttonSize)
                    .onGloballyPositioned { coords ->
                        val rect = coords.boundsInRoot()
                        slotBoundsInRoot = rect
                        onBoundsChanged(rect)
                    }
                    .graphicsLayer {
                        scaleX = targetScale
                        scaleY = targetScale
                    }
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isSlotEmphasized) Color(0x334ADE80)
                        else Color(0x88141418)
                    )
                    .dashedHudSlotOutline(enabled = true, isHighlighted = isSlotEmphasized)
                    .clickable(onClick = onSelectEmptySlot)
                    .testTag(testTagName)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Empty HUD Slot",
                    tint = if (isSlotEmphasized) Color(0xFF4ADE80) else Color(0xFF22C55E),
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            Spacer(modifier = Modifier.size(buttonSize))
        }
        return
    }

    val haptics = LocalHapticFeedback.current

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .zIndex(if (isDraggingSlot) 30f else 0f)
            .onGloballyPositioned { coords ->
                val rect = coords.boundsInRoot()
                slotBoundsInRoot = rect
                onBoundsChanged(rect)
            }
            .graphicsLayer {
                scaleX = targetScale
                scaleY = targetScale
                alpha = if (isDraggingSlot) 0.45f else 1f
            }
            .dashedHudSlotOutline(enabled = isCustomizeMode, isHighlighted = isSlotEmphasized)
            .then(
                if (isCustomizeMode) {
                    Modifier.pointerInput(slotPosition, assignedItem) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startPos = down.position
                            val touchSlopPx = viewConfiguration.touchSlop.coerceAtLeast(14f)
                            var movedBeforeHold = false
                            val releasedEarly = withTimeoutOrNull(500L) {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) {
                                        return@withTimeoutOrNull true
                                    }
                                    if ((change.position - startPos).getDistance() > touchSlopPx) {
                                        movedBeforeHold = true
                                        return@withTimeoutOrNull true
                                    }
                                }
                            }
                            if (releasedEarly == null && !movedBeforeHold) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                isDraggingSlot = true
                                dragOffset = Offset.Zero
                                val initialRootCenter = slotBoundsInRoot?.center ?: Offset.Zero
                                onDragStartInRoot(assignedItem, initialRootCenter)
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            change.consume()
                                            break
                                        }
                                        val dragDelta = change.positionChange()
                                        if (dragDelta != Offset.Zero) {
                                            change.consume()
                                            dragOffset += dragDelta
                                            val baseRect = slotBoundsInRoot
                                            if (baseRect != null) {
                                                onDragMoveInRoot(baseRect.center + dragOffset)
                                            }
                                        }
                                    }
                                    val baseRect = slotBoundsInRoot
                                    if (baseRect != null) {
                                        val dropCenter = baseRect.center + dragOffset
                                        onDropAtRootPosition(dropCenter)
                                    }
                                } finally {
                                    isDraggingSlot = false
                                    dragOffset = Offset.Zero
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
    ) {
        if (assignedItem == QuickActionItem.DECODER_BADGE) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(buttonSize)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        if (isCustomizeMode) onRemoveToRibbon() else onExecuteItem(assignedItem)
                    }
                    .testTag(testTagName)
            ) {
                Text(
                    text = activeDecoderBadge,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color.White
                )
            }
        } else if (assignedItem == QuickActionItem.SPEED) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(buttonSize)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        if (isCustomizeMode) onRemoveToRibbon() else onExecuteItem(assignedItem)
                    }
                    .testTag(testTagName)
            ) {
                Text(
                    text = formatSpeedLabel(playbackSpeed),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = TextPrimary
                )
            }
        } else {
            IconButton(
                onClick = {
                    if (isCustomizeMode) onRemoveToRibbon() else onExecuteItem(assignedItem)
                },
                modifier = Modifier
                    .size(buttonSize)
                    .testTag(testTagName)
            ) {
                Icon(
                    imageVector = iconForQuickAction(assignedItem, loopMode, isMuted),
                    contentDescription = assignedItem.label,
                    tint = if (isHighlighted) Color.White else Color(0xFFE0E0E6),
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}

// ============================================================================
// SECTION 5 / SPEC 7: CENTERED "CUSTOMIZE HUD" MODAL WINDOW
// - Displays ribbon tools in the exact left-to-right sequence they appear in the Quick Ribbon
// - Long-press (500ms / 0.5s) & drag left/right inside the 2-row horizontal grid reorders Quick Ribbon order
// - Unified parent-level pointer tracking so reordering or moving across columns NEVER cancels or freezes the drag
// - Drag out of the modal onto green-dashed main HUD slots assigns to that HUD slot
// ============================================================================

private fun normalizeRibbonOrder(
    rawOrder: List<QuickActionItem>,
    hudSlots: Map<HudSlotPosition, QuickActionItem?>
): List<QuickActionItem> {
    val activeHudSet = hudSlots.values.filterNotNull().toSet()
    val cleaned = rawOrder
        .filter { it != QuickActionItem.DECODER_BADGE && it !in activeHudSet }
        .distinct()
        .toMutableList()
    QuickActionItem.entries.forEach { tool ->
        if (tool != QuickActionItem.DECODER_BADGE && tool !in activeHudSet && tool !in cleaned) {
            cleaned.add(tool)
        }
    }
    return cleaned
}

@Composable
private fun SwipeToDismissRightDrawerContainer(
    activeDrawer: ActiveRightDrawer,
    menuDismissSensitivity: Float,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val sensitivityState by rememberUpdatedState(menuDismissSensitivity.coerceIn(0.5f, 2.0f))
    val onDismissState by rememberUpdatedState(onDismiss)

    var menuWidthPx by remember { mutableFloatStateOf(0f) }
    var isDraggingDismiss by remember { mutableStateOf(false) }
    var isCommittingDismiss by remember { mutableStateOf(false) }
    var liveDragOffsetPx by remember { mutableFloatStateOf(0f) }
    val settledOffsetPx = remember { Animatable(0f) }
    val commitAlpha = remember { Animatable(1f) }

    LaunchedEffect(activeDrawer) {
        isDraggingDismiss = false
        isCommittingDismiss = false
        liveDragOffsetPx = 0f
        settledOffsetPx.snapTo(0f)
        commitAlpha.snapTo(1f)
    }

    Box(
        modifier = Modifier
            .onSizeChanged { size ->
                menuWidthPx = size.width.toFloat().coerceAtLeast(1f)
            }
            .pointerInput(activeDrawer) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val touchSlop = viewConfiguration.touchSlop
                    var lastPos = down.position
                    var totalDx = 0f
                    var totalDy = 0f
                    var abortedByChildOrVertical = false
                    var isLockedHorizontalDismiss = false
                    var lockStartDx = 0f
                    val velocityTracker = VelocityTracker()

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            if (isLockedHorizontalDismiss) {
                                change?.consume()
                            }
                            break
                        }

                        // Rule A: Child Slider/Switch protection — if a child already consumed this move, abort completely
                        if (!isLockedHorizontalDismiss && change.isConsumed) {
                            abortedByChildOrVertical = true
                            continue
                        }
                        if (abortedByChildOrVertical) {
                            continue
                        }

                        val delta = change.position - lastPos
                        lastPos = change.position
                        totalDx += delta.x
                        totalDy += delta.y

                        if (!isLockedHorizontalDismiss) {
                            // Rule B: Strict directional axis lock (vertical scroll protection & left-swipe rejection)
                            if (kotlin.math.abs(totalDy) > touchSlop &&
                                kotlin.math.abs(totalDy) >= totalDx * 0.75f
                            ) {
                                abortedByChildOrVertical = true
                                continue
                            }
                            if (totalDx < -touchSlop) {
                                abortedByChildOrVertical = true
                                continue
                            }
                            // Only enter horizontal dismiss on clearly intentional left-to-right swipe
                            if (totalDx > touchSlop * 1.4f &&
                                totalDx > kotlin.math.abs(totalDy) * 1.7f
                            ) {
                                isLockedHorizontalDismiss = true
                                lockStartDx = totalDx
                                isDraggingDismiss = true
                                isCommittingDismiss = false
                                liveDragOffsetPx = 0f
                                velocityTracker.resetTracking()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                change.consume()
                            }
                        } else {
                            // Rule C: Smooth 144Hz interactive follow
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            liveDragOffsetPx = (totalDx - lockStartDx).coerceAtLeast(0f)
                        }
                    }

                    if (isLockedHorizontalDismiss) {
                        val finalOffset = liveDragOffsetPx
                        val velocityX = velocityTracker.calculateVelocity().x
                        val sens = sensitivityState
                        val dismissDistanceThresholdPx = with(density) {
                            (115f / sens).coerceIn(58f, 200f).dp.toPx()
                        }
                        val flickVelocityThresholdPxPerSec = with(density) {
                            (950f / sens).coerceIn(520f, 1550f).dp.toPx()
                        }
                        val minFlickTravelPx = with(density) { 42.dp.toPx() }
                        val shouldDismiss = finalOffset >= dismissDistanceThresholdPx ||
                            (velocityX >= flickVelocityThresholdPxPerSec && finalOffset >= minFlickTravelPx)
                        val targetW = menuWidthPx.coerceAtLeast(size.width.toFloat().coerceAtLeast(1f))

                        scope.launch {
                            settledOffsetPx.snapTo(finalOffset)
                            val startAlpha = (1f - (finalOffset / (targetW * 1.15f))).coerceIn(0.25f, 1f)
                            commitAlpha.snapTo(startAlpha)
                            isDraggingDismiss = false

                            if (shouldDismiss) {
                                isCommittingDismiss = true
                                val slideJob = launch {
                                    settledOffsetPx.animateTo(
                                        targetValue = targetW,
                                        animationSpec = tween(durationMillis = 140)
                                    )
                                }
                                commitAlpha.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(durationMillis = 140)
                                )
                                slideJob.join()
                                onDismissState()
                            } else {
                                isCommittingDismiss = false
                                commitAlpha.snapTo(1f)
                                settledOffsetPx.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 520f)
                                )
                            }
                        }
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                val safeW = menuWidthPx.coerceAtLeast(size.width.coerceAtLeast(1f))
                val offsetX = if (isDraggingDismiss) liveDragOffsetPx else settledOffsetPx.value
                translationX = offsetX.coerceAtLeast(0f)
                alpha = when {
                    isCommittingDismiss -> commitAlpha.value.coerceIn(0f, 1f)
                    offsetX <= 0.5f -> 1f
                    else -> (1f - (offsetX / (safeW * 1.15f))).coerceIn(0.25f, 1f)
                }
            }
        ) {
            content()
        }
    }
}

private val CustomizeModalCardShape = RoundedCornerShape(18.dp)
private val CustomizeModalButtonShape = RoundedCornerShape(10.dp)
private val CustomizeModalCardBg = Color(0xF5202026)
private val CustomizeModalCardBorder = Color(0xFF34343E)
private val CustomizeCellPlacedBg = Color(0xFF2E2E38)
private val CustomizeCellRibbonBg = Color(0xFF16161C)
private val CustomizeCellPlacedBorder = Color(0xE622C55E)
private val CustomizeCellRibbonBorder = Color(0x29FFFFFF)

@Composable
private fun CenteredCustomizeHudModalCard(
    draftSlots: Map<HudSlotPosition, QuickActionItem?>,
    draftRibbonOrder: List<QuickActionItem>,
    selectedEmptySlot: HudSlotPosition?,
    hudSlotBounds: Map<HudSlotPosition, Rect>,
    activeDecoderBadge: String,
    playbackSpeed: Float,
    loopMode: LoopMode,
    isMuted: Boolean,
    onReorderRibbon: (List<QuickActionItem>) -> Unit,
    onToggleItemOnHud: (QuickActionItem) -> Unit,
    onDragStartInRoot: (QuickActionItem, Offset) -> Unit,
    onDragMoveInRoot: (Offset) -> Unit,
    onDragEndInRoot: () -> Unit,
    onDropItemOnSlot: (QuickActionItem, HudSlotPosition) -> Unit,
    onCancel: () -> Unit,
    onApply: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val pagerScope = rememberCoroutineScope()

    val onScreenHudTools = remember(draftSlots) {
        HudSlotPosition.entries
            .mapNotNull { draftSlots[it] }
            .filter { it != QuickActionItem.DECODER_BADGE }
            .distinct()
    }
    val activeHudItems = remember(onScreenHudTools) { onScreenHudTools.toSet() }

    // Single ordered source of truth: active ribbonOrder (strictly excluding HUD icons) + green onScreenHudTools locked at end
    val ribbonOrder = remember(draftRibbonOrder, draftSlots) {
        normalizeRibbonOrder(draftRibbonOrder, draftSlots)
    }
    val modalItems = remember(ribbonOrder, onScreenHudTools) {
        ribbonOrder + onScreenHudTools
    }
    // Memoized 4x2 page-wise shelves (Page 1: 0..3 / 4..7, Page 2: 8..11 / 12..15, etc.)
    val pages = remember(ribbonOrder, onScreenHudTools) {
        (ribbonOrder + onScreenHudTools).chunked(8)
    }
    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { pages.size.coerceAtLeast(1) }
    )
    LaunchedEffect(pages.size) {
        val maxPage = (pages.size - 1).coerceAtLeast(0)
        if (pagerState.currentPage > maxPage) {
            pagerState.scrollToPage(maxPage)
        }
    }

    var modalBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    var modalGridRect by remember { mutableStateOf<Rect?>(null) }
    var activelyDraggedCellItem by remember { mutableStateOf<QuickActionItem?>(null) }

    val currentRibbonOrder by rememberUpdatedState(ribbonOrder)
    val currentModalItems by rememberUpdatedState(modalItems)
    val currentPages by rememberUpdatedState(pages)
    val hudSlotBoundsUpdated by rememberUpdatedState(hudSlotBounds)
    val selectedEmptySlotUpdated by rememberUpdatedState(selectedEmptySlot)
    val onReorderRibbonUpdated by rememberUpdatedState(onReorderRibbon)
    val onToggleItemOnHudUpdated by rememberUpdatedState(onToggleItemOnHud)
    val onDragStartInRootUpdated by rememberUpdatedState(onDragStartInRoot)
    val onDragMoveInRootUpdated by rememberUpdatedState(onDragMoveInRoot)
    val onDragEndInRootUpdated by rememberUpdatedState(onDragEndInRoot)
    val onDropItemOnSlotUpdated by rememberUpdatedState(onDropItemOnSlot)

    val staticInteractionSource = remember { MutableInteractionSource() }
    val canPageLeft = pagerState.currentPage > 0
    val canPageRight = pagerState.currentPage < (pages.size - 1).coerceAtLeast(0)

    fun computeTargetGlobalIndex(fingerX: Float, fingerY: Float, gridRect: Rect, currentPage: Int): Int {
        if (gridRect.width <= 0f || gridRect.height <= 0f) return -1
        val col = (((fingerX - gridRect.left) / gridRect.width) * 4f).toInt().coerceIn(0, 3)
        val row = (((fingerY - gridRect.top) / gridRect.height) * 2f).toInt().coerceIn(0, 1)
        return currentPage * 8 + (row * 4 + col)
    }

    Box(
        modifier = Modifier
            .width(344.dp)
            .onGloballyPositioned { coords ->
                modalBoundsInRoot = coords.boundsInRoot()
            }
            .clip(CustomizeModalCardShape)
            .background(CustomizeModalCardBg) // Static #202026 at 96% alpha (never glows or shifts on press)
            .border(1.dp, CustomizeModalCardBorder, CustomizeModalCardShape) // Static #34343E border
            .clickable(
                interactionSource = staticInteractionSource,
                indication = null,
                onClick = {} // Consume taps without any ripple, glow, or brightness shift
            )
            .padding(horizontal = 8.dp, vertical = 14.dp)
            .testTag("centered_customize_hud_modal")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            // Compact Header Instruction
            Text(
                text = "Tap or hold 0.5s & drag to reorder or add to HUD",
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 4x2 Page-Wise Shelf Row with `<` and `>` page navigation chevrons + 144Hz HorizontalPager
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                // Left page chevron (`<`)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(20.dp)
                        .fillMaxHeight()
                        .clickable(enabled = canPageLeft) {
                            pagerScope.launch {
                                pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                            }
                        }
                        .testTag("customize_hud_prev_page_chevron")
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronLeft,
                        contentDescription = "Previous page of icons",
                        tint = Color.White.copy(alpha = if (canPageLeft) 0.78f else 0.16f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Static outer bounding box for O(1) slot hit-testing (zero per-tile onGloballyPositioned)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .onGloballyPositioned { coords ->
                            modalGridRect = coords.boundsInRoot()
                        }
                        .pointerInput(Unit) {
                            val edgeZonePx = with(density) { 26.dp.toPx() }
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val startLocalPos = down.position
                                val baseGridRect = modalGridRect ?: return@awaitEachGesture
                                val startRootPos = Offset(
                                    x = baseGridRect.left + startLocalPos.x,
                                    y = baseGridRect.top + startLocalPos.y
                                )
                                val pressedGlobalIdx = computeTargetGlobalIndex(
                                    fingerX = startRootPos.x,
                                    fingerY = startRootPos.y,
                                    gridRect = baseGridRect,
                                    currentPage = pagerState.currentPage
                                )
                                val pressedItem = currentModalItems.getOrNull(pressedGlobalIdx)
                                    ?: return@awaitEachGesture

                                val touchSlopPx = viewConfiguration.touchSlop.coerceAtLeast(14f)
                                var movedBeforeHold = false

                                // 0.5-second (500ms) hold threshold: horizontal swipes before 500ms pass cleanly to HorizontalPager
                                val releasedBeforeHold = withTimeoutOrNull(500L) {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                        if (change == null || !change.pressed) {
                                            return@withTimeoutOrNull true
                                        }
                                        if ((change.position - startLocalPos).getDistance() > touchSlopPx) {
                                            movedBeforeHold = true
                                            return@withTimeoutOrNull true
                                        }
                                    }
                                }

                                if (releasedBeforeHold == true && !movedBeforeHold) {
                                    onToggleItemOnHudUpdated(pressedItem)
                                } else if (releasedBeforeHold == null && !movedBeforeHold) {
                                    // 500ms hold triggered drag -> freeze pager & own pointer until finger lifts
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    activelyDraggedCellItem = pressedItem
                                    var currentRootPos = startRootPos
                                    onDragStartInRootUpdated(pressedItem, currentRootPos)

                                    var edgeHoldDirection = 0
                                    var edgeAutoScrollJob: Job? = null

                                    try {
                                        while (true) {
                                            val event = awaitPointerEvent(PointerEventPass.Initial)
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) {
                                                change.consume()
                                                break
                                            }
                                            val delta = change.positionChange()
                                            change.consume()
                                            if (delta != Offset.Zero) {
                                                val latestGridRect = modalGridRect ?: baseGridRect
                                                currentRootPos = Offset(
                                                    x = latestGridRect.left + change.position.x,
                                                    y = latestGridRect.top + change.position.y
                                                )
                                                onDragMoveInRootUpdated(currentRootPos)

                                                // Cross-Page Drag Auto-Scroll (~350ms edge hold)
                                                val inVerticalBand = currentRootPos.y >= (latestGridRect.top - 24f) &&
                                                    currentRootPos.y <= (latestGridRect.bottom + 24f)
                                                val maxPage = (currentPages.size - 1).coerceAtLeast(0)
                                                val desiredDir = when {
                                                    inVerticalBand &&
                                                        currentRootPos.x <= latestGridRect.left + edgeZonePx &&
                                                        pagerState.currentPage > 0 -> -1
                                                    inVerticalBand &&
                                                        currentRootPos.x >= latestGridRect.right - edgeZonePx &&
                                                        pagerState.currentPage < maxPage -> 1
                                                    else -> 0
                                                }
                                                if (desiredDir != edgeHoldDirection) {
                                                    edgeAutoScrollJob?.cancel()
                                                    edgeAutoScrollJob = null
                                                    edgeHoldDirection = desiredDir
                                                    if (desiredDir != 0) {
                                                        edgeAutoScrollJob = pagerScope.launch {
                                                            while (true) {
                                                                delay(350L)
                                                                val lastPageIdx = (currentPages.size - 1).coerceAtLeast(0)
                                                                val nextPage = (pagerState.currentPage + desiredDir)
                                                                    .coerceIn(0, lastPageIdx)
                                                                if (nextPage == pagerState.currentPage) break
                                                                pagerState.animateScrollToPage(nextPage)
                                                                val liveRect = modalGridRect ?: baseGridRect
                                                                val afterPageTargetIdx = computeTargetGlobalIndex(
                                                                    fingerX = currentRootPos.x,
                                                                    fingerY = currentRootPos.y,
                                                                    gridRect = liveRect,
                                                                    currentPage = nextPage
                                                                )
                                                                val mutableRibbon = currentRibbonOrder.toMutableList()
                                                                val fromIdx = mutableRibbon.indexOf(pressedItem)
                                                                if (fromIdx in 0..mutableRibbon.lastIndex &&
                                                                    afterPageTargetIdx in 0..mutableRibbon.lastIndex &&
                                                                    fromIdx != afterPageTargetIdx
                                                                ) {
                                                                    mutableRibbon.removeAt(fromIdx)
                                                                    mutableRibbon.add(afterPageTargetIdx, pressedItem)
                                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    onReorderRibbonUpdated(mutableRibbon)
                                                                }
                                                                delay(180L)
                                                            }
                                                        }
                                                    }
                                                }

                                                // O(1) Global-Index Reordering inside modal grid
                                                // Strictly enforces permanent trailing green HUD lock (only 0..ribbonOrder.lastIndex reorderable)
                                                if (latestGridRect.contains(currentRootPos) && !pagerState.isScrollInProgress) {
                                                    val targetGlobalIdx = computeTargetGlobalIndex(
                                                        fingerX = currentRootPos.x,
                                                        fingerY = currentRootPos.y,
                                                        gridRect = latestGridRect,
                                                        currentPage = pagerState.currentPage
                                                    )
                                                    val mutableRibbon = currentRibbonOrder.toMutableList()
                                                    val fromIdx = mutableRibbon.indexOf(pressedItem)
                                                    if (fromIdx in 0..mutableRibbon.lastIndex &&
                                                        targetGlobalIdx in 0..mutableRibbon.lastIndex &&
                                                        fromIdx != targetGlobalIdx
                                                    ) {
                                                        mutableRibbon.removeAt(fromIdx)
                                                        mutableRibbon.add(targetGlobalIdx, pressedItem)
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        onReorderRibbonUpdated(mutableRibbon)
                                                    }
                                                }
                                            }
                                        }

                                        // Finger lifted -> evaluate HUD slot drop target
                                        edgeAutoScrollJob?.cancel()
                                        onDragEndInRootUpdated()
                                        val targetSlot = hudSlotBoundsUpdated.entries.firstOrNull { (_, rect) ->
                                            rect.inflate(28f).contains(currentRootPos)
                                        }?.key
                                        val droppedInsideModal = modalBoundsInRoot?.contains(currentRootPos) == true
                                        val emptySlot = selectedEmptySlotUpdated
                                        when {
                                            targetSlot != null -> {
                                                onDropItemOnSlotUpdated(pressedItem, targetSlot)
                                            }
                                            !droppedInsideModal && emptySlot != null -> {
                                                onDropItemOnSlotUpdated(pressedItem, emptySlot)
                                            }
                                        }
                                    } finally {
                                        edgeAutoScrollJob?.cancel()
                                        activelyDraggedCellItem = null
                                        onDragEndInRootUpdated()
                                    }
                                }
                            }
                        }
                ) {
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        key = { pageIdx -> pageIdx },
                        userScrollEnabled = activelyDraggedCellItem == null,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.Offscreen
                            }
                            .testTag("customize_hud_two_row_scroller")
                    ) { pageIdx ->
                        val pageItems = pages.getOrNull(pageIdx).orEmpty()
                        Column(
                            modifier = Modifier.fillMaxSize()
                        ) {
                            for (rowIdx in 0 until 2) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                ) {
                                    for (colIdx in 0 until 4) {
                                        val slotInPage = rowIdx * 4 + colIdx
                                        val item = pageItems.getOrNull(slotInPage)
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                        ) {
                                            if (item != null) {
                                                key(item) {
                                                    CustomizeHudGridCell(
                                                        item = item,
                                                        isPlacedOnHud = activeHudItems.contains(item),
                                                        isBeingDragged = activelyDraggedCellItem == item,
                                                        activeDecoderBadge = activeDecoderBadge,
                                                        playbackSpeed = playbackSpeed,
                                                        loopMode = loopMode,
                                                        isMuted = isMuted
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Right page chevron (`>`)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(20.dp)
                        .fillMaxHeight()
                        .clickable(enabled = canPageRight) {
                            pagerScope.launch {
                                val lastPageIdx = (pages.size - 1).coerceAtLeast(0)
                                pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(lastPageIdx))
                            }
                        }
                        .testTag("customize_hud_swipe_chevron")
                ) {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Next page of icons",
                        tint = Color.White.copy(alpha = if (canPageRight) 0.78f else 0.16f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Bottom Action Row with 36.dp height Cancel and Apply buttons (never clipped)
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    shape = CustomizeModalButtonShape,
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.32f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .testTag("customize_hud_cancel_button")
                ) {
                    Text(
                        text = "Cancel",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = Color.White
                    )
                }

                Button(
                    onClick = onApply,
                    shape = CustomizeModalButtonShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LocalOnyxThemeState.current.accentColor,
                        contentColor = OledBlack
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .testTag("customize_hud_apply_button")
                ) {
                    Text(
                        text = "Apply",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = OledBlack
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomizeHudGridCell(
    item: QuickActionItem,
    isPlacedOnHud: Boolean,
    isBeingDragged: Boolean = false,
    activeDecoderBadge: String,
    playbackSpeed: Float,
    loopMode: LoopMode,
    isMuted: Boolean
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(66.dp)
            .graphicsLayer {
                alpha = if (isBeingDragged) 0.38f else 1f
            }
            .testTag("customize_grid_item_${item.id}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(50.dp)
        ) {
            // 46dp Circle Icon
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(if (isPlacedOnHud) CustomizeCellPlacedBg else CustomizeCellRibbonBg)
                    .border(
                        width = if (isPlacedOnHud) 1.2.dp else 0.8.dp,
                        color = if (isPlacedOnHud) CustomizeCellPlacedBorder else CustomizeCellRibbonBorder,
                        shape = CircleShape
                    )
            ) {
                when (item) {
                    QuickActionItem.DECODER_BADGE -> {
                        Text(
                            text = activeDecoderBadge,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                    }
                    QuickActionItem.SPEED -> {
                        Text(
                            text = formatSpeedLabel(playbackSpeed),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color.White
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = iconForQuickAction(item, loopMode, isMuted),
                            contentDescription = item.label,
                            tint = if (isPlacedOnHud) Color.White else Color(0xFFD2D2DC),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Active icons placed on main HUD show a small emerald/accent checkmark badge (✓) at top-right
            // and a tiny drag-hand indicator at bottom-right
            if (isPlacedOnHud) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(15.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF22C55E))
                        .border(1.dp, Color(0xFF202026), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Active on HUD",
                        tint = OledBlack,
                        modifier = Modifier.size(9.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2C2C36))
                        .border(0.7.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.PanToolAlt,
                        contentDescription = "Hold 0.5s to Drag",
                        tint = Color.White,
                        modifier = Modifier.size(8.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = customizeGridLabel(item),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 10.sp,
            color = if (isPlacedOnHud) Color.White else Color(0xFFB8B8C6),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

private fun customizeGridLabel(item: QuickActionItem): String {
    return when (item) {
        QuickActionItem.DECODER_BADGE -> "HW+ Accel"
        QuickActionItem.PLAYLISTS -> "Playlists"
        QuickActionItem.AUDIO_TRACK -> "Audio"
        QuickActionItem.SUBTITLES -> "Subtitles"
        QuickActionItem.PIP_MODE -> "PiP Window"
        QuickActionItem.ASPECT_RATIO -> "Zoom"
        QuickActionItem.SCREEN_ROTATION -> "Rotation"
        QuickActionItem.SPEED -> "Speed"
        QuickActionItem.EQUALIZER -> "Equalizer"
        QuickActionItem.SLEEP_TIMER -> "Timer"
        QuickActionItem.BACKGROUND_PLAY -> "BG Play"
        QuickActionItem.LOOP -> "Loop"
        else -> item.label
    }
}

@Composable
private fun LiveSubtitleOverlayCueBox(
    text: String,
    customization: SubtitleCustomization
) {
    // Point 5: Render live embedded (ExoPlayer onCues) and external (.srt/.ass/.vtt) subtitles
    // using the selected OnyxSubtitleStyle preset + live font size/opacity/color customization.
    OnyxStyledSubtitleCue(
        text = text,
        customization = customization
    )
}

private fun iconForQuickAction(
    item: QuickActionItem,
    loopMode: LoopMode,
    isMuted: Boolean
): ImageVector {
    return when (item) {
        QuickActionItem.SPEED -> Icons.Default.Speed
        QuickActionItem.SCREENSHOT -> Icons.Default.CameraAlt
        QuickActionItem.BACKGROUND_PLAY -> Icons.Default.Headphones
        QuickActionItem.SCREEN_ROTATION -> Icons.Default.ScreenRotation
        QuickActionItem.LOOP -> when (loopMode) {
            LoopMode.LOOP_ONE -> Icons.Default.RepeatOne
            else -> Icons.Default.Repeat
        }
        QuickActionItem.NIGHT_MODE -> Icons.Default.DarkMode
        QuickActionItem.CUSTOMISE_ITEMS -> Icons.Default.Tune
        QuickActionItem.SHUFFLE -> Icons.Default.Shuffle
        QuickActionItem.MUTE -> if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp
        QuickActionItem.SLEEP_TIMER -> Icons.Default.Timer
        QuickActionItem.AB_REPEAT -> Icons.Default.Repeat
        QuickActionItem.EQUALIZER -> Icons.Default.Equalizer
        QuickActionItem.AUDIO_TRACK -> Icons.Default.MusicNote
        QuickActionItem.SUBTITLES -> Icons.Default.Subtitles
        QuickActionItem.DECODER_BADGE -> Icons.Default.Memory
        QuickActionItem.SCREEN_LOCK -> Icons.Default.LockOpen
        QuickActionItem.ASPECT_RATIO -> Icons.Default.AspectRatio
        QuickActionItem.PIP_MODE -> Icons.Default.PictureInPictureAlt
        QuickActionItem.PLAYLISTS -> Icons.AutoMirrored.Filled.PlaylistPlay
    }
}

private fun isQuickActionHighlighted(
    item: QuickActionItem,
    playbackSpeed: Float,
    isBackgroundPlay: Boolean,
    loopMode: LoopMode,
    isNightMode: Boolean,
    isShuffle: Boolean,
    isMuted: Boolean,
    sleepActive: Boolean,
    abActive: Boolean,
    eqEnabled: Boolean,
    audioDrawerOpen: Boolean = false,
    subtitleDrawerOpen: Boolean = false
): Boolean {
    return when (item) {
        QuickActionItem.SPEED -> kotlin.math.abs(playbackSpeed - 1.0f) > 0.03f
        QuickActionItem.SCREENSHOT -> false
        QuickActionItem.BACKGROUND_PLAY -> isBackgroundPlay
        QuickActionItem.SCREEN_ROTATION -> false
        QuickActionItem.LOOP -> loopMode != LoopMode.OFF
        QuickActionItem.NIGHT_MODE -> isNightMode
        QuickActionItem.CUSTOMISE_ITEMS -> false
        QuickActionItem.SHUFFLE -> isShuffle
        QuickActionItem.MUTE -> isMuted
        QuickActionItem.SLEEP_TIMER -> sleepActive
        QuickActionItem.AB_REPEAT -> abActive
        QuickActionItem.EQUALIZER -> eqEnabled
        QuickActionItem.AUDIO_TRACK -> audioDrawerOpen
        QuickActionItem.SUBTITLES -> subtitleDrawerOpen
        QuickActionItem.DECODER_BADGE -> false
        QuickActionItem.SCREEN_LOCK -> false
        QuickActionItem.ASPECT_RATIO -> false
        QuickActionItem.PIP_MODE -> false
        QuickActionItem.PLAYLISTS -> false
    }
}

@Composable
private fun LiveDecoderTelemetryHud(
    telemetry: LiveDecoderTelemetry,
    decoderBadge: String,
    resolutionBadge: String
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xD90A0A10))
            .border(1.dp, NocturneEmerald.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("live_decoder_debug_overlay")
    ) {
        Text(
            text = "ONYX TELEMETRY [$decoderBadge]",
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = NocturneEmerald
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = String.format(
                Locale.US,
                "FPS: %.1f | Drops: %d | Res: %s",
                telemetry.fps,
                telemetry.droppedFrames,
                resolutionBadge
            ),
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = TextPrimary
        )
        Text(
            text = "V-Codec: ${telemetry.videoCodecName}",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = NocturneCyan
        )
        Text(
            text = "A-Codec: ${telemetry.audioCodecName}",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = TextSecondary
        )
        Text(
            text = "Bitrate: ${telemetry.videoBitrateKbps} kbps | Buf: ${telemetry.bufferedDurationMs / 1000}s | RAM: ${telemetry.ramAllocatedMb} MB",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = NocturneAmber
        )
    }
}

@Composable
private fun AskEveryTimeResumeBanner(
    positionMs: Long,
    onConfirmResume: () -> Unit,
    onStartOver: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .clip(CircleShape)
            .background(NocturneGlassStrong)
            .border(1.dp, NocturneCyan, CircleShape)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("ask_resume_banner")
    ) {
        Text(
            text = "Resume from ${formatDuration(positionMs)}?",
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = TextPrimary
        )
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(NocturneEmerald)
                .clickable(onClick = onConfirmResume)
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text(
                text = "Resume",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = OledBlack
            )
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .clickable(onClick = onStartOver)
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text(
                text = "Start Over",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = TextSecondary
            )
        }
    }
}
