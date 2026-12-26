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
import androidx.compose.runtime.LongState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.core.view.WindowInsetsCompat
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CenterDoubleTapAction
import com.example.model.GestureBarSize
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
private fun HorizontalSeekOverlayPill(
    targetPosMsState: LongState,
    deltaMsState: LongState,
    durationMs: Long
) {
    val safeDur = durationMs.coerceAtLeast(1L)
    val pillShape = remember { RoundedCornerShape(22.dp) }
    val violetColor = NocturneViolet
    val cyanColor = NocturneCyan
    val progressBrush = remember(violetColor, cyanColor) { Brush.horizontalGradient(listOf(violetColor, cyanColor)) }
    val trackColor = remember { Color.White.copy(alpha = 0.16f) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(210.dp)
            .clip(pillShape)
            .background(NocturneGlassStrong)
            .border(1.dp, NocturneBorderHighlight, pillShape)
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        HorizontalSeekOverlayTextLeaf(
            targetPosMsState = targetPosMsState,
            deltaMsState = deltaMsState
        )
        Spacer(modifier = Modifier.height(8.dp))
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .drawBehind {
                    val corner = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                    drawRoundRect(
                        color = trackColor,
                        cornerRadius = corner
                    )
                    val fraction = (targetPosMsState.longValue.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
                    if (fraction > 0f) {
                        drawRoundRect(
                            brush = progressBrush,
                            size = Size(width = size.width * fraction, height = size.height),
                            cornerRadius = corner
                        )
                    }
                }
        )
    }
}

