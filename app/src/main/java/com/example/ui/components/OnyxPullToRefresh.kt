package com.example.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.AppBaseThemeMode
import com.example.ui.theme.AureolePullRefreshBloom
import com.example.ui.theme.LocalOnyxThemeState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal object OnyxPullToRefreshTiming {
    const val MIN_DISPLAY_MS: Long = 650L
    const val MAX_DISPLAY_MS: Long = 2_000L

    /**
     * Returns how much longer the indicator should remain visible after the underlying refresh
     * finishes early, so ultra-fast scans don't flash-glitch while slow scans always stop at 2.0s.
     */
    fun remainingMinDelayMs(
        elapsedMs: Long,
        minDisplayMs: Long = MIN_DISPLAY_MS,
        maxDisplayMs: Long = MAX_DISPLAY_MS
    ): Long {
        if (elapsedMs >= maxDisplayMs) return 0L
        return (minDisplayMs - elapsedMs).coerceAtLeast(0L)
    }

    /**
     * Returns true once the indicator has hit or exceeded its strict 2.0s maximum visible cap.
     */
    fun hasReachedMaxDisplayCap(
        elapsedMs: Long,
        maxDisplayMs: Long = MAX_DISPLAY_MS
    ): Boolean = elapsedMs >= maxDisplayMs
}

@Immutable
private class ApertureMotionStates(
    val spinDeg: State<Float>,
    val breathe: State<Float>,
    val pulseAlpha: State<Float>
)

private val StaticZeroFloatState: State<Float> = object : State<Float> {
    override val value: Float = 0f
}

private val StaticOneFloatState: State<Float> = object : State<Float> {
    override val value: Float = 1f
}

private val IdleApertureMotionStates = ApertureMotionStates(
    spinDeg = StaticZeroFloatState,
    breathe = StaticZeroFloatState,
    pulseAlpha = StaticOneFloatState
)

/**
 * Only attaches an infinite transition while [isRefreshing] is true so there are ZERO
 * background animation ticks when idle.
 */
@Composable
private fun rememberApertureMotion(
    isRefreshing: Boolean,
    reducedMotion: Boolean
): ApertureMotionStates {
    if (!isRefreshing) {
        return IdleApertureMotionStates
    }
    val infinite = rememberInfiniteTransition(label = "OnyxApertureRefresh")
    if (reducedMotion) {
        val pulse = infinite.animateFloat(
            initialValue = 0.55f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "OnyxApertureReducedPulse"
        )
        return remember(pulse) {
            ApertureMotionStates(
                spinDeg = StaticZeroFloatState,
                breathe = StaticZeroFloatState,
                pulseAlpha = pulse
            )
        }
    }
    val spin = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "OnyxApertureSpin"
    )
    val breathe = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "OnyxApertureBreathe"
    )
    return remember(spin, breathe) {
        ApertureMotionStates(
            spinDeg = spin,
            breathe = breathe,
            pulseAlpha = StaticOneFloatState
        )
    }
}

