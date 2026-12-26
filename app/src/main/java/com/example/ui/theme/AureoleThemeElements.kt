package com.example.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Extended palette tokens for the Aureole theme suite.
 * Holds rotating soft folder/category tints and signature craft accents.
 */
@Immutable
data class AureoleExtraColors(
    val scarfBlue: Color,
    val scarfBlueHighlight: Color,
    val scarfBlueShadow: Color,
    val meadowSage: Color,
    val silverLavender: Color,
    val warmLeatherSand: Color,
    val paleRose: Color,
    val staffGold: Color,
    val rubyOrb: Color,
    val chestnutButton: Color,
    val trunkLeather: Color,
    val creamTrim: Color,
    val inkOutline: Color
) {
    val folderTints: List<Color>
        get() = listOf(scarfBlue, meadowSage, silverLavender, warmLeatherSand, paleRose)

    fun folderTintFor(index: Int): Color {
        val list = folderTints
        val safeIdx = ((index % list.size) + list.size) % list.size
        return list[safeIdx]
    }
}

val AureoleLightExtraColors = AureoleExtraColors(
    scarfBlue = Color(0xFF88BCD8),
    scarfBlueHighlight = Color(0xFFBBE0F4),
    scarfBlueShadow = Color(0xFF6498B6),
    meadowSage = Color(0xFF9EBBA0),
    silverLavender = Color(0xFFC8CBE0),
    warmLeatherSand = Color(0xFFDCC3A1),
    paleRose = Color(0xFFE0BEC2),
    staffGold = Color(0xFFC49A45),
    rubyOrb = Color(0xFFB83B48),
    chestnutButton = Color(0xFF8A5844),
    trunkLeather = Color(0xFFA67753),
    creamTrim = Color(0xFFDFD4BE),
    inkOutline = Color(0xFF33485A)
)

val AureoleDarkExtraColors = AureoleExtraColors(
    scarfBlue = Color(0xFF98CBE6),
    scarfBlueHighlight = Color(0xFFBBE0F4),
    scarfBlueShadow = Color(0xFF6498B6),
    meadowSage = Color(0xFF7D9A82),
    silverLavender = Color(0xFF9FA5C2),
    warmLeatherSand = Color(0xFFC4936B),
    paleRose = Color(0xFFB8888F),
    staffGold = Color(0xFFDDB668),
    rubyOrb = Color(0xFFD45B66),
    chestnutButton = Color(0xFFB5846B),
    trunkLeather = Color(0xFFC4936B),
    creamTrim = Color(0xFF2E3446),
    inkOutline = Color(0xFFC7E3F5)
)

fun resolveAureoleExtraColors(isLight: Boolean): AureoleExtraColors =
    if (isLight) AureoleLightExtraColors else AureoleDarkExtraColors

/**
 * Color and hairline border tokens for the Ende player HUD theme.
 * Defined in Phase 1 so pickers, previews, and Phase 2 HUD wiring share one source of truth.
 */
@Immutable
data class EndeHudTokens(
    val capsuleFill: Color = Color(0xB8171C28),       // #171C28 @ 72% alpha
    val capsuleBorder: Color = Color(0x5CDDB668),     // #DDB668 @ 36% alpha
    val capsuleBorderWidth: Dp = 1.dp,
    val iconTint: Color = Color(0xFFEFECE4),          // candlelit cream
    val activeToggleFill: Color = Color(0xFF8EC5E2),  // frost blue
    val activeToggleContent: Color = Color(0xFF101922),
    val rubyHighlight: Color = Color(0xFFD45B66),     // A–B & alerts
    val playHalo: Color = Color(0x38DDB668),          // #DDB668 @ 22% alpha
    val staffGold: Color = Color(0xFFDDB668)
)

val DefaultEndeHudTokens = EndeHudTokens()

fun resolveEndeHudTokens(): EndeHudTokens = DefaultEndeHudTokens

/**
 * Original minimalist vector scarf motif with plump layered collar wrap,
 * tilted center pillow knot, soft specular sheen, and 5 splayed fringed tassels.
 * Idle tassel sway runs ONLY when [enableMotion] is true.
 */
