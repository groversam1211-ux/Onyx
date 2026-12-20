package com.example.ui.library

import android.util.LruCache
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.model.AppBaseThemeMode
import com.example.model.FolioFolderStyle
import com.example.model.VideoItem
import com.example.ui.components.OnyxFolderOverlayCheckbox
import com.example.ui.components.OnyxMotion
import com.example.ui.components.performSelectionToggleHaptic
import com.example.ui.components.rememberFolderSelectionProgress
import com.example.ui.components.rememberUnselectedDimAlpha
import com.example.ui.theme.AppThemePalette
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.OnyxThemeState
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlin.math.ceil
import kotlin.math.roundToInt

// ============================================================================
// SKIPPABLE IMMUTABLE UI MODEL (Classic | Mini | Crystal)
// ============================================================================

@Immutable
internal data class FolioCardData(
    val bucketId: String,
    val name: String,
    val subtitleText: String,
    val frontVideo: VideoItem?,
    val secondVideo: VideoItem?,
    val thirdVideo: VideoItem? = null,
    val showNew: Boolean,
    val showLast: Boolean
)

// ============================================================================
// SHARED FOLIO GEOMETRY & THEME SPECS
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
    val outerRimWidthDp: Float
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
    outerRimWidthDp = 0.75f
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
    outerRimWidthDp = 0.75f
)

private val FolioClassicGeometry = FolioGeometrySpec(
    aspectRatio = 1.20f,
    tabDropDp = 9f,
    tabFlatEndFraction = 0.36f,
    tabShoulderEndFraction = 0.47f,
    backTopLeftCornerDp = 11.5f,
    backTopRightCornerDp = 11.5f,
    bottomCornerDp = 14f,
    frontLeftYFraction = 0.44f,
    frontRightYFraction = 0.375f,
    frontTopCornerDp = 8.5f,
    frontCurveStartFraction = 0.38f,
    frontCurveEndFraction = 0.52f,
    stackTopPaddingDp = 12f,
    cardFrontHorizontalInsetDp = 5f,
    cardCornerTopDp = 7f,
    cardCornerBottomDp = 2.5f,
    cardMidExtraInsetDp = 0.85f,
    cardMidTopStepDp = 3.5f,
    cardMidOffsetXDp = -1.5f,
    cardMidAngleDeg = -1.3f,
    cardBackExtraInsetDp = 1.5f,
    cardBackTopStepDp = 7f,
    cardBackOffsetXDp = 1.75f,
    cardBackAngleDeg = 1.6f,
    cardFrontAngleDeg = 0.25f,
    lipStrokeWidthDp = 1.15f,
    innerLipGlowWidthDp = 5f,
    outerRimWidthDp = 0.75f
)

private val FolioRegularSheetShape = RoundedCornerShape(
    topStart = 8.dp,
    topEnd = 8.dp,
    bottomStart = 3.dp,
    bottomEnd = 3.dp
)

private val FolioClassicSheetShape = RoundedCornerShape(
    topStart = 7.dp,
    topEnd = 7.dp,
    bottomStart = 2.5.dp,
    bottomEnd = 2.5.dp
)

private val FolioCrystalSheetShape = RoundedCornerShape(
    topStart = 8.dp,
    topEnd = 8.dp,
    bottomStart = 16.dp,
    bottomEnd = 16.dp
)

private val FolioMiniSheetShape = RoundedCornerShape(
    topStart = 6.5.dp,
    topEnd = 6.5.dp,
    bottomStart = 2.5.dp,
    bottomEnd = 2.5.dp
)

