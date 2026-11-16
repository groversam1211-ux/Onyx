package com.example

import android.content.Intent
import android.os.Bundle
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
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
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )
        super.onCreate(savedInstanceState)

        handleIncomingVideoIntent(intent)

        setContent {
            val globalSettings by viewModel.globalSettings.collectAsState()
            val hasStoragePermission by viewModel.hasStoragePermission.collectAsState()
            val isInitialScanComplete by viewModel.isInitialScanCompleteFlow.collectAsState()
            var isSplashFinished by rememberSaveable { mutableStateOf(false) }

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
                        modifier = Modifier.fillMaxSize(),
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

                    // 144Hz "Precision Slice & Lock" Startup Animation Overlay
                    if (!isSplashFinished) {
                        OnyxPrecisionSplashOverlay(
                            isInitialScanComplete = isInitialScanComplete || viewModel.isInitialScanComplete,
                            hasStoragePermission = hasStoragePermission,
                            onSplashFinished = { isSplashFinished = true }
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
