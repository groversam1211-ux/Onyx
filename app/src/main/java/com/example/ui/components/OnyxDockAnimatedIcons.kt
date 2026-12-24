package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.example.model.BottomTab
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val DockEaseOutBack = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
private val DockEaseOutCubic = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Checks whether system animations are enabled (`animator_duration_scale > 0`).
 * Falls back to `true` gracefully in environments where Settings.Global is unavailable.
 */
@Composable
internal fun rememberSystemAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) > 0f
        }.getOrDefault(true)
    }
}

private data class DockIconPalette(
    val focalAccent: Color,
    val cutoutInk: Color
)

/**
 * Resolves smart two-tone focal colors for the selected dock icon so every icon remains crisp
 * across all 8 themes and all 10 accents (including monochrome white/black accents).
 */
private fun resolveDockIconPalette(
    baseInk: Color,
    accentColor: Color,
    pillBackgroundColor: Color,
    isLightTheme: Boolean
): DockIconPalette {
    val pillEffectiveLum = if (pillBackgroundColor.alpha < 0.35f) {
        if (isLightTheme) 0.90f else 0.08f
    } else {
        pillBackgroundColor.luminance()
    }
    val inkLum = baseInk.luminance()
    val accentLum = accentColor.luminance()
    val maxC = max(accentColor.red, max(accentColor.green, accentColor.blue))
    val minC = min(accentColor.red, min(accentColor.green, accentColor.blue))
    val chroma = maxC - minC

    val isMonochrome = chroma < 0.14f
    val tooCloseToInk = abs(accentLum - inkLum) < 0.18f
    val tooCloseToPill = abs(accentLum - pillEffectiveLum) < 0.20f

    val cutoutInk = if (inkLum > 0.45f) {
        if (isLightTheme) Color(0xFFFFFFFF) else Color(0xFF101319)
    } else {
        Color(0xFFF6F8FC)
    }

    val focalAccent = when {
        !isMonochrome && !tooCloseToPill -> accentColor
        !isMonochrome && tooCloseToPill ->
            if (isLightTheme) lerp(accentColor, Color(0xFF0F172A), 0.36f)
            else lerp(accentColor, Color(0xFFFFFFFF), 0.36f)
        !tooCloseToInk && !tooCloseToPill -> accentColor
        else -> {
            // High-contrast subtle secondary luminance when accent matches ink or pill background
            if (isLightTheme) {
                lerp(baseInk, Color(0xFF64748B), 0.38f)
            } else {
                lerp(baseInk, Color(0xFF94A3B8), 0.42f)
            }
        }
    }
    return DockIconPalette(focalAccent = focalAccent, cutoutInk = cutoutInk)
}

private fun pulseBell(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return sin(x * PI).toFloat()
}

/**
 * Smooth keyframe interpolation across normalized progress [t] in `0f..1f`.
 */
private fun lerpKeyframes(t: Float, vararg stops: Pair<Float, Float>): Float {
    val x = t.coerceIn(0f, 1f)
    if (stops.isEmpty()) return 0f
    if (x <= stops.first().first) return stops.first().second
    for (i in 0 until stops.lastIndex) {
        val (t0, v0) = stops[i]
        val (t1, v1) = stops[i + 1]
        if (x <= t1) {
            val span = (t1 - t0).coerceAtLeast(0.0001f)
            val f = ((x - t0) / span).coerceIn(0f, 1f)
            val smooth = f * f * (3f - 2f * f)
            return v0 + (v1 - v0) * smooth
        }
    }
    return stops.last().second
}

private fun animationDurationMsForTab(tab: BottomTab): Int = when (tab) {
    BottomTab.HOME -> 420
    BottomTab.SEARCH -> 460
    BottomTab.HISTORY -> 500
    BottomTab.SETTINGS -> 480
    BottomTab.VAULT -> 460
    BottomTab.PLAYLISTS -> 480
    BottomTab.ALL_VIDEOS -> 420
    BottomTab.FAVORITES -> 520
}

/**
 * Renders one of the 8 custom two-tone animated `24.dp` optical-grid dock icons using pure
 * Compose `Canvas` + `graphicsLayer` with zero per-frame `Path`/`Brush` allocations.
 */
