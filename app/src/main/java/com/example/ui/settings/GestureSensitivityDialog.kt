package com.example.ui.settings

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.rounded.Tune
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
import com.example.model.AccentThemeOption
import com.example.model.GestureCustomizationConfig
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneBorder
import com.example.ui.theme.NocturneCardElevated
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.contrastContentColor
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Point 1: Dedicated Gesture Sensitivity Sub-Page inside Settings -> Player & Gestures.
 * Live-persisted in SharedPreferences and immediately active inside CrossScreenGestureLayer.
 */
@Composable
fun GestureSensitivitySubScreen(
    config: GestureCustomizationConfig,
    accentColor: Color,
    onUpdateConfig: ((GestureCustomizationConfig) -> GestureCustomizationConfig) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = settingsBottomContentPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("gesture_sensitivity_sub_screen")
    ) {
        item {
            GestureSensitivityControlsBody(
                config = config,
                accentColor = accentColor,
                onUpdateConfig = onUpdateConfig
            )
        }
    }
}

/**
 * Optional dialog wrapper reusing the exact same 7 gesture sensitivity controls.
 */
@Composable
fun GestureSensitivityDialog(
    config: GestureCustomizationConfig,
    accentColor: Color,
    onUpdateConfig: ((GestureCustomizationConfig) -> GestureCustomizationConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isLight = onyxTheme.isLightTheme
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
                .background(if (isLight) onyxTheme.modalSurfaceColor else Color(0xF50B0D12))
                .border(
                    width = 1.dp,
                    brush = if (isLight) {
                        Brush.linearGradient(listOf(onyxTheme.glassBorderColor, onyxTheme.glassBorderColor))
                    } else {
                        Brush.linearGradient(
                            colors = listOf(Color(0x4DFFFFFF), Color(0x14FFFFFF), Color(0x33FFFFFF))
                        )
                    },
                    shape = sheetShape
                )
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .testTag("gesture_sensitivity_dialog")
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
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (isLight) Color(0xFFEBF0F7) else Color(0xFF161922))
                            .border(1.dp, if (isLight) Color(0x1A111318) else Color(0x33FFFFFF), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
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
                            text = "Swipe seek, volume, brightness, double-tap & zoom",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isLight) Color(0xFFEBF0F7) else Color(0xFF171A23))
                            .border(1.dp, if (isLight) Color(0x1A111318) else Color(0x33FFFFFF), CircleShape)
                            .clickable {
                                onUpdateConfig {
                                    it.copy(
                                        horizontalSeekSensitivity = 1.0f,
                                        volumeSwipeSensitivity = 1.0f,
                                        brightnessSwipeSensitivity = 1.0f,
                                        doubleTapSkipSec = 10,
                                        longPressSpeedMultiplier = 2.0f,
                                        pinchZoomSensitivity = 1.0f,
                                        menuDismissSensitivity = 1.0f,
                                        edgeSwipeDeadZoneDp = 28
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
            HorizontalDivider(color = if (isLight) onyxTheme.glassBorderColor else Color(0x1EFFFFFF))
            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                GestureSensitivityControlsBody(
                    config = config,
                    accentColor = accentColor,
                    onUpdateConfig = onUpdateConfig
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GestureSensitivityControlsBody(
    config: GestureCustomizationConfig,
    accentColor: Color,
    onUpdateConfig: ((GestureCustomizationConfig) -> GestureCustomizationConfig) -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isLight = onyxTheme.isLightTheme
    val lightSelectedBg = if (onyxTheme.accentOption == AccentThemeOption.OBSIDIAN_MONOCHROME) {
        Color(0xFF14171F)
    } else {
        accentColor
    }
    val lightSelectedFg = contrastContentColor(lightSelectedBg)

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        // 1. Horizontal Swipe Seek Sensitivity: 0.5x (±1:30) .. 2.5x (±7:30), step 0.1x, default 1.0x (±3:00)
        val hSeek = config.horizontalSeekSensitivity.coerceIn(0.5f, 2.5f)
        val fullSwipeSec = (180f * hSeek).roundToInt()
        val mins = fullSwipeSec / 60
        val secs = fullSwipeSec % 60
        val fullSwipeFormatted = String.format(Locale.US, "±%d:%02d", mins, secs)

        SensitivitySliderBlock(
            title = "Horizontal Swipe Seek Sensitivity",
            subtitle = "Full-swipe timeline travel across the screen width",
            badgeText = String.format(Locale.US, "%.1fx • %s", hSeek, fullSwipeFormatted),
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

        // 2. Volume Swipe Sensitivity: 0.5x .. 2.5x, step 0.1x, default 1.0x
        val volSens = config.volumeSwipeSensitivity.coerceIn(0.5f, 2.5f)
        SensitivitySliderBlock(
            title = "Volume Swipe Sensitivity",
            subtitle = "Right-side vertical drag responsiveness",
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

        // 3. Brightness Swipe Sensitivity: 0.5x .. 2.5x, step 0.1x, default 1.0x
        val brightSens = config.brightnessSwipeSensitivity.coerceIn(0.5f, 2.5f)
        SensitivitySliderBlock(
            title = "Brightness Swipe Sensitivity",
            subtitle = "Left-side vertical drag responsiveness",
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

        // 4. Double-Tap Skip Duration pills: 5s, 10s, 15s, 20s, 30s (default 10s)
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(onyxTheme.glassSurfaceColor)
                .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(18.dp))
                .padding(15.dp)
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
                        text = "Left & right side double-tap seek step",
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
                            .background(
                                if (isLight) {
                                    if (selected) lightSelectedBg else Color(0xFFEBF0F7)
                                } else {
                                    if (selected) accentColor.copy(alpha = 0.24f) else NocturneCardElevated
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = if (isLight) {
                                    if (selected) lightSelectedBg else Color(0x1A111318)
                                } else {
                                    if (selected) accentColor else NocturneBorder
                                },
                                shape = CircleShape
                            )
                            .clickable {
                                onUpdateConfig { it.copy(doubleTapSkipSec = sec) }
                            }
                            .padding(horizontal = 15.dp, vertical = 9.dp)
                            .testTag("chip_double_tap_skip_${sec}s")
                    ) {
                        Text(
                            text = "${sec}s",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp,
                            color = if (isLight) {
                                if (selected) lightSelectedFg else Color(0xFF14171F)
                            } else {
                                if (selected) accentColor else TextPrimary
                            }
                        )
                    }
                }
            }
        }

        // 5. Long-Press Hold Speed pills: 1.5x, 2.0x, 2.5x, 3.0x, 4.0x (default 2.0x)
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(onyxTheme.glassSurfaceColor)
                .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(18.dp))
                .padding(15.dp)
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
                        text = "Temporary playback speed while holding the screen",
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
                            .background(
                                if (isLight) {
                                    if (selected) lightSelectedBg else Color(0xFFEBF0F7)
                                } else {
                                    if (selected) accentColor.copy(alpha = 0.24f) else NocturneCardElevated
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = if (isLight) {
                                    if (selected) lightSelectedBg else Color(0x1A111318)
                                } else {
                                    if (selected) accentColor else NocturneBorder
                                },
                                shape = CircleShape
                            )
                            .clickable {
                                onUpdateConfig { it.copy(longPressSpeedMultiplier = speed) }
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                            .testTag("chip_long_press_speed_${label}")
                    ) {
                        Text(
                            text = label,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp,
                            color = if (isLight) {
                                if (selected) lightSelectedFg else Color(0xFF14171F)
                            } else {
                                if (selected) accentColor else TextPrimary
                            }
                        )
                    }
                }
            }
        }

        // 6. Pinch-to-Zoom Sensitivity: 0.5x .. 2.0x, step 0.1x, default 1.0x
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

        // 7. Menu Swipe-to-Close Sensitivity: 0.5x .. 2.0x, step 0.1x, default 1.0x
        val menuDismissSens = config.menuDismissSensitivity.coerceIn(0.5f, 2.0f)
        SensitivitySliderBlock(
            title = "Menu Swipe-to-Close Sensitivity",
            subtitle = "Left-to-right swipe distance to dismiss Audio, Subtitles & Tools",
            badgeText = String.format(Locale.US, "%.1fx", menuDismissSens),
            value = menuDismissSens,
            valueRange = 0.5f..2.0f,
            leftLabel = "0.5x Firm",
            rightLabel = "2.0x Light",
            accentColor = accentColor,
            testTag = "slider_menu_dismiss_sensitivity",
            onValueChange = { raw ->
                val snapped = ((raw * 10f).roundToInt() / 10f).coerceIn(0.5f, 2.0f)
                onUpdateConfig { it.copy(menuDismissSensitivity = snapped) }
            }
        )

        // 7. Edge Swipe Dead-Zone: Narrow (16dp), Standard (28dp), Wide (44dp) — default Standard (28dp)
        val deadZoneOptions = listOf(
            16 to "Narrow",
            28 to "Standard",
            44 to "Wide"
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(onyxTheme.glassSurfaceColor)
                .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(18.dp))
                .padding(horizontal = 15.dp, vertical = 13.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Edge Swipe Dead-Zone",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = "Protects Android system back-swipe edges from accidental seeks",
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f))
                        .border(0.8.dp, accentColor.copy(alpha = 0.55f), CircleShape)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${config.edgeSwipeDeadZoneDp}dp",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = accentColor
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                deadZoneOptions.forEach { (dpVal, label) ->
                    val selected = config.edgeSwipeDeadZoneDp == dpVal
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(
                                if (isLight) {
                                    if (selected) lightSelectedBg else Color(0xFFEBF0F7)
                                } else {
                                    if (selected) accentColor.copy(alpha = 0.24f) else NocturneCardElevated
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = if (isLight) {
                                    if (selected) lightSelectedBg else Color(0x1A111318)
                                } else {
                                    if (selected) accentColor else NocturneBorder
                                },
                                shape = CircleShape
                            )
                            .clickable {
                                onUpdateConfig { it.copy(edgeSwipeDeadZoneDp = dpVal) }
                            }
                            .padding(horizontal = 8.dp, vertical = 9.dp)
                            .testTag("chip_edge_dead_zone_${dpVal}dp")
                    ) {
                        Text(
                            text = label,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false,
                            color = if (isLight) {
                                if (selected) lightSelectedFg else Color(0xFF14171F)
                            } else {
                                if (selected) accentColor else TextPrimary
                            }
                        )
                    }
                }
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
    val onyxTheme = LocalOnyxThemeState.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(onyxTheme.glassSurfaceColor)
            .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(18.dp))
            .padding(horizontal = 15.dp, vertical = 13.dp)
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
            Spacer(modifier = Modifier.width(8.dp))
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
                inactiveTrackColor = if (onyxTheme.isLightTheme) Color(0xFFC2C9D6) else Color(0x26FFFFFF)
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
