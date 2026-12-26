package com.example.ui.library

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.components.OnyxAutoSizeText
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.model.AppBaseThemeMode
import com.example.model.AppUiTheme
import com.example.model.GlassPocketsFolderStyle
import com.example.model.NocturneGlobalSettings
import com.example.model.VideoFolder
import com.example.model.VideoItem
import com.example.ui.components.OnyxAnimatedBadgeCheckbox
import com.example.ui.components.OnyxFolderOverlayCheckbox
import com.example.ui.components.OnyxMotion
import com.example.ui.components.drawInsetRoundedSelectionBackdrop
import com.example.ui.components.performSelectionToggleHaptic
import com.example.ui.components.rememberCheckboxToggleBounce
import com.example.ui.components.rememberFolderSelectionProgress
import com.example.ui.components.rememberSelectionProgress
import com.example.ui.components.rememberUnselectedDimAlpha
import com.example.ui.theme.AureoleEarringGlint
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.OnyxThemeState
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.onyxGlassSurface
import com.example.ui.theme.resolveAureoleExtraColors
import com.example.ui.theme.resolveM3eFolderPastelPair
import com.example.ui.theme.resolveSolidFallbackBorderColor
import com.example.ui.theme.resolveSolidFallbackSurfaceColor

// ============================================================================
// HOME "DEVICE FOLDERS" VISUAL SYSTEM (Consistent 3-Layer Deck Silhouette):
// 1. Stacked Film Deck Thumbnail (Clean List: Snug | Balanced | Showcase)
// 2. Glass Pockets (Fanned | Frosted | Tabbed)
// 3. Cinema Cards (Strip | Cinema | Poster)
// ============================================================================

private val FilmDeckFrontVignetteBrush = Brush.verticalGradient(
    0.0f to Color.Transparent,
    0.65f to Color(0x0E000000),
    1.0f to Color(0x38000000)
)

private val PocketFrontVignetteBrush = Brush.verticalGradient(
    0.0f to Color(0x30000000),
    0.35f to Color.Transparent,
    1.0f to Color(0x38000000)
)

private val PocketContactLightBrush = Brush.verticalGradient(
    0.0f to Color.Transparent,
    1.0f to Color.Black.copy(alpha = 0.14f)
)

private val PocketContactDarkBrush = Brush.verticalGradient(
    0.0f to Color.Transparent,
    1.0f to Color.Black.copy(alpha = 0.42f)
)

private val PocketLipLightBrush = Brush.horizontalGradient(
    0.0f to Color.Transparent,
    0.16f to Color.White.copy(alpha = 0.78f),
    0.50f to Color.White.copy(alpha = 0.96f),
    0.84f to Color.White.copy(alpha = 0.78f),
    1.0f to Color.Transparent
)

private val PocketLipDarkBrush = Brush.horizontalGradient(
    0.0f to Color.Transparent,
    0.16f to Color.White.copy(alpha = 0.34f),
    0.50f to Color.White.copy(alpha = 0.52f),
    0.84f to Color.White.copy(alpha = 0.34f),
    1.0f to Color.Transparent
)

private val FolderPillShapeCompact = RoundedCornerShape(4.5.dp)
private val FolderPillShapeRegular = RoundedCornerShape(6.dp)
private val PocketOuterShapeThreeCol = RoundedCornerShape(15.dp)
private val PocketOuterShapeTwoCol = RoundedCornerShape(20.dp)
private val PocketLipShapeThreeCol = RoundedCornerShape(
    topStart = 11.dp, topEnd = 11.dp, bottomStart = 15.dp, bottomEnd = 15.dp
)
private val PocketLipShapeTwoCol = RoundedCornerShape(
    topStart = 14.dp, topEnd = 14.dp, bottomStart = 20.dp, bottomEnd = 20.dp
)
private val PocketFrameShapeThreeCol = RoundedCornerShape(8.5.dp)
private val PocketFrameShapeTwoCol = RoundedCornerShape(11.dp)
private val PocketStackedFarShape = RoundedCornerShape(9.5.dp)
private val PocketStackedMidShape = RoundedCornerShape(10.dp)

@Immutable
internal data class FolderDeckVisualSpec(
    val frontBorderColor: Color,
    val frontBorderWidth: Dp,
    val backMidBorderColor: Color,
    val backFarBorderColor: Color,
    val ghostMidFillColor: Color,
    val ghostFarFillColor: Color,
    val ghostMidBorderColor: Color,
    val ghostFarBorderColor: Color,
    val ghostSpecularColor: Color,
    val cardFallbackBg: Color,
    val rimShadowElevation: Dp
)

