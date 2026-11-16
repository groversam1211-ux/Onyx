package com.example.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val PrecisionOutBackEasing = CubicBezierEasing(0.18f, 0.89f, 0.32f, 1.08f)

/**
 * Point 2: Single-Frame Startup Animation at Native Launch Icon Scale (200.dp, 1450ms):
 * - Renders the Onyx squircle + sliced-'O' & Play monogram at 200.dp x 200.dp centered on #000000
 *   so its size matches the exact native Android launch icon footprint with zero shrink or zoom-out jump.
 * - Stage 1 (0ms to 650ms — Precision Facet Separation & Specular Border Sweep):
 *   The 200.dp outer squircle remains rock-steady at scale 1.0f while the 3 interlocking white geometric
 *   segments separate outward by 5.dp along their 30° diagonal cut axes, and the platinum specular light
 *   beam orbits 360° around the squircle's metallic border.
 * - Stage 2 (650ms to 1100ms — Magnetic Lock & Bevel Sheen):
 *   The 3 geometric facets glide smoothly back together and lock into place with a crisp diagonal white
 *   light sheen sweeping across the Play prism.
 * - Stage 3 (1100ms to 1450ms — Dissolve Into Home):
 *   Smoothly fades out the splash overlay (alpha 1f -> 0f) directly into the populated Home folders.
 */
