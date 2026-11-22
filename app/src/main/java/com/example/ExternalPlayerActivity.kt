package com.example

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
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
import java.io.File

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

    private fun exitExternalPlayerCleanly() {
        cleanupExternalSessionOnce()
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        if (isTaskRoot) {
            finishAndRemoveTask()
        } else {
            finish()
        }
    }

    private fun isUriReadableSafely(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme == "http" || scheme == "https" || scheme == "rtsp") return true
        if (scheme == "file") {
            val path = uri.path ?: return false
            return runCatching { File(path).exists() && File(path).canRead() }.getOrDefault(false)
        }
        return try {
            applicationContext.contentResolver
                .openAssetFileDescriptor(uri, "r")
                ?.use { true } ?: false
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splashScreenView ->
                splashScreenView.remove()
            }
        }
        OnyxCrashLogger.install(applicationContext)
        window.setBackgroundDrawableResource(android.R.color.black)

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

        val originalVideoUri = intent?.data
        val launchedFromHistory =
            ((intent?.flags ?: 0) and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
        if (originalVideoUri == null || launchedFromHistory) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            if (isTaskRoot) finishAndRemoveTask() else finish()
            return
        }

        // If recreated after OS process death (e.g., YouTube killed Onyx in Recents), verify that the
        // File Manager temporary FLAG_GRANT_READ_URI_PERMISSION grant is still valid; if revoked,
        // fall back to a readable matched internal MediaStore URI or exit cleanly instead of stalling.
        var effectiveVideoUri = originalVideoUri
        if (savedInstanceState != null && !isUriReadableSafely(originalVideoUri)) {
            val savedMatchedInternalUri = savedInstanceState.getString(STATE_MATCHED_INTERNAL_URI)
            val savedTitle = savedInstanceState.getString(STATE_EXTERNAL_TITLE).orEmpty()
            val savedSize = savedInstanceState.getLong(STATE_EXTERNAL_SIZE_BYTES, -1L)
            val fallbackInternalUri = viewModel.findReadableMatchedInternalUri(
                originalUri = originalVideoUri,
                displayName = savedTitle,
                sizeBytes = savedSize,
                savedMatchedInternalUriString = savedMatchedInternalUri
            )
            if (fallbackInternalUri != null) {
                effectiveVideoUri = fallbackInternalUri
            } else {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                if (isTaskRoot) finishAndRemoveTask() else finish()
                return
            }
        }

        // Critical path FIRST: resolve metadata and trigger ExoPlayer.prepare() before display/listener setup
        val (resolvedName, sizeBytes) = try {
            resolveExternalIntentMeta(applicationContext, effectiveVideoUri)
        } catch (_: Exception) {
            val fallbackName = runCatching {
                effectiveVideoUri.lastPathSegment
                    ?.substringAfterLast('/')
                    ?.let { Uri.decode(it).substringAfterLast('/') }
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "External Video"
            fallbackName to -1L
        }
        val request = ExternalLaunchRequest(
            launchId = System.nanoTime(),
            uri = effectiveVideoUri,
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

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val activeVideo = viewModel.playerEngine.currentVideo.value
        if (activeVideo != null) {
            activeVideo.matchedInternalUriString?.let {
                outState.putString(STATE_MATCHED_INTERNAL_URI, it)
            }
            outState.putString(STATE_EXTERNAL_TITLE, activeVideo.displayName.ifBlank { activeVideo.title })
            outState.putLong(STATE_EXTERNAL_SIZE_BYTES, activeVideo.sizeBytes)
        }
    }

    override fun onDestroy() {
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

    companion object {
        private const val STATE_MATCHED_INTERNAL_URI = "ext_state_matched_internal_uri"
        private const val STATE_EXTERNAL_TITLE = "ext_state_title"
        private const val STATE_EXTERNAL_SIZE_BYTES = "ext_state_size_bytes"
    }
}
