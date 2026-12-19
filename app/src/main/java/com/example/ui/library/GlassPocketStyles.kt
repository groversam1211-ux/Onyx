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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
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

// Matches unified Tabbed folder bottom corner radius (18.dp) so backplate and flap form one sleeve
private val TabbedFrontFlapShape = RoundedCornerShape(
    topStart = 12.dp,
    topEnd = 12.dp,
    bottomStart = 18.dp,
    bottomEnd = 18.dp
)
private val TabbedCardTopShape = RoundedCornerShape(
    topStart = 10.dp,
    topEnd = 10.dp,
    bottomStart = 4.dp,
    bottomEnd = 4.dp
)

// Smooth vertical alpha masks (BlendMode.DstIn) guarantee zero hard horizontal thumbnail cutoff
// anywhere inside the frosted glass pouch/flap — including 1-video folders and rotated side cards.
private val FrostedDeckFadeMaskBrush = Brush.verticalGradient(
    0.00f to Color.Black,
    0.56f to Color.Black,
    0.69f to Color.Black.copy(alpha = 0.50f),
    0.81f to Color.Black.copy(alpha = 0.14f),
    0.92f to Color.Transparent,
    1.00f to Color.Transparent
)

private val TabbedDeckFadeMaskBrush = Brush.verticalGradient(
    0.00f to Color.Black,
    0.49f to Color.Black,
    0.62f to Color.Black.copy(alpha = 0.54f),
    0.78f to Color.Black.copy(alpha = 0.16f),
    0.92f to Color.Transparent,
    1.00f to Color.Transparent
)

@Immutable
private data class FrostedPocketThemeSpec(
    val frostScrimBrush: Brush,
    val specularBorderBrush: Brush,
    val topLipHighlightBrush: Brush,
    val topLipRimBrush: Brush,
    val ambientFallbackBrush: Brush,
    val bleedAlpha: Float,
    val backplateFill: Color,
    val backplateBorderColor: Color,
    val pocketMouthShadowBrush: Brush,
    val titleColor: Color,
    val subtitleColor: Color,
    val cardRimHighlight: Color
)

