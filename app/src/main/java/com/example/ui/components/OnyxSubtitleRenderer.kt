package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.OnyxSubtitleStyle
import com.example.model.SubtitleColorOption
import com.example.model.SubtitleCustomization
import com.example.ui.theme.InterFontFamily

/**
 * Shared 7-Style Architectural Monochrome Onyx Subtitle Renderer used both live inside
 * VideoPlayerScreen (for embedded ExoPlayer onCues and external .srt/.ass/.vtt tracks)
 * and inside the 2-column visual card grid in Settings -> Subtitles.
 */
@Composable
fun OnyxStyledSubtitleCue(
    text: String,
    customization: SubtitleCustomization,
    modifier: Modifier = Modifier,
    fontSizeOverrideSp: Float? = null,
    isMiniPreview: Boolean = false
) {
    val effectiveSizeSp = (fontSizeOverrideSp ?: customization.fontSizeSp).coerceIn(9.5f, 44f)
    val customTint = Color(customization.textColorHex)
    val hasCustomColor = customization.textColorHex != SubtitleColorOption.PURE_WHITE.hexColor
    val textColor = if (hasCustomColor) customTint else Color.White
    val opacityScale = if (isMiniPreview) {
        1f
    } else {
        (customization.backgroundOpacity / 0.65f).coerceIn(0.25f, 1.35f)
    }
    val maxPreviewLines = if (isMiniPreview) 1 else Int.MAX_VALUE
    val previewOverflow = if (isMiniPreview) TextOverflow.Ellipsis else TextOverflow.Clip

    when (customization.style) {
        OnyxSubtitleStyle.ONYX_PILL -> {
            // 1. Onyx Pill (Default): Crisp white sans-serif inside dark translucent smoked rounded pill (zero border)
            val pillAlpha = (0.72f * opacityScale).coerceIn(0.18f, 0.94f)
            val cornerRadius = if (isMiniPreview) 11.dp else 16.dp
            val hPad = if (isMiniPreview) 10.dp else 16.dp
            val vPad = if (isMiniPreview) 4.dp else 6.dp
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .clip(RoundedCornerShape(cornerRadius))
                    .background(Color(0xFF14161A).copy(alpha = pillAlpha))
                    .padding(horizontal = hPad, vertical = vPad)
                    .testTag("live_subtitle_overlay_box")
            ) {
                Text(
                    text = text,
                    maxLines = maxPreviewLines,
                    overflow = previewOverflow,
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = effectiveSizeSp.sp,
                        color = textColor,
                        textAlign = TextAlign.Center
                    )
                )
            }
        }

        OnyxSubtitleStyle.OBSIDIAN_GLASS -> {
            // 2. Obsidian Glass: Smoked glass capsule with 1dp vertical specular platinum hairline border + top sheen
            val glassAlpha = (0.80f * opacityScale).coerceIn(0.22f, 0.95f)
            val shape = RoundedCornerShape(if (isMiniPreview) 10.dp else 14.dp)
            val hPad = if (isMiniPreview) 10.dp else 16.dp
            val vPad = if (isMiniPreview) 4.dp else 7.dp
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .clip(shape)
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color(0xFF1A1E28).copy(alpha = glassAlpha),
                            0.38f to Color(0xFF0C0E14).copy(alpha = glassAlpha),
                            1.00f to Color(0xFF0A0C11).copy(alpha = glassAlpha)
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0x88FFFFFF),
                                Color(0x1AFFFFFF),
                                Color(0x4DFFFFFF)
                            )
                        ),
                        shape = shape
                    )
                    .padding(horizontal = hPad, vertical = vPad)
                    .testTag("live_subtitle_overlay_box")
            ) {
                Text(
                    text = text,
                    maxLines = maxPreviewLines,
                    overflow = previewOverflow,
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = effectiveSizeSp.sp,
                        color = if (hasCustomColor) customTint else Color(0xFFF6F8FC),
                        textAlign = TextAlign.Center
                    )
                )
            }
        }

        OnyxSubtitleStyle.MINIMALIST_BAR -> {
            // 3. Minimalist Bar: Lower-third dark strip with sharp 3dp pure-white vertical left accent bar
            val stripAlpha = (0.85f * opacityScale).coerceIn(0.24f, 0.96f)
            val stripShape = RoundedCornerShape(
                topStart = 2.dp,
                bottomStart = 2.dp,
                topEnd = if (isMiniPreview) 6.dp else 8.dp,
                bottomEnd = if (isMiniPreview) 6.dp else 8.dp
            )
            val barWidth = if (isMiniPreview) 2.5.dp else 3.dp
            val startGap = if (isMiniPreview) 7.dp else 12.dp
            val endPad = if (isMiniPreview) 9.dp else 15.dp
            val vPad = if (isMiniPreview) 4.dp else 6.dp
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = modifier
                    .height(IntrinsicSize.Min)
                    .clip(stripShape)
                    .background(Color(0xFF0A0C10).copy(alpha = stripAlpha))
                    .testTag("live_subtitle_overlay_box")
            ) {
                Box(
                    modifier = Modifier
                        .width(barWidth)
                        .fillMaxHeight()
                        .background(Color.White)
                )
                Spacer(modifier = Modifier.width(startGap))
                Text(
                    text = text,
                    maxLines = maxPreviewLines,
                    overflow = previewOverflow,
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = effectiveSizeSp.sp,
                        color = textColor,
                        textAlign = TextAlign.Start
                    ),
                    modifier = Modifier.padding(end = endPad, top = vPad, bottom = vPad)
                )
            }
        }

        OnyxSubtitleStyle.CINEMA_BRACKETS -> {
            // 4. Cinema Brackets: Subtle dark smoked backdrop with crisp 1.5dp platinum L-shaped corner brackets
            val backdropAlpha = (0.60f * opacityScale).coerceIn(0.18f, 0.88f)
            val armDp = if (isMiniPreview) 5.5.dp else 9.dp
            val strokeDp = if (isMiniPreview) 1.2.dp else 1.5.dp
            val hPad = if (isMiniPreview) 9.dp else 16.dp
            val vPad = if (isMiniPreview) 4.5.dp else 7.dp
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .background(Color(0xFF07090D).copy(alpha = backdropAlpha))
                    .drawBehind {
                        val arm = armDp.toPx()
                        val sw = strokeDp.toPx()
                        val inset = sw / 2f
                        val bracketColor = Color(0xFFE6ECF5)
                        val w = size.width
                        val h = size.height

                        // Top-Left L-bracket
                        drawLine(bracketColor, Offset(inset, inset), Offset(inset + arm, inset), sw, StrokeCap.Square)
                        drawLine(bracketColor, Offset(inset, inset), Offset(inset, inset + arm), sw, StrokeCap.Square)
                        // Top-Right L-bracket
                        drawLine(bracketColor, Offset(w - inset, inset), Offset(w - inset - arm, inset), sw, StrokeCap.Square)
                        drawLine(bracketColor, Offset(w - inset, inset), Offset(w - inset, inset + arm), sw, StrokeCap.Square)
                        // Bottom-Left L-bracket
                        drawLine(bracketColor, Offset(inset, h - inset), Offset(inset + arm, h - inset), sw, StrokeCap.Square)
                        drawLine(bracketColor, Offset(inset, h - inset), Offset(inset, h - inset - arm), sw, StrokeCap.Square)
                        // Bottom-Right L-bracket
                        drawLine(bracketColor, Offset(w - inset, h - inset), Offset(w - inset - arm, h - inset), sw, StrokeCap.Square)
                        drawLine(bracketColor, Offset(w - inset, h - inset), Offset(w - inset, h - inset - arm), sw, StrokeCap.Square)
                    }
                    .padding(horizontal = hPad, vertical = vPad)
                    .testTag("live_subtitle_overlay_box")
            ) {
                Text(
                    text = text,
                    maxLines = maxPreviewLines,
                    overflow = previewOverflow,
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = effectiveSizeSp.sp,
                        color = textColor,
                        textAlign = TextAlign.Center
                    )
                )
            }
        }

        OnyxSubtitleStyle.SOFT_CINEMA_RIBBON -> {
            // 5. Soft Cinema Ribbon: Borderless horizontally feathered dark gradient band + delicate 0.7dp top/bottom fading hairlines
            val centerAlpha = (0.80f * opacityScale).coerceIn(0.22f, 0.94f)
            val hPad = if (isMiniPreview) 14.dp else 28.dp
            val vPad = if (isMiniPreview) 4.5.dp else 7.dp
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .background(
                        Brush.horizontalGradient(
                            0.00f to Color.Transparent,
                            0.14f to Color(0xFF06070A).copy(alpha = centerAlpha),
                            0.86f to Color(0xFF06070A).copy(alpha = centerAlpha),
                            1.00f to Color.Transparent
                        )
                    )
                    .drawBehind {
                        val ruleWidth = 0.7.dp.toPx()
                        val ruleBrush = Brush.horizontalGradient(
                            0.00f to Color.Transparent,
                            0.18f to Color(0x52E2E8F0),
                            0.50f to Color(0x88FFFFFF),
                            0.82f to Color(0x52E2E8F0),
                            1.00f to Color.Transparent
                        )
                        drawLine(
                            brush = ruleBrush,
                            start = Offset(0f, ruleWidth / 2f),
                            end = Offset(size.width, ruleWidth / 2f),
                            strokeWidth = ruleWidth
                        )
                        drawLine(
                            brush = ruleBrush,
                            start = Offset(0f, size.height - ruleWidth / 2f),
                            end = Offset(size.width, size.height - ruleWidth / 2f),
                            strokeWidth = ruleWidth
                        )
                    }
                    .padding(horizontal = hPad, vertical = vPad)
                    .testTag("live_subtitle_overlay_box")
            ) {
                Text(
                    text = text,
                    maxLines = maxPreviewLines,
                    overflow = previewOverflow,
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = effectiveSizeSp.sp,
                        color = textColor,
                        textAlign = TextAlign.Center
                    )
                )
            }
        }

        OnyxSubtitleStyle.CHAMFERED_PLATE -> {
            // 6. Chamfered Plate: Matte deep obsidian plate clipped with 45° angled chamfered corners + 1dp silver-slate outline
            val plateAlpha = (0.91f * opacityScale).coerceIn(0.32f, 0.98f)
            val chamferDp = if (isMiniPreview) 5.dp else 8.dp
            val hPad = if (isMiniPreview) 10.dp else 16.dp
            val vPad = if (isMiniPreview) 4.5.dp else 7.dp
            val density = LocalDensity.current
            val chamferPx = with(density) { chamferDp.toPx() }
            val chamferShape = remember(chamferPx) {
                GenericShape { size, _ ->
                    val c = chamferPx.coerceAtMost(minOf(size.width, size.height) * 0.42f)
                    moveTo(c, 0f)
                    lineTo(size.width - c, 0f)
                    lineTo(size.width, c)
                    lineTo(size.width, size.height - c)
                    lineTo(size.width - c, size.height)
                    lineTo(c, size.height)
                    lineTo(0f, size.height - c)
                    lineTo(0f, c)
                    close()
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .clip(chamferShape)
                    .background(Color(0xFF080A0E).copy(alpha = plateAlpha))
                    .drawWithContent {
                        drawContent()
                        val sw = 1.dp.toPx()
                        val half = sw / 2f
                        val c = chamferPx.coerceAtMost(minOf(size.width, size.height) * 0.42f)
                        val outlinePath = Path().apply {
                            moveTo(c, half)
                            lineTo(size.width - c, half)
                            lineTo(size.width - half, c)
                            lineTo(size.width - half, size.height - c)
                            lineTo(size.width - c, size.height - half)
                            lineTo(c, size.height - half)
                            lineTo(half, size.height - c)
                            lineTo(half, c)
                            close()
                        }
                        drawPath(
                            path = outlinePath,
                            color = Color(0x52D0D6E2),
                            style = Stroke(width = sw, join = StrokeJoin.Miter)
                        )
                    }
                    .padding(horizontal = hPad, vertical = vPad)
                    .testTag("live_subtitle_overlay_box")
            ) {
                Text(
                    text = text,
                    maxLines = maxPreviewLines,
                    overflow = previewOverflow,
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.25.sp,
                        fontSize = effectiveSizeSp.sp,
                        color = textColor,
                        textAlign = TextAlign.Center
                    )
                )
            }
        }

        OnyxSubtitleStyle.PURE_FLOATING -> {
            // 7. Pure Floating: Zero-container borderless theatrical subtitles with clean black outline + deep soft drop shadow
            val hPad = if (isMiniPreview) 4.dp else 10.dp
            val vPad = if (isMiniPreview) 2.dp else 4.dp
            val strokeWidthPx = if (isMiniPreview) 2.4f else 3.5f
            val baseStyle = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = effectiveSizeSp.sp,
                textAlign = TextAlign.Center
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .background(Color.Transparent)
                    .padding(horizontal = hPad, vertical = vPad)
                    .testTag("live_subtitle_overlay_box")
            ) {
                Text(
                    text = text,
                    maxLines = maxPreviewLines,
                    overflow = previewOverflow,
                    style = baseStyle.copy(
                        color = Color(0xF2000000),
                        drawStyle = Stroke(
                            width = strokeWidthPx,
                            join = StrokeJoin.Round
                        ),
                        shadow = Shadow(
                            color = Color(0xE6000000),
                            offset = Offset(1.5f, 2f),
                            blurRadius = if (isMiniPreview) 4f else 7f
                        )
                    )
                )
                Text(
                    text = text,
                    maxLines = maxPreviewLines,
                    overflow = previewOverflow,
                    style = baseStyle.copy(
                        color = textColor,
                        shadow = Shadow(
                            color = Color(0xCC000000),
                            offset = Offset(1f, 1.5f),
                            blurRadius = if (isMiniPreview) 3f else 5f
                        )
                    )
                )
            }
        }
    }
}
