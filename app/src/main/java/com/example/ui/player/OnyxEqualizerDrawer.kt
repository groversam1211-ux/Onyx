package com.example.ui.player

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.EqBand
import com.example.model.EqPreset
import com.example.ui.components.OnyxSwitch
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.SpaceGroteskFontFamily
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Translucent right-side Equalizer drawer matching the exact scrim, typography, padding,
 * and close affordance of Onyx's existing Tools, Audio, and Subtitles drawers
 * (PlayerFloatingSideTile), with zero-scroll vertical 5-band Canvas sliders in landscape.
 */
@Composable
fun OnyxEqualizerRightDrawer(
    enabled: Boolean,
    activePreset: EqPreset,
    bands: List<EqBand>,
    bassBoostStrength: Int,
    virtualVolume: Float,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onBandChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onLoudnessBoostChange: (Float) -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val widthFraction = if (isPortrait) 0.78f else 0.46f
    val noRippleSource = remember { MutableInteractionSource() }
    val onyxTheme = LocalOnyxThemeState.current
    val accentColor = onyxTheme.cinemaSafeAccent

    Box(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth(widthFraction)
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .background(
                Brush.horizontalGradient(
                    0.00f to Color.Transparent,
                    0.28f to Color(0x80000000),
                    0.65f to Color(0xD9050608),
                    1.00f to Color(0xF2050608)
                )
            )
            .clickable(
                interactionSource = noRippleSource,
                indication = null,
                onClick = {}
            )
            .testTag("pro_equalizer_drawer")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isPortrait) {
                        Modifier
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(start = 32.dp, end = 22.dp, top = 20.dp, bottom = 18.dp)
                    } else {
                        Modifier.padding(start = 38.dp, end = 26.dp, top = 18.dp, bottom = 14.dp)
                    }
                )
        ) {
            // Header row matching Tools / Audio / Subtitles (no extra divider line)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            ) {
                Text(
                    text = "Equalizer",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onReset,
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("eq_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reset Equalizer",
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    OnyxSwitch(
                        checked = enabled,
                        onCheckedChange = onToggleEnabled,
                        modifier = Modifier.testTag("eq_enable_switch")
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("close_right_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Overlay",
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Single horizontally scrollable row of clean translucent preset chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                EqPreset.entries.forEach { preset ->
                    val selected = activePreset == preset
                    val chipBg = if (selected) {
                        accentColor.copy(alpha = if (enabled) 0.24f else 0.12f)
                    } else {
                        Color.White.copy(alpha = 0.08f)
                    }
                    val chipBorder = if (selected) {
                        accentColor.copy(alpha = if (enabled) 0.85f else 0.40f)
                    } else {
                        Color.White.copy(alpha = 0.14f)
                    }
                    val chipTextColor = if (selected) {
                        Color.White.copy(alpha = if (enabled) 1f else 0.72f)
                    } else {
                        Color.White.copy(alpha = if (enabled) 0.78f else 0.50f)
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(chipBg)
                            .border(
                                width = if (selected) 1.dp else 0.75.dp,
                                color = chipBorder,
                                shape = CircleShape
                            )
                            .clickable { onSelectPreset(preset) }
                            .padding(horizontal = 11.dp, vertical = 5.5.dp)
                            .testTag("eq_preset_${preset.name.lowercase(Locale.US)}")
                    ) {
                        Text(
                            text = preset.label,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 11.5.sp,
                            color = chipTextColor,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (isPortrait) 18.dp else 10.dp))

            // 5 side-by-side vertical band sliders (60Hz, 230Hz, 910Hz, 3.6kHz, 14kHz)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isPortrait) Modifier.height(224.dp) else Modifier.weight(1f))
            ) {
                bands.forEach { band ->
                    OnyxVerticalEqBandSlider(
                        band = band,
                        enabled = enabled,
                        accentColor = accentColor,
                        onLevelChangeMb = { newMb -> onBandChange(band.index, newMb) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }

            Spacer(modifier = Modifier.height(if (isPortrait) 18.dp else 10.dp))

            // Bottom enhancements: Bass Boost (0%–100%) & Volume Boost (100%–200%)
            val bassPercent = (bassBoostStrength / 10f).roundToInt().coerceIn(0, 100)
            val bassFraction = (bassBoostStrength.coerceIn(0, 1000) / 1000f)
            val volBoostFraction = (virtualVolume.coerceIn(1.0f, 2.0f) - 1.0f).coerceIn(0f, 1f)
            val volBoostPercent = (100f + volBoostFraction * 100f).roundToInt().coerceIn(100, 200)

            if (isPortrait) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OnyxHorizontalEqSlider(
                        label = "Bass Boost",
                        valueText = "$bassPercent%",
                        fraction = bassFraction,
                        enabled = enabled,
                        accentColor = accentColor,
                        isHighlighted = enabled && bassPercent > 0,
                        testTag = "eq_bass_boost_slider",
                        onFractionChange = { f -> onBassBoostChange((f * 1000f).roundToInt().coerceIn(0, 1000)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OnyxHorizontalEqSlider(
                        label = "Volume Boost",
                        valueText = "$volBoostPercent%",
                        fraction = volBoostFraction,
                        enabled = true,
                        accentColor = accentColor,
                        isHighlighted = volBoostPercent > 100,
                        testTag = "eq_volume_boost_slider",
                        onFractionChange = { f -> onLoudnessBoostChange((1.0f + f).coerceIn(1.0f, 2.0f)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OnyxHorizontalEqSlider(
                        label = "Bass Boost",
                        valueText = "$bassPercent%",
                        fraction = bassFraction,
                        enabled = enabled,
                        accentColor = accentColor,
                        isHighlighted = enabled && bassPercent > 0,
                        testTag = "eq_bass_boost_slider",
                        onFractionChange = { f -> onBassBoostChange((f * 1000f).roundToInt().coerceIn(0, 1000)) },
                        modifier = Modifier.weight(1f)
                    )
                    OnyxHorizontalEqSlider(
                        label = "Volume Boost",
                        valueText = "$volBoostPercent%",
                        fraction = volBoostFraction,
                        enabled = true,
                        accentColor = accentColor,
                        isHighlighted = volBoostPercent > 100,
                        testTag = "eq_volume_boost_slider",
                        onFractionChange = { f -> onLoudnessBoostChange((1.0f + f).coerceIn(1.0f, 2.0f)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun OnyxVerticalEqBandSlider(
    band: EqBand,
    enabled: Boolean,
    accentColor: Color,
    onLevelChangeMb: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val latestOnLevelChange by rememberUpdatedState(onLevelChangeMb)
    val latestLevelMb by rememberUpdatedState(band.currentLevelMb)

    val dbVal = band.currentLevelMb / 100f
    val signedDbLabel = when {
        dbVal > 0.05f -> String.format(Locale.US, "+%.1f", dbVal)
        dbVal < -0.05f -> String.format(Locale.US, "%.1f", dbVal)
        else -> "0.0"
    }
    val readoutColor = when {
        !enabled -> Color.White.copy(alpha = 0.34f)
        abs(band.currentLevelMb) >= 50 -> accentColor
        else -> Color.White.copy(alpha = 0.74f)
    }
    val freqColor = Color.White.copy(alpha = if (enabled) 0.72f else 0.34f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.testTag("eq_band_slider_${band.index}")
    ) {
        Text(
            text = signedDbLabel,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp,
            color = readoutColor,
            textAlign = TextAlign.Center,
            maxLines = 1
        )

        Spacer(modifier = Modifier.height(4.dp))

        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(enabled, band.index, band.minLevelMb, band.maxLevelMb) {
                    if (!enabled) return@pointerInput
                    val minMb = band.minLevelMb
                    val maxMb = band.maxLevelMb
                    val span = (maxMb - minMb).coerceAtLeast(1)

                    fun yToMillibels(yPx: Float): Int {
                        val thumbPad = 9.dp.toPx()
                        val usableHeight = (size.height - thumbPad * 2f).coerceAtLeast(1f)
                        val normalized = (1f - ((yPx - thumbPad) / usableHeight)).coerceIn(0f, 1f)
                        val rawMb = (minMb + normalized * span).roundToInt()
                        // Subtle magnetic center detent around 0 dB
                        return if (abs(rawMb) <= 35) 0 else ((rawMb / 10f).roundToInt() * 10).coerceIn(minMb, maxMb)
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        var prevSign = latestLevelMb.sign
                        val initialMb = yToMillibels(down.position.y)
                        val initialSign = initialMb.sign
                        if ((prevSign < 0 && initialSign >= 0) || (prevSign > 0 && initialSign <= 0)) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        prevSign = initialSign
                        latestOnLevelChange(initialMb)

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            val nextMb = yToMillibels(change.position.y)
                            val nextSign = nextMb.sign
                            if ((prevSign < 0 && nextSign >= 0) || (prevSign > 0 && nextSign <= 0)) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            prevSign = nextSign
                            latestOnLevelChange(nextMb)
                        }
                    }
                }
        ) {
            val centerX = size.width / 2f
            val thumbRadius = 7.dp.toPx()
            val trackTop = thumbRadius + 2.dp.toPx()
            val trackBottom = (size.height - thumbRadius - 2.dp.toPx()).coerceAtLeast(trackTop + 1f)
            val trackHeight = (trackBottom - trackTop).coerceAtLeast(1f)
            val span = (band.maxLevelMb - band.minLevelMb).coerceAtLeast(1).toFloat()

            val zeroFraction = ((0f - band.minLevelMb) / span).coerceIn(0f, 1f)
            val zeroY = trackBottom - zeroFraction * trackHeight

            val valueFraction = ((band.currentLevelMb - band.minLevelMb) / span).coerceIn(0f, 1f)
            val thumbY = trackBottom - valueFraction * trackHeight

            // Shared continuous 0 dB horizontal reference hairline across all 5 bands
            drawLine(
                color = Color.White.copy(alpha = if (enabled) 0.16f else 0.07f),
                start = Offset(0f, zeroY),
                end = Offset(size.width, zeroY),
                strokeWidth = 1.dp.toPx()
            )

            // Translucent vertical track
            drawLine(
                color = Color.White.copy(alpha = if (enabled) 0.22f else 0.09f),
                start = Offset(centerX, trackTop),
                end = Offset(centerX, trackBottom),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Accent fill growing upward (boost) or downward (cut) from the 0 dB center line
            if (abs(thumbY - zeroY) > 0.5f) {
                drawLine(
                    color = accentColor.copy(alpha = if (enabled) 0.94f else 0.24f),
                    start = Offset(centerX, zeroY),
                    end = Offset(centerX, thumbY),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Crisp circular thumb with subtle dark halo for legibility over bright scenes
            drawCircle(
                color = Color.Black.copy(alpha = if (enabled) 0.45f else 0.20f),
                radius = thumbRadius + 1.5.dp.toPx(),
                center = Offset(centerX, thumbY)
            )
            drawCircle(
                color = if (enabled) Color.White else Color.White.copy(alpha = 0.36f),
                radius = thumbRadius,
                center = Offset(centerX, thumbY)
            )
            drawCircle(
                color = if (enabled) accentColor else Color.White.copy(alpha = 0.22f),
                radius = thumbRadius * 0.54f,
                center = Offset(centerX, thumbY)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = band.freqLabel,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 10.sp,
            color = freqColor,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
private fun OnyxHorizontalEqSlider(
    label: String,
    valueText: String,
    fraction: Float,
    enabled: Boolean,
    accentColor: Color,
    isHighlighted: Boolean,
    testTag: String,
    onFractionChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnFractionChange by rememberUpdatedState(onFractionChange)
    val clampedFraction = fraction.coerceIn(0f, 1f)

    Column(modifier = modifier.testTag(testTag)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = label,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp,
                color = Color.White.copy(alpha = if (enabled) 0.88f else 0.40f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = valueText,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = when {
                    !enabled -> Color.White.copy(alpha = 0.34f)
                    isHighlighted -> accentColor
                    else -> Color.White.copy(alpha = 0.72f)
                },
                maxLines = 1
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput

                    fun xToFraction(xPx: Float): Float {
                        val thumbPad = 7.dp.toPx()
                        val usableWidth = (size.width - thumbPad * 2f).coerceAtLeast(1f)
                        return ((xPx - thumbPad) / usableWidth).coerceIn(0f, 1f)
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        latestOnFractionChange(xToFraction(down.position.x))
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            latestOnFractionChange(xToFraction(change.position.x))
                        }
                    }
                }
        ) {
            val centerY = size.height / 2f
            val thumbRadius = 6.dp.toPx()
            val trackStart = thumbRadius + 1.dp.toPx()
            val trackEnd = (size.width - thumbRadius - 1.dp.toPx()).coerceAtLeast(trackStart + 1f)
            val thumbX = trackStart + clampedFraction * (trackEnd - trackStart)

            // Clearly visible translucent track
            drawLine(
                color = Color.White.copy(alpha = if (enabled) 0.22f else 0.09f),
                start = Offset(trackStart, centerY),
                end = Offset(trackEnd, centerY),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Accent fill
            if (thumbX > trackStart + 0.5f) {
                drawLine(
                    color = accentColor.copy(alpha = if (enabled) 0.92f else 0.24f),
                    start = Offset(trackStart, centerY),
                    end = Offset(thumbX, centerY),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Compact crisp circular thumb
            drawCircle(
                color = Color.Black.copy(alpha = if (enabled) 0.45f else 0.20f),
                radius = thumbRadius + 1.5.dp.toPx(),
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = if (enabled) Color.White else Color.White.copy(alpha = 0.36f),
                radius = thumbRadius,
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = if (enabled) accentColor else Color.White.copy(alpha = 0.22f),
                radius = thumbRadius * 0.52f,
                center = Offset(thumbX, centerY)
            )
        }
    }
}