private fun resolveFrostedPocketThemeSpec(onyxTheme: OnyxThemeState): FrostedPocketThemeSpec {
    val palette = onyxTheme.appThemePalette
    val isLight = onyxTheme.isLightTheme
    val isWireframe = palette.isWireframe
    val isAmoled = onyxTheme.baseThemeMode == AppBaseThemeMode.AMOLED
    val accent = onyxTheme.accentColor

    return if (isLight) {
        val milkyBase = onyxTheme.modalSurfaceColor.copy(alpha = 1f)
        val warmNeutralBase = palette.badgeFill.copy(alpha = 1f)
        val ambientTint = palette.themeAmbientTint.copy(alpha = 1f)
        val tintFallback = lerp(milkyBase, lerp(ambientTint, accent, 0.25f), 0.16f)
        // Theme-cohesive backplate derived strictly from active theme tonal surface palette
        // (warm sandy on Warm Cream, soft rose on Blush/Dynamic Cinema, sage/sky on Sage/Blue)
        val cohesiveBackplate = if (isWireframe) {
            Color(0xFFF3F4F7)
        } else {
            lerp(warmNeutralBase, ambientTint, 0.26f)
        }
        val cohesiveBorder = if (isWireframe) {
            onyxTheme.primaryTextColor.copy(alpha = 0.34f)
        } else {
            lerp(palette.dockBorderColor.copy(alpha = 1f), onyxTheme.primaryTextColor, 0.12f)
                .copy(alpha = 0.85f)
        }
        val shadowTint = lerp(Color(0xFF141210), ambientTint, 0.18f)

        FrostedPocketThemeSpec(
            frostScrimBrush = Brush.verticalGradient(
                0.00f to milkyBase.copy(alpha = 0.72f),
                0.38f to milkyBase.copy(alpha = 0.87f),
                0.76f to milkyBase.copy(alpha = 0.94f),
                1.00f to milkyBase.copy(alpha = 0.96f)
            ),
            specularBorderBrush = Brush.verticalGradient(
                0.00f to Color.White.copy(alpha = 0.94f),
                0.36f to Color.White.copy(alpha = 0.52f),
                1.00f to cohesiveBorder.copy(alpha = 0.75f)
            ),
            topLipHighlightBrush = Brush.horizontalGradient(
                0.00f to Color.Transparent,
                0.14f to Color.White.copy(alpha = 0.84f),
                0.50f to Color.White.copy(alpha = 0.98f),
                0.86f to Color.White.copy(alpha = 0.84f),
                1.00f to Color.Transparent
            ),
            topLipRimBrush = Brush.verticalGradient(
                0.00f to Color.White.copy(alpha = 0.96f),
                0.14f to Color.White.copy(alpha = 0.65f),
                0.32f to Color.Transparent
            ),
            ambientFallbackBrush = Brush.verticalGradient(
                0.00f to tintFallback.copy(alpha = 0.30f),
                0.58f to Color.Transparent
            ),
            bleedAlpha = 0.30f,
            backplateFill = cohesiveBackplate,
            backplateBorderColor = cohesiveBorder,
            pocketMouthShadowBrush = Brush.verticalGradient(
                0.00f to Color.Transparent,
                1.00f to shadowTint.copy(alpha = 0.12f)
            ),
            titleColor = onyxTheme.primaryTextColor,
            subtitleColor = onyxTheme.secondaryTextColor,
            cardRimHighlight = Color.White.copy(alpha = 0.82f)
        )
    } else {
        val baseDark = when {
            isWireframe -> Color(0xFF0E1015)
            isAmoled -> Color(0xFF0B0D12)
            else -> lerp(palette.surfaceCard.copy(alpha = 1f), Color(0xFF090B10), 0.28f)
        }
        val ambientTint = palette.themeAmbientTint.copy(alpha = 1f)
        val tintFallback = lerp(baseDark, ambientTint, 0.34f)
        val cohesiveBackplate = when {
            isWireframe -> Color(0xFF14171E)
            isAmoled -> lerp(Color(0xFF171A22), ambientTint, 0.22f)
            else -> lerp(palette.surfaceElevated.copy(alpha = 1f), ambientTint, 0.22f)
                .let { lerp(it, Color.White, 0.045f) }
        }
        val cohesiveBorder = if (isWireframe) {
            Color.White.copy(alpha = 0.28f)
        } else {
            lerp(palette.dockBorderColor.copy(alpha = 1f), Color.White, 0.16f)
                .copy(alpha = 0.24f)
        }

        FrostedPocketThemeSpec(
            frostScrimBrush = Brush.verticalGradient(
                0.00f to baseDark.copy(alpha = 0.68f),
                0.40f to baseDark.copy(alpha = 0.84f),
                0.78f to baseDark.copy(alpha = 0.92f),
                1.00f to baseDark.copy(alpha = 0.95f)
            ),
            specularBorderBrush = Brush.verticalGradient(
                0.00f to Color.White.copy(alpha = if (isWireframe) 0.46f else 0.38f),
                0.38f to Color.White.copy(alpha = if (isWireframe) 0.22f else 0.16f),
                1.00f to Color.White.copy(alpha = if (isWireframe) 0.14f else 0.08f)
            ),
            topLipHighlightBrush = Brush.horizontalGradient(
                0.00f to Color.Transparent,
                0.14f to Color.White.copy(alpha = 0.40f),
                0.50f to Color.White.copy(alpha = if (isWireframe) 0.66f else 0.58f),
                0.86f to Color.White.copy(alpha = 0.40f),
                1.00f to Color.Transparent
            ),
            topLipRimBrush = Brush.verticalGradient(
                0.00f to Color.White.copy(alpha = if (isWireframe) 0.60f else 0.52f),
                0.14f to Color.White.copy(alpha = 0.22f),
                0.32f to Color.Transparent
            ),
            ambientFallbackBrush = Brush.verticalGradient(
                0.00f to tintFallback.copy(alpha = 0.38f),
                0.58f to Color.Transparent
            ),
            bleedAlpha = 0.36f,
            backplateFill = cohesiveBackplate,
            backplateBorderColor = cohesiveBorder,
            pocketMouthShadowBrush = Brush.verticalGradient(
                0.00f to Color.Transparent,
                1.00f to Color.Black.copy(alpha = 0.36f)
            ),
            titleColor = Color(0xFFF6F7FB),
            subtitleColor = Color(0xFFB4B9C6),
            cardRimHighlight = Color.White.copy(alpha = 0.40f)
        )
    }
}