@Composable
private fun HorizontalSeekOverlayTextLeaf(
    targetPosMsState: LongState,
    deltaMsState: LongState
) {
    val targetSec by remember {
        derivedStateOf { targetPosMsState.longValue.coerceAtLeast(0L) / 1000L }
    }
    val deltaSec by remember {
        derivedStateOf { deltaMsState.longValue / 1000L }
    }
    val formattedTarget = remember(targetSec) { formatDuration(targetSec * 1000L) }
    val formattedDelta = remember(deltaSec) { formatDeltaMs(deltaSec * 1000L) }
    val deltaColor = if (deltaSec >= 0L) NocturneCyan else NocturneCoral

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = formattedTarget,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = formattedDelta,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = deltaColor
        )
    }
}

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
    applyWindowBrightnessOverride: Boolean = true,
    gestureConfig: GestureCustomizationConfig,
    playerControlsTheme: PlayerControlsTheme = PlayerControlsTheme.DEFAULT_ONYX_CLASSIC,
    accentColor: Color = Color.White,
    viewportWidthPx: Float = 0f,
    viewportHeightPx: Float = 0f,
    videoDisplayWidthPx: Float = 0f,
    videoDisplayHeightPx: Float = 0f,
    fitVideoDisplayWidthPx: Float = 0f,
    fitVideoDisplayHeightPx: Float = 0f,
    zoomScale: Float,
    zoomOffsetX: Float,
    zoomOffsetY: Float,
    onBeginPinchZoom: () -> Float = { zoomScale },
    onZoomChange: (scale: Float, offsetX: Float, offsetY: Float) -> Unit,
    onZoomEnd: (scale: Float) -> Unit = {},
    onResetZoom: () -> Unit,
    onToggleFitCropZoom: () -> Unit,
    onQuickLockScreen: () -> Unit,
    onSingleTapHudToggle: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekRelative: (Long) -> Unit,
    onScrubStart: (Long, Float) -> Unit = { _, _ -> },
    onScrubMove: (Long, Boolean) -> Unit = { pos, _ -> onSeekTo(pos) },
    onScrubEnd: (Long, Boolean) -> Unit = { pos, _ -> onSeekTo(pos) },
    resolveSeekTargetMs: (Long) -> Long = { it },
    onVolumeChange: (Float) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onBrightnessDragEnd: (Float) -> Unit = {},
    onSpeedHoldChange: (Boolean, Float) -> Unit,
    verticalMeterHeightDp: Dp = defaultVerticalMeterHeightDp(playerControlsTheme),
    verticalMeterShiftYPx: Float = 0f,
    verticalMeterExpandProgress: Float = 0f,
    suppressHorizontalSeekPill: Boolean = false,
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
    val viewportWidthPxState by rememberUpdatedState(viewportWidthPx)
    val viewportHeightPxState by rememberUpdatedState(viewportHeightPx)
    val videoDisplayWidthPxState by rememberUpdatedState(videoDisplayWidthPx)
    val videoDisplayHeightPxState by rememberUpdatedState(videoDisplayHeightPx)
    val fitVideoDisplayWidthPxState by rememberUpdatedState(fitVideoDisplayWidthPx)
    val fitVideoDisplayHeightPxState by rememberUpdatedState(fitVideoDisplayHeightPx)
    val zoomScaleState by rememberUpdatedState(zoomScale)
    val onZoomEndState by rememberUpdatedState(onZoomEnd)
    val zoomOffsetXState by rememberUpdatedState(zoomOffsetX)
    val zoomOffsetYState by rememberUpdatedState(zoomOffsetY)
    val onBeginPinchZoomState by rememberUpdatedState(onBeginPinchZoom)
    val isRibbonZoneActiveState by rememberUpdatedState(isRibbonZoneActive)
    val isRibbonExpandedState by rememberUpdatedState(isRibbonExpanded)
    val collapsedRibbonMaxWidthPxState by rememberUpdatedState(collapsedRibbonMaxWidthPx)
    val isAnyOverlayMenuOpenState by rememberUpdatedState(isAnyOverlayMenuOpen)
    val lastOverlayDismissExternalState by rememberUpdatedState(lastOverlayDismissRealtimeMsExternal)
    val onDismissOverlayMenuState by rememberUpdatedState(onDismissOverlayMenu)
    val onBrightnessChangeState by rememberUpdatedState(onBrightnessChange)
    val onBrightnessDragEndState by rememberUpdatedState(onBrightnessDragEnd)
    val onSingleTapHudToggleState by rememberUpdatedState(onSingleTapHudToggle)
    val onTogglePlayPauseState by rememberUpdatedState(onTogglePlayPause)
    val onToggleFitCropZoomState by rememberUpdatedState(onToggleFitCropZoom)
    val onSeekRelativeState by rememberUpdatedState(onSeekRelative)
    val onScrubStartState by rememberUpdatedState(onScrubStart)
    val onScrubMoveState by rememberUpdatedState(onScrubMove)
    val onScrubEndState by rememberUpdatedState(onScrubEnd)
    val resolveSeekTargetMsState by rememberUpdatedState(resolveSeekTargetMs)

    var activeGesture by remember { mutableStateOf(GestureState.IDLE) }
    val seekStartPosMsState = remember { mutableLongStateOf(0L) }
    val seekTargetPosMsState = remember { mutableLongStateOf(0L) }
    val seekDeltaMsState = remember { mutableLongStateOf(0L) }
    // Point 6: Continuous unquantized 144Hz volume & brightness floats driven directly by drag deltas
    var continuousVolumeFloat by remember { mutableFloatStateOf(virtualVolume) }
    var continuousBrightnessFloat by remember { mutableFloatStateOf(virtualBrightness.coerceIn(0f, 1.0f)) }

    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapSide by remember { mutableIntStateOf(0) } // -1 Left, 0 Center, 1 Right
    var lastTapPosition by remember { mutableStateOf(Offset.Zero) }
    var lastTapClosedOverlay by remember { mutableStateOf(false) }
    var lastOverlayDismissRealtimeMs by remember { mutableLongStateOf(0L) }
    var lastDragGestureEndRealtimeMs by remember { mutableLongStateOf(0L) }
    var isUserScrubbingLocal by remember { mutableStateOf(false) }
    var isVolumeDragging by remember { mutableStateOf(false) }
    var isBrightnessDragging by remember { mutableStateOf(false) }
    var isPinching by remember { mutableStateOf(false) }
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
        if (!isBrightnessDragging) {
            continuousBrightnessFloat = virtualBrightness.coerceIn(0f, 1.0f)
        }
    }

    val hostView = LocalView.current
    val windowInfo = LocalWindowInfo.current
    var activePreDragBrightness by remember { mutableFloatStateOf(virtualBrightness.coerceIn(0f, 1.0f)) }
    var activeBrightnessDragStartMs by remember { mutableLongStateOf(0L) }

    // If Android SystemUI steals window focus within ~250ms of a brightness drag starting
    // (e.g., notification/Quick Settings shade pull-down), immediately roll back the aborted drag.
    LaunchedEffect(windowInfo.isWindowFocused) {
        if (!windowInfo.isWindowFocused && isBrightnessDragging) {
            val elapsedMs = android.os.SystemClock.elapsedRealtime() - activeBrightnessDragStartMs
            if (elapsedMs in 0L..250L) {
                val restored = activePreDragBrightness
                continuousBrightnessFloat = restored
                onBrightnessChangeState(restored)
                onBrightnessDragEndState(restored)
                isBrightnessDragging = false
                if (activeGesture == GestureState.VERTICAL_BRIGHTNESS) {
                    activeGesture = GestureState.IDLE
                }
            }
        }
    }

    val statusBarHeightPx = remember(hostView, density) {
        val rootInsets = hostView.rootWindowInsets?.let {
            WindowInsetsCompat.toWindowInsetsCompat(it, hostView)
        }
        val fromInsets = rootInsets?.getInsetsIgnoringVisibility(
            WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
        )?.top ?: 0
        val fromRes = runCatching {
            val resId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
            if (resId != 0) context.resources.getDimensionPixelSize(resId) else 0
        }.getOrDefault(0)
        maxOf(fromInsets, fromRes).toFloat()
    }
    val navBarHeightPx = remember(hostView, density) {
        val rootInsets = hostView.rootWindowInsets?.let {
            WindowInsetsCompat.toWindowInsetsCompat(it, hostView)
        }
        val fromInsets = rootInsets?.getInsetsIgnoringVisibility(
            WindowInsetsCompat.Type.navigationBars()
        )?.bottom ?: 0
        val fromRes = runCatching {
            val resId = context.resources.getIdentifier("navigation_bar_height", "dimen", "android")
            if (resId != 0) context.resources.getDimensionPixelSize(resId) else 0
        }.getOrDefault(0)
        maxOf(fromInsets, fromRes).toFloat()
    }
    val minSystemVerticalEdgePx = with(density) { 48.dp.toPx() }
    val minSystemHorizontalEdgePx = with(density) { 24.dp.toPx() }
    val topSystemEdgePxState by rememberUpdatedState(maxOf(statusBarHeightPx, minSystemVerticalEdgePx))
    val bottomSystemEdgePxState by rememberUpdatedState(maxOf(navBarHeightPx, minSystemVerticalEdgePx))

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
                    val downWasConsumed = down.isConsumed
                    var releaseWasConsumed = false
                    val screenW = size.width.toFloat().coerceAtLeast(1f)
                    val screenH = size.height.toFloat().coerceAtLeast(1f)
                    val downPos = down.position
                    val startX = downPos.x
                    val startY = downPos.y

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

                    val dynamicEdgeHorizontalPx = with(density) {
                        configState.edgeSwipeDeadZoneDp.coerceIn(16, 44).dp.toPx()
                    }
                    val verticalSideEdgePx = maxOf(dynamicEdgeHorizontalPx, minSystemHorizontalEdgePx)
                    val topSystemEdgePx = topSystemEdgePxState
                    val bottomSystemEdgePx = bottomSystemEdgePxState
                    val isInsideSafeZone = startX in dynamicEdgeHorizontalPx..(screenW - dynamicEdgeHorizontalPx) &&
                        startY in edgeVerticalPx..(screenH - edgeVerticalPx)
                    val isInsideVerticalSwipeSafeZone =
                        downPos.y > topSystemEdgePx &&
                        downPos.y < (screenH - bottomSystemEdgePx) &&
                        downPos.x > verticalSideEdgePx &&
                        downPos.x < (screenW - verticalSideEdgePx)

                    var state = GestureState.IDLE
                    var gestureWasDragOrPinch = false
                    var totalDx = 0f
                    var totalDy = 0f
                    var scrubPositionFloat = currentPosProviderState().toFloat()
                    var localVirtualVol = virtualVolState
                    var localVirtualBright = virtualBrightState
                    var preDragBrightness = virtualBrightState
                    var brightnessDragStartRealtimeMs = 0L
                    var brightnessDragEndedByNormalLift = false
                    var horizontalSeekEndedNormally = false
                    var localScale = zoomScaleState
                    var localOffX = zoomOffsetXState
                    var localOffY = zoomOffsetYState
                    var pinchSessionPrepared = false
                    var initialPinchDist = 0f
                    var prevPinchDist = 0f
                    var prevCentroid: Offset? = null
                    var didPinch = false
                    var hadMultiTouch = false
                    var speedHoldRestored = false

                    val longPressJob = scope.launch {
                        delay(400L)
                        if (state == GestureState.IDLE && !hadMultiTouch && isInsideSafeZone) {
                            val cfg = configState
                            when (cfg.longPressAction) {
                                LongPressAction.SPEED_FF -> {
                                    state = GestureState.LONG_PRESS_SPEED
                                    gestureWasDragOrPinch = true
                                    activeGesture = GestureState.LONG_PRESS_SPEED
                                    singleTapJob?.cancel()
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSpeedHoldChange(true, cfg.longPressSpeedMultiplier)
                                }
                                LongPressAction.QUICK_LOCK -> {
                                    gestureWasDragOrPinch = true
                                    singleTapJob?.cancel()
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onQuickLockScreen()
                                }
                                LongPressAction.DISABLED -> {
                                    // Strict 2-finger isolation: single-finger long-press never modifies zoom or aspect ratio.
                                }
                            }
                        }
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val pressedChanges = event.changes.filter { it.pressed }
                            if (pressedChanges.isEmpty()) {
                                val anyChangeConsumed = event.changes.any { it.isConsumed }
                                releaseWasConsumed = anyChangeConsumed
                                val isNormalPointerLift =
                                    event.type == PointerEventType.Release && !anyChangeConsumed
                                if (state == GestureState.VERTICAL_BRIGHTNESS && isNormalPointerLift) {
                                    brightnessDragEndedByNormalLift = true
                                }
                                if (state == GestureState.HORIZONTAL_SEEK && isNormalPointerLift) {
                                    horizontalSeekEndedNormally = true
                                }
                                if (state != GestureState.IDLE || gestureWasDragOrPinch) {
                                    event.changes.forEach { it.consume() }
                                }
                                break
                            }

                            val cfg = configState

                            // 0. FULL GESTURE LOCK while 2.0x Speed hold is active:
                            // Consume all finger movement / stray touches so nothing can leak into
                            // pinch-to-zoom, aspect ratio changes, horizontal seek, or volume/brightness drags.
                            if (state == GestureState.LONG_PRESS_SPEED) {
                                pressedChanges.forEach { it.consume() }
                                continue
                            }

                            // 1. Strict Two-Finger Pinch-to-Zoom & Pan
                            // Requires >= 2 pressed pointers AND genuine scale movement > 0.02f deadzone
                            // before modifying zoomScale or aspectRatioMode.
                            if (pressedChanges.size >= 2) {
                                hadMultiTouch = true
                                longPressJob.cancel()
                                singleTapJob?.cancel()
                                gestureWasDragOrPinch = true

                                if (cfg.pinchZoomEnabled) {
                                    val p1 = pressedChanges[0].position
                                    val p2 = pressedChanges[1].position
                                    val dist = hypot(p2.x - p1.x, p2.y - p1.y).coerceAtLeast(1f)
                                    val centroid = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f)

                                    if (initialPinchDist <= 0f) {
                                        initialPinchDist = dist
                                        prevPinchDist = dist
                                        prevCentroid = centroid
                                        pressedChanges.forEach { it.consume() }
                                        continue
                                    }

                                    val cumulativeZoomDelta = abs((dist / initialPinchDist) - 1f)
                                    val prevC = prevCentroid
                                    val centroidStepDist = if (prevC != null) {
                                        hypot(centroid.x - prevC.x, centroid.y - prevC.y)
                                    } else {
                                        0f
                                    }
                                    val canPanWhileZoomed = cfg.pinchZoomAndPanEnabled &&
                                        localScale > 1.01f &&
                                        centroidStepDist > touchSlopPx * 0.5f

                                    if (!didPinch && (cumulativeZoomDelta > 0.02f || canPanWhileZoomed)) {
                                        didPinch = true
                                        if (!pinchSessionPrepared) {
                                            pinchSessionPrepared = true
                                            localScale = onBeginPinchZoomState().coerceIn(0.25f, 8.0f)
                                            if (localScale <= 1.0f || !cfg.pinchZoomAndPanEnabled) {
                                                localOffX = 0f
                                                localOffY = 0f
                                            }
                                        }
                                        state = GestureState.ZOOM_PAN
                                        isPinching = true
                                        activeGesture = GestureState.ZOOM_PAN
                                        showZoomPill = true
                                        zoomPillHideJob?.cancel()
                                        prevPinchDist = initialPinchDist
                                    }

                                    if (didPinch && prevPinchDist > 0f && prevC != null) {
                                        val pinchSens = cfg.pinchZoomSensitivity.coerceIn(0.5f, 2.0f)
                                        val distRatio = (dist / prevPinchDist).coerceIn(0.5f, 2.0f)
                                        val rawZoomDelta = distRatio - 1f
                                        val scaledZoomFactor = (1f + rawZoomDelta * pinchSens).coerceIn(0.5f, 2.0f)
                                        val prevScale = localScale.coerceIn(0.25f, 8.0f)
                                        val newScale = (prevScale * scaledZoomFactor).coerceIn(0.25f, 8.0f)

                                        val liveW = (if (viewportWidthPxState > 1f) viewportWidthPxState else size.width.toFloat()).coerceAtLeast(1f)
                                        val liveH = (if (viewportHeightPxState > 1f) viewportHeightPxState else size.height.toFloat()).coerceAtLeast(1f)
                                        val vidW = (if (fitVideoDisplayWidthPxState > 1f) fitVideoDisplayWidthPxState else if (videoDisplayWidthPxState > 1f) videoDisplayWidthPxState else liveW).coerceAtLeast(1f)
                                        val vidH = (if (fitVideoDisplayHeightPxState > 1f) fitVideoDisplayHeightPxState else if (videoDisplayHeightPxState > 1f) videoDisplayHeightPxState else liveH).coerceAtLeast(1f)
                                        val maxPanX = ((vidW * newScale - liveW) * 0.5f).coerceAtLeast(0f)
                                        val maxPanY = ((vidH * newScale - liveH) * 0.5f).coerceAtLeast(0f)

                                        if (!cfg.pinchZoomAndPanEnabled || (maxPanX <= 0f && maxPanY <= 0f)) {
                                            // Zoom-only mode or rendered video smaller than viewport: keep cleanly centered with zero drift
                                            localScale = newScale
                                            localOffX = 0f
                                            localOffY = 0f
                                        } else {
                                            // Zoom & Pan mode: zoom toward pinch midpoint + 2-finger pan clamped
                                            // strictly to rendered video bounds vs live viewport dimensions
                                            val centerX = liveW * 0.5f
                                            val centerY = liveH * 0.5f
                                            val d0x = prevC.x - centerX
                                            val d0y = prevC.y - centerY
                                            val d1x = centroid.x - centerX
                                            val d1y = centroid.y - centerY
                                            val scaleRatio = newScale / prevScale
                                            val rawOffX = d1x - (d0x - localOffX) * scaleRatio
                                            val rawOffY = d1y - (d0y - localOffY) * scaleRatio
                                            localScale = newScale
                                            localOffX = if (maxPanX > 0f) rawOffX.coerceIn(-maxPanX, maxPanX) else 0f
                                            localOffY = if (maxPanY > 0f) rawOffY.coerceIn(-maxPanY, maxPanY) else 0f
                                        }
                                        onZoomChange(localScale, localOffX, localOffY)
                                        prevPinchDist = dist
                                        prevCentroid = centroid
                                    }
                                }
                                pressedChanges.forEach { it.consume() }
                                continue
                            }

                            val change = pressedChanges.first()
                            if (hadMultiTouch && state == GestureState.IDLE) {
                                initialPinchDist = 0f
                                prevPinchDist = 0f
                                prevCentroid = null
                                change.consume()
                                continue
                            }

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
                                        gestureWasDragOrPinch = true
                                        isUserScrubbingLocal = true
                                        singleTapJob?.cancel()
                                        activeGesture = GestureState.HORIZONTAL_SEEK
                                        val initialPos = resolveSeekTargetMsState(currentPosProviderState())
                                        seekStartPosMsState.longValue = initialPos
                                        seekTargetPosMsState.longValue = initialPos
                                        scrubPositionFloat = initialPos.toFloat()
                                        seekDeltaMsState.longValue = 0L
                                        onScrubStartState(initialPos, screenW)
                                        totalDx = 0f
                                    } else if (abs(totalDy) > abs(totalDx) * 1.2f && isInsideVerticalSwipeSafeZone) {
                                        if (startX > screenW * 0.5f && cfg.volumeSwipeEnabled) {
                                            state = GestureState.VERTICAL_VOLUME
                                            gestureWasDragOrPinch = true
                                            isVolumeDragging = true
                                            singleTapJob?.cancel()
                                            // Point 6: Read initial volume ONCE on drag start into continuousVolumeFloat;
                                            // NEVER re-read audioManager.getStreamVolume() during continuous drag!
                                            if (virtualVolState <= 1.0f) {
                                                try {
                                                    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                                                    val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                                    val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                                    localVirtualVol = (curVol.toFloat() / maxVol.toFloat()).coerceIn(0f, 1f)
                                                } catch (_: Exception) {
                                                    localVirtualVol = virtualVolState
                                                }
                                            } else {
                                                localVirtualVol = virtualVolState
                                            }
                                            continuousVolumeFloat = localVirtualVol
                                            activeGesture = GestureState.VERTICAL_VOLUME
                                        } else if (startX <= screenW * 0.5f && cfg.brightnessSwipeEnabled) {
                                            state = GestureState.VERTICAL_BRIGHTNESS
                                            gestureWasDragOrPinch = true
                                            isBrightnessDragging = true
                                            singleTapJob?.cancel()
                                            localVirtualBright = virtualBrightState.coerceIn(0f, 1.0f)
                                            preDragBrightness = localVirtualBright
                                            brightnessDragStartRealtimeMs = android.os.SystemClock.elapsedRealtime()
                                            brightnessDragEndedByNormalLift = false
                                            activePreDragBrightness = preDragBrightness
                                            activeBrightnessDragStartMs = brightnessDragStartRealtimeMs
                                            continuousBrightnessFloat = localVirtualBright
                                            activeGesture = GestureState.VERTICAL_BRIGHTNESS
                                        }
                                        totalDy = 0f
                                    }
                                }
                            }

                            when (state) {
                                GestureState.HORIZONTAL_SEEK -> {
                                    change.consume()
                                    val safeDur = durationState.coerceAtLeast(1_000L)
                                    // Base full-screen swipe range driven by Horizontal Swipe Range (Fine 45s / Balanced 90s / Fast 180s)
                                    // scaled by the fine-tune Horizontal Swipe Seek Sensitivity multiplier (0.5x .. 2.5x).
                                    val baseSwipeRangeMs = cfg.horizontalScrubSensitivity.fullSwipeDurationMs.toFloat()
                                    val effectiveSeekRangeMs = (baseSwipeRangeMs * cfg.horizontalSeekSensitivity.coerceIn(0.5f, 2.5f)).toLong()
                                    val msPerPixel = effectiveSeekRangeMs.toFloat() / screenW
                                    scrubPositionFloat = (scrubPositionFloat + delta.x * msPerPixel).coerceIn(0f, safeDur.toFloat())
                                    val clampedTarget = scrubPositionFloat.toLong().coerceIn(0L, safeDur)
                                    val resolvedTarget = resolveSeekTargetMsState(clampedTarget)
                                    seekTargetPosMsState.longValue = resolvedTarget
                                    seekDeltaMsState.longValue = resolvedTarget - seekStartPosMsState.longValue
                                    onScrubMoveState(resolvedTarget, true)
                                }

                                GestureState.VERTICAL_VOLUME -> {
                                    change.consume()
                                    // Point 5 & Point 6: Continuous unquantized 144Hz float volume driven directly by drag delta
                                    val volumeSensitivity = cfg.volumeSwipeSensitivity.coerceIn(0.5f, 2.5f)
                                    val maxVol = if (isBoostState) 2.0f else 1.0f
                                    val prevOver100 = localVirtualVol > 1.0f
                                    val deltaVol = (-delta.y / (screenH * 0.65f)) * volumeSensitivity
                                    localVirtualVol = (localVirtualVol + deltaVol).coerceIn(0f, maxVol)
                                    continuousVolumeFloat = localVirtualVol
                                    val nowOver100 = localVirtualVol > 1.0f
                                    if (!prevOver100 && nowOver100) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onVolumeChange(localVirtualVol)
                                }

                                GestureState.VERTICAL_BRIGHTNESS -> {
                                    change.consume()
                                    // Point 5: Live Brightness Swipe Sensitivity (0.5x .. 2.5x)
                                    val brightnessSensitivity = cfg.brightnessSwipeSensitivity.coerceIn(0.5f, 2.5f)
                                    val deltaBright = (-delta.y / (screenH * 0.65f)) * brightnessSensitivity
                                    localVirtualBright = (localVirtualBright + deltaBright).coerceIn(0f, 1.0f)
                                    continuousBrightnessFloat = localVirtualBright
                                    onBrightnessChangeState(localVirtualBright)
                                }

                                GestureState.LONG_PRESS_SPEED -> {
                                    change.consume()
                                }

                                GestureState.ZOOM_PAN -> {
                                    initialPinchDist = 0f
                                    prevPinchDist = 0f
                                    prevCentroid = null
                                    change.consume()
                                }

                                else -> {}
                            }
                        }
                    } finally {
                        longPressJob.cancel()
                        if (state == GestureState.LONG_PRESS_SPEED && !speedHoldRestored) {
                            speedHoldRestored = true
                            onSpeedHoldChange(false, configState.longPressSpeedMultiplier)
                            activeGesture = GestureState.IDLE
                        }
                        if (state == GestureState.VERTICAL_BRIGHTNESS) {
                            if (!brightnessDragEndedByNormalLift) {
                                val elapsedMs = android.os.SystemClock.elapsedRealtime() - brightnessDragStartRealtimeMs
                                if (elapsedMs in 0L..250L) {
                                    localVirtualBright = preDragBrightness
                                    continuousBrightnessFloat = preDragBrightness
                                    onBrightnessChangeState(preDragBrightness)
                                }
                            }
                            onBrightnessDragEndState(localVirtualBright)
                            activeGesture = GestureState.IDLE
                        }
                        if (state == GestureState.HORIZONTAL_SEEK) {
                            onScrubEndState(seekTargetPosMsState.longValue, !horizontalSeekEndedNormally)
                            activeGesture = GestureState.IDLE
                        }
                        if (gestureWasDragOrPinch || state != GestureState.IDLE) {
                            lastDragGestureEndRealtimeMs = android.os.SystemClock.elapsedRealtime()
                            singleTapJob?.cancel()
                        }
                        isUserScrubbingLocal = false
                        isVolumeDragging = false
                        isBrightnessDragging = false
                        isPinching = false
                    }

                    val cfg = configState
                    when (state) {
                        GestureState.LONG_PRESS_SPEED -> {
                            if (!speedHoldRestored) {
                                speedHoldRestored = true
                                onSpeedHoldChange(false, cfg.longPressSpeedMultiplier)
                            }
                            activeGesture = GestureState.IDLE
                        }

                        GestureState.HORIZONTAL_SEEK -> {
                            // Handled safely in finally block above — NEVER mutate HUD visibility on horizontal seek!
                            activeGesture = GestureState.IDLE
                        }

                        GestureState.VERTICAL_VOLUME,
                        GestureState.VERTICAL_BRIGHTNESS -> {
                            activeGesture = GestureState.IDLE
                        }

                        GestureState.ZOOM_PAN -> {
                            if (didPinch) {
                                onZoomEndState(localScale)
                            }
                            if (didPinch && localScale > 1.01f) {
                                zoomPillHideJob?.cancel()
                                showZoomPill = true
                                zoomPillHideJob = scope.launch {
                                    delay(800L)
                                    showZoomPill = false
                                }
                            } else {
                                zoomPillHideJob?.cancel()
                                showZoomPill = false
                            }
                            activeGesture = GestureState.IDLE
                        }

                        GestureState.IDLE -> {
                            val nowRealtimeMs = android.os.SystemClock.elapsedRealtime()
                            if (downWasConsumed ||
                                releaseWasConsumed ||
                                gestureWasDragOrPinch ||
                                isUserScrubbingLocal ||
                                isVolumeDragging ||
                                isBrightnessDragging ||
                                isPinching ||
                                (nowRealtimeMs - lastDragGestureEndRealtimeMs < 280L)
                            ) {
                                return@awaitEachGesture
                            }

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
                                        onSeekRelativeState(-skipSec * 1_000L)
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
                                        onSeekRelativeState(skipSec * 1_000L)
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
                                            dtMs in 0L..300L &&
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
                                                    onSeekRelativeState(-skipSec * 1_000L)
                                                    rippleCleanupJob?.cancel()
                                                    rippleCleanupJob = scope.launch {
                                                        delay(650L)
                                                        showLeftRipple = false
                                                        accumulatedSkipSec = 0
                                                    }
                                                } else {
                                                    onSingleTapHudToggleState()
                                                }
                                            }
                                            // Middle / Center Zone (offset.x in 0.35f..0.65f): Toggle Play / Pause immediately!
                                            0 -> {
                                                lastTapTimeMs = 0L
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                when (cfg.centerDoubleTapAction) {
                                                    CenterDoubleTapAction.TOGGLE_FIT_CROP -> onToggleFitCropZoomState()
                                                    else -> {
                                                        onTogglePlayPauseState()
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
                                                    onSeekRelativeState(skipSec * 1_000L)
                                                    rippleCleanupJob?.cancel()
                                                    rippleCleanupJob = scope.launch {
                                                        delay(650L)
                                                        showRightRipple = false
                                                        accumulatedSkipSec = 0
                                                    }
                                                } else {
                                                    onSingleTapHudToggleState()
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
                                                SingleTapAction.SHOW_HIDE_HUD -> onSingleTapHudToggleState()
                                                SingleTapAction.PLAY_PAUSE -> onTogglePlayPauseState()
                                            }
                                        } else {
                                            lastTapTimeMs = nowRealtimeMs
                                            lastTapSide = tapSide
                                            lastTapPosition = Offset(startX, startY)
                                            singleTapJob = scope.launch {
                                                delay(260L)
                                                when (cfg.singleTapAction) {
                                                    SingleTapAction.SHOW_HIDE_HUD -> onSingleTapHudToggleState()
                                                    SingleTapAction.PLAY_PAUSE -> onTogglePlayPauseState()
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

        // 1. VOLUME INDICATOR CAPSULE (Point 6: Butter-Smooth 144Hz Continuous Float Fill + HUD-Aware Corridor Fit)
        AnimatedVisibility(
            visible = activeGesture == GestureState.VERTICAL_VOLUME,
            enter = fadeIn(spring(stiffness = 400f)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(spring(stiffness = 380f)) + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(volumeAlignment)
                .graphicsLayer {
                    translationY = verticalMeterShiftYPx
                }
                .then(
                    if (volumeAlignment == Alignment.CenterStart) {
                        Modifier.padding(start = meterEdgePadding)
                    } else {
                        Modifier.padding(end = meterEdgePadding)
                    }
                )
        ) {
            val liveVolume = continuousVolumeFloat
            val volPercent = (liveVolume * 100f).roundToInt().coerceIn(0, 200)
            val isBoostActive = volPercent > 100
            val fillFraction = if (isBoostEnabled) {
                (liveVolume / 2.0f).coerceIn(0f, 1f)
            } else {
                liveVolume.coerceIn(0f, 1f)
            }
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
                isBrightness = false,
                meterHeightDp = verticalMeterHeightDp,
                barSize = gestureConfig.gestureBarSize,
                expandProgress = verticalMeterExpandProgress
            )
        }

        // 2. BRIGHTNESS INDICATOR CAPSULE (Butter-Smooth 144Hz Continuous Float Fill + HUD-Aware Corridor Fit)
        AnimatedVisibility(
            visible = activeGesture == GestureState.VERTICAL_BRIGHTNESS,
            enter = fadeIn(spring(stiffness = 400f)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(spring(stiffness = 380f)) + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(brightnessAlignment)
                .graphicsLayer {
                    translationY = verticalMeterShiftYPx
                }
                .then(
                    if (brightnessAlignment == Alignment.CenterEnd) {
                        Modifier.padding(end = meterEdgePadding)
                    } else {
                        Modifier.padding(start = meterEdgePadding)
                    }
                )
        ) {
            val liveBright = continuousBrightnessFloat.coerceIn(0f, 1f)
            val brightnessPercent = (liveBright * 100f).roundToInt().coerceIn(0, 100)

            ThemedVerticalGestureMeter(
                theme = playerControlsTheme,
                readoutText = "$brightnessPercent",
                fillFraction = liveBright,
                icon = Icons.Default.LightMode,
                accentColor = accentColor,
                isOverdrive = false,
                isBrightness = true,
                meterHeightDp = verticalMeterHeightDp,
                barSize = gestureConfig.gestureBarSize,
                expandProgress = verticalMeterExpandProgress
            )
        }

        // 3. TOP-CENTER HORIZONTAL PRECISION SEEK PILL (hidden when Floating Seek Preview Card handles horizontal swipe)
        AnimatedVisibility(
            visible = activeGesture == GestureState.HORIZONTAL_SEEK && !suppressHorizontalSeekPill,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp)
        ) {
            HorizontalSeekOverlayPill(
                targetPosMsState = seekTargetPosMsState,
                deltaMsState = seekDeltaMsState,
                durationMs = durationMs
            )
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

        // Preserve last non-zero skip delta while fading out so badges never flash "0s"
        val lastNonZeroLeftSkipSec = remember { intArrayOf(-10) }
        val lastNonZeroRightSkipSec = remember { intArrayOf(10) }
        val displayLeftSkipSec = if (accumulatedSkipSec < 0) {
            lastNonZeroLeftSkipSec[0] = accumulatedSkipSec
            accumulatedSkipSec
        } else {
            lastNonZeroLeftSkipSec[0]
        }
        val displayRightSkipSec = if (accumulatedSkipSec > 0) {
            lastNonZeroRightSkipSec[0] = accumulatedSkipSec
            accumulatedSkipSec
        } else {
            lastNonZeroRightSkipSec[0]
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
                label = "${displayLeftSkipSec}s",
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
                label = "+${displayRightSkipSec}s",
                accentColor = accentColor,
                isForward = true
            )
        }

        // 8. Point 7: THEME-AWARE CENTER DOUBLE-TAP PLAY/PAUSE OVERLAY (All 7 PlayerControlsTheme Designs)
        AnimatedVisibility(
            visible = showCenterPlayPauseBadge,
            enter = fadeIn(spring(dampingRatio = 0.82f, stiffness = 520f)) +
                scaleIn(initialScale = 0.72f, animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f)),
            exit = fadeOut(spring(dampingRatio = 0.85f, stiffness = 420f)) +
                scaleOut(targetScale = 1.14f, animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            ThemedCenterPlayPauseOverlay(
                theme = playerControlsTheme,
                isPlaying = isPlaying,
                accentColor = accentColor
            )
        }
    }
}

@Composable
private fun ThemedCenterPlayPauseOverlay(
    theme: PlayerControlsTheme,
    isPlaying: Boolean,
    accentColor: Color
) {
    val glyphIcon = if (isPlaying) Icons.Default.PlayArrow else Icons.Default.Pause
    val glyphDescription = stringResource(if (isPlaying) R.string.cd_playing else R.string.cd_paused)

    when (theme) {
        PlayerControlsTheme.DEFAULT_ONYX_CLASSIC -> {
            // 1. Default Onyx Classic: Clean dark translucent circle with subtle thin rim
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(78.dp)
                    .clip(CircleShape)
                    .background(Color(0xDD0D0F14))
                    .border(
                        width = 1.1.dp,
                        color = Color.White.copy(alpha = 0.24f),
                        shape = CircleShape
                    )
                    .testTag("center_play_pause_feedback_circle")
            ) {
                Icon(
                    imageVector = glyphIcon,
                    contentDescription = glyphDescription,
                    tint = Color(0xFFF7F9FC),
                    modifier = Modifier.size(38.dp)
                )
            }
        }

        PlayerControlsTheme.FROSTED_SQUIRCLE -> {
            // 2. Frosted Squircle: 78dp rounded liquid-glass squircle with luminous top-to-bottom specular border
            val squircleShape = RoundedCornerShape(22.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(78.dp)
                    .clip(squircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xD8202430), Color(0xD811131A))
                        )
                    )
                    .border(
                        width = 1.3.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0x88FFFFFF), Color(0x1EFFFFFF))
                        ),
                        shape = squircleShape
                    )
                    .testTag("center_play_pause_feedback_circle")
            ) {
                Icon(
                    imageVector = glyphIcon,
                    contentDescription = glyphDescription,
                    tint = Color.White,
                    modifier = Modifier.size(38.dp)
                )
            }
        }

        PlayerControlsTheme.MINIMAL_WIREFRAME -> {
            // 3. Minimal Wireframe: Zero-fill ultra-minimal transparent ring with razor-crisp 1.5dp outline
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(74.dp)
                    .clip(CircleShape)
                    .background(Color(0x5506070A))
                    .border(1.5.dp, accentColor.copy(alpha = 0.92f), CircleShape)
                    .testTag("center_play_pause_feedback_circle")
            ) {
                Icon(
                    imageVector = glyphIcon,
                    contentDescription = glyphDescription,
                    tint = accentColor,
                    modifier = Modifier.size(36.dp)
                )
            }
        }

        PlayerControlsTheme.CINEMA_DOCK -> {
            // 4. Cinema Dock: Unified floating smoked-glass stadium dock capsule with warm studio tick accents
            val dockShape = RoundedCornerShape(32.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(96.dp)
                    .height(64.dp)
                    .clip(dockShape)
                    .background(Color(0xEA14151C))
                    .border(1.2.dp, accentColor.copy(alpha = 0.55f), dockShape)
                    .testTag("center_play_pause_feedback_circle")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cy = size.height / 2f
                    val tickColor = accentColor.copy(alpha = 0.45f)
                    drawLine(
                        color = tickColor,
                        start = Offset(14.dp.toPx(), cy - 6.dp.toPx()),
                        end = Offset(14.dp.toPx(), cy + 6.dp.toPx()),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = tickColor,
                        start = Offset(size.width - 14.dp.toPx(), cy - 6.dp.toPx()),
                        end = Offset(size.width - 14.dp.toPx(), cy + 6.dp.toPx()),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                Icon(
                    imageVector = glyphIcon,
                    contentDescription = glyphDescription,
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        PlayerControlsTheme.SEGMENTED_PILL -> {
            // 5. Segmented Pill: Wide segmented capsule pill with split glowing side rim accents
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(104.dp)
                    .height(62.dp)
                    .clip(CircleShape)
                    .background(Color(0xEA161822))
                    .border(1.2.dp, accentColor.copy(alpha = 0.80f), CircleShape)
                    .padding(4.dp)
                    .clip(CircleShape)
                    .background(Color(0xAA0C0D12))
                    .testTag("center_play_pause_feedback_circle")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 4.dp, height = 16.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.85f))
                    )
                    Icon(
                        imageVector = glyphIcon,
                        contentDescription = glyphDescription,
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 4.dp, height = 16.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.85f))
                    )
                }
            }
        }

        PlayerControlsTheme.TACTILE_MATTE -> {
            // 6. Tactile Matte: Deep carbon-matte #0B0B0E circle with concentric dual bevel rings matching bottom controls
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0B0B0E))
                    .border(1.5.dp, Color(0xFF2C2E3A), CircleShape)
                    .padding(4.dp)
                    .clip(CircleShape)
                    .border(0.9.dp, accentColor, CircleShape)
                    .testTag("center_play_pause_feedback_circle")
            ) {
                Icon(
                    imageVector = glyphIcon,
                    contentDescription = glyphDescription,
                    tint = accentColor,
                    modifier = Modifier.size(36.dp)
                )
            }
        }

        PlayerControlsTheme.DYNAMIC_ACCENT_GLOW -> {
            // 7. Dynamic Accent Glow: Floating luminous medallion with clip-free circular halo and clean dark interior
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(104.dp)
                    .drawBehind {
                        val haloRadius = size.minDimension / 2f
                        drawCircle(
                            brush = Brush.radialGradient(
                                0.00f to Color.Transparent,
                                0.72f to Color.Transparent,
                                0.77f to accentColor.copy(alpha = 0.28f),
                                0.88f to accentColor.copy(alpha = 0.10f),
                                0.96f to accentColor.copy(alpha = 0.02f),
                                1.00f to Color.Transparent,
                                center = center,
                                radius = haloRadius
                            ),
                            radius = haloRadius,
                            center = center
                        )
                    }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(Color(0xE811131B))
                        .drawBehind {
                            val r = size.minDimension / 2f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0.00f to Color.Transparent,
                                    0.55f to Color.Transparent,
                                    0.85f to accentColor.copy(alpha = 0.10f),
                                    1.00f to accentColor.copy(alpha = 0.22f),
                                    center = center,
                                    radius = r
                                ),
                                radius = r,
                                center = center
                            )
                        }
                        .border(1.5.dp, accentColor.copy(alpha = 0.90f), CircleShape)
                        .testTag("center_play_pause_feedback_circle")
                ) {
                    Icon(
                        imageVector = glyphIcon,
                        contentDescription = glyphDescription,
                        tint = Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
        }

        PlayerControlsTheme.PURE_GLASS -> {
            // 8. Pure Glass: Curved optical-glass disc with smoked translucent tint, specular rim & inner top crescent
            val rimBrush = Brush.linearGradient(
                0.00f to Color.White.copy(alpha = 0.55f),
                0.50f to Color.White.copy(alpha = 0.12f),
                1.00f to Color.White.copy(alpha = 0.30f)
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.28f))
                    .background(
                        Brush.linearGradient(
                            0.00f to Color.White.copy(alpha = 0.18f),
                            0.48f to Color.White.copy(alpha = 0.04f),
                            1.00f to Color.Transparent
                        )
                    )
                    .drawBehind {
                        val inset = 2.5.dp.toPx()
                        val d = (size.minDimension - inset * 2f).coerceAtLeast(1f)
                        drawArc(
                            color = Color.White.copy(alpha = 0.28f),
                            startAngle = 210f,
                            sweepAngle = 120f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = Size(d, d),
                            style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    .border(1.15.dp, rimBrush, CircleShape)
                    .testTag("center_play_pause_feedback_circle")
            ) {
                Icon(
                    imageVector = glyphIcon,
                    contentDescription = glyphDescription,
                    tint = Color.White,
                    modifier = Modifier.size(38.dp)
                )
            }
        }

        PlayerControlsTheme.MATERIAL_EXPRESSIVE -> {
            // 9. Material Expressive: Cinema-charcoal squircle with hairline & Tone 30-34 primaryContainer core
            val m3Hint = LocalOnyxThemeState.current.m3Primary
            val m3 = remember(accentColor, m3Hint) { resolveM3eCinemaTokens(accentColor, m3Hint) }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(82.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(m3.surfaceContainer)
                    .border(1.dp, m3.hudHairline, RoundedCornerShape(26.dp))
                    .testTag("center_play_pause_feedback_circle")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(m3.primaryContainer)
                ) {
                    Icon(
                        imageVector = glyphIcon,
                        contentDescription = glyphDescription,
                        tint = m3.onPrimaryContainer,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        }

        PlayerControlsTheme.ENDE -> {
            // 10. Ende: Twilight-navy pill circle with antique staff-gold rim & scarf-blue glyph
            val ende = com.example.ui.theme.DefaultEndeHudTokens
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(78.dp)
                    .clip(CircleShape)
                    .background(ende.capsuleFill)
                    .border(
                        width = ende.capsuleBorderWidth,
                        color = ende.capsuleBorder,
                        shape = CircleShape
                    )
                    .testTag("center_play_pause_feedback_circle")
            ) {
                Icon(
                    imageVector = glyphIcon,
                    contentDescription = glyphDescription,
                    tint = ende.iconTint,
                    modifier = Modifier.size(38.dp)
                )
            }
        }
    }
}

