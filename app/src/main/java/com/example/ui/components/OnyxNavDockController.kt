package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.model.NavBarScrollSensitivity
import com.example.model.NavigationBarMode
import kotlin.math.abs

/**
 * Computes the next continuous Auto-Hide progress (0f = visible, 1f = hidden) for a direct
 * vertical finger drag (`onPreScroll`). Returns null if the delta is predominantly horizontal
 * or sub-pixel noise.
 */
fun computeNextAutoHideProgress(
    currentProgress: Float,
    availableDeltaX: Float,
    availableDeltaY: Float,
    travelDistancePx: Float
): Float? {
    if (abs(availableDeltaY) <= abs(availableDeltaX) || abs(availableDeltaY) < 0.5f) {
        return null
    }
    val safeTravel = travelDistancePx.coerceAtLeast(1f)
    return (currentProgress - (availableDeltaY / safeTravel)).coerceIn(0f, 1f)
}

/**
 * Resolves the target settle state (`0f` visible or `1f` hidden) when a scroll gesture is
 * released (`onPreFling`). Fast flings win immediately; gentle releases settle across 0.45f.
 */
fun resolveAutoHideSettleTarget(
    currentProgress: Float,
    velocityY: Float,
    fastFlingThresholdPxPerSec: Float
): Float {
    val safeFlingThreshold = fastFlingThresholdPxPerSec.coerceAtLeast(1f)
    return when {
        velocityY < -safeFlingThreshold -> 1f
        velocityY > safeFlingThreshold -> 0f
        currentProgress >= 0.45f -> 1f
        else -> 0f
    }
}

/**
 * Pure threshold-gated vertical scroll tracker retained for unit-level regression verification.
 */
class OnyxAutoHideScrollTracker(
    private val thresholdPx: Float,
    initialVisible: Boolean = true
) {
    var isVisible: Boolean = initialVisible
        private set

    var accumulatedDeltaY: Float = 0f
        private set

    fun onPostScroll(consumedX: Float, consumedY: Float) {
        if (abs(consumedY) <= abs(consumedX) || abs(consumedY) <= 0.5f) {
            return
        }
        val safeThreshold = thresholdPx.coerceAtLeast(1f)
        if (consumedY < 0f) {
            if (accumulatedDeltaY > 0f) {
                accumulatedDeltaY = 0f
            }
            accumulatedDeltaY += consumedY
            if (accumulatedDeltaY <= -safeThreshold) {
                isVisible = false
                accumulatedDeltaY = 0f
            }
        } else {
            if (accumulatedDeltaY < 0f) {
                accumulatedDeltaY = 0f
            }
            accumulatedDeltaY += consumedY
            if (accumulatedDeltaY >= safeThreshold) {
                isVisible = true
                accumulatedDeltaY = 0f
            }
        }
    }

    fun onGestureEnd() {
        accumulatedDeltaY = 0f
    }

    fun reveal() {
        isVisible = true
        accumulatedDeltaY = 0f
    }
}

/**
 * Plain mutable scroll-accumulator holder (NOT a Compose MutableState) so normal scrolling
 * never triggers recompositions until the threshold is crossed.
 */
private class ScrollAccumulationHolder {
    var accumulatedDeltaY: Float = 0f
    var oppositeJitterDeltaY: Float = 0f
    var pendingUserDragX: Float = 0f
    var pendingUserDragY: Float = 0f
    var isScrollAtTop: Boolean = true
    var canListScroll: Boolean = false
    var canListScrollForward: Boolean = true

    fun resetAccumulators() {
        accumulatedDeltaY = 0f
        oppositeJitterDeltaY = 0f
    }

    fun clearPendingDrag() {
        pendingUserDragX = 0f
        pendingUserDragY = 0f
    }
}

