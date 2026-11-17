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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Point 2: Exact 1:1 Launcher Icon Startup Animation Without Redrawing a Smaller Canvas Copy.
 *
 * - Renders the EXACT SAME launcher icon drawable resource (`painterResource(id = R.drawable.ic_launcher_foreground)`)
 *   at the exact measured OS splash icon size (`systemSplashIconSizePx.toDp()`, or `192.dp` when transparent OS splash is active)
 *   so there is zero size jump or shape discrepancy between Frame 1 and Frame 2.
 * - Keeps the background behind the icon at 100% opaque `#000000` black during the icon animation (`0ms` to `950ms`).
 * - Animates:
 *   1. A smooth 360-degree specular platinum rim-light sweep + diagonal light sheen directly across the exact icon bounds
 *      (`0ms` to `950ms`) with a subtle `1.0f -> 1.04f -> 1.0f` breathing pulse.
 *   2. A clean, fast `250ms` fade-out (`950ms` to `1200ms`) into the Home screen once `isInitialScanComplete == true`.
 */
@Composable
fun OnyxPrecisionSplashOverlay(
    systemSplashIconSizePx: Int = 0,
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

    // 0ms to 950ms: 360° specular platinum rim-light sweep + diagonal light sheen
    val sweepProgress = remember { Animatable(0f) }
    // 0ms to 950ms: Subtle 1.0f -> 1.04f -> 1.0f breathing pulse
    val breathingScale = remember { Animatable(1.0f) }
    // 950ms to 1200ms: Clean, fast 250ms fade-out into Home once isInitialScanComplete
    val splashAlpha = remember { Animatable(1.0f) }

    LaunchedEffect(Unit) {
        coroutineScope {
            launch {
                sweepProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing)
                )
            }
            launch {
                breathingScale.animateTo(
                    targetValue = 1.04f,
                    animationSpec = tween(durationMillis = 475, easing = FastOutSlowInEasing)
                )
                breathingScale.animateTo(
                    targetValue = 1.0f,
                    animationSpec = tween(durationMillis = 475, easing = FastOutSlowInEasing)
                )
            }
        }

        // Wait briefly if initial scan is still completing (bounded so startup never hangs)
        var waitedMs = 0L
        while (!isInitialScanComplete && hasStoragePermission && waitedMs < 350L) {
            delay(16L)
            waitedMs += 16L
        }

        onDissolveStarted()
        splashAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 250, easing = LinearEasing)
        )
        onFinished()
    }

    // 100% opaque #000000 black background during the entire 0..950ms icon animation;
    // only dissolves during the final 250ms fade-out (950..1200ms).
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = splashAlpha.value
            }
            .background(Color(0xFF000000))
            .pointerInput(Unit) {
                detectTapGestures { /* Absorb touches during startup overlay */ }
            }
            .testTag("onyx_precision_splash_overlay")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(iconSizeDp)
                .graphicsLayer {
                    scaleX = breathingScale.value
                    scaleY = breathingScale.value
                }
        ) {
            // Exact 1:1 Launcher Icon Drawable (@drawable/ic_launcher_foreground)
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )

            // 360° Specular Platinum Rim-Light Sweep + Diagonal Light Sheen across exact icon bounds
            Canvas(modifier = Modifier.fillMaxSize()) {
                val u = size.minDimension / 108f
                val progress = sweepProgress.value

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

                // 1. 360-degree orbiting platinum specular rim-light sweep on the squircle border
                if (progress > 0f && progress < 1f) {
                    val angleRad = (-PI / 2.0) + (progress * 2.0 * PI)
                    val orbitR = 36f * u
                    val headX = center.x + (orbitR * cos(angleRad)).toFloat()
                    val headY = center.y + (orbitR * sin(angleRad)).toFloat()
                    val tailX = center.x - (orbitR * cos(angleRad)).toFloat()
                    val tailY = center.y - (orbitR * sin(angleRad)).toFloat()
                    val rimAlpha = sin(progress * PI).toFloat().coerceIn(0f, 1f)

                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.85f * rimAlpha),
                                Color(0xFFD4D8E2).copy(alpha = 0.35f * rimAlpha),
                                Color.Transparent
                            ),
                            start = Offset(headX, headY),
                            end = Offset(tailX, tailY)
                        ),
                        topLeft = Offset(badgeLeft + 0.6f * u, badgeTop + 0.6f * u),
                        size = Size(badgeSize - 1.2f * u, badgeSize - 1.2f * u),
                        cornerRadius = CornerRadius(15.4f * u, 15.4f * u),
                        style = Stroke(
                            width = 1.6f * u,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                // 2. Diagonal specular light sheen sweeping across the exact squircle & monogram bounds
                if (progress in 0.12f..0.96f) {
                    val normalizedSheen = ((progress - 0.12f) / 0.84f).coerceIn(0f, 1f)
                    val sheenCenter = (16f + normalizedSheen * 76f) * u
                    val bandHalf = 13f * u
                    val sheenIntensity = sin(normalizedSheen * PI).toFloat().coerceIn(0f, 1f)

                    clipPath(squirclePath) {
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.22f * sheenIntensity),
                                    Color.White.copy(alpha = 0.42f * sheenIntensity),
                                    Color.White.copy(alpha = 0.22f * sheenIntensity),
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
            }
        }
    }
}