@Composable
fun AureoleScarfMark(
    isLight: Boolean,
    enableMotion: Boolean = false,
    extraTasselSwayDeg: Float = 0f,
    modifier: Modifier = Modifier
) {
    val swayDegrees = (if (enableMotion) {
        val transition = rememberInfiniteTransition(label = "aureoleScarfSway")
        val angle by transition.animateFloat(
            initialValue = -2.5f,
            targetValue = 2.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4500, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "aureoleScarfTasselAngle"
        )
        angle
    } else {
        0f
    }) + extraTasselSwayDeg

    val palette = resolveAureoleExtraColors(isLight)
    val baseFill = palette.scarfBlue
    val shadowFill = palette.scarfBlueShadow
    val highlightFill = palette.scarfBlueHighlight.copy(alpha = 0.35f)
    val ink = palette.inkOutline

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeW = (w.coerceAtMost(h) * 0.042f).coerceIn(1.1.dp.toPx(), 2.2.dp.toPx())
        val inkStroke = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val creaseStroke = Stroke(width = strokeW * 0.72f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // 1. Trailing right-side fringed tail (rotates gently around the knot base)
        rotate(degrees = swayDegrees, pivot = Offset(w * 0.56f, h * 0.44f)) {
            val tailPath = Path().apply {
                moveTo(w * 0.52f, h * 0.34f)
                cubicTo(w * 0.68f, h * 0.31f, w * 0.80f, h * 0.36f, w * 0.88f, h * 0.49f)
                // Edge into 5 slightly splayed tassels
                lineTo(w * 0.94f, h * 0.65f)
                lineTo(w * 0.88f, h * 0.67f)
                lineTo(w * 0.83f, h * 0.58f)
                lineTo(w * 0.87f, h * 0.72f)
                lineTo(w * 0.81f, h * 0.74f)
                lineTo(w * 0.77f, h * 0.62f)
                lineTo(w * 0.80f, h * 0.77f)
                lineTo(w * 0.74f, h * 0.79f)
                lineTo(w * 0.70f, h * 0.66f)
                lineTo(w * 0.72f, h * 0.81f)
                lineTo(w * 0.66f, h * 0.82f)
                lineTo(w * 0.63f, h * 0.69f)
                lineTo(w * 0.64f, h * 0.83f)
                lineTo(w * 0.58f, h * 0.82f)
                cubicTo(w * 0.56f, h * 0.69f, w * 0.52f, h * 0.56f, w * 0.48f, h * 0.45f)
                close()
            }
            drawPath(path = tailPath, color = baseFill)

            // Soft underside shadow along lower-left curve of the tail
            val tailShadow = Path().apply {
                moveTo(w * 0.52f, h * 0.46f)
                cubicTo(w * 0.57f, h * 0.58f, w * 0.62f, h * 0.67f, w * 0.68f, h * 0.79f)
                lineTo(w * 0.58f, h * 0.81f)
                cubicTo(w * 0.55f, h * 0.68f, w * 0.51f, h * 0.56f, w * 0.49f, h * 0.47f)
                close()
            }
            drawPath(path = tailShadow, color = shadowFill.copy(alpha = 0.55f))

            // Subtle fringe split lines
            drawLine(ink.copy(alpha = 0.65f), Offset(w * 0.78f, h * 0.50f), Offset(w * 0.88f, h * 0.65f), strokeW * 0.55f, StrokeCap.Round)
            drawLine(ink.copy(alpha = 0.65f), Offset(w * 0.73f, h * 0.53f), Offset(w * 0.81f, h * 0.71f), strokeW * 0.55f, StrokeCap.Round)
            drawLine(ink.copy(alpha = 0.65f), Offset(w * 0.67f, h * 0.56f), Offset(w * 0.74f, h * 0.76f), strokeW * 0.55f, StrokeCap.Round)
            drawLine(ink.copy(alpha = 0.65f), Offset(w * 0.62f, h * 0.58f), Offset(w * 0.66f, h * 0.79f), strokeW * 0.55f, StrokeCap.Round)

            drawPath(path = tailPath, color = ink, style = inkStroke)
        }

        // 2. Soft puffed back collar wrap hugging lower-left curve
        val leftWrap = Path().apply {
            moveTo(w * 0.14f, h * 0.24f)
            cubicTo(w * 0.04f, h * 0.34f, w * 0.04f, h * 0.58f, w * 0.18f, h * 0.68f)
            cubicTo(w * 0.28f, h * 0.75f, w * 0.44f, h * 0.74f, w * 0.54f, h * 0.60f)
            lineTo(w * 0.54f, h * 0.30f)
            cubicTo(w * 0.40f, h * 0.28f, w * 0.26f, h * 0.20f, w * 0.14f, h * 0.24f)
            close()
        }
        drawPath(path = leftWrap, color = baseFill)

        // Underside shadow pocket beneath left fold
        val leftUnderside = Path().apply {
            moveTo(w * 0.14f, h * 0.55f)
            cubicTo(w * 0.22f, h * 0.67f, w * 0.38f, h * 0.71f, w * 0.51f, h * 0.58f)
            cubicTo(w * 0.46f, h * 0.72f, w * 0.29f, h * 0.76f, w * 0.16f, h * 0.66f)
            close()
        }
        drawPath(path = leftUnderside, color = shadowFill)

        // Left tucked fold crease
        val leftCrease = Path().apply {
            moveTo(w * 0.22f, h * 0.43f)
            cubicTo(w * 0.28f, h * 0.49f, w * 0.35f, h * 0.49f, w * 0.37f, h * 0.40f)
        }
        drawPath(path = leftCrease, color = shadowFill.copy(alpha = 0.7f), style = creaseStroke)
        drawPath(path = leftWrap, color = ink, style = inkStroke)

        // 3. Plump tilted vertical center pillow knot
        val knotPath = Path().apply {
            moveTo(w * 0.40f, h * 0.24f)
            cubicTo(w * 0.47f, h * 0.16f, w * 0.60f, h * 0.20f, w * 0.62f, h * 0.34f)
            cubicTo(w * 0.64f, h * 0.48f, w * 0.60f, h * 0.64f, w * 0.51f, h * 0.69f)
            cubicTo(w * 0.42f, h * 0.73f, w * 0.34f, h * 0.62f, w * 0.34f, h * 0.46f)
            cubicTo(w * 0.34f, h * 0.36f, w * 0.36f, h * 0.29f, w * 0.40f, h * 0.24f)
            close()
        }
        drawPath(path = knotPath, color = baseFill)

        // Top-left pillow specular sheen
        val knotSheen = Path().apply {
            moveTo(w * 0.41f, h * 0.27f)
            cubicTo(w * 0.46f, h * 0.22f, w * 0.52f, h * 0.24f, w * 0.52f, h * 0.32f)
            cubicTo(w * 0.47f, h * 0.31f, w * 0.43f, h * 0.35f, w * 0.40f, h * 0.44f)
            cubicTo(w * 0.37f, h * 0.38f, w * 0.38f, h * 0.31f, w * 0.41f, h * 0.27f)
            close()
        }
        drawPath(path = knotSheen, color = highlightFill)

        // Right-edge soft shadow inside knot
        val knotShadow = Path().apply {
            moveTo(w * 0.57f, h * 0.30f)
            cubicTo(w * 0.62f, h * 0.42f, w * 0.59f, h * 0.59f, w * 0.49f, h * 0.67f)
            cubicTo(w * 0.56f, h * 0.67f, w * 0.63f, h * 0.54f, w * 0.62f, h * 0.34f)
            close()
        }
        drawPath(path = knotShadow, color = shadowFill.copy(alpha = 0.48f))

        // Inner gentle curved fold crease
        val knotCrease = Path().apply {
            moveTo(w * 0.46f, h * 0.33f)
            cubicTo(w * 0.50f, h * 0.42f, w * 0.49f, h * 0.52f, w * 0.44f, h * 0.58f)
        }
        drawPath(path = knotCrease, color = ink.copy(alpha = 0.45f), style = creaseStroke)

        drawPath(path = knotPath, color = ink, style = inkStroke)
    }
}

/**
 * Wordmark lockup rendering `"ONYX"` as a single continuous [Text] with native kerning
 * (ZERO artificial gap between 'O' and 'NYX'), anchoring an enlarged (~24% bigger)
 * unclipped [AureoleScarfMark] directly around the visual bounds of 'O'.
 */
