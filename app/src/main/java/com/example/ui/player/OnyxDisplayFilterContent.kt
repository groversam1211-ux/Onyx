package com.example.ui.player

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.VideoDisplaySettings
import com.example.ui.components.OnyxSwitch
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Borderless, airy Display & Color Filter menu rendered directly over Onyx's shared transparent
 * right-side scrim ([PlayerFloatingSideTile]). Uses sleek custom horizontal sliders matching
 * `Equalizer`'s boost bars so all 4 color controls fit cleanly without clipping in landscape.
 */
@Composable
fun OnyxDisplayFilterContent(
    settings: VideoDisplaySettings,
    onUpdate: ((VideoDisplaySettings) -> VideoDisplaySettings) -> Unit,
    onResetColors: () -> Unit,
    onClose: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT

    val brightnessRounded = settings.brightnessOffset.roundToInt()
    val brightnessText = if (brightnessRounded >= 0) "+$brightnessRounded" else "$brightnessRounded"
    val contrastText = "${settings.contrastPercent.roundToInt()}%"
    val saturationText = "${settings.saturationPercent.roundToInt()}%"
    val warmthText = "${settings.warmthTint.roundToInt()}%"

    PlayerFloatingSideTile(
        title = "Display & Color",
        onClose = onClose,
        useLazyContainer = true,
        headerTrailingContent = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.25f),
                        shape = CircleShape
                    )
                    .clickable { onResetColors() }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("reset_colors_button")
            ) {
                Text(
                    text = "Reset",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false
                )
            }
        },
        modifier = Modifier.testTag("display_settings_drawer")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        ) {
            // 1. All 4 Color Calibration Sliders (fit cleanly above the fold in landscape)
            Column(
                verticalArrangement = Arrangement.spacedBy(if (isPortrait) 14.dp else 10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OnyxDisplayFilterSlider(
                    label = "Brightness",
                    valueText = brightnessText,
                    value = settings.brightnessOffset,
                    minValue = -50f,
                    maxValue = 50f,
                    defaultValue = 0f,
                    fillFromCenter = true,
                    onValueChange = { v -> onUpdate { it.copy(brightnessOffset = v) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("display_brightness_slider")
                )

                OnyxDisplayFilterSlider(
                    label = "Contrast",
                    valueText = contrastText,
                    value = settings.contrastPercent,
                    minValue = 50f,
                    maxValue = 150f,
                    defaultValue = 100f,
                    fillFromCenter = false,
                    onValueChange = { v -> onUpdate { it.copy(contrastPercent = v) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("display_contrast_slider")
                )

                OnyxDisplayFilterSlider(
                    label = "Saturation",
                    valueText = saturationText,
                    value = settings.saturationPercent,
                    minValue = 0f,
                    maxValue = 200f,
                    defaultValue = 100f,
                    fillFromCenter = false,
                    onValueChange = { v -> onUpdate { it.copy(saturationPercent = v) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("display_saturation_slider")
                )

                OnyxDisplayFilterSlider(
                    label = "Warmth / Night Tint",
                    valueText = warmthText,
                    value = settings.warmthTint,
                    minValue = 0f,
                    maxValue = 100f,
                    defaultValue = 0f,
                    fillFromCenter = false,
                    onValueChange = { v -> onUpdate { it.copy(warmthTint = v) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("display_warmth_slider")
                )
            }

            HorizontalDivider(
                color = Color.White.copy(alpha = 0.12f),
                thickness = 0.5.dp,
                modifier = Modifier.padding(vertical = 14.dp)
            )

            // 2. Borderless Video Geometry controls
            Text(
                text = "VIDEO GEOMETRY",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 1.1.sp,
                color = Color.White.copy(alpha = 0.50f)
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    text = "Mirror Horizontally",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = Color.White
                )
                OnyxSwitch(
                    checked = settings.mirrorHorizontally,
                    onCheckedChange = { m -> onUpdate { it.copy(mirrorHorizontally = m) } }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Rotate Canvas",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.85f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(0, 90, 180, 270).forEach { deg ->
                    val selected = settings.canvasRotationDeg == deg
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (selected) Color.White else Color.White.copy(alpha = 0.08f))
                            .border(
                                width = 1.dp,
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                shape = CircleShape
                            )
                            .clickable { onUpdate { it.copy(canvasRotationDeg = deg) } }
                            .padding(vertical = 6.dp)
                    ) {
                        Text(
                            text = "${deg}°",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp,
                            color = if (selected) Color(0xFF0A0B0E) else Color.White.copy(alpha = 0.90f)
                        )
                    }
                }
            }

            HorizontalDivider(
                color = Color.White.copy(alpha = 0.12f),
                thickness = 0.5.dp,
                modifier = Modifier.padding(vertical = 14.dp)
            )

            // 3. Borderless HUD Telemetry Visibility controls
            Text(
                text = "HUD TELEMETRY",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 1.1.sp,
                color = Color.White.copy(alpha = 0.50f)
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    text = "Battery % & Local Clock",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = Color.White
                )
                OnyxSwitch(
                    checked = settings.showBatteryAndClock,
                    onCheckedChange = { b -> onUpdate { it.copy(showBatteryAndClock = b) } }
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    text = "Remaining Time on Timeline",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = Color.White
                )
                OnyxSwitch(
                    checked = settings.showRemainingTimeOnTimeline,
                    onCheckedChange = { r -> onUpdate { it.copy(showRemainingTimeOnTimeline = r) } }
                )
            }
        }
    }
}

@Composable
private fun OnyxDisplayFilterSlider(
    label: String,
    valueText: String,
    value: Float,
    minValue: Float,
    maxValue: Float,
    defaultValue: Float,
    fillFromCenter: Boolean,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val currentValue by rememberUpdatedState(value)
    val onChange by rememberUpdatedState(onValueChange)
    var isDragging by remember { mutableStateOf(false) }

    val thumbRadiusPx = with(density) { 6.5.dp.toPx() }
    val endInsetPx = with(density) { 8.dp.toPx() }

    val span = (maxValue - minValue).coerceAtLeast(1f)
    val fraction = ((value - minValue) / span).coerceIn(0f, 1f)
    val defaultFraction = ((defaultValue - minValue) / span).coerceIn(0f, 1f)

    Column(modifier = modifier) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.dp)
        ) {
            Text(
                text = label,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = valueText,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = Color.White,
                maxLines = 1,
                softWrap = false
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .pointerInput(label, minValue, maxValue) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        isDragging = true

                        var lastEmitted = currentValue.roundToInt()
                        val defaultInt = defaultValue.roundToInt()

                        fun xToValue(x: Float): Int {
                            val left = endInsetPx
                            val right = (size.width.toFloat() - endInsetPx).coerceAtLeast(left + 1f)
                            val frac = ((x - left) / (right - left)).coerceIn(0f, 1f)
                            val raw = minValue + frac * span
                            return raw.roundToInt().coerceIn(minValue.roundToInt(), maxValue.roundToInt())
                        }

                        fun dispatchValue(nextInt: Int) {
                            if (nextInt != lastEmitted) {
                                val crossedDefault = (lastEmitted < defaultInt && nextInt >= defaultInt) ||
                                    (lastEmitted > defaultInt && nextInt <= defaultInt)
                                if (crossedDefault && defaultInt in (minValue.roundToInt() + 1) until maxValue.roundToInt()) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                lastEmitted = nextInt
                                onChange(nextInt.toFloat())
                            }
                        }

                        dispatchValue(xToValue(down.position.x))

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) {
                                    change?.consume()
                                    break
                                }
                                change.consume()
                                dispatchValue(xToValue(change.position.x))
                            }
                        } finally {
                            isDragging = false
                        }
                    }
                }
        ) {
            val centerY = size.height * 0.5f
            val trackLeft = endInsetPx
            val trackRight = (size.width - endInsetPx).coerceAtLeast(trackLeft + 1f)
            val trackLen = trackRight - trackLeft
            val thumbX = trackLeft + fraction * trackLen
            val originX = if (fillFromCenter) trackLeft + defaultFraction * trackLen else trackLeft
            val railStroke = 3.5.dp.toPx()

            // Translucent horizontal rail
            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(trackLeft, centerY),
                end = Offset(trackRight, centerY),
                strokeWidth = railStroke,
                cap = StrokeCap.Round
            )

            // Subtle neutral center/default marker tick for mid-range defaults (0 for Brightness, 100% for Contrast/Saturation)
            if (defaultFraction > 0.05f && defaultFraction < 0.95f) {
                val markerX = trackLeft + defaultFraction * trackLen
                val tickHalf = 4.dp.toPx()
                drawLine(
                    color = Color.White.copy(alpha = 0.28f),
                    start = Offset(markerX, centerY - tickHalf),
                    end = Offset(markerX, centerY + tickHalf),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Crisp white active fill (from center for signed values, from left for 0%..100%+ values)
            if (abs(thumbX - originX) > 0.5f) {
                drawLine(
                    color = Color.White,
                    start = Offset(originX, centerY),
                    end = Offset(thumbX, centerY),
                    strokeWidth = railStroke,
                    cap = StrokeCap.Round
                )
            }

            // Tactile halo while dragging
            val activeThumbRadius = if (isDragging) thumbRadiusPx * 1.18f else thumbRadiusPx
            if (isDragging) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.22f),
                    radius = activeThumbRadius + 4.dp.toPx(),
                    center = Offset(thumbX, centerY)
                )
            }

            // Subtle dark rim so the white thumb stays crisp over bright video frames
            drawCircle(
                color = Color.Black.copy(alpha = 0.35f),
                radius = activeThumbRadius + 1.dp.toPx(),
                center = Offset(thumbX, centerY)
            )

            // Crisp circular white thumb
            drawCircle(
                color = Color.White,
                radius = activeThumbRadius,
                center = Offset(thumbX, centerY)
            )
        }
    }
}
