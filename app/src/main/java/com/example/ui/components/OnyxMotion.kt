package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Shared 144Hz-friendly motion specs for unified selection, card-pop, checkbox bounce,
 * and batch action bar transitions across Home folders, Videos, and Private Vault.
 *
 * All selection progress states returned here are designed to be read strictly inside
 * `Modifier.graphicsLayer { ... }` or `DrawScope` blocks so animations cause zero
 * relayout and zero per-frame recomposition.
 */
internal object OnyxMotion {
    /** Crisp settle (~220–250ms) with subtle organic bounce for list rows & video zoom selection. */
    val SelectionSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.78f,
        stiffness = 520f
    )

    /** Expressive, lively spring (~320–380ms) for Glass Pockets & Folio card bloom-out / tuck-back. */
    val FolderCardPopSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.62f,
        stiffness = 280f
    )

    /** Snappy pop spring for selection checkboxes and tick toggle bounce. */
    val CheckPopSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.65f,
        stiffness = 620f
    )

    /** Smooth spring for bottom multi-select action bar rise/dismiss. */
    val BarSlideSpring: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = 0.84f,
        stiffness = 480f
    )

    val BarFadeInSpec: FiniteAnimationSpec<Float> = tween(durationMillis = 180)
    val BarFadeOutSpec: FiniteAnimationSpec<Float> = tween(durationMillis = 150)

    const val UnselectedDimAlpha: Float = 0.86f
    const val SelectedCardScale: Float = 1.022f
    const val SelectedFolderLiftScale: Float = 1.03f
    const val SelectedThumbZoomScale: Float = 1.045f

    fun selectionFloatSpec(reducedMotion: Boolean): FiniteAnimationSpec<Float> =
        if (reducedMotion) snap() else SelectionSpring

    fun folderPopFloatSpec(reducedMotion: Boolean): FiniteAnimationSpec<Float> =
        if (reducedMotion) snap() else FolderCardPopSpring

    fun checkPopFloatSpec(reducedMotion: Boolean): FiniteAnimationSpec<Float> =
        if (reducedMotion) snap() else CheckPopSpring

    fun barSlideOffsetSpec(reducedMotion: Boolean): FiniteAnimationSpec<IntOffset> =
        if (reducedMotion) snap() else BarSlideSpring

    fun selectionBarEnter(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) {
            EnterTransition.None
        } else {
            slideInVertically(animationSpec = BarSlideSpring) { it } + fadeIn(animationSpec = BarFadeInSpec)
        }

    fun selectionBarExit(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) {
            ExitTransition.None
        } else {
            slideOutVertically(animationSpec = BarSlideSpring) { it } + fadeOut(animationSpec = BarFadeOutSpec)
        }

    fun checkboxEnter(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) {
            EnterTransition.None
        } else {
            scaleIn(animationSpec = CheckPopSpring, initialScale = 0.7f) +
                fadeIn(animationSpec = tween(durationMillis = 150))
        }

    fun checkboxExit(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) {
            ExitTransition.None
        } else {
            scaleOut(animationSpec = CheckPopSpring, targetScale = 0.7f) +
                fadeOut(animationSpec = tween(durationMillis = 120))
        }
}

private object OnyxReducedMotionCache {
    @Volatile
    private var initialized: Boolean = false
    private val state = mutableStateOf(false)

    private fun readSystemReducedMotion(context: android.content.Context): Boolean {
        return runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }

    fun get(context: android.content.Context): Boolean {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    val value = readSystemReducedMotion(context.applicationContext)
                    state.value = value
                    initialized = true
                }
            }
        }
        return state.value
    }

    fun refresh(context: android.content.Context) {
        val value = readSystemReducedMotion(context.applicationContext)
        initialized = true
        if (state.value != value) {
            state.value = value
        }
    }
}

/**
 * Mount once at a screen/tab root to refresh the cached `ANIMATOR_DURATION_SCALE`
 * on lifecycle `ON_RESUME` without registering per-card observers or running IPC per card.
 */
