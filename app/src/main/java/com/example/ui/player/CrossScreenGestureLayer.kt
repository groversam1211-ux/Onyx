package com.example.ui.player

import android.app.Activity
import android.content.Context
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.model.SingleTapAction
import com.example.model.formatDeltaMs
import com.example.model.formatDuration
import com.example.ui.theme.JetBrainsMonoFontFamily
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
    currentPositionMs: Long,
    durationMs: Long,
    virtualVolume: Float,
    isBoostEnabled: Boolean,
    virtualBrightness: Float,
    gestureConfig: GestureCustomizationConfig,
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

    val currentPosState by rememberUpdatedState(currentPositionMs)
    val durationState by rememberUpdatedState(durationMs)
    val virtualVolState by rememberUpdatedState(virtualVolume)
    val virtualBrightState by rememberUpdatedState(virtualBrightness)
    val isBoostState by rememberUpdatedState(isBoostEnabled)
    val configState by rememberUpdatedState(gestureConfig)
    val zoomScaleState by rememberUpdatedState(zoomScale)
    val zoomOffsetXState by rememberUpdatedState(zoomOffsetX)
    val zoomOffsetYState by rememberUpdatedState(zoomOffsetY)
    val isRibbonZoneActiveState by rememberUpdatedState(isRibbonZoneActive)

    var activeGesture by remember { mutableStateOf(GestureState.IDLE) }
    var seekStartPosMs by remember { mutableLongStateOf(0L) }
    var seekTargetPosMs by remember { mutableLongStateOf(0L) }
    var seekDeltaMs by remember { mutableLongStateOf(0L) }

    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapSide by remember { mutableIntStateOf(0) } // -1 Left, 0 Center, 1 Right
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

    val edgeHorizontalPx = with(density) { 28.dp.toPx() }
    val edgeVerticalPx = with(density) { 36.dp.toPx() }
    val ribbonZoneTopPx = with(density) { 56.dp.toPx() }
    val ribbonZoneBottomPx = with(density) { 124.dp.toPx() }
    val touchSlopPx = with(density) { 10.dp.toPx() }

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

                    if (!isLocked && isRibbonZoneActiveState && startY in ribbonZoneTopPx..ribbonZoneBottomPx) {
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
                    var scrubPositionFloat = currentPosState.toFloat()
                    var lastPreviewSeekRealtimeMs = 0L
                    var localVirtualVol = virtualVolState
                    var localVirtualBright = virtualBrightState
                    var localScale = zoomScaleState
                    var localOffX = zoomOffsetXState
                    var localOffY = zoomOffsetYState
                    var prevPinchDist = 0f
                    var prevCentroid: Offset? = null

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
                                LongPressAction.DISABLED -> {}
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
                            if (pressedChanges.size >= 2 && cfg.pinchZoomPanEnabled) {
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
                                        val initialPos = currentPosState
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
                                    val nowRealtime = android.os.SystemClock.elapsedRealtime()
                                    val shouldHardwareSeek = (nowRealtime - lastPreviewSeekRealtimeMs) >= 55L
                                    if (shouldHardwareSeek) {
                                        lastPreviewSeekRealtimeMs = nowRealtime
                                    }
                                    onScrubMove(clampedTarget, shouldHardwareSeek)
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
                            activeGesture = GestureState.IDLE
                            zoomPillHideJob?.cancel()
                            showZoomPill = false
                        }

                        GestureState.IDLE -> {
                            val now = System.currentTimeMillis()
                            val tapSide = when {
                                startX < screenW * 0.35f -> -1
                                startX > screenW * 0.65f -> 1
                                else -> 0
                            }

                            if (now - lastTapTimeMs <= 650L && tapSide == lastTapSide && lastTapTimeMs > 0L) {
                                singleTapJob?.cancel()
                                lastTapTimeMs = now
                                val skipSec = cfg.doubleTapSkipSec
                                when (tapSide) {
                                    -1 -> {
                                        if (cfg.doubleTapLeftRightSeekEnabled) {
                                            accumulatedSkipSec = if (showLeftRipple) {
                                                accumulatedSkipSec - skipSec
                                            } else {
                                                -skipSec
                                            }
                                            showLeftRipple = true
                                            showRightRipple = false
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSeekRelative(-skipSec * 1_000L)
                                            rippleCleanupJob?.cancel()
                                            rippleCleanupJob = scope.launch {
                                                delay(700L)
                                                showLeftRipple = false
                                                accumulatedSkipSec = 0
                                            }
                                        }
                                    }

                                    1 -> {
                                        if (cfg.doubleTapLeftRightSeekEnabled) {
                                            accumulatedSkipSec = if (showRightRipple) {
                                                accumulatedSkipSec + skipSec
                                            } else {
                                                skipSec
                                            }
                                            showRightRipple = true
                                            showLeftRipple = false
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSeekRelative(skipSec * 1_000L)
                                            rippleCleanupJob?.cancel()
                                            rippleCleanupJob = scope.launch {
                                                delay(700L)
                                                showRightRipple = false
                                                accumulatedSkipSec = 0
                                            }
                                        }
                                    }

                                    0 -> {
                                        lastTapTimeMs = 0L
                                        when (cfg.centerDoubleTapAction) {
                                            CenterDoubleTapAction.PLAY_PAUSE -> {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onTogglePlayPause()
                                                showCenterPlayPauseBadge = true
                                                centerBadgeJob?.cancel()
                                                centerBadgeJob = scope.launch {
                                                    delay(650L)
                                                    showCenterPlayPauseBadge = false
                                                }
                                            }
                                            CenterDoubleTapAction.TOGGLE_FIT_CROP -> {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onToggleFitCropZoom()
                                            }
                                            CenterDoubleTapAction.DISABLED -> {}
                                        }
                                    }
                                }
                            } else {
                                lastTapTimeMs = now
                                lastTapSide = tapSide
                                singleTapJob?.cancel()
                                singleTapJob = scope.launch {
                                    delay(230L)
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
    ) {
        val isCrossHanded = gestureConfig.indicatorSideLayout == IndicatorSideLayout.CROSS_HANDED
        val volumeAlignment = if (isCrossHanded) Alignment.CenterStart else Alignment.CenterEnd
        val brightnessAlignment = if (isCrossHanded) Alignment.CenterEnd else Alignment.CenterStart

        // 1. VOLUME INDICATOR CAPSULE (Section 6: Symmetrical 46.dp inset from physical screen edge, no cutout asymmetry)
        AnimatedVisibility(
            visible = activeGesture == GestureState.VERTICAL_VOLUME,
            enter = fadeIn(spring(stiffness = 400f)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(spring(stiffness = 380f)) + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(volumeAlignment)
                .then(
                    if (volumeAlignment == Alignment.CenterStart) {
                        Modifier.padding(start = 46.dp)
                    } else {
                        Modifier.padding(end = 46.dp)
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

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(38.dp)
                    .height(156.dp)
                    .clip(RoundedCornerShape(19.dp))
                    .background(NocturneGlassStrong)
                    .border(
                        width = 1.dp,
                        color = if (isBoostActive) NocturneAmber.copy(alpha = 0.7f) else NocturneBorderHighlight,
                        shape = RoundedCornerShape(19.dp)
                    )
                    .padding(vertical = 10.dp, horizontal = 4.dp)
            ) {
                Text(
                    text = "$volPercent",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = if (isBoostActive) NocturneAmber else TextPrimary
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
                                brush = if (isBoostActive) {
                                    Brush.verticalGradient(listOf(NocturneCoral, NocturneAmber, NocturneViolet))
                                } else {
                                    Brush.verticalGradient(listOf(NocturneCyan, NocturneViolet))
                                }
                            )
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Icon(
                    imageVector = when {
                        volPercent == 0 -> Icons.AutoMirrored.Filled.VolumeOff
                        volPercent > 100 -> Icons.Default.Bolt
                        volPercent < 50 -> Icons.AutoMirrored.Filled.VolumeDown
                        else -> Icons.AutoMirrored.Filled.VolumeUp
                    },
                    contentDescription = "Volume",
                    tint = if (isBoostActive) NocturneAmber else TextPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // 2. BRIGHTNESS INDICATOR CAPSULE (Section 6: Symmetrical 46.dp inset from physical screen edge, no cutout asymmetry)
        AnimatedVisibility(
            visible = activeGesture == GestureState.VERTICAL_BRIGHTNESS,
            enter = fadeIn(spring(stiffness = 400f)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(spring(stiffness = 380f)) + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(brightnessAlignment)
                .then(
                    if (brightnessAlignment == Alignment.CenterEnd) {
                        Modifier.padding(end = 46.dp)
                    } else {
                        Modifier.padding(start = 46.dp)
                    }
                )
        ) {
            val brightnessPercent = (virtualBrightness * 100f).roundToInt().coerceIn(0, 100)
            val readoutText = "$brightnessPercent"
            val normalizedFill by animateFloatAsState(
                targetValue = (brightnessPercent / 100f).coerceIn(0f, 1f),
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 600f),
                label = "brightFill"
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(38.dp)
                    .height(156.dp)
                    .clip(RoundedCornerShape(19.dp))
                    .background(NocturneGlassStrong)
                    .border(
                        width = 1.dp,
                        color = NocturneBorderHighlight,
                        shape = RoundedCornerShape(19.dp)
                    )
                    .padding(vertical = 10.dp, horizontal = 4.dp)
            ) {
                Text(
                    text = readoutText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = TextPrimary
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
                            .fillMaxHeight(normalizedFill)
                            .clip(CircleShape)
                            .background(
                                brush = Brush.verticalGradient(listOf(NocturneAmber, NocturneCyan))
                            )
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Icon(
                    imageVector = Icons.Default.LightMode,
                    contentDescription = "Brightness",
                    tint = NocturneAmber,
                    modifier = Modifier.size(16.dp)
                )
            }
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

        // 4. TOP-CENTER SPEED HOLD PILL
        AnimatedVisibility(
            visible = activeGesture == GestureState.LONG_PRESS_SPEED,
            enter = fadeIn() + scaleIn(initialScale = 0.88f),
            exit = fadeOut() + scaleOut(targetScale = 0.88f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 60.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(NocturneGlassStrong)
                    .border(1.dp, NocturneAmber.copy(alpha = 0.8f), CircleShape)
                    .padding(horizontal = 18.dp, vertical = 9.dp)
            ) {
                Text(
                    text = String.format(Locale.US, "%.1fx Speed ⏩", gestureConfig.longPressSpeedMultiplier),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = NocturneAmber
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

        // 6. LEFT DOUBLE-TAP RADIAL GLASS RIPPLE
        AnimatedVisibility(
            visible = showLeftRipple,
            enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) + scaleIn(initialScale = 0.85f),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 42.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .size(110.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(NocturneViolet.copy(alpha = 0.42f), Color.Transparent)
                        )
                    )
                    .border(1.dp, NocturneViolet.copy(alpha = 0.45f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.FastRewind,
                    contentDescription = "Rewind",
                    tint = TextPrimary,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = "${accumulatedSkipSec}s",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = TextPrimary
                )
            }
        }

        // 7. RIGHT DOUBLE-TAP RADIAL GLASS RIPPLE
        AnimatedVisibility(
            visible = showRightRipple,
            enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) + scaleIn(initialScale = 0.85f),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 42.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .size(110.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(NocturneCyan.copy(alpha = 0.42f), Color.Transparent)
                        )
                    )
                    .border(1.dp, NocturneCyan.copy(alpha = 0.45f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.FastForward,
                    contentDescription = "Fast Forward",
                    tint = TextPrimary,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = "+${accumulatedSkipSec}s",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = TextPrimary
                )
            }
        }

        // 8. CENTER DOUBLE-TAP PLAY/PAUSE BADGE ANIMATION
        AnimatedVisibility(
            visible = showCenterPlayPauseBadge,
            enter = fadeIn() + scaleIn(initialScale = 0.7f),
            exit = fadeOut() + scaleOut(targetScale = 1.15f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(NocturneGlassStrong)
                    .border(1.5.dp, NocturneBorderHighlight, CircleShape)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.PlayArrow else Icons.Default.Pause,
                    contentDescription = "Play/Pause",
                    tint = TextPrimary,
                    modifier = Modifier.size(42.dp)
                )
            }
        }
    }
}
