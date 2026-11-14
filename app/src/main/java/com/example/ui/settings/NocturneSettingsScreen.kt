package com.example.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AccentThemeOption
import com.example.model.AppBaseThemeMode
import com.example.model.AudioOutputChannelMode
import com.example.model.CutoutMode
import com.example.model.DefaultOrientationOption
import com.example.model.HudGlassStyle
import com.example.model.ListRowDensity
import com.example.model.NewTagPeriod
import com.example.model.NocturneGlobalSettings
import com.example.model.ResumeMode
import com.example.model.SettingsCategory
import com.example.model.SubtitleBorderStyle
import com.example.model.ThumbnailCornerStyle
import com.example.model.VideoFolder
import com.example.ui.NocturneViewModel
import com.example.ui.player.ControlsAndGesturesDialog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNocturneAccent
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneAmber
import com.example.ui.theme.NocturneBorder
import com.example.ui.theme.NocturneBorderHighlight
import com.example.ui.theme.NocturneCard
import com.example.ui.theme.NocturneCardElevated
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.NocturneCyan
import com.example.ui.theme.NocturneEmerald
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OnyxActivePill
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun NocturneSettingsScreen(
    viewModel: NocturneViewModel,
    onClose: () -> Unit,
    isEmbeddedTab: Boolean = false,
    onOpenNetworkStream: () -> Unit = {},
    onOpenExternalFilePicker: () -> Unit = {},
    onOpenVault: () -> Unit = {}
) {
    val activeCategory by viewModel.activeSettingsCategory.collectAsState()
    val globalSettings by viewModel.globalSettings.collectAsState()
    val displaySettings by viewModel.videoDisplaySettings.collectAsState()
    val gestureConfig by viewModel.gestureConfig.collectAsState()
    val subtitleCustomization by viewModel.subtitleCustomization.collectAsState()
    val allDiscoveredFolders by viewModel.allDiscoveredFolders.collectAsState()
    val swAudioPreferred by viewModel.playerEngine.swAudioPreferred.collectAsState()
    val volumeBoostEnabled by viewModel.playerEngine.isVolumeBoostEnabled.collectAsState()

    var showGesturesModal by remember { mutableStateOf(false) }
    var showFolderScanDialog by remember { mutableStateOf(false) }
    var showExtensionsDialog by remember { mutableStateOf(false) }
    var showClearHistoryConfirm by remember { mutableStateOf(false) }
    var showFactoryResetConfirm by remember { mutableStateOf(false) }

    val onyxTheme = LocalOnyxThemeState.current
    val accentColor = onyxTheme.accentColor

    BackHandler(enabled = activeCategory != SettingsCategory.ROOT || !isEmbeddedTab) {
        if (activeCategory != SettingsCategory.ROOT) {
            viewModel.openSettingsCategory(SettingsCategory.ROOT)
        } else {
            onClose()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(onyxTheme.backgroundCanvasColor)
            .testTag("settings_suite_screen")
    ) {
        // Dedicated Sub-Page Top Bar (`← Category Title`) when inside a sub-category or standalone
        if (!isEmbeddedTab || activeCategory != SettingsCategory.ROOT) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                IconButton(
                    onClick = {
                        if (activeCategory != SettingsCategory.ROOT) {
                            viewModel.openSettingsCategory(SettingsCategory.ROOT)
                        } else {
                            onClose()
                        }
                    },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(onyxTheme.glassSurfaceColor)
                        .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, CircleShape)
                        .testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeCategory.title,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = activeCategory.subtitle,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                }
            }
        }

        when (activeCategory) {
            SettingsCategory.ROOT -> {
                SettingsRootOverview(
                    onSelectCategory = { viewModel.openSettingsCategory(it) }
                )
            }

            SettingsCategory.UI_THEMES -> {
                UiAndThemesSettingsSubScreen(
                    settings = globalSettings,
                    accentColor = accentColor,
                    onUpdate = { viewModel.updateGlobalSettings(it) }
                )
            }

            SettingsCategory.LIST -> {
                ListSettingsSubScreen(
                    settings = globalSettings,
                    discoveredFoldersCount = allDiscoveredFolders.size,
                    accentColor = accentColor,
                    onUpdate = { viewModel.updateGlobalSettings(it) },
                    onOpenFolderWhitelist = { showFolderScanDialog = true },
                    onOpenFileExtensions = { showExtensionsDialog = true }
                )
            }

            SettingsCategory.PLAYER -> {
                PlayerSettingsSubScreen(
                    settings = globalSettings,
                    showBatteryAndClock = displaySettings.showBatteryAndClock,
                    doubleTapBackToExit = gestureConfig.doubleTapBackToExit,
                    accentColor = accentColor,
                    onUpdate = { viewModel.updateGlobalSettings(it) },
                    onToggleBatteryClock = { checked ->
                        viewModel.updateVideoDisplaySettings { it.copy(showBatteryAndClock = checked) }
                    },
                    onToggleDoubleTapBack = { checked ->
                        viewModel.updateGestureConfig { it.copy(doubleTapBackToExit = checked) }
                    },
                    onOpenGesturesHub = { showGesturesModal = true }
                )
            }

            SettingsCategory.DECODER -> {
                DecoderSettingsSubScreen(
                    settings = globalSettings,
                    accentColor = accentColor,
                    onUpdate = { viewModel.updateGlobalSettings(it) }
                )
            }

            SettingsCategory.AUDIO -> {
                AudioSettingsSubScreen(
                    settings = globalSettings,
                    volumeBoostEnabled = volumeBoostEnabled,
                    swAudioPreferred = swAudioPreferred,
                    accentColor = accentColor,
                    onUpdate = { viewModel.updateGlobalSettings(it) },
                    onToggleBoostLimit = { viewModel.playerEngine.toggleVolumeBoostEnabled(it) },
                    onToggleSwAudioDefault = { viewModel.playerEngine.toggleSwAudioPreferred(it) }
                )
            }

            SettingsCategory.SUBTITLE -> {
                SubtitleSettingsSubScreen(
                    settings = globalSettings,
                    subtitleCustomization = subtitleCustomization,
                    accentColor = accentColor,
                    onUpdateGlobal = { viewModel.updateGlobalSettings(it) },
                    onUpdateSub = { viewModel.updateSubtitleCustomization(it) }
                )
            }

            SettingsCategory.GENERAL -> {
                GeneralSettingsSubScreen(
                    settings = globalSettings,
                    accentColor = accentColor,
                    onUpdate = { viewModel.updateGlobalSettings(it) },
                    onOpenNetworkStream = onOpenNetworkStream,
                    onOpenExternalFilePicker = onOpenExternalFilePicker,
                    onRequestClearHistory = { showClearHistoryConfirm = true },
                    onRequestFactoryReset = { showFactoryResetConfirm = true }
                )
            }
        }
    }

    if (showGesturesModal) {
        ControlsAndGesturesDialog(
            config = gestureConfig,
            onUpdateConfig = { viewModel.updateGestureConfig(it) },
            onDismiss = { showGesturesModal = false }
        )
    }

    if (showFolderScanDialog) {
        FolderWhitelistDialog(
            folders = allDiscoveredFolders,
            hiddenBucketIds = globalSettings.hiddenFolderBucketIds,
            onToggleFolder = { viewModel.toggleFolderHidden(it) },
            onDismiss = { showFolderScanDialog = false }
        )
    }

    if (showExtensionsDialog) {
        FileExtensionsDialog(
            enabledExtensions = globalSettings.enabledFileExtensions,
            onToggleExtension = { viewModel.toggleFileExtensionEnabled(it) },
            onDismiss = { showExtensionsDialog = false }
        )
    }

    if (showClearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            containerColor = NocturneCardElevated,
            title = {
                Text(
                    text = "Clear Watch History & Positions?",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = "This resets all saved video playback timestamps, watch counts, and recent watch history.",
                    fontSize = 13.sp,
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearWatchHistory()
                        showClearHistoryConfirm = false
                    }
                ) {
                    Text("Clear All", color = NocturneCoral, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryConfirm = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    if (showFactoryResetConfirm) {
        AlertDialog(
            onDismissRequest = { showFactoryResetConfirm = false },
            containerColor = NocturneCardElevated,
            title = {
                Text(
                    text = "Reset All Settings to Factory Defaults?",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = "All UI & Themes, List, Player, Decoder (HW+ Default), Audio, Subtitle, Equalizer, and Gesture settings will be restored to factory defaults.",
                    fontSize = 13.sp,
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.resetAllSettingsToFactoryDefaults()
                        showFactoryResetConfirm = false
                    }
                ) {
                    Text("Reset Defaults", color = NocturneCoral, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showFactoryResetConfirm = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingsRootOverview(
    onSelectCategory: (SettingsCategory) -> Unit
) {
    // Clean Main Settings Screen: ONLY shows the vertical list of Settings Category Folders
    val categories = listOf(
        Triple(SettingsCategory.UI_THEMES, Icons.Default.Palette, TextPrimary),
        Triple(SettingsCategory.LIST, Icons.Default.ViewList, TextPrimary),
        Triple(SettingsCategory.PLAYER, Icons.Default.PlayCircleOutline, TextPrimary),
        Triple(SettingsCategory.DECODER, Icons.Default.Memory, TextPrimary),
        Triple(SettingsCategory.AUDIO, Icons.AutoMirrored.Filled.VolumeUp, TextPrimary),
        Triple(SettingsCategory.SUBTITLE, Icons.Default.Subtitles, TextPrimary),
        Triple(SettingsCategory.GENERAL, Icons.Default.Build, TextPrimary)
    )

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = "SETTINGS CATEGORIES",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                letterSpacing = 1.4.sp,
                color = TextSecondary,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }

        items(categories) { (category, icon, tint) ->
            SettingsCategoryCard(
                category = category,
                icon = icon,
                tint = tint,
                onClick = { onSelectCategory(category) }
            )
        }
    }
}

@Composable
private fun SettingsCategoryCard(
    category: SettingsCategory,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(onyxTheme.glassSurfaceColor)
            .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(16.dp)
            .testTag("settings_category_${category.name.lowercase()}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(onyxTheme.glassElevatedColor)
                .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(14.dp))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = category.title,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = category.title,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = category.subtitle,
                fontSize = 12.sp,
                color = TextSecondary
            )
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = TextMuted
        )
    }
}

// ============================================================================
// 0. SETTINGS -> UI & THEMES (DEDICATED FIRST CATEGORY)
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UiAndThemesSettingsSubScreen(
    settings: NocturneGlobalSettings,
    accentColor: Color,
    onUpdate: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("ui_themes_sub_screen")
    ) {
        item {
            SettingsSectionCard(title = "APP THEME MODE (AMOLED / DARK / LIGHT)") {
                Text(
                    text = "Active Base Theme: ${settings.baseThemeMode.label} (${settings.baseThemeMode.subtitle})",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(onyxTheme.glassElevatedColor)
                        .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(14.dp))
                        .padding(4.dp)
                ) {
                    AppBaseThemeMode.entries.forEach { mode ->
                        val selected = settings.baseThemeMode == mode
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) OnyxActivePill else Color.Transparent)
                                .border(
                                    width = if (selected) 1.2.dp else 0.dp,
                                    color = if (selected) accentColor else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onUpdate { it.copy(baseThemeMode = mode) } }
                                .padding(vertical = 10.dp, horizontal = 6.dp)
                                .testTag("base_theme_mode_${mode.name.lowercase()}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when (mode) {
                                                AppBaseThemeMode.AMOLED -> Color(0xFF000000)
                                                AppBaseThemeMode.DARK -> Color(0xFF1C2029)
                                                AppBaseThemeMode.LIGHT -> Color(0xFFF4F5F7)
                                            }
                                        )
                                        .border(0.8.dp, TextSecondary.copy(alpha = 0.6f), CircleShape)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = mode.label,
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = if (selected) TextPrimary else TextSecondary
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = mode.subtitle,
                                fontSize = 10.sp,
                                color = TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        item {
            SettingsSectionCard(title = "CURATED ACCENT PALETTE (10 SWATCHES)") {
                Text(
                    text = "Active Accent: ${settings.accentTheme.label}",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AccentThemeOption.entries.forEach { option ->
                        val selected = settings.accentTheme == option
                        val swatchColor = Color(option.hexColor)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (selected) OnyxActivePill else NocturneCardElevated
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 0.8.dp,
                                    color = if (selected) accentColor else NocturneBorder,
                                    shape = CircleShape
                                )
                                .clickable { onUpdate { it.copy(accentTheme = option) } }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("accent_swatch_${option.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(0.6.dp, TextSecondary.copy(alpha = 0.45f), CircleShape)
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = option.label,
                                        tint = OledBlack,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = option.label,
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }

        item {
            SettingsSectionCard(title = "GLASS SURFACE STYLE & BORDER GLOW") {
                Text(
                    text = "Glass Surface Style",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    HudGlassStyle.entries.forEach { style ->
                        val selected = settings.hudGlassStyle == style
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) OnyxActivePill else NocturneCardElevated)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) accentColor else NocturneBorder,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onUpdate { it.copy(hudGlassStyle = style) } }
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                                .testTag("glass_style_${style.name.lowercase()}")
                        ) {
                            Text(
                                text = style.label,
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                color = if (selected) TextPrimary else TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Glass Border Glow Intensity",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = "${(settings.glassBorderGlowIntensity * 100f).roundToInt()}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = accentColor
                    )
                }
                Slider(
                    value = settings.glassBorderGlowIntensity,
                    onValueChange = { glow ->
                        onUpdate { it.copy(glassBorderGlowIntensity = glow.coerceIn(0f, 1f)) }
                    },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = TextPrimary,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = TextSecondary.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.testTag("slider_glass_border_glow")
                )
            }
        }

        item {
            SettingsSectionCard(title = "THUMBNAIL FRAMING & LIST DENSITY") {
                Text(
                    text = "Thumbnail Corner Radius",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ThumbnailCornerStyle.entries.forEach { corner ->
                        val selected = settings.thumbnailCornerStyle == corner
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) OnyxActivePill else NocturneCardElevated)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) accentColor else NocturneBorder,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onUpdate { it.copy(thumbnailCornerStyle = corner) } }
                                .padding(vertical = 10.dp, horizontal = 6.dp)
                                .testTag("thumbnail_corner_${corner.name.lowercase()}")
                        ) {
                            Text(
                                text = corner.label,
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                color = if (selected) TextPrimary else TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "List Row Density",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ListRowDensity.entries.forEach { density ->
                        val selected = settings.listRowDensity == density
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) OnyxActivePill else NocturneCardElevated)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) accentColor else NocturneBorder,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onUpdate { it.copy(listRowDensity = density) } }
                                .padding(vertical = 10.dp, horizontal = 6.dp)
                                .testTag("list_density_${density.name.lowercase()}")
                        ) {
                            Text(
                                text = density.label.substringBefore(" ("),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                color = if (selected) TextPrimary else TextSecondary
                            )
                        }
                    }
                }
            }
        }

        item {
            SettingsSectionCard(title = "ATMOSPHERIC DEPTH & FLOATING CONTROLS") {
                SettingsCheckboxRow(
                    title = "Top Atmospheric Header Glow",
                    subtitle = "Render a subtle #18181F radial/vertical vignette behind the Onyx header on #000000 black",
                    checked = settings.topAtmosphericHeaderGlow,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(topAtmosphericHeaderGlow = checked) }
                    },
                    testTag = "setting_top_atmospheric_glow"
                )
                SettingsCheckboxRow(
                    title = "Show Floating Resume Play Button",
                    subtitle = "Display the circular smoked-glass resume button above the bottom navigation capsule",
                    checked = settings.showFloatingResumeMiniBar,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(showFloatingResumeMiniBar = checked) }
                    },
                    testTag = "setting_show_floating_resume_fab"
                )
            }
        }
    }
}

