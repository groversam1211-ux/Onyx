package com.example.ui.components

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.contrastContentColor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln

/**
 * Shared LazyColumn item removal / placement animation specs used across Home Folders,
 * Folder Videos, Search, History, Private Vault, and Library so every swipeable list
 * glides up at the exact same smooth, non-bouncy speed.
 */
val OnyxSwipePlacementSpec = spring(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 360f,
    visibilityThreshold = IntOffset.VisibilityThreshold
)

val OnyxSwipeFadeOutSpec: FiniteAnimationSpec<Float>? = null

val OnyxSwipeFadeInSpec = tween<Float>(
    durationMillis = 160,
    easing = FastOutSlowInEasing
)

enum class OnyxSwipeActionTone {
    DESTRUCTIVE,
    ACCENT,
    UTILITY
}

@Immutable
data class OnyxSwipeAction(
    val label: String,
    val icon: ImageVector,
    val tone: OnyxSwipeActionTone,
    val dismissOnTrigger: Boolean = false,
    val onTrigger: () -> Unit
)

private class SwipeSpringJobHolder {
    var job: Job? = null
}

/**
 * Zero-recomposition 120Hz/144Hz snap-back swipe row for Onyx lists.
 *
 * Performance & physics architecture:
 * - Zero composition reads of `offsetPx` during drag (drives foreground translation, background
 *   gutter clipping, pill alpha, scale, and shift purely in Draw / GPU `graphicsLayer` phases).
 * - Synchronous pointer tracking via `mutableFloatStateOf(0f)` with zero per-frame coroutine launches.
 * - Background action pill is composed ONLY while `isSwiping == true` (zero idle overdraw).
 * - 24.dp left/right edge-back exclusion zone protects Android's system back gesture.
 * - Horizontal drag locks after touch slop only when `abs(dx) > abs(dy) * 1.25f`, starting smoothly
 *   from `0f` post-lock (no touch-slop jump), with 1:1 tracking to 68.dp and smooth asymptotic
 *   rubber-band damping up to ~112.dp.
 * - Single haptic tick on crossing 68.dp with hysteresis reset below 60.dp to prevent chatter.
 */
