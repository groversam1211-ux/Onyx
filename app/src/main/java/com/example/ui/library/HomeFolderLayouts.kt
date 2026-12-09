package com.example.ui.library

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppBaseThemeMode
import com.example.model.NocturneGlobalSettings
import com.example.model.VideoFolder
import com.example.model.VideoItem
import com.example.model.formatFileSize
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.OnyxThemeState
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.onyxGlassSurface

// ============================================================================
// HOME "DEVICE FOLDERS" VISUAL SYSTEM (Consistent 3-Layer Deck Silhouette):
// 1. Stacked Film Deck Thumbnail (Clean List Default)
// 2. Glass Pockets (2-Column Open-Top Fanned Cards tucked into Frosted Sleeve)
// 3. Cinema Cards (1-Column ~16:7 Widescreen Banners with Stepped Top Rims)
// ============================================================================

private data class FolderDeckVisualSpec(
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

private fun resolveFolderDeckVisualSpec(onyxTheme: OnyxThemeState): FolderDeckVisualSpec {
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

private fun formatFolderMetaSubtitle(
    folder: VideoFolder,
    globalSettings: NocturneGlobalSettings
): String {
    val parts = buildList {
        if (globalSettings.showFolderVideoCount) {
            add(if (folder.videoCount == 1) "1 video" else "${folder.videoCount} videos")
        }
        if (globalSettings.showFolderTotalSize) {
            add(formatFileSize(folder.totalSizeBytes))
        }
    }
    return parts.joinToString(" • ")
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
    borderWidth: Dp = 0.85.dp,
    shadowElevation: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val fillColor = if (isFarBack) spec.ghostFarFillColor else spec.ghostMidFillColor
    val borderColor = if (isFarBack) spec.ghostFarBorderColor else spec.ghostMidBorderColor
    val topSheenAlpha = if (isFarBack) 0.45f else 0.75f

    Box(
        modifier = modifier
            .then(
                if (shadowElevation > 0.dp) {
                    Modifier.shadow(elevation = shadowElevation, shape = shape)
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(fillColor)
            .background(
                Brush.verticalGradient(
                    0.0f to spec.ghostSpecularColor.copy(alpha = spec.ghostSpecularColor.alpha * topSheenAlpha),
                    0.48f to Color.Transparent,
                    1.0f to Color.Black.copy(alpha = if (isFarBack) 0.12f else 0.06f)
                )
            )
            .border(borderWidth, borderColor, shape)
    ) {
        // Subtle luminous specular edge along the top rim so the frosted sheet reads crisply in AMOLED/Dark/Light
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(0.9.dp)
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color.Transparent,
                        0.18f to spec.ghostSpecularColor,
                        0.82f to spec.ghostSpecularColor,
                        1.0f to Color.Transparent
                    )
                )
        )
    }
}

/**
 * Consistent 3-Layer Stacked Film Deck thumbnail for Device Folders (Clean List default).
 * Every folder renders the exact same 3-card depth silhouette:
 * - 3+ videos: Front thumbnail + 2 real peeking video thumbnails.
 * - 2 videos: Front thumbnail + 1 real peeking video thumbnail + 1 frosted empty glass ghost card.
 * - 1 video: Front thumbnail + 2 frosted empty glass ghost cards behind it.
 */
@Composable
fun FolderFilmDeckThumbnail(
    previewUris: List<Uri>,
    videoCount: Int,
    previewVideos: List<VideoItem> = emptyList(),
    cornerRadius: Dp = 10.dp,
    stackPeekStep: Dp = 5.5.dp,
    showFolderGlyph: Boolean = true,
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

    val frontShape = RoundedCornerShape(cornerRadius)
    val midShape = RoundedCornerShape((cornerRadius - 1.dp).coerceAtLeast(5.dp))
    val farShape = RoundedCornerShape((cornerRadius - 2.dp).coerceAtLeast(4.dp))
    val midPeek = stackPeekStep
    val totalTopStack = (stackPeekStep * 2f - 0.5.dp).coerceAtLeast(stackPeekStep)

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier
    ) {
        // Layer 3 (Back-most): ~79% width, peeking ~10.5dp above front card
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
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.80f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x36000000))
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

        // Layer 2 (Middle): ~90% width, peeking ~5.5dp above front card
        if (midVideo != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = totalTopStack - midPeek, bottom = midPeek)
                    .fillMaxWidth(0.90f)
                    .fillMaxHeight()
                    .shadow(elevation = 2.dp, shape = midShape)
                    .clip(midShape)
                    .background(spec.cardFallbackBg)
                    .border(0.95.dp, spec.backMidBorderColor, midShape)
            ) {
                VideoAsyncThumbnail(
                    video = midVideo,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.92f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x20000000))
                )
            }
        } else {
            FolderGhostCardSurface(
                shape = midShape,
                spec = spec,
                isFarBack = false,
                borderWidth = 0.95.dp,
                shadowElevation = 1.5.dp,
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
                .shadow(elevation = spec.rimShadowElevation, shape = frontShape)
                .clip(frontShape)
                .background(spec.cardFallbackBg)
                .border(
                    width = if (isSelected) 1.6.dp else spec.frontBorderWidth,
                    color = if (isSelected) onyxTheme.accentColor else spec.frontBorderColor,
                    shape = frontShape
                )
        ) {
            if (frontVideo != null) {
                VideoAsyncThumbnail(
                    video = frontVideo,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.55f to Color(0x18000000),
                                1.0f to Color(0x66000000)
                            )
                        )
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
private fun FolderSelectionCheckboxBadge(
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(Color(0xC2090B10))
            .border(
                width = 0.9.dp,
                color = if (isSelected) onyxTheme.accentColor else Color.White.copy(alpha = 0.30f),
                shape = CircleShape
            )
    ) {
        Icon(
            imageVector = if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
            contentDescription = "Select Folder",
            tint = if (isSelected) onyxTheme.accentColor else Color.White,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun FolderOverlayStatusBadges(
    folder: VideoFolder,
    globalSettings: NocturneGlobalSettings,
    onDarkMedia: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val showNew = globalSettings.showFolderNewTag && folder.newVideoCount > 0
    val showLast = globalSettings.highlightLastMediaInFolder && folder.containsLastPlayed
    if (!showNew && !showLast) return

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
    ) {
        if (showNew) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (onDarkMedia) Color(0xD410131B) else onyxTheme.badgeFillColor)
                    .border(
                        width = if (onDarkMedia) 0.8.dp else onyxTheme.badgeBorderWidth,
                        color = if (onDarkMedia) Color.White.copy(alpha = 0.28f) else onyxTheme.badgeBorderColor,
                        shape = RoundedCornerShape(6.dp)
                    )
                    .padding(horizontal = if (compact) 5.5.dp else 6.5.dp, vertical = if (compact) 2.dp else 2.5.dp)
            ) {
                Text(
                    text = "NEW",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (compact) 8.sp else 9.sp,
                    color = if (onDarkMedia) Color.White else TextPrimary
                )
            }
        }
        if (showLast) {
            val accentPillColor = if (onDarkMedia) {
                if (onyxTheme.isLightTheme) Color(0xFFF5F7FA) else onyxTheme.accentColor
            } else {
                if (onyxTheme.appThemePalette.isWireframe) TextPrimary else onyxTheme.accentColor
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        when {
                            onDarkMedia -> Color(0xCC10131B)
                            onyxTheme.appThemePalette.isWireframe -> Color.Transparent
                            else -> onyxTheme.accentColor.copy(alpha = 0.20f)
                        }
                    )
                    .border(
                        width = if (!onDarkMedia && onyxTheme.appThemePalette.isWireframe) 1.1.dp else 0.85.dp,
                        color = if (!onDarkMedia && onyxTheme.appThemePalette.isWireframe) {
                            onyxTheme.badgeBorderColor
                        } else {
                            accentPillColor.copy(alpha = 0.88f)
                        },
                        shape = RoundedCornerShape(6.dp)
                    )
                    .padding(horizontal = if (compact) 5.dp else 6.dp, vertical = if (compact) 2.dp else 2.5.dp)
            ) {
                Text(
                    text = "LAST",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (compact) 7.5.sp else 8.5.sp,
                    color = accentPillColor
                )
            }
        }
    }
}

