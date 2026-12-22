package com.example.ui.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.layout.width
import com.example.ui.components.OnyxSwitch
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlin.math.abs
import kotlin.math.roundToInt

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
        title = "Controls & Gestures",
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
            GesturesSectionHeading("1. QUICK-TAP CUSTOMIZATION")

            GesturesSubLabel("Double-Tap Skip Interval")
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
            GesturesSubLabel("Double-Tap Center Action")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CenterDoubleTapAction.entries.forEach { act ->
                    GesturesOptionPill(
                        text = act.label,
                        selected = config.centerDoubleTapAction == act,
                        onClick = { onUpdateConfig { it.copy(centerDoubleTapAction = act) } }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            GesturesToggleRow(
                label = "Double-Tap Left/Right Seek",
                checked = config.doubleTapLeftRightSeekEnabled,
                onCheckedChange = { v -> onUpdateConfig { it.copy(doubleTapLeftRightSeekEnabled = v) } }
            )

            Spacer(modifier = Modifier.height(10.dp))
            GesturesSubLabel("Single-Tap Screen Action")
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SingleTapAction.entries.forEach { act ->
                    GesturesOptionPill(
                        text = act.label,
                        selected = config.singleTapAction == act,
                        onClick = { onUpdateConfig { it.copy(singleTapAction = act) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            GesturesSectionDivider()

            // 2. LONG-PRESS CUSTOMIZATION
            GesturesSectionHeading("2. LONG-PRESS CUSTOMIZATION")

            GesturesSubLabel("Long-Press Action")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LongPressAction.entries.forEach { act ->
                    GesturesOptionPill(
                        text = act.label,
                        selected = config.longPressAction == act,
                        onClick = { onUpdateConfig { it.copy(longPressAction = act) } }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            GesturesSubLabel("Long-Press Speed Multiplier")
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
            GesturesSectionHeading("3. SWIPE GESTURE TUNING")

            GesturesSubLabel("Indicator Side Layout")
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
                            text = layout.label,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = if (active) Color(0xFF0A0B0E) else Color.White
                        )
                        Text(
                            text = layout.subtitle,
                            fontFamily = SpaceGroteskFontFamily,
                            fontSize = 11.sp,
                            color = if (active) Color(0xFF0A0B0E).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.58f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            GesturesSubLabel("Volume & Brightness Bar Size")
            GestureBarSizeSegmentedSelector(
                selectedSize = config.volumeBrightnessBarSize,
                onSelectSize = { size ->
                    onUpdateConfig { it.copy(volumeBrightnessBarSize = size) }
                },
                containerColor = Color.White.copy(alpha = 0.08f),
                borderColor = Color.White.copy(alpha = 0.18f),
                activePillColor = Color.White,
                activeTextColor = Color(0xFF0A0B0E),
                inactiveTextColor = Color.White.copy(alpha = 0.86f),
                fontFamily = SpaceGroteskFontFamily
            )

            Spacer(modifier = Modifier.height(12.dp))
            GesturesSensitivitySlider(
                label = "Swipe Sensitivity",
                percent = config.swipeSensitivityPercent,
                onPercentChange = { nextPct ->
                    onUpdateConfig { it.copy(swipeSensitivityPercent = nextPct) }
                }
            )

            Spacer(modifier = Modifier.height(10.dp))
            GesturesSubLabel("Horizontal Scrubbing Sensitivity")
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                HorizontalScrubSensitivity.entries.forEach { scrub ->
                    GesturesOptionPill(
                        text = scrub.label,
                        selected = config.horizontalScrubSensitivity == scrub,
                        onClick = { onUpdateConfig { it.copy(horizontalScrubSensitivity = scrub) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            GesturesToggleRow(
                label = "Volume Swipe Gesture",
                checked = config.volumeSwipeEnabled,
                onCheckedChange = { v -> onUpdateConfig { it.copy(volumeSwipeEnabled = v) } }
            )
            GesturesToggleRow(
                label = "Brightness Swipe Gesture",
                checked = config.brightnessSwipeEnabled,
                onCheckedChange = { v -> onUpdateConfig { it.copy(brightnessSwipeEnabled = v) } }
            )
            GesturesToggleRow(
                label = "Horizontal Seek Scrubbing",
                checked = config.horizontalSeekEnabled,
                onCheckedChange = { v -> onUpdateConfig { it.copy(horizontalSeekEnabled = v) } }
            )
            GesturesToggleRow(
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
            GesturesToggleRow(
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

            GesturesSectionDivider()

            // 4. HUD & LOCK PREFERENCES
            GesturesSectionHeading("4. HUD & LOCK PREFERENCES")

            GesturesSubLabel("HUD Auto-Hide Delay")
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                HudAutoHideDelay.entries.forEach { delayOpt ->
                    GesturesOptionPill(
                        text = delayOpt.label,
                        selected = config.hudAutoHideDelay == delayOpt,
                        monospace = true,
                        onClick = { onUpdateConfig { it.copy(hudAutoHideDelay = delayOpt) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            GesturesToggleRow(
                label = "Double-Tap Back Button to Exit Player",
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
        Text(
            text = text,
            fontFamily = if (monospace) JetBrainsMonoFontFamily else SpaceGroteskFontFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 11.sp,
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

@Composable
private fun GesturesSensitivitySlider(
    label: String,
    percent: Int,
    onPercentChange: (Int) -> Unit
) {
    val density = LocalDensity.current
    val onChange by rememberUpdatedState(onPercentChange)
    var isDragging by remember { mutableStateOf(false) }

    val thumbRadiusPx = with(density) { 6.5.dp.toPx() }
    val endInsetPx = with(density) { 8.dp.toPx() }
    val clampedPercent = percent.coerceIn(50, 200)
    val fraction = (clampedPercent - 50f) / 150f

    Column(modifier = Modifier.fillMaxWidth()) {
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
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.72f)
            )
            Text(
                text = "${clampedPercent}%",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = Color.White
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .pointerInput(label) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        isDragging = true

                        fun xToPercent(x: Float): Int {
                            val left = endInsetPx
                            val right = (size.width.toFloat() - endInsetPx).coerceAtLeast(left + 1f)
                            val frac = ((x - left) / (right - left)).coerceIn(0f, 1f)
                            return (50f + frac * 150f).roundToInt().coerceIn(50, 200)
                        }

                        onChange(xToPercent(down.position.x))

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) {
                                    change?.consume()
                                    break
                                }
                                change.consume()
                                onChange(xToPercent(change.position.x))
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
            val thumbX = trackLeft + fraction * (trackRight - trackLeft)
            val railStroke = 3.5.dp.toPx()

            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(trackLeft, centerY),
                end = Offset(trackRight, centerY),
                strokeWidth = railStroke,
                cap = StrokeCap.Round
            )

            if (thumbX - trackLeft > 0.5f) {
                drawLine(
                    color = Color.White,
                    start = Offset(trackLeft, centerY),
                    end = Offset(thumbX, centerY),
                    strokeWidth = railStroke,
                    cap = StrokeCap.Round
                )
            }

            val activeThumbRadius = if (isDragging) thumbRadiusPx * 1.18f else thumbRadiusPx
            if (isDragging) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.22f),
                    radius = activeThumbRadius + 4.dp.toPx(),
                    center = Offset(thumbX, centerY)
                )
            }

            drawCircle(
                color = Color.Black.copy(alpha = 0.35f),
                radius = activeThumbRadius + 1.dp.toPx(),
                center = Offset(thumbX, centerY)
            )

            drawCircle(
                color = Color.White,
                radius = activeThumbRadius,
                center = Offset(thumbX, centerY)
            )
        }
    }
}

@Composable
internal fun GestureBarSizeSegmentedSelector(
    selectedSize: GestureBarSize,
    onSelectSize: (GestureBarSize) -> Unit,
    containerColor: Color,
    borderColor: Color,
    activePillColor: Color,
    activeTextColor: Color,
    inactiveTextColor: Color,
    fontFamily: FontFamily,
    modifier: Modifier = Modifier
) {
    val entries = GestureBarSize.entries
    val selectedIndex = entries.indexOf(selectedSize).coerceAtLeast(0)
    val trackPadding = 3.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(trackPadding)
    ) {
        val segmentWidth = maxWidth / entries.size.toFloat()
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = spring(
                dampingRatio = 0.85f,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "gestureBarSizeIndicatorOffset"
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(11.dp))
                .background(activePillColor)
        )

        Row(modifier = Modifier.fillMaxSize()) {
            entries.forEach { size ->
                val isSelected = size == selectedSize
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(11.dp))
                        .testTag("gesture_bar_size_${size.name.lowercase()}")
                        .clickable { onSelectSize(size) }
                ) {
                    Text(
                        text = size.label,
                        fontFamily = fontFamily,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        color = if (isSelected) activeTextColor else inactiveTextColor
                    )
                }
            }
        }
    }
}

