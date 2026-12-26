package com.example.ui.player

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.ui.components.OnyxSwitch
import com.example.ui.theme.LocalOnyxThemeState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.heightIn
import com.example.player.OnyxAssSupport
import com.example.player.resolveLanguageName
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.OnyxCustomFontManager
import com.example.locale.OnyxLocaleManager
import com.example.model.AppFontPreset
import com.example.model.StereoMode
import com.example.model.SubtitleBorderStyle
import com.example.model.SubtitleColorOption
import com.example.model.SubtitleCustomization
import com.example.model.TrackItem
import com.example.model.formatSyncOffsetSec
import com.example.model.withUniqueLazyKeys
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NocturneAmber
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.NocturneCyan
import com.example.ui.theme.NocturneViolet
import com.example.ui.theme.OledBlack
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.resolveBuiltInFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

enum class ActiveRightDrawer {
    NONE,
    AUDIO_TRACK,
    SUBTITLE,
    ONLINE_SUBTITLE_SEARCH,
    MORE_POWER_GRID,
    DISPLAY_SETTINGS,
    PLAYLISTS,
    BOOKMARKS,
    CHAPTERS,
    MEDIA_INFO,
    CONTROLS_GESTURES,
    PRO_EQUALIZER
}

/**
 * Section 2.2: Frameless Right-Side Scrim Geometry (No Boxed Card or Borders):
 * - Full-height right-aligned overlay covering the right 48% of the screen in Landscape (78% in Portrait)
 * - Backed by a smooth horizontal gradient:
 *   Brush.horizontalGradient(colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.92f)))
 * - Uses Modifier.statusBarsPadding().navigationBarsPadding().padding(start = 32.dp, end = 20.dp, top = 16.dp, bottom = 16.dp)
 * - Vertically scrollable content (verticalScroll)
 */
