package com.example

import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import com.example.model.NocturneGlobalSettings
import com.example.player.LOCAL_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS
import com.example.player.LOCAL_BUFFER_FOR_PLAYBACK_MS
import com.example.player.buildScrubbingModeParameters
import com.example.player.resolveLocalLoadControlConfig
import com.example.player.resolveScrubFractionalSeekTolerance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Contract test suite locking Onyx's 4K Remux + Long-GOP WEB-DL playback & scrubbing invariants
 * so future changes cannot silently regress keyframe seeking, buffer sizing, or default settings.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OnyxLockedInvariantsTest {

    @Test
    fun `resolveScrubFractionalSeekTolerance stays locked at 1_0 when fastKeyframeScrubbing enabled`() {
        assertEquals(1.0, resolveScrubFractionalSeekTolerance(fastKeyframeScrubbing = true))
        assertNull(resolveScrubFractionalSeekTolerance(fastKeyframeScrubbing = false))
    }

    @UnstableApi
    @Test
    fun `buildScrubbingModeParameters locks all 4K Remux and Long-GOP scrubbing flags`() {
        val params = buildScrubbingModeParameters(tolerance = 1.0)
        assertTrue(params.disabledTrackTypes.contains(C.TRACK_TYPE_AUDIO))
        assertTrue(params.disabledTrackTypes.contains(C.TRACK_TYPE_METADATA))
        assertTrue(params.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT))
        assertTrue(params.shouldIncreaseCodecOperatingRate)
        assertTrue(params.allowSkippingMediaCodecFlush)
        assertTrue(params.shouldEnableDynamicScheduling)
        assertEquals(1.0, params.fractionalSeekToleranceBefore)
        assertEquals(1.0, params.fractionalSeekToleranceAfter)
    }

    @Test
    fun `buildFastLocalLoadControl RAM tiers and playback buffer thresholds stay locked`() {
        assertEquals(250, LOCAL_BUFFER_FOR_PLAYBACK_MS)
        assertEquals(500, LOCAL_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS)

        val highRam = resolveLocalLoadControlConfig(isLowRam = false, isHighRam = true)
        assertEquals(5_000, highRam.minBufferMs)
        assertEquals(20_000, highRam.maxBufferMs)
        assertEquals(250, highRam.bufferForPlaybackMs)
        assertEquals(500, highRam.bufferForPlaybackAfterRebufferMs)
        assertEquals(8_000, highRam.backBufferDurationMs)
        assertTrue(highRam.retainBackBufferFromKeyframe)
        assertTrue(highRam.prioritizeTimeOverSizeThresholds)
        assertEquals(128 * 1024 * 1024, highRam.targetBufferBytes)

        val midRam = resolveLocalLoadControlConfig(isLowRam = false, isHighRam = false)
        assertEquals(5_000, midRam.minBufferMs)
        assertEquals(20_000, midRam.maxBufferMs)
        assertEquals(250, midRam.bufferForPlaybackMs)
        assertEquals(500, midRam.bufferForPlaybackAfterRebufferMs)
        assertEquals(8_000, midRam.backBufferDurationMs)
        assertTrue(midRam.retainBackBufferFromKeyframe)
        assertTrue(midRam.prioritizeTimeOverSizeThresholds)
        assertEquals(64 * 1024 * 1024, midRam.targetBufferBytes)

        val lowRam = resolveLocalLoadControlConfig(isLowRam = true, isHighRam = false)
        assertEquals(3_000, lowRam.minBufferMs)
        assertEquals(10_000, lowRam.maxBufferMs)
        assertEquals(250, lowRam.bufferForPlaybackMs)
        assertEquals(500, lowRam.bufferForPlaybackAfterRebufferMs)
        assertEquals(4_000, lowRam.backBufferDurationMs)
        assertTrue(lowRam.retainBackBufferFromKeyframe)
        assertFalse(lowRam.prioritizeTimeOverSizeThresholds)
        assertEquals(24 * 1024 * 1024, lowRam.targetBufferBytes)
    }

    @Test
    fun `edgeAlignedLandscapeHud defaults to false`() {
        assertFalse(NocturneGlobalSettings().edgeAlignedLandscapeHud)
    }
}