@Composable
fun OnyxSwipeActionRow(
    enabled: Boolean,
    startAction: OnyxSwipeAction?,
    endAction: OnyxSwipeAction?,
    modifier: Modifier = Modifier,
    pillCornerRadius: Dp = 16.dp,
    pillHorizontalMargin: Dp = 10.dp,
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

    val armThresholdPx = remember(density) { with(density) { 68.dp.toPx() } }
    val disarmThresholdPx = remember(density) { with(density) { 60.dp.toPx() } }
    val maxExtraPx = remember(density) { with(density) { 44.dp.toPx() } } // 68dp + 44dp = 112dp cap
    val rubberStiffnessPx = remember(density) { with(density) { 56.dp.toPx() } }
    val edgeExclusionPx = remember(density) { with(density) { 24.dp.toPx() } }

    // Live GPU-only horizontal displacement — NEVER read inside the @Composable body
    val offsetPx = remember { mutableFloatStateOf(0f) }
    // Lightweight discrete states — flip ONLY on drag start/end, side switch, or arm hysteresis
    var isSwiping by remember { mutableStateOf(false) }
    var swipeDirection by remember { mutableIntStateOf(0) } // 1 = right (startAction), -1 = left (endAction)
    var isArmed by remember { mutableStateOf(false) }
    var containerWidthPx by remember { mutableIntStateOf(0) }
    val springJobHolder = remember { SwipeSpringJobHolder() }

    LaunchedEffect(isInteractive) {
        if (!isInteractive) {
            springJobHolder.job?.cancel()
            springJobHolder.job = null
            val current = offsetPx.floatValue
            if (abs(current) > 0.5f) {
                animate(
                    initialValue = current,
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
                ) { value, _ ->
                    offsetPx.floatValue = value
                }
            }
            offsetPx.floatValue = 0f
            isArmed = false
            swipeDirection = 0
            isSwiping = false
        }
    }

    val gestureModifier = if (isInteractive) {
        Modifier.pointerInput(
            enabled,
            hasStart,
            hasEnd,
            armThresholdPx,
            disarmThresholdPx,
            maxExtraPx,
            rubberStiffnessPx,
            edgeExclusionPx
        ) {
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

                // If user catches the row mid spring-back, cancel the spring and resume seamlessly
                val existingOffset = offsetPx.floatValue
                val caughtMidSpring = springJobHolder.job?.isActive == true && abs(existingOffset) > 2f
                if (caughtMidSpring) {
                    springJobHolder.job?.cancel()
                    springJobHolder.job = null
                    horizontalLocked = true
                    isSwiping = true
                    swipeDirection = if (existingOffset > 0f) 1 else -1
                    rawDragX = invertRubberBandOffset(
                        visualOffset = existingOffset,
                        thresholdPx = armThresholdPx,
                        maxExtraPx = maxExtraPx,
                        stiffnessPx = rubberStiffnessPx
                    )
                    wasArmed = abs(existingOffset) >= armThresholdPx
                    isArmed = wasArmed
                }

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
                            val isHorizontalIntent = abs(totalDx) > abs(totalDy) * 1.25f
                            if (isHorizontalIntent && (wantsRight || wantsLeft)) {
                                // Lock horizontally and begin displacement smoothly from 0f (no jump)
                                horizontalLocked = true
                                rawDragX = 0f
                                swipeDirection = if (totalDx > 0f) 1 else -1
                                isSwiping = true
                                change.consume()
                            } else {
                                // Yield immediately to LazyColumn vertical scroll or disabled direction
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
                            thresholdPx = armThresholdPx,
                            maxExtraPx = maxExtraPx,
                            stiffnessPx = rubberStiffnessPx
                        )
                        // Synchronous GPU-phase write — zero coroutine launch, zero recomposition
                        offsetPx.floatValue = visual

                        if (visual > 0.5f && swipeDirection != 1) {
                            swipeDirection = 1
                        } else if (visual < -0.5f && swipeDirection != -1) {
                            swipeDirection = -1
                        }

                        val absVisual = abs(visual)
                        if (!wasArmed && absVisual >= armThresholdPx) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            wasArmed = true
                            isArmed = true
                        } else if (wasArmed && absVisual < disarmThresholdPx) {
                            wasArmed = false
                            isArmed = false
                        }
                    }
                }

                if (horizontalLocked) {
                    val releaseOffset = offsetPx.floatValue
                    val actionToFire = when {
                        wasCancelled || !wasArmed -> null
                        releaseOffset > 0f -> latestStartAction
                        releaseOffset < 0f -> latestEndAction
                        else -> null
                    }
                    isArmed = false

                    springJobHolder.job?.cancel()
                    if (actionToFire != null && actionToFire.dismissOnTrigger) {
                        springJobHolder.job = coroutineScope.launch {
                            val startVal = offsetPx.floatValue
                            val offscreenMagnitude = if (containerWidthPx > 0) {
                                containerWidthPx.toFloat()
                            } else {
                                armThresholdPx * 3.5f
                            }
                            val targetOffscreen = if (releaseOffset >= 0f) offscreenMagnitude else -offscreenMagnitude
                            animate(
                                initialValue = startVal,
                                targetValue = targetOffscreen,
                                animationSpec = tween(
                                    durationMillis = 95,
                                    easing = FastOutLinearInEasing
                                )
                            ) { value, _ ->
                                offsetPx.floatValue = value
                            }
                            if (isActive) {
                                swipeDirection = 0
                                isSwiping = false
                                // On the exact frame the 95ms side-exit completes, remove synchronously so
                                // lower rows immediately glide up into clean empty space (fadeOutSpec = null).
                                actionToFire.onTrigger()
                                // Keep foreground parked off-screen; safety reset only if still mounted (e.g., IO rollback).
                                delay(300L)
                                if (isActive) {
                                    offsetPx.floatValue = 0f
                                    springJobHolder.job = null
                                }
                            }
                        }
                    } else {
                        springJobHolder.job = coroutineScope.launch {
                            val startVal = offsetPx.floatValue
                            if (actionToFire != null) {
                                if (abs(startVal) > 0.5f) {
                                    animate(
                                        initialValue = startVal,
                                        targetValue = 0f,
                                        animationSpec = tween(
                                            durationMillis = 180,
                                            easing = FastOutSlowInEasing
                                        )
                                    ) { value, _ ->
                                        offsetPx.floatValue = value
                                    }
                                }
                                if (isActive) {
                                    offsetPx.floatValue = 0f
                                    swipeDirection = 0
                                    isSwiping = false
                                    springJobHolder.job = null
                                    // Fire non-dismissing action (e.g., dialog/sheet/restart) after settle so UI stays jank-free
                                    actionToFire.onTrigger()
                                }
                            } else {
                                if (abs(startVal) > 0.5f) {
                                    animate(
                                        initialValue = startVal,
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = 0.78f,
                                            stiffness = 420f
                                        )
                                    ) { value, _ ->
                                        offsetPx.floatValue = value
                                    }
                                }
                                if (isActive) {
                                    offsetPx.floatValue = 0f
                                    swipeDirection = 0
                                    isSwiping = false
                                    springJobHolder.job = null
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        Modifier
    }

    val showBackdrop by remember {
        derivedStateOf { isSwiping && swipeDirection != 0 && abs(offsetPx.floatValue) > 1f }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { containerWidthPx = it.width }
            .then(gestureModifier)
    ) {
        // Layer 1: Background action pill — composed ONLY while actively displaced (> 1px)
        if (showBackdrop) {
            val revealingRight = swipeDirection > 0
            val activeAction = if (revealingRight) startAction else endAction
            if (activeAction != null) {
                SwipeRevealPillBackground(
                    action = activeAction,
                    revealingRight = revealingRight,
                    isArmed = isArmed,
                    offsetPxState = offsetPx,
                    armThresholdPx = armThresholdPx,
                    containerWidthPx = containerWidthPx,
                    cornerRadius = pillCornerRadius,
                    horizontalMargin = pillHorizontalMargin,
                    modifier = Modifier.matchParentSize()
                )
            }
        }

        // Layer 2: Foreground row — GPU-only translationX & exit fade, zero composition reads during drag
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val off = offsetPx.floatValue
                    translationX = off
                    val fadeStart = armThresholdPx * 1.85f
                    if (containerWidthPx > 0 && abs(off) > fadeStart) {
                        val fadeSpan = (containerWidthPx.toFloat() * 0.45f).coerceAtLeast(1f)
                        val exitProgress = ((abs(off) - fadeStart) / fadeSpan).coerceIn(0f, 1f)
                        alpha = 1f - exitProgress * 0.70f
                    } else {
                        alpha = 1f
                    }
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
    maxExtraPx: Float,
    stiffnessPx: Float
): Float {
    if (rawDrag > 0f && !allowRight) return 0f
    if (rawDrag < 0f && !allowLeft) return 0f
    val absRaw = abs(rawDrag)
    val visualAbs = if (absRaw <= thresholdPx) {
        absRaw
    } else {
        val excess = absRaw - thresholdPx
        thresholdPx + maxExtraPx * (1f - exp(-excess / stiffnessPx))
    }
    return if (rawDrag >= 0f) visualAbs else -visualAbs
}

private fun invertRubberBandOffset(
    visualOffset: Float,
    thresholdPx: Float,
    maxExtraPx: Float,
    stiffnessPx: Float
): Float {
    val absVis = abs(visualOffset)
    val rawAbs = if (absVis <= thresholdPx) {
        absVis
    } else {
        val ratio = ((absVis - thresholdPx) / maxExtraPx).coerceIn(0f, 0.995f)
        thresholdPx - stiffnessPx * ln(1f - ratio)
    }
    return if (visualOffset >= 0f) rawAbs else -rawAbs
}

@Composable
private fun SwipeRevealPillBackground(
    action: OnyxSwipeAction,
    revealingRight: Boolean,
    isArmed: Boolean,
    offsetPxState: FloatState,
    armThresholdPx: Float,
    containerWidthPx: Int,
    cornerRadius: Dp,
    horizontalMargin: Dp,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isLight = onyxTheme.isLightTheme
    val accent = onyxTheme.accentColor
    val density = LocalDensity.current
    val marginPx = remember(density, horizontalMargin) { with(density) { horizontalMargin.toPx() } }

    // Keep as State<Float> (NOT delegated) so reading `.value` happens strictly inside graphicsLayer
    val armedPopScaleState = animateFloatAsState(
        targetValue = if (isArmed) 1.06f else 1.0f,
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = 520f
        ),
        label = "SwipePillArmedPop"
    )

    val pillShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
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

    // Clip strictly to the exposed gutter in the Draw phase so transparent rows never show bleed-through
    Box(
        contentAlignment = if (revealingRight) Alignment.CenterStart else Alignment.CenterEnd,
        modifier = modifier
            .drawWithContent {
                val off = offsetPxState.floatValue
                if (revealingRight && off > 0.5f) {
                    clipRect(left = 0f, top = 0f, right = off.coerceAtMost(size.width), bottom = size.height) {
                        this@drawWithContent.drawContent()
                    }
                } else if (!revealingRight && off < -0.5f) {
                    val leftEdge = (size.width + off).coerceAtLeast(0f)
                    clipRect(left = leftEdge, top = 0f, right = size.width, bottom = size.height) {
                        this@drawWithContent.drawContent()
                    }
                }
            }
            .padding(horizontal = horizontalMargin, vertical = 4.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .widthIn(min = 58.dp)
                .graphicsLayer {
                    val off = offsetPxState.floatValue
                    val validSide = (revealingRight && off > 0f) || (!revealingRight && off < 0f)
                    val absOff = if (validSide) abs(off) else 0f
                    val progress = (absOff / armThresholdPx).coerceIn(0f, 1f)
                    val finalScale = (0.80f + 0.20f * progress) * armedPopScaleState.value
                    scaleX = finalScale
                    scaleY = finalScale
                    val revealAlpha = (progress * 1.45f).coerceIn(0f, 1f)
                    val exitFadeStart = armThresholdPx * 1.55f
                    val exitFadeEnd = if (containerWidthPx > 0) {
                        (containerWidthPx.toFloat() * 0.85f).coerceAtLeast(exitFadeStart + armThresholdPx * 0.75f)
                    } else {
                        exitFadeStart + armThresholdPx * 1.5f
                    }
                    val exitFade = if (absOff > exitFadeStart) {
                        (1f - ((absOff - exitFadeStart) / (exitFadeEnd - exitFadeStart))).coerceIn(0f, 1f)
                    } else {
                        1f
                    }
                    alpha = revealAlpha * exitFade

                    // Gently center pill inside the exposed gutter as it stretches beyond threshold
                    val extraSlack = (absOff - (size.width + marginPx * 2f)).coerceAtLeast(0f) * 0.5f
                    val leadSlide = -8f * (1f - progress)
                    val signedShift = extraSlack + leadSlide
                    translationX = if (revealingRight) signedShift else -signedShift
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
