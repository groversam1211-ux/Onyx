package com.example.ui.splash

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private const val SPLASH_SPEED_FACTOR = 1.35f
private fun scaledMs(baseMs: Int): Int = (baseMs / SPLASH_SPEED_FACTOR).roundToInt().coerceAtLeast(1)
private fun scaledDelayMs(baseMs: Long): Long = (baseMs / SPLASH_SPEED_FACTOR).roundToLong().coerceAtLeast(1L)

private val RingOrbitEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)
private val PlayReboundEasing = CubicBezierEasing(0.34f, 1.45f, 0.64f, 1.0f)
private val TapRippleEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/**
 * Exact window-coordinate measurements captured directly from Android's system SplashScreenView.iconView
 * and its 2px-stride opaque dark-squircle bounding box scan.
 */
data class CapturedSplashIconMetrics(
    val bitmap: ImageBitmap,
    val iconWindowLeftPx: Int,
    val iconWindowTopPx: Int,
    val iconWidthPx: Int,
    val iconHeightPx: Int,
    val sqWindowLeftPx: Float,
    val sqWindowTopPx: Float,
    val sqWidthPx: Float,
    val sqHeightPx: Float,
    val screenSqCenterXPx: Float,
    val screenSqCenterYPx: Float,
    val screenSqSizePx: Float
)

/**
 * Precision 1850ms Onyx Startup Splash Overlay:
 * 1. Zero-Flash 1:1 Handoff:
 *    - Draws the exact captured system splash bitmap at exact window coordinates (loc[0], loc[1])
 *      and (iconW, iconH) over #000000 black, commits 2 Compose frames, then invokes
 *      [onReadyToRemoveSystemSplash] right before starting the 144Hz-clamped elapsedMs clock.
 * 2. Unclipped Perimeter-Hugging Rotating Squircle Ring (0ms – 1550ms):
 *    - Drawn in a full-screen Canvas strictly BEHIND the stationary icon, centered on the
 *      dynamically measured dark squircle center (screenSqCenterX, screenSqCenterY).
 *    - ringSize = screenSqSize * 1.045f, cornerRadius = ringSize * 0.25f, 0° -> 360° clockwise,
 *      directional luminous platinum comet SweepGradient (2.0dp core + 4.5dp 0.18f outer glow),
 *      fading in 0..240ms and fading out 1360..1550ms.
 * 3. Isolated Press-In Tap Effect Strictly on the White Play Triangle (650ms – 1150ms):
 *    - Dark charcoal squircle and entire white 'O' remain 100% motionless (scale = 1.0f, rotation = 0f).
 *    - Uses exact vector path geometry from ic_launcher_foreground.xml mapped 1:1 into
 *      (sqLeft, sqTop, sqWidth, sqHeight), pressing 1.0f -> 0.85f (650..810ms) over an opaque
 *      #15171C recessed bed, springing back 0.85f -> 1.03f -> 1.0f (810..1100ms), and emitting a
 *      subtle circular platinum touch ripple at 790..1180ms centered on playCentroid.
 * 4. Smooth Exit Dissolve (1550ms – 1850ms):
 *    - Dissolves alpha 1.0f -> 0.0f with subtle scale 1.0f -> 1.03f via graphicsLayer directly into Home.
 */