@Composable
fun AureoleScarfedWordmark(
    isLight: Boolean,
    textColor: Color,
    enableMotion: Boolean = false,
    fontSize: TextUnit = 22.sp,
    showScarf: Boolean = true,
    scarfRotationDeg: Float = 0f,
    scarfOffsetYDp: Dp = 0.dp,
    extraTasselSwayDeg: Float = 0f,
    onScarfAnchorRootCenter: ((Offset) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var oBounds by remember { mutableStateOf<Rect?>(null) }
    var wordmarkCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val scarfW = 30.dp
    val scarfH = 21.dp
    val scarfWPx = with(density) { scarfW.toPx() }
    val scarfHPx = with(density) { scarfH.toPx() }

    val defaultAnchorX = with(density) { (-3.5).dp.toPx() }
    val defaultAnchorY = with(density) { 11.dp.toPx() }

    val anchorTopLeftX = oBounds?.let { it.center.x - scarfWPx * 0.48f } ?: defaultAnchorX
    val anchorTopLeftY = oBounds?.let { it.bottom - scarfHPx * 0.66f } ?: defaultAnchorY

    LaunchedEffect(wordmarkCoords, oBounds) {
        val coords = wordmarkCoords
        if (coords != null && coords.isAttached && onScarfAnchorRootCenter != null) {
            val localCenter = Offset(anchorTopLeftX + scarfWPx * 0.5f, anchorTopLeftY + scarfHPx * 0.5f)
            onScarfAnchorRootCenter(coords.localToRoot(localCenter))
        }
    }

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier.onGloballyPositioned { coords ->
            wordmarkCoords = coords
            if (coords.isAttached && onScarfAnchorRootCenter != null) {
                val localCenter = Offset(anchorTopLeftX + scarfWPx * 0.5f, anchorTopLeftY + scarfHPx * 0.5f)
                onScarfAnchorRootCenter(coords.localToRoot(localCenter))
            }
        }
    ) {
        Text(
            text = "ONYX",
            color = textColor,
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp,
            onTextLayout = { layoutResult ->
                if (layoutResult.layoutInput.text.isNotEmpty()) {
                    oBounds = layoutResult.getBoundingBox(0)
                }
            }
        )
        if (showScarf) {
            AureoleScarfMark(
                isLight = isLight,
                enableMotion = enableMotion,
                extraTasselSwayDeg = extraTasselSwayDeg,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset {
                        IntOffset(
                            x = anchorTopLeftX.roundToInt(),
                            y = (anchorTopLeftY + scarfOffsetYDp.toPx()).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        clip = false
                        rotationZ = scarfRotationDeg
                    }
                    .width(scarfW)
                    .height(scarfH)
            )
        }
    }
}

/**
 * Reusable DrawScope primitive for [com.example.model.PlayerSliderTheme.ERA].
 * Draws the moonlit inactive track, scarf-blue buffered bar, antique staff-gold active rail,
 * and the signature crescent-cradled ruby orb thumb.
 */
fun DrawScope.drawEraSliderThumbAndTrack(
    progress: Float,
    bufferedFraction: Float = progress,
    isDragging: Boolean = false,
    isLight: Boolean = false,
    trackHeightPx: Float = 4.dp.toPx(),
    thumbCenterY: Float = size.height / 2f,
    startX: Float = 0f,
    endX: Float = size.width,
    enableCometStardust: Boolean = true
) {
    val totalW = (endX - startX).coerceAtLeast(1f)
    val clampedProgress = progress.coerceIn(0f, 1f)
    val clampedBuffered = bufferedFraction.coerceIn(clampedProgress, 1f)
    val thumbX = startX + totalW * clampedProgress
    val bufferedX = startX + totalW * clampedBuffered

    val inactiveColor = if (isLight) Color(0xFF9EA6B6).copy(alpha = 0.34f) else Color(0xFFECEBF2).copy(alpha = 0.22f)
    val bufferedColor = Color(0xFF8EC5E2).copy(alpha = if (isLight) 0.50f else 0.38f)
    val goldColor = if (isLight) Color(0xFFC49A45) else Color(0xFFDDB668)
    val goldGlow = goldColor.copy(alpha = if (isDragging) 0.36f else 0.20f)
    val rubyCore = if (isLight) Color(0xFFB83B48) else Color(0xFFD45B66)
    val rubyDeep = if (isLight) Color(0xFF83232E) else Color(0xFF8F2D39)

    val halfTrack = trackHeightPx / 2f
    val corner = CornerRadius(halfTrack, halfTrack)

    // 1. Inactive moonlit track
    drawRoundRect(
        color = inactiveColor,
        topLeft = Offset(startX, thumbCenterY - halfTrack),
        size = Size(totalW, trackHeightPx),
        cornerRadius = corner
    )

    // 2. Scarf-blue buffered track
    if (bufferedX > startX) {
        drawRoundRect(
            color = bufferedColor,
            topLeft = Offset(startX, thumbCenterY - halfTrack),
            size = Size((bufferedX - startX).coerceAtMost(totalW), trackHeightPx),
            cornerRadius = corner
        )
    }

    // 3. Soft low-cost glow beneath active staff-gold rail
    val activeW = (thumbX - startX).coerceAtLeast(0f)
    if (activeW > 0f) {
        drawRoundRect(
            color = goldGlow,
            topLeft = Offset(startX, thumbCenterY - trackHeightPx * 1.15f),
            size = Size(activeW, trackHeightPx * 2.3f),
            cornerRadius = CornerRadius(trackHeightPx * 1.15f, trackHeightPx * 1.15f)
        )
        drawRoundRect(
            color = goldColor,
            topLeft = Offset(startX, thumbCenterY - halfTrack),
            size = Size(activeW, trackHeightPx),
            cornerRadius = corner
        )
    }

    // 4. Crescent-cradled ruby orb thumb
    val scale = if (isDragging) 1.18f else 1.0f
    val orbR = (trackHeightPx * 1.18f * scale).coerceAtLeast(4.5.dp.toPx() * scale)
    val crescentR = orbR * 1.48f
    val crescentStroke = (trackHeightPx * 0.44f * scale).coerceAtLeast(1.6.dp.toPx())

    // Soft halo behind the gem
    drawCircle(
        color = goldColor.copy(alpha = if (isDragging) 0.34f else 0.20f),
        radius = crescentR * 1.38f,
        center = Offset(thumbX, thumbCenterY)
    )

    // Open antique-gold crescent arc cradling the ruby orb (open on the right like the staff head)
    drawArc(
        color = goldColor,
        startAngle = 52f,
        sweepAngle = 256f,
        useCenter = false,
        topLeft = Offset(thumbX - crescentR, thumbCenterY - crescentR),
        size = Size(crescentR * 2f, crescentR * 2f),
        style = Stroke(width = crescentStroke, cap = StrokeCap.Round)
    )

    // Ruby orb body with rich radial depth
    drawCircle(
        brush = Brush.radialGradient(
            0.00f to Color(0xFFF39AA2),
            0.40f to rubyCore,
            1.00f to rubyDeep,
            center = Offset(thumbX - orbR * 0.28f, thumbCenterY - orbR * 0.30f),
            radius = orbR * 1.35f
        ),
        radius = orbR,
        center = Offset(thumbX, thumbCenterY)
    )

    // Fine gold bezel around ruby orb
    drawCircle(
        color = goldColor.copy(alpha = if (isDragging) 0.95f else 0.72f),
        radius = orbR,
        center = Offset(thumbX, thumbCenterY),
        style = Stroke(width = (crescentStroke * 0.45f).coerceAtLeast(0.75.dp.toPx()))
    )

    // Tiny warm specular pip
    drawCircle(
        color = Color(0xFFFFF4EA).copy(alpha = if (isDragging) 0.95f else 0.80f),
        radius = orbR * 0.25f,
        center = Offset(thumbX - orbR * 0.30f, thumbCenterY - orbR * 0.30f)
    )

    // 5. Drag-only comet stardust trailing smoothly behind the crescent-ruby orb (zero idle cost)
    if (isDragging && enableCometStardust) {
        val frost = Color(0xFF8EC5E2)
        val phase = thumbX * 0.17f
        val dustCount = 5
        for (i in 1..dustCount) {
            val t = i.toFloat() / dustCount.toFloat()
            val dx = -(orbR * 1.45f + i * 7.2.dp.toPx())
            val dy = sin(phase + i * 1.65f) * (3.6.dp.toPx() * (0.45f + t * 0.55f))
            val dustX = thumbX + dx
            if (dustX < startX) continue
            val dustColor = if (i % 2 == 1) goldColor else frost
            val alpha = (1f - t * 0.82f) * 0.72f
            val r = (2.1f - t * 1.0f).dp.toPx()
            drawCircle(
                color = dustColor.copy(alpha = alpha),
                radius = r,
                center = Offset(dustX, thumbCenterY + dy)
            )
        }
    }
}

/**
 * Two tiny chestnut-brown coat buttons with faint inner highlight for Folio card corners.
 */
@Composable
fun AureoleCoatButtonDots(
    isLight: Boolean,
    dotSize: Dp = 3.2.dp,
    spacing: Dp = 4.dp,
    modifier: Modifier = Modifier
) {
    val palette = resolveAureoleExtraColors(isLight)
    Canvas(
        modifier = modifier
            .width(dotSize * 2 + spacing)
            .height(dotSize + 1.dp)
    ) {
        val r = dotSize.toPx() / 2f
        val cy = size.height / 2f
        val x1 = r
        val x2 = size.width - r
        listOf(x1, x2).forEach { cx ->
            drawCircle(color = palette.chestnutButton, radius = r, center = Offset(cx, cy))
            drawCircle(
                color = Color(0xFFFFEFE2).copy(alpha = 0.34f),
                radius = r * 0.36f,
                center = Offset(cx - r * 0.28f, cy - r * 0.28f)
            )
        }
    }
}

/**
 * Delicate gold stud above a crimson teardrop glint for LAST badges / favorites accents.
 */
@Composable
fun AureoleEarringGlint(
    isLight: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = resolveAureoleExtraColors(isLight)
    Canvas(modifier = modifier.size(width = 7.dp, height = 12.dp)) {
        val cx = size.width / 2f
        val studR = 2.dp.toPx()
        val studY = studR + 0.5.dp.toPx()

        // Teardrop ruby pendant
        val dropTop = studY + studR + 0.8.dp.toPx()
        val dropBottom = size.height - 0.5.dp.toPx()
        val dropHalfW = 2.2.dp.toPx()
        val dropPath = Path().apply {
            moveTo(cx, dropTop)
            cubicTo(cx + dropHalfW * 0.6f, dropTop + 2.dp.toPx(), cx + dropHalfW, dropBottom - 2.dp.toPx(), cx, dropBottom)
            cubicTo(cx - dropHalfW, dropBottom - 2.dp.toPx(), cx - dropHalfW * 0.6f, dropTop + 2.dp.toPx(), cx, dropTop)
            close()
        }
        drawPath(path = dropPath, color = palette.rubyOrb)
        drawCircle(
            color = Color(0xFFFFECEE).copy(alpha = 0.72f),
            radius = 0.65.dp.toPx(),
            center = Offset(cx - dropHalfW * 0.25f, dropTop + (dropBottom - dropTop) * 0.55f)
        )

        // Gold stud
        drawCircle(color = palette.staffGold, radius = studR, center = Offset(cx, studY))
        drawCircle(
            color = Color(0xFFFFF7E6).copy(alpha = 0.65f),
            radius = studR * 0.35f,
            center = Offset(cx - studR * 0.28f, studY - studR * 0.28f)
        )
    }
}

/**
 * Crisp 4-point antique-gold star dot for active bottom navigation tabs.
 */
@Composable
fun AureoleStarDot(
    isLight: Boolean,
    starSize: Dp = 5.dp,
    modifier: Modifier = Modifier
) {
    val gold = resolveAureoleExtraColors(isLight).staffGold
    Canvas(modifier = modifier.size(starSize)) {
        drawFourPointStar(
            center = Offset(size.width / 2f, size.height / 2f),
            outerRadius = size.minDimension / 2f,
            innerRadius = size.minDimension * 0.19f,
            color = gold
        )
    }
}

/**
 * Subtle low-opacity cluster of 3 minimalist 5-pointed star-like blue-moon weed blooms
 * with luminous dot centers intended for Settings header whitespace.
 */
@Composable
fun AureoleHeaderPetals(
    isLight: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = resolveAureoleExtraColors(isLight)
    Canvas(modifier = modifier.size(width = 80.dp, height = 46.dp)) {
        val w = size.width
        val h = size.height
        val petalColor = palette.scarfBlue.copy(alpha = if (isLight) 0.28f else 0.24f)
        val dotColor = (if (isLight) Color(0xFFB8A9E3) else Color(0xFFEAF5FF)).copy(alpha = if (isLight) 0.34f else 0.30f)
        val starColor = palette.staffGold.copy(alpha = if (isLight) 0.28f else 0.24f)

        drawBlueMoonBloom(Offset(w * 0.72f, h * 0.38f), radius = 10.5.dp.toPx(), petalColor, dotColor, rotationDeg = -10f)
        drawBlueMoonBloom(Offset(w * 0.40f, h * 0.68f), radius = 7.6.dp.toPx(), petalColor.copy(alpha = 0.22f), dotColor.copy(alpha = 0.26f), rotationDeg = 22f)
        drawBlueMoonBloom(Offset(w * 0.18f, h * 0.32f), radius = 5.6.dp.toPx(), petalColor.copy(alpha = 0.20f), dotColor.copy(alpha = 0.22f), rotationDeg = 8f)
        drawFourPointStar(Offset(w * 0.89f, h * 0.74f), outerRadius = 4.dp.toPx(), innerRadius = 1.1.dp.toPx(), color = starColor)
        drawFourPointStar(Offset(w * 0.54f, h * 0.18f), outerRadius = 2.5.dp.toPx(), innerRadius = 0.75.dp.toPx(), color = starColor)
    }
}

private fun DrawScope.drawFourPointStar(
    center: Offset,
    outerRadius: Float,
    innerRadius: Float,
    color: Color
) {
    val path = Path().apply {
        moveTo(center.x, center.y - outerRadius)
        quadraticTo(center.x + innerRadius * 0.55f, center.y - innerRadius * 0.55f, center.x + outerRadius, center.y)
        quadraticTo(center.x + innerRadius * 0.55f, center.y + innerRadius * 0.55f, center.x, center.y + outerRadius)
        quadraticTo(center.x - innerRadius * 0.55f, center.y + innerRadius * 0.55f, center.x - outerRadius, center.y)
        quadraticTo(center.x - innerRadius * 0.55f, center.y - innerRadius * 0.55f, center.x, center.y - outerRadius)
        close()
    }
    drawPath(path = path, color = color)
}

/**
 * Delicate 5-pointed star-like blue-moon weed bloom with pointed curved bell petals
 * and soft luminous stamen dots around the core.
 */
private fun DrawScope.drawBlueMoonBloom(
    center: Offset,
    radius: Float,
    petalColor: Color,
    centerColor: Color,
    rotationDeg: Float
) {
    rotate(degrees = rotationDeg, pivot = center) {
        val petalLen = radius
        val petalHalfW = radius * 0.31f
        for (i in 0 until 5) {
            rotate(degrees = i * 72f, pivot = center) {
                val petal = Path().apply {
                    moveTo(center.x, center.y)
                    cubicTo(
                        center.x - petalHalfW * 1.15f, center.y - petalLen * 0.32f,
                        center.x - petalHalfW * 0.72f, center.y - petalLen * 0.80f,
                        center.x, center.y - petalLen
                    )
                    cubicTo(
                        center.x + petalHalfW * 0.72f, center.y - petalLen * 0.80f,
                        center.x + petalHalfW * 1.15f, center.y - petalLen * 0.32f,
                        center.x, center.y
                    )
                    close()
                }
                drawPath(path = petal, color = petalColor)
            }
        }
        // Soft luminous dot center + tiny pale stamen pips
        drawCircle(color = centerColor, radius = radius * 0.16f, center = center)
        val dotRingR = radius * 0.28f
        for (i in 0 until 5) {
            val angleRad = (i * 72.0 - 90.0) * (PI / 180.0)
            drawCircle(
                color = centerColor.copy(alpha = (centerColor.alpha * 0.8f).coerceIn(0f, 1f)),
                radius = radius * 0.065f,
                center = Offset(
                    center.x + cos(angleRad).toFloat() * dotRingR,
                    center.y + sin(angleRad).toFloat() * dotRingR
                )
            )
        }
    }
}

/**
 * Minimalist antique-brass stitched border and tiny corner clasp brackets drawn neatly
 * along the inside corners of the rounded-square Resume FAB.
 */
@Composable
fun AureoleTrunkFabOverlay(
    isLight: Boolean,
    cornerRadius: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    val brass = if (isLight) Color(0xFFE7CA87) else Color(0xFFDDB668)
    Canvas(modifier = modifier) {
        val inset = 4.dp.toPx()
        val r = (cornerRadius.toPx() - inset).coerceAtLeast(4.dp.toPx())
        val stitchStroke = Stroke(
            width = 1.dp.toPx(),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()), 0f)
        )
        drawRoundRect(
            color = brass.copy(alpha = 0.56f),
            topLeft = Offset(inset, inset),
            size = Size(size.width - inset * 2f, size.height - inset * 2f),
            cornerRadius = CornerRadius(r, r),
            style = stitchStroke
        )

        // Tiny antique-brass corner clasp brackets on all 4 corners
        val claspLen = 6.dp.toPx()
        val claspPad = 2.dp.toPx()
        val claspStroke = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val cColor = brass.copy(alpha = 0.88f)
        // Top-left
        drawPath(Path().apply {
            moveTo(claspPad, claspPad + claspLen)
            quadraticTo(claspPad, claspPad, claspPad + claspLen, claspPad)
        }, color = cColor, style = claspStroke)
        // Top-right
        drawPath(Path().apply {
            moveTo(size.width - claspPad - claspLen, claspPad)
            quadraticTo(size.width - claspPad, claspPad, size.width - claspPad, claspPad + claspLen)
        }, color = cColor, style = claspStroke)
        // Bottom-left
        drawPath(Path().apply {
            moveTo(claspPad, size.height - claspPad - claspLen)
            quadraticTo(claspPad, size.height - claspPad, claspPad + claspLen, size.height - claspPad)
        }, color = cColor, style = claspStroke)
        // Bottom-right
        drawPath(Path().apply {
            moveTo(size.width - claspPad - claspLen, size.height - claspPad)
            quadraticTo(size.width - claspPad, size.height - claspPad, size.width - claspPad, size.height - claspPad - claspLen)
        }, color = cColor, style = claspStroke)
    }
}

