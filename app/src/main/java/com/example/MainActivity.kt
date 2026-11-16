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
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.LibrarySubScreen
import com.example.ui.NocturneViewModel
import com.example.ui.library.NocturneLibraryScreen
import com.example.ui.player.NocturnePlayerScreen
import com.example.ui.splash.OnyxPrecisionSplashOverlay
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private val viewModel: NocturneViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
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

        handleIncomingVideoIntent(intent)

        setContent {
            val lifecycleOwner = LocalLifecycleOwner.current
            val globalSettings by viewModel.globalSettings.collectAsState()
            val hasStoragePermission by viewModel.hasStoragePermission.collectAsState()
            val isInitialScanComplete by viewModel.isInitialScanCompleteFlow.collectAsState()
            val activeSubScreen by viewModel.activeSubScreen.collectAsState()
            val isPlayingFromVault by viewModel.isPlayingFromVault.collectAsState()

            var isSplashFinished by rememberSaveable { mutableStateOf(false) }
            var hasSplashDissolveStarted by rememberSaveable { mutableStateOf(false) }
            var isAppInBackground by remember { mutableStateOf(false) }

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

            // Step 2: Background Initialization of YoutubeDL & FFmpeg on Dispatchers.IO
            LaunchedEffect(Unit) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    try {
                        com.yausername.youtubedl_android.YoutubeDL.getInstance().init(applicationContext)
                        com.yausername.ffmpeg.FFmpeg.getInstance().init(applicationContext)
                        // Optional: Update yt-dlp to the latest stable binary
                        com.yausername.youtubedl_android.YoutubeDL.getInstance().updateYoutubeDL(
                            applicationContext,
                            com.yausername.youtubedl_android.YoutubeDL.UpdateChannel.STABLE
                        )
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }

            // Point 5A: Request upfront storage permissions right after the startup animation completes
            LaunchedEffect(isSplashFinished, hasStoragePermission) {
                if (isSplashFinished && hasStoragePermission) {
                    viewModel.checkUpfrontStoragePermissionsOnStartup()
                }
            }

            val homeEntranceTranslationYDp by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (hasSplashDissolveStarted || isSplashFinished) 0f else 16f,
                animationSpec = androidx.compose.animation.core.tween(
                    durationMillis = 280,
                    easing = androidx.compose.animation.core.CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
                ),
                label = "homeEntranceTranslationY"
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
                                            translationY = homeEntranceTranslationYDp * density
                                        }
                                    )
                                } else {
                                    mod
                                }
                            },
                        color = if (!isSplashFinished && !isInitialScanComplete) {
                            Color(0xFF000000)
                        } else {
                            LocalOnyxThemeState.current.backgroundCanvasColor
                        }
                    ) {
                        val isPlayerOpen by viewModel.isPlayerFullScreenOpen.collectAsState()

                        AnimatedContent(
                            targetState = isPlayerOpen,
                            transitionSpec = {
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

                    // Point 2: Single-Frame Startup Animation at Native Launch Icon Scale (200.dp, 1450ms)
                    if (!isSplashFinished) {
                        OnyxPrecisionSplashOverlay(
                            isInitialScanComplete = isInitialScanComplete || viewModel.isInitialScanComplete,
                            hasStoragePermission = hasStoragePermission,
                            onDissolveStarted = { hasSplashDissolveStarted = true },
                            onSplashFinished = {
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
