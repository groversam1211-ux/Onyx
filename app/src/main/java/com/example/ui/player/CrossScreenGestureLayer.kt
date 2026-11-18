package com.example.ui.player

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CenterDoubleTapAction
import com.example.model.GestureCustomizationConfig
import com.example.model.GestureState
import com.example.model.IndicatorSideLayout
import com.example.model.LongPressAction
import com.example.model.PlayerControlsTheme
import com.example.model.SingleTapAction
import com.example.model.formatDeltaMs
import com.example.model.formatDuration
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneAmber
import com.example.ui.theme.NocturneBorderHighlight
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.NocturneCyan
import com.example.ui.theme.NocturneGlassStrong
import com.example.ui.theme.NocturneViolet
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun CrossScreenGestureLayer(
    isLocked: Boolean,
    isPlaying: Boolean,
    isRibbonZoneActive: Boolean = false,
    isRibbonExpanded: Boolean = false,
    collapsedRibbonMaxWidthPx: Float = 0f,
    isAnyOverlayMenuOpen: Boolean = false,
    lastOverlayDismissRealtimeMsExternal: Long = 0L,
    onDismissOverlayMenu: () -> Unit = {},
    currentPositionMs: Long = 0L,
    currentPositionMsProvider: () -> Long = { currentPositionMs },
    durationMs: Long,
    virtualVolume: Float,
    isBoostEnabled: Boolean,
    virtualBrightness: Float,
    gestureConfig: GestureCustomizationConfig,
    playerControlsTheme: PlayerControlsTheme = PlayerControlsTheme.DEFAULT_ONYX_CLASSIC,
    accentColor: Color = Color.White,
    quickZoomEnabled: Boolean = true,
    zoomScale: Float,
    zoomOffsetX: Float,
    zoomOffsetY: Float,
    onZoomChange: (scale: Float, offsetX: Float, offsetY: Float) -> Unit,
    onResetZoom: () -> Unit,
    onToggleFitCropZoom: () -> Unit,
    onQuickLockScreen: () -> Unit,
    onSingleTapHudToggle: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekRelative: (Long) -> Unit,
    onScrubStart: (Long) -> Unit = {},
    onScrubMove: (Long, Boolean) -> Unit = { pos, _ -> onSeekTo(pos) },
    onScrubEnd: (Long) -> Unit = { pos -> onSeekTo(pos) },
    onVolumeChange: (Float) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onSpeedHoldChange: (Boolean, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val currentPosProviderState by rememberUpdatedState(currentPositionMsProvider)
    val durationState by rememberUpdatedState(durationMs)
    val virtualVolState by rememberUpdatedState(virtualVolume)
    val virtualBrightState by rememberUpdatedState(virtualBrightness)
    val isBoostState by rememberUpdatedState(isBoostEnabled)
    val configState by rememberUpdatedState(gestureConfig)
    val quickZoomState by rememberUpdatedState(quickZoomEnabled)
    val zoomScaleState by rememberUpdatedState(zoomScale)
    val zoomOffsetXState by rememberUpdatedState(zoomOffsetX)
    val zoomOffsetYState by rememberUpdatedState(zoomOffsetY)
    val isRibbonZoneActiveState by rememberUpdatedState(isRibbonZoneActive)
    val isRibbonExpandedState by rememberUpdatedState(isRibbonExpanded)
    val collapsedRibbonMaxWidthPxState by rememberUpdatedState(collapsedRibbonMaxWidthPx)
    val isAnyOverlayMenuOpenState by rememberUpdatedState(isAnyOverlayMenuOpen)
    val lastOverlayDismissExternalState by rememberUpdatedState(lastOverlayDismissRealtimeMsExternal)
    val onDismissOverlayMenuState by rememberUpdatedState(onDismissOverlayMenu)

    var activeGesture by remember { mutableStateOf(GestureState.IDLE) }
    var seekStartPosMs by remember { mutableLongStateOf(0L) }
    var seekTargetPosMs by remember { mutableLongStateOf(0L) }
    var seekDeltaMs by remember { mutableLongStateOf(0L) }

    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapSide by remember { mutableIntStateOf(0) } // -1 Left, 0 Center, 1 Right
    var lastTapPosition by remember { mutableStateOf(Offset.Zero) }
    var lastTapClosedOverlay by remember { mutableStateOf(false) }
    var lastOverlayDismissRealtimeMs by remember { mutableLongStateOf(0L) }
    var singleTapJob by remember { mutableStateOf<Job?>(null) }
    var rippleCleanupJob by remember { mutableStateOf<Job?>(null) }
    var centerBadgeJob by remember { mutableStateOf<Job?>(null) }

    var accumulatedSkipSec by remember { mutableIntStateOf(0) }
    var showLeftRipple by remember { mutableStateOf(false) }
    var showRightRipple by remember { mutableStateOf(false) }
    var showCenterPlayPauseBadge by remember { mutableStateOf(false) }
    var showZoomPill by remember { mutableStateOf(false) }
    var zoomPillHideJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(virtualBrightness) {
        val activity = context as? Activity ?: return@LaunchedEffect
        val lp = activity.window.attributes
        val brightnessPercent = (virtualBrightness * 100f).coerceIn(0f, 100f)
        lp.screenBrightness = (0.01f + (brightnessPercent / 100f) * 0.99f).coerceIn(0.01f, 1.0f)
        activity.window.attributes = lp
    }

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            val activity = context as? Activity
            activity?.window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                win.attributes = lp
            }
        }
    }

    val edgeHorizontalPx = with(density) { 28.dp.toPx() }
    val edgeVerticalPx = with(density) { 36.dp.toPx() }
    val ribbonZoneTopPx = with(density) { 56.dp.toPx() }
    val ribbonZoneBottomPx = with(density) { 124.dp.toPx() }
    val defaultCollapsedRightPx = with(density) { 340.dp.toPx() }
    val touchSlopPx = with(density) { 10.dp.toPx() }
    val maxDoubleTapDistancePx = with(density) { 42.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(isLocked) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val screenW = size.width.toFloat().coerceAtLeast(1f)
                    val screenH = size.height.toFloat().coerceAtLeast(1f)
                    val startX = down.position.x
                    val startY = down.position.y

                    val activeRibbonRightLimitPx = if (isRibbonExpandedState) {
                        screenW
                    } else if (collapsedRibbonMaxWidthPxState > 0f) {
                        collapsedRibbonMaxWidthPxState
                    } else {
                        defaultCollapsedRightPx
                    }

                    if (
                        !isLocked &&
                        isRibbonZoneActiveState &&
                        startY in ribbonZoneTopPx..ribbonZoneBottomPx &&
                        startX <= activeRibbonRightLimitPx
                    ) {
                        return@awaitEachGesture
                    }

                    if (isLocked) {
                        var movedTooMuch = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull() ?: break
                            if (!change.pressed) {
                                if (!movedTooMuch) onSingleTapHudToggle()
                                break
                            }
                            if ((change.position - down.position).getDistance() > touchSlopPx * 1.5f) {
                                movedTooMuch = true
                            }
                        }
                        return@awaitEachGesture
                    }

                    val isInsideSafeZone = startX in edgeHorizontalPx..(screenW - edgeHorizontalPx) &&
                        startY in edgeVerticalPx..(screenH - edgeVerticalPx)

                    var state = GestureState.IDLE
                    var totalDx = 0f
                    var totalDy = 0f
                    var scrubPositionFloat = currentPosProviderState().toFloat()
                    var lastPreviewSeekRealtimeMs = 0L
                    var localVirtualVol = virtualVolState
                    var localVirtualBright = virtualBrightState
                    var localScale = zoomScaleState
                    var localOffX = zoomOffsetXState
                    var localOffY = zoomOffsetYState
                    var prevPinchDist = 0f
                    var prevCentroid: Offset? = null
                    var isOneFingerQuickZoom = false
                    var initialQuickZoomScale = localScale

                    val longPressJob = scope.launch {
                        delay(400L)
                        if (state == GestureState.IDLE && isInsideSafeZone) {
                            val cfg = configState
                            when (cfg.longPressAction) {
                                LongPressAction.SPEED_FF -> {
                                    state = GestureState.LONG_PRESS_SPEED
                                    activeGesture = GestureState.LONG_PRESS_SPEED
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSpeedHoldChange(true, cfg.longPressSpeedMultiplier)
                                }
                                LongPressAction.QUICK_LOCK -> {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onQuickLockScreen()
                                }
                                LongPressAction.DISABLED -> {
                                    if (quickZoomState) {
                                        isOneFingerQuickZoom = true
                                        initialQuickZoomScale = localScale
                                        state = GestureState.ZOOM_PAN
                                        activeGesture = GestureState.ZOOM_PAN
                                        showZoomPill = true
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                }
                            }
                        }
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val pressedChanges = event.changes.filter { it.pressed }
                            if (pressedChanges.isEmpty()) {
                                break
                            }

                            val cfg = configState

                            // 1. Two-Finger Pinch-to-Zoom & Pan
                            if (pressedChanges.size >= 2 && (cfg.pinchZoomPanEnabled || quickZoomState)) {
                                longPressJob.cancel()
                                if (state == GestureState.LONG_PRESS_SPEED) {
                                    onSpeedHoldChange(false, cfg.longPressSpeedMultiplier)
                                }
                                state = GestureState.ZOOM_PAN
                                activeGesture = GestureState.ZOOM_PAN
                                showZoomPill = true
                                zoomPillHideJob?.cancel()

                                val p1 = pressedChanges[0].position
                                val p2 = pressedChanges[1].position
                                val dist = hypot(p2.x - p1.x, p2.y - p1.y).coerceAtLeast(1f)
                                val centroid = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f)

                                if (prevPinchDist > 0f && prevCentroid != null) {
                                    val zoomFactor = dist / prevPinchDist
                                    val rawScale = (localScale * zoomFactor).coerceIn(0.5f, 3.0f)
                                    localScale = if (abs(rawScale - 1.0f) < 0.03f) 1.0f else rawScale

                                    val panDelta = centroid - prevCentroid!!
                                    if (localScale > 1.0f) {
                                        val maxPanX = (screenW * (localScale - 1f)) * 0.5f
                                        val maxPanY = (screenH * (localScale - 1f)) * 0.5f
                                        localOffX = (localOffX + panDelta.x).coerceIn(-maxPanX, maxPanX)
                                        localOffY = (localOffY + panDelta.y).coerceIn(-maxPanY, maxPanY)
                                    } else {
                                        localOffX = 0f
                                        localOffY = 0f
                                    }
                                    onZoomChange(localScale, localOffX, localOffY)
                                }
                                prevPinchDist = dist
                                prevCentroid = centroid
                                pressedChanges.forEach { it.consume() }
                                continue
                            }

                            val change = pressedChanges.first()
                            val delta = change.positionChange()
                            totalDx += delta.x
                            totalDy += delta.y

                            if (state == GestureState.IDLE) {
                                if (!isInsideSafeZone) {
                                    continue
                                }
                                val totalDist = hypot(totalDx, totalDy)
                                if (totalDist > touchSlopPx) {
                                    longPressJob.cancel()
                                    if (abs(totalDx) > abs(totalDy) * 1.2f && cfg.horizontalSeekEnabled) {
                                        state = GestureState.HORIZONTAL_SEEK
                                        activeGesture = GestureState.HORIZONTAL_SEEK
                                        val initialPos = currentPosProviderState()
                                        seekStartPosMs = initialPos
                                        seekTargetPosMs = initialPos
                                        scrubPositionFloat = initialPos.toFloat()
                                        seekDeltaMs = 0L
                                        lastPreviewSeekRealtimeMs = android.os.SystemClock.elapsedRealtime()
                                        onScrubStart(initialPos)
                                        totalDx = 0f
                                    } else if (abs(totalDy) > abs(totalDx) * 1.2f) {
                                        if (startX > screenW * 0.5f && cfg.volumeSwipeEnabled) {
                                            state = GestureState.VERTICAL_VOLUME
                                            activeGesture = GestureState.VERTICAL_VOLUME
                                            if (virtualVolState <= 1.0f) {
                                                try {
                                                    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                                                    val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                                    val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                                    val currentSystemPercent = (curVol.toFloat() / maxVol.toFloat()) * 100f
                                                    localVirtualVol = (currentSystemPercent / 100f).coerceIn(0f, 1f)
                                                    onVolumeChange(localVirtualVol)
                                                } catch (_: Exception) {
                                                    localVirtualVol = virtualVolState
                                                }
                                            } else {
                                                localVirtualVol = virtualVolState
                                            }
                                        } else if (startX <= screenW * 0.5f && cfg.brightnessSwipeEnabled) {
                                            state = GestureState.VERTICAL_BRIGHTNESS
                                            activeGesture = GestureState.VERTICAL_BRIGHTNESS
                                            localVirtualBright = virtualBrightState
                                        }
                                        totalDy = 0f
                                    }
                                }
                            }

                            val sensitivityScale = (cfg.swipeSensitivityPercent / 100f).coerceIn(0.5f, 2.0f)
                            val verticalDivisor = (screenH * (0.60f / sensitivityScale)).coerceAtLeast(80f)

                            when (state) {
                                GestureState.HORIZONTAL_SEEK -> {
                                    change.consume()
                                    val safeDur = durationState.coerceAtLeast(1_000L)
                                    val msPerPixel = cfg.horizontalScrubSensitivity.fullSwipeDurationMs.toFloat() / screenW
                                    scrubPositionFloat = (scrubPositionFloat + delta.x * msPerPixel).coerceIn(0f, safeDur.toFloat())
                                    val clampedTarget = scrubPositionFloat.toLong().coerceIn(0L, safeDur)
                                    seekTargetPosMs = clampedTarget
                                    seekDeltaMs = clampedTarget - seekStartPosMs
                                    onScrubMove(clampedTarget, false)
                                }

                                GestureState.VERTICAL_VOLUME -> {
                                    change.consume()
                                    val deltaPercent = -delta.y / verticalDivisor
                                    val maxVol = if (isBoostState) 2.0f else 1.0f
                                    val prevOver100 = localVirtualVol > 1.0f
                                    localVirtualVol = (localVirtualVol + deltaPercent).coerceIn(0f, maxVol)
                                    val nowOver100 = localVirtualVol > 1.0f
                                    if (!prevOver100 && nowOver100) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onVolumeChange(localVirtualVol)
                                }

                                GestureState.VERTICAL_BRIGHTNESS -> {
                                    change.consume()
                                    val deltaBright = -delta.y / verticalDivisor
                                    localVirtualBright = (localVirtualBright + deltaBright).coerceIn(0f, 1.0f)
                                    onBrightnessChange(localVirtualBright)
                                }

                                GestureState.LONG_PRESS_SPEED -> {
                                    change.consume()
                                    if (quickZoomState && abs(delta.y) > 0.5f) {
                                        val zoomDelta = (-delta.y / screenH) * 1.8f
                                        localScale = (localScale + zoomDelta).coerceIn(1.0f, 3.0f)
                                        onZoomChange(localScale, localOffX, localOffY)
                                    }
                                }

                                GestureState.ZOOM_PAN -> {
                                    if (isOneFingerQuickZoom) {
                                        change.consume()
                                        val zoomDelta = (-delta.y / screenH) * 2.0f
                                        localScale = (localScale + zoomDelta).coerceIn(0.8f, 3.0f)
                                        onZoomChange(localScale, localOffX, localOffY)
                                    }
                                }

                                else -> {}
                            }
                        }
                    } finally {
                        longPressJob.cancel()
                    }

                    val cfg = configState
                    when (state) {
                        GestureState.LONG_PRESS_SPEED -> {
                            onSpeedHoldChange(false, cfg.longPressSpeedMultiplier)
                            if (quickZoomState && abs(localScale - 1.0f) > 0.02f) {
                                onResetZoom()
                            }
                            activeGesture = GestureState.IDLE
                        }

                        GestureState.HORIZONTAL_SEEK -> {
                            onScrubEnd(seekTargetPosMs)
                            activeGesture = GestureState.IDLE
                        }

                        GestureState.VERTICAL_VOLUME,
                        GestureState.VERTICAL_BRIGHTNESS -> {
                            activeGesture = GestureState.IDLE
                        }

                        GestureState.ZOOM_PAN -> {
                            if (isOneFingerQuickZoom) {
                                onZoomChange(initialQuickZoomScale, 0f, 0f)
                            }
                            activeGesture = GestureState.IDLE
                            zoomPillHideJob?.cancel()
                            showZoomPill = false
                        }

                        GestureState.IDLE -> {
                            val nowRealtimeMs = android.os.SystemClock.elapsedRealtime()

                            // Point 3.1: Clean Separation When Any Menu/Sheet Is Open
                            if (isAnyOverlayMenuOpenState) {
                                singleTapJob?.cancel()
                                lastTapTimeMs = 0L
                                lastTapClosedOverlay = true
                                lastOverlayDismissRealtimeMs = nowRealtimeMs
                                onDismissOverlayMenuState()
                            } else {
                                val effectiveLastDismissMs = maxOf(
                                    lastOverlayDismissRealtimeMs,
                                    lastOverlayDismissExternalState
                                )
                                val withinDismissCooldown = (nowRealtimeMs - effectiveLastDismissMs) < 350L

                                val tapSide = when {
                                    startX < screenW * 0.35f -> -1
                                    startX > screenW * 0.65f -> 1
                                    else -> 0
                                }

                                val skipSec = cfg.doubleTapSkipSec
                                val isRippleActiveOnSameSide =
                                    (tapSide == -1 && showLeftRipple) || (tapSide == 1 && showRightRipple)

                                if (isRippleActiveOnSameSide && cfg.doubleTapLeftRightSeekEnabled && !withinDismissCooldown) {
                                    // Point 3.2: If a double-tap seek ripple is currently active on the Left or Right side,
                                    // an additional single tap on that same side within 650ms adds another 10s (+20s, +30s, etc.)
                                    // and resets the ripple timer.
                                    singleTapJob?.cancel()
                                    lastTapTimeMs = nowRealtimeMs
                                    lastTapSide = tapSide
                                    lastTapPosition = Offset(startX, startY)
                                    if (tapSide == -1) {
                                        accumulatedSkipSec -= skipSec
                                        showLeftRipple = true
                                        showRightRipple = false
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSeekRelative(-skipSec * 1_000L)
                                        rippleCleanupJob?.cancel()
                                        rippleCleanupJob = scope.launch {
                                            delay(650L)
                                            showLeftRipple = false
                                            accumulatedSkipSec = 0
                                        }
                                    } else {
                                        accumulatedSkipSec += skipSec
                                        showRightRipple = true
                                        showLeftRipple = false
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSeekRelative(skipSec * 1_000L)
                                        rippleCleanupJob?.cancel()
                                        rippleCleanupJob = scope.launch {
                                            delay(650L)
                                            showRightRipple = false
                                            accumulatedSkipSec = 0
                                        }
                                    }
                                } else {
                                    val dtMs = nowRealtimeMs - lastTapTimeMs
                                    val distFromLastTapPx = hypot(
                                        startX - lastTapPosition.x,
                                        startY - lastTapPosition.y
                                    )
                                    val isSecondTapInZone =
                                        !withinDismissCooldown &&
                                            !lastTapClosedOverlay &&
                                            lastTapTimeMs > 0L &&
                                            tapSide == lastTapSide &&
                                            dtMs in 1L..280L &&
                                            distFromLastTapPx <= maxDoubleTapDistancePx * 1.5f

                                    if (isSecondTapInZone) {
                                        singleTapJob?.cancel()
                                        lastTapTimeMs = nowRealtimeMs
                                        lastTapSide = tapSide
                                        lastTapPosition = Offset(startX, startY)

                                        when (tapSide) {
                                            // Left Zone (offset.x < screenWidth * 0.35f): Seek backward 10s & trigger left -10s ripple
                                            -1 -> {
                                                if (cfg.doubleTapLeftRightSeekEnabled) {
                                                    accumulatedSkipSec = -skipSec
                                                    showLeftRipple = true
                                                    showRightRipple = false
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onSeekRelative(-skipSec * 1_000L)
                                                    rippleCleanupJob?.cancel()
                                                    rippleCleanupJob = scope.launch {
                                                        delay(650L)
                                                        showLeftRipple = false
                                                        accumulatedSkipSec = 0
                                                    }
                                                } else {
                                                    onSingleTapHudToggle()
                                                }
                                            }
                                            // Middle / Center Zone (offset.x in 0.35f..0.65f): Toggle Play / Pause immediately!
                                            0 -> {
                                                lastTapTimeMs = 0L
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                when (cfg.centerDoubleTapAction) {
                                                    CenterDoubleTapAction.TOGGLE_FIT_CROP -> onToggleFitCropZoom()
                                                    else -> {
                                                        onTogglePlayPause()
                                                        showCenterPlayPauseBadge = true
                                                        centerBadgeJob?.cancel()
                                                        centerBadgeJob = scope.launch {
                                                            delay(550L)
                                                            showCenterPlayPauseBadge = false
                                                        }
                                                    }
                                                }
                                            }
                                            // Right Zone (offset.x > screenWidth * 0.65f): Seek forward 10s & trigger right +10s ripple
                                            1 -> {
                                                if (cfg.doubleTapLeftRightSeekEnabled) {
                                                    accumulatedSkipSec = skipSec
                                                    showRightRipple = true
                                                    showLeftRipple = false
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onSeekRelative(skipSec * 1_000L)
                                                    rippleCleanupJob?.cancel()
                                                    rippleCleanupJob = scope.launch {
                                                        delay(650L)
                                                        showRightRipple = false
                                                        accumulatedSkipSec = 0
                                                    }
                                                } else {
                                                    onSingleTapHudToggle()
                                                }
                                            }
                                        }
                                    } else {
                                        val hadPendingSingleTap = singleTapJob?.isActive == true
                                        singleTapJob?.cancel()
                                        lastTapClosedOverlay = false
                                        if (hadPendingSingleTap) {
                                            lastTapTimeMs = 0L
                                            when (cfg.singleTapAction) {
                                                SingleTapAction.SHOW_HIDE_HUD -> onSingleTapHudToggle()
                                                SingleTapAction.PLAY_PAUSE -> onTogglePlayPause()
                                            }
                                        } else {
                                            lastTapTimeMs = nowRealtimeMs
                                            lastTapSide = tapSide
                                            lastTapPosition = Offset(startX, startY)
                                            singleTapJob = scope.launch {
                                                delay(260L)
                                                when (cfg.singleTapAction) {
                                                    SingleTapAction.SHOW_HIDE_HUD -> onSingleTapHudToggle()
                                                    SingleTapAction.PLAY_PAUSE -> onTogglePlayPause()
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
    ) {
        val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        val meterEdgePadding = if (isLandscape) 46.dp else 12.dp
        val isCrossHanded = gestureConfig.indicatorSideLayout == IndicatorSideLayout.CROSS_HANDED
        val volumeAlignment = if (isCrossHanded) Alignment.CenterStart else Alignment.CenterEnd
        val brightnessAlignment = if (isCrossHanded) Alignment.CenterEnd else Alignment.CenterStart

        // 1. VOLUME INDICATOR CAPSULE (7 PlayerControlsTheme Designs)
        AnimatedVisibility(
            visible = activeGesture == GestureState.VERTICAL_VOLUME,
            enter = fadeIn(spring(stiffness = 400f)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(spring(stiffness = 380f)) + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(volumeAlignment)
                .then(
                    if (volumeAlignment == Alignment.CenterStart) {
                        Modifier.padding(start = meterEdgePadding)
                    } else {
                        Modifier.padding(end = meterEdgePadding)
                    }
                )
        ) {
            val volPercent = (virtualVolume * 100f).roundToInt().coerceIn(0, 200)
            val isBoostActive = volPercent > 100
            val fillFraction by animateFloatAsState(
                targetValue = if (isBoostEnabled) {
                    (virtualVolume / 2.0f).coerceIn(0f, 1f)
                } else {
                    virtualVolume.coerceIn(0f, 1f)
                },
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 600f),
                label = "volFill"
            )
            val volIcon = when {
                volPercent == 0 -> Icons.AutoMirrored.Filled.VolumeOff
                volPercent > 100 -> Icons.Default.Bolt
                volPercent < 50 -> Icons.AutoMirrored.Filled.VolumeDown
                else -> Icons.AutoMirrored.Filled.VolumeUp
            }

            ThemedVerticalGestureMeter(
                theme = playerControlsTheme,
                readoutText = "$volPercent",
                fillFraction = fillFraction,
                icon = volIcon,
                accentColor = accentColor,
                isOverdrive = isBoostActive,
                isBrightness = false
            )
        }

        // 2. BRIGHTNESS INDICATOR CAPSULE (7 PlayerControlsTheme Designs)
        AnimatedVisibility(
            visible = activeGesture == GestureState.VERTICAL_BRIGHTNESS,
            enter = fadeIn(spring(stiffness = 400f)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(spring(stiffness = 380f)) + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(brightnessAlignment)
                .then(
                    if (brightnessAlignment == Alignment.CenterEnd) {
                        Modifier.padding(end = meterEdgePadding)
                    } else {
                        Modifier.padding(start = meterEdgePadding)
                    }
                )
        ) {
            val brightnessPercent = (virtualBrightness * 100f).roundToInt().coerceIn(0, 100)
            val normalizedFill by animateFloatAsState(
                targetValue = (brightnessPercent / 100f).coerceIn(0f, 1f),
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 600f),
                label = "brightFill"
            )

            ThemedVerticalGestureMeter(
                theme = playerControlsTheme,
                readoutText = "$brightnessPercent",
                fillFraction = normalizedFill,
                icon = Icons.Default.LightMode,
                accentColor = accentColor,
                isOverdrive = false,
                isBrightness = true
            )
        }

        // 3. TOP-CENTER HORIZONTAL PRECISION SEEK PILL
        AnimatedVisibility(
            visible = activeGesture == GestureState.HORIZONTAL_SEEK,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp)
        ) {
            val safeDur = durationMs.coerceAtLeast(1L)
            val seekFraction = (seekTargetPosMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(210.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(NocturneGlassStrong)
                    .border(1.dp, NocturneBorderHighlight, RoundedCornerShape(22.dp))
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = formatDuration(seekTargetPosMs),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatDeltaMs(seekDeltaMs),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = if (seekDeltaMs >= 0L) NocturneCyan else NocturneCoral
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(seekFraction)
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(NocturneViolet, NocturneCyan)))
                    )
                }
            }
        }

        // 4. TOP-CENTER SPEED HOLD PILL (Point 5: Top-center safe area, smoked translucent obsidian, 1dp platinum hairline, 12sp white + 15dp Icons.Rounded.FastForward)
        AnimatedVisibility(
            visible = activeGesture == GestureState.LONG_PRESS_SPEED,
            enter = fadeIn() + scaleIn(initialScale = 0.88f),
            exit = fadeOut() + scaleOut(targetScale = 0.88f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(top = 12.dp)
                .testTag("long_press_speed_pill")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xCC121318))
                    .border(1.dp, Color(0x4DFFFFFF), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = String.format(Locale.US, "%.1fx Speed", gestureConfig.longPressSpeedMultiplier),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = Color.White
                )
                Icon(
                    imageVector = Icons.Rounded.FastForward,
                    contentDescription = "Fast Forward",
                    tint = Color(0xFFF5F5F7),
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        // 5. TOP-CENTER PINCH-TO-ZOOM PILL (Only visible during pinch-to-zoom and 800ms after)
        AnimatedVisibility(
            visible = (showZoomPill || activeGesture == GestureState.ZOOM_PAN) &&
                activeGesture != GestureState.HORIZONTAL_SEEK &&
                activeGesture != GestureState.LONG_PRESS_SPEED,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(NocturneGlassStrong)
                        .border(1.dp, NocturneBorderHighlight, CircleShape)
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "${(zoomScale * 100f).roundToInt()}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = TextPrimary
                    )
                }
                if (abs(zoomScale - 1.0f) > 0.02f) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(NocturneViolet.copy(alpha = 0.85f))
                            .clickable { onResetZoom() }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.reset_zoom),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        // 6. LEFT DOUBLE-TAP SKIP BADGE (Styled by PlayerControlsTheme)
        AnimatedVisibility(
            visible = showLeftRipple,
            enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) + scaleIn(initialScale = 0.85f),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 42.dp)
        ) {
            ThemedDoubleTapSkipBadge(
                theme = playerControlsTheme,
                icon = Icons.Default.FastRewind,
                label = "${accumulatedSkipSec}s",
                accentColor = accentColor,
                isForward = false
            )
        }

        // 7. RIGHT DOUBLE-TAP SKIP BADGE (Styled by PlayerControlsTheme)
        AnimatedVisibility(
            visible = showRightRipple,
            enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) + scaleIn(initialScale = 0.85f),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 42.dp)
        ) {
            ThemedDoubleTapSkipBadge(
                theme = playerControlsTheme,
                icon = Icons.Default.FastForward,
                label = "+${accumulatedSkipSec}s",
                accentColor = accentColor,
                isForward = true
            )
        }

        // 8. CENTER PLAY/PAUSE FEEDBACK CIRCLE (76.dp, Strictly Modifier.align(Alignment.Center) in full-bleed root Box)
        AnimatedVisibility(
            visible = showCenterPlayPauseBadge,
            enter = fadeIn() + scaleIn(initialScale = 0.7f),
            exit = fadeOut() + scaleOut(targetScale = 1.15f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(NocturneGlassStrong)
                    .border(1.5.dp, NocturneBorderHighlight, CircleShape)
                    .testTag("center_play_pause_feedback_circle")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.PlayArrow else Icons.Default.Pause,
                    contentDescription = "Play/Pause",
                    tint = TextPrimary,
                    modifier = Modifier.size(40.dp)
                )
            }
        }
    }
}

