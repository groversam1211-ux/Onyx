package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.model.AppUiTheme
import com.example.model.BottomTab
import com.example.ui.theme.AureoleStarDot
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.buildPureGlassTopEdgeSheenBrush
import com.example.ui.theme.onyxGlassSurface
import com.example.ui.theme.resolveAureoleExtraColors
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private const val DOCK_PILL_SPRING_DAMPING = 0.76f
private const val DOCK_PILL_SPRING_STIFFNESS = 340f
private const val M3E_DOCK_PILL_SPRING_DAMPING = 0.68f
private const val M3E_DOCK_PILL_SPRING_STIFFNESS = 480f
private const val DOCK_PILL_MAX_STRETCH_X = 0.15f
private const val DOCK_PILL_MAX_SQUASH_Y = 0.06f
private const val M3E_DOCK_PILL_MAX_POP_X = 0.055f
private const val M3E_DOCK_PILL_MAX_POP_Y = 0.025f
private const val DOCK_PILL_DRAG_LIFT = 0.04f
private const val DOCK_ICON_ARRIVAL_DELAY_MS = 45

private fun bottomTabLabelRes(tab: BottomTab): Int = when (tab) {
    BottomTab.HOME -> R.string.tab_home
    BottomTab.HISTORY -> R.string.tab_history
    BottomTab.SEARCH -> R.string.tab_search
    BottomTab.SETTINGS -> R.string.tab_settings
    BottomTab.VAULT -> R.string.tab_vault
    BottomTab.PLAYLISTS -> R.string.tab_playlists
    BottomTab.ALL_VIDEOS -> R.string.tab_all_videos
    BottomTab.FAVORITES -> R.string.tab_favorites
}

fun onyxDockPillHeightDp(
    showLabels: Boolean,
    heightPercent: Int = 100
): Dp {
    val baseDp = if (showLabels) 70f else 58f
    val scale = heightPercent.coerceIn(75, 130) / 100f
    return (baseDp * scale).dp
}

fun onyxDockClearanceAboveNavBarDp(
    showLabels: Boolean,
    heightPercent: Int = 100
): Dp = onyxDockPillHeightDp(showLabels = showLabels, heightPercent = heightPercent) + 24.dp

fun BottomTab.navIcon(): ImageVector = when (this) {
    BottomTab.HOME -> Icons.Rounded.Home
    BottomTab.HISTORY -> Icons.Rounded.History
    BottomTab.SEARCH -> Icons.Rounded.Search
    BottomTab.SETTINGS -> Icons.Rounded.Settings
    BottomTab.VAULT -> Icons.Rounded.Lock
    BottomTab.PLAYLISTS -> Icons.AutoMirrored.Rounded.PlaylistPlay
    BottomTab.ALL_VIDEOS -> Icons.Rounded.VideoLibrary
    BottomTab.FAVORITES -> Icons.Rounded.Favorite
}