@Composable
fun OnyxKineticSplashOverlay(
    capturedMetrics: CapturedSplashIconMetrics? = null,
    isReadyToAnimate: Boolean = true,
    onReadyToRemoveSystemSplash: () -> Unit = {},
    onDissolveStarted: () -> Unit = {},
    onSplashFinished: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val fallbackPainter: Painter = painterResource(id = R.drawable.ic_launcher_foreground)

    val currentOnReadyToRemoveSystemSplash by rememberUpdatedState(onReadyToRemoveSystemSplash)
    val currentOnDissolveStarted by rememberUpdatedState(onDissolveStarted)
    val currentOnSplashFinished by rememberUpdatedState(onSplashFinished)
    var hasNotifiedDissolve by remember { mutableStateOf(false) }
    var hasNotifiedFinished by remember { mutableStateOf(false) }

    // Safety release in case an OEM skips setOnExitAnimationListener on Android 12+
    var fallbackGateReleased by remember { mutableStateOf(isReadyToAnimate) }
    LaunchedEffect(isReadyToAnimate) {
        if (isReadyToAnimate) {
            fallbackGateReleased = true
        } else {
            delay(scaledDelayMs(260L))
            fallbackGateReleased = true
        }
    }
    val effectiveReady = isReadyToAnimate || fallbackGateReleased

    // Unconditional anti-hang wall-clock watchdog: guarantees Onyx can NEVER freeze on the splash screen
    // even if a landscape/Home/Recents transition pauses the frame clock or drops an exit callback.
    LaunchedEffect(Unit) {
        val maxWatchdogDelayMs = scaledMs(1850).toLong() + 500L
        delay(maxWatchdogDelayMs)
        currentOnReadyToRemoveSystemSplash()
        if (!hasNotifiedDissolve) {
            hasNotifiedDissolve = true
            currentOnDissolveStarted()
        }
        if (!hasNotifiedFinished) {
            hasNotifiedFinished = true
            currentOnSplashFinished()
        }
    }

    // Track this overlay's window origin (always (0, 0) in edge-to-edge, guarded for all OEMs)
    var overlayOriginInWindow by remember { mutableStateOf(Offset.Zero) }

    // Master elapsed time in ms (0f .. scaledMs(1850)) — identical on every launch
    var elapsedMs by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(effectiveReady) {
        if (!effectiveReady) return@LaunchedEffect

        // Wait for Compose to render and commit its first 2 frames pixel-for-pixel behind the OS splash
        repeat(2) {
            withFrameNanos { }
        }
        // Only now remove the system SplashScreenView so handoff has 0 frames of flash or jump
        currentOnReadyToRemoveSystemSplash()

        val totalDurationMs = scaledMs(1850).toFloat()
        val dissolveStartMs = scaledMs(1550).toFloat()
        var currentMs = 0f
        var lastFrameNanos = 0L

        while (currentMs < totalDurationMs && !hasNotifiedFinished) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos == 0L) {
                    lastFrameNanos = frameNanos
                } else {
                    val rawDeltaMs = (frameNanos - lastFrameNanos) / 1_000_000f
                    lastFrameNanos = frameNanos
                    val clampedDeltaMs = rawDeltaMs.coerceIn(0f, 50f)
                    currentMs = (currentMs + clampedDeltaMs).coerceAtMost(totalDurationMs)
                    elapsedMs = currentMs
                }
            }
            if (!hasNotifiedDissolve && elapsedMs >= dissolveStartMs) {
                hasNotifiedDissolve = true
                currentOnDissolveStarted()
            }
        }
        currentOnReadyToRemoveSystemSplash()
        if (!hasNotifiedDissolve) {
            hasNotifiedDissolve = true
            currentOnDissolveStarted()
        }
        if (!hasNotifiedFinished) {
            hasNotifiedFinished = true
            currentOnSplashFinished()
        }
    }

    // 1. Rotating Squircle Ring Timeline (0ms – scaledMs(1550))
    val ringOrbitEndMs = scaledMs(1550).toFloat()
    val ringFadeInEndMs = scaledMs(240).toFloat()
    val ringFadeOutStartMs = scaledMs(1360).toFloat()
    val ringProgress = (elapsedMs / ringOrbitEndMs).coerceIn(0f, 1f)
    val ringAngleDeg = 360f * RingOrbitEasing.transform(ringProgress)
    val ringFadeIn = (elapsedMs / ringFadeInEndMs).coerceIn(0f, 1f)
    val ringFadeOut = if (elapsedMs <= ringFadeOutStartMs) {
        1f
    } else {
        (1f - ((elapsedMs - ringFadeOutStartMs) / (ringOrbitEndMs - ringFadeOutStartMs))).coerceIn(0f, 1f)
    }
    val ringAlphaEnvelope = (ringFadeIn * ringFadeOut).coerceIn(0f, 1f)

    // 2. Isolated White Play Triangle Press-In Timeline (scaledMs(650) – scaledMs(1150))
    //    Press Down: 1.0f -> 0.85f (FastOutSlowInEasing)
    //    Spring Rebound: 0.85f -> ~1.03f -> 1.0f (CubicBezierEasing(0.34f, 1.45f, 0.64f, 1.0f))
    val playPressStartMs = scaledMs(650).toFloat()
    val playPressBottomMs = scaledMs(810).toFloat()
    val playReboundEndMs = scaledMs(1100).toFloat()
    val playActiveEndMs = scaledMs(1150).toFloat()
    val playScale = when {
        elapsedMs < playPressStartMs || elapsedMs > playReboundEndMs -> 1.0f
        elapsedMs <= playPressBottomMs -> {
            val t = FastOutSlowInEasing.transform(
                ((elapsedMs - playPressStartMs) / (playPressBottomMs - playPressStartMs)).coerceIn(0f, 1f)
            )
            1.0f - 0.15f * t
        }
        else -> {
            val t = PlayReboundEasing.transform(
                ((elapsedMs - playPressBottomMs) / (playReboundEndMs - playPressBottomMs)).coerceIn(0f, 1f)
            )
            0.85f + 0.15f * t
        }
    }
    val pressDepth = ((1.0f - playScale) / 0.15f).coerceIn(0f, 1f)
    val isPlayScaleActive = elapsedMs in playPressStartMs..playActiveEndMs && abs(1f - playScale) > 0.002f

    // Localized Touch Ripple (scaledMs(790) – scaledMs(1180)) centered on playCentroid
    val rippleStartMs = scaledMs(790).toFloat()
    val rippleEndMs = scaledMs(1180).toFloat()
    val isRippleActive = elapsedMs in rippleStartMs..rippleEndMs
    val rippleRaw = ((elapsedMs - rippleStartMs) / (rippleEndMs - rippleStartMs)).coerceIn(0f, 1f)
    val ripplePhase = TapRippleEasing.transform(rippleRaw)

    // 3. Smooth Exit Dissolve (scaledMs(1550) – scaledMs(1850)): alpha 1.0f -> 0.0f, scale 1.0f -> 1.03f
    val dissolveStartMs = scaledMs(1550).toFloat()
    val totalDurationMs = scaledMs(1850).toFloat()
    val dissolveRaw = if (elapsedMs <= dissolveStartMs) {
        0f
    } else {
        ((elapsedMs - dissolveStartMs) / (totalDurationMs - dissolveStartMs)).coerceIn(0f, 1f)
    }
    val dissolvePhase = FastOutSlowInEasing.transform(dissolveRaw)
    val overlayAlpha = (1f - dissolvePhase).coerceIn(0f, 1f)
    val dissolveScale = 1.0f + 0.03f * dissolvePhase

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                overlayOriginInWindow = coords.positionInWindow()
            }
            .graphicsLayer {
                alpha = overlayAlpha
                scaleX = dissolveScale
                scaleY = dissolveScale
                clip = false
            }
            .background(Color(0xFF000000))
            .pointerInput(Unit) {
                detectTapGestures { /* Absorb touches during startup animation */ }
            }
            .testTag("onyx_precision_splash_overlay")
    ) {
        if (effectiveReady) {
            // LAYER 0 (STRICTLY BEHIND ICON): Full-Screen Unclipped Perimeter-Hugging Rotating Squircle Ring
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { clip = false }
            ) {
                if (ringAlphaEnvelope > 0.002f) {
                    val sqCenter: Offset
                    val sqSize: Float

                    if (capturedMetrics != null) {
                        sqCenter = Offset(
                            x = capturedMetrics.screenSqCenterXPx - overlayOriginInWindow.x,
                            y = capturedMetrics.screenSqCenterYPx - overlayOriginInWindow.y
                        )
                        sqSize = capturedMetrics.screenSqSizePx
                    } else {
                        val fallbackIconPx = 192.dp.toPx()
                        sqCenter = Offset(size.width / 2f, size.height / 2f)
                        sqSize = fallbackIconPx * (68f / 108f)
                    }

                    val ringSize = sqSize * 1.045f
                    val cornerRadiusPx = ringSize * 0.25f
                    val ringTopLeft = Offset(
                        x = sqCenter.x - ringSize / 2f,
                        y = sqCenter.y - ringSize / 2f
                    )

                    val cometColors = listOf(
                        Color.Transparent,
                        Color.Transparent,
                        Color(0x2EB8C0CE).copy(alpha = 0.18f * ringAlphaEnvelope),
                        Color(0xA6DCE2EC).copy(alpha = 0.65f * ringAlphaEnvelope),
                        Color(0xFFFFFFFF).copy(alpha = 1.00f * ringAlphaEnvelope),
                        Color(0x73C8D0DE).copy(alpha = 0.45f * ringAlphaEnvelope),
                        Color.Transparent
                    )
                    val glowColors = listOf(
                        Color.Transparent,
                        Color.Transparent,
                        Color(0x2EB8C0CE).copy(alpha = 0.18f * 0.18f * ringAlphaEnvelope),
                        Color(0xA6DCE2EC).copy(alpha = 0.65f * 0.18f * ringAlphaEnvelope),
                        Color(0xFFFFFFFF).copy(alpha = 0.18f * ringAlphaEnvelope),
                        Color(0x73C8D0DE).copy(alpha = 0.45f * 0.18f * ringAlphaEnvelope),
                        Color.Transparent
                    )

                    withTransform({
                        rotate(degrees = ringAngleDeg, pivot = sqCenter)
                    }) {
                        // Refined outer metallic sheen pass (4.5dp, alpha 0.18f)
                        drawRoundRect(
                            brush = Brush.sweepGradient(colors = glowColors, center = sqCenter),
                            topLeft = ringTopLeft,
                            size = Size(ringSize, ringSize),
                            cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                            style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
                        )
                        // Razor-sharp core directional platinum comet stroke (2.0dp)
                        drawRoundRect(
                            brush = Brush.sweepGradient(colors = cometColors, center = sqCenter),
                            topLeft = ringTopLeft,
                            size = Size(ringSize, ringSize),
                            cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                            style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
            }

            // LAYER 1 (MIDDLE, 100% MOTIONLESS): Exact 1:1 Captured System Splash Icon at Window Coordinates
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.0f
                        scaleY = 1.0f
                        rotationZ = 0f
                        alpha = 1.0f
                        clip = false
                    }
            ) {
                if (capturedMetrics != null) {
                    val dstLeft = (capturedMetrics.iconWindowLeftPx - overlayOriginInWindow.x).roundToInt()
                    val dstTop = (capturedMetrics.iconWindowTopPx - overlayOriginInWindow.y).roundToInt()
                    drawImage(
                        image = capturedMetrics.bitmap,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(capturedMetrics.bitmap.width, capturedMetrics.bitmap.height),
                        dstOffset = IntOffset(dstLeft, dstTop),
                        dstSize = IntSize(capturedMetrics.iconWidthPx, capturedMetrics.iconHeightPx)
                    )
                } else {
                    val fallbackIconPx = 192.dp.toPx()
                    val left = (size.width - fallbackIconPx) / 2f
                    val top = (size.height - fallbackIconPx) / 2f
                    translate(left = left, top = top) {
                        with(fallbackPainter) {
                            draw(size = Size(fallbackIconPx, fallbackIconPx))
                        }
                    }
                }
            }

            // LAYER 2 (FOREGROUND ABOVE ICON): Isolated White Play-Triangle Press-In & Localized Touch Ripple
            val playTrianglePath = remember { Path() }
            val playBevelPath = remember { Path() }
            val recessedBedPath = remember { Path() }
            if (isPlayScaleActive || isRippleActive) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { clip = false }
                ) {
                    val sqLeft: Float
                    val sqTop: Float
                    val sqWidth: Float
                    val sqHeight: Float
                    val sqSize: Float

                    if (capturedMetrics != null) {
                        sqLeft = capturedMetrics.sqWindowLeftPx - overlayOriginInWindow.x
                        sqTop = capturedMetrics.sqWindowTopPx - overlayOriginInWindow.y
                        sqWidth = capturedMetrics.sqWidthPx
                        sqHeight = capturedMetrics.sqHeightPx
                        sqSize = capturedMetrics.screenSqSizePx
                    } else {
                        val fallbackIconPx = 192.dp.toPx()
                        val fallbackSqPx = fallbackIconPx * (68f / 108f)
                        sqLeft = (size.width - fallbackSqPx) / 2f
                        sqTop = (size.height - fallbackSqPx) / 2f
                        sqWidth = fallbackSqPx
                        sqHeight = fallbackSqPx
                        sqSize = fallbackSqPx
                    }

                    // Exact vector coordinate mapper from ic_launcher_foreground.xml squircle [20..88] -> [0..1]
                    fun mapX(vecX: Float): Float = sqLeft + ((vecX - 20f) / 68f) * sqWidth
                    fun mapY(vecY: Float): Float = sqTop + ((vecY - 20f) / 68f) * sqHeight

                    // Exact Play triangle path from ic_launcher_foreground.xml: M54.0,39.6 L78.8,54.0 L54.0,68.4 Z
                    playTrianglePath.reset()
                    playTrianglePath.apply {
                        moveTo(mapX(54.0f), mapY(39.6f))
                        lineTo(mapX(78.8f), mapY(54.0f))
                        lineTo(mapX(54.0f), mapY(68.4f))
                        close()
                    }
                    // Exact bottom-right bevel highlight from ic_launcher_foreground.xml
                    playBevelPath.reset()
                    playBevelPath.apply {
                        moveTo(mapX(54.0f), mapY(66.8f))
                        lineTo(mapX(76.2f), mapY(53.8f))
                        lineTo(mapX(78.8f), mapY(54.0f))
                        lineTo(mapX(54.0f), mapY(68.4f))
                        close()
                    }
                    // Tightly padded recessed bed path (strictly >= x=53.85 / 0.498f so left 'O' is never touched)
                    // covers anti-aliased edge pixels of the static white Play triangle when playScale < 0.998f
                    recessedBedPath.reset()
                    recessedBedPath.apply {
                        moveTo(mapX(53.85f), mapY(39.1f))
                        lineTo(mapX(79.35f), mapY(54.0f))
                        lineTo(mapX(53.85f), mapY(68.9f))
                        close()
                    }
                    // Exact geometric centroid of (54.0, 39.6), (78.8, 54.0), (54.0, 68.4) = (62.267, 54.0)
                    val playCentroid = Offset(
                        x = mapX(62.267f),
                        y = mapY(54.0f)
                    )

                    if (isPlayScaleActive) {
                        // 1. Opaque recessed dark bed (zero ghosting while shrinking inward)
                        if (playScale < 0.998f) {
                            drawPath(
                                path = recessedBedPath,
                                color = Color(0xFF15171C)
                            )
                        }

                        // 2. Animated white Play triangle scaled cleanly around playCentroid
                        withTransform({
                            scale(
                                scaleX = playScale,
                                scaleY = playScale,
                                pivot = playCentroid
                            )
                        }) {
                            drawPath(
                                path = playTrianglePath,
                                color = Color.White
                            )
                            drawPath(
                                path = playBevelPath,
                                color = Color(0xFFD5D9E0)
                            )
                            // Subtle physical press-depth darkening overlay at maximum press depth
                            if (pressDepth > 0.005f) {
                                drawPath(
                                    path = playTrianglePath,
                                    color = Color.Black.copy(alpha = pressDepth * 0.14f)
                                )
                            }
                        }
                    }

                    // 3. Subtle localized circular platinum touch ripple (790ms – 1180ms) centered on playCentroid
                    if (isRippleActive) {
                        val startRadiusPx = 6.dp.toPx()
                        val endRadiusPx = (sqSize * 0.25f).coerceAtLeast(startRadiusPx + 10.dp.toPx())
                        val rippleRadius = startRadiusPx + (endRadiusPx - startRadiusPx) * ripplePhase
                        val rippleStrokePx = 1.6.dp.toPx() * (1f - ripplePhase) + 0.4.dp.toPx() * ripplePhase
                        val rippleAlpha = (0.55f * (1f - ripplePhase)).coerceIn(0f, 0.55f)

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
