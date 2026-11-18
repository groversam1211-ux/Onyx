package com.example.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Point 1: Zero-Jump 1:1 Creative 3-Phase 144Hz Kinetic Startup Animation (`1150ms` total on `#000000` Black).
 *
 * - Captures and renders the exact `capturedIconBitmap` and pixel dimensions (`exactIconWidthPx`, `exactIconHeightPx`)
 *   from `splashScreenView.iconView` so Frame 1 == Frame 2 at 1:1 pixel scale with ZERO zoom-out or size jump.
 * - Keeps the `#000000` background at 100% opacity (`alpha = 1f`) during Phases 1 and 2 (`0ms – 820ms`).
 * - Slices the rendered icon canvas into 3 geometric clip paths (`TopArcPath`, `BottomArcPath`, and `RightPlayPrismPath`):
 *   - Phase 1 (0ms – 420ms — Geometric Prism Split & Core Ignition):
 *     Right Play-Prism triangle glides right (`+14.dp`) while top and bottom 'O' arcs separate (`-6.dp` horizontal,
 *     `±5.dp` vertical) with `FastOutSlowInEasing`. Behind the parted facets, a soft radial platinum glow
 *     (`Color(0x66FFFFFF)`) ignites from the center while a diagonal metallic specular sheen sweeps across the icon.
 *   - Phase 2 (420ms – 820ms — Magnetic Snap-Lock & Dual Shockwave Ripple):
 *     The 3 facets snap back into precision alignment (`offset -> 0.dp`) using a crisp spring
 *     (`dampingRatio = 0.62f, stiffness = 480f`) with a unified tactile impact pulse (`scale 1.0f -> 1.07f -> 1.0f`).
 *     On impact (`480ms`), two expanding concentric platinum hairline shockwave rings ripple outward
 *     (`scale 0.9f -> 2.1f`, `alpha 0.55f -> 0f`) across the black canvas.
 *   - Phase 3 (820ms – 1150ms — Forward Portal Fly-Through Dissolve):
 *     The Onyx emblem accelerates forward toward the viewer (`scale 1.0f -> 2.35f` with `FastOutLinearInEasing`)
 *     while both the emblem and the `#000000` background dissolve smoothly (`alpha 1.0f -> 0.0f`) as the Home screen
 *     scales cleanly into place (`0.96f -> 1.0f`).
 */
