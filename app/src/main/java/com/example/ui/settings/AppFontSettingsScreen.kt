package com.example.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CustomFontImportResult
import com.example.data.OnyxCustomFontManager
import com.example.model.AppFontPreset
import com.example.model.NocturneGlobalSettings
import com.example.ui.components.OnyxAutoHideScrollStateSync
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.RawJetBrainsMonoFontFamily
import com.example.ui.theme.RawOnyxDuneFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.contrastContentColor
import com.example.ui.theme.resolveBuiltInFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun AppFontSettingsSubScreen(
    settings: NocturneGlobalSettings,
    accentColor: Color,
    isSyncEnabled: Boolean = true,
    onUpdate: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit
) {
    val context = LocalContext.current
    val onyxTheme = LocalOnyxThemeState.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var isImporting by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf<String?>(null) }
    var showLicensesDialog by remember { mutableStateOf(false) }

    val customFontFamily = remember(settings.customFontFileName) {
        if (settings.customFontFileName.isNotBlank()) {
            OnyxCustomFontManager.loadCachedCustomFont(context, settings.customFontFileName)
        } else {
            null
        }
    }
    val hasValidCustomFont = customFontFamily != null && settings.customFontFileName.isNotBlank()

    val activePreviewFamily = remember(settings.appFontPreset, customFontFamily) {
        when (settings.appFontPreset) {
            AppFontPreset.CUSTOM -> customFontFamily ?: FontFamily.Default
            else -> resolveBuiltInFontFamily(settings.appFontPreset)
        }
    }
    val activePreviewMonoFamily = remember(settings.appFontPreset, customFontFamily) {
        when (settings.appFontPreset) {
            AppFontPreset.ONYX_DUNE -> RawOnyxDuneFontFamily
            AppFontPreset.JETBRAINS_MONO -> RawJetBrainsMonoFontFamily
            AppFontPreset.CUSTOM -> customFontFamily ?: RawJetBrainsMonoFontFamily
            AppFontPreset.SYSTEM_DEFAULT -> RawJetBrainsMonoFontFamily
            else -> resolveBuiltInFontFamily(settings.appFontPreset)
        }
    }
    val isActiveOnyxDune = settings.appFontPreset == AppFontPreset.ONYX_DUNE

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isImporting = true
        importError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                OnyxCustomFontManager.importFontFromUri(
                    context = context,
                    uri = uri,
                    previousFileName = settings.customFontFileName
                )
            }
            isImporting = false
            when (result) {
                is CustomFontImportResult.Success -> {
                    importError = null
                    onUpdate {
                        it.copy(
                            appFontPreset = AppFontPreset.CUSTOM,
                            customFontFileName = result.storedFileName,
                            customFontDisplayName = result.displayName
                        )
                    }
                    Toast.makeText(
                        context,
                        "Applied custom font: ${result.displayName}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                is CustomFontImportResult.Failure -> {
                    importError = result.message
                    Toast.makeText(
                        context,
                        result.message,
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    val launchFontPicker: () -> Unit = {
        runCatching {
            fontPickerLauncher.launch(
                arrayOf(
                    "font/ttf",
                    "font/otf",
                    "application/x-font-ttf",
                    "application/x-font-opentype",
                    "application/octet-stream",
                    "*/*"
                )
            )
        }.onFailure {
            val msg = "No file picker available on this device."
            importError = msg
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    OnyxAutoHideScrollStateSync(listState = listState, enabled = isSyncEnabled)

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = settingsBottomContentPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("app_font_settings_list")
    ) {
        // 1. LIVE PREVIEW CARD
        item(key = "font_live_preview") {
            val cardShape = RoundedCornerShape(20.dp)
            val includeFontPad = if (isActiveOnyxDune) {
                PlatformTextStyle(includeFontPadding = true)
            } else {
                null
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(onyxTheme.glassSurfaceColor)
                    .border(
                        width = if (onyxTheme.isLightTheme || onyxTheme.appThemePalette.isWireframe) 1.dp else onyxTheme.glassBorderWidth,
                        color = onyxTheme.glassBorderColor.copy(alpha = 0.72f),
                        shape = cardShape
                    )
                    .padding(horizontal = 18.dp, vertical = 18.dp)
                    .testTag("app_font_live_preview_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "LIVE PREVIEW",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.1.sp,
                        color = accentColor
                    )
                    Text(
                        text = if (settings.appFontPreset == AppFontPreset.CUSTOM && hasValidCustomFont) {
                            settings.customFontDisplayName.ifBlank { AppFontPreset.CUSTOM.label }
                        } else {
                            settings.appFontPreset.label
                        },
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = onyxTheme.secondaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "ONYX  |  Onyx",
                    fontFamily = activePreviewFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    lineHeight = 32.sp,
                    color = onyxTheme.primaryTextColor,
                    style = TextStyle(platformStyle = includeFontPad)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Background Clips • 58 videos • 2.33 GB",
                    fontFamily = activePreviewFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = onyxTheme.primaryTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(platformStyle = includeFontPad)
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Balanced spacing, crisp arches, effortless readability at 12sp.",
                    fontFamily = activePreviewFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = onyxTheme.secondaryTextColor,
                    style = TextStyle(platformStyle = includeFontPad)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.12f else 0.16f))
                        .border(
                            width = 0.7.dp,
                            color = accentColor.copy(alpha = 0.30f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "01:42:18 / 02:15:09",
                        fontFamily = activePreviewMonoFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = accentColor,
                        style = TextStyle(platformStyle = includeFontPad)
                    )
                }
            }
        }

        // 2. SECTION HEADER — BUILT-IN FONTS
        item(key = "header_builtin_fonts") {
            Text(
                text = "BUILT-IN TYPEFACES (7)",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.0.sp,
                color = onyxTheme.secondaryTextColor,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
            )
        }

        // 3. 7 BUILT-IN SELECTABLE FONT ROWS
        items(
            items = AppFontPreset.BUILT_IN_PRESETS,
            key = { it.name }
        ) { preset ->
            val isSelected = settings.appFontPreset == preset ||
                (settings.appFontPreset == AppFontPreset.CUSTOM && !hasValidCustomFont && preset == AppFontPreset.SYSTEM_DEFAULT)
            val previewFamily = remember(preset) { resolveBuiltInFontFamily(preset) }
            val isOnyxDune = preset == AppFontPreset.ONYX_DUNE
            val rowShape = RoundedCornerShape(16.dp)
            val borderColor = if (isSelected) {
                accentColor
            } else {
                onyxTheme.glassBorderColor.copy(alpha = if (onyxTheme.isLightTheme) 0.6f else 0.35f)
            }
            val bgColor = if (isSelected) {
                accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.12f else 0.15f)
            } else {
                onyxTheme.glassSurfaceColor
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .clip(rowShape)
                    .background(bgColor)
                    .border(
                        width = if (isSelected) 1.3.dp else 0.75.dp,
                        color = borderColor,
                        shape = rowShape
                    )
                    .clickable {
                        importError = null
                        onUpdate { it.copy(appFontPreset = preset) }
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("app_font_preset_${preset.name.lowercase()}")
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = preset.label,
                        fontFamily = previewFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        color = onyxTheme.primaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(platformStyle = if (isOnyxDune) PlatformTextStyle(includeFontPadding = true) else null)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${preset.subtitle}  •  Aa 01:42",
                        fontFamily = previewFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = onyxTheme.secondaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(platformStyle = if (isOnyxDune) PlatformTextStyle(includeFontPadding = true) else null)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                if (isSelected) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = contrastContentColor(accentColor),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .border(
                                width = 1.dp,
                                color = onyxTheme.glassBorderColor,
                                shape = CircleShape
                            )
                    )
                }
            }
        }

        // 4. CUSTOM .TTF / .OTF FONT CARD
        item(key = "header_custom_font") {
            Text(
                text = "CUSTOM FONT (.TTF / .OTF)",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.0.sp,
                color = onyxTheme.secondaryTextColor,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp)
            )
        }

        item(key = "custom_font_card") {
            val isCustomActive = settings.appFontPreset == AppFontPreset.CUSTOM && hasValidCustomFont
            val cardShape = RoundedCornerShape(18.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(
                        if (isCustomActive) {
                            accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.12f else 0.15f)
                        } else {
                            onyxTheme.glassSurfaceColor
                        }
                    )
                    .border(
                        width = if (isCustomActive) 1.3.dp else 0.8.dp,
                        color = if (isCustomActive) accentColor else onyxTheme.glassBorderColor.copy(alpha = 0.6f),
                        shape = cardShape
                    )
                    .padding(14.dp)
                    .testTag("app_font_custom_card")
            ) {
                if (hasValidCustomFont) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                importError = null
                                onUpdate { it.copy(appFontPreset = AppFontPreset.CUSTOM) }
                            }
                            .padding(vertical = 4.dp, horizontal = 2.dp)
                            .testTag("app_font_custom_select_row")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.14f else 0.20f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FontDownload,
                                contentDescription = "Imported custom font",
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = settings.customFontDisplayName.ifBlank { "Custom Font" },
                                fontFamily = customFontFamily ?: FontFamily.Default,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = onyxTheme.primaryTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isCustomActive) "Active • Imported offline" else "Tap to activate • Imported offline",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                color = onyxTheme.secondaryTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isCustomActive) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(accentColor)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Active custom font",
                                    tint = contrastContentColor(accentColor),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = onyxTheme.hairlineDividerColor, thickness = 0.8.dp)
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(onyxTheme.glassElevatedColor)
                                .border(0.75.dp, onyxTheme.glassBorderColor, RoundedCornerShape(12.dp))
                                .clickable(enabled = !isImporting, onClick = launchFontPicker)
                                .padding(horizontal = 12.dp)
                                .testTag("app_font_custom_replace_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "Replace custom font",
                                tint = onyxTheme.primaryTextColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Replace",
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = onyxTheme.primaryTextColor
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFE5484D).copy(alpha = if (onyxTheme.isLightTheme) 0.12f else 0.16f))
                                .border(
                                    0.75.dp,
                                    Color(0xFFE5484D).copy(alpha = 0.35f),
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable(enabled = !isImporting) {
                                    OnyxCustomFontManager.deleteCustomFontFile(
                                        context,
                                        settings.customFontFileName
                                    )
                                    importError = null
                                    onUpdate {
                                        it.copy(
                                            appFontPreset = if (it.appFontPreset == AppFontPreset.CUSTOM) {
                                                AppFontPreset.SYSTEM_DEFAULT
                                            } else {
                                                it.appFontPreset
                                            },
                                            customFontFileName = "",
                                            customFontDisplayName = ""
                                        )
                                    }
                                    Toast.makeText(
                                        context,
                                        "Custom font removed.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                .padding(horizontal = 12.dp)
                                .testTag("app_font_custom_remove_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove custom font",
                                tint = Color(0xFFE5484D),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Remove",
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = Color(0xFFE5484D)
                            )
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.13f else 0.18f))
                            .border(
                                width = 0.9.dp,
                                color = accentColor.copy(alpha = 0.40f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable(enabled = !isImporting, onClick = launchFontPicker)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("app_font_import_button")
                    ) {
                        if (isImporting) {
                            CircularProgressIndicator(
                                color = accentColor,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Validating font…",
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = accentColor
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.FileUpload,
                                contentDescription = "Import TTF or OTF font",
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Import .ttf / .otf Font",
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = accentColor
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Copied securely to private app storage for 100% offline use. Video subtitle rendering is unaffected.",
                        fontFamily = InterFontFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = onyxTheme.secondaryTextColor,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                if (!importError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFE5484D).copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("app_font_import_error_banner")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Import error",
                            tint = Color(0xFFE5484D),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = importError.orEmpty(),
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            color = Color(0xFFE5484D)
                        )
                    }
                }
            }
        }

        // 5. FOOTER — FONT LICENSES (SIL OFL 1.1)
        item(key = "font_licenses_footer") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(onyxTheme.glassSurfaceColor)
                    .border(
                        width = 0.7.dp,
                        color = onyxTheme.glassBorderColor.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable { showLicensesDialog = true }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("app_font_view_licenses_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = "Font licenses",
                    tint = onyxTheme.secondaryTextColor,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "View Font Licenses (SIL OFL 1.1)",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = onyxTheme.secondaryTextColor
                )
            }
        }
    }

    if (showLicensesDialog) {
        FontLicensesModalDialog(onDismiss = { showLicensesDialog = false })
    }
}