/**
 * Custom smooth notched folder backplate with a sleek compact top-left tab (~38% width)
 * rising only ~12.dp above the right shoulder with a short organic S-curve transition
 * and exact 18.dp bottom corners matching the frosted front flap.
 */
@Composable
private fun rememberNotchedFolderBackplateShape(
    tabHeightDp: Float = 12f,
    topLeftCornerDp: Float = 10f,
    topRightCornerDp: Float = 12f,
    bottomCornerDp: Float = 18f
): GenericShape {
    val density = LocalDensity.current
    return remember(density, tabHeightDp, topLeftCornerDp, topRightCornerDp, bottomCornerDp) {
        GenericShape { size, _ ->
            val w = size.width
            val h = size.height
            val tabH = with(density) { tabHeightDp.dp.toPx() }.coerceAtMost(h * 0.16f)
            val rLeft = with(density) { topLeftCornerDp.dp.toPx() }.coerceAtMost(tabH)
            val rRight = with(density) { topRightCornerDp.dp.toPx() }.coerceAtMost(h * 0.16f)
            val rBot = with(density) { bottomCornerDp.dp.toPx() }.coerceAtMost(h * 0.25f)
            val tabFlatEnd = w * 0.34f
            val shoulderEnd = w * 0.45f

            moveTo(0f, rLeft)
            // Rounded top-left tab corner
            arcTo(
                rect = Rect(0f, 0f, rLeft * 2f, rLeft * 2f),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false
            )
            // Flat top edge of tab
            lineTo(tabFlatEnd, 0f)
            // Short smooth organic S-curve shoulder into right upper edge
            cubicTo(
                x1 = tabFlatEnd + (shoulderEnd - tabFlatEnd) * 0.48f,
                y1 = 0f,
                x2 = tabFlatEnd + (shoulderEnd - tabFlatEnd) * 0.52f,
                y2 = tabH,
                x3 = shoulderEnd,
                y3 = tabH
            )
            // Right upper edge
            lineTo(w - rRight, tabH)
            // Top-right shoulder corner
            arcTo(
                rect = Rect(w - rRight * 2f, tabH, w, tabH + rRight * 2f),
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
                    .fillMaxHeight(0.62f)
                    .align(Alignment.TopCenter)
                    .graphicsLayer { alpha = spec.bleedAlpha }
            )
        }
        // Smooth progressive vertical frost scrim guaranteeing sharp text legibility in lower half
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(spec.frostScrimBrush)
        )
    }
}

