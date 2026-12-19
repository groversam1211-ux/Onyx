package com.example.ui.library

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.OnyxThumbnailLoader
import com.example.model.AppBaseThemeMode
import com.example.model.NocturneGlobalSettings
import com.example.model.VideoFolder
import com.example.model.VideoItem
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.OnyxThemeState
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Tiny 12x8 downsampled ambient bleed cache so translucent frosted pockets display real
 * thumbnail color glow stretched via GPU bilinear filtering (FilterQuality.Low) with zero
 * RenderEffect / Modifier.blur() jank across Android 7–15 at 60–144Hz.
 */
private object PocketColorBleedCache {
    private const val BLEED_W = 12
    private const val BLEED_H = 8
    private val cache = LruCache<String, ImageBitmap>(64)

    fun get(key: String): ImageBitmap? = synchronized(cache) { cache.get(key) }

    fun put(key: String, bitmap: ImageBitmap) {
        synchronized(cache) { cache.put(key, bitmap) }
    }

    fun downsample(source: ImageBitmap): ImageBitmap? {
        return runCatching {
            val src = source.asAndroidBitmap()
            if (src.isRecycled || src.width <= 0 || src.height <= 0) return null
            val scaled = Bitmap.createScaledBitmap(src, BLEED_W, BLEED_H, true)
            scaled.asImageBitmap()
        }.getOrNull()
    }
}

private val FrostedPouchShape = RoundedCornerShape(20.dp)
private val FrostedThumbShape = RoundedCornerShape(12.dp)
private val TabbedFrontFlapShape = RoundedCornerShape(
    topStart = 12.dp,
    topEnd = 12.dp,
    bottomStart = 16.dp,
    bottomEnd = 16.dp
)
private val TabbedCardTopShape = RoundedCornerShape(
    topStart = 10.dp,
    topEnd = 10.dp,
    bottomStart = 6.dp,
    bottomEnd = 6.dp
)

private val FrostedContactLightBrush = Brush.verticalGradient(
    0.0f to Color.Transparent,
    1.0f to Color.Black.copy(alpha = 0.12f)
)
private val FrostedContactDarkBrush = Brush.verticalGradient(
    0.0f to Color.Transparent,
    1.0f to Color.Black.copy(alpha = 0.36f)
)

@Immutable
private data class FrostedPocketThemeSpec(
    val frostScrimBrush: Brush,
    val specularBorderBrush: Brush,
    val topLipHighlightBrush: Brush,
    val ambientFallbackBrush: Brush,
    val bleedAlpha: Float,
    val backplateFill: Color,
    val backplateBorderColor: Color,
    val contactShadowBrush: Brush,
    val titleColor: Color,
    val subtitleColor: Color,
    val cardRimHighlight: Color
)

