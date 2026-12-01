package com.example

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.OpenableColumns
import android.view.Display
import android.view.Window
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.drawToBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.graphics.Bitmap
import com.example.data.NocturnePrefs
import com.example.data.VideoThumbnailCache
import com.example.diagnostics.OnyxCrashLogger
import com.example.model.LibrarySubScreen
import com.example.player.OnyxPlayerCoordinator
import com.example.ui.NocturneViewModel
import com.example.ui.library.NocturneLibraryScreen
import com.example.ui.player.NocturnePlayerScreen
import com.example.ui.splash.CapturedSplashIconMetrics
import com.example.ui.splash.OnyxKineticSplashOverlay
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

internal data class DisplayModeCandidate(
    val modeId: Int,
    val physicalWidth: Int,
    val physicalHeight: Int,
    val refreshRate: Float
)

internal data class AdaptiveDisplaySelection(
    val preferredDisplayModeId: Int,
    val preferredRefreshRate: Float,
    val detectedRefreshRateHz: Float
)

internal fun selectAdaptivePeakDisplayMode(
    currentMode: DisplayModeCandidate,
    supportedModes: List<DisplayModeCandidate>,
    isPowerSaveMode: Boolean
): AdaptiveDisplaySelection {
    if (isPowerSaveMode) {
        return AdaptiveDisplaySelection(
            preferredDisplayModeId = 0,
            preferredRefreshRate = 0f,
            detectedRefreshRateHz = currentMode.refreshRate.coerceIn(60f, 165f)
        )
    }
    val sameResolutionModes = supportedModes.filter { mode ->
        mode.physicalWidth == currentMode.physicalWidth &&
            mode.physicalHeight == currentMode.physicalHeight
    }
    val bestMode = sameResolutionModes.maxByOrNull { it.refreshRate } ?: currentMode
    return AdaptiveDisplaySelection(
        preferredDisplayModeId = bestMode.modeId,
        preferredRefreshRate = bestMode.refreshRate,
        detectedRefreshRateHz = bestMode.refreshRate.coerceIn(60f, 165f)
    )
}