/**
 * Drop-in Onyx pull-to-refresh wrapper enforcing:
 * - Uniform [OnyxCinemaApertureRefreshIndicator] across every screen
 * - 650ms minimum display duration (no flash-glitch on fast scans)
 * - Strict 2.0s maximum visible duration cap while allowing long scans to continue silently
 *   in the background without ever cancelling [onRefresh]
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnyxPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    state: PullToRefreshState = rememberPullToRefreshState(),
    topInsetOffset: Dp = 0.dp,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    var visualRefreshing by remember { mutableStateOf(false) }
    var refreshStartMs by remember { mutableLongStateOf(0L) }
    var capJob by remember { mutableStateOf<Job?>(null) }
    var settleJob by remember { mutableStateOf<Job?>(null) }

    val handlePullRefresh = remember(scope, onRefresh) {
        {
            capJob?.cancel()
            settleJob?.cancel()
            val startedAt = SystemClock.elapsedRealtime()
            refreshStartMs = startedAt
            visualRefreshing = true
            onRefresh()
            capJob = scope.launch {
                delay(OnyxPullToRefreshTiming.MAX_DISPLAY_MS)
                visualRefreshing = false
            }
        }
    }

    LaunchedEffect(isRefreshing) {
        if (!isRefreshing && visualRefreshing) {
            settleJob?.cancel()
            val elapsed = (SystemClock.elapsedRealtime() - refreshStartMs).coerceAtLeast(0L)
            val remainingMin = OnyxPullToRefreshTiming.remainingMinDelayMs(elapsed)
            settleJob = scope.launch {
                if (remainingMin > 0L) {
                    delay(remainingMin)
                }
                capJob?.cancel()
                visualRefreshing = false
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            capJob?.cancel()
            settleJob?.cancel()
        }
    }

    PullToRefreshBox(
        isRefreshing = visualRefreshing,
        onRefresh = handlePullRefresh,
        state = state,
        contentAlignment = contentAlignment,
        modifier = modifier,
        indicator = {
            OnyxCinemaApertureRefreshIndicator(
                state = state,
                isRefreshing = visualRefreshing,
                topInsetOffset = topInsetOffset,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        },
        content = content
    )
}

/**
 * 144Hz-smooth 44.dp circular cinema aperture pull-to-refresh medallion.
 * - Reads [PullToRefreshState.distanceFraction] strictly inside `graphicsLayer` / `onDrawBehind`
 *   (and `snapshotFlow` for the single threshold haptic tick) — ZERO parent recomposition while pulling.
 * - Zero `Haze` backdrop blur layers; crisp theme-matched solid surface + rim border.
 * - Zero per-frame `Path` / `Brush` allocations inside `onDrawBehind`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnyxCinemaApertureRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier,
    topInsetOffset: Dp = 0.dp
) {
    val onyxTheme = LocalOnyxThemeState.current
    val reducedMotion = rememberOnyxReducedMotion()
    val motion = rememberApertureMotion(isRefreshing = isRefreshing, reducedMotion = reducedMotion)
    val haptic = LocalHapticFeedback.current
    val armedPopScale = remember { Animatable(1f) }

    LaunchedEffect(state, isRefreshing, reducedMotion) {
        var armed = false
        snapshotFlow { state.distanceFraction }
            .collect { fraction ->
                if (isRefreshing) {
                    armed = true
                    return@collect
                }
                if (fraction >= 1f && !armed) {
                    armed = true
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (!reducedMotion) {
                        launch {
                            armedPopScale.animateTo(
                                targetValue = 1.07f,
                                animationSpec = tween(durationMillis = 85, easing = FastOutSlowInEasing)
                            )
                            armedPopScale.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(
                                    dampingRatio = 0.82f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                    }
                } else if (fraction < 0.85f && armed) {
                    armed = false
                }
            }
    }

    val isWireframe = onyxTheme.appThemePalette.isWireframe
    val isLight = onyxTheme.isLightTheme
    val isAmoled = onyxTheme.baseThemeMode == AppBaseThemeMode.AMOLED
    val medallionFill = when {
        isWireframe && isLight -> Color(0xFFFFFFFF)
        isWireframe && isAmoled -> Color(0xFF07080A)
        isWireframe -> Color(0xFF14161C)
        else -> onyxTheme.modalSurfaceColor.copy(alpha = 1f)
    }
    val borderColor = onyxTheme.dockBorderColor
    val borderWidthDp = if (isWireframe) 1.2.dp else 1.0.dp
    val accentColor = onyxTheme.accentColor
    val trackColor = onyxTheme.secondaryTextColor.copy(alpha = 0.16f)
    val bladeBaseColor = onyxTheme.primaryTextColor
    val specularColor = if (isLight) {
        Color.Transparent
    } else {
        Color.White.copy(alpha = if (isWireframe) 0.22f else 0.16f)
    }

    if (onyxTheme.isAureoleTheme) {
        val rawFraction = state.distanceFraction.coerceAtLeast(0f)
        val clamped = if (isRefreshing) 1f else rawFraction.coerceIn(0f, 1f)
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(width = 72.dp, height = 40.dp)
                .graphicsLayer {
                    val parkedOffsetPx = (-48.dp).toPx()
                    val restOffsetPx = topInsetOffset.toPx() + 12.dp.toPx()
                    val overscrollPx = ((rawFraction - 1f).coerceIn(0f, 0.8f) * 20.dp.toPx())
                    translationY = parkedOffsetPx + (restOffsetPx - parkedOffsetPx) * clamped + overscrollPx
                    alpha = if (!isRefreshing && rawFraction <= 0.005f) 0f else 1f
                }
        ) {
            AureolePullRefreshBloom(
                pullFraction = clamped,
                isRefreshing = isRefreshing,
                isLight = isLight,
                enableMotion = !reducedMotion && onyxTheme.enableFolderEffects
            )
        }
        return
    }

    Box(
        modifier = modifier
            .size(44.dp)
            .graphicsLayer {
                val rawFraction = state.distanceFraction.coerceAtLeast(0f)
                val effectiveFraction = if (isRefreshing) maxOf(rawFraction, 1f) else rawFraction
                val visibility = effectiveFraction.coerceIn(0f, 1f)
                val parkedOffsetPx = (-56.dp).toPx()
                val restOffsetPx = topInsetOffset.toPx() + 14.dp.toPx()
                val overscrollPx = ((effectiveFraction - 1f).coerceIn(0f, 0.8f) * 24.dp.toPx())
                translationY = parkedOffsetPx + (restOffsetPx - parkedOffsetPx) * visibility + overscrollPx
                alpha = if (!isRefreshing && rawFraction <= 0.005f) {
                    0f
                } else {
                    ((visibility - 0.04f) / 0.36f).coerceIn(0f, 1f)
                }
                val pullScale = if (isRefreshing) {
                    1f
                } else {
                    0.78f + 0.22f * visibility
                }
                val totalScale = pullScale * armedPopScale.value
                scaleX = totalScale
                scaleY = totalScale
                shadowElevation = if (alpha > 0.05f) 3.dp.toPx() else 0f
                shape = CircleShape
                clip = true
            }
            .drawWithCache {
                val w = size.width
                val h = size.height
                val cx = w * 0.5f
                val cy = h * 0.5f
                val center = Offset(cx, cy)
                val outerRadius = minOf(w, h) * 0.5f
                val borderStrokePx = borderWidthDp.toPx()
                val borderRadius = (outerRadius - borderStrokePx * 0.5f).coerceAtLeast(1f)
                val rimRadius = 19.dp.toPx().coerceAtMost(outerRadius - 2.dp.toPx())
                val rimTopLeft = Offset(cx - rimRadius, cy - rimRadius)
                val rimSize = Size(rimRadius * 2f, rimRadius * 2f)

                val specularInset = borderStrokePx + 0.8.dp.toPx()
                val specularRadius = (outerRadius - specularInset).coerceAtLeast(1f)
                val specularTopLeft = Offset(cx - specularRadius, cy - specularRadius)
                val specularSize = Size(specularRadius * 2f, specularRadius * 2f)

                val irisRadius = 11.5.dp.toPx()
                val minOpenPx = 2.2.dp.toPx()
                val maxOpenPx = 5.2.dp.toPx()
                val refreshMinOpenPx = 3.4.dp.toPx()
                val refreshMaxOpenPx = 5.0.dp.toPx()
                val seamHalfExtent = irisRadius + 1.5.dp.toPx()
                val seamStrokePx = 1.15.dp.toPx()
                val tallyDotRadiusPx = 2.5.dp.toPx()
                val tallyHaloRadiusPx = 4.2.dp.toPx()

                val borderStroke = Stroke(width = borderStrokePx)
                val specularStroke = Stroke(width = 0.8.dp.toPx(), cap = StrokeCap.Round)
                val trackStroke = Stroke(width = 2.dp.toPx())
                val pullArcStroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                val primaryOrbitStroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)

                val irisClipPath = Path().apply {
                    addOval(Rect(cx - irisRadius, cy - irisRadius, cx + irisRadius, cy + irisRadius))
                }
                val ringPath = Path().apply {
                    fillType = PathFillType.EvenOdd
                }

                onDrawBehind {
                    val rawFraction = state.distanceFraction.coerceAtLeast(0f)
                    if (!isRefreshing && rawFraction <= 0.005f) {
                        return@onDrawBehind
                    }
                    val pulseAlpha = motion.pulseAlpha.value

                    // 1. Solid theme-aware circular medallion surface + border rim
                    drawCircle(
                        color = medallionFill,
                        radius = outerRadius,
                        center = center
                    )
                    drawCircle(
                        color = borderColor,
                        radius = borderRadius,
                        center = center,
                        style = borderStroke
                    )
                    if (specularColor.alpha > 0f) {
                        drawArc(
                            color = specularColor,
                            startAngle = -150f,
                            sweepAngle = 120f,
                            useCenter = false,
                            topLeft = specularTopLeft,
                            size = specularSize,
                            style = specularStroke
                        )
                    }

                    // 2. Outer Rim Track + Pull Arc or Primary Orbital Sweep
                    drawCircle(
                        color = trackColor,
                        radius = rimRadius,
                        center = center,
                        style = trackStroke
                    )
                    if (!isRefreshing) {
                        val sweepDeg = rawFraction.coerceIn(0f, 1f) * 360f
                        if (sweepDeg > 0.5f) {
                            drawArc(
                                color = accentColor,
                                startAngle = -90f,
                                sweepAngle = sweepDeg,
                                useCenter = false,
                                topLeft = rimTopLeft,
                                size = rimSize,
                                style = pullArcStroke
                            )
                        }
                    } else {
                        val spinDeg = motion.spinDeg.value
                        drawArc(
                            color = accentColor.copy(alpha = pulseAlpha),
                            startAngle = -90f + spinDeg,
                            sweepAngle = 115f,
                            useCenter = false,
                            topLeft = rimTopLeft,
                            size = rimSize,
                            style = primaryOrbitStroke
                        )
                    }

                    // 3. Inner 6-Blade Mechanical Iris (reused Path, zero per-frame allocations)
                    val pullT = rawFraction.coerceIn(0f, 1f)
                    val openingRadiusPx: Float
                    val bladeRotationDeg: Float
                    if (!isRefreshing) {
                        openingRadiusPx = minOpenPx + (maxOpenPx - minOpenPx) * pullT
                        bladeRotationDeg = pullT * 60f
                    } else if (reducedMotion) {
                        openingRadiusPx = (refreshMinOpenPx + refreshMaxOpenPx) * 0.5f
                        bladeRotationDeg = 36f
                    } else {
                        val b = motion.breathe.value
                        openingRadiusPx = refreshMinOpenPx + (refreshMaxOpenPx - refreshMinOpenPx) * b
                        bladeRotationDeg = -motion.spinDeg.value * 0.5f
                    }

                    val bladeColor = bladeBaseColor.copy(alpha = 0.85f * pulseAlpha)
                    clipPath(irisClipPath) {
                        // Build annulus minus central regular hexagon using even-odd fill
                        ringPath.reset()
                        ringPath.addOval(
                            Rect(
                                cx - irisRadius - 1f,
                                cy - irisRadius - 1f,
                                cx + irisRadius + 1f,
                                cy + irisRadius + 1f
                            )
                        )
                        for (i in 0 until 6) {
                            val angleRad = (bladeRotationDeg + i * 60f) * (PI / 180.0)
                            val vx = cx + (openingRadiusPx * cos(angleRad)).toFloat()
                            val vy = cy + (openingRadiusPx * sin(angleRad)).toFloat()
                            if (i == 0) {
                                ringPath.moveTo(vx, vy)
                            } else {
                                ringPath.lineTo(vx, vy)
                            }
                        }
                        ringPath.close()
                        drawPath(path = ringPath, color = bladeColor)

                        // Carve crisp tangent aperture blade separation slits
                        val apothem = openingRadiusPx * 0.8660254f
                        val halfSide = openingRadiusPx * 0.5f
                        rotate(degrees = bladeRotationDeg + 30f, pivot = center) {
                            for (i in 0 until 6) {
                                rotate(degrees = i * 60f, pivot = center) {
                                    drawLine(
                                        color = medallionFill,
                                        start = Offset(cx + apothem, cy - halfSide),
                                        end = Offset(cx + apothem, cy + seamHalfExtent),
                                        strokeWidth = seamStrokePx,
                                        cap = StrokeCap.Butt
                                    )
                                }
                            }
                        }
                    }

                    // 4. Central Cinema-Tally Dot (softly glowing during refresh, emerging near pull threshold)
                    val dotAlpha = if (isRefreshing) {
                        pulseAlpha
                    } else {
                        ((rawFraction - 0.72f) / 0.28f).coerceIn(0f, 1f)
                    }
                    if (dotAlpha > 0.01f) {
                        drawCircle(
                            color = accentColor.copy(alpha = 0.22f * dotAlpha),
                            radius = tallyHaloRadiusPx,
                            center = center
                        )
                        drawCircle(
                            color = accentColor.copy(alpha = dotAlpha),
                            radius = tallyDotRadiusPx,
                            center = center
                        )
                    }
                }
            }
    )
}
