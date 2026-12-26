package com.example.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.example.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BottomTab
import com.example.model.NavBarScrollSensitivity
import com.example.model.NavBarSizePreviewState
import com.example.model.NavigationBarMode
import com.example.model.NocturneGlobalSettings
import com.example.ui.components.OnyxAutoHideScrollStateSync
import com.example.ui.components.OnyxAutoSizeText
import com.example.ui.components.OnyxSwitch
import com.example.ui.components.navIcon
import com.example.ui.components.onyxDockClearanceAboveNavBarDp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneCardElevated
import com.example.ui.theme.OnyxActivePill
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.onyxGlassSurface
import kotlin.math.roundToInt

@Composable
private fun formatBarSizeSummary(
    heightPercent: Int,
    maxWidthPercent: Int,
    buttonSpacingDp: Int
): String {
    val safeHeight = heightPercent.coerceIn(75, 130)
    val safeWidth = maxWidthPercent.coerceIn(65, 100)
    val safeSpacing = buttonSpacingDp.coerceIn(0, 32)
    return if (safeSpacing == 8) {
        stringResource(R.string.nav_bar_size_summary_standard, safeHeight, safeWidth)
    } else {
        stringResource(R.string.nav_bar_size_summary_custom, safeHeight, safeWidth, safeSpacing)
    }
}

