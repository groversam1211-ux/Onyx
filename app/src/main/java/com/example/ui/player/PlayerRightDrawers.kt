package com.example.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.StereoMode
import com.example.model.SubtitleBorderStyle
import com.example.model.SubtitleColorOption
import com.example.model.SubtitleCustomization
import com.example.model.TrackItem
import com.example.model.formatSyncOffsetSec
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NocturneAmber
import com.example.ui.theme.NocturneBorder
import com.example.ui.theme.NocturneCard
import com.example.ui.theme.NocturneCardElevated
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.NocturneCyan
import com.example.ui.theme.NocturneViolet
import com.example.ui.theme.OledBlack
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

enum class ActiveRightDrawer {
    NONE,
    AUDIO_TRACK,
    SUBTITLE,
    MORE_POWER_GRID,
    DISPLAY_SETTINGS,
    PLAYLISTS,
    BOOKMARKS,
    MEDIA_INFO,
    CONTROLS_GESTURES,
    PRO_EQUALIZER
}

/**
 * Shared 80%-Height Floating Glass Side Tile for Audio, Subtitles, and Player Tools (`⋮`) menus:
 * - Width: 300.dp
 * - Height: Strictly 80% of screen height (Modifier.fillMaxHeight(0.80f))
 * - Outer Safe Margins: Modifier.statusBarsPadding().padding(top = 8.dp, bottom = 12.dp, end = 14.dp)
 * - Tile Styling: RoundedCornerShape(22.dp), smoked glass surface (#141418 at 94% alpha) with 0.8dp #2E2E36 border and shadow
 * - Internal Padding & Scroll: 14.dp uniform internal padding with body wrapped in verticalScroll(rememberScrollState())
 */
@Composable
fun PlayerFloatingSideTile(
    title: String,
    icon: ImageVector,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    headerTrailingContent: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val tileShape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 8.dp, bottom = 12.dp, end = 14.dp)
            .width(300.dp)
            .fillMaxHeight(0.80f)
            .shadow(elevation = 16.dp, shape = tileShape)
            .clip(tileShape)
            .background(Color(0xF0141418))
            .border(width = 0.8.dp, color = Color(0xFF2E2E36), shape = tileShape)
            .clickable(enabled = true, onClick = {}) // Prevent tap-through to video
            .padding(14.dp)
    ) {
        // Tile Header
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
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color.White
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                headerTrailingContent?.invoke()
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF222228))
                        .testTag("close_right_drawer_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Drawer",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = Color(0xFF2E2E36), thickness = 0.6.dp)
        Spacer(modifier = Modifier.height(10.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            content()
        }
    }
}

@Composable
fun RightFrostedGlassDrawerContainer(
    title: String,
    icon: ImageVector,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    PlayerFloatingSideTile(
        title = title,
        icon = icon,
        onClose = onClose,
        modifier = modifier,
        content = content
    )
}

