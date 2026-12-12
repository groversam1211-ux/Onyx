package com.example.ui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalOnyxThemeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Reusable zero-recomposition state controller for flagship opaque 1:1 Predictive Back.
 *
 * CRITICAL 144Hz Rule:
 * - [backProgress], [commitProgress], and [swipeEdge] must NEVER be read inside a `@Composable` body.
 * - Read them EXCLUSIVELY inside `Modifier.graphicsLayer { ... }` so continuous back-scrubbing
 *   and commit glides cause 0 recompositions per frame.
 */
@Stable
class OnyxPredictiveBackState {
    var isPredictingBack by mutableStateOf(false)
        internal set

    val backProgress = mutableFloatStateOf(0f)
    val commitProgress = mutableFloatStateOf(0f)
    val swipeEdge = mutableIntStateOf(BackEventCompat.EDGE_LEFT)

    // Plain non-snapshot flag so AnimatedContent can skip a redundant exit animation right after
    // a Predictive Back gesture finishes gliding off-screen (prevents any 1-frame flash).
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
 * Flagship opaque Push/Pop [ContentTransform] with depth-ordered zIndex:
 * - Push: incoming 100% opaque screen slides `+fullWidth -> 0f` in 240ms while previous shifts `0f -> -0.15f * fullWidth`.
 * - Pop: top 100% opaque screen slides `0f -> +fullWidth` in 210ms while underlying glides `-0.15f * fullWidth -> 0f`.
 * Zero transparency crossfade — eliminates double-exposure ghosting completely.
 */
fun onyxOpaquePushPopTransition(
    isPush: Boolean,
    targetZIndex: Float
): ContentTransform {
    return if (isPush) {
        ContentTransform(
            targetContentEnter = slideInHorizontally(
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                initialOffsetX = { fullWidth -> fullWidth }
            ),
            initialContentExit = slideOutHorizontally(
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                targetOffsetX = { fullWidth -> -(fullWidth * 0.15f).toInt() }
            ),
            targetContentZIndex = targetZIndex
        )
    } else {
        ContentTransform(
            targetContentEnter = slideInHorizontally(
                animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing),
                initialOffsetX = { fullWidth -> -(fullWidth * 0.15f).toInt() }
            ),
            initialContentExit = slideOutHorizontally(
                animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing),
                targetOffsetX = { fullWidth -> fullWidth }
            ),
            targetContentZIndex = targetZIndex
        )
    }
}

/**
 * 100% opaque screen surface wrapper for use inside `AnimatedContent` push/pop routes.
 * Applies a theme-matched opaque background (Light / Dark / AMOLED) plus a GPU-driven dimming scrim
 * exclusively on the underneath layer during push/pop motion (`0 -> 0.14f` Light, `0 -> 0.30f` Dark/AMOLED).
 */
@Composable
fun AnimatedContentScope.OnyxOpaqueTransitionSurface(
    isUnderneathLayer: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val maxDimAlpha = if (onyxTheme.isLightTheme) 0.14f else 0.30f
    val scrimAlpha = transition.animateFloat(
        transitionSpec = { tween(durationMillis = 220, easing = FastOutSlowInEasing) },
        label = "OnyxPushPopUnderlayScrim"
    ) { enterExitState ->
        if (isUnderneathLayer && enterExitState != EnterExitState.Visible) {
            maxDimAlpha
        } else {
            0f
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(onyxTheme.canvasBackgroundBrush)
    ) {
        content()

        if (isUnderneathLayer) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = scrimAlpha.value
                    }
                    .background(Color.Black)
            )
        }
    }
}

private val PredictiveBackCardShape = RoundedCornerShape(22.dp)

