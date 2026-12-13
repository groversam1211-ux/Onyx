package com.example.ui.player

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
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
import com.example.ui.theme.NocturneAmber
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.SpaceGroteskFontFamily
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val EQ_MIN_MB = -1200
private const val EQ_MAX_MB = 1200
private const val EQ_STEP_MB = 50
private const val EQ_ZERO_SNAP_THRESHOLD_MB = 38

/**
 * Sleek zero-scroll translucent right-side Equalizer drawer matching Onyx's Audio and Subtitles
 * side drawers, featuring:
 * - Compact header (`Equalizer` title + Night DRC indicator, Reset, Master Enable switch, Close)
 * - Horizontally scrollable preset chips (`Flat`, `Cinema`, `Dialogue`, `Night Mode`, `Bass Boost`, `Custom`)
 * - 5 side-by-side custom Canvas vertical graphic EQ faders (`60Hz`, `230Hz`, `910Hz`, `3.6kHz`, `14kHz`)
 *   with shared `0 dB` reference hairline and tactile `0 dB` crossing haptics
 * - Custom Canvas horizontal sliders for `Bass Boost` (`0%`–`100%`) and `Volume Boost` (`100%`–`200%`)
 */
@Composable
fun ProEqualizerRightDrawer(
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
    val onyxTheme = LocalOnyxThemeState.current
    val accentColor = onyxTheme.cinemaSafeAccent
    val noRippleSource = remember { MutableInteractionSource() }

    val eqDimAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.44f,
        animationSpec = tween(durationMillis = 180),
        label = "EqMasterDimAlpha"
    )

    val safeBands = remember(bands) {
        if (bands.size == 5) {
            bands
        } else {
            val defaultFreqs = listOf(60, 230, 910, 3600, 14000)
            defaultFreqs.mapIndexed { idx, freq ->
                bands.getOrNull(idx) ?: EqBand(
                    index = idx,
                    centerFreqHz = freq,
                    minLevelMb = EQ_MIN_MB,
                    maxLevelMb = EQ_MAX_MB,
                    currentLevelMb = 0
                )
            }
        }
    }

    val portraitShape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)

    val drawerContainerModifier = if (isPortrait) {
        Modifier
            .fillMaxWidth(0.90f)
            .heightIn(min = 420.dp, max = 520.dp)
            .clip(portraitShape)
            .background(Color(0xE007090F))
            .border(
                width = 0.85.dp,
                color = Color.White.copy(alpha = 0.14f),
                shape = portraitShape
            )
    } else {
        Modifier
            .fillMaxHeight()
            .fillMaxWidth(0.47f)
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .background(
                Brush.horizontalGradient(
                    0.00f to Color.Transparent,
                    0.16f to Color(0x9906080D),
                    0.48f to Color(0xD906080D),
                    1.00f to Color(0xF206080D)
                )
            )
    }

    Box(
        modifier = drawerContainerModifier
            .clickable(
                interactionSource = noRippleSource,
                indication = null,
                onClick = {} // Consume background taps so video HUD/play-pause never triggers
            )
            .testTag("pro_equalizer_drawer")
    ) {
        // Subtle vertical hairline divider matching Audio/Subtitles frosted side drawers in landscape
        if (!isPortrait) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 18.dp, top = 16.dp, bottom = 16.dp)
                    .width(0.75.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color.Transparent,
                            0.12f to Color.White.copy(alpha = 0.12f),
                            0.88f to Color.White.copy(alpha = 0.12f),
                            1.00f to Color.Transparent
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isPortrait) {
                        Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                    } else {
                        Modifier
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .displayCutoutPadding()
                            .padding(start = 30.dp, end = 18.dp, top = 12.dp, bottom = 12.dp)
                    }
                )
        ) {
            // 1. COMPACT HEADER ROW: Equalizer title on left; Reset, Enable toggle, Close on right
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Equalizer",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (enabled && activePreset.enablesNightCompression) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.20f))
                                .border(0.75.dp, accentColor.copy(alpha = 0.65f), CircleShape)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "DRC",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = accentColor
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onReset,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("eq_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reset Equalizer",
                            tint = Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    OnyxSwitch(
                        checked = enabled,
                        onCheckedChange = onToggleEnabled,
                        modifier = Modifier.testTag("eq_master_toggle")
                    )

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(30.dp)
                            .testTag("close_right_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Equalizer",
                            tint = Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(
                thickness = 0.75.dp,
                color = Color.White.copy(alpha = 0.10f)
            )
            Spacer(modifier = Modifier.height(9.dp))

            // 2. PRESET CHIPS ROW (Horizontally scrollable single row)
            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                EqPreset.entries.forEach { preset ->
                    val isSelected = activePreset == preset
                    val chipBg by animateColorAsState(
                        targetValue = when {
                            isSelected && enabled -> accentColor.copy(alpha = 0.24f)
                            isSelected -> Color.White.copy(alpha = 0.14f)
                            else -> Color.White.copy(alpha = 0.06f)
                        },
                        animationSpec = tween(160),
                        label = "EqChipBg_${preset.name}"
                    )
                    val chipBorder by animateColorAsState(
                        targetValue = when {
                            isSelected && enabled -> accentColor.copy(alpha = 0.90f)
                            isSelected -> Color.White.copy(alpha = 0.36f)
                            else -> Color.White.copy(alpha = 0.13f)
                        },
                        animationSpec = tween(160),
                        label = "EqChipBorder_${preset.name}"
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(chipBg)
                            .border(
                                width = if (isSelected) 1.dp else 0.75.dp,
                                color = chipBorder,
                                shape = CircleShape
                            )
                            .clickable { onSelectPreset(preset) }
                            .padding(horizontal = 12.dp, vertical = 5.5.dp)
                            .testTag("eq_preset_${preset.name.lowercase()}")
                    ) {
                        Text(
                            text = preset.label,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.5.sp,
                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.76f),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3. TRUE 5-BAND VERTICAL GRAPHIC EQ (All 5 bands side-by-side, zero scrolling)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isPortrait) Modifier.height(210.dp) else Modifier.weight(1f)
                    )
                    .graphicsLayer { alpha = eqDimAlpha }
            ) {
                // Shared horizontal 0 dB center reference hairline across all 5 bands
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 20.dp, bottom = 20.dp)
                ) {
                    val centerY = size.height / 2f
                    drawLine(
                        color = Color.White.copy(alpha = 0.14f),
                        start = Offset(4.dp.toPx(), centerY),
                        end = Offset(size.width - 4.dp.toPx(), centerY),
                        strokeWidth = 0.9.dp.toPx()
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxSize()
                ) {
                    safeBands.forEach { band ->
                        OnyxVerticalEqBandFader(
                            band = band,
                            enabled = enabled,
                            accentColor = accentColor,
                            onLevelChange = { levelMb -> onBandChange(band.index, levelMb) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(
                thickness = 0.75.dp,
                color = Color.White.copy(alpha = 0.10f)
            )
            Spacer(modifier = Modifier.height(10.dp))

            // 4. COMPACT BOTTOM ENHANCEMENTS ROW (Side-by-side in landscape, stacked in portrait)
            val bassPercent = (bassBoostStrength.coerceIn(0, 1000) / 10f).roundToInt().coerceIn(0, 100)
            val boostFraction = virtualVolume.coerceIn(1.0f, 2.0f)
            val boostPercent = (boostFraction * 100f).roundToInt().coerceIn(100, 200)
            val volumeAccent = if (boostPercent > 100) NocturneCoral else accentColor

            if (isPortrait) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OnyxHorizontalEffectSlider(
                        label = "Bass Boost",
                        valueText = "$bassPercent%",
                        fraction = bassBoostStrength.coerceIn(0, 1000) / 1000f,
                        enabled = enabled,
                        accentColor = NocturneAmber,
                        onFractionChange = { frac ->
                            onBassBoostChange((frac.coerceIn(0f, 1f) * 1000f).roundToInt())
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = eqDimAlpha }
                            .testTag("eq_bass_boost_slider")
                    )

                    OnyxHorizontalEffectSlider(
                        label = "Volume Boost",
                        valueText = "$boostPercent%",
                        fraction = (boostFraction - 1.0f).coerceIn(0f, 1f),
                        enabled = true,
                        accentColor = volumeAccent,
                        onFractionChange = { frac ->
                            val nextVol = 1.0f + frac.coerceIn(0f, 1f)
                            onLoudnessBoostChange(nextVol)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("eq_volume_boost_slider")
                    )
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OnyxHorizontalEffectSlider(
                        label = "Bass Boost",
                        valueText = "$bassPercent%",
                        fraction = bassBoostStrength.coerceIn(0, 1000) / 1000f,
                        enabled = enabled,
                        accentColor = NocturneAmber,
                        onFractionChange = { frac ->
                            onBassBoostChange((frac.coerceIn(0f, 1f) * 1000f).roundToInt())
                        },
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer { alpha = eqDimAlpha }
                            .testTag("eq_bass_boost_slider")
                    )

                    OnyxHorizontalEffectSlider(
                        label = "Volume Boost",
                        valueText = "$boostPercent%",
                        fraction = (boostFraction - 1.0f).coerceIn(0f, 1f),
                        enabled = true,
                        accentColor = volumeAccent,
                        onFractionChange = { frac ->
                            val nextVol = 1.0f + frac.coerceIn(0f, 1f)
                            onLoudnessBoostChange(nextVol)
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

/**
 * Custom-drawn Compose Canvas vertical graphic EQ band fader (`-12 dB` to `+12 dB`) with:
 * - Signed live dB readout on top (`+4.0`, `-2.0`, `0.0`)
 * - Translucent vertical track + accent bar growing up/down from the `0 dB` center line
 * - Crisp circular thumb with subtle glow
 * - Subtle haptic detent whenever the band crosses `0 dB`
 * - Frequency label at the bottom
 */
@Composable
private fun OnyxVerticalEqBandFader(
    band: EqBand,
    enabled: Boolean,
    accentColor: Color,
    onLevelChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val latestOnLevelChange by rememberUpdatedState(onLevelChange)
    val latestEnabled by rememberUpdatedState(enabled)
    val latestBandLevelMb by rememberUpdatedState(band.currentLevelMb.coerceIn(EQ_MIN_MB, EQ_MAX_MB))

    var isDragging by remember { mutableStateOf(false) }
    var dragLevelMb by remember { mutableIntStateOf(band.currentLevelMb.coerceIn(EQ_MIN_MB, EQ_MAX_MB)) }
    var trackHeightPx by remember { mutableFloatStateOf(1f) }

    val targetLevelMb = if (isDragging) dragLevelMb else band.currentLevelMb.coerceIn(EQ_MIN_MB, EQ_MAX_MB)
    val animatedLevelMb by animateFloatAsState(
        targetValue = targetLevelMb.toFloat(),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 520f),
        label = "EqBandSmooth_${band.index}"
    )
    val displayedLevelMb = if (isDragging) targetLevelMb.toFloat() else animatedLevelMb
    val dbValue = targetLevelMb / 100f
    val formattedDb = remember(targetLevelMb) {
        when {
            targetLevelMb > 0 -> String.format(Locale.US, "+%.1f", dbValue)
            targetLevelMb < 0 -> String.format(Locale.US, "%.1f", dbValue)
            else -> "0.0"
        }
    }

    fun yToMillibels(yPx: Float, heightPx: Float, insetPx: Float): Int {
        val usable = (heightPx - insetPx * 2f).coerceAtLeast(1f)
        val normalizedTopToBottom = ((yPx - insetPx) / usable).coerceIn(0f, 1f)
        // Top = +1200 mB, Center = 0 mB, Bottom = -1200 mB
        val rawMb = (EQ_MAX_MB - normalizedTopToBottom * (EQ_MAX_MB - EQ_MIN_MB)).roundToInt()
        if (abs(rawMb) <= EQ_ZERO_SNAP_THRESHOLD_MB) return 0
        return ((rawMb.toFloat() / EQ_STEP_MB).roundToInt() * EQ_STEP_MB).coerceIn(EQ_MIN_MB, EQ_MAX_MB)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .padding(horizontal = 2.dp)
            .testTag("eq_band_${band.index}")
    ) {
        // Live signed dB readout
        Text(
            text = formattedDb,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = if (targetLevelMb != 0 && enabled) FontWeight.Bold else FontWeight.Medium,
            fontSize = 10.5.sp,
            color = when {
                !enabled -> Color.White.copy(alpha = 0.55f)
                targetLevelMb != 0 -> accentColor
                else -> Color.White.copy(alpha = 0.72f)
            },
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.height(18.dp)
        )

        // Vertical Canvas Fader Track
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onSizeChanged { size ->
                    trackHeightPx = size.height.toFloat().coerceAtLeast(1f)
                }
                .pointerInput(band.index) {
                    detectTapGestures { offset ->
                        if (!latestEnabled) return@detectTapGestures
                        val insetPx = 10.dp.toPx()
                        val prevMb = latestBandLevelMb
                        val nextMb = yToMillibels(offset.y, trackHeightPx, insetPx)
                        if (nextMb == 0 && prevMb != 0) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        dragLevelMb = nextMb
                        latestOnLevelChange(nextMb)
                    }
                }
                .pointerInput(band.index) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            if (!latestEnabled) return@detectVerticalDragGestures
                            isDragging = true
                            val insetPx = 10.dp.toPx()
                            val prevMb = latestBandLevelMb
                            val nextMb = yToMillibels(offset.y, trackHeightPx, insetPx)
                            dragLevelMb = nextMb
                            if (nextMb != prevMb) {
                                if ((prevMb < 0 && nextMb >= 0) || (prevMb > 0 && nextMb <= 0)) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                latestOnLevelChange(nextMb)
                            }
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false },
                        onVerticalDrag = { change, _ ->
                            if (!latestEnabled) return@detectVerticalDragGestures
                            change.consume()
                            val insetPx = 10.dp.toPx()
                            val prevMb = dragLevelMb
                            val nextMb = yToMillibels(change.position.y, trackHeightPx, insetPx)
                            if (nextMb != prevMb) {
                                val crossedZero = (prevMb < 0 && nextMb >= 0) ||
                                    (prevMb > 0 && nextMb <= 0) ||
                                    (prevMb != 0 && nextMb == 0)
                                if (crossedZero) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                dragLevelMb = nextMb
                                latestOnLevelChange(nextMb)
                            }
                        }
                    )
                }
        ) {
            val centerX = size.width / 2f
            val insetPx = 10.dp.toPx()
            val topY = insetPx
            val bottomY = (size.height - insetPx).coerceAtLeast(topY + 1f)
            val usableHeight = bottomY - topY
            val centerY = topY + usableHeight / 2f

            val trackWidth = 4.5.dp.toPx()
            val fractionFromTop = ((EQ_MAX_MB - displayedLevelMb) / (EQ_MAX_MB - EQ_MIN_MB).toFloat())
                .coerceIn(0f, 1f)
            val thumbY = topY + fractionFromTop * usableHeight

            // 1. Translucent vertical track background
            drawLine(
                color = Color.White.copy(alpha = 0.17f),
                start = Offset(centerX, topY),
                end = Offset(centerX, bottomY),
                strokeWidth = trackWidth,
                cap = StrokeCap.Round
            )

            // 2. Subtle center 0 dB notch tick on the track
            drawLine(
                color = Color.White.copy(alpha = 0.34f),
                start = Offset(centerX - 5.dp.toPx(), centerY),
                end = Offset(centerX + 5.dp.toPx(), centerY),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round
            )

            // 3. Active accent fill growing upward (boost) or downward (cut) from 0 dB center line
            if (abs(thumbY - centerY) > 0.75f) {
                if (enabled) {
                    drawLine(
                        color = accentColor.copy(alpha = 0.24f),
                        start = Offset(centerX, centerY),
                        end = Offset(centerX, thumbY),
                        strokeWidth = trackWidth + 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                drawLine(
                    color = if (enabled) accentColor else Color.White.copy(alpha = 0.45f),
                    start = Offset(centerX, centerY),
                    end = Offset(centerX, thumbY),
                    strokeWidth = trackWidth,
                    cap = StrokeCap.Round
                )
            }

            // 4. Crisp circular thumb
            val thumbRadius = if (isDragging) 8.dp.toPx() else 6.8.dp.toPx()
            if (isDragging && enabled) {
                drawCircle(
                    color = accentColor.copy(alpha = 0.26f),
                    radius = thumbRadius + 4.dp.toPx(),
                    center = Offset(centerX, thumbY)
                )
            }
            drawCircle(
                color = Color(0xFF0A0C12),
                radius = thumbRadius,
                center = Offset(centerX, thumbY)
            )
            drawCircle(
                color = Color.White,
                radius = thumbRadius - 1.5.dp.toPx(),
                center = Offset(centerX, thumbY)
            )
            drawCircle(
                color = if (enabled) accentColor else Color.White.copy(alpha = 0.50f),
                radius = thumbRadius - 0.6.dp.toPx(),
                center = Offset(centerX, thumbY),
                style = Stroke(width = 1.8.dp.toPx())
            )
        }

        // Frequency label at bottom
        Text(
            text = band.freqLabel,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 10.sp,
            color = Color.White.copy(alpha = 0.74f),
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.height(18.dp)
        )
    }
}

/**
 * Custom-drawn Compose Canvas horizontal slider for Bass Boost (0%–100%) and Volume Boost (100%–200%).
 * Renders a crisp dark-translucent track, smooth accent fill, and compact circular thumb while
 * consuming horizontal drag events so dragging never triggers right-drawer swipe-to-dismiss.
 */
@Composable
private fun OnyxHorizontalEffectSlider(
    label: String,
    valueText: String,
    fraction: Float,
    enabled: Boolean,
    accentColor: Color,
    onFractionChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnFractionChange by rememberUpdatedState(onFractionChange)
    val latestEnabled by rememberUpdatedState(enabled)

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(fraction.coerceIn(0f, 1f)) }
    var sliderWidthPx by remember { mutableFloatStateOf(1f) }

    val activeFraction = if (isDragging) dragFraction else fraction.coerceIn(0f, 1f)

    fun xToFraction(xPx: Float, widthPx: Float, insetPx: Float): Float {
        val usable = (widthPx - insetPx * 2f).coerceAtLeast(1f)
        return ((xPx - insetPx) / usable).coerceIn(0f, 1f)
    }

    Column(modifier = modifier) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = label,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.90f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = valueText,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                color = if (enabled) accentColor else Color.White.copy(alpha = 0.55f),
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .onSizeChanged { size ->
                    sliderWidthPx = size.width.toFloat().coerceAtLeast(1f)
                }
                .pointerInput(label) {
                    detectTapGestures { offset ->
                        if (!latestEnabled) return@detectTapGestures
                        val insetPx = 8.dp.toPx()
                        val next = xToFraction(offset.x, sliderWidthPx, insetPx)
                        dragFraction = next
                        latestOnFractionChange(next)
                    }
                }
                .pointerInput(label) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (!latestEnabled) return@detectHorizontalDragGestures
                            isDragging = true
                            val insetPx = 8.dp.toPx()
                            val next = xToFraction(offset.x, sliderWidthPx, insetPx)
                            dragFraction = next
                            latestOnFractionChange(next)
                        },
                        onDragEnd = { isDragging = false },
                        onDragCancel = { isDragging = false },
                        onHorizontalDrag = { change, _ ->
                            if (!latestEnabled) return@detectHorizontalDragGestures
                            change.consume()
                            val insetPx = 8.dp.toPx()
                            val next = xToFraction(change.position.x, sliderWidthPx, insetPx)
                            dragFraction = next
                            latestOnFractionChange(next)
                        }
                    )
                }
        ) {
            val centerY = size.height / 2f
            val insetPx = 8.dp.toPx()
            val startX = insetPx
            val endX = (size.width - insetPx).coerceAtLeast(startX + 1f)
            val usableWidth = endX - startX
            val trackHeight = 5.dp.toPx()
            val trackRadius = trackHeight / 2f
            val thumbX = startX + activeFraction * usableWidth

            // 1. Crisp dark-translucent visible track with subtle rim
            drawRoundRect(
                color = Color.White.copy(alpha = 0.17f),
                topLeft = Offset(startX, centerY - trackRadius),
                size = Size(usableWidth, trackHeight),
                cornerRadius = CornerRadius(trackRadius, trackRadius)
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.12f),
                topLeft = Offset(startX, centerY - trackRadius),
                size = Size(usableWidth, trackHeight),
                cornerRadius = CornerRadius(trackRadius, trackRadius),
                style = Stroke(width = 0.6.dp.toPx())
            )

            // 2. Smooth accent active fill
            val fillWidth = (thumbX - startX).coerceAtLeast(0f)
            if (fillWidth > 0.5f) {
                drawRoundRect(
                    color = if (enabled) accentColor else Color.White.copy(alpha = 0.45f),
                    topLeft = Offset(startX, centerY - trackRadius),
                    size = Size(fillWidth, trackHeight),
                    cornerRadius = CornerRadius(trackRadius, trackRadius)
                )
            }

            // 3. Compact crisp circular thumb
            val thumbRadius = if (isDragging) 7.5.dp.toPx() else 6.2.dp.toPx()
            if (isDragging && enabled) {
                drawCircle(
                    color = accentColor.copy(alpha = 0.28f),
                    radius = thumbRadius + 3.5.dp.toPx(),
                    center = Offset(thumbX, centerY)
                )
            }
            drawCircle(
                color = Color(0xFF0A0C12),
                radius = thumbRadius,
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = Color.White,
                radius = thumbRadius - 1.4.dp.toPx(),
                center = Offset(thumbX, centerY)
            )
            drawCircle(
                color = if (enabled) accentColor else Color.White.copy(alpha = 0.50f),
                radius = thumbRadius - 0.5.dp.toPx(),
                center = Offset(thumbX, centerY),
                style = Stroke(width = 1.6.dp.toPx())
            )
        }
    }
}