/**
 * Subtle minimalist faceted pale-violet / frost crystal border shimmer drawn around
 * the Ende Screen Lock medallion ONLY when screen lock is active.
 */
@Composable
fun EndeCrystalLockAccent(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outerR = (size.minDimension / 2f) - 1.dp.toPx()
        val violet = Color(0xFFB8A9E3)
        val frost = Color(0xFF8EC5E2)

        // Outer soft radial crystal halo
        drawCircle(
            brush = Brush.radialGradient(
                0.70f to Color.Transparent,
                0.88f to violet.copy(alpha = 0.22f),
                1.00f to Color.Transparent,
                center = Offset(cx, cy),
                radius = outerR + 3.dp.toPx()
            ),
            radius = outerR + 3.dp.toPx(),
            center = Offset(cx, cy)
        )

        // Subtle faceted octagonal crystal ring
        val facets = Path().apply {
            for (i in 0 until 8) {
                val angle = (i * 45.0 - 22.5) * (PI / 180.0)
                val fx = cx + cos(angle).toFloat() * outerR
                val fy = cy + sin(angle).toFloat() * outerR
                if (i == 0) moveTo(fx, fy) else lineTo(fx, fy)
            }
            close()
        }
        drawPath(
            path = facets,
            brush = Brush.sweepGradient(
                0.00f to frost.copy(alpha = 0.50f),
                0.25f to violet.copy(alpha = 0.56f),
                0.50f to frost.copy(alpha = 0.34f),
                0.75f to violet.copy(alpha = 0.50f),
                1.00f to frost.copy(alpha = 0.50f),
                center = Offset(cx, cy)
            ),
            style = Stroke(width = 1.25.dp.toPx(), join = StrokeJoin.Round)
        )

        // 4 tiny diamond facet glints at cardinal points
        listOf(
            Offset(cx, cy - outerR),
            Offset(cx + outerR, cy),
            Offset(cx, cy + outerR),
            Offset(cx - outerR, cy)
        ).forEach { pt ->
            drawFourPointStar(
                center = pt,
                outerRadius = 2.4.dp.toPx(),
                innerRadius = 0.75.dp.toPx(),
                color = frost.copy(alpha = 0.58f)
            )
        }
    }
}

