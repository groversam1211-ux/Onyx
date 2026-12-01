package com.example.player

import android.app.Activity
import android.content.pm.ActivityInfo
import android.os.Build
import android.view.Display
import android.view.SurfaceControl
import android.view.SurfaceView
import androidx.annotation.RequiresApi
import androidx.media3.ui.PlayerView
import kotlin.math.abs

/**
 * Hardware-first HDR & SDR brightness headroom controller for Onyx:
 *
 * - HDR videos (HDR10 / PQ, HLG, Dolby Vision):
 *   - When brightness is pushed high (>= 95%) or into overdrive (101%–150%):
 *     - On API 26+, sets `window.colorMode = ActivityInfo.COLOR_MODE_HDR` (when supported by the
 *       display) so Android unlocks true HDR panel peak luminance instead of clamping to SDR white.
 *     - On API 35+ (Android 15+), smoothly maps 100% -> 150% to `window.attributes.desiredHdrHeadroom`
 *       (scaling from 1.0f up toward the display's max HDR/SDR ratio / 4.0f).
 * - SDR videos (overdrive 101%–150%):
 *   - On API 34+ (Android 14+), applies `SurfaceControl.Transaction.setExtendedRangeBrightness`
 *     and (on API 35+) `window.attributes.desiredHdrHeadroom` (1.0f..1.5f clamped to display capability).
 * - Never spams WindowManager: only mutates `window.colorMode`, `desiredHdrHeadroom`, or
 *   `SurfaceControl` when target values actually change.
 * - Cleanly restores `ActivityInfo.COLOR_MODE_DEFAULT` and `desiredHdrHeadroom = 0f` when leaving
 *   the player or closing an HDR video.
 */
class HdrBrightnessBoostHelper {

    @Volatile
    var hasAppliedHeadroom: Boolean = false
        private set

    private var hasAppliedSurfaceExtendedRange: Boolean = false
    private var hasAppliedHdrColorMode: Boolean = false
    private var lastAppliedWindowHeadroom: Float = 0f
    private var lastAppliedSurfaceRatio: Float = 1.0f
    private var lastWasHdrVideo: Boolean = false