private fun resolveFrostedPocketThemeSpec(onyxTheme: OnyxThemeState): FrostedPocketThemeSpec {
    val isLight = onyxTheme.isLightTheme
    val isWireframe = onyxTheme.appThemePalette.isWireframe
    val isAmoled = onyxTheme.baseThemeMode == AppBaseThemeMode.AMOLED
    val accent = onyxTheme.accentColor

    return if (isLight) {
        val milkyBase = onyxTheme.modalSurfaceColor.copy(alpha = 1f)
        val tintFallback = lerp(milkyBase, accent, 0.10f)
        FrostedPocketThemeSpec(
            frostScrimBrush = Brush.verticalGradient(
                0.0f to milkyBase.copy(alpha = 0.68f),
                0.46f to milkyBase.copy(alpha = 0.85f),
                1.0f to milkyBase.copy(alpha = 0.94f)
            ),
            specularBorderBrush = Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = 0.94f),
                0.40f to Color.White.copy(alpha = 0.56f),
                1.0f to Color(0xFF0F172A).copy(alpha = 0.13f)
            ),
            topLipHighlightBrush = Brush.horizontalGradient(
                0.0f to Color.Transparent,
                0.15f to Color.White.copy(alpha = 0.85f),
                0.50f to Color.White.copy(alpha = 0.98f),
                0.85f to Color.White.copy(alpha = 0.85f),
                1.0f to Color.Transparent
            ),
            ambientFallbackBrush = Brush.verticalGradient(
                0.0f to tintFallback.copy(alpha = 0.28f),
                0.65f to Color.Transparent
            ),
            bleedAlpha = 0.36f,
            backplateFill = lerp(milkyBase, Color(0xFF0F172A), 0.065f),
            backplateBorderColor = Color(0xFF0F172A).copy(alpha = 0.11f),
            contactShadowBrush = FrostedContactLightBrush,
            titleColor = onyxTheme.primaryTextColor,
            subtitleColor = onyxTheme.secondaryTextColor,
            cardRimHighlight = Color.White.copy(alpha = 0.82f)
        )
    } else {
        val baseDark = when {
            isWireframe -> Color(0xFF0E1015)
            isAmoled -> Color(0xFF0B0D12)
            else -> lerp(onyxTheme.appThemePalette.surfaceCard.copy(alpha = 1f), Color(0xFF090B10), 0.30f)
        }
        val tintFallback = lerp(baseDark, onyxTheme.appThemePalette.themeAmbientTint.copy(alpha = 1f), 0.32f)
        FrostedPocketThemeSpec(
            frostScrimBrush = Brush.verticalGradient(
                0.0f to baseDark.copy(alpha = 0.62f),
                0.48f to baseDark.copy(alpha = 0.81f),
                1.0f to baseDark.copy(alpha = 0.90f)
            ),
            specularBorderBrush = Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = if (isWireframe) 0.44f else 0.36f),
                0.42f to Color.White.copy(alpha = if (isWireframe) 0.20f else 0.14f),
                1.0f to Color.White.copy(alpha = if (isWireframe) 0.14f else 0.07f)
            ),
            topLipHighlightBrush = Brush.horizontalGradient(
                0.0f to Color.Transparent,
                0.14f to Color.White.copy(alpha = 0.38f),
                0.50f to Color.White.copy(alpha = if (isWireframe) 0.64f else 0.56f),
                0.86f to Color.White.copy(alpha = 0.38f),
                1.0f to Color.Transparent
            ),
            ambientFallbackBrush = Brush.verticalGradient(
                0.0f to tintFallback.copy(alpha = 0.36f),
                0.65f to Color.Transparent
            ),
            bleedAlpha = 0.42f,
            backplateFill = lerp(baseDark, Color.White, if (isWireframe) 0.06f else 0.085f),
            backplateBorderColor = Color.White.copy(alpha = if (isWireframe) 0.24f else 0.15f),
            contactShadowBrush = FrostedContactDarkBrush,
            titleColor = Color(0xFFF6F7FB),
            subtitleColor = Color(0xFFB4B9C6),
            cardRimHighlight = Color.White.copy(alpha = 0.38f)
        )
    }
}

/**
 * Custom smooth notched folder backplate with a rounded top-left tab (~40% width) curving
 * organically via an S-curve shoulder into the straight right upper edge.
 */
@Composable
private fun rememberNotchedFolderBackplateShape(
    tabHeightDp: Float = 18f,
    topCornerDp: Float = 14f,
    bottomCornerDp: Float = 18f
): GenericShape {
    val density = LocalDensity.current
    return remember(density, tabHeightDp, topCornerDp, bottomCornerDp) {
        GenericShape { size, _ ->
            val w = size.width
            val h = size.height
            val tabH = with(density) { tabHeightDp.dp.toPx() }.coerceAtMost(h * 0.22f)
            val rTop = with(density) { topCornerDp.dp.toPx() }.coerceAtMost(tabH)
            val rBot = with(density) { bottomCornerDp.dp.toPx() }.coerceAtMost(h * 0.25f)
            val tabFlatEnd = w * 0.36f
            val shoulderEnd = w * 0.49f

            moveTo(0f, rTop)
            // Rounded top-left tab corner
            arcTo(
                rect = Rect(0f, 0f, rTop * 2f, rTop * 2f),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false
            )
            // Flat top edge of tab
            lineTo(tabFlatEnd, 0f)
            // Smooth organic S-curve shoulder down into the right top edge
            cubicTo(
                x1 = tabFlatEnd + (shoulderEnd - tabFlatEnd) * 0.48f,
                y1 = 0f,
                x2 = tabFlatEnd + (shoulderEnd - tabFlatEnd) * 0.52f,
                y2 = tabH,
                x3 = shoulderEnd,
                y3 = tabH
            )
            // Right upper edge
            lineTo(w - rTop, tabH)
            // Top-right corner
            arcTo(
                rect = Rect(w - rTop * 2f, tabH, w, tabH + rTop * 2f),
                startAngleDegrees = 270f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false
            )
            // Right side down to bottom-right corner
            lineTo(w, h - rBot)
            arcTo(
                rect = Rect(w - rBot * 2f, h - rBot * 2f, w, h),
                startAngleDegrees = 0f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false
            )
            // Bottom edge to bottom-left corner
            lineTo(rBot, h)
            arcTo(
                rect = Rect(0f, h - rBot * 2f, rBot * 2f, h),
                startAngleDegrees = 90f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false
            )
            close()
        }
    }
}

