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
import androidx.compose.ui.graphics.graphicsLayer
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
// HOME "DEVICE FOLDERS" VISUAL SYSTEM:
// 1. Stacked Film Deck Thumbnail (Smart count-aware: 1 = single, 2 = +1, 3+ = +2)
// 2. Glass Pockets (2-Column Signature Onyx Frosted Pocket Grid)
// 3. Editorial Bento (Full-Width Hero Card + 2-Column Film Stack Grid)
// 4. Cinema Cards (1-Column ~16:7 Widescreen Banner Cards with Stacked Top Rim)
// ============================================================================

private data class FolderDeckVisualSpec(
    val frontBorderColor: Color,
    val frontBorderWidth: Dp,
    val backMidBorderColor: Color,
    val backFarBorderColor: Color,
    val cardFallbackBg: Color,
    val rimShadowElevation: Dp
)

private fun resolveFolderDeckVisualSpec(onyxTheme: OnyxThemeState): FolderDeckVisualSpec {
    return when {
        onyxTheme.isLightTheme -> FolderDeckVisualSpec(
            frontBorderColor = Color(0xFF0F172A).copy(alpha = 0.14f),
            frontBorderWidth = 0.75.dp,
            backMidBorderColor = Color(0xFF0F172A).copy(alpha = 0.11f),
            backFarBorderColor = Color(0xFF0F172A).copy(alpha = 0.08f),
            cardFallbackBg = Color(0xFFDCE1EA),
            rimShadowElevation = 3.dp
        )

        onyxTheme.baseThemeMode == AppBaseThemeMode.AMOLED -> FolderDeckVisualSpec(
            frontBorderColor = Color.White.copy(alpha = 0.24f),
            frontBorderWidth = 0.85.dp,
            backMidBorderColor = Color.White.copy(alpha = 0.16f),
            backFarBorderColor = Color.White.copy(alpha = 0.11f),
            cardFallbackBg = Color(0xFF14161D),
            rimShadowElevation = 4.dp
        )

        else -> FolderDeckVisualSpec(
            frontBorderColor = Color.White.copy(alpha = 0.18f),
            frontBorderWidth = 0.75.dp,
            backMidBorderColor = Color.White.copy(alpha = 0.12f),
            backFarBorderColor = Color.White.copy(alpha = 0.08f),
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
 * Smart count-aware Stacked Film Deck thumbnail for Device Folders.
 * - videoCount <= 1: Single clean rounded frame (no fake/empty stacked layers).
 * - videoCount == 2: 1 subtle peeking back-card behind the front frame.
 * - videoCount >= 3: 2 subtle peeking back-cards cascading behind the front frame.
 */
@Composable
fun FolderFilmDeckThumbnail(
    previewUris: List<Uri>,
    videoCount: Int,
    previewVideos: List<VideoItem> = emptyList(),
    cornerRadius: Dp = 10.dp,
    stackPeekStep: Dp = 4.dp,
    showFolderGlyph: Boolean = true,
    folderGlyphSize: Dp = 13.dp,
    isSelected: Boolean = false,
    isMultiSelectMode: Boolean = false,
    showSelectionBadgeOnCard: Boolean = false,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val spec = remember(onyxTheme.isLightTheme, onyxTheme.baseThemeMode) {
        resolveFolderDeckVisualSpec(onyxTheme)
    }
    val backLayerCount = when {
        videoCount <= 1 -> 0
        videoCount == 2 -> 1
        else -> 2
    }

    val frontVideo = previewVideos.firstOrNull()
    val midVideo = previewVideos.getOrNull(1) ?: frontVideo
    val farVideo = previewVideos.getOrNull(2) ?: midVideo

    val frontShape = RoundedCornerShape(cornerRadius)
    val midShape = RoundedCornerShape((cornerRadius - 1.dp).coerceAtLeast(5.dp))
    val farShape = RoundedCornerShape((cornerRadius - 2.dp).coerceAtLeast(4.dp))
    val totalTopStack = stackPeekStep * backLayerCount

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier
    ) {
        // Back-most card (only for 3+ videos)
        if (backLayerCount >= 2) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.84f)
                    .fillMaxHeight()
                    .padding(bottom = totalTopStack)
                    .clip(farShape)
                    .background(spec.cardFallbackBg)
                    .border(0.65.dp, spec.backFarBorderColor, farShape)
            ) {
                if (farVideo != null && previewUris.isNotEmpty()) {
                    VideoAsyncThumbnail(
                        video = farVideo,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.62f)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x52000000))
                    )
                }
            }
        }

        // Middle peeking card (for 2+ videos)
        if (backLayerCount >= 1) {
            val midTopOffset = if (backLayerCount == 2) stackPeekStep else 0.dp
            val midBottomPad = if (backLayerCount == 2) stackPeekStep else stackPeekStep
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = midTopOffset, bottom = midBottomPad)
                    .fillMaxWidth(0.92f)
                    .fillMaxHeight()
                    .shadow(elevation = 2.dp, shape = midShape)
                    .clip(midShape)
                    .background(spec.cardFallbackBg)
                    .border(0.7.dp, spec.backMidBorderColor, midShape)
            ) {
                if (midVideo != null && previewUris.isNotEmpty()) {
                    VideoAsyncThumbnail(
                        video = midVideo,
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
            }
        }

        // Front primary frame (always crisp & full width)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = totalTopStack)
                .shadow(elevation = spec.rimShadowElevation, shape = frontShape)
                .clip(frontShape)
                .background(spec.cardFallbackBg)
                .border(
                    width = if (isSelected) 1.5.dp else spec.frontBorderWidth,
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
                                0.55f to Color(0x1A000000),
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
            .background(Color(0xB8090B10))
            .border(
                width = 0.8.dp,
                color = if (isSelected) onyxTheme.accentColor else Color.White.copy(alpha = 0.28f),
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
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
    ) {
        if (showNew) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (onDarkMedia) Color(0xCC12151C) else onyxTheme.badgeFillColor)
                    .border(
                        width = if (onDarkMedia) 0.75.dp else onyxTheme.badgeBorderWidth,
                        color = if (onDarkMedia) Color.White.copy(alpha = 0.28f) else onyxTheme.badgeBorderColor,
                        shape = RoundedCornerShape(5.dp)
                    )
                    .padding(horizontal = if (compact) 5.dp else 6.dp, vertical = if (compact) 1.5.dp else 2.dp)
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
                    .clip(RoundedCornerShape(5.dp))
                    .background(
                        when {
                            onDarkMedia -> accentPillColor.copy(alpha = 0.22f)
                            onyxTheme.appThemePalette.isWireframe -> Color.Transparent
                            else -> onyxTheme.accentColor.copy(alpha = 0.20f)
                        }
                    )
                    .border(
                        width = if (!onDarkMedia && onyxTheme.appThemePalette.isWireframe) 1.1.dp else 0.75.dp,
                        color = if (!onDarkMedia && onyxTheme.appThemePalette.isWireframe) {
                            onyxTheme.badgeBorderColor
                        } else {
                            accentPillColor.copy(alpha = 0.85f)
                        },
                        shape = RoundedCornerShape(5.dp)
                    )
                    .padding(horizontal = if (compact) 4.5.dp else 5.5.dp, vertical = if (compact) 1.5.dp else 2.dp)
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
// LAYOUT 3: GLASS POCKETS (2-Column Grid — Signature Onyx Look)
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
    val spec = remember(onyxTheme.isLightTheme, onyxTheme.baseThemeMode) {
        resolveFolderDeckVisualSpec(onyxTheme)
    }
    val previewVideos = remember(folder.bucketId, folder.videoCount, folder.newestModifiedSec) {
        folder.previewVideos
    }
    val subtitleText = remember(folder.bucketId, folder.videoCount, folder.totalSizeBytes, globalSettings) {
        formatFolderMetaSubtitle(folder, globalSettings)
    }

    val outerShape = RoundedCornerShape(20.dp)
    val pocketLipShape = RoundedCornerShape(
        topStart = 15.dp,
        topEnd = 15.dp,
        bottomStart = 20.dp,
        bottomEnd = 20.dp
    )
    val frameShape = RoundedCornerShape(11.dp)

    val pocketWellBg = when {
        onyxTheme.isLightTheme -> onyxTheme.glassElevatedColor.copy(alpha = 0.72f)
        onyxTheme.baseThemeMode == AppBaseThemeMode.AMOLED -> Color(0xFF0A0C10)
        else -> onyxTheme.glassSurfaceColor.copy(alpha = 0.55f)
    }
    val outerBorderColor = when {
        isSelected -> onyxTheme.accentColor
        onyxTheme.isLightTheme -> Color(0xFF0F172A).copy(alpha = 0.10f)
        onyxTheme.baseThemeMode == AppBaseThemeMode.AMOLED -> Color.White.copy(alpha = 0.18f)
        else -> onyxTheme.glassBorderColor
    }
    val lipHighlightBrush = Brush.horizontalGradient(
        0.0f to Color.Transparent,
        0.18f to Color.White.copy(alpha = if (onyxTheme.isLightTheme) 0.75f else 0.30f),
        0.50f to Color.White.copy(alpha = if (onyxTheme.isLightTheme) 0.92f else 0.44f),
        0.82f to Color.White.copy(alpha = if (onyxTheme.isLightTheme) 0.75f else 0.30f),
        1.0f to Color.Transparent
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(178.dp)
            .clip(outerShape)
            .background(pocketWellBg)
            .border(
                width = if (isSelected) 1.8.dp else onyxTheme.glassBorderWidth,
                color = outerBorderColor,
                shape = outerShape
            )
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
        // Subtle ambient sheen inside top pocket well
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = if (onyxTheme.isLightTheme) 0.24f else 0.04f),
                        1.0f to Color.Transparent
                    )
                )
        )

        // Top opening: Real video frames peeking & fanning out of the glass pocket
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            val frontVideo = previewVideos.firstOrNull()
            val secondVideo = previewVideos.getOrNull(1) ?: frontVideo
            val thirdVideo = previewVideos.getOrNull(2) ?: secondVideo

            when {
                folder.videoCount <= 1 -> {
                    // Single crisp centered frame
                    PocketThumbnailFrame(
                        video = frontVideo,
                        shape = frameShape,
                        borderColor = spec.frontBorderColor,
                        fallbackBg = spec.cardFallbackBg,
                        dimAlpha = 0f,
                        modifier = Modifier
                            .fillMaxWidth(0.84f)
                            .height(86.dp)
                            .offset(y = 8.dp)
                    )
                }

                folder.videoCount == 2 -> {
                    // 2 gently fanned frames
                    PocketThumbnailFrame(
                        video = secondVideo,
                        shape = frameShape,
                        borderColor = spec.backMidBorderColor,
                        fallbackBg = spec.cardFallbackBg,
                        dimAlpha = 0.26f,
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .height(80.dp)
                            .offset(x = (-9).dp, y = 2.dp)
                            .graphicsLayer { rotationZ = -5.5f }
                    )
                    PocketThumbnailFrame(
                        video = frontVideo,
                        shape = frameShape,
                        borderColor = spec.frontBorderColor,
                        fallbackBg = spec.cardFallbackBg,
                        dimAlpha = 0f,
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
                            .height(84.dp)
                            .offset(x = 8.dp, y = 10.dp)
                            .graphicsLayer { rotationZ = 2.8f }
                    )
                }

                else -> {
                    // 3 gently fanned frames peeking cleanly above the frosted lip
                    PocketThumbnailFrame(
                        video = thirdVideo,
                        shape = frameShape,
                        borderColor = spec.backFarBorderColor,
                        fallbackBg = spec.cardFallbackBg,
                        dimAlpha = 0.34f,
                        modifier = Modifier
                            .fillMaxWidth(0.68f)
                            .height(74.dp)
                            .offset(x = (-18).dp, y = 2.dp)
                            .graphicsLayer { rotationZ = -8.5f }
                    )
                    PocketThumbnailFrame(
                        video = secondVideo,
                        shape = frameShape,
                        borderColor = spec.backMidBorderColor,
                        fallbackBg = spec.cardFallbackBg,
                        dimAlpha = 0.24f,
                        modifier = Modifier
                            .fillMaxWidth(0.68f)
                            .height(74.dp)
                            .offset(x = 18.dp, y = 2.dp)
                            .graphicsLayer { rotationZ = 8.5f }
                    )
                    PocketThumbnailFrame(
                        video = frontVideo,
                        shape = frameShape,
                        borderColor = spec.frontBorderColor,
                        fallbackBg = spec.cardFallbackBg,
                        dimAlpha = 0f,
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
                            .height(84.dp)
                            .offset(y = 11.dp)
                    )
                }
            }
        }

        // Front Frosted Glass Pocket Sleeve overlapping lower half of fanned thumbnails
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onyxGlassSurface(
                    shape = pocketLipShape,
                    theme = onyxTheme,
                    useLiveBackdropBlur = false
                )
        ) {
            // Subtle specular glass rim across the pocket opening lip
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(1.dp)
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

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = subtitleText.ifEmpty { "Folder" },
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.5.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    FolderOverlayStatusBadges(
                        folder = folder,
                        globalSettings = globalSettings,
                        onDarkMedia = false,
                        compact = true
                    )
                }
            }
        }

        if (isMultiSelectMode) {
            FolderSelectionCheckboxBadge(
                isSelected = isSelected,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
            )
        }
    }
}

