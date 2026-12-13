package com.example.ui.player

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
import androidx.compose.runtime.remember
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

@Composable
fun SleepTimerDialog(
    remainingSec: Long?,
    sleepAtEnd: Boolean,
    onSelectMinutes: (Int?, Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val options = listOf(15, 30, 45, 60)
    val rowOneMinutes = listOf(15, 30, 45)
    val isOffSelected = (remainingSec == null || remainingSec <= 0L) && !sleepAtEnd
    val activeMinuteBucket = if (remainingSec != null && remainingSec > 0L && !sleepAtEnd) {
        options.firstOrNull { mins ->
            remainingSec <= mins * 60L && remainingSec > (mins - 15) * 60L
        }
    } else {
        null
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
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                        color = Color.White
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (remainingSec != null && remainingSec > 0L) {
                        Text(
                            text = formatDuration(remainingSec * 1000L),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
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
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Row 1: Off, 15m, 30m, 45m
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isOffSelected) Color.White else Color.White.copy(alpha = 0.08f))
                        .border(
                            width = 1.dp,
                            color = if (isOffSelected) Color.White else Color.White.copy(alpha = 0.22f),
                            shape = CircleShape
                        )
                        .clickable {
                            onSelectMinutes(null, false)
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("sleep_timer_off_chip")
                ) {
                    Text(
                        text = "Off",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = if (isOffSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp,
                        color = if (isOffSelected) Color.Black else Color.White
                    )
                }

                rowOneMinutes.forEach { mins ->
                    val isSelected = activeMinuteBucket == mins
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isSelected) Color.White else Color.White.copy(alpha = 0.08f))
                            .border(
                                width = 1.dp,
                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.22f),
                                shape = CircleShape
                            )
                            .clickable {
                                onSelectMinutes(mins, false)
                                onDismiss()
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("sleep_timer_${mins}m_chip")
                    ) {
                        Text(
                            text = "${mins}m",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.sp,
                            color = if (isSelected) Color.Black else Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Row 2: 60m, End of Video
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val is60Selected = activeMinuteBucket == 60
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (is60Selected) Color.White else Color.White.copy(alpha = 0.08f))
                        .border(
                            width = 1.dp,
                            color = if (is60Selected) Color.White else Color.White.copy(alpha = 0.22f),
                            shape = CircleShape
                        )
                        .clickable {
                            onSelectMinutes(60, false)
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("sleep_timer_60m_chip")
                ) {
                    Text(
                        text = "60m",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = if (is60Selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp,
                        color = if (is60Selected) Color.Black else Color.White
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (sleepAtEnd) Color.White else Color.White.copy(alpha = 0.08f))
                        .border(
                            width = 1.dp,
                            color = if (sleepAtEnd) Color.White else Color.White.copy(alpha = 0.22f),
                            shape = CircleShape
                        )
                        .clickable {
                            onSelectMinutes(null, true)
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("sleep_timer_end_of_video_chip")
                ) {
                    Text(
                        text = "End of Video",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = if (sleepAtEnd) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp,
                        color = if (sleepAtEnd) Color.Black else Color.White
                    )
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