@Composable
fun OnyxBottomNavigationPill(
    tabs: List<BottomTab>,
    activeTab: BottomTab,
    onSelectTab: (BottomTab) -> Unit,
    isPreview: Boolean = false,
    showLabels: Boolean = true,
    heightPercent: Int = 100,
    maxWidthPercent: Int = 100,
    buttonSpacingDp: Int = 8,
    isInteractable: Boolean = true,
    blurEnabled: Boolean = true,
    onHomeTabRoofRootOffset: ((Offset) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isM3Expressive = onyxTheme.isMaterialExpressive
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val systemAnimationsEnabled = rememberSystemAnimationsEnabled()
    val animationsEnabled = onyxTheme.enableNavBarAnimations && systemAnimationsEnabled

    val clampedHeightPercent = heightPercent.coerceIn(75, 130)
    val clampedMaxWidthPercent = maxWidthPercent.coerceIn(65, 100)
    val clampedSpacingDp = buttonSpacingDp.coerceIn(0, 32)
    val heightScale = clampedHeightPercent / 100f

    val pillHeight = onyxDockPillHeightDp(
        showLabels = showLabels,
        heightPercent = clampedHeightPercent
    )
    val rawInnerHeightDp = ((if (showLabels) 54f else 48f) * heightScale).dp
    val innerItemHeight = rawInnerHeightDp.coerceIn(38.dp, (pillHeight - 8.dp).coerceAtLeast(38.dp))
    val outerCornerRadius = pillHeight / 2
    val innerCornerRadius = innerItemHeight / 2
    val navBarShape = remember(outerCornerRadius) { RoundedCornerShape(outerCornerRadius) }
    val innerPillShape = remember(innerCornerRadius) { RoundedCornerShape(innerCornerRadius) }
    val tabNames = remember(tabs) { tabs.map { it.name } }
    val safeTabs = remember(tabNames) {
        BottomTab.sanitizeTabs(tabNames)
    }
    val tabCount = safeTabs.size.coerceIn(BottomTab.MIN_ACTIVE_TABS, BottomTab.MAX_ACTIVE_TABS)
    val selectedTabIndex = safeTabs.indexOf(activeTab).coerceIn(0, tabCount - 1)
    val isDenseFiveTabLayout = tabCount >= 5
    val horizontalDockPaddingDp = if (isM3Expressive) {
        if (isDenseFiveTabLayout) 7.dp else 10.dp
    } else {
        if (isDenseFiveTabLayout) 6.dp else 8.dp
    }

    val currentActiveTab by rememberUpdatedState(activeTab)
    val currentSelectedIndex by rememberUpdatedState(selectedTabIndex)
    val currentOnSelectTab by rememberUpdatedState(onSelectTab)
    val currentSafeTabs by rememberUpdatedState(safeTabs)

    val pillPosAnimatable = remember { Animatable(selectedTabIndex.toFloat()) }
    var isDraggingPill by remember { mutableStateOf(false) }
    var dragIndexFloat by remember { mutableFloatStateOf(selectedTabIndex.toFloat()) }
    var dragVelocitySlotsPerSec by remember { mutableFloatStateOf(0f) }
    var hoveredDragSlot by remember { mutableIntStateOf(selectedTabIndex) }

    val dragLiftProgress by animateFloatAsState(
        targetValue = if (isDraggingPill) 1f else 0f,
        animationSpec = if (animationsEnabled) {
            spring(dampingRatio = 0.78f, stiffness = 560f)
        } else {
            tween(durationMillis = 0)
        },
        label = "BottomNavPillDragLift"
    )

    // Synchronized per-tab icon micro-animation triggers & arrival delays
    val tabTriggerCounts = remember { mutableStateMapOf<BottomTab, Int>() }
    val tabArrivalDelays = remember { mutableStateMapOf<BottomTab, Int>() }
    var lastHandledTab by remember { mutableStateOf(activeTab) }

    LaunchedEffect(selectedTabIndex, tabCount, isDraggingPill, animationsEnabled, isM3Expressive) {
        if (isDraggingPill) return@LaunchedEffect
        val target = selectedTabIndex.coerceIn(0, tabCount - 1).toFloat()
        if (!animationsEnabled) {
            pillPosAnimatable.snapTo(target)
        } else {
            pillPosAnimatable.animateTo(
                targetValue = target,
                animationSpec = spring(
                    dampingRatio = if (isM3Expressive) M3E_DOCK_PILL_SPRING_DAMPING else DOCK_PILL_SPRING_DAMPING,
                    stiffness = if (isM3Expressive) M3E_DOCK_PILL_SPRING_STIFFNESS else DOCK_PILL_SPRING_STIFFNESS
                )
            )
        }
    }

    LaunchedEffect(activeTab) {
        if (activeTab != lastHandledTab) {
            tabArrivalDelays[activeTab] = DOCK_ICON_ARRIVAL_DELAY_MS
            tabTriggerCounts[activeTab] = (tabTriggerCounts[activeTab] ?: 0) + 1
            lastHandledTab = activeTab
        }
    }

    val widthFraction = clampedMaxWidthPercent / 100f
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth(widthFraction)
            .height(pillHeight)
            .then(
                if (onyxTheme.isPureGlassActive && onyxTheme.isLightTheme && !isPreview) {
                    Modifier.graphicsLayer {
                        shadowElevation = 10.dp.toPx()
                        shape = navBarShape
                        ambientShadowColor = Color(0xFF0F172A).copy(alpha = 0.14f)
                        spotShadowColor = Color(0xFF0F172A).copy(alpha = 0.18f)
                        clip = false
                    }
                } else if (isM3Expressive && onyxTheme.isLightTheme && !isPreview) {
                    Modifier.graphicsLayer {
                        shadowElevation = 8.dp.toPx()
                        shape = navBarShape
                        ambientShadowColor = Color(0xFF0F172A).copy(alpha = 0.10f)
                        spotShadowColor = Color(0xFF0F172A).copy(alpha = 0.14f)
                        clip = false
                    }
                } else {
                    Modifier
                }
            )
            .clip(navBarShape)
            .onyxGlassSurface(
                shape = navBarShape,
                theme = onyxTheme,
                useLiveBackdropBlur = !isPreview,
                blurEnabled = blurEnabled && onyxTheme.enableBackdropBlur,
                isDock = true
            )
            .then(
                if (onyxTheme.appUiTheme == AppUiTheme.PURE_GLASS && onyxTheme.enableBackdropBlur) {
                    val isLight = onyxTheme.isLightTheme
                    val glow = onyxTheme.borderGlowIntensity
                    val topSheenBrush = remember(isLight, glow) {
                        buildPureGlassTopEdgeSheenBrush(isLight = isLight, glow = glow)
                    }
                    Modifier.drawWithCache {
                        val inset = outerCornerRadius.toPx().coerceAtMost(size.width * 0.25f)
                        val y = 1.1.dp.toPx()
                        val strokePx = 0.75.dp.toPx()
                        onDrawWithContent {
                            drawContent()
                            drawLine(
                                brush = topSheenBrush,
                                start = Offset(inset, y),
                                end = Offset((size.width - inset).coerceAtLeast(inset), y),
                                strokeWidth = strokePx,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                } else if (onyxTheme.isAureoleTheme) {
                    val gold = resolveAureoleExtraColors(onyxTheme.isLightTheme).staffGold
                    Modifier.border(
                        width = 1.dp,
                        color = gold.copy(alpha = if (onyxTheme.isLightTheme) 0.56f else 0.44f),
                        shape = navBarShape
                    )
                } else {
                    Modifier
                }
            )
            .padding(horizontal = horizontalDockPaddingDp)
            .testTag(if (isPreview) "bottom_pill_nav_preview" else "bottom_pill_nav_bar")
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.CenterStart
        ) {
            val density = LocalDensity.current
            val minSlotWidthDp = if (showLabels) 42.dp else 36.dp
            val maxAllowedSpacingDp = if (tabCount > 1) {
                ((maxWidth - (minSlotWidthDp * tabCount)) / (tabCount - 1)).coerceAtLeast(0.dp)
            } else {
                0.dp
            }
            val effectiveSpacingDp = clampedSpacingDp.dp.coerceAtMost(maxAllowedSpacingDp)
            val totalSpacingDp = effectiveSpacingDp * (tabCount - 1)
            val slotWidthDp = ((maxWidth - totalSpacingDp) / tabCount).coerceAtLeast(24.dp)
            val slotWidthPx = with(density) { slotWidthDp.toPx() }
            val slotStepPx = with(density) { (slotWidthDp + effectiveSpacingDp).toPx() }
            val outerHorizontalPaddingPx = with(density) {
                horizontalDockPaddingDp.toPx()
            }

            val edgeSafetyPx = with(density) { 1.dp.toPx() }
            val totalTrackWidthPx = slotWidthPx + (tabCount - 1) * slotStepPx

            // Layer 1 (Background): Single shared active-tab squircle pill gliding on the GPU
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(slotWidthDp)
                    .height(innerItemHeight)
                    .graphicsLayer {
                        val pos = if (isDraggingPill) dragIndexFloat else pillPosAnimatable.value
                        translationX = pos * slotStepPx
                        val velFactor = if (isDraggingPill) {
                            (dragVelocitySlotsPerSec / 14f).coerceIn(0f, 1f)
                        } else {
                            (abs(pillPosAnimatable.velocity) / 14f).coerceIn(0f, 1f)
                        }
                        val travelFactor = if (isDraggingPill) {
                            0f
                        } else {
                            (abs(selectedTabIndex - pos) / 1.25f).coerceIn(0f, 1f)
                        }
                        val dropletEnergy = if (animationsEnabled) {
                            max(velFactor, travelFactor).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        val liftScale = 1f + (dragLiftProgress * DOCK_PILL_DRAG_LIFT)
                        val pillLeftPx = pos * slotStepPx
                        val roomLeftPx = (pillLeftPx + outerHorizontalPaddingPx - edgeSafetyPx).coerceAtLeast(0f)
                        val roomRightPx = ((totalTrackWidthPx - (pillLeftPx + slotWidthPx)) + outerHorizontalPaddingPx - edgeSafetyPx)
                            .coerceAtLeast(0f)
                        val minEdgeRoomPx = minOf(roomLeftPx, roomRightPx)
                        val edgeSafeMaxScaleX = if (slotWidthPx > 0f) {
                            1f + (2f * minEdgeRoomPx / slotWidthPx)
                        } else {
                            1f
                        }
                        val desiredScaleX = if (isM3Expressive) {
                            (1f + (dropletEnergy * M3E_DOCK_PILL_MAX_POP_X)) * liftScale
                        } else {
                            (1f + (dropletEnergy * DOCK_PILL_MAX_STRETCH_X)) * liftScale
                        }
                        val desiredScaleY = if (isM3Expressive) {
                            (1f + (dropletEnergy * M3E_DOCK_PILL_MAX_POP_Y)) * liftScale
                        } else {
                            (1f - (dropletEnergy * DOCK_PILL_MAX_SQUASH_Y)) * liftScale
                        }
                        transformOrigin = TransformOrigin.Center
                        scaleX = minOf(desiredScaleX, edgeSafeMaxScaleX)
                        scaleY = desiredScaleY
                    }
                    .clip(innerPillShape)
                    .background(onyxTheme.activeTabPillColor)
                    .then(
                        if (onyxTheme.activeTabPillBorderColor.alpha > 0f) {
                            Modifier.border(1.1.dp, onyxTheme.activeTabPillBorderColor, innerPillShape)
                        } else {
                            Modifier
                        }
                    )
            )

            // Layer 2 (Foreground): Equal-width tab items with safe dynamic spacing & drag-to-scrub
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(effectiveSpacingDp),
                modifier = Modifier.fillMaxSize()
            ) {
                safeTabs.forEachIndexed { index, tab ->
                    val visuallySelected = if (isDraggingPill) hoveredDragSlot == index else activeTab == tab
                    val activeInk = if (isM3Expressive) {
                        onyxTheme.m3OnSecondaryContainer
                    } else {
                        onyxTheme.primaryTextColor
                    }
                    val inactiveInk = if (isM3Expressive) onyxTheme.m3OnSurfaceVariant else onyxTheme.secondaryTextColor
                    val iconAccentColor = if (isM3Expressive) onyxTheme.m3Primary else onyxTheme.accentColor
                    val contentColor by animateColorAsState(
                        targetValue = if (visuallySelected) activeInk else inactiveInk,
                        animationSpec = if (animationsEnabled) tween(180) else tween(0),
                        label = "BottomNavTabColor_${tab.name}"
                    )
                    val tabInteractionSource = remember(tab) { MutableInteractionSource() }
                    val tabTriggerKey = tabTriggerCounts[tab] ?: 0
                    val tabArrivalDelay = tabArrivalDelays[tab] ?: 0

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .height(innerItemHeight)
                            .clip(innerPillShape)
                            .focusProperties { canFocus = isInteractable }
                            .clickable(
                                enabled = isInteractable,
                                interactionSource = tabInteractionSource,
                                indication = null
                            ) {
                                if (isInteractable) {
                                    val distance = abs(index - currentSelectedIndex)
                                    val delayMs = if (tab != currentActiveTab && distance >= 1) {
                                        DOCK_ICON_ARRIVAL_DELAY_MS
                                    } else {
                                        0
                                    }
                                    tabArrivalDelays[tab] = delayMs
                                    tabTriggerCounts[tab] = (tabTriggerCounts[tab] ?: 0) + 1
                                    lastHandledTab = tab
                                    onSelectTab(tab)
                                }
                            }
                            .then(
                                if (isInteractable && !isPreview && tabCount > 1 && slotStepPx > 1f) {
                                    Modifier.pointerInput(index, tabCount, slotStepPx, slotWidthPx, isInteractable) {
                                        val touchSlop = viewConfiguration.touchSlop
                                        val slotOriginX = index * slotStepPx
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            var dragStarted = false
                                            var totalDx = 0f
                                            var totalDy = 0f
                                            var lastEventTimeMs = down.uptimeMillis
                                            var lastSlotIdx = index.coerceIn(0, tabCount - 1)

                                            try {
                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                    if (!change.pressed) {
                                                        if (dragStarted) {
                                                            val releaseIdx = dragIndexFloat.roundToInt().coerceIn(0, tabCount - 1)
                                                            val targetTab = currentSafeTabs.getOrNull(releaseIdx)
                                                            val snappedFrom = dragIndexFloat
                                                            coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                                pillPosAnimatable.snapTo(snappedFrom)
                                                            }
                                                            if (targetTab != null) {
                                                                tabArrivalDelays[targetTab] = 0
                                                                tabTriggerCounts[targetTab] = (tabTriggerCounts[targetTab] ?: 0) + 1
                                                                lastHandledTab = targetTab
                                                                currentOnSelectTab(targetTab)
                                                            }
                                                            isDraggingPill = false
                                                            dragVelocitySlotsPerSec = 0f
                                                            change.consume()
                                                        }
                                                        break
                                                    }

                                                    val delta = change.positionChange()
                                                    totalDx += delta.x
                                                    totalDy += delta.y

                                                    if (!dragStarted) {
                                                        if (abs(totalDx) > touchSlop && abs(totalDx) >= abs(totalDy)) {
                                                            dragStarted = true
                                                            isDraggingPill = true
                                                            val pillX = slotOriginX + change.position.x
                                                            val initialContinuous = ((pillX - slotWidthPx * 0.5f) / slotStepPx)
                                                                .coerceIn(0f, (tabCount - 1).toFloat())
                                                            dragIndexFloat = initialContinuous
                                                            lastSlotIdx = initialContinuous.roundToInt().coerceIn(0, tabCount - 1)
                                                            hoveredDragSlot = lastSlotIdx
                                                            lastEventTimeMs = change.uptimeMillis
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            change.consume()
                                                        } else if (abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx)) {
                                                            break
                                                        }
                                                    } else {
                                                        val pillX = slotOriginX + change.position.x
                                                        val continuous = ((pillX - slotWidthPx * 0.5f) / slotStepPx)
                                                            .coerceIn(0f, (tabCount - 1).toFloat())
                                                        val dtSec = ((change.uptimeMillis - lastEventTimeMs).coerceAtLeast(1L)) / 1000f
                                                        val instantVel = abs(continuous - dragIndexFloat) / dtSec
                                                        dragVelocitySlotsPerSec = (dragVelocitySlotsPerSec * 0.55f) + (instantVel * 0.45f)
                                                        lastEventTimeMs = change.uptimeMillis
                                                        dragIndexFloat = continuous
                                                        val nearest = continuous.roundToInt().coerceIn(0, tabCount - 1)
                                                        if (nearest != lastSlotIdx) {
                                                            lastSlotIdx = nearest
                                                            hoveredDragSlot = nearest
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        }
                                                        change.consume()
                                                    }
                                                }
                                            } finally {
                                                if (dragStarted && isDraggingPill) {
                                                    val snappedFrom = dragIndexFloat
                                                    coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                        pillPosAnimatable.snapTo(snappedFrom)
                                                    }
                                                    isDraggingPill = false
                                                    dragVelocitySlotsPerSec = 0f
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(horizontal = if (isDenseFiveTabLayout) 2.dp else 4.dp)
                            .testTag(
                                if (isPreview) "preview_bottom_tab_${tab.name.lowercase(java.util.Locale.ROOT)}"
                                else "bottom_tab_${tab.name.lowercase(java.util.Locale.ROOT)}"
                            )
                    ) {
                        if (showLabels) {
                            val baseIconDp = if (isDenseFiveTabLayout) 22f else 24f
                            val iconScale = heightScale.coerceIn(0.80f, 1.20f)
                            val iconSize = (baseIconDp * iconScale).dp
                            val labelSp = ((if (isDenseFiveTabLayout) 10f else 11f) * heightScale.coerceIn(0.86f, 1.15f)).sp
                            val spacerDp = ((if (isDenseFiveTabLayout) 2.5f else 3.5f) * heightScale.coerceIn(0.65f, 1.25f)).dp

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                    val tabLabel = stringResource(bottomTabLabelRes(tab))
                                    OnyxDockAnimatedIcon(
                                        tab = tab,
                                        isSelected = visuallySelected,
                                        baseInk = contentColor,
                                        accentColor = iconAccentColor,
                                        pillBackgroundColor = onyxTheme.activeTabPillColor,
                                        isLightTheme = onyxTheme.isLightTheme,
                                        triggerKey = tabTriggerKey,
                                        arrivalDelayMs = tabArrivalDelay,
                                        animationsEnabled = animationsEnabled,
                                        contentDescription = tabLabel,
                                        modifier = Modifier
                                            .size(iconSize)
                                            .then(
                                                if (tab == BottomTab.HOME && onHomeTabRoofRootOffset != null) {
                                                    Modifier.onGloballyPositioned { coords ->
                                                        if (coords.isAttached) {
                                                            val b = coords.boundsInRoot()
                                                            onHomeTabRoofRootOffset(Offset(b.center.x, b.top))
                                                        }
                                                    }
                                                } else Modifier
                                            )
                                    )
                                    Spacer(modifier = Modifier.height(spacerDp))
                                    OnyxAutoSizeText(
                                        text = tabLabel,
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = if (isM3Expressive && visuallySelected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxFontSize = labelSp,
                                        minFontSize = 8.sp,
                                        color = contentColor,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip
                                    )
                                }
                            } else {
                                val baseIconDp = if (isDenseFiveTabLayout) 23f else 25f
                                val iconSize = (baseIconDp * heightScale.coerceIn(0.82f, 1.24f)).dp
                                val tabLabel = stringResource(bottomTabLabelRes(tab))
                                OnyxDockAnimatedIcon(
                                    tab = tab,
                                    isSelected = visuallySelected,
                                    baseInk = contentColor,
                                    accentColor = iconAccentColor,
                                    pillBackgroundColor = onyxTheme.activeTabPillColor,
                                    isLightTheme = onyxTheme.isLightTheme,
                                    triggerKey = tabTriggerKey,
                                    arrivalDelayMs = tabArrivalDelay,
                                    animationsEnabled = animationsEnabled,
                                    contentDescription = tabLabel,
                                    modifier = Modifier
                                        .size(iconSize)
                                        .then(
                                            if (tab == BottomTab.HOME && onHomeTabRoofRootOffset != null) {
                                                Modifier.onGloballyPositioned { coords ->
                                                    if (coords.isAttached) {
                                                        val b = coords.boundsInRoot()
                                                        onHomeTabRoofRootOffset(Offset(b.center.x, b.top))
                                                    }
                                                }
                                            } else Modifier
                                        )
                                )
                            }
                        if (onyxTheme.isAureoleTheme && visuallySelected) {
                            AureoleStarDot(
                                isLight = onyxTheme.isLightTheme,
                                starSize = 4.5.dp,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
