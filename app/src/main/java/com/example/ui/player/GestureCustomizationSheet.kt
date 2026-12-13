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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import com.example.ui.components.OnyxSwitch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.AccentThemeOption
import com.example.model.CenterDoubleTapAction
import com.example.model.GestureCustomizationConfig
import com.example.model.HorizontalScrubSensitivity
import com.example.model.HudAutoHideDelay
import com.example.model.IndicatorSideLayout
import com.example.model.LongPressAction
import com.example.model.SingleTapAction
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
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.contrastContentColor
import kotlin.math.roundToInt

@Composable
fun ControlsAndGesturesRightDrawer(
    config: GestureCustomizationConfig,
    onUpdateConfig: ((GestureCustomizationConfig) -> GestureCustomizationConfig) -> Unit,
    onClose: () -> Unit
) {
    OnyxPlayerSideDrawer(
        title = "Controls & Gestures",
        onDismiss = onClose,
        modifier = Modifier.testTag("controls_gestures_drawer")
    ) {
        GestureCustomizationContent(
            config = config,
            onUpdateConfig = onUpdateConfig,
            isCinemaSideDrawer = true
        )
    }
}

@Composable
fun ControlsAndGesturesDialog(
    config: GestureCustomizationConfig,
    onUpdateConfig: ((GestureCustomizationConfig) -> GestureCustomizationConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .height(600.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(if (onyxTheme.isLightTheme) onyxTheme.modalSurfaceColor else NocturneGlassStrong)
                .border(1.dp, if (onyxTheme.isLightTheme) onyxTheme.glassBorderColor else NocturneBorderHighlight, RoundedCornerShape(26.dp))
                .padding(20.dp)
                .testTag("controls_gestures_dialog")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.TouchApp, contentDescription = null, tint = NocturneCyan)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Controls & Gestures Hub",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        color = TextPrimary
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = NocturneBorder)
            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GestureCustomizationContent(
                    config = config,
                    onUpdateConfig = onUpdateConfig
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GestureCustomizationContent(
    config: GestureCustomizationConfig,
    onUpdateConfig: ((GestureCustomizationConfig) -> GestureCustomizationConfig) -> Unit,
    isCinemaSideDrawer: Boolean = false
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isLight = !isCinemaSideDrawer && onyxTheme.isLightTheme
    val drawerAccent = onyxTheme.cinemaSafeAccent
    // Point 1B: Luminance-safe Light Mode pill tokens (strictly gated to Light Mode; Dark/AMOLED unchanged)
    val lightSelectedBg = if (onyxTheme.accentOption == AccentThemeOption.OBSIDIAN_MONOCHROME) {
        Color(0xFF14171F)
    } else {
        onyxTheme.accentColor
    }
    val lightSelectedFg = contrastContentColor(lightSelectedBg)
    val lightUnselectedBg = Color(0xFFEBF0F7)
    val lightUnselectedBorder = Color(0x1A111318)
    val lightUnselectedFg = Color(0xFF14171F)

    val darkUnselectedBg = NocturneCardElevated
    val darkSelectedBorder = NocturneCyan
    val darkUnselectedBorder = NocturneBorder
    val darkPillText = TextPrimary

    val pillBg: (Boolean) -> Color = { active ->
        when {
            isCinemaSideDrawer -> if (active) drawerAccent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.07f)
            isLight -> if (active) lightSelectedBg else lightUnselectedBg
            else -> if (active) NocturneViolet else darkUnselectedBg
        }
    }
    val pillBorder: (Boolean) -> Color = { active ->
        when {
            isCinemaSideDrawer -> if (active) drawerAccent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.14f)
            isLight -> if (active) lightSelectedBg else lightUnselectedBorder
            else -> if (active) darkSelectedBorder else darkUnselectedBorder
        }
    }
    val pillText: (Boolean) -> Color = { active ->
        when {
            isCinemaSideDrawer -> if (active) Color.White else Color.White.copy(alpha = 0.84f)
            isLight -> if (active) lightSelectedFg else lightUnselectedFg
            else -> darkPillText
        }
    }
    val sectionContainerModifier: Modifier = if (isCinemaSideDrawer) {
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NocturneCard)
            .padding(12.dp)
    }
    val subtitleTextColor = if (isCinemaSideDrawer) Color.White.copy(alpha = 0.62f) else TextSecondary

    // 1. QUICK-TAP CUSTOMIZATION
    SectionTitle("1. QUICK-TAP CUSTOMIZATION", isCinemaSideDrawer = isCinemaSideDrawer)
    Column(modifier = sectionContainerModifier) {
        Text("Double-Tap Skip Interval", fontSize = 12.sp, color = subtitleTextColor)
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
        Text("Double-Tap Center Action", fontSize = 12.sp, color = TextSecondary)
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
                    Text(act.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = pillText(active))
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
        Text("Single-Tap Screen Action", fontSize = 12.sp, color = TextSecondary)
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
                    Text(act.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = pillText(active))
                }
            }
        }
    }

    // 2. LONG-PRESS CUSTOMIZATION
    if (isCinemaSideDrawer) {
        HorizontalDivider(color = Color.White.copy(alpha = 0.10f), thickness = 0.6.dp)
    }
    SectionTitle("2. LONG-PRESS CUSTOMIZATION", isCinemaSideDrawer = isCinemaSideDrawer)
    Column(modifier = sectionContainerModifier) {
        Text("Long-Press Action", fontSize = 12.sp, color = subtitleTextColor)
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
                    Text(act.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = pillText(active))
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text("Long-Press Speed Multiplier", fontSize = 12.sp, color = TextSecondary)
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
                        .background(
                            if (isCinemaSideDrawer || isLight) pillBg(active)
                            else if (active) NocturneAmber.copy(alpha = 0.25f) else NocturneCardElevated
                        )
                        .border(
                            1.dp,
                            if (isCinemaSideDrawer || isLight) pillBorder(active)
                            else if (active) NocturneAmber else NocturneBorder,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onUpdateConfig { it.copy(longPressSpeedMultiplier = mult) } }
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text = "${mult}x",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = if (isCinemaSideDrawer || isLight) pillText(active) else if (active) NocturneAmber else TextPrimary
                    )
                }
            }
        }
    }

    // 3. SWIPE GESTURE TUNING
    if (isCinemaSideDrawer) {
        HorizontalDivider(color = Color.White.copy(alpha = 0.10f), thickness = 0.6.dp)
    }
    SectionTitle("3. SWIPE GESTURE TUNING", isCinemaSideDrawer = isCinemaSideDrawer)
    Column(modifier = sectionContainerModifier) {
        Text("Indicator Side Layout", fontSize = 12.sp, color = subtitleTextColor)
        Spacer(modifier = Modifier.height(6.dp))
        IndicatorSideLayout.entries.forEach { layout ->
            val active = config.indicatorSideLayout == layout
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isCinemaSideDrawer || isLight) pillBg(active)
                        else if (active) NocturneViolet.copy(alpha = 0.22f) else NocturneCardElevated
                    )
                    .border(1.dp, pillBorder(active), RoundedCornerShape(10.dp))
                    .clickable { onUpdateConfig { it.copy(indicatorSideLayout = layout) } }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = layout.label,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = pillText(active)
                )
                Text(
                    text = layout.subtitle,
                    fontSize = 10.sp,
                    color = if (isLight && active) lightSelectedFg.copy(alpha = 0.80f) else subtitleTextColor
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Swipe Sensitivity", fontSize = 12.sp, color = subtitleTextColor)
            Text(
                text = "${config.swipeSensitivityPercent}%",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                color = if (isCinemaSideDrawer) drawerAccent else NocturneCyan
            )
        }
        Slider(
            value = config.swipeSensitivityPercent.toFloat(),
            onValueChange = { s -> onUpdateConfig { it.copy(swipeSensitivityPercent = s.roundToInt()) } },
            valueRange = 50f..200f,
            colors = when {
                isCinemaSideDrawer -> SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = drawerAccent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.20f)
                )
                isLight -> SliderDefaults.colors(
                    thumbColor = lightSelectedBg,
                    activeTrackColor = lightSelectedBg,
                    inactiveTrackColor = Color(0xFFC2C9D6)
                )
                else -> SliderDefaults.colors(thumbColor = NocturneCyan, activeTrackColor = NocturneViolet)
            }
        )

        Text("Horizontal Scrubbing Sensitivity", fontSize = 12.sp, color = subtitleTextColor)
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
                    Text(scrub.label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = pillText(active))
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

    // 4. HUD & LOCK PREFERENCES
    if (isCinemaSideDrawer) {
        HorizontalDivider(color = Color.White.copy(alpha = 0.10f), thickness = 0.6.dp)
    }
    SectionTitle("4. HUD & LOCK PREFERENCES", isCinemaSideDrawer = isCinemaSideDrawer)
    Column(modifier = sectionContainerModifier) {
        Text("HUD Auto-Hide Delay", fontSize = 12.sp, color = subtitleTextColor)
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
private fun SectionTitle(
    text: String,
    isCinemaSideDrawer: Boolean = false
) {
    Text(
        text = text,
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = if (isCinemaSideDrawer) FontWeight.SemiBold else FontWeight.Bold,
        fontSize = if (isCinemaSideDrawer) 10.5.sp else 11.sp,
        letterSpacing = if (isCinemaSideDrawer) 0.8.sp else 0.sp,
        color = if (isCinemaSideDrawer) Color.White.copy(alpha = 0.54f) else NocturneCyan
    )
}

@Composable
private fun ToggleSettingRow(
    label: String,
    checked: Boolean,
    testTag: String? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(vertical = 2.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        OnyxSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