/**
 * GPU-friendly translucent ambient color bleed concentrated near the top lip of a frosted pouch.
 * Stretches a cached 12x8 bitmap with bilinear filtering (FilterQuality.Low) instead of live blur.
 */
@Composable
private fun PocketAmbientColorBleedLayer(
    video: VideoItem?,
    spec: FrostedPocketThemeSpec,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val thumbKey = remember(
        video?.uriString,
        video?.path,
        video?.sizeBytes,
        video?.dateModifiedSec
    ) {
        video?.let { OnyxThumbnailLoader.thumbKeyFor(it, 320, 180) }
    }
    var bleedBitmap by remember(thumbKey) {
        mutableStateOf(thumbKey?.let { PocketColorBleedCache.get(it) })
    }

    if (video != null && thumbKey != null && bleedBitmap == null) {
        LaunchedEffect(thumbKey) {
            val cachedBleed = PocketColorBleedCache.get(thumbKey)
            if (cachedBleed != null) {
                bleedBitmap = cachedBleed
                return@LaunchedEffect
            }
            val src = OnyxThumbnailLoader.getFromRamCache(thumbKey, isVault = false)
                ?: OnyxThumbnailLoader.loadThumbnail(
                    context = context,
                    video = video,
                    widthPx = 320,
                    heightPx = 180,
                    isVault = false
                )
            if (src != null) {
                val tiny = withContext(Dispatchers.Default) {
                    PocketColorBleedCache.downsample(src)
                }
                if (tiny != null) {
                    PocketColorBleedCache.put(thumbKey, tiny)
                    bleedBitmap = tiny
                }
            }
        }
    }

    Box(modifier = modifier.background(spec.ambientFallbackBrush)) {
        val bmp = bleedBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Low,
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.72f)
                    .align(Alignment.TopCenter)
                    .graphicsLayer { alpha = spec.bleedAlpha }
            )
        }
        // Smooth vertical frost scrim overlay guaranteeing crisp text legibility in lower half
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(spec.frostScrimBrush)
        )
    }
}

