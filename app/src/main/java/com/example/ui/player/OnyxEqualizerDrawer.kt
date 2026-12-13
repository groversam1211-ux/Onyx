package com.example.ui.player

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.EqBand
import com.example.model.EqPreset
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneAmber
import com.example.ui.theme.SpaceGroteskFontFamily
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Sleek, zero-scroll translucent right-side Equalizer drawer matching Onyx's exact existing
 * `Tools`, `Audio`, and `Subtitles` side drawers (`PlayerFloatingSideTile`).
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
    val onyxTheme = LocalOnyxThemeState.current
    val accent = onyxTheme.cinemaSafeAccent
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT

    PlayerFloatingSideTile(
        title = "Equalizer",
        icon = Icons.Default.Equalizer,
        onClose = onClose,
        useLazyContainer = true,
        modifier = Modifier.testTag("pro_equalizer_drawer"),
        headerTrailingContent = {
            IconButton(
                onClick = onReset,
                modifier = Modifier
                    .size(28.dp)
                    .testTag("eq_reset_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Reset Equalizer",
                    tint = Color.White.copy(alpha = 0.78f),
                    modifier = Modifier.size(17.dp)
                )
            }
            OnyxCinemaCompactToggle(
                checked = enabled,
                accentColor = accent,
                onCheckedChange = onToggleEnabled,
                modifier = Modifier.testTag("eq_enable_switch")
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(if (isPortrait) 16.dp else 10.dp)
        ) {
            // 1. Single horizontally scrollable translucent preset chip row
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("eq_preset_row")
            ) {
                EqPreset.entries.forEach { preset ->
                    val isSelected = activePreset == preset
                    val chipBg = if (isSelected) {
                        accent.copy(alpha = if (enabled) 0.24f else 0.14f)
                    } else {
                        Color.White.copy(alpha = 0.08f)
                    }
                    val chipBorder = if (isSelected) {
                        accent.copy(alpha = if (enabled) 0.88f else 0.45f)
                    } else {
                        Color.White.copy(alpha = 0.15f)
                    }
                    val chipText = if (isSelected) {
                        Color.White.copy(alpha = if (enabled) 1f else 0.65f)
                    } else {
                        Color.White.copy(alpha = 0.76f)
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(chipBg)
                            .border(0.9.dp, chipBorder, CircleShape)
                            .clickable { onSelectPreset(preset) }
                            .padding(horizontal = 11.dp, vertical = 5.5.dp)
                            .testTag("eq_preset_${preset.name.lowercase()}")
                    ) {
                        Text(
                            text = preset.label,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.5.sp,
                            color = chipText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 2. Five side-by-side vertical frequency bands with shared 0 dB center line
            val displayBands = remember(bands) {
                if (bands.size >= 5) bands.take(5) else bands
            }

            OnyxVerticalEqBank(
                bands = displayBands,
                enabled = enabled,
                accentColor = accent,
                onBandChange = onBandChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isPortrait) {
                            Modifier.heightIn(min = 210.dp, max = 280.dp)
                        } else {
                            Modifier.weight(1f)
                        }
                    )
            )

            // 3. Bottom compact enhancements: Bass Boost (0%-100%) + Volume Boost (100%-200%)
            val bassPercent = (bassBoostStrength / 10f).roundToInt().coerceIn(0, 100)
            val volBoostClamped = virtualVolume.coerceIn(1.0f, 2.0f)
            val volBoostPercent = (volBoostClamped * 100f).roundToInt().coerceIn(100, 200)
            val volBoostFraction = ((volBoostClamped - 1.0f) / 1.0f).coerceIn(0f, 1f)
            val volAccent = if (volBoostPercent > 100) NocturneAmber else accent

            if (isPortrait) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OnyxCompactHorizontalSlider(
                        label = "Bass Boost",
                        valueText = "$bassPercent%",
                        fraction = (bassBoostStrength / 1000f).coerceIn(0f, 1f),
                        enabled = enabled,
                        accentColor = accent,
                        onFractionChange = { frac ->
                            onBassBoostChange((frac * 1000f).roundToInt().coerceIn(0, 1000))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("eq_bass_boost_slider")
                    )
                    OnyxCompactHorizontalSlider(
                        label = "Volume Boost",
                        valueText = "$volBoostPercent%",
                        fraction = volBoostFraction,
                        enabled = true,
                        accentColor = volAccent,
                        onFractionChange = { frac ->
                            onLoudnessBoostChange(1.0f + frac.coerceIn(0f, 1f))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("eq_volume_boost_slider")
                    )
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OnyxCompactHorizontalSlider(
                        label = "Bass Boost",
                        valueText = "$bassPercent%",
                        fraction = (bassBoostStrength / 1000f).coerceIn(0f, 1f),
                        enabled = enabled,
                        accentColor = accent,
                        onFractionChange = { frac ->
                            onBassBoostChange((frac * 1000f).roundToInt().coerceIn(0, 1000))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("eq_bass_boost_slider")
                    )
                    OnyxCompactHorizontalSlider(
                        label = "Volume Boost",
                        valueText = "$volBoostPercent%",
                        fraction = volBoostFraction,
                        enabled = true,
                        accentColor = volAccent,
                        onFractionChange = { frac ->
                            onLoudnessBoostChange(1.0f + frac.coerceIn(0f, 1f))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("eq_volume_boost_slider")
                    )
                }
            }
        }
    }
}

@Composable
private fun OnyxVerticalEqBank(
    bands: List<EqBand>,
    enabled: Boolean,
    accentColor: Color,
    onBandChange: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val bankAlpha = if (enabled) 1f else 0.36f

    Column(
        modifier = modifier.alpha(bankAlpha),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Signed dB readouts above each vertical fader
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp)
        ) {
            bands.forEach { band ->
                val db = band.currentLevelMb / 100f
                val formatted = when {
                    abs(db) < 0.05f -> "0.0"
                    db > 0f -> String.format(Locale.US, "+%.1f", db)
                    else -> String.format(Locale.US, "%.1f", db)
                }
                Text(
                    text = formatted,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = if (abs(db) >= 0.05f && enabled) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 10.5.sp,
                    color = when {
                        !enabled -> Color.White.copy(alpha = 0.65f)
                        abs(db) >= 0.05f -> accentColor
                        else -> Color.White.copy(alpha = 0.72f)
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Custom Canvas vertical sliders sharing one crisp 0 dB center line
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            // Subtle shared 0 dB horizontal reference line spanning all 5 bands
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerY = size.height * 0.5f
                drawLine(
                    color = Color.White.copy(alpha = 0.16f),
                    start = Offset(4.dp.toPx(), centerY),
                    end = Offset(size.width - 4.dp.toPx(), centerY),
                    strokeWidth = 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxSize()
            ) {
                bands.forEach { band ->
                    OnyxVerticalBandSlider(
                        band = band,
                        enabled = enabled,
                        accentColor = accentColor,
                        onLevelChange = { levelMb -> onBandChange(band.index, levelMb) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("eq_band_slider_${band.index}")
                    )
                }
            }
        }

        // Frequency labels below each vertical fader
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
        ) {
            bands.forEach { band ->
                Text(
                    text = band.freqLabel,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.5.sp,
                    color = Color.White.copy(alpha = 0.74f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun OnyxVerticalBandSlider(
    band: EqBand,
    enabled: Boolean,
    accentColor: Color,
    onLevelChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val latestEnabled by rememberUpdatedState(enabled)
    val latestBand by rememberUpdatedState(band)
    val latestOnLevelChange by rememberUpdatedState(onLevelChange)

    val minMb = band.minLevelMb
    val maxMb = band.maxLevelMb
    val spanMb = (maxMb - minMb).coerceAtLeast(1)
    // Normalized 0f (bottom = minMb) .. 1f (top = maxMb)
    val normalized = ((band.currentLevelMb - minMb).toFloat() / spanMb.toFloat()).coerceIn(0f, 1f)
    val zeroNormalized = ((0 - minMb).toFloat() / spanMb.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .semantics {
                contentDescription = "${band.freqLabel} equalizer band"
            }
            .pointerInput(band.index, minMb, maxMb) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!latestEnabled) return@awaitEachGesture
                    down.consume()

                    val thumbInsetPx = 10.dp.toPx()
                    var prevMb = latestBand.currentLevelMb

                    fun updateFromY(yPx: Float) {
                        val usableH = (size.height.toFloat() - thumbInsetPx * 2f).coerceAtLeast(1f)
                        val clampedY = yPx.coerceIn(thumbInsetPx, size.height.toFloat() - thumbInsetPx)
                        // Top = maxMb, Bottom = minMb
                        val fracFromBottom = 1f - ((clampedY - thumbInsetPx) / usableH)
                        val rawMb = (minMb + fracFromBottom * spanMb).roundToInt()
                        // Snap cleanly in 0.5 dB (50 mB) steps with gentle 0 dB detent
                        val snapped = if (abs(rawMb) <= 35) {
                            0
                        } else {
                            ((rawMb / 25f).roundToInt() * 25).coerceIn(minMb, maxMb)
                        }
                        val crossedZero = (prevMb > 0 && snapped <= 0) ||
                            (prevMb < 0 && snapped >= 0) ||
                            (prevMb != 0 && snapped == 0)
                        if (crossedZero) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        if (snapped != prevMb) {
                            prevMb = snapped
                            latestOnLevelChange(snapped)
                        }
                    }

                    updateFromY(down.position.y)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                        updateFromY(change.position.y)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = size.width * 0.5f
            val thumbInset = 10.dp.toPx()
            val topY = thumbInset
            val bottomY = (size.height - thumbInset).coerceAtLeast(topY + 1f)
            val trackHeight = bottomY - topY

            val zeroY = bottomY - zeroNormalized * trackHeight
            val thumbY = bottomY - normalized * trackHeight

            // Clearly visible translucent vertical track
            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(centerX, topY),
                end = Offset(centerX, bottomY),
                strokeWidth = 3.8.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Accent fill growing upward (boost) or downward (cut) from 0 dB center line
            if (abs(thumbY - zeroY) > 0.5f) {
                drawLine(
                    color = accentColor,
                    start = Offset(centerX, zeroY),
                    end = Offset(centerX, thumbY),
                    strokeWidth = 4.0.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Tiny center tick on the track at 0 dB
            drawCircle(
                color = Color.White.copy(alpha = 0.40f),
                radius = 2.0.dp.toPx(),
                center = Offset(centerX, zeroY)
            )

            // Crisp circular thumb with subtle translucent halo
            drawCircle(
                color = accentColor.copy(alpha = 0.28f),
                radius = 9.5.dp.toPx(),
                center = Offset(centerX, thumbY)
            )
            drawCircle(
                color = Color.White,
                radius = 6.2.dp.toPx(),
                center = Offset(centerX, thumbY)
            )
            drawCircle(
                color = accentColor,
                radius = 3.0.dp.toPx(),
                center = Offset(centerX, thumbY)
            )
        }
    }
}

@Composable
private fun OnyxCompactHorizontalSlider(
    label: String,
    valueText: String,
    fraction: Float,
    enabled: Boolean,
    accentColor: Color,
    onFractionChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestEnabled by rememberUpdatedState(enabled)
    val latestOnChange by rememberUpdatedState(onFractionChange)
    val clampedFrac = fraction.coerceIn(0f, 1f)

    Column(
        modifier = modifier.alpha(if (enabled) 1f else 0.36f),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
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
                color = Color.White.copy(alpha = 0.90f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = valueText,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = if (clampedFrac > 0.005f && enabled) accentColor else Color.White.copy(alpha = 0.72f),
                maxLines = 1
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .semantics {
                    contentDescription = "$label $valueText"
                }
                .pointerInput(label) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (!latestEnabled) return@awaitEachGesture
                        down.consume()

                        val insetPx = 8.dp.toPx()
                        fun updateFromX(xPx: Float) {
                            val usableW = (size.width.toFloat() - insetPx * 2f).coerceAtLeast(1f)
                            val clampedX = xPx.coerceIn(insetPx, size.width.toFloat() - insetPx)
                            val f = ((clampedX - insetPx) / usableW).coerceIn(0f, 1f)
                            latestOnChange(f)
                        }

                        updateFromX(down.position.x)

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()
                            updateFromX(change.position.x)
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerY = size.height * 0.5f
                val inset = 8.dp.toPx()
                val startX = inset
                val endX = (size.width - inset).coerceAtLeast(startX + 1f)
                val thumbX = startX + clampedFrac * (endX - startX)

                // Translucent horizontal track
                drawLine(
                    color = Color.White.copy(alpha = 0.22f),
                    start = Offset(startX, centerY),
                    end = Offset(endX, centerY),
                    strokeWidth = 3.8.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Accent fill
                if (thumbX - startX > 0.5f) {
                    drawLine(
                        color = accentColor,
                        start = Offset(startX, centerY),
                        end = Offset(thumbX, centerY),
                        strokeWidth = 4.0.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Compact crisp thumb
                drawCircle(
                    color = accentColor.copy(alpha = 0.26f),
                    radius = 8.5.dp.toPx(),
                    center = Offset(thumbX, centerY)
                )
                drawCircle(
                    color = Color.White,
                    radius = 5.8.dp.toPx(),
                    center = Offset(thumbX, centerY)
                )
            }
        }
    }
}

/**
 * Compact dark-cinema toggle switch sized to fit cleanly inside the right-drawer header row
 * alongside Reset (`↺`) and Close (`×`) without ever clashing with Light app themes.
 */
@Composable
private fun OnyxCinemaCompactToggle(
    checked: Boolean,
    accentColor: Color,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) accentColor else Color.White.copy(alpha = 0.18f),
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "eq_toggle_track"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 18.dp else 2.5.dp,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "eq_toggle_thumb"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .width(38.dp)
            .height(22.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(
                width = 0.85.dp,
                color = if (checked) accentColor.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.28f),
                shape = CircleShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Switch
            ) { onCheckedChange(!checked) }
            .semantics {
                contentDescription = if (checked) "Equalizer enabled" else "Equalizer disabled"
            }
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(17.dp)
                .clip(CircleShape)
                .background(if (checked) Color(0xFF0A0C10) else Color.White.copy(alpha = 0.88f))
        )
    }
}