@Composable
fun OnyxKineticSplashOverlay(
    capturedIconBitmap: ImageBitmap? = null,
    exactIconWidthPx: Int = 0,
    exactIconHeightPx: Int = 0,
    systemSplashIconSizePx: Int = exactIconWidthPx,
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
    val resolvedWidthPx = if (exactIconWidthPx > 0) exactIconWidthPx else systemSplashIconSizePx
    val resolvedHeightPx = if (exactIconHeightPx > 0) exactIconHeightPx else resolvedWidthPx

    val iconWidthDp = if (resolvedWidthPx > 0) {
        with(density) { resolvedWidthPx.toDp() }
    } else {
        192.dp
    }
    val iconHeightDp = if (resolvedHeightPx > 0) {
        with(density) { resolvedHeightPx.toDp() }
    } else {
        iconWidthDp
    }

    val fallbackPainter: Painter = painterResource(id = R.drawable.ic_launcher_foreground)

    // Facet separation progress: 0f (locked 1:1) -> 1f (parted in Phase 1) -> 0f (magnetic snap-lock in Phase 2)
    val facetSplitProgress = remember { Animatable(0f) }

    // Phase 1 core glow & diagonal metallic specular sheen progress (0ms -> 420ms)
    val phase1IgnitionProgress = remember { Animatable(0f) }

    // Unified emblem scale: 1.0f -> 1.07f -> 1.0f (Phase 2 impact) -> 2.35f (Phase 3 forward portal fly-through)
    val emblemScale = remember { Animatable(1.0f) }

    // Phase 2 dual concentric shockwave rings (triggered at 480ms impact: scale 0.9f -> 2.1f, alpha 0.55f -> 0f)
    val shockwave1Progress = remember { Animatable(0f) }
    val shockwave2Progress = remember { Animatable(0f) }

    // Phase 3 (820ms – 1150ms): Emblem & #000000 background dissolve (1.0f -> 0.0f)
    // Remains strictly 1.0f during Phases 1 and 2 (0ms – 820ms)
    val overlayAlpha = remember { Animatable(1.0f) }

    LaunchedEffect(Unit) {
        // PHASE 1 (0ms – 420ms): Geometric Prism Split & Core Ignition
        coroutineScope {
            launch {
                facetSplitProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
                )
            }
            launch {
                phase1IgnitionProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
                )
            }
        }

        // PHASE 2 (420ms – 820ms): Magnetic Snap-Lock & Dual Shockwave Ripple (400ms total)
        coroutineScope {
            // 3 facets snap back into 0.dp alignment with crisp spring (dampingRatio = 0.62f, stiffness = 480f)
            launch {
                facetSplitProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.62f, stiffness = 480f)
                )
            }
            // Unified tactile impact pulse (1.0f -> 1.07f -> 1.0f)
            launch {
                delay(40L)
                emblemScale.animateTo(
                    targetValue = 1.07f,
                    animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing)
                )
                emblemScale.animateTo(
                    targetValue = 1.0f,
                    animationSpec = spring(dampingRatio = 0.62f, stiffness = 480f)
                )
            }
            // On impact (480ms = 60ms into Phase 2), emit two expanding concentric platinum hairline shockwave rings
            launch {
                delay(60L)
                shockwave1Progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing)
                )
            }
            launch {
                delay(125L)
                shockwave2Progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 275, easing = FastOutSlowInEasing)
                )
            }
            // Guarantee exact 400ms Phase 2 window before Phase 3 begins at 820ms
            launch {
                delay(400L)
            }
        }

        // PHASE 3 (820ms – 1150ms): Forward Portal Fly-Through Dissolve (330ms)
        onDissolveStarted()
        coroutineScope {
            launch {
                emblemScale.animateTo(
                    targetValue = 2.35f,
                    animationSpec = tween(durationMillis = 330, easing = FastOutLinearInEasing)
                )
            }
            launch {
                overlayAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 330, easing = LinearEasing)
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
                // 100% opaque (alpha = 1f) throughout Phases 1 & 2 (0ms – 820ms), dissolving smoothly in Phase 3
                alpha = overlayAlpha.value
            }
            .background(Color(0xFF000000))
            .pointerInput(Unit) {
                detectTapGestures { /* Absorb touches during startup kinetic animation */ }
            }
            .testTag("onyx_precision_splash_overlay")
    ) {
        // Phase 2 Dual Concentric Platinum Hairline Shockwave Rings (scale 0.9f -> 2.1f, alpha 0.55f -> 0f)
        val ring1Prog = shockwave1Progress.value
        val ring2Prog = shockwave2Progress.value
        if (ring1Prog in 0.001f..0.999f || ring2Prog in 0.001f..0.999f) {
            Canvas(
                modifier = Modifier
                    .size(width = iconWidthDp, height = iconHeightDp)
                    .graphicsLayer {
                        translationX = systemSplashCenterXOffsetPx
                        translationY = systemSplashCenterYOffsetPx
                    }
            ) {
                val u = size.minDimension / 108f
                val badgeLeft = 20f * u
                val badgeTop = 20f * u
                val badgeSize = 68f * u
                val badgeCorner = 16f * u

                if (ring1Prog in 0.001f..0.999f) {
                    val ring1Scale = 0.9f + (1.2f * ring1Prog)
                    val ring1Alpha = (0.55f * (1f - ring1Prog)).coerceIn(0f, 1f)
                    withTransform({
                        scale(ring1Scale, ring1Scale, pivot = Offset(size.width / 2f, size.height / 2f))
                    }) {
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = ring1Alpha),
                                    Color(0xFFD8DCE6).copy(alpha = ring1Alpha * 0.85f),
                                    Color(0xFF8E94A4).copy(alpha = ring1Alpha * 0.6f)
                                )
                            ),
                            topLeft = Offset(badgeLeft, badgeTop),
                            size = Size(badgeSize, badgeSize),
                            cornerRadius = CornerRadius(badgeCorner, badgeCorner),
                            style = Stroke(width = 1.5f * u, cap = StrokeCap.Round)
                        )
                    }
                }

                if (ring2Prog in 0.001f..0.999f) {
                    val ring2Scale = 0.9f + (1.2f * ring2Prog)
                    val ring2Alpha = (0.42f * (1f - ring2Prog)).coerceIn(0f, 1f)
                    withTransform({
                        scale(ring2Scale, ring2Scale, pivot = Offset(size.width / 2f, size.height / 2f))
                    }) {
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFFEFF2F9).copy(alpha = ring2Alpha),
                                    Color(0xFF9CA3B5).copy(alpha = ring2Alpha * 0.7f)
                                )
                            ),
                            topLeft = Offset(badgeLeft, badgeTop),
                            size = Size(badgeSize, badgeSize),
                            cornerRadius = CornerRadius(badgeCorner, badgeCorner),
                            style = Stroke(width = 1.1f * u, cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }

        // Main 3-Facet Kinetic Emblem Container locked to exact splashScreenView.iconView pixel dimensions & center
        Canvas(
            modifier = Modifier
                .size(width = iconWidthDp, height = iconHeightDp)
                .graphicsLayer {
                    translationX = systemSplashCenterXOffsetPx
                    translationY = systemSplashCenterYOffsetPx
                    scaleX = emblemScale.value
                    scaleY = emblemScale.value
                }
        ) {
            val w = size.width
            val h = size.height
            val u = size.minDimension / 108f
            val center = Offset(w / 2f, h / 2f)

            val split = facetSplitProgress.value
            val rightPrismOffsetX = 14.dp.toPx() * split
            val arcOffsetX = -6.dp.toPx() * split
            val topArcOffsetY = -5.dp.toPx() * split
            val bottomArcOffsetY = 5.dp.toPx() * split

            // Soft radial platinum core glow igniting behind the parted facets during Phase 1 & early Phase 2
            val coreGlowAlpha = (sin(phase1IgnitionProgress.value * PI).toFloat() * 0.7f + split * 0.5f)
                .coerceIn(0f, 1f)
            if (coreGlowAlpha > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x66FFFFFF).copy(alpha = 0.40f * coreGlowAlpha),
                            Color(0x33D8DCE6).copy(alpha = 0.18f * coreGlowAlpha),
                            Color.Transparent
                        ),
                        center = center,
                        radius = 34f * u
                    ),
                    radius = 34f * u,
                    center = center
                )
            }

            // Define the 3 geometric facet clip paths covering 100% of the canvas so at split == 0f
            // the full icon is seamlessly 1:1 with splashScreenView.iconView:
            // 1. RightPlayPrismPath: Right-side triangular Play-Prism wedge
            val rightPlayPrismPath = Path().apply {
                moveTo(w * 0.46f, h * 0.18f)
                lineTo(w, h * 0.18f)
                lineTo(w, h * 0.82f)
                lineTo(w * 0.46f, h * 0.82f)
                lineTo(w * 0.34f, h * 0.50f)
                close()
            }

            // 2. TopArcPath: Upper 'O' arc facet (everything in top half outside RightPlayPrismPath)
            val topArcPath = Path().apply {
                moveTo(0f, 0f)
                lineTo(w, 0f)
                lineTo(w, h * 0.18f)
                lineTo(w * 0.46f, h * 0.18f)
                lineTo(w * 0.34f, h * 0.50f)
                lineTo(0f, h * 0.50f)
                close()
            }

            // 3. BottomArcPath: Lower 'O' arc facet (everything in bottom half outside RightPlayPrismPath)
            val bottomArcPath = Path().apply {
                moveTo(0f, h * 0.50f)
                lineTo(w * 0.34f, h * 0.50f)
                lineTo(w * 0.46f, h * 0.82f)
                lineTo(w, h * 0.82f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }

            // Draw Top 'O' Arc Facet
            withTransform({
                translate(left = arcOffsetX, top = topArcOffsetY)
            }) {
                clipPath(topArcPath) {
                    drawExactIconSource(capturedIconBitmap, fallbackPainter)
                }
            }

            // Draw Bottom 'O' Arc Facet
            withTransform({
                translate(left = arcOffsetX, top = bottomArcOffsetY)
            }) {
                clipPath(bottomArcPath) {
                    drawExactIconSource(capturedIconBitmap, fallbackPainter)
                }
            }

            // Draw Right Play-Prism Triangle Facet
            withTransform({
                translate(left = rightPrismOffsetX, top = 0f)
            }) {
                clipPath(rightPlayPrismPath) {
                    drawExactIconSource(capturedIconBitmap, fallbackPainter)
                }
            }

            // Phase 1 (0ms – 420ms): Diagonal metallic specular sheen sweeping across the icon surface
            val glintProg = phase1IgnitionProgress.value
            if (glintProg in 0.02f..0.98f) {
                val badgeLeft = 20f * u
                val badgeTop = 20f * u
                val badgeSize = 68f * u
                val badgeCorner = 16f * u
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
                val sheenCenter = (14f + glintProg * 80f) * u
                val bandHalf = 14f * u
                val sheenIntensity = sin(glintProg * PI).toFloat().coerceIn(0f, 1f)

                clipPath(squirclePath) {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.22f * sheenIntensity),
                                Color.White.copy(alpha = 0.46f * sheenIntensity),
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

private fun DrawScope.drawExactIconSource(
    capturedIconBitmap: ImageBitmap?,
    fallbackPainter: Painter
) {
    if (capturedIconBitmap != null) {
        drawImage(
            image = capturedIconBitmap,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(capturedIconBitmap.width, capturedIconBitmap.height),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
        )
    } else {
        with(fallbackPainter) {
            draw(size = size)
        }
    }
}

@Composable
fun OnyxPrecisionSplashOverlay(
    capturedIconBitmap: ImageBitmap? = null,
    exactIconWidthPx: Int = 0,
    exactIconHeightPx: Int = 0,
    systemSplashIconSizePx: Int = exactIconWidthPx,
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
        capturedIconBitmap = capturedIconBitmap,
        exactIconWidthPx = exactIconWidthPx,
        exactIconHeightPx = exactIconHeightPx,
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
