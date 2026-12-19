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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CustomFontImportResult
import com.example.data.OnyxCustomFontManager
import com.example.model.AppFontPreset
import com.example.model.SubtitleCustomization
import com.example.ui.components.OnyxAutoHideScrollStateSync
import com.example.ui.components.OnyxStyledSubtitleCue
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.RawInterFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.contrastContentColor
import com.example.ui.theme.resolveBuiltInFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dedicated Subtitle Font sub-screen matching the clean App Font screen architecture.
 * Reuses the shared permanent custom font library in context.filesDir/custom_fonts/
 * while keeping Subtitle Font independent from App Font.
 */
@Composable
internal fun SubtitleFontSettingsSubScreen(
    subtitleCustomization: SubtitleCustomization,
    accentColor: Color,
    isSyncEnabled: Boolean = true,
    onUpdateSub: ((SubtitleCustomization) -> SubtitleCustomization) -> Unit,
    onDeleteCustomFont: (String) -> Unit
) {
    val context = LocalContext.current
    val onyxTheme = LocalOnyxThemeState.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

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

    val activeFontLabel = if (hasActiveCustomFile) {
        subtitleCustomization.customFontDisplayName.ifBlank { AppFontPreset.CUSTOM.label }
    } else if (subtitleCustomization.fontPreset == AppFontPreset.CUSTOM) {
        AppFontPreset.DEFAULT.label
    } else {
        subtitleCustomization.fontPreset.label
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
            .testTag("subtitle_font_settings_screen")
    ) {
        // 1. Compact dark cinema live subtitle preview card
        item(key = "subtitle_font_live_preview") {
            val cardShape = RoundedCornerShape(20.dp)
            val previewBackdropBrush = if (onyxTheme.isLightTheme) {
                Brush.verticalGradient(
                    0.00f to lerp(Color(0xFF2F2D33), accentColor, 0.08f),
                    1.00f to lerp(Color(0xFF201F24), accentColor, 0.06f)
                )
            } else {
                Brush.verticalGradient(
                    0.00f to Color(0xFF181B22),
                    1.00f to Color(0xFF0F1117)
                )
            }
            val previewBorderColor = if (onyxTheme.isLightTheme) {
                lerp(onyxTheme.glassBorderColor, accentColor, 0.22f).copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp)
                        .clip(cardShape)
                        .background(previewBackdropBrush)
                        .border(1.dp, previewBorderColor, cardShape)
                        .testTag("subtitle_font_live_preview_box")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .align(Alignment.TopCenter)
                    ) {
                        Text(
                            text = "LIVE PREVIEW",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.0.sp,
                            color = Color.White.copy(alpha = 0.62f)
                        )
                        Text(
                            text = activeFontLabel,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(start = 12.dp, end = 12.dp, bottom = 14.dp)
                    ) {
                        OnyxStyledSubtitleCue(
                            text = "The spice must flow.\n01:42:18 — Custom subtitle preview",
                            customization = subtitleCustomization,
                            fontSizeOverrideSp = (subtitleCustomization.fontSizeSp * 0.62f).coerceIn(11f, 18f),
                            isMiniPreview = false,
                            isLightPreview = false
                        )
                    }
                }
                Spacer(modifier = Modifier.height(7.dp))
                Text(
                    text = "Applies to SRT & VTT subtitles • ASS/SSA keeps embedded styling",
                    fontFamily = InterFontFamily,
                    fontSize = 11.5.sp,
                    color = onyxTheme.secondaryTextColor,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        // 2. Section header — 7 built-in fonts
        item(key = "subtitle_header_builtin") {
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

        // 3. 7 built-in fonts rendered in their own typefaces
        items(
            items = AppFontPreset.BUILT_IN_PRESETS,
            key = { it.name }
        ) { preset ->
            val isSelected = subtitleCustomization.fontPreset == preset ||
                (subtitleCustomization.fontPreset == AppFontPreset.CUSTOM && !hasActiveCustomFile && preset == AppFontPreset.DEFAULT)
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
                        onUpdateSub { it.copy(fontPreset = preset) }
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("subtitle_font_preset_${preset.name.lowercase()}")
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
                        style = TextStyle(
                            platformStyle = if (isOnyxDune) PlatformTextStyle(includeFontPadding = true) else null
                        )
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${preset.subtitle} • 01:42:18",
                        fontFamily = previewFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = onyxTheme.secondaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(
                            platformStyle = if (isOnyxDune) PlatformTextStyle(includeFontPadding = true) else null
                        )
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
                            contentDescription = "Selected subtitle font",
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

        // 4. Shared permanent custom font library
        item(key = "subtitle_header_custom") {
            Text(
                text = if (savedFonts.isEmpty()) "CUSTOM FONTS (.TTF / .OTF)" else "CUSTOM FONTS (${savedFonts.size})",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.0.sp,
                color = onyxTheme.secondaryTextColor,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp)
            )
        }

        items(
            items = savedFonts,
            key = { "sub_custom_${it.fileName}" }
        ) { saved ->
            val family = remember(saved.fileName) {
                OnyxCustomFontManager.loadCachedCustomFont(context, saved.fileName) ?: RawInterFontFamily
            }
            val isSelected = subtitleCustomization.fontPreset == AppFontPreset.CUSTOM &&
                subtitleCustomization.customFontFileName == saved.fileName
            val rowShape = RoundedCornerShape(16.dp)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clip(rowShape)
                    .background(
                        if (isSelected) {
                            accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.12f else 0.15f)
                        } else {
                            onyxTheme.glassSurfaceColor
                        }
                    )
                    .border(
                        width = if (isSelected) 1.3.dp else 0.75.dp,
                        color = if (isSelected) accentColor else onyxTheme.glassBorderColor.copy(alpha = 0.5f),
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
                    .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                    .testTag("subtitle_custom_font_${saved.fileName}")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.13f else 0.18f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FontDownload,
                        contentDescription = "Saved custom font",
                        tint = accentColor,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = saved.displayName,
                        fontFamily = family,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = onyxTheme.primaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isSelected) "Active • Shared with App UI" else "Saved offline • Shared with App UI",
                        fontFamily = InterFontFamily,
                        fontSize = 11.5.sp,
                        color = onyxTheme.secondaryTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
                            contentDescription = "Active custom font",
                            tint = contrastContentColor(accentColor),
                            modifier = Modifier.size(14.dp)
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

        // 5. Import .ttf / .otf button card
        item(key = "subtitle_custom_font_import_card") {
            val cardShape = RoundedCornerShape(18.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(onyxTheme.glassSurfaceColor)
                    .border(
                        width = 0.8.dp,
                        color = onyxTheme.glassBorderColor.copy(alpha = 0.6f),
                        shape = cardShape
                    )
                    .padding(14.dp)
            ) {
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
                        .testTag("subtitle_font_import_button")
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

                if (!importError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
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
    }
}
