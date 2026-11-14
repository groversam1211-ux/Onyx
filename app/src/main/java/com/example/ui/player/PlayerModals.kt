package com.example.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.model.DecoderMode
import com.example.model.QuickActionItem
import com.example.model.formatDuration
import com.example.ui.theme.JetBrainsMonoFontFamily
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
import java.util.Locale
import kotlin.math.roundToInt

enum class ActivePlayerModal {
    NONE,
    SELECT_DECODER,
    PLAYBACK_SPEED,
    SLEEP_TIMER,
    CUSTOMISE_RIBBON
}

@Composable
fun SelectDecoderDialog(
    activeDecoder: DecoderMode,
    onSelectDecoder: (DecoderMode) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(NocturneGlassStrong)
                .border(1.dp, NocturneBorderHighlight, RoundedCornerShape(24.dp))
                .padding(22.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Memory,
                        contentDescription = null,
                        tint = NocturneViolet,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.select_decoder_title),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        color = TextPrimary
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DecoderMode.entries.forEach { mode ->
                    val isSelected = mode == activeDecoder
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isSelected) NocturneViolet.copy(alpha = 0.16f) else NocturneCard)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) NocturneViolet else NocturneBorder,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                onSelectDecoder(mode)
                                onDismiss()
                            }
                            .padding(12.dp)
                            .testTag("decoder_option_${mode.name.lowercase()}")
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = {
                                onSelectDecoder(mode)
                                onDismiss()
                            },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = NocturneViolet,
                                unselectedColor = TextSecondary
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = mode.label,
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            if (mode == DecoderMode.HW_PLUS) NocturneViolet.copy(alpha = 0.25f)
                                            else Color.White.copy(alpha = 0.1f)
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = mode.badge,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = if (mode == DecoderMode.HW_PLUS) NocturneCyan else TextSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = mode.description,
                                fontSize = 12.sp,
                                color = TextSecondary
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
fun PlaybackSpeedDialog(
    currentSpeed: Float,
    onSpeedChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val presets = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(NocturneGlassStrong)
                .border(1.dp, NocturneBorderHighlight, RoundedCornerShape(24.dp))
                .padding(22.dp)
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
                    text = String.format(Locale.US, "%.2fx", currentSpeed),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = NocturneCyan
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Slider(
                value = currentSpeed,
                onValueChange = { raw ->
                    val stepped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.25f, 4.0f)
                    onSpeedChange(stepped)
                },
                valueRange = 0.25f..4.0f,
                colors = SliderDefaults.colors(
                    thumbColor = NocturneCyan,
                    activeTrackColor = NocturneViolet,
                    inactiveTrackColor = Color.White.copy(alpha = 0.15f)
                )
            )

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                presets.forEach { preset ->
                    val active = kotlin.math.abs(currentSpeed - preset) < 0.03f
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) NocturneViolet else NocturneCard)
                            .border(1.dp, if (active) NocturneCyan else NocturneBorder, CircleShape)
                            .clickable { onSpeedChange(preset) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "${preset}x",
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepTimerDialog(
    remainingSec: Long?,
    sleepAtEnd: Boolean,
    onSelectMinutes: (Int?, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val options = listOf(15, 30, 45, 60)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(NocturneGlassStrong)
                .border(1.dp, NocturneBorderHighlight, RoundedCornerShape(24.dp))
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
    val orderedItems = pinnedItems + QuickActionItem.entries.filter { it !in pinnedItems && it != QuickActionItem.CUSTOMISE_ITEMS }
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
