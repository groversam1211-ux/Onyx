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
import com.example.ui.theme.LocalOnyxThemeState

/**
 * Unified High-Contrast OnyxSwitch Toggle:
 * - Track size: width = 46.dp, height = 26.dp, RoundedCornerShape(13.dp)
 * - Track color:
 *   - checked == true -> Pure White (#FFFFFF) (or active Curated Accent Color if not Obsidian White)
 *   - checked == false -> Deep Smoked Charcoal (#1C1D23) with a 1.dp border in #3A3C46
 * - Thumb circle:
 *   - 20.dp circle inside the track, horizontal offset animated via animateDpAsState between 3.dp (OFF) and 23.dp (ON) (tween(180, FastOutSlowInEasing))
 * - Thumb color:
 *   - checked == true -> Deep Obsidian Black (#0D0E12)
 *   - checked == false -> Muted Metallic Silver (#8E929E)
 */
@Composable
fun OnyxSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val onyxTheme = LocalOnyxThemeState.current
    val activeTrackTarget = if (onyxTheme.accentColor == Color(0xFFFFFFFF)) {
        Color(0xFFFFFFFF)
    } else {
        onyxTheme.accentColor
    }

    val trackColor by animateColorAsState(
        targetValue = if (checked) activeTrackTarget else Color(0xFF1C1D23),
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "onyx_switch_track_color"
    )

    val borderColor by animateColorAsState(
        targetValue = if (checked) activeTrackTarget else Color(0xFF3A3C46),
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "onyx_switch_border_color"
    )

    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 23.dp else 3.dp,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "onyx_switch_thumb_offset"
    )

    val thumbColor by animateColorAsState(
        targetValue = if (checked) Color(0xFF0D0E12) else Color(0xFF8E929E),
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "onyx_switch_thumb_color"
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
                enabled = enabled,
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
        )
    }
}