internal fun resolveFolderDeckVisualSpec(onyxTheme: OnyxThemeState): FolderDeckVisualSpec {
    if (onyxTheme.isMaterialExpressive) {
        val rim = onyxTheme.m3OutlineVariant.copy(alpha = if (onyxTheme.isLightTheme) 0.24f else 0.28f)
        return FolderDeckVisualSpec(
            frontBorderColor = rim,
            frontBorderWidth = 0.75.dp,
            backMidBorderColor = rim,
            backFarBorderColor = rim,
            ghostMidFillColor = if (onyxTheme.isLightTheme) onyxTheme.m3SurfaceContainer else onyxTheme.m3SurfaceContainerHigh,
            ghostFarFillColor = if (onyxTheme.isLightTheme) onyxTheme.m3SurfaceContainerHigh else onyxTheme.m3SurfaceContainerHighest,
            ghostMidBorderColor = rim,
            ghostFarBorderColor = rim,
            ghostSpecularColor = Color.Transparent,
            cardFallbackBg = if (onyxTheme.isLightTheme) onyxTheme.m3SurfaceContainerLowest else onyxTheme.m3SurfaceContainer,
            rimShadowElevation = 0.dp
        )
    }
    val accent = onyxTheme.accentColor
    return when {
        onyxTheme.isLightTheme -> FolderDeckVisualSpec(
            frontBorderColor = Color(0xFF0F172A).copy(alpha = 0.16f),
            frontBorderWidth = 0.9.dp,
            backMidBorderColor = Color(0xFF0F172A).copy(alpha = 0.19f),
            backFarBorderColor = Color(0xFF0F172A).copy(alpha = 0.15f),
            ghostMidFillColor = lerp(Color(0xFFDCE3EE), accent, 0.08f).copy(alpha = 0.90f),
            ghostFarFillColor = lerp(Color(0xFFE4E9F3), accent, 0.06f).copy(alpha = 0.76f),
            ghostMidBorderColor = Color(0xFF0F172A).copy(alpha = 0.21f),
            ghostFarBorderColor = Color(0xFF0F172A).copy(alpha = 0.16f),
            ghostSpecularColor = Color.White.copy(alpha = 0.74f),
            cardFallbackBg = Color(0xFFDCE1EA),
            rimShadowElevation = 3.dp
        )

        onyxTheme.baseThemeMode == AppBaseThemeMode.AMOLED -> FolderDeckVisualSpec(
            frontBorderColor = Color.White.copy(alpha = 0.24f),
            frontBorderWidth = 0.9.dp,
            backMidBorderColor = Color.White.copy(alpha = 0.26f),
            backFarBorderColor = Color.White.copy(alpha = 0.20f),
            ghostMidFillColor = lerp(Color(0xFF212633), accent, 0.10f).copy(alpha = 0.92f),
            ghostFarFillColor = lerp(Color(0xFF191D28), accent, 0.08f).copy(alpha = 0.82f),
            ghostMidBorderColor = Color.White.copy(alpha = 0.31f),
            ghostFarBorderColor = Color.White.copy(alpha = 0.23f),
            ghostSpecularColor = Color.White.copy(alpha = 0.27f),
            cardFallbackBg = Color(0xFF14161D),
            rimShadowElevation = 4.dp
        )

        else -> FolderDeckVisualSpec(
            frontBorderColor = Color.White.copy(alpha = 0.20f),
            frontBorderWidth = 0.9.dp,
            backMidBorderColor = Color.White.copy(alpha = 0.22f),
            backFarBorderColor = Color.White.copy(alpha = 0.17f),
            ghostMidFillColor = lerp(Color(0xFF2B3142), accent, 0.09f).copy(alpha = 0.90f),
            ghostFarFillColor = lerp(Color(0xFF222736), accent, 0.07f).copy(alpha = 0.78f),
            ghostMidBorderColor = Color.White.copy(alpha = 0.27f),
            ghostFarBorderColor = Color.White.copy(alpha = 0.20f),
            ghostSpecularColor = Color.White.copy(alpha = 0.23f),
            cardFallbackBg = Color(0xFF171A22),
            rimShadowElevation = 4.dp
        )
    }
}

internal fun formatFolderMetaSubtitle(
    folder: VideoFolder,
    showVideoCount: Boolean,
    showTotalSize: Boolean,
    compactUnits: Boolean = false,
    localizedVideoCountLabel: String? = null
): String {
    val countLabel = localizedVideoCountLabel
        ?: if (compactUnits) folder.compactVideoCountLabel else folder.videoCountLabel
    return when {
        showVideoCount && showTotalSize -> "$countLabel • ${folder.formattedTotalSize}"
        showVideoCount -> countLabel
        showTotalSize -> folder.formattedTotalSize
        else -> ""
    }
}

/**
 * Theme-aware frosted empty glass ghost card used in back deck slots when a folder
 * has 1 or 2 videos, ensuring every folder maintains an identical 3-layer deck silhouette.
 */
@Composable
private fun FolderGhostCardSurface(
    shape: Shape,
    spec: FolderDeckVisualSpec,
    isFarBack: Boolean,
    borderWidth: Dp = 0.95.dp,
    shadowElevation: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val fillColor = if (isFarBack) spec.ghostFarFillColor else spec.ghostMidFillColor
    val borderColor = if (isFarBack) spec.ghostFarBorderColor else spec.ghostMidBorderColor
    val verticalSheenBrush = remember(spec.ghostSpecularColor, isFarBack) {
        val topSheenAlpha = if (isFarBack) 0.45f else 0.75f
        Brush.verticalGradient(
            0.0f to spec.ghostSpecularColor.copy(alpha = spec.ghostSpecularColor.alpha * topSheenAlpha),
            0.48f to Color.Transparent,
            1.0f to Color.Black.copy(alpha = if (isFarBack) 0.12f else 0.06f)
        )
    }
    val topRimBrush = remember(spec.ghostSpecularColor) {
        Brush.horizontalGradient(
            0.0f to Color.Transparent,
            0.18f to spec.ghostSpecularColor,
            0.82f to spec.ghostSpecularColor,
            1.0f to Color.Transparent
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillColor)
            .then(
                if (spec.ghostSpecularColor != Color.Transparent) {
                    Modifier
                        .background(verticalSheenBrush)
                        .drawWithContent {
                            drawContent()
                            // Subtle luminous specular edge along the top rim (zero extra child Box)
                            drawRect(
                                brush = topRimBrush,
                                size = Size(size.width, 0.9.dp.toPx())
                            )
                        }
                } else {
                    Modifier
                }
            )
            .border(borderWidth, borderColor, shape)
    )
}