@Composable
fun PlayerFloatingSideTile(
    title: String,
    icon: ImageVector? = null,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    useLazyContainer: Boolean = false,
    titleTrailingContent: (@Composable () -> Unit)? = null,
    headerTrailingContent: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isM3eDrawer = onyxTheme.isMaterialExpressive ||
        onyxTheme.playerControlsTheme == com.example.model.PlayerControlsTheme.MATERIAL_EXPRESSIVE
    val m3Tokens = remember(onyxTheme.cinemaSafeAccent, onyxTheme.m3Primary, isM3eDrawer) {
        if (isM3eDrawer) resolveM3eCinemaTokens(onyxTheme.cinemaSafeAccent, onyxTheme.m3Primary) else null
    }
    val isEndeDrawer = !isM3eDrawer && onyxTheme.playerControlsTheme == com.example.model.PlayerControlsTheme.ENDE
    val endeTokens = if (isEndeDrawer) com.example.ui.theme.DefaultEndeHudTokens else null
    if (LocalIsPortraitPlayerBottomSheet.current) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .then(
                    if (useLazyContainer) Modifier else Modifier.verticalScroll(rememberScrollState())
                )
        ) {
            if (title.isNotEmpty() || headerTrailingContent != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        Text(
                            text = title,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            color = m3Tokens?.onSurface ?: endeTokens?.iconTint ?: Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (titleTrailingContent != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            titleTrailingContent()
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        headerTrailingContent?.invoke()
                        if (m3Tokens != null) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(m3Tokens.closeButtonBg)
                                    .clickable(onClick = onClose)
                                    .testTag("close_right_drawer_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.cd_close_overlay),
                                    tint = m3Tokens.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else if (endeTokens != null) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(endeTokens.capsuleFill)
                                    .border(endeTokens.capsuleBorderWidth, endeTokens.capsuleBorder, CircleShape)
                                    .clickable(onClick = onClose)
                                    .testTag("close_right_drawer_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.cd_close_overlay),
                                    tint = endeTokens.iconTint,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = onClose,
                                modifier = Modifier
                                    .size(28.dp)
                                    .testTag("close_right_drawer_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.cd_close_overlay),
                                    tint = Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            content()
        }
        return
    }
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val widthFraction = if (isPortrait) 0.78f else 0.46f
    val noRippleSource = remember { MutableInteractionSource() }
    val drawerShape = if (isM3eDrawer) {
        RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)
    } else null

    Box(
        modifier = modifier
            .fillMaxHeight()
            .fillMaxWidth(widthFraction)
            .then(
                if (m3Tokens != null && drawerShape != null) {
                    Modifier
                        .clip(drawerShape)
                        .background(m3Tokens.surfaceContainerLow)
                } else {
                    Modifier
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
                }
            )
            .clickable(
                interactionSource = noRippleSource,
                indication = null,
                onClick = {} // Prevent taps inside the right overlay from bubbling to the video canvas
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = if (isM3eDrawer) 24.dp else 38.dp,
                    end = 22.dp,
                    top = 20.dp,
                    bottom = 16.dp
                )
                .then(
                    if (useLazyContainer) Modifier else Modifier.verticalScroll(rememberScrollState())
                )
        ) {
        if (title.isNotEmpty() || headerTrailingContent != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = title,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = m3Tokens?.onSurface ?: endeTokens?.iconTint ?: Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (titleTrailingContent != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        titleTrailingContent()
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    headerTrailingContent?.invoke()
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(if (isM3eDrawer) 34.dp else if (endeTokens != null) 32.dp else 28.dp)
                            .clip(CircleShape)
                            .then(
                                when {
                                    m3Tokens != null -> Modifier.background(m3Tokens.closeButtonBg)
                                    endeTokens != null -> Modifier
                                        .background(endeTokens.capsuleFill)
                                        .border(endeTokens.capsuleBorderWidth, endeTokens.capsuleBorder, CircleShape)
                                    else -> Modifier
                                }
                            )
                            .clickable(onClick = onClose)
                            .testTag("close_right_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.cd_close_overlay),
                            tint = m3Tokens?.onSurfaceVariant ?: endeTokens?.iconTint ?: Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(if (endeTokens != null) 17.dp else 18.dp)
                        )
                    }
                }
            }
        }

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
private fun MinimalRadioIndicator(selected: Boolean) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(18.dp)
            .clip(CircleShape)
            .border(
                width = 1.5.dp,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.38f),
                shape = CircleShape
            )
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}

@Composable
fun AudioTrackRightDrawer(
    tracks: List<TrackItem>,
    isAudioDisabled: Boolean,
    swAudioPreferred: Boolean,
    externalAudioName: String?,
    stereoMode: StereoMode,
    virtualVolume: Float,
    isBoostEnabled: Boolean,
    dialogueDrcEnabled: Boolean,
    onSelectTrack: (TrackItem) -> Unit,
    onSetAudioDisabled: (Boolean) -> Unit,
    onToggleSwAudio: (Boolean) -> Unit,
    onOpenExternalAudio: () -> Unit,
    onClearExternalAudio: () -> Unit,
    onSelectStereoMode: (StereoMode) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleBoostEnabled: (Boolean) -> Unit,
    onToggleDialogueDrc: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    var stereoExpanded by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val localizedContext = remember(context) { OnyxLocaleManager.getLocalizedContext(context) }

    // Point 3.2: Pre-compute & remember Audio Track labels & language names outside composition scroll frames
    val audioTracks = remember(tracks, localizedContext) {
        tracks.mapIndexed { idx, track ->
            val resolvedLang = resolveLanguageName(track.language)
            val displayLabel = when {
                track.label.isNotBlank() && resolvedLang != null && !track.label.contains(resolvedLang, ignoreCase = true) ->
                    "${track.label} - $resolvedLang"
                track.label.isNotBlank() -> track.label
                resolvedLang != null -> resolvedLang
                else -> localizedContext.getString(R.string.player_audio_track_index, idx + 1)
            }
            track.copy(label = displayLabel)
        }
    }

    PlayerFloatingSideTile(
        title = stringResource(R.string.ribbon_audio),
        icon = Icons.Default.MusicNote,
        onClose = onClose,
        useLazyContainer = true,
        modifier = Modifier.testTag("audio_right_drawer")
    ) {
        val keyedAudioTracks = remember(audioTracks) {
            audioTracks.withUniqueLazyKeys { "audio_track_${it.id}" }
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            // 1. Active / Available Audio Tracks with stable key and fixed height rows
            if (keyedAudioTracks.isEmpty()) {
                item(key = "default_audio_track") {
                    val selected = !isAudioDisabled && externalAudioName == null
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .clickable { onSetAudioDisabled(false) }
                            .padding(vertical = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.player_audio_track_index, 1),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 15.sp,
                            color = Color.White,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        )
                        MinimalRadioIndicator(selected = selected)
                    }
                }
            } else {
                items(
                    items = keyedAudioTracks,
                    key = { it.second }
                ) { (track, _) ->
                    val selected = track.isSelected && !isAudioDisabled && externalAudioName == null
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .clickable { onSelectTrack(track) }
                            .padding(vertical = 12.dp)
                    ) {
                        Text(
                            text = track.label,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 15.sp,
                            color = Color.White,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        )
                        MinimalRadioIndicator(selected = selected)
                    }
                }
            }

            // 2. Disable Audio / Mute Track
            item(key = "disable_audio_track") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSetAudioDisabled(true) }
                        .padding(vertical = 14.dp)
                        .testTag("disable_audio_radio")
                ) {
                    Text(
                        text = stringResource(R.string.audio_disable_mute_track),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = if (isAudioDisabled) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 15.sp,
                        color = if (isAudioDisabled) NocturneCoral else Color.White,
                        modifier = Modifier.weight(1f).padding(end = 12.dp)
                    )
                    MinimalRadioIndicator(selected = isAudioDisabled)
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.12f), thickness = 0.5.dp)
            }

            // 3..7 Audio Settings Controls
            item(key = "audio_controls_footer") {
                Column(modifier = Modifier.fillMaxWidth()) {

        // 3. Use SW Audio Decoder (Clean borderless toggle switch row)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleSwAudio(!swAudioPreferred) }
                .padding(vertical = 14.dp)
                .testTag("use_sw_audio_checkbox")
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = stringResource(R.string.audio_use_sw_decoder),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    color = Color.White
                )
                Text(
                    text = stringResource(R.string.audio_sw_decoder_desc),
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.55f)
                )
            }
            OnyxSwitch(
                checked = swAudioPreferred,
                onCheckedChange = onToggleSwAudio
            )
        }

        // 4. Open External Audio Track
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenExternalAudio() }
                .padding(vertical = 14.dp)
                .testTag("open_external_audio_button")
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = stringResource(R.string.audio_open_external_track),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    color = Color.White
                )
                Text(
                    text = externalAudioName ?: stringResource(R.string.audio_import_formats_hint),
                    fontSize = 11.sp,
                    color = if (externalAudioName != null) NocturneCyan else Color.White.copy(alpha = 0.55f),
                    maxLines = 1
                )
            }
            if (externalAudioName != null) {
                IconButton(onClick = onClearExternalAudio, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cd_clear_external_audio), tint = NocturneCoral)
                }
            } else {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = stringResource(R.string.cd_open_audio),
                    tint = Color.White.copy(alpha = 0.75f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // 6. Stereo Mode (Borderless expandable row)
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { stereoExpanded = !stereoExpanded }
                    .padding(vertical = 14.dp)
            ) {
                Text(
                    text = stringResource(R.string.audio_stereo_mode),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    color = Color.White,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stereoMode.localizedLabel(),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (stereoExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.7f)
                    )
                }
            }
            AnimatedVisibility(visible = stereoExpanded) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    StereoMode.entries.forEach { mode ->
                        val active = stereoMode == mode
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (active) Color.White else Color.Transparent)
                                .border(1.dp, Color.White.copy(alpha = if (active) 1f else 0.3f), CircleShape)
                                .clickable { onSelectStereoMode(mode) }
                                .padding(vertical = 7.dp)
                                .testTag("stereo_mode_${mode.name.lowercase(java.util.Locale.ROOT)}")
                        ) {
                            Text(
                                text = mode.localizedLabel(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.Black else Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 7. Volume Boost (Up to 200%) & Dialogue Clarity (Borderless)
        val volPct = (virtualVolume * 100f).roundToInt().coerceIn(0, 200)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.audio_volume_boost),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    color = Color.White,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Text(
                    text = "$volPct%",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = if (volPct > 100) NocturneAmber else Color.White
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
                    thumbColor = Color.White,
                    activeTrackColor = if (volPct > 100) NocturneAmber else Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                )
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
        ) {
            Text(
                text = stringResource(R.string.audio_dialogue_night_drc),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                color = Color.White,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            OnyxSwitch(
                checked = dialogueDrcEnabled,
                onCheckedChange = onToggleDialogueDrc
            )
        }
                }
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
    isAssTrackRenderedByLibass: Boolean = false,
    onToggleSubtitles: (Boolean) -> Unit,
    onSelectTrack: (TrackItem) -> Unit,
    onOpenExternalSubtitle: () -> Unit,
    onOpenOnlineSubtitleSearch: () -> Unit = {},
    onAdjustSubtitleSync: (Long) -> Unit,
    onResetSubtitleSync: () -> Unit,
    onSubtitleSpeedChange: (Float) -> Unit,
    onUpdateCustomization: ((SubtitleCustomization) -> SubtitleCustomization) -> Unit,
    onImportCustomSubtitleFont: () -> Unit = {},
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var customizationExpanded by remember { mutableStateOf(false) }
    val savedFonts by OnyxCustomFontManager.savedFonts.collectAsState()

    LaunchedEffect(customizationExpanded, customization.customFontFileName) {
        if (customizationExpanded) {
            withContext(Dispatchers.IO) {
                OnyxCustomFontManager.ensureLibraryLoaded(
                    context = context,
                    legacyFileName = customization.customFontFileName,
                    legacyDisplayName = customization.customFontDisplayName
                )
            }
        }
    }

    val localizedContext = remember(context) { OnyxLocaleManager.getLocalizedContext(context) }

    // Point 3.2: Pre-compute & remember Subtitle Track labels & language names outside composition scroll frames
    val subtitleTracks = remember(tracks, localizedContext) {
        tracks.mapIndexed { idx, track ->
            val resolvedLang = resolveLanguageName(track.language)
            val displayLabel = when {
                track.label.isNotBlank() && resolvedLang != null && !track.label.contains(resolvedLang, ignoreCase = true) ->
                    "${track.label} - $resolvedLang"
                track.label.isNotBlank() -> track.label
                resolvedLang != null -> resolvedLang
                else -> localizedContext.getString(R.string.player_subtitle_track_index, idx + 1)
            }
            track.copy(label = displayLabel)
        }
    }

    PlayerFloatingSideTile(
        title = stringResource(R.string.ribbon_subtitle),
        icon = Icons.Default.Subtitles,
        onClose = onClose,
        useLazyContainer = true,
        modifier = Modifier.testTag("subtitle_right_drawer")
    ) {
        val keyedSubtitleTracks = remember(subtitleTracks) {
            subtitleTracks.withUniqueLazyKeys { "sub_track_${it.id}" }
        }
        val externalSubtitleMime = remember(externalSubtitleName) {
            OnyxAssSupport.resolveSubtitleMimeFromFileName(externalSubtitleName)
        }
        val cleanFormatSubline: (String) -> String = remember {
            { raw ->
                raw
                    .replace(" · Image", "")
                    .replace("ASS / SSA", "ASS")
                    .trim()
            }
        }
        val externalFallbackLabel = stringResource(R.string.subtitle_external_label)
        val assNativeNotice = stringResource(R.string.subtitle_ass_native_notice)
        val externalFormatSubline = remember(externalSubtitleName, externalSubtitleMime, externalFallbackLabel) {
            if (externalSubtitleName != null) {
                cleanFormatSubline(
                    OnyxAssSupport.formatSubtitleFormatLabel(
                        mimeType = externalSubtitleMime,
                        isExternal = true,
                        fileName = externalSubtitleName
                    )
                )
            } else {
                externalFallbackLabel
            }
        }
        val hasBitmapSubtitleTracks = remember(subtitleTracks) {
            subtitleTracks.any { track ->
                OnyxAssSupport.isBitmapSubtitleMime(track.mimeType) ||
                    OnyxAssSupport.formatSubtitleBadge(track.mimeType, track.codecInfo) in setOf("PGS", "VOBSUB", "DVB")
            }
        }
        val activeAssStyleNote = remember(
            subtitlesEnabled,
            externalSubtitleName,
            isAssTrackRenderedByLibass,
            customization.nativeAssStylingEnabled,
            assNativeNotice
        ) {
            if (subtitlesEnabled &&
                externalSubtitleName == null &&
                isAssTrackRenderedByLibass &&
                customization.nativeAssStylingEnabled
            ) {
                assNativeNotice
            } else {
                null
            }
        }
        val hasPrimaryExternalSection = externalSubtitleName != null || keyedSubtitleTracks.isEmpty()
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (hasPrimaryExternalSection) {
                item(key = "primary_subtitle_row") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onToggleSubtitles(true) }
                            .padding(vertical = 10.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        ) {
                            Text(
                                text = externalSubtitleName ?: stringResource(R.string.subtitle_fallback_english),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = if (subtitlesEnabled) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 15.sp,
                                lineHeight = 19.sp,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = externalFormatSubline,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                color = Color.White.copy(alpha = 0.55f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        MinimalRadioIndicator(selected = subtitlesEnabled)
                    }
                }
            }

            items(
                items = keyedSubtitleTracks,
                key = { it.second }
            ) { (track, _) ->
                val isTrackActive = track.isSelected && subtitlesEnabled
                val formatSubline = remember(track.mimeType, track.codecInfo) {
                    cleanFormatSubline(
                        OnyxAssSupport.formatSubtitleFormatLabel(
                            mimeType = track.mimeType,
                            fallbackCodecInfo = track.codecInfo
                        )
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable {
                            onToggleSubtitles(true)
                            onSelectTrack(track)
                        }
                        .padding(vertical = 10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = track.label,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = if (isTrackActive) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 15.sp,
                            lineHeight = 19.sp,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatSubline,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = Color.White.copy(alpha = 0.55f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    MinimalRadioIndicator(selected = isTrackActive)
                }
            }

            if (activeAssStyleNote != null) {
                item(key = "subtitle_style_bypass_note") {
                    Text(
                        text = activeAssStyleNote,
                        fontSize = 11.sp,
                        lineHeight = 14.5.sp,
                        color = Color.White.copy(alpha = 0.56f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 6.dp)
                            .testTag("subtitle_style_bypass_note")
                    )
                }
            }

            // "Off" option
            item(key = "subtitle_off_option") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleSubtitles(false) }
                        .padding(vertical = 14.dp)
                        .testTag("subtitle_off_radio")
                ) {
                    Text(
                        text = stringResource(R.string.label_off),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = if (!subtitlesEnabled) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 15.sp,
                        color = Color.White,
                        modifier = Modifier.weight(1f).padding(end = 12.dp)
                    )
                    MinimalRadioIndicator(selected = !subtitlesEnabled)
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.12f), thickness = 0.5.dp)
            }

            item(key = "subtitle_controls_footer") {
                Column(modifier = Modifier.fillMaxWidth()) {

        // 2. Open (Import local .srt / .ass / .vtt)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenExternalSubtitle() }
                .padding(vertical = 14.dp)
                .testTag("open_external_subtitle_button")
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = stringResource(R.string.action_open),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    color = Color.White
                )
                Text(
                    text = stringResource(R.string.subtitle_import_formats_hint),
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.55f)
                )
            }
            Icon(
                imageVector = Icons.Default.FolderOpen,
                contentDescription = stringResource(R.string.cd_open_subtitle),
                tint = Color.White.copy(alpha = 0.75f),
                modifier = Modifier.size(18.dp)
            )
        }

        // 2B. Search Online (Built-in OpenSubtitles search & one-tap download)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpenOnlineSubtitleSearch() }
                .padding(vertical = 14.dp)
                .testTag("open_online_subtitle_search_button")
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = stringResource(R.string.subtitle_search_online),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    color = Color.White
                )
                Text(
                    text = stringResource(R.string.subtitle_search_online_desc),
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.55f)
                )
            }
            Icon(
                imageVector = Icons.Default.CloudDownload,
                contentDescription = stringResource(R.string.cd_search_online_subtitles),
                tint = Color.White.copy(alpha = 0.80f),
                modifier = Modifier.size(18.dp)
            )
        }

        // 3. Synchronization (Subtitle delay +/- offset stepper)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp)
        ) {
            Text(
                text = stringResource(R.string.subtitle_synchronization),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        .clickable { onAdjustSubtitleSync(-100L) }
                        .testTag("sub_sync_minus")
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "-0.10s", tint = Color.White, modifier = Modifier.size(15.dp))
                }

                Text(
                    text = formatSyncOffsetSec(subtitleSyncOffsetMs),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = if (subtitleSyncOffsetMs != 0L) NocturneAmber else Color.White,
                    modifier = Modifier
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onResetSubtitleSync()
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("sub_sync_reset_pill")
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        .clickable { onAdjustSubtitleSync(100L) }
                        .testTag("sub_sync_plus")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "+0.10s", tint = Color.White, modifier = Modifier.size(15.dp))
                }
            }
        }

        // 4. Speed (Subtitle rate adjustment)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp)
        ) {
            Text(
                text = stringResource(R.string.ribbon_speed),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        .clickable { onSubtitleSpeedChange((subtitleSpeedMultiplier - 0.02f).coerceIn(0.5f, 2.0f)) }
                ) {
                    Icon(Icons.Default.Remove, contentDescription = stringResource(R.string.cd_slower), tint = Color.White, modifier = Modifier.size(15.dp))
                }
                Text(
                    text = String.format(Locale.US, "%.1f%%", subtitleSpeedMultiplier * 100f),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color.White,
                    modifier = Modifier.clickable { onSubtitleSpeedChange(1.0f) }
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        .clickable { onSubtitleSpeedChange((subtitleSpeedMultiplier + 0.02f).coerceIn(0.5f, 2.0f)) }
                ) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.cd_faster), tint = Color.White, modifier = Modifier.size(15.dp))
                }
            }
        }

        // 5. Customization (Inline expandable font size, color swatch, border & background opacity controls)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { customizationExpanded = !customizationExpanded }
                .padding(vertical = 14.dp)
        ) {
            Text(
                text = stringResource(R.string.subtitle_customization),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                color = Color.White,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Icon(
                imageVector = if (customizationExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.75f)
            )
        }

        AnimatedVisibility(visible = customizationExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 12.dp)
            ) {
                // Subtitle Font Chip Row (7 built-in + saved custom fonts + quick Import)
                Text(stringResource(R.string.subtitle_font_label), fontSize = 13.sp, color = Color.White.copy(alpha = 0.75f))
                Spacer(modifier = Modifier.height(6.dp))
                val hasActiveCustom = customization.fontPreset == AppFontPreset.CUSTOM &&
                    savedFonts.any { it.fileName == customization.customFontFileName }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("player_subtitle_font_row")
                ) {
                    items(
                        items = AppFontPreset.BUILT_IN_PRESETS,
                        key = { "built_in_${it.name}" }
                    ) { preset ->
                        val active = customization.fontPreset == preset ||
                            (customization.fontPreset == AppFontPreset.CUSTOM && !hasActiveCustom && preset == AppFontPreset.DEFAULT)
                        val chipFamily = remember(preset) { resolveBuiltInFontFamily(preset) }
                        val isOnyxDune = preset == AppFontPreset.ONYX_DUNE
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .clip(CircleShape)
                                .background(if (active) Color.White else Color.White.copy(alpha = 0.08f))
                                .border(
                                    1.dp,
                                    Color.White.copy(alpha = if (active) 1f else 0.28f),
                                    CircleShape
                                )
                                .clickable {
                                    onUpdateCustomization { it.copy(fontPreset = preset) }
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .testTag("player_sub_font_${preset.name.lowercase(java.util.Locale.ROOT)}")
                        ) {
                            Text(
                                text = preset.localizedLabel(),
                                fontFamily = chipFamily,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color.Black else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(
                                    platformStyle = if (isOnyxDune) PlatformTextStyle(includeFontPadding = true) else null
                                )
                            )
                        }
                    }

                    items(
                        items = savedFonts,
                        key = { "custom_${it.fileName}" }
                    ) { saved ->
                        val active = customization.fontPreset == AppFontPreset.CUSTOM &&
                            customization.customFontFileName == saved.fileName
                        val chipFamily = remember(saved.fileName) {
                            OnyxCustomFontManager.loadCachedCustomFont(context, saved.fileName)
                                ?: com.example.ui.theme.RawRobotoFontFamily
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .clip(CircleShape)
                                .background(if (active) Color.White else Color.White.copy(alpha = 0.08f))
                                .border(
                                    1.dp,
                                    Color.White.copy(alpha = if (active) 1f else 0.28f),
                                    CircleShape
                                )
                                .clickable {
                                    onUpdateCustomization {
                                        it.copy(
                                            fontPreset = AppFontPreset.CUSTOM,
                                            customFontFileName = saved.fileName,
                                            customFontDisplayName = saved.displayName
                                        )
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .testTag("player_sub_custom_font_${saved.fileName}")
                        ) {
                            Text(
                                text = saved.displayName,
                                fontFamily = chipFamily,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color.Black else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    item(key = "import_font_chip") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                .clickable(onClick = onImportCustomSubtitleFont)
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .testTag("player_sub_font_import_chip")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileUpload,
                                contentDescription = stringResource(R.string.cd_import_custom_font),
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.action_import),
                                fontFamily = SpaceGroteskFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = stringResource(
                        if (customization.nativeAssStylingEnabled) {
                            R.string.subtitle_custom_applies_ass_on
                        } else {
                            R.string.subtitle_custom_applies_ass_off
                        }
                    ),
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    color = Color.White.copy(alpha = 0.52f)
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Font Size Slider (14.sp to 42.sp)
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.subtitle_font_size), fontSize = 13.sp, color = Color.White.copy(alpha = 0.75f))
                    Text(
                        text = "${customization.fontSizeSp.roundToInt()} sp",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 13.sp,
                        color = Color.White
                    )
                }
                Slider(
                    value = customization.fontSizeSp,
                    onValueChange = { sz -> onUpdateCustomization { it.copy(fontSizeSp = sz) } },
                    valueRange = 14f..42f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                    )
                )

                // Text Color Swatches
                Text(stringResource(R.string.subtitle_text_color), fontSize = 13.sp, color = Color.White.copy(alpha = 0.75f))
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SubtitleColorOption.entries.forEach { colorOpt ->
                        val isSelected = customization.textColorHex == colorOpt.hexColor
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(colorOpt.hexColor))
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) Color.White else OledBlack,
                                    shape = CircleShape
                                )
                                .clickable {
                                    onUpdateCustomization { it.copy(textColorHex = colorOpt.hexColor) }
                                }
                                .testTag("sub_color_${colorOpt.name.lowercase(java.util.Locale.ROOT)}")
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = colorOpt.localizedLabel(),
                                    tint = OledBlack,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Background & Border Style
                Text(stringResource(R.string.subtitle_border_style), fontSize = 13.sp, color = Color.White.copy(alpha = 0.75f))
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SubtitleBorderStyle.entries.forEach { style ->
                        val active = customization.borderStyle == style
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) Color.White else Color.Transparent)
                                .border(1.dp, Color.White.copy(alpha = if (active) 1f else 0.35f), CircleShape)
                                .clickable { onUpdateCustomization { it.copy(borderStyle = style) } }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = style.localizedLabel(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) Color.Black else Color.White
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Background Opacity Slider (0% to 100%)
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.subtitle_bg_opacity),
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.75f),
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Text(
                        text = "${(customization.backgroundOpacity * 100f).roundToInt()}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 13.sp,
                        color = Color.White
                    )
                }
                Slider(
                    value = customization.backgroundOpacity.coerceIn(0f, 1.0f),
                    onValueChange = { op -> onUpdateCustomization { it.copy(backgroundOpacity = op.coerceIn(0f, 1.0f)) } },
                    valueRange = 0f..1.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                    )
                )

                // Bold Text Toggle
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.subtitle_bold_typography),
                        fontSize = 14.sp,
                        color = Color.White,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    OnyxSwitch(
                        checked = customization.isBold,
                        onCheckedChange = { bold -> onUpdateCustomization { it.copy(isBold = bold) } }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Vertical Position Slider (0% to 100%)
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.subtitle_vertical_position),
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.75f),
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Text(
                        text = "${(customization.subtitleVerticalPosition.coerceIn(0f, 1.0f) * 100f).roundToInt()}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 13.sp,
                        color = Color.White
                    )
                }
                Slider(
                    value = customization.subtitleVerticalPosition.coerceIn(0f, 1.0f),
                    onValueChange = { pos ->
                        onUpdateCustomization { it.copy(subtitleVerticalPosition = pos.coerceIn(0f, 1.0f)) }
                    },
                    valueRange = 0f..1.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                    ),
                    modifier = Modifier.testTag("subtitle_vertical_position_slider")
                )
            }
        }
        if (hasBitmapSubtitleTracks) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.subtitle_image_based_notice),
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = Color.White.copy(alpha = 0.44f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag("subtitle_bitmap_footer_note")
            )
        }
                }
            }
        }
    }
}

