package com.example.player

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.TextureView
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.R
import com.example.data.NocturnePrefs
import com.example.locale.OnyxLocaleManager
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * True OS-level Custom Resizable PiP Popup powered by WindowManager (SYSTEM_ALERT_WINDOW).
 *
 * Floats cleanly above the Android Home screen and all other apps with:
 * - Hardware-accelerated TextureView clipped smoothly to 16dp rounded corners (zero SurfaceView flicker)
 * - Smooth 1-finger drag anywhere (strictly clamped within visible display bounds)
 * - 2-finger pinch-to-resize AND 1-finger bottom-right corner grip handle resize
 * - Auto-hiding translucent HUD: Expand to Fullscreen, Switch to Background Audio, Close (X),
 *   Prev / Play-Pause / Next, plus a live ultra-slim bottom progress bar
 * - Automatic aspect-ratio adaptation and optional persisted bounds across sessions
 */
@OptIn(UnstableApi::class)
object OnyxFloatingPopupManager {

    interface Callbacks {
        fun onExpandToFullscreen()
        fun onSwitchToBackgroundAudio()
        fun onClosePopup()
        fun onPlayPause()
        fun onPrevious()
        fun onNext()
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    var isShowing: Boolean = false
        private set

    private var windowManager: WindowManager? = null
    private var rootContainer: FrameLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var textureView: TextureView? = null
    private var controlsOverlay: FrameLayout? = null
    private var playPauseButton: ImageButton? = null
    private var progressBar: ProgressBar? = null
    private var attachedPlayer: ExoPlayer? = null
    private var playerListener: Player.Listener? = null
    private var callbacks: Callbacks? = null
    private var prefsRef: NocturnePrefs? = null
    private var rememberBounds: Boolean = true
    private var currentAspectRatio: Float = 16f / 9f
    private var controlsVisible: Boolean = true

    private val autoHideControlsRunnable = Runnable {
        setControlsVisible(false)
    }

    private val progressUpdateRunnable = object : Runnable {
        override fun run() {
            if (!isShowing) return
            val player = attachedPlayer
            val bar = progressBar
            if (player != null && bar != null) {
                val dur = player.duration
                val pos = player.currentPosition.coerceAtLeast(0L)
                if (dur > 0L) {
                    val fraction = ((pos.toDouble() / dur.toDouble()) * 1000.0)
                        .roundToInt()
                        .coerceIn(0, 1000)
                    bar.progress = fraction
                }
            }
            mainHandler.postDelayed(this, 450L)
        }
    }

