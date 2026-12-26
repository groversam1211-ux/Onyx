package com.example.ui.library

import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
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
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ui.components.OnyxAutoSizeText
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.launch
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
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
import com.example.model.AppUiTheme
import com.example.model.FolioFolderStyle
import com.example.model.HudGlassStyle
import com.example.model.VideoItem
import com.example.ui.components.OnyxFolderOverlayCheckbox
import com.example.ui.components.OnyxMotion
import com.example.ui.components.performSelectionToggleHaptic
import com.example.ui.components.rememberFolderSelectionProgress
import com.example.ui.components.rememberUnselectedDimAlpha
import com.example.ui.theme.AppThemePalette
import com.example.ui.theme.AureoleCoatButtonDots
import com.example.ui.theme.AureoleEarringGlint
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.OnyxThemeState
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.buildPureGlassDiagonalRimBrush
import com.example.ui.theme.resolveAureoleExtraColors
import com.example.ui.theme.resolveM3eFolderPastelPair
import com.example.ui.theme.resolveSolidFallbackBorderColor
import com.example.ui.theme.resolveSolidFallbackSurfaceColor
import kotlin.math.ceil
import kotlin.math.roundToInt

// ============================================================================
// SKIPPABLE IMMUTABLE UI MODEL (Classic | Mini | Sleeve)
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
    val showLast: Boolean,
    val folderPath: String = ""
)

// ============================================================================
// DETERMINISTIC ANTI-PATTERN POSE GENERATOR FOR FOLIO SLEEVE (SplitMix64)
// ============================================================================

internal const val FOLIO_SLEEVE_RIGHT_COLUMN_STAGGER_DP = 10f
internal const val GLASS_UNBOUND_SALT: Long = 0x51A7_9D3E_C204_8B1FL
internal const val FOLIO_UNBOUND_SALT: Long = -0x56C3_B18E_80D7_29BBL // 0xA93C_4E71_7F28_D645UL

@Immutable
internal data class WholeFolderPose(
    val rotationDeg: Float,
    val offsetYDp: Float,
    val offsetXDp: Float,
    val scale: Float,
    val widthFraction: Float,
    val heightFactor: Float
)

@Immutable
internal data class FolioSleeveCardPose(
    val rotationDeg: Float,
    val offsetXDp: Float,
    val topPeekDp: Float,
    val widthFraction: Float,
    val pressLiftDp: Float,
    val pressDriftXDp: Float,
    val pressTiltDeltaDeg: Float,
    val openLiftDp: Float,
    val openDriftXDp: Float,
    val openTiltDeltaDeg: Float,
    val openScaleDelta: Float,
    val singleOpenLiftDp: Float = -12f,
    val singleOpenTiltDeltaDeg: Float = 1.5f
)

@Immutable
internal data class FolioSleevePoseSet(
    val whole: WholeFolderPose,
    val back: FolioSleeveCardPose,
    val middle: FolioSleeveCardPose,
    val front: FolioSleeveCardPose
)

internal fun splitMix64(value: Long): Long {
    var z = value + -0x61c8864680b583ebL
    z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
    z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
    return z xor (z ushr 31)
}

internal fun hashFolioSleeveSeed(
    folderPath: String,
    bucketId: String,
    domainSalt: Long = GLASS_UNBOUND_SALT
): Long {
    val key = folderPath.ifBlank { bucketId }
    var h = -0x340d631b7bdddcdbL xor domainSalt // FNV-1a 64-bit offset basis mixed with domain salt
    for (i in key.indices) {
        h = h xor key[i].code.toLong()
        h *= 0x100000001b3L // FNV-1a 64-bit prime
    }
    return splitMix64(h xor key.length.toLong() xor splitMix64(domainSalt))
}

internal class SplitMix64Random(seed: Long) {
    private var state = seed

    fun nextUnitFloat(): Float {
        state += -0x61c8864680b583ebL
        val mixed = splitMix64(state)
        return (mixed ushr 40).toFloat() / 16_777_216f // 2^24
    }

    fun nextRange(min: Float, max: Float): Float = min + (max - min) * nextUnitFloat()
}

internal fun computeFolioSleevePoses(
    folderPath: String,
    bucketId: String,
    domainSalt: Long = GLASS_UNBOUND_SALT
): FolioSleevePoseSet {
    val rng = SplitMix64Random(hashFolioSleeveSeed(folderPath, bucketId, domainSalt))

    // Whole-folder resting pose sampled independently via SplitMix64 (zero alternating pattern).
    // Rotation excludes -0.7..+0.7 deg so every sleeve looks intentionally resting on a desk.
    val wholeSign = if (rng.nextUnitFloat() >= 0.5f) 1f else -1f
    val wholePose = WholeFolderPose(
        rotationDeg = wholeSign * rng.nextRange(0.7f, 3.6f),
        offsetYDp = rng.nextRange(-6.0f, 14.0f),
        offsetXDp = rng.nextRange(-5.0f, 5.0f),
        scale = rng.nextRange(0.96f, 1.0f),
        widthFraction = rng.nextRange(0.44f, 0.525f),
        heightFactor = rng.nextRange(0.93f, 1.07f)
    )

    // Seeded asymmetric splay side so middle & back cards fan visibly apart without alternating by index
    val baseSplaySide = if (rng.nextUnitFloat() >= 0.5f) 1f else -1f

    fun sampleCard(
        minPeekDp: Float,
        maxPeekDp: Float,
        minOpenLiftDp: Float,
        maxOpenLiftDp: Float,
        minPressLiftDp: Float,
        maxPressLiftDp: Float,
        openSplayDir: Float,
        minOpenTiltDeg: Float,
        maxOpenTiltDeg: Float,
        minOpenDriftDp: Float,
        maxOpenDriftDp: Float
    ): FolioSleeveCardPose {
        // Harmonized relative tilt inside the sleeve's own tilted coordinate space
        val rotationDeg = rng.nextRange(-3.5f, 3.5f)
        val offsetXDp = rng.nextRange(-9.0f, 9.0f)
        val topPeekDp = rng.nextRange(minPeekDp, maxPeekDp)
        val widthFraction = rng.nextRange(0.84f, 0.94f)
        val pressLiftDp = rng.nextRange(minPressLiftDp, maxPressLiftDp)
        val rawLeanSign = when {
            rotationDeg > 0.25f -> 1f
            rotationDeg < -0.25f -> -1f
            rng.nextUnitFloat() >= 0.5f -> 1f
            else -> -1f
        }
        val pressDriftXDp = (rotationDeg * 0.45f + rng.nextRange(-2.4f, 2.4f)).coerceIn(-5.0f, 5.0f)
        val pressTiltDeltaDeg = rawLeanSign * rng.nextRange(0.6f, 2.0f)
        // Confident asymmetric bloom on multiselect so all 3 tucked cards clearly reveal themselves
        val openLiftDp = rng.nextRange(minOpenLiftDp, maxOpenLiftDp)
        val openDriftXDp = openSplayDir * rng.nextRange(minOpenDriftDp, maxOpenDriftDp)
        val openTiltDeltaDeg = openSplayDir * rng.nextRange(minOpenTiltDeg, maxOpenTiltDeg)
        val openScaleDelta = rng.nextRange(0.03f, 0.04f)
        val singleOpenLiftDp = rng.nextRange(-18f, -14f)
        val singleOpenTiltDeltaDeg = openSplayDir * rng.nextRange(1.8f, 3.5f)
        return FolioSleeveCardPose(
            rotationDeg = rotationDeg,
            offsetXDp = offsetXDp,
            topPeekDp = topPeekDp,
            widthFraction = widthFraction,
            pressLiftDp = pressLiftDp,
            pressDriftXDp = pressDriftXDp,
            pressTiltDeltaDeg = pressTiltDeltaDeg,
            openLiftDp = openLiftDp,
            openDriftXDp = openDriftXDp,
            openTiltDeltaDeg = openTiltDeltaDeg,
            openScaleDelta = openScaleDelta,
            singleOpenLiftDp = singleOpenLiftDp,
            singleOpenTiltDeltaDeg = singleOpenTiltDeltaDeg
        )
    }

    // Sample all three slots independently (no forced alternating sign or rigid staircase).
    // Back and middle splay asymmetrically to opposite sides on selection (+14..+34.dp lift).
    val frontSplayDir = if (rng.nextUnitFloat() >= 0.5f) 1f else -1f
    return FolioSleevePoseSet(
        whole = wholePose,
        back = sampleCard(
            minPeekDp = 3f,
            maxPeekDp = 17f,
            minOpenLiftDp = -34f,
            maxOpenLiftDp = -28f,
            minPressLiftDp = -20f,
            maxPressLiftDp = -15f,
            openSplayDir = baseSplaySide,
            minOpenTiltDeg = 5.5f,
            maxOpenTiltDeg = 9.5f,
            minOpenDriftDp = 8.5f,
            maxOpenDriftDp = 13.0f
        ),
        middle = sampleCard(
            minPeekDp = 6f,
            maxPeekDp = 21f,
            minOpenLiftDp = -27f,
            maxOpenLiftDp = -21f,
            minPressLiftDp = -16f,
            maxPressLiftDp = -12f,
            openSplayDir = -baseSplaySide,
            minOpenTiltDeg = 5.5f,
            maxOpenTiltDeg = 9.5f,
            minOpenDriftDp = 6.5f,
            maxOpenDriftDp = 11.5f
        ),
        front = sampleCard(
            minPeekDp = 10f,
            maxPeekDp = 25f,
            minOpenLiftDp = -18f,
            maxOpenLiftDp = -14f,
            minPressLiftDp = -12f,
            maxPressLiftDp = -8f,
            openSplayDir = frontSplayDir,
            minOpenTiltDeg = 1.8f,
            maxOpenTiltDeg = 3.8f,
            minOpenDriftDp = 1.5f,
            maxOpenDriftDp = 4.5f
        )
    )
}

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

private val FolioMiniSheetShape = RoundedCornerShape(
    topStart = 6.5.dp,
    topEnd = 6.5.dp,
    bottomStart = 2.5.dp,
    bottomEnd = 2.5.dp
)

