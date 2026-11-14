package com.example.ui.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.BatteryManager
import android.os.Build
import android.util.Rational
import android.view.SurfaceView
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.AspectRatioMode
import com.example.model.DefaultOrientationOption
import com.example.model.HudAutoHideDelay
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
import com.example.ui.theme.NocturneAmber
import com.example.ui.theme.NocturneBorder
import com.example.ui.theme.NocturneBorderHighlight
import com.example.ui.theme.NocturneCyan
import com.example.ui.theme.NocturneEmerald
import com.example.ui.theme.NocturneGlassStrong
import com.example.ui.theme.NocturneGlassSurface
import com.example.ui.theme.NocturneViolet
import com.example.ui.theme.OledBlack
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun NocturnePlayerScreen(
    viewModel: NocturneViewModel,
    onBackToLibrary: () -> Unit
) {
    val context = LocalContext.current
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
    var showAbControls by remember { mutableStateOf(false) }
    var activeModal by remember { mutableStateOf(ActivePlayerModal.NONE) }
    var activeRightDrawer by remember { mutableStateOf(ActiveRightDrawer.NONE) }
    var showNetworkStreamDialog by remember { mutableStateOf(false) }
    var lastBackPressTimeMs by remember { mutableLongStateOf(0L) }

    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var zoomOffsetX by remember { mutableFloatStateOf(0f) }
    var zoomOffsetY by remember { mutableFloatStateOf(0f) }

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

    // Dynamic HUD Auto-Hide based on gestureConfig.hudAutoHideDelay
    LaunchedEffect(
        isHudVisible,
        isPlaying,
        isRibbonExpanded,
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
        }
    }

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
                // Audio-Only Mode OLED Visualizer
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

        // 2. SUB-ZERO NIGHT DIMMER + DISPLAY COLOR CALIBRATION OVERLAY
        val subZeroAlpha = if (virtualBrightness < 0f) {
            (-virtualBrightness * 1.5f).coerceIn(0f, 0.78f)
        } else 0f

        val brightnessFilterAlpha = if (displaySettings.brightnessOffset < 0f) {
            (-displaySettings.brightnessOffset / 80f).coerceIn(0f, 0.6f)
        } else 0f

        val warmthAlpha = (displaySettings.warmthTint / 220f).coerceIn(0f, 0.42f) +
            if (isNightMode) 0.25f else 0f

        if (subZeroAlpha > 0f || brightnessFilterAlpha > 0f || warmthAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Color(
                            red = if (warmthAlpha > 0f) 0.14f else 0f,
                            green = if (warmthAlpha > 0f) 0.05f else 0f,
                            blue = 0f,
                            alpha = (subZeroAlpha + brightnessFilterAlpha + warmthAlpha).coerceIn(0f, 0.85f)
                        )
                    )
            )
        }

        // 3. LIVE 60FPS BUILT-IN SUBTITLE OVERLAY LAYER
        AnimatedVisibility(
            visible = subtitlesEnabled && !activeSubtitleText.isNullOrBlank(),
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
                } else {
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
            visible = isLocked && showLockedPadlock,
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
                    .background(NocturneGlassStrong)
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

        // 5B. STAGE 3 LIVE DECODER & FRAME RATE DEBUG OVERLAY (TOP-LEFT TECHNICAL HUD)
        AnimatedVisibility(
            visible = globalSettings.liveDecoderDebugOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(
                    top = if (isHudVisible && !isLocked) 114.dp else 14.dp,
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
            visible = pendingResumePromptPosMs != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = if (isHudVisible && !isLocked) 114.dp else 18.dp)
        ) {
            val resumeMs = pendingResumePromptPosMs ?: 0L
            AskEveryTimeResumeBanner(
                positionMs = resumeMs,
                onConfirmResume = { playerEngine.confirmResumeFromPrompt() },
                onStartOver = { playerEngine.dismissResumePromptAndStartOver() }
            )
        }

        // 6. TOP GRADIENT GLASS BAR + EXPANDABLE QUICK-ACTION RIBBON
        AnimatedVisibility(
            visible = isHudVisible && !isLocked,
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
                                OledBlack.copy(alpha = hudAlpha * 0.52f),
                                Color.Transparent
                            )
                        )
                    )
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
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

                    // Clean Top-Left Video Title ONLY (single line with ellipsis, 16sp, SemiBold)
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

                    // Audio Track Right Drawer Trigger
                    IconButton(
                        onClick = {
                            activeRightDrawer = if (activeRightDrawer == ActiveRightDrawer.AUDIO_TRACK) {
                                ActiveRightDrawer.NONE
                            } else {
                                ActiveRightDrawer.AUDIO_TRACK
                            }
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("audio_tracks_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = "Audio Tracks",
                            tint = if (activeRightDrawer == ActiveRightDrawer.AUDIO_TRACK || virtualVolume > 1f) {
                                Color.White
                            } else {
                                Color(0xFFD0D0D6)
                            },
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Subtitle Right Drawer Trigger
                    IconButton(
                        onClick = {
                            activeRightDrawer = if (activeRightDrawer == ActiveRightDrawer.SUBTITLE) {
                                ActiveRightDrawer.NONE
                            } else {
                                ActiveRightDrawer.SUBTITLE
                            }
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("subtitle_tracks_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Subtitles,
                            contentDescription = "Subtitles",
                            tint = if (activeRightDrawer == ActiveRightDrawer.SUBTITLE || subtitlesEnabled) {
                                TextPrimary
                            } else {
                                TextSecondary
                            },
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Tappable Decoder Badge ([HW+] / [HW] / [SW])
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF1F1F26))
                            .border(0.8.dp, Color(0xFF383842), RoundedCornerShape(8.dp))
                            .clickable { activeModal = ActivePlayerModal.SELECT_DECODER }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                            .testTag("decoder_badge_button")
                    ) {
                        Text(
                            text = activeDecoder.badge,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = TextPrimary
                        )
                    }

                    // 3-Dots (⋮) Power Grid Popover Trigger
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

                // INLINE SLIDING SINGLE-LINE QUICK-ACTION RIBBON (36dp height)
                if (displaySettings.showQuickShortcutsRibbon) {
                    Spacer(modifier = Modifier.height(6.dp))

                    val handleRibbonAction: (QuickActionItem) -> Unit = { action ->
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
                            QuickActionItem.CUSTOMISE_ITEMS -> activeModal = ActivePlayerModal.CUSTOMISE_RIBBON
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
                        }
                    }

                    val enabledRibbonTools = remember(pinnedRibbonItems) {
                        pinnedRibbonItems.filter { it != QuickActionItem.CUSTOMISE_ITEMS }
                    }
                    val visibleTools = if (isRibbonExpanded) enabledRibbonTools else enabledRibbonTools.take(5)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .padding(start = 6.dp)
                            .clip(CircleShape)
                            .background(Color(0xD9121216))
                            .border(0.8.dp, Color(0xFF282830), CircleShape)
                            .animateContentSize(
                                animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
                            )
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        visibleTools.forEach { item ->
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
                                eqEnabled = eqEnabled
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isActive) Color(0xFF2C2C34)
                                        else Color(0xFF1A1A20)
                                    )
                                    .border(
                                        width = 0.7.dp,
                                        color = if (isActive) Color.White.copy(alpha = 0.55f) else Color(0xFF2C2C34),
                                        shape = CircleShape
                                    )
                                    .clickable { handleRibbonAction(item) }
                                    .padding(horizontal = if (isRibbonExpanded) 11.dp else 10.dp)
                                    .testTag(
                                        if (isRibbonExpanded) "ribbon_expanded_${item.id}"
                                        else "ribbon_collapsed_${item.id}"
                                    )
                            ) {
                                if (item == QuickActionItem.SPEED && !isRibbonExpanded) {
                                    Text(
                                        text = String.format(Locale.US, "%.1fX", playbackSpeed),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (isActive) Color.White else Color(0xFFD8D8E0)
                                    )
                                } else {
                                    Icon(
                                        imageVector = iconForQuickAction(item, loopMode, isMuted),
                                        contentDescription = item.label,
                                        tint = if (isActive) Color.White else Color(0xFFD8D8E0),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    if (isRibbonExpanded) {
                                        Text(
                                            text = if (item == QuickActionItem.SPEED) {
                                                String.format(Locale.US, "%.1fx", playbackSpeed)
                                            } else {
                                                item.label
                                            },
                                            fontFamily = SpaceGroteskFontFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 11.sp,
                                            color = if (isActive) Color.White else Color(0xFFD0D0D8),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        if (isRibbonExpanded) {
                            // "Customize" Pill inside inline expanded ribbon
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF24242C))
                                    .border(0.7.dp, Color(0xFF3A3A44), CircleShape)
                                    .clickable { activeModal = ActivePlayerModal.CUSTOMISE_RIBBON }
                                    .padding(horizontal = 11.dp)
                                    .testTag("ribbon_expanded_customise")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = "Customize Ribbon",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Customize",
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.sp,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }

                            // Collapse `<` chevron button at the end
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF22222A))
                                    .border(0.7.dp, Color(0xFF34343E), CircleShape)
                                    .clickable { isRibbonExpanded = false }
                                    .testTag("ribbon_collapse_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ChevronLeft,
                                    contentDescription = "Collapse Quick Tools",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            // Expand `>` chevron button
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF22222A))
                                    .border(0.7.dp, Color(0xFF34343E), CircleShape)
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
        AnimatedVisibility(
            visible = isHudVisible && !isLocked,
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
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                val safeDur = durationMs.coerceAtLeast(1L)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = formatDuration(currentPosMs),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = TextPrimary
                    )

                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp)
                    ) {
                        val sliderFraction = (currentPosMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
                        Slider(
                            value = currentPosMs.toFloat().coerceIn(0f, safeDur.toFloat()),
                            onValueChange = { playerEngine.seekTo(it.toLong()) },
                            valueRange = 0f..safeDur.toFloat(),
                            thumb = {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            },
                            track = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.22f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(sliderFraction)
                                            .height(3.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp)
                        )
                    }

                    val rightTimeText = if (displaySettings.showRemainingTimeOnTimeline) {
                        formatDuration((safeDur - currentPosMs).coerceAtLeast(0L), prefixNegative = true)
                    } else {
                        formatDuration(safeDur)
                    }
                    Text(
                        text = rightTimeText,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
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

                // SCALED-DOWN TRANSPORT CONTROLS (25% smaller: 52dp Play/Pause, 38dp Prev/Next, 36dp side buttons)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (globalSettings.showScreenLockButton) {
                        IconButton(
                            onClick = {
                                isLocked = true
                                isHudVisible = false
                                showLockedPadlock = true
                                activeRightDrawer = ActiveRightDrawer.NONE
                                playerEngine.showGlassToast("Screen Locked")
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("lock_screen_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.LockOpen,
                                contentDescription = "Lock Controls",
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.size(36.dp))
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        IconButton(
                            onClick = { playerEngine.playPrevious() },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(0.6.dp, Color.White.copy(alpha = 0.14f), CircleShape)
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
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable { playerEngine.togglePlayPause() }
                                .testTag("play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = OledBlack,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        IconButton(
                            onClick = { playerEngine.playNext() },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(0.6.dp, Color.White.copy(alpha = 0.14f), CircleShape)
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

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = { playerEngine.cycleAspectRatio() },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("aspect_ratio_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AspectRatio,
                                contentDescription = "Aspect Ratio (${aspectRatioMode.label})",
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                val activity = context as? Activity
                                if (activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    try {
                                        val rational = Rational(
                                            videoWidth.coerceIn(100, 3840),
                                            videoHeight.coerceIn(100, 2160)
                                        )
                                        val params = PictureInPictureParams.Builder()
                                            .setAspectRatio(rational)
                                            .build()
                                        activity.enterPictureInPictureMode(params)
                                    } catch (_: Exception) {
                                        viewModel.toggleBackgroundPlay()
                                        onBackToLibrary()
                                    }
                                } else {
                                    onBackToLibrary()
                                }
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("pip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureInPictureAlt,
                                contentDescription = "Picture in Picture",
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // 8. RIGHT-SIDE FROSTED GLASS DRAWERS & TOP-RIGHT COMPACT POPOVER MENU
        AnimatedVisibility(
            visible = activeRightDrawer != ActiveRightDrawer.NONE && !isLocked,
            enter = slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
            ) + fadeIn(spring(dampingRatio = 0.82f, stiffness = 380f)),
            exit = slideOutHorizontally(
                targetOffsetX = { it },
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
            ) + fadeOut(spring(dampingRatio = 0.82f, stiffness = 380f)),
            modifier = Modifier.align(
                if (activeRightDrawer == ActiveRightDrawer.MORE_POWER_GRID) Alignment.TopEnd
                else Alignment.CenterEnd
            )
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
                            activeModal = ActivePlayerModal.CUSTOMISE_RIBBON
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
            visible = toastMessage != null,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(NocturneGlassStrong)
                    .border(1.dp, NocturneCyan.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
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

        // 10. CENTER MODALS (SELECT DECODER, SPEED, SLEEP TIMER, CUSTOMISE RIBBON, NETWORK STREAM)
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

private fun readBatteryPercentage(context: Context): Int {
    return try {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 1..100 } ?: 96
    } catch (_: Exception) {
        96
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
    eqEnabled: Boolean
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
            text = "NOCTURNE TELEMETRY [$decoderBadge]",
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

