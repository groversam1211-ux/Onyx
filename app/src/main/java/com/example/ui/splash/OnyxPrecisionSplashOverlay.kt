package com.example.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.cos
import kotlin.math.sin

private val LuxuryCubicOutEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

/**
 * Spec 11: Classy, Slower 144Hz Architectural Startup Animation (1200ms — Zero Size Jump)
 *
 * 1. Zero-Jump Frame-0 Alignment (160.dp x 160.dp):
 *    - Frame 0 of OnyxPrecisionSplashOverlay renders the exact Onyx squircle + sliced-'O' & Play
 *      monogram at 160.dp x 160.dp on pure #000000 so there is zero size jump when Android hands
 *      off from the system window to Compose.
 * 2. Slow, Luxury 3-Stage 3D Architectural Emblem Animation (1200ms Total):
 *    - Stage 1 (0ms to 540ms — Architectural Facet Expansion & Rim-Light Orbit):
 *      - Renders the Onyx icon as a multi-part vector Canvas with 4 independent precision layers:
 *        (1) Dark Carbon Squircle with a 360° orbiting platinum specular rim-light (SweepGradient)
 *        (2) Left 'O' Crescent gliding -4.dp to the left
 *        (3) Upper & Lower Sliced Wedges gliding 3.dp outward along their radial axes
 *        (4) Center Play Prism gliding +6.dp forward along the 30° slice vector with a subtle
 *            silver-slate inner depth glow (#64748B) inside the opened slice channels
 *    - Stage 2 (540ms to 920ms — Precision Magnetic Lock & Specular Sheen):
 *      - The four interlocking facets smoothly glide back together and lock into the exact monogram
 *        geometry using Spring.DampingRatioLowBouncy while a crisp diagonal white light sheen sweeps
 *        across the Play triangle's bevel face.
 *    - Stage 3 (920ms to 1200ms — Gentle Cross-Dissolve into Home):
 *      - Once isInitialScanComplete == true, cross-fades the splash overlay (alpha 1.0f -> 0.0f over
 *        280ms, scale 1.0f -> 1.06f) while the Home folders underneath glide gently into place
 *        (translationY 16.dp -> 0.dp).
 */