// ============================================================================
// A. SETTINGS -> LIST
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ListSettingsSubScreen(
    settings: NocturneGlobalSettings,
    discoveredFoldersCount: Int,
    accentColor: Color,
    onUpdate: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit,
    onOpenFolderWhitelist: () -> Unit,
    onOpenFileExtensions: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SettingsSectionCard(title = "THEME & ACCENT SWATCHES") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AccentThemeOption.entries.forEach { option ->
                        val selected = settings.accentTheme == option
                        val color = Color(option.hexColor)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) color.copy(alpha = 0.22f) else NocturneCardElevated)
                                .border(1.dp, if (selected) color else NocturneBorder, CircleShape)
                                .clickable { onUpdate { it.copy(accentTheme = option) } }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(color)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = option.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }

        item {
            SettingsSectionCard(title = "MEDIA LIST & MULTI-SELECT") {
                SettingsCheckboxRow(
                    title = "Last media in each folder",
                    subtitle = "Distinguish last played media in each folder with a highlight badge",
                    checked = settings.highlightLastMediaInFolder,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(highlightLastMediaInFolder = checked) }
                    },
                    testTag = "setting_highlight_last_media"
                )
                SettingsCheckboxRow(
                    title = "Scroll down to last media",
                    subtitle = "Automatically scroll to the last played video when opening a list",
                    checked = settings.scrollToLastMedia,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(scrollToLastMedia = checked) }
                    },
                    testTag = "setting_scroll_to_last_media"
                )
                SettingsCheckboxRow(
                    title = "Select thumbnail",
                    subtitle = "Touch video thumbnail to select item for Multi-Select Batch Mode instead of playing",
                    checked = settings.selectThumbnailToMultiSelect,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(selectThumbnailToMultiSelect = checked) }
                    },
                    testTag = "setting_select_thumbnail"
                )
                SettingsCheckboxRow(
                    title = "Floating button / Resume Mini-Bar",
                    subtitle = "Show floating button & bottom Resume Mini-Bar to play last media directly",
                    checked = settings.showFloatingResumeMiniBar,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(showFloatingResumeMiniBar = checked) }
                    },
                    testTag = "setting_floating_resume_minibar"
                )
            }
        }

        item {
            SettingsSectionCard(title = "PERIOD TAGGED AS 'NEW'") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NewTagPeriod.entries.forEach { period ->
                        val selected = settings.newTagPeriod == period
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) accentColor.copy(alpha = 0.25f) else NocturneCardElevated)
                                .border(1.dp, if (selected) accentColor else NocturneBorder, CircleShape)
                                .clickable { onUpdate { it.copy(newTagPeriod = period) } }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .testTag("setting_new_period_${period.name.lowercase()}")
                        ) {
                            Text(
                                text = period.label,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (selected) accentColor else TextSecondary
                            )
                        }
                    }
                }
            }
        }

        item {
            SettingsSectionCard(title = "SCANNER FOLDERS & EXTENSIONS") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .clickable { onOpenFolderWhitelist() }
                        .padding(14.dp)
                        .testTag("setting_scan_folders_button")
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Scan → Folders",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = "$discoveredFoldersCount folders discovered • ${settings.hiddenFolderBucketIds.size} hidden",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                    Icon(Icons.Default.Folder, contentDescription = null, tint = accentColor)
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .clickable { onOpenFileExtensions() }
                        .padding(14.dp)
                        .testTag("setting_scan_extensions_button")
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Scan → File extensions",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = settings.enabledFileExtensions.sorted().joinToString(", ") { ".$it" },
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = NocturneCyan
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextSecondary)
                }
            }
        }
    }
}

