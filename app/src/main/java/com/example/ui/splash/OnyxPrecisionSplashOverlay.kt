package com.example.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.cos
import kotlin.math.sin

/**
 * Section 1: Seamless Startup Animation from Frame 0 (No Size Jump, No Play-Button Detachment)
 *
 * 1. Match the Exact OS Splash Icon Size & Drawable on Frame 0:
 *    - Renders `@drawable/ic_launcher_foreground` at `160.dp` centered on `#000000`, matching
 *      the Android 12+ system splash icon bounds so the hand-off from the OS cold-start frame
 *      to Compose is 100% invisible on Frame 0.
 * 2. Cohesive "Cinematic Specular Sweep & Breathing Halo" Animation (~650ms):
 *    - Keeps the Onyx sliced-'O' and Play triangle locked together as one cohesive, razor-sharp emblem
 *      (zero horizontal detachment or shifting of the Play triangle).
 *    - Phase 1 (0ms to 420ms):
 *      - Smooth micro-elastic scale breathe from `1.0f` to `1.06f` (`FastOutSlowInEasing`).
 *      - Sweeps a diagonal linear gradient light sheen (`Color.White.copy(alpha = 0.45f)` with
 *        `BlendMode.SrcAtop`) across the monogram at a `30°` angle.
 *      - Expands a subtle concentric radial glow ring behind the squircle (`alpha` `0.35f -> 0.0f`,
 *        `scale` `0.95f -> 1.35f`).
 *    - Phase 2 (420ms to 650ms — Portal Zoom Dissolve into Home):
 *      - Once `isInitialScanComplete == true` (or `!hasStoragePermission`), smoothly scales the
 *        monogram from `1.06f` to `1.22f` while fading `alpha` from `1.0f` to `0.0f` over `220ms`.
 */
@Composable
fun OnyxPrecisionSplashOverlay(
    isInitialScanComplete: Boolean,
    hasStoragePermission: Boolean,
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Phase 1 & Phase 2 Animatables
    val monogramScale = remember { Animatable(1.0f) }
    val sheenProgress = remember { Animatable(-0.4f) }
    val haloScale = remember { Animatable(0.95f) }
    val haloAlpha = remember { Animatable(0.0f) }
    val splashAlpha = remember { Animatable(1.0f) }

    var isReadyToDissolve by remember { mutableStateOf(false) }

    val foregroundVector = ImageVector.vectorResource(id = R.drawable.ic_launcher_foreground)
    val foregroundPainter = rememberVectorPainter(image = foregroundVector)

    LaunchedEffect(isInitialScanComplete, hasStoragePermission) {
        if (isInitialScanComplete || !hasStoragePermission) {
            isReadyToDissolve = true
        }
    }

    LaunchedEffect(Unit) {
        // Phase 1 (0ms to 420ms):
        // - Smooth micro-elastic scale breathe from 1.0f to 1.06f (FastOutSlowInEasing)
        // - Diagonal 30° linear gradient light sheen sweep across the cohesive monogram
        // - Expanding concentric radial glow ring behind the squircle (alpha 0.35f -> 0.0f, scale 0.95f -> 1.35f)
        haloAlpha.snapTo(0.35f)
        coroutineScope {
            launch {
                monogramScale.animateTo(
                    targetValue = 1.06f,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
                )
            }
            launch {
                sheenProgress.animateTo(
                    targetValue = 1.4f,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
                )
            }
            launch {
                haloScale.animateTo(
                    targetValue = 1.35f,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
                )
            }
            launch {
                haloAlpha.animateTo(
                    targetValue = 0.0f,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
                )
            }
        }

        // Hold portal zoom dissolve until scan is complete (or permission not granted), bounded for safety
        if (!isReadyToDissolve) {
            withTimeoutOrNull(1500L) {
                snapshotFlow { isReadyToDissolve }.first { it }
            }
        }

        // Phase 2 (420ms to 650ms — Portal Zoom Dissolve into Home over 220ms):
        // Smoothly scale the cohesive monogram from 1.06f to 1.22f while fading alpha from 1.0f to 0.0f
        coroutineScope {
            launch {
                monogramScale.animateTo(
                    targetValue = 1.22f,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                )
            }
            launch {
                splashAlpha.animateTo(
                    targetValue = 0.0f,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                )
            }
        }

        onSplashFinished()
    }

    if (splashAlpha.value <= 0.005f) return

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = splashAlpha.value
            }
            .background(Color(0xFF000000))
            .testTag("onyx_precision_splash_overlay")
    ) {
        // Subtle concentric radial glow ring behind the squircle (scale 0.95f -> 1.35f, alpha 0.35f -> 0.0f)
        if (haloAlpha.value > 0.005f) {
            Canvas(
                modifier = Modifier
                    .size(160.dp)
                    .graphicsLayer {
                        scaleX = haloScale.value
                        scaleY = haloScale.value
                    }
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = size.minDimension * 0.46f
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color(0xFF94A3B8).copy(alpha = haloAlpha.value * 0.55f),
                        0.62f to Color(0xFFE2E8F0).copy(alpha = haloAlpha.value),
                        1.0f to Color.Transparent,
                        center = center,
                        radius = maxRadius
                    ),
                    radius = maxRadius,
                    center = center
                )
                drawCircle(
                    color = Color.White.copy(alpha = haloAlpha.value * 0.65f),
                    radius = maxRadius * 0.78f,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }

        // Exact 160.dp @drawable/ic_launcher_foreground vector composition matching Android 12+ system splash icon bounds
        Canvas(
            modifier = Modifier
                .size(160.dp)
                .graphicsLayer {
                    scaleX = monogramScale.value
                    scaleY = monogramScale.value
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .testTag("onyx_precision_splash_canvas")
        ) {
            // 1. Render exact @drawable/ic_launcher_foreground cohesive monogram (sliced-'O' + Play triangle locked together)
            with(foregroundPainter) {
                draw(size = Size(size.width, size.height))
            }

            // 2. Sweep diagonal 30° linear gradient light sheen (Color.White.copy(alpha = 0.45f) with BlendMode.SrcAtop)
            val progress = sheenProgress.value
            if (progress > -0.35f && progress < 1.35f) {
                val angleRad = Math.toRadians(30.0)
                val cosA = cos(angleRad).toFloat()
                val sinA = sin(angleRad).toFloat()
                val bandHalfWidth = size.minDimension * 0.16f
                val sweepDistance = size.minDimension * 1.15f
                val centerOffset = (progress - 0.5f) * sweepDistance
                val cx = size.width * 0.5f + centerOffset * cosA
                val cy = size.height * 0.5f + centerOffset * sinA

                val start = Offset(
                    x = cx - bandHalfWidth * cosA,
                    y = cy - bandHalfWidth * sinA
                )
                val end = Offset(
                    x = cx + bandHalfWidth * cosA,
                    y = cy + bandHalfWidth * sinA
                )

                withTransform({}) {
                    drawRect(
                        brush = Brush.linearGradient(
                            0.0f to Color.Transparent,
                            0.35f to Color.White.copy(alpha = 0.18f),
                            0.50f to Color.White.copy(alpha = 0.45f),
                            0.65f to Color.White.copy(alpha = 0.18f),
                            1.0f to Color.Transparent,
                            start = start,
                            end = end
                        ),
                        topLeft = Offset.Zero,
                        size = size,
                        blendMode = BlendMode.SrcAtop
                    )
                }
            }
        }
    }
}
