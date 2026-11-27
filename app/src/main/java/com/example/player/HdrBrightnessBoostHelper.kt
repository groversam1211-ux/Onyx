package com.example.player

import android.app.Activity
import android.os.Build
import android.view.SurfaceControl
import android.view.SurfaceView
import androidx.annotation.RequiresApi
import androidx.media3.ui.PlayerView
import kotlin.math.abs

/**
 * Physical OLED HDR headroom boost helper for Android 14+ (API 34+) SDR playback.
 *
 * - Never caches a [SurfaceControl] across recompositions, rotations, or lifecycle changes;
 *   always resolves `(playerView.videoSurfaceView as? SurfaceView)?.surfaceControl` fresh and
 *   verifies `sc.isValid` before applying a transaction.
 * - Never activates on native HDR10 / HLG / Dolby Vision videos.
 * - Guarantees clean reset (`setExtendedRangeBrightness(sc, 1.0f, 1.0f)` + `desiredHdrHeadroom = 0f`)
 *   whenever `boostFactor <= 0.001f` so boost can never stay stuck on below 100%.
 */
class HdrBrightnessBoostHelper {

    @Volatile
    var hasAppliedHeadroom: Boolean = false
        private set

    private var lastAppliedRatio: Float = 1.0f

    fun apply(
        activity: Activity?,
        playerView: PlayerView?,
        boostFactor: Float,
        isCurrentVideoHdr: Boolean,
        forceReapply: Boolean = false
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return

        val clampedFactor = boostFactor.coerceIn(0f, 1f)
        if (isCurrentVideoHdr || clampedFactor <= 0.001f) {
            if (!isCurrentVideoHdr || hasAppliedHeadroom) {
                reset(activity, playerView)
            }
            return
        }

        applyInternalApi34(activity, playerView, clampedFactor, forceReapply)
    }

    fun reset(activity: Activity?, playerView: PlayerView?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        resetInternalApi34(activity, playerView)
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun applyInternalApi34(
        activity: Activity?,
        playerView: PlayerView?,
        boostFactor: Float,
        forceReapply: Boolean
    ) {
        runCatching {
            val surfaceView = playerView?.videoSurfaceView as? SurfaceView
            val display = activity?.display ?: surfaceView?.display
            val maxHeadroom = if (display != null && display.isHdrSdrRatioAvailable) {
                display.hdrSdrRatio.coerceIn(1.0f, 1.5f)
            } else {
                1.0f
            }
            val targetRatio = (1.0f + boostFactor * (maxHeadroom - 1.0f)).coerceIn(1.0f, 1.5f)
            if (targetRatio <= 1.001f) {
                resetInternalApi34(activity, playerView)
                return
            }
            if (!forceReapply && hasAppliedHeadroom && abs(targetRatio - lastAppliedRatio) < 0.003f) {
                return
            }

            applySurfaceControlExtendedRangeApi34(playerView, targetRatio)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                applyWindowDesiredHdrHeadroomApi35(activity, targetRatio)
            }
            hasAppliedHeadroom = true
            lastAppliedRatio = targetRatio
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun resetInternalApi34(activity: Activity?, playerView: PlayerView?) {
        runCatching {
            applySurfaceControlExtendedRangeApi34(playerView, 1.0f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                applyWindowDesiredHdrHeadroomApi35(activity, 0f)
            }
        }
        hasAppliedHeadroom = false
        lastAppliedRatio = 1.0f
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun applySurfaceControlExtendedRangeApi34(playerView: PlayerView?, ratio: Float) {
        val sc = (playerView?.videoSurfaceView as? SurfaceView)?.surfaceControl ?: return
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
