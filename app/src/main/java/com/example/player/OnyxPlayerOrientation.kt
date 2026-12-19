package com.example.player

import android.app.Activity
import android.content.pm.ActivityInfo
import com.example.model.DefaultOrientationOption

/**
 * Resolves the target Activity screen orientation for video launch/resume.
 *
 * Returns `null` when [DefaultOrientationOption.AUTO_VIDEO_ASPECT] is active and video dimensions
 * are not yet known (`<= 0`), signaling callers to wait for the `onVideoSizeChanged` fallback
 * instead of guessing portrait or landscape.
 *
 * Respects [unappliedRotationDegrees] (90 / 270) so portrait phone recordings with unapplied
 * container rotation metadata are never misclassified as landscape.
 */
fun resolvePreferredPlayerOrientation(
    defaultOrientation: DefaultOrientationOption,
    width: Int,
    height: Int,
    unappliedRotationDegrees: Int = 0
): Int? {
    return when (defaultOrientation) {
        DefaultOrientationOption.SENSOR_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        DefaultOrientationOption.LOCKED_PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        DefaultOrientationOption.SYSTEM_DEFAULT -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        DefaultOrientationOption.AUTO_VIDEO_ASPECT -> {
            if (width <= 0 || height <= 0) {
                null
            } else {
                val normalizedRot = ((unappliedRotationDegrees % 360) + 360) % 360
                val isQuarterTurn = normalizedRot == 90 || normalizedRot == 270
                val displayWidth = if (isQuarterTurn) height else width
                val displayHeight = if (isQuarterTurn) width else height
                if (displayWidth >= displayHeight) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
            }
        }
    }
}

/**
 * Applies [targetOrientation] to [activity] only when it differs from the current
 * `requestedOrientation`, avoiding redundant window configuration churn.
 */
fun applyActivityOrientationIfNeeded(activity: Activity?, targetOrientation: Int?) {
    if (activity == null || targetOrientation == null) return
    if (activity.requestedOrientation != targetOrientation) {
        activity.requestedOrientation = targetOrientation
    }
}
