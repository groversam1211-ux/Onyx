package com.example

import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import com.example.model.NavBarScrollSensitivity
import com.example.model.NavigationBarMode
import com.example.ui.components.OnyxAutoHideGestureIntentTracker
import com.example.ui.components.OnyxAutoHideScrollController
import com.example.ui.components.gestureThresholdDp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun bottomEdgeOverscrollSwallowingAvailableYStillHidesFromPreScrollDrag() {
        val controller = createController(thresholdPx = 64f, jitterPx = 6f)
        val connection = controller.nestedScrollConnection
        controller.updateScrollMetrics(atTop = false, canScroll = true, canScrollForward = false)

        // First partial drag: onPreScroll sees -40f UserInput; OverscrollEffect swallows both consumed & available
        assertEquals(
            Offset.Zero,
            connection.onPreScroll(Offset(0f, -40f), NestedScrollSource.UserInput)
        )
        assertEquals(
            Offset.Zero,
            connection.onPostScroll(
                consumed = Offset.Zero,
                available = Offset.Zero,
                source = NestedScrollSource.UserInput
            )
        )
        assertFalse(controller.isBarHidden)

        // SideEffect fling bounce with large negative available.y must NOT hide or reuse stale preDragY
        assertEquals(
            Offset.Zero,
            connection.onPreScroll(Offset(0f, -150f), NestedScrollSource.SideEffect)
        )
        assertEquals(
            Offset.Zero,
            connection.onPostScroll(
                consumed = Offset.Zero,
                available = Offset(0f, -150f),
                source = NestedScrollSource.SideEffect
            )
        )
        assertFalse(controller.isBarHidden)

        // Second partial drag crosses Balanced (64f) even when OverscrollEffect zeroes out onPostScroll
        assertEquals(
            Offset.Zero,
            connection.onPreScroll(Offset(0f, -30f), NestedScrollSource.UserInput)
        )
        assertEquals(
            Offset.Zero,
            connection.onPostScroll(
                consumed = Offset.Zero,
                available = Offset.Zero,
                source = NestedScrollSource.UserInput
            )
        )
        assertTrue(controller.isBarHidden)

        // Verify pending drag cannot trigger a stale reveal/hide across flings
        assertEquals(Velocity.Zero, runBlocking { connection.onPreFling(Velocity(0f, -1800f)) })
        assertEquals(
            Velocity.Zero,
            runBlocking { connection.onPostFling(Velocity.Zero, Velocity(0f, -1800f)) }
        )
        assertTrue(controller.isBarHidden)
    }

    @Test
    fun stalePreScrollDragIsNotReusedByLaterSideEffect() {
        val controller = createController(thresholdPx = 64f, jitterPx = 6f)
        val connection = controller.nestedScrollConnection
        controller.updateScrollMetrics(atTop = false, canScroll = true, canScrollForward = false)

        // Record a large pre-scroll UserInput drag without a matching UserInput onPostScroll
        assertEquals(
            Offset.Zero,
            connection.onPreScroll(Offset(0f, -120f), NestedScrollSource.UserInput)
        )
        // Subsequent SideEffect onPostScroll must clear pending drag and remain a no-op
        assertEquals(
            Offset.Zero,
            connection.onPostScroll(
                consumed = Offset.Zero,
                available = Offset.Zero,
                source = NestedScrollSource.SideEffect
            )
        )
        assertFalse(controller.isBarHidden)
    }

    @Test
    fun gestureIntentTrackerRespectsSensitivityThresholdsAfterTouchSlop() {
        val touchSlop = 12f

        // HIGH -> 16dp
        assertEquals(16f, NavBarScrollSensitivity.HIGH.gestureThresholdDp(), 0.001f)
        val highTracker = OnyxAutoHideGestureIntentTracker(
            thresholdPx = NavBarScrollSensitivity.HIGH.gestureThresholdDp(),
            touchSlopPx = touchSlop
        )
        assertNull(highTracker.onMove(0f, -20f)) // 12 slop + 8 excess (< 16)
        assertEquals(true, highTracker.onMove(0f, -10f)) // excess 18 (>= 16) -> hide

        // BALANCED -> 30dp
        assertEquals(30f, NavBarScrollSensitivity.BALANCED.gestureThresholdDp(), 0.001f)
        val balancedTracker = OnyxAutoHideGestureIntentTracker(
            thresholdPx = NavBarScrollSensitivity.BALANCED.gestureThresholdDp(),
            touchSlopPx = touchSlop
        )
        assertNull(balancedTracker.onMove(0f, -40f)) // 12 slop + 28 excess (< 30)
        assertEquals(true, balancedTracker.onMove(0f, -5f)) // excess 33 (>= 30) -> hide
        // Downward swipe after hiding reveals without lifting
        assertNull(balancedTracker.onMove(0f, 20f))
        assertEquals(false, balancedTracker.onMove(0f, 12f)) // 32 (>= 30) -> show

        // LOW -> 52dp
        assertEquals(52f, NavBarScrollSensitivity.LOW.gestureThresholdDp(), 0.001f)
        val lowTracker = OnyxAutoHideGestureIntentTracker(
            thresholdPx = NavBarScrollSensitivity.LOW.gestureThresholdDp(),
            touchSlopPx = touchSlop
        )
        assertNull(lowTracker.onMove(0f, -60f)) // 12 slop + 48 excess (< 52)
        assertEquals(true, lowTracker.onMove(0f, -5f)) // excess 53 (>= 52) -> hide
    }

    @Test
    fun gestureIntentTrackerRejectsHorizontalSwipesAndTapJitter() {
        val tracker = OnyxAutoHideGestureIntentTracker(thresholdPx = 30f, touchSlopPx = 12f)

        // Small tap jitter below touch slop stays null
        assertNull(tracker.onMove(2f, -5f))
        assertNull(tracker.onMove(-2f, 4f))
        tracker.reset()

        // Horizontal swipe (abs(dy) <= abs(dx) * 1.25f) is rejected for the entire gesture
        assertNull(tracker.onMove(14f, -10f))
        assertNull(tracker.onMove(0f, -100f))
        tracker.reset()

        // 45-degree diagonal swipe is rejected (20 <= 20 * 1.25)
        assertNull(tracker.onMove(20f, -20f))
        assertNull(tracker.onMove(0f, -100f))
        tracker.reset()

        // Steep vertical swipe (abs(dy) > abs(dx) * 1.25f) works normally
        assertEquals(true, tracker.onMove(10f, -60f))
    }

    @Test
    fun gestureIntentTrackerResetsAccumulatorOnSignReversal() {
        val tracker = OnyxAutoHideGestureIntentTracker(thresholdPx = 30f, touchSlopPx = 10f)
        assertNull(tracker.onMove(0f, -35f)) // exceeds slop -> accumulatedDy = -25f
        assertEquals(-25f, tracker.accumulatedDy, 0.001f)

        // Reversing direction clears the old upward accumulation instead of canceling slowly
        assertNull(tracker.onMove(0f, 15f))
        assertEquals(15f, tracker.accumulatedDy, 0.001f)
        assertEquals(false, tracker.onMove(0f, 16f))
        assertEquals(0f, tracker.accumulatedDy, 0.001f)
    }

    @Test
    fun applyGestureIntentWorksRegardlessOfScrollability() {
        val controller = createController()
        controller.updateScrollMetrics(atTop = true, canScroll = false, canScrollForward = false)

        controller.applyGestureIntent(shouldHide = true)
        assertTrue(controller.isBarHidden)

        controller.applyGestureIntent(shouldHide = false)
        assertFalse(controller.isBarHidden)
    }
}