@Stable
class OnyxAutoHideScrollController(
    private val barModeState: State<NavigationBarMode>,
    private val isForcedVisibleState: State<Boolean>,
    private val sensitivityThresholdPxState: State<Float>,
    private val jitterTolerancePxState: State<Float> = mutableStateOf(6f)
) {
    var isBarHidden by mutableStateOf(false)
        private set

    private val scrollHolder = ScrollAccumulationHolder()

    private var _hideProgressState: State<Float>? = null
    private val fallbackHideProgressState: State<Float> = derivedStateOf {
        if (isBarHidden) 1f else 0f
    }

    /**
     * Smooth animated progress (`0f` = visible, `1f` = hidden) driven from [isBarHidden].
     * Kept as `State<Float>` so callers read `.value` strictly inside `Modifier.graphicsLayer`.
     */
    val hideProgress: State<Float>
        get() = _hideProgressState ?: fallbackHideProgressState

    internal fun attachHideProgressState(state: State<Float>) {
        _hideProgressState = state
    }

    private fun shouldStayVisible(): Boolean {
        return barModeState.value != NavigationBarMode.AUTO_HIDE || isForcedVisibleState.value
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (shouldStayVisible() || !scrollHolder.canListScroll || (scrollHolder.isScrollAtTop && available.y >= 0f)) {
                reveal()
                return Offset.Zero
            }
            if (source == NestedScrollSource.UserInput && abs(available.y) > abs(available.x) && available.y != 0f) {
                // Capture raw vertical finger drag before Android 12+ stretch OverscrollEffect
                // can consume edge deltas ahead of onPostScroll.
                scrollHolder.pendingUserDragX = available.x
                scrollHolder.pendingUserDragY = available.y
            }
            return Offset.Zero
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset {
            val preDragX = scrollHolder.pendingUserDragX
            val preDragY = scrollHolder.pendingUserDragY
            scrollHolder.clearPendingDrag()

            if (shouldStayVisible() || !scrollHolder.canListScroll) {
                reveal()
                return Offset.Zero
            }

            // When already at the bottom edge (consumed.y == 0f), let active vertical finger
            // drags (UserInput ONLY, never fling bounce) in the hide direction (deltaY < 0f)
            // feed the same accumulator while the bar is visible, falling back to the raw
            // onPreScroll delta if OverscrollEffect swallowed available.y.
            val deltaX: Float
            val deltaY: Float
            if (consumed.y != 0f) {
                deltaX = consumed.x
                deltaY = consumed.y
            } else if (
                !isBarHidden &&
                source == NestedScrollSource.UserInput
            ) {
                if (available.y != 0f && abs(available.y) > abs(available.x)) {
                    deltaX = available.x
                    deltaY = available.y
                } else if (preDragY != 0f && abs(preDragY) > abs(preDragX)) {
                    deltaX = preDragX
                    deltaY = preDragY
                } else {
                    if (scrollHolder.isScrollAtTop) {
                        reveal()
                    }
                    return Offset.Zero
                }
                if (deltaY >= 0f) {
                    if (scrollHolder.isScrollAtTop) {
                        reveal()
                    }
                    return Offset.Zero
                }
            } else {
                if (scrollHolder.isScrollAtTop && consumed.y >= 0f) {
                    reveal()
                }
                return Offset.Zero
            }

            if (scrollHolder.isScrollAtTop && deltaY >= 0f) {
                reveal()
                return Offset.Zero
            }

            if (abs(deltaY) <= abs(deltaX)) {
                return Offset.Zero
            }

            val thresholdPx = sensitivityThresholdPxState.value.coerceAtLeast(1f)
            val jitterTolerancePx = jitterTolerancePxState.value.coerceAtLeast(0f)

            if (deltaY < 0f) {
                // Scrolling down the list (content moving up) -> hide once threshold is exceeded
                if (isBarHidden) {
                    if (scrollHolder.accumulatedDeltaY > 0f) {
                        scrollHolder.oppositeJitterDeltaY += deltaY
                        if (abs(scrollHolder.oppositeJitterDeltaY) >= jitterTolerancePx) {
                            scrollHolder.resetAccumulators()
                        }
                    } else {
                        scrollHolder.resetAccumulators()
                    }
                    return Offset.Zero
                }
                if (scrollHolder.accumulatedDeltaY > 0f) {
                    scrollHolder.oppositeJitterDeltaY += deltaY
                    if (abs(scrollHolder.oppositeJitterDeltaY) < jitterTolerancePx) {
                        return Offset.Zero
                    }
                    scrollHolder.accumulatedDeltaY = scrollHolder.oppositeJitterDeltaY
                    scrollHolder.oppositeJitterDeltaY = 0f
                } else {
                    scrollHolder.oppositeJitterDeltaY = 0f
                    scrollHolder.accumulatedDeltaY += deltaY
                }
                if (scrollHolder.accumulatedDeltaY <= -thresholdPx) {
                    isBarHidden = true
                    scrollHolder.resetAccumulators()
                }
            } else {
                // Scrolling up toward top (content moving down) -> show once threshold is exceeded
                if (!isBarHidden) {
                    if (scrollHolder.accumulatedDeltaY < 0f) {
                        scrollHolder.oppositeJitterDeltaY += deltaY
                        if (scrollHolder.oppositeJitterDeltaY >= jitterTolerancePx) {
                            scrollHolder.resetAccumulators()
                        }
                    } else {
                        scrollHolder.resetAccumulators()
                    }
                    return Offset.Zero
                }
                if (scrollHolder.accumulatedDeltaY < 0f) {
                    scrollHolder.oppositeJitterDeltaY += deltaY
                    if (scrollHolder.oppositeJitterDeltaY < jitterTolerancePx) {
                        return Offset.Zero
                    }
                    scrollHolder.accumulatedDeltaY = scrollHolder.oppositeJitterDeltaY
                    scrollHolder.oppositeJitterDeltaY = 0f
                } else {
                    scrollHolder.oppositeJitterDeltaY = 0f
                    scrollHolder.accumulatedDeltaY += deltaY
                }
                if (scrollHolder.accumulatedDeltaY >= thresholdPx) {
                    isBarHidden = false
                    scrollHolder.resetAccumulators()
                }
            }
            return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            scrollHolder.clearPendingDrag()
            return Velocity.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            scrollHolder.clearPendingDrag()
            val totalVelocityY = consumed.y + available.y
            if (shouldStayVisible() || !scrollHolder.canListScroll || (scrollHolder.isScrollAtTop && totalVelocityY >= 0f)) {
                reveal()
            }
            return Velocity.Zero
        }
    }

    fun updateScrollMetrics(
        atTop: Boolean,
        canScroll: Boolean,
        canScrollForward: Boolean = true
    ) {
        scrollHolder.isScrollAtTop = atTop
        scrollHolder.canListScroll = canScroll
        scrollHolder.canListScrollForward = canScrollForward
    }

    fun reveal() {
        scrollHolder.resetAccumulators()
        scrollHolder.clearPendingDrag()
        if (isBarHidden) {
            isBarHidden = false
        }
    }
}

