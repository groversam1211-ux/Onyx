package com.example.model

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.example.R
import java.util.Locale
import kotlin.math.abs

enum class DecoderMode(
    val badge: String,
    val label: String,
    val description: String,
    @StringRes val labelRes: Int = 0,
    @StringRes val descriptionRes: Int = 0
) {
    HW("HW", "HW decoder", "Strict hardware GPU acceleration for minimum battery usage", R.string.decoder_hw, R.string.enum_decoder_hw_desc),
    HW_PLUS("HW+", "HW+ decoder", "Hybrid GPU + extension fallback engine (Default)", R.string.decoder_hw_plus, R.string.enum_decoder_hw_plus_desc),
    SW("SW", "SW decoder", "Multi-core CPU software decoding for complex or damaged streams", R.string.decoder_sw, R.string.enum_decoder_sw_desc);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
    @Composable fun localizedDescription(): String = if (descriptionRes != 0) stringResource(descriptionRes) else description
    fun localizedDescription(context: Context): String = if (descriptionRes != 0) context.getString(descriptionRes) else description
}

enum class AspectRatioMode(
    val label: String,
    val badge: String,
    @StringRes val labelRes: Int = 0
) {
    FIT("Fit (Default)", "FIT", R.string.enum_aspect_fit_default),
    STRETCH("Fill / Stretch", "STRETCH", R.string.aspect_fill_stretch),
    FILL_CROP("Zoom / Crop to Fill", "CROP", R.string.enum_aspect_zoom_crop_fill),
    RATIO_16_9("16:9 Widescreen", "16:9", R.string.enum_aspect_16_9),
    RATIO_4_3("4:3 Standard", "4:3", R.string.enum_aspect_4_3),
    RATIO_21_9("21:9 Cinema Ultrawide", "21:9", R.string.enum_aspect_21_9),
    RATIO_18_9("18:9 Modern FullVision", "18:9", R.string.enum_aspect_18_9),
    RATIO_1_1("1:1 Square", "1:1", R.string.enum_aspect_1_1),
    ORIGINAL_100("100% Original Pixel Size", "100%", R.string.enum_aspect_original_px);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class LoopMode(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    OFF("Loop Off", R.string.enum_loop_off),
    LOOP_ONE("Loop One", R.string.enum_loop_one),
    LOOP_FOLDER("Loop Folder", R.string.enum_loop_folder);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class ScreenRotationMode(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    SENSOR_LANDSCAPE("Landscape", R.string.enum_rot_landscape),
    PORTRAIT("Portrait", R.string.enum_rot_portrait),
    REVERSE_LANDSCAPE("Reverse Landscape", R.string.enum_rot_reverse_landscape);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class ViewMode(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    ALL_FOLDERS("Folders", R.string.view_mode_folders),
    FILES("All Videos", R.string.tab_all_videos),
    FOLDERS("Folders", R.string.view_mode_folders);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class LayoutMode(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    LIST("Clean List", R.string.enum_layout_clean_list),
    COMPACT_LIST("Compact List", R.string.enum_layout_compact_list),
    GRID("Grid", R.string.enum_layout_grid);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class FolderViewMode(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    CLEAN_LIST("Clean List", R.string.enum_layout_clean_list),
    COMPACT_LIST("Compact List", R.string.enum_layout_compact_list),
    GLASS_POCKETS("Glass Pockets", R.string.enum_folder_glass_pockets),
    FOLIO("Folio", R.string.enum_folder_folio);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class CleanListFolderStyle(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    SNUG("Snug", R.string.enum_clean_snug),
    BALANCED("Balanced", R.string.enum_clean_balanced),
    SLEEVE("Sleeve", R.string.enum_clean_sleeve);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label

    companion object {
        fun fromPersistedName(raw: String?): CleanListFolderStyle = when (raw) {
            SNUG.name -> SNUG
            BALANCED.name, "CINEMA", "SHOWCASE" -> BALANCED
            SLEEVE.name -> SLEEVE
            else -> BALANCED
        }
    }
}

enum class CompactListFolderStyle(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    THUMBNAIL("Thumbnail", R.string.enum_compact_thumbnail),
    FOLDER_ICON("Folder Icon", R.string.enum_compact_folder_icon),
    TEXT_ONLY("Text Only", R.string.enum_compact_text_only);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class GlassPocketsFolderStyle(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    FANNED("Fanned", R.string.enum_glass_fanned),
    FROSTED("Frosted", R.string.enum_glass_frosted),
    UNBOUND("Unbound", R.string.enum_glass_unbound);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label

    companion object {
        fun fromPersistedName(raw: String?): GlassPocketsFolderStyle = when (raw) {
            FANNED.name -> FANNED
            FROSTED.name, "STACKED" -> FROSTED
            UNBOUND.name, "SLEEVE" -> UNBOUND
            else -> FANNED
        }
    }
}

enum class FolioFolderStyle(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    CLASSIC("Classic", R.string.enum_folio_classic),
    MINI("Mini", R.string.enum_folio_mini),
    UNBOUND("Unbound", R.string.enum_glass_unbound);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label

    companion object {
        fun fromPersistedName(raw: String?): FolioFolderStyle = when (raw) {
            CLASSIC.name -> CLASSIC
            MINI.name, "THREE_COLUMN" -> MINI
            UNBOUND.name, "SLEEVE", "CRYSTAL" -> UNBOUND
            else -> CLASSIC
        }
    }
}

@Immutable
data class FolderLayoutStyles(
    val cleanList: CleanListFolderStyle = CleanListFolderStyle.BALANCED,
    val compactList: CompactListFolderStyle = CompactListFolderStyle.THUMBNAIL,
    val glassPockets: GlassPocketsFolderStyle = GlassPocketsFolderStyle.FANNED,
    val folio: FolioFolderStyle = FolioFolderStyle.CLASSIC
)

enum class SortField(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    TITLE("Name (A–Z)", R.string.enum_sort_title),
    DATE("Date Added", R.string.enum_sort_date),
    SIZE("File Size", R.string.enum_sort_size),
    LENGTH("Duration", R.string.enum_sort_length),
    PLAYED_TIME("Last Played", R.string.enum_sort_played_time),
    VIDEO_COUNT("Video Count", R.string.enum_sort_video_count),
    STATUS("Status", R.string.enum_sort_status),
    RESOLUTION("Resolution", R.string.enum_sort_resolution),
    FRAME_RATE("Frame rate", R.string.enum_sort_frame_rate);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class SortOrder(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    NEWEST_FIRST("Descending", R.string.enum_order_desc),
    OLDEST_FIRST("Ascending", R.string.enum_order_asc);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class SearchQuickFilterPill(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    UNWATCHED("Unwatched", R.string.enum_status_unwatched),
    IN_PROGRESS("In Progress", R.string.enum_status_in_progress),
    HD_4K_1080P("4K / 1080p"),
    LARGE_OVER_500MB("Large (> 500MB)", R.string.enum_filter_large_500mb),
    RECENTLY_ADDED("Recently Added", R.string.enum_filter_recently_added);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class QuickFilter(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    ALL_FOLDERS("Folders", R.string.view_mode_folders),
    ALL_VIDEOS("All Videos", R.string.tab_all_videos),
    RECENT_NEW("Recently Added", R.string.enum_filter_recently_added),
    VIDEO_PLAYLISTS("Playlists", R.string.tab_playlists),
    PRIVACY_VAULT("Vault", R.string.tab_vault),
    MUSIC_MODE("Audio Queue", R.string.enum_filter_audio_queue),
    WATCH_HISTORY("History", R.string.tab_history),
    URL_STREAM("Network Stream", R.string.enum_filter_network_stream);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class NavigationBarMode(
    val label: String,
    val description: String,
    @StringRes val labelRes: Int = 0,
    @StringRes val descriptionRes: Int = 0
) {
    FIXED("Fixed", "Always visible floating dock", R.string.enum_nav_mode_fixed, R.string.enum_nav_mode_fixed_desc),
    AUTO_HIDE("Auto-Hide", "Hides on scroll down, returns on scroll up", R.string.enum_nav_mode_auto_hide, R.string.enum_nav_mode_auto_hide_desc),
    HIDDEN("Hidden", "Removes bottom dock; opens tabs from Home ⋮ menu", R.string.enum_nav_mode_hidden, R.string.enum_nav_mode_hidden_desc);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
    @Composable fun localizedDescription(): String = if (descriptionRes != 0) stringResource(descriptionRes) else description
    fun localizedDescription(context: Context): String = if (descriptionRes != 0) context.getString(descriptionRes) else description

    companion object {
        fun fromStorageName(raw: String?): NavigationBarMode {
            val token = raw?.trim().orEmpty()
            return entries.firstOrNull { it.name.equals(token, ignoreCase = true) } ?: FIXED
        }
    }
}

enum class NavBarScrollSensitivity(
    val label: String,
    val thresholdDp: Float,
    @StringRes val labelRes: Int = 0
) {
    LOW("Low", 96f, R.string.enum_sens_low),
    BALANCED("Balanced", 64f, R.string.enum_clean_balanced),
    HIGH("High", 32f, R.string.enum_sens_high);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label

    companion object {
        fun fromStorageName(raw: String?): NavBarScrollSensitivity {
            val token = raw?.trim().orEmpty()
            return entries.firstOrNull { it.name.equals(token, ignoreCase = true) } ?: BALANCED
        }
    }
}

enum class BottomTab(
    val label: String,
    val description: String,
    @StringRes val labelRes: Int = 0,
    @StringRes val descriptionRes: Int = 0
) {
    HOME("Home", "Device folders & local library", R.string.tab_home, R.string.enum_tab_home_desc),
    HISTORY("History", "Recently watched & continue watching", R.string.tab_history, R.string.enum_tab_history_desc),
    SEARCH("Search", "Instant local video search", R.string.tab_search, R.string.enum_tab_search_desc),
    SETTINGS("Settings", "App preferences & tools", R.string.tab_settings, R.string.enum_tab_settings_desc),
    VAULT("Vault", "Private locked videos", R.string.tab_vault, R.string.enum_tab_vault_desc),
    PLAYLISTS("Playlists", "Custom video queues", R.string.tab_playlists, R.string.enum_tab_playlists_desc),
    ALL_VIDEOS("All Videos", "Every video in one feed", R.string.tab_all_videos, R.string.enum_tab_all_videos_desc),
    FAVORITES("Favorites", "Hearted quick-access videos", R.string.tab_favorites, R.string.enum_tab_favorites_desc);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
    @Composable fun localizedDescription(): String = if (descriptionRes != 0) stringResource(descriptionRes) else description
    fun localizedDescription(context: Context): String = if (descriptionRes != 0) context.getString(descriptionRes) else description

    val isLocked: Boolean
        get() = this == HOME || this == SETTINGS

    companion object {
        const val MIN_ACTIVE_TABS = 2
        const val MAX_ACTIVE_TABS = 5

        val DEFAULT_TABS: List<BottomTab> = listOf(
            HOME,
            HISTORY,
            SEARCH,
            SETTINGS
        )

        fun isLocked(tab: BottomTab): Boolean = tab.isLocked

        fun sanitizeTabs(rawIds: List<String>?): List<BottomTab> {
            if (rawIds.isNullOrEmpty()) return DEFAULT_TABS
            val normalized = ArrayList<BottomTab>(rawIds.size + 2)
            for (token in rawIds) {
                val matched = entries.firstOrNull { it.name.equals(token.trim(), ignoreCase = true) }
                if (matched != null && matched !in normalized) {
                    normalized.add(matched)
                }
            }
            if (normalized.isEmpty()) return DEFAULT_TABS

            if (HOME !in normalized) {
                normalized.add(0, HOME)
            }
            if (SETTINGS !in normalized) {
                normalized.add(SETTINGS)
            }

            if (normalized.size > MAX_ACTIVE_TABS) {
                var idx = normalized.lastIndex
                while (normalized.size > MAX_ACTIVE_TABS && idx >= 0) {
                    if (!normalized[idx].isLocked) {
                        normalized.removeAt(idx)
                    }
                    idx -= 1
                }
            }
            return normalized.toList()
        }
    }
}

@androidx.compose.runtime.Immutable
data class NavBarSizePreviewState(
    val isOpen: Boolean = false,
    val heightPercent: Int = 100,
    val maxWidthPercent: Int = 100,
    val buttonSpacingDp: Int = 8
)

typealias NavTab = BottomTab

enum class QuickActionItem(
    val id: String,
    val label: String,
    val defaultPinned: Boolean,
    val isDefaultHudSlot: Boolean = false,
    @StringRes val labelRes: Int = 0
) {
    SPEED("speed", "Speed", true, labelRes = R.string.ribbon_speed),
    SCREENSHOT("screenshot", "Screenshot", true, labelRes = R.string.enum_qa_screenshot),
    BACKGROUND_PLAY("bg_play", "Background Play", true, labelRes = R.string.rem_bg_play),
    SCREEN_ROTATION("rotation", "Rotation", true, labelRes = R.string.hud_tile_rotation),
    LOOP("loop", "Loop", true, labelRes = R.string.ribbon_loop),
    NIGHT_MODE("night_mode", "Night Mode", true, labelRes = R.string.rem_night_mode),
    CUSTOMISE_ITEMS("customise", "Customize", true, labelRes = R.string.ribbon_customize),
    SHUFFLE("shuffle", "Shuffle", true, labelRes = R.string.ribbon_shuffle),
    MUTE("mute", "Mute", true, labelRes = R.string.ribbon_mute),
    SLEEP_TIMER("sleep_timer", "Sleep Timer", true, labelRes = R.string.tool_sleep_timer),
    AB_REPEAT("ab_repeat", "A-B Repeat", true, labelRes = R.string.cd_ab_repeat),
    EQUALIZER("equalizer", "Equalizer", true, labelRes = R.string.ribbon_equalizer),
    // Swappable Main HUD Slot Tools
    AUDIO_TRACK("hud_audio", "Audio Track", false, isDefaultHudSlot = true, labelRes = R.string.rem_audio_track),
    SUBTITLES("hud_subtitles", "Subtitles", false, isDefaultHudSlot = true, labelRes = R.string.hud_tile_subtitles),
    DECODER_BADGE("hud_decoder", "Decoder", false, isDefaultHudSlot = false, labelRes = R.string.enum_qa_decoder),
    SCREEN_LOCK("hud_lock", "Lock", false, isDefaultHudSlot = true, labelRes = R.string.ribbon_lock),
    ASPECT_RATIO("hud_aspect", "Aspect Ratio", false, isDefaultHudSlot = true, labelRes = R.string.tool_aspect_ratio),
    PIP_MODE("hud_pip", "PiP Mode", false, isDefaultHudSlot = true, labelRes = R.string.rem_pip_mode),
    PLAYLISTS("hud_playlists", "Playlists", false, labelRes = R.string.tab_playlists);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class HudSlotPosition(
    val slotKey: String,
    val label: String,
    val defaultItem: QuickActionItem,
    @StringRes val labelRes: Int = 0
) {
    TOP_SLOT_1("top_slot_1", "Top Bar 1", QuickActionItem.AUDIO_TRACK, R.string.enum_hud_top_1),
    TOP_SLOT_2("top_slot_2", "Top Bar 2", QuickActionItem.SUBTITLES, R.string.enum_hud_top_2),
    BOTTOM_LEFT_SLOT("bottom_left_slot", "Bottom Left", QuickActionItem.SCREEN_LOCK, R.string.enum_hud_bottom_left),
    BOTTOM_RIGHT_SLOT_1("bottom_right_slot_1", "Bottom Right 1", QuickActionItem.PIP_MODE, R.string.enum_hud_bottom_right_1),
    BOTTOM_RIGHT_SLOT_2("bottom_right_slot_2", "Bottom Right 2", QuickActionItem.SCREEN_ROTATION, R.string.enum_hud_bottom_right_2),
    BOTTOM_RIGHT_SLOT_3("bottom_right_slot_3", "Bottom Right 3", QuickActionItem.ASPECT_RATIO, R.string.enum_hud_bottom_right_3);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

data class StreamQualityOption(
    val label: String,
    val resolutionHeight: Int,
    val streamUrl: String,
    val isWebEmbedFallback: Boolean = false,
    val resolutionWidth: Int = if (resolutionHeight > 0) (resolutionHeight * 16) / 9 else 0,
    val audioStreamUrl: String? = null,
    val userAgent: String? = null,
    val isHlsManifest: Boolean = false,
    val mimeType: String = "video/mp4",
    val audioMimeType: String = "audio/mp4",
    val ext: String = if (mimeType.contains("webm", ignoreCase = true)) "webm" else "mp4",
    val audioExt: String = if (audioMimeType.contains("webm", ignoreCase = true)) "webm" else "m4a",
    val isAudioOnly: Boolean = false,
    val fps: Int = 30,
    val requestHeaders: Map<String, String> = emptyMap(),
    val httpHeaders: Map<String, String> = requestHeaders,
    val originalWebUrl: String = "",
    val protocol: String = "",
    val hasAudio: Boolean = audioStreamUrl == null
) {
    val height: Int get() = resolutionHeight
}

data class ResolvedStreamMetadata(
    val originalUrl: String,
    val title: String,
    val thumbnailUrl: String,
    val youtubeVideoId: String? = null,
    val qualities: List<StreamQualityOption>,
    val overrideDecoder: DecoderMode? = null,
    val author: String = "",
    val durationSec: Long = 0L,
    val isYoutube: Boolean = youtubeVideoId != null,
    val diagnosticError: String? = null
)

enum class GestureState {
    IDLE,
    HORIZONTAL_SEEK,
    VERTICAL_VOLUME,
    VERTICAL_BRIGHTNESS,
    ZOOM_PAN,
    LONG_PRESS_SPEED
}

enum class WatchStatus(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    UNWATCHED("Unwatched", R.string.enum_status_unwatched),
    IN_PROGRESS("In Progress", R.string.enum_status_in_progress),
    WATCHED("Watched", R.string.enum_status_watched);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

// ============================================================================
// STAGE 2 AUDIO, SUBTITLE, DISPLAY, BOOKMARK & GESTURE CUSTOMIZATION MODELS
// ============================================================================

enum class StereoMode(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    STEREO("Stereo", R.string.enum_stereo_stereo),
    MONO("Mono", R.string.enum_stereo_mono),
    LEFT_ONLY("Left Only", R.string.enum_stereo_left_only),
    RIGHT_ONLY("Right Only", R.string.enum_stereo_right_only);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class SubtitleBorderStyle(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    GLASS_PILL("Glass Pill Box", R.string.enum_sub_border_glass_pill),
    DROP_SHADOW("Drop Shadow", R.string.enum_sub_border_drop_shadow),
    CRISP_OUTLINE("Crisp Outline", R.string.enum_sub_border_crisp_outline),
    NONE("None", R.string.enum_sub_border_none);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class SubtitleColorOption(
    val label: String,
    val hexColor: Long,
    @StringRes val labelRes: Int = 0
) {
    PURE_WHITE("Pure White", 0xFFFFFFFF, R.string.enum_sub_color_white),
    CINEMA_YELLOW("Cinema Yellow", 0xFFFFD60A, R.string.enum_sub_color_yellow),
    NEON_CYAN("Platinum Silver", 0xFFD8DCE3, R.string.enum_sub_color_platinum),
    MINT_GREEN("Emerald Green", 0xFF34D399, R.string.enum_sub_color_emerald),
    WARM_AMBER("Vivid Orange", 0xFFFF9F0A, R.string.enum_sub_color_orange);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class OnyxSubtitleStyle(
    val label: String,
    val subtitle: String,
    @StringRes val labelRes: Int = 0,
    @StringRes val subtitleRes: Int = 0
) {
    ONYX_PILL(
        label = "Rounded Pill",
        subtitle = "Translucent dark rounded pill",
        labelRes = R.string.enum_sub_style_pill,
        subtitleRes = R.string.enum_sub_style_pill_sub
    ),
    OBSIDIAN_GLASS(
        label = "Glass Pill",
        subtitle = "Frosted pill with thin border",
        labelRes = R.string.enum_sub_style_glass,
        subtitleRes = R.string.enum_sub_style_glass_sub
    ),
    MINIMALIST_BAR(
        label = "Minimal Bar",
        subtitle = "Clean bar with left accent",
        labelRes = R.string.enum_sub_style_bar,
        subtitleRes = R.string.enum_sub_style_bar_sub
    ),
    CINEMA_BRACKETS(
        label = "Corner Frame",
        subtitle = "Subtle corner brackets around text",
        labelRes = R.string.enum_sub_style_brackets,
        subtitleRes = R.string.enum_sub_style_brackets_sub
    ),
    SOFT_CINEMA_RIBBON(
        label = "Soft Ribbon",
        subtitle = "Feathered dark band with thin rules",
        labelRes = R.string.enum_sub_style_ribbon,
        subtitleRes = R.string.enum_sub_style_ribbon_sub
    ),
    CHAMFERED_PLATE(
        label = "Dark Box",
        subtitle = "Angled dark caption plate",
        labelRes = R.string.enum_sub_style_plate,
        subtitleRes = R.string.enum_sub_style_plate_sub
    ),
    PURE_FLOATING(
        label = "Outline",
        subtitle = "Borderless outlined text",
        labelRes = R.string.enum_sub_style_outline,
        subtitleRes = R.string.enum_sub_style_outline_sub
    );

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
    @Composable fun localizedSubtitle(): String = if (subtitleRes != 0) stringResource(subtitleRes) else subtitle
    fun localizedSubtitle(context: Context): String = if (subtitleRes != 0) context.getString(subtitleRes) else subtitle
}

data class SubtitleCue(
    val startTimeMs: Long,
    val endTimeMs: Long,
    val text: String,
    val markupText: String = text
)

enum class SavedSubtitleMode {
    OFF,
    EMBEDDED,
    EXTERNAL
}

data class SavedVideoSubtitlePreference(
    val enabled: Boolean,
    val mode: SavedSubtitleMode,
    val trackId: String? = null,
    val trackLang: String? = null,
    val trackLabel: String? = null,
    val trackIndex: Int = -1,
    val externalUri: String? = null
)

@Immutable
data class SubtitleCustomization(
    val fontSizeSp: Float = 22f,
    val textColorHex: Long = SubtitleColorOption.PURE_WHITE.hexColor,
    val borderStyle: SubtitleBorderStyle = SubtitleBorderStyle.CRISP_OUTLINE,
    val style: OnyxSubtitleStyle = OnyxSubtitleStyle.ONYX_PILL,
    val backgroundOpacity: Float = 0f,
    val bottomMarginDp: Float = 42f,
    val subtitleVerticalPosition: Float = 0.10f,
    val isBold: Boolean = true,
    val nativeAssStylingEnabled: Boolean = true,
    val fontPreset: AppFontPreset = AppFontPreset.DEFAULT,
    val customFontFileName: String = "",
    val customFontDisplayName: String = ""
)

enum class VideoPicturePreset(
    val id: String,
    val label: String,
    val brightnessOffset: Float,
    val contrastPercent: Float,
    val saturationPercent: Float,
    val warmthTint: Float,
    val shadowLiftPercent: Float,
    @StringRes val labelRes: Int = 0
) {
    ORIGINAL(
        id = "original",
        label = "Original",
        brightnessOffset = 0f,
        contrastPercent = 100f,
        saturationPercent = 100f,
        warmthTint = 0f,
        shadowLiftPercent = 0f,
        labelRes = R.string.enum_pic_original
    ),
    CINEMA(
        id = "cinema",
        label = "Cinema",
        brightnessOffset = 0f,
        contrastPercent = 108f,
        saturationPercent = 104f,
        warmthTint = 12f,
        shadowLiftPercent = 0f,
        labelRes = R.string.enum_pic_cinema
    ),
    VIVID(
        id = "vivid",
        label = "Vivid",
        brightnessOffset = 0f,
        contrastPercent = 114f,
        saturationPercent = 118f,
        warmthTint = 0f,
        shadowLiftPercent = 0f,
        labelRes = R.string.enum_pic_vivid
    ),
    SHADOW(
        id = "shadow",
        label = "Shadow",
        brightnessOffset = 0f,
        contrastPercent = 106f,
        saturationPercent = 100f,
        warmthTint = 0f,
        shadowLiftPercent = 28f,
        labelRes = R.string.enum_pic_shadow
    ),
    NIGHT(
        id = "night",
        label = "Night",
        brightnessOffset = -14f,
        contrastPercent = 94f,
        saturationPercent = 100f,
        warmthTint = 38f,
        shadowLiftPercent = 0f,
        labelRes = R.string.ribbon_night
    ),
    OUTDOOR(
        id = "outdoor",
        label = "Outdoor",
        brightnessOffset = 0f,
        contrastPercent = 116f,
        saturationPercent = 112f,
        warmthTint = 0f,
        shadowLiftPercent = 20f,
        labelRes = R.string.enum_pic_outdoor
    );

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label

    fun matches(settings: VideoDisplaySettings): Boolean {
        return kotlin.math.abs(settings.brightnessOffset - brightnessOffset) < 0.5f &&
            kotlin.math.abs(settings.contrastPercent - contrastPercent) < 0.5f &&
            kotlin.math.abs(settings.saturationPercent - saturationPercent) < 0.5f &&
            kotlin.math.abs(settings.warmthTint - warmthTint) < 0.5f &&
            kotlin.math.abs(settings.shadowLiftPercent - shadowLiftPercent) < 0.5f
    }

    companion object {
        fun fromStoredName(raw: String?): VideoPicturePreset? {
            if (raw.isNullOrBlank()) return ORIGINAL
            if (raw.equals("CUSTOM", ignoreCase = true)) return null
            return entries.firstOrNull {
                it.name.equals(raw, ignoreCase = true) || it.id.equals(raw, ignoreCase = true)
            } ?: ORIGINAL
        }

        fun matchFor(settings: VideoDisplaySettings): VideoPicturePreset? {
            return entries.firstOrNull { it.matches(settings) }
        }
    }
}

@Immutable
data class VideoDisplaySettings(
    val brightnessOffset: Float = 0f,     // -50f .. +50f
    val contrastPercent: Float = 100f,    // 50f .. 150f
    val saturationPercent: Float = 100f,  // 0f .. 200f
    val warmthTint: Float = 0f,           // 0f .. 100f
    val shadowLiftPercent: Float = 0f,    // 0f .. 50f (AMOLED-safe toe-preserving shadow/midtone lift)
    val picturePreset: VideoPicturePreset? = VideoPicturePreset.ORIGINAL,
    val mirrorHorizontally: Boolean = false,
    val canvasRotationDeg: Int = 0,       // 0, 90, 180, 270
    val showBatteryAndClock: Boolean = true,
    val showRemainingTimeOnTimeline: Boolean = false,
    val videoDisplayEnabled: Boolean = true,
    val showQuickShortcutsRibbon: Boolean = true
) {
    fun hasActiveColorGrading(): Boolean {
        return kotlin.math.abs(brightnessOffset) >= 0.01f ||
            kotlin.math.abs(contrastPercent - 100f) >= 0.01f ||
            kotlin.math.abs(saturationPercent - 100f) >= 0.01f ||
            kotlin.math.abs(warmthTint) >= 0.01f ||
            shadowLiftPercent >= 0.01f
    }

    fun hasActiveGeometry(): Boolean {
        return mirrorHorizontally || ((canvasRotationDeg % 360) != 0)
    }

    fun withPresetApplied(preset: VideoPicturePreset): VideoDisplaySettings {
        return copy(
            brightnessOffset = preset.brightnessOffset,
            contrastPercent = preset.contrastPercent,
            saturationPercent = preset.saturationPercent,
            warmthTint = preset.warmthTint,
            shadowLiftPercent = preset.shadowLiftPercent,
            picturePreset = preset
        )
    }

    fun withManualColorAdjustment(
        brightnessOffset: Float = this.brightnessOffset,
        contrastPercent: Float = this.contrastPercent,
        saturationPercent: Float = this.saturationPercent,
        warmthTint: Float = this.warmthTint
    ): VideoDisplaySettings {
        val candidate = copy(
            brightnessOffset = brightnessOffset.coerceIn(-50f, 50f),
            contrastPercent = contrastPercent.coerceIn(50f, 150f),
            saturationPercent = saturationPercent.coerceIn(0f, 200f),
            warmthTint = warmthTint.coerceIn(0f, 100f)
        )
        return candidate.copy(picturePreset = VideoPicturePreset.matchFor(candidate))
    }

    fun withBypassedColorsForCompare(): VideoDisplaySettings {
        return copy(
            brightnessOffset = 0f,
            contrastPercent = 100f,
            saturationPercent = 100f,
            warmthTint = 0f,
            shadowLiftPercent = 0f,
            picturePreset = VideoPicturePreset.ORIGINAL
        )
    }
}

@Immutable
data class VideoBookmark(
    val id: String,
    val videoUriString: String,
    val positionMs: Long,
    val label: String,
    val createdAtMs: Long
)

enum class CenterDoubleTapAction(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    PLAY_PAUSE("Play / Pause", R.string.enum_gesture_play_pause),
    TOGGLE_FIT_CROP("Toggle Fit / Crop Zoom", R.string.enum_gesture_toggle_fit_crop),
    DISABLED("Disabled", R.string.enum_gesture_disabled);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class SingleTapAction(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    SHOW_HIDE_HUD("Show / Hide HUD", R.string.enum_gesture_show_hide_hud),
    PLAY_PAUSE("Play / Pause", R.string.enum_gesture_play_pause);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class LongPressAction(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    SPEED_FF("Temporary Speed FF", R.string.enum_gesture_temp_speed_ff),
    QUICK_LOCK("Quick Screen Lock", R.string.enum_gesture_quick_lock),
    DISABLED("Disabled", R.string.enum_gesture_disabled);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class IndicatorSideLayout(
    val label: String,
    val subtitle: String,
    @StringRes val labelRes: Int = 0,
    @StringRes val subtitleRes: Int = 0
) {
    CROSS_HANDED("Cross-Handed", "Right Swipe = Left Bar, Left Swipe = Right Bar", R.string.enum_indicator_cross, R.string.enum_indicator_cross_sub),
    SAME_SIDE("Same-Side", "Right Swipe = Right Bar, Left Swipe = Left Bar", R.string.enum_indicator_same, R.string.enum_indicator_same_sub);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
    @Composable fun localizedSubtitle(): String = if (subtitleRes != 0) stringResource(subtitleRes) else subtitle
    fun localizedSubtitle(context: Context): String = if (subtitleRes != 0) context.getString(subtitleRes) else subtitle
}

enum class HorizontalScrubSensitivity(
    val label: String,
    val fullSwipeDurationMs: Long,
    @StringRes val labelRes: Int = 0
) {
    FINE("Fine (45s)", 45_000L, R.string.enum_scrub_fine_45),
    BALANCED("Balanced (90s)", 90_000L, R.string.enum_scrub_balanced_90),
    FAST("Fast (180s)", 180_000L, R.string.enum_scrub_fast_180);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class GestureBarSize(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    DEFAULT("Default", R.string.enum_size_default),
    MEDIUM("Medium", R.string.enum_size_medium),
    LARGE("Large", R.string.enum_size_large);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label

    companion object {
        fun fromStorageName(raw: String?): GestureBarSize {
            if (raw.isNullOrBlank()) return DEFAULT
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DEFAULT
        }
    }
}

enum class HudAutoHideDelay(
    val label: String,
    val delayMs: Long,
    @StringRes val labelRes: Int = 0
) {
    TWO_SEC("2.0s", 2_000L),
    THREE_HALF_SEC("3.5s", 3_500L),
    FIVE_SEC("5.0s", 5_000L),
    NEVER("Never", Long.MAX_VALUE, R.string.enum_hud_hide_never);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

@Immutable
data class GestureCustomizationConfig(
    val doubleTapSkipSec: Int = 10, // 5, 10, 15, 20, 30
    val centerDoubleTapAction: CenterDoubleTapAction = CenterDoubleTapAction.PLAY_PAUSE,
    val doubleTapLeftRightSeekEnabled: Boolean = true,
    val singleTapAction: SingleTapAction = SingleTapAction.SHOW_HIDE_HUD,
    val longPressAction: LongPressAction = LongPressAction.SPEED_FF,
    val longPressSpeedMultiplier: Float = 2.0f, // 1.5, 2.0, 2.5, 3.0, 4.0
    val indicatorSideLayout: IndicatorSideLayout = IndicatorSideLayout.CROSS_HANDED,
    val gestureBarSize: GestureBarSize = GestureBarSize.DEFAULT,
    val swipeSensitivityPercent: Int = 100, // 50% .. 200%
    val horizontalScrubSensitivity: HorizontalScrubSensitivity = HorizontalScrubSensitivity.BALANCED,
    val horizontalSeekSensitivity: Float = 1.0f, // 0.5x (90s) .. 2.5x (7m 30s), default 1.0x (3m 00s)
    val volumeSwipeSensitivity: Float = 1.0f, // 0.5x .. 2.5x, default 1.0x
    val brightnessSwipeSensitivity: Float = 1.0f, // 0.5x .. 2.5x, default 1.0x
    val pinchZoomSensitivity: Float = 1.0f, // 0.5x .. 2.0x, default 1.0x
    val menuDismissSensitivity: Float = 1.0f, // 0.5x .. 2.0x, default 1.0x
    val edgeSwipeDeadZoneDp: Int = 28, // 16 (Narrow), 28 (Standard), 44 (Wide)
    val volumeSwipeEnabled: Boolean = true,
    val brightnessSwipeEnabled: Boolean = true,
    val horizontalSeekEnabled: Boolean = true,
    val pinchZoomEnabled: Boolean = true,
    val pinchZoomAndPanEnabled: Boolean = true,
    val hudAutoHideDelay: HudAutoHideDelay = HudAutoHideDelay.THREE_HALF_SEC,
    val doubleTapBackToExit: Boolean = true
)

enum class EqPreset(
    val label: String,
    val bandLevelsMb: List<Int>,
    val enablesNightModeDrc: Boolean = false,
    @StringRes val labelRes: Int = 0
) {
    FLAT("Flat", listOf(0, 0, 0, 0, 0), labelRes = R.string.enum_eq_flat),
    CINEMA("Cinema", listOf(350, 150, 0, 200, 300), labelRes = R.string.enum_pic_cinema),
    DIALOGUE("Dialogue", listOf(-300, 100, 450, 400, 100), labelRes = R.string.enum_eq_dialogue),
    NIGHT_MODE("Night Mode", listOf(-450, -150, 350, 450, 100), enablesNightModeDrc = true, labelRes = R.string.rem_night_mode),
    BASS_BOOST("Bass Boost", listOf(600, 350, 0, 50, 150), labelRes = R.string.enum_eq_bass_boost),
    CUSTOM("Custom", listOf(0, 0, 0, 0, 0), labelRes = R.string.label_custom);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

// ============================================================================
// ONYX THEME, VAULT, PLAYLISTS, TOOLKIT & GLOBAL SETTINGS MODELS
// ============================================================================

enum class AccentThemeOption(
    val label: String,
    val hexColor: Long,
    @StringRes val labelRes: Int = 0
) {
    OBSIDIAN_MONOCHROME("Pure Obsidian White", 0xFFFFFFFFL, R.string.enum_accent_obsidian),
    TITANIUM_SILVER("Titanium Silver", 0xFFC8C8D0L, R.string.enum_accent_titanium),
    CRIMSON_GLASS("Crimson Rose", 0xFFFF2D55L, R.string.enum_accent_crimson),
    EMERALD_OBSIDIAN("Emerald Mint", 0xFF10B981L, R.string.enum_accent_emerald),
    ELECTRIC_COBALT("Electric Cobalt", 0xFF3B82F6L, R.string.enum_accent_cobalt),
    CINEMA_GOLD("Amber Gold", 0xFFF59E0BL, R.string.enum_accent_gold),
    VIOLET_PULSE("Violet Pulse", 0xFF8B5CF6L, R.string.enum_accent_violet),
    CYAN_ICE("Cyan Ice", 0xFF06B6D4L, R.string.enum_accent_cyan),
    SUNSET_CORAL("Sunset Coral", 0xFFFB7185L, R.string.enum_accent_coral),
    COPPER_BRONZE("Copper Bronze", 0xFFD97706L, R.string.enum_accent_copper);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label

    companion object {
        val PURE_OBSIDIAN_WHITE get() = OBSIDIAN_MONOCHROME
        val CRIMSON_ROSE get() = CRIMSON_GLASS
        val EMERALD_MINT get() = EMERALD_OBSIDIAN
        val AMBER_GOLD get() = CINEMA_GOLD
        val ELECTRIC_INDIGO get() = OBSIDIAN_MONOCHROME
        val BITCHORD_EMERALD get() = EMERALD_OBSIDIAN
        val APPLE_CRIMSON get() = CRIMSON_GLASS
        val MINIMAL_WHITE get() = OBSIDIAN_MONOCHROME
        val CYAN_PULSE get() = TITANIUM_SILVER
    }
}

enum class HudGlassStyle(
    val label: String,
    val alpha: Float,
    @StringRes val labelRes: Int = 0,
    @StringRes val subtitleRes: Int = 0
) {
    DEEP_OBSIDIAN("Smoked Charcoal", 0.94f, R.string.enum_glass_smoked),
    LIGHT_BLUR("Deep Frosted Glass", 0.84f, R.string.enum_glass_frosted),
    ULTRA_TRANSPARENT("Ultra-Minimal Matte", 0.72f, R.string.enum_glass_minimal),
    SIMPLE_LIQUID_GLASS("Simple Liquid Glass", 0.94f, R.string.enum_glass_simple_liquid),
    SUSPENDED_LIQUID_GLASS("Suspended Liquid Glass", 0.46f, R.string.enum_glass_suspended_liquid),
    CRYSTAL_CLEAR_GLASS("Crystal Clear Glass", 0.32f, R.string.enum_glass_crystal),
    OBSIDIAN_ACRYLIC("Obsidian Acrylic", 0.67f, R.string.enum_glass_acrylic),
    PURE_GLASS("Pure Glass", 0.38f, R.string.enum_glass_pure),
    MATERIAL_TONAL("Material Tonal", 1.0f, R.string.enum_glass_material_tonal),
    STRAHL_GLASS("Strahl Glass", 0.84f, R.string.surface_style_strahl_glass_name, R.string.surface_style_strahl_glass_subtitle);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
    @Composable fun localizedSubtitle(): String = if (subtitleRes != 0) stringResource(subtitleRes) else ""
    fun localizedSubtitle(context: Context): String = if (subtitleRes != 0) context.getString(subtitleRes) else ""

    val isBackdropGlass: Boolean
        get() = this == SUSPENDED_LIQUID_GLASS ||
            this == CRYSTAL_CLEAR_GLASS ||
            this == OBSIDIAN_ACRYLIC ||
            this == PURE_GLASS

    val hasFloatingGlassBottomBar: Boolean
        get() = this == SIMPLE_LIQUID_GLASS || isBackdropGlass || this == MATERIAL_TONAL || this == STRAHL_GLASS

    companion object {
        val SMOKED_CHARCOAL get() = DEEP_OBSIDIAN
        val DEEP_FROSTED_GLASS get() = LIGHT_BLUR
        val ULTRA_MINIMAL_MATTE get() = ULTRA_TRANSPARENT
        val HIGH_CONTRAST_BORDERED get() = SIMPLE_LIQUID_GLASS

        fun fromStorageName(raw: String?): HudGlassStyle = when (raw) {
            "HIGH_CONTRAST_BORDERED" -> SIMPLE_LIQUID_GLASS
            else -> entries.find { it.name == raw } ?: DEEP_OBSIDIAN
        }
    }
}

enum class ThumbnailCornerStyle(
    val label: String,
    val cornerDp: Int,
    @StringRes val labelRes: Int = 0
) {
    SHARP_4DP("Sharp 4dp", 4, R.string.enum_corner_sharp_4),
    BALANCED_10DP("Balanced 10dp", 10, R.string.enum_corner_balanced_10),
    ROUNDED_16DP("Rounded 16dp", 16, R.string.enum_corner_rounded_16);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class ListRowDensity(
    val label: String,
    val verticalPaddingDp: Int,
    val thumbHeightDp: Int,
    val videoThumbWidthDp: Int,
    val folderThumbWidthDp: Int,
    @StringRes val labelRes: Int = 0
) {
    COMPACT("Compact", verticalPaddingDp = 5, thumbHeightDp = 44, videoThumbWidthDp = 78, folderThumbWidthDp = 62, labelRes = R.string.enum_density_compact),
    COMFORTABLE("Comfortable", verticalPaddingDp = 11, thumbHeightDp = 56, videoThumbWidthDp = 96, folderThumbWidthDp = 72, labelRes = R.string.enum_density_comfortable),
    SPACIOUS_CINEMA("Spacious", verticalPaddingDp = 18, thumbHeightDp = 70, videoThumbWidthDp = 118, folderThumbWidthDp = 88, labelRes = R.string.enum_density_spacious);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class PlayerControlsTheme(
    val label: String,
    val subtitle: String,
    @StringRes val labelRes: Int = 0,
    @StringRes val subtitleRes: Int = 0
) {
    DEFAULT_ONYX_CLASSIC(
        label = "Default (Onyx Classic)",
        subtitle = "Solid white 60dp circle Play/Pause, smoked-glass circles & pill meters",
        labelRes = R.string.enum_ctrl_default,
        subtitleRes = R.string.enum_ctrl_default_sub
    ),
    FROSTED_SQUIRCLE(
        label = "Frosted Squircle",
        subtitle = "Smooth 14dp squircle glass buttons & liquid-fill glass chambers",
        labelRes = R.string.enum_ctrl_squircle,
        subtitleRes = R.string.enum_ctrl_squircle_sub
    ),
    MINIMAL_WIREFRAME(
        label = "Minimal Wireframe",
        subtitle = "Zero-fill transparent buttons with 1.3dp ring outlines & 4dp tracks",
        labelRes = R.string.enum_ctrl_wireframe,
        subtitleRes = R.string.enum_ctrl_wireframe_sub
    ),
    CINEMA_DOCK(
        label = "Cinema Dock",
        subtitle = "Unified floating smoked-glass stadium dock capsule & tick-marked meters",
        labelRes = R.string.enum_ctrl_dock,
        subtitleRes = R.string.enum_ctrl_dock_sub
    ),
    SEGMENTED_PILL(
        label = "Segmented Pill",
        subtitle = "Wide stadium Play/Pause pill, capsule Prev/Next & detached top badge",
        labelRes = R.string.enum_ctrl_segmented,
        subtitleRes = R.string.enum_ctrl_segmented_sub
    ),
    TACTILE_MATTE(
        label = "Tactile Matte",
        subtitle = "Deep carbon-matte #0B0B0E buttons with dual bevel rings & studio fader",
        labelRes = R.string.enum_ctrl_matte,
        subtitleRes = R.string.enum_ctrl_matte_sub
    ),
    DYNAMIC_ACCENT_GLOW(
        label = "Dynamic Accent Glow",
        subtitle = "Curated Accent Color with soft radial outer glow & tinted glass borders",
        labelRes = R.string.enum_ctrl_glow,
        subtitleRes = R.string.enum_ctrl_glow_sub
    ),
    PURE_GLASS(
        label = "Pure Glass",
        subtitle = "Translucent curved optical-glass discs with directional specular rims",
        labelRes = R.string.enum_glass_pure,
        subtitleRes = R.string.enum_ctrl_pure_glass_sub
    ),
    MATERIAL_EXPRESSIVE(
        label = "Material Expressive",
        subtitle = "Tonal pills & shape-morphing controls",
        labelRes = R.string.enum_ctrl_m3e,
        subtitleRes = R.string.enum_ctrl_m3e_sub
    ),
    ENDE(
        label = "Ende",
        subtitle = "Twilight capsules, brass rims & warm glow",
        labelRes = R.string.player_controls_theme_ende_name,
        subtitleRes = R.string.player_controls_theme_ende_subtitle
    );

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
    @Composable fun localizedSubtitle(): String = if (subtitleRes != 0) stringResource(subtitleRes) else subtitle
    fun localizedSubtitle(context: Context): String = if (subtitleRes != 0) context.getString(subtitleRes) else subtitle
}

enum class PlayerSliderTheme(
    val label: String,
    val subtitle: String,
    @StringRes val labelRes: Int = 0,
    @StringRes val subtitleRes: Int = 0
) {
    DEFAULT(
        label = "Default",
        subtitle = "6dp rounded capsule track with 4x18dp vertical pill thumb & end-dot",
        labelRes = R.string.enum_size_default,
        subtitleRes = R.string.enum_slider_default_sub
    ),
    WAVY(
        label = "Wavy",
        subtitle = "Flowing sinusoidal wave on played track with 13dp circular thumb",
        labelRes = R.string.enum_slider_wavy,
        subtitleRes = R.string.enum_slider_wavy_sub
    ),
    SLIM(
        label = "Slim",
        subtitle = "Clean thumb-less 7dp continuous rounded capsule bar",
        labelRes = R.string.enum_slider_slim,
        subtitleRes = R.string.enum_slider_slim_sub
    ),
    SQUIGGLY(
        label = "Squiggly",
        subtitle = "High-frequency expressive wave with 3.5x18dp vertical bar thumb",
        labelRes = R.string.enum_slider_squiggly,
        subtitleRes = R.string.enum_slider_squiggly_sub
    ),
    PRECISION_RING(
        label = "Precision Ring",
        subtitle = "4dp track with hollow 14dp circular target-ring thumb",
        labelRes = R.string.enum_slider_ring,
        subtitleRes = R.string.enum_slider_ring_sub
    ),
    SEGMENTED(
        label = "Segmented",
        subtitle = "5dp micro-segmented track with 12dp rounded-diamond thumb",
        labelRes = R.string.enum_slider_segmented,
        subtitleRes = R.string.enum_slider_segmented_sub
    ),
    LASER_FILAMENT(
        label = "Laser Filament",
        subtitle = "Ultra-thin 2.5dp filament line with accent halo & 16x6dp glider",
        labelRes = R.string.enum_slider_laser,
        subtitleRes = R.string.enum_slider_laser_sub
    ),
    LIQUID_CAPSULE(
        label = "Liquid Capsule",
        subtitle = "Knobless frosted-glass capsule that springs thicker while scrubbing",
        labelRes = R.string.enum_slider_liquid,
        subtitleRes = R.string.enum_slider_liquid_sub
    ),
    MATERIAL_EXPRESSIVE(
        label = "Material Expressive",
        subtitle = "Animated wavy track & pill handle",
        labelRes = R.string.enum_ctrl_m3e,
        subtitleRes = R.string.enum_slider_m3e_sub
    ),
    ERA(
        label = "Era",
        subtitle = "Antique gold rail & ruby crescent orb",
        labelRes = R.string.player_slider_theme_era_name,
        subtitleRes = R.string.player_slider_theme_era_subtitle
    );

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
    @Composable fun localizedSubtitle(): String = if (subtitleRes != 0) stringResource(subtitleRes) else subtitle
    fun localizedSubtitle(context: Context): String = if (subtitleRes != 0) context.getString(subtitleRes) else subtitle
}

enum class NewTagPeriod(
    val label: String,
    val durationSeconds: Long,
    @StringRes val labelRes: Int = 0
) {
    HOURS_24("24 Hours", 24 * 3600L, R.string.enum_new_24h),
    DAYS_3("3 Days", 3 * 24 * 3600L, R.string.enum_new_3d),
    DAYS_7("7 Days", 7 * 24 * 3600L, R.string.enum_new_7d),
    DAYS_14("14 Days", 14 * 24 * 3600L, R.string.enum_new_14d),
    DAYS_30("30 Days", 30 * 24 * 3600L, R.string.enum_new_30d),
    OFF("Off", 0L, R.string.label_off);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class DefaultOrientationOption(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    AUTO_VIDEO_ASPECT("Auto Video Aspect Ratio", R.string.enum_orient_auto_video),
    SENSOR_LANDSCAPE("Sensor Landscape", R.string.enum_orient_sensor_landscape),
    SYSTEM_DEFAULT("System Default", R.string.enum_orient_system_default),
    LOCKED_PORTRAIT("Locked Portrait", R.string.enum_orient_locked_portrait);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class CutoutMode(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    EXTEND_INTO_CUTOUT("Extend into Camera Cutout", R.string.enum_cutout_extend),
    LETTERBOX_CUTOUT("Letterbox Cutout", R.string.enum_cutout_letterbox);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class ResumeMode(
    val label: String,
    val description: String,
    @StringRes val labelRes: Int = 0,
    @StringRes val descriptionRes: Int = 0
) {
    RESUME_AUTOMATICALLY("Resume automatically", "Continue directly from last stopped timestamp", R.string.enum_resume_auto, R.string.enum_resume_auto_desc),
    ASK_EVERY_TIME("Ask every time", "Prompt 'Resume from timestamp or Start Over?'", R.string.enum_resume_ask, R.string.enum_resume_ask_desc),
    START_FROM_BEGINNING("Always start from beginning", "Always start playback at 00:00", R.string.enum_resume_start, R.string.enum_resume_start_desc);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
    @Composable fun localizedDescription(): String = if (descriptionRes != 0) stringResource(descriptionRes) else description
    fun localizedDescription(context: Context): String = if (descriptionRes != 0) context.getString(descriptionRes) else description
}

enum class AudioOutputChannelMode(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    AUTO("Auto (Native Layout)", R.string.enum_audio_ch_auto),
    STEREO("Stereo 2.0", R.string.enum_audio_ch_stereo_2_0),
    DOWNMIX_5_1("Downmix 5.1 to Stereo", R.string.enum_audio_ch_downmix_5_1);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class BackgroundPipBehavior(
    val label: String,
    val description: String,
    @StringRes val labelRes: Int = 0,
    @StringRes val descriptionRes: Int = 0
) {
    AUTO_PIP(
        "Auto Picture-in-Picture",
        "Automatically shrink into a floating PiP window when pressing Home or switching apps",
        R.string.enum_pip_behavior_auto,
        R.string.enum_pip_behavior_auto_desc
    ),
    BACKGROUND_AUDIO(
        "Background Audio Only",
        "Keep audio playing smoothly in the background with lockscreen & notification controls",
        R.string.enum_pip_behavior_audio,
        R.string.enum_pip_behavior_audio_desc
    ),
    PAUSE_ON_EXIT(
        "Pause Playback",
        "Pause the video immediately when leaving Onyx or switching apps",
        R.string.enum_pip_behavior_pause,
        R.string.enum_pip_behavior_pause_desc
    );

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
    @Composable fun localizedDescription(): String = if (descriptionRes != 0) stringResource(descriptionRes) else description
    fun localizedDescription(context: Context): String = if (descriptionRes != 0) context.getString(descriptionRes) else description
}

enum class PipWindowMode(
    val label: String,
    val description: String,
    @StringRes val labelRes: Int = 0,
    @StringRes val descriptionRes: Int = 0
) {
    SYSTEM_PIP(
        "Native System PiP",
        "Android's built-in Picture-in-Picture window with system media controls & gesture morph",
        R.string.enum_pip_win_system,
        R.string.enum_pip_win_system_desc
    ),
    CUSTOM_RESIZABLE_POPUP(
        "Custom Resizable Popup",
        "True OS-level floating overlay with drag, pinch-to-resize, corner grip & quick audio handoff",
        R.string.enum_pip_win_popup,
        R.string.enum_pip_win_popup_desc
    );

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
    @Composable fun localizedDescription(): String = if (descriptionRes != 0) stringResource(descriptionRes) else description
    fun localizedDescription(context: Context): String = if (descriptionRes != 0) context.getString(descriptionRes) else description
}

enum class AppBaseThemeMode(
    val label: String,
    val subtitle: String,
    @StringRes val labelRes: Int = 0,
    @StringRes val subtitleRes: Int = 0
) {
    AMOLED("AMOLED", "True Black Default (#000000)", 0, R.string.enum_base_amoled_sub),
    DARK("Dark", "Carbon Slate Cinema (#0F1116)", R.string.enum_base_dark, R.string.enum_base_dark_sub),
    LIGHT("Light", "Clean Frosted Daylight (#F4F5F7)", R.string.enum_base_light, R.string.enum_base_light_sub);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
    @Composable fun localizedSubtitle(): String = if (subtitleRes != 0) stringResource(subtitleRes) else subtitle
    fun localizedSubtitle(context: Context): String = if (subtitleRes != 0) context.getString(subtitleRes) else subtitle
}

enum class AppUiTheme(
    val label: String,
    val subtitle: String,
    @StringRes val labelRes: Int = 0,
    @StringRes val subtitleRes: Int = 0
) {
    PURE_ONYX("Pure Onyx", "True #000000 OLED black", 0, R.string.enum_ui_pure_onyx_sub),
    SMOKED_HORIZON("Smoked Horizon", "Velvety dark charcoal top fade", R.string.enum_ui_smoked_horizon, R.string.enum_ui_smoked_horizon_sub),
    DYNAMIC_CINEMA("Dynamic Cinema", "Ambient wash from last video", R.string.enum_ui_dynamic_cinema, R.string.enum_ui_dynamic_cinema_sub),
    CARBON_SLATE("Carbon Slate", "Matte architectural graphite", R.string.enum_ui_carbon_slate, R.string.enum_ui_carbon_slate_sub),
    MIDNIGHT_OBSIDIAN("Midnight Obsidian", "Ultra-dark nocturnal navy haze", R.string.enum_ui_midnight_obsidian, R.string.enum_ui_midnight_obsidian_sub),
    TUNGSTEN_NOIR("Tungsten Noir", "Warm dark cinema projection glow", R.string.enum_ui_tungsten_noir, R.string.enum_ui_tungsten_noir_sub),
    OBSIDIAN_WIREFRAME("Obsidian Wireframe", "Zero-fill crisp silver outlines", R.string.enum_ui_wireframe, R.string.enum_ui_wireframe_sub),
    PURE_GLASS("Pure Glass", "Optical translucent glass across all modes", R.string.enum_glass_pure, R.string.enum_ui_pure_glass_sub),
    MATERIAL_EXPRESSIVE("Material Expressive", "Dynamic tonal & expressive motion", R.string.enum_ctrl_m3e, R.string.enum_ui_m3e_sub),
    AUREOLE("Aureole", "Warm cream, twilight skies, unhurried pace", R.string.theme_aureole_name, R.string.theme_aureole_subtitle);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
    @Composable fun localizedSubtitle(): String = if (subtitleRes != 0) stringResource(subtitleRes) else subtitle
    fun localizedSubtitle(context: Context): String = if (subtitleRes != 0) context.getString(subtitleRes) else subtitle
}

@Immutable
data class RememberStateConfig(
    // 4 ON BY DEFAULT:
    val loopMode: Boolean = true,
    val playbackSpeedPerVideo: Boolean = true,
    val aspectRatio: Boolean = true,
    val audioTrack: Boolean = true,
    // ALL OTHER 10 OFF BY DEFAULT:
    val playbackSpeedPerFolder: Boolean = false,
    val playbackSpeedAllVideos: Boolean = false,
    val backgroundPlay: Boolean = false,
    val shuffle: Boolean = false,
    val mute: Boolean = false,
    val pipMode: Boolean = false,
    val abRepeat: Boolean = false,
    val equalizer: Boolean = false,
    val nightMode: Boolean = false,
    val screenBrightness: Boolean = false
)

data class SavedVideoAudioPreference(
    val trackId: String? = null,
    val language: String? = null,
    val label: String? = null,
    val channelCount: Int = -1,
    val mimeType: String? = null,
    val audioIndex: Int = -1
)

enum class ListSwipeAction(
    val label: String,
    val shortLabel: String,
    @StringRes val labelRes: Int = 0,
    @StringRes val shortLabelRes: Int = 0
) {
    MOVE_TO_VAULT("Move to Vault", "Vault", R.string.enum_swipe_move_to_vault, R.string.tab_vault),
    DELETE("Delete", "Delete", R.string.action_delete, R.string.action_delete),
    SHARE("Share", "Share", R.string.action_share, R.string.action_share),
    RENAME("Rename", "Rename", R.string.action_rename, R.string.action_rename),
    INFO("Video Info", "Info", R.string.enum_swipe_video_info, R.string.action_info),
    OFF("Off", "Off", R.string.label_off, R.string.label_off);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
    @Composable fun localizedShortLabel(): String = if (shortLabelRes != 0) stringResource(shortLabelRes) else shortLabel
    fun localizedShortLabel(context: Context): String = if (shortLabelRes != 0) context.getString(shortLabelRes) else shortLabel

    companion object {
        fun fromStorageName(raw: String?, fallback: ListSwipeAction): ListSwipeAction {
            if (raw.isNullOrBlank()) return fallback
            return entries.find { it.name.equals(raw, ignoreCase = true) } ?: fallback
        }
    }
}

enum class FolderSwipeAction(
    val label: String,
    val shortLabel: String,
    @StringRes val labelRes: Int = 0,
    @StringRes val shortLabelRes: Int = 0
) {
    PLAY("Play", "Play", R.string.action_play, R.string.action_play),
    HIDE("Hide Folder", "Hide", R.string.enum_swipe_hide_folder, R.string.action_hide),
    MARK_WATCHED("Mark Watched", "Watched", R.string.enum_swipe_mark_watched, R.string.batch_watched),
    INFO("Folder Info", "Info", R.string.enum_swipe_folder_info, R.string.action_info),
    OFF("Off", "Off", R.string.label_off, R.string.label_off);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
    @Composable fun localizedShortLabel(): String = if (shortLabelRes != 0) stringResource(shortLabelRes) else shortLabel
    fun localizedShortLabel(context: Context): String = if (shortLabelRes != 0) context.getString(shortLabelRes) else shortLabel

    companion object {
        fun fromStorageName(raw: String?, fallback: FolderSwipeAction): FolderSwipeAction {
            if (raw.isNullOrBlank()) return fallback
            return entries.find { it.name.equals(raw, ignoreCase = true) } ?: fallback
        }
    }
}

enum class AppFontPreset(
    val label: String,
    val subtitle: String,
    val isBuiltIn: Boolean = true,
    @StringRes val labelRes: Int = 0,
    @StringRes val subtitleRes: Int = 0
) {
    DEFAULT("Default", "Standard Android Roboto", labelRes = R.string.enum_size_default, subtitleRes = R.string.enum_font_default_sub),
    DEVICE_FONT("Device Font", "Matches your phone's system font", labelRes = R.string.enum_font_device, subtitleRes = R.string.enum_font_device_sub),
    // Proper font family names stay untranslated
    ONYX_DUNE("Onyx Dune", "Signature circular arches", subtitleRes = R.string.enum_font_onyx_dune_sub),
    PLUS_JAKARTA_SANS("Plus Jakarta Sans", "Warm modern geometric", subtitleRes = R.string.enum_font_jakarta_sub),
    SPACE_GROTESK("Space Grotesk", "Editorial technical sans", subtitleRes = R.string.enum_font_grotesk_sub),
    SORA("Sora", "Wide architectural geometric", subtitleRes = R.string.enum_font_sora_sub),
    JETBRAINS_MONO("JetBrains Mono", "Precision monospace", subtitleRes = R.string.enum_font_jetbrains_sub),
    INTER("Inter", "Crisp neutral sans-serif", subtitleRes = R.string.enum_font_inter_sub),
    CUSTOM("Custom Font", "Imported .ttf / .otf font", isBuiltIn = false, labelRes = R.string.enum_font_custom, subtitleRes = R.string.enum_font_custom_sub);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
    @Composable fun localizedSubtitle(): String = if (subtitleRes != 0) stringResource(subtitleRes) else subtitle
    fun localizedSubtitle(context: Context): String = if (subtitleRes != 0) context.getString(subtitleRes) else subtitle

    companion object {
        val BUILT_IN_PRESETS: List<AppFontPreset> = entries.filter { it.isBuiltIn }

        fun fromStorageName(raw: String?): AppFontPreset {
            if (raw.isNullOrBlank()) return DEFAULT
            // Safe migration for removed/renamed legacy presets
            if (raw.equals("SYSTEM_DEFAULT", ignoreCase = true)) {
                return DEFAULT
            }
            return entries.find { it.name.equals(raw, ignoreCase = true) } ?: DEFAULT
        }
    }
}

enum class PerformanceEffectsPreset(
    val label: String,
    val enableBackdropBlur: Boolean,
    val enableNavBarAnimations: Boolean,
    val enableFolderEffects: Boolean,
    @StringRes val labelRes: Int = 0
) {
    FULL(
        label = "Full",
        enableBackdropBlur = true,
        enableNavBarAnimations = true,
        enableFolderEffects = true,
        labelRes = R.string.enum_perf_full
    ),
    BALANCED(
        label = "Balanced",
        enableBackdropBlur = false,
        enableNavBarAnimations = true,
        enableFolderEffects = false,
        labelRes = R.string.enum_clean_balanced
    ),
    LITE(
        label = "Lite",
        enableBackdropBlur = false,
        enableNavBarAnimations = false,
        enableFolderEffects = false,
        labelRes = R.string.enum_perf_lite
    );

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label

    companion object {
        fun resolve(
            enableBackdropBlur: Boolean,
            enableNavBarAnimations: Boolean,
            enableFolderEffects: Boolean
        ): PerformanceEffectsPreset? = entries.firstOrNull {
            it.enableBackdropBlur == enableBackdropBlur &&
                it.enableNavBarAnimations == enableNavBarAnimations &&
                it.enableFolderEffects == enableFolderEffects
        }

        fun summarySubtitle(
            enableBackdropBlur: Boolean,
            enableNavBarAnimations: Boolean,
            enableFolderEffects: Boolean
        ): String {
            return when (resolve(enableBackdropBlur, enableNavBarAnimations, enableFolderEffects)) {
                FULL -> "Full • All blur & animations"
                BALANCED -> "Balanced • Blur & folder effects off"
                LITE -> "Lite • Maximum speed"
                null -> {
                    val enabledCount =
                        (if (enableBackdropBlur) 1 else 0) +
                            (if (enableNavBarAnimations) 1 else 0) +
                            (if (enableFolderEffects) 1 else 0)
                    "Custom • $enabledCount of 3 enabled"
                }
            }
        }

        @Composable
        fun localizedSummarySubtitle(
            enableBackdropBlur: Boolean,
            enableNavBarAnimations: Boolean,
            enableFolderEffects: Boolean
        ): String {
            return when (resolve(enableBackdropBlur, enableNavBarAnimations, enableFolderEffects)) {
                FULL -> stringResource(R.string.enum_perf_full_summary)
                BALANCED -> stringResource(R.string.enum_perf_balanced_summary)
                LITE -> stringResource(R.string.enum_perf_lite_summary)
                null -> {
                    val enabledCount =
                        (if (enableBackdropBlur) 1 else 0) +
                            (if (enableNavBarAnimations) 1 else 0) +
                            (if (enableFolderEffects) 1 else 0)
                    pluralStringResource(R.plurals.perf_custom_enabled_count, enabledCount, enabledCount)
                }
            }
        }
    }
}

enum class PlayerToolTile(val id: String) {
    ASPECT_RATIO("aspect_ratio"),
    SPEED("playback_speed"),
    DISPLAY("display_settings"),
    PLAYLISTS("playlists"),
    NETWORK_STREAM("network_stream"),
    FILE_INFO("information"),
    SHARE("share"),
    EQUALIZER("equalizer"),
    SLEEP_TIMER("sleep_timer"),
    LOOP_AB("ab_repeat"),
    AUDIO_BOOST("audio_boost"),
    CUSTOMIZE_HUD("customize_ribbon");

    companion object {
        val ALL_IDS: Set<String> = entries.map { it.id }.toSet()

        fun sanitizeHiddenIds(rawIds: Iterable<String>?): Set<String> {
            if (rawIds == null) return emptySet()
            return rawIds
                .asSequence()
                .map { it.trim() }
                .filter { it in ALL_IDS }
                .toCollection(LinkedHashSet())
        }
    }
}

@Immutable
data class NocturneGlobalSettings(
    // UI & Themes settings
    val appUiTheme: AppUiTheme = AppUiTheme.PURE_ONYX,
    val baseThemeMode: AppBaseThemeMode = AppBaseThemeMode.AMOLED,
    val accentTheme: AccentThemeOption = AccentThemeOption.OBSIDIAN_MONOCHROME,
    val playerControlsTheme: PlayerControlsTheme = PlayerControlsTheme.DEFAULT_ONYX_CLASSIC,
    val playerSliderTheme: PlayerSliderTheme = PlayerSliderTheme.DEFAULT,
    val hudGlassStyle: HudGlassStyle = HudGlassStyle.DEEP_OBSIDIAN,
    val glassBorderGlowIntensity: Float = 0.35f,
    val thumbnailCornerStyle: ThumbnailCornerStyle = ThumbnailCornerStyle.BALANCED_10DP,
    val listRowDensity: ListRowDensity = ListRowDensity.COMFORTABLE,
    val showFloatingResumeMiniBar: Boolean = true,
    val smartContextResume: Boolean = true,
    val bottomNavTabs: List<BottomTab> = BottomTab.DEFAULT_TABS,
    val navBarMode: NavigationBarMode = NavigationBarMode.FIXED,
    val navBarScrollSensitivity: NavBarScrollSensitivity = NavBarScrollSensitivity.BALANCED,
    val navBarShowLabels: Boolean = true,
    val pinFirstShortcutToHomeTopBar: Boolean = false,
    val navBarHeightPercent: Int = 100,
    val navBarMaxWidthPercent: Int = 100,
    val navBarButtonSpacingDp: Int = 8,
    val appFontPreset: AppFontPreset = AppFontPreset.DEFAULT,
    val customFontFileName: String = "",
    val customFontDisplayName: String = "",
    val enableBackdropBlur: Boolean = true,
    val enableNavBarAnimations: Boolean = true,
    val enableFolderEffects: Boolean = true,

    // A. Settings -> List & Metadata Customization
    val highlightLastMediaInFolder: Boolean = true,
    val scrollToLastMedia: Boolean = false,
    val selectThumbnailToMultiSelect: Boolean = false,
    val newTagPeriod: NewTagPeriod = NewTagPeriod.DAYS_7,
    val hiddenFolderBucketIds: Set<String> = emptySet(),
    val hiddenFolderPaths: Set<String> = emptySet(),
    val showHiddenFolders: Boolean = false,
    val listSwipeGesturesEnabled: Boolean = true,
    val videoSwipeRightAction: ListSwipeAction = ListSwipeAction.MOVE_TO_VAULT,
    val videoSwipeLeftAction: ListSwipeAction = ListSwipeAction.DELETE,
    val folderSwipeRightAction: FolderSwipeAction = FolderSwipeAction.PLAY,
    val folderSwipeLeftAction: FolderSwipeAction = FolderSwipeAction.HIDE,
    val swipeHomeFoldersEnabled: Boolean = true,
    val swipeHistoryEnabled: Boolean = true,
    val swipeVaultEnabled: Boolean = true,
    val enabledFileExtensions: Set<String> = DEFAULT_VIDEO_EXTENSIONS,
    val showResolutionBadge: Boolean = true,
    val showFileSize: Boolean = true,
    val showFileExtension: Boolean = true,
    val showNewTag: Boolean = true,
    val showFolderVideoCount: Boolean = true,
    val showFolderTotalSize: Boolean = true,
    val showFolderNewTag: Boolean = true,
    val showSubtitleTag: Boolean = true,

    // B. Settings -> Player
    val defaultOrientation: DefaultOrientationOption = DefaultOrientationOption.AUTO_VIDEO_ASPECT,
    val cutoutMode: CutoutMode = CutoutMode.EXTEND_INTO_CUTOUT,
    val hideStatusBarInPlayerControls: Boolean = false,
    val edgeAlignedLandscapeHud: Boolean = false,
    val showScreenLockButton: Boolean = true,
    val rememberBrightnessAcrossSessions: Boolean = false,
    val rememberManualZoomAllVideos: Boolean = false,
    val rememberManualZoomPerVideo: Boolean = false,
    val fastKeyframeScrubbing: Boolean = true,
    val useSeekPreviewCard: Boolean = true,
    val showChaptersOnPlayer: Boolean = true,
    val resumeMode: ResumeMode = ResumeMode.RESUME_AUTOMATICALLY,
    val enabledAspectRatios: Set<String> = DEFAULT_ASPECT_RATIOS,
    val rememberState: RememberStateConfig = RememberStateConfig(),
    val hiddenPlayerToolIds: Set<String> = emptySet(),

    // B2. Settings -> Background & PiP
    val backgroundPipBehavior: BackgroundPipBehavior = BackgroundPipBehavior.AUTO_PIP,
    val pipWindowMode: PipWindowMode = PipWindowMode.SYSTEM_PIP,
    val smoothSwitchAudioFade: Boolean = true,
    val pipAutoPauseWhenDismissed: Boolean = true,
    val popupRememberSizeAndPosition: Boolean = true,

    // C. Settings -> Decoder
    val hwPlusLocalDefault: Boolean = true,
    val hwPlusNetworkDefault: Boolean = true,
    val tryHwIfHwPlusFails: Boolean = true,
    val tryHwPlusIfHwFails: Boolean = true,
    val hwPlusAudioOnSwVideo: Boolean = true,
    val correctAspectRatio: Boolean = true,
    val calibratePlaybackPositionSec: Float = 0.00f, // -0.50f .. +0.50f

    // D. Settings -> Audio, Subtitle & General / Development
    val audioOutputChannelMode: AudioOutputChannelMode = AudioOutputChannelMode.AUTO,
    val pauseOnAudioFocusLoss: Boolean = true,
    val autoPauseOnHeadphoneDisconnect: Boolean = true,
    val preferredAudioLanguage: String = "",
    val preferredSubtitleLanguage: String = "",
    val autoLoadMatchingSrt: Boolean = true,
    val liveDecoderDebugOverlay: Boolean = false,
    val showStartupAnimation: Boolean = true
) {
    companion object {
        val DEFAULT_VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "avi", "mov", "webm", "flv", "ts", "m4v", "3gp"
        )
        val DEFAULT_ASPECT_RATIOS: Set<String> = AspectRatioMode.entries.map { it.label }.toSet()
    }
}

data class OnyxLanguageOption(
    val code: String,
    val displayName: String,
    val nativeName: String = "",
    val iso3Aliases: List<String> = emptyList()
)

object OnyxMediaLanguages {
    const val CODE_AUTO: String = ""
    const val CODE_OFF: String = "off"
    const val CODE_SYSTEM: String = "system"

    val CURATED_LANGUAGES: List<OnyxLanguageOption> = listOf(
        OnyxLanguageOption("en", "English", "English", listOf("eng")),
        OnyxLanguageOption("ja", "Japanese", "日本語", listOf("jpn")),
        OnyxLanguageOption("hi", "Hindi", "हिन्दी", listOf("hin")),
        OnyxLanguageOption("ta", "Tamil", "தமிழ்", listOf("tam")),
        OnyxLanguageOption("te", "Telugu", "తెలుగు", listOf("tel")),
        OnyxLanguageOption("ko", "Korean", "한국어", listOf("kor")),
        OnyxLanguageOption("es", "Spanish", "Español", listOf("spa")),
        OnyxLanguageOption("fr", "French", "Français", listOf("fra", "fre")),
        OnyxLanguageOption("de", "German", "Deutsch", listOf("deu", "ger")),
        OnyxLanguageOption("zh", "Chinese", "中文", listOf("zho", "chi")),
        OnyxLanguageOption("ar", "Arabic", "العربية", listOf("ara")),
        OnyxLanguageOption("ru", "Russian", "Русский", listOf("rus")),
        OnyxLanguageOption("pt", "Portuguese", "Português", listOf("por")),
        OnyxLanguageOption("it", "Italian", "Italiano", listOf("ita")),
        OnyxLanguageOption("id", "Indonesian", "Bahasa Indonesia", listOf("ind")),
        OnyxLanguageOption("tr", "Turkish", "Türkçe", listOf("tur")),
        OnyxLanguageOption("ml", "Malayalam", "മലയാളം", listOf("mal")),
        OnyxLanguageOption("bn", "Bengali", "বাংলা", listOf("ben")),
        OnyxLanguageOption("kn", "Kannada", "ಕನ್ನಡ", listOf("kan")),
        OnyxLanguageOption("mr", "Marathi", "मराठी", listOf("mar")),
        OnyxLanguageOption("pa", "Punjabi", "ਪੰਜਾਬੀ", listOf("pan")),
        OnyxLanguageOption("ur", "Urdu", "اردو", listOf("urd")),
        OnyxLanguageOption("th", "Thai", "ไทย", listOf("tha")),
        OnyxLanguageOption("vi", "Vietnamese", "Tiếng Việt", listOf("vie")),
        OnyxLanguageOption("pl", "Polish", "Polski", listOf("pol")),
        OnyxLanguageOption("nl", "Dutch", "Nederlands", listOf("nld", "dut")),
        OnyxLanguageOption("uk", "Ukrainian", "Українська", listOf("ukr")),
        OnyxLanguageOption("fa", "Persian", "فارسی", listOf("fas", "per")),
        OnyxLanguageOption("tl", "Filipino / Tagalog", "Filipino", listOf("tgl", "fil")),
        OnyxLanguageOption("sv", "Swedish", "Svenska", listOf("swe"))
    )

    fun deviceLanguageDisplayName(): String {
        val locale = Locale.getDefault()
        val display = locale.getDisplayLanguage(Locale.ENGLISH).trim()
        return if (display.isNotEmpty()) {
            display.replaceFirstChar { it.uppercaseChar() }
        } else {
            locale.language.uppercase(Locale.US).ifBlank { "System" }
        }
    }

    fun resolveAudioDisplayLabel(code: String): String {
        val normalized = code.trim().lowercase(Locale.US)
        if (normalized.isEmpty() || normalized == CODE_OFF) return "File Default (Auto)"
        if (normalized == CODE_SYSTEM) return "Device Language (${deviceLanguageDisplayName()})"
        val match = CURATED_LANGUAGES.firstOrNull { it.code == normalized }
        if (match != null) return match.displayName
        val resolved = runCatching { Locale(normalized).getDisplayLanguage(Locale.ENGLISH) }.getOrNull().orEmpty().trim()
        return resolved.takeIf { it.isNotEmpty() && !it.equals(normalized, ignoreCase = true) }
            ?.replaceFirstChar { it.uppercaseChar() }
            ?: normalized.uppercase(Locale.US)
    }

    fun resolveAudioDisplayLabel(code: String, context: Context): String {
        val normalized = code.trim().lowercase(Locale.US)
        if (normalized.isEmpty() || normalized == CODE_OFF) return context.getString(R.string.lang_file_default_auto)
        if (normalized == CODE_SYSTEM) return context.getString(R.string.lang_device_language_format, deviceLanguageDisplayName())
        val match = CURATED_LANGUAGES.firstOrNull { it.code == normalized }
        if (match != null) return match.displayName
        val resolved = runCatching { Locale(normalized).getDisplayLanguage(Locale.getDefault()) }.getOrNull().orEmpty().trim()
        return resolved.takeIf { it.isNotEmpty() && !it.equals(normalized, ignoreCase = true) }
            ?.replaceFirstChar { it.uppercaseChar() }
            ?: normalized.uppercase(Locale.US)
    }

    fun resolveSubtitleDisplayLabel(code: String): String {
        val normalized = code.trim().lowercase(Locale.US)
        if (normalized.isEmpty()) return "File Default (Auto)"
        if (normalized == CODE_OFF) return "Off (Disabled by Default)"
        if (normalized == CODE_SYSTEM) return "Device Language (${deviceLanguageDisplayName()})"
        val match = CURATED_LANGUAGES.firstOrNull { it.code == normalized }
        if (match != null) return match.displayName
        val resolved = runCatching { Locale(normalized).getDisplayLanguage(Locale.ENGLISH) }.getOrNull().orEmpty().trim()
        return resolved.takeIf { it.isNotEmpty() && !it.equals(normalized, ignoreCase = true) }
            ?.replaceFirstChar { it.uppercaseChar() }
            ?: normalized.uppercase(Locale.US)
    }

    fun resolveSubtitleDisplayLabel(code: String, context: Context): String {
        val normalized = code.trim().lowercase(Locale.US)
        if (normalized.isEmpty()) return context.getString(R.string.lang_file_default_auto)
        if (normalized == CODE_OFF) return context.getString(R.string.lang_off_disabled_default)
        if (normalized == CODE_SYSTEM) return context.getString(R.string.lang_device_language_format, deviceLanguageDisplayName())
        val match = CURATED_LANGUAGES.firstOrNull { it.code == normalized }
        if (match != null) return match.displayName
        val resolved = runCatching { Locale(normalized).getDisplayLanguage(Locale.getDefault()) }.getOrNull().orEmpty().trim()
        return resolved.takeIf { it.isNotEmpty() && !it.equals(normalized, ignoreCase = true) }
            ?.replaceFirstChar { it.uppercaseChar() }
            ?: normalized.uppercase(Locale.US)
    }

    /**
     * Resolves a stored preference code ("", "off", "system", or ISO 639-1) into an ordered array of
     * Media3-compatible language tags containing both 2-letter (ISO 639-1) and 3-letter (ISO 639-2B/T)
     * codes so MKV/MP4 tracks tagged e.g. "jpn"/"ja", "hin"/"hi", "eng"/"en", "fre"/"fra"/"fr" match reliably.
     */
    fun resolveMedia3LanguageTags(prefCode: String): Array<String> {
        val normalized = prefCode.trim().lowercase(Locale.US)
        if (normalized.isEmpty() || normalized == CODE_OFF) return emptyArray()

        val effectiveIso2 = if (normalized == CODE_SYSTEM) {
            Locale.getDefault().language.trim().lowercase(Locale.US)
        } else {
            normalized
        }
        if (effectiveIso2.isEmpty()) return emptyArray()

        val tags = LinkedHashSet<String>()
        tags.add(effectiveIso2)
        runCatching {
            val locale = Locale(effectiveIso2)
            val iso3 = locale.isO3Language.trim().lowercase(Locale.US)
            if (iso3.isNotEmpty()) tags.add(iso3)
        }
        CURATED_LANGUAGES.firstOrNull { it.code == effectiveIso2 }?.iso3Aliases?.forEach { alias ->
            val clean = alias.trim().lowercase(Locale.US)
            if (clean.isNotEmpty()) tags.add(clean)
        }
        // Normalize legacy Java ISO 639-1 quirks (Indonesian "in" <-> "id", Hebrew "iw" <-> "he")
        when (effectiveIso2) {
            "id" -> tags.add("in")
            "in" -> {
                tags.add("id")
                tags.add("ind")
            }
            "he" -> tags.add("iw")
            "iw" -> {
                tags.add("he")
                tags.add("heb")
            }
        }
        return tags.toTypedArray()
    }
}

@Immutable
data class VaultMediaEntry(
    val originalUriString: String,
    val originalFileName: String,
    val originalPath: String,
    val originalBucketId: String,
    val originalBucketName: String,
    val vaultFilePath: String,
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateAddedSec: Long,
    val dateModifiedSec: Long = dateAddedSec,
    val originalLastModifiedMs: Long = dateAddedSec * 1000L,
    val mimeType: String = "video/mp4",
    val isHeaderLocked: Boolean = false,
    val id: String = ""
)

@Immutable
data class VideoPlaylist(
    val id: String,
    val name: String,
    val description: String,
    val videoUris: List<String>,
    val createdAtMs: Long,
    val isSmartPlaylist: Boolean = false
)

enum class MediaManagerFilter(
    val label: String,
    @StringRes val labelRes: Int = 0
) {
    LARGE_VIDEOS("Large Videos", R.string.enum_mm_large),
    UNWATCHED_VIDEOS("Unwatched", R.string.enum_status_unwatched),
    COMPLETED_VIDEOS("Completed (>95%)", R.string.enum_mm_completed),
    POTENTIAL_DUPLICATES("Duplicates", R.string.enum_mm_duplicates);

    @Composable fun localizedLabel(): String = if (labelRes != 0) stringResource(labelRes) else label
    fun localizedLabel(context: Context): String = if (labelRes != 0) context.getString(labelRes) else label
}

enum class SettingsCategory(
    val title: String,
    val subtitle: String,
    @StringRes val titleRes: Int = 0,
    @StringRes val subtitleRes: Int = 0
) {
    ROOT("Settings", "Global Onyx Configuration", R.string.tab_settings, R.string.settings_cat_root_subtitle),
    UI_THEMES("UI & Themes", "App themes, navigation bar & visual styling", R.string.settings_cat_ui_themes_title, R.string.settings_cat_ui_themes_subtitle),
    NAVIGATION_BAR("Navigation Bar", "Customize bottom dock tabs", R.string.settings_cat_nav_bar_title, R.string.settings_cat_nav_bar_subtitle),
    VISUAL_STYLING("Visual Styling", "Accent colors, glass surfaces & player HUD appearance", R.string.settings_cat_visual_styling_title, R.string.settings_cat_visual_styling_subtitle),
    APP_FONT("App Font", "Built-in typefaces & custom .ttf / .otf import", R.string.settings_cat_app_font_title, R.string.settings_cat_app_font_subtitle),
    PERFORMANCE_EFFECTS("Performance & Effects", "Live blur, dock animations & folder depth effects", R.string.settings_cat_perf_effects_title, R.string.settings_cat_perf_effects_subtitle),
    LIST("List & Scanner", "Metadata badges, folders, NEW tag period & scanner extensions", R.string.settings_cat_list_title, R.string.settings_cat_list_subtitle),
    PLAYER("Player & Gestures", "Orientation, cutout, resume mode, gestures & scrubbing", R.string.settings_cat_player_title, R.string.settings_cat_player_subtitle),
    BACKGROUND_PIP("Background & PiP", "Auto-switch behavior, System PiP, resizable popup & smooth fade", R.string.settings_cat_bg_pip_title, R.string.settings_cat_bg_pip_subtitle),
    GESTURE_SENSITIVITY("Gesture Sensitivity", "Swipe seek, volume, brightness, double-tap & zoom", R.string.settings_cat_gesture_sens_title, R.string.settings_cat_gesture_sens_subtitle),
    AUDIO("Audio & Volume Boost", "200% boost limit, output channels, focus & headphone rules", R.string.settings_cat_audio_title, R.string.settings_cat_audio_subtitle),
    SUBTITLE("Subtitles", "Subtitle styles, font size, position & auto-load .srt", R.string.hud_tile_subtitles, R.string.settings_cat_subtitle_subtitle),
    SUBTITLE_FONT("Subtitle Font", "Built-in typefaces & custom .ttf / .otf import", R.string.settings_cat_subtitle_font_title, R.string.settings_cat_app_font_subtitle),
    GENERAL("General & Tools", "Network stream, external file picker, backup & diagnostics", R.string.settings_cat_general_title, R.string.settings_cat_general_subtitle),
    ABOUT("About", "Version, playback engine, open-source credits & diagnostics", R.string.settings_cat_about_title, R.string.settings_cat_about_subtitle);

    @Composable fun localizedTitle(): String = if (titleRes != 0) stringResource(titleRes) else title
    fun localizedTitle(context: Context): String = if (titleRes != 0) context.getString(titleRes) else title
    @Composable fun localizedSubtitle(): String = if (subtitleRes != 0) stringResource(subtitleRes) else subtitle
    fun localizedSubtitle(context: Context): String = if (subtitleRes != 0) context.getString(subtitleRes) else subtitle
}

enum class LibrarySubScreen {
    NONE,
    PRIVATE_VAULT,
    LIBRARY_HUB,
    VIDEO_PLAYLISTS,
    MEDIA_MANAGER,
    NETWORK_STREAM_HUB,
    MUSIC_MODE_QUEUE,
    SETTINGS_SUITE,
    SEARCH
}

@Immutable
data class LiveDecoderTelemetry(
    val fps: Float = 0f,
    val droppedFrames: Int = 0,
    val videoCodecName: String = "c2.qti.avc.decoder (HW+)",
    val audioCodecName: String = "c2.android.aac.decoder",
    val videoBitrateKbps: Int = 8450,
    val bufferedDurationMs: Long = 14_500L,
    val ramAllocatedMb: Int = 68
)

@Immutable
data class PlayerStatsSnapshot(
    val videoCodecLabel: String = "--",
    val videoResolution: String = "--",
    val videoFps: Float = 0f,
    val videoBitrateFormatted: String = "--",
    val dynamicRangeLabel: String = "SDR",
    val videoDecoderBadge: String = "HW",
    val videoDecoderName: String = "Initializing...",
    val audioCodecLabel: String = "--",
    val audioChannelLayout: String = "--",
    val audioSampleRateLabel: String = "--",
    val audioDecoderBadge: String = "--",
    val audioDecoderName: String = "--",
    val droppedVideoFrames: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val bufferedAheadMs: Long = 0L
)

@Immutable
data class VideoChapter(
    val index: Int,
    val title: String,
    val startMs: Long,
    val endMs: Long
)

data class ExternalLaunchRequest(
    val launchId: Long,
    val uri: Uri,
    val title: String,
    val sizeBytes: Long,
    val sessionId: Int = 0,
    val isWarmLaunch: Boolean = false,
    val hasExplicitTitle: Boolean = false,
    val httpHeaders: Map<String, String> = emptyMap()
)

@Immutable
data class VideoItem(
    val id: Long,
    val uri: Uri,
    val title: String,
    val displayName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val width: Int,
    val height: Int,
    val frameRate: Float,
    val bucketId: String,
    val bucketName: String,
    val path: String,
    val mimeType: String = "video/mp4",
    val lastPositionMs: Long = 0L,
    val watchCount: Int = 0,
    val lastPlayedTimestamp: Long = 0L,
    val isSampleStream: Boolean = false,
    val explicitWatched: Boolean? = null,
    val newThresholdSeconds: Long = 7 * 24 * 3600L,
    val isExternalIntent: Boolean = false,
    val matchedInternalUriString: String? = null
) {
    val uriString: String = uri.toString()

    val stableItemKey: String = "$uriString|$path"

    val resolutionPixels: Int = width * height

    val resolutionBadge: String = formatResolutionBadge(width, height)

    val extension: String = extractCleanVideoExtension(displayName, "mp4")

    val extensionUppercase: String = extension.uppercase(Locale.US)

    val formattedDuration: String = if (durationMs > 0L) formatDuration(durationMs) else ""

    val formattedSize: String = if (sizeBytes > 0L) formatFileSize(sizeBytes) else ""

    val defaultMetadataLine: String = if (formattedSize.isNotEmpty()) {
        "$resolutionBadge • $formattedSize • $extensionUppercase"
    } else {
        "$resolutionBadge • $extensionUppercase"
    }

    val vaultMetaLine: String = if (formattedSize.isNotEmpty()) {
        "$resolutionBadge • $formattedSize"
    } else {
        "$resolutionBadge • Stream"
    }

    val watchedUpToLabel: String = if (formattedDuration.isNotEmpty()) {
        "Watched up to ${formatDuration(lastPositionMs)} / $formattedDuration"
    } else {
        "Watched up to ${formatDuration(lastPositionMs)}"
    }

    val progressFraction: Float = if (durationMs > 0L) {
        (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val watchStatus: WatchStatus = resolveWatchStatus(
        explicitWatched = explicitWatched,
        watchCount = watchCount,
        lastPositionMs = lastPositionMs,
        durationMs = durationMs
    )

    val isNew: Boolean = isVideoConsideredNew(
        dateModifiedSec = dateModifiedSec,
        newThresholdSeconds = newThresholdSeconds,
        watchStatus = watchStatus,
        watchCount = watchCount,
        lastPlayedTimestamp = lastPlayedTimestamp
    )

    fun matchesPlaybackTarget(target: VideoItem?): Boolean {
        if (target == null) return false
        return matchesPlaybackTargetStrings(
            selfUri = uriString,
            selfMatchedUri = matchedInternalUriString,
            selfPath = path,
            selfId = id,
            selfBucketId = bucketId,
            targetUri = target.uriString,
            targetMatchedUri = target.matchedInternalUriString,
            targetPath = target.path,
            targetId = target.id,
            targetBucketId = target.bucketId
        )
    }

    fun isSeenOrWatched(): Boolean = isVideoSeenOrWatched(
        explicitWatched = explicitWatched,
        watchStatus = watchStatus,
        watchCount = watchCount,
        lastPlayedTimestamp = lastPlayedTimestamp,
        lastPositionMs = lastPositionMs
    )
}

internal fun normalizeMediaPathForMatch(rawPath: String?): String {
    if (rawPath.isNullOrBlank()) return ""
    val forward = rawPath.trim().replace('\\', '/')
    val withoutScheme = if (forward.startsWith("file://", ignoreCase = true)) {
        forward.removeRange(0, "file://".length)
    } else {
        forward
    }
    return withoutScheme.trimEnd('/').lowercase(Locale.US)
}

internal fun matchesPlaybackTargetStrings(
    selfUri: String,
    selfMatchedUri: String?,
    selfPath: String,
    selfId: Long,
    selfBucketId: String,
    targetUri: String,
    targetMatchedUri: String?,
    targetPath: String,
    targetId: Long,
    targetBucketId: String
): Boolean {
    val cleanSelfUri = selfUri.trim()
    val cleanTargetUri = targetUri.trim()
    if (cleanSelfUri.isNotEmpty() && cleanSelfUri == cleanTargetUri) return true

    val cleanSelfMatched = selfMatchedUri?.trim().orEmpty()
    val cleanTargetMatched = targetMatchedUri?.trim().orEmpty()
    if (cleanSelfMatched.isNotEmpty() &&
        (cleanSelfMatched == cleanTargetUri || cleanSelfMatched == cleanTargetMatched)
    ) {
        return true
    }
    if (cleanTargetMatched.isNotEmpty() && cleanSelfUri == cleanTargetMatched) {
        return true
    }

    val normalizedSelfPath = normalizeMediaPathForMatch(selfPath)
    val normalizedTargetPath = normalizeMediaPathForMatch(targetPath)
    if (normalizedSelfPath.isNotEmpty() && normalizedTargetPath.isNotEmpty()) {
        return normalizedSelfPath == normalizedTargetPath
    }

    if (selfId > 0L && targetId > 0L && selfId == targetId && selfBucketId == targetBucketId) {
        return true
    }
    return false
}

internal fun isVideoSeenOrWatched(
    explicitWatched: Boolean?,
    watchStatus: WatchStatus,
    watchCount: Int,
    lastPlayedTimestamp: Long,
    lastPositionMs: Long
): Boolean {
    if (explicitWatched == false) return false
    if (explicitWatched == true) return true
    if (watchStatus == WatchStatus.WATCHED) return true
    return watchCount > 0 || lastPlayedTimestamp > 0L || lastPositionMs > 0L
}

private const val WATCHED_HYBRID_MAX_REMAINING_MS = 8L * 60_000L

internal fun resolveWatchStatus(
    explicitWatched: Boolean?,
    watchCount: Int,
    lastPositionMs: Long,
    durationMs: Long
): WatchStatus {
    if (explicitWatched == true) return WatchStatus.WATCHED
    if (explicitWatched == false) return WatchStatus.UNWATCHED
    val fraction = if (durationMs > 0L) {
        (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val remainingMs = if (durationMs > 0L) (durationMs - lastPositionMs).coerceAtLeast(0L) else Long.MAX_VALUE
    val isHybridCompleted = watchCount > 0 && (
        fraction >= 0.95f || (fraction >= 0.90f && durationMs > 0L && remainingMs <= WATCHED_HYBRID_MAX_REMAINING_MS)
    )
    return when {
        isHybridCompleted -> WatchStatus.WATCHED
        lastPositionMs > 3_000L -> WatchStatus.IN_PROGRESS
        else -> WatchStatus.UNWATCHED
    }
}

internal fun isVideoConsideredNew(
    dateModifiedSec: Long,
    newThresholdSeconds: Long,
    watchStatus: WatchStatus,
    watchCount: Int,
    lastPlayedTimestamp: Long,
    nowSec: Long = System.currentTimeMillis() / 1000L
): Boolean {
    if (newThresholdSeconds <= 0L) return false
    if (watchStatus != WatchStatus.UNWATCHED || watchCount > 0 || lastPlayedTimestamp > 0L) return false
    return (nowSec - dateModifiedSec) <= newThresholdSeconds
}

internal fun shouldStartRewatchFromBeginning(video: VideoItem): Boolean {
    return video.watchStatus == WatchStatus.WATCHED && video.progressFraction >= 0.90f
}

internal fun resolveContextResumeTarget(
    videos: List<VideoItem>,
    lastPlayedUri: String?
): VideoItem? {
    if (videos.isEmpty()) return null

    val normalizedTarget = lastPlayedUri?.trim().orEmpty()
    if (normalizedTarget.isNotEmpty()) {
        val lastIndex = videos.indexOfFirst { item ->
            item.uriString == normalizedTarget ||
                (!item.matchedInternalUriString.isNullOrBlank() && item.matchedInternalUriString == normalizedTarget)
        }
        if (lastIndex >= 0) {
            val lastVideo = videos[lastIndex]
            if (lastVideo.watchStatus != WatchStatus.WATCHED) {
                return lastVideo
            }
            for (i in (lastIndex + 1) until videos.size) {
                if (videos[i].watchStatus != WatchStatus.WATCHED) {
                    return videos[i]
                }
            }
            for (i in 0 until lastIndex) {
                if (videos[i].watchStatus != WatchStatus.WATCHED) {
                    return videos[i]
                }
            }
            return videos.first()
        }
    }

    val mostRecentInProgress = videos
        .filter { it.watchStatus == WatchStatus.IN_PROGRESS }
        .maxByOrNull { it.lastPlayedTimestamp }
    if (mostRecentInProgress != null) {
        return mostRecentInProgress
    }

    return videos.firstOrNull { it.watchStatus == WatchStatus.UNWATCHED } ?: videos.first()
}

@Immutable
data class VideoFolder(
    val bucketId: String,
    val name: String,
    val path: String,
    val videos: List<VideoItem>,
    val containsLastPlayed: Boolean = false
) {
    val normalizedPath: String = normalizeFolderPath(path)

    val stableFolderKey: String = if (normalizedPath.isNotBlank()) {
        "${bucketId}_${normalizedPath.lowercase(Locale.US)}"
    } else {
        "${bucketId}_${name.trim().lowercase(Locale.US)}"
    }

    val videoCount: Int = videos.size

    val videoCountLabel: String = if (videoCount == 1) "1 video" else "$videoCount videos"

    val compactVideoCountLabel: String = if (videoCount == 1) "1 vid" else "$videoCount vids"

    val totalSizeBytes: Long = videos.sumOf { it.sizeBytes }

    val formattedTotalSize: String = formatFileSize(totalSizeBytes)

    val totalDurationMs: Long = videos.sumOf { it.durationMs }

    val formattedTotalDuration: String = formatDuration(totalDurationMs)

    val folderSubtitle: String = "$videoCountLabel • $formattedTotalSize"

    val compactFolderSubtitle: String = "$compactVideoCountLabel • $formattedTotalSize"

    val newestModifiedSec: Long = videos.maxOfOrNull { it.dateModifiedSec } ?: 0L

    val latestVideo: VideoItem? = videos.maxByOrNull { it.dateModifiedSec } ?: videos.firstOrNull()

    val previewVideos: List<VideoItem> = computeTopPreviewVideos(videos)

    val previewUris: List<Uri> = previewVideos.map { it.uri }

    val newVideoCount: Int = videos.count { it.isNew }

    val hasNewVideos: Boolean = newVideoCount > 0

    companion object {
        private fun computeTopPreviewVideos(videos: List<VideoItem>): List<VideoItem> {
            if (videos.size <= 3) {
                return videos.sortedByDescending { it.dateModifiedSec }
            }
            val top = ArrayList<VideoItem>(3)
            for (v in videos) {
                if (top.size < 3) {
                    top.add(v)
                    top.sortByDescending { it.dateModifiedSec }
                } else if (v.dateModifiedSec > top[2].dateModifiedSec) {
                    top[2] = v
                    top.sortByDescending { it.dateModifiedSec }
                }
            }
            return top
        }
    }
}

fun normalizeFolderPath(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    val forward = raw.trim().replace('\\', '/')
    val collapsed = if (forward.contains("//")) forward.replace(Regex("/+"), "/") else forward
    return if (collapsed.length > 1) collapsed.trimEnd('/') else collapsed
}

fun <T> List<T>.withUniqueLazyKeys(keySelector: (T) -> String): List<Pair<T, String>> {
    if (isEmpty()) return emptyList()
    return withUniqueLazyKeys(HashMap(size * 2), keySelector)
}

fun <T> List<T>.withUniqueLazyKeys(
    sharedCounts: MutableMap<String, Int>,
    keySelector: (T) -> String
): List<Pair<T, String>> {
    if (isEmpty()) return emptyList()
    val result = ArrayList<Pair<T, String>>(size)
    for (item in this) {
        val base = keySelector(item).ifBlank { "empty" }
        val count = sharedCounts[base] ?: 0
        sharedCounts[base] = count + 1
        val uniqueKey = if (count == 0) base else "${base}#dup$count"
        result.add(item to uniqueKey)
    }
    return result
}

@Immutable
data class HistoryGroupsState(
    val allHistoryVideos: List<VideoItem> = emptyList(),
    val todayVideos: List<VideoItem> = emptyList(),
    val yesterdayVideos: List<VideoItem> = emptyList(),
    val earlierVideos: List<VideoItem> = emptyList()
)

@Immutable
data class SearchResultsState(
    val filteredFolders: List<VideoFolder> = emptyList(),
    val filteredVideos: List<VideoItem> = emptyList()
)

@Immutable
data class TrackItem(
    val groupIndex: Int,
    val trackIndex: Int,
    val id: String,
    val label: String,
    val language: String,
    val codecInfo: String,
    val isSelected: Boolean,
    val isExternal: Boolean = false,
    val formatId: String? = null,
    val rawLanguage: String? = null,
    val rawLabel: String? = null,
    val textTrackIndex: Int = -1,
    val mimeType: String? = null
)

@Immutable
data class EqBand(
    val index: Int,
    val centerFreqHz: Int,
    val minLevelMb: Int,
    val maxLevelMb: Int,
    val currentLevelMb: Int
) {
    val freqLabel: String = if (centerFreqHz >= 1000) {
        String.format(Locale.US, "%.1fkHz", centerFreqHz / 1000f).replace(".0", "")
    } else {
        "${centerFreqHz}Hz"
    }
}

fun formatDuration(ms: Long, prefixNegative: Boolean = false): String {
    val safeMs = abs(ms).coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    val formatted = if (hours > 0L) {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
    return if (prefixNegative) "-$formatted" else formatted
}

fun formatDeltaMs(deltaMs: Long): String {
    val sign = if (deltaMs >= 0L) "+" else "-"
    val absSec = abs(deltaMs) / 1000L
    val minutes = absSec / 60L
    val seconds = absSec % 60L
    return String.format(Locale.US, "(%s%02d:%02d)", sign, minutes, seconds)
}

fun formatSyncOffsetSec(offsetMs: Long): String {
    if (offsetMs == 0L) return "0.00s"
    val sign = if (offsetMs > 0L) "+" else "-"
    val sec = abs(offsetMs) / 1000.0
    return String.format(Locale.US, "%s%.2fs", sign, sec)
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "Stream"
    val mb = bytes.toDouble() / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.1f MB", mb)
    }
}

fun formatResolutionBadge(width: Int, height: Int): String {
    val maxDim = maxOf(width, height)
    val minDim = minOf(width, height)
    return when {
        maxDim >= 3800 || minDim >= 2100 -> "4K"
        maxDim >= 2500 || minDim >= 1400 -> "2K"
        maxDim >= 1900 || minDim >= 1050 -> "1080p"
        maxDim >= 1260 || minDim >= 700 -> "720p"
        maxDim > 0 -> "${minDim}p"
        else -> "HD"
    }
}

private val PENDING_FILENAME_PREFIX_REGEX = Regex("^\\.pending-\\d+-", RegexOption.IGNORE_CASE)
private val INCOMPLETE_DOWNLOAD_SUFFIXES = listOf(".part", ".crdownload", ".tmp", ".download")

fun isPendingOrIncompleteFileName(nameOrUri: String?): Boolean {
    if (nameOrUri.isNullOrBlank()) return false
    val decoded = nameOrUri
        .substringBefore('?')
        .substringBefore('#')
        .let { candidate ->
            runCatching { Uri.decode(candidate) }.getOrDefault(candidate)
        }
    val baseName = decoded.substringAfterLast('/').substringAfterLast('\\').trim()
    if (baseName.isEmpty()) return false
    if (baseName.startsWith(".pending-", ignoreCase = true)) return true
    return INCOMPLETE_DOWNLOAD_SUFFIXES.any { suffix ->
        baseName.endsWith(suffix, ignoreCase = true)
    }
}

fun extractCleanVideoExtension(nameOrUri: String?, fallback: String = ""): String {
    if (nameOrUri.isNullOrBlank()) return fallback
    val decoded = nameOrUri
        .substringBefore('?')
        .substringBefore('#')
        .let { candidate ->
            runCatching { Uri.decode(candidate) }.getOrDefault(candidate)
        }
    var baseName = decoded.substringAfterLast('/').substringAfterLast('\\').trim()
    if (baseName.isEmpty()) return fallback

    var strippedSuffix = true
    while (strippedSuffix) {
        strippedSuffix = false
        for (suffix in INCOMPLETE_DOWNLOAD_SUFFIXES) {
            if (baseName.length > suffix.length && baseName.endsWith(suffix, ignoreCase = true)) {
                baseName = baseName.dropLast(suffix.length)
                strippedSuffix = true
                break
            }
        }
    }

    baseName = PENDING_FILENAME_PREFIX_REGEX.replace(baseName, "")
    if (baseName.startsWith(".pending-", ignoreCase = true)) {
        baseName = baseName.substring(".pending-".length)
    }

    val dotIdx = baseName.lastIndexOf('.')
    if (dotIdx <= 0 || dotIdx >= baseName.length - 1) return fallback
    return baseName.substring(dotIdx + 1).lowercase(Locale.US)
}