internal data class M3eCinemaTokens(
    val surfaceContainerLow: Color = Color(0xF5141519),
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outlineVariant: Color,
    val hudHairline: Color = Color.White.copy(alpha = 0.08f),
    val closeButtonBg: Color = Color(0xFF23262E)
)

private fun m3eCinemaNormalizeHue(hueDeg: Float): Float {
    val m = hueDeg % 360f
    return if (m < 0f) m + 360f else m
}

private fun m3eCinemaSaturation(color: Color): Float {
    val r = color.red.coerceIn(0f, 1f)
    val g = color.green.coerceIn(0f, 1f)
    val b = color.blue.coerceIn(0f, 1f)
    val maxC = maxOf(r, g, b)
    val minC = minOf(r, g, b)
    val delta = maxC - minC
    if (delta < 0.0001f) return 0f
    val l = (maxC + minC) * 0.5f
    val denom = (1f - kotlin.math.abs(2f * l - 1f)).coerceAtLeast(0.0001f)
    return (delta / denom).coerceIn(0f, 1f)
}

private fun m3eCinemaExtractHue(color: Color, fallbackHue: Float = 218f): Float {
    val r = color.red.coerceIn(0f, 1f)
    val g = color.green.coerceIn(0f, 1f)
    val b = color.blue.coerceIn(0f, 1f)
    val maxC = maxOf(r, g, b)
    val minC = minOf(r, g, b)
    val delta = maxC - minC
    if (delta < 0.01f) return fallbackHue
    val raw = when (maxC) {
        r -> 60f * (((g - b) / delta) % 6f)
        g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }
    return m3eCinemaNormalizeHue(raw)
}

