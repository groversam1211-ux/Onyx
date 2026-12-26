package com.example.ui.settings

import android.content.Context
import com.example.R
import com.example.model.GestureCustomizationConfig
import com.example.model.NocturneGlobalSettings
import com.example.model.SettingsCategory
import com.example.model.SubtitleCustomization
import com.example.ui.NocturneViewModel
import java.util.Locale

internal data class SettingsToggleBinding(
    val checked: Boolean,
    val onToggle: (Boolean) -> Unit
)

internal val SETTINGS_SEARCH_SUGGESTIONS = listOf(
    "Zoom",
    "PiP",
    "Language",
    "Backup",
    "Gestures",
    "Brightness",
    "Subtitles",
    "Theme",
    "Volume",
    "Remember State",
    "Vault"
)

internal val SETTINGS_SEARCH_SUGGESTION_RES = listOf(
    R.string.search_sug_zoom,
    R.string.search_sug_pip,
    R.string.search_sug_language,
    R.string.search_sug_backup,
    R.string.search_sug_gestures,
    R.string.search_sug_brightness,
    R.string.search_sug_subtitles,
    R.string.search_sug_theme,
    R.string.search_sug_volume,
    R.string.search_sug_remember_state,
    R.string.search_sug_vault
)

internal val SETTINGS_SEARCH_REGISTRY: List<SettingsSearchItem> = listOf(
    // ── UI & THEMES ──────────────────────────────────────────────────────────
    SettingsSearchItem(
        id = "ui_theme_mode",
        title = "App Theme Mode (AMOLED / Dark / Light)",
        subtitle = "Switch between true OLED AMOLED black, soft Dark, or clean Light mode",
        breadcrumb = "Settings › UI & Themes",
        category = SettingsCategory.UI_THEMES,
        keywords = listOf("amoled", "oled", "dark", "light", "mode", "appearance", "theme", "night"),
        titleRes = R.string.search_item_ui_theme_mode_title,
        subtitleRes = R.string.search_item_ui_theme_mode_subtitle,
        breadcrumbRes = R.string.search_bc_ui_themes
    ),
    SettingsSearchItem(
        id = "ui_app_theme",
        title = "App Theme (9 Styles)",
        subtitle = "Pure Onyx, Dynamic Cinema, Glass, Wireframe, Material Expressive & more",
        breadcrumb = "Settings › UI & Themes",
        category = SettingsCategory.UI_THEMES,
        keywords = listOf("theme", "style", "pure onyx", "cinema", "wireframe", "midnight", "obsidian", "material expressive", "m3e"),
        titleRes = R.string.search_item_ui_app_theme_title,
        subtitleRes = R.string.search_item_ui_app_theme_subtitle,
        breadcrumbRes = R.string.search_bc_ui_themes
    ),
    SettingsSearchItem(
        id = "ui_navigation_bar",
        title = "Navigation Bar",
        subtitle = "Customize, reorder, add, or remove floating bottom navigation bar tabs",
        breadcrumb = "Settings › UI & Themes › Navigation Bar",
        category = SettingsCategory.NAVIGATION_BAR,
        keywords = listOf("nav", "navigation", "bottom bar", "tabs", "dock", "reorder", "home", "history", "vault"),
        titleRes = R.string.search_item_ui_navigation_bar_title,
        subtitleRes = R.string.search_item_ui_navigation_bar_subtitle,
        breadcrumbRes = R.string.search_bc_nav_bar
    ),
    SettingsSearchItem(
        id = "nav_bar_show_labels",
        title = "Show Labels (Navigation Bar)",
        subtitle = "Display tab names below floating bottom dock icons",
        breadcrumb = "Settings › UI & Themes › Navigation Bar",
        category = SettingsCategory.NAVIGATION_BAR,
        keywords = listOf("nav", "navigation", "dock", "labels", "names", "icons"),
        isToggle = true,
        titleRes = R.string.search_item_nav_bar_show_labels_title,
        subtitleRes = R.string.search_item_nav_bar_show_labels_subtitle,
        breadcrumbRes = R.string.search_bc_nav_bar
    ),
    SettingsSearchItem(
        id = "nav_bar_pin_first_shortcut",
        title = "Show in Home Top Bar",
        subtitle = "Pin the first navigation shortcut to the Home top bar when dock is hidden",
        breadcrumb = "Settings › UI & Themes › Navigation Bar",
        category = SettingsCategory.NAVIGATION_BAR,
        keywords = listOf("shortcut", "top bar", "home", "pin", "hidden dock", "nav"),
        isToggle = true,
        titleRes = R.string.search_item_nav_bar_pin_first_shortcut_title,
        subtitleRes = R.string.search_item_nav_bar_pin_first_shortcut_subtitle,
        breadcrumbRes = R.string.search_bc_nav_bar
    ),
    SettingsSearchItem(
        id = "ui_visual_styling",
        title = "Visual Styling",
        subtitle = "Accent palette, glass surface blur, player controls & timeline slider themes",
        breadcrumb = "Settings › UI & Themes › Visual Styling",
        category = SettingsCategory.VISUAL_STYLING,
        keywords = listOf("visual", "styling", "accent", "color", "glass", "blur", "slider", "controls"),
        titleRes = R.string.search_item_ui_visual_styling_title,
        subtitleRes = R.string.search_item_ui_visual_styling_subtitle,
        breadcrumbRes = R.string.search_bc_visual_styling
    ),
    SettingsSearchItem(
        id = "ui_app_font",
        title = "App Font",
        subtitle = "Choose from 7 built-in fonts or import a custom .ttf / .otf typeface",
        breadcrumb = "Settings › UI & Themes › App Font",
        category = SettingsCategory.APP_FONT,
        keywords = listOf("font", "typography", "typeface", "onyx dune", "inter", "sora", "mono", "ttf", "otf", "custom font", "licenses"),
        titleRes = R.string.search_item_ui_app_font_title,
        subtitleRes = R.string.search_item_ui_app_font_subtitle,
        breadcrumbRes = R.string.search_bc_app_font
    ),
    SettingsSearchItem(
        id = "ui_performance_effects",
        title = "Performance & Effects",
        subtitle = "Full, Balanced, or Lite presets for backdrop blur, dock animations & folder depth effects",
        breadcrumb = "Settings › UI & Themes › Performance & Effects",
        category = SettingsCategory.PERFORMANCE_EFFECTS,
        keywords = listOf("performance", "effects", "lite", "balanced", "full", "blur", "glass", "glow", "animations", "dock", "folder", "speed", "battery"),
        titleRes = R.string.search_item_ui_performance_effects_title,
        subtitleRes = R.string.search_item_ui_performance_effects_subtitle,
        breadcrumbRes = R.string.search_bc_perf_effects
    ),
    SettingsSearchItem(
        id = "perf_backdrop_blur",
        title = "Live Backdrop Blur & Glass Glow",
        subtitle = "Real-time background blur and glass rim glow on dock, pills, cards & modals",
        breadcrumb = "Settings › UI & Themes › Performance & Effects",
        category = SettingsCategory.PERFORMANCE_EFFECTS,
        keywords = listOf("blur", "backdrop", "glass", "glow", "performance", "lite"),
        isToggle = true,
        titleRes = R.string.search_item_perf_backdrop_blur_title,
        subtitleRes = R.string.search_item_perf_backdrop_blur_subtitle,
        breadcrumbRes = R.string.search_bc_perf_effects
    ),
    SettingsSearchItem(
        id = "perf_nav_bar_animations",
        title = "Navigation Bar Animations",
        subtitle = "Sliding liquid pill stretch and animated tab icons on the bottom dock",
        breadcrumb = "Settings › UI & Themes › Performance & Effects",
        category = SettingsCategory.PERFORMANCE_EFFECTS,
        keywords = listOf("animation", "dock", "nav bar", "pill", "icons", "performance"),
        isToggle = true,
        titleRes = R.string.search_item_perf_nav_bar_animations_title,
        subtitleRes = R.string.search_item_perf_nav_bar_animations_subtitle,
        breadcrumbRes = R.string.search_bc_perf_effects
    ),
    SettingsSearchItem(
        id = "perf_folder_effects",
        title = "Folder Depth & Effects",
        subtitle = "Ambient thumbnail color bleed, glass sheen & press motion on Home folders",
        breadcrumb = "Settings › UI & Themes › Performance & Effects",
        category = SettingsCategory.PERFORMANCE_EFFECTS,
        keywords = listOf("folder", "depth", "bleed", "sheen", "folio", "glass pockets", "effects"),
        isToggle = true,
        titleRes = R.string.search_item_perf_folder_effects_title,
        subtitleRes = R.string.search_item_perf_folder_effects_subtitle,
        breadcrumbRes = R.string.search_bc_perf_effects
    ),
    SettingsSearchItem(
        id = "visual_accent_palette",
        title = "Curated Accent Palette",
        subtitle = "Choose primary highlight and active indicator accent color",
        breadcrumb = "Settings › UI & Themes › Visual Styling",
        category = SettingsCategory.VISUAL_STYLING,
        keywords = listOf("accent", "color", "palette", "tint", "monochrome", "cyan", "amber", "emerald"),
        titleRes = R.string.search_item_visual_accent_palette_title,
        subtitleRes = R.string.search_item_visual_accent_palette_subtitle,
        breadcrumbRes = R.string.search_bc_visual_styling
    ),
    SettingsSearchItem(
        id = "visual_glass_style",
        title = "Glass Surface Style",
        subtitle = "Translucent frosted glass, liquid glass, matte obsidian & backdrop blur styles",
        breadcrumb = "Settings › UI & Themes › Visual Styling",
        category = SettingsCategory.VISUAL_STYLING,
        keywords = listOf("glass", "frosted", "liquid", "blur", "haze", "translucent", "surface", "hud"),
        titleRes = R.string.search_item_visual_glass_style_title,
        subtitleRes = R.string.search_item_visual_glass_style_subtitle,
        breadcrumbRes = R.string.search_bc_visual_styling
    ),
    SettingsSearchItem(
        id = "visual_border_glow",
        title = "Glass Border Glow Intensity",
        subtitle = "Adjust glass card border rim highlight and edge sheen strength",
        breadcrumb = "Settings › UI & Themes › Visual Styling",
        category = SettingsCategory.VISUAL_STYLING,
        keywords = listOf("glow", "border", "sheen", "edge", "intensity", "glass"),
        titleRes = R.string.search_item_visual_border_glow_title,
        subtitleRes = R.string.search_item_visual_border_glow_subtitle,
        breadcrumbRes = R.string.search_bc_visual_styling
    ),
    SettingsSearchItem(
        id = "visual_player_controls",
        title = "Player Controls Theme",
        subtitle = "Customize playback overlay button and icon styling",
        breadcrumb = "Settings › UI & Themes › Visual Styling",
        category = SettingsCategory.VISUAL_STYLING,
        keywords = listOf("player", "controls", "overlay", "buttons", "hud", "theme"),
        titleRes = R.string.search_item_visual_player_controls_title,
        subtitleRes = R.string.search_item_visual_player_controls_subtitle,
        breadcrumbRes = R.string.search_bc_visual_styling
    ),
    SettingsSearchItem(
        id = "visual_timeline_slider",
        title = "Player Timeline Slider",
        subtitle = "Choose seekbar track style, thickness, and thumb appearance",
        breadcrumb = "Settings › UI & Themes › Visual Styling",
        category = SettingsCategory.VISUAL_STYLING,
        keywords = listOf("timeline", "slider", "seekbar", "progress", "scrubber", "thumb", "bar"),
        titleRes = R.string.search_item_visual_timeline_slider_title,
        subtitleRes = R.string.search_item_visual_timeline_slider_subtitle,
        breadcrumbRes = R.string.search_bc_visual_styling
    ),
    SettingsSearchItem(
        id = "ui_thumbnail_corner",
        title = "Thumbnail Corner Radius",
        subtitle = "Adjust sharpness or roundness of video and folder thumbnail cards",
        breadcrumb = "Settings › UI & Themes",
        category = SettingsCategory.UI_THEMES,
        keywords = listOf("thumbnail", "corner", "radius", "rounded", "sharp", "cards"),
        titleRes = R.string.search_item_ui_thumbnail_corner_title,
        subtitleRes = R.string.search_item_ui_thumbnail_corner_subtitle,
        breadcrumbRes = R.string.search_bc_ui_themes
    ),
    SettingsSearchItem(
        id = "ui_list_density",
        title = "List Row Density",
        subtitle = "Switch between compact, balanced, and spacious library list rows",
        breadcrumb = "Settings › UI & Themes",
        category = SettingsCategory.UI_THEMES,
        keywords = listOf("density", "compact", "comfortable", "list", "rows", "spacing"),
        titleRes = R.string.search_item_ui_list_density_title,
        subtitleRes = R.string.search_item_ui_list_density_subtitle,
        breadcrumbRes = R.string.search_bc_ui_themes
    ),

    // ── LIST & SCANNER ───────────────────────────────────────────────────────
    SettingsSearchItem(
        id = "list_last_media",
        title = "Last media in each folder",
        subtitle = "Distinguish last played media in each folder with a highlight badge",
        breadcrumb = "Settings › List & Scanner",
        category = SettingsCategory.LIST,
        keywords = listOf("last", "played", "folder", "badge", "highlight", "recent"),
        isToggle = true,
        titleRes = R.string.search_item_list_last_media_title,
        subtitleRes = R.string.search_item_list_last_media_subtitle,
        breadcrumbRes = R.string.search_bc_list_scanner
    ),
    SettingsSearchItem(
        id = "list_scroll_last",
        title = "Scroll down to last media",
        subtitle = "Automatically scroll to the last played video when opening a list",
        breadcrumb = "Settings › List & Scanner",
        category = SettingsCategory.LIST,
        keywords = listOf("scroll", "last", "played", "auto scroll", "folder", "position"),
        isToggle = true,
        titleRes = R.string.search_item_list_scroll_last_title,
        subtitleRes = R.string.search_item_list_scroll_last_subtitle,
        breadcrumbRes = R.string.search_bc_list_scanner
    ),
    SettingsSearchItem(
        id = "list_select_thumbnail",
        title = "Select thumbnail",
        subtitle = "Tap video thumbnail to select item for Multi-Select Batch Mode",
        breadcrumb = "Settings › List & Scanner",
        category = SettingsCategory.LIST,
        keywords = listOf("select", "thumbnail", "multi select", "batch", "check"),
        isToggle = true,
        titleRes = R.string.search_item_list_select_thumbnail_title,
        subtitleRes = R.string.search_item_list_select_thumbnail_subtitle,
        breadcrumbRes = R.string.search_bc_list_scanner
    ),
    SettingsSearchItem(
        id = "list_floating_resume",
        title = "Floating Resume Button",
        subtitle = "Show a floating button to resume your last played video",
        breadcrumb = "Settings › List & Scanner",
        category = SettingsCategory.LIST,
        keywords = listOf("floating", "resume", "mini bar", "fab", "play button", "continue", "last played"),
        isToggle = true,
        titleRes = R.string.search_item_list_floating_resume_title,
        subtitleRes = R.string.search_item_list_floating_resume_subtitle,
        breadcrumbRes = R.string.search_bc_list_scanner
    ),
    SettingsSearchItem(
        id = "list_smart_context_resume",
        title = "Smart Folder & Playlist Resume",
        subtitle = "Resume the last video inside open folders and playlists instead of globally",
        breadcrumb = "Settings › List & Scanner",
        category = SettingsCategory.LIST,
        keywords = listOf("resume", "folder", "playlist", "last", "continue", "fab", "smart"),
        isToggle = true,
        titleRes = R.string.search_item_list_smart_context_resume_title,
        subtitleRes = R.string.search_item_list_smart_context_resume_subtitle,
        breadcrumbRes = R.string.search_bc_list_scanner
    ),
    SettingsSearchItem(
        id = "list_subtitle_tag",
        title = "Subtitle Tag",
        subtitle = "Show SRT, ASS, or SUB badge on video thumbnails",
        breadcrumb = "Settings › List & Scanner",
        category = SettingsCategory.LIST,
        keywords = listOf("subtitle", "tag", "badge", "srt", "ass", "vtt", "pgs", "sub", "thumbnail"),
        isToggle = true,
        titleRes = R.string.search_item_list_subtitle_tag_title,
        subtitleRes = R.string.search_item_list_subtitle_tag_subtitle,
        breadcrumbRes = R.string.search_bc_list_scanner
    ),
    SettingsSearchItem(
        id = "list_new_period",
        title = "Period Tagged as 'NEW'",
        subtitle = "Choose how long newly added videos display the NEW badge",
        breadcrumb = "Settings › List & Scanner",
        category = SettingsCategory.LIST,
        keywords = listOf("new", "tag", "badge", "days", "recent", "period"),
        titleRes = R.string.search_item_list_new_period_title,
        subtitleRes = R.string.search_item_list_new_period_subtitle,
        breadcrumbRes = R.string.search_bc_list_scanner
    ),
    SettingsSearchItem(
        id = "list_scan_folders",
        title = "Folders",
        subtitle = "Hide or whitelist specific device video folders from library scans",
        breadcrumb = "Settings › List & Scanner",
        category = SettingsCategory.LIST,
        keywords = listOf("scan", "folders", "hide", "whitelist", "exclude", "directory", "scanner"),
        dialog = SettingsSearchDialog.FOLDER_WHITELIST,
        titleRes = R.string.search_item_list_scan_folders_title,
        subtitleRes = R.string.search_item_list_scan_folders_subtitle,
        breadcrumbRes = R.string.search_bc_list_scanner
    ),
    SettingsSearchItem(
        id = "list_scan_extensions",
        title = "File Extensions",
        subtitle = "Select which video file extensions (.mkv, .mp4, .avi, etc.) are scanned",
        breadcrumb = "Settings › List & Scanner",
        category = SettingsCategory.LIST,
        keywords = listOf("scan", "extensions", "mkv", "mp4", "avi", "mov", "webm", "format", "files"),
        dialog = SettingsSearchDialog.FILE_EXTENSIONS,
        titleRes = R.string.search_item_list_scan_extensions_title,
        subtitleRes = R.string.search_item_list_scan_extensions_subtitle,
        breadcrumbRes = R.string.search_bc_list_scanner
    ),
    SettingsSearchItem(
        id = "list_show_hidden_folders",
        title = "Show hidden folders",
        subtitle = "Include folders starting with a dot (.) in library scans",
        breadcrumb = "Settings › List & Scanner",
        category = SettingsCategory.LIST,
        keywords = listOf("hidden", "dot", "folders", "invisible", "scan", "visibility", "nomedia", "secret"),
        isToggle = true,
        titleRes = R.string.search_item_list_show_hidden_folders_title,
        subtitleRes = R.string.search_item_list_show_hidden_folders_subtitle,
        breadcrumbRes = R.string.search_bc_list_scanner
    ),

    // ── PLAYER & GESTURES ────────────────────────────────────────────────────
    SettingsSearchItem(
        id = "player_orientation",
        title = "Default Screen Orientation",
        subtitle = "Auto-rotate, Match Video aspect, Landscape, or Portrait default",
        breadcrumb = "Settings › Player & Gestures",
        category = SettingsCategory.PLAYER,
        keywords = listOf("orientation", "rotation", "rotate", "landscape", "portrait", "sensor", "screen"),
        titleRes = R.string.search_item_player_orientation_title,
        subtitleRes = R.string.search_item_player_orientation_subtitle,
        breadcrumbRes = R.string.search_bc_player
    ),
    SettingsSearchItem(
        id = "player_cutout",
        title = "Full Screen / Cutout Mode",
        subtitle = "Control notch and punch-hole camera cutout rendering in full screen",
        breadcrumb = "Settings › Player & Gestures",
        category = SettingsCategory.PLAYER,
        keywords = listOf("cutout", "notch", "punch hole", "full screen", "edge", "bezel"),
        titleRes = R.string.search_item_player_cutout_title,
        subtitleRes = R.string.search_item_player_cutout_subtitle,
        breadcrumbRes = R.string.search_bc_player
    ),
    SettingsSearchItem(
        id = "player_hide_status_bar",
        title = "Hide Status Bar",
        subtitle = "Keep time and battery hidden when controls open",
        breadcrumb = "Settings › Player & Gestures",
        category = SettingsCategory.PLAYER,
        keywords = listOf("status bar", "hide", "clock", "time", "battery", "controls", "fullscreen", "immersive"),
        isToggle = true,
        titleRes = R.string.search_item_player_hide_status_bar_title,
        subtitleRes = R.string.search_item_player_hide_status_bar_subtitle,
        breadcrumbRes = R.string.search_bc_player
    ),
    SettingsSearchItem(
        id = "player_lock_button",
        title = "Show Screen Lock Button",
        subtitle = "Display padlock icon on bottom-left of player HUD to lock touches",
        breadcrumb = "Settings › Player & Gestures",
        category = SettingsCategory.PLAYER,
        keywords = listOf("lock", "screen lock", "padlock", "kids", "touch lock", "hud"),
        isToggle = true,
        titleRes = R.string.search_item_player_lock_button_title,
        subtitleRes = R.string.search_item_player_lock_button_subtitle,
        breadcrumbRes = R.string.search_bc_player
    ),
    SettingsSearchItem(
        id = "player_edge_aligned_landscape_hud",
        title = "Edge-to-Edge Landscape HUD",
        subtitle = "Push landscape controls closer to screen sides while clearing camera cutouts",
        breadcrumb = "Settings › Player & Gestures",
        category = SettingsCategory.PLAYER,
        keywords = listOf("edge", "edge to edge", "wide", "landscape", "hud", "cutout", "punch hole", "padding", "margins"),
        isToggle = true,
        titleRes = R.string.search_item_player_edge_aligned_landscape_hud_title,
        subtitleRes = R.string.search_item_player_edge_aligned_landscape_hud_subtitle,
        breadcrumbRes = R.string.search_bc_player
    ),
    SettingsSearchItem(
        id = "player_double_tap_back",
        title = "Double-tap the back button",
        subtitle = "Require double-tapping Back to close the video player screen",
        breadcrumb = "Settings › Player & Gestures",
        category = SettingsCategory.PLAYER,
        keywords = listOf("double tap", "back", "exit", "close", "accidental", "confirm"),
        isToggle = true,
        titleRes = R.string.search_item_player_double_tap_back_title,
        subtitleRes = R.string.search_item_player_double_tap_back_subtitle,
        breadcrumbRes = R.string.search_bc_player
    ),
    SettingsSearchItem(
        id = "player_show_chapters",
        title = "Show Chapters on Player",
        subtitle = "Display chapter tick marks on timeline slider and chapter switcher pill",
        breadcrumb = "Settings › Player & Gestures",
        category = SettingsCategory.PLAYER,
        keywords = listOf("chapter", "chapters", "markers", "mkv", "timeline", "ticks"),
        isToggle = true,
        titleRes = R.string.search_item_player_show_chapters_title,
        subtitleRes = R.string.search_item_player_show_chapters_subtitle,
        breadcrumbRes = R.string.search_bc_player
    ),
    SettingsSearchItem(
        id = "player_gesture_bar_size",
        title = "Volume & Brightness Bar Size",
        subtitle = "Resize expanded vertical volume and brightness bars (Default, Medium, Large)",
        breadcrumb = "Settings › Player & Gestures",
        category = SettingsCategory.PLAYER,
        keywords = listOf("volume", "brightness", "bar", "size", "slider", "meter", "default", "medium", "large", "expanded"),
        titleRes = R.string.search_item_player_gesture_bar_size_title,
        subtitleRes = R.string.search_item_player_gesture_bar_size_subtitle,
        breadcrumbRes = R.string.search_bc_player
    ),
    SettingsSearchItem(
        id = "player_gesture_sensitivity",
        title = "Gesture Sensitivity",
        subtitle = "Tune horizontal seek, volume, brightness, edge dead zone & dismissal sliders",
        breadcrumb = "Settings › Player & Gestures › Gesture Sensitivity",
        category = SettingsCategory.GESTURE_SENSITIVITY,
        keywords = listOf("gesture", "sensitivity", "swipe", "seek", "volume", "brightness", "edge", "dead zone"),
        titleRes = R.string.search_item_player_gesture_sensitivity_title,
        subtitleRes = R.string.search_item_player_gesture_sensitivity_subtitle,
        breadcrumbRes = R.string.search_bc_gesture_sens
    ),
    SettingsSearchItem(
        id = "gesture_horizontal_seek_sensitivity",
        title = "Horizontal Swipe Seek Sensitivity",
        subtitle = "Full-swipe timeline travel multiplier across the screen width",
        breadcrumb = "Settings › Player & Gestures › Gesture Sensitivity",
        category = SettingsCategory.GESTURE_SENSITIVITY,
        keywords = listOf("horizontal", "seek", "swipe", "sensitivity", "scrub"),
        titleRes = R.string.search_item_gesture_horizontal_seek_sensitivity_title,
        subtitleRes = R.string.search_item_gesture_horizontal_seek_sensitivity_subtitle,
        breadcrumbRes = R.string.search_bc_gesture_sens
    ),
    SettingsSearchItem(
        id = "gesture_brightness_sensitivity",
        title = "Brightness Swipe Sensitivity",
        subtitle = "Adjust left-side vertical swipe responsiveness for screen brightness",
        breadcrumb = "Settings › Player & Gestures › Gesture Sensitivity",
        category = SettingsCategory.GESTURE_SENSITIVITY,
        keywords = listOf("brightness", "swipe", "sensitivity", "gesture", "left"),
        titleRes = R.string.search_item_gesture_brightness_sensitivity_title,
        subtitleRes = R.string.search_item_gesture_brightness_sensitivity_subtitle,
        breadcrumbRes = R.string.search_bc_gesture_sens
    ),
    SettingsSearchItem(
        id = "gesture_volume_sensitivity",
        title = "Volume Swipe Sensitivity",
        subtitle = "Adjust right-side vertical swipe responsiveness for player volume",
        breadcrumb = "Settings › Player & Gestures › Gesture Sensitivity",
        category = SettingsCategory.GESTURE_SENSITIVITY,
        keywords = listOf("volume", "swipe", "sensitivity", "gesture", "right"),
        titleRes = R.string.search_item_gesture_volume_sensitivity_title,
        subtitleRes = R.string.search_item_gesture_volume_sensitivity_subtitle,
        breadcrumbRes = R.string.search_bc_gesture_sens
    ),
    SettingsSearchItem(
        id = "gesture_pinch_zoom_sensitivity",
        title = "Pinch-to-Zoom Sensitivity",
        subtitle = "Adjust two-finger pinch responsiveness multiplier (0.5x to 2.0x)",
        breadcrumb = "Settings › Player & Gestures › Gesture Sensitivity",
        category = SettingsCategory.GESTURE_SENSITIVITY,
        keywords = listOf("pinch", "zoom", "sensitivity", "two finger", "scale"),
        titleRes = R.string.search_item_gesture_pinch_zoom_sensitivity_title,
        subtitleRes = R.string.search_item_gesture_pinch_zoom_sensitivity_subtitle,
        breadcrumbRes = R.string.search_bc_gesture_sens
    ),
    SettingsSearchItem(
        id = "gesture_double_tap_skip",
        title = "Double-Tap Skip Interval & Long-Press Speed",
        subtitle = "Configure double-tap seek seconds and hold-to-speed multiplier",
        breadcrumb = "Settings › Player & Gestures › Controls & Gestures Hub",
        category = SettingsCategory.PLAYER,
        keywords = listOf("double tap", "skip", "seek", "seconds", "long press", "hold", "speed", "2x"),
        dialog = SettingsSearchDialog.CONTROLS_GESTURES_HUB,
        titleRes = R.string.search_item_gesture_double_tap_skip_title,
        subtitleRes = R.string.search_item_gesture_double_tap_skip_subtitle,
        breadcrumbRes = R.string.search_bc_gestures_hub
    ),

    // ── CONTROLS & GESTURES HUB ──────────────────────────────────────────────
    SettingsSearchItem(
        id = "player_gestures_hub",
        title = "Controls & Gestures Hub",
        subtitle = "Swipe zones, indicator layout, double-tap, long-press & zoom actions",
        breadcrumb = "Settings › Player & Gestures",
        category = SettingsCategory.PLAYER,
        keywords = listOf(
            "controls", "gestures", "hub", "swipe", "zones", "indicator", "layout",
            "double tap", "long press", "brightness", "volume", "seek"
        ),
        dialog = SettingsSearchDialog.CONTROLS_GESTURES_HUB,
        titleRes = R.string.search_item_player_gestures_hub_title,
        subtitleRes = R.string.search_item_player_gestures_hub_subtitle,
        breadcrumbRes = R.string.search_bc_player
    ),
    SettingsSearchItem(
        id = "gesture_double_tap_left_right",
        title = "Double-Tap Left/Right Seek",
        subtitle = "Double-tap left or right edge of video to skip backward or forward",
        breadcrumb = "Settings › Player & Gestures › Controls & Gestures Hub",
        category = SettingsCategory.PLAYER,
        keywords = listOf("double tap", "left", "right", "seek", "skip", "forward", "rewind"),
        dialog = SettingsSearchDialog.CONTROLS_GESTURES_HUB,
        isToggle = true,
        titleRes = R.string.search_item_gesture_double_tap_left_right_title,
        subtitleRes = R.string.search_item_gesture_double_tap_left_right_subtitle,
        breadcrumbRes = R.string.search_bc_gestures_hub
    ),
    SettingsSearchItem(
        id = "gesture_single_tap_action",
        title = "Single-Tap Screen Action",
        subtitle = "Choose what tapping the video screen once does while playing",
        breadcrumb = "Settings › Player & Gestures › Controls & Gestures Hub",
        category = SettingsCategory.PLAYER,
        keywords = listOf("single tap", "tap", "hud", "controls", "action"),
        dialog = SettingsSearchDialog.CONTROLS_GESTURES_HUB,
        titleRes = R.string.search_item_gesture_single_tap_action_title,
        subtitleRes = R.string.search_item_gesture_single_tap_action_subtitle,
        breadcrumbRes = R.string.search_bc_gestures_hub
    ),
    SettingsSearchItem(
        id = "gesture_center_double_tap",
        title = "Double-Tap Center Action",
        subtitle = "Choose play/pause, aspect toggle, lock screen, or none",
        breadcrumb = "Settings › Player & Gestures › Controls & Gestures Hub",
        category = SettingsCategory.PLAYER,
        keywords = listOf("double tap", "center", "play", "pause", "lock", "action"),
        dialog = SettingsSearchDialog.CONTROLS_GESTURES_HUB,
        titleRes = R.string.search_item_gesture_center_double_tap_title,
        subtitleRes = R.string.search_item_gesture_center_double_tap_subtitle,
        breadcrumbRes = R.string.search_bc_gestures_hub
    ),
    SettingsSearchItem(
        id = "gesture_long_press_action",
        title = "Long-Press Action & Speed Multiplier",
        subtitle = "Customize hold-to-speed (1.5x–4.0x) or screen lock on press and hold",
        breadcrumb = "Settings › Player & Gestures › Controls & Gestures Hub",
        category = SettingsCategory.PLAYER,
        keywords = listOf("long press", "hold", "speed", "2x", "multiplier", "boost"),
        dialog = SettingsSearchDialog.CONTROLS_GESTURES_HUB,
        titleRes = R.string.search_item_gesture_long_press_action_title,
        subtitleRes = R.string.search_item_gesture_long_press_action_subtitle,
        breadcrumbRes = R.string.search_bc_gestures_hub
    ),
    SettingsSearchItem(
        id = "gesture_indicator_layout",
        title = "Indicator Side Layout",
        subtitle = "Swap left/right placement of brightness and volume swipe indicators",
        breadcrumb = "Settings › Player & Gestures › Controls & Gestures Hub",
        category = SettingsCategory.PLAYER,
        keywords = listOf("indicator", "layout", "swap", "left", "right", "volume", "brightness"),
        dialog = SettingsSearchDialog.CONTROLS_GESTURES_HUB,
        titleRes = R.string.search_item_gesture_indicator_layout_title,
        subtitleRes = R.string.search_item_gesture_indicator_layout_subtitle,
        breadcrumbRes = R.string.search_bc_gestures_hub
    ),
    SettingsSearchItem(
        id = "gesture_horizontal_swipe_range",
        title = "Horizontal Swipe Range",
        subtitle = "Full-screen swipe seconds (45s, 90s, 180s) scaled by sensitivity slider",
        breadcrumb = "Settings › Player & Gestures › Controls & Gestures Hub",
        category = SettingsCategory.PLAYER,
        keywords = listOf("horizontal", "swipe", "range", "seconds", "scrub", "seek"),
        dialog = SettingsSearchDialog.CONTROLS_GESTURES_HUB,
        titleRes = R.string.search_item_gesture_horizontal_swipe_range_title,
        subtitleRes = R.string.search_item_gesture_horizontal_swipe_range_subtitle,
        breadcrumbRes = R.string.search_bc_gestures_hub
    ),
    SettingsSearchItem(
        id = "gesture_volume_swipe_toggle",
        title = "Volume Swipe Gesture",
        subtitle = "Swipe vertically to adjust player volume and boost",
        breadcrumb = "Settings › Player & Gestures › Controls & Gestures Hub",
        category = SettingsCategory.PLAYER,
        keywords = listOf("volume", "swipe", "gesture", "vertical"),
        dialog = SettingsSearchDialog.CONTROLS_GESTURES_HUB,
        isToggle = true,
        titleRes = R.string.search_item_gesture_volume_swipe_toggle_title,
        subtitleRes = R.string.search_item_gesture_volume_swipe_toggle_subtitle,
        breadcrumbRes = R.string.search_bc_gestures_hub
    ),
    SettingsSearchItem(
        id = "gesture_brightness_swipe_toggle",
        title = "Brightness Swipe Gesture",
        subtitle = "Swipe vertically to adjust screen brightness inside player",
        breadcrumb = "Settings › Player & Gestures › Controls & Gestures Hub",
        category = SettingsCategory.PLAYER,
        keywords = listOf("brightness", "swipe", "gesture", "vertical"),
        dialog = SettingsSearchDialog.CONTROLS_GESTURES_HUB,
        isToggle = true,
        titleRes = R.string.search_item_gesture_brightness_swipe_toggle_title,
        subtitleRes = R.string.search_item_gesture_brightness_swipe_toggle_subtitle,
        breadcrumbRes = R.string.search_bc_gestures_hub
    ),
    SettingsSearchItem(
        id = "gesture_horizontal_seek_toggle",
        title = "Horizontal Seek Scrubbing",
        subtitle = "Swipe horizontally across the video to scrub through the timeline",
        breadcrumb = "Settings › Player & Gestures › Controls & Gestures Hub",
        category = SettingsCategory.PLAYER,
        keywords = listOf("horizontal", "seek", "scrub", "swipe", "gesture", "timeline"),
        dialog = SettingsSearchDialog.CONTROLS_GESTURES_HUB,
        isToggle = true,
        titleRes = R.string.search_item_gesture_horizontal_seek_toggle_title,
        subtitleRes = R.string.search_item_gesture_horizontal_seek_toggle_subtitle,
        breadcrumbRes = R.string.search_bc_gestures_hub
    ),
    SettingsSearchItem(
        id = "gesture_pinch_to_zoom",
        title = "Pinch to Zoom",
        subtitle = "Use two fingers to zoom in or out on video playback",
        breadcrumb = "Settings › Player & Gestures › Controls & Gestures Hub",
        category = SettingsCategory.PLAYER,
        keywords = listOf("pinch", "zoom", "scale", "two finger", "gesture"),
        dialog = SettingsSearchDialog.CONTROLS_GESTURES_HUB,
        isToggle = true,
        titleRes = R.string.search_item_gesture_pinch_to_zoom_title,
        subtitleRes = R.string.search_item_gesture_pinch_to_zoom_subtitle,
        breadcrumbRes = R.string.search_bc_gestures_hub
    ),
    SettingsSearchItem(
        id = "gesture_zoom_and_pan",
        title = "Zoom & Pan",
        subtitle = "Pinch toward midpoint and pan around while zoomed in",
        breadcrumb = "Settings › Player & Gestures › Controls & Gestures Hub",
        category = SettingsCategory.PLAYER,
        keywords = listOf("zoom", "pan", "drag", "move", "pinch", "crop"),
        dialog = SettingsSearchDialog.CONTROLS_GESTURES_HUB,
        isToggle = true,
        titleRes = R.string.search_item_gesture_zoom_and_pan_title,
        subtitleRes = R.string.search_item_gesture_zoom_and_pan_subtitle,
        breadcrumbRes = R.string.search_bc_gestures_hub
    ),
    SettingsSearchItem(
        id = "gesture_hud_auto_hide",
        title = "HUD Auto-Hide Delay",
        subtitle = "Choose how long player controls stay visible before fading out",
        breadcrumb = "Settings › Player & Gestures › Controls & Gestures Hub",
        category = SettingsCategory.PLAYER,
        keywords = listOf("hud", "auto hide", "delay", "timeout", "controls", "fade"),
        dialog = SettingsSearchDialog.CONTROLS_GESTURES_HUB,
        titleRes = R.string.search_item_gesture_hud_auto_hide_title,
        subtitleRes = R.string.search_item_gesture_hud_auto_hide_subtitle,
        breadcrumbRes = R.string.search_bc_gestures_hub
    ),

    // ── LIST SWIPE GESTURES ──────────────────────────────────────────────────
    SettingsSearchItem(
        id = "player_list_swipe_gestures",
        title = "List Swipe Gestures",
        subtitle = "Snap-back swipe actions for Video Lists, History, Vault & Home Folders",
        breadcrumb = "Settings › Player & Gestures",
        category = SettingsCategory.PLAYER,
        keywords = listOf(
            "swipe", "gestures", "list", "vault", "delete", "share", "rename",
            "hide", "row", "history", "home", "folders", "snap", "info"
        ),
        dialog = SettingsSearchDialog.LIST_SWIPE_GESTURES,
        titleRes = R.string.search_item_player_list_swipe_gestures_title,
        subtitleRes = R.string.search_item_player_list_swipe_gestures_subtitle,
        breadcrumbRes = R.string.search_bc_player
    ),
    SettingsSearchItem(
        id = "list_swipe_enabled",
        title = "Enable List Swipe Gestures",
        subtitle = "Master switch for horizontal swipe actions across library lists",
        breadcrumb = "Settings › Player & Gestures › List Swipe Gestures",
        category = SettingsCategory.PLAYER,
        keywords = listOf("swipe", "list", "enable", "master", "gestures"),
        dialog = SettingsSearchDialog.LIST_SWIPE_GESTURES,
        isToggle = true,
        titleRes = R.string.search_item_list_swipe_enabled_title,
        subtitleRes = R.string.search_item_list_swipe_enabled_subtitle,
        breadcrumbRes = R.string.search_bc_list_swipe
    ),
    SettingsSearchItem(
        id = "list_swipe_home_folders",
        title = "Swipe Actions on Home Folders",
        subtitle = "Enable swipe-to-play and swipe-to-hide gestures on Home folder cards",
        breadcrumb = "Settings › Player & Gestures › List Swipe Gestures",
        category = SettingsCategory.PLAYER,
        keywords = listOf("swipe", "home", "folders", "hide", "play"),
        dialog = SettingsSearchDialog.LIST_SWIPE_GESTURES,
        isToggle = true,
        titleRes = R.string.search_item_list_swipe_home_folders_title,
        subtitleRes = R.string.search_item_list_swipe_home_folders_subtitle,
        breadcrumbRes = R.string.search_bc_list_swipe
    ),
    SettingsSearchItem(
        id = "list_swipe_history",
        title = "Swipe Actions on History",
        subtitle = "Enable horizontal swipe shortcuts inside Watch History list",
        breadcrumb = "Settings › Player & Gestures › List Swipe Gestures",
        category = SettingsCategory.PLAYER,
        keywords = listOf("swipe", "history", "watch", "list"),
        dialog = SettingsSearchDialog.LIST_SWIPE_GESTURES,
        isToggle = true,
        titleRes = R.string.search_item_list_swipe_history_title,
        subtitleRes = R.string.search_item_list_swipe_history_subtitle,
        breadcrumbRes = R.string.search_bc_list_swipe
    ),
    SettingsSearchItem(
        id = "list_swipe_vault",
        title = "Swipe Actions in Private Vault",
        subtitle = "Enable horizontal swipe shortcuts inside the PIN-protected Private Vault",
        breadcrumb = "Settings › Player & Gestures › List Swipe Gestures",
        category = SettingsCategory.PLAYER,
        keywords = listOf("swipe", "vault", "private", "list"),
        dialog = SettingsSearchDialog.LIST_SWIPE_GESTURES,
        isToggle = true,
        titleRes = R.string.search_item_list_swipe_vault_title,
        subtitleRes = R.string.search_item_list_swipe_vault_subtitle,
        breadcrumbRes = R.string.search_bc_list_swipe
    ),
    SettingsSearchItem(
        id = "player_hidden_folders",
        title = "Hidden Folders",
        subtitle = "Review and unhide folders hidden from the Home screen",
        breadcrumb = "Settings › Player & Gestures",
        category = SettingsCategory.PLAYER,
        keywords = listOf("hidden", "folders", "unhide", "restore", "swipe", "hide"),
        dialog = SettingsSearchDialog.LIST_SWIPE_GESTURES,
        titleRes = R.string.search_item_player_hidden_folders_title,
        subtitleRes = R.string.search_item_player_hidden_folders_subtitle,
        breadcrumbRes = R.string.search_bc_player
    ),
    SettingsSearchItem(
        id = "player_resume_mode",
        title = "Resume Mode",
        subtitle = "Always resume from last position, ask first, or start from beginning",
        breadcrumb = "Settings › Player & Gestures",
        category = SettingsCategory.PLAYER,
        keywords = listOf("resume", "continue", "position", "restart", "start over", "playback"),
        titleRes = R.string.search_item_player_resume_mode_title,
        subtitleRes = R.string.search_item_player_resume_mode_subtitle,
        breadcrumbRes = R.string.search_bc_player
    ),
    SettingsSearchItem(
        id = "player_aspect_ratios",
        title = "Aspect Ratios",
        subtitle = "Choose which aspect ratios (Fit, Fill, Zoom, 16:9, 21:9) cycle in the player",
        breadcrumb = "Settings › Player & Gestures",
        category = SettingsCategory.PLAYER,
        keywords = listOf("aspect", "ratio", "fit", "stretch", "fill", "crop", "zoom", "16:9", "21:9", "4:3"),
        dialog = SettingsSearchDialog.ASPECT_RATIOS,
        titleRes = R.string.search_item_player_aspect_ratios_title,
        subtitleRes = R.string.search_item_player_aspect_ratios_subtitle,
        breadcrumbRes = R.string.search_bc_player
    ),

    // ── REMEMBER STATE (ALL INDIVIDUAL TOGGLES) ──────────────────────────────
    SettingsSearchItem(
        id = "player_remember_state",
        title = "Remember State",
        subtitle = "Choose which player states (speed, zoom, loop, EQ, brightness, audio) persist",
        breadcrumb = "Settings › Player & Gestures",
        category = SettingsCategory.PLAYER,
        keywords = listOf("remember", "state", "persist", "save"),
        dialog = SettingsSearchDialog.REMEMBER_STATE,
        titleRes = R.string.search_item_player_remember_state_title,
        subtitleRes = R.string.search_item_player_remember_state_subtitle,
        breadcrumbRes = R.string.search_bc_player
    ),
    SettingsSearchItem(
        id = "remember_state_playback_speed_all_videos",
        title = "Playback Speed (All Videos)",
        subtitle = "Apply and remember one global playback speed across all videos",
        breadcrumb = "Settings › Player & Gestures › Remember State",
        category = SettingsCategory.PLAYER,
        keywords = listOf("remember", "playback speed", "speed", "all videos", "global", "rate"),
        dialog = SettingsSearchDialog.REMEMBER_STATE,
        isToggle = true,
        titleRes = R.string.search_item_remember_state_playback_speed_all_videos_title,
        subtitleRes = R.string.search_item_remember_state_playback_speed_all_videos_subtitle,
        breadcrumbRes = R.string.search_bc_remember_state
    ),
    SettingsSearchItem(
        id = "remember_state_playback_speed_per_folder",
        title = "Playback Speed (Per Folder)",
        subtitle = "Remember playback speed separately for each folder",
        breadcrumb = "Settings › Player & Gestures › Remember State",
        category = SettingsCategory.PLAYER,
        keywords = listOf("remember", "playback speed", "speed", "per folder", "folder speed", "rate"),
        dialog = SettingsSearchDialog.REMEMBER_STATE,
        isToggle = true,
        titleRes = R.string.search_item_remember_state_playback_speed_per_folder_title,
        subtitleRes = R.string.search_item_remember_state_playback_speed_per_folder_subtitle,
        breadcrumbRes = R.string.search_bc_remember_state
    ),
    SettingsSearchItem(
        id = "remember_state_playback_speed_per_video",
        title = "Playback Speed (Per Video)",
        subtitle = "Remember playback speed individually for each video",
        breadcrumb = "Settings › Player & Gestures › Remember State",
        category = SettingsCategory.PLAYER,
        keywords = listOf("remember", "playback speed", "speed", "per video", "rate"),
        dialog = SettingsSearchDialog.REMEMBER_STATE,
        isToggle = true,
        titleRes = R.string.search_item_remember_state_playback_speed_per_video_title,
        subtitleRes = R.string.search_item_remember_state_playback_speed_per_video_subtitle,
        breadcrumbRes = R.string.search_bc_remember_state
    ),
    SettingsSearchItem(
        id = "remember_state_manual_zoom_all_videos",
        title = "Manual Zoom (All Videos)",
        subtitle = "Remember your last pinch-to-zoom scale across all videos",
        breadcrumb = "Settings › Player & Gestures › Remember State",
        category = SettingsCategory.PLAYER,
        keywords = listOf("remember", "manual", "zoom", "scale", "all videos", "global", "pinch"),
        dialog = SettingsSearchDialog.REMEMBER_STATE,
        isToggle = true,
        titleRes = R.string.search_item_remember_state_manual_zoom_all_videos_title,
        subtitleRes = R.string.search_item_remember_state_manual_zoom_all_videos_subtitle,
        breadcrumbRes = R.string.search_bc_remember_state
    ),
    SettingsSearchItem(
        id = "remember_state_manual_zoom_per_video",
        title = "Manual Zoom (Per Video)",
        subtitle = "Remember pinch-to-zoom scale individually per non-Vault video",
        breadcrumb = "Settings › Player & Gestures › Remember State",
        category = SettingsCategory.PLAYER,
        keywords = listOf("remember", "manual", "zoom", "scale", "per video", "pinch"),
        dialog = SettingsSearchDialog.REMEMBER_STATE,
        isToggle = true,
        titleRes = R.string.search_item_remember_state_manual_zoom_per_video_title,
        subtitleRes = R.string.search_item_remember_state_manual_zoom_per_video_subtitle,
        breadcrumbRes = R.string.search_bc_remember_state
    ),
    SettingsSearchItem(
        id = "remember_state_aspect_ratio",
        title = "Remember Aspect Ratio",
        subtitle = "Remember last-used aspect ratio separately for landscape and portrait",
        breadcrumb = "Settings › Player & Gestures › Remember State",
        category = SettingsCategory.PLAYER,
        keywords = listOf("remember", "aspect", "ratio", "orientation"),
        dialog = SettingsSearchDialog.REMEMBER_STATE,
        isToggle = true,
        titleRes = R.string.search_item_remember_state_aspect_ratio_title,
        subtitleRes = R.string.search_item_remember_state_aspect_ratio_subtitle,
        breadcrumbRes = R.string.search_bc_remember_state
    ),
    SettingsSearchItem(
        id = "remember_state_screen_brightness",
        title = "Remember Screen Brightness",
        subtitle = "Persist custom player brightness level across app launches",
        breadcrumb = "Settings › Player & Gestures › Remember State",
        category = SettingsCategory.PLAYER,
        keywords = listOf("remember", "brightness", "screen", "dim", "luminance"),
        dialog = SettingsSearchDialog.REMEMBER_STATE,
        isToggle = true,
        titleRes = R.string.search_item_remember_state_screen_brightness_title,
        subtitleRes = R.string.search_item_remember_state_screen_brightness_subtitle,
        breadcrumbRes = R.string.search_bc_remember_state
    ),
    SettingsSearchItem(
        id = "remember_state_night_mode",
        title = "Remember Night Mode",
        subtitle = "Persist warm night-mode viewing state across playback sessions",
        breadcrumb = "Settings › Player & Gestures › Remember State",
        category = SettingsCategory.PLAYER,
        keywords = listOf("remember", "night mode", "warm", "filter"),
        dialog = SettingsSearchDialog.REMEMBER_STATE,
        isToggle = true,
        titleRes = R.string.search_item_remember_state_night_mode_title,
        subtitleRes = R.string.search_item_remember_state_night_mode_subtitle,
        breadcrumbRes = R.string.search_bc_remember_state
    ),
    SettingsSearchItem(
        id = "remember_state_audio_track",
        title = "Remember Audio Track",
        subtitle = "Remember manually selected audio track per video",
        breadcrumb = "Settings › Player & Gestures › Remember State",
        category = SettingsCategory.PLAYER,
        keywords = listOf("remember", "audio", "track", "language", "stream"),
        dialog = SettingsSearchDialog.REMEMBER_STATE,
        isToggle = true,
        titleRes = R.string.search_item_remember_state_audio_track_title,
        subtitleRes = R.string.search_item_remember_state_audio_track_subtitle,
        breadcrumbRes = R.string.search_bc_remember_state
    ),
    SettingsSearchItem(
        id = "remember_state_equalizer",
        title = "Remember Equalizer",
        subtitle = "Persist equalizer preset and custom band settings across restarts",
        breadcrumb = "Settings › Player & Gestures › Remember State",
        category = SettingsCategory.PLAYER,
        keywords = listOf("remember", "equalizer", "eq", "bass", "audio"),
        dialog = SettingsSearchDialog.REMEMBER_STATE,
        isToggle = true,
        titleRes = R.string.search_item_remember_state_equalizer_title,
        subtitleRes = R.string.search_item_remember_state_equalizer_subtitle,
        breadcrumbRes = R.string.search_bc_remember_state
    ),
    SettingsSearchItem(
        id = "remember_state_mute",
        title = "Remember Mute",
        subtitle = "Persist muted audio state across playback sessions",
        breadcrumb = "Settings › Player & Gestures › Remember State",
        category = SettingsCategory.PLAYER,
        keywords = listOf("remember", "mute", "silent", "audio"),
        dialog = SettingsSearchDialog.REMEMBER_STATE,
        isToggle = true,
        titleRes = R.string.search_item_remember_state_mute_title,
        subtitleRes = R.string.search_item_remember_state_mute_subtitle,
        breadcrumbRes = R.string.search_bc_remember_state
    ),
    SettingsSearchItem(
        id = "remember_state_loop_mode",
        title = "Remember Loop Mode",
        subtitle = "Persist repeat / loop playback mode across sessions",
        breadcrumb = "Settings › Player & Gestures › Remember State",
        category = SettingsCategory.PLAYER,
        keywords = listOf("remember", "loop", "repeat", "queue"),
        dialog = SettingsSearchDialog.REMEMBER_STATE,
        isToggle = true,
        titleRes = R.string.search_item_remember_state_loop_mode_title,
        subtitleRes = R.string.search_item_remember_state_loop_mode_subtitle,
        breadcrumbRes = R.string.search_bc_remember_state
    ),
    SettingsSearchItem(
        id = "remember_state_shuffle",
        title = "Remember Shuffle",
        subtitle = "Persist queue shuffle toggle across restarts",
        breadcrumb = "Settings › Player & Gestures › Remember State",
        category = SettingsCategory.PLAYER,
        keywords = listOf("remember", "shuffle", "random", "queue"),
        dialog = SettingsSearchDialog.REMEMBER_STATE,
        isToggle = true,
        titleRes = R.string.search_item_remember_state_shuffle_title,
        subtitleRes = R.string.search_item_remember_state_shuffle_subtitle,
        breadcrumbRes = R.string.search_bc_remember_state
    ),
    SettingsSearchItem(
        id = "remember_state_ab_repeat",
        title = "Remember A-B Repeat",
        subtitle = "Restore A-B loop points when reopening a video",
        breadcrumb = "Settings › Player & Gestures › Remember State",
        category = SettingsCategory.PLAYER,
        keywords = listOf("remember", "ab", "a-b", "repeat", "loop"),
        dialog = SettingsSearchDialog.REMEMBER_STATE,
        isToggle = true,
        titleRes = R.string.search_item_remember_state_ab_repeat_title,
        subtitleRes = R.string.search_item_remember_state_ab_repeat_subtitle,
        breadcrumbRes = R.string.search_bc_remember_state
    ),
    SettingsSearchItem(
        id = "remember_state_background_play",
        title = "Remember Background Play",
        subtitle = "Persist background audio playback preference",
        breadcrumb = "Settings › Player & Gestures › Remember State",
        category = SettingsCategory.PLAYER,
        keywords = listOf("remember", "background", "audio", "play"),
        dialog = SettingsSearchDialog.REMEMBER_STATE,
        isToggle = true,
        titleRes = R.string.search_item_remember_state_background_play_title,
        subtitleRes = R.string.search_item_remember_state_background_play_subtitle,
        breadcrumbRes = R.string.search_bc_remember_state
    ),
    SettingsSearchItem(
        id = "remember_state_pip_mode",
        title = "Remember PiP Mode",
        subtitle = "Persist picture-in-picture playback state",
        breadcrumb = "Settings › Player & Gestures › Remember State",
        category = SettingsCategory.PLAYER,
        keywords = listOf("remember", "pip", "picture in picture", "popup"),
        dialog = SettingsSearchDialog.REMEMBER_STATE,
        isToggle = true,
        titleRes = R.string.search_item_remember_state_pip_mode_title,
        subtitleRes = R.string.search_item_remember_state_pip_mode_subtitle,
        breadcrumbRes = R.string.search_bc_remember_state
    ),

    // ── BACKGROUND & PiP ─────────────────────────────────────────────────────
    SettingsSearchItem(
        id = "pip_auto_switch",
        title = "Auto-Switch Behavior (On App Exit)",
        subtitle = "Choose whether pressing Home enters PiP, Background Audio, or pauses",
        breadcrumb = "Settings › Background & PiP",
        category = SettingsCategory.BACKGROUND_PIP,
        keywords = listOf("pip", "background", "auto switch", "home", "exit", "minimize", "audio only"),
        titleRes = R.string.search_item_pip_auto_switch_title,
        subtitleRes = R.string.search_item_pip_auto_switch_subtitle,
        breadcrumbRes = R.string.search_bc_bg_pip
    ),
    SettingsSearchItem(
        id = "pip_engine",
        title = "Picture-in-Picture Engine",
        subtitle = "Switch between Android System PiP and Onyx Custom Resizable Popup",
        breadcrumb = "Settings › Background & PiP",
        category = SettingsCategory.BACKGROUND_PIP,
        keywords = listOf("pip", "engine", "system pip", "custom", "resizable", "popup", "floating", "overlay"),
        titleRes = R.string.search_item_pip_engine_title,
        subtitleRes = R.string.search_item_pip_engine_subtitle,
        breadcrumbRes = R.string.search_bc_bg_pip
    ),
    SettingsSearchItem(
        id = "pip_overlay_permission",
        title = "Display Over Other Apps Permission",
        subtitle = "Grant overlay permission required for the Custom Resizable Popup window",
        breadcrumb = "Settings › Background & PiP",
        category = SettingsCategory.BACKGROUND_PIP,
        keywords = listOf("overlay", "permission", "display over", "popup", "floating", "pip"),
        titleRes = R.string.search_item_pip_overlay_permission_title,
        subtitleRes = R.string.search_item_pip_overlay_permission_subtitle,
        breadcrumbRes = R.string.search_bc_bg_pip
    ),
    SettingsSearchItem(
        id = "pip_smooth_switch",
        title = "Smooth Switch Audio Fade",
        subtitle = "Fade volume smoothly when switching playback modes",
        breadcrumb = "Settings › Background & PiP",
        category = SettingsCategory.BACKGROUND_PIP,
        keywords = listOf("smooth", "fade", "audio", "switch", "pip", "transition"),
        isToggle = true,
        titleRes = R.string.search_item_pip_smooth_switch_title,
        subtitleRes = R.string.search_item_pip_smooth_switch_subtitle,
        breadcrumbRes = R.string.search_bc_bg_pip
    ),
    SettingsSearchItem(
        id = "pip_pause_dismiss",
        title = "Pause When PiP Dismissed",
        subtitle = "Pause playback when closing floating PiP or keep playing in Background Audio",
        breadcrumb = "Settings › Background & PiP",
        category = SettingsCategory.BACKGROUND_PIP,
        keywords = listOf("pause", "dismiss", "close", "pip", "background"),
        isToggle = true,
        titleRes = R.string.search_item_pip_pause_dismiss_title,
        subtitleRes = R.string.search_item_pip_pause_dismiss_subtitle,
        breadcrumbRes = R.string.search_bc_bg_pip
    ),
    SettingsSearchItem(
        id = "pip_remember_bounds",
        title = "Remember Popup Size & Position",
        subtitle = "Restore Custom Resizable Popup window's last dragged position and size",
        breadcrumb = "Settings › Background & PiP",
        category = SettingsCategory.BACKGROUND_PIP,
        keywords = listOf("remember", "popup", "size", "position", "bounds", "pip", "window"),
        isToggle = true,
        titleRes = R.string.search_item_pip_remember_bounds_title,
        subtitleRes = R.string.search_item_pip_remember_bounds_subtitle,
        breadcrumbRes = R.string.search_bc_bg_pip
    ),
    SettingsSearchItem(
        id = "pip_reset_bounds",
        title = "Reset Custom Popup Size & Position",
        subtitle = "Restore default floating overlay dimensions and anchor",
        breadcrumb = "Settings › Background & PiP",
        category = SettingsCategory.BACKGROUND_PIP,
        keywords = listOf("reset", "popup", "size", "position", "pip", "floating"),
        titleRes = R.string.search_item_pip_reset_bounds_title,
        subtitleRes = R.string.search_item_pip_reset_bounds_subtitle,
        breadcrumbRes = R.string.search_bc_bg_pip
    ),
    SettingsSearchItem(
        id = "pip_privacy_vault",
        title = "Vault PiP Privacy Protection",
        subtitle = "Private Vault videos always pause on exit and never enter PiP or Background",
        breadcrumb = "Settings › Background & PiP",
        category = SettingsCategory.BACKGROUND_PIP,
        keywords = listOf("privacy", "vault", "pip", "shield", "protected"),
        titleRes = R.string.search_item_pip_privacy_vault_title,
        subtitleRes = R.string.search_item_pip_privacy_vault_subtitle,
        breadcrumbRes = R.string.search_bc_bg_pip
    ),

    // ── AUDIO & VOLUME BOOST ─────────────────────────────────────────────────
    SettingsSearchItem(
        id = "audio_preferred_language",
        title = "Preferred Audio Language",
        subtitle = "Auto-select matching audio tracks (English, Japanese, Hindi, Spanish, etc.)",
        breadcrumb = "Settings › Audio & Volume Boost",
        category = SettingsCategory.AUDIO,
        keywords = listOf(
            "audio", "language", "preferred", "default", "track", "japanese", "anime",
            "english", "hindi", "spanish", "korean", "dub", "original"
        ),
        dialog = SettingsSearchDialog.PREFERRED_AUDIO_LANG,
        titleRes = R.string.search_item_audio_preferred_language_title,
        subtitleRes = R.string.search_item_audio_preferred_language_subtitle,
        breadcrumbRes = R.string.search_bc_audio
    ),
    SettingsSearchItem(
        id = "audio_volume_boost",
        title = "Default Volume Boost Limit (200% Boost)",
        subtitle = "Enable louder software audio amplification up to 200%",
        breadcrumb = "Settings › Audio & Volume Boost",
        category = SettingsCategory.AUDIO,
        keywords = listOf("volume", "boost", "200%", "loud", "loudness", "gain", "audio", "amplify"),
        isToggle = true,
        titleRes = R.string.search_item_audio_volume_boost_title,
        subtitleRes = R.string.search_item_audio_volume_boost_subtitle,
        breadcrumbRes = R.string.search_bc_audio
    ),
    SettingsSearchItem(
        id = "audio_output_channels",
        title = "Audio Output Channels",
        subtitle = "Choose Stereo downmix, Mono, or Original channel layout",
        breadcrumb = "Settings › Audio & Volume Boost",
        category = SettingsCategory.AUDIO,
        keywords = listOf("channels", "stereo", "mono", "surround", "5.1", "dolby", "ac3", "dts", "output", "audio"),
        titleRes = R.string.search_item_audio_output_channels_title,
        subtitleRes = R.string.search_item_audio_output_channels_subtitle,
        breadcrumbRes = R.string.search_bc_audio
    ),
    SettingsSearchItem(
        id = "audio_focus_loss",
        title = "Pause on Audio Focus Loss",
        subtitle = "Automatically pause playback when another app or phone call plays audio",
        breadcrumb = "Settings › Audio & Volume Boost",
        category = SettingsCategory.AUDIO,
        keywords = listOf("focus", "pause", "call", "interruption", "audio"),
        isToggle = true,
        titleRes = R.string.search_item_audio_focus_loss_title,
        subtitleRes = R.string.search_item_audio_focus_loss_subtitle,
        breadcrumbRes = R.string.search_bc_audio
    ),
    SettingsSearchItem(
        id = "audio_headphone_disconnect",
        title = "Auto-Pause When Headphones Disconnected",
        subtitle = "Immediately pause playback if wired or Bluetooth headphones disconnect",
        breadcrumb = "Settings › Audio & Volume Boost",
        category = SettingsCategory.AUDIO,
        keywords = listOf("headphones", "bluetooth", "earbuds", "disconnect", "unplug", "pause", "audio"),
        isToggle = true,
        titleRes = R.string.search_item_audio_headphone_disconnect_title,
        subtitleRes = R.string.search_item_audio_headphone_disconnect_subtitle,
        breadcrumbRes = R.string.search_bc_audio
    ),

    // ── SUBTITLES ────────────────────────────────────────────────────────────
    SettingsSearchItem(
        id = "sub_style_presets",
        title = "Subtitle Styles",
        subtitle = "Choose from 7 subtitle caption styles",
        breadcrumb = "Settings › Subtitles",
        category = SettingsCategory.SUBTITLE,
        keywords = listOf("subtitle", "subtitles", "captions", "style", "preset", "theme"),
        titleRes = R.string.search_item_sub_style_presets_title,
        subtitleRes = R.string.search_item_sub_style_presets_subtitle,
        breadcrumbRes = R.string.search_bc_subtitles
    ),
    SettingsSearchItem(
        id = "sub_font_size",
        title = "Default Subtitle Font Size",
        subtitle = "Adjust default caption text scale and typography",
        breadcrumb = "Settings › Subtitles",
        category = SettingsCategory.SUBTITLE,
        keywords = listOf("subtitle", "font", "size", "scale", "text", "bigger", "smaller", "typography"),
        titleRes = R.string.search_item_sub_font_size_title,
        subtitleRes = R.string.search_item_sub_font_size_subtitle,
        breadcrumbRes = R.string.search_bc_subtitles
    ),
    SettingsSearchItem(
        id = "sub_text_color",
        title = "Default Subtitle Text Color",
        subtitle = "Pick Pure White, Cinema Yellow, Cyan, or Soft Green caption text",
        breadcrumb = "Settings › Subtitles",
        category = SettingsCategory.SUBTITLE,
        keywords = listOf("subtitle", "color", "yellow", "white", "cyan", "green", "swatch"),
        titleRes = R.string.search_item_sub_text_color_title,
        subtitleRes = R.string.search_item_sub_text_color_subtitle,
        breadcrumbRes = R.string.search_bc_subtitles
    ),
    SettingsSearchItem(
        id = "sub_bg_opacity",
        title = "Subtitle Background Box Opacity",
        subtitle = "Control caption backdrop opacity behind subtitle text",
        breadcrumb = "Settings › Subtitles",
        category = SettingsCategory.SUBTITLE,
        keywords = listOf("subtitle", "background", "box", "opacity", "transparent", "shadow"),
        titleRes = R.string.search_item_sub_bg_opacity_title,
        subtitleRes = R.string.search_item_sub_bg_opacity_subtitle,
        breadcrumbRes = R.string.search_bc_subtitles
    ),
    SettingsSearchItem(
        id = "sub_bottom_margin",
        title = "Subtitle Bottom Margin Elevation",
        subtitle = "Raise or lower subtitle vertical position from the bottom edge",
        breadcrumb = "Settings › Subtitles",
        category = SettingsCategory.SUBTITLE,
        keywords = listOf("subtitle", "margin", "position", "height", "elevation", "bottom"),
        titleRes = R.string.search_item_sub_bottom_margin_title,
        subtitleRes = R.string.search_item_sub_bottom_margin_subtitle,
        breadcrumbRes = R.string.search_bc_subtitles
    ),
    SettingsSearchItem(
        id = "sub_preferred_language",
        title = "Preferred Subtitle Language",
        subtitle = "Choose default subtitle language or keep subtitles disabled by default",
        breadcrumb = "Settings › Subtitles",
        category = SettingsCategory.SUBTITLE,
        keywords = listOf(
            "subtitle", "language", "preferred", "default", "english", "japanese",
            "hindi", "spanish", "off", "disabled", "captions"
        ),
        dialog = SettingsSearchDialog.PREFERRED_SUBTITLE_LANG,
        titleRes = R.string.search_item_sub_preferred_language_title,
        subtitleRes = R.string.search_item_sub_preferred_language_subtitle,
        breadcrumbRes = R.string.search_bc_subtitles
    ),
    SettingsSearchItem(
        id = "sub_font_family",
        title = "Subtitle Font",
        subtitle = "Choose from 7 built-in fonts or saved custom .ttf / .otf fonts for SRT/VTT",
        breadcrumb = "Settings › Subtitles › Subtitle Font",
        category = SettingsCategory.SUBTITLE_FONT,
        keywords = listOf("subtitle", "font", "typeface", "default", "device font", "inter", "onyx dune", "sora", "mono", "ttf", "otf", "custom", "srt", "vtt"),
        titleRes = R.string.search_item_sub_font_family_title,
        subtitleRes = R.string.search_item_sub_font_family_subtitle,
        breadcrumbRes = R.string.search_bc_subtitle_font
    ),
    SettingsSearchItem(
        id = "sub_native_ass",
        title = "Native ASS/SSA Styling",
        subtitle = "Render anime signs, positioning & embedded fonts via libass",
        breadcrumb = "Settings › Subtitles",
        category = SettingsCategory.SUBTITLE,
        keywords = listOf("ass", "ssa", "libass", "anime", "signs", "fonts", "native", "styling", "subtitle"),
        isToggle = true,
        titleRes = R.string.search_item_sub_native_ass_title,
        subtitleRes = R.string.search_item_sub_native_ass_subtitle,
        breadcrumbRes = R.string.search_bc_subtitles
    ),
    SettingsSearchItem(
        id = "sub_autoload_srt",
        title = "Auto-Load Matching .srt",
        subtitle = "Automatically detect and attach matching local subtitle files on launch",
        breadcrumb = "Settings › Subtitles",
        category = SettingsCategory.SUBTITLE,
        keywords = listOf("srt", "ass", "vtt", "autoload", "auto load", "external", "folder", "subtitle"),
        isToggle = true,
        titleRes = R.string.search_item_sub_autoload_srt_title,
        subtitleRes = R.string.search_item_sub_autoload_srt_subtitle,
        breadcrumbRes = R.string.search_bc_subtitles
    ),
    SettingsSearchItem(
        id = "sub_opensubtitles",
        title = "Online Subtitles (OpenSubtitles)",
        subtitle = "Sign in to OpenSubtitles, manage credentials, and configure online downloads",
        breadcrumb = "Settings › Subtitles",
        category = SettingsCategory.SUBTITLE,
        keywords = listOf("opensubtitles", "online", "download", "search", "login", "account", "api", "subtitle"),
        titleRes = R.string.search_item_sub_opensubtitles_title,
        subtitleRes = R.string.search_item_sub_opensubtitles_subtitle,
        breadcrumbRes = R.string.search_bc_subtitles
    ),

    // ── GENERAL, BACKUP & DATA ───────────────────────────────────────────────
    SettingsSearchItem(
        id = "gen_startup_animation",
        title = "Startup Animation",
        subtitle = "Play intro animation on app launch or turn off for instant startup",
        breadcrumb = "Settings › General & Tools",
        category = SettingsCategory.GENERAL,
        keywords = listOf("startup", "launch", "splash", "intro", "animation", "instant", "fast"),
        isToggle = true,
        titleRes = R.string.search_item_gen_startup_animation_title,
        subtitleRes = R.string.search_item_gen_startup_animation_subtitle,
        breadcrumbRes = R.string.search_bc_general
    ),
    SettingsSearchItem(
        id = "gen_network_stream",
        title = "Network Stream (HTTP / HLS / DASH / RTSP)",
        subtitle = "Open direct video URLs and manage recent network streams",
        breadcrumb = "Settings › General & Tools",
        category = SettingsCategory.GENERAL,
        keywords = listOf("network", "stream", "url", "http", "hls", "m3u8", "dash", "rtsp", "link"),
        titleRes = R.string.search_item_gen_network_stream_title,
        subtitleRes = R.string.search_item_gen_network_stream_subtitle,
        breadcrumbRes = R.string.search_bc_general
    ),
    SettingsSearchItem(
        id = "gen_external_picker",
        title = "External File Picker (SAF / USB OTG)",
        subtitle = "Open unindexed local video files from any device folder or USB drive",
        breadcrumb = "Settings › General & Tools",
        category = SettingsCategory.GENERAL,
        keywords = listOf("external", "file", "picker", "saf", "usb", "otg", "open", "browse"),
        titleRes = R.string.search_item_gen_external_picker_title,
        subtitleRes = R.string.search_item_gen_external_picker_subtitle,
        breadcrumbRes = R.string.search_bc_general
    ),
    SettingsSearchItem(
        id = "gen_telemetry_hud",
        title = "Live Decoder & Frame Rate Debug Overlay",
        subtitle = "Show live FPS, dropped frames, active decoder, bitrate & buffer in top-left of player",
        breadcrumb = "Settings › General & Tools",
        category = SettingsCategory.GENERAL,
        keywords = listOf("fps", "debug", "diagnostics", "telemetry", "stats", "decoder", "mediacodec", "dropped", "overlay"),
        isToggle = true,
        titleRes = R.string.search_item_gen_telemetry_hud_title,
        subtitleRes = R.string.search_item_gen_telemetry_hud_subtitle,
        breadcrumbRes = R.string.search_bc_general
    ),
    SettingsSearchItem(
        id = "gen_export_backup",
        title = "Export Backup (JSON)",
        subtitle = "Save all Onyx settings and watch history to a portable JSON backup file",
        breadcrumb = "Settings › Backup & Data",
        category = SettingsCategory.GENERAL,
        keywords = listOf("export", "backup", "json", "save", "settings", "history", "migrate"),
        titleRes = R.string.search_item_gen_export_backup_title,
        subtitleRes = R.string.search_item_gen_export_backup_subtitle,
        breadcrumbRes = R.string.search_bc_backup_data
    ),
    SettingsSearchItem(
        id = "gen_import_backup",
        title = "Import Backup (JSON)",
        subtitle = "Restore Onyx settings and optionally watch history from a JSON backup",
        breadcrumb = "Settings › Backup & Data",
        category = SettingsCategory.GENERAL,
        keywords = listOf("import", "restore", "backup", "json", "settings", "history"),
        titleRes = R.string.search_item_gen_import_backup_title,
        subtitleRes = R.string.search_item_gen_import_backup_subtitle,
        breadcrumbRes = R.string.search_bc_backup_data
    ),
    SettingsSearchItem(
        id = "gen_clear_history",
        title = "Clear Watch History & Playback Positions",
        subtitle = "Wipe saved resume timestamps, watch counts, and recent history",
        breadcrumb = "Settings › Backup & Data",
        category = SettingsCategory.GENERAL,
        keywords = listOf("clear", "wipe", "delete", "history", "watch history", "positions", "timestamps"),
        titleRes = R.string.search_item_gen_clear_history_title,
        subtitleRes = R.string.search_item_gen_clear_history_subtitle,
        breadcrumbRes = R.string.search_bc_backup_data
    ),
    SettingsSearchItem(
        id = "gen_app_language",
        title = "App Language",
        subtitle = "Choose Onyx display language (System Default or 15 languages)",
        breadcrumb = "Settings › General & Tools › Language",
        category = SettingsCategory.GENERAL,
        keywords = listOf(
            "language",
            "locale",
            "translate",
            "translation",
            "english",
            "hindi",
            "हिन्दी",
            "español",
            "spanish",
            "português",
            "portuguese",
            "indonesian",
            "bahasa",
            "русский",
            "russian",
            "français",
            "french",
            "deutsch",
            "german",
            "türkçe",
            "turkish",
            "tiếng việt",
            "vietnamese",
            "italiano",
            "italian",
            "polski",
            "polish",
            "中文",
            "chinese",
            "日本語",
            "japanese",
            "한국어",
            "korean"
        ),
        titleRes = R.string.search_item_gen_app_language_title,
        subtitleRes = R.string.search_item_gen_app_language_subtitle,
        breadcrumbRes = R.string.search_bc_language
    ),
    SettingsSearchItem(
        id = "gen_factory_reset",
        title = "Reset All Settings to Factory Defaults",
        subtitle = "Restore all library, player, audio & subtitle settings to defaults",
        breadcrumb = "Settings › Backup & Data",
        category = SettingsCategory.GENERAL,
        keywords = listOf("reset", "factory", "defaults", "restore", "wipe", "settings"),
        titleRes = R.string.search_item_gen_factory_reset_title,
        subtitleRes = R.string.search_item_gen_factory_reset_subtitle,
        breadcrumbRes = R.string.search_bc_backup_data
    ),

    // ── ABOUT & UPDATES ──────────────────────────────────────────────────────
    SettingsSearchItem(
        id = "about_version",
        title = "Onyx Version & Device Info",
        subtitle = "View Onyx app version, build number, and Android OS details",
        breadcrumb = "Settings › About & Updates",
        category = SettingsCategory.ABOUT,
        keywords = listOf("about", "version", "build", "android", "info", "onyx"),
        titleRes = R.string.search_item_about_version_title,
        subtitleRes = R.string.search_item_about_version_subtitle,
        breadcrumbRes = R.string.search_bc_about_updates
    ),
    SettingsSearchItem(
        id = "about_auto_check_updates",
        title = "Auto-check for updates & notices",
        subtitle = "Check automatically on app start (zero trackers)",
        breadcrumb = "Settings › About & Updates",
        category = SettingsCategory.ABOUT,
        keywords = listOf("update", "updates", "auto", "check", "notices", "notifications"),
        isToggle = true,
        titleRes = R.string.search_item_about_auto_check_updates_title,
        subtitleRes = R.string.search_item_about_auto_check_updates_subtitle,
        breadcrumbRes = R.string.search_bc_about_updates
    ),
    SettingsSearchItem(
        id = "about_updates",
        title = "Check for Updates & Notices",
        subtitle = "Manually check for Onyx updates or view release notes",
        breadcrumb = "Settings › About & Updates",
        category = SettingsCategory.ABOUT,
        keywords = listOf("update", "updates", "upgrade", "release", "changelog", "notice", "announcement", "check"),
        titleRes = R.string.search_item_about_updates_title,
        subtitleRes = R.string.search_item_about_updates_subtitle,
        breadcrumbRes = R.string.search_bc_about_updates
    ),
    SettingsSearchItem(
        id = "about_engine",
        title = "Engine & Architecture",
        subtitle = "AndroidX Media3, NextLib FFmpeg audio pipeline, and subtitle capabilities",
        breadcrumb = "Settings › About & Updates",
        category = SettingsCategory.ABOUT,
        keywords = listOf("engine", "media3", "exoplayer", "ffmpeg", "nextlib", "hardware", "decoder", "architecture"),
        titleRes = R.string.search_item_about_engine_title,
        subtitleRes = R.string.search_item_about_engine_subtitle,
        breadcrumbRes = R.string.search_bc_about_updates
    ),
    SettingsSearchItem(
        id = "about_licenses",
        title = "Open-Source Licenses & Credits",
        subtitle = "GNU GPL v3.0 license and credits for Media3, NextLib, FFmpeg, Compose & Haze",
        breadcrumb = "Settings › About & Updates",
        category = SettingsCategory.ABOUT,
        keywords = listOf("license", "licenses", "open source", "credits", "gpl", "gplv3", "gnu", "apache", "lgpl"),
        titleRes = R.string.search_item_about_licenses_title,
        subtitleRes = R.string.search_item_about_licenses_subtitle,
        breadcrumbRes = R.string.search_bc_about_updates
    ),
    SettingsSearchItem(
        id = "about_diagnostics",
        title = "Diagnostics & Crash Log",
        subtitle = "Inspect, copy, or clear local Onyx crash logs for troubleshooting",
        breadcrumb = "Settings › About & Updates",
        category = SettingsCategory.ABOUT,
        keywords = listOf("crash", "log", "diagnostics", "bug", "error", "report", "troubleshoot"),
        titleRes = R.string.search_item_about_diagnostics_title,
        subtitleRes = R.string.search_item_about_diagnostics_subtitle,
        breadcrumbRes = R.string.search_bc_about_updates
    ),

    // ── PRIVATE VAULT ────────────────────────────────────────────────────────
    SettingsSearchItem(
        id = "gen_vault_fingerprint",
        title = "Vault Fingerprint Unlock",
        subtitle = "Use Class 3 biometrics to unlock your Private Vault (PIN remains fallback)",
        breadcrumb = "Settings › General & Data › Private Vault",
        category = SettingsCategory.GENERAL,
        keywords = listOf("fingerprint", "biometric", "vault", "unlock", "security", "pin"),
        isToggle = false,
        titleRes = R.string.search_item_gen_vault_fingerprint_title,
        subtitleRes = R.string.search_item_gen_vault_fingerprint_subtitle,
        breadcrumbRes = R.string.search_bc_general_vault
    ),
    SettingsSearchItem(
        id = "vault_private",
        title = "Private Vault (PIN & Hidden Videos)",
        subtitle = "Open the PIN-protected Private Vault to lock, unlock, or manage hidden videos",
        breadcrumb = "Settings › Private Vault",
        category = SettingsCategory.ROOT,
        keywords = listOf("vault", "private", "pin", "lock", "hide", "hidden", "secret", "password", "recovery"),
        action = SettingsSearchAction.OPEN_VAULT,
        titleRes = R.string.search_item_vault_private_title,
        subtitleRes = R.string.search_item_vault_private_subtitle,
        breadcrumbRes = R.string.search_bc_private_vault
    )
)

