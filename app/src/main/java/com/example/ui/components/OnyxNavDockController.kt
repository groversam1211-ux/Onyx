package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.model.NavBarScrollSensitivity
import com.example.model.NavigationBarMode
import kotlin.math.abs
import kotlin.math.sign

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
 * Responsive gesture-intent trigger distance in dp (applied after touch slop) for Auto-Hide.
 * Keeps legacy [NavBarScrollSensitivity.thresholdDp] unchanged for nested-scroll unit tests.
 */
fun NavBarScrollSensitivity.gestureThresholdDp(): Float = when (this) {
    NavBarScrollSensitivity.HIGH -> 16f
    NavBarScrollSensitivity.BALANCED -> 30f
    NavBarScrollSensitivity.LOW -> 52f
}

/**
 * Pure vertical gesture-intent tracker driven by raw touch deltas from a root non-consuming
 * observer (`PointerEventPass.Initial`). Works identically on scrollable, edge-clamped, and
 * non-scrollable screens without requiring any scroll delta consumption.
 */
class OnyxAutoHideGestureIntentTracker(
    private val thresholdPx: Float,
    private val touchSlopPx: Float,
    private val horizontalDominanceRatio: Float = 1.25f
) {
    private var slopAccumulatorX: Float = 0f
    private var slopAccumulatorY: Float = 0f
    private var hasExceededSlop: Boolean = false
    private var rejectedAsHorizontal: Boolean = false
    var accumulatedDy: Float = 0f
        private set

    fun reset() {
        slopAccumulatorX = 0f
        slopAccumulatorY = 0f
        hasExceededSlop = false
        rejectedAsHorizontal = false
        accumulatedDy = 0f
    }

    /**
     * Feeds one pointer movement delta.
     *
     * @return `true` to hide the dock (upward swipe), `false` to show (downward swipe),
     * or `null` if no intent threshold was crossed.
     */
    fun onMove(dx: Float, dy: Float): Boolean? {
        if (rejectedAsHorizontal) return null
        if (abs(dy) < 0.5f && abs(dx) < 0.5f) return null

        val safeThreshold = thresholdPx.coerceAtLeast(1f)
        val safeTouchSlop = touchSlopPx.coerceAtLeast(0f)

        if (!hasExceededSlop) {
            slopAccumulatorX += abs(dx)
            slopAccumulatorY += dy

            if (slopAccumulatorX >= safeTouchSlop &&
                abs(slopAccumulatorY) <= slopAccumulatorX * horizontalDominanceRatio
            ) {
                rejectedAsHorizontal = true
                accumulatedDy = 0f
                return null
            }

            if (abs(slopAccumulatorY) < safeTouchSlop) {
                return null
            }

            if (abs(slopAccumulatorY) <= slopAccumulatorX * horizontalDominanceRatio) {
                rejectedAsHorizontal = true
                accumulatedDy = 0f
                return null
            }

            hasExceededSlop = true
            val direction = sign(slopAccumulatorY)
            val excessY = slopAccumulatorY - (direction * safeTouchSlop)
            if (excessY == 0f) return null
            accumulatedDy = excessY
            return evaluateThreshold(safeThreshold)
        }

        if (abs(dy) <= abs(dx) * horizontalDominanceRatio) {
            return null
        }

        if (accumulatedDy != 0f && sign(dy) != sign(accumulatedDy)) {
            accumulatedDy = 0f
        }
        accumulatedDy += dy
        return evaluateThreshold(safeThreshold)
    }

    private fun evaluateThreshold(safeThreshold: Float): Boolean? {
        return when {
            accumulatedDy <= -safeThreshold -> {
                accumulatedDy = 0f
                true
            }
            accumulatedDy >= safeThreshold -> {
                accumulatedDy = 0f
                false
            }
            else -> null
        }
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

    fun applyGestureIntent(shouldHide: Boolean) {
        if (shouldStayVisible()) {
            reveal()
            return
        }
        scrollHolder.resetAccumulators()
        scrollHolder.clearPendingDrag()
        if (isBarHidden != shouldHide) {
            isBarHidden = shouldHide
        }
    }

    fun reveal() {
        scrollHolder.resetAccumulators()
        scrollHolder.clearPendingDrag()
        if (isBarHidden) {
            isBarHidden = false
        }
    }
}

/**
 * Passive root-level vertical gesture-intent observer for Auto-Hide bottom navigation.
 * Observes raw pointer movement during [PointerEventPass.Initial] without ever consuming events,
 * so clicks, lists, sliders, pull-to-refresh, and horizontal swipe actions continue unaffected.
 */
@Composable
fun Modifier.onyxAutoHideGestureObserver(
    controller: OnyxAutoHideScrollController,
    enabled: Boolean,
    thresholdPx: Float,
    touchSlopPx: Float,
    shouldIgnoreDown: (Offset) -> Boolean = { false }
): Modifier {
    val latestShouldIgnoreDown by rememberUpdatedState(shouldIgnoreDown)
    return this.pointerInput(enabled, controller, thresholdPx, touchSlopPx) {
        if (!enabled) return@pointerInput
        val tracker = OnyxAutoHideGestureIntentTracker(
            thresholdPx = thresholdPx,
            touchSlopPx = touchSlopPx
        )
        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial
            )
            if (latestShouldIgnoreDown(down.position)) {
                return@awaitEachGesture
            }
            tracker.reset()
            var activePointerId = down.id
            var lastPosition = down.position
            while (true) {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                val activeChange = event.changes.firstOrNull { it.id == activePointerId }
                    ?: event.changes.firstOrNull { it.pressed }?.also { handoff ->
                        activePointerId = handoff.id
                        lastPosition = handoff.position
                        tracker.reset()
                    }
                    ?: break
                if (!activeChange.pressed) {
                    val fallback = event.changes.firstOrNull { it.pressed }
                    if (fallback != null) {
                        activePointerId = fallback.id
                        lastPosition = fallback.position
                        tracker.reset()
                        continue
                    }
                    break
                }
                val delta = activeChange.position - lastPosition
                lastPosition = activeChange.position
                val shouldHide = tracker.onMove(dx = delta.x, dy = delta.y)
                if (shouldHide != null) {
                    controller.applyGestureIntent(shouldHide)
                }
            }
            tracker.reset()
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

/**
 * Retained as a source-compatible no-op. Auto-Hide visibility is now driven solely by the root
 * non-consuming gesture-intent observer ([onyxAutoHideGestureObserver]), so top-edge and
 * non-scrollable screens are never forced back open by scroll-state metrics.
 */
@Composable
fun OnyxAutoHideScrollStateSync(
    listState: LazyListState,
    enabled: Boolean = true
) = Unit

/**
 * Retained as a source-compatible no-op. Auto-Hide visibility is now driven solely by the root
 * non-consuming gesture-intent observer ([onyxAutoHideGestureObserver]), so top-edge and
 * non-scrollable screens are never forced back open by scroll-state metrics.
 */
@Composable
fun OnyxAutoHideScrollStateSync(
    gridState: LazyGridState,
    enabled: Boolean = true
) = Unit