private val FolioCrystalPillShape = RoundedCornerShape(12.dp)
private val FolioBadgePillShape = RoundedCornerShape(6.dp)
private val FolioMiniBadgePillShape = RoundedCornerShape(5.dp)
private val FolioBadgeTextStyle = TextStyle(
    platformStyle = PlatformTextStyle(includeFontPadding = false)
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
    val bottomDepthColor: Color,
    val cardEdgeStrokeColor: Color,
    val cardBackEdgeStrokeColor: Color,
    val placeholderMidColor: Color,
    val placeholderFarColor: Color,
    val titleColor: Color,
    val subtitleColor: Color,
    val indicatorAccentColor: Color,
    val indicatorHaloColor: Color,
    val indicatorLastRingColor: Color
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
            bottomDepthColor = Color.Black.copy(alpha = 0.07f),
            cardEdgeStrokeColor = Color.White.copy(alpha = 0.88f),
            cardBackEdgeStrokeColor = Color.White.copy(alpha = 0.66f),
            placeholderMidColor = lerp(richBackTint, onyxTheme.primaryTextColor, 0.06f),
            placeholderFarColor = lerp(richBackTint, onyxTheme.primaryTextColor, 0.12f),
            titleColor = onyxTheme.primaryTextColor,
            subtitleColor = onyxTheme.secondaryTextColor,
            indicatorAccentColor = if (isWireframe) onyxTheme.primaryTextColor else accent,
            indicatorHaloColor = milkyBase.copy(alpha = 0.90f),
            indicatorLastRingColor = onyxTheme.primaryTextColor.copy(alpha = 0.72f)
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
            bottomDepthColor = Color.Black.copy(alpha = 0.22f),
            cardEdgeStrokeColor = Color.White.copy(alpha = 0.48f),
            cardBackEdgeStrokeColor = Color.White.copy(alpha = 0.28f),
            placeholderMidColor = lerp(richBackTint, Color.White, 0.05f),
            placeholderFarColor = lerp(richBackTint, Color.White, 0.01f),
            titleColor = Color(0xFFF6F7FB),
            subtitleColor = Color(0xFFC2C7D4),
            indicatorAccentColor = accent,
            indicatorHaloColor = Color.Black.copy(alpha = 0.55f),
            indicatorLastRingColor = Color.White.copy(alpha = 0.76f)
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

private fun buildCanvasSheetPath(
    cardWidth: Float,
    cardHeight: Float,
    left: Float,
    top: Float,
    topCornerPx: Float,
    bottomCornerPx: Float
): Path {
    val topR = CornerRadius(topCornerPx, topCornerPx)
    val botR = CornerRadius(bottomCornerPx, bottomCornerPx)
    return Path().apply {
        addRoundRect(
            RoundRect(
                left = left,
                top = top,
                right = left + cardWidth,
                bottom = top + cardHeight,
                topLeftCornerRadius = topR,
                topRightCornerRadius = topR,
                bottomLeftCornerRadius = botR,
                bottomRightCornerRadius = botR
            )
        )
    }
}

private data class FolioPathCacheKey(
    val widthBits: Int,
    val heightBits: Int,
    val densityBits: Int,
    val style: FolioFolderStyle
)

private class FolioCachedGeometry(
    val backTabPath: Path,
    val frontFlapPath: Path,
    val lipPath: Path,
    val back3Path: Path,
    val back3Pivot: Offset,
    val mid2Path: Path?,
    val mid2Pivot: Offset?
)

private val FolioGeometryPathCache = LruCache<FolioPathCacheKey, FolioCachedGeometry>(16)

private fun getOrBuildFolioGeometry(
    size: Size,
    density: Density,
    style: FolioFolderStyle,
    geo: FolioGeometrySpec
): FolioCachedGeometry {
    val key = FolioPathCacheKey(
        widthBits = size.width.toBits(),
        heightBits = size.height.toBits(),
        densityBits = density.density.toBits(),
        style = style
    )
    FolioGeometryPathCache.get(key)?.let { return it }

    val isMini = style == FolioFolderStyle.MINI
    val isCrystal = style == FolioFolderStyle.CRYSTAL
    val backTabPath = Path().apply { buildFolioBackTabPath(size, density, geo) }
    val frontFlapPath = Path().apply { buildFolioFrontFlapContour(size, density, geo, lipOnly = false) }
    val lipPath = Path().apply { buildFolioFrontFlapContour(size, density, geo, lipOnly = true) }

    val stackTopPx = with(density) { geo.stackTopPaddingDp.dp.toPx() }
    val frontInsetPx = with(density) { geo.cardFrontHorizontalInsetDp.dp.toPx() }
    val sheetTopCornerPx = with(density) { geo.cardCornerTopDp.dp.toPx() }
    val sheetBotCornerPx = with(density) { if (isCrystal) 12.dp.toPx() else geo.cardCornerBottomDp.dp.toPx() }

    val back3InsetPx = frontInsetPx + with(density) { geo.cardBackExtraInsetDp.dp.toPx() }
    val back3W = (size.width - back3InsetPx * 2f).coerceAtLeast(0f)
    val back3H = when {
        isCrystal -> (size.height - stackTopPx - with(density) { 6.dp.toPx() }).coerceAtLeast(0f)
        isMini -> size.height * 0.74f
        else -> size.height * 0.72f
    }
    val back3Left = back3InsetPx + with(density) { geo.cardBackOffsetXDp.dp.toPx() }
    val back3Path = buildCanvasSheetPath(
        cardWidth = back3W,
        cardHeight = back3H,
        left = back3Left,
        top = stackTopPx,
        topCornerPx = sheetTopCornerPx,
        bottomCornerPx = sheetBotCornerPx
    )
    val back3Pivot = Offset(back3Left + back3W * 0.5f, stackTopPx + back3H * 0.5f)

    val mid2Path: Path?
    val mid2Pivot: Offset?
    if (isMini) {
        val midInsetPx = frontInsetPx + with(density) { geo.cardMidExtraInsetDp.dp.toPx() }
        val midTopPx = stackTopPx + with(density) { geo.cardMidTopStepDp.dp.toPx() }
        val midW = (size.width - midInsetPx * 2f).coerceAtLeast(0f)
        val midH = size.height * 0.70f
        val midLeft = midInsetPx + with(density) { geo.cardMidOffsetXDp.dp.toPx() }
        mid2Path = buildCanvasSheetPath(
            cardWidth = midW,
            cardHeight = midH,
            left = midLeft,
            top = midTopPx,
            topCornerPx = sheetTopCornerPx,
            bottomCornerPx = sheetBotCornerPx
        )
        mid2Pivot = Offset(midLeft + midW * 0.5f, midTopPx + midH * 0.5f)
    } else {
        mid2Path = null
        mid2Pivot = null
    }

    return FolioCachedGeometry(
        backTabPath = backTabPath,
        frontFlapPath = frontFlapPath,
        lipPath = lipPath,
        back3Path = back3Path,
        back3Pivot = back3Pivot,
        mid2Path = mid2Path,
        mid2Pivot = mid2Pivot
    ).also {
        FolioGeometryPathCache.put(key, it)
    }
}

internal class FolioShaderBrushHolder {
    private var lastBitmap: ImageBitmap? = null
    private var lastSize: Size = Size.Unspecified
    private var cachedBrush: ShaderBrush? = null

    fun getOrCreate(bitmap: ImageBitmap?, size: Size): ShaderBrush? {
        if (bitmap == null) {
            lastBitmap = null
            lastSize = Size.Unspecified
            cachedBrush = null
            return null
        }
        if (bitmap === lastBitmap && size == lastSize) {
            return cachedBrush
        }
        val next = createCroppedImageShaderBrush(bitmap, size)
        lastBitmap = bitmap
        lastSize = size
        cachedBrush = next
        return next
    }
}

private data class FolioThemeCacheKey(
    val isLightTheme: Boolean,
    val baseThemeMode: AppBaseThemeMode,
    val accentColor: Color,
    val modalSurfaceColor: Color,
    val appThemePalette: AppThemePalette,
    val primaryTextColor: Color
)

private data class FolioChromeCacheKey(
    val widthPx: Int,
    val heightPx: Int,
    val densityBits: Int,
    val style: FolioFolderStyle,
    val themeKey: FolioThemeCacheKey
)

private class FolioChromeBitmapEntry(
    val bitmap: ImageBitmap,
    val padPx: Int
)

private val FolioStaticChromeCache = LruCache<FolioChromeCacheKey, FolioChromeBitmapEntry>(8)

/**
 * Bakes all static S-curve front-wall layers (`mouthInnerShadow`, frost/crystal scrims,
 * sheen, inner lip glow, specular lip rim, and outer back-tab rim) into a single shared
 * `ImageBitmap` keyed by `(widthPx, heightPx, density, style, themeKey)`.
 *
 * Padding by half the widest stroke keeps `StrokeCap.Round` overhang pixel-for-pixel identical
 * to the original unclipped `onDrawBehind` calls while cutting per-frame curved `drawPath`
 * calls down to a single GPU `drawImage` blit.
 */
private fun getOrBuildFolioFrontChromeBitmap(
    size: Size,
    density: Density,
    layoutDirection: LayoutDirection,
    style: FolioFolderStyle,
    geo: FolioGeometrySpec,
    themeSpec: FolioThemeSpec,
    themeKey: FolioThemeCacheKey,
    cachedGeo: FolioCachedGeometry,
    baseOuterRimColor: Color,
    baseOuterRimWidthDp: Float
): FolioChromeBitmapEntry {
    val widthPx = size.width.roundToInt().coerceAtLeast(1)
    val heightPx = size.height.roundToInt().coerceAtLeast(1)
    val key = FolioChromeCacheKey(
        widthPx = widthPx,
        heightPx = heightPx,
        densityBits = density.density.toBits(),
        style = style,
        themeKey = themeKey
    )
    synchronized(FolioStaticChromeCache) {
        FolioStaticChromeCache.get(key)?.let { return it }
    }

    val isCrystal = style == FolioFolderStyle.CRYSTAL
    val padPx = with(density) {
        ceil((maxOf(geo.innerLipGlowWidthDp, baseOuterRimWidthDp) * 0.5f).dp.toPx()).toInt()
    }.coerceAtLeast(1)
    val bmpW = widthPx + padPx * 2
    val bmpH = heightPx + padPx * 2
    val bitmap = ImageBitmap(bmpW, bmpH, ImageBitmapConfig.Argb8888)
    val canvas = Canvas(bitmap)
    val drawScope = CanvasDrawScope()
    val contentSize = Size(widthPx.toFloat(), heightPx.toFloat())
    val backTabPath = cachedGeo.backTabPath
    val frontFlapPath = cachedGeo.frontFlapPath
    val lipPath = cachedGeo.lipPath

    drawScope.draw(
        density = density,
        layoutDirection = layoutDirection,
        canvas = canvas,
        size = Size(bmpW.toFloat(), bmpH.toFloat())
    ) {
        translate(left = padPx.toFloat(), top = padPx.toFloat()) {
            val mouthShadowStroke = Stroke(
                width = geo.innerLipGlowWidthDp.dp.toPx(),
                cap = StrokeCap.Round
            )
            val innerGlowStroke = Stroke(
                width = if (isCrystal) 5.dp.toPx() else geo.innerLipGlowWidthDp.dp.toPx(),
                cap = StrokeCap.Round
            )
            val specularLipStroke = Stroke(
                width = geo.lipStrokeWidthDp.dp.toPx(),
                cap = StrokeCap.Round
            )
            val outerRimStroke = Stroke(width = baseOuterRimWidthDp.dp.toPx())

            if (isCrystal) {
                drawPath(lipPath, color = themeSpec.mouthInnerShadowColor, style = mouthShadowStroke)
                drawPath(frontFlapPath, brush = themeSpec.crystalBottomVignette)
                drawPath(frontFlapPath, brush = themeSpec.crystalGlassWash)
                val crystalSheenBrush = Brush.linearGradient(
                    0.00f to Color.Transparent,
                    0.42f to Color.Transparent,
                    0.55f to themeSpec.crystalSheenColor,
                    0.67f to Color.Transparent,
                    1.00f to Color.Transparent,
                    start = Offset(contentSize.width * 0.12f, 0f),
                    end = Offset(contentSize.width * 1.05f, contentSize.height * 0.88f)
                )
                drawPath(frontFlapPath, brush = crystalSheenBrush)
                drawPath(lipPath, color = themeSpec.crystalInnerLipGlowColor, style = innerGlowStroke)
                drawPath(lipPath, brush = themeSpec.crystalLipSpecularBrush, style = specularLipStroke)
            } else {
                // Clip upper mouth shadow strictly outside frontFlapPath ONCE at bake time so it
                // matches opaque backBaseColor occlusion below the S-curve pixel-for-pixel.
                clipPath(frontFlapPath, clipOp = ClipOp.Difference) {
                    drawPath(lipPath, color = themeSpec.mouthInnerShadowColor, style = mouthShadowStroke)
                }
                drawPath(frontFlapPath, brush = themeSpec.frostFrontScrim)
                val bottomDepthPx = 14.dp.toPx()
                val bottomDepthBrush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    1f to themeSpec.bottomDepthColor,
                    startY = contentSize.height - bottomDepthPx,
                    endY = contentSize.height
                )
                drawPath(frontFlapPath, brush = bottomDepthBrush)
                drawPath(lipPath, color = themeSpec.frostInnerLipGlowColor, style = innerGlowStroke)
                drawPath(lipPath, brush = themeSpec.frostLipSpecularBrush, style = specularLipStroke)
            }
            drawPath(backTabPath, color = baseOuterRimColor, style = outerRimStroke)
        }
    }

    return FolioChromeBitmapEntry(bitmap = bitmap, padPx = padPx).also { entry ->
        synchronized(FolioStaticChromeCache) {
            FolioStaticChromeCache.put(key, entry)
        }
    }
}