private fun m3eCinemaColorFromHsl(hueDeg: Float, saturation: Float, lightness: Float): Color {
    val h = m3eCinemaNormalizeHue(hueDeg)
    val s = saturation.coerceIn(0f, 1f)
    val l = lightness.coerceIn(0f, 1f)
    val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
    val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
    val m = l - c / 2f
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = 1f
    )
}

internal fun resolveM3eCinemaTokens(
    accentColor: Color,
    m3PrimaryHint: Color = Color.Unspecified
): M3eCinemaTokens {
    // Deep near-neutral Cinema-Charcoal M3E HUD Palette (zero muddy dark navy over video).
    val accentIsChromatic = m3eCinemaSaturation(accentColor) >= 0.08f
    val hintIsChromatic = m3PrimaryHint != Color.Unspecified && m3eCinemaSaturation(m3PrimaryHint) >= 0.08f
    val seedHue = when {
        accentIsChromatic -> m3eCinemaExtractHue(accentColor, fallbackHue = 218f)
        hintIsChromatic -> m3eCinemaExtractHue(m3PrimaryHint, fallbackHue = 218f)
        else -> 218f
    }
    val hueTintSource = m3eCinemaColorFromHsl(seedHue, 0.55f, 0.50f)

    // Near-neutral obsidian charcoal bases blended with at most 3%-4% accent hue
    val drawerSurface = androidx.compose.ui.graphics.lerp(Color(0xFF141519), hueTintSource, 0.03f)
        .copy(alpha = 0.96f)
    val hudSurface = androidx.compose.ui.graphics.lerp(Color(0xFF17181C), hueTintSource, 0.04f)
        .copy(alpha = 0.92f)
    val tileSurface = androidx.compose.ui.graphics.lerp(Color(0xFF202228), hueTintSource, 0.04f)
        .copy(alpha = 0.96f)
    val tileSurfaceElevated = androidx.compose.ui.graphics.lerp(Color(0xFF272A32), hueTintSource, 0.04f)
        .copy(alpha = 0.98f)
    val closeButtonSurface = androidx.compose.ui.graphics.lerp(Color(0xFF23262E), hueTintSource, 0.03f)
        .copy(alpha = 1f)

    // Vibrant Tone 80-84 hero accent + high-contrast Tone 12-16 icon ink
    val primary = m3eCinemaColorFromHsl(seedHue, 0.62f, 0.81f)
    val onPrimary = m3eCinemaColorFromHsl(seedHue, 0.62f, 0.14f)

    // Distinct luminous Tone 30-34 active container + bright Tone 92 ink
    val primaryContainer = m3eCinemaColorFromHsl(seedHue, 0.48f, 0.31f)
    val onPrimaryContainer = m3eCinemaColorFromHsl(seedHue, 0.44f, 0.92f)
    val secondaryContainer = m3eCinemaColorFromHsl(seedHue, 0.38f, 0.32f)
    val onSecondaryContainer = m3eCinemaColorFromHsl(seedHue, 0.38f, 0.92f)

    return M3eCinemaTokens(
        surfaceContainerLow = drawerSurface,
        surfaceContainer = hudSurface,
        surfaceContainerHigh = tileSurface,
        surfaceContainerHighest = tileSurfaceElevated,
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        onSurface = Color(0xFFECEEF2).copy(alpha = 0.92f),
        onSurfaceVariant = Color(0xFFB8BCC6),
        outlineVariant = Color(0xFF454A56),
        hudHairline = Color.White.copy(alpha = 0.08f),
        closeButtonBg = closeButtonSurface
    )
}