@Composable
private fun ThemedVerticalGestureMeter(
    theme: PlayerControlsTheme,
    readoutText: String,
    fillFraction: Float,
    icon: ImageVector,
    accentColor: Color,
    isOverdrive: Boolean,
    isBrightness: Boolean
) {
    val activeFillColor = when {
        isOverdrive -> NocturneAmber
        isBrightness && theme == PlayerControlsTheme.DEFAULT_ONYX_CLASSIC -> NocturneAmber
        else -> accentColor
    }

    when (theme) {
        PlayerControlsTheme.DEFAULT_ONYX_CLASSIC -> {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(38.dp)
                    .height(156.dp)
                    .clip(RoundedCornerShape(19.dp))
                    .background(NocturneGlassStrong)
                    .border(
                        width = 1.dp,
                        color = if (isOverdrive) NocturneAmber.copy(alpha = 0.7f) else NocturneBorderHighlight,
                        shape = RoundedCornerShape(19.dp)
                    )
                    .padding(vertical = 10.dp, horizontal = 4.dp)
            ) {
                Text(
                    text = readoutText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = if (isOverdrive) NocturneAmber else TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .width(6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(fillFraction)
                            .clip(CircleShape)
                            .background(
                                brush = if (isOverdrive) {
                                    Brush.verticalGradient(listOf(NocturneCoral, NocturneAmber, NocturneViolet))
                                } else if (isBrightness) {
                                    Brush.verticalGradient(listOf(NocturneAmber, NocturneCyan))
                                } else {
                                    Brush.verticalGradient(listOf(NocturneCyan, NocturneViolet))
                                }
                            )
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isOverdrive || isBrightness) NocturneAmber else TextPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        PlayerControlsTheme.FROSTED_SQUIRCLE -> {
            // 42dp-wide 14dp-rounded vertical glass chamber that fills entirely from bottom to top like liquid glass
            val chamberShape = RoundedCornerShape(14.dp)
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(160.dp)
                    .clip(chamberShape)
                    .background(Color(0xDD15171F))
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.36f), Color.White.copy(alpha = 0.10f))
                        ),
                        shape = chamberShape
                    )
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(fillFraction)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    activeFillColor.copy(alpha = 0.65f),
                                    activeFillColor.copy(alpha = 0.32f)
                                )
                            )
                        )
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 10.dp)
                ) {
                    Text(
                        text = readoutText,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color.White
                    )
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        PlayerControlsTheme.MINIMAL_WIREFRAME -> {
            // Ultra-minimal 4dp exposed vertical track with a floating numeric percentage badge beside the thumb
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.height(156.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xCC0A0A0E))
                        .border(1.2.dp, activeFillColor, RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "$readoutText%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = activeFillColor
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .width(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(fillFraction)
                                .clip(CircleShape)
                                .background(activeFillColor)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = activeFillColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        PlayerControlsTheme.CINEMA_DOCK -> {
            // Vertical meter with crisp horizontal tick marks along the vertical bar
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(42.dp)
                    .height(162.dp)
                    .clip(RoundedCornerShape(21.dp))
                    .background(Color(0xEE14151C))
                    .border(1.dp, activeFillColor.copy(alpha = 0.45f), RoundedCornerShape(21.dp))
                    .padding(vertical = 10.dp, horizontal = 6.dp)
            ) {
                Text(
                    text = readoutText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val tickCount = 12
                    val stepY = size.height / tickCount.toFloat()
                    val cx = size.width / 2f
                    for (i in 0..tickCount) {
                        val y = size.height - (i * stepY)
                        val tickFrac = i.toFloat() / tickCount.toFloat()
                        val lit = tickFrac <= fillFraction + 0.02f
                        val halfW = if (i % 3 == 0) 8.dp.toPx() else 5.dp.toPx()
                        drawLine(
                            color = if (lit) activeFillColor else Color.White.copy(alpha = 0.20f),
                            start = Offset(cx - halfW, y),
                            end = Offset(cx + halfW, y),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = activeFillColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        PlayerControlsTheme.SEGMENTED_PILL -> {
            // Split into a detached top number circle + bottom vertical pill track
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0xEE181A22))
                        .border(1.dp, activeFillColor.copy(alpha = 0.7f), CircleShape)
                ) {
                    Text(
                        text = readoutText,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = Color.White
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(36.dp)
                        .height(122.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xEE181A22))
                        .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                        .padding(vertical = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .width(8.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(fillFraction)
                                .clip(CircleShape)
                                .background(activeFillColor)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        PlayerControlsTheme.TACTILE_MATTE -> {
            // Studio-fader slot with a horizontal knurled fader cap on the fill level
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(42.dp)
                    .height(162.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0B0B0E))
                    .border(1.5.dp, Color(0xFF282A34), RoundedCornerShape(12.dp))
                    .padding(2.dp)
                    .border(0.8.dp, activeFillColor.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(vertical = 8.dp, horizontal = 4.dp)
            ) {
                Text(
                    text = readoutText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = activeFillColor
                )
                Spacer(modifier = Modifier.height(6.dp))
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val cx = size.width / 2f
                    // Fader slot
                    drawRoundRect(
                        color = Color(0xFF1C1E26),
                        topLeft = Offset(cx - 2.dp.toPx(), 0f),
                        size = Size(4.dp.toPx(), size.height),
                        cornerRadius = CornerRadius(2.dp.toPx())
                    )
                    val capY = (size.height * (1f - fillFraction)).coerceIn(4.dp.toPx(), size.height - 4.dp.toPx())
                    // Lit lower slot
                    drawRoundRect(
                        color = activeFillColor,
                        topLeft = Offset(cx - 2.dp.toPx(), capY),
                        size = Size(4.dp.toPx(), (size.height - capY).coerceAtLeast(0f)),
                        cornerRadius = CornerRadius(2.dp.toPx())
                    )
                    // Horizontal knurled fader cap
                    val capW = 20.dp.toPx()
                    val capH = 7.dp.toPx()
                    drawRoundRect(
                        color = Color(0xFFEAECEF),
                        topLeft = Offset(cx - capW / 2f, capY - capH / 2f),
                        size = Size(capW, capH),
                        cornerRadius = CornerRadius(2.dp.toPx())
                    )
                    drawLine(
                        color = Color(0xFF0B0B0E),
                        start = Offset(cx - 5.dp.toPx(), capY),
                        end = Offset(cx + 5.dp.toPx(), capY),
                        strokeWidth = 1.2.dp.toPx()
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        PlayerControlsTheme.DYNAMIC_ACCENT_GLOW -> {
            // Dynamically adopts active Curated Accent Color with soft radial outer glow and accent-tinted frosted borders
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .shadow(
                        elevation = 16.dp,
                        shape = RoundedCornerShape(20.dp),
                        ambientColor = activeFillColor,
                        spotColor = activeFillColor
                    )
                    .width(40.dp)
                    .height(158.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xEE161820),
                                activeFillColor.copy(alpha = 0.22f)
                            )
                        )
                    )
                    .border(1.3.dp, activeFillColor.copy(alpha = 0.85f), RoundedCornerShape(20.dp))
                    .padding(vertical = 10.dp, horizontal = 4.dp)
            ) {
                Text(
                    text = readoutText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = activeFillColor
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .width(7.dp)
                        .clip(CircleShape)
                        .background(activeFillColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(fillFraction)
                            .clip(CircleShape)
                            .background(activeFillColor)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = activeFillColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ThemedDoubleTapSkipBadge(
    theme: PlayerControlsTheme,
    icon: ImageVector,
    label: String,
    accentColor: Color,
    isForward: Boolean
) {
    val badgeShape = when (theme) {
        PlayerControlsTheme.FROSTED_SQUIRCLE -> RoundedCornerShape(24.dp)
        PlayerControlsTheme.SEGMENTED_PILL -> RoundedCornerShape(32.dp)
        PlayerControlsTheme.TACTILE_MATTE -> RoundedCornerShape(18.dp)
        else -> CircleShape
    }
    val glowColor = when (theme) {
        PlayerControlsTheme.DYNAMIC_ACCENT_GLOW,
        PlayerControlsTheme.MINIMAL_WIREFRAME -> accentColor
        else -> if (isForward) NocturneCyan else NocturneViolet
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .size(width = if (theme == PlayerControlsTheme.SEGMENTED_PILL) 118.dp else 106.dp, height = 96.dp)
            .clip(badgeShape)
            .background(
                when (theme) {
                    PlayerControlsTheme.MINIMAL_WIREFRAME -> Color(0x8808080C)
                    PlayerControlsTheme.TACTILE_MATTE -> Color(0xEE0B0B0E)
                    else -> Color.Transparent
                }
            )
            .then(
                if (theme != PlayerControlsTheme.MINIMAL_WIREFRAME && theme != PlayerControlsTheme.TACTILE_MATTE) {
                    Modifier.background(
                        Brush.radialGradient(
                            listOf(glowColor.copy(alpha = 0.42f), Color(0xAA101218))
                        )
                    )
                } else {
                    Modifier
                }
            )
            .border(
                width = if (theme == PlayerControlsTheme.MINIMAL_WIREFRAME) 1.4.dp else 1.dp,
                color = glowColor.copy(alpha = if (theme == PlayerControlsTheme.MINIMAL_WIREFRAME) 0.9f else 0.55f),
                shape = badgeShape
            )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (theme == PlayerControlsTheme.DYNAMIC_ACCENT_GLOW) accentColor else TextPrimary,
            modifier = Modifier.size(30.dp)
        )
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = if (theme == PlayerControlsTheme.DYNAMIC_ACCENT_GLOW) accentColor else TextPrimary
        )
    }
}

