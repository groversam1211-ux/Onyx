package com.example.ui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.example.ui.theme.LocalOnyxThemeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Zero-recomposition state controller for 1:1 finger-tracked in-place Predictive Back crossfade.
 *
 * CRITICAL 60Hz–144Hz Rule:
 * - [backProgress] must NEVER be read inside any `@Composable` body.
 * - Read `backProgress.floatValue` EXCLUSIVELY inside `Modifier.graphicsLayer { ... }` so
 *   continuous back-and-forth scrubbing triggers 0 recompositions per frame.
 */
@Stable
class OnyxPredictiveBackState {
    var isPredictingBack by mutableStateOf(false)
        internal set

    // Route key captured at the moment a Predictive Back drag commits at alpha = 0f.
    // Keeps the outgoing top layer locked at alpha = 0f (and previousContent visible at alpha = 1f)
    // until Compose actually delivers the new destination routeKey on the next frame, completely
    // eliminating the 1-frame "flash-back / splash jump" between onCommitBack() and StateFlow emission.
    var committedFromRouteKey by mutableStateOf<Any?>(null)
        internal set

    val backProgress = mutableFloatStateOf(0f)

    // Plain non-snapshot flag so AnimatedContent skips a redundant fade right after
    // a Predictive Back gesture finishes fading to alpha = 0f (prevents double-fade collision).
    private var suppressNextTransition = false

    fun markSuppressNextTransition() {
        suppressNextTransition = true
    }

    fun consumeSuppressNextTransition(): Boolean {
        val current = suppressNextTransition
        suppressNextTransition = false
        return current
    }

    fun clearSuppressNextTransition() {
        suppressNextTransition = false
    }
}

@Composable
fun rememberOnyxPredictiveBackState(): OnyxPredictiveBackState =
    remember { OnyxPredictiveBackState() }

/**
 * Unified pure in-place crossfade [ContentTransform] (zero sliding, zero scaling, zero dim dip):
 * - Open (`isOpening = true`): incoming opaque top screen fades `0 -> 1` in `160ms`
 *   (`FastOutSlowInEasing`) over the stationary previous screen (`alpha = 1f`).
 * - Close (`isOpening = false`): outgoing opaque top screen fades `1 -> 0` in `130ms`
 *   (`FastOutSlowInEasing`) over the stationary underneath screen (`alpha = 1f`).
 *
 * Because both screens render on a solid opaque theme background, every pixel blends cleanly as
 * `t * Top + (1 - t) * Previous` — visually identical to finger-tracked Predictive Back.
 */
fun onyxInPlaceCrossfadeTransition(
    isOpening: Boolean,
    targetZIndex: Float
): ContentTransform {
    return if (isOpening) {
        ContentTransform(
            targetContentEnter = fadeIn(
                animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
            ),
            initialContentExit = fadeOut(
                animationSpec = snap(delayMillis = 160)
            ),
            targetContentZIndex = targetZIndex
        )
    } else {
        ContentTransform(
            targetContentEnter = fadeIn(
                animationSpec = snap(delayMillis = 0)
            ),
            initialContentExit = fadeOut(
                animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing)
            ),
            targetContentZIndex = targetZIndex
        )
    }
}

/**
 * Isolated PredictiveBackHandler wrapper so toggling an overlay flag (such as the top-right
 * 3-dots menu) recomposes ONLY this tiny scope — never the surrounding screen or list content.
 */
