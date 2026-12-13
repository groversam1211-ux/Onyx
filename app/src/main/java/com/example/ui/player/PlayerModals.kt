package com.example.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import com.example.ui.theme.contrastContentColor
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepTimerDialog(
    remainingSec: Long?,
    sleepAtEnd: Boolean,
    onSelectMinutes: (Int?, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val options = listOf(15, 30, 45, 60)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp)
                .onyxPlayerGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    fallbackFill = NocturneGlassStrong,
                    fallbackBorderWidth = 1.dp,
                    fallbackBorderColor = NocturneBorderHighlight,
                    theme = onyxTheme
                )
                .padding(22.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Timer, contentDescription = null, tint = NocturneAmber)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Sleep Timer",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TextPrimary
                    )
                }
                if (remainingSec != null && remainingSec > 0L) {
                    Text(
                        text = formatDuration(remainingSec * 1000L),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = NocturneAmber
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (remainingSec == null && !sleepAtEnd) NocturneViolet else NocturneCard)
                        .border(1.dp, NocturneBorder, CircleShape)
                        .clickable {
                            onSelectMinutes(null, false)
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text("Off", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextPrimary)
                }

                options.forEach { mins ->
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(NocturneCard)
                            .border(1.dp, NocturneBorder, CircleShape)
                            .clickable {
                                onSelectMinutes(mins, false)
                                onDismiss()
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text("${mins}m", fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp, color = TextPrimary)
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (sleepAtEnd) NocturneViolet else NocturneCard)
                        .border(1.dp, NocturneBorder, CircleShape)
                        .clickable {
                            onSelectMinutes(null, true)
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text("End of Video", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextPrimary)
                }
            }
        }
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

// ============================================================================
// UNIFIED IN-PLAYER SIDE DRAWERS (OnyxPlayerSideDrawer)
// ============================================================================

