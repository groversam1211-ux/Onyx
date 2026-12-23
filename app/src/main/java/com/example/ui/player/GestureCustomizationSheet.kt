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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CenterDoubleTapAction
import com.example.model.GestureBarSize
import com.example.model.GestureCustomizationConfig
import com.example.model.HorizontalScrubSensitivity
import com.example.model.HudAutoHideDelay
import com.example.model.IndicatorSideLayout
import com.example.model.LongPressAction
import com.example.model.SingleTapAction
import com.example.ui.components.OnyxSwitch
import com.example.ui.settings.OnyxSettingsModalDialog
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.contrastContentColor
import kotlin.math.roundToInt

@Composable
fun ControlsAndGesturesRightDrawer(
    config: GestureCustomizationConfig,
    onUpdateConfig: ((GestureCustomizationConfig) -> GestureCustomizationConfig) -> Unit,
    onClose: () -> Unit
) {
    OnyxControlsGesturesContent(
        config = config,
        onUpdateConfig = onUpdateConfig,
        onClose = onClose
    )
}

@Composable
fun ControlsAndGesturesDialog(
    config: GestureCustomizationConfig,
    onUpdateConfig: ((GestureCustomizationConfig) -> GestureCustomizationConfig) -> Unit,
    onDismiss: () -> Unit
) {
    OnyxSettingsModalDialog(
        title = "Controls & Gestures Hub",
        subtitle = "Playback taps, long-press & swipe tuning",
        icon = Icons.Default.TouchApp,
        onDismiss = onDismiss,
        dialogTestTag = "controls_gestures_dialog",
        closeButtonTestTag = "controls_gestures_close_button",
        doneButtonText = "Done",
        doneButtonTestTag = "controls_gestures_done_button",
        maxWidth = 480.dp,
        maxHeightCap = 680.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GestureCustomizationContent(
                config = config,
                onUpdateConfig = onUpdateConfig
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GestureCustomizationContent(
    config: GestureCustomizationConfig,
    onUpdateConfig: ((GestureCustomizationConfig) -> GestureCustomizationConfig) -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val accentColor = onyxTheme.accentColor
    val selectedBg = accentColor
    val selectedFg = contrastContentColor(selectedBg)
    val unselectedBg = onyxTheme.glassSurfaceColor
    val unselectedBorder = onyxTheme.glassBorderColor
    val unselectedFg = onyxTheme.primaryTextColor
    val sectionHairlineColor = onyxTheme.hairlineDividerColor
    val subLabelColor = onyxTheme.secondaryTextColor

    val pillBg: (Boolean) -> Color = { active ->
        if (active) selectedBg else unselectedBg
    }
    val pillBorder: (Boolean) -> Color = { active ->
        if (active) selectedBg else unselectedBorder
    }
    val pillText: (Boolean) -> Color = { active ->
        if (active) selectedFg else unselectedFg
    }

    // 1. QUICK-TAP CUSTOMIZATION
    SectionTitle("1. QUICK-TAP CUSTOMIZATION")
    Column(modifier = Modifier.fillMaxWidth()) {
        Text("Double-Tap Skip Interval", fontFamily = InterFontFamily, fontSize = 12.sp, color = subLabelColor)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            listOf(5, 10, 15, 20, 30).forEach { sec ->
                val active = config.doubleTapSkipSec == sec
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(pillBg(active))
                        .border(1.dp, pillBorder(active), RoundedCornerShape(10.dp))
                        .clickable { onUpdateConfig { it.copy(doubleTapSkipSec = sec) } }
                        .padding(vertical = 8.dp)
                        .testTag("skip_interval_${sec}s")
                ) {
                    Text(
                        text = "${sec}s",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = pillText(active)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("Double-Tap Center Action", fontFamily = InterFontFamily, fontSize = 12.sp, color = subLabelColor)
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CenterDoubleTapAction.entries.forEach { act ->
                val active = config.centerDoubleTapAction == act
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(pillBg(active))
                        .border(1.dp, pillBorder(active), RoundedCornerShape(10.dp))
                        .clickable { onUpdateConfig { it.copy(centerDoubleTapAction = act) } }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = act.label,
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = pillText(active)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        ToggleSettingRow(
            label = "Double-Tap Left/Right Seek",
            checked = config.doubleTapLeftRightSeekEnabled,
            onCheckedChange = { v -> onUpdateConfig { it.copy(doubleTapLeftRightSeekEnabled = v) } }
        )

        Spacer(modifier = Modifier.height(6.dp))
        Text("Single-Tap Screen Action", fontFamily = InterFontFamily, fontSize = 12.sp, color = subLabelColor)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            SingleTapAction.entries.forEach { act ->
                val active = config.singleTapAction == act
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(pillBg(active))
                        .border(1.dp, pillBorder(active), RoundedCornerShape(10.dp))
                        .clickable { onUpdateConfig { it.copy(singleTapAction = act) } }
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text = act.label,
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = pillText(active)
                    )
                }
            }
        }
    }

    HorizontalDivider(color = sectionHairlineColor, thickness = 0.5.dp)

    // 2. LONG-PRESS CUSTOMIZATION
    SectionTitle("2. LONG-PRESS CUSTOMIZATION")
    Column(modifier = Modifier.fillMaxWidth()) {
        Text("Long-Press Action", fontFamily = InterFontFamily, fontSize = 12.sp, color = subLabelColor)
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LongPressAction.entries.forEach { act ->
                val active = config.longPressAction == act
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(pillBg(active))
                        .border(1.dp, pillBorder(active), RoundedCornerShape(10.dp))
                        .clickable { onUpdateConfig { it.copy(longPressAction = act) } }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = act.label,
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = pillText(active)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("Long-Press Speed Multiplier", fontFamily = InterFontFamily, fontSize = 12.sp, color = subLabelColor)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            listOf(1.5f, 2.0f, 2.5f, 3.0f, 4.0f).forEach { mult ->
                val active = kotlin.math.abs(config.longPressSpeedMultiplier - mult) < 0.05f
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(pillBg(active))
                        .border(1.dp, pillBorder(active), RoundedCornerShape(10.dp))
                        .clickable { onUpdateConfig { it.copy(longPressSpeedMultiplier = mult) } }
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text = "${mult}x",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = pillText(active)
                    )
                }
            }
        }
    }

    HorizontalDivider(color = sectionHairlineColor, thickness = 0.5.dp)

    // 3. SWIPE GESTURE TUNING
    SectionTitle("3. SWIPE GESTURE TUNING")
    Column(modifier = Modifier.fillMaxWidth()) {
        Text("Indicator Side Layout", fontFamily = InterFontFamily, fontSize = 12.sp, color = subLabelColor)
        Spacer(modifier = Modifier.height(6.dp))
        IndicatorSideLayout.entries.forEach { layout ->
            val active = config.indicatorSideLayout == layout
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(pillBg(active))
                    .border(1.dp, pillBorder(active), RoundedCornerShape(10.dp))
                    .clickable { onUpdateConfig { it.copy(indicatorSideLayout = layout) } }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = layout.label,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = pillText(active)
                )
                Text(
                    text = layout.subtitle,
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    color = if (active) {
                        selectedFg.copy(alpha = 0.80f)
                    } else {
                        onyxTheme.secondaryTextColor
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("Volume & Brightness Bar Size", fontFamily = InterFontFamily, fontSize = 12.sp, color = subLabelColor)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hub_gesture_bar_size")
        ) {
            GestureBarSize.entries.forEach { barSize ->
                val active = config.gestureBarSize == barSize
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(pillBg(active))
                        .border(1.dp, pillBorder(active), RoundedCornerShape(10.dp))
                        .clickable { onUpdateConfig { it.copy(gestureBarSize = barSize) } }
                        .padding(vertical = 8.dp)
                        .testTag("hub_gesture_bar_size_${barSize.name.lowercase()}")
                ) {
                    Text(
                        text = barSize.label,
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = pillText(active),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Swipe Sensitivity", fontFamily = InterFontFamily, fontSize = 12.sp, color = subLabelColor)
            Text(
                text = "${config.swipeSensitivityPercent}%",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = accentColor
            )
        }
        Slider(
            value = config.swipeSensitivityPercent.toFloat(),
            onValueChange = { s -> onUpdateConfig { it.copy(swipeSensitivityPercent = s.roundToInt()) } },
            valueRange = 50f..200f,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = onyxTheme.secondaryTextColor.copy(alpha = 0.28f)
            )
        )

        Text("Horizontal Scrubbing Sensitivity", fontFamily = InterFontFamily, fontSize = 12.sp, color = subLabelColor)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            HorizontalScrubSensitivity.entries.forEach { scrub ->
                val active = config.horizontalScrubSensitivity == scrub
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(pillBg(active))
                        .border(1.dp, pillBorder(active), RoundedCornerShape(10.dp))
                        .clickable { onUpdateConfig { it.copy(horizontalScrubSensitivity = scrub) } }
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text = scrub.label,
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = pillText(active)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        ToggleSettingRow(
            label = "Volume Swipe Gesture",
            checked = config.volumeSwipeEnabled,
            onCheckedChange = { v -> onUpdateConfig { it.copy(volumeSwipeEnabled = v) } }
        )
        ToggleSettingRow(
            label = "Brightness Swipe Gesture",
            checked = config.brightnessSwipeEnabled,
            onCheckedChange = { v -> onUpdateConfig { it.copy(brightnessSwipeEnabled = v) } }
        )
        ToggleSettingRow(
            label = "Horizontal Seek Scrubbing",
            checked = config.horizontalSeekEnabled,
            onCheckedChange = { v -> onUpdateConfig { it.copy(horizontalSeekEnabled = v) } }
        )
        ToggleSettingRow(
            label = "Pinch to Zoom",
            checked = config.pinchZoomEnabled,
            testTag = "toggle_pinch_to_zoom",
            onCheckedChange = { enabled ->
                onUpdateConfig { current ->
                    if (enabled) {
                        current.copy(pinchZoomEnabled = true)
                    } else {
                        current.copy(
                            pinchZoomEnabled = false,
                            pinchZoomAndPanEnabled = false
                        )
                    }
                }
            }
        )
        ToggleSettingRow(
            label = "Zoom & Pan",
            checked = config.pinchZoomEnabled && config.pinchZoomAndPanEnabled,
            testTag = "toggle_zoom_and_pan",
            onCheckedChange = { enabled ->
                onUpdateConfig { current ->
                    if (enabled) {
                        current.copy(
                            pinchZoomEnabled = true,
                            pinchZoomAndPanEnabled = true
                        )
                    } else {
                        current.copy(pinchZoomAndPanEnabled = false)
                    }
                }
            }
        )
    }

    HorizontalDivider(color = sectionHairlineColor, thickness = 0.5.dp)

    // 4. HUD & LOCK PREFERENCES
    SectionTitle("4. HUD & LOCK PREFERENCES")
    Column(modifier = Modifier.fillMaxWidth()) {
        Text("HUD Auto-Hide Delay", fontFamily = InterFontFamily, fontSize = 12.sp, color = subLabelColor)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            HudAutoHideDelay.entries.forEach { delayOpt ->
                val active = config.hudAutoHideDelay == delayOpt
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(pillBg(active))
                        .border(1.dp, pillBorder(active), RoundedCornerShape(10.dp))
                        .clickable { onUpdateConfig { it.copy(hudAutoHideDelay = delayOpt) } }
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text = delayOpt.label,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = pillText(active)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        ToggleSettingRow(
            label = "Double-Tap Back Button to Exit Player",
            checked = config.doubleTapBackToExit,
            onCheckedChange = { v -> onUpdateConfig { it.copy(doubleTapBackToExit = v) } }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    val onyxTheme = LocalOnyxThemeState.current
    Text(
        text = text,
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        letterSpacing = 1.0.sp,
        color = onyxTheme.secondaryTextColor
    )
}

@Composable
private fun ToggleSettingRow(
    label: String,
    checked: Boolean,
    testTag: String? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(vertical = 2.dp)
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontSize = 12.5.sp,
            color = onyxTheme.primaryTextColor,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        OnyxSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
