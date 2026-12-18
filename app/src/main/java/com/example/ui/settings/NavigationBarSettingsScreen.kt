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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BottomTab
import com.example.model.NavigationBarMode
import com.example.model.NocturneGlobalSettings
import com.example.ui.components.OnyxAutoHideScrollStateSync
import com.example.ui.components.OnyxSwitch
import com.example.ui.components.navIcon
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneCardElevated
import com.example.ui.theme.OnyxActivePill
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.onyxGlassSurface

@Composable
internal fun NavigationBarSettingsSubScreen(
    settings: NocturneGlobalSettings,
    accentColor: Color,
    onUpdateSettings: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val sanitizedTabs = remember(settings.bottomNavTabs) {
        BottomTab.sanitizeTabs(settings.bottomNavTabs.map { it.name })
    }
    val isHiddenMode = settings.navBarMode == NavigationBarMode.HIDDEN
    val displayedActiveTabs = remember(sanitizedTabs, isHiddenMode) {
        if (isHiddenMode) sanitizedTabs.filter { it != BottomTab.HOME } else sanitizedTabs
    }
    val availableTabs = remember(sanitizedTabs) {
        BottomTab.entries.filter { it !in sanitizedTabs }
    }
    val canAdd = sanitizedTabs.size < BottomTab.MAX_ACTIVE_TABS
    val isDefaultConfig = sanitizedTabs == BottomTab.DEFAULT_TABS &&
        settings.navBarMode == NavigationBarMode.FIXED &&
        settings.navBarShowLabels &&
        !settings.navBarCompactHeight

    OnyxAutoHideScrollStateSync(listState = listState)

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = settingsBottomContentPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("navigation_bar_settings_sub_screen")
    ) {
        // 1. APPEARANCE & VISIBILITY MODE
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .onyxGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        theme = onyxTheme,
                        useLiveBackdropBlur = false
                    )
                    .padding(14.dp)
            ) {
                Text(
                    text = "BAR MODE",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.sp,
                    color = TextSecondary
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NavigationBarMode.entries.forEach { mode ->
                        val selected = settings.navBarMode == mode
                        val modeTag = when (mode) {
                            NavigationBarMode.FIXED -> "nav_bar_mode_fixed"
                            NavigationBarMode.AUTO_HIDE -> "nav_bar_mode_auto_hide"
                            NavigationBarMode.HIDDEN -> "nav_bar_mode_hidden"
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(
                                    if (selected) accentColor.copy(alpha = 0.20f)
                                    else onyxTheme.glassElevatedColor
                                )
                                .border(
                                    width = if (selected) 1.25.dp else onyxTheme.glassBorderWidth,
                                    color = if (selected) accentColor else onyxTheme.glassBorderColor,
                                    shape = RoundedCornerShape(13.dp)
                                )
                                .clickable {
                                    if (!selected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onUpdateSettings { it.copy(navBarMode = mode) }
                                    }
                                }
                                .padding(horizontal = 6.dp)
                                .testTag(modeTag)
                        ) {
                            Text(
                                text = mode.label,
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.5.sp,
                                color = if (selected) TextPrimary else TextSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Text(
                    text = settings.navBarMode.description,
                    fontSize = 11.5.sp,
                    color = TextSecondary
                )

                // Show Labels toggle (disabled in Hidden mode)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (isHiddenMode) 0.45f else 1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !isHiddenMode) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUpdateSettings { it.copy(navBarShowLabels = !it.navBarShowLabels) }
                        }
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                        .testTag("nav_bar_show_labels_row")
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Show Labels",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = if (isHiddenMode) {
                                "Applies when bottom dock is visible"
                            } else {
                                "Hide text labels for a centered icons-only pill"
                            },
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    OnyxSwitch(
                        checked = settings.navBarShowLabels,
                        enabled = !isHiddenMode,
                        onCheckedChange = { checked ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUpdateSettings { it.copy(navBarShowLabels = checked) }
                        },
                        modifier = Modifier.testTag("nav_bar_show_labels_toggle")
                    )
                }

                // Compact Height toggle (disabled in Hidden mode)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (isHiddenMode) 0.45f else 1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !isHiddenMode) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUpdateSettings { it.copy(navBarCompactHeight = !it.navBarCompactHeight) }
                        }
                        .padding(vertical = 6.dp, horizontal = 4.dp)
                        .testTag("nav_bar_compact_height_row")
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Compact Height",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = if (isHiddenMode) {
                                "Applies when bottom dock is visible"
                            } else {
                                "Slimmer floating pill height"
                            },
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    OnyxSwitch(
                        checked = settings.navBarCompactHeight,
                        enabled = !isHiddenMode,
                        onCheckedChange = { checked ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUpdateSettings { it.copy(navBarCompactHeight = checked) }
                        },
                        modifier = Modifier.testTag("nav_bar_compact_height_toggle")
                    )
                }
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isHiddenMode) {
                            "Top Menu Shortcuts (${displayedActiveTabs.size}/${BottomTab.MAX_ACTIVE_TABS - 1})"
                        } else {
                            "Active Tabs (${sanitizedTabs.size}/${BottomTab.MAX_ACTIVE_TABS})"
                        },
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp,
                        color = TextSecondary,
                        modifier = Modifier.testTag("nav_bar_active_counter")
                    )
                    if (isHiddenMode) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Home is fixed as start screen. Pick 1–4 items for Home's ⋮ menu.",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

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
                            onUpdateSettings {
                                it.copy(
                                    bottomNavTabs = BottomTab.DEFAULT_TABS,
                                    navBarMode = NavigationBarMode.FIXED,
                                    navBarShowLabels = true,
                                    navBarCompactHeight = false
                                )
                            }
                        }
                        .padding(horizontal = 11.dp, vertical = 8.dp)
                        .testTag("nav_bar_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = "Reset navigation bar settings",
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

        // 3. ACTIVE TABS / TOP MENU SHORTCUTS SECTION
        itemsIndexed(
            items = displayedActiveTabs,
            key = { _, tab -> "active_${tab.name}" }
        ) { _, tab ->
            val sanitizedIndex = sanitizedTabs.indexOf(tab)
            val isPinnedHome = tab == BottomTab.HOME
            val isLocked = tab.isLocked
            val canMoveUp = !isPinnedHome && sanitizedIndex > 1
            val canMoveDown = !isPinnedHome && sanitizedIndex in 1 until sanitizedTabs.lastIndex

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
                        text = when (tab) {
                            BottomTab.HOME -> "Pinned first • Always accessible"
                            BottomTab.SETTINGS -> "Required • Always accessible"
                            else -> tab.description
                        },
                        fontSize = 11.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Move Up (↑) — non-Home items only, never moves above Home (index 0)
                IconButton(
                    onClick = {
                        if (canMoveUp) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val reordered = sanitizedTabs.toMutableList()
                            val item = reordered.removeAt(sanitizedIndex)
                            reordered.add(sanitizedIndex - 1, item)
                            onUpdateSettings {
                                it.copy(bottomNavTabs = BottomTab.sanitizeTabs(reordered.map { t -> t.name }))
                            }
                        }
                    },
                    enabled = canMoveUp,
                    modifier = Modifier
                        .alpha(if (canMoveUp) 1f else 0.28f)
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
                            val item = reordered.removeAt(sanitizedIndex)
                            reordered.add(sanitizedIndex + 1, item)
                            onUpdateSettings {
                                it.copy(bottomNavTabs = BottomTab.sanitizeTabs(reordered.map { t -> t.name }))
                            }
                        }
                    },
                    enabled = canMoveDown,
                    modifier = Modifier
                        .alpha(if (canMoveDown) 1f else 0.28f)
                        .testTag("nav_bar_move_down_${tab.name.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Move ${tab.label} down",
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Locked indicator for Home & Settings; Remove (−) for optional tabs
                if (isLocked) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("nav_bar_locked_${tab.name.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(onyxTheme.glassElevatedColor)
                                .border(0.8.dp, onyxTheme.glassBorderColor, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "${tab.label} is locked",
                                tint = TextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                } else {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUpdateSettings {
                                val next = sanitizedTabs.filterNot { t -> t == tab }
                                it.copy(bottomNavTabs = BottomTab.sanitizeTabs(next.map { t -> t.name }))
                            }
                        },
                        modifier = Modifier.testTag("nav_bar_remove_${tab.name.lowercase()}")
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
                    text = if (isHiddenMode) "AVAILABLE SHORTCUTS" else "AVAILABLE TABS",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.sp,
                    color = TextSecondary
                )
                if (!canAdd) {
                    Text(
                        text = if (isHiddenMode) {
                            "Maximum 4 menu shortcuts reached"
                        } else {
                            "Maximum 5 active tabs reached"
                        },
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
                    .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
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
                            onUpdateSettings {
                                val next = sanitizedTabs + tab
                                it.copy(bottomNavTabs = BottomTab.sanitizeTabs(next.map { t -> t.name }))
                            }
                        }
                    },
                    enabled = canAdd,
                    modifier = Modifier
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

