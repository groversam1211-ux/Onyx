package com.example.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.example.R
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.roundToInt
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.example.ui.components.rememberOnyxReducedMotion
import androidx.compose.ui.window.Dialog
import com.example.model.AccentThemeOption
import com.example.model.AppBaseThemeMode
import com.example.model.CleanListFolderStyle
import com.example.model.CompactListFolderStyle
import com.example.model.FolioFolderStyle
import com.example.model.FolderLayoutStyles
import com.example.model.FolderViewMode
import com.example.model.GlassPocketsFolderStyle
import com.example.model.HudGlassStyle
import com.example.model.LayoutMode
import com.example.model.NocturneGlobalSettings
import com.example.model.ResolvedStreamMetadata
import com.example.model.SortField
import com.example.model.SortOrder
import com.example.model.StreamQualityOption
import com.example.model.VideoFolder
import com.example.model.VideoItem
import com.example.model.ViewMode
import com.example.model.formatDuration
import com.example.model.formatFileSize
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OnyxActivePill
import com.example.ui.theme.OnyxBorder
import com.example.ui.theme.OnyxCapsuleSurface
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.contrastContentColor
import com.example.ui.theme.onyxGlassSurface
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Tracks whether the current drag gesture started while the inner Sort & View body was scrolled
 * down so:
 * - Downward drag/fling starting at the top (`scrollState.value == 0`) passes straight through to
 *   ModalBottomSheet for smooth swipe-to-dismiss anywhere on the sheet body (including short sheets).
 * - Fast scroll-back flings starting scrolled down stop cleanly at the top instead of accidentally
 *   dismissing the sheet, then reset on gesture end so the next downward swipe dismisses immediately.
 * - Upward overscroll at the bottom edge (`available.y < 0`) is always absorbed for zero bounce.
 */
internal class SortSheetScrollGuard(
    private val isScrolledFromTop: () -> Boolean = { false },
    private val isSheetDraggedDown: () -> Boolean = { false },
    private val onSheetPreDrag: ((deltaY: Float) -> Float)? = null,
    private val onSheetDragDelta: ((deltaY: Float) -> Unit)? = null,
    private val onSheetDragRelease: ((velocityY: Float) -> Unit)? = null
) : NestedScrollConnection {
    private var pointerDownSnapshotted = false
    private var startedScrolledDown = false
    private var draggedSheetThisGesture = false

    fun onPointerDown() {
        startedScrolledDown = isScrolledFromTop()
        pointerDownSnapshotted = true
        draggedSheetThisGesture = false
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (!pointerDownSnapshotted && source == NestedScrollSource.UserInput && available.y != 0f) {
            startedScrolledDown = isScrolledFromTop()
            pointerDownSnapshotted = true
            draggedSheetThisGesture = false
        }
        val preDrag = onSheetPreDrag
        if (source == NestedScrollSource.UserInput && preDrag != null && isSheetDraggedDown() && available.y != 0f) {
            val consumedY = preDrag(available.y)
            if (consumedY != 0f) {
                draggedSheetThisGesture = true
                return Offset(0f, consumedY)
            }
        }
        return Offset.Zero
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource
    ): Offset {
        if (available.y == 0f) return Offset.Zero
        if (available.y < 0f) {
            // Always absorb unconsumed upward overscroll at the bottom edge.
            return available.copy(x = 0f)
        }
        // available.y > 0f: pass straight through (or drive live sheet drag) when drag started at top;
        // absorb leftover overscroll/fling when returning from a scrolled-down position.
        return if (!startedScrolledDown && !isScrolledFromTop()) {
            val dragCb = onSheetDragDelta
            if (source == NestedScrollSource.UserInput && dragCb != null) {
                draggedSheetThisGesture = true
                dragCb(available.y)
                available.copy(x = 0f)
            } else {
                Offset.Zero
            }
        } else {
            available.copy(x = 0f)
        }
    }

    override suspend fun onPreFling(available: Velocity): Velocity = Velocity.Zero

    override suspend fun onPostFling(
        consumed: Velocity,
        available: Velocity
    ): Velocity {
        val wasScrolledDown = startedScrolledDown || isScrolledFromTop()
        val hadSheetDrag = draggedSheetThisGesture || isSheetDraggedDown()
        pointerDownSnapshotted = false
        startedScrolledDown = false
        draggedSheetThisGesture = false
        val releaseCb = onSheetDragRelease
        if (hadSheetDrag && releaseCb != null && !wasScrolledDown) {
            releaseCb(available.y)
            return available.copy(x = 0f)
        }
        if (available.y == 0f) return Velocity.Zero
        if (available.y < 0f) {
            return Velocity(0f, available.y)
        }
        return if (wasScrolledDown) {
            Velocity(0f, available.y)
        } else if (releaseCb != null && available.y > 0f) {
            releaseCb(available.y)
            Velocity(0f, available.y)
        } else {
            Velocity.Zero
        }
    }
}

internal fun createSortSheetScrollGuard(
    isScrolledFromTop: () -> Boolean = { false }
): SortSheetScrollGuard = SortSheetScrollGuard(isScrolledFromTop)

/**
 * Connects [OnyxSortAndViewBottomSheet]'s live `Animatable` open/drag progress directly to
 * the underlying screen's `graphicsLayer` and `drawWithCache` blocks with zero `snapshotFlow`
 * frame mirroring and zero root-screen recomposition.
 */
@Stable
class OnyxSortSheetProgressController {
    private var providerState by mutableStateOf<(() -> Float)?>(null)
    var isOpen by mutableStateOf(false)
        private set

    fun open() {
        isOpen = true
    }

    fun close() {
        isOpen = false
    }

    fun attach(provider: () -> Float) {
        providerState = provider
    }

    fun detach(provider: () -> Float) {
        if (providerState === provider) {
            providerState = null
        }
    }

    fun readProgress(): Float = providerState?.invoke()?.coerceIn(0f, 1f) ?: 0f
}

private class SortSheetHeightHolder(var value: Float = 0f)

private val SortSheetShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
private val M3eSortSheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
private val M3eDialogShape = RoundedCornerShape(28.dp)
private val M3eSegmentedTrackOuterShape = RoundedCornerShape(20.dp)
private val M3eTextFieldShape = RoundedCornerShape(16.dp)
private val M3eChipCornerSpring = spring<Dp>(
    dampingRatio = 0.68f,
    stiffness = 480f
)
private val SegmentedTrackOuterShape = RoundedCornerShape(14.dp)
private val SortHandleShape = RoundedCornerShape(2.dp)
private val SortSegmentShape = RoundedCornerShape(10.dp)
private val SortChipShape = RoundedCornerShape(12.dp)
private val SortVisibilityCardShape = RoundedCornerShape(14.dp)

private val SortSheetOpenSpring = spring<Float>(
    dampingRatio = 0.86f,
    stiffness = 460f,
    visibilityThreshold = 0.002f
)
private val SortSheetCloseSpring = spring<Float>(
    dampingRatio = 0.96f,
    stiffness = 560f,
    visibilityThreshold = 0.002f
)

