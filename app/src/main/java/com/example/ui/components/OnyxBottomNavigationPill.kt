package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppUiTheme
import com.example.model.BottomTab
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.buildPureGlassTopEdgeSheenBrush
import com.example.ui.theme.onyxGlassSurface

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
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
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

    val animatedTabIndex by animateFloatAsState(
        targetValue = selectedTabIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = 400f
        ),
        label = "BottomNavPillGlide"
    )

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
                } else {
                    Modifier
                }
            )
            .clip(navBarShape)
            .onyxGlassSurface(
                shape = navBarShape,
                theme = onyxTheme,
                useLiveBackdropBlur = !isPreview,
                blurEnabled = blurEnabled,
                isDock = true
            )
            .then(
                if (onyxTheme.appUiTheme == AppUiTheme.PURE_GLASS) {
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
                } else {
                    Modifier
                }
            )
            .padding(horizontal = if (isDenseFiveTabLayout) 6.dp else 8.dp)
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
            val slotStepPx = with(density) { (slotWidthDp + effectiveSpacingDp).toPx() }

            // Layer 1 (Background): Single shared active-tab squircle pill gliding on the GPU
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(slotWidthDp)
                    .height(innerItemHeight)
                    .graphicsLayer {
                        translationX = animatedTabIndex * slotStepPx
                        val travelFactor = kotlin.math.abs(selectedTabIndex - animatedTabIndex).coerceIn(0f, 1.2f)
                        scaleX = 1f + (travelFactor * 0.10f)
                        scaleY = 1f - (travelFactor * 0.03f)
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

            // Layer 2 (Foreground): Equal-width tab items with safe dynamic spacing & no ripple clash
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(effectiveSpacingDp),
                modifier = Modifier.fillMaxSize()
            ) {
                safeTabs.forEach { tab ->
                    val selected = activeTab == tab
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) onyxTheme.primaryTextColor else onyxTheme.secondaryTextColor,
                        animationSpec = tween(180),
                        label = "BottomNavTabColor_${tab.name}"
                    )
                    val tabInteractionSource = remember(tab) { MutableInteractionSource() }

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
                                    onSelectTab(tab)
                                }
                            }
                            .padding(horizontal = if (isDenseFiveTabLayout) 2.dp else 4.dp)
                            .testTag(
                                if (isPreview) "preview_bottom_tab_${tab.name.lowercase()}"
                                else "bottom_tab_${tab.name.lowercase()}"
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
                                Icon(
                                    imageVector = tab.navIcon(),
                                    contentDescription = tab.label,
                                    tint = contentColor,
                                    modifier = Modifier.size(iconSize)
                                )
                                Spacer(modifier = Modifier.height(spacerDp))
                                Text(
                                    text = tab.label,
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = labelSp,
                                    color = contentColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Clip
                                )
                            }
                        } else {
                            val baseIconDp = if (isDenseFiveTabLayout) 23f else 25f
                            val iconSize = (baseIconDp * heightScale.coerceIn(0.82f, 1.24f)).dp
                            Icon(
                                imageVector = tab.navIcon(),
                                contentDescription = tab.label,
                                tint = contentColor,
                                modifier = Modifier.size(iconSize)
                            )
                        }
                    }
                }
            }
        }
    }
}
