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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.model.SubtitleCustomization
import com.example.ui.components.OnyxStyledSubtitleCue
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.RawRobotoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.contrastContentColor
import com.example.ui.theme.resolveBuiltInFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun SubtitleFontSettingsContent(
    subtitleCustomization: SubtitleCustomization,
    accentColor: Color,
    onUpdateSub: ((SubtitleCustomization) -> SubtitleCustomization) -> Unit,
    onDeleteCustomFont: (String) -> Unit
) {
    val context = LocalContext.current
    val onyxTheme = LocalOnyxThemeState.current
    val scope = rememberCoroutineScope()

    var isImporting by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf<String?>(null) }

    val savedFonts by OnyxCustomFontManager.savedFonts.collectAsState()

    LaunchedEffect(subtitleCustomization.customFontFileName) {
        withContext(Dispatchers.IO) {
            OnyxCustomFontManager.ensureLibraryLoaded(
                context = context,
                legacyFileName = subtitleCustomization.customFontFileName,
                legacyDisplayName = subtitleCustomization.customFontDisplayName
            )
        }
    }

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
                    onUpdateSub {
                        it.copy(
                            fontPreset = AppFontPreset.CUSTOM,
                            customFontFileName = result.storedFileName,
                            customFontDisplayName = result.displayName
                        )
                    }
                    Toast.makeText(
                        context,
                        "Saved & applied subtitle font: ${result.displayName}",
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
            val msg = "No file picker available on this device."
            importError = msg
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    val hasActiveCustomFile = subtitleCustomization.fontPreset == AppFontPreset.CUSTOM &&
        savedFonts.any { it.fileName == subtitleCustomization.customFontFileName }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("subtitle_font_settings_section")
    ) {
        // 1. Compact Dark Cinema Live Subtitle Preview Box
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 84.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF101218))
                .border(0.8.dp, Color(0x26FFFFFF), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 14.dp)
                .testTag("subtitle_font_live_preview_box")
        ) {
            OnyxStyledSubtitleCue(
                text = "The spice must flow.\n01:42:18 — Custom subtitle preview",
                customization = subtitleCustomization,
                fontSizeOverrideSp = (subtitleCustomization.fontSizeSp * 0.68f).coerceIn(12f, 18f),
                isMiniPreview = false,
                isLightPreview = false
            )
        }

        // Helper note strictly explaining libass / ASS/SSA guardrail
        Text(
            text = "Applies to SRT, VTT & plain-text subtitles. Styled ASS/SSA tracks keep embedded fonts.",
            fontFamily = InterFontFamily,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            color = onyxTheme.secondaryTextColor,
            modifier = Modifier.padding(horizontal = 2.dp)
        )

        // 2. 7 Built-in Font Presets (each rendered in its own typeface)
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            AppFontPreset.BUILT_IN_PRESETS.forEach { preset ->
                val isSelected = subtitleCustomization.fontPreset == preset ||
                    (subtitleCustomization.fontPreset == AppFontPreset.CUSTOM && !hasActiveCustomFile && preset == AppFontPreset.DEFAULT)
                val previewFamily = remember(preset) { resolveBuiltInFontFamily(preset) }
                val isOnyxDune = preset == AppFontPreset.ONYX_DUNE
                val rowShape = RoundedCornerShape(14.dp)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .clip(rowShape)
                        .background(
                            if (isSelected) {
                                accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.12f else 0.16f)
                            } else {
                                onyxTheme.glassElevatedColor
                            }
                        )
                        .border(
                            width = if (isSelected) 1.2.dp else 0.7.dp,
                            color = if (isSelected) accentColor else onyxTheme.glassBorderColor.copy(alpha = 0.45f),
                            shape = rowShape
                        )
                        .clickable {
                            importError = null
                            onUpdateSub { it.copy(fontPreset = preset) }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("subtitle_font_preset_${preset.name.lowercase()}")
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = preset.label,
                            fontFamily = previewFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            lineHeight = 20.sp,
                            color = onyxTheme.primaryTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(
                                platformStyle = if (isOnyxDune) PlatformTextStyle(includeFontPadding = true) else null
                            )
                        )
                        Text(
                            text = "${preset.subtitle} • 01:42:18",
                            fontFamily = previewFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = onyxTheme.secondaryTextColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(
                                platformStyle = if (isOnyxDune) PlatformTextStyle(includeFontPadding = true) else null
                            )
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    if (isSelected) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected subtitle font",
                                tint = contrastContentColor(accentColor),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .border(1.dp, onyxTheme.glassBorderColor, CircleShape)
                        )
                    }
                }
            }
        }

        // 3. Shared Permanent Custom Fonts Library
        if (savedFonts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            HorizontalDivider(color = onyxTheme.hairlineDividerColor, thickness = 0.7.dp)
            Text(
                text = "SAVED CUSTOM FONTS (${savedFonts.size})",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                letterSpacing = 0.9.sp,
                color = onyxTheme.secondaryTextColor,
                modifier = Modifier.padding(start = 2.dp, top = 2.dp)
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                savedFonts.forEach { saved ->
                    val customFamily = remember(saved.fileName) {
                        OnyxCustomFontManager.loadCachedCustomFont(context, saved.fileName)
                            ?: RawRobotoFontFamily
                    }
                    val isSelected = subtitleCustomization.fontPreset == AppFontPreset.CUSTOM &&
                        subtitleCustomization.customFontFileName == saved.fileName
                    val rowShape = RoundedCornerShape(14.dp)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clip(rowShape)
                            .background(
                                if (isSelected) {
                                    accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.12f else 0.16f)
                                } else {
                                    onyxTheme.glassElevatedColor
                                }
                            )
                            .border(
                                width = if (isSelected) 1.2.dp else 0.7.dp,
                                color = if (isSelected) accentColor else onyxTheme.glassBorderColor.copy(alpha = 0.45f),
                                shape = rowShape
                            )
                            .clickable {
                                importError = null
                                onUpdateSub {
                                    it.copy(
                                        fontPreset = AppFontPreset.CUSTOM,
                                        customFontFileName = saved.fileName,
                                        customFontDisplayName = saved.displayName
                                    )
                                }
                            }
                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                            .testTag("subtitle_custom_font_${saved.fileName}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FontDownload,
                            contentDescription = "Saved custom font",
                            tint = if (isSelected) accentColor else onyxTheme.secondaryTextColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = saved.displayName,
                                fontFamily = customFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp,
                                color = onyxTheme.primaryTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isSelected) "Active • Saved offline" else "Saved offline",
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                color = onyxTheme.secondaryTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSelected) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(accentColor)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Active",
                                    tint = contrastContentColor(accentColor),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                onDeleteCustomFont(saved.fileName)
                                Toast.makeText(
                                    context,
                                    "Deleted ${saved.displayName}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.testTag("subtitle_custom_font_delete_${saved.fileName}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete ${saved.displayName}",
                                tint = Color(0xFFE5484D),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }

        // 4. Import .ttf / .otf Font Button
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.12f else 0.16f))
                .border(0.9.dp, accentColor.copy(alpha = 0.40f), RoundedCornerShape(14.dp))
                .clickable(enabled = !isImporting, onClick = launchFontPicker)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("subtitle_font_import_button")
        ) {
            if (isImporting) {
                CircularProgressIndicator(
                    color = accentColor,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Validating font…",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    color = accentColor
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.FileUpload,
                    contentDescription = "Import TTF or OTF font",
                    tint = accentColor,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Import .ttf / .otf Font",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    color = accentColor
                )
            }
        }

        if (!importError.isNullOrBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFE5484D).copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("subtitle_font_import_error")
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
