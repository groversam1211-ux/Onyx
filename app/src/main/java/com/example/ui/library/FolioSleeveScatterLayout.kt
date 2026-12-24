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
 * Pure deterministic helper ensuring `Glass Pockets -> Unbound` never produces 3 consecutive
 * overlapping rows while keeping row ordering genuinely non-alternating.
 */
internal fun computeUnboundRowOverlapAllowList(
    rowKeys: List<Pair<String, String>>,
    domainSalt: Long = GLASS_UNBOUND_SALT
): List<Boolean> {
    if (rowKeys.isEmpty()) return emptyList()
    var consecutiveOverlaps = 0
    return rowKeys.map { (leftKey, rightKey) ->
        if (rightKey.isEmpty()) {
            consecutiveOverlaps = 0
            false
        } else {
            val seed = hashFolioSleeveSeed(
                folderPath = leftKey,
                bucketId = rightKey,
                domainSalt = domainSalt
            )
            val roll = SplitMix64Random(seed).nextUnitFloat()
            val threshold = if (domainSalt == GLASS_UNBOUND_SALT) 0.33f else 0.40f
            val wantsOverlap = roll < threshold
            val allowed = wantsOverlap && consecutiveOverlaps < 2
            if (allowed) {
                consecutiveOverlaps++
            } else {
                consecutiveOverlaps = 0
            }
            allowed
        }
    }
}

/**
 * Deterministic pure-Kotlin row solver for full-width organic `Unbound` scatter rows.
 * - NEVER alternates by `rowIndex % 2` — composition, stagger, and center-lane intrusion are
 *   seeded strictly from the row's folder paths / bucket IDs + [domainSalt].
 * - Enforces >= 6.dp outer horizontal margin accounting for whole-folder rotation corners.
 * - On ALL overlapping pairs (`4..8.dp` max overlap): places the **right folder on top**
 *   (`zR = 1f`, `zL = 0f`) and lower (`yR = topPad + staggerDp`) so left-aligned titles on the
 *   right card AND top-right badges on the left card are NEVER clipped, and locks `zIndex` in
 *   [FolioSleeveScatterRow] across rest, press, and multiselect.
 * - On `Glass Pockets -> Unbound` ([GLASS_UNBOUND_SALT]) ONLY: enforces ~30–33% overlap frequency
 *   (no 3 in a row when driven by [allowOverlap]), guaranteed positive rotated-corner horizontal
 *   gaps (`8..20.dp`) on all non-overlap rows, and ~20–25% tighter vertical row rhythm.
 * - On `Folio -> Unbound` ([FOLIO_UNBOUND_SALT]): keeps its existing 40% overlap frequency and
 *   vertical rhythm intact.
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
    domainSalt: Long = GLASS_UNBOUND_SALT,
    allowOverlap: Boolean = true
): FolioSleeveRowLayoutSpec {
    val isGlassUnbound = domainSalt == GLASS_UNBOUND_SALT
    val rowPadExtraDp = if (isGlassUnbound) 0f else 3f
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
        val yDp = overY + rowPadExtraDp
        val rowHeightDp = yDp + h + overY + rowPadExtraDp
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
    val overlapThreshold = if (isGlassUnbound) 0.33f else 0.40f
    val tightThreshold = if (isGlassUnbound) 0.73f else 0.75f
    val useOverlap = allowOverlap && compositionRoll < overlapThreshold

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
        // Overlapping pair: strict 4..8.dp cap, right card ALWAYS on top & lower so neither
        // left-aligned right titles nor top-right left badges are ever clipped.
        useOverlap -> {
            kind = FolioSleeveRowKind.OVERLAP
            val overlapDp = rowRng.nextRange(4.0f, 8.0f)
            val staggerDp = if (isGlassUnbound) {
                rowRng.nextRange(20.0f, 28.0f)
            } else {
                rowRng.nextRange(20.0f, 30.0f)
            }
            shrinkPairToFit(availableSpan + overlapDp)
            overYL = rotationOverhangYDp(wL, hL, leftPose.rotationDeg)
            overYR = rotationOverhangYDp(wR, hR, rightPose.rotationDeg)
            topPad = max(overYL, overYR) + rowPadExtraDp

            val pairW = wL + wR - overlapDp
            val seamShiftSign = if (rowRng.nextUnitFloat() >= 0.5f) 1f else -1f
            val seamShiftDp = seamShiftSign * rowRng.nextRange(4.0f, 14.0f)
            val desiredSeamX = safeRowW * 0.5f + seamShiftDp
            val desiredXL = desiredSeamX - (wL - overlapDp * 0.5f)
            val maxXL = (maxRightEdge - pairW).coerceAtLeast(minXL)
            xL = desiredXL.coerceIn(minXL, maxXL)
            xR = xL + wL - overlapDp

            // Right card always lower & on top (`zR = 1f, zL = 0f`) -> zero title/badge clipping
            yL = topPad
            yR = topPad + staggerDp
            zL = 0f
            zR = 1f
        }

        // Off-Center Tight Cluster (rotation-safe positive gap on Glass Unbound!)
        compositionRoll < tightThreshold -> {
            kind = FolioSleeveRowKind.TIGHT_CLUSTER
            val visualGapDp = if (isGlassUnbound) {
                rowRng.nextRange(8.0f, 12.0f)
            } else {
                rowRng.nextRange(4.0f, 10.0f)
            }
            val staggerDp = if (isGlassUnbound) {
                rowRng.nextRange(8.0f, 18.0f)
            } else {
                rowRng.nextRange(11.0f, 25.0f)
            }
            // Account for rotated inner corners on Glass Pockets Unbound so pairs never accidentally collide
            val targetBoxGap = if (isGlassUnbound) visualGapDp + overXL + overXR else visualGapDp
            shrinkPairToFit(availableSpan - targetBoxGap)
            val finalBoxGap = if (isGlassUnbound) visualGapDp + overXL + overXR else visualGapDp
            overYL = rotationOverhangYDp(wL, hL, leftPose.rotationDeg)
            overYR = rotationOverhangYDp(wR, hR, rightPose.rotationDeg)
            topPad = max(overYL, overYR) + rowPadExtraDp

            val pairW = wL + wR + finalBoxGap
            val maxXL = (maxRightEdge - pairW).coerceAtLeast(minXL)
            val slack = (maxXL - minXL).coerceAtLeast(0f)
            val pushRight = rowRng.nextUnitFloat() >= 0.5f
            xL = if (pushRight) {
                minXL + slack * rowRng.nextRange(0.72f, 1.0f)
            } else {
                minXL + slack * rowRng.nextRange(0.0f, 0.28f)
            }
            xR = xL + wL + finalBoxGap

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

        // Loose Asymmetric Breathing Room (rotation-safe positive gap on Glass Unbound!)
        else -> {
            kind = FolioSleeveRowKind.LOOSE
            val visualGapDp = if (isGlassUnbound) {
                rowRng.nextRange(12.0f, 20.0f)
            } else {
                rowRng.nextRange(12.0f, 18.0f)
            }
            val staggerDp = if (isGlassUnbound) {
                rowRng.nextRange(5.0f, 16.0f)
            } else {
                rowRng.nextRange(7.0f, 22.0f)
            }
            val targetBoxGap = if (isGlassUnbound) visualGapDp + overXL + overXR else visualGapDp
            shrinkPairToFit(availableSpan - targetBoxGap)
            val finalBoxGap = if (isGlassUnbound) visualGapDp + overXL + overXR else visualGapDp
            overYL = rotationOverhangYDp(wL, hL, leftPose.rotationDeg)
            overYR = rotationOverhangYDp(wR, hR, rightPose.rotationDeg)
            topPad = max(overYL, overYR) + rowPadExtraDp

            val pairW = wL + wR + finalBoxGap
            val maxXL = (maxRightEdge - pairW).coerceAtLeast(minXL)
            val slack = (maxXL - minXL).coerceAtLeast(0f)
            xL = minXL + slack * rowRng.nextRange(0.08f, 0.92f)
            xR = xL + wL + finalBoxGap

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

    val rowHeightDp = max(yL + hL + overYL, yR + hR + overYR) + rowPadExtraDp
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
 * ([FOLIO_UNBOUND_SALT]). On overlapping pairs, `zIndex` stays 100% locked across rest, press,
 * and multiselect so touching borders NEVER pop, flip, or Z-fight.
 */