@Composable
fun AudioTrackRightDrawer(
    tracks: List<TrackItem>,
    isAudioDisabled: Boolean,
    swAudioPreferred: Boolean,
    externalAudioName: String?,
    stereoMode: StereoMode,
    audioSyncOffsetMs: Long,
    avSyncEnabled: Boolean,
    virtualVolume: Float,
    isBoostEnabled: Boolean,
    dialogueDrcEnabled: Boolean,
    onSelectTrack: (TrackItem) -> Unit,
    onSetAudioDisabled: (Boolean) -> Unit,
    onToggleSwAudio: (Boolean) -> Unit,
    onOpenExternalAudio: () -> Unit,
    onClearExternalAudio: () -> Unit,
    onSelectStereoMode: (StereoMode) -> Unit,
    onAdjustAudioSync: (Long) -> Unit,
    onResetAudioSync: () -> Unit,
    onToggleAvSync: (Boolean) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleBoostEnabled: (Boolean) -> Unit,
    onToggleDialogueDrc: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var stereoExpanded by remember { mutableStateOf(false) }

    RightFrostedGlassDrawerContainer(
        title = "Audio Track & DSP",
        icon = Icons.Default.MusicNote,
        onClose = onClose,
        modifier = Modifier.testTag("audio_right_drawer")
    ) {
        // 1. Use SW audio decoder Checkbox Row right below header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(NocturneCard)
                .clickable { onToggleSwAudio(!swAudioPreferred) }
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("use_sw_audio_checkbox")
        ) {
            Checkbox(
                checked = swAudioPreferred,
                onCheckedChange = onToggleSwAudio,
                colors = CheckboxDefaults.colors(checkedColor = NocturneViolet)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Use SW audio decoder",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = TextPrimary
                )
                Text(
                    text = "Prioritize CPU decoding for surround tracks",
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            }
        }

        // 2. Embedded Audio Track Selector
        Text(
            text = "AUDIO TRACK",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            color = TextMuted
        )

        if (tracks.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (!isAudioDisabled && externalAudioName == null) NocturneViolet.copy(alpha = 0.2f) else NocturneCard)
                    .clickable { onSetAudioDisabled(false) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                RadioButton(
                    selected = !isAudioDisabled && externalAudioName == null,
                    onClick = { onSetAudioDisabled(false) },
                    colors = RadioButtonDefaults.colors(selectedColor = NocturneCyan)
                )
                Column {
                    Text("Track 1 • Default Audio", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextPrimary)
                    Text("AAC • Stereo 2.0 • 320 kbps", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = TextSecondary)
                }
            }
        } else {
            tracks.forEach { track ->
                val selected = track.isSelected && !isAudioDisabled && externalAudioName == null
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) NocturneViolet.copy(alpha = 0.2f) else NocturneCard)
                        .clickable { onSelectTrack(track) }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    RadioButton(
                        selected = selected,
                        onClick = { onSelectTrack(track) },
                        colors = RadioButtonDefaults.colors(selectedColor = NocturneCyan)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.label,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = track.codecInfo,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Disable Audio / Mute Track radio option
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (isAudioDisabled) NocturneCoral.copy(alpha = 0.16f) else NocturneCard)
                .clickable { onSetAudioDisabled(true) }
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("disable_audio_radio")
        ) {
            RadioButton(
                selected = isAudioDisabled,
                onClick = { onSetAudioDisabled(true) },
                colors = RadioButtonDefaults.colors(selectedColor = NocturneCoral)
            )
            Text(
                text = "Disable Audio / Mute Track",
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                color = if (isAudioDisabled) NocturneCoral else TextSecondary
            )
        }

        // 3. Open External Audio File
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(NocturneCardElevated)
                .border(1.dp, NocturneBorder, RoundedCornerShape(14.dp))
                .clickable { onOpenExternalAudio() }
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("open_external_audio_button")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = "Open Audio",
                    tint = NocturneCyan,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Open",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = externalAudioName ?: "Load external .mp3, .aac, .flac, .m4a",
                        fontSize = 11.sp,
                        color = if (externalAudioName != null) NocturneCyan else TextSecondary,
                        maxLines = 1
                    )
                }
            }
            if (externalAudioName != null) {
                IconButton(onClick = onClearExternalAudio, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Clear External Audio", tint = NocturneCoral)
                }
            }
        }

        // 4. Stereo mode Selector
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(NocturneCard)
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { stereoExpanded = !stereoExpanded }
            ) {
                Text(
                    text = "Stereo mode",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = TextPrimary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stereoMode.label,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = NocturneCyan
                    )
                    Icon(
                        imageVector = if (stereoExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StereoMode.entries.forEach { mode ->
                    val active = stereoMode == mode
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) NocturneViolet else NocturneCardElevated)
                            .border(1.dp, if (active) NocturneCyan else NocturneBorder, RoundedCornerShape(10.dp))
                            .clickable { onSelectStereoMode(mode) }
                            .padding(vertical = 7.dp)
                            .testTag("stereo_mode_${mode.name.lowercase()}")
                    ) {
                        Text(
                            text = mode.label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 5. Synchronization Stepper (- 0.00s +) & AV sync Toggle
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(NocturneCard)
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Synchronization",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = TextPrimary
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(NocturneCardElevated)
                            .border(1.dp, NocturneBorder, CircleShape)
                            .clickable { onAdjustAudioSync(-50L) }
                            .testTag("audio_sync_minus")
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "-0.05s", tint = TextPrimary, modifier = Modifier.size(16.dp))
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(NocturneViolet.copy(alpha = 0.22f))
                            .border(1.dp, NocturneViolet, CircleShape)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onResetAudioSync()
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("audio_sync_reset_pill")
                    ) {
                        Text(
                            text = formatSyncOffsetSec(audioSyncOffsetMs),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (audioSyncOffsetMs != 0L) NocturneAmber else TextPrimary
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(NocturneCardElevated)
                            .border(1.dp, NocturneBorder, CircleShape)
                            .clickable { onAdjustAudioSync(50L) }
                            .testTag("audio_sync_plus")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "+0.05s", tint = TextPrimary, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleAvSync(!avSyncEnabled) }
            ) {
                Checkbox(
                    checked = avSyncEnabled,
                    onCheckedChange = onToggleAvSync,
                    colors = CheckboxDefaults.colors(checkedColor = NocturneCyan)
                )
                Text(
                    text = "AV sync",
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 13.sp,
                    color = TextPrimary
                )
            }
        }

        // 6. 200% Volume Boost & Night Dialogue Clarity (DRC)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(NocturneCard)
                .padding(12.dp)
        ) {
            val volPct = (virtualVolume * 100f).roundToInt().coerceIn(0, 200)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Volume Boost (Up to 200%)",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = TextPrimary
                )
                Text(
                    text = "$volPct%",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = if (volPct > 100) NocturneAmber else NocturneCyan
                )
            }
            Slider(
                value = virtualVolume.coerceIn(0f, 2.0f),
                onValueChange = { raw ->
                    if (raw > 1.0f && !isBoostEnabled) {
                        onToggleBoostEnabled(true)
                    }
                    onVolumeChange(raw)
                },
                valueRange = 0f..2.0f,
                colors = SliderDefaults.colors(
                    thumbColor = if (volPct > 100) NocturneAmber else NocturneCyan,
                    activeTrackColor = if (volPct > 100) NocturneAmber else NocturneViolet
                )
            )

            HorizontalDivider(color = NocturneBorder)
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Dialogue Isolation / Night DRC",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = "Boosts 1kHz–3.5kHz vocals & tames loud peaks",
                        fontSize = 11.sp,
                        color = TextSecondary
                    )
                }
                Switch(
                    checked = dialogueDrcEnabled,
                    onCheckedChange = onToggleDialogueDrc,
                    colors = SwitchDefaults.colors(checkedThumbColor = NocturneAmber)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubtitleRightDrawer(
    tracks: List<TrackItem>,
    subtitlesEnabled: Boolean,
    externalSubtitleName: String?,
    subtitleSyncOffsetMs: Long,
    subtitleSpeedMultiplier: Float,
    customization: SubtitleCustomization,
    onToggleSubtitles: (Boolean) -> Unit,
    onSelectTrack: (TrackItem) -> Unit,
    onOpenExternalSubtitle: () -> Unit,
    onAdjustSubtitleSync: (Long) -> Unit,
    onResetSubtitleSync: () -> Unit,
    onSubtitleSpeedChange: (Float) -> Unit,
    onUpdateCustomization: ((SubtitleCustomization) -> SubtitleCustomization) -> Unit,
    onClose: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var customizationExpanded by remember { mutableStateOf(true) }

    RightFrostedGlassDrawerContainer(
        title = "Subtitles & Styling",
        icon = Icons.Default.Subtitles,
        onClose = onClose,
        modifier = Modifier.testTag("subtitle_right_drawer")
    ) {
        // 1. Embedded & External Subtitle Tracks List
        Text(
            text = "SUBTITLE TRACKS",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            color = TextMuted
        )

        // Built-In / External Active Track
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (subtitlesEnabled) NocturneViolet.copy(alpha = 0.22f) else NocturneCard)
                .clickable { onToggleSubtitles(true) }
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            RadioButton(
                selected = subtitlesEnabled,
                onClick = { onToggleSubtitles(true) },
                colors = RadioButtonDefaults.colors(selectedColor = NocturneCyan)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = externalSubtitleName ?: "English • Nocturne Live Timed Cues",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = TextPrimary
                )
                Text(
                    text = if (externalSubtitleName != null) "External Subtitle Overlay" else "SRT / VTT 60fps Overlay Engine",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = NocturneCyan
                )
            }
        }

        tracks.forEach { track ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (track.isSelected && subtitlesEnabled) NocturneViolet.copy(alpha = 0.2f) else NocturneCard)
                    .clickable {
                        onToggleSubtitles(true)
                        onSelectTrack(track)
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                RadioButton(
                    selected = track.isSelected && subtitlesEnabled,
                    onClick = {
                        onToggleSubtitles(true)
                        onSelectTrack(track)
                    }
                )
                Text(
                    text = "${track.label} (${track.language})",
                    fontSize = 13.sp,
                    color = TextPrimary
                )
            }
        }

        // Off radio option
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (!subtitlesEnabled) NocturneCoral.copy(alpha = 0.16f) else NocturneCard)
                .clickable { onToggleSubtitles(false) }
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("subtitle_off_radio")
        ) {
            RadioButton(
                selected = !subtitlesEnabled,
                onClick = { onToggleSubtitles(false) },
                colors = RadioButtonDefaults.colors(selectedColor = NocturneCoral)
            )
            Text(
                text = "Off (Disable Subtitles)",
                fontSize = 13.sp,
                color = if (!subtitlesEnabled) NocturneCoral else TextSecondary
            )
        }

        // 2. Open External Subtitle File (.srt, .vtt, .ass, .ssa)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(NocturneCardElevated)
                .border(1.dp, NocturneBorder, RoundedCornerShape(14.dp))
                .clickable { onOpenExternalSubtitle() }
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("open_external_subtitle_button")
        ) {
            Icon(
                imageVector = Icons.Default.FolderOpen,
                contentDescription = "Open Subtitle",
                tint = NocturneCyan,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "Open",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = TextPrimary
                )
                Text(
                    text = "Import .srt, .vtt, .ass, .ssa subtitle file",
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            }
        }

        // 3. Synchronization Stepper (- 0.00s +)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(NocturneCard)
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Synchronization",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = TextPrimary
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(NocturneCardElevated)
                            .border(1.dp, NocturneBorder, CircleShape)
                            .clickable { onAdjustSubtitleSync(-100L) }
                            .testTag("sub_sync_minus")
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "-0.10s", tint = TextPrimary, modifier = Modifier.size(16.dp))
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(NocturneViolet.copy(alpha = 0.22f))
                            .border(1.dp, NocturneViolet, CircleShape)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onResetSubtitleSync()
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("sub_sync_reset_pill")
                    ) {
                        Text(
                            text = formatSyncOffsetSec(subtitleSyncOffsetMs),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = if (subtitleSyncOffsetMs != 0L) NocturneAmber else TextPrimary
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(NocturneCardElevated)
                            .border(1.dp, NocturneBorder, CircleShape)
                            .clickable { onAdjustSubtitleSync(100L) }
                            .testTag("sub_sync_plus")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "+0.10s", tint = TextPrimary, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 4. Speed Multiplier (50% to 200%)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Speed",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = TextPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(NocturneCardElevated)
                            .clickable { onSubtitleSpeedChange((subtitleSpeedMultiplier - 0.02f).coerceIn(0.5f, 2.0f)) }
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Slower", tint = TextPrimary, modifier = Modifier.size(14.dp))
                    }
                    Text(
                        text = String.format(Locale.US, "%.1f%%", subtitleSpeedMultiplier * 100f),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = NocturneCyan,
                        modifier = Modifier.clickable { onSubtitleSpeedChange(1.0f) }
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(NocturneCardElevated)
                            .clickable { onSubtitleSpeedChange((subtitleSpeedMultiplier + 0.02f).coerceIn(0.5f, 2.0f)) }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Faster", tint = TextPrimary, modifier = Modifier.size(14.dp))
                    }
                }
            }
            Slider(
                value = subtitleSpeedMultiplier,
                onValueChange = { onSubtitleSpeedChange(it) },
                valueRange = 0.5f..2.0f,
                colors = SliderDefaults.colors(
                    thumbColor = NocturneCyan,
                    activeTrackColor = NocturneViolet
                )
            )
        }

        // 5. Panel & Customization Live Styling Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(NocturneCard)
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { customizationExpanded = !customizationExpanded }
            ) {
                Text(
                    text = "Panel & Customization",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = NocturneCyan
                )
                Icon(
                    imageVector = if (customizationExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = TextSecondary
                )
            }

            AnimatedVisibility(visible = customizationExpanded) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    // Font Size Slider (14.sp to 42.sp)
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Font Size", fontSize = 12.sp, color = TextSecondary)
                        Text(
                            text = "${customization.fontSizeSp.roundToInt()} sp",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = TextPrimary
                        )
                    }
                    Slider(
                        value = customization.fontSizeSp,
                        onValueChange = { sz -> onUpdateCustomization { it.copy(fontSizeSp = sz) } },
                        valueRange = 14f..42f,
                        colors = SliderDefaults.colors(thumbColor = NocturneCyan, activeTrackColor = NocturneViolet)
                    )

                    // Text Color Swatches
                    Text("Text Color", fontSize = 12.sp, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SubtitleColorOption.entries.forEach { colorOpt ->
                            val isSelected = customization.textColorHex == colorOpt.hexColor
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(colorOpt.hexColor))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) NocturneViolet else OledBlack,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        onUpdateCustomization { it.copy(textColorHex = colorOpt.hexColor) }
                                    }
                                    .testTag("sub_color_${colorOpt.name.lowercase()}")
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = colorOpt.label,
                                        tint = OledBlack,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Background & Border Style
                    Text("Background & Border Style", fontSize = 12.sp, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SubtitleBorderStyle.entries.forEach { style ->
                            val active = customization.borderStyle == style
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) NocturneViolet else NocturneCardElevated)
                                    .border(1.dp, if (active) NocturneCyan else NocturneBorder, RoundedCornerShape(10.dp))
                                    .clickable { onUpdateCustomization { it.copy(borderStyle = style) } }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = style.label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Background Opacity Slider (0% to 90%)
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Background Opacity", fontSize = 12.sp, color = TextSecondary)
                        Text(
                            text = "${(customization.backgroundOpacity * 100f).roundToInt()}%",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = TextPrimary
                        )
                    }
                    Slider(
                        value = customization.backgroundOpacity,
                        onValueChange = { op -> onUpdateCustomization { it.copy(backgroundOpacity = op) } },
                        valueRange = 0f..0.90f,
                        colors = SliderDefaults.colors(thumbColor = NocturneCyan, activeTrackColor = NocturneViolet)
                    )

                    // Bottom Margin / Vertical Position Slider (12.dp to 140.dp)
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Bottom Margin (Vertical Position)", fontSize = 12.sp, color = TextSecondary)
                        Text(
                            text = "${customization.bottomMarginDp.roundToInt()} dp",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = TextPrimary
                        )
                    }
                    Slider(
                        value = customization.bottomMarginDp,
                        onValueChange = { dpVal -> onUpdateCustomization { it.copy(bottomMarginDp = dpVal) } },
                        valueRange = 12f..140f,
                        colors = SliderDefaults.colors(thumbColor = NocturneCyan, activeTrackColor = NocturneViolet)
                    )

                    // Bold Text Toggle
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Bold Subtitle Typography", fontSize = 13.sp, color = TextPrimary)
                        Switch(
                            checked = customization.isBold,
                            onCheckedChange = { bold -> onUpdateCustomization { it.copy(isBold = bold) } }
                        )
                    }
                }
            }
        }
    }
}
