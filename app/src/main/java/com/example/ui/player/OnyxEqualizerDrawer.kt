package com.example.ui.player

import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.SpaceGroteskFontFamily
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Airy, transparent right-side Equalizer drawer matching Onyx's `Tools`, `Audio`, and `Subtitles`
 * overlay aesthetic via [PlayerFloatingSideTile] with zero nested dark cards, zero header divider,
 * zero-scroll 5-band vertical graphic EQ in landscape, and custom horizontal boost sliders.
 */
@Composable
fun OnyxEqualizerDrawer(
    enabled: Boolean,
    activePreset: EqPreset,
    bands: List<EqBand>,
    bassBoostStrength: Int,
    virtualVolume: Float,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onBandChange: (Int, Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVolumeBoostChange: (Float) -> Unit,
    onClose: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val isPortraitBottomSheet = LocalIsPortraitPlayerBottomSheet.current

    val eqContentAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.38f,
        animationSpec = tween(durationMillis = 180),
        label = "eq_content_alpha"
    )

    val displayBands = remember(bands) { bands.take(5) }
    val visiblePresets = remember(activePreset) {
        buildList {
            add(EqPreset.FLAT)
            add(EqPreset.CINEMA)
            add(EqPreset.DIALOGUE)
            add(EqPreset.NIGHT_MODE)
            add(EqPreset.BASS_BOOST)
            if (activePreset == EqPreset.CUSTOM) {
                add(EqPreset.CUSTOM)
            }
        }
    }
    val presetScrollState = rememberScrollState()
    val bassBoostPercent = (bassBoostStrength.coerceIn(0, 1000) / 10).coerceIn(0, 100)
    val volumeBoostPercent = (virtualVolume * 100f).roundToInt().coerceIn(100, 200)

    PlayerFloatingSideTile(
        title = "Equalizer",
        onClose = onClose,
        useLazyContainer = true,
        headerTrailingContent = {
            OnyxSwitch(
                checked = enabled,
                onCheckedChange = onToggleEnabled,
                modifier = Modifier.testTag("eq_enable_switch")
            )
        },
        modifier = Modifier.testTag("onyx_equalizer_drawer")
    ) {
        // 1. Single horizontally scrollable Preset Chips Row (compact labels + soft right fade when scrollable)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .alpha(eqContentAlpha)
                .padding(bottom = if (isPortraitBottomSheet) 12.dp else if (isPortrait) 18.dp else 10.dp)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    if (presetScrollState.maxValue > 0 && presetScrollState.value < presetScrollState.maxValue) {
                        val fadeWidthPx = 16.dp.toPx().coerceAtMost(size.width)
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Black, Color.Transparent),
                                startX = size.width - fadeWidthPx,
                                endX = size.width
                            ),
                            topLeft = Offset(size.width - fadeWidthPx, 0f),
                            size = Size(fadeWidthPx, size.height),
                            blendMode = BlendMode.DstIn
                        )
                    }
                }
                .horizontalScroll(presetScrollState)
        ) {
            val eqTheme = LocalOnyxThemeState.current
            val isM3eEq = eqTheme.isMaterialExpressive ||
                eqTheme.playerControlsTheme == com.example.model.PlayerControlsTheme.MATERIAL_EXPRESSIVE
            val m3Eq = remember(eqTheme.cinemaSafeAccent, eqTheme.m3Primary, isM3eEq) {
                if (isM3eEq) resolveM3eCinemaTokens(eqTheme.cinemaSafeAccent, eqTheme.m3Primary) else null
            }
            visiblePresets.forEach { preset ->
                val isSelected = activePreset == preset
                val pillFill = when {
                    m3Eq != null && isSelected -> m3Eq.primaryContainer
                    m3Eq != null -> m3Eq.surfaceContainerHigh
                    isSelected -> Color.White
                    else -> Color.White.copy(alpha = 0.08f)
                }
                val pillBorder = if (isSelected) Color.White else Color.White.copy(alpha = 0.25f)
                val pillTextColor = when {
                    m3Eq != null && isSelected -> m3Eq.onPrimaryContainer
                    m3Eq != null -> m3Eq.onSurfaceVariant
                    isSelected -> Color(0xFF0A0B0E)
                    else -> Color.White.copy(alpha = 0.90f)
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(if (isM3eEq) RoundedCornerShape(if (isSelected) 16.dp else 10.dp) else CircleShape)
                        .background(pillFill)
                        .then(
                            if (isM3eEq) Modifier
                            else Modifier.border(width = 1.dp, color = pillBorder, shape = CircleShape)
                        )
                        .clickable(enabled = enabled) { onSelectPreset(preset) }
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                        .testTag("eq_preset_${preset.name.lowercase(Locale.ROOT)}")
                ) {
                    Text(
                        text = preset.compactChipLabel(),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.sp,
                        color = pillTextColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 2. Zero-Scroll 5-Band Vertical Graphic EQ
        // Portrait bottom sheet adds +4.dp horizontal inset on top of the sheet's 16.dp (= 20.dp left/right)
        // so outer 60Hz / 14kHz sliders stay well clear of Android's edge-back gesture zone.
        val neutralLabelColor = if (isPortraitBottomSheet) {
            Color.White.copy(alpha = 0.80f)
        } else {
            Color.White.copy(alpha = 0.68f)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    when {
                        isPortraitBottomSheet -> Modifier
                            .padding(horizontal = 4.dp)
                            .weight(1f)
                        isPortrait -> Modifier.height(248.dp)
                        else -> Modifier.weight(1f)
                    }
                )
                .alpha(eqContentAlpha)
                .testTag("eq_graphic_bands_container")
        ) {
            // Signed dB readouts above each band
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp)
            ) {
                displayBands.forEach { band ->
                    val isBoostedOrCut = band.currentLevelMb != 0
                    Text(
                        text = formatSignedDb(band.currentLevelMb),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = if (isBoostedOrCut) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.sp,
                        color = if (isBoostedOrCut) Color.White else neutralLabelColor,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Shared 0 dB horizontal reference line + 5 custom vertical Canvas faders
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val centerY = size.height * 0.5f
                    drawLine(
                        color = Color.White.copy(alpha = 0.18f),
                        start = Offset(0f, centerY),
                        end = Offset(size.width, centerY),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                Row(modifier = Modifier.fillMaxSize()) {
                    displayBands.forEach { band ->
                        VerticalEqBandFader(
                            band = band,
                            enabled = enabled,
                            onLevelMbChange = { newMb -> onBandChange(band.index, newMb) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("eq_band_slider_${band.index}")
                        )
                    }
                }
            }

            // Frequency labels below each band
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                displayBands.forEach { band ->
                    Text(
                        text = band.freqLabel,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        color = neutralLabelColor,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (isPortraitBottomSheet) {
            Spacer(modifier = Modifier.height(14.dp))
        } else if (isPortrait) {
            Spacer(modifier = Modifier.height(20.dp))
        } else {
            Spacer(modifier = Modifier.height(10.dp))
        }

        // 3. Compact Bottom Enhancements Row (side-by-side in landscape, stacked in portrait)
        val enhancementsModifier = if (isPortraitBottomSheet) {
            Modifier.fillMaxWidth()
        } else {
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 6.dp)
        }

        if (isPortrait) {
            Column(
                verticalArrangement = Arrangement.spacedBy(if (isPortraitBottomSheet) 12.dp else 14.dp),
                modifier = enhancementsModifier
            ) {
                OnyxHorizontalBoostSlider(
                    label = "Bass Boost",
                    valueText = "${bassBoostPercent}%",
                    fraction = bassBoostPercent / 100f,
                    enabled = enabled,
                    onFractionChange = { frac ->
                        val nextPct = (frac * 100f).roundToInt().coerceIn(0, 100)
                        onBassBoostChange(nextPct * 10)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(eqContentAlpha)
                        .testTag("eq_bass_boost_slider")
                )

                OnyxHorizontalBoostSlider(
                    label = "Volume Boost",
                    valueText = "${volumeBoostPercent}%",
                    fraction = (volumeBoostPercent - 100) / 100f,
                    enabled = true,
                    onFractionChange = { frac ->
                        val boostSteps = (frac * 100f).roundToInt().coerceIn(0, 100)
                        onVolumeBoostChange(1.0f + boostSteps / 100f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("eq_volume_boost_slider")
                )
            }
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = enhancementsModifier
            ) {
                OnyxHorizontalBoostSlider(
                    label = "Bass Boost",
                    valueText = "${bassBoostPercent}%",
                    fraction = bassBoostPercent / 100f,
                    enabled = enabled,
                    onFractionChange = { frac ->
                        val nextPct = (frac * 100f).roundToInt().coerceIn(0, 100)
                        onBassBoostChange(nextPct * 10)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .alpha(eqContentAlpha)
                        .testTag("eq_bass_boost_slider")
                )

                OnyxHorizontalBoostSlider(
                    label = "Volume Boost",
                    valueText = "${volumeBoostPercent}%",
                    fraction = (volumeBoostPercent - 100) / 100f,
                    enabled = true,
                    onFractionChange = { frac ->
                        val boostSteps = (frac * 100f).roundToInt().coerceIn(0, 100)
                        onVolumeBoostChange(1.0f + boostSteps / 100f)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("eq_volume_boost_slider")
                )
            }
        }
    }
}

@Composable
private fun VerticalEqBandFader(
    band: EqBand,
    enabled: Boolean,
    onLevelMbChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val currentBand by rememberUpdatedState(band)
    val isEnabled by rememberUpdatedState(enabled)
    val onChange by rememberUpdatedState(onLevelMbChange)
    var isDragging by remember { mutableStateOf(false) }

    val thumbRadiusPx = with(density) { 7.dp.toPx() }
    val endInsetPx = with(density) { 9.dp.toPx() }

    val minMb = band.minLevelMb
    val maxMb = band.maxLevelMb
    val spanMb = (maxMb - minMb).coerceAtLeast(1)
    val normalizedFraction = ((band.currentLevelMb - minMb).toFloat() / spanMb.toFloat()).coerceIn(0f, 1f)

    Canvas(
        modifier = modifier.pointerInput(band.index) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!isEnabled) return@awaitEachGesture
                down.consume()
                isDragging = true

                var lastEmittedMb = currentBand.currentLevelMb

                fun yToLevelMb(y: Float): Int {
                    val top = endInsetPx
                    val bottom = (size.height.toFloat() - endInsetPx).coerceAtLeast(top + 1f)
                    val frac = ((bottom - y) / (bottom - top)).coerceIn(0f, 1f)
                    val curMin = currentBand.minLevelMb
                    val curMax = currentBand.maxLevelMb
                    val rawMb = curMin + frac * (curMax - curMin)
                    // Snap cleanly to 0.5 dB (50 mB) increments so 0.0 dB is effortless to hit
                    val snapped = ((rawMb / 50f).roundToInt() * 50).coerceIn(curMin, curMax)
                    return if (abs(snapped) <= 25) 0 else snapped
                }

                fun dispatchLevel(targetMb: Int) {
                    if (targetMb != lastEmittedMb) {
                        val crossedZero = (lastEmittedMb < 0 && targetMb >= 0) ||
                            (lastEmittedMb > 0 && targetMb <= 0)
                        if (crossedZero) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        lastEmittedMb = targetMb
                        onChange(targetMb)
                    }
                }

                dispatchLevel(yToLevelMb(down.position.y))

                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            change?.consume()
                            break
                        }
                        change.consume()
                        dispatchLevel(yToLevelMb(change.position.y))
                    }
                } finally {
                    isDragging = false
                }
            }
        }
    ) {
        val centerX = size.width * 0.5f
        val trackTop = endInsetPx
        val trackBottom = (size.height - endInsetPx).coerceAtLeast(trackTop + 1f)
        val trackMidY = size.height * 0.5f
        val thumbY = trackBottom - normalizedFraction * (trackBottom - trackTop)
        val railStroke = 3.5.dp.toPx()

        // Translucent vertical rail
        drawLine(
            color = Color.White.copy(alpha = 0.22f),
            start = Offset(centerX, trackTop),
            end = Offset(centerX, trackBottom),
            strokeWidth = railStroke,
            cap = StrokeCap.Round
        )

        // Crisp white active fill growing up (boost) or down (cut) from 0 dB center line
        if (abs(thumbY - trackMidY) > 0.5f) {
            drawLine(
                color = Color.White,
                start = Offset(centerX, trackMidY),
                end = Offset(centerX, thumbY),
                strokeWidth = railStroke,
                cap = StrokeCap.Round
            )
        }

        // Tactile halo while dragging
        val activeThumbRadius = if (isDragging) thumbRadiusPx * 1.18f else thumbRadiusPx
        if (isDragging) {
            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = activeThumbRadius + 5.dp.toPx(),
                center = Offset(centerX, thumbY)
            )
        }

        // Subtle dark rim so the crisp white thumb stays sharp over bright video highlights
        drawCircle(
            color = Color.Black.copy(alpha = 0.35f),
            radius = activeThumbRadius + 1.dp.toPx(),
            center = Offset(centerX, thumbY)
        )

        // Crisp circular white thumb
        drawCircle(
            color = Color.White,
            radius = activeThumbRadius,
            center = Offset(centerX, thumbY)
        )
    }
}

@Composable
private fun OnyxHorizontalBoostSlider(
    label: String,
    valueText: String,
    fraction: Float,
    enabled: Boolean,
    onFractionChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val isEnabled by rememberUpdatedState(enabled)
    val onChange by rememberUpdatedState(onFractionChange)
    var isDragging by remember { mutableStateOf(false) }

    val thumbRadiusPx = with(density) { 6.5.dp.toPx() }
    val endInsetPx = with(density) { 8.dp.toPx() }
    val clampedFraction = fraction.coerceIn(0f, 1f)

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
                color = Color.White.copy(alpha = 0.85f),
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
                .height(28.dp)
                .pointerInput(label) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (!isEnabled) return@awaitEachGesture
                        down.consume()
                        isDragging = true

                        fun xToFraction(x: Float): Float {
                            val left = endInsetPx
                            val right = (size.width.toFloat() - endInsetPx).coerceAtLeast(left + 1f)
                            return ((x - left) / (right - left)).coerceIn(0f, 1f)
                        }

                        onChange(xToFraction(down.position.x))

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) {
                                    change?.consume()
                                    break
                                }
                                change.consume()
                                onChange(xToFraction(change.position.x))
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
            val thumbX = trackLeft + clampedFraction * (trackRight - trackLeft)
            val railStroke = 3.5.dp.toPx()

            // Thin translucent horizontal track
            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(trackLeft, centerY),
                end = Offset(trackRight, centerY),
                strokeWidth = railStroke,
                cap = StrokeCap.Round
            )

            // Crisp white active fill
            if (thumbX - trackLeft > 0.5f) {
                drawLine(
                    color = Color.White,
                    start = Offset(trackLeft, centerY),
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

            // Subtle dark rim for readability over bright frames
            drawCircle(
                color = Color.Black.copy(alpha = 0.35f),
                radius = activeThumbRadius + 1.dp.toPx(),
                center = Offset(thumbX, centerY)
            )

            // Compact circular white thumb
            drawCircle(
                color = Color.White,
                radius = activeThumbRadius,
                center = Offset(thumbX, centerY)
            )
        }
    }
}

private fun EqPreset.compactChipLabel(): String = when (this) {
    EqPreset.FLAT -> "Flat"
    EqPreset.CINEMA -> "Cinema"
    EqPreset.DIALOGUE -> "Dialogue"
    EqPreset.NIGHT_MODE -> "Night"
    EqPreset.BASS_BOOST -> "Bass"
    EqPreset.CUSTOM -> "Custom"
}

private fun formatSignedDb(levelMb: Int): String {
    val db = levelMb / 100f
    return when {
        levelMb > 0 -> String.format(Locale.US, "+%.1f", db)
        levelMb < 0 -> String.format(Locale.US, "%.1f", db)
        else -> "0.0"
    }
}
