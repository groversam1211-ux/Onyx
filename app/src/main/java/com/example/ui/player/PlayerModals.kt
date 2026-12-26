package com.example.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import android.content.res.Configuration
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.model.DecoderMode
import com.example.model.QuickActionItem
import com.example.model.formatDuration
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
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.onyxPlayerGlassSurface
import java.util.Locale
import kotlin.math.roundToInt

enum class ActivePlayerModal {
    NONE,
    PLAYBACK_SPEED,
    SLEEP_TIMER,
    CUSTOMISE_RIBBON
}

val PLAYBACK_SPEED_PRESETS = listOf(
    0.1f, 0.2f, 0.3f, 0.5f,
    0.75f, 1.0f, 1.25f, 1.5f,
    2.0f, 3.0f, 4.0f, 5.0f
)

@Composable
internal fun OnyxCenterPopupCard(
    isLandscape: Boolean,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = if (isLandscape) {
        PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    } else {
        PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    },
    content: @Composable ColumnScope.() -> Unit
) {
    val cardShape = RoundedCornerShape(if (isLandscape) 20.dp else 24.dp)
    val sizeModifier = if (isLandscape) {
        Modifier
            .width(372.dp)
            .widthIn(max = 372.dp)
            .heightIn(min = 198.dp)
    } else {
        Modifier
            .fillMaxWidth(0.88f)
            .widthIn(max = 344.dp)
            .heightIn(min = 228.dp)
    }

    val modalTheme = LocalOnyxThemeState.current
    val isM3eModal = modalTheme.isMaterialExpressive ||
        modalTheme.playerControlsTheme == com.example.model.PlayerControlsTheme.MATERIAL_EXPRESSIVE
    val m3Modal = remember(modalTheme.cinemaSafeAccent, modalTheme.m3Primary, isM3eModal) {
        if (isM3eModal) resolveM3eCinemaTokens(modalTheme.cinemaSafeAccent, modalTheme.m3Primary) else null
    }
    Box(
        propagateMinConstraints = true,
        modifier = modifier
            .then(sizeModifier)
            .clip(if (isM3eModal) RoundedCornerShape(if (isLandscape) 24.dp else 28.dp) else cardShape)
            .background(m3Modal?.surfaceContainerLow ?: Color(0xFF0C0C0C).copy(alpha = 0.88f))
            .then(
                if (m3Modal != null) {
                    Modifier.border(
                        1.dp,
                        m3Modal.hudHairline,
                        RoundedCornerShape(if (isLandscape) 24.dp else 28.dp)
                    )
                } else {
                    Modifier.border(1.dp, Color.White.copy(alpha = 0.15f), cardShape)
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.SpaceBetween,
            content = content
        )
    }
}

@Composable
fun PlaybackSpeedDialog(
    currentSpeed: Float,
    onSpeedChange: (Float) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 12 preset speeds arranged in a compact 4-column x 3-row grid
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isPortrait = !isLandscape
    val speedRows = PLAYBACK_SPEED_PRESETS.chunked(4)
    val latestOnSpeedChange by rememberUpdatedState(onSpeedChange)
    val density = LocalDensity.current
    val clampedSpeed = currentSpeed.coerceIn(0.10f, 5.00f)
    val speedFraction = ((clampedSpeed - 0.10f) / 4.90f).coerceIn(0f, 1f)
    val trackStrokePx = with(density) { (if (isLandscape) 3.5.dp else 4.dp).toPx() }
    val thumbRadiusPx = with(density) { (if (isLandscape) 6.dp else 7.dp).toPx() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        OnyxCenterPopupCard(
            isLandscape = isLandscape,
            modifier = Modifier.testTag("playback_speed_dialog")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(if (isPortrait) 7.dp else 8.dp))
                    Text(
                        text = stringResource(R.string.modal_playback_speed_title),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isPortrait) 15.sp else 16.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(if (isPortrait) 6.dp else 8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                            .padding(horizontal = if (isPortrait) 7.dp else 8.dp, vertical = 2.dp)
                            .testTag("playback_speed_badge")
                    ) {
                        Text(
                            text = formatSpeedLabel(currentSpeed),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = if (isPortrait) 11.5.sp else 12.sp,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Spacer(modifier = Modifier.width(if (isPortrait) 6.dp else 8.dp))
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(26.dp)
                            .testTag("playback_speed_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.cd_close_playback_speed),
                            tint = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isLandscape) 22.dp else 26.dp)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()

                            fun xToSpeed(x: Float): Float {
                                val left = thumbRadiusPx
                                val right = (size.width.toFloat() - thumbRadiusPx).coerceAtLeast(left + 1f)
                                val frac = ((x - left) / (right - left)).coerceIn(0f, 1f)
                                val raw = 0.10f + frac * 4.90f
                                return ((raw * 20f).roundToInt() / 20f).coerceIn(0.10f, 5.00f)
                            }

                            var lastDispatched = xToSpeed(down.position.x)
                            latestOnSpeedChange(lastDispatched)

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || !change.pressed) {
                                    change?.consume()
                                    break
                                }
                                change.consume()
                                val next = xToSpeed(change.position.x)
                                if (next != lastDispatched) {
                                    lastDispatched = next
                                    latestOnSpeedChange(next)
                                }
                            }
                        }
                    }
                    .testTag("playback_speed_slider")
            ) {
                val centerY = size.height * 0.5f
                val trackLeft = thumbRadiusPx
                val trackRight = (size.width - thumbRadiusPx).coerceAtLeast(trackLeft + 1f)
                val thumbX = trackLeft + speedFraction * (trackRight - trackLeft)

                drawLine(
                    color = Color.White.copy(alpha = 0.20f),
                    start = Offset(trackLeft, centerY),
                    end = Offset(trackRight, centerY),
                    strokeWidth = trackStrokePx,
                    cap = StrokeCap.Round
                )

                if (thumbX > trackLeft + 0.5f) {
                    drawLine(
                        color = Color.White,
                        start = Offset(trackLeft, centerY),
                        end = Offset(thumbX, centerY),
                        strokeWidth = trackStrokePx,
                        cap = StrokeCap.Round
                    )
                }

                drawCircle(
                    color = Color.White,
                    radius = thumbRadiusPx,
                    center = Offset(thumbX, centerY)
                )
            }

            val speedGridGap = if (isLandscape) 6.dp else 7.dp
            Column(
                verticalArrangement = Arrangement.spacedBy(speedGridGap),
                modifier = Modifier.fillMaxWidth()
            ) {
                speedRows.forEach { rowPresets ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(speedGridGap),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowPresets.forEach { preset ->
                            val active = isSpeedPresetActive(currentSpeed, preset)
                            val labelText = formatSpeedLabel(preset)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(if (isLandscape) 34.dp else 36.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (active) Color.White else Color.White.copy(alpha = 0.08f))
                                    .border(
                                        width = 1.dp,
                                        color = if (active) Color.White else Color.White.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(50)
                                    )
                                    .clickable { onSpeedChange(preset) }
                                    .padding(horizontal = 4.dp)
                                    .testTag("speed_preset_${labelText}")
                            ) {
                                Text(
                                    text = labelText,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.sp,
                                    color = if (active) Color.Black else Color.White,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlayerNetworkStreamDialog(
    onPlayStream: (url: String, title: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isPortrait = !isLandscape
    val clipboardManager = LocalClipboardManager.current
    var streamUrl by remember { mutableStateOf("") }
    var streamTitle by remember { mutableStateOf("") }
    var isTitleFocused by remember { mutableStateOf(false) }
    var isUrlFocused by remember { mutableStateOf(false) }
    val inputHeight = if (isLandscape) 38.dp else 42.dp
    val actionHeight = if (isLandscape) 34.dp else 38.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        OnyxCenterPopupCard(
            isLandscape = isLandscape,
            modifier = Modifier.testTag("player_network_stream_dialog")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Link,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(if (isPortrait) 7.dp else 8.dp))
                    Text(
                        text = stringResource(R.string.screen_title_network_stream),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = if (isPortrait) 15.sp else 16.sp,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(26.dp)
                        .testTag("player_network_stream_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.cd_close_network_stream),
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 7.dp else 8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(inputHeight)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(
                            width = 1.dp,
                            color = if (isTitleFocused) Color.White.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 12.dp)
                ) {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier.weight(1f)
                ) {
                    if (streamTitle.isEmpty()) {
                        Text(
                            text = stringResource(R.string.network_stream_title_optional),
                            fontFamily = SpaceGroteskFontFamily,
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.50f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = streamTitle,
                        onValueChange = { streamTitle = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = Color.White,
                            fontSize = 13.sp,
                            fontFamily = SpaceGroteskFontFamily
                        ),
                        cursorBrush = SolidColor(Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { isTitleFocused = it.isFocused }
                    )
                }
            }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(inputHeight)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(
                            width = 1.dp,
                            color = if (isUrlFocused) Color.White.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(start = 12.dp, end = 6.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (streamUrl.isEmpty()) {
                            Text(
                                text = stringResource(R.string.network_stream_url_label),
                                fontFamily = SpaceGroteskFontFamily,
                                fontSize = 13.sp,
                                color = Color.White.copy(alpha = 0.50f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = streamUrl,
                            onValueChange = { streamUrl = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = Color.White,
                                fontSize = 13.sp,
                                fontFamily = SpaceGroteskFontFamily
                            ),
                            cursorBrush = SolidColor(Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { isUrlFocused = it.isFocused }
                                .testTag("url_stream_input")
                        )
                    }
                    IconButton(
                        onClick = {
                            val clipText = clipboardManager.getText()?.text?.trim()
                            if (!clipText.isNullOrBlank()) {
                                streamUrl = clipText
                            }
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentPaste,
                            contentDescription = stringResource(R.string.cd_paste_url),
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(if (isPortrait) 8.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(actionHeight)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
                        .clickable(onClick = onDismiss)
                        .testTag("cancel_url_stream_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(actionHeight)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White)
                        .clickable {
                            if (streamUrl.isNotBlank()) {
                                onPlayStream(streamUrl, streamTitle)
                                onDismiss()
                            }
                        }
                        .testTag("play_url_stream_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_play_stream),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color.Black,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

fun isSpeedPresetActive(currentSpeed: Float, preset: Float): Boolean {
    if (!currentSpeed.isFinite() || !preset.isFinite()) return false
    return kotlin.math.abs(currentSpeed - preset) < 0.005f
}

fun formatSpeedLabel(speed: Float): String {
    val safe = if (speed.isFinite()) speed else 1.0f
    val rounded2 = (safe * 100f).roundToInt()
    return if (rounded2 % 10 == 0) {
        String.format(Locale.US, "%.1fx", safe)
    } else {
        String.format(Locale.US, "%.2fx", safe)
    }
}

private var lastChosenSleepPresetMinutes: Int? = null
private var lastCustomSleepMinutes: Int = 20

@Composable
fun SleepTimerDialog(
    remainingSec: Long?,
    sleepAtEnd: Boolean,
    onSelectMinutes: (Int?, Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isPortrait = !isLandscape
    val standardPresets = remember { setOf(15, 30, 45, 60, 90, 120) }
    val rowOneMinutes = remember { listOf(15, 30, 45) }
    val rowTwoMinutes = remember { listOf(60, 90, 120) }
    val hasTimedTimer = remainingSec != null && remainingSec > 0L && !sleepAtEnd
    val isOffSelected = !hasTimedTimer && !sleepAtEnd

    val activePresetMinutes = remember(remainingSec, sleepAtEnd) {
        if (!hasTimedTimer) {
            null
        } else {
            val sec = remainingSec!!
            val chosen = lastChosenSleepPresetMinutes
            if (chosen != null && chosen in standardPresets && sec <= chosen * 60L) {
                chosen
            } else {
                val ceilMinutes = ((sec + 59L) / 60L).toInt()
                if (ceilMinutes in standardPresets) ceilMinutes else null
            }
        }
    }
    val isCustomTimerActive = hasTimedTimer && activePresetMinutes == null

    var showCustomStepper by remember { mutableStateOf(false) }
    var customMinutes by remember {
        val initial = if (isCustomTimerActive && remainingSec != null) {
            ((remainingSec + 59L) / 60L).toInt().coerceIn(5, 360)
        } else {
            lastCustomSleepMinutes.coerceIn(5, 360)
        }
        mutableIntStateOf(initial)
    }

    val pillHeight = if (isLandscape) 36.dp else 40.dp
    val stepperButtonHeight = if (isLandscape) 34.dp else 36.dp
    val rowGap = if (isLandscape) 7.dp else 8.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        OnyxCenterPopupCard(
            isLandscape = isLandscape,
            modifier = Modifier.testTag("sleep_timer_dialog")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(if (isPortrait) 7.dp else 8.dp))
                    Text(
                        text = stringResource(R.string.modal_sleep_timer_title),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isPortrait) 15.sp else 16.sp,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (hasTimedTimer && remainingSec != null) {
                        Spacer(modifier = Modifier.width(if (isPortrait) 7.dp else 8.dp))
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .border(0.8.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                                .padding(
                                    horizontal = if (isPortrait) 7.dp else 8.dp,
                                    vertical = 2.dp
                                )
                                .testTag("sleep_timer_countdown_badge")
                        ) {
                            Text(
                                text = formatDuration(remainingSec * 1000L),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = if (isPortrait) 11.sp else 11.5.sp,
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(if (isPortrait) 6.dp else 8.dp))
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(26.dp)
                        .testTag("sleep_timer_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.cd_close_sleep_timer),
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                // Row 1: Off, 15m, 30m, 45m
                Row(
                    horizontalArrangement = Arrangement.spacedBy(rowGap),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OnyxSleepTimerPill(
                        label = stringResource(R.string.label_off),
                        selected = isOffSelected,
                        fontFamily = SpaceGroteskFontFamily,
                        pillHeight = pillHeight,
                        onClick = {
                            lastChosenSleepPresetMinutes = null
                            onSelectMinutes(null, false)
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sleep_timer_off_chip")
                    )

                    rowOneMinutes.forEach { mins ->
                        OnyxSleepTimerPill(
                            label = "${mins}m",
                            selected = activePresetMinutes == mins,
                            fontFamily = JetBrainsMonoFontFamily,
                            pillHeight = pillHeight,
                            onClick = {
                                lastChosenSleepPresetMinutes = mins
                                onSelectMinutes(mins, false)
                                onDismiss()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sleep_timer_${mins}m_chip")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(rowGap))

                // Row 2: 60m, 90m, 120m, Custom
                Row(
                    horizontalArrangement = Arrangement.spacedBy(rowGap),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowTwoMinutes.forEach { mins ->
                        OnyxSleepTimerPill(
                            label = "${mins}m",
                            selected = activePresetMinutes == mins,
                            fontFamily = JetBrainsMonoFontFamily,
                            pillHeight = pillHeight,
                            onClick = {
                                lastChosenSleepPresetMinutes = mins
                                onSelectMinutes(mins, false)
                                onDismiss()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sleep_timer_${mins}m_chip")
                        )
                    }

                    OnyxSleepTimerPill(
                        label = stringResource(R.string.label_custom),
                        selected = showCustomStepper || isCustomTimerActive,
                        fontFamily = SpaceGroteskFontFamily,
                        pillHeight = pillHeight,
                        onClick = { showCustomStepper = !showCustomStepper },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sleep_timer_custom_chip")
                    )
                }

                // Inline Custom duration stepper (min 5m, max 360m)
                AnimatedVisibility(
                    visible = showCustomStepper,
                    enter = fadeIn(tween(150)) + expandVertically(tween(180)),
                    exit = fadeOut(tween(120)) + shrinkVertically(tween(150))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (isPortrait) 6.dp else 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = rowGap)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                            .padding(
                                horizontal = if (isPortrait) 8.dp else 10.dp,
                                vertical = if (isPortrait) 6.dp else 8.dp
                            )
                            .testTag("sleep_timer_custom_stepper")
                    ) {
                        val canDecrement = customMinutes > 5
                        val canIncrement = customMinutes < 360

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .height(stepperButtonHeight)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (canDecrement) 0.10f else 0.04f))
                                .border(
                                    width = 1.dp,
                                    color = Color.White.copy(alpha = if (canDecrement) 0.22f else 0.10f),
                                    shape = CircleShape
                                )
                                .clickable(enabled = canDecrement) {
                                    customMinutes = (customMinutes - 5).coerceAtLeast(5)
                                }
                                .padding(horizontal = if (isPortrait) 10.dp else 12.dp)
                                .testTag("sleep_timer_custom_minus_button")
                        ) {
                            Text(
                                text = "-5m",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = if (canDecrement) 1f else 0.35f),
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Text(
                            text = "${customMinutes}m",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isPortrait) 13.sp else 14.sp,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sleep_timer_custom_readout")
                        )

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .height(stepperButtonHeight)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (canIncrement) 0.10f else 0.04f))
                                .border(
                                    width = 1.dp,
                                    color = Color.White.copy(alpha = if (canIncrement) 0.22f else 0.10f),
                                    shape = CircleShape
                                )
                                .clickable(enabled = canIncrement) {
                                    customMinutes = (customMinutes + 5).coerceAtMost(360)
                                }
                                .padding(horizontal = if (isPortrait) 10.dp else 12.dp)
                                .testTag("sleep_timer_custom_plus_button")
                        ) {
                            Text(
                                text = "+5m",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = if (canIncrement) 1f else 0.35f),
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .height(stepperButtonHeight)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable {
                                    val target = customMinutes.coerceIn(5, 360)
                                    lastChosenSleepPresetMinutes = null
                                    lastCustomSleepMinutes = target
                                    onSelectMinutes(target, false)
                                    onDismiss()
                                }
                                .padding(horizontal = if (isPortrait) 12.dp else 14.dp)
                                .testTag("sleep_timer_custom_set_button")
                        ) {
                            Text(
                                text = stringResource(R.string.action_set),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color.Black,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // Row 3: Full-width End of Video pill
            OnyxSleepTimerPill(
                label = stringResource(R.string.sleep_end_of_video),
                selected = sleepAtEnd,
                fontFamily = SpaceGroteskFontFamily,
                pillHeight = pillHeight,
                onClick = {
                    lastChosenSleepPresetMinutes = null
                    onSelectMinutes(null, true)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sleep_timer_end_of_video_chip")
            )
        }
    }
}

@Composable
private fun OnyxSleepTimerPill(
    label: String,
    selected: Boolean,
    fontFamily: FontFamily,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pillHeight: Dp = 40.dp
) {
    val sleepTheme = LocalOnyxThemeState.current
    val isM3eSleep = sleepTheme.isMaterialExpressive ||
        sleepTheme.playerControlsTheme == com.example.model.PlayerControlsTheme.MATERIAL_EXPRESSIVE
    val m3Sleep = remember(sleepTheme.cinemaSafeAccent, sleepTheme.m3Primary, isM3eSleep) {
        if (isM3eSleep) resolveM3eCinemaTokens(sleepTheme.cinemaSafeAccent, sleepTheme.m3Primary) else null
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(pillHeight)
            .clip(if (isM3eSleep) RoundedCornerShape(if (selected) 20.dp else 12.dp) else CircleShape)
            .background(
                when {
                    m3Sleep != null && selected -> m3Sleep.primaryContainer
                    m3Sleep != null -> m3Sleep.surfaceContainerHigh
                    selected -> Color.White
                    else -> Color.White.copy(alpha = 0.08f)
                }
            )
            .then(
                if (isM3eSleep) Modifier
                else Modifier.border(
                    width = 1.dp,
                    color = if (selected) Color.White else Color.White.copy(alpha = 0.22f),
                    shape = CircleShape
                )
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp)
    ) {
        Text(
            text = label,
            fontFamily = fontFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 12.sp,
            color = when {
                m3Sleep != null && selected -> m3Sleep.onPrimaryContainer
                m3Sleep != null -> m3Sleep.onSurfaceVariant
                selected -> Color.Black
                else -> Color.White
            },
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun CustomiseRibbonDialog(
    pinnedItems: List<QuickActionItem>,
    onToggleItem: (QuickActionItem) -> Unit,
    onMoveItem: (QuickActionItem, Int) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val filteredPinned = pinnedItems.filter { it != QuickActionItem.DECODER_BADGE }
    val orderedItems = filteredPinned + QuickActionItem.entries.filter {
        it !in filteredPinned && it != QuickActionItem.CUSTOMISE_ITEMS && it != QuickActionItem.DECODER_BADGE
    }
    val ribbonTheme = LocalOnyxThemeState.current
    val isM3eRibbon = ribbonTheme.isMaterialExpressive ||
        ribbonTheme.playerControlsTheme == com.example.model.PlayerControlsTheme.MATERIAL_EXPRESSIVE
    val m3Ribbon = remember(ribbonTheme.cinemaSafeAccent, ribbonTheme.m3Primary, isM3eRibbon) {
        if (isM3eRibbon) resolveM3eCinemaTokens(ribbonTheme.cinemaSafeAccent, ribbonTheme.m3Primary) else null
    }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(if (isM3eRibbon) 28.dp else 24.dp))
                .background(m3Ribbon?.surfaceContainerLow ?: Color(0xF0141418))
                .then(
                    if (m3Ribbon != null) {
                        Modifier.border(1.dp, m3Ribbon.hudHairline, RoundedCornerShape(28.dp))
                    } else {
                        Modifier.border(0.8.dp, Color(0xFF2E2E36), RoundedCornerShape(24.dp))
                    }
                )
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.modal_customize_ribbon_title),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Check, contentDescription = stringResource(R.string.action_done), tint = Color.White)
                }
            }

            Text(
                text = stringResource(R.string.modal_customize_ribbon_hint),
                fontSize = 12.sp,
                color = TextSecondary,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
            )

            Column(
                modifier = Modifier
                    .height(310.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                orderedItems.forEach { item ->
                    val checked = pinnedItems.contains(item)
                    val pinnedIdx = pinnedItems.indexOf(item)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (checked) Color(0xFF202026) else Color(0xFF151519))
                            .border(0.6.dp, if (checked) Color(0xFF34343E) else Color(0xFF222228), RoundedCornerShape(12.dp))
                            .clickable { onToggleItem(item) }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggleItem(item) },
                            colors = CheckboxDefaults.colors(
                                checkedColor = Color.White,
                                checkmarkColor = Color.Black
                            )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = item.localizedLabel(),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = if (checked) TextPrimary else TextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        if (checked) {
                            IconButton(
                                onClick = { onMoveItem(item, -1) },
                                enabled = pinnedIdx > 0,
                                modifier = Modifier
                                    .size(30.dp)
                                    .testTag("ribbon_move_up_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowUp,
                                    contentDescription = stringResource(R.string.cd_move_up),
                                    tint = if (pinnedIdx > 0) TextPrimary else Color(0xFF484850),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onMoveItem(item, 1) },
                                enabled = pinnedIdx >= 0 && pinnedIdx < pinnedItems.lastIndex,
                                modifier = Modifier
                                    .size(30.dp)
                                    .testTag("ribbon_move_down_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = stringResource(R.string.cd_move_down),
                                    tint = if (pinnedIdx >= 0 && pinnedIdx < pinnedItems.lastIndex) TextPrimary else Color(0xFF484850),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
