package com.example.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

internal enum class FolioSleeveRowKind {
    OVERLAP,
    TIGHT_CLUSTER,
    LOOSE,
    SINGLE
}

@Immutable
internal data class FolioSleeveItemPlacement(
    val xPx: Int,
    val yPx: Int,
    val widthPx: Int,
    val heightPx: Int,
    val zIndex: Float
)

@Immutable
internal data class FolioSleeveRowLayoutSpec(
    val kind: FolioSleeveRowKind,
    val items: List<FolioSleeveItemPlacement>,
    val rowHeightPx: Int,
    val horizontalOverlapDp: Float,
    val verticalStaggerDp: Float,
    val minEdgeInsetDp: Float
)

internal fun rotationOverhangXDp(widthDp: Float, heightDp: Float, rotDeg: Float): Float {
    val rad = Math.toRadians(abs(rotDeg).toDouble())
    val halfRotW = 0.5 * (widthDp * cos(rad) + heightDp * sin(rad))
    return (halfRotW - 0.5 * widthDp).toFloat().coerceAtLeast(0f)
}

internal fun rotationOverhangYDp(widthDp: Float, heightDp: Float, rotDeg: Float): Float {
    val rad = Math.toRadians(abs(rotDeg).toDouble())
    val halfRotH = 0.5 * (heightDp * cos(rad) + widthDp * sin(rad))
    return (halfRotH - 0.5 * heightDp).toFloat().coerceAtLeast(0f)
}

/**
 * Deterministic pure-Kotlin row solver for full-width organic `Folio Sleeve` scatter rows.
 * - NEVER alternates by `rowIndex % 2` — composition, overlap side, z-order, stagger, and
 *   center-lane intrusion are seeded strictly from the row's folder paths / bucket IDs.
 * - Enforces >= 6.dp outer horizontal margin accounting for whole-folder rotation corners.
 * - On overlapping rows (`4..11.dp`), enforces `24..34.dp` vertical stagger and places the lower
 *   card on top (`zIndex = 1f`) so neither sleeve ever obscures the neighbor's title, subtitle,
 *   top-left selection checkmark, or top-right `NEW` / `LAST` badges.
 */
