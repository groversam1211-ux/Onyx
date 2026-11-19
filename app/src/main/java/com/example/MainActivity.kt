package com.example

import android.content.Intent
import android.os.Build
import android.os.Bundle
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.drawToBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.LibrarySubScreen
import com.example.ui.NocturneViewModel
import com.example.ui.library.NocturneLibraryScreen
import com.example.ui.player.NocturnePlayerScreen
import com.example.ui.splash.OnyxKineticSplashOverlay
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private val viewModel: NocturneViewModel by viewModels()
    private var capturedSplashIconBitmap by mutableStateOf<ImageBitmap?>(null)
    private var exactSplashIconWidthPx by mutableIntStateOf(0)
    private var exactSplashIconHeightPx by mutableIntStateOf(0)
    private var systemSplashCenterXOffsetPx by mutableFloatStateOf(0f)
    private var systemSplashCenterYOffsetPx by mutableFloatStateOf(0f)
    private var hasSystemSplashHandedOff by mutableStateOf(Build.VERSION.SDK_INT < Build.VERSION_CODES.S)

    override fun onCreate(savedInstanceState: Bundle?) {
        window.setBackgroundDrawableResource(android.R.color.black)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splashScreenView ->
                val iconView = splashScreenView.iconView
                val capturedIconBitmap: ImageBitmap? = iconView?.let { view ->
                    if (view.width > 0 && view.height > 0) {
                        try {
                            view.drawToBitmap().asImageBitmap()
                        } catch (_: Exception) {
                            null
                        }
                    } else null
                }
                val exactIconWidthPx = iconView?.width ?: 0
                val exactIconHeightPx = iconView?.height ?: 0
                capturedSplashIconBitmap = capturedIconBitmap
                exactSplashIconWidthPx = exactIconWidthPx
                exactSplashIconHeightPx = exactIconHeightPx

                if (iconView != null && exactIconWidthPx > 0 && splashScreenView.width > 0 && splashScreenView.height > 0) {
                    val iconCenterX = iconView.x + exactIconWidthPx / 2f
                    val iconCenterY = iconView.y + exactIconHeightPx / 2f
                    val rootCenterX = splashScreenView.width / 2f
                    val rootCenterY = splashScreenView.height / 2f
                    systemSplashCenterXOffsetPx = iconCenterX - rootCenterX
                    systemSplashCenterYOffsetPx = iconCenterY - rootCenterY
                }
                hasSystemSplashHandedOff = true
                splashScreenView.postOnAnimation {
                    splashScreenView.remove()
                }
            }
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )
        super.onCreate(savedInstanceState)

        // Point 2.1: Lock the window to the device's highest refresh-rate display mode (144Hz / 120Hz)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            @Suppress("DEPRECATION")
            val activeDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else windowManager.defaultDisplay
            val maxMode = activeDisplay?.supportedModes?.maxByOrNull { it.refreshRate }
            if (maxMode != null) {
                window.attributes = window.attributes.apply {
                    preferredDisplayModeId = maxMode.modeId
                    preferredRefreshRate = maxMode.refreshRate
                }
            }
        }

        if (savedInstanceState == null) {
            viewModel.setSplashVisible(true)
        }

        handleIncomingVideoIntent(intent)

        setContent {
            val lifecycleOwner = LocalLifecycleOwner.current
            val globalSettings by viewModel.globalSettings.collectAsState()
            val hasStoragePermission by viewModel.hasStoragePermission.collectAsState()
            val isInitialScanComplete by viewModel.isInitialScanCompleteFlow.collectAsState()
            val activeSubScreen by viewModel.activeSubScreen.collectAsState()
            val isPlayingFromVault by viewModel.isPlayingFromVault.collectAsState()
            val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsState()
            val isPlayerOpen by viewModel.isPlayerFullScreenOpen.collectAsState()

            var isSplashFinished by rememberSaveable { mutableStateOf(false) }
            var hasSplashDissolveStarted by rememberSaveable { mutableStateOf(false) }
            var isAppInBackground by remember { mutableStateOf(false) }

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
            DisposableEffect(lifecycleOwner) {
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
                            isAppInBackground = true
                            viewModel.onAppBackgroundedOrStopped()
                        }
                        Lifecycle.Event.ON_START -> {
                            viewModel.onAppForegrounded()
                            isAppInBackground = false
                        }
                        Lifecycle.Event.ON_RESUME -> {
                            isAppInBackground = false
                            viewModel.recheckStoragePermission()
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

            // Phase 3 (1550ms – 1900ms): Home screen scales cleanly into place (0.98f -> 1.0f)
            val homeEntranceScale by animateFloatAsState(
                targetValue = if (hasSplashDissolveStarted || isSplashFinished) 1.0f else 0.98f,
                animationSpec = tween(
                    durationMillis = 350,
                    easing = FastOutSlowInEasing
                ),
                label = "homeEntranceScale"
            )

            MyApplicationTheme(
                accentOption = globalSettings.accentTheme,
                globalSettings = globalSettings
            ) {
                // Root container background is pure #000000 from the very first composition frame
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF000000))
                ) {
                    Surface(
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
                            },
                        color = LocalOnyxThemeState.current.backgroundCanvasColor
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
                                    onBackToLibrary = { viewModel.closeFullScreenPlayer() }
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

                    // Point 2: Seamless 1:1 Handoff 1900ms Startup Animation with Orbital Rings + Play Tap Effect
                    if (!isSplashFinished) {
                        OnyxKineticSplashOverlay(
                            capturedIconBitmap = capturedSplashIconBitmap,
                            exactIconWidthPx = exactSplashIconWidthPx,
                            exactIconHeightPx = exactSplashIconHeightPx,
                            systemSplashIconSizePx = exactSplashIconWidthPx,
                            systemSplashCenterXOffsetPx = systemSplashCenterXOffsetPx,
                            systemSplashCenterYOffsetPx = systemSplashCenterYOffsetPx,
                            isReadyToAnimate = hasSystemSplashHandedOff,
                            onDissolveStarted = {
                                viewModel.onSplashAnimationFinished()
                                hasSplashDissolveStarted = true
                            },
                            onSplashFinished = {
                                viewModel.onSplashAnimationFinished()
                                hasSplashDissolveStarted = true
                                isSplashFinished = true
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingVideoIntent(intent)
    }

    private fun handleIncomingVideoIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val uri = intent.data ?: return
            viewModel.handlePickedVideoUri(uri)
        }
    }
}
