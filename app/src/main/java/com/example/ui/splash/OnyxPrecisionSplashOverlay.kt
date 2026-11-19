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
 * Point 1: Unified 0.6x (`1900ms`) Startup Animation on Every Single Launch:
 * 1. One Unconditional Animation Pipeline:
 *    - Runs identically from `progress = 0f` to `1f` (`1900ms`) on every launch with zero first-install vs cached branching.
 * 2. Stationary Dark Squircle & Untouched White 'O' + Play-Triangle Shadow-Seam Breakout ONLY:
 *    - The entire dark charcoal squircle box AND the entire white 'O' remain 100% stationary, whole, and untouched.
 *    - ONLY the right-side Play Triangle + its narrow angled bevel inside `PlayWedgePath` translates smoothly along X
 *      (`0.dp -> +7.dp -> 0.dp` via smooth sine curve over `1500ms`) with a subtle metallic diagonal shadow-edge sheen,
 *      while the narrow Play cavity beneath it is seamlessly filled with dark charcoal (`#1B1D22` / `#101216`) — zero artifact!
 * 3. Always-Visible Corner-Spinning Squircle Rings Around the Outer Corners:
 *    - Drawn in an unclipped outer layer ON TOP of the icon layer and strictly outside the visible dark squircle perimeter
 *      (`ring1Size = visibleSquircleSize + 14.dp`, `ring2Size = visibleSquircleSize + 24.dp`, `cornerRadius = 28%` of ring size)
 *      so `capturedIconBitmap` can NEVER cover or hide them on subsequent launches.
 *    - `SweepGradient` stroke (`2.2.dp` inner / `1.1.dp` outer hairline) where flat mid-sides fade to `Color.Transparent`
 *      and the 4 corners gleam in bright platinum/silver (`#FFFFFF` -> `#C8D0E0`), rotating `0° -> 180°` CW and `0° -> -120°` CCW.
 */