@Composable
internal fun NavigationBarSettingsSubScreen(
    settings: NocturneGlobalSettings,
    accentColor: Color,
    barSizePreview: NavBarSizePreviewState = NavBarSizePreviewState(),
    isSyncEnabled: Boolean = true,
    onUpdateSettings: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit,
    onOpenBarSizeMenu: () -> Unit = {},
    onUpdateBarSizePreview: (heightPercent: Int?, maxWidthPercent: Int?, buttonSpacingDp: Int?) -> Unit = { _, _, _ -> },
    onResetBarSizePreview: () -> Unit = {},
    onCancelBarSizeMenu: () -> Unit = {},
    onConfirmBarSizeMenu: () -> Unit = {},
    listState: LazyListState = rememberLazyListState()
) {
    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val sanitizedTabs = remember(settings.bottomNavTabs) {
        BottomTab.sanitizeTabs(settings.bottomNavTabs.map { it.name })
    }
    val isHiddenMode = settings.navBarMode == NavigationBarMode.HIDDEN
    val isAutoHideMode = settings.navBarMode == NavigationBarMode.AUTO_HIDE
    val displayedActiveTabs = remember(sanitizedTabs, isHiddenMode) {
        if (isHiddenMode) sanitizedTabs.filter { it != BottomTab.HOME } else sanitizedTabs
    }
    val availableTabs = remember(sanitizedTabs) {
        BottomTab.entries.filter { it !in sanitizedTabs }
    }
    val canAdd = sanitizedTabs.size < BottomTab.MAX_ACTIVE_TABS
    val currentHeightPercent = settings.navBarHeightPercent.coerceIn(75, 130)
    val currentMaxWidthPercent = settings.navBarMaxWidthPercent.coerceIn(65, 100)
    val currentButtonSpacingDp = settings.navBarButtonSpacingDp.coerceIn(0, 32)
    val isDefaultConfig = sanitizedTabs == BottomTab.DEFAULT_TABS &&
        settings.navBarMode == NavigationBarMode.FIXED &&
        settings.navBarScrollSensitivity == NavBarScrollSensitivity.BALANCED &&
        settings.navBarShowLabels &&
        !settings.pinFirstShortcutToHomeTopBar &&
        currentHeightPercent == 100 &&
        currentMaxWidthPercent == 100 &&
        currentButtonSpacingDp == 8

    OnyxAutoHideScrollStateSync(listState = listState, enabled = isSyncEnabled)

    Box(modifier = Modifier.fillMaxSize()) {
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
                        text = stringResource(R.string.nav_header_bar_mode),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.sp,
                        color = TextSecondary
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        NavigationBarMode.entries.forEach { mode ->
                            val selected = settings.navBarMode == mode
                            val modeTag = when (mode) {
                                NavigationBarMode.FIXED -> "nav_bar_mode_fixed"
                                NavigationBarMode.AUTO_HIDE -> "nav_bar_mode_auto_hide"
                                NavigationBarMode.HIDDEN -> "nav_bar_mode_hidden"
                            }
                            val chipBg = if (selected) {
                                if (onyxTheme.isLightTheme) {
                                    lerp(onyxTheme.glassSurfaceColor, accentColor, 0.12f)
                                } else {
                                    accentColor.copy(alpha = 0.20f)
                                }
                            } else {
                                onyxTheme.glassElevatedColor
                            }
                            val chipBorderColor = if (selected) {
                                accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.26f else 0.48f)
                            } else {
                                onyxTheme.glassBorderColor
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(chipBg)
                                    .border(
                                        width = if (selected) 1.dp else onyxTheme.glassBorderWidth,
                                        color = chipBorderColor,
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
                                OnyxAutoSizeText(
                                    text = mode.localizedLabel(),
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxFontSize = 12.5.sp,
                                    minFontSize = 9.5.sp,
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
                        text = settings.navBarMode.localizedDescription(),
                        fontSize = 11.5.sp,
                        color = TextSecondary
                    )

                    // Scroll Sensitivity segmented pill selector (active when Auto-Hide is selected)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (isAutoHideMode) 1f else 0.45f)
                    ) {
                        Text(
                            text = stringResource(R.string.nav_header_scroll_sensitivity),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp,
                            color = TextSecondary
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                        ) {
                            NavBarScrollSensitivity.entries.forEach { sensitivity ->
                                val selected = settings.navBarScrollSensitivity == sensitivity
                                val sensitivityTag = when (sensitivity) {
                                    NavBarScrollSensitivity.LOW -> "nav_bar_scroll_sensitivity_low"
                                    NavBarScrollSensitivity.BALANCED -> "nav_bar_scroll_sensitivity_balanced"
                                    NavBarScrollSensitivity.HIGH -> "nav_bar_scroll_sensitivity_high"
                                }
                                val chipBg = if (selected) {
                                    if (onyxTheme.isLightTheme) {
                                        lerp(onyxTheme.glassSurfaceColor, accentColor, 0.12f)
                                    } else {
                                        accentColor.copy(alpha = 0.20f)
                                    }
                                } else {
                                    onyxTheme.glassElevatedColor
                                }
                                val chipBorderColor = if (selected) {
                                    accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.26f else 0.48f)
                                } else {
                                    onyxTheme.glassBorderColor
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .heightIn(min = 48.dp)
                                        .clip(CircleShape)
                                        .background(chipBg)
                                        .border(
                                            width = if (selected) 1.dp else onyxTheme.glassBorderWidth,
                                            color = chipBorderColor,
                                            shape = CircleShape
                                        )
                                        .clickable(enabled = isAutoHideMode) {
                                            if (!selected) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onUpdateSettings { it.copy(navBarScrollSensitivity = sensitivity) }
                                            }
                                        }
                                        .padding(horizontal = 6.dp)
                                        .testTag(sensitivityTag)
                                ) {
                                    OnyxAutoSizeText(
                                        text = sensitivity.localizedLabel(),
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxFontSize = 12.5.sp,
                                        minFontSize = 9.5.sp,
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
                            text = stringResource(
                                if (isAutoHideMode) {
                                    R.string.nav_scroll_sens_desc_auto
                                } else {
                                    R.string.nav_scroll_sens_desc_inactive
                                }
                            ),
                            fontSize = 11.sp,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Show Labels toggle (disabled in Hidden mode)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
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
                                text = stringResource(R.string.nav_show_labels_title),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = stringResource(
                                    if (isHiddenMode) {
                                        R.string.nav_applies_when_visible
                                    } else {
                                        R.string.nav_show_labels_desc
                                    }
                                ),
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

                    // Bar Size clickable sub-menu tile (disabled in Hidden mode)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .alpha(if (isHiddenMode) 0.45f else 1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isHiddenMode) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenBarSizeMenu()
                            }
                            .padding(vertical = 6.dp, horizontal = 4.dp)
                            .testTag("nav_bar_size_row")
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.nav_bar_size_title),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = if (isHiddenMode) {
                                    stringResource(R.string.nav_applies_when_visible)
                                } else {
                                    formatBarSizeSummary(
                                        heightPercent = currentHeightPercent,
                                        maxWidthPercent = currentMaxWidthPercent,
                                        buttonSpacingDp = currentButtonSpacingDp
                                    )
                                },
                                fontSize = 11.sp,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = stringResource(R.string.nav_bar_size_cd),
                            tint = TextSecondary,
                            modifier = Modifier.size(20.dp)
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
                                stringResource(
                                    R.string.nav_top_menu_shortcuts_count,
                                    displayedActiveTabs.size,
                                    BottomTab.MAX_ACTIVE_TABS - 1
                                )
                            } else {
                                stringResource(
                                    R.string.nav_active_tabs_count_format,
                                    sanitizedTabs.size,
                                    BottomTab.MAX_ACTIVE_TABS
                                )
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
                                text = stringResource(R.string.nav_hidden_mode_hint),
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
                            .heightIn(min = 48.dp)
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
                                        navBarScrollSensitivity = NavBarScrollSensitivity.BALANCED,
                                        navBarShowLabels = true,
                                        pinFirstShortcutToHomeTopBar = false,
                                        navBarHeightPercent = 100,
                                        navBarMaxWidthPercent = 100,
                                        navBarButtonSpacingDp = 8
                                    )
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("nav_bar_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = stringResource(R.string.nav_reset_cd),
                            tint = TextPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.action_reset),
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
            ) { displayedIndex, tab ->
                val isLocked = tab.isLocked
                val canMoveUp = displayedIndex > 0
                val canMoveDown = displayedIndex in 0 until displayedActiveTabs.lastIndex

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onyxGlassSurface(
                            shape = RoundedCornerShape(16.dp),
                            theme = onyxTheme,
                            useLiveBackdropBlur = false
                        )
                ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
                        .testTag("nav_bar_active_row_${tab.name.lowercase(java.util.Locale.ROOT)}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(OnyxActivePill)
                    ) {
                        val localizedTabLabel = tab.localizedLabel()
                        Icon(
                            imageVector = tab.navIcon(),
                            contentDescription = localizedTabLabel,
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tab.localizedLabel(),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when (tab) {
                                BottomTab.HOME -> stringResource(R.string.nav_tab_home_locked_desc)
                                BottomTab.SETTINGS -> stringResource(R.string.nav_tab_settings_locked_desc)
                                else -> tab.localizedDescription()
                            },
                            fontSize = 11.sp,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Move Up (↑) — all active tabs including Home & Settings can freely reorder
                    IconButton(
                        onClick = {
                            if (canMoveUp) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val targetTab = displayedActiveTabs[displayedIndex - 1]
                                val reordered = sanitizedTabs.toMutableList()
                                val idxA = reordered.indexOf(tab)
                                val idxB = reordered.indexOf(targetTab)
                                if (idxA >= 0 && idxB >= 0) {
                                    reordered[idxA] = targetTab
                                    reordered[idxB] = tab
                                    onUpdateSettings {
                                        it.copy(bottomNavTabs = BottomTab.sanitizeTabs(reordered.map { t -> t.name }))
                                    }
                                }
                            }
                        },
                        enabled = canMoveUp,
                        modifier = Modifier
                            .alpha(if (canMoveUp) 1f else 0.28f)
                            .testTag("nav_bar_move_up_${tab.name.lowercase(java.util.Locale.ROOT)}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = stringResource(R.string.nav_cd_move_tab_up, tab.localizedLabel()),
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Move Down (↓)
                    IconButton(
                        onClick = {
                            if (canMoveDown) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val targetTab = displayedActiveTabs[displayedIndex + 1]
                                val reordered = sanitizedTabs.toMutableList()
                                val idxA = reordered.indexOf(tab)
                                val idxB = reordered.indexOf(targetTab)
                                if (idxA >= 0 && idxB >= 0) {
                                    reordered[idxA] = targetTab
                                    reordered[idxB] = tab
                                    onUpdateSettings {
                                        it.copy(bottomNavTabs = BottomTab.sanitizeTabs(reordered.map { t -> t.name }))
                                    }
                                }
                            }
                        },
                        enabled = canMoveDown,
                        modifier = Modifier
                            .alpha(if (canMoveDown) 1f else 0.28f)
                            .testTag("nav_bar_move_down_${tab.name.lowercase(java.util.Locale.ROOT)}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.nav_cd_move_tab_down, tab.localizedLabel()),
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
                                .testTag("nav_bar_locked_${tab.name.lowercase(java.util.Locale.ROOT)}")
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
                                    contentDescription = stringResource(R.string.nav_cd_tab_locked, tab.localizedLabel()),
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
                            modifier = Modifier.testTag("nav_bar_remove_${tab.name.lowercase(java.util.Locale.ROOT)}")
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
                                    contentDescription = stringResource(R.string.nav_cd_remove_tab, tab.localizedLabel()),
                                    tint = Color(0xFFFF6B6B),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                if (isHiddenMode && displayedIndex == 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .height(0.8.dp)
                            .background(
                                onyxTheme.glassBorderColor.copy(
                                    alpha = if (onyxTheme.isLightTheme) 0.55f else 0.45f
                                )
                            )
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onUpdateSettings {
                                    it.copy(pinFirstShortcutToHomeTopBar = !it.pinFirstShortcutToHomeTopBar)
                                }
                            }
                            .padding(start = 14.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)
                            .testTag("nav_bar_pin_first_shortcut_row")
                    ) {
                        Text(
                            text = stringResource(R.string.nav_show_in_home_top_bar),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.5.sp,
                            color = if (settings.pinFirstShortcutToHomeTopBar) TextPrimary else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        )
                        OnyxSwitch(
                            checked = settings.pinFirstShortcutToHomeTopBar,
                            onCheckedChange = { checked ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onUpdateSettings {
                                    it.copy(pinFirstShortcutToHomeTopBar = checked)
                                }
                            },
                            modifier = Modifier.testTag("nav_bar_pin_first_shortcut_toggle")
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
                        text = stringResource(
                            if (isHiddenMode) R.string.nav_available_shortcuts_header
                            else R.string.nav_available_tabs_header
                        ),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.sp,
                        color = TextSecondary
                    )
                    if (!canAdd) {
                        Text(
                            text = stringResource(
                                if (isHiddenMode) R.string.nav_max_shortcuts_reached
                                else R.string.nav_max_tabs_reached
                            ),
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
                        .testTag("nav_bar_available_row_${tab.name.lowercase(java.util.Locale.ROOT)}")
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
                            contentDescription = tab.localizedLabel(),
                            tint = TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tab.localizedLabel(),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = tab.localizedDescription(),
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
                            .testTag("nav_bar_add_${tab.name.lowercase(java.util.Locale.ROOT)}")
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
                                contentDescription = stringResource(R.string.nav_cd_add_tab, tab.localizedLabel()),
                                tint = accentColor,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }

        // 5. LIVE BAR SIZE CUSTOMIZATION FLOATING CARD
        // Mounted strictly when open; dismiss scrim is a sibling BEHIND the card so it never
        // blocks sliders or buttons, and no ancestor pointerInput loop steals touch/drag events.
        if (barSizePreview.isOpen) {
            BackHandler(enabled = true) {
                onCancelBarSizeMenu()
            }

            val scrimInteraction = remember { MutableInteractionSource() }
            val cardCatcherInteraction = remember { MutableInteractionSource() }
            val cardShape = RoundedCornerShape(22.dp)
            val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val liveDockClearance = if (settings.navBarMode != NavigationBarMode.HIDDEN) {
                onyxDockClearanceAboveNavBarDp(
                    showLabels = settings.navBarShowLabels,
                    heightPercent = barSizePreview.heightPercent
                ) + navBarInset
            } else {
                navBarInset
            }
            val cardBottomPadding = liveDockClearance + 12.dp

            Box(modifier = Modifier.fillMaxSize()) {
                // Scrim sits strictly BEHIND the Bar Size card
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = if (onyxTheme.isLightTheme) 0.20f else 0.48f))
                        .clickable(
                            interactionSource = scrimInteraction,
                            indication = null,
                            onClick = onCancelBarSizeMenu
                        )
                        .testTag("nav_bar_size_scrim")
                )

                // Floating Bar Size card sits strictly ABOVE the scrim
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = cardBottomPadding
                        )
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .wrapContentHeight()
                        .clip(cardShape)
                        .background(onyxTheme.modalSurfaceColor)
                        .border(1.dp, onyxTheme.glassBorderColor, cardShape)
                        .testTag("nav_bar_size_card")
                ) {
                    // Sibling surface layer behind Column absorbs stray taps on blank card space
                    // without wrapping sliders or Reset/Cancel/OK buttons.
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable(
                                interactionSource = cardCatcherInteraction,
                                indication = null,
                                onClick = {}
                            )
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.nav_bar_size_title),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.nav_bar_size_subtitle),
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        BarSizeSliderRow(
                            label = stringResource(R.string.nav_bar_size_height),
                            valueText = "${barSizePreview.heightPercent}%",
                            value = barSizePreview.heightPercent.toFloat(),
                            valueRange = 75f..130f,
                            accentColor = accentColor,
                            sliderTag = "nav_bar_size_height_slider",
                            onValueChange = { next ->
                                onUpdateBarSizePreview(next.roundToInt().coerceIn(75, 130), null, null)
                            }
                        )

                        BarSizeSliderRow(
                            label = stringResource(R.string.nav_bar_size_max_width),
                            valueText = "${barSizePreview.maxWidthPercent}%",
                            value = barSizePreview.maxWidthPercent.toFloat(),
                            valueRange = 65f..100f,
                            accentColor = accentColor,
                            sliderTag = "nav_bar_size_width_slider",
                            onValueChange = { next ->
                                onUpdateBarSizePreview(null, next.roundToInt().coerceIn(65, 100), null)
                            }
                        )

                        BarSizeSliderRow(
                            label = stringResource(R.string.nav_bar_size_button_spacing),
                            valueText = "${barSizePreview.buttonSpacingDp}dp",
                            value = barSizePreview.buttonSpacingDp.toFloat(),
                            valueRange = 0f..32f,
                            accentColor = accentColor,
                            sliderTag = "nav_bar_size_spacing_slider",
                            onValueChange = { next ->
                                onUpdateBarSizePreview(null, null, next.roundToInt().coerceIn(0, 32))
                            }
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp)
                    ) {
                        BarSizePillButton(
                            label = stringResource(R.string.action_reset),
                            filledAccent = false,
                            accentColor = accentColor,
                            tag = "nav_bar_size_reset_button",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onResetBarSizePreview()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        BarSizePillButton(
                            label = stringResource(R.string.action_cancel),
                            filledAccent = false,
                            accentColor = accentColor,
                            tag = "nav_bar_size_cancel_button",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onCancelBarSizeMenu()
                            },
                            modifier = Modifier.weight(1f)
                        )
                        BarSizePillButton(
                            label = stringResource(R.string.action_ok),
                            filledAccent = true,
                            accentColor = accentColor,
                            tag = "nav_bar_size_ok_button",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onConfirmBarSizeMenu()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun BarSizeSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    sliderTag: String,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = label,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                color = TextPrimary
            )
            Text(
                text = valueText,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                color = accentColor
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = TextSecondary.copy(alpha = 0.25f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(sliderTag)
        )
    }
}

@Composable
private fun BarSizePillButton(
    label: String,
    filledAccent: Boolean,
    accentColor: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val bgColor = if (filledAccent) accentColor else onyxTheme.glassElevatedColor
    val textColor = if (filledAccent) onyxTheme.onAccentColor else TextPrimary

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(bgColor)
            .then(
                if (filledAccent) {
                    Modifier
                } else {
                    Modifier.border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, CircleShape)
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(tag)
    ) {
        OnyxAutoSizeText(
            text = label,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            maxFontSize = 13.sp,
            minFontSize = 9.5.sp,
            color = textColor,
            maxLines = 1,
            softWrap = false
        )
    }
}
