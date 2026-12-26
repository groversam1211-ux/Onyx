package com.example.ui.library

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.core.app.ActivityCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import com.example.ui.components.OnyxAutoSizeText
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ripple
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.OnyxShareHelper
import com.example.locale.OnyxLocaleManager
import com.example.data.OnyxThumbnailLoader
import com.example.data.OnyxVaultHeaderLock
import com.example.data.VideoThumbnailCache
import com.example.model.BottomTab
import com.example.model.DecoderMode
import com.example.model.CleanListFolderStyle
import com.example.model.CompactListFolderStyle
import com.example.model.FolioFolderStyle
import com.example.model.FolderLayoutStyles
import com.example.model.FolderSwipeAction
import com.example.model.FolderViewMode
import com.example.model.GlassPocketsFolderStyle
import com.example.model.HistoryGroupsState
import com.example.model.LayoutMode
import com.example.model.LibrarySubScreen
import com.example.model.ListSwipeAction
import com.example.model.NavigationBarMode
import com.example.model.NocturneGlobalSettings
import com.example.model.SearchQuickFilterPill
import com.example.model.SearchResultsState
import com.example.model.SettingsCategory
import com.example.model.VideoFolder
import com.example.model.VideoItem
import com.example.model.ViewMode
import com.example.model.WatchStatus
import com.example.model.formatDuration
import com.example.model.formatFileSize
import com.example.model.resolveContextResumeTarget
import com.example.model.withUniqueLazyKeys
import com.example.ui.NocturneViewModel
import com.example.ui.components.LocalOnyxAutoHideScrollController
import com.example.ui.theme.AureoleKeepsakeNotebookDoodle
import com.example.ui.theme.AureoleLostSearchDoodle
import com.example.ui.theme.AureoleParchmentToast
import com.example.ui.theme.AureoleScarfMark
import com.example.ui.theme.AureoleScarfedWordmark
import com.example.ui.theme.AureoleShootingStarOverlay
import com.example.ui.theme.AureoleSleepyHistoryDoodle
import com.example.ui.theme.AureoleTrunkFabOverlay
import com.example.ui.theme.resolveAureoleExtraColors
import com.example.ui.components.OnyxAnimatedBadgeCheckbox
import com.example.ui.components.OnyxAnimatedInlineCheckbox
import com.example.ui.components.OnyxAutoHideScrollStateSync
import com.example.ui.components.OnyxBottomNavigationPill
import com.example.ui.components.OnyxMotion
import com.example.ui.components.OnyxOverlayTransition
import com.example.ui.components.OnyxSwipeAction
import com.example.ui.components.OnyxSwipeActionRow
import com.example.ui.components.OnyxSwipeActionTone
import com.example.ui.components.gestureThresholdDp
import com.example.ui.components.navIcon
import com.example.ui.components.onyxAutoHideGestureObserver
import com.example.ui.components.onyxDockClearanceAboveNavBarDp
import com.example.ui.components.onyxDockPillHeightDp
import com.example.ui.components.performSelectionToggleHaptic
import com.example.ui.components.OnyxPullToRefreshBox
import com.example.ui.components.OnyxReducedMotionSync
import com.example.ui.components.drawInsetRoundedSelectionBackdrop
import com.example.ui.components.rememberOnyxAutoHideScrollController
import com.example.ui.components.rememberOnyxLazyGridState
import com.example.ui.components.rememberOnyxLazyListState
import com.example.ui.components.rememberOnyxReducedMotion
import com.example.ui.components.rememberFolderSelectionProgress
import com.example.ui.components.rememberSelectionModeProgress
import com.example.ui.components.rememberSelectionProgress
import com.example.ui.components.rememberUnselectedDimAlpha
import com.example.ui.player.ControlsAndGesturesDialog
import com.example.ui.playlists.AddVideosToPlaylistDialog
import com.example.ui.playlists.VideoPlaylistsScreen
import com.example.ui.settings.NocturneSettingsScreen
import com.example.ui.settings.OnyxSettingsSearchOverlay
import com.example.ui.settings.SettingsSearchAction
import com.example.ui.settings.SettingsSearchResultSelection
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNocturneAccent
import com.example.ui.theme.LocalOnyxDockBottomClearance
import com.example.ui.theme.LocalOnyxHazeState
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OnyxActivePill
import com.example.ui.theme.OnyxBorder
import com.example.ui.theme.OnyxBottomBarSurface
import com.example.ui.theme.OnyxCapsuleSurface
import com.example.ui.theme.OnyxFabBorder
import com.example.ui.theme.OnyxFabSurface
import com.example.ui.theme.OnyxHairlineDivider
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.contrastContentColor
import com.example.ui.theme.onyxGlassSurface
import com.example.ui.theme.onyxPureGlassCanvasBackdrop
import com.example.ui.theme.resolveM3eAdaptiveFabColors
import com.example.ui.theme.resolveM3eFolderPastelPair
import com.example.ui.theme.resolveSolidFallbackBorderColor
import com.example.ui.theme.resolveSolidFallbackSurfaceColor
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.example.ui.toolkit.BackgroundMusicModeScreen
import com.example.ui.toolkit.MediaManagerScreen
import com.example.ui.toolkit.NetworkStreamHubScreen
import com.example.ui.update.OnyxUpdateNoticeDialog
import com.example.ui.vault.PrivateVaultScreen
import com.example.update.ENABLE_IN_APP_UPDATER
import java.util.Calendar
import kotlin.math.hypot
import kotlin.math.roundToInt

internal val LocalOnyxSubtitleTagLookup = androidx.compose.runtime.compositionLocalOf<(VideoItem) -> String?> {
    { null }
}

private class OnyxSubtitleTagRegistry {
    var showSubtitleTag by mutableStateOf(false)
    val embeddedTags = androidx.compose.runtime.mutableStateMapOf<String, String>()
    val manualTags = androidx.compose.runtime.mutableStateMapOf<String, String>()
    val folderSidecarMaps = androidx.compose.runtime.mutableStateMapOf<String, Map<String, String>>()

    fun resolve(video: VideoItem): String? {
        if (!showSubtitleTag) return null
        val videoUri = video.uriString
        manualTags[videoUri]?.let { return it }

        val videoPath = video.path
        val parentPath = if (videoPath.isNotBlank()) {
            val slashIdx = videoPath.lastIndexOf('/')
            if (slashIdx > 0) videoPath.substring(0, slashIdx) else ""
        } else {
            ""
        }
        if (parentPath.isNotEmpty()) {
            val sidecarMap = folderSidecarMaps[parentPath]
            if (!sidecarMap.isNullOrEmpty()) {
                val base = com.example.player.OnyxSubtitleTagResolver.videoBaseNameLower(videoPath)
                    ?: com.example.player.OnyxSubtitleTagResolver.videoBaseNameLower(video.displayName)
                if (base != null) {
                    sidecarMap[base]?.let { return it }
                }
            }
        }
        return embeddedTags[videoUri]
    }
}

private fun <K, V> syncSnapshotMap(
    target: androidx.compose.runtime.snapshots.SnapshotStateMap<K, V>,
    source: Map<K, V>
) {
    if (target.size != source.size) {
        val toRemove = target.keys.filter { it !in source }
        for (key in toRemove) {
            target.remove(key)
        }
    } else if (source.isEmpty()) {
        return
    } else {
        val toRemove = target.keys.filter { it !in source }
        for (key in toRemove) {
            target.remove(key)
        }
    }
    for ((k, v) in source) {
        if (target[k] != v) {
            target[k] = v
        }
    }
}

@Composable
private fun OnyxSubtitleTagRegistrySync(
    viewModel: NocturneViewModel,
    registry: OnyxSubtitleTagRegistry,
    showSubtitleTag: Boolean
) {
    val cachedEmbeddedSubtitleTags by viewModel.cachedEmbeddedSubtitleTags.collectAsState()
    val manualExternalSubtitleTags by viewModel.manualExternalSubtitleTags.collectAsState()
    val folderSidecarSubtitleMaps by viewModel.folderSidecarSubtitleMaps.collectAsState()

    SideEffect {
        registry.showSubtitleTag = showSubtitleTag
    }
    LaunchedEffect(cachedEmbeddedSubtitleTags) {
        syncSnapshotMap(registry.embeddedTags, cachedEmbeddedSubtitleTags)
    }
    LaunchedEffect(manualExternalSubtitleTags) {
        syncSnapshotMap(registry.manualTags, manualExternalSubtitleTags)
    }
    LaunchedEffect(folderSidecarSubtitleMaps) {
        syncSnapshotMap(registry.folderSidecarMaps, folderSidecarSubtitleMaps)
    }
}

private enum class AureoleScarfState {
    ON_LOGO,
    FALLING,
    ON_HOME_TAB
}

@Stable
private class AureoleScarfController {
    var state by mutableStateOf(AureoleScarfState.ON_LOGO)
    var tapCount by mutableIntStateOf(0)
    var originRootCenter by mutableStateOf<Offset?>(null)
    var homeTabRoofRootOffset by mutableStateOf<Offset?>(null)
    var whisperIndex by mutableIntStateOf(0)
    val onLogoRotationAnim = Animatable(0f)
    val onLogoOffsetYDpAnim = Animatable(0f)
    val onLogoTasselFlutterAnim = Animatable(0f)
    val fallProgressAnim = Animatable(0f)
    val settleBounceDpAnim = Animatable(0f)

    suspend fun resetSilently() {
        tapCount = 0
        state = AureoleScarfState.ON_LOGO
        onLogoRotationAnim.snapTo(0f)
        onLogoOffsetYDpAnim.snapTo(0f)
        onLogoTasselFlutterAnim.snapTo(0f)
        fallProgressAnim.snapTo(0f)
        settleBounceDpAnim.snapTo(0f)
    }
}

private val LocalAureoleScarfController = compositionLocalOf<AureoleScarfController?> { null }

@Composable
private fun OnyxIsolatedBottomDockPillHost(
    tabs: List<BottomTab>,
    activeTab: BottomTab,
    showLabels: Boolean,
    heightPercent: Int,
    maxWidthPercent: Int,
    buttonSpacingDp: Int,
    isInteractableState: State<Boolean>,
    blurEnabledState: State<Boolean>,
    onHomeTabRoofRootOffset: ((Offset) -> Unit)? = null,
    onSelectTab: (BottomTab) -> Unit
) {
    OnyxBottomNavigationPill(
        tabs = tabs,
        activeTab = activeTab,
        showLabels = showLabels,
        heightPercent = heightPercent,
        maxWidthPercent = maxWidthPercent,
        buttonSpacingDp = buttonSpacingDp,
        isInteractable = isInteractableState.value,
        blurEnabled = blurEnabledState.value,
        onHomeTabRoofRootOffset = onHomeTabRoofRootOffset,
        onSelectTab = onSelectTab
    )
}

@Composable
private fun OnyxIsolatedSnackbarHost(
    hostState: SnackbarHostState,
    isDockBlocked: Boolean,
    isDockInteractableState: State<Boolean>,
    fixedDockClearanceDp: Dp,
    modifier: Modifier = Modifier,
    snackbar: @Composable (SnackbarData) -> Unit
) {
    val bottomPad = if (!isDockBlocked && isDockInteractableState.value) {
        fixedDockClearanceDp + 2.dp
    } else {
        16.dp
    }
    SnackbarHost(
        hostState = hostState,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, bottom = bottomPad),
        snackbar = snackbar
    )
}

private fun libraryTabLabelRes(tab: BottomTab): Int = when (tab) {
    BottomTab.HOME -> R.string.tab_home
    BottomTab.HISTORY -> R.string.tab_history
    BottomTab.ALL_VIDEOS -> R.string.tab_all_videos
    BottomTab.PLAYLISTS -> R.string.tab_playlists
    BottomTab.FAVORITES -> R.string.tab_favorites
    BottomTab.SEARCH -> R.string.tab_search
    BottomTab.VAULT -> R.string.tab_vault
    BottomTab.SETTINGS -> R.string.tab_settings
}

@Composable
fun NocturneLibraryScreen(
    viewModel: NocturneViewModel
) {
    val context = LocalContext.current
    val localizedContext = remember(context) { OnyxLocaleManager.getLocalizedContext(context) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val rootTabSaveableStateHolder = rememberSaveableStateHolder()
    val overlayTabSaveableStateHolder = rememberSaveableStateHolder()
    val rootSettingsSaveableStateHolder = rememberSaveableStateHolder()
    val overlaySettingsSaveableStateHolder = rememberSaveableStateHolder()
    val settingsSuiteSaveableStateHolder = rememberSaveableStateHolder()
    val folderSaveableStateHolder = rememberSaveableStateHolder()

    val hasStoragePermission by viewModel.hasStoragePermission.collectAsState()
    val isPartialVideoAccess by viewModel.isPartialVideoAccess.collectAsState()
    val isExternalIntentSession by viewModel.isExternalIntentSession.collectAsState()
    val allVideos by viewModel.allVideos.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val selectedFolder by viewModel.selectedFolder.collectAsState()
    val activeTab by viewModel.activeTab.collectAsState()
    val activeSubScreen by viewModel.activeSubScreen.collectAsState()
    val snapVaultExitTransition by viewModel.snapVaultExitTransition.collectAsState()
    LaunchedEffect(snapVaultExitTransition) {
        if (snapVaultExitTransition) {
            androidx.compose.runtime.withFrameNanos { }
            androidx.compose.runtime.withFrameNanos { }
            viewModel.consumeSnapVaultExitTransition()
        }
    }
    val activeSettingsCategory by viewModel.activeSettingsCategory.collectAsState()
    val tabScrollToTopTick by viewModel.tabScrollToTopTick.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()
    val layoutMode by viewModel.layoutMode.collectAsState()
    val folderViewMode by viewModel.folderViewMode.collectAsState()
    val folderLayoutStyles by viewModel.folderLayoutStyles.collectAsState()
    val folderSortField by viewModel.folderSortField.collectAsState()
    val folderSortOrder by viewModel.folderSortOrder.collectAsState()
    val videoSortField by viewModel.videoSortField.collectAsState()
    val videoSortOrder by viewModel.videoSortOrder.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchQuickFilter by viewModel.searchQuickFilter.collectAsState()
    val historyGroups by viewModel.historyGroups.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val lastPlayedVideo by viewModel.lastPlayedVideo.collectAsState()
    val folderLastPlayedMap by viewModel.folderLastPlayedMap.collectAsState()
    val playlistLastPlayedMap by viewModel.playlistLastPlayedMap.collectAsState()
    val gestureConfig by viewModel.gestureConfig.collectAsState()
    val globalSettings by viewModel.globalSettings.collectAsState()
    val navBarSizePreview by viewModel.navBarSizePreview.collectAsState()
    val selectedVideoUris by viewModel.selectedVideoUris.collectAsState()
    val customPlaylists by viewModel.customPlaylists.collectAsState()
    val favoriteVideoUris by viewModel.favoriteVideoUris.collectAsState()
    val pinnedFolderIds by viewModel.pinnedFolders.collectAsState()
    val pinnedVideoUris by viewModel.pinnedVideos.collectAsState()
    val watchLaterVideoUris by viewModel.watchLaterVideoUris.collectAsState()
    val isVaultPinConfigured by viewModel.isVaultPinConfigured.collectAsState()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsState()
    val isVaultBiometricEnabled by viewModel.isVaultBiometricEnabled.collectAsState()
    val isVaultBiometricPromptDismissed by viewModel.isVaultBiometricPromptDismissed.collectAsState()
    val vaultBiometricNotice by viewModel.vaultBiometricNotice.collectAsState()
    val vaultVideos by viewModel.vaultVideos.collectAsState()
    val vaultLayoutMode by viewModel.vaultLayoutMode.collectAsState()
    val customStreamEntries by viewModel.customStreamEntries.collectAsState()
    val favoriteStreamUris by viewModel.favoriteStreamUris.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val isInitialScanComplete by viewModel.isInitialScanCompleteFlow.collectAsState()
    val hasCheckedPermissions by viewModel.hasCheckedPermissionsFlow.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val isBackgroundPlayEnabled by viewModel.isBackgroundPlayEnabled.collectAsState()
    val isInAppPipActive by viewModel.isInAppPipActive.collectAsState()
    val showManageStoragePermissionDialog by viewModel.showManageStoragePermissionDialog.collectAsState()
    val showVaultAllFilesAccessDialog by viewModel.showVaultAllFilesAccessDialog.collectAsState()
    val showHiddenFoldersPermissionDialog by viewModel.showHiddenFoldersPermissionDialog.collectAsState()
    val isPlayerFullScreenOpen by viewModel.isPlayerFullScreenOpen.collectAsState()
    val activeUpdateNotice by viewModel.activeUpdateNotice.collectAsState()
    val updateDownloadState by viewModel.updateDownloadState.collectAsState()

    val currentEngineVideo by viewModel.playerEngine.currentVideo.collectAsState()
    val isEnginePlaying by viewModel.playerEngine.isPlaying.collectAsState()
    val subtitleTagRegistry = remember { OnyxSubtitleTagRegistry() }
    OnyxSubtitleTagRegistrySync(
        viewModel = viewModel,
        registry = subtitleTagRegistry,
        showSubtitleTag = globalSettings.showSubtitleTag
    )
    val subtitleTagLookup: (VideoItem) -> String? = remember(subtitleTagRegistry) {
        { video: VideoItem -> subtitleTagRegistry.resolve(video) }
    }

    // Isolated state holder so toggling the top-right 3-dot overflow menu NEVER recomposes lists or root layout
    val topOverflowMenuState = remember { OnyxTopOverflowMenuState() }

    val sortSheetProgressController = remember { OnyxSortSheetProgressController() }
    var showAppThemeModal by remember { mutableStateOf(false) }
    var showUrlStreamModal by remember { mutableStateOf(false) }
    var showGesturesHubModal by remember { mutableStateOf(false) }
    var inspectedVideo by remember { mutableStateOf<VideoItem?>(null) }
    var videoToRename by remember { mutableStateOf<VideoItem?>(null) }
    var videosToDelete by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    val requestLockInVault: (Collection<String>) -> Unit = { uris ->
        if (uris.isNotEmpty()) {
            viewModel.moveVideosToPrivateVault(uris)
        }
    }
    var pendingPlaylistAddUris by remember { mutableStateOf<List<String>?>(null) }
    var folderForOptionsSheet by remember { mutableStateOf<VideoFolder?>(null) }
    var inspectedFolder by remember { mutableStateOf<VideoFolder?>(null) }
    var selectedFolderBucketIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var foldersToDelete by remember { mutableStateOf<List<VideoFolder>>(emptyList()) }
    var hasAutoPromptedPermission by remember { mutableStateOf(false) }
    var isLibraryPlaylistDetailOpen by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val showUndoSnackbar: (String, () -> Unit) -> Unit = remember(coroutineScope, snackbarHostState, localizedContext) {
        { message, onUndo ->
            coroutineScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val result = snackbarHostState.showSnackbar(
                    message = message,
                    actionLabel = localizedContext.getString(R.string.action_undo),
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) {
                    onUndo()
                }
            }
        }
    }
    val showInfoSnackbar: (String) -> Unit = remember(coroutineScope, snackbarHostState) {
        { message ->
            coroutineScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    message = message,
                    duration = SnackbarDuration.Short
                )
            }
        }
    }
    val toggleFavoriteWithSnackbar: (String) -> Unit = { uriStr ->
        val currentOrder = favoriteVideoUris.toList()
        val prevIndex = currentOrder.indexOf(uriStr)
        if (prevIndex >= 0) {
            viewModel.setFavoriteVideo(uriStr, isFavorite = false, showToast = false)
            showUndoSnackbar(localizedContext.getString(R.string.toast_removed_favorites)) {
                viewModel.setFavoriteVideo(uriStr, isFavorite = true, insertIndex = prevIndex, showToast = false)
            }
        } else {
            viewModel.setFavoriteVideo(uriStr, isFavorite = true, insertIndex = 0, showToast = false)
            val addedResId = if (globalSettings.appUiTheme == com.example.model.AppUiTheme.AUREOLE) {
                R.string.theme_aureole_toast_favorite
            } else {
                R.string.toast_added_favorites
            }
            showInfoSnackbar(localizedContext.getString(addedResId))
        }
    }

    val isMultiSelectActive = selectedVideoUris.isNotEmpty()
    val isFolderMultiSelectActive = activeTab == BottomTab.HOME &&
        selectedFolder == null &&
        viewMode != ViewMode.FILES &&
        selectedFolderBucketIds.isNotEmpty()
    val onyxTheme = LocalOnyxThemeState.current
    val accentColor = onyxTheme.accentColor
    val aureoleScarfController = remember { AureoleScarfController() }
    val aureoleReducedMotion = rememberOnyxReducedMotion()
    var libraryRootOriginInRoot by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(activeTab, selectedFolder, onyxTheme.isAureoleTheme) {
        if (activeTab != BottomTab.HOME || selectedFolder != null || !onyxTheme.isAureoleTheme) {
            if (aureoleScarfController.state != AureoleScarfState.ON_LOGO || aureoleScarfController.tapCount != 0) {
                aureoleScarfController.resetSilently()
            }
        }
    }

    LaunchedEffect(aureoleScarfController.state, onyxTheme.isAureoleTheme) {
        if (aureoleScarfController.state == AureoleScarfState.FALLING && onyxTheme.isAureoleTheme) {
            val enableMotion = !aureoleReducedMotion && onyxTheme.enableFolderEffects
            aureoleScarfController.fallProgressAnim.snapTo(0f)
            aureoleScarfController.settleBounceDpAnim.snapTo(0f)
            aureoleScarfController.fallProgressAnim.animateTo(
                targetValue = 1f,
                animationSpec = if (enableMotion) {
                    tween(durationMillis = 1150, easing = androidx.compose.animation.core.EaseInOutCubic)
                } else {
                    tween(durationMillis = 300, easing = FastOutSlowInEasing)
                }
            )
            aureoleScarfController.state = AureoleScarfState.ON_HOME_TAB
            if (enableMotion) {
                launch {
                    aureoleScarfController.settleBounceDpAnim.snapTo(-4.5f)
                    aureoleScarfController.settleBounceDpAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMediumLow)
                    )
                }
            }
            val whisperList = buildList {
                add(R.string.theme_aureole_scarf_toast_1)
                add(R.string.theme_aureole_scarf_toast_2)
                add(R.string.theme_aureole_scarf_toast_3)
                add(R.string.theme_aureole_scarf_toast_4)
                add(R.string.theme_aureole_scarf_toast_5)
                add(R.string.theme_aureole_scarf_toast_6)
                add(R.string.theme_aureole_scarf_toast_7)
                val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                when (hour) {
                    in 0..4 -> add(R.string.theme_aureole_whisper_late_night)
                    in 5..8 -> add(R.string.theme_aureole_whisper_morning)
                }
            }
            val msgRes = whisperList[aureoleScarfController.whisperIndex % whisperList.size]
            aureoleScarfController.whisperIndex += 1
            viewModel.playerEngine.showGlassToast(localizedContext.getString(msgRes))
        }
    }

    LaunchedEffect(activeSubScreen, activeTab, selectedFolder, activeSettingsCategory) {
        topOverflowMenuState.close()
        if (activeSubScreen != LibrarySubScreen.LIBRARY_HUB) {
            isLibraryPlaylistDetailOpen = false
        }
    }

    LaunchedEffect(activeTab, selectedFolder, viewMode) {
        if (activeTab != BottomTab.HOME || selectedFolder != null || viewMode == ViewMode.FILES) {
            if (selectedFolderBucketIds.isNotEmpty()) {
                selectedFolderBucketIds = emptySet()
            }
        }
    }

    LaunchedEffect(folders) {
        if (selectedFolderBucketIds.isNotEmpty()) {
            val validIds = folders.mapTo(mutableSetOf()) { it.bucketId }
            val pruned = selectedFolderBucketIds.intersect(validIds)
            if (pruned.size != selectedFolderBucketIds.size) {
                selectedFolderBucketIds = pruned
            }
        }
    }

    // IntentSender launcher for Android 10/11+ MediaStore delete/rename write requests
    val mediaStoreActionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) {
        viewModel.refreshLibrary()
    }

    val openAppPermissionSettings = {
        try {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    // Runtime permission launcher for READ_MEDIA_VIDEO (API 33+) / READ_EXTERNAL_STORAGE (API <= 32)
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        viewModel.recheckStoragePermission()
    }

    val launchRuntimeVideoPermission = {
        val primaryPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        viewModel.prefs.hasRequestedVideoPermissionOnce = true
        try {
            permissionLauncher.launch(arrayOf(primaryPermission))
        } catch (_: Exception) {
        }
    }

    val requestVideoPermission = {
        val primaryPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        val hostActivity = context as? Activity
        val isPermanentlyDenied = !hasStoragePermission &&
            viewModel.prefs.hasRequestedVideoPermissionOnce &&
            hostActivity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(hostActivity, primaryPermission)
        if (isPermanentlyDenied) {
            openAppPermissionSettings()
        } else {
            launchRuntimeVideoPermission()
        }
    }

    // Automatically request permission on startup if not yet granted (skipped for external ACTION_VIEW intents)
    LaunchedEffect(hasStoragePermission, isExternalIntentSession) {
        if (!hasStoragePermission && !hasAutoPromptedPermission && !isExternalIntentSession) {
            hasAutoPromptedPermission = true
            launchRuntimeVideoPermission()
        } else if (hasStoragePermission) {
            viewModel.checkUpfrontStoragePermissionsOnStartup()
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.handlePickedVideoUri(uri)
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.handlePickedVideoUri(uri)
        }
    }

    val activeBottomTabs = remember(globalSettings.bottomNavTabs) {
        BottomTab.sanitizeTabs(globalSettings.bottomNavTabs.map { it.name })
    }
    val rootTab = BottomTab.HOME
    val isSettingsInBottomBar = BottomTab.SETTINGS in activeBottomTabs
    val navBarMode = globalSettings.navBarMode
    val isHiddenNavMode = navBarMode == NavigationBarMode.HIDDEN
    val hiddenNavShortcutTabs = remember(activeBottomTabs, isHiddenNavMode) {
        if (isHiddenNavMode) activeBottomTabs.filter { it != BottomTab.HOME } else emptyList()
    }
    val promotedHomeShortcut = remember(
        isHiddenNavMode,
        globalSettings.pinFirstShortcutToHomeTopBar,
        hiddenNavShortcutTabs
    ) {
        if (isHiddenNavMode && globalSettings.pinFirstShortcutToHomeTopBar) {
            hiddenNavShortcutTabs.firstOrNull()
        } else {
            null
        }
    }
    val isAutoHideNavMode = navBarMode == NavigationBarMode.AUTO_HIDE
    val effectiveNavBarHeightPercent = if (navBarSizePreview.isOpen) {
        navBarSizePreview.heightPercent
    } else {
        globalSettings.navBarHeightPercent
    }
    val effectiveNavBarMaxWidthPercent = if (navBarSizePreview.isOpen) {
        navBarSizePreview.maxWidthPercent
    } else {
        globalSettings.navBarMaxWidthPercent
    }
    val effectiveNavBarButtonSpacingDp = if (navBarSizePreview.isOpen) {
        navBarSizePreview.buttonSpacingDp
    } else {
        globalSettings.navBarButtonSpacingDp
    }
    val fixedDockClearanceDp = onyxDockClearanceAboveNavBarDp(
        showLabels = globalSettings.navBarShowLabels,
        heightPercent = effectiveNavBarHeightPercent
    )
    var isSettingsSearchOpen by rememberSaveable { mutableStateOf(false) }
    var pendingSettingsSearchSelection by remember {
        mutableStateOf<SettingsSearchResultSelection?>(null)
    }
    var nextSettingsSearchToken by remember { mutableIntStateOf(0) }
    var isSettingsSearchDockHidden by remember { mutableStateOf(isSettingsSearchOpen) }
    val isSettingsScreenActive = activeSubScreen == LibrarySubScreen.SETTINGS_SUITE ||
        (activeSubScreen == LibrarySubScreen.NONE && activeTab == BottomTab.SETTINGS)

    LaunchedEffect(isSettingsSearchOpen) {
        if (isSettingsSearchOpen) {
            isSettingsSearchDockHidden = true
        } else {
            delay(170L)
            isSettingsSearchDockHidden = false
        }
    }

    LaunchedEffect(isSettingsScreenActive) {
        if (!isSettingsScreenActive && isSettingsSearchOpen) {
            isSettingsSearchOpen = false
        }
    }

    val homeFoldersScrollKey = remember(folderViewMode, folderLayoutStyles) {
        when (folderViewMode) {
            FolderViewMode.CLEAN_LIST -> "clean_list_${folderLayoutStyles.cleanList.name}"
            FolderViewMode.COMPACT_LIST -> "compact_list_${folderLayoutStyles.compactList.name}"
            FolderViewMode.GLASS_POCKETS -> "glass_pockets_${folderLayoutStyles.glassPockets.name}"
            FolderViewMode.FOLIO -> "folio_${folderLayoutStyles.folio.name}"
        }
    }
    val initialHomeFolderAnchor = remember(homeFoldersScrollKey) {
        viewModel.getHomeScrollAnchor(homeFoldersScrollKey)
    }
    val homeFoldersListState = key(homeFoldersScrollKey) {
        rememberOnyxLazyListState(
            initialFirstVisibleItemIndex = initialHomeFolderAnchor.firstVisibleItemIndex,
            initialFirstVisibleItemScrollOffset = initialHomeFolderAnchor.firstVisibleItemScrollOffset,
            prefetchItemCount = 3
        )
    }
    val homeFoldersGridState = key(homeFoldersScrollKey) {
        rememberOnyxLazyGridState(
            initialFirstVisibleItemIndex = initialHomeFolderAnchor.firstVisibleItemIndex,
            initialFirstVisibleItemScrollOffset = initialHomeFolderAnchor.firstVisibleItemScrollOffset,
            prefetchLineCount = 2
        )
    }
    val isHomeGridFolderMode = folderViewMode == FolderViewMode.GLASS_POCKETS ||
        folderViewMode == FolderViewMode.FOLIO ||
        (folderViewMode == FolderViewMode.CLEAN_LIST && folderLayoutStyles.cleanList == CleanListFolderStyle.SLEEVE)
    val latestFoldersNotEmpty by rememberUpdatedState(folders.isNotEmpty())
    val latestIsFolderMode by rememberUpdatedState(viewMode != ViewMode.FILES)
    LaunchedEffect(homeFoldersListState, homeFoldersGridState, homeFoldersScrollKey, isHomeGridFolderMode) {
        snapshotFlow {
            if (isHomeGridFolderMode) {
                Triple(
                    homeFoldersGridState.firstVisibleItemIndex,
                    homeFoldersGridState.firstVisibleItemScrollOffset,
                    homeFoldersGridState.layoutInfo.totalItemsCount
                )
            } else {
                Triple(
                    homeFoldersListState.firstVisibleItemIndex,
                    homeFoldersListState.firstVisibleItemScrollOffset,
                    homeFoldersListState.layoutInfo.totalItemsCount
                )
            }
        }
            .distinctUntilChanged()
            .collect { (idx, off, totalCount) ->
                if (latestIsFolderMode && latestFoldersNotEmpty && totalCount > 0) {
                    viewModel.saveHomeScrollAnchor(homeFoldersScrollKey, idx, off)
                }
            }
    }

    val autoHideController = rememberOnyxAutoHideScrollController(
        barMode = navBarMode,
        sensitivity = globalSettings.navBarScrollSensitivity,
        isForcedVisible = navBarSizePreview.isOpen
    )
    LaunchedEffect(
        activeTab,
        activeSubScreen,
        selectedFolder?.stableFolderKey,
        activeSettingsCategory,
        viewMode,
        folderViewMode,
        layoutMode,
        navBarMode,
        navBarSizePreview.isOpen
    ) {
        autoHideController.reveal()
    }
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            autoHideController.reveal()
        }
    }

    @OptIn(ExperimentalLayoutApi::class)
    val isImeVisible = WindowInsets.isImeVisible
    val hasFloatingGlassBottomBar = onyxTheme.glassStyle.hasFloatingGlassBottomBar || onyxTheme.isPureGlassActive
    val hazeState = remember { HazeState() }
    val navBarBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val usesStaticBottomColumnFrame = navBarMode == NavigationBarMode.FIXED && !hasFloatingGlassBottomBar
    val dockBottomClearance = if (navBarMode == NavigationBarMode.FIXED && hasFloatingGlassBottomBar) {
        fixedDockClearanceDp + navBarBottomInset
    } else {
        0.dp
    }

    val isDockBlocked = isHiddenNavMode ||
        isSettingsSearchDockHidden ||
        isImeVisible ||
        isMultiSelectActive ||
        isFolderMultiSelectActive
    val dockGateAnim = remember { androidx.compose.animation.core.Animatable(if (!isDockBlocked) 1f else 0f) }
    LaunchedEffect(isDockBlocked) {
        dockGateAnim.animateTo(
            targetValue = if (!isDockBlocked) 1f else 0f,
            animationSpec = spring(
                dampingRatio = 0.88f,
                stiffness = 520f
            )
        )
    }

    val isFabBlocked = isImeVisible ||
        isMultiSelectActive ||
        isFolderMultiSelectActive
    val fabGateAnim = remember { androidx.compose.animation.core.Animatable(if (!isFabBlocked) 1f else 0f) }
    LaunchedEffect(isFabBlocked) {
        fabGateAnim.animateTo(
            targetValue = if (!isFabBlocked) 1f else 0f,
            animationSpec = spring(
                dampingRatio = 0.88f,
                stiffness = 520f
            )
        )
    }

    var dockBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    val isDockInteractableState = remember(navBarMode, navBarSizePreview.isOpen) {
        derivedStateOf {
            val scrollVisible = navBarMode != NavigationBarMode.AUTO_HIDE ||
                navBarSizePreview.isOpen ||
                !autoHideController.isBarHidden
            scrollVisible && dockGateAnim.value > 0.6f
        }
    }
    val isDockBlurEnabledState = remember(navBarMode, navBarSizePreview.isOpen, onyxTheme.enableBackdropBlur) {
        derivedStateOf {
            onyxTheme.enableBackdropBlur && (
                navBarMode != NavigationBarMode.AUTO_HIDE ||
                    navBarSizePreview.isOpen ||
                    autoHideController.hideProgress.value < 0.999f
                )
        }
    }
    val autoHideGestureDensity = LocalDensity.current
    val autoHideGestureThresholdPx = with(autoHideGestureDensity) {
        globalSettings.navBarScrollSensitivity.gestureThresholdDp().dp.toPx()
    }
    val autoHideTouchSlopPx = LocalViewConfiguration.current.touchSlop
    val isAnyBlockingModalOpen = sortSheetProgressController.isOpen ||
        showAppThemeModal ||
        showUrlStreamModal ||
        showGesturesHubModal ||
        inspectedVideo != null ||
        videoToRename != null ||
        videosToDelete.isNotEmpty() ||
        pendingPlaylistAddUris != null ||
        folderForOptionsSheet != null ||
        inspectedFolder != null ||
        foldersToDelete.isNotEmpty()
    val isAutoHideGestureActive = isAutoHideNavMode &&
        !navBarSizePreview.isOpen &&
        !isDockBlocked &&
        !isSettingsSearchOpen &&
        !topOverflowMenuState.expanded &&
        !isAnyBlockingModalOpen

    val isFabInteractableState = remember(navBarMode, navBarSizePreview.isOpen) {
        derivedStateOf {
            val scrollVisible = navBarMode != NavigationBarMode.AUTO_HIDE ||
                navBarSizePreview.isOpen ||
                !autoHideController.isBarHidden
            scrollVisible && fabGateAnim.value > 0.6f
        }
    }

    CompositionLocalProvider(
        LocalOnyxHazeState provides if (onyxTheme.enableBackdropBlur && hasFloatingGlassBottomBar && !onyxTheme.isMaterialTonalSurfaceActive) hazeState else null,
        LocalOnyxDockBottomClearance provides dockBottomClearance,
        LocalOnyxAutoHideScrollController provides autoHideController,
        LocalAureoleScarfController provides aureoleScarfController
    ) {
    val sheetPushbackScrimMaxAlpha = if (onyxTheme.isLightTheme) 0.22f else 0.48f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                libraryRootOriginInRoot = coords.positionInRoot()
            }
            .background(onyxTheme.canvasBackgroundBrush)
            .onyxPureGlassCanvasBackdrop(onyxTheme)
            .testTag("nocturne_library_root")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = sortSheetProgressController.readProgress()
                    if (p > 0.005f) {
                        val s = androidx.compose.ui.util.lerp(1f, 0.96f, p)
                        scaleX = s
                        scaleY = s
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    } else {
                        scaleX = 1f
                        scaleY = 1f
                    }
                    translationY = 0f
                    clip = false
                }
        ) {
        // Scrollable content layer (sole Haze source when floating glass bottom bar is active;
        // exact theme canvasBackgroundBrush lives unscaled on the root Box so recession has zero seam)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (hasFloatingGlassBottomBar && onyxTheme.enableBackdropBlur && !onyxTheme.isMaterialTonalSurfaceActive) Modifier.hazeSource(state = hazeState) else Modifier
                )
        ) {
        // Structurally prevent any descendant inside hazeSource from ever attaching a circular hazeEffect
        CompositionLocalProvider(LocalOnyxHazeState provides null) {
        // Screen-layer FAB state (exact bottom clearance above floating bottom nav pill or system nav bar)
        val isPlayerOpen = isPlayerFullScreenOpen
        val canShowSettingsSearchFab = !isPlayerOpen &&
            !isInAppPipActive &&
            !isSettingsSearchOpen &&
            !navBarSizePreview.isOpen
        val fabBottomClearance = when {
            isHiddenNavMode -> 16.dp
            hasFloatingGlassBottomBar || isAutoHideNavMode -> fixedDockClearanceDp
            else -> 0.dp
        }
        val showHiddenFoldersForResume by viewModel.showHiddenFolders.collectAsState()
        val localCurrentEngineVideo = currentEngineVideo?.takeIf { video ->
            val uriStr = video.uri.toString()
            !video.isExternalIntent &&
                !video.isSampleStream &&
                !uriStr.startsWith("http://", ignoreCase = true) &&
                !uriStr.startsWith("https://", ignoreCase = true) &&
                !OnyxVaultHeaderLock.isVaultPath(uriStr) &&
                video.bucketId != "network_stream_transient" &&
                uriStr !in viewModel.lockedVaultUris.value &&
                (showHiddenFoldersForResume || !com.example.data.VideoLibraryScanner.isInsideDotFolderPath(video.path))
        }
        val effectiveLastPlayedVideo = localCurrentEngineVideo ?: lastPlayedVideo

        val renderScopedResumeFab: @Composable BoxScope.(VideoItem?, (() -> Unit)?) -> Unit = { overrideTarget, onClickOverride ->
            val resumeTarget = overrideTarget ?: effectiveLastPlayedVideo
            val canShowResumeFab = globalSettings.showFloatingResumeMiniBar &&
                resumeTarget != null &&
                !isPlayerOpen &&
                !isInAppPipActive
            if (canShowResumeFab && resumeTarget != null) {
                val fabDensity = LocalDensity.current
                val navBarInsetPx = with(fabDensity) { navBarBottomInset.toPx() }
                val fabBottomClearancePx = with(fabDensity) { fabBottomClearance.toPx() }
                val fabHideProgressState = autoHideController.hideProgress
                val isResumeMultiSelectHidden = isMultiSelectActive || isFolderMultiSelectActive
                val resumeReducedMotion = rememberOnyxReducedMotion()
                val resumeMultiSelectHideAnim = animateFloatAsState(
                    targetValue = if (isResumeMultiSelectHidden) 1f else 0f,
                    animationSpec = if (resumeReducedMotion) {
                        snap()
                    } else {
                        spring(dampingRatio = 0.80f, stiffness = 520f)
                    },
                    label = "resumeFabMultiSelectHide"
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .wrapContentSize()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(end = 16.dp, bottom = fabBottomClearance)
                        .graphicsLayer {
                            val scrollHideProgress = if (navBarMode == NavigationBarMode.AUTO_HIDE && !navBarSizePreview.isOpen) {
                                fabHideProgressState.value.coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            val imeHideProgress = if (isImeVisible) (1f - fabGateAnim.value).coerceIn(0f, 1f) else 0f
                            val slideHideProgress = maxOf(scrollHideProgress, imeHideProgress).coerceIn(0f, 1f)
                            val msHide = resumeMultiSelectHideAnim.value.coerceIn(0f, 1f)
                            val offScreenTravelPx = (size.height + fabBottomClearancePx + navBarInsetPx + 24.dp.toPx())
                                .coerceAtLeast(160.dp.toPx())
                            val baseScale = 1f - (0.12f * slideHideProgress)
                            val msScale = 1f - (0.22f * msHide)
                            alpha = ((1f - slideHideProgress) * (1f - msHide)).coerceIn(0f, 1f)
                            scaleX = baseScale * msScale
                            scaleY = baseScale * msScale
                            translationY = offScreenTravelPx * slideHideProgress
                        }
                ) {
                    OnyxLiveResumeFabHost(
                        viewModel = viewModel,
                        resumeTarget = resumeTarget,
                        localCurrentEngineVideo = localCurrentEngineVideo,
                        isInteractableState = isFabInteractableState,
                        isMultiSelectHidden = isResumeMultiSelectHidden,
                        onClickOverride = onClickOverride
                    )
                }
            }
        }

        val renderResumeFabOverlay: @Composable BoxScope.() -> Unit = {
            renderScopedResumeFab(null, null)
        }

        val renderSettingsSearchFabOverlay: @Composable BoxScope.() -> Unit = {
            if (canShowSettingsSearchFab && !isImeVisible) {
                val fabDensity = LocalDensity.current
                val navBarInsetPx = with(fabDensity) { navBarBottomInset.toPx() }
                val fabBottomClearancePx = with(fabDensity) { fabBottomClearance.toPx() }
                val fabHideProgressState = autoHideController.hideProgress
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .wrapContentSize()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(end = 16.dp, bottom = fabBottomClearance)
                        .graphicsLayer {
                            val scrollHideProgress = if (navBarMode == NavigationBarMode.AUTO_HIDE && !navBarSizePreview.isOpen) {
                                fabHideProgressState.value.coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            val gateHideProgress = (1f - fabGateAnim.value).coerceIn(0f, 1f)
                            val hideProgress = maxOf(scrollHideProgress, gateHideProgress).coerceIn(0f, 1f)
                            val offScreenTravelPx = (size.height + fabBottomClearancePx + navBarInsetPx + 24.dp.toPx())
                                .coerceAtLeast(160.dp.toPx())
                            val fabScale = 1f - (0.12f * hideProgress)
                            alpha = (1f - hideProgress).coerceIn(0f, 1f)
                            scaleX = fabScale
                            scaleY = fabScale
                            translationY = offScreenTravelPx * hideProgress
                        }
                ) {
                    OnyxFloatingSettingsSearchFab(
                        onClick = { isSettingsSearchOpen = true },
                        isInteractable = isFabInteractableState.value
                    )
                }
            }
        }

        // Reusable main library renderer so each screen owns its own opaque background, top header,
        // and floating action button — ensuring Predictive Back crossfades every pixel 1:1 with zero snap.
        val renderMainLibraryView: @Composable (displayTab: BottomTab, isRootSlot: Boolean) -> Unit =
            { displayTab, isRootSlot ->
                val tabManagesOwnStatusBars =
                    displayTab == BottomTab.HOME ||
                        displayTab == BottomTab.SETTINGS ||
                        displayTab == BottomTab.VAULT
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(onyxTheme.canvasBackgroundBrush)
                ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (tabManagesOwnStatusBars) Modifier
                            else Modifier.windowInsetsPadding(WindowInsets.statusBars)
                        )
                ) {
                    // Home owns "Onyx"/"← FolderName", Settings owns "Settings"/"← Category", Vault owns "← Vault".
                    val showTabTopHeaderBar = displayTab != BottomTab.HOME &&
                        displayTab != BottomTab.SETTINGS &&
                        displayTab != BottomTab.VAULT
                    if (showTabTopHeaderBar) {
                        OnyxCleanHeaderBar(
                            title = when (displayTab) {
                                BottomTab.HISTORY -> stringResource(R.string.screen_title_watch_history)
                                BottomTab.ALL_VIDEOS -> stringResource(R.string.tab_all_videos)
                                BottomTab.PLAYLISTS -> stringResource(R.string.tab_playlists)
                                BottomTab.FAVORITES -> stringResource(R.string.tab_favorites)
                                BottomTab.SEARCH -> stringResource(R.string.tab_search)
                                else -> "Onyx"
                            },
                            showBackArrow = isHiddenNavMode,
                            onBackClick = {
                                if (isHiddenNavMode) {
                                    viewModel.selectTab(BottomTab.HOME)
                                }
                            },
                            showSortAndViewAction = false,
                            onSortAndViewClick = { sortSheetProgressController.open() },
                            onMoreClick = { topOverflowMenuState.toggle() }
                        )
                    }

                    val isDisplayTabActive = activeSubScreen == LibrarySubScreen.NONE &&
                        activeTab == displayTab

                    val latestSelectedFolderIdsForCallback by rememberUpdatedState(selectedFolderBucketIds)
                    val stableToggleSelectFolder: (String) -> Unit = remember {
                        { bucketId ->
                            val current = latestSelectedFolderIdsForCallback
                            selectedFolderBucketIds = if (bucketId in current) {
                                current - bucketId
                            } else {
                                current + bucketId
                            }
                        }
                    }
                    val stableFolderLongClick: (VideoFolder) -> Unit = remember {
                        { folder ->
                            val current = latestSelectedFolderIdsForCallback
                            selectedFolderBucketIds = if (folder.bucketId in current) {
                                current - folder.bucketId
                            } else {
                                current + folder.bucketId
                            }
                        }
                    }
                    val stableCloseFolder: () -> Unit = remember(viewModel) {
                        { viewModel.openFolder(null) }
                    }
                    val stableSortAndViewClick: () -> Unit = remember(sortSheetProgressController) {
                        { sortSheetProgressController.open() }
                    }
                    val stableMoreClick: () -> Unit = remember(topOverflowMenuState) {
                        { topOverflowMenuState.toggle() }
                    }
                    val stablePullToRefresh: () -> Unit = remember(viewModel) {
                        { viewModel.refreshLibraryPullToRefresh() }
                    }
                    val stableOpenFolder: (VideoFolder) -> Unit = remember(viewModel) {
                        { folder -> viewModel.openFolder(folder) }
                    }
                    val stablePlayFolder: (VideoFolder) -> Unit = remember(viewModel) {
                        { folder ->
                            val queue = folder.videos
                            val startVideo = queue
                                .filter { it.lastPlayedTimestamp > 0L || it.lastPositionMs > 0L }
                                .maxByOrNull { it.lastPlayedTimestamp }
                                ?: queue.firstOrNull()
                            if (startVideo != null) {
                                viewModel.openLibraryVideoSafely(startVideo, queue)
                            }
                        }
                    }
                    val stableHideFolder: (VideoFolder) -> Unit = remember(viewModel, showUndoSnackbar, localizedContext) {
                        { folder ->
                            viewModel.hideFolder(folder)
                            showUndoSnackbar(localizedContext.getString(R.string.toast_folder_hidden, folder.name)) {
                                viewModel.unhideFolder(folder)
                            }
                        }
                    }
                    val stableMarkFolderWatched: (VideoFolder) -> Unit = remember(viewModel, coroutineScope, localizedContext) {
                        { folder ->
                            val toUpdate = folder.videos.filter { it.watchStatus != WatchStatus.WATCHED }
                            if (toUpdate.isEmpty()) {
                                viewModel.playerEngine.showGlassToast(
                                    localizedContext.getString(R.string.toast_folder_already_watched, folder.name)
                                )
                            } else {
                                coroutineScope.launch {
                                    withContext(Dispatchers.IO) {
                                        toUpdate.dropLast(1).forEach { v ->
                                            viewModel.prefs.setExplicitWatched(v.uri, true)
                                        }
                                    }
                                    viewModel.toggleVideoWatchedStatus(toUpdate.last())
                                    val countText = localizedContext.resources.getQuantityString(
                                        R.plurals.video_count,
                                        toUpdate.size,
                                        toUpdate.size
                                    )
                                    viewModel.playerEngine.showGlassToast(
                                        localizedContext.getString(
                                            R.string.toast_marked_folder_watched,
                                            countText,
                                            folder.name
                                        )
                                    )
                                }
                            }
                        }
                    }
                    val stableInspectFolder: (VideoFolder) -> Unit = remember {
                        { folder -> inspectedFolder = folder }
                    }
                    val stableOpenNetworkStream: () -> Unit = remember(viewModel) {
                        { viewModel.openSubScreen(LibrarySubScreen.NETWORK_STREAM_HUB) }
                    }
                    val renderTabBody: @Composable () -> Unit = {
                        when (displayTab) {
                            BottomTab.HOME -> {
                                val isFolderBackEnabled = activeSubScreen == LibrarySubScreen.NONE &&
                                    activeTab == BottomTab.HOME &&
                                    !isMultiSelectActive &&
                                    !isFolderMultiSelectActive &&
                                    !isSettingsSearchOpen
                                OnyxHomeTabContent(
                                    folderSaveableStateHolder = folderSaveableStateHolder,
                                    foldersListState = homeFoldersListState,
                                    foldersGridState = homeFoldersGridState,
                                    isFolderBackEnabled = isFolderBackEnabled,
                                    isHomeTabActive = isDisplayTabActive,
                                    isBlockedByOverlay = { topOverflowMenuState.expanded },
                                    onCloseFolder = stableCloseFolder,
                                    onSortAndViewClick = stableSortAndViewClick,
                                    onMoreClick = stableMoreClick,
                                    promotedShortcut = promotedHomeShortcut,
                                    onPromotedShortcutClick = {
                                        promotedHomeShortcut?.let { viewModel.onBottomTabClicked(it) }
                                    },
                                    resumeFabOverlay = renderResumeFabOverlay,
                                    folderResumeFabOverlay = { folder, folderVideos ->
                                        if (globalSettings.smartContextResume && folderVideos.isNotEmpty()) {
                                            val target = remember(folderVideos, folderLastPlayedMap, folder.bucketId) {
                                                resolveContextResumeTarget(folderVideos, folderLastPlayedMap[folder.bucketId])
                                            }
                                            if (target != null) {
                                                renderScopedResumeFab(target) {
                                                    viewModel.openLibraryVideoSafely(target, folderVideos)
                                                }
                                            }
                                        } else {
                                            renderResumeFabOverlay()
                                        }
                                    },
                                    hasCheckedPermissions = hasCheckedPermissions && viewModel.hasCheckedPermissions,
                                    hasStoragePermission = hasStoragePermission,
                                    isPartialVideoAccess = isPartialVideoAccess,
                                    isExternalIntentSession = isExternalIntentSession,
                                    isInitialScanComplete = isInitialScanComplete || viewModel.isInitialScanComplete,
                                    isScanning = isScanning,
                                    allVideos = allVideos,
                                    folders = folders,
                                    selectedFolder = selectedFolder,
                                    viewMode = viewMode,
                                    layoutMode = layoutMode,
                                    folderViewMode = folderViewMode,
                                    folderLayoutStyles = folderLayoutStyles,
                                    globalSettings = globalSettings,
                                    lastPlayedVideo = effectiveLastPlayedVideo,
                                    selectedVideoUris = selectedVideoUris,
                                    selectedFolderBucketIds = selectedFolderBucketIds,
                                    favoriteVideoUris = favoriteVideoUris,
                                    pinnedFolderIds = pinnedFolderIds,
                                    pinnedVideoUris = pinnedVideoUris,
                                    isRefreshing = isRefreshing,
                                    scrollToTopTick = if (tabScrollToTopTick.first == BottomTab.HOME) tabScrollToTopTick.second else 0,
                                    getHomeScrollAnchor = viewModel::getHomeScrollAnchor,
                                    onSaveHomeScrollAnchor = viewModel::saveHomeScrollAnchor,
                                    getFolderScrollAnchor = viewModel::getFolderScrollAnchor,
                                    onSaveFolderScrollAnchor = viewModel::saveFolderScrollAnchor,
                                    onPullToRefresh = stablePullToRefresh,
                                    onRequestPermission = requestVideoPermission,
                                    onManagePartialAccess = launchRuntimeVideoPermission,
                                    onOpenAppSettings = openAppPermissionSettings,
                                    onOpenFolder = stableOpenFolder,
                                    onToggleSelectFolder = stableToggleSelectFolder,
                                    onFolderLongClick = stableFolderLongClick,
                                    onPlayFolder = stablePlayFolder,
                                    onHideFolder = stableHideFolder,
                                    onMarkFolderWatched = stableMarkFolderWatched,
                                    onInspectFolder = stableInspectFolder,
                                    onPlayVideo = { video, queue ->
                                        viewModel.openLibraryVideoSafely(video, queue)
                                    },
                                    onToggleSelectVideo = { viewModel.toggleSelectVideo(it) },
                                    onToggleFavorite = toggleFavoriteWithSnackbar,
                                    onTogglePinVideo = { viewModel.togglePinVideos(listOf(it)) },
                                    onAddToPlaylist = { uriStr -> pendingPlaylistAddUris = listOf(uriStr) },
                                    onLockInVault = { uriStr -> requestLockInVault(listOf(uriStr)) },
                                    onToggleWatched = { viewModel.toggleVideoWatchedStatus(it) },
                                    onRenameVideo = { videoToRename = it },
                                    onDeleteVideo = { videosToDelete = listOf(it) },
                                    onInspectVideo = { inspectedVideo = it },
                                    onRefreshScan = stablePullToRefresh,
                                    onPickExternalVideo = {
                                        videoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    },
                                    onOpenNetworkStream = stableOpenNetworkStream
                                )
                            }

                            BottomTab.HISTORY -> {
                                OnyxHistoryTabContent(
                                    historyGroups = historyGroups,
                                    favoriteVideoUris = favoriteVideoUris,
                                    listSwipeGesturesEnabled = globalSettings.listSwipeGesturesEnabled &&
                                        globalSettings.swipeHistoryEnabled &&
                                        selectedVideoUris.isEmpty(),
                                    isScrollSyncEnabled = isDisplayTabActive,
                                    scrollToTopTick = if (tabScrollToTopTick.first == BottomTab.HISTORY) tabScrollToTopTick.second else 0,
                                    onPlayVideo = { video, queue ->
                                        viewModel.openLibraryVideoSafely(video, queue)
                                    },
                                    onPlayVideoFromStart = { video, queue ->
                                        viewModel.openLibraryVideoSafely(video, queue, startFromBeginning = true)
                                    },
                                    onToggleFavorite = { uriStr -> viewModel.toggleFavoriteVideo(uriStr) },
                                    onRemoveFromHistory = { video ->
                                        viewModel.removeVideoFromWatchHistory(video)
                                    },
                                    onSwipeRemoveFromHistory = { video ->
                                        val snapshot = viewModel.removeVideoFromWatchHistoryWithSnapshot(video)
                                        showUndoSnackbar(localizedContext.getString(R.string.history_removed_item, video.title)) {
                                            if (snapshot != null) {
                                                viewModel.restoreVideoWatchHistorySnapshot(snapshot)
                                            }
                                        }
                                    },
                                    onMoveToVault = { video ->
                                        viewModel.moveVideosToPrivateVault(listOf(video.uriString))
                                    },
                                    onInspectVideo = { inspectedVideo = it },
                                    onClearAllHistory = { viewModel.clearWatchHistory() }
                                )
                            }

                            BottomTab.SEARCH -> {
                                OnyxSearchTabContent(
                                    searchResults = searchResults,
                                    query = searchQuery,
                                    activePill = searchQuickFilter,
                                    globalSettings = globalSettings,
                                    lastPlayedVideo = effectiveLastPlayedVideo,
                                    selectedVideoUris = selectedVideoUris,
                                    favoriteVideoUris = favoriteVideoUris,
                                    pinnedFolderIds = pinnedFolderIds,
                                    pinnedVideoUris = pinnedVideoUris,
                                    isScrollSyncEnabled = isDisplayTabActive,
                                    scrollToTopTick = if (tabScrollToTopTick.first == BottomTab.SEARCH) tabScrollToTopTick.second else 0,
                                    onQueryChange = { viewModel.setSearchQuery(it) },
                                    onPillToggle = { viewModel.setSearchQuickFilter(it) },
                                    onOpenFolder = { folder ->
                                        viewModel.selectTab(BottomTab.HOME)
                                        viewModel.openFolder(folder)
                                    },
                                    onFolderLongClick = { folder -> folderForOptionsSheet = folder },
                                    onPlayVideo = { video, queue ->
                                        viewModel.openLibraryVideoSafely(
                                            video = video,
                                            queue = queue,
                                            preserveExplicitQueue = true
                                        )
                                    },
                                    onToggleSelectVideo = { viewModel.toggleSelectVideo(it) },
                                    onToggleFavorite = toggleFavoriteWithSnackbar,
                                    onTogglePinVideo = { viewModel.togglePinVideos(listOf(it)) },
                                    onAddToPlaylist = { uriStr -> pendingPlaylistAddUris = listOf(uriStr) },
                                    onLockInVault = { uriStr -> requestLockInVault(listOf(uriStr)) },
                                    onToggleWatched = { viewModel.toggleVideoWatchedStatus(it) },
                                    onRenameVideo = { videoToRename = it },
                                    onDeleteVideo = { videosToDelete = listOf(it) },
                                    onInspectVideo = { inspectedVideo = it }
                                )
                            }

                            BottomTab.SETTINGS -> {
                                NocturneSettingsScreen(
                                    viewModel = viewModel,
                                    onClose = { viewModel.selectTab(rootTab) },
                                    isEmbeddedTab = true,
                                    saveableStateHolder = if (isRootSlot) {
                                        rootSettingsSaveableStateHolder
                                    } else {
                                        overlaySettingsSaveableStateHolder
                                    },
                                    onOpenNetworkStream = {
                                        viewModel.openSubScreen(LibrarySubScreen.NETWORK_STREAM_HUB)
                                    },
                                    onOpenExternalFilePicker = {
                                        openDocumentLauncher.launch(arrayOf("video/*"))
                                    },
                                    onOpenVault = {
                                        viewModel.openSubScreen(LibrarySubScreen.PRIVATE_VAULT)
                                    },
                                    isSearchOpen = isSettingsSearchOpen,
                                    onDismissSearch = { isSettingsSearchOpen = false },
                                    pendingSearchSelection = pendingSettingsSearchSelection,
                                    onSearchSelectionConsumed = { token ->
                                        if (pendingSettingsSearchSelection?.token == token) {
                                            pendingSettingsSearchSelection = null
                                        }
                                    },
                                    isBlockedByOverlay = { topOverflowMenuState.expanded },
                                    embeddedRootHeader = {
                                        OnyxCleanHeaderBar(
                                            title = stringResource(R.string.tab_settings),
                                            showBackArrow = isHiddenNavMode,
                                            onBackClick = {
                                                if (isHiddenNavMode) {
                                                    viewModel.selectTab(BottomTab.HOME)
                                                }
                                            },
                                            showSortAndViewAction = false,
                                            showSearchAction = false,
                                            onSortAndViewClick = { sortSheetProgressController.open() },
                                            onMoreClick = { topOverflowMenuState.toggle() }
                                        )
                                    },
                                    rootFabOverlay = renderSettingsSearchFabOverlay
                                )
                            }

                            BottomTab.VAULT -> {
                                PrivateVaultScreen(
                                    isPinConfigured = isVaultPinConfigured,
                                    isVaultUnlocked = isVaultUnlocked,
                                    hasRecoveryPhrase = viewModel.prefs.hasVaultRecoveryPhrase,
                                    vaultVideos = vaultVideos,
                                    publicVideos = allVideos,
                                    onBackClick = {
                                        if (!isVaultUnlocked) {
                                            viewModel.exitVaultPinLockToHome()
                                        } else {
                                            viewModel.onExitVaultScreen()
                                        }
                                    },
                                    onSetupOrChangePin = { pin, recovery ->
                                        viewModel.setupOrUpdateVaultPin(pin, recovery)
                                    },
                                    onVerifyPin = { pin -> viewModel.attemptUnlockVaultWithPin(pin) },
                                    onVerifyRecoveryPhrase = { phrase -> viewModel.attemptUnlockVaultWithRecovery(phrase) },
                                    onLockVaultImmediately = { viewModel.lockVaultImmediately() },
                                    onPlayVaultVideo = { video, queue ->
                                        viewModel.openVideoInPlayer(video, queue, preserveExplicitQueue = true)
                                    },
                                    onRestoreVideoToPublic = { video ->
                                        viewModel.restoreVideosFromPrivateVault(listOf(video.uri.toString()))
                                    },
                                    onRestoreVideosToPublic = { list ->
                                        viewModel.restoreVideosFromPrivateVault(list.map { it.uri.toString() })
                                    },
                                    onDeleteVaultVideos = { list ->
                                        viewModel.deleteVideosFromPrivateVault(list)
                                    },
                                    onLockPublicVideosInVault = { uris ->
                                        requestLockInVault(uris)
                                    },
                                    listSwipeGesturesEnabled = globalSettings.listSwipeGesturesEnabled && globalSettings.swipeVaultEnabled,
                                    layoutMode = vaultLayoutMode,
                                    onCycleLayoutMode = { viewModel.cycleVaultLayoutMode() },
                                    thumbnailContent = { v, mod -> VideoAsyncThumbnail(v, mod, isVault = true) },
                                    isScrollSyncEnabled = isDisplayTabActive,
                                    isBiometricEnabled = isVaultBiometricEnabled,
                                    isBiometricPromptDismissed = isVaultBiometricPromptDismissed,
                                    biometricNotice = vaultBiometricNotice,
                                    onUnlockWithBiometrics = { viewModel.unlockVaultWithBiometrics() },
                                    onSetBiometricEnabled = { enabled -> viewModel.setVaultBiometricEnabled(enabled) },
                                    onDismissBiometricPrompt = { viewModel.dismissVaultBiometricOnboardingPrompt() },
                                    onBiometricKeyInvalidated = { viewModel.handleVaultBiometricKeyInvalidated() },
                                    onPostBiometricNotice = { msg -> viewModel.postVaultBiometricNotice(msg) },
                                    onClearBiometricNotice = { viewModel.clearVaultBiometricNotice() },
                                    isVaultDestinationActive = activeTab == BottomTab.VAULT && activeSubScreen == LibrarySubScreen.NONE
                                )
                            }

                            BottomTab.PLAYLISTS -> {
                                VideoPlaylistsScreen(
                                    allVideos = allVideos,
                                    customPlaylists = customPlaylists,
                                    favoriteUris = favoriteVideoUris,
                                    watchLaterUris = watchLaterVideoUris,
                                    onCreatePlaylist = { name, desc, uris ->
                                        viewModel.createPlaylist(name, desc, uris)
                                    },
                                    onRenamePlaylist = { id, name, desc ->
                                        viewModel.renamePlaylist(id, name, desc)
                                    },
                                    onDeletePlaylist = { id -> viewModel.deletePlaylist(id) },
                                    onAddVideosToPlaylist = { id, uris ->
                                        viewModel.addVideosToPlaylist(id, uris)
                                    },
                                    onRemoveVideoFromPlaylist = { id, uriStr ->
                                        viewModel.removeVideoFromPlaylist(id, uriStr)
                                    },
                                    onMoveVideoInPlaylist = { id, from, to ->
                                        viewModel.moveVideoInPlaylist(id, from, to)
                                    },
                                    onPlayQueue = { queue, shuffle, musicOnly ->
                                        viewModel.playPlaylistQueue(queue, shuffle = shuffle, musicOnly = musicOnly)
                                    },
                                    thumbnailContent = { v, mod -> VideoAsyncThumbnail(v, mod) },
                                    isScrollSyncEnabled = isDisplayTabActive
                                )
                            }

                            BottomTab.ALL_VIDEOS -> {
                                OnyxAllVideosTabContent(
                                    hasCheckedPermissions = hasCheckedPermissions && viewModel.hasCheckedPermissions,
                                    hasStoragePermission = hasStoragePermission,
                                    isExternalIntentSession = isExternalIntentSession,
                                    isInitialScanComplete = isInitialScanComplete || viewModel.isInitialScanComplete,
                                    isScanning = isScanning,
                                    allVideos = allVideos,
                                    layoutMode = layoutMode,
                                    globalSettings = globalSettings,
                                    lastPlayedVideo = effectiveLastPlayedVideo,
                                    selectedVideoUris = selectedVideoUris,
                                    favoriteVideoUris = favoriteVideoUris,
                                    pinnedVideoUris = pinnedVideoUris,
                                    isRefreshing = isRefreshing,
                                    isScrollSyncEnabled = isDisplayTabActive,
                                    scrollToTopTick = if (tabScrollToTopTick.first == BottomTab.ALL_VIDEOS) tabScrollToTopTick.second else 0,
                                    getScrollAnchor = viewModel::getHomeScrollAnchor,
                                    onSaveScrollAnchor = viewModel::saveHomeScrollAnchor,
                                    onPullToRefresh = { viewModel.refreshLibraryPullToRefresh() },
                                    onRequestPermission = requestVideoPermission,
                                    onOpenAppSettings = openAppPermissionSettings,
                                    onPlayVideo = { video -> viewModel.openLibraryVideoSafely(video, allVideos) },
                                    onToggleSelectVideo = { viewModel.toggleSelectVideo(it) },
                                    onToggleFavorite = toggleFavoriteWithSnackbar,
                                    onTogglePinVideo = { viewModel.togglePinVideos(listOf(it)) },
                                    onAddToPlaylist = { uriStr -> pendingPlaylistAddUris = listOf(uriStr) },
                                    onLockInVault = { uriStr -> requestLockInVault(listOf(uriStr)) },
                                    onToggleWatched = { viewModel.toggleVideoWatchedStatus(it) },
                                    onRenameVideo = { videoToRename = it },
                                    onDeleteVideo = { videosToDelete = listOf(it) },
                                    onInspectVideo = { inspectedVideo = it },
                                    onRefreshScan = { viewModel.refreshLibraryPullToRefresh() },
                                    onPickExternalVideo = {
                                        videoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    },
                                    onOpenNetworkStream = {
                                        viewModel.openSubScreen(LibrarySubScreen.NETWORK_STREAM_HUB)
                                    }
                                )
                            }

                            BottomTab.FAVORITES -> {
                                val favoriteVideos = remember(allVideos, favoriteVideoUris) {
                                    val byUri = allVideos.associateBy { it.uri.toString() }
                                    favoriteVideoUris.mapNotNull { byUri[it] }
                                }
                                OnyxFavoritesTabContent(
                                    favoriteVideos = favoriteVideos,
                                    layoutMode = layoutMode,
                                    globalSettings = globalSettings,
                                    lastPlayedVideo = effectiveLastPlayedVideo,
                                    selectedVideoUris = selectedVideoUris,
                                    favoriteVideoUris = favoriteVideoUris,
                                    pinnedVideoUris = pinnedVideoUris,
                                    isScrollSyncEnabled = isDisplayTabActive,
                                    scrollToTopTick = if (tabScrollToTopTick.first == BottomTab.FAVORITES) tabScrollToTopTick.second else 0,
                                    onPlayVideo = { video ->
                                        viewModel.openLibraryVideoSafely(video, favoriteVideos)
                                    },
                                    onToggleSelectVideo = { viewModel.toggleSelectVideo(it) },
                                    onToggleFavorite = toggleFavoriteWithSnackbar,
                                    onTogglePinVideo = { viewModel.togglePinVideos(listOf(it)) },
                                    onAddToPlaylist = { uriStr -> pendingPlaylistAddUris = listOf(uriStr) },
                                    onLockInVault = { uriStr -> requestLockInVault(listOf(uriStr)) },
                                    onToggleWatched = { viewModel.toggleVideoWatchedStatus(it) },
                                    onRenameVideo = { videoToRename = it },
                                    onDeleteVideo = { videosToDelete = listOf(it) },
                                    onInspectVideo = { inspectedVideo = it },
                                    onRefreshScan = { viewModel.refreshLibraryPullToRefresh() },
                                    onPickExternalVideo = {
                                        videoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    },
                                    onOpenNetworkStream = {
                                        viewModel.openSubScreen(LibrarySubScreen.NETWORK_STREAM_HUB)
                                    }
                                )
                            }
                        }
                    }

                    // Dynamic Bottom Navigation Tab Content (8 supported tabs) with persistent scroll state
                    val activeTabStateHolder = if (isRootSlot) {
                        rootTabSaveableStateHolder
                    } else {
                        overlayTabSaveableStateHolder
                    }
                    val tabStateKey = if (isRootSlot) {
                        "root_tab_${displayTab.name}"
                    } else {
                        "bottom_tab_${displayTab.name}"
                    }
                    activeTabStateHolder.SaveableStateProvider(key = tabStateKey) {
                        androidx.compose.runtime.CompositionLocalProvider(
                            LocalOnyxSubtitleTagLookup provides subtitleTagLookup
                        ) {
                            renderTabBody()
                        }
                    }
                }

                // Tabs that carry the Resume Play FAB own it inside their screen layer (Home owns it per folder/root layer)
                if (displayTab == BottomTab.HISTORY ||
                    displayTab == BottomTab.ALL_VIDEOS ||
                    displayTab == BottomTab.FAVORITES ||
                    displayTab == BottomTab.PLAYLISTS
                ) {
                    renderResumeFabOverlay()
                }
                }
            }

        val isSubScreenBackEnabled = !isMultiSelectActive &&
            !isFolderMultiSelectActive &&
            !isSettingsSearchOpen &&
            !(activeSubScreen == LibrarySubScreen.SETTINGS_SUITE && activeSettingsCategory != SettingsCategory.ROOT) &&
            !(activeSubScreen == LibrarySubScreen.LIBRARY_HUB && isLibraryPlaylistDetailOpen)

        val isSecondaryTabBackEnabled = activeSubScreen == LibrarySubScreen.NONE &&
            !isMultiSelectActive &&
            !isFolderMultiSelectActive &&
            !isSettingsSearchOpen &&
            !(activeTab == BottomTab.SETTINGS && activeSettingsCategory != SettingsCategory.ROOT)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .onyxAutoHideGestureObserver(
                    controller = autoHideController,
                    enabled = isAutoHideGestureActive,
                    thresholdPx = autoHideGestureThresholdPx,
                    touchSlopPx = autoHideTouchSlopPx,
                    shouldIgnoreDown = { position ->
                        !isHiddenNavMode &&
                            isDockInteractableState.value &&
                            dockBoundsInRoot.contains(position)
                    }
                )
                .then(
                    if (usesStaticBottomColumnFrame) Modifier.padding(bottom = fixedDockClearanceDp)
                    else Modifier
                )
        ) {
            // Single-Animatable unified overlay transition for Sub-Screens (Private Vault, Network Stream,
            // Settings Suite, etc.) over the live Main Library underneath — zero AnimatedContent, zero flash-back!
            OnyxOverlayTransition(
                targetOverlay = activeSubScreen.takeIf { it != LibrarySubScreen.NONE },
                onDismiss = {
                    if (activeSubScreen == LibrarySubScreen.PRIVATE_VAULT) {
                        if (!isVaultUnlocked) {
                            viewModel.exitVaultPinLockToHome()
                        } else {
                            viewModel.onExitVaultScreen()
                        }
                    } else {
                        viewModel.openSubScreen(LibrarySubScreen.NONE)
                    }
                },
                backEnabled = isSubScreenBackEnabled,
                snapTransition = snapVaultExitTransition,
                isBlockedByOverlay = { topOverflowMenuState.expanded },
                modifier = Modifier.fillMaxSize(),
                backgroundContent = {
                    // Single-Animatable unified overlay transition for Secondary Bottom Tabs (Settings, History,
                    // Search, Vault, etc.) over the stationary root tab (Home) underneath!
                    OnyxOverlayTransition(
                        targetOverlay = activeTab.takeIf { it != rootTab },
                        onDismiss = {
                            when {
                                activeTab == BottomTab.VAULT && !isVaultUnlocked -> {
                                    viewModel.exitVaultPinLockToHome()
                                }
                                activeTab == BottomTab.VAULT -> {
                                    viewModel.onExitVaultScreen()
                                }
                                else -> {
                                    viewModel.selectTab(rootTab)
                                }
                            }
                        },
                        backEnabled = isSecondaryTabBackEnabled,
                        snapTransition = snapVaultExitTransition,
                        isBlockedByOverlay = { topOverflowMenuState.expanded },
                        modifier = Modifier.fillMaxSize(),
                        backgroundContent = {
                            renderMainLibraryView(rootTab, true)
                        },
                        overlayContent = { secondaryTab ->
                            renderMainLibraryView(secondaryTab, false)
                        }
                    )
                },
                overlayContent = { targetSubScreen ->
                    val subScreenManagesOwnStatusBars =
                        targetSubScreen == LibrarySubScreen.PRIVATE_VAULT ||
                            targetSubScreen == LibrarySubScreen.LIBRARY_HUB ||
                            targetSubScreen == LibrarySubScreen.SETTINGS_SUITE
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(onyxTheme.canvasBackgroundBrush)
                            .then(
                                if (subScreenManagesOwnStatusBars) Modifier
                                else Modifier.windowInsetsPadding(WindowInsets.statusBars)
                            )
                    ) {
                        when (targetSubScreen) {
                            LibrarySubScreen.PRIVATE_VAULT -> {
                                PrivateVaultScreen(
                                    isPinConfigured = isVaultPinConfigured,
                                    isVaultUnlocked = isVaultUnlocked,
                                    hasRecoveryPhrase = viewModel.prefs.hasVaultRecoveryPhrase,
                                    vaultVideos = vaultVideos,
                                    publicVideos = allVideos,
                                    onBackClick = {
                                        if (!isVaultUnlocked) {
                                            viewModel.exitVaultPinLockToHome()
                                        } else {
                                            viewModel.onExitVaultScreen()
                                        }
                                    },
                                    onSetupOrChangePin = { pin, recovery ->
                                        viewModel.setupOrUpdateVaultPin(pin, recovery)
                                    },
                                    onVerifyPin = { pin -> viewModel.attemptUnlockVaultWithPin(pin) },
                                    onVerifyRecoveryPhrase = { phrase -> viewModel.attemptUnlockVaultWithRecovery(phrase) },
                                    onLockVaultImmediately = { viewModel.lockVaultImmediately() },
                                    onPlayVaultVideo = { video, queue ->
                                        viewModel.openVideoInPlayer(video, queue, preserveExplicitQueue = true)
                                    },
                                    onRestoreVideoToPublic = { video ->
                                        viewModel.restoreVideosFromPrivateVault(listOf(video.uri.toString()))
                                    },
                                    onRestoreVideosToPublic = { list ->
                                        viewModel.restoreVideosFromPrivateVault(list.map { it.uri.toString() })
                                    },
                                    onDeleteVaultVideos = { list ->
                                        viewModel.deleteVideosFromPrivateVault(list)
                                    },
                                    onLockPublicVideosInVault = { uris ->
                                        requestLockInVault(uris)
                                    },
                                    listSwipeGesturesEnabled = globalSettings.listSwipeGesturesEnabled && globalSettings.swipeVaultEnabled,
                                    layoutMode = vaultLayoutMode,
                                    onCycleLayoutMode = { viewModel.cycleVaultLayoutMode() },
                                    thumbnailContent = { v, mod -> VideoAsyncThumbnail(v, mod, isVault = true) },
                                    isScrollSyncEnabled = targetSubScreen == LibrarySubScreen.PRIVATE_VAULT,
                                    isBiometricEnabled = isVaultBiometricEnabled,
                                    isBiometricPromptDismissed = isVaultBiometricPromptDismissed,
                                    biometricNotice = vaultBiometricNotice,
                                    onUnlockWithBiometrics = { viewModel.unlockVaultWithBiometrics() },
                                    onSetBiometricEnabled = { enabled -> viewModel.setVaultBiometricEnabled(enabled) },
                                    onDismissBiometricPrompt = { viewModel.dismissVaultBiometricOnboardingPrompt() },
                                    onBiometricKeyInvalidated = { viewModel.handleVaultBiometricKeyInvalidated() },
                                    onPostBiometricNotice = { msg -> viewModel.postVaultBiometricNotice(msg) },
                                    onClearBiometricNotice = { viewModel.clearVaultBiometricNotice() },
                                    isVaultDestinationActive = activeSubScreen == LibrarySubScreen.PRIVATE_VAULT
                                )
                            }

                            LibrarySubScreen.LIBRARY_HUB -> {
                                OnyxLibraryScreen(
                                    allVideos = allVideos,
                                    favoriteVideoUris = favoriteVideoUris,
                                    customPlaylists = customPlaylists,
                                    globalSettings = globalSettings,
                                    lastPlayedVideo = effectiveLastPlayedVideo,
                                    onBackClick = { viewModel.openSubScreen(LibrarySubScreen.NONE) },
                                    onPlaylistDetailOpenChanged = { open -> isLibraryPlaylistDetailOpen = open },
                                    onPlayVideo = { video, queue ->
                                        viewModel.openLibraryVideoSafely(video, queue)
                                    },
                                    onPlayQueue = { queue, shuffle ->
                                        viewModel.playPlaylistQueue(queue, shuffle = shuffle, musicOnly = false)
                                    },
                                    onSetFavorite = { uriStr, isFav, insertIdx ->
                                        viewModel.setFavoriteVideo(uriStr, isFavorite = isFav, insertIndex = insertIdx, showToast = false)
                                    },
                                    onAddToPlaylist = { uriStr -> pendingPlaylistAddUris = listOf(uriStr) },
                                    onLockInVault = { uriStr -> requestLockInVault(listOf(uriStr)) },
                                    onToggleWatched = { viewModel.toggleVideoWatchedStatus(it) },
                                    onRenameVideo = { videoToRename = it },
                                    onDeleteVideo = { videosToDelete = listOf(it) },
                                    onInspectVideo = { inspectedVideo = it },
                                    onCreatePlaylist = { name -> viewModel.createPlaylist(name, "", emptyList()) },
                                    onRenamePlaylist = { id, newName -> viewModel.renamePlaylist(id, newName, "") },
                                    onDeletePlaylist = { id -> viewModel.deletePlaylist(id) },
                                    onAddVideosToPlaylist = { id, uris -> viewModel.addVideosToPlaylist(id, uris) },
                                    onRemoveVideoFromPlaylist = { id, uriStr -> viewModel.removeVideoFromPlaylist(id, uriStr) },
                                    onRestoreVideoToPlaylist = { id, uriStr, index ->
                                        viewModel.restoreVideoToPlaylist(id, uriStr, index)
                                    },
                                    onShowUndoSnackbar = showUndoSnackbar,
                                    onShowInfoSnackbar = showInfoSnackbar,
                                    isBlockedByOverlay = { topOverflowMenuState.expanded },
                                    playlistLastPlayedMap = playlistLastPlayedMap,
                                    onPlayPlaylistVideo = { playlistId, video, queue ->
                                        viewModel.openLibraryVideoSafely(
                                            video = video,
                                            queue = queue,
                                            preserveExplicitQueue = true,
                                            playlistContextId = playlistId
                                        )
                                    },
                                    onPlayPlaylistQueue = { playlistId, queue, shuffle ->
                                        viewModel.playPlaylistQueue(
                                            videos = queue,
                                            shuffle = shuffle,
                                            musicOnly = false,
                                            playlistId = playlistId
                                        )
                                    },
                                    playlistResumeFabOverlay = { playlistId, playlistVideos ->
                                        if (globalSettings.smartContextResume && playlistVideos.isNotEmpty()) {
                                            val target = remember(playlistVideos, playlistLastPlayedMap, playlistId) {
                                                resolveContextResumeTarget(playlistVideos, playlistLastPlayedMap[playlistId])
                                            }
                                            if (target != null) {
                                                val targetIdx = playlistVideos.indexOfFirst { it.uriString == target.uriString }.coerceAtLeast(0)
                                                renderScopedResumeFab(target) {
                                                    viewModel.playPlaylistQueue(
                                                        videos = playlistVideos,
                                                        shuffle = false,
                                                        musicOnly = false,
                                                        playlistId = playlistId,
                                                        startIndex = targetIdx
                                                    )
                                                }
                                            }
                                        } else {
                                            renderResumeFabOverlay()
                                        }
                                    }
                                )
                            }

                            LibrarySubScreen.VIDEO_PLAYLISTS -> {
                                OnyxCleanHeaderBar(
                                    title = stringResource(R.string.tab_playlists),
                                    showBackArrow = true,
                                    onBackClick = { viewModel.openSubScreen(LibrarySubScreen.NONE) },
                                    onSortAndViewClick = { sortSheetProgressController.open() },
                                    onMoreClick = { topOverflowMenuState.toggle() }
                                )
                                VideoPlaylistsScreen(
                                    allVideos = allVideos,
                                    customPlaylists = customPlaylists,
                                    favoriteUris = favoriteVideoUris,
                                    watchLaterUris = watchLaterVideoUris,
                                    onCreatePlaylist = { name, desc, uris ->
                                        viewModel.createPlaylist(name, desc, uris)
                                    },
                                    onRenamePlaylist = { id, name, desc ->
                                        viewModel.renamePlaylist(id, name, desc)
                                    },
                                    onDeletePlaylist = { id -> viewModel.deletePlaylist(id) },
                                    onAddVideosToPlaylist = { id, uris ->
                                        viewModel.addVideosToPlaylist(id, uris)
                                    },
                                    onRemoveVideoFromPlaylist = { id, uriStr ->
                                        viewModel.removeVideoFromPlaylist(id, uriStr)
                                    },
                                    onMoveVideoInPlaylist = { id, from, to ->
                                        viewModel.moveVideoInPlaylist(id, from, to)
                                    },
                                    onPlayQueue = { queue, shuffle, musicOnly ->
                                        viewModel.playPlaylistQueue(queue, shuffle = shuffle, musicOnly = musicOnly)
                                    },
                                    onPlayPlaylistQueue = { playlistId, queue, shuffle, musicOnly, startIndex ->
                                        viewModel.playPlaylistQueue(
                                            videos = queue,
                                            shuffle = shuffle,
                                            musicOnly = musicOnly,
                                            playlistId = playlistId,
                                            startIndex = startIndex
                                        )
                                    },
                                    playlistResumeFabOverlay = { playlistId, playlistVideos ->
                                        if (globalSettings.smartContextResume && playlistVideos.isNotEmpty()) {
                                            val target = remember(playlistVideos, playlistLastPlayedMap, playlistId) {
                                                resolveContextResumeTarget(playlistVideos, playlistLastPlayedMap[playlistId])
                                            }
                                            if (target != null) {
                                                val targetIdx = playlistVideos.indexOfFirst { it.uriString == target.uriString }.coerceAtLeast(0)
                                                renderScopedResumeFab(target) {
                                                    viewModel.playPlaylistQueue(
                                                        videos = playlistVideos,
                                                        shuffle = false,
                                                        musicOnly = false,
                                                        playlistId = playlistId,
                                                        startIndex = targetIdx
                                                    )
                                                }
                                            }
                                        } else {
                                            renderResumeFabOverlay()
                                        }
                                    },
                                    thumbnailContent = { v, mod -> VideoAsyncThumbnail(v, mod) },
                                    isScrollSyncEnabled = targetSubScreen == LibrarySubScreen.VIDEO_PLAYLISTS
                                )
                            }

                            LibrarySubScreen.MEDIA_MANAGER -> {
                                OnyxCleanHeaderBar(
                                    title = stringResource(R.string.screen_title_media_manager),
                                    showBackArrow = true,
                                    onBackClick = { viewModel.openSubScreen(LibrarySubScreen.NONE) },
                                    onSortAndViewClick = { sortSheetProgressController.open() },
                                    onMoreClick = { topOverflowMenuState.toggle() }
                                )
                                MediaManagerScreen(
                                    allVideos = allVideos,
                                    onPlayVideo = { video -> viewModel.openVideoInPlayer(video, allVideos) },
                                    onToggleWatched = { video -> viewModel.toggleVideoWatchedStatus(video) },
                                    onMoveToVault = { video ->
                                        viewModel.moveVideosToPrivateVault(listOf(video.uri.toString()))
                                    },
                                    thumbnailContent = { v, mod -> VideoAsyncThumbnail(v, mod) }
                                )
                            }

                            LibrarySubScreen.NETWORK_STREAM_HUB -> {
                                OnyxCleanHeaderBar(
                                    title = stringResource(R.string.screen_title_network_stream),
                                    showBackArrow = true,
                                    onBackClick = { viewModel.openSubScreen(LibrarySubScreen.NONE) },
                                    onSortAndViewClick = { sortSheetProgressController.open() },
                                    onMoreClick = { topOverflowMenuState.toggle() },
                                    showSortAndViewAction = false
                                )
                                NetworkStreamHubScreen(
                                    recentStreams = customStreamEntries,
                                    favoriteStreamUris = favoriteStreamUris,
                                    hwPlusNetworkDefault = globalSettings.hwPlusNetworkDefault,
                                    onToggleHwPlusNetworkDefault = { enabled ->
                                        viewModel.updateGlobalSettings { it.copy(hwPlusNetworkDefault = enabled) }
                                    },
                                    onPlayStream = { url, title, decoder, customHeaders ->
                                        viewModel.addAndPlayStreamUrl(
                                            url = url,
                                            customTitle = title,
                                            overrideDecoder = decoder,
                                            customHeaders = customHeaders
                                        )
                                    },
                                    onToggleFavoriteStream = { uriStr -> viewModel.toggleFavoriteStream(uriStr) },
                                    onRemoveStream = { uriStr -> viewModel.removeStreamFromHistory(uriStr) },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            LibrarySubScreen.MUSIC_MODE_QUEUE -> {
                                OnyxCleanHeaderBar(
                                    title = stringResource(R.string.screen_title_music_mode),
                                    showBackArrow = true,
                                    onBackClick = { viewModel.openSubScreen(LibrarySubScreen.NONE) },
                                    onSortAndViewClick = { sortSheetProgressController.open() },
                                    onMoreClick = { topOverflowMenuState.toggle() }
                                )
                                BackgroundMusicModeScreen(
                                    folders = folders,
                                    playlists = customPlaylists,
                                    allVideos = allVideos,
                                    isBackgroundPlayEnabled = isBackgroundPlayEnabled,
                                    onToggleBackgroundPlay = { viewModel.toggleBackgroundPlay() },
                                    onPlayAudioQueue = { queue ->
                                        viewModel.playPlaylistQueue(queue, shuffle = false, musicOnly = true)
                                    }
                                )
                            }

                            LibrarySubScreen.SETTINGS_SUITE -> {
                                NocturneSettingsScreen(
                                    viewModel = viewModel,
                                    onClose = { viewModel.openSubScreen(LibrarySubScreen.NONE) },
                                    isEmbeddedTab = false,
                                    saveableStateHolder = settingsSuiteSaveableStateHolder,
                                    onOpenNetworkStream = { viewModel.openSubScreen(LibrarySubScreen.NETWORK_STREAM_HUB) },
                                    onOpenExternalFilePicker = { openDocumentLauncher.launch(arrayOf("video/*")) },
                                    onOpenVault = { viewModel.openSubScreen(LibrarySubScreen.PRIVATE_VAULT) },
                                    isSearchOpen = isSettingsSearchOpen,
                                    onDismissSearch = { isSettingsSearchOpen = false },
                                    pendingSearchSelection = pendingSettingsSearchSelection,
                                    onSearchSelectionConsumed = { token ->
                                        if (pendingSettingsSearchSelection?.token == token) {
                                            pendingSettingsSearchSelection = null
                                        }
                                    },
                                    isBlockedByOverlay = { topOverflowMenuState.expanded },
                                    rootFabOverlay = renderSettingsSearchFabOverlay
                                )
                            }

                            LibrarySubScreen.SEARCH -> {
                                OnyxCleanHeaderBar(
                                    title = "Onyx",
                                    showBackArrow = true,
                                    onBackClick = { viewModel.openSubScreen(LibrarySubScreen.NONE) },
                                    onSortAndViewClick = { sortSheetProgressController.open() },
                                    onMoreClick = { topOverflowMenuState.toggle() }
                                )
                                OnyxSearchTabContent(
                                    searchResults = searchResults,
                                    query = searchQuery,
                                    activePill = searchQuickFilter,
                                    globalSettings = globalSettings,
                                    selectedVideoUris = selectedVideoUris,
                                    favoriteVideoUris = favoriteVideoUris,
                                    onQueryChange = { viewModel.setSearchQuery(it) },
                                    onPillToggle = { viewModel.setSearchQuickFilter(it) },
                                    onOpenFolder = { folder ->
                                        viewModel.selectTab(BottomTab.HOME)
                                        viewModel.openFolder(folder)
                                    },
                                    onFolderLongClick = { folder -> folderForOptionsSheet = folder },
                                    onPlayVideo = { video, queue ->
                                        viewModel.openLibraryVideoSafely(
                                            video = video,
                                            queue = queue,
                                            preserveExplicitQueue = true
                                        )
                                    },
                                    onToggleSelectVideo = { viewModel.toggleSelectVideo(it) },
                                    onToggleFavorite = toggleFavoriteWithSnackbar,
                                    onAddToPlaylist = { uriStr -> pendingPlaylistAddUris = listOf(uriStr) },
                                    onLockInVault = { uriStr -> requestLockInVault(listOf(uriStr)) },
                                    onToggleWatched = { viewModel.toggleVideoWatchedStatus(it) },
                                    onRenameVideo = { videoToRename = it },
                                    onDeleteVideo = { videosToDelete = listOf(it) },
                                    onInspectVideo = { inspectedVideo = it }
                                )
                            }

                            LibrarySubScreen.NONE -> Unit
                        }
                    }
                }
            )
        }
        }
        }

        // IN-APP PICTURE-IN-PICTURE (PiP) FLOATING MINI-WINDOW (Section 9)
        if (isInAppPipActive && currentEngineVideo != null) {
            OnyxInAppPipFloatingWindow(
                viewModel = viewModel,
                isPlaying = isEnginePlaying,
                onExpandToFullScreen = { viewModel.expandFromInAppPip() },
                onClosePip = { viewModel.closeInAppPip() },
                onPrevious = { viewModel.playerEngine.playPrevious() },
                onPlayPause = { viewModel.playerEngine.togglePlayPause() },
                onNext = { viewModel.playerEngine.playNext() },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 104.dp)
            )
        }

        // 3A. FLOATING BOTTOM NAVIGATION BAR — Independent sibling pinned at Alignment.BottomCenter
        // Hidden mode omits the bottom dock completely; Fixed & Auto-Hide animate purely on the GPU via graphicsLayer.
        if (!isHiddenNavMode) {
            val dockDensity = LocalDensity.current
            val navBarInsetPx = with(dockDensity) { navBarBottomInset.toPx() }
            val dockHideProgressState = autoHideController.hideProgress
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .wrapContentSize()
                    .onGloballyPositioned { coords ->
                        dockBoundsInRoot = coords.boundsInRoot()
                    }
                    .graphicsLayer {
                        val scrollHideProgress = if (navBarMode == NavigationBarMode.AUTO_HIDE && !navBarSizePreview.isOpen) {
                            dockHideProgressState.value.coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        val gateHideProgress = (1f - dockGateAnim.value).coerceIn(0f, 1f)
                        val hideProgress = maxOf(scrollHideProgress, gateHideProgress).coerceIn(0f, 1f)
                        val bottomMarginPx = 5.dp.toPx()
                        val offScreenTravelPx = (size.height + bottomMarginPx + navBarInsetPx + 24.dp.toPx())
                            .coerceAtLeast(160.dp.toPx())
                        translationY = offScreenTravelPx * hideProgress
                        val scale = 1f - (0.04f * hideProgress)
                        scaleX = scale
                        scaleY = scale
                        alpha = if (gateHideProgress > scrollHideProgress) {
                            (1f - gateHideProgress).coerceIn(0f, 1f)
                        } else {
                            (1f - (hideProgress * hideProgress * 0.65f)).coerceIn(0f, 1f)
                        }
                    }
                    .then(
                        if (hasFloatingGlassBottomBar) {
                            Modifier
                        } else {
                            val dockBottomColor = onyxTheme.appThemePalette.canvasGradientBottom
                            val dockFallbackBrush = remember(dockBottomColor) {
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        dockBottomColor.copy(alpha = 0.85f),
                                        dockBottomColor
                                    )
                                )
                            }
                            Modifier.background(dockFallbackBrush)
                        }
                    )
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 5.dp)
            ) {
                // Customizable 2–5 Tab Floating Bottom Navigation Pill (dynamic slot width + bouncing squircle)
                OnyxIsolatedBottomDockPillHost(
                    tabs = activeBottomTabs,
                    activeTab = activeTab,
                    showLabels = globalSettings.navBarShowLabels,
                    heightPercent = effectiveNavBarHeightPercent,
                    maxWidthPercent = effectiveNavBarMaxWidthPercent,
                    buttonSpacingDp = effectiveNavBarButtonSpacingDp,
                    isInteractableState = isDockInteractableState,
                    blurEnabledState = isDockBlurEnabledState,
                    onHomeTabRoofRootOffset = { roofOffset ->
                        aureoleScarfController.homeTabRoofRootOffset = roofOffset
                    },
                    onSelectTab = { tab ->
                        viewModel.onBottomTabClicked(tab)
                    }
                )
            }
        }

        OnyxSettingsSearchOverlay(
            isVisible = isSettingsSearchOpen,
            viewModel = viewModel,
            onDismiss = { isSettingsSearchOpen = false },
            onSelectItem = { item ->
                isSettingsSearchOpen = false
                when (item.action) {
                    SettingsSearchAction.OPEN_VAULT -> {
                        viewModel.openSubScreen(LibrarySubScreen.PRIVATE_VAULT)
                    }
                    SettingsSearchAction.NAVIGATE -> {
                        nextSettingsSearchToken += 1
                        pendingSettingsSearchSelection = SettingsSearchResultSelection(
                            id = item.id,
                            category = item.category,
                            dialog = item.dialog,
                            token = nextSettingsSearchToken
                        )
                    }
                }
            }
        )

        // 3B. Resume Play (▶) & Settings Search (🔍) FABs now live inside their respective
        // screen transition layers so they crossfade 1:1 with Home / Settings during Predictive Back.

        // 3B-3. THEMED FLOATING UNDO SNACKBAR (Hide Folder / Remove from History)
        OnyxIsolatedSnackbarHost(
            hostState = snackbarHostState,
            isDockBlocked = isDockBlocked,
            isDockInteractableState = isDockInteractableState,
            fixedDockClearanceDp = fixedDockClearanceDp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .zIndex(3f)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) { snackbarData ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .onyxGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        theme = onyxTheme,
                        useLiveBackdropBlur = false,
                        isModal = true
                    )
                    .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp)
                    .testTag("onyx_undo_snackbar")
            ) {
                Text(
                    text = snackbarData.visuals.message,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp)
                )
                snackbarData.visuals.actionLabel?.let { label ->
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (onyxTheme.isMaterialExpressive) onyxTheme.m3PrimaryContainer
                                else accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.16f else 0.20f)
                            )
                            .then(
                                if (onyxTheme.isMaterialExpressive) Modifier
                                else Modifier.border(0.9.dp, accentColor.copy(alpha = 0.6f), CircleShape)
                            )
                            .clickable { snackbarData.performAction() }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .testTag("onyx_undo_snackbar_action")
                    ) {
                        Text(
                            text = label,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = when {
                                onyxTheme.isMaterialExpressive -> onyxTheme.m3OnPrimaryContainer
                                onyxTheme.isLightTheme -> Color(0xFF14171F)
                                else -> accentColor
                            }
                        )
                    }
                }
            }
        }

        // 3C. MULTI-SELECT BATCH ACTION BAR — Independent sibling pinned at Alignment.BottomCenter.
        // Because the floating bottom dock hides during multi-select, drop cleanly to 16.dp above navigationBars.
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .zIndex(2f)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
        ) {
            val reducedMotion = rememberOnyxReducedMotion()
            AnimatedVisibility(
                visible = isMultiSelectActive,
                enter = OnyxMotion.selectionBarEnter(reducedMotion),
                exit = OnyxMotion.selectionBarExit(reducedMotion)
            ) {
                val contextVideos = remember(
                    activeTab,
                    selectedFolder,
                    allVideos,
                    favoriteVideoUris,
                    historyGroups,
                    searchResults
                ) {
                    when (activeTab) {
                        BottomTab.HOME -> selectedFolder?.videos ?: allVideos
                        BottomTab.ALL_VIDEOS -> allVideos
                        BottomTab.FAVORITES -> allVideos.filter { it.uriString in favoriteVideoUris }
                        BottomTab.HISTORY -> historyGroups.allHistoryVideos
                        BottomTab.SEARCH -> searchResults.filteredVideos
                        else -> selectedFolder?.videos ?: allVideos
                    }
                }
                val selectedItems = remember(contextVideos, allVideos, selectedVideoUris) {
                    if (selectedVideoUris.isEmpty()) {
                        emptyList()
                    } else {
                        val result = ArrayList<VideoItem>(selectedVideoUris.size)
                        val seen = HashSet<String>(selectedVideoUris.size * 2)
                        for (item in contextVideos) {
                            if (item.uriString in selectedVideoUris && seen.add(item.uriString)) {
                                result.add(item)
                            }
                        }
                        if (result.size < selectedVideoUris.size) {
                            for (item in allVideos) {
                                if (item.uriString in selectedVideoUris && seen.add(item.uriString)) {
                                    result.add(item)
                                }
                            }
                        }
                        result
                    }
                }
                val allSelected = remember(contextVideos, selectedVideoUris) {
                    contextVideos.isNotEmpty() &&
                        selectedVideoUris.size == contextVideos.size &&
                        contextVideos.all { it.uriString in selectedVideoUris }
                }
                val allSelectedAreFavorites = remember(selectedItems, favoriteVideoUris) {
                    selectedItems.isNotEmpty() &&
                        selectedItems.all { it.uriString in favoriteVideoUris }
                }
                val allSelectedPinned = remember(selectedVideoUris, pinnedVideoUris) {
                    selectedVideoUris.isNotEmpty() &&
                        selectedVideoUris.all { it in pinnedVideoUris }
                }
                val allSelectedWatched = remember(selectedItems) {
                    selectedItems.isNotEmpty() &&
                        selectedItems.all { it.watchStatus == WatchStatus.WATCHED }
                }

                MultiSelectBatchActionBar(
                    selectedCount = selectedVideoUris.size,
                    allSelected = allSelected,
                    allSelectedAreFavorites = allSelectedAreFavorites,
                    allSelectedPinned = allSelectedPinned,
                    allSelectedWatched = allSelectedWatched,
                    accentColor = accentColor,
                    onPlaySelected = { viewModel.batchPlaySelected(contextVideos) },
                    onAddToPlaylist = {
                        pendingPlaylistAddUris = selectedVideoUris.toList()
                    },
                    onToggleFavoriteSelected = {
                        viewModel.batchToggleFavoriteSelected(!allSelectedAreFavorites)
                    },
                    onTogglePinSelected = {
                        viewModel.togglePinVideos(selectedVideoUris.toList())
                        viewModel.clearMultiSelection()
                    },
                    onToggleWatchedSelected = {
                        viewModel.batchMarkSelectedWatched(!allSelectedWatched)
                    },
                    onShareSelected = {
                        if (selectedItems.isNotEmpty() && OnyxShareHelper.shareVideos(context, selectedItems)) {
                            viewModel.clearMultiSelection()
                        }
                    },
                    onRenameSelected = {
                        val singleTarget = selectedItems.firstOrNull()
                        if (singleTarget != null) {
                            videoToRename = singleTarget
                        }
                    },
                    onMoveToVault = {
                        if (selectedItems.isNotEmpty()) {
                            viewModel.moveVideosToPrivateVault(selectedItems.map { it.uri.toString() })
                        }
                    },
                    onDeleteSelected = {
                        if (selectedItems.isNotEmpty()) {
                            videosToDelete = selectedItems
                        }
                    },
                    onToggleSelectAll = {
                        if (allSelected) {
                            viewModel.clearMultiSelection()
                        } else {
                            viewModel.selectAllVideosInList(contextVideos)
                        }
                    },
                    onClearSelection = { viewModel.clearMultiSelection() }
                )
            }

            AnimatedVisibility(
                visible = isFolderMultiSelectActive && !isMultiSelectActive,
                enter = OnyxMotion.selectionBarEnter(reducedMotion),
                exit = OnyxMotion.selectionBarExit(reducedMotion)
            ) {
                val selectedFolders = remember(folders, selectedFolderBucketIds) {
                    folders.filter { it.bucketId in selectedFolderBucketIds }
                }
                val allFoldersSelected = remember(folders, selectedFolderBucketIds) {
                    folders.isNotEmpty() &&
                        selectedFolderBucketIds.size == folders.size &&
                        folders.all { it.bucketId in selectedFolderBucketIds }
                }
                val allSelectedFoldersWatched = remember(selectedFolders) {
                    var hasAny = false
                    var allWatched = true
                    for (folder in selectedFolders) {
                        for (video in folder.videos) {
                            hasAny = true
                            if (video.watchStatus != WatchStatus.WATCHED) {
                                allWatched = false
                                break
                            }
                        }
                        if (!allWatched) break
                    }
                    hasAny && allWatched
                }
                val allSelectedFoldersPinned = remember(selectedFolderBucketIds, pinnedFolderIds) {
                    selectedFolderBucketIds.isNotEmpty() &&
                        selectedFolderBucketIds.all { it in pinnedFolderIds }
                }

                FolderMultiSelectBatchActionBar(
                    selectedCount = selectedFolders.size,
                    allSelected = allFoldersSelected,
                    allSelectedWatched = allSelectedFoldersWatched,
                    allSelectedPinned = allSelectedFoldersPinned,
                    accentColor = accentColor,
                    onTogglePinSelected = {
                        viewModel.togglePinFolders(selectedFolderBucketIds.toList())
                        selectedFolderBucketIds = emptySet()
                    },
                    onPlaySelected = {
                        val queue = selectedFolders.flatMap { it.videos }.distinctBy { it.uri.toString() }
                        val startVideo = queue
                            .filter { it.lastPlayedTimestamp > 0L || it.lastPositionMs > 0L }
                            .maxByOrNull { it.lastPlayedTimestamp }
                            ?: queue.firstOrNull()
                        selectedFolderBucketIds = emptySet()
                        if (startVideo != null) {
                            viewModel.openLibraryVideoSafely(startVideo, queue)
                        }
                    },
                    onHideSelected = {
                        val targets = selectedFolders
                        selectedFolderBucketIds = emptySet()
                        targets.forEach { folder ->
                            if (folder.bucketId !in globalSettings.hiddenFolderBucketIds) {
                                viewModel.toggleFolderHidden(folder.bucketId)
                            }
                        }
                        if (targets.isNotEmpty()) {
                            val toastMsg = if (targets.size == 1) {
                                localizedContext.getString(R.string.toast_folder_hidden_settings_hint)
                            } else {
                                val folderCount = localizedContext.resources.getQuantityString(
                                    R.plurals.folder_count,
                                    targets.size,
                                    targets.size
                                )
                                localizedContext.getString(R.string.toast_folders_hidden_settings_hint, folderCount)
                            }
                            viewModel.playerEngine.showGlassToast(toastMsg)
                        }
                    },
                    onToggleWatchedSelected = {
                        val targets = selectedFolders
                        val targetWatched = !allSelectedFoldersWatched
                        val allVids = targets.flatMap { it.videos }.distinctBy { it.uri.toString() }
                        val toUpdate = allVids.filter { (it.watchStatus == WatchStatus.WATCHED) != targetWatched }
                        selectedFolderBucketIds = emptySet()
                        if (toUpdate.isNotEmpty()) {
                            coroutineScope.launch {
                                withContext(Dispatchers.IO) {
                                    toUpdate.dropLast(1).forEach { v ->
                                        viewModel.prefs.setExplicitWatched(v.uri, targetWatched)
                                    }
                                }
                                viewModel.toggleVideoWatchedStatus(toUpdate.last())
                                val countText = localizedContext.resources.getQuantityString(
                                    R.plurals.video_count,
                                    allVids.size,
                                    allVids.size
                                )
                                viewModel.playerEngine.showGlassToast(
                                    localizedContext.getString(
                                        if (targetWatched) R.string.toast_marked_videos_watched
                                        else R.string.toast_marked_videos_unwatched,
                                        countText
                                    )
                                )
                            }
                        }
                    },
                    onInspectSelected = {
                        val singleFolder = selectedFolders.singleOrNull()
                        if (singleFolder != null) {
                            inspectedFolder = singleFolder
                        }
                    },
                    onDeleteSelected = {
                        if (selectedFolders.isNotEmpty()) {
                            foldersToDelete = selectedFolders
                        }
                    },
                    onToggleSelectAll = {
                        selectedFolderBucketIds = if (allFoldersSelected) {
                            emptySet()
                        } else {
                            folders.mapTo(mutableSetOf()) { it.bucketId }
                        }
                    },
                    onClearSelection = { selectedFolderBucketIds = emptySet() }
                )
            }
        }

        // 4. ISOLATED TOAST HOST — Aureole parchment note clears dock & Resume FAB cleanly
        if (onyxTheme.isAureoleTheme) {
            val toastBottomClearance = when {
                isHiddenNavMode -> 86.dp
                hasFloatingGlassBottomBar || isAutoHideNavMode -> fixedDockClearanceDp + 68.dp
                else -> 78.dp
            }
            OnyxGlassToastHost(
                toastMessageFlow = viewModel.playerEngine.toastMessage,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(8f)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 16.dp, end = 16.dp, bottom = toastBottomClearance)
            )
        } else {
            OnyxGlassToastHost(
                toastMessageFlow = viewModel.playerEngine.toastMessage,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 72.dp)
            )
        }

        // 4B. NON-BLOCKING AUREOLE FALLING / LANDED SCARF OVERLAY (strictly touch-transparent)
        val scarfOrigin = aureoleScarfController.originRootCenter
        val scarfHomeRoof = aureoleScarfController.homeTabRoofRootOffset
        if (
            onyxTheme.isAureoleTheme &&
            !isPlayerFullScreenOpen &&
            !isHiddenNavMode &&
            activeTab == BottomTab.HOME &&
            selectedFolder == null &&
            aureoleScarfController.state != AureoleScarfState.ON_LOGO &&
            scarfOrigin != null &&
            scarfHomeRoof != null
        ) {
            val overlayDensity = LocalDensity.current
            val enableMotion = !aureoleReducedMotion && onyxTheme.enableFolderEffects
            val startLocal = scarfOrigin - libraryRootOriginInRoot
            val endLocal = Offset(
                x = scarfHomeRoof.x - libraryRootOriginInRoot.x,
                y = scarfHomeRoof.y - libraryRootOriginInRoot.y - with(overlayDensity) { 2.dp.toPx() }
            )
            val baseW = 30.dp
            val baseH = 21.dp
            val baseWPx = with(overlayDensity) { baseW.toPx() }
            val baseHPx = with(overlayDensity) { baseH.toPx() }
            val isFalling = aureoleScarfController.state == AureoleScarfState.FALLING
            val p = if (isFalling) aureoleScarfController.fallProgressAnim.value.coerceIn(0f, 1f) else 1f
            val pendulumAmpPx = with(overlayDensity) { 18.dp.toPx() }
            val damp = (1f - p)
            val driftX = if (isFalling && enableMotion) {
                pendulumAmpPx * kotlin.math.sin(p * 3.5 * kotlin.math.PI).toFloat() * damp
            } else {
                0f
            }
            val swayRot = if (isFalling && enableMotion) {
                15f * kotlin.math.cos(p * 3.5 * kotlin.math.PI).toFloat() * damp
            } else {
                0f
            }
            val fringeDrag = if (isFalling && enableMotion) {
                -14f * kotlin.math.sin(p * kotlin.math.PI).toFloat()
            } else {
                0f
            }
            val settlePx = with(overlayDensity) { aureoleScarfController.settleBounceDpAnim.value.dp.toPx() }
            val centerX = androidx.compose.ui.util.lerp(startLocal.x, endLocal.x, p) + driftX
            val centerY = androidx.compose.ui.util.lerp(startLocal.y, endLocal.y, p) + settlePx
            val scarfScale = androidx.compose.ui.util.lerp(1f, 0.72f, p)

            AureoleScarfMark(
                isLight = onyxTheme.isLightTheme,
                enableMotion = enableMotion,
                extraTasselSwayDeg = fringeDrag,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .zIndex(12f)
                    .offset {
                        IntOffset(
                            x = (centerX - baseWPx / 2f).let { kotlin.math.round(it).toInt() },
                            y = (centerY - baseHPx / 2f).let { kotlin.math.round(it).toInt() }
                        )
                    }
                    .graphicsLayer {
                        clip = false
                        scaleX = scarfScale
                        scaleY = scarfScale
                        rotationZ = swayRot
                    }
                    .width(baseW)
                    .height(baseH)
            )
        }
        }

        // Full-bleed edge-to-edge dim scrim across status bar, outer edges, and recessed content (below Sort & View sheet)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val p = sortSheetProgressController.readProgress()
                    if (p > 0.005f) {
                        drawRect(color = Color.Black.copy(alpha = sheetPushbackScrimMaxAlpha * p))
                    }
                }
        )

        // 5. SHEETS & DIALOGS
        SortAndViewSheetHost(
            viewModel = viewModel,
            controller = sortSheetProgressController
        )

        if (showAppThemeModal) {
            OnyxAppThemeDialog(
                currentSettings = globalSettings,
                onSelectBaseTheme = { baseMode ->
                    viewModel.updateGlobalSettings { it.copy(baseThemeMode = baseMode) }
                },
                onSelectAccent = { theme ->
                    viewModel.updateGlobalSettings { it.copy(accentTheme = theme) }
                },
                onSelectGlassStyle = { glass ->
                    viewModel.updateGlobalSettings { it.copy(hudGlassStyle = glass) }
                },
                onDismiss = { showAppThemeModal = false }
            )
        }

        if (showUrlStreamModal) {
            UrlStreamDialog(
                onPlayStream = { url, title ->
                    viewModel.addAndPlayStreamUrl(url, title)
                },
                onDismiss = { showUrlStreamModal = false }
            )
        }

        if (showManageStoragePermissionDialog) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { viewModel.dismissManageStoragePermissionDialog() }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF121216))
                        .border(1.dp, OnyxBorder, RoundedCornerShape(24.dp))
                        .padding(22.dp)
                ) {
                    Text(
                        text = stringResource(R.string.storage_full_access_title),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.storage_full_access_body),
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 13.sp,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { viewModel.dismissManageStoragePermissionDialog() }
                        ) {
                            Text(
                                text = stringResource(R.string.action_later),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Medium,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                viewModel.dismissManageStoragePermissionDialog()
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    try {
                                        val intent = Intent(
                                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                            Uri.parse("package:${context.packageName}")
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                        try {
                                            val fallbackIntent = Intent(
                                                Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION
                                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            context.startActivity(fallbackIntent)
                                        } catch (_: Exception) {
                                        }
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (onyxTheme.isMaterialExpressive) onyxTheme.m3Primary else accentColor,
                                contentColor = if (onyxTheme.isMaterialExpressive) onyxTheme.m3OnPrimary else Color.Black
                            ),
                            shape = if (onyxTheme.isMaterialExpressive) CircleShape else RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.action_grant_access),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }

        if (showVaultAllFilesAccessDialog) {
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { viewModel.dismissVaultAllFilesAccessDialog() }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF121216))
                        .border(1.dp, OnyxBorder, RoundedCornerShape(24.dp))
                        .padding(22.dp)
                        .testTag("vault_all_files_access_dialog")
                ) {
                    Text(
                        text = stringResource(R.string.storage_all_files_title),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.storage_all_files_vault_body),
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 13.sp,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { viewModel.dismissVaultAllFilesAccessDialog() },
                            modifier = Modifier.testTag("vault_all_files_cancel_button")
                        ) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Medium,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                viewModel.dismissVaultAllFilesAccessDialog()
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    try {
                                        val intent = Intent(
                                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                            Uri.parse("package:${context.packageName}")
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                        try {
                                            val fallbackIntent = Intent(
                                                Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION
                                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            context.startActivity(fallbackIntent)
                                        } catch (_: Exception) {
                                        }
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (onyxTheme.isMaterialExpressive) onyxTheme.m3Primary else accentColor,
                                contentColor = if (onyxTheme.isMaterialExpressive) onyxTheme.m3OnPrimary else Color.Black
                            ),
                            shape = if (onyxTheme.isMaterialExpressive) CircleShape else RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("vault_all_files_grant_button")
                        ) {
                            Text(
                                text = stringResource(R.string.action_grant_access),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }

        if (showHiddenFoldersPermissionDialog) {
            val dialogShape = RoundedCornerShape(24.dp)
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { viewModel.dismissHiddenFoldersPermissionDialog(clearPending = true) }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(dialogShape)
                        .background(onyxTheme.modalSurfaceColor)
                        .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, dialogShape)
                        .padding(22.dp)
                        .testTag("hidden_folders_all_files_access_dialog")
                ) {
                    Text(
                        text = stringResource(R.string.storage_all_files_title),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.storage_all_files_hidden_body),
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 13.sp,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { viewModel.dismissHiddenFoldersPermissionDialog(clearPending = true) },
                            modifier = Modifier.testTag("hidden_folders_all_files_cancel_button")
                        ) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Medium,
                                color = TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                viewModel.dismissHiddenFoldersPermissionDialog(clearPending = false)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    try {
                                        val intent = Intent(
                                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                            Uri.parse("package:${context.packageName}")
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                        try {
                                            val fallbackIntent = Intent(
                                                Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION
                                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            context.startActivity(fallbackIntent)
                                        } catch (_: Exception) {
                                        }
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (onyxTheme.isMaterialExpressive) onyxTheme.m3Primary else accentColor,
                                contentColor = if (onyxTheme.isMaterialExpressive) onyxTheme.m3OnPrimary else com.example.ui.theme.contrastContentColor(accentColor)
                            ),
                            shape = if (onyxTheme.isMaterialExpressive) CircleShape else RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("hidden_folders_all_files_grant_button")
                        ) {
                            Text(
                                text = stringResource(R.string.action_grant_access),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }

        if (showGesturesHubModal) {
            ControlsAndGesturesDialog(
                config = gestureConfig,
                onUpdateConfig = { viewModel.updateGestureConfig(it) },
                onDismiss = { showGesturesHubModal = false }
            )
        }

        val pendingUpdateNotice = activeUpdateNotice
        val isInPrivateVault = activeSubScreen == LibrarySubScreen.PRIVATE_VAULT ||
            (activeSubScreen == LibrarySubScreen.NONE && activeTab == BottomTab.VAULT)
        if (ENABLE_IN_APP_UPDATER &&
            pendingUpdateNotice != null &&
            !isPlayerFullScreenOpen &&
            !isInPrivateVault
        ) {
            OnyxUpdateNoticeDialog(
                manifest = pendingUpdateNotice,
                downloadState = updateDownloadState,
                onIgnore = { viewModel.ignoreActiveUpdateNotice() },
                onDismiss = { viewModel.dismissActiveUpdateNotice() },
                onStartDownload = { viewModel.startUpdateApkDownload() },
                onCancelDownload = { viewModel.cancelUpdateApkDownload() },
                onOpenActionUrl = { viewModel.openActiveNoticeActionUrl() },
                onOpenFallbackUrl = { url -> viewModel.openUpdateFallbackUrl(url) },
                onOpenInstallPermissionSettings = { viewModel.openInstallPermissionSettings() },
                onInstallNow = { viewModel.installDownloadedUpdateApk() },
                onRefreshInstallPermission = { viewModel.refreshInstallPermissionState() }
            )
        }

        if (inspectedVideo != null) {
            VideoFileInfoDialog(
                video = inspectedVideo!!,
                onDismiss = { inspectedVideo = null }
            )
        }

        if (folderForOptionsSheet != null) {
            val targetFolder = folderForOptionsSheet!!
            val allWatched = targetFolder.videos.isNotEmpty() &&
                targetFolder.videos.all { it.watchStatus == WatchStatus.WATCHED }
            val isFolderPinned = targetFolder.bucketId in pinnedFolderIds
            OnyxFolderOptionsBottomSheet(
                folder = targetFolder,
                allVideosWatched = allWatched,
                isPinned = isFolderPinned,
                onTogglePinFolder = {
                    folderForOptionsSheet = null
                    viewModel.togglePinFolders(listOf(targetFolder.bucketId))
                },
                onPlayFolder = {
                    folderForOptionsSheet = null
                    val queue = targetFolder.videos
                    val startVideo = queue
                        .filter { it.lastPlayedTimestamp > 0L || it.lastPositionMs > 0L }
                        .maxByOrNull { it.lastPlayedTimestamp }
                        ?: queue.firstOrNull()
                    if (startVideo != null) {
                        viewModel.openLibraryVideoSafely(startVideo, queue)
                    }
                },
                onHideFolder = {
                    folderForOptionsSheet = null
                    if (targetFolder.bucketId !in globalSettings.hiddenFolderBucketIds) {
                        viewModel.toggleFolderHidden(targetFolder.bucketId)
                    }
                    viewModel.playerEngine.showGlassToast(
                        localizedContext.getString(R.string.toast_folder_hidden_settings_hint)
                    )
                },
                onToggleMarkAllWatched = {
                    folderForOptionsSheet = null
                    val targetWatched = !allWatched
                    val toUpdate = targetFolder.videos.filter {
                        (it.watchStatus == WatchStatus.WATCHED) != targetWatched
                    }
                    if (toUpdate.isNotEmpty()) {
                        coroutineScope.launch {
                            withContext(Dispatchers.IO) {
                                toUpdate.dropLast(1).forEach { v ->
                                    viewModel.prefs.setExplicitWatched(v.uri, targetWatched)
                                }
                            }
                            viewModel.toggleVideoWatchedStatus(toUpdate.last())
                            val countText = localizedContext.resources.getQuantityString(
                                R.plurals.video_count,
                                targetFolder.videoCount,
                                targetFolder.videoCount
                            )
                            viewModel.playerEngine.showGlassToast(
                                localizedContext.getString(
                                    if (targetWatched) R.string.toast_marked_videos_watched
                                    else R.string.toast_marked_videos_unwatched,
                                    countText
                                )
                            )
                        }
                    }
                },
                onFolderInfo = {
                    folderForOptionsSheet = null
                    inspectedFolder = targetFolder
                },
                onDeleteFolder = {
                    folderForOptionsSheet = null
                    foldersToDelete = listOf(targetFolder)
                },
                onDismiss = { folderForOptionsSheet = null }
            )
        }

        if (inspectedFolder != null) {
            OnyxFolderPropertiesDialog(
                folder = inspectedFolder!!,
                onDismiss = { inspectedFolder = null }
            )
        }

        if (videoToRename != null) {
            val target = videoToRename!!
            RenameVideoDialog(
                video = target,
                onRename = { newTitle ->
                    viewModel.renameVideo(
                        video = target,
                        newTitle = newTitle,
                        onNeedIntentSender = { sender ->
                            try {
                                mediaStoreActionLauncher.launch(IntentSenderRequest.Builder(sender).build())
                            } catch (_: Exception) {
                            }
                        }
                    )
                },
                onDismiss = { videoToRename = null }
            )
        }

        if (videosToDelete.isNotEmpty()) {
            val targets = videosToDelete
            DeleteVideosConfirmDialog(
                videos = targets,
                onConfirmDelete = {
                    viewModel.deleteVideos(
                        videos = targets,
                        onNeedIntentSender = { sender ->
                            try {
                                mediaStoreActionLauncher.launch(IntentSenderRequest.Builder(sender).build())
                            } catch (_: Exception) {
                            }
                        }
                    )
                },
                onDismiss = { videosToDelete = emptyList() }
            )
        }

        if (foldersToDelete.isNotEmpty()) {
            val targets = foldersToDelete
            DeleteFoldersConfirmDialog(
                folders = targets,
                onConfirmDelete = {
                    val allTargetVideos = targets
                        .flatMap { it.videos }
                        .distinctBy { it.uri.toString() }
                    selectedFolderBucketIds = emptySet()
                    if (allTargetVideos.isNotEmpty()) {
                        viewModel.deleteVideos(
                            videos = allTargetVideos,
                            onNeedIntentSender = { sender ->
                                try {
                                    mediaStoreActionLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                } catch (_: Exception) {
                                }
                            }
                        )
                    }
                },
                onDismiss = { foldersToDelete = emptyList() }
            )
        }

        if (pendingPlaylistAddUris != null) {
            val targetUris = pendingPlaylistAddUris!!
            OnyxAddToPlaylistBottomSheet(
                videoUrisToAdd = targetUris,
                customPlaylists = customPlaylists,
                onTogglePlaylist = { playlist ->
                    val added = viewModel.toggleVideosInPlaylist(playlist.id, targetUris)
                    viewModel.clearMultiSelection()
                    val countLabel = localizedContext.resources.getQuantityString(
                        R.plurals.video_count,
                        targetUris.size,
                        targetUris.size
                    )
                    showInfoSnackbar(
                        localizedContext.getString(
                            if (added) R.string.playlist_snackbar_added_count_to
                            else R.string.playlist_snackbar_removed_count_from,
                            countLabel,
                            playlist.name
                        )
                    )
                },
                onCreatePlaylistWithVideos = { name ->
                    viewModel.createPlaylist(name, "", targetUris)
                    pendingPlaylistAddUris = null
                    showInfoSnackbar(localizedContext.getString(R.string.playlist_snackbar_added_to, name))
                },
                onDismiss = { pendingPlaylistAddUris = null }
            )
        }

        // High-priority instant Back handler for multi-select (runs above screen-level Predictive Back)
        BackHandler(enabled = isMultiSelectActive || isFolderMultiSelectActive) {
            when {
                isMultiSelectActive -> viewModel.clearMultiSelection()
                isFolderMultiSelectActive -> selectedFolderBucketIds = emptySet()
            }
        }

        // 6. ISOLATED TOP-RIGHT 3-DOT OVERFLOW MENU OVERLAY (Zero PopupWindow lag, 100% GPU-driven)
        OnyxTopOverflowMenuOverlay(
            state = topOverflowMenuState,
            isHiddenNavMode = isHiddenNavMode,
            navShortcutTabs = hiddenNavShortcutTabs,
            promotedShortcut = promotedHomeShortcut,
            activeTab = activeTab,
            showSettingsOverflowItem = !isSettingsInBottomBar && !isHiddenNavMode,
            onSelectNavTab = { tab -> viewModel.onBottomTabClicked(tab) },
            onOpenVaultClick = { viewModel.openSubScreen(LibrarySubScreen.PRIVATE_VAULT) },
            onOpenLibraryClick = { viewModel.openSubScreen(LibrarySubScreen.LIBRARY_HUB) },
            onOpenNetworkStreamClick = { viewModel.openSubScreen(LibrarySubScreen.NETWORK_STREAM_HUB) },
            onOpenSettingsClick = { viewModel.openSettingsCategory(SettingsCategory.ROOT) }
        )
    }
    }
}

// ============================================================================
// SECTION 3: CLEAN HEADER, TOP-RIGHT 2-ICON SMOKED CAPSULE & FLOATING RESUME FAB
// ============================================================================

@Stable
private class OnyxTopOverflowMenuState {
    var expanded by mutableStateOf(false)
        private set

    fun open() {
        expanded = true
    }

    fun close() {
        expanded = false
    }

    fun toggle() {
        expanded = !expanded
    }
}

@Composable
private fun SortAndViewSheetHost(
    viewModel: NocturneViewModel,
    controller: OnyxSortSheetProgressController
) {
    val isOpen = controller.isOpen
    var isMounted by remember { mutableStateOf(isOpen) }
    LaunchedEffect(isOpen) {
        if (isOpen) {
            isMounted = true
        }
    }
    if (!isMounted && !isOpen) return

    val activeTab by viewModel.activeTab.collectAsState()
    val selectedFolder by viewModel.selectedFolder.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()
    val layoutMode by viewModel.layoutMode.collectAsState()
    val folderViewMode by viewModel.folderViewMode.collectAsState()
    val folderLayoutStyles by viewModel.folderLayoutStyles.collectAsState()
    val folderSortField by viewModel.folderSortField.collectAsState()
    val folderSortOrder by viewModel.folderSortOrder.collectAsState()
    val videoSortField by viewModel.videoSortField.collectAsState()
    val videoSortOrder by viewModel.videoSortOrder.collectAsState()
    val globalSettings by viewModel.globalSettings.collectAsState()
    val showHiddenFoldersInSheet by viewModel.showHiddenFolders.collectAsState()
    val isInsideSelectedFolder = activeTab == BottomTab.HOME && selectedFolder != null
    val activeContextSortField = if (!isInsideSelectedFolder && viewMode != ViewMode.FILES) {
        folderSortField
    } else {
        videoSortField
    }
    val activeContextSortOrder = if (!isInsideSelectedFolder && viewMode != ViewMode.FILES) {
        folderSortOrder
    } else {
        videoSortOrder
    }

    OnyxSortAndViewBottomSheet(
        currentViewMode = viewMode,
        currentLayoutMode = layoutMode,
        currentFolderViewMode = folderViewMode,
        currentFolderLayoutStyles = folderLayoutStyles,
        currentSortField = activeContextSortField,
        currentSortOrder = activeContextSortOrder,
        currentFolderSortField = folderSortField,
        currentFolderSortOrder = folderSortOrder,
        currentVideoSortField = videoSortField,
        currentVideoSortOrder = videoSortOrder,
        globalSettings = globalSettings,
        showHiddenFolders = showHiddenFoldersInSheet,
        isInsideFolder = isInsideSelectedFolder,
        onApplyViewSort = { vm, lm, sf, so ->
            viewModel.applyViewSortConfig(
                newViewMode = vm,
                newLayoutMode = lm,
                newSortField = sf,
                newSortOrder = so,
                sortFoldersContext = (!isInsideSelectedFolder && vm != ViewMode.FILES)
            )
        },
        onSelectFolderViewMode = { mode ->
            viewModel.setFolderViewMode(mode)
        },
        onUpdateFolderLayoutStyles = { transform ->
            viewModel.updateFolderLayoutStyles(transform)
        },
        onUpdateMetadataSettings = { transform ->
            viewModel.updateGlobalSettings(transform)
        },
        onToggleShowHiddenFolders = { enabled ->
            viewModel.setShowHiddenFolders(enabled)
        },
        progressController = controller,
        externalScrim = true,
        isOpen = isOpen,
        onExitComplete = {
            if (!controller.isOpen) {
                isMounted = false
            }
        },
        onDismiss = { controller.close() }
    )
}

@Composable
private fun OnyxLiveResumeFabHost(
    viewModel: NocturneViewModel,
    resumeTarget: VideoItem,
    localCurrentEngineVideo: VideoItem?,
    isInteractableState: State<Boolean>,
    isMultiSelectHidden: Boolean,
    onClickOverride: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val currentEnginePosMs by viewModel.playerEngine.currentPositionMs.collectAsState()
    val liveProgress = remember(currentEnginePosMs, resumeTarget.uri, resumeTarget.lastPositionMs, resumeTarget.durationMs, localCurrentEngineVideo?.uri) {
        val pos = if (localCurrentEngineVideo?.uri == resumeTarget.uri) {
            currentEnginePosMs
        } else {
            resumeTarget.lastPositionMs
        }
        if (resumeTarget.durationMs > 0L) {
            (pos.toFloat() / resumeTarget.durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f
    }

    val onyxTheme = LocalOnyxThemeState.current
    val resumeSeedColor = rememberCachedThumbnailSeedColor(
        video = resumeTarget,
        enabled = onyxTheme.isMaterialExpressive && onyxTheme.enableFolderEffects,
        allowDiskWarmIfMissing = true
    )

    OnyxFloatingResumeFab(
        progressFraction = liveProgress,
        isInteractable = isInteractableState.value && !isMultiSelectHidden,
        m3eSeedColor = resumeSeedColor,
        onClick = {
            if (onClickOverride != null) {
                onClickOverride()
            } else {
                // Point 4: Unified resume pipeline guarantees ExoPlayer always prepares & seeks cleanly
                viewModel.reopenActivePlayer()
            }
        },
        modifier = modifier
    )
}

@Composable
private fun OnyxTopOverflowMenuOverlay(
    state: OnyxTopOverflowMenuState,
    isHiddenNavMode: Boolean,
    navShortcutTabs: List<BottomTab>,
    promotedShortcut: BottomTab? = null,
    activeTab: BottomTab,
    showSettingsOverflowItem: Boolean,
    onSelectNavTab: (BottomTab) -> Unit,
    onOpenVaultClick: () -> Unit,
    onOpenLibraryClick: () -> Unit,
    onOpenNetworkStreamClick: () -> Unit,
    onOpenSettingsClick: () -> Unit
) {
    val expanded = state.expanded
    var isMounted by remember { mutableStateOf(false) }
    val animProgress = remember { Animatable(0f) }

    LaunchedEffect(expanded) {
        if (expanded) {
            isMounted = true
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 165, easing = FastOutSlowInEasing)
            )
        } else if (isMounted) {
            animProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 120, easing = FastOutLinearInEasing)
            )
            isMounted = false
        }
    }

    // Register unconditionally at the highest BackHandler priority (above all screen-level
    // PredictiveBackHandlers) so edge-back swipes or Back button presses on Home, Settings, or
    // any other tab ALWAYS dismiss the 3-dots overflow menu cleanly on the very first try.
    BackHandler(enabled = expanded) {
        state.close()
    }

    if (!isMounted && !expanded) return

    val onyxTheme = LocalOnyxThemeState.current
    val menuShape = remember { RoundedCornerShape(14.dp) }
    val scrimInteractionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(20f)
    ) {
        // Full-screen transparent tap-to-dismiss scrim (zero draw overdraw)
        if (expanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = scrimInteractionSource,
                        indication = null
                    ) { state.close() }
            )
        }

        // Menu card aligned cleanly 8dp below the top-right 3-dot smoked capsule (zero PopupWindow spawn)
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 66.dp, end = 16.dp)
                .widthIn(min = 186.dp, max = 232.dp)
                .graphicsLayer {
                    val p = animProgress.value
                    transformOrigin = TransformOrigin(1f, 0f)
                    val s = if (expanded) {
                        0.90f + 0.10f * p
                    } else {
                        0.94f + 0.06f * p
                    }
                    scaleX = s
                    scaleY = s
                    translationY = (-8.dp.toPx()) * (1f - p)
                    alpha = p
                }
                .clip(menuShape)
                .background(onyxTheme.modalSurfaceColor)
                .border(onyxTheme.dockBorderWidth, onyxTheme.dockBorderColor, menuShape)
                .padding(vertical = 6.dp)
                .testTag("top_overflow_menu_card")
        ) {
            val hasVaultOverflowRow = !(isHiddenNavMode && BottomTab.VAULT in navShortcutTabs)
            val otherMenuItemCount = (if (hasVaultOverflowRow) 1 else 0) +
                2 + // Library + Network Stream
                (if (showSettingsOverflowItem) 1 else 0)
            val filteredShortcutTabs = if (promotedShortcut != null) {
                navShortcutTabs.filterNot { it == promotedShortcut }
            } else {
                navShortcutTabs
            }
            // Safety guard: never allow omitting the promoted shortcut to produce an empty menu
            val displayedShortcutTabs = if (
                promotedShortcut != null &&
                filteredShortcutTabs.isEmpty() &&
                otherMenuItemCount == 0
            ) {
                navShortcutTabs
            } else {
                filteredShortcutTabs
            }
            if (isHiddenNavMode && displayedShortcutTabs.isNotEmpty()) {
                displayedShortcutTabs.forEach { tab ->
                    val isCurrent = activeTab == tab
                    OnyxOverflowMenuRow(
                        label = stringResource(libraryTabLabelRes(tab)),
                        icon = tab.navIcon(),
                        tint = if (isCurrent) onyxTheme.accentColor else TextPrimary,
                        onClick = {
                            state.close()
                            onSelectNavTab(tab)
                        },
                        modifier = Modifier.testTag("capsule_menu_nav_${tab.name.lowercase(java.util.Locale.ROOT)}")
                    )
                }
                if (otherMenuItemCount > 0) {
                    HorizontalDivider(
                        color = onyxTheme.glassBorderColor.copy(alpha = 0.55f),
                        thickness = 0.7.dp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
            if (hasVaultOverflowRow) {
                OnyxOverflowMenuRow(
                    label = stringResource(R.string.tab_vault),
                    icon = Icons.Default.Lock,
                    onClick = {
                        state.close()
                        onOpenVaultClick()
                    },
                    modifier = Modifier.testTag("capsule_menu_vault")
                )
            }
            OnyxOverflowMenuRow(
                label = stringResource(R.string.screen_title_library),
                icon = Icons.Default.VideoLibrary,
                onClick = {
                    state.close()
                    onOpenLibraryClick()
                },
                modifier = Modifier.testTag("capsule_menu_library")
            )
            OnyxOverflowMenuRow(
                label = stringResource(R.string.screen_title_network_stream),
                icon = Icons.Outlined.Language,
                onClick = {
                    state.close()
                    onOpenNetworkStreamClick()
                },
                modifier = Modifier.testTag("capsule_menu_network_stream")
            )
            if (showSettingsOverflowItem) {
                OnyxOverflowMenuRow(
                    label = stringResource(R.string.tab_settings),
                    icon = Icons.Rounded.Settings,
                    onClick = {
                        state.close()
                        onOpenSettingsClick()
                    },
                    modifier = Modifier.testTag("capsule_menu_settings")
                )
            }
        }
    }
}

@Composable
private fun OnyxOverflowMenuRow(
    label: String,
    icon: ImageVector,
    tint: Color = TextPrimary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OnyxCleanHeaderBar(
    title: String,
    subtitle: String? = null,
    showBackArrow: Boolean,
    onBackClick: () -> Unit = {},
    onSortAndViewClick: () -> Unit,
    onMoreClick: () -> Unit,
    showSortAndViewAction: Boolean = true,
    showSearchAction: Boolean = false,
    onSearchClick: () -> Unit = {},
    promotedShortcut: BottomTab? = null,
    onPromotedShortcutClick: () -> Unit = {}
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isAureoleHomeLogoHeader = onyxTheme.isAureoleTheme && !showBackArrow && title.equals("Onyx", ignoreCase = true)
    val headerReducedMotion = rememberOnyxReducedMotion()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("onyx_header_bar")
    ) {
        if (isAureoleHomeLogoHeader) {
            AureoleShootingStarOverlay(
                isDark = !onyxTheme.isLightTheme,
                enableMotion = !headerReducedMotion && onyxTheme.enableFolderEffects,
                modifier = Modifier.matchParentSize()
            )
        }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // Top-Left Title: "Onyx" in 28.sp Bold white typography (or Back button + Folder Name)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (showBackArrow) {
                val backSizeDp = if (onyxTheme.isMaterialExpressive) 42.dp else 38.dp
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .size(backSizeDp)
                        .then(
                            when {
                                onyxTheme.isMaterialExpressive -> Modifier
                                    .clip(CircleShape)
                                    .background(onyxTheme.m3SecondaryContainer)
                                onyxTheme.isPureGlassActive -> Modifier.onyxGlassSurface(
                                    shape = CircleShape,
                                    theme = onyxTheme,
                                    useLiveBackdropBlur = true,
                                    isElevated = true
                                )
                                else -> Modifier
                                    .clip(CircleShape)
                                    .background(onyxTheme.glassElevatedColor)
                                    .border(onyxTheme.dockBorderWidth, onyxTheme.dockBorderColor, CircleShape)
                            }
                        )
                        .testTag("library_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = if (onyxTheme.isMaterialExpressive) onyxTheme.m3OnSecondaryContainer else TextPrimary,
                        modifier = Modifier.size(if (onyxTheme.isMaterialExpressive) 20.dp else 18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
            }

            if (!showBackArrow && title.equals("Onyx", ignoreCase = true)) {
                if (onyxTheme.isAureoleTheme) {
                    val scarfController = LocalAureoleScarfController.current
                    val scarfScope = rememberCoroutineScope()
                    val reducedMotion = rememberOnyxReducedMotion()
                    val enableMotion = !reducedMotion && onyxTheme.enableFolderEffects
                    val showLogoScarf = scarfController == null || scarfController.state == AureoleScarfState.ON_LOGO
                    val scarfRotation = scarfController?.onLogoRotationAnim?.value ?: 0f
                    val scarfOffsetYDp = (scarfController?.onLogoOffsetYDpAnim?.value ?: 0f).dp
                    val extraFlutter = scarfController?.onLogoTasselFlutterAnim?.value ?: 0f

                    AureoleScarfedWordmark(
                        isLight = onyxTheme.isLightTheme,
                        textColor = TextPrimary,
                        enableMotion = enableMotion,
                        fontSize = 22.sp,
                        showScarf = showLogoScarf,
                        scarfRotationDeg = scarfRotation,
                        scarfOffsetYDp = scarfOffsetYDp,
                        extraTasselSwayDeg = extraFlutter,
                        onScarfAnchorRootCenter = { anchorCenter ->
                            scarfController?.originRootCenter = anchorCenter
                        },
                        modifier = Modifier
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                val controller = scarfController ?: return@clickable
                                if (controller.state != AureoleScarfState.ON_LOGO) return@clickable
                                controller.tapCount += 1
                                when (controller.tapCount) {
                                    1 -> {
                                        scarfScope.launch {
                                            controller.onLogoRotationAnim.animateTo(
                                                targetValue = 5f,
                                                animationSpec = if (enableMotion) {
                                                    spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow)
                                                } else snap()
                                            )
                                        }
                                    }
                                    2 -> {
                                        scarfScope.launch {
                                            launch {
                                                controller.onLogoOffsetYDpAnim.animateTo(
                                                    targetValue = 3f,
                                                    animationSpec = if (enableMotion) {
                                                        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)
                                                    } else snap()
                                                )
                                            }
                                            launch {
                                                controller.onLogoRotationAnim.animateTo(
                                                    targetValue = 11f,
                                                    animationSpec = if (enableMotion) {
                                                        spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMediumLow)
                                                    } else snap()
                                                )
                                            }
                                            if (enableMotion) {
                                                launch {
                                                    listOf(8f, -6f, 3f, 0f).forEach { target ->
                                                        controller.onLogoTasselFlutterAnim.animateTo(
                                                            targetValue = target,
                                                            animationSpec = tween(durationMillis = 85, easing = FastOutSlowInEasing)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    else -> {
                                        controller.state = AureoleScarfState.FALLING
                                    }
                                }
                            }
                            .testTag("onyx_header_title")
                    )
                } else {
                    OnyxDuneWordmark(
                        color = if (onyxTheme.isMaterialExpressive) onyxTheme.m3OnSurface else TextPrimary,
                        capHeight = 20.dp,
                        modifier = Modifier.testTag("onyx_header_title")
                    )
                }
            } else {
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = title,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (subtitle.isNullOrBlank()) 28.sp else 24.sp,
                        color = if (onyxTheme.isMaterialExpressive) onyxTheme.m3Primary else TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("onyx_header_title")
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = if (onyxTheme.isMaterialExpressive) onyxTheme.m3OnSurfaceVariant else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("onyx_header_subtitle")
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        if (onyxTheme.isMaterialExpressive) {
            // Pass 6 M3E playful dual-tone circular top-right buttons (zero combined pill divider)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("top_right_smoked_capsule")
            ) {
                if (showSearchAction) {
                    IconButton(
                        onClick = onSearchClick,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(onyxTheme.m3TertiaryContainer)
                            .testTag("settings_header_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.cd_search_settings),
                            tint = onyxTheme.m3OnTertiaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else if (showSortAndViewAction) {
                    if (promotedShortcut != null) {
                        val promotedInteractionSource = remember { MutableInteractionSource() }
                        val isPromotedPressed by promotedInteractionSource.collectIsPressedAsState()
                        val promotedPressScale by animateFloatAsState(
                            targetValue = if (isPromotedPressed) 0.90f else 1f,
                            animationSpec = spring(dampingRatio = 0.7f, stiffness = 900f),
                            label = "promotedShortcutPressScale"
                        )
                        IconButton(
                            onClick = onPromotedShortcutClick,
                            interactionSource = promotedInteractionSource,
                            modifier = Modifier
                                .size(42.dp)
                                .graphicsLayer {
                                    scaleX = promotedPressScale
                                    scaleY = promotedPressScale
                                }
                                .clip(CircleShape)
                                .background(onyxTheme.m3SurfaceContainerHigh)
                                .testTag("top_capsule_promoted_shortcut_button")
                        ) {
                            Icon(
                                imageVector = promotedShortcut.navIcon(),
                                contentDescription = stringResource(libraryTabLabelRes(promotedShortcut)),
                                tint = onyxTheme.m3OnSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onSortAndViewClick,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(onyxTheme.m3TertiaryContainer)
                            .testTag("sort_view_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = stringResource(R.string.cd_sort_and_view),
                            tint = onyxTheme.m3OnTertiaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(onyxTheme.m3SecondaryContainer)
                        .testTag("top_capsule_more_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_options),
                        tint = onyxTheme.m3OnSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        } else {
            // Top-Right Smoked Capsule: Context-aware leading action (Home: Sort & View, Settings/History: single circular 3-dots button)
            val isSingleOverflowButton = !showSearchAction && !showSortAndViewAction
            val capsuleIconTint = TextPrimary
            val capsuleDividerColor = onyxTheme.glassBorderColor
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .then(
                        if (onyxTheme.isPureGlassActive) {
                            Modifier.onyxGlassSurface(
                                shape = CircleShape,
                                theme = onyxTheme,
                                useLiveBackdropBlur = true,
                                isElevated = true
                            )
                        } else {
                            Modifier
                                .clip(CircleShape)
                                .background(onyxTheme.glassElevatedColor)
                                .border(onyxTheme.dockBorderWidth, onyxTheme.dockBorderColor, CircleShape)
                        }
                    )
                    .padding(
                        horizontal = if (isSingleOverflowButton) 4.dp else 6.dp,
                        vertical = 4.dp
                    )
                    .testTag("top_right_smoked_capsule")
            ) {
                if (showSearchAction) {
                    IconButton(
                        onClick = onSearchClick,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("settings_header_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.cd_search_settings),
                            tint = capsuleIconTint,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(0.8.dp)
                            .height(18.dp)
                            .background(capsuleDividerColor)
                    )
                } else if (showSortAndViewAction) {
                    if (promotedShortcut != null) {
                        val promotedInteractionSource = remember { MutableInteractionSource() }
                        val isPromotedPressed by promotedInteractionSource.collectIsPressedAsState()
                        val promotedPressScale by animateFloatAsState(
                            targetValue = if (isPromotedPressed) 0.90f else 1f,
                            animationSpec = spring(dampingRatio = 0.7f, stiffness = 900f),
                            label = "promotedShortcutPressScale"
                        )
                        IconButton(
                            onClick = onPromotedShortcutClick,
                            interactionSource = promotedInteractionSource,
                            modifier = Modifier
                                .size(36.dp)
                                .graphicsLayer {
                                    scaleX = promotedPressScale
                                    scaleY = promotedPressScale
                                }
                                .testTag("top_capsule_promoted_shortcut_button")
                        ) {
                            Icon(
                                imageVector = promotedShortcut.navIcon(),
                                contentDescription = stringResource(libraryTabLabelRes(promotedShortcut)),
                                tint = capsuleIconTint,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        // Subtle vertical separator inside capsule
                        Box(
                            modifier = Modifier
                                .width(0.8.dp)
                                .height(18.dp)
                                .background(capsuleDividerColor)
                        )
                    }

                    // Icon: Sort & View Icon (Home tab)
                    IconButton(
                        onClick = onSortAndViewClick,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("sort_view_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = stringResource(R.string.cd_sort_and_view),
                            tint = capsuleIconTint,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Subtle vertical separator inside capsule
                    Box(
                        modifier = Modifier
                            .width(0.8.dp)
                            .height(18.dp)
                            .background(capsuleDividerColor)
                    )
                }

                // Overflow Menu Icon (⋮) — triggers isolated GPU overlay with zero PopupWindow delay
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("top_capsule_more_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_options),
                        tint = capsuleIconTint,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun OnyxDuneWordmark(
    color: Color,
    capHeight: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val oRatio = 1.00f
    val nRatio = 0.88f
    val yRatio = 0.88f
    val xRatio = 0.86f
    val trackRatio = 0.25f
    val totalWidthRatio = oRatio + nRatio + yRatio + xRatio + 3f * trackRatio

    Canvas(
        modifier = modifier
            .width(capHeight * totalWidthRatio)
            .height(capHeight)
            .semantics { contentDescription = "Onyx" }
    ) {
        val capH = size.height
        val sw = capH * 0.095f
        val halfSw = sw * 0.5f
        val stroke = Stroke(width = sw, cap = StrokeCap.Butt, join = StrokeJoin.Round)
        val tracking = capH * trackRatio
        var cursorX = 0f

        // O: Clean geometric circle
        val oW = capH * oRatio
        drawOval(
            color = color,
            topLeft = Offset(cursorX + halfSw, halfSw),
            size = Size(oW - sw, capH - sw),
            style = stroke
        )
        cursorX += oW + tracking

        // N: Iconic Dune arch — left vertical stem curving smoothly via semicircular arch into right stem
        val nW = capH * nRatio
        val nLeft = cursorX + halfSw
        val nRight = cursorX + nW - halfSw
        val nRadius = (nRight - nLeft) * 0.5f
        val nPath = Path().apply {
            moveTo(nLeft, capH)
            lineTo(nLeft, halfSw + nRadius)
            arcTo(
                rect = Rect(nLeft, halfSw, nRight, halfSw + 2f * nRadius),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false
            )
            lineTo(nRight, capH)
        }
        drawPath(path = nPath, color = color, style = stroke)
        cursorX += nW + tracking

        // Y: Iconic Dune cup — semicircular U-cup occupying upper ~48% of cap height on a centered stem
        val yW = capH * yRatio
        val yLeft = cursorX + halfSw
        val yRight = cursorX + yW - halfSw
        val yMid = (yLeft + yRight) * 0.5f
        val yCupBottomCenter = capH * 0.48f - halfSw
        val yCupPath = Path().apply {
            arcTo(
                rect = Rect(yLeft, -yCupBottomCenter, yRight, yCupBottomCenter),
                startAngleDegrees = 180f,
                sweepAngleDegrees = -180f,
                forceMoveTo = true
            )
        }
        drawPath(path = yCupPath, color = color, style = stroke)
        drawLine(
            color = color,
            start = Offset(yMid, yCupBottomCenter),
            end = Offset(yMid, capH),
            strokeWidth = sw,
            cap = StrokeCap.Butt
        )
        cursorX += yW + tracking

        // X: Clean symmetric geometric diagonals clipped flush to cap line & baseline
        val xW = capH * xRatio
        val diagLen = hypot(xW - sw, capH)
        val xInset = halfSw * (diagLen / capH)
        val xLeft = cursorX + xInset
        val xRight = cursorX + xW - xInset
        val dx = xRight - xLeft
        val extY = sw
        val extX = dx * (extY / capH)
        clipRect(
            left = cursorX,
            top = 0f,
            right = cursorX + xW,
            bottom = capH
        ) {
            drawLine(
                color = color,
                start = Offset(xLeft - extX, -extY),
                end = Offset(xRight + extX, capH + extY),
                strokeWidth = sw,
                cap = StrokeCap.Butt
            )
            drawLine(
                color = color,
                start = Offset(xRight + extX, -extY),
                end = Offset(xLeft - extX, capH + extY),
                strokeWidth = sw,
                cap = StrokeCap.Butt
            )
        }
    }
}

@Composable
private fun OnyxFloatingResumeFab(
    progressFraction: Float,
    isInteractable: Boolean = true,
    m3eSeedColor: Color? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val palette = onyxTheme.appThemePalette
    val isLight = onyxTheme.isLightTheme
    val isDarkMode = onyxTheme.baseThemeMode == com.example.model.AppBaseThemeMode.DARK
    val ambientTint = palette.themeAmbientTint

    val clampedProgress = progressFraction.coerceIn(0f, 1f)
    val reducedMotion = rememberOnyxReducedMotion()
    val animatedProgress = animateFloatAsState(
        targetValue = clampedProgress,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            tween(durationMillis = 420, easing = FastOutSlowInEasing)
        },
        label = "resumeFabProgress"
    )
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && isInteractable) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = Spring.StiffnessHigh
        ),
        label = "resumeFabPressScale"
    )

    val discTopColor = if (isLight) {
        Color.White
    } else {
        val baseTop = if (isDarkMode) Color(0xFF232732) else Color(0xFF1A1D24)
        androidx.compose.ui.graphics.lerp(baseTop, ambientTint, 0.22f)
    }
    val discBottomColor = if (isLight) {
        androidx.compose.ui.graphics.lerp(Color(0xFFEEF1F6), ambientTint, 0.18f)
    } else {
        val baseBottom = if (isDarkMode) Color(0xFF151820) else Color(0xFF0E1016)
        androidx.compose.ui.graphics.lerp(baseBottom, ambientTint, 0.12f)
    }
    val rimColor = if (isLight) {
        androidx.compose.ui.graphics.lerp(Color(0x28111318), ambientTint, 0.25f)
    } else {
        androidx.compose.ui.graphics.lerp(Color(0x30FFFFFF), ambientTint, 0.35f)
    }
    val rimWidthDp = if (isLight) 1.0.dp else 0.85.dp
    val isM3E = onyxTheme.isMaterialExpressive
    val isAureoleFab = onyxTheme.isAureoleTheme
    val aureoleColors = if (isAureoleFab) resolveAureoleExtraColors(isLight) else null
    val m3eCornerDp by animateDpAsState(
        targetValue = if (isPressed && isInteractable) 26.dp else 18.dp,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.68f, stiffness = 480f),
        label = "resumeFabM3eCorner"
    )
    val m3ePressScale by animateFloatAsState(
        targetValue = if (isPressed && isInteractable) 0.94f else 1f,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.68f, stiffness = 480f),
        label = "resumeFabM3ePressScale"
    )
    val fabShape = when {
        isM3E -> RoundedCornerShape(m3eCornerDp)
        isAureoleFab -> RoundedCornerShape(18.dp)
        else -> CircleShape
    }
    val effectivePressScale = if (isM3E) m3ePressScale else pressScale
    val trackColor = if (isM3E) {
        onyxTheme.m3OnPrimaryContainer.copy(alpha = 0.16f)
    } else if (isAureoleFab) {
        Color(0xFFFBF8F1).copy(alpha = 0.22f)
    } else if (isLight) {
        Color(0x20111318)
    } else {
        androidx.compose.ui.graphics.lerp(Color(0x22FFFFFF), ambientTint.copy(alpha = 0.34f), 0.15f)
    }
    val progressArcColor = if (isM3E) {
        onyxTheme.m3OnPrimaryContainer
    } else if (isAureoleFab) {
        Color(0xFFFBF8F1)
    } else if (isLight) {
        if (onyxTheme.accentOption == com.example.model.AccentThemeOption.OBSIDIAN_MONOCHROME) {
            Color(0xFF14161C)
        } else {
            onyxTheme.accentColor
        }
    } else {
        Color(0xFFF4F6FA)
    }
    val progressSheenColor = if (isM3E || isAureoleFab) {
        Color.Transparent
    } else if (isLight) {
        progressArcColor.copy(alpha = 0.14f)
    } else {
        Color(0x28FFFFFF)
    }
    val (targetM3eFabBg, targetM3eFabIcon) = if (isM3E) {
        resolveM3eAdaptiveFabColors(m3eSeedColor, onyxTheme)
    } else {
        onyxTheme.m3Primary to onyxTheme.m3OnPrimary
    }
    val m3eFabBg by animateColorAsState(
        targetValue = targetM3eFabBg,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "resumeFabM3eBg"
    )
    val m3eFabIcon by animateColorAsState(
        targetValue = targetM3eFabIcon,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "resumeFabM3eIcon"
    )
    val playIconTint = when {
        isM3E -> m3eFabIcon
        isAureoleFab -> Color(0xFFFBF8F1)
        isLight -> Color(0xFF111318)
        else -> Color.White
    }

    val isBackdropGlass = !isM3E && !isAureoleFab && (onyxTheme.glassStyle.isBackdropGlass || onyxTheme.isPureGlassActive)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(56.dp)
            .graphicsLayer {
                scaleX = effectivePressScale
                scaleY = effectivePressScale
                if (isM3E || isAureoleFab) {
                    shape = fabShape
                    shadowElevation = 6.dp.toPx()
                    ambientShadowColor = if (isLight) Color(0xFF0F172A).copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.36f)
                    spotShadowColor = if (isLight) Color(0xFF0F172A).copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.44f)
                    clip = false
                }
            }
            .then(
                when {
                    isM3E -> Modifier
                        .clip(fabShape)
                        .background(m3eFabBg)
                    isAureoleFab && aureoleColors != null -> Modifier
                        .clip(fabShape)
                        .background(aureoleColors.trunkLeather)
                        .border(1.dp, aureoleColors.staffGold.copy(alpha = 0.72f), fabShape)
                    isBackdropGlass -> Modifier.onyxGlassSurface(
                        shape = CircleShape,
                        theme = onyxTheme,
                        useLiveBackdropBlur = true,
                        isElevated = true
                    )
                    else -> Modifier
                }
            )
            .focusProperties { canFocus = isInteractable }
            .clickable(
                enabled = isInteractable,
                interactionSource = interactionSource,
                indication = ripple(
                    bounded = true,
                    radius = 28.dp,
                    color = if (isM3E) m3eFabIcon else if (isAureoleFab) Color(0xFFFBF8F1) else if (isLight) Color(0xFF111318) else Color.White
                ),
                onClick = {
                    if (isInteractable) {
                        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        onClick()
                    }
                }
            )
            .testTag("floating_resume_fab")
    ) {
        if (isAureoleFab) {
            AureoleTrunkFabOverlay(
                isLight = isLight,
                cornerRadius = 18.dp,
                modifier = Modifier.fillMaxSize()
            )
        } else if (!isM3E) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseRadius = size.minDimension / 2f - 0.5.dp.toPx()

                // 1. Theme-Tinted Obsidian / Light Disc Base + Crisp Outer Rim (for the 4 original styles;
                //    backdrop glass styles render live frosted glass disc + specular rim via onyxGlassSurface above)
                if (!isBackdropGlass) {
                    drawCircle(
                        brush = Brush.verticalGradient(
                            colors = listOf(discTopColor, discBottomColor),
                            startY = 0f,
                            endY = size.height
                        ),
                        radius = baseRadius,
                        center = center
                    )
                    drawCircle(
                        color = rimColor,
                        radius = baseRadius,
                        center = center,
                        style = Stroke(width = rimWidthDp.toPx())
                    )
                }

                // 2. Properly Inset Ring Geometry (zero edge clipping or pixelation)
                val strokeWidthPx = 2.2.dp.toPx()
                val ringInset = strokeWidthPx / 2f + 2.2.dp.toPx()
                val arcTopLeft = Offset(ringInset, ringInset)
                val arcSize = Size(
                    width = (size.width - ringInset * 2f).coerceAtLeast(1f),
                    height = (size.height - ringInset * 2f).coerceAtLeast(1f)
                )

                // 3. Unified Recessed 360° Background Track
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidthPx)
                )

                // 4. Razor-Sharp Progress Arc + Compact Micro-Sheen (contained well inside button bounds)
                val drawProgress = animatedProgress.value.coerceIn(0f, 1f)
                if (drawProgress > 0.005f) {
                    val sweep = 360f * drawProgress
                    drawArc(
                        color = progressSheenColor,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(
                            width = strokeWidthPx + 2.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    )
                    drawArc(
                        color = progressArcColor,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(
                            width = strokeWidthPx,
                            cap = StrokeCap.Round
                        )
                    )
                }
            }
        }

        // 5. Optically Centered Crisp Vector Play Icon (+1.dp optical horizontal offset)
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = stringResource(R.string.cd_resume_last_played),
            tint = playIconTint,
            modifier = Modifier
                .size(24.dp)
                .offset(x = 1.dp)
        )
    }
}

@Composable
private fun OnyxFloatingSettingsSearchFab(
    onClick: () -> Unit,
    isInteractable: Boolean = true,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val palette = onyxTheme.appThemePalette
    val isLight = onyxTheme.isLightTheme
    val isDarkMode = onyxTheme.baseThemeMode == com.example.model.AppBaseThemeMode.DARK
    val ambientTint = palette.themeAmbientTint
    val interactionSource = remember { MutableInteractionSource() }

    val discTopColor = if (isLight) {
        Color.White
    } else {
        val baseTop = if (isDarkMode) Color(0xFF232732) else Color(0xFF1A1D24)
        androidx.compose.ui.graphics.lerp(baseTop, ambientTint, 0.22f)
    }
    val discBottomColor = if (isLight) {
        androidx.compose.ui.graphics.lerp(Color(0xFFEEF1F6), ambientTint, 0.18f)
    } else {
        val baseBottom = if (isDarkMode) Color(0xFF151820) else Color(0xFF0E1016)
        androidx.compose.ui.graphics.lerp(baseBottom, ambientTint, 0.12f)
    }
    val rimColor = if (isLight) {
        androidx.compose.ui.graphics.lerp(Color(0x28111318), ambientTint, 0.25f)
    } else {
        androidx.compose.ui.graphics.lerp(Color(0x30FFFFFF), ambientTint, 0.35f)
    }
    val rimWidthDp = if (isLight) 1.0.dp else 0.85.dp
    val trackColor = if (isLight) {
        Color(0x20111318)
    } else {
        androidx.compose.ui.graphics.lerp(Color(0x22FFFFFF), ambientTint.copy(alpha = 0.34f), 0.15f)
    }
    val isM3E = onyxTheme.isMaterialExpressive
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = rememberOnyxReducedMotion()
    val m3eCornerDp by animateDpAsState(
        targetValue = if (isPressed && isInteractable) 26.dp else 18.dp,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.68f, stiffness = 480f),
        label = "searchFabM3eCorner"
    )
    val m3ePressScale by animateFloatAsState(
        targetValue = if (isPressed && isInteractable) 0.94f else 1f,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.68f, stiffness = 480f),
        label = "searchFabM3ePressScale"
    )
    val fabShape = if (isM3E) RoundedCornerShape(m3eCornerDp) else CircleShape
    val iconTint = if (isM3E) onyxTheme.m3OnPrimary else if (isLight) Color(0xFF111318) else Color.White
    val isBackdropGlass = !isM3E && onyxTheme.glassStyle.isBackdropGlass

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(56.dp)
            .then(
                if (isM3E) {
                    Modifier
                        .graphicsLayer {
                            scaleX = m3ePressScale
                            scaleY = m3ePressScale
                            shape = fabShape
                            shadowElevation = 6.dp.toPx()
                            ambientShadowColor = if (isLight) Color(0xFF0F172A).copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.36f)
                            spotShadowColor = if (isLight) Color(0xFF0F172A).copy(alpha = 0.20f) else Color.Black.copy(alpha = 0.44f)
                            clip = false
                        }
                        .clip(fabShape)
                        .background(onyxTheme.m3Primary)
                } else if (isBackdropGlass) {
                    Modifier.onyxGlassSurface(
                        shape = CircleShape,
                        theme = onyxTheme,
                        useLiveBackdropBlur = true,
                        isElevated = true
                    )
                } else {
                    Modifier
                }
            )
            .focusProperties { canFocus = isInteractable }
            .clickable(
                enabled = isInteractable,
                interactionSource = interactionSource,
                indication = ripple(
                    bounded = true,
                    radius = 28.dp,
                    color = if (isM3E) onyxTheme.m3OnPrimary else if (isLight) Color(0xFF111318) else Color.White
                ),
                onClick = {
                    if (isInteractable) {
                        onClick()
                    }
                }
            )
            .testTag("floating_settings_search_fab")
    ) {
        if (!isM3E) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseRadius = size.minDimension / 2f - 0.5.dp.toPx()

                if (!isBackdropGlass) {
                    drawCircle(
                        brush = Brush.verticalGradient(
                            colors = listOf(discTopColor, discBottomColor),
                            startY = 0f,
                            endY = size.height
                        ),
                        radius = baseRadius,
                        center = center
                    )
                    drawCircle(
                        color = rimColor,
                        radius = baseRadius,
                        center = center,
                        style = Stroke(width = rimWidthDp.toPx())
                    )
                }

                val strokeWidthPx = 2.2.dp.toPx()
                val ringInset = strokeWidthPx / 2f + 2.2.dp.toPx()
                val arcTopLeft = Offset(ringInset, ringInset)
                val arcSize = Size(
                    width = (size.width - ringInset * 2f).coerceAtLeast(1f),
                    height = (size.height - ringInset * 2f).coerceAtLeast(1f)
                )
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidthPx)
                )
            }
        }

        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = stringResource(R.string.cd_search_settings),
            tint = iconTint,
            modifier = Modifier.size(24.dp)
        )
    }
}

// Bottom Navigation Pill moved to shared component: com.example.ui.components.OnyxBottomNavigationPill

// ============================================================================
// SECTION 9: MINIMAL IN-APP PICTURE-IN-PICTURE (PiP) FLOATING MINI-WINDOW
// ============================================================================

@Composable
private fun OnyxInAppPipFloatingWindow(
    viewModel: NocturneViewModel,
    isPlaying: Boolean,
    onExpandToFullScreen: () -> Unit,
    onClosePip: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val exoPlayer by viewModel.playerEngine.exoPlayerFlow.collectAsState()
    var showOverlayControls by remember { mutableStateOf(true) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .offset { IntOffset(offsetX.toInt(), offsetY.toInt()) }
            .width(236.dp)
            .aspectRatio(16f / 9f)
            .shadow(16.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(OledBlack)
            .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    offsetX += dragAmount.x
                    offsetY += dragAmount.y
                }
            }
            .clickable { showOverlayControls = !showOverlayControls }
            .testTag("in_app_pip_window")
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    subtitleView?.visibility = android.view.View.GONE
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    player = exoPlayer
                    onResume()
                }
            },
            update = { pv ->
                if (pv.subtitleView?.visibility != android.view.View.GONE) {
                    pv.subtitleView?.visibility = android.view.View.GONE
                }
                if (pv.player !== exoPlayer) {
                    pv.player = exoPlayer
                }
                pv.onResume()
            },
            modifier = Modifier.fillMaxSize()
        )

        // Minimal PiP Overlay: ONLY Center Expand, Top-Right Close (✕), and Bottom-Center Prev / Play-Pause / Next
        AnimatedVisibility(
            visible = showOverlayControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x66000000))
            ) {
                // Top-Right Corner: Small circular Close (✕) button
                IconButton(
                    onClick = onClosePip,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC16161A))
                        .border(0.6.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                        .testTag("pip_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.cd_close_pip),
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }

                // Center: Circular Expand button that expands back to full-screen player mode
                IconButton(
                    onClick = onExpandToFullScreen,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC16161A))
                        .border(0.8.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                        .testTag("pip_expand_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = stringResource(R.string.cd_expand_fullscreen),
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }

                // Bottom-Center: Three compact transport icons only: Previous, Play/Pause, Next
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 6.dp)
                ) {
                    IconButton(
                        onClick = onPrevious,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(0xAA16161A))
                            .testTag("pip_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = stringResource(R.string.cd_previous),
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    IconButton(
                        onClick = onPlayPause,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(0xDD16161A))
                            .testTag("pip_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    IconButton(
                        onClick = onNext,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(0xAA16161A))
                            .testTag("pip_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = stringResource(R.string.cd_next),
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// SECTION 1 & 2: HOME TAB — PERMISSION SCREEN & BORDERLESS FOLDERS / VIDEOS
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OnyxHomeTabContent(
    folderSaveableStateHolder: SaveableStateHolder,
    foldersListState: LazyListState = rememberOnyxLazyListState(prefetchItemCount = 3),
    foldersGridState: LazyGridState = rememberOnyxLazyGridState(prefetchLineCount = 2),
    isFolderBackEnabled: Boolean = true,
    isHomeTabActive: Boolean = true,
    isBlockedByOverlay: () -> Boolean = { false },
    onCloseFolder: () -> Unit = {},
    onSortAndViewClick: () -> Unit = {},
    onMoreClick: () -> Unit = {},
    promotedShortcut: BottomTab? = null,
    onPromotedShortcutClick: () -> Unit = {},
    resumeFabOverlay: (@Composable BoxScope.() -> Unit)? = null,
    folderResumeFabOverlay: (@Composable BoxScope.(VideoFolder, List<VideoItem>) -> Unit)? = null,
    hasCheckedPermissions: Boolean,
    hasStoragePermission: Boolean,
    isPartialVideoAccess: Boolean = false,
    isExternalIntentSession: Boolean = false,
    isInitialScanComplete: Boolean,
    isScanning: Boolean,
    allVideos: List<VideoItem>,
    folders: List<VideoFolder>,
    selectedFolder: VideoFolder?,
    viewMode: ViewMode,
    layoutMode: LayoutMode,
    folderViewMode: FolderViewMode = FolderViewMode.CLEAN_LIST,
    folderLayoutStyles: FolderLayoutStyles = FolderLayoutStyles(),
    globalSettings: NocturneGlobalSettings,
    lastPlayedVideo: VideoItem?,
    selectedVideoUris: Set<String>,
    selectedFolderBucketIds: Set<String> = emptySet(),
    favoriteVideoUris: Set<String> = emptySet(),
    pinnedFolderIds: Set<String> = emptySet(),
    pinnedVideoUris: Set<String> = emptySet(),
    isRefreshing: Boolean,
    scrollToTopTick: Int = 0,
    getHomeScrollAnchor: ((String) -> NocturneViewModel.OnyxScrollAnchor)? = null,
    onSaveHomeScrollAnchor: ((String, Int, Int) -> Unit)? = null,
    getFolderScrollAnchor: ((String) -> NocturneViewModel.OnyxScrollAnchor)? = null,
    onSaveFolderScrollAnchor: ((String, Int, Int) -> Unit)? = null,
    onPullToRefresh: () -> Unit,
    onRequestPermission: () -> Unit,
    onManagePartialAccess: () -> Unit = onRequestPermission,
    onOpenAppSettings: () -> Unit,
    onOpenFolder: (VideoFolder) -> Unit,
    onToggleSelectFolder: (String) -> Unit = {},
    onFolderLongClick: (VideoFolder) -> Unit = {},
    onPlayFolder: (VideoFolder) -> Unit = {},
    onHideFolder: (VideoFolder) -> Unit = {},
    onMarkFolderWatched: (VideoFolder) -> Unit = {},
    onInspectFolder: (VideoFolder) -> Unit = {},
    onPlayVideo: (VideoItem, List<VideoItem>) -> Unit,
    onToggleSelectVideo: (String) -> Unit,
    onToggleFavorite: (String) -> Unit = {},
    onTogglePinVideo: (String) -> Unit = {},
    onAddToPlaylist: (String) -> Unit,
    onLockInVault: (String) -> Unit,
    onToggleWatched: (VideoItem) -> Unit,
    onRenameVideo: (VideoItem) -> Unit,
    onDeleteVideo: (VideoItem) -> Unit,
    onInspectVideo: (VideoItem) -> Unit,
    onRefreshScan: () -> Unit,
    onPickExternalVideo: () -> Unit,
    onOpenNetworkStream: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    OnyxReducedMotionSync()
    var isPartialAccessChipDismissed by remember { mutableStateOf(false) }

    val initialScrollToTopTick = remember { scrollToTopTick }
    LaunchedEffect(scrollToTopTick) {
        if (scrollToTopTick != initialScrollToTopTick && scrollToTopTick > 0) {
            val isGridFolderView = folderViewMode == FolderViewMode.GLASS_POCKETS ||
                folderViewMode == FolderViewMode.FOLIO ||
                (folderViewMode == FolderViewMode.CLEAN_LIST && folderLayoutStyles.cleanList == CleanListFolderStyle.SLEEVE)
            if (isGridFolderView) {
                foldersGridState.animateScrollToItem(0)
            } else {
                foldersListState.animateScrollToItem(0)
            }
        }
    }

    val renderHomeHeader: @Composable () -> Unit = {
        OnyxCleanHeaderBar(
            title = "Onyx",
            showBackArrow = false,
            onBackClick = onCloseFolder,
            showSortAndViewAction = true,
            onSortAndViewClick = onSortAndViewClick,
            onMoreClick = onMoreClick,
            promotedShortcut = promotedShortcut,
            onPromotedShortcutClick = onPromotedShortcutClick
        )
    }

    // Strict Section 4 Gate: Never flash permission or empty state before initial permission & scan gate
    if (!hasCheckedPermissions) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(onyxTheme.canvasBackgroundBrush)
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            renderHomeHeader()
        }
        return
    }

    // 1. If permission is not granted and not in an isolated external intent, show Onyx-themed permission card
    if (!hasStoragePermission && !isExternalIntentSession && allVideos.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(onyxTheme.canvasBackgroundBrush)
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            renderHomeHeader()
            OnyxPermissionStateScreen(
                onGrantAccessClick = onRequestPermission,
                onOpenAppSettingsClick = onOpenAppSettings,
                onPickExternalVideoClick = onPickExternalVideo
            )
        }
        return
    }

    // Strict Empty-State Rendering Rule:
    // NEVER compose or display the "No Local Videos Found" screen while isInitialScanComplete == false or isScanning == true
    if ((!isInitialScanComplete || isScanning) && folders.isEmpty() && allVideos.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(onyxTheme.canvasBackgroundBrush)
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            renderHomeHeader()
        }
        return
    }

    // 2. Single-Animatable unified overlay transition between Home Folders and Open Folder Videos.
    // Home Folders stay mounted live underneath (zero scroll reset / zero reload) while Folder Videos
    // (including its "← FolderName" header & FAB) crossfade smoothly in place on tap or Predictive Back.
    val renderFolderOverlay: @Composable (VideoFolder) -> Unit = { displayedFolder ->
        val folderPullRefreshState = rememberPullToRefreshState()
        val folderVideos = remember(displayedFolder.stableFolderKey, displayedFolder.bucketId, folders) {
            folders.firstOrNull {
                it.stableFolderKey == displayedFolder.stableFolderKey ||
                    it.bucketId == displayedFolder.bucketId
            }?.videos.orEmpty()
        }
        val watchedCount = remember(folderVideos) {
            folderVideos.count { it.watchStatus == WatchStatus.WATCHED }
        }
        val folderWatchedSubtitle = if (watchedCount > 0 && folderVideos.isNotEmpty()) {
            stringResource(R.string.watched_ratio_format, watchedCount, folderVideos.size)
        } else {
            null
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(onyxTheme.canvasBackgroundBrush)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                OnyxCleanHeaderBar(
                    title = displayedFolder.name,
                    subtitle = folderWatchedSubtitle,
                    showBackArrow = true,
                    onBackClick = onCloseFolder,
                    showSortAndViewAction = true,
                    onSortAndViewClick = onSortAndViewClick,
                    onMoreClick = onMoreClick
                )
                OnyxPullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = onPullToRefresh,
                    state = folderPullRefreshState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    LaunchedEffect(displayedFolder.bucketId, folderVideos.isEmpty(), isRefreshing, isScanning, isInitialScanComplete) {
                        if (!isRefreshing && !isScanning && isInitialScanComplete && folderVideos.isEmpty() && selectedFolder?.bucketId == displayedFolder.bucketId) {
                            onCloseFolder()
                        }
                    }
                    folderSaveableStateHolder.SaveableStateProvider(key = "home_folder_${displayedFolder.stableFolderKey}") {
                        OnyxVideosCollectionContent(
                            videos = folderVideos,
                            layoutMode = layoutMode,
                            globalSettings = globalSettings,
                            lastPlayedVideo = lastPlayedVideo,
                            selectedVideoUris = selectedVideoUris,
                            favoriteVideoUris = favoriteVideoUris,
                            pinnedVideoUris = pinnedVideoUris,
                            showEmptyState = false,
                            isScrollSyncEnabled = isHomeTabActive,
                            scrollToTopTick = scrollToTopTick,
                            scrollPersistenceKey = "folder_${displayedFolder.stableFolderKey}",
                            getScrollAnchor = getFolderScrollAnchor,
                            onSaveScrollAnchor = onSaveFolderScrollAnchor,
                            onPlayVideo = { video -> onPlayVideo(video, folderVideos) },
                            onToggleSelectVideo = onToggleSelectVideo,
                            onToggleFavorite = onToggleFavorite,
                            onTogglePin = onTogglePinVideo,
                            onAddToPlaylist = onAddToPlaylist,
                            onLockInVault = onLockInVault,
                            onToggleWatched = onToggleWatched,
                            onRenameVideo = onRenameVideo,
                            onDeleteVideo = onDeleteVideo,
                            onInspectVideo = onInspectVideo,
                            onRefreshScan = onRefreshScan,
                            onPickExternalVideo = onPickExternalVideo,
                            onOpenNetworkStream = onOpenNetworkStream
                        )
                    }
                }
            }
            if (folderResumeFabOverlay != null) {
                folderResumeFabOverlay(this, displayedFolder, folderVideos)
            } else {
                resumeFabOverlay?.invoke(this)
            }
        }
    }

    OnyxOverlayTransition(
        targetOverlay = selectedFolder,
        onDismiss = onCloseFolder,
        backEnabled = isFolderBackEnabled,
        isBlockedByOverlay = isBlockedByOverlay,
        overlayKey = { it.stableFolderKey },
        modifier = Modifier.fillMaxSize(),
        overlayContent = renderFolderOverlay,
        backgroundContent = {
            val branchPullRefreshState = rememberPullToRefreshState()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(onyxTheme.canvasBackgroundBrush)
            ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                renderHomeHeader()
                if (isPartialVideoAccess && !isPartialAccessChipDismissed) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(onyxTheme.glassSurfaceColor)
                            .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(14.dp))
                            .clickable { onManagePartialAccess() }
                            .padding(start = 12.dp, end = 6.dp, top = 7.dp, bottom = 7.dp)
                            .testTag("partial_video_access_chip")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VideoLibrary,
                                contentDescription = null,
                                tint = onyxTheme.accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.limited_access_banner),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { isPartialAccessChipDismissed = true },
                            modifier = Modifier
                                .size(28.dp)
                                .testTag("dismiss_partial_video_access_chip")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.cd_dismiss_limited_access),
                                tint = TextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                OnyxPullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = onPullToRefresh,
                    state = branchPullRefreshState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("home_pull_to_refresh_box")
                ) {
                    if (hasStoragePermission && isInitialScanComplete && !isScanning && folders.isEmpty() && allVideos.isEmpty()) {
                        // 3. Root Home view when genuinely empty after scan completion
                        OnyxEmptyStorageScreen(
                            onRescanClick = onRefreshScan,
                            onPickExternalVideoClick = onPickExternalVideo,
                            onOpenNetworkStreamClick = onOpenNetworkStream
                        )
        } else if (viewMode == ViewMode.FILES) {
            OnyxVideosCollectionContent(
                videos = allVideos,
                layoutMode = layoutMode,
                globalSettings = globalSettings,
                lastPlayedVideo = lastPlayedVideo,
                selectedVideoUris = selectedVideoUris,
                favoriteVideoUris = favoriteVideoUris,
                pinnedVideoUris = pinnedVideoUris,
                isScrollSyncEnabled = isHomeTabActive && selectedFolder == null,
                scrollToTopTick = scrollToTopTick,
                scrollPersistenceKey = "all_videos_home",
                getScrollAnchor = getHomeScrollAnchor,
                onSaveScrollAnchor = onSaveHomeScrollAnchor,
                onPlayVideo = { video -> onPlayVideo(video, allVideos) },
                onToggleSelectVideo = onToggleSelectVideo,
                onToggleFavorite = onToggleFavorite,
                onTogglePin = onTogglePinVideo,
                onAddToPlaylist = onAddToPlaylist,
                onLockInVault = onLockInVault,
                onToggleWatched = onToggleWatched,
                onRenameVideo = onRenameVideo,
                onDeleteVideo = onDeleteVideo,
                onInspectVideo = onInspectVideo,
                onRefreshScan = onRefreshScan,
                onPickExternalVideo = onPickExternalVideo,
                onOpenNetworkStream = onOpenNetworkStream
            )
        } else {
            // Home Device Folders: match Settings' measured bottom dock clearance (+ action bar clearance in multi-select)
            val isFolderSelectMode = selectedFolderBucketIds.isNotEmpty()
            val folderBottomPadding = homeMeasuredBottomContentPadding(isSelectionBarActive = isFolderSelectMode)
            var optimisticallyHiddenBucketIds by remember { mutableStateOf(emptySet<String>()) }
            LaunchedEffect(folders) {
                if (optimisticallyHiddenBucketIds.isNotEmpty()) {
                    val liveBuckets = folders.mapTo(HashSet(folders.size)) { it.bucketId }
                    val stillPresent = optimisticallyHiddenBucketIds.filterTo(LinkedHashSet()) { it in liveBuckets }
                    if (stillPresent.size != optimisticallyHiddenBucketIds.size) {
                        optimisticallyHiddenBucketIds = stillPresent
                    }
                }
            }
            LaunchedEffect(optimisticallyHiddenBucketIds) {
                if (optimisticallyHiddenBucketIds.isNotEmpty()) {
                    delay(1500L)
                    optimisticallyHiddenBucketIds = emptySet()
                }
            }
            val visibleFolders = remember(folders, optimisticallyHiddenBucketIds) {
                if (optimisticallyHiddenBucketIds.isEmpty()) {
                    folders
                } else {
                    folders.filterNot { it.bucketId in optimisticallyHiddenBucketIds }
                }
            }
            val (pinnedVisibleFolders, unpinnedVisibleFolders) = remember(visibleFolders, pinnedFolderIds) {
                if (pinnedFolderIds.isEmpty()) {
                    emptyList<VideoFolder>() to visibleFolders
                } else {
                    visibleFolders.partition { it.bucketId in pinnedFolderIds }
                }
            }
            val (keyedPinnedFolders, keyedUnpinnedFolders) = remember(pinnedVisibleFolders, unpinnedVisibleFolders) {
                val sharedCounts = HashMap<String, Int>((pinnedVisibleFolders.size + unpinnedVisibleFolders.size) * 2)
                pinnedVisibleFolders.withUniqueLazyKeys(sharedCounts) { it.stableFolderKey } to
                    unpinnedVisibleFolders.withUniqueLazyKeys(sharedCounts) { it.stableFolderKey }
            }
            val handleSwipeHideFolder: (VideoFolder) -> Unit = remember(onHideFolder) {
                { folder ->
                    optimisticallyHiddenBucketIds = optimisticallyHiddenBucketIds + folder.bucketId
                    onHideFolder(folder)
                }
            }
            val folderContext = LocalContext.current
            val latestVisibleFolders by rememberUpdatedState(visibleFolders)

            when (folderViewMode) {
                FolderViewMode.GLASS_POCKETS -> {
                    val pocketStyle = folderLayoutStyles.glassPockets
                    val isUnboundPocket = pocketStyle == GlassPocketsFolderStyle.UNBOUND
                    LaunchedEffect(foldersGridState) {
                        snapshotFlow {
                            if (foldersGridState.isScrollInProgress) {
                                null
                            } else {
                                foldersGridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
                            }
                        }
                            .distinctUntilChanged()
                            .collectLatest { lastVisibleItemIndex ->
                                if (lastVisibleItemIndex == null) return@collectLatest
                                delay(70L)
                                if (foldersGridState.isScrollInProgress) return@collectLatest
                                val lastFolderIdx = lastVisibleItemIndex - 1
                                val currentFolders = latestVisibleFolders
                                if (lastFolderIdx >= 0 && lastFolderIdx + 1 < currentFolders.size) {
                                    val endIdx = (lastFolderIdx + 4).coerceAtMost(currentFolders.lastIndex)
                                    val upcoming = currentFolders.subList(lastFolderIdx + 1, endIdx + 1).toList()
                                    val frontPrefetchW = 360
                                    val frontPrefetchH = 240
                                    val backPrefetchW = 240
                                    val backPrefetchH = 160
                                    val warmPureGlassBleed = (onyxTheme.isPureGlassActive || onyxTheme.isMaterialExpressive) && onyxTheme.enableFolderEffects
                                    withContext(Dispatchers.IO) {
                                        upcoming.forEach { folder ->
                                            val previews = folder.previewVideos
                                            previews.getOrNull(0)?.let { front ->
                                                if (OnyxThumbnailLoader.getFromMemory(front, frontPrefetchW, frontPrefetchH, isVault = false) == null) {
                                                    OnyxThumbnailLoader.loadThumbnail(folderContext, front, frontPrefetchW, frontPrefetchH, isVault = false)
                                                }
                                                if (warmPureGlassBleed) {
                                                    PocketColorBleedCache.warmForVideo(folderContext, front)
                                                }
                                            }
                                            if (folder.videoCount >= 2) {
                                                previews.getOrNull(1)?.let { mid ->
                                                    if (OnyxThumbnailLoader.getFromMemory(mid, backPrefetchW, backPrefetchH, isVault = false) == null) {
                                                        OnyxThumbnailLoader.loadThumbnail(folderContext, mid, backPrefetchW, backPrefetchH, isVault = false)
                                                    }
                                                }
                                            }
                                            if (folder.videoCount >= 3) {
                                                previews.getOrNull(2)?.let { back ->
                                                    if (OnyxThumbnailLoader.getFromMemory(back, backPrefetchW, backPrefetchH, isVault = false) == null) {
                                                        OnyxThumbnailLoader.loadThumbnail(folderContext, back, backPrefetchW, backPrefetchH, isVault = false)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                    }
                    val itemReducedMotion = rememberOnyxReducedMotion()
                    val itemPlacementSpec = remember(itemReducedMotion) {
                        OnyxMotion.itemPlacementSpec(itemReducedMotion)
                    }
                    OnyxAutoHideScrollStateSync(
                        gridState = foldersGridState,
                        enabled = isHomeTabActive && selectedFolder == null
                    )
                    LazyVerticalGrid(
                        state = foldersGridState,
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(
                            start = if (isUnboundPocket) 0.dp else 16.dp,
                            end = if (isUnboundPocket) 0.dp else 16.dp,
                            top = if (isUnboundPocket) 6.dp else 4.dp,
                            bottom = if (isUnboundPocket) folderBottomPadding + 20.dp else folderBottomPadding
                        ),
                        horizontalArrangement = Arrangement.spacedBy(if (isUnboundPocket) 0.dp else 12.dp),
                        verticalArrangement = Arrangement.spacedBy(if (isUnboundPocket) 6.dp else 14.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("folders_glass_pockets_grid")
                    ) {
                        val pocketItemContentType = "folder_glass_pocket_${pocketStyle.name}"
                        @Composable
                        fun rememberGlassUnboundCardData(folder: VideoFolder): FolioCardData {
                            val localizedVideoCount = pluralStringResource(
                                R.plurals.folder_video_count,
                                folder.videoCount,
                                folder.videoCount
                            )
                            return remember(
                                folder.bucketId,
                                folder.normalizedPath,
                                folder.path,
                                folder.name,
                                folder.videoCount,
                                folder.totalSizeBytes,
                                folder.newVideoCount,
                                folder.containsLastPlayed,
                                folder.previewVideos,
                                globalSettings.showFolderVideoCount,
                                globalSettings.showFolderTotalSize,
                                globalSettings.showFolderNewTag,
                                globalSettings.highlightLastMediaInFolder,
                                localizedVideoCount
                            ) {
                                val previews = folder.previewVideos
                                val subtitleText = formatFolderMetaSubtitle(
                                    folder = folder,
                                    showVideoCount = globalSettings.showFolderVideoCount,
                                    showTotalSize = globalSettings.showFolderTotalSize,
                                    compactUnits = false,
                                    localizedVideoCountLabel = localizedVideoCount
                                )
                                FolioCardData(
                                    bucketId = folder.bucketId,
                                    folderPath = folder.normalizedPath.ifBlank { folder.path },
                                    name = folder.name,
                                    subtitleText = subtitleText,
                                    frontVideo = previews.firstOrNull(),
                                    secondVideo = if (folder.videoCount >= 2) previews.getOrNull(1) else null,
                                    thirdVideo = if (folder.videoCount >= 3) previews.getOrNull(2) else null,
                                    showNew = globalSettings.showFolderNewTag && folder.newVideoCount > 0,
                                    showLast = globalSettings.highlightLastMediaInFolder && folder.containsLastPlayed
                                )
                            }
                        }
                        val renderGlassPocketItem: @Composable (VideoFolder, Boolean, Boolean) -> Unit = { folder, isPinned, isFolderSelected ->
                            val bucketId = folder.bucketId
                            val latestIsFolderSelectMode = rememberUpdatedState(isFolderSelectMode)
                            val latestOnOpenFolder = rememberUpdatedState(onOpenFolder)
                            val latestFolder = rememberUpdatedState(folder)
                            val onCardClick = remember(bucketId, onToggleSelectFolder) {
                                {
                                    if (latestIsFolderSelectMode.value) {
                                        onToggleSelectFolder(bucketId)
                                    } else {
                                        latestOnOpenFolder.value(latestFolder.value)
                                    }
                                }
                            }
                            val onCardLongClick = remember(bucketId, onFolderLongClick) {
                                { onFolderLongClick(latestFolder.value) }
                            }
                            OnyxGlassPocketFolderCard(
                                folder = folder,
                                globalSettings = globalSettings,
                                style = pocketStyle,
                                isSelected = isFolderSelected,
                                isPinned = isPinned,
                                isMultiSelectMode = isFolderSelectMode,
                                onClick = onCardClick,
                                onLongClick = onCardLongClick
                            )
                        }
                        val renderGlassUnboundItem: @Composable (VideoFolder, Boolean, Boolean, androidx.compose.runtime.State<Float>, ((Boolean) -> Unit)?, Float) -> Unit = { folder, isPinned, isFolderSelected, selectionProgressState, onPressChange, baseZIndex ->
                            val bucketId = folder.bucketId
                            val latestIsFolderSelectMode = rememberUpdatedState(isFolderSelectMode)
                            val latestOnOpenFolder = rememberUpdatedState(onOpenFolder)
                            val latestFolder = rememberUpdatedState(folder)
                            val onCardClick = remember(bucketId, onToggleSelectFolder) {
                                {
                                    if (latestIsFolderSelectMode.value) {
                                        onToggleSelectFolder(bucketId)
                                    } else {
                                        latestOnOpenFolder.value(latestFolder.value)
                                    }
                                }
                            }
                            val onCardLongClick = remember(bucketId, onFolderLongClick) {
                                { onFolderLongClick(latestFolder.value) }
                            }
                            val cardProps = rememberGlassUnboundCardData(folder)
                            OnyxGlassPocketUnboundCard(
                                data = cardProps,
                                isSelected = isFolderSelected,
                                isPinned = isPinned,
                                isMultiSelectMode = isFolderSelectMode,
                                onClick = onCardClick,
                                onLongClick = onCardLongClick,
                                selectionProgressState = selectionProgressState,
                                onPressChange = onPressChange,
                                usesScatterRow = true,
                                baseZIndex = baseZIndex
                            )
                        }
                        val renderGlassUnboundSection: (List<Pair<VideoFolder, String>>, Boolean, String) -> Unit = { sectionFolders, isPinnedSection, keyPrefix ->
                            val pairedRows = sectionFolders.chunked(2)
                            val allowOverlaps = computeUnboundRowOverlapAllowList(
                                rowKeys = pairedRows.map { row ->
                                    val l = row[0].first
                                    val r = row.getOrNull(1)?.first
                                    val lk = "${l.normalizedPath.ifBlank { l.path }}|${r?.let { it.normalizedPath.ifBlank { it.path } } ?: "SINGLE"}"
                                    val rk = if (r != null) "${l.bucketId}|${r.bucketId}" else ""
                                    lk to rk
                                },
                                domainSalt = GLASS_UNBOUND_SALT
                            )
                            val indexedRows = pairedRows.mapIndexed { idx, row -> row to allowOverlaps[idx] }
                            items(
                                items = indexedRows,
                                key = { (row, _) -> "${keyPrefix}_${row.joinToString("_") { it.second }}" },
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = { "folder_glass_pocket_UNBOUND_ROW" }
                            ) { (row, allowOverlap) ->
                                val leftFolder = row[0].first
                                val rightFolder = row.getOrNull(1)?.first
                                val leftCardData = rememberGlassUnboundCardData(leftFolder)
                                val rightCardData = rightFolder?.let { rememberGlassUnboundCardData(it) }

                                val leftSelected = if (selectedFolderBucketIds.isEmpty()) false else leftFolder.bucketId in selectedFolderBucketIds
                                val rightSelected = if (rightFolder == null || selectedFolderBucketIds.isEmpty()) false else rightFolder.bucketId in selectedFolderBucketIds

                                val leftSelProgress = rememberFolderSelectionProgress(leftSelected)
                                val rightSelProgress = rememberFolderSelectionProgress(rightSelected)

                                var leftPressed by remember(leftFolder.bucketId) { mutableStateOf(false) }
                                var rightPressed by remember(rightFolder?.bucketId) { mutableStateOf(false) }
                                val onLeftPress = remember(leftFolder.bucketId) { { pressed: Boolean -> leftPressed = pressed } }
                                val onRightPress = remember(rightFolder?.bucketId) { { pressed: Boolean -> rightPressed = pressed } }

                                val latestLeftSel = rememberUpdatedState(leftSelected)
                                val latestRightSel = rememberUpdatedState(rightSelected)
                                val latestLeftPressed = rememberUpdatedState(leftPressed)
                                val latestRightPressed = rememberUpdatedState(rightPressed)
                                val rowElevated by remember {
                                    derivedStateOf {
                                        latestLeftSel.value ||
                                            latestRightSel.value ||
                                            latestLeftPressed.value ||
                                            latestRightPressed.value ||
                                            leftSelProgress.value > 0.005f ||
                                            rightSelProgress.value > 0.005f
                                    }
                                }

                                FolioSleeveScatterRow(
                                    domainSalt = GLASS_UNBOUND_SALT,
                                    allowOverlap = allowOverlap,
                                    leftData = leftCardData,
                                    leftIsSelected = leftSelected,
                                    leftIsPressed = leftPressed,
                                    leftSelectionProgress = leftSelProgress,
                                    leftContent = { baseZ ->
                                        renderGlassUnboundItem(
                                            leftFolder,
                                            isPinnedSection,
                                            leftSelected,
                                            leftSelProgress,
                                            onLeftPress,
                                            baseZ
                                        )
                                    },
                                    rightData = rightCardData,
                                    rightIsSelected = rightSelected,
                                    rightIsPressed = rightPressed,
                                    rightSelectionProgress = rightSelProgress,
                                    rightContent = if (rightFolder != null) {
                                        { baseZ ->
                                            renderGlassUnboundItem(
                                                rightFolder,
                                                isPinnedSection,
                                                rightSelected,
                                                rightSelProgress,
                                                onRightPress,
                                                baseZ
                                            )
                                        }
                                    } else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .zIndex(if (rowElevated) 20f else 0f)
                                        .animateItem(
                                            fadeInSpec = null,
                                            fadeOutSpec = null,
                                            placementSpec = itemPlacementSpec
                                        )
                                )
                            }
                        }
                        if (keyedPinnedFolders.isNotEmpty()) {
                            item(
                                key = "folders_header_pinned_glass_pockets",
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = "section_header"
                            ) {
                                OnyxSectionOverlineHeader(
                                    title = stringResource(R.string.section_pinned),
                                    horizontalPadding = if (isUnboundPocket) 16.dp else 0.dp,
                                    topPadding = 4.dp,
                                    bottomPadding = if (isUnboundPocket) 12.dp else 2.dp
                                )
                            }
                            if (isUnboundPocket) {
                                renderGlassUnboundSection(keyedPinnedFolders, true, "glass_unbound_pinned_row")
                            } else {
                                items(keyedPinnedFolders, key = { it.second }, contentType = { pocketItemContentType }) { (folder, _) ->
                                    val isSelected = if (selectedFolderBucketIds.isEmpty()) false else folder.bucketId in selectedFolderBucketIds
                                    Box(
                                        modifier = Modifier
                                            .zIndex(if (isSelected) 20f else 0f)
                                            .animateItem(
                                                fadeInSpec = null,
                                                fadeOutSpec = null,
                                                placementSpec = itemPlacementSpec
                                            )
                                    ) {
                                        renderGlassPocketItem(folder, true, isSelected)
                                    }
                                }
                            }
                        }
                        if (keyedUnpinnedFolders.isNotEmpty()) {
                            item(
                                key = "folders_header_glass_pockets",
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = "section_header"
                            ) {
                                OnyxSectionOverlineHeader(
                                    title = stringResource(R.string.section_device_folders),
                                    horizontalPadding = if (isUnboundPocket) 16.dp else 0.dp,
                                    topPadding = if (isUnboundPocket) 16.dp else 4.dp,
                                    bottomPadding = if (isUnboundPocket) 12.dp else 2.dp
                                )
                            }
                            if (isUnboundPocket) {
                                renderGlassUnboundSection(keyedUnpinnedFolders, false, "glass_unbound_row")
                            } else {
                                items(keyedUnpinnedFolders, key = { it.second }, contentType = { pocketItemContentType }) { (folder, _) ->
                                    val isSelected = if (selectedFolderBucketIds.isEmpty()) false else folder.bucketId in selectedFolderBucketIds
                                    Box(
                                        modifier = Modifier
                                            .zIndex(if (isSelected) 20f else 0f)
                                            .animateItem(
                                                fadeInSpec = null,
                                                fadeOutSpec = null,
                                                placementSpec = itemPlacementSpec
                                            )
                                    ) {
                                        renderGlassPocketItem(folder, false, isSelected)
                                    }
                                }
                            }
                        }
                    }
                }

                FolderViewMode.FOLIO -> {
                    val folioStyle = folderLayoutStyles.folio
                    val isMiniFolio = folioStyle == FolioFolderStyle.MINI
                    val folioColumnCount = if (isMiniFolio) 3 else 2
                    key(folioColumnCount) {
                        val activeFolioGridState = foldersGridState
                        LaunchedEffect(activeFolioGridState, isMiniFolio) {
                            snapshotFlow {
                                if (activeFolioGridState.isScrollInProgress) {
                                    null
                                } else {
                                    activeFolioGridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
                                }
                            }
                                .distinctUntilChanged()
                                .collectLatest { lastVisibleItemIndex ->
                                    if (lastVisibleItemIndex == null) return@collectLatest
                                    delay(70L)
                                    if (activeFolioGridState.isScrollInProgress) return@collectLatest
                                    val lastFolderIdx = lastVisibleItemIndex - 1
                                    val currentFolders = latestVisibleFolders
                                    if (lastFolderIdx >= 0 && lastFolderIdx + 1 < currentFolders.size) {
                                        val prefetchCount = if (isMiniFolio) 6 else 4
                                        val endIdx = (lastFolderIdx + prefetchCount).coerceAtMost(currentFolders.lastIndex)
                                        val upcoming = currentFolders.subList(lastFolderIdx + 1, endIdx + 1).toList()
                                        val frontW = if (isMiniFolio) 260 else 360
                                        val frontH = if (isMiniFolio) 180 else 240
                                        val backW = if (isMiniFolio) 180 else 240
                                        val backH = if (isMiniFolio) 120 else 160
                                        val warmPureGlassBleed = (onyxTheme.isPureGlassActive || onyxTheme.isMaterialExpressive) && onyxTheme.enableFolderEffects
                                        withContext(Dispatchers.IO) {
                                            upcoming.forEach { folder ->
                                                val previews = folder.previewVideos
                                                previews.getOrNull(0)?.let { front ->
                                                    if (OnyxThumbnailLoader.getFromMemory(front, frontW, frontH, isVault = false) == null) {
                                                        OnyxThumbnailLoader.loadThumbnail(folderContext, front, frontW, frontH, isVault = false)
                                                    }
                                                    if (warmPureGlassBleed) {
                                                        PocketColorBleedCache.warmForVideo(folderContext, front)
                                                    }
                                                }
                                                if (folder.videoCount >= 2) {
                                                    previews.getOrNull(1)?.let { mid ->
                                                        if (OnyxThumbnailLoader.getFromMemory(mid, backW, backH, isVault = false) == null) {
                                                            OnyxThumbnailLoader.loadThumbnail(folderContext, mid, backW, backH, isVault = false)
                                                        }
                                                    }
                                                }
                                                if (folder.videoCount >= 3) {
                                                    previews.getOrNull(2)?.let { back ->
                                                        if (OnyxThumbnailLoader.getFromMemory(back, backW, backH, isVault = false) == null) {
                                                            OnyxThumbnailLoader.loadThumbnail(folderContext, back, backW, backH, isVault = false)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                        }
                        OnyxAutoHideScrollStateSync(
                            gridState = activeFolioGridState,
                            enabled = isHomeTabActive && selectedFolder == null
                        )
                            val isClassicFolio = folioStyle == FolioFolderStyle.CLASSIC
                            val isUnboundFolio = folioStyle == FolioFolderStyle.UNBOUND
                            val itemReducedMotion = rememberOnyxReducedMotion()
                            val itemPlacementSpec = remember(itemReducedMotion) {
                                OnyxMotion.itemPlacementSpec(itemReducedMotion)
                            }
                            val folioBottomPadding = if (isUnboundFolio) {
                                folderBottomPadding + 24.dp
                            } else {
                                folderBottomPadding
                            }
                            LazyVerticalGrid(
                                state = activeFolioGridState,
                                columns = GridCells.Fixed(folioColumnCount),
                                userScrollEnabled = true,
                                contentPadding = PaddingValues(
                                    start = if (isUnboundFolio) 0.dp else 16.dp,
                                    end = if (isUnboundFolio) 0.dp else 16.dp,
                                    top = if (isUnboundFolio) 8.dp else 4.dp,
                                    bottom = folioBottomPadding
                                ),
                                horizontalArrangement = Arrangement.spacedBy(
                                    when {
                                        isMiniFolio -> 10.dp
                                        isUnboundFolio -> 0.dp
                                        else -> 12.dp
                                    }
                                ),
                                verticalArrangement = Arrangement.spacedBy(
                                    when {
                                        isMiniFolio -> 10.dp
                                        isClassicFolio -> 18.dp
                                        isUnboundFolio -> 18.dp
                                        else -> 14.dp
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("folders_folio_grid")
                            ) {
                            val itemContentType = "folder_folio_${folioStyle.name}"
                            @Composable
                            fun rememberFolioCardData(folder: VideoFolder): FolioCardData {
                                val localizedVideoCount = pluralStringResource(
                                    R.plurals.video_count,
                                    folder.videoCount,
                                    folder.videoCount
                                )
                                return remember(
                                    folder.bucketId,
                                    folder.normalizedPath,
                                    folder.path,
                                    folder.name,
                                    folder.videoCount,
                                    folder.totalSizeBytes,
                                    folder.newVideoCount,
                                    folder.containsLastPlayed,
                                    folder.previewVideos,
                                    isMiniFolio,
                                    globalSettings.showFolderVideoCount,
                                    globalSettings.showFolderTotalSize,
                                    globalSettings.showFolderNewTag,
                                    globalSettings.highlightLastMediaInFolder,
                                    localizedVideoCount
                                ) {
                                    val previews = folder.previewVideos
                                    val subtitleText = if (isMiniFolio) {
                                        if (globalSettings.showFolderVideoCount) {
                                            localizedVideoCount
                                        } else {
                                            ""
                                        }
                                    } else {
                                        formatFolderMetaSubtitle(
                                            folder = folder,
                                            showVideoCount = globalSettings.showFolderVideoCount,
                                            showTotalSize = globalSettings.showFolderTotalSize,
                                            compactUnits = false,
                                            localizedVideoCountLabel = localizedVideoCount
                                        )
                                    }
                                    FolioCardData(
                                        bucketId = folder.bucketId,
                                        folderPath = folder.normalizedPath.ifBlank { folder.path },
                                        name = folder.name,
                                        subtitleText = subtitleText,
                                        frontVideo = previews.firstOrNull(),
                                        secondVideo = if (folder.videoCount >= 2) previews.getOrNull(1) else null,
                                        thirdVideo = if (folder.videoCount >= 3) previews.getOrNull(2) else null,
                                        showNew = globalSettings.showFolderNewTag && folder.newVideoCount > 0,
                                        showLast = globalSettings.highlightLastMediaInFolder && folder.containsLastPlayed
                                    )
                                }
                            }
                            val renderFolioItem: @Composable (VideoFolder, Boolean, Boolean, androidx.compose.runtime.State<Float>, Int, ((Boolean) -> Unit)?, Boolean, Float) -> Unit = { folder, isPinned, isFolderSelected, selectionProgressState, sleeveColumnIndex, onSleevePressChange, sleeveUsesScatterRow, sleeveBaseZIndex ->
                                val bucketId = folder.bucketId
                                val latestIsFolderSelectMode = rememberUpdatedState(isFolderSelectMode)
                                val latestOnOpenFolder = rememberUpdatedState(onOpenFolder)
                                val latestFolder = rememberUpdatedState(folder)
                                val onCardClick = remember(bucketId, onToggleSelectFolder) {
                                    {
                                        if (latestIsFolderSelectMode.value) {
                                            onToggleSelectFolder(bucketId)
                                        } else {
                                            latestOnOpenFolder.value(latestFolder.value)
                                        }
                                    }
                                }
                                val onCardLongClick = remember(bucketId, onFolderLongClick) {
                                    { onFolderLongClick(latestFolder.value) }
                                }
                                val cardProps = rememberFolioCardData(folder)
                                OnyxFolioFolderCard(
                                    data = cardProps,
                                    style = folioStyle,
                                    isSelected = isFolderSelected,
                                    isPinned = isPinned,
                                    isMultiSelectMode = isFolderSelectMode,
                                    onClick = onCardClick,
                                    onLongClick = onCardLongClick,
                                    selectionProgressState = selectionProgressState,
                                    sleeveColumnIndex = sleeveColumnIndex,
                                    onSleevePressChange = onSleevePressChange,
                                    sleeveUsesScatterRow = sleeveUsesScatterRow,
                                    sleeveBaseZIndex = sleeveBaseZIndex
                                )
                            }
                            val renderSleeveScatterSection: (List<Pair<VideoFolder, String>>, Boolean, String) -> Unit = { sectionFolders, isPinnedSection, keyPrefix ->
                                val pairedRows = sectionFolders.chunked(2)
                                items(
                                    items = pairedRows,
                                    key = { row -> "${keyPrefix}_${row.joinToString("_") { it.second }}" },
                                    span = { GridItemSpan(maxLineSpan) },
                                    contentType = { "folder_folio_UNBOUND_ROW" }
                                ) { row ->
                                    val leftFolder = row[0].first
                                    val rightFolder = row.getOrNull(1)?.first
                                    val leftCardData = rememberFolioCardData(leftFolder)
                                    val rightCardData = rightFolder?.let { rememberFolioCardData(it) }

                                    val leftSelected = if (selectedFolderBucketIds.isEmpty()) false else leftFolder.bucketId in selectedFolderBucketIds
                                    val rightSelected = if (rightFolder == null || selectedFolderBucketIds.isEmpty()) false else rightFolder.bucketId in selectedFolderBucketIds

                                    val leftSelProgress = rememberFolderSelectionProgress(leftSelected)
                                    val rightSelProgress = rememberFolderSelectionProgress(rightSelected)

                                    var leftPressed by remember(leftFolder.bucketId) { mutableStateOf(false) }
                                    var rightPressed by remember(rightFolder?.bucketId) { mutableStateOf(false) }
                                    val onLeftPress = remember(leftFolder.bucketId) { { pressed: Boolean -> leftPressed = pressed } }
                                    val onRightPress = remember(rightFolder?.bucketId) { { pressed: Boolean -> rightPressed = pressed } }

                                    FolioSleeveScatterRow(
                                        domainSalt = FOLIO_UNBOUND_SALT,
                                        leftData = leftCardData,
                                        leftIsSelected = leftSelected,
                                        leftIsPressed = leftPressed,
                                        leftSelectionProgress = leftSelProgress,
                                        leftContent = { baseZ ->
                                            renderFolioItem(
                                                leftFolder,
                                                isPinnedSection,
                                                leftSelected,
                                                leftSelProgress,
                                                0,
                                                onLeftPress,
                                                true,
                                                baseZ
                                            )
                                        },
                                        rightData = rightCardData,
                                        rightIsSelected = rightSelected,
                                        rightIsPressed = rightPressed,
                                        rightSelectionProgress = rightSelProgress,
                                        rightContent = if (rightFolder != null) {
                                            { baseZ ->
                                                renderFolioItem(
                                                    rightFolder,
                                                    isPinnedSection,
                                                    rightSelected,
                                                    rightSelProgress,
                                                    1,
                                                    onRightPress,
                                                    true,
                                                    baseZ
                                                )
                                            }
                                        } else null,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .animateItem(
                                                fadeInSpec = null,
                                                fadeOutSpec = null,
                                                placementSpec = itemPlacementSpec
                                            )
                                    )
                                }
                            }
                            if (keyedPinnedFolders.isNotEmpty()) {
                                item(
                                    key = "folders_header_pinned_folio",
                                    span = { GridItemSpan(maxLineSpan) },
                                    contentType = "section_header"
                                ) {
                                    OnyxSectionOverlineHeader(
                                        title = stringResource(R.string.section_pinned),
                                        horizontalPadding = if (isUnboundFolio) 16.dp else 0.dp,
                                        topPadding = 4.dp,
                                        bottomPadding = if (isUnboundFolio) 12.dp else 2.dp
                                    )
                                }
                                if (isUnboundFolio) {
                                    renderSleeveScatterSection(keyedPinnedFolders, true, "folio_unbound_pinned_row")
                                } else {
                                    itemsIndexed(keyedPinnedFolders, key = { _, pair -> pair.second }, contentType = { _, _ -> itemContentType }) { _, (folder, _) ->
                                        val isSelected = if (selectedFolderBucketIds.isEmpty()) false else folder.bucketId in selectedFolderBucketIds
                                        val selectionProgressState = rememberFolderSelectionProgress(isSelected)
                                        val latestIsSelected = rememberUpdatedState(isSelected)
                                        val isElevated by remember {
                                            derivedStateOf { latestIsSelected.value || selectionProgressState.value > 0.005f }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .zIndex(if (isElevated) 20f else 0f)
                                                .animateItem(
                                                    fadeInSpec = null,
                                                    fadeOutSpec = null,
                                                    placementSpec = itemPlacementSpec
                                                )
                                        ) {
                                            renderFolioItem(folder, true, isSelected, selectionProgressState, 0, null, false, 0f)
                                        }
                                    }
                                }
                            }
                            if (keyedUnpinnedFolders.isNotEmpty()) {
                                item(
                                    key = "folders_header_folio",
                                    span = { GridItemSpan(maxLineSpan) },
                                    contentType = "section_header"
                                ) {
                                    OnyxSectionOverlineHeader(
                                        title = stringResource(R.string.section_device_folders),
                                        horizontalPadding = if (isUnboundFolio) 16.dp else 0.dp,
                                        topPadding = if (isUnboundFolio) 16.dp else 4.dp,
                                        bottomPadding = if (isUnboundFolio) 12.dp else 2.dp
                                    )
                                }
                                if (isUnboundFolio) {
                                    renderSleeveScatterSection(keyedUnpinnedFolders, false, "folio_unbound_row")
                                } else {
                                    itemsIndexed(keyedUnpinnedFolders, key = { _, pair -> pair.second }, contentType = { _, _ -> itemContentType }) { _, (folder, _) ->
                                        val isSelected = if (selectedFolderBucketIds.isEmpty()) false else folder.bucketId in selectedFolderBucketIds
                                        val selectionProgressState = rememberFolderSelectionProgress(isSelected)
                                        val latestIsSelected = rememberUpdatedState(isSelected)
                                        val isElevated by remember {
                                            derivedStateOf { latestIsSelected.value || selectionProgressState.value > 0.005f }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .zIndex(if (isElevated) 20f else 0f)
                                                .animateItem(
                                                    fadeInSpec = null,
                                                    fadeOutSpec = null,
                                                    placementSpec = itemPlacementSpec
                                                )
                                        ) {
                                            renderFolioItem(folder, false, isSelected, selectionProgressState, 0, null, false, 0f)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                FolderViewMode.CLEAN_LIST,
                FolderViewMode.COMPACT_LIST -> {
                    val compactFolder = folderViewMode == FolderViewMode.COMPACT_LIST
                    val cleanStyle = folderLayoutStyles.cleanList
                    val compactStyle = folderLayoutStyles.compactList
                    val isSleeveClean = !compactFolder && cleanStyle == CleanListFolderStyle.SLEEVE
                    if (isSleeveClean) {
                        LaunchedEffect(foldersGridState) {
                            snapshotFlow {
                                if (foldersGridState.isScrollInProgress) {
                                    null
                                } else {
                                    foldersGridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
                                }
                            }
                                .distinctUntilChanged()
                                .collectLatest { lastVisibleItemIndex ->
                                    if (lastVisibleItemIndex == null) return@collectLatest
                                    delay(70L)
                                    if (foldersGridState.isScrollInProgress) return@collectLatest
                                    val lastFolderIdx = lastVisibleItemIndex - 1
                                    val currentFolders = latestVisibleFolders
                                    if (lastFolderIdx >= 0 && lastFolderIdx + 1 < currentFolders.size) {
                                        val endIdx = (lastFolderIdx + 4).coerceAtMost(currentFolders.lastIndex)
                                        val upcoming = currentFolders.subList(lastFolderIdx + 1, endIdx + 1).toList()
                                        val frontPrefetchW = 360
                                        val frontPrefetchH = 240
                                        val backPrefetchW = 240
                                        val backPrefetchH = 160
                                        val warmPureGlassBleed = (onyxTheme.isPureGlassActive || onyxTheme.isMaterialExpressive) && onyxTheme.enableFolderEffects
                                        withContext(Dispatchers.IO) {
                                            upcoming.forEach { folder ->
                                                val previews = folder.previewVideos
                                                previews.getOrNull(0)?.let { front ->
                                                    if (OnyxThumbnailLoader.getFromMemory(front, frontPrefetchW, frontPrefetchH, isVault = false) == null) {
                                                        OnyxThumbnailLoader.loadThumbnail(folderContext, front, frontPrefetchW, frontPrefetchH, isVault = false)
                                                    }
                                                    if (warmPureGlassBleed) {
                                                        PocketColorBleedCache.warmForVideo(folderContext, front)
                                                    }
                                                }
                                                if (folder.videoCount >= 2) {
                                                    previews.getOrNull(1)?.let { mid ->
                                                        if (OnyxThumbnailLoader.getFromMemory(mid, backPrefetchW, backPrefetchH, isVault = false) == null) {
                                                            OnyxThumbnailLoader.loadThumbnail(folderContext, mid, backPrefetchW, backPrefetchH, isVault = false)
                                                        }
                                                    }
                                                }
                                                if (folder.videoCount >= 3) {
                                                    previews.getOrNull(2)?.let { back ->
                                                        if (OnyxThumbnailLoader.getFromMemory(back, backPrefetchW, backPrefetchH, isVault = false) == null) {
                                                            OnyxThumbnailLoader.loadThumbnail(folderContext, back, backPrefetchW, backPrefetchH, isVault = false)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                        }
                        val itemReducedMotion = rememberOnyxReducedMotion()
                        val itemPlacementSpec = remember(itemReducedMotion) {
                            OnyxMotion.itemPlacementSpec(itemReducedMotion)
                        }
                        OnyxAutoHideScrollStateSync(
                            gridState = foldersGridState,
                            enabled = isHomeTabActive && selectedFolder == null
                        )
                        LazyVerticalGrid(
                            state = foldersGridState,
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = folderBottomPadding
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("folders_clean_sleeve_grid")
                        ) {
                            val renderSleeveItem: @Composable (VideoFolder, Boolean, Boolean) -> Unit = { folder, isPinned, isFolderSelected ->
                                val bucketId = folder.bucketId
                                val latestIsFolderSelectMode = rememberUpdatedState(isFolderSelectMode)
                                val latestOnOpenFolder = rememberUpdatedState(onOpenFolder)
                                val latestFolder = rememberUpdatedState(folder)
                                val onCardClick = remember(bucketId, onToggleSelectFolder) {
                                    {
                                        if (latestIsFolderSelectMode.value) {
                                            onToggleSelectFolder(bucketId)
                                        } else {
                                            latestOnOpenFolder.value(latestFolder.value)
                                        }
                                    }
                                }
                                val onCardLongClick = remember(bucketId, onFolderLongClick) {
                                    { onFolderLongClick(latestFolder.value) }
                                }
                                SleevePocketFolderCard(
                                    folder = folder,
                                    globalSettings = globalSettings,
                                    isSelected = isFolderSelected,
                                    isPinned = isPinned,
                                    isMultiSelectMode = isFolderSelectMode,
                                    onClick = onCardClick,
                                    onLongClick = onCardLongClick
                                )
                            }
                            if (keyedPinnedFolders.isNotEmpty()) {
                                item(
                                    key = "folders_header_pinned_clean_sleeve",
                                    span = { GridItemSpan(maxLineSpan) },
                                    contentType = "section_header"
                                ) {
                                    OnyxSectionOverlineHeader(
                                        title = stringResource(R.string.section_pinned),
                                        horizontalPadding = 0.dp,
                                        topPadding = 4.dp,
                                        bottomPadding = 2.dp
                                    )
                                }
                                items(keyedPinnedFolders, key = { it.second }, contentType = { "folder_clean_SLEEVE" }) { (folder, _) ->
                                    val isSelected = if (selectedFolderBucketIds.isEmpty()) false else folder.bucketId in selectedFolderBucketIds
                                    Box(
                                        modifier = Modifier
                                            .zIndex(if (isSelected) 20f else 0f)
                                            .animateItem(
                                                fadeInSpec = null,
                                                fadeOutSpec = null,
                                                placementSpec = itemPlacementSpec
                                            )
                                    ) {
                                        renderSleeveItem(folder, true, isSelected)
                                    }
                                }
                            }
                            if (keyedUnpinnedFolders.isNotEmpty()) {
                                item(
                                    key = "folders_header_clean_sleeve",
                                    span = { GridItemSpan(maxLineSpan) },
                                    contentType = "section_header"
                                ) {
                                    OnyxSectionOverlineHeader(
                                        title = stringResource(R.string.section_device_folders),
                                        horizontalPadding = 0.dp,
                                        topPadding = 4.dp,
                                        bottomPadding = 2.dp
                                    )
                                }
                                items(keyedUnpinnedFolders, key = { it.second }, contentType = { "folder_clean_SLEEVE" }) { (folder, _) ->
                                    val isSelected = if (selectedFolderBucketIds.isEmpty()) false else folder.bucketId in selectedFolderBucketIds
                                    Box(
                                        modifier = Modifier
                                            .zIndex(if (isSelected) 20f else 0f)
                                            .animateItem(
                                                fadeInSpec = null,
                                                fadeOutSpec = null,
                                                placementSpec = itemPlacementSpec
                                            )
                                    ) {
                                        renderSleeveItem(folder, false, isSelected)
                                    }
                                }
                            }
                        }
                    } else {
                        val isTextOnlyCompact = compactFolder && compactStyle == CompactListFolderStyle.TEXT_ONLY
                        val dividerStartPadding = when {
                            compactFolder && compactStyle == CompactListFolderStyle.FOLDER_ICON -> 16.dp + 46.dp + 13.dp
                            compactFolder -> 16.dp + (onyxTheme.rowFolderThumbWidth * 0.85f).coerceAtLeast(54.dp) + 14.dp
                            cleanStyle == CleanListFolderStyle.SNUG -> 16.dp + (onyxTheme.rowFolderThumbWidth * 0.80f).coerceIn(74.dp, 80.dp) + 12.dp
                            else -> 16.dp + onyxTheme.rowFolderThumbWidth + 14.dp
                        }
                        LaunchedEffect(foldersListState, isTextOnlyCompact) {
                            if (isTextOnlyCompact) return@LaunchedEffect
                            snapshotFlow {
                                if (foldersListState.isScrollInProgress) {
                                    null
                                } else {
                                    foldersListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
                                }
                            }
                                .distinctUntilChanged()
                                .collectLatest { lastVisibleItemIndex ->
                                    if (lastVisibleItemIndex == null) return@collectLatest
                                    delay(70L)
                                    if (foldersListState.isScrollInProgress) return@collectLatest
                                    val lastFolderIdx = lastVisibleItemIndex - 1
                                    val currentFolders = latestVisibleFolders
                                    if (lastFolderIdx >= 0 && lastFolderIdx + 1 < currentFolders.size) {
                                        val endIdx = (lastFolderIdx + 4).coerceAtMost(currentFolders.lastIndex)
                                        val upcoming = currentFolders.subList(lastFolderIdx + 1, endIdx + 1).toList()
                                        val warmPureGlassBleed = (onyxTheme.isPureGlassActive || onyxTheme.isMaterialExpressive) && onyxTheme.enableFolderEffects
                                        withContext(Dispatchers.IO) {
                                            upcoming.forEach { folder ->
                                                folder.latestVideo?.let { front ->
                                                    if (OnyxThumbnailLoader.getFromMemory(front, 320, 240, isVault = false) == null) {
                                                        OnyxThumbnailLoader.loadThumbnail(folderContext, front, 320, 240, isVault = false)
                                                    }
                                                    if (warmPureGlassBleed) {
                                                        PocketColorBleedCache.warmForVideo(folderContext, front)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                        }
                        val itemReducedMotion = rememberOnyxReducedMotion()
                        val itemPlacementSpec = remember(itemReducedMotion) {
                            OnyxMotion.itemPlacementSpec(itemReducedMotion)
                        }
                        OnyxAutoHideScrollStateSync(
                            listState = foldersListState,
                            enabled = isHomeTabActive && selectedFolder == null
                        )
                        LazyColumn(
                            state = foldersListState,
                            contentPadding = PaddingValues(bottom = folderBottomPadding),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("folders_list")
                        ) {
                            val renderListFolderItem: @Composable androidx.compose.foundation.lazy.LazyItemScope.(VideoFolder, Boolean, LibraryListSegment) -> Unit = { folder, isPinned, segment ->
                                val isFolderSelected = folder.bucketId in selectedFolderBucketIds
                                val swipeBaseCtx = LocalContext.current
                                val swipeLocalizedCtx = remember(swipeBaseCtx) {
                                    OnyxLocaleManager.getLocalizedContext(swipeBaseCtx)
                                }
                                val rightFolderAction = remember(
                                    swipeLocalizedCtx,
                                    globalSettings.folderSwipeRightAction,
                                    folder,
                                    onPlayFolder,
                                    handleSwipeHideFolder,
                                    onMarkFolderWatched,
                                    onInspectFolder
                                ) {
                                    buildFolderSwipeAction(
                                        context = swipeLocalizedCtx,
                                        action = globalSettings.folderSwipeRightAction,
                                        folder = folder,
                                        onPlayFolder = onPlayFolder,
                                        onHideFolder = handleSwipeHideFolder,
                                        onMarkFolderWatched = onMarkFolderWatched,
                                        onInspectFolder = onInspectFolder
                                    )
                                }
                                val leftFolderAction = remember(
                                    swipeLocalizedCtx,
                                    globalSettings.folderSwipeLeftAction,
                                    folder,
                                    onPlayFolder,
                                    handleSwipeHideFolder,
                                    onMarkFolderWatched,
                                    onInspectFolder
                                ) {
                                    buildFolderSwipeAction(
                                        context = swipeLocalizedCtx,
                                        action = globalSettings.folderSwipeLeftAction,
                                        folder = folder,
                                        onPlayFolder = onPlayFolder,
                                        onHideFolder = handleSwipeHideFolder,
                                        onMarkFolderWatched = onMarkFolderWatched,
                                        onInspectFolder = onInspectFolder
                                    )
                                }
                                val onRowClick = remember(folder, isFolderSelectMode, onToggleSelectFolder, onOpenFolder) {
                                    {
                                        if (isFolderSelectMode) {
                                            onToggleSelectFolder(folder.bucketId)
                                        } else {
                                            onOpenFolder(folder)
                                        }
                                    }
                                }
                                val onRowLongClick = remember(folder, onFolderLongClick) {
                                    { onFolderLongClick(folder) }
                                }
                                Column(
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = null,
                                        fadeOutSpec = null,
                                        placementSpec = itemPlacementSpec
                                    )
                                ) {
                                    OnyxSwipeActionRow(
                                        enabled = globalSettings.listSwipeGesturesEnabled &&
                                            globalSettings.swipeHomeFoldersEnabled &&
                                            !isFolderSelectMode &&
                                            (rightFolderAction != null || leftFolderAction != null),
                                        startAction = rightFolderAction,
                                        endAction = leftFolderAction,
                                        pillCornerRadius = if (onyxTheme.isMaterialExpressive) 20.dp else 16.dp
                                    ) {
                                        OnyxBorderlessFolderRow(
                                            folder = folder,
                                            compact = compactFolder,
                                            useFilmDeckThumbnail = !compactFolder,
                                            cleanListStyle = cleanStyle,
                                            compactListStyle = compactStyle,
                                            globalSettings = globalSettings,
                                            isSelected = isFolderSelected,
                                            isPinned = isPinned,
                                            isMultiSelectMode = isFolderSelectMode,
                                            segment = segment,
                                            onClick = onRowClick,
                                            onLongClick = onRowLongClick
                                        )
                                    }
                                    if (!isTextOnlyCompact && !onyxTheme.isMaterialExpressive) {
                                        HorizontalDivider(
                                            color = OnyxHairlineDivider,
                                            thickness = 0.5.dp,
                                            modifier = Modifier.padding(
                                                start = dividerStartPadding,
                                                end = 16.dp
                                            )
                                        )
                                    }
                                }
                            }
                            val listItemContentType = if (compactFolder) {
                                "folder_compact_${compactStyle.name}"
                            } else {
                                "folder_clean_${cleanStyle.name}"
                            }
                            if (keyedPinnedFolders.isNotEmpty()) {
                                item(key = "folders_header_pinned_list", contentType = "section_header") {
                                    OnyxSectionOverlineHeader(title = stringResource(R.string.section_pinned))
                                }
                                itemsIndexed(keyedPinnedFolders, key = { _, item -> item.second }, contentType = { _, _ -> listItemContentType }) { index, (folder, _) ->
                                    renderListFolderItem(folder, true, resolveLibraryListSegment(index, keyedPinnedFolders.size))
                                }
                            }
                            if (keyedUnpinnedFolders.isNotEmpty()) {
                                item(key = "folders_header_list", contentType = "section_header") {
                                    OnyxSectionOverlineHeader(title = stringResource(R.string.section_device_folders))
                                }
                                itemsIndexed(keyedUnpinnedFolders, key = { _, item -> item.second }, contentType = { _, _ -> listItemContentType }) { index, (folder, _) ->
                                    renderListFolderItem(folder, false, resolveLibraryListSegment(index, keyedUnpinnedFolders.size))
                                }
                            }
                        }
                    }
                }
            }
        }
                }
            }
            resumeFabOverlay?.invoke(this)
            }
        }
    )
}

@Composable
private fun homeMeasuredBottomContentPadding(isSelectionBarActive: Boolean): Dp {
    val dockBottomClearance = LocalOnyxDockBottomClearance.current
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val measuredDockPadding = if (dockBottomClearance > 0.dp) {
        dockBottomClearance + 28.dp
    } else {
        navBarInset + 24.dp
    }
    return if (isSelectionBarActive) measuredDockPadding + 84.dp else measuredDockPadding
}

internal enum class LibraryListSegment { SINGLE, FIRST, MIDDLE, LAST }

internal fun resolveLibraryListSegment(index: Int, totalCount: Int): LibraryListSegment = when {
    totalCount <= 1 -> LibraryListSegment.SINGLE
    index <= 0 -> LibraryListSegment.FIRST
    index >= totalCount - 1 -> LibraryListSegment.LAST
    else -> LibraryListSegment.MIDDLE
}

private val M3eListShapeSingle = RoundedCornerShape(22.dp)
private val M3eListShapeFirst = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
private val M3eListShapeMiddle = RoundedCornerShape(8.dp)
private val M3eListShapeLast = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 22.dp, bottomEnd = 22.dp)
private val M3eVideoThumbShape = RoundedCornerShape(14.dp)
private val M3eGridCardShape = RoundedCornerShape(24.dp)
private val M3eGridThumbShape = RoundedCornerShape(18.dp)

internal fun m3eSegmentedListShape(segment: LibraryListSegment?): RoundedCornerShape = when (segment) {
    LibraryListSegment.SINGLE, null -> M3eListShapeSingle
    LibraryListSegment.FIRST -> M3eListShapeFirst
    LibraryListSegment.MIDDLE -> M3eListShapeMiddle
    LibraryListSegment.LAST -> M3eListShapeLast
}

@Composable
private fun OnyxSectionOverlineHeader(
    title: String,
    horizontalPadding: Dp = 16.dp,
    topPadding: Dp = 6.dp,
    bottomPadding: Dp = 6.dp
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isM3E = onyxTheme.isMaterialExpressive
    Text(
        text = title,
        fontFamily = if (isM3E) SpaceGroteskFontFamily else JetBrainsMonoFontFamily,
        fontWeight = if (isM3E) FontWeight.SemiBold else FontWeight.Medium,
        fontSize = if (isM3E) 12.sp else 11.sp,
        letterSpacing = if (isM3E) 0.8.sp else 1.4.sp,
        color = if (isM3E) onyxTheme.m3Primary else TextSecondary,
        modifier = Modifier.padding(
            start = horizontalPadding,
            end = horizontalPadding,
            top = topPadding,
            bottom = bottomPadding
        )
    )
}

@Composable
private fun OnyxPermissionStateScreen(
    onGrantAccessClick: () -> Unit,
    onOpenAppSettingsClick: () -> Unit,
    onPickExternalVideoClick: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val primaryBtnContainer = if (onyxTheme.isMaterialExpressive) onyxTheme.m3Primary else onyxTheme.accentColor
    val primaryBtnContent = if (onyxTheme.isMaterialExpressive) onyxTheme.m3OnPrimary else contrastContentColor(primaryBtnContainer)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .testTag("permission_state_screen")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(onyxTheme.glassSurfaceColor)
                .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(24.dp))
                .padding(horizontal = 24.dp, vertical = 28.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(onyxTheme.glassElevatedColor)
                    .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(18.dp))
            ) {
                Icon(
                    imageVector = Icons.Default.VideoLibrary,
                    contentDescription = stringResource(R.string.cd_video_library_permission),
                    tint = if (onyxTheme.isMaterialExpressive) onyxTheme.m3Primary else onyxTheme.accentColor,
                    modifier = Modifier.size(30.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = stringResource(R.string.permission_video_access_title),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.permission_video_access_body),
                fontSize = 13.5.sp,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(22.dp))

            Button(
                onClick = onGrantAccessClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = primaryBtnContainer,
                    contentColor = primaryBtnContent
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("grant_video_access_button")
            ) {
                Text(
                    text = stringResource(R.string.action_grant_access),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onOpenAppSettingsClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("open_app_settings_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_app_settings),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = TextSecondary
                    )
                }
                OutlinedButton(
                    onClick = onPickExternalVideoClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("pick_video_fallback_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_pick_file),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun OnyxEmptyStorageScreen(
    onRescanClick: () -> Unit,
    onPickExternalVideoClick: () -> Unit,
    onOpenNetworkStreamClick: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp)
            .testTag("empty_storage_screen")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(68.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(onyxTheme.glassSurfaceColor)
                .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(20.dp))
        ) {
            Icon(
                imageVector = Icons.Default.Movie,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(30.dp)
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = stringResource(R.string.empty_local_videos_title),
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = TextPrimary
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.empty_local_videos_body),
            fontSize = 13.sp,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(22.dp))

        Button(
            onClick = onPickExternalVideoClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = OnyxActivePill,
                contentColor = TextPrimary
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .testTag("empty_pick_video_button")
        ) {
            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.action_open_local_video), fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onRescanClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
            ) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_rescan), color = TextPrimary, fontSize = 13.sp)
            }
            OutlinedButton(
                onClick = onOpenNetworkStreamClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
            ) {
                Icon(
                    Icons.Default.Link,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.screen_title_network_stream), color = TextPrimary, fontSize = 13.sp)
            }
        }
    }
}

// ============================================================================
// SECTION 2 & 5: BORDERLESS FOLDER ROW, COMPACT FOLDER ROW & CINEMA FOLDER GRID
// ============================================================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OnyxBorderlessFolderRow(
    folder: VideoFolder,
    compact: Boolean = false,
    useFilmDeckThumbnail: Boolean = !compact,
    cleanListStyle: CleanListFolderStyle = CleanListFolderStyle.BALANCED,
    compactListStyle: CompactListFolderStyle = CompactListFolderStyle.THUMBNAIL,
    globalSettings: NocturneGlobalSettings,
    isSelected: Boolean = false,
    isPinned: Boolean = false,
    isMultiSelectMode: Boolean = false,
    segment: LibraryListSegment? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val latestVideo = folder.latestVideo
    val previewVideos = folder.previewVideos
    val previewUris = folder.previewUris

    val localizedVideoCount = pluralStringResource(R.plurals.video_count, folder.videoCount, folder.videoCount)
    val subtitleText = remember(
        localizedVideoCount,
        folder.formattedTotalSize,
        globalSettings.showFolderVideoCount,
        globalSettings.showFolderTotalSize
    ) {
        when {
            globalSettings.showFolderVideoCount && globalSettings.showFolderTotalSize ->
                if (folder.formattedTotalSize.isNotBlank()) "$localizedVideoCount • ${folder.formattedTotalSize}" else localizedVideoCount
            globalSettings.showFolderVideoCount -> localizedVideoCount
            globalSettings.showFolderTotalSize -> folder.formattedTotalSize
            else -> ""
        }
    }

    val isTextOnlyCompact = compact && compactListStyle == CompactListFolderStyle.TEXT_ONLY
    val isFolderIconCompact = compact && compactListStyle == CompactListFolderStyle.FOLDER_ICON

    val thumbShape = remember(onyxTheme.thumbnailCornerRadius) {
        RoundedCornerShape(onyxTheme.thumbnailCornerRadius)
    }
    val rowVerticalPadding = when {
        isTextOnlyCompact -> 10.dp
        compact -> (onyxTheme.rowVerticalPadding * 0.7f).coerceAtLeast(4.dp)
        cleanListStyle == CleanListFolderStyle.SNUG -> (onyxTheme.rowVerticalPadding * 0.62f).coerceAtLeast(4.dp)
        else -> onyxTheme.rowVerticalPadding
    }
    val thumbH = when {
        compact -> (onyxTheme.rowThumbnailHeight * 0.85f).coerceAtLeast(40.dp)
        cleanListStyle == CleanListFolderStyle.SNUG -> (onyxTheme.rowThumbnailHeight * 0.82f).coerceIn(44.dp, 50.dp)
        else -> onyxTheme.rowThumbnailHeight
    }
    val thumbW = when {
        compact -> (onyxTheme.rowFolderThumbWidth * 0.85f).coerceAtLeast(54.dp)
        cleanListStyle == CleanListFolderStyle.SNUG -> (onyxTheme.rowFolderThumbWidth * 0.80f).coerceIn(74.dp, 80.dp)
        else -> onyxTheme.rowFolderThumbWidth
    }
    val deckPeekStep = when (cleanListStyle) {
        CleanListFolderStyle.SNUG -> 4.5.dp
        else -> 5.5.dp
    }
    val deckExtraHeight = (deckPeekStep * 2f - 0.5.dp).coerceAtLeast(deckPeekStep)
    val titleFontSize = when {
        isTextOnlyCompact -> 15.sp
        isFolderIconCompact -> 14.5.sp
        compact -> 14.sp
        cleanListStyle == CleanListFolderStyle.SNUG -> 15.sp
        else -> 16.sp
    }
    val subtitleFontSize = when {
        isTextOnlyCompact -> 12.sp
        isFolderIconCompact -> 11.5.sp
        compact -> 11.sp
        cleanListStyle == CleanListFolderStyle.SNUG -> 12.sp
        else -> 13.sp
    }

    val selectionProgressState = rememberSelectionProgress(isSelected)
    val dimAlphaState = rememberUnselectedDimAlpha(isMultiSelectMode, isSelected)
    val modeProgressState = rememberSelectionModeProgress(isMultiSelectMode)
    val accentColor = onyxTheme.accentColor
    val isLightTheme = onyxTheme.isLightTheme
    val rowInteractionSource = remember { MutableInteractionSource() }

    val isM3E = onyxTheme.isMaterialExpressive
    val m3eCardShape = m3eSegmentedListShape(segment)
    val m3eCardBg = when {
        isSelected -> onyxTheme.m3SecondaryContainer
        onyxTheme.isLightTheme -> onyxTheme.m3SurfaceContainerLowest
        onyxTheme.baseThemeMode == com.example.model.AppBaseThemeMode.AMOLED -> onyxTheme.m3SurfaceContainerLow
        else -> onyxTheme.m3SurfaceContainer
    }
    val isPureGlass = !isM3E && onyxTheme.isPureGlassActive
    val pureCardShape = remember { RoundedCornerShape(16.dp) }
    val pureRimBrush = remember(
        isPureGlass,
        onyxTheme.enableBackdropBlur,
        isLightTheme,
        onyxTheme.baseThemeMode,
        onyxTheme.borderGlowIntensity,
        onyxTheme.accentColor
    ) {
        if (isPureGlass && onyxTheme.enableBackdropBlur) pureGlassDirectionalRimBrush(onyxTheme) else null
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = when {
                isM3E -> Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 1.75.dp)
                    .graphicsLayer { alpha = dimAlphaState.value }
                    .clip(m3eCardShape)
                    .background(m3eCardBg)
                isPureGlass -> {
                    val cardBg = if (onyxTheme.enableBackdropBlur) {
                        onyxTheme.glassSurfaceColor
                    } else {
                        resolveSolidFallbackSurfaceColor(onyxTheme)
                    }
                    val cardBorderModifier = if (pureRimBrush != null) {
                        Modifier.border(1.0.dp, pureRimBrush, pureCardShape)
                    } else {
                        Modifier.border(1.0.dp, resolveSolidFallbackBorderColor(onyxTheme), pureCardShape)
                    }
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 3.5.dp)
                        .graphicsLayer { alpha = dimAlphaState.value }
                        .clip(pureCardShape)
                        .background(cardBg)
                        .then(cardBorderModifier)
                }
                else -> Modifier.fillMaxWidth()
            }
        ) {
            if (isPureGlass && onyxTheme.enableFolderEffects) {
                PureGlassRowAmbientWash(
                    video = latestVideo,
                    isLight = isLightTheme,
                    modifier = Modifier.matchParentSize()
                )
            }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isPureGlass || isM3E) Modifier else Modifier.graphicsLayer { alpha = dimAlphaState.value })
                .then(
                    if (isM3E) {
                        Modifier
                    } else {
                        Modifier.drawBehind {
                            drawInsetRoundedSelectionBackdrop(
                                progress = selectionProgressState.value,
                                isLightTheme = isLightTheme
                            )
                        }
                    }
                )
                .combinedClickable(
                    interactionSource = rowInteractionSource,
                    indication = null,
                    onClick = {
                        if (isMultiSelectMode) haptic.performSelectionToggleHaptic()
                        onClick()
                    },
                    onLongClick = if (onLongClick != null) {
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongClick()
                        }
                    } else null
                )
                .padding(horizontal = if (isPureGlass || isM3E) 12.dp else 16.dp, vertical = rowVerticalPadding)
                .testTag("folder_row_${folder.bucketId}")
        ) {
            OnyxAnimatedInlineCheckbox(
                visible = isMultiSelectMode,
                isSelected = isSelected,
                contentDescription = stringResource(R.string.cd_select_folder),
                checkedTint = if (isM3E) onyxTheme.m3Primary else accentColor,
                uncheckedTint = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary
            )

            // Left visual:
            // - Clean List: 3-Layer Stacked Film Deck without folder glyph clutter (Snug / Balanced)
            // - Compact List: Thumbnail (with small folder icon) | Folder Icon (frosted glass square) | Text Only (none)
            when {
                useFilmDeckThumbnail && !compact -> {
                    FolderFilmDeckThumbnail(
                        previewUris = previewUris,
                        videoCount = folder.videoCount,
                        previewVideos = previewVideos,
                        cornerRadius = onyxTheme.thumbnailCornerRadius,
                        stackPeekStep = deckPeekStep,
                        showFolderGlyph = false,
                        isSelected = false,
                        modifier = Modifier
                            .width(thumbW)
                            .height(thumbH + deckExtraHeight)
                            .graphicsLayer {
                                val p = selectionProgressState.value
                                val s = 1f + 0.03f * p
                                scaleX = s
                                scaleY = s
                                translationY = (-3f * p).dp.toPx()
                            }
                    )
                    Spacer(
                        modifier = Modifier.width(
                            when (cleanListStyle) {
                                CleanListFolderStyle.SNUG -> 12.dp
                                else -> 14.dp
                            }
                        )
                    )
                }

                isFolderIconCompact -> {
                    val iconTileShape = remember { RoundedCornerShape(13.dp) }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(46.dp)
                            .graphicsLayer {
                                val p = selectionProgressState.value
                                val s = 1f + 0.06f * p
                                scaleX = s
                                scaleY = s
                                rotationZ = -4.5f * p
                            }
                            .onyxGlassSurface(
                                shape = iconTileShape,
                                theme = onyxTheme,
                                useLiveBackdropBlur = false
                            )
                            .border(
                                width = onyxTheme.glassBorderWidth.coerceAtLeast(0.8.dp),
                                color = onyxTheme.glassBorderColor,
                                shape = iconTileShape
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            tint = if (isM3E) onyxTheme.m3Primary else if (isSelected) accentColor else accentColor.copy(alpha = 0.90f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(13.dp))
                }

                !isTextOnlyCompact -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .width(thumbW)
                            .height(thumbH)
                            .clip(thumbShape)
                            .background(Color(0xFF18181B))
                            .border(
                                width = 0.6.dp,
                                color = Color.White.copy(alpha = 0.10f),
                                shape = thumbShape
                            )
                    ) {
                        if (latestVideo != null) {
                            VideoAsyncThumbnail(
                                video = latestVideo,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val s = 1f + (OnyxMotion.SelectedThumbZoomScale - 1f) * selectionProgressState.value
                                        scaleX = s
                                        scaleY = s
                                    }
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0x40000000))
                            )
                        }
                        // Small white folder glyph kept on Compact List (Thumbnail style)
                        Icon(
                            imageVector = Icons.Default.Folder,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(4.dp)
                                .size(if (compact) 11.dp else 13.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                }
            }

            // Middle: Bold folder title + NEW/LAST badges + optional metadata subtitle
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = folder.name,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = titleFontSize,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isPinned) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = OnyxPinTopIcon,
                            contentDescription = stringResource(R.string.cd_pinned),
                            tint = TextSecondary.copy(alpha = 0.78f),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    if (globalSettings.showFolderNewTag && folder.newVideoCount > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        val newBadgeShape = if (isM3E) RoundedCornerShape(6.dp) else OnyxListBadgeShape5Dp
                        Box(
                            modifier = Modifier
                                .clip(newBadgeShape)
                                .background(if (isM3E) onyxTheme.m3PrimaryContainer else onyxTheme.badgeFillColor)
                                .then(
                                    if (isM3E) Modifier
                                    else Modifier.border(onyxTheme.badgeBorderWidth, onyxTheme.badgeBorderColor, OnyxListBadgeShape5Dp)
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.badge_new),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = if (isM3E) onyxTheme.m3OnPrimaryContainer else TextPrimary
                            )
                        }
                    }
                    if (globalSettings.highlightLastMediaInFolder && folder.containsLastPlayed) {
                        Spacer(modifier = Modifier.width(6.dp))
                        val lastBadgeShape = if (isM3E) RoundedCornerShape(6.dp) else OnyxListBadgeShape5Dp
                        Box(
                            modifier = Modifier
                                .clip(lastBadgeShape)
                                .background(
                                    when {
                                        isM3E -> onyxTheme.m3TertiaryContainer
                                        onyxTheme.appThemePalette.isWireframe -> Color.Transparent
                                        else -> onyxTheme.accentColor.copy(alpha = 0.2f)
                                    }
                                )
                                .then(
                                    if (isM3E) Modifier
                                    else Modifier.border(
                                        width = if (onyxTheme.appThemePalette.isWireframe) 1.1.dp else 0.7.dp,
                                        color = if (onyxTheme.appThemePalette.isWireframe) onyxTheme.badgeBorderColor else onyxTheme.accentColor,
                                        shape = OnyxListBadgeShape5Dp
                                    )
                                )
                                .padding(horizontal = 5.dp, vertical = 1.5.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.badge_last),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.sp,
                                color = when {
                                    isM3E -> onyxTheme.m3OnTertiaryContainer
                                    onyxTheme.appThemePalette.isWireframe -> TextPrimary
                                    else -> onyxTheme.accentColor
                                }
                            )
                        }
                    }
                }
                if (subtitleText.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitleText,
                        fontSize = subtitleFontSize,
                        color = TextSecondary,
                        maxLines = 1
                    )
                }
            }

            // Right side: subtle right chevron aligned with 16dp end padding (faded out during folder multi-select)
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = if (isMultiSelectMode) null else stringResource(R.string.cd_open_folder),
                tint = TextSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { alpha = 1f - modeProgressState.value.coerceIn(0f, 1f) }
            )
        }
        }

        if (isTextOnlyCompact && !isPureGlass && !isM3E) {
            HorizontalDivider(
                color = onyxTheme.glassBorderColor.copy(alpha = if (onyxTheme.isLightTheme) 0.55f else 0.35f),
                thickness = 0.6.dp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OnyxCinemaFolderGridCard(
    folder: VideoFolder,
    globalSettings: NocturneGlobalSettings,
    isSelected: Boolean = false,
    isPinned: Boolean = false,
    isMultiSelectMode: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val latestVideo = folder.latestVideo
    val isM3E = onyxTheme.isMaterialExpressive
    val m3eSeedColor = rememberCachedThumbnailSeedColor(
        video = latestVideo,
        enabled = isM3E && onyxTheme.enableFolderEffects
    )
    val m3ePastels = remember(m3eSeedColor, onyxTheme, isM3E, folder.bucketId, folder.name) {
        if (isM3E && onyxTheme.enableFolderEffects) {
            resolveM3eFolderPastelPair(
                seedColor = m3eSeedColor,
                onyxTheme = onyxTheme,
                fallbackKey = folder.bucketId.ifBlank { folder.name }
            )
        } else {
            null
        }
    }
    val targetM3eCardBg = when {
        isSelected -> onyxTheme.m3SecondaryContainer
        m3ePastels != null -> m3ePastels.frontSurface
        onyxTheme.isLightTheme -> onyxTheme.m3SurfaceContainerLowest
        onyxTheme.baseThemeMode == com.example.model.AppBaseThemeMode.AMOLED -> onyxTheme.m3SurfaceContainerLow
        else -> onyxTheme.m3SurfaceContainer
    }
    val m3eCardBg by animateColorAsState(
        targetValue = targetM3eCardBg,
        animationSpec = tween(durationMillis = 260),
        label = "m3eGridCardBg"
    )
    val gridShape = if (isM3E) {
        M3eGridThumbShape
    } else {
        remember(onyxTheme.thumbnailCornerRadius) {
            RoundedCornerShape(onyxTheme.thumbnailCornerRadius)
        }
    }

    val localizedVideoCount = pluralStringResource(R.plurals.video_count, folder.videoCount, folder.videoCount)
    val metaParts = remember(
        localizedVideoCount,
        folder.formattedTotalSize,
        globalSettings.showFolderVideoCount,
        globalSettings.showFolderTotalSize
    ) {
        buildList {
            if (globalSettings.showFolderVideoCount) {
                add(localizedVideoCount)
            }
            if (globalSettings.showFolderTotalSize) {
                add(folder.formattedTotalSize)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isM3E) {
                    Modifier
                        .clip(M3eGridCardShape)
                        .background(m3eCardBg)
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (onLongClick != null) {
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                } else null
            )
            .then(if (isM3E) Modifier.padding(8.dp) else Modifier)
            .testTag("folder_grid_card_${folder.bucketId}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(gridShape)
                .background(if (isM3E) onyxTheme.m3SurfaceContainerHigh else Color(0xFF18181B))
                .then(
                    if (isM3E) {
                        Modifier
                    } else {
                        Modifier.border(
                            width = if (isSelected) 1.5.dp else 0.6.dp,
                            color = if (isSelected) TextPrimary else Color.White.copy(alpha = 0.12f),
                            shape = gridShape
                        )
                    }
                )
        ) {
            if (latestVideo != null) {
                VideoAsyncThumbnail(
                    video = latestVideo,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x38000000))
                )
            }
            if (isMultiSelectMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                    contentDescription = stringResource(R.string.cd_select_folder),
                    tint = if (isM3E && isSelected) onyxTheme.m3Primary else TextPrimary,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(18.dp)
                )
            }
            // Folder badge in bottom-left
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .clip(if (isM3E) RoundedCornerShape(8.dp) else OnyxListBadgeShape6Dp)
                    .background(if (isM3E) onyxTheme.m3SurfaceContainerHigh.copy(alpha = 0.92f) else Color(0xCC000000))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    tint = if (isM3E) onyxTheme.m3OnSurface else Color.White,
                    modifier = Modifier.size(12.dp)
                )
                if (globalSettings.showFolderVideoCount) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${folder.videoCount}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (isM3E) onyxTheme.m3OnSurface else Color.White
                    )
                }
            }

            if (globalSettings.showFolderNewTag && folder.newVideoCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(if (isM3E) 8.dp else 5.dp))
                        .background(if (isM3E) onyxTheme.m3PrimaryContainer else onyxTheme.badgeFillColor)
                        .then(
                            if (isM3E) {
                                Modifier
                            } else {
                                Modifier.border(onyxTheme.badgeBorderWidth, onyxTheme.badgeBorderColor, RoundedCornerShape(5.dp))
                            }
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.badge_new),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        color = if (isM3E) onyxTheme.m3OnPrimaryContainer else TextPrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(if (isM3E) 8.dp else 6.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = if (isM3E) Modifier.padding(horizontal = 4.dp) else Modifier
        ) {
            Text(
                text = folder.name,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = if (isM3E && isSelected) onyxTheme.m3OnSecondaryContainer else if (isM3E) onyxTheme.m3OnSurface else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (isPinned) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = OnyxPinTopIcon,
                    contentDescription = stringResource(R.string.cd_pinned),
                    tint = (if (isM3E && isSelected) onyxTheme.m3OnSecondaryContainer else TextSecondary).copy(alpha = 0.78f),
                    modifier = Modifier.size(13.dp)
                )
            }
        }
        if (metaParts.isNotEmpty()) {
            Text(
                text = metaParts.joinToString(" • "),
                fontSize = 11.sp,
                color = when {
                    isM3E && isSelected -> onyxTheme.m3OnSecondaryContainer.copy(alpha = 0.80f)
                    m3ePastels != null -> m3ePastels.subtitleColor
                    isM3E -> onyxTheme.m3OnSurfaceVariant
                    else -> TextSecondary
                },
                maxLines = 1,
                modifier = if (isM3E) Modifier.padding(horizontal = 4.dp, vertical = 1.dp) else Modifier
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OnyxAllVideosTabContent(
    hasCheckedPermissions: Boolean,
    hasStoragePermission: Boolean,
    isExternalIntentSession: Boolean,
    isInitialScanComplete: Boolean,
    isScanning: Boolean,
    allVideos: List<VideoItem>,
    layoutMode: LayoutMode,
    globalSettings: NocturneGlobalSettings,
    lastPlayedVideo: VideoItem?,
    selectedVideoUris: Set<String>,
    favoriteVideoUris: Set<String>,
    pinnedVideoUris: Set<String> = emptySet(),
    isRefreshing: Boolean,
    isScrollSyncEnabled: Boolean = true,
    scrollToTopTick: Int = 0,
    getScrollAnchor: ((String) -> NocturneViewModel.OnyxScrollAnchor)? = null,
    onSaveScrollAnchor: ((String, Int, Int) -> Unit)? = null,
    onPullToRefresh: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onPlayVideo: (VideoItem) -> Unit,
    onToggleSelectVideo: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onTogglePinVideo: (String) -> Unit = {},
    onAddToPlaylist: (String) -> Unit,
    onLockInVault: (String) -> Unit,
    onToggleWatched: (VideoItem) -> Unit,
    onRenameVideo: (VideoItem) -> Unit,
    onDeleteVideo: (VideoItem) -> Unit,
    onInspectVideo: (VideoItem) -> Unit,
    onRefreshScan: () -> Unit,
    onPickExternalVideo: () -> Unit,
    onOpenNetworkStream: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    if (!hasCheckedPermissions) {
        Box(modifier = Modifier.fillMaxSize())
        return
    }
    if (!hasStoragePermission && !isExternalIntentSession && allVideos.isEmpty()) {
        OnyxPermissionStateScreen(
            onGrantAccessClick = onRequestPermission,
            onOpenAppSettingsClick = onOpenAppSettings,
            onPickExternalVideoClick = onPickExternalVideo
        )
        return
    }
    val pullRefreshState = rememberPullToRefreshState()
    OnyxPullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onPullToRefresh,
        state = pullRefreshState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("all_videos_tab_content")
    ) {
        OnyxVideosCollectionContent(
            videos = allVideos,
            layoutMode = layoutMode,
            globalSettings = globalSettings,
            lastPlayedVideo = lastPlayedVideo,
            selectedVideoUris = selectedVideoUris,
            favoriteVideoUris = favoriteVideoUris,
            pinnedVideoUris = pinnedVideoUris,
            isInitialScanComplete = isInitialScanComplete,
            isScanning = isScanning,
            sectionHeaderTitle = stringResource(R.string.section_all_local_videos),
            isScrollSyncEnabled = isScrollSyncEnabled,
            onPlayVideo = onPlayVideo,
            onToggleSelectVideo = onToggleSelectVideo,
            onToggleFavorite = onToggleFavorite,
            onTogglePin = onTogglePinVideo,
            onAddToPlaylist = onAddToPlaylist,
            onLockInVault = onLockInVault,
            onToggleWatched = onToggleWatched,
            onRenameVideo = onRenameVideo,
            onDeleteVideo = onDeleteVideo,
            onInspectVideo = onInspectVideo,
            onRefreshScan = onRefreshScan,
            onPickExternalVideo = onPickExternalVideo,
            onOpenNetworkStream = onOpenNetworkStream,
            scrollToTopTick = scrollToTopTick,
            scrollPersistenceKey = "all_videos_tab",
            getScrollAnchor = getScrollAnchor,
            onSaveScrollAnchor = onSaveScrollAnchor
        )
    }
}

@Composable
private fun OnyxFavoritesTabContent(
    favoriteVideos: List<VideoItem>,
    layoutMode: LayoutMode,
    globalSettings: NocturneGlobalSettings,
    lastPlayedVideo: VideoItem?,
    selectedVideoUris: Set<String>,
    favoriteVideoUris: Set<String>,
    pinnedVideoUris: Set<String> = emptySet(),
    isScrollSyncEnabled: Boolean = true,
    scrollToTopTick: Int = 0,
    onPlayVideo: (VideoItem) -> Unit,
    onToggleSelectVideo: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onTogglePinVideo: (String) -> Unit = {},
    onAddToPlaylist: (String) -> Unit,
    onLockInVault: (String) -> Unit,
    onToggleWatched: (VideoItem) -> Unit,
    onRenameVideo: (VideoItem) -> Unit,
    onDeleteVideo: (VideoItem) -> Unit,
    onInspectVideo: (VideoItem) -> Unit,
    onRefreshScan: () -> Unit,
    onPickExternalVideo: () -> Unit,
    onOpenNetworkStream: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    if (favoriteVideos.isEmpty()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp)
                .testTag("empty_favorites_state")
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .onyxGlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        theme = onyxTheme,
                        useLiveBackdropBlur = false
                    )
                    .padding(horizontal = 24.dp, vertical = 28.dp)
            ) {
                if (onyxTheme.isAureoleTheme) {
                    AureoleKeepsakeNotebookDoodle(isLight = onyxTheme.isLightTheme)
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(onyxTheme.glassElevatedColor)
                            .border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FavoriteBorder,
                            contentDescription = null,
                            tint = onyxTheme.accentColor,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.empty_favorites_title),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        if (onyxTheme.isAureoleTheme) R.string.theme_aureole_empty_favorites
                        else R.string.empty_favorites_body
                    ),
                    fontSize = 13.sp,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    OnyxVideosCollectionContent(
        videos = favoriteVideos,
        layoutMode = layoutMode,
        globalSettings = globalSettings,
        lastPlayedVideo = lastPlayedVideo,
        selectedVideoUris = selectedVideoUris,
        favoriteVideoUris = favoriteVideoUris,
        pinnedVideoUris = pinnedVideoUris,
        enablePinSections = false,
        sectionHeaderTitle = stringResource(R.string.section_favorite_videos),
        isScrollSyncEnabled = isScrollSyncEnabled,
        onPlayVideo = onPlayVideo,
        onToggleSelectVideo = onToggleSelectVideo,
        onToggleFavorite = onToggleFavorite,
        onTogglePin = onTogglePinVideo,
        onAddToPlaylist = onAddToPlaylist,
        onLockInVault = onLockInVault,
        onToggleWatched = onToggleWatched,
        onRenameVideo = onRenameVideo,
        onDeleteVideo = onDeleteVideo,
        onInspectVideo = onInspectVideo,
        onRefreshScan = onRefreshScan,
        onPickExternalVideo = onPickExternalVideo,
        onOpenNetworkStream = onOpenNetworkStream,
        scrollToTopTick = scrollToTopTick
    )
}

@Composable
private fun OnyxVideosCollectionContent(
    videos: List<VideoItem>,
    layoutMode: LayoutMode,
    globalSettings: NocturneGlobalSettings,
    lastPlayedVideo: VideoItem?,
    selectedVideoUris: Set<String>,
    favoriteVideoUris: Set<String> = emptySet(),
    pinnedVideoUris: Set<String> = emptySet(),
    enablePinSections: Boolean = true,
    isInitialScanComplete: Boolean = true,
    isScanning: Boolean = false,
    showEmptyState: Boolean = true,
    sectionHeaderTitle: String = stringResource(R.string.section_all_local_videos),
    isScrollSyncEnabled: Boolean = true,
    onPlayVideo: (VideoItem) -> Unit,
    onToggleSelectVideo: (String) -> Unit,
    onToggleFavorite: (String) -> Unit = {},
    onTogglePin: ((String) -> Unit)? = null,
    onAddToPlaylist: (String) -> Unit,
    onLockInVault: (String) -> Unit,
    onToggleWatched: (VideoItem) -> Unit,
    onRenameVideo: (VideoItem) -> Unit,
    onDeleteVideo: (VideoItem) -> Unit,
    onInspectVideo: (VideoItem) -> Unit,
    onRefreshScan: () -> Unit,
    onPickExternalVideo: () -> Unit,
    onOpenNetworkStream: () -> Unit,
    scrollToTopTick: Int = 0,
    scrollPersistenceKey: String? = null,
    getScrollAnchor: ((String) -> NocturneViewModel.OnyxScrollAnchor)? = null,
    onSaveScrollAnchor: ((String, Int, Int) -> Unit)? = null
) {
    if (videos.isEmpty()) {
        if (!showEmptyState) {
            Box(modifier = Modifier.fillMaxSize())
            return
        }
        if (!isInitialScanComplete || isScanning) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF000000))
            )
            return
        }
        OnyxEmptyStorageScreen(
            onRescanClick = onRefreshScan,
            onPickExternalVideoClick = onPickExternalVideo,
            onOpenNetworkStreamClick = onOpenNetworkStream
        )
        return
    }

    val effectiveScrollKey = scrollPersistenceKey?.let { "${it}_${layoutMode.name}" }
    val initialAnchor = remember(effectiveScrollKey) {
        effectiveScrollKey?.let { getScrollAnchor?.invoke(it) } ?: NocturneViewModel.OnyxScrollAnchor()
    }
    val listState = key(effectiveScrollKey) {
        rememberOnyxLazyListState(
            initialFirstVisibleItemIndex = initialAnchor.firstVisibleItemIndex,
            initialFirstVisibleItemScrollOffset = initialAnchor.firstVisibleItemScrollOffset,
            prefetchItemCount = 4
        )
    }
    val gridState = key(effectiveScrollKey) {
        rememberOnyxLazyGridState(
            initialFirstVisibleItemIndex = initialAnchor.firstVisibleItemIndex,
            initialFirstVisibleItemScrollOffset = initialAnchor.firstVisibleItemScrollOffset,
            prefetchLineCount = 2
        )
    }
    val latestVideosNotEmpty by rememberUpdatedState(videos.isNotEmpty())
    LaunchedEffect(listState, gridState, effectiveScrollKey, layoutMode) {
        val keyStr = effectiveScrollKey ?: return@LaunchedEffect
        val saveCb = onSaveScrollAnchor ?: return@LaunchedEffect
        snapshotFlow {
            if (layoutMode == LayoutMode.GRID) {
                Triple(
                    gridState.firstVisibleItemIndex,
                    gridState.firstVisibleItemScrollOffset,
                    gridState.layoutInfo.totalItemsCount
                )
            } else {
                Triple(
                    listState.firstVisibleItemIndex,
                    listState.firstVisibleItemScrollOffset,
                    listState.layoutInfo.totalItemsCount
                )
            }
        }
            .distinctUntilChanged()
            .collect { (idx, off, totalCount) ->
                if (latestVideosNotEmpty && totalCount > 0) {
                    saveCb(keyStr, idx, off)
                }
            }
    }
    val initialScrollToTopTick = remember(effectiveScrollKey) { scrollToTopTick }
    LaunchedEffect(scrollToTopTick) {
        if (scrollToTopTick != initialScrollToTopTick && scrollToTopTick > 0) {
            if (layoutMode == LayoutMode.GRID) {
                gridState.animateScrollToItem(0)
            } else {
                listState.animateScrollToItem(0)
            }
        }
    }
    LaunchedEffect(globalSettings.scrollToLastMedia, lastPlayedVideo, effectiveScrollKey) {
        if (globalSettings.scrollToLastMedia &&
            lastPlayedVideo != null &&
            initialAnchor.firstVisibleItemIndex == 0 &&
            initialAnchor.firstVisibleItemScrollOffset == 0
        ) {
            val idx = videos.indexOfFirst { it.matchesPlaybackTarget(lastPlayedVideo) }
            if (idx > 0) {
                listState.scrollToItem(idx)
            }
        }
    }

    val videosBottomPadding = homeMeasuredBottomContentPadding(
        isSelectionBarActive = selectedVideoUris.isNotEmpty()
    )
    if (layoutMode == LayoutMode.GRID) {
        val gridContext = LocalContext.current
        val latestGridVideos by rememberUpdatedState(videos)
        LaunchedEffect(gridState) {
            snapshotFlow {
                if (gridState.isScrollInProgress) {
                    null
                } else {
                    gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
                }
            }
                .distinctUntilChanged()
                .collectLatest { lastVisibleIdx ->
                    if (lastVisibleIdx == null) return@collectLatest
                    delay(70L)
                    if (gridState.isScrollInProgress) return@collectLatest
                    val currentList = latestGridVideos
                    if (lastVisibleIdx >= 0 && lastVisibleIdx + 1 < currentList.size) {
                        val endIdx = (lastVisibleIdx + 4).coerceAtMost(currentList.lastIndex)
                        val targets = currentList.subList(lastVisibleIdx + 1, endIdx + 1).toList()
                        withContext(Dispatchers.IO) {
                            targets.forEach { target ->
                                if (OnyxThumbnailLoader.getFromMemory(target, isVault = false) == null) {
                                    OnyxThumbnailLoader.loadThumbnail(
                                        context = gridContext,
                                        video = target,
                                        isVault = false
                                    )
                                }
                            }
                        }
                    }
                }
        }
        val isGridMultiSelect = selectedVideoUris.isNotEmpty()
        val (pinnedGridVideos, unpinnedGridVideos) = remember(videos, pinnedVideoUris, enablePinSections) {
            if (!enablePinSections || pinnedVideoUris.isEmpty()) {
                emptyList<VideoItem>() to videos
            } else {
                videos.partition { it.uriString in pinnedVideoUris }
            }
        }
        val (keyedPinnedGridVideos, keyedUnpinnedGridVideos, keyedAllGridVideos) = remember(
            pinnedGridVideos,
            unpinnedGridVideos,
            videos
        ) {
            if (pinnedGridVideos.isNotEmpty()) {
                val sharedCounts = HashMap<String, Int>(videos.size * 2)
                Triple(
                    pinnedGridVideos.withUniqueLazyKeys(sharedCounts) { it.stableItemKey },
                    unpinnedGridVideos.withUniqueLazyKeys(sharedCounts) { it.stableItemKey },
                    emptyList<Pair<VideoItem, String>>()
                )
            } else {
                Triple(
                    emptyList(),
                    emptyList(),
                    videos.withUniqueLazyKeys { it.stableItemKey }
                )
            }
        }
        val itemReducedMotion = rememberOnyxReducedMotion()
        val itemPlacementSpec = remember(itemReducedMotion) {
            OnyxMotion.itemPlacementSpec(itemReducedMotion)
        }
        OnyxAutoHideScrollStateSync(
            gridState = gridState,
            enabled = isScrollSyncEnabled
        )
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = videosBottomPadding
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("videos_grid")
        ) {
            val renderVideoGridCard: @Composable (VideoItem, Boolean) -> Unit = { video, isPinned ->
                val uriStr = video.uriString
                val isSelected = uriStr in selectedVideoUris
                val isFavorite = uriStr in favoriteVideoUris
                val isLastPlayed = globalSettings.highlightLastMediaInFolder &&
                    video.matchesPlaybackTarget(lastPlayedVideo)
                val isSeen = !isLastPlayed && video.isSeenOrWatched()
                val onCardClick = remember(video, uriStr, isGridMultiSelect, onToggleSelectVideo, onPlayVideo) {
                    {
                        if (isGridMultiSelect) {
                            onToggleSelectVideo(uriStr)
                        } else {
                            onPlayVideo(video)
                        }
                    }
                }
                val onCardLongClick = remember(uriStr, onToggleSelectVideo) { { onToggleSelectVideo(uriStr) } }
                val onThumbClick = remember(
                    video,
                    uriStr,
                    isGridMultiSelect,
                    globalSettings.selectThumbnailToMultiSelect,
                    onToggleSelectVideo,
                    onPlayVideo
                ) {
                    {
                        if (globalSettings.selectThumbnailToMultiSelect || isGridMultiSelect) {
                            onToggleSelectVideo(uriStr)
                        } else {
                            onPlayVideo(video)
                        }
                    }
                }
                OnyxCinemaGridCard(
                    video = video,
                    globalSettings = globalSettings,
                    isSelected = isSelected,
                    isFavorite = isFavorite,
                    isPinned = isPinned,
                    isLastPlayed = isLastPlayed,
                    isSeen = isSeen,
                    isMultiSelectMode = isGridMultiSelect,
                    onClick = onCardClick,
                    onLongClick = onCardLongClick,
                    onThumbnailClick = onThumbClick,
                    onPlay = remember(video, onPlayVideo) { { onPlayVideo(video) } },
                    onToggleFavorite = remember(uriStr, onToggleFavorite) { { onToggleFavorite(uriStr) } },
                    onTogglePin = onTogglePin?.let { cb -> remember(uriStr, cb) { { cb(uriStr) } } },
                    onAddToPlaylist = remember(uriStr, onAddToPlaylist) { { onAddToPlaylist(uriStr) } },
                    onLockInVault = remember(uriStr, onLockInVault) { { onLockInVault(uriStr) } },
                    onToggleWatched = remember(video, onToggleWatched) { { onToggleWatched(video) } },
                    onRenameVideo = remember(video, onRenameVideo) { { onRenameVideo(video) } },
                    onDeleteVideo = remember(video, onDeleteVideo) { { onDeleteVideo(video) } },
                    onInspectVideo = remember(video, onInspectVideo) { { onInspectVideo(video) } }
                )
            }
            if (keyedPinnedGridVideos.isNotEmpty()) {
                item(
                    key = "videos_pinned_grid_header",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "section_header"
                ) {
                    OnyxSectionOverlineHeader(
                        title = stringResource(R.string.section_pinned),
                        horizontalPadding = 0.dp,
                        topPadding = 2.dp,
                        bottomPadding = 0.dp
                    )
                }
                items(keyedPinnedGridVideos, key = { it.second }, contentType = { "video_grid_card" }) { (video, _) ->
                    Box(
                        modifier = Modifier.animateItem(
                            fadeInSpec = null,
                            fadeOutSpec = null,
                            placementSpec = itemPlacementSpec
                        )
                    ) {
                        renderVideoGridCard(video, true)
                    }
                }
                if (keyedUnpinnedGridVideos.isNotEmpty()) {
                    item(
                        key = "videos_section_grid_header",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "section_header"
                    ) {
                        OnyxSectionOverlineHeader(
                            title = sectionHeaderTitle,
                            horizontalPadding = 0.dp,
                            topPadding = 4.dp,
                            bottomPadding = 0.dp
                        )
                    }
                    items(keyedUnpinnedGridVideos, key = { it.second }, contentType = { "video_grid_card" }) { (video, _) ->
                        Box(
                            modifier = Modifier.animateItem(
                                fadeInSpec = null,
                                fadeOutSpec = null,
                                placementSpec = itemPlacementSpec
                            )
                        ) {
                            renderVideoGridCard(video, false)
                        }
                    }
                }
            } else {
                items(keyedAllGridVideos, key = { it.second }, contentType = { "video_grid_card" }) { (video, _) ->
                    Box(
                        modifier = Modifier.animateItem(
                            fadeInSpec = null,
                            fadeOutSpec = null,
                            placementSpec = itemPlacementSpec
                        )
                    ) {
                        renderVideoGridCard(
                            video,
                            if (pinnedVideoUris.isEmpty()) false else video.uriString in pinnedVideoUris
                        )
                    }
                }
            }
        }
    } else {
        val compact = layoutMode == LayoutMode.COMPACT_LIST
        val rowContext = LocalContext.current
        val swipeEnabled = globalSettings.listSwipeGesturesEnabled && selectedVideoUris.isEmpty()
        var optimisticallyRemovedKeys by remember { mutableStateOf(emptySet<String>()) }
        LaunchedEffect(videos) {
            if (optimisticallyRemovedKeys.isNotEmpty()) {
                val liveKeys = videos.mapTo(HashSet(videos.size)) { it.stableItemKey }
                val stillPresent = optimisticallyRemovedKeys.filterTo(LinkedHashSet()) { it in liveKeys }
                if (stillPresent.size != optimisticallyRemovedKeys.size) {
                    optimisticallyRemovedKeys = stillPresent
                }
            }
        }
        LaunchedEffect(optimisticallyRemovedKeys) {
            if (optimisticallyRemovedKeys.isNotEmpty()) {
                delay(1500L)
                optimisticallyRemovedKeys = emptySet()
            }
        }
        val visibleVideos = remember(videos, optimisticallyRemovedKeys) {
            if (optimisticallyRemovedKeys.isEmpty()) {
                videos
            } else {
                videos.filterNot { it.stableItemKey in optimisticallyRemovedKeys }
            }
        }
        val latestVideos by rememberUpdatedState(visibleVideos)
        LaunchedEffect(listState) {
            snapshotFlow {
                if (listState.isScrollInProgress) {
                    null
                } else {
                    listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
                }
            }
                .distinctUntilChanged()
                .collectLatest { lastVisibleItemIndex ->
                    if (lastVisibleItemIndex == null) return@collectLatest
                    delay(70L)
                    if (listState.isScrollInProgress) return@collectLatest
                    // Index 0 is the section_header item
                    val lastVideoIdx = lastVisibleItemIndex - 1
                    val currentList = latestVideos
                    if (lastVideoIdx >= 0 && lastVideoIdx + 1 < currentList.size) {
                        val endIdx = (lastVideoIdx + 4).coerceAtMost(currentList.lastIndex)
                        val targets = currentList.subList(lastVideoIdx + 1, endIdx + 1).toList()
                        withContext(Dispatchers.IO) {
                            targets.forEach { target ->
                                if (OnyxThumbnailLoader.getFromMemory(target, isVault = false) == null) {
                                    OnyxThumbnailLoader.loadThumbnail(
                                        context = rowContext,
                                        video = target,
                                        isVault = false
                                    )
                                }
                            }
                        }
                    }
                }
        }
        val canInstantVaultMove = Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()
        val isListMultiSelect = selectedVideoUris.isNotEmpty()
        val onShareVideo = remember(rowContext) { { target: VideoItem -> shareVideoWithSystemSheet(rowContext, target) } }
        val (pinnedListVideos, unpinnedListVideos) = remember(visibleVideos, pinnedVideoUris, enablePinSections) {
            if (!enablePinSections || pinnedVideoUris.isEmpty()) {
                emptyList<VideoItem>() to visibleVideos
            } else {
                visibleVideos.partition { it.uriString in pinnedVideoUris }
            }
        }
        val (keyedPinnedListVideos, keyedUnpinnedListVideos, keyedVisibleListVideos) = remember(
            pinnedListVideos,
            unpinnedListVideos,
            visibleVideos
        ) {
            if (pinnedListVideos.isNotEmpty()) {
                val sharedCounts = HashMap<String, Int>(visibleVideos.size * 2)
                Triple(
                    pinnedListVideos.withUniqueLazyKeys(sharedCounts) { it.stableItemKey },
                    unpinnedListVideos.withUniqueLazyKeys(sharedCounts) { it.stableItemKey },
                    emptyList<Pair<VideoItem, String>>()
                )
            } else {
                Triple(
                    emptyList(),
                    emptyList(),
                    visibleVideos.withUniqueLazyKeys { it.stableItemKey }
                )
            }
        }
        val onyxTheme = LocalOnyxThemeState.current
        val itemReducedMotion = rememberOnyxReducedMotion()
        val itemPlacementSpec = remember(itemReducedMotion) {
            OnyxMotion.itemPlacementSpec(itemReducedMotion)
        }
        OnyxAutoHideScrollStateSync(
            listState = listState,
            enabled = isScrollSyncEnabled
        )
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = videosBottomPadding),
            modifier = Modifier
                .fillMaxSize()
                .testTag("videos_list")
        ) {
            val renderVideoListRow: @Composable androidx.compose.foundation.lazy.LazyItemScope.(VideoItem, Boolean, LibraryListSegment) -> Unit = { video, isPinned, segment ->
                val uriStr = video.uriString
                val itemKey = video.stableItemKey
                val isSelected = uriStr in selectedVideoUris
                val isFavorite = uriStr in favoriteVideoUris
                val isLastPlayed = globalSettings.highlightLastMediaInFolder &&
                    video.matchesPlaybackTarget(lastPlayedVideo)
                val isSeen = !isLastPlayed && video.isSeenOrWatched()
                val handleSwipeLockInVault: (String) -> Unit = remember(itemKey, canInstantVaultMove, onLockInVault) {
                    { targetUri ->
                        if (canInstantVaultMove) {
                            optimisticallyRemovedKeys = optimisticallyRemovedKeys + itemKey
                        }
                        onLockInVault(targetUri)
                    }
                }
                val swipeBaseCtx = LocalContext.current
                val swipeLocalizedCtx = remember(swipeBaseCtx) {
                    OnyxLocaleManager.getLocalizedContext(swipeBaseCtx)
                }
                val startSwipeAction = remember(
                    swipeLocalizedCtx,
                    globalSettings.videoSwipeRightAction,
                    video,
                    canInstantVaultMove,
                    handleSwipeLockInVault,
                    onDeleteVideo,
                    onShareVideo,
                    onRenameVideo,
                    onInspectVideo
                ) {
                    buildVideoListSwipeAction(
                        context = swipeLocalizedCtx,
                        action = globalSettings.videoSwipeRightAction,
                        video = video,
                        canInstantVaultMove = canInstantVaultMove,
                        onLockInVault = handleSwipeLockInVault,
                        onDeleteVideo = onDeleteVideo,
                        onShareVideo = onShareVideo,
                        onRenameVideo = onRenameVideo,
                        onInspectVideo = onInspectVideo
                    )
                }
                val endSwipeAction = remember(
                    swipeLocalizedCtx,
                    globalSettings.videoSwipeLeftAction,
                    video,
                    canInstantVaultMove,
                    handleSwipeLockInVault,
                    onDeleteVideo,
                    onShareVideo,
                    onRenameVideo,
                    onInspectVideo
                ) {
                    buildVideoListSwipeAction(
                        context = swipeLocalizedCtx,
                        action = globalSettings.videoSwipeLeftAction,
                        video = video,
                        canInstantVaultMove = canInstantVaultMove,
                        onLockInVault = handleSwipeLockInVault,
                        onDeleteVideo = onDeleteVideo,
                        onShareVideo = onShareVideo,
                        onRenameVideo = onRenameVideo,
                        onInspectVideo = onInspectVideo
                    )
                }
                val onRowClick = remember(video, uriStr, isListMultiSelect, onToggleSelectVideo, onPlayVideo) {
                    {
                        if (isListMultiSelect) {
                            onToggleSelectVideo(uriStr)
                        } else {
                            onPlayVideo(video)
                        }
                    }
                }
                val onRowLongClick = remember(uriStr, onToggleSelectVideo) { { onToggleSelectVideo(uriStr) } }
                val onRowThumbClick = remember(
                    video,
                    uriStr,
                    isListMultiSelect,
                    globalSettings.selectThumbnailToMultiSelect,
                    onToggleSelectVideo,
                    onPlayVideo
                ) {
                    {
                        if (globalSettings.selectThumbnailToMultiSelect || isListMultiSelect) {
                            onToggleSelectVideo(uriStr)
                        } else {
                            onPlayVideo(video)
                        }
                    }
                }
                Column(
                    modifier = Modifier.animateItem(
                        fadeInSpec = null,
                        fadeOutSpec = null,
                        placementSpec = itemPlacementSpec
                    )
                ) {
                    OnyxSwipeActionRow(
                        enabled = swipeEnabled,
                        startAction = startSwipeAction,
                        endAction = endSwipeAction,
                        pillCornerRadius = if (onyxTheme.isMaterialExpressive) 20.dp else 16.dp
                    ) {
                        OnyxBorderlessVideoRow(
                            video = video,
                            compact = compact,
                            globalSettings = globalSettings,
                            isSelected = isSelected,
                            isFavorite = isFavorite,
                            isPinned = isPinned,
                            isLastPlayed = isLastPlayed,
                            isSeen = isSeen,
                            isMultiSelectMode = isListMultiSelect,
                            segment = segment,
                            onClick = onRowClick,
                            onLongClick = onRowLongClick,
                            onThumbnailClick = onRowThumbClick,
                            onPlay = remember(video, onPlayVideo) { { onPlayVideo(video) } },
                            onToggleFavorite = remember(uriStr, onToggleFavorite) { { onToggleFavorite(uriStr) } },
                            onTogglePin = onTogglePin?.let { cb -> remember(uriStr, cb) { { cb(uriStr) } } },
                            onAddToPlaylist = remember(uriStr, onAddToPlaylist) { { onAddToPlaylist(uriStr) } },
                            onLockInVault = remember(uriStr, onLockInVault) { { onLockInVault(uriStr) } },
                            onToggleWatched = remember(video, onToggleWatched) { { onToggleWatched(video) } },
                            onRenameVideo = remember(video, onRenameVideo) { { onRenameVideo(video) } },
                            onDeleteVideo = remember(video, onDeleteVideo) { { onDeleteVideo(video) } },
                            onInspectVideo = remember(video, onInspectVideo) { { onInspectVideo(video) } }
                        )
                    }
                    if (!isLastPlayed && !onyxTheme.isMaterialExpressive) {
                        HorizontalDivider(
                            color = OnyxHairlineDivider,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(start = if (compact) 104.dp else 124.dp, end = 16.dp)
                        )
                    }
                }
            }
            val videoListContentType = if (compact) "video_compact_row" else "video_clean_row"
            if (keyedPinnedListVideos.isNotEmpty()) {
                item(key = "videos_pinned_header", contentType = "section_header") {
                    OnyxSectionOverlineHeader(title = stringResource(R.string.section_pinned))
                }
                itemsIndexed(keyedPinnedListVideos, key = { _, item -> item.second }, contentType = { _, _ -> videoListContentType }) { index, (video, _) ->
                    renderVideoListRow(video, true, resolveLibraryListSegment(index, keyedPinnedListVideos.size))
                }
                if (keyedUnpinnedListVideos.isNotEmpty()) {
                    item(key = "videos_section_header", contentType = "section_header") {
                        OnyxSectionOverlineHeader(title = sectionHeaderTitle)
                    }
                    itemsIndexed(keyedUnpinnedListVideos, key = { _, item -> item.second }, contentType = { _, _ -> videoListContentType }) { index, (video, _) ->
                        renderVideoListRow(video, false, resolveLibraryListSegment(index, keyedUnpinnedListVideos.size))
                    }
                }
            } else {
                item(key = "videos_section_header", contentType = "section_header") {
                    OnyxSectionOverlineHeader(title = sectionHeaderTitle)
                }
                itemsIndexed(keyedVisibleListVideos, key = { _, item -> item.second }, contentType = { _, _ -> videoListContentType }) { index, (video, _) ->
                    renderVideoListRow(
                        video,
                        if (pinnedVideoUris.isEmpty()) false else video.uriString in pinnedVideoUris,
                        resolveLibraryListSegment(index, keyedVisibleListVideos.size)
                    )
                }
            }
        }
    }
}

private fun shareVideoWithSystemSheet(context: android.content.Context, video: VideoItem) {
    OnyxShareHelper.shareVideo(context, video)
}

private fun buildVideoListSwipeAction(
    context: android.content.Context,
    action: ListSwipeAction,
    video: VideoItem,
    canInstantVaultMove: Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager(),
    onLockInVault: (String) -> Unit,
    onDeleteVideo: (VideoItem) -> Unit,
    onShareVideo: (VideoItem) -> Unit,
    onRenameVideo: (VideoItem) -> Unit,
    onInspectVideo: (VideoItem) -> Unit
): OnyxSwipeAction? {
    return when (action) {
        ListSwipeAction.MOVE_TO_VAULT -> OnyxSwipeAction(
            label = action.localizedShortLabel(context),
            icon = Icons.Default.Lock,
            tone = OnyxSwipeActionTone.ACCENT,
            dismissOnTrigger = canInstantVaultMove,
            onTrigger = { onLockInVault(video.uri.toString()) }
        )
        ListSwipeAction.DELETE -> OnyxSwipeAction(
            label = action.localizedShortLabel(context),
            icon = Icons.Default.DeleteOutline,
            tone = OnyxSwipeActionTone.DESTRUCTIVE,
            onTrigger = { onDeleteVideo(video) }
        )
        ListSwipeAction.SHARE -> OnyxSwipeAction(
            label = action.localizedShortLabel(context),
            icon = Icons.Default.Share,
            tone = OnyxSwipeActionTone.UTILITY,
            onTrigger = { onShareVideo(video) }
        )
        ListSwipeAction.RENAME -> OnyxSwipeAction(
            label = action.localizedShortLabel(context),
            icon = Icons.Default.Edit,
            tone = OnyxSwipeActionTone.UTILITY,
            onTrigger = { onRenameVideo(video) }
        )
        ListSwipeAction.INFO -> OnyxSwipeAction(
            label = action.localizedShortLabel(context),
            icon = Icons.Default.Info,
            tone = OnyxSwipeActionTone.UTILITY,
            onTrigger = { onInspectVideo(video) }
        )
        ListSwipeAction.OFF -> null
    }
}

private fun buildFolderSwipeAction(
    context: android.content.Context,
    action: FolderSwipeAction,
    folder: VideoFolder,
    onPlayFolder: (VideoFolder) -> Unit,
    onHideFolder: (VideoFolder) -> Unit,
    onMarkFolderWatched: (VideoFolder) -> Unit,
    onInspectFolder: (VideoFolder) -> Unit
): OnyxSwipeAction? {
    return when (action) {
        FolderSwipeAction.PLAY -> OnyxSwipeAction(
            label = action.localizedShortLabel(context),
            icon = Icons.Default.PlayArrow,
            tone = OnyxSwipeActionTone.ACCENT,
            onTrigger = { onPlayFolder(folder) }
        )
        FolderSwipeAction.HIDE -> OnyxSwipeAction(
            label = action.localizedShortLabel(context),
            icon = Icons.Default.VisibilityOff,
            tone = OnyxSwipeActionTone.UTILITY,
            dismissOnTrigger = true,
            onTrigger = { onHideFolder(folder) }
        )
        FolderSwipeAction.MARK_WATCHED -> OnyxSwipeAction(
            label = action.localizedShortLabel(context),
            icon = Icons.Default.DoneAll,
            tone = OnyxSwipeActionTone.UTILITY,
            onTrigger = { onMarkFolderWatched(folder) }
        )
        FolderSwipeAction.INFO -> OnyxSwipeAction(
            label = action.localizedShortLabel(context),
            icon = Icons.Default.Info,
            tone = OnyxSwipeActionTone.UTILITY,
            onTrigger = { onInspectFolder(folder) }
        )
        FolderSwipeAction.OFF -> null
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun OnyxBorderlessVideoRow(
    video: VideoItem,
    compact: Boolean,
    globalSettings: NocturneGlobalSettings,
    isSelected: Boolean,
    isFavorite: Boolean = false,
    isPinned: Boolean = false,
    isLastPlayed: Boolean = false,
    isSeen: Boolean = false,
    isMultiSelectMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onThumbnailClick: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit = {},
    onTogglePin: (() -> Unit)? = null,
    onAddToPlaylist: () -> Unit,
    onLockInVault: () -> Unit,
    onToggleWatched: () -> Unit,
    onRenameVideo: () -> Unit,
    onDeleteVideo: () -> Unit,
    onInspectVideo: () -> Unit,
    onShareVideo: (() -> Unit)? = null,
    removeFromPlaylistLabel: String? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    segment: LibraryListSegment? = null
) {
    val onyxTheme = LocalOnyxThemeState.current
    val rowContext = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var showMenu by remember { mutableStateOf(false) }

    val metadataLine = if (
        globalSettings.showResolutionBadge &&
        globalSettings.showFileSize &&
        globalSettings.showFileExtension
    ) {
        video.defaultMetadataLine
    } else {
        remember(
            video.resolutionBadge,
            video.formattedSize,
            video.extensionUppercase,
            video.bucketName,
            globalSettings.showResolutionBadge,
            globalSettings.showFileSize,
            globalSettings.showFileExtension
        ) {
            buildList(3) {
                if (globalSettings.showResolutionBadge) add(video.resolutionBadge)
                if (globalSettings.showFileSize && video.formattedSize.isNotEmpty()) add(video.formattedSize)
                if (globalSettings.showFileExtension) add(video.extensionUppercase)
            }.joinToString(" • ").ifEmpty { video.bucketName }
        }
    }
    val durationLabel = video.formattedDuration

    val isM3E = onyxTheme.isMaterialExpressive
    val thumbShape = if (isM3E) {
        M3eVideoThumbShape
    } else {
        remember(onyxTheme.thumbnailCornerRadius) {
            RoundedCornerShape(onyxTheme.thumbnailCornerRadius)
        }
    }
    val rowHighlightShape = remember(onyxTheme.thumbnailCornerRadius) {
        RoundedCornerShape((onyxTheme.thumbnailCornerRadius + 4.dp).coerceIn(10.dp, 18.dp))
    }
    val rowVerticalPadding = if (compact) {
        (onyxTheme.rowVerticalPadding * 0.7f).coerceAtLeast(4.dp)
    } else {
        onyxTheme.rowVerticalPadding
    }
    val isWireframe = onyxTheme.appThemePalette.isWireframe
    val lastAccentTextColor = when {
        isWireframe -> TextPrimary
        onyxTheme.isLightTheme && onyxTheme.accentColor.luminance() > 0.30f ->
            lerp(onyxTheme.accentColor, Color(0xFF111318), 0.34f)
        else -> onyxTheme.accentColor
    }
    val lastPillFillColor = if (isWireframe) {
        Color.Transparent
    } else {
        onyxTheme.accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.14f else 0.18f)
    }
    val lastPillBorderColor = if (isWireframe) {
        onyxTheme.badgeBorderColor
    } else {
        lastAccentTextColor.copy(alpha = if (onyxTheme.isLightTheme) 0.78f else 0.85f)
    }
    val lastRowHighlightFill = when {
        isWireframe && onyxTheme.isLightTheme -> Color(0x0A111318)
        isWireframe -> Color(0x0EFFFFFF)
        onyxTheme.isLightTheme -> onyxTheme.accentColor.copy(alpha = 0.08f)
        else -> onyxTheme.accentColor.copy(alpha = 0.09f)
    }
    val lastRowHighlightBorder = when {
        isWireframe -> onyxTheme.badgeBorderColor.copy(alpha = 0.78f)
        onyxTheme.isLightTheme -> lastAccentTextColor.copy(alpha = 0.32f)
        else -> onyxTheme.accentColor.copy(alpha = 0.28f)
    }
    val titleColor = MaterialTheme.colorScheme.onSurface
    val titleWeight = FontWeight.Normal

    val selectionProgressState = rememberSelectionProgress(isSelected)
    val dimAlphaState = rememberUnselectedDimAlpha(isMultiSelectMode, isSelected)
    val modeProgressState = rememberSelectionModeProgress(isMultiSelectMode)
    val accentColor = onyxTheme.accentColor
    val isLightTheme = onyxTheme.isLightTheme
    val rowInteractionSource = remember { MutableInteractionSource() }
    val thumbInteractionSource = remember { MutableInteractionSource() }

    val m3eCardShape = m3eSegmentedListShape(segment)
    val m3eCardBg = when {
        isSelected -> onyxTheme.m3SecondaryContainer
        onyxTheme.isLightTheme -> onyxTheme.m3SurfaceContainerLowest
        onyxTheme.baseThemeMode == com.example.model.AppBaseThemeMode.AMOLED -> onyxTheme.m3SurfaceContainerLow
        else -> onyxTheme.m3SurfaceContainer
    }
    val isPureGlass = !isM3E && onyxTheme.isPureGlassActive
    val pureCardShape = remember { RoundedCornerShape(16.dp) }
    val pureRimBrush = remember(
        isPureGlass,
        onyxTheme.enableBackdropBlur,
        isLightTheme,
        onyxTheme.baseThemeMode,
        onyxTheme.borderGlowIntensity,
        onyxTheme.accentColor
    ) {
        if (isPureGlass && onyxTheme.enableBackdropBlur) pureGlassDirectionalRimBrush(onyxTheme) else null
    }
    Box(
        modifier = when {
            isM3E -> Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 1.75.dp)
                .graphicsLayer { alpha = dimAlphaState.value }
                .clip(m3eCardShape)
                .background(m3eCardBg)
            isPureGlass -> {
                val cardBg = if (onyxTheme.enableBackdropBlur) {
                    onyxTheme.glassSurfaceColor
                } else {
                    resolveSolidFallbackSurfaceColor(onyxTheme)
                }
                val cardBorderModifier = if (pureRimBrush != null) {
                    Modifier.border(1.0.dp, pureRimBrush, pureCardShape)
                } else {
                    Modifier.border(1.0.dp, resolveSolidFallbackBorderColor(onyxTheme), pureCardShape)
                }
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 3.5.dp)
                    .graphicsLayer { alpha = dimAlphaState.value }
                    .clip(pureCardShape)
                    .background(cardBg)
                    .then(cardBorderModifier)
            }
            else -> Modifier.fillMaxWidth()
        }
    ) {
        if (isPureGlass && onyxTheme.enableFolderEffects) {
            PureGlassRowAmbientWash(
                video = video,
                isLight = isLightTheme,
                modifier = Modifier.matchParentSize()
            )
        }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isPureGlass || isM3E) Modifier else Modifier.graphicsLayer { alpha = dimAlphaState.value })
            .then(
                if (isM3E) {
                    Modifier
                } else {
                    Modifier.drawBehind {
                        drawInsetRoundedSelectionBackdrop(
                            progress = selectionProgressState.value,
                            isLightTheme = isLightTheme
                        )
                    }
                }
            )
            .combinedClickable(
                interactionSource = rowInteractionSource,
                indication = null,
                onClick = {
                    if (isMultiSelectMode) haptic.performSelectionToggleHaptic()
                    onClick()
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .padding(
                horizontal = if (isPureGlass || isM3E) 12.dp else 16.dp,
                vertical = rowVerticalPadding
            )
            .testTag("video_row_${video.id}")
    ) {
        OnyxAnimatedInlineCheckbox(
            visible = isMultiSelectMode,
            isSelected = isSelected,
            contentDescription = stringResource(R.string.cd_select_video),
            checkedTint = if (isM3E) onyxTheme.m3Primary else accentColor,
            uncheckedTint = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary
        )

        // Left side: 16:9 specular-framed real video thumbnail scaled by ListRowDensity
        val thumbH = if (compact) {
            (onyxTheme.rowThumbnailHeight * 0.85f).coerceAtLeast(42.dp)
        } else {
            onyxTheme.rowThumbnailHeight
        }
        val thumbW = if (compact) {
            (onyxTheme.rowVideoThumbWidth * 0.85f).coerceAtLeast(72.dp)
        } else {
            onyxTheme.rowVideoThumbWidth
        }
        Box(
            modifier = Modifier
                .width(thumbW)
                .height(thumbH)
                .clip(thumbShape)
                .background(Color(0xFF141416))
                .border(
                    width = 0.6.dp,
                    color = Color.White.copy(alpha = 0.10f),
                    shape = thumbShape
                )
                .combinedClickable(
                    interactionSource = thumbInteractionSource,
                    indication = null,
                    onClick = {
                        if (isMultiSelectMode) haptic.performSelectionToggleHaptic()
                        onThumbnailClick()
                    },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                )
        ) {
            VideoAsyncThumbnail(
                video = video,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = 1f + (OnyxMotion.SelectedThumbZoomScale - 1f) * selectionProgressState.value
                        scaleX = s
                        scaleY = s
                    }
            )

            // Compact bottom-left subtitle format badge ("SRT", "ASS", "VTT", "PGS", "SUB")
            val hasProgressBar = resolveThumbnailDisplayProgress(video) > 0f
            val subtitleTag = if (globalSettings.showSubtitleTag) {
                LocalOnyxSubtitleTagLookup.current(video)
            } else {
                null
            }
            if (subtitleTag != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(
                            start = 4.dp,
                            end = 4.dp,
                            top = 4.dp,
                            bottom = if (hasProgressBar) 8.dp else 4.dp
                        )
                        .clip(OnyxListBadgeShape4Dp)
                        .background(Color(0xCC000000))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                        .testTag("video_subtitle_tag_pill")
                ) {
                    Text(
                        text = subtitleTag,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 9.sp,
                        color = Color.White
                    )
                }
            }

            // Tiny bottom-right dark duration badge ("14:20")
            if (durationLabel.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            start = 4.dp,
                            end = 4.dp,
                            top = 4.dp,
                            bottom = if (hasProgressBar) 8.dp else 4.dp
                        )
                        .clip(OnyxListBadgeShape4Dp)
                        .background(Color(0xCC000000))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = durationLabel,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 9.sp,
                        color = Color.White
                    )
                }
            }

            OnyxThumbnailProgressBar(video = video)
        }

        Spacer(modifier = Modifier.width(14.dp))

        // Right side: Crisp white video title (max 2 lines) + muted grey metadata
        Column(modifier = Modifier.weight(1f)) {
            val resolvedRowTitleColor = if (isM3E && isSelected) {
                onyxTheme.m3OnSecondaryContainer
            } else {
                titleColor
            }
            Text(
                text = video.title,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = if (isM3E) FontWeight.Medium else titleWeight,
                fontSize = if (compact) 14.sp else 15.sp,
                color = resolvedRowTitleColor,
                maxLines = if (compact) 1 else 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isPinned) {
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clip(if (isM3E) RoundedCornerShape(6.dp) else OnyxListBadgeShape4Dp)
                            .background(if (isM3E) onyxTheme.m3SurfaceContainerHighest else onyxTheme.badgeFillColor)
                            .then(
                                if (isM3E) {
                                    Modifier
                                } else {
                                    Modifier.border(onyxTheme.badgeBorderWidth, onyxTheme.badgeBorderColor, OnyxListBadgeShape4Dp)
                                }
                            )
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.badge_pin),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextPrimary
                        )
                    }
                }
                if (isLastPlayed) {
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clip(if (isM3E) RoundedCornerShape(6.dp) else OnyxListBadgeShape4Dp)
                            .background(if (isM3E) onyxTheme.m3TertiaryContainer else lastPillFillColor)
                            .then(
                                if (isM3E) {
                                    Modifier
                                } else {
                                    Modifier.border(
                                        width = if (isWireframe) 1.0.dp else 0.75.dp,
                                        color = lastPillBorderColor,
                                        shape = OnyxListBadgeShape4Dp
                                    )
                                }
                            )
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                            .testTag("video_last_badge_${video.id}")
                    ) {
                        Text(
                            text = stringResource(R.string.badge_last),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = if (isM3E) onyxTheme.m3OnTertiaryContainer else lastAccentTextColor
                        )
                    }
                }
                if (globalSettings.showNewTag && video.isNew) {
                    Box(
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .clip(if (isM3E) RoundedCornerShape(6.dp) else OnyxListBadgeShape4Dp)
                            .background(if (isM3E) onyxTheme.m3PrimaryContainer else onyxTheme.badgeFillColor)
                            .then(
                                if (isM3E) {
                                    Modifier
                                } else {
                                    Modifier.border(onyxTheme.badgeBorderWidth, onyxTheme.badgeBorderColor, OnyxListBadgeShape4Dp)
                                }
                            )
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.badge_new),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = if (isM3E) onyxTheme.m3OnPrimaryContainer else TextPrimary
                        )
                    }
                }
                Text(
                    text = metadataLine,
                    fontSize = 12.sp,
                    color = if (isM3E && isSelected) onyxTheme.m3OnSecondaryContainer.copy(alpha = 0.80f) else if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Three dots menu icon (⋮) — faded out and disabled during multi-select
        Box {
            IconButton(
                onClick = { showMenu = true },
                enabled = !isMultiSelectMode,
                modifier = Modifier
                    .size(34.dp)
                    .graphicsLayer { alpha = 1f - modeProgressState.value.coerceIn(0f, 1f) }
                    .testTag("video_more_menu_${video.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = if (isMultiSelectMode) null else stringResource(R.string.cd_video_actions),
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            VideoRowActionsDropdown(
                expanded = showMenu,
                isWatched = video.watchStatus == WatchStatus.WATCHED,
                isFavorite = isFavorite,
                isPinned = isPinned,
                onDismiss = { showMenu = false },
                onPlay = onPlay,
                onTogglePin = onTogglePin,
                onToggleFavorite = onToggleFavorite,
                onAddToPlaylist = onAddToPlaylist,
                onLockInVault = onLockInVault,
                onToggleWatched = onToggleWatched,
                onRename = onRenameVideo,
                onDelete = onDeleteVideo,
                onFileDetails = onInspectVideo,
                onShare = { onShareVideo?.invoke() ?: OnyxShareHelper.shareVideo(rowContext, video) },
                removeFromPlaylistLabel = removeFromPlaylistLabel,
                onRemoveFromPlaylist = onRemoveFromPlaylist
            )
        }
    }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OnyxCinemaGridCard(
    video: VideoItem,
    globalSettings: NocturneGlobalSettings,
    isSelected: Boolean,
    isFavorite: Boolean = false,
    isPinned: Boolean = false,
    isLastPlayed: Boolean = false,
    isSeen: Boolean = false,
    isMultiSelectMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onThumbnailClick: () -> Unit = onClick,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit = {},
    onTogglePin: (() -> Unit)? = null,
    onAddToPlaylist: () -> Unit,
    onLockInVault: () -> Unit,
    onToggleWatched: () -> Unit,
    onRenameVideo: () -> Unit,
    onDeleteVideo: () -> Unit,
    onInspectVideo: () -> Unit,
    onShareVideo: (() -> Unit)? = null
) {
    val onyxTheme = LocalOnyxThemeState.current
    val cardContext = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var showMenu by remember { mutableStateOf(false) }

    val gridShape = remember(onyxTheme.thumbnailCornerRadius) {
        RoundedCornerShape(onyxTheme.thumbnailCornerRadius)
    }
    val isWireframe = onyxTheme.appThemePalette.isWireframe
    val lastAccentTextColor = when {
        isWireframe -> TextPrimary
        onyxTheme.isLightTheme && onyxTheme.accentColor.luminance() > 0.30f ->
            lerp(onyxTheme.accentColor, Color(0xFF111318), 0.34f)
        else -> onyxTheme.accentColor
    }
    val lastPillFillColor = if (isWireframe) {
        Color.Transparent
    } else {
        onyxTheme.accentColor.copy(alpha = if (onyxTheme.isLightTheme) 0.14f else 0.18f)
    }
    val lastPillBorderColor = if (isWireframe) {
        onyxTheme.badgeBorderColor
    } else {
        lastAccentTextColor.copy(alpha = if (onyxTheme.isLightTheme) 0.78f else 0.85f)
    }
    val lastCardHighlightFill = when {
        isWireframe && onyxTheme.isLightTheme -> Color(0x0A111318)
        isWireframe -> Color(0x0EFFFFFF)
        onyxTheme.isLightTheme -> onyxTheme.accentColor.copy(alpha = 0.08f)
        else -> onyxTheme.accentColor.copy(alpha = 0.09f)
    }
    val lastCardHighlightBorder = when {
        isWireframe -> onyxTheme.badgeBorderColor.copy(alpha = 0.78f)
        onyxTheme.isLightTheme -> lastAccentTextColor.copy(alpha = 0.34f)
        else -> onyxTheme.accentColor.copy(alpha = 0.30f)
    }
    val titleColor = MaterialTheme.colorScheme.onSurface
    val titleWeight = FontWeight.Normal

    val selectionProgressState = rememberSelectionProgress(isSelected)
    val dimAlphaState = rememberUnselectedDimAlpha(isMultiSelectMode, isSelected)
    val modeProgressState = rememberSelectionModeProgress(isMultiSelectMode)
    val accentColor = onyxTheme.accentColor
    val isLightTheme = onyxTheme.isLightTheme
    val cardInteractionSource = remember { MutableInteractionSource() }
    val thumbInteractionSource = remember { MutableInteractionSource() }

    val isM3E = onyxTheme.isMaterialExpressive
    val m3eCardBg = when {
        isSelected -> onyxTheme.m3SecondaryContainer
        onyxTheme.isLightTheme -> onyxTheme.m3SurfaceContainerLowest
        onyxTheme.baseThemeMode == com.example.model.AppBaseThemeMode.AMOLED -> onyxTheme.m3SurfaceContainerLow
        else -> onyxTheme.m3SurfaceContainer
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isM3E) {
                    Modifier
                        .clip(M3eGridCardShape)
                        .background(m3eCardBg)
                        .padding(8.dp)
                } else {
                    Modifier.drawBehind {
                        drawInsetRoundedSelectionBackdrop(
                            progress = selectionProgressState.value,
                            isLightTheme = isLightTheme,
                            horizontalInset = 0.dp,
                            verticalInset = 0.dp,
                            cornerRadius = onyxTheme.thumbnailCornerRadius + 2.dp
                        )
                    }
                }
            )
            .graphicsLayer {
                alpha = dimAlphaState.value
                val p = selectionProgressState.value
                val s = 1f + (OnyxMotion.SelectedCardInsetScale - 1f) * p
                scaleX = s
                scaleY = s
            }
            .combinedClickable(
                interactionSource = cardInteractionSource,
                indication = null,
                onClick = {
                    if (isMultiSelectMode) haptic.performSelectionToggleHaptic()
                    onClick()
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
    ) {
        val durationLabel = video.formattedDuration
        val metaLine = if (
            globalSettings.showResolutionBadge &&
            globalSettings.showFileSize &&
            globalSettings.showFileExtension
        ) {
            video.defaultMetadataLine
        } else {
            remember(
                video.resolutionBadge,
                video.formattedSize,
                video.extensionUppercase,
                globalSettings.showResolutionBadge,
                globalSettings.showFileSize,
                globalSettings.showFileExtension
            ) {
                buildList(3) {
                    if (globalSettings.showResolutionBadge) add(video.resolutionBadge)
                    if (globalSettings.showFileSize && video.formattedSize.isNotEmpty()) add(video.formattedSize)
                    if (globalSettings.showFileExtension) add(video.extensionUppercase)
                }.joinToString(" • ")
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(gridShape)
                .background(Color(0xFF141416))
                .border(
                    width = 0.6.dp,
                    color = Color.White.copy(alpha = 0.10f),
                    shape = gridShape
                )
                .combinedClickable(
                    interactionSource = thumbInteractionSource,
                    indication = null,
                    onClick = {
                        if (isMultiSelectMode) haptic.performSelectionToggleHaptic()
                        onThumbnailClick()
                    },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                )
        ) {
            VideoAsyncThumbnail(
                video = video,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = 1f + (OnyxMotion.SelectedThumbZoomScale - 1f) * selectionProgressState.value
                        scaleX = s
                        scaleY = s
                    }
            )
            OnyxAnimatedBadgeCheckbox(
                visible = isMultiSelectMode,
                isSelected = isSelected,
                contentDescription = stringResource(R.string.action_select),
                accentColor = if (isM3E) onyxTheme.m3Primary else accentColor,
                compact = true,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
            )
            val hasGridProgressBar = resolveThumbnailDisplayProgress(video) > 0f
            val gridSubtitleTag = if (globalSettings.showSubtitleTag) {
                LocalOnyxSubtitleTagLookup.current(video)
            } else {
                null
            }
            if (gridSubtitleTag != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(
                            start = 6.dp,
                            end = 6.dp,
                            top = 6.dp,
                            bottom = if (hasGridProgressBar) 10.dp else 6.dp
                        )
                        .clip(OnyxListBadgeShape4Dp)
                        .background(Color(0xCC000000))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                        .testTag("video_subtitle_tag_pill")
                ) {
                    Text(
                        text = gridSubtitleTag,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = Color.White
                    )
                }
            }
            if (durationLabel.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            start = 6.dp,
                            end = 6.dp,
                            top = 6.dp,
                            bottom = if (hasGridProgressBar) 10.dp else 6.dp
                        )
                        .clip(OnyxListBadgeShape4Dp)
                        .background(Color(0xCC000000))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = durationLabel,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = Color.White
                    )
                }
            }
            OnyxThumbnailProgressBar(video = video)
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = titleWeight,
                    fontSize = 13.sp,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isPinned) {
                        val pinShape = if (isM3E) RoundedCornerShape(6.dp) else OnyxListBadgeShape4Dp
                        Box(
                            modifier = Modifier
                                .padding(end = 5.dp)
                                .clip(pinShape)
                                .background(if (isM3E) onyxTheme.m3SurfaceContainerHighest else onyxTheme.badgeFillColor)
                                .then(
                                    if (isM3E) Modifier
                                    else Modifier.border(onyxTheme.badgeBorderWidth, onyxTheme.badgeBorderColor, OnyxListBadgeShape4Dp)
                                )
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.badge_pin),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextPrimary
                            )
                        }
                    }
                    if (isLastPlayed) {
                        val lastShape = if (isM3E) RoundedCornerShape(6.dp) else OnyxListBadgeShape4Dp
                        Box(
                            modifier = Modifier
                                .padding(end = 5.dp)
                                .clip(lastShape)
                                .background(if (isM3E) onyxTheme.m3TertiaryContainer else lastPillFillColor)
                                .then(
                                    if (isM3E) Modifier
                                    else Modifier.border(
                                        width = if (isWireframe) 1.0.dp else 0.75.dp,
                                        color = lastPillBorderColor,
                                        shape = OnyxListBadgeShape4Dp
                                    )
                                )
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                .testTag("video_last_badge_${video.id}")
                        ) {
                            Text(
                                text = stringResource(R.string.badge_last),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = if (isM3E) onyxTheme.m3OnTertiaryContainer else lastAccentTextColor
                            )
                        }
                    }
                    if (globalSettings.showNewTag && video.isNew) {
                        val newShape = if (isM3E) RoundedCornerShape(6.dp) else OnyxListBadgeShape4Dp
                        Box(
                            modifier = Modifier
                                .padding(end = 5.dp)
                                .clip(newShape)
                                .background(if (isM3E) onyxTheme.m3PrimaryContainer else onyxTheme.badgeFillColor)
                                .then(
                                    if (isM3E) Modifier
                                    else Modifier.border(onyxTheme.badgeBorderWidth, onyxTheme.badgeBorderColor, OnyxListBadgeShape4Dp)
                                )
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.badge_new),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = if (isM3E) onyxTheme.m3OnPrimaryContainer else TextPrimary
                            )
                        }
                    }
                    Text(
                        text = metaLine,
                        fontSize = 11.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    enabled = !isMultiSelectMode,
                    modifier = Modifier
                        .size(26.dp)
                        .graphicsLayer { alpha = 1f - modeProgressState.value.coerceIn(0f, 1f) }
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = if (isMultiSelectMode) null else stringResource(R.string.action_more),
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                VideoRowActionsDropdown(
                    expanded = showMenu,
                    isWatched = video.watchStatus == WatchStatus.WATCHED,
                    isFavorite = isFavorite,
                    isPinned = isPinned,
                    onDismiss = { showMenu = false },
                    onPlay = onPlay,
                    onTogglePin = onTogglePin,
                    onToggleFavorite = onToggleFavorite,
                    onAddToPlaylist = onAddToPlaylist,
                    onLockInVault = onLockInVault,
                    onToggleWatched = onToggleWatched,
                    onRename = onRenameVideo,
                    onDelete = onDeleteVideo,
                    onFileDetails = onInspectVideo,
                    onShare = { onShareVideo?.invoke() ?: OnyxShareHelper.shareVideo(cardContext, video) }
                )
            }
        }
    }
}

@Composable
private fun VideoRowActionsDropdown(
    expanded: Boolean,
    isWatched: Boolean,
    isFavorite: Boolean = false,
    isPinned: Boolean = false,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onTogglePin: (() -> Unit)? = null,
    onToggleFavorite: () -> Unit = {},
    onAddToPlaylist: () -> Unit,
    onLockInVault: () -> Unit,
    onToggleWatched: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onFileDetails: () -> Unit,
    onShare: (() -> Unit)? = null,
    removeFromPlaylistLabel: String? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null
) {
    val onyxTheme = LocalOnyxThemeState.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(14.dp),
        containerColor = if (onyxTheme.isLightTheme) onyxTheme.modalSurfaceColor else onyxTheme.glassSurfaceColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor)
    ) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_play), color = TextPrimary, fontSize = 13.sp) },
            leadingIcon = {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(17.dp))
            },
            onClick = {
                onDismiss()
                onPlay()
            }
        )
        if (onTogglePin != null) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(if (isPinned) R.string.action_unpin else R.string.menu_pin_to_top),
                        color = TextPrimary,
                        fontSize = 13.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = OnyxPinTopIcon,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                },
                onClick = {
                    onDismiss()
                    onTogglePin()
                }
            )
        }
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(if (isFavorite) R.string.menu_remove_from_favorites else R.string.menu_add_to_favorites),
                    color = TextPrimary,
                    fontSize = 13.sp
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = null,
                    tint = if (isFavorite) NocturneCoral else TextPrimary,
                    modifier = Modifier.size(17.dp)
                )
            },
            onClick = {
                onDismiss()
                onToggleFavorite()
            }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_add_to_playlist), color = TextPrimary, fontSize = 13.sp) },
            leadingIcon = {
                Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(17.dp))
            },
            onClick = {
                onDismiss()
                onAddToPlaylist()
            }
        )
        if (removeFromPlaylistLabel != null && onRemoveFromPlaylist != null) {
            DropdownMenuItem(
                text = { Text(removeFromPlaylistLabel, color = NocturneCoral, fontSize = 13.sp) },
                leadingIcon = {
                    Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = null, tint = NocturneCoral, modifier = Modifier.size(17.dp))
                },
                onClick = {
                    onDismiss()
                    onRemoveFromPlaylist()
                }
            )
        }
        if (onShare != null) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_share), color = TextPrimary, fontSize = 13.sp) },
                leadingIcon = {
                    Icon(Icons.Default.Share, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(17.dp))
                },
                onClick = {
                    onDismiss()
                    onShare()
                }
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_rename), color = TextPrimary, fontSize = 13.sp) },
            leadingIcon = {
                Icon(Icons.Default.Edit, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(17.dp))
            },
            onClick = {
                onDismiss()
                onRename()
            }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_lock_in_vault), color = TextPrimary, fontSize = 13.sp) },
            leadingIcon = {
                Icon(Icons.Default.Lock, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(17.dp))
            },
            onClick = {
                onDismiss()
                onLockInVault()
            }
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(if (isWatched) R.string.menu_mark_unwatched else R.string.menu_mark_watched),
                    color = TextPrimary,
                    fontSize = 13.sp
                )
            },
            leadingIcon = {
                Icon(Icons.Default.DoneAll, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(17.dp))
            },
            onClick = {
                onDismiss()
                onToggleWatched()
            }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_delete), color = NocturneCoral, fontSize = 13.sp) },
            leadingIcon = {
                Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = NocturneCoral, modifier = Modifier.size(17.dp))
            },
            onClick = {
                onDismiss()
                onDelete()
            }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_file_details), color = TextPrimary, fontSize = 13.sp) },
            leadingIcon = {
                Icon(Icons.Default.Info, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(17.dp))
            },
            onClick = {
                onDismiss()
                onFileDetails()
            }
        )
    }
}

// ============================================================================
// SECTION 4 TAB 2: CHRONOLOGICAL WATCH HISTORY (TODAY, YESTERDAY, EARLIER)
// ============================================================================

@Composable
private fun OnyxHistoryTabContent(
    historyGroups: HistoryGroupsState,
    favoriteVideoUris: Set<String> = emptySet(),
    listSwipeGesturesEnabled: Boolean = true,
    isScrollSyncEnabled: Boolean = true,
    scrollToTopTick: Int = 0,
    onPlayVideo: (VideoItem, List<VideoItem>) -> Unit,
    onPlayVideoFromStart: (VideoItem, List<VideoItem>) -> Unit = onPlayVideo,
    onToggleFavorite: (String) -> Unit = {},
    onRemoveFromHistory: (VideoItem) -> Unit,
    onSwipeRemoveFromHistory: (VideoItem) -> Unit = onRemoveFromHistory,
    onMoveToVault: (VideoItem) -> Unit,
    onInspectVideo: (VideoItem) -> Unit,
    onClearAllHistory: () -> Unit
) {
    val videos = historyGroups.allHistoryVideos
    if (videos.isEmpty()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp)
                .testTag("empty_history_state")
        ) {
            val historyTheme = LocalOnyxThemeState.current
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (historyTheme.isAureoleTheme) {
                    AureoleSleepyHistoryDoodle(isLight = historyTheme.isLightTheme)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(40.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.empty_history_title),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        if (historyTheme.isAureoleTheme) R.string.theme_aureole_empty_history
                        else R.string.empty_history_body
                    ),
                    fontSize = 13.sp,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val historyListState = rememberOnyxLazyListState(prefetchItemCount = 4)
    val initialHistoryScrollTick = remember { scrollToTopTick }
    LaunchedEffect(scrollToTopTick) {
        if (scrollToTopTick != initialHistoryScrollTick && scrollToTopTick > 0) {
            historyListState.animateScrollToItem(0)
        }
    }

    var optimisticallyRemovedKeys by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(videos) {
        if (optimisticallyRemovedKeys.isNotEmpty()) {
            val liveKeys = videos.mapTo(HashSet(videos.size)) { it.stableItemKey }
            val stillPresent = optimisticallyRemovedKeys.filterTo(LinkedHashSet()) { it in liveKeys }
            if (stillPresent.size != optimisticallyRemovedKeys.size) {
                optimisticallyRemovedKeys = stillPresent
            }
        }
    }
    val visibleHistoryVideos = remember(videos, optimisticallyRemovedKeys) {
        if (optimisticallyRemovedKeys.isEmpty()) {
            videos
        } else {
            videos.filterNot { it.stableItemKey in optimisticallyRemovedKeys }
        }
    }
    val todayVideos = remember(historyGroups.todayVideos, optimisticallyRemovedKeys) {
        if (optimisticallyRemovedKeys.isEmpty()) {
            historyGroups.todayVideos
        } else {
            historyGroups.todayVideos.filterNot { it.stableItemKey in optimisticallyRemovedKeys }
        }
    }
    val yesterdayVideos = remember(historyGroups.yesterdayVideos, optimisticallyRemovedKeys) {
        if (optimisticallyRemovedKeys.isEmpty()) {
            historyGroups.yesterdayVideos
        } else {
            historyGroups.yesterdayVideos.filterNot { it.stableItemKey in optimisticallyRemovedKeys }
        }
    }
    val earlierVideos = remember(historyGroups.earlierVideos, optimisticallyRemovedKeys) {
        if (optimisticallyRemovedKeys.isEmpty()) {
            historyGroups.earlierVideos
        } else {
            historyGroups.earlierVideos.filterNot { it.stableItemKey in optimisticallyRemovedKeys }
        }
    }

    val historyOnyxTheme = LocalOnyxThemeState.current
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (historyOnyxTheme.isMaterialExpressive) 16.dp else 12.dp, vertical = if (historyOnyxTheme.isMaterialExpressive) 4.dp else 0.dp)
        ) {
            if (historyOnyxTheme.isMaterialExpressive) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .background(historyOnyxTheme.m3TertiaryContainer)
                        .clickable(onClick = onClearAllHistory)
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                        .testTag("clear_all_history_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = null,
                        tint = historyOnyxTheme.m3OnTertiaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_clear_all_history),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = historyOnyxTheme.m3OnTertiaryContainer
                    )
                }
            } else {
                TextButton(
                    onClick = onClearAllHistory,
                    modifier = Modifier.testTag("clear_all_history_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_clear_all_history),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                }
            }
        }

        val dockBottomClearance = LocalOnyxDockBottomClearance.current
        val historyContext = LocalContext.current
        val flatHistorySlotVideos = remember(todayVideos, yesterdayVideos, earlierVideos) {
            buildList<VideoItem?>(todayVideos.size + yesterdayVideos.size + earlierVideos.size + 3) {
                if (todayVideos.isNotEmpty()) {
                    add(null) // header
                    addAll(todayVideos)
                }
                if (yesterdayVideos.isNotEmpty()) {
                    add(null) // header
                    addAll(yesterdayVideos)
                }
                if (earlierVideos.isNotEmpty()) {
                    add(null) // header
                    addAll(earlierVideos)
                }
            }
        }
        val latestHistorySlots by rememberUpdatedState(flatHistorySlotVideos)
        LaunchedEffect(historyListState) {
            snapshotFlow {
                if (historyListState.isScrollInProgress) {
                    null
                } else {
                    historyListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
                }
            }
                .distinctUntilChanged()
                .collectLatest { lastVisibleSlotIdx ->
                    if (lastVisibleSlotIdx == null) return@collectLatest
                    delay(70L)
                    if (historyListState.isScrollInProgress) return@collectLatest
                    val slots = latestHistorySlots
                    if (lastVisibleSlotIdx >= 0 && lastVisibleSlotIdx + 1 < slots.size) {
                        val targets = ArrayList<VideoItem>(4)
                        var idx = lastVisibleSlotIdx + 1
                        while (idx < slots.size && targets.size < 4) {
                            slots[idx]?.let { targets.add(it) }
                            idx++
                        }
                        if (targets.isNotEmpty()) {
                            withContext(Dispatchers.IO) {
                                targets.forEach { target ->
                                    if (OnyxThumbnailLoader.getFromMemory(target, isVault = false) == null) {
                                        OnyxThumbnailLoader.loadThumbnail(
                                            context = historyContext,
                                            video = target,
                                            isVault = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
        }
        val (keyedTodayVideos, keyedYesterdayVideos, keyedEarlierVideos) = remember(
            todayVideos,
            yesterdayVideos,
            earlierVideos
        ) {
            val sharedCounts = HashMap<String, Int>((todayVideos.size + yesterdayVideos.size + earlierVideos.size) * 2)
            Triple(
                todayVideos.withUniqueLazyKeys(sharedCounts) { "today_${it.stableItemKey}" },
                yesterdayVideos.withUniqueLazyKeys(sharedCounts) { "yesterday_${it.stableItemKey}" },
                earlierVideos.withUniqueLazyKeys(sharedCounts) { "earlier_${it.stableItemKey}" }
            )
        }
        val historyNavBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val historyBottomPadding = if (dockBottomClearance > 0.dp) {
            dockBottomClearance + 28.dp
        } else {
            historyNavBarInset + 24.dp
        }
        val onyxTheme = LocalOnyxThemeState.current
        val itemReducedMotion = rememberOnyxReducedMotion()
        val itemPlacementSpec = remember(itemReducedMotion) {
            OnyxMotion.itemPlacementSpec(itemReducedMotion)
        }
        val historyTodayLabel = stringResource(R.string.history_section_today)
        val historyYesterdayLabel = stringResource(R.string.history_section_yesterday)
        val historyEarlierLabel = stringResource(R.string.history_section_earlier)
        val restartActionLabel = stringResource(R.string.action_restart)
        val removeActionLabel = stringResource(R.string.action_remove)
        OnyxAutoHideScrollStateSync(
            listState = historyListState,
            enabled = isScrollSyncEnabled
        )
        LazyColumn(
            state = historyListState,
            contentPadding = PaddingValues(bottom = historyBottomPadding),
            modifier = Modifier
                .fillMaxSize()
                .testTag("history_list")
        ) {
            if (keyedTodayVideos.isNotEmpty()) {
                item(key = "history_hdr_today", contentType = "history_section_header") { HistorySectionHeader(historyTodayLabel) }
                itemsIndexed(keyedTodayVideos, key = { _, item -> item.second }, contentType = { _, _ -> "history_video_row" }) { index, (video, _) ->
                    val uriStr = video.uriString
                    val itemKey = video.stableItemKey
                    val restartAction = remember(video, visibleHistoryVideos, onPlayVideoFromStart, restartActionLabel) {
                        OnyxSwipeAction(
                            label = restartActionLabel,
                            icon = Icons.Default.RestartAlt,
                            tone = OnyxSwipeActionTone.UTILITY,
                            onTrigger = { onPlayVideoFromStart(video, visibleHistoryVideos) }
                        )
                    }
                    val removeAction = remember(video, itemKey, onSwipeRemoveFromHistory, removeActionLabel) {
                        OnyxSwipeAction(
                            label = removeActionLabel,
                            icon = Icons.Default.DeleteOutline,
                            tone = OnyxSwipeActionTone.DESTRUCTIVE,
                            dismissOnTrigger = true,
                            onTrigger = {
                                optimisticallyRemovedKeys = optimisticallyRemovedKeys + itemKey
                                onSwipeRemoveFromHistory(video)
                            }
                        )
                    }
                    Column(
                        modifier = Modifier.animateItem(
                            fadeInSpec = null,
                            fadeOutSpec = null,
                            placementSpec = itemPlacementSpec
                        )
                    ) {
                        OnyxSwipeActionRow(
                            enabled = listSwipeGesturesEnabled,
                            startAction = restartAction,
                            endAction = removeAction,
                            pillCornerRadius = if (onyxTheme.isMaterialExpressive) 20.dp else 16.dp
                        ) {
                            OnyxHistoryVideoRow(
                                video = video,
                                isFavorite = uriStr in favoriteVideoUris,
                                segment = resolveLibraryListSegment(index, keyedTodayVideos.size),
                                onClick = remember(video, visibleHistoryVideos, onPlayVideo) { { onPlayVideo(video, visibleHistoryVideos) } },
                                onToggleFavorite = remember(uriStr, onToggleFavorite) { { onToggleFavorite(uriStr) } },
                                onRemoveFromHistory = remember(video, onRemoveFromHistory) { { onRemoveFromHistory(video) } },
                                onMoveToVault = remember(video, onMoveToVault) { { onMoveToVault(video) } },
                                onInspectVideo = remember(video, onInspectVideo) { { onInspectVideo(video) } }
                            )
                        }
                        if (!onyxTheme.isMaterialExpressive) {
                            HorizontalDivider(
                                color = OnyxHairlineDivider,
                                thickness = 0.6.dp,
                                modifier = Modifier.padding(start = 124.dp, end = 16.dp)
                            )
                        }
                    }
                }
            }
            if (keyedYesterdayVideos.isNotEmpty()) {
                item(key = "history_hdr_yesterday", contentType = "history_section_header") { HistorySectionHeader(historyYesterdayLabel) }
                itemsIndexed(keyedYesterdayVideos, key = { _, item -> item.second }, contentType = { _, _ -> "history_video_row" }) { index, (video, _) ->
                    val uriStr = video.uriString
                    val itemKey = video.stableItemKey
                    val restartAction = remember(video, visibleHistoryVideos, onPlayVideoFromStart, restartActionLabel) {
                        OnyxSwipeAction(
                            label = restartActionLabel,
                            icon = Icons.Default.RestartAlt,
                            tone = OnyxSwipeActionTone.UTILITY,
                            onTrigger = { onPlayVideoFromStart(video, visibleHistoryVideos) }
                        )
                    }
                    val removeAction = remember(video, itemKey, onSwipeRemoveFromHistory, removeActionLabel) {
                        OnyxSwipeAction(
                            label = removeActionLabel,
                            icon = Icons.Default.DeleteOutline,
                            tone = OnyxSwipeActionTone.DESTRUCTIVE,
                            dismissOnTrigger = true,
                            onTrigger = {
                                optimisticallyRemovedKeys = optimisticallyRemovedKeys + itemKey
                                onSwipeRemoveFromHistory(video)
                            }
                        )
                    }
                    Column(
                        modifier = Modifier.animateItem(
                            fadeInSpec = null,
                            fadeOutSpec = null,
                            placementSpec = itemPlacementSpec
                        )
                    ) {
                        OnyxSwipeActionRow(
                            enabled = listSwipeGesturesEnabled,
                            startAction = restartAction,
                            endAction = removeAction,
                            pillCornerRadius = if (onyxTheme.isMaterialExpressive) 20.dp else 16.dp
                        ) {
                            OnyxHistoryVideoRow(
                                video = video,
                                isFavorite = uriStr in favoriteVideoUris,
                                segment = resolveLibraryListSegment(index, keyedYesterdayVideos.size),
                                onClick = remember(video, visibleHistoryVideos, onPlayVideo) { { onPlayVideo(video, visibleHistoryVideos) } },
                                onToggleFavorite = remember(uriStr, onToggleFavorite) { { onToggleFavorite(uriStr) } },
                                onRemoveFromHistory = remember(video, onRemoveFromHistory) { { onRemoveFromHistory(video) } },
                                onMoveToVault = remember(video, onMoveToVault) { { onMoveToVault(video) } },
                                onInspectVideo = remember(video, onInspectVideo) { { onInspectVideo(video) } }
                            )
                        }
                        if (!onyxTheme.isMaterialExpressive) {
                            HorizontalDivider(
                                color = OnyxHairlineDivider,
                                thickness = 0.6.dp,
                                modifier = Modifier.padding(start = 124.dp, end = 16.dp)
                            )
                        }
                    }
                }
            }
            if (keyedEarlierVideos.isNotEmpty()) {
                item(key = "history_hdr_earlier", contentType = "history_section_header") { HistorySectionHeader(historyEarlierLabel) }
                itemsIndexed(keyedEarlierVideos, key = { _, item -> item.second }, contentType = { _, _ -> "history_video_row" }) { index, (video, _) ->
                    val uriStr = video.uriString
                    val itemKey = video.stableItemKey
                    val restartAction = remember(video, visibleHistoryVideos, onPlayVideoFromStart, restartActionLabel) {
                        OnyxSwipeAction(
                            label = restartActionLabel,
                            icon = Icons.Default.RestartAlt,
                            tone = OnyxSwipeActionTone.UTILITY,
                            onTrigger = { onPlayVideoFromStart(video, visibleHistoryVideos) }
                        )
                    }
                    val removeAction = remember(video, itemKey, onSwipeRemoveFromHistory, removeActionLabel) {
                        OnyxSwipeAction(
                            label = removeActionLabel,
                            icon = Icons.Default.DeleteOutline,
                            tone = OnyxSwipeActionTone.DESTRUCTIVE,
                            dismissOnTrigger = true,
                            onTrigger = {
                                optimisticallyRemovedKeys = optimisticallyRemovedKeys + itemKey
                                onSwipeRemoveFromHistory(video)
                            }
                        )
                    }
                    Column(
                        modifier = Modifier.animateItem(
                            fadeInSpec = null,
                            fadeOutSpec = null,
                            placementSpec = itemPlacementSpec
                        )
                    ) {
                        OnyxSwipeActionRow(
                            enabled = listSwipeGesturesEnabled,
                            startAction = restartAction,
                            endAction = removeAction,
                            pillCornerRadius = if (onyxTheme.isMaterialExpressive) 20.dp else 16.dp
                        ) {
                            OnyxHistoryVideoRow(
                                video = video,
                                isFavorite = uriStr in favoriteVideoUris,
                                segment = resolveLibraryListSegment(index, keyedEarlierVideos.size),
                                onClick = remember(video, visibleHistoryVideos, onPlayVideo) { { onPlayVideo(video, visibleHistoryVideos) } },
                                onToggleFavorite = remember(uriStr, onToggleFavorite) { { onToggleFavorite(uriStr) } },
                                onRemoveFromHistory = remember(video, onRemoveFromHistory) { { onRemoveFromHistory(video) } },
                                onMoveToVault = remember(video, onMoveToVault) { { onMoveToVault(video) } },
                                onInspectVideo = remember(video, onInspectVideo) { { onInspectVideo(video) } }
                            )
                        }
                        if (!onyxTheme.isMaterialExpressive) {
                            HorizontalDivider(
                                color = OnyxHairlineDivider,
                                thickness = 0.6.dp,
                                modifier = Modifier.padding(start = 124.dp, end = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySectionHeader(title: String) {
    val onyxTheme = LocalOnyxThemeState.current
    val isM3E = onyxTheme.isMaterialExpressive
    Text(
        text = title,
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = if (isM3E) FontWeight.SemiBold else FontWeight.Bold,
        fontSize = if (isM3E) 13.sp else 14.sp,
        letterSpacing = if (isM3E) 0.3.sp else 0.sp,
        color = if (isM3E) onyxTheme.m3Primary else TextPrimary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
    )
}

@Composable
private fun OnyxHistoryVideoRow(
    video: VideoItem,
    isFavorite: Boolean = false,
    segment: LibraryListSegment? = null,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit = {},
    onRemoveFromHistory: () -> Unit,
    onMoveToVault: () -> Unit,
    onInspectVideo: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val historyRowContext = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }
    val isM3E = onyxTheme.isMaterialExpressive
    val thumbShape = if (isM3E) {
        M3eVideoThumbShape
    } else {
        remember(onyxTheme.thumbnailCornerRadius) {
            RoundedCornerShape(onyxTheme.thumbnailCornerRadius)
        }
    }
    val durationLabel = video.formattedDuration
    val watchedSubtitle = video.watchedUpToLabel
    val thumbH = onyxTheme.rowThumbnailHeight
    val thumbW = onyxTheme.rowVideoThumbWidth

    val m3eCardShape = m3eSegmentedListShape(segment)
    val m3eCardBg = when {
        onyxTheme.isLightTheme -> onyxTheme.m3SurfaceContainerLowest
        onyxTheme.baseThemeMode == com.example.model.AppBaseThemeMode.AMOLED -> onyxTheme.m3SurfaceContainerLow
        else -> onyxTheme.m3SurfaceContainer
    }
    val isPureGlass = !isM3E && onyxTheme.isPureGlassActive
    val pureCardShape = remember { RoundedCornerShape(16.dp) }
    val pureRimBrush = remember(
        isPureGlass,
        onyxTheme.enableBackdropBlur,
        onyxTheme.isLightTheme,
        onyxTheme.baseThemeMode,
        onyxTheme.borderGlowIntensity,
        onyxTheme.accentColor
    ) {
        if (isPureGlass && onyxTheme.enableBackdropBlur) pureGlassDirectionalRimBrush(onyxTheme) else null
    }
    Box(
        modifier = when {
            isM3E -> Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 1.75.dp)
                .clip(m3eCardShape)
                .background(m3eCardBg)
            isPureGlass -> {
                val cardBg = if (onyxTheme.enableBackdropBlur) {
                    onyxTheme.glassSurfaceColor
                } else {
                    resolveSolidFallbackSurfaceColor(onyxTheme)
                }
                val cardBorderModifier = if (pureRimBrush != null) {
                    Modifier.border(1.0.dp, pureRimBrush, pureCardShape)
                } else {
                    Modifier.border(1.0.dp, resolveSolidFallbackBorderColor(onyxTheme), pureCardShape)
                }
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 3.5.dp)
                    .clip(pureCardShape)
                    .background(cardBg)
                    .then(cardBorderModifier)
            }
            else -> Modifier.fillMaxWidth()
        }
    ) {
        if (isPureGlass && onyxTheme.enableFolderEffects) {
            PureGlassRowAmbientWash(
                video = video,
                isLight = onyxTheme.isLightTheme,
                modifier = Modifier.matchParentSize()
            )
        }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = if (isPureGlass || isM3E) 12.dp else 16.dp, vertical = onyxTheme.rowVerticalPadding)
    ) {
        Box(
            modifier = Modifier
                .width(thumbW)
                .height(thumbH)
                .clip(thumbShape)
                .background(if (isM3E) onyxTheme.m3SurfaceContainerHigh else Color(0xFF141416))
                .then(
                    if (isM3E) Modifier else Modifier.border(0.6.dp, Color.White.copy(alpha = 0.10f), thumbShape)
                )
        ) {
            VideoAsyncThumbnail(
                video = video,
                modifier = Modifier.fillMaxSize()
            )
            val hasHistoryProgressBar = resolveThumbnailDisplayProgress(video) > 0f
            val historySubtitleTag = LocalOnyxSubtitleTagLookup.current(video)
            if (historySubtitleTag != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(
                            start = 4.dp,
                            end = 4.dp,
                            top = 4.dp,
                            bottom = if (hasHistoryProgressBar) 8.dp else 4.dp
                        )
                        .clip(OnyxListBadgeShape4Dp)
                        .background(Color(0xCC000000))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                        .testTag("video_subtitle_tag_pill")
                ) {
                    Text(
                        text = historySubtitleTag,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.sp,
                        color = Color.White
                    )
                }
            }
            if (durationLabel.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            start = 4.dp,
                            end = 4.dp,
                            top = 4.dp,
                            bottom = if (hasHistoryProgressBar) 8.dp else 4.dp
                        )
                        .clip(OnyxListBadgeShape4Dp)
                        .background(Color(0xCC000000))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = durationLabel,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.sp,
                        color = Color.White
                    )
                }
            }
            OnyxThumbnailProgressBar(video = video)
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            val historyTitleColor = MaterialTheme.colorScheme.onSurface
            Text(
                text = video.title,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 15.sp,
                color = historyTitleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = watchedSubtitle,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                letterSpacing = (-0.3).sp,
                color = TextSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box {
            IconButton(
                onClick = { showMenu = true },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.cd_history_options),
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                shape = RoundedCornerShape(14.dp),
                containerColor = onyxTheme.modalSurfaceColor,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                border = BorderStroke(onyxTheme.dockBorderWidth, onyxTheme.dockBorderColor)
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(if (isFavorite) R.string.menu_remove_from_favorites else R.string.menu_add_to_favorites),
                            color = TextPrimary,
                            fontSize = 13.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = null,
                            tint = if (isFavorite) NocturneCoral else TextPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                    },
                    onClick = {
                        showMenu = false
                        onToggleFavorite()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_share), color = TextPrimary, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.Share, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(17.dp))
                    },
                    onClick = {
                        showMenu = false
                        OnyxShareHelper.shareVideo(historyRowContext, video)
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_remove_from_history), color = TextPrimary, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(17.dp))
                    },
                    onClick = {
                        showMenu = false
                        onRemoveFromHistory()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_lock_in_vault), color = TextPrimary, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(17.dp))
                    },
                    onClick = {
                        showMenu = false
                        onMoveToVault()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_file_details), color = TextPrimary, fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.Info, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(17.dp))
                    },
                    onClick = {
                        showMenu = false
                        onInspectVideo()
                    }
                )
            }
        }
    }
    }
}

// ============================================================================
// SECTION 4 TAB 3: INSTANT-FOCUS SMOKED-GLASS SEARCH & MONOCHROME FILTER PILLS
// ============================================================================

@Composable
private fun OnyxSearchTabContent(
    searchResults: SearchResultsState,
    query: String,
    activePill: SearchQuickFilterPill?,
    globalSettings: NocturneGlobalSettings,
    lastPlayedVideo: VideoItem? = null,
    selectedVideoUris: Set<String>,
    favoriteVideoUris: Set<String> = emptySet(),
    pinnedFolderIds: Set<String> = emptySet(),
    pinnedVideoUris: Set<String> = emptySet(),
    isScrollSyncEnabled: Boolean = true,
    scrollToTopTick: Int = 0,
    onQueryChange: (String) -> Unit,
    onPillToggle: (SearchQuickFilterPill) -> Unit,
    onOpenFolder: (VideoFolder) -> Unit,
    onFolderLongClick: (VideoFolder) -> Unit = {},
    onPlayVideo: (VideoItem, List<VideoItem>) -> Unit,
    onToggleSelectVideo: (String) -> Unit,
    onToggleFavorite: (String) -> Unit = {},
    onTogglePinVideo: (String) -> Unit = {},
    onAddToPlaylist: (String) -> Unit,
    onLockInVault: (String) -> Unit,
    onToggleWatched: (VideoItem) -> Unit,
    onRenameVideo: (VideoItem) -> Unit,
    onDeleteVideo: (VideoItem) -> Unit,
    onInspectVideo: (VideoItem) -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val searchListState = rememberOnyxLazyListState(prefetchItemCount = 4)
    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {
        }
    }
    val initialSearchScrollTick = remember { scrollToTopTick }
    LaunchedEffect(scrollToTopTick) {
        if (scrollToTopTick != initialSearchScrollTick && scrollToTopTick > 0) {
            focusManager.clearFocus()
            searchListState.animateScrollToItem(0)
        }
    }

    val filteredFolders = searchResults.filteredFolders
    val filteredVideos = searchResults.filteredVideos

    Column(modifier = Modifier.fillMaxSize()) {
        // Instant-focus smoked-glass search bar
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    text = stringResource(R.string.search_local_placeholder),
                    color = TextSecondary,
                    fontSize = 14.sp
                )
            },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary)
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear), tint = TextSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = if (onyxTheme.isMaterialExpressive) {
                    if (onyxTheme.isLightTheme) onyxTheme.m3SurfaceContainerLowest else onyxTheme.m3SurfaceContainer
                } else onyxTheme.glassSurfaceColor,
                unfocusedContainerColor = if (onyxTheme.isMaterialExpressive) {
                    if (onyxTheme.isLightTheme) onyxTheme.m3SurfaceContainerLowest else onyxTheme.m3SurfaceContainer
                } else onyxTheme.glassSurfaceColor,
                focusedBorderColor = if (onyxTheme.isMaterialExpressive) onyxTheme.m3Primary else onyxTheme.accentColor,
                unfocusedBorderColor = if (onyxTheme.isMaterialExpressive) onyxTheme.m3OutlineVariant.copy(alpha = 0.4f) else onyxTheme.glassBorderColor,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .focusRequester(focusRequester)
                .testTag("search_input_field")
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Monochrome Quick-Filter Pills: Unwatched, In Progress, 4K / 1080p, Large (> 500MB), Recently Added
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            val isM3ESearch = onyxTheme.isMaterialExpressive
            val searchPillPureRimBrush = remember(
                onyxTheme.isPureGlassActive,
                onyxTheme.enableBackdropBlur,
                onyxTheme.isLightTheme,
                onyxTheme.baseThemeMode,
                onyxTheme.borderGlowIntensity,
                onyxTheme.accentColor
            ) {
                if (onyxTheme.isPureGlassActive && onyxTheme.enableBackdropBlur) pureGlassDirectionalRimBrush(onyxTheme) else null
            }
            SearchQuickFilterPill.entries.forEach { pill ->
                val selected = activePill == pill
                val pillFill = when {
                    isM3ESearch && selected -> onyxTheme.m3SecondaryContainer
                    isM3ESearch -> if (onyxTheme.isLightTheme) onyxTheme.m3SurfaceContainerLowest else onyxTheme.m3SurfaceContainerHigh
                    selected -> OnyxActivePill
                    onyxTheme.isPureGlassActive && !onyxTheme.enableBackdropBlur -> resolveSolidFallbackSurfaceColor(onyxTheme, isElevated = true)
                    else -> onyxTheme.glassSurfaceColor
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(pillFill)
                        .then(
                            when {
                                isM3ESearch -> Modifier
                                searchPillPureRimBrush != null && !selected -> Modifier.border(
                                    width = 1.0.dp,
                                    brush = searchPillPureRimBrush,
                                    shape = CircleShape
                                )
                                else -> Modifier.border(
                                    width = if (onyxTheme.isPureGlassActive && !onyxTheme.enableBackdropBlur) 1.dp else onyxTheme.glassBorderWidth,
                                    color = if (selected) onyxTheme.accentColor
                                    else if (onyxTheme.isPureGlassActive && !onyxTheme.enableBackdropBlur) resolveSolidFallbackBorderColor(onyxTheme)
                                    else onyxTheme.glassBorderColor,
                                    shape = CircleShape
                                )
                            }
                        )
                        .clickable { onPillToggle(pill) }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                        .testTag("search_pill_${pill.name.lowercase(java.util.Locale.ROOT)}")
                ) {
                    Text(
                        text = pill.localizedLabel(),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp,
                        color = when {
                            isM3ESearch && selected -> onyxTheme.m3OnSecondaryContainer
                            isM3ESearch -> onyxTheme.m3OnSurfaceVariant
                            selected -> TextPrimary
                            else -> TextSecondary
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val dockBottomClearance = LocalOnyxDockBottomClearance.current
        val searchRowContext = LocalContext.current
        val searchSwipeEnabled = globalSettings.listSwipeGesturesEnabled && selectedVideoUris.isEmpty()
        val canInstantSearchVaultMove = Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()
        var optimisticallyRemovedSearchKeys by remember { mutableStateOf(emptySet<String>()) }
        LaunchedEffect(filteredVideos) {
            if (optimisticallyRemovedSearchKeys.isNotEmpty()) {
                val liveKeys = filteredVideos.mapTo(HashSet(filteredVideos.size)) { it.stableItemKey }
                val stillPresent = optimisticallyRemovedSearchKeys.filterTo(LinkedHashSet()) { it in liveKeys }
                if (stillPresent.size != optimisticallyRemovedSearchKeys.size) {
                    optimisticallyRemovedSearchKeys = stillPresent
                }
            }
        }
        LaunchedEffect(optimisticallyRemovedSearchKeys) {
            if (optimisticallyRemovedSearchKeys.isNotEmpty()) {
                delay(1500L)
                optimisticallyRemovedSearchKeys = emptySet()
            }
        }
        val visibleSearchVideos = remember(filteredVideos, optimisticallyRemovedSearchKeys) {
            if (optimisticallyRemovedSearchKeys.isEmpty()) {
                filteredVideos
            } else {
                filteredVideos.filterNot { it.stableItemKey in optimisticallyRemovedSearchKeys }
            }
        }
        val isSearchMultiSelect = selectedVideoUris.isNotEmpty()
        val onSearchShareVideo = remember(searchRowContext) {
            { target: VideoItem -> shareVideoWithSystemSheet(searchRowContext, target) }
        }
        val latestSearchVideos by rememberUpdatedState(visibleSearchVideos)
        val searchFolderHeaderOffset = if (filteredFolders.isNotEmpty()) filteredFolders.size + 1 else 0
        LaunchedEffect(searchListState, searchFolderHeaderOffset) {
            snapshotFlow {
                if (searchListState.isScrollInProgress) {
                    null
                } else {
                    searchListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
                }
            }
                .distinctUntilChanged()
                .collectLatest { lastVisibleIdx ->
                    if (lastVisibleIdx == null) return@collectLatest
                    delay(70L)
                    if (searchListState.isScrollInProgress) return@collectLatest
                    val lastVideoIdx = lastVisibleIdx - searchFolderHeaderOffset - 1
                    val currentList = latestSearchVideos
                    if (lastVideoIdx >= 0 && lastVideoIdx + 1 < currentList.size) {
                        val endIdx = (lastVideoIdx + 4).coerceAtMost(currentList.lastIndex)
                        val targets = currentList.subList(lastVideoIdx + 1, endIdx + 1).toList()
                        withContext(Dispatchers.IO) {
                            targets.forEach { target ->
                                if (OnyxThumbnailLoader.getFromMemory(target, isVault = false) == null) {
                                    OnyxThumbnailLoader.loadThumbnail(
                                        context = searchRowContext,
                                        video = target,
                                        isVault = false
                                    )
                                }
                            }
                        }
                    }
                }
        }
        val (keyedSearchFolders, keyedSearchVideos) = remember(filteredFolders, visibleSearchVideos) {
            val sharedCounts = HashMap<String, Int>((filteredFolders.size + visibleSearchVideos.size) * 2)
            filteredFolders.withUniqueLazyKeys(sharedCounts) { "search_folder_${it.stableFolderKey}" } to
                visibleSearchVideos.withUniqueLazyKeys(sharedCounts) { "search_video_${it.stableItemKey}" }
        }
        val searchNavBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val searchBottomPadding = if (dockBottomClearance > 0.dp) {
            dockBottomClearance + 28.dp
        } else {
            searchNavBarInset + 24.dp
        }
        val itemReducedMotion = rememberOnyxReducedMotion()
        val itemPlacementSpec = remember(itemReducedMotion) {
            OnyxMotion.itemPlacementSpec(itemReducedMotion)
        }
        OnyxAutoHideScrollStateSync(
            listState = searchListState,
            enabled = isScrollSyncEnabled
        )
        if (onyxTheme.isAureoleTheme && keyedSearchFolders.isEmpty() && keyedSearchVideos.isEmpty() && (query.isNotBlank() || activePill != null)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp)
                    .padding(bottom = searchBottomPadding)
                    .testTag("empty_search_state")
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AureoleLostSearchDoodle(isLight = onyxTheme.isLightTheme)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.theme_aureole_empty_search),
                        fontSize = 13.sp,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
            return
        }
        LazyColumn(
            state = searchListState,
            contentPadding = PaddingValues(bottom = searchBottomPadding),
            modifier = Modifier.fillMaxSize()
        ) {
            if (keyedSearchFolders.isNotEmpty()) {
                item(key = "search_folders_header", contentType = "section_header") {
                    OnyxSectionOverlineHeader(title = stringResource(R.string.section_matching_folders))
                }
                itemsIndexed(keyedSearchFolders, key = { _, item -> item.second }, contentType = { _, _ -> "search_folder_row" }) { index, (folder, _) ->
                    OnyxBorderlessFolderRow(
                        folder = folder,
                        globalSettings = globalSettings,
                        isPinned = folder.bucketId in pinnedFolderIds,
                        segment = resolveLibraryListSegment(index, keyedSearchFolders.size),
                        onClick = remember(folder, onOpenFolder) { { onOpenFolder(folder) } },
                        onLongClick = remember(folder, onFolderLongClick) { { onFolderLongClick(folder) } }
                    )
                    if (!onyxTheme.isMaterialExpressive) {
                        HorizontalDivider(
                            color = OnyxHairlineDivider,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(start = 94.dp, end = 16.dp)
                        )
                    }
                }
            }

            if (keyedSearchVideos.isNotEmpty()) {
                item(key = "search_videos_header", contentType = "section_header") {
                    OnyxSectionOverlineHeader(title = stringResource(R.string.section_matching_local_videos))
                }
            }

            itemsIndexed(keyedSearchVideos, key = { _, item -> item.second }, contentType = { _, _ -> "search_video_row" }) { index, (video, _) ->
                val uriStr = video.uriString
                val searchItemKey = video.stableItemKey
                val isSelected = uriStr in selectedVideoUris
                val isFavorite = uriStr in favoriteVideoUris
                val isLastPlayed = globalSettings.highlightLastMediaInFolder &&
                    video.matchesPlaybackTarget(lastPlayedVideo)
                val isSeen = !isLastPlayed && video.isSeenOrWatched()
                val handleSearchSwipeLockInVault: (String) -> Unit = remember(searchItemKey, canInstantSearchVaultMove, onLockInVault) {
                    { targetUri ->
                        if (canInstantSearchVaultMove) {
                            optimisticallyRemovedSearchKeys = optimisticallyRemovedSearchKeys + searchItemKey
                        }
                        onLockInVault(targetUri)
                    }
                }
                val searchSwipeBaseCtx = LocalContext.current
                val searchSwipeLocalizedCtx = remember(searchSwipeBaseCtx) {
                    OnyxLocaleManager.getLocalizedContext(searchSwipeBaseCtx)
                }
                val startSwipeAction = remember(
                    searchSwipeLocalizedCtx,
                    globalSettings.videoSwipeRightAction,
                    video,
                    canInstantSearchVaultMove,
                    handleSearchSwipeLockInVault,
                    onDeleteVideo,
                    onSearchShareVideo,
                    onRenameVideo,
                    onInspectVideo,
                    searchSwipeLocalizedCtx
                ) {
                    buildVideoListSwipeAction(
                        context = searchSwipeLocalizedCtx,
                        action = globalSettings.videoSwipeRightAction,
                        video = video,
                        canInstantVaultMove = canInstantSearchVaultMove,
                        onLockInVault = handleSearchSwipeLockInVault,
                        onDeleteVideo = onDeleteVideo,
                        onShareVideo = onSearchShareVideo,
                        onRenameVideo = onRenameVideo,
                        onInspectVideo = onInspectVideo
                    )
                }
                val endSwipeAction = remember(
                    searchSwipeLocalizedCtx,
                    globalSettings.videoSwipeLeftAction,
                    video,
                    canInstantSearchVaultMove,
                    handleSearchSwipeLockInVault,
                    onDeleteVideo,
                    onSearchShareVideo,
                    onRenameVideo,
                    onInspectVideo
                ) {
                    buildVideoListSwipeAction(
                        context = searchSwipeLocalizedCtx,
                        action = globalSettings.videoSwipeLeftAction,
                        video = video,
                        canInstantVaultMove = canInstantSearchVaultMove,
                        onLockInVault = handleSearchSwipeLockInVault,
                        onDeleteVideo = onDeleteVideo,
                        onShareVideo = onSearchShareVideo,
                        onRenameVideo = onRenameVideo,
                        onInspectVideo = onInspectVideo
                    )
                }
                val onRowClick = remember(video, uriStr, isSearchMultiSelect, visibleSearchVideos, onToggleSelectVideo, onPlayVideo) {
                    {
                        if (isSearchMultiSelect) {
                            onToggleSelectVideo(uriStr)
                        } else {
                            onPlayVideo(video, visibleSearchVideos)
                        }
                    }
                }
                val onRowLongClick = remember(uriStr, onToggleSelectVideo) { { onToggleSelectVideo(uriStr) } }
                val onRowThumbClick = remember(
                    video,
                    uriStr,
                    isSearchMultiSelect,
                    globalSettings.selectThumbnailToMultiSelect,
                    visibleSearchVideos,
                    onToggleSelectVideo,
                    onPlayVideo
                ) {
                    {
                        if (globalSettings.selectThumbnailToMultiSelect || isSearchMultiSelect) {
                            onToggleSelectVideo(uriStr)
                        } else {
                            onPlayVideo(video, visibleSearchVideos)
                        }
                    }
                }
                Column(
                    modifier = Modifier.animateItem(
                        fadeInSpec = null,
                        fadeOutSpec = null,
                        placementSpec = itemPlacementSpec
                    )
                ) {
                    OnyxSwipeActionRow(
                        enabled = searchSwipeEnabled,
                        startAction = startSwipeAction,
                        endAction = endSwipeAction,
                        pillCornerRadius = if (onyxTheme.isMaterialExpressive) 20.dp else 16.dp
                    ) {
                        OnyxBorderlessVideoRow(
                            video = video,
                            compact = false,
                            globalSettings = globalSettings,
                            isSelected = isSelected,
                            isFavorite = isFavorite,
                            isPinned = uriStr in pinnedVideoUris,
                            isLastPlayed = isLastPlayed,
                            isSeen = isSeen,
                            isMultiSelectMode = isSearchMultiSelect,
                            segment = resolveLibraryListSegment(index, keyedSearchVideos.size),
                            onClick = onRowClick,
                            onLongClick = onRowLongClick,
                            onThumbnailClick = onRowThumbClick,
                            onPlay = remember(video, visibleSearchVideos, onPlayVideo) { { onPlayVideo(video, visibleSearchVideos) } },
                            onToggleFavorite = remember(uriStr, onToggleFavorite) { { onToggleFavorite(uriStr) } },
                            onTogglePin = remember(uriStr, onTogglePinVideo) { { onTogglePinVideo(uriStr) } },
                            onAddToPlaylist = remember(uriStr, onAddToPlaylist) { { onAddToPlaylist(uriStr) } },
                            onLockInVault = remember(uriStr, onLockInVault) { { onLockInVault(uriStr) } },
                            onToggleWatched = remember(video, onToggleWatched) { { onToggleWatched(video) } },
                            onRenameVideo = remember(video, onRenameVideo) { { onRenameVideo(video) } },
                            onDeleteVideo = remember(video, onDeleteVideo) { { onDeleteVideo(video) } },
                            onInspectVideo = remember(video, onInspectVideo) { { onInspectVideo(video) } }
                        )
                    }
                    if (!isLastPlayed && !onyxTheme.isMaterialExpressive) {
                        HorizontalDivider(
                            color = OnyxHairlineDivider,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(start = 124.dp, end = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// MULTI-SELECT BATCH BAR & ASYNC THUMBNAIL LOADER (SECTION 4)
// ============================================================================

@Composable
private fun MultiSelectBatchActionBar(
    selectedCount: Int,
    allSelected: Boolean,
    allSelectedAreFavorites: Boolean,
    allSelectedPinned: Boolean = false,
    allSelectedWatched: Boolean = false,
    accentColor: Color,
    onPlaySelected: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleFavoriteSelected: () -> Unit,
    onTogglePinSelected: () -> Unit = {},
    onToggleWatchedSelected: () -> Unit = {},
    onShareSelected: () -> Unit = {},
    onRenameSelected: () -> Unit,
    onMoveToVault: () -> Unit,
    onDeleteSelected: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onClearSelection: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val canRename = selectedCount == 1

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onyxGlassSurface(
                shape = RoundedCornerShape(22.dp),
                theme = onyxTheme,
                useLiveBackdropBlur = true
            )
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag("multi_select_batch_bar")
    ) {
        // Top Row: "X Selected" + [ Pin/Unpin Pill | Select/Deselect All + Close (✕) ]
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(OnyxActivePill)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.selected_count_format, selectedCount),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = TextPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SelectionWatchedActionPill(
                    allWatched = allSelectedWatched,
                    onClick = onToggleWatchedSelected,
                    testTag = "batch_watched_button"
                )
                SelectionShareActionPill(
                    onClick = onShareSelected,
                    testTag = "batch_share_button"
                )
                SelectionPinActionPill(
                    allPinned = allSelectedPinned,
                    onClick = onTogglePinSelected,
                    testTag = "batch_pin_button"
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(18.dp)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f))
                )
                // 1. Single Morphing Select All (DoneAll) / Deselect All (RemoveCircleOutline) Toggle
                OnyxSelectionSelectAllToggleButton(
                    allSelected = allSelected,
                    accentColor = accentColor,
                    selectContentDescription = stringResource(R.string.cd_select_all),
                    deselectContentDescription = stringResource(R.string.cd_deselect_all),
                    animationLabel = "SelectAllDeselectAllMorph",
                    testTag = "batch_select_all_toggle_button",
                    onClick = onToggleSelectAll
                )

                // 2. Close (✕) — exits multi-select mode immediately
                IconButton(
                    onClick = onClearSelection,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("batch_clear_selection_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_clear_selection),
                        tint = TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Bottom Row: Play, Playlist, Favorite, Rename (enabled when 1 video selected), Vault, Delete
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            BatchActionButton(
                label = stringResource(R.string.action_play),
                icon = Icons.Default.PlayArrow,
                onClick = onPlaySelected,
                modifier = Modifier
                    .weight(1f)
                    .testTag("batch_play_button")
            )
            BatchActionButton(
                label = stringResource(R.string.batch_playlist),
                icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                onClick = onAddToPlaylist,
                modifier = Modifier
                    .weight(1f)
                    .testTag("batch_playlist_button")
            )
            BatchActionButton(
                label = stringResource(R.string.batch_fav),
                icon = if (allSelectedAreFavorites) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                tintColor = if (allSelectedAreFavorites) NocturneCoral else TextPrimary,
                onClick = onToggleFavoriteSelected,
                modifier = Modifier
                    .weight(1f)
                    .testTag("batch_favorite_button")
            )
            BatchActionButton(
                label = stringResource(R.string.action_rename),
                icon = Icons.Default.Edit,
                enabled = canRename,
                onClick = onRenameSelected,
                modifier = Modifier
                    .weight(1f)
                    .testTag("batch_rename_button")
            )
            BatchActionButton(
                label = stringResource(R.string.tab_vault),
                icon = Icons.Default.Lock,
                onClick = onMoveToVault,
                modifier = Modifier
                    .weight(1f)
                    .testTag("batch_vault_button")
            )
            BatchActionButton(
                label = stringResource(R.string.action_delete),
                icon = Icons.Default.DeleteOutline,
                tintColor = NocturneCoral,
                onClick = onDeleteSelected,
                modifier = Modifier
                    .weight(1f)
                    .testTag("batch_delete_button")
            )
        }
    }
}

@Composable
private fun FolderMultiSelectBatchActionBar(
    selectedCount: Int,
    allSelected: Boolean,
    allSelectedWatched: Boolean,
    allSelectedPinned: Boolean = false,
    accentColor: Color,
    onTogglePinSelected: () -> Unit = {},
    onPlaySelected: () -> Unit,
    onHideSelected: () -> Unit,
    onToggleWatchedSelected: () -> Unit,
    onInspectSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onClearSelection: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isM3E = onyxTheme.isMaterialExpressive
    val canInspect = selectedCount == 1

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isM3E) {
                    Modifier
                        .clip(RoundedCornerShape(28.dp))
                        .background(onyxTheme.m3SurfaceContainerHigh)
                } else {
                    Modifier.onyxGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        theme = onyxTheme,
                        useLiveBackdropBlur = true
                    )
                }
            )
            .padding(horizontal = if (isM3E) 12.dp else 10.dp, vertical = if (isM3E) 12.dp else 10.dp)
            .testTag("folder_multi_select_batch_bar")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isM3E) onyxTheme.m3PrimaryContainer else OnyxActivePill)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.selected_count_format, selectedCount),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = if (isM3E) onyxTheme.m3OnPrimaryContainer else TextPrimary,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SelectionPinActionPill(
                    allPinned = allSelectedPinned,
                    onClick = onTogglePinSelected,
                    testTag = "folder_batch_pin_button"
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(18.dp)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f))
                )
                OnyxSelectionSelectAllToggleButton(
                    allSelected = allSelected,
                    accentColor = accentColor,
                    selectContentDescription = stringResource(R.string.cd_select_all_folders),
                    deselectContentDescription = stringResource(R.string.cd_deselect_all_folders),
                    animationLabel = "FolderSelectAllMorph",
                    testTag = "folder_batch_select_all_button",
                    onClick = onToggleSelectAll
                )

                IconButton(
                    onClick = onClearSelection,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("folder_batch_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_clear_folder_selection),
                        tint = TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            BatchActionButton(
                label = stringResource(R.string.action_play),
                icon = Icons.Default.PlayArrow,
                onClick = onPlaySelected,
                modifier = Modifier
                    .weight(1f)
                    .testTag("folder_batch_play_button")
            )
            BatchActionButton(
                label = stringResource(R.string.action_hide),
                icon = Icons.Default.VisibilityOff,
                onClick = onHideSelected,
                modifier = Modifier
                    .weight(1f)
                    .testTag("folder_batch_hide_button")
            )
            BatchActionButton(
                label = stringResource(if (allSelectedWatched) R.string.batch_unwatch else R.string.batch_watched),
                icon = Icons.Default.DoneAll,
                onClick = onToggleWatchedSelected,
                modifier = Modifier
                    .weight(1f)
                    .testTag("folder_batch_watched_button")
            )
            BatchActionButton(
                label = stringResource(R.string.action_info),
                icon = Icons.Default.Info,
                enabled = canInspect,
                onClick = onInspectSelected,
                modifier = Modifier
                    .weight(1f)
                    .testTag("folder_batch_info_button")
            )
            BatchActionButton(
                label = stringResource(R.string.action_delete),
                icon = Icons.Default.DeleteOutline,
                tintColor = if (isM3E) MaterialTheme.colorScheme.onErrorContainer else NocturneCoral,
                containerColorOverride = if (isM3E) MaterialTheme.colorScheme.errorContainer else null,
                onClick = onDeleteSelected,
                modifier = Modifier
                    .weight(1f)
                    .testTag("folder_batch_delete_button")
            )
        }
    }
}

internal val OnyxPinTopIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "OnyxPinTop",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.9f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(6.5f, 4.5f)
            lineTo(17.5f, 4.5f)
            moveTo(7f, 13.5f)
            lineTo(12f, 8.5f)
            lineTo(17f, 13.5f)
            moveTo(12f, 8.5f)
            lineTo(12f, 19.5f)
        }
    }.build()
}

@Composable
internal fun OnyxSelectionSelectAllToggleButton(
    allSelected: Boolean,
    accentColor: Color,
    selectContentDescription: String,
    deselectContentDescription: String,
    animationLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val onSurface = MaterialTheme.colorScheme.onSurface
    val toggleBgColor by animateColorAsState(
        targetValue = if (allSelected) onSurface.copy(alpha = 0.10f) else Color.Transparent,
        animationSpec = tween(160),
        label = "${animationLabel}Bg"
    )
    val toggleBorderColor by animateColorAsState(
        targetValue = if (allSelected) onSurface.copy(alpha = 0.22f) else Color.Transparent,
        animationSpec = tween(160),
        label = "${animationLabel}Border"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, radius = 18.dp),
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(toggleBgColor)
                .border(1.dp, toggleBorderColor, CircleShape)
        ) {
            AnimatedContent(
                targetState = allSelected,
                transitionSpec = {
                    (fadeIn(tween(160)) + scaleIn(
                        initialScale = 0.8f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f)
                    )).togetherWith(
                        fadeOut(tween(160)) + scaleOut(
                            targetScale = 0.8f,
                            animationSpec = tween(160)
                        )
                    )
                },
                label = animationLabel
            ) { isAllSelected ->
                Icon(
                    imageVector = if (isAllSelected) {
                        Icons.Rounded.RemoveCircleOutline
                    } else {
                        Icons.Rounded.DoneAll
                    },
                    contentDescription = if (isAllSelected) {
                        deselectContentDescription
                    } else {
                        selectContentDescription
                    },
                    tint = if (isAllSelected) accentColor else TextPrimary,
                    modifier = Modifier.size(if (isAllSelected) 18.dp else 19.dp)
                )
            }
        }
    }
}

@Composable
private fun SelectionPinActionPill(
    allPinned: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val haptic = LocalHapticFeedback.current
    val onyxTheme = LocalOnyxThemeState.current
    val isM3E = onyxTheme.isMaterialExpressive
    val containerColor = when {
        isM3E && allPinned -> onyxTheme.m3Primary
        isM3E -> onyxTheme.m3SurfaceContainerHighest
        allPinned -> MaterialTheme.colorScheme.onSurface
        else -> OnyxActivePill
    }
    val contentColor = when {
        isM3E && allPinned -> onyxTheme.m3OnPrimary
        isM3E -> onyxTheme.m3OnSurface
        allPinned -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.onSurface
    }
    val label = stringResource(if (allPinned) R.string.action_unpin else R.string.action_pin)
    val pinCd = stringResource(if (allPinned) R.string.cd_unpin_selected else R.string.cd_pin_selected_to_top)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .heightIn(min = 30.dp)
            .clip(CircleShape)
            .background(containerColor)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .semantics {
                contentDescription = pinCd
            }
            .testTag(testTag)
    ) {
        Icon(
            imageVector = OnyxPinTopIcon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(15.dp)
        )
        OnyxAutoSizeText(
            text = label,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            maxFontSize = 11.sp,
            minFontSize = 8.5.sp,
            color = contentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun SelectionShareActionPill(
    onClick: () -> Unit,
    testTag: String
) {
    val haptic = LocalHapticFeedback.current
    val onyxTheme = LocalOnyxThemeState.current
    val isM3E = onyxTheme.isMaterialExpressive
    val contentColor = if (isM3E) onyxTheme.m3OnSurface else MaterialTheme.colorScheme.onSurface
    val shareCd = stringResource(R.string.cd_share_selected)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .heightIn(min = 30.dp)
            .clip(CircleShape)
            .background(if (isM3E) onyxTheme.m3SurfaceContainerHighest else OnyxActivePill)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 9.dp, vertical = 5.dp)
            .semantics {
                contentDescription = shareCd
            }
            .testTag(testTag)
    ) {
        Icon(
            imageVector = Icons.Default.Share,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(14.dp)
        )
        OnyxAutoSizeText(
            text = stringResource(R.string.action_share),
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            maxFontSize = 11.sp,
            minFontSize = 8.5.sp,
            color = contentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun SelectionWatchedActionPill(
    allWatched: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val haptic = LocalHapticFeedback.current
    val onyxTheme = LocalOnyxThemeState.current
    val isM3E = onyxTheme.isMaterialExpressive
    val contentColor = if (allWatched) {
        if (isM3E) onyxTheme.m3Primary else onyxTheme.accentColor
    } else {
        if (isM3E) onyxTheme.m3OnSurface else MaterialTheme.colorScheme.onSurface
    }
    val label = stringResource(if (allWatched) R.string.batch_unwatch else R.string.batch_watched)
    val watchedCd = stringResource(if (allWatched) R.string.cd_mark_selected_unwatched else R.string.cd_mark_selected_watched)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .heightIn(min = 30.dp)
            .clip(CircleShape)
            .background(if (isM3E) onyxTheme.m3SurfaceContainerHighest else OnyxActivePill)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .semantics {
                contentDescription = watchedCd
            }
            .testTag(testTag)
    ) {
        Icon(
            imageVector = if (allWatched) Icons.Rounded.DoneAll else Icons.Rounded.Check,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(14.dp)
        )
        OnyxAutoSizeText(
            text = label,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            maxFontSize = 11.sp,
            minFontSize = 8.5.sp,
            color = contentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

internal fun resolveThumbnailDisplayProgress(video: VideoItem): Float = when {
    video.watchStatus == WatchStatus.WATCHED -> 1f
    video.watchStatus == WatchStatus.IN_PROGRESS && video.progressFraction > 0.01f ->
        video.progressFraction.coerceIn(0.08f, 0.99f)
    else -> 0f
}

internal fun resolveThumbnailProgressFillColor(baseAccent: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(baseAccent.toArgb(), hsv)
    hsv[1] = if (hsv[1] > 0.08f) maxOf(hsv[1], 0.72f) else hsv[1]
    hsv[2] = maxOf(hsv[2], 0.90f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

@Composable
internal fun BoxScope.OnyxThumbnailProgressBar(video: VideoItem) {
    val displayProgress = resolveThumbnailDisplayProgress(video)
    if (displayProgress <= 0f) return
    val onyxTheme = LocalOnyxThemeState.current
    val isM3E = onyxTheme.isMaterialExpressive
    val rawAccent = if (isM3E) onyxTheme.m3Primary else onyxTheme.accentColor
    val fillColor = resolveThumbnailProgressFillColor(rawAccent)
    val fillShape = if (displayProgress < 0.99f) {
        RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp)
    } else {
        androidx.compose.ui.graphics.RectangleShape
    }
    Box(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .height(4.dp)
            .background(Color.Black.copy(alpha = 0.72f))
            .testTag("video_thumbnail_progress_bar")
    ) {
        if (displayProgress < 1f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.38f))
            )
        }
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(displayProgress)
                .clip(fillShape)
                .background(fillColor)
        )
    }
}

@Composable
private fun BatchActionButton(
    label: String,
    icon: ImageVector,
    enabled: Boolean = true,
    tintColor: Color = TextPrimary,
    containerColorOverride: Color? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isM3E = onyxTheme.isMaterialExpressive
    val contentColor = if (enabled) tintColor else TextMuted.copy(alpha = 0.45f)
    val bgColor = when {
        containerColorOverride != null && enabled -> containerColorOverride
        isM3E && enabled -> onyxTheme.m3SurfaceContainerHighest
        isM3E -> onyxTheme.m3SurfaceContainer
        enabled -> OnyxActivePill
        else -> onyxTheme.glassElevatedColor
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(if (isM3E) 18.dp else 12.dp))
            .background(bgColor)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = if (isM3E) 8.dp else 7.dp, horizontal = 2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        OnyxAutoSizeText(
            text = label,
            maxFontSize = 10.sp,
            minFontSize = 8.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun OnyxGlassToastHost(
    toastMessageFlow: StateFlow<String?>,
    modifier: Modifier = Modifier
) {
    val onyxTheme = LocalOnyxThemeState.current
    val toastMessage by toastMessageFlow.collectAsState()
    AnimatedVisibility(
        visible = toastMessage != null,
        enter = fadeIn() + slideInVertically { if (onyxTheme.isAureoleTheme) it / 2 else -it / 2 },
        exit = fadeOut(),
        modifier = modifier
    ) {
        if (onyxTheme.isAureoleTheme) {
            AureoleParchmentToast(
                message = toastMessage ?: "",
                isLight = onyxTheme.isLightTheme
            )
        } else {
            Box(
                modifier = Modifier
                    .onyxGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        theme = onyxTheme,
                        useLiveBackdropBlur = false
                    )
                    .padding(horizontal = 20.dp, vertical = 11.dp)
            ) {
                Text(
                    text = toastMessage ?: "",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = TextPrimary
                )
            }
        }
    }
}

private val OnyxListBadgeShape4Dp = RoundedCornerShape(4.dp)
private val OnyxListBadgeShape5Dp = RoundedCornerShape(5.dp)
private val OnyxListBadgeShape6Dp = RoundedCornerShape(6.dp)

@Composable
fun VideoAsyncThumbnail(
    video: VideoItem,
    modifier: Modifier = Modifier,
    targetWidthPx: Int = OnyxThumbnailLoader.DEFAULT_WIDTH_PX,
    targetHeightPx: Int = OnyxThumbnailLoader.DEFAULT_HEIGHT_PX,
    isVault: Boolean = false,
    animateFadeIn: Boolean = true,
    onBitmapReady: ((ImageBitmap) -> Unit)? = null
) {
    val context = LocalContext.current
    val isVaultItem = isVault || OnyxThumbnailLoader.isVaultVideo(video)
    val thumbKey = remember(
        video.uriString,
        video.path,
        video.sizeBytes,
        video.dateModifiedSec,
        targetWidthPx,
        targetHeightPx
    ) {
        OnyxThumbnailLoader.thumbKeyFor(video, targetWidthPx, targetHeightPx)
    }
    var thumb by remember(thumbKey, isVaultItem) {
        mutableStateOf<ImageBitmap?>(OnyxThumbnailLoader.getFromRamCache(thumbKey, isVaultItem))
    }
    val startedCold = remember(thumbKey, isVaultItem) { thumb == null }

    if (thumb == null) {
        LaunchedEffect(thumbKey, isVaultItem) {
            val loaded = OnyxThumbnailLoader.loadThumbnail(
                context = context,
                video = video,
                widthPx = targetWidthPx,
                heightPx = targetHeightPx,
                isVault = isVaultItem
            )
            if (loaded != null) {
                thumb = loaded
                onBitmapReady?.invoke(loaded)
            }
        }
    }

    val currentBmp = thumb
    if (currentBmp != null && (!startedCold || !animateFadeIn)) {
        // Fast-path RAM cache hit (or fade-free mode): zero theme reads, zero animation, single GPU textured quad.
        Image(
            bitmap = currentBmp,
            contentDescription = video.title,
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.Medium,
            modifier = modifier
        )
    } else if (!animateFadeIn) {
        val placeholderSurface = LocalOnyxThemeState.current.glassElevatedColor
        Box(modifier = modifier.background(placeholderSurface))
    } else {
        val onyxTheme = LocalOnyxThemeState.current
        val fadeAlpha by animateFloatAsState(
            targetValue = if (currentBmp != null) 1f else 0f,
            animationSpec = tween(durationMillis = 90),
            label = "onyx_thumb_fade"
        )
        val placeholderSurface = onyxTheme.glassElevatedColor
        val placeholderIconTint = onyxTheme.secondaryTextColor.copy(alpha = 0.45f)
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
        ) {
            if (fadeAlpha < 0.99f) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(placeholderSurface)
                ) {
                    if (currentBmp == null) {
                        Icon(
                            imageVector = Icons.Default.Movie,
                            contentDescription = null,
                            tint = placeholderIconTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            if (currentBmp != null) {
                Image(
                    bitmap = currentBmp,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Medium,
                    alpha = fadeAlpha,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OnyxFolderOptionsBottomSheet(
    folder: VideoFolder,
    allVideosWatched: Boolean,
    isPinned: Boolean = false,
    onTogglePinFolder: () -> Unit = {},
    onPlayFolder: () -> Unit,
    onHideFolder: () -> Unit,
    onToggleMarkAllWatched: () -> Unit,
    onFolderInfo: () -> Unit,
    onDeleteFolder: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isDismissing by remember { mutableStateOf(false) }
    val countLabel = pluralStringResource(R.plurals.video_count, folder.videoCount, folder.videoCount)

    val dismissSmoothly: ((() -> Unit)?) -> Unit = { afterDismiss ->
        if (!isDismissing) {
            isDismissing = true
            coroutineScope.launch {
                sheetState.hide()
            }.invokeOnCompletion {
                if (!sheetState.isVisible) {
                    onDismiss()
                    afterDismiss?.invoke()
                } else {
                    isDismissing = false
                }
            }
        }
    }

    val isM3E = onyxTheme.isMaterialExpressive
    ModalBottomSheet(
        onDismissRequest = {
            if (!isDismissing) {
                isDismissing = true
                onDismiss()
            }
        },
        sheetState = sheetState,
        containerColor = if (isM3E) onyxTheme.m3SurfaceContainerHigh else onyxTheme.modalSurfaceColor,
        contentColor = if (isM3E) onyxTheme.m3OnSurface else TextPrimary,
        scrimColor = Color(0xAA000000),
        shape = RoundedCornerShape(topStart = if (isM3E) 28.dp else 26.dp, topEnd = if (isM3E) 28.dp else 26.dp),
        dragHandle = if (isM3E) {
            {
                Box(
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 10.dp)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(onyxTheme.m3OnSurfaceVariant.copy(alpha = 0.38f))
                )
            }
        } else {
            { androidx.compose.material3.BottomSheetDefaults.DragHandle() }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("folder_options_bottom_sheet")
        ) {
            // Sheet Header: Folder icon + Name + Video count & size
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(if (isM3E) 14.dp else 12.dp))
                        .background(if (isM3E) onyxTheme.m3PrimaryContainer else onyxTheme.glassElevatedColor)
                        .then(
                            if (isM3E) {
                                Modifier
                            } else {
                                Modifier.border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, RoundedCornerShape(12.dp))
                            }
                        )
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        tint = if (isM3E) onyxTheme.m3OnPrimaryContainer else onyxTheme.accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folder.name,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = if (isM3E) onyxTheme.m3OnSurface else TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (folder.formattedTotalSize.isNotBlank()) "$countLabel • ${folder.formattedTotalSize}" else countLabel,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        color = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!isM3E) {
                HorizontalDivider(color = OnyxHairlineDivider, thickness = 0.7.dp)
            }
            Spacer(modifier = Modifier.height(if (isM3E) 4.dp else 8.dp))

            val sheetRowGap = if (isM3E) 3.dp else 0.dp
            Column(verticalArrangement = Arrangement.spacedBy(sheetRowGap)) {
                FolderOptionSheetRow(
                    icon = Icons.Default.PlayArrow,
                    title = stringResource(R.string.folder_action_play_title),
                    subtitle = stringResource(R.string.folder_action_play_subtitle),
                    iconTint = if (isM3E) onyxTheme.m3Primary else onyxTheme.accentColor,
                    segment = LibraryListSegment.FIRST,
                    testTag = "folder_action_play",
                    onClick = { dismissSmoothly(onPlayFolder) }
                )
                FolderOptionSheetRow(
                    icon = OnyxPinTopIcon,
                    title = stringResource(if (isPinned) R.string.folder_action_unpin_title else R.string.folder_action_pin_title),
                    subtitle = stringResource(if (isPinned) R.string.folder_action_unpin_subtitle else R.string.folder_action_pin_subtitle),
                    iconTint = if (isM3E) onyxTheme.m3OnSurface else TextPrimary,
                    segment = LibraryListSegment.MIDDLE,
                    testTag = "folder_action_pin",
                    onClick = { dismissSmoothly(onTogglePinFolder) }
                )
                FolderOptionSheetRow(
                    icon = Icons.Default.VisibilityOff,
                    title = stringResource(R.string.folder_action_hide_title),
                    subtitle = stringResource(R.string.folder_action_hide_subtitle),
                    iconTint = if (isM3E) onyxTheme.m3OnSurface else TextPrimary,
                    segment = LibraryListSegment.MIDDLE,
                    testTag = "folder_action_hide",
                    onClick = { dismissSmoothly(onHideFolder) }
                )
                FolderOptionSheetRow(
                    icon = Icons.Default.DoneAll,
                    title = stringResource(if (allVideosWatched) R.string.folder_action_unwatch_all_title else R.string.folder_action_watch_all_title),
                    subtitle = stringResource(if (allVideosWatched) R.string.folder_action_unwatch_all_subtitle else R.string.folder_action_watch_all_subtitle),
                    iconTint = if (isM3E) onyxTheme.m3OnSurface else TextPrimary,
                    segment = LibraryListSegment.MIDDLE,
                    testTag = "folder_action_toggle_watched",
                    onClick = { dismissSmoothly(onToggleMarkAllWatched) }
                )
                FolderOptionSheetRow(
                    icon = Icons.Default.Info,
                    title = stringResource(R.string.folder_action_properties_title),
                    subtitle = stringResource(R.string.folder_action_properties_subtitle),
                    iconTint = if (isM3E) onyxTheme.m3OnSurface else TextPrimary,
                    segment = LibraryListSegment.MIDDLE,
                    testTag = "folder_action_info",
                    onClick = { dismissSmoothly(onFolderInfo) }
                )
                FolderOptionSheetRow(
                    icon = Icons.Default.DeleteOutline,
                    title = stringResource(R.string.folder_action_delete_title),
                    subtitle = stringResource(R.string.folder_action_delete_subtitle, countLabel),
                    iconTint = if (isM3E) MaterialTheme.colorScheme.onErrorContainer else NocturneCoral,
                    titleColor = if (isM3E) MaterialTheme.colorScheme.onErrorContainer else NocturneCoral,
                    containerColorOverride = if (isM3E) MaterialTheme.colorScheme.errorContainer else null,
                    segment = LibraryListSegment.LAST,
                    testTag = "folder_action_delete",
                    onClick = { dismissSmoothly(onDeleteFolder) }
                )
            }
        }
    }
}

@Composable
private fun FolderOptionSheetRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconTint: Color,
    titleColor: Color = TextPrimary,
    containerColorOverride: Color? = null,
    segment: LibraryListSegment? = null,
    testTag: String,
    onClick: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isM3E = onyxTheme.isMaterialExpressive
    val rowShape = if (isM3E) m3eSegmentedListShape(segment) else RoundedCornerShape(14.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(rowShape)
            .then(
                if (isM3E) {
                    Modifier.background(containerColorOverride ?: onyxTheme.m3SurfaceContainer)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = if (isM3E) 14.dp else 10.dp, vertical = 10.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = iconTint,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 11.5.sp,
                color = if (isM3E && containerColorOverride != null) titleColor.copy(alpha = 0.78f) else if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun OnyxFolderPropertiesDialog(
    folder: VideoFolder,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isM3E = onyxTheme.isMaterialExpressive
    val totalDurationMs = remember(folder.videos) {
        folder.videos.sumOf { it.durationMs.coerceAtLeast(0L) }
    }
    val countLabel = pluralStringResource(R.plurals.video_count, folder.videoCount, folder.videoCount)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .then(
                    if (isM3E) {
                        Modifier
                            .clip(RoundedCornerShape(28.dp))
                            .background(onyxTheme.m3SurfaceContainerHigh)
                    } else {
                        Modifier.onyxGlassSurface(
                            shape = RoundedCornerShape(24.dp),
                            theme = onyxTheme,
                            useLiveBackdropBlur = false,
                            isModal = true
                        )
                    }
                )
                .padding(22.dp)
                .testTag("folder_properties_dialog")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = onyxTheme.accentColor
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.folder_action_properties_title),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TextPrimary
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            FolderDetailLine(stringResource(R.string.detail_label_folder), folder.name)
            FolderDetailLine(stringResource(R.string.detail_label_videos), countLabel)
            FolderDetailLine(stringResource(R.string.detail_label_total_size), folder.formattedTotalSize)
            FolderDetailLine(stringResource(R.string.detail_label_duration), folder.formattedTotalDuration)
            FolderDetailLine(stringResource(R.string.detail_label_location), folder.path)
        }
    }
}

@Composable
private fun FolderDetailLine(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = TextSecondary,
            modifier = Modifier.width(96.dp)
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}

