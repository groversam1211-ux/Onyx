package com.example.ui.splash

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Point 3: Premium 0.6x (`1900ms`) Orbital Squircle Ring Startup Animation (Subtle Cutout & Zero Dropped Frames).
 *
 * - Captures and renders the exact `capturedIconBitmap` and pixel dimensions (`exactIconWidthPx`, `exactIconHeightPx`)
 *   from `splashScreenView.iconView` on a 100% opaque `#000000` background so Frame 0 matches the system splash icon at an exact 1:1 size.
 * - Waits 2 display frames (`repeat(2) { withFrameNanos { } }`) after composition before starting the clock, and advances
 *   `progress` (`0f..1f` over `1900ms`) using `withFrameNanos` with a clamped frame delta (`deltaMs.coerceIn(0f, 18f)`)
 *   so the animation never jumps or skips frames.
 * - `1900ms` Choreography:
 *   - Element A — Dual Counter-Rotating Squircle Orbital Rings Around & Behind the Logo (`0ms – 1550ms`):
 *     Behind the Onyx emblem (extending outside its bounds so the rotating rounded-square geometry is clearly visible
 *     around the sides and corners of the icon), draws two precision squircle rings (`cornerRadius = 28%` of ring size)
 *     using `FastOutSlowInEasing`:
 *     1. Outer Platinum Orbital Squircle (`size = iconSize * (1.0f + 0.16f * sin(ringPhase * PI))`):
 *        Rotates smoothly clockwise (`0° -> 180°`) with a `2.2.dp` metallic `SweepGradient` stroke
 *        (bright platinum `#FFFFFF` -> liquid silver `#9EA4B0` -> deep obsidian `#14161D` -> `#FFFFFF`) and a soft ambient outer glow.
 *     2. Inner Counter-Orbital Squircle (`size = iconSize * (1.0f + 0.09f * sin(ringPhase * PI))`):
 *        Rotates smoothly counter-clockwise (`0° -> -120°`) with a crisp `1.1.dp` silver hairline stroke (`Color(0x88E2E5EC)`),
 *        creating a smooth 3D gyroscopic frame around the logo.
 *   - Element B — Subtle, Refined Cutout Micro-Breathing & Metallic Light Sweep (`0ms – 1550ms`):
 *     As `sin(ringPhase * PI)` peaks, the inner Play-Prism facet glides outward by a subtle `2.5.dp` (and the 'O' arcs by `1.5.dp`)
 *     with a soft platinum light glow (`Color(0x44FFFFFF)`) illuminating the seam from behind before gliding seamlessly back to `0.dp`.
 *     Simultaneously sweeps a smooth diagonal specular light band across the emblem's surface (`-1.2f -> +1.4f`) while the emblem
 *     performs a gentle, unified breathing scale (`1.0f -> 1.035f -> 1.0f`).
 *   - Element C — Convergence Pulse & Smooth Dissolve (`1550ms – 1900ms`):
 *     As the orbital squircle rings lock smoothly back into the emblem's perimeter at `1550ms`, emits one soft expanding
 *     hairline pulse (`scale 1.0f -> 1.42f`, `alpha 0.35f -> 0f`) and smoothly dissolves the splash overlay
 *     (`alpha 1.0f -> 0.0f`, `scale 1.0f -> 1.06f`) into the Home screen.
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

    // Expanded canvas around the centered icon so the outer orbital squircle rings (up to 1.42x) never clip
    val orbitalCanvasWidthDp = iconWidthDp * 1.75f
    val orbitalCanvasHeightDp = iconHeightDp * 1.75f

    val fallbackPainter: Painter = painterResource(id = R.drawable.ic_launcher_foreground)

    // Master normalized timeline progress: 0f .. 1f over 1900ms (0.6x speed)
    var progress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        // Wait 2 display frames after composition before starting the clock
        repeat(2) {
            withFrameNanos { }
        }
        val totalDurationMs = 1900f
        val dissolveStartFraction = 1550f / totalDurationMs
        var elapsedMs = 0f
        var lastFrameNanos = 0L
        var dissolveNotified = false

        while (elapsedMs < totalDurationMs) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos == 0L) {
                    lastFrameNanos = frameNanos
                } else {
                    val rawDeltaMs = (frameNanos - lastFrameNanos) / 1_000_000f
                    lastFrameNanos = frameNanos
                    // Clamped frame delta so the animation never jumps or skips frames
                    val clampedDeltaMs = rawDeltaMs.coerceIn(0f, 18f)
                    elapsedMs = (elapsedMs + clampedDeltaMs).coerceAtMost(totalDurationMs)
                    progress = (elapsedMs / totalDurationMs).coerceIn(0f, 1f)
                }
            }
            if (!dissolveNotified && progress >= dissolveStartFraction) {
                dissolveNotified = true
                onDissolveStarted()
            }
        }
        if (!dissolveNotified) {
            onDissolveStarted()
        }
        onFinished()
    }

    val dissolveStart = 1550f / 1900f // ~0.8158f

    // Phase A & B (`0ms – 1550ms`): rawRingProgress 0f..1f eased with FastOutSlowInEasing
    val rawRingProgress = (progress / dissolveStart).coerceIn(0f, 1f)
    val ringPhase = FastOutSlowInEasing.transform(rawRingProgress)
    val sinEnvelope = sin(ringPhase * PI).toFloat().coerceIn(0f, 1f)

    // Phase C (`1550ms – 1900ms`): Convergence Pulse & Smooth Dissolve
    val rawDissolveProgress = if (progress <= dissolveStart) {
        0f
    } else {
        ((progress - dissolveStart) / (1f - dissolveStart)).coerceIn(0f, 1f)
    }
    val dissolvePhase = FastOutSlowInEasing.transform(rawDissolveProgress)

    // Overlay alpha: 1.0f throughout 0ms – 1550ms, dissolving smoothly 1.0f -> 0.0f during 1550ms – 1900ms
    val overlayAlpha = (1f - dissolvePhase).coerceIn(0f, 1f)

    // Unified emblem scale:
    // - 0ms – 1550ms: gentle, unified breathing scale (1.0f -> 1.035f -> 1.0f)
    // - 1550ms – 1900ms: smooth dissolve scale (1.0f -> 1.06f)
    val emblemScale = if (progress <= dissolveStart) {
        1.0f + 0.035f * sinEnvelope
    } else {
        1.0f + 0.06f * dissolvePhase
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = overlayAlpha
            }
            .background(Color(0xFF000000))
            .pointerInput(Unit) {
                detectTapGestures { /* Absorb touches during startup animation */ }
            }
            .testTag("onyx_precision_splash_overlay")
    ) {
        // ELEMENT A (`0ms – 1550ms`) & ELEMENT C (`1550ms – 1900ms`):
        // Dual Counter-Rotating Squircle Orbital Rings Around & Behind the Logo + Convergence Hairline Pulse
        Canvas(
            modifier = Modifier
                .size(width = orbitalCanvasWidthDp, height = orbitalCanvasHeightDp)
                .graphicsLayer {
                    translationX = systemSplashCenterXOffsetPx
                    translationY = systemSplashCenterYOffsetPx
                    scaleX = emblemScale
                    scaleY = emblemScale
                }
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseIconSizePx = size.minDimension / 1.75f
            // Visible squircle badge perimeter inside the 108dp adaptive icon canvas (72/108 = 0.667, plus outer margin)
            // Using baseIconSizePx * 0.68f as the locked badge perimeter so 1.0f + 0.16f extends clearly outside the logo's visible body
            val iconSize = baseIconSizePx * 0.72f

            if (progress <= dissolveStart && sinEnvelope > 0.002f) {
                val ringVisibilityAlpha = sinEnvelope.coerceIn(0f, 1f)

                // 1. Outer Platinum Orbital Squircle:
                // size = iconSize * (1.0f + 0.16f * sin(ringPhase * PI))
                // Rotates smoothly clockwise (0° -> 180°) with a 2.2.dp metallic SweepGradient stroke
                // (#FFFFFF -> #9EA4B0 -> #14161D -> #FFFFFF) and a soft ambient outer glow.
                val outerSize = iconSize * (1.0f + 0.16f * sinEnvelope)
                val outerCorner = outerSize * 0.28f
                val outerRotationDeg = 180f * ringPhase
                val outerTopLeft = Offset(center.x - outerSize / 2f, center.y - outerSize / 2f)

                withTransform({
                    rotate(degrees = outerRotationDeg, pivot = center)
                }) {
                    // Soft ambient outer glow behind the Outer Platinum Orbital Squircle
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.16f * ringVisibilityAlpha),
                        topLeft = outerTopLeft,
                        size = Size(outerSize, outerSize),
                        cornerRadius = CornerRadius(outerCorner, outerCorner),
                        style = Stroke(width = 6.0.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // 2.2.dp metallic SweepGradient stroke (#FFFFFF -> #9EA4B0 -> #14161D -> #FFFFFF)
                    drawRoundRect(
                        brush = Brush.sweepGradient(
                            0.00f to Color(0xFFFFFFFF).copy(alpha = ringVisibilityAlpha),
                            0.35f to Color(0xFF9EA4B0).copy(alpha = ringVisibilityAlpha * 0.92f),
                            0.70f to Color(0xFF14161D).copy(alpha = ringVisibilityAlpha * 0.85f),
                            1.00f to Color(0xFFFFFFFF).copy(alpha = ringVisibilityAlpha),
                            center = center
                        ),
                        topLeft = outerTopLeft,
                        size = Size(outerSize, outerSize),
                        cornerRadius = CornerRadius(outerCorner, outerCorner),
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // 2. Inner Counter-Orbital Squircle:
                // size = iconSize * (1.0f + 0.09f * sin(ringPhase * PI))
                // Rotates smoothly counter-clockwise (0° -> -120°) with a crisp 1.1.dp silver hairline stroke (Color(0x88E2E5EC))
                val innerSize = iconSize * (1.0f + 0.09f * sinEnvelope)
                val innerCorner = innerSize * 0.28f
                val innerRotationDeg = -120f * ringPhase
                val innerTopLeft = Offset(center.x - innerSize / 2f, center.y - innerSize / 2f)

                withTransform({
                    rotate(degrees = innerRotationDeg, pivot = center)
                }) {
                    drawRoundRect(
                        color = Color(0x88E2E5EC).copy(alpha = (0x88 / 255f) * ringVisibilityAlpha),
                        topLeft = innerTopLeft,
                        size = Size(innerSize, innerSize),
                        cornerRadius = CornerRadius(innerCorner, innerCorner),
                        style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // ELEMENT C (`1550ms – 1900ms`):
            // One soft expanding hairline pulse (scale 1.0f -> 1.42f, alpha 0.35f -> 0f)
            if (rawDissolveProgress > 0.001f) {
                val pulseScale = 1.0f + 0.42f * dissolvePhase
                val pulseAlpha = (0.35f * (1f - dissolvePhase)).coerceIn(0f, 1f)
                val pulseSize = iconSize * pulseScale
                val pulseCorner = pulseSize * 0.28f
                val pulseTopLeft = Offset(center.x - pulseSize / 2f, center.y - pulseSize / 2f)

                drawRoundRect(
                    color = Color.White.copy(alpha = pulseAlpha),
                    topLeft = pulseTopLeft,
                    size = Size(pulseSize, pulseSize),
                    cornerRadius = CornerRadius(pulseCorner, pulseCorner),
                    style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // ELEMENT B (`0ms – 1550ms`):
        // Subtle, Refined Cutout Micro-Breathing (2.5.dp Play-Prism & 1.5.dp 'O' Arcs) & Metallic Light Sweep
        // Locked to exact splashScreenView.iconView pixel dimensions & center
        Canvas(
            modifier = Modifier
                .size(width = iconWidthDp, height = iconHeightDp)
                .graphicsLayer {
                    translationX = systemSplashCenterXOffsetPx
                    translationY = systemSplashCenterYOffsetPx
                    scaleX = emblemScale
                    scaleY = emblemScale
                }
        ) {
            val w = size.width
            val h = size.height
            val u = size.minDimension / 108f
            val center = Offset(w / 2f, h / 2f)

            // Subtle micro-breathing offsets peaking at sin(ringPhase * PI):
            // Inner Play-Prism facet glides outward by a subtle 2.5.dp, and the 'O' arcs by 1.5.dp
            val microBreath = if (progress <= dissolveStart) sinEnvelope else 0f
            val rightPrismOffsetX = 2.5.dp.toPx() * microBreath
            val arcOffsetX = -1.5.dp.toPx() * microBreath
            val topArcOffsetY = -1.5.dp.toPx() * microBreath
            val bottomArcOffsetY = 1.5.dp.toPx() * microBreath

            // Soft platinum light glow (Color(0x44FFFFFF)) illuminating the seam from behind before gliding back to 0.dp
            if (microBreath > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x44FFFFFF).copy(alpha = (0x44 / 255f) * microBreath),
                            Color(0x22E2E5EC).copy(alpha = (0x22 / 255f) * microBreath),
                            Color.Transparent
                        ),
                        center = center,
                        radius = 30f * u
                    ),
                    radius = 30f * u,
                    center = center
                )
            }

            // 1. RightPlayPrismPath: Right-side triangular Play-Prism wedge
            val rightPlayPrismPath = Path().apply {
                moveTo(w * 0.46f, h * 0.18f)
                lineTo(w, h * 0.18f)
                lineTo(w, h * 0.82f)
                lineTo(w * 0.46f, h * 0.82f)
                lineTo(w * 0.34f, h * 0.50f)
                close()
            }

            // 2. TopArcPath: Upper 'O' arc facet
            val topArcPath = Path().apply {
                moveTo(0f, 0f)
                lineTo(w, 0f)
                lineTo(w, h * 0.18f)
                lineTo(w * 0.46f, h * 0.18f)
                lineTo(w * 0.34f, h * 0.50f)
                lineTo(0f, h * 0.50f)
                close()
            }

            // 3. BottomArcPath: Lower 'O' arc facet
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

            // Smooth diagonal specular light band sweeping across the emblem's surface (-1.2f -> +1.4f)
            if (progress <= dissolveStart && ringPhase in 0.02f..0.98f) {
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
                val sweepFactor = -1.2f + (2.6f * ringPhase) // -1.2f -> +1.4f
                val sheenCenter = (54f + sweepFactor * 36f) * u
                val bandHalf = 15f * u

                clipPath(squirclePath) {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.16f * sinEnvelope),
                                Color.White.copy(alpha = 0.34f * sinEnvelope),
                                Color.White.copy(alpha = 0.16f * sinEnvelope),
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