internal data class HudFittedMeterGeometry(
    val heightDp: Dp,
    val shiftYPx: Float
)

internal fun defaultVerticalMeterHeightDp(theme: PlayerControlsTheme): Dp = when (theme) {
    PlayerControlsTheme.DEFAULT_ONYX_CLASSIC -> 156.dp
    PlayerControlsTheme.FROSTED_SQUIRCLE -> 160.dp
    PlayerControlsTheme.MINIMAL_WIREFRAME -> 156.dp
    PlayerControlsTheme.CINEMA_DOCK -> 162.dp
    PlayerControlsTheme.SEGMENTED_PILL -> 164.dp
    PlayerControlsTheme.TACTILE_MATTE -> 162.dp
    PlayerControlsTheme.DYNAMIC_ACCENT_GLOW -> 158.dp
    PlayerControlsTheme.PURE_GLASS -> 158.dp
    PlayerControlsTheme.MATERIAL_EXPRESSIVE -> 160.dp
    PlayerControlsTheme.ENDE -> 158.dp
}

internal fun expandedVerticalMeterHeightDp(
    theme: PlayerControlsTheme,
    barSize: GestureBarSize,
    viewportHeightPx: Float = 0f,
    densityPxPerDp: Float = 0f
): Dp {
    val baseHeight = defaultVerticalMeterHeightDp(theme)
    val presetHeight = when (barSize) {
        GestureBarSize.DEFAULT -> return baseHeight
        GestureBarSize.MEDIUM -> (baseHeight + 22.dp).coerceIn(176.dp, 184.dp)
        GestureBarSize.LARGE -> (baseHeight + 52.dp).coerceIn(204.dp, 214.dp)
    }
    if (viewportHeightPx > 0f && densityPxPerDp > 0f) {
        val viewportHeightDp = viewportHeightPx / densityPxPerDp
        val maxAllowedDp = (viewportHeightDp * 0.56f).dp.coerceAtLeast(baseHeight)
        return presetHeight.coerceAtMost(maxAllowedDp)
    }
    return presetHeight
}

internal fun computeHudFittedMeterGeometry(
    rootHeightPx: Float,
    cachedRibbonDiscBottomYPx: Float,
    cachedSliderCenterFromBottomPx: Float,
    originalPillHeightDp: Dp,
    densityPxPerDp: Float,
    extraTopClearanceDp: Dp = 0.dp
): HudFittedMeterGeometry {
    if (
        rootHeightPx <= 0f ||
        cachedRibbonDiscBottomYPx <= 0f ||
        cachedSliderCenterFromBottomPx <= 0f ||
        densityPxPerDp <= 0f
    ) {
        return HudFittedMeterGeometry(heightDp = originalPillHeightDp, shiftYPx = 0f)
    }
    val clearancePx = 5f * densityPxPerDp
    val extraTopPx = extraTopClearanceDp.value * densityPxPerDp
    val sliderHalfVisualPx = 8f * densityPxPerDp
    val safeTopYPx = cachedRibbonDiscBottomYPx + clearancePx + extraTopPx
    val safeBottomYPx = ((rootHeightPx - cachedSliderCenterFromBottomPx - sliderHalfVisualPx) - clearancePx)
        .coerceAtLeast(safeTopYPx)
    val minCorridorPx = (116f - extraTopClearanceDp.value).coerceAtLeast(98f) * densityPxPerDp
    val openCorridorHeightPx = (safeBottomYPx - safeTopYPx).coerceAtLeast(minCorridorPx)
    val hudFittedHeightDp = (openCorridorHeightPx / densityPxPerDp).dp.coerceAtMost(originalPillHeightDp)
    val corridorMidYPx = (safeTopYPx + safeBottomYPx) / 2f
    val hudFittedShiftYPx = corridorMidYPx - (rootHeightPx / 2f)
    return HudFittedMeterGeometry(
        heightDp = hudFittedHeightDp,
        shiftYPx = hudFittedShiftYPx
    )
}

