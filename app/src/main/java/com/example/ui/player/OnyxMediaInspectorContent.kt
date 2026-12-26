package com.example.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DecoderMode
import com.example.model.TrackItem
import com.example.model.VideoItem
import com.example.model.formatDuration
import com.example.model.formatFileSize
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlin.math.roundToInt

/**
 * Borderless, airy Media & Codec Inspector rendered directly over Onyx's shared transparent
 * right-side scrim ([PlayerFloatingSideTile]), matching the clean visual hierarchy of the
 * `Subtitle` and `Equalizer` menus with zero opaque card boxes or header dividers.
 */
@Composable
fun OnyxMediaInspectorContent(
    video: VideoItem?,
    videoWidth: Int,
    videoHeight: Int,
    activeDecoder: DecoderMode,
    audioTracks: List<TrackItem>,
    videoDecoderDisplay: String = "--",
    audioDecoderDisplay: String = "--",
    onClose: () -> Unit
) {
    PlayerFloatingSideTile(
        title = stringResource(R.string.inspector_title),
        onClose = onClose,
        useLazyContainer = true,
        modifier = Modifier.testTag("media_info_right_drawer")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        ) {
            if (video != null) {
                val divisor = computeGcd(videoWidth.coerceAtLeast(1), videoHeight.coerceAtLeast(1))
                val ratioStr = "${videoWidth / divisor}:${videoHeight / divisor}"
                val primaryAudio = audioTracks.firstOrNull { it.isSelected } ?: audioTracks.firstOrNull()

                InspectorBorderlessSection(title = stringResource(R.string.inspector_section_file_storage)) {
                    InspectorMetadataRow(stringResource(R.string.inspector_label_filename), video.displayName)
                    InspectorMetadataRow(stringResource(R.string.detail_label_folder), video.bucketName)
                    InspectorMetadataRow(
                        stringResource(R.string.detail_label_size),
                        stringResource(R.string.inspector_size_bytes_format, formatFileSize(video.sizeBytes), video.sizeBytes)
                    )
                    InspectorMetadataRow(stringResource(R.string.inspector_label_full_path), video.path)
                }

                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.12f),
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(vertical = 12.dp)
                )

                InspectorBorderlessSection(title = stringResource(R.string.inspector_section_video_stream)) {
                    InspectorMetadataRow(stringResource(R.string.inspector_label_active_engine), "${activeDecoder.badge} (${activeDecoder.localizedLabel()})")
                    InspectorMetadataRow(stringResource(R.string.inspector_label_video_decoder), videoDecoderDisplay.ifBlank { "--" })
                    InspectorMetadataRow(stringResource(R.string.detail_label_resolution), "$videoWidth × $videoHeight (${video.resolutionBadge})")
                    InspectorMetadataRow(stringResource(R.string.tool_aspect_ratio), ratioStr)
                    InspectorMetadataRow(stringResource(R.string.detail_label_frame_rate), "${video.frameRate.roundToInt()} fps")
                    InspectorMetadataRow(stringResource(R.string.inspector_label_container), video.mimeType)
                    InspectorMetadataRow(stringResource(R.string.detail_label_duration), formatDuration(video.durationMs))
                }

                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.12f),
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(vertical = 12.dp)
                )

                InspectorBorderlessSection(title = stringResource(R.string.inspector_section_audio_stream)) {
                    InspectorMetadataRow(
                        stringResource(R.string.inspector_label_track),
                        primaryAudio?.label ?: stringResource(R.string.inspector_primary_embedded_stereo)
                    )
                    InspectorMetadataRow(stringResource(R.string.inspector_label_audio_decoder), audioDecoderDisplay.ifBlank { "--" })
                    InspectorMetadataRow(stringResource(R.string.inspector_label_codec_channels), primaryAudio?.codecInfo ?: "AAC • Stereo 2.0 • 48kHz")
                }
            } else {
                Text(
                    text = stringResource(R.string.inspector_no_active_media),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun InspectorBorderlessSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 1.1.sp,
            color = Color.White.copy(alpha = 0.50f)
        )
        Spacer(modifier = Modifier.height(6.dp))
        content()
    }
}

@Composable
private fun InspectorMetadataRow(
    label: String,
    value: String
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
    ) {
        Text(
            text = label,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            color = Color.White.copy(alpha = 0.58f),
            modifier = Modifier
                .widthIn(min = 96.dp)
                .padding(end = 12.dp)
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            color = Color.White,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun computeGcd(a: Int, b: Int): Int {
    var x = a
    var y = b
    while (y != 0) {
        val t = x % y
        x = y
        y = t
    }
    return x.coerceAtLeast(1)
}
