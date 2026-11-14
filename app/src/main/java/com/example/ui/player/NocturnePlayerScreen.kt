package com.example.ui.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.BatteryManager
import android.os.Build
import android.util.Rational
import android.view.SurfaceView
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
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
import com.example.model.AspectRatioMode
import com.example.model.DefaultOrientationOption
import com.example.model.HudAutoHideDelay
import com.example.model.HudSlotPosition
import com.example.model.LiveDecoderTelemetry
import com.example.model.LoopMode
import com.example.model.QuickActionItem
import com.example.model.ScreenRotationMode
import com.example.model.SubtitleBorderStyle
import com.example.model.SubtitleCustomization
import com.example.model.formatDuration
import com.example.ui.NocturneViewModel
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
import kotlinx.coroutines.delay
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
    val currentPosMs by playerEngine.currentPositionMs.collectAsState()
    val durationMs by playerEngine.durationMs.collectAsState()
    val videoWidth by playerEngine.videoWidth.collectAsState()
    val videoHeight by playerEngine.videoHeight.collectAsState()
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
    val activeSubtitleText by playerEngine.activeSubtitleText.collectAsState()

    val audioTracks by playerEngine.audioTracks.collectAsState()
    val subtitleTracks by playerEngine.subtitleTracks.collectAsState()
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
    val liveTelemetry by playerEngine.liveTelemetry.collectAsState()
    val pendingResumePromptPosMs by playerEngine.pendingResumePromptPositionMs.collectAsState()

    var isHudVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showLockedPadlock by remember { mutableStateOf(false) }
    var isRibbonExpanded by remember { mutableStateOf(false) }
    var isHudCustomizeMode by remember { mutableStateOf(false) }
    var selectedEmptySlot by remember { mutableStateOf<HudSlotPosition?>(null) }
    var showAbControls by remember { mutableStateOf(false) }
    var activeModal by remember { mutableStateOf(ActivePlayerModal.NONE) }
    var activeRightDrawer by remember { mutableStateOf(ActiveRightDrawer.NONE) }
    var showNetworkStreamDialog by remember { mutableStateOf(false) }
    var lastBackPressTimeMs by remember { mutableLongStateOf(0L) }
    var isSystemPipMode by remember { mutableStateOf(false) }

    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var zoomOffsetX by remember { mutableFloatStateOf(0f) }
    var zoomOffsetY by remember { mutableFloatStateOf(0f) }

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
            playerEngine.loadExternalSubtitleFile(uri)
        }
    }

    // Back button handling with Double-Tap Back to Exit Player support
    BackHandler {
        when {
            isLocked -> {
                showLockedPadlock = true
            }
            isHudCustomizeMode -> {
                isHudCustomizeMode = false
                selectedEmptySlot = null
            }
            activeRightDrawer != ActiveRightDrawer.NONE -> {
                activeRightDrawer = ActiveRightDrawer.NONE
            }
            activeModal != ActivePlayerModal.NONE -> {
                activeModal = ActivePlayerModal.NONE
            }
            gestureConfig.doubleTapBackToExit -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressTimeMs <= 2_000L) {
                    onBackToLibrary()
                } else {
                    lastBackPressTimeMs = now
                    playerEngine.showGlassToast("Press back again to exit player")
                }
            }
            else -> {
                onBackToLibrary()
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

    // Section 4: Synchronize Android's system bars (statusBars & navigationBars) directly with isHudVisible
    LaunchedEffect(isHudVisible, view) {
        val activity = context as? Activity ?: return@LaunchedEffect
        val window = activity.window ?: return@LaunchedEffect
        if (!view.isInEditMode) {
            val insetsController = WindowCompat.getInsetsController(window, view)
            if (!isHudVisible) {
                insetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(globalSettings.defaultOrientation, videoWidth, videoHeight) {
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

    DisposableEffect(Unit) {
        onDispose {
            val activity = context as? Activity
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            val window = activity?.window
            if (window != null && !view.isInEditMode) {
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Bounds tracking for Section 5 Smooth Tap-and-Drag HUD & Ribbon Customization
    val hudSlotBounds = remember { mutableStateMapOf<HudSlotPosition, Rect>() }
    val ribbonItemBounds = remember { mutableStateMapOf<QuickActionItem, Rect>() }
    var ribbonContainerBounds by remember { mutableStateOf<Rect?>(null) }

    // Helper function to execute any QuickActionItem (whether triggered from the Ribbon or a main HUD slot)
    val executeQuickOrHudAction: (QuickActionItem) -> Unit = { action ->
        when (action) {
            QuickActionItem.SPEED -> activeModal = ActivePlayerModal.PLAYBACK_SPEED
            QuickActionItem.SCREENSHOT -> viewModel.saveCutSnapshotMarker()
            QuickActionItem.BACKGROUND_PLAY -> viewModel.toggleBackgroundPlay()
            QuickActionItem.SCREEN_ROTATION -> {
                val nextRot = playerEngine.cycleRotationMode()
                val activity = context as? Activity
                activity?.requestedOrientation = when (nextRot) {
                    ScreenRotationMode.SENSOR_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    ScreenRotationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    ScreenRotationMode.REVERSE_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
                }
            }
            QuickActionItem.LOOP -> playerEngine.cycleLoopMode()
            QuickActionItem.NIGHT_MODE -> viewModel.toggleNightMode()
            QuickActionItem.CUSTOMISE_ITEMS -> {
                isHudCustomizeMode = !isHudCustomizeMode
                if (isHudCustomizeMode) {
                    isRibbonExpanded = true
                    isHudVisible = true
                } else {
                    selectedEmptySlot = null
                }
            }
            QuickActionItem.SHUFFLE -> playerEngine.toggleShuffle()
            QuickActionItem.MUTE -> playerEngine.toggleMute()
            QuickActionItem.SLEEP_TIMER -> activeModal = ActivePlayerModal.SLEEP_TIMER
            QuickActionItem.AB_REPEAT -> {
                showAbControls = !showAbControls
                if (!showAbControls) playerEngine.clearAbRepeat()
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
            QuickActionItem.DECODER_BADGE -> {
                activeModal = ActivePlayerModal.SELECT_DECODER
            }
            QuickActionItem.SCREEN_LOCK -> {
                isLocked = true
                isHudVisible = false
                showLockedPadlock = true
                activeRightDrawer = ActiveRightDrawer.NONE
                playerEngine.showGlassToast("Screen Locked")
            }
            QuickActionItem.ASPECT_RATIO -> {
                playerEngine.cycleAspectRatio()
            }
            QuickActionItem.PIP_MODE -> {
                isHudVisible = false
                activeRightDrawer = ActiveRightDrawer.NONE
                viewModel.enterInAppPipMode()
            }
        }
    }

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
            videoWidth.toFloat() / videoHeight.toFloat()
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
                AspectRatioMode.ORIGINAL_100 -> {
                    (safeVideoRatio / containerRatio).coerceIn(0.4f, 1f) to 0.85f
                }
            }
        }

        val mirrorSign = if (displaySettings.mirrorHorizontally) -1f else 1f

        // 1. ZERO-COPY HARDWARE SURFACEVIEW CANVAS
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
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
                        SurfaceView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            keepScreenOn = true
                        }
                    },
                    update = { surfaceView ->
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

        // 3. LIVE 60FPS BUILT-IN SUBTITLE OVERLAY LAYER
        AnimatedVisibility(
            visible = subtitlesEnabled && !activeSubtitleText.isNullOrBlank() && !isSystemPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    bottom = subtitleCustomization.bottomMarginDp.dp,
                    start = 24.dp,
                    end = 24.dp
                )
        ) {
            LiveSubtitleOverlayCueBox(
                text = activeSubtitleText ?: "",
                customization = subtitleCustomization
            )
        }

        // 4. UNIFIED ZERO-BUG CROSS-SCREEN GESTURE ENGINE LAYER
        CrossScreenGestureLayer(
            isLocked = isLocked,
            isPlaying = isPlaying,
            currentPositionMs = currentPosMs,
            durationMs = durationMs,
            virtualVolume = virtualVolume,
            isBoostEnabled = isBoostEnabled,
            virtualBrightness = virtualBrightness,
            gestureConfig = gestureConfig,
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
                playerEngine.showGlassToast("Zoom Reset (100%)")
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
                if (activeRightDrawer != ActiveRightDrawer.NONE) {
                    activeRightDrawer = ActiveRightDrawer.NONE
                } else if (isLocked) {
                    showLockedPadlock = !showLockedPadlock
                } else if (!isHudCustomizeMode) {
                    isHudVisible = !isHudVisible
                }
            },
            onTogglePlayPause = { playerEngine.togglePlayPause() },
            onSeekTo = { target -> playerEngine.seekTo(target) },
            onSeekRelative = { delta -> playerEngine.seekRelative(delta) },
            onVolumeChange = { vol -> playerEngine.setVirtualVolume(vol) },
            onBrightnessChange = { bright -> viewModel.setVirtualBrightness(bright) },
            onSpeedHoldChange = { active, mult -> playerEngine.setSpeedHold(active, mult) },
            modifier = Modifier.fillMaxSize()
        )

        // 5. LOCKED SCREEN FLOATING TRANSLUCENT PADLOCK
        AnimatedVisibility(
            visible = isLocked && showLockedPadlock && !isSystemPipMode,
            enter = fadeIn(spring(dampingRatio = 0.82f, stiffness = 380f)),
            exit = fadeOut(spring(dampingRatio = 0.82f, stiffness = 380f)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 28.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(onyxTheme.glassSurfaceColor)
                    .border(1.5.dp, NocturneAmber, CircleShape)
                    .clickable {
                        isLocked = false
                        showLockedPadlock = false
                        isHudVisible = true
                        playerEngine.showGlassToast("Controls Unlocked")
                    }
                    .testTag("unlock_padlock_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Unlock Screen",
                    tint = NocturneAmber,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        // 5B. STAGE 3 LIVE DECODER & FRAME RATE DEBUG OVERLAY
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
            LiveDecoderTelemetryHud(
                telemetry = liveTelemetry,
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
                        onClick = onBackToLibrary,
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

                    // Top-Right Customizable HUD Slots: TOP_SLOT_1, TOP_SLOT_2, TOP_SLOT_3
                    val topSlots = listOf(
                        HudSlotPosition.TOP_SLOT_1,
                        HudSlotPosition.TOP_SLOT_2,
                        HudSlotPosition.TOP_SLOT_3
                    )
                    topSlots.forEach { slotPos ->
                        val assignedItem = hudSlotAssignments[slotPos]
                        CustomizableHudSlotView(
                            slotPosition = slotPos,
                            assignedItem = assignedItem,
                            isCustomizeMode = isHudCustomizeMode,
                            isSelectedTargetSlot = selectedEmptySlot == slotPos,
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
                                viewModel.removeHudSlotToRibbon(slotPos)
                                selectedEmptySlot = slotPos
                            },
                            onSelectEmptySlot = {
                                selectedEmptySlot = slotPos
                            },
                            onDropAtRootPosition = { rootPoint ->
                                val targetSlot = hudSlotBounds.entries.firstOrNull { (_, rect) ->
                                    rect.inflate(18f).contains(rootPoint)
                                }?.key
                                val ribbonRect = ribbonContainerBounds
                                when {
                                    targetSlot != null && targetSlot != slotPos -> {
                                        viewModel.swapOrMoveHudSlotToSlot(slotPos, targetSlot)
                                        selectedEmptySlot = null
                                    }
                                    ribbonRect != null && ribbonRect.inflate(28f).contains(rootPoint) -> {
                                        viewModel.removeHudSlotToRibbon(slotPos)
                                        selectedEmptySlot = slotPos
                                    }
                                    rootPoint.y > (hudSlotBounds[slotPos]?.bottom ?: 0f) + 32f -> {
                                        viewModel.removeHudSlotToRibbon(slotPos)
                                        selectedEmptySlot = slotPos
                                    }
                                }
                            }
                        )
                    }

                    // Permanently locked 3-Dots (⋮) Power Grid Popover Trigger (NO (-) badge in Customize Mode)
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

                // SECTION 1 & SECTION 5: INDEPENDENT FLOATING QUICK-ACTION RIBBON
                // - No top instruction banner in Customize Mode (Done & Reset live directly in the ribbon)
                // - Leaves a 1-icon width empty gap (52dp right margin) before the right screen edge
                // - Horizontally thumb-scrollable LazyRow (Modifier.weight(1f)) + permanently pinned `<` collapse button on the right
                if (displaySettings.showQuickShortcutsRibbon || isHudCustomizeMode) {
                    Spacer(modifier = Modifier.height(8.dp))

                    val enabledRibbonTools = remember(pinnedRibbonItems) {
                        pinnedRibbonItems.filter { it != QuickActionItem.CUSTOMISE_ITEMS }
                    }

                    if (!isRibbonExpanded && !isHudCustomizeMode) {
                        // COLLAPSED STATE: First 5 independent circular 38dp buttons (icons only, NO text labels) + `>` expand circle
                        // Section 1.1: Sliding/swiping right (`dragAmount > 24f`) smoothly expands `isRibbonExpanded = true`
                        val collapsedTools = enabledRibbonTools.take(5)
                        var collapsedSwipeDragX by remember { mutableFloatStateOf(0f) }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .pointerInput(Unit) {
                                    detectTapGestures { /* Consume stray taps inside ribbon bounds */ }
                                }
                                .pointerInput(Unit) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { collapsedSwipeDragX = 0f },
                                        onHorizontalDrag = { change, dragAmount ->
                                            change.consume()
                                            collapsedSwipeDragX += dragAmount
                                            if (dragAmount > 24f || collapsedSwipeDragX > 24f) {
                                                isRibbonExpanded = true
                                            }
                                        }
                                    )
                                }
                                .testTag("quick_ribbon_collapsed_row")
                        ) {
                            collapsedTools.forEach { item ->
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
                                IndependentFloatingRibbonCircleButton(
                                    item = item,
                                    isActive = isActive,
                                    playbackSpeed = playbackSpeed,
                                    activeDecoderBadge = activeDecoder.badge,
                                    loopMode = loopMode,
                                    isMuted = isMuted,
                                    onClick = { executeQuickOrHudAction(item) },
                                    modifier = Modifier.testTag("ribbon_collapsed_${item.id}")
                                )
                            }

                            // Expand `>` circular button (38dp diameter)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xCC16161B))
                                    .border(0.7.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                                    .clickable { isRibbonExpanded = true }
                                    .testTag("ribbon_expand_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = "Expand Quick Tools",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else {
                        // EXPANDED STATE:
                        // - Constrained with Modifier.fillMaxWidth().padding(end = 52.dp) so it ALWAYS leaves a 1-icon (52dp) gap on the right edge
                        // - Left/Main section (Modifier.weight(1f)): Horizontally thumb-scrollable LazyRow
                        // - Right end of container: Permanently pinned `<` collapse button (plus compact Reset & crisp white Done in Customize Mode)
                        // - Section 1.2: Swiping left on `<` handle OR swiping left past the end of the scroll range (`!canScrollForward && drag < -24f`) collapses ribbon
                        val hasAvailableHudSlot = hudSlotAssignments.values.any { it == null }
                        val ribbonLazyListState = rememberLazyListState()
                        val haptics = LocalHapticFeedback.current
                        var overscrollLeftAccum by remember { mutableFloatStateOf(0f) }
                        val ribbonCollapseNestedScroll = remember(ribbonLazyListState, isHudCustomizeMode) {
                            object : NestedScrollConnection {
                                override fun onPostScroll(
                                    consumed: Offset,
                                    available: Offset,
                                    source: NestedScrollSource
                                ): Offset {
                                    if (!isHudCustomizeMode && source == NestedScrollSource.UserInput) {
                                        if (!ribbonLazyListState.canScrollForward && available.x < 0f) {
                                            overscrollLeftAccum += available.x
                                            if (available.x < -24f || overscrollLeftAccum < -24f) {
                                                overscrollLeftAccum = 0f
                                                isRibbonExpanded = false
                                            }
                                        } else {
                                            overscrollLeftAccum = 0f
                                        }
                                    }
                                    return Offset.Zero
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 52.dp)
                                .onGloballyPositioned { coords ->
                                    ribbonContainerBounds = coords.boundsInRoot()
                                }
                                .pointerInput(Unit) {
                                    // Prevent parent fullscreen video gesture detector from intercepting drags inside the Quick Ribbon
                                    detectHorizontalDragGestures { change, _ -> change.consume() }
                                }
                                .testTag("quick_ribbon_expanded_container")
                        ) {
                            LazyRow(
                                state = ribbonLazyListState,
                                userScrollEnabled = true,
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier
                                    .weight(1f)
                                    .nestedScroll(ribbonCollapseNestedScroll)
                                    .testTag("quick_ribbon_expanded_lazy_row")
                            ) {
                                itemsIndexed(
                                    items = enabledRibbonTools,
                                    key = { _, item -> item.id }
                                ) { _, item ->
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
                                    var itemDragOffset by remember(item.id, isHudCustomizeMode) { mutableStateOf(Offset.Zero) }
                                    var isDraggingItem by remember(item.id, isHudCustomizeMode) { mutableStateOf(false) }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(54.dp)
                                            .zIndex(if (isDraggingItem) 12f else 0f)
                                            .onGloballyPositioned { coords ->
                                                ribbonItemBounds[item] = coords.boundsInRoot()
                                            }
                                            .graphicsLayer {
                                                translationX = itemDragOffset.x
                                                translationY = itemDragOffset.y
                                                scaleX = if (isDraggingItem) 1.18f else 1f
                                                scaleY = if (isDraggingItem) 1.18f else 1f
                                            }
                                            .then(
                                                if (isHudCustomizeMode) {
                                                    // Section 7.2: Require ~2-second (1800ms) stationary hold before picking up an icon for drag-and-drop.
                                                    // If user moves their finger horizontally before 1800ms, let LazyRow scroll normally!
                                                    Modifier.pointerInput(item.id, enabledRibbonTools.size) {
                                                        awaitEachGesture {
                                                            val down = awaitFirstDown(requireUnconsumed = false)
                                                            val startPos = down.position
                                                            val touchSlopPx = viewConfiguration.touchSlop.coerceAtLeast(14f)
                                                            var movedBeforeHold = false
                                                            val releasedEarly = withTimeoutOrNull(1800L) {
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
                                                                isDraggingItem = true
                                                                itemDragOffset = Offset.Zero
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
                                                                            itemDragOffset += dragDelta
                                                                            val baseRect = ribbonItemBounds[item]
                                                                            if (baseRect != null && kotlin.math.abs(itemDragOffset.y) < 44f) {
                                                                                val draggedCenterX = baseRect.center.x + itemDragOffset.x
                                                                                val currentIdx = pinnedRibbonItems.indexOf(item)
                                                                                if (currentIdx != -1) {
                                                                                    val swapTarget = enabledRibbonTools.firstOrNull { other ->
                                                                                        other != item && ribbonItemBounds[other]?.let { r ->
                                                                                            draggedCenterX in r.left..r.right
                                                                                        } == true
                                                                                    }
                                                                                    if (swapTarget != null) {
                                                                                        val targetIdx = pinnedRibbonItems.indexOf(swapTarget)
                                                                                        if (targetIdx != -1 && targetIdx != currentIdx) {
                                                                                            val deltaX = (ribbonItemBounds[swapTarget]?.center?.x ?: draggedCenterX) - baseRect.center.x
                                                                                            viewModel.reorderPinnedRibbonItems(currentIdx, targetIdx)
                                                                                            itemDragOffset -= Offset(deltaX, 0f)
                                                                                        }
                                                                                    }
                                                                                }
                                                                            }
                                                                        }
                                                                    }
                                                                    val baseRect = ribbonItemBounds[item]
                                                                    if (baseRect != null) {
                                                                        val dropCenter = baseRect.center + itemDragOffset
                                                                        val targetHudSlot = hudSlotBounds.entries.firstOrNull { (_, slotRect) ->
                                                                            slotRect.inflate(22f).contains(dropCenter)
                                                                        }?.key
                                                                        if (targetHudSlot != null) {
                                                                            viewModel.assignRibbonItemToHudSlot(item, targetHudSlot)
                                                                            selectedEmptySlot = null
                                                                        }
                                                                    }
                                                                } finally {
                                                                    isDraggingItem = false
                                                                    itemDragOffset = Offset.Zero
                                                                }
                                                            }
                                                        }
                                                    }
                                                } else {
                                                    Modifier
                                                }
                                            )
                                    ) {
                                        Box(contentAlignment = Alignment.TopEnd) {
                                            IndependentFloatingRibbonCircleButton(
                                                item = item,
                                                isActive = isActive || isDraggingItem,
                                                playbackSpeed = playbackSpeed,
                                                activeDecoderBadge = activeDecoder.badge,
                                                loopMode = loopMode,
                                                isMuted = isMuted,
                                                onClick = {
                                                    if (isHudCustomizeMode) {
                                                        val slotToUse = selectedEmptySlot
                                                            ?: HudSlotPosition.entries.firstOrNull { hudSlotAssignments[it] == null }
                                                        if (slotToUse != null) {
                                                            viewModel.assignRibbonItemToHudSlot(item, slotToUse)
                                                            selectedEmptySlot = null
                                                        } else {
                                                            playerEngine.showGlassToast("Hold 2s to drag onto any HUD slot, or tap (-) first")
                                                        }
                                                    } else {
                                                        executeQuickOrHudAction(item)
                                                    }
                                                },
                                                modifier = Modifier.testTag("ribbon_expanded_${item.id}")
                                            )

                                            // In Customize Mode when a HUD slot is open, show a small (+) badge indicating tap-to-place
                                            if (isHudCustomizeMode && hasAvailableHudSlot) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .offset(x = 3.dp, y = (-3).dp)
                                                        .size(15.dp)
                                                        .clip(CircleShape)
                                                        .background(NocturneEmerald)
                                                        .border(0.8.dp, OledBlack, CircleShape)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Add,
                                                        contentDescription = "Place on HUD",
                                                        tint = OledBlack,
                                                        modifier = Modifier.size(10.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(4.dp))

                                        Text(
                                            text = if (item == QuickActionItem.SPEED) {
                                                String.format(Locale.US, "%.1fx", playbackSpeed)
                                            } else {
                                                item.label
                                            },
                                            fontFamily = SpaceGroteskFontFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 10.sp,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }

                                // "Customize" circular button inside the scrollable list when not in Customize Mode
                                if (!isHudCustomizeMode) {
                                    item(key = "customize_hud_action") {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.width(54.dp)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xCC16161B))
                                                    .border(
                                                        width = 0.7.dp,
                                                        color = Color.White.copy(alpha = 0.25f),
                                                        shape = CircleShape
                                                    )
                                                    .clickable {
                                                        isHudCustomizeMode = true
                                                    }
                                                    .testTag("ribbon_expanded_customise")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Tune,
                                                    contentDescription = "Customize HUD",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "Customize",
                                                fontFamily = SpaceGroteskFontFamily,
                                                fontWeight = FontWeight.Medium,
                                                fontSize = 10.sp,
                                                color = Color.White,
                                                maxLines = 1,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }

                            // Section 5.1: When in Customize Mode, show compact Reset circle + crisp white circular Done button right in the Quick Ribbon
                            if (isHudCustomizeMode) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .padding(start = 6.dp)
                                        .width(44.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xCC26262E))
                                            .border(0.7.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                            .clickable {
                                                viewModel.resetHudSlotsToDefault()
                                                selectedEmptySlot = null
                                            }
                                            .testTag("hud_customize_reset_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Reset HUD",
                                            tint = TextPrimary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Reset",
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 10.sp,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        textAlign = TextAlign.Center
                                    )
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .padding(start = 6.dp)
                                        .width(44.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                            .clickable {
                                                isHudCustomizeMode = false
                                                selectedEmptySlot = null
                                            }
                                            .testTag("hud_customize_done_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Done Customizing HUD",
                                            tint = OledBlack,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Done",
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = Color.White,
                                        maxLines = 1,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            // Section 1.2: Permanently docked/pinned `<` (Collapse) circular button at the right end of the ribbon container
                            // Supports both tapping and swiping/pulling left (`dragAmount < -16f`) to collapse the ribbon
                            var collapseHandleSwipeX by remember { mutableFloatStateOf(0f) }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .width(44.dp)
                                    .pointerInput(Unit) {
                                        detectHorizontalDragGestures(
                                            onDragStart = { collapseHandleSwipeX = 0f },
                                            onHorizontalDrag = { change, dragAmount ->
                                                change.consume()
                                                collapseHandleSwipeX += dragAmount
                                                if (dragAmount < -16f || collapseHandleSwipeX < -20f) {
                                                    isRibbonExpanded = false
                                                    isHudCustomizeMode = false
                                                    selectedEmptySlot = null
                                                }
                                            }
                                        )
                                    }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xCC16161B))
                                        .border(0.7.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                                        .clickable {
                                            isRibbonExpanded = false
                                            isHudCustomizeMode = false
                                            selectedEmptySlot = null
                                        }
                                        .testTag("ribbon_collapse_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ChevronLeft,
                                        contentDescription = "Collapse Quick Tools",
                                        tint = TextPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Less",
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 10.sp,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    textAlign = TextAlign.Center
                                )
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

        // 7. BOTTOM TIMELINE & TRANSPORT CONTROL BAR (SECTION 2 MATHEMATICAL CENTERING)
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
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(vertical = 10.dp)
            ) {
                val safeDur = durationMs.coerceAtLeast(1L)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Text(
                        text = formatDuration(currentPosMs),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = TextPrimary
                    )

                    // Custom Capsule Scrubber with Centered Vertical Pill Thumb (4dp x 18dp)
                    OnyxCapsuleTimelineScrubber(
                        currentPositionMs = currentPosMs,
                        durationMs = safeDur,
                        playedTrackColor = Color.White.copy(alpha = 0.90f),
                        onSeekTo = { targetMs -> playerEngine.seekTo(targetMs) },
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                    )

                    val rightTimeText = if (displaySettings.showRemainingTimeOnTimeline) {
                        formatDuration((safeDur - currentPosMs).coerceAtLeast(0L), prefixNegative = true)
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
                            .clickable {
                                viewModel.updateVideoDisplaySettings {
                                    it.copy(showRemainingTimeOnTimeline = !it.showRemainingTimeOnTimeline)
                                }
                            }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("toggle_remaining_time")
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // SECTION 3: FIX PORTRAIT PiP OVERLAP & LANDSCAPE OPTICAL CENTERING FOR PLAY BUTTONS
                val isPortrait = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT

                if (isPortrait) {
                    // PORTRAIT 2-ROW BOTTOM CONTROL LAYOUT:
                    // Middle Row (Dedicated Centered Transport Row): Strictly Previous (44dp), Play/Pause (58dp), Next (44dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { playerEngine.playPrevious() },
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
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable { playerEngine.togglePlayPause() }
                                .testTag("play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = OledBlack,
                                modifier = Modifier.size(29.dp)
                            )
                        }

                        IconButton(
                            onClick = { playerEngine.playNext() },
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

                    // Lower Row (Corner Utility Row): Left side holds Screen Lock; right side holds Rotation, Aspect Ratio, and PiP with zero overlap
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (globalSettings.showScreenLockButton || isHudCustomizeMode) {
                                val bottomLeftItem = hudSlotAssignments[HudSlotPosition.BOTTOM_LEFT_SLOT]
                                CustomizableHudSlotView(
                                    slotPosition = HudSlotPosition.BOTTOM_LEFT_SLOT,
                                    assignedItem = bottomLeftItem,
                                    isCustomizeMode = isHudCustomizeMode,
                                    isSelectedTargetSlot = selectedEmptySlot == HudSlotPosition.BOTTOM_LEFT_SLOT,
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
                                        viewModel.removeHudSlotToRibbon(HudSlotPosition.BOTTOM_LEFT_SLOT)
                                        selectedEmptySlot = HudSlotPosition.BOTTOM_LEFT_SLOT
                                    },
                                    onSelectEmptySlot = {
                                        selectedEmptySlot = HudSlotPosition.BOTTOM_LEFT_SLOT
                                    },
                                    onDropAtRootPosition = { rootPoint ->
                                        val targetSlot = hudSlotBounds.entries.firstOrNull { (_, rect) ->
                                            rect.inflate(18f).contains(rootPoint)
                                        }?.key
                                        val ribbonRect = ribbonContainerBounds
                                        when {
                                            targetSlot != null && targetSlot != HudSlotPosition.BOTTOM_LEFT_SLOT -> {
                                                viewModel.swapOrMoveHudSlotToSlot(
                                                    HudSlotPosition.BOTTOM_LEFT_SLOT,
                                                    targetSlot
                                                )
                                                selectedEmptySlot = null
                                            }
                                            ribbonRect != null && ribbonRect.inflate(28f).contains(rootPoint) -> {
                                                viewModel.removeHudSlotToRibbon(HudSlotPosition.BOTTOM_LEFT_SLOT)
                                                selectedEmptySlot = HudSlotPosition.BOTTOM_LEFT_SLOT
                                            }
                                            rootPoint.y < (hudSlotBounds[HudSlotPosition.BOTTOM_LEFT_SLOT]?.top ?: 0f) - 48f -> {
                                                viewModel.removeHudSlotToRibbon(HudSlotPosition.BOTTOM_LEFT_SLOT)
                                                selectedEmptySlot = HudSlotPosition.BOTTOM_LEFT_SLOT
                                            }
                                        }
                                    }
                                )
                            } else {
                                Spacer(modifier = Modifier.size(42.dp))
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { executeQuickOrHudAction(QuickActionItem.SCREEN_ROTATION) },
                                modifier = Modifier
                                    .size(42.dp)
                                    .testTag("portrait_bottom_rotation_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ScreenRotation,
                                    contentDescription = "Screen Rotation",
                                    tint = Color(0xFFE0E0E6),
                                    modifier = Modifier.size(21.dp)
                                )
                            }

                            val bottomRightSlots = listOf(
                                HudSlotPosition.BOTTOM_RIGHT_SLOT_1,
                                HudSlotPosition.BOTTOM_RIGHT_SLOT_2
                            )
                            bottomRightSlots.forEach { slotPos ->
                                val assignedItem = hudSlotAssignments[slotPos]
                                CustomizableHudSlotView(
                                    slotPosition = slotPos,
                                    assignedItem = assignedItem,
                                    isCustomizeMode = isHudCustomizeMode,
                                    isSelectedTargetSlot = selectedEmptySlot == slotPos,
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
                                        viewModel.removeHudSlotToRibbon(slotPos)
                                        selectedEmptySlot = slotPos
                                    },
                                    onSelectEmptySlot = {
                                        selectedEmptySlot = slotPos
                                    },
                                    onDropAtRootPosition = { rootPoint ->
                                        val targetSlot = hudSlotBounds.entries.firstOrNull { (_, rect) ->
                                            rect.inflate(18f).contains(rootPoint)
                                        }?.key
                                        val ribbonRect = ribbonContainerBounds
                                        when {
                                            targetSlot != null && targetSlot != slotPos -> {
                                                viewModel.swapOrMoveHudSlotToSlot(slotPos, targetSlot)
                                                selectedEmptySlot = null
                                            }
                                            ribbonRect != null && ribbonRect.inflate(28f).contains(rootPoint) -> {
                                                viewModel.removeHudSlotToRibbon(slotPos)
                                                selectedEmptySlot = slotPos
                                            }
                                            rootPoint.y < (hudSlotBounds[slotPos]?.top ?: 0f) - 48f -> {
                                                viewModel.removeHudSlotToRibbon(slotPos)
                                                selectedEmptySlot = slotPos
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                } else {
                    // LANDSCAPE MODE:
                    // Position the center Prev / Play-Pause / Next cluster at Modifier.align(Alignment.Center).offset(x = (-12).dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        // Left Slot (Alignment.CenterStart): Screen Lock button
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.align(Alignment.CenterStart)
                        ) {
                            if (globalSettings.showScreenLockButton || isHudCustomizeMode) {
                                val bottomLeftItem = hudSlotAssignments[HudSlotPosition.BOTTOM_LEFT_SLOT]
                                CustomizableHudSlotView(
                                    slotPosition = HudSlotPosition.BOTTOM_LEFT_SLOT,
                                    assignedItem = bottomLeftItem,
                                    isCustomizeMode = isHudCustomizeMode,
                                    isSelectedTargetSlot = selectedEmptySlot == HudSlotPosition.BOTTOM_LEFT_SLOT,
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
                                        viewModel.removeHudSlotToRibbon(HudSlotPosition.BOTTOM_LEFT_SLOT)
                                        selectedEmptySlot = HudSlotPosition.BOTTOM_LEFT_SLOT
                                    },
                                    onSelectEmptySlot = {
                                        selectedEmptySlot = HudSlotPosition.BOTTOM_LEFT_SLOT
                                    },
                                    onDropAtRootPosition = { rootPoint ->
                                        val targetSlot = hudSlotBounds.entries.firstOrNull { (_, rect) ->
                                            rect.inflate(18f).contains(rootPoint)
                                        }?.key
                                        val ribbonRect = ribbonContainerBounds
                                        when {
                                            targetSlot != null && targetSlot != HudSlotPosition.BOTTOM_LEFT_SLOT -> {
                                                viewModel.swapOrMoveHudSlotToSlot(
                                                    HudSlotPosition.BOTTOM_LEFT_SLOT,
                                                    targetSlot
                                                )
                                                selectedEmptySlot = null
                                            }
                                            ribbonRect != null && ribbonRect.inflate(28f).contains(rootPoint) -> {
                                                viewModel.removeHudSlotToRibbon(HudSlotPosition.BOTTOM_LEFT_SLOT)
                                                selectedEmptySlot = HudSlotPosition.BOTTOM_LEFT_SLOT
                                            }
                                            rootPoint.y < (hudSlotBounds[HudSlotPosition.BOTTOM_LEFT_SLOT]?.top ?: 0f) - 48f -> {
                                                viewModel.removeHudSlotToRibbon(HudSlotPosition.BOTTOM_LEFT_SLOT)
                                                selectedEmptySlot = HudSlotPosition.BOTTOM_LEFT_SLOT
                                            }
                                        }
                                    }
                                )
                            } else {
                                Spacer(modifier = Modifier.size(42.dp))
                            }
                        }

                        // Center Transport Cluster: optically balanced 12dp left of mathematical center
                        Row(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .offset(x = (-12).dp),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { playerEngine.playPrevious() },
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
                                    .size(60.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .clickable { playerEngine.togglePlayPause() }
                                    .testTag("play_pause_button")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = OledBlack,
                                    modifier = Modifier.size(30.dp)
                                )
                            }

                            IconButton(
                                onClick = { playerEngine.playNext() },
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

                        // Right Slot (Alignment.CenterEnd): Active right-side HUD buttons (Aspect Ratio, PiP)
                        Row(
                            modifier = Modifier.align(Alignment.CenterEnd),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val bottomRightSlots = listOf(
                                HudSlotPosition.BOTTOM_RIGHT_SLOT_1,
                                HudSlotPosition.BOTTOM_RIGHT_SLOT_2
                            )
                            bottomRightSlots.forEach { slotPos ->
                                val assignedItem = hudSlotAssignments[slotPos]
                                CustomizableHudSlotView(
                                    slotPosition = slotPos,
                                    assignedItem = assignedItem,
                                    isCustomizeMode = isHudCustomizeMode,
                                    isSelectedTargetSlot = selectedEmptySlot == slotPos,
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
                                        viewModel.removeHudSlotToRibbon(slotPos)
                                        selectedEmptySlot = slotPos
                                    },
                                    onSelectEmptySlot = {
                                        selectedEmptySlot = slotPos
                                    },
                                    onDropAtRootPosition = { rootPoint ->
                                        val targetSlot = hudSlotBounds.entries.firstOrNull { (_, rect) ->
                                            rect.inflate(18f).contains(rootPoint)
                                        }?.key
                                        val ribbonRect = ribbonContainerBounds
                                        when {
                                            targetSlot != null && targetSlot != slotPos -> {
                                                viewModel.swapOrMoveHudSlotToSlot(slotPos, targetSlot)
                                                selectedEmptySlot = null
                                            }
                                            ribbonRect != null && ribbonRect.inflate(28f).contains(rootPoint) -> {
                                                viewModel.removeHudSlotToRibbon(slotPos)
                                                selectedEmptySlot = slotPos
                                            }
                                            rootPoint.y < (hudSlotBounds[slotPos]?.top ?: 0f) - 48f -> {
                                                viewModel.removeHudSlotToRibbon(slotPos)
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
            modifier = Modifier.align(Alignment.CenterEnd)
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
                        onClose = { activeRightDrawer = ActiveRightDrawer.NONE }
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
                        onClose = { activeRightDrawer = ActiveRightDrawer.NONE }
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
                            isHudCustomizeMode = true
                            isRibbonExpanded = true
                            isHudVisible = true
                        },
                        onOpenDisplaySettings = { activeRightDrawer = ActiveRightDrawer.DISPLAY_SETTINGS },
                        onOpenPlaylists = { activeRightDrawer = ActiveRightDrawer.PLAYLISTS },
                        onLockInVault = {
                            val video = currentVideo
                            if (video != null) {
                                viewModel.moveVideosToPrivateVault(listOf(video.uri.toString()))
                                activeRightDrawer = ActiveRightDrawer.NONE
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
                        onClose = { activeRightDrawer = ActiveRightDrawer.NONE }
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
                        currentPositionMs = currentPosMs,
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
                        onClose = { activeRightDrawer = ActiveRightDrawer.NONE }
                    )
                }

                ActiveRightDrawer.NONE -> {}
            }
        }

        // 9. GLASS TOAST NOTIFICATION
        AnimatedVisibility(
            visible = toastMessage != null && !isSystemPipMode,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(onyxTheme.glassSurfaceColor)
                    .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(18.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = toastMessage ?: "",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = TextPrimary
                )
            }
        }

        // 10. CENTER MODALS
        when (activeModal) {
            ActivePlayerModal.SELECT_DECODER -> {
                SelectDecoderDialog(
                    activeDecoder = activeDecoder,
                    onSelectDecoder = { playerEngine.switchDecoder(it) },
                    onDismiss = { activeModal = ActivePlayerModal.NONE }
                )
            }
            ActivePlayerModal.PLAYBACK_SPEED -> {
                PlaybackSpeedDialog(
                    currentSpeed = playbackSpeed,
                    onSpeedChange = { playerEngine.setPlaybackSpeed(it) },
                    onDismiss = { activeModal = ActivePlayerModal.NONE }
                )
            }
            ActivePlayerModal.SLEEP_TIMER -> {
                SleepTimerDialog(
                    remainingSec = sleepTimerRemainingSec,
                    sleepAtEnd = sleepAtEndOfVideo,
                    onSelectMinutes = { mins, end -> playerEngine.startSleepTimer(mins, end) },
                    onDismiss = { activeModal = ActivePlayerModal.NONE }
                )
            }
            ActivePlayerModal.CUSTOMISE_RIBBON -> {
                CustomiseRibbonDialog(
                    pinnedItems = pinnedRibbonItems,
                    onToggleItem = { viewModel.togglePinnedRibbonItem(it) },
                    onMoveItem = { item, dir -> viewModel.movePinnedRibbonItem(item, dir) },
                    onDismiss = { activeModal = ActivePlayerModal.NONE }
                )
            }
            else -> {}
        }

        if (showNetworkStreamDialog) {
            UrlStreamDialog(
                onPlayStream = { url, title ->
                    viewModel.addAndPlayStreamUrl(url, title)
                },
                onDismiss = { showNetworkStreamDialog = false }
            )
        }
    }
    }
}

// ============================================================================
// SECTION 6: CUSTOM CAPSULE TIMELINE SCRUBBER WITH CENTERED VERTICAL PILL THUMB
// ============================================================================

@Composable
private fun OnyxCapsuleTimelineScrubber(
    currentPositionMs: Long,
    durationMs: Long,
    playedTrackColor: Color,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeDur = durationMs.coerceAtLeast(1L)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val liveFraction = (currentPositionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
    val displayFraction = if (isDragging) dragFraction else liveFraction
    val density = LocalDensity.current

    BoxWithConstraints(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .height(28.dp)
            .pointerInput(safeDur) {
                detectTapGestures { offset ->
                    val widthPx = size.width.toFloat().coerceAtLeast(1f)
                    val tapFrac = (offset.x / widthPx).coerceIn(0f, 1f)
                    onSeekTo((tapFrac * safeDur).toLong())
                }
            }
            .pointerInput(safeDur) {
                detectHorizontalDragGestures(
                    onDragStart = { startOffset ->
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        isDragging = true
                        dragFraction = (startOffset.x / widthPx).coerceIn(0f, 1f)
                        onSeekTo((dragFraction * safeDur).toLong())
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        dragFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                        onSeekTo((dragFraction * safeDur).toLong())
                    },
                    onDragEnd = {
                        isDragging = false
                    },
                    onDragCancel = {
                        isDragging = false
                    }
                )
            }
            .testTag("custom_capsule_scrubber")
    ) {
        val totalWidthDp = maxWidth
        val thumbWidthDp = 4.dp
        val thumbOffsetX = ((totalWidthDp - thumbWidthDp) * displayFraction).coerceAtLeast(0.dp)

        // 1. Unplayed Track: 6dp rounded capsule (3dp corner radius), White at 24% alpha
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.24f))
        ) {
            // 2. Played Fill Track: aligned inside the 6dp track
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(displayFraction)
                    .clip(RoundedCornerShape(3.dp))
                    .background(playedTrackColor)
            )
        }

        // 3. Thumb Indicator: Crisp vertical rounded pill bar (4.dp width x 18.dp height, 2.dp corner radius, pure #FFFFFF)
        // Strictly centered vertically across the 6dp track line so equal halves extend above and below the track
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = with(density) { thumbOffsetX.roundToPx() },
                        y = 0
                    )
                }
                .width(4.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White)
                .testTag("scrubber_vertical_pill_thumb")
        )
    }
}

// ============================================================================
// SECTION 7: INDEPENDENT FLOATING SMOKED-GLASS RIBBON CIRCLE BUTTON (38DP)
// ============================================================================

@Composable
private fun IndependentFloatingRibbonCircleButton(
    item: QuickActionItem,
    isActive: Boolean,
    playbackSpeed: Float,
    activeDecoderBadge: String,
    loopMode: LoopMode,
    isMuted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(
                if (isActive) Color(0xE62E2E38)
                else Color(0xCC16161B) // #16161B at 80% alpha
            )
            .border(
                width = 0.7.dp,
                color = if (isActive) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.16f),
                shape = CircleShape
            )
            .clickable(onClick = onClick)
    ) {
        when (item) {
            QuickActionItem.SPEED -> {
                Text(
                    text = String.format(Locale.US, "%.1fx", playbackSpeed),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = Color.White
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
                    tint = if (isActive) Color.White else Color(0xFFE2E2EA),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

// ============================================================================
// SECTION 8: INTERACTIVE HUD SLOT VIEW WITH (-) REMOVE BADGE, (+) PLACEHOLDER & 1:1 DRAG
// ============================================================================

@Composable
private fun CustomizableHudSlotView(
    slotPosition: HudSlotPosition,
    assignedItem: QuickActionItem?,
    isCustomizeMode: Boolean,
    isSelectedTargetSlot: Boolean,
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
    onDropAtRootPosition: (Offset) -> Unit = {}
) {
    val testTagName = when (assignedItem) {
        QuickActionItem.AUDIO_TRACK -> "audio_tracks_button"
        QuickActionItem.SUBTITLES -> "subtitle_tracks_button"
        QuickActionItem.DECODER_BADGE -> "decoder_badge_button"
        QuickActionItem.SCREEN_LOCK -> "lock_screen_button"
        QuickActionItem.ASPECT_RATIO -> "aspect_ratio_button"
        QuickActionItem.PIP_MODE -> "pip_button"
        null -> "empty_hud_slot_${slotPosition.name.lowercase()}"
        else -> "hud_slot_${assignedItem.id}"
    }

    var slotBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    var dragOffset by remember(slotPosition, assignedItem, isCustomizeMode) { mutableStateOf(Offset.Zero) }
    var isDraggingSlot by remember(slotPosition, assignedItem, isCustomizeMode) { mutableStateOf(false) }

    if (assignedItem == null) {
        // Empty slot: show dashed/bordered placeholder (+) in Customize Mode, or invisible fixed-size spacer in normal mode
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
                    .clip(CircleShape)
                    .background(
                        if (isSelectedTargetSlot) Color.White.copy(alpha = 0.18f)
                        else Color(0x99141418)
                    )
                    .border(
                        width = if (isSelectedTargetSlot) 1.4.dp else 1.dp,
                        color = if (isSelectedTargetSlot) NocturneEmerald else Color.White.copy(alpha = 0.35f),
                        shape = CircleShape
                    )
                    .clickable(onClick = onSelectEmptySlot)
                    .testTag(testTagName)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Empty HUD Slot — Tap Ribbon Item to Fill",
                    tint = if (isSelectedTargetSlot) NocturneEmerald else Color.White.copy(alpha = 0.75f),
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
            .padding(horizontal = 1.dp)
            .zIndex(if (isDraggingSlot) 15f else 0f)
            .onGloballyPositioned { coords ->
                val rect = coords.boundsInRoot()
                slotBoundsInRoot = rect
                onBoundsChanged(rect)
            }
            .graphicsLayer {
                translationX = dragOffset.x
                translationY = dragOffset.y
                scaleX = if (isDraggingSlot) 1.18f else 1f
                scaleY = if (isDraggingSlot) 1.18f else 1f
            }
            .then(
                if (isCustomizeMode) {
                    Modifier.pointerInput(slotPosition, assignedItem) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startPos = down.position
                            val touchSlopPx = viewConfiguration.touchSlop.coerceAtLeast(14f)
                            var movedBeforeHold = false
                            val releasedEarly = withTimeoutOrNull(1800L) {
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
            // Section 6: Frameless bold white text (14.sp, FontWeight.Bold, #FFFFFF) with same hit-target size (buttonSize) as Audio/Subtitle/⋮
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(buttonSize)
                    .clip(CircleShape)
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
                    .clip(CircleShape)
                    .clickable {
                        if (isCustomizeMode) onRemoveToRibbon() else onExecuteItem(assignedItem)
                    }
                    .testTag(testTagName)
            ) {
                Text(
                    text = String.format(Locale.US, "%.1fx", playbackSpeed),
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

        // Section 8.2: Small red/accent (-) circle badge (16dp) at the top-right corner of every active customizable HUD slot
        if (isCustomizeMode) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(NocturneCoral)
                    .border(1.dp, OledBlack, CircleShape)
                    .clickable(onClick = onRemoveToRibbon)
                    .testTag("remove_hud_slot_${slotPosition.name.lowercase()}")
            ) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = "Move ${assignedItem.label} to Ribbon",
                    tint = Color.White,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
    }
}

@Composable
private fun LiveSubtitleOverlayCueBox(
    text: String,
    customization: SubtitleCustomization
) {
    val textColor = Color(customization.textColorHex)
    val bgAlpha = customization.backgroundOpacity.coerceIn(0f, 0.90f)

    val boxModifier = when (customization.borderStyle) {
        SubtitleBorderStyle.GLASS_PILL -> {
            Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF0A0A10).copy(alpha = bgAlpha))
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                .padding(horizontal = 16.dp, vertical = 8.dp)
        }
        SubtitleBorderStyle.CRISP_OUTLINE -> {
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = bgAlpha * 0.6f))
                .border(1.5.dp, textColor.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                .padding(horizontal = 14.dp, vertical = 6.dp)
        }
        SubtitleBorderStyle.DROP_SHADOW,
        SubtitleBorderStyle.NONE -> {
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (customization.borderStyle == SubtitleBorderStyle.NONE) {
                        Color.Transparent
                    } else {
                        Color.Black.copy(alpha = bgAlpha * 0.35f)
                    }
                )
                .padding(horizontal = 12.dp, vertical = 4.dp)
        }
    }

    val shadow = when (customization.borderStyle) {
        SubtitleBorderStyle.DROP_SHADOW,
        SubtitleBorderStyle.CRISP_OUTLINE -> Shadow(
            color = Color.Black,
            offset = Offset(2f, 2f),
            blurRadius = 6f
        )
        else -> null
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = boxModifier.testTag("live_subtitle_overlay_box")
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = if (customization.isBold) FontWeight.Bold else FontWeight.Normal,
                fontSize = customization.fontSizeSp.sp,
                color = textColor,
                shadow = shadow,
                textAlign = TextAlign.Center
            )
        )
    }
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
