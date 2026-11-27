package com.example.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BottomTab
import com.example.ui.components.OnyxBottomNavigationPill
import com.example.ui.components.navIcon
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxDockBottomClearance
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneCardElevated
import com.example.ui.theme.OnyxActivePill
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.onyxGlassSurface

@Composable
internal fun NavigationBarSettingsSubScreen(
    activeTabs: List<BottomTab>,
    accentColor: Color,
    onUpdateTabs: (List<BottomTab>) -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val sanitizedTabs = remember(activeTabs) {
        BottomTab.sanitizeTabs(activeTabs.map { it.name })
    }
    var previewSelectedTab by remember { mutableStateOf(sanitizedTabs.first()) }
    LaunchedEffect(sanitizedTabs) {
        if (previewSelectedTab !in sanitizedTabs) {
            previewSelectedTab = sanitizedTabs.first()
        }
    }

    val availableTabs = remember(sanitizedTabs) {
        BottomTab.entries.filter { it !in sanitizedTabs }
    }
    val canRemove = sanitizedTabs.size > BottomTab.MIN_ACTIVE_TABS
    val canAdd = sanitizedTabs.size < BottomTab.MAX_ACTIVE_TABS
    val isDefaultConfig = sanitizedTabs == BottomTab.DEFAULT_TABS

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 24.dp + LocalOnyxDockBottomClearance.current
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("navigation_bar_settings_sub_screen")
    ) {
        // 1. LIVE INTERACTIVE MINI-PREVIEW
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onyxGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        theme = onyxTheme,
                        useLiveBackdropBlur = false
                    )
                    .padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "LIVE PREVIEW",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.sp,
                        color = accentColor
                    )
                    Text(
                        text = "Tap tabs to test bounce",
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                OnyxBottomNavigationPill(
                    tabs = sanitizedTabs,
                    activeTab = previewSelectedTab,
                    onSelectTab = { tapped ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        previewSelectedTab = tapped
                    },
                    isPreview = true
                )
            }
        }

        // 2. HEADER COUNTER + RESET BUTTON
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = "Active Tabs (${sanitizedTabs.size}/${BottomTab.MAX_ACTIVE_TABS}) • Min ${BottomTab.MIN_ACTIVE_TABS}, Max ${BottomTab.MAX_ACTIVE_TABS}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp,
                    color = TextSecondary,
                    modifier = Modifier.testTag("nav_bar_active_counter")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(onyxTheme.glassElevatedColor)
                        .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, CircleShape)
                        .alpha(if (isDefaultConfig) 0.5f else 1f)
                        .clickable(enabled = !isDefaultConfig) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUpdateTabs(BottomTab.DEFAULT_TABS)
                        }
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                        .testTag("nav_bar_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = "Reset navigation bar tabs",
                        tint = TextPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Reset",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp,
                        color = TextPrimary
                    )
                }
            }
        }

        // 3. ACTIVE TABS SECTION (REORDER ↑↓ + REMOVE −)
        itemsIndexed(
            items = sanitizedTabs,
            key = { _, tab -> "active_${tab.name}" }
        ) { index, tab ->
            val canMoveUp = index > 0
            val canMoveDown = index < sanitizedTabs.lastIndex

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .onyxGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        theme = onyxTheme,
                        useLiveBackdropBlur = false
                    )
                    .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
                    .testTag("nav_bar_active_row_${tab.name.lowercase()}")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(OnyxActivePill)
                ) {
                    Icon(
                        imageVector = tab.navIcon(),
                        contentDescription = tab.label,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tab.label,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = tab.description,
                        fontSize = 11.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Move Up (↑)
                IconButton(
                    onClick = {
                        if (canMoveUp) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val reordered = sanitizedTabs.toMutableList()
                            val item = reordered.removeAt(index)
                            reordered.add(index - 1, item)
                            onUpdateTabs(reordered)
                        }
                    },
                    enabled = canMoveUp,
                    modifier = Modifier
                        .size(36.dp)
                        .alpha(if (canMoveUp) 1f else 0.30f)
                        .testTag("nav_bar_move_up_${tab.name.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Move ${tab.label} up",
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Move Down (↓)
                IconButton(
                    onClick = {
                        if (canMoveDown) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val reordered = sanitizedTabs.toMutableList()
                            val item = reordered.removeAt(index)
                            reordered.add(index + 1, item)
                            onUpdateTabs(reordered)
                        }
                    },
                    enabled = canMoveDown,
                    modifier = Modifier
                        .size(36.dp)
                        .alpha(if (canMoveDown) 1f else 0.30f)
                        .testTag("nav_bar_move_down_${tab.name.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Move ${tab.label} down",
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Remove (−)
                IconButton(
                    onClick = {
                        if (canRemove) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUpdateTabs(sanitizedTabs.filterNot { it == tab })
                        }
                    },
                    enabled = canRemove,
                    modifier = Modifier
                        .size(36.dp)
                        .alpha(if (canRemove) 1f else 0.30f)
                        .testTag("nav_bar_remove_${tab.name.lowercase()}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(NocturneCardElevated)
                            .border(0.8.dp, onyxTheme.glassBorderColor, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Remove ${tab.label}",
                            tint = Color(0xFFFF6B6B),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // 4. AVAILABLE TABS SECTION (ADD +)
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = "AVAILABLE TABS",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.sp,
                    color = TextSecondary
                )
                if (!canAdd) {
                    Text(
                        text = "Maximum 5 active tabs reached",
                        fontSize = 11.sp,
                        color = accentColor
                    )
                }
            }
        }

        items(
            items = availableTabs,
            key = { tab -> "available_${tab.name}" }
        ) { tab ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .onyxGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        theme = onyxTheme,
                        useLiveBackdropBlur = false
                    )
                    .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp)
                    .testTag("nav_bar_available_row_${tab.name.lowercase()}")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(onyxTheme.glassElevatedColor)
                ) {
                    Icon(
                        imageVector = tab.navIcon(),
                        contentDescription = tab.label,
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tab.label,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = tab.description,
                        fontSize = 11.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Add (+)
                IconButton(
                    onClick = {
                        if (canAdd) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUpdateTabs(sanitizedTabs + tab)
                        }
                    },
                    enabled = canAdd,
                    modifier = Modifier
                        .size(38.dp)
                        .alpha(if (canAdd) 1f else 0.30f)
                        .testTag("nav_bar_add_${tab.name.lowercase()}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.20f))
                            .border(0.9.dp, accentColor.copy(alpha = 0.65f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add ${tab.label}",
                            tint = accentColor,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}
