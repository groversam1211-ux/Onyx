package com.example.ui.settings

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.GestureCustomizationConfig
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NocturneBorder
import com.example.ui.theme.NocturneCardElevated
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Point 5: Smoked-Obsidian Gesture Sensitivity Configuration Sheet/Dialog.
 * Live-persisted in SharedPreferences and immediately active inside CrossScreenGestureLayer.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GestureSensitivityDialog(
    config: GestureCustomizationConfig,
    accentColor: Color,
    onUpdateConfig: ((GestureCustomizationConfig) -> GestureCustomizationConfig) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val sheetShape = RoundedCornerShape(26.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp)
                .heightIn(max = 680.dp)
                .clip(sheetShape)
                .background(Color(0xF50B0D12))
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0x4DFFFFFF), Color(0x14FFFFFF), Color(0x33FFFFFF))
                    ),
                    shape = sheetShape
                )
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .testTag("gesture_sensitivity_dialog")
        ) {
            // Top Header with Title + Top-Right "Reset" Button + Close Button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF161922))
                            .border(1.dp, Color(0x33FFFFFF), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Gesture Sensitivity",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = "Precision swipe, skip & zoom tuning",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Top-right "Reset" button restoring all 6 parameters to defaults
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF171A23))
                            .border(1.dp, Color(0x33FFFFFF), CircleShape)
                            .clickable {
                                onUpdateConfig {
                                    it.copy(
                                        horizontalSeekSensitivity = 1.0f,
                                        volumeSwipeSensitivity = 1.0f,
                                        brightnessSwipeSensitivity = 1.0f,
                                        doubleTapSkipSec = 10,
                                        longPressSpeedMultiplier = 2.0f,
                                        pinchZoomSensitivity = 1.0f
                                    )
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("gesture_sensitivity_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Reset Gesture Sensitivity",
                            tint = TextPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Reset",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = TextPrimary
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("gesture_sensitivity_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = Color(0x1EFFFFFF))
            Spacer(modifier = Modifier.height(12.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                // 1. Horizontal Swipe Seek Sensitivity: 0.5x (1m 30s) .. 2.5x (7m 30s), default 1.0x (3m 00s)
                val hSeek = config.horizontalSeekSensitivity.coerceIn(0.5f, 2.5f)
                val fullSwipeSec = (180f * hSeek).roundToInt()
                val mins = fullSwipeSec / 60
                val secs = fullSwipeSec % 60
                val fullSwipeFormatted = String.format(Locale.US, "±%d:%02d", mins, secs)

                SensitivitySliderBlock(
                    title = "Horizontal Swipe Seek",
                    subtitle = "Full-screen drag travel range across timeline",
                    badgeText = String.format(Locale.US, "%.1fx  •  %s", hSeek, fullSwipeFormatted),
                    value = hSeek,
                    valueRange = 0.5f..2.5f,
                    leftLabel = "0.5x (±1:30)",
                    rightLabel = "2.5x (±7:30)",
                    accentColor = accentColor,
                    testTag = "slider_horizontal_seek_sensitivity",
                    onValueChange = { raw ->
                        val snapped = ((raw * 10f).roundToInt() / 10f).coerceIn(0.5f, 2.5f)
                        onUpdateConfig { it.copy(horizontalSeekSensitivity = snapped) }
                    }
                )

                // 2. Volume Swipe Sensitivity: 0.5x (Fine/Slow) .. 2.5x (Fast), default 1.0x
                val volSens = config.volumeSwipeSensitivity.coerceIn(0.5f, 2.5f)
                SensitivitySliderBlock(
                    title = "Volume Swipe Sensitivity",
                    subtitle = "Right-side vertical swipe responsiveness",
                    badgeText = String.format(Locale.US, "%.1fx", volSens),
                    value = volSens,
                    valueRange = 0.5f..2.5f,
                    leftLabel = "0.5x Fine",
                    rightLabel = "2.5x Fast",
                    accentColor = accentColor,
                    testTag = "slider_volume_swipe_sensitivity",
                    onValueChange = { raw ->
                        val snapped = ((raw * 10f).roundToInt() / 10f).coerceIn(0.5f, 2.5f)
                        onUpdateConfig { it.copy(volumeSwipeSensitivity = snapped) }
                    }
                )

                // 3. Brightness Swipe Sensitivity: 0.5x (Fine/Slow) .. 2.5x (Fast), default 1.0x
                val brightSens = config.brightnessSwipeSensitivity.coerceIn(0.5f, 2.5f)
                SensitivitySliderBlock(
                    title = "Brightness Swipe Sensitivity",
                    subtitle = "Left-side vertical swipe responsiveness",
                    badgeText = String.format(Locale.US, "%.1fx", brightSens),
                    value = brightSens,
                    valueRange = 0.5f..2.5f,
                    leftLabel = "0.5x Fine",
                    rightLabel = "2.5x Fast",
                    accentColor = accentColor,
                    testTag = "slider_brightness_swipe_sensitivity",
                    onValueChange = { raw ->
                        val snapped = ((raw * 10f).roundToInt() / 10f).coerceIn(0.5f, 2.5f)
                        onUpdateConfig { it.copy(brightnessSwipeSensitivity = snapped) }
                    }
                )

                // 4. Double-Tap Skip Duration: 5s, 10s, 15s, 20s, 30s (default 10s)
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF12141C))
                        .border(1.dp, Color(0x1CFFFFFF), RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Double-Tap Skip Duration",
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = "Left & right side double-tap jump step",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                        Text(
                            text = "±${config.doubleTapSkipSec}s",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = accentColor
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(5, 10, 15, 20, 30).forEach { sec ->
                            val selected = config.doubleTapSkipSec == sec
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) accentColor.copy(alpha = 0.24f) else NocturneCardElevated)
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) accentColor else NocturneBorder,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        onUpdateConfig { it.copy(doubleTapSkipSec = sec) }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .testTag("chip_double_tap_skip_${sec}s")
                            ) {
                                Text(
                                    text = "${sec}s",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = if (selected) accentColor else TextPrimary
                                )
                            }
                        }
                    }
                }

                // 5. Long-Press Hold Speed: 1.5x, 2.0x, 2.5x, 3.0x, 4.0x (default 2.0x)
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF12141C))
                        .border(1.dp, Color(0x1CFFFFFF), RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Long-Press Hold Speed",
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = "Temporary boost speed while holding screen",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                        Text(
                            text = String.format(Locale.US, "%.1fx", config.longPressSpeedMultiplier),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = accentColor
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1.5f, 2.0f, 2.5f, 3.0f, 4.0f).forEach { speed ->
                            val selected = kotlin.math.abs(config.longPressSpeedMultiplier - speed) < 0.05f
                            val label = String.format(Locale.US, "%.1fx", speed)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) accentColor.copy(alpha = 0.24f) else NocturneCardElevated)
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) accentColor else NocturneBorder,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        onUpdateConfig { it.copy(longPressSpeedMultiplier = speed) }
                                    }
                                    .padding(horizontal = 13.dp, vertical = 8.dp)
                                    .testTag("chip_long_press_speed_${label}")
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = if (selected) accentColor else TextPrimary
                                )
                            }
                        }
                    }
                }

                // 6. Pinch-to-Zoom Sensitivity: 0.5x .. 2.0x, default 1.0x
                val pinchSens = config.pinchZoomSensitivity.coerceIn(0.5f, 2.0f)
                SensitivitySliderBlock(
                    title = "Pinch-to-Zoom Sensitivity",
                    subtitle = "Two-finger zoom scale responsiveness",
                    badgeText = String.format(Locale.US, "%.1fx", pinchSens),
                    value = pinchSens,
                    valueRange = 0.5f..2.0f,
                    leftLabel = "0.5x Gentle",
                    rightLabel = "2.0x Snappy",
                    accentColor = accentColor,
                    testTag = "slider_pinch_zoom_sensitivity",
                    onValueChange = { raw ->
                        val snapped = ((raw * 10f).roundToInt() / 10f).coerceIn(0.5f, 2.0f)
                        onUpdateConfig { it.copy(pinchZoomSensitivity = snapped) }
                    }
                )
            }
        }
    }
}

@Composable
private fun SensitivitySliderBlock(
    title: String,
    subtitle: String,
    badgeText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    leftLabel: String,
    rightLabel: String,
    accentColor: Color,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF12141C))
            .border(1.dp, Color(0x1CFFFFFF), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f))
                    .border(0.8.dp, accentColor.copy(alpha = 0.55f), CircleShape)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = badgeText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = accentColor
                )
            }
        }

        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = Color(0x26FFFFFF)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = leftLabel,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                color = TextSecondary
            )
            Text(
                text = rightLabel,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                color = TextSecondary
            )
        }
    }
}