@Composable
fun PlaybackSpeedRightDrawer(
    currentSpeed: Float,
    onSpeedChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val accentColor = onyxTheme.cinemaSafeAccent
    val speedRows = remember { PLAYBACK_SPEED_PRESETS.chunked(4) }
    val isDefaultSpeed = kotlin.math.abs(currentSpeed - 1.0f) < 0.025f

    OnyxPlayerSideDrawer(
        title = "Playback Speed",
        onDismiss = onDismiss,
        headerActions = {
            if (!isDefaultSpeed) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.09f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                        .clickable { onSpeedChange(1.0f) }
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                        .testTag("speed_reset_button")
                ) {
                    Text(
                        text = "1.0x",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = accentColor
                    )
                }
            }
        },
        modifier = Modifier.testTag("playback_speed_dialog")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "CURRENT RATE",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.5.sp,
                letterSpacing = 0.8.sp,
                color = Color.White.copy(alpha = 0.54f)
            )
            Text(
                text = formatSpeedLabel(currentSpeed),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = accentColor
            )
        }

        Slider(
            value = currentSpeed.coerceIn(0.10f, 5.00f),
            onValueChange = { raw ->
                val stepped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.10f, 5.00f)
                onSpeedChange(stepped)
            },
            valueRange = 0.10f..5.00f,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = accentColor,
                inactiveTrackColor = Color.White.copy(alpha = 0.20f)
            ),
            modifier = Modifier.testTag("playback_speed_slider")
        )

        HorizontalDivider(color = Color.White.copy(alpha = 0.10f), thickness = 0.6.dp)

        Text(
            text = "PRESETS",
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp,
            letterSpacing = 0.8.sp,
            color = Color.White.copy(alpha = 0.54f)
        )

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
                                .background(
                                    if (active) accentColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.07f)
                                )
                                .border(
                                    width = if (active) 1.dp else 0.75.dp,
                                    color = if (active) accentColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.14f),
                                    shape = CircleShape
                                )
                                .clickable { onSpeedChange(preset) }
                                .testTag("speed_preset_${labelText}")
                        ) {
                            Text(
                                text = labelText,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                color = if (active) Color.White else Color.White.copy(alpha = 0.84f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepTimerRightDrawer(
    remainingSec: Long?,
    sleepAtEnd: Boolean,
    onSelectMinutes: (Int?, Boolean) -> Unit,
    onExtendFiveMinutes: () -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val accentColor = onyxTheme.cinemaSafeAccent
    val isCountdownActive = remainingSec != null && remainingSec > 0L
    val isOff = !isCountdownActive && !sleepAtEnd
    val presetMinutes = listOf(15, 30, 45, 60)

    OnyxPlayerSideDrawer(
        title = "Sleep Timer",
        onDismiss = onDismiss,
        modifier = Modifier.testTag("sleep_timer_right_drawer")
    ) {
        // Live Countdown / Active Status Section
        if (isCountdownActive) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "REMAINING",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        letterSpacing = 0.8.sp,
                        color = Color.White.copy(alpha = 0.54f)
                    )
                    Text(
                        text = formatDuration((remainingSec ?: 0L) * 1000L),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        color = accentColor,
                        modifier = Modifier.testTag("sleep_timer_countdown_text")
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.18f))
                        .border(0.85.dp, accentColor.copy(alpha = 0.75f), CircleShape)
                        .clickable { onExtendFiveMinutes() }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                        .testTag("sleep_timer_extend_5m_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Extend by 5 minutes",
                        tint = accentColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "5m",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        color = Color.White
                    )
                }
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.10f), thickness = 0.6.dp)
        } else if (sleepAtEnd) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Playback will pause at the end of this video",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.90f)
                )
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.10f), thickness = 0.6.dp)
        }

        Text(
            text = "STOP PLAYBACK IN",
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp,
            letterSpacing = 0.8.sp,
            color = Color.White.copy(alpha = 0.54f)
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            SleepTimerOptionPill(
                label = "Off",
                isActive = isOff,
                accentColor = accentColor,
                testTag = "sleep_timer_pill_off",
                onClick = { onSelectMinutes(null, false) }
            )

            presetMinutes.forEach { mins ->
                val isSelectedPreset = isCountdownActive &&
                    remainingSec != null &&
                    remainingSec > (mins - 1) * 60L &&
                    remainingSec <= mins * 60L
                SleepTimerOptionPill(
                    label = "${mins}m",
                    isActive = isSelectedPreset,
                    accentColor = accentColor,
                    useMonospace = true,
                    testTag = "sleep_timer_pill_${mins}m",
                    onClick = { onSelectMinutes(mins, false) }
                )
            }

            SleepTimerOptionPill(
                label = "End of Video",
                isActive = sleepAtEnd,
                accentColor = accentColor,
                testTag = "sleep_timer_pill_end_of_video",
                onClick = { onSelectMinutes(null, true) }
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Timer continues running seamlessly in Background Audio and Picture-in-Picture.",
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            color = Color.White.copy(alpha = 0.48f)
        )
    }
}

@Composable
private fun SleepTimerOptionPill(
    label: String,
    isActive: Boolean,
    accentColor: Color,
    useMonospace: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(CircleShape)
            .background(
                if (isActive) accentColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f)
            )
            .border(
                width = if (isActive) 1.dp else 0.75.dp,
                color = if (isActive) accentColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.14f),
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            fontFamily = if (useMonospace) JetBrainsMonoFontFamily else SpaceGroteskFontFamily,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
            fontSize = 13.sp,
            color = if (isActive) Color.White else Color.White.copy(alpha = 0.86f)
        )
    }
}

