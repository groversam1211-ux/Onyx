package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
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
 * - When [LocalOnyxThemeState.current.isMaterialExpressive] is true: uses true M3 Expressive
 *   52x32dp proportions, growing 16dp -> 24dp thumb (28dp on press), checkmark inside thumb,
 *   and snappy spatial spring physics.
 * - All other 8 App Themes remain 100% pixel- and motion-identical.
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
    val interactionSource = remember { MutableInteractionSource() }

    if (onyxTheme.isMaterialExpressive) {
        val isPressed by interactionSource.collectIsPressedAsState()
        val springSpec = remember { spring<androidx.compose.ui.unit.Dp>(dampingRatio = 0.68f, stiffness = 520f) }
        val trackColor by animateColorAsState(
            targetValue = if (checked) onyxTheme.m3Primary else onyxTheme.m3SurfaceContainerHighest,
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
            label = "m3e_switch_track_color"
        )
        val borderColor by animateColorAsState(
            targetValue = if (checked) onyxTheme.m3Primary else onyxTheme.m3OutlineVariant,
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
            label = "m3e_switch_border_color"
        )
        val thumbSize by animateDpAsState(
            targetValue = when {
                isPressed -> 28.dp
                checked -> 24.dp
                else -> 16.dp
            },
            animationSpec = springSpec,
            label = "m3e_switch_thumb_size"
        )
        val thumbOffset by animateDpAsState(
            targetValue = if (checked) {
                (52.dp - 4.dp - thumbSize).coerceAtLeast(4.dp)
            } else {
                if (isPressed) 2.dp else 8.dp
            },
            animationSpec = springSpec,
            label = "m3e_switch_thumb_offset"
        )
        val thumbColor by animateColorAsState(
            targetValue = if (checked) onyxTheme.m3OnPrimary else onyxTheme.m3OnSurfaceVariant,
            animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
            label = "m3e_switch_thumb_color"
        )

        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = modifier
                .size(width = 52.dp, height = 32.dp)
                .alpha(if (enabled) 1f else 0.45f)
                .clip(RoundedCornerShape(16.dp))
                .background(trackColor)
                .border(
                    width = if (checked) 0.dp else 2.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(16.dp)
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
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(thumbSize)
                    .clip(CircleShape)
                    .background(thumbColor)
            ) {
                if (checked) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = onyxTheme.m3Primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        return
    }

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
