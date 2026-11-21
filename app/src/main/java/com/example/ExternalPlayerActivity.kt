package com.example

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.data.VideoThumbnailCache
import com.example.diagnostics.OnyxCrashLogger
import com.example.model.CutoutMode
import com.example.model.ExternalLaunchRequest
import com.example.player.OnyxPlayerCoordinator
import com.example.ui.NocturneViewModel
import com.example.ui.player.NocturnePlayerScreen
import com.example.ui.theme.MyApplicationTheme

/**
 * Dedicated isolated cold-start Activity for external "Open With Onyx" (ACTION_VIEW) video launches.
 * Mirrors the VLC / MX Player architecture so every File Manager launch gets a fresh Window and
 * SurfaceView — never colliding with a backgrounded MainActivity in Recents.
 */
class ExternalPlayerActivity : ComponentActivity() {

    private val viewModel: NocturneViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return NocturneViewModel(application, isExternalPlayerOnly = true) as T
            }
        }
    }

    private var displayManager: DisplayManager? = null
    private var displayListener: DisplayManager.DisplayListener? = null
    private var hasCleanedUpSession: Boolean = false
    private var pendingFinishAfterMoveToBack: Boolean = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private val deferredFinishFallbackRunnable = Runnable {
        finishPendingAfterMoveToBackIfNeeded()
    }

    private fun getActiveDisplayCompat(): android.view.Display? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay
        }
    }

    private fun applyAdaptivePeakRefreshRate() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        val activeDisplay = getActiveDisplayCompat() ?: return
        val currentMode = activeDisplay.mode ?: return
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isPowerSave = powerManager?.isPowerSaveMode == true

        val currentCandidate = DisplayModeCandidate(
            modeId = currentMode.modeId,
            physicalWidth = currentMode.physicalWidth,
            physicalHeight = currentMode.physicalHeight,
            refreshRate = currentMode.refreshRate
        )
        val supportedCandidates = activeDisplay.supportedModes.map { mode ->
            DisplayModeCandidate(
                modeId = mode.modeId,
                physicalWidth = mode.physicalWidth,
                physicalHeight = mode.physicalHeight,
                refreshRate = mode.refreshRate
            )
        }
        val selection = selectAdaptivePeakDisplayMode(
            currentMode = currentCandidate,
            supportedModes = supportedCandidates,
            isPowerSaveMode = isPowerSave
        )

        viewModel.updateDeviceRefreshRateHz(selection.detectedRefreshRateHz)

        val attrs = window.attributes
        if (
            attrs.preferredDisplayModeId != selection.preferredDisplayModeId ||
            attrs.preferredRefreshRate != selection.preferredRefreshRate
        ) {
            attrs.preferredDisplayModeId = selection.preferredDisplayModeId
            attrs.preferredRefreshRate = selection.preferredRefreshRate
            window.attributes = attrs
        }
    }

    private fun configureCinemaWindowChrome() {
        window.setBackgroundDrawableResource(android.R.color.black)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val lp = window.attributes
            lp.layoutInDisplayCutoutMode = when (viewModel.globalSettings.value.cutoutMode) {
                CutoutMode.EXTEND_INTO_CUTOUT -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
                CutoutMode.LETTERBOX_CUTOUT -> WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER
            }
            window.attributes = lp
        }
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        applyPlayerWindowColorMode(
            window = window,
            display = getActiveDisplayCompat(),
            isPlayerOpen = true
        )
    }

    private fun cleanupExternalSessionOnce() {
        if (hasCleanedUpSession) return
        hasCleanedUpSession = true
        viewModel.closeExternalIntentSession()
    }

    private fun finishPendingAfterMoveToBackIfNeeded() {
        if (pendingFinishAfterMoveToBack && !isFinishing) {
            pendingFinishAfterMoveToBack = false
            mainHandler.removeCallbacks(deferredFinishFallbackRunnable)
            finish()
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    private fun exitExternalPlayerCleanly() {
        cleanupExternalSessionOnce()
        when {
            // CASE A — Cold-Start Standalone Task: remove empty Onyx card and return directly to File Manager
            isTaskRoot -> {
                finishAndRemoveTask()
            }
            // CASE B — Stacked Over a Live MainActivity in Onyx's Single Task: slide task behind File Manager
            // first so MainActivity never flashes, then finish ExternalPlayerActivity cleanly in onStop()
            OnyxPlayerCoordinator.isMainActivityAliveInTask(taskId) -> {
                pendingFinishAfterMoveToBack = true
                mainHandler.removeCallbacks(deferredFinishFallbackRunnable)
                mainHandler.postDelayed(deferredFinishFallbackRunnable, 350L)
                moveTaskToBack(true)
            }
            // CASE C — Embedded Inside File Manager's / Telegram's Own Task: plain finish() only
            else -> {
                finish()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        OnyxCrashLogger.install(applicationContext)
        window.setBackgroundDrawableResource(android.R.color.black)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splashScreenView ->
                splashScreenView.remove()
            }
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )

        super.onCreate(savedInstanceState)

        // Immediately free any backgrounded hardware MediaCodec from MainActivity in Recents
        // and finish any stale previous ExternalPlayerActivity instance.
        OnyxPlayerCoordinator.releaseActivePlayer()
        OnyxPlayerCoordinator.registerExternalActivity(this)

        val videoUri = intent?.data
        val launchedFromHistory =
            ((intent?.flags ?: 0) and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
        if (videoUri == null || launchedFromHistory) {
            finish()
            return
        }

        // Critical path FIRST: resolve metadata and trigger ExoPlayer.prepare() before display/listener setup
        val (resolvedName, sizeBytes) = try {
            resolveExternalIntentMeta(applicationContext, videoUri)
        } catch (_: Exception) {
            val fallbackName = runCatching {
                videoUri.lastPathSegment
                    ?.substringAfterLast('/')
                    ?.let { Uri.decode(it).substringAfterLast('/') }
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "External Video"
            fallbackName to -1L
        }
        val request = ExternalLaunchRequest(
            launchId = System.nanoTime(),
            uri = videoUri,
            title = resolvedName,
            sizeBytes = sizeBytes,
            sessionId = 1,
            isWarmLaunch = false
        )
        viewModel.openExternalVideoIntent(request, deferPrepareUntilStarted = false)

        configureCinemaWindowChrome()

        setContent {
            val globalSettings by viewModel.globalSettings.collectAsState()
            val dynamicCinemaColorArgb by viewModel.dynamicCinemaColorArgb.collectAsState()

            DisposableEffect(Unit) {
                onDispose {
                    cleanupExternalSessionOnce()
                }
            }

            MyApplicationTheme(
                accentOption = globalSettings.accentTheme,
                globalSettings = globalSettings,
                dynamicCinemaColorArgb = dynamicCinemaColorArgb,
                isPlayerOpen = true
            ) {
                // Plain Compose Box with pure #000000 OLED backdrop — zero splash, zero HomeScreen, zero scrim
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF000000))
                ) {
                    NocturnePlayerScreen(
                        viewModel = viewModel,
                        onBackToLibrary = { exitExternalPlayerCleanly() }
                    )
                }
            }
        }

        // Defer non-critical refresh rate & DisplayManager listener registration past Frame 1 mount
        window.decorView.post {
            if (isFinishing || isDestroyed) return@post
            applyAdaptivePeakRefreshRate()
            if (displayListener == null) {
                val dm = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
                if (dm != null) {
                    displayManager = dm
                    val listener = object : DisplayManager.DisplayListener {
                        override fun onDisplayAdded(displayId: Int) {}
                        override fun onDisplayRemoved(displayId: Int) {}
                        override fun onDisplayChanged(displayId: Int) {
                            val currentDisplayId = getActiveDisplayCompat()?.displayId
                            if (currentDisplayId != null && displayId == currentDisplayId) {
                                applyAdaptivePeakRefreshRate()
                            }
                        }
                    }
                    displayListener = listener
                    dm.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (pendingFinishAfterMoveToBack) {
            finishPendingAfterMoveToBackIfNeeded()
            return
        }
        applyAdaptivePeakRefreshRate()
        applyPlayerWindowColorMode(
            window = window,
            display = getActiveDisplayCompat(),
            isPlayerOpen = true
        )
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onStop() {
        super.onStop()
        finishPendingAfterMoveToBackIfNeeded()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            viewModel.globalSettings.value.rememberState.pipMode &&
            viewModel.isPipPreferenceEnabled.value &&
            viewModel.playerEngine.isPlaying.value
        ) {
            try {
                val params = android.app.PictureInPictureParams.Builder().build()
                enterPictureInPictureMode(params)
            } catch (_: Exception) {
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        if (!isInPictureInPictureMode && lifecycle.currentState == androidx.lifecycle.Lifecycle.State.CREATED) {
            // User dismissed the PiP window cleanly
            exitExternalPlayerCleanly()
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            VideoThumbnailCache.trimHalf()
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(deferredFinishFallbackRunnable)
        displayListener?.let { listener ->
            try {
                displayManager?.unregisterDisplayListener(listener)
            } catch (_: Exception) {
            }
        }
        displayListener = null
        displayManager = null
        OnyxPlayerCoordinator.unregisterExternalActivity(this)
        cleanupExternalSessionOnce()
        super.onDestroy()
    }
}