/**
 * Consistent 3-Layer Stacked Film Deck thumbnail for Device Folders (Clean List).
 * Clean front video preview without bottom-left folder glyph clutter by default.
 */
@Composable
fun FolderFilmDeckThumbnail(
    previewUris: List<Uri>,
    videoCount: Int,
    previewVideos: List<VideoItem> = emptyList(),
    cornerRadius: Dp = 10.dp,
    stackPeekStep: Dp = 5.5.dp,
    showFolderGlyph: Boolean = false,
    folderGlyphSize: Dp = 13.dp,
    isSelected: Boolean = false,
    isMultiSelectMode: Boolean = false,
    showSelectionBadgeOnCard: Boolean = false,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val spec = remember(onyxTheme.isLightTheme, onyxTheme.baseThemeMode, onyxTheme.accentColor) {
        resolveFolderDeckVisualSpec(onyxTheme)
    }

    val frontVideo = previewVideos.firstOrNull()
    val midVideo = if (videoCount >= 2 && previewUris.isNotEmpty()) previewVideos.getOrNull(1) else null
    val farVideo = if (videoCount >= 3 && previewUris.isNotEmpty()) previewVideos.getOrNull(2) else null

    val frontShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val midShape = remember(cornerRadius) { RoundedCornerShape((cornerRadius - 1.dp).coerceAtLeast(5.dp)) }
    val farShape = remember(cornerRadius) { RoundedCornerShape((cornerRadius - 2.dp).coerceAtLeast(4.dp)) }
    val midPeek = stackPeekStep
    val totalTopStack = (stackPeekStep * 2f - 0.5.dp).coerceAtLeast(stackPeekStep)

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier
    ) {
        // Layer 3 (Back-most): ~79% width, stepped top peek
        if (farVideo != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.79f)
                    .fillMaxHeight()
                    .padding(bottom = totalTopStack)
                    .clip(farShape)
                    .background(spec.cardFallbackBg)
                    .border(0.95.dp, spec.backFarBorderColor, farShape)
            ) {
                VideoAsyncThumbnail(
                    video = farVideo,
                    targetWidthPx = 240,
                    targetHeightPx = 160,
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            drawContent()
                            drawRect(Color(0x52000000))
                        }
                )
            }
        } else {
            FolderGhostCardSurface(
                shape = farShape,
                spec = spec,
                isFarBack = true,
                borderWidth = 0.95.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.79f)
                    .fillMaxHeight()
                    .padding(bottom = totalTopStack)
            )
        }

        // Layer 2 (Middle): ~90% width, stepped top peek
        if (midVideo != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = totalTopStack - midPeek, bottom = midPeek)
                    .fillMaxWidth(0.90f)
                    .fillMaxHeight()
                    .clip(midShape)
                    .background(spec.cardFallbackBg)
                    .border(0.95.dp, spec.backMidBorderColor, midShape)
            ) {
                VideoAsyncThumbnail(
                    video = midVideo,
                    targetWidthPx = 240,
                    targetHeightPx = 160,
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            drawContent()
                            drawRect(Color(0x2E000000))
                        }
                )
            }
        } else {
            FolderGhostCardSurface(
                shape = midShape,
                spec = spec,
                isFarBack = false,
                borderWidth = 0.95.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = totalTopStack - midPeek, bottom = midPeek)
                    .fillMaxWidth(0.90f)
                    .fillMaxHeight()
            )
        }

        // Layer 1 (Front primary frame): full width, crisp hairline border
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = totalTopStack)
                .clip(frontShape)
                .background(spec.cardFallbackBg)
                .border(
                    width = if (isSelected) 1.6.dp else spec.frontBorderWidth,
                    color = if (isSelected) {
                        if (onyxTheme.isMaterialExpressive) onyxTheme.m3Primary else onyxTheme.accentColor
                    } else spec.frontBorderColor,
                    shape = frontShape
                )
        ) {
            if (frontVideo != null) {
                VideoAsyncThumbnail(
                    video = frontVideo,
                    targetWidthPx = 320,
                    targetHeightPx = 180,
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            drawContent()
                            drawRect(FilmDeckFrontVignetteBrush)
                        }
                )
            }

            if (showFolderGlyph) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(5.dp)
                        .size(folderGlyphSize)
                )
            }

            if (showSelectionBadgeOnCard && isMultiSelectMode) {
                FolderSelectionCheckboxBadge(
                    isSelected = isSelected,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                )
            }
        }
    }
}

