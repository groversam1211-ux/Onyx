package com.example.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.model.DecoderMode
import com.example.model.QuickActionItem
import com.example.model.formatDuration
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneAmber
import com.example.ui.theme.NocturneBorder
import com.example.ui.theme.NocturneBorderHighlight
import com.example.ui.theme.NocturneCard
import com.example.ui.theme.NocturneCardElevated
import com.example.ui.theme.NocturneCyan
import com.example.ui.theme.NocturneGlassStrong
import com.example.ui.theme.NocturneViolet
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.onyxPlayerGlassSurface
import java.util.Locale
import kotlin.math.roundToInt

enum class ActivePlayerModal {
    NONE,
    PLAYBACK_SPEED,
    SLEEP_TIMER,
    CUSTOMISE_RIBBON
}

val PLAYBACK_SPEED_PRESETS = listOf(
    0.1f, 0.2f, 0.3f, 0.5f,
    0.75f, 1.0f, 1.25f, 1.5f,
    2.0f, 3.0f, 4.0f, 5.0f
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaybackSpeedDialog(
    currentSpeed: Float,
    onSpeedChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    // Section 5: 12 preset speeds arranged in a clean 4-column x 3-row grid
    val speedRows = PLAYBACK_SPEED_PRESETS.chunked(4)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .onyxPlayerGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    fallbackFill = NocturneGlassStrong,
                    fallbackBorderWidth = 1.dp,
                    fallbackBorderColor = NocturneBorderHighlight,
                    theme = onyxTheme
                )
                .padding(22.dp)
                .testTag("playback_speed_dialog")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Speed, contentDescription = null, tint = NocturneCyan)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Playback Speed",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TextPrimary
                    )
                }
                Text(
                    text = formatSpeedLabel(currentSpeed),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = NocturneCyan
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Slider(
                value = currentSpeed.coerceIn(0.10f, 5.00f),
                onValueChange = { raw ->
                    val stepped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.10f, 5.00f)
                    onSpeedChange(stepped)
                },
                valueRange = 0.10f..5.00f,
                colors = SliderDefaults.colors(
                    thumbColor = NocturneCyan,
                    activeTrackColor = NocturneViolet,
                    inactiveTrackColor = Color.White.copy(alpha = 0.15f)
                ),
                modifier = Modifier.testTag("playback_speed_slider")
            )

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                speedRows.forEach { rowPresets ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowPresets.forEach { preset ->
                            val active = kotlin.math.abs(currentSpeed - preset) < 0.025f
                            val labelText = formatSpeedLabel(preset)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(CircleShape)
                                    .background(if (active) NocturneViolet else NocturneCard)
                                    .border(1.dp, if (active) NocturneCyan else NocturneBorder, CircleShape)
                                    .clickable { onSpeedChange(preset) }
                                    .testTag("speed_preset_${labelText}")
                            ) {
                                Text(
                                    text = labelText,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

fun formatSpeedLabel(speed: Float): String {
    val rounded2 = (speed * 100f).roundToInt()
    return if (rounded2 % 10 == 0) {
        String.format(Locale.US, "%.1fx", speed)
    } else {
        String.format(Locale.US, "%.2fx", speed)
    }
}

private var lastChosenSleepPresetMinutes: Int? = null
private var lastCustomSleepMinutes: Int = 20

@Composable
fun SleepTimerDialog(
    remainingSec: Long?,
    sleepAtEnd: Boolean,
    onSelectMinutes: (Int?, Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val standardPresets = remember { setOf(15, 30, 45, 60, 90, 120) }
    val rowOneMinutes = remember { listOf(15, 30, 45) }
    val rowTwoMinutes = remember { listOf(60, 90, 120) }
    val hasTimedTimer = remainingSec != null && remainingSec > 0L && !sleepAtEnd
    val isOffSelected = !hasTimedTimer && !sleepAtEnd

    val activePresetMinutes = remember(remainingSec, sleepAtEnd) {
        if (!hasTimedTimer) {
            null
        } else {
            val sec = remainingSec!!
            val chosen = lastChosenSleepPresetMinutes
            if (chosen != null && chosen in standardPresets && sec <= chosen * 60L) {
                chosen
            } else {
                val ceilMinutes = ((sec + 59L) / 60L).toInt()
                if (ceilMinutes in standardPresets) ceilMinutes else null
            }
        }
    }
    val isCustomTimerActive = hasTimedTimer && activePresetMinutes == null

    var showCustomStepper by remember { mutableStateOf(false) }
    var customMinutes by remember {
        val initial = if (isCustomTimerActive && remainingSec != null) {
            ((remainingSec + 59L) / 60L).toInt().coerceIn(5, 360)
        } else {
            lastCustomSleepMinutes.coerceIn(5, 360)
        }
        mutableIntStateOf(initial)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 320.dp, max = 370.dp)
                .wrapContentHeight()
                .clip(RoundedCornerShape(24.dp))
                .background(Color.Black.copy(alpha = 0.88f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(20.dp)
                .testTag("sleep_timer_dialog")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Sleep Timer",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (hasTimedTimer && remainingSec != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .border(0.8.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("sleep_timer_countdown_badge")
                        ) {
                            Text(
                                text = formatDuration(remainingSec * 1000L),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("sleep_timer_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Sleep Timer",
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Row 1: Off, 15m, 30m, 45m
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OnyxSleepTimerPill(
                    label = "Off",
                    selected = isOffSelected,
                    fontFamily = SpaceGroteskFontFamily,
                    onClick = {
                        lastChosenSleepPresetMinutes = null
                        onSelectMinutes(null, false)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sleep_timer_off_chip")
                )

                rowOneMinutes.forEach { mins ->
                    OnyxSleepTimerPill(
                        label = "${mins}m",
                        selected = activePresetMinutes == mins,
                        fontFamily = JetBrainsMonoFontFamily,
                        onClick = {
                            lastChosenSleepPresetMinutes = mins
                            onSelectMinutes(mins, false)
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sleep_timer_${mins}m_chip")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Row 2: 60m, 90m, 120m, Custom
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                rowTwoMinutes.forEach { mins ->
                    OnyxSleepTimerPill(
                        label = "${mins}m",
                        selected = activePresetMinutes == mins,
                        fontFamily = JetBrainsMonoFontFamily,
                        onClick = {
                            lastChosenSleepPresetMinutes = mins
                            onSelectMinutes(mins, false)
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sleep_timer_${mins}m_chip")
                    )
                }

                OnyxSleepTimerPill(
                    label = "Custom",
                    selected = showCustomStepper || isCustomTimerActive,
                    fontFamily = SpaceGroteskFontFamily,
                    onClick = { showCustomStepper = !showCustomStepper },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sleep_timer_custom_chip")
                )
            }

            // Inline Custom duration stepper (min 5m, max 360m)
            AnimatedVisibility(
                visible = showCustomStepper,
                enter = fadeIn(tween(150)) + expandVertically(tween(180)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(150))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("sleep_timer_custom_stepper")
                ) {
                    val canDecrement = customMinutes > 5
                    val canIncrement = customMinutes < 360

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (canDecrement) 0.10f else 0.04f))
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = if (canDecrement) 0.22f else 0.10f),
                                shape = CircleShape
                            )
                            .clickable(enabled = canDecrement) {
                                customMinutes = (customMinutes - 5).coerceAtLeast(5)
                            }
                            .padding(horizontal = 12.dp)
                            .testTag("sleep_timer_custom_minus_button")
                    ) {
                        Text(
                            text = "-5m",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = if (canDecrement) 1f else 0.35f),
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Text(
                        text = "${customMinutes}m",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sleep_timer_custom_readout")
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (canIncrement) 0.10f else 0.04f))
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = if (canIncrement) 0.22f else 0.10f),
                                shape = CircleShape
                            )
                            .clickable(enabled = canIncrement) {
                                customMinutes = (customMinutes + 5).coerceAtMost(360)
                            }
                            .padding(horizontal = 12.dp)
                            .testTag("sleep_timer_custom_plus_button")
                    ) {
                        Text(
                            text = "+5m",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = if (canIncrement) 1f else 0.35f),
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(36.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable {
                                val target = customMinutes.coerceIn(5, 360)
                                lastChosenSleepPresetMinutes = null
                                lastCustomSleepMinutes = target
                                onSelectMinutes(target, false)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp)
                            .testTag("sleep_timer_custom_set_button")
                    ) {
                        Text(
                            text = "Set",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.Black,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Row 3: Full-width End of Video pill
            OnyxSleepTimerPill(
                label = "End of Video",
                selected = sleepAtEnd,
                fontFamily = SpaceGroteskFontFamily,
                onClick = {
                    lastChosenSleepPresetMinutes = null
                    onSelectMinutes(null, true)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sleep_timer_end_of_video_chip")
            )
        }
    }
}

@Composable
private fun OnyxSleepTimerPill(
    label: String,
    selected: Boolean,
    fontFamily: FontFamily,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(if (selected) Color.White else Color.White.copy(alpha = 0.08f))
            .border(
                width = 1.dp,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.22f),
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp)
    ) {
        Text(
            text = label,
            fontFamily = fontFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 12.sp,
            color = if (selected) Color.Black else Color.White,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun CustomiseRibbonDialog(
    pinnedItems: List<QuickActionItem>,
    onToggleItem: (QuickActionItem) -> Unit,
    onMoveItem: (QuickActionItem, Int) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val filteredPinned = pinnedItems.filter { it != QuickActionItem.DECODER_BADGE }
    val orderedItems = filteredPinned + QuickActionItem.entries.filter {
        it !in filteredPinned && it != QuickActionItem.CUSTOMISE_ITEMS && it != QuickActionItem.DECODER_BADGE
    }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xF0141418))
                .border(0.8.dp, Color(0xFF2E2E36), RoundedCornerShape(24.dp))
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Customize Quick Ribbon",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = TextPrimary
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Check, contentDescription = "Done", tint = Color.White)
                }
            }

            Text(
                text = "Toggle tools on/off and use arrows to reorder your horizontal quick-action ribbon:",
                fontSize = 12.sp,
                color = TextSecondary,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
            )

            Column(
                modifier = Modifier
                    .height(310.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                orderedItems.forEach { item ->
                    val checked = pinnedItems.contains(item)
                    val pinnedIdx = pinnedItems.indexOf(item)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (checked) Color(0xFF202026) else Color(0xFF151519))
                            .border(0.6.dp, if (checked) Color(0xFF34343E) else Color(0xFF222228), RoundedCornerShape(12.dp))
                            .clickable { onToggleItem(item) }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggleItem(item) },
                            colors = CheckboxDefaults.colors(
                                checkedColor = Color.White,
                                checkmarkColor = Color.Black
                            )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = item.label,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = if (checked) TextPrimary else TextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        if (checked) {
                            IconButton(
                                onClick = { onMoveItem(item, -1) },
                                enabled = pinnedIdx > 0,
                                modifier = Modifier
                                    .size(30.dp)
                                    .testTag("ribbon_move_up_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowUp,
                                    contentDescription = "Move Up",
                                    tint = if (pinnedIdx > 0) TextPrimary else Color(0xFF484850),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onMoveItem(item, 1) },
                                enabled = pinnedIdx >= 0 && pinnedIdx < pinnedItems.lastIndex,
                                modifier = Modifier
                                    .size(30.dp)
                                    .testTag("ribbon_move_down_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Move Down",
                                    tint = if (pinnedIdx >= 0 && pinnedIdx < pinnedItems.lastIndex) TextPrimary else Color(0xFF484850),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