// ============================================================================
// B. SETTINGS -> PLAYER
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerSettingsSubScreen(
    settings: NocturneGlobalSettings,
    showBatteryAndClock: Boolean,
    doubleTapBackToExit: Boolean,
    accentColor: Color,
    onUpdate: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit,
    onToggleBatteryClock: (Boolean) -> Unit,
    onToggleDoubleTapBack: (Boolean) -> Unit,
    onOpenGesturesHub: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SettingsSectionCard(title = "HUD GLASS STYLE & SCREEN") {
                Text(
                    text = "Player HUD Glass Style",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HudGlassStyle.entries.forEach { style ->
                        val selected = settings.hudGlassStyle == style
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) accentColor.copy(alpha = 0.25f) else NocturneCardElevated)
                                .border(1.dp, if (selected) accentColor else NocturneBorder, CircleShape)
                                .clickable { onUpdate { it.copy(hudGlassStyle = style) } }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = style.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) accentColor else TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Default Screen Orientation",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                DefaultOrientationOption.entries.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onUpdate { it.copy(defaultOrientation = option) } }
                            .padding(vertical = 4.dp)
                    ) {
                        RadioButton(
                            selected = settings.defaultOrientation == option,
                            onClick = { onUpdate { it.copy(defaultOrientation = option) } },
                            colors = RadioButtonDefaults.colors(selectedColor = accentColor)
                        )
                        Text(text = option.label, fontSize = 13.sp, color = TextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Full Screen / Cutout Mode",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CutoutMode.entries.forEach { mode ->
                        val selected = settings.cutoutMode == mode
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) accentColor.copy(alpha = 0.25f) else NocturneCardElevated)
                                .border(1.dp, if (selected) accentColor else NocturneBorder, CircleShape)
                                .clickable { onUpdate { it.copy(cutoutMode = mode) } }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = mode.label,
                                fontSize = 12.sp,
                                color = if (selected) accentColor else TextSecondary
                            )
                        }
                    }
                }
            }
        }

        item {
            SettingsSectionCard(title = "HUD ELEMENTS & GESTURES") {
                SettingsCheckboxRow(
                    title = "Show Battery % and Clock in HUD",
                    subtitle = "Display live battery level and system clock in the top player bar",
                    checked = showBatteryAndClock,
                    accentColor = accentColor,
                    onCheckedChange = onToggleBatteryClock,
                    testTag = "setting_show_battery_clock"
                )
                SettingsCheckboxRow(
                    title = "Show Screen Lock Button",
                    subtitle = "Display padlock icon on bottom-left of player HUD",
                    checked = settings.showScreenLockButton,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(showScreenLockButton = checked) }
                    },
                    testTag = "setting_show_lock_button"
                )
                SettingsCheckboxRow(
                    title = "Remember Brightness Across Sessions",
                    subtitle = "Persist custom player brightness level across app launches",
                    checked = settings.rememberBrightnessAcrossSessions,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(rememberBrightnessAcrossSessions = checked) }
                    },
                    testTag = "setting_remember_brightness"
                )
                SettingsCheckboxRow(
                    title = "Seek Previews / Fast Keyframe Scrubbing",
                    subtitle = "Toggle SeekParameters.CLOSEST_SYNC (fast) vs EXACT frame scrubbing",
                    checked = settings.fastKeyframeScrubbing,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(fastKeyframeScrubbing = checked) }
                    },
                    testTag = "setting_fast_keyframe_scrubbing"
                )
                SettingsCheckboxRow(
                    title = "Double-tap the back button",
                    subtitle = "Close the player screen by double-tapping the back button",
                    checked = doubleTapBackToExit,
                    accentColor = accentColor,
                    onCheckedChange = onToggleDoubleTapBack,
                    testTag = "setting_double_tap_back"
                )
                SettingsCheckboxRow(
                    title = "Quick zoom",
                    subtitle = "Temporarily zoom and pan into the video while touching & holding",
                    checked = settings.quickZoomEnabled,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(quickZoomEnabled = checked) }
                    },
                    testTag = "setting_quick_zoom"
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .border(1.dp, accentColor.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        .clickable { onOpenGesturesHub() }
                        .padding(14.dp)
                        .testTag("setting_open_gestures_hub_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.TouchApp, contentDescription = null, tint = NocturneAmber)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Controls & Gestures Customization Hub",
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = "Swipe zones, sensitivity, double-tap & long-press speed",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = accentColor)
                }
            }
        }

        item {
            SettingsSectionCard(title = "PLAYBACK -> RESUME MODE") {
                ResumeMode.entries.forEach { mode ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onUpdate { it.copy(resumeMode = mode) } }
                            .padding(vertical = 6.dp)
                            .testTag("setting_resume_mode_${mode.name.lowercase()}")
                    ) {
                        RadioButton(
                            selected = settings.resumeMode == mode,
                            onClick = { onUpdate { it.copy(resumeMode = mode) } },
                            colors = RadioButtonDefaults.colors(selectedColor = accentColor)
                        )
                        Column {
                            Text(
                                text = mode.label,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = mode.description,
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// C. SETTINGS -> DECODER
// ============================================================================
@Composable
private fun DecoderSettingsSubScreen(
    settings: NocturneGlobalSettings,
    accentColor: Color,
    onUpdate: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SettingsSectionCard(title = "HW+ & FALLBACK DECODER PIPELINE") {
                SettingsCheckboxRow(
                    title = "HW+ decoder (local)",
                    subtitle = "Use HW+ hybrid hardware-accelerated decoder by default for local files",
                    checked = settings.hwPlusLocalDefault,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(hwPlusLocalDefault = checked) }
                    },
                    testTag = "setting_hw_plus_local"
                )
                SettingsCheckboxRow(
                    title = "HW+ decoder (network)",
                    subtitle = "Use HW+ decoder by default for HTTP / HLS / DASH network streams",
                    checked = settings.hwPlusNetworkDefault,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(hwPlusNetworkDefault = checked) }
                    },
                    testTag = "setting_hw_plus_network"
                )
                SettingsCheckboxRow(
                    title = "Try HW decoder",
                    subtitle = "Automatically fall back to standard HW decoder if HW+ fails",
                    checked = settings.tryHwIfHwPlusFails,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(tryHwIfHwPlusFails = checked) }
                    },
                    testTag = "setting_try_hw_fallback"
                )
                SettingsCheckboxRow(
                    title = "Try HW+ decoder",
                    subtitle = "Automatically upgrade to HW+ decoder if standard HW fails",
                    checked = settings.tryHwPlusIfHwFails,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(tryHwPlusIfHwFails = checked) }
                    },
                    testTag = "setting_try_hw_plus_fallback"
                )
                SettingsCheckboxRow(
                    title = "HW+ audio on SW video",
                    subtitle = "Keep hardware audio pipeline active when video is in SW mode",
                    checked = settings.hwPlusAudioOnSwVideo,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(hwPlusAudioOnSwVideo = checked) }
                    },
                    testTag = "setting_hw_audio_on_sw_video"
                )
                SettingsCheckboxRow(
                    title = "Correct aspect ratio",
                    subtitle = "Respect container DAR/SAR aspect ratio metadata even if bitstream differs",
                    checked = settings.correctAspectRatio,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(correctAspectRatio = checked) }
                    },
                    testTag = "setting_correct_aspect_ratio"
                )
            }
        }

        item {
            SettingsSectionCard(title = "CALIBRATE PLAYBACK POSITION") {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Global A/V Timestamp Calibration",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = String.format(Locale.US, "%+.2fs", settings.calibratePlaybackPositionSec),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = NocturneCyan
                    )
                }
                Slider(
                    value = settings.calibratePlaybackPositionSec,
                    onValueChange = { sec ->
                        val rounded = (sec * 20f).roundToInt() / 20f
                        onUpdate { it.copy(calibratePlaybackPositionSec = rounded) }
                    },
                    valueRange = -0.50f..0.50f,
                    colors = SliderDefaults.colors(
                        thumbColor = NocturneCyan,
                        activeTrackColor = accentColor
                    )
                )
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("-0.50s", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = TextMuted)
                    Text(
                        text = "Reset 0.00s",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = accentColor,
                        modifier = Modifier.clickable {
                            onUpdate { it.copy(calibratePlaybackPositionSec = 0f) }
                        }
                    )
                    Text("+0.50s", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = TextMuted)
                }
            }
        }
    }
}