@Composable
fun OnyxDockAnimatedIcon(
    tab: BottomTab,
    isSelected: Boolean,
    baseInk: Color,
    accentColor: Color,
    pillBackgroundColor: Color,
    isLightTheme: Boolean,
    triggerKey: Int,
    arrivalDelayMs: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    animationsEnabled: Boolean = rememberSystemAnimationsEnabled()
) {
    val progress = remember(tab) { Animatable(if (isSelected) 1f else 0f) }

    val selectionPresence by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = if (animationsEnabled) tween(durationMillis = 190) else tween(durationMillis = 0),
        label = "DockIconPresence_${tab.name}"
    )

    LaunchedEffect(tab, isSelected, triggerKey, animationsEnabled) {
        if (!isSelected) {
            if (!animationsEnabled) {
                progress.snapTo(0f)
            } else {
                progress.animateTo(0f, animationSpec = tween(durationMillis = 160))
            }
            return@LaunchedEffect
        }
        if (!animationsEnabled) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        if (triggerKey == 0) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        if (arrivalDelayMs > 0) {
            delay(arrivalDelayMs.toLong())
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = animationDurationMsForTab(tab),
                easing = LinearEasing
            )
        )
    }

    val palette = remember(baseInk, accentColor, pillBackgroundColor, isLightTheme) {
        resolveDockIconPalette(
            baseInk = baseInk,
            accentColor = accentColor,
            pillBackgroundColor = pillBackgroundColor,
            isLightTheme = isLightTheme
        )
    }

    val semanticMod = if (contentDescription != null) {
        Modifier.semantics {
            this.contentDescription = contentDescription
            this.role = Role.Image
        }
    } else {
        Modifier
    }

    val scaleMod = Modifier
        .then(semanticMod)
        .graphicsLayer {
            val p = progress.value
            val bounceScale = if (
                tab != BottomTab.FAVORITES &&
                isSelected &&
                triggerKey > 0 &&
                p in 0.001f..0.999f
            ) {
                lerpKeyframes(
                    p,
                    0.00f to 0.90f,
                    0.34f to 1.08f,
                    0.70f to 0.99f,
                    1.00f to 1.00f
                )
            } else {
                1f
            }
            scaleX = bounceScale
            scaleY = bounceScale
        }

    when (tab) {
        BottomTab.HOME -> HomeAnimatedIcon(
            progressState = progress.asState(),
            presence = selectionPresence,
            baseInk = baseInk,
            focalColor = palette.focalAccent,
            cutoutColor = palette.cutoutInk,
            modifier = modifier.then(scaleMod)
        )
        BottomTab.SEARCH -> SearchAnimatedIcon(
            progressState = progress.asState(),
            presence = selectionPresence,
            baseInk = baseInk,
            focalColor = palette.focalAccent,
            modifier = modifier.then(scaleMod)
        )
        BottomTab.HISTORY -> HistoryAnimatedIcon(
            progressState = progress.asState(),
            presence = selectionPresence,
            baseInk = baseInk,
            focalColor = palette.focalAccent,
            modifier = modifier.then(scaleMod)
        )
        BottomTab.SETTINGS -> SettingsAnimatedIcon(
            progressState = progress.asState(),
            presence = selectionPresence,
            baseInk = baseInk,
            focalColor = palette.focalAccent,
            cutoutColor = palette.cutoutInk,
            modifier = modifier.then(scaleMod)
        )
        BottomTab.VAULT -> VaultAnimatedIcon(
            progressState = progress.asState(),
            presence = selectionPresence,
            baseInk = baseInk,
            focalColor = palette.focalAccent,
            cutoutColor = palette.cutoutInk,
            modifier = modifier.then(scaleMod)
        )
        BottomTab.PLAYLISTS -> PlaylistsAnimatedIcon(
            progressState = progress.asState(),
            presence = selectionPresence,
            baseInk = baseInk,
            focalColor = palette.focalAccent,
            modifier = modifier.then(scaleMod)
        )
        BottomTab.ALL_VIDEOS -> AllVideosAnimatedIcon(
            progressState = progress.asState(),
            presence = selectionPresence,
            baseInk = baseInk,
            focalColor = palette.focalAccent,
            cutoutColor = palette.cutoutInk,
            modifier = modifier.then(scaleMod)
        )
        BottomTab.FAVORITES -> FavoritesAnimatedIcon(
            progressState = progress.asState(),
            presence = selectionPresence,
            baseInk = baseInk,
            focalColor = palette.focalAccent,
            modifier = modifier.then(scaleMod)
        )
    }
}