@Composable
fun CustomizeRibbonRightDrawer(
    pinnedItems: List<QuickActionItem>,
    onToggleItem: (QuickActionItem) -> Unit,
    onMoveItem: (QuickActionItem, Int) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val accentColor = onyxTheme.cinemaSafeAccent
    val filteredPinned = pinnedItems.filter { it != QuickActionItem.DECODER_BADGE }
    val orderedItems = filteredPinned + QuickActionItem.entries.filter {
        it !in filteredPinned && it != QuickActionItem.CUSTOMISE_ITEMS && it != QuickActionItem.DECODER_BADGE
    }

    OnyxPlayerSideDrawer(
        title = "Customize Ribbon",
        onDismiss = onDismiss,
        useLazyContainer = true,
        modifier = Modifier.testTag("customize_ribbon_right_drawer")
    ) {
        Text(
            text = "Toggle tools on/off and use arrows to reorder your quick-action ribbon.",
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 12.sp,
            color = Color.White.copy(alpha = 0.62f),
            modifier = Modifier.padding(bottom = 10.dp)
        )

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            items(
                items = orderedItems,
                key = { it.id }
            ) { item ->
                val checked = pinnedItems.contains(item)
                val pinnedIdx = pinnedItems.indexOf(item)
                val rowShape = RoundedCornerShape(12.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rowShape)
                        .background(
                            if (checked) accentColor.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.05f)
                        )
                        .border(
                            width = 0.7.dp,
                            color = if (checked) accentColor.copy(alpha = 0.50f) else Color.White.copy(alpha = 0.10f),
                            shape = rowShape
                        )
                        .clickable { onToggleItem(item) }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { onToggleItem(item) },
                        colors = CheckboxDefaults.colors(
                            checkedColor = accentColor,
                            checkmarkColor = contrastContentColor(accentColor),
                            uncheckedColor = Color.White.copy(alpha = 0.45f)
                        )
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = item.label,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = 13.sp,
                        color = if (checked) Color.White else Color.White.copy(alpha = 0.62f),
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
                                tint = if (pinnedIdx > 0) Color.White else Color.White.copy(alpha = 0.25f),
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
                                tint = if (pinnedIdx >= 0 && pinnedIdx < pinnedItems.lastIndex) Color.White else Color.White.copy(alpha = 0.25f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InPlayerNetworkStreamDrawer(
    onPlayStream: (url: String, title: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val accentColor = onyxTheme.cinemaSafeAccent
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var urlInput by remember { mutableStateOf("") }
    var titleInput by remember { mutableStateOf("") }

    fun submitStream() {
        val trimmed = urlInput.trim()
        if (trimmed.isNotEmpty()) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            onPlayStream(trimmed, titleInput.trim().takeIf { it.isNotEmpty() })
            onDismiss()
        }
    }

    OnyxPlayerSideDrawer(
        title = "Network Stream",
        onDismiss = {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            onDismiss()
        },
        headerActions = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.09f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                    .clickable {
                        val pasted = clipboard.getText()?.text?.trim().orEmpty()
                        if (pasted.isNotEmpty()) {
                            urlInput = pasted
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("player_stream_paste_button")
            ) {
                Icon(
                    imageVector = Icons.Default.ContentPaste,
                    contentDescription = "Paste URL",
                    tint = accentColor,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "Paste",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = Color.White
                )
            }
        },
        modifier = Modifier.testTag("network_stream_right_drawer")
    ) {
        Text(
            text = "STREAM URL",
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp,
            letterSpacing = 0.8.sp,
            color = Color.White.copy(alpha = 0.54f)
        )

        OutlinedTextField(
            value = urlInput,
            onValueChange = { urlInput = it },
            placeholder = {
                Text(
                    text = "https://... (.m3u8, .mpd, .mp4, .mkv)",
                    color = Color.White.copy(alpha = 0.45f),
                    fontSize = 12.5.sp
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { submitStream() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accentColor.copy(alpha = 0.85f),
                unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                focusedContainerColor = Color.White.copy(alpha = 0.06f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.05f),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = accentColor
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("player_stream_url_input")
        )

        OutlinedTextField(
            value = titleInput,
            onValueChange = { titleInput = it },
            placeholder = {
                Text(
                    text = "Optional stream title",
                    color = Color.White.copy(alpha = 0.45f),
                    fontSize = 12.5.sp
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submitStream() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accentColor.copy(alpha = 0.85f),
                unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                focusedContainerColor = Color.White.copy(alpha = 0.06f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.05f),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = accentColor
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("player_stream_title_input")
        )

        Spacer(modifier = Modifier.height(4.dp))

        Button(
            onClick = { submitStream() },
            enabled = urlInput.isNotBlank(),
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = contrastContentColor(accentColor),
                disabledContainerColor = Color.White.copy(alpha = 0.12f),
                disabledContentColor = Color.White.copy(alpha = 0.40f)
            ),
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .testTag("player_stream_play_button")
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Play Stream",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp
            )
        }
    }
}
