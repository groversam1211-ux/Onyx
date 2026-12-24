package com.example

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.model.AppBaseThemeMode
import com.example.model.HudGlassStyle
import com.example.model.SettingsCategory
import com.example.model.withUniqueLazyKeys
import com.example.ui.NocturneViewModel
import com.example.ui.settings.NocturneSettingsScreen
import com.example.ui.theme.LocalOnyxDockBottomClearance
import com.example.ui.theme.LocalOnyxHazeState
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.onyxGlassSurface
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UiThemesScrollCrashTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun scrollUiAndThemesAcrossAll7GlassStylesAndGlowBoundsWithoutCrash() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = NocturneViewModel(app)
        viewModel.openSettingsCategory(SettingsCategory.UI_THEMES)

        try {
            composeRule.setContent {
                val settings by viewModel.globalSettings.collectAsState()
                MyApplicationTheme(globalSettings = settings) {
                    val onyxTheme = LocalOnyxThemeState.current
                    val isBackdropGlass = onyxTheme.glassStyle.isBackdropGlass
                    val hazeState = remember { HazeState() }
                    CompositionLocalProvider(
                        LocalOnyxHazeState provides hazeState,
                        LocalOnyxDockBottomClearance provides if (isBackdropGlass) 94.dp else 0.dp
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (isBackdropGlass) Modifier.hazeSource(state = hazeState) else Modifier)
                            ) {
                                CompositionLocalProvider(LocalOnyxHazeState provides null) {
                                    NocturneSettingsScreen(
                                        viewModel = viewModel,
                                        onClose = {},
                                        isEmbeddedTab = true,
                                        onOpenNetworkStream = {},
                                        onOpenExternalFilePicker = {},
                                        onOpenVault = {}
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .height(70.dp)
                                    .onyxGlassSurface(
                                        shape = RoundedCornerShape(35.dp),
                                        theme = onyxTheme,
                                        useLiveBackdropBlur = true,
                                        isDock = true
                                    )
                            )
                        }
                    }
                }
            }

            composeRule.waitForIdle()

            // Scroll UI & Themes all the way to the very bottom, then open Visual Styling
            composeRule.onNodeWithTag("ui_themes_sub_screen")
                .performScrollToNode(hasTestTag("list_density_compact"))
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("ui_themes_sub_screen")
                .performScrollToNode(hasTestTag("setting_visual_styling_button"))
            composeRule.onNodeWithTag("setting_visual_styling_button").performClick()
            composeRule.waitForIdle()

            // Scroll into GLASS SURFACE STYLE & BORDER GLOW inside Visual Styling
            composeRule.onNodeWithTag("visual_styling_sub_screen")
                .performScrollToNode(hasTestTag("slider_glass_border_glow"))
            composeRule.waitForIdle()

            // Select every single one of the 8 Glass Surface Styles
            HudGlassStyle.entries.forEach { style ->
                val chipTag = "glass_style_${style.name.lowercase()}"
                composeRule.onNodeWithTag("visual_styling_sub_screen")
                    .performScrollToNode(hasTestTag(chipTag))
                composeRule.onNodeWithTag(chipTag).performClick()
                composeRule.waitForIdle()
                assertEquals(style, viewModel.globalSettings.value.hudGlassStyle)
            }

            // Exercise 0%, 50%, and 100% glow across AMOLED, DARK, and LIGHT with all 5 backdrop glass styles
            listOf(
                HudGlassStyle.SIMPLE_LIQUID_GLASS,
                HudGlassStyle.SUSPENDED_LIQUID_GLASS,
                HudGlassStyle.CRYSTAL_CLEAR_GLASS,
                HudGlassStyle.OBSIDIAN_ACRYLIC,
                HudGlassStyle.PURE_GLASS
            ).forEach { style ->
                AppBaseThemeMode.entries.forEach { mode ->
                    listOf(0f, 0.5f, 1f).forEach { glow ->
                        viewModel.updateGlobalSettings {
                            it.copy(
                                hudGlassStyle = style,
                                baseThemeMode = mode,
                                glassBorderGlowIntensity = glow
                            )
                        }
                        composeRule.waitForIdle()
                    }
                }
            }
        } finally {
            viewModel.playerEngine.release()
        }
    }

    @Test
    fun navigationBarSettingsLocksHomeAndSettingsAndTogglesModesWithoutCrash() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        // Verify legacy compactHeight == true migrates cleanly to 85% height on load
        app.getSharedPreferences("nocturne_prefs", android.content.Context.MODE_PRIVATE)
            .edit()
            .clear()
            .putBoolean("onyx_nav_bar_compact_height_v1", true)
            .putString("onyx_nav_bar_mode_v1", com.example.model.NavigationBarMode.AUTO_HIDE.name)
            .commit()

        val viewModel = NocturneViewModel(app)
        try {
            assertEquals(85, viewModel.globalSettings.value.navBarHeightPercent)
            assertEquals(com.example.model.NavigationBarMode.AUTO_HIDE, viewModel.globalSettings.value.navBarMode)
            assertEquals(com.example.model.BottomTab.HOME, viewModel.activeTab.value)

            viewModel.selectTab(com.example.model.BottomTab.SETTINGS)
            viewModel.openSettingsCategory(SettingsCategory.NAVIGATION_BAR)

            composeRule.setContent {
                val settings by viewModel.globalSettings.collectAsState()
                MyApplicationTheme(globalSettings = settings) {
                    com.example.ui.library.NocturneLibraryScreen(viewModel = viewModel)
                }
            }

            composeRule.waitForIdle()

            // Home and Settings have lock indicators instead of remove buttons
            composeRule.onNodeWithTag("navigation_bar_settings_sub_screen", useUnmergedTree = true)
                .performScrollToNode(hasTestTag("nav_bar_locked_home"))
            composeRule.onNodeWithTag("nav_bar_locked_home", useUnmergedTree = true).assertExists()
            composeRule.onNodeWithTag("nav_bar_remove_home", useUnmergedTree = true).assertDoesNotExist()

            // Home can be freely reordered downward
            composeRule.onNodeWithTag("nav_bar_move_down_home", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            assertEquals(1, viewModel.globalSettings.value.bottomNavTabs.indexOf(com.example.model.BottomTab.HOME))

            // Fresh cold-start ViewModel still starts on Home even when Home is not at index 0
            val coldStartVm = NocturneViewModel(app)
            try {
                assertEquals(com.example.model.BottomTab.HOME, coldStartVm.activeTab.value)
                assertEquals(1, coldStartVm.globalSettings.value.bottomNavTabs.indexOf(com.example.model.BottomTab.HOME))
                assertEquals(com.example.model.NavigationBarMode.AUTO_HIDE, coldStartVm.globalSettings.value.navBarMode)
            } finally {
                coldStartVm.playerEngine.release()
            }

            composeRule.onNodeWithTag("navigation_bar_settings_sub_screen", useUnmergedTree = true)
                .performScrollToNode(hasTestTag("nav_bar_locked_settings"))
            composeRule.onNodeWithTag("nav_bar_locked_settings", useUnmergedTree = true).assertExists()
            composeRule.onNodeWithTag("nav_bar_remove_settings", useUnmergedTree = true).assertDoesNotExist()

            // Non-locked tabs can still be removed cleanly without crash
            composeRule.onNodeWithTag("navigation_bar_settings_sub_screen", useUnmergedTree = true)
                .performScrollToNode(hasTestTag("nav_bar_remove_history"))
            composeRule.onNodeWithTag("nav_bar_remove_history", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()

            assertEquals(com.example.model.BottomTab.SETTINGS, viewModel.activeTab.value)
            assertEquals(com.example.model.LibrarySubScreen.NONE, viewModel.activeSubScreen.value)
            assertEquals(SettingsCategory.NAVIGATION_BAR, viewModel.activeSettingsCategory.value)
            assertEquals(true, com.example.model.BottomTab.HOME in viewModel.globalSettings.value.bottomNavTabs)
            assertEquals(true, com.example.model.BottomTab.SETTINGS in viewModel.globalSettings.value.bottomNavTabs)
            assertEquals(false, com.example.model.BottomTab.HISTORY in viewModel.globalSettings.value.bottomNavTabs)

            // Toggle Show Labels and open live Bar Size overlay
            composeRule.onNodeWithTag("navigation_bar_settings_sub_screen", useUnmergedTree = true)
                .performScrollToNode(hasTestTag("nav_bar_show_labels_row"))
            composeRule.onNodeWithTag("nav_bar_show_labels_row", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            assertEquals(false, viewModel.globalSettings.value.navBarShowLabels)

            // Open Bar Size card, tweak preview, Reset -> Cancel keeps saved 85%, then tweak & OK persists
            composeRule.onNodeWithTag("nav_bar_size_row", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("nav_bar_size_card", useUnmergedTree = true).assertExists()
            assertEquals(true, viewModel.navBarSizePreview.value.isOpen)

            viewModel.updateNavBarSizePreview(heightPercent = 125, maxWidthPercent = 80, buttonSpacingDp = 20)
            composeRule.waitForIdle()
            assertEquals(85, viewModel.globalSettings.value.navBarHeightPercent)

            composeRule.onNodeWithTag("nav_bar_size_cancel_button", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            assertEquals(false, viewModel.navBarSizePreview.value.isOpen)
            assertEquals(85, viewModel.globalSettings.value.navBarHeightPercent)

            composeRule.onNodeWithTag("nav_bar_size_row", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            viewModel.updateNavBarSizePreview(heightPercent = 120, maxWidthPercent = 75, buttonSpacingDp = 16)
            composeRule.onNodeWithTag("nav_bar_size_reset_button", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            assertEquals(100, viewModel.navBarSizePreview.value.heightPercent)
            assertEquals(100, viewModel.navBarSizePreview.value.maxWidthPercent)
            assertEquals(8, viewModel.navBarSizePreview.value.buttonSpacingDp)

            viewModel.updateNavBarSizePreview(heightPercent = 115, maxWidthPercent = 88, buttonSpacingDp = 12)
            composeRule.onNodeWithTag("nav_bar_size_ok_button", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            assertEquals(false, viewModel.navBarSizePreview.value.isOpen)
            assertEquals(115, viewModel.globalSettings.value.navBarHeightPercent)
            assertEquals(88, viewModel.globalSettings.value.navBarMaxWidthPercent)
            assertEquals(12, viewModel.globalSettings.value.navBarButtonSpacingDp)

            // Switch Bar Modes (Hidden -> Fixed -> Auto-Hide)
            composeRule.onNodeWithTag("navigation_bar_settings_sub_screen", useUnmergedTree = true)
                .performScrollToNode(hasTestTag("nav_bar_mode_hidden"))
            composeRule.onNodeWithTag("nav_bar_mode_hidden", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            assertEquals(com.example.model.NavigationBarMode.HIDDEN, viewModel.globalSettings.value.navBarMode)
            composeRule.onNodeWithTag("nav_bar_locked_home", useUnmergedTree = true).assertDoesNotExist()

            composeRule.onNodeWithTag("nav_bar_mode_fixed", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            assertEquals(com.example.model.NavigationBarMode.FIXED, viewModel.globalSettings.value.navBarMode)

            composeRule.onNodeWithTag("nav_bar_mode_auto_hide", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            assertEquals(com.example.model.NavigationBarMode.AUTO_HIDE, viewModel.globalSettings.value.navBarMode)

            // Verify Scroll Sensitivity selector works & persists across cold start
            composeRule.onNodeWithTag("navigation_bar_settings_sub_screen", useUnmergedTree = true)
                .performScrollToNode(hasTestTag("nav_bar_scroll_sensitivity_low"))
            composeRule.onNodeWithTag("nav_bar_scroll_sensitivity_low", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            assertEquals(com.example.model.NavBarScrollSensitivity.LOW, viewModel.globalSettings.value.navBarScrollSensitivity)

            composeRule.onNodeWithTag("nav_bar_scroll_sensitivity_high", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            assertEquals(com.example.model.NavBarScrollSensitivity.HIGH, viewModel.globalSettings.value.navBarScrollSensitivity)

            val sensitivityColdStartVm = NocturneViewModel(app)
            try {
                assertEquals(
                    com.example.model.NavBarScrollSensitivity.HIGH,
                    sensitivityColdStartVm.globalSettings.value.navBarScrollSensitivity
                )
            } finally {
                sensitivityColdStartVm.playerEngine.release()
            }
        } finally {
            viewModel.playerEngine.release()
        }
    }

    @Test
    fun verifyVayu90HzSystemCapInAdaptiveDisplayMode() {
        val vayu30 = DisplayModeCandidate(modeId = 10, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 30f)
        val vayu60 = DisplayModeCandidate(modeId = 11, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 60f)
        val vayu90 = DisplayModeCandidate(modeId = 12, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 90f)
        val vayu120 = DisplayModeCandidate(modeId = 13, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 120f)
        val selection = selectAdaptivePeakDisplayMode(
            currentMode = vayu90,
            supportedModes = listOf(vayu30, vayu60, vayu90, vayu120),
            isPowerSaveMode = false,
            systemRefreshRateCapHz = 90f
        )
        assertEquals(12, selection.preferredDisplayModeId)
        assertEquals(90f, selection.preferredRefreshRate, 0.01f)
        assertEquals(90f, selection.detectedRefreshRateHz, 0.01f)
    }

    @Test
    fun sortPreferencesMigrateLegacyFallbackAndDecoupleFoldersFromVideos() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = com.example.data.NocturnePrefs(app)
        val sp = prefs.getSharedPreferencesForBackup()

        // 1. Legacy LENGTH + OLDEST_FIRST migrates to videoSort (LENGTH) and safely coerces folderSort (DATE)
        sp.edit()
            .clear()
            .putString("sort_field", com.example.model.SortField.LENGTH.name)
            .putString("sort_order", com.example.model.SortOrder.OLDEST_FIRST.name)
            .commit()

        assertEquals(com.example.model.SortField.DATE, prefs.folderSortField)
        assertEquals(com.example.model.SortOrder.OLDEST_FIRST, prefs.folderSortOrder)
        assertEquals(com.example.model.SortField.LENGTH, prefs.videoSortField)
        assertEquals(com.example.model.SortOrder.OLDEST_FIRST, prefs.videoSortOrder)

        // 2. Legacy VIDEO_COUNT + NEWEST_FIRST migrates to folderSort (VIDEO_COUNT) and safely coerces videoSort (DATE)
        sp.edit()
            .clear()
            .putString("sort_field", com.example.model.SortField.VIDEO_COUNT.name)
            .putString("sort_order", com.example.model.SortOrder.NEWEST_FIRST.name)
            .commit()

        assertEquals(com.example.model.SortField.VIDEO_COUNT, prefs.folderSortField)
        assertEquals(com.example.model.SortOrder.NEWEST_FIRST, prefs.folderSortOrder)
        assertEquals(com.example.model.SortField.DATE, prefs.videoSortField)
        assertEquals(com.example.model.SortOrder.NEWEST_FIRST, prefs.videoSortOrder)

        // 3. Updating folder sort leaves video sort intact and vice versa
        prefs.folderSortField = com.example.model.SortField.TITLE
        prefs.folderSortOrder = com.example.model.SortOrder.OLDEST_FIRST
        prefs.videoSortField = com.example.model.SortField.SIZE
        prefs.videoSortOrder = com.example.model.SortOrder.NEWEST_FIRST

        assertEquals(com.example.model.SortField.TITLE, prefs.folderSortField)
        assertEquals(com.example.model.SortOrder.OLDEST_FIRST, prefs.folderSortOrder)
        assertEquals(com.example.model.SortField.SIZE, prefs.videoSortField)
        assertEquals(com.example.model.SortOrder.NEWEST_FIRST, prefs.videoSortOrder)
    }

    @Test
    fun viewModelApplyViewSortConfigDecouplesFolderSortAndVideoSort() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = com.example.data.NocturnePrefs(app)
        prefs.getSharedPreferencesForBackup().edit().clear().commit()
        val viewModel = NocturneViewModel(app)
        try {
            // Home Folders sort change does not mutate video sort
            viewModel.applyViewSortConfig(
                newViewMode = com.example.model.ViewMode.ALL_FOLDERS,
                newLayoutMode = com.example.model.LayoutMode.LIST,
                newSortField = com.example.model.SortField.VIDEO_COUNT,
                newSortOrder = com.example.model.SortOrder.OLDEST_FIRST,
                sortFoldersContext = true
            )
            assertEquals(com.example.model.SortField.VIDEO_COUNT, viewModel.folderSortField.value)
            assertEquals(com.example.model.SortOrder.OLDEST_FIRST, viewModel.folderSortOrder.value)
            assertEquals(com.example.model.SortField.DATE, viewModel.videoSortField.value)
            assertEquals(com.example.model.SortOrder.NEWEST_FIRST, viewModel.videoSortOrder.value)

            // Inside-folder video sort change does not mutate folder sort
            viewModel.applyViewSortConfig(
                newViewMode = com.example.model.ViewMode.ALL_FOLDERS,
                newLayoutMode = com.example.model.LayoutMode.GRID,
                newSortField = com.example.model.SortField.LENGTH,
                newSortOrder = com.example.model.SortOrder.NEWEST_FIRST,
                sortFoldersContext = false
            )
            assertEquals(com.example.model.SortField.VIDEO_COUNT, viewModel.folderSortField.value)
            assertEquals(com.example.model.SortOrder.OLDEST_FIRST, viewModel.folderSortOrder.value)
            assertEquals(com.example.model.SortField.LENGTH, viewModel.videoSortField.value)
            assertEquals(com.example.model.SortOrder.NEWEST_FIRST, viewModel.videoSortOrder.value)
            assertEquals(com.example.model.SortField.VIDEO_COUNT, prefs.folderSortField)
            assertEquals(com.example.model.SortField.LENGTH, prefs.videoSortField)
        } finally {
            viewModel.playerEngine.release()
        }
    }

    @Test
    fun groupIntoFoldersMergesMismatchedBucketNamesAndDisambiguatesCollidingBucketIds() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val scanner = com.example.data.VideoLibraryScanner(app, com.example.data.NocturnePrefs(app))
        val mkVideo: (Long, String, String, String, String) -> com.example.model.VideoItem =
            { id, uriStr, bucketId, bucketName, path ->
                com.example.model.VideoItem(
                    id = id,
                    uri = android.net.Uri.parse(uriStr),
                    title = "clip_$id",
                    displayName = "clip_$id.mp4",
                    durationMs = 10_000L,
                    sizeBytes = 1_000_000L,
                    dateAddedSec = 1_700_000_000L + id,
                    dateModifiedSec = 1_700_000_000L + id,
                    width = 1920,
                    height = 1080,
                    frameRate = 60f,
                    bucketId = bucketId,
                    bucketName = bucketName,
                    path = path
                )
            }

        val videos = listOf(
            // Same normalized folder path, different bucketName / casing -> MUST merge into 1 folder
            mkVideo(1L, "content://media/external/video/media/1", "-1739773001", "Movies", "/storage/emulated/0/Movies/a.mp4"),
            mkVideo(2L, "content://media/external/video/media/2", "-1739773001", "Internal Storage", "/storage/emulated/0/movies/b.mp4"),
            // Same file duplicated by URI -> deduplicated
            mkVideo(3L, "content://media/external/video/media/1", "-1739773001", "Movies", "/storage/emulated/0/Movies/a.mp4"),
            // Distinct cloned/secondary path colliding on exact same raw bucketId "-1739773001" -> MUST produce distinct bucketId & stableFolderKey
            mkVideo(4L, "content://media/external/video/media/4", "-1739773001", "Movies", "/storage/emulated/999/Movies/c.mp4")
        )

        val folders = scanner.groupIntoFolders(videos, lastPlayedUri = null)
        assertEquals(2, folders.size)

        // All bucketIds and stableFolderKeys must be globally unique
        assertEquals(2, folders.map { it.bucketId }.toSet().size)
        assertEquals(2, folders.map { it.stableFolderKey }.toSet().size)

        val primaryFolder = folders.first { it.normalizedPath.equals("/storage/emulated/0/Movies", ignoreCase = true) }
        val clonedFolder = folders.first { it.normalizedPath.equals("/storage/emulated/999/Movies", ignoreCase = true) }

        assertEquals("-1739773001", primaryFolder.bucketId)
        assertEquals(2, primaryFolder.videoCount)
        assertEquals(1, clonedFolder.videoCount)
        assertEquals(clonedFolder.bucketId, clonedFolder.videos.first().bucketId)
    }

    @Test
    fun mergeAndDeduplicateVideosDeduplicatesNormalVideosEvenWhenHiddenDisabled() {
        val v1 = com.example.model.VideoItem(
            id = 1L,
            uri = android.net.Uri.parse("content://media/external/video/media/10"),
            title = "Clip",
            displayName = "clip.mp4",
            durationMs = 5_000L,
            sizeBytes = 500_000L,
            dateAddedSec = 100L,
            dateModifiedSec = 100L,
            width = 1280,
            height = 720,
            frameRate = 30f,
            bucketId = "123",
            bucketName = "Movies",
            path = "/storage/emulated/0/Movies/clip.mp4"
        )
        val duplicateByPathAndCasing = v1.copy(
            id = 2L,
            uri = android.net.Uri.parse("file:///storage/emulated/0/Movies/clip.mp4"),
            path = "/storage/emulated/0//movies\\clip.mp4"
        )
        val merged = com.example.data.VideoLibraryScanner.mergeAndDeduplicateVideos(
            normalVideos = listOf(v1, duplicateByPathAndCasing),
            hiddenVideos = emptyList(),
            showHiddenFolders = false
        )
        assertEquals(1, merged.size)
    }

    @Test
    fun withUniqueLazyKeysPreservesUniqueKeysAndDisambiguatesDuplicates() {
        val raw = listOf("a", "b", "a", "a", "b", "")
        val keyed = raw.withUniqueLazyKeys { it }
        assertEquals(
            listOf("a", "b", "a#dup1", "a#dup2", "b#dup1", "empty"),
            keyed.map { it.second }
        )
    }

    @Test
    fun homeFolderListsHandleCollidingBucketIdsAndFastScrollWithoutCrash() {
        val mkFolder: (Int, String, String) -> com.example.model.VideoFolder = { idx, bucketId, path ->
            val video = com.example.model.VideoItem(
                id = idx.toLong(),
                uri = android.net.Uri.parse("content://media/external/video/media/$idx"),
                title = "Video $idx",
                displayName = "video_$idx.mp4",
                durationMs = 60_000L,
                sizeBytes = 2_000_000L,
                dateAddedSec = 1_700_000_000L + idx,
                dateModifiedSec = 1_700_000_000L + idx,
                width = 1920,
                height = 1080,
                frameRate = 60f,
                bucketId = bucketId,
                bucketName = "Folder $idx",
                path = "$path/video_$idx.mp4"
            )
            com.example.model.VideoFolder(
                bucketId = bucketId,
                name = "Folder $idx",
                path = path,
                videos = listOf(video)
            )
        }

        // Deliberately inject duplicate bucketId "-1739773001" AND even identical path/bucketId entries
        // across 25 folders so fast-scrolling down must survive without IllegalArgumentException.
        val folders = buildList {
            add(mkFolder(1, "-1739773001", "/storage/emulated/0/Movies"))
            add(mkFolder(2, "-1739773001", "/storage/emulated/999/Movies"))
            add(mkFolder(3, "-1739773001", "/storage/emulated/0/Movies"))
            for (i in 4..25) {
                add(mkFolder(i, "bucket_$i", "/storage/emulated/0/Dir$i"))
            }
        }
        val listState = androidx.compose.foundation.lazy.LazyListState()
        val gridState = androidx.compose.foundation.lazy.grid.LazyGridState()
        var currentMode by androidx.compose.runtime.mutableStateOf(com.example.model.FolderViewMode.CLEAN_LIST)

        composeRule.setContent {
            com.example.ui.theme.MyApplicationTheme(globalSettings = com.example.model.NocturneGlobalSettings()) {
                val saveableStateHolder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
                com.example.ui.library.OnyxHomeTabContent(
                    folderSaveableStateHolder = saveableStateHolder,
                    foldersListState = listState,
                    foldersGridState = gridState,
                    hasCheckedPermissions = true,
                    hasStoragePermission = true,
                    isInitialScanComplete = true,
                    isScanning = false,
                    allVideos = folders.flatMap { it.videos },
                    folders = folders,
                    selectedFolder = null,
                    viewMode = com.example.model.ViewMode.ALL_FOLDERS,
                    layoutMode = com.example.model.LayoutMode.LIST,
                    folderViewMode = currentMode,
                    globalSettings = com.example.model.NocturneGlobalSettings(),
                    lastPlayedVideo = null,
                    selectedVideoUris = emptySet(),
                    pinnedFolderIds = setOf("-1739773001"),
                    isRefreshing = false,
                    onPullToRefresh = {},
                    onRequestPermission = {},
                    onOpenAppSettings = {},
                    onOpenFolder = {},
                    onPlayVideo = { _, _ -> },
                    onToggleSelectVideo = {},
                    onAddToPlaylist = {},
                    onLockInVault = {},
                    onToggleWatched = {},
                    onRenameVideo = {},
                    onDeleteVideo = {},
                    onInspectVideo = {},
                    onRefreshScan = {},
                    onPickExternalVideo = {},
                    onOpenNetworkStream = {}
                )
            }
        }

        composeRule.waitForIdle()
        // Fast-scroll Clean List all the way down
        composeRule.runOnIdle {
            assertEquals(true, listState.layoutInfo.totalItemsCount >= 25)
        }
        composeRule.onNodeWithTag("folders_list")
            .performScrollToIndex(24)
        composeRule.onNodeWithTag("folders_list")
            .performTouchInput { swipeUp(); swipeUp(); swipeUp() }
        composeRule.waitForIdle()

        // Switch to Folio and Glass Pockets grids and fast-scroll them too
        currentMode = com.example.model.FolderViewMode.FOLIO
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("folders_folio_grid")
            .performScrollToIndex(24)
        composeRule.onNodeWithTag("folders_folio_grid")
            .performTouchInput { swipeUp(); swipeUp(); swipeUp() }
        composeRule.waitForIdle()

        currentMode = com.example.model.FolderViewMode.GLASS_POCKETS
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("folders_glass_pockets_grid")
            .performScrollToIndex(24)
        composeRule.onNodeWithTag("folders_glass_pockets_grid")
            .performTouchInput { swipeUp(); swipeUp(); swipeUp() }
        composeRule.waitForIdle()
    }

    @Test
    fun autoHideBottomEdgeRestoredListHidesOnUpwardDragAndFlickWithoutOverscroll() {
        var controllerRef: com.example.ui.components.OnyxAutoHideScrollController? = null
        var scopeRef: kotlinx.coroutines.CoroutineScope? = null
        var densityRef: androidx.compose.ui.unit.Density? = null
        var sensitivityState by androidx.compose.runtime.mutableStateOf(
            com.example.model.NavBarScrollSensitivity.BALANCED
        )

        composeRule.setContent {
            val controller = com.example.ui.components.rememberOnyxAutoHideScrollController(
                barMode = com.example.model.NavigationBarMode.AUTO_HIDE,
                sensitivity = sensitivityState,
                isForcedVisible = false
            )
            controllerRef = controller
            scopeRef = androidx.compose.runtime.rememberCoroutineScope()
            densityRef = androidx.compose.ui.platform.LocalDensity.current
        }
        composeRule.waitForIdle()

        val controller = controllerRef!!
        val scope = scopeRef!!
        val density = densityRef!!
        val connection = controller.nestedScrollConnection
        val dp = { value: Float -> with(density) { value.dp.toPx() } }

        // 1. Short non-scrollable list keeps dock visible (0f) and consumes nothing
        controller.updateScrollMetrics(atTop = true, canScroll = false, canScrollForward = false)
        val nonScrollPre = connection.onPreScroll(
            available = androidx.compose.ui.geometry.Offset(0f, -dp(120f)),
            source = androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput
        )
        val nonScrollPost = connection.onPostScroll(
            consumed = androidx.compose.ui.geometry.Offset(0f, -dp(120f)),
            available = androidx.compose.ui.geometry.Offset.Zero,
            source = androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput
        )
        assertEquals(false, controller.isBarHidden)
        assertEquals(0f, controller.hideProgress.value, 0.001f)
        assertEquals(androidx.compose.ui.geometry.Offset.Zero, nonScrollPre)
        assertEquals(androidx.compose.ui.geometry.Offset.Zero, nonScrollPost)

        // 2. Scrollable screen restored to bottom (!canScrollForward, canScrollBackward == true -> canScroll == true)
        // Fling/SideEffect overscroll (consumed.y == 0f), horizontal gestures, and small drags under Balanced (64dp) are ignored
        controller.updateScrollMetrics(atTop = false, canScroll = true, canScrollForward = false)
        val overscrollPost = connection.onPostScroll(
            consumed = androidx.compose.ui.geometry.Offset.Zero,
            available = androidx.compose.ui.geometry.Offset(0f, -dp(150f)),
            source = androidx.compose.ui.input.nestedscroll.NestedScrollSource.SideEffect
        )
        assertEquals(false, controller.isBarHidden)
        assertEquals(androidx.compose.ui.geometry.Offset.Zero, overscrollPost)

        val horizontalPost = connection.onPostScroll(
            consumed = androidx.compose.ui.geometry.Offset(-dp(100f), -dp(40f)),
            available = androidx.compose.ui.geometry.Offset.Zero,
            source = androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput
        )
        assertEquals(false, controller.isBarHidden)
        assertEquals(androidx.compose.ui.geometry.Offset.Zero, horizontalPost)

        val smallTouchPost = connection.onPostScroll(
            consumed = androidx.compose.ui.geometry.Offset(0f, -dp(24f)),
            available = androidx.compose.ui.geometry.Offset.Zero,
            source = androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput
        )
        assertEquals(false, controller.isBarHidden)
        assertEquals(androidx.compose.ui.geometry.Offset.Zero, smallTouchPost)

        // Crossing Balanced threshold (64dp) hides dock smoothly while ALWAYS returning Offset.Zero
        val preScrollResult = connection.onPreScroll(
            available = androidx.compose.ui.geometry.Offset(0f, -dp(66f)),
            source = androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput
        )
        assertEquals(androidx.compose.ui.geometry.Offset.Zero, preScrollResult)
        val crossThresholdPost = connection.onPostScroll(
            consumed = androidx.compose.ui.geometry.Offset(0f, -dp(66f)),
            available = androidx.compose.ui.geometry.Offset.Zero,
            source = androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput
        )
        composeRule.waitForIdle()
        assertEquals(true, controller.isBarHidden)
        assertEquals(1f, controller.hideProgress.value, 0.01f)
        assertEquals(androidx.compose.ui.geometry.Offset.Zero, crossThresholdPost)

        // 3. Upward consumed scroll past Balanced threshold reveals dock
        val revealPost = connection.onPostScroll(
            consumed = androidx.compose.ui.geometry.Offset(0f, dp(70f)),
            available = androidx.compose.ui.geometry.Offset.Zero,
            source = androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput
        )
        composeRule.waitForIdle()
        assertEquals(false, controller.isBarHidden)
        assertEquals(0f, controller.hideProgress.value, 0.01f)
        assertEquals(androidx.compose.ui.geometry.Offset.Zero, revealPost)

        // 4. LOW sensitivity (96dp): quick 70dp drag + inertial SideEffect fling hides across onPreFling/onPostFling
        sensitivityState = com.example.model.NavBarScrollSensitivity.LOW
        composeRule.waitForIdle()
        connection.onPostScroll(
            consumed = androidx.compose.ui.geometry.Offset(0f, -dp(70f)),
            available = androidx.compose.ui.geometry.Offset.Zero,
            source = androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput
        )
        assertEquals(false, controller.isBarHidden)

        // Small 3dp opposite-direction wobble must NOT wipe the accumulator
        connection.onPostScroll(
            consumed = androidx.compose.ui.geometry.Offset(0f, dp(3f)),
            available = androidx.compose.ui.geometry.Offset.Zero,
            source = androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput
        )
        assertEquals(false, controller.isBarHidden)

        var preFlingResult = androidx.compose.ui.unit.Velocity(99f, 99f)
        var postFlingResult = androidx.compose.ui.unit.Velocity(99f, 99f)
        scope.launch {
            preFlingResult = connection.onPreFling(androidx.compose.ui.unit.Velocity(0f, -2400f))
        }
        composeRule.waitForIdle()
        assertEquals(androidx.compose.ui.unit.Velocity.Zero, preFlingResult)
        assertEquals(false, controller.isBarHidden)

        // Inertial fling momentum (SideEffect) finishes crossing 96dp and hides the bar
        val flingHidePost = connection.onPostScroll(
            consumed = androidx.compose.ui.geometry.Offset(0f, -dp(30f)),
            available = androidx.compose.ui.geometry.Offset.Zero,
            source = androidx.compose.ui.input.nestedscroll.NestedScrollSource.SideEffect
        )
        composeRule.waitForIdle()
        assertEquals(androidx.compose.ui.geometry.Offset.Zero, flingHidePost)
        assertEquals(true, controller.isBarHidden)
        assertEquals(1f, controller.hideProgress.value, 0.01f)

        // Upward drag + SideEffect fling on LOW (96dp) reveals without waiting for index 0
        connection.onPostScroll(
            consumed = androidx.compose.ui.geometry.Offset(0f, dp(60f)),
            available = androidx.compose.ui.geometry.Offset.Zero,
            source = androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput
        )
        assertEquals(true, controller.isBarHidden)
        connection.onPostScroll(
            consumed = androidx.compose.ui.geometry.Offset(0f, dp(40f)),
            available = androidx.compose.ui.geometry.Offset.Zero,
            source = androidx.compose.ui.input.nestedscroll.NestedScrollSource.SideEffect
        )
        scope.launch {
            postFlingResult = connection.onPostFling(
                consumed = androidx.compose.ui.unit.Velocity(0f, 2400f),
                available = androidx.compose.ui.unit.Velocity.Zero
            )
        }
        composeRule.waitForIdle()
        assertEquals(androidx.compose.ui.unit.Velocity.Zero, postFlingResult)
        assertEquals(false, controller.isBarHidden)
        assertEquals(0f, controller.hideProgress.value, 0.01f)

        // Deliberate opposite scroll >= 6dp resets the partial accumulator
        connection.onPostScroll(
            consumed = androidx.compose.ui.geometry.Offset(0f, -dp(70f)),
            available = androidx.compose.ui.geometry.Offset.Zero,
            source = androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput
        )
        connection.onPostScroll(
            consumed = androidx.compose.ui.geometry.Offset(0f, dp(8f)),
            available = androidx.compose.ui.geometry.Offset.Zero,
            source = androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput
        )
        connection.onPostScroll(
            consumed = androidx.compose.ui.geometry.Offset(0f, -dp(40f)),
            available = androidx.compose.ui.geometry.Offset.Zero,
            source = androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput
        )
        assertEquals(false, controller.isBarHidden)

        // 5. Live sensitivity switch to HIGH (32dp) takes effect immediately
        sensitivityState = com.example.model.NavBarScrollSensitivity.HIGH
        composeRule.waitForIdle()
        connection.onPostScroll(
            consumed = androidx.compose.ui.geometry.Offset(0f, -dp(34f)),
            available = androidx.compose.ui.geometry.Offset.Zero,
            source = androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput
        )
        composeRule.waitForIdle()
        assertEquals(true, controller.isBarHidden)
        assertEquals(1f, controller.hideProgress.value, 0.01f)
    }

    @Test
    fun formatReadableStoragePathStripsPrimaryStoragePrefixCleanly() {
        assertEquals(
            "Pictures/Screenshots",
            com.example.ui.settings.formatReadableStoragePath("/storage/emulated/0/Pictures/Screenshots")
        )
        assertEquals(
            "Download",
            com.example.ui.settings.formatReadableStoragePath("/STORAGE/EMULATED/0/Download/")
        )
        assertEquals(
            "Internal Storage",
            com.example.ui.settings.formatReadableStoragePath("/storage/emulated/0")
        )
        assertEquals(
            "/storage/1A2B-3C4D/Videos",
            com.example.ui.settings.formatReadableStoragePath("/storage/1A2B-3C4D/Videos/")
        )
        assertEquals("", com.example.ui.settings.formatReadableStoragePath("   "))
    }

    @Test
    fun uiAndThemesHidesHeaderGlowAndAlignsNavigationAndVisualStylingTiles() {
        composeRule.setContent {
            MyApplicationTheme(globalSettings = com.example.model.NocturneGlobalSettings()) {
                val theme = LocalOnyxThemeState.current
                com.example.ui.settings.UiAndThemesSettingsSubScreen(
                    settings = com.example.model.NocturneGlobalSettings(),
                    accentColor = theme.accentColor,
                    onUpdate = {},
                    onOpenNavigationBar = {},
                    onOpenVisualStyling = {},
                    onOpenAppFont = {},
                    onOpenPerformanceEffects = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Scroll through the whole UI & Themes list and verify Header Glow is completely absent
        composeRule.onNodeWithTag("ui_themes_sub_screen")
            .performScrollToNode(hasTestTag("setting_navigation_bar_button"))
        composeRule.onNodeWithTag("setting_navigation_bar_button").assertExists()
        composeRule.onNodeWithTag("setting_visual_styling_button").assertExists()
        composeRule.onNodeWithText("Palette, glass surface & player controls", substring = false).assertExists()

        composeRule.onNodeWithTag("ui_themes_sub_screen")
            .performScrollToNode(hasTestTag("list_density_compact"))
        composeRule.onNodeWithTag("setting_top_atmospheric_glow", useUnmergedTree = true).assertDoesNotExist()
        assertEquals(0, composeRule.onAllNodesWithText("Header Glow", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("HEADER APPEARANCE", substring = false).fetchSemanticsNodes().size)
    }

    @Test
    fun unifiedSettingsDialogsRenderAcrossLightAndAmoledAndFormatFolderPaths() {
        var baseMode by mutableStateOf(AppBaseThemeMode.LIGHT)
        var appTheme by mutableStateOf(com.example.model.AppUiTheme.OBSIDIAN_WIREFRAME)
        var activeDialog by mutableStateOf("folders")
        var toggledBucketId: String? = null
        var dismissedCount = 0

        val sampleFolder = com.example.model.VideoFolder(
            bucketId = "b_screenshots",
            name = "Screenshots",
            path = "/storage/emulated/0/Pictures/Screenshots",
            videos = listOf(
                com.example.model.VideoItem(
                    id = 1L,
                    uri = android.net.Uri.parse("content://media/external/video/media/1"),
                    title = "Screen Recording",
                    displayName = "rec.mp4",
                    durationMs = 15_000L,
                    sizeBytes = 1_000_000L,
                    dateAddedSec = 100L,
                    dateModifiedSec = 100L,
                    width = 1080,
                    height = 2400,
                    frameRate = 60f,
                    bucketId = "b_screenshots",
                    bucketName = "Screenshots",
                    path = "/storage/emulated/0/Pictures/Screenshots/rec.mp4"
                )
            )
        )

        composeRule.setContent {
            val settings = com.example.model.NocturneGlobalSettings(
                baseThemeMode = baseMode,
                appUiTheme = appTheme,
                hiddenFolderPaths = setOf("/storage/emulated/0/Pictures/Screenshots")
            )
            MyApplicationTheme(globalSettings = settings) {
                val onyxTheme = LocalOnyxThemeState.current
                when (activeDialog) {
                    "folders" -> com.example.ui.settings.FolderWhitelistDialog(
                        folders = listOf(sampleFolder),
                        hiddenBucketIds = emptySet(),
                        onToggleFolder = { toggledBucketId = it },
                        onDismiss = { dismissedCount++ }
                    )
                    "extensions" -> com.example.ui.settings.FileExtensionsDialog(
                        enabledExtensions = com.example.model.NocturneGlobalSettings.DEFAULT_VIDEO_EXTENSIONS,
                        onToggleExtension = {},
                        onDismiss = { dismissedCount++ }
                    )
                    "controls_hub" -> com.example.ui.player.ControlsAndGesturesDialog(
                        config = com.example.model.GestureCustomizationConfig(),
                        onUpdateConfig = {},
                        onDismiss = { dismissedCount++ }
                    )
                    "sensitivity" -> com.example.ui.settings.GestureSensitivityDialog(
                        config = com.example.model.GestureCustomizationConfig(),
                        accentColor = onyxTheme.accentColor,
                        onUpdateConfig = {},
                        onDismiss = { dismissedCount++ }
                    )
                    "list_swipe" -> com.example.ui.settings.ListSwipeGesturesEditorDialog(
                        settings = settings,
                        discoveredFolders = listOf(sampleFolder),
                        accentColor = onyxTheme.accentColor,
                        onUpdate = {},
                        onOpenSwipeRightPicker = {},
                        onOpenSwipeLeftPicker = {},
                        onOpenFolderSwipeRightPicker = {},
                        onOpenFolderSwipeLeftPicker = {},
                        onUnhideFolder = { _, _ -> },
                        onUnhideAll = {},
                        onDismiss = { dismissedCount++ }
                    )
                }
            }
        }

        // 1. Folders dialog in Light + Wireframe theme strips "/storage/emulated/0/"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("folder_whitelist_dialog").assertExists()
        composeRule.onNodeWithText("Pictures/Screenshots", substring = true).assertExists()
        assertEquals(0, composeRule.onAllNodesWithText("/storage/emulated/0", substring = true).fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("folder_whitelist_row_b_screenshots").performClick()
        assertEquals("b_screenshots", toggledBucketId)
        composeRule.onNodeWithTag("folder_whitelist_done_button").performClick()
        assertEquals(1, dismissedCount)

        // 2. File Extensions dialog
        activeDialog = "extensions"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("file_extensions_dialog").assertExists()
        composeRule.onNodeWithTag("file_extensions_done_button").performClick()
        assertEquals(2, dismissedCount)

        // 3. Controls & Gestures Hub in Light and AMOLED + Backdrop Glass
        activeDialog = "controls_hub"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("controls_gestures_dialog").assertExists()
        composeRule.onNodeWithTag("controls_gestures_done_button").performClick()
        assertEquals(3, dismissedCount)

        baseMode = AppBaseThemeMode.AMOLED
        appTheme = com.example.model.AppUiTheme.MIDNIGHT_OBSIDIAN
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("controls_gestures_dialog").assertExists()

        // 4. Gesture Sensitivity dialog
        activeDialog = "sensitivity"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gesture_sensitivity_dialog").assertExists()
        composeRule.onNodeWithTag("gesture_sensitivity_close_button").performClick()
        assertEquals(4, dismissedCount)

        // 5. List Swipe Gestures dialog also formats Hidden Folders cleanly
        activeDialog = "list_swipe"
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("list_swipe_gestures_editor_dialog").assertExists()
        composeRule.onNodeWithText("Pictures/Screenshots", substring = true).assertExists()
        assertEquals(0, composeRule.onAllNodesWithText("/storage/emulated/0", substring = true).fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("list_swipe_editor_done_button").performClick()
        assertEquals(5, dismissedCount)
    }

    @Test
    fun barSizeSlidersAndButtonsAndOverlayControlsRespondOnFirstTouch() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("nocturne_prefs", android.content.Context.MODE_PRIVATE)
            .edit()
            .clear()
            .putString("onyx_nav_bar_mode_v1", com.example.model.NavigationBarMode.AUTO_HIDE.name)
            .commit()

        val viewModel = NocturneViewModel(app)
        try {
            viewModel.selectTab(com.example.model.BottomTab.SETTINGS)
            viewModel.openSettingsCategory(SettingsCategory.NAVIGATION_BAR)

            composeRule.setContent {
                val settings by viewModel.globalSettings.collectAsState()
                MyApplicationTheme(globalSettings = settings) {
                    com.example.ui.library.NocturneLibraryScreen(viewModel = viewModel)
                }
            }
            composeRule.waitForIdle()

            // First-tap opens the Bar Size menu inside the real OnyxOverlayTransition + NocturneLibraryScreen stack
            composeRule.onNodeWithTag("navigation_bar_settings_sub_screen", useUnmergedTree = true)
                .performScrollToNode(hasTestTag("nav_bar_size_row"))
            composeRule.onNodeWithTag("nav_bar_size_row", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("nav_bar_size_card", useUnmergedTree = true).assertExists()
            composeRule.onNodeWithTag("nav_bar_size_scrim", useUnmergedTree = true).assertExists()

            // All 3 Sliders MUST respond immediately on the very first touch drag
            composeRule.onNodeWithTag("nav_bar_size_height_slider", useUnmergedTree = true)
                .performTouchInput {
                    swipe(
                        start = center,
                        end = androidx.compose.ui.geometry.Offset(right * 0.9f, centerY)
                    )
                }
            composeRule.waitForIdle()
            assertEquals(
                "heightPercent did not increase: ${viewModel.navBarSizePreview.value}",
                true,
                viewModel.navBarSizePreview.value.heightPercent > 100
            )

            composeRule.onNodeWithTag("nav_bar_size_width_slider", useUnmergedTree = true)
                .performScrollTo()
                .performTouchInput {
                    swipe(
                        start = center,
                        end = androidx.compose.ui.geometry.Offset(right * 0.15f, centerY)
                    )
                }
            composeRule.waitForIdle()
            assertEquals(
                "maxWidthPercent did not decrease: ${viewModel.navBarSizePreview.value}",
                true,
                viewModel.navBarSizePreview.value.maxWidthPercent < 100
            )

            composeRule.onNodeWithTag("nav_bar_size_spacing_slider", useUnmergedTree = true)
                .performScrollTo()
                .performTouchInput {
                    swipe(
                        start = center,
                        end = androidx.compose.ui.geometry.Offset(right * 0.9f, centerY)
                    )
                }
            composeRule.waitForIdle()
            assertEquals(true, viewModel.navBarSizePreview.value.buttonSpacingDp > 8)

            // OK button saves live preview on first tap and immediately unmounts the Bar Size card
            val chosenHeight = viewModel.navBarSizePreview.value.heightPercent
            val chosenWidth = viewModel.navBarSizePreview.value.maxWidthPercent
            val chosenSpacing = viewModel.navBarSizePreview.value.buttonSpacingDp
            composeRule.onNodeWithTag("nav_bar_size_ok_button", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("nav_bar_size_card", useUnmergedTree = true).assertDoesNotExist()
            composeRule.onNodeWithTag("nav_bar_size_scrim", useUnmergedTree = true).assertDoesNotExist()
            assertEquals(chosenHeight, viewModel.globalSettings.value.navBarHeightPercent)
            assertEquals(chosenWidth, viewModel.globalSettings.value.navBarMaxWidthPercent)
            assertEquals(chosenSpacing, viewModel.globalSettings.value.navBarButtonSpacingDp)

            // Re-open, tap Reset -> defaults, verify blank card tap stays open, then tap exposed Scrim -> cancels without saving
            composeRule.onNodeWithTag("nav_bar_size_row", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("nav_bar_size_reset_button", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            assertEquals(100, viewModel.navBarSizePreview.value.heightPercent)
            composeRule.onNodeWithTag("nav_bar_size_card", useUnmergedTree = true)
                .performTouchInput {
                    click(androidx.compose.ui.geometry.Offset(centerX, 12f))
                }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("nav_bar_size_card", useUnmergedTree = true).assertExists()

            composeRule.onNodeWithTag("nav_bar_size_scrim", useUnmergedTree = true)
                .performTouchInput {
                    click(androidx.compose.ui.geometry.Offset(centerX, 6f))
                }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("nav_bar_size_card", useUnmergedTree = true).assertDoesNotExist()
            assertEquals(chosenHeight, viewModel.globalSettings.value.navBarHeightPercent)

            // Re-open and verify Cancel button dismisses on first tap
            composeRule.onNodeWithTag("nav_bar_size_row", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("nav_bar_size_cancel_button", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("nav_bar_size_card", useUnmergedTree = true).assertDoesNotExist()

            // Verify scrollable list inside Navigation Bar Settings responds on first touch drag
            // (swipeUp hides dock in Auto-Hide mode, swipeDown reveals it again cleanly)
            composeRule.onNodeWithTag("navigation_bar_settings_sub_screen", useUnmergedTree = true)
                .performTouchInput { swipeUp() }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("navigation_bar_settings_sub_screen", useUnmergedTree = true)
                .performTouchInput {
                    swipe(
                        start = androidx.compose.ui.geometry.Offset(centerX, centerY * 0.4f),
                        end = androidx.compose.ui.geometry.Offset(centerX, centerY * 1.4f)
                    )
                }
            composeRule.waitForIdle()

            // Bottom pill Home button responds on the very first tap once dock is revealed
            composeRule.onNodeWithTag("bottom_tab_home", useUnmergedTree = true).performClick()
            composeRule.waitForIdle()
            assertEquals(com.example.model.BottomTab.HOME, viewModel.activeTab.value)
        } finally {
            viewModel.playerEngine.release()
        }
    }
}

