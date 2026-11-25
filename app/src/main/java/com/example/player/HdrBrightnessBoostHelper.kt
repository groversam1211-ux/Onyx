package com.example.player

import android.app.Activity
import android.os.Build
import android.view.SurfaceControl
import android.view.SurfaceView
import androidx.annotation.RequiresApi
import kotlin.math.abs

/**
 * Physical OLED HDR headroom boost helper for Android 14+ (API 34+) SDR playback.
 *
 * - Strictly no-op (zero platform API calls) when Brightness Boost is OFF and not previously applied.
 * - Never activates on native HDR10 / HLG / Dolby Vision videos.
 * - Updates SurfaceControl extended range brightness (API 34+) and Window desiredHdrHeadroom (API 35+)
 *   smoothly without recreating the Activity or SurfaceView.
 */
class HdrBrightnessBoostHelper {

    private var hasAppliedHeadroom: Boolean = false
    private var lastAppliedRatio: Float = 1.0f

    fun applyBoost(
        activity: Activity?,
        surfaceView: SurfaceView?,
        brightnessBoostEnabled: Boolean,
        isCurrentVideoHdr: Boolean,
        boostFactor: Float,
        forceReapply: Boolean = false
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return

        // Strict hardware bypass when toggle is OFF and no headroom was previously applied
        if (!brightnessBoostEnabled && !hasAppliedHeadroom) return

        val clampedFactor = boostFactor.coerceIn(0f, 1f)
        val shouldBoost = brightnessBoostEnabled && !isCurrentVideoHdr && clampedFactor > 0.001f

        if (!shouldBoost) {
            if (hasAppliedHeadroom) {
                resetInternalApi34(activity, surfaceView)
            }
            return
        }

        applyInternalApi34(activity, surfaceView, clampedFactor, forceReapply)
    }

    fun reset(activity: Activity?, surfaceView: SurfaceView?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        if (!hasAppliedHeadroom) return
        resetInternalApi34(activity, surfaceView)
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun applyInternalApi34(
        activity: Activity?,
        surfaceView: SurfaceView?,
        boostFactor: Float,
        forceReapply: Boolean
    ) {
        runCatching {
            val display = activity?.display ?: surfaceView?.display
            val maxHeadroom = if (display != null && display.isHdrSdrRatioAvailable) {
                display.hdrSdrRatio.coerceIn(1.0f, 1.5f)
            } else {
                1.0f
            }
            val targetRatio = (1.0f + boostFactor * (maxHeadroom - 1.0f)).coerceIn(1.0f, 1.5f)
            if (targetRatio <= 1.001f) {
                if (hasAppliedHeadroom) {
                    resetInternalApi34(activity, surfaceView)
                }
                return
            }
            if (!forceReapply && hasAppliedHeadroom && abs(targetRatio - lastAppliedRatio) < 0.003f) {
                return
            }

            applySurfaceControlExtendedRangeApi34(surfaceView, targetRatio)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                applyWindowDesiredHdrHeadroomApi35(activity, targetRatio)
            }
            hasAppliedHeadroom = true
            lastAppliedRatio = targetRatio
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun resetInternalApi34(activity: Activity?, surfaceView: SurfaceView?) {
        runCatching {
            applySurfaceControlExtendedRangeApi34(surfaceView, 1.0f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                applyWindowDesiredHdrHeadroomApi35(activity, 0f)
            }
        }
        hasAppliedHeadroom = false
        lastAppliedRatio = 1.0f
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun applySurfaceControlExtendedRangeApi34(surfaceView: SurfaceView?, ratio: Float) {
        val sc = surfaceView?.surfaceControl ?: return
        if (!sc.isValid) return
        val transaction = SurfaceControl.Transaction()
        try {
            transaction.setExtendedRangeBrightness(sc, ratio, ratio).apply()
        } finally {
            transaction.close()
        }
    }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private fun applyWindowDesiredHdrHeadroomApi35(activity: Activity?, desiredHeadroom: Float) {
        val win = activity?.window ?: return
        val lp = win.attributes
        val target = if (desiredHeadroom > 1.0f) desiredHeadroom else 0f
        if (lp.desiredHdrHeadroom != target) {
            lp.desiredHdrHeadroom = target
            win.attributes = lp
        }
    }
}
