package com.example.ui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Reusable zero-recomposition state controller for 1:1 finger-tracked Predictive Back.
 *
 * CRITICAL 144Hz Rule:
 * - [backProgress] and [swipeEdge] must NEVER be read inside a `@Composable` body.
 * - Read them EXCLUSIVELY inside `Modifier.graphicsLayer { ... }` so continuous back-scrubbing
 *   causes 0 recompositions per frame.
 */
@Stable
class OnyxPredictiveBackState {
    var isPredictingBack by mutableStateOf(false)
        internal set

    val backProgress = mutableFloatStateOf(0f)
    val swipeEdge = mutableIntStateOf(BackEventCompat.EDGE_LEFT)

    // Plain non-snapshot flag so AnimatedContent can skip a redundant exit animation right after
    // a Predictive Back gesture finishes animating to progress == 1f (prevents any 1-frame flash).
    private var suppressNextTransition = false

    fun markSuppressNextTransition() {
        suppressNextTransition = true
    }

    fun consumeSuppressNextTransition(): Boolean {
        val current = suppressNextTransition
        suppressNextTransition = false
        return current
    }
}

@Composable
fun rememberOnyxPredictiveBackState(): OnyxPredictiveBackState =
    remember { OnyxPredictiveBackState() }

/**
 * Flagship 1:1 finger-tracked Predictive Back container using native [PredictiveBackHandler].
 *
 * - Keeps [previousContent] unmounted until an edge-back drag actually begins, then mounts it live
 *   underneath with zero data reload and drives both layers purely on the GPU via `graphicsLayer`.
 * - On cancel: springs smoothly back to `0f` on an outer coroutine scope (surviving handler cancellation).
 * - On commit: smoothly finishes to `1f` in 150ms, suppresses any redundant AnimatedContent exit,
 *   commits navigation, and resets state without flashing.
 * - On normal Back button tap (0 drag events): invokes [onCommitBack] immediately so the standard
 *   crisp exit animation runs.
 */
@Composable
fun OnyxPredictiveBackContainer(
    enabled: Boolean,
    onCommitBack: () -> Unit,
    modifier: Modifier = Modifier,
    state: OnyxPredictiveBackState = rememberOnyxPredictiveBackState(),
    previousContent: @Composable () -> Unit,
    currentContent: @Composable () -> Unit
) {
    val animScope = rememberCoroutineScope()
    var settleJob by remember { mutableStateOf<Job?>(null) }

    PredictiveBackHandler(enabled = enabled) { progress: Flow<BackEventCompat> ->
        settleJob?.cancel()
        settleJob = null
        var sawDragEvent = false
        try {
            progress.collect { backEvent ->
                sawDragEvent = true
                state.swipeEdge.intValue = backEvent.swipeEdge
                state.backProgress.floatValue = backEvent.progress.coerceIn(0f, 1f)
                if (!state.isPredictingBack) {
                    state.isPredictingBack = true
                }
            }

            // Gesture committed (or normal back button tap if sawDragEvent == false)
            if (sawDragEvent) {
                val start = state.backProgress.floatValue
                if (start < 0.999f) {
                    animate(
                        initialValue = start,
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)
                    ) { value, _ ->
                        state.backProgress.floatValue = value
                    }
                }
                state.markSuppressNextTransition()
                onCommitBack()
                state.isPredictingBack = false
                state.backProgress.floatValue = 0f
            } else {
                state.isPredictingBack = false
                state.backProgress.floatValue = 0f
                onCommitBack()
            }
        } catch (_: CancellationException) {
            // User slid finger back to the edge and cancelled — run smooth spring-back on outer scope
            if (sawDragEvent || state.isPredictingBack) {
                val start = state.backProgress.floatValue
                settleJob = animScope.launch {
                    try {
                        if (start > 0.001f) {
                            animate(
                                initialValue = start,
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f)
                            ) { value, _ ->
                                state.backProgress.floatValue = value
                            }
                        }
                    } finally {
                        state.backProgress.floatValue = 0f
                        state.isPredictingBack = false
                    }
                }
            }
        }
    }

    val showUnderneath = state.isPredictingBack

    Box(modifier = modifier.fillMaxSize()) {
        // Underneath (previous) screen — mounted ONLY during active predictive back scrub/settle
        if (showUnderneath) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = state.backProgress.floatValue
                        val edgeSign = if (state.swipeEdge.intValue == BackEventCompat.EDGE_LEFT) 1f else -1f
                        val s = 0.955f + 0.045f * p
                        scaleX = s
                        scaleY = s
                        alpha = (0.55f + 0.45f * p).coerceIn(0f, 1f)
                        translationX = -edgeSign * 18.dp.toPx() * (1f - p)
                    }
            ) {
                previousContent()
            }
        }

        // Top (current) screen — always mounted at zero overhead when idle; GPU-transformed during scrub
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (showUnderneath) {
                        Modifier.graphicsLayer {
                            val p = state.backProgress.floatValue
                            val edgeSign = if (state.swipeEdge.intValue == BackEventCompat.EDGE_LEFT) 1f else -1f
                            val s = 1f - 0.065f * p
                            scaleX = s
                            scaleY = s
                            translationX = edgeSign * 32.dp.toPx() * p
                            alpha = (1f - (p * 1.12f)).coerceIn(0f, 1f)
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            currentContent()
        }
    }
}