internal fun computeFolioSleeveRowLayout(
    rowWidthDp: Float,
    density: Float,
    leftFolderKey: String,
    leftBucketId: String,
    leftPose: WholeFolderPose,
    rightFolderKey: String? = null,
    rightBucketId: String? = null,
    rightPose: WholeFolderPose? = null,
    domainSalt: Long = GLASS_UNBOUND_SALT
): FolioSleeveRowLayoutSpec {
    val safeRowW = rowWidthDp.coerceAtLeast(280f)
    val safeDensity = density.coerceAtLeast(0.5f)
    val refW = (safeRowW - 32f).coerceAtLeast(240f)
    val baseHeightDp = (refW * 0.4825f) / 1.16f

    val rowSeed = hashFolioSleeveSeed(
        folderPath = "$leftFolderKey|${rightFolderKey ?: "SINGLE"}",
        bucketId = "$leftBucketId|${rightBucketId ?: "NONE"}",
        domainSalt = domainSalt
    )
    val rowRng = SplitMix64Random(rowSeed)

    // Odd final folder: organically placed left-of-center, across center, or right-of-center
    if (rightPose == null) {
        val w = refW * leftPose.widthFraction.coerceIn(0.46f, 0.52f)
        val h = baseHeightDp * leftPose.heightFactor.coerceIn(0.93f, 1.07f)
        val overX = rotationOverhangXDp(w, h, leftPose.rotationDeg)
        val overY = rotationOverhangYDp(w, h, leftPose.rotationDeg)
        val minX = 6.5f + overX
        val maxX = (safeRowW - 6.5f - overX - w).coerceAtLeast(minX)
        val slack = (maxX - minX).coerceAtLeast(0f)
        val bucketRoll = rowRng.nextUnitFloat()
        val xFrac = when {
            bucketRoll < 0.34f -> rowRng.nextRange(0.05f, 0.24f)
            bucketRoll < 0.68f -> rowRng.nextRange(0.36f, 0.64f)
            else -> rowRng.nextRange(0.75f, 0.95f)
        }
        val xDp = minX + slack * xFrac
        val yDp = overY + 3f
        val rowHeightDp = yDp + h + overY + 3f
        val edgeInset = minOf(xDp - overX, safeRowW - (xDp + w + overX))
        return FolioSleeveRowLayoutSpec(
            kind = FolioSleeveRowKind.SINGLE,
            items = listOf(
                FolioSleeveItemPlacement(
                    xPx = (xDp * safeDensity).roundToInt(),
                    yPx = (yDp * safeDensity).roundToInt(),
                    widthPx = (w * safeDensity).roundToInt(),
                    heightPx = (h * safeDensity).roundToInt(),
                    zIndex = 0f
                )
            ),
            rowHeightPx = (rowHeightDp * safeDensity).roundToInt(),
            horizontalOverlapDp = 0f,
            verticalStaggerDp = 0f,
            minEdgeInsetDp = edgeInset
        )
    }

    var wL = refW * leftPose.widthFraction.coerceIn(0.44f, 0.525f)
    var hL = baseHeightDp * leftPose.heightFactor.coerceIn(0.93f, 1.07f)
    var wR = refW * rightPose.widthFraction.coerceIn(0.44f, 0.525f)
    var hR = baseHeightDp * rightPose.heightFactor.coerceIn(0.93f, 1.07f)

    var overXL = rotationOverhangXDp(wL, hL, leftPose.rotationDeg)
    var overXR = rotationOverhangXDp(wR, hR, rightPose.rotationDeg)
    var minXL = 6.5f + overXL
    var maxRightEdge = safeRowW - 6.5f - overXR
    var availableSpan = (maxRightEdge - minXL).coerceAtLeast(220f)

    fun shrinkPairToFit(targetMaxSum: Float) {
        val sum = wL + wR
        if (sum > targetMaxSum && sum > 0f) {
            val factor = targetMaxSum / sum
            wL *= factor
            hL *= factor
            wR *= factor
            hR *= factor
            overXL = rotationOverhangXDp(wL, hL, leftPose.rotationDeg)
            overXR = rotationOverhangXDp(wR, hR, rightPose.rotationDeg)
            minXL = 6.5f + overXL
            maxRightEdge = safeRowW - 6.5f - overXR
            availableSpan = (maxRightEdge - minXL).coerceAtLeast(220f)
        }
    }

    val compositionRoll = rowRng.nextUnitFloat()
    val kind: FolioSleeveRowKind
    val xL: Float
    val xR: Float
    val yL: Float
    val yR: Float
    val zL: Float
    val zR: Float
    val overYL: Float
    val overYR: Float
    val topPad: Float

    when {
        // ~40% Center-Intrusion + Gentle Safe Overlap (4..11.dp overlap, 20..30.dp stagger)
        compositionRoll < 0.40f -> {
            kind = FolioSleeveRowKind.OVERLAP
            val overlapDp = rowRng.nextRange(4.0f, 11.0f)
            val staggerDp = rowRng.nextRange(20.0f, 30.0f)
            shrinkPairToFit(availableSpan + overlapDp)
            overYL = rotationOverhangYDp(wL, hL, leftPose.rotationDeg)
            overYR = rotationOverhangYDp(wR, hR, rightPose.rotationDeg)
            topPad = max(overYL, overYR) + 3f

            val pairW = wL + wR - overlapDp
            val seamShiftSign = if (rowRng.nextUnitFloat() >= 0.5f) 1f else -1f
            val seamShiftDp = seamShiftSign * rowRng.nextRange(4.0f, 14.0f)
            val desiredSeamX = safeRowW * 0.5f + seamShiftDp
            val desiredXL = desiredSeamX - (wL - overlapDp * 0.5f)
            val maxXL = (maxRightEdge - pairW).coerceAtLeast(minXL)
            xL = desiredXL.coerceIn(minXL, maxXL)
            xR = xL + wL - overlapDp

            // Lower sleeve sits visually on top (`zIndex = 1f`) so neither sleeve covers the
            // other's title (`>= 12.5.dp` inset > `11.dp` max overlap), checkmark, or `NEW`/`LAST`.
            val leftIsLower = rowRng.nextUnitFloat() >= 0.5f
            if (leftIsLower) {
                yR = topPad
                yL = topPad + staggerDp
                zL = 1f
                zR = 0f
            } else {
                yL = topPad
                yR = topPad + staggerDp
                zR = 1f
                zL = 0f
            }
        }

        // ~35% Off-Center Tight Cluster (4..10.dp asymmetric gap, 11..25.dp stagger)
        compositionRoll < 0.75f -> {
            kind = FolioSleeveRowKind.TIGHT_CLUSTER
            val gapDp = rowRng.nextRange(4.0f, 10.0f)
            val staggerDp = rowRng.nextRange(11.0f, 25.0f)
            shrinkPairToFit(availableSpan - gapDp)
            overYL = rotationOverhangYDp(wL, hL, leftPose.rotationDeg)
            overYR = rotationOverhangYDp(wR, hR, rightPose.rotationDeg)
            topPad = max(overYL, overYR) + 3f

            val pairW = wL + wR + gapDp
            val maxXL = (maxRightEdge - pairW).coerceAtLeast(minXL)
            val slack = (maxXL - minXL).coerceAtLeast(0f)
            val pushRight = rowRng.nextUnitFloat() >= 0.5f
            xL = if (pushRight) {
                minXL + slack * rowRng.nextRange(0.72f, 1.0f)
            } else {
                minXL + slack * rowRng.nextRange(0.0f, 0.28f)
            }
            xR = xL + wL + gapDp

            val leftIsLower = rowRng.nextUnitFloat() >= 0.5f
            if (leftIsLower) {
                yR = topPad
                yL = topPad + staggerDp
            } else {
                yL = topPad
                yR = topPad + staggerDp
            }
            val leftOnTop = rowRng.nextUnitFloat() >= 0.5f
            zL = if (leftOnTop) 1f else 0f
            zR = if (leftOnTop) 0f else 1f
        }

        // ~25% Loose Asymmetric Breathing Room (12..18.dp uneven gap, 7..22.dp stagger)
        else -> {
            kind = FolioSleeveRowKind.LOOSE
            val gapDp = rowRng.nextRange(12.0f, 18.0f)
            val staggerDp = rowRng.nextRange(7.0f, 22.0f)
            shrinkPairToFit(availableSpan - gapDp)
            overYL = rotationOverhangYDp(wL, hL, leftPose.rotationDeg)
            overYR = rotationOverhangYDp(wR, hR, rightPose.rotationDeg)
            topPad = max(overYL, overYR) + 3f

            val pairW = wL + wR + gapDp
            val maxXL = (maxRightEdge - pairW).coerceAtLeast(minXL)
            val slack = (maxXL - minXL).coerceAtLeast(0f)
            xL = minXL + slack * rowRng.nextRange(0.08f, 0.92f)
            xR = xL + wL + gapDp

            val leftIsLower = rowRng.nextUnitFloat() >= 0.5f
            if (leftIsLower) {
                yR = topPad
                yL = topPad + staggerDp
            } else {
                yL = topPad
                yR = topPad + staggerDp
            }
            val leftOnTop = rowRng.nextUnitFloat() >= 0.5f
            zL = if (leftOnTop) 1f else 0f
            zR = if (leftOnTop) 0f else 1f
        }
    }

    val rowHeightDp = max(yL + hL + overYL, yR + hR + overYR) + 3f
    val actualOverlapDp = ((xL + wL) - xR)
    val actualStaggerDp = abs(yL - yR)
    val minInsetDp = minOf(xL - overXL, safeRowW - (xR + wR + overXR))

    return FolioSleeveRowLayoutSpec(
        kind = kind,
        items = listOf(
            FolioSleeveItemPlacement(
                xPx = (xL * safeDensity).roundToInt(),
                yPx = (yL * safeDensity).roundToInt(),
                widthPx = (wL * safeDensity).roundToInt(),
                heightPx = (hL * safeDensity).roundToInt(),
                zIndex = zL
            ),
            FolioSleeveItemPlacement(
                xPx = (xR * safeDensity).roundToInt(),
                yPx = (yR * safeDensity).roundToInt(),
                widthPx = (wR * safeDensity).roundToInt(),
                heightPx = (hR * safeDensity).roundToInt(),
                zIndex = zR
            )
        ),
        rowHeightPx = (rowHeightDp * safeDensity).roundToInt(),
        horizontalOverlapDp = actualOverlapDp,
        verticalStaggerDp = actualStaggerDp,
        minEdgeInsetDp = minInsetDp
    )
}