/**
 * 2-Column Translucent Glass Pouch (`Frosted` style under Glass Pockets).
 * Gently fanned thumbnails (~-7° / 0° / +7°) peek out behind a color-bleed frosted sleeve,
 * faded smoothly to 0f alpha so no hard horizontal thumbnail edge ever shows through.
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
    val frostSpec = remember(
        onyxTheme.isLightTheme,
        onyxTheme.baseThemeMode,
        onyxTheme.accentColor,
        onyxTheme.modalSurfaceColor,
        onyxTheme.appThemePalette
    ) {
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
            .height(154.dp)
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
        // Offscreen compositing + DstIn vertical fade eliminates hard bottom edges behind glass.
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(112.dp)
                .padding(start = 6.dp, end = 6.dp, top = 2.dp)
                .graphicsLayer {
                    translationY = thumbLiftDp.toPx()
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = FrostedDeckFadeMaskBrush,
                        blendMode = BlendMode.DstIn
                    )
                }
        ) {
            PocketDeckSlotCard(
                video = thirdVideo,
                shape = FrostedThumbShape,
                spec = deckSpec,
                isFarBack = true,
                dimAlpha = 0.18f,
                modifier = Modifier
                    .fillMaxWidth(0.64f)
                    .height(76.dp)
                    .graphicsLayer {
                        translationX = (-17).dp.toPx()
                        translationY = (-18).dp.toPx()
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
                    .height(76.dp)
                    .graphicsLayer {
                        translationX = 17.dp.toPx()
                        translationY = (-14).dp.toPx()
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
                    .height(84.dp)
                    .graphicsLayer {
                        translationY = (-2).dp.toPx()
                    }
            )
        }

        // Subtle contact shadow tucked right behind the frosted pouch lip (y = 58..66.dp)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 88.dp)
                .height(8.dp)
                .background(frostSpec.pocketMouthShadowBrush)
        )

        // Front translucent color-bleed frosted pouch covering lower ~57% (88.dp of 154.dp)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(88.dp)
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
                Spacer(modifier = Modifier.height(3.dp))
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
 * 2-Column Unified Notched Frosted Tab Folder (`Tabbed` style under Glass Pockets).
 * Single physical folder sleeve sharing one outer contour (12.dp top-left tab, 18.dp bottom corners),
 * tight 3-card interior cavity with smooth DstIn fade, flush frosted front flap with specular
 * top lip, and theme-native NEW / LAST badges balanced inside the top-right open notch space.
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
    val frostSpec = remember(
        onyxTheme.isLightTheme,
        onyxTheme.baseThemeMode,
        onyxTheme.accentColor,
        onyxTheme.modalSurfaceColor,
        onyxTheme.appThemePalette
    ) {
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
            .height(154.dp)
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
        // Unified physical folder sleeve: backplate, tucked thumbnails, pocket shadow, flush flap,
        // and one continuous 1.dp outer tonal border all share the exact same clipped contour.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(backplateShape)
                .background(frostSpec.backplateFill)
        ) {
            // Straight stacked peeking video cards tightly tucked inside the folder cavity
            // (starts 4.dp below right shoulder y=12.dp, tight 7.dp side insets, DstIn fade to 0f).
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = 16.dp, start = 7.dp, end = 7.dp)
                    .height(92.dp)
                    .graphicsLayer {
                        translationY = thumbLiftDp.toPx()
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = TabbedDeckFadeMaskBrush,
                            blendMode = BlendMode.DstIn
                        )
                    }
            ) {
                PocketDeckSlotCard(
                    video = thirdVideo,
                    shape = TabbedCardTopShape,
                    spec = deckSpec,
                    isFarBack = true,
                    dimAlpha = 0.22f,
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .height(74.dp)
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
                        .padding(top = 8.dp)
                        .fillMaxWidth(0.89f)
                        .height(74.dp)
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
                        .padding(top = 17.dp)
                        .fillMaxWidth()
                        .height(74.dp)
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                color = frostSpec.cardRimHighlight,
                                size = Size(size.width, 0.75.dp.toPx())
                            )
                        }
                )
            }

            // Soft vertical pocket-mouth shadow (7.dp) directly behind the front flap lip (y=55..62.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 92.dp)
                    .height(7.dp)
                    .background(frostSpec.pocketMouthShadowBrush)
            )

            // Flush frosted front flap covering lower ~60% (92.dp of 154.dp) with matching 18.dp bottom corners
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(92.dp)
                    .clip(TabbedFrontFlapShape)
                    .drawWithContent {
                        drawContent()
                        // Subtle top-lip & top-shoulder specular rim fading down to transparent
                        // so it catches light like frosted acrylic without competing with the outer border
                        val outline = TabbedFrontFlapShape.createOutline(size, layoutDirection, this)
                        drawOutline(
                            outline = outline,
                            brush = frostSpec.topLipRimBrush,
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
            ) {
                PocketAmbientColorBleedLayer(
                    video = frontVideo,
                    spec = frostSpec,
                    modifier = Modifier.fillMaxSize()
                )

                // Luminous 1.dp specular highlight across the upper front flap edge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(1.dp)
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
                    Spacer(modifier = Modifier.height(3.dp))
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

        }

        // Single continuous tonal outer border binding backplate and front flap as one physical sleeve
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = if (isSelected) 1.8.dp else 1.dp,
                    color = if (isSelected) onyxTheme.accentColor else frostSpec.backplateBorderColor,
                    shape = backplateShape
                )
        )

        // Theme-native NEW / LAST badges aligned inside the top-right open notch space
        FolderOverlayStatusBadges(
            folder = folder,
            globalSettings = globalSettings,
            onDarkMedia = false,
            compact = true,
            extraCompact = true,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 0.dp, end = 6.dp)
        )

        if (isMultiSelectMode) {
            FolderSelectionCheckboxBadge(
                isSelected = isSelected,
                compact = false,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 2.dp, start = 4.dp)
            )
        }
    }
}