// ---------------------------------------------------------------------------
// 1. HOME — House with centered doorway (hop + bottom-to-top doorway fill)
// ---------------------------------------------------------------------------
@Composable
private fun HomeAnimatedIcon(
    progressState: androidx.compose.runtime.State<Float>,
    presence: Float,
    baseInk: Color,
    focalColor: Color,
    cutoutColor: Color,
    modifier: Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val s = size.minDimension / 24f
                val stroke = Stroke(width = 1.85f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val housePath = Path().apply {
                    moveTo(3.4f * s, 10.6f * s)
                    lineTo(11.3f * s, 3.85f * s)
                    quadraticTo(12.0f * s, 3.25f * s, 12.7f * s, 3.85f * s)
                    lineTo(20.6f * s, 10.6f * s)
                    lineTo(19.0f * s, 10.6f * s)
                    lineTo(19.0f * s, 18.6f * s)
                    quadraticTo(19.0f * s, 20.4f * s, 17.2f * s, 20.4f * s)
                    lineTo(6.8f * s, 20.4f * s)
                    quadraticTo(5.0f * s, 20.4f * s, 5.0f * s, 18.6f * s)
                    lineTo(5.0f * s, 10.6f * s)
                    close()
                }
                val doorLeft = 9.4f * s
                val doorTop = 13.0f * s
                val doorW = 5.2f * s
                val doorH = 7.4f * s
                val doorRadius = CornerRadius(1.5f * s, 1.5f * s)
                val doorClipPath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = doorLeft,
                            top = doorTop,
                            right = doorLeft + doorW,
                            bottom = doorTop + doorH,
                            topLeftCornerRadius = doorRadius,
                            topRightCornerRadius = doorRadius,
                            bottomLeftCornerRadius = CornerRadius.Zero,
                            bottomRightCornerRadius = CornerRadius.Zero
                        )
                    )
                }
                val doorwayInk = if (abs(focalColor.luminance() - baseInk.luminance()) >= 0.22f) {
                    focalColor
                } else {
                    cutoutColor
                }
                onDrawBehind {
                    val p = progressState.value
                    val hopY = if (presence > 0.01f && p in 0.001f..0.999f) {
                        -1.5f * s * lerpKeyframes(p, 0f to 0f, 0.34f to 1f, 0.72f to -0.18f, 1f to 0f)
                    } else 0f
                    val doorFillFrac = if (presence > 0.01f) {
                        DockEaseOutCubic.transform(((p - 0.08f) / 0.72f).coerceIn(0f, 1f)) * presence
                    } else 0f

                    translate(top = hopY) {
                        if (presence > 0.02f) {
                            drawPath(housePath, color = baseInk.copy(alpha = presence), style = Fill)
                        }
                        if (presence < 0.98f) {
                            drawPath(housePath, color = baseInk.copy(alpha = (1f - presence * 0.65f)), style = stroke)
                        } else {
                            drawPath(housePath, color = baseInk, style = Stroke(width = 0.8f * s, join = StrokeJoin.Round))
                        }

                        if (doorFillFrac > 0.02f) {
                            val currentH = doorH * doorFillFrac
                            clipPath(doorClipPath) {
                                drawRect(
                                    color = doorwayInk.copy(alpha = presence),
                                    topLeft = Offset(doorLeft, doorTop + doorH - currentH),
                                    size = Size(doorW, currentH)
                                )
                            }
                        } else {
                            drawRoundRect(
                                color = baseInk.copy(alpha = 0.78f),
                                topLeft = Offset(doorLeft, doorTop),
                                size = Size(doorW, doorH),
                                cornerRadius = doorRadius,
                                style = Stroke(width = 1.45f * s)
                            )
                        }
                    }
                }
            }
    ) {}
}

