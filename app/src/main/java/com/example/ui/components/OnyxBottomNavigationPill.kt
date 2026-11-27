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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BottomTab
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.onyxGlassSurface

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
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val navBarShape = RoundedCornerShape(35.dp)
    val safeTabs = remember(tabs) {
        BottomTab.sanitizeTabs(tabs.map { it.name })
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

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(70.dp)
            .clip(navBarShape)
            .onyxGlassSurface(
                shape = navBarShape,
                theme = onyxTheme,
                useLiveBackdropBlur = !isPreview,
                isDock = true
            )
            .padding(horizontal = if (isDenseFiveTabLayout) 6.dp else 8.dp)
            .testTag(if (isPreview) "bottom_pill_nav_preview" else "bottom_pill_nav_bar")
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.CenterStart
        ) {
            val slotWidthDp = maxWidth / tabCount
            val slotWidthPx = constraints.maxWidth.toFloat() / tabCount

            // Layer 1 (Background): Single shared active-tab squircle pill gliding on the GPU
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(slotWidthDp)
                    .height(54.dp)
                    .graphicsLayer {
                        translationX = animatedTabIndex * slotWidthPx
                        val travelFactor = kotlin.math.abs(selectedTabIndex - animatedTabIndex).coerceIn(0f, 1.2f)
                        scaleX = 1f + (travelFactor * 0.10f)
                        scaleY = 1f - (travelFactor * 0.03f)
                    }
                    .clip(RoundedCornerShape(27.dp))
                    .background(onyxTheme.activeTabPillColor)
                    .then(
                        if (onyxTheme.activeTabPillBorderColor.alpha > 0f) {
                            Modifier.border(1.1.dp, onyxTheme.activeTabPillBorderColor, RoundedCornerShape(27.dp))
                        } else {
                            Modifier
                        }
                    )
            )

            // Layer 2 (Foreground): Equal-width tab items with smooth icon/label color transition & no ripple clash
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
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
                            .height(54.dp)
                            .clip(RoundedCornerShape(27.dp))
                            .clickable(
                                interactionSource = tabInteractionSource,
                                indication = null
                            ) { onSelectTab(tab) }
                            .padding(horizontal = if (isDenseFiveTabLayout) 2.dp else 4.dp)
                            .testTag(
                                if (isPreview) "preview_bottom_tab_${tab.name.lowercase()}"
                                else "bottom_tab_${tab.name.lowercase()}"
                            )
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = tab.navIcon(),
                                contentDescription = tab.label,
                                tint = contentColor,
                                modifier = Modifier.size(if (isDenseFiveTabLayout) 22.dp else 24.dp)
                            )
                            Spacer(modifier = Modifier.height(if (isDenseFiveTabLayout) 3.dp else 4.dp))
                            Text(
                                text = tab.label,
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = if (isDenseFiveTabLayout) 10.sp else 11.sp,
                                color = contentColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                }
            }
        }
    }
}