// ============================================================================
// D. SETTINGS -> AUDIO
// ============================================================================
@Composable
private fun AudioSettingsSubScreen(
    settings: NocturneGlobalSettings,
    volumeBoostEnabled: Boolean,
    swAudioPreferred: Boolean,
    accentColor: Color,
    onUpdate: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit,
    onToggleBoostLimit: (Boolean) -> Unit,
    onToggleSwAudioDefault: (Boolean) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SettingsSectionCard(title = "VOLUME BOOST & DECODING") {
                SettingsCheckboxRow(
                    title = "Default Volume Boost Limit (200% Overdrive)",
                    subtitle = if (volumeBoostEnabled) "200% Loudness Enhancer Overdrive enabled" else "Capped at 100% standard system volume",
                    checked = volumeBoostEnabled,
                    accentColor = NocturneAmber,
                    onCheckedChange = onToggleBoostLimit,
                    testTag = "setting_volume_boost_limit"
                )
                SettingsCheckboxRow(
                    title = "Use SW Audio Decoder by Default",
                    subtitle = "Prioritize software audio decoding for EAC3 / AC3 / multi-channel tracks",
                    checked = swAudioPreferred,
                    accentColor = accentColor,
                    onCheckedChange = onToggleSwAudioDefault,
                    testTag = "setting_sw_audio_default"
                )
            }
        }

        item {
            SettingsSectionCard(title = "AUDIO OUTPUT CHANNELS") {
                AudioOutputChannelMode.entries.forEach { mode ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onUpdate { it.copy(audioOutputChannelMode = mode) } }
                            .padding(vertical = 4.dp)
                    ) {
                        RadioButton(
                            selected = settings.audioOutputChannelMode == mode,
                            onClick = { onUpdate { it.copy(audioOutputChannelMode = mode) } },
                            colors = RadioButtonDefaults.colors(selectedColor = accentColor)
                        )
                        Text(text = mode.label, fontSize = 14.sp, color = TextPrimary)
                    }
                }
            }
        }

        item {
            SettingsSectionCard(title = "FOCUS & HEADPHONE BEHAVIOR") {
                SettingsCheckboxRow(
                    title = "Pause on Audio Focus Loss",
                    subtitle = "Automatically pause playback when another app or call requests audio focus",
                    checked = settings.pauseOnAudioFocusLoss,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(pauseOnAudioFocusLoss = checked) }
                    },
                    testTag = "setting_pause_audio_focus"
                )
                SettingsCheckboxRow(
                    title = "Auto-Pause When Headphones Disconnected",
                    subtitle = "Immediately pause playback if wired or Bluetooth headphones disconnect",
                    checked = settings.autoPauseOnHeadphoneDisconnect,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdate { it.copy(autoPauseOnHeadphoneDisconnect = checked) }
                    },
                    testTag = "setting_pause_headphone_disconnect"
                )
            }
        }
    }
}