@Composable
internal fun FolderSelectionCheckboxBadge(
    isSelected: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val bounceScale = rememberCheckboxToggleBounce(isSelected)
    val badgeSize = if (compact) 20.dp else 24.dp
    val iconSize = if (compact) 13.5.dp else 16.dp
    val isM3E = onyxTheme.isMaterialExpressive
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(badgeSize)
            .graphicsLayer {
                val s = bounceScale.value
                scaleX = s
                scaleY = s
            }
            .clip(CircleShape)
            .background(
                when {
                    isM3E && isSelected -> onyxTheme.m3Primary
                    isM3E -> onyxTheme.m3SurfaceContainerHigh.copy(alpha = 0.92f)
                    else -> Color(0xC2090B10)
                }
            )
            .border(
                width = if (isM3E && isSelected) 0.dp else 0.9.dp,
                color = when {
                    isM3E && isSelected -> Color.Transparent
                    isM3E -> onyxTheme.m3OutlineVariant.copy(alpha = 0.55f)
                    isSelected -> onyxTheme.accentColor
                    else -> Color.White.copy(alpha = 0.30f)
                },
                shape = CircleShape
            )
    ) {
        Icon(
            imageVector = if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
            contentDescription = stringResource(R.string.cd_select_folder),
            tint = when {
                isM3E && isSelected -> onyxTheme.m3OnPrimary
                isM3E -> onyxTheme.m3OnSurfaceVariant
                isSelected -> onyxTheme.accentColor
                else -> Color.White
            },
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
internal fun FolderOverlayStatusBadges(
    folder: VideoFolder,
    globalSettings: NocturneGlobalSettings,
    onDarkMedia: Boolean,
    compact: Boolean = false,
    extraCompact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val showNew = globalSettings.showFolderNewTag && folder.newVideoCount > 0
    val showLast = globalSettings.highlightLastMediaInFolder && folder.containsLastPlayed
    if (!showNew && !showLast) return

    val hPadNew = when {
        extraCompact -> 4.dp
        compact -> 5.5.dp
        else -> 6.5.dp
    }
    val hPadLast = when {
        extraCompact -> 3.5.dp
        compact -> 5.dp
        else -> 6.dp
    }
    val vPad = when {
        extraCompact -> 1.dp
        compact -> 2.dp
        else -> 2.5.dp
    }
    val pillShape = if (extraCompact) FolderPillShapeCompact else FolderPillShapeRegular

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (extraCompact) 3.dp else 4.dp),
        modifier = modifier
    ) {
        val isAureoleBadges = onyxTheme.isAureoleTheme
        val aureoleBadgeColors = if (isAureoleBadges) resolveAureoleExtraColors(onyxTheme.isLightTheme) else null
        if (showNew) {
            val isM3E = onyxTheme.isMaterialExpressive
            Box(
                modifier = Modifier
                    .clip(pillShape)
                    .background(
                        when {
                            isAureoleBadges && aureoleBadgeColors != null -> aureoleBadgeColors.scarfBlue.copy(alpha = if (onyxTheme.isLightTheme) 0.92f else 0.88f)
                            isM3E -> onyxTheme.m3PrimaryContainer
                            onDarkMedia -> Color(0xD410131B)
                            else -> onyxTheme.badgeFillColor
                        }
                    )
                    .then(
                        if (isM3E || isAureoleBadges) {
                            Modifier
                        } else {
                            Modifier.border(
                                width = if (onDarkMedia) 0.75.dp else onyxTheme.badgeBorderWidth,
                                color = if (onDarkMedia) Color.White.copy(alpha = 0.28f) else onyxTheme.badgeBorderColor,
                                shape = pillShape
                            )
                        }
                    )
                    .padding(horizontal = hPadNew, vertical = vPad)
            ) {
                OnyxAutoSizeText(
                    text = stringResource(R.string.badge_new),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    maxFontSize = when {
                        extraCompact -> 6.5.sp
                        compact -> 8.sp
                        else -> 9.sp
                    },
                    minFontSize = 5.sp,
                    maxLines = 1,
                    softWrap = false,
                    color = when {
                        isAureoleBadges -> Color(0xFF142130)
                        isM3E -> onyxTheme.m3OnPrimaryContainer
                        onDarkMedia -> Color.White
                        else -> TextPrimary
                    }
                )
            }
        }
        if (showLast) {
            val isM3E = onyxTheme.isMaterialExpressive
            val accentPillColor = if (onDarkMedia) {
                if (onyxTheme.isLightTheme) Color(0xFFF5F7FA) else onyxTheme.accentColor
            } else {
                if (onyxTheme.appThemePalette.isWireframe) TextPrimary else onyxTheme.accentColor
            }
            Box(
                modifier = Modifier
                    .clip(pillShape)
                    .background(
                        when {
                            isAureoleBadges && aureoleBadgeColors != null -> if (onyxTheme.isLightTheme) Color(0xFFF8EED6) else Color(0xFF332D22)
                            isM3E -> onyxTheme.m3TertiaryContainer
                            onDarkMedia -> Color(0xCC10131B)
                            onyxTheme.appThemePalette.isWireframe -> Color.Transparent
                            else -> onyxTheme.accentColor.copy(alpha = 0.20f)
                        }
                    )
                    .then(
                        if (isM3E) {
                            Modifier
                        } else if (isAureoleBadges && aureoleBadgeColors != null) {
                            Modifier.border(
                                width = 0.8.dp,
                                color = aureoleBadgeColors.staffGold.copy(alpha = 0.78f),
                                shape = pillShape
                            )
                        } else {
                            Modifier.border(
                                width = if (!onDarkMedia && onyxTheme.appThemePalette.isWireframe) 1.1.dp else 0.8.dp,
                                color = if (!onDarkMedia && onyxTheme.appThemePalette.isWireframe) {
                                    onyxTheme.badgeBorderColor
                                } else {
                                    accentPillColor.copy(alpha = 0.88f)
                                },
                                shape = pillShape
                            )
                        }
                    )
                    .padding(horizontal = hPadLast, vertical = vPad)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (isAureoleBadges) {
                        AureoleEarringGlint(
                            isLight = onyxTheme.isLightTheme,
                            modifier = Modifier.size(width = 4.dp, height = 7.dp)
                        )
                    }
                    OnyxAutoSizeText(
                        text = stringResource(R.string.badge_last),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        maxFontSize = when {
                            extraCompact -> 6.5.sp
                            compact -> 7.5.sp
                            else -> 8.5.sp
                        },
                        minFontSize = 5.sp,
                        maxLines = 1,
                        softWrap = false,
                        color = when {
                            isAureoleBadges -> if (onyxTheme.isLightTheme) Color(0xFF4C3A16) else Color(0xFFF3DFB1)
                            isM3E -> onyxTheme.m3OnTertiaryContainer
                            else -> accentPillColor
                        }
                    )
                }
            }
        }
    }
}