private val FolioSleeveCardShape = RoundedCornerShape(12.dp)
private val FolioSleeveBackShape = RoundedCornerShape(
    topStart = 16.dp,
    topEnd = 16.dp,
    bottomStart = 18.dp,
    bottomEnd = 18.dp
)
private val FolioSleeveFrontShape = RoundedCornerShape(
    topStart = 14.dp,
    topEnd = 14.dp,
    bottomStart = 18.dp,
    bottomEnd = 18.dp
)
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
    val isPureGlass = onyxTheme.isPureGlassActive
    val accent = onyxTheme.accentColor

    if (onyxTheme.isMaterialExpressive) {
        val m3Back = onyxTheme.m3SurfaceContainer
        val m3Front = if (isLight) onyxTheme.m3SurfaceContainerLowest else onyxTheme.m3SurfaceContainerHigh
        val m3Rim = onyxTheme.m3OutlineVariant.copy(alpha = if (isLight) 0.24f else 0.28f)
        val transparentBrush = Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Transparent)
        return FolioThemeSpec(
            backBaseColor = m3Back,
            backWashOverlay = transparentBrush,
            backRimColor = m3Rim,
            frostGlowFallback = Brush.verticalGradient(0f to m3Front, 1f to m3Front),
            frostFrontScrim = transparentBrush,
            frostLipSpecularBrush = transparentBrush,
            frostInnerLipGlowColor = Color.Transparent,
            crystalGlassWash = transparentBrush,
            crystalBottomVignette = transparentBrush,
            crystalLipSpecularBrush = transparentBrush,
            crystalOuterRimColor = m3Rim,
            crystalInnerLipGlowColor = Color.Transparent,
            crystalSheenColor = Color.Transparent,
            crystalPillSurface = m3Front,
            crystalPillBorder = m3Rim,
            mouthInnerShadowColor = Color.Black.copy(alpha = if (isLight) 0.06f else 0.16f),
            bottomDepthColor = Color.Transparent,
            cardEdgeStrokeColor = m3Rim,
            cardBackEdgeStrokeColor = m3Rim,
            placeholderMidColor = onyxTheme.m3SurfaceContainerHigh,
            placeholderFarColor = onyxTheme.m3SurfaceContainerHighest,
            titleColor = onyxTheme.m3OnSurface,
            subtitleColor = onyxTheme.m3OnSurfaceVariant,
            indicatorAccentColor = onyxTheme.m3Primary,
            indicatorHaloColor = m3Front,
            indicatorLastRingColor = onyxTheme.m3Primary
        )
    }

    if (isPureGlass) {
        return if (isLight) {
            FolioThemeSpec(
                backBaseColor = Color(0xFFE7EDF6),
                backWashOverlay = Brush.verticalGradient(
                    0.00f to Color(0xFFF8FAFF).copy(alpha = 0.54f),
                    1.00f to Color(0xFFEBF0F8).copy(alpha = 0.64f)
                ),
                backRimColor = Color(0xFF1B2433).copy(alpha = 0.22f),
                frostGlowFallback = Brush.verticalGradient(
                    0.35f to lerp(Color(0xFFEEF3FA), accent, 0.14f).copy(alpha = 0.45f),
                    1.00f to Color.Transparent
                ),
                frostFrontScrim = pureGlassFrostedVeilBrush(onyxTheme),
                frostLipSpecularBrush = pureGlassTopLipBrush(onyxTheme),
                frostInnerLipGlowColor = Color.White.copy(alpha = 0.36f),
                crystalGlassWash = Brush.verticalGradient(
                    0.00f to Color.White.copy(alpha = 0.14f),
                    1.00f to Color.White.copy(alpha = 0.08f)
                ),
                crystalBottomVignette = Brush.verticalGradient(
                    0.52f to Color.Transparent,
                    1.00f to Color.Black.copy(alpha = 0.14f)
                ),
                crystalLipSpecularBrush = pureGlassTopLipBrush(onyxTheme),
                crystalOuterRimColor = Color.White.copy(alpha = 0.85f),
                crystalInnerLipGlowColor = Color.White.copy(alpha = 0.28f),
                crystalSheenColor = Color.White.copy(alpha = 0.16f),
                crystalPillSurface = Color(0xFFF8FAFF).copy(alpha = 0.88f),
                crystalPillBorder = Color(0xFF1B2433).copy(alpha = 0.14f),
                mouthInnerShadowColor = Color.Black.copy(alpha = 0.08f),
                bottomDepthColor = Color.Black.copy(alpha = 0.05f),
                cardEdgeStrokeColor = Color.White.copy(alpha = 0.90f),
                cardBackEdgeStrokeColor = Color.White.copy(alpha = 0.66f),
                placeholderMidColor = Color(0xFFDDE4EF),
                placeholderFarColor = Color(0xFFD2DAE7),
                titleColor = Color(0xFF111318),
                subtitleColor = Color(0xFF475061),
                indicatorAccentColor = if (isWireframe) Color(0xFF111318) else accent,
                indicatorHaloColor = Color(0xFFF8FAFF).copy(alpha = 0.92f),
                indicatorLastRingColor = Color(0xFF111318).copy(alpha = 0.72f)
            )
        } else {
            val baseDark = if (isAmoled) Color(0xFF0A0D12) else Color(0xFF111724)
            FolioThemeSpec(
                backBaseColor = baseDark,
                backWashOverlay = Brush.verticalGradient(
                    0.00f to baseDark.copy(alpha = 0.50f),
                    1.00f to baseDark.copy(alpha = 0.62f)
                ),
                backRimColor = Color.White.copy(alpha = if (isAmoled) 0.20f else 0.26f),
                frostGlowFallback = Brush.verticalGradient(
                    0.35f to lerp(baseDark, accent, 0.18f).copy(alpha = 0.44f),
                    1.00f to Color.Transparent
                ),
                frostFrontScrim = pureGlassFrostedVeilBrush(onyxTheme),
                frostLipSpecularBrush = pureGlassTopLipBrush(onyxTheme),
                frostInnerLipGlowColor = Color.White.copy(alpha = 0.14f),
                crystalGlassWash = Brush.verticalGradient(
                    0.00f to Color.White.copy(alpha = 0.10f),
                    1.00f to Color.Transparent
                ),
                crystalBottomVignette = Brush.verticalGradient(
                    0.52f to Color.Transparent,
                    1.00f to Color.Black.copy(alpha = 0.34f)
                ),
                crystalLipSpecularBrush = pureGlassTopLipBrush(onyxTheme),
                crystalOuterRimColor = Color.White.copy(alpha = if (isAmoled) 0.26f else 0.30f),
                crystalInnerLipGlowColor = Color.White.copy(alpha = 0.14f),
                crystalSheenColor = Color.White.copy(alpha = 0.10f),
                crystalPillSurface = (if (isAmoled) Color(0xFF0E1016) else Color(0xFF121622)).copy(alpha = 0.86f),
                crystalPillBorder = Color.White.copy(alpha = if (isAmoled) 0.18f else 0.22f),
                mouthInnerShadowColor = Color.Black.copy(alpha = 0.26f),
                bottomDepthColor = Color.Black.copy(alpha = 0.18f),
                cardEdgeStrokeColor = Color.White.copy(alpha = 0.46f),
                cardBackEdgeStrokeColor = Color.White.copy(alpha = 0.28f),
                placeholderMidColor = if (isAmoled) Color(0xFF141821) else Color(0xFF1B2231),
                placeholderFarColor = if (isAmoled) Color(0xFF0F1219) else Color(0xFF151B27),
                titleColor = Color(0xFFF6F7FB),
                subtitleColor = Color(0xFFBFC7D6),
                indicatorAccentColor = accent,
                indicatorHaloColor = Color.Black.copy(alpha = 0.58f),
                indicatorLastRingColor = Color.White.copy(alpha = 0.78f)
            )
        }
    }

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
    val backTabPath = Path().apply { buildFolioBackTabPath(size, density, geo) }
    val frontFlapPath = Path().apply { buildFolioFrontFlapContour(size, density, geo, lipOnly = false) }
    val lipPath = Path().apply { buildFolioFrontFlapContour(size, density, geo, lipOnly = true) }

    val stackTopPx = with(density) { geo.stackTopPaddingDp.dp.toPx() }
    val frontInsetPx = with(density) { geo.cardFrontHorizontalInsetDp.dp.toPx() }
    val sheetTopCornerPx = with(density) { geo.cardCornerTopDp.dp.toPx() }
    val sheetBotCornerPx = with(density) { geo.cardCornerBottomDp.dp.toPx() }

    val back3InsetPx = frontInsetPx + with(density) { geo.cardBackExtraInsetDp.dp.toPx() }
    val back3W = (size.width - back3InsetPx * 2f).coerceAtLeast(0f)
    val back3H = if (isMini) size.height * 0.74f else size.height * 0.72f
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
    private var lastExtraScale: Float = 1f
    private var cachedBrush: ShaderBrush? = null

    fun getOrCreate(bitmap: ImageBitmap?, size: Size, extraScale: Float = 1f): ShaderBrush? {
        if (bitmap == null) {
            lastBitmap = null
            lastSize = Size.Unspecified
            lastExtraScale = 1f
            cachedBrush = null
            return null
        }
        if (bitmap === lastBitmap && size == lastSize && extraScale == lastExtraScale) {
            return cachedBrush
        }
        val next = createCroppedImageShaderBrush(bitmap, size, extraScale)
        lastBitmap = bitmap
        lastSize = size
        lastExtraScale = extraScale
        cachedBrush = next
        return next
    }
}