    fun canDrawOverlays(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                Settings.canDrawOverlays(context)
            } catch (_: Exception) {
                false
            }
        } else {
            true
        }
    }

    fun openOverlayPermissionSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return false
        return try {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun show(
        context: Context,
        player: ExoPlayer,
        videoWidth: Int,
        videoHeight: Int,
        prefs: NocturnePrefs,
        rememberSizeAndPosition: Boolean,
        callbacks: Callbacks
    ): Boolean {
        val appContext = context.applicationContext
        if (!canDrawOverlays(appContext)) return false

        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post {
                show(appContext, player, videoWidth, videoHeight, prefs, rememberSizeAndPosition, callbacks)
            }
            return true
        }

        // Replace any stale overlay cleanly first
        if (isShowing) {
            dismiss(releaseCallbacks = false)
        }

        val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return false
        windowManager = wm
        this.callbacks = callbacks
        this.prefsRef = prefs
        this.rememberBounds = rememberSizeAndPosition
        this.currentAspectRatio = computeClampedPopupAspect(videoWidth, videoHeight)

        val density = appContext.resources.displayMetrics.density
        val (screenW, screenH) = getDisplayBounds(wm, appContext)
        val minWidthPx = (168f * density).roundToInt()
        val maxWidthPx = (minOf(screenW, screenH) * 0.92f).roundToInt().coerceAtLeast(minWidthPx + 40)
        val defaultWidthPx = (248f * density).roundToInt().coerceIn(minWidthPx, maxWidthPx)

        val initialWidthPx = if (rememberSizeAndPosition && prefs.savedPopupWidthPx > 0) {
            prefs.savedPopupWidthPx.coerceIn(minWidthPx, maxWidthPx)
        } else {
            defaultWidthPx
        }
        val initialHeightPx = (initialWidthPx / currentAspectRatio).roundToInt()
            .coerceIn((108f * density).roundToInt(), (screenH * 0.72f).roundToInt())

        val marginPx = (16f * density).roundToInt()
        val defaultX = (screenW - initialWidthPx - marginPx).coerceAtLeast(marginPx)
        val defaultY = (screenH * 0.16f).roundToInt().coerceAtLeast((44f * density).roundToInt())

        val initialX = if (rememberSizeAndPosition && prefs.savedPopupX != Int.MIN_VALUE) {
            prefs.savedPopupX.coerceIn(0, (screenW - initialWidthPx).coerceAtLeast(0))
        } else {
            defaultX
        }
        val initialY = if (rememberSizeAndPosition && prefs.savedPopupY != Int.MIN_VALUE) {
            prefs.savedPopupY.coerceIn((24f * density).roundToInt(), (screenH - initialHeightPx).coerceAtLeast(24))
        } else {
            defaultY
        }

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val lp = WindowManager.LayoutParams(
            initialWidthPx,
            initialHeightPx,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = initialX
            y = initialY
        }
        layoutParams = lp

        val cornerRadiusPx = 16f * density
        val container = FrameLayout(appContext).apply {
            background = GradientDrawable().apply {
                setColor(Color.BLACK)
                cornerRadius = cornerRadiusPx
                setStroke((1f * density).roundToInt().coerceAtLeast(1), Color.argb(68, 255, 255, 255))
            }
            elevation = 14f * density
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, cornerRadiusPx)
                }
            }
        }

        val tv = TextureView(appContext).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        textureView = tv
        container.addView(tv)

        // Slim bottom progress bar (always visible, 2.5dp)
        val pBar = ProgressBar(appContext, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            progress = 0
            progressDrawable = GradientDrawable().apply {
                setColor(Color.argb(90, 255, 255, 255))
            }.let { bg ->
                val clip = android.graphics.drawable.ClipDrawable(
                    GradientDrawable().apply { setColor(Color.parseColor("#FF48D1FF")) },
                    Gravity.START,
                    android.graphics.drawable.ClipDrawable.HORIZONTAL
                )
                android.graphics.drawable.LayerDrawable(arrayOf(bg, clip)).apply {
                    setId(0, android.R.id.background)
                    setId(1, android.R.id.progress)
                }
            }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                (2.5f * density).roundToInt().coerceAtLeast(3),
                Gravity.BOTTOM
            )
        }
        progressBar = pBar
        container.addView(pBar)

        // Interactive Controls Overlay
        val overlay = FrameLayout(appContext).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.argb(115, 0, 0, 0))
        }
        controlsOverlay = overlay

        // Top Bar: Expand (Left) | Background Audio & Close (Right)
        val topBar = FrameLayout(appContext).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            ).apply {
                val pad = (6f * density).roundToInt()
                setMargins(pad, pad, pad, 0)
            }
        }

        val expandBtn = createCircleIconButton(
            context = appContext,
            density = density,
            sizeDp = 30,
            iconRes = R.drawable.ic_pip_expand,
            contentDesc = "Expand to Fullscreen"
        ) {
            this.callbacks?.onExpandToFullscreen()
        }
        topBar.addView(
            expandBtn,
            FrameLayout.LayoutParams(
                (30f * density).roundToInt(),
                (30f * density).roundToInt(),
                Gravity.START or Gravity.CENTER_VERTICAL
            )
        )

        val topRightRow = LinearLayout(appContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val audioHandoffBtn = createCircleIconButton(
            context = appContext,
            density = density,
            sizeDp = 30,
            iconRes = R.drawable.ic_pip_headphones,
            contentDesc = "Switch to Background Audio"
        ) {
            this.callbacks?.onSwitchToBackgroundAudio()
        }
        val closeBtn = createCircleIconButton(
            context = appContext,
            density = density,
            sizeDp = 30,
            iconRes = R.drawable.ic_pip_close,
            contentDesc = "Close Popup"
        ) {
            this.callbacks?.onClosePopup()
        }
        topRightRow.addView(
            audioHandoffBtn,
            LinearLayout.LayoutParams((30f * density).roundToInt(), (30f * density).roundToInt()).apply {
                marginEnd = (6f * density).roundToInt()
            }
        )
        topRightRow.addView(
            closeBtn,
            LinearLayout.LayoutParams((30f * density).roundToInt(), (30f * density).roundToInt())
        )
        topBar.addView(
            topRightRow,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.END or Gravity.CENTER_VERTICAL
            )
        )
        overlay.addView(topBar)

        // Center Transport Row: Prev / Play-Pause / Next
        val centerRow = LinearLayout(appContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }
        val prevBtn = createCircleIconButton(
            context = appContext,
            density = density,
            sizeDp = 32,
            iconRes = R.drawable.ic_pip_prev,
            contentDesc = "Previous"
        ) {
            scheduleControlsAutoHide()
            this.callbacks?.onPrevious()
        }
        val playBtn = createCircleIconButton(
            context = appContext,
            density = density,
            sizeDp = 42,
            iconRes = if (player.isPlaying || player.playWhenReady) R.drawable.ic_pip_pause else R.drawable.ic_pip_play,
            contentDesc = "Play or Pause",
            bgAlpha = 215
        ) {
            scheduleControlsAutoHide()
            this.callbacks?.onPlayPause()
        }
        playPauseButton = playBtn
        val nextBtn = createCircleIconButton(
            context = appContext,
            density = density,
            sizeDp = 32,
            iconRes = R.drawable.ic_pip_next,
            contentDesc = "Next"
        ) {
            scheduleControlsAutoHide()
            this.callbacks?.onNext()
        }
        centerRow.addView(
            prevBtn,
            LinearLayout.LayoutParams((32f * density).roundToInt(), (32f * density).roundToInt()).apply {
                marginEnd = (12f * density).roundToInt()
            }
        )
        centerRow.addView(
            playBtn,
            LinearLayout.LayoutParams((42f * density).roundToInt(), (42f * density).roundToInt())
        )
        centerRow.addView(
            nextBtn,
            LinearLayout.LayoutParams((32f * density).roundToInt(), (32f * density).roundToInt()).apply {
                marginStart = (12f * density).roundToInt()
            }
        )
        overlay.addView(centerRow)

        // Bottom-Right 1-Finger Corner Resize Grip Handle
        val resizeHandle = ImageView(appContext).apply {
            setImageResource(R.drawable.ic_pip_resize)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            alpha = 0.85f
            contentDescription = OnyxLocaleManager.getLocalizedContext(appContext)
                .getString(R.string.cd_drag_resize_popup)
            val pad = (6f * density).roundToInt()
            setPadding(pad, pad, pad, pad)
            layoutParams = FrameLayout.LayoutParams(
                (30f * density).roundToInt(),
                (30f * density).roundToInt(),
                Gravity.BOTTOM or Gravity.END
            ).apply {
                bottomMargin = (3f * density).roundToInt()
                marginEnd = (2f * density).roundToInt()
            }
        }
        setupCornerResizeTouchListener(resizeHandle, wm, appContext, density)
        overlay.addView(resizeHandle)

        container.addView(overlay)

        // Border frame drawn cleanly on top so rounded outline stays crisp above TextureView
        val borderOverlay = View(appContext).apply {
            background = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                cornerRadius = cornerRadiusPx
                setStroke((1f * density).roundToInt().coerceAtLeast(1), Color.argb(85, 255, 255, 255))
            }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isClickable = false
            isFocusable = false
        }
        container.addView(borderOverlay)

        setupDragPinchAndTapTouchListener(container, wm, appContext, density)

        return try {
            wm.addView(container, lp)
            rootContainer = container
            isShowing = true
            controlsVisible = true
            attachPlayerToPopup(player)
            scheduleControlsAutoHide()
            mainHandler.removeCallbacks(progressUpdateRunnable)
            mainHandler.post(progressUpdateRunnable)
            true
        } catch (_: Exception) {
            cleanupInternal()
            false
        }
    }

    private fun attachPlayerToPopup(player: ExoPlayer) {
        attachedPlayer = player
        val tv = textureView ?: return
        try {
            player.clearVideoSurface()
            player.setVideoTextureView(tv)
        } catch (_: Exception) {
        }

        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                updatePlayPauseIcon(isPlaying || player.playWhenReady)
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                updatePlayPauseIcon(playWhenReady)
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val newAspect = computeClampedPopupAspect(videoSize.width, videoSize.height)
                    if (abs(newAspect - currentAspectRatio) > 0.04f) {
                        currentAspectRatio = newAspect
                        applyAspectRatioToCurrentPopup()
                    }
                }
            }
        }
        playerListener = listener
        try {
            player.addListener(listener)
        } catch (_: Exception) {
        }
        updatePlayPauseIcon(player.isPlaying || player.playWhenReady)
    }

    fun reattachPlayerIfShowing(newPlayer: ExoPlayer) {
        if (!isShowing) return
        mainHandler.post {
            if (!isShowing) return@post
            detachPlayerListenerOnly()
            attachPlayerToPopup(newPlayer)
        }
    }

    private fun updatePlayPauseIcon(isPlaying: Boolean) {
        mainHandler.post {
            playPauseButton?.setImageResource(
                if (isPlaying) R.drawable.ic_pip_pause else R.drawable.ic_pip_play
            )
        }
    }

    private fun applyAspectRatioToCurrentPopup() {
        val wm = windowManager ?: return
        val container = rootContainer ?: return
        val lp = layoutParams ?: return
        val ctx = container.context
        val density = ctx.resources.displayMetrics.density
        val (screenW, screenH) = getDisplayBounds(wm, ctx)
        val newHeight = (lp.width / currentAspectRatio).roundToInt()
            .coerceIn((108f * density).roundToInt(), (screenH * 0.72f).roundToInt())
        lp.height = newHeight
        lp.x = lp.x.coerceIn(0, (screenW - lp.width).coerceAtLeast(0))
        lp.y = lp.y.coerceIn((20f * density).roundToInt(), (screenH - lp.height).coerceAtLeast(20))
        try {
            wm.updateViewLayout(container, lp)
        } catch (_: Exception) {
        }
    }

    private fun setupDragPinchAndTapTouchListener(
        container: FrameLayout,
        wm: WindowManager,
        context: Context,
        density: Float
    ) {
        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        var startX = 0
        var startY = 0
        var startRawX = 0f
        var startRawY = 0f
        var isDragging = false
        var isPinching = false

        val scaleDetector = ScaleGestureDetector(
            context,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                    isPinching = true
                    cancelControlsAutoHide()
                    return true
                }

                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    val lp = layoutParams ?: return false
                    val (screenW, screenH) = getDisplayBounds(wm, context)
                    val minW = (168f * density).roundToInt()
                    val maxW = (minOf(screenW, screenH) * 0.92f).roundToInt().coerceAtLeast(minW + 40)
                    val targetW = (lp.width * detector.scaleFactor).roundToInt().coerceIn(minW, maxW)
                    val targetH = (targetW / currentAspectRatio).roundToInt()
                        .coerceIn((108f * density).roundToInt(), (screenH * 0.74f).roundToInt())
                    if (targetW != lp.width || targetH != lp.height) {
                        val centerX = lp.x + lp.width / 2
                        val centerY = lp.y + lp.height / 2
                        lp.width = targetW
                        lp.height = targetH
                        lp.x = (centerX - targetW / 2).coerceIn(0, (screenW - targetW).coerceAtLeast(0))
                        lp.y = (centerY - targetH / 2).coerceIn(
                            (20f * density).roundToInt(),
                            (screenH - targetH).coerceAtLeast(20)
                        )
                        try {
                            wm.updateViewLayout(container, lp)
                        } catch (_: Exception) {
                        }
                    }
                    return true
                }

                override fun onScaleEnd(detector: ScaleGestureDetector) {
                    isPinching = false
                    persistCurrentPopupBounds()
                    if (controlsVisible) scheduleControlsAutoHide()
                }
            }
        )

        container.setOnTouchListener { _, event ->
            scaleDetector.onTouchEvent(event)
            val lp = layoutParams ?: return@setOnTouchListener false

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = lp.x
                    startY = lp.y
                    startRawX = event.rawX
                    startRawY = event.rawY
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (isPinching || event.pointerCount > 1) return@setOnTouchListener true
                    val dx = event.rawX - startRawX
                    val dy = event.rawY - startRawY
                    if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        isDragging = true
                    }
                    if (isDragging) {
                        val (screenW, screenH) = getDisplayBounds(wm, context)
                        lp.x = (startX + dx.roundToInt()).coerceIn(0, (screenW - lp.width).coerceAtLeast(0))
                        lp.y = (startY + dy.roundToInt()).coerceIn(
                            (20f * density).roundToInt(),
                            (screenH - lp.height).coerceAtLeast(20)
                        )
                        try {
                            wm.updateViewLayout(container, lp)
                        } catch (_: Exception) {
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (isDragging) {
                        persistCurrentPopupBounds()
                    } else if (!isPinching) {
                        setControlsVisible(!controlsVisible)
                    }
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    if (isDragging) persistCurrentPopupBounds()
                    isDragging = false
                    isPinching = false
                    true
                }
                else -> false
            }
        }
    }

    private fun setupCornerResizeTouchListener(
        handle: View,
        wm: WindowManager,
        context: Context,
        density: Float
    ) {
        var initialWidth = 0
        var startRawX = 0f

        handle.setOnTouchListener { _, event ->
            val lp = layoutParams ?: return@setOnTouchListener false
            val container = rootContainer ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialWidth = lp.width
                    startRawX = event.rawX
                    cancelControlsAutoHide()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - startRawX).roundToInt()
                    val (screenW, screenH) = getDisplayBounds(wm, context)
                    val minW = (168f * density).roundToInt()
                    val maxW = (minOf(screenW, screenH) * 0.92f).roundToInt().coerceAtLeast(minW + 40)
                    val targetW = (initialWidth + dx).coerceIn(minW, maxW)
                    val targetH = (targetW / currentAspectRatio).roundToInt()
                        .coerceIn((108f * density).roundToInt(), (screenH * 0.74f).roundToInt())
                    lp.width = targetW
                    lp.height = targetH
                    lp.x = lp.x.coerceIn(0, (screenW - targetW).coerceAtLeast(0))
                    lp.y = lp.y.coerceIn((20f * density).roundToInt(), (screenH - targetH).coerceAtLeast(20))
                    try {
                        wm.updateViewLayout(container, lp)
                    } catch (_: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    persistCurrentPopupBounds()
                    scheduleControlsAutoHide()
                    true
                }
                else -> false
            }
        }
    }

    private fun setControlsVisible(visible: Boolean) {
        controlsVisible = visible
        val overlay = controlsOverlay ?: return
        overlay.animate().cancel()
        if (visible) {
            overlay.visibility = View.VISIBLE
            overlay.animate().alpha(1f).setDuration(140L).start()
            scheduleControlsAutoHide()
        } else {
            cancelControlsAutoHide()
            overlay.animate()
                .alpha(0f)
                .setDuration(160L)
                .withEndAction {
                    if (!controlsVisible) {
                        overlay.visibility = View.GONE
                    }
                }
                .start()
        }
    }

    private fun scheduleControlsAutoHide() {
        mainHandler.removeCallbacks(autoHideControlsRunnable)
        mainHandler.postDelayed(autoHideControlsRunnable, 3200L)
    }

    private fun cancelControlsAutoHide() {
        mainHandler.removeCallbacks(autoHideControlsRunnable)
    }

    private fun persistCurrentPopupBounds() {
        if (!rememberBounds) return
        val prefs = prefsRef ?: return
        val lp = layoutParams ?: return
        if (lp.width > 0) {
            prefs.savedPopupWidthPx = lp.width
            prefs.savedPopupX = lp.x
            prefs.savedPopupY = lp.y
        }
    }

    fun dismiss(releaseCallbacks: Boolean = true) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { dismiss(releaseCallbacks) }
            return
        }
        persistCurrentPopupBounds()
        cleanupInternal(releaseCallbacks)
    }

    private fun detachPlayerListenerOnly() {
        val player = attachedPlayer
        val listener = playerListener
        if (player != null && listener != null) {
            try {
                player.removeListener(listener)
            } catch (_: Exception) {
            }
        }
        playerListener = null
    }

    private fun cleanupInternal(releaseCallbacks: Boolean = true) {
        cancelControlsAutoHide()
        mainHandler.removeCallbacks(progressUpdateRunnable)
        detachPlayerListenerOnly()
        val player = attachedPlayer
        val tv = textureView
        if (player != null && tv != null) {
            try {
                player.clearVideoTextureView(tv)
            } catch (_: Exception) {
            }
        }
        attachedPlayer = null
        val container = rootContainer
        val wm = windowManager
        if (container != null && wm != null) {
            try {
                wm.removeViewImmediate(container)
            } catch (_: Exception) {
                try {
                    wm.removeView(container)
                } catch (_: Exception) {
                }
            }
        }
        rootContainer = null
        layoutParams = null
        textureView = null
        controlsOverlay = null
        playPauseButton = null
        progressBar = null
        windowManager = null
        isShowing = false
        if (releaseCallbacks) {
            callbacks = null
        }
    }

    private fun createCircleIconButton(
        context: Context,
        density: Float,
        sizeDp: Int,
        iconRes: Int,
        contentDesc: String,
        bgAlpha: Int = 178,
        onClick: () -> Unit
    ): ImageButton {
        val pad = (sizeDp * 0.22f * density).roundToInt()
        return ImageButton(context).apply {
            setImageResource(iconRes)
            contentDescription = contentDesc
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(bgAlpha, 18, 18, 24))
                setStroke((0.8f * density).roundToInt().coerceAtLeast(1), Color.argb(65, 255, 255, 255))
            }
            setOnClickListener { onClick() }
        }
    }

    private fun computeClampedPopupAspect(width: Int, height: Int): Float {
        if (width <= 0 || height <= 0) return 16f / 9f
        return (width.toFloat() / height.toFloat()).coerceIn(0.58f, 2.35f)
    }

    private fun getDisplayBounds(wm: WindowManager, context: Context): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            bounds.width().coerceAtLeast(360) to bounds.height().coerceAtLeast(360)
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay?.getRealMetrics(dm)
            val w = if (dm.widthPixels > 0) dm.widthPixels else context.resources.displayMetrics.widthPixels
            val h = if (dm.heightPixels > 0) dm.heightPixels else context.resources.displayMetrics.heightPixels
            w.coerceAtLeast(360) to h.coerceAtLeast(360)
        }
    }
}
