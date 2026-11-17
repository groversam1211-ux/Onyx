package com.example.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Point 4: Fix Startup Animation (Zero 1.25s Black Screen + True 144Hz Kinetic Animation).
 *
 * - Renders `@drawable/ic_launcher_foreground` at the exact pixel size and center coordinates
 *   captured from `splashScreenView.iconView` on `#000000` black.
 * - Animates on GPU (`graphicsLayer`) over `1050ms`:
 *   1. `0ms – 350ms` (Optical Ignition): A monochrome platinum shockwave ring expands outward
 *      (`scale 0.85f -> 1.45f`, `alpha 0.55f -> 0f`) while a diagonal specular light glint sweeps across the emblem.
 *   2. `350ms – 700ms` (Kinetic Detent & Rim Sweep): The emblem performs a crisp tactile spring pulse
 *      (`scale 1.0f -> 1.06f -> 0.98f -> 1.0f`) while a 360-degree silver rim-light arc traces the squircle border.
 *   3. `700ms – 1050ms` (Portal Dissolve): The emblem smoothly scales forward (`1.0f -> 1.14f`)
 *      and dissolves (`alpha 1f -> 0f`) directly into the Home screen.
 */
@Composable
fun OnyxKineticSplashOverlay(
    systemSplashIconSizePx: Int = 0,
    systemSplashCenterXOffsetPx: Float = 0f,
    systemSplashCenterYOffsetPx: Float = 0f,
    isInitialScanComplete: Boolean = true,
    hasStoragePermission: Boolean = true,
    onDissolveStarted: () -> Unit = {},
    onSplashFinished: () -> Unit = {},
    onFinished: () -> Unit = onSplashFinished,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val iconSizeDp = if (systemSplashIconSizePx > 0) {
        with(density) { systemSplashIconSizePx.toDp() }
    } else {
        192.dp
    }

    // Stage 1 (0ms – 350ms): Optical Ignition (Shockwave ring 0.85f -> 1.45f, alpha 0.55f -> 0f + diagonal glint)
    val ignitionProgress = remember { Animatable(0f) }

    // Stage 2 (350ms – 700ms): Kinetic Detent spring pulse (1.0f -> 1.06f -> 0.98f -> 1.0f) + 360° silver rim-light arc
    val emblemScale = remember { Animatable(1.0f) }
    val rimSweepProgress = remember { Animatable(0f) }

    // Stage 3 (700ms – 1050ms): Portal Dissolve (scale 1.0f -> 1.14f, alpha 1.0f -> 0.0f)
    val overlayAlpha = remember { Animatable(1.0f) }

    LaunchedEffect(Unit) {
        // Stage 1: 0ms – 350ms (Optical Ignition)
        ignitionProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing)
        )

        // Stage 2: 350ms – 700ms (Kinetic Detent & Rim Sweep)
        coroutineScope {
            launch {
                rimSweepProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing)
                )
            }
            launch {
                emblemScale.animateTo(
                    targetValue = 1.06f,
                    animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing)
                )
                emblemScale.animateTo(
                    targetValue = 0.98f,
                    animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing)
                )
                emblemScale.animateTo(
                    targetValue = 1.0f,
                    animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing)
                )
            }
        }

        // Stage 3: 700ms – 1050ms (Portal Dissolve)
        onDissolveStarted()
        coroutineScope {
            launch {
                emblemScale.animateTo(
                    targetValue = 1.14f,
                    animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing)
                )
            }
            launch {
                overlayAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 350, easing = LinearEasing)
                )
            }
        }
        onFinished()
    }

    val shockwaveScale = 0.85f + (0.60f * ignitionProgress.value)
    val shockwaveAlpha = if (ignitionProgress.value in 0.001f..0.999f) {
        0.55f * (1f - ignitionProgress.value)
    } else {
        0f
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = overlayAlpha.value
            }
            .background(Color(0xFF000000))
            .pointerInput(Unit) {
                detectTapGestures { /* Absorb touches during startup kinetic animation */ }
            }
            .testTag("onyx_precision_splash_overlay")
    ) {
        // Monochrome platinum shockwave ring (0ms – 350ms: scale 0.85f -> 1.45f, alpha 0.55f -> 0f)
        if (shockwaveAlpha > 0.005f) {
            Canvas(
                modifier = Modifier
                    .size(iconSizeDp)
                    .graphicsLayer {
                        translationX = systemSplashCenterXOffsetPx
                        translationY = systemSplashCenterYOffsetPx
                        scaleX = shockwaveScale
                        scaleY = shockwaveScale
                        alpha = shockwaveAlpha
                    }
            ) {
                val u = size.minDimension / 108f
                val badgeLeft = 20f * u
                val badgeTop = 20f * u
                val badgeSize = 68f * u
                val badgeCorner = 16f * u
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White,
                            Color(0xFFD8DCE6),
                            Color(0xFF8E94A4)
                        )
                    ),
                    topLeft = Offset(badgeLeft, badgeTop),
                    size = Size(badgeSize, badgeSize),
                    cornerRadius = CornerRadius(badgeCorner, badgeCorner),
                    style = Stroke(width = 1.8f * u, cap = StrokeCap.Round)
                )
            }
        }

        // Main Emblem Container positioned at exact splashScreenView.iconView center & size
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(iconSizeDp)
                .graphicsLayer {
                    translationX = systemSplashCenterXOffsetPx
                    translationY = systemSplashCenterYOffsetPx
                    scaleX = emblemScale.value
                    scaleY = emblemScale.value
                }
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )

            Canvas(modifier = Modifier.fillMaxSize()) {
                val u = size.minDimension / 108f
                val badgeLeft = 20f * u
                val badgeTop = 20f * u
                val badgeSize = 68f * u
                val badgeCorner = 16f * u
                val center = Offset(54f * u, 54f * u)

                val squirclePath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            rect = Rect(
                                offset = Offset(badgeLeft, badgeTop),
                                size = Size(badgeSize, badgeSize)
                            ),
                            cornerRadius = CornerRadius(badgeCorner, badgeCorner)
                        )
                    )
                }

                // Stage 1 (0ms – 350ms): Diagonal specular light glint sweeping across the emblem
                val glintProg = ignitionProgress.value
                if (glintProg in 0.02f..0.98f) {
                    val sheenCenter = (16f + glintProg * 76f) * u
                    val bandHalf = 14f * u
                    val sheenIntensity = sin(glintProg * PI).toFloat().coerceIn(0f, 1f)

                    clipPath(squirclePath) {
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.25f * sheenIntensity),
                                    Color.White.copy(alpha = 0.48f * sheenIntensity),
                                    Color.White.copy(alpha = 0.25f * sheenIntensity),
                                    Color.Transparent
                                ),
                                start = Offset(sheenCenter - bandHalf, sheenCenter - bandHalf),
                                end = Offset(sheenCenter + bandHalf, sheenCenter + bandHalf)
                            ),
                            topLeft = Offset(badgeLeft, badgeTop),
                            size = Size(badgeSize, badgeSize)
                        )
                    }
                }

                // Stage 2 (350ms – 700ms): 360-degree silver rim-light arc tracing the squircle border
                val rimProg = rimSweepProgress.value
                if (rimProg in 0.01f..0.99f) {
                    val angleRad = (-PI / 2.0) + (rimProg * 2.0 * PI)
                    val orbitR = 36f * u
                    val headX = center.x + (orbitR * cos(angleRad)).toFloat()
                    val headY = center.y + (orbitR * sin(angleRad)).toFloat()
                    val tailX = center.x - (orbitR * cos(angleRad)).toFloat()
                    val tailY = center.y - (orbitR * sin(angleRad)).toFloat()
                    val rimAlpha = sin(rimProg * PI).toFloat().coerceIn(0f, 1f)

                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.92f * rimAlpha),
                                Color(0xFFD4D8E2).copy(alpha = 0.42f * rimAlpha),
                                Color.Transparent
                            ),
                            start = Offset(headX, headY),
                            end = Offset(tailX, tailY)
                        ),
                        topLeft = Offset(badgeLeft + 0.6f * u, badgeTop + 0.6f * u),
                        size = Size(badgeSize - 1.2f * u, badgeSize - 1.2f * u),
                        cornerRadius = CornerRadius(15.4f * u, 15.4f * u),
                        style = Stroke(
                            width = 1.8f * u,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun OnyxPrecisionSplashOverlay(
    systemSplashIconSizePx: Int = 0,
    systemSplashCenterXOffsetPx: Float = 0f,
    systemSplashCenterYOffsetPx: Float = 0f,
    isInitialScanComplete: Boolean = true,
    hasStoragePermission: Boolean = true,
    onDissolveStarted: () -> Unit = {},
    onSplashFinished: () -> Unit = {},
    onFinished: () -> Unit = onSplashFinished,
    modifier: Modifier = Modifier
) {
    OnyxKineticSplashOverlay(
        systemSplashIconSizePx = systemSplashIconSizePx,
        systemSplashCenterXOffsetPx = systemSplashCenterXOffsetPx,
        systemSplashCenterYOffsetPx = systemSplashCenterYOffsetPx,
        isInitialScanComplete = isInitialScanComplete,
        hasStoragePermission = hasStoragePermission,
        onDissolveStarted = onDissolveStarted,
        onSplashFinished = onSplashFinished,
        onFinished = onFinished,
        modifier = modifier
    )
}
