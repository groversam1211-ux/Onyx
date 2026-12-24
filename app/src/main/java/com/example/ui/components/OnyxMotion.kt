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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.ui.theme.LocalOnyxThemeState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription as semanticsContentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.ui.theme.LocalOnyxThemeState
import kotlin.math.roundToInt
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

    /** Smooth, crisp reorder glide for sort/pin changes across lists and grids. */
    val ItemPlacementSpring: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = 0.84f,
        stiffness = 480f
    )

    val BarFadeInSpec: FiniteAnimationSpec<Float> = tween(durationMillis = 180)
    val BarFadeOutSpec: FiniteAnimationSpec<Float> = tween(durationMillis = 150)

    const val UnselectedDimAlpha: Float = 0.86f
    const val SelectedCardScale: Float = 1.022f
    const val SelectedCardInsetScale: Float = 0.965f
    const val SelectedFolderLiftScale: Float = 1.03f
    const val SelectedThumbZoomScale: Float = 1.045f

    private val ItemPlacementSnap: FiniteAnimationSpec<IntOffset> = snap()

    fun selectionFloatSpec(reducedMotion: Boolean): FiniteAnimationSpec<Float> =
        if (reducedMotion) snap() else SelectionSpring

    fun folderPopFloatSpec(reducedMotion: Boolean): FiniteAnimationSpec<Float> =
        if (reducedMotion) snap() else FolderCardPopSpring

    fun checkPopFloatSpec(reducedMotion: Boolean): FiniteAnimationSpec<Float> =
        if (reducedMotion) snap() else CheckPopSpring

    fun barSlideOffsetSpec(reducedMotion: Boolean): FiniteAnimationSpec<IntOffset> =
        if (reducedMotion) snap() else BarSlideSpring

    fun itemPlacementSpec(reducedMotion: Boolean): FiniteAnimationSpec<IntOffset> =
        if (reducedMotion) ItemPlacementSnap else ItemPlacementSpring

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
    val reducedMotion = rememberOnyxReducedMotion() || !LocalOnyxThemeState.current.enableFolderEffects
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
    val reducedMotion = rememberOnyxReducedMotion() || !LocalOnyxThemeState.current.enableFolderEffects
    return animateFloatAsState(
        targetValue = if (isMultiSelectMode && !isSelected) OnyxMotion.UnselectedDimAlpha else 1f,
        animationSpec = if (reducedMotion || isSelected) snap() else OnyxMotion.SelectionSpring,
        label = "onyx_unselected_dim_alpha"
    )
}

private val IdleScaleState: State<Float> = mutableFloatStateOf(1f)

/**
 * Returns an [Animatable] bounce scale (`1.0f -> 1.12f -> 1.0f`) read strictly inside
 * `graphicsLayer { ... }` whenever [isSelected] toggles after initial composition.
 * Skips allocating an [Animatable] and [LaunchedEffect] completely while idle (`!isVisible && !isSelected`).
 */
@Composable
internal fun rememberCheckboxToggleBounce(
    isSelected: Boolean,
    isVisible: Boolean = true
): State<Float> {
    if (!isVisible && !isSelected) return IdleScaleState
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
 * Animated `0f -> 1f` progress [State] tracking whether multi-select mode is active.
 * Read strictly inside `graphicsLayer { alpha = 1f - modeP.value }` to smoothly fade out
 * trailing overflow menus (`⋮`) and chevrons (`>`) without recomposing or relayouting rows.
 */
@Composable
internal fun rememberSelectionModeProgress(isMultiSelectMode: Boolean): State<Float> {
    val reducedMotion = rememberOnyxReducedMotion()
    return animateFloatAsState(
        targetValue = if (isMultiSelectMode) 1f else 0f,
        animationSpec = OnyxMotion.selectionFloatSpec(reducedMotion),
        label = "onyx_selection_mode_progress"
    )
}

/**
 * Draws a floating, zero-relayout inset rounded selection backdrop inside `DrawScope`
 * (`10.dp` horizontal inset, `2.dp` vertical inset, `18.dp` corner radius by default).
 *
 * Uses soft luminous white fill + delicate white rim on light themes and translucent
 * elevated glass fill + whisper-thin white hairline on dark/AMOLED themes — never harsh
 * dark/black rectangular outlines.
 */
internal fun DrawScope.drawInsetRoundedSelectionBackdrop(
    progress: Float,
    isLightTheme: Boolean,
    horizontalInset: Dp = 10.dp,
    verticalInset: Dp = 2.dp,
    cornerRadius: Dp = 18.dp
) {
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0.001f) return
    val insetX = horizontalInset.toPx()
    val insetY = verticalInset.toPx()
    val rectW = (size.width - insetX * 2f).coerceAtLeast(0f)
    val rectH = (size.height - insetY * 2f).coerceAtLeast(0f)
    val radiusPx = cornerRadius.toPx()
    val corner = CornerRadius(radiusPx, radiusPx)
    val topLeft = Offset(insetX, insetY)
    val rectSize = Size(rectW, rectH)

    val fillColor = if (isLightTheme) {
        Color.White.copy(alpha = 0.72f * p)
    } else {
        Color.White.copy(alpha = 0.09f * p)
    }
    val rimColor = if (isLightTheme) {
        Color.White.copy(alpha = 0.45f * p)
    } else {
        Color.White.copy(alpha = 0.14f * p)
    }

    drawRoundRect(
        color = fillColor,
        topLeft = topLeft,
        size = rectSize,
        cornerRadius = corner
    )
    drawRoundRect(
        color = rimColor,
        topLeft = topLeft,
        size = rectSize,
        cornerRadius = corner,
        style = Stroke(width = 0.75.dp.toPx())
    )
}