@Composable
fun OnyxPrecisionSplashOverlay(
    isInitialScanComplete: Boolean,
    hasStoragePermission: Boolean,
    onDissolveStarted: () -> Unit = {},
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Stage 1 & 2 Animatables (Frame 0 starts at exact 0f separation and 1.0f scale -> zero jump)
    val facetSeparation = remember { Animatable(0.0f) }
    val rimOrbitDeg = remember { Animatable(0.0f) }
    val innerChannelGlowAlpha = remember { Animatable(0.0f) }
    val bevelSheenProgress = remember { Animatable(-0.5f) }

    // Stage 3 Animatables (920ms to 1200ms -> 280ms cross-dissolve)
    val splashScale = remember { Animatable(1.0f) }
    val splashAlpha = remember { Animatable(1.0f) }

    var isReadyToDissolve by remember { mutableStateOf(false) }

    // Pre-parsed precision vector paths in 108x108 viewport coordinates (matching @drawable/ic_launcher_foreground)
    val dropShadowPath = remember {
        PathParser().parsePathString(
            "M54.5,41.0 L82.8,56.8 L75.2,68.2 L48.5,79.5 L44.0,76.0 L54.0,67.5 Z"
        ).toPath()
    }
    val upperCutSlate1Path = remember {
        PathParser().parsePathString(
            "M45.0,30.2 L49.4,33.6 L53.6,39.8 L49.6,39.8 Z"
        ).toPath()
    }
    val upperCutSlate2Path = remember {
        PathParser().parsePathString(
            "M49.4,33.6 L55.8,37.4 L53.6,39.8 Z"
        ).toPath()
    }
    val lowerCutSlate1Path = remember {
        PathParser().parsePathString(
            "M63.8,63.2 L74.2,57.2 L73.0,62.8 L60.4,69.6 Z"
        ).toPath()
    }
    val lowerCutSlate2Path = remember {
        PathParser().parsePathString(
            "M54.0,68.2 L63.8,63.2 L60.4,69.6 L48.2,77.2 Z"
        ).toPath()
    }
    val leftCrescentMainPath = remember {
        PathParser().parsePathString(
            "M45.0,30.2 C35.2,33.4 29.2,42.6 29.2,54.0 C29.2,65.6 35.5,75.0 46.2,78.0 L53.6,68.4 C45.2,67.8 40.4,62.0 40.4,54.0 C40.4,45.8 45.2,40.2 50.2,39.8 Z"
        ).toPath()
    }
    val leftCrescentBevelPath = remember {
        PathParser().parsePathString(
            "M45.0,30.2 L50.2,39.8 C45.2,40.2 40.4,45.8 40.4,54.0 C40.4,56.5 40.9,58.8 41.8,60.8 C40.2,58.6 39.4,56.0 39.4,53.2 C39.4,44.8 44.2,39.2 49.2,38.8 L44.4,30.5 Z"
        ).toPath()
    }
    val upperWedgeMainPath = remember {
        PathParser().parsePathString(
            "M47.2,29.4 C50.0,28.8 52.8,28.6 55.6,29.0 C66.2,30.4 73.6,38.2 74.6,49.4 L47.2,29.4 Z"
        ).toPath()
    }
    val upperWedgeBevelPath = remember {
        PathParser().parsePathString(
            "M47.2,29.4 L74.6,49.4 L74.2,50.3 L46.5,30.0 Z"
        ).toPath()
    }
    val lowerWedgeMainPath = remember {
        PathParser().parsePathString(
            "M73.8,61.6 C71.6,71.4 63.6,78.2 52.8,78.8 C50.6,78.9 48.8,78.7 47.6,78.4 L73.8,61.6 Z"
        ).toPath()
    }
    val lowerWedgeBevelPath = remember {
        PathParser().parsePathString(
            "M47.6,78.4 L73.8,61.6 L73.4,62.8 L48.8,78.6 Z"
        ).toPath()
    }
    val playTriangleMainPath = remember {
        PathParser().parsePathString(
            "M54.0,39.6 L78.8,54.0 L54.0,68.4 Z"
        ).toPath()
    }
    val playTriangleBottomBevelPath = remember {
        PathParser().parsePathString(
            "M54.0,66.8 L76.2,53.8 L78.8,54.0 L54.0,68.4 Z"
        ).toPath()
    }
    val playTriangleTopSpecularPath = remember {
        PathParser().parsePathString(
            "M54.0,39.6 L78.8,54.0 L76.8,54.2 L54.0,41.0 Z"
        ).toPath()
    }

    LaunchedEffect(isInitialScanComplete, hasStoragePermission) {
        if (isInitialScanComplete || !hasStoragePermission) {
            isReadyToDissolve = true
        }
    }

    LaunchedEffect(Unit) {
        // Stage 1 (0ms to 540ms — Architectural Facet Expansion & 360° Rim-Light Orbit):
        coroutineScope {
            launch {
                facetSeparation.animateTo(
                    targetValue = 1.0f,
                    animationSpec = tween(durationMillis = 540, easing = LuxuryCubicOutEasing)
                )
            }
            launch {
                innerChannelGlowAlpha.animateTo(
                    targetValue = 0.85f,
                    animationSpec = tween(durationMillis = 540, easing = LuxuryCubicOutEasing)
                )
            }
            launch {
                rimOrbitDeg.animateTo(
                    targetValue = 360f,
                    animationSpec = tween(durationMillis = 920, easing = LinearEasing)
                )
            }
        }

        // Stage 2 (540ms to 920ms — Precision Magnetic Lock & Specular Sheen):
        coroutineScope {
            launch {
                facetSeparation.animateTo(
                    targetValue = 0.0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = 340f
                    )
                )
            }
            launch {
                innerChannelGlowAlpha.animateTo(
                    targetValue = 0.0f,
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                )
            }
            launch {
                bevelSheenProgress.animateTo(
                    targetValue = 1.5f,
                    animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
                )
            }
        }

        // Wait until initial MediaStore scan is complete (bounded for safety)
        if (!isReadyToDissolve) {
            withTimeoutOrNull(1400L) {
                snapshotFlow { isReadyToDissolve }.first { it }
            }
        }

        // Stage 3 (920ms to 1200ms — Gentle Cross-Dissolve into Home over 280ms):
        onDissolveStarted()
        coroutineScope {
            launch {
                splashScale.animateTo(
                    targetValue = 1.06f,
                    animationSpec = tween(durationMillis = 280, easing = LuxuryCubicOutEasing)
                )
            }
            launch {
                splashAlpha.animateTo(
                    targetValue = 0.0f,
                    animationSpec = tween(durationMillis = 280, easing = LuxuryCubicOutEasing)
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
        // 160.dp x 160.dp multi-part vector Canvas matching exact Android 12+ system splash icon bounds on Frame 0
        Canvas(
            modifier = Modifier
                .size(160.dp)
                .graphicsLayer {
                    scaleX = splashScale.value
                    scaleY = splashScale.value
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .testTag("onyx_precision_splash_canvas")
        ) {
            val sep = facetSeparation.value
            val leftShiftVp = (-4.dp.toPx() / (size.width / 108f)) * sep
            val wedgeShiftVp = (3.dp.toPx() / (size.width / 108f)) * sep
            val playShiftVp = (6.dp.toPx() / (size.width / 108f)) * sep
            val sliceAngleRad = Math.toRadians(30.0)
            val playDxVp = playShiftVp * cos(sliceAngleRad).toFloat()
            val playDyVp = playShiftVp * sin(sliceAngleRad).toFloat() * 0.28f

            // Map 108x108 viewport coordinates to the 160.dp x 160.dp Canvas
            scale(
                scaleX = size.width / 108f,
                scaleY = size.height / 108f,
                pivot = Offset.Zero
            ) {
                // =========================================================================
                // LAYER 1: DARK CARBON SQUIRCLE + 360° ORBITING PLATINUM SPECULAR RIM-LIGHT
                // =========================================================================
                drawRoundRect(
                    brush = Brush.linearGradient(
                        0.0f to Color(0xFF141619),
                        0.55f to Color(0xFF0E1013),
                        1.0f to Color(0xFF0A0B0D),
                        start = Offset(20f, 20f),
                        end = Offset(88f, 88f)
                    ),
                    topLeft = Offset(20f, 20f),
                    size = Size(68f, 68f),
                    cornerRadius = CornerRadius(16f, 16f)
                )

                // Base metallic rim highlight (#484C54 -> #2C3037 -> #1C1E22)
                drawRoundRect(
                    brush = Brush.linearGradient(
                        0.0f to Color(0xFF484C54),
                        0.45f to Color(0xFF2C3037),
                        1.0f to Color(0xFF1C1E22),
                        start = Offset(20f, 20f),
                        end = Offset(88f, 88f)
                    ),
                    topLeft = Offset(20.6f, 20.6f),
                    size = Size(66.8f, 66.8f),
                    cornerRadius = CornerRadius(15.4f, 15.4f),
                    style = Stroke(width = 1.2f)
                )

                // 360° Orbiting Platinum Specular Rim-Light (SweepGradient)
                val orbitAlpha = (0.35f + 0.55f * sep.coerceIn(0f, 1f)).coerceIn(0f, 0.90f)
                rotate(degrees = rimOrbitDeg.value, pivot = Offset(54f, 54f)) {
                    drawRoundRect(
                        brush = Brush.sweepGradient(
                            0.00f to Color.Transparent,
                            0.12f to Color(0xFF94A3B8).copy(alpha = orbitAlpha * 0.55f),
                            0.22f to Color(0xFFF8FAFC).copy(alpha = orbitAlpha),
                            0.32f to Color(0xFF94A3B8).copy(alpha = orbitAlpha * 0.55f),
                            0.45f to Color.Transparent,
                            1.00f to Color.Transparent,
                            center = Offset(54f, 54f)
                        ),
                        topLeft = Offset(20.6f, 20.6f),
                        size = Size(66.8f, 66.8f),
                        cornerRadius = CornerRadius(15.4f, 15.4f),
                        style = Stroke(width = 1.35f)
                    )
                }

                // =========================================================================
                // SUBTLE SILVER-SLATE INNER DEPTH GLOW (#64748B) INSIDE OPENED SLICE CHANNELS
                // =========================================================================
                drawPath(
                    path = dropShadowPath,
                    color = Color(0x99050608)
                )
                drawPath(
                    path = upperCutSlate1Path,
                    color = Color(0xFF565C66)
                )
                drawPath(
                    path = upperCutSlate2Path,
                    color = Color(0xFF2E323B)
                )
                drawPath(
                    path = lowerCutSlate1Path,
                    color = Color(0xFF565C66)
                )
                drawPath(
                    path = lowerCutSlate2Path,
                    color = Color(0xFF2E323B)
                )

                val channelGlow = innerChannelGlowAlpha.value.coerceIn(0f, 1f)
                if (channelGlow > 0.01f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to Color(0xFF64748B).copy(alpha = 0.52f * channelGlow),
                            0.55f to Color(0xFF475569).copy(alpha = 0.26f * channelGlow),
                            1.0f to Color.Transparent,
                            center = Offset(55f, 54f),
                            radius = 22f
                        ),
                        radius = 22f,
                        center = Offset(55f, 54f)
                    )
                }

                // =========================================================================
                // LAYER 2: LEFT 'O' CRESCENT (Glides -4.dp to the left)
                // =========================================================================
                translate(left = leftShiftVp, top = 0f) {
                    drawPath(
                        path = leftCrescentMainPath,
                        color = Color(0xFFF7F8FA)
                    )
                    drawPath(
                        path = leftCrescentBevelPath,
                        color = Color(0xFFFFFFFF)
                    )
                }

                // =========================================================================
                // LAYER 3: UPPER & LOWER SLICED WEDGES (Glide 3.dp outward along radial axes)
                // =========================================================================
                val diagFactor = 0.7071f // cos(45°) / sin(45°)
                // Upper-Right Wedge
                translate(
                    left = wedgeShiftVp * diagFactor,
                    top = -wedgeShiftVp * diagFactor
                ) {
                    drawPath(
                        path = upperWedgeMainPath,
                        color = Color(0xFFF7F8FA)
                    )
                    drawPath(
                        path = upperWedgeBevelPath,
                        color = Color(0xFFD4D8DF)
                    )
                }

                // Lower-Right Wedge
                translate(
                    left = wedgeShiftVp * diagFactor,
                    top = wedgeShiftVp * diagFactor
                ) {
                    drawPath(
                        path = lowerWedgeMainPath,
                        color = Color(0xFFF7F8FA)
                    )
                    drawPath(
                        path = lowerWedgeBevelPath,
                        color = Color(0xFFCFD4DC)
                    )
                }

                // =========================================================================
                // LAYER 4: CENTER PLAY PRISM (Glides +6.dp forward along 30° slice vector + Bevel Sheen)
                // =========================================================================
                translate(left = playDxVp, top = playDyVp) {
                    drawPath(
                        path = playTriangleMainPath,
                        color = Color(0xFFFFFFFF)
                    )
                    drawPath(
                        path = playTriangleBottomBevelPath,
                        color = Color(0xFFD5D9E0)
                    )
                    drawPath(
                        path = playTriangleTopSpecularPath,
                        color = Color(0xFFFFFFFF)
                    )

                    // Stage 2: Crisp diagonal white light sheen sweeping across Play triangle bevel face
                    val sheen = bevelSheenProgress.value
                    if (sheen > -0.4f && sheen < 1.4f) {
                        clipPath(playTriangleMainPath) {
                            val sx = 48f + sheen * 36f
                            val sy = 36f + sheen * 36f
                            drawRect(
                                brush = Brush.linearGradient(
                                    0.0f to Color.Transparent,
                                    0.35f to Color(0xFFE2E8F0).copy(alpha = 0.35f),
                                    0.50f to Color.White.copy(alpha = 0.85f),
                                    0.65f to Color(0xFFE2E8F0).copy(alpha = 0.35f),
                                    1.0f to Color.Transparent,
                                    start = Offset(sx - 9f, sy - 9f),
                                    end = Offset(sx + 9f, sy + 9f)
                                ),
                                topLeft = Offset(50f, 36f),
                                size = Size(32f, 36f),
                                blendMode = BlendMode.SrcAtop
                            )
                        }
                    }
                }
            }
        }
    }
}