// ============================================================================
// E. SETTINGS -> SUBTITLE
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubtitleSettingsSubScreen(
    settings: NocturneGlobalSettings,
    subtitleCustomization: com.example.model.SubtitleCustomization,
    accentColor: Color,
    onUpdateGlobal: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit,
    onUpdateSub: ((com.example.model.SubtitleCustomization) -> com.example.model.SubtitleCustomization) -> Unit
) {
    val swatches = listOf(
        0xFFFFFFFFL to "Pure White",
        0xFFFFD60AL to "Cinema Yellow",
        0xFF00E5FFL to "Cyan",
        0xFF00E676L to "Soft Green"
    )

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SettingsSectionCard(title = "DEFAULT SUBTITLE TYPOGRAPHY") {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Default Subtitle Font Size", fontSize = 14.sp, color = TextPrimary)
                    Text(
                        "${subtitleCustomization.fontSizeSp.roundToInt()} sp",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 13.sp,
                        color = NocturneCyan
                    )
                }
                Slider(
                    value = subtitleCustomization.fontSizeSp,
                    onValueChange = { sz -> onUpdateSub { it.copy(fontSizeSp = sz) } },
                    valueRange = 14f..42f,
                    colors = SliderDefaults.colors(thumbColor = NocturneCyan, activeTrackColor = accentColor)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text("Default Text Color Swatch", fontSize = 12.sp, color = TextSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    swatches.forEach { (hex, name) ->
                        val selected = subtitleCustomization.textColorHex == hex
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) accentColor.copy(alpha = 0.22f) else NocturneCardElevated)
                                .border(1.dp, if (selected) Color(hex) else NocturneBorder, CircleShape)
                                .clickable { onUpdateSub { it.copy(textColorHex = hex) } }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(name, fontSize = 12.sp, color = TextPrimary)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Background Box Opacity", fontSize = 14.sp, color = TextPrimary)
                    Text(
                        "${(subtitleCustomization.backgroundOpacity * 100).roundToInt()}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 13.sp,
                        color = NocturneCyan
                    )
                }
                Slider(
                    value = subtitleCustomization.backgroundOpacity,
                    onValueChange = { op -> onUpdateSub { it.copy(backgroundOpacity = op) } },
                    valueRange = 0f..0.90f,
                    colors = SliderDefaults.colors(thumbColor = NocturneCyan, activeTrackColor = accentColor)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Bottom Margin Elevation", fontSize = 14.sp, color = TextPrimary)
                    Text(
                        "${subtitleCustomization.bottomMarginDp.roundToInt()} dp",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 13.sp,
                        color = NocturneCyan
                    )
                }
                Slider(
                    value = subtitleCustomization.bottomMarginDp,
                    onValueChange = { dpVal -> onUpdateSub { it.copy(bottomMarginDp = dpVal) } },
                    valueRange = 8f..120f,
                    colors = SliderDefaults.colors(thumbColor = NocturneCyan, activeTrackColor = accentColor)
                )

                Spacer(modifier = Modifier.height(8.dp))

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SubtitleBorderStyle.entries.forEach { style ->
                        val selected = subtitleCustomization.borderStyle == style
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) accentColor.copy(alpha = 0.25f) else NocturneCardElevated)
                                .border(1.dp, if (selected) accentColor else NocturneBorder, CircleShape)
                                .clickable { onUpdateSub { it.copy(borderStyle = style) } }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(style.label, fontSize = 12.sp, color = TextPrimary)
                        }
                    }
                }
            }
        }

        item {
            SettingsSectionCard(title = "EXTERNAL SUBTITLE AUTOMATION") {
                SettingsCheckboxRow(
                    title = "Auto-Load matching .srt file in same folder",
                    subtitle = "Automatically detect and attach matching subtitle files on video launch",
                    checked = settings.autoLoadMatchingSrt,
                    accentColor = accentColor,
                    onCheckedChange = { checked ->
                        onUpdateGlobal { it.copy(autoLoadMatchingSrt = checked) }
                    },
                    testTag = "setting_autoload_matching_srt"
                )
            }
        }
    }
}