val LocalOnyxAutoHideScrollController = compositionLocalOf<OnyxAutoHideScrollController?> { null }

@Composable
fun rememberOnyxAutoHideScrollController(
    barMode: NavigationBarMode,
    sensitivity: NavBarScrollSensitivity = NavBarScrollSensitivity.BALANCED,
    isForcedVisible: Boolean = false
): OnyxAutoHideScrollController {
    val barModeState = rememberUpdatedState(barMode)
    val isForcedVisibleState = rememberUpdatedState(isForcedVisible)
    val density = LocalDensity.current
    val sensitivityThresholdPx = with(density) { sensitivity.thresholdDp.dp.toPx() }
    val sensitivityThresholdPxState = rememberUpdatedState(sensitivityThresholdPx)
    val jitterTolerancePx = with(density) { 6.dp.toPx() }
    val jitterTolerancePxState = rememberUpdatedState(jitterTolerancePx)

    val controller = remember {
        OnyxAutoHideScrollController(
            barModeState = barModeState,
            isForcedVisibleState = isForcedVisibleState,
            sensitivityThresholdPxState = sensitivityThresholdPxState,
            jitterTolerancePxState = jitterTolerancePxState
        )
    }

    val hideProgressState = animateFloatAsState(
        targetValue = if (controller.isBarHidden) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "AutoHideNavBarProgress"
    )
    controller.attachHideProgressState(hideProgressState)

    LaunchedEffect(controller, barMode, isForcedVisible) {
        if (barMode != NavigationBarMode.AUTO_HIDE || isForcedVisible) {
            controller.reveal()
        }
    }

    return controller
}

@Composable
fun OnyxAutoHideScrollStateSync(
    listState: LazyListState,
    enabled: Boolean = true
) {
    val controller = LocalOnyxAutoHideScrollController.current ?: return
    if (!enabled) return
    val scrollMetrics by remember(listState) {
        derivedStateOf {
            val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
            val canScrollForward = listState.canScrollForward
            val canScroll = canScrollForward || listState.canScrollBackward
            Triple(atTop, canScroll, canScrollForward)
        }
    }
    LaunchedEffect(controller, scrollMetrics) {
        val (atTop, canScroll, canScrollForward) = scrollMetrics
        controller.updateScrollMetrics(
            atTop = atTop,
            canScroll = canScroll,
            canScrollForward = canScrollForward
        )
        if (atTop || !canScroll) {
            controller.reveal()
        }
    }
}

@Composable
fun OnyxAutoHideScrollStateSync(
    gridState: LazyGridState,
    enabled: Boolean = true
) {
    val controller = LocalOnyxAutoHideScrollController.current ?: return
    if (!enabled) return
    val scrollMetrics by remember(gridState) {
        derivedStateOf {
            val atTop = gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
            val canScrollForward = gridState.canScrollForward
            val canScroll = canScrollForward || gridState.canScrollBackward
            Triple(atTop, canScroll, canScrollForward)
        }
    }
    LaunchedEffect(controller, scrollMetrics) {
        val (atTop, canScroll, canScrollForward) = scrollMetrics
        controller.updateScrollMetrics(
            atTop = atTop,
            canScroll = canScroll,
            canScrollForward = canScrollForward
        )
        if (atTop || !canScroll) {
            controller.reveal()
        }
    }
}