    fun apply(
        activity: Activity?,
        playerView: PlayerView?,
        brightnessPercent: Float,
        boostEnabled: Boolean,
        isCurrentVideoHdr: Boolean,
        forceReapply: Boolean = false
    ) {
        val clampedPercent = brightnessPercent.coerceIn(0f, if (boostEnabled) 150f else 100f)
        val boostNormalized = if (boostEnabled && clampedPercent > 100f) {
            ((clampedPercent - 100f) / 50f).coerceIn(0f, 1f)
        } else {
            0f
        }

        // If transitioning from an HDR video to a non-HDR video, restore default color mode & headroom first
        if (lastWasHdrVideo && !isCurrentVideoHdr) {
            reset(activity = activity, playerView = playerView, restoreDefaultColorMode = true)
        }
        lastWasHdrVideo = isCurrentVideoHdr

        if (isCurrentVideoHdr) {
            // Native HDR video: never leave SDR SurfaceControl extended-range attached
            if (hasAppliedSurfaceExtendedRange && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                runCatching { applySurfaceControlExtendedRangeApi34(playerView, 1.0f) }
                hasAppliedSurfaceExtendedRange = false
                lastAppliedSurfaceRatio = 1.0f
            }

            if (clampedPercent >= 95f) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    applyHdrColorModeApi26(activity, playerView, enableHdr = true)
                }
                if (boostNormalized > 0.001f) {
                    applyHdrWindowHeadroom(
                        activity = activity,
                        playerView = playerView,
                        boostNormalized = boostNormalized,
                        forceReapply = forceReapply
                    )
                } else if (lastAppliedWindowHeadroom != 0f) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                        runCatching { applyWindowDesiredHdrHeadroomApi35(activity, 0f) }
                    }
                    lastAppliedWindowHeadroom = 0f
                    hasAppliedHeadroom = hasAppliedHdrColorMode
                }
            } else {
                // Below 95% on HDR video: release any overdrive headroom without spamming WindowManager
                if (lastAppliedWindowHeadroom != 0f) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                        runCatching { applyWindowDesiredHdrHeadroomApi35(activity, 0f) }
                    }
                    lastAppliedWindowHeadroom = 0f
                }
                hasAppliedHeadroom = hasAppliedHdrColorMode
            }
            return
        }

        // SDR video path: strictly zero overhead at <= 100%
        if (boostNormalized <= 0.001f) {
            if (hasAppliedHeadroom || hasAppliedSurfaceExtendedRange || lastAppliedWindowHeadroom != 0f) {
                reset(activity = activity, playerView = playerView, restoreDefaultColorMode = false)
            }
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            applySdrExtendedHeadroomApi34(activity, playerView, boostNormalized, forceReapply)
        }
    }

    fun reset(
        activity: Activity?,
        playerView: PlayerView?,
        restoreDefaultColorMode: Boolean = true
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && hasAppliedSurfaceExtendedRange) {
            runCatching { applySurfaceControlExtendedRangeApi34(playerView, 1.0f) }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM &&
            (lastAppliedWindowHeadroom != 0f || restoreDefaultColorMode)
        ) {
            runCatching { applyWindowDesiredHdrHeadroomApi35(activity, 0f) }
        }
        if (restoreDefaultColorMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { applyHdrColorModeApi26(activity, playerView, enableHdr = false) }
        }
        hasAppliedSurfaceExtendedRange = false
        lastAppliedSurfaceRatio = 1.0f
        lastAppliedWindowHeadroom = 0f
        if (restoreDefaultColorMode) {
            hasAppliedHdrColorMode = false
            lastWasHdrVideo = false
        }
        hasAppliedHeadroom = hasAppliedHdrColorMode
    }

    private fun resolveActiveDisplay(activity: Activity?, playerView: PlayerView?): Display? {
        val surfaceView = playerView?.videoSurfaceView as? SurfaceView
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity?.display ?: surfaceView?.display
        } else {
            @Suppress("DEPRECATION")
            activity?.windowManager?.defaultDisplay ?: surfaceView?.display
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun applyHdrColorModeApi26(
        activity: Activity?,
        playerView: PlayerView?,
        enableHdr: Boolean
    ) {
        val win = activity?.window ?: return
        if (enableHdr) {
            val display = resolveActiveDisplay(activity, playerView)
            val supportsHdr = (display?.isHdr == true) ||
                activity.resources.configuration.isScreenHdr
            if (!supportsHdr) return
            if (win.colorMode != ActivityInfo.COLOR_MODE_HDR) {
                win.colorMode = ActivityInfo.COLOR_MODE_HDR
            }
            hasAppliedHdrColorMode = true
            hasAppliedHeadroom = true
        } else {
            if (win.colorMode != ActivityInfo.COLOR_MODE_DEFAULT) {
                win.colorMode = ActivityInfo.COLOR_MODE_DEFAULT
            }
            hasAppliedHdrColorMode = false
        }
    }

    private fun applyHdrWindowHeadroom(
        activity: Activity?,
        playerView: PlayerView?,
        boostNormalized: Float,
        forceReapply: Boolean
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            hasAppliedHeadroom = hasAppliedHdrColorMode
            return
        }
        runCatching {
            val display = resolveActiveDisplay(activity, playerView)
            val maxHeadroom = if (display != null && display.isHdrSdrRatioAvailable) {
                // Scale up toward display's reported HDR/SDR ratio, safely clamped to [1.5f..4.0f]
                display.hdrSdrRatio.coerceIn(1.5f, 4.0f)
            } else {
                4.0f
            }
            val targetHeadroom = (1.0f + boostNormalized * (maxHeadroom - 1.0f)).coerceIn(1.0f, 4.0f)
            if (!forceReapply && abs(targetHeadroom - lastAppliedWindowHeadroom) < 0.01f) {
                return
            }
            applyWindowDesiredHdrHeadroomApi35(activity, targetHeadroom)
            lastAppliedWindowHeadroom = targetHeadroom
            hasAppliedHeadroom = true
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun applySdrExtendedHeadroomApi34(
        activity: Activity?,
        playerView: PlayerView?,
        boostNormalized: Float,
        forceReapply: Boolean
    ) {
        runCatching {
            val display = resolveActiveDisplay(activity, playerView)
            val maxHeadroom = if (display != null && display.isHdrSdrRatioAvailable) {
                display.hdrSdrRatio.coerceIn(1.0f, 1.5f)
            } else {
                1.0f
            }
            val targetRatio = (1.0f + boostNormalized * (maxHeadroom - 1.0f)).coerceIn(1.0f, 1.5f)
            if (targetRatio <= 1.001f) {
                if (hasAppliedSurfaceExtendedRange || lastAppliedWindowHeadroom != 0f) {
                    reset(activity = activity, playerView = playerView, restoreDefaultColorMode = false)
                }
                return
            }
            if (!forceReapply && hasAppliedSurfaceExtendedRange && abs(targetRatio - lastAppliedSurfaceRatio) < 0.005f) {
                return
            }

            applySurfaceControlExtendedRangeApi34(playerView, targetRatio)
            hasAppliedSurfaceExtendedRange = true
            lastAppliedSurfaceRatio = targetRatio

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                applyWindowDesiredHdrHeadroomApi35(activity, targetRatio)
                lastAppliedWindowHeadroom = targetRatio
            }
            hasAppliedHeadroom = true
        }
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
        val target = if (desiredHeadroom > 1.0f) desiredHeadroom.coerceAtMost(4.0f) else 0f
        if (abs(lp.desiredHdrHeadroom - target) >= 0.005f || (target == 0f && lp.desiredHdrHeadroom != 0f)) {
            lp.desiredHdrHeadroom = target
            win.attributes = lp
        }
    }
}