@Composable
private fun OnyxIsolatedPredictiveBackHandler(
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
 * Reusable 1:1 finger-tracked in-place Predictive Back GPU crossfade container using native
 * [PredictiveBackHandler].
 *
 * Strict In-Place Visual Rules:
 * - ZERO horizontal/vertical translation (`translationX = 0f`, `translationY = 0f`).
 * - ZERO scaling/shrinking (`scaleX = 1f`, `scaleY = 1f`).
 * - ZERO rounded-corner clipping, borders, shadows, or dimming scrims.
 * - Previous screen mounts live underneath with a solid opaque theme background at `alpha = 1f`.
 * - Top screen stays stationary in the exact same bounds with a solid opaque theme background
 *   and ONLY `Modifier.graphicsLayer { alpha = (1f - state.backProgress.floatValue).coerceIn(0f, 1f) }`.
 * - Cancel: smoothly animates `backProgress` back to `0f` with `spring(dampingRatio = 0.92f, stiffness = 520f)`.
 * - Commit: smoothly finishes `backProgress` to `1f` in `130ms` (`FastOutSlowInEasing`), keeps
 *   `backProgress` pinned at `1f` until [routeKey] actually changes in composition, suppresses
 *   any redundant `AnimatedContent` transition, and swaps directly to the destination at `alpha = 1f`
 *   with zero 1-frame flash-back or splash jump.
 * - Tap Back (0 drag events): invokes [onCommitBack] immediately so the unified `130ms` crossfade runs.
 */
@Composable
fun OnyxPredictiveBackContainer(
    enabled: Boolean,
    routeKey: Any?,
    onCommitBack: () -> Unit,
    modifier: Modifier = Modifier,
    state: OnyxPredictiveBackState = rememberOnyxPredictiveBackState(),
    isBlockedByOverlay: () -> Boolean = { false },
    previousContent: @Composable () -> Unit,
    currentContent: @Composable () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val animScope = rememberCoroutineScope()
    val latestRouteKey by rememberUpdatedState(routeKey)
    val latestOnCommitBack by rememberUpdatedState(onCommitBack)
    var settleJob by remember { mutableStateOf<Job?>(null) }

    // Post-frame cleanup once the destination routeKey has actually arrived in composition.
    // Because `showUnderneath` already flips to `false` synchronously on the exact frame `routeKey`
    // differs from `committedFromRouteKey`, this effect only resets state cleanly for future gestures
    // and clears any unconsumed transition suppression flag.
    LaunchedEffect(routeKey) {
        if (state.committedFromRouteKey != null && state.committedFromRouteKey != routeKey) {
            state.committedFromRouteKey = null
            state.isPredictingBack = false
            state.backProgress.floatValue = 0f
        }
        state.clearSuppressNextTransition()
    }

    // Safety fallback: if onCommitBack() ever didn't change routeKey (edge case), never leave the
    // outgoing layer permanently pinned at alpha = 0f.
    LaunchedEffect(state.committedFromRouteKey) {
        val pendingFromKey = state.committedFromRouteKey
        if (pendingFromKey != null) {
            delay(260L)
            if (state.committedFromRouteKey == pendingFromKey) {
                state.committedFromRouteKey = null
                state.isPredictingBack = false
                state.backProgress.floatValue = 0f
                state.clearSuppressNextTransition()
            }
        }
    }

    OnyxIsolatedPredictiveBackHandler(
        enabled = enabled,
        isBlockedByOverlay = isBlockedByOverlay
    ) { progress: Flow<BackEventCompat> ->
        settleJob?.cancel()
        settleJob = null
        state.committedFromRouteKey = null
        var sawDragEvent = false
        try {
            progress.collect { backEvent ->
                sawDragEvent = true
                state.backProgress.floatValue = backEvent.progress.coerceIn(0f, 1f)
                if (!state.isPredictingBack) {
                    state.isPredictingBack = true
                }
            }

            // Gesture committed (or normal back button tap if sawDragEvent == false)
            if (sawDragEvent) {
                val startProgress = state.backProgress.floatValue.coerceIn(0f, 1f)
                if (startProgress < 0.999f) {
                    animate(
                        initialValue = startProgress,
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing)
                    ) { value, _ ->
                        state.backProgress.floatValue = value
                    }
                }
                // Keep backProgress pinned at 1f and committedFromRouteKey set to the outgoing routeKey
                // until Compose receives the destination routeKey — zero 1-frame flash-back!
                state.backProgress.floatValue = 1f
                state.committedFromRouteKey = latestRouteKey
                state.markSuppressNextTransition()
                latestOnCommitBack()
            } else {
                state.committedFromRouteKey = null
                state.isPredictingBack = false
                state.backProgress.floatValue = 0f
                latestOnCommitBack()
            }
        } catch (_: CancellationException) {
            // User slid finger back to the edge and released — spring smoothly back to 0f on outer scope
            if (sawDragEvent || state.isPredictingBack) {
                val start = state.backProgress.floatValue.coerceIn(0f, 1f)
                settleJob = animScope.launch {
                    try {
                        if (start > 0.001f) {
                            animate(
                                initialValue = start,
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = 0.92f, stiffness = 520f)
                            ) { value, _ ->
                                state.backProgress.floatValue = value
                            }
                        }
                    } finally {
                        state.backProgress.floatValue = 0f
                        state.committedFromRouteKey = null
                        state.isPredictingBack = false
                    }
                }
            }
        }
    }

    // Pure derived visibility (zero state writes during composition):
    // - While dragging (`committedFromRouteKey == null`): `isPredictingBack` is true -> show underneath.
    // - After commit (`committedFromRouteKey == outgoingRouteKey`): stays true ONLY while `routeKey` is
    //   still the outgoing routeKey, holding top at alpha = 0f and underneath at alpha = 1f.
    // - Exact frame `routeKey` becomes the destination: `committedFromRouteKey != routeKey` -> immediately
    //   flips to false so `currentContent` renders the destination at alpha = 1f with zero flash!
    val committedFrom = state.committedFromRouteKey
    val showUnderneath = when {
        committedFrom != null -> committedFrom == routeKey
        else -> state.isPredictingBack
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Previous (underneath) screen: stationary at alpha = 1f, scale = 1f, translation = 0f
        if (showUnderneath) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(onyxTheme.canvasBackgroundBrush)
            ) {
                previousContent()
            }
        }

        // Current (top) screen: stationary in exact same bounds; GPU-only linear alpha crossfade
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (showUnderneath) {
                        Modifier
                            .graphicsLayer {
                                alpha = (1f - state.backProgress.floatValue).coerceIn(0f, 1f)
                            }
                            .background(onyxTheme.canvasBackgroundBrush)
                    } else {
                        Modifier
                    }
                )
        ) {
            currentContent()
        }
    }
}
