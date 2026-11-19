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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.OnyxSubtitleStyle
import com.example.model.SubtitleColorOption
import com.example.model.SubtitleCustomization
import com.example.ui.theme.InterFontFamily

/**
 * Point 5: Shared 7-Style Onyx Subtitle Renderer used both live inside VideoPlayerScreen
 * (for embedded ExoPlayer onCues and external .srt/.ass/.vtt tracks) and inside Settings -> Subtitles preview.
 */
@Composable
fun OnyxStyledSubtitleCue(
    text: String,
    customization: SubtitleCustomization,
    modifier: Modifier = Modifier,
    fontSizeOverrideSp: Float? = null
) {
    val effectiveSizeSp = (fontSizeOverrideSp ?: customization.fontSizeSp).coerceIn(12f, 44f)
    val customTint = Color(customization.textColorHex)
    val hasCustomColor = customization.textColorHex != SubtitleColorOption.PURE_WHITE.hexColor
    val opacityScale = (customization.backgroundOpacity / 0.65f).coerceIn(0.25f, 1.35f)

    when (customization.style) {
        OnyxSubtitleStyle.ONYX_PILL -> {
            // 1. Onyx Pill (Default): Crisp white sans-serif inside dark translucent smoked rounded pill
            val pillAlpha = (0.72f * opacityScale).coerceIn(0.15f, 0.94f)
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF14161A).copy(alpha = pillAlpha))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("live_subtitle_overlay_box")
            ) {
                Text(
                    text = text,
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = effectiveSizeSp.sp,
                        color = if (hasCustomColor) customTint else Color.White,
                        textAlign = TextAlign.Center
                    )
                )
            }
        }

        OnyxSubtitleStyle.CINEMA_PURE -> {
            // 2. Cinema Pure (Outline): Zero background box; crisp pure-white text with sharp black outline + deep shadow
            val fillColor = if (hasCustomColor) customTint else Color.White
            val baseStyle = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = effectiveSizeSp.sp,
                textAlign = TextAlign.Center
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("live_subtitle_overlay_box")
            ) {
                // Sharp outer black outline stroke layer
                Text(
                    text = text,
                    style = baseStyle.copy(
                        color = Color(0xF0000000),
                        drawStyle = Stroke(
                            width = 5.5f,
                            join = StrokeJoin.Round
                        ),
                        shadow = Shadow(
                            color = Color(0xE6000000),
                            offset = Offset(2f, 2f),
                            blurRadius = 6f
                        )
                    )
                )
                // Crisp pure-white foreground fill layer
                Text(
                    text = text,
                    style = baseStyle.copy(
                        color = fillColor,
                        shadow = Shadow(
                            color = Color(0xCC000000),
                            offset = Offset(1.5f, 1.5f),
                            blurRadius = 4f
                        )
                    )
                )
            }
        }

        OnyxSubtitleStyle.OBSIDIAN_GLASS -> {
            // 3. Obsidian Glass: Smoked translucent glass capsule framed by 1dp platinum hairline border
            val glassAlpha = (0.80f * opacityScale).coerceIn(0.20f, 0.95f)
            val shape = RoundedCornerShape(14.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .clip(shape)
                    .background(Color(0xFF0B0D12).copy(alpha = glassAlpha))
                    .border(1.dp, Color(0x52FFFFFF), shape)
                    .padding(horizontal = 16.dp, vertical = 7.dp)
                    .testTag("live_subtitle_overlay_box")
            ) {
                Text(
                    text = text,
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = effectiveSizeSp.sp,
                        color = if (hasCustomColor) customTint else Color(0xFFF5F7FA),
                        textAlign = TextAlign.Center
                    )
                )
            }
        }

        OnyxSubtitleStyle.CINEMA_GOLD -> {
            // 4. Cinema Gold: Zero background box; warm film-grade champagne gold (#F3CE74) with crisp dark outline & soft shadow
            val goldColor = Color(0xFFF3CE74)
            val baseStyle = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = effectiveSizeSp.sp,
                textAlign = TextAlign.Center
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("live_subtitle_overlay_box")
            ) {
                Text(
                    text = text,
                    style = baseStyle.copy(
                        color = Color(0xEB070604),
                        drawStyle = Stroke(
                            width = 5.2f,
                            join = StrokeJoin.Round
                        ),
                        shadow = Shadow(
                            color = Color(0xE0000000),
                            offset = Offset(2f, 2f),
                            blurRadius = 7f
                        )
                    )
                )
                Text(
                    text = text,
                    style = baseStyle.copy(
                        color = goldColor,
                        shadow = Shadow(
                            color = Color(0xAA000000),
                            offset = Offset(1f, 1.5f),
                            blurRadius = 4f
                        )
                    )
                )
            }
        }

        OnyxSubtitleStyle.EDITORIAL_SERIF -> {
            // 5. Editorial Serif: High-contrast arthouse serif in soft ivory over feathered horizontal vignette pill
            val vignetteCenterAlpha = (0.60f * opacityScale).coerceIn(0.18f, 0.85f)
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .background(
                        Brush.horizontalGradient(
                            0.00f to Color.Transparent,
                            0.18f to Color.Black.copy(alpha = vignetteCenterAlpha),
                            0.82f to Color.Black.copy(alpha = vignetteCenterAlpha),
                            1.00f to Color.Transparent
                        )
                    )
                    .padding(horizontal = 26.dp, vertical = 6.dp)
                    .testTag("live_subtitle_overlay_box")
            ) {
                Text(
                    text = text,
                    style = TextStyle(
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 0.4.sp,
                        fontSize = effectiveSizeSp.sp,
                        color = if (hasCustomColor) customTint else Color(0xFFFAF9F5),
                        shadow = Shadow(
                            color = Color(0xD9000000),
                            offset = Offset(1.5f, 1.5f),
                            blurRadius = 5f
                        ),
                        textAlign = TextAlign.Center
                    )
                )
            }
        }

        OnyxSubtitleStyle.MINIMALIST_BAR -> {
            // 6. Minimalist Bar: Architectural dark lower-third strip with 2.5dp pure-white platinum left accent bar
            val stripAlpha = (0.80f * opacityScale).coerceIn(0.22f, 0.95f)
            val stripShape = RoundedCornerShape(6.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = modifier
                    .height(IntrinsicSize.Min)
                    .clip(stripShape)
                    .background(Color(0xFF090B10).copy(alpha = stripAlpha))
                    .testTag("live_subtitle_overlay_box")
            ) {
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .fillMaxHeight()
                        .background(Color(0xFFF5F7FA))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = text,
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = effectiveSizeSp.sp,
                        color = if (hasCustomColor) customTint else Color.White,
                        textAlign = TextAlign.Start
                    ),
                    modifier = Modifier.padding(end = 14.dp, top = 6.dp, bottom = 6.dp)
                )
            }
        }

        OnyxSubtitleStyle.HIGH_CONTRAST_HUD -> {
            // 7. High-Contrast HUD: Precision matte obsidian plate with silver-grey border & bold high-legibility white text
            val plateAlpha = (0.92f * opacityScale).coerceIn(0.35f, 0.98f)
            val plateShape = RoundedCornerShape(8.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .clip(plateShape)
                    .background(Color(0xFF050608).copy(alpha = plateAlpha))
                    .border(1.dp, Color(0x40C8CED8), plateShape)
                    .padding(horizontal = 15.dp, vertical = 7.dp)
                    .testTag("live_subtitle_overlay_box")
            ) {
                Text(
                    text = text,
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.3.sp,
                        fontSize = effectiveSizeSp.sp,
                        color = if (hasCustomColor) customTint else Color.White,
                        textAlign = TextAlign.Center
                    )
                )
            }
        }
    }
}
