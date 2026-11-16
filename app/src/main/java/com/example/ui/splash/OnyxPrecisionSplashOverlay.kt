package com.example.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private val PrecisionSliceEasing = CubicBezierEasing(0.16f, 1.0f, 0.3f, 1.0f)

/**
 * Section 3: 144Hz "Precision Slice & Lock" Startup Animation (Logo Only — No Text)
 *
 * - Stage 0 (0ms): Seamless OS Hand-off on pure #000000 canvas (136.dp x 136.dp centered monogram).
 * - Stage 1 (0ms -> 130ms): Micro Mechanical Cock-Back:
 *   Play triangle retracts -4.dp horizontally left while upper-right and lower-right 'O' wedges
 *   tighten inward by 2.dp using FastOutSlowInEasing.
 * - Stage 2 (130ms -> 460ms): Precision Slice & Shadow Lock (CubicBezierEasing(0.16f, 1.0f, 0.3f, 1.0f)):
 *   Play triangle thrusts +8.dp forward along the slice vector (from -4.dp to +4.dp peak and locking into apex),
 *   upper-right and lower-right 'O' wedges separate cleanly along the -30/+30 degree cut lines,
 *   recessed slate 3D bevel shadows (#565C66 & #2E323B) unfurl (shadowProgress: 0.2f -> 1.0f),
 *   and a diagonal specular light sheen sweeps across the metallic rim & Play bevel (sheenOffset: -1f -> +1.5f).
 * - Stage 3 (460ms -> 720ms): Once the initial scan gate is ready (isInitialScanComplete || !hasStoragePermission),
 *   scales from 1.0f to 1.08f while fading splashAlpha from 1.0f to 0.0f over 240ms.
 */
