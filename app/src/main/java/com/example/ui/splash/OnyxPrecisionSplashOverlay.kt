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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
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

private val OrbitalRingEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)
private const val TOTAL_SPLASH_DURATION_MS = 1900f
private const val LAYER_AB_DURATION_MS = 1550f
private const val RIM_PULSE_START_MS = 1500f
private const val RIM_PULSE_DURATION_MS = 400f
private const val LAYER_C_DURATION_MS = 350f

/**
 * Point 3: Zero-Dropped-Frame 0.6x (1900ms) Orbital Squircle Ring + Facet-Split Startup Animation.
 *
 * - Waits 2 rendered frames after mounting before starting the animation clock so Activity transition
 *   and shader warmup never hitch Frame 1.
 * - Uses `withFrameNanos` with a capped frame delta (`deltaMs.coerceIn(0f, 18f)`) and reads `progressState`
 *   strictly inside `graphicsLayer` and `Canvas` draw scopes for ZERO Compose recompositions across 144Hz frames.
 * - Layer A (0ms – 1550ms): Dual counter-rotating orbital squircle rings behind the 1:1 exact icon.
 * - Layer B (0ms – 1550ms): 0.6x fluid sine-wave geometric facet split & re-lock + core glow + diagonal sheen + 1500ms rim pulse.
 * - Layer C (1550ms – 1900ms): Velvety dissolve (`scale 1.0f -> 1.12f`, `alpha 1.0f -> 0.0f`).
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

    // Stored in a MutableFloatState and read ONLY inside graphicsLayer & Canvas.onDraw (zero recompositions)
    val progressState = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        // Wait 2 rendered frames after mounting so initial Android transition & shader compilation settle
        repeat(2) { withFrameNanos { } }

        var elapsedMs = 0f
        var lastFrameNanos = 0L
        var dissolveDispatched = false

        while (elapsedMs < TOTAL_SPLASH_DURATION_MS) {
            withFrameNanos { nowNanos ->
                if (lastFrameNanos != 0L) {
                    val deltaMs = ((nowNanos - lastFrameNanos) / 1_000_000f).coerceIn(0f, 18f)
                    elapsedMs = (elapsedMs + deltaMs).coerceAtMost(TOTAL_SPLASH_DURATION_MS)
                    val normalized = (elapsedMs / TOTAL_SPLASH_DURATION_MS).coerceIn(0f, 1f)
                    progressState.floatValue = normalized
                    if (!dissolveDispatched && elapsedMs >= LAYER_AB_DURATION_MS) {
                        dissolveDispatched = true
                        onDissolveStarted()
                    }
                }
                lastFrameNanos = nowNanos
            }
        }

        if (!dissolveDispatched) {
            onDissolveStarted()
        }
        progressState.floatValue = 1f
        onFinished()
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val elapsedMs = progressState.floatValue * TOTAL_SPLASH_DURATION_MS
                val dissolveProgress = ((elapsedMs - LAYER_AB_DURATION_MS) / LAYER_C_DURATION_MS)
                    .coerceIn(0f, 1f)
                val easedDissolve = FastOutSlowInEasing.transform(dissolveProgress)
                alpha = (1f - easedDissolve).coerceIn(0f, 1f)
            }
            .background(Color(0xFF000000))
            .pointerInput(Unit) {
                detectTapGestures { /* Absorb touches during startup kinetic animation */ }
            }
            .testTag("onyx_precision_splash_overlay")
    ) {
        // Layer A (0ms – 1550ms) & 1500ms Rim-Pulse Ring: Drawn behind the emblem on an ample canvas so nothing clips
        Canvas(
            modifier = Modifier
                .size(width = iconWidthDp * 2f, height = iconHeightDp * 2f)
                .graphicsLayer {
                    translationX = systemSplashCenterXOffsetPx
                    translationY = systemSplashCenterYOffsetPx
                    val elapsedMs = progressState.floatValue * TOTAL_SPLASH_DURATION_MS
                    val dissolveProgress = ((elapsedMs - LAYER_AB_DURATION_MS) / LAYER_C_DURATION_MS)
                        .coerceIn(0f, 1f)
                    val easedDissolve = FastOutSlowInEasing.transform(dissolveProgress)
                    val unifiedScale = 1.0f + (0.12f * easedDissolve)
                    scaleX = unifiedScale
                    scaleY = unifiedScale
                }
        ) {
            val elapsedMs = progressState.floatValue * TOTAL_SPLASH_DURATION_MS
            val center = Offset(size.width / 2f, size.height / 2f)
            // Since this Canvas is 2x icon size, adaptive 108u fits inside size.minDimension / 2f
            val u = (size.minDimension / 2f) / 108f
            val baseBadgeSize = 68f * u

            // Layer A: Dual Orbital Squircle Rings (0ms – 1550ms)
            if (elapsedMs <= LAYER_AB_DURATION_MS) {
                val ringPhase = (elapsedMs / LAYER_AB_DURATION_MS).coerceIn(0f, 1f)
                val ringEased = OrbitalRingEasing.transform(ringPhase)
                val ringEnvelope = ((ringPhase / 0.12f).coerceIn(0f, 1f)) *
                    (((1f - ringPhase) / 0.14f).coerceIn(0f, 1f))
                val breathingWave = sin(ringPhase * PI).toFloat().coerceIn(0f, 1f)

                if (ringEnvelope > 0.005f) {
                    // 1. Primary Orbital Squircle Ring: clockwise 0° -> 180°, metallic platinum-to-obsidian sweep gradient
                    val primarySize = baseBadgeSize * (1.0f + 0.18f * breathingWave)
                    val primaryCorner = primarySize * 0.26f
                    val primaryAngle = 180f * ringEased
                    val primaryLeft = center.x - primarySize / 2f
                    val primaryTop = center.y - primarySize / 2f

                    withTransform({
                        rotate(degrees = primaryAngle, pivot = center)
                    }) {
                        // Soft outer glow halo
                        drawRoundRect(
                            brush = Brush.sweepGradient(
                                0.00f to Color.White.copy(alpha = 0.20f * ringEnvelope),
                                0.28f to Color(0xFFD6DBE6).copy(alpha = 0.14f * ringEnvelope),
                                0.65f to Color(0xFF1A1C22).copy(alpha = 0.03f * ringEnvelope),
                                1.00f to Color.White.copy(alpha = 0.20f * ringEnvelope),
                                center = center
                            ),
                            topLeft = Offset(primaryLeft, primaryTop),
                            size = Size(primarySize, primarySize),
                            cornerRadius = CornerRadius(primaryCorner, primaryCorner),
                            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                        )
                        // Crisp 2.4dp metallic orbital stroke
                        drawRoundRect(
                            brush = Brush.sweepGradient(
                                0.00f to Color(0xFFFFFFFF).copy(alpha = 0.88f * ringEnvelope),
                                0.22f to Color(0xFFD8DCE6).copy(alpha = 0.72f * ringEnvelope),
                                0.52f to Color(0xFF282B33).copy(alpha = 0.35f * ringEnvelope),
                                0.78f to Color(0xFF0E1015).copy(alpha = 0.12f * ringEnvelope),
                                1.00f to Color(0xFFFFFFFF).copy(alpha = 0.88f * ringEnvelope),
                                center = center
                            ),
                            topLeft = Offset(primaryLeft, primaryTop),
                            size = Size(primarySize, primarySize),
                            cornerRadius = CornerRadius(primaryCorner, primaryCorner),
                            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // 2. Secondary Counter-Orbital Ring: counter-clockwise 0° -> -135°, crisp 1.2dp hairline silver
                    val secondarySize = baseBadgeSize * (1.0f + 0.10f * breathingWave)
                    val secondaryCorner = secondarySize * 0.26f
                    val secondaryAngle = -135f * ringEased
                    val secondaryLeft = center.x - secondarySize / 2f
                    val secondaryTop = center.y - secondarySize / 2f

                    withTransform({
                        rotate(degrees = secondaryAngle, pivot = center)
                    }) {
                        drawRoundRect(
                            brush = Brush.sweepGradient(
                                0.00f to Color(0xFFEDEFF5).copy(alpha = 0.56f * ringEnvelope),
                                0.35f to Color(0xFF9EA5B5).copy(alpha = 0.28f * ringEnvelope),
                                0.70f to Color(0xFF1F2229).copy(alpha = 0.08f * ringEnvelope),
                                1.00f to Color(0xFFEDEFF5).copy(alpha = 0.56f * ringEnvelope),
                                center = center
                            ),
                            topLeft = Offset(secondaryLeft, secondaryTop),
                            size = Size(secondarySize, secondarySize),
                            cornerRadius = CornerRadius(secondaryCorner, secondaryCorner),
                            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
            }

            // Re-lock Platinum Rim-Pulse Ring emitted at 1500ms (scale 1.0f -> 1.55f, alpha 0.45f -> 0f)
            if (elapsedMs >= RIM_PULSE_START_MS) {
                val pulseLinear = ((elapsedMs - RIM_PULSE_START_MS) / RIM_PULSE_DURATION_MS).coerceIn(0f, 1f)
                val pulseEased = FastOutSlowInEasing.transform(pulseLinear)
                val pulseScale = 1.0f + 0.55f * pulseEased
                val pulseAlpha = (0.45f * (1f - pulseLinear)).coerceIn(0f, 0.45f)
                if (pulseAlpha > 0.005f) {
                    val pulseCorner = baseBadgeSize * 0.26f
                    val badgeLeft = center.x - baseBadgeSize / 2f
                    val badgeTop = center.y - baseBadgeSize / 2f
                    withTransform({
                        scale(scaleX = pulseScale, scaleY = pulseScale, pivot = center)
                    }) {
                        drawRoundRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = pulseAlpha),
                                    Color(0xFFD8DCE6).copy(alpha = pulseAlpha * 0.75f),
                                    Color(0xFF8E94A4).copy(alpha = pulseAlpha * 0.45f)
                                )
                            ),
                            topLeft = Offset(badgeLeft, badgeTop),
                            size = Size(baseBadgeSize, baseBadgeSize),
                            cornerRadius = CornerRadius(pulseCorner, pulseCorner),
                            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }

        // Layer B (0ms – 1550ms) & Layer C (1550ms – 1900ms):
        // Exact 1:1 splashScreenView.iconView emblem with fluid sine-wave facet split, core glow & diagonal sheen
        Canvas(
            modifier = Modifier
                .size(width = iconWidthDp, height = iconHeightDp)
                .graphicsLayer {
                    translationX = systemSplashCenterXOffsetPx
                    translationY = systemSplashCenterYOffsetPx
                    val elapsedMs = progressState.floatValue * TOTAL_SPLASH_DURATION_MS
                    val dissolveProgress = ((elapsedMs - LAYER_AB_DURATION_MS) / LAYER_C_DURATION_MS)
                        .coerceIn(0f, 1f)
                    val easedDissolve = FastOutSlowInEasing.transform(dissolveProgress)
                    val unifiedScale = 1.0f + (0.12f * easedDissolve)
                    scaleX = unifiedScale
                    scaleY = unifiedScale
                }
        ) {
            val elapsedMs = progressState.floatValue * TOTAL_SPLASH_DURATION_MS
            val w = size.width
            val h = size.height
            val u = size.minDimension / 108f
            val center = Offset(w / 2f, h / 2f)

            val subProgress = (elapsedMs / LAYER_AB_DURATION_MS).coerceIn(0f, 1f)
            val splitFactor = if (elapsedMs < LAYER_AB_DURATION_MS) {
                sin(subProgress * PI).toFloat().coerceIn(0f, 1f)
            } else {
                0f
            }

            // Peak separation at 775ms, smoothly returning to 0f at 1550ms:
            // Right Play-Prism glides 0.dp -> +11.dp -> 0.dp
            // Top & Bottom 'O' arcs part 0.dp -> -5.dp horizontal / ±4.dp vertical -> 0.dp
            val rightPrismOffsetX = 11.dp.toPx() * splitFactor
            val arcOffsetX = -5.dp.toPx() * splitFactor
            val topArcOffsetY = -4.dp.toPx() * splitFactor
            val bottomArcOffsetY = 4.dp.toPx() * splitFactor

            // Soft radial platinum core glow illuminating behind the parted facets
            val coreGlowAlpha = (splitFactor * 0.85f).coerceIn(0f, 1f)
            if (coreGlowAlpha > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x66FFFFFF).copy(alpha = 0.42f * coreGlowAlpha),
                            Color(0x33D8DCE6).copy(alpha = 0.20f * coreGlowAlpha),
                            Color.Transparent
                        ),
                        center = center,
                        radius = 34f * u
                    ),
                    radius = 34f * u,
                    center = center
                )
            }

            // 3 geometric facet clip paths covering 100% of the canvas so at splitFactor == 0f
            // the emblem is seamlessly 1:1 with splashScreenView.iconView
            val rightPlayPrismPath = Path().apply {
                moveTo(w * 0.46f, h * 0.18f)
                lineTo(w, h * 0.18f)
                lineTo(w, h * 0.82f)
                lineTo(w * 0.46f, h * 0.82f)
                lineTo(w * 0.34f, h * 0.50f)
                close()
            }

            val topArcPath = Path().apply {
                moveTo(0f, 0f)
                lineTo(w, 0f)
                lineTo(w, h * 0.18f)
                lineTo(w * 0.46f, h * 0.18f)
                lineTo(w * 0.34f, h * 0.50f)
                lineTo(0f, h * 0.50f)
                close()
            }

            val bottomArcPath = Path().apply {
                moveTo(0f, h * 0.50f)
                lineTo(w * 0.34f, h * 0.50f)
                lineTo(w * 0.46f, h * 0.82f)
                lineTo(w, h * 0.82f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }

            // Top 'O' Arc Facet
            withTransform({
                translate(left = arcOffsetX, top = topArcOffsetY)
            }) {
                clipPath(topArcPath) {
                    drawExactIconSource(capturedIconBitmap, fallbackPainter)
                }
            }

            // Bottom 'O' Arc Facet
            withTransform({
                translate(left = arcOffsetX, top = bottomArcOffsetY)
            }) {
                clipPath(bottomArcPath) {
                    drawExactIconSource(capturedIconBitmap, fallbackPainter)
                }
            }

            // Right Play-Prism Triangle Facet
            withTransform({
                translate(left = rightPrismOffsetX, top = 0f)
            }) {
                clipPath(rightPlayPrismPath) {
                    drawExactIconSource(capturedIconBitmap, fallbackPainter)
                }
            }

            // Diagonal metallic specular sheen sweeping smoothly across the emblem (0ms – 1550ms)
            if (elapsedMs < LAYER_AB_DURATION_MS && subProgress in 0.02f..0.98f) {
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
                val sheenCenter = (14f + subProgress * 80f) * u
                val bandHalf = 14f * u
                val sheenIntensity = sin(subProgress * PI).toFloat().coerceIn(0f, 1f)

                clipPath(squirclePath) {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.20f * sheenIntensity),
                                Color.White.copy(alpha = 0.42f * sheenIntensity),
                                Color.White.copy(alpha = 0.20f * sheenIntensity),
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