private val SETTINGS_WORD_SPLIT_REGEX = Regex("[^\\p{L}\\p{N}]+")

private fun normalizeSettingsSearchText(text: String, locale: Locale = Locale.ROOT): String {
    return text.trim().lowercase(locale)
}

internal fun scoreSettingsSearchMatch(
    item: SettingsSearchItem,
    rawQuery: String
): Int = scoreSettingsSearchMatch(
    item = item,
    rawQuery = rawQuery,
    localizedTitle = item.title,
    localizedSubtitle = item.subtitle,
    localizedBreadcrumb = item.breadcrumb,
    activeLocale = Locale.ROOT
)

internal fun scoreSettingsSearchMatch(
    item: SettingsSearchItem,
    rawQuery: String,
    localizedTitle: String,
    localizedSubtitle: String,
    localizedBreadcrumb: String = item.breadcrumb,
    activeLocale: Locale = Locale.ROOT
): Int {
    val qRoot = normalizeSettingsSearchText(rawQuery, Locale.ROOT)
    val qLocal = normalizeSettingsSearchText(rawQuery, activeLocale)
    if (qRoot.isEmpty() && qLocal.isEmpty()) return 0
    val tokensLocal = qLocal.split(Regex("\\s+")).filter { it.isNotBlank() }
    val tokensRoot = qRoot.split(Regex("\\s+")).filter { it.isNotBlank() }
    if (tokensLocal.isEmpty() && tokensRoot.isEmpty()) return 0

    val locTitleLower = normalizeSettingsSearchText(localizedTitle, activeLocale)
    val locSubtitleLower = normalizeSettingsSearchText(localizedSubtitle, activeLocale)
    val locBreadcrumbLower = normalizeSettingsSearchText(localizedBreadcrumb, activeLocale)
    val locTitleWords = locTitleLower.split(SETTINGS_WORD_SPLIT_REGEX).filter { it.isNotBlank() }

    val enTitleLower = normalizeSettingsSearchText(item.title, Locale.ROOT)
    val enSubtitleLower = normalizeSettingsSearchText(item.subtitle, Locale.ROOT)
    val enKeywordsLower = item.keywords.map { normalizeSettingsSearchText(it, Locale.ROOT) }
    val enTitleWords = enTitleLower.split(SETTINGS_WORD_SPLIT_REGEX).filter { it.isNotBlank() }

    val combinedHaystack = buildString {
        append(locTitleLower).append(' ')
        append(locSubtitleLower).append(' ')
        append(locBreadcrumbLower).append(' ')
        append(enTitleLower).append(' ')
        append(enSubtitleLower).append(' ')
        enKeywordsLower.forEach { append(it).append(' ') }
    }
    val allTokensMatch = tokensLocal.all { token ->
        combinedHaystack.contains(token)
    } || tokensRoot.all { token ->
        combinedHaystack.contains(token)
    }
    if (!allTokensMatch) {
        return 0
    }

    // Rank 1: exact or prefix match in localized or English title
    if (locTitleLower == qLocal || enTitleLower == qRoot) return 140
    if (locTitleLower.startsWith(qLocal) || enTitleLower.startsWith(qRoot)) return 120
    if (tokensLocal.size == 1 && locTitleWords.firstOrNull()?.startsWith(qLocal) == true) return 110
    if (tokensRoot.size == 1 && enTitleWords.firstOrNull()?.startsWith(qRoot) == true) return 110

    // Rank 2: word or substring match in localized or English title
    if (tokensLocal.all { token -> locTitleWords.any { it == token || it.startsWith(token) } }) return 95
    if (tokensRoot.all { token -> enTitleWords.any { it == token || it.startsWith(token) } }) return 95
    if (locTitleLower.contains(qLocal) || enTitleLower.contains(qRoot)) return 85
    if (tokensLocal.all { token -> locTitleLower.contains(token) } ||
        tokensRoot.all { token -> enTitleLower.contains(token) }
    ) return 78

    // Rank 3: tight keyword or subtitle match (English fallback + localized subtitle)
    val exactKeyword = enKeywordsLower.any { it == qRoot || it == qLocal }
    if (exactKeyword) return 68
    val prefixKeyword = enKeywordsLower.any { kw ->
        kw.startsWith(qRoot) || kw.split(" ").any { it.startsWith(qRoot) }
    }
    if (prefixKeyword) return 58
    val allInKeywords = tokensRoot.all { token -> enKeywordsLower.any { it.contains(token) } }
    if (allInKeywords) return 48
    if (locSubtitleLower.contains(qLocal) || enSubtitleLower.contains(qRoot)) return 38
    return 28
}

