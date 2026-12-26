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
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.OnyxCustomFontManager
import com.example.model.AppFontPreset
import com.example.model.OnyxSubtitleStyle
import com.example.model.SubtitleBorderStyle
import com.example.model.SubtitleCustomization
import com.example.ui.theme.RawRobotoFontFamily
import com.example.ui.theme.resolveBuiltInFontFamily

/**
 * Shared 7-Style Architectural Onyx Subtitle Renderer used both live inside
 * VideoPlayerScreen (for embedded ExoPlayer onCues and external .srt/.ass/.vtt tracks)
 * and inside the 2-column visual card grid in Settings -> Subtitles.
 *
 * In live playback (`isMiniPreview == false`), ALL 4 in-player customization controls
 * (Text Color, Border Style, Background Opacity 0%-100%, and Bold Typography) reactively
 * drive rendering across every single one of the 7 subtitle presets.
 */
@Composable
fun OnyxStyledSubtitleCue(
    text: String,
    customization: SubtitleCustomization,
    modifier: Modifier = Modifier,
    fontSizeOverrideSp: Float? = null,
    isMiniPreview: Boolean = false,
    isLightPreview: Boolean = false
) {
    val lightMini = isMiniPreview && isLightPreview
    val effectiveSizeSp = (fontSizeOverrideSp ?: customization.fontSizeSp).coerceIn(9.5f, 44f)
    val textColor = if (lightMini) Color(0xFF14171F) else Color(customization.textColorHex)
    val bgOpacity = customization.backgroundOpacity.coerceIn(0f, 1.0f)
    val borderStyle = customization.borderStyle
    val isGlassPillBorder = !isMiniPreview && borderStyle == SubtitleBorderStyle.GLASS_PILL
    val context = LocalContext.current
    val resolvedFontFamily = remember(
        customization.fontPreset,
        customization.customFontFileName
    ) {
        when (customization.fontPreset) {
            AppFontPreset.CUSTOM ->
                OnyxCustomFontManager.loadCachedCustomFont(
                    context = context,
                    fileName = customization.customFontFileName
                ) ?: RawRobotoFontFamily
            else -> resolveBuiltInFontFamily(customization.fontPreset)
        }
    }
    val subtitlePlatformStyle = if (customization.fontPreset == AppFontPreset.ONYX_DUNE) {
        PlatformTextStyle(includeFontPadding = true)
    } else {
        null
    }
    val resolvedFontWeight = if (isMiniPreview) {
        when (customization.style) {
            OnyxSubtitleStyle.CHAMFERED_PLATE, OnyxSubtitleStyle.PURE_FLOATING -> FontWeight.SemiBold
            else -> FontWeight.Medium
        }
    } else {
        if (customization.isBold) FontWeight.Bold else FontWeight.Normal
    }

    val maxPreviewLines = if (isMiniPreview) 1 else Int.MAX_VALUE
    val previewOverflow = if (isMiniPreview) TextOverflow.Ellipsis else TextOverflow.Clip

    when (customization.style) {
        OnyxSubtitleStyle.ONYX_PILL -> {
            // 1. Onyx Pill (Default): Rounded translucent smoked pill (or crisp white/soft-slate pill in Light Preview)
            val cornerRadius = if (isMiniPreview) 11.dp else if (isGlassPillBorder) 14.dp else 16.dp
            val shape = RoundedCornerShape(cornerRadius)
            val fillAlpha = when {
                isMiniPreview -> 0.72f
                isGlassPillBorder -> bgOpacity.coerceAtLeast(0.35f)
                else -> bgOpacity
            }
            val fillColor = when {
                lightMini -> Color(0xF2FFFFFF)
                isGlassPillBorder -> Color(0xFF0E1016).copy(alpha = fillAlpha)
                else -> Color(0xFF14161A).copy(alpha = fillAlpha)
            }
            val hPad = if (isMiniPreview) 10.dp else 16.dp
            val vPad = if (isMiniPreview) 4.dp else 6.dp

            val showPillBackdrop = lightMini || isGlassPillBorder || fillAlpha > 0.01f

            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .then(
                        if (showPillBackdrop) {
                            Modifier
                                .clip(shape)
                                .background(fillColor)
                                .then(
                                    when {
                                        lightMini -> Modifier.border(0.9.dp, Color(0x22111318), shape)
                                        isGlassPillBorder -> Modifier.border(1.dp, Color(0x55FFFFFF), shape)
                                        else -> Modifier
                                    }
                                )
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = hPad, vertical = vPad)
                    .testTag("live_subtitle_overlay_box")
            ) {
                StyledSubtitleTextContent(
                    text = text,
                    baseTextStyle = TextStyle(
                        fontFamily = resolvedFontFamily,
                        platformStyle = subtitlePlatformStyle,
                        fontWeight = resolvedFontWeight,
                        fontSize = effectiveSizeSp.sp,
                        textAlign = TextAlign.Center
                    ),
                    textColor = textColor,
                    borderStyle = borderStyle,
                    isMiniPreview = isMiniPreview,
                    isLightPreview = lightMini,
                    maxLines = maxPreviewLines,
                    overflow = previewOverflow
                )
            }
        }

        OnyxSubtitleStyle.OBSIDIAN_GLASS -> {
            // 2. Obsidian Glass: Smoked glass capsule with 1dp specular border (or frosted white capsule with crisp dark-grey border in Light Preview)
            val fillAlpha = when {
                isMiniPreview -> 0.80f
                isGlassPillBorder -> bgOpacity.coerceAtLeast(0.35f)
                else -> bgOpacity
            }
            val shape = RoundedCornerShape(if (isMiniPreview) 10.dp else 14.dp)
            val hPad = if (isMiniPreview) 10.dp else 16.dp
            val vPad = if (isMiniPreview) 4.dp else 7.dp
            val showGlassBorder = isMiniPreview || isGlassPillBorder || borderStyle != SubtitleBorderStyle.NONE

            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .clip(shape)
                    .background(
                        if (lightMini) {
                            Brush.verticalGradient(
                                0.00f to Color(0xE0FFFFFF),
                                0.50f to Color(0xCCEEF2F8),
                                1.00f to Color(0xD9FFFFFF)
                            )
                        } else {
                            Brush.verticalGradient(
                                0.00f to Color(0xFF1A1E28).copy(alpha = fillAlpha),
                                0.38f to Color(0xFF0C0E14).copy(alpha = fillAlpha),
                                1.00f to Color(0xFF0A0C11).copy(alpha = fillAlpha)
                            )
                        }
                    )
                    .then(
                        when {
                            lightMini -> Modifier.border(1.dp, Color(0x5214171F), shape)
                            isGlassPillBorder -> Modifier.border(1.dp, Color(0x55FFFFFF), shape)
                            showGlassBorder -> Modifier.border(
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
                            else -> Modifier
                        }
                    )
                    .padding(horizontal = hPad, vertical = vPad)
                    .testTag("live_subtitle_overlay_box")
            ) {
                StyledSubtitleTextContent(
                    text = text,
                    baseTextStyle = TextStyle(
                        fontFamily = resolvedFontFamily,
                        platformStyle = subtitlePlatformStyle,
                        fontWeight = resolvedFontWeight,
                        fontSize = effectiveSizeSp.sp,
                        textAlign = TextAlign.Center
                    ),
                    textColor = textColor,
                    borderStyle = borderStyle,
                    isMiniPreview = isMiniPreview,
                    isLightPreview = lightMini,
                    maxLines = maxPreviewLines,
                    overflow = previewOverflow
                )
            }
        }

        OnyxSubtitleStyle.MINIMALIST_BAR -> {
            // 3. Minimalist Bar: Lower-third strip with sharp vertical left accent bar (dark obsidian bar in Light Preview)
            val fillAlpha = when {
                isMiniPreview -> 0.85f
                isGlassPillBorder -> bgOpacity.coerceAtLeast(0.35f)
                else -> bgOpacity
            }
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
                    .background(if (lightMini) Color(0xB8FFFFFF) else Color(0xFF0A0C10).copy(alpha = fillAlpha))
                    .then(
                        if (isGlassPillBorder) {
                            Modifier.border(1.dp, Color(0x55FFFFFF), stripShape)
                        } else {
                            Modifier
                        }
                    )
                    .testTag("live_subtitle_overlay_box")
            ) {
                Box(
                    modifier = Modifier
                        .width(barWidth)
                        .fillMaxHeight()
                        .background(
                            when {
                                lightMini -> Color(0xFF14171F)
                                isMiniPreview -> Color.White
                                else -> textColor
                            }
                        )
                )
                Spacer(modifier = Modifier.width(startGap))
                StyledSubtitleTextContent(
                    text = text,
                    baseTextStyle = TextStyle(
                        fontFamily = resolvedFontFamily,
                        platformStyle = subtitlePlatformStyle,
                        fontWeight = resolvedFontWeight,
                        fontSize = effectiveSizeSp.sp,
                        textAlign = TextAlign.Start
                    ),
                    textColor = textColor,
                    borderStyle = borderStyle,
                    isMiniPreview = isMiniPreview,
                    isLightPreview = lightMini,
                    maxLines = maxPreviewLines,
                    overflow = previewOverflow,
                    modifier = Modifier.padding(end = endPad, top = vPad, bottom = vPad)
                )
            }
        }

        OnyxSubtitleStyle.CINEMA_BRACKETS -> {
            // 4. Cinema Brackets: Subtle backdrop with crisp L-shaped corner brackets (dark obsidian in Light Preview)
            val fillAlpha = when {
                isMiniPreview -> 0.60f
                isGlassPillBorder -> bgOpacity.coerceAtLeast(0.35f)
                else -> bgOpacity
            }
            val armDp = if (isMiniPreview) 5.5.dp else 9.dp
            val strokeDp = if (isMiniPreview) 1.2.dp else 1.5.dp
            val hPad = if (isMiniPreview) 9.dp else 16.dp
            val vPad = if (isMiniPreview) 4.5.dp else 7.dp
            val glassShape = RoundedCornerShape(14.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .then(
                        when {
                            lightMini -> Modifier.background(Color(0x80FFFFFF))
                            isGlassPillBorder -> Modifier
                                .clip(glassShape)
                                .background(Color(0xFF0E1016).copy(alpha = fillAlpha))
                                .border(1.dp, Color(0x55FFFFFF), glassShape)
                            else -> Modifier.background(Color(0xFF07090D).copy(alpha = fillAlpha))
                        }
                    )
                    .drawBehind {
                        if (!isGlassPillBorder) {
                            val arm = armDp.toPx()
                            val sw = strokeDp.toPx()
                            val inset = sw / 2f
                            val bracketColor = if (lightMini) Color(0xFF14171F) else Color(0xFFE6ECF5)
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
                    }
                    .padding(horizontal = hPad, vertical = vPad)
                    .testTag("live_subtitle_overlay_box")
            ) {
                StyledSubtitleTextContent(
                    text = text,
                    baseTextStyle = TextStyle(
                        fontFamily = resolvedFontFamily,
                        platformStyle = subtitlePlatformStyle,
                        fontWeight = resolvedFontWeight,
                        fontSize = effectiveSizeSp.sp,
                        textAlign = TextAlign.Center
                    ),
                    textColor = textColor,
                    borderStyle = borderStyle,
                    isMiniPreview = isMiniPreview,
                    isLightPreview = lightMini,
                    maxLines = maxPreviewLines,
                    overflow = previewOverflow
                )
            }
        }

        OnyxSubtitleStyle.SOFT_CINEMA_RIBBON -> {
            // 5. Soft Cinema Ribbon: Horizontally feathered band + delicate top/bottom hairlines (dark hairlines in Light Preview)
            val fillAlpha = when {
                isMiniPreview -> 0.80f
                isGlassPillBorder -> bgOpacity.coerceAtLeast(0.35f)
                else -> bgOpacity
            }
            val hPad = if (isMiniPreview) 14.dp else 28.dp
            val vPad = if (isMiniPreview) 4.5.dp else 7.dp
            val glassShape = RoundedCornerShape(14.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .then(
                        if (isGlassPillBorder) {
                            Modifier
                                .clip(glassShape)
                                .background(Color(0xFF0E1016).copy(alpha = fillAlpha))
                                .border(1.dp, Color(0x55FFFFFF), glassShape)
                        } else {
                            Modifier
                                .background(
                                    if (lightMini) {
                                        Brush.horizontalGradient(
                                            0.00f to Color.Transparent,
                                            0.14f to Color(0xB8FFFFFF),
                                            0.86f to Color(0xB8FFFFFF),
                                            1.00f to Color.Transparent
                                        )
                                    } else {
                                        Brush.horizontalGradient(
                                            0.00f to Color.Transparent,
                                            0.14f to Color(0xFF06070A).copy(alpha = fillAlpha),
                                            0.86f to Color(0xFF06070A).copy(alpha = fillAlpha),
                                            1.00f to Color.Transparent
                                        )
                                    }
                                )
                                .drawBehind {
                                    if (isMiniPreview || fillAlpha > 0.01f) {
                                        val ruleWidth = 0.8.dp.toPx()
                                        val ruleBrush = if (lightMini) {
                                            Brush.horizontalGradient(
                                                0.00f to Color.Transparent,
                                                0.18f to Color(0x5514171F),
                                                0.50f to Color(0x9914171F),
                                                0.82f to Color(0x5514171F),
                                                1.00f to Color.Transparent
                                            )
                                        } else {
                                            Brush.horizontalGradient(
                                                0.00f to Color.Transparent,
                                                0.18f to Color(0x52E2E8F0),
                                                0.50f to Color(0x88FFFFFF),
                                                0.82f to Color(0x52E2E8F0),
                                                1.00f to Color.Transparent
                                            )
                                        }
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
                                }
                        }
                    )
                    .padding(horizontal = hPad, vertical = vPad)
                    .testTag("live_subtitle_overlay_box")
            ) {
                StyledSubtitleTextContent(
                    text = text,
                    baseTextStyle = TextStyle(
                        fontFamily = resolvedFontFamily,
                        platformStyle = subtitlePlatformStyle,
                        fontWeight = resolvedFontWeight,
                        fontSize = effectiveSizeSp.sp,
                        textAlign = TextAlign.Center
                    ),
                    textColor = textColor,
                    borderStyle = borderStyle,
                    isMiniPreview = isMiniPreview,
                    isLightPreview = lightMini,
                    maxLines = maxPreviewLines,
                    overflow = previewOverflow
                )
            }
        }

        OnyxSubtitleStyle.CHAMFERED_PLATE -> {
            // 6. Chamfered Plate: Angled chamfered plate (crisp dark-outlined light badge in Light Preview)
            val fillAlpha = when {
                isMiniPreview -> 0.91f
                isGlassPillBorder -> bgOpacity.coerceAtLeast(0.35f)
                else -> bgOpacity
            }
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
            val showPerimeterStroke = isMiniPreview || isGlassPillBorder || borderStyle != SubtitleBorderStyle.NONE
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .clip(chamferShape)
                    .background(if (lightMini) Color(0xECFFFFFF) else Color(0xFF080A0E).copy(alpha = fillAlpha))
                    .drawWithContent {
                        drawContent()
                        if (showPerimeterStroke) {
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
                                color = when {
                                    lightMini -> Color(0x9914171F)
                                    isGlassPillBorder -> Color(0x55FFFFFF)
                                    else -> Color(0x52D0D6E2)
                                },
                                style = Stroke(width = sw, join = StrokeJoin.Miter)
                            )
                        }
                    }
                    .padding(horizontal = hPad, vertical = vPad)
                    .testTag("live_subtitle_overlay_box")
            ) {
                StyledSubtitleTextContent(
                    text = text,
                    baseTextStyle = TextStyle(
                        fontFamily = resolvedFontFamily,
                        platformStyle = subtitlePlatformStyle,
                        fontWeight = resolvedFontWeight,
                        letterSpacing = 0.25.sp,
                        fontSize = effectiveSizeSp.sp,
                        textAlign = TextAlign.Center
                    ),
                    textColor = textColor,
                    borderStyle = borderStyle,
                    isMiniPreview = isMiniPreview,
                    isLightPreview = lightMini,
                    maxLines = maxPreviewLines,
                    overflow = previewOverflow
                )
            }
        }

        OnyxSubtitleStyle.PURE_FLOATING -> {
            // 7. Pure Floating: Borderless theatrical subtitles (clean borderless dark text in Light Preview)
            val showBackdrop = !isMiniPreview && (bgOpacity > 0.01f || isGlassPillBorder)
            val backdropAlpha = if (isGlassPillBorder) bgOpacity.coerceAtLeast(0.35f) else bgOpacity
            val pillShape = RoundedCornerShape(14.dp)
            val hPad = when {
                isMiniPreview -> 4.dp
                showBackdrop -> 16.dp
                else -> 10.dp
            }
            val vPad = when {
                isMiniPreview -> 2.dp
                showBackdrop -> 6.dp
                else -> 4.dp
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .then(
                        if (showBackdrop) {
                            Modifier
                                .clip(pillShape)
                                .background(Color(0xFF0E1016).copy(alpha = backdropAlpha))
                                .then(
                                    if (isGlassPillBorder) {
                                        Modifier.border(1.dp, Color(0x55FFFFFF), pillShape)
                                    } else {
                                        Modifier
                                    }
                                )
                        } else {
                            Modifier.background(Color.Transparent)
                        }
                    )
                    .padding(horizontal = hPad, vertical = vPad)
                    .testTag("live_subtitle_overlay_box")
            ) {
                StyledSubtitleTextContent(
                    text = text,
                    baseTextStyle = TextStyle(
                        fontFamily = resolvedFontFamily,
                        platformStyle = subtitlePlatformStyle,
                        fontWeight = resolvedFontWeight,
                        fontSize = effectiveSizeSp.sp,
                        textAlign = TextAlign.Center
                    ),
                    textColor = textColor,
                    borderStyle = borderStyle,
                    isMiniPreview = isMiniPreview,
                    isLightPreview = lightMini,
                    defaultFloatingOutline = !lightMini,
                    maxLines = maxPreviewLines,
                    overflow = previewOverflow
                )
            }
        }
    }
}