/**
 * Single tiny, ultra-faint symmetrical silver winged-butterfly vector mark
 * tucked into the corner of the Strahl Glass preview card.
 */
@Composable
fun StrahlButterflyGlint(
    isLight: Boolean,
    modifier: Modifier = Modifier
) {
    val wingColor = (if (isLight) Color(0xFF6B7B93) else Color(0xFFDCE6F4)).copy(alpha = 0.18f)
    Canvas(modifier = modifier.size(width = 18.dp, height = 14.dp)) {
        val cx = size.width / 2f
        val cy = size.height * 0.52f
        val stroke = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Left & right symmetrical upper + lower wings
        listOf(-1f, 1f).forEach { dir ->
            val upperWing = Path().apply {
                moveTo(cx, cy - 0.5.dp.toPx())
                cubicTo(
                    cx + dir * 4.dp.toPx(), cy - 6.dp.toPx(),
                    cx + dir * 8.5.dp.toPx(), cy - 4.5.dp.toPx(),
                    cx + dir * 7.2.dp.toPx(), cy - 0.4.dp.toPx()
                )
                cubicTo(
                    cx + dir * 5.8.dp.toPx(), cy + 1.2.dp.toPx(),
                    cx + dir * 2.2.dp.toPx(), cy + 0.8.dp.toPx(),
                    cx, cy + 0.2.dp.toPx()
                )
                close()
            }
            val lowerWing = Path().apply {
                moveTo(cx, cy + 0.5.dp.toPx())
                cubicTo(
                    cx + dir * 5.dp.toPx(), cy + 0.8.dp.toPx(),
                    cx + dir * 5.8.dp.toPx(), cy + 4.8.dp.toPx(),
                    cx + dir * 3.dp.toPx(), cy + 5.2.dp.toPx()
                )
                cubicTo(
                    cx + dir * 1.4.dp.toPx(), cy + 5.2.dp.toPx(),
                    cx + dir * 0.4.dp.toPx(), cy + 2.8.dp.toPx(),
                    cx, cy + 0.8.dp.toPx()
                )
                close()
            }
            drawPath(upperWing, color = wingColor)
            drawPath(lowerWing, color = wingColor.copy(alpha = 0.14f))
            drawPath(upperWing, color = wingColor.copy(alpha = 0.26f), style = stroke)
        }
        // Slender center body line
        drawLine(
            color = wingColor.copy(alpha = 0.30f),
            start = Offset(cx, cy - 2.6.dp.toPx()),
            end = Offset(cx, cy + 3.2.dp.toPx()),
            strokeWidth = 0.9.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

// =============================================================================
// 4 Minimalist Empty-State Doodles (~84.dp clean 2–3 color line-art)
// =============================================================================

/**
 * Empty History doodle: plump folded sky-blue scarf pile with sleepy horizontal-lined
 * closed eyes peeking over the top and subtle floating 'z' / 'Z'.
 */
@Composable
fun AureoleSleepyHistoryDoodle(
    isLight: Boolean,
    doodleSize: Dp = 84.dp,
    modifier: Modifier = Modifier
) {
    val palette = resolveAureoleExtraColors(isLight)
    val ink = palette.inkOutline
    val scarf = palette.scarfBlue
    val shadow = palette.scarfBlueShadow
    val cream = if (isLight) Color(0xFFFBF9F4) else Color(0xFF252B3B)

    Canvas(modifier = modifier.size(doodleSize)) {
        val w = size.width
        val h = size.height
        val lineW = 1.6.dp.toPx()
        val stroke = Stroke(width = lineW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Tiny peeking rounded brow above the scarf pile
        val dome = Rect(w * 0.24f, h * 0.26f, w * 0.76f, h * 0.72f)
        drawArc(color = cream, startAngle = 180f, sweepAngle = 180f, useCenter = true, topLeft = dome.topLeft, size = dome.size)
        drawArc(color = ink, startAngle = 185f, sweepAngle = 170f, useCenter = false, topLeft = dome.topLeft, size = dome.size, style = stroke)

        // Sleepy horizontal-lined closed eyes (≡  ≡)
        listOf(w * 0.37f, w * 0.63f).forEach { eyeCx ->
            val halfEye = w * 0.055f
            for (row in -1..1) {
                val y = h * 0.43f + row * (h * 0.028f)
                drawLine(
                    color = ink,
                    start = Offset(eyeCx - halfEye, y),
                    end = Offset(eyeCx + halfEye, y),
                    strokeWidth = 1.25.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Plump folded scarf pile covering the lower half
        val pile = Path().apply {
            moveTo(w * 0.14f, h * 0.56f)
            cubicTo(w * 0.26f, h * 0.49f, w * 0.44f, h * 0.52f, w * 0.52f, h * 0.50f)
            cubicTo(w * 0.64f, h * 0.48f, w * 0.78f, h * 0.50f, w * 0.86f, h * 0.58f)
            cubicTo(w * 0.90f, h * 0.69f, w * 0.82f, h * 0.81f, w * 0.68f, h * 0.82f)
            lineTo(w * 0.28f, h * 0.82f)
            cubicTo(w * 0.14f, h * 0.81f, w * 0.09f, h * 0.68f, w * 0.14f, h * 0.56f)
            close()
        }
        drawPath(pile, color = scarf)

        // Fold shadow ribbon across middle
        val fold = Path().apply {
            moveTo(w * 0.42f, h * 0.52f)
            cubicTo(w * 0.40f, h * 0.63f, w * 0.45f, h * 0.74f, w * 0.56f, h * 0.78f)
            cubicTo(w * 0.62f, h * 0.72f, w * 0.62f, h * 0.59f, w * 0.56f, h * 0.50f)
            close()
        }
        drawPath(fold, color = shadow.copy(alpha = 0.28f))
        drawLine(ink.copy(alpha = 0.5f), Offset(w * 0.22f, h * 0.68f), Offset(w * 0.42f, h * 0.66f), lineW * 0.7f, StrokeCap.Round)
        drawPath(pile, color = ink, style = stroke)

        // Subtle fringe ticks on bottom-right edge
        for (i in 0..2) {
            val fx = w * (0.71f + i * 0.05f)
            drawLine(ink, Offset(fx, h * 0.81f), Offset(fx + 2.dp.toPx(), h * 0.88f), lineW * 0.75f, StrokeCap.Round)
        }

        // Subtle floating 'z' and 'Z'
        drawMiniZ(Offset(w * 0.74f, h * 0.28f), sizePx = w * 0.075f, color = palette.staffGold, strokeW = 1.3.dp.toPx())
        drawMiniZ(Offset(w * 0.84f, h * 0.17f), sizePx = w * 0.105f, color = palette.staffGold.copy(alpha = 0.82f), strokeW = 1.45.dp.toPx())
    }
}

private fun DrawScope.drawMiniZ(center: Offset, sizePx: Float, color: Color, strokeW: Float) {
    val half = sizePx / 2f
    val path = Path().apply {
        moveTo(center.x - half, center.y - half)
        lineTo(center.x + half, center.y - half)
        lineTo(center.x - half, center.y + half)
        lineTo(center.x + half, center.y + half)
    }
    drawPath(path, color = color, style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/**
 * Empty Search doodle: slightly tilted magnifying glass with lens glint and deadpan '- -' eyes.
 */
@Composable
fun AureoleLostSearchDoodle(
    isLight: Boolean,
    doodleSize: Dp = 84.dp,
    modifier: Modifier = Modifier
) {
    val palette = resolveAureoleExtraColors(isLight)
    val ink = palette.inkOutline
    val glassFill = palette.scarfBlue.copy(alpha = if (isLight) 0.26f else 0.20f)
    val gold = palette.staffGold

    Canvas(modifier = modifier.size(doodleSize)) {
        val w = size.width
        val h = size.height
        val lineW = 1.7.dp.toPx()
        val stroke = Stroke(width = lineW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val cx = w * 0.44f
        val cy = h * 0.43f
        val r = w * 0.24f

        rotate(degrees = -12f, pivot = Offset(cx, cy)) {
            // Handle
            val handlePath = Path().apply {
                moveTo(cx + r * 0.68f, cy + r * 0.68f)
                lineTo(cx + r * 1.48f, cy + r * 1.48f)
            }
            drawPath(handlePath, color = palette.trunkLeather, style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round))
            drawPath(handlePath, color = ink, style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round))

            // Lens fill & brass outer rim
            drawCircle(color = glassFill, radius = r, center = Offset(cx, cy))
            drawCircle(color = gold, radius = r, center = Offset(cx, cy), style = Stroke(width = 2.6.dp.toPx()))
            drawCircle(color = ink, radius = r + 1.3.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 1.1.dp.toPx()))

            // Upper-left specular lens glint
            drawArc(
                color = Color.White.copy(alpha = if (isLight) 0.72f else 0.48f),
                startAngle = 200f,
                sweepAngle = 52f,
                useCenter = false,
                topLeft = Offset(cx - r * 0.72f, cy - r * 0.72f),
                size = Size(r * 1.44f, r * 1.44f),
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
            )

            // Deadpan '- -' dash eyes
            drawLine(ink, Offset(cx - r * 0.44f, cy + r * 0.06f), Offset(cx - r * 0.14f, cy + r * 0.06f), lineW, StrokeCap.Round)
            drawLine(ink, Offset(cx + r * 0.14f, cy + r * 0.06f), Offset(cx + r * 0.44f, cy + r * 0.06f), lineW, StrokeCap.Round)
        }

        // Tiny ambient star glint
        drawFourPointStar(Offset(w * 0.78f, h * 0.24f), outerRadius = 4.2.dp.toPx(), innerRadius = 1.1.dp.toPx(), color = gold)
    }
}

/**
 * Empty Favorites doodle: closed linen journal bound with a chestnut tie,
 * paired with a symmetrical silver Mirrored Lotus ring line-art silhouette resting beside it.
 */
@Composable
fun AureoleKeepsakeNotebookDoodle(
    isLight: Boolean,
    doodleSize: Dp = 84.dp,
    modifier: Modifier = Modifier
) {
    val palette = resolveAureoleExtraColors(isLight)
    val ink = palette.inkOutline
    val cover = if (isLight) Color(0xFFFBF9F4) else Color(0xFF252B3B)
    val spine = palette.warmLeatherSand.copy(alpha = if (isLight) 0.68f else 0.48f)
    val silver = if (isLight) Color(0xFF7D899B) else Color(0xFFC8D3E4)

    Canvas(modifier = modifier.size(doodleSize)) {
        val w = size.width
        val h = size.height
        val lineW = 1.55.dp.toPx()
        val stroke = Stroke(width = lineW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Small closed linen journal positioned slightly left
        val left = w * 0.14f
        val top = h * 0.18f
        val bw = w * 0.46f
        val bh = h * 0.62f
        val radius = CornerRadius(7.dp.toPx(), 7.dp.toPx())

        drawRoundRect(
            color = palette.scarfBlueShadow.copy(alpha = 0.20f),
            topLeft = Offset(left + 2.5.dp.toPx(), top + 2.5.dp.toPx()),
            size = Size(bw, bh),
            cornerRadius = radius
        )
        drawRoundRect(color = cover, topLeft = Offset(left, top), size = Size(bw, bh), cornerRadius = radius)
        drawRoundRect(
            color = spine,
            topLeft = Offset(left, top),
            size = Size(bw * 0.24f, bh),
            cornerRadius = radius
        )
        drawLine(ink.copy(alpha = 0.55f), Offset(left + bw * 0.24f, top + 2.dp.toPx()), Offset(left + bw * 0.24f, top + bh - 2.dp.toPx()), lineW * 0.7f)

        // Chestnut horizontal tie ribbon + small bow knot
        val tieY = top + bh * 0.58f
        drawLine(palette.chestnutButton, Offset(left - 1.dp.toPx(), tieY), Offset(left + bw + 2.dp.toPx(), tieY), 2.8.dp.toPx(), StrokeCap.Round)
        drawCircle(color = palette.chestnutButton, radius = 3.dp.toPx(), center = Offset(left + bw + 1.dp.toPx(), tieY))

        // Tiny gold blind-embossed star line on cover
        drawFourPointStar(Offset(left + bw * 0.64f, top + bh * 0.30f), outerRadius = 4.2.dp.toPx(), innerRadius = 1.2.dp.toPx(), color = palette.staffGold.copy(alpha = 0.85f))
        drawRoundRect(color = ink, topLeft = Offset(left, top), size = Size(bw, bh), cornerRadius = radius, style = stroke)

        // Symmetrical Mirrored Lotus ring resting softly beside the bottom-right edge
        val rx = w * 0.73f
        val ry = h * 0.67f
        val ringRx = w * 0.16f
        val ringRy = h * 0.11f

        // Oval band shadow + silver band
        drawOval(
            color = silver.copy(alpha = 0.18f),
            topLeft = Offset(rx - ringRx, ry - ringRy + 2.dp.toPx()),
            size = Size(ringRx * 2f, ringRy * 2f)
        )
        drawOval(
            color = silver,
            topLeft = Offset(rx - ringRx, ry - ringRy),
            size = Size(ringRx * 2f, ringRy * 2f),
            style = Stroke(width = 2.2.dp.toPx())
        )
        drawOval(
            color = ink,
            topLeft = Offset(rx - ringRx, ry - ringRy),
            size = Size(ringRx * 2f, ringRy * 2f),
            style = Stroke(width = 0.9.dp.toPx())
        )

        // 4 tiny bead pips at bottom curve of band
        for (i in 0..3) {
            val bx = rx - 3.6.dp.toPx() + i * 2.4.dp.toPx()
            drawCircle(color = ink.copy(alpha = 0.65f), radius = 0.85.dp.toPx(), center = Offset(bx, ry + ringRy))
        }

        // Symmetrical Mirrored Lotus emblem perched at top of the ring
        val lx = rx
        val ly = ry - ringRy
        // Side curved leaf petals
        listOf(-1f, 1f).forEach { dir ->
            val leaf = Path().apply {
                moveTo(lx, ly + 1.dp.toPx())
                cubicTo(
                    lx + dir * 5.dp.toPx(), ly + 1.dp.toPx(),
                    lx + dir * 8.5.dp.toPx(), ly - 2.5.dp.toPx(),
                    lx + dir * 9.5.dp.toPx(), ly - 6.dp.toPx()
                )
                cubicTo(
                    lx + dir * 5.5.dp.toPx(), ly - 6.dp.toPx(),
                    lx + dir * 2.5.dp.toPx(), ly - 3.dp.toPx(),
                    lx, ly + 1.dp.toPx()
                )
                close()
            }
            drawPath(leaf, color = cover)
            drawPath(leaf, color = silver, style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Round))
            drawPath(leaf, color = ink, style = Stroke(width = 0.85.dp.toPx(), join = StrokeJoin.Round))
        }
        // Center teardrop lotus petal
        val centerPetal = Path().apply {
            moveTo(lx, ly + 1.5.dp.toPx())
            cubicTo(lx - 4.2.dp.toPx(), ly - 1.5.dp.toPx(), lx - 3.2.dp.toPx(), ly - 8.dp.toPx(), lx, ly - 10.dp.toPx())
            cubicTo(lx + 3.2.dp.toPx(), ly - 8.dp.toPx(), lx + 4.2.dp.toPx(), ly - 1.5.dp.toPx(), lx, ly + 1.5.dp.toPx())
            close()
        }
        drawPath(centerPetal, color = palette.scarfBlueHighlight.copy(alpha = if (isLight) 0.55f else 0.42f))
        drawPath(centerPetal, color = ink, style = Stroke(width = 1.05.dp.toPx(), join = StrokeJoin.Round))
        drawCircle(color = ink, radius = 0.9.dp.toPx(), center = Offset(lx, ly - 2.2.dp.toPx()))
        drawCircle(color = ink, radius = 0.65.dp.toPx(), center = Offset(lx, ly - 5.2.dp.toPx()))

        // Subtle glint beside the ring
        drawFourPointStar(Offset(w * 0.86f, h * 0.40f), outerRadius = 3.2.dp.toPx(), innerRadius = 0.9.dp.toPx(), color = palette.staffGold.copy(alpha = 0.85f))
    }
}

/**
 * Empty Vault doodle: clean rounded reddish-wood chest bound with antique-brass bands,
 * lid cracked slightly open revealing a dark interior slit, and one tiny '?' sparkle above.
 * Strictly zero character limbs or face.
 */
@Composable
fun AureoleMimicChestDoodle(
    isLight: Boolean,
    doodleSize: Dp = 84.dp,
    modifier: Modifier = Modifier
) {
    val palette = resolveAureoleExtraColors(isLight)
    val ink = palette.inkOutline
    val wood = if (isLight) Color(0xFF9C5447) else Color(0xFF8C4C42)
    val woodShade = if (isLight) Color(0xFF7B3E34) else Color(0xFF6B362E)
    val brass = palette.staffGold
    val slitColor = Color(0xFF141720)

    Canvas(modifier = modifier.size(doodleSize)) {
        val w = size.width
        val h = size.height
        val lineW = 1.6.dp.toPx()
        val stroke = Stroke(width = lineW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        val left = w * 0.16f
        val cw = w * 0.68f
        val bodyTop = h * 0.50f
        val bodyH = h * 0.32f
        val strapW = cw * 0.11f

        // Dark interior slit visible between slightly ajar lid and base
        drawRoundRect(
            color = slitColor,
            topLeft = Offset(left + 2.dp.toPx(), bodyTop - 6.dp.toPx()),
            size = Size(cw - 4.dp.toPx(), 10.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )

        // Chest base box with subtle lower wood shade
        drawRoundRect(
            color = wood,
            topLeft = Offset(left, bodyTop),
            size = Size(cw, bodyH),
            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
        )
        drawRoundRect(
            color = woodShade.copy(alpha = 0.45f),
            topLeft = Offset(left, bodyTop + bodyH * 0.62f),
            size = Size(cw, bodyH * 0.38f),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )
        // Antique brass vertical bands on base
        drawRect(color = brass, topLeft = Offset(left + cw * 0.17f, bodyTop), size = Size(strapW, bodyH))
        drawRect(color = brass, topLeft = Offset(left + cw * 0.72f, bodyTop), size = Size(strapW, bodyH))
        // Subtle brass lower trim line
        drawLine(brass, Offset(left + 2.dp.toPx(), bodyTop + bodyH - 2.dp.toPx()), Offset(left + cw - 2.dp.toPx(), bodyTop + bodyH - 2.dp.toPx()), 1.8.dp.toPx(), StrokeCap.Round)
        drawRoundRect(
            color = ink,
            topLeft = Offset(left, bodyTop),
            size = Size(cw, bodyH),
            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
            style = stroke
        )

        // Slightly ajar arched lid tilted gently from the left hinge
        rotate(degrees = -8f, pivot = Offset(left, bodyTop - 3.dp.toPx())) {
            val lidBottom = bodyTop - 4.dp.toPx()
            val lidPath = Path().apply {
                moveTo(left, lidBottom)
                cubicTo(left, lidBottom - h * 0.25f, left + cw, lidBottom - h * 0.25f, left + cw, lidBottom)
                close()
            }
            drawPath(lidPath, color = wood)
            // Twin brass arch bands aligned with base straps
            drawLine(brass, Offset(left + cw * 0.225f, lidBottom - h * 0.165f), Offset(left + cw * 0.225f, lidBottom), strapW * 0.92f, StrokeCap.Butt)
            drawLine(brass, Offset(left + cw * 0.775f, lidBottom - h * 0.165f), Offset(left + cw * 0.775f, lidBottom), strapW * 0.92f, StrokeCap.Butt)
            drawPath(lidPath, color = ink, style = stroke)

            // Minimal brass front clasp
            drawRoundRect(
                color = brass,
                topLeft = Offset(left + cw * 0.44f, lidBottom - 5.dp.toPx()),
                size = Size(cw * 0.12f, 8.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
            drawRoundRect(
                color = ink,
                topLeft = Offset(left + cw * 0.44f, lidBottom - 5.dp.toPx()),
                size = Size(cw * 0.12f, 8.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Single tiny '?' sparkle above
        val qx = w * 0.79f
        val qy = h * 0.21f
        val qPath = Path().apply {
            moveTo(qx - 2.8.dp.toPx(), qy - 1.8.dp.toPx())
            cubicTo(qx - 2.8.dp.toPx(), qy - 6.6.dp.toPx(), qx + 3.8.dp.toPx(), qy - 6.6.dp.toPx(), qx + 2.8.dp.toPx(), qy - 0.8.dp.toPx())
            cubicTo(qx + 2.2.dp.toPx(), qy + 1.2.dp.toPx(), qx, qy + 1.4.dp.toPx(), qx, qy + 3.2.dp.toPx())
        }
        drawPath(qPath, color = brass, style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(color = brass, radius = 0.95.dp.toPx(), center = Offset(qx, qy + 6.2.dp.toPx()))
        drawFourPointStar(Offset(w * 0.22f, h * 0.23f), outerRadius = 3.2.dp.toPx(), innerRadius = 0.9.dp.toPx(), color = palette.scarfBlue)
    }
}

/**
 * Themed Aureole Parchment / Starlight toast note replacing harsh matte-black system Toasts.
 * Light Mode: frosted cream linen (#FAF7F0 @ 94%), crisp antique-gold hairline (#DFD4BE), slate ink.
 * Dark Mode: frosted moonlit stone (#1D212D @ 92%), gold rim (#DDB668 @ 42%), candlelit cream ink.
 */
@Composable
fun AureoleParchmentToast(
    message: String,
    isLight: Boolean,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    val bgColor = if (isLight) Color(0xF0FAF7F0) else Color(0xEB1D212D)
    val borderColor = if (isLight) Color(0xFFDFD4BE) else Color(0x6BDDB668)
    val textColor = if (isLight) Color(0xFF2A2D36) else Color(0xFFEFECE4)
    val starColor = if (isLight) Color(0xFFC49A45) else Color(0xFFDDB668)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .widthIn(max = 320.dp)
            .shadow(
                elevation = if (isLight) 6.dp else 8.dp,
                shape = shape,
                ambientColor = if (isLight) Color(0x285B4A2E) else Color(0x55000000),
                spotColor = if (isLight) Color(0x225B4A2E) else Color(0x66000000)
            )
            .background(bgColor, shape)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 15.dp, vertical = 10.dp)
    ) {
        Text(
            text = "✦",
            color = starColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = message,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 17.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Restrained in-place Blue-Moon pull-to-refresh bloom indicator.
 * Renders a compact horizontal trio of 5-petal pale-blue flowers with antique-gold dot centers.
 * Strictly NO falling leaves, NO falling petals, and NO particle scatter.
 */
@Composable
fun AureolePullRefreshBloom(
    pullFraction: Float,
    isRefreshing: Boolean,
    isLight: Boolean,
    enableMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = resolveAureoleExtraColors(isLight)
    val pulseFactor = if (isRefreshing && enableMotion) {
        val transition = rememberInfiniteTransition(label = "aureolePullBloom")
        val p by transition.animateFloat(
            initialValue = 0.90f,
            targetValue = 1.10f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = EaseInOutSine),
                repeatMode = RepeatMode.Reverse
            ),
            label = "aureolePullBloomPulse"
        )
        p
    } else {
        1f
    }

    val clamped = if (isRefreshing) 1f else pullFraction.coerceIn(0f, 1f)
    val alphaBase = ((clamped - 0.08f) / 0.42f).coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .width(64.dp)
            .height(28.dp)
            .graphicsLayer {
                alpha = alphaBase
                val baseScale = if (isRefreshing) pulseFactor else (0.58f + 0.42f * clamped)
                scaleX = baseScale
                scaleY = baseScale
            }
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val petalBlue = if (isLight) Color(0xFF83B4CE) else Color(0xFF9ACCE6)
        val dotGold = palette.staffGold

        // Left & right smaller flanking blooms emerge slightly after center bloom
        val sideProgress = ((clamped - 0.25f) / 0.75f).coerceIn(0f, 1f)
        if (sideProgress > 0.05f) {
            val sideR = 5.4.dp.toPx() * (0.45f + 0.55f * sideProgress)
            drawBlueMoonBloom(
                center = Offset(cx - 17.dp.toPx(), cy + 2.dp.toPx()),
                radius = sideR,
                rotationDeg = -18f,
                petalColor = petalBlue.copy(alpha = 0.80f * sideProgress),
                centerColor = dotGold.copy(alpha = 0.92f * sideProgress)
            )
            drawBlueMoonBloom(
                center = Offset(cx + 17.dp.toPx(), cy + 2.dp.toPx()),
                radius = sideR,
                rotationDeg = 20f,
                petalColor = petalBlue.copy(alpha = 0.80f * sideProgress),
                centerColor = dotGold.copy(alpha = 0.92f * sideProgress)
            )
        }

        // Larger central Blue-Moon bloom
        val centerR = 7.6.dp.toPx() * (0.45f + 0.55f * clamped)
        val luminanceBoost = if (isRefreshing && enableMotion) {
            0.85f + ((pulseFactor - 0.90f) / 0.20f) * 0.15f
        } else 0.92f
        drawBlueMoonBloom(
            center = Offset(cx, cy - 1.dp.toPx()),
            radius = centerR,
            rotationDeg = (1f - clamped) * -28f,
            petalColor = petalBlue.copy(alpha = luminanceBoost),
            centerColor = dotGold
        )
    }
}

/**
 * Tiny crisp wooden/brass Mimic chest peeking open in the top-right corner of the
 * Aureole theme preview card after its 3-tap secret trigger.
 */
@Composable
fun AureoleMimicCornerPeek(
    isLight: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = resolveAureoleExtraColors(isLight)
    Canvas(modifier = modifier.size(28.dp)) {
        val w = size.width
        val h = size.height
        val cw = w * 0.78f
        val left = (w - cw) / 2f
        val bodyTop = h * 0.48f
        val bodyH = h * 0.40f
        val wood = if (isLight) Color(0xFF8C5343) else Color(0xFF7B483A)
        val brass = palette.staffGold
        val ink = palette.inkOutline
        val slit = Color(0xFF1A100F)

        // Base chest box
        drawRoundRect(
            color = wood,
            topLeft = Offset(left, bodyTop),
            size = Size(cw, bodyH),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
        drawLine(brass, Offset(left + cw * 0.24f, bodyTop), Offset(left + cw * 0.24f, bodyTop + bodyH), 1.8.dp.toPx(), StrokeCap.Butt)
        drawLine(brass, Offset(left + cw * 0.76f, bodyTop), Offset(left + cw * 0.76f, bodyTop + bodyH), 1.8.dp.toPx(), StrokeCap.Butt)
        drawRoundRect(
            color = ink,
            topLeft = Offset(left, bodyTop),
            size = Size(cw, bodyH),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            style = Stroke(width = 1.dp.toPx())
        )

        // Dark ajar interior gap
        drawRect(color = slit, topLeft = Offset(left + 1.dp.toPx(), bodyTop - 3.dp.toPx()), size = Size(cw - 2.dp.toPx(), 3.2.dp.toPx()))

        // Snapped-open curved lid
        rotate(degrees = -18f, pivot = Offset(left, bodyTop - 2.5.dp.toPx())) {
            val lidBottom = bodyTop - 2.8.dp.toPx()
            val lid = Path().apply {
                moveTo(left, lidBottom)
                cubicTo(left, lidBottom - h * 0.28f, left + cw, lidBottom - h * 0.28f, left + cw, lidBottom)
                close()
            }
            drawPath(lid, color = wood)
            drawLine(brass, Offset(left + cw * 0.24f, lidBottom - h * 0.17f), Offset(left + cw * 0.24f, lidBottom), 1.6.dp.toPx(), StrokeCap.Butt)
            drawLine(brass, Offset(left + cw * 0.76f, lidBottom - h * 0.17f), Offset(left + cw * 0.76f, lidBottom), 1.6.dp.toPx(), StrokeCap.Butt)
            drawPath(lid, color = ink, style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round))
        }
    }
}

/**
 * Rare ultra-faint dark-mode Era shooting star streaking diagonally across upper header
 * whitespace once every 45–60s for ~0.8s. Zero cost when disabled or in Light Mode.
 */
@Composable
fun AureoleShootingStarOverlay(
    isDark: Boolean,
    enableMotion: Boolean,
    modifier: Modifier = Modifier
) {
    if (!isDark || !enableMotion) return

    val progress = remember { Animatable(0f) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            val waitMs = Random.nextLong(from = 45_000L, until = 60_000L)
            delay(waitMs)
            visible = true
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 820, easing = LinearEasing)
            )
            visible = false
        }
    }

    if (!visible) return

    Canvas(modifier = modifier) {
        val p = progress.value
        val fade = sin(p * PI).toFloat().coerceIn(0f, 1f) * 0.28f
        if (fade <= 0.005f) return@Canvas

        val startX = size.width * 0.14f
        val startY = size.height * 0.10f
        val travelX = size.width * 0.68f
        val travelY = size.height * 0.78f

        val headX = startX + travelX * p
        val headY = startY + travelY * p
        val tailLen = 0.22f
        val tailP = (p - tailLen).coerceAtLeast(0f)
        val tailX = startX + travelX * tailP
        val tailY = startY + travelY * tailP

        val gold = Color(0xFFDDB668)
        drawLine(
            brush = Brush.linearGradient(
                0f to Color.Transparent,
                0.78f to gold.copy(alpha = fade * 0.65f),
                1f to Color(0xFFFFF4D6).copy(alpha = fade),
                start = Offset(tailX, tailY),
                end = Offset(headX, headY)
            ),
            start = Offset(tailX, tailY),
            end = Offset(headX, headY),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = Color(0xFFFFF4D6).copy(alpha = fade),
            radius = 1.4.dp.toPx(),
            center = Offset(headX, headY)
        )
    }
}