internal fun isActionableExternalVideoIntent(intent: Intent?): Boolean {
    if (intent?.action != Intent.ACTION_VIEW) return false
    if (intent.data == null) return false
    val launchedFromHistory = (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
    return !launchedFromHistory
}

internal fun applyPlayerWindowColorMode(
    window: Window,
    display: Display?,
    isPlayerOpen: Boolean
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val targetColorMode = if (!isPlayerOpen) {
        ActivityInfo.COLOR_MODE_DEFAULT
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && display?.isHdr == true) {
        ActivityInfo.COLOR_MODE_HDR
    } else if (display?.isWideColorGamut == true) {
        ActivityInfo.COLOR_MODE_WIDE_COLOR_GAMUT
    } else {
        ActivityInfo.COLOR_MODE_DEFAULT
    }
    if (window.colorMode != targetColorMode) {
        try {
            window.colorMode = targetColorMode
        } catch (_: Exception) {
        }
    }
}

internal fun resolveExternalIntentMeta(context: Context, uri: Uri): Pair<String, Long> {
    var displayName: String? = null
    var sizeBytes = -1L
    try {
        if (uri.scheme.equals("content", ignoreCase = true)) {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) {
                        displayName = cursor.getString(nameIdx)?.trim()?.takeIf { it.isNotEmpty() }
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            }
        } else if (uri.scheme.equals("file", ignoreCase = true)) {
            val f = uri.path?.let { File(it) }
            if (f != null) {
                displayName = f.name.takeIf { it.isNotBlank() }
                if (f.exists()) sizeBytes = f.length()
            }
        }
    } catch (_: Exception) {
    }
    val fallbackName = runCatching {
        val seg = uri.lastPathSegment?.substringAfterLast('/')
        if (!seg.isNullOrBlank()) Uri.decode(seg).substringAfterLast('/') else null
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: "External Video"
    return (displayName ?: fallbackName) to sizeBytes
}

class MainActivity : ComponentActivity() {
    private val viewModel: NocturneViewModel by viewModels()
    private val _deviceRefreshRateHz = MutableStateFlow(60f)
    val deviceRefreshRateHz: StateFlow<Float> = _deviceRefreshRateHz.asStateFlow()
    private var displayManager: DisplayManager? = null
    private var displayListener: DisplayManager.DisplayListener? = null
    private var pipControlReceiver: android.content.BroadcastReceiver? = null
    private var capturedSplashMetrics by mutableStateOf<CapturedSplashIconMetrics?>(null)
    private var hasSystemSplashHandedOff by mutableStateOf(Build.VERSION.SDK_INT < Build.VERSION_CODES.S)
    private var isSplashFinishedState by mutableStateOf(false)
    private var hasSplashDissolveStartedState by mutableStateOf(false)
    private var shouldRestoreActivePlayerFlag: Boolean = false
    private var pendingSystemSplashRemover: (() -> Unit)? = null
    @Volatile
    private var hasOverlayRequestedSystemSplashRemoval: Boolean = false
    private val splashFailSafeHandler = Handler(Looper.getMainLooper())
    private var pendingSystemSplashFailSafeRunnable: Runnable? = null
    private var pendingOverlayWatchdogRunnable: Runnable? = null

    private fun getActiveDisplayCompat(): android.view.Display? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay
        }
    }

    private fun applyAdaptivePeakRefreshRate(isPlayerOpen: Boolean = viewModel.isPlayerFullScreenOpen.value) {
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

        if (_deviceRefreshRateHz.value != selection.detectedRefreshRateHz) {
            _deviceRefreshRateHz.value = selection.detectedRefreshRateHz
        }
        viewModel.updateDeviceRefreshRateHz(selection.detectedRefreshRateHz)

        // While actively on the Video Player screen, clear any forced peak refresh-rate window override
        // so the window never fights Media3's Surface.setFrameRate() or Android Adaptive Refresh Rate (ARR).
        // Restore peak refresh rate immediately when returning to Library/Folders/Search/History/Settings.
        val targetModeId = if (isPlayerOpen) 0 else selection.preferredDisplayModeId
        val targetRefreshRate = if (isPlayerOpen) 0f else selection.preferredRefreshRate

        val attrs = window.attributes
        if (
            attrs.preferredDisplayModeId != targetModeId ||
            attrs.preferredRefreshRate != targetRefreshRate
        ) {
            attrs.preferredDisplayModeId = targetModeId
            attrs.preferredRefreshRate = targetRefreshRate
            window.attributes = attrs
        }
    }

    private fun cancelSystemSplashFailSafe() {
        pendingSystemSplashFailSafeRunnable?.let { splashFailSafeHandler.removeCallbacks(it) }
        pendingSystemSplashFailSafeRunnable = null
    }

    private fun cancelOverlayWatchdog() {
        pendingOverlayWatchdogRunnable?.let { splashFailSafeHandler.removeCallbacks(it) }
        pendingOverlayWatchdogRunnable = null
    }

    private fun scheduleSystemSplashFailSafeRemoval() {
        cancelSystemSplashFailSafe()
        val runnable = Runnable {
            pendingSystemSplashFailSafeRunnable = null
            removePendingSystemSplash()
        }
        pendingSystemSplashFailSafeRunnable = runnable
        splashFailSafeHandler.postDelayed(runnable, SYSTEM_SPLASH_FAILSAFE_MS)
    }

    private fun removePendingSystemSplash() {
        cancelSystemSplashFailSafe()
        val remover = pendingSystemSplashRemover ?: return
        pendingSystemSplashRemover = null
        try {
            remover()
        } catch (_: Throwable) {
        }
    }

    private fun forceDismissAllSplashOverlays() {
        cancelOverlayWatchdog()
        hasOverlayRequestedSystemSplashRemoval = true
        removePendingSystemSplash()
        hasSystemSplashHandedOff = true
        isSplashFinishedState = true
        hasSplashDissolveStartedState = true
        runCatching { viewModel.setSplashVisible(false) }
    }

    private fun clearLingeringSplashIfPlayerActive() {
        if (shouldRestoreActivePlayerFlag || viewModel.isPlayerFullScreenOpen.value) {
            forceDismissAllSplashOverlays()
        }
    }

    private fun forwardExternalVideoToPlayerActivity(
        incoming: Intent,
        finishSelfAfterForward: Boolean
    ): Boolean {
        if (!isActionableExternalVideoIntent(incoming)) return false
        val uri = incoming.data ?: return false
        val forwardIntent = Intent(this, ExternalPlayerActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            val resolvedType = incoming.type?.takeIf { it.isNotBlank() }
                ?: runCatching { contentResolver.getType(uri) }.getOrNull()
                ?: "video/*"
            setDataAndType(uri, resolvedType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = incoming.clipData ?: android.content.ClipData.newRawUri("video", uri)
        }
        startActivity(forwardIntent)
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
        if (finishSelfAfterForward) {
            finish()
        }
        return true
    }

    private fun measureVisibleSquircleBounds(
        bitmap: Bitmap,
        windowLeftPx: Int,
        windowTopPx: Int,
        iconWidthPx: Int,
        iconHeightPx: Int
    ): CapturedSplashIconMetrics {
        val bw = bitmap.width
        val bh = bitmap.height
        var minX = bw
        var maxX = -1
        var minY = bh
        var maxY = -1

        if (bw > 0 && bh > 0) {
            val pixels = IntArray(bw * bh)
            bitmap.getPixels(pixels, 0, bw, 0, 0, bw, bh)
            var y = 0
            while (y < bh) {
                val rowOffset = y * bw
                var x = 0
                while (x < bw) {
                    if (android.graphics.Color.alpha(pixels[rowOffset + x]) > 200) {
                        if (x < minX) minX = x
                        if (x > maxX) maxX = x
                        if (y < minY) minY = y
                        if (y > maxY) maxY = y
                    }
                    x += 2
                }
                y += 2
            }
        }

        val scaleX = if (bw > 0) iconWidthPx.toFloat() / bw.toFloat() else 1f
        val scaleY = if (bh > 0) iconHeightPx.toFloat() / bh.toFloat() else 1f
        val scannedWidth = if (maxX > minX) (maxX - minX).toFloat() * scaleX else 0f
        val scannedHeight = if (maxY > minY) (maxY - minY).toFloat() * scaleY else 0f
        val scannedMin = minOf(scannedWidth, scannedHeight)

        val sqLeft: Float
        val sqTop: Float
        val sqWidth: Float
        val sqHeight: Float
        val screenSqCenterX: Float
        val screenSqCenterY: Float
        val screenSqSize: Float

        if (maxX <= minX || maxY <= minY || scannedMin < iconWidthPx * 0.40f) {
            val fallbackSize = iconWidthPx * 0.68f
            screenSqCenterX = windowLeftPx + iconWidthPx / 2f
            screenSqCenterY = windowTopPx + iconHeightPx / 2f
            sqWidth = fallbackSize
            sqHeight = fallbackSize
            sqLeft = screenSqCenterX - fallbackSize / 2f
            sqTop = screenSqCenterY - fallbackSize / 2f
            screenSqSize = fallbackSize
        } else {
            sqLeft = windowLeftPx + minX.toFloat() * scaleX
            sqTop = windowTopPx + minY.toFloat() * scaleY
            sqWidth = scannedWidth
            sqHeight = scannedHeight
            screenSqCenterX = sqLeft + sqWidth / 2f
            screenSqCenterY = sqTop + sqHeight / 2f
            screenSqSize = scannedMin
        }

        return CapturedSplashIconMetrics(
            bitmap = bitmap.asImageBitmap(),
            iconWindowLeftPx = windowLeftPx,
            iconWindowTopPx = windowTopPx,
            iconWidthPx = iconWidthPx,
            iconHeightPx = iconHeightPx,
            sqWindowLeftPx = sqLeft,
            sqWindowTopPx = sqTop,
            sqWidthPx = sqWidth,
            sqHeightPx = sqHeight,
            screenSqCenterXPx = screenSqCenterX,
            screenSqCenterYPx = screenSqCenterY,
            screenSqSizePx = screenSqSize
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        OnyxCrashLogger.install(applicationContext)
        window.setBackgroundDrawableResource(android.R.color.black)

        // Guard against Android spawning a duplicate launcher MainActivity on top of an existing task
        // when the user switches away (e.g., to YouTube) and taps the Onyx launcher icon from Home.
        if (!isTaskRoot &&
            intent?.hasCategory(Intent.CATEGORY_LAUNCHER) == true &&
            intent?.action == Intent.ACTION_MAIN
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                splashScreen.setOnExitAnimationListener { splashScreenView ->
                    try {
                        splashScreenView.remove()
                    } catch (_: Throwable) {
                    }
                }
            }
            super.onCreate(savedInstanceState)
            finish()
            return
        }

        if (isActionableExternalVideoIntent(intent)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                splashScreen.setOnExitAnimationListener { splashScreenView ->
                    try {
                        splashScreenView.remove()
                    } catch (_: Throwable) {
                    }
                }
            }
            super.onCreate(savedInstanceState)
            forwardExternalVideoToPlayerActivity(intent, finishSelfAfterForward = true)
            return
        }

        val isStartupAnimationEnabled = NocturnePrefs.isStartupAnimationEnabled(applicationContext)

        // Point 5: Restore active player ONLY when Android preserves savedInstanceState (app stayed in Recents
        // and OS reclaimed the process). Swiping Onyx from Recents clears savedInstanceState (null),
        // guaranteeing a fresh cold-start splash animation straight into Home.
        val restorePlayerOpen = savedInstanceState?.getBoolean(STATE_PLAYER_OPEN, false) == true
        val restorePlayerUri = savedInstanceState?.getString(STATE_PLAYER_URI)
        val restorePlayerTitle = savedInstanceState?.getString(STATE_PLAYER_TITLE).orEmpty()
        val restorePlayerPosMs = savedInstanceState?.getLong(STATE_PLAYER_POS_MS, 0L) ?: 0L
        val shouldRestoreActivePlayer = restorePlayerOpen && !restorePlayerUri.isNullOrBlank()
        val launchedFromHistory = ((intent?.flags ?: 0) and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
        shouldRestoreActivePlayerFlag = shouldRestoreActivePlayer
        val bypassSplashAnimation = (savedInstanceState != null) ||
            hasCompletedColdProcessSplash ||
            !isStartupAnimationEnabled ||
            shouldRestoreActivePlayer ||
            launchedFromHistory
        hasCompletedColdProcessSplash = true

        if (bypassSplashAnimation) {
            hasOverlayRequestedSystemSplashRemoval = true
            hasSystemSplashHandedOff = true
            isSplashFinishedState = true
            hasSplashDissolveStartedState = true
        } else {
            hasOverlayRequestedSystemSplashRemoval = false
            isSplashFinishedState = false
            hasSplashDissolveStartedState = false
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (bypassSplashAnimation) {
                // Returning from Recents after OS process death, warm recreation, active player restore,
                // or Startup Animation disabled -> dismiss system splash immediately with zero wait.
                splashScreen.setOnExitAnimationListener { splashScreenView ->
                    try {
                        splashScreenView.remove()
                    } catch (_: Throwable) {
                    }
                }
                hasSystemSplashHandedOff = true
            } else {
                // Normal fresh cold-start launch: exact untouched 1:1 zero-flash splash handoff with
                // deadlock-proof immediate removal if overlay already signaled ready or splash finished,
                // plus an unconditional hard fail-safe timeout so SplashScreenView can NEVER freeze.
                splashScreen.setOnExitAnimationListener { splashScreenView ->
                    var removedImmediately = false
                    try {
                        if (isFinishing ||
                            isDestroyed ||
                            isSplashFinishedState ||
                            hasOverlayRequestedSystemSplashRemoval ||
                            shouldRestoreActivePlayerFlag
                        ) {
                            splashScreenView.remove()
                            removedImmediately = true
                        } else {
                            val iconView = splashScreenView.iconView
                            if (iconView != null && iconView.width > 0 && iconView.height > 0) {
                                val loc = IntArray(2)
                                iconView.getLocationInWindow(loc)
                                val iconW = iconView.width
                                val iconH = iconView.height
                                val androidBitmap = try {
                                    iconView.drawToBitmap()
                                } catch (_: Throwable) {
                                    null
                                }
                                if (androidBitmap != null) {
                                    capturedSplashMetrics = measureVisibleSquircleBounds(
                                        bitmap = androidBitmap,
                                        windowLeftPx = loc[0],
                                        windowTopPx = loc[1],
                                        iconWidthPx = iconW,
                                        iconHeightPx = iconH
                                    )
                                }
                            }
                            // Hold SplashScreenView until OnyxKineticSplashOverlay commits its first 2 frames underneath
                            pendingSystemSplashRemover = {
                                try {
                                    splashScreenView.remove()
                                } catch (_: Throwable) {
                                }
                            }
                            scheduleSystemSplashFailSafeRemoval()
                        }
                    } catch (_: Throwable) {
                        if (!removedImmediately) {
                            try {
                                splashScreenView.remove()
                            } catch (_: Throwable) {
                            }
                        }
                    } finally {
                        hasSystemSplashHandedOff = true
                    }
                }
            }
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )
        super.onCreate(savedInstanceState)
        OnyxPlayerCoordinator.registerMainActivity(this)
        pipControlReceiver = com.example.player.OnyxSystemPipController.registerControlReceiver(
            activity = this,
            onPlayPause = { viewModel.playerEngine.togglePlayPause() },
            onPrevious = { viewModel.playerEngine.playPrevious() },
            onNext = { viewModel.playerEngine.playNext() }
        )

        if (intent?.getBooleanExtra(OnyxMediaPlaybackService.EXTRA_OPEN_ACTIVE_PLAYER, false) == true) {
            viewModel.reopenActiveBackgroundPlayerIfPresent()
        }

        if (viewModel.isPlayerFullScreenOpen.value) {
            forceDismissAllSplashOverlays()
        } else if (!bypassSplashAnimation) {
            // Activity-level unconditional fail-safe watchdog in case Compose frame clock pauses mid-splash
            val watchdog = Runnable {
                pendingOverlayWatchdogRunnable = null
                if (!isFinishing && !isDestroyed && !isSplashFinishedState) {
                    forceDismissAllSplashOverlays()
                    viewModel.onSplashAnimationFinished()
                }
            }
            pendingOverlayWatchdogRunnable = watchdog
            splashFailSafeHandler.postDelayed(watchdog, ACTIVITY_SPLASH_WATCHDOG_MS)
        }

        // Universal Native-Resolution Peak Refresh Rate Controller (60Hz - 165Hz + LTPO & Battery Saver safe)
        applyAdaptivePeakRefreshRate()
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

        if (bypassSplashAnimation) {
            viewModel.setSplashVisible(false)
            if (shouldRestoreActivePlayer && !viewModel.isPlayerFullScreenOpen.value && restorePlayerUri != null) {
                // Non-blocking process-death restore: never block Main thread before setContent mounts.
                // Compose + SurfaceView mount immediately on Frame 1 while URI readability is verified on IO.
                viewModel.deferInitialLibraryScanUntilFirstFrame()
                viewModel.restoreActivePlayerFromInstanceStateAsync(
                    uriString = restorePlayerUri,
                    title = restorePlayerTitle,
                    positionMs = restorePlayerPosMs,
                    onUnreadable = {
                        if (!isFinishing && !isDestroyed) {
                            shouldRestoreActivePlayerFlag = false
                            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            WindowInsetsControllerCompat(window, window.decorView)
                                .show(WindowInsetsCompat.Type.systemBars())
                            Toast.makeText(
                                this@MainActivity,
                                "Video unavailable — returned to Home",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )
            }
        } else {
            viewModel.setSplashVisible(true)
        }

        setContent {
            val lifecycleOwner = LocalLifecycleOwner.current
            val globalSettings by viewModel.globalSettings.collectAsState()
            val dynamicCinemaColorArgb by viewModel.dynamicCinemaColorArgb.collectAsState()
            val hasStoragePermission by viewModel.hasStoragePermission.collectAsState()
            val isInitialScanComplete by viewModel.isInitialScanCompleteFlow.collectAsState()
            val activeTab by viewModel.activeTab.collectAsState()
            val activeSubScreen by viewModel.activeSubScreen.collectAsState()
            val isPlayingFromVault by viewModel.isPlayingFromVault.collectAsState()
            val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsState()
            val isPlayerOpen by viewModel.isPlayerFullScreenOpen.collectAsState()
            val isEnginePlaying by viewModel.playerEngine.isPlaying.collectAsState()
            val isEnginePlayWhenReady by viewModel.playerEngine.playWhenReady.collectAsState()
            val engineVideoWidth by viewModel.playerEngine.videoWidth.collectAsState()
            val engineVideoHeight by viewModel.playerEngine.videoHeight.collectAsState()
            val isBackgroundPlayEnabled by viewModel.isBackgroundPlayEnabled.collectAsState()
            val isMusicOnlyMode by viewModel.playerEngine.isMusicOnlyMode.collectAsState()

            val isSplashFinished = isSplashFinishedState
            val hasSplashDissolveStarted = hasSplashDissolveStartedState
            var isAppInBackground by remember { mutableStateOf(false) }

            // Keep Android System PictureInPictureParams (aspect ratio, Play/Pause RemoteActions,
            // and Android 12+ auto-enter gesture PiP) continuously synced with playback state.
            LaunchedEffect(
                isPlayerOpen,
                isPlayingFromVault,
                isEnginePlaying,
                isEnginePlayWhenReady,
                engineVideoWidth,
                engineVideoHeight,
                isBackgroundPlayEnabled,
                isMusicOnlyMode,
                globalSettings.backgroundPipBehavior,
                globalSettings.pipWindowMode
            ) {
                val playingActive = isEnginePlaying || isEnginePlayWhenReady
                val armAutoEnter = com.example.player.OnyxSystemPipController.shouldArmAutoSystemPip(
                    context = this@MainActivity,
                    isPlayerOpen = isPlayerOpen,
                    isPlayingFromVault = isPlayingFromVault,
                    isPlayingOrPlayWhenReady = playingActive,
                    isMusicOnlyMode = isMusicOnlyMode,
                    isExplicitBackgroundPlayOn = isBackgroundPlayEnabled,
                    backgroundPipBehavior = globalSettings.backgroundPipBehavior,
                    pipWindowMode = globalSettings.pipWindowMode
                )
                com.example.player.OnyxSystemPipController.syncSystemPipParams(
                    activity = this@MainActivity,
                    videoWidth = engineVideoWidth,
                    videoHeight = engineVideoHeight,
                    isPlaying = playingActive,
                    autoEnterEnabled = armAutoEnter
                )
            }

            LaunchedEffect(Unit) {
                if (!hasSystemSplashHandedOff) {
                    delay(350L)
                    hasSystemSplashHandedOff = true
                }
            }

            LaunchedEffect(isSplashFinished) {
                viewModel.setSplashVisible(!isSplashFinished)
            }

            LaunchedEffect(isPlayerOpen) {
                if (isPlayerOpen) {
                    clearLingeringSplashIfPlayerActive()
                }
            }

            val isVaultTabOpen =
                activeSubScreen == LibrarySubScreen.NONE && activeTab == com.example.model.BottomTab.VAULT
            val isVaultContextActive =
                activeSubScreen == LibrarySubScreen.PRIVATE_VAULT || isVaultTabOpen || isPlayingFromVault

            // Point 3C: Enable FLAG_SECURE ONLY while inside Vault or playing a Vault video; clear otherwise
            LaunchedEffect(isVaultContextActive) {
                if (isVaultContextActive) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            // Preserve HDR / Wide Color Gamut brightness & contrast and release peak refresh-rate lock while VideoPlayerScreen is open
            LaunchedEffect(isPlayerOpen) {
                applyAdaptivePeakRefreshRate(isPlayerOpen = isPlayerOpen)
                applyPlayerWindowColorMode(
                    window = window,
                    display = getActiveDisplayCompat(),
                    isPlayerOpen = isPlayerOpen
                )
            }

            // Point 6.1: Whenever Vault locks (e.g., 5-second background timer triggers isVaultUnlocked = false)
            // while Vault playback or fullscreen player was active, pause playback and restore system status bar
            LaunchedEffect(isVaultUnlocked, isPlayingFromVault, isPlayerOpen, isVaultTabOpen) {
                if (!isVaultUnlocked && (isPlayingFromVault || activeSubScreen == LibrarySubScreen.PRIVATE_VAULT || isVaultTabOpen)) {
                    if (isPlayingFromVault) {
                        viewModel.playerEngine.pause()
                    }
                    WindowInsetsControllerCompat(window, window.decorView)
                        .show(WindowInsetsCompat.Type.statusBars())
                }
            }

            // Point 3B: 5-second background timer for Vault & Recents privacy shield
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_PAUSE -> {
                            if (viewModel.isVaultContextOpen() ||
                                viewModel.isPlayingFromVault.value
                            ) {
                                isAppInBackground = true
                            }
                        }
                        Lifecycle.Event.ON_STOP -> {
                            isAppInBackground = true
                            viewModel.onAppBackgroundedOrStopped()
                        }
                        Lifecycle.Event.ON_START -> {
                            viewModel.onAppForegrounded()
                            isAppInBackground = false
                            if (viewModel.isPlayerFullScreenOpen.value) {
                                clearLingeringSplashIfPlayerActive()
                                WindowInsetsControllerCompat(window, window.decorView).apply {
                                    systemBarsBehavior =
                                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                                    hide(WindowInsetsCompat.Type.systemBars())
                                }
                            }
                        }
                        Lifecycle.Event.ON_RESUME -> {
                            isAppInBackground = false
                            if (!viewModel.isPlayerFullScreenOpen.value) {
                                viewModel.recheckStoragePermission()
                            }
                            if (viewModel.isPlayerFullScreenOpen.value) {
                                clearLingeringSplashIfPlayerActive()
                                WindowInsetsControllerCompat(window, window.decorView).apply {
                                    systemBarsBehavior =
                                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                                    hide(WindowInsetsCompat.Type.systemBars())
                                }
                            }
                        }
                        else -> {}
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            // Point 5A: Request upfront storage permissions right after the startup animation completes
            LaunchedEffect(isSplashFinished, hasStoragePermission) {
                if (isSplashFinished && hasStoragePermission) {
                    viewModel.checkUpfrontStoragePermissionsOnStartup()
                }
            }

            // Exit Dissolve (1550ms – 1850ms): Home screen scales cleanly into place (0.98f -> 1.0f)
            val homeEntranceScale by animateFloatAsState(
                targetValue = if (hasSplashDissolveStarted || isSplashFinished) 1.0f else 0.98f,
                animationSpec = tween(
                    durationMillis = 222,
                    easing = FastOutSlowInEasing
                ),
                label = "homeEntranceScale"
            )

            MyApplicationTheme(
                accentOption = globalSettings.accentTheme,
                globalSettings = globalSettings,
                dynamicCinemaColorArgb = dynamicCinemaColorArgb,
                isPlayerOpen = isPlayerOpen
            ) {
                val rootOnyxTheme = LocalOnyxThemeState.current
                // Root container background is pure #000000 from the very first composition frame
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF000000))
                ) {
                    // Plain Compose Box (never a Material Surface wrapper) so SurfaceView punch-through is never blocked
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .let { mod ->
                                if (!isSplashFinished) {
                                    mod.then(
                                        Modifier.graphicsLayer {
                                            scaleX = homeEntranceScale
                                            scaleY = homeEntranceScale
                                        }
                                    )
                                } else {
                                    mod
                                }
                            }
                            .then(
                                if (isPlayerOpen) Modifier.background(Color(0xFF000000))
                                else Modifier.background(rootOnyxTheme.canvasBackgroundBrush)
                            )
                    ) {
                        AnimatedContent(
                            targetState = isPlayerOpen,
                            transitionSpec = {
                                if (!targetState) {
                                    // Point 2.2: 0ms instant Frame-0 transition back from Video Player to Folder / Home
                                    EnterTransition.None togetherWith ExitTransition.None
                                } else {
                                    (fadeIn(spring(dampingRatio = 0.82f, stiffness = 380f)) +
                                        scaleIn(
                                            initialScale = 0.96f,
                                            animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
                                        )).togetherWith(
                                        fadeOut(spring(dampingRatio = 0.82f, stiffness = 380f)) +
                                            scaleOut(
                                                targetScale = 0.96f,
                                                animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
                                            )
                                    )
                                }
                            },
                            label = "NocturneRootTransition"
                        ) { showPlayer ->
                            if (showPlayer) {
                                NocturnePlayerScreen(
                                    viewModel = viewModel,
                                    onBackToLibrary = {
                                        viewModel.closeFullScreenPlayer()
                                    }
                                )
                            } else {
                                NocturneLibraryScreen(
                                    viewModel = viewModel
                                )
                            }
                        }
                    }

                    // Point 3C: Solid #000000 privacy shield when Vault or Vault playback is backgrounded
                    if (isVaultContextActive && isAppInBackground) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF000000))
                        )
                    }

                    // Zero-Flash 1:1 Handoff 1.35x Startup Animation — NEVER rendered on bypass or over active player
                    if (!bypassSplashAnimation && !isSplashFinished && !isPlayerOpen) {
                        OnyxKineticSplashOverlay(
                            capturedMetrics = capturedSplashMetrics,
                            isReadyToAnimate = hasSystemSplashHandedOff,
                            onReadyToRemoveSystemSplash = {
                                hasOverlayRequestedSystemSplashRemoval = true
                                removePendingSystemSplash()
                            },
                            onDissolveStarted = {
                                hasOverlayRequestedSystemSplashRemoval = true
                                removePendingSystemSplash()
                                hasSplashDissolveStartedState = true
                            },
                            onSplashFinished = {
                                cancelOverlayWatchdog()
                                hasOverlayRequestedSystemSplashRemoval = true
                                removePendingSystemSplash()
                                hasSplashDissolveStartedState = true
                                isSplashFinishedState = true
                                viewModel.onSplashAnimationFinished()
                            }
                        )
                    }
                }
            }
        }

        // Defensive post-mount cleanup so no lingering splash state can ever survive over a restored/active player
        window.decorView.post {
            if (!isFinishing && !isDestroyed) {
                clearLingeringSplashIfPlayerActive()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (isActionableExternalVideoIntent(intent)) {
            forwardExternalVideoToPlayerActivity(intent, finishSelfAfterForward = false)
            return
        }
        // Tapping the Onyx launcher icon or Media3 playback notification while MainActivity is already alive (singleTop):
        // Never re-trigger splash or reset active playback; guarantee any lingering splash overlay is gone.
        forceDismissAllSplashOverlays()
        if (intent.getBooleanExtra(OnyxMediaPlaybackService.EXTRA_OPEN_ACTIVE_PLAYER, false)) {
            viewModel.reopenActiveBackgroundPlayerIfPresent()
        }
        if (!viewModel.isPlayerFullScreenOpen.value) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            WindowInsetsControllerCompat(window, window.decorView)
                .show(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val isPlayerOpen = viewModel.isPlayerFullScreenOpen.value &&
            !viewModel.isPlayingFromVault.value &&
            !viewModel.isExternalIntentSession.value
        val activeVideo = viewModel.playerEngine.currentVideo.value
        if (isPlayerOpen && activeVideo != null && !activeVideo.isExternalIntent) {
            outState.putBoolean(STATE_PLAYER_OPEN, true)
            outState.putString(STATE_PLAYER_URI, activeVideo.uri.toString())
            outState.putString(STATE_PLAYER_TITLE, activeVideo.title)
            outState.putLong(STATE_PLAYER_POS_MS, viewModel.getLiveExactPlayerPositionMs())
        } else {
            outState.putBoolean(STATE_PLAYER_OPEN, false)
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!viewModel.isPlayerFullScreenOpen.value) return
        if (viewModel.isPlayingFromVault.value) return
        val engine = viewModel.playerEngine
        val isPlayingActive = engine.isPlaying.value || engine.playWhenReady.value
        if (!isPlayingActive) return

        // Respect explicit Music-Only Mode or per-session Background Play toggle
        if (engine.isMusicOnlyMode.value || viewModel.isBackgroundPlayEnabled.value) {
            com.example.player.OnyxMediaSessionBridge.ensureServiceConnected(this)
            engine.triggerSmoothSwitchAudioFade()
            return
        }

        val settings = viewModel.globalSettings.value
        when (settings.backgroundPipBehavior) {
            com.example.model.BackgroundPipBehavior.AUTO_PIP -> {
                val wantsCustomPopup = settings.pipWindowMode ==
                    com.example.model.PipWindowMode.CUSTOM_RESIZABLE_POPUP
                if (wantsCustomPopup && com.example.player.OnyxFloatingPopupManager.canDrawOverlays(this)) {
                    viewModel.enterCustomResizablePopup(activity = this, moveToBack = false)
                } else if (com.example.player.OnyxSystemPipController.isSystemPipSupported(this)) {
                    val alreadyInPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode
                    if (!alreadyInPip) {
                        engine.triggerSmoothSwitchAudioFade()
                        val entered = com.example.player.OnyxSystemPipController.enterSystemPip(
                            activity = this,
                            videoWidth = engine.videoWidth.value,
                            videoHeight = engine.videoHeight.value,
                            isPlaying = true,
                            autoEnterEnabled = true
                        )
                        if (entered) {
                            viewModel.setSystemPipMode(true)
                        }
                    }
                }
            }
            com.example.model.BackgroundPipBehavior.BACKGROUND_AUDIO -> {
                com.example.player.OnyxMediaSessionBridge.ensureServiceConnected(this)
                engine.triggerSmoothSwitchAudioFade()
            }
            com.example.model.BackgroundPipBehavior.PAUSE_ON_EXIT -> {
                // Standard ON_PAUSE / ON_STOP pause path handles this cleanly
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: android.content.res.Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        viewModel.setSystemPipMode(isInPictureInPictureMode)
        if (isInPictureInPictureMode) {
            viewModel.playerEngine.triggerSmoothSwitchAudioFade()
        } else {
            if (lifecycle.currentState == Lifecycle.State.CREATED) {
                // User dismissed / swiped away the System PiP window
                viewModel.handleSystemPipDismissed()
            } else {
                // User tapped Expand from System PiP back to Fullscreen
                viewModel.playerEngine.triggerSmoothSwitchAudioFade()
                if (viewModel.isPlayerFullScreenOpen.value) {
                    WindowInsetsControllerCompat(window, window.decorView).apply {
                        systemBarsBehavior =
                            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        hide(WindowInsetsCompat.Type.systemBars())
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (com.example.player.OnyxFloatingPopupManager.isShowing) {
            viewModel.dismissCustomResizablePopup(
                restoreToFullscreen = viewModel.playerEngine.currentVideo.value != null,
                pauseIfConfigured = false
            )
        }
        removePendingSystemSplash()
        clearLingeringSplashIfPlayerActive()
        window.decorView.post {
            if (!isFinishing && !isDestroyed) {
                clearLingeringSplashIfPlayerActive()
            }
        }
        val isPlayerOpen = viewModel.isPlayerFullScreenOpen.value
        applyAdaptivePeakRefreshRate(isPlayerOpen = isPlayerOpen)
        applyPlayerWindowColorMode(
            window = window,
            display = getActiveDisplayCompat(),
            isPlayerOpen = isPlayerOpen
        )
        val inSystemPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode
        viewModel.setSystemPipMode(inSystemPip)
        if (!isPlayerOpen) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            WindowInsetsControllerCompat(window, window.decorView)
                .show(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            VideoThumbnailCache.trimHalf()
        }
    }

    override fun onDestroy() {
        cancelSystemSplashFailSafe()
        cancelOverlayWatchdog()
        pipControlReceiver?.let { receiver ->
            try {
                unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
        pipControlReceiver = null
        OnyxPlayerCoordinator.unregisterMainActivity(this)
        displayListener?.let { listener ->
            try {
                displayManager?.unregisterDisplayListener(listener)
            } catch (_: Exception) {
            }
        }
        displayListener = null
        displayManager = null
        removePendingSystemSplash()
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var hasCompletedColdProcessSplash: Boolean = false
        private const val SYSTEM_SPLASH_FAILSAFE_MS = 450L
        private const val ACTIVITY_SPLASH_WATCHDOG_MS = 2500L
        private const val STATE_PLAYER_OPEN = "state_player_open"
        private const val STATE_PLAYER_URI = "state_player_uri"
        private const val STATE_PLAYER_TITLE = "state_player_title"
        private const val STATE_PLAYER_POS_MS = "state_player_pos_ms"
    }
}