/**
 * Flagship 1:1 finger-tracked opaque Predictive Back card-peel container using native [PredictiveBackHandler].
 *
 * - Keeps [previousContent] unmounted until an edge-back drag begins, then mounts it live underneath
 *   with an opaque theme surface and a GPU dimming scrim (`(1 - p) * 0.16f` Light / `0.32f` Dark/AMOLED).
 * - Top screen stays **100% OPAQUE (`alpha = 1f`)** throughout the drag with subtle 22dp rounded corners,
 *   1dp hairline border, `scale = 1 - 0.10p`, and `translationX = edgeSign * 52dp * p` so text NEVER bleeds through.
 * - On cancel: springs smoothly back to `0f` (`dampingRatio = 0.84f, stiffness = 480f`) on an outer scope,
 *   then restores sharp corners cleanly.
 * - On commit: glides the opaque card smoothly off-screen to `edgeSign * fullWidth` in `170ms`
 *   (`FastOutSlowInEasing`) with gentle fade only near the very end, then commits navigation with zero flash-back.
 * - On normal Back button tap (0 drag events): invokes [onCommitBack] immediately so the standard
 *   opaque slide-out pop transition runs.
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
    val onyxTheme = LocalOnyxThemeState.current
    val isLightTheme = onyxTheme.isLightTheme
    val animScope = rememberCoroutineScope()
    var settleJob by remember { mutableStateOf<Job?>(null) }

    PredictiveBackHandler(enabled = enabled) { progress: Flow<BackEventCompat> ->
        settleJob?.cancel()
        settleJob = null
        state.commitProgress.floatValue = 0f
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
                animate(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 170, easing = FastOutSlowInEasing)
                ) { value, _ ->
                    state.commitProgress.floatValue = value
                }
                state.markSuppressNextTransition()
                onCommitBack()
                state.isPredictingBack = false
                state.backProgress.floatValue = 0f
                state.commitProgress.floatValue = 0f
            } else {
                state.isPredictingBack = false
                state.backProgress.floatValue = 0f
                state.commitProgress.floatValue = 0f
                onCommitBack()
            }
        } catch (_: CancellationException) {
            // User slid finger back to the edge and cancelled — run smooth spring-back on outer scope
            if (sawDragEvent || state.isPredictingBack) {
                val start = state.backProgress.floatValue
                settleJob = animScope.launch {
                    try {
                        state.commitProgress.floatValue = 0f
                        if (start > 0.001f) {
                            animate(
                                initialValue = start,
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = 0.84f, stiffness = 480f)
                            ) { value, _ ->
                                state.backProgress.floatValue = value
                            }
                        }
                    } finally {
                        state.backProgress.floatValue = 0f
                        state.commitProgress.floatValue = 0f
                        state.isPredictingBack = false
                    }
                }
            }
        }
    }

    val showUnderneath = state.isPredictingBack
    val cardBorderColor = if (isLightTheme) {
        onyxTheme.glassBorderColor.copy(alpha = 0.78f)
    } else {
        onyxTheme.glassBorderColor.copy(alpha = 0.58f)
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Underneath (previous) screen — mounted ONLY during active predictive back scrub/settle
        if (showUnderneath) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(onyxTheme.canvasBackgroundBrush)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = state.backProgress.floatValue
                            val c = state.commitProgress.floatValue
                            val reveal = (p + (1f - p) * c).coerceIn(0f, 1f)
                            val s = 0.96f + 0.04f * reveal
                            scaleX = s
                            scaleY = s
                        }
                ) {
                    previousContent()
                }

                // Soft theme-matched dimming scrim over underneath screen (pure GPU alpha, 0 recompositions)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = state.backProgress.floatValue
                            val c = state.commitProgress.floatValue
                            val reveal = (p + (1f - p) * c).coerceIn(0f, 1f)
                            val maxScrim = if (isLightTheme) 0.16f else 0.32f
                            alpha = ((1f - reveal) * maxScrim).coerceIn(0f, 1f)
                        }
                        .background(Color.Black)
                )
            }
        }

        // Top (current) screen — 100% opaque while dragging, rounded card peel with 1dp hairline border
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (showUnderneath) {
                        Modifier
                            .graphicsLayer {
                                val p = state.backProgress.floatValue
                                val c = state.commitProgress.floatValue
                                val edgeSign = if (state.swipeEdge.intValue == BackEventCompat.EDGE_LEFT) 1f else -1f
                                val s = 1f - 0.10f * p
                                val dragTx = edgeSign * 52.dp.toPx() * p
                                val commitTargetTx = edgeSign * size.width
                                scaleX = s
                                scaleY = s
                                translationX = dragTx + (commitTargetTx - dragTx) * c
                                // Stay 100% opaque during drag; gentle fade only near the very end of commit glide
                                alpha = if (c > 0.72f) {
                                    (1f - (c - 0.72f) / 0.28f).coerceIn(0f, 1f)
                                } else {
                                    1f
                                }
                                shadowElevation = 18.dp.toPx() * (1f - c)
                                shape = PredictiveBackCardShape
                                clip = true
                            }
                            .clip(PredictiveBackCardShape)
                            .background(onyxTheme.canvasBackgroundBrush)
                            .border(1.dp, cardBorderColor, PredictiveBackCardShape)
                    } else {
                        Modifier
                    }
                )
        ) {
            currentContent()
        }
    }
}
