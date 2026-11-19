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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private val CornerOrbitCubicEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val TapPressEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
private val TapRippleEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/**
 * Point 2: Seamless 1900ms Startup Animation (Zero Flash / Zoom-In, Dual Counter-Rotating Squircle Rings,
 * & Subtle Play-Button Tactile Tap Effect):
 * 1. Exact 1:1 Handoff:
 *    - Waits for `splashScreen.setOnExitAnimationListener` handoff so Frame 0 already renders the captured
 *      `splashScreenView.iconView` bitmap at exact `exactIconWidthPx x exactIconHeightPx` (`scale = 1.0f`, `alpha = 1.0f`)
 *      with zero fallback flash or zoom-in pop.
 * 2. Zero Logo Slicing / Breakout:
 *    - The captured icon stays 100% intact and unbroken.
 *    - Dual counter-rotating platinum squircle orbital rings (`0° -> 180°` CW, `0° -> -120°` CCW) fade smoothly in
 *      over the first `220ms` (`0f -> 1f`) and orbit smoothly across `0ms – 1550ms`.
 * 3. Subtle Play-Button Tap Effect (`850ms – 1300ms`):
 *    - Tactile spring depression (`scale 1.0f -> 0.94f -> 1.02f -> 1.0f`, `rotationY 0f -> 5.5f -> 0f` with
 *      `cameraDistance = 12f * density`) plus a localized circular platinum touch ripple (`radius 0.dp -> iconW * 0.28f`,
 *      `strokeWidth 2.dp -> 0.5.dp`, `alpha 0.65f -> 0f`) and subtle radial sheen centered on `(playCenterX, playCenterY)`.
 * 4. Smooth Dissolve (`1550ms – 1900ms`):
 *    - Dissolves (`alpha 1f -> 0f`, `scale 1.0f -> 1.05f`) cleanly into the Home screen.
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

    val canvasScaleFactor = 1.72f
    val canvasWidthDp = iconVisibleSizeDp * canvasScaleFactor
    val canvasHeightDp = iconHeightDp * canvasScaleFactor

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

    // Master elapsed time in ms (0f .. 1900f) — runs identically on every launch once OS splash hands off
    var elapsedTimeMs by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(effectiveReady) {
        if (!effectiveReady) return@LaunchedEffect

        // Hold 1 exact frame at elapsedTimeMs = 0f for pixel-locked OS splash handoff
        withFrameNanos { }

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

    val activeOrbitEndMs = 1550f
    val totalDurationMs = 1900f

    // Orbital ring progress (0ms -> 1550ms)
    val rawOrbitProgress = (elapsedTimeMs / activeOrbitEndMs).coerceIn(0f, 1f)
    val orbitPhase = CornerOrbitCubicEasing.transform(rawOrbitProgress)

    // Smooth ring fade-in over the first 220ms (0f -> 1f) so nothing flashes abruptly at 0ms
    val ringFadeIn = (elapsedTimeMs / 220f).coerceIn(0f, 1f)
    val ringFadeOut = if (elapsedTimeMs <= 1360f) {
        1f
    } else {
        (1f - ((elapsedTimeMs - 1360f) / (activeOrbitEndMs - 1360f))).coerceIn(0f, 1f)
    }
    val ringAlphaEnvelope = (ringFadeIn * ringFadeOut).coerceIn(0f, 1f)

    // Subtle Tactile Play-Button Press Micro-Motion (850ms -> 1300ms):
    // scale: 1.0f -> 0.94f -> 1.02f -> 1.0f, rotationY: 0f -> 5.5f -> 0f
    val (tapScale, tapRotationY) = when {
        elapsedTimeMs < 850f || elapsedTimeMs > 1300f -> 1.0f to 0f
        elapsedTimeMs <= 945f -> {
            val t = TapPressEasing.transform(((elapsedTimeMs - 850f) / 95f).coerceIn(0f, 1f))
            (1.0f - 0.06f * t) to (5.5f * t)
        }
        elapsedTimeMs <= 1135f -> {
            val t = FastOutSlowInEasing.transform(((elapsedTimeMs - 945f) / 190f).coerceIn(0f, 1f))
            (0.94f + 0.08f * t) to (5.5f * (1f - t) - 0.6f * t)
        }
        else -> {
            val t = FastOutSlowInEasing.transform(((elapsedTimeMs - 1135f) / 165f).coerceIn(0f, 1f))
            (1.02f - 0.02f * t) to (-0.6f * (1f - t))
        }
    }

    // Localized Tap Ripple Ring & Touch Sheen originating at (playCenterX, playCenterY) starting at 900ms
    val rippleStartMs = 900f
    val rippleDurationMs = 420f
    val rippleRawProgress = ((elapsedTimeMs - rippleStartMs) / rippleDurationMs).coerceIn(0f, 1f)
    val isRippleActive = elapsedTimeMs >= rippleStartMs && elapsedTimeMs <= (rippleStartMs + rippleDurationMs)
    val ripplePhase = TapRippleEasing.transform(rippleRawProgress)
    val sheenEnvelope = if (isRippleActive) {
        sin(rippleRawProgress * PI).toFloat().coerceIn(0f, 1f)
    } else 0f

    // Phase 3 Dissolve (1550ms -> 1900ms): alpha 1f -> 0f, scale 1.0f -> 1.05f
    val rawDissolveProgress = if (elapsedTimeMs <= activeOrbitEndMs) {
        0f
    } else {
        ((elapsedTimeMs - activeOrbitEndMs) / (totalDurationMs - activeOrbitEndMs)).coerceIn(0f, 1f)
    }
    val dissolvePhase = FastOutSlowInEasing.transform(rawDissolveProgress)
    val overlayAlpha = (1f - dissolvePhase).coerceIn(0f, 1f)
    val dissolveScale = 1.0f + 0.05f * dissolvePhase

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
                    .size(width = canvasWidthDp, height = canvasHeightDp)
                    .graphicsLayer {
                        translationX = systemSplashCenterXOffsetPx
                        translationY = systemSplashCenterYOffsetPx
                        scaleX = dissolveScale
                        scaleY = dissolveScale
                        clip = false
                    }
            ) {
                // Layer 1: Exact 1:1 Captured OS Splash Icon with Tactile Play-Button Press Micro-Motion
                Canvas(
                    modifier = Modifier
                        .size(width = iconVisibleSizeDp, height = iconHeightDp)
                        .graphicsLayer {
                            scaleX = tapScale
                            scaleY = tapScale
                            rotationY = tapRotationY
                            cameraDistance = 12f * this.density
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

                // Layer 2: Unclipped Counter-Rotating Platinum Squircle Rings + Localized Play Tap Ripple & Sheen
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { clip = false }
                ) {
                    val canvasCenter = Offset(size.width / 2f, size.height / 2f)
                    val iconW = size.width / canvasScaleFactor
                    val iconH = size.height / canvasScaleFactor
                    val iconMin = minOf(iconW, iconH)

                    // Exact visible dark squircle perimeter in the 108dp adaptive icon viewport: 68/108
                    val visibleSquircleSize = iconMin * (68f / 108f)

                    // A. Dual Counter-Rotating Platinum Squircle Orbital Rings (0ms -> 1550ms)
                    if (ringAlphaEnvelope > 0.002f) {
                        val cTrans = Color.Transparent

                        // Inner corner-spinning squircle ring: 0° -> 180° clockwise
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

                        // Outer hairline corner-spinning squircle ring: 0° -> -120° counter-clockwise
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

                    // B. Localized Play-Button Tap Ripple Ring & Radial Touch Sheen (900ms -> 1320ms)
                    if (isRippleActive) {
                        val playCenter = Offset(
                            x = canvasCenter.x + iconW * 0.08f,
                            y = canvasCenter.y
                        )
                        val maxRippleRadius = (iconW * 0.28f).coerceAtLeast(12.dp.toPx())
                        val rippleRadius = maxRippleRadius * ripplePhase
                        val rippleStrokePx = (2.0.dp.toPx() * (1f - ripplePhase) + 0.5.dp.toPx() * ripplePhase)
                        val rippleAlpha = (0.65f * (1f - ripplePhase)).coerceIn(0f, 0.65f)

                        // Brief subtle radial touch sheen (alpha 0f -> 0.22f -> 0f)
                        val sheenRadius = (iconW * 0.22f).coerceAtLeast(10.dp.toPx())
                        val sheenAlpha = 0.22f * sheenEnvelope
                        if (sheenAlpha > 0.002f) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = sheenAlpha),
                                        Color(0xFFC8D0E0).copy(alpha = sheenAlpha * 0.45f),
                                        Color.Transparent
                                    ),
                                    center = playCenter,
                                    radius = sheenRadius
                                ),
                                radius = sheenRadius,
                                center = playCenter
                            )
                        }

                        // Crisp expanding circular platinum touch ripple ring
                        if (rippleRadius > 1f && rippleAlpha > 0.005f) {
                            drawCircle(
                                color = Color(0xFFF2F5FA).copy(alpha = rippleAlpha),
                                radius = rippleRadius,
                                center = playCenter,
                                style = Stroke(width = rippleStrokePx)
                            )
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