@Composable
internal fun OnyxReducedMotionSync() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(context, lifecycleOwner) {
        OnyxReducedMotionCache.refresh(context)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                OnyxReducedMotionCache.refresh(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

/**
 * Zero-IPC, zero-DisposableEffect cached reader for Android's system reduced-motion setting
 * (`ANIMATOR_DURATION_SCALE == 0f`). Refreshed automatically via [OnyxReducedMotionSync].
 */
@Composable
internal fun rememberOnyxReducedMotion(): Boolean {
    val context = LocalContext.current
    return OnyxReducedMotionCache.get(context)
}

/**
 * Animated `0f -> 1f` selection progress [State] meant to be read exclusively inside
 * `Modifier.graphicsLayer { ... }` or `DrawScope` blocks (zero recomposition per frame).
 */
@Composable
internal fun rememberSelectionProgress(isSelected: Boolean): State<Float> {
    val reducedMotion = rememberOnyxReducedMotion()
    return animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = OnyxMotion.selectionFloatSpec(reducedMotion),
        label = "onyx_selection_progress"
    )
}

/**
 * Lively `0f -> 1f` folder card-pop progress [State] (`dampingRatio = 0.62f, stiffness = 280f`)
 * for `Glass Pockets` and `Folio`, read strictly inside `graphicsLayer` / `DrawScope` blocks.
 */
@Composable
internal fun rememberFolderSelectionProgress(isSelected: Boolean): State<Float> {
    val reducedMotion = rememberOnyxReducedMotion()
    return animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = OnyxMotion.folderPopFloatSpec(reducedMotion),
        label = "onyx_folder_pop_progress"
    )
}

/**
 * Animated alpha [State] that softly dims unselected items (`0.86f`) while multi-select
 * is active, keeping selected items crisp at `1f`.
 */
@Composable
internal fun rememberUnselectedDimAlpha(
    isMultiSelectMode: Boolean,
    isSelected: Boolean
): State<Float> {
    val reducedMotion = rememberOnyxReducedMotion()
    return animateFloatAsState(
        targetValue = if (isMultiSelectMode && !isSelected) OnyxMotion.UnselectedDimAlpha else 1f,
        animationSpec = OnyxMotion.selectionFloatSpec(reducedMotion),
        label = "onyx_unselected_dim_alpha"
    )
}

/**
 * Returns an [Animatable] bounce scale (`1.0f -> 1.12f -> 1.0f`) read strictly inside
 * `graphicsLayer { ... }` whenever [isSelected] toggles after initial composition.
 */
@Composable
internal fun rememberCheckboxToggleBounce(
    isSelected: Boolean,
    isVisible: Boolean = true
): State<Float> {
    val reducedMotion = rememberOnyxReducedMotion()
    val bounce = remember { Animatable(1f) }
    var hasMounted by remember { mutableStateOf(false) }
    var previousSelected by remember { mutableStateOf(isSelected) }
    LaunchedEffect(isSelected, isVisible, reducedMotion) {
        if (!hasMounted) {
            hasMounted = true
            previousSelected = isSelected
            return@LaunchedEffect
        }
        if (reducedMotion || !isVisible) {
            previousSelected = isSelected
            bounce.snapTo(1f)
            return@LaunchedEffect
        }
        if (isSelected != previousSelected) {
            previousSelected = isSelected
            bounce.snapTo(1f)
            bounce.animateTo(1.12f, animationSpec = OnyxMotion.CheckPopSpring)
            bounce.animateTo(1f, animationSpec = OnyxMotion.CheckPopSpring)
        }
    }
    return bounce.asState()
}

/** Light crisp haptic feedback when toggling additional items in multi-select mode. */
internal fun HapticFeedback.performSelectionToggleHaptic() {
    performHapticFeedback(HapticFeedbackType.TextHandleMove)
}

/**
 * Animated inline checkbox used in Clean List, Compact List, Video rows, and Private Vault rows.
 * Enters/exits with `CheckPopSpring` (`0.7f <-> 1f` + fade) and bounces (`1f -> 1.12f -> 1f`)
 * strictly inside `graphicsLayer` on toggle.
 */