internal fun searchSettingsRegistry(
    rawQuery: String,
    registry: List<SettingsSearchItem> = SETTINGS_SEARCH_REGISTRY
): List<SettingsSearchItem> {
    if (rawQuery.isBlank()) return emptyList()
    return registry
        .mapNotNull { item ->
            val score = scoreSettingsSearchMatch(item, rawQuery)
            if (score > 0) item to score else null
        }
        .sortedWith(
            compareByDescending<Pair<SettingsSearchItem, Int>> { it.second }
                .thenBy { it.first.title.lowercase(Locale.ROOT) }
        )
        .map { it.first }
}

internal fun searchSettingsRegistry(
    rawQuery: String,
    context: Context,
    registry: List<SettingsSearchItem> = SETTINGS_SEARCH_REGISTRY,
    activeLocale: Locale = context.resources.configuration.locales.get(0) ?: Locale.ROOT
): List<SettingsSearchItem> {
    if (rawQuery.isBlank()) return emptyList()
    return registry
        .mapNotNull { item ->
            val locTitle = item.localizedTitle(context)
            val locSubtitle = item.localizedSubtitle(context)
            val locBreadcrumb = item.localizedBreadcrumb(context)
            val score = scoreSettingsSearchMatch(
                item = item,
                rawQuery = rawQuery,
                localizedTitle = locTitle,
                localizedSubtitle = locSubtitle,
                localizedBreadcrumb = locBreadcrumb,
                activeLocale = activeLocale
            )
            if (score > 0) Triple(item, score, locTitle.lowercase(activeLocale)) else null
        }
        .sortedWith(
            compareByDescending<Triple<SettingsSearchItem, Int, String>> { it.second }
                .thenBy { it.third }
        )
        .map { it.first }
}

