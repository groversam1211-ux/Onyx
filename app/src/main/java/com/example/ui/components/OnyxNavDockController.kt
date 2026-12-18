package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.model.NavigationBarMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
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

@Stable
class OnyxAutoHideScrollController(
    private val barModeState: State<NavigationBarMode>,
    private val isForcedVisibleState: State<Boolean>,
    private val travelDistancePx: Float,
    private val fastFlingThresholdPxPerSec: Float,
    private val coroutineScope: CoroutineScope
) {
    /**
     * Continuous GPU-driven progress: `0f` = fully visible, `1f` = fully hidden.
     * Read ONLY inside `graphicsLayer { ... }` and `derivedStateOf` hit-test gates.
     */
    val hideProgress = Animatable(0f)

    var isScrollAtTop by mutableStateOf(true)
        private set

    var canListScroll by mutableStateOf(false)
        private set

    var canListScrollForward by mutableStateOf(true)
        private set

    private val settleSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    private fun shouldStayVisible(): Boolean {
        return barModeState.value != NavigationBarMode.AUTO_HIDE || isForcedVisibleState.value
    }

    private fun snapVisibleImmediate() {
        if (hideProgress.value != 0f || hideProgress.isRunning) {
            coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                hideProgress.snapTo(0f)
            }
        }
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (shouldStayVisible()) {
                snapVisibleImmediate()
                return Offset.Zero
            }
            if (source != NestedScrollSource.UserInput) {
                return Offset.Zero
            }
            if (!canListScroll) {
                snapVisibleImmediate()
                return Offset.Zero
            }
            if (isScrollAtTop && available.y >= 0f) {
                snapVisibleImmediate()
                return Offset.Zero
            }
            val currentProgress = hideProgress.value
            val next = computeNextAutoHideProgress(
                currentProgress = currentProgress,
                availableDeltaX = available.x,
                availableDeltaY = available.y,
                travelDistancePx = travelDistancePx
            ) ?: return Offset.Zero

            if (abs(next - currentProgress) > 0.0001f || hideProgress.isRunning) {
                coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    hideProgress.snapTo(next)
                }
            }
            if (!canListScrollForward && available.y < 0f && currentProgress < 1f) {
                val deltaProgress = (next - currentProgress).coerceAtLeast(0f)
                val consumedY = (-(deltaProgress * travelDistancePx.coerceAtLeast(1f)))
                    .coerceIn(available.y, 0f)
                if (consumedY < 0f) {
                    return Offset(x = 0f, y = consumedY)
                }
            }
            return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            if (shouldStayVisible() || !canListScroll || (isScrollAtTop && available.y >= 0f)) {
                if (hideProgress.value != 0f || hideProgress.targetValue != 0f) {
                    coroutineScope.launch {
                        hideProgress.animateTo(0f, settleSpring)
                    }
                }
                return Velocity.Zero
            }
            val currentProgress = hideProgress.value
            val target = resolveAutoHideSettleTarget(
                currentProgress = currentProgress,
                velocityY = available.y,
                fastFlingThresholdPxPerSec = fastFlingThresholdPxPerSec
            )
            coroutineScope.launch {
                hideProgress.animateTo(target, settleSpring)
            }
            if (!canListScrollForward && available.y < 0f && currentProgress < 1f && target == 1f) {
                return Velocity(x = 0f, y = available.y)
            }
            return Velocity.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (shouldStayVisible() || !canListScroll || isScrollAtTop) {
                if (hideProgress.value != 0f || hideProgress.targetValue != 0f) {
                    coroutineScope.launch {
                        hideProgress.animateTo(0f, settleSpring)
                    }
                }
                return Velocity.Zero
            }
            if (!canListScrollForward && available.y < -fastFlingThresholdPxPerSec && hideProgress.targetValue < 1f) {
                coroutineScope.launch {
                    hideProgress.animateTo(1f, settleSpring)
                }
            }
            return Velocity.Zero
        }
    }

    fun updateScrollMetrics(
        atTop: Boolean,
        canScroll: Boolean,
        canScrollForward: Boolean = true
    ) {
        isScrollAtTop = atTop
        canListScroll = canScroll
        canListScrollForward = canScrollForward
    }

    fun reveal() {
        if (hideProgress.value != 0f || hideProgress.targetValue != 0f || hideProgress.isRunning) {
            coroutineScope.launch {
                hideProgress.animateTo(0f, settleSpring)
            }
        }
    }
}

val LocalOnyxAutoHideScrollController = compositionLocalOf<OnyxAutoHideScrollController?> { null }

@Composable
fun rememberOnyxAutoHideScrollController(
    barMode: NavigationBarMode,
    isForcedVisible: Boolean = false
): OnyxAutoHideScrollController {
    val barModeState = rememberUpdatedState(barMode)
    val isForcedVisibleState = rememberUpdatedState(isForcedVisible)
    val density = LocalDensity.current
    val travelDistancePx = with(density) { 96.dp.toPx() }
    val fastFlingThresholdPxPerSec = with(density) { 900.dp.toPx() }
    val coroutineScope = rememberCoroutineScope()

    val controller = remember(travelDistancePx, fastFlingThresholdPxPerSec, coroutineScope) {
        OnyxAutoHideScrollController(
            barModeState = barModeState,
            isForcedVisibleState = isForcedVisibleState,
            travelDistancePx = travelDistancePx,
            fastFlingThresholdPxPerSec = fastFlingThresholdPxPerSec,
            coroutineScope = coroutineScope
        )
    }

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