private val SUBTITLE_TAG_REGEX = Regex("<(/?)([a-zA-Z0-9]+)(?:\\s[^>]*)?>")

/**
 * Parses safe inline subtitle emphasis tags (<i>, <b>, <u>) into an [AnnotatedString]
 * while ignoring all other tags (color/font/size) so Onyx's custom styling always wins.
 */
fun parseSubtitleMarkupToAnnotatedString(markup: String): AnnotatedString {
    if (!markup.contains('<')) return AnnotatedString(markup)
    return buildAnnotatedString {
        var cursor = 0
        val italicStack = ArrayDeque<Int>()
        val boldStack = ArrayDeque<Int>()
        val underlineStack = ArrayDeque<Int>()
        for (match in SUBTITLE_TAG_REGEX.findAll(markup)) {
            if (match.range.first > cursor) {
                append(markup.substring(cursor, match.range.first))
            }
            val isClose = match.groupValues[1] == "/"
            when (match.groupValues[2].lowercase(java.util.Locale.ROOT)) {
                "i" -> {
                    if (!isClose) {
                        italicStack.addLast(length)
                    } else {
                        val start = italicStack.removeLastOrNull()
                        if (start != null && length > start) {
                            addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, length)
                        }
                    }
                }
                "b" -> {
                    if (!isClose) {
                        boldStack.addLast(length)
                    } else {
                        val start = boldStack.removeLastOrNull()
                        if (start != null && length > start) {
                            addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, length)
                        }
                    }
                }
                "u" -> {
                    if (!isClose) {
                        underlineStack.addLast(length)
                    } else {
                        val start = underlineStack.removeLastOrNull()
                        if (start != null && length > start) {
                            addStyle(SpanStyle(textDecoration = TextDecoration.Underline), start, length)
                        }
                    }
                }
            }
            cursor = match.range.last + 1
        }
        if (cursor < markup.length) {
            append(markup.substring(cursor))
        }
        // Gracefully close any unclosed emphasis tags
        while (italicStack.isNotEmpty()) {
            val start = italicStack.removeLast()
            if (length > start) addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, length)
        }
        while (boldStack.isNotEmpty()) {
            val start = boldStack.removeLast()
            if (length > start) addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, length)
        }
        while (underlineStack.isNotEmpty()) {
            val start = underlineStack.removeLast()
            if (length > start) addStyle(SpanStyle(textDecoration = TextDecoration.Underline), start, length)
        }
    }
}

