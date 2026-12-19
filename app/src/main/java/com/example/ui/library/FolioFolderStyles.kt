package com.example.ui.library

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppBaseThemeMode
import com.example.model.FolioFolderStyle
import com.example.model.NocturneGlobalSettings
import com.example.model.VideoFolder
import com.example.model.VideoItem
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.OnyxThemeState
import com.example.ui.theme.SpaceGroteskFontFamily

// ============================================================================
// SHARED FOLIO GEOMETRY & THEME SPECS (Classic | Mini | Crystal)
// ============================================================================

@Immutable
private data class FolioGeometrySpec(
    val aspectRatio: Float,
    val tabDropDp: Float,
    val tabFlatEndFraction: Float,
    val tabShoulderEndFraction: Float,
    val backTopLeftCornerDp: Float,
    val backTopRightCornerDp: Float,
    val bottomCornerDp: Float,
    val frontLeftYFraction: Float,
    val frontRightYFraction: Float,
    val frontTopCornerDp: Float,
    val frontCurveStartFraction: Float,
    val frontCurveEndFraction: Float,
    val stackTopPaddingDp: Float,
    val cardFrontHorizontalInsetDp: Float,
    val cardCornerTopDp: Float,
    val cardCornerBottomDp: Float,
    val cardMidExtraInsetDp: Float,
    val cardMidTopStepDp: Float,
    val cardMidOffsetXDp: Float,
    val cardMidAngleDeg: Float,
    val cardBackExtraInsetDp: Float,
    val cardBackTopStepDp: Float,
    val cardBackOffsetXDp: Float,
    val cardBackAngleDeg: Float,
    val cardFrontAngleDeg: Float,
    val lipStrokeWidthDp: Float,
    val innerLipGlowWidthDp: Float,
    val outerRimWidthDp: Float,
    val shadowElevationDp: Float
)

private val FolioRegularGeometry = FolioGeometrySpec(
    aspectRatio = 1.20f,
    tabDropDp = 10f,
    tabFlatEndFraction = 0.36f,
    tabShoulderEndFraction = 0.47f,
    backTopLeftCornerDp = 13f,
    backTopRightCornerDp = 13f,
    bottomCornerDp = 16f,
    frontLeftYFraction = 0.44f,
    frontRightYFraction = 0.375f,
    frontTopCornerDp = 10f,
    frontCurveStartFraction = 0.38f,
    frontCurveEndFraction = 0.52f,
    stackTopPaddingDp = 14f,
    cardFrontHorizontalInsetDp = 6f,
    cardCornerTopDp = 8f,
    cardCornerBottomDp = 3f,
    cardMidExtraInsetDp = 1f,
    cardMidTopStepDp = 4f,
    cardMidOffsetXDp = -1.75f,
    cardMidAngleDeg = -1.3f,
    cardBackExtraInsetDp = 1.75f,
    cardBackTopStepDp = 8f,
    cardBackOffsetXDp = 2f,
    cardBackAngleDeg = 1.6f,
    cardFrontAngleDeg = 0.25f,
    lipStrokeWidthDp = 1.25f,
    innerLipGlowWidthDp = 6f,
    outerRimWidthDp = 0.75f,
    shadowElevationDp = 5f
)

private val FolioMiniGeometry = FolioGeometrySpec(
    aspectRatio = 1.14f,
    tabDropDp = 7.5f,
    tabFlatEndFraction = 0.37f,
    tabShoulderEndFraction = 0.49f,
    backTopLeftCornerDp = 10f,
    backTopRightCornerDp = 10f,
    bottomCornerDp = 12f,
    frontLeftYFraction = 0.445f,
    frontRightYFraction = 0.39f,
    frontTopCornerDp = 8f,
    frontCurveStartFraction = 0.38f,
    frontCurveEndFraction = 0.52f,
    stackTopPaddingDp = 10.5f,
    cardFrontHorizontalInsetDp = 4f,
    cardCornerTopDp = 6.5f,
    cardCornerBottomDp = 2.5f,
    cardMidExtraInsetDp = 0.75f,
    cardMidTopStepDp = 3f,
    cardMidOffsetXDp = -1.25f,
    cardMidAngleDeg = -1.3f,
    cardBackExtraInsetDp = 1.5f,
    cardBackTopStepDp = 6f,
    cardBackOffsetXDp = 1.5f,
    cardBackAngleDeg = 1.6f,
    cardFrontAngleDeg = 0.25f,
    lipStrokeWidthDp = 1f,
    innerLipGlowWidthDp = 4.5f,
    outerRimWidthDp = 0.75f,
    shadowElevationDp = 4f
)

