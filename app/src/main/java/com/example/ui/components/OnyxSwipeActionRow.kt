package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.contrastContentColor
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot

enum class OnyxSwipeActionTone {
    DESTRUCTIVE,
    ACCENT,
    UTILITY
}

data class OnyxSwipeAction(
    val label: String,
    val icon: ImageVector,
    val tone: OnyxSwipeActionTone,
    val onTrigger: () -> Unit
)

/**
 * Reusable physics-driven snap-back swipe row for Onyx lists.
 *
 * Key properties:
 * - Edge-Back Protection: touches starting within 24.dp of left/right edges are ignored immediately.
 * - Scroll-Safe Horizontal Lock: locks horizontally only after crossing touch slop with
 *   `abs(dx) > abs(dy) * 1.35f`, yielding smoothly to vertical LazyColumn scrolling otherwise.
 * - Rubber-Band Travel: 72.dp trigger threshold with damped resistance up to ~104.dp cap.
 * - Crisp Haptic Tick: fires once on entering the armed state, resets if dragged back below 72.dp.
 * - Zero Idle Overdraw: background action pill is composed only while `abs(offsetX) > 1f`.
 */
@Composable
fun OnyxSwipeActionRow(
    enabled: Boolean,
    startAction: OnyxSwipeAction?,
    endAction: OnyxSwipeAction?,
    modifier: Modifier = Modifier,
    pillCornerRadius: Dp = 16.dp,
    pillHorizontalMargin: Dp = 12.dp,
    content: @Composable () -> Unit
) {
    val hasStart = startAction != null
    val hasEnd = endAction != null
    val isInteractive = enabled && (hasStart || hasEnd)

    val latestStartAction by rememberUpdatedState(startAction)
    val latestEndAction by rememberUpdatedState(endAction)

    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    val thresholdPx = remember(density) { with(density) { 72.dp.toPx() } }
    val maxCapPx = remember(density) { with(density) { 104.dp.toPx() } }
    val edgeExclusionPx = remember(density) { with(density) { 24.dp.toPx() } }

    val offsetX = remember { Animatable(0f) }
    var containerWidthPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(isInteractive) {
        if (!isInteractive && offsetX.value != 0f) {
            offsetX.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    val gestureModifier = if (isInteractive) {
        Modifier.pointerInput(enabled, hasStart, hasEnd, thresholdPx, maxCapPx, edgeExclusionPx) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val widthPx = containerWidthPx
                if (widthPx <= 0 ||
                    down.position.x < edgeExclusionPx ||
                    down.position.x > widthPx - edgeExclusionPx
                ) {
                    return@awaitEachGesture
                }

                val pointerId = down.id
                val touchSlop = viewConfiguration.touchSlop
                var totalDx = 0f
                var totalDy = 0f
                var horizontalLocked = false
                var rawDragX = 0f
                var wasArmed = false
                var wasCancelled = false

                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break

                    if (!change.pressed) {
                        if (horizontalLocked) {
                            change.consume()
                        }
                        break
                    }

                    val delta = change.positionChange()
                    if (!horizontalLocked) {
                        if (change.isConsumed) {
                            wasCancelled = true
                            break
                        }
                        totalDx += delta.x
                        totalDy += delta.y
                        val distance = hypot(totalDx, totalDy)
                        if (distance > touchSlop) {
                            val wantsRight = totalDx > 0f && latestStartAction != null
                            val wantsLeft = totalDx < 0f && latestEndAction != null
                            val isHorizontalIntent = abs(totalDx) > abs(totalDy) * 1.35f
                            if (isHorizontalIntent && (wantsRight || wantsLeft)) {
                                horizontalLocked = true
                                rawDragX = totalDx
                                change.consume()
                                val visual = computeRubberBandOffset(
                                    rawDrag = rawDragX,
                                    allowRight = latestStartAction != null,
                                    allowLeft = latestEndAction != null,
                                    thresholdPx = thresholdPx,
                                    maxCapPx = maxCapPx
                                )
                                coroutineScope.launch { offsetX.snapTo(visual) }
                                val nowArmed = abs(visual) >= thresholdPx
                                if (nowArmed && !wasArmed) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    wasArmed = true
                                } else if (!nowArmed && wasArmed) {
                                    wasArmed = false
                                }
                            } else {
                                // Yield immediately to vertical LazyColumn scroll or disabled direction
                                return@awaitEachGesture
                            }
                        }
                    } else {
                        if (change.isConsumed) {
                            wasCancelled = true
                            break
                        }
                        change.consume()
                        rawDragX += delta.x
                        val visual = computeRubberBandOffset(
                            rawDrag = rawDragX,
                            allowRight = latestStartAction != null,
                            allowLeft = latestEndAction != null,
                            thresholdPx = thresholdPx,
                            maxCapPx = maxCapPx
                        )
                        coroutineScope.launch { offsetX.snapTo(visual) }
                        val nowArmed = abs(visual) >= thresholdPx
                        if (nowArmed && !wasArmed) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            wasArmed = true
                        } else if (!nowArmed && wasArmed) {
                            wasArmed = false
                        }
                    }
                }

                if (horizontalLocked) {
                    val finalVisual = computeRubberBandOffset(
                        rawDrag = rawDragX,
                        allowRight = latestStartAction != null,
                        allowLeft = latestEndAction != null,
                        thresholdPx = thresholdPx,
                        maxCapPx = maxCapPx
                    )
                    val armedOnRelease = !wasCancelled && abs(finalVisual) >= thresholdPx
                    val actionToFire = when {
                        !armedOnRelease -> null
                        finalVisual > 0f -> latestStartAction
                        finalVisual < 0f -> latestEndAction
                        else -> null
                    }
                    actionToFire?.onTrigger?.invoke()
                    coroutineScope.launch {
                        offsetX.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = 0.78f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                }
            }
        }
    } else {
        Modifier
    }

    val currentOffset = offsetX.value
    val showBackground = abs(currentOffset) > 1f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { containerWidthPx = it.width }
            .then(gestureModifier)
    ) {
        if (showBackground) {
            val revealingRight = currentOffset > 0f
            val activeAction = if (revealingRight) startAction else endAction
            if (activeAction != null) {
                val absOffset = abs(currentOffset)
                val progress = (absOffset / thresholdPx).coerceIn(0f, 1f)
                val isArmed = absOffset >= thresholdPx
                SwipeRevealPillBackground(
                    action = activeAction,
                    alignment = if (revealingRight) Alignment.CenterStart else Alignment.CenterEnd,
                    exposedWidthDp = with(density) { absOffset.toDp() },
                    progress = progress,
                    isArmed = isArmed,
                    cornerRadius = pillCornerRadius,
                    horizontalMargin = pillHorizontalMargin,
                    modifier = Modifier.matchParentSize()
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationX = offsetX.value
                }
        ) {
            content()
        }
    }
}