@Composable
internal fun FolioSleeveScatterRow(
    domainSalt: Long = GLASS_UNBOUND_SALT,
    allowOverlap: Boolean = true,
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
        allowOverlap,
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
                domainSalt = domainSalt,
                allowOverlap = allowOverlap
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
            domainSalt = domainSalt,
            allowOverlap = allowOverlap
        )
        val isOverlapRow = spec.kind == FolioSleeveRowKind.OVERLAP
        val placeables = measurables.mapIndexed { index, measurable ->
            val p = spec.items.getOrElse(index) { spec.items.last() }
            measurable.measure(Constraints.fixed(p.widthPx.coerceAtLeast(1), p.heightPx.coerceAtLeast(1)))
        }
        layout(width = rowWidthPx, height = spec.rowHeightPx.coerceAtLeast(1)) {
            placeables.forEachIndexed { index, placeable ->
                val p = spec.items.getOrElse(index) { spec.items.last() }
                val isPressed = if (index == 0) leftIsPressed else rightIsPressed
                // LOCK zIndex 100% on overlapping pairs so touching borders NEVER pop/flip/z-fight
                // across rest, press, single-select, or multi-select.
                val dynamicZ = if (domainSalt == FOLIO_UNBOUND_SALT || isOverlapRow) {
                    p.zIndex
                } else if (isPressed) {
                    10f + p.zIndex
                } else {
                    p.zIndex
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