// ============================================================================
// LAYOUT 3: GLASS POCKETS (Fanned | Frosted | Sleeve)
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnyxGlassPocketFolderCard(
    folder: VideoFolder,
    globalSettings: NocturneGlobalSettings,
    style: GlassPocketsFolderStyle = GlassPocketsFolderStyle.FANNED,
    isSelected: Boolean = false,
    isPinned: Boolean = false,
    isMultiSelectMode: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    when (style) {
        GlassPocketsFolderStyle.FROSTED -> {
            FrostedPocketFolderCard(
                folder = folder,
                globalSettings = globalSettings,
                isSelected = isSelected,
                isPinned = isPinned,
                isMultiSelectMode = isMultiSelectMode,
                onClick = onClick,
                onLongClick = onLongClick
            )
            return
        }
        GlassPocketsFolderStyle.UNBOUND -> {
            // Unbound is hosted inside full-width FolioSleeveScatterRow in NocturneLibraryScreen.
            val previews = folder.previewVideos
            val localizedCount = pluralStringResource(R.plurals.folder_video_count, folder.videoCount, folder.videoCount)
            val subtitleText = remember(
                localizedCount,
                folder.formattedTotalSize,
                globalSettings.showFolderVideoCount,
                globalSettings.showFolderTotalSize
            ) {
                formatFolderMetaSubtitle(
                    folder = folder,
                    showVideoCount = globalSettings.showFolderVideoCount,
                    showTotalSize = globalSettings.showFolderTotalSize,
                    compactUnits = false,
                    localizedVideoCountLabel = localizedCount
                )
            }
            val cardData = FolioCardData(
                bucketId = folder.bucketId,
                folderPath = folder.normalizedPath.ifBlank { folder.path },
                name = folder.name,
                subtitleText = subtitleText,
                frontVideo = previews.firstOrNull(),
                secondVideo = if (folder.videoCount >= 2) previews.getOrNull(1) else null,
                thirdVideo = if (folder.videoCount >= 3) previews.getOrNull(2) else null,
                showNew = globalSettings.showFolderNewTag && folder.newVideoCount > 0,
                showLast = globalSettings.highlightLastMediaInFolder && folder.containsLastPlayed
            )
            OnyxGlassPocketUnboundCard(
                data = cardData,
                isSelected = isSelected,
                isPinned = isPinned,
                isMultiSelectMode = isMultiSelectMode,
                onClick = onClick,
                onLongClick = onLongClick,
                selectionProgressState = rememberFolderSelectionProgress(isSelected),
                onPressChange = null,
                usesScatterRow = false,
                baseZIndex = 0f
            )
            return
        }
        GlassPocketsFolderStyle.FANNED -> Unit
    }

    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val spec = remember(
        onyxTheme.isMaterialExpressive,
        onyxTheme.isLightTheme,
        onyxTheme.baseThemeMode,
        onyxTheme.accentColor
    ) {
        resolveFolderDeckVisualSpec(onyxTheme)
    }
    val previewVideos = folder.previewVideos
    val isThreeCol = false

    val localizedCount = pluralStringResource(R.plurals.folder_video_count, folder.videoCount, folder.videoCount)
    val subtitleText = remember(
        localizedCount,
        folder.formattedTotalSize,
        globalSettings.showFolderVideoCount,
        globalSettings.showFolderTotalSize
    ) {
        formatFolderMetaSubtitle(
            folder = folder,
            showVideoCount = globalSettings.showFolderVideoCount,
            showTotalSize = globalSettings.showFolderTotalSize,
            compactUnits = false,
            localizedVideoCountLabel = localizedCount
        )
    }

    val frontVideo = previewVideos.firstOrNull()
    val secondVideo = if (folder.videoCount >= 2) previewVideos.getOrNull(1) else null
    val thirdVideo = if (folder.videoCount >= 3) previewVideos.getOrNull(2) else null

    val cardHeight = 176.dp
    val outerShape = PocketOuterShapeTwoCol
    val pocketLipShape = PocketLipShapeTwoCol
    val frameShape = PocketFrameShapeTwoCol

    val lipHighlightBrush = if (onyxTheme.isLightTheme) PocketLipLightBrush else PocketLipDarkBrush
    val basePocketSleeveBorderColor = when {
        onyxTheme.isLightTheme -> Color(0xFF0F172A).copy(alpha = 0.12f)
        onyxTheme.baseThemeMode == AppBaseThemeMode.AMOLED -> Color.White.copy(alpha = 0.20f)
        else -> onyxTheme.glassBorderColor
    }
    val accentColor = if (onyxTheme.isMaterialExpressive) onyxTheme.m3Primary else onyxTheme.accentColor
    val m3eEnabled = onyxTheme.isMaterialExpressive && onyxTheme.enableFolderEffects
    val m3eSeedColor = rememberCachedThumbnailSeedColor(
        video = frontVideo,
        enabled = m3eEnabled
    )
    val m3ePastels = remember(m3eSeedColor, onyxTheme, m3eEnabled, folder.bucketId, folder.name) {
        if (m3eEnabled) {
            resolveM3eFolderPastelPair(
                seedColor = m3eSeedColor,
                onyxTheme = onyxTheme,
                fallbackKey = folder.bucketId.ifBlank { folder.name }
            )
        } else null
    }
    val animatedM3ePocketBg by androidx.compose.animation.animateColorAsState(
        targetValue = when {
            isSelected -> onyxTheme.m3SecondaryContainer
            m3ePastels != null -> m3ePastels.frontSurface
            onyxTheme.isLightTheme -> onyxTheme.m3SurfaceContainerLowest
            else -> onyxTheme.m3SurfaceContainerHigh
        },
        animationSpec = androidx.compose.animation.core.tween(260),
        label = "fannedPocketM3eBg"
    )
    val m3eSubtitleColor = when {
        onyxTheme.isMaterialExpressive && isSelected -> onyxTheme.m3OnSecondaryContainer.copy(alpha = 0.82f)
        m3ePastels != null -> m3ePastels.subtitleColor
        else -> onyxTheme.m3OnSurfaceVariant
    }
    // Zero-recomposition GPU states read strictly inside graphicsLayer {} and onDrawWithContent {}
    val selectionProgressState = rememberFolderSelectionProgress(isSelected)
    val dimAlphaState = rememberUnselectedDimAlpha(isMultiSelectMode, isSelected)
    val latestIsSelected = rememberUpdatedState(isSelected)
    val isElevated by remember {
        derivedStateOf { latestIsSelected.value || selectionProgressState.value > 0.005f }
    }
    val interactionSource = remember { MutableInteractionSource() }

    // No outer rectangular box/border clipping the top half:
    // Thumbnails sit openly against the page background, burst upward/outward on select, and stay tucked in sleeve.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(cardHeight)
            .zIndex(if (isElevated) 20f else 0f)
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.ModulateAlpha
                clip = false
                val p = selectionProgressState.value
                val s = 1f + (OnyxMotion.SelectedFolderLiftScale - 1f) * p
                scaleX = s
                scaleY = s
                alpha = dimAlphaState.value
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (isMultiSelectMode) haptic.performSelectionToggleHaptic()
                    onClick()
                },
                onLongClick = if (onLongClick != null) {
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                } else null
            )
            .testTag("folder_glass_pocket_${folder.bucketId}")
    ) {
        // Default 2-column Fanned Glass Pockets (resting tops exact at 36.dp, deep bottoms tucked behind sleeve)
        // Bottom-only clipRect grants infinite top/left/right freedom with zero clipping.
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(172.dp)
                .padding(start = 6.dp, end = 6.dp, top = 36.dp)
                .graphicsLayer { clip = false }
                .drawWithContent {
                    clipRect(
                        left = -500f,
                        top = -500f,
                        right = size.width + 500f,
                        bottom = size.height
                    ) {
                        this@drawWithContent.drawContent()
                    }
                }
        ) {
            PocketDeckSlotCard(
                video = thirdVideo,
                shape = frameShape,
                spec = spec,
                isFarBack = true,
                dimAlpha = 0.20f,
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .height(118.dp)
                    .graphicsLayer {
                        clip = false
                        val p = selectionProgressState.value
                        translationX = (-20f - 12f * p).dp.toPx()
                        translationY = (-28f * p).dp.toPx()
                        rotationZ = -10.0f - 12.0f * p
                    }
            )
            PocketDeckSlotCard(
                video = secondVideo,
                shape = frameShape,
                spec = spec,
                isFarBack = false,
                dimAlpha = 0.13f,
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .height(118.dp)
                    .graphicsLayer {
                        clip = false
                        val p = selectionProgressState.value
                        translationX = (20f + 12f * p).dp.toPx()
                        translationY = (-28f * p).dp.toPx()
                        rotationZ = 10.0f + 12.0f * p
                    }
            )
            PocketPrimaryFrontCard(
                video = frontVideo,
                shape = frameShape,
                spec = spec,
                isSelected = isSelected,
                accentColor = accentColor,
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .height(126.dp)
                    .graphicsLayer {
                        clip = false
                        val p = selectionProgressState.value
                        val s = 1f + 0.06f * p
                        scaleX = s
                        scaleY = s
                        translationY = (-20f * p).dp.toPx()
                    }
            )
        }

        // Soft contact shadow right behind the pocket opening lip so cards look tucked inside the sleeve
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = if (isThreeCol) 44.dp else 58.dp)
                .height(if (isThreeCol) 12.dp else 16.dp)
                .background(if (onyxTheme.isLightTheme) PocketContactLightBrush else PocketContactDarkBrush)
        )

        // Lower Frosted Glass Pocket Sleeve
        val pureRimBrush = remember(
            onyxTheme.appUiTheme,
            onyxTheme.enableBackdropBlur,
            onyxTheme.isPureGlassActive,
            onyxTheme.isLightTheme,
            onyxTheme.baseThemeMode,
            onyxTheme.borderGlowIntensity,
            onyxTheme.accentColor
        ) {
            if (onyxTheme.isPureGlassActive && onyxTheme.enableBackdropBlur) pureGlassDirectionalRimBrush(onyxTheme) else null
        }
        val pureVeilBrush = remember(
            onyxTheme.appUiTheme,
            onyxTheme.glassStyle,
            onyxTheme.enableBackdropBlur,
            onyxTheme.isPureGlassActive,
            onyxTheme.isLightTheme,
            onyxTheme.baseThemeMode
        ) {
            if (onyxTheme.isPureGlassActive && onyxTheme.enableBackdropBlur) pureGlassFrostedVeilBrush(onyxTheme) else null
        }
        val pureLipBrush = remember(
            onyxTheme.appUiTheme,
            onyxTheme.enableBackdropBlur,
            onyxTheme.enableFolderEffects,
            onyxTheme.isPureGlassActive,
            onyxTheme.isLightTheme,
            onyxTheme.baseThemeMode,
            onyxTheme.borderGlowIntensity
        ) {
            if (onyxTheme.isPureGlassActive && onyxTheme.enableBackdropBlur && onyxTheme.enableFolderEffects) pureGlassTopLipBrush(onyxTheme) else null
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .then(
                    if (onyxTheme.isMaterialExpressive) {
                        Modifier
                            .clip(pocketLipShape)
                            .background(animatedM3ePocketBg)
                            .border(
                                width = 0.75.dp,
                                color = if (isSelected) Color.Transparent else onyxTheme.m3OutlineVariant.copy(alpha = 0.20f),
                                shape = pocketLipShape
                            )
                    } else if (onyxTheme.isPureGlassActive && pureRimBrush != null) {
                        Modifier
                            .clip(pocketLipShape)
                            .border(
                                width = 1.25.dp,
                                brush = pureRimBrush,
                                shape = pocketLipShape
                            )
                    } else if (onyxTheme.isPureGlassActive && !onyxTheme.enableBackdropBlur) {
                        Modifier
                            .clip(pocketLipShape)
                            .background(resolveSolidFallbackSurfaceColor(onyxTheme, isElevated = true))
                            .border(
                                width = 1.dp,
                                color = resolveSolidFallbackBorderColor(onyxTheme),
                                shape = pocketLipShape
                            )
                    } else if (onyxTheme.isAureoleTheme) {
                        val aureolePalette = resolveAureoleExtraColors(onyxTheme.isLightTheme)
                        val tint = aureolePalette.folderTintFor(folder.bucketId.hashCode())
                        val sleeveBase = if (onyxTheme.isLightTheme) Color(0xFFFBF9F4) else Color(0xFF1D2230)
                        Modifier
                            .clip(pocketLipShape)
                            .background(lerp(sleeveBase, tint, if (onyxTheme.isLightTheme) 0.22f else 0.16f))
                            .border(
                                width = 1.dp,
                                color = aureolePalette.staffGold.copy(alpha = if (onyxTheme.isLightTheme) 0.48f else 0.36f),
                                shape = pocketLipShape
                            )
                    } else {
                        Modifier
                            .onyxGlassSurface(
                                shape = pocketLipShape,
                                theme = onyxTheme,
                                useLiveBackdropBlur = false
                            )
                            .border(
                                width = 0.85.dp,
                                color = basePocketSleeveBorderColor,
                                shape = pocketLipShape
                            )
                    }
                )
                .drawWithCache {
                    val topCornerPx = 14.dp.toPx()
                    val botCornerPx = 20.dp.toPx()
                    val topR = CornerRadius(topCornerPx, topCornerPx)
                    val botR = CornerRadius(botCornerPx, botCornerPx)
                    val stroke = Stroke(width = 1.8.dp.toPx())
                    val borderPath = Path().apply {
                        addRoundRect(
                            RoundRect(
                                left = 0f,
                                top = 0f,
                                right = size.width,
                                bottom = size.height,
                                topLeftCornerRadius = topR,
                                topRightCornerRadius = topR,
                                bottomLeftCornerRadius = botR,
                                bottomRightCornerRadius = botR
                            )
                        )
                    }
                    onDrawWithContent {
                        drawContent()
                        val p = selectionProgressState.value
                        if (p > 0.001f) {
                            drawPath(borderPath, color = accentColor.copy(alpha = p), style = stroke)
                        }
                    }
                }
        ) {
            if (onyxTheme.isPureGlassActive && pureVeilBrush != null) {
                val isPureGlassTheme = onyxTheme.appUiTheme == AppUiTheme.PURE_GLASS
                if (onyxTheme.enableFolderEffects) {
                    PureGlassBlurredThumbnailLayer(
                        video = frontVideo,
                        fallbackTint = if (onyxTheme.isLightTheme) Color(0xFFEEF3FA) else Color(0xFF0B0E14),
                        alpha = pureGlassBleedAlpha(onyxTheme),
                        drawOpaqueBacking = !isPureGlassTheme,
                        modifier = Modifier.matchParentSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(pureVeilBrush)
                )
            }

            // Luminous top-edge specular lip highlight
            if (!onyxTheme.isMaterialExpressive && onyxTheme.enableFolderEffects && onyxTheme.enableBackdropBlur) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(1.1.dp)
                        .background(pureLipBrush ?: lipHighlightBrush)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (isThreeCol) 8.dp else 12.dp,
                        vertical = if (isThreeCol) 8.dp else 11.dp
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (!isThreeCol) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            tint = when {
                                onyxTheme.isMaterialExpressive && isSelected -> onyxTheme.m3OnSecondaryContainer
                                onyxTheme.isMaterialExpressive -> onyxTheme.m3Primary
                                isSelected -> onyxTheme.accentColor
                                else -> TextSecondary
                            },
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = folder.name,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isThreeCol) 12.sp else 14.sp,
                        color = when {
                            onyxTheme.isMaterialExpressive && isSelected -> onyxTheme.m3OnSecondaryContainer
                            onyxTheme.isMaterialExpressive -> onyxTheme.m3OnSurface
                            else -> TextPrimary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isPinned) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = OnyxPinTopIcon,
                            contentDescription = stringResource(R.string.cd_pinned),
                            tint = if (onyxTheme.isMaterialExpressive) {
                                m3eSubtitleColor.copy(alpha = 0.85f)
                            } else {
                                TextSecondary.copy(alpha = 0.78f)
                            },
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (isThreeCol) 3.dp else 5.dp))

                // 100% dedicated to count + size with zero badge competition
                Text(
                    text = subtitleText.ifEmpty { stringResource(R.string.detail_label_folder) },
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = if (isThreeCol) 9.5.sp else 11.sp,
                    color = if (onyxTheme.isMaterialExpressive) m3eSubtitleColor else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Floating top-right NEW / LAST status badges (keeps pocket bottom metadata completely uncluttered)
        FolderOverlayStatusBadges(
            folder = folder,
            globalSettings = globalSettings,
            onDarkMedia = true,
            compact = true,
            extraCompact = isThreeCol,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = if (isThreeCol) 4.dp else 6.dp, end = if (isThreeCol) 4.dp else 6.dp)
        )

        OnyxFolderOverlayCheckbox(
            visible = isMultiSelectMode,
            isSelected = isSelected,
            contentDescription = stringResource(R.string.cd_select_folder),
            accentColor = accentColor,
            compact = isThreeCol,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = if (isThreeCol) 4.dp else 6.dp, start = if (isThreeCol) 4.dp else 6.dp)
        )
    }
}