// ---------------------------------------------------------------------------
// 2. SEARCH — Magnifying glass (inspection tilt + lens pop + specular glint)
// ---------------------------------------------------------------------------
@Composable
private fun SearchAnimatedIcon(
    progressState: androidx.compose.runtime.State<Float>,
    presence: Float,
    baseInk: Color,
    focalColor: Color,
    modifier: Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val s = size.minDimension / 24f
                val lensCenter = Offset(10.6f * s, 10.6f * s)
                val lensRadius = 6.1f * s
                val handleStart = Offset(15.2f * s, 15.2f * s)
                val handleEnd = Offset(20.0f * s, 20.0f * s)
                val lensStrokeUnselected = Stroke(width = 1.85f * s, cap = StrokeCap.Round)
                val lensStrokeSelected = Stroke(width = 2.40f * s, cap = StrokeCap.Round)
                val glintStroke = Stroke(width = 1.65f * s, cap = StrokeCap.Round)
                val glintInset = 2.15f * s
                val glintRectSize = Size((lensRadius - glintInset) * 2f, (lensRadius - glintInset) * 2f)
                val glintTopLeft = Offset(
                    lensCenter.x - lensRadius + glintInset,
                    lensCenter.y - lensRadius + glintInset
                )
                onDrawBehind {
                    val p = progressState.value
                    val activeBurst = presence > 0.01f && p in 0.001f..0.999f
                    val angle = if (activeBurst) {
                        lerpKeyframes(p, 0.00f to 0f, 0.28f to -14f, 0.66f to 6f, 1.00f to 0f)
                    } else 0f
                    val lensPop = if (activeBurst) {
                        lerpKeyframes(p, 0.00f to 1f, 0.36f to 1.12f, 0.72f to 0.98f, 1.00f to 1f)
                    } else 1f
                    val glintSweep = if (presence > 0.01f) {
                        DockEaseOutCubic.transform(p.coerceIn(0f, 1f))
                    } else 0f

                    rotate(degrees = angle, pivot = handleEnd) {
                        // Handle
                        drawLine(
                            color = if (presence > 0.5f) lerp(baseInk, focalColor, presence * 0.25f) else baseInk,
                            start = handleStart,
                            end = handleEnd,
                            strokeWidth = (1.95f + presence * 0.45f) * s,
                            cap = StrokeCap.Round
                        )
                        scale(scale = lensPop, pivot = lensCenter) {
                            if (presence > 0.02f) {
                                drawCircle(
                                    color = baseInk.copy(alpha = 0.11f * presence),
                                    radius = lensRadius,
                                    center = lensCenter
                                )
                            }
                            drawCircle(
                                color = baseInk,
                                radius = lensRadius,
                                center = lensCenter,
                                style = if (presence > 0.5f) lensStrokeSelected else lensStrokeUnselected
                            )
                            // Curved specular glint sweeping along inner top-left arc
                            if (presence > 0.05f) {
                                val startDeg = 188f + (glintSweep * 24f)
                                val sweepDeg = if (activeBurst) {
                                    lerpKeyframes(p, 0f to 18f, 0.45f to 68f, 1f to 48f)
                                } else 48f
                                drawArc(
                                    color = focalColor.copy(alpha = (0.90f * presence).coerceIn(0f, 1f)),
                                    startAngle = startDeg,
                                    sweepAngle = sweepDeg,
                                    useCenter = false,
                                    topLeft = glintTopLeft,
                                    size = glintRectSize,
                                    style = glintStroke
                                )
                            }
                        }
                    }
                }
            }
    ) {}
}

// ---------------------------------------------------------------------------
// 3. HISTORY — Counter-clockwise rewind arc + clock hands
// ---------------------------------------------------------------------------
@Composable
private fun HistoryAnimatedIcon(
    progressState: androidx.compose.runtime.State<Float>,
    presence: Float,
    baseInk: Color,
    focalColor: Color,
    modifier: Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val s = size.minDimension / 24f
                val center = Offset(12.2f * s, 12.0f * s)
                val arcRadius = 8.1f * s
                val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
                val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
                val baseArcStroke = Stroke(width = 1.85f * s, cap = StrokeCap.Round)
                val activeArcStroke = Stroke(width = 2.20f * s, cap = StrokeCap.Round)
                val arrowPath = Path().apply {
                    moveTo(3.4f * s, 7.1f * s)
                    lineTo(4.05f * s, 11.45f * s)
                    lineTo(8.3f * s, 10.75f * s)
                }
                val arrowStroke = Stroke(width = 1.85f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val activeArrowStroke = Stroke(width = 2.15f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                onDrawBehind {
                    val p = progressState.value
                    val activeBurst = presence > 0.01f && p in 0.001f..0.999f
                    val arcRotation = if (activeBurst) {
                        -360f * (1f - DockEaseOutBack.transform(p))
                    } else 0f
                    val minuteRot = if (activeBurst) {
                        -180f * (1f - DockEaseOutBack.transform(((p - 0.05f) / 0.90f).coerceIn(0f, 1f)))
                    } else 0f

                    // Subtle inner clock-dial fill matching active dock visual weight
                    if (presence > 0.02f) {
                        drawCircle(
                            color = baseInk.copy(alpha = 0.11f * presence),
                            radius = arcRadius,
                            center = center
                        )
                    }

                    // Outer rewind arc + arrowhead whipping counter-clockwise
                    rotate(degrees = arcRotation, pivot = center) {
                        drawArc(
                            color = baseInk,
                            startAngle = -168f,
                            sweepAngle = 296f,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = if (presence > 0.5f) activeArcStroke else baseArcStroke
                        )
                        drawPath(
                            arrowPath,
                            color = baseInk,
                            style = if (presence > 0.5f) activeArrowStroke else arrowStroke
                        )
                    }

                    // Hour hand (steady anchor)
                    drawLine(
                        color = baseInk,
                        start = center,
                        end = Offset(center.x, center.y - 4.4f * s),
                        strokeWidth = 1.85f * s,
                        cap = StrokeCap.Round
                    )

                    // Minute hand sweeping backward into place in accent color when active
                    val handColor = lerp(baseInk, focalColor, presence)
                    rotate(degrees = minuteRot, pivot = center) {
                        drawLine(
                            color = handColor,
                            start = center,
                            end = Offset(center.x + 3.2f * s, center.y + 2.3f * s),
                            strokeWidth = (1.75f + presence * 0.2f) * s,
                            cap = StrokeCap.Round
                        )
                    }

                    // Center pivot dot
                    drawCircle(
                        color = handColor,
                        radius = (1.2f + presence * 0.3f) * s,
                        center = center
                    )
                }
            }
    ) {}
}