@Immutable
private data class FolioThemeSpec(
    val backBaseColor: Color,
    val backWashOverlay: Brush,
    val backRimColor: Color,
    val frostGlowFallback: Brush,
    val frostFrontScrim: Brush,
    val frostLipSpecularBrush: Brush,
    val frostInnerLipGlowColor: Color,
    val crystalGlassWash: Brush,
    val crystalBottomVignette: Brush,
    val crystalLipSpecularBrush: Brush,
    val crystalOuterRimColor: Color,
    val crystalInnerLipGlowColor: Color,
    val crystalSheenColor: Color,
    val crystalPillSurface: Color,
    val crystalPillBorder: Color,
    val mouthInnerShadowColor: Color,
    val folderDropShadowColor: Color,
    val cardEdgeStrokeColor: Color,
    val cardBackEdgeStrokeColor: Color,
    val cardShadowColor: Color,
    val placeholderMidColor: Color,
    val placeholderFarColor: Color,
    val titleColor: Color,
    val subtitleColor: Color,
    val indicatorAccentColor: Color,
    val indicatorHaloColor: Color,
    val indicatorLastRingColor: Color,
    val isLightTheme: Boolean
)

private fun resolveFolioThemeSpec(onyxTheme: OnyxThemeState): FolioThemeSpec {
    val palette = onyxTheme.appThemePalette
    val isLight = onyxTheme.isLightTheme
    val isWireframe = palette.isWireframe
    val isAmoled = onyxTheme.baseThemeMode == AppBaseThemeMode.AMOLED
    val accent = onyxTheme.accentColor

    return if (isLight) {
        val milkyBase = onyxTheme.modalSurfaceColor.copy(alpha = 1f)
        val ambientTint = palette.themeAmbientTint.copy(alpha = 1f)
        val richBackTint = if (isWireframe) {
            Color(0xFFE5E9F0)
        } else {
            lerp(
                lerp(palette.badgeFill.copy(alpha = 1f), ambientTint, 0.40f),
                onyxTheme.primaryTextColor,
                0.08f
            )
        }
        val glowFallbackTint = lerp(milkyBase, lerp(ambientTint, accent, 0.25f), 0.28f)
        val backRim = if (isWireframe) {
            onyxTheme.primaryTextColor.copy(alpha = 0.36f)
        } else {
            lerp(palette.dockBorderColor.copy(alpha = 1f), onyxTheme.primaryTextColor, 0.16f)
                .copy(alpha = 0.56f)
        }

        FolioThemeSpec(
            backBaseColor = richBackTint,
            // ~58–66% richer tonal overlay over pre-blurred 48x48 bitmap
            backWashOverlay = Brush.verticalGradient(
                0.00f to richBackTint.copy(alpha = 0.58f),
                0.55f to richBackTint.copy(alpha = 0.62f),
                1.00f to richBackTint.copy(alpha = 0.66f)
            ),
            backRimColor = backRim,
            frostGlowFallback = Brush.verticalGradient(
                0.35f to glowFallbackTint.copy(alpha = 0.44f),
                0.76f to milkyBase.copy(alpha = 0.22f),
                1.00f to richBackTint.copy(alpha = 0.14f)
            ),
            // Milky translucent frost: 44–50% across upper/mid lip, thickening to ~76% behind text
            frostFrontScrim = Brush.verticalGradient(
                0.00f to milkyBase.copy(alpha = 0.44f),
                0.38f to milkyBase.copy(alpha = 0.46f),
                0.54f to milkyBase.copy(alpha = 0.50f),
                0.76f to milkyBase.copy(alpha = 0.66f),
                1.00f to milkyBase.copy(alpha = 0.76f)
            ),
            frostLipSpecularBrush = Brush.horizontalGradient(
                0.00f to Color.White.copy(alpha = 0.62f),
                0.22f to Color.White.copy(alpha = 0.88f),
                0.52f to Color.White.copy(alpha = 0.96f),
                0.82f to Color.White.copy(alpha = 0.86f),
                1.00f to Color.White.copy(alpha = 0.58f)
            ),
            frostInnerLipGlowColor = Color.White.copy(alpha = 0.38f),
            // Optical clear glass: ultra-light ~8–13% cool/theme wash (no heavy frost or blur)
            crystalGlassWash = Brush.verticalGradient(
                0.00f to Color.White.copy(alpha = 0.12f),
                0.42f to lerp(Color.White, ambientTint, 0.32f).copy(alpha = 0.10f),
                1.00f to lerp(Color.White, ambientTint, 0.40f).copy(alpha = 0.08f)
            ),
            crystalBottomVignette = Brush.verticalGradient(
                0.52f to Color.Transparent,
                0.84f to Color.Black.copy(alpha = 0.16f),
                1.00f to Color.Black.copy(alpha = 0.30f)
            ),
            crystalLipSpecularBrush = Brush.horizontalGradient(
                0.00f to Color.White.copy(alpha = 0.74f),
                0.24f to Color.White.copy(alpha = 0.96f),
                0.52f to Color.White.copy(alpha = 1.00f),
                0.80f to Color.White.copy(alpha = 0.94f),
                1.00f to Color.White.copy(alpha = 0.70f)
            ),
            crystalOuterRimColor = Color.White.copy(alpha = 0.72f),
            crystalInnerLipGlowColor = Color.White.copy(alpha = 0.28f),
            crystalSheenColor = Color.White.copy(alpha = 0.16f),
            crystalPillSurface = milkyBase.copy(alpha = 0.86f),
            crystalPillBorder = onyxTheme.primaryTextColor.copy(alpha = 0.12f),
            mouthInnerShadowColor = Color.Black.copy(alpha = 0.09f),
            folderDropShadowColor = Color.Black.copy(alpha = 0.15f),
            cardEdgeStrokeColor = Color.White.copy(alpha = 0.88f),
            cardBackEdgeStrokeColor = Color.White.copy(alpha = 0.66f),
            cardShadowColor = Color.Black.copy(alpha = 0.20f),
            placeholderMidColor = lerp(richBackTint, onyxTheme.primaryTextColor, 0.06f),
            placeholderFarColor = lerp(richBackTint, onyxTheme.primaryTextColor, 0.12f),
            titleColor = onyxTheme.primaryTextColor,
            subtitleColor = onyxTheme.secondaryTextColor,
            indicatorAccentColor = if (isWireframe) onyxTheme.primaryTextColor else accent,
            indicatorHaloColor = milkyBase.copy(alpha = 0.90f),
            indicatorLastRingColor = onyxTheme.primaryTextColor.copy(alpha = 0.72f),
            isLightTheme = true
        )
    } else {
        val smokedBase = when {
            isWireframe -> Color(0xFF0E1015)
            isAmoled -> Color(0xFF0C0F16)
            else -> lerp(palette.surfaceCard.copy(alpha = 1f), Color(0xFF090B10), 0.24f)
        }
        val ambientTint = palette.themeAmbientTint.copy(alpha = 1f)
        val richBackTint = when {
            isWireframe -> Color(0xFF1A1E28)
            isAmoled -> lerp(Color(0xFF202431), ambientTint, 0.24f)
            else -> lerp(palette.surfaceElevated.copy(alpha = 1f), Color.White, 0.08f)
                .let { lerp(it, ambientTint, 0.22f) }
        }
        val glowFallbackTint = lerp(smokedBase, ambientTint, 0.44f)
        val backRim = Color.White.copy(alpha = if (isWireframe) 0.34f else 0.24f)
        val pillBaseDark = when {
            isWireframe -> Color(0xFF101319)
            isAmoled -> Color(0xFF11141C)
            else -> lerp(palette.surfaceElevated.copy(alpha = 1f), Color(0xFF080A0F), 0.35f)
        }

        FolioThemeSpec(
            backBaseColor = richBackTint,
            // ~58–66% elevated smoked charcoal overlay over pre-blurred 48x48 bitmap
            backWashOverlay = Brush.verticalGradient(
                0.00f to richBackTint.copy(alpha = 0.58f),
                0.55f to richBackTint.copy(alpha = 0.62f),
                1.00f to richBackTint.copy(alpha = 0.66f)
            ),
            backRimColor = backRim,
            frostGlowFallback = Brush.verticalGradient(
                0.35f to glowFallbackTint.copy(alpha = 0.46f),
                0.76f to smokedBase.copy(alpha = 0.20f),
                1.00f to richBackTint.copy(alpha = 0.14f)
            ),
            // Smoked translucent glass: 46–52% across upper/mid lip, thickening to ~80% behind white text
            frostFrontScrim = Brush.verticalGradient(
                0.00f to smokedBase.copy(alpha = 0.46f),
                0.38f to smokedBase.copy(alpha = 0.48f),
                0.54f to smokedBase.copy(alpha = 0.52f),
                0.76f to smokedBase.copy(alpha = 0.68f),
                1.00f to smokedBase.copy(alpha = 0.80f)
            ),
            frostLipSpecularBrush = Brush.horizontalGradient(
                0.00f to Color.White.copy(alpha = 0.20f),
                0.22f to Color.White.copy(alpha = 0.40f),
                0.52f to Color.White.copy(alpha = if (isWireframe) 0.50f else 0.44f),
                0.82f to Color.White.copy(alpha = 0.38f),
                1.00f to Color.White.copy(alpha = 0.18f)
            ),
            frostInnerLipGlowColor = Color.White.copy(alpha = 0.16f),
            // Optical clear glass: ultra-light ~9–13% cool/theme wash (keeps video art crisp and vivid)
            crystalGlassWash = Brush.verticalGradient(
                0.00f to Color.White.copy(alpha = 0.12f),
                0.42f to lerp(Color.White, ambientTint, 0.35f).copy(alpha = 0.08f),
                1.00f to Color(0xFF0A0D14).copy(alpha = 0.12f)
            ),
            crystalBottomVignette = Brush.verticalGradient(
                0.52f to Color.Transparent,
                0.82f to Color.Black.copy(alpha = 0.24f),
                1.00f to Color.Black.copy(alpha = 0.42f)
            ),
            crystalLipSpecularBrush = Brush.horizontalGradient(
                0.00f to Color.White.copy(alpha = 0.38f),
                0.24f to Color.White.copy(alpha = 0.72f),
                0.52f to Color.White.copy(alpha = if (isWireframe) 0.82f else 0.76f),
                0.80f to Color.White.copy(alpha = 0.68f),
                1.00f to Color.White.copy(alpha = 0.34f)
            ),
            crystalOuterRimColor = Color.White.copy(alpha = if (isWireframe) 0.46f else 0.36f),
            crystalInnerLipGlowColor = Color.White.copy(alpha = 0.16f),
            crystalSheenColor = Color.White.copy(alpha = 0.12f),
            crystalPillSurface = pillBaseDark.copy(alpha = 0.84f),
            crystalPillBorder = Color.White.copy(alpha = if (isWireframe) 0.28f else 0.18f),
            mouthInnerShadowColor = Color.Black.copy(alpha = 0.26f),
            folderDropShadowColor = Color.Black.copy(alpha = 0.48f),
            cardEdgeStrokeColor = Color.White.copy(alpha = 0.48f),
            cardBackEdgeStrokeColor = Color.White.copy(alpha = 0.28f),
            cardShadowColor = Color.Black.copy(alpha = 0.44f),
            placeholderMidColor = lerp(richBackTint, Color.White, 0.05f),
            placeholderFarColor = lerp(richBackTint, Color.White, 0.01f),
            titleColor = Color(0xFFF6F7FB),
            subtitleColor = Color(0xFFC2C7D4),
            indicatorAccentColor = accent,
            indicatorHaloColor = Color.Black.copy(alpha = 0.55f),
            indicatorLastRingColor = Color.White.copy(alpha = 0.76f),
            isLightTheme = false
        )
    }
}