private fun computeRubberBandOffset(
    rawDrag: Float,
    allowRight: Boolean,
    allowLeft: Boolean,
    thresholdPx: Float,
    maxCapPx: Float
): Float {
    if (rawDrag > 0f && !allowRight) return 0f
    if (rawDrag < 0f && !allowLeft) return 0f
    val absRaw = abs(rawDrag)
    val visualAbs = if (absRaw <= thresholdPx) {
        absRaw
    } else {
        val excess = absRaw - thresholdPx
        val extraSpan = (maxCapPx - thresholdPx).coerceAtLeast(1f)
        thresholdPx + extraSpan * (1f - exp(-excess / (thresholdPx * 0.9f)))
    }
    return if (rawDrag >= 0f) visualAbs else -visualAbs
}

@Composable
private fun SwipeRevealPillBackground(
    action: OnyxSwipeAction,
    alignment: Alignment,
    exposedWidthDp: Dp,
    progress: Float,
    isArmed: Boolean,
    cornerRadius: Dp,
    horizontalMargin: Dp,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isLight = onyxTheme.isLightTheme
    val accent = onyxTheme.accentColor

    val armedPopScale by animateFloatAsState(
        targetValue = if (isArmed) 1.06f else 1.0f,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "SwipePillArmedScale"
    )
    val pillScale = (0.80f + 0.20f * progress) * armedPopScale
    val pillAlpha = (progress * 1.35f).coerceIn(0f, 1f)

    val pillShape = RoundedCornerShape(cornerRadius)
    val containerColor: Color
    val borderColor: Color
    val contentTint: Color

    when (action.tone) {
        OnyxSwipeActionTone.DESTRUCTIVE -> {
            if (isLight) {
                containerColor = if (isArmed) Color(0xFFDC2626) else Color(0xFFFEE2E2)
                borderColor = Color(0xFFDC2626).copy(alpha = if (isArmed) 0.92f else 0.36f)
                contentTint = if (isArmed) Color.White else Color(0xFFB91C1C)
            } else {
                containerColor = if (isArmed) Color(0xFF6B1D29) else Color(0xFF3E141C)
                borderColor = NocturneCoral.copy(alpha = if (isArmed) 0.85f else 0.44f)
                contentTint = if (isArmed) Color.White else NocturneCoral
            }
        }

        OnyxSwipeActionTone.ACCENT -> {
            if (isLight) {
                containerColor = if (isArmed) accent else accent.copy(alpha = 0.16f)
                borderColor = accent.copy(alpha = if (isArmed) 0.92f else 0.42f)
                contentTint = if (isArmed) contrastContentColor(accent) else Color(0xFF14171F)
            } else {
                containerColor = if (isArmed) {
                    accent.copy(alpha = 0.28f)
                } else {
                    accent.copy(alpha = 0.15f)
                }
                borderColor = accent.copy(alpha = if (isArmed) 0.86f else 0.48f)
                contentTint = if (isArmed) Color.White else accent
            }
        }

        OnyxSwipeActionTone.UTILITY -> {
            if (isLight) {
                containerColor = if (isArmed) Color(0xFFE5EAF2) else Color(0xFFF1F4F9)
                borderColor = if (isArmed) {
                    accent.copy(alpha = 0.58f)
                } else {
                    onyxTheme.glassBorderColor
                }
                contentTint = Color(0xFF14171F)
            } else {
                containerColor = if (isArmed) {
                    Color.White.copy(alpha = 0.14f)
                } else {
                    onyxTheme.glassSurfaceColor
                }
                borderColor = if (isArmed) {
                    accent.copy(alpha = 0.62f)
                } else {
                    onyxTheme.glassBorderColor
                }
                contentTint = TextPrimary
            }
        }
    }

    Box(modifier = modifier) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(alignment)
                .fillMaxHeight()
                .width(exposedWidthDp)
                .clipToBounds()
                .padding(vertical = 4.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .wrapContentWidth(unbounded = true)
                    .padding(horizontal = horizontalMargin.coerceAtMost(8.dp))
                    .widthIn(min = 58.dp)
                    .graphicsLayer {
                        scaleX = pillScale
                        scaleY = pillScale
                        alpha = pillAlpha
                    }
                    .clip(pillShape)
                    .background(containerColor)
                    .border(
                        width = if (isArmed) 1.25.dp else 0.9.dp,
                        color = borderColor,
                        shape = pillShape
                    )
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = action.label,
                    tint = contentTint,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = action.label,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = contentTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