// ============================================================================
// LAYOUT 3: GLASS POCKETS (2-Column Grid — Open-Top Fanned Cards + Frosted Sleeve)
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnyxGlassPocketFolderCard(
    folder: VideoFolder,
    globalSettings: NocturneGlobalSettings,
    isSelected: Boolean = false,
    isMultiSelectMode: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val spec = remember(onyxTheme.isLightTheme, onyxTheme.baseThemeMode, onyxTheme.accentColor) {
        resolveFolderDeckVisualSpec(onyxTheme)
    }
    val previewVideos = remember(folder.bucketId, folder.videoCount, folder.newestModifiedSec) {
        folder.previewVideos
    }
    val subtitleText = remember(folder.bucketId, folder.videoCount, folder.totalSizeBytes, globalSettings) {
        formatFolderMetaSubtitle(folder, globalSettings)
    }

    val frontVideo = previewVideos.firstOrNull()
    val secondVideo = if (folder.videoCount >= 2) previewVideos.getOrNull(1) else null
    val thirdVideo = if (folder.videoCount >= 3) previewVideos.getOrNull(2) else null

    val pocketLipShape = RoundedCornerShape(
        topStart = 14.dp,
        topEnd = 14.dp,
        bottomStart = 20.dp,
        bottomEnd = 20.dp
    )
    val frameShape = RoundedCornerShape(11.dp)

    val lipHighlightBrush = Brush.horizontalGradient(
        0.0f to Color.Transparent,
        0.16f to Color.White.copy(alpha = if (onyxTheme.isLightTheme) 0.78f else 0.34f),
        0.50f to Color.White.copy(alpha = if (onyxTheme.isLightTheme) 0.96f else 0.52f),
        0.84f to Color.White.copy(alpha = if (onyxTheme.isLightTheme) 0.78f else 0.34f),
        1.0f to Color.Transparent
    )
    val pocketSleeveBorderColor = when {
        isSelected -> onyxTheme.accentColor
        onyxTheme.isLightTheme -> Color(0xFF0F172A).copy(alpha = 0.12f)
        onyxTheme.baseThemeMode == AppBaseThemeMode.AMOLED -> Color.White.copy(alpha = 0.20f)
        else -> onyxTheme.glassBorderColor
    }

    // No outer rectangular box/border wrapping the top half:
    // Fanned thumbnails sit openly against the page background and tuck into the lower frosted sleeve.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (onLongClick != null) {
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                } else null
            )
            .testTag("folder_glass_pocket_${folder.bucketId}")
    ) {
        // Open top fan stage: Always 3 fanned cards (real video thumbnails or frosted empty glass ghosts)
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(118.dp)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            // Back-left angled card (slot 2: 3rd video or frosted ghost)
            PocketFannedSlotCard(
                video = thirdVideo,
                shape = frameShape,
                spec = spec,
                isFarBack = true,
                dimAlpha = 0.20f,
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .height(78.dp)
                    .offset(x = (-20).dp, y = 0.dp)
                    .graphicsLayer { rotationZ = -10.0f }
            )

            // Back-right angled card (slot 1: 2nd video or frosted ghost)
            PocketFannedSlotCard(
                video = secondVideo,
                shape = frameShape,
                spec = spec,
                isFarBack = false,
                dimAlpha = 0.13f,
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .height(78.dp)
                    .offset(x = 20.dp, y = 0.dp)
                    .graphicsLayer { rotationZ = 10.0f }
            )

            // Front centered primary card tucking cleanly into the glass pocket sleeve
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .height(88.dp)
                    .offset(y = 10.dp)
                    .shadow(elevation = 6.dp, shape = frameShape)
                    .clip(frameShape)
                    .background(spec.cardFallbackBg)
                    .border(
                        width = if (isSelected) 1.6.dp else spec.frontBorderWidth,
                        color = if (isSelected) onyxTheme.accentColor else spec.frontBorderColor,
                        shape = frameShape
                    )
            ) {
                if (frontVideo != null) {
                    VideoAsyncThumbnail(
                        video = frontVideo,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Subtle top-right legibility vignette for floating status pills
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color(0x30000000),
                                    0.35f to Color.Transparent,
                                    1.0f to Color(0x38000000)
                                )
                            )
                    )
                }
            }
        }

        // Soft contact shadow right behind the pocket opening lip so cards look tucked inside the sleeve
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 58.dp)
                .height(16.dp)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = if (onyxTheme.isLightTheme) 0.14f else 0.42f)
                    )
                )
        )

        // Lower Frosted Glass Pocket Sleeve
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .shadow(
                    elevation = if (onyxTheme.isLightTheme) 4.dp else 6.dp,
                    shape = pocketLipShape,
                    ambientColor = Color.Black.copy(alpha = 0.35f),
                    spotColor = Color.Black.copy(alpha = 0.35f)
                )
                .onyxGlassSurface(
                    shape = pocketLipShape,
                    theme = onyxTheme,
                    useLiveBackdropBlur = false
                )
                .border(
                    width = if (isSelected) 1.8.dp else 0.85.dp,
                    color = pocketSleeveBorderColor,
                    shape = pocketLipShape
                )
        ) {
            // Luminous top-edge specular lip highlight
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(1.1.dp)
                    .background(lipHighlightBrush)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 11.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        tint = if (isSelected) onyxTheme.accentColor else TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = folder.name,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(5.dp))

                // 100% dedicated to "X videos • Y GB" with zero badge competition or ellipsis clipping
                Text(
                    text = subtitleText.ifEmpty { "Folder" },
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = TextSecondary,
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
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 6.dp, end = 6.dp)
        )

        if (isMultiSelectMode) {
            FolderSelectionCheckboxBadge(
                isSelected = isSelected,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 6.dp, start = 6.dp)
            )
        }
    }
}

