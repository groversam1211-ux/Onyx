package com.example

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.OpenableColumns
import android.view.WindowManager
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
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.lifecycle.lifecycleScope
import android.graphics.Bitmap
import com.example.data.VideoThumbnailCache
import com.example.diagnostics.OnyxCrashLogger
import com.example.model.ExternalLaunchRequest
import com.example.model.LibrarySubScreen
import com.example.ui.NocturneViewModel
import com.example.ui.library.NocturneLibraryScreen
import com.example.ui.player.NocturnePlayerScreen
import com.example.ui.splash.CapturedSplashIconMetrics
import com.example.ui.splash.OnyxKineticSplashOverlay
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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
    private val _externalLaunchRequest = MutableStateFlow<ExternalLaunchRequest?>(null)
    val externalLaunchRequest: StateFlow<ExternalLaunchRequest?> = _externalLaunchRequest.asStateFlow()
    private var displayManager: DisplayManager? = null
    private var displayListener: DisplayManager.DisplayListener? = null
    private var capturedSplashMetrics by mutableStateOf<CapturedSplashIconMetrics?>(null)
    private var hasSystemSplashHandedOff by mutableStateOf(Build.VERSION.SDK_INT < Build.VERSION_CODES.S)
    private var pendingSystemSplashRemover: (() -> Unit)? = null
    private var externalIntentBypassSplash by mutableStateOf(false)
    @Volatile
    private var suppressNextResumeLibraryScan: Boolean = false
    private var externalIntentResolveJob: Job? = null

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

        if (_deviceRefreshRateHz.value != selection.detectedRefreshRateHz) {
            _deviceRefreshRateHz.value = selection.detectedRefreshRateHz
        }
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

    private fun removePendingSystemSplash() {
        val remover = pendingSystemSplashRemover ?: return
        pendingSystemSplashRemover = null
        try {
            remover()
        } catch (_: Exception) {
        }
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

        // Point 5: Restore active player ONLY when Android preserves savedInstanceState (app stayed in Recents
        // and OS reclaimed the process). Swiping Onyx from Recents clears savedInstanceState (null),
        // guaranteeing a fresh cold-start splash animation straight into Home.
        val restorePlayerOpen = savedInstanceState?.getBoolean(STATE_PLAYER_OPEN, false) == true
        val restorePlayerUri = savedInstanceState?.getString(STATE_PLAYER_URI)
        val restorePlayerTitle = savedInstanceState?.getString(STATE_PLAYER_TITLE).orEmpty()
        val restorePlayerPosMs = savedInstanceState?.getLong(STATE_PLAYER_POS_MS, 0L) ?: 0L
        val shouldRestoreActivePlayer = restorePlayerOpen && !restorePlayerUri.isNullOrBlank()
        val isColdExternalVideoIntent = savedInstanceState == null && isActionableExternalVideoIntent(intent)
        val bypassSplashAnimation = savedInstanceState != null || isColdExternalVideoIntent
        if (isColdExternalVideoIntent) {
            externalIntentBypassSplash = true
            suppressNextResumeLibraryScan = true
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (bypassSplashAnimation) {
                // Returning from Recents after OS process death or config recreation ->
                // remove system splash immediately so Onyx never freezes on a landscape splash logo.
                splashScreen.setOnExitAnimationListener { splashScreenView ->
                    splashScreenView.remove()
                }
                hasSystemSplashHandedOff = true
            } else {
                // Normal fresh cold-start launch: exact untouched 1:1 zero-flash splash handoff
                splashScreen.setOnExitAnimationListener { splashScreenView ->
                    val iconView = splashScreenView.iconView
                    if (iconView != null && iconView.width > 0 && iconView.height > 0) {
                        val loc = IntArray(2)
                        iconView.getLocationInWindow(loc)
                        val iconW = iconView.width
                        val iconH = iconView.height
                        val androidBitmap = try {
                            iconView.drawToBitmap()
                        } catch (_: Exception) {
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
                    pendingSystemSplashRemover = { splashScreenView.remove() }
                    hasSystemSplashHandedOff = true
                }
            }
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )
        super.onCreate(savedInstanceState)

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
                viewModel.restoreActivePlayerFromInstanceState(
                    uriString = restorePlayerUri,
                    title = restorePlayerTitle,
                    positionMs = restorePlayerPosMs
                )
            }
        } else {
            viewModel.setSplashVisible(true)
        }

        if (savedInstanceState == null) {
            handleExternalVideoIntent(intent, isWarmLaunch = false)
        }

        setContent {
            val lifecycleOwner = LocalLifecycleOwner.current
            val globalSettings by viewModel.globalSettings.collectAsState()
            val dynamicCinemaColorArgb by viewModel.dynamicCinemaColorArgb.collectAsState()
            val hasStoragePermission by viewModel.hasStoragePermission.collectAsState()
            val isInitialScanComplete by viewModel.isInitialScanCompleteFlow.collectAsState()
            val activeSubScreen by viewModel.activeSubScreen.collectAsState()
            val isPlayingFromVault by viewModel.isPlayingFromVault.collectAsState()
            val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsState()
            val isPlayerOpen by viewModel.isPlayerFullScreenOpen.collectAsState()
            val playerSessionId by viewModel.playerSessionId.collectAsState()
            val latestExternalRequest by externalLaunchRequest.collectAsState()

            var isSplashFinished by rememberSaveable { mutableStateOf(bypassSplashAnimation) }
            var hasSplashDissolveStarted by rememberSaveable { mutableStateOf(bypassSplashAnimation) }
            var isAppInBackground by remember { mutableStateOf(false) }

            LaunchedEffect(externalIntentBypassSplash, latestExternalRequest?.launchId) {
                if (externalIntentBypassSplash || latestExternalRequest != null) {
                    removePendingSystemSplash()
                    hasSplashDissolveStarted = true
                    isSplashFinished = true
                    viewModel.setSplashVisible(false)
                }
            }

            LaunchedEffect(isSplashFinished) {
                viewModel.setSplashVisible(!isSplashFinished)
            }

            val isVaultContextActive =
                activeSubScreen == LibrarySubScreen.PRIVATE_VAULT || isPlayingFromVault

            // Point 3C: Enable FLAG_SECURE ONLY while inside Vault or playing a Vault video; clear otherwise
            LaunchedEffect(isVaultContextActive) {
                if (isVaultContextActive) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            // Point 6.1: Whenever Vault locks (e.g., 5-second background timer triggers isVaultUnlocked = false)
            // while Vault playback or fullscreen player was active, pause playback and restore system status bar
            LaunchedEffect(isVaultUnlocked, isPlayingFromVault, isPlayerOpen) {
                if (!isVaultUnlocked && (isPlayingFromVault || activeSubScreen == LibrarySubScreen.PRIVATE_VAULT)) {
                    if (isPlayingFromVault) {
                        viewModel.playerEngine.pause()
                    }
                    WindowInsetsControllerCompat(window, window.decorView)
                        .show(WindowInsetsCompat.Type.statusBars())
                }
            }

            // Point 3B: 5-second background timer for Vault & Recents privacy shield
            // Also bump surfaceGeneration on ON_STOP -> ON_START while player is open to guarantee a fresh SurfaceView
            DisposableEffect(lifecycleOwner) {
                var wasStoppedSinceLastStart = false
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_PAUSE -> {
                            if (viewModel.activeSubScreen.value == LibrarySubScreen.PRIVATE_VAULT ||
                                viewModel.isPlayingFromVault.value
                            ) {
                                isAppInBackground = true
                            }
                        }
                        Lifecycle.Event.ON_STOP -> {
                            wasStoppedSinceLastStart = true
                            isAppInBackground = true
                            viewModel.onAppBackgroundedOrStopped()
                        }
                        Lifecycle.Event.ON_START -> {
                            viewModel.onAppForegrounded()
                            isAppInBackground = false
                            if (viewModel.isPlayerFullScreenOpen.value) {
                                if (wasStoppedSinceLastStart) {
                                    viewModel.bumpSurfaceGeneration()
                                }
                                removePendingSystemSplash()
                                isSplashFinished = true
                                hasSplashDissolveStarted = true
                                viewModel.setSplashVisible(false)
                                WindowInsetsControllerCompat(window, window.decorView).apply {
                                    systemBarsBehavior =
                                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                                    hide(WindowInsetsCompat.Type.systemBars())
                                }
                            }
                            wasStoppedSinceLastStart = false
                        }
                        Lifecycle.Event.ON_RESUME -> {
                            isAppInBackground = false
                            if (suppressNextResumeLibraryScan) {
                                suppressNextResumeLibraryScan = false
                            } else if (!viewModel.isPlayerFullScreenOpen.value && !viewModel.isExternalIntentSession.value) {
                                viewModel.recheckStoragePermission()
                            }
                            if (viewModel.isPlayerFullScreenOpen.value) {
                                removePendingSystemSplash()
                                isSplashFinished = true
                                hasSplashDissolveStarted = true
                                viewModel.setSplashVisible(false)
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
                if (isSplashFinished && hasStoragePermission && !viewModel.isExternalIntentSession.value) {
                    viewModel.checkUpfrontStoragePermissionsOnStartup()
                }
            }

            // Exit Dissolve (1550ms – 1850ms): Home screen scales cleanly into place (0.98f -> 1.0f)
            val homeEntranceScale by animateFloatAsState(
                targetValue = if (hasSplashDissolveStarted || isSplashFinished) 1.0f else 0.98f,
                animationSpec = tween(
                    durationMillis = 300,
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
                                if (!targetState || viewModel.isExternalIntentSession.value) {
                                    // 0ms instant Frame-0 transition back to Library or into external ACTION_VIEW playback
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
                                key(playerSessionId) {
                                    NocturnePlayerScreen(
                                        viewModel = viewModel,
                                        onBackToLibrary = {
                                            if (viewModel.isExternalIntentSession.value) {
                                                val wasWarm = viewModel.wasWarmExternalLaunch.value
                                                viewModel.closeExternalIntentSession()
                                                if (wasWarm) {
                                                    moveTaskToBack(true)
                                                } else {
                                                    finish()
                                                }
                                            } else {
                                                viewModel.closeFullScreenPlayer()
                                            }
                                        }
                                    )
                                }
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

                    // Zero-Flash 1:1 Handoff 1850ms Startup Animation with Perimeter-Hugging Squircle Ring & Play Tap
                    if (!isSplashFinished) {
                        OnyxKineticSplashOverlay(
                            capturedMetrics = capturedSplashMetrics,
                            isReadyToAnimate = hasSystemSplashHandedOff,
                            onReadyToRemoveSystemSplash = { removePendingSystemSplash() },
                            onDissolveStarted = {
                                hasSplashDissolveStarted = true
                            },
                            onSplashFinished = {
                                hasSplashDissolveStarted = true
                                isSplashFinished = true
                                viewModel.onSplashAnimationFinished()
                            }
                        )
                    }
                }
            }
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            viewModel.isPlayerFullScreenOpen.value &&
            !viewModel.isPlayingFromVault.value &&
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

    override fun onResume() {
        super.onResume()
        applyAdaptivePeakRefreshRate()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            VideoThumbnailCache.trimHalf()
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
        removePendingSystemSplash()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleExternalVideoIntent(intent, isWarmLaunch = true)
    }

    private fun handleExternalVideoIntent(intent: Intent?, isWarmLaunch: Boolean) {
        if (!isActionableExternalVideoIntent(intent)) return
        val uri = intent?.data ?: return
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme == "http" || scheme == "https" || scheme == "rtsp") {
            viewModel.handlePickedVideoUri(uri)
            return
        }
        externalIntentBypassSplash = true
        suppressNextResumeLibraryScan = true
        val nextSessionId = viewModel.markExternalLaunchStarting(isWarmLaunch = isWarmLaunch)
        removePendingSystemSplash()
        viewModel.setSplashVisible(false)

        externalIntentResolveJob?.cancel()
        val appCtx = applicationContext
        externalIntentResolveJob = lifecycleScope.launch {
            val (resolvedName, sizeBytes) = withContext(Dispatchers.IO) {
                withTimeoutOrNull(400L) {
                    resolveExternalIntentMeta(appCtx, uri)
                } ?: run {
                    val seg = runCatching {
                        uri.lastPathSegment?.substringAfterLast('/')?.let { Uri.decode(it).substringAfterLast('/') }
                    }.getOrNull()?.takeIf { it.isNotBlank() } ?: "External Video"
                    seg to -1L
                }
            }
            val request = ExternalLaunchRequest(
                launchId = System.nanoTime(),
                uri = uri,
                title = resolvedName,
                sizeBytes = sizeBytes,
                sessionId = nextSessionId,
                isWarmLaunch = isWarmLaunch
            )
            _externalLaunchRequest.value = request
            viewModel.openExternalVideoIntent(request, deferPrepareUntilStarted = true)
        }
    }

    companion object {
        private const val STATE_PLAYER_OPEN = "state_player_open"
        private const val STATE_PLAYER_URI = "state_player_uri"
        private const val STATE_PLAYER_TITLE = "state_player_title"
        private const val STATE_PLAYER_POS_MS = "state_player_pos_ms"
    }
}