/**
 * Returns an [Animatable] pop scale (`0.85f -> 1.08f -> 1f`) for circular checkmarks
 * read strictly inside `graphicsLayer { ... }` whenever [isSelected] toggles.
 */
@Composable
private fun rememberCircularCheckPopScale(
    isSelected: Boolean,
    isVisible: Boolean
): State<Float> {
    if (!isVisible && !isSelected) return IdleScaleState
    val reducedMotion = rememberOnyxReducedMotion()
    val pop = remember { Animatable(1f) }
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
            pop.snapTo(1f)
            return@LaunchedEffect
        }
        if (isSelected != previousSelected) {
            previousSelected = isSelected
            if (isSelected) {
                pop.snapTo(0.85f)
                pop.animateTo(1.08f, animationSpec = OnyxMotion.CheckPopSpring)
                pop.animateTo(1f, animationSpec = OnyxMotion.CheckPopSpring)
            } else {
                pop.animateTo(1f, animationSpec = OnyxMotion.CheckPopSpring)
            }
        }
    }
    return pop.asState()
}

/**
 * Zero-relayout, always-mounted `22.dp` circular inline checkbox used in Clean List,
 * Compact List, Video rows, and Private Vault list rows.
 *
 * Avoids `AnimatedVisibility` subtree insertion/removal spikes on frame 1 by expanding
 * its horizontal footprint smoothly inside `Modifier.layout` while animating scale,
 * alpha, ring-to-fill transition, and `0.85f -> 1.08f -> 1f` check pop strictly in
 * `graphicsLayer` and `drawBehind`.
 */
@Composable
internal fun OnyxAnimatedInlineCheckbox(
    visible: Boolean,
    isSelected: Boolean,
    contentDescription: String,
    checkedTint: Color,
    uncheckedTint: Color,
    iconSize: Dp = 22.dp,
    endPadding: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberOnyxReducedMotion()
    val visibilityProgress = animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = OnyxMotion.checkPopFloatSpec(reducedMotion),
        label = "onyx_inline_check_visibility"
    )
    val selectedProgress = animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = OnyxMotion.checkPopFloatSpec(reducedMotion),
        label = "onyx_inline_check_selected"
    )
    val popScale = rememberCircularCheckPopScale(isSelected = isSelected, isVisible = visible)
    val checkTint = remember(checkedTint) {
        if (checkedTint.luminance() > 0.55f) Color(0xFF0E1015) else Color.White
    }

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minWidth = 0))
                val v = visibilityProgress.value.coerceIn(0f, 1.08f)
                val animatedWidth = (placeable.width * v).roundToInt().coerceAtLeast(0)
                layout(animatedWidth, placeable.height) {
                    placeable.placeRelative(
                        x = animatedWidth - placeable.width,
                        y = 0
                    )
                }
            }
            .padding(end = endPadding)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    val v = visibilityProgress.value
                    alpha = v.coerceIn(0f, 1f)
                    val s = (0.78f + 0.22f * v) * popScale.value
                    scaleX = s
                    scaleY = s
                }
                .drawWithCache {
                    val strokePx = 1.5.dp.toPx()
                    val ringStroke = Stroke(width = strokePx)
                    val ringRadius = (size.minDimension - strokePx) * 0.5f
                    onDrawBehind {
                        if (visibilityProgress.value <= 0.001f) return@onDrawBehind
                        val p = selectedProgress.value.coerceIn(0f, 1f)
                        if (p < 0.999f) {
                            drawCircle(
                                color = uncheckedTint.copy(alpha = 0.45f * (1f - p)),
                                radius = ringRadius,
                                style = ringStroke
                            )
                        }
                        if (p > 0.001f) {
                            drawCircle(
                                color = checkedTint.copy(alpha = p),
                                radius = size.minDimension * 0.5f * (0.85f + 0.15f * p)
                            )
                        }
                    }
                }
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = if (visible) contentDescription else null,
                tint = checkTint,
                modifier = Modifier
                    .size(14.dp)
                    .graphicsLayer {
                        val p = selectedProgress.value.coerceIn(0f, 1f)
                        alpha = p
                        val s = 0.55f + 0.45f * p
                        scaleX = s
                        scaleY = s
                    }
            )
        }
    }
}