@Composable
internal fun PocketPrimaryFrontCard(
    video: VideoItem?,
    shape: RoundedCornerShape,
    spec: FolderDeckVisualSpec,
    isSelected: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(spec.cardFallbackBg)
            .border(
                width = spec.frontBorderWidth,
                color = spec.frontBorderColor,
                shape = shape
            )
    ) {
        if (video != null) {
            VideoAsyncThumbnail(
                video = video,
                targetWidthPx = 360,
                targetHeightPx = 240,
                animateFadeIn = false,
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        drawContent()
                        // Subtle top-right legibility vignette for floating status pills
                        drawRect(PocketFrontVignetteBrush)
                    }
            )
        }
    }
}

@Composable
internal fun PocketDeckSlotCard(
    video: VideoItem?,
    shape: RoundedCornerShape,
    spec: FolderDeckVisualSpec,
    isFarBack: Boolean,
    dimAlpha: Float,
    modifier: Modifier = Modifier
) {
    if (video != null) {
        val borderColor = if (isFarBack) spec.backFarBorderColor else spec.backMidBorderColor
        val dimColor = remember(dimAlpha) {
            if (dimAlpha > 0f) Color.Black.copy(alpha = dimAlpha) else Color.Unspecified
        }
        Box(
            modifier = modifier
                .clip(shape)
                .background(spec.cardFallbackBg)
                .border(0.95.dp, borderColor, shape)
        ) {
            VideoAsyncThumbnail(
                video = video,
                targetWidthPx = 240,
                targetHeightPx = 160,
                animateFadeIn = false,
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        drawContent()
                        if (dimColor != Color.Unspecified) {
                            drawRect(dimColor)
                        }
                    }
            )
        }
    } else {
        FolderGhostCardSurface(
            shape = shape,
            spec = spec,
            isFarBack = isFarBack,
            borderWidth = 0.95.dp,
            modifier = modifier
        )
    }
}