private data class FolioThemeCacheKey(
    val appUiTheme: AppUiTheme,
    val glassStyle: HudGlassStyle,
    val isLightTheme: Boolean,
    val baseThemeMode: AppBaseThemeMode,
    val accentColor: Color,
    val modalSurfaceColor: Color,
    val appThemePalette: AppThemePalette,
    val primaryTextColor: Color,
    val isPureGlassActive: Boolean,
    val borderGlowIntensity: Float,
    val enableFolderEffects: Boolean,
    val enableBackdropBlur: Boolean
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
                width = geo.innerLipGlowWidthDp.dp.toPx(),
                cap = StrokeCap.Round
            )
            val specularLipStroke = Stroke(
                width = geo.lipStrokeWidthDp.dp.toPx(),
                cap = StrokeCap.Round
            )
            val outerRimStroke = Stroke(width = baseOuterRimWidthDp.dp.toPx())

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
            if (themeKey.appUiTheme != AppUiTheme.MATERIAL_EXPRESSIVE && themeKey.enableFolderEffects && themeKey.enableBackdropBlur) {
                drawPath(lipPath, color = themeSpec.frostInnerLipGlowColor, style = innerGlowStroke)
                drawPath(lipPath, brush = themeSpec.frostLipSpecularBrush, style = specularLipStroke)
            }
            // Keep only the lower perimeter overlapped by the front flap in the foreground bitmap;
            // the upper tab/shoulder rim renders in the background pass so rising selected thumbnails
            // never show the backwall stroke cutting across their faces.
            clipPath(frontFlapPath) {
                if (themeKey.appUiTheme == AppUiTheme.PURE_GLASS && themeKey.enableBackdropBlur) {
                    val pureRimStroke = Stroke(
                        width = (1.15f + themeKey.borderGlowIntensity * 0.25f).dp.toPx() * 2f
                    )
                    val pureRimBrush = buildPureGlassDiagonalRimBrush(
                        isLight = themeKey.isLightTheme,
                        glow = themeKey.borderGlowIntensity,
                        accent = themeKey.accentColor
                    )
                    drawPath(frontFlapPath, brush = pureRimBrush, style = pureRimStroke)
                } else if (themeKey.appUiTheme == AppUiTheme.PURE_GLASS && !themeKey.enableBackdropBlur) {
                    drawPath(frontFlapPath, color = baseOuterRimColor, style = Stroke(width = 1.dp.toPx() * 2f))
                } else {
                    drawPath(backTabPath, color = baseOuterRimColor, style = outerRimStroke)
                }
            }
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
 * (`Classic`, `Mini`, `Sleeve`) and `Glass Pockets` so badge text stays sharp and unclipped over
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
            val isM3E = onyxTheme.isMaterialExpressive
            val newBg = if (isM3E) {
                onyxTheme.m3PrimaryContainer
            } else if (isLight) {
                Color(0xFFFFFFFF)
            } else {
                Color(0xFF1C2029)
            }
            val newBorder = if (isM3E) {
                Color.Transparent
            } else if (isLight) {
                onyxTheme.primaryTextColor.copy(alpha = 0.24f)
            } else {
                Color.White.copy(alpha = 0.34f)
            }
            val newText = if (isM3E) {
                onyxTheme.m3OnPrimaryContainer
            } else if (isLight) {
                Color(0xFF161920)
            } else {
                Color(0xFFF6F7FB)
            }
            val isAureolePill = onyxTheme.isAureoleTheme
            val aureolePillColors = if (isAureolePill) resolveAureoleExtraColors(isLight) else null
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(pillShape)
                    .background(if (isAureolePill && aureolePillColors != null) aureolePillColors.scarfBlue.copy(alpha = if (isLight) 0.92f else 0.88f) else newBg)
                    .then(
                        if (!isM3E && !isAureolePill) {
                            Modifier.border(
                                width = borderWidth,
                                color = newBorder,
                                shape = pillShape
                            )
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = horizontalPad, vertical = verticalPad)
            ) {
                OnyxAutoSizeText(
                    text = stringResource(R.string.badge_new),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    maxFontSize = 7.5.sp,
                    minFontSize = 5.sp,
                    letterSpacing = labelLetterSpacing,
                    lineHeight = labelLineHeight,
                    maxLines = 1,
                    softWrap = false,
                    style = FolioBadgeTextStyle,
                    color = if (isAureolePill) Color(0xFF142130) else newText
                )
            }
        }
        if (showLast) {
            val isM3E = onyxTheme.isMaterialExpressive
            val isAureolePill = onyxTheme.isAureoleTheme
            val aureolePillColors = if (isAureolePill) resolveAureoleExtraColors(isLight) else null
            val lastBg = if (isAureolePill) {
                if (isLight) Color(0xFFF8EED6) else Color(0xFF332D22)
            } else if (isM3E) {
                onyxTheme.m3TertiaryContainer
            } else if (isLight) {
                Color(0xFF161920)
            } else {
                val accent = onyxTheme.accentColor
                if (isWireframe || accent.luminance() < 0.28f) Color(0xFFF4F6FA) else accent
            }
            val lastText = if (isAureolePill) {
                if (isLight) Color(0xFF4C3A16) else Color(0xFFF3DFB1)
            } else if (isM3E) {
                onyxTheme.m3OnTertiaryContainer
            } else if (lastBg.luminance() > 0.52f) {
                Color(0xFF0E1015)
            } else {
                Color.White
            }
            val lastBorder = if (isAureolePill && aureolePillColors != null) {
                aureolePillColors.staffGold.copy(alpha = 0.78f)
            } else if (isM3E) {
                Color.Transparent
            } else if (isLight) {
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
                    .then(
                        if (!isM3E) {
                            Modifier.border(
                                width = borderWidth,
                                color = lastBorder,
                                shape = pillShape
                            )
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = horizontalPad, vertical = verticalPad)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (isAureolePill) {
                        AureoleEarringGlint(
                            isLight = isLight,
                            modifier = Modifier.size(width = 4.dp, height = 7.dp)
                        )
                    }
                    OnyxAutoSizeText(
                        text = stringResource(R.string.badge_last),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        maxFontSize = 7.5.sp,
                        minFontSize = 5.sp,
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
}

/**
 * Entry point rendering Onyx's three signature `Folio` Home folder styles:
 * - [FolioFolderStyle.CLASSIC]: 2-column silky frosted acrylic (2 real RGB_565 thumbs + Canvas Sheet 3)
 * - [FolioFolderStyle.MINI]: 3-column compact frosted folio (1 real RGB_565 thumb + Canvas Sheets 2 & 3)
 * - [FolioFolderStyle.UNBOUND]: 2-column tabbed Folio Classic visual identity in an organic scatter row (`FOLIO_UNBOUND_SALT`)
 *
 * Deep GPU/recomposition optimizations (60–144Hz):
 * - ZERO `BoxWithConstraints` subcomposition
 * - ZERO `Modifier.clip(GenericShape)` / `clipPath` / `ClipOp.Difference` subtree clipping
 * - ZERO `Modifier.shadow(..., customShape)`
 * - ZERO `CompositingStrategy.Offscreen` / `BlendMode.DstIn`
 * - ZERO `collectIsPressedAsState` or layout-invalidating press animations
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
    selectionProgressState: State<Float> = rememberFolderSelectionProgress(isSelected),
    sleeveColumnIndex: Int = 0,
    onSleevePressChange: ((Boolean) -> Unit)? = null,
    sleeveUsesScatterRow: Boolean = false,
    sleeveBaseZIndex: Float = 0f
) {
    if (style == FolioFolderStyle.UNBOUND) {
        OnyxFolioUnboundCard(
            data = data,
            isSelected = isSelected,
            isPinned = isPinned,
            isMultiSelectMode = isMultiSelectMode,
            onClick = onClick,
            onLongClick = onLongClick,
            selectionProgressState = selectionProgressState,
            onPressChange = onSleevePressChange,
            usesScatterRow = sleeveUsesScatterRow,
            baseZIndex = sleeveBaseZIndex
        )
        return
    }
    val isMini = style == FolioFolderStyle.MINI
    val isClassic = style == FolioFolderStyle.CLASSIC
    val geo = when {
        isMini -> FolioMiniGeometry
        isClassic -> FolioClassicGeometry
        else -> FolioRegularGeometry
    }
    val sheetShape = when {
        isMini -> FolioMiniSheetShape
        isClassic -> FolioClassicSheetShape
        else -> FolioRegularSheetShape
    }

    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val themeKey = remember(
        onyxTheme.appUiTheme,
        onyxTheme.glassStyle,
        onyxTheme.isLightTheme,
        onyxTheme.baseThemeMode,
        onyxTheme.accentColor,
        onyxTheme.modalSurfaceColor,
        onyxTheme.appThemePalette,
        onyxTheme.primaryTextColor,
        onyxTheme.isPureGlassActive,
        onyxTheme.borderGlowIntensity,
        onyxTheme.enableFolderEffects,
        onyxTheme.enableBackdropBlur
    ) {
        FolioThemeCacheKey(
            appUiTheme = onyxTheme.appUiTheme,
            glassStyle = onyxTheme.glassStyle,
            isLightTheme = onyxTheme.isLightTheme,
            baseThemeMode = onyxTheme.baseThemeMode,
            accentColor = onyxTheme.accentColor,
            modalSurfaceColor = onyxTheme.modalSurfaceColor,
            appThemePalette = onyxTheme.appThemePalette,
            primaryTextColor = onyxTheme.primaryTextColor,
            isPureGlassActive = onyxTheme.isPureGlassActive,
            borderGlowIntensity = onyxTheme.borderGlowIntensity,
            enableFolderEffects = onyxTheme.enableFolderEffects,
            enableBackdropBlur = onyxTheme.enableBackdropBlur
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
        enabled = onyxTheme.enableFolderEffects && !onyxTheme.isMaterialExpressive
    )

    val baseOuterRimColor = themeSpec.backRimColor
    val baseOuterRimWidthDp = geo.outerRimWidthDp
    val accentColor = if (onyxTheme.isMaterialExpressive) onyxTheme.m3Primary else onyxTheme.accentColor
    val m3eEnabled = onyxTheme.isMaterialExpressive && onyxTheme.enableFolderEffects
    val m3eSeedColor = rememberCachedThumbnailSeedColor(
        video = frontVideo,
        enabled = m3eEnabled
    )
    val m3ePastels = remember(m3eSeedColor, onyxTheme, m3eEnabled, data.bucketId, data.name) {
        if (m3eEnabled) {
            resolveM3eFolderPastelPair(
                seedColor = m3eSeedColor,
                onyxTheme = onyxTheme,
                fallbackKey = data.bucketId.ifBlank { data.name }
            )
        } else null
    }
    val folioSubtitleColor = when {
        onyxTheme.isMaterialExpressive && isSelected -> onyxTheme.m3OnSecondaryContainer.copy(alpha = 0.82f)
        m3ePastels != null -> m3ePastels.subtitleColor
        else -> themeSpec.subtitleColor
    }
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
                val outerRimStroke = Stroke(width = baseOuterRimWidthDp.dp.toPx())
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
                    val blurBrush = shaderBrushHolder.getOrCreate(glowBitmapState.value, size)
                    drawPath(
                        backTabPath,
                        color = if (m3ePastels != null) m3ePastels.backSurface else themeSpec.backBaseColor
                    )
                    if (blurBrush != null) {
                        drawPath(backTabPath, brush = blurBrush)
                        drawPath(backTabPath, brush = themeSpec.backWashOverlay)
                    }
                    drawPath(backTabPath, color = baseOuterRimColor, style = outerRimStroke)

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
                        if (isMini) Modifier.fillMaxHeight(0.74f) else Modifier.fillMaxHeight(0.72f)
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
                    dimAlpha = 0.19f,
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
                        if (isMini) Modifier.fillMaxHeight(0.70f) else Modifier.fillMaxHeight(0.66f)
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
                    dimAlpha = 0.12f,
                    targetWidthPx = backThumbW,
                    targetHeightPx = backThumbH,
                    modifier = midModifier
                )
            }

            // Real thumbnail #1 (front sheet across Classic and Mini — feeds FrostedBlurCache)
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
                onBitmapReady = onFrontBitmapReady,
                modifier = frontModifier
            )
        }

        // Foreground S-curve glass wall drawn directly via GPU drawPath + ShaderBrush(ImageShader)
        val pureGlassBleedBitmap = if (onyxTheme.isPureGlassActive && onyxTheme.enableFolderEffects && onyxTheme.enableBackdropBlur) {
            rememberPureGlassBleedBitmap(frontVideo)
        } else {
            null
        }
        val pureGlassFallbackTint = resolveSolidFallbackSurfaceColor(onyxTheme, isElevated = true)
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
                        if (onyxTheme.isMaterialExpressive) {
                            val pSel = selectionProgressState.value
                            val m3FrontBase = m3ePastels?.frontSurface
                                ?: if (onyxTheme.isLightTheme) onyxTheme.m3SurfaceContainerLowest else onyxTheme.m3SurfaceContainerHigh
                            val m3Front = lerp(
                                m3FrontBase,
                                onyxTheme.m3SecondaryContainer,
                                pSel
                            )
                            drawPath(frontFlapPath, color = m3Front)
                            drawImage(
                                image = chromeEntry.bitmap,
                                dstOffset = IntOffset(-chromeEntry.padPx, -chromeEntry.padPx),
                                dstSize = IntSize(chromeEntry.bitmap.width, chromeEntry.bitmap.height)
                            )
                        } else if (onyxTheme.isPureGlassActive) {
                            val isPureGlassTheme = onyxTheme.appUiTheme == AppUiTheme.PURE_GLASS
                            if (!onyxTheme.enableBackdropBlur) {
                                drawPath(frontFlapPath, color = pureGlassFallbackTint)
                            } else {
                                if (!isPureGlassTheme) {
                                    drawPath(frontFlapPath, color = pureGlassFallbackTint)
                                }
                                val bleedBrush = shaderBrushHolder.getOrCreate(
                                    pureGlassBleedBitmap,
                                    size,
                                    extraScale = 1.14f
                                )
                                if (bleedBrush != null) {
                                    drawPath(
                                        path = frontFlapPath,
                                        brush = bleedBrush,
                                        alpha = if (isPureGlassTheme) pureGlassBleedAlpha(onyxTheme) else 1f
                                    )
                                }
                            }
                            drawImage(
                                image = chromeEntry.bitmap,
                                dstOffset = IntOffset(-chromeEntry.padPx, -chromeEntry.padPx),
                                dstSize = IntSize(chromeEntry.bitmap.width, chromeEntry.bitmap.height)
                            )
                        } else {
                            val blurBrush = shaderBrushHolder.getOrCreate(glowBitmapState.value, size)
                            drawPath(frontFlapPath, color = themeSpec.backBaseColor)
                            if (onyxTheme.isAureoleTheme) {
                                val aureolePalette = resolveAureoleExtraColors(onyxTheme.isLightTheme)
                                val tint = aureolePalette.folderTintFor(data.bucketId.hashCode())
                                drawPath(
                                    path = frontFlapPath,
                                    color = tint.copy(alpha = if (onyxTheme.isLightTheme) 0.22f else 0.14f)
                                )
                            } else if (blurBrush != null) {
                                drawPath(frontFlapPath, brush = blurBrush)
                            } else {
                                drawPath(frontFlapPath, brush = themeSpec.frostGlowFallback)
                            }
                            drawImage(
                                image = chromeEntry.bitmap,
                                dstOffset = IntOffset(-chromeEntry.padPx, -chromeEntry.padPx),
                                dstSize = IntSize(chromeEntry.bitmap.width, chromeEntry.bitmap.height)
                            )
                            if (onyxTheme.isAureoleTheme) {
                                val gold = resolveAureoleExtraColors(onyxTheme.isLightTheme).staffGold
                                drawPath(
                                    path = frontFlapPath,
                                    color = gold.copy(alpha = if (onyxTheme.isLightTheme) 0.56f else 0.42f),
                                    style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round)
                                )
                            }
                        }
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
                    .padding(
                        start = horizPad,
                        end = if (onyxTheme.isAureoleTheme) horizPad + 16.dp else horizPad,
                        bottom = bottomPad
                    )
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
                            contentDescription = stringResource(R.string.cd_pinned),
                            tint = folioSubtitleColor.copy(alpha = 0.85f),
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
                        color = folioSubtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (onyxTheme.isAureoleTheme) {
                AureoleCoatButtonDots(
                    isLight = onyxTheme.isLightTheme,
                    dotSize = if (isMini) 2.8.dp else 3.2.dp,
                    spacing = 3.5.dp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = horizPad, bottom = bottomPad + 2.dp)
                )
            }

            // Open top-right notch badges: opaque high-contrast pills across Classic & Mini (compact)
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
                contentDescription = stringResource(R.string.cd_select_folder),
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

/**
 * Tabless frosted organic scatter card used for **`Glass Pockets -> Unbound`** (moved from
 * `Folio`'s old 3rd tab). Uses [GLASS_UNBOUND_SALT] so its tilts, overlap pairs, sizes, and
 * z-order are completely independent from `Folio -> Unbound`.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun OnyxGlassPocketUnboundCard(
    data: FolioCardData,
    isSelected: Boolean,
    isPinned: Boolean,
    isMultiSelectMode: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    selectionProgressState: State<Float>,
    onPressChange: ((Boolean) -> Unit)?,
    usesScatterRow: Boolean,
    baseZIndex: Float
) {
    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val isLight = onyxTheme.isLightTheme
    val isWireframe = onyxTheme.appThemePalette.isWireframe
    val isAmoled = onyxTheme.baseThemeMode == AppBaseThemeMode.AMOLED
    val accentColor = if (onyxTheme.isMaterialExpressive) onyxTheme.m3Primary else onyxTheme.accentColor
    val m3eEnabled = onyxTheme.isMaterialExpressive && onyxTheme.enableFolderEffects
    val m3eSeedColor = rememberCachedThumbnailSeedColor(
        video = data.frontVideo,
        enabled = m3eEnabled
    )
    val m3ePastels = remember(m3eSeedColor, onyxTheme, m3eEnabled, data.bucketId, data.name) {
        if (m3eEnabled) {
            resolveM3eFolderPastelPair(
                seedColor = m3eSeedColor,
                onyxTheme = onyxTheme,
                fallbackKey = data.bucketId.ifBlank { data.name }
            )
        } else null
    }
    val palette = onyxTheme.appThemePalette

    val poses = remember(data.folderPath, data.bucketId) {
        computeFolioSleevePoses(
            folderPath = data.folderPath,
            bucketId = data.bucketId,
            domainSalt = GLASS_UNBOUND_SALT
        )
    }
    val columnStaggerDp = 0f
    val deckSpec = remember(
        onyxTheme.isLightTheme,
        onyxTheme.baseThemeMode,
        onyxTheme.accentColor
    ) {
        resolveFolderDeckVisualSpec(onyxTheme)
    }
    val isCompactSleeve = poses.whole.widthFraction < 0.47f
    val zShadowBoostDp = if (baseZIndex > 0.5f) (if (isLight) 3.5f else 4.5f) else 0f

    val dimAlphaState = rememberUnselectedDimAlpha(isMultiSelectMode, isSelected)
    val interactionSource = remember { MutableInteractionSource() }
    val pressAnim = remember { Animatable(0f) }
    val latestOnPressChange = rememberUpdatedState(onPressChange)

    DisposableEffect(Unit) {
        onDispose { latestOnPressChange.value?.invoke(false) }
    }

    val folderEffectsEnabled = onyxTheme.enableFolderEffects
    LaunchedEffect(interactionSource, folderEffectsEnabled) {
        if (!folderEffectsEnabled) {
            pressAnim.snapTo(0f)
            return@LaunchedEffect
        }
        var pressJob: kotlinx.coroutines.Job? = null
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    latestOnPressChange.value?.invoke(true)
                    pressJob?.cancel()
                    pressJob = launch {
                        pressAnim.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = 0.66f,
                                stiffness = 620f
                            )
                        )
                    }
                }
                is PressInteraction.Release,
                is PressInteraction.Cancel -> {
                    latestOnPressChange.value?.invoke(false)
                    pressJob?.cancel()
                    pressJob = launch {
                        pressAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = 0.60f,
                                stiffness = 340f
                            )
                        )
                    }
                }
            }
        }
    }

    val backPocketBrush = remember(isLight, isWireframe, isAmoled, palette, onyxTheme.modalSurfaceColor) {
        if (isLight) {
            val base = if (isWireframe) {
                Color(0xFFE3E7EE)
            } else {
                lerp(onyxTheme.modalSurfaceColor.copy(alpha = 1f), onyxTheme.primaryTextColor, 0.08f)
            }
            Brush.verticalGradient(
                0f to lerp(base, onyxTheme.primaryTextColor, 0.04f),
                1f to base
            )
        } else {
            val base = when {
                isWireframe -> Color(0xFF151922)
                isAmoled -> Color(0xFF141821)
                else -> lerp(palette.surfaceElevated.copy(alpha = 1f), Color(0xFF0A0C12), 0.30f)
            }
            Brush.verticalGradient(
                0f to lerp(base, Color.White, 0.05f),
                1f to base
            )
        }
    }
    val frontPocketOpaqueColor = remember(
        onyxTheme.isMaterialExpressive,
        onyxTheme.m3SurfaceContainerLowest,
        onyxTheme.m3SurfaceContainerHigh,
        onyxTheme.m3SecondaryContainer,
        m3ePastels,
        isSelected,
        isLight,
        isWireframe,
        isAmoled,
        palette,
        onyxTheme.modalSurfaceColor
    ) {
        if (onyxTheme.isMaterialExpressive) {
            when {
                isSelected -> onyxTheme.m3SecondaryContainer
                m3ePastels != null -> m3ePastels.frontSurface
                isLight -> onyxTheme.m3SurfaceContainerLowest
                else -> onyxTheme.m3SurfaceContainerHigh
            }
        } else if (isLight) {
            if (isWireframe) {
                Color(0xFFF7F8FB)
            } else {
                lerp(onyxTheme.modalSurfaceColor.copy(alpha = 1f), Color.White, 0.28f).copy(alpha = 1f)
            }
        } else {
            when {
                isWireframe -> Color(0xFF101319)
                isAmoled -> Color(0xFF0E1117)
                else -> lerp(palette.surfaceCard.copy(alpha = 1f), Color(0xFF090B10), 0.20f).copy(alpha = 1f)
            }
        }
    }
    val frontSleeveBrush = remember(isLight, isWireframe, isAmoled, palette, onyxTheme.modalSurfaceColor) {
        if (isLight) {
            val top = if (isWireframe) Color(0xFFFFFFFF) else lerp(onyxTheme.modalSurfaceColor.copy(alpha = 1f), Color.White, 0.55f)
            val bot = if (isWireframe) Color(0xFFF3F5F8) else lerp(onyxTheme.modalSurfaceColor.copy(alpha = 1f), onyxTheme.primaryTextColor, 0.03f)
            Brush.verticalGradient(
                0f to top.copy(alpha = 1f),
                1f to bot.copy(alpha = 1f)
            )
        } else {
            val base = when {
                isWireframe -> Color(0xFF101319)
                isAmoled -> Color(0xFF0E1117)
                else -> lerp(palette.surfaceCard.copy(alpha = 1f), Color(0xFF090B10), 0.20f)
            }
            Brush.verticalGradient(
                0f to lerp(base, Color.White, 0.06f).copy(alpha = 1f),
                0.55f to base.copy(alpha = 1f),
                1f to lerp(base, Color.Black, 0.14f).copy(alpha = 1f)
            )
        }
    }
    val lipSpecularBrush = remember(isLight, isWireframe) {
        if (isLight) {
            Brush.horizontalGradient(
                0.00f to Color.White.copy(alpha = 0.65f),
                0.28f to Color.White.copy(alpha = 0.95f),
                0.52f to Color.White.copy(alpha = 1.00f),
                0.78f to Color.White.copy(alpha = 0.92f),
                1.00f to Color.White.copy(alpha = 0.60f)
            )
        } else {
            val peak = if (isWireframe) 0.48f else 0.40f
            Brush.horizontalGradient(
                0.00f to Color.White.copy(alpha = 0.10f),
                0.26f to Color.White.copy(alpha = peak * 0.85f),
                0.52f to Color.White.copy(alpha = peak),
                0.78f to Color.White.copy(alpha = peak * 0.82f),
                1.00f to Color.White.copy(alpha = 0.09f)
            )
        }
    }
    val sleevePerimeterColor = remember(isLight, isWireframe, onyxTheme.primaryTextColor) {
        if (isLight) {
            onyxTheme.primaryTextColor.copy(alpha = if (isWireframe) 0.26f else 0.13f)
        } else {
            Color.White.copy(alpha = if (isWireframe) 0.26f else 0.15f)
        }
    }
    val backCradleBorderColor = remember(isLight, isWireframe, onyxTheme.primaryTextColor) {
        if (isLight) {
            onyxTheme.primaryTextColor.copy(alpha = if (isWireframe) 0.18f else 0.09f)
        } else {
            Color.White.copy(alpha = if (isWireframe) 0.18f else 0.10f)
        }
    }
    val lipCastShadowBrush = remember(isLight) {
        val alpha = if (isLight) 0.12f else 0.34f
        Brush.verticalGradient(
            0f to Color.Transparent,
            1f to Color.Black.copy(alpha = alpha)
        )
    }
    val cardEdgeColor = if (isLight) Color.White.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.28f)
    val frontEdgeColor = if (isLight) Color.White.copy(alpha = 0.98f) else Color.White.copy(alpha = 0.42f)
    val placeholderBg = if (isLight) {
        lerp(onyxTheme.modalSurfaceColor.copy(alpha = 1f), onyxTheme.primaryTextColor, 0.09f)
    } else {
        lerp(palette.surfaceElevated.copy(alpha = 1f), Color.White, 0.04f)
    }
    val titleColor = when {
        onyxTheme.isMaterialExpressive && isSelected -> onyxTheme.m3OnSecondaryContainer
        onyxTheme.isMaterialExpressive -> onyxTheme.m3OnSurface
        isLight -> onyxTheme.primaryTextColor
        else -> Color(0xFFF6F7FB)
    }
    val subtitleColor = when {
        onyxTheme.isMaterialExpressive && isSelected -> onyxTheme.m3OnSecondaryContainer.copy(alpha = 0.82f)
        m3ePastels != null -> m3ePastels.subtitleColor
        onyxTheme.isMaterialExpressive -> onyxTheme.m3OnSurfaceVariant
        isLight -> onyxTheme.secondaryTextColor
        else -> Color(0xFFBFC5D2)
    }

    Box(
        modifier = Modifier
            .then(
                if (usesScatterRow) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.16f)
                }
            )
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.ModulateAlpha
                clip = false
                val press = pressAnim.value
                val sel = selectionProgressState.value
                // In scatter-row mode, real (x, y) lives in Layout.placeRelativeWithLayer so hit-testing
                // matches visual pixels across overlapped corners. Only dynamic lift runs in graphicsLayer.
                val restingX = if (usesScatterRow) 0f else poses.whole.offsetXDp.dp.toPx()
                val restingYDp = if (usesScatterRow) 0f else poses.whole.offsetYDp + columnStaggerDp
                val liftYDp = -4f * press - 2.5f * sel
                translationX = restingX
                translationY = (restingYDp + liftYDp).dp.toPx()
                val baseScale = if (usesScatterRow) 1f else poses.whole.scale
                val pressScale = baseScale + (1.03f - baseScale) * press
                val s = pressScale * (1f + (OnyxMotion.SelectedFolderLiftScale - 1f) * sel)
                scaleX = s
                scaleY = s
                val straightenFactor = (0.65f * press + 0.25f * sel).coerceIn(0f, 0.85f)
                rotationZ = poses.whole.rotationDeg * (1f - straightenFactor)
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
            .testTag("folder_folio_${data.bucketId}")
    ) {
        // Subtle tabless back-sleeve cradle seated behind the tucked cards
        Box(
            modifier = Modifier
                .zIndex(0f)
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.66f)
                .graphicsLayer {
                    shape = FolioSleeveBackShape
                    clip = true
                    shadowElevation = 0f
                }
                .then(
                    if (m3ePastels != null) Modifier.background(m3ePastels.backSurface)
                    else Modifier.background(backPocketBrush)
                )
                .border(0.75.dp, backCradleBorderColor, FolioSleeveBackShape)
        )

        // Tucked video frames: unclipped upper & side headroom (bottom tucked behind front sleeve pocket)
        Box(
            modifier = Modifier
                .zIndex(2f)
                .matchParentSize()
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
            // Back card (always rendered; uses Fanned's frosted ghost placeholder when folder has < 3 videos)
            FolioSleeveTuckedCard(
                video = data.thirdVideo,
                pose = poses.back,
                isSingleVideoFolder = false,
                fallbackFill = deckSpec.ghostFarFillColor.copy(alpha = 1f),
                edgeStrokeColor = if (data.thirdVideo != null) cardEdgeColor else deckSpec.ghostFarBorderColor,
                dimAlpha = 0.22f,
                shadowElevationDp = 0f,
                targetWidthPx = 240,
                targetHeightPx = 160,
                pressAnim = pressAnim,
                selectionProgressState = selectionProgressState,
                ghostSpec = if (data.thirdVideo == null) deckSpec else null,
                isFarBackGhost = true,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = poses.back.topPeekDp.dp)
            )

            // Middle card (always rendered; uses Fanned's frosted ghost placeholder when folder has < 2 videos)
            FolioSleeveTuckedCard(
                video = data.secondVideo,
                pose = poses.middle,
                isSingleVideoFolder = false,
                fallbackFill = deckSpec.ghostMidFillColor.copy(alpha = 1f),
                edgeStrokeColor = if (data.secondVideo != null) cardEdgeColor else deckSpec.ghostMidBorderColor,
                dimAlpha = 0.11f,
                shadowElevationDp = 0f,
                targetWidthPx = 240,
                targetHeightPx = 160,
                pressAnim = pressAnim,
                selectionProgressState = selectionProgressState,
                ghostSpec = if (data.secondVideo == null) deckSpec else null,
                isFarBackGhost = false,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = poses.middle.topPeekDp.dp)
            )

            // Front card (primary video thumbnail — always blooms cleanly with the 3-card stack)
            FolioSleeveTuckedCard(
                video = data.frontVideo,
                pose = poses.front,
                isSingleVideoFolder = false,
                fallbackFill = placeholderBg,
                edgeStrokeColor = frontEdgeColor,
                dimAlpha = 0f,
                shadowElevationDp = 0f,
                targetWidthPx = 360,
                targetHeightPx = 240,
                pressAnim = pressAnim,
                selectionProgressState = selectionProgressState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = poses.front.topPeekDp.dp)
            )
        }

        // Soft cast shadow just above the front sleeve lip separating pocket from tucked cards
        Box(
            modifier = Modifier
                .zIndex(4f)
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.54f)
                .drawWithCache {
                    val shadowH = 12.dp.toPx()
                    onDrawBehind {
                        drawRect(
                            brush = lipCastShadowBrush,
                            topLeft = Offset(10.dp.toPx(), -shadowH + 2.dp.toPx()),
                            size = Size((size.width - 20.dp.toPx()).coerceAtLeast(0f), shadowH)
                        )
                    }
                }
        )

        // Sleek lower-cut tabless opaque/frosted front sleeve pocket
        val isPureGlass = onyxTheme.isPureGlassActive
        val isPureGlassTheme = onyxTheme.appUiTheme == AppUiTheme.PURE_GLASS
        val pureRimBrush = remember(
            onyxTheme.appUiTheme,
            onyxTheme.enableBackdropBlur,
            isPureGlass,
            isLight,
            isAmoled,
            onyxTheme.borderGlowIntensity,
            onyxTheme.accentColor
        ) {
            if (isPureGlass && onyxTheme.enableBackdropBlur) pureGlassDirectionalRimBrush(onyxTheme) else null
        }
        val pureVeilBrush = remember(
            onyxTheme.appUiTheme,
            onyxTheme.glassStyle,
            onyxTheme.enableBackdropBlur,
            isPureGlass,
            isLight,
            isAmoled
        ) {
            if (isPureGlass && onyxTheme.enableBackdropBlur) pureGlassFrostedVeilBrush(onyxTheme) else null
        }
        val pureLipBrush = remember(
            onyxTheme.appUiTheme,
            onyxTheme.enableBackdropBlur,
            onyxTheme.enableFolderEffects,
            isPureGlass,
            isLight,
            isAmoled,
            onyxTheme.borderGlowIntensity
        ) {
            if (isPureGlass && onyxTheme.enableBackdropBlur && onyxTheme.enableFolderEffects) pureGlassTopLipBrush(onyxTheme) else null
        }
        val solidFallbackFill = resolveSolidFallbackSurfaceColor(onyxTheme, isElevated = true)
        val solidFallbackBorder = resolveSolidFallbackBorderColor(onyxTheme)
        Box(
            modifier = Modifier
                .zIndex(5f)
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.54f)
                .graphicsLayer {
                    shape = FolioSleeveFrontShape
                    clip = true
                    val baseShadow = (if (isLight) 4f else 6f) + zShadowBoostDp
                    shadowElevation = baseShadow.dp.toPx()
                    ambientShadowColor = Color.Black.copy(alpha = if (isLight) 0.17f else 0.50f)
                    spotShadowColor = Color.Black.copy(alpha = if (isLight) 0.24f else 0.65f)
                }
                .then(
                    if (onyxTheme.isMaterialExpressive) {
                        Modifier.background(frontPocketOpaqueColor)
                    } else if (isPureGlass) {
                        if (!onyxTheme.enableBackdropBlur) {
                            Modifier.background(solidFallbackFill)
                        } else if (isPureGlassTheme) {
                            // Clear optical glass sleeve lets tucked thumbnails show softly through
                            Modifier
                        } else {
                            // Layer A — Safe Anti-Ghosting Base strictly underneath blurred own-thumbnail
                            Modifier.background(onyxTheme.backgroundCanvasColor)
                        }
                    } else {
                        Modifier
                            .background(frontPocketOpaqueColor)
                            .background(frontSleeveBrush)
                    }
                )
                .drawWithCache {
                    val outerOutline = FolioSleeveFrontShape.createOutline(size, layoutDirection, this)
                    val rimStroke = Stroke(width = (if (isPureGlass && onyxTheme.enableBackdropBlur) 1.25.dp else if (isPureGlass) 1.dp else 0.75.dp).toPx() * 2f)
                    val selStroke = Stroke(width = 1.8.dp.toPx())
                    val lipY = 0.75.dp.toPx()
                    val lipInset = 12.dp.toPx()
                    val lipStrokePx = 1.15.dp.toPx()
                    onDrawWithContent {
                        drawContent()
                        if (pureRimBrush != null) {
                            drawOutline(
                                outline = outerOutline,
                                brush = pureRimBrush,
                                style = rimStroke
                            )
                        } else {
                            drawOutline(
                                outline = outerOutline,
                                color = if (isPureGlass) solidFallbackBorder else sleevePerimeterColor,
                                style = rimStroke
                            )
                        }
                        // Tactile specular top lip highlight
                        if (onyxTheme.enableFolderEffects && onyxTheme.enableBackdropBlur) {
                            drawLine(
                                brush = pureLipBrush ?: lipSpecularBrush,
                                start = Offset(lipInset, lipY),
                                end = Offset((size.width - lipInset).coerceAtLeast(lipInset), lipY),
                                strokeWidth = lipStrokePx,
                                cap = StrokeCap.Round
                            )
                        }
                        val sel = selectionProgressState.value.coerceIn(0f, 1f)
                        if (sel > 0.001f) {
                            drawOutline(
                                outline = outerOutline,
                                color = accentColor.copy(alpha = sel),
                                style = selStroke
                            )
                        }
                    }
                }
        ) {
            if (isPureGlass && pureVeilBrush != null) {
                if (onyxTheme.enableFolderEffects) {
                    // Layer B — Blurred Own-Thumbnail Color Bleed
                    PureGlassBlurredThumbnailLayer(
                        video = data.frontVideo,
                        fallbackTint = if (isLight) Color(0xFFEEF3FA) else Color(0xFF0B0E14),
                        alpha = pureGlassBleedAlpha(onyxTheme),
                        drawOpaqueBacking = !isPureGlassTheme,
                        modifier = Modifier.matchParentSize()
                    )
                }
                // Layer C — Translucent Frosted Glass Veil
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(pureVeilBrush)
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    // Keep >= 12.5.dp horizontal inset so <= 11.dp side overlap never touches title text
                    .padding(horizontal = 13.dp, vertical = if (isCompactSleeve) 10.5.dp else 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = data.name,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (isCompactSleeve) 13.5.sp else 14.5.sp,
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isPinned) {
                        Spacer(modifier = Modifier.width(3.5.dp))
                        Icon(
                            imageVector = OnyxPinTopIcon,
                            contentDescription = stringResource(R.string.cd_pinned),
                            tint = subtitleColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(if (isCompactSleeve) 11.dp else 12.dp)
                        )
                    }
                }
                if (data.subtitleText.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = data.subtitleText,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = if (isCompactSleeve) 10.2.sp else 11.sp,
                        color = subtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Top-right status badges always stay layered cleanly above blooming tucked cards
        if (data.showNew || data.showLast) {
            FolioCompactStatusPills(
                showNew = data.showNew,
                showLast = data.showLast,
                compact = isCompactSleeve,
                modifier = Modifier
                    .zIndex(10f)
                    .align(Alignment.TopEnd)
                    .padding(top = 0.dp, end = 2.dp)
            )
        }

        OnyxFolderOverlayCheckbox(
            visible = isMultiSelectMode,
            isSelected = isSelected,
            contentDescription = stringResource(R.string.cd_select_folder),
            accentColor = accentColor,
            compact = isCompactSleeve,
            modifier = Modifier
                .zIndex(12f)
                .align(Alignment.TopStart)
                .padding(top = 2.dp, start = 4.dp)
        )
    }
}

@Composable
private fun FolioSleeveTuckedCard(
    video: VideoItem?,
    pose: FolioSleeveCardPose,
    isSingleVideoFolder: Boolean,
    fallbackFill: Color,
    edgeStrokeColor: Color,
    dimAlpha: Float,
    shadowElevationDp: Float,
    targetWidthPx: Int,
    targetHeightPx: Int,
    pressAnim: Animatable<Float, *>,
    selectionProgressState: State<Float>,
    ghostSpec: FolderDeckVisualSpec? = null,
    isFarBackGhost: Boolean = false,
    modifier: Modifier = Modifier
) {
    val cardModifier = modifier
        .fillMaxWidth(pose.widthFraction)
        .fillMaxHeight(0.68f)
        .graphicsLayer {
            clip = false
            shape = FolioSleeveCardShape
            shadowElevation = if (shadowElevationDp > 0f) shadowElevationDp.dp.toPx() else 0f
            val press = pressAnim.value.coerceIn(0f, 1.15f)
            val sel = selectionProgressState.value.coerceIn(0f, 1.15f)
            // Continuous 120–144Hz openProgress: 0f rest -> 1f selected -> 1.10f selected+pressed
            // (unselected press gives tactile response to 0.55f while selection opens fully to 1.0f)
            val pressBoost = 0.55f + (0.10f - 0.55f) * sel.coerceIn(0f, 1f)
            val openProgress = (sel + pressBoost * press).coerceIn(0f, 1.18f)

            val scaleDelta = if (isSingleVideoFolder) 0.035f else pose.openScaleDelta
            val scaleBoost = 1f + scaleDelta * openProgress
            scaleX = scaleBoost
            scaleY = scaleBoost

            // Bolder asymmetric splay & drift across all 3 cards (real + empty placeholders)
            val liftDp = if (isSingleVideoFolder) pose.singleOpenLiftDp else pose.openLiftDp
            val tiltDeltaDeg = if (isSingleVideoFolder) pose.singleOpenTiltDeltaDeg else pose.openTiltDeltaDeg

            val parentWidthPx = size.width / pose.widthFraction.coerceAtLeast(0.5f)
            val maxShiftPx = (((parentWidthPx - size.width) * 0.5f) + 24.dp.toPx()).coerceAtLeast(0f)
            val desiredShiftPx = (pose.offsetXDp + pose.openDriftXDp * openProgress).dp.toPx()
            translationX = desiredShiftPx.coerceIn(-maxShiftPx, maxShiftPx)

            translationY = (liftDp * openProgress).dp.toPx()
            rotationZ = pose.rotationDeg + tiltDeltaDeg * openProgress
        }

    if (video == null && ghostSpec != null) {
        val verticalSheenBrush = remember(ghostSpec.ghostSpecularColor, isFarBackGhost) {
            val topSheenAlpha = if (isFarBackGhost) 0.45f else 0.75f
            Brush.verticalGradient(
                0.0f to ghostSpec.ghostSpecularColor.copy(alpha = ghostSpec.ghostSpecularColor.alpha * topSheenAlpha),
                0.48f to Color.Transparent,
                1.0f to Color.Black.copy(alpha = if (isFarBackGhost) 0.12f else 0.06f)
            )
        }
        val topRimBrush = remember(ghostSpec.ghostSpecularColor) {
            Brush.horizontalGradient(
                0.0f to Color.Transparent,
                0.18f to ghostSpec.ghostSpecularColor,
                0.82f to ghostSpec.ghostSpecularColor,
                1.0f to Color.Transparent
            )
        }
        Box(
            modifier = cardModifier
                .clip(FolioSleeveCardShape)
                .background(fallbackFill)
                .background(verticalSheenBrush)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = topRimBrush,
                        size = Size(size.width, 0.9.dp.toPx())
                    )
                }
                .border(0.95.dp, edgeStrokeColor, FolioSleeveCardShape)
        )
    } else {
        FolioSheetCard(
            video = video,
            shape = FolioSleeveCardShape,
            fallbackFill = fallbackFill,
            edgeStrokeColor = edgeStrokeColor,
            dimAlpha = dimAlpha,
            targetWidthPx = targetWidthPx,
            targetHeightPx = targetHeightPx,
            modifier = cardModifier.then(
                if (shadowElevationDp <= 0f) {
                    Modifier.border(0.9.dp, Color.Black.copy(alpha = 0.20f), FolioSleeveCardShape)
                } else {
                    Modifier
                }
            )
        )
    }
}

/**
 * **`Folio -> Unbound`** card: unmistakable **`Folio Classic`** tabbed, color-tinted visual DNA
 * (`FolioClassicGeometry`, `backTabPath`, dynamic thumbnail-derived blurred gradient tinting on
 * back shell and curved/dipped front flap, specular `lipPath` highlight, and `Folio Classic`
 * typography) combined with `FOLIO_UNBOUND_SALT` organic scatter-row placement, uneven inner
 * card poses, unclipped upper headroom, and confident 120Hz–144Hz spring multiselect/press bloom.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OnyxFolioUnboundCard(
    data: FolioCardData,
    isSelected: Boolean,
    isPinned: Boolean,
    isMultiSelectMode: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    selectionProgressState: State<Float>,
    onPressChange: ((Boolean) -> Unit)?,
    usesScatterRow: Boolean,
    baseZIndex: Float
) {
    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val geo = FolioClassicGeometry
    val sheetShape = FolioClassicSheetShape
    val themeKey = remember(
        onyxTheme.appUiTheme,
        onyxTheme.glassStyle,
        onyxTheme.isLightTheme,
        onyxTheme.baseThemeMode,
        onyxTheme.accentColor,
        onyxTheme.modalSurfaceColor,
        onyxTheme.appThemePalette,
        onyxTheme.primaryTextColor,
        onyxTheme.isPureGlassActive,
        onyxTheme.borderGlowIntensity,
        onyxTheme.enableFolderEffects,
        onyxTheme.enableBackdropBlur
    ) {
        FolioThemeCacheKey(
            appUiTheme = onyxTheme.appUiTheme,
            glassStyle = onyxTheme.glassStyle,
            isLightTheme = onyxTheme.isLightTheme,
            baseThemeMode = onyxTheme.baseThemeMode,
            accentColor = onyxTheme.accentColor,
            modalSurfaceColor = onyxTheme.modalSurfaceColor,
            appThemePalette = onyxTheme.appThemePalette,
            primaryTextColor = onyxTheme.primaryTextColor,
            isPureGlassActive = onyxTheme.isPureGlassActive,
            borderGlowIntensity = onyxTheme.borderGlowIntensity,
            enableFolderEffects = onyxTheme.enableFolderEffects,
            enableBackdropBlur = onyxTheme.enableBackdropBlur
        )
    }
    val themeSpec = remember(themeKey) {
        resolveFolioThemeSpec(onyxTheme)
    }
    val poses = remember(data.folderPath, data.bucketId) {
        computeFolioSleevePoses(
            folderPath = data.folderPath,
            bucketId = data.bucketId,
            domainSalt = FOLIO_UNBOUND_SALT
        )
    }
    val isCompactFolder = poses.whole.widthFraction < 0.47f

    val (glowBitmapState, onFrontBitmapReady) = rememberDeferredFrostedBlur(
        video = data.frontVideo,
        targetWidthPx = 360,
        targetHeightPx = 240,
        enabled = onyxTheme.enableFolderEffects && !onyxTheme.isMaterialExpressive
    )
    val shaderBrushHolder = remember { FolioShaderBrushHolder() }
    val accentColor = if (onyxTheme.isMaterialExpressive) onyxTheme.m3Primary else onyxTheme.accentColor
    val m3eEnabled = onyxTheme.isMaterialExpressive && onyxTheme.enableFolderEffects
    val m3eSeedColor = rememberCachedThumbnailSeedColor(
        video = data.frontVideo,
        enabled = m3eEnabled
    )
    val m3ePastels = remember(m3eSeedColor, onyxTheme, m3eEnabled, data.bucketId, data.name) {
        if (m3eEnabled) {
            resolveM3eFolderPastelPair(
                seedColor = m3eSeedColor,
                onyxTheme = onyxTheme,
                fallbackKey = data.bucketId.ifBlank { data.name }
            )
        } else null
    }
    val folioUnboundSubtitleColor = when {
        onyxTheme.isMaterialExpressive && isSelected -> onyxTheme.m3OnSecondaryContainer.copy(alpha = 0.82f)
        m3ePastels != null -> m3ePastels.subtitleColor
        else -> themeSpec.subtitleColor
    }
    val lipHighlightAccent = if (onyxTheme.isLightTheme) {
        themeSpec.indicatorAccentColor
    } else {
        lerp(themeSpec.indicatorAccentColor, Color.White, 0.22f)
    }

    val dimAlphaState = rememberUnselectedDimAlpha(isMultiSelectMode, isSelected)
    val interactionSource = remember { MutableInteractionSource() }
    val pressAnim = remember { Animatable(0f) }
    val latestOnPressChange = rememberUpdatedState(onPressChange)

    DisposableEffect(Unit) {
        onDispose { latestOnPressChange.value?.invoke(false) }
    }

    val folderEffectsEnabled = onyxTheme.enableFolderEffects
    LaunchedEffect(interactionSource, folderEffectsEnabled) {
        if (!folderEffectsEnabled) {
            pressAnim.snapTo(0f)
            return@LaunchedEffect
        }
        var pressJob: kotlinx.coroutines.Job? = null
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    latestOnPressChange.value?.invoke(true)
                    pressJob?.cancel()
                    pressJob = launch {
                        pressAnim.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = 0.66f,
                                stiffness = 620f
                            )
                        )
                    }
                }
                is PressInteraction.Release,
                is PressInteraction.Cancel -> {
                    latestOnPressChange.value?.invoke(false)
                    pressJob?.cancel()
                    pressJob = launch {
                        pressAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = 0.60f,
                                stiffness = 340f
                            )
                        )
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .then(
                if (usesScatterRow) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(geo.aspectRatio)
                }
            )
            .graphicsLayer {
                compositingStrategy = if (isSelected) {
                    CompositingStrategy.Auto
                } else {
                    CompositingStrategy.ModulateAlpha
                }
                clip = false
                val press = pressAnim.value
                val sel = selectionProgressState.value
                val liftYDp = -4f * press - 2.5f * sel
                translationX = if (usesScatterRow) 0f else poses.whole.offsetXDp.dp.toPx()
                translationY = ((if (usesScatterRow) 0f else poses.whole.offsetYDp) + liftYDp).dp.toPx()
                val baseScale = if (usesScatterRow) 1f else poses.whole.scale
                val pressScale = baseScale + (1.03f - baseScale) * press
                val s = pressScale * (1f + (OnyxMotion.SelectedFolderLiftScale - 1f) * sel)
                scaleX = s
                scaleY = s
                val straightenFactor = (0.65f * press + 0.25f * sel).coerceIn(0f, 0.85f)
                rotationZ = poses.whole.rotationDeg * (1f - straightenFactor)
                alpha = if (isSelected) 1f else dimAlphaState.value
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
                val cachedGeo = getOrBuildFolioGeometry(size, this, FolioFolderStyle.CLASSIC, geo)
                val backTabPath = cachedGeo.backTabPath
                val outerRimStroke = Stroke(width = geo.outerRimWidthDp.dp.toPx())
                val isLight = onyxTheme.isLightTheme
                val shadowAlpha = when {
                    baseZIndex > 0.5f -> if (isLight) 0.16f else 0.44f
                    else -> if (isLight) 0.08f else 0.28f
                }
                val shadowColor = Color.Black.copy(alpha = shadowAlpha)
                val shadowShiftY = (if (baseZIndex > 0.5f) 4.5.dp else 2.5.dp).toPx()
                onDrawBehind {
                    val blurBrush = shaderBrushHolder.getOrCreate(glowBitmapState.value, size)
                    val sel = selectionProgressState.value
                    val press = pressAnim.value
                    // Subtle soft contour drop shadow behind tabbed shell for physical overlap depth
                    translate(left = 0f, top = shadowShiftY + (3.dp.toPx() * (press + sel * 0.6f))) {
                        drawPath(backTabPath, color = shadowColor)
                    }
                    drawPath(
                        backTabPath,
                        color = (if (m3ePastels != null) m3ePastels.backSurface else themeSpec.backBaseColor).copy(alpha = 1f)
                    )
                    if (blurBrush != null) {
                        drawPath(backTabPath, brush = blurBrush)
                        drawPath(backTabPath, brush = themeSpec.backWashOverlay)
                    }
                    drawPath(backTabPath, color = themeSpec.backRimColor, style = outerRimStroke)
                }
            }
            .testTag("folder_folio_${data.bucketId}")
    ) {
        // Unclipped upper & side headroom so rising cards bloom freely out of the tabbed folder mouth
        Box(
            modifier = Modifier
                .zIndex(2f)
                .matchParentSize()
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
            // Back card (always rendered; uses Folio Classic placeholder card when folder has < 3 videos)
            FolioUnboundTuckedCard(
                video = data.thirdVideo,
                pose = poses.back,
                shape = sheetShape,
                isSingleVideoFolder = false,
                fallbackFill = themeSpec.placeholderFarColor.copy(alpha = 1f),
                edgeStrokeColor = themeSpec.cardBackEdgeStrokeColor,
                dimAlpha = 0.19f,
                shadowElevationDp = 0f,
                targetWidthPx = 240,
                targetHeightPx = 160,
                pressAnim = pressAnim,
                selectionProgressState = selectionProgressState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = (poses.back.topPeekDp + 4f).dp)
            )

            // Middle card (always rendered; uses Folio Classic placeholder card when folder has < 2 videos)
            FolioUnboundTuckedCard(
                video = data.secondVideo,
                pose = poses.middle,
                shape = sheetShape,
                isSingleVideoFolder = false,
                fallbackFill = themeSpec.placeholderMidColor.copy(alpha = 1f),
                edgeStrokeColor = themeSpec.cardBackEdgeStrokeColor,
                dimAlpha = 0.12f,
                shadowElevationDp = 0f,
                targetWidthPx = 240,
                targetHeightPx = 160,
                pressAnim = pressAnim,
                selectionProgressState = selectionProgressState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = (poses.middle.topPeekDp + 4f).dp)
            )

            // Front card (primary video thumbnail — always blooms cleanly with the 3-card stack)
            FolioUnboundTuckedCard(
                video = data.frontVideo,
                pose = poses.front,
                shape = sheetShape,
                isSingleVideoFolder = false,
                fallbackFill = themeSpec.placeholderMidColor.copy(alpha = 1f),
                edgeStrokeColor = themeSpec.cardEdgeStrokeColor,
                dimAlpha = 0f,
                shadowElevationDp = 0f,
                targetWidthPx = 360,
                targetHeightPx = 240,
                pressAnim = pressAnim,
                selectionProgressState = selectionProgressState,
                onBitmapReady = onFrontBitmapReady,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = (poses.front.topPeekDp + 4f).dp)
            )
        }

        // Authentic Folio Classic curved/dipped front glass flap with thumbnail-derived metallic tint & specular lip
        val pureGlassBleedBitmap = if (onyxTheme.isPureGlassActive && onyxTheme.enableFolderEffects && onyxTheme.enableBackdropBlur) {
            rememberPureGlassBleedBitmap(data.frontVideo)
        } else {
            null
        }
        val pureGlassFallbackTint = resolveSolidFallbackSurfaceColor(onyxTheme, isElevated = true)
        Box(
            modifier = Modifier
                .zIndex(5f)
                .matchParentSize()
                .drawWithCache {
                    val cachedGeo = getOrBuildFolioGeometry(size, this, FolioFolderStyle.CLASSIC, geo)
                    val frontFlapPath = cachedGeo.frontFlapPath
                    val lipPath = cachedGeo.lipPath
                    val chromeEntry = getOrBuildFolioFrontChromeBitmap(
                        size = size,
                        density = this,
                        layoutDirection = layoutDirection,
                        style = FolioFolderStyle.CLASSIC,
                        geo = geo,
                        themeSpec = themeSpec,
                        themeKey = themeKey,
                        cachedGeo = cachedGeo,
                        baseOuterRimColor = themeSpec.backRimColor,
                        baseOuterRimWidthDp = geo.outerRimWidthDp
                    )
                    val selectedLipStroke = Stroke(
                        width = 1.25.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    onDrawBehind {
                        if (onyxTheme.isMaterialExpressive) {
                            val pSel = selectionProgressState.value
                            val m3FrontBase = m3ePastels?.frontSurface
                                ?: if (onyxTheme.isLightTheme) onyxTheme.m3SurfaceContainerLowest else onyxTheme.m3SurfaceContainerHigh
                            val m3Front = lerp(
                                m3FrontBase,
                                onyxTheme.m3SecondaryContainer,
                                pSel
                            )
                            drawPath(frontFlapPath, color = m3Front)
                            drawImage(
                                image = chromeEntry.bitmap,
                                dstOffset = IntOffset(-chromeEntry.padPx, -chromeEntry.padPx),
                                dstSize = IntSize(chromeEntry.bitmap.width, chromeEntry.bitmap.height)
                            )
                        } else if (onyxTheme.isPureGlassActive) {
                            val isPureGlassTheme = onyxTheme.appUiTheme == AppUiTheme.PURE_GLASS
                            if (!onyxTheme.enableBackdropBlur) {
                                drawPath(frontFlapPath, color = pureGlassFallbackTint)
                            } else {
                                if (!isPureGlassTheme) {
                                    // Layer A — Safe anti-ghosting base filled directly inside S-flap path
                                    drawPath(frontFlapPath, color = onyxTheme.backgroundCanvasColor)
                                }
                                // Layer B — Cached blurred own-thumbnail bleed via ShaderBrush inside flapPath
                                val bleedBrush = shaderBrushHolder.getOrCreate(
                                    pureGlassBleedBitmap,
                                    size,
                                    extraScale = 1.14f
                                )
                                if (bleedBrush != null) {
                                    drawPath(
                                        path = frontFlapPath,
                                        brush = bleedBrush,
                                        alpha = if (isPureGlassTheme) pureGlassBleedAlpha(onyxTheme) else 1f
                                    )
                                } else if (!isPureGlassTheme) {
                                    drawPath(frontFlapPath, color = pureGlassFallbackTint)
                                }
                            }
                            // Layer C — Frosted Pure Glass veil + top lip + rim (baked in chromeEntry)
                            drawImage(
                                image = chromeEntry.bitmap,
                                dstOffset = IntOffset(-chromeEntry.padPx, -chromeEntry.padPx),
                                dstSize = IntSize(chromeEntry.bitmap.width, chromeEntry.bitmap.height)
                            )
                        } else {
                            val blurBrush = shaderBrushHolder.getOrCreate(glowBitmapState.value, size)
                            // Guarantee 100% opaque theme-matched base backing underneath frosted sheen so
                            // overlapping cards never ghost or bleed through the front flap.
                            drawPath(frontFlapPath, color = themeSpec.backBaseColor.copy(alpha = 1f))
                            if (blurBrush != null) {
                                drawPath(frontFlapPath, brush = blurBrush)
                            } else {
                                drawPath(frontFlapPath, brush = themeSpec.frostGlowFallback)
                            }
                            drawImage(
                                image = chromeEntry.bitmap,
                                dstOffset = IntOffset(-chromeEntry.padPx, -chromeEntry.padPx),
                                dstSize = IntSize(chromeEntry.bitmap.width, chromeEntry.bitmap.height)
                            )
                        }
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
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    // Keep >= 12.5.dp horizontal inset so <= 11.dp side overlap never touches title text
                    .padding(start = 13.dp, end = 13.dp, bottom = if (isCompactFolder) 9.dp else 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = data.name,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (isCompactFolder) 12.8.sp else 13.5.sp,
                        color = themeSpec.titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isPinned) {
                        Spacer(modifier = Modifier.width(3.5.dp))
                        Icon(
                            imageVector = OnyxPinTopIcon,
                            contentDescription = stringResource(R.string.cd_pinned),
                            tint = folioUnboundSubtitleColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
                if (data.subtitleText.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(1.5.dp))
                    Text(
                        text = data.subtitleText,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = if (isCompactFolder) 9.8.sp else 10.2.sp,
                        color = folioUnboundSubtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Open top-right notch badges layered cleanly above rising cards inside rotated coordinate space
        if (data.showNew || data.showLast) {
            FolioCompactStatusPills(
                showNew = data.showNew,
                showLast = data.showLast,
                compact = isCompactFolder,
                modifier = Modifier
                    .zIndex(10f)
                    .align(Alignment.TopEnd)
                    .padding(top = 0.dp, end = 2.dp)
            )
        }

        OnyxFolderOverlayCheckbox(
            visible = isMultiSelectMode,
            isSelected = isSelected,
            contentDescription = stringResource(R.string.cd_select_folder),
            accentColor = accentColor,
            compact = isCompactFolder,
            modifier = Modifier
                .zIndex(12f)
                .align(Alignment.TopStart)
                .padding(top = 2.dp, start = 4.dp)
        )
    }
}

@Composable
private fun FolioUnboundTuckedCard(
    video: VideoItem?,
    pose: FolioSleeveCardPose,
    shape: RoundedCornerShape,
    isSingleVideoFolder: Boolean,
    fallbackFill: Color,
    edgeStrokeColor: Color,
    dimAlpha: Float,
    shadowElevationDp: Float = 0f,
    targetWidthPx: Int,
    targetHeightPx: Int,
    pressAnim: Animatable<Float, *>,
    selectionProgressState: State<Float>,
    onBitmapReady: ((ImageBitmap) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    FolioSheetCard(
        video = video,
        shape = shape,
        fallbackFill = fallbackFill,
        edgeStrokeColor = edgeStrokeColor,
        dimAlpha = dimAlpha,
        targetWidthPx = targetWidthPx,
        targetHeightPx = targetHeightPx,
        onBitmapReady = onBitmapReady,
        modifier = modifier
            .fillMaxWidth(pose.widthFraction)
            .fillMaxHeight(0.64f)
            .graphicsLayer {
                clip = false
                this.shape = shape
                shadowElevation = if (shadowElevationDp > 0f) shadowElevationDp.dp.toPx() else 0f
                val press = pressAnim.value.coerceIn(0f, 1.15f)
                val sel = selectionProgressState.value.coerceIn(0f, 1.15f)
                val pressBoost = 0.55f + (0.10f - 0.55f) * sel.coerceIn(0f, 1f)
                val openProgress = (sel + pressBoost * press).coerceIn(0f, 1.18f)

                val scaleDelta = if (isSingleVideoFolder) 0.035f else pose.openScaleDelta
                val scaleBoost = 1f + scaleDelta * openProgress
                scaleX = scaleBoost
                scaleY = scaleBoost

                val liftDp = if (isSingleVideoFolder) pose.singleOpenLiftDp else pose.openLiftDp
                val tiltDeltaDeg = if (isSingleVideoFolder) pose.singleOpenTiltDeltaDeg else pose.openTiltDeltaDeg

                val parentWidthPx = size.width / pose.widthFraction.coerceAtLeast(0.5f)
                val maxShiftPx = (((parentWidthPx - size.width) * 0.5f) + 24.dp.toPx()).coerceAtLeast(0f)
                val desiredShiftPx = (pose.offsetXDp + pose.openDriftXDp * openProgress).dp.toPx()
                translationX = desiredShiftPx.coerceIn(-maxShiftPx, maxShiftPx)

                translationY = (liftDp * openProgress).dp.toPx()
                rotationZ = pose.rotationDeg + tiltDeltaDeg * openProgress
            }
            .then(
                if (shadowElevationDp <= 0f) {
                    Modifier.border(0.9.dp, Color.Black.copy(alpha = 0.22f), shape)
                } else {
                    Modifier
                }
            )
    )
}
