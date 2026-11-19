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
import androidx.compose.runtime.mutableStateOf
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
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val RingOrbitEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)
private val TapRippleEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/**
 * Seamless 1900ms (0.6x) Startup Animation:
 * 1. Exact 1:1 Handoff (Zero Opening Flash / Size Jump):
 *    - Renders the exact captured `splashScreenView.iconView` bitmap at `exactIconWidthPx × exactIconHeightPx`
 *      (`scale = 1.0f`, `alpha = 1.0f`, `rotationY = 0f`) over `#000000` black.
 * 2. Exact Same-Size Perimeter-Hugging Rotating Squircle Ring (`0ms – 1550ms`, drawn strictly BEHIND icon):
 *    - `ringSize = visibleSquircleSize * 1.02f`, `cornerRadius = ringSize * 0.26f`.
 *    - Rotates clockwise `0° -> 360°` using `CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)`.
 *    - Single luminous directional comet `SweepGradient` (`1.6.dp` core stroke + `3.5.dp` `alpha = 0.18f` glow).
 *    - Fades in `0ms – 200ms`, fades out `1400ms – 1580ms`.
 * 3. Isolated Play-Triangle-Only Tactile Tap (`700ms – 1220ms`, drawn strictly ABOVE icon):
 *    - Dark charcoal squircle and entire white `'O'` remain 100% motionless.
 *    - Isolates ONLY the inner white Play triangle: presses down (`1.0f -> 0.85f` over `700ms – 860ms`)
 *      revealing a recessed dark socket (`#14161B`), springs back (`0.85f -> 1.04f -> 1.0f` over `860ms – 1140ms`),
 *      and emits a crisp circular platinum touch ripple at `850ms` centered on the Play triangle centroid.
 * 4. Smooth Dissolve (`1580ms – 1900ms`):
 *    - Dissolves (`alpha 1f -> 0f`, `scale 1.0f -> 1.04f`) cleanly into the Home screen.
 */
