package com.example.ui.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Pure threshold-gated vertical scroll tracker for Auto-Hide bottom dock and Resume FAB.
 * Negative vertical consumed deltas correspond to scrolling down (toward later items);
 * positive vertical consumed deltas correspond to scrolling up (toward the top).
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
    thresholdPx: Float
) {
    private val tracker = OnyxAutoHideScrollTracker(thresholdPx = thresholdPx)

    var isVisible by mutableStateOf(true)
        private set

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset {
            tracker.onPostScroll(consumedX = consumed.x, consumedY = consumed.y)
            if (isVisible != tracker.isVisible) {
                isVisible = tracker.isVisible
            }
            return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            tracker.onGestureEnd()
            return Velocity.Zero
        }
    }

    fun reveal() {
        tracker.reveal()
        if (!isVisible) {
            isVisible = true
        }
    }
}

val LocalOnyxAutoHideScrollController = compositionLocalOf<OnyxAutoHideScrollController?> { null }

@Composable
fun rememberOnyxAutoHideScrollController(): OnyxAutoHideScrollController {
    val thresholdPx = with(LocalDensity.current) { 20.dp.toPx() }
    return remember(thresholdPx) { OnyxAutoHideScrollController(thresholdPx = thresholdPx) }
}

@Composable
fun OnyxAutoHideScrollStateSync(
    listState: LazyListState,
    enabled: Boolean = true
) {
    val controller = LocalOnyxAutoHideScrollController.current ?: return
    if (!enabled) return
    val shouldReveal by remember(listState) {
        derivedStateOf {
            val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
            val cannotScroll = !listState.canScrollForward && !listState.canScrollBackward
            atTop || cannotScroll
        }
    }
    LaunchedEffect(controller, shouldReveal) {
        if (shouldReveal) {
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
    val shouldReveal by remember(gridState) {
        derivedStateOf {
            val atTop = gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0
            val cannotScroll = !gridState.canScrollForward && !gridState.canScrollBackward
            atTop || cannotScroll
        }
    }
    LaunchedEffect(controller, shouldReveal) {
        if (shouldReveal) {
            controller.reveal()
        }
    }
}