// ============================================================================
// F. SETTINGS -> GENERAL & DEVELOPMENT
// ============================================================================
@Composable
private fun GeneralSettingsSubScreen(
    settings: NocturneGlobalSettings,
    accentColor: Color,
    onUpdate: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit,
    onOpenNetworkStream: () -> Unit = {},
    onOpenExternalFilePicker: () -> Unit = {},
    onRequestClearHistory: () -> Unit,
    onRequestFactoryReset: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SettingsSectionCard(title = "TOOLS & EXTERNAL SOURCES") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .border(0.8.dp, NocturneBorder, RoundedCornerShape(14.dp))
                        .clickable { onOpenNetworkStream() }
                        .padding(14.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Network Stream (HTTP / HLS / DASH / RTSP)",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = "Open direct video URLs and manage recent network streams",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextSecondary)
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .border(0.8.dp, NocturneBorder, RoundedCornerShape(14.dp))
                        .clickable { onOpenExternalFilePicker() }
                        .padding(14.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "External File Picker (SAF / USB OTG)",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = "Open unindexed local video files from any device folder",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextSecondary)
                }
            }
        }

        item {
            SettingsSectionCard(title = "DEVELOPER TELEMETRY HUD") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .border(
                            0.8.dp,
                            if (settings.liveDecoderDebugOverlay) TextPrimary else NocturneBorder,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable {
                            onUpdate { it.copy(liveDecoderDebugOverlay = !it.liveDecoderDebugOverlay) }
                        }
                        .padding(14.dp)
                        .testTag("setting_live_decoder_debug_overlay")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = if (settings.liveDecoderDebugOverlay) TextPrimary else TextSecondary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Live Decoder & Frame Rate Debug Overlay",
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = "Render live FPS, dropped frames, MediaCodec chip (c2.qti.avc.decoder), bitrate & RAM buffer in top-left of player",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                    }
                    Switch(
                        checked = settings.liveDecoderDebugOverlay,
                        onCheckedChange = { checked ->
                            onUpdate { it.copy(liveDecoderDebugOverlay = checked) }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OledBlack,
                            checkedTrackColor = TextPrimary
                        )
                    )
                }
            }
        }

        item {
            SettingsSectionCard(title = "DATA & FACTORY RESET") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .border(1.dp, NocturneCoral.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .clickable { onRequestClearHistory() }
                        .padding(14.dp)
                        .testTag("setting_clear_watch_history_button")
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, tint = NocturneCoral)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Clear Watch History & Playback Positions",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = NocturneCoral
                        )
                        Text(
                            text = "Wipe saved resume positions and watch statistics",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NocturneCardElevated)
                        .border(1.dp, NocturneAmber.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .clickable { onRequestFactoryReset() }
                        .padding(14.dp)
                        .testTag("setting_factory_reset_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, tint = NocturneAmber)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Reset All Settings to Factory Defaults",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = NocturneAmber
                        )
                        Text(
                            text = "Restore all List, Player, Decoder (HW+), Audio & Subtitle settings",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(onyxTheme.glassSurfaceColor)
            .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Text(
            text = title,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = onyxTheme.accentColor
        )
        Spacer(modifier = Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun SettingsCheckboxRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = TextSecondary
            )
        }
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = accentColor,
                uncheckedColor = TextSecondary,
                checkmarkColor = LocalOnyxThemeState.current.onAccentColor
            )
        )
    }
}