@Composable
fun OnyxKineticSplashOverlay(
    capturedIconBitmap: ImageBitmap? = null,
    exactIconWidthPx: Int = 0,
    exactIconHeightPx: Int = 0,
    systemSplashIconSizePx: Int = exactIconWidthPx,
    systemSplashCenterXOffsetPx: Float = 0f,
    systemSplashCenterYOffsetPx: Float = 0f,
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

    // Generous unclipped Canvas so outer corner rings (+24.dp rotated 45°) never clip at any density
    val canvasScaleFactor = 1.72f
    val canvasWidthDp = iconVisibleSizeDp * canvasScaleFactor
    val canvasHeightDp = iconHeightDp * canvasScaleFactor

    val fallbackPainter: Painter = painterResource(id = R.drawable.ic_launcher_foreground)

    // Master elapsed time in ms (0f .. 1900f) — always runs identically on every launch
    var elapsedTimeMs by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        // Hold 1 frame at progress = 0f for 1:1 pixel-locked handoff from system splash
        withFrameNanos { }

        val totalDurationMs = 1900f
        val dissolveStartMs = 1580f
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

    // First 60ms: static 1:1 pixel-locked match with zero opening flash
    val staticHoldMs = 60f
    // Active motion spans 1500ms (60ms -> 1560ms)
    val activeMotionEndMs = 1560f
    val totalDurationMs = 1900f

    val rawActiveProgress = if (elapsedTimeMs <= staticHoldMs) {
        0f
    } else {
        ((elapsedTimeMs - staticHoldMs) / (activeMotionEndMs - staticHoldMs)).coerceIn(0f, 1f)
    }

    val orbitPhase = CornerOrbitCubicEasing.transform(rawActiveProgress)
    val breakoutPhase = FastOutSlowInEasing.transform(rawActiveProgress)
    val breakoutEnvelope = sin(breakoutPhase * PI).toFloat().coerceIn(0f, 1f)

    // Smooth dissolve (1560ms -> 1900ms) into the Home screen
    val rawDissolveProgress = if (elapsedTimeMs <= activeMotionEndMs) {
        0f
    } else {
        ((elapsedTimeMs - activeMotionEndMs) / (totalDurationMs - activeMotionEndMs)).coerceIn(0f, 1f)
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
            val iconW = size.width / canvasScaleFactor
            val iconH = size.height / canvasScaleFactor
            val iconTopLeft = Offset(canvasCenter.x - iconW / 2f, canvasCenter.y - iconH / 2f)
            val iconMin = minOf(iconW, iconH)

            // 108dp adaptive icon coordinate unit `u`
            val u = iconMin / 108f

            // Exact visible dark squircle perimeter in the 108dp viewport: 20..88 => 68*u
            val visibleSquircleSize = 68f * u
            val squircleTopLeft = Offset(
                x = canvasCenter.x - visibleSquircleSize / 2f,
                y = canvasCenter.y - visibleSquircleSize / 2f
            )

            // =========================================================================
            // 1. STATIONARY BASE ICON (Dark Charcoal Squircle + Entire White 'O' Untouched)
            // =========================================================================
            withTransform({
                translate(left = iconTopLeft.x, top = iconTopLeft.y)
            }) {
                drawExactIconSource(
                    capturedIconBitmap = capturedIconBitmap,
                    fallbackPainter = fallbackPainter,
                    targetWidth = iconW,
                    targetHeight = iconH
                )
            }

            // =========================================================================
            // 2. PLAY-TRIANGLE SHADOW-SEAM BREAKOUT ONLY (Zero 'O' Slicing or Inner Circle!)
            //    Follows the exact natural diagonal shadow seams of the Onyx vector logo:
            //    - Play triangle path in 108dp viewport: (54.0, 39.6) -> (78.8, 54.0) -> (54.0, 68.4)
            //    - Strictly clears the Left 'O' arc (max x = 53.6), Upper-Right 'O' wedge, & Lower-Right 'O' wedge!
            // =========================================================================
            if (breakoutEnvelope > 0.001f) {
                val playOffsetX = 7.0.dp.toPx() * breakoutEnvelope

                withTransform({
                    translate(left = iconTopLeft.x, top = iconTopLeft.y)
                }) {
                    // Clean triangular wedge clip polygon strictly enclosing ONLY the Play triangle + narrow bevel
                    val playWedgePath = Path().apply {
                        moveTo(53.8f * u, 38.6f * u)
                        lineTo(80.6f * u, 54.0f * u)
                        lineTo(53.8f * u, 69.2f * u)
                        close()
                    }

                    // Seamless dark charcoal cavity cover strictly inside PlayWedgePath (zero outline/border!)
                    drawPath(
                        path = playWedgePath,
                        brush = Brush.linearGradient(
                            0.00f to Color(0xFF141619),
                            0.55f to Color(0xFF0E1013),
                            1.00f to Color(0xFF0A0B0D),
                            start = Offset(20f * u, 20f * u),
                            end = Offset(88f * u, 88f * u)
                        )
                    )

                    // Subtle recessed shadow-seam sheen inside the revealed diagonal cavity
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF2E323B).copy(alpha = 0.45f * breakoutEnvelope),
                                Color(0xFF565C66).copy(alpha = 0.25f * breakoutEnvelope),
                                Color.Transparent
                            ),
                            start = Offset(53.8f * u, 38.6f * u),
                            end = Offset(80.6f * u, 54.0f * u)
                        ),
                        start = Offset(53.8f * u, 38.8f * u),
                        end = Offset(79.6f * u, 54.0f * u),
                        strokeWidth = 1.1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF2E323B).copy(alpha = 0.45f * breakoutEnvelope),
                                Color(0xFF565C66).copy(alpha = 0.25f * breakoutEnvelope),
                                Color.Transparent
                            ),
                            start = Offset(53.8f * u, 69.2f * u),
                            end = Offset(80.6f * u, 54.0f * u)
                        ),
                        start = Offset(53.8f * u, 69.0f * u),
                        end = Offset(79.6f * u, 54.0f * u),
                        strokeWidth = 1.1.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    // Translate ONLY the clipped PlayWedgePath smoothly along X (0.dp -> +7.dp -> 0.dp)
                    withTransform({
                        translate(left = playOffsetX, top = 0f)
                    }) {
                        clipPath(playWedgePath) {
                            drawExactIconSource(
                                capturedIconBitmap = capturedIconBitmap,
                                fallbackPainter = fallbackPainter,
                                targetWidth = iconW,
                                targetHeight = iconH
                            )
                        }
                        // Subtle metallic bevel-edge glint along the moving Play prism's upper & lower diagonal edges
                        drawLine(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.42f * breakoutEnvelope),
                                    Color(0xFFC8D0E0).copy(alpha = 0.14f * breakoutEnvelope)
                                ),
                                start = Offset(54.0f * u, 39.6f * u),
                                end = Offset(78.8f * u, 54.0f * u)
                            ),
                            start = Offset(54.0f * u, 39.6f * u),
                            end = Offset(78.8f * u, 54.0f * u),
                            strokeWidth = 0.9.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            // =========================================================================
            // 3. ALWAYS-VISIBLE CORNER-SPINNING SQUIRCLE RINGS (ON TOP & STRICTLY OUTSIDE)
            //    Drawn AFTER the icon layer so capturedIconBitmap NEVER covers or hides them!
            // =========================================================================
            if (elapsedTimeMs > staticHoldMs && rawDissolveProgress < 0.99f) {
                // Smooth fade-in on launch & crisp sustain through the rotation before gentle dissolve
                val fadeInFactor = ((rawActiveProgress / 0.14f).coerceIn(0f, 1f))
                val fadeOutFactor = ((1f - ((rawActiveProgress - 0.86f) / 0.14f)).coerceIn(0f, 1f))
                val ringAlphaEnvelope = (fadeInFactor * fadeOutFactor).coerceIn(0f, 1f)

                val cTrans = Color.Transparent

                // Ring 1: Primary Inner Corner-Spinning Squircle Ring
                // ring1Size = visibleSquircleSize + 14.dp, cornerRadius = 28% of ring size, 2.2.dp stroke
                // Rotates smoothly 0° -> 180° clockwise
                val ring1Size = visibleSquircleSize + 14.dp.toPx()
                val ring1Corner = ring1Size * 0.28f
                val ring1RotationDeg = 180f * orbitPhase
                val ring1TopLeft = Offset(
                    x = canvasCenter.x - ring1Size / 2f,
                    y = canvasCenter.y - ring1Size / 2f
                )
                val cSilver1 = Color(0xFFC8D0E0).copy(alpha = 0.82f * ringAlphaEnvelope)
                val cPlat1 = Color(0xFFFFFFFF).copy(alpha = 0.98f * ringAlphaEnvelope)

                withTransform({
                    rotate(degrees = ring1RotationDeg, pivot = canvasCenter)
                }) {
                    drawRoundRect(
                        brush = Brush.sweepGradient(
                            0.000f to cTrans,
                            0.060f to cSilver1,
                            0.125f to cPlat1,
                            0.190f to cSilver1,
                            0.250f to cTrans,
                            0.310f to cSilver1,
                            0.375f to cPlat1,
                            0.440f to cSilver1,
                            0.500f to cTrans,
                            0.560f to cSilver1,
                            0.625f to cPlat1,
                            0.690f to cSilver1,
                            0.750f to cTrans,
                            0.810f to cSilver1,
                            0.875f to cPlat1,
                            0.940f to cSilver1,
                            1.000f to cTrans,
                            center = canvasCenter
                        ),
                        topLeft = ring1TopLeft,
                        size = Size(ring1Size, ring1Size),
                        cornerRadius = CornerRadius(ring1Corner, ring1Corner),
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Ring 2: Secondary Outer Hairline Corner-Spinning Squircle Ring
                // ring2Size = visibleSquircleSize + 24.dp, cornerRadius = 28% of ring size, 1.1.dp stroke
                // Rotates smoothly 0° -> -120° counter-clockwise
                val ring2Size = visibleSquircleSize + 24.dp.toPx()
                val ring2Corner = ring2Size * 0.28f
                val ring2RotationDeg = -120f * orbitPhase
                val ring2TopLeft = Offset(
                    x = canvasCenter.x - ring2Size / 2f,
                    y = canvasCenter.y - ring2Size / 2f
                )
                val cOuterCorner = Color(0xFFFFFFFF).copy(alpha = 0.56f * ringAlphaEnvelope)
                val cOuterMid = Color(0xFFC8D0E0).copy(alpha = 0.22f * ringAlphaEnvelope)

                withTransform({
                    rotate(degrees = ring2RotationDeg, pivot = canvasCenter)
                }) {
                    drawRoundRect(
                        brush = Brush.sweepGradient(
                            0.000f to cTrans,
                            0.068f to cOuterMid,
                            0.125f to cOuterCorner,
                            0.182f to cOuterMid,
                            0.250f to cTrans,
                            0.318f to cOuterMid,
                            0.375f to cOuterCorner,
                            0.432f to cOuterMid,
                            0.500f to cTrans,
                            0.568f to cOuterMid,
                            0.625f to cOuterCorner,
                            0.682f to cOuterMid,
                            0.750f to cTrans,
                            0.818f to cOuterMid,
                            0.875f to cOuterCorner,
                            0.932f to cOuterMid,
                            1.000f to cTrans,
                            center = canvasCenter
                        ),
                        topLeft = ring2TopLeft,
                        size = Size(ring2Size, ring2Size),
                        cornerRadius = CornerRadius(ring2Corner, ring2Corner),
                        style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round)
                    )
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