@Composable
private fun FolioSheetCard(
    video: VideoItem?,
    shape: RoundedCornerShape,
    fallbackFill: Color,
    edgeStrokeColor: Color,
    dimAlpha: Float,
    isSelected: Boolean = false,
    accentColor: Color = Color.Unspecified,
    targetWidthPx: Int,
    targetHeightPx: Int,
    onBitmapReady: ((ImageBitmap) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val borderColor = if (isSelected && accentColor != Color.Unspecified) {
        accentColor
    } else {
        edgeStrokeColor
    }
    val borderWidth = if (isSelected && accentColor != Color.Unspecified) 1.5.dp else 1.dp
    val dimOverlayColor = remember(dimAlpha) { Color.Black.copy(alpha = dimAlpha) }
    val hasVideo = video != null

    Box(
        modifier = modifier
            .clip(shape)
            .background(fallbackFill)
            .drawWithCache {
                val borderStroke = Stroke(width = borderWidth.toPx() * 2f)
                val borderOutline = shape.createOutline(size, layoutDirection, this)
                onDrawWithContent {
                    drawContent()
                    if (hasVideo && dimAlpha > 0f) {
                        drawRect(dimOverlayColor)
                    }
                    drawOutline(borderOutline, color = borderColor, style = borderStroke)
                }
            }
    ) {
        if (video != null) {
            VideoAsyncThumbnail(
                video = video,
                targetWidthPx = targetWidthPx,
                targetHeightPx = targetHeightPx,
                animateFadeIn = false,
                onBitmapReady = onBitmapReady,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Primitive-parameter opaque high-contrast `NEW` / `LAST` badge strip shared by `Folio`
 * (`Classic`, `Mini`, `Crystal`) and `Sleeve` so badge text stays sharp and unclipped over
 * bright or dark peeking thumbnails.
 */
@Composable
internal fun FolioCompactStatusPills(
    showNew: Boolean,
    showLast: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isLight = onyxTheme.isLightTheme
    val isWireframe = onyxTheme.appThemePalette.isWireframe
    val pillShape = if (compact) FolioMiniBadgePillShape else FolioBadgePillShape
    val horizontalPad = if (compact) 4.dp else 6.dp
    val verticalPad = if (compact) 1.5.dp else 2.5.dp
    val gap = if (compact) 3.dp else 4.dp
    val borderWidth = if (compact) 0.9.dp else 1.dp
    val labelLetterSpacing = if (compact) 0.2.sp else 0.sp
    val labelLineHeight = if (compact) 8.5.sp else 9.sp

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(gap),
        modifier = modifier
    ) {
        if (showNew) {
            val newBg = if (isLight) Color(0xFFFFFFFF) else Color(0xFF1C2029)
            val newBorder = if (isLight) {
                onyxTheme.primaryTextColor.copy(alpha = 0.24f)
            } else {
                Color.White.copy(alpha = 0.34f)
            }
            val newText = if (isLight) Color(0xFF161920) else Color(0xFFF6F7FB)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(pillShape)
                    .background(newBg)
                    .border(
                        width = borderWidth,
                        color = newBorder,
                        shape = pillShape
                    )
                    .padding(horizontal = horizontalPad, vertical = verticalPad)
            ) {
                Text(
                    text = "NEW",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 7.5.sp,
                    letterSpacing = labelLetterSpacing,
                    lineHeight = labelLineHeight,
                    maxLines = 1,
                    softWrap = false,
                    style = FolioBadgeTextStyle,
                    color = newText
                )
            }
        }
        if (showLast) {
            val lastBg = if (isLight) {
                Color(0xFF161920)
            } else {
                val accent = onyxTheme.accentColor
                if (isWireframe || accent.luminance() < 0.28f) Color(0xFFF4F6FA) else accent
            }
            val lastText = if (lastBg.luminance() > 0.52f) Color(0xFF0E1015) else Color.White
            val lastBorder = if (isLight) {
                Color.White.copy(alpha = 0.90f)
            } else if (lastBg.luminance() > 0.52f) {
                Color.Black.copy(alpha = 0.45f)
            } else {
                Color.White.copy(alpha = 0.38f)
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(pillShape)
                    .background(lastBg)
                    .border(
                        width = borderWidth,
                        color = lastBorder,
                        shape = pillShape
                    )
                    .padding(horizontal = horizontalPad, vertical = verticalPad)
            ) {
                Text(
                    text = "LAST",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 7.5.sp,
                    letterSpacing = labelLetterSpacing,
                    lineHeight = labelLineHeight,
                    maxLines = 1,
                    softWrap = false,
                    style = FolioBadgeTextStyle,
                    color = lastText
                )
            }
        }
    }
}

/**
 * Entry point rendering Onyx's three signature `Folio` Home folder styles:
 * - [FolioFolderStyle.CLASSIC]: 2-column silky frosted acrylic (2 real RGB_565 thumbs + Canvas Sheet 3)
 * - [FolioFolderStyle.MINI]: 3-column compact frosted folio (1 real RGB_565 thumb + Canvas Sheets 2 & 3)
 * - [FolioFolderStyle.CRYSTAL]: 2-column optical clear-glass folio (2 real RGB_565 thumbs + Canvas Sheet 3)
 *
 * Deep GPU/recomposition optimizations (60–144Hz):
 * - ZERO `BoxWithConstraints` subcomposition
 * - ZERO `Modifier.clip(GenericShape)` / `clipPath` / `ClipOp.Difference` subtree clipping
 * - ZERO `Modifier.shadow(..., customShape)`
 * - ZERO `CompositingStrategy.Offscreen` / `BlendMode.DstIn`
 * - ZERO `collectIsPressedAsState` or press-animation coroutines
 * - Direct GPU `drawPath` + `ShaderBrush(ImageShader)` scaled via cached `android.graphics.Matrix`
 * - Shared in-memory `32×32` `FrostedBlurCache` (zero duplicate file decoding)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun OnyxFolioFolderCard(
    data: FolioCardData,
    style: FolioFolderStyle,
    isSelected: Boolean,
    isPinned: Boolean,
    isMultiSelectMode: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    selectionProgressState: State<Float> = rememberFolderSelectionProgress(isSelected)
) {
    val isMini = style == FolioFolderStyle.MINI
    val isClassic = style == FolioFolderStyle.CLASSIC
    val isCrystal = style == FolioFolderStyle.CRYSTAL
    val geo = when {
        isMini -> FolioMiniGeometry
        isClassic -> FolioClassicGeometry
        else -> FolioRegularGeometry
    }
    val sheetShape = when {
        isMini -> FolioMiniSheetShape
        isCrystal -> FolioCrystalSheetShape
        isClassic -> FolioClassicSheetShape
        else -> FolioRegularSheetShape
    }

    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val themeKey = remember(
        onyxTheme.isLightTheme,
        onyxTheme.baseThemeMode,
        onyxTheme.accentColor,
        onyxTheme.modalSurfaceColor,
        onyxTheme.appThemePalette,
        onyxTheme.primaryTextColor
    ) {
        FolioThemeCacheKey(
            isLightTheme = onyxTheme.isLightTheme,
            baseThemeMode = onyxTheme.baseThemeMode,
            accentColor = onyxTheme.accentColor,
            modalSurfaceColor = onyxTheme.modalSurfaceColor,
            appThemePalette = onyxTheme.appThemePalette,
            primaryTextColor = onyxTheme.primaryTextColor
        )
    }
    val themeSpec = remember(themeKey) {
        resolveFolioThemeSpec(onyxTheme)
    }

    val frontW = if (isMini) 260 else 360
    val frontH = if (isMini) 180 else 240
    val backThumbW = if (isMini) 180 else 240
    val backThumbH = if (isMini) 120 else 160
    val frontVideo = data.frontVideo
    val secondVideo = data.secondVideo
    val thirdVideo = data.thirdVideo

    // Deferred blur state: read strictly inside onDrawBehind so cold blur completion causes
    // ZERO recompositions and ZERO drawWithCache invalidations on OnyxFolioFolderCard.
    val (glowBitmapState, onFrontBitmapReady) = rememberDeferredFrostedBlur(
        video = frontVideo,
        targetWidthPx = frontW,
        targetHeightPx = frontH,
        enabled = !isCrystal
    )

    val baseOuterRimColor = if (isCrystal) themeSpec.crystalOuterRimColor else themeSpec.backRimColor
    val baseOuterRimWidthDp = if (isCrystal) 0.85f else geo.outerRimWidthDp
    val accentColor = onyxTheme.accentColor
    val lipHighlightAccent = if (onyxTheme.isLightTheme) {
        themeSpec.indicatorAccentColor
    } else {
        lerp(themeSpec.indicatorAccentColor, Color.White, 0.22f)
    }

    // Zero-recomposition GPU states read strictly inside graphicsLayer {} and onDrawBehind {}
    val dimAlphaState = rememberUnselectedDimAlpha(isMultiSelectMode, isSelected)
    val latestShowCanvasBack3 = rememberUpdatedState(thirdVideo == null)
    val latestShowCanvasMid2 = rememberUpdatedState(isMini && secondVideo == null)
    val shaderBrushHolder = remember { FolioShaderBrushHolder() }
    val interactionSource = remember { MutableInteractionSource() }

    val cardContent: @Composable (Modifier) -> Unit = { rootModifier ->
    Box(
        modifier = rootModifier
            .fillMaxWidth(if (isClassic) 0.82f else 1f)
            .aspectRatio(geo.aspectRatio)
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
            .drawWithCache {
                val cachedGeo = getOrBuildFolioGeometry(size, this, style, geo)
                val backTabPath = cachedGeo.backTabPath
                val backStroke = Stroke(width = 1.dp.toPx())
                val back3Path = cachedGeo.back3Path
                val back3Pivot = cachedGeo.back3Pivot
                val mid2Path = cachedGeo.mid2Path
                val mid2Pivot = cachedGeo.mid2Pivot

                val back3LiftPx = if (isMini) (-26f).dp.toPx() else (-36f).dp.toPx()
                val back3SpreadPx = if (isMini) 7.5f.dp.toPx() else 11f.dp.toPx()
                val back3ExtraAngle = if (isMini) 11f else 12f
                val back3MaxScaleDelta = if (isMini) 0f else 0.03f
                val mid2LiftPx = (-20f).dp.toPx()
                val mid2SpreadPx = (-7f).dp.toPx()
                val mid2ExtraAngle = -9f

                onDrawBehind {
                    val blurBrush = if (isCrystal) null else shaderBrushHolder.getOrCreate(glowBitmapState.value, size)
                    drawPath(backTabPath, color = themeSpec.backBaseColor)
                    if (blurBrush != null) {
                        drawPath(backTabPath, brush = blurBrush)
                        drawPath(backTabPath, brush = themeSpec.backWashOverlay)
                    }

                    val showCanvasBack3 = latestShowCanvasBack3.value
                    val showCanvasMid2 = latestShowCanvasMid2.value
                    if (showCanvasBack3 || (showCanvasMid2 && mid2Path != null)) {
                        val p = selectionProgressState.value
                        // Bottom-only clipRect: infinite freedom up/left/right, anchored above bottom edge
                        clipRect(
                            left = -500f,
                            top = -500f,
                            right = size.width + 500f,
                            bottom = size.height
                        ) {
                            if (showCanvasBack3) {
                                translate(left = back3SpreadPx * p, top = back3LiftPx * p) {
                                    rotate(degrees = geo.cardBackAngleDeg + back3ExtraAngle * p, pivot = back3Pivot) {
                                        val backScale = 1f + back3MaxScaleDelta * p
                                        scale(scaleX = backScale, scaleY = backScale, pivot = back3Pivot) {
                                            drawPath(back3Path, color = themeSpec.placeholderFarColor)
                                            drawPath(back3Path, color = themeSpec.cardBackEdgeStrokeColor, style = backStroke)
                                        }
                                    }
                                }
                            }
                            if (showCanvasMid2 && mid2Path != null && mid2Pivot != null) {
                                translate(left = mid2SpreadPx * p, top = mid2LiftPx * p) {
                                    rotate(degrees = geo.cardMidAngleDeg + mid2ExtraAngle * p, pivot = mid2Pivot) {
                                        drawPath(mid2Path, color = themeSpec.placeholderMidColor)
                                        drawPath(mid2Path, color = themeSpec.cardBackEdgeStrokeColor, style = backStroke)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            .testTag("folder_folio_${data.bucketId}")
    ) {
        // Real peeking sheet stack: bottom-only clipRect on Classic/Mini so cards soar freely above & sideways
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (isCrystal) {
                        Modifier
                    } else {
                        Modifier.drawWithContent {
                            clipRect(
                                left = -500f,
                                top = -500f,
                                right = size.width + 500f,
                                bottom = size.height
                            ) {
                                this@drawWithContent.drawContent()
                            }
                        }
                    }
                )
        ) {
            // Real thumbnail #3 (far back sheet across Classic, Mini, and Crystal; Canvas placeholder if null)
            if (thirdVideo != null) {
                val back3LiftDp = if (isMini) -26f else -36f
                val back3SpreadDp = if (isMini) 7.5f else 11f
                val back3ExtraAngle = if (isMini) 11f else 12f
                val back3MaxScaleDelta = if (isMini) 0f else 0.03f
                val backModifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(
                        top = geo.stackTopPaddingDp.dp,
                        start = (geo.cardFrontHorizontalInsetDp + geo.cardBackExtraInsetDp).dp,
                        end = (geo.cardFrontHorizontalInsetDp + geo.cardBackExtraInsetDp).dp
                    )
                    .fillMaxWidth()
                    .then(
                        when {
                            isCrystal -> Modifier.fillMaxHeight().padding(bottom = 6.dp)
                            isMini -> Modifier.fillMaxHeight(0.74f)
                            else -> Modifier.fillMaxHeight(0.72f)
                        }
                    )
                    .graphicsLayer {
                        clip = false
                        val p = selectionProgressState.value
                        val s = 1f + back3MaxScaleDelta * p
                        scaleX = s
                        scaleY = s
                        translationX = (geo.cardBackOffsetXDp + back3SpreadDp * p).dp.toPx()
                        translationY = (back3LiftDp * p).dp.toPx()
                        rotationZ = geo.cardBackAngleDeg + back3ExtraAngle * p
                    }
                FolioSheetCard(
                    video = thirdVideo,
                    shape = sheetShape,
                    fallbackFill = themeSpec.placeholderFarColor,
                    edgeStrokeColor = themeSpec.cardBackEdgeStrokeColor,
                    dimAlpha = if (isCrystal) 0.22f else 0.19f,
                    targetWidthPx = backThumbW,
                    targetHeightPx = backThumbH,
                    modifier = backModifier
                )
            }

            // Real thumbnail #2 (middle sheet across Classic, Crystal, and Mini; Mini falls back to Canvas placeholder if null)
            if (!isMini || secondVideo != null) {
                val midModifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(
                        top = (geo.stackTopPaddingDp + geo.cardMidTopStepDp).dp,
                        start = (geo.cardFrontHorizontalInsetDp + geo.cardMidExtraInsetDp).dp,
                        end = (geo.cardFrontHorizontalInsetDp + geo.cardMidExtraInsetDp).dp
                    )
                    .fillMaxWidth()
                    .then(
                        when {
                            isCrystal -> Modifier.fillMaxHeight()
                            isMini -> Modifier.fillMaxHeight(0.70f)
                            else -> Modifier.fillMaxHeight(0.66f)
                        }
                    )
                    .graphicsLayer {
                        clip = false
                        val p = selectionProgressState.value
                        if (isMini) {
                            translationX = (geo.cardMidOffsetXDp - 7f * p).dp.toPx()
                            translationY = (-20f * p).dp.toPx()
                            rotationZ = geo.cardMidAngleDeg - 9f * p
                        } else {
                            val s = 1f + 0.04f * p
                            scaleX = s
                            scaleY = s
                            translationX = (geo.cardMidOffsetXDp - 10f * p).dp.toPx()
                            translationY = (-28f * p).dp.toPx()
                            rotationZ = geo.cardMidAngleDeg - 10f * p
                        }
                    }
                FolioSheetCard(
                    video = secondVideo,
                    shape = sheetShape,
                    fallbackFill = themeSpec.placeholderMidColor,
                    edgeStrokeColor = themeSpec.cardBackEdgeStrokeColor,
                    dimAlpha = if (isCrystal) 0.14f else 0.12f,
                    targetWidthPx = backThumbW,
                    targetHeightPx = backThumbH,
                    modifier = midModifier
                )
            }

            // Real thumbnail #1 (front sheet across Classic, Mini, and Crystal — feeds FrostedBlurCache)
            val frontLiftDp = if (isMini) -13f else -18f
            val frontTiltExtraDeg = if (isMini) 2.5f else 3.0f
            val frontModifier = Modifier
                .align(Alignment.TopCenter)
                .padding(
                    top = (geo.stackTopPaddingDp + geo.cardBackTopStepDp).dp,
                    start = geo.cardFrontHorizontalInsetDp.dp,
                    end = geo.cardFrontHorizontalInsetDp.dp
                )
                .fillMaxWidth()
                .then(
                    if (isCrystal) {
                        Modifier
                            .fillMaxHeight()
                            .graphicsLayer {
                                clip = false
                                val p = selectionProgressState.value
                                val s = 1f + 0.05f * p
                                scaleX = s
                                scaleY = s
                                translationY = (frontLiftDp * p).dp.toPx()
                                rotationZ = frontTiltExtraDeg * p
                            }
                    } else {
                        Modifier
                            .fillMaxHeight(if (isMini) 0.68f else 0.62f)
                            .graphicsLayer {
                                clip = false
                                val p = selectionProgressState.value
                                val s = 1f + 0.05f * p
                                scaleX = s
                                scaleY = s
                                translationY = (frontLiftDp * p).dp.toPx()
                                rotationZ = geo.cardFrontAngleDeg + frontTiltExtraDeg * p
                            }
                    }
                )
            FolioSheetCard(
                video = frontVideo,
                shape = sheetShape,
                fallbackFill = themeSpec.placeholderMidColor,
                edgeStrokeColor = themeSpec.cardEdgeStrokeColor,
                dimAlpha = 0f,
                isSelected = false,
                accentColor = onyxTheme.accentColor,
                targetWidthPx = frontW,
                targetHeightPx = frontH,
                onBitmapReady = if (isCrystal) null else onFrontBitmapReady,
                modifier = frontModifier
            )
        }

        // Foreground S-curve glass wall drawn directly via GPU drawPath + ShaderBrush(ImageShader)
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawWithCache {
                    val cachedGeo = getOrBuildFolioGeometry(size, this, style, geo)
                    val frontFlapPath = cachedGeo.frontFlapPath
                    val lipPath = cachedGeo.lipPath
                    val chromeEntry = getOrBuildFolioFrontChromeBitmap(
                        size = size,
                        density = this,
                        layoutDirection = layoutDirection,
                        style = style,
                        geo = geo,
                        themeSpec = themeSpec,
                        themeKey = themeKey,
                        cachedGeo = cachedGeo,
                        baseOuterRimColor = baseOuterRimColor,
                        baseOuterRimWidthDp = baseOuterRimWidthDp
                    )
                    val selectedLipStroke = Stroke(
                        width = 1.25.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    onDrawBehind {
                        if (!isCrystal) {
                            val blurBrush = shaderBrushHolder.getOrCreate(glowBitmapState.value, size)
                            drawPath(frontFlapPath, color = themeSpec.backBaseColor)
                            if (blurBrush != null) {
                                drawPath(frontFlapPath, brush = blurBrush)
                            } else {
                                drawPath(frontFlapPath, brush = themeSpec.frostGlowFallback)
                            }
                        }
                        drawImage(
                            image = chromeEntry.bitmap,
                            dstOffset = IntOffset(-chromeEntry.padPx, -chromeEntry.padPx),
                            dstSize = IntSize(chromeEntry.bitmap.width, chromeEntry.bitmap.height)
                        )
                        // Subtle, refined highlight strictly along front S-curve lip (never on backTabPath)
                        val p = selectionProgressState.value
                        if (p > 0.001f) {
                            val lipAlpha = if (onyxTheme.isLightTheme) 0.56f * p else 0.72f * p
                            drawPath(
                                path = lipPath,
                                color = lipHighlightAccent.copy(alpha = lipAlpha),
                                style = selectedLipStroke
                            )
                        }
                    }
                }
        ) {
            // Label block: floating frosted pill on Crystal, direct bottom-left text on Classic & Mini
            if (isCrystal) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                        .clip(FolioCrystalPillShape)
                        .background(themeSpec.crystalPillSurface)
                        .border(0.5.dp, themeSpec.crystalPillBorder, FolioCrystalPillShape)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = data.name,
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
                    if (data.subtitleText.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = data.subtitleText,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.5.sp,
                            color = themeSpec.subtitleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                val horizPad = when {
                    isMini -> 8.dp
                    isClassic -> 10.dp
                    else -> 12.dp
                }
                val bottomPad = when {
                    isMini -> 8.dp
                    isClassic -> 9.dp
                    else -> 11.dp
                }
                val titleFontSize = when {
                    isMini -> 12.sp
                    isClassic -> 13.sp
                    else -> 14.5.sp
                }
                val subtitleFontSize = when {
                    isMini -> 10.sp
                    isClassic -> 10.sp
                    else -> 11.sp
                }
                val pinSize = when {
                    isMini -> 10.dp
                    isClassic -> 11.dp
                    else -> 12.dp
                }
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
                            text = data.name,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = titleFontSize,
                            color = themeSpec.titleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isPinned) {
                            Spacer(modifier = Modifier.width(if (isMini) 2.5.dp else 3.5.dp))
                            Icon(
                                imageVector = OnyxPinTopIcon,
                                contentDescription = "Pinned",
                                tint = themeSpec.subtitleColor.copy(alpha = 0.85f),
                                modifier = Modifier.size(pinSize)
                            )
                        }
                    }
                    if (data.subtitleText.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(if (isMini) 1.dp else if (isClassic) 1.5.dp else 2.dp))
                        Text(
                            text = data.subtitleText,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = subtitleFontSize,
                            color = themeSpec.subtitleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Open top-right notch badges: opaque high-contrast pills across Classic, Mini (compact), and Crystal
            if (data.showNew || data.showLast) {
                FolioCompactStatusPills(
                    showNew = data.showNew,
                    showLast = data.showLast,
                    compact = isMini,
                    modifier = Modifier
                        .zIndex(10f)
                        .align(Alignment.TopEnd)
                        .padding(top = 0.dp, end = if (isMini) 1.dp else 2.dp)
                )
            }

            OnyxFolderOverlayCheckbox(
                visible = isMultiSelectMode,
                isSelected = isSelected,
                contentDescription = "Select Folder",
                accentColor = accentColor,
                compact = isMini,
                modifier = Modifier
                    .zIndex(12f)
                    .align(Alignment.TopStart)
                    .padding(
                        top = if (isMini) 1.dp else 2.dp,
                        start = if (isMini) 3.dp else 4.dp
                    )
            )
        }
    }
    }
    if (isClassic) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            cardContent(Modifier)
        }
    } else {
        cardContent(Modifier)
    }
}