@Composable
fun OnyxPrecisionSplashOverlay(
    isInitialScanComplete: Boolean = true,
    hasStoragePermission: Boolean = true,
    onDissolveStarted: () -> Unit = {},
    onSplashFinished: () -> Unit = {},
    onFinished: () -> Unit = onSplashFinished,
    modifier: Modifier = Modifier
) {
    // Stage 1 & 2: Facet separation progress (0f -> 1f outward by 5.dp in 0..650ms, then 1f -> 0f lock in 650..1100ms)
    val facetSpreadProgress = remember { Animatable(0f) }

    // Stage 1: 360° orbiting platinum specular light beam around the squircle's metallic border (0ms to 650ms)
    val rimSweepProgress = remember { Animatable(0f) }

    // Stage 2: Diagonal white light sheen sweeping across the Play prism & facets (650ms to 1100ms)
    val sheenProgress = remember { Animatable(0f) }

    // Subtle internal inner-core pulse at magnetic lock (650ms to 1100ms)
    val lockGlowAlpha = remember { Animatable(0f) }

    // Stage 3: Smoothly fade out the splash overlay (alpha 1f -> 0f) from 1100ms to 1450ms
    val splashAlpha = remember { Animatable(1.0f) }

    LaunchedEffect(Unit) {
        coroutineScope {
            // Stage 1 (0ms -> 650ms): 3 interlocking white geometric segments separate outward by 5.dp
            // while the platinum specular light beam orbits 360° around the squircle's metallic border.
            launch {
                facetSpreadProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
                )
                // Stage 2 (650ms -> 1100ms): 3 geometric facets glide smoothly back together and lock into place
                facetSpreadProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 450, easing = PrecisionOutBackEasing)
                )
            }

            launch {
                rimSweepProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 650, easing = LinearEasing)
                )
            }

            // Stage 2 (650ms -> 1100ms): Magnetic Lock & Diagonal White Light Sheen across Play prism
            launch {
                delay(650L)
                launch {
                    lockGlowAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 200, easing = LinearOutSlowInEasing)
                    )
                    lockGlowAlpha.animateTo(
                        targetValue = 0.25f,
                        animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing)
                    )
                }
                sheenProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing)
                )
            }

            // Stage 3 (1100ms -> 1450ms): Smoothly fade out the splash overlay (alpha 1f -> 0f)
            launch {
                delay(1100L)
                onDissolveStarted()
                splashAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing)
                )
            }
        }
        onFinished()
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = splashAlpha.value
            }
            .background(Color(0xFF000000))
            .pointerInput(Unit) {
                // Consume all touch events while splash gate is active
                detectTapGestures { }
            }
            .testTag("onyx_precision_splash_overlay")
    ) {
        // Native Launch Icon Scale: 200.dp x 200.dp rock-steady at scale 1.0f on #000000
        Canvas(
            modifier = Modifier.size(200.dp)
        ) {
            val scale = size.width / 108f
            val spreadDpInPx = 5.dp.toPx() * facetSpreadProgress.value
            // Convert pixel spread into the 108x108 coordinate space
            val spreadUnits = if (scale > 0f) spreadDpInPx / scale else 0f

            // 30° diagonal cut axes for the 3 interlocking geometric segments:
            // 1. Left 'C' Crescent moves outward-left along 180°
            val leftOffsetX = -spreadUnits
            val leftOffsetY = 0f

            // 2. Top-Right Diagonal Blade moves outward along -30° (up-right perpendicular to upper diagonal cut)
            val bladeAngleRad = (-30.0 * PI / 180.0).toFloat()
            val topRightOffsetX = cos(bladeAngleRad) * spreadUnits
            val topRightOffsetY = sin(bladeAngleRad) * spreadUnits

            // 3. Center-Right Play Prism moves outward along +20° (right-down along its prism axis)
            val prismAngleRad = (20.0 * PI / 180.0).toFloat()
            val playOffsetX = cos(prismAngleRad) * spreadUnits
            val playOffsetY = sin(prismAngleRad) * spreadUnits

            withTransform({
                scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
            }) {
                // ============================================================
                // 1. OUTER MATTE GRAPHITE-OBSIDIAN SQUIRCLE (Steady 1.0f Scale)
                // ============================================================
                val squircleRect = Rect(left = 10f, top = 10f, right = 98f, bottom = 98f)
                val squircleCorner = CornerRadius(22f, 22f)
                val squirclePath = Path().apply {
                    addRoundRect(RoundRect(rect = squircleRect, cornerRadius = squircleCorner))
                }

                // Cast shadow beneath squircle
                drawRoundRect(
                    color = Color(0xCC000000),
                    topLeft = Offset(10f, 12.5f),
                    size = Size(88f, 88f),
                    cornerRadius = squircleCorner
                )

                // Squircle body fill: vertical linear gradient (#1F2229 top-left to #0E1014 bottom-right)
                drawPath(
                    path = squirclePath,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF1F2229),
                            Color(0xFF15181F),
                            Color(0xFF0E1014)
                        ),
                        start = Offset(10f, 10f),
                        end = Offset(98f, 98f)
                    )
                )

                // Subtle static base metallic rim border
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0x66FFFFFF),
                            Color(0x249AA0AC),
                            Color(0x4DFFFFFF)
                        ),
                        start = Offset(10f, 10f),
                        end = Offset(98f, 98f)
                    ),
                    topLeft = Offset(10f, 10f),
                    size = Size(88f, 88f),
                    cornerRadius = squircleCorner,
                    style = Stroke(width = 1.0f)
                )

                // Stage 1 (0ms -> 650ms): 360° Orbiting Platinum Specular Light Beam around the squircle border
                val angleRad = (rimSweepProgress.value * 2.0 * PI).toFloat()
                val beamCenter = Offset(
                    x = 54f + cos(angleRad) * 44f,
                    y = 54f + sin(angleRad) * 44f
                )
                val oppositeCenter = Offset(
                    x = 54f - cos(angleRad) * 44f,
                    y = 54f - sin(angleRad) * 44f
                )
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFFE5E9F2).copy(alpha = 0.92f),
                            Color.White,
                            Color(0xFF8E96A8).copy(alpha = 0.45f),
                            Color.Transparent
                        ),
                        start = oppositeCenter,
                        end = beamCenter
                    ),
                    topLeft = Offset(10f, 10f),
                    size = Size(88f, 88f),
                    cornerRadius = squircleCorner,
                    style = Stroke(width = 1.45f, cap = StrokeCap.Round)
                )

                // ============================================================
                // 2. INNER ABYSSAL CAVITY & 30° DIAGONAL BEVEL DEPTH PLANES
                // ============================================================
                val innerVoidPath = Path().apply {
                    addOval(Rect(left = 34f, top = 31f, right = 68f, bottom = 77f))
                }
                drawPath(
                    path = innerVoidPath,
                    color = Color(0xFF07080A)
                )

                // Subtle magnetic lock core pulse when facets snap into place
                if (lockGlowAlpha.value > 0.01f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.22f * lockGlowAlpha.value),
                                Color.Transparent
                            ),
                            center = Offset(54f, 54f),
                            radius = 30f
                        ),
                        radius = 30f,
                        center = Offset(54f, 54f)
                    )
                }

                // Upper-middle recessed slate bevel inside diagonal cut
                val upperBevelPath = Path().apply {
                    moveTo(41.5f + leftOffsetX * 0.5f, 22.8f)
                    lineTo(48.8f + leftOffsetX * 0.5f, 35.5f)
                    lineTo(54.2f, 38.6f)
                    lineTo(46.2f, 24.5f)
                    close()
                }
                drawPath(
                    path = upperBevelPath,
                    color = Color(0xFF5A5E66)
                )

                // Lower-right recessed slate bevel under play triangle
                val lowerBevelPath = Path().apply {
                    moveTo(60.0f, 74.2f)
                    lineTo(79.6f, 62.9f)
                    lineTo(78.2f, 70.0f)
                    lineTo(47.2f, 84.8f)
                    close()
                }
                drawPath(
                    path = lowerBevelPath,
                    color = Color(0xFF4E525A)
                )

                val whiteFacetBrush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF),
                        Color(0xFFF3F5F8),
                        Color(0xFFDCE0E6)
                    ),
                    start = Offset(22f, 20f),
                    end = Offset(86f, 88f)
                )

                // ============================================================
                // 3. SEGMENT 1: LEFT BOLD 'C' CRESCENT ARC
                // ============================================================
                withTransform({
                    translate(left = leftOffsetX, top = leftOffsetY)
                }) {
                    val leftCrescentShadow = Path().apply {
                        moveTo(41.5f, 24.3f)
                        cubicTo(27.5f, 28.7f, 22.0f, 41.3f, 22.0f, 55.5f)
                        cubicTo(22.0f, 71.3f, 30.8f, 83.7f, 44.5f, 86.7f)
                        lineTo(51.8f, 75.3f)
                        cubicTo(40.2f, 73.3f, 35.5f, 65.0f, 35.5f, 55.5f)
                        cubicTo(35.5f, 45.3f, 40.5f, 38.0f, 48.8f, 37.0f)
                        close()
                    }
                    drawPath(path = leftCrescentShadow, color = Color(0x88000000))

                    val leftCrescentPath = Path().apply {
                        moveTo(41.5f, 22.8f)
                        cubicTo(27.5f, 27.2f, 22.0f, 39.8f, 22.0f, 54.0f)
                        cubicTo(22.0f, 69.8f, 30.8f, 82.2f, 44.5f, 85.2f)
                        lineTo(51.8f, 73.8f)
                        cubicTo(40.2f, 71.8f, 35.5f, 63.5f, 35.5f, 54.0f)
                        cubicTo(35.5f, 43.8f, 40.5f, 36.5f, 48.8f, 35.5f)
                        close()
                    }
                    drawPath(path = leftCrescentPath, brush = whiteFacetBrush)
                }

                // ============================================================
                // 4. SEGMENT 2: TOP-RIGHT SLICED DIAGONAL BLADE + BOTTOM-RIGHT WEDGE
                // ============================================================
                withTransform({
                    translate(left = topRightOffsetX, top = topRightOffsetY)
                }) {
                    val topRightBladePath = Path().apply {
                        moveTo(43.8f, 22.0f)
                        cubicTo(59.5f, 19.5f, 75.8f, 29.2f, 80.2f, 47.5f)
                        lineTo(43.8f, 22.0f)
                        close()
                    }
                    drawPath(path = topRightBladePath, brush = whiteFacetBrush)

                    val bottomRightWedgePath = Path().apply {
                        moveTo(78.2f, 70.0f)
                        cubicTo(72.5f, 80.2f, 60.5f, 86.2f, 47.2f, 84.8f)
                        lineTo(78.2f, 70.0f)
                        close()
                    }
                    drawPath(path = bottomRightWedgePath, brush = whiteFacetBrush)
                }

                // ============================================================
                // 5. SEGMENT 3: CENTER-RIGHT PLAY PRISM TRIANGLE
                // ============================================================
                withTransform({
                    translate(left = playOffsetX, top = playOffsetY)
                }) {
                    val playPrismShadow = Path().apply {
                        moveTo(54.2f, 36.2f)
                        lineTo(84.5f, 59.8f)
                        lineTo(54.2f, 76.2f)
                        close()
                    }
                    drawPath(path = playPrismShadow, color = Color(0x99000000))

                    val playPrismPath = Path().apply {
                        moveTo(54.2f, 34.2f)
                        lineTo(84.5f, 57.8f)
                        lineTo(54.2f, 74.2f)
                        close()
                    }
                    drawPath(path = playPrismPath, brush = whiteFacetBrush)

                    // Crisp 3D bevel highlight along the Play triangle edges
                    drawPath(
                        path = playPrismPath,
                        color = Color.White,
                        style = Stroke(width = 0.65f, join = StrokeJoin.Round)
                    )
                }

                // ============================================================
                // 6. STAGE 2 (650ms -> 1100ms): DIAGONAL SPECULAR LIGHT SHEEN
                // ============================================================
                val s = sheenProgress.value
                if (s > 0.01f && s < 0.99f) {
                    val allMonogramFacets = Path().apply {
                        moveTo(41.5f + leftOffsetX, 22.8f + leftOffsetY)
                        cubicTo(
                            27.5f + leftOffsetX, 27.2f + leftOffsetY,
                            22.0f + leftOffsetX, 39.8f + leftOffsetY,
                            22.0f + leftOffsetX, 54.0f + leftOffsetY
                        )
                        cubicTo(
                            22.0f + leftOffsetX, 69.8f + leftOffsetY,
                            30.8f + leftOffsetX, 82.2f + leftOffsetY,
                            44.5f + leftOffsetX, 85.2f + leftOffsetY
                        )
                        lineTo(51.8f + leftOffsetX, 73.8f + leftOffsetY)
                        cubicTo(
                            40.2f + leftOffsetX, 71.8f + leftOffsetY,
                            35.5f + leftOffsetX, 63.5f + leftOffsetY,
                            35.5f + leftOffsetX, 54.0f + leftOffsetY
                        )
                        cubicTo(
                            35.5f + leftOffsetX, 43.8f + leftOffsetY,
                            40.5f + leftOffsetX, 36.5f + leftOffsetY,
                            48.8f + leftOffsetX, 35.5f + leftOffsetY
                        )
                        close()

                        moveTo(43.8f + topRightOffsetX, 22.0f + topRightOffsetY)
                        cubicTo(
                            59.5f + topRightOffsetX, 19.5f + topRightOffsetY,
                            75.8f + topRightOffsetX, 29.2f + topRightOffsetY,
                            80.2f + topRightOffsetX, 47.5f + topRightOffsetY
                        )
                        lineTo(43.8f + topRightOffsetX, 22.0f + topRightOffsetY)
                        close()

                        moveTo(78.2f + topRightOffsetX, 70.0f + topRightOffsetY)
                        cubicTo(
                            72.5f + topRightOffsetX, 80.2f + topRightOffsetY,
                            60.5f + topRightOffsetX, 86.2f + topRightOffsetY,
                            47.2f + topRightOffsetX, 84.8f + topRightOffsetY
                        )
                        lineTo(78.2f + topRightOffsetX, 70.0f + topRightOffsetY)
                        close()

                        moveTo(54.2f + playOffsetX, 34.2f + playOffsetY)
                        lineTo(84.5f + playOffsetX, 57.8f + playOffsetY)
                        lineTo(54.2f + playOffsetX, 74.2f + playOffsetY)
                        close()
                    }

                    clipPath(allMonogramFacets) {
                        val sheenStart = 12f + (s * 88f)
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.95f),
                                    Color(0xFFE4ECFF).copy(alpha = 0.55f),
                                    Color.Transparent
                                ),
                                start = Offset(sheenStart - 16f, sheenStart - 16f),
                                end = Offset(sheenStart + 16f, sheenStart + 16f)
                            ),
                            topLeft = Offset(14f, 14f),
                            size = Size(80f, 80f)
                        )
                    }
                }
            }
        }
    }
}