// ---------------------------------------------------------------------------
// 4. SETTINGS — 8-tooth cog/gear (+60° detent spin + pulsing inner hub ring)
// ---------------------------------------------------------------------------
@Composable
private fun SettingsAnimatedIcon(
    progressState: androidx.compose.runtime.State<Float>,
    presence: Float,
    baseInk: Color,
    focalColor: Color,
    cutoutColor: Color,
    modifier: Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val s = size.minDimension / 24f
                val cx = 12f * s
                val cy = 12f * s
                val center = Offset(cx, cy)
                val gearPath = Path().apply {
                    val teeth = 8
                    val rOuter = 9.4f * s
                    val rInner = 6.95f * s
                    val step = (2.0 * PI) / teeth
                    for (i in 0 until teeth) {
                        val a0 = i * step
                        val p1 = a0 - step * 0.24
                        val p2 = a0 - step * 0.14
                        val p3 = a0 + step * 0.14
                        val p4 = a0 + step * 0.24
                        val x1 = (cx + cos(p1) * rInner).toFloat()
                        val y1 = (cy + sin(p1) * rInner).toFloat()
                        val x2 = (cx + cos(p2) * rOuter).toFloat()
                        val y2 = (cy + sin(p2) * rOuter).toFloat()
                        val x3 = (cx + cos(p3) * rOuter).toFloat()
                        val y3 = (cy + sin(p3) * rOuter).toFloat()
                        val x4 = (cx + cos(p4) * rInner).toFloat()
                        val y4 = (cy + sin(p4) * rInner).toFloat()
                        if (i == 0) moveTo(x1, y1) else lineTo(x1, y1)
                        lineTo(x2, y2)
                        lineTo(x3, y3)
                        lineTo(x4, y4)
                    }
                    close()
                }
                val outerStroke = Stroke(width = 1.65f * s, join = StrokeJoin.Round)
                val hubInk = if (abs(focalColor.luminance() - baseInk.luminance()) >= 0.22f) {
                    focalColor
                } else {
                    cutoutColor
                }
                onDrawBehind {
                    val p = progressState.value
                    val rotDeg = if (presence > 0.01f && p in 0.001f..0.999f) {
                        60f * DockEaseOutBack.transform(p)
                    } else 0f
                    val hubRadius = if (presence > 0.01f && p in 0.001f..0.999f) {
                        (3.05f + 0.55f * pulseBell(p)) * s
                    } else {
                        3.05f * s
                    }

                    rotate(degrees = rotDeg, pivot = center) {
                        if (presence > 0.02f) {
                            drawPath(gearPath, color = baseInk.copy(alpha = presence), style = Fill)
                        }
                        drawPath(
                            gearPath,
                            color = baseInk.copy(alpha = if (presence > 0.5f) 1f else 0.92f),
                            style = if (presence > 0.5f) Stroke(width = 0.7f * s, join = StrokeJoin.Round) else outerStroke
                        )
                    }

                    // Inner hub ring pulsing cleanly
                    if (presence > 0.05f) {
                        drawCircle(
                            color = cutoutColor.copy(alpha = presence),
                            radius = hubRadius,
                            center = center
                        )
                        drawCircle(
                            color = hubInk.copy(alpha = presence),
                            radius = (1.65f + 0.25f * pulseBell(p)) * s,
                            center = center
                        )
                    } else {
                        drawCircle(
                            color = baseInk,
                            radius = 2.95f * s,
                            center = center,
                            style = Stroke(width = 1.7f * s)
                        )
                    }
                }
            }
    ) {}
}

