package com.example.player

import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Rational
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.BackgroundPipBehavior
import com.example.model.PipWindowMode

/**
 * Native Android System Picture-in-Picture (PiP) controller for MainActivity & ExternalPlayerActivity.
 *
 * Provides:
 * - Safe Rational aspect-ratio clamping ([0.42..2.38] per Android WindowManager rules)
 * - Dynamic Play/Pause, Previous, and Next RemoteActions inside the System PiP window
 * - Android 12+ (API 31+) setAutoEnterEnabled & setSeamlessResizeEnabled for silky gesture-nav PiP
 * - Short-lived pending-entry guard so ON_PAUSE during PiP morph never prematurely pauses ExoPlayer
 */
object OnyxSystemPipController {

    const val ACTION_PIP_CONTROL = "com.aistudio.onyx.action.PIP_CONTROL"
    const val EXTRA_CONTROL_TYPE = "extra_pip_control_type"
    const val CONTROL_PLAY_PAUSE = 1
    const val CONTROL_PREVIOUS = 2
    const val CONTROL_NEXT = 3

    private val mainHandler = Handler(Looper.getMainLooper())
    private var clearPendingRunnable: Runnable? = null

    @Volatile
    var isPendingPipEntry: Boolean = false
        private set

    fun isSystemPipSupported(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return try {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Marks an imminent System PiP entry so ON_PAUSE fired during the PiP animation
     * never mistakes the transition for an app-background pause.
     */
    fun markPendingPipEntry() {
        isPendingPipEntry = true
        clearPendingRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            isPendingPipEntry = false
            clearPendingRunnable = null
        }
        clearPendingRunnable = r
        mainHandler.postDelayed(r, 1500L)
    }

    fun clearPendingPipEntry() {
        isPendingPipEntry = false
        clearPendingRunnable?.let { mainHandler.removeCallbacks(it) }
        clearPendingRunnable = null
    }

    /**
     * Computes an Android-safe Rational aspect ratio strictly inside [0.42 .. 2.38]
     * (Android throws IllegalArgumentException outside [1/2.39 .. 2.39]).
     */
    fun computeSafeAspectRatio(videoWidth: Int, videoHeight: Int): Rational {
        if (videoWidth <= 0 || videoHeight <= 0) {
            return Rational(16, 9)
        }
        val raw = videoWidth.toFloat() / videoHeight.toFloat()
        val clamped = raw.coerceIn(0.42f, 2.38f)
        val scaledNum = (clamped * 1000f).toInt().coerceIn(420, 2380)
        return Rational(scaledNum, 1000)
    }

    /**
     * Determines whether Android 12+ automatic gesture-nav System PiP should be armed right now.
     */
    fun shouldArmAutoSystemPip(
        context: Context,
        isPlayerOpen: Boolean,
        isPlayingFromVault: Boolean,
        isPlayingOrPlayWhenReady: Boolean,
        isMusicOnlyMode: Boolean,
        isExplicitBackgroundPlayOn: Boolean,
        backgroundPipBehavior: BackgroundPipBehavior,
        pipWindowMode: PipWindowMode
    ): Boolean {
        if (!isSystemPipSupported(context)) return false
        if (!isPlayerOpen || isPlayingFromVault || !isPlayingOrPlayWhenReady) return false
        if (isMusicOnlyMode || isExplicitBackgroundPlayOn) return false
        if (backgroundPipBehavior != BackgroundPipBehavior.AUTO_PIP) return false
        // If user chose Custom Resizable Popup AND overlay permission is granted, let onUserLeaveHint
        // launch our Custom Resizable Popup instead of Android's System PiP hijacking Home swipe.
        if (pipWindowMode == PipWindowMode.CUSTOM_RESIZABLE_POPUP &&
            OnyxFloatingPopupManager.canDrawOverlays(context)
        ) {
            return false
        }
        return true
    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun buildPipParams(
        context: Context,
        videoWidth: Int,
        videoHeight: Int,
        isPlaying: Boolean,
        autoEnterEnabled: Boolean
    ): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(computeSafeAspectRatio(videoWidth, videoHeight))
            .setActions(buildRemoteActions(context, isPlaying))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnterEnabled)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun buildRemoteActions(context: Context, isPlaying: Boolean): List<RemoteAction> {
        val prevAction = createControlAction(
            context = context,
            iconRes = R.drawable.ic_pip_prev,
            title = "Previous",
            controlType = CONTROL_PREVIOUS,
            requestCode = 9101
        )
        val playPauseAction = createControlAction(
            context = context,
            iconRes = if (isPlaying) R.drawable.ic_pip_pause else R.drawable.ic_pip_play,
            title = if (isPlaying) "Pause" else "Play",
            controlType = CONTROL_PLAY_PAUSE,
            requestCode = 9102
        )
        val nextAction = createControlAction(
            context = context,
            iconRes = R.drawable.ic_pip_next,
            title = "Next",
            controlType = CONTROL_NEXT,
            requestCode = 9103
        )
        return listOf(prevAction, playPauseAction, nextAction)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun createControlAction(
        context: Context,
        iconRes: Int,
        title: String,
        controlType: Int,
        requestCode: Int
    ): RemoteAction {
        val intent = Intent(ACTION_PIP_CONTROL).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_CONTROL_TYPE, controlType)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return RemoteAction(
            Icon.createWithResource(context, iconRes),
            title,
            title,
            pendingIntent
        )
    }

    /**
     * Keeps the Activity's PictureInPictureParams up to date for API 26–36 (aspect ratio,
     * dynamic Play/Pause button, and Android 12+ auto-enter gesture PiP).
     */
    fun syncSystemPipParams(
        activity: Activity,
        videoWidth: Int,
        videoHeight: Int,
        isPlaying: Boolean,
        autoEnterEnabled: Boolean
    ) {
        if (!isSystemPipSupported(activity)) return
        if (activity.isFinishing || activity.isDestroyed) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val params = buildPipParams(
                    context = activity,
                    videoWidth = videoWidth,
                    videoHeight = videoHeight,
                    isPlaying = isPlaying,
                    autoEnterEnabled = autoEnterEnabled
                )
                activity.setPictureInPictureParams(params)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Immediately enters Native Android System PiP with proper aspect ratio and transport controls.
     */
    fun enterSystemPip(
        activity: Activity,
        videoWidth: Int,
        videoHeight: Int,
        isPlaying: Boolean,
        autoEnterEnabled: Boolean = false
    ): Boolean {
        if (!isSystemPipSupported(activity)) return false
        if (activity.isFinishing || activity.isDestroyed) return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return try {
            markPendingPipEntry()
            val params = buildPipParams(
                context = activity,
                videoWidth = videoWidth,
                videoHeight = videoHeight,
                isPlaying = isPlaying,
                autoEnterEnabled = autoEnterEnabled
            )
            activity.enterPictureInPictureMode(params)
        } catch (_: Exception) {
            clearPendingPipEntry()
            false
        }
    }

    /**
     * Registers a non-exported BroadcastReceiver for System PiP RemoteAction clicks.
     */
    fun registerControlReceiver(
        activity: Activity,
        onPlayPause: () -> Unit,
        onPrevious: () -> Unit,
        onNext: () -> Unit
    ): BroadcastReceiver {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != ACTION_PIP_CONTROL) return
                when (intent.getIntExtra(EXTRA_CONTROL_TYPE, 0)) {
                    CONTROL_PLAY_PAUSE -> onPlayPause()
                    CONTROL_PREVIOUS -> onPrevious()
                    CONTROL_NEXT -> onNext()
                }
            }
        }
        val filter = IntentFilter(ACTION_PIP_CONTROL)
        ContextCompat.registerReceiver(
            activity,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        return receiver
    }
}