@Composable
private fun PocketFannedSlotCard(
    video: VideoItem?,
    shape: RoundedCornerShape,
    spec: FolderDeckVisualSpec,
    isFarBack: Boolean,
    dimAlpha: Float,
    modifier: Modifier = Modifier
) {
    if (video != null) {
        val borderColor = if (isFarBack) spec.backFarBorderColor else spec.backMidBorderColor
        Box(
            modifier = modifier
                .shadow(elevation = 4.dp, shape = shape)
                .clip(shape)
                .background(spec.cardFallbackBg)
                .border(0.95.dp, borderColor, shape)
        ) {
            VideoAsyncThumbnail(
                video = video,
                modifier = Modifier.fillMaxSize()
            )
            if (dimAlpha > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = dimAlpha))
                )
            }
        }
    } else {
        FolderGhostCardSurface(
            shape = shape,
            spec = spec,
            isFarBack = isFarBack,
            borderWidth = 0.95.dp,
            shadowElevation = 2.5.dp,
            modifier = modifier
        )
    }
}

// ============================================================================
// LAYOUT 4: CINEMA CARDS (1-Column ~16:7 Widescreen Banners with 3-Layer Rims)
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnyxCinemaBannerFolderCard(
    folder: VideoFolder,
    globalSettings: NocturneGlobalSettings,
    isSelected: Boolean = false,
    isMultiSelectMode: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val spec = remember(onyxTheme.isLightTheme, onyxTheme.baseThemeMode, onyxTheme.accentColor) {
        resolveFolderDeckVisualSpec(onyxTheme)
    }
    val previewVideos = remember(folder.bucketId, folder.videoCount, folder.newestModifiedSec) {
        folder.previewVideos
    }
    val subtitleText = remember(folder.bucketId, folder.videoCount, folder.totalSizeBytes, globalSettings) {
        formatFolderMetaSubtitle(folder, globalSettings)
    }

    val rimStep = 6.dp
    val frontShape = RoundedCornerShape(16.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (onLongClick != null) {
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                } else null
            )
            .testTag("folder_cinema_banner_${folder.bucketId}")
    ) {
        // Consistent 3-layer stepped top-edge rims above every banner (real frames or frosted empty ghosts)
        StackedTopBannerRims(
            previewVideos = previewVideos,
            videoCount = folder.videoCount,
            rimStep = rimStep,
            spec = spec,
            cornerRadius = 14.dp
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = rimStep * 2)
                .aspectRatio(16f / 7f)
                .shadow(elevation = 6.dp, shape = frontShape)
                .clip(frontShape)
                .background(spec.cardFallbackBg)
                .border(
                    width = if (isSelected) 1.8.dp else spec.frontBorderWidth,
                    color = if (isSelected) onyxTheme.accentColor else spec.frontBorderColor,
                    shape = frontShape
                )
        ) {
            val primaryVideo = previewVideos.firstOrNull()
            if (primaryVideo != null) {
                VideoAsyncThumbnail(
                    video = primaryVideo,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Smooth Apple TV-style readability scrim (bottom-left focus + subtle top-right pill support)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0x22000000),
                            0.38f to Color(0x3A000000),
                            1.0f to Color(0xE805070B)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color(0xA805070B),
                            0.58f to Color(0x2E05070B),
                            1.0f to Color.Transparent
                        )
                    )
            )

            if (isMultiSelectMode) {
                FolderSelectionCheckboxBadge(
                    isSelected = isSelected,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(11.dp)
                )
            }

            // Top-right corner: Sleek compact frosted NEW / LAST badges
            FolderOverlayStatusBadges(
                folder = folder,
                globalSettings = globalSettings,
                onDarkMedia = true,
                compact = true,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(11.dp)
            )

            // Bottom-left: Pure, uncluttered Apple TV-style folder title + "X videos • Y GB"
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 15.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.90f),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = folder.name,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.5.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (subtitleText.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = subtitleText,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        color = Color.White.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun StackedTopBannerRims(
    previewVideos: List<VideoItem>,
    videoCount: Int,
    rimStep: Dp,
    spec: FolderDeckVisualSpec,
    cornerRadius: Dp
) {
    val secondVideo = if (videoCount >= 2) previewVideos.getOrNull(1) else null
    val thirdVideo = if (videoCount >= 3) previewVideos.getOrNull(2) else null
    val farShape = RoundedCornerShape(topStart = (cornerRadius - 1.dp).coerceAtLeast(10.dp), topEnd = (cornerRadius - 1.dp).coerceAtLeast(10.dp))
    val midShape = RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius)

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier.fillMaxWidth()
    ) {
        // Back rim (slot 2): ~85% width, peeking ~12dp above front banner
        if (thirdVideo != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(rimStep + 18.dp)
                    .clip(farShape)
                    .background(spec.cardFallbackBg)
                    .border(0.95.dp, spec.backFarBorderColor, farShape)
            ) {
                VideoAsyncThumbnail(
                    video = thirdVideo,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.76f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x42000000))
                )
            }
        } else {
            FolderGhostCardSurface(
                shape = farShape,
                spec = spec,
                isFarBack = true,
                borderWidth = 0.95.dp,
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(rimStep + 18.dp)
            )
        }

        // Middle rim (slot 1): ~93% width, peeking ~6dp above front banner
        if (secondVideo != null) {
            Box(
                modifier = Modifier
                    .padding(top = rimStep)
                    .fillMaxWidth(0.93f)
                    .height(rimStep + 18.dp)
                    .shadow(elevation = 2.dp, shape = midShape)
                    .clip(midShape)
                    .background(spec.cardFallbackBg)
                    .border(0.95.dp, spec.backMidBorderColor, midShape)
            ) {
                VideoAsyncThumbnail(
                    video = secondVideo,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.90f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x2A000000))
                )
            }
        } else {
            FolderGhostCardSurface(
                shape = midShape,
                spec = spec,
                isFarBack = false,
                borderWidth = 0.95.dp,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .padding(top = rimStep)
                    .fillMaxWidth(0.93f)
                    .height(rimStep + 18.dp)
            )
        }
    }
}