@Composable
fun OnyxPrecisionSplashOverlay(
    isInitialScanComplete: Boolean,
    hasStoragePermission: Boolean,
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Stage 1 & 2 Animatables (in dp units or normalized progress)
    val playOffsetDp = remember { Animatable(0f) }
    val wedgeSeparationDp = remember { Animatable(0f) }
    val shadowProgress = remember { Animatable(1.0f) }
    val sheenOffset = remember { Animatable(-1.0f) }

    // Stage 3 Scale & Dissolve Animatables
    val monogramScale = remember { Animatable(1.0f) }
    val splashAlpha = remember { Animatable(1.0f) }

    var isReadyToDissolve by remember { mutableStateOf(false) }

    LaunchedEffect(isInitialScanComplete, hasStoragePermission) {
        if (isInitialScanComplete || !hasStoragePermission) {
            isReadyToDissolve = true
        }
    }

    LaunchedEffect(Unit) {
        // Stage 1: Micro Mechanical Cock-Back (0ms to 130ms)
        // Play Triangle retracts -4.dp left while upper/lower-right 'O' wedges tighten inward by 2.dp
        coroutineScope {
            launch {
                playOffsetDp.animateTo(
                    targetValue = -4.0f,
                    animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing)
                )
            }
            launch {
                wedgeSeparationDp.animateTo(
                    targetValue = -2.0f,
                    animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing)
                )
            }
            launch {
                shadowProgress.animateTo(
                    targetValue = 0.2f,
                    animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing)
                )
            }
        }

        // Stage 2: The Precision Slice & Shadow Lock (130ms to 460ms, duration = 330ms)
        // Play Triangle thrusts forward +8.dp to the right along the slice vector and locks into its final apex position
        coroutineScope {
            launch {
                // Thrust +8.dp forward from -4.dp (+4.dp dynamic slice surge) then lock into crisp 0.dp apex
                playOffsetDp.animateTo(
                    targetValue = 4.0f,
                    animationSpec = tween(durationMillis = 210, easing = PrecisionSliceEasing)
                )
                playOffsetDp.animateTo(
                    targetValue = 0.0f,
                    animationSpec = tween(durationMillis = 120, easing = PrecisionSliceEasing)
                )
            }
            launch {
                wedgeSeparationDp.animateTo(
                    targetValue = 0.0f,
                    animationSpec = tween(durationMillis = 330, easing = PrecisionSliceEasing)
                )
            }
            launch {
                shadowProgress.animateTo(
                    targetValue = 1.0f,
                    animationSpec = tween(durationMillis = 330, easing = PrecisionSliceEasing)
                )
            }
            launch {
                sheenOffset.animateTo(
                    targetValue = 1.5f,
                    animationSpec = tween(durationMillis = 330, easing = PrecisionSliceEasing)
                )
            }
        }

        // Hold final 240ms fade-out until BOTH the 460ms logo slice animation has completed
        // AND (isInitialScanComplete == true OR hasStoragePermission == false), with a safety bound
        if (!isReadyToDissolve) {
            withTimeoutOrNull(1800L) {
                snapshotFlow { isReadyToDissolve }.first { it }
            }
        }

        // Stage 3: Smooth Scale & Dissolve Into Home (460ms to 720ms, duration = 240ms)
        coroutineScope {
            launch {
                monogramScale.animateTo(
                    targetValue = 1.08f,
                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                )
            }
            launch {
                splashAlpha.animateTo(
                    targetValue = 0.0f,
                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
                )
            }
        }

        onSplashFinished()
    }

    if (splashAlpha.value <= 0.005f) return

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = splashAlpha.value
            }
            .background(Color(0xFF000000))
            .testTag("onyx_precision_splash_overlay")
    ) {
        // Strict Logo-Only Minimalism: 136.dp x 136.dp centered monogram (zero text or spinners)
        Canvas(
            modifier = Modifier
                .size(136.dp)
                .graphicsLayer {
                    scaleX = monogramScale.value
                    scaleY = monogramScale.value
                }
                .testTag("onyx_precision_splash_canvas")
        ) {
            // Normalize drawing to the exact 108x108 coordinate space of ic_launcher_foreground.xml
            val scaleFactor = size.width / 108f
            val dpToViewport = 1.dp.toPx() / scaleFactor

            val playDx = playOffsetDp.value * dpToViewport
            val wedgeShift = wedgeSeparationDp.value * dpToViewport
            // -30 deg / +30 deg normal vectors for the upper-right and lower-right wedges
            val wedgeDx = wedgeShift * 0.5f
            val wedgeDy = wedgeShift * 0.866f
            val currentShadowAlpha = shadowProgress.value.coerceIn(0f, 1f)
            val currentSheen = sheenOffset.value

            withTransform({
                scale(scaleX = scaleFactor, scaleY = scaleFactor, pivot = Offset.Zero)
            }) {
                // 1. Elevated Dark Carbon Squircle Badge (#141619 top-left to #0A0B0D bottom-right)
                val squircleRect = Rect(left = 20f, top = 20f, right = 88f, bottom = 88f)
                val squirclePath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            rect = squircleRect,
                            cornerRadius = CornerRadius(16f, 16f)
                        )
                    )
                }

                drawPath(
                    path = squirclePath,
                    brush = Brush.linearGradient(
                        0.0f to Color(0xFF141619),
                        0.55f to Color(0xFF0E1013),
                        1.0f to Color(0xFF0A0B0D),
                        start = Offset(20f, 20f),
                        end = Offset(88f, 88f)
                    )
                )

                // Crisp 1.2dp Metallic Specular Rim Highlight (#484C54 top-left fading to #1C1E22 bottom-right)
                drawRoundRect(
                    brush = Brush.linearGradient(
                        0.0f to Color(0xFF484C54),
                        0.45f to Color(0xFF2C3037),
                        1.0f to Color(0xFF1C1E22),
                        start = Offset(20f, 20f),
                        end = Offset(88f, 88f)
                    ),
                    topLeft = Offset(20.6f, 20.6f),
                    size = Size(66.8f, 66.8f),
                    cornerRadius = CornerRadius(15.4f, 15.4f),
                    style = Stroke(width = 1.2f)
                )

                // Diagonal Specular Light Sheen sweeping across the metallic squircle rim during Stage 2
                if (currentSheen > -0.95f && currentSheen < 1.45f) {
                    val sheenCenter = 20f + (currentSheen + 0.5f) * 48f
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            0.0f to Color.Transparent,
                            0.45f to Color(0x66FFFFFF),
                            0.55f to Color(0x99FFFFFF),
                            1.0f to Color.Transparent,
                            start = Offset(sheenCenter - 18f, sheenCenter - 18f),
                            end = Offset(sheenCenter + 18f, sheenCenter + 18f)
                        ),
                        topLeft = Offset(20.6f, 20.6f),
                        size = Size(66.8f, 66.8f),
                        cornerRadius = CornerRadius(15.4f, 15.4f),
                        style = Stroke(width = 1.35f)
                    )
                }

                // 2. Subtle Diagonal Drop Shadow (#050608 at 60% alpha) behind the Play Apex & Segments
                val dropShadowPath = Path().apply {
                    moveTo(54.5f + playDx * 0.7f, 41.0f)
                    lineTo(82.8f + playDx, 56.8f)
                    lineTo(75.2f + playDx * 0.5f, 68.2f)
                    lineTo(48.5f, 79.5f)
                    lineTo(44.0f, 76.0f)
                    lineTo(54.0f + playDx * 0.5f, 67.5f)
                    close()
                }
                drawPath(
                    path = dropShadowPath,
                    color = Color(0xFF050608).copy(alpha = 0.60f * currentShadowAlpha)
                )

                // 3. 3D Recessed Slate Bevel Shadows Inside the Cuts (#565C66 and #2E323B)
                // Unfurls smoothly as shadowProgress animates from 0.2f -> 1.0f
                val upperBevelLight = Path().apply {
                    moveTo(45.0f, 30.2f)
                    lineTo(45.0f + 4.4f * currentShadowAlpha, 30.2f + 3.4f * currentShadowAlpha)
                    lineTo(49.6f + 4.0f * currentShadowAlpha, 39.8f)
                    lineTo(49.6f, 39.8f)
                    close()
                }
                drawPath(
                    path = upperBevelLight,
                    color = Color(0xFF565C66).copy(alpha = currentShadowAlpha)
                )

                val upperBevelDark = Path().apply {
                    moveTo(49.4f, 33.6f)
                    lineTo(55.8f, 37.4f)
                    lineTo(53.6f, 39.8f)
                    close()
                }
                drawPath(
                    path = upperBevelDark,
                    color = Color(0xFF2E323B).copy(alpha = currentShadowAlpha)
                )

                val lowerBevelLight = Path().apply {
                    moveTo(63.8f, 63.2f)
                    lineTo(74.2f, 57.2f)
                    lineTo(73.0f, 62.8f)
                    lineTo(60.4f, 69.6f)
                    close()
                }
                drawPath(
                    path = lowerBevelLight,
                    color = Color(0xFF565C66).copy(alpha = currentShadowAlpha)
                )

                val lowerBevelDark = Path().apply {
                    moveTo(54.0f, 68.2f)
                    lineTo(63.8f, 63.2f)
                    lineTo(60.4f, 69.6f)
                    lineTo(48.2f, 77.2f)
                    close()
                }
                drawPath(
                    path = lowerBevelDark,
                    color = Color(0xFF2E323B).copy(alpha = currentShadowAlpha)
                )

                // 4. Left Main Arc of the Geometric 'O' (#F7F8FA)
                val leftOArcPath = Path().apply {
                    moveTo(45.0f, 30.2f)
                    cubicTo(35.2f, 33.4f, 29.2f, 42.6f, 29.2f, 54.0f)
                    cubicTo(29.2f, 65.6f, 35.5f, 75.0f, 46.2f, 78.0f)
                    lineTo(53.6f, 68.4f)
                    cubicTo(45.2f, 67.8f, 40.4f, 62.0f, 40.4f, 54.0f)
                    cubicTo(40.4f, 45.8f, 45.2f, 40.2f, 50.2f, 39.8f)
                    close()
                }
                drawPath(
                    path = leftOArcPath,
                    color = Color(0xFFF7F8FA)
                )

                // 5. Upper-Right Curved Wedge of the 'O' (tightens inward in Stage 1, separates in Stage 2)
                withTransform({
                    translate(left = wedgeDx, top = -wedgeDy)
                }) {
                    val upperRightWedgePath = Path().apply {
                        moveTo(47.2f, 29.4f)
                        cubicTo(50.0f, 28.8f, 52.8f, 28.6f, 55.6f, 29.0f)
                        cubicTo(66.2f, 30.4f, 73.6f, 38.2f, 74.6f, 49.4f)
                        close()
                    }
                    drawPath(
                        path = upperRightWedgePath,
                        color = Color(0xFFF7F8FA)
                    )

                    val upperWedgeBevel = Path().apply {
                        moveTo(47.2f, 29.4f)
                        lineTo(74.6f, 49.4f)
                        lineTo(74.2f, 50.3f)
                        lineTo(46.5f, 30.0f)
                        close()
                    }
                    drawPath(
                        path = upperWedgeBevel,
                        color = Color(0xFFD4D8DF)
                    )
                }

                // 6. Lower-Right Curved Wedge of the 'O' (tightens inward in Stage 1, separates in Stage 2)
                withTransform({
                    translate(left = wedgeDx, top = wedgeDy)
                }) {
                    val lowerRightWedgePath = Path().apply {
                        moveTo(73.8f, 61.6f)
                        cubicTo(71.6f, 71.4f, 63.6f, 78.2f, 52.8f, 78.8f)
                        cubicTo(50.6f, 78.9f, 48.8f, 78.7f, 47.6f, 78.4f)
                        close()
                    }
                    drawPath(
                        path = lowerRightWedgePath,
                        color = Color(0xFFF7F8FA)
                    )

                    val lowerWedgeBevel = Path().apply {
                        moveTo(47.6f, 78.4f)
                        lineTo(73.8f, 61.6f)
                        lineTo(73.4f, 62.8f)
                        lineTo(48.8f, 78.6f)
                        close()
                    }
                    drawPath(
                        path = lowerWedgeBevel,
                        color = Color(0xFFCFD4DC)
                    )
                }

                // 7. Center Forward-Pointing Equilateral Cinema Play Triangle (#FFFFFF)
                // Retracts -4.dp in Stage 1, thrusts forward in Stage 2, locks into apex
                withTransform({
                    translate(left = playDx, top = 0f)
                }) {
                    val playTrianglePath = Path().apply {
                        moveTo(54.0f, 39.6f)
                        lineTo(78.8f, 54.0f)
                        lineTo(54.0f, 68.4f)
                        close()
                    }
                    drawPath(
                        path = playTrianglePath,
                        color = Color(0xFFFFFFFF)
                    )

                    // Crisp Bottom-Right Bevel Highlight on Play Triangle
                    val playBevelPath = Path().apply {
                        moveTo(54.0f, 66.8f)
                        lineTo(76.2f, 53.8f)
                        lineTo(78.8f, 54.0f)
                        lineTo(54.0f, 68.4f)
                        close()
                    }
                    drawPath(
                        path = playBevelPath,
                        color = Color(0xFFD5D9E0)
                    )

                    // Diagonal Specular Light Sheen across the Play Triangle & Bevel in Stage 2
                    if (currentSheen > -0.95f && currentSheen < 1.45f) {
                        clipPath(playTrianglePath) {
                            val triSheenX = 50f + (currentSheen + 0.3f) * 32f
                            drawRect(
                                brush = Brush.linearGradient(
                                    0.0f to Color.Transparent,
                                    0.5f to Color(0xAAFFFFFF),
                                    1.0f to Color.Transparent,
                                    start = Offset(triSheenX - 8f, 38f),
                                    end = Offset(triSheenX + 8f, 70f)
                                ),
                                topLeft = Offset(50f, 38f),
                                size = Size(34f, 32f)
                            )
                        }
                    }
                }
            }
        }
    }
}
