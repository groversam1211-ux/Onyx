package com.example.ui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import com.example.ui.theme.LocalOnyxThemeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Isolated PredictiveBackHandler wrapper so toggling an overlay flag (such as the top-right
 * 3-dots menu) recomposes ONLY this tiny scope — never the surrounding screen or list content.
 */
@Composable
private fun OnyxIsolatedOverlayBackHandler(
    enabled: Boolean,
    isBlockedByOverlay: () -> Boolean,
    onBack: suspend (Flow<BackEventCompat>) -> Unit
) {
    PredictiveBackHandler(
        enabled = enabled && !isBlockedByOverlay(),
        onBack = onBack
    )
}

/**
 * Single-source-of-truth in-place GPU crossfade & 1:1 finger-tracked Predictive Back container.
 *
 * Replaces dual `AnimatedContent`/`Crossfade` + separate back-progress setups with ONE [Animatable]
 * (`overlayAlpha`) driving BOTH tap navigation AND finger-tracked Predictive Back:
 *
 * - **Tap Open (`null -> T`)**: mounts `renderedOverlay` and fades `overlayAlpha` `0f -> 1f` in `160ms`.
 * - **Tap Close (`T -> null`)**: fades `overlayAlpha` `1f -> 0f` in `130ms`, then clears `renderedOverlay`.
 * - **Direct Overlay Switch (`A -> B`, e.g., secondary bottom tabs)**: holds `A` stationary underneath
 *   while `B` fades `0f -> 1f` in `160ms`, then unmounts `A` with zero background bleed-through.
 * - **Predictive Back Drag**: maps `1f - backEvent.progress` directly to `overlayAlpha.snapTo(...)`
 *   and reads `overlayAlpha.value` EXCLUSIVELY inside `Modifier.graphicsLayer { ... }` (0 recompositions/frame).
 * - **Predictive Back Commit**: finishes `overlayAlpha` to `0f` (`110ms`), snaps to `0f`, clears
 *   `renderedOverlay = null` immediately while `overlayAlpha == 0f`, and calls [onDismiss]. When
 *   [targetOverlay] becomes `null`, `LaunchedEffect` sees `renderedOverlay == null` and is a complete
 *   no-op — mathematically eliminating any 1-frame flash-back or double-fade.
 * - **Predictive Back Cancel**: springs `overlayAlpha` smoothly back to `1f`
 *   (`spring(dampingRatio = 0.92f, stiffness = 520f)`).
 *
 * Strict Visual Rules: ZERO sliding, ZERO scaling, ZERO rounded corners; [backgroundContent] stays
 * mounted stationary underneath at `alpha = 1f` with zero scroll reset or MediaStore reload.
 */
