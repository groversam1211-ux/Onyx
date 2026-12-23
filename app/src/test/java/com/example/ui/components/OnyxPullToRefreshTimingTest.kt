package com.example.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnyxPullToRefreshTimingTest {

    @Test
    fun ultraFastRefreshWaitsUntil650msMinimum() {
        assertEquals(650L, OnyxPullToRefreshTiming.remainingMinDelayMs(elapsedMs = 0L))
        assertEquals(450L, OnyxPullToRefreshTiming.remainingMinDelayMs(elapsedMs = 200L))
        assertEquals(1L, OnyxPullToRefreshTiming.remainingMinDelayMs(elapsedMs = 649L))
        assertEquals(0L, OnyxPullToRefreshTiming.remainingMinDelayMs(elapsedMs = 650L))
    }

    @Test
    fun mediumRefreshDismissesImmediatelyWithZeroExtraDelay() {
        assertEquals(0L, OnyxPullToRefreshTiming.remainingMinDelayMs(elapsedMs = 1_100L))
        assertEquals(0L, OnyxPullToRefreshTiming.remainingMinDelayMs(elapsedMs = 1_900L))
        assertFalse(OnyxPullToRefreshTiming.hasReachedMaxDisplayCap(elapsedMs = 1_999L))
    }

    @Test
    fun slowRefreshHitsStrictTwoSecondCap() {
        assertEquals(2_000L, OnyxPullToRefreshTiming.MAX_DISPLAY_MS)
        assertTrue(OnyxPullToRefreshTiming.hasReachedMaxDisplayCap(elapsedMs = 2_000L))
        assertTrue(OnyxPullToRefreshTiming.hasReachedMaxDisplayCap(elapsedMs = 4_500L))
        assertEquals(0L, OnyxPullToRefreshTiming.remainingMinDelayMs(elapsedMs = 4_500L))
    }
}