private fun Path.buildFolioBackTabPath(size: Size, density: Density, geo: FolioGeometrySpec) {
    val w = size.width
    val h = size.height
    val tabDrop = with(density) { geo.tabDropDp.dp.toPx() }.coerceAtMost(h * 0.13f)
    val rLeft = with(density) { geo.backTopLeftCornerDp.dp.toPx() }.coerceAtMost(w * 0.17f)
    val rRight = with(density) { geo.backTopRightCornerDp.dp.toPx() }.coerceAtMost(w * 0.17f)
    val rBot = with(density) { geo.bottomCornerDp.dp.toPx() }.coerceAtMost(h * 0.25f)
    val tabFlatEnd = (w * geo.tabFlatEndFraction).coerceAtLeast(rLeft + 2f)
    val shoulderEnd = (w * geo.tabShoulderEndFraction).coerceAtMost(w - rRight - 2f)

    moveTo(0f, rLeft)
    arcTo(
        rect = Rect(0f, 0f, rLeft * 2f, rLeft * 2f),
        startAngleDegrees = 180f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false
    )
    lineTo(tabFlatEnd, 0f)
    cubicTo(
        x1 = tabFlatEnd + (shoulderEnd - tabFlatEnd) * 0.48f,
        y1 = 0f,
        x2 = tabFlatEnd + (shoulderEnd - tabFlatEnd) * 0.52f,
        y2 = tabDrop,
        x3 = shoulderEnd,
        y3 = tabDrop
    )
    lineTo(w - rRight, tabDrop)
    arcTo(
        rect = Rect(w - rRight * 2f, tabDrop, w, tabDrop + rRight * 2f),
        startAngleDegrees = 270f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false
    )
    lineTo(w, h - rBot)
    arcTo(
        rect = Rect(w - rBot * 2f, h - rBot * 2f, w, h),
        startAngleDegrees = 0f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false
    )
    lineTo(rBot, h)
    arcTo(
        rect = Rect(0f, h - rBot * 2f, rBot * 2f, h),
        startAngleDegrees = 90f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false
    )
    close()
}

