package com.example.ui.splash

import androidx.compose.animation.core.CubicBezierEasing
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

private val CornerOrbitCubicEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Point 2: Fixed 0.6x (`1900ms`) Startup Animation:
 * 1. Zero Opening Flash:
 *    - Zero white radial glow behind the icon slices and zero frame-0 specular flash.
 *    - First `80ms` holds at `progress = 0f` (100% static 1:1 match with `splashScreenView.iconView`).
 * 2. Stationary Dark Charcoal Squircle Base (`Color(0xFF1B1D22)` + `Color(0xFF2E323B)` border):
 *    - The dark charcoal squircle box stays 100% stationary at the center (`offset = 0.dp`) and NEVER splits or shifts.
 *    - Only the inner white 'O' and white Play triangle break out inside the inner circular emblem mask
 *      (`radius = iconVisibleSize * 0.34f`) and glide back (`0.dp -> +5.dp` for Play triangle, `-2.5.dp` for 'O' arcs -> `0.dp`),
 *      with the seam behind them filled strictly with `Color(0xFF1B1D22)`.
 * 3. Unclipped Classy Corner-Rotating Squircle Ring Around the Logo Corners:
 *    - Single unclipped Canvas sized to `iconVisibleSizeDp * 1.55f` (`clip = false`).
 *    - Primary Corner-Orbiting Squircle Ring (`ringSize = squircleSize + 10.dp`, `cornerRadius = 26%`, `1.8.dp` stroke)
 *      rotates `0° -> 180°` over `1550ms` with `CubicBezierEasing(0.22f, 1f, 0.36f, 1f)` and a corner-concentrated
 *      metallic `SweepGradient` (`Color.Transparent` on flat mid-sides, gleaming platinum `Color(0xFFE8ECF4)` -> `Color(0xFFFFFFFF)`
 *      on the 4 rounded corners).
 *    - Secondary outer squircle corner hairline (`ringSize = squircleSize + 18.dp`, `0.9.dp` stroke, `alpha = 0.45f`)
 *      rotates counter-clockwise (`0° -> -90°`) and converges into the main squircle border at `1550ms` before the
 *      overlay smoothly dissolves (`1550ms – 1900ms`) into the Home screen.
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

    val iconVisibleSizeDp = if (resolvedWidthPx > 0) {
        with(density) { resolvedWidthPx.toDp() }
    } else {
        192.dp
    }
    val iconHeightDp = if (resolvedHeightPx > 0) {
        with(density) { resolvedHeightPx.toDp() }
    } else {
        iconVisibleSizeDp
    }

    // Size the animation Canvas to iconVisibleSizeDp * 1.55f with NO clipping so outer corner rings never clip
    val canvasWidthDp = iconVisibleSizeDp * 1.55f
    val canvasHeightDp = iconHeightDp * 1.55f

    val fallbackPainter: Painter = painterResource(id = R.drawable.ic_launcher_foreground)

    // Master elapsed time in ms (0f .. 1900f)
    var elapsedTimeMs by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        // Wait 2 display frames so Frame 0 renders at elapsedTimeMs = 0f (100% static 1:1 match)
        repeat(2) {
            withFrameNanos { }
        }
        val totalDurationMs = 1900f
        val dissolveStartMs = 1550f
        var currentMs = 0f
        var lastFrameNanos = 0L
        var dissolveNotified = false

        while (currentMs < totalDurationMs) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos == 0L) {
                    lastFrameNanos = frameNanos
                } else {
                    val rawDeltaMs = (frameNanos - lastFrameNanos) / 1_000_000f
                    lastFrameNanos = frameNanos
                    val clampedDeltaMs = rawDeltaMs.coerceIn(0f, 18f)
                    currentMs = (currentMs + clampedDeltaMs).coerceAtMost(totalDurationMs)
                    elapsedTimeMs = currentMs
                }
            }
            if (!dissolveNotified && elapsedTimeMs >= dissolveStartMs) {
                dissolveNotified = true
                onDissolveStarted()
            }
        }
        if (!dissolveNotified) {
            onDissolveStarted()
        }
        onFinished()
    }

    // First 80ms: completely static 1:1 match with zero offset or ring alpha so handoff has zero flash
    val staticHoldMs = 80f
    val activeOrbitEndMs = 1550f
    val totalDurationMs = 1900f

    // Normalized active phase (80ms -> 1550ms)
    val rawActiveProgress = if (elapsedTimeMs <= staticHoldMs) {
        0f
    } else {
        ((elapsedTimeMs - staticHoldMs) / (activeOrbitEndMs - staticHoldMs)).coerceIn(0f, 1f)
    }

    val orbitPhase = CornerOrbitCubicEasing.transform(rawActiveProgress)
    val breakoutPhase = FastOutSlowInEasing.transform(rawActiveProgress)
    val breakoutEnvelope = sin(breakoutPhase * PI).toFloat().coerceIn(0f, 1f)

    // Dissolve phase (1550ms -> 1900ms)
    val rawDissolveProgress = if (elapsedTimeMs <= activeOrbitEndMs) {
        0f
    } else {
        ((elapsedTimeMs - activeOrbitEndMs) / (totalDurationMs - activeOrbitEndMs)).coerceIn(0f, 1f)
    }
    val dissolvePhase = FastOutSlowInEasing.transform(rawDissolveProgress)
    val overlayAlpha = (1f - dissolvePhase).coerceIn(0f, 1f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = overlayAlpha
                clip = false
            }
            .background(Color(0xFF000000))
            .pointerInput(Unit) {
                detectTapGestures { /* Absorb touches during startup animation */ }
            }
            .testTag("onyx_precision_splash_overlay")
    ) {
        Canvas(
            modifier = Modifier
                .size(width = canvasWidthDp, height = canvasHeightDp)
                .graphicsLayer {
                    translationX = systemSplashCenterXOffsetPx
                    translationY = systemSplashCenterYOffsetPx
                    clip = false
                }
        ) {
            val canvasCenter = Offset(size.width / 2f, size.height / 2f)
            val iconW = size.width / 1.55f
            val iconH = size.height / 1.55f
            val iconTopLeft = Offset(canvasCenter.x - iconW / 2f, canvasCenter.y - iconH / 2f)
            val iconMin = minOf(iconW, iconH)

            // 108dp adaptive icon coordinate unit `u`
            val u = iconMin / 108f

            // Exact squircle bounds in the 108dp viewport: left = 20*u, top = 20*u, size = 68*u, corner = 16*u
            val squircleSize = 68f * u
            val squircleCorner = 16f * u
            val squircleTopLeft = Offset(
                x = canvasCenter.x - squircleSize / 2f,
                y = canvasCenter.y - squircleSize / 2f
            )

            // =========================================================================
            // 1. UNCLIPPED CLASSY CORNER-ROTATING SQUIRCLE RINGS AROUND LOGO CORNERS
            // =========================================================================
            if (elapsedTimeMs > staticHoldMs && rawDissolveProgress < 0.99f) {
                // Smooth fade-in and gentle convergence at 1550ms
                val ringAlphaEnvelope = sin(orbitPhase * PI).toFloat().coerceIn(0f, 1f)
                val convergenceFactor = sin(rawActiveProgress * PI).toFloat().coerceIn(0f, 1f)

                // Ring 1: Primary Corner-Orbiting Squircle Ring
                // ringSize = squircleSize + 10.dp (converging cleanly toward squircleSize at 1550ms), cornerRadius = 26%
                val ring1ExpandPx = 10.dp.toPx() * (0.25f + 0.75f * convergenceFactor)
                val ring1Size = squircleSize + ring1ExpandPx
                val ring1Corner = ring1Size * 0.26f
                val ring1RotationDeg = 180f * orbitPhase
                val ring1TopLeft = Offset(
                    x = canvasCenter.x - ring1Size / 2f,
                    y = canvasCenter.y - ring1Size / 2f
                )

                // Corner-focused metallic SweepGradient:
                // Transparent along the flat mid-sides (0.0, 0.25, 0.50, 0.75, 1.0) and gleaming
                // platinum/silver (#E8ECF4 -> #FFFFFF) concentrated on the 4 rounded corners (0.125, 0.375, 0.625, 0.875)
                val cTrans = Color.Transparent
                val cSilver = Color(0xFFE8ECF4).copy(alpha = 0.78f * ringAlphaEnvelope)
                val cPlat = Color(0xFFFFFFFF).copy(alpha = 0.96f * ringAlphaEnvelope)

                withTransform({
                    rotate(degrees = ring1RotationDeg, pivot = canvasCenter)
                }) {
                    drawRoundRect(
                        brush = Brush.sweepGradient(
                            0.000f to cTrans,
                            0.065f to cSilver,
                            0.125f to cPlat,
                            0.185f to cSilver,
                            0.250f to cTrans,
                            0.315f to cSilver,
                            0.375f to cPlat,
                            0.435f to cSilver,
                            0.500f to cTrans,
                            0.565f to cSilver,
                            0.625f to cPlat,
                            0.685f to cSilver,
                            0.750f to cTrans,
                            0.815f to cSilver,
                            0.875f to cPlat,
                            0.935f to cSilver,
                            1.000f to cTrans,
                            center = canvasCenter
                        ),
                        topLeft = ring1TopLeft,
                        size = Size(ring1Size, ring1Size),
                        cornerRadius = CornerRadius(ring1Corner, ring1Corner),
                        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Ring 2: Secondary subtle outer squircle corner hairline
                // ringSize = squircleSize + 18.dp (converging into main squircle border at 1550ms), 0.9.dp stroke, alpha = 0.45f
                // Rotating counter-clockwise (0° -> -90°)
                val ring2ExpandPx = 18.dp.toPx() * convergenceFactor
                val ring2Size = squircleSize + ring2ExpandPx
                val ring2Corner = ring2Size * 0.26f
                val ring2RotationDeg = -90f * orbitPhase
                val ring2TopLeft = Offset(
                    x = canvasCenter.x - ring2Size / 2f,
                    y = canvasCenter.y - ring2Size / 2f
                )
                val cOuterCorner = Color(0xFFE8ECF4).copy(alpha = 0.45f * ringAlphaEnvelope)
                val cOuterMid = Color(0xFF9EA4B0).copy(alpha = 0.14f * ringAlphaEnvelope)

                withTransform({
                    rotate(degrees = ring2RotationDeg, pivot = canvasCenter)
                }) {
                    drawRoundRect(
                        brush = Brush.sweepGradient(
                            0.000f to cTrans,
                            0.075f to cOuterMid,
                            0.125f to cOuterCorner,
                            0.175f to cOuterMid,
                            0.250f to cTrans,
                            0.325f to cOuterMid,
                            0.375f to cOuterCorner,
                            0.425f to cOuterMid,
                            0.500f to cTrans,
                            0.575f to cOuterMid,
                            0.625f to cOuterCorner,
                            0.675f to cOuterMid,
                            0.750f to cTrans,
                            0.825f to cOuterMid,
                            0.875f to cOuterCorner,
                            0.925f to cOuterMid,
                            1.000f to cTrans,
                            center = canvasCenter
                        ),
                        topLeft = ring2TopLeft,
                        size = Size(ring2Size, ring2Size),
                        cornerRadius = CornerRadius(ring2Corner, ring2Corner),
                        style = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // =========================================================================
            // 2. LAYER 1: 100% STATIONARY DARK CHARCOAL SQUIRCLE BASE (offset = 0.dp)
            //    Never splits, shifts, or moves!
            // =========================================================================
            withTransform({
                translate(left = iconTopLeft.x, top = iconTopLeft.y)
            }) {
                // Draw the stationary base icon at 0.dp offset so its outer squircle and border are 1:1 with system splash
                drawExactIconSource(
                    capturedIconBitmap = capturedIconBitmap,
                    fallbackPainter = fallbackPainter,
                    targetWidth = iconW,
                    targetHeight = iconH
                )
            }

            // Also reinforce the stationary dark charcoal squircle border & fill the inner emblem circle
            // strictly with the dark squircle base color (Color(0xFF1B1D22)) when the white logo parts,
            // so the seam behind the parting white 'O' and Play triangle is NEVER white!
            if (breakoutEnvelope > 0.001f) {
                // Inner circular emblem mask radius = iconVisibleSize * 0.34f (strictly inside the 68*u stationary squircle)
                val innerEmblemRadius = iconMin * 0.255f
                val innerEmblemMaskPath = Path().apply {
                    addOval(
                        Rect(
                            center = canvasCenter,
                            radius = innerEmblemRadius
                        )
                    )
                }

                // Cover ONLY the inner emblem zone on the stationary dark squircle with the exact dark charcoal base
                // Color(0xFF1B1D22) -> Color(0xFF0E1013) so the stationary squircle box stays 100% solid and unbroken
                clipPath(innerEmblemMaskPath) {
                    drawRoundRect(
                        color = Color(0xFF1B1D22),
                        topLeft = squircleTopLeft,
                        size = Size(squircleSize, squircleSize),
                        cornerRadius = CornerRadius(squircleCorner, squircleCorner)
                    )
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            0.00f to Color(0xFF1B1D22),
                            0.55f to Color(0xFF121418),
                            1.00f to Color(0xFF0C0E11),
                            start = squircleTopLeft,
                            end = Offset(squircleTopLeft.x + squircleSize, squircleTopLeft.y + squircleSize)
                        ),
                        topLeft = squircleTopLeft,
                        size = Size(squircleSize, squircleSize),
                        cornerRadius = CornerRadius(squircleCorner, squircleCorner)
                    )
                }

                // Stationary subtle squircle rim border (Color(0xFF2E323B)) at 0.dp offset
                drawRoundRect(
                    color = Color(0xFF2E323B),
                    topLeft = Offset(squircleTopLeft.x + 0.6f * u, squircleTopLeft.y + 0.6f * u),
                    size = Size(squircleSize - 1.2f * u, squircleSize - 1.2f * u),
                    cornerRadius = CornerRadius(15.4f * u, 15.4f * u),
                    style = Stroke(width = 1.2f * u)
                )

                // =========================================================================
                // 3. LAYER 2: INNER WHITE 'O' & PLAY TRIANGLE BREAKOUT ONLY
                //    Strictly clipped to the inner emblem mask (inside the stationary dark squircle)
                //    Play triangle glides +5.dp right, 'O' arcs glide -2.5.dp left -> 0.dp
                // =========================================================================
                val playOffsetX = 5.0.dp.toPx() * breakoutEnvelope
                val oArcOffsetX = -2.5.dp.toPx() * breakoutEnvelope
                val topOArcOffsetY = -1.8.dp.toPx() * breakoutEnvelope
                val bottomOArcOffsetY = 1.8.dp.toPx() * breakoutEnvelope

                withTransform({
                    translate(left = iconTopLeft.x, top = iconTopLeft.y)
                }) {
                    // Local inner emblem mask in icon (0..iconW, 0..iconH) coordinates:
                    // Radius = iconMin * 0.255f (27.54*u in 108dp coords, which encloses the entire white 'O' & Play triangle
                    // from 28.6..78.8 while staying 100% inside the 20..88 dark squircle box!)
                    val localIconCenter = Offset(iconW / 2f, iconH / 2f)
                    val localEmblemMask = Path().apply {
                        addOval(
                            Rect(
                                center = localIconCenter,
                                radius = iconMin * 0.255f
                            )
                        )
                    }

                    // 3 Facet sub-paths strictly inside the inner emblem area:
                    // Facet 1: RightPlayTriangle (the center-right white Play prism)
                    val rightPlayTriangleClip = Path().apply {
                        moveTo(51.5f * u, 37.5f * u)
                        lineTo(82.5f * u, 54.0f * u)
                        lineTo(51.5f * u, 70.5f * u)
                        close()
                    }

                    // Facet 2: TopLeftOArc (upper half of the white 'O' outside the Play triangle)
                    val topLeftOArcClip = Path().apply {
                        moveTo(24.0f * u, 24.0f * u)
                        lineTo(82.0f * u, 24.0f * u)
                        lineTo(82.0f * u, 52.0f * u)
                        lineTo(51.5f * u, 37.5f * u)
                        lineTo(51.5f * u, 54.0f * u)
                        lineTo(24.0f * u, 54.0f * u)
                        close()
                    }

                    // Facet 3: BottomLeftOArc (lower half of the white 'O' outside the Play triangle)
                    val bottomLeftOArcClip = Path().apply {
                        moveTo(24.0f * u, 54.0f * u)
                        lineTo(51.5f * u, 54.0f * u)
                        lineTo(51.5f * u, 70.5f * u)
                        lineTo(82.0f * u, 56.0f * u)
                        lineTo(82.0f * u, 84.0f * u)
                        lineTo(24.0f * u, 84.0f * u)
                        close()
                    }

                    // Draw Moving Top-Left 'O' Arc (strictly inside localEmblemMask)
                    withTransform({
                        translate(left = oArcOffsetX, top = topOArcOffsetY)
                    }) {
                        clipPath(localEmblemMask) {
                            clipPath(topLeftOArcClip) {
                                drawExactIconSource(
                                    capturedIconBitmap = capturedIconBitmap,
                                    fallbackPainter = fallbackPainter,
                                    targetWidth = iconW,
                                    targetHeight = iconH
                                )
                            }
                        }
                    }

                    // Draw Moving Bottom-Left 'O' Arc (strictly inside localEmblemMask)
                    withTransform({
                        translate(left = oArcOffsetX, top = bottomOArcOffsetY)
                    }) {
                        clipPath(localEmblemMask) {
                            clipPath(bottomLeftOArcClip) {
                                drawExactIconSource(
                                    capturedIconBitmap = capturedIconBitmap,
                                    fallbackPainter = fallbackPainter,
                                    targetWidth = iconW,
                                    targetHeight = iconH
                                )
                            }
                        }
                    }

                    // Draw Moving Right White Play Triangle (strictly inside localEmblemMask)
                    withTransform({
                        translate(left = playOffsetX, top = 0f)
                    }) {
                        clipPath(localEmblemMask) {
                            clipPath(rightPlayTriangleClip) {
                                drawExactIconSource(
                                    capturedIconBitmap = capturedIconBitmap,
                                    fallbackPainter = fallbackPainter,
                                    targetWidth = iconW,
                                    targetHeight = iconH
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawExactIconSource(
    capturedIconBitmap: ImageBitmap?,
    fallbackPainter: Painter,
    targetWidth: Float = size.width,
    targetHeight: Float = size.height
) {
    if (capturedIconBitmap != null) {
        drawImage(
            image = capturedIconBitmap,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(capturedIconBitmap.width, capturedIconBitmap.height),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(targetWidth.roundToInt(), targetHeight.roundToInt())
        )
    } else {
        with(fallbackPainter) {
            draw(size = Size(targetWidth, targetHeight))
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
