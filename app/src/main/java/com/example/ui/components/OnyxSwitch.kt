package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.model.AccentThemeOption
import com.example.ui.theme.LocalOnyxThemeState

/**
 * Unified High-Contrast OnyxSwitch Toggle (AMOLED, Dark, and Light Mode aware):
 * - Track size: width = 46.dp, height = 26.dp, RoundedCornerShape(13.dp)
 * - Light Mode:
 *   - ON: Track = #14161C (when Obsidian White) or active accent, Thumb = pure crisp #FFFFFF
 *   - OFF: Track = soft cool grey #D0D5DF, Thumb = pure crisp #FFFFFF with subtle hairline
 * - Dark / AMOLED Mode:
 *   - ON: Track = Pure White #FFFFFF (or active Curated Accent), Thumb = #0D0E12
 *   - OFF: Track = #1C1D23 with 1.dp #3A3C46 border, Thumb = #8E929E
 */
@Composable
fun OnyxSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactive: Boolean = true
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isLight = onyxTheme.isLightTheme

    val activeTrackTarget = if (isLight) {
        if (onyxTheme.accentOption == AccentThemeOption.OBSIDIAN_MONOCHROME) {
            Color(0xFF14161C)
        } else {
            onyxTheme.accentColor
        }
    } else {
        if (onyxTheme.accentOption == AccentThemeOption.OBSIDIAN_MONOCHROME) {
            Color(0xFFFFFFFF)
        } else {
            onyxTheme.accentColor
        }
    }

    val offTrackTarget = if (isLight) Color(0xFFD0D5DF) else Color(0xFF1C1D23)
    val offBorderTarget = if (isLight) Color(0xFFBEC5D2) else Color(0xFF3A3C46)
    val thumbTarget = if (isLight) {
        Color.White
    } else {
        if (checked) Color(0xFF0D0E12) else Color(0xFF8E929E)
    }
    val thumbBorderTarget = if (isLight && !checked) Color(0x1F000000) else Color.Transparent

    val trackColor by animateColorAsState(
        targetValue = if (checked) activeTrackTarget else offTrackTarget,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "onyx_switch_track_color"
    )

    val borderColor by animateColorAsState(
        targetValue = if (checked) activeTrackTarget else offBorderTarget,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "onyx_switch_border_color"
    )

    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 23.dp else 3.dp,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "onyx_switch_thumb_offset"
    )

    val thumbColor by animateColorAsState(
        targetValue = thumbTarget,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "onyx_switch_thumb_color"
    )

    val thumbBorderColor by animateColorAsState(
        targetValue = thumbBorderTarget,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "onyx_switch_thumb_border_color"
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .size(width = 46.dp, height = 26.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(13.dp))
            .background(trackColor)
            .border(
                width = 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(13.dp)
            )
            .semantics {
                toggleableState = ToggleableState(checked)
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled && interactive,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) }
            )
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .clip(CircleShape)
                .background(thumbColor)
                .then(
                    if (thumbBorderColor.alpha > 0f) {
                        Modifier.border(0.75.dp, thumbBorderColor, CircleShape)
                    } else {
                        Modifier
                    }
                )
        )
    }
}
