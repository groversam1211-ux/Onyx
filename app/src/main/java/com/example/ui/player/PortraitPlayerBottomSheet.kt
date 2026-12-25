package com.example.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.model.PlayerControlsTheme
import com.example.ui.theme.LocalOnyxThemeState
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * True ONLY when a player menu composable is rendered inside [PortraitPlayerBottomSheet]
 * in portrait orientation. Always `false` in landscape so landscape side drawers remain 100% untouched.
 */
internal val LocalIsPortraitPlayerBottomSheet = compositionLocalOf { false }

private val PortraitSheetTopShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
private val PortraitSheetBackgroundColor = Color(0xFF0E0E0E).copy(alpha = 0.90f)
private val PortraitSheetTopBorderColor = Color.White.copy(alpha = 0.12f)
private val PortraitSheetDragPillColor = Color.White.copy(alpha = 0.28f)
private val PortraitSheetBackdropScrimColor = Color.Black.copy(alpha = 0.30f)

internal fun portraitBottomSheetHeightFraction(drawer: ActiveRightDrawer): Float = when (drawer) {
    ActiveRightDrawer.MORE_POWER_GRID -> 0.62f
    ActiveRightDrawer.PRO_EQUALIZER -> 0.58f
    ActiveRightDrawer.DISPLAY_SETTINGS -> 0.54f
    ActiveRightDrawer.AUDIO_TRACK,
    ActiveRightDrawer.SUBTITLE,
    ActiveRightDrawer.ONLINE_SUBTITLE_SEARCH,
    ActiveRightDrawer.PLAYLISTS,
    ActiveRightDrawer.BOOKMARKS,
    ActiveRightDrawer.CHAPTERS,
    ActiveRightDrawer.MEDIA_INFO,
    ActiveRightDrawer.CONTROLS_GESTURES -> 0.58f
    ActiveRightDrawer.NONE -> 0.58f
}

/**
 * Reusable bottom-sheet presentation wrapper used exclusively for Onyx's player menus in portrait mode.
 *
 * - Full width, anchored to bottom edge, 24dp top rounded corners, frosted dark surface (`#0E0E0E` @ 90%),
 *   subtle 1dp curved top border (`White` @ 12%), centered drag pill (`36dp x 4dp`).
 * - Supports swipe-down-to-dismiss on the drag handle, nested-scroll overscroll pull-down when scrolled to
 *   top, and safe unconsumed swipe-down on the sheet body (never hijacking child sliders/scrollables).
 * - Optional subtle backdrop dim (`dimBackdrop = false` for Display & Color live preview so the upper video
 *   remains completely bright and unobstructed).
 */
