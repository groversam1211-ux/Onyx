package com.example

import android.content.BroadcastReceiver
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.annotation.OptIn
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.NocturnePrefs
import com.example.data.OnyxCustomFontManager
import com.example.player.OnyxAssSupport
import com.example.player.OnyxPipSessionHolder
import com.example.player.OnyxSystemPipController
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Lightweight dedicated System Picture-in-Picture Activity hosted in its own taskAffinity
 * (`${applicationId}.pip`) so System PiP floats directly over Onyx's Homepage (MainActivity)
 * and remains in PiP whenever the user taps the Onyx launcher icon.
 */
@OptIn(UnstableApi::class)
class OnyxPipActivity : ComponentActivity() {

    private var playerView: PlayerView? = null
    private var subtitleTextView: TextView? = null
    private var bitmapSubtitleView: ImageView? = null
    private var pipControlReceiver: BroadcastReceiver? = null

    private var hasEnteredPip: Boolean = false
    private var hasHandledExit: Boolean = false
    private var suppressDismissOnExit: Boolean = false
    private var hasPostedInitialPipEntry: Boolean = false

    private fun isInPipModeCompat(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode
    }

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.example.locale.OnyxLocaleManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splashScreenView ->
                try {
                    splashScreenView.remove()
                } catch (_: Throwable) {
                }
            }
        }
        window.setBackgroundDrawableResource(android.R.color.black)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        super.onCreate(savedInstanceState)

        val session = OnyxPipSessionHolder.currentSession()
        if (session == null || !OnyxPipSessionHolder.hasActiveSession() || session.isVaultVideo()) {
            if (session?.isVaultVideo() == true) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            finishPipActivityQuietly()
            return
        }

        val density = resources.displayMetrics.density
        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val pv = PlayerView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            useController = false
            // Suppress ExoPlayer's default SubtitleView because Onyx merges both embedded and
            // external SRT/ASS/VTT/PGS captions through PlayerEngineManager flows below.
            subtitleView?.visibility = View.GONE
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            setShutterBackgroundColor(Color.BLACK)
            setKeepContentOnPlayerReset(true)
            keepScreenOn = true
        }
        playerView = pv
        root.addView(pv)

        val bitmapSubView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_END
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ).apply {
                val pad = (4f * density).roundToInt()
                setMargins(pad, pad, pad, pad)
            }
        }
        bitmapSubtitleView = bitmapSubView
        root.addView(bitmapSubView)

        val subTextView = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            val subCust = NocturnePrefs(this@OnyxPipActivity).subtitleCustomization
            typeface = OnyxCustomFontManager.resolveSubtitleTypeface(
                context = this@OnyxPipActivity,
                preset = subCust.fontPreset,
                customFileName = subCust.customFontFileName,
                isBold = subCust.isBold
            )
            gravity = Gravity.CENTER
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
            setShadowLayer(2.5f * density, 0f, 1f * density, Color.BLACK)
            val hPad = (7f * density).roundToInt()
            val vPad = (2.5f * density).roundToInt()
            setPadding(hPad, vPad, hPad, vPad)
            background = GradientDrawable().apply {
                setColor(Color.argb(165, 0, 0, 0))
                cornerRadius = 5f * density
            }
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply {
                val hMargin = (8f * density).roundToInt()
                val bMargin = (6f * density).roundToInt()
                setMargins(hMargin, 0, hMargin, bMargin)
            }
        }
        subtitleTextView = subTextView
        root.addView(subTextView)

        setContentView(root)

        OnyxPipSessionHolder.registerPipActivity(this) { suppressDismiss ->
            suppressDismissOnExit = suppressDismiss
            hasHandledExit = true
            detachPlayerViewSafely()
            finishPipActivityQuietly()
        }

        pipControlReceiver = OnyxSystemPipController.registerControlReceiver(
            activity = this,
            onPlayPause = { OnyxPipSessionHolder.dispatchPlayPause() },
            onPrevious = { OnyxPipSessionHolder.dispatchPrevious() },
            onNext = { OnyxPipSessionHolder.dispatchNext() }
        )

        val engine = session.playerEngine
        attachPlayerToView(engine.exoPlayerFlow.value)

        // Keep PlayerView attached if ExoPlayer rebuilds (e.g. Next/Previous track or decoder fallback).
        lifecycleScope.launch {
            engine.exoPlayerFlow.collect { exo ->
                if (!hasHandledExit && !isFinishing && !isDestroyed) {
                    attachPlayerToView(exo)
                }
            }
        }

        // Keep Android System PiP RemoteActions (Play/Pause) and aspect ratio synced live.
        lifecycleScope.launch {
            combine(
                engine.isPlaying,
                engine.playWhenReady,
                engine.videoWidth,
                engine.videoHeight
            ) { playing, playWhenReady, width, height ->
                PipSyncSnapshot(
                    isPlaying = playing || playWhenReady,
                    width = width,
                    height = height
                )
            }.collect { snap ->
                if (!hasHandledExit && !isFinishing && !isDestroyed) {
                    OnyxSystemPipController.syncSystemPipParams(
                        activity = this@OnyxPipActivity,
                        videoWidth = snap.width,
                        videoHeight = snap.height,
                        isPlaying = snap.isPlaying,
                        autoEnterEnabled = false
                    )
                }
            }
        }

        // Keep both text and bitmap subtitles visible inside System PiP.
        lifecycleScope.launch {
            combine(
                engine.subtitlesEnabled,
                engine.activeSubtitleText,
                engine.activeBitmapCues
            ) { enabled, text, bitmapCues ->
                Triple(enabled, text, bitmapCues)
            }.collect { (enabled, text, bitmapCues) ->
                updateSubtitleOverlay(enabled, text, bitmapCues)
            }
        }

        // Keep native libass ASS/SSA subtitles synchronized inside System PiP.
        lifecycleScope.launch {
            combine(
                engine.assHandlerFlow,
                engine.subtitlesEnabled,
                engine.isActiveAssTrackRenderedByLibass
            ) { assHandler, enabled, assActive ->
                Pair(assHandler, enabled && assActive)
            }.collect { (assHandler, visible) ->
                if (!hasHandledExit && !isFinishing && !isDestroyed) {
                    OnyxAssSupport.syncAssOverlayInPlayerView(
                        playerView = playerView,
                        assHandler = assHandler,
                        visible = visible
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val session = OnyxPipSessionHolder.currentSession()
        if (session == null || !OnyxPipSessionHolder.hasActiveSession() || session.isVaultVideo()) {
            finishPipActivityQuietly()
            return
        }
        hasHandledExit = false
        suppressDismissOnExit = false
        attachPlayerToView(session.playerEngine.exoPlayerFlow.value)
        if (!isInPipModeCompat()) {
            hasEnteredPip = false
            hasPostedInitialPipEntry = false
            scheduleInitialPipEntry()
        }
    }

    override fun onResume() {
        super.onResume()
        val session = OnyxPipSessionHolder.currentSession()
        if (session == null || !OnyxPipSessionHolder.hasActiveSession() || session.isVaultVideo()) {
            if (!hasHandledExit) {
                hasHandledExit = true
                detachPlayerViewSafely()
                finishPipActivityQuietly()
            }
            return
        }
        playerView?.onResume()
        if (!hasEnteredPip && !hasHandledExit && !isInPipModeCompat() && !hasPostedInitialPipEntry) {
            scheduleInitialPipEntry()
        }
    }

    private fun scheduleInitialPipEntry() {
        hasPostedInitialPipEntry = true
        window.decorView.post {
            attemptEnterSystemPip()
        }
    }

    private fun attemptEnterSystemPip() {
        if (isFinishing || isDestroyed || hasEnteredPip || hasHandledExit || isInPipModeCompat()) {
            return
        }
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            hasPostedInitialPipEntry = false
            return
        }
        val session = OnyxPipSessionHolder.currentSession()
        if (session == null || session.isVaultVideo()) {
            hasHandledExit = true
            detachPlayerViewSafely()
            finishPipActivityQuietly()
            return
        }
        val engine = session.playerEngine
        val playingNow = engine.isPlaying.value || engine.playWhenReady.value
        val entered = OnyxSystemPipController.enterSystemPip(
            activity = this,
            videoWidth = engine.videoWidth.value,
            videoHeight = engine.videoHeight.value,
            isPlaying = playingNow,
            autoEnterEnabled = false
        )
        if (!entered) {
            hasHandledExit = true
            detachPlayerViewSafely()
            OnyxPipSessionHolder.notifyPipFailedRestoreFullscreen(this)
            finishPipActivityQuietly()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        if (isInPictureInPictureMode) {
            hasEnteredPip = true
            OnyxSystemPipController.clearPendingPipEntry()
            OnyxPipSessionHolder.notifyEnteredPip()
            return
        }
        if (!hasEnteredPip || hasHandledExit) return
        hasHandledExit = true
        detachPlayerViewSafely()

        val isExpandedToFullscreen = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && !isFinishing
        if (isExpandedToFullscreen) {
            OnyxPipSessionHolder.notifyExpandedToFullscreen(this)
        } else if (!suppressDismissOnExit) {
            OnyxPipSessionHolder.notifyDismissed()
        }
        finishPipActivityQuietly()
    }

    override fun onStop() {
        super.onStop()
        if (isFinishing && hasEnteredPip && !hasHandledExit && !suppressDismissOnExit) {
            hasHandledExit = true
            detachPlayerViewSafely()
            OnyxPipSessionHolder.notifyDismissed()
        }
    }

    override fun onDestroy() {
        pipControlReceiver?.let { receiver ->
            try {
                unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
        pipControlReceiver = null
        OnyxPipSessionHolder.unregisterPipActivity(this)
        detachPlayerViewSafely()
        if (hasEnteredPip && !hasHandledExit && !suppressDismissOnExit) {
            hasHandledExit = true
            OnyxPipSessionHolder.notifyDismissed()
        }
        super.onDestroy()
    }

    private fun attachPlayerToView(exo: ExoPlayer?) {
        val pv = playerView ?: return
        if (pv.player === exo) return
        val sv = pv.videoSurfaceView as? SurfaceView
        if (sv != null) {
            runCatching { (pv.player as? ExoPlayer)?.clearVideoSurfaceView(sv) }
        }
        pv.player = exo
        if (exo != null) {
            pv.onResume()
            OnyxPipSessionHolder.currentSession()?.playerEngine?.registerBoundSurfaceView(sv)
        }
    }

    private fun detachPlayerViewSafely() {
        val pv = playerView ?: return
        OnyxAssSupport.removeAssOverlayFromPlayerView(pv)
        OnyxPipSessionHolder.currentSession()?.playerEngine?.requestAssOverlayRebind()
        val sv = pv.videoSurfaceView as? SurfaceView
        val attachedExo = pv.player as? ExoPlayer
        if (sv != null && attachedExo != null) {
            runCatching { attachedExo.clearVideoSurfaceView(sv) }
        }
        pv.player = null
        pv.onPause()
    }

    private fun updateSubtitleOverlay(
        enabled: Boolean,
        text: String?,
        bitmapCues: List<Cue>
    ) {
        val textView = subtitleTextView
        val bmpView = bitmapSubtitleView
        if (!enabled) {
            textView?.visibility = View.GONE
            bmpView?.setImageBitmap(null)
            bmpView?.visibility = View.GONE
            return
        }
        val cleanText = text?.trim().orEmpty()
        if (cleanText.isNotEmpty()) {
            textView?.text = cleanText
            textView?.visibility = View.VISIBLE
        } else {
            textView?.visibility = View.GONE
        }
        val firstBitmap = bitmapCues.firstOrNull { it.bitmap != null }?.bitmap
        if (firstBitmap != null && cleanText.isEmpty()) {
            bmpView?.setImageBitmap(firstBitmap)
            bmpView?.visibility = View.VISIBLE
        } else {
            bmpView?.setImageBitmap(null)
            bmpView?.visibility = View.GONE
        }
    }

    private fun finishPipActivityQuietly() {
        try {
            finishAndRemoveTask()
        } catch (_: Exception) {
            try {
                finish()
            } catch (_: Exception) {
            }
        }
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private data class PipSyncSnapshot(
        val isPlaying: Boolean,
        val width: Int,
        val height: Int
    )
}