/**
 * 2-Column Translucent Glass Pouch (`Frosted` style under Glass Pockets).
 * Gently fanned thumbnails (~-7° / 0° / +7°) peek out behind a color-bleed frosted sleeve.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FrostedPocketFolderCard(
    folder: VideoFolder,
    globalSettings: NocturneGlobalSettings,
    isSelected: Boolean,
    isPinned: Boolean,
    isMultiSelectMode: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?
) {
    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val deckSpec = remember(onyxTheme.isLightTheme, onyxTheme.baseThemeMode, onyxTheme.accentColor) {
        resolveFolderDeckVisualSpec(onyxTheme)
    }
    val frostSpec = remember(onyxTheme.isLightTheme, onyxTheme.baseThemeMode, onyxTheme.accentColor, onyxTheme.modalSurfaceColor) {
        resolveFrostedPocketThemeSpec(onyxTheme)
    }
    val previewVideos = folder.previewVideos
    val frontVideo = previewVideos.firstOrNull()
    val secondVideo = if (folder.videoCount >= 2) previewVideos.getOrNull(1) else null
    val thirdVideo = if (folder.videoCount >= 3) previewVideos.getOrNull(2) else null

    val subtitleText = formatFolderMetaSubtitle(
        folder = folder,
        showVideoCount = globalSettings.showFolderVideoCount,
        showTotalSize = globalSettings.showFolderTotalSize,
        compactUnits = false
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.975f else 1f,
        animationSpec = spring(stiffness = 620f, dampingRatio = 0.72f),
        label = "frosted_pocket_scale"
    )
    val thumbLiftDp by animateDpAsState(
        targetValue = if (isPressed) (-3).dp else 0.dp,
        animationSpec = spring(stiffness = 620f, dampingRatio = 0.72f),
        label = "frosted_pocket_lift"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(FrostedPouchShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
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
        // Top peeking fanned thumbnail deck (-7° left, 0° center, +7° right)
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(114.dp)
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .graphicsLayer { translationY = thumbLiftDp.toPx() }
        ) {
            PocketDeckSlotCard(
                video = thirdVideo,
                shape = FrostedThumbShape,
                spec = deckSpec,
                isFarBack = true,
                dimAlpha = 0.18f,
                modifier = Modifier
                    .fillMaxWidth(0.64f)
                    .height(82.dp)
                    .graphicsLayer {
                        translationX = (-18).dp.toPx()
                        translationY = (-3).dp.toPx()
                        rotationZ = -7.0f
                    }
            )
            PocketDeckSlotCard(
                video = secondVideo,
                shape = FrostedThumbShape,
                spec = deckSpec,
                isFarBack = false,
                dimAlpha = 0.11f,
                modifier = Modifier
                    .fillMaxWidth(0.64f)
                    .height(82.dp)
                    .graphicsLayer {
                        translationX = 18.dp.toPx()
                        translationY = 1.dp.toPx()
                        rotationZ = 7.0f
                    }
            )
            PocketPrimaryFrontCard(
                video = frontVideo,
                shape = FrostedThumbShape,
                spec = deckSpec,
                isSelected = isSelected,
                accentColor = onyxTheme.accentColor,
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .height(92.dp)
                    .offset(y = 10.dp)
            )
        }

        // Soft contact shadow directly behind the frosted pouch lip
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 98.dp)
                .height(16.dp)
                .background(frostSpec.contactShadowBrush)
        )

        // Front translucent color-bleed frosted pouch covering lower ~60% (104dp of 176dp)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(104.dp)
                .clip(FrostedPouchShape)
                .then(
                    if (isSelected) {
                        Modifier.border(1.8.dp, onyxTheme.accentColor, FrostedPouchShape)
                    } else {
                        Modifier.border(1.dp, frostSpec.specularBorderBrush, FrostedPouchShape)
                    }
                )
        ) {
            PocketAmbientColorBleedLayer(
                video = frontVideo,
                spec = frostSpec,
                modifier = Modifier.fillMaxSize()
            )

            // Crisp luminous top-edge specular lip highlight
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(1.1.dp)
                    .background(frostSpec.topLipHighlightBrush)
            )

            // Title & metadata anchored cleanly in lower half of the pouch
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 13.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = folder.name,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = frostSpec.titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isPinned) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Icon(
                            imageVector = OnyxPinTopIcon,
                            contentDescription = "Pinned",
                            tint = frostSpec.subtitleColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitleText.ifEmpty { "Folder" },
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = frostSpec.subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Compact top-right NEW / LAST badges cleanly clear of title and pouch text
        FolderOverlayStatusBadges(
            folder = folder,
            globalSettings = globalSettings,
            onDarkMedia = true,
            compact = true,
            extraCompact = false,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 6.dp, end = 6.dp)
        )

        if (isMultiSelectMode) {
            FolderSelectionCheckboxBadge(
                isSelected = isSelected,
                compact = false,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 6.dp, start = 6.dp)
            )
        }
    }
}

/**
 * 2-Column Notched Frosted Tab Folder (`Tabbed` style under Glass Pockets).
 * Organic S-curve top-left tab backplate holding 3 straight stacked media sheets behind a
 * translucent color-bleed frosted front flap.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TabbedPocketFolderCard(
    folder: VideoFolder,
    globalSettings: NocturneGlobalSettings,
    isSelected: Boolean,
    isPinned: Boolean,
    isMultiSelectMode: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?
) {
    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val deckSpec = remember(onyxTheme.isLightTheme, onyxTheme.baseThemeMode, onyxTheme.accentColor) {
        resolveFolderDeckVisualSpec(onyxTheme)
    }
    val frostSpec = remember(onyxTheme.isLightTheme, onyxTheme.baseThemeMode, onyxTheme.accentColor, onyxTheme.modalSurfaceColor) {
        resolveFrostedPocketThemeSpec(onyxTheme)
    }
    val backplateShape = rememberNotchedFolderBackplateShape()
    val previewVideos = folder.previewVideos
    val frontVideo = previewVideos.firstOrNull()
    val secondVideo = if (folder.videoCount >= 2) previewVideos.getOrNull(1) else null
    val thirdVideo = if (folder.videoCount >= 3) previewVideos.getOrNull(2) else null

    val subtitleText = formatFolderMetaSubtitle(
        folder = folder,
        showVideoCount = globalSettings.showFolderVideoCount,
        showTotalSize = globalSettings.showFolderTotalSize,
        compactUnits = false
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.975f else 1f,
        animationSpec = spring(stiffness = 620f, dampingRatio = 0.72f),
        label = "tabbed_pocket_scale"
    )
    val thumbLiftDp by animateDpAsState(
        targetValue = if (isPressed) (-3).dp else 0.dp,
        animationSpec = spring(stiffness = 620f, dampingRatio = 0.72f),
        label = "tabbed_pocket_lift"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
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
        // Notched physical folder backplate with top-left S-curve tab
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(backplateShape)
                .background(frostSpec.backplateFill)
                .border(
                    width = if (isSelected) 1.5.dp else 0.9.dp,
                    color = if (isSelected) onyxTheme.accentColor else frostSpec.backplateBorderColor,
                    shape = backplateShape
                )
        )

        // Straight stacked peeking video cards tucked inside the folder cavity
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(106.dp)
                .padding(horizontal = 8.dp)
                .padding(top = 24.dp)
                .graphicsLayer { translationY = thumbLiftDp.toPx() }
        ) {
            PocketDeckSlotCard(
                video = thirdVideo,
                shape = TabbedCardTopShape,
                spec = deckSpec,
                isFarBack = true,
                dimAlpha = 0.22f,
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .height(66.dp)
                    .offset(y = (-12).dp)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            color = frostSpec.cardRimHighlight.copy(alpha = 0.45f),
                            size = Size(size.width, 0.75.dp.toPx())
                        )
                    }
            )
            PocketDeckSlotCard(
                video = secondVideo,
                shape = TabbedCardTopShape,
                spec = deckSpec,
                isFarBack = false,
                dimAlpha = 0.12f,
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .height(68.dp)
                    .offset(y = (-4).dp)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            color = frostSpec.cardRimHighlight.copy(alpha = 0.65f),
                            size = Size(size.width, 0.75.dp.toPx())
                        )
                    }
            )
            PocketPrimaryFrontCard(
                video = frontVideo,
                shape = TabbedCardTopShape,
                spec = deckSpec,
                isSelected = isSelected,
                accentColor = onyxTheme.accentColor,
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .height(72.dp)
                    .offset(y = 6.dp)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            color = frostSpec.cardRimHighlight,
                            size = Size(size.width, 0.75.dp.toPx())
                        )
                    }
            )
        }

        // Soft contact shadow along the top lip of the front flap
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 96.dp)
                .height(14.dp)
                .background(frostSpec.contactShadowBrush)
        )

        // Frosted front flap covering lower ~58% (102dp of 176dp)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(102.dp)
                .clip(TabbedFrontFlapShape)
                .then(
                    if (isSelected) {
                        Modifier.border(1.8.dp, onyxTheme.accentColor, TabbedFrontFlapShape)
                    } else {
                        Modifier.border(1.dp, frostSpec.specularBorderBrush, TabbedFrontFlapShape)
                    }
                )
        ) {
            PocketAmbientColorBleedLayer(
                video = frontVideo,
                spec = frostSpec,
                modifier = Modifier.fillMaxSize()
            )

            // Crisp luminous top-edge highlight on front flap
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(1.1.dp)
                    .background(frostSpec.topLipHighlightBrush)
            )

            // Clean left-aligned folder title & subtitle anchored at bottom-left
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 13.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = folder.name,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = frostSpec.titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isPinned) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Icon(
                            imageVector = OnyxPinTopIcon,
                            contentDescription = "Pinned",
                            tint = frostSpec.subtitleColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitleText.ifEmpty { "Folder" },
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = frostSpec.subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Compact top-right NEW / LAST status badge positioned neatly above the right folder shoulder
        FolderOverlayStatusBadges(
            folder = folder,
            globalSettings = globalSettings,
            onDarkMedia = true,
            compact = true,
            extraCompact = false,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 2.dp, end = 6.dp)
        )

        if (isMultiSelectMode) {
            FolderSelectionCheckboxBadge(
                isSelected = isSelected,
                compact = false,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 2.dp, start = 6.dp)
            )
        }
    }
}