private val SortViewOptions = listOf(
    ViewMode.ALL_FOLDERS to R.string.view_mode_folders,
    ViewMode.FILES to R.string.tab_all_videos
)
private val FolderLayoutRows = listOf(
    listOf(
        FolderViewMode.CLEAN_LIST to Icons.AutoMirrored.Filled.FormatListBulleted,
        FolderViewMode.COMPACT_LIST to Icons.Default.ViewHeadline
    ),
    listOf(
        FolderViewMode.GLASS_POCKETS to Icons.Default.Layers,
        FolderViewMode.FOLIO to Icons.Default.FolderCopy
    )
)
private val FolderSortFields = listOf(
    SortField.TITLE to R.string.sort_field_name,
    SortField.DATE to R.string.sort_field_date_modified,
    SortField.SIZE to R.string.sort_field_total_size,
    SortField.VIDEO_COUNT to R.string.sort_field_video_count
)
private val VideoSortFields = listOf(
    SortField.TITLE to R.string.sort_field_name,
    SortField.DATE to R.string.sort_field_date_added,
    SortField.SIZE to R.string.sort_field_file_size,
    SortField.LENGTH to R.string.sort_field_duration,
    SortField.PLAYED_TIME to R.string.sort_field_last_played
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnyxSortAndViewBottomSheet(
    currentViewMode: ViewMode,
    currentLayoutMode: LayoutMode,
    currentFolderViewMode: FolderViewMode = FolderViewMode.CLEAN_LIST,
    currentFolderLayoutStyles: FolderLayoutStyles = FolderLayoutStyles(),
    currentSortField: SortField,
    currentSortOrder: SortOrder,
    currentFolderSortField: SortField = currentSortField,
    currentFolderSortOrder: SortOrder = currentSortOrder,
    currentVideoSortField: SortField = currentSortField,
    currentVideoSortOrder: SortOrder = currentSortOrder,
    globalSettings: NocturneGlobalSettings,
    showHiddenFolders: Boolean = globalSettings.showHiddenFolders,
    isInsideFolder: Boolean = false,
    onApplyViewSort: (ViewMode, LayoutMode, SortField, SortOrder) -> Unit,
    onSelectFolderViewMode: (FolderViewMode) -> Unit = {},
    onUpdateFolderLayoutStyles: ((FolderLayoutStyles) -> FolderLayoutStyles) -> Unit = {},
    onUpdateMetadataSettings: ((NocturneGlobalSettings) -> NocturneGlobalSettings) -> Unit,
    onToggleShowHiddenFolders: (Boolean) -> Unit = {},
    progressController: OnyxSortSheetProgressController? = null,
    externalScrim: Boolean = false,
    isOpen: Boolean = true,
    onExitComplete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isM3E = onyxTheme.isMaterialExpressive
    val reducedMotion = rememberOnyxReducedMotion()
    val coroutineScope = rememberCoroutineScope()
    val contentScrollState = rememberScrollState()
    val openProgress = remember { Animatable(if (reducedMotion && isOpen) 1f else 0f) }
    val dragOffsetPx = remember { Animatable(0f) }
    val liveDragOffsetPx = remember { mutableFloatStateOf(0f) }
    val isUserDragging = remember { mutableStateOf(false) }
    val settleJobHolder = remember { object { var job: Job? = null } }
    val readDragOffsetPx: () -> Float = remember {
        { if (isUserDragging.value) liveDragOffsetPx.floatValue else dragOffsetPx.value }
    }
    val sheetHeightHolder = remember { SortSheetHeightHolder() }
    var isDismissing by remember { mutableStateOf(false) }
    val isHostManaged = onExitComplete != null
    val isInteractive = if (isHostManaged) isOpen && !isDismissing else !isDismissing
    val isInteractiveState = rememberUpdatedState(isInteractive)

    val computeLiveProgress: () -> Float = remember {
        {
            val open = openProgress.value.coerceIn(0f, 1.04f)
            val h = sheetHeightHolder.value.coerceAtLeast(1f)
            val dragFrac = (readDragOffsetPx() / h).coerceIn(0f, 1f)
            (open * (1f - dragFrac)).coerceIn(0f, 1f)
        }
    }

    LaunchedEffect(isOpen, reducedMotion) {
        if (isHostManaged) {
            settleJobHolder.job?.cancel()
            settleJobHolder.job = null
            if (isOpen) {
                isDismissing = false
                isUserDragging.value = false
                liveDragOffsetPx.floatValue = 0f
                dragOffsetPx.snapTo(0f)
                if (reducedMotion) {
                    openProgress.snapTo(1f)
                } else {
                    openProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = SortSheetOpenSpring
                    )
                }
            } else {
                val current = computeLiveProgress()
                isUserDragging.value = false
                liveDragOffsetPx.floatValue = 0f
                dragOffsetPx.snapTo(0f)
                openProgress.snapTo(current)
                if (reducedMotion) {
                    openProgress.snapTo(0f)
                } else {
                    openProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = SortSheetCloseSpring
                    )
                }
                progressController?.detach(computeLiveProgress)
                onExitComplete?.invoke()
            }
        } else if (!isDismissing) {
            if (reducedMotion) {
                openProgress.snapTo(1f)
            } else {
                openProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = SortSheetOpenSpring
                )
            }
        }
    }

    if (progressController != null) {
        DisposableEffect(progressController, computeLiveProgress) {
            progressController.attach(computeLiveProgress)
            onDispose { progressController.detach(computeLiveProgress) }
        }
    }

    val dismissSmoothly: () -> Unit = {
        if (isInteractiveState.value) {
            isDismissing = true
            settleJobHolder.job?.cancel()
            settleJobHolder.job = null
            if (isHostManaged) {
                // Immediately flip controller.isOpen = false so all pointer interception detaches
                // on this exact frame while LaunchedEffect(isOpen) finishes the closing glide.
                onDismiss()
            } else {
                val current = computeLiveProgress()
                settleJobHolder.job = coroutineScope.launch {
                    isUserDragging.value = false
                    liveDragOffsetPx.floatValue = 0f
                    if (reducedMotion) {
                        dragOffsetPx.snapTo(0f)
                        openProgress.snapTo(0f)
                    } else {
                        dragOffsetPx.snapTo(0f)
                        openProgress.snapTo(current)
                        openProgress.animateTo(
                            targetValue = 0f,
                            animationSpec = SortSheetCloseSpring
                        )
                    }
                    progressController?.detach(computeLiveProgress)
                    onDismiss()
                }
            }
        }
    }

    val snapBackOpen: () -> Unit = {
        if (isInteractiveState.value) {
            val startDrag = readDragOffsetPx()
            settleJobHolder.job?.cancel()
            settleJobHolder.job = coroutineScope.launch {
                if (reducedMotion) {
                    isUserDragging.value = false
                    liveDragOffsetPx.floatValue = 0f
                    dragOffsetPx.snapTo(0f)
                } else {
                    dragOffsetPx.snapTo(startDrag)
                    isUserDragging.value = false
                    liveDragOffsetPx.floatValue = 0f
                    dragOffsetPx.animateTo(
                        targetValue = 0f,
                        animationSpec = SortSheetOpenSpring
                    )
                }
            }
        }
    }

    val handleSheetRelease: (Float) -> Unit = { velocityY ->
        if (isInteractiveState.value) {
            val h = sheetHeightHolder.value.coerceAtLeast(1f)
            if (velocityY > 900f || readDragOffsetPx() > h * 0.28f) {
                dismissSmoothly()
            } else {
                snapBackOpen()
            }
        }
    }

    val beginOrContinueManualDrag: () -> Unit = remember {
        {
            if (settleJobHolder.job != null) {
                settleJobHolder.job?.cancel()
                settleJobHolder.job = null
            }
            if (!isUserDragging.value) {
                liveDragOffsetPx.floatValue = dragOffsetPx.value
                isUserDragging.value = true
            }
        }
    }

    val contentScrollGuard = remember(contentScrollState) {
        SortSheetScrollGuard(
            isScrolledFromTop = { contentScrollState.value > 0 },
            isSheetDraggedDown = { readDragOffsetPx() > 0f },
            onSheetPreDrag = { deltaY ->
                val cur = readDragOffsetPx()
                if (cur > 0f && isInteractiveState.value) {
                    beginOrContinueManualDrag()
                    val next = (cur + deltaY).coerceAtLeast(0f)
                    val consumed = next - cur
                    liveDragOffsetPx.floatValue = next
                    consumed
                } else {
                    0f
                }
            },
            onSheetDragDelta = { deltaY ->
                if (isInteractiveState.value) {
                    beginOrContinueManualDrag()
                    liveDragOffsetPx.floatValue = (liveDragOffsetPx.floatValue + deltaY).coerceAtLeast(0f)
                }
            },
            onSheetDragRelease = handleSheetRelease
        )
    }

    val headerDragState = rememberDraggableState { delta ->
        if (isInteractiveState.value && (delta > 0f || readDragOffsetPx() > 0f)) {
            beginOrContinueManualDrag()
            liveDragOffsetPx.floatValue = (liveDragOffsetPx.floatValue + delta).coerceAtLeast(0f)
        }
    }

    BackHandler(enabled = isInteractive) {
        dismissSmoothly()
    }

    var selectedViewMode by remember(currentViewMode) {
        mutableStateOf(if (currentViewMode == ViewMode.FILES) ViewMode.FILES else ViewMode.ALL_FOLDERS)
    }
    var selectedLayoutMode by remember(currentLayoutMode) { mutableStateOf(currentLayoutMode) }
    var selectedFolderViewMode by remember(currentFolderViewMode) { mutableStateOf(currentFolderViewMode) }
    var selectedFolderLayoutStyles by remember(currentFolderLayoutStyles) { mutableStateOf(currentFolderLayoutStyles) }
    val isFoldersContext = !isInsideFolder && selectedViewMode != ViewMode.FILES
    val activeContextSortField = if (isFoldersContext) currentFolderSortField else currentVideoSortField
    val activeContextSortOrder = if (isFoldersContext) currentFolderSortOrder else currentVideoSortOrder
    var selectedSortField by remember(isFoldersContext, activeContextSortField) {
        mutableStateOf(activeContextSortField)
    }
    var selectedSortOrder by remember(isFoldersContext, activeContextSortOrder) {
        mutableStateOf(activeContextSortOrder)
    }

    LaunchedEffect(isFoldersContext) {
        if (contentScrollState.value > 0) {
            contentScrollState.scrollTo(0)
        }
    }

    val chipColorSpec = remember(reducedMotion) {
        if (reducedMotion) snap<Color>() else tween<Color>(durationMillis = 180, easing = FastOutSlowInEasing)
    }
    val segmentColorSpec = remember(reducedMotion) {
        if (reducedMotion) snap<Color>() else tween<Color>(durationMillis = 160, easing = FastOutSlowInEasing)
    }
    val maxScrimAlpha = if (onyxTheme.isLightTheme) 0.24f else 0.48f
    val scrimInteraction = remember { MutableInteractionSource() }
    val sheetTapBlocker = remember { MutableInteractionSource() }
    val density = LocalDensity.current
    val minSheetHeightPx = remember(density) { with(density) { 320.dp.roundToPx() } }
    val fallbackSheetHeightPx = remember(density) { with(density) { 560.dp.roundToPx() } }

    Box(modifier = Modifier.fillMaxSize()) {
        // When externalScrim is true, the pushed-back screen draws its own rounded scrim
        // so the theme-matched backdrop and status bar icons stay clean and unmuddied.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (externalScrim) {
                        Modifier
                    } else {
                        Modifier
                            .graphicsLayer {
                                alpha = maxScrimAlpha * computeLiveProgress()
                            }
                            .background(Color.Black)
                    }
                )
                .then(
                    if (isInteractive) {
                        Modifier.clickable(
                            interactionSource = scrimInteraction,
                            indication = null,
                            onClick = dismissSmoothly
                        )
                    } else {
                        Modifier
                    }
                )
        )

        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .layout { measurable, constraints ->
                        val maxAllowed = if (constraints.hasBoundedHeight) {
                            (constraints.maxHeight * 0.78f)
                                .roundToInt()
                                .coerceAtLeast(minSheetHeightPx.coerceAtMost(constraints.maxHeight))
                                .coerceAtLeast(constraints.minHeight)
                        } else {
                            fallbackSheetHeightPx.coerceAtLeast(constraints.minHeight)
                        }
                        val placeable = measurable.measure(constraints.copy(maxHeight = maxAllowed))
                        layout(placeable.width, placeable.height) {
                            placeable.placeRelative(0, 0)
                        }
                    }
                    .onSizeChanged { if (it.height > 0) sheetHeightHolder.value = it.height.toFloat() }
                    .graphicsLayer {
                        val open = openProgress.value.coerceIn(0f, 1.04f)
                        val h = size.height.coerceAtLeast(1f)
                        val closedOffset = (1f - open) * h
                        translationY = (closedOffset + readDragOffsetPx()).coerceAtLeast(-24f)
                    }
                    .then(
                        if (isM3E) {
                            Modifier
                                .clip(M3eSortSheetShape)
                                .background(onyxTheme.m3SurfaceContainerHigh)
                        } else if (onyxTheme.isPureGlassActive) {
                            Modifier
                                .clip(SortSheetShape)
                                .background(onyxTheme.modalSurfaceColor)
                                .border(
                                    width = 0.75.dp,
                                    color = if (onyxTheme.isLightTheme) {
                                        Color.Black.copy(alpha = 0.10f)
                                    } else {
                                        Color.White.copy(alpha = 0.22f)
                                    },
                                    shape = SortSheetShape
                                )
                                .drawWithCache {
                                    // Crisp uniform top-edge crystal gloss & specular bevel (zero left-side seam)
                                    val sheen = if (onyxTheme.isLightTheme) {
                                        Brush.verticalGradient(
                                            0.00f to Color.White.copy(alpha = 0.42f),
                                            0.18f to Color.White.copy(alpha = 0.08f),
                                            0.45f to Color.Transparent
                                        )
                                    } else {
                                        Brush.verticalGradient(
                                            0.00f to Color.White.copy(alpha = 0.13f),
                                            0.16f to Color.White.copy(alpha = 0.03f),
                                            0.42f to Color.Transparent
                                        )
                                    }
                                    val lipAlpha = if (onyxTheme.isLightTheme) 0.92f else 0.56f
                                    val insetPx = 24.dp.toPx()
                                    val lineY = 0.75.dp.toPx()
                                    val endX = (size.width - insetPx).coerceAtLeast(insetPx)
                                    val strokeWidthPx = 1.25.dp.toPx()
                                    val lipBrush = Brush.horizontalGradient(
                                        0.00f to Color.Transparent,
                                        0.10f to Color.White.copy(alpha = lipAlpha * 0.72f),
                                        0.50f to Color.White.copy(alpha = lipAlpha),
                                        0.90f to Color.White.copy(alpha = lipAlpha * 0.72f),
                                        1.00f to Color.Transparent
                                    )
                                    onDrawBehind {
                                        drawRect(sheen)
                                        drawLine(
                                            brush = lipBrush,
                                            start = Offset(insetPx, lineY),
                                            end = Offset(endX, lineY),
                                            strokeWidth = strokeWidthPx
                                        )
                                    }
                                }
                        } else {
                            Modifier
                                .clip(SortSheetShape)
                                .background(onyxTheme.modalSurfaceColor)
                                .border(
                                    width = 0.75.dp,
                                    color = onyxTheme.glassBorderColor.copy(alpha = 0.55f),
                                    shape = SortSheetShape
                                )
                        }
                    )
                    .navigationBarsPadding()
                    .testTag("onyx_sort_view_sheet")
            ) {
                if (isInteractive) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable(
                                interactionSource = sheetTapBlocker,
                                indication = null,
                                onClick = {}
                            )
                    )
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                // Draggable grab handle + fixed header outside verticalScroll
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isInteractive) {
                                Modifier.draggable(
                                    state = headerDragState,
                                    orientation = Orientation.Vertical,
                                    onDragStopped = { velocity -> handleSheetRelease(velocity) }
                                )
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 20.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 36.dp, height = 4.dp)
                                .clip(SortHandleShape)
                                .background(
                                    if (isM3E) {
                                        onyxTheme.m3OnSurfaceVariant.copy(alpha = 0.38f)
                                    } else {
                                        TextSecondary.copy(alpha = 0.35f)
                                    }
                                )
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = when {
                                isInsideFolder -> stringResource(R.string.sort_sheet_title_folder_videos)
                                isFoldersContext -> stringResource(R.string.sort_sheet_title_folders)
                                else -> stringResource(R.string.sort_sheet_title_all_videos)
                            },
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            color = if (isM3E) onyxTheme.m3OnSurface else TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .then(
                                    if (isInteractive) {
                                        Modifier.clickable(onClick = dismissSmoothly)
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = stringResource(R.string.action_close),
                                tint = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary
                            )
                        }
                    }

                    // Persistent VIEW MODE track lives above the body transition so it never disposes/remounts
                    if (!isInsideFolder) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.sort_section_view_mode),
                            fontFamily = if (isM3E) SpaceGroteskFontFamily else JetBrainsMonoFontFamily,
                            fontWeight = if (isM3E) FontWeight.SemiBold else FontWeight.Normal,
                            fontSize = 11.sp,
                            color = if (isM3E) onyxTheme.m3Primary else TextSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val selectedViewIndex = if (selectedViewMode == ViewMode.FILES) 1 else 0
                        GlidingSegmentedTrack(
                            segmentCount = SortViewOptions.size,
                            selectedIndex = selectedViewIndex,
                            spacing = 8.dp,
                            reducedMotion = reducedMotion,
                            containerColor = if (isM3E) onyxTheme.m3SurfaceContainer else onyxTheme.glassElevatedColor,
                            borderWidth = if (isM3E) 0.dp else onyxTheme.glassBorderWidth,
                            borderColor = if (isM3E) Color.Transparent else onyxTheme.glassBorderColor,
                            pillColor = if (isM3E) onyxTheme.m3SecondaryContainer else OnyxActivePill,
                            outerShape = if (isM3E) M3eSegmentedTrackOuterShape else SegmentedTrackOuterShape,
                            pillCornerRadius = if (isM3E) 16.dp else 10.dp
                        ) {
                            SortViewOptions.forEach { (mode, labelRes) ->
                                val label = stringResource(labelRes)
                                val active = (selectedViewMode == ViewMode.FILES && mode == ViewMode.FILES) ||
                                    (selectedViewMode != ViewMode.FILES && mode == ViewMode.ALL_FOLDERS)
                                val contentColor by animateColorAsState(
                                    targetValue = if (isM3E) {
                                        if (active) onyxTheme.m3OnSecondaryContainer else onyxTheme.m3OnSurfaceVariant
                                    } else {
                                        if (active) TextPrimary else TextSecondary
                                    },
                                    animationSpec = segmentColorSpec,
                                    label = "viewModeContentColor"
                                )
                                val optionInteraction = remember(mode) { MutableInteractionSource() }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(if (isM3E) RoundedCornerShape(16.dp) else SortSegmentShape)
                                        .then(
                                            if (isInteractive) {
                                                Modifier.clickable(
                                                    interactionSource = optionInteraction,
                                                    indication = null
                                                ) {
                                                    selectedViewMode = mode
                                                    val nextIsFoldersContext = !isInsideFolder && mode != ViewMode.FILES
                                                    val nextSortField = if (nextIsFoldersContext) {
                                                        currentFolderSortField
                                                    } else {
                                                        currentVideoSortField
                                                    }
                                                    val nextSortOrder = if (nextIsFoldersContext) {
                                                        currentFolderSortOrder
                                                    } else {
                                                        currentVideoSortOrder
                                                    }
                                                    selectedSortField = nextSortField
                                                    selectedSortOrder = nextSortOrder
                                                    onApplyViewSort(mode, selectedLayoutMode, nextSortField, nextSortOrder)
                                                }
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .padding(vertical = 10.dp)
                                        .testTag("view_mode_${mode.name.lowercase(java.util.Locale.ROOT)}")
                                ) {
                                    Icon(
                                        imageVector = if (mode == ViewMode.ALL_FOLDERS) Icons.Default.Folder else Icons.Default.Movie,
                                        contentDescription = label,
                                        tint = contentColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = label,
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.sp,
                                        color = contentColor
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .then(
                            if (isInteractive) {
                                Modifier
                                    .pointerInput(contentScrollState) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                awaitFirstDown(
                                                    requireUnconsumed = false,
                                                    pass = PointerEventPass.Initial
                                                )
                                                contentScrollGuard.onPointerDown()
                                            }
                                        }
                                    }
                                    .nestedScroll(contentScrollGuard)
                            } else {
                                Modifier
                            }
                        )
                        .verticalScroll(contentScrollState, enabled = isInteractive)
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp)
                        .testTag("onyx_sort_view_sheet_body")
                ) {
                    AnimatedContent(
                        targetState = isFoldersContext,
                        transitionSpec = {
                            if (reducedMotion) {
                                fadeIn(snap()) togetherWith fadeOut(snap())
                            } else {
                                fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                            }
                        },
                        modifier = Modifier.animateContentSize(
                            animationSpec = if (reducedMotion) {
                                snap()
                            } else {
                                spring(dampingRatio = 0.84f, stiffness = 420f)
                            }
                        ),
                        label = "sortViewSheetOptionsBody"
                    ) { bodyIsFoldersContext ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            val isFoldersContext = bodyIsFoldersContext

            // 2. Layout Mode: Symmetrical 2x2 Folder Layout Grid on Home Folders; existing 3-Layout Video Picker elsewhere
            Text(
                text = stringResource(if (isFoldersContext) R.string.sort_section_folder_layout else R.string.sort_section_layout_mode),
                fontFamily = if (isM3E) SpaceGroteskFontFamily else JetBrainsMonoFontFamily,
                fontWeight = if (isM3E) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 11.sp,
                color = if (isM3E) onyxTheme.m3Primary else TextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (isFoldersContext) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FolderLayoutRows.forEach { rowItems ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowItems.forEach { (mode, icon) ->
                                val active = selectedFolderViewMode == mode
                                val chipScale = rememberChipSelectScale(active = active, reducedMotion = reducedMotion)
                                val m3eChipCorner by animateDpAsState(
                                    targetValue = if (active) 20.dp else 12.dp,
                                    animationSpec = if (reducedMotion) snap() else M3eChipCornerSpring,
                                    label = "m3eFolderLayoutCorner"
                                )
                                val chipShape = if (isM3E) RoundedCornerShape(m3eChipCorner) else SortChipShape
                                val chipBgColor by animateColorAsState(
                                    targetValue = if (isM3E) {
                                        if (active) onyxTheme.m3SecondaryContainer
                                        else if (onyxTheme.isLightTheme) onyxTheme.m3SurfaceContainerHigh
                                        else onyxTheme.m3SurfaceContainerHighest
                                    } else {
                                        if (active) OnyxActivePill else onyxTheme.glassElevatedColor
                                    },
                                    animationSpec = chipColorSpec,
                                    label = "folderLayoutBg"
                                )
                                val chipBorderColor by animateColorAsState(
                                    targetValue = if (isM3E) {
                                        Color.Transparent
                                    } else {
                                        if (active) onyxTheme.accentColor else onyxTheme.glassBorderColor
                                    },
                                    animationSpec = chipColorSpec,
                                    label = "folderLayoutBorder"
                                )
                                val chipIconTint by animateColorAsState(
                                    targetValue = if (isM3E) {
                                        if (active) onyxTheme.m3OnSecondaryContainer else onyxTheme.m3OnSurfaceVariant
                                    } else {
                                        if (active) onyxTheme.accentColor else TextSecondary
                                    },
                                    animationSpec = chipColorSpec,
                                    label = "folderLayoutIcon"
                                )
                                val chipTextColor by animateColorAsState(
                                    targetValue = if (isM3E) {
                                        if (active) onyxTheme.m3OnSecondaryContainer else onyxTheme.m3OnSurfaceVariant
                                    } else {
                                        if (active) TextPrimary else TextSecondary
                                    },
                                    animationSpec = chipColorSpec,
                                    label = "folderLayoutText"
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .weight(1f)
                                        .graphicsLayer {
                                            val s = chipScale.value
                                            scaleX = s
                                            scaleY = s
                                        }
                                        .clip(chipShape)
                                        .background(chipBgColor)
                                        .then(
                                            if (isM3E) {
                                                Modifier
                                            } else {
                                                Modifier.border(
                                                    width = if (active) 1.1.dp else onyxTheme.glassBorderWidth,
                                                    color = chipBorderColor,
                                                    shape = chipShape
                                                )
                                            }
                                        )
                                        .then(
                                            if (isInteractive) {
                                                Modifier.clickable {
                                                    selectedFolderViewMode = mode
                                                    onSelectFolderViewMode(mode)
                                                }
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .padding(vertical = 10.dp, horizontal = 10.dp)
                                        .testTag("folder_layout_${mode.name.lowercase(java.util.Locale.ROOT)}")
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = mode.localizedLabel(),
                                        tint = chipIconTint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(7.dp))
                                    Text(
                                        text = mode.localizedLabel(),
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.5.sp,
                                        color = chipTextColor,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 2B. Dynamic 3-Option Style Bar directly below FOLDER LAYOUT
                Text(
                    text = stringResource(R.string.sort_section_layout_style),
                    fontFamily = if (isM3E) SpaceGroteskFontFamily else JetBrainsMonoFontFamily,
                    fontWeight = if (isM3E) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 11.sp,
                    color = if (isM3E) onyxTheme.m3Primary else TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))

                val styleSegments: List<Triple<String, Boolean, () -> Unit>> = when (selectedFolderViewMode) {
                    FolderViewMode.CLEAN_LIST -> CleanListFolderStyle.entries.map { style ->
                        Triple(style.localizedLabel(), selectedFolderLayoutStyles.cleanList == style) {
                            selectedFolderLayoutStyles = selectedFolderLayoutStyles.copy(cleanList = style)
                            onUpdateFolderLayoutStyles { it.copy(cleanList = style) }
                        }
                    }

                    FolderViewMode.COMPACT_LIST -> CompactListFolderStyle.entries.map { style ->
                        Triple(style.localizedLabel(), selectedFolderLayoutStyles.compactList == style) {
                            selectedFolderLayoutStyles = selectedFolderLayoutStyles.copy(compactList = style)
                            onUpdateFolderLayoutStyles { it.copy(compactList = style) }
                        }
                    }

                    FolderViewMode.GLASS_POCKETS -> GlassPocketsFolderStyle.entries.map { style ->
                        Triple(style.localizedLabel(), selectedFolderLayoutStyles.glassPockets == style) {
                            selectedFolderLayoutStyles = selectedFolderLayoutStyles.copy(glassPockets = style)
                            onUpdateFolderLayoutStyles { it.copy(glassPockets = style) }
                        }
                    }

                    FolderViewMode.FOLIO -> FolioFolderStyle.entries.map { style ->
                        Triple(style.localizedLabel(), selectedFolderLayoutStyles.folio == style) {
                            selectedFolderLayoutStyles = selectedFolderLayoutStyles.copy(folio = style)
                            onUpdateFolderLayoutStyles { it.copy(folio = style) }
                        }
                    }
                }
                val selectedStyleIndex = styleSegments.indexOfFirst { it.second }.coerceAtLeast(0)

                GlidingSegmentedTrack(
                    segmentCount = styleSegments.size,
                    selectedIndex = selectedStyleIndex,
                    spacing = 6.dp,
                    reducedMotion = reducedMotion,
                    containerColor = if (isM3E) onyxTheme.m3SurfaceContainer else onyxTheme.glassElevatedColor,
                    borderWidth = if (isM3E) 0.dp else onyxTheme.glassBorderWidth,
                    borderColor = if (isM3E) Color.Transparent else onyxTheme.glassBorderColor,
                    pillColor = if (isM3E) onyxTheme.m3SecondaryContainer else OnyxActivePill,
                    outerShape = if (isM3E) M3eSegmentedTrackOuterShape else SegmentedTrackOuterShape,
                    pillCornerRadius = if (isM3E) 16.dp else 10.dp,
                    modifier = Modifier.testTag("folder_layout_style_bar")
                ) {
                    styleSegments.forEachIndexed { idx, (label, active, onSelect) ->
                        val labelColor by animateColorAsState(
                            targetValue = if (isM3E) {
                                if (active) onyxTheme.m3OnSecondaryContainer else onyxTheme.m3OnSurfaceVariant
                            } else {
                                if (active) TextPrimary else TextSecondary
                            },
                            animationSpec = segmentColorSpec,
                            label = "folderLayoutStyleColor_$idx"
                        )
                        val optionInteraction = remember(idx) { MutableInteractionSource() }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(if (isM3E) RoundedCornerShape(16.dp) else SortSegmentShape)
                                .then(
                                    if (isInteractive) {
                                        Modifier.clickable(
                                            interactionSource = optionInteraction,
                                            indication = null,
                                            onClick = onSelect
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(vertical = 9.dp, horizontal = 4.dp)
                                .testTag("folder_layout_style_option_$idx")
                        ) {
                            AnimatedContent(
                                targetState = label,
                                transitionSpec = {
                                    (fadeIn(animationSpec = tween(170)) +
                                        slideInVertically(animationSpec = tween(170)) { it / 3 }) togetherWith
                                        (fadeOut(animationSpec = tween(130)) +
                                            slideOutVertically(animationSpec = tween(130)) { -it / 3 }) using
                                        SizeTransform(clip = false)
                                },
                                contentAlignment = Alignment.Center,
                                label = "folder_layout_style_label_$idx"
                            ) { text ->
                                Text(
                                    text = text,
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.5.sp,
                                    color = labelColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LayoutMode.entries.forEach { mode ->
                        val active = selectedLayoutMode == mode
                        val layoutLabel = when (mode) {
                            LayoutMode.LIST -> stringResource(R.string.layout_clean_list)
                            LayoutMode.COMPACT_LIST -> stringResource(R.string.layout_compact_list)
                            LayoutMode.GRID -> stringResource(R.string.layout_cinema_grid)
                        }
                        val chipScale = rememberChipSelectScale(active = active, reducedMotion = reducedMotion)
                        val m3eChipCorner by animateDpAsState(
                            targetValue = if (active) 20.dp else 12.dp,
                            animationSpec = if (reducedMotion) snap() else M3eChipCornerSpring,
                            label = "m3eLayoutModeCorner"
                        )
                        val chipShape = if (isM3E) RoundedCornerShape(m3eChipCorner) else SortChipShape
                        val chipBgColor by animateColorAsState(
                            targetValue = if (isM3E) {
                                if (active) onyxTheme.m3SecondaryContainer
                                else if (onyxTheme.isLightTheme) onyxTheme.m3SurfaceContainerHigh
                                else onyxTheme.m3SurfaceContainerHighest
                            } else {
                                if (active) OnyxActivePill else onyxTheme.glassElevatedColor
                            },
                            animationSpec = chipColorSpec,
                            label = "layoutModeBg"
                        )
                        val chipBorderColor by animateColorAsState(
                            targetValue = if (isM3E) {
                                Color.Transparent
                            } else {
                                if (active) onyxTheme.accentColor else onyxTheme.glassBorderColor
                            },
                            animationSpec = chipColorSpec,
                            label = "layoutModeBorder"
                        )
                        val chipContentColor by animateColorAsState(
                            targetValue = if (isM3E) {
                                if (active) onyxTheme.m3OnSecondaryContainer else onyxTheme.m3OnSurfaceVariant
                            } else {
                                if (active) TextPrimary else TextSecondary
                            },
                            animationSpec = chipColorSpec,
                            label = "layoutModeContent"
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .graphicsLayer {
                                    val s = chipScale.value
                                    scaleX = s
                                    scaleY = s
                                }
                                .clip(chipShape)
                                .background(chipBgColor)
                                .then(
                                    if (isM3E) {
                                        Modifier
                                    } else {
                                        Modifier.border(
                                            width = onyxTheme.glassBorderWidth,
                                            color = chipBorderColor,
                                            shape = chipShape
                                        )
                                    }
                                )
                                .then(
                                    if (isInteractive) {
                                        Modifier.clickable {
                                            selectedLayoutMode = mode
                                            val vmToApply = if (isInsideFolder) currentViewMode else selectedViewMode
                                            onApplyViewSort(vmToApply, mode, selectedSortField, selectedSortOrder)
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(vertical = 10.dp, horizontal = 4.dp)
                                .testTag("layout_mode_${mode.name.lowercase(java.util.Locale.ROOT)}")
                        ) {
                            Icon(
                                imageVector = when (mode) {
                                    LayoutMode.LIST -> Icons.AutoMirrored.Filled.FormatListBulleted
                                    LayoutMode.COMPACT_LIST -> Icons.Default.ViewHeadline
                                    LayoutMode.GRID -> Icons.Default.GridView
                                },
                                contentDescription = layoutLabel,
                                tint = chipContentColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = layoutLabel,
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.5.sp,
                                color = chipContentColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 3. Context-Aware Sort By
            Text(
                text = stringResource(R.string.sort_section_sort_by),
                fontFamily = if (isM3E) SpaceGroteskFontFamily else JetBrainsMonoFontFamily,
                fontWeight = if (isM3E) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 11.sp,
                color = if (isM3E) onyxTheme.m3Primary else TextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            val contextSortFields = if (isFoldersContext) FolderSortFields else VideoSortFields
            FlowRow(
                maxItemsInEachRow = if (isFoldersContext) 2 else 3,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                contextSortFields.forEach { (field, displayLabelRes) ->
                    val displayLabel = stringResource(displayLabelRes)
                    val active = selectedSortField == field
                    val chipScale = rememberChipSelectScale(active = active, reducedMotion = reducedMotion)
                    val m3eChipCorner by animateDpAsState(
                        targetValue = if (active) 20.dp else 12.dp,
                        animationSpec = if (reducedMotion) snap() else M3eChipCornerSpring,
                        label = "m3eSortFieldCorner"
                    )
                    val chipShape = if (isM3E) RoundedCornerShape(m3eChipCorner) else SortChipShape
                    val chipBgColor by animateColorAsState(
                        targetValue = if (isM3E) {
                            if (active) onyxTheme.m3SecondaryContainer
                            else if (onyxTheme.isLightTheme) onyxTheme.m3SurfaceContainerHigh
                            else onyxTheme.m3SurfaceContainerHighest
                        } else {
                            if (active) OnyxActivePill else onyxTheme.glassElevatedColor
                        },
                        animationSpec = chipColorSpec,
                        label = "sortFieldBg"
                    )
                    val chipBorderColor by animateColorAsState(
                        targetValue = if (isM3E) {
                            Color.Transparent
                        } else {
                            if (active) onyxTheme.accentColor else onyxTheme.glassBorderColor
                        },
                        animationSpec = chipColorSpec,
                        label = "sortFieldBorder"
                    )
                    val chipContentColor by animateColorAsState(
                        targetValue = if (isM3E) {
                            if (active) onyxTheme.m3OnSecondaryContainer else onyxTheme.m3OnSurfaceVariant
                        } else {
                            if (active) TextPrimary else TextSecondary
                        },
                        animationSpec = chipColorSpec,
                        label = "sortFieldContent"
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer {
                                val s = chipScale.value
                                scaleX = s
                                scaleY = s
                            }
                            .clip(chipShape)
                            .background(chipBgColor)
                            .then(
                                if (isM3E) {
                                    Modifier
                                } else {
                                    Modifier.border(
                                        width = onyxTheme.glassBorderWidth,
                                        color = chipBorderColor,
                                        shape = chipShape
                                    )
                                }
                            )
                            .then(
                                if (isInteractive) {
                                    Modifier.clickable {
                                        selectedSortField = field
                                        val vmToApply = if (isInsideFolder) currentViewMode else selectedViewMode
                                        onApplyViewSort(vmToApply, selectedLayoutMode, field, selectedSortOrder)
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(vertical = 10.dp, horizontal = 10.dp)
                            .testTag("sort_field_${field.name.lowercase(java.util.Locale.ROOT)}")
                    ) {
                        Icon(
                            imageVector = iconForSortField(field),
                            contentDescription = displayLabel,
                            tint = chipContentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = displayLabel,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = chipContentColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 3B. Context-Aware Sort Order Segmented Toggle matching VIEW MODE style
            val (ascendingLabel, descendingLabel) = when (selectedSortField) {
                SortField.TITLE -> stringResource(R.string.sort_order_a_to_z) to stringResource(R.string.sort_order_z_to_a)
                SortField.DATE -> stringResource(R.string.sort_order_oldest_first) to stringResource(R.string.sort_order_newest_first)
                SortField.PLAYED_TIME -> stringResource(R.string.sort_order_oldest_first) to stringResource(R.string.sort_order_recent_first)
                SortField.SIZE -> stringResource(R.string.sort_order_smallest_first) to stringResource(R.string.sort_order_largest_first)
                SortField.VIDEO_COUNT -> stringResource(R.string.sort_order_fewest_first) to stringResource(R.string.sort_order_most_first)
                SortField.LENGTH -> stringResource(R.string.sort_order_shortest_first) to stringResource(R.string.sort_order_longest_first)
                else -> stringResource(R.string.sort_order_ascending) to stringResource(R.string.sort_order_descending)
            }
            Text(
                text = stringResource(R.string.sort_section_sort_order),
                fontFamily = if (isM3E) SpaceGroteskFontFamily else JetBrainsMonoFontFamily,
                fontWeight = if (isM3E) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 11.sp,
                color = if (isM3E) onyxTheme.m3Primary else TextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            val sortOrderOptions = remember(ascendingLabel, descendingLabel) {
                listOf(
                    SortOrder.OLDEST_FIRST to ascendingLabel,
                    SortOrder.NEWEST_FIRST to descendingLabel
                )
            }
            val selectedSortOrderIndex = if (selectedSortOrder == SortOrder.NEWEST_FIRST) 1 else 0
            GlidingSegmentedTrack(
                segmentCount = sortOrderOptions.size,
                selectedIndex = selectedSortOrderIndex,
                spacing = 8.dp,
                reducedMotion = reducedMotion,
                containerColor = if (isM3E) onyxTheme.m3SurfaceContainer else onyxTheme.glassElevatedColor,
                borderWidth = if (isM3E) 0.dp else onyxTheme.glassBorderWidth,
                borderColor = if (isM3E) Color.Transparent else onyxTheme.glassBorderColor,
                pillColor = if (isM3E) onyxTheme.m3SecondaryContainer else OnyxActivePill,
                outerShape = if (isM3E) M3eSegmentedTrackOuterShape else SegmentedTrackOuterShape,
                pillCornerRadius = if (isM3E) 16.dp else 10.dp
            ) {
                sortOrderOptions.forEach { (order, label) ->
                    val active = selectedSortOrder == order
                    val labelColor by animateColorAsState(
                        targetValue = if (isM3E) {
                            if (active) onyxTheme.m3OnSecondaryContainer else onyxTheme.m3OnSurfaceVariant
                        } else {
                            if (active) TextPrimary else TextSecondary
                        },
                        animationSpec = segmentColorSpec,
                        label = "sortOrderContentColor"
                    )
                    val optionInteraction = remember(order) { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(if (isM3E) RoundedCornerShape(16.dp) else SortSegmentShape)
                            .then(
                                if (isInteractive) {
                                    Modifier.clickable(
                                        interactionSource = optionInteraction,
                                        indication = null
                                    ) {
                                        selectedSortOrder = order
                                        val vmToApply = if (isInsideFolder) currentViewMode else selectedViewMode
                                        onApplyViewSort(vmToApply, selectedLayoutMode, selectedSortField, order)
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(vertical = 10.dp)
                            .testTag("sort_order_${order.name.lowercase(java.util.Locale.ROOT)}")
                    ) {
                        AnimatedContent(
                            targetState = label,
                            transitionSpec = {
                                (fadeIn(animationSpec = tween(180)) +
                                    slideInVertically(animationSpec = tween(180)) { it / 3 }) togetherWith
                                    (fadeOut(animationSpec = tween(140)) +
                                        slideOutVertically(animationSpec = tween(140)) { -it / 3 }) using
                                    SizeTransform(clip = false)
                            },
                            contentAlignment = Alignment.Center,
                            label = "sort_order_label"
                        ) { text ->
                            Text(
                                text = text,
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp,
                                color = labelColor,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            if (!isInsideFolder) {
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = stringResource(R.string.sort_section_visibility),
                    fontFamily = if (isM3E) SpaceGroteskFontFamily else JetBrainsMonoFontFamily,
                    fontWeight = if (isM3E) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 11.sp,
                    color = if (isM3E) onyxTheme.m3Primary else TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))

                val visibilityShape = if (isM3E) RoundedCornerShape(20.dp) else SortVisibilityCardShape
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .clip(visibilityShape)
                        .background(if (isM3E) onyxTheme.m3SurfaceContainer else onyxTheme.glassElevatedColor)
                        .then(
                            if (isM3E) {
                                Modifier
                            } else {
                                Modifier.border(onyxTheme.glassBorderWidth, onyxTheme.glassBorderColor, visibilityShape)
                            }
                        )
                        .then(
                            if (isInteractive) {
                                Modifier.clickable { onToggleShowHiddenFolders(!showHiddenFolders) }
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("sort_sheet_show_hidden_folders_row")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VisibilityOff,
                        contentDescription = null,
                        tint = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.sort_show_hidden_folders),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = if (isM3E) onyxTheme.m3OnSurface else TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.sort_show_hidden_folders_desc),
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            color = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    com.example.ui.components.OnyxSwitch(
                        checked = showHiddenFolders,
                        onCheckedChange = { if (isInteractive) onToggleShowHiddenFolders(it) },
                        interactive = isInteractive,
                        modifier = Modifier.testTag("sort_sheet_show_hidden_folders_switch")
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(
                color = if (isM3E) onyxTheme.m3OutlineVariant.copy(alpha = 0.25f) else onyxTheme.glassBorderColor
            )
            Spacer(modifier = Modifier.height(14.dp))

            // 4. Context-Aware Metadata Customization Toggles
            Text(
                text = stringResource(R.string.sort_section_row_metadata),
                fontFamily = if (isM3E) SpaceGroteskFontFamily else JetBrainsMonoFontFamily,
                fontWeight = if (isM3E) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 11.sp,
                color = if (isM3E) onyxTheme.m3Primary else TextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isFoldersContext) {
                    MetadataCheckboxRow(
                        label = stringResource(R.string.sort_field_video_count),
                        checked = globalSettings.showFolderVideoCount,
                        interactive = isInteractive,
                        onCheckedChange = { checked ->
                            onUpdateMetadataSettings { it.copy(showFolderVideoCount = checked) }
                        }
                    )
                    MetadataCheckboxRow(
                        label = stringResource(R.string.meta_folder_size),
                        checked = globalSettings.showFolderTotalSize,
                        interactive = isInteractive,
                        onCheckedChange = { checked ->
                            onUpdateMetadataSettings { it.copy(showFolderTotalSize = checked) }
                        }
                    )
                    MetadataCheckboxRow(
                        label = stringResource(R.string.meta_new_tag_folders),
                        checked = globalSettings.showFolderNewTag,
                        interactive = isInteractive,
                        onCheckedChange = { checked ->
                            onUpdateMetadataSettings { it.copy(showFolderNewTag = checked) }
                        }
                    )
                } else {
                    MetadataCheckboxRow(
                        label = stringResource(R.string.meta_resolution_badge),
                        checked = globalSettings.showResolutionBadge,
                        interactive = isInteractive,
                        onCheckedChange = { checked ->
                            onUpdateMetadataSettings { it.copy(showResolutionBadge = checked) }
                        }
                    )
                    MetadataCheckboxRow(
                        label = stringResource(R.string.meta_file_size),
                        checked = globalSettings.showFileSize,
                        interactive = isInteractive,
                        onCheckedChange = { checked ->
                            onUpdateMetadataSettings { it.copy(showFileSize = checked) }
                        }
                    )
                    MetadataCheckboxRow(
                        label = stringResource(R.string.meta_file_extension),
                        checked = globalSettings.showFileExtension,
                        interactive = isInteractive,
                        onCheckedChange = { checked ->
                            onUpdateMetadataSettings { it.copy(showFileExtension = checked) }
                        }
                    )
                    MetadataCheckboxRow(
                        label = stringResource(R.string.meta_new_tag_videos),
                        checked = globalSettings.showNewTag,
                        interactive = isInteractive,
                        onCheckedChange = { checked ->
                            onUpdateMetadataSettings { it.copy(showNewTag = checked) }
                        }
                    )
                }
            }
                        }
                    }
            }
                }
            }
        }
    }
}

@Composable
private fun MetadataCheckboxRow(
    label: String,
    checked: Boolean,
    interactive: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (interactive) {
                    Modifier.clickable { onCheckedChange(!checked) }
                } else {
                    Modifier
                }
            )
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = if (onyxTheme.isMaterialExpressive) onyxTheme.m3OnSurface else TextPrimary,
            fontWeight = FontWeight.Medium
        )
        com.example.ui.components.OnyxSwitch(
            checked = checked,
            onCheckedChange = { if (interactive) onCheckedChange(it) },
            interactive = interactive
        )
    }
}

@Composable
fun OnyxAppThemeDialog(
    currentSettings: NocturneGlobalSettings,
    onSelectBaseTheme: (AppBaseThemeMode) -> Unit = {},
    onSelectAccent: (AccentThemeOption) -> Unit,
    onSelectGlassStyle: (HudGlassStyle) -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isM3E = onyxTheme.isMaterialExpressive
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .then(
                    if (isM3E) {
                        Modifier
                            .clip(M3eDialogShape)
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
                .verticalScroll(rememberScrollState())
                .padding(22.dp)
                .testTag("onyx_app_theme_dialog")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Palette,
                        contentDescription = null,
                        tint = if (isM3E) onyxTheme.m3Primary else onyxTheme.accentColor
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.theme_modal_title),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = if (isM3E) onyxTheme.m3OnSurface else TextPrimary
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.theme_section_mode),
                fontFamily = if (isM3E) SpaceGroteskFontFamily else JetBrainsMonoFontFamily,
                fontWeight = if (isM3E) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 11.sp,
                color = if (isM3E) onyxTheme.m3Primary else TextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                AppBaseThemeMode.entries.forEach { mode ->
                    val active = currentSettings.baseThemeMode == mode
                    val chipShape = if (isM3E) RoundedCornerShape(if (active) 20.dp else 12.dp) else RoundedCornerShape(12.dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(chipShape)
                            .background(
                                if (isM3E) {
                                    if (active) onyxTheme.m3SecondaryContainer
                                    else if (onyxTheme.isLightTheme) onyxTheme.m3SurfaceContainerHigh
                                    else onyxTheme.m3SurfaceContainerHighest
                                } else {
                                    if (active) OnyxActivePill else onyxTheme.glassElevatedColor
                                }
                            )
                            .then(
                                if (isM3E) {
                                    Modifier
                                } else {
                                    Modifier.border(
                                        width = onyxTheme.glassBorderWidth,
                                        color = if (active) onyxTheme.accentColor else onyxTheme.glassBorderColor,
                                        shape = chipShape
                                    )
                                }
                            )
                            .clickable { onSelectBaseTheme(mode) }
                            .padding(vertical = 10.dp, horizontal = 6.dp)
                            .testTag("dialog_base_theme_${mode.name.lowercase(java.util.Locale.ROOT)}")
                    ) {
                        Text(
                            text = mode.localizedLabel(),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp,
                            color = if (isM3E) {
                                if (active) onyxTheme.m3OnSecondaryContainer else onyxTheme.m3OnSurfaceVariant
                            } else {
                                if (active) TextPrimary else TextSecondary
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.theme_section_palette),
                fontFamily = if (isM3E) SpaceGroteskFontFamily else JetBrainsMonoFontFamily,
                fontWeight = if (isM3E) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 11.sp,
                color = if (isM3E) onyxTheme.m3Primary else TextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))

            AccentThemeOption.entries.forEach { option ->
                val selected = currentSettings.accentTheme == option
                val itemShape = if (isM3E) RoundedCornerShape(18.dp) else RoundedCornerShape(14.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(itemShape)
                        .background(
                            if (isM3E) {
                                if (selected) onyxTheme.m3SecondaryContainer else onyxTheme.m3SurfaceContainer
                            } else {
                                if (selected) OnyxActivePill else onyxTheme.glassElevatedColor
                            }
                        )
                        .then(
                            if (isM3E) {
                                Modifier
                            } else {
                                Modifier.border(
                                    width = onyxTheme.glassBorderWidth,
                                    color = if (selected) Color(option.hexColor) else onyxTheme.glassBorderColor,
                                    shape = itemShape
                                )
                            }
                        )
                        .clickable { onSelectAccent(option) }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("theme_option_${option.name.lowercase(java.util.Locale.ROOT)}")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color(option.hexColor))
                                .border(
                                    1.dp,
                                    if (onyxTheme.isLightTheme) Color(0x33111318) else Color(0x44FFFFFF),
                                    CircleShape
                                )
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = option.localizedLabel(),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 14.sp,
                            color = if (isM3E) {
                                if (selected) onyxTheme.m3OnSecondaryContainer else onyxTheme.m3OnSurface
                            } else {
                                TextPrimary
                            }
                        )
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = stringResource(R.string.label_selected),
                            tint = if (isM3E) onyxTheme.m3Primary else Color(option.hexColor),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.theme_section_glass_style),
                fontFamily = if (isM3E) SpaceGroteskFontFamily else JetBrainsMonoFontFamily,
                fontWeight = if (isM3E) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 11.sp,
                color = if (isM3E) onyxTheme.m3Primary else TextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                HudGlassStyle.entries.forEach { style ->
                    val active = currentSettings.hudGlassStyle == style
                    val chipShape = if (isM3E) RoundedCornerShape(if (active) 20.dp else 12.dp) else RoundedCornerShape(12.dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(chipShape)
                            .background(
                                if (isM3E) {
                                    if (active) onyxTheme.m3SecondaryContainer
                                    else if (onyxTheme.isLightTheme) onyxTheme.m3SurfaceContainerHigh
                                    else onyxTheme.m3SurfaceContainerHighest
                                } else {
                                    if (active) OnyxActivePill else onyxTheme.glassElevatedColor
                                }
                            )
                            .then(
                                if (isM3E) {
                                    Modifier
                                } else {
                                    Modifier.border(
                                        width = onyxTheme.glassBorderWidth,
                                        color = if (active) onyxTheme.accentColor else onyxTheme.glassBorderColor,
                                        shape = chipShape
                                    )
                                }
                            )
                            .clickable { onSelectGlassStyle(style) }
                            .padding(vertical = 10.dp, horizontal = 6.dp)
                    ) {
                        Text(
                            text = style.localizedLabel().substringBefore(" "),
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (isM3E) {
                                if (active) onyxTheme.m3OnSecondaryContainer else onyxTheme.m3OnSurfaceVariant
                            } else {
                                if (active) TextPrimary else TextSecondary
                            },
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isM3E) onyxTheme.m3Primary else OnyxActivePill,
                        contentColor = if (isM3E) onyxTheme.m3OnPrimary else TextPrimary
                    ),
                    shape = if (isM3E) CircleShape else RoundedCornerShape(12.dp)
                ) {
                    Text(stringResource(R.string.action_done), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun RenameVideoDialog(
    video: VideoItem,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isM3E = onyxTheme.isMaterialExpressive
    var titleText by remember(video.uri) { mutableStateOf(video.title) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp)
                .then(
                    if (isM3E) {
                        Modifier
                            .clip(M3eDialogShape)
                            .background(onyxTheme.m3SurfaceContainerHigh)
                    } else {
                        Modifier.onyxGlassSurface(
                            shape = RoundedCornerShape(22.dp),
                            theme = onyxTheme,
                            useLiveBackdropBlur = false,
                            isModal = true
                        )
                    }
                )
                .padding(20.dp)
                .testTag("rename_video_dialog")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Edit,
                    contentDescription = null,
                    tint = if (isM3E) onyxTheme.m3Primary else onyxTheme.accentColor
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.rename_video_title),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = if (isM3E) onyxTheme.m3OnSurface else TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = titleText,
                onValueChange = { titleText = it },
                label = { Text(stringResource(R.string.rename_file_name_label)) },
                singleLine = true,
                shape = if (isM3E) M3eTextFieldShape else OutlinedTextFieldDefaults.shape,
                colors = if (isM3E) {
                    OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = onyxTheme.m3SurfaceContainer,
                        unfocusedContainerColor = onyxTheme.m3SurfaceContainer,
                        focusedBorderColor = onyxTheme.m3Primary,
                        unfocusedBorderColor = Color.Transparent,
                        focusedLabelColor = onyxTheme.m3Primary,
                        unfocusedLabelColor = onyxTheme.m3OnSurfaceVariant,
                        focusedTextColor = onyxTheme.m3OnSurface,
                        unfocusedTextColor = onyxTheme.m3OnSurface,
                        cursorColor = onyxTheme.m3Primary
                    )
                } else {
                    OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = onyxTheme.accentColor,
                        unfocusedBorderColor = onyxTheme.glassBorderColor,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_video_input")
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        stringResource(R.string.action_cancel),
                        color = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (titleText.isNotBlank()) {
                            onRename(titleText.trim())
                            onDismiss()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isM3E) onyxTheme.m3Primary else OnyxActivePill,
                        contentColor = if (isM3E) onyxTheme.m3OnPrimary else TextPrimary
                    ),
                    shape = if (isM3E) CircleShape else RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("confirm_rename_button")
                ) {
                    Text(stringResource(R.string.action_rename), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun DeleteVideoConfirmDialog(
    video: VideoItem,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    DeleteVideosConfirmDialog(
        videos = listOf(video),
        onConfirmDelete = onConfirmDelete,
        onDismiss = onDismiss
    )
}

@Composable
fun DeleteVideosConfirmDialog(
    videos: List<VideoItem>,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    if (videos.isEmpty()) return
    val onyxTheme = LocalOnyxThemeState.current
    val isM3E = onyxTheme.isMaterialExpressive
    val isSingle = videos.size == 1
    val dialogTitle = pluralStringResource(R.plurals.delete_videos_dialog_title, videos.size, videos.size)
    val namesPreview = if (isSingle) {
        "\"${videos.first().displayName.ifBlank { videos.first().title }}\""
    } else {
        val firstThree = videos.take(3).joinToString(", ") { "\"${it.title}\"" }
        if (videos.size > 3) stringResource(R.string.names_and_more_format, firstThree, videos.size - 3) else firstThree
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp)
                .then(
                    if (isM3E) {
                        Modifier
                            .clip(M3eDialogShape)
                            .background(onyxTheme.m3SurfaceContainerHigh)
                    } else {
                        Modifier.onyxGlassSurface(
                            shape = RoundedCornerShape(22.dp),
                            theme = onyxTheme,
                            useLiveBackdropBlur = false,
                            isModal = true
                        )
                    }
                )
                .padding(20.dp)
                .testTag("delete_video_confirm_dialog")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = null,
                    tint = if (isM3E) MaterialTheme.colorScheme.error else NocturneCoral
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = dialogTitle,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = if (isM3E) onyxTheme.m3OnSurface else TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.delete_video_body, namesPreview),
                fontSize = 14.sp,
                color = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        stringResource(R.string.action_cancel),
                        color = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                val deleteBg = if (isM3E) {
                    MaterialTheme.colorScheme.error
                } else if (onyxTheme.isLightTheme) {
                    Color(0xFFDC2626)
                } else {
                    Color(0xFF4A1820)
                }
                val deleteFg = if (isM3E) {
                    MaterialTheme.colorScheme.onError
                } else if (onyxTheme.isLightTheme) {
                    Color.White
                } else {
                    NocturneCoral
                }
                Button(
                    onClick = {
                        onConfirmDelete()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = deleteBg,
                        contentColor = deleteFg
                    ),
                    shape = if (isM3E) CircleShape else RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("confirm_delete_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        fontWeight = FontWeight.Bold,
                        color = deleteFg
                    )
                }
            }
        }
    }
}

@Composable
fun LockInVaultConfirmDialog(
    videos: List<VideoItem>,
    onConfirmLock: () -> Unit,
    onDismiss: () -> Unit
) {
    if (videos.isEmpty()) return
    val onyxTheme = LocalOnyxThemeState.current
    val isM3E = onyxTheme.isMaterialExpressive
    val accentColor = if (isM3E) onyxTheme.m3Primary else onyxTheme.accentColor
    val totalSizeBytes = remember(videos) {
        videos.sumOf { it.sizeBytes.coerceAtLeast(0L) }
    }
    val formattedSize = remember(totalSizeBytes) { formatFileSize(totalSizeBytes) }
    val promptText = if (videos.size == 1) {
        val name = videos.first().displayName.ifBlank { videos.first().title }
        stringResource(R.string.lock_vault_single_prompt, name, formattedSize)
    } else {
        val videoCountText = pluralStringResource(R.plurals.video_count, videos.size, videos.size)
        stringResource(R.string.lock_vault_multi_prompt, videoCountText, formattedSize)
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp)
                .then(
                    if (isM3E) {
                        Modifier
                            .clip(M3eDialogShape)
                            .background(onyxTheme.m3SurfaceContainerHigh)
                    } else {
                        Modifier.onyxGlassSurface(
                            shape = RoundedCornerShape(22.dp),
                            theme = onyxTheme,
                            useLiveBackdropBlur = false,
                            isModal = true
                        )
                    }
                )
                .padding(20.dp)
                .testTag("vault_lock_confirm_dialog")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = accentColor
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.lock_vault_dialog_title),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = if (isM3E) onyxTheme.m3OnSurface else TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = promptText,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = if (isM3E) onyxTheme.m3OnSurface else TextPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.lock_vault_dialog_subtitle),
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 12.sp,
                color = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("cancel_vault_lock_button")
                ) {
                    Text(
                        stringResource(R.string.action_cancel),
                        color = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        onConfirmLock()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = if (isM3E) onyxTheme.m3OnPrimary else contrastContentColor(accentColor)
                    ),
                    shape = if (isM3E) CircleShape else RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("confirm_vault_lock_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_lock),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun DeleteFoldersConfirmDialog(
    folders: List<VideoFolder>,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    if (folders.isEmpty()) return
    val onyxTheme = LocalOnyxThemeState.current
    val isM3E = onyxTheme.isMaterialExpressive
    val folderCount = folders.size
    val totalVideoCount = remember(folders) {
        folders.flatMap { it.videos }.distinctBy { it.uri.toString() }.size
    }
    val folderCountLabel = pluralStringResource(R.plurals.folder_count, folderCount, folderCount)
    val videoCountLabel = pluralStringResource(R.plurals.video_count, totalVideoCount, totalVideoCount)
    val dialogTitle = if (folderCount == 1) {
        stringResource(R.string.delete_folder_single_title, folders.first().name)
    } else {
        pluralStringResource(R.plurals.delete_folders_dialog_title, folderCount, folderCount)
    }
    val namesPreview = if (folderCount == 1) {
        "\"${folders.first().name}\""
    } else {
        val firstThree = folders.take(3).joinToString(", ") { "\"${it.name}\"" }
        if (folderCount > 3) stringResource(R.string.names_and_more_format, firstThree, folderCount - 3) else firstThree
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp)
                .then(
                    if (isM3E) {
                        Modifier
                            .clip(M3eDialogShape)
                            .background(onyxTheme.m3SurfaceContainerHigh)
                    } else {
                        Modifier.onyxGlassSurface(
                            shape = RoundedCornerShape(22.dp),
                            theme = onyxTheme,
                            useLiveBackdropBlur = false,
                            isModal = true
                        )
                    }
                )
                .padding(20.dp)
                .testTag("delete_folders_confirm_dialog")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = null,
                    tint = if (isM3E) MaterialTheme.colorScheme.error else NocturneCoral
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = dialogTitle,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = if (isM3E) onyxTheme.m3OnSurface else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.delete_folders_body, videoCountLabel, folderCountLabel, namesPreview),
                fontSize = 14.sp,
                color = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        stringResource(R.string.action_cancel),
                        color = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                val deleteBg = if (isM3E) {
                    MaterialTheme.colorScheme.error
                } else if (onyxTheme.isLightTheme) {
                    Color(0xFFDC2626)
                } else {
                    Color(0xFF4A1820)
                }
                val deleteFg = if (isM3E) {
                    MaterialTheme.colorScheme.onError
                } else if (onyxTheme.isLightTheme) {
                    Color.White
                } else {
                    NocturneCoral
                }
                Button(
                    onClick = {
                        onConfirmDelete()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = deleteBg,
                        contentColor = deleteFg
                    ),
                    shape = if (isM3E) CircleShape else RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("confirm_delete_folders_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        fontWeight = FontWeight.Bold,
                        color = deleteFg
                    )
                }
            }
        }
    }
}

@Composable
fun MxViewSortDialog(
    initialViewMode: ViewMode,
    initialLayoutMode: LayoutMode,
    initialSortField: SortField,
    initialSortOrder: SortOrder,
    onApply: (ViewMode, LayoutMode, SortField, SortOrder) -> Unit,
    onDismiss: () -> Unit
) {
    OnyxSortAndViewBottomSheet(
        currentViewMode = initialViewMode,
        currentLayoutMode = initialLayoutMode,
        currentSortField = initialSortField,
        currentSortOrder = initialSortOrder,
        globalSettings = NocturneGlobalSettings(),
        onApplyViewSort = onApply,
        onUpdateMetadataSettings = {},
        onDismiss = onDismiss
    )
}

@Composable
fun UrlStreamDialog(
    onPlayStream: (url: String, title: String) -> Unit,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isM3E = onyxTheme.isMaterialExpressive
    val isLight = onyxTheme.isLightTheme
    val clipboardManager = LocalClipboardManager.current
    var streamUrl by remember { mutableStateOf("") }
    var streamTitle by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .then(
                    if (isM3E) {
                        Modifier
                            .clip(M3eDialogShape)
                            .background(onyxTheme.m3SurfaceContainerHigh)
                    } else if (onyxTheme.isPureGlassActive) {
                        Modifier.onyxGlassSurface(
                            shape = RoundedCornerShape(24.dp),
                            theme = onyxTheme,
                            useLiveBackdropBlur = false,
                            isModal = true
                        )
                    } else {
                        Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .background(if (isLight) onyxTheme.modalSurfaceColor else Color(0xF5161618))
                            .border(
                                width = if (isLight) onyxTheme.glassBorderWidth else 0.8.dp,
                                color = if (isLight) onyxTheme.glassBorderColor else OnyxBorder,
                                shape = RoundedCornerShape(24.dp)
                            )
                    }
                )
                .padding(22.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Link,
                        contentDescription = null,
                        tint = if (isM3E) onyxTheme.m3Primary else TextPrimary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.screen_title_network_stream),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = if (isM3E) onyxTheme.m3OnSurface else TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.network_stream_modal_formats),
                            fontFamily = if (isM3E) SpaceGroteskFontFamily else JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary
                        )
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = streamTitle,
                onValueChange = { streamTitle = it },
                label = { Text(stringResource(R.string.network_stream_title_optional)) },
                placeholder = {
                    Text(
                        stringResource(R.string.network_stream_title_hint),
                        color = if (isM3E) onyxTheme.m3OnSurfaceVariant.copy(alpha = 0.72f) else TextMuted,
                        fontSize = 12.sp
                    )
                },
                singleLine = true,
                shape = if (isM3E) M3eTextFieldShape else OutlinedTextFieldDefaults.shape,
                colors = if (isM3E) {
                    OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = onyxTheme.m3SurfaceContainer,
                        unfocusedContainerColor = onyxTheme.m3SurfaceContainer,
                        focusedBorderColor = onyxTheme.m3Primary,
                        unfocusedBorderColor = Color.Transparent,
                        focusedLabelColor = onyxTheme.m3Primary,
                        unfocusedLabelColor = onyxTheme.m3OnSurfaceVariant,
                        focusedTextColor = onyxTheme.m3OnSurface,
                        unfocusedTextColor = onyxTheme.m3OnSurface,
                        cursorColor = onyxTheme.m3Primary
                    )
                } else {
                    OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TextPrimary,
                        unfocusedBorderColor = OnyxBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = streamUrl,
                onValueChange = { streamUrl = it },
                label = { Text(stringResource(R.string.network_stream_url_label)) },
                placeholder = {
                    Text(
                        stringResource(R.string.network_stream_url_hint),
                        color = if (isM3E) onyxTheme.m3OnSurfaceVariant.copy(alpha = 0.72f) else TextMuted,
                        fontSize = 12.sp
                    )
                },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            val clipText = clipboardManager.getText()?.text?.trim()
                            if (!clipText.isNullOrBlank()) {
                                streamUrl = clipText
                            }
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentPaste,
                            contentDescription = stringResource(R.string.cd_paste_url),
                            tint = if (isM3E) onyxTheme.m3Primary else TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                },
                singleLine = false,
                maxLines = 3,
                shape = if (isM3E) M3eTextFieldShape else OutlinedTextFieldDefaults.shape,
                colors = if (isM3E) {
                    OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = onyxTheme.m3SurfaceContainer,
                        unfocusedContainerColor = onyxTheme.m3SurfaceContainer,
                        focusedBorderColor = onyxTheme.m3Primary,
                        unfocusedBorderColor = Color.Transparent,
                        focusedLabelColor = onyxTheme.m3Primary,
                        unfocusedLabelColor = onyxTheme.m3OnSurfaceVariant,
                        focusedTextColor = onyxTheme.m3OnSurface,
                        unfocusedTextColor = onyxTheme.m3OnSurface,
                        cursorColor = onyxTheme.m3Primary
                    )
                } else {
                    OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TextPrimary,
                        unfocusedBorderColor = OnyxBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("url_stream_input")
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        stringResource(R.string.action_cancel),
                        color = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                val playBtnBg = if (isM3E) {
                    onyxTheme.m3Primary
                } else if (isLight) {
                    onyxTheme.accentColor
                } else {
                    OnyxActivePill
                }
                val playBtnFg = if (isM3E) {
                    onyxTheme.m3OnPrimary
                } else if (isLight) {
                    contrastContentColor(playBtnBg)
                } else {
                    TextPrimary
                }
                Button(
                    onClick = {
                        if (streamUrl.isNotBlank()) {
                            onPlayStream(streamUrl, streamTitle)
                            onDismiss()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = playBtnBg,
                        contentColor = playBtnFg
                    ),
                    shape = if (isM3E) CircleShape else RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("play_url_stream_button")
                ) {
                    Text(stringResource(R.string.action_play_stream), fontWeight = FontWeight.Bold, color = playBtnFg)
                }
            }
        }
    }
}

@Composable
fun VideoFileInfoDialog(
    video: VideoItem,
    onDismiss: () -> Unit
) {
    val onyxTheme = LocalOnyxThemeState.current
    val isM3E = onyxTheme.isMaterialExpressive
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .then(
                    if (isM3E) {
                        Modifier
                            .clip(M3eDialogShape)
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
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = if (isM3E) onyxTheme.m3Primary else onyxTheme.accentColor
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.menu_file_details),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = if (isM3E) onyxTheme.m3OnSurface else TextPrimary
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            DetailLine(stringResource(R.string.detail_label_title), video.title)
            DetailLine(stringResource(R.string.detail_label_folder), video.bucketName)
            DetailLine(stringResource(R.string.detail_label_resolution), "${video.width} × ${video.height} (${video.resolutionBadge})")
            val fpsLabel = if (video.frameRate in 1f..240f) {
                val rounded = video.frameRate.roundToInt()
                if (kotlin.math.abs(video.frameRate - rounded) < 0.05f) {
                    "$rounded fps"
                } else {
                    String.format(java.util.Locale.US, "%.2f fps", video.frameRate)
                }
            } else {
                "—"
            }
            DetailLine(stringResource(R.string.detail_label_frame_rate), fpsLabel)
            DetailLine(stringResource(R.string.detail_label_duration), formatDuration(video.durationMs))
            DetailLine(stringResource(R.string.detail_label_resume_point), formatDuration(video.lastPositionMs))
            DetailLine(stringResource(R.string.detail_label_status), video.watchStatus.localizedLabel())
            DetailLine(stringResource(R.string.detail_label_size), formatFileSize(video.sizeBytes))
            DetailLine(stringResource(R.string.detail_label_format), video.extension.uppercase(java.util.Locale.ROOT))
            DetailLine(stringResource(R.string.detail_label_location), video.path)
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    val onyxTheme = LocalOnyxThemeState.current
    val isM3E = onyxTheme.isMaterialExpressive
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = if (isM3E) onyxTheme.m3OnSurfaceVariant else TextSecondary,
            modifier = Modifier.width(96.dp)
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp,
            color = if (isM3E) onyxTheme.m3OnSurface else TextPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun iconForSortField(field: SortField): ImageVector {
    return when (field) {
        SortField.TITLE -> Icons.Default.SortByAlpha
        SortField.DATE -> Icons.Default.CalendarToday
        SortField.PLAYED_TIME -> Icons.Default.History
        SortField.LENGTH -> Icons.Default.AccessTime
        SortField.SIZE -> Icons.Default.SdStorage
        SortField.VIDEO_COUNT -> Icons.Default.Movie
        else -> Icons.Default.SortByAlpha
    }
}

/**
 * Connected segmented track with one shared pill indicator that glides physically
 * to [selectedIndex] strictly inside `Modifier.graphicsLayer { translationX = ... }`.
 */
@Composable
private fun GlidingSegmentedTrack(
    segmentCount: Int,
    selectedIndex: Int,
    spacing: Dp,
    reducedMotion: Boolean,
    containerColor: Color,
    borderWidth: Dp,
    borderColor: Color,
    pillColor: Color,
    outerShape: RoundedCornerShape = SegmentedTrackOuterShape,
    pillCornerRadius: Dp = 10.dp,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val safeCount = segmentCount.coerceAtLeast(1)
    val clampedIndex = selectedIndex.coerceIn(0, safeCount - 1)
    val indicatorIndex = animateFloatAsState(
        targetValue = clampedIndex.toFloat(),
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            spring(dampingRatio = 0.74f, stiffness = 440f)
        },
        label = "sortSheetGlidingPillIndex"
    )
    val density = LocalDensity.current
    val spacingPx = remember(density, spacing) { with(density) { spacing.toPx() } }
    val pillCornerPx = remember(density, pillCornerRadius) { with(density) { pillCornerRadius.toPx() } }

    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing),
        modifier = modifier
            .fillMaxWidth()
            .clip(outerShape)
            .background(containerColor)
            .then(
                if (borderWidth > 0.dp && borderColor.alpha > 0f) {
                    Modifier.border(borderWidth, borderColor, outerShape)
                } else {
                    Modifier
                }
            )
            .padding(4.dp)
            .drawBehind {
                val totalSpacing = spacingPx * (safeCount - 1)
                val slotWidth = ((size.width - totalSpacing) / safeCount).coerceAtLeast(0f)
                if (slotWidth <= 0f || size.height <= 0f) return@drawBehind
                val stepPx = slotWidth + spacingPx
                val current = indicatorIndex.value
                val travelFrac = abs(current - clampedIndex.toFloat()).coerceIn(0f, 1f)
                val stretch = (travelFrac * (1f - travelFrac) * 4f).coerceIn(0f, 1f)
                val scaledWidth = slotWidth * (1f + (0.035f * stretch))
                val centerOffset = (scaledWidth - slotWidth) * 0.5f
                val pillLeft = (current * stepPx) - centerOffset
                drawRoundRect(
                    color = pillColor,
                    topLeft = Offset(pillLeft, 0f),
                    size = Size(scaledWidth, size.height),
                    cornerRadius = CornerRadius(pillCornerPx, pillCornerPx)
                )
            },
        content = content
    )
}

/**
 * Crisp micro-scale pulse (`1.0f -> 0.97f -> 1.0f`) for detached chips when selected,
 * read strictly inside `Modifier.graphicsLayer { ... }`.
 */
@Composable
private fun rememberChipSelectScale(
    active: Boolean,
    reducedMotion: Boolean
): androidx.compose.runtime.State<Float> {
    val scale = remember { Animatable(1f) }
    var hasMounted by remember { mutableStateOf(false) }
    var prevActive by remember { mutableStateOf(active) }
    LaunchedEffect(active, reducedMotion) {
        if (!hasMounted) {
            hasMounted = true
            prevActive = active
            return@LaunchedEffect
        }
        if (reducedMotion) {
            prevActive = active
            scale.snapTo(1f)
            return@LaunchedEffect
        }
        if (active && !prevActive) {
            prevActive = true
            scale.animateTo(0.97f, animationSpec = tween(durationMillis = 65, easing = FastOutSlowInEasing))
            scale.animateTo(1f, animationSpec = spring(dampingRatio = 0.72f, stiffness = 540f))
        } else {
            prevActive = active
            scale.animateTo(1f, animationSpec = spring(dampingRatio = 0.80f, stiffness = 520f))
        }
    }
    return scale.asState()
}