private fun Path.buildFolioFrontFlapContour(
    size: Size,
    density: Density,
    geo: FolioGeometrySpec,
    lipOnly: Boolean
) {
    val w = size.width
    val h = size.height
    val leftY = h * geo.frontLeftYFraction
    val rightY = h * geo.frontRightYFraction
    val rTop = with(density) { geo.frontTopCornerDp.dp.toPx() }.coerceAtMost(h * 0.14f)
    val rBot = with(density) { geo.bottomCornerDp.dp.toPx() }.coerceAtMost(h * 0.25f)
    val curveStartX = (w * geo.frontCurveStartFraction).coerceAtLeast(rTop + 2f)
    val curveEndX = (w * geo.frontCurveEndFraction).coerceAtMost(w - rTop - 2f)

    moveTo(0f, leftY + rTop)
    arcTo(
        rect = Rect(0f, leftY, rTop * 2f, leftY + rTop * 2f),
        startAngleDegrees = 180f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false
    )
    lineTo(curveStartX, leftY)
    cubicTo(
        x1 = curveStartX + (curveEndX - curveStartX) * 0.50f,
        y1 = leftY,
        x2 = curveStartX + (curveEndX - curveStartX) * 0.50f,
        y2 = rightY,
        x3 = curveEndX,
        y3 = rightY
    )
    lineTo(w - rTop, rightY)
    arcTo(
        rect = Rect(w - rTop * 2f, rightY, w, rightY + rTop * 2f),
        startAngleDegrees = 270f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false
    )

    if (!lipOnly) {
        lineTo(w, h - rBot)
        arcTo(
            rect = Rect(w - rBot * 2f, h - rBot * 2f, w, h),
            startAngleDegrees = 0f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )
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

@Composable
private fun FolioSheetCard(
    video: VideoItem?,
    shape: RoundedCornerShape,
    fallbackFill: Color,
    edgeStrokeColor: Color,
    dimAlpha: Float,
    shadowElevationDp: Float = 0f,
    shadowColor: Color = Color.Transparent,
    isSelected: Boolean = false,
    accentColor: Color = Color.Unspecified,
    targetWidthPx: Int = 320,
    targetHeightPx: Int = 180,
    modifier: Modifier = Modifier
) {
    val baseModifier = if (shadowElevationDp > 0f) {
        modifier.shadow(
            elevation = shadowElevationDp.dp,
            shape = shape,
            clip = false,
            ambientColor = shadowColor,
            spotColor = shadowColor
        )
    } else {
        modifier
    }
    val borderColor = if (isSelected && accentColor != Color.Unspecified) {
        accentColor
    } else {
        edgeStrokeColor
    }
    val borderWidth = if (isSelected && accentColor != Color.Unspecified) 1.5.dp else 1.dp

    Box(
        modifier = baseModifier
            .clip(shape)
            .background(fallbackFill)
    ) {
        if (video != null) {
            VideoAsyncThumbnail(
                video = video,
                targetWidthPx = targetWidthPx,
                targetHeightPx = targetHeightPx,
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        drawContent()
                        if (dimAlpha > 0f) {
                            drawRect(Color.Black.copy(alpha = dimAlpha))
                        }
                    }
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(borderWidth, borderColor, shape)
        )
    }
}

/**
 * Tiny anti-clutter indicator dots for `Mini` (3-col) Folio folders in the top-right notch.
 * Solid 6.dp accent dot for `NEW`, subtle ringed dot for `LAST`.
 */
@Composable
private fun FolioMiniIndicatorDots(
    folder: VideoFolder,
    globalSettings: NocturneGlobalSettings,
    themeSpec: FolioThemeSpec,
    modifier: Modifier = Modifier
) {
    val showNew = globalSettings.showFolderNewTag && folder.newVideoCount > 0
    val showLast = globalSettings.highlightLastMediaInFolder && folder.containsLastPlayed
    if (!showNew && !showLast) return

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier
    ) {
        if (showNew) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(themeSpec.indicatorAccentColor)
                    .border(0.75.dp, themeSpec.indicatorHaloColor, CircleShape)
            )
        }
        if (showLast) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Color.Transparent)
                    .border(1.3.dp, themeSpec.indicatorLastRingColor, CircleShape)
            )
        }
    }
}