@Composable
fun OnyxKineticSplashOverlay(
    capturedIconBitmap: ImageBitmap? = null,
    exactIconWidthPx: Int = 0,
    exactIconHeightPx: Int = 0,
    systemSplashIconSizePx: Int = exactIconWidthPx,
    systemSplashCenterXOffsetPx: Float = 0f,
    systemSplashCenterYOffsetPx: Float = 0f,
    isReadyToAnimate: Boolean = true,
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

    // Unclipped outer ring container >= visibleSquircleSize * 1.55f and >= full icon bounds
    val visibleSquircleRatio = 68f / 108f
    val ringCanvasSizeDp = maxOf(
        maxOf(iconVisibleSizeDp, iconHeightDp),
        minOf(iconVisibleSizeDp, iconHeightDp) * visibleSquircleRatio * 1.55f
    )

    val fallbackPainter: Painter = painterResource(id = R.drawable.ic_launcher_foreground)

    // Safety release in case an OEM skips setOnExitAnimationListener on Android 12+
    var fallbackGateReleased by remember { mutableStateOf(isReadyToAnimate) }
    LaunchedEffect(isReadyToAnimate) {
        if (isReadyToAnimate) {
            fallbackGateReleased = true
        } else {
            delay(260L)
            fallbackGateReleased = true
        }
    }
    val effectiveReady = isReadyToAnimate || fallbackGateReleased

    // Master elapsed time in ms (0f .. 1900f) — unconditional pipeline on every launch
    var elapsedTimeMs by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(effectiveReady) {
        if (!effectiveReady) return@LaunchedEffect

        // Hold 1 exact frame at elapsedTimeMs = 0f for pixel-locked 1:1 OS splash handoff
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

    val ringOrbitEndMs = 1550f
    val ringFadeOutStartMs = 1400f
    val ringFadeOutEndMs = 1580f
    val dissolveStartMs = 1580f
    val totalDurationMs = 1900f

    // 1. Same-Size Perimeter-Hugging Rotating Squircle Ring (0ms -> 1550ms rotation, 0->200ms in, 1400->1580ms out)
    val rawOrbitProgress = (elapsedTimeMs / ringOrbitEndMs).coerceIn(0f, 1f)
    val orbitAngleDeg = 360f * RingOrbitEasing.transform(rawOrbitProgress)
    val ringFadeIn = (elapsedTimeMs / 200f).coerceIn(0f, 1f)
    val ringFadeOut = if (elapsedTimeMs <= ringFadeOutStartMs) {
        1f
    } else {
        (1f - ((elapsedTimeMs - ringFadeOutStartMs) / (ringFadeOutEndMs - ringFadeOutStartMs))).coerceIn(0f, 1f)
    }
    val ringAlphaEnvelope = (ringFadeIn * ringFadeOut).coerceIn(0f, 1f)

    // 2. Isolated Play-Triangle-Only Tactile Tap (700ms -> 1220ms)
    //    700-860ms Press Down: playScale 1.0f -> 0.85f (FastOutSlowInEasing), pressDepth 0f -> 1f
    //    860-1140ms Spring Release: playScale 0.85f -> 1.04f -> 1.0f, pressDepth 1f -> 0f
    val (playScale, pressDepth) = when {
        elapsedTimeMs < 700f || elapsedTimeMs > 1140f -> 1.0f to 0f
        elapsedTimeMs <= 860f -> {
            val t = FastOutSlowInEasing.transform(((elapsedTimeMs - 700f) / 160f).coerceIn(0f, 1f))
            (1.0f - 0.15f * t) to t
        }
        elapsedTimeMs <= 1010f -> {
            val t = FastOutSlowInEasing.transform(((elapsedTimeMs - 860f) / 150f).coerceIn(0f, 1f))
            (0.85f + 0.19f * t) to (1f - t)
        }
        else -> {
            val t = FastOutSlowInEasing.transform(((elapsedTimeMs - 1010f) / 130f).coerceIn(0f, 1f))
            (1.04f - 0.04f * t) to 0f
        }
    }
    val isPlayTapMotionActive = elapsedTimeMs in 700f..1140f

    // Circular platinum touch ripple emitted at 850ms centered on playCentroid (850ms -> 1220ms)
    val rippleStartMs = 850f
    val rippleDurationMs = 370f
    val rippleRawProgress = ((elapsedTimeMs - rippleStartMs) / rippleDurationMs).coerceIn(0f, 1f)
    val isRippleActive = elapsedTimeMs in rippleStartMs..(rippleStartMs + rippleDurationMs)
    val ripplePhase = TapRippleEasing.transform(rippleRawProgress)

    // 3. Smooth Dissolve (1580ms -> 1900ms): alpha 1f -> 0f, scale 1.0f -> 1.04f
    val rawDissolveProgress = if (elapsedTimeMs <= dissolveStartMs) {
        0f
    } else {
        ((elapsedTimeMs - dissolveStartMs) / (totalDurationMs - dissolveStartMs)).coerceIn(0f, 1f)
    }
    val dissolvePhase = FastOutSlowInEasing.transform(rawDissolveProgress)
    val overlayAlpha = (1f - dissolvePhase).coerceIn(0f, 1f)
    val dissolveScale = 1.0f + 0.04f * dissolvePhase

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
        if (effectiveReady) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(ringCanvasSizeDp)
                    .graphicsLayer {
                        translationX = systemSplashCenterXOffsetPx
                        translationY = systemSplashCenterYOffsetPx
                        scaleX = dissolveScale
                        scaleY = dissolveScale
                        clip = false
                    }
            ) {
                // LAYER 0 (STRICTLY BEHIND ICON): Exact Same-Size Perimeter-Hugging Rotating Squircle Ring
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { clip = false }
                ) {
                    if (ringAlphaEnvelope > 0.002f) {
                        val iconMinPx = minOf(iconVisibleSizeDp.toPx(), iconHeightDp.toPx())
                        val visibleSquircleSize = iconMinPx * visibleSquircleRatio
                        val ringSize = visibleSquircleSize * 1.02f
                        val cornerRadiusPx = ringSize * 0.26f
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val topLeft = Offset(
                            x = center.x - ringSize / 2f,
                            y = center.y - ringSize / 2f
                        )

                        val cometColors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            Color(0x33B8C0CE).copy(alpha = 0.20f * ringAlphaEnvelope),
                            Color(0xB3DCE2EC).copy(alpha = 0.70f * ringAlphaEnvelope),
                            Color(0xFFFFFFFF).copy(alpha = 1.00f * ringAlphaEnvelope),
                            Color(0x66C8D0DE).copy(alpha = 0.40f * ringAlphaEnvelope),
                            Color.Transparent
                        )
                        val glowColors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            Color(0x33B8C0CE).copy(alpha = 0.20f * 0.18f * ringAlphaEnvelope),
                            Color(0xB3DCE2EC).copy(alpha = 0.70f * 0.18f * ringAlphaEnvelope),
                            Color(0xFFFFFFFF).copy(alpha = 0.18f * ringAlphaEnvelope),
                            Color(0x66C8D0DE).copy(alpha = 0.40f * 0.18f * ringAlphaEnvelope),
                            Color.Transparent
                        )

                        withTransform({
                            rotate(degrees = orbitAngleDeg, pivot = center)
                        }) {
                            // Subtle 3.5dp soft outer glow pass (alpha = 0.18f)
                            drawRoundRect(
                                brush = Brush.sweepGradient(colors = glowColors, center = center),
                                topLeft = topLeft,
                                size = Size(ringSize, ringSize),
                                cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                            )
                            // Crisp 1.6dp luminous directional comet stroke
                            drawRoundRect(
                                brush = Brush.sweepGradient(colors = cometColors, center = center),
                                topLeft = topLeft,
                                size = Size(ringSize, ringSize),
                                cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }
                }

                // LAYER 1 (MIDDLE, 100% MOTIONLESS): Exact 1:1 Captured OS Splash Icon
                Canvas(
                    modifier = Modifier
                        .size(width = iconVisibleSizeDp, height = iconHeightDp)
                        .graphicsLayer {
                            scaleX = 1.0f
                            scaleY = 1.0f
                            rotationY = 0f
                            alpha = 1.0f
                            clip = false
                        }
                ) {
                    drawExactIconSource(
                        capturedIconBitmap = capturedIconBitmap,
                        fallbackPainter = fallbackPainter,
                        targetWidth = size.width,
                        targetHeight = size.height
                    )
                }

                // LAYER 2 (STRICTLY ABOVE ICON): Isolated Play-Triangle-Only Tactile Tap & Ripple
                if (isPlayTapMotionActive || isRippleActive) {
                    Canvas(
                        modifier = Modifier
                            .size(width = iconVisibleSizeDp, height = iconHeightDp)
                            .graphicsLayer { clip = false }
                    ) {
                        val iconMin = minOf(size.width, size.height)
                        val unit = iconMin / 108f
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val visibleSquircleSize = iconMin * visibleSquircleRatio

                        // Exact forward-pointing white Play triangle from ic_launcher_foreground.xml
                        // M54.0,39.6 L78.8,54.0 L54.0,68.4 Z with tiny sub-unit feather to prevent edge halo
                        val leftEdgeX = cx - 0.15f * unit
                        val topY = cy - 14.7f * unit
                        val bottomY = cy + 14.7f * unit
                        val tipX = cx + 25.2f * unit
                        val playCentroid = Offset(cx + 8.27f * unit, cy)

                        val playTrianglePath = Path().apply {
                            moveTo(leftEdgeX, topY)
                            lineTo(tipX, cy)
                            lineTo(leftEdgeX, bottomY)
                            close()
                        }

                        if (isPlayTapMotionActive) {
                            // 1. Dark recessed socket underneath the depressing Play triangle
                            val socketAlpha = when {
                                playScale < 0.998f -> (pressDepth * 0.90f).coerceIn(0.45f, 0.96f)
                                else -> (pressDepth * 0.90f).coerceIn(0f, 0.90f)
                            }
                            if (socketAlpha > 0.005f) {
                                drawPath(
                                    path = playTrianglePath,
                                    color = Color(0xFF14161B).copy(alpha = socketAlpha)
                                )
                            }

                            // 2. Scale ONLY the clipped Play triangle around playCentroid
                            withTransform({
                                scale(
                                    scaleX = playScale,
                                    scaleY = playScale,
                                    pivot = playCentroid
                                )
                            }) {
                                clipPath(playTrianglePath) {
                                    drawExactIconSource(
                                        capturedIconBitmap = capturedIconBitmap,
                                        fallbackPainter = fallbackPainter,
                                        targetWidth = size.width,
                                        targetHeight = size.height
                                    )
                                    // Subtle press shadow tint during press-down
                                    if (pressDepth > 0.005f) {
                                        drawPath(
                                            path = playTrianglePath,
                                            color = Color.Black.copy(alpha = pressDepth * 0.14f)
                                        )
                                    }
                                }
                            }
                        }

                        // 3. Single crisp circular platinum touch ripple emitted at 850ms centered on playCentroid
                        if (isRippleActive) {
                            val startRadiusPx = 4.dp.toPx()
                            val endRadiusPx = (visibleSquircleSize * 0.24f).coerceAtLeast(startRadiusPx + 8.dp.toPx())
                            val rippleRadius = startRadiusPx + (endRadiusPx - startRadiusPx) * ripplePhase
                            val rippleStrokePx = 1.6.dp.toPx() * (1f - ripplePhase) + 0.5.dp.toPx() * ripplePhase
                            val rippleAlpha = (0.60f * (1f - ripplePhase)).coerceIn(0f, 0.60f)

                            if (rippleAlpha > 0.004f) {
                                drawCircle(
                                    color = Color(0xFFF4F7FC).copy(alpha = rippleAlpha),
                                    radius = rippleRadius,
                                    center = playCentroid,
                                    style = Stroke(width = rippleStrokePx)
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