@Composable
private fun FolderWhitelistDialog(
    folders: List<VideoFolder>,
    hiddenBucketIds: Set<String>,
    onToggleFolder: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NocturneCardElevated,
        title = {
            Text(
                text = "Scan → Folders Whitelist",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Uncheck any folder to hide it from the public library scan:",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
                folders.forEach { folder ->
                    val isVisible = folder.bucketId !in hiddenBucketIds
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(NocturneCard)
                            .clickable { onToggleFolder(folder.bucketId) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Checkbox(
                            checked = isVisible,
                            onCheckedChange = { onToggleFolder(folder.bucketId) },
                            colors = CheckboxDefaults.colors(checkedColor = NocturneCyan, checkmarkColor = OledBlack)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = folder.name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = "${folder.videoCount} videos • ${folder.path}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = NocturneCyan, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun FileExtensionsDialog(
    enabledExtensions: Set<String>,
    onToggleExtension: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val allExts = NocturneGlobalSettings.DEFAULT_VIDEO_EXTENSIONS.sorted()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NocturneCardElevated,
        title = {
            Text(
                text = "Scan → File Extensions",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Select video file extensions recognized by the MediaStore & SAF scanner:",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
                allExts.forEach { ext ->
                    val checked = ext in enabledExtensions
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(NocturneCard)
                            .clickable { onToggleExtension(ext) }
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = ".${ext.uppercase(Locale.US)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = TextPrimary
                        )
                        Switch(
                            checked = checked,
                            onCheckedChange = { onToggleExtension(ext) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = OledBlack,
                                checkedTrackColor = NocturneCyan
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = NocturneCyan, fontWeight = FontWeight.Bold)
            }
        }
    )
}
