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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CenterDoubleTapAction
import com.example.model.GestureBarSize
import com.example.model.GestureCustomizationConfig
import com.example.model.HorizontalScrubSensitivity
import com.example.model.HudAutoHideDelay
import com.example.model.IndicatorSideLayout
import com.example.model.LongPressAction
import com.example.model.SingleTapAction
import com.example.ui.components.OnyxAutoSizeText
import com.example.ui.components.OnyxSwitch
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlin.math.abs

/**
 * Borderless, airy Controls & Gestures drawer rendered directly over Onyx's shared transparent
 * right-side scrim ([PlayerFloatingSideTile]), matching the clean monochrome aesthetic of
 * `Subtitle` and `Equalizer` with translucent outlined pills, subtle section hairlines, and
 * zero opaque card wrappers.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnyxControlsGesturesContent(
    config: GestureCustomizationConfig,
    onUpdateConfig: ((GestureCustomizationConfig) -> GestureCustomizationConfig) -> Unit,
    onClose: () -> Unit
) {
    PlayerFloatingSideTile(
        title = stringResource(R.string.tool_controls_gestures),
        onClose = onClose,
        useLazyContainer = true,
        modifier = Modifier.testTag("controls_gestures_drawer")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 14.dp)
        ) {
            // 1. QUICK-TAP CUSTOMIZATION
            GesturesSectionHeading(stringResource(R.string.gesture_section_quick_tap))

            GesturesSubLabel(stringResource(R.string.gesture_double_tap_skip))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(5, 10, 15, 20, 30).forEach { sec ->
                    val active = config.doubleTapSkipSec == sec
                    GesturesOptionPill(
                        text = "${sec}s",
                        selected = active,
                        monospace = true,
                        onClick = { onUpdateConfig { it.copy(doubleTapSkipSec = sec) } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("skip_interval_${sec}s")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            GesturesSubLabel(stringResource(R.string.gesture_double_tap_center))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CenterDoubleTapAction.entries.forEach { act ->
                    GesturesOptionPill(
                        text = act.localizedLabel(),
                        selected = config.centerDoubleTapAction == act,
                        onClick = { onUpdateConfig { it.copy(centerDoubleTapAction = act) } }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            GesturesToggleRow(
                label = stringResource(R.string.gesture_double_tap_seek),
                checked = config.doubleTapLeftRightSeekEnabled,
                onCheckedChange = { v -> onUpdateConfig { it.copy(doubleTapLeftRightSeekEnabled = v) } }
            )

            Spacer(modifier = Modifier.height(10.dp))
            GesturesSubLabel(stringResource(R.string.gesture_single_tap_action))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SingleTapAction.entries.forEach { act ->
                    GesturesOptionPill(
                        text = act.localizedLabel(),
                        selected = config.singleTapAction == act,
                        onClick = { onUpdateConfig { it.copy(singleTapAction = act) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            GesturesSectionDivider()

            // 2. LONG-PRESS CUSTOMIZATION
            GesturesSectionHeading(stringResource(R.string.gesture_section_long_press))

            GesturesSubLabel(stringResource(R.string.gesture_long_press_action))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LongPressAction.entries.forEach { act ->
                    GesturesOptionPill(
                        text = act.localizedLabel(),
                        selected = config.longPressAction == act,
                        onClick = { onUpdateConfig { it.copy(longPressAction = act) } }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            GesturesSubLabel(stringResource(R.string.gesture_long_press_speed))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(1.5f, 2.0f, 2.5f, 3.0f, 4.0f).forEach { mult ->
                    val active = abs(config.longPressSpeedMultiplier - mult) < 0.05f
                    GesturesOptionPill(
                        text = "${mult}x",
                        selected = active,
                        monospace = true,
                        onClick = { onUpdateConfig { it.copy(longPressSpeedMultiplier = mult) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            GesturesSectionDivider()

            // 3. SWIPE GESTURE TUNING
            GesturesSectionHeading(stringResource(R.string.gesture_section_swipe_tuning))

            GesturesSubLabel(stringResource(R.string.gesture_indicator_side))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                IndicatorSideLayout.entries.forEach { layout ->
                    val active = config.indicatorSideLayout == layout
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (active) Color.White
                                else Color.White.copy(alpha = 0.08f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (active) Color.White else Color.White.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onUpdateConfig { it.copy(indicatorSideLayout = layout) } }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = layout.localizedLabel(),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = if (active) Color(0xFF0A0B0E) else Color.White
                        )
                        Text(
                            text = layout.localizedSubtitle(),
                            fontFamily = SpaceGroteskFontFamily,
                            fontSize = 11.sp,
                            color = if (active) Color(0xFF0A0B0E).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.58f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            GesturesSubLabel(stringResource(R.string.player_gesture_bar_size_title))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("drawer_gesture_bar_size")
            ) {
                GestureBarSize.entries.forEach { barSize ->
                    val active = config.gestureBarSize == barSize
                    GesturesOptionPill(
                        text = barSize.localizedLabel(),
                        selected = active,
                        onClick = { onUpdateConfig { it.copy(gestureBarSize = barSize) } },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("drawer_gesture_bar_size_${barSize.name.lowercase(java.util.Locale.ROOT)}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            GesturesSubLabel(stringResource(R.string.gesture_horizontal_swipe_range))
            Text(
                text = stringResource(R.string.gesture_horiz_swipe_fine_desc),
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 10.5.sp,
                color = Color.White.copy(alpha = 0.54f),
                modifier = Modifier.padding(bottom = 6.dp)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                HorizontalScrubSensitivity.entries.forEach { scrub ->
                    GesturesOptionPill(
                        text = scrub.localizedLabel(),
                        selected = config.horizontalScrubSensitivity == scrub,
                        onClick = { onUpdateConfig { it.copy(horizontalScrubSensitivity = scrub) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            GesturesToggleRow(
                label = stringResource(R.string.gesture_volume_swipe),
                checked = config.volumeSwipeEnabled,
                onCheckedChange = { v -> onUpdateConfig { it.copy(volumeSwipeEnabled = v) } }
            )
            GesturesToggleRow(
                label = stringResource(R.string.gesture_brightness_swipe),
                checked = config.brightnessSwipeEnabled,
                onCheckedChange = { v -> onUpdateConfig { it.copy(brightnessSwipeEnabled = v) } }
            )
            GesturesToggleRow(
                label = stringResource(R.string.gesture_horizontal_seek),
                checked = config.horizontalSeekEnabled,
                onCheckedChange = { v -> onUpdateConfig { it.copy(horizontalSeekEnabled = v) } }
            )
            GesturesToggleRow(
                label = stringResource(R.string.gesture_pinch_zoom),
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
            GesturesToggleRow(
                label = stringResource(R.string.gesture_zoom_pan),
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

            GesturesSectionDivider()

            // 4. HUD & LOCK PREFERENCES
            GesturesSectionHeading(stringResource(R.string.gesture_section_hud_lock_prefs))

            GesturesSubLabel(stringResource(R.string.gesture_hud_auto_hide))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                HudAutoHideDelay.entries.forEach { delayOpt ->
                    GesturesOptionPill(
                        text = delayOpt.localizedLabel(),
                        selected = config.hudAutoHideDelay == delayOpt,
                        monospace = true,
                        onClick = { onUpdateConfig { it.copy(hudAutoHideDelay = delayOpt) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            GesturesToggleRow(
                label = stringResource(R.string.gesture_double_tap_back_exit),
                checked = config.doubleTapBackToExit,
                onCheckedChange = { v -> onUpdateConfig { it.copy(doubleTapBackToExit = v) } }
            )
        }
    }
}

@Composable
private fun GesturesSectionHeading(text: String) {
    Text(
        text = text,
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        letterSpacing = 1.0.sp,
        color = Color.White.copy(alpha = 0.55f),
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun GesturesSubLabel(text: String) {
    Text(
        text = text,
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        color = Color.White.copy(alpha = 0.72f),
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@Composable
private fun GesturesSectionDivider() {
    HorizontalDivider(
        color = Color.White.copy(alpha = 0.12f),
        thickness = 0.5.dp,
        modifier = Modifier.padding(vertical = 14.dp)
    )
}

@Composable
private fun GesturesOptionPill(
    text: String,
    selected: Boolean,
    monospace: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (selected) Color.White else Color.White.copy(alpha = 0.08f)
    val borderColor = if (selected) Color.White else Color.White.copy(alpha = 0.22f)
    val textColor = if (selected) Color(0xFF0A0B0E) else Color.White.copy(alpha = 0.90f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(CircleShape)
            .background(bgColor)
            .border(width = 1.dp, color = borderColor, shape = CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        OnyxAutoSizeText(
            text = text,
            fontFamily = if (monospace) JetBrainsMonoFontFamily else SpaceGroteskFontFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxFontSize = 11.sp,
            minFontSize = 9.5.sp,
            color = textColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun GesturesToggleRow(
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
            .padding(vertical = 5.dp)
    ) {
        Text(
            text = label,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            color = Color.White,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        OnyxSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
