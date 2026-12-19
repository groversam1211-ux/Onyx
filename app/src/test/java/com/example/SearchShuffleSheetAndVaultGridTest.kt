package com.example

import android.app.Application
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Velocity
import androidx.test.core.app.ApplicationProvider
import com.example.data.OnyxThumbnailLoader
import com.example.model.FolderLayoutStyles
import com.example.model.FolderViewMode
import com.example.model.LayoutMode
import com.example.model.NocturneGlobalSettings
import com.example.model.SortField
import com.example.model.SortOrder
import com.example.model.VideoItem
import com.example.model.ViewMode
import com.example.player.OnyxQueueShuffleTracker
import com.example.ui.NocturneViewModel
import com.example.ui.library.OnyxSortAndViewBottomSheet
import com.example.ui.library.createSortSheetScrollGuard
import com.example.ui.theme.LocalOnyxDockBottomClearance
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.vault.PrivateVaultScreen
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.compose.ui.unit.dp

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SearchShuffleSheetAndVaultGridTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun fakeVideo(
        id: Long,
        title: String,
        bucketId: String = "b1",
        path: String = "/storage/emulated/0/Movies/$title.mp4",
        uriString: String = "content://media/external/video/media/$id"
    ): VideoItem = VideoItem(
        id = id,
        uri = Uri.parse(uriString),
        title = title,
        displayName = "$title.mp4",
        durationMs = 60_000L,
        sizeBytes = 10_485_760L,
        dateAddedSec = 1_700_000_000L,
        dateModifiedSec = 1_700_000_000L,
        width = 1920,
        height = 1080,
        frameRate = 30f,
        bucketId = bucketId,
        bucketName = "Movies",
        path = path
    )

    @Test
    fun launchVideoPreservesExplicitSearchQueueAndIsolatesVaultItems() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = NocturneViewModel(app)
        val searchA = fakeVideo(id = 1L, title = "Search_A", bucketId = "b_search_a")
        val searchB = fakeVideo(id = 2L, title = "Search_B", bucketId = "b_search_b")
        val leakedVault = fakeVideo(
            id = 99L,
            title = "Secret_Vault",
            bucketId = "vault",
            path = "${app.filesDir.absolutePath}/.onyx_vault/secret.oxv",
            uriString = "file://${app.filesDir.absolutePath}/.onyx_vault/secret.oxv"
        )

        // Launching from Search preserves the exact filtered queue (and strips any leaked Vault item)
        viewModel.launchVideo(
            video = searchB,
            queue = listOf(searchA, leakedVault, searchB),
            preserveExplicitQueue = true
        )
        assertEquals(
            listOf(searchA.uri, searchB.uri),
            viewModel.playerEngine.playlistQueue.value.map { it.uri }
        )
        assertEquals(searchB.uri, viewModel.playerEngine.currentVideo.value?.uri)

        // Launching a 1-item Search result stays strictly on that 1 item
        viewModel.launchVideo(
            video = searchA,
            queue = listOf(searchA),
            preserveExplicitQueue = true
        )
        assertEquals(listOf(searchA.uri), viewModel.playerEngine.playlistQueue.value.map { it.uri })

        // Launching a Vault video strips any public library videos from the queue
        viewModel.launchVideo(
            video = leakedVault,
            queue = listOf(searchA, leakedVault, searchB),
            preserveExplicitQueue = true
        )
        assertEquals(listOf(leakedVault.uri), viewModel.playerEngine.playlistQueue.value.map { it.uri })
        assertTrue(viewModel.isPlayingFromVault.value)
    }

    @Test
    fun queueShuffleTrackerNeverRepeatsOrEscapesAndHandlesOneItemAndHistory() {
        val tracker = OnyxQueueShuffleTracker()
        val searchKeys = listOf("uri://a", "uri://b", "uri://c")

        // Start at index 1 (B)
        tracker.syncQueue(searchKeys, currentIdx = 1)
        val firstNext = tracker.nextShuffledIndex(searchKeys, currentIdx = 1, allowRefill = false) { 0 }
        assertEquals(0, firstNext) // A

        val secondNext = tracker.nextShuffledIndex(searchKeys, currentIdx = 0, allowRefill = false) { 0 }
        assertEquals(2, secondNext) // C (even though C is lastIndex, it must still play)

        // All items in Search queue played and Loop OFF -> returns null instead of repeating or escaping
        val endAutoAdvance = tracker.nextShuffledIndex(searchKeys, currentIdx = 2, allowRefill = false) { 0 }
        assertNull(endAutoAdvance)

        // Previous walks backwards through exact shuffle history (C -> A -> B)
        assertEquals(0, tracker.previousShuffledIndex(searchKeys, currentIdx = 2))
        assertEquals(1, tracker.previousShuffledIndex(searchKeys, currentIdx = 0))
        assertNull(tracker.previousShuffledIndex(searchKeys, currentIdx = 1))

        // Manual Next / Loop Folder refills pool excluding currentIdx so it never immediately repeats
        val trackerLoop = OnyxQueueShuffleTracker()
        trackerLoop.syncQueue(searchKeys, currentIdx = 1)
        val p1 = trackerLoop.nextShuffledIndex(searchKeys, currentIdx = 1, allowRefill = true) { 0 } // 0
        val p2 = trackerLoop.nextShuffledIndex(searchKeys, currentIdx = p1!!, allowRefill = true) { 0 } // 2
        val refilled = trackerLoop.nextShuffledIndex(searchKeys, currentIdx = p2!!, allowRefill = true) { 0 }
        assertTrue(refilled != p2)

        // 1-item Search result: auto-advance stops cleanly; Loop/refill stays on index 0
        val singleKey = listOf("uri://only")
        assertNull(tracker.nextShuffledIndex(singleKey, currentIdx = 0, allowRefill = false) { 0 })
        assertEquals(0, tracker.nextShuffledIndex(singleKey, currentIdx = 0, allowRefill = true) { 0 })
    }

    @Test
    fun sortSheetScrollGuardAllowsTopDownwardDismissAndAbsorbsScrollBackAndUpwardOverscroll() {
        var scrolledFromTop = false
        val guard = createSortSheetScrollGuard(isScrolledFromTop = { scrolledFromTop })

        // 1. At top: downward drag/fling passes straight through so ModalBottomSheet dismisses
        assertEquals(Offset.Zero, guard.onPreScroll(Offset(0f, 120f), NestedScrollSource.UserInput))
        assertEquals(
            Offset.Zero,
            guard.onPostScroll(Offset.Zero, Offset(15f, 340f), NestedScrollSource.UserInput)
        )
        assertEquals(
            Offset.Zero,
            guard.onPostScroll(Offset.Zero, Offset(15f, 0f), NestedScrollSource.UserInput)
        )
        assertEquals(Velocity.Zero, runBlocking { guard.onPreFling(Velocity(0f, 2400f)) })
        assertEquals(Velocity.Zero, runBlocking { guard.onPostFling(Velocity.Zero, Velocity(40f, 2400f)) })

        // 2. Always absorb unconsumed upward overscroll at bottom edge (zero sheet bounce)
        assertEquals(
            Offset(0f, -260f),
            guard.onPostScroll(Offset.Zero, Offset(10f, -260f), NestedScrollSource.UserInput)
        )
        assertEquals(
            Velocity(0f, -3200f),
            runBlocking { guard.onPostFling(Velocity.Zero, Velocity(25f, -3200f)) }
        )

        // 3. Started scrolled down: inner scroll returns to top, leftover downward overscroll/fling
        //    is absorbed cleanly even after scrollState hits 0, then resets on postFling.
        scrolledFromTop = true
        assertEquals(Offset.Zero, guard.onPreScroll(Offset(0f, 180f), NestedScrollSource.UserInput))
        scrolledFromTop = false // inner verticalScroll just reached 0 during this gesture
        assertEquals(
            Offset(0f, 340f),
            guard.onPostScroll(Offset.Zero, Offset(15f, 340f), NestedScrollSource.SideEffect)
        )
        val absorbedVel = runBlocking {
            guard.onPostFling(Velocity.Zero, Velocity(40f, 4500f))
        }
        assertEquals(Velocity(0f, 4500f), absorbedVel)

        // 4. Very next downward swipe starts at top -> immediately passes through to dismiss
        assertEquals(Offset.Zero, guard.onPreScroll(Offset(0f, 140f), NestedScrollSource.UserInput))
        assertEquals(
            Offset.Zero,
            guard.onPostScroll(Offset.Zero, Offset(0f, 280f), NestedScrollSource.UserInput)
        )
        assertEquals(
            Velocity.Zero,
            runBlocking { guard.onPostFling(Velocity.Zero, Velocity(0f, 2200f)) }
        )

        // 5. Slow drag back to top WITHOUT onPostFling -> next onPointerDown() at top resets cleanly
        scrolledFromTop = true
        guard.onPointerDown()
        scrolledFromTop = false
        assertEquals(
            Offset(0f, 120f),
            guard.onPostScroll(Offset.Zero, Offset(0f, 120f), NestedScrollSource.UserInput)
        )
        // Fresh touch down at scrollState.value == 0 immediately clears startedScrolledDown
        guard.onPointerDown()
        assertEquals(
            Offset.Zero,
            guard.onPostScroll(Offset.Zero, Offset(0f, 220f), NestedScrollSource.UserInput)
        )
        assertEquals(
            Velocity.Zero,
            runBlocking { guard.onPostFling(Velocity.Zero, Velocity(0f, 1900f)) }
        )
    }

    @Test
    fun foldersSortAndViewSheetDismissesOnBodySwipeDownAtTop() {
        var dismissCount = 0
        composeRule.setContent {
            MyApplicationTheme(globalSettings = NocturneGlobalSettings()) {
                OnyxSortAndViewBottomSheet(
                    currentViewMode = ViewMode.ALL_FOLDERS,
                    currentLayoutMode = LayoutMode.LIST,
                    currentFolderViewMode = FolderViewMode.CLEAN_LIST,
                    currentFolderLayoutStyles = FolderLayoutStyles(),
                    currentSortField = SortField.DATE,
                    currentSortOrder = SortOrder.NEWEST_FIRST,
                    globalSettings = NocturneGlobalSettings(),
                    isInsideFolder = false,
                    onApplyViewSort = { _, _, _, _ -> },
                    onUpdateMetadataSettings = {},
                    onDismiss = { dismissCount++ }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onyx_sort_view_sheet").assertIsDisplayed()

        composeRule.onNodeWithTag("onyx_sort_view_sheet_body").performTouchInput {
            swipeDown()
        }
        composeRule.waitForIdle()
        assertEquals(1, dismissCount)
    }

    @Test
    fun folderVideosSortAndViewSheetDismissesOnBodySwipeDownAtTop() {
        var dismissCount = 0
        composeRule.setContent {
            MyApplicationTheme(globalSettings = NocturneGlobalSettings()) {
                OnyxSortAndViewBottomSheet(
                    currentViewMode = ViewMode.ALL_FOLDERS,
                    currentLayoutMode = LayoutMode.LIST,
                    currentFolderViewMode = FolderViewMode.CLEAN_LIST,
                    currentFolderLayoutStyles = FolderLayoutStyles(),
                    currentSortField = SortField.DATE,
                    currentSortOrder = SortOrder.NEWEST_FIRST,
                    globalSettings = NocturneGlobalSettings(),
                    isInsideFolder = true,
                    onApplyViewSort = { _, _, _, _ -> },
                    onUpdateMetadataSettings = {},
                    onDismiss = { dismissCount++ }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onyx_sort_view_sheet").assertIsDisplayed()

        composeRule.onNodeWithTag("onyx_sort_view_sheet_body").performTouchInput {
            swipeDown()
        }
        composeRule.waitForIdle()
        assertEquals(1, dismissCount)
    }

    @Test
    fun sortAndViewSheetStaysOpenOnFastScrollUpAndClosesOnCloseButton() {
        var dismissCount = 0
        composeRule.setContent {
            MyApplicationTheme(globalSettings = NocturneGlobalSettings()) {
                OnyxSortAndViewBottomSheet(
                    currentViewMode = ViewMode.ALL_FOLDERS,
                    currentLayoutMode = LayoutMode.LIST,
                    currentFolderViewMode = FolderViewMode.CLEAN_LIST,
                    currentFolderLayoutStyles = FolderLayoutStyles(),
                    currentSortField = SortField.DATE,
                    currentSortOrder = SortOrder.NEWEST_FIRST,
                    globalSettings = NocturneGlobalSettings(),
                    isInsideFolder = false,
                    onApplyViewSort = { _, _, _, _ -> },
                    onUpdateMetadataSettings = {},
                    onDismiss = { dismissCount++ }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onyx_sort_view_sheet").assertIsDisplayed()

        // Scroll down inside the Sort & View body, then fling fast downward (scrolling back up past top)
        composeRule.onNodeWithTag("onyx_sort_view_sheet_body").performTouchInput {
            swipeUp()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onyx_sort_view_sheet_body").performTouchInput {
            swipeDown(durationMillis = 40)
        }
        composeRule.waitForIdle()

        // Must NOT have dismissed
        assertEquals(0, dismissCount)
        composeRule.onNodeWithTag("onyx_sort_view_sheet").assertIsDisplayed()

        // Intentional dismissal via X Close button works cleanly
        composeRule.onNodeWithContentDescription("Close").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissCount)
    }

    @Test
    fun vaultGridViewPersistsIndependentlyAndRendersRamOnlyGridWithMultiSelect() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = NocturneViewModel(app)
        viewModel.prefs.layoutMode = LayoutMode.LIST
        viewModel.setVaultGridView(false)

        val v1 = fakeVideo(
            id = 101L,
            title = "Locked_Clip_Alpha",
            bucketId = "vault",
            path = "${app.filesDir.absolutePath}/.onyx_vault/alpha.oxv",
            uriString = "file://${app.filesDir.absolutePath}/.onyx_vault/alpha.oxv"
        )
        val v2 = fakeVideo(
            id = 102L,
            title = "Locked_Clip_Beta",
            bucketId = "vault",
            path = "${app.filesDir.absolutePath}/.onyx_vault/beta.oxv",
            uriString = "file://${app.filesDir.absolutePath}/.onyx_vault/beta.oxv"
        )
        assertTrue(OnyxThumbnailLoader.isVaultVideo(v1))
        assertTrue(OnyxThumbnailLoader.isVaultVideo(v2))

        composeRule.setContent {
            val settings by viewModel.globalSettings.collectAsState()
            val vaultLayout by viewModel.vaultLayoutMode.collectAsState()
            MyApplicationTheme(globalSettings = settings) {
                CompositionLocalProvider(LocalOnyxDockBottomClearance provides 0.dp) {
                    PrivateVaultScreen(
                        isPinConfigured = true,
                        isVaultUnlocked = true,
                        hasRecoveryPhrase = false,
                        vaultVideos = listOf(v1, v2),
                        publicVideos = emptyList(),
                        onSetupOrChangePin = { _, _ -> },
                        onVerifyPin = { true },
                        onVerifyRecoveryPhrase = { true },
                        onLockVaultImmediately = {},
                        onPlayVaultVideo = { _, _ -> },
                        onRestoreVideoToPublic = {},
                        onLockPublicVideosInVault = {},
                        layoutMode = vaultLayout,
                        onCycleLayoutMode = { viewModel.cycleVaultLayoutMode() },
                        thumbnailContent = { video, modifier ->
                            Box(modifier = modifier)
                        }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // 1. Starts in Clean List View
        composeRule.onNodeWithTag("vault_videos_list").assertIsDisplayed()
        assertEquals(LayoutMode.LIST, viewModel.vaultLayoutMode.value)
        assertFalse(viewModel.isVaultGridView.value)

        // 2. Tap icon-only switcher -> Compact List View (persisted independently)
        composeRule.onNodeWithTag("vault_view_toggle_button").performClick()
        composeRule.waitForIdle()
        assertEquals(LayoutMode.COMPACT_LIST, viewModel.vaultLayoutMode.value)
        assertEquals(LayoutMode.COMPACT_LIST, viewModel.prefs.vaultLayoutMode)
        assertFalse(viewModel.isVaultGridView.value)
        assertEquals(LayoutMode.LIST, viewModel.layoutMode.value)
        composeRule.onNodeWithTag("vault_videos_compact_list").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_compact_item_101").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_compact_more_101").assertIsDisplayed()

        // 3. Tap icon-only switcher -> Cinema Grid View
        composeRule.onNodeWithTag("vault_view_toggle_button").performClick()
        composeRule.waitForIdle()
        assertEquals(LayoutMode.GRID, viewModel.vaultLayoutMode.value)
        assertTrue(viewModel.isVaultGridView.value)
        assertTrue(viewModel.prefs.isVaultGridView)
        assertEquals(LayoutMode.LIST, viewModel.layoutMode.value)
        assertEquals(LayoutMode.LIST, viewModel.prefs.layoutMode)

        composeRule.onNodeWithTag("vault_videos_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_grid_item_101").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_grid_item_102").assertIsDisplayed()

        // Long-press grid card triggers Vault multi-select batch action bar
        composeRule.onNodeWithTag("vault_grid_item_101").performTouchInput {
            longClick()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vault_multi_select_batch_bar").assertIsDisplayed()
    }
}