@Composable
private fun PocketThumbnailFrame(
    video: VideoItem?,
    shape: RoundedCornerShape,
    borderColor: Color,
    fallbackBg: Color,
    dimAlpha: Float,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .shadow(elevation = 4.dp, shape = shape)
            .clip(shape)
            .background(fallbackBg)
            .border(0.75.dp, borderColor, shape)
    ) {
        if (video != null) {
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
    }
}

// ============================================================================
// LAYOUT 4: EDITORIAL BENTO (Asymmetric Hero + 2-Column Film Stack Grid)
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnyxBentoHeroFolderCard(
    folder: VideoFolder,
    globalSettings: NocturneGlobalSettings,
    isSelected: Boolean = false,
    isMultiSelectMode: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val spec = remember(onyxTheme.isLightTheme, onyxTheme.baseThemeMode) {
        resolveFolderDeckVisualSpec(onyxTheme)
    }
    val previewVideos = remember(folder.bucketId, folder.videoCount, folder.newestModifiedSec) {
        folder.previewVideos
    }
    val subtitleText = remember(folder.bucketId, folder.videoCount, folder.totalSizeBytes, globalSettings) {
        formatFolderMetaSubtitle(folder, globalSettings)
    }

    val backRimCount = when {
        folder.videoCount <= 1 -> 0
        folder.videoCount == 2 -> 1
        else -> 2
    }
    val rimStep = 5.dp
    val frontShape = RoundedCornerShape(18.dp)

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
            .testTag("folder_bento_hero_${folder.bucketId}")
    ) {
        // Subtle stacked top-edge card rim(s) when folder has 2+ videos
        StackedTopBannerRims(
            previewVideos = previewVideos,
            backRimCount = backRimCount,
            rimStep = rimStep,
            spec = spec,
            cornerRadius = 16.dp
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = rimStep * backRimCount)
                .aspectRatio(16f / 8.5f)
                .shadow(elevation = 6.dp, shape = frontShape)
                .clip(frontShape)
                .background(spec.cardFallbackBg)
                .border(
                    width = if (isSelected) 1.8.dp else spec.frontBorderWidth,
                    color = if (isSelected) onyxTheme.accentColor else spec.frontBorderColor,
                    shape = frontShape
                )
        ) {
            val heroVideo = previewVideos.firstOrNull()
            if (heroVideo != null) {
                VideoAsyncThumbnail(
                    video = heroVideo,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Smooth dark editorial scrim for crisp contrast on bright or dark video frames
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0x14000000),
                            0.42f to Color(0x40000000),
                            1.0f to Color(0xE005070B)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color(0x8A05070B),
                            0.55f to Color(0x2805070B),
                            1.0f to Color.Transparent
                        )
                    )
            )

            // Top-start: Multi-select checkbox (or subtle folder icon pill when not selecting)
            if (isMultiSelectMode) {
                FolderSelectionCheckboxBadge(
                    isSelected = isSelected,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )
            }

            // Top-end: NEW / LAST status pills
            FolderOverlayStatusBadges(
                folder = folder,
                globalSettings = globalSettings,
                onDarkMedia = true,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            )

            // Bottom-left: Folder title + video count • total size
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.88f),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = folder.name,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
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
                        color = Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnyxBentoStackFolderCard(
    folder: VideoFolder,
    globalSettings: NocturneGlobalSettings,
    isSelected: Boolean = false,
    isMultiSelectMode: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val previewVideos = remember(folder.bucketId, folder.videoCount, folder.newestModifiedSec) {
        folder.previewVideos
    }
    val previewUris = remember(previewVideos) { previewVideos.map { it.uri } }
    val subtitleText = remember(folder.bucketId, folder.videoCount, folder.totalSizeBytes, globalSettings) {
        formatFolderMetaSubtitle(folder, globalSettings)
    }

    Column(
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
            .testTag("folder_bento_grid_${folder.bucketId}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10.2f)
        ) {
            FolderFilmDeckThumbnail(
                previewUris = previewUris,
                videoCount = folder.videoCount,
                previewVideos = previewVideos,
                cornerRadius = onyxTheme.thumbnailCornerRadius.coerceAtLeast(10.dp),
                stackPeekStep = 4.5.dp,
                showFolderGlyph = true,
                folderGlyphSize = 13.dp,
                isSelected = isSelected,
                isMultiSelectMode = isMultiSelectMode,
                showSelectionBadgeOnCard = true,
                modifier = Modifier.fillMaxSize()
            )

            FolderOverlayStatusBadges(
                folder = folder,
                globalSettings = globalSettings,
                onDarkMedia = true,
                compact = true,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(
                        top = when {
                            folder.videoCount <= 1 -> 6.dp
                            folder.videoCount == 2 -> 10.5.dp
                            else -> 15.dp
                        },
                        end = 6.dp
                    )
            )
        }

        Spacer(modifier = Modifier.height(7.dp))

        Text(
            text = folder.name,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitleText.isNotEmpty()) {
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = subtitleText,
                fontSize = 11.5.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ============================================================================
// LAYOUT 5: CINEMA CARDS (1-Column ~16:7 Widescreen Banners with Stacked Rim)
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
    val spec = remember(onyxTheme.isLightTheme, onyxTheme.baseThemeMode) {
        resolveFolderDeckVisualSpec(onyxTheme)
    }
    val previewVideos = remember(folder.bucketId, folder.videoCount, folder.newestModifiedSec) {
        folder.previewVideos
    }
    val subtitleText = remember(folder.bucketId, folder.videoCount, folder.totalSizeBytes, globalSettings) {
        formatFolderMetaSubtitle(folder, globalSettings)
    }

    val backRimCount = when {
        folder.videoCount <= 1 -> 0
        folder.videoCount == 2 -> 1
        else -> 2
    }
    val rimStep = 4.5.dp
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
        // Subtle stacked top-edge card rim(s) peeking above the top border for 2+ videos
        StackedTopBannerRims(
            previewVideos = previewVideos,
            backRimCount = backRimCount,
            rimStep = rimStep,
            spec = spec,
            cornerRadius = 14.dp
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = rimStep * backRimCount)
                .aspectRatio(16f / 7f)
                .shadow(elevation = 5.dp, shape = frontShape)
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

            // Smooth bottom + left dark cinema gradient scrim
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0x10000000),
                            0.40f to Color(0x42000000),
                            1.0f to Color(0xE605070B)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color(0xA605070B),
                            0.60f to Color(0x3005070B),
                            1.0f to Color.Transparent
                        )
                    )
            )

            if (isMultiSelectMode) {
                FolderSelectionCheckboxBadge(
                    isSelected = isSelected,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )
            }

            // Bottom-left: Folder title + X videos • Y GB + NEW / LAST pills
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.88f),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = folder.name,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    FolderOverlayStatusBadges(
                        folder = folder,
                        globalSettings = globalSettings,
                        onDarkMedia = true,
                        compact = true
                    )
                }

                if (subtitleText.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.5.dp))
                    Text(
                        text = subtitleText,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.80f),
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
    backRimCount: Int,
    rimStep: Dp,
    spec: FolderDeckVisualSpec,
    cornerRadius: Dp
) {
    if (backRimCount <= 0) return

    val secondVideo = previewVideos.getOrNull(1) ?: previewVideos.firstOrNull()
    val thirdVideo = previewVideos.getOrNull(2) ?: secondVideo
    val farShape = RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius)
    val midShape = RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius)

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (backRimCount >= 2) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .height(rimStep + 14.dp)
                    .clip(farShape)
                    .background(spec.cardFallbackBg)
                    .border(0.7.dp, spec.backFarBorderColor, farShape)
            ) {
                if (thirdVideo != null) {
                    VideoAsyncThumbnail(
                        video = thirdVideo,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.55f)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x66000000))
                    )
                }
            }
        }

        val midTopPad = if (backRimCount == 2) rimStep else 0.dp
        Box(
            modifier = Modifier
                .padding(top = midTopPad)
                .fillMaxWidth(0.94f)
                .height(rimStep + 14.dp)
                .clip(midShape)
                .background(spec.cardFallbackBg)
                .border(0.75.dp, spec.backMidBorderColor, midShape)
        ) {
            if (secondVideo != null) {
                VideoAsyncThumbnail(
                    video = secondVideo,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.75f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x45000000))
                )
            }
        }
    }
}