@Composable
fun PortraitPlayerBottomSheet(
    visible: Boolean,
    activeDrawer: ActiveRightDrawer,
    maxHeightFraction: Float,
    dimBackdrop: Boolean,
    menuDismissSensitivity: Float,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (ActiveRightDrawer) -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val onyxTheme = LocalOnyxThemeState.current
    val isM3eSheet = onyxTheme.isMaterialExpressive ||
        onyxTheme.playerControlsTheme == PlayerControlsTheme.MATERIAL_EXPRESSIVE
    val m3Sheet = remember(onyxTheme.cinemaSafeAccent, onyxTheme.m3Primary, isM3eSheet) {
        if (isM3eSheet) resolveM3eCinemaTokens(onyxTheme.cinemaSafeAccent, onyxTheme.m3Primary) else null
    }
    val onDismissState by rememberUpdatedState(onDismiss)
    val sensitivityState by rememberUpdatedState(menuDismissSensitivity.coerceIn(0.5f, 2.0f))

    // Retain the last non-NONE drawer during exit slide-out animation so content stays visible while closing
    var renderedDrawer by remember { mutableStateOf(activeDrawer) }
    var renderedMaxFraction by remember { mutableFloatStateOf(maxHeightFraction) }
    var renderedDimBackdrop by remember { mutableStateOf(dimBackdrop) }
    if (activeDrawer != ActiveRightDrawer.NONE) {
        renderedDrawer = activeDrawer
        renderedMaxFraction = maxHeightFraction
        renderedDimBackdrop = dimBackdrop
    }

    var sheetHeightPx by remember { mutableFloatStateOf(0f) }
    var isDraggingDismiss by remember { mutableStateOf(false) }
    var liveDragOffsetY by remember { mutableFloatStateOf(0f) }
    val settledOffsetY = remember { Animatable(0f) }
    val noRippleSource = remember { MutableInteractionSource() }

    LaunchedEffect(visible, activeDrawer) {
        isDraggingDismiss = false
        liveDragOffsetY = 0f
        settledOffsetY.snapTo(0f)
    }

    fun finishVerticalDrag(velocityY: Float) {
        val currentOffset = liveDragOffsetY.coerceAtLeast(0f)
        val sensitivity = sensitivityState
        val heightRef = sheetHeightPx.coerceAtLeast(with(density) { 260.dp.toPx() })
        val distanceThreshold = (heightRef * (0.24f / sensitivity)).coerceIn(
            with(density) { 56.dp.toPx() },
            with(density) { 140.dp.toPx() }
        )
        val velocityThreshold = with(density) { (780.dp.toPx() / sensitivity) }
        val shouldDismiss = currentOffset >= distanceThreshold ||
            (velocityY > velocityThreshold && currentOffset > with(density) { 18.dp.toPx() })

        if (shouldDismiss) {
            isDraggingDismiss = false
            liveDragOffsetY = 0f
            onDismissState()
        } else {
            scope.launch {
                settledOffsetY.snapTo(currentOffset)
                isDraggingDismiss = false
                liveDragOffsetY = 0f
                settledOffsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
        }
    }

    // Pull-down-to-dismiss when inner LazyColumn / verticalScroll is already at top
    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && isDraggingDismiss && available.y < 0f) {
                    val next = (liveDragOffsetY + available.y).coerceAtLeast(0f)
                    val consumedY = next - liveDragOffsetY
                    liveDragOffsetY = next
                    if (next == 0f) isDraggingDismiss = false
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    isDraggingDismiss = true
                    liveDragOffsetY = (liveDragOffsetY + available.y).coerceAtLeast(0f)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (isDraggingDismiss || liveDragOffsetY > 0f) {
                    finishVerticalDrag(available.y)
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (isDraggingDismiss || liveDragOffsetY > 0f) {
                    finishVerticalDrag(available.y)
                }
                return Velocity.Zero
            }
        }
    }

    BoxWithConstraints(modifier = modifier) {
        val maxSheetHeight = maxHeight * renderedMaxFraction.coerceIn(0.45f, 0.72f)

        // Optional subtle backdrop scrim above the sheet (strictly disabled for Display & Color live preview)
        AnimatedVisibility(
            visible = visible && renderedDimBackdrop,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PortraitSheetBackdropScrimColor)
                    .clickable(
                        interactionSource = noRippleSource,
                        indication = null,
                        onClick = { onDismissState() }
                    )
                    .testTag("portrait_sheet_backdrop_scrim")
            )
        }

        // Transparent tap-outside dismiss area when dimBackdrop is false (e.g., Display & Color live preview)
        if (visible && !renderedDimBackdrop) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = noRippleSource,
                        indication = null,
                        onClick = { onDismissState() }
                    )
                    .testTag("portrait_sheet_clear_dismiss_overlay")
            )
        }

        // Bottom-anchored portrait sheet
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f)
            ) + fadeIn(tween(170)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = spring(dampingRatio = 0.90f, stiffness = 460f)
            ) + fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
        ) {
            val activeDragOffset = if (isDraggingDismiss) liveDragOffsetY else settledOffsetY.value

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxSheetHeight)
                    .onSizeChanged { size ->
                        sheetHeightPx = size.height.toFloat().coerceAtLeast(1f)
                    }
                    .graphicsLayer {
                        translationY = activeDragOffset.coerceAtLeast(0f)
                    }
                    .nestedScroll(nestedScrollConnection)
                    .clip(PortraitSheetTopShape)
                    .background(m3Sheet?.surfaceContainerLow ?: PortraitSheetBackgroundColor)
                    .drawWithContent {
                        drawContent()
                        // Crisp 1dp top curved border (top-left arc -> top edge -> top-right arc)
                        val strokePx = 1.dp.toPx()
                        val halfStroke = strokePx * 0.5f
                        val radiusPx = 24.dp.toPx()
                        val diameter = radiusPx * 2f
                        val topBorderPath = Path().apply {
                            arcTo(
                                rect = Rect(
                                    offset = Offset(halfStroke, halfStroke),
                                    size = Size(diameter, diameter)
                                ),
                                startAngleDegrees = 180f,
                                sweepAngleDegrees = 90f,
                                forceMoveTo = false
                            )
                            lineTo(size.width - radiusPx, halfStroke)
                            arcTo(
                                rect = Rect(
                                    offset = Offset(size.width - diameter - halfStroke, halfStroke),
                                    size = Size(diameter, diameter)
                                ),
                                startAngleDegrees = 270f,
                                sweepAngleDegrees = 90f,
                                forceMoveTo = false
                            )
                        }
                        drawPath(
                            path = topBorderPath,
                            color = m3Sheet?.hudHairline ?: PortraitSheetTopBorderColor,
                            style = Stroke(width = strokePx)
                        )
                    }
                    .clickable(
                        interactionSource = noRippleSource,
                        indication = null,
                        onClick = {} // Consume taps inside sheet so they never dismiss or toggle video HUD
                    )
                    // Safe unconsumed vertical swipe-down gesture on non-scrollable body areas
                    .pointerInput(renderedDrawer) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val touchSlop = viewConfiguration.touchSlop
                            var lastPos = down.position
                            var totalDx = 0f
                            var totalDy = 0f
                            var abortedByChild = false
                            var lockedDownward = false
                            val velocityTracker = VelocityTracker()

                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) {
                                    if (lockedDownward) {
                                        change?.consume()
                                    }
                                    break
                                }

                                // Respect child Sliders, Vertical EQ Faders, Switches, and scrollables
                                if (!lockedDownward && change.isConsumed) {
                                    abortedByChild = true
                                    continue
                                }
                                if (abortedByChild) continue

                                val delta = change.position - lastPos
                                lastPos = change.position
                                totalDx += delta.x
                                totalDy += delta.y

                                if (!lockedDownward) {
                                    if (abs(totalDx) > touchSlop && abs(totalDx) >= totalDy * 0.8f) {
                                        abortedByChild = true
                                        continue
                                    }
                                    if (totalDy < -touchSlop) {
                                        abortedByChild = true
                                        continue
                                    }
                                    if (totalDy > touchSlop * 1.4f && totalDy > abs(totalDx) * 1.6f) {
                                        lockedDownward = true
                                        isDraggingDismiss = true
                                    }
                                }

                                if (lockedDownward) {
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    liveDragOffsetY = (liveDragOffsetY + delta.y).coerceAtLeast(0f)
                                    change.consume()
                                }
                            }

                            if (lockedDownward) {
                                val velocityY = velocityTracker.calculateVelocity().y
                                finishVerticalDrag(velocityY)
                            }
                        }
                    }
                    .testTag("portrait_player_bottom_sheet")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                ) {
                    // Dedicated swipe-down drag pill header zone
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(renderedDrawer) {
                                val velocityTracker = VelocityTracker()
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        velocityTracker.resetTracking()
                                        isDraggingDismiss = true
                                    },
                                    onVerticalDrag = { change, dragAmount ->
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        liveDragOffsetY = (liveDragOffsetY + dragAmount).coerceAtLeast(0f)
                                        change.consume()
                                    },
                                    onDragEnd = {
                                        finishVerticalDrag(velocityTracker.calculateVelocity().y)
                                    },
                                    onDragCancel = {
                                        finishVerticalDrag(0f)
                                    }
                                )
                            }
                            .padding(top = 10.dp, bottom = 10.dp)
                            .testTag("portrait_sheet_drag_handle")
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(PortraitSheetDragPillColor)
                        )
                    }

                    CompositionLocalProvider(LocalIsPortraitPlayerBottomSheet provides true) {
                        if (renderedDrawer != ActiveRightDrawer.NONE) {
                            content(renderedDrawer)
                        }
                    }
                }
            }
        }
    }
}
