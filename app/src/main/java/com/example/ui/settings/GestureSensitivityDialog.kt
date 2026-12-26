package com.example.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.R
import com.example.model.GestureCustomizationConfig
import com.example.ui.components.OnyxAutoHideScrollStateSync
import com.example.ui.components.OnyxAutoSizeText
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.contrastContentColor
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Dedicated Gesture Sensitivity Sub-Page inside Settings -> Player & Gestures.
 * Live-persisted in SharedPreferences and immediately active inside CrossScreenGestureLayer.
 */
@Composable
fun GestureSensitivitySubScreen(
    config: GestureCustomizationConfig,
    accentColor: Color,
    isSyncEnabled: Boolean = true,
    onUpdateConfig: ((GestureCustomizationConfig) -> GestureCustomizationConfig) -> Unit
) {
    val listState = rememberLazyListState()
    OnyxAutoHideScrollStateSync(listState = listState, enabled = isSyncEnabled)
    LazyColumn(
        state = listState,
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
 * Dialog wrapper reusing the exact same 6 gesture sensitivity controls inside the unified Settings modal shell.
 */
@Composable
fun GestureSensitivityDialog(
    config: GestureCustomizationConfig,
    accentColor: Color,
    onUpdateConfig: ((GestureCustomizationConfig) -> GestureCustomizationConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    OnyxSettingsModalDialog(
        title = stringResource(R.string.search_item_player_gesture_sensitivity_title),
        subtitle = stringResource(R.string.gs_subtitle),
        icon = Icons.Rounded.Tune,
        iconTint = accentColor,
        onDismiss = onDismiss,
        dialogTestTag = "gesture_sensitivity_dialog",
        closeButtonTestTag = "gesture_sensitivity_close_button",
        doneButtonText = stringResource(R.string.action_done),
        doneButtonTestTag = "gesture_sensitivity_done_button",
        doneButtonColor = accentColor,
        maxWidth = 480.dp,
        maxHeightCap = 690.dp,
        headerTrailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(onyxTheme.glassSurfaceColor)
                    .border(
                        width = onyxTheme.glassBorderWidth.coerceAtMost(0.9.dp),
                        color = onyxTheme.glassBorderColor,
                        shape = CircleShape
                    )
                    .clickable {
                        onUpdateConfig {
                            it.copy(
                                horizontalSeekSensitivity = 1.0f,
                                volumeSwipeSensitivity = 1.0f,
                                brightnessSwipeSensitivity = 1.0f,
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
                    contentDescription = stringResource(R.string.gs_reset_cd),
                    tint = onyxTheme.primaryTextColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = stringResource(R.string.action_reset),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = onyxTheme.primaryTextColor
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            GestureSensitivityControlsBody(
                config = config,
                accentColor = accentColor,
                onUpdateConfig = onUpdateConfig
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun GestureSensitivityControlsBody(
    config: GestureCustomizationConfig,
    accentColor: Color,
    onUpdateConfig: ((GestureCustomizationConfig) -> GestureCustomizationConfig) -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val selectedFg = contrastContentColor(accentColor)

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        // 1. Horizontal Swipe Seek Sensitivity: 0.5x .. 2.5x multiplier over Horizontal Swipe Range (45s / 90s / 180s)
        val hSeek = config.horizontalSeekSensitivity.coerceIn(0.5f, 2.5f)
        val baseSwipeSec = config.horizontalScrubSensitivity.fullSwipeDurationMs / 1000f
        val formatSwipeSec: (Float) -> String = { rawSec ->
            val rounded = rawSec.roundToInt()
            String.format(Locale.US, "±%d:%02d", rounded / 60, rounded % 60)
        }
        val fullSwipeFormatted = formatSwipeSec(baseSwipeSec * hSeek)
        val leftSwipeFormatted = formatSwipeSec(baseSwipeSec * 0.5f)
        val rightSwipeFormatted = formatSwipeSec(baseSwipeSec * 2.5f)

        SensitivitySliderBlock(
            title = stringResource(R.string.gs_horiz_seek_title),
            subtitle = stringResource(R.string.gs_horiz_seek_desc),
            badgeText = String.format(Locale.US, "%.1fx • %s", hSeek, fullSwipeFormatted),
            value = hSeek,
            valueRange = 0.5f..2.5f,
            leftLabel = "0.5x ($leftSwipeFormatted)",
            rightLabel = "2.5x ($rightSwipeFormatted)",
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
            title = stringResource(R.string.gs_volume_title),
            subtitle = stringResource(R.string.gs_volume_desc),
            badgeText = String.format(Locale.US, "%.1fx", volSens),
            value = volSens,
            valueRange = 0.5f..2.5f,
            leftLabel = stringResource(R.string.gs_scale_fine_left),
            rightLabel = stringResource(R.string.gs_scale_fast_right),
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
            title = stringResource(R.string.gs_brightness_title),
            subtitle = stringResource(R.string.gs_brightness_desc),
            badgeText = String.format(Locale.US, "%.1fx", brightSens),
            value = brightSens,
            valueRange = 0.5f..2.5f,
            leftLabel = stringResource(R.string.gs_scale_fine_left),
            rightLabel = stringResource(R.string.gs_scale_fast_right),
            accentColor = accentColor,
            testTag = "slider_brightness_swipe_sensitivity",
            onValueChange = { raw ->
                val snapped = ((raw * 10f).roundToInt() / 10f).coerceIn(0.5f, 2.5f)
                onUpdateConfig { it.copy(brightnessSwipeSensitivity = snapped) }
            }
        )

        // 4. Pinch-to-Zoom Sensitivity: 0.5x .. 2.0x, step 0.1x, default 1.0x
        val pinchSens = config.pinchZoomSensitivity.coerceIn(0.5f, 2.0f)
        SensitivitySliderBlock(
            title = stringResource(R.string.gs_pinch_zoom_title),
            subtitle = stringResource(R.string.gs_pinch_zoom_desc),
            badgeText = String.format(Locale.US, "%.1fx", pinchSens),
            value = pinchSens,
            valueRange = 0.5f..2.0f,
            leftLabel = stringResource(R.string.gs_scale_gentle_left),
            rightLabel = stringResource(R.string.gs_scale_snappy_right),
            accentColor = accentColor,
            testTag = "slider_pinch_zoom_sensitivity",
            onValueChange = { raw ->
                val snapped = ((raw * 10f).roundToInt() / 10f).coerceIn(0.5f, 2.0f)
                onUpdateConfig { it.copy(pinchZoomSensitivity = snapped) }
            }
        )

        // 5. Menu Swipe-to-Close Sensitivity: 0.5x .. 2.0x, step 0.1x, default 1.0x
        val menuDismissSens = config.menuDismissSensitivity.coerceIn(0.5f, 2.0f)
        SensitivitySliderBlock(
            title = stringResource(R.string.gs_menu_dismiss_title),
            subtitle = stringResource(R.string.gs_menu_dismiss_desc),
            badgeText = String.format(Locale.US, "%.1fx", menuDismissSens),
            value = menuDismissSens,
            valueRange = 0.5f..2.0f,
            leftLabel = stringResource(R.string.gs_scale_firm_left),
            rightLabel = stringResource(R.string.gs_scale_light_right),
            accentColor = accentColor,
            testTag = "slider_menu_dismiss_sensitivity",
            onValueChange = { raw ->
                val snapped = ((raw * 10f).roundToInt() / 10f).coerceIn(0.5f, 2.0f)
                onUpdateConfig { it.copy(menuDismissSensitivity = snapped) }
            }
        )

        // 6. Edge Swipe Dead-Zone: Narrow (16dp), Standard (28dp), Wide (44dp) — default Standard (28dp)
        val deadZoneOptions = listOf(
            16 to stringResource(R.string.gs_edge_narrow),
            28 to stringResource(R.string.gs_edge_standard),
            44 to stringResource(R.string.gs_edge_wide)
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
                        text = stringResource(R.string.gs_edge_dead_zone_title),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = onyxTheme.primaryTextColor
                    )
                    Text(
                        text = stringResource(R.string.gs_edge_dead_zone_desc),
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        color = onyxTheme.secondaryTextColor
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
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                deadZoneOptions.forEach { (dpVal, label) ->
                    val selected = config.edgeSwipeDeadZoneDp == dpVal
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(if (selected) accentColor else onyxTheme.glassSurfaceColor)
                            .border(
                                width = 1.dp,
                                color = if (selected) accentColor else onyxTheme.glassBorderColor,
                                shape = CircleShape
                            )
                            .clickable {
                                onUpdateConfig { it.copy(edgeSwipeDeadZoneDp = dpVal) }
                            }
                            .padding(horizontal = 8.dp, vertical = 9.dp)
                            .testTag("chip_edge_dead_zone_${dpVal}dp")
                    ) {
                        OnyxAutoSizeText(
                            text = label,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxFontSize = 12.sp,
                            minFontSize = 9.5.sp,
                            maxLines = 1,
                            softWrap = false,
                            color = if (selected) selectedFg else onyxTheme.primaryTextColor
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
                    color = onyxTheme.primaryTextColor
                )
                Text(
                    text = subtitle,
                    fontFamily = InterFontFamily,
                    fontSize = 11.sp,
                    color = onyxTheme.secondaryTextColor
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
                inactiveTrackColor = onyxTheme.secondaryTextColor.copy(alpha = 0.28f)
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
                color = onyxTheme.secondaryTextColor
            )
            Text(
                text = rightLabel,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                color = onyxTheme.secondaryTextColor
            )
        }
    }
}
