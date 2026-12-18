package com.example.player

import androidx.annotation.OptIn
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import com.example.model.SubtitleCustomization

/**
 * Pure transformation helper strictly for bitmap-based subtitle cues (PGS, VobSub, DVB where
 * `cue.bitmap != null`). Text cues (`cue.bitmap == null`) are returned 100% unchanged.
 */
@OptIn(UnstableApi::class)
object OnyxBitmapCueTransformer {
    const val DEFAULT_SUBTITLE_FONT_SIZE_SP = 22f
    const val DEFAULT_SUBTITLE_VERTICAL_POSITION = 0.10f
    const val MIN_SCALE_FACTOR = 0.70f
    const val MAX_SCALE_FACTOR = 1.45f
    const val MAX_BITMAP_WIDTH_FRACTION = 0.94f
    const val MAX_BITMAP_HEIGHT_FRACTION = 0.45f
    const val HORIZONTAL_SAFE_MARGIN = 0.03f
    const val TOP_HUD_SAFE_LINE_MIN = 0.08f
    const val DEFAULT_HUD_BOTTOM_CLEARANCE_FRACTION = 0.70f
    const val DEFAULT_UNSET_BOTTOM_FRACTION = 0.90f

    fun computeBitmapScaleFactor(fontSizeSp: Float): Float {
        return (fontSizeSp / DEFAULT_SUBTITLE_FONT_SIZE_SP)
            .coerceIn(MIN_SCALE_FACTOR, MAX_SCALE_FACTOR)
    }

    fun transformBitmapCues(
        cues: List<Cue>,
        customization: SubtitleCustomization,
        isHudVisible: Boolean,
        hudBottomClearanceFraction: Float = DEFAULT_HUD_BOTTOM_CLEARANCE_FRACTION
    ): List<Cue> {
        if (cues.isEmpty()) return cues
        if (cues.none { it.bitmap != null }) return cues

        val requestedScale = computeBitmapScaleFactor(customization.fontSizeSp)
        val userPos = customization.subtitleVerticalPosition.coerceIn(0f, 1.0f)
        val hudMaxBottom = hudBottomClearanceFraction.coerceIn(0.58f, 0.72f)

        return cues.map { cue ->
            if (cue.bitmap == null) {
                cue
            } else {
                transformSingleBitmapCue(
                    cue = cue,
                    requestedScale = requestedScale,
                    userVerticalPosition = userPos,
                    isHudVisible = isHudVisible,
                    hudMaxBottom = hudMaxBottom
                )
            }
        }
    }