/**
 * Entry point rendering Onyx's three signature `Folio` Home folder styles:
 * - [FolioFolderStyle.CLASSIC]: 2-column silky frosted acrylic with transparent color bleed
 * - [FolioFolderStyle.MINI]: 3-column compact frosted folio with indicator dots & count-only label
 * - [FolioFolderStyle.CRYSTAL]: 2-column optical clear-glass folio with diagonal sheen & label pill
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun OnyxFolioFolderCard(
    folder: VideoFolder,
    style: FolioFolderStyle,
    globalSettings: NocturneGlobalSettings,
    isSelected: Boolean,
    isPinned: Boolean,
    isMultiSelectMode: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?
) {
    val isMini = style == FolioFolderStyle.MINI
    val isCrystal = style == FolioFolderStyle.CRYSTAL
    val geo = if (isMini) FolioMiniGeometry else FolioRegularGeometry

    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val themeSpec = remember(
        onyxTheme.isLightTheme,
        onyxTheme.baseThemeMode,
        onyxTheme.accentColor,
        onyxTheme.modalSurfaceColor,
        onyxTheme.appThemePalette
    ) {
        resolveFolioThemeSpec(onyxTheme)
    }

    val backTabShape = remember(density, geo) {
        GenericShape { size, _ -> buildFolioBackTabPath(size, density, geo) }
    }
    val frontFlapShape = remember(density, geo) {
        GenericShape { size, _ -> buildFolioFrontFlapContour(size, density, geo, lipOnly = false) }
    }
    val sheetShape = remember(geo) {
        RoundedCornerShape(
            topStart = geo.cardCornerTopDp.dp,
            topEnd = geo.cardCornerTopDp.dp,
            bottomStart = geo.cardCornerBottomDp.dp,
            bottomEnd = geo.cardCornerBottomDp.dp
        )
    }
    val lipStrokePath = remember { Path() }
    val flapCutPath = remember { Path() }

    val previewVideos = folder.previewVideos
    val frontVideo = previewVideos.firstOrNull()
    val secondVideo = if (folder.videoCount >= 2) previewVideos.getOrNull(1) else null
    val thirdVideo = if (folder.videoCount >= 3) previewVideos.getOrNull(2) else null

    // Back wall always uses shared silky FrostedBlurCache; Crystal skips blur on the front wall
    val glowBitmap = rememberFrostedBlurredThumbnail(frontVideo)

    val subtitleText = remember(
        isMini,
        folder.videoCount,
        folder.totalSizeBytes,
        globalSettings.showFolderVideoCount,
        globalSettings.showFolderTotalSize
    ) {
        if (isMini) {
            if (globalSettings.showFolderVideoCount) {
                "${folder.videoCount} ${if (folder.videoCount == 1) "video" else "videos"}"
            } else {
                ""
            }
        } else {
            formatFolderMetaSubtitle(
                folder = folder,
                showVideoCount = globalSettings.showFolderVideoCount,
                showTotalSize = globalSettings.showFolderTotalSize,
                compactUnits = false
            )
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.975f else 1f,
        animationSpec = spring(stiffness = 620f, dampingRatio = 0.72f),
        label = "folio_press_scale"
    )
    val thumbLiftDp by animateDpAsState(
        targetValue = if (isPressed) (-2.5).dp else 0.dp,
        animationSpec = spring(stiffness = 620f, dampingRatio = 0.72f),
        label = "folio_thumb_lift"
    )

    val outerRimColor = when {
        isSelected -> onyxTheme.accentColor
        isCrystal -> themeSpec.crystalOuterRimColor
        else -> themeSpec.backRimColor
    }
    val outerRimWidth = when {
        isSelected -> 1.8.dp
        isCrystal -> 0.85.dp
        else -> geo.outerRimWidthDp.dp
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(geo.aspectRatio)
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
            .testTag("folder_folio_${folder.bucketId}")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .shadow(
                    elevation = geo.shadowElevationDp.dp,
                    shape = backTabShape,
                    clip = false,
                    ambientColor = themeSpec.folderDropShadowColor,
                    spotColor = themeSpec.folderDropShadowColor
                )
                .clip(backTabShape)
                .background(themeSpec.backBaseColor)
        ) {
            // Rich diffused back wall using shared FrostedBlurCache + theme-tinted overlay
            if (glowBitmap != null) {
                Image(
                    bitmap = glowBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Medium,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(themeSpec.backWashOverlay)
            )

            val sheetHeight = if (isCrystal) {
                maxHeight
            } else {
                // Tall enough to reach well past the S-curve lip (including press lift),
                // then cleanly clipped via ClipOp.Difference on Classic & Mini
                maxHeight * 0.54f
            }

            // Organic subtly un-uniform 3-sheet card stack
            val stackModifier = if (isCrystal) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        flapCutPath.reset()
                        flapCutPath.buildFolioFrontFlapContour(size, density, geo, lipOnly = false)
                        clipPath(path = flapCutPath, clipOp = ClipOp.Difference) {
                            this@drawWithContent.drawContent()
                        }
                    }
            }

            Box(modifier = stackModifier) {
                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(
                            top = geo.stackTopPaddingDp.dp,
                            start = geo.cardFrontHorizontalInsetDp.dp,
                            end = geo.cardFrontHorizontalInsetDp.dp
                        )
                        .graphicsLayer { translationY = thumbLiftDp.toPx() }
                ) {
                    // Sheet 3 (back): +1.6° tilt, +2.dp right, 8.dp higher than front (6.dp on Mini)
                    FolioSheetCard(
                        video = thirdVideo,
                        shape = sheetShape,
                        fallbackFill = themeSpec.placeholderFarColor,
                        edgeStrokeColor = themeSpec.cardBackEdgeStrokeColor,
                        dimAlpha = if (isCrystal) 0.24f else 0.22f,
                        targetWidthPx = if (isMini) 240 else 320,
                        targetHeightPx = if (isMini) 135 else 180,
                        modifier = Modifier
                            .padding(
                                start = geo.cardBackExtraInsetDp.dp,
                                end = geo.cardBackExtraInsetDp.dp
                            )
                            .fillMaxWidth()
                            .height(sheetHeight)
                            .graphicsLayer {
                                translationX = geo.cardBackOffsetXDp.dp.toPx()
                                rotationZ = geo.cardBackAngleDeg
                            }
                    )
                    // Sheet 2 (middle): -1.3° tilt, -1.75.dp left, 4.dp higher than front (3.dp on Mini)
                    FolioSheetCard(
                        video = secondVideo,
                        shape = sheetShape,
                        fallbackFill = themeSpec.placeholderMidColor,
                        edgeStrokeColor = themeSpec.cardBackEdgeStrokeColor,
                        dimAlpha = if (isCrystal) 0.14f else 0.12f,
                        targetWidthPx = if (isMini) 240 else 320,
                        targetHeightPx = if (isMini) 135 else 180,
                        modifier = Modifier
                            .padding(
                                top = geo.cardMidTopStepDp.dp,
                                start = geo.cardMidExtraInsetDp.dp,
                                end = geo.cardMidExtraInsetDp.dp
                            )
                            .fillMaxWidth()
                            .height(sheetHeight)
                            .graphicsLayer {
                                translationX = geo.cardMidOffsetXDp.dp.toPx()
                                rotationZ = geo.cardMidAngleDeg
                            }
                    )
                    // Sheet 1 (front): clearest & lowest, tiny 0.25° angle, 2.dp separation shadow
                    FolioSheetCard(
                        video = frontVideo,
                        shape = sheetShape,
                        fallbackFill = themeSpec.placeholderMidColor,
                        edgeStrokeColor = themeSpec.cardEdgeStrokeColor,
                        dimAlpha = 0f,
                        shadowElevationDp = 2f,
                        shadowColor = themeSpec.cardShadowColor,
                        isSelected = isSelected && !isCrystal,
                        accentColor = onyxTheme.accentColor,
                        targetWidthPx = if (isCrystal) 420 else if (isMini) 240 else 320,
                        targetHeightPx = if (isCrystal) 260 else if (isMini) 135 else 180,
                        modifier = Modifier
                            .padding(top = geo.cardBackTopStepDp.dp)
                            .fillMaxWidth()
                            .height(sheetHeight)
                            .graphicsLayer {
                                rotationZ = if (isCrystal) 0f else geo.cardFrontAngleDeg
                            }
                    )
                }
            }

            // Subtle inner shadow hugging behind the S-curve mouth lip onto the tucked cards
            Canvas(modifier = Modifier.fillMaxSize()) {
                lipStrokePath.reset()
                lipStrokePath.buildFolioFrontFlapContour(size, density, geo, lipOnly = true)
                drawPath(
                    path = lipStrokePath,
                    color = themeSpec.mouthInnerShadowColor,
                    style = Stroke(width = geo.innerLipGlowWidthDp.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Front interlocking S-curve wall
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(frontFlapShape)
            ) {
                if (isCrystal) {
                    // Subtle bottom vignette keeps pill & edge grounded without hiding vivid video art
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(themeSpec.crystalBottomVignette)
                    )
                    // Ultra-light optical clear-glass wash
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(themeSpec.crystalGlassWash)
                    )
                    // Soft diagonal specular glass sheen (~32° across upper-right face)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val sheenBrush = Brush.linearGradient(
                            0.00f to Color.Transparent,
                            0.42f to Color.Transparent,
                            0.55f to themeSpec.crystalSheenColor,
                            0.67f to Color.Transparent,
                            1.00f to Color.Transparent,
                            start = Offset(size.width * 0.12f, 0f),
                            end = Offset(size.width * 1.05f, size.height * 0.88f)
                        )
                        drawRect(brush = sheenBrush)
                    }
                    // Subtle inner lip refraction glow
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        lipStrokePath.reset()
                        lipStrokePath.buildFolioFrontFlapContour(size, density, geo, lipOnly = true)
                        drawPath(
                            path = lipStrokePath,
                            color = themeSpec.crystalInnerLipGlowColor,
                            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    // Floating compact frosted label pill anchored bottom-left for guaranteed legibility
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(themeSpec.crystalPillSurface)
                            .border(0.5.dp, themeSpec.crystalPillBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = folder.name,
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                color = themeSpec.titleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isPinned) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = OnyxPinTopIcon,
                                    contentDescription = "Pinned",
                                    tint = themeSpec.subtitleColor.copy(alpha = 0.85f),
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                        if (subtitleText.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = subtitleText,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.5.sp,
                                color = themeSpec.subtitleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    // Classic & Mini: silky pre-blurred acrylic glass wall with higher transparency
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(themeSpec.frostGlowFallback)
                    )
                    if (glowBitmap != null) {
                        Image(
                            bitmap = glowBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            filterQuality = FilterQuality.Medium,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(themeSpec.frostFrontScrim)
                    )
                    // Soft 3.dp inner frost glow just beneath the S-curve lip
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        lipStrokePath.reset()
                        lipStrokePath.buildFolioFrontFlapContour(size, density, geo, lipOnly = true)
                        drawPath(
                            path = lipStrokePath,
                            color = themeSpec.frostInnerLipGlowColor,
                            style = Stroke(
                                width = geo.innerLipGlowWidthDp.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        )
                    }

                    // Bottom-left title & metadata
                    val horizPad = if (isMini) 8.dp else 12.dp
                    val bottomPad = if (isMini) 8.dp else 11.dp
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(start = horizPad, end = horizPad, bottom = bottomPad)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = folder.name,
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = if (isMini) 12.sp else 14.5.sp,
                                color = themeSpec.titleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isPinned) {
                                Spacer(modifier = Modifier.width(if (isMini) 2.5.dp else 4.dp))
                                Icon(
                                    imageVector = OnyxPinTopIcon,
                                    contentDescription = "Pinned",
                                    tint = themeSpec.subtitleColor.copy(alpha = 0.85f),
                                    modifier = Modifier.size(if (isMini) 10.dp else 12.dp)
                                )
                            }
                        }
                        if (subtitleText.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(if (isMini) 1.dp else 2.dp))
                            Text(
                                text = subtitleText,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = if (isMini) 10.sp else 11.sp,
                                color = themeSpec.subtitleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Crisp specular highlight strictly along the S-curve top lip
            Canvas(modifier = Modifier.fillMaxSize()) {
                lipStrokePath.reset()
                lipStrokePath.buildFolioFrontFlapContour(size, density, geo, lipOnly = true)
                drawPath(
                    path = lipStrokePath,
                    brush = if (isCrystal) {
                        themeSpec.crystalLipSpecularBrush
                    } else {
                        themeSpec.frostLipSpecularBrush
                    },
                    style = Stroke(width = geo.lipStrokeWidthDp.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // Delicate outer rim (or 1.8.dp accent when selected)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = outerRimWidth,
                    color = outerRimColor,
                    shape = backTabShape
                )
        )

        // Open top-right notch badges: tiny indicator dots on Mini, compact pills on Classic & Crystal
        if (isMini) {
            FolioMiniIndicatorDots(
                folder = folder,
                globalSettings = globalSettings,
                themeSpec = themeSpec,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 1.dp, end = 6.dp)
            )
        } else {
            FolderOverlayStatusBadges(
                folder = folder,
                globalSettings = globalSettings,
                onDarkMedia = false,
                compact = true,
                extraCompact = true,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 0.dp, end = 5.dp)
            )
        }

        if (isMultiSelectMode) {
            FolderSelectionCheckboxBadge(
                isSelected = isSelected,
                compact = isMini,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(
                        top = if (isMini) 1.dp else 2.dp,
                        start = if (isMini) 3.dp else 4.dp
                    )
            )
        }
    }
}
