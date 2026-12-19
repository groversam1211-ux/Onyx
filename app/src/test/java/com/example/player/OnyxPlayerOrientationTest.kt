package com.example.player

import android.content.pm.ActivityInfo
import com.example.model.DefaultOrientationOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnyxPlayerOrientationTest {

    @Test
    fun autoVideoAspectReturnsLandscapeForWideVideoAndPortraitForTallVideo() {
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            resolvePreferredPlayerOrientation(
                defaultOrientation = DefaultOrientationOption.AUTO_VIDEO_ASPECT,
                width = 3840,
                height = 2160
            )
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            resolvePreferredPlayerOrientation(
                defaultOrientation = DefaultOrientationOption.AUTO_VIDEO_ASPECT,
                width = 1080,
                height = 1920
            )
        )
    }

    @Test
    fun autoVideoAspectRespectsUnappliedQuarterTurnRotationDegrees() {
        // Phone portrait recording reported as 3840x2160 with unapplied 90/270 rotation
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            resolvePreferredPlayerOrientation(
                defaultOrientation = DefaultOrientationOption.AUTO_VIDEO_ASPECT,
                width = 3840,
                height = 2160,
                unappliedRotationDegrees = 90
            )
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            resolvePreferredPlayerOrientation(
                defaultOrientation = DefaultOrientationOption.AUTO_VIDEO_ASPECT,
                width = 1920,
                height = 1080,
                unappliedRotationDegrees = 270
            )
        )
        // 180-degree rotation keeps landscape as landscape
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            resolvePreferredPlayerOrientation(
                defaultOrientation = DefaultOrientationOption.AUTO_VIDEO_ASPECT,
                width = 1920,
                height = 1080,
                unappliedRotationDegrees = 180
            )
        )
    }

    @Test
    fun autoVideoAspectReturnsNullWhenDimensionsUnknown() {
        assertNull(
            resolvePreferredPlayerOrientation(
                defaultOrientation = DefaultOrientationOption.AUTO_VIDEO_ASPECT,
                width = 0,
                height = 0
            )
        )
        assertNull(
            resolvePreferredPlayerOrientation(
                defaultOrientation = DefaultOrientationOption.AUTO_VIDEO_ASPECT,
                width = 1920,
                height = 0
            )
        )
    }

    @Test
    fun explicitOrientationModesAlwaysOverrideDimensions() {
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
            resolvePreferredPlayerOrientation(
                defaultOrientation = DefaultOrientationOption.SENSOR_LANDSCAPE,
                width = 0,
                height = 0
            )
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            resolvePreferredPlayerOrientation(
                defaultOrientation = DefaultOrientationOption.LOCKED_PORTRAIT,
                width = 3840,
                height = 2160
            )
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            resolvePreferredPlayerOrientation(
                defaultOrientation = DefaultOrientationOption.SYSTEM_DEFAULT,
                width = 3840,
                height = 2160
            )
        )
    }

    @Test
    fun localLoadControlStartupThresholdsAreTunedWhileNetworkRemainsUnchanged() {
        assertEquals(500, LOCAL_BUFFER_FOR_PLAYBACK_MS)
        assertEquals(1_000, LOCAL_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS)
        assertEquals(2_500, REMOTE_NETWORK_BUFFER_FOR_PLAYBACK_MS)
        assertEquals(5_000, REMOTE_NETWORK_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS)
    }
}