@Composable
private fun ThemedVerticalGestureMeter(
    theme: PlayerControlsTheme,
    readoutText: String,
    fillFraction: Float,
    icon: ImageVector,
    accentColor: Color,
    isOverdrive: Boolean,
    isBrightness: Boolean,
    meterHeightDp: Dp = defaultVerticalMeterHeightDp(theme),
    barSize: GestureBarSize = GestureBarSize.DEFAULT,
    expandProgress: Float = 0f
) {
    val activeFillColor = when {
        isOverdrive -> NocturneAmber
        isBrightness && theme == PlayerControlsTheme.DEFAULT_ONYX_CLASSIC -> NocturneAmber
        else -> accentColor
    }
    val expandFactor = if (barSize == GestureBarSize.DEFAULT) 0f else expandProgress.coerceIn(0f, 1f)
    val targetWidthExtraDp = when (barSize) {
        GestureBarSize.DEFAULT -> 0f
        GestureBarSize.MEDIUM -> 4f
        GestureBarSize.LARGE -> 8f
    }
    val targetTrackExtraDp = when (barSize) {
        GestureBarSize.DEFAULT -> 0f
        GestureBarSize.MEDIUM -> 1.5f
        GestureBarSize.LARGE -> 3f
    }
    val targetIconExtraDp = when (barSize) {
        GestureBarSize.DEFAULT -> 0f
        GestureBarSize.MEDIUM -> 2f
        GestureBarSize.LARGE -> 4f
    }
    val targetFontExtraSp = when (barSize) {
        GestureBarSize.DEFAULT -> 0f
        GestureBarSize.MEDIUM -> 1.2f
        GestureBarSize.LARGE -> 2.5f
    }
    val targetLineHeightExtraSp = when (barSize) {
        GestureBarSize.DEFAULT -> 0f
        GestureBarSize.MEDIUM -> 1.5f
        GestureBarSize.LARGE -> 3.0f
    }
    val targetPadExtraDp = when (barSize) {
        GestureBarSize.DEFAULT -> 0f
        GestureBarSize.MEDIUM -> 1.5f
        GestureBarSize.LARGE -> 3f
    }
    val targetHPadExtraDp = when (barSize) {
        GestureBarSize.DEFAULT -> 0f
        GestureBarSize.MEDIUM -> 0.5f
        GestureBarSize.LARGE -> 1f
    }
    val targetGapExtraDp = when (barSize) {
        GestureBarSize.DEFAULT -> 0f
        GestureBarSize.MEDIUM -> 1f
        GestureBarSize.LARGE -> 2f
    }
    val targetBadgeWidthExtraDp = when (barSize) {
        GestureBarSize.DEFAULT -> 0f
        GestureBarSize.MEDIUM -> 4f
        GestureBarSize.LARGE -> 8f
    }
    val targetFaderCapWExtraDp = when (barSize) {
        GestureBarSize.DEFAULT -> 0f
        GestureBarSize.MEDIUM -> 3f
        GestureBarSize.LARGE -> 6f
    }
    val targetFaderCapHExtraDp = when (barSize) {
        GestureBarSize.DEFAULT -> 0f
        GestureBarSize.MEDIUM -> 1f
        GestureBarSize.LARGE -> 2f
    }
    val targetTickHalfWExtraDp = when (barSize) {
        GestureBarSize.DEFAULT -> 0f
        GestureBarSize.MEDIUM -> 1.5f
        GestureBarSize.LARGE -> 3f
    }
    val targetTickStrokeExtraDp = when (barSize) {
        GestureBarSize.DEFAULT -> 0f
        GestureBarSize.MEDIUM -> 0.4f
        GestureBarSize.LARGE -> 0.8f
    }

    val widthExtraDp = (targetWidthExtraDp * expandFactor).dp
    val trackExtraDp = (targetTrackExtraDp * expandFactor).dp
    val iconExtraDp = (targetIconExtraDp * expandFactor).dp
    val padExtraDp = (targetPadExtraDp * expandFactor).dp
    val hPadExtraDp = (targetHPadExtraDp * expandFactor).dp
    val gapExtraDp = (targetGapExtraDp * expandFactor).dp
    val badgeWidthExtraDp = (targetBadgeWidthExtraDp * expandFactor).dp
    val faderCapWExtraDp = (targetFaderCapWExtraDp * expandFactor).dp
    val faderCapHExtraDp = (targetFaderCapHExtraDp * expandFactor).dp
    val tickHalfWExtraDp = (targetTickHalfWExtraDp * expandFactor).dp
    val tickStrokeExtraDp = (targetTickStrokeExtraDp * expandFactor).dp

    val baseReadoutFontSp = if (readoutText.length >= 4) 10f else 11f
    val readoutFontSize = (baseReadoutFontSp + targetFontExtraSp * expandFactor).sp
    val readoutLineHeight = (14f + targetLineHeightExtraSp * expandFactor).sp
    val isCompacted = meterHeightDp < defaultVerticalMeterHeightDp(theme) - 0.5.dp
    val verticalPadDp = (if (isCompacted) 8.dp else 10.dp) + padExtraDp

    when (theme) {
        PlayerControlsTheme.DEFAULT_ONYX_CLASSIC -> {
            val meterWidth = 38.dp + widthExtraDp
            val cornerRadius = meterWidth / 2f
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(meterWidth)
                    .height(meterHeightDp)
                    .clip(RoundedCornerShape(cornerRadius))
                    .background(NocturneGlassStrong)
                    .border(
                        width = 1.dp,
                        color = if (isOverdrive) NocturneAmber.copy(alpha = 0.75f) else NocturneBorderHighlight,
                        shape = RoundedCornerShape(cornerRadius)
                    )
                    .padding(vertical = verticalPadDp, horizontal = 3.dp + hPadExtraDp)
            ) {
                Text(
                    text = readoutText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = readoutFontSize,
                    lineHeight = readoutLineHeight,
                    maxLines = 1,
                    softWrap = false,
                    color = if (isOverdrive) NocturneAmber else TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp + gapExtraDp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .width(6.dp + trackExtraDp)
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
                Spacer(modifier = Modifier.height(6.dp + gapExtraDp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isOverdrive || isBrightness) NocturneAmber else TextPrimary,
                    modifier = Modifier.size(16.dp + iconExtraDp)
                )
            }
        }

        PlayerControlsTheme.FROSTED_SQUIRCLE -> {
            // 42dp-wide 14dp-rounded vertical glass chamber that fills entirely from bottom to top like liquid glass
            val chamberShape = RoundedCornerShape(14.dp)
            Box(
                modifier = Modifier
                    .width(42.dp + widthExtraDp)
                    .height(meterHeightDp)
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
                        .padding(vertical = verticalPadDp)
                ) {
                    Text(
                        text = readoutText,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = readoutFontSize,
                        lineHeight = readoutLineHeight,
                        maxLines = 1,
                        softWrap = false,
                        color = if (isOverdrive) NocturneAmber else Color.White
                    )
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isOverdrive) NocturneAmber else Color.White,
                        modifier = Modifier.size(17.dp + iconExtraDp)
                    )
                }
            }
        }

        PlayerControlsTheme.MINIMAL_WIREFRAME -> {
            // Ultra-minimal 4dp exposed vertical track with a fixed-width percentage badge & fixed-width slider column
            // so 2-digit -> 3-digit boost transitions (97% -> 200%) and icon swaps never shift the track horizontally
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.height(meterHeightDp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(52.dp + badgeWidthExtraDp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xCC0A0A0E))
                        .border(1.2.dp, activeFillColor, RoundedCornerShape(8.dp))
                        .padding(horizontal = 4.dp + hPadExtraDp, vertical = 4.dp + (padExtraDp * 0.5f))
                ) {
                    Text(
                        text = if (readoutText.endsWith("%")) readoutText else "$readoutText%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = readoutFontSize,
                        lineHeight = readoutLineHeight,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        color = activeFillColor
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(24.dp + trackExtraDp)
                        .fillMaxHeight()
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .width(4.dp + trackExtraDp)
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
                    Spacer(modifier = Modifier.height(6.dp + gapExtraDp))
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = activeFillColor,
                        modifier = Modifier.size(15.dp + iconExtraDp)
                    )
                }
            }
        }

        PlayerControlsTheme.CINEMA_DOCK -> {
            // Vertical meter with crisp horizontal tick marks along the vertical bar
            val meterWidth = 42.dp + widthExtraDp
            val cornerRadius = meterWidth / 2f
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(meterWidth)
                    .height(meterHeightDp)
                    .clip(RoundedCornerShape(cornerRadius))
                    .background(Color(0xEE14151C))
                    .border(1.dp, activeFillColor.copy(alpha = 0.45f), RoundedCornerShape(cornerRadius))
                    .padding(vertical = verticalPadDp, horizontal = 5.dp + hPadExtraDp)
            ) {
                Text(
                    text = readoutText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = readoutFontSize,
                    lineHeight = readoutLineHeight,
                    maxLines = 1,
                    softWrap = false,
                    color = if (isOverdrive) NocturneAmber else Color.White
                )
                Spacer(modifier = Modifier.height(6.dp + gapExtraDp))
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val tickCount = 12
                    val stepY = size.height / tickCount.toFloat()
                    val cx = size.width / 2f
                    val tickStrokePx = (2.dp + tickStrokeExtraDp).toPx()
                    for (i in 0..tickCount) {
                        val y = size.height - (i * stepY)
                        val tickFrac = i.toFloat() / tickCount.toFloat()
                        val lit = tickFrac <= fillFraction + 0.02f
                        val halfW = ((if (i % 3 == 0) 8.dp else 5.dp) + tickHalfWExtraDp).toPx()
                        drawLine(
                            color = if (lit) activeFillColor else Color.White.copy(alpha = 0.20f),
                            start = Offset(cx - halfW, y),
                            end = Offset(cx + halfW, y),
                            strokeWidth = tickStrokePx,
                            cap = StrokeCap.Round
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp + gapExtraDp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = activeFillColor,
                    modifier = Modifier.size(16.dp + iconExtraDp)
                )
            }
        }

        PlayerControlsTheme.SEGMENTED_PILL -> {
            // Split into a detached top number circle + bottom vertical pill track
            val meterWidth = 36.dp + widthExtraDp
            val cornerRadius = meterWidth / 2f
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp + gapExtraDp),
                modifier = Modifier.height(meterHeightDp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(meterWidth)
                        .clip(CircleShape)
                        .background(Color(0xEE181A22))
                        .border(1.dp, activeFillColor.copy(alpha = 0.7f), CircleShape)
                ) {
                    Text(
                        text = readoutText,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = readoutFontSize,
                        lineHeight = readoutLineHeight,
                        maxLines = 1,
                        softWrap = false,
                        color = if (isOverdrive) NocturneAmber else Color.White
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(meterWidth)
                        .weight(1f)
                        .clip(RoundedCornerShape(cornerRadius))
                        .background(Color(0xEE181A22))
                        .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(cornerRadius))
                        .padding(vertical = 8.dp + padExtraDp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .width(8.dp + trackExtraDp)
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
                    Spacer(modifier = Modifier.height(6.dp + gapExtraDp))
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isOverdrive) NocturneAmber else Color.White,
                        modifier = Modifier.size(15.dp + iconExtraDp)
                    )
                }
            }
        }

        PlayerControlsTheme.TACTILE_MATTE -> {
            // Studio-fader slot with a horizontal knurled fader cap on the fill level
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(42.dp + widthExtraDp)
                    .height(meterHeightDp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0B0B0E))
                    .border(1.5.dp, Color(0xFF282A34), RoundedCornerShape(12.dp))
                    .padding(2.dp)
                    .border(0.8.dp, activeFillColor.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(vertical = 8.dp + padExtraDp, horizontal = 4.dp + hPadExtraDp)
            ) {
                Text(
                    text = readoutText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = readoutFontSize,
                    lineHeight = readoutLineHeight,
                    maxLines = 1,
                    softWrap = false,
                    color = activeFillColor
                )
                Spacer(modifier = Modifier.height(6.dp + gapExtraDp))
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val cx = size.width / 2f
                    val slotW = (4.dp + trackExtraDp).toPx()
                    val slotCorner = slotW / 2f
                    // Fader slot
                    drawRoundRect(
                        color = Color(0xFF1C1E26),
                        topLeft = Offset(cx - slotW / 2f, 0f),
                        size = Size(slotW, size.height),
                        cornerRadius = CornerRadius(slotCorner)
                    )
                    val capY = (size.height * (1f - fillFraction)).coerceIn(4.dp.toPx(), size.height - 4.dp.toPx())
                    // Lit lower slot
                    drawRoundRect(
                        color = activeFillColor,
                        topLeft = Offset(cx - slotW / 2f, capY),
                        size = Size(slotW, (size.height - capY).coerceAtLeast(0f)),
                        cornerRadius = CornerRadius(slotCorner)
                    )
                    // Horizontal knurled fader cap
                    val capW = (20.dp + faderCapWExtraDp).toPx()
                    val capH = (7.dp + faderCapHExtraDp).toPx()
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
                Spacer(modifier = Modifier.height(6.dp + gapExtraDp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isOverdrive) NocturneAmber else Color.White,
                    modifier = Modifier.size(15.dp + iconExtraDp)
                )
            }
        }

        PlayerControlsTheme.DYNAMIC_ACCENT_GLOW -> {
            // Dynamically adopts active Curated Accent Color with soft radial outer glow and accent-tinted frosted borders
            val meterWidth = 40.dp + widthExtraDp
            val cornerRadius = meterWidth / 2f
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .shadow(
                        elevation = 16.dp,
                        shape = RoundedCornerShape(cornerRadius),
                        ambientColor = activeFillColor,
                        spotColor = activeFillColor
                    )
                    .width(meterWidth)
                    .height(meterHeightDp)
                    .clip(RoundedCornerShape(cornerRadius))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xEE161820),
                                activeFillColor.copy(alpha = 0.22f)
                            )
                        )
                    )
                    .border(1.3.dp, activeFillColor.copy(alpha = 0.85f), RoundedCornerShape(cornerRadius))
                    .padding(vertical = verticalPadDp, horizontal = 3.dp + hPadExtraDp)
            ) {
                Text(
                    text = readoutText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = readoutFontSize,
                    lineHeight = readoutLineHeight,
                    maxLines = 1,
                    softWrap = false,
                    color = activeFillColor
                )
                Spacer(modifier = Modifier.height(6.dp + gapExtraDp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .width(7.dp + trackExtraDp)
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
                Spacer(modifier = Modifier.height(6.dp + gapExtraDp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = activeFillColor,
                    modifier = Modifier.size(16.dp + iconExtraDp)
                )
            }
        }

        PlayerControlsTheme.PURE_GLASS -> {
            // 8. Pure Glass: Translucent optical-glass pill chamber with specular rim & luminous frosted bar
            val meterWidth = 40.dp + widthExtraDp
            val cornerRadius = meterWidth / 2f
            val rimBrush = Brush.linearGradient(
                0.00f to Color.White.copy(alpha = 0.52f),
                0.50f to Color.White.copy(alpha = 0.12f),
                1.00f to Color.White.copy(alpha = 0.28f)
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(meterWidth)
                    .height(meterHeightDp)
                    .clip(RoundedCornerShape(cornerRadius))
                    .background(Color.Black.copy(alpha = 0.28f))
                    .background(
                        Brush.linearGradient(
                            0.00f to Color.White.copy(alpha = 0.16f),
                            0.46f to Color.White.copy(alpha = 0.04f),
                            1.00f to Color.Transparent
                        )
                    )
                    .border(1.1.dp, rimBrush, RoundedCornerShape(cornerRadius))
                    .padding(vertical = verticalPadDp, horizontal = 3.dp + hPadExtraDp)
            ) {
                Text(
                    text = readoutText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = readoutFontSize,
                    lineHeight = readoutLineHeight,
                    maxLines = 1,
                    softWrap = false,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp + gapExtraDp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .width(7.dp + trackExtraDp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
                        .border(0.6.dp, Color.White.copy(alpha = 0.24f), CircleShape),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(fillFraction)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.90f))
                    )
                }
                Spacer(modifier = Modifier.height(6.dp + gapExtraDp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp + iconExtraDp)
                )
            }
        }

        PlayerControlsTheme.MATERIAL_EXPRESSIVE -> {
            // 9. Material Expressive: Cinema-charcoal rounded capsule with 1dp hairline & vibrant primary fill
            val m3Hint = LocalOnyxThemeState.current.m3Primary
            val m3 = remember(accentColor, m3Hint) { resolveM3eCinemaTokens(accentColor, m3Hint) }
            val meterWidth = 44.dp + widthExtraDp
            val cornerRadius = meterWidth / 2f
            val meterShape = RoundedCornerShape(cornerRadius)
            val meterFill = when {
                isOverdrive -> NocturneAmber
                fillFraction <= 0.001f -> m3.onSurfaceVariant.copy(alpha = 0.50f)
                else -> m3.primary
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(meterWidth)
                    .height(meterHeightDp)
                    .clip(meterShape)
                    .background(m3.surfaceContainer)
                    .border(1.dp, m3.hudHairline, meterShape)
                    .padding(vertical = verticalPadDp, horizontal = 4.dp + hPadExtraDp)
            ) {
                Text(
                    text = readoutText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = readoutFontSize,
                    lineHeight = readoutLineHeight,
                    maxLines = 1,
                    softWrap = false,
                    color = m3.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp + gapExtraDp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .width(10.dp + trackExtraDp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(fillFraction)
                            .clip(CircleShape)
                            .background(meterFill)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp + gapExtraDp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(24.dp + iconExtraDp)
                        .clip(CircleShape)
                        .background(m3.primaryContainer)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = m3.onPrimaryContainer,
                        modifier = Modifier.size(14.dp + iconExtraDp)
                    )
                }
            }
        }

        PlayerControlsTheme.ENDE -> {
            // 10. Ende: Twilight-navy capsule with gold hairline & scarf-blue fill
            val ende = com.example.ui.theme.DefaultEndeHudTokens
            val meterWidth = 40.dp + widthExtraDp
            val cornerRadius = meterWidth / 2f
            val meterShape = RoundedCornerShape(cornerRadius)
            val meterFill = if (isOverdrive) ende.rubyHighlight else ende.staffGold
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(meterWidth)
                    .height(meterHeightDp)
                    .clip(meterShape)
                    .background(ende.capsuleFill)
                    .border(ende.capsuleBorderWidth, if (isOverdrive) ende.rubyHighlight.copy(alpha = 0.72f) else ende.capsuleBorder, meterShape)
                    .padding(vertical = verticalPadDp, horizontal = 3.dp + hPadExtraDp)
            ) {
                Text(
                    text = readoutText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = readoutFontSize,
                    lineHeight = readoutLineHeight,
                    maxLines = 1,
                    softWrap = false,
                    color = if (isOverdrive) ende.rubyHighlight else ende.iconTint
                )
                Spacer(modifier = Modifier.height(6.dp + gapExtraDp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .width(6.dp + trackExtraDp)
                        .clip(CircleShape)
                        .background(ende.iconTint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(fillFraction)
                            .clip(CircleShape)
                            .background(meterFill)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp + gapExtraDp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ende.activeToggleFill,
                    modifier = Modifier.size(16.dp + iconExtraDp)
                )
            }
        }
    }
}