// ---------------------------------------------------------------------------
// 5. VAULT — Padlock (shackle pops up -2.2dp and snaps locked + keyhole glow)
// ---------------------------------------------------------------------------
@Composable
private fun VaultAnimatedIcon(
    progressState: androidx.compose.runtime.State<Float>,
    presence: Float,
    baseInk: Color,
    focalColor: Color,
    cutoutColor: Color,
    modifier: Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val s = size.minDimension / 24f
                val bodyTopLeft = Offset(4.8f * s, 10.6f * s)
                val bodySize = Size(14.4f * s, 10.0f * s)
                val bodyRadius = CornerRadius(3.0f * s, 3.0f * s)
                val bodyStroke = Stroke(width = 1.8f * s, join = StrokeJoin.Round)
                val shacklePath = Path().apply {
                    moveTo(8.1f * s, 10.8f * s)
                    lineTo(8.1f * s, 7.6f * s)
                    cubicTo(
                        8.1f * s, 3.2f * s,
                        15.9f * s, 3.2f * s,
                        15.9f * s, 7.6f * s
                    )
                    lineTo(15.9f * s, 10.8f * s)
                }
                val shackleStroke = Stroke(width = 2.0f * s, cap = StrokeCap.Round)
                val keyholeCenter = Offset(12.0f * s, 14.9f * s)
                val keyholeInk = if (abs(focalColor.luminance() - baseInk.luminance()) >= 0.22f) {
                    focalColor
                } else {
                    cutoutColor
                }
                onDrawBehind {
                    val p = progressState.value
                    val activeBurst = presence > 0.01f && p in 0.001f..0.999f
                    val shackleLift = if (activeBurst) {
                        -2.2f * s * lerpKeyframes(p, 0.00f to 0f, 0.30f to 1f, 0.62f to -0.14f, 0.80f to 0.05f, 1.00f to 0f)
                    } else 0f
                    val bodySquashY = if (activeBurst) {
                        lerpKeyframes(p, 0.00f to 1f, 0.54f to 1f, 0.66f to 0.93f, 0.84f to 1.02f, 1.00f to 1f)
                    } else 1f
                    val keyholePulse = if (activeBurst) {
                        lerpKeyframes(p, 0.00f to 1f, 0.68f to 1.28f, 1.00f to 1f)
                    } else 1f

                    // Shackle pops upward then snaps shut
                    translate(top = shackleLift) {
                        drawPath(shacklePath, color = baseInk, style = shackleStroke)
                    }

                    // Lock body with subtle impact squash on lock click
                    scale(scaleX = 1f, scaleY = bodySquashY, pivot = Offset(12f * s, 20.6f * s)) {
                        if (presence > 0.02f) {
                            drawRoundRect(
                                color = baseInk.copy(alpha = presence),
                                topLeft = bodyTopLeft,
                                size = bodySize,
                                cornerRadius = bodyRadius
                            )
                        }
                        if (presence < 0.98f) {
                            drawRoundRect(
                                color = baseInk,
                                topLeft = bodyTopLeft,
                                size = bodySize,
                                cornerRadius = bodyRadius,
                                style = bodyStroke
                            )
                        }
                        // Keyhole
                        val keyColor = lerp(baseInk, keyholeInk, presence)
                        if (presence > 0.2f && activeBurst) {
                            drawCircle(
                                color = keyholeInk.copy(alpha = 0.28f * pulseBell(p)),
                                radius = (2.75f * keyholePulse) * s,
                                center = keyholeCenter
                            )
                        }
                        drawCircle(
                            color = keyColor,
                            radius = (1.4f * keyholePulse) * s,
                            center = keyholeCenter
                        )
                        drawLine(
                            color = keyColor,
                            start = Offset(12.0f * s, 15.6f * s),
                            end = Offset(12.0f * s, 17.8f * s),
                            strokeWidth = 1.45f * s,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
    ) {}
}

// ---------------------------------------------------------------------------
// 6. PLAYLISTS — 3 horizontal bars (staggered ripple) + bottom-right play triangle
// ---------------------------------------------------------------------------
@Composable
private fun PlaylistsAnimatedIcon(
    progressState: androidx.compose.runtime.State<Float>,
    presence: Float,
    baseInk: Color,
    focalColor: Color,
    modifier: Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val s = size.minDimension / 24f
                val leftX = 3.5f * s
                val barThickness = (2.05f * s)
                val playCenter = Offset(17.1f * s, 16.5f * s)
                val playPath = Path().apply {
                    moveTo(14.5f * s, 13.4f * s)
                    lineTo(20.6f * s, 16.5f * s)
                    lineTo(14.5f * s, 19.6f * s)
                    close()
                }
                val playStroke = Stroke(width = 0.8f * s, join = StrokeJoin.Round)
                onDrawBehind {
                    val p = progressState.value
                    val activeBurst = presence > 0.01f && p in 0.001f..0.999f
                    val r1 = if (activeBurst) pulseBell(((p - 0.00f) / 0.48f).coerceIn(0f, 1f)) else 0f
                    val r2 = if (activeBurst) pulseBell(((p - 0.14f) / 0.48f).coerceIn(0f, 1f)) else 0f
                    val r3 = if (activeBurst) pulseBell(((p - 0.28f) / 0.48f).coerceIn(0f, 1f)) else 0f
                    val w1 = (15.5f + r1 * 1.9f) * s
                    val w2 = (15.5f - r2 * 2.2f) * s
                    val w3 = (8.6f + r3 * 2.0f) * s

                    drawLine(
                        color = baseInk,
                        start = Offset(leftX, 6.8f * s),
                        end = Offset(leftX + w1, 6.8f * s),
                        strokeWidth = barThickness,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = baseInk,
                        start = Offset(leftX, 11.7f * s),
                        end = Offset(leftX + w2, 11.7f * s),
                        strokeWidth = barThickness,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = baseInk,
                        start = Offset(leftX, 16.6f * s),
                        end = Offset(leftX + w3, 16.6f * s),
                        strokeWidth = barThickness,
                        cap = StrokeCap.Round
                    )

                    val triScale = if (activeBurst) {
                        lerpKeyframes(p, 0.00f to 0.85f, 0.56f to 1.15f, 0.82f to 0.98f, 1.00f to 1.00f)
                    } else 1f
                    val triColor = lerp(baseInk, focalColor, presence)
                    scale(scale = triScale, pivot = playCenter) {
                        drawPath(playPath, color = triColor, style = Fill)
                        drawPath(playPath, color = triColor, style = playStroke)
                    }
                }
            }
    ) {}
}