internal fun resolveSettingsSearchToggleBinding(
    itemId: String,
    viewModel: NocturneViewModel,
    globalSettings: NocturneGlobalSettings,
    gestureConfig: GestureCustomizationConfig,
    subtitleCustomization: SubtitleCustomization,
    volumeBoostEnabled: Boolean,
    showHiddenFolders: Boolean,
    autoCheckUpdates: Boolean
): SettingsToggleBinding? {
    val rem = globalSettings.rememberState
    return when (itemId) {
        // Navigation Bar & Performance
        "nav_bar_show_labels" -> SettingsToggleBinding(globalSettings.navBarShowLabels) { enabled ->
            viewModel.updateGlobalSettings { it.copy(navBarShowLabels = enabled) }
        }
        "nav_bar_pin_first_shortcut" -> SettingsToggleBinding(globalSettings.pinFirstShortcutToHomeTopBar) { enabled ->
            viewModel.updateGlobalSettings { it.copy(pinFirstShortcutToHomeTopBar = enabled) }
        }
        "perf_backdrop_blur" -> SettingsToggleBinding(globalSettings.enableBackdropBlur) { enabled ->
            viewModel.updateGlobalSettings { it.copy(enableBackdropBlur = enabled) }
        }
        "perf_nav_bar_animations" -> SettingsToggleBinding(globalSettings.enableNavBarAnimations) { enabled ->
            viewModel.updateGlobalSettings { it.copy(enableNavBarAnimations = enabled) }
        }
        "perf_folder_effects" -> SettingsToggleBinding(globalSettings.enableFolderEffects) { enabled ->
            viewModel.updateGlobalSettings { it.copy(enableFolderEffects = enabled) }
        }

        // List & Scanner
        "list_last_media" -> SettingsToggleBinding(globalSettings.highlightLastMediaInFolder) { enabled ->
            viewModel.updateGlobalSettings { it.copy(highlightLastMediaInFolder = enabled) }
        }
        "list_scroll_last" -> SettingsToggleBinding(globalSettings.scrollToLastMedia) { enabled ->
            viewModel.updateGlobalSettings { it.copy(scrollToLastMedia = enabled) }
        }
        "list_select_thumbnail" -> SettingsToggleBinding(globalSettings.selectThumbnailToMultiSelect) { enabled ->
            viewModel.updateGlobalSettings { it.copy(selectThumbnailToMultiSelect = enabled) }
        }
        "list_floating_resume" -> SettingsToggleBinding(globalSettings.showFloatingResumeMiniBar) { enabled ->
            viewModel.updateGlobalSettings { it.copy(showFloatingResumeMiniBar = enabled) }
        }
        "list_smart_context_resume" -> SettingsToggleBinding(globalSettings.smartContextResume) { enabled ->
            viewModel.updateGlobalSettings { it.copy(smartContextResume = enabled) }
        }
        "list_subtitle_tag" -> SettingsToggleBinding(globalSettings.showSubtitleTag) { enabled ->
            viewModel.updateGlobalSettings { it.copy(showSubtitleTag = enabled) }
        }
        "list_show_hidden_folders" -> SettingsToggleBinding(showHiddenFolders) { enabled ->
            viewModel.setShowHiddenFolders(enabled)
        }

        // Player & Gestures
        "player_hide_status_bar" -> SettingsToggleBinding(globalSettings.hideStatusBarInPlayerControls) { enabled ->
            viewModel.updateGlobalSettings { it.copy(hideStatusBarInPlayerControls = enabled) }
        }
        "player_lock_button" -> SettingsToggleBinding(globalSettings.showScreenLockButton) { enabled ->
            viewModel.updateGlobalSettings { it.copy(showScreenLockButton = enabled) }
        }
        "player_edge_aligned_landscape_hud" -> SettingsToggleBinding(globalSettings.edgeAlignedLandscapeHud) { enabled ->
            viewModel.updateGlobalSettings { it.copy(edgeAlignedLandscapeHud = enabled) }
        }
        "player_double_tap_back" -> SettingsToggleBinding(gestureConfig.doubleTapBackToExit) { enabled ->
            viewModel.updateGestureConfig { it.copy(doubleTapBackToExit = enabled) }
        }
        "player_show_chapters" -> SettingsToggleBinding(globalSettings.showChaptersOnPlayer) { enabled ->
            viewModel.updateGlobalSettings { it.copy(showChaptersOnPlayer = enabled) }
        }

        // Controls & Gestures Hub
        "gesture_double_tap_left_right" -> SettingsToggleBinding(gestureConfig.doubleTapLeftRightSeekEnabled) { enabled ->
            viewModel.updateGestureConfig { it.copy(doubleTapLeftRightSeekEnabled = enabled) }
        }
        "gesture_volume_swipe_toggle" -> SettingsToggleBinding(gestureConfig.volumeSwipeEnabled) { enabled ->
            viewModel.updateGestureConfig { it.copy(volumeSwipeEnabled = enabled) }
        }
        "gesture_brightness_swipe_toggle" -> SettingsToggleBinding(gestureConfig.brightnessSwipeEnabled) { enabled ->
            viewModel.updateGestureConfig { it.copy(brightnessSwipeEnabled = enabled) }
        }
        "gesture_horizontal_seek_toggle" -> SettingsToggleBinding(gestureConfig.horizontalSeekEnabled) { enabled ->
            viewModel.updateGestureConfig { it.copy(horizontalSeekEnabled = enabled) }
        }
        "gesture_pinch_to_zoom" -> SettingsToggleBinding(gestureConfig.pinchZoomEnabled) { enabled ->
            viewModel.updateGestureConfig { current ->
                if (enabled) current.copy(pinchZoomEnabled = true)
                else current.copy(pinchZoomEnabled = false, pinchZoomAndPanEnabled = false)
            }
        }
        "gesture_zoom_and_pan" -> SettingsToggleBinding(
            gestureConfig.pinchZoomEnabled && gestureConfig.pinchZoomAndPanEnabled
        ) { enabled ->
            viewModel.updateGestureConfig { current ->
                if (enabled) current.copy(pinchZoomEnabled = true, pinchZoomAndPanEnabled = true)
                else current.copy(pinchZoomAndPanEnabled = false)
            }
        }

        // List Swipe Gestures
        "list_swipe_enabled" -> SettingsToggleBinding(globalSettings.listSwipeGesturesEnabled) { enabled ->
            viewModel.updateGlobalSettings { it.copy(listSwipeGesturesEnabled = enabled) }
        }
        "list_swipe_home_folders" -> SettingsToggleBinding(globalSettings.swipeHomeFoldersEnabled) { enabled ->
            viewModel.updateGlobalSettings { it.copy(swipeHomeFoldersEnabled = enabled) }
        }
        "list_swipe_history" -> SettingsToggleBinding(globalSettings.swipeHistoryEnabled) { enabled ->
            viewModel.updateGlobalSettings { it.copy(swipeHistoryEnabled = enabled) }
        }
        "list_swipe_vault" -> SettingsToggleBinding(globalSettings.swipeVaultEnabled) { enabled ->
            viewModel.updateGlobalSettings { it.copy(swipeVaultEnabled = enabled) }
        }

        // Remember State (exact mutual-exclusivity setters!)
        "remember_state_playback_speed_all_videos" -> SettingsToggleBinding(rem.playbackSpeedAllVideos) { enabled ->
            viewModel.updateRememberState { cur ->
                cur.copy(
                    playbackSpeedAllVideos = enabled,
                    playbackSpeedPerFolder = if (enabled) false else cur.playbackSpeedPerFolder,
                    playbackSpeedPerVideo = if (enabled) false else cur.playbackSpeedPerVideo
                )
            }
        }
        "remember_state_playback_speed_per_folder" -> SettingsToggleBinding(rem.playbackSpeedPerFolder) { enabled ->
            viewModel.updateRememberState { cur ->
                cur.copy(
                    playbackSpeedPerFolder = enabled,
                    playbackSpeedAllVideos = if (enabled) false else cur.playbackSpeedAllVideos,
                    playbackSpeedPerVideo = if (enabled) false else cur.playbackSpeedPerVideo
                )
            }
        }
        "remember_state_playback_speed_per_video" -> SettingsToggleBinding(rem.playbackSpeedPerVideo) { enabled ->
            viewModel.updateRememberState { cur ->
                cur.copy(
                    playbackSpeedPerVideo = enabled,
                    playbackSpeedAllVideos = if (enabled) false else cur.playbackSpeedAllVideos,
                    playbackSpeedPerFolder = if (enabled) false else cur.playbackSpeedPerFolder
                )
            }
        }
        "remember_state_manual_zoom_all_videos" -> SettingsToggleBinding(globalSettings.rememberManualZoomAllVideos) { enabled ->
            viewModel.setRememberManualZoomAllVideos(enabled)
        }
        "remember_state_manual_zoom_per_video" -> SettingsToggleBinding(globalSettings.rememberManualZoomPerVideo) { enabled ->
            viewModel.setRememberManualZoomPerVideo(enabled)
        }
        "remember_state_aspect_ratio" -> SettingsToggleBinding(rem.aspectRatio) { enabled ->
            viewModel.updateRememberState { it.copy(aspectRatio = enabled) }
        }
        "remember_state_screen_brightness" -> SettingsToggleBinding(rem.screenBrightness) { enabled ->
            viewModel.updateRememberState { it.copy(screenBrightness = enabled) }
        }
        "remember_state_night_mode" -> SettingsToggleBinding(rem.nightMode) { enabled ->
            viewModel.updateRememberState { it.copy(nightMode = enabled) }
        }
        "remember_state_audio_track" -> SettingsToggleBinding(rem.audioTrack) { enabled ->
            viewModel.updateRememberState { it.copy(audioTrack = enabled) }
        }
        "remember_state_equalizer" -> SettingsToggleBinding(rem.equalizer) { enabled ->
            viewModel.updateRememberState { it.copy(equalizer = enabled) }
        }
        "remember_state_mute" -> SettingsToggleBinding(rem.mute) { enabled ->
            viewModel.updateRememberState { it.copy(mute = enabled) }
        }
        "remember_state_loop_mode" -> SettingsToggleBinding(rem.loopMode) { enabled ->
            viewModel.updateRememberState { it.copy(loopMode = enabled) }
        }
        "remember_state_shuffle" -> SettingsToggleBinding(rem.shuffle) { enabled ->
            viewModel.updateRememberState { it.copy(shuffle = enabled) }
        }
        "remember_state_ab_repeat" -> SettingsToggleBinding(rem.abRepeat) { enabled ->
            viewModel.updateRememberState { it.copy(abRepeat = enabled) }
        }
        "remember_state_background_play" -> SettingsToggleBinding(rem.backgroundPlay) { enabled ->
            viewModel.updateRememberState { it.copy(backgroundPlay = enabled) }
        }
        "remember_state_pip_mode" -> SettingsToggleBinding(rem.pipMode) { enabled ->
            viewModel.updateRememberState { it.copy(pipMode = enabled) }
        }

        // Background & PiP
        "pip_smooth_switch" -> SettingsToggleBinding(globalSettings.smoothSwitchAudioFade) { enabled ->
            viewModel.updateGlobalSettings { it.copy(smoothSwitchAudioFade = enabled) }
        }
        "pip_pause_dismiss" -> SettingsToggleBinding(globalSettings.pipAutoPauseWhenDismissed) { enabled ->
            viewModel.updateGlobalSettings { it.copy(pipAutoPauseWhenDismissed = enabled) }
        }
        "pip_remember_bounds" -> SettingsToggleBinding(globalSettings.popupRememberSizeAndPosition) { enabled ->
            viewModel.updateGlobalSettings { it.copy(popupRememberSizeAndPosition = enabled) }
        }

        // Audio
        "audio_volume_boost" -> SettingsToggleBinding(volumeBoostEnabled) { enabled ->
            viewModel.playerEngine.toggleVolumeBoostEnabled(enabled)
        }
        "audio_focus_loss" -> SettingsToggleBinding(globalSettings.pauseOnAudioFocusLoss) { enabled ->
            viewModel.updateGlobalSettings { it.copy(pauseOnAudioFocusLoss = enabled) }
        }
        "audio_headphone_disconnect" -> SettingsToggleBinding(globalSettings.autoPauseOnHeadphoneDisconnect) { enabled ->
            viewModel.updateGlobalSettings { it.copy(autoPauseOnHeadphoneDisconnect = enabled) }
        }

        // Subtitles
        "sub_native_ass" -> SettingsToggleBinding(subtitleCustomization.nativeAssStylingEnabled) { enabled ->
            viewModel.updateSubtitleCustomization { it.copy(nativeAssStylingEnabled = enabled) }
        }
        "sub_autoload_srt" -> SettingsToggleBinding(globalSettings.autoLoadMatchingSrt) { enabled ->
            viewModel.updateGlobalSettings { it.copy(autoLoadMatchingSrt = enabled) }
        }

        // General & About
        "gen_startup_animation" -> SettingsToggleBinding(globalSettings.showStartupAnimation) { enabled ->
            viewModel.updateGlobalSettings { it.copy(showStartupAnimation = enabled) }
        }
        "gen_telemetry_hud" -> SettingsToggleBinding(globalSettings.liveDecoderDebugOverlay) { enabled ->
            viewModel.updateGlobalSettings { it.copy(liveDecoderDebugOverlay = enabled) }
        }
        "about_auto_check_updates" -> SettingsToggleBinding(autoCheckUpdates) { enabled ->
            viewModel.setAutoCheckUpdates(enabled)
        }

        else -> null
    }
}