@Composable
private fun FontLicensesModalDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val onyxTheme = LocalOnyxThemeState.current
    var licenseText by remember { mutableStateOf("Loading font license notices…") }

    LaunchedEffect(Unit) {
        licenseText = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("licenses/font_licenses.txt")
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
            }.getOrElse {
                "Bundled fonts (Onyx Dune, Inter, Plus Jakarta Sans, Space Grotesk, Sora, JetBrains Mono) are licensed under the SIL Open Font License, Version 1.1 (https://scripts.sil.org/OFL)."
            }
        }
    }

    OnyxSettingsModalDialog(
        title = "Font Licenses",
        subtitle = "SIL Open Font License Version 1.1",
        icon = Icons.Rounded.Description,
        onDismiss = onDismiss,
        dialogTestTag = "app_font_licenses_dialog",
        closeButtonTestTag = "app_font_licenses_close_button",
        doneButtonText = "Close",
        doneButtonTestTag = "app_font_licenses_done_button",
        maxWidth = 540.dp,
        maxHeightCap = 680.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(onyxTheme.glassSurfaceColor)
                .border(0.7.dp, onyxTheme.glassBorderColor.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                .verticalScroll(rememberScrollState())
                .padding(14.dp)
        ) {
            Text(
                text = licenseText,
                fontFamily = RawJetBrainsMonoFontFamily,
                fontSize = 10.5.sp,
                lineHeight = 15.sp,
                color = onyxTheme.primaryTextColor
            )
        }
    }
}