// ---------------------------------------------------------------------------
// 7. ALL_VIDEOS — Layered stacked video frames + centered play triangle
// ---------------------------------------------------------------------------
@Composable
private fun AllVideosAnimatedIcon(
    progressState: androidx.compose.runtime.State<Float>,
    presence: Float,
    baseInk: Color,
    focalColor: Color,
    cutoutColor: Color,
    modifier: Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val s = size.minDimension / 24f
                val frontLeft = 6.6f * s
                val frontTop = 6.6f * s
                val frontW = 14.0f * s
                val frontH = 14.0f * s
                val frontRadius = CornerRadius(2.9f * s, 2.9f * s)
                val cardStroke = Stroke(width = 1.75f * s, join = StrokeJoin.Round)
                val rearPath = Path().apply {
                    moveTo(3.4f * s, 16.2f * s)
                    lineTo(3.4f * s, 6.2f * s)
                    quadraticTo(3.4f * s, 3.4f * s, 6.2f * s, 3.4f * s)
                    lineTo(16.2f * s, 3.4f * s)
                }
                val rearStroke = Stroke(width = 1.75f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val playCenter = Offset(13.8f * s, 13.6f * s)
                val playPath = Path().apply {
                    moveTo(11.6f * s, 10.6f * s)
                    lineTo(16.8f * s, 13.6f * s)
                    lineTo(11.6f * s, 16.6f * s)
                    close()
                }
                val triInk = if (abs(focalColor.luminance() - baseInk.luminance()) >= 0.22f) {
                    focalColor
                } else {
                    cutoutColor
                }
                onDrawBehind {
                    val p = progressState.value
                    val activeBurst = presence > 0.01f && p in 0.001f..0.999f
                    val fanOffset = if (activeBurst) {
                        -1.6f * s * lerpKeyframes(p, 0.00f to 0f, 0.36f to 1f, 0.72f to -0.15f, 1.00f to 0f)
                    } else 0f
                    val triScale = if (activeBurst) {
                        lerpKeyframes(p, 0.00f to 0.72f, 0.44f to 1.16f, 0.76f to 0.97f, 1.00f to 1.00f)
                    } else 1f

                    // Rear offset frame fanning gently outward
                    translate(left = fanOffset, top = fanOffset) {
                        drawPath(rearPath, color = baseInk.copy(alpha = 0.72f + presence * 0.28f), style = rearStroke)
                    }

                    // Front rounded video card
                    if (presence > 0.02f) {
                        drawRoundRect(
                            color = baseInk.copy(alpha = presence),
                            topLeft = Offset(frontLeft, frontTop),
                            size = Size(frontW, frontH),
                            cornerRadius = frontRadius
                        )
                    }
                    if (presence < 0.98f) {
                        drawRoundRect(
                            color = baseInk,
                            topLeft = Offset(frontLeft, frontTop),
                            size = Size(frontW, frontH),
                            cornerRadius = frontRadius,
                            style = cardStroke
                        )
                    }

                    // Centered play triangle punch-in
                    val playColor = lerp(baseInk, triInk, presence)
                    scale(scale = triScale, pivot = playCenter) {
                        drawPath(playPath, color = playColor, style = Fill)
                    }
                }
            }
    ) {}
}

