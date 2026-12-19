package com.example

import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import com.example.model.NavBarScrollSensitivity
import com.example.model.NavigationBarMode
import com.example.ui.components.OnyxAutoHideScrollController
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnyxNavDockControllerTest {

    private fun createController(
        thresholdPx: Float = NavBarScrollSensitivity.BALANCED.thresholdDp,
        jitterPx: Float = 6f
    ): OnyxAutoHideScrollController {
        val barMode = mutableStateOf(NavigationBarMode.AUTO_HIDE)
        val forcedVisible = mutableStateOf(false)
        val threshold = mutableFloatStateOf(thresholdPx)
        val jitter = mutableFloatStateOf(jitterPx)
        return OnyxAutoHideScrollController(
            barModeState = barMode,
            isForcedVisibleState = forcedVisible,
            sensitivityThresholdPxState = threshold,
            jitterTolerancePxState = jitter
        )
    }

    @Test
    fun bottomEdgeUserInputDragHidesVisibleBarWhileFlingBounceIsNoOp() {
        val controller = createController(thresholdPx = 64f, jitterPx = 6f)
        val connection = controller.nestedScrollConnection
        controller.updateScrollMetrics(atTop = false, canScroll = true, canScrollForward = false)

        // 1. Fling/SideEffect bounce at bottom (consumed.y == 0f) must NEVER hide the dock
        val flingBounceResult = connection.onPostScroll(
            consumed = Offset.Zero,
            available = Offset(0f, -150f),
            source = NestedScrollSource.SideEffect
        )
        assertEquals(Offset.Zero, flingBounceResult)
        assertFalse(controller.isBarHidden)

        // 2. Horizontal UserInput drag at bottom (consumed.y == 0f) must be ignored
        val horizontalResult = connection.onPostScroll(
            consumed = Offset.Zero,
            available = Offset(-120f, -80f),
            source = NestedScrollSource.UserInput
        )
        assertEquals(Offset.Zero, horizontalResult)
        assertFalse(controller.isBarHidden)

        // 3. Partial UserInput drag at bottom stays visible until threshold is crossed
        val partialResult = connection.onPostScroll(
            consumed = Offset.Zero,
            available = Offset(0f, -40f),
            source = NestedScrollSource.UserInput
        )
        assertEquals(Offset.Zero, partialResult)
        assertFalse(controller.isBarHidden)

        // 4. Continued active vertical UserInput drag at bottom crosses Balanced (64f) and hides
        val hideResult = connection.onPostScroll(
            consumed = Offset.Zero,
            available = Offset(0f, -30f),
            source = NestedScrollSource.UserInput
        )
        assertEquals(Offset.Zero, hideResult)
        assertTrue(controller.isBarHidden)

        // 5. Passive fling callbacks always return Velocity.Zero
        assertEquals(Velocity.Zero, runBlocking { connection.onPreFling(Velocity(0f, -2000f)) })
        assertEquals(
            Velocity.Zero,
            runBlocking { connection.onPostFling(Velocity.Zero, Velocity(0f, -2000f)) }
        )
        assertTrue(controller.isBarHidden)

        // 6. When bar is already hidden, upward UserInput overscroll (consumed.y == 0f) does NOT reveal
        val revealOverscroll = connection.onPostScroll(
            consumed = Offset.Zero,
            available = Offset(0f, 150f),
            source = NestedScrollSource.UserInput
        )
        assertEquals(Offset.Zero, revealOverscroll)
        assertTrue(controller.isBarHidden)
    }

    @Test
    fun bottomEdgeUserInputRespectsLowSensitivityThreshold() {
        val controller = createController(
            thresholdPx = NavBarScrollSensitivity.LOW.thresholdDp,
            jitterPx = 6f
        )
        val connection = controller.nestedScrollConnection
        controller.updateScrollMetrics(atTop = false, canScroll = true, canScrollForward = false)

        connection.onPostScroll(
            consumed = Offset.Zero,
            available = Offset(0f, -80f),
            source = NestedScrollSource.UserInput
        )
        assertFalse(controller.isBarHidden)

        val result = connection.onPostScroll(
            consumed = Offset.Zero,
            available = Offset(0f, -20f),
            source = NestedScrollSource.UserInput
        )
        assertEquals(Offset.Zero, result)
        assertTrue(controller.isBarHidden)
    }
}