@Composable
internal fun OnyxAnimatedInlineCheckbox(
    visible: Boolean,
    isSelected: Boolean,
    contentDescription: String,
    checkedTint: Color,
    uncheckedTint: Color,
    iconSize: Dp = 20.dp,
    endPadding: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberOnyxReducedMotion()
    AnimatedVisibility(
        visible = visible,
        enter = OnyxMotion.checkboxEnter(reducedMotion),
        exit = OnyxMotion.checkboxExit(reducedMotion),
        modifier = modifier
    ) {
        val bounceScale = rememberCheckboxToggleBounce(isSelected)
        Icon(
            imageVector = if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
            contentDescription = contentDescription,
            tint = if (isSelected) checkedTint else uncheckedTint,
            modifier = Modifier
                .padding(end = endPadding)
                .size(iconSize)
                .graphicsLayer {
                    val s = bounceScale.value
                    scaleX = s
                    scaleY = s
                }
        )
    }
}

/**
 * Animated overlay checkbox badge for media cards (Cinema Grid, Vault Grid, and folder decks).
 */
@Composable
internal fun OnyxAnimatedBadgeCheckbox(
    visible: Boolean,
    isSelected: Boolean,
    contentDescription: String,
    accentColor: Color,
    compact: Boolean = false,
    showDarkPill: Boolean = true,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberOnyxReducedMotion()
    AnimatedVisibility(
        visible = visible,
        enter = OnyxMotion.checkboxEnter(reducedMotion),
        exit = OnyxMotion.checkboxExit(reducedMotion),
        modifier = modifier
    ) {
        val bounceScale = rememberCheckboxToggleBounce(isSelected)
        if (showDarkPill) {
            val badgeSize = if (compact) 20.dp else 24.dp
            val iconSize = if (compact) 13.5.dp else 16.dp
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(badgeSize)
                    .graphicsLayer {
                        val s = bounceScale.value
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(Color(0xC2090B10))
                    .border(
                        width = 0.9.dp,
                        color = if (isSelected) accentColor else Color.White.copy(alpha = 0.30f),
                        shape = CircleShape
                    )
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                    contentDescription = contentDescription,
                    tint = if (isSelected) accentColor else Color.White,
                    modifier = Modifier.size(iconSize)
                )
            }
        } else {
            Icon(
                imageVector = if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                contentDescription = contentDescription,
                tint = if (isSelected) accentColor else Color.White,
                modifier = Modifier
                    .size(if (compact) 16.dp else 18.dp)
                    .graphicsLayer {
                        val s = bounceScale.value
                        scaleX = s
                        scaleY = s
                    }
            )
        }
    }
}

/**
 * Zero-relayout always-mounted overlay checkbox badge for `Glass Pockets` and `Folio` cards.
 * Eliminates `AnimatedVisibility` tree insertion/removal spikes across 12–18 visible cards on
 * frame 1 when entering multi-select mode by driving scale and alpha strictly inside
 * `Modifier.graphicsLayer { ... }`.
 */
@Composable
internal fun OnyxFolderOverlayCheckbox(
    visible: Boolean,
    isSelected: Boolean,
    contentDescription: String,
    accentColor: Color,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberOnyxReducedMotion()
    val visibilityProgress = animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = OnyxMotion.checkPopFloatSpec(reducedMotion),
        label = "onyx_folder_checkbox_visibility"
    )
    val bounceScale = rememberCheckboxToggleBounce(
        isSelected = isSelected,
        isVisible = visible
    )
    val badgeSize = if (compact) 20.dp else 24.dp
    val iconSize = if (compact) 13.5.dp else 16.dp
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(badgeSize)
            .graphicsLayer {
                val v = visibilityProgress.value
                alpha = v.coerceIn(0f, 1f)
                val s = (0.7f + 0.3f * v) * bounceScale.value
                scaleX = s
                scaleY = s
            }
            .clip(CircleShape)
            .background(Color(0xC2090B10))
            .border(
                width = 0.9.dp,
                color = if (isSelected) accentColor else Color.White.copy(alpha = 0.30f),
                shape = CircleShape
            )
    ) {
        Icon(
            imageVector = if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
            contentDescription = if (visible) contentDescription else null,
            tint = if (isSelected) accentColor else Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}
