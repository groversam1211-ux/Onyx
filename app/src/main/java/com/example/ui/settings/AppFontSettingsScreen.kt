package com.example.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.locale.OnyxLocaleManager
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.example.ui.theme.RawRobotoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.resolveBuiltInFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun AppFontSettingsSubScreen(
    settings: NocturneGlobalSettings,
    accentColor: Color,
    isSyncEnabled: Boolean = true,
    onUpdate: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit,
    onDeleteCustomFont: (String) -> Unit
) {
    val context = LocalContext.current
    val localizedContext = remember(context) {
        OnyxLocaleManager.getLocalizedContext(context)
    }
    val onyxTheme = LocalOnyxThemeState.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var isImporting by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf<String?>(null) }
    var showLicensesDialog by remember { mutableStateOf(false) }

    val savedFonts by OnyxCustomFontManager.savedFonts.collectAsState()

    LaunchedEffect(settings.customFontFileName) {
        withContext(Dispatchers.IO) {
            OnyxCustomFontManager.ensureLibraryLoaded(
                context = context,
                legacyFileName = settings.customFontFileName,
                legacyDisplayName = settings.customFontDisplayName
            )
        }
    }

    val customFontFamily = remember(settings.customFontFileName) {
        if (settings.customFontFileName.isNotBlank()) {
            OnyxCustomFontManager.loadCachedCustomFont(context, settings.customFontFileName)
        } else {
            null
        }
    }
    val hasValidCustomFont = settings.appFontPreset == AppFontPreset.CUSTOM &&
        customFontFamily != null &&
        savedFonts.any { it.fileName == settings.customFontFileName }

    val activePreviewFamily = remember(settings.appFontPreset, customFontFamily) {
        when (settings.appFontPreset) {
            AppFontPreset.CUSTOM -> customFontFamily ?: RawRobotoFontFamily
            else -> resolveBuiltInFontFamily(settings.appFontPreset)
        }
    }
    val activePreviewMonoFamily = remember(settings.appFontPreset, customFontFamily) {
        when (settings.appFontPreset) {
            AppFontPreset.ONYX_DUNE -> RawOnyxDuneFontFamily
            AppFontPreset.JETBRAINS_MONO -> RawJetBrainsMonoFontFamily
            AppFontPreset.CUSTOM -> customFontFamily ?: RawRobotoFontFamily
            AppFontPreset.DEVICE_FONT -> FontFamily.Default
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
                OnyxCustomFontManager.importFontFromUri(context = context, uri = uri)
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
                        localizedContext,
                        localizedContext.getString(R.string.font_saved_applied_toast, result.displayName),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                is CustomFontImportResult.Failure -> {
                    importError = result.message
                    Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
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
            val msg = localizedContext.getString(R.string.font_no_file_picker_toast)
            importError = msg
            Toast.makeText(localizedContext, msg, Toast.LENGTH_SHORT).show()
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
            val activeFontLabel = if (hasValidCustomFont) {
                settings.customFontDisplayName.ifBlank { AppFontPreset.CUSTOM.localizedLabel() }
            } else {
                if (settings.appFontPreset == AppFontPreset.CUSTOM) {
                    AppFontPreset.DEFAULT.localizedLabel()
                } else {
                    settings.appFontPreset.localizedLabel()
                }
            }
            val previewTextStyle = TextStyle(platformStyle = includeFontPad)
            val thumbnailShape = RoundedCornerShape(10.dp)
            val progressTrackColor = onyxTheme.primaryTextColor.copy(
                alpha = if (onyxTheme.isLightTheme) 0.12f else 0.16f
            )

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
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("app_font_live_preview_card")
            ) {
                // Header row: muted label + active font pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.label_preview),
                        fontFamily = activePreviewFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = onyxTheme.secondaryTextColor,
                        style = previewTextStyle,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(999.dp))
                            .background(accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.11f else 0.16f))
                            .border(
                                width = 0.7.dp,
                                color = accentColor.copy(alpha = 0.26f),
                                shape = RoundedCornerShape(999.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = activeFontLabel,
                            fontFamily = activePreviewFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = accentColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            style = previewTextStyle
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Mini Onyx media card row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // 16:9 dark cinema thumbnail placeholder
                    Box(
                        modifier = Modifier
                            .width(92.dp)
                            .height(52.dp)
                            .clip(thumbnailShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF202736),
                                        Color(0xFF121620),
                                        Color(0xFF0A0D14)
                                    )
                                )
                            )
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        accentColor.copy(alpha = 0.22f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .border(
                                width = 0.6.dp,
                                color = Color.White.copy(alpha = 0.10f),
                                shape = thumbnailShape
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.font_preview_video_cd),
                            tint = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(22.dp)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 4.dp, bottom = 3.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.Black.copy(alpha = 0.72f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "1:42:18",
                                fontFamily = activePreviewMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 8.sp,
                                lineHeight = 10.sp,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Visible,
                                style = TextStyle(
                                    fontFeatureSettings = "tnum",
                                    platformStyle = includeFontPad
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    // Title, metadata & playback progress bar
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Onyx Cinema",
                            fontFamily = activePreviewFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            color = onyxTheme.primaryTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = previewTextStyle
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "4K HDR • 2.33 GB • MKV",
                            fontFamily = activePreviewFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = onyxTheme.secondaryTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = previewTextStyle
                        )
                        Spacer(modifier = Modifier.height(9.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(progressTrackColor)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.65f)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(accentColor)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Secondary list + tabular timestamp row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.font_preview_folder_sample),
                            fontFamily = activePreviewFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = onyxTheme.primaryTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = previewTextStyle
                        )
                        Text(
                            text = pluralStringResource(R.plurals.font_preview_video_count, 58, 58),
                            fontFamily = activePreviewFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = onyxTheme.secondaryTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = previewTextStyle
                        )
                    }
                    Box(
                        modifier = Modifier
                            .wrapContentWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.12f else 0.16f))
                            .border(
                                width = 0.7.dp,
                                color = accentColor.copy(alpha = 0.28f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "01:42:18 / 02:15:09",
                            fontFamily = activePreviewMonoFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            letterSpacing = 0.sp,
                            color = accentColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Visible,
                            style = TextStyle(
                                fontFeatureSettings = "tnum",
                                platformStyle = includeFontPad
                            ),
                            modifier = Modifier.wrapContentWidth()
                        )
                    }
                }
            }
        }

        // 2. COMPACT 4×2 NAME-ONLY BUILT-IN FONT GRID + FULL-WIDTH IMPORT PILL
        item(key = "app_font_builtin_grid") {
            val builtInRows = remember { AppFontPreset.BUILT_IN_PRESETS.chunked(2) }
            Column(
                verticalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
            ) {
                builtInRows.forEach { rowPresets ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowPresets.forEach { preset ->
                            val isSelected = settings.appFontPreset == preset ||
                                (settings.appFontPreset == AppFontPreset.CUSTOM && !hasValidCustomFont && preset == AppFontPreset.DEFAULT)
                            val previewFamily = remember(preset) { resolveBuiltInFontFamily(preset) }
                            OnyxFontPickerTile(
                                label = preset.localizedLabel(),
                                fontFamily = previewFamily,
                                isSelected = isSelected,
                                includeFontPadding = preset == AppFontPreset.ONYX_DUNE,
                                accentColor = accentColor,
                                onClick = {
                                    importError = null
                                    onUpdate { it.copy(appFontPreset = preset) }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("app_font_preset_${preset.name.lowercase(java.util.Locale.ROOT)}")
                            )
                        }
                    }
                }
                OnyxFontImportTile(
                    isImporting = isImporting,
                    accentColor = accentColor,
                    onClick = launchFontPicker,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_font_import_button")
                )
                if (!importError.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFE5484D).copy(alpha = 0.14f))
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                            .testTag("app_font_import_error_banner")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = stringResource(R.string.font_import_error_cd),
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

        // 3. CUSTOM IMPORTED FONTS (2-COLUMN NAME-ONLY GRID, SHOWN ONLY WHEN AT LEAST 1 EXISTS)
        if (savedFonts.isNotEmpty()) {
            item(key = "app_font_custom_grid") {
                val customRows = remember(savedFonts) { savedFonts.chunked(2) }
                Column(
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                ) {
                    val activeLocale = androidx.compose.ui.platform.LocalConfiguration.current.locales.let {
                        if (it.isEmpty) java.util.Locale.getDefault() else it[0]
                    }
                    Text(
                        text = stringResource(R.string.label_custom).uppercase(activeLocale),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.0.sp,
                        color = onyxTheme.secondaryTextColor,
                        modifier = Modifier.padding(start = 4.dp, bottom = 1.dp)
                    )
                    customRows.forEach { rowFonts ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowFonts.forEach { saved ->
                                val family = remember(saved.fileName) {
                                    OnyxCustomFontManager.loadCachedCustomFont(context, saved.fileName)
                                        ?: RawRobotoFontFamily
                                }
                                val isSelected = settings.appFontPreset == AppFontPreset.CUSTOM &&
                                    settings.customFontFileName == saved.fileName
                                OnyxCustomFontPickerTile(
                                    label = saved.displayName,
                                    fontFamily = family,
                                    isSelected = isSelected,
                                    accentColor = accentColor,
                                    onClick = {
                                        importError = null
                                        onUpdate {
                                            it.copy(
                                                appFontPreset = AppFontPreset.CUSTOM,
                                                customFontFileName = saved.fileName,
                                                customFontDisplayName = saved.displayName
                                            )
                                        }
                                    },
                                    onDelete = {
                                        onDeleteCustomFont(saved.fileName)
                                        Toast.makeText(
                                            localizedContext,
                                            localizedContext.getString(R.string.font_deleted_toast, saved.displayName),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    deleteTestTag = "app_font_custom_delete_${saved.fileName}",
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("app_font_custom_item_${saved.fileName}")
                                )
                            }
                            if (rowFonts.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // 4. FOOTER — FONT LICENSES (SIL OFL 1.1)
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
                    contentDescription = stringResource(R.string.font_licenses_cd),
                    tint = onyxTheme.secondaryTextColor,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.font_view_licenses_button),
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
    val loadingNotice = stringResource(R.string.font_licenses_loading)
    var licenseText by remember(loadingNotice) { mutableStateOf(loadingNotice) }

    LaunchedEffect(Unit) {
        licenseText = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("licenses/font_licenses.txt")
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
            }.getOrElse {
                "Inter, Onyx Dune, Plus Jakarta Sans, Space Grotesk, Sora, and JetBrains Mono are licensed under the SIL Open Font License, Version 1.1 (https://scripts.sil.org/OFL)."
            }
        }
    }

    OnyxSettingsModalDialog(
        title = stringResource(R.string.font_licenses_title),
        subtitle = stringResource(R.string.font_licenses_subtitle),
        icon = Icons.Rounded.Description,
        onDismiss = onDismiss,
        dialogTestTag = "app_font_licenses_dialog",
        closeButtonTestTag = "app_font_licenses_close_button",
        doneButtonText = stringResource(R.string.action_close),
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

private val FontPickerTileShape = RoundedCornerShape(14.dp)

@Composable
internal fun OnyxFontPickerTile(
    label: String,
    fontFamily: FontFamily,
    isSelected: Boolean,
    includeFontPadding: Boolean = false,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 900f),
        label = "fontTilePressScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) {
            accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.12f else 0.16f)
        } else {
            onyxTheme.glassSurfaceColor
        },
        animationSpec = tween(durationMillis = 160),
        label = "fontTileBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) {
            accentColor
        } else {
            onyxTheme.glassBorderColor.copy(alpha = if (onyxTheme.isLightTheme) 0.58f else 0.36f)
        },
        animationSpec = tween(durationMillis = 160),
        label = "fontTileBorder"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(54.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(FontPickerTileShape)
            .background(bgColor)
            .border(
                width = if (isSelected) 1.6.dp else 0.8.dp,
                color = borderColor,
                shape = FontPickerTileShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(horizontal = 12.dp)
    ) {
        Text(
            text = label,
            fontFamily = fontFamily,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
            fontSize = 14.5.sp,
            lineHeight = 19.sp,
            color = onyxTheme.primaryTextColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                platformStyle = if (includeFontPadding) PlatformTextStyle(includeFontPadding = true) else null
            )
        )
    }
}

@Composable
internal fun OnyxCustomFontPickerTile(
    label: String,
    fontFamily: FontFamily,
    isSelected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    deleteTestTag: String,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 900f),
        label = "customFontTilePressScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) {
            accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.12f else 0.16f)
        } else {
            onyxTheme.glassSurfaceColor
        },
        animationSpec = tween(durationMillis = 160),
        label = "customFontTileBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) {
            accentColor
        } else {
            onyxTheme.glassBorderColor.copy(alpha = if (onyxTheme.isLightTheme) 0.58f else 0.36f)
        },
        animationSpec = tween(durationMillis = 160),
        label = "customFontTileBorder"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(54.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(FontPickerTileShape)
            .background(bgColor)
            .border(
                width = if (isSelected) 1.6.dp else 0.8.dp,
                color = borderColor,
                shape = FontPickerTileShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(start = 12.dp, end = 0.dp)
    ) {
        Text(
            text = label,
            fontFamily = fontFamily,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            color = onyxTheme.primaryTextColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag(deleteTestTag)
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = stringResource(R.string.font_cd_delete_item, label),
                tint = Color(0xFFE5484D).copy(alpha = if (isSelected) 0.90f else 0.65f),
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
internal fun OnyxFontImportTile(
    isImporting: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 900f),
        label = "importFontTilePressScale"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(FontPickerTileShape)
            .background(accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.08f else 0.12f))
            .border(
                width = 1.dp,
                color = accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.36f else 0.42f),
                shape = FontPickerTileShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = !isImporting,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        if (isImporting) {
            CircularProgressIndicator(
                color = accentColor,
                strokeWidth = 2.dp,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.font_validating),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                color = accentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.font_import_cd),
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = stringResource(R.string.font_import_button),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                color = accentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