// ---------------------------------------------------------------------------
// 8. FAVORITES — Heart (self-contained double-heartbeat + clipped diagonal sheen)
// ---------------------------------------------------------------------------
@Composable
private fun FavoritesAnimatedIcon(
    progressState: androidx.compose.runtime.State<Float>,
    presence: Float,
    baseInk: Color,
    focalColor: Color,
    modifier: Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val s = size.minDimension / 24f
                val center = Offset(12.0f * s, 12.6f * s)
                val heartPath = Path().apply {
                    moveTo(12.0f * s, 20.1f * s)
                    cubicTo(
                        11.4f * s, 19.6f * s,
                        3.8f * s, 14.3f * s,
                        3.8f * s, 9.1f * s
                    )
                    cubicTo(
                        3.8f * s, 5.8f * s,
                        6.4f * s, 4.1f * s,
                        8.9f * s, 4.1f * s
                    )
                    cubicTo(
                        10.4f * s, 4.1f * s,
                        11.4f * s, 4.9f * s,
                        12.0f * s, 5.9f * s
                    )
                    cubicTo(
                        12.6f * s, 4.9f * s,
                        13.6f * s, 4.1f * s,
                        15.1f * s, 4.1f * s
                    )
                    cubicTo(
                        17.6f * s, 4.1f * s,
                        20.2f * s, 5.8f * s,
                        20.2f * s, 9.1f * s
                    )
                    cubicTo(
                        20.2f * s, 14.3f * s,
                        12.6f * s, 19.6f * s,
                        12.0f * s, 20.1f * s
                    )
                    close()
                }
                val heartStroke = Stroke(width = 1.85f * s, join = StrokeJoin.Round)
                val sheenBaseColor = if (focalColor.luminance() > 0.72f) {
                    Color(0xFF334155)
                } else {
                    Color.White
                }
                val sheenMaxAlpha = if (focalColor.luminance() > 0.72f) 0.28f else 0.48f
                val sheenWidth = 10.0f * s
                val sheenHeight = 28.0f * s
                val sheenTopLeft = Offset(center.x - sheenWidth * 0.5f, center.y - sheenHeight * 0.5f)
                val sheenSize = Size(sheenWidth, sheenHeight)
                val sheenBrush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        sheenBaseColor.copy(alpha = sheenMaxAlpha),
                        Color.Transparent
                    ),
                    start = Offset(sheenTopLeft.x, center.y),
                    end = Offset(sheenTopLeft.x + sheenWidth, center.y)
                )
                onDrawBehind {
                    val p = progressState.value
                    val activeBurst = presence > 0.01f && p in 0.001f..0.999f
                    val beatScale = if (activeBurst) {
                        lerpKeyframes(
                            p,
                            0.00f to 1.00f,
                            0.18f to 1.20f,
                            0.40f to 0.93f,
                            0.64f to 1.08f,
                            1.00f to 1.00f
                        )
                    } else 1f
                    val tiltDeg = if (activeBurst) {
                        lerpKeyframes(
                            p,
                            0.00f to 0f,
                            0.22f to -5f,
                            0.58f to 3f,
                            1.00f to 0f
                        )
                    } else 0f
                    val fillColor = lerp(baseInk, focalColor, presence)

                    rotate(degrees = tiltDeg, pivot = center) {
                        scale(scale = beatScale, pivot = center) {
                            if (presence > 0.02f) {
                                drawPath(heartPath, color = fillColor.copy(alpha = presence), style = Fill)
                                if (activeBurst && p in 0.12f..0.82f) {
                                    val sp = ((p - 0.12f) / 0.70f).coerceIn(0f, 1f)
                                    val sheenAlpha = sin(sp * PI).toFloat().coerceIn(0f, 1f) * presence
                                    val travel = (sp * 2f - 1f) * 11.5f * s
                                    clipPath(heartPath) {
                                        translate(left = travel, top = -travel * 0.85f) {
                                            rotate(degrees = -36f, pivot = center) {
                                                drawRect(
                                                    brush = sheenBrush,
                                                    topLeft = sheenTopLeft,
                                                    size = sheenSize,
                                                    alpha = sheenAlpha
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (presence < 0.98f) {
                                drawPath(heartPath, color = baseInk, style = heartStroke)
                            }
                        }
                    }
                }
            }
    ) {}
}