/**
 * Zero-relayout, always-mounted `22.dp` circular overlay checkmark badge for media cards
 * (`Clean List: Cinema`, Video Cinema Grid, and Vault Grid).
 *
 * Avoids `AnimatedVisibility` stalls by driving visibility, fill, and `0.85f -> 1.08f -> 1f`
 * pop strictly in `graphicsLayer` and `drawBehind`.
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
    val visibilityProgress = animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = OnyxMotion.checkPopFloatSpec(reducedMotion),
        label = "onyx_badge_check_visibility"
    )
    val selectedProgress = animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = OnyxMotion.checkPopFloatSpec(reducedMotion),
        label = "onyx_badge_check_selected"
    )
    val popScale = rememberCircularCheckPopScale(isSelected = isSelected, isVisible = visible)
    val checkTint = remember(accentColor) {
        if (accentColor.luminance() > 0.55f) Color(0xFF0E1015) else Color.White
    }
    val badgeSize = 22.dp
    val checkIconSize = 14.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(badgeSize)
            .graphicsLayer {
                val v = visibilityProgress.value
                alpha = v.coerceIn(0f, 1f)
                val s = (0.76f + 0.24f * v) * popScale.value
                scaleX = s
                scaleY = s
            }
            .drawWithCache {
                val strokePx = 1.5.dp.toPx()
                val ringStroke = Stroke(width = strokePx)
                val ringRadius = (size.minDimension - strokePx) * 0.5f
                onDrawBehind {
                    if (visibilityProgress.value <= 0.001f) return@onDrawBehind
                    val p = selectedProgress.value.coerceIn(0f, 1f)
                    if (p < 0.999f) {
                        if (showDarkPill) {
                            drawCircle(
                                color = Color(0x5A0A0D12).copy(alpha = 0.36f * (1f - p)),
                                radius = size.minDimension * 0.5f
                            )
                        }
                        drawCircle(
                            color = Color.White.copy(alpha = 0.72f * (1f - p)),
                            radius = ringRadius,
                            style = ringStroke
                        )
                    }
                    if (p > 0.001f) {
                        drawCircle(
                            color = accentColor.copy(alpha = p),
                            radius = size.minDimension * 0.5f * (0.85f + 0.15f * p)
                        )
                    }
                }
            }
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = if (visible) contentDescription else null,
            tint = checkTint,
            modifier = Modifier
                .size(checkIconSize)
                .graphicsLayer {
                    val p = selectedProgress.value.coerceIn(0f, 1f)
                    alpha = p
                    val s = 0.55f + 0.45f * p
                    scaleX = s
                    scaleY = s
                }
        )
    }
}

/**
 * Zero-relayout, zero-extra-RenderNode always-mounted circular overlay checkbox badge for
 * `Glass Pockets` and `Folio` cards.
 *
 * Draws scrim, ring, filled circle, outer halo, and rounded vector checkmark directly inside a
 * single `Box` + `drawWithCache` `onDrawBehind` pass with early exit when hidden, eliminating
 * 2 RenderNodes per card (36 layers on `Mini`) while preserving exact visuals, contrast, pop,
 * and zero Frame-1 multi-select hitch.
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
    val onyxTheme = LocalOnyxThemeState.current
    val isLightTheme = onyxTheme.isLightTheme
    val isWireframe = onyxTheme.appThemePalette.isWireframe
    val reducedMotion = rememberOnyxReducedMotion()
    val visibilityProgress = animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = OnyxMotion.checkPopFloatSpec(reducedMotion),
        label = "onyx_folder_checkbox_visibility"
    )
    val selectedProgress = animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = OnyxMotion.checkPopFloatSpec(reducedMotion),
        label = "onyx_folder_checkbox_selected"
    )
    val bounceScale = rememberCheckboxToggleBounce(
        isSelected = isSelected,
        isVisible = visible
    )

    val selectedFillColor = remember(isLightTheme, isWireframe, accentColor, onyxTheme.primaryTextColor) {
        if (isLightTheme) {
            val candidate = if (isWireframe || accentColor.luminance() > 0.55f) {
                onyxTheme.primaryTextColor
            } else {
                accentColor
            }
            if (candidate.luminance() > 0.55f) Color(0xFF1A1D24) else candidate
        } else {
            if (accentColor.luminance() < 0.28f) Color.White else accentColor
        }
    }
    val selectedOuterRimColor = if (isLightTheme) Color.White else Color.Black.copy(alpha = 0.5f)
    val selectedCheckTint = if (isLightTheme) Color.White else Color(0xFF0E1015)

    val badgeSize = if (compact) 22.dp else 24.dp
    val iconSize = if (compact) 13.5.dp else 15.dp

    Box(
        modifier = modifier
            .zIndex(12f)
            .size(badgeSize)
            .semantics {
                if (visible) {
                    semanticsContentDescription = contentDescription
                }
            }
            .drawWithCache {
                val ringStrokePx = 1.75.dp.toPx()
                val ringStroke = Stroke(width = ringStrokePx)
                val ringRadius = (size.minDimension - ringStrokePx) * 0.5f
                val haloStrokePx = 1.5.dp.toPx()
                val haloStroke = Stroke(width = haloStrokePx)
                val outerRadius = (size.minDimension - haloStrokePx) * 0.5f
                val fullRadius = size.minDimension * 0.5f
                val iconPx = iconSize.toPx()
                val iconUnit = iconPx / 24f
                val checkOriginX = (size.width - iconPx) * 0.5f
                val checkOriginY = (size.height - iconPx) * 0.5f
                val checkPath = Path().apply {
                    moveTo(checkOriginX + 5.0f * iconUnit, checkOriginY + 12.2f * iconUnit)
                    lineTo(checkOriginX + 9.4f * iconUnit, checkOriginY + 16.6f * iconUnit)
                    lineTo(checkOriginX + 19.0f * iconUnit, checkOriginY + 7.0f * iconUnit)
                }
                val checkStroke = Stroke(
                    width = 2.6f * iconUnit,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
                onDrawBehind {
                    val v = visibilityProgress.value
                    if (v <= 0.001f) return@onDrawBehind
                    val alphaV = v.coerceIn(0f, 1f)
                    val s = (0.72f + 0.28f * v) * bounceScale.value
                    val p = selectedProgress.value.coerceIn(0f, 1f)

                    scale(scaleX = s, scaleY = s, pivot = center) {
                        if (p < 0.999f) {
                            drawCircle(
                                color = Color.Black.copy(alpha = 0.32f * (1f - p) * alphaV),
                                radius = fullRadius
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = (1f - p) * alphaV),
                                radius = ringRadius,
                                style = ringStroke
                            )
                        }
                        if (p > 0.001f) {
                            val fillRadius = outerRadius * (0.86f + 0.14f * p)
                            drawCircle(
                                color = selectedFillColor.copy(alpha = p * alphaV),
                                radius = fillRadius
                            )
                            drawCircle(
                                color = selectedOuterRimColor.copy(alpha = selectedOuterRimColor.alpha * p * alphaV),
                                radius = outerRadius,
                                style = haloStroke
                            )
                            val checkScale = 0.55f + 0.45f * p
                            scale(scaleX = checkScale, scaleY = checkScale, pivot = center) {
                                drawPath(
                                    path = checkPath,
                                    color = selectedCheckTint.copy(alpha = p * alphaV),
                                    style = checkStroke
                                )
                            }
                        }
                    }
                }
            }
    )
}