    private fun transformSingleBitmapCue(
        cue: Cue,
        requestedScale: Float,
        userVerticalPosition: Float,
        isHudVisible: Boolean,
        hudMaxBottom: Float
    ): Cue {
        val hasValidSize = cue.size != Cue.DIMEN_UNSET && cue.size > 0f
        val hasValidBitmapHeight = cue.bitmapHeight != Cue.DIMEN_UNSET && cue.bitmapHeight > 0f
        val canScaleBoth = hasValidSize && hasValidBitmapHeight

        val origSize = if (hasValidSize) cue.size else Cue.DIMEN_UNSET
        val origHeight = if (hasValidBitmapHeight) cue.bitmapHeight else Cue.DIMEN_UNSET

        val effectiveScale = if (canScaleBoth) {
            val maxByWidth = MAX_BITMAP_WIDTH_FRACTION / origSize
            val maxByHeight = MAX_BITMAP_HEIGHT_FRACTION / origHeight
            minOf(requestedScale, maxByWidth, maxByHeight).coerceAtLeast(0.10f)
        } else {
            requestedScale
        }

        val newSize = if (canScaleBoth) origSize * effectiveScale else origSize
        val newBitmapHeight = if (canScaleBoth) origHeight * effectiveScale else origHeight

        // Re-center horizontally around original visual center and clamp within 0.03f margins
        val estimatedOrigWidth = if (hasValidSize) origSize else 0.50f
        val effectiveWidthForCenter = if (canScaleBoth) newSize else estimatedOrigWidth

        val origCenterX = when {
            cue.position == Cue.DIMEN_UNSET -> 0.5f
            cue.positionAnchor == Cue.ANCHOR_TYPE_MIDDLE -> cue.position
            cue.positionAnchor == Cue.ANCHOR_TYPE_START -> cue.position + estimatedOrigWidth * 0.5f
            cue.positionAnchor == Cue.ANCHOR_TYPE_END -> cue.position - estimatedOrigWidth * 0.5f
            else -> cue.position
        }

        val halfW = (effectiveWidthForCenter * 0.5f).coerceAtMost(0.5f - HORIZONTAL_SAFE_MARGIN)
        val minCenter = HORIZONTAL_SAFE_MARGIN + halfW
        val maxCenter = (1f - HORIZONTAL_SAFE_MARGIN) - halfW
        val clampedCenterX = if (minCenter <= maxCenter) {
            origCenterX.coerceIn(minCenter, maxCenter)
        } else {
            0.5f
        }

        val resolvedAnchor = when (cue.positionAnchor) {
            Cue.ANCHOR_TYPE_START,
            Cue.ANCHOR_TYPE_MIDDLE,
            Cue.ANCHOR_TYPE_END -> if (cue.position != Cue.DIMEN_UNSET) cue.positionAnchor else Cue.ANCHOR_TYPE_MIDDLE
            else -> Cue.ANCHOR_TYPE_MIDDLE
        }

        val newPosition = when (resolvedAnchor) {
            Cue.ANCHOR_TYPE_START -> (clampedCenterX - halfW).coerceIn(
                HORIZONTAL_SAFE_MARGIN,
                (1f - HORIZONTAL_SAFE_MARGIN - effectiveWidthForCenter).coerceAtLeast(HORIZONTAL_SAFE_MARGIN)
            )
            Cue.ANCHOR_TYPE_END -> (clampedCenterX + halfW).coerceIn(
                (HORIZONTAL_SAFE_MARGIN + effectiveWidthForCenter).coerceAtMost(1f - HORIZONTAL_SAFE_MARGIN),
                1f - HORIZONTAL_SAFE_MARGIN
            )
            else -> clampedCenterX.coerceIn(HORIZONTAL_SAFE_MARGIN, 1f - HORIZONTAL_SAFE_MARGIN)
        }

        // Only vertically adjust lower-half cues (keep top-of-screen signs & credits untouched)
        val isBottomHalf = cue.line == Cue.DIMEN_UNSET ||
            (cue.lineType == Cue.LINE_TYPE_FRACTION && cue.line >= 0.50f) ||
            (cue.lineType == Cue.LINE_TYPE_NUMBER && cue.line < 0f)

        val builder = cue.buildUpon()
        if (canScaleBoth) {
            builder.setSize(newSize)
            builder.setBitmapHeight(newBitmapHeight)
        }
        builder.setPosition(newPosition)
        builder.setPositionAnchor(resolvedAnchor)

        if (isBottomHalf) {
            val heightForVertical = if (canScaleBoth) newBitmapHeight else if (hasValidBitmapHeight) origHeight else 0.12f
            val origHeightForBottom = if (hasValidBitmapHeight) origHeight else 0.12f
            val origBottom = when {
                cue.line != Cue.DIMEN_UNSET && cue.lineType == Cue.LINE_TYPE_FRACTION -> {
                    when (cue.lineAnchor) {
                        Cue.ANCHOR_TYPE_END -> cue.line.coerceIn(0f, 1f)
                        Cue.ANCHOR_TYPE_MIDDLE -> (cue.line + origHeightForBottom * 0.5f).coerceIn(0f, 1f)
                        else -> (cue.line + origHeightForBottom).coerceIn(0f, 1f)
                    }
                }
                else -> DEFAULT_UNSET_BOTTOM_FRACTION
            }

            val userOffsetUpFraction = if (userVerticalPosition >= DEFAULT_SUBTITLE_VERTICAL_POSITION) {
                (userVerticalPosition - DEFAULT_SUBTITLE_VERTICAL_POSITION) * 0.60f
            } else {
                (userVerticalPosition - DEFAULT_SUBTITLE_VERTICAL_POSITION) * 0.50f
            }
            val userAdjustedBottom = (origBottom - userOffsetUpFraction).coerceIn(
                TOP_HUD_SAFE_LINE_MIN + heightForVertical,
                0.96f
            )
            val effectiveBottom = if (isHudVisible) {
                minOf(userAdjustedBottom, hudMaxBottom)
            } else {
                userAdjustedBottom
            }
            val maxTopLine = (0.96f - heightForVertical).coerceAtLeast(TOP_HUD_SAFE_LINE_MIN)
            val newLine = (effectiveBottom - heightForVertical).coerceIn(TOP_HUD_SAFE_LINE_MIN, maxTopLine)

            builder.setLine(newLine, Cue.LINE_TYPE_FRACTION)
            builder.setLineAnchor(Cue.ANCHOR_TYPE_START)
        }

        return builder.build()
    }
}