/**
 * Full-width organic scatter-row `Layout` hosting 1 or 2 `Unbound` cards using real
 * measured `(x, y, width, height, zIndex)` placement via `placeRelativeWithLayer`.
 * Shared between **`Glass Pockets -> Unbound`** ([GLASS_UNBOUND_SALT]) and **`Folio -> Unbound`**
 * ([FOLIO_UNBOUND_SALT]) so both have 100% accurate hit-testing on overlapped corners while
 * generating completely distinct unorganized layouts.
 */
@Composable
internal fun FolioSleeveScatterRow(
    domainSalt: Long = GLASS_UNBOUND_SALT,
    leftData: FolioCardData,
    leftIsSelected: Boolean,
    leftIsPressed: Boolean,
    leftSelectionProgress: State<Float>,
    leftContent: @Composable (baseZIndex: Float) -> Unit,
    rightData: FolioCardData?,
    rightIsSelected: Boolean,
    rightIsPressed: Boolean,
    rightSelectionProgress: State<Float>?,
    rightContent: (@Composable (baseZIndex: Float) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    val leftPoses = remember(leftData.folderPath, leftData.bucketId, domainSalt) {
        computeFolioSleevePoses(leftData.folderPath, leftData.bucketId, domainSalt)
    }
    val rightPoses = remember(rightData?.folderPath, rightData?.bucketId, domainSalt) {
        rightData?.let { computeFolioSleevePoses(it.folderPath, it.bucketId, domainSalt) }
    }
    // Pre-resolve row z-order identically with a reference width so shadow boost matches visual overlap
    val baseZOrder = remember(
        domainSalt,
        leftData.folderPath,
        leftData.bucketId,
        leftPoses.whole,
        rightData?.folderPath,
        rightData?.bucketId,
        rightPoses?.whole
    ) {
        if (rightData == null || rightPoses == null) {
            0f to 0f
        } else {
            val ref = computeFolioSleeveRowLayout(
                rowWidthDp = 392f,
                density = density,
                leftFolderKey = leftData.folderPath,
                leftBucketId = leftData.bucketId,
                leftPose = leftPoses.whole,
                rightFolderKey = rightData.folderPath,
                rightBucketId = rightData.bucketId,
                rightPose = rightPoses.whole,
                domainSalt = domainSalt
            )
            (ref.items.getOrNull(0)?.zIndex ?: 0f) to (ref.items.getOrNull(1)?.zIndex ?: 0f)
        }
    }

    Layout(
        content = {
            leftContent(baseZOrder.first)
            if (rightData != null && rightPoses != null && rightContent != null) {
                rightContent(baseZOrder.second)
            }
        },
        modifier = modifier
    ) { measurables, constraints ->
        val rowWidthPx = constraints.maxWidth
        val rowWidthDp = rowWidthPx / density
        val spec = computeFolioSleeveRowLayout(
            rowWidthDp = rowWidthDp,
            density = density,
            leftFolderKey = leftData.folderPath,
            leftBucketId = leftData.bucketId,
            leftPose = leftPoses.whole,
            rightFolderKey = rightData?.folderPath,
            rightBucketId = rightData?.bucketId,
            rightPose = rightPoses?.whole,
            domainSalt = domainSalt
        )
        val placeables = measurables.mapIndexed { index, measurable ->
            val p = spec.items.getOrElse(index) { spec.items.last() }
            measurable.measure(Constraints.fixed(p.widthPx.coerceAtLeast(1), p.heightPx.coerceAtLeast(1)))
        }
        layout(width = rowWidthPx, height = spec.rowHeightPx.coerceAtLeast(1)) {
            placeables.forEachIndexed { index, placeable ->
                val p = spec.items.getOrElse(index) { spec.items.last() }
                val isPressed = if (index == 0) leftIsPressed else rightIsPressed
                val isSelected = if (index == 0) leftIsSelected else rightIsSelected
                val selProgress = if (index == 0) {
                    leftSelectionProgress.value
                } else {
                    rightSelectionProgress?.value ?: 0f
                }
                val dynamicZ = when {
                    isPressed -> 10f + p.zIndex
                    isSelected || selProgress > 0.005f -> 4f + p.zIndex
                    else -> p.zIndex
                }
                placeable.placeRelativeWithLayer(
                    x = p.xPx,
                    y = p.yPx,
                    zIndex = dynamicZ
                )
            }
        }
    }
}