@Composable
private fun DoubleTapSkipBadgeContent(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    textColor: Color,
    iconSize: Dp,
    labelFontSize: TextUnit,
    textShadow: Shadow
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = label,
            style = TextStyle(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = labelFontSize,
                lineHeight = (labelFontSize.value + 2f).sp,
                color = textColor,
                shadow = textShadow
            ),
            maxLines = 1,
            softWrap = false
        )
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
    val badgeTestTag = if (isForward) "double_tap_skip_forward_badge" else "double_tap_skip_rewind_badge"
    val legibleTextShadow = remember {
        Shadow(
            color = Color(0xBF000000),
            offset = Offset(0f, 1.5f),
            blurRadius = 4f
        )
    }
    val stackedIconSize = 24.dp
    val capsuleIconSize = 22.dp
    val stackedLabelSize = 13.5.sp
    val capsuleLabelSize = 13.sp

    when (theme) {
        PlayerControlsTheme.DEFAULT_ONYX_CLASSIC -> {
            // 1. Default Onyx Classic: Translucent obsidian circle with subtle top sheen & thin platinum rim
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(Color(0xDD11131A))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x16FFFFFF), Color.Transparent)
                        )
                    )
                    .border(
                        width = 1.1.dp,
                        color = Color(0x38FFFFFF),
                        shape = CircleShape
                    )
                    .testTag(badgeTestTag)
            ) {
                DoubleTapSkipBadgeContent(
                    icon = icon,
                    label = label,
                    iconTint = Color(0xFFF7F9FC),
                    textColor = Color(0xFFF7F9FC),
                    iconSize = stackedIconSize,
                    labelFontSize = stackedLabelSize,
                    textShadow = legibleTextShadow
                )
            }
        }

        PlayerControlsTheme.FROSTED_SQUIRCLE -> {
            // 2. Frosted Squircle: Liquid-glass frosted squircle with top-to-bottom specular border
            val squircleShape = RoundedCornerShape(20.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(width = 82.dp, height = 78.dp)
                    .clip(squircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xDC222634), Color(0xD812141C))
                        )
                    )
                    .border(
                        width = 1.25.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0x78FFFFFF), Color(0x1CFFFFFF))
                        ),
                        shape = squircleShape
                    )
                    .testTag(badgeTestTag)
            ) {
                DoubleTapSkipBadgeContent(
                    icon = icon,
                    label = label,
                    iconTint = Color.White,
                    textColor = Color(0xFFF7F9FC),
                    iconSize = stackedIconSize,
                    labelFontSize = stackedLabelSize,
                    textShadow = legibleTextShadow
                )
            }
        }

        PlayerControlsTheme.MINIMAL_WIREFRAME -> {
            // 3. Minimal Wireframe: Translucent hollow circle with razor-crisp accent wireframe ring
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(78.dp)
                    .clip(CircleShape)
                    .background(Color(0x6606070A))
                    .border(
                        width = 1.4.dp,
                        color = accentColor.copy(alpha = 0.90f),
                        shape = CircleShape
                    )
                    .testTag(badgeTestTag)
            ) {
                DoubleTapSkipBadgeContent(
                    icon = icon,
                    label = label,
                    iconTint = accentColor,
                    textColor = Color(0xFFF7F9FC),
                    iconSize = stackedIconSize,
                    labelFontSize = stackedLabelSize,
                    textShadow = legibleTextShadow
                )
            }
        }

        PlayerControlsTheme.CINEMA_DOCK -> {
            // 4. Cinema Dock: Floating smoked-glass stadium dock capsule with warm studio tick accents
            val dockShape = RoundedCornerShape(33.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(width = 94.dp, height = 66.dp)
                    .clip(dockShape)
                    .background(Color(0xEA14161E))
                    .border(
                        width = 1.15.dp,
                        color = accentColor.copy(alpha = 0.52f),
                        shape = dockShape
                    )
                    .testTag(badgeTestTag)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cy = size.height / 2f
                    val tickColor = accentColor.copy(alpha = 0.45f)
                    val tickInset = 12.dp.toPx()
                    val tickHalfH = 5.5.dp.toPx()
                    val tickStroke = 1.5.dp.toPx()
                    drawLine(
                        color = tickColor,
                        start = Offset(tickInset, cy - tickHalfH),
                        end = Offset(tickInset, cy + tickHalfH),
                        strokeWidth = tickStroke,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = tickColor,
                        start = Offset(size.width - tickInset, cy - tickHalfH),
                        end = Offset(size.width - tickInset, cy + tickHalfH),
                        strokeWidth = tickStroke,
                        cap = StrokeCap.Round
                    )
                }
                DoubleTapSkipBadgeContent(
                    icon = icon,
                    label = label,
                    iconTint = Color.White,
                    textColor = Color(0xFFF7F9FC),
                    iconSize = capsuleIconSize,
                    labelFontSize = capsuleLabelSize,
                    textShadow = legibleTextShadow
                )
            }
        }

        PlayerControlsTheme.SEGMENTED_PILL -> {
            // 5. Segmented Pill: Compact stadium capsule pill with recessed dark core & glowing side rim accents
            val pillShape = RoundedCornerShape(50)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(width = 98.dp, height = 62.dp)
                    .clip(pillShape)
                    .background(Color(0xEA161822))
                    .border(
                        width = 1.15.dp,
                        color = accentColor.copy(alpha = 0.76f),
                        shape = pillShape
                    )
                    .padding(3.5.dp)
                    .clip(pillShape)
                    .background(Color(0xAA0C0D12))
                    .testTag(badgeTestTag)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 3.dp, height = 14.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.85f))
                    )
                    DoubleTapSkipBadgeContent(
                        icon = icon,
                        label = label,
                        iconTint = Color.White,
                        textColor = Color(0xFFF7F9FC),
                        iconSize = capsuleIconSize,
                        labelFontSize = capsuleLabelSize,
                        textShadow = legibleTextShadow
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 3.dp, height = 14.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.85f))
                    )
                }
            }
        }

        PlayerControlsTheme.TACTILE_MATTE -> {
            // 6. Tactile Matte: Carbon-matte #0B0B0E circle with precision dual concentric bevel rings
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(Color(0xF50B0B0E))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0x18FFFFFF), Color.Transparent)
                        )
                    )
                    .border(
                        width = 1.4.dp,
                        color = Color(0xFF2C2E3A),
                        shape = CircleShape
                    )
                    .padding(4.dp)
                    .clip(CircleShape)
                    .border(
                        width = 0.9.dp,
                        color = accentColor.copy(alpha = 0.85f),
                        shape = CircleShape
                    )
                    .testTag(badgeTestTag)
            ) {
                DoubleTapSkipBadgeContent(
                    icon = icon,
                    label = label,
                    iconTint = accentColor,
                    textColor = Color(0xFFF5F7FA),
                    iconSize = stackedIconSize,
                    labelFontSize = stackedLabelSize,
                    textShadow = legibleTextShadow
                )
            }
        }

        PlayerControlsTheme.DYNAMIC_ACCENT_GLOW -> {
            // 7. Dynamic Accent Glow: Luminous floating medallion with clip-free circular halo and clean dark interior
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(94.dp)
                    .drawBehind {
                        val haloRadius = size.minDimension / 2f
                        drawCircle(
                            brush = Brush.radialGradient(
                                0.00f to Color.Transparent,
                                0.78f to Color.Transparent,
                                0.83f to accentColor.copy(alpha = 0.28f),
                                0.91f to accentColor.copy(alpha = 0.10f),
                                0.97f to accentColor.copy(alpha = 0.02f),
                                1.00f to Color.Transparent,
                                center = center,
                                radius = haloRadius
                            ),
                            radius = haloRadius,
                            center = center
                        )
                    }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(78.dp)
                        .clip(CircleShape)
                        .background(Color(0xE811131B))
                        .drawBehind {
                            val r = size.minDimension / 2f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0.00f to Color.Transparent,
                                    0.55f to Color.Transparent,
                                    0.85f to accentColor.copy(alpha = 0.10f),
                                    1.00f to accentColor.copy(alpha = 0.22f),
                                    center = center,
                                    radius = r
                                ),
                                radius = r,
                                center = center
                            )
                        }
                        .border(
                            width = 1.45.dp,
                            color = accentColor.copy(alpha = 0.88f),
                            shape = CircleShape
                        )
                        .testTag(badgeTestTag)
                ) {
                    DoubleTapSkipBadgeContent(
                        icon = icon,
                        label = label,
                        iconTint = Color.White,
                        textColor = Color(0xFFF7F9FC),
                        iconSize = stackedIconSize,
                        labelFontSize = stackedLabelSize,
                        textShadow = legibleTextShadow
                    )
                }
            }
        }

        PlayerControlsTheme.PURE_GLASS -> {
            // 8. Pure Glass: Curved translucent optical-glass disc with top crescent highlight & specular rim
            val rimBrush = Brush.linearGradient(
                0.00f to Color.White.copy(alpha = 0.56f),
                0.50f to Color.White.copy(alpha = 0.14f),
                1.00f to Color.White.copy(alpha = 0.30f)
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(78.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.28f))
                    .drawBehind {
                        drawCircle(
                            brush = Brush.linearGradient(
                                0.00f to Color.White.copy(alpha = 0.18f),
                                0.48f to Color.White.copy(alpha = 0.04f),
                                1.00f to Color.Transparent
                            ),
                            radius = size.minDimension / 2f,
                            center = center
                        )
                        val arcInset = 2.5.dp.toPx()
                        val arcDiameter = (size.minDimension - arcInset * 2f).coerceAtLeast(1f)
                        drawArc(
                            color = Color.White.copy(alpha = 0.32f),
                            startAngle = 212f,
                            sweepAngle = 116f,
                            useCenter = false,
                            topLeft = Offset(arcInset, arcInset),
                            size = Size(arcDiameter, arcDiameter),
                            style = Stroke(width = 1.05.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    .border(
                        width = 1.15.dp,
                        brush = rimBrush,
                        shape = CircleShape
                    )
                    .testTag(badgeTestTag)
            ) {
                DoubleTapSkipBadgeContent(
                    icon = icon,
                    label = label,
                    iconTint = Color.White,
                    textColor = Color(0xFFF7F9FC),
                    iconSize = stackedIconSize,
                    labelFontSize = stackedLabelSize,
                    textShadow = legibleTextShadow
                )
            }
        }

        PlayerControlsTheme.MATERIAL_EXPRESSIVE -> {
            // 9. Material Expressive: Cinema-charcoal squircle with 1dp hairline & vibrant primary icon accent
            val m3Hint = LocalOnyxThemeState.current.m3Primary
            val m3 = remember(accentColor, m3Hint) { resolveM3eCinemaTokens(accentColor, m3Hint) }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(82.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(m3.surfaceContainer)
                    .border(1.dp, m3.hudHairline, RoundedCornerShape(26.dp))
                    .testTag(badgeTestTag)
            ) {
                DoubleTapSkipBadgeContent(
                    icon = icon,
                    label = label,
                    iconTint = m3.primary,
                    textColor = m3.onSurface,
                    iconSize = stackedIconSize,
                    labelFontSize = stackedLabelSize,
                    textShadow = legibleTextShadow
                )
            }
        }

        PlayerControlsTheme.ENDE -> {
            // 10. Ende: Twilight-navy badge with antique gold hairline & scarf-blue glyph
            val ende = com.example.ui.theme.DefaultEndeHudTokens
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(ende.capsuleFill)
                    .border(
                        width = ende.capsuleBorderWidth,
                        color = ende.capsuleBorder,
                        shape = CircleShape
                    )
                    .testTag(badgeTestTag)
            ) {
                DoubleTapSkipBadgeContent(
                    icon = icon,
                    label = label,
                    iconTint = ende.activeToggleFill,
                    textColor = ende.iconTint,
                    iconSize = stackedIconSize,
                    labelFontSize = stackedLabelSize,
                    textShadow = legibleTextShadow
                )
            }
        }
    }
}