@Composable
private fun StyledSubtitleTextContent(
    text: String,
    baseTextStyle: TextStyle,
    textColor: Color,
    borderStyle: SubtitleBorderStyle,
    isMiniPreview: Boolean,
    isLightPreview: Boolean = false,
    defaultFloatingOutline: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val annotatedText = remember(text) { parseSubtitleMarkupToAnnotatedString(text) }
    val fontSizeSp = baseTextStyle.fontSize.value.coerceAtLeast(9.5f)
    val fontSizePx = with(density) { baseTextStyle.fontSize.toPx() }
    val normalizedStyle = baseTextStyle.copy(
        lineHeight = (fontSizeSp * 1.25f).sp
    )

    val showCrispOutline = when {
        isLightPreview -> false
        isMiniPreview -> defaultFloatingOutline
        else -> borderStyle == SubtitleBorderStyle.CRISP_OUTLINE
    }
    val showDropShadow = when {
        isLightPreview -> false
        isMiniPreview -> false
        else -> borderStyle == SubtitleBorderStyle.DROP_SHADOW
    }

    when {
        showCrispOutline -> {
            // Cinema-grade dual-layer Crisp Outline: refined scaled dark stroke + diffused shadow
            // underneath a crisp foreground fill so text stays effortless to read on pure white,
            // pure black, and grey/textured frames without looking thick or cartoonish.
            val strokeWidthPx = if (isMiniPreview) {
                (fontSizePx * 0.11f).coerceIn(2.0f, 3.2f)
            } else {
                (fontSizePx * 0.11f).coerceIn(3f, 6.5f)
            }
            val edgeShadow = if (isMiniPreview) {
                Shadow(
                    color = Color.Black.copy(alpha = 0.65f),
                    offset = Offset(0f, 1.5f),
                    blurRadius = 4f
                )
            } else {
                Shadow(
                    color = Color.Black.copy(alpha = 0.65f),
                    offset = Offset(0f, 2f),
                    blurRadius = 8f
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
            ) {
                // 1) Bottom Edge Layer (scaled stroke + subtle diffused shadow)
                Text(
                    text = annotatedText,
                    maxLines = maxLines,
                    overflow = overflow,
                    style = normalizedStyle.copy(
                        color = Color.Black.copy(alpha = 0.88f),
                        drawStyle = Stroke(
                            width = strokeWidthPx,
                            join = StrokeJoin.Round,
                            miter = 2f
                        ),
                        shadow = edgeShadow
                    )
                )
                // 2) Top Fill Layer (crisp foreground text, zero extra shadow)
                Text(
                    text = annotatedText,
                    maxLines = maxLines,
                    overflow = overflow,
                    style = normalizedStyle.copy(
                        color = textColor,
                        drawStyle = Fill,
                        shadow = null
                    )
                )
            }
        }

        showDropShadow -> {
            // Refined Soft Cinema Drop Shadow: whisper-thin dark halo underneath a crisp foreground
            // fill with a tight, high-contrast soft drop shadow so text stays readable over bright
            // highlights without turning into a hard outline.
            val haloStrokePx = (fontSizePx * 0.055f).coerceIn(1.5f, 3.0f)
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
            ) {
                Text(
                    text = annotatedText,
                    maxLines = maxLines,
                    overflow = overflow,
                    style = normalizedStyle.copy(
                        color = Color.Black.copy(alpha = 0.35f),
                        drawStyle = Stroke(
                            width = haloStrokePx,
                            join = StrokeJoin.Round,
                            miter = 2f
                        ),
                        shadow = null
                    )
                )
                Text(
                    text = annotatedText,
                    maxLines = maxLines,
                    overflow = overflow,
                    style = normalizedStyle.copy(
                        color = textColor,
                        drawStyle = Fill,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.90f),
                            offset = Offset(0f, 2f),
                            blurRadius = 6f
                        )
                    )
                )
            }
        }

        else -> {
            // Glass Pill Box (clean container padding/corners handled above) or explicit None (bare text)
            Text(
                text = annotatedText,
                maxLines = maxLines,
                overflow = overflow,
                style = normalizedStyle.copy(
                    color = textColor,
                    drawStyle = Fill,
                    shadow = null
                ),
                modifier = modifier
            )
        }
    }
}