@Composable
fun <T : Any> OnyxOverlayTransition(
    targetOverlay: T?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    backEnabled: Boolean = true,
    snapTransition: Boolean = false,
    isBlockedByOverlay: () -> Boolean = { false },
    overlayKey: (T) -> Any = { it },
    backgroundContent: @Composable () -> Unit,
    overlayContent: @Composable (T) -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val animScope = rememberCoroutineScope()
    val latestTargetOverlay by rememberUpdatedState(targetOverlay)
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val latestSnapTransition by rememberUpdatedState(snapTransition)

    var renderedOverlay by remember { mutableStateOf<T?>(targetOverlay) }
    var outgoingOverlay by remember { mutableStateOf<T?>(null) }
    val overlayAlpha = remember { Animatable(if (targetOverlay != null) 1f else 0f) }
    val isGestureActive = remember { mutableStateOf(false) }
    var cancelSettleJob by remember { mutableStateOf<Job?>(null) }

    val targetKey = targetOverlay?.let(overlayKey)

    // Keep same-key overlay payloads fresh (e.g., video list changes inside an already-open folder)
    // without restarting any fade animation.
    if (snapTransition && !isGestureActive.value) {
        if (targetOverlay != null && renderedOverlay != targetOverlay) {
            outgoingOverlay = null
            renderedOverlay = targetOverlay
        } else if (targetOverlay == null && renderedOverlay != null) {
            outgoingOverlay = null
            renderedOverlay = null
        }
    } else if (targetOverlay != null && renderedOverlay != null && overlayKey(renderedOverlay!!) == targetKey) {
        renderedOverlay = targetOverlay
    }

    // Single LaunchedEffect for normal tap open, direct overlay switching, and tap back-arrow close
    LaunchedEffect(targetKey) {
        cancelSettleJob?.cancel()
        cancelSettleJob = null

        val nextTarget = latestTargetOverlay
        val shouldSnap = latestSnapTransition && !isGestureActive.value
        if (shouldSnap) {
            outgoingOverlay = null
            if (nextTarget != null) {
                renderedOverlay = nextTarget
                overlayAlpha.snapTo(1f)
            } else {
                overlayAlpha.snapTo(0f)
                renderedOverlay = null
            }
            return@LaunchedEffect
        }
        if (nextTarget != null) {
            val previous = renderedOverlay
            val previousKey = previous?.let(overlayKey)
            if (previous == null) {
                outgoingOverlay = null
                renderedOverlay = nextTarget
                if (!isGestureActive.value) {
                    if (overlayAlpha.value > 0.995f) {
                        overlayAlpha.snapTo(0f)
                    }
                    overlayAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
                    )
                }
            } else if (previousKey != targetKey) {
                // Direct switch between two distinct overlays (e.g., History <-> Search <-> Settings):
                // crossfade the incoming overlay cleanly over the outgoing one, then unmount outgoing.
                outgoingOverlay = previous
                renderedOverlay = nextTarget
                if (!isGestureActive.value) {
                    overlayAlpha.snapTo(0f)
                    overlayAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
                    )
                }
                outgoingOverlay = null
            } else {
                // Same overlay key (e.g., refreshed folder contents)
                renderedOverlay = nextTarget
                if (!isGestureActive.value && overlayAlpha.value < 0.995f) {
                    overlayAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
                    )
                }
            }
        } else {
            // Dismissed via back arrow / tap / programmatic close — complete NO-OP if Predictive Back
            // already faded overlayAlpha to 0f and cleared renderedOverlay = null!
            outgoingOverlay = null
            if (renderedOverlay != null) {
                if (overlayAlpha.value > 0.005f) {
                    overlayAlpha.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing)
                    )
                }
                overlayAlpha.snapTo(0f)
                renderedOverlay = null
            }
        }
    }

    // Single PredictiveBackHandler driving the EXACT SAME `overlayAlpha` Animatable
    OnyxIsolatedOverlayBackHandler(
        enabled = targetOverlay != null && backEnabled,
        isBlockedByOverlay = isBlockedByOverlay
    ) { progressFlow: Flow<BackEventCompat> ->
        cancelSettleJob?.cancel()
        cancelSettleJob = null
        outgoingOverlay = null
        isGestureActive.value = true
        var sawDragEvent = false
        try {
            progressFlow.collect { backEvent ->
                sawDragEvent = true
                overlayAlpha.snapTo((1f - backEvent.progress).coerceIn(0f, 1f))
            }

            if (sawDragEvent) {
                // Gesture Commit: finish fading the exact same Animatable to 0f, clear renderedOverlay
                // IMMEDIATELY at alpha == 0f, then notify state via onDismiss() -> zero flash-back!
                if (overlayAlpha.value > 0.005f) {
                    overlayAlpha.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing)
                    )
                }
                overlayAlpha.snapTo(0f)
                renderedOverlay = null
                isGestureActive.value = false
                latestOnDismiss()
            } else {
                // System Back button press (0 drag events): let LaunchedEffect run the 130ms close fade
                isGestureActive.value = false
                latestOnDismiss()
            }
        } catch (_: CancellationException) {
            // Gesture Cancel: launch spring recovery on outer scope so cancellation doesn't abort it
            if (latestTargetOverlay != null && renderedOverlay != null) {
                cancelSettleJob = animScope.launch {
                    try {
                        if (overlayAlpha.value < 0.995f) {
                            overlayAlpha.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(dampingRatio = 0.92f, stiffness = 520f)
                            )
                        }
                        overlayAlpha.snapTo(1f)
                    } finally {
                        isGestureActive.value = false
                    }
                }
            } else {
                isGestureActive.value = false
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Underneath parent screen: stays mounted stationary (zero reload / zero scroll reset)
        //    but skips 100% of GPU drawing while fully occluded (overlayAlpha >= 0.999f).
        //    Reads overlayAlpha.value strictly in the Draw phase (zero recompositions).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    if (renderedOverlay == null || overlayAlpha.value < 0.999f) {
                        drawContent()
                    }
                }
                .background(onyxTheme.canvasBackgroundBrush)
        ) {
            backgroundContent()
        }

        // 2. Transient outgoing overlay ONLY during direct A -> B overlay switches (never during back dismiss)
        val prevOverlay = outgoingOverlay
        if (prevOverlay != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(onyxTheme.canvasBackgroundBrush)
            ) {
                overlayContent(prevOverlay)
            }
        }

        // 3. Foreground overlay screen: GPU-only alpha driven by the single `overlayAlpha` Animatable
        //    (NEVER read `overlayAlpha.value` outside `graphicsLayer` -> 0 recompositions per drag frame)
        val activeOverlay = renderedOverlay
        if (activeOverlay != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = if (latestSnapTransition && !isGestureActive.value) {
                            if (renderedOverlay != null) 1f else 0f
                        } else {
                            overlayAlpha.value.coerceIn(0f, 1f)
                        }
                    }
                    .background(onyxTheme.canvasBackgroundBrush)
            ) {
                // Strictly behind overlayContent: absorbs stray clicks on non-interactive gaps
                // so they never reach backgroundContent, without wrapping or consuming pointer
                // events for child Sliders, Buttons, SwipeRows, or LazyLists.
                val blockerInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = blockerInteraction,
                            indication = null,
                            onClick = {}
                        )
                )
                overlayContent(activeOverlay)
            }
        }
    }
}
