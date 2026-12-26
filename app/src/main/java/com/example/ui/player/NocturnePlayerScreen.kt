package com.example.ui.player

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.widget.Toast
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.RenderEffect
import android.media.MediaMetadataRetriever
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import android.view.WindowManager
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.waterfall
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PanToolAlt
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Stable
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.locale.OnyxLocaleManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.NetworkStreamResolver
import com.example.data.OnyxShareHelper
import com.example.model.AccentThemeOption
import com.example.model.AppBaseThemeMode
import com.example.model.AspectRatioMode
import com.example.model.CutoutMode
import com.example.model.DefaultOrientationOption
import com.example.model.HudAutoHideDelay
import com.example.model.HudGlassStyle
import com.example.model.HudSlotPosition
import com.example.model.LiveDecoderTelemetry
import com.example.model.LoopMode
import com.example.model.PlayerControlsTheme
import com.example.model.PlayerSliderTheme
import com.example.model.QuickActionItem
import com.example.model.ScreenRotationMode
import com.example.model.SubtitleBorderStyle
import com.example.model.SubtitleCustomization
import com.example.model.VideoChapter
import com.example.model.VideoDisplaySettings
import com.example.model.formatDuration
import com.example.player.PlayerEngineManager
import com.example.player.resolveLanguageName
import com.example.player.resolveScrubFractionalSeekTolerance
import kotlin.math.PI
import kotlin.math.sin
import com.example.ui.NocturneViewModel
import com.example.ui.components.OnyxStyledSubtitleCue
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNocturneAccent
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.NocturneAmber
import com.example.ui.theme.NocturneCoral
import com.example.ui.theme.NocturneCyan
import com.example.ui.theme.NocturneEmerald
import com.example.ui.theme.NocturneGlassStrong
import com.example.ui.theme.NocturneViolet
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OnyxThemeState
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.EndeCrystalLockAccent
import com.example.ui.theme.drawEraSliderThumbAndTrack
import com.example.ui.theme.onyxPlayerGlassSurface
import com.example.ui.vault.VaultPinPadLockView
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.math.roundToInt

private fun AspectRatioMode.toHudPillLabel(localizedContext: Context): String = when (this) {
    AspectRatioMode.FIT -> localizedContext.getString(R.string.aspect_fit)
    AspectRatioMode.FILL_CROP -> localizedContext.getString(R.string.aspect_zoom_crop)
    AspectRatioMode.STRETCH -> localizedContext.getString(R.string.aspect_fill_stretch)
    AspectRatioMode.RATIO_16_9 -> "16:9"
    AspectRatioMode.RATIO_4_3 -> "4:3"
    AspectRatioMode.RATIO_21_9 -> "21:9"
    AspectRatioMode.RATIO_18_9 -> "18:9"
    AspectRatioMode.RATIO_1_1 -> "1:1"
    AspectRatioMode.ORIGINAL_100 -> localizedContext.getString(R.string.aspect_original_100)
}

private fun computeAspectRatioScale(
    mode: AspectRatioMode,
    viewportW: Float,
    viewportH: Float,
    videoDisplayW: Float,
    videoH: Float,
    fittedW: Float,
    fittedH: Float
): Pair<Float, Float> {
    if (
        viewportW <= 0f || viewportH <= 0f ||
        videoDisplayW <= 0f || videoH <= 0f ||
        fittedW <= 0f || fittedH <= 0f ||
        !viewportW.isFinite() || !viewportH.isFinite() ||
        !videoDisplayW.isFinite() || !videoH.isFinite() ||
        !fittedW.isFinite() || !fittedH.isFinite()
    ) {
        return 1f to 1f
    }

    val viewportAspect = viewportW / viewportH
    val (sx, sy) = when (mode) {
        AspectRatioMode.FIT -> 1f to 1f
        AspectRatioMode.STRETCH -> (viewportW / fittedW) to (viewportH / fittedH)
        AspectRatioMode.FILL_CROP -> {
            val coverScale = maxOf(viewportW / fittedW, viewportH / fittedH)
            coverScale to coverScale
        }
        AspectRatioMode.RATIO_16_9,
        AspectRatioMode.RATIO_4_3,
        AspectRatioMode.RATIO_21_9,
        AspectRatioMode.RATIO_18_9,
        AspectRatioMode.RATIO_1_1 -> {
            val targetRatio = when (mode) {
                AspectRatioMode.RATIO_16_9 -> 16f / 9f
                AspectRatioMode.RATIO_4_3 -> 4f / 3f
                AspectRatioMode.RATIO_21_9 -> 21f / 9f
                AspectRatioMode.RATIO_18_9 -> 18f / 9f
                AspectRatioMode.RATIO_1_1 -> 1f
                else -> viewportAspect
            }
            val targetW: Float
            val targetH: Float
            if (viewportAspect > targetRatio) {
                targetH = viewportH
                targetW = viewportH * targetRatio
            } else {
                targetW = viewportW
                targetH = viewportW / targetRatio
            }
            (targetW / fittedW) to (targetH / fittedH)
        }
        AspectRatioMode.ORIGINAL_100 -> {
            val pixelScale = (videoDisplayW / fittedW).coerceIn(0.1f, 8f)
            pixelScale to pixelScale
        }
    }

    return if (!sx.isFinite() || !sy.isFinite() || sx <= 0.05f || sy <= 0.05f) {
        1f to 1f
    } else {
        sx to sy
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
private fun createConfiguredPlayerView(
    context: Context,
    useTextureView: Boolean = false
): PlayerView {
    // Default to SurfaceView-backed PlayerView for zero-copy MediaCodec -> SurfaceView -> HWC
    // playback across 4K 10-bit HDR10, HLG, Dolby Vision, and SDR; switch on-demand to
    // TextureView only when live GPU ColorMatrix grading or Video Geometry is active.
    val playerView = if (useTextureView) {
        LayoutInflater.from(context).inflate(
            R.layout.onyx_player_texture_view,
            null,
            false
        ) as PlayerView
    } else {
        PlayerView(context)
    }
    return playerView.apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        clipChildren = false
        clipToPadding = false
        findViewById<ViewGroup>(androidx.media3.ui.R.id.exo_content_frame)?.apply {
            clipChildren = false
            clipToPadding = false
        }
        (videoSurfaceView?.parent as? ViewGroup)?.apply {
            clipChildren = false
            clipToPadding = false
        }
        useController = false
        subtitleView?.visibility = View.GONE
        // Permanently locked to RESIZE_MODE_FIT; all 9 aspect ratios & zoom/pan run on one unified GPU graphicsLayer transform.
        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
        setKeepContentOnPlayerReset(false)
        setEnableComposeSurfaceSyncWorkaround(true)
        keepScreenOn = true
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
private fun applyTextureSurfaceColorAndGeometry(
    playerView: PlayerView,
    settings: VideoDisplaySettings,
    viewportW: Float,
    viewportH: Float
) {
    val videoView = playerView.videoSurfaceView as? TextureView ?: return

    val vw = videoView.width.toFloat()
    val vh = videoView.height.toFloat()
    if (vw > 0f && vh > 0f) {
        videoView.pivotX = vw * 0.5f
        videoView.pivotY = vh * 0.5f
    }

    val normalizedRot = ((settings.canvasRotationDeg % 360) + 360) % 360
    val isQuarterTurnRotated = normalizedRot == 90 || normalizedRot == 270
    val rotationFitScale = if (
        isQuarterTurnRotated &&
        vw > 0f && vh > 0f &&
        viewportW > 0f && viewportH > 0f
    ) {
        minOf(viewportW / vh, viewportH / vw).coerceIn(0.1f, 8f)
    } else {
        1f
    }
    val flipSignX = if (settings.mirrorHorizontally) -1f else 1f
    val targetScaleX = rotationFitScale * flipSignX
    val targetScaleY = rotationFitScale
    val targetRotation = normalizedRot.toFloat()
    if (videoView.scaleX != targetScaleX) videoView.scaleX = targetScaleX
    if (videoView.scaleY != targetScaleY) videoView.scaleY = targetScaleY
    if (videoView.rotation != targetRotation) videoView.rotation = targetRotation

    OnyxVideoColorPipeline.applyColorGrading(videoView, settings)
    videoView.invalidate()
}

@androidx.annotation.OptIn(UnstableApi::class)
private fun refreshPausedFrameAfterSurfaceSwitch(
    player: ExoPlayer?,
    playerView: PlayerView?
) {
    if (player == null || playerView == null) return
    val surfaceReady = when (val vs = playerView.videoSurfaceView) {
        is TextureView -> vs.isAvailable
        is SurfaceView -> vs.holder.surface?.isValid == true
        else -> false
    }
    if (!surfaceReady) return
    if (!player.isPlaying &&
        !player.playWhenReady &&
        player.mediaItemCount > 0 &&
        player.playbackState == Player.STATE_READY
    ) {
        val pos = player.currentPosition.coerceAtLeast(0L)
        player.setSeekParameters(SeekParameters.EXACT)
        player.seekTo(pos)
        player.playWhenReady = false
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
private fun forceRelayoutPlayerViewHierarchy(
    playerView: PlayerView,
    videoAspectRatio: Float? = null
) {
    // 1. Keep PlayerView strictly MATCH_PARENT x MATCH_PARENT (never stale pixel bounds)
    val currentLp = playerView.layoutParams
    if (currentLp == null ||
        currentLp.width != ViewGroup.LayoutParams.MATCH_PARENT ||
        currentLp.height != ViewGroup.LayoutParams.MATCH_PARENT
    ) {
        playerView.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    }

    // 2. Keep exo_content_frame (AspectRatioFrameLayout) centered and refresh resizeMode + aspect ratio
    val contentFrame = playerView.findViewById<View>(androidx.media3.ui.R.id.exo_content_frame) as? AspectRatioFrameLayout
    if (contentFrame != null) {
        val frameLp = contentFrame.layoutParams as? android.widget.FrameLayout.LayoutParams
        if (frameLp == null ||
            frameLp.width != ViewGroup.LayoutParams.MATCH_PARENT ||
            frameLp.height != ViewGroup.LayoutParams.MATCH_PARENT ||
            frameLp.gravity != android.view.Gravity.CENTER
        ) {
            contentFrame.layoutParams = android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.Gravity.CENTER
            )
        }
        contentFrame.clipChildren = false
        contentFrame.clipToPadding = false
        contentFrame.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT)
        if (videoAspectRatio != null && videoAspectRatio.isFinite() && videoAspectRatio > 0.05f) {
            contentFrame.setAspectRatio(videoAspectRatio)
        }
    }

    // 3. Re-apply resizeMode on PlayerView and keep videoSurfaceView strictly MATCH_PARENT
    playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
    val surfaceView = playerView.videoSurfaceView
    if (surfaceView != null) {
        val svLp = surfaceView.layoutParams
        if (svLp == null ||
            svLp.width != ViewGroup.LayoutParams.MATCH_PARENT ||
            svLp.height != ViewGroup.LayoutParams.MATCH_PARENT
        ) {
            surfaceView.layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        surfaceView.forceLayout()
        surfaceView.requestLayout()
        surfaceView.invalidate()
    }

    // 4. Invalidate & re-layout the entire PlayerView hierarchy; if laid-out dimensions still lag
    //    behind the Compose AndroidViewHolder parent (OxygenOS / Android 14–16 HWC lag),
    //    explicitly re-measure & re-layout to the parent's exact (width, height).
    contentFrame?.forceLayout()
    contentFrame?.requestLayout()
    contentFrame?.invalidate()

    playerView.forceLayout()
    playerView.requestLayout()
    playerView.invalidate()

    val parentView = playerView.parent as? View
    if (parentView != null && parentView.width > 0 && parentView.height > 0) {
        val parentW = parentView.width
        val parentH = parentView.height
        val sizeMismatch = playerView.width != parentW ||
            playerView.height != parentH ||
            (contentFrame != null && (contentFrame.width > parentW || contentFrame.height > parentH)) ||
            (surfaceView != null && contentFrame != null &&
                (surfaceView.width != contentFrame.width || surfaceView.height != contentFrame.height))
        if (sizeMismatch) {
            playerView.measure(
                View.MeasureSpec.makeMeasureSpec(parentW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(parentH, View.MeasureSpec.EXACTLY)
            )
            playerView.layout(0, 0, parentW, parentH)
        }
    }
}

private class PlayerViewLayoutSignatureRef {
    var hasValue: Boolean = false
    var launchToken: Long = 0L
    var activeUri: android.net.Uri? = null
    var configToken: Triple<Int, Int, Int>? = null
    var viewportTokenW: Int = 0
    var viewportTokenH: Int = 0
    var activeAspectMode: AspectRatioMode? = null
    var activeVideoAspect: Float? = null
    var player: ExoPlayer? = null

    fun updateAndCheckChanged(
        launchToken: Long,
        activeUri: android.net.Uri?,
        configToken: Triple<Int, Int, Int>,
        viewportTokenW: Int,
        viewportTokenH: Int,
        activeAspectMode: AspectRatioMode,
        activeVideoAspect: Float?,
        player: ExoPlayer?
    ): Boolean {
        val changed = !hasValue ||
            this.launchToken != launchToken ||
            this.activeUri != activeUri ||
            this.configToken != configToken ||
            this.viewportTokenW != viewportTokenW ||
            this.viewportTokenH != viewportTokenH ||
            this.activeAspectMode != activeAspectMode ||
            this.activeVideoAspect != activeVideoAspect ||
            this.player !== player
        if (changed) {
            this.hasValue = true
            this.launchToken = launchToken
            this.activeUri = activeUri
            this.configToken = configToken
            this.viewportTokenW = viewportTokenW
            this.viewportTokenH = viewportTokenH
            this.activeAspectMode = activeAspectMode
            this.activeVideoAspect = activeVideoAspect
            this.player = player
        }
        return changed
    }
}

private class SwipeSeekPacingRef(
    var lastHwSeekRealtimeMs: Long = 0L,
    var lastHwTargetMs: Long = 0L,
    var swipeStartRealtimeMs: Long = 0L,
    var isLiveScrubbingActivated: Boolean = false,
    var horizontalSwipeToleranceFraction: Double? = null
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NocturnePlayerScreen(
    viewModel: NocturneViewModel,
    onBackToLibrary: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val parentOnyxTheme = LocalOnyxThemeState.current
    val onyxTheme = remember(parentOnyxTheme) { parentOnyxTheme.asCinemaPlayerTheme() }
    val playerEngine = viewModel.playerEngine

    val exoPlayer by playerEngine.exoPlayerFlow.collectAsState()
    val currentVideo by playerEngine.currentVideo.collectAsState()
    val playlistQueue by playerEngine.playlistQueue.collectAsState()
    val activeDecoder by playerEngine.activeDecoder.collectAsState()
    val isPlaying by playerEngine.isPlaying.collectAsState()
    val isEffectivelyPlaying by playerEngine.isEffectivelyPlaying.collectAsState()
    val durationMs by playerEngine.durationMs.collectAsState()
    val videoWidth by playerEngine.videoWidth.collectAsState()
    val videoHeight by playerEngine.videoHeight.collectAsState()
    val videoUnappliedRotationDegrees by playerEngine.videoUnappliedRotationDegrees.collectAsState()
    val pixelWidthHeightRatio by playerEngine.pixelWidthHeightRatio.collectAsState()
    val playbackSpeed by playerEngine.playbackSpeed.collectAsState()
    val aspectRatioMode by playerEngine.aspectRatioMode.collectAsState()
    val loopMode by playerEngine.loopMode.collectAsState()
    val isShuffleEnabled by playerEngine.isShuffleEnabled.collectAsState()
    val isMuted by playerEngine.isMuted.collectAsState()
    val isAudioTrackDisabled by playerEngine.isAudioTrackDisabled.collectAsState()
    val swAudioPreferred by playerEngine.swAudioPreferred.collectAsState()
    val externalAudioName by playerEngine.externalAudioName.collectAsState()
    val stereoMode by playerEngine.stereoMode.collectAsState()
    val dialogueDrcEnabled by playerEngine.dialogueDrcEnabled.collectAsState()

    val subtitlesEnabled by playerEngine.subtitlesEnabled.collectAsState()
    val externalSubtitleName by playerEngine.externalSubtitleName.collectAsState()
    val subtitleSyncOffsetMs by playerEngine.subtitleSyncOffsetMs.collectAsState()
    val subtitleSpeedMultiplier by playerEngine.subtitleSpeedMultiplier.collectAsState()
    val assHandler by playerEngine.assHandlerFlow.collectAsState()
    val isAssTrackRenderedByLibass by playerEngine.isActiveAssTrackRenderedByLibass.collectAsState()
    val assOverlayRebindGeneration by playerEngine.assOverlayRebindGeneration.collectAsState()

    val rawAudioTracks by playerEngine.audioTracks.collectAsState()
    val rawSubtitleTracks by playerEngine.subtitleTracks.collectAsState()
    val statsForNerdsEnabled by playerEngine.statsForNerdsEnabled.collectAsState()
    val chapters by playerEngine.chapters.collectAsState()

    val localizedContext = remember(context) { OnyxLocaleManager.getLocalizedContext(context) }

    // Point 3.2: Pre-compute & remember Audio Track and Subtitle Track lists outside composition scroll frames
    val audioTracks = remember(rawAudioTracks, localizedContext) {
        rawAudioTracks.mapIndexed { idx, track ->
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
    val subtitleTracks = remember(rawSubtitleTracks, localizedContext) {
        rawSubtitleTracks.mapIndexed { idx, track ->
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

    val abPointAMs by playerEngine.abLoopStartMs.collectAsState()
    val abPointBMs by playerEngine.abLoopEndMs.collectAsState()
    val abLoopVisualState = when {
        abPointAMs == null -> 0
        abPointBMs == null -> 1
        else -> 2
    }
    val sleepTimerRemainingSec by playerEngine.sleepTimerRemainingSec.collectAsState()
    val sleepAtEndOfVideo by playerEngine.sleepAtEndOfVideo.collectAsState()
    val toastMessage by playerEngine.toastMessage.collectAsState()
    val eqBands by playerEngine.eqBands.collectAsState()
    val eqEnabled by playerEngine.eqEnabled.collectAsState()
    val eqPreset by playerEngine.eqPreset.collectAsState()
    val bassBoostStrength by playerEngine.bassBoostStrength.collectAsState()
    val virtualVolume by playerEngine.virtualVolume.collectAsState()
    val isBoostEnabled by playerEngine.isVolumeBoostEnabled.collectAsState()

    val virtualBrightness by viewModel.virtualBrightness.collectAsState()
    val isBackgroundPlay by viewModel.isBackgroundPlayEnabled.collectAsState()
    val isNightMode by viewModel.isNightModeEnabled.collectAsState()
    val pinnedRibbonItems by viewModel.pinnedRibbonItems.collectAsState()
    val hudSlotAssignments by viewModel.hudSlotAssignments.collectAsState()
    val isInAppPipActive by viewModel.isInAppPipActive.collectAsState()
    val subtitleCustomization by viewModel.subtitleCustomization.collectAsState()
    val displaySettings by viewModel.videoDisplaySettings.collectAsState()
    val gestureConfig by viewModel.gestureConfig.collectAsState()
    val currentBookmarks by viewModel.currentVideoBookmarks.collectAsState()
    val globalSettings by viewModel.globalSettings.collectAsState()
    val pendingResumePromptPosMs by playerEngine.pendingResumePromptPositionMs.collectAsState()
    val partialDownloadedTimeMs by playerEngine.partialDownloadedTimeMs.collectAsState()
    val isPlayingFromVault by viewModel.isPlayingFromVault.collectAsState()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsState()
    val isVaultPinConfigured by viewModel.isVaultPinConfigured.collectAsState()
    val playbackSessionId by viewModel.playbackSessionId.collectAsState()
    val playerSessionId by viewModel.playerSessionId.collectAsState()
    var hasUserAdjustedBrightness by remember(playerSessionId) { mutableStateOf(false) }
    val activeLaunchId by viewModel.activeLaunchId.collectAsState()
    val surfaceGeneration by viewModel.surfaceGeneration.collectAsState()
    val hasRenderedFirstFrame by playerEngine.hasRenderedFirstFrame.collectAsState()
    val hasVideoTrack by playerEngine.hasVideoTrack.collectAsState()
    val playbackState by playerEngine.playbackState.collectAsState()
    val playWhenReady by playerEngine.playWhenReady.collectAsState()
    val playbackError by playerEngine.playbackError.collectAsState()
    val playbackErrorMessage by playerEngine.playbackErrorMessage.collectAsState()
    val deviceRefreshRateHz by viewModel.deviceRefreshRateHz.collectAsState()
    val latestRefreshRateHz by rememberUpdatedState(deviceRefreshRateHz)
    val lifecycleOwner = LocalLifecycleOwner.current
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    val playerViewRefState by rememberUpdatedState(playerViewRef)
    var activeVideoSurfaceView by remember { mutableStateOf<SurfaceView?>(null) }
    var isClosingPlayer by remember { mutableStateOf(false) }
    var isComparingOriginalColor by remember(playerSessionId) { mutableStateOf(false) }
    val effectiveDisplaySettings = if (isComparingOriginalColor) {
        displaySettings.withBypassedColorsForCompare()
    } else {
        displaySettings
    }
    val needsTextureEffects =
        displaySettings.hasActiveColorGrading() || displaySettings.hasActiveGeometry()
    var useTextureSurface by remember(playerSessionId) { mutableStateOf(needsTextureEffects) }
    var previousUseTextureSurface by remember(playerSessionId) { mutableStateOf(useTextureSurface) }
    LaunchedEffect(needsTextureEffects, playerSessionId) {
        if (needsTextureEffects && !useTextureSurface) {
            useTextureSurface = true
        }
    }

    val sleepTimerPauseNonce by playerEngine.sleepTimerPauseNonce.collectAsState()
    var allowScreenOffAfterSleep by remember { mutableStateOf(false) }
    var sleepTimerScreenOffJob by remember { mutableStateOf<Job?>(null) }
    var lastHandledSleepPauseNonce by remember { mutableLongStateOf(0L) }
    val sleepScreenOffScope = rememberCoroutineScope()

    LaunchedEffect(sleepTimerPauseNonce) {
        if (sleepTimerPauseNonce > lastHandledSleepPauseNonce) {
            lastHandledSleepPauseNonce = sleepTimerPauseNonce
            sleepTimerScreenOffJob?.cancel()
            allowScreenOffAfterSleep = false
            sleepTimerScreenOffJob = sleepScreenOffScope.launch {
                delay(120_000L)
                val stillPaused = !playerEngine.isPlaying.value && !playerEngine.playWhenReady.value
                val noNewSleepTimer = playerEngine.sleepTimerRemainingSec.value == null &&
                    !playerEngine.sleepAtEndOfVideo.value
                if (stillPaused && noNewSleepTimer) {
                    allowScreenOffAfterSleep = true
                }
            }
        }
    }

    LaunchedEffect(isPlaying, playWhenReady, sleepTimerRemainingSec, sleepAtEndOfVideo, playerSessionId) {
        val activePlayback = isPlaying || playWhenReady
        val newSleepTimerActive = sleepTimerRemainingSec != null || sleepAtEndOfVideo
        if (activePlayback || newSleepTimerActive) {
            sleepTimerScreenOffJob?.cancel()
            sleepTimerScreenOffJob = null
            if (allowScreenOffAfterSleep) {
                allowScreenOffAfterSleep = false
            }
        }
    }

    LaunchedEffect(allowScreenOffAfterSleep, playerViewRef) {
        val activity = context as? Activity
        if (allowScreenOffAfterSleep) {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            playerViewRef?.keepScreenOn = false
        } else {
            playerViewRef?.keepScreenOn = true
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            sleepTimerScreenOffJob?.cancel()
            sleepTimerScreenOffJob = null
            allowScreenOffAfterSleep = false
            (context as? Activity)?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            playerViewRefState?.keepScreenOn = true
        }
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Spec 9: Automatically apply orientation-specific aspect ratio when opening or rotating the player
    LaunchedEffect(isLandscape) {
        playerEngine.applyOrientationAspectRatio(isLandscape)
    }

    var isHudVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showLockedPadlock by remember { mutableStateOf(false) }
    var isRibbonExpanded by remember { mutableStateOf(false) }
    var isHudCustomizeMode by remember { mutableStateOf(false) }
    var selectedEmptySlot by remember { mutableStateOf<HudSlotPosition?>(null) }
    var draftHudSlots by remember(hudSlotAssignments, isHudCustomizeMode) {
        mutableStateOf(hudSlotAssignments)
    }
    var draftRibbonOrder by remember(pinnedRibbonItems, hudSlotAssignments, isHudCustomizeMode) {
        mutableStateOf(normalizeRibbonOrder(pinnedRibbonItems, hudSlotAssignments))
    }
    var showAbControls by remember { mutableStateOf(false) }
    var activeModal by remember { mutableStateOf(ActivePlayerModal.NONE) }
    var activeRightDrawer by remember { mutableStateOf(ActiveRightDrawer.NONE) }
    var showNetworkStreamDialog by remember { mutableStateOf(false) }
    var lastBackPressTimeMs by remember { mutableLongStateOf(0L) }
    var showBackExitPrompt by remember { mutableStateOf(false) }
    var backExitPromptJob by remember { mutableStateOf<Job?>(null) }
    var lastHudHiddenTimeMs by remember { mutableLongStateOf(0L) }
    // Point 4.1: Track lastOverlayDismissRealtimeMs to enforce 350ms double-tap cooldown after closing any menu
    var lastOverlayDismissRealtimeMs by remember { mutableLongStateOf(0L) }
    val vmSystemPipMode by viewModel.isSystemPipMode.collectAsState()
    val isCustomPopupActive by viewModel.isCustomPopupActive.collectAsState()
    var isSystemPipMode by remember { mutableStateOf(vmSystemPipMode) }
    LaunchedEffect(vmSystemPipMode) {
        if (isSystemPipMode != vmSystemPipMode) {
            isSystemPipMode = vmSystemPipMode
            if (vmSystemPipMode) {
                isHudVisible = false
                activeRightDrawer = ActiveRightDrawer.NONE
            }
        }
    }
    var isSpeedHoldPillVisible by remember { mutableStateOf(false) }

    val isAudioMenuOpen = activeRightDrawer == ActiveRightDrawer.AUDIO_TRACK
    val isSubtitleMenuOpen = activeRightDrawer == ActiveRightDrawer.SUBTITLE
    val isToolsMenuOpen = activeRightDrawer != ActiveRightDrawer.NONE &&
        activeRightDrawer != ActiveRightDrawer.AUDIO_TRACK &&
        activeRightDrawer != ActiveRightDrawer.SUBTITLE
    val isAnyOverlayMenuOpen = activeRightDrawer != ActiveRightDrawer.NONE ||
        activeModal != ActivePlayerModal.NONE ||
        showNetworkStreamDialog

    LaunchedEffect(isAnyOverlayMenuOpen) {
        playerEngine.setOverlayMenuOpen(isAnyOverlayMenuOpen)
    }

    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var zoomOffsetX by remember { mutableFloatStateOf(0f) }
    var zoomOffsetY by remember { mutableFloatStateOf(0f) }
    var aspectRatioPillText by remember { mutableStateOf<String?>(null) }
    var aspectRatioPillToken by remember { mutableIntStateOf(0) }
    var suppressNextAspectModeReset by remember { mutableStateOf(false) }

    val onUserSwitchedAspectRatio: (AspectRatioMode) -> Unit = { nextMode ->
        zoomScale = 1.0f
        zoomOffsetX = 0f
        zoomOffsetY = 0f
        aspectRatioPillText = nextMode.toHudPillLabel(localizedContext)
        aspectRatioPillToken += 1
    }

    LaunchedEffect(aspectRatioPillToken) {
        if (aspectRatioPillToken > 0 && aspectRatioPillText != null) {
            delay(1_200L)
            aspectRatioPillText = null
        }
    }

    var lastAspectModeForZoomReset by remember { mutableStateOf(aspectRatioMode) }
    LaunchedEffect(aspectRatioMode) {
        val changed = aspectRatioMode != lastAspectModeForZoomReset
        lastAspectModeForZoomReset = aspectRatioMode
        if (!changed) return@LaunchedEffect
        if (suppressNextAspectModeReset) {
            suppressNextAspectModeReset = false
        } else {
            zoomScale = 1.0f
            zoomOffsetX = 0f
            zoomOffsetY = 0f
        }
    }

    LaunchedEffect(gestureConfig.pinchZoomEnabled, gestureConfig.pinchZoomAndPanEnabled) {
        if (!gestureConfig.pinchZoomEnabled) {
            zoomScale = 1.0f
            zoomOffsetX = 0f
            zoomOffsetY = 0f
        } else if (!gestureConfig.pinchZoomAndPanEnabled) {
            zoomOffsetX = 0f
            zoomOffsetY = 0f
        }
    }

    // Point 1A & 1B: Dedicated @Stable TimelineClockState — NEVER read timelineClock.positionMs inside NocturnePlayerScreen!
    val uiScope = rememberCoroutineScope()
    val timelineClock = remember {
        val initialKnownPosMs = (
            exoPlayer?.currentPosition?.takeIf { it > 0L }
                ?: playerEngine.currentPositionMs.value.takeIf { it > 0L }
                ?: currentVideo?.lastPositionMs?.takeIf { it > 0L }
                ?: 0L
            ).coerceAtLeast(0L)
        TimelineClockState(
            initialPositionMs = initialKnownPosMs,
            initialDurationMs = durationMs.coerceAtLeast(1L)
        )
    }
    var isSeekBarScrubbing by remember { mutableStateOf(false) }
    var isHorizontalSwipeSeeking by remember { mutableStateOf(false) }
    val isAnyScrubbing = isSeekBarScrubbing || isHorizontalSwipeSeeking
    var isTouchingSeekbar by remember { mutableStateOf(false) }
    var frozenPlayStateDuringScrub by remember { mutableStateOf(false) }
    var sliderWidthPx by remember { mutableIntStateOf(0) }
    var sliderBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    var dragStartPosMs by remember { mutableLongStateOf(0L) }
    var controlsInteractionNonce by remember { mutableIntStateOf(0) }
    val displayedIsPlaying = when {
        isAnyScrubbing -> frozenPlayStateDuringScrub
        exoPlayer != null -> !Util.shouldShowPlayButton(exoPlayer!!)
        else -> isEffectivelyPlaying
    }
    val scrubPreviewPositionMsState = remember { mutableLongStateOf(0L) }
    val calibrationOffsetMs = (globalSettings.calibratePlaybackPositionSec * 1000f).roundToInt().toLong()

    val seekBarToleranceFraction: Double? = remember(globalSettings.fastKeyframeScrubbing) {
        resolveScrubFractionalSeekTolerance(globalSettings.fastKeyframeScrubbing)
    }

    // Safety cleanup: always disable scrubbing mode and clear tolerance on backgrounding or screen dispose
    DisposableEffect(exoPlayer, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                if (isSeekBarScrubbing || isHorizontalSwipeSeeking) {
                    playerEngine.stopScrubbing(scrubPreviewPositionMsState.longValue, canceled = true)
                } else {
                    playerEngine.disableScrubbingMode()
                }
                isSeekBarScrubbing = false
                isHorizontalSwipeSeeking = false
                isTouchingSeekbar = false
                playerEngine.setScrubbingToleranceFraction(null)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (isSeekBarScrubbing || isHorizontalSwipeSeeking) {
                playerEngine.stopScrubbing(scrubPreviewPositionMsState.longValue, canceled = true)
            } else {
                playerEngine.disableScrubbingMode()
            }
            isSeekBarScrubbing = false
            isHorizontalSwipeSeeking = false
            isTouchingSeekbar = false
            playerEngine.setScrubbingToleranceFraction(null)
        }
    }

    // Ensure Media3's internal shutter never stays stuck opaque black across clip switches
    LaunchedEffect(
        hasRenderedFirstFrame,
        playbackState,
        hasVideoTrack,
        videoWidth,
        videoHeight,
        currentVideo?.uri,
        playerViewRef
    ) {
        val pv = playerViewRef ?: return@LaunchedEffect
        pv.setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
        val readyWithVideo = playbackState == Player.STATE_READY &&
            hasVideoTrack &&
            videoWidth > 0 &&
            videoHeight > 0
        if (hasRenderedFirstFrame || readyWithVideo) {
            pv.findViewById<View>(androidx.media3.ui.R.id.exo_shutter)?.visibility = View.INVISIBLE
        }
    }

    val lockTimelineSeek: (Long) -> Unit = { rawTarget ->
        val safeMax = maxOf(durationMs, timelineClock.durationMs, 1L)
        val clamped = playerEngine.resolveEffectiveSeekTargetMs(rawTarget.coerceIn(0L, safeMax))
        scrubPreviewPositionMsState.longValue = clamped
        timelineClock.positionMs = clamped
        timelineClock.pendingSeekTargetMs = clamped
        timelineClock.seekLockUntilRealtimeMs = android.os.SystemClock.elapsedRealtime() + 500L
    }

    // 1. SeekBar Slider Scrubbing Pipeline: Full-Screen Native Media3 Live Scrubbing
    val seekBarLastHwDispatchRef = remember { java.util.concurrent.atomic.AtomicLong(0L) }
    val seekBarPendingTargetRef = remember { java.util.concurrent.atomic.AtomicLong(-1L) }
    val seekBarTrailingJobRef = remember { arrayOfNulls<kotlinx.coroutines.Job>(1) }
    val handleSeekBarScrubStart: (Long) -> Unit = { startMs ->
        seekBarTrailingJobRef[0]?.cancel()
        seekBarTrailingJobRef[0] = null
        seekBarPendingTargetRef.set(-1L)
        val resolvedStartMs = playerEngine.resolveEffectiveSeekTargetMs(startMs)
        val livePlayer = playerEngine.exoPlayerFlow.value
        val preDragPosMs = (livePlayer?.currentPosition?.takeIf { it >= 0L }
            ?: timelineClock.positionMs).coerceAtLeast(0L)
        dragStartPosMs = preDragPosMs
        frozenPlayStateDuringScrub = livePlayer?.let { !Util.shouldShowPlayButton(it) } ?: isEffectivelyPlaying
        isHorizontalSwipeSeeking = false
        isSeekBarScrubbing = true
        isHudVisible = true
        scrubPreviewPositionMsState.longValue = resolvedStartMs
        seekBarLastHwDispatchRef.set(android.os.SystemClock.elapsedRealtime())
        playerEngine.startScrubbing(
            positionMs = resolvedStartMs,
            fractionalTolerance = seekBarToleranceFraction
        )
    }
    val handleSeekBarScrubMove: (Long, Boolean) -> Unit = { targetMs, shouldDispatchSeek ->
        val resolvedTargetMs = playerEngine.resolveEffectiveSeekTargetMs(targetMs)
        if (!isSeekBarScrubbing) {
            isSeekBarScrubbing = true
        }
        scrubPreviewPositionMsState.longValue = resolvedTargetMs
        if (shouldDispatchSeek) {
            val isLiveScrub = playerEngine.exoPlayerFlow.value?.isScrubbingModeEnabled == true
            val minIntervalMs = if (isLiveScrub) 16L else 45L
            val nowMs = android.os.SystemClock.elapsedRealtime()
            val elapsedMs = nowMs - seekBarLastHwDispatchRef.get()
            if (elapsedMs >= minIntervalMs) {
                seekBarTrailingJobRef[0]?.cancel()
                seekBarTrailingJobRef[0] = null
                seekBarPendingTargetRef.set(-1L)
                seekBarLastHwDispatchRef.set(nowMs)
                playerEngine.updateScrubbing(resolvedTargetMs)
            } else if (isLiveScrub) {
                seekBarPendingTargetRef.set(resolvedTargetMs)
                if (seekBarTrailingJobRef[0]?.isActive != true) {
                    val waitMs = (minIntervalMs - elapsedMs).coerceAtLeast(1L)
                    seekBarTrailingJobRef[0] = uiScope.launch {
                        delay(waitMs)
                        val pending = seekBarPendingTargetRef.getAndSet(-1L)
                        if (pending >= 0L && isSeekBarScrubbing) {
                            seekBarLastHwDispatchRef.set(android.os.SystemClock.elapsedRealtime())
                            playerEngine.updateScrubbing(pending)
                        }
                    }
                }
            }
        }
    }
    val handleSeekBarScrubEnd: (Long, Boolean) -> Unit = { finalMs, canceled ->
        seekBarTrailingJobRef[0]?.cancel()
        seekBarTrailingJobRef[0] = null
        seekBarPendingTargetRef.set(-1L)
        val wasScrubbing = isSeekBarScrubbing
        val engineScrubbing = playerEngine.exoPlayerFlow.value?.isScrubbingModeEnabled == true
        isSeekBarScrubbing = false
        isTouchingSeekbar = false
        if (wasScrubbing) {
            val rawSafeMax = maxOf(durationMs, timelineClock.durationMs, 1L)
            val safeMax = if (rawSafeMax > 1_000L) (rawSafeMax - 250L).coerceAtLeast(0L) else rawSafeMax
            val commitMs = playerEngine.resolveEffectiveSeekTargetMs(finalMs.coerceIn(0L, safeMax))
            if (!canceled) {
                lockTimelineSeek(commitMs)
            } else {
                timelineClock.pendingSeekTargetMs = -1L
                timelineClock.seekLockUntilRealtimeMs = 0L
                timelineClock.positionMs = dragStartPosMs
            }
            playerEngine.stopScrubbing(
                positionMs = commitMs,
                canceled = canceled,
                exactFinalSeek = false
            )
        } else if (engineScrubbing) {
            playerEngine.disableScrubbingMode()
        }
        controlsInteractionNonce++
    }

    // 2. Horizontal Screen Swipe Pipeline: Live Media3 ScrubbingMode preview during drag
    // (120Hz–144Hz HUD pill + 16ms live frame pacing + trailing-update flush + clean stopScrubbing).
    val swipePacingRef = remember { SwipeSeekPacingRef() }
    val swipePendingTargetRef = remember { java.util.concurrent.atomic.AtomicLong(-1L) }
    val swipeTrailingJobRef = remember { arrayOfNulls<kotlinx.coroutines.Job>(1) }
    val handleHorizontalSwipeScrubStart: (Long, Float) -> Unit = { initialPos, _ ->
        swipeTrailingJobRef[0]?.cancel()
        swipeTrailingJobRef[0] = null
        swipePendingTargetRef.set(-1L)
        val resolvedInitialPos = playerEngine.resolveEffectiveSeekTargetMs(initialPos.coerceAtLeast(0L))
        dragStartPosMs = resolvedInitialPos
        frozenPlayStateDuringScrub = playerEngine.exoPlayerFlow.value?.let { !Util.shouldShowPlayButton(it) }
            ?: isEffectivelyPlaying
        isSeekBarScrubbing = false
        isHorizontalSwipeSeeking = true
        scrubPreviewPositionMsState.longValue = resolvedInitialPos
        val nowMs = android.os.SystemClock.elapsedRealtime()
        swipePacingRef.swipeStartRealtimeMs = nowMs
        swipePacingRef.isLiveScrubbingActivated = true
        swipePacingRef.lastHwSeekRealtimeMs = nowMs
        swipePacingRef.lastHwTargetMs = resolvedInitialPos
        val horizontalSwipeToleranceFraction: Double? =
            resolveScrubFractionalSeekTolerance(globalSettings.fastKeyframeScrubbing)
        playerEngine.startScrubbing(
            positionMs = resolvedInitialPos,
            fractionalTolerance = horizontalSwipeToleranceFraction
        )
    }
    val handleHorizontalSwipeScrubMove: (Long, Boolean) -> Unit = { targetPos, _ ->
        val resolvedTargetPos = playerEngine.resolveEffectiveSeekTargetMs(targetPos)
        if (!isHorizontalSwipeSeeking) {
            isHorizontalSwipeSeeking = true
        }
        scrubPreviewPositionMsState.longValue = resolvedTargetPos
        val isLiveScrub = playerEngine.exoPlayerFlow.value?.isScrubbingModeEnabled == true
        val nowMs = android.os.SystemClock.elapsedRealtime()
        val elapsedMs = nowMs - swipePacingRef.lastHwSeekRealtimeMs
        if (isLiveScrub) {
            if (elapsedMs >= 16L) {
                swipeTrailingJobRef[0]?.cancel()
                swipeTrailingJobRef[0] = null
                swipePendingTargetRef.set(-1L)
                swipePacingRef.lastHwSeekRealtimeMs = nowMs
                swipePacingRef.lastHwTargetMs = resolvedTargetPos
                playerEngine.updateScrubbing(resolvedTargetPos)
            } else {
                swipePendingTargetRef.set(resolvedTargetPos)
                if (swipeTrailingJobRef[0]?.isActive != true) {
                    val waitMs = (16L - elapsedMs).coerceAtLeast(1L)
                    swipeTrailingJobRef[0] = uiScope.launch {
                        delay(waitMs)
                        val pending = swipePendingTargetRef.getAndSet(-1L)
                        if (pending >= 0L && isHorizontalSwipeSeeking) {
                            swipePacingRef.lastHwSeekRealtimeMs = android.os.SystemClock.elapsedRealtime()
                            swipePacingRef.lastHwTargetMs = pending
                            playerEngine.updateScrubbing(pending)
                        }
                    }
                }
            }
        } else if (elapsedMs >= 45L &&
            kotlin.math.abs(resolvedTargetPos - swipePacingRef.lastHwTargetMs) >= 200L
        ) {
            swipePacingRef.lastHwSeekRealtimeMs = nowMs
            swipePacingRef.lastHwTargetMs = resolvedTargetPos
            playerEngine.updateScrubbing(resolvedTargetPos)
        }
    }
    val handleHorizontalSwipeScrubEnd: (Long, Boolean) -> Unit = { finalPos, canceled ->
        swipeTrailingJobRef[0]?.cancel()
        swipeTrailingJobRef[0] = null
        swipePendingTargetRef.set(-1L)
        val wasSwiping = isHorizontalSwipeSeeking
        swipePacingRef.isLiveScrubbingActivated = false
        val engineScrubbing = playerEngine.exoPlayerFlow.value?.isScrubbingModeEnabled == true
        isHorizontalSwipeSeeking = false
        if (wasSwiping) {
            val rawSafeMax = maxOf(durationMs, timelineClock.durationMs, 1L)
            val safeMax = if (rawSafeMax > 1_000L) (rawSafeMax - 250L).coerceAtLeast(0L) else rawSafeMax
            val resolvedFinal = playerEngine.resolveEffectiveSeekTargetMs(finalPos.coerceIn(0L, safeMax))
            if (!canceled) {
                lockTimelineSeek(resolvedFinal)
            } else {
                timelineClock.pendingSeekTargetMs = -1L
                timelineClock.seekLockUntilRealtimeMs = 0L
                timelineClock.positionMs = dragStartPosMs
            }
            playerEngine.stopScrubbing(
                positionMs = resolvedFinal,
                canceled = canceled,
                exactFinalSeek = !globalSettings.fastKeyframeScrubbing
            )
        } else if (engineScrubbing) {
            playerEngine.disableScrubbingMode()
        }
        controlsInteractionNonce++
    }

    LaunchedEffect(durationMs) {
        if (durationMs > 0L) {
            timelineClock.durationMs = durationMs.coerceAtLeast(1L)
        }
    }

    // Immediately commit any staged video prepare or load media without blocking on Lifecycle.State.RESUMED
    LaunchedEffect(currentVideo?.uri, activeLaunchId, playerSessionId, playbackSessionId) {
        timelineClock.pendingSeekTargetMs = -1L
        timelineClock.seekLockUntilRealtimeMs = 0L
        activeRightDrawer = ActiveRightDrawer.NONE
        activeModal = ActivePlayerModal.NONE
        showAbControls = false
        val activeVid = currentVideo
        if (activeVid != null) {
            val needsDeferredPrepare = playerEngine.hasStagedVideoLaunchFor(activeVid.uri) ||
                !playerEngine.hasLoadedMediaItem()
            if (needsDeferredPrepare) {
                val committedStaged = playerEngine.commitStagedVideoPrepare(activeVid.uri)
                if (!committedStaged && !playerEngine.hasLoadedMediaItem()) {
                    playerEngine.loadAndPlayVideo(
                        video = activeVid,
                        queue = playlistQueue.ifEmpty { viewModel.resolveScopedPlaylistForVideo(activeVid) }
                    )
                }
            }
            val livePlayer = playerEngine.exoPlayerFlow.value
            val pv = playerViewRefState
            if (livePlayer != null && pv != null) {
                if (pv.player !== livePlayer) {
                    pv.player = livePlayer
                }
                pv.onResume()
            }
        }
        val pos = (exoPlayer?.currentPosition?.takeIf { it > 0L }
            ?: playerEngine.currentPositionMs.value).coerceAtLeast(0L)
        timelineClock.positionMs = pos
        val dur = (exoPlayer?.duration?.takeIf { it > 0L } ?: durationMs).coerceAtLeast(1L)
        timelineClock.durationMs = dur
        val restoredZoom = if (gestureConfig.pinchZoomEnabled && activeVid != null) {
            viewModel.resolveInitialManualZoomScale(
                uriString = activeVid.uri.toString(),
                isVaultVideo = isPlayingFromVault
            )
        } else {
            1.0f
        }
        zoomScale = restoredZoom.coerceIn(0.25f, 8.0f)
        zoomOffsetX = 0f
        zoomOffsetY = 0f
    }

    val isAspectRatioSheetOpen = false
    val isSpeedSheetOpen = activeModal == ActivePlayerModal.PLAYBACK_SPEED
    val shouldPollTimeline = isPlaying &&
        isHudVisible &&
        !isLocked &&
        !isSystemPipMode &&
        !isInAppPipActive &&
        !isAnyScrubbing &&
        !isAudioMenuOpen &&
        !isSubtitleMenuOpen &&
        !isToolsMenuOpen &&
        !isAspectRatioSheetOpen &&
        !isSpeedSheetOpen &&
        activeRightDrawer == ActiveRightDrawer.NONE

    // Instant one-shot timeline sync whenever HUD wakes up (covers paused/idle HUD-hidden transitions)
    LaunchedEffect(isHudVisible, exoPlayer) {
        val player = exoPlayer
        if (isHudVisible && player != null && !isAnyScrubbing) {
            val now = android.os.SystemClock.elapsedRealtime()
            if (timelineClock.pendingSeekTargetMs < 0L || now >= timelineClock.seekLockUntilRealtimeMs) {
                timelineClock.positionMs = player.currentPosition.coerceAtLeast(0L)
            }
            val liveDur = player.duration
            if (liveDur > 0L) {
                timelineClock.durationMs = liveDur.coerceAtLeast(1L)
            }
        }
    }

    LaunchedEffect(exoPlayer, shouldPollTimeline) {
        val player = exoPlayer
        if (!shouldPollTimeline || player == null) return@LaunchedEffect
        while (isActive) {
            val realPos = player.currentPosition.coerceAtLeast(0L)
            val now = android.os.SystemClock.elapsedRealtime()
            val pending = timelineClock.pendingSeekTargetMs
            if (pending >= 0L && now < timelineClock.seekLockUntilRealtimeMs) {
                if (kotlin.math.abs(realPos - pending) <= 1_500L) {
                    timelineClock.pendingSeekTargetMs = -1L
                    timelineClock.positionMs = realPos
                } else {
                    timelineClock.positionMs = pending
                }
            } else {
                timelineClock.pendingSeekTargetMs = -1L
                timelineClock.positionMs = realPos
            }
            val liveDur = player.duration
            if (liveDur > 0L) {
                timelineClock.durationMs = liveDur.coerceAtLeast(1L)
            }
            delay(adaptiveTimelinePollIntervalMs(latestRefreshRateHz))
        }
    }

    // Section 5.4: Top-level floating drag icon state in root Box
    var activeDraggedHudItem by remember { mutableStateOf<QuickActionItem?>(null) }
    var activeDragFingerRootOffset by remember { mutableStateOf(Offset.Zero) }

    // Section 4.1: 120ms white camera-shutter flash state for real frame capture
    var showScreenshotFlash by remember { mutableStateOf(false) }

    // Points 1 & 2: Exact live viewport size and timeline track center from bottom
    var viewportWidthPx by remember { mutableIntStateOf(0) }
    var viewportHeightPx by remember { mutableIntStateOf(0) }
    var videoViewportWidthPx by remember { mutableIntStateOf(0) }
    var videoViewportHeightPx by remember { mutableIntStateOf(0) }
    var rootHeightPx by remember { mutableIntStateOf(0) }
    var topHudColumnCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var ribbonDiscRowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var cachedRibbonDiscBottomYPx by remember(
        isLandscape,
        globalSettings.playerControlsTheme,
        displaySettings.showQuickShortcutsRibbon
    ) { mutableFloatStateOf(0f) }
    var portraitTopControlsHeightPx by remember { mutableFloatStateOf(0f) }
    var landscapeTopControlsHeightPx by remember { mutableFloatStateOf(0f) }
    var cachedTopControlsHeightPx by remember { mutableFloatStateOf(0f) }
    var bottomHudColumnCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var portraitSliderTrackCenterFromBottomPx by remember { mutableFloatStateOf(0f) }
    var landscapeSliderTrackCenterFromBottomPx by remember { mutableFloatStateOf(0f) }
    var sliderTrackCenterFromBottomPx by remember { mutableFloatStateOf(0f) }

    val updateCachedRibbonDiscBottom: () -> Unit = {
        val topCoords = topHudColumnCoords?.takeIf { it.isAttached }
        val discCoords = ribbonDiscRowCoords?.takeIf { it.isAttached }
        if (topCoords != null && discCoords != null && discCoords.size.height > 0) {
            val settledBottomY =
                (discCoords.positionInRoot().y + discCoords.size.height.toFloat()) - topCoords.positionInRoot().y
            if (settledBottomY > 0f && kotlin.math.abs(settledBottomY - cachedRibbonDiscBottomYPx) > 0.5f) {
                cachedRibbonDiscBottomYPx = settledBottomY
            }
        }
    }

    // Section 4.2: Track manual rotation override so defaultOrientation LaunchedEffect never overwrites user tap
    var hasManualOrientationOverride by remember(currentVideo?.uri, activeLaunchId) { mutableStateOf(false) }

    // Section 7: Synchronize player volume with device's actual AudioManager.STREAM_MUSIC volume when player opens
    LaunchedEffect(Unit) {
        playerEngine.syncWithSystemVolume(forceEvenIfBoosted = false)
    }

    // Section 2 & Point 6: Persist active session & pause cleanly on backgrounding; restore exact paused frame on return
    // Also cleanly handle warm onNewIntent launches without overwriting the new launch's active playback!
    val isBackgroundPlayState by rememberUpdatedState(isBackgroundPlay)
    val isPlayingFromVaultState by rememberUpdatedState(isPlayingFromVault)
    val isInAppPipState by rememberUpdatedState(isInAppPipActive)
    val isSystemPipState by rememberUpdatedState(isSystemPipMode)
    val isCustomPopupState by rememberUpdatedState(isCustomPopupActive)
    val globalSettingsState by rememberUpdatedState(globalSettings)
    val currentVideoState by rememberUpdatedState(currentVideo)
    val exoPlayerState by rememberUpdatedState(exoPlayer)
    val activeLaunchIdState by rememberUpdatedState(activeLaunchId)

    LaunchedEffect(
        exoPlayer,
        currentVideo?.uri,
        activeLaunchId,
        playerSessionId,
        surfaceGeneration,
        playerViewRef
    ) {
        val pv = playerViewRef
        val player = exoPlayer
        if (pv != null && player != null && pv.player !== player) {
            val oldPlayer = pv.player as? ExoPlayer
            val sv = pv.videoSurfaceView as? SurfaceView
            val tv = pv.videoSurfaceView as? TextureView
            if (oldPlayer != null) {
                if (sv != null) {
                    runCatching { oldPlayer.clearVideoSurfaceView(sv) }
                } else if (tv != null) {
                    runCatching { oldPlayer.clearVideoTextureView(tv) }
                }
                pv.player = null
            }
            pv.player = player
            if (sv != null) {
                playerEngine.registerBoundSurfaceView(sv)
            }
            pv.onResume()
        }
    }

    var isBrightnessGestureActive by remember { mutableStateOf(false) }
    var activeVirtualBrightness by remember(playerSessionId) {
        mutableFloatStateOf(virtualBrightness.coerceIn(0f, 1.0f))
    }
    LaunchedEffect(virtualBrightness) {
        if (!isBrightnessGestureActive) {
            activeVirtualBrightness = virtualBrightness.coerceIn(0f, 1.0f)
        }
    }

    // Native Window brightness controller (strictly 0%..100%)
    val applyBrightnessState: (rawPercent: Float) -> Unit = { rawPercent ->
        val activity = context as? Activity
        val effectivePercent = rawPercent.coerceIn(0f, 100f)

        val shouldOverrideWindow =
            viewModel.globalSettings.value.rememberState.screenBrightness || hasUserAdjustedBrightness
        val windowBrightness = if (!shouldOverrideWindow) {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        } else {
            (effectivePercent / 100f).coerceIn(0.01f, 1.0f)
        }

        if (activity != null) {
            val lp = activity.window.attributes
            if (lp.screenBrightness != windowBrightness) {
                lp.screenBrightness = windowBrightness
                activity.window.attributes = lp
            }
        }
    }
    val applyBrightnessStateRef by rememberUpdatedState(applyBrightnessState)

    val windowInfo = LocalWindowInfo.current
    LaunchedEffect(windowInfo.isWindowFocused) {
        if (windowInfo.isWindowFocused) {
            applyBrightnessStateRef(activeVirtualBrightness * 100f)
        }
    }

    val currentOrientation = LocalConfiguration.current.orientation
    LaunchedEffect(
        activeVirtualBrightness,
        currentVideo?.uri,
        currentOrientation,
        globalSettings.rememberState.screenBrightness,
        hasUserAdjustedBrightness
    ) {
        applyBrightnessStateRef(activeVirtualBrightness.coerceIn(0f, 1.0f) * 100f)
    }

    // Re-apply active brightness state whenever SurfaceView creates/recreates its SurfaceControl
    // (screen rotation, Quick Settings return, or SurfaceView regeneration)
    DisposableEffect(activeVideoSurfaceView) {
        val sv = activeVideoSurfaceView
        if (sv == null) {
            onDispose { }
        } else {
            val callback = object : android.view.SurfaceHolder.Callback {
                override fun surfaceCreated(holder: android.view.SurfaceHolder) {
                    applyBrightnessStateRef(activeVirtualBrightness * 100f)
                }

                override fun surfaceChanged(
                    holder: android.view.SurfaceHolder,
                    format: Int,
                    width: Int,
                    height: Int
                ) {
                    applyBrightnessStateRef(activeVirtualBrightness * 100f)
                }

                override fun surfaceDestroyed(holder: android.view.SurfaceHolder) {}
            }
            sv.holder.addCallback(callback)
            onDispose {
                runCatching { sv.holder.removeCallback(callback) }
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        var backgroundedLaunchId = 0L
        var wasBackgroundedSinceLastResume = false
        val observer = LifecycleEventObserver { _, event ->
            val activity = context as? Activity
            val inSystemPipNow = isSystemPipState ||
                com.example.player.OnyxSystemPipController.isPendingPipEntry ||
                com.example.player.OnyxPipSessionHolder.isPipSessionActive ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity?.isInPictureInPictureMode == true)
            val inCustomPopupNow = isCustomPopupState ||
                com.example.player.OnyxFloatingPopupManager.isShowing
            val inPip = inSystemPipNow || inCustomPopupNow || isInAppPipState

            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    wasBackgroundedSinceLastResume = true
                    backgroundedLaunchId = viewModel.activeLaunchId.value
                    val activeExo = exoPlayerState
                    val exoPos = activeExo?.currentPosition?.takeIf { it > 0L }
                    val exactPos = (exoPos ?: timelineClock.positionMs).coerceAtLeast(0L)
                    viewModel.persistActivePlayerSessionOnBackground(exactPos)

                    val allowBackgroundContinue = !isPlayingFromVaultState && (
                        isBackgroundPlayState ||
                            playerEngine.isMusicOnlyMode.value ||
                            globalSettingsState.backgroundPipBehavior ==
                            com.example.model.BackgroundPipBehavior.BACKGROUND_AUDIO
                        )
                    if (!allowBackgroundContinue && !inPip) {
                        if (event == Lifecycle.Event.ON_PAUSE) {
                            playerViewRefState?.onPause()
                        }
                        activeExo?.let { player ->
                            player.playWhenReady = false
                            player.pause()
                        }
                        playerEngine.enforceBackgroundPauseIfRequired(
                            isBackgroundPlayEnabled = false,
                            isInPipMode = false
                        )
                        com.example.player.OnyxMediaSessionBridge.stopSessionService(
                            context = context,
                            owner = playerEngine,
                            clearActivePlayer = false
                        )
                    } else if (allowBackgroundContinue && !inPip && event == Lifecycle.Event.ON_PAUSE) {
                        val isActivePlayback = activeExo?.isPlaying == true || activeExo?.playWhenReady == true
                        if (isBackgroundPlayState || playerEngine.isMusicOnlyMode.value || isActivePlayback) {
                            com.example.player.OnyxMediaSessionBridge.ensureServiceConnected(context)
                        } else {
                            com.example.player.OnyxMediaSessionBridge.stopSessionService(
                                context = context,
                                owner = playerEngine,
                                clearActivePlayer = false
                            )
                        }
                    }
                }
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> {
                    val win = activity?.window
                    if (win != null && !inPip && !view.isInEditMode) {
                        WindowCompat.getInsetsController(win, view).apply {
                            systemBarsBehavior =
                                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                            hide(WindowInsetsCompat.Type.systemBars())
                        }
                    }
                    // Let Media3 PlayerView manage surface attachment via player = exoPlayer & onResume()
                    val pv = playerViewRefState
                    val activeExo = playerEngine.exoPlayerFlow.value ?: exoPlayerState
                    val surfaceView = activeVideoSurfaceView ?: (pv?.videoSurfaceView as? SurfaceView)
                    if (activeExo != null && playerEngine.hasLoadedMediaItem() && event == Lifecycle.Event.ON_RESUME) {
                        com.example.player.OnyxPlayerCoordinator.registerActivePlayer(owner = playerEngine) {
                            playerEngine.releaseForCoordinatorHandoff()
                        }
                    }

                    val activeVid = currentVideoState
                    val isExternalSession = viewModel.isExternalIntentSession.value ||
                        activeVid?.isExternalIntent == true
                    val hasStagedLaunch = activeVid != null && playerEngine.hasStagedVideoLaunchFor(activeVid.uri)
                    val playerNeedsRecovery = activeExo == null ||
                        activeExo.playbackState == Player.STATE_IDLE ||
                        activeExo.playerError != null

                    val liveLaunchId = viewModel.activeLaunchId.value
                    val sameSessionAsBackgrounded =
                        backgroundedLaunchId != 0L && backgroundedLaunchId == liveLaunchId

                    if (activeVid != null && !hasStagedLaunch) {
                        if (!isExternalSession && (playerNeedsRecovery || sameSessionAsBackgrounded || wasBackgroundedSinceLastResume)) {
                            val savedExactPos = viewModel.getRestorableActivePositionMs(
                                video = activeVid,
                                fallbackClockPosMs = timelineClock.positionMs
                            )
                            playerEngine.ensureForegroundExactFrameRestored(
                                video = activeVid,
                                savedExactPosMs = savedExactPos,
                                surfaceView = surfaceView
                            )
                            val restoredExo = playerEngine.exoPlayerFlow.value
                            val livePosAfterRestore = restoredExo?.currentPosition?.takeIf { it > 0L } ?: savedExactPos
                            if (livePosAfterRestore > 0L || timelineClock.positionMs == 0L) {
                                timelineClock.positionMs = livePosAfterRestore
                            }
                            if (pv != null && restoredExo != null) {
                                if (pv.player !== restoredExo) {
                                    pv.player = restoredExo
                                }
                                pv.onResume()
                            }
                        } else if (isExternalSession && playerNeedsRecovery) {
                            val savedExactPos = viewModel.getRestorableActivePositionMs(
                                video = activeVid,
                                fallbackClockPosMs = timelineClock.positionMs
                            )
                            playerEngine.ensureForegroundExactFrameRestored(
                                video = activeVid,
                                savedExactPosMs = savedExactPos,
                                surfaceView = surfaceView
                            )
                            val restoredExo = playerEngine.exoPlayerFlow.value
                            if (pv != null && restoredExo != null) {
                                if (pv.player !== restoredExo) {
                                    pv.player = restoredExo
                                }
                                pv.onResume()
                            }
                        } else {
                            if (pv != null) {
                                if (activeExo != null && pv.player !== activeExo) {
                                    pv.player = activeExo
                                }
                                if (wasBackgroundedSinceLastResume && surfaceView != null) {
                                    playerEngine.rebindSurfaceViewAfterForegroundResume(surfaceView)
                                }
                                pv.onResume()
                            }
                        }
                        if (event == Lifecycle.Event.ON_RESUME && !inPip && pv != null) {
                            playerEngine.requestAssOverlayRebind()
                        }
                    } else if (pv != null) {
                        if (activeExo != null && pv.player !== activeExo) {
                            pv.player = activeExo
                        }
                        if (event == Lifecycle.Event.ON_RESUME) {
                            pv.onResume()
                        }
                    }

                    if (event == Lifecycle.Event.ON_RESUME) {
                        backgroundedLaunchId = 0L
                        wasBackgroundedSinceLastResume = false
                        applyBrightnessStateRef(activeVirtualBrightness * 100f)
                        if (!isBackgroundPlayState && !playerEngine.isMusicOnlyMode.value && !inCustomPopupNow) {
                            com.example.player.OnyxMediaSessionBridge.stopSessionService(
                                context = context,
                                owner = playerEngine,
                                clearActivePlayer = false,
                                keepForegroundSession = true
                            )
                        }
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!isBackgroundPlayState &&
                !playerEngine.isMusicOnlyMode.value &&
                !isCustomPopupState &&
                !com.example.player.OnyxFloatingPopupManager.isShowing
            ) {
                com.example.player.OnyxMediaSessionBridge.stopSessionService(
                    context = context,
                    owner = playerEngine,
                    clearActivePlayer = false
                )
            }
        }
    }

    val restoreSystemBrightness: () -> Unit = {
        val activity = context as? Activity
        activity?.window?.let { win ->
            val lp = win.attributes
            if (lp.screenBrightness != WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) {
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                win.attributes = lp
            }
        }
    }
    val restoreSystemBrightnessState by rememberUpdatedState(restoreSystemBrightness)

    DisposableEffect(Unit) {
        onDispose {
            restoreSystemBrightnessState()
        }
    }

    val clearBackExitPrompt: () -> Unit = {
        backExitPromptJob?.cancel()
        backExitPromptJob = null
        showBackExitPrompt = false
        lastBackPressTimeMs = 0L
    }

    val handleExitPlayer: () -> Unit = {
        if (!isClosingPlayer) {
            isClosingPlayer = true
            clearBackExitPrompt()
            playerEngine.dismissGlassToast()
            if (isSeekBarScrubbing || isHorizontalSwipeSeeking) {
                playerEngine.stopScrubbing(scrubPreviewPositionMsState.longValue, canceled = true)
            } else {
                playerEngine.disableScrubbingMode()
            }
            isSeekBarScrubbing = false
            isHorizontalSwipeSeeking = false
            isTouchingSeekbar = false
            playerEngine.setScrubbingToleranceFraction(null)
            if (!isBackgroundPlay && !isInAppPipActive) {
                exoPlayer?.playWhenReady = false
            }
            // Synchronously detach & hide video surface before removing the player screen so
            // WindowManager never snapshots a half-detached/cropped SurfaceView during rotation.
            playerViewRef?.let { pv ->
                val sv = pv.videoSurfaceView as? SurfaceView
                val tv = pv.videoSurfaceView as? TextureView
                com.example.player.OnyxAssSupport.removeAssOverlayFromPlayerView(pv)
                if (sv != null) {
                    runCatching { (pv.player as? ExoPlayer)?.clearVideoSurfaceView(sv) }
                    sv.visibility = View.GONE
                } else if (tv != null) {
                    runCatching { (pv.player as? ExoPlayer)?.clearVideoTextureView(tv) }
                    tv.visibility = View.GONE
                }
                pv.player = null
                pv.visibility = View.GONE
                pv.onPause()
                if (sv != null && activeVideoSurfaceView === sv) {
                    activeVideoSurfaceView = null
                    playerEngine.registerBoundSurfaceView(null)
                }
            }
            restoreSystemBrightness()
            onBackToLibrary()
        }
    }

    // Initial one-shot System PiP state sync on mount (live transitions are driven directly by
    // Activity.onPictureInPictureModeChanged -> viewModel.isSystemPipMode with zero polling).
    LaunchedEffect(context) {
        val activity = context as? Activity ?: return@LaunchedEffect
        val inPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity.isInPictureInPictureMode
        if (isSystemPipMode != inPip) {
            isSystemPipMode = inPip
            if (inPip) {
                isHudVisible = false
                activeRightDrawer = ActiveRightDrawer.NONE
            }
        }
    }

    // External Audio File Picker (audio/*)
    val externalAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            playerEngine.loadExternalAudioFile(uri)
        }
    }

    // External Subtitle File Picker (.srt, .vtt, .ass, .ssa)
    val externalSubtitleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            playerEngine.loadExternalSubtitleFile(uri)
        }
    }

    // Quick Custom Subtitle Font Picker (.ttf, .otf) — copies permanently into filesDir/custom_fonts/
    val customSubtitleFontLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            uiScope.launch {
                val result = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    com.example.data.OnyxCustomFontManager.importFontFromUri(
                        context = context,
                        uri = uri
                    )
                }
                when (result) {
                    is com.example.data.CustomFontImportResult.Success -> {
                        viewModel.updateSubtitleCustomization {
                            it.copy(
                                fontPreset = com.example.model.AppFontPreset.CUSTOM,
                                customFontFileName = result.storedFileName,
                                customFontDisplayName = result.displayName
                            )
                        }
                        android.widget.Toast.makeText(
                            context,
                            localizedContext.getString(R.string.subtitle_font_applied, result.displayName),
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                    is com.example.data.CustomFontImportResult.Failure -> {
                        android.widget.Toast.makeText(
                            context,
                            result.message,
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }

    // Android 13+ Notification permission for foreground media controls when Background Play is enabled
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Playback continues seamlessly regardless of permission grant
    }
    val handleToggleBackgroundPlay: () -> Unit = {
        val willEnable = !isBackgroundPlay && !isPlayingFromVault
        viewModel.toggleBackgroundPlay()
        if (willEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Point 3 & Point 4: Strictly 2 Back Swipes to Exit Player in Fullscreen, or immediate Home redirect on locked Vault PIN screen
    BackHandler(enabled = true) {
        when {
            isPlayingFromVault && isVaultPinConfigured && !isVaultUnlocked -> {
                clearBackExitPrompt()
                playerEngine.dismissGlassToast()
                restoreSystemBrightness()
                viewModel.exitVaultPinLockToHome()
            }
            isLocked -> {
                showLockedPadlock = true
                playerEngine.showGlassToast(localizedContext.getString(R.string.player_screen_locked_hint), isCritical = true)
            }
            isHudCustomizeMode -> {
                isHudCustomizeMode = false
                selectedEmptySlot = null
                activeDraggedHudItem = null
            }
            showNetworkStreamDialog -> {
                showNetworkStreamDialog = false
                lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
            }
            activeRightDrawer != ActiveRightDrawer.NONE -> {
                activeRightDrawer = ActiveRightDrawer.NONE
                lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
            }
            activeModal != ActivePlayerModal.NONE -> {
                activeModal = ActivePlayerModal.NONE
                lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
            }
            else -> {
                val now = android.os.SystemClock.elapsedRealtime()
                val systemBarJustSwiped = !isHudVisible || (now - lastHudHiddenTimeMs < 2_200L)
                if (!gestureConfig.doubleTapBackToExit || systemBarJustSwiped || (now - lastBackPressTimeMs <= 2_500L)) {
                    clearBackExitPrompt()
                    playerEngine.dismissGlassToast()
                    handleExitPlayer()
                } else {
                    lastBackPressTimeMs = now
                    showBackExitPrompt = true
                    backExitPromptJob?.cancel()
                    backExitPromptJob = uiScope.launch {
                        delay(1_800L)
                        showBackExitPrompt = false
                    }
                }
            }
        }
    }

    // Dynamic HUD Auto-Hide based on gestureConfig.hudAutoHideDelay.
    // Paused immediately on seekbar touch-down, active scrubbing, open overlays, or paused playback;
    // resets cleanly on every HUD control interaction via controlsInteractionNonce.
    val isAnyOverlayOpen = isAnyOverlayMenuOpen || isRibbonExpanded || isHudCustomizeMode || isLocked
    val isScrubbingActive = isAnyScrubbing || isTouchingSeekbar
    LaunchedEffect(
        isHudVisible,
        isPlaying,
        isScrubbingActive,
        isAnyOverlayOpen,
        controlsInteractionNonce,
        gestureConfig.hudAutoHideDelay
    ) {
        val delayOpt = gestureConfig.hudAutoHideDelay
        if (
            !isHudVisible ||
            !isPlaying ||
            isScrubbingActive ||
            isAnyOverlayOpen ||
            delayOpt == HudAutoHideDelay.NEVER
        ) {
            return@LaunchedEffect
        }
        delay(delayOpt.delayMs)
        isHudVisible = false
    }

    LaunchedEffect(showLockedPadlock) {
        if (showLockedPadlock) {
            delay(2_800L)
            showLockedPadlock = false
        }
    }

    // Point 1.1, Section 4 & Point 6.1: Auto-hide the system status bar whenever any player menu
    // (isAudioMenuOpen || isSubtitleMenuOpen || isToolsMenuOpen) is open or during fullscreen video playback,
    // and when Vault locks after 5s in background, immediately pause playback and restore status bars!
    val isVaultLockedOverPlayer = isPlayingFromVault && isVaultPinConfigured && !isVaultUnlocked
    val currentBaseThemeMode by rememberUpdatedState(globalSettings.baseThemeMode)
    val playerLifecycleOwner = LocalLifecycleOwner.current

    // Keep player window edge-to-edge with transparent status & navigation bars and no OEM contrast scrim,
    // restoring the previous window configuration cleanly on exit back to Homepage/Library.
    DisposableEffect(context, view) {
        val window = (context as? Activity)?.window
        if (window != null && !view.isInEditMode) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            @Suppress("DEPRECATION")
            val previousStatusBarColor = window.statusBarColor
            @Suppress("DEPRECATION")
            val previousNavBarColor = window.navigationBarColor
            val previousStatusContrastEnforced = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isStatusBarContrastEnforced
            } else {
                true
            }
            val previousNavContrastEnforced = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced
            } else {
                true
            }
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
            }
            onDispose {
                @Suppress("DEPRECATION")
                window.statusBarColor = previousStatusBarColor
                @Suppress("DEPRECATION")
                window.navigationBarColor = previousNavBarColor
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isStatusBarContrastEnforced = previousStatusContrastEnforced
                    window.isNavigationBarContrastEnforced = previousNavContrastEnforced
                }
            }
        } else {
            onDispose {}
        }
    }

    // Point 2.2: Re-assert crisp white status/nav bar icons on ON_RESUME (prevents OEM skins like
    // OxygenOS / ColorOS / OneUI from resetting bar icon tint to black after Recents or notification shade)
    DisposableEffect(playerLifecycleOwner, view) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && !view.isInEditMode) {
                val window = (context as? Activity)?.window ?: return@LifecycleEventObserver
                WindowCompat.setDecorFitsSystemWindows(window, false)
                @Suppress("DEPRECATION")
                window.statusBarColor = android.graphics.Color.TRANSPARENT
                @Suppress("DEPRECATION")
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isStatusBarContrastEnforced = false
                    window.isNavigationBarContrastEnforced = false
                }
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = false
                controller.isAppearanceLightNavigationBars = false
            }
        }
        playerLifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            playerLifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(
        isHudVisible,
        isLocked,
        isAudioMenuOpen,
        isSubtitleMenuOpen,
        isToolsMenuOpen,
        activeRightDrawer,
        isVaultLockedOverPlayer,
        globalSettings.hideStatusBarInPlayerControls,
        view
    ) {
        if (!isHudVisible) {
            lastHudHiddenTimeMs = android.os.SystemClock.elapsedRealtime()
        }
        val activity = context as? Activity ?: return@LaunchedEffect
        val window = activity.window ?: return@LaunchedEffect
        if (isVaultLockedOverPlayer) {
            playerEngine.pause()
            if (!view.isInEditMode) {
                WindowCompat.setDecorFitsSystemWindows(window, false)
                @Suppress("DEPRECATION")
                window.statusBarColor = android.graphics.Color.TRANSPARENT
                @Suppress("DEPRECATION")
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isStatusBarContrastEnforced = false
                    window.isNavigationBarContrastEnforced = false
                }
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = false
                controller.isAppearanceLightNavigationBars = false
                controller.show(WindowInsetsCompat.Type.statusBars())
            }
            return@LaunchedEffect
        }
        if (!view.isInEditMode) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
            }
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isAudioMenuOpen || isSubtitleMenuOpen || isToolsMenuOpen || activeRightDrawer != ActiveRightDrawer.NONE || !isHudVisible) {
                controller.hide(WindowInsetsCompat.Type.statusBars())
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else if (globalSettings.hideStatusBarInPlayerControls) {
                controller.hide(WindowInsetsCompat.Type.statusBars())
                controller.show(WindowInsetsCompat.Type.navigationBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(
        globalSettings.defaultOrientation,
        currentVideo?.uri,
        videoWidth,
        videoHeight,
        videoUnappliedRotationDegrees
    ) {
        if (isClosingPlayer || hasManualOrientationOverride) return@LaunchedEffect
        val activity = context as? Activity ?: return@LaunchedEffect
        val targetOrientation = com.example.player.resolvePreferredPlayerOrientation(
            defaultOrientation = globalSettings.defaultOrientation,
            width = videoWidth,
            height = videoHeight,
            unappliedRotationDegrees = videoUnappliedRotationDegrees
        )
        com.example.player.applyActivityOrientationIfNeeded(activity, targetOrientation)
    }

    LaunchedEffect(globalSettings.cutoutMode) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val activity = context as? Activity ?: return@LaunchedEffect
            val window = activity.window ?: return@LaunchedEffect
            val lp = window.attributes
            lp.layoutInDisplayCutoutMode = when (globalSettings.cutoutMode) {
                CutoutMode.EXTEND_INTO_CUTOUT -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
                CutoutMode.LETTERBOX_CUTOUT -> WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER
            }
            window.attributes = lp
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            if (isSeekBarScrubbing || isHorizontalSwipeSeeking) {
                playerEngine.stopScrubbing(scrubPreviewPositionMsState.longValue, canceled = true)
            } else {
                playerEngine.disableScrubbingMode()
            }
            isSeekBarScrubbing = false
            isHorizontalSwipeSeeking = false
            isTouchingSeekbar = false
            playerEngine.setScrubbingToleranceFraction(null)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            clearBackExitPrompt()
            playerEngine.dismissGlassToast()
            if (isSeekBarScrubbing || isHorizontalSwipeSeeking) {
                playerEngine.stopScrubbing(scrubPreviewPositionMsState.longValue, canceled = true)
            } else {
                playerEngine.disableScrubbingMode()
            }
            isSeekBarScrubbing = false
            isHorizontalSwipeSeeking = false
            isTouchingSeekbar = false
            playerEngine.setScrubbingToleranceFraction(null)
            playerEngine.setOverlayMenuOpen(false)
            restoreSystemBrightness()
            val activity = context as? Activity
            val window = activity?.window
            if (window != null && !view.isInEditMode) {
                WindowCompat.setDecorFitsSystemWindows(window, false)
                @Suppress("DEPRECATION")
                window.statusBarColor = android.graphics.Color.TRANSPARENT
                @Suppress("DEPRECATION")
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isStatusBarContrastEnforced = false
                    window.isNavigationBarContrastEnforced = false
                }
                val insetsController = WindowCompat.getInsetsController(window, view)
                val restoreLightBars = (currentBaseThemeMode == AppBaseThemeMode.LIGHT)
                insetsController.isAppearanceLightStatusBars = restoreLightBars
                insetsController.isAppearanceLightNavigationBars = restoreLightBars
            }
        }
    }

    // Bounds tracking for Section 5 Smooth Tap-and-Drag HUD & Ribbon Customization
    val hudSlotBounds = remember { mutableStateMapOf<HudSlotPosition, Rect>() }
    val ribbonItemBounds = remember { mutableStateMapOf<QuickActionItem, Rect>() }
    var ribbonContainerBounds by remember { mutableStateOf<Rect?>(null) }
    var collapsedRibbonMaxWidthPx by remember { mutableFloatStateOf(0f) }

    val hoveredHudSlot: HudSlotPosition? = remember(
        activeDraggedHudItem,
        activeDragFingerRootOffset,
        hudSlotBounds.toMap()
    ) {
        if (activeDraggedHudItem == null) {
            null
        } else {
            hudSlotBounds.entries.firstOrNull { (_, rect) ->
                rect.inflate(26f).contains(activeDragFingerRootOffset)
            }?.key
        }
    }

    // Helper function to execute any QuickActionItem (whether triggered from the Ribbon or a main HUD slot)
    val executeQuickOrHudAction: (QuickActionItem) -> Unit = { action ->
        controlsInteractionNonce++
        when (action) {
            QuickActionItem.SPEED -> activeModal = ActivePlayerModal.PLAYBACK_SPEED
            QuickActionItem.SCREENSHOT -> {
                // Spec 6 & Point 4.1: Capture True Video Aspect Ratio via PixelCopy (on SurfaceView) or MediaMetadataRetriever
                val positionUs = ((exoPlayer?.currentPosition ?: playerEngine.currentPositionMs.value).coerceAtLeast(0L)) * 1000L
                val videoUri = currentVideo?.uri
                val rawWidth = exoPlayer?.videoSize?.width?.takeIf { it > 0 }
                    ?: videoWidth.takeIf { it > 0 }
                    ?: 1920
                val rawHeight = exoPlayer?.videoSize?.height?.takeIf { it > 0 }
                    ?: videoHeight.takeIf { it > 0 }
                    ?: 1080
                val pixelRatio = exoPlayer?.videoSize?.pixelWidthHeightRatio?.takeIf { it > 0f }
                    ?: pixelWidthHeightRatio.takeIf { it > 0f }
                    ?: 1f
                val targetWidth = (rawWidth * pixelRatio).toInt().coerceAtLeast(1)
                val targetHeight = rawHeight.coerceAtLeast(1)
                val surfaceViewRef = activeVideoSurfaceView

                uiScope.launch {
                    showScreenshotFlash = true
                    launch {
                        delay(120L)
                        showScreenshotFlash = false
                    }
                    val pixelCopyBitmap: Bitmap? = if (
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                        surfaceViewRef != null &&
                        surfaceViewRef.holder.surface?.isValid == true
                    ) {
                        try {
                            withTimeoutOrNull(450L) {
                                kotlinx.coroutines.suspendCancellableCoroutine<Bitmap?> { cont ->
                                    val bmp = Bitmap.createBitmap(
                                        targetWidth.coerceIn(1, 3840),
                                        targetHeight.coerceIn(1, 2160),
                                        Bitmap.Config.ARGB_8888
                                    )
                                    android.view.PixelCopy.request(
                                        surfaceViewRef,
                                        bmp,
                                        { copyResult ->
                                            if (cont.isActive) {
                                                if (copyResult == android.view.PixelCopy.SUCCESS) {
                                                    cont.resume(bmp, null)
                                                } else {
                                                    cont.resume(null, null)
                                                }
                                            }
                                        },
                                        android.os.Handler(android.os.Looper.getMainLooper())
                                    )
                                }
                            }
                        } catch (_: Exception) {
                            null
                        }
                    } else null

                    val savedOk = withContext(Dispatchers.IO) {
                        val retrievedFrame: Bitmap? = pixelCopyBitmap ?: try {
                            if (videoUri != null) {
                                val retriever = MediaMetadataRetriever()
                                try {
                                    if (videoUri.scheme == "http" || videoUri.scheme == "https") {
                                        retriever.setDataSource(videoUri.toString(), HashMap<String, String>())
                                    } else {
                                        retriever.setDataSource(context, videoUri)
                                    }
                                    val rawFrame = retriever.getFrameAtTime(positionUs, MediaMetadataRetriever.OPTION_CLOSEST)
                                        ?: retriever.getFrameAtTime(positionUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                                    if (rawFrame != null && (rawFrame.width != targetWidth || rawFrame.height != targetHeight)) {
                                        Bitmap.createScaledBitmap(rawFrame, targetWidth, targetHeight, true)
                                    } else {
                                        rawFrame
                                    }
                                } finally {
                                    try {
                                        retriever.release()
                                    } catch (_: Exception) {
                                    }
                                }
                            } else null
                        } catch (_: Exception) {
                            null
                        }

                        val finalBitmap = retrievedFrame ?: Bitmap.createBitmap(
                            targetWidth.coerceAtMost(1920),
                            targetHeight.coerceAtMost(1080),
                            Bitmap.Config.ARGB_8888
                        )

                        try {
                            val fileName = "Onyx_Frame_${System.currentTimeMillis()}.png"
                            val values = ContentValues().apply {
                                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Onyx")
                                    put(MediaStore.Images.Media.IS_PENDING, 1)
                                }
                            }
                            val resolver = context.contentResolver
                            val insertedUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                            if (insertedUri != null) {
                                resolver.openOutputStream(insertedUri)?.use { outStream ->
                                    finalBitmap.compress(Bitmap.CompressFormat.PNG, 100, outStream)
                                    outStream.flush()
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    val completeValues = ContentValues().apply {
                                        put(MediaStore.Images.Media.IS_PENDING, 0)
                                    }
                                    resolver.update(insertedUri, completeValues, null, null)
                                }
                                true
                            } else {
                                false
                            }
                        } catch (_: Exception) {
                            false
                        }
                    }
                    if (savedOk) {
                        playerEngine.showGlassToast(localizedContext.getString(R.string.player_screenshot_saved), isCritical = true)
                    } else {
                        playerEngine.showGlassToast(localizedContext.getString(R.string.player_screenshot_captured), isCritical = true)
                    }
                }
            }
            QuickActionItem.BACKGROUND_PLAY -> handleToggleBackgroundPlay()
            QuickActionItem.SCREEN_ROTATION -> {
                // 100% deterministic Landscape <-> Portrait toggle even on rapid taps without sensor race
                hasManualOrientationOverride = true
                val activity = context as? Activity
                val isCurrentlyLandscape = when (activity?.requestedOrientation) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
                    ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
                    ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE -> true
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT,
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                    ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT -> false
                    else -> context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                }
                if (isCurrentlyLandscape) {
                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    playerEngine.showGlassToast(localizedContext.getString(R.string.player_orientation_portrait))
                } else {
                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    playerEngine.showGlassToast(localizedContext.getString(R.string.player_orientation_landscape))
                }
            }
            QuickActionItem.LOOP -> playerEngine.cycleLoopMode()
            QuickActionItem.NIGHT_MODE -> viewModel.toggleNightMode()
            QuickActionItem.CUSTOMISE_ITEMS -> {
                draftHudSlots = hudSlotAssignments
                draftRibbonOrder = normalizeRibbonOrder(pinnedRibbonItems, hudSlotAssignments)
                isHudCustomizeMode = !isHudCustomizeMode
                if (isHudCustomizeMode) {
                    isHudVisible = true
                } else {
                    selectedEmptySlot = null
                }
            }
            QuickActionItem.PLAYLISTS -> {
                activeRightDrawer = if (activeRightDrawer == ActiveRightDrawer.PLAYLISTS) {
                    ActiveRightDrawer.NONE
                } else {
                    ActiveRightDrawer.PLAYLISTS
                }
            }
            QuickActionItem.SHUFFLE -> playerEngine.toggleShuffle()
            QuickActionItem.MUTE -> playerEngine.toggleMute()
            QuickActionItem.SLEEP_TIMER -> activeModal = ActivePlayerModal.SLEEP_TIMER
            QuickActionItem.AB_REPEAT -> {
                val hadAOnly = abPointAMs != null && abPointBMs == null
                val active = playerEngine.cycleAbRepeatQuickAction()
                showAbControls = active
                if (globalSettings.appUiTheme == com.example.model.AppUiTheme.AUREOLE && hadAOnly && active && playerEngine.abLoopEndMs.value != null) {
                    playerEngine.showGlassToast(localizedContext.getString(R.string.theme_aureole_toast_loop))
                }
            }
            QuickActionItem.EQUALIZER -> {
                activeRightDrawer = ActiveRightDrawer.PRO_EQUALIZER
            }
            QuickActionItem.AUDIO_TRACK -> {
                activeRightDrawer = if (activeRightDrawer == ActiveRightDrawer.AUDIO_TRACK) {
                    ActiveRightDrawer.NONE
                } else {
                    ActiveRightDrawer.AUDIO_TRACK
                }
            }
            QuickActionItem.SUBTITLES -> {
                activeRightDrawer = if (activeRightDrawer == ActiveRightDrawer.SUBTITLE) {
                    ActiveRightDrawer.NONE
                } else {
                    ActiveRightDrawer.SUBTITLE
                }
            }
            QuickActionItem.DECODER_BADGE -> {}
            QuickActionItem.SCREEN_LOCK -> {
                isLocked = true
                isHudVisible = false
                showLockedPadlock = true
                activeRightDrawer = ActiveRightDrawer.NONE
                playerEngine.showGlassToast(localizedContext.getString(R.string.player_screen_locked), isCritical = true)
            }
            QuickActionItem.ASPECT_RATIO -> {
                val nextMode = playerEngine.cycleAspectRatio(isLandscape)
                onUserSwitchedAspectRatio(nextMode)
            }
            QuickActionItem.PIP_MODE -> {
                isHudVisible = false
                activeRightDrawer = ActiveRightDrawer.NONE
                if (isPlayingFromVault) {
                    playerEngine.showGlassToast(localizedContext.getString(R.string.toast_pip_disabled_vault), isCritical = true)
                } else {
                    val activity = context as? Activity
                    playerEngine.saveCurrentProgressSnapshot()
                    when (globalSettings.pipWindowMode) {
                        com.example.model.PipWindowMode.CUSTOM_RESIZABLE_POPUP -> {
                            if (activity != null && com.example.player.OnyxFloatingPopupManager.canDrawOverlays(context)) {
                                viewModel.enterCustomResizablePopup(activity = activity, moveToBack = true)
                            } else {
                                playerEngine.showGlassToast(
                                    localizedContext.getString(R.string.player_overlay_permission_popup),
                                    isCritical = true
                                )
                                com.example.player.OnyxFloatingPopupManager.openOverlayPermissionSettings(context)
                            }
                        }
                        com.example.model.PipWindowMode.SYSTEM_PIP -> {
                            if (activity != null && com.example.player.OnyxSystemPipController.isSystemPipSupported(context)) {
                                val entered = if (activity is com.example.MainActivity) {
                                    viewModel.enterDedicatedSystemPip(
                                        activity = activity,
                                        initiatedByUserLeave = false
                                    )
                                } else {
                                    val playingNow = playerEngine.isPlaying.value || playerEngine.playWhenReady.value
                                    playerEngine.triggerSmoothSwitchAudioFade()
                                    val enteredExternal = com.example.player.OnyxSystemPipController.enterSystemPip(
                                        activity = activity,
                                        videoWidth = playerEngine.videoWidth.value,
                                        videoHeight = playerEngine.videoHeight.value,
                                        isPlaying = playingNow,
                                        autoEnterEnabled = globalSettings.backgroundPipBehavior ==
                                            com.example.model.BackgroundPipBehavior.AUTO_PIP
                                    )
                                    if (enteredExternal) {
                                        viewModel.setSystemPipMode(true)
                                    }
                                    enteredExternal
                                }
                                if (!entered) {
                                    viewModel.enterInAppPipMode()
                                }
                            } else if (activity != null && com.example.player.OnyxFloatingPopupManager.canDrawOverlays(context)) {
                                viewModel.enterCustomResizablePopup(activity = activity, moveToBack = true)
                            } else {
                                viewModel.enterInAppPipMode()
                            }
                        }
                    }
                }
            }
        }
    }

    val effectiveHudSlots = if (isHudCustomizeMode) draftHudSlots else hudSlotAssignments

    // Section 2.1 & Section 9: Auto-hide main player HUD whenever a right-side overlay is open, or in System/In-App PiP
    val showFullHud = isHudVisible && !isLocked && !isSystemPipMode && !isInAppPipActive && activeRightDrawer == ActiveRightDrawer.NONE
    val scrubHudFadeAlpha by animateFloatAsState(
        targetValue = if (isAnyScrubbing) 0f else 1f,
        animationSpec = tween(durationMillis = if (isAnyScrubbing) 110 else 150),
        label = "scrubHudFadeAlpha"
    )

    CompositionLocalProvider(
        LocalOnyxThemeState provides onyxTheme,
        LocalNocturneAccent provides onyxTheme.cinemaSafeAccent
    ) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { size ->
                if (size.width > 0) {
                    viewportWidthPx = size.width
                }
                if (size.height > 0) {
                    viewportHeightPx = size.height
                    rootHeightPx = size.height
                }
            }
            .background(OledBlack)
            .testTag("nocturne_player_root")
    ) {
        val containerW = maxWidth
        val containerH = maxHeight
        // Always derive liveViewport from BoxWithConstraints' current constraints first so Frame 0
        // of an orientation flip NEVER computes aspect-ratio scaling from stale previous-orientation px.
        val liveViewportW = (if (constraints.maxWidth > 0) constraints.maxWidth else viewportWidthPx).coerceAtLeast(1)
        val liveViewportH = (if (constraints.maxHeight > 0) constraints.maxHeight else viewportHeightPx).coerceAtLeast(1)

        // True video surface viewport (edge-to-edge full screen in EXTEND_INTO_CUTOUT; cutout-safe box in LETTERBOX_CUTOUT)
        val hasFreshCutoutViewport = globalSettings.cutoutMode == CutoutMode.LETTERBOX_CUTOUT &&
            videoViewportWidthPx > 0 &&
            videoViewportHeightPx > 0 &&
            ((videoViewportWidthPx >= videoViewportHeightPx) == (liveViewportW >= liveViewportH))
        val videoViewportW = (if (hasFreshCutoutViewport) videoViewportWidthPx else liveViewportW).coerceAtLeast(1)
        val videoViewportH = (if (hasFreshCutoutViewport) videoViewportHeightPx else liveViewportH).coerceAtLeast(1)
        val videoViewportWf = videoViewportW.toFloat()
        val videoViewportHf = videoViewportH.toFloat()

        // Read live decoded video dimensions from onVideoSizeChanged (with direct player.videoSize fallback)
        val liveExoVideoSize = exoPlayer?.videoSize
        val resolvedVideoW = when {
            videoWidth > 0 && videoHeight > 0 -> videoWidth.toFloat()
            liveExoVideoSize != null && liveExoVideoSize.width > 0 && liveExoVideoSize.height > 0 ->
                liveExoVideoSize.width.toFloat()
            else -> 0f
        }
        val resolvedVideoH = when {
            videoWidth > 0 && videoHeight > 0 -> videoHeight.toFloat()
            liveExoVideoSize != null && liveExoVideoSize.width > 0 && liveExoVideoSize.height > 0 ->
                liveExoVideoSize.height.toFloat()
            else -> 0f
        }
        val rawPar = when {
            videoWidth > 0 && videoHeight > 0 && pixelWidthHeightRatio > 0f -> pixelWidthHeightRatio
            liveExoVideoSize != null && liveExoVideoSize.pixelWidthHeightRatio > 0f ->
                liveExoVideoSize.pixelWidthHeightRatio
            else -> 1f
        }
        val par = if (globalSettings.correctAspectRatio) rawPar.coerceIn(0.1f, 10f) else 1f
        val nativeDisplayW = resolvedVideoW * par
        val nativeDisplayH = resolvedVideoH
        val hasValidVideoDims = nativeDisplayW > 0f && nativeDisplayH > 0f
        val videoAspect = if (hasValidVideoDims) {
            (nativeDisplayW / nativeDisplayH).takeIf { it.isFinite() && it > 0.05f } ?: (16f / 9f)
        } else {
            16f / 9f
        }
        val viewportAspect = if (videoViewportWf > 0f && videoViewportHf > 0f) {
            (videoViewportWf / videoViewportHf).takeIf { it.isFinite() && it > 0.05f } ?: (16f / 9f)
        } else {
            16f / 9f
        }

        // Exact pixel rectangle that RESIZE_MODE_FIT renders centered inside (videoViewportWf, videoViewportHf)
        val (rawFitVideoDisplayW, rawFitVideoDisplayH) = remember(
            videoViewportWf,
            videoViewportHf,
            videoAspect,
            viewportAspect,
            hasValidVideoDims
        ) {
            if (!hasValidVideoDims || videoViewportWf <= 0f || videoViewportHf <= 0f) {
                videoViewportWf to videoViewportHf
            } else if (videoAspect > viewportAspect) {
                videoViewportWf to (videoViewportWf / videoAspect)
            } else {
                (videoViewportHf * videoAspect) to videoViewportHf
            }
        }

        // Single unified GPU base scale for ALL 9 aspect ratio modes
        val (baseScaleX, baseScaleY) = remember(
            aspectRatioMode,
            videoViewportWf,
            videoViewportHf,
            nativeDisplayW,
            nativeDisplayH,
            rawFitVideoDisplayW,
            rawFitVideoDisplayH
        ) {
            computeAspectRatioScale(
                mode = aspectRatioMode,
                viewportW = videoViewportWf,
                viewportH = videoViewportHf,
                videoDisplayW = nativeDisplayW,
                videoH = nativeDisplayH,
                fittedW = rawFitVideoDisplayW,
                fittedH = rawFitVideoDisplayH
            )
        }

        val isQuarterTurnRotated = (displaySettings.canvasRotationDeg % 180) != 0
        val rotationFitScaleForPan = if (
            isQuarterTurnRotated &&
            rawFitVideoDisplayW > 0f &&
            rawFitVideoDisplayH > 0f &&
            videoViewportWf > 0f &&
            videoViewportHf > 0f
        ) {
            minOf(videoViewportWf / rawFitVideoDisplayH, videoViewportHf / rawFitVideoDisplayW).coerceIn(0.1f, 8f)
        } else {
            1f
        }
        val rawVideoDisplayW = rawFitVideoDisplayW * baseScaleX * rotationFitScaleForPan
        val rawVideoDisplayH = rawFitVideoDisplayH * baseScaleY * rotationFitScaleForPan
        val videoDisplayW = if (isQuarterTurnRotated) rawVideoDisplayH else rawVideoDisplayW
        val videoDisplayH = if (isQuarterTurnRotated) rawVideoDisplayW else rawVideoDisplayH
        val fitVideoDisplayW = (if (isQuarterTurnRotated) rawFitVideoDisplayH else rawFitVideoDisplayW) * rotationFitScaleForPan
        val fitVideoDisplayH = (if (isQuarterTurnRotated) rawFitVideoDisplayW else rawFitVideoDisplayH) * rotationFitScaleForPan

        // Automatically re-clamp pan offsets whenever orientation / viewport / rendered video bounds change
        LaunchedEffect(
            videoViewportW,
            videoViewportH,
            videoDisplayW,
            videoDisplayH,
            zoomScale,
            gestureConfig.pinchZoomEnabled,
            gestureConfig.pinchZoomAndPanEnabled
        ) {
            if (!gestureConfig.pinchZoomEnabled) {
                zoomScale = 1.0f
                zoomOffsetX = 0f
                zoomOffsetY = 0f
            } else if (!gestureConfig.pinchZoomAndPanEnabled) {
                zoomOffsetX = 0f
                zoomOffsetY = 0f
            } else {
                val renderedW = videoDisplayW * zoomScale
                val renderedH = videoDisplayH * zoomScale
                val maxPanX = if (renderedW > videoViewportWf) (renderedW - videoViewportWf) * 0.5f else 0f
                val maxPanY = if (renderedH > videoViewportHf) (renderedH - videoViewportHf) * 0.5f else 0f
                zoomOffsetX = if (maxPanX > 0f) zoomOffsetX.coerceIn(-maxPanX, maxPanX) else 0f
                zoomOffsetY = if (maxPanY > 0f) zoomOffsetY.coerceIn(-maxPanY, maxPanY) else 0f
            }
        }

        // Force clean PlayerView + AspectRatioFrameLayout + SurfaceView re-layout & paused-frame
        // surface re-sync across orientation / screen-size transitions (fixes top-left clipped
        // SurfaceView on OxygenOS / Android 14–16 Hardware Composer).
        val orientationTransitionKey = Triple(
            configuration.orientation,
            configuration.screenWidthDp,
            configuration.screenHeightDp
        )
        var lastHandledOrientationKey by remember { mutableStateOf<Triple<Int, Int, Int>?>(null) }
        val activeVideoAspectForLayout = if (hasValidVideoDims) videoAspect else null
        val activeVideoAspectRef by rememberUpdatedState(activeVideoAspectForLayout)

        LaunchedEffect(orientationTransitionKey, playerViewRef, aspectRatioMode) {
            val pv = playerViewRef ?: return@LaunchedEffect
            val orientationChanged = lastHandledOrientationKey != null &&
                lastHandledOrientationKey != orientationTransitionKey
            lastHandledOrientationKey = orientationTransitionKey
            if (orientationChanged) {
                // Immediately clear stale pan offsets from the previous orientation
                zoomOffsetX = 0f
                zoomOffsetY = 0f
            }
            forceRelayoutPlayerViewHierarchy(pv, activeVideoAspectRef)
            if (orientationChanged) {
                // Post-transition verification (~120ms) after OEM rotation animation completes
                delay(120L)
                pv.post {
                    if (playerViewRefState === pv) {
                        forceRelayoutPlayerViewHierarchy(pv, activeVideoAspectRef)
                        playerEngine.resyncSurfaceAfterOrientationChange(pv.videoSurfaceView as? SurfaceView)
                    }
                }
            }
        }

        val latestDisplaySettings by rememberUpdatedState(effectiveDisplaySettings)
        val latestVideoViewportWf by rememberUpdatedState(videoViewportWf)
        val latestVideoViewportHf by rememberUpdatedState(videoViewportHf)

        LaunchedEffect(useTextureSurface, playerViewRef) {
            val pv = playerViewRef ?: return@LaunchedEffect
            if (previousUseTextureSurface != useTextureSurface) {
                for (attempt in 0 until 20) {
                    val vs = pv.videoSurfaceView
                    val ready = when (vs) {
                        is TextureView -> vs.isAvailable
                        is SurfaceView -> vs.holder.surface?.isValid == true
                        else -> false
                    }
                    if (ready) {
                        if (!isAnyScrubbing) {
                            refreshPausedFrameAfterSurfaceSwitch(exoPlayer, pv)
                        }
                        break
                    }
                    delay(16L)
                }
                previousUseTextureSurface = useTextureSurface
            }
        }

        // 1. NATIVE MEDIA3 EXOPLAYER VIDEO SURFACE (True Edge-to-Edge Container; Cutout Padding ONLY in LETTERBOX_CUTOUT)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!isSystemPipMode && globalSettings.cutoutMode == CutoutMode.LETTERBOX_CUTOUT) {
                        Modifier.displayCutoutPadding()
                    } else {
                        Modifier
                    }
                )
                .clipToBounds()
                .onSizeChanged { size ->
                    if (size.width > 0) videoViewportWidthPx = size.width
                    if (size.height > 0) videoViewportHeightPx = size.height
                    playerViewRef?.let { pv ->
                        pv.post {
                            if (playerViewRefState === pv) {
                                forceRelayoutPlayerViewHierarchy(pv, activeVideoAspectRef)
                            }
                        }
                    }
                }
                .zIndex(0f)
        ) {
            if (exoPlayer != null && displaySettings.videoDisplayEnabled && !isClosingPlayer) {
                // Parts 3 & 4: Media3 PlayerView exclusively owns surface binding & stays permanently locked to RESIZE_MODE_FIT.
                // Never recreate PlayerView on clip switches (Next/Previous); only re-key on a fresh player session,
                // explicit surfaceGeneration recovery, or latched SurfaceView <-> TextureView switch.
                key(playerSessionId, surfaceGeneration, useTextureSurface) {
                    val layoutChangeListener = remember {
                        View.OnLayoutChangeListener { v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
                            val newW = right - left
                            val newH = bottom - top
                            val oldW = oldRight - oldLeft
                            val oldH = oldBottom - oldTop
                            if ((newW != oldW || newH != oldH) && newW > 0 && newH > 0) {
                                val pv = v as? PlayerView ?: return@OnLayoutChangeListener
                                pv.post {
                                    if (playerViewRefState === pv) {
                                        forceRelayoutPlayerViewHierarchy(pv, activeVideoAspectRef)
                                    }
                                }
                            }
                        }
                    }
                    val textureLayoutChangeListener = remember {
                        View.OnLayoutChangeListener { v, left, top, right, bottom, _, _, _, _ ->
                            val tv = v as? TextureView ?: return@OnLayoutChangeListener
                            val pv = playerViewRefState ?: return@OnLayoutChangeListener
                            if (pv.videoSurfaceView === tv && (right - left) > 0 && (bottom - top) > 0) {
                                applyTextureSurfaceColorAndGeometry(
                                    playerView = pv,
                                    settings = latestDisplaySettings,
                                    viewportW = latestVideoViewportWf,
                                    viewportH = latestVideoViewportHf
                                )
                            }
                        }
                    }
                            val lastLayoutSignature = remember { PlayerViewLayoutSignatureRef() }
                            val activeAssHandler = assHandler
                            val showAssOverlayNow = subtitlesEnabled &&
                                !isSystemPipMode &&
                                !isAnyScrubbing &&
                                isAssTrackRenderedByLibass
                            AndroidView(
                                factory = { ctx ->
                                    createConfiguredPlayerView(
                                        context = ctx,
                                        useTextureView = useTextureSurface
                                    ).apply {
                                        addOnLayoutChangeListener(layoutChangeListener)
                                        val sv = videoSurfaceView as? SurfaceView
                                        val tv = videoSurfaceView as? TextureView
                                        tv?.addOnLayoutChangeListener(textureLayoutChangeListener)
                                        player = exoPlayer
                                        onResume()
                                        activeVideoSurfaceView = sv
                                        playerEngine.registerBoundSurfaceView(sv)
                                        playerViewRef = this
                                        com.example.player.OnyxAssSupport.syncAssOverlayInPlayerView(
                                            playerView = this,
                                            assHandler = activeAssHandler,
                                            visible = showAssOverlayNow
                                        )
                                        if (tv != null) {
                                            applyTextureSurfaceColorAndGeometry(
                                                playerView = this,
                                                settings = latestDisplaySettings,
                                                viewportW = latestVideoViewportWf,
                                                viewportH = latestVideoViewportHf
                                            )
                                        }
                                    }
                                },
                                update = { pv ->
                                    val launchToken = activeLaunchId
                                    val activeUri = currentVideo?.uri
                                    val configToken = orientationTransitionKey
                                    val viewportTokenW = videoViewportW
                                    val viewportTokenH = videoViewportH
                                    val activeAspectMode = aspectRatioMode
                                    @Suppress("UNUSED_VARIABLE")
                                    val assRebindToken = assOverlayRebindGeneration
                                    val activeDisplaySettings = effectiveDisplaySettings
                                    val currentPlayer = exoPlayer
                                    val sv = pv.videoSurfaceView as? SurfaceView
                                    val tv = pv.videoSurfaceView as? TextureView
                                    pv.clipChildren = false
                                    pv.clipToPadding = false
                                    if (pv.subtitleView?.visibility != View.GONE) {
                                        pv.subtitleView?.visibility = View.GONE
                                    }
                                    val playerReattached = pv.player !== currentPlayer
                                    if (playerReattached) {
                                        val oldPlayer = pv.player as? ExoPlayer
                                        if (oldPlayer != null) {
                                            if (sv != null) {
                                                runCatching { oldPlayer.clearVideoSurfaceView(sv) }
                                            } else if (tv != null) {
                                                runCatching { oldPlayer.clearVideoTextureView(tv) }
                                            }
                                            pv.player = null
                                        }
                                        pv.player = currentPlayer
                                        pv.onResume()
                                    }
                                    val layoutChanged = lastLayoutSignature.updateAndCheckChanged(
                                        launchToken = launchToken,
                                        activeUri = activeUri,
                                        configToken = configToken,
                                        viewportTokenW = viewportTokenW,
                                        viewportTokenH = viewportTokenH,
                                        activeAspectMode = activeAspectMode,
                                        activeVideoAspect = activeVideoAspectForLayout,
                                        player = currentPlayer
                                    )
                                    if (layoutChanged || playerReattached) {
                                        pv.findViewById<ViewGroup>(androidx.media3.ui.R.id.exo_content_frame)?.apply {
                                            clipChildren = false
                                            clipToPadding = false
                                        }
                                        (pv.videoSurfaceView?.parent as? ViewGroup)?.apply {
                                            clipChildren = false
                                            clipToPadding = false
                                        }
                                        (pv.parent as? ViewGroup)?.apply {
                                            clipChildren = false
                                            clipToPadding = false
                                        }
                                        forceRelayoutPlayerViewHierarchy(pv, activeVideoAspectForLayout)
                                    }
                                    activeVideoSurfaceView = sv
                                    playerEngine.registerBoundSurfaceView(sv)
                                    playerViewRef = pv
                                    com.example.player.OnyxAssSupport.syncAssOverlayInPlayerView(
                                        playerView = pv,
                                        assHandler = activeAssHandler,
                                        visible = showAssOverlayNow
                                    )
                                    if (tv != null) {
                                        applyTextureSurfaceColorAndGeometry(
                                            playerView = pv,
                                            settings = activeDisplaySettings,
                                            viewportW = videoViewportWf,
                                            viewportH = videoViewportHf
                                        )
                                    }
                                },
                                onRelease = { pv ->
                                    pv.removeOnLayoutChangeListener(layoutChangeListener)
                                    val sv = pv.videoSurfaceView as? SurfaceView
                                    val tv = pv.videoSurfaceView as? TextureView
                                    tv?.removeOnLayoutChangeListener(textureLayoutChangeListener)
                                    com.example.player.OnyxAssSupport.removeAssOverlayFromPlayerView(pv)
                                    if (sv != null) {
                                        runCatching { (pv.player as? ExoPlayer)?.clearVideoSurfaceView(sv) }
                                    } else if (tv != null) {
                                        OnyxVideoColorPipeline.releaseResources(tv)
                                        runCatching { (pv.player as? ExoPlayer)?.clearVideoTextureView(tv) }
                                    }
                                    pv.player = null
                                    pv.onPause()
                                    if (playerViewRef === pv) {
                                        playerViewRef = null
                                    }
                                    if (sv != null && activeVideoSurfaceView === sv) {
                                        activeVideoSurfaceView = null
                                        playerEngine.registerBoundSurfaceView(null)
                                    } else if (sv == null) {
                                        activeVideoSurfaceView = null
                                        playerEngine.registerBoundSurfaceView(null)
                                    }
                                },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                clip = false
                                transformOrigin = TransformOrigin.Center
                                val layerMirrorSign = if (!useTextureSurface && displaySettings.mirrorHorizontally) -1f else 1f
                                val layerRotation = if (!useTextureSurface) displaySettings.canvasRotationDeg.toFloat() else 0f
                                if (isSystemPipMode) {
                                    scaleX = layerMirrorSign
                                    scaleY = 1f
                                    translationX = 0f
                                    translationY = 0f
                                } else {
                                    scaleX = baseScaleX * zoomScale * layerMirrorSign
                                    scaleY = baseScaleY * zoomScale
                                    translationX = zoomOffsetX
                                    translationY = zoomOffsetY
                                }
                                rotationZ = layerRotation
                            }
                    )
                }
            } else if (!displaySettings.videoDisplayEnabled) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.Headphones,
                        contentDescription = stringResource(R.string.cd_audio_only_mode),
                        tint = NocturneCyan,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.player_audio_only_oled),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = TextPrimary
                    )
                }
            }
        }

        // 1B. SECTION 4.1: BRIEF WHITE CAMERA-SHUTTER FLASH OVERLAY (120ms) ON SCREENSHOT CAPTURE
        AnimatedVisibility(
            visible = showScreenshotFlash,
            enter = fadeIn(tween(40)),
            exit = fadeOut(tween(120)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.72f))
                    .testTag("screenshot_shutter_flash_overlay")
            )
        }

        // 2. INDEPENDENT QUICK-ACTION NIGHT MODE OVERLAY
        // All Display & Color grading (Brightness, Shadow Lift, Contrast, Vibrance, Kelvin Warmth)
        // runs directly on the video TextureView GPU shader so subtitles, HUD, and AMOLED #000000 bars stay untouched.
        if (isNightMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(red = 0.14f, green = 0.05f, blue = 0f, alpha = 0.25f))
            )
        }

        // Shared exact above-slider anchor: visual center of timeline slider track + 14dp
        val layoutDensity = LocalDensity.current
        val minBottomMarginDp = 12.dp
        val minBottomMarginPx = with(layoutDensity) { minBottomMarginDp.toPx() }
        val maxVerticalLiftPx = with(layoutDensity) {
            (containerH * 0.65f - minBottomMarginDp).coerceAtLeast(0.dp).toPx()
        }
        val fallbackSliderTrackCenterFromBottomPx = with(layoutDensity) { 92.dp.toPx() }
        val cachedOrientationSliderCenterPx = if (isLandscape) {
            landscapeSliderTrackCenterFromBottomPx
        } else {
            portraitSliderTrackCenterFromBottomPx
        }
        val effectiveSliderTrackCenterFromBottomPx = when {
            cachedOrientationSliderCenterPx > 0f -> cachedOrientationSliderCenterPx
            sliderTrackCenterFromBottomPx > 0f -> sliderTrackCenterFromBottomPx
            else -> fallbackSliderTrackCenterFromBottomPx
        }
        val hudAboveSliderBottomPx = effectiveSliderTrackCenterFromBottomPx + with(layoutDensity) { 14.dp.toPx() }

        val userSubtitlePosFraction = subtitleCustomization.subtitleVerticalPosition.coerceIn(0f, 1.0f)
        val userSubtitleBottomOffsetPx = minBottomMarginPx + (maxVerticalLiftPx * userSubtitlePosFraction)
        val hudLiftDeltaPx = (maxOf(userSubtitleBottomOffsetPx, hudAboveSliderBottomPx) - userSubtitleBottomOffsetPx)
            .coerceAtLeast(0f)
        val sharedLiftPx = hudLiftDeltaPx
        val hudTransition = updateTransition(targetState = showFullHud, label = "controlsHudTransition")
        val subtitleLiftProgressState = hudTransition.animateFloat(
            transitionSpec = {
                if (targetState) {
                    tween(durationMillis = 220, easing = FastOutSlowInEasing)
                } else {
                    tween(durationMillis = 180, easing = FastOutSlowInEasing)
                }
            },
            label = "subtitleHudLiftProgress"
        ) { isVisible -> if (isVisible) 1f else 0f }

        val hudBottomClearanceFraction = if (viewportHeightPx > 0) {
            (1f - (hudAboveSliderBottomPx / viewportHeightPx.toFloat())).coerceIn(0.58f, 0.72f)
        } else {
            com.example.player.OnyxBitmapCueTransformer.DEFAULT_HUD_BOTTOM_CLEARANCE_FRACTION
        }
        LaunchedEffect(
            showFullHud,
            subtitleCustomization.fontSizeSp,
            subtitleCustomization.subtitleVerticalPosition,
            hudBottomClearanceFraction
        ) {
            playerEngine.updateBitmapSubtitlePresentation(
                customization = subtitleCustomization,
                isHudVisible = showFullHud,
                hudBottomClearanceFraction = hudBottomClearanceFraction
            )
        }

        // 3. LIVE 60FPS BUILT-IN SUBTITLE OVERLAY LAYER (Scoped leaf composable + 144Hz GPU-only just-above-slider lift)
        // Z-Order: zIndex(10f) stays strictly ABOVE bottom dark HUD scrim (zIndex 5f),
        // and strictly BELOW notification pills (zIndex 15f), right-side menus (zIndex 20f), and Customization modal (zIndex 25f).
        // Suppress stale subtitle cues while actively scrubbing so captions never flash during rapid drags
        if (subtitlesEnabled && !isSystemPipMode && !isAnyScrubbing) {
            BitmapSubtitleOverlayLeaf(
                playerEngine = playerEngine,
                customization = subtitleCustomization,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(9f)
            )
            LiveSubtitleOverlayLeaf(
                playerEngine = playerEngine,
                customization = subtitleCustomization,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(10f)
                    .padding(
                        bottom = minBottomMarginDp,
                        start = 24.dp,
                        end = 24.dp
                    )
                    .graphicsLayer {
                        val pos = subtitleCustomization.subtitleVerticalPosition.coerceIn(0f, 1.0f)
                        translationY = -(maxVerticalLiftPx * pos) - (sharedLiftPx * subtitleLiftProgressState.value)
                    }
            )
        }

        // 3B. STATS FOR NERDS / CODEC TELEMETRY FLOATING GLASS HUD (SURFACEVIEW-SAFE, TOP-LEFT SAFE AREA)
        StatsForNerdsOverlayLeaf(
            playerEngine = playerEngine,
            visible = statsForNerdsEnabled && !isSystemPipMode,
            onDismiss = { playerEngine.setStatsForNerdsEnabled(false) },
            modifier = Modifier
                .align(Alignment.TopStart)
                .zIndex(14f)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(
                    top = if (showFullHud) 116.dp else 14.dp,
                    start = 16.dp,
                    end = 16.dp
                )
        )

        // HUD-Aware Smooth Dynamic Sizing for Vertical Volume (left) & Brightness (right) Slider Pills
        // Hoisted outside meter visibility blocks so pills appear pre-sized on Frame 1 with zero pop-in
        val originalPillHeightDp = defaultVerticalMeterHeightDp(globalSettings.playerControlsTheme)
        val hasMeasuredCorridor = rootHeightPx > 0 &&
            cachedRibbonDiscBottomYPx > 0f &&
            sliderTrackCenterFromBottomPx > 0f

        val cinemaDockExtraTopClearanceDp = if (
            globalSettings.playerControlsTheme == PlayerControlsTheme.CINEMA_DOCK
        ) {
            12.dp
        } else {
            0.dp
        }

        val hudFittedMeterGeometry = remember(
            rootHeightPx,
            cachedRibbonDiscBottomYPx,
            sliderTrackCenterFromBottomPx,
            originalPillHeightDp,
            cinemaDockExtraTopClearanceDp,
            layoutDensity.density
        ) {
            computeHudFittedMeterGeometry(
                rootHeightPx = rootHeightPx.toFloat(),
                cachedRibbonDiscBottomYPx = cachedRibbonDiscBottomYPx,
                cachedSliderCenterFromBottomPx = sliderTrackCenterFromBottomPx,
                originalPillHeightDp = originalPillHeightDp,
                densityPxPerDp = layoutDensity.density,
                extraTopClearanceDp = cinemaDockExtraTopClearanceDp
            )
        }

        val expandedPillHeightDp = expandedVerticalMeterHeightDp(
            theme = globalSettings.playerControlsTheme,
            barSize = gestureConfig.gestureBarSize,
            viewportHeightPx = rootHeightPx.toFloat(),
            densityPxPerDp = layoutDensity.density
        )
        val shouldCompactMeters = showFullHud && isLandscape && hasMeasuredCorridor
        val isMeterExpandedState = !showFullHud
        val targetMeterHeightDp = when {
            shouldCompactMeters -> hudFittedMeterGeometry.heightDp
            isMeterExpandedState -> expandedPillHeightDp
            else -> originalPillHeightDp
        }
        val targetMeterShiftYPx = if (shouldCompactMeters) hudFittedMeterGeometry.shiftYPx else 0f
        val targetMeterExpandProgress = if (isMeterExpandedState) 1f else 0f

        val meterAnimSpecFloat = remember { tween<Float>(durationMillis = 240, easing = FastOutSlowInEasing) }
        val meterAnimSpecDp = remember { tween<Dp>(durationMillis = 240, easing = FastOutSlowInEasing) }

        val animatedMeterHeightDp by animateDpAsState(
            targetValue = targetMeterHeightDp,
            animationSpec = meterAnimSpecDp,
            label = "meterHeight"
        )
        val animatedMeterShiftYPx by animateFloatAsState(
            targetValue = targetMeterShiftYPx,
            animationSpec = meterAnimSpecFloat,
            label = "meterShiftY"
        )
        val animatedMeterExpandProgress by animateFloatAsState(
            targetValue = targetMeterExpandProgress,
            animationSpec = meterAnimSpecFloat,
            label = "meterExpandProgress"
        )

        // 4. UNIFIED ZERO-BUG CROSS-SCREEN GESTURE ENGINE LAYER
        CrossScreenGestureLayer(
            isLocked = isLocked,
            isPlaying = isPlaying,
            isRibbonZoneActive = showFullHud && displaySettings.showQuickShortcutsRibbon,
            isRibbonExpanded = isRibbonExpanded,
            collapsedRibbonMaxWidthPx = collapsedRibbonMaxWidthPx,
            isAnyOverlayMenuOpen = isAnyOverlayMenuOpen,
            lastOverlayDismissRealtimeMsExternal = lastOverlayDismissRealtimeMs,
            onDismissOverlayMenu = {
                activeRightDrawer = ActiveRightDrawer.NONE
                activeModal = ActivePlayerModal.NONE
                showNetworkStreamDialog = false
                lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
            },
            currentPositionMsProvider = {
                val now = android.os.SystemClock.elapsedRealtime()
                when {
                    isAnyScrubbing -> scrubPreviewPositionMsState.longValue
                    timelineClock.pendingSeekTargetMs >= 0L && now < timelineClock.seekLockUntilRealtimeMs ->
                        timelineClock.pendingSeekTargetMs
                    else -> (exoPlayer?.currentPosition ?: playerEngine.currentPositionMs.value).coerceAtLeast(0L)
                }
            },
            durationMs = durationMs,
            virtualVolume = virtualVolume,
            isBoostEnabled = isBoostEnabled,
            virtualBrightness = activeVirtualBrightness,
            applyWindowBrightnessOverride = globalSettings.rememberState.screenBrightness || hasUserAdjustedBrightness,
            gestureConfig = gestureConfig,
            playerControlsTheme = globalSettings.playerControlsTheme,
            accentColor = onyxTheme.cinemaSafeAccent,
            viewportWidthPx = videoViewportWf,
            viewportHeightPx = videoViewportHf,
            videoDisplayWidthPx = videoDisplayW,
            videoDisplayHeightPx = videoDisplayH,
            fitVideoDisplayWidthPx = if (
                aspectRatioMode == AspectRatioMode.FILL_CROP ||
                aspectRatioMode == AspectRatioMode.ORIGINAL_100
            ) {
                fitVideoDisplayW
            } else {
                videoDisplayW
            },
            fitVideoDisplayHeightPx = if (
                aspectRatioMode == AspectRatioMode.FILL_CROP ||
                aspectRatioMode == AspectRatioMode.ORIGINAL_100
            ) {
                fitVideoDisplayH
            } else {
                videoDisplayH
            },
            zoomScale = zoomScale,
            zoomOffsetX = zoomOffsetX,
            zoomOffsetY = zoomOffsetY,
            onBeginPinchZoom = {
                val isUniformAspectMode = aspectRatioMode == AspectRatioMode.FILL_CROP ||
                    aspectRatioMode == AspectRatioMode.ORIGINAL_100
                if (isUniformAspectMode) {
                    val handoffScale = (baseScaleX * zoomScale).coerceIn(0.25f, 8.0f)
                    suppressNextAspectModeReset = true
                    playerEngine.setAspectRatioMode(
                        mode = AspectRatioMode.FIT,
                        isLandscape = liveViewportW > liveViewportH
                    )
                    zoomScale = handoffScale
                    val renderedW = fitVideoDisplayW * handoffScale
                    val renderedH = fitVideoDisplayH * handoffScale
                    val maxPanX = if (renderedW > videoViewportWf) (renderedW - videoViewportWf) * 0.5f else 0f
                    val maxPanY = if (renderedH > videoViewportHf) (renderedH - videoViewportHf) * 0.5f else 0f
                    if (!gestureConfig.pinchZoomAndPanEnabled || (maxPanX <= 0f && maxPanY <= 0f)) {
                        zoomOffsetX = 0f
                        zoomOffsetY = 0f
                    } else {
                        zoomOffsetX = if (maxPanX > 0f) zoomOffsetX.coerceIn(-maxPanX, maxPanX) else 0f
                        zoomOffsetY = if (maxPanY > 0f) zoomOffsetY.coerceIn(-maxPanY, maxPanY) else 0f
                    }
                    handoffScale
                } else {
                    zoomScale.coerceIn(0.25f, 8.0f)
                }
            },
            onZoomChange = { scale, offX, offY ->
                if (!gestureConfig.pinchZoomEnabled) {
                    zoomScale = 1.0f
                    zoomOffsetX = 0f
                    zoomOffsetY = 0f
                } else {
                    val clampedScale = scale.coerceIn(0.25f, 8.0f)
                    zoomScale = clampedScale
                    if (!gestureConfig.pinchZoomAndPanEnabled) {
                        zoomOffsetX = 0f
                        zoomOffsetY = 0f
                    } else {
                        val liveMode = playerEngine.aspectRatioMode.value
                        val (liveBaseX, liveBaseY) = computeAspectRatioScale(
                            mode = liveMode,
                            viewportW = videoViewportWf,
                            viewportH = videoViewportHf,
                            videoDisplayW = nativeDisplayW,
                            videoH = nativeDisplayH,
                            fittedW = rawFitVideoDisplayW,
                            fittedH = rawFitVideoDisplayH
                        )
                        val rawPanBaseW = rawFitVideoDisplayW * liveBaseX
                        val rawPanBaseH = rawFitVideoDisplayH * liveBaseY
                        val panBaseW = if (isQuarterTurnRotated) rawPanBaseH else rawPanBaseW
                        val panBaseH = if (isQuarterTurnRotated) rawPanBaseW else rawPanBaseH
                        val renderedW = panBaseW * clampedScale
                        val renderedH = panBaseH * clampedScale
                        val maxPanX = if (renderedW > videoViewportWf) (renderedW - videoViewportWf) * 0.5f else 0f
                        val maxPanY = if (renderedH > videoViewportHf) (renderedH - videoViewportHf) * 0.5f else 0f
                        zoomOffsetX = if (maxPanX > 0f) offX.coerceIn(-maxPanX, maxPanX) else 0f
                        zoomOffsetY = if (maxPanY > 0f) offY.coerceIn(-maxPanY, maxPanY) else 0f
                    }
                }
            },
            onZoomEnd = { finalScale ->
                viewModel.saveManualZoomScale(
                    uriString = currentVideo?.uri?.toString(),
                    scale = finalScale,
                    isVaultVideo = isPlayingFromVaultState
                )
            },
            onResetZoom = {
                zoomScale = 1.0f
                zoomOffsetX = 0f
                zoomOffsetY = 0f
                viewModel.saveManualZoomScale(
                    uriString = currentVideo?.uri?.toString(),
                    scale = 1.0f,
                    isVaultVideo = isPlayingFromVaultState
                )
            },
            onToggleFitCropZoom = {
                val next = if (aspectRatioMode == AspectRatioMode.FIT) {
                    AspectRatioMode.FILL_CROP
                } else {
                    AspectRatioMode.FIT
                }
                playerEngine.setAspectRatioMode(next, isLandscape = isLandscape)
                onUserSwitchedAspectRatio(next)
            },
            onQuickLockScreen = {
                isLocked = true
                isHudVisible = false
                showLockedPadlock = true
                activeRightDrawer = ActiveRightDrawer.NONE
                playerEngine.showGlassToast(localizedContext.getString(R.string.player_screen_locked))
            },
            onSingleTapHudToggle = {
                if (activeRightDrawer != ActiveRightDrawer.NONE || activeModal != ActivePlayerModal.NONE || showNetworkStreamDialog) {
                    activeRightDrawer = ActiveRightDrawer.NONE
                    activeModal = ActivePlayerModal.NONE
                    showNetworkStreamDialog = false
                    lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                } else if (isLocked) {
                    showLockedPadlock = !showLockedPadlock
                } else if (!isHudCustomizeMode) {
                    isHudVisible = !isHudVisible
                }
            },
            onTogglePlayPause = {
                isSeekBarScrubbing = false
                isHorizontalSwipeSeeking = false
                isTouchingSeekbar = false
                controlsInteractionNonce++
                playerEngine.togglePlayPause()
            },
            onSeekTo = { target ->
                controlsInteractionNonce++
                lockTimelineSeek(target)
                playerEngine.seekTo(target, preferPreviousSync = false)
            },
            onSeekRelative = { delta ->
                controlsInteractionNonce++
                val now = android.os.SystemClock.elapsedRealtime()
                val base = if (timelineClock.pendingSeekTargetMs >= 0L && now < timelineClock.seekLockUntilRealtimeMs) {
                    timelineClock.pendingSeekTargetMs
                } else {
                    (exoPlayer?.currentPosition ?: playerEngine.currentPositionMs.value).coerceAtLeast(0L)
                }
                val safeMax = maxOf(durationMs, timelineClock.durationMs, 1L)
                val target = (base + delta).coerceIn(0L, safeMax)
                lockTimelineSeek(target)
                playerEngine.seekTo(target, preferPreviousSync = delta < 0L)
            },
            onScrubStart = { initialPos, gestureWidthPx ->
                handleHorizontalSwipeScrubStart(initialPos, gestureWidthPx)
            },
            onScrubMove = { targetPos, shouldHwSeek ->
                handleHorizontalSwipeScrubMove(targetPos, shouldHwSeek)
            },
            onScrubEnd = { finalPos, canceled ->
                handleHorizontalSwipeScrubEnd(finalPos, canceled)
            },
            resolveSeekTargetMs = { target ->
                playerEngine.resolveEffectiveSeekTargetMs(target)
            },
            onVolumeChange = { vol -> playerEngine.setVirtualVolume(vol) },
            onBrightnessChange = { bright ->
                isBrightnessGestureActive = true
                hasUserAdjustedBrightness = true
                val clampedBright = bright.coerceIn(0f, 1.0f)
                activeVirtualBrightness = clampedBright
                viewModel.setVirtualBrightness(clampedBright)
                applyBrightnessState(clampedBright * 100f)
            },
            onBrightnessDragEnd = { finalBright ->
                isBrightnessGestureActive = false
                hasUserAdjustedBrightness = true
                val clampedBright = finalBright.coerceIn(0f, 1.0f)
                activeVirtualBrightness = clampedBright
                viewModel.setVirtualBrightness(clampedBright)
                applyBrightnessState(clampedBright * 100f)
            },
            onSpeedHoldChange = { active, mult ->
                isSpeedHoldPillVisible = active
                playerEngine.setSpeedHold(active, mult)
            },
            verticalMeterHeightDp = animatedMeterHeightDp,
            verticalMeterShiftYPx = animatedMeterShiftYPx,
            verticalMeterExpandProgress = animatedMeterExpandProgress,
            suppressHorizontalSeekPill = true,
            modifier = Modifier.fillMaxSize()
        )

        // 5. Point 3: THEME-AWARE FLOATING SCREEN LOCK MEDALLION (All 7 PlayerControlsTheme Variants)
        val lockMedallionDensity = LocalDensity.current
        val lockMedallionLayoutDirection = LocalLayoutDirection.current
        val lockSafeDrawingInsets = WindowInsets.safeDrawing
        val lockSymmetricSafeStartDp = with(lockMedallionDensity) {
            val leftPx = lockSafeDrawingInsets.getLeft(this, lockMedallionLayoutDirection)
            val rightPx = lockSafeDrawingInsets.getRight(this, lockMedallionLayoutDirection)
            maxOf(leftPx, rightPx).toDp()
        }
        val isEdgeAlignedLandscape = isLandscape && globalSettings.edgeAlignedLandscapeHud
        val edgeAlignedPads = rememberEdgeAlignedLandscapePadding(enabled = isEdgeAlignedLandscape)
        val lockMedallionStartPadding = (
            if (isLandscape) lockSymmetricSafeStartDp.coerceAtLeast(24.dp) else lockSymmetricSafeStartDp
            ) + 36.dp

        AnimatedVisibility(
            visible = isLocked && showLockedPadlock && !isSystemPipMode,
            enter = fadeIn(spring(dampingRatio = 0.82f, stiffness = 380f)),
            exit = fadeOut(spring(dampingRatio = 0.82f, stiffness = 380f)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = lockMedallionStartPadding)
        ) {
            val medallionScale = remember { androidx.compose.animation.core.Animatable(1.0f) }
            val medallionScope = rememberCoroutineScope()
            val lockTheme = globalSettings.playerControlsTheme
            val lockAccent = onyxTheme.cinemaSafeAccent

            val handleUnlockClick: () -> Unit = {
                medallionScope.launch {
                    medallionScale.animateTo(
                        targetValue = 0.88f,
                        animationSpec = tween(durationMillis = 55)
                    )
                    medallionScale.animateTo(
                        targetValue = 1.08f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 550f)
                    )
                    medallionScale.animateTo(
                        targetValue = 1.0f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f)
                    )
                    isLocked = false
                    showLockedPadlock = false
                    isHudVisible = true
                    playerEngine.showGlassToast(localizedContext.getString(R.string.player_controls_unlocked))
                }
            }

            val scaleModifier = Modifier.graphicsLayer {
                scaleX = medallionScale.value
                scaleY = medallionScale.value
            }

            val padlockContent: @Composable () -> Unit = {
                // Custom crisp monochrome platinum vector Lock icon (22.dp) with subtle glowing silver keyhole accent
                Canvas(modifier = Modifier.size(22.dp)) {
                    val w = size.width
                    val h = size.height
                    val plat = Color(0xFFF5F7FA)

                    // Padlock shackle arch
                    val shackleW = w * 0.46f
                    val shackleH = h * 0.38f
                    val shackleLeft = (w - shackleW) / 2f
                    val shackleTop = h * 0.11f
                    drawArc(
                        color = plat,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(shackleLeft, shackleTop),
                        size = Size(shackleW, shackleH * 1.45f),
                        style = Stroke(width = 1.85.dp.toPx(), cap = StrokeCap.Round)
                    )
                    // Shackle vertical legs
                    val legStartY = shackleTop + shackleH * 0.72f
                    val bodyTop = h * 0.45f
                    drawLine(
                        color = plat,
                        start = Offset(shackleLeft, legStartY),
                        end = Offset(shackleLeft, bodyTop),
                        strokeWidth = 1.85.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = plat,
                        start = Offset(shackleLeft + shackleW, legStartY),
                        end = Offset(shackleLeft + shackleW, bodyTop),
                        strokeWidth = 1.85.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    // Precision beveled rounded lock body
                    val bodyW = w * 0.70f
                    val bodyH = h * 0.44f
                    val bodyLeft = (w - bodyW) / 2f
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFFFFFFFF), Color(0xFFD5DBE6))
                        ),
                        topLeft = Offset(bodyLeft, bodyTop),
                        size = Size(bodyW, bodyH),
                        cornerRadius = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx())
                    )

                    // Subtle glowing silver keyhole accent
                    val keyCx = w / 2f
                    val keyCy = bodyTop + bodyH * 0.44f
                    drawCircle(
                        color = Color(0xFF141820),
                        radius = 1.8.dp.toPx(),
                        center = Offset(keyCx, keyCy)
                    )
                    drawCircle(
                        color = Color(0x66FFFFFF),
                        radius = 3.2.dp.toPx(),
                        center = Offset(keyCx, keyCy),
                        style = Stroke(width = 0.7.dp.toPx())
                    )
                    drawLine(
                        color = Color(0xFF141820),
                        start = Offset(keyCx, keyCy + 1.2.dp.toPx()),
                        end = Offset(keyCx, bodyTop + bodyH * 0.76f),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            when (lockTheme) {
                PlayerControlsTheme.TACTILE_MATTE -> {
                    // 1. Tactile Matte: Exact preserved smoked-obsidian concentric double-ring tactile medallion
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(50.dp)
                            .then(scaleModifier)
                            .clip(CircleShape)
                            .background(Color(0xD90D0F14))
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0x28FFFFFF),
                                        Color(0x0AFFFFFF),
                                        Color.Transparent
                                    )
                                )
                            )
                            .border(
                                width = 1.2.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xB3FFFFFF),
                                        Color(0x26FFFFFF),
                                        Color(0x80FFFFFF)
                                    )
                                ),
                                shape = CircleShape
                            )
                            .clickable(onClick = handleUnlockClick)
                            .testTag("unlock_padlock_button")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .border(0.8.dp, Color(0x22FFFFFF), CircleShape)
                        ) {
                            padlockContent()
                        }
                    }
                }

                PlayerControlsTheme.DEFAULT_ONYX_CLASSIC -> {
                    // 2. Default Onyx Classic: Clean translucent dark circle with single subtle thin rim
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(52.dp)
                            .then(scaleModifier)
                            .clip(CircleShape)
                            .background(Color(0xD912141A))
                            .border(1.dp, Color(0x36FFFFFF), CircleShape)
                            .clickable(onClick = handleUnlockClick)
                            .testTag("unlock_padlock_button")
                    ) {
                        padlockContent()
                    }
                }

                PlayerControlsTheme.FROSTED_SQUIRCLE -> {
                    // 3. Frosted Squircle: Matching frosted dark squircle with top-to-bottom specular border
                    val squircleShape = RoundedCornerShape(16.dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(52.dp)
                            .then(scaleModifier)
                            .clip(squircleShape)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xDD202430), Color(0xD414161E))
                                )
                            )
                            .border(
                                width = 1.1.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.42f),
                                        Color.White.copy(alpha = 0.14f)
                                    )
                                ),
                                shape = squircleShape
                            )
                            .clickable(onClick = handleUnlockClick)
                            .testTag("unlock_padlock_button")
                    ) {
                        padlockContent()
                    }
                }

                PlayerControlsTheme.MINIMAL_WIREFRAME -> {
                    // 4. Minimal Wireframe: Ultra-faint hollow circle with crisp 1.25dp white wireframe outline
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(52.dp)
                            .then(scaleModifier)
                            .clip(CircleShape)
                            .background(Color(0x3306070A))
                            .border(1.25.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                            .clickable(onClick = handleUnlockClick)
                            .testTag("unlock_padlock_button")
                    ) {
                        padlockContent()
                    }
                }

                PlayerControlsTheme.CINEMA_DOCK -> {
                    // 5. Cinema Dock: Matching dark glass mini-dock capsule with crisp dock rim & subtle inner disc
                    val dockCapsuleShape = RoundedCornerShape(22.dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .width(56.dp)
                            .height(50.dp)
                            .then(scaleModifier)
                            .clip(dockCapsuleShape)
                            .background(Color(0xE814161E))
                            .border(1.dp, lockAccent.copy(alpha = 0.45f), dockCapsuleShape)
                            .clickable(onClick = handleUnlockClick)
                            .testTag("unlock_padlock_button")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(0.7.dp, Color(0x1EFFFFFF), CircleShape)
                        ) {
                            padlockContent()
                        }
                    }
                }

                PlayerControlsTheme.SEGMENTED_PILL -> {
                    // 6. Segmented Pill: Compact horizontal stadium pill (64dp x 48dp) with matching dark fill & subtle rim
                    val pillShape = RoundedCornerShape(50)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .width(64.dp)
                            .height(48.dp)
                            .then(scaleModifier)
                            .clip(pillShape)
                            .background(Color(0xDE161822))
                            .border(1.dp, Color.White.copy(alpha = 0.24f), pillShape)
                            .clickable(onClick = handleUnlockClick)
                            .testTag("unlock_padlock_button")
                    ) {
                        padlockContent()
                    }
                }

                PlayerControlsTheme.DYNAMIC_ACCENT_GLOW -> {
                    // 7. Dynamic Accent Glow: Dark translucent circle with clip-free circular halo and clean dark interior
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .then(scaleModifier)
                            .size(68.dp)
                            .drawBehind {
                                val haloRadius = size.minDimension / 2f
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        0.00f to Color.Transparent,
                                        0.74f to Color.Transparent,
                                        0.79f to lockAccent.copy(alpha = 0.28f),
                                        0.89f to lockAccent.copy(alpha = 0.10f),
                                        0.96f to lockAccent.copy(alpha = 0.02f),
                                        1.00f to Color.Transparent,
                                        center = center,
                                        radius = haloRadius
                                    ),
                                    radius = haloRadius,
                                    center = center
                                )
                            }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Color(0xE811131B))
                                .drawBehind {
                                    val r = size.minDimension / 2f
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            0.00f to Color.Transparent,
                                            0.55f to Color.Transparent,
                                            0.85f to lockAccent.copy(alpha = 0.10f),
                                            1.00f to lockAccent.copy(alpha = 0.22f),
                                            center = center,
                                            radius = r
                                        ),
                                        radius = r,
                                        center = center
                                    )
                                }
                                .border(1.4.dp, lockAccent.copy(alpha = 0.88f), CircleShape)
                                .clickable(onClick = handleUnlockClick)
                                .testTag("unlock_padlock_button")
                        ) {
                            padlockContent()
                        }
                    }
                }

                PlayerControlsTheme.PURE_GLASS -> {
                    // 8. Pure Glass: Curved optical-glass lock medallion with directional specular rim,
                    // top crescent highlight, and tactile press catchlight
                    val glow = LocalOnyxThemeState.current.borderGlowIntensity.coerceIn(0f, 1f)
                    val unlockInteraction = remember { MutableInteractionSource() }
                    val unlockPressed by unlockInteraction.collectIsPressedAsState()
                    val unlockPressScale by animateFloatAsState(
                        targetValue = if (unlockPressed) 0.93f else 1f,
                        animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
                        label = "pureGlassUnlockScale"
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(52.dp)
                            .graphicsLayer {
                                scaleX = medallionScale.value * unlockPressScale
                                scaleY = medallionScale.value * unlockPressScale
                            }
                            .pureGlassHudDisc(
                                glowIntensity = glow,
                                isLit = false,
                                isPressed = unlockPressed,
                                isHero = true
                            )
                            .clickable(
                                interactionSource = unlockInteraction,
                                indication = null,
                                onClick = handleUnlockClick
                            )
                            .testTag("unlock_padlock_button")
                    ) {
                        padlockContent()
                    }
                }

                PlayerControlsTheme.MATERIAL_EXPRESSIVE -> {
                    // 9. Material Expressive: Borderless solo cinema-charcoal lock circle with tactile spring
                    val unlockInteraction = remember { MutableInteractionSource() }
                    val unlockPressed by unlockInteraction.collectIsPressedAsState()
                    val unlockPressScale by animateFloatAsState(
                        targetValue = if (unlockPressed) 0.93f else 1f,
                        animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
                        label = "m3eUnlockScale"
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(52.dp)
                            .graphicsLayer {
                                scaleX = medallionScale.value * unlockPressScale
                                scaleY = medallionScale.value * unlockPressScale
                            }
                            .clip(CircleShape)
                            .background(M3eSoloButtonFill)
                            .clickable(
                                interactionSource = unlockInteraction,
                                indication = ripple(bounded = true, color = Color.White),
                                onClick = handleUnlockClick
                            )
                            .testTag("unlock_padlock_button")
                    ) {
                        padlockContent()
                    }
                }

                PlayerControlsTheme.ENDE -> {
                    // 10. Ende: Twilight-navy circle with antique staff-gold hairline & crystal lock shimmer (locked-only)
                    val ende = com.example.ui.theme.DefaultEndeHudTokens
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(50.dp)
                            .then(scaleModifier)
                    ) {
                        EndeCrystalLockAccent(
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer {
                                    scaleX = 1.14f
                                    scaleY = 1.14f
                                }
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .matchParentSize()
                                .clip(CircleShape)
                                .background(ende.capsuleFill)
                                .border(
                                    width = ende.capsuleBorderWidth,
                                    color = ende.capsuleBorder,
                                    shape = CircleShape
                                )
                                .clickable(onClick = handleUnlockClick)
                                .testTag("unlock_padlock_button")
                        ) {
                            padlockContent()
                        }
                    }
                }
            }
        }

        // 5B. STAGE 3 LIVE DECODER & FRAME RATE DEBUG OVERLAY (Scoped leaf composable)
        AnimatedVisibility(
            visible = globalSettings.liveDecoderDebugOverlay && !isSystemPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(
                    top = if (showFullHud) 124.dp else 14.dp,
                    start = 16.dp
                )
        ) {
            LiveDecoderTelemetryLeaf(
                playerEngine = playerEngine,
                decoderBadge = activeDecoder.badge,
                resolutionBadge = "${videoWidth}x${videoHeight}"
            )
        }

        // 5C. STAGE 3 ASK EVERY TIME RESUME BANNER
        AnimatedVisibility(
            visible = pendingResumePromptPosMs != null && !isSystemPipMode,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = if (showFullHud) 124.dp else 18.dp)
        ) {
            val resumeMs = pendingResumePromptPosMs ?: 0L
            AskEveryTimeResumeBanner(
                positionMs = resumeMs,
                onConfirmResume = { playerEngine.confirmResumeFromPrompt() },
                onStartOver = { playerEngine.dismissResumePromptAndStartOver() }
            )
        }

        // 6. TOP GRADIENT GLASS BAR + INDEPENDENT FLOATING QUICK-ACTION RIBBON (SECTIONS 7 & 8)
        val isTopControlsVisibleOrAnimating by remember(showFullHud) {
            derivedStateOf { showFullHud || subtitleLiftProgressState.value > 0.001f }
        }
        if (isTopControlsVisibleOrAnimating) {
            LaunchedEffect(showFullHud, hudTransition.currentState, hudTransition.targetState) {
                if (showFullHud && hudTransition.currentState && hudTransition.targetState) {
                    updateCachedRibbonDiscBottom()
                }
            }
            val hudAlpha = globalSettings.hudGlassStyle.alpha
            val topCutoutInsets = WindowInsets.displayCutout
            val topStatusInsets = WindowInsets.statusBars
            val topStatusIgnoringVisInsets = WindowInsets.statusBarsIgnoringVisibility
            val topLayoutDirection = LocalLayoutDirection.current
            val topCutoutLeftDp = with(layoutDensity) { topCutoutInsets.getLeft(layoutDensity, topLayoutDirection).toDp() }
            val topCutoutRightDp = with(layoutDensity) { topCutoutInsets.getRight(layoutDensity, topLayoutDirection).toDp() }
            val topSymmetricCutoutDp = maxOf(topCutoutLeftDp, topCutoutRightDp)
            val topHudHorizontalPadDp = if (isLandscape) {
                maxOf(8.dp, topSymmetricCutoutDp - 6.dp)
            } else {
                maxOf(24.dp, topSymmetricCutoutDp + 8.dp)
            }
            val topStatusInsetDp = with(layoutDensity) { topStatusInsets.getTop(layoutDensity).toDp() }
            val topStatusIgnoringVisDp = with(layoutDensity) { topStatusIgnoringVisInsets.getTop(layoutDensity).toDp() }
            val topCutoutInsetDp = with(layoutDensity) { topCutoutInsets.getTop(layoutDensity).toDp() }
            val topHudSafeTopDp = maxOf(topStatusInsetDp, topStatusIgnoringVisDp, topCutoutInsetDp)
            val topControlsPaddingTopDp = if (globalSettings.hideStatusBarInPlayerControls) {
                maxOf(14.dp, topCutoutInsetDp + 6.dp)
            } else {
                topHudSafeTopDp + 8.dp
            }
            val fallbackTopControlsHeightPx = with(layoutDensity) {
                (topControlsPaddingTopDp + if (displaySettings.showQuickShortcutsRibbon) 104.dp else 48.dp).toPx()
            }
            val cachedOrientationTopHeightPx = if (isLandscape) {
                landscapeTopControlsHeightPx
            } else {
                portraitTopControlsHeightPx
            }
            val effectiveTopControlsHeightPx = when {
                cachedOrientationTopHeightPx > 0f -> cachedOrientationTopHeightPx
                cachedTopControlsHeightPx > 0f -> cachedTopControlsHeightPx
                else -> fallbackTopControlsHeightPx
            }
            val topScrimBrush = remember(hudAlpha) {
                Brush.verticalGradient(
                    0.0f to OledBlack.copy(alpha = hudAlpha),
                    0.52f to OledBlack.copy(alpha = hudAlpha * 0.48f),
                    1.0f to Color.Transparent
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .zIndex(5f)
                    .then(
                        if (!showFullHud || isAnyScrubbing) {
                            Modifier.pointerInput(showFullHud, isAnyScrubbing) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        event.changes.forEach { change ->
                                            if (!showFullHud || (change.pressed && !change.previousPressed)) {
                                                change.consume()
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Modifier
                        }
                    )
                    .onSizeChanged { size ->
                        if (size.height > 0) {
                            val measuredHeightPx = size.height.toFloat()
                            if (kotlin.math.abs(measuredHeightPx - cachedTopControlsHeightPx) > 0.5f) {
                                cachedTopControlsHeightPx = measuredHeightPx
                            }
                            if (isLandscape) {
                                if (kotlin.math.abs(measuredHeightPx - landscapeTopControlsHeightPx) > 0.5f) {
                                    landscapeTopControlsHeightPx = measuredHeightPx
                                }
                            } else {
                                if (kotlin.math.abs(measuredHeightPx - portraitTopControlsHeightPx) > 0.5f) {
                                    portraitTopControlsHeightPx = measuredHeightPx
                                }
                            }
                        }
                    }
                    .onGloballyPositioned { colCoords ->
                        topHudColumnCoords = colCoords
                        if (showFullHud && subtitleLiftProgressState.value >= 0.999f) {
                            updateCachedRibbonDiscBottom()
                        }
                    }
                    .drawBehind {
                        val scrimAlpha = (subtitleLiftProgressState.value * scrubHudFadeAlpha).coerceIn(0f, 1f)
                        if (scrimAlpha > 0.005f) {
                            drawRect(brush = topScrimBrush, alpha = scrimAlpha)
                        }
                    }
                    .padding(
                        start = if (isEdgeAlignedLandscape) edgeAlignedPads.first else topHudHorizontalPadDp,
                        end = if (isEdgeAlignedLandscape) edgeAlignedPads.second else topHudHorizontalPadDp,
                        top = topControlsPaddingTopDp,
                        bottom = 8.dp
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = subtitleLiftProgressState.value.coerceIn(0f, 1f)
                            translationY = -effectiveTopControlsHeightPx * (1f - p)
                            alpha = p * scrubHudFadeAlpha
                        }
                ) {
                // Top Row: Locked Back Button (←) + Video Title + 3 Swappable Top HUD Slots + Locked Three Dots (⋮)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (!displaySettings.showQuickShortcutsRibbon) {
                                Modifier.onGloballyPositioned { rowCoords ->
                                    ribbonDiscRowCoords = rowCoords
                                    if (showFullHud && subtitleLiftProgressState.value >= 0.999f) {
                                        updateCachedRibbonDiscBottom()
                                    }
                                }
                            } else {
                                Modifier
                            }
                        )
                ) {
                    // Permanently locked Back button (NO (-) badge in Customize Mode)
                    val isPureGlassControls = globalSettings.playerControlsTheme == PlayerControlsTheme.PURE_GLASS
                    val isM3eControls = globalSettings.playerControlsTheme == PlayerControlsTheme.MATERIAL_EXPRESSIVE
                    val topBarGlow = onyxTheme.borderGlowIntensity.coerceIn(0f, 1f)
                    val topBarAccent = onyxTheme.cinemaSafeAccent
                    val backInteraction = remember { MutableInteractionSource() }
                    val backPressed by backInteraction.collectIsPressedAsState()
                    val backScale by animateFloatAsState(
                        targetValue = if ((isPureGlassControls || isM3eControls) && backPressed) 0.93f else 1f,
                        animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
                        label = "pureGlassBackScale"
                    )
                    if (isPureGlassControls) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clickable(
                                    interactionSource = backInteraction,
                                    indication = null,
                                    onClick = handleExitPlayer
                                )
                                .testTag("player_back_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .graphicsLayer {
                                        scaleX = backScale
                                        scaleY = backScale
                                    }
                                    .pureGlassHudDisc(
                                        glowIntensity = topBarGlow,
                                        isLit = false,
                                        isPressed = backPressed,
                                        isHero = false,
                                        accentColor = topBarAccent
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.action_back),
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp)) // + 4.dp hitbox inset = 12.dp rim-to-title gap
                    } else if (isM3eControls) {
                        M3eTopBarIconButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            accentColor = topBarAccent,
                            m3PrimaryHint = onyxTheme.m3Primary,
                            interactionSource = backInteraction,
                            scale = backScale,
                            iconSize = 20.dp,
                            isLit = false,
                            insideCapsule = false,
                            testTag = "player_back_button",
                            onClick = handleExitPlayer
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        IconButton(
                            onClick = handleExitPlayer,
                            interactionSource = backInteraction,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("player_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Clean Top-Left Video Title ONLY
                    Text(
                        text = currentVideo?.title ?: "Onyx",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = if (isPureGlassControls) 6.dp else 8.dp) // + 4.dp hitbox inset = 10.dp title-to-rim gap in Pure Glass
                    )

                    // Top-Right Customizable HUD Slots: TOP_SLOT_1 (Audio ♪), TOP_SLOT_2 (Subtitles) + locked Three Dots (⋮)
                    val topSlots = listOf(
                        HudSlotPosition.TOP_SLOT_1,
                        HudSlotPosition.TOP_SLOT_2
                    )
                    val topButtonSize = when {
                        isPureGlassControls -> 40.dp
                        isM3eControls -> 42.dp
                        else -> 38.dp
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = when {
                            isPureGlassControls -> Arrangement.spacedBy(1.dp) // 4.dp + 1.dp + 4.dp = 9.dp exact rim-to-rim gap between 40.dp discs in 48.dp touch boxes
                            isM3eControls -> Arrangement.spacedBy(8.dp)
                            else -> Arrangement.Start
                        }
                    ) {
                    topSlots.forEach { slotPos ->
                        val assignedItem = effectiveHudSlots[slotPos]
                        CustomizableHudSlotView(
                            slotPosition = slotPos,
                            assignedItem = assignedItem,
                            isCustomizeMode = isHudCustomizeMode,
                            isSelectedTargetSlot = selectedEmptySlot == slotPos,
                            isHoveredByDrag = hoveredHudSlot == slotPos,
                            insideM3eCapsule = false,
                            activeDecoderBadge = activeDecoder.badge,
                            playbackSpeed = playbackSpeed,
                            loopMode = loopMode,
                            isMuted = isMuted,
                            isHighlighted = assignedItem != null && isQuickActionHighlighted(
                                item = assignedItem,
                                playbackSpeed = playbackSpeed,
                                isBackgroundPlay = isBackgroundPlay,
                                loopMode = loopMode,
                                isNightMode = isNightMode,
                                isShuffle = isShuffleEnabled,
                                isMuted = isMuted,
                                sleepActive = sleepTimerRemainingSec != null || sleepAtEndOfVideo,
                                abActive = abLoopVisualState == 2,
                                eqEnabled = eqEnabled,
                                audioDrawerOpen = activeRightDrawer == ActiveRightDrawer.AUDIO_TRACK || virtualVolume > 1f,
                                subtitleDrawerOpen = activeRightDrawer == ActiveRightDrawer.SUBTITLE || subtitlesEnabled
                            ),
                            abLoopState = abLoopVisualState,
                            buttonSize = topButtonSize,
                            iconSize = 19.dp,
                            onBoundsChanged = { rect -> hudSlotBounds[slotPos] = rect },
                            onExecuteItem = { item -> executeQuickOrHudAction(item) },
                            onRemoveToRibbon = {
                                draftHudSlots = draftHudSlots.toMutableMap().apply { put(slotPos, null) }
                                selectedEmptySlot = slotPos
                            },
                            onSelectEmptySlot = {
                                selectedEmptySlot = slotPos
                            },
                            onDragStartInRoot = { item, rootPos ->
                                activeDraggedHudItem = item
                                activeDragFingerRootOffset = rootPos
                            },
                            onDragMoveInRoot = { rootPos ->
                                activeDragFingerRootOffset = rootPos
                            },
                            onDropAtRootPosition = { rootPoint ->
                                activeDraggedHudItem = null
                                val targetSlot = hudSlotBounds.entries.firstOrNull { (_, rect) ->
                                    rect.inflate(26f).contains(rootPoint)
                                }?.key
                                when {
                                    targetSlot != null && targetSlot != slotPos -> {
                                        val mutable = draftHudSlots.toMutableMap()
                                        val cur = mutable[slotPos]
                                        val dest = mutable[targetSlot]
                                        mutable[targetSlot] = cur
                                        mutable[slotPos] = dest
                                        draftHudSlots = mutable
                                        selectedEmptySlot = null
                                    }
                                    rootPoint.y > (hudSlotBounds[slotPos]?.bottom ?: 0f) + 32f -> {
                                        draftHudSlots = draftHudSlots.toMutableMap().apply { put(slotPos, null) }
                                        selectedEmptySlot = slotPos
                                    }
                                }
                            }
                        )
                    }

                    // Permanently locked 3-Dots (⋮) Power Grid Popover Trigger
                    val moreInteraction = remember { MutableInteractionSource() }
                    val morePressed by moreInteraction.collectIsPressedAsState()
                    val moreScale by animateFloatAsState(
                        targetValue = if ((isPureGlassControls || isM3eControls) && morePressed) 0.93f else 1f,
                        animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
                        label = "pureGlassMoreScale"
                    )
                    if (isPureGlassControls) {
                        val isMoreLit = activeRightDrawer == ActiveRightDrawer.MORE_POWER_GRID
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clickable(
                                    interactionSource = moreInteraction,
                                    indication = null
                                ) {
                                    activeRightDrawer = if (isMoreLit) {
                                        ActiveRightDrawer.NONE
                                    } else {
                                        ActiveRightDrawer.MORE_POWER_GRID
                                    }
                                }
                                .testTag("player_more_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .graphicsLayer {
                                        scaleX = moreScale
                                        scaleY = moreScale
                                    }
                                    .pureGlassHudDisc(
                                        glowIntensity = topBarGlow,
                                        isLit = isMoreLit,
                                        isPressed = morePressed,
                                        isHero = false,
                                        accentColor = topBarAccent
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = stringResource(R.string.cd_more_controls),
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    } else if (isM3eControls) {
                        val isMoreLit = activeRightDrawer == ActiveRightDrawer.MORE_POWER_GRID
                        M3eTopBarIconButton(
                            icon = Icons.Default.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_controls),
                            accentColor = topBarAccent,
                            m3PrimaryHint = onyxTheme.m3Primary,
                            interactionSource = moreInteraction,
                            scale = moreScale,
                            iconSize = 19.dp,
                            isLit = isMoreLit,
                            insideCapsule = false,
                            testTag = "player_more_button",
                            onClick = {
                                activeRightDrawer = if (isMoreLit) {
                                    ActiveRightDrawer.NONE
                                } else {
                                    ActiveRightDrawer.MORE_POWER_GRID
                                }
                            }
                        )
                    } else {
                        IconButton(
                            onClick = {
                                activeRightDrawer = if (activeRightDrawer == ActiveRightDrawer.MORE_POWER_GRID) {
                                    ActiveRightDrawer.NONE
                                } else {
                                    ActiveRightDrawer.MORE_POWER_GRID
                                }
                            },
                            interactionSource = moreInteraction,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("player_more_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.cd_more_controls),
                                tint = if (activeRightDrawer == ActiveRightDrawer.MORE_POWER_GRID) {
                                    Color.White
                                } else {
                                    Color(0xFFD0D0D6)
                                },
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    }
                }

                // SECTION 1: QUICK RIBBON — REVERSE-INDEXED 1:1 SWIPE-RIGHT-TO-OPEN & SWIPE-LEFT-TO-CLOSE
                // - Single persistent horizontally scrollable container (`Row` with `rememberScrollState`) that never unmounts or swaps
                // - Left/Leading Items (Indices 0 .. N-6): Secondary tools (`Night Mode`, `Customize`, `Shuffle`, `Mute`, `Sleep Timer`, `A-B Repeat`, `Equalizer`)
                // - Right/Trailing Items (Last 5 Indices): Primary tools (`1.0x Speed`, `Screenshot`, `Background Play`, `Screen Rotation`, `Loop`)
                // - Collapsed State (`scrollState.value == scrollState.maxValue`): Secondary tools sit off-screen to the left, 5 primary tools sit at the left edge followed by `>`
                // - Swiping Right or Tapping `>` decreases `scrollState.value` toward 0 at 1:1 finger speed, gliding the 5 primary icons rightward while secondary tools enter from the left
                // - Swiping Left back to `scrollState.maxValue` slides secondary icons off the left edge, settles the 5 primary icons at the left edge, fades out labels, and fades `>` back in
                if (displaySettings.showQuickShortcutsRibbon) {
                    Spacer(modifier = Modifier.height(8.dp))

                    val activeRibbonSource = if (isHudCustomizeMode) draftRibbonOrder else pinnedRibbonItems
                    val orderedRibbonTools = remember(activeRibbonSource, effectiveHudSlots) {
                        normalizeRibbonOrder(activeRibbonSource, effectiveHudSlots)
                    }

                    val primaryTools = remember(orderedRibbonTools) {
                        orderedRibbonTools.take(5)
                    }
                    val secondaryTools = remember(orderedRibbonTools) {
                        orderedRibbonTools.drop(5)
                    }
                    // Single continuous reverse-indexed list: [0 .. N-6 = secondaryTools] + [Last 5 = primaryTools]
                    val reverseIndexedRibbonTools = remember(secondaryTools, primaryTools) {
                        secondaryTools + primaryTools
                    }

                    // Initialize scrollState to a large value so Compose clamps it to `scrollState.maxValue` on Frame 0
                    val scrollState = rememberScrollState(initial = 100_000)
                    var hasInitializedCollapsedAnchor by remember { mutableStateOf(false) }

                    LaunchedEffect(scrollState.maxValue) {
                        if (scrollState.maxValue == Int.MAX_VALUE) return@LaunchedEffect
                        if (scrollState.maxValue > 0 && !hasInitializedCollapsedAnchor) {
                            scrollState.scrollTo(scrollState.maxValue)
                            hasInitializedCollapsedAnchor = true
                        } else if (scrollState.maxValue > 0 && !isRibbonExpanded && !scrollState.isScrollInProgress) {
                            scrollState.scrollTo(scrollState.maxValue)
                        }
                    }

                    val density = LocalDensity.current
                    val fadeThresholdPx = with(density) { 96.dp.toPx() }.coerceAtLeast(1f)
                    val isRibbonMeasured = scrollState.maxValue != Int.MAX_VALUE
                    val effectiveFadeThresholdPx = if (isRibbonMeasured && scrollState.maxValue > 0) {
                        minOf(fadeThresholdPx, scrollState.maxValue.toFloat()).coerceAtLeast(1f)
                    } else {
                        fadeThresholdPx
                    }
                    val isCurrentlyExpanded = isRibbonMeasured && scrollState.maxValue > 0 && scrollState.value < (scrollState.maxValue - 8)

                    LaunchedEffect(isCurrentlyExpanded) {
                        if (isRibbonExpanded != isCurrentlyExpanded) {
                            isRibbonExpanded = isCurrentlyExpanded
                        }
                    }

                    val expandProgress = if (isRibbonMeasured && scrollState.maxValue > 0) {
                        ((scrollState.maxValue - scrollState.value).toFloat() / effectiveFadeThresholdPx).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val expandArrowAlpha = (1f - expandProgress).coerceIn(0f, 1f)

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .wrapContentHeight()
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.ModulateAlpha
                            }
                            .onGloballyPositioned { coords ->
                                ribbonContainerBounds = coords.boundsInRoot()
                            }
                    ) {
                        val ribbonViewportWidthDp = maxWidth
                        val activeControlsTheme = globalSettings.playerControlsTheme
                        val isCinemaDockRibbon = activeControlsTheme == PlayerControlsTheme.CINEMA_DOCK
                        val isM3eRibbon = activeControlsTheme == PlayerControlsTheme.MATERIAL_EXPRESSIVE
                        val isCapsuleRibbon = isCinemaDockRibbon
                        val expandBtnSpec = resolveRibbonButtonSpec(
                            controlsTheme = activeControlsTheme,
                            isLit = false,
                            isAbPendingA = false,
                            isAbLoopActiveItem = false,
                            userAccentColor = onyxTheme.cinemaSafeAccent,
                            m3PrimaryHint = onyxTheme.m3Primary
                        )
                        val horizontalPadDp = when {
                            isCinemaDockRibbon -> 8.dp
                            isM3eRibbon -> 0.dp
                            else -> 4.dp
                        }
                        val verticalPadDp = when {
                            isCinemaDockRibbon -> 6.dp
                            else -> 0.dp
                        }
                        val itemSpacingDp = 8.dp
                        val ribbonItemStrideDp = 48.dp + itemSpacingDp
                        val totalToolCount = reverseIndexedRibbonTools.size

                        // Exact collapsed width: primary items + gaps + themed `>` button + symmetric horizontal padding
                        val collapsedClusterWidthDp = (
                            (primaryTools.size * 48).dp +
                                itemSpacingDp * primaryTools.size +
                                expandBtnSpec.width +
                                horizontalPadDp * 2
                            ).coerceAtMost(ribbonViewportWidthDp)
                        val collapsedClusterWidthPx = with(density) { collapsedClusterWidthDp.toPx() }
                        LaunchedEffect(collapsedClusterWidthPx) {
                            collapsedRibbonMaxWidthPx = collapsedClusterWidthPx + with(density) { 16.dp.toPx() }
                        }

                        // Exact expanded width hugging actual tools (no empty tail past last tool), bounded by safe viewport width
                        val expandedToolsContentWidthDp = if (totalToolCount > 0) {
                            (totalToolCount * 48).dp +
                                itemSpacingDp * (totalToolCount - 1) +
                                horizontalPadDp * 2
                        } else {
                            collapsedClusterWidthDp
                        }
                        val maxExpandedVisibleWidthDp = expandedToolsContentWidthDp
                            .coerceAtLeast(collapsedClusterWidthDp)
                            .coerceAtMost(ribbonViewportWidthDp)

                        val expandedToolsContentWidthPx = with(density) { expandedToolsContentWidthDp.toPx() }
                        val expectedScrollAnchorPx = with(density) { (ribbonItemStrideDp * secondaryTools.size).toPx() }
                        val arrowSlotWidthPx = with(density) { (itemSpacingDp + expandBtnSpec.width).toPx() }

                        // Restrict Row to collapsed width when collapsed, and strictly to maxExpandedVisibleWidthDp
                        // (never full-width empty void) when expanded while keeping scrollState.maxValue invariant
                        val activeRowWidthDp = if (isCurrentlyExpanded) {
                            maxExpandedVisibleWidthDp
                        } else {
                            collapsedClusterWidthDp
                        }
                        val trailingSpacerWidthDp =
                            (activeRowWidthDp - collapsedClusterWidthDp).coerceAtLeast(0.dp)
                        val cinemaDockAccent = onyxTheme.cinemaSafeAccent

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(itemSpacingDp),
                            modifier = Modifier
                                .width(activeRowWidthDp)
                                .wrapContentHeight()
                                .align(Alignment.CenterStart)
                                .drawWithContent {
                                    // Lock visual dock right edge 1:1 to the actual rightmost visible button + symmetric end padding
                                    val effectiveScrollPx = if (isRibbonMeasured && scrollState.maxValue > 0) {
                                        scrollState.value.toFloat()
                                    } else {
                                        expectedScrollAnchorPx
                                    }
                                    val arrowTrailingPx = arrowSlotWidthPx * expandArrowAlpha
                                    val clipRight = (expandedToolsContentWidthPx - effectiveScrollPx + arrowTrailingPx)
                                        .coerceIn(0f, size.width)

                                    if (isCapsuleRibbon) {
                                        val capsuleRadiusPx = 24.dp.toPx().coerceAtMost(size.height / 2f)
                                        val borderPx = 1.dp.toPx()
                                        val halfBorderPx = borderPx * 0.5f
                                        val capsuleFill = Color(0xD814161E)
                                        val capsuleStroke = cinemaDockAccent.copy(alpha = 0.42f)
                                        drawRoundRect(
                                            color = capsuleFill,
                                            topLeft = Offset.Zero,
                                            size = Size(clipRight, size.height),
                                            cornerRadius = CornerRadius(capsuleRadiusPx, capsuleRadiusPx)
                                        )
                                        val dockClipPath = Path().apply {
                                            addRoundRect(
                                                RoundRect(
                                                    left = 0f,
                                                    top = 0f,
                                                    right = clipRight,
                                                    bottom = size.height,
                                                    cornerRadius = CornerRadius(capsuleRadiusPx, capsuleRadiusPx)
                                                )
                                            )
                                        }
                                        clipPath(dockClipPath) {
                                            this@drawWithContent.drawContent()
                                        }
                                        drawRoundRect(
                                            color = capsuleStroke,
                                            topLeft = Offset(halfBorderPx, halfBorderPx),
                                            size = Size(
                                                (clipRight - borderPx).coerceAtLeast(0f),
                                                (size.height - borderPx).coerceAtLeast(0f)
                                            ),
                                            cornerRadius = CornerRadius(
                                                (capsuleRadiusPx - halfBorderPx).coerceAtLeast(2f),
                                                (capsuleRadiusPx - halfBorderPx).coerceAtLeast(2f)
                                            ),
                                            style = Stroke(width = borderPx)
                                        )
                                    } else {
                                        clipRect(
                                            left = 0f,
                                            top = 0f,
                                            right = clipRight,
                                            bottom = size.height
                                        ) {
                                            this@drawWithContent.drawContent()
                                        }
                                    }
                                }
                                .horizontalScroll(
                                    state = scrollState,
                                    enabled = true
                                )
                                .padding(
                                    horizontal = horizontalPadDp,
                                    vertical = verticalPadDp
                                )
                                .testTag(
                                    if (isCurrentlyExpanded) "quick_ribbon_expanded_container"
                                    else "quick_ribbon_collapsed_row"
                                )
                        ) {
                            reverseIndexedRibbonTools.forEachIndexed { ribbonIdx, item ->
                                val isActive = isQuickActionHighlighted(
                                    item = item,
                                    playbackSpeed = playbackSpeed,
                                    isBackgroundPlay = isBackgroundPlay,
                                    loopMode = loopMode,
                                    isNightMode = isNightMode,
                                    isShuffle = isShuffleEnabled,
                                    isMuted = isMuted,
                                    sleepActive = sleepTimerRemainingSec != null || sleepAtEndOfVideo,
                                    abActive = abLoopVisualState == 2,
                                    eqEnabled = eqEnabled,
                                    audioDrawerOpen = activeRightDrawer == ActiveRightDrawer.AUDIO_TRACK,
                                    subtitleDrawerOpen = activeRightDrawer == ActiveRightDrawer.SUBTITLE || subtitlesEnabled
                                )
                                ContinuousRibbonToolItem(
                                    item = item,
                                    expandProgress = expandProgress,
                                    isActive = isActive,
                                    isAccentHighlighted = (item == QuickActionItem.BACKGROUND_PLAY && isBackgroundPlay) ||
                                        (item == QuickActionItem.CUSTOMISE_ITEMS && isHudCustomizeMode),
                                    controlsTheme = globalSettings.playerControlsTheme,
                                    userAccentColor = onyxTheme.cinemaSafeAccent,
                                    playbackSpeed = playbackSpeed,
                                    activeDecoderBadge = activeDecoder.badge,
                                    loopMode = loopMode,
                                    isMuted = isMuted,
                                    abLoopState = abLoopVisualState,
                                    onClick = {
                                        if (item == QuickActionItem.CUSTOMISE_ITEMS) {
                                            draftHudSlots = hudSlotAssignments
                                            draftRibbonOrder = normalizeRibbonOrder(pinnedRibbonItems, hudSlotAssignments)
                                            isHudCustomizeMode = true
                                            isHudVisible = true
                                        } else {
                                            executeQuickOrHudAction(item)
                                        }
                                    },
                                    onDiscPositioned = if (ribbonIdx == reverseIndexedRibbonTools.lastIndex) {
                                        { discCoords ->
                                            ribbonDiscRowCoords = discCoords
                                            if (showFullHud && subtitleLiftProgressState.value >= 0.999f) {
                                                updateCachedRibbonDiscBottom()
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    modifier = Modifier
                                        .onGloballyPositioned { coords ->
                                            ribbonItemBounds[item] = coords.boundsInRoot()
                                        }
                                        .testTag(
                                            when {
                                                item == QuickActionItem.CUSTOMISE_ITEMS -> "ribbon_expanded_customise"
                                                isCurrentlyExpanded -> "ribbon_expanded_${item.id}"
                                                else -> "ribbon_collapsed_${item.id}"
                                            }
                                        )
                                )
                            }

                            // `>` Expand toggle button + trailing scroll-anchor spacer grouped in one child Row
                            // so Arrangement.spacedBy(8.dp) never adds an extra 8dp gap when expanding/collapsing
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    val expandInteraction = remember { MutableInteractionSource() }
                                    val expandPressed by expandInteraction.collectIsPressedAsState()
                                    val expandPressScale by animateFloatAsState(
                                        targetValue = if ((activeControlsTheme == PlayerControlsTheme.PURE_GLASS || isM3eRibbon) && expandPressed) 0.93f else 1f,
                                        animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
                                        label = "pureGlassExpandScale"
                                    )
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .width(expandBtnSpec.width)
                                            .height(expandBtnSpec.height)
                                            .graphicsLayer {
                                                alpha = expandArrowAlpha
                                                scaleX = expandPressScale
                                                scaleY = expandPressScale
                                            }
                                            .then(
                                                if (isM3eRibbon) Modifier.clip(CircleShape) else Modifier
                                            )
                                            .drawThemedRibbonButtonSurface(
                                                controlsTheme = activeControlsTheme,
                                                isRoundedRect = expandBtnSpec.isRoundedRect,
                                                cornerRadiusDp = expandBtnSpec.cornerRadius,
                                                coreFillColor = expandBtnSpec.coreFill,
                                                rimColor = expandBtnSpec.rimColor,
                                                rimWidthDp = expandBtnSpec.rimWidth,
                                                coreInsetDp = expandBtnSpec.coreInset,
                                                isLit = false,
                                                userAccentColor = onyxTheme.cinemaSafeAccent,
                                                glowIntensity = onyxTheme.borderGlowIntensity.coerceIn(0f, 1f),
                                                isPressed = expandPressed
                                            )
                                            .clickable(
                                                interactionSource = expandInteraction,
                                                indication = if (isM3eRibbon) ripple(bounded = true, color = Color.White) else null,
                                                enabled = expandArrowAlpha > 0.15f
                                            ) {
                                                uiScope.launch {
                                                    isRibbonExpanded = true
                                                    scrollState.animateScrollTo(
                                                        value = 0,
                                                        animationSpec = tween(
                                                            durationMillis = 320,
                                                            easing = FastOutSlowInEasing
                                                        )
                                                    )
                                                }
                                            }
                                            .testTag("ribbon_expand_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ChevronRight,
                                            contentDescription = stringResource(R.string.cd_expand_quick_tools),
                                            tint = expandBtnSpec.iconTint,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (expandProgress > 0.005f) {
                                        Spacer(modifier = Modifier.height(17.dp * expandProgress.coerceIn(0f, 1f)))
                                    }
                                }

                                // Trailing spacer keeps `scrollState.maxValue` invariant across collapsed/expanded widths
                                if (trailingSpacerWidthDp > 0.dp) {
                                    Spacer(modifier = Modifier.width(trailingSpacerWidthDp))
                                }
                            }
                        }
                    }
                }

                // Floating A-B Repeat Controller Pill
                FloatingAbRepeatPill(
                    visible = showAbControls || abPointAMs != null,
                    abPointAMs = abPointAMs,
                    abPointBMs = abPointBMs,
                    isLandscape = isLandscape,
                    isM3e = globalSettings.playerControlsTheme == PlayerControlsTheme.MATERIAL_EXPRESSIVE,
                    accentColor = onyxTheme.cinemaSafeAccent,
                    onSetPointA = { playerEngine.setAbPointA() },
                    onSetPointB = { playerEngine.setAbPointB() },
                    onClear = {
                        playerEngine.clearAbRepeat(showToast = true)
                        showAbControls = false
                    }
                )
                }
            }
        }

        // 6B. FULL-SCREEN LIVE SCRUBBING TIMESTAMP + DELTA PILL (SeekBar Drag & Horizontal Swipe)
        LiveScrubTimestampPill(
            visible = isAnyScrubbing && !isSystemPipMode && !isInAppPipActive,
            isSeekBarScrubbing = isSeekBarScrubbing,
            scrubPreviewPositionMsState = scrubPreviewPositionMsState,
            dragStartPosMs = dragStartPosMs,
            durationMs = maxOf(durationMs, timelineClock.durationMs, 1L),
            sliderBoundsInRoot = sliderBoundsInRoot,
            rootWidthPx = liveViewportW,
            rootHeightPx = liveViewportH,
            sliderTrackCenterFromBottomPx = effectiveSliderTrackCenterFromBottomPx,
            accentColor = onyxTheme.cinemaSafeAccent,
            modifier = Modifier
                .fillMaxSize()
                .zIndex(9f)
        )

        // 7. BOTTOM TIMELINE & TRANSPORT CONTROL BAR
        // Section 6: Placed inside the exact same full-bleed root Box(modifier = Modifier.fillMaxSize())
        // with symmetric padding(horizontal = 24.dp, vertical = 18.dp) and ZERO asymmetric horizontal cutout padding
        // so the bottom Play button (60.dp) and Center Play/Pause Feedback Circle (76.dp) share the exact same X = screenWidth / 2f
        val isBottomControlsVisibleOrAnimating by remember(showFullHud) {
            derivedStateOf { showFullHud || subtitleLiftProgressState.value > 0.001f }
        }
        if (isBottomControlsVisibleOrAnimating) {
            val bottomCutoutInsets = WindowInsets.displayCutout
            val layoutDirection = LocalLayoutDirection.current
            val cutoutLeftDp = with(layoutDensity) { bottomCutoutInsets.getLeft(layoutDensity, layoutDirection).toDp() }
            val cutoutRightDp = with(layoutDensity) { bottomCutoutInsets.getRight(layoutDensity, layoutDirection).toDp() }
            val bottomHudHorizontalPadDp = maxOf(24.dp, maxOf(cutoutLeftDp, cutoutRightDp) + 8.dp)
            val isPortrait = !isLandscape
            val density = LocalDensity.current
            val isPureGlassBottom = globalSettings.playerControlsTheme == PlayerControlsTheme.PURE_GLASS
            val pureGlassBottomExtraDp = if (isPureGlassBottom) 6.dp else 0.dp
            val bottomControlsPaddingDp = if (isPortrait) {
                val navVisibleBottom = WindowInsets.navigationBars.getBottom(density)
                val navIgnoringVisBottom = WindowInsets.navigationBarsIgnoringVisibility.getBottom(density)
                val cutoutBottom = bottomCutoutInsets.getBottom(density)
                val safeBottomInsetDp = with(density) {
                    maxOf(navVisibleBottom, navIgnoringVisBottom, cutoutBottom).toDp()
                }
                (if (safeBottomInsetDp > 0.dp) safeBottomInsetDp + 8.dp else 16.dp) + pureGlassBottomExtraDp
            } else {
                18.dp + pureGlassBottomExtraDp
            }
            val bottomScrimBrush = remember {
                Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.22f to OledBlack.copy(alpha = 0.48f),
                    0.62f to OledBlack.copy(alpha = 0.74f),
                    1.0f to OledBlack.copy(alpha = 0.92f)
                )
            }
            val scrubSeekBarContrastAlpha by animateFloatAsState(
                targetValue = if (isSeekBarScrubbing) 1f else 0f,
                animationSpec = tween(durationMillis = if (isSeekBarScrubbing) 110 else 150),
                label = "scrubSeekBarContrastAlpha"
            )
            val scrubContrastBandHalfPx = with(layoutDensity) { 32.dp.toPx() }
            val scrubContrastBandHeightPx = scrubContrastBandHalfPx * 2f
            val scrubContrastBrush = remember(scrubContrastBandHeightPx) {
                Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.38f to Color.Black.copy(alpha = 0.55f),
                    0.62f to Color.Black.copy(alpha = 0.55f),
                    1.0f to Color.Transparent,
                    startY = 0f,
                    endY = scrubContrastBandHeightPx
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .zIndex(5f)
                    .then(
                        if (!showFullHud) {
                            Modifier.pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        event.changes.forEach { change -> change.consume() }
                                    }
                                }
                            }
                        } else {
                            Modifier
                        }
                    )
                    .drawBehind {
                        val p = subtitleLiftProgressState.value.coerceIn(0f, 1f)
                        val scrimAlpha = (p * scrubHudFadeAlpha).coerceIn(0f, 1f)
                        if (scrimAlpha > 0.005f) {
                            drawRect(brush = bottomScrimBrush, alpha = scrimAlpha)
                        }
                        if (scrubSeekBarContrastAlpha > 0.005f) {
                            val barCenterY = (size.height - effectiveSliderTrackCenterFromBottomPx)
                                .coerceIn(0f, size.height)
                            val bandTop = barCenterY - scrubContrastBandHalfPx
                            translate(top = bandTop) {
                                drawRect(
                                    brush = scrubContrastBrush,
                                    topLeft = Offset.Zero,
                                    size = Size(size.width, scrubContrastBandHeightPx),
                                    alpha = scrubSeekBarContrastAlpha * p
                                )
                            }
                        }
                    }
                    .padding(
                        start = if (isEdgeAlignedLandscape) 0.dp else bottomHudHorizontalPadDp,
                        end = if (isEdgeAlignedLandscape) 0.dp else bottomHudHorizontalPadDp,
                        top = 18.dp,
                        bottom = bottomControlsPaddingDp
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = subtitleLiftProgressState.value.coerceIn(0f, 1f)
                            translationY = sharedLiftPx * (1f - p)
                            alpha = p
                        }
                        // Attached INSIDE the sliding graphicsLayer so colCoords shares the exact same
                        // transform as IsolatedBottomTimelineBar; relative offset stays invariant at t = 0..220ms.
                        .onGloballyPositioned { colCoords ->
                            bottomHudColumnCoords = colCoords
                        }
                ) {
                // Point 1A: Standalone leaf composable IsolatedBottomTimelineBar so ONLY the bottom slider bar
                // reads timelineClock.positionMs and recomposes during playback!
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isEdgeAlignedLandscape) {
                                Modifier.padding(
                                    start = edgeAlignedPads.first,
                                    end = edgeAlignedPads.second
                                )
                            } else {
                                Modifier
                            }
                        )
                ) {
                IsolatedBottomTimelineBar(
                    timelineClock = timelineClock,
                    isUserScrubbing = isAnyScrubbing,
                    scrubPreviewPositionMsState = scrubPreviewPositionMsState,
                    fallbackDurationMs = durationMs,
                    bufferedPositionMs = partialDownloadedTimeMs,
                    calibrationOffsetMs = calibrationOffsetMs,
                    sliderTheme = globalSettings.playerSliderTheme,
                    isPlaying = displayedIsPlaying,
                    playedTrackColor = when {
                        globalSettings.playerControlsTheme == PlayerControlsTheme.MATERIAL_EXPRESSIVE ||
                            globalSettings.playerSliderTheme == PlayerSliderTheme.MATERIAL_EXPRESSIVE ->
                            resolveM3eCinemaTokens(onyxTheme.cinemaSafeAccent, onyxTheme.m3Primary).primary
                        globalSettings.playerControlsTheme == PlayerControlsTheme.DYNAMIC_ACCENT_GLOW ->
                            onyxTheme.cinemaSafeAccent
                        else -> Color.White.copy(alpha = 0.92f)
                    },
                    accentColor = onyxTheme.cinemaSafeAccent,
                    showRemainingTimeOnTimeline = displaySettings.showRemainingTimeOnTimeline,
                    chapterBarAlpha = scrubHudFadeAlpha,
                    chapters = if (globalSettings.showChaptersOnPlayer) chapters else emptyList(),
                    onPreviousChapter = {
                        controlsInteractionNonce++
                        playerEngine.seekToPreviousChapter()?.let { target ->
                            lockTimelineSeek(target.startMs)
                        }
                    },
                    onNextChapter = {
                        controlsInteractionNonce++
                        playerEngine.seekToNextChapter()?.let { target ->
                            lockTimelineSeek(target.startMs)
                        }
                    },
                    onOpenChaptersDrawer = {
                        controlsInteractionNonce++
                        activeRightDrawer = ActiveRightDrawer.CHAPTERS
                    },
                    onToggleRemainingTime = {
                        controlsInteractionNonce++
                        viewModel.updateVideoDisplaySettings {
                            it.copy(showRemainingTimeOnTimeline = !it.showRemainingTimeOnTimeline)
                        }
                    },
                    onSeekbarTouchStateChanged = { isTouching ->
                        isTouchingSeekbar = isTouching
                        if (isTouching) {
                            isHudVisible = true
                        } else {
                            controlsInteractionNonce++
                        }
                    },
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = if (isHorizontalSwipeSeeking) scrubHudFadeAlpha else 1f
                        }
                        .onGloballyPositioned { coords ->
                            val colCoords = bottomHudColumnCoords?.takeIf { it.isAttached }
                            val bottomPadPx = with(layoutDensity) { bottomControlsPaddingDp.toPx() }
                            val measuredCenterFromBottom = if (colCoords != null && coords.size.height > 0 && colCoords.size.height > 0) {
                                // Measure strictly in the sliding Column's own local space + static bottom padding
                                // so slideInVertically / slideOutVertically NEVER shrinks or delays the target height.
                                val sliderTopInCol = colCoords.localPositionOf(coords, Offset.Zero).y
                                val sliderCenterInCol = sliderTopInCol + coords.size.height / 2f
                                ((colCoords.size.height.toFloat() - sliderCenterInCol) + bottomPadPx).coerceAtLeast(0f)
                            } else {
                                0f
                            }
                            if (measuredCenterFromBottom > 0f) {
                                if (kotlin.math.abs(measuredCenterFromBottom - sliderTrackCenterFromBottomPx) > 0.5f) {
                                    sliderTrackCenterFromBottomPx = measuredCenterFromBottom
                                }
                                if (isLandscape) {
                                    if (kotlin.math.abs(measuredCenterFromBottom - landscapeSliderTrackCenterFromBottomPx) > 0.5f) {
                                        landscapeSliderTrackCenterFromBottomPx = measuredCenterFromBottom
                                    }
                                } else {
                                    if (kotlin.math.abs(measuredCenterFromBottom - portraitSliderTrackCenterFromBottomPx) > 0.5f) {
                                        portraitSliderTrackCenterFromBottomPx = measuredCenterFromBottom
                                    }
                                }
                            }
                        },
                    onSliderWidthChanged = { widthPx ->
                        if (widthPx > 0 && widthPx != sliderWidthPx) {
                            sliderWidthPx = widthPx
                        }
                    },
                    onSliderBoundsChanged = { bounds ->
                        if (bounds.width > 0f && bounds != sliderBoundsInRoot) {
                            sliderBoundsInRoot = bounds
                        }
                    },
                    onScrubStart = { startMs ->
                        handleSeekBarScrubStart(startMs)
                    },
                    onScrubMove = { targetMs, shouldDispatchSeek ->
                        handleSeekBarScrubMove(targetMs, shouldDispatchSeek)
                    },
                    onScrubEnd = { finalMs, canceled ->
                        handleSeekBarScrubEnd(finalMs, canceled)
                    },
                    onSeekTo = { targetMs ->
                        val resolvedTargetMs = playerEngine.resolveEffectiveSeekTargetMs(targetMs)
                        lockTimelineSeek(resolvedTargetMs)
                        playerEngine.seekTo(resolvedTargetMs, preferPreviousSync = false)
                        controlsInteractionNonce++
                    },
                    resolveSeekTargetMs = { targetMs ->
                        playerEngine.resolveEffectiveSeekTargetMs(targetMs)
                    }
                )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = scrubHudFadeAlpha }
                        .then(
                            if (isAnyScrubbing) {
                                Modifier.pointerInput(Unit) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event = awaitPointerEvent(PointerEventPass.Initial)
                                            event.changes.forEach { change ->
                                                if (change.pressed && !change.previousPressed) {
                                                    change.consume()
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Modifier
                            }
                        )
                ) {
                if (isPortrait) {
                    // PORTRAIT 2-ROW BOTTOM CONTROL LAYOUT (7 PlayerControlsTheme Styles):
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        ThemedTransportCluster(
                            theme = globalSettings.playerControlsTheme,
                            isPlaying = displayedIsPlaying,
                            isPortrait = true,
                            accentColor = onyxTheme.cinemaSafeAccent,
                            onPrevious = {
                                controlsInteractionNonce++
                                playerEngine.playPrevious()
                            },
                            onPlayPause = {
                                isSeekBarScrubbing = false
                                isHorizontalSwipeSeeking = false
                                isTouchingSeekbar = false
                                controlsInteractionNonce++
                                playerEngine.togglePlayPause()
                            },
                            onNext = {
                                controlsInteractionNonce++
                                playerEngine.playNext()
                            },
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }

                    // PORTRAIT MODE BOTTOM ROW: 4 SYMMETRICAL ICONS INCLUDING PiP MODE
                    val isM3ePortraitBottom = globalSettings.playerControlsTheme == PlayerControlsTheme.MATERIAL_EXPRESSIVE
                    val portraitSlotButtonSize = when {
                        isPureGlassBottom -> 40.dp
                        isM3ePortraitBottom -> 42.dp
                        containerW < 360.dp -> 38.dp
                        else -> 42.dp
                    }
                    val portraitM3BottomTokens = remember(onyxTheme.cinemaSafeAccent, onyxTheme.m3Primary, isM3ePortraitBottom) {
                        if (isM3ePortraitBottom) resolveM3eCinemaTokens(onyxTheme.cinemaSafeAccent, onyxTheme.m3Primary) else null
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Slot 1 (Far Left): Screen Lock (standalone borderless 42.dp circle in M3E)
                        if (globalSettings.showScreenLockButton || isHudCustomizeMode) {
                            val slot1Item = effectiveHudSlots[HudSlotPosition.BOTTOM_LEFT_SLOT] ?: QuickActionItem.SCREEN_LOCK
                            CustomizableHudSlotView(
                                slotPosition = HudSlotPosition.BOTTOM_LEFT_SLOT,
                                assignedItem = slot1Item,
                                isCustomizeMode = isHudCustomizeMode,
                                isSelectedTargetSlot = selectedEmptySlot == HudSlotPosition.BOTTOM_LEFT_SLOT,
                                isHoveredByDrag = hoveredHudSlot == HudSlotPosition.BOTTOM_LEFT_SLOT,
                                activeDecoderBadge = activeDecoder.badge,
                                playbackSpeed = playbackSpeed,
                                loopMode = loopMode,
                                isMuted = isMuted,
                                isHighlighted = isLocked,
                                buttonSize = if (isM3ePortraitBottom) 42.dp else portraitSlotButtonSize,
                                iconSize = 20.dp,
                                onBoundsChanged = { rect ->
                                    hudSlotBounds[HudSlotPosition.BOTTOM_LEFT_SLOT] = rect
                                },
                                onExecuteItem = { item -> executeQuickOrHudAction(item) },
                                onRemoveToRibbon = {
                                    draftHudSlots = draftHudSlots.toMutableMap().apply {
                                        put(HudSlotPosition.BOTTOM_LEFT_SLOT, null)
                                    }
                                    selectedEmptySlot = HudSlotPosition.BOTTOM_LEFT_SLOT
                                },
                                onSelectEmptySlot = {
                                    selectedEmptySlot = HudSlotPosition.BOTTOM_LEFT_SLOT
                                },
                                onDragStartInRoot = { item, rootPos ->
                                    activeDraggedHudItem = item
                                    activeDragFingerRootOffset = rootPos
                                },
                                onDragMoveInRoot = { rootPos ->
                                    activeDragFingerRootOffset = rootPos
                                },
                                onDropAtRootPosition = { rootPoint ->
                                    activeDraggedHudItem = null
                                    val targetSlot = hudSlotBounds.entries.firstOrNull { (_, rect) ->
                                        rect.inflate(26f).contains(rootPoint)
                                    }?.key
                                    if (targetSlot != null && targetSlot != HudSlotPosition.BOTTOM_LEFT_SLOT) {
                                        val mutable = draftHudSlots.toMutableMap()
                                        val cur = mutable[HudSlotPosition.BOTTOM_LEFT_SLOT]
                                        val dest = mutable[targetSlot]
                                        mutable[targetSlot] = cur
                                        mutable[HudSlotPosition.BOTTOM_LEFT_SLOT] = dest
                                        draftHudSlots = mutable
                                        selectedEmptySlot = null
                                    }
                                }
                            )
                        } else {
                            Spacer(modifier = Modifier.size(portraitSlotButtonSize))
                        }

                        PortraitRightUtilitySlots(
                            isM3e = isM3ePortraitBottom,
                            m3Tokens = portraitM3BottomTokens,
                            isCustomizeMode = isHudCustomizeMode,
                            effectiveHudSlots = effectiveHudSlots,
                            selectedEmptySlot = selectedEmptySlot,
                            hoveredHudSlot = hoveredHudSlot,
                            activeDecoderBadge = activeDecoder.badge,
                            playbackSpeed = playbackSpeed,
                            loopMode = loopMode,
                            isMuted = isMuted,
                            buttonSize = portraitSlotButtonSize,
                            onBoundsChanged = { slotPos, rect -> hudSlotBounds[slotPos] = rect },
                            onExecuteItem = { item -> executeQuickOrHudAction(item) },
                            onRemoveToRibbon = { slotPos ->
                                draftHudSlots = draftHudSlots.toMutableMap().apply { put(slotPos, null) }
                                selectedEmptySlot = slotPos
                            },
                            onSelectEmptySlot = { slotPos -> selectedEmptySlot = slotPos },
                            onDragStartInRoot = { item, rootPos ->
                                activeDraggedHudItem = item
                                activeDragFingerRootOffset = rootPos
                            },
                            onDragMoveInRoot = { rootPos -> activeDragFingerRootOffset = rootPos },
                            onDropAtRootPosition = { slotPos, rootPoint ->
                                activeDraggedHudItem = null
                                val targetSlot = hudSlotBounds.entries.firstOrNull { (_, rect) ->
                                    rect.inflate(26f).contains(rootPoint)
                                }?.key
                                if (targetSlot != null && targetSlot != slotPos) {
                                    val mutable = draftHudSlots.toMutableMap()
                                    val cur = mutable[slotPos]
                                    val dest = mutable[targetSlot]
                                    mutable[targetSlot] = cur
                                    mutable[slotPos] = dest
                                    draftHudSlots = mutable
                                    selectedEmptySlot = null
                                }
                            }
                        )
                    }
                } else {
                    // LANDSCAPE MODE (90° & 270° 180-Degree Symmetric Full-Bleed Container):
                    val isCompactLandscape = containerW < 560.dp
                    val isM3eLandscapeBottom = globalSettings.playerControlsTheme == PlayerControlsTheme.MATERIAL_EXPRESSIVE
                    val landscapeM3BottomTokens = remember(onyxTheme.cinemaSafeAccent, onyxTheme.m3Primary, isM3eLandscapeBottom) {
                        if (isM3eLandscapeBottom) resolveM3eCinemaTokens(onyxTheme.cinemaSafeAccent, onyxTheme.m3Primary) else null
                    }
                    val landscapeSlotButtonSize = when {
                        isPureGlassBottom -> 40.dp
                        isM3eLandscapeBottom -> 42.dp
                        isCompactLandscape -> 38.dp
                        else -> 42.dp
                    }
                    val landscapeRightSlotSpacing = when {
                        isPureGlassBottom -> 2.dp // 4.dp + 2.dp + 4.dp = 10.dp exact rim-to-rim gap between 40.dp discs in 48.dp touch boxes
                        isM3eLandscapeBottom -> 8.dp
                        isCompactLandscape -> 6.dp
                        else -> 14.dp
                    }
                    LandscapeBottomControlsLayout(
                        edgeAligned = isEdgeAlignedLandscape,
                        useCompactRowFallback = containerW < 520.dp,
                        startEdgePad = edgeAlignedPads.first,
                        endEdgePad = edgeAlignedPads.second,
                        leftContent = {
                        // Left Slot (Alignment.CenterStart): Screen Lock button (standalone borderless 42.dp circle in M3E)
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (globalSettings.showScreenLockButton || isHudCustomizeMode) {
                                val bottomLeftItem = effectiveHudSlots[HudSlotPosition.BOTTOM_LEFT_SLOT]
                                CustomizableHudSlotView(
                                    slotPosition = HudSlotPosition.BOTTOM_LEFT_SLOT,
                                    assignedItem = bottomLeftItem,
                                    isCustomizeMode = isHudCustomizeMode,
                                    isSelectedTargetSlot = selectedEmptySlot == HudSlotPosition.BOTTOM_LEFT_SLOT,
                                    isHoveredByDrag = hoveredHudSlot == HudSlotPosition.BOTTOM_LEFT_SLOT,
                                    activeDecoderBadge = activeDecoder.badge,
                                    playbackSpeed = playbackSpeed,
                                    loopMode = loopMode,
                                    isMuted = isMuted,
                                    isHighlighted = isLocked,
                                    buttonSize = if (isM3eLandscapeBottom) 42.dp else landscapeSlotButtonSize,
                                    iconSize = if (isM3eLandscapeBottom) 20.dp else 22.dp,
                                    onBoundsChanged = { rect ->
                                        hudSlotBounds[HudSlotPosition.BOTTOM_LEFT_SLOT] = rect
                                    },
                                    onExecuteItem = { item -> executeQuickOrHudAction(item) },
                                    onRemoveToRibbon = {
                                        draftHudSlots = draftHudSlots.toMutableMap().apply {
                                            put(HudSlotPosition.BOTTOM_LEFT_SLOT, null)
                                        }
                                        selectedEmptySlot = HudSlotPosition.BOTTOM_LEFT_SLOT
                                    },
                                    onSelectEmptySlot = {
                                        selectedEmptySlot = HudSlotPosition.BOTTOM_LEFT_SLOT
                                    },
                                    onDragStartInRoot = { item, rootPos ->
                                        activeDraggedHudItem = item
                                        activeDragFingerRootOffset = rootPos
                                    },
                                    onDragMoveInRoot = { rootPos ->
                                        activeDragFingerRootOffset = rootPos
                                    },
                                    onDropAtRootPosition = { rootPoint ->
                                        activeDraggedHudItem = null
                                        val targetSlot = hudSlotBounds.entries.firstOrNull { (_, rect) ->
                                            rect.inflate(26f).contains(rootPoint)
                                        }?.key
                                        when {
                                            targetSlot != null && targetSlot != HudSlotPosition.BOTTOM_LEFT_SLOT -> {
                                                val mutable = draftHudSlots.toMutableMap()
                                                val cur = mutable[HudSlotPosition.BOTTOM_LEFT_SLOT]
                                                val dest = mutable[targetSlot]
                                                mutable[targetSlot] = cur
                                                mutable[HudSlotPosition.BOTTOM_LEFT_SLOT] = dest
                                                draftHudSlots = mutable
                                                selectedEmptySlot = null
                                            }
                                            rootPoint.y < (hudSlotBounds[HudSlotPosition.BOTTOM_LEFT_SLOT]?.top ?: 0f) - 48f -> {
                                                draftHudSlots = draftHudSlots.toMutableMap().apply {
                                                    put(HudSlotPosition.BOTTOM_LEFT_SLOT, null)
                                                }
                                                selectedEmptySlot = HudSlotPosition.BOTTOM_LEFT_SLOT
                                            }
                                        }
                                    }
                                )
                            } else {
                                Spacer(modifier = Modifier.size(landscapeSlotButtonSize))
                            }
                        }
                        },
                        centerContent = {
                        // Center Transport Cluster: Strictly Modifier.align(Alignment.Center) with 9 PlayerControlsTheme styles
                        ThemedTransportCluster(
                            theme = globalSettings.playerControlsTheme,
                            isPlaying = displayedIsPlaying,
                            isPortrait = false,
                            accentColor = onyxTheme.cinemaSafeAccent,
                            onPrevious = {
                                controlsInteractionNonce++
                                playerEngine.playPrevious()
                            },
                            onPlayPause = {
                                isSeekBarScrubbing = false
                                isHorizontalSwipeSeeking = false
                                isTouchingSeekbar = false
                                controlsInteractionNonce++
                                playerEngine.togglePlayPause()
                            },
                            onNext = {
                                controlsInteractionNonce++
                                playerEngine.playNext()
                            }
                        )
                        },
                        rightContent = {
                        // Spec 8: Right Slot (Alignment.CenterEnd): 3 borderless solo controls in M3E (no outer pill wrapper)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(landscapeRightSlotSpacing),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val bottomRightSlots = listOf(
                                HudSlotPosition.BOTTOM_RIGHT_SLOT_1,
                                HudSlotPosition.BOTTOM_RIGHT_SLOT_2,
                                HudSlotPosition.BOTTOM_RIGHT_SLOT_3
                            )
                            bottomRightSlots.forEach { slotPos ->
                                val assignedItem = effectiveHudSlots[slotPos]
                                val isBottomUtilityLit = isM3eLandscapeBottom &&
                                    assignedItem == QuickActionItem.SPEED &&
                                    kotlin.math.abs(playbackSpeed - 1.0f) > 0.01f
                                CustomizableHudSlotView(
                                    slotPosition = slotPos,
                                    assignedItem = assignedItem,
                                    isCustomizeMode = isHudCustomizeMode,
                                    isSelectedTargetSlot = selectedEmptySlot == slotPos,
                                    isHoveredByDrag = hoveredHudSlot == slotPos,
                                    insideM3eCapsule = false,
                                    activeDecoderBadge = activeDecoder.badge,
                                    playbackSpeed = playbackSpeed,
                                    loopMode = loopMode,
                                    isMuted = isMuted,
                                    isHighlighted = isBottomUtilityLit,
                                    buttonSize = landscapeSlotButtonSize,
                                    iconSize = if (isM3eLandscapeBottom) 20.dp else 22.dp,
                                    onBoundsChanged = { rect -> hudSlotBounds[slotPos] = rect },
                                    onExecuteItem = { item -> executeQuickOrHudAction(item) },
                                    onRemoveToRibbon = {
                                        draftHudSlots = draftHudSlots.toMutableMap().apply {
                                            put(slotPos, null)
                                        }
                                        selectedEmptySlot = slotPos
                                    },
                                    onSelectEmptySlot = {
                                        selectedEmptySlot = slotPos
                                    },
                                    onDragStartInRoot = { item, rootPos ->
                                        activeDraggedHudItem = item
                                        activeDragFingerRootOffset = rootPos
                                    },
                                    onDragMoveInRoot = { rootPos ->
                                        activeDragFingerRootOffset = rootPos
                                    },
                                    onDropAtRootPosition = { rootPoint ->
                                        activeDraggedHudItem = null
                                        val targetSlot = hudSlotBounds.entries.firstOrNull { (_, rect) ->
                                            rect.inflate(26f).contains(rootPoint)
                                        }?.key
                                        when {
                                            targetSlot != null && targetSlot != slotPos -> {
                                                val mutable = draftHudSlots.toMutableMap()
                                                val cur = mutable[slotPos]
                                                val dest = mutable[targetSlot]
                                                mutable[targetSlot] = cur
                                                mutable[slotPos] = dest
                                                draftHudSlots = mutable
                                                selectedEmptySlot = null
                                            }
                                            rootPoint.y < (hudSlotBounds[slotPos]?.top ?: 0f) - 48f -> {
                                                draftHudSlots = draftHudSlots.toMutableMap().apply {
                                                    put(slotPos, null)
                                                }
                                                selectedEmptySlot = slotPos
                                            }
                                        }
                                    }
                                )
                            }
                        }
                        }
                    )
                }
                }
                }
            }
        }

        // Point 3.1: Clean Separation When Any Menu/Sheet Is Open:
        // Dedicated dismiss overlay that ONLY closes the open menu and consumes the touch event
        // so closing a menu never triggers a double-tap seek or play/pause.
        if ((isAudioMenuOpen || isSubtitleMenuOpen || isToolsMenuOpen || isAspectRatioSheetOpen || isSpeedSheetOpen) && !isLocked && !isSystemPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(19f)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                activeRightDrawer = ActiveRightDrawer.NONE
                                activeModal = ActivePlayerModal.NONE
                                showNetworkStreamDialog = false
                                lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                            }
                        )
                    }
                    .testTag("menu_dismiss_scrim_overlay")
            )
        }

        // 8. PLAYER SIDE DRAWERS (LANDSCAPE — UNTOUCHED) vs. SLEEK BOTTOM SHEETS (PORTRAIT ONLY)
        val renderActiveDrawerContent: @Composable (ActiveRightDrawer) -> Unit = { drawerToRender ->
            when (drawerToRender) {
                ActiveRightDrawer.AUDIO_TRACK -> {
                    AudioTrackRightDrawer(
                        tracks = audioTracks,
                        isAudioDisabled = isAudioTrackDisabled,
                        swAudioPreferred = swAudioPreferred,
                        externalAudioName = externalAudioName,
                        stereoMode = stereoMode,
                        virtualVolume = virtualVolume,
                        isBoostEnabled = isBoostEnabled,
                        dialogueDrcEnabled = dialogueDrcEnabled,
                        onSelectTrack = { playerEngine.selectTrack(it) },
                        onSetAudioDisabled = { playerEngine.setAudioTrackDisabled(it) },
                        onToggleSwAudio = { playerEngine.toggleSwAudioPreferred(it) },
                        onOpenExternalAudio = { externalAudioLauncher.launch(arrayOf("audio/*")) },
                        onClearExternalAudio = { playerEngine.clearExternalAudioFile() },
                        onSelectStereoMode = { playerEngine.setStereoMode(it) },
                        onVolumeChange = { playerEngine.setVirtualVolume(it) },
                        onToggleBoostEnabled = { playerEngine.toggleVolumeBoostEnabled(it) },
                        onToggleDialogueDrc = { playerEngine.toggleDialogueDrc(it) },
                        onClose = {
                            activeRightDrawer = ActiveRightDrawer.NONE
                            lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                        }
                    )
                }

                ActiveRightDrawer.SUBTITLE -> {
                    SubtitleRightDrawer(
                        tracks = subtitleTracks,
                        subtitlesEnabled = subtitlesEnabled,
                        externalSubtitleName = externalSubtitleName,
                        subtitleSyncOffsetMs = subtitleSyncOffsetMs,
                        subtitleSpeedMultiplier = subtitleSpeedMultiplier,
                        customization = subtitleCustomization,
                        isAssTrackRenderedByLibass = isAssTrackRenderedByLibass,
                        onToggleSubtitles = { playerEngine.toggleSubtitlesEnabled(it) },
                        onSelectTrack = { playerEngine.selectTrack(it) },
                        onOpenExternalSubtitle = { externalSubtitleLauncher.launch(arrayOf("*/*")) },
                        onOpenOnlineSubtitleSearch = {
                            activeRightDrawer = ActiveRightDrawer.ONLINE_SUBTITLE_SEARCH
                        },
                        onAdjustSubtitleSync = { playerEngine.adjustSubtitleSyncOffset(it) },
                        onResetSubtitleSync = { playerEngine.resetSubtitleSyncOffset() },
                        onSubtitleSpeedChange = { playerEngine.setSubtitleSpeedMultiplier(it) },
                        onUpdateCustomization = { viewModel.updateSubtitleCustomization(it) },
                        onImportCustomSubtitleFont = {
                            runCatching {
                                customSubtitleFontLauncher.launch(
                                    arrayOf(
                                        "font/ttf",
                                        "font/otf",
                                        "application/x-font-ttf",
                                        "application/x-font-opentype",
                                        "application/octet-stream",
                                        "*/*"
                                    )
                                )
                            }
                        },
                        onClose = {
                            activeRightDrawer = ActiveRightDrawer.NONE
                            lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                        }
                    )
                }

                ActiveRightDrawer.ONLINE_SUBTITLE_SEARCH -> {
                    OnlineSubtitleSearchRightDrawer(
                        videoTitle = currentVideo?.displayName?.takeIf { it.isNotBlank() }
                            ?: currentVideo?.title.orEmpty(),
                        videoUri = currentVideo?.uri,
                        accentColor = onyxTheme.cinemaSafeAccent,
                        prefs = viewModel.prefs,
                        onlineSubtitleManager = viewModel.onlineSubtitleManager,
                        onSubtitleDownloaded = { downloaded ->
                            playerEngine.attachOnlineSubtitleFile(
                                uri = downloaded.localUri,
                                displayLabel = downloaded.fileName,
                                language = downloaded.language,
                                persistSelection = true
                            )
                            activeRightDrawer = ActiveRightDrawer.NONE
                            lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                        },
                        onClose = {
                            activeRightDrawer = ActiveRightDrawer.NONE
                            lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                        }
                    )
                }

                ActiveRightDrawer.MORE_POWER_GRID -> {
                    MorePowerGridRightDrawer(
                        activeDecoder = activeDecoder,
                        playbackSpeed = playbackSpeed,
                        aspectRatioMode = aspectRatioMode,
                        longPressSpeedMultiplier = gestureConfig.longPressSpeedMultiplier,
                        displaySettings = displaySettings,
                        bookmarkCount = currentBookmarks.size,
                        chapterCount = chapters.size,
                        statsForNerdsEnabled = statsForNerdsEnabled,
                        isBackgroundPlay = isBackgroundPlay,
                        isEqActive = eqEnabled,
                        isSleepTimerActive = sleepTimerRemainingSec != null || sleepAtEndOfVideo,
                        isAbRepeatActive = abLoopVisualState == 1 || abLoopVisualState == 2,
                        isAudioBoostActive = virtualVolume > 1.001f || isBoostEnabled,
                        isDisplayFilterActive = displaySettings.hasActiveColorGrading() ||
                            displaySettings.hasActiveGeometry(),
                        hiddenToolIds = globalSettings.hiddenPlayerToolIds,
                        onHideTool = { viewModel.hidePlayerToolTile(it) },
                        onRestoreTool = { viewModel.restorePlayerToolTile(it) },
                        onResetHiddenTools = { viewModel.resetHiddenPlayerToolTiles() },
                        onSelectDecoder = { playerEngine.switchDecoder(it) },
                        onCycleAspectRatio = {
                            val nextMode = playerEngine.cycleAspectRatio(isLandscape)
                            onUserSwitchedAspectRatio(nextMode)
                        },
                        onOpenPlaybackSpeed = {
                            activeRightDrawer = ActiveRightDrawer.NONE
                            activeModal = ActivePlayerModal.PLAYBACK_SPEED
                        },
                        onCycleLongPressSpeed = {
                            val speeds = listOf(1.5f, 2.0f, 2.5f, 3.0f, 4.0f)
                            val curIdx = speeds.indexOfFirst { kotlin.math.abs(it - gestureConfig.longPressSpeedMultiplier) < 0.05f }
                            val nextSpeed = speeds[(curIdx + 1) % speeds.size]
                            viewModel.updateGestureConfig { it.copy(longPressSpeedMultiplier = nextSpeed) }
                            playerEngine.showGlassToast(
                                localizedContext.getString(R.string.player_long_press_speed_ff, formatSpeedLabel(nextSpeed))
                            )
                        },
                        onOpenEqualizer = { activeRightDrawer = ActiveRightDrawer.PRO_EQUALIZER },
                        onOpenSubtitleStyle = { activeRightDrawer = ActiveRightDrawer.SUBTITLE },
                        onOpenChapters = { activeRightDrawer = ActiveRightDrawer.CHAPTERS },
                        onToggleStatsForNerds = { enabled ->
                            playerEngine.setStatsForNerdsEnabled(enabled)
                        },
                        onOpenSleepTimer = {
                            activeRightDrawer = ActiveRightDrawer.NONE
                            activeModal = ActivePlayerModal.SLEEP_TIMER
                        },
                        onOpenCustomizeRibbon = {
                            activeRightDrawer = ActiveRightDrawer.NONE
                            draftHudSlots = hudSlotAssignments
                            draftRibbonOrder = normalizeRibbonOrder(pinnedRibbonItems, hudSlotAssignments)
                            isHudCustomizeMode = true
                            isHudVisible = true
                        },
                        onOpenDisplaySettings = { activeRightDrawer = ActiveRightDrawer.DISPLAY_SETTINGS },
                        onOpenPlaylists = { activeRightDrawer = ActiveRightDrawer.PLAYLISTS },
                        onLockInVault = {
                            val video = currentVideo
                            if (video != null) {
                                viewModel.moveVideosToPrivateVault(listOf(video.uri.toString()))
                                activeRightDrawer = ActiveRightDrawer.NONE
                                lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                            }
                        },
                        onOpenNetworkStream = {
                            activeRightDrawer = ActiveRightDrawer.NONE
                            showNetworkStreamDialog = true
                        },
                        onOpenMediaInfo = { activeRightDrawer = ActiveRightDrawer.MEDIA_INFO },
                        onShareCurrentVideo = {
                            val video = currentVideo ?: return@MorePowerGridRightDrawer
                            OnyxShareHelper.shareVideo(context, video) { message ->
                                playerEngine.showGlassToast(message, isCritical = true)
                            }
                        },
                        onCutSnapshot = { viewModel.saveCutSnapshotMarker() },
                        onOpenBookmarks = {
                            viewModel.refreshCurrentBookmarks()
                            activeRightDrawer = ActiveRightDrawer.BOOKMARKS
                        },
                        onOpenControlsGestures = { activeRightDrawer = ActiveRightDrawer.CONTROLS_GESTURES },
                        onToggleAbRepeat = {
                            val active = playerEngine.cycleAbRepeatQuickAction()
                            showAbControls = active
                            activeRightDrawer = ActiveRightDrawer.NONE
                            lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                        },
                        onOpenAudioBoost = {
                            activeRightDrawer = ActiveRightDrawer.AUDIO_TRACK
                        },
                        onToggleBackgroundPlay = {
                            handleToggleBackgroundPlay()
                        },
                        onToggleVideoDisplay = { enabled ->
                            viewModel.updateVideoDisplaySettings { it.copy(videoDisplayEnabled = enabled) }
                        },
                        onToggleShortcutsRibbon = { show ->
                            viewModel.updateVideoDisplaySettings { it.copy(showQuickShortcutsRibbon = show) }
                        },
                        onClose = {
                            activeRightDrawer = ActiveRightDrawer.NONE
                            lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                        }
                    )
                }

                ActiveRightDrawer.DISPLAY_SETTINGS -> {
                    OnyxDisplayFilterContent(
                        settings = displaySettings,
                        isComparingOriginal = isComparingOriginalColor,
                        onCompareOriginalChange = { comparing ->
                            isComparingOriginalColor = comparing
                        },
                        onSelectPreset = { preset ->
                            isComparingOriginalColor = false
                            viewModel.applyVideoPicturePreset(preset)
                        },
                        onUpdate = { viewModel.updateVideoDisplaySettings(it) },
                        onResetColors = {
                            isComparingOriginalColor = false
                            viewModel.resetVideoColorFilters()
                            if (!displaySettings.hasActiveGeometry()) {
                                useTextureSurface = false
                            }
                        },
                        onClose = {
                            isComparingOriginalColor = false
                            activeRightDrawer = ActiveRightDrawer.MORE_POWER_GRID
                        }
                    )
                }

                ActiveRightDrawer.PLAYLISTS -> {
                    val isVaultPlayback by viewModel.isPlayingFromVault.collectAsState()
                    val vaultLabel = stringResource(R.string.vault_title)
                    val defaultPlaylistLabel = stringResource(R.string.ribbon_playlist)
                    val scopedFolderLabel = remember(isVaultPlayback, currentVideo?.bucketName, vaultLabel, defaultPlaylistLabel) {
                        if (isVaultPlayback) {
                            vaultLabel
                        } else {
                            currentVideo?.bucketName?.takeIf { it.isNotBlank() } ?: defaultPlaylistLabel
                        }
                    }
                    PlaylistsQueueRightDrawer(
                        queue = playlistQueue,
                        currentVideo = currentVideo,
                        folderLabel = scopedFolderLabel,
                        onSelectVideo = { selected ->
                            playerEngine.loadAndPlayVideo(selected, playlistQueue, startFromBeginning = true)
                        },
                        onMoveItem = { from, to -> playerEngine.moveQueueItem(from, to) },
                        onRemoveItem = { idx -> playerEngine.removeFromQueue(idx) },
                        onClose = { activeRightDrawer = ActiveRightDrawer.MORE_POWER_GRID }
                    )
                }

                ActiveRightDrawer.BOOKMARKS -> {
                    BookmarksRightDrawer(
                        currentPositionMs = (exoPlayer?.currentPosition ?: playerEngine.currentPositionMs.value).coerceAtLeast(0L),
                        bookmarks = currentBookmarks,
                        onAddBookmark = { label -> viewModel.addBookmarkAtCurrentPosition(label) },
                        onSeekToBookmark = { pos ->
                            val resolved = playerEngine.resolveAbLoopSeekTargetMs(pos)
                            lockTimelineSeek(resolved)
                            playerEngine.seekTo(resolved, preferPreviousSync = false)
                        },
                        onDeleteBookmark = { id -> viewModel.deleteBookmark(id) },
                        onClose = { activeRightDrawer = ActiveRightDrawer.MORE_POWER_GRID }
                    )
                }

                ActiveRightDrawer.MEDIA_INFO -> {
                    val inspectorTelemetry by playerEngine.liveTelemetry.collectAsState()
                    OnyxMediaInspectorContent(
                        video = currentVideo,
                        videoWidth = videoWidth,
                        videoHeight = videoHeight,
                        activeDecoder = activeDecoder,
                        audioTracks = audioTracks,
                        videoDecoderDisplay = inspectorTelemetry.videoCodecName,
                        audioDecoderDisplay = inspectorTelemetry.audioCodecName,
                        onClose = { activeRightDrawer = ActiveRightDrawer.MORE_POWER_GRID }
                    )
                }

                ActiveRightDrawer.CONTROLS_GESTURES -> {
                    OnyxControlsGesturesContent(
                        config = gestureConfig,
                        onUpdateConfig = { viewModel.updateGestureConfig(it) },
                        onClose = { activeRightDrawer = ActiveRightDrawer.MORE_POWER_GRID }
                    )
                }

                ActiveRightDrawer.PRO_EQUALIZER -> {
                    OnyxEqualizerDrawer(
                        enabled = eqEnabled,
                        activePreset = eqPreset,
                        bands = eqBands,
                        bassBoostStrength = bassBoostStrength,
                        virtualVolume = virtualVolume,
                        onToggleEnabled = { playerEngine.setEqualizerEnabled(it) },
                        onSelectPreset = { playerEngine.applyEqPreset(it) },
                        onBandChange = { idx, mb -> playerEngine.setEqBandLevel(idx, mb) },
                        onBassBoostChange = { playerEngine.setBassBoost(it) },
                        onVolumeBoostChange = { vol ->
                            if (vol > 1.0f && !isBoostEnabled) {
                                playerEngine.toggleVolumeBoostEnabled(true)
                            }
                            playerEngine.setVirtualVolume(vol)
                        },
                        onClose = {
                            activeRightDrawer = ActiveRightDrawer.NONE
                            lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                        }
                    )
                }

                ActiveRightDrawer.CHAPTERS -> {
                    ChaptersRightDrawer(
                        chapters = chapters,
                        currentPositionMs = timelineClock.positionMs,
                        accentColor = onyxTheme.cinemaSafeAccent,
                        onSelectChapter = { chapter ->
                            lockTimelineSeek(chapter.startMs)
                            playerEngine.seekToChapter(chapter)
                            activeRightDrawer = ActiveRightDrawer.NONE
                            lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                        },
                        onClose = {
                            activeRightDrawer = ActiveRightDrawer.NONE
                            lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                        }
                    )
                }

                ActiveRightDrawer.NONE -> {}
            }
        }

        if (isLandscape) {
            // LANDSCAPE: Exact existing right-side floating glass tile drawers (100% untouched)
            AnimatedVisibility(
                visible = activeRightDrawer != ActiveRightDrawer.NONE && !isLocked && !isSystemPipMode,
                enter = slideInHorizontally(
                    initialOffsetX = { it },
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
                ) + fadeIn(spring(dampingRatio = 0.82f, stiffness = 380f)),
                exit = slideOutHorizontally(
                    targetOffsetX = { it },
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
                ) + fadeOut(spring(dampingRatio = 0.82f, stiffness = 380f)),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .zIndex(20f)
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
            ) {
                SwipeToDismissRightDrawerContainer(
                    activeDrawer = activeRightDrawer,
                    menuDismissSensitivity = gestureConfig.menuDismissSensitivity,
                    onDismiss = {
                        activeRightDrawer = ActiveRightDrawer.NONE
                        lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                    }
                ) {
                    renderActiveDrawerContent(activeRightDrawer)
                }
            }
        } else {
            // PORTRAIT ONLY: Sleek full-width bottom sheets
            PortraitPlayerBottomSheet(
                visible = activeRightDrawer != ActiveRightDrawer.NONE && !isLocked && !isSystemPipMode,
                activeDrawer = activeRightDrawer,
                maxHeightFraction = portraitBottomSheetHeightFraction(activeRightDrawer),
                dimBackdrop = activeRightDrawer != ActiveRightDrawer.DISPLAY_SETTINGS,
                menuDismissSensitivity = gestureConfig.menuDismissSensitivity,
                onDismiss = {
                    isComparingOriginalColor = false
                    activeRightDrawer = ActiveRightDrawer.NONE
                    lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                },
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(20f)
            ) { drawerToRender ->
                renderActiveDrawerContent(drawerToRender)
            }
        }

        // 8B. SECTION 5: CENTERED "CUSTOMIZE HUD" MODAL WINDOW (SHORTER HEIGHT, 2 SWIPEABLE ROWS, TINY `›` ARROW)
        AnimatedVisibility(
            visible = isHudCustomizeMode && !isSystemPipMode,
            enter = fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.92f),
            exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.92f),
            modifier = Modifier
                .align(Alignment.Center)
                .zIndex(25f)
        ) {
            CenteredCustomizeHudModalCard(
                draftSlots = draftHudSlots,
                draftRibbonOrder = draftRibbonOrder,
                selectedEmptySlot = selectedEmptySlot,
                hudSlotBounds = hudSlotBounds,
                activeDecoderBadge = activeDecoder.badge,
                playbackSpeed = playbackSpeed,
                loopMode = loopMode,
                isMuted = isMuted,
                onReorderRibbon = { newVisualOrder ->
                    draftRibbonOrder = normalizeRibbonOrder(
                        fromVisualRibbonOrder(newVisualOrder),
                        draftHudSlots
                    )
                },
                onToggleItemOnHud = { item ->
                    val currentMap = draftHudSlots.toMutableMap()
                    val currentVisualRibbon = toVisualRibbonOrder(
                        normalizeRibbonOrder(draftRibbonOrder, currentMap)
                    ).toMutableList()
                    val existingSlot = currentMap.entries.firstOrNull { it.value == item }?.key
                    if (existingSlot != null) {
                        // Remove from HUD -> append to end of active visual ribbon (just before trailing green block)
                        currentMap[existingSlot] = null
                        if (item != QuickActionItem.DECODER_BADGE && item !in currentVisualRibbon) {
                            currentVisualRibbon.add(item)
                        }
                        selectedEmptySlot = existingSlot
                    } else {
                        val slotToFill = selectedEmptySlot
                            ?: HudSlotPosition.entries.firstOrNull { currentMap[it] == null }
                            ?: HudSlotPosition.TOP_SLOT_2
                        val displacedHudTool = currentMap[slotToFill]
                        val vacatedIdx = currentVisualRibbon.indexOf(item)
                        if (vacatedIdx >= 0) {
                            currentVisualRibbon.removeAt(vacatedIdx)
                        }
                        currentMap[slotToFill] = item
                        if (displacedHudTool != null &&
                            displacedHudTool != item &&
                            displacedHudTool != QuickActionItem.DECODER_BADGE &&
                            displacedHudTool !in currentVisualRibbon
                        ) {
                            val insertIdx = if (vacatedIdx >= 0) {
                                vacatedIdx.coerceIn(0, currentVisualRibbon.size)
                            } else {
                                currentVisualRibbon.size
                            }
                            currentVisualRibbon.add(insertIdx, displacedHudTool)
                        }
                        selectedEmptySlot = null
                    }
                    draftHudSlots = currentMap
                    draftRibbonOrder = normalizeRibbonOrder(
                        fromVisualRibbonOrder(currentVisualRibbon),
                        currentMap
                    )
                },
                onDragStartInRoot = { item, rootPoint ->
                    activeDraggedHudItem = item
                    activeDragFingerRootOffset = rootPoint
                },
                onDragMoveInRoot = { rootPoint ->
                    activeDragFingerRootOffset = rootPoint
                },
                onDragEndInRoot = {
                    activeDraggedHudItem = null
                },
                onDropItemOnSlot = { item, targetSlot ->
                    activeDraggedHudItem = null
                    val currentMap = draftHudSlots.toMutableMap()
                    val currentVisualRibbon = toVisualRibbonOrder(
                        normalizeRibbonOrder(draftRibbonOrder, currentMap)
                    ).toMutableList()
                    val existingSlot = currentMap.entries.firstOrNull { it.value == item }?.key
                    val displacedHudTool = currentMap[targetSlot]

                    if (existingSlot != null) {
                        // Dragging a green on-screen HUD icon onto another HUD slot -> swap slots cleanly
                        if (existingSlot != targetSlot) {
                            currentMap[existingSlot] = displacedHudTool
                            currentMap[targetSlot] = item
                        }
                    } else {
                        // Dragging an active Ribbon icon at visual index `vacatedIdx` onto a HUD slot:
                        // remove it from `currentVisualRibbon` (moving it into trailing green HUD block)
                        // and insert `displacedHudTool` at exact visual index `vacatedIdx`.
                        val vacatedIdx = currentVisualRibbon.indexOf(item)
                        if (vacatedIdx >= 0) {
                            currentVisualRibbon.removeAt(vacatedIdx)
                        }
                        currentMap[targetSlot] = item
                        if (displacedHudTool != null &&
                            displacedHudTool != item &&
                            displacedHudTool != QuickActionItem.DECODER_BADGE &&
                            displacedHudTool !in currentVisualRibbon
                        ) {
                            val insertIdx = if (vacatedIdx >= 0) {
                                vacatedIdx.coerceIn(0, currentVisualRibbon.size)
                            } else {
                                currentVisualRibbon.size
                            }
                            currentVisualRibbon.add(insertIdx, displacedHudTool)
                        }
                    }
                    draftHudSlots = currentMap
                    draftRibbonOrder = normalizeRibbonOrder(
                        fromVisualRibbonOrder(currentVisualRibbon),
                        currentMap
                    )
                    selectedEmptySlot = null
                },
                onCancel = {
                    activeDraggedHudItem = null
                    draftHudSlots = hudSlotAssignments
                    draftRibbonOrder = normalizeRibbonOrder(pinnedRibbonItems, hudSlotAssignments)
                    isHudCustomizeMode = false
                    selectedEmptySlot = null
                },
                onApply = {
                    activeDraggedHudItem = null
                    val finalRibbonOrder = normalizeRibbonOrder(draftRibbonOrder, draftHudSlots)
                    viewModel.applyHudSlotAssignments(draftHudSlots, finalRibbonOrder)
                    isHudCustomizeMode = false
                    selectedEmptySlot = null
                }
            )
        }

        // 8C. SECTION 5.4: VISIBLE TOP-LEVEL FLOATING GHOST ICON DURING DRAG-AND-DROP (zIndex = 200f)
        val draggedItem = activeDraggedHudItem
        if (draggedItem != null && isHudCustomizeMode) {
            val density = LocalDensity.current
            val halfSizePx = with(density) { 26.dp.toPx() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .zIndex(200f)
                    .offset {
                        IntOffset(
                            x = (activeDragFingerRootOffset.x - halfSizePx).roundToInt(),
                            y = (activeDragFingerRootOffset.y - halfSizePx).roundToInt()
                        )
                    }
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color(0xF222222C))
                    .border(2.dp, Color(0xFF4ADE80), CircleShape)
                    .testTag("floating_drag_hud_ghost_icon")
            ) {
                when (draggedItem) {
                    QuickActionItem.DECODER_BADGE -> {
                        Text(
                            text = activeDecoder.badge,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                    }
                    QuickActionItem.SPEED -> {
                        Text(
                            text = formatSpeedLabel(playbackSpeed),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                    }
                    else -> {
                        QuickActionIconGraphic(
                            item = draggedItem,
                            loopMode = loopMode,
                            isMuted = isMuted,
                            tint = Color(0xFF4ADE80),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }

        // 9A. CENTERED ASPECT RATIO MODE PILL (1.2s auto-hide on mode switch)
        AnimatedVisibility(
            visible = aspectRatioPillText != null && !isSystemPipMode,
            enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.92f, animationSpec = tween(140)),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.96f, animationSpec = tween(180)),
            modifier = Modifier
                .align(Alignment.Center)
                .zIndex(16f)
        ) {
            ThemedPlayerHudPill(
                controlsTheme = globalSettings.playerControlsTheme,
                glassStyle = onyxTheme.glassStyle,
                accentColor = onyxTheme.cinemaSafeAccent,
                horizontalPadding = 16.dp,
                verticalPadding = 9.dp,
                contentSpacing = 8.dp,
                modifier = Modifier.testTag("aspect_ratio_mode_pill")
            ) { pillTokens ->
                Icon(
                    imageVector = Icons.Default.AspectRatio,
                    contentDescription = stringResource(R.string.cd_aspect_ratio_mode),
                    tint = pillTokens.accentIconTint,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = aspectRatioPillText ?: "",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = pillTokens.textColor,
                    style = TextStyle(shadow = pillTokens.textShadow)
                )
            }
        }

        // 9. POINT 2: UNIFIED ABOVE-SLIDER IN-PLAYER NOTIFICATION PILL (zIndex = 15f — cleanly overlaps subtitles at exact same line)
        val activePlayerNotificationText = if (showBackExitPrompt) {
            "Press back again to exit"
        } else {
            toastMessage
        }
        AnimatedVisibility(
            visible = activePlayerNotificationText != null && !isSystemPipMode,
            enter = fadeIn(tween(180)) + slideInVertically { it / 2 },
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .zIndex(15f)
                .graphicsLayer {
                    translationY = -hudAboveSliderBottomPx
                }
        ) {
            ThemedPlayerHudPill(
                controlsTheme = globalSettings.playerControlsTheme,
                glassStyle = onyxTheme.glassStyle,
                accentColor = onyxTheme.cinemaSafeAccent,
                horizontalPadding = 14.dp,
                verticalPadding = 6.dp
            ) { pillTokens ->
                Text(
                    text = activePlayerNotificationText ?: "",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = pillTokens.textColor,
                    style = TextStyle(shadow = pillTokens.textShadow)
                )
            }
        }

        // 9B. TOP-CENTER HOLD-TO-SPEED PILL (Direct child of outermost unpadded BoxWithConstraints — exact 50% horizontal center)
        val speedHoldCutoutTopDp = with(layoutDensity) {
            WindowInsets.displayCutout.getTop(layoutDensity).toDp()
        }
        val speedHoldTopPaddingDp = if (isLandscape) {
            22.dp
        } else {
            maxOf(speedHoldCutoutTopDp + 8.dp, 44.dp)
        }
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .zIndex(15f)
                .padding(top = speedHoldTopPaddingDp)
        ) {
            AnimatedVisibility(
                visible = isSpeedHoldPillVisible && !isLocked && !isSystemPipMode,
                enter = fadeIn() + scaleIn(initialScale = 0.88f),
                exit = fadeOut() + scaleOut(targetScale = 0.88f),
                modifier = Modifier.testTag("long_press_speed_pill")
            ) {
                ThemedPlayerHudPill(
                    controlsTheme = globalSettings.playerControlsTheme,
                    glassStyle = onyxTheme.glassStyle,
                    accentColor = onyxTheme.cinemaSafeAccent,
                    horizontalPadding = 14.dp,
                    verticalPadding = 6.dp,
                    contentSpacing = 5.dp
                ) { pillTokens ->
                    Text(
                        text = stringResource(R.string.player_speed_label_format, formatSpeedLabel(gestureConfig.longPressSpeedMultiplier)),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = pillTokens.textColor,
                        style = TextStyle(shadow = pillTokens.textShadow)
                    )
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = stringResource(R.string.cd_fast_forward),
                        tint = pillTokens.speedChevronTint,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        // 10. CENTER MODALS
        when (activeModal) {
            ActivePlayerModal.PLAYBACK_SPEED -> {
                PlaybackSpeedDialog(
                    currentSpeed = playbackSpeed,
                    onSpeedChange = { playerEngine.setPlaybackSpeed(it) },
                    onDismiss = {
                        activeModal = ActivePlayerModal.NONE
                        lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                    },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .zIndex(26f)
                )
            }
            ActivePlayerModal.SLEEP_TIMER -> {
                SleepTimerDialog(
                    remainingSec = sleepTimerRemainingSec?.toLong(),
                    sleepAtEnd = sleepAtEndOfVideo,
                    onSelectMinutes = { mins, end ->
                        playerEngine.startSleepTimer(mins, end)
                        if (globalSettings.appUiTheme == com.example.model.AppUiTheme.AUREOLE && (end || (mins != null && mins > 0))) {
                            playerEngine.showGlassToast(localizedContext.getString(R.string.theme_aureole_toast_sleep_timer))
                        }
                    },
                    onDismiss = {
                        activeModal = ActivePlayerModal.NONE
                        lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                    },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .zIndex(26f)
                )
            }
            ActivePlayerModal.CUSTOMISE_RIBBON -> {
                CustomiseRibbonDialog(
                    pinnedItems = pinnedRibbonItems,
                    onToggleItem = { viewModel.togglePinnedRibbonItem(it) },
                    onMoveItem = { item, dir -> viewModel.movePinnedRibbonItem(item, dir) },
                    onDismiss = {
                        activeModal = ActivePlayerModal.NONE
                        lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                    }
                )
            }
            else -> {}
        }

        if (showNetworkStreamDialog) {
            PlayerNetworkStreamDialog(
                onPlayStream = { url, title ->
                    viewModel.addAndPlayStreamUrl(url, title)
                },
                onDismiss = {
                    showNetworkStreamDialog = false
                    lastOverlayDismissRealtimeMs = android.os.SystemClock.elapsedRealtime()
                },
                modifier = Modifier
                    .align(Alignment.Center)
                    .zIndex(26f)
            )
        }

        // Point 6: Vault PIN Lock overlay over paused player when returning from background after > 5 seconds
        if (isPlayingFromVault && isVaultPinConfigured && !isVaultUnlocked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF090A0E))
                    .zIndex(99f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                VaultPinPadLockView(
                    hasRecoveryPhrase = viewModel.prefs.hasVaultRecoveryPhrase,
                    onVerifyPin = { pin ->
                        val unlocked = viewModel.attemptUnlockVaultWithPin(pin)
                        if (unlocked) {
                            playerEngine.play()
                        }
                        unlocked
                    },
                    onVerifyRecoveryPhrase = { phrase ->
                        val unlocked = viewModel.attemptUnlockVaultWithRecovery(phrase)
                        if (unlocked) {
                            playerEngine.play()
                        }
                        unlocked
                    },
                    onBackClick = {
                        restoreSystemBrightness()
                        viewModel.exitVaultPinLockToHome()
                    },
                    showTopBackArrow = true
                )
            }
        }

        // Visible Playback Error Dialog (human-readable message + collapsible technical details)
        val activePlaybackError = playbackError ?: playbackErrorMessage?.let { msg ->
            OnyxMappedPlaybackError(
                friendlyMessage = msg,
                technicalDetails = msg
            )
        }
        if (activePlaybackError != null && !isSystemPipMode) {
            OnyxPlaybackErrorDialog(
                error = activePlaybackError,
                onDismiss = { handleExitPlayer() },
                modifier = Modifier.zIndex(95f)
            )
        }
        if (isClosingPlayer) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(OledBlack)
                    .zIndex(1000f)
            )
        }
    }
    }
}

@Composable
private fun BitmapSubtitleOverlayLeaf(
    playerEngine: com.example.player.PlayerEngineManager,
    customization: SubtitleCustomization,
    modifier: Modifier = Modifier
) {
    val bitmapCues by playerEngine.activeBitmapCues.collectAsState()
    if (bitmapCues.isEmpty()) return
    val fallbackScale = com.example.player.OnyxBitmapCueTransformer.computeBitmapScaleFactor(
        customization.fontSizeSp
    )
    BoxWithConstraints(modifier = modifier) {
        val containerWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val containerHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val density = LocalDensity.current
        bitmapCues.forEach { cue ->
            val bmp = cue.bitmap ?: return@forEach
            val imageBitmap = remember(bmp) { bmp.asImageBitmap() }
            val hasExplicitFractions = cue.size != Cue.DIMEN_UNSET && cue.size > 0f &&
                cue.bitmapHeight != Cue.DIMEN_UNSET && cue.bitmapHeight > 0f
            val widthFraction: Float
            val heightFraction: Float
            if (hasExplicitFractions) {
                widthFraction = cue.size.coerceIn(0.05f, 1.0f)
                heightFraction = cue.bitmapHeight.coerceIn(0.02f, 1.0f)
            } else {
                val baseWidthFraction = (bmp.width.toFloat() / containerWidthPx).coerceIn(0.1f, 0.92f)
                val aspect = if (bmp.width > 0) bmp.height.toFloat() / bmp.width.toFloat() else 0.15f
                val baseHeightFraction = ((baseWidthFraction * containerWidthPx * aspect) / containerHeightPx)
                    .coerceIn(0.02f, 0.85f)
                val maxByW = com.example.player.OnyxBitmapCueTransformer.MAX_BITMAP_WIDTH_FRACTION / baseWidthFraction
                val maxByH = com.example.player.OnyxBitmapCueTransformer.MAX_BITMAP_HEIGHT_FRACTION / baseHeightFraction
                val effectiveScale = minOf(fallbackScale, maxByW, maxByH).coerceAtLeast(0.10f)
                widthFraction = (baseWidthFraction * effectiveScale).coerceIn(0.05f, 1.0f)
                heightFraction = (baseHeightFraction * effectiveScale).coerceIn(0.02f, 1.0f)
            }
            val cueWidthPx = widthFraction * containerWidthPx
            val cueHeightPx = heightFraction * containerHeightPx
            val posX = if (cue.position != Cue.DIMEN_UNSET) {
                val anchorX = cue.position.coerceIn(0f, 1f) * containerWidthPx
                when (cue.positionAnchor) {
                    Cue.ANCHOR_TYPE_MIDDLE -> anchorX - cueWidthPx * 0.5f
                    Cue.ANCHOR_TYPE_END -> anchorX - cueWidthPx
                    else -> anchorX
                }
            } else {
                (containerWidthPx - cueWidthPx) * 0.5f
            }.coerceIn(0f, (containerWidthPx - cueWidthPx).coerceAtLeast(0f))
            val posY = if (cue.line != Cue.DIMEN_UNSET && cue.lineType == Cue.LINE_TYPE_FRACTION) {
                val anchorY = cue.line.coerceIn(0f, 1f) * containerHeightPx
                when (cue.lineAnchor) {
                    Cue.ANCHOR_TYPE_MIDDLE -> anchorY - cueHeightPx * 0.5f
                    Cue.ANCHOR_TYPE_END -> anchorY - cueHeightPx
                    else -> anchorY
                }
            } else {
                (containerHeightPx - cueHeightPx) * 0.90f
            }.coerceIn(0f, (containerHeightPx - cueHeightPx).coerceAtLeast(0f))

            Image(
                bitmap = imageBitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
                    .size(
                        width = with(density) { cueWidthPx.toDp() },
                        height = with(density) { cueHeightPx.toDp() }
                    )
            )
        }
    }
}

@Composable
private fun LiveSubtitleOverlayLeaf(
    playerEngine: com.example.player.PlayerEngineManager,
    customization: SubtitleCustomization,
    modifier: Modifier = Modifier
) {
    val activeSubtitleText by playerEngine.activeSubtitleText.collectAsState()
    val activeSubtitleMarkup by playerEngine.activeSubtitleMarkup.collectAsState()
    val displayText = activeSubtitleMarkup?.takeIf { it.isNotBlank() } ?: activeSubtitleText.orEmpty()
    AnimatedVisibility(
        visible = displayText.isNotBlank(),
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        LiveSubtitleOverlayCueBox(
            text = displayText,
            customization = customization
        )
    }
}

@Composable
private fun LiveDecoderTelemetryLeaf(
    playerEngine: com.example.player.PlayerEngineManager,
    decoderBadge: String,
    resolutionBadge: String
) {
    val liveTelemetry by playerEngine.liveTelemetry.collectAsState()
    LiveDecoderTelemetryHud(
        telemetry = liveTelemetry,
        decoderBadge = decoderBadge,
        resolutionBadge = resolutionBadge
    )
}

/**
 * Point 1A: Dedicated @Stable state holder for the isolated bottom timeline bar.
 * Never read timelineClock.positionMs inside NocturnePlayerScreen so only IsolatedBottomTimelineBar recomposes on ticks.
 */
@Stable
class TimelineClockState(initialPositionMs: Long = 0L, initialDurationMs: Long = 1L) {
    var positionMs by mutableLongStateOf(initialPositionMs)
    var durationMs by mutableLongStateOf(initialDurationMs)
    var pendingSeekTargetMs: Long = -1L
    var seekLockUntilRealtimeMs: Long = 0L
}

@Composable
fun IsolatedBottomTimelineBar(
    timelineClock: TimelineClockState,
    isUserScrubbing: Boolean,
    scrubPreviewPositionMsState: androidx.compose.runtime.LongState,
    fallbackDurationMs: Long,
    bufferedPositionMs: Long? = null,
    calibrationOffsetMs: Long,
    sliderTheme: PlayerSliderTheme,
    isPlaying: Boolean,
    playedTrackColor: Color,
    accentColor: Color,
    showRemainingTimeOnTimeline: Boolean,
    chapterBarAlpha: Float = 1f,
    onToggleRemainingTime: () -> Unit,
    onSeekbarTouchStateChanged: (Boolean) -> Unit = {},
    onSliderWidthChanged: (Int) -> Unit = {},
    onSliderBoundsChanged: (Rect) -> Unit = {},
    onScrubStart: (Long) -> Unit,
    onScrubMove: (Long, Boolean) -> Unit,
    onScrubEnd: (Long, Boolean) -> Unit,
    onSeekTo: (Long) -> Unit,
    resolveSeekTargetMs: (Long) -> Long = { it },
    chapters: List<VideoChapter> = emptyList(),
    onPreviousChapter: () -> Unit = {},
    onNextChapter: () -> Unit = {},
    onOpenChaptersDrawer: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val safeDur = maxOf(fallbackDurationMs, timelineClock.durationMs, 1L)
    val activePositionMs = if (isUserScrubbing) {
        scrubPreviewPositionMsState.longValue
    } else {
        timelineClock.positionMs
    }
    val displayedPositionMs = if (isUserScrubbing) {
        scrubPreviewPositionMsState.longValue
    } else {
        (activePositionMs + calibrationOffsetMs).coerceIn(0L, safeDur)
    }

    val timestampShadowStyle = remember {
        TextStyle(
            shadow = Shadow(
                color = Color.Black.copy(alpha = 0.85f),
                offset = Offset(0f, 1.5f),
                blurRadius = 6f
            )
        )
    }

    val isLiquidCapsule = sliderTheme == PlayerSliderTheme.LIQUID_CAPSULE
    val liquidTimestampScrubProgress by animateFloatAsState(
        targetValue = if (isLiquidCapsule && isUserScrubbing) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 460f),
        label = "liquidCapsuleTimestampLift"
    )

    val timelineRow: @Composable () -> Unit = {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier.fillMaxWidth()
        ) {
            Text(
                text = formatDuration(displayedPositionMs),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = Color.White,
                style = timestampShadowStyle,
                modifier = if (isLiquidCapsule) {
                    Modifier.graphicsLayer {
                        val lift = liquidTimestampScrubProgress
                        scaleX = 1f + 0.04f * lift
                        scaleY = 1f + 0.04f * lift
                        alpha = 0.86f + 0.14f * lift
                    }
                } else {
                    Modifier
                }
            )

            OnyxCapsuleTimelineScrubber(
                currentPositionMs = activePositionMs,
                durationMs = safeDur,
                bufferedPositionMs = bufferedPositionMs,
                sliderTheme = sliderTheme,
                isPlaying = isPlaying,
                playedTrackColor = playedTrackColor,
                accentColor = accentColor,
                chapters = chapters,
                onSeekbarTouchStateChanged = onSeekbarTouchStateChanged,
                onScrubStart = onScrubStart,
                onScrubMove = onScrubMove,
                onScrubEnd = { finalMs, canceled ->
                    if (!canceled) {
                        timelineClock.positionMs = resolveSeekTargetMs(finalMs)
                    }
                    onScrubEnd(finalMs, canceled)
                },
                onSeekTo = { targetMs ->
                    timelineClock.positionMs = resolveSeekTargetMs(targetMs)
                    onSeekTo(targetMs)
                },
                resolveSeekTargetMs = resolveSeekTargetMs,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
                    .onSizeChanged { size ->
                        if (size.width > 0) {
                            onSliderWidthChanged(size.width)
                        }
                    }
                    .onGloballyPositioned { coords ->
                        if (coords.isAttached) {
                            onSliderBoundsChanged(coords.boundsInRoot())
                        }
                    }
            )

            val rightTimeText = if (showRemainingTimeOnTimeline) {
                formatDuration((safeDur - displayedPositionMs).coerceAtLeast(0L), prefixNegative = true)
            } else {
                formatDuration(safeDur)
            }
            Text(
                text = rightTimeText,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = Color.White,
                style = timestampShadowStyle,
                modifier = Modifier
                    .then(
                        if (isLiquidCapsule) {
                            Modifier.graphicsLayer {
                                val lift = liquidTimestampScrubProgress
                                scaleX = 1f + 0.04f * lift
                                scaleY = 1f + 0.04f * lift
                                alpha = 0.86f + 0.14f * lift
                            }
                        } else {
                            Modifier
                        }
                    )
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onToggleRemainingTime)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .testTag("toggle_remaining_time")
            )
        }
    }

    if (chapters.isEmpty()) {
        timelineRow()
    } else {
        Column(modifier = Modifier.fillMaxWidth()) {
            ActiveChapterIndicatorBar(
                chapters = chapters,
                currentPositionMs = activePositionMs,
                accentColor = accentColor,
                onPreviousChapter = { if (!isUserScrubbing) onPreviousChapter() },
                onNextChapter = { if (!isUserScrubbing) onNextChapter() },
                onOpenChaptersDrawer = { if (!isUserScrubbing) onOpenChaptersDrawer() },
                modifier = Modifier.graphicsLayer { alpha = chapterBarAlpha }
            )
            timelineRow()
        }
    }
}

private fun formatSignedSeekDelta(deltaMs: Long): String {
    val absMs = kotlin.math.abs(deltaMs)
    val totalSec = absMs / 1000L
    val sign = if (deltaMs >= 0L) "+" else "-"
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%s%d:%02d:%02d", sign, hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%s%02d:%02d", sign, minutes, seconds)
    }
}

/**
 * Lightweight, zero-relayout pill displaying live scrub timestamp + signed delta (e.g., `41:06 +40:38`)
 * during full-screen Media3 live scrubbing without blocking the center of the video frame.
 */
@Composable
private fun LiveScrubTimestampPill(
    visible: Boolean,
    isSeekBarScrubbing: Boolean,
    scrubPreviewPositionMsState: androidx.compose.runtime.LongState,
    dragStartPosMs: Long,
    durationMs: Long,
    sliderBoundsInRoot: Rect?,
    rootWidthPx: Int,
    rootHeightPx: Int,
    sliderTrackCenterFromBottomPx: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val pillAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = if (visible) 100 else 110),
        label = "liveScrubPillAlpha"
    )
    val pillScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.94f,
        animationSpec = tween(durationMillis = if (visible) 100 else 110),
        label = "liveScrubPillScale"
    )

    if (!visible && pillAlpha <= 0.01f) return

    var lastWasSeekBarScrubbing by remember { mutableStateOf(isSeekBarScrubbing) }
    if (visible) {
        lastWasSeekBarScrubbing = isSeekBarScrubbing
    }
    val anchorAboveSeekBar = if (visible) isSeekBarScrubbing else lastWasSeekBarScrubbing

    val safeDur = durationMs.coerceAtLeast(1L)

    val capsuleShape = remember { RoundedCornerShape(50) }
    var pillSizePx by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val cutoutInsets = WindowInsets.displayCutout
    val statusInsets = WindowInsets.statusBars
    val cutoutLeftPx = cutoutInsets.getLeft(density, layoutDirection).toFloat()
    val cutoutRightPx = cutoutInsets.getRight(density, layoutDirection).toFloat()
    val cutoutTopPx = maxOf(
        cutoutInsets.getTop(density).toFloat(),
        statusInsets.getTop(density).toFloat()
    )
    val edgeMarginPx = with(density) { 16.dp.toPx() }
    val safeLeftPx = maxOf(edgeMarginPx, cutoutLeftPx + with(density) { 8.dp.toPx() })
    val safeRightPx = maxOf(edgeMarginPx, cutoutRightPx + with(density) { 8.dp.toPx() })
    val gapAboveBarPx = with(density) { 12.dp.toPx() }
    val fallbackSliderHalfHeightPx = with(density) { 16.dp.toPx() }
    val minTopMarginPx = with(density) { 12.dp.toPx() }
    val landscapeTopMarginPx = with(density) { 22.dp.toPx() }
    val portraitMinTopMarginPx = with(density) { 44.dp.toPx() }
    val portraitCutoutGapPx = with(density) { 8.dp.toPx() }
    val fallbackPillW = with(density) { 148.dp.toPx() }
    val fallbackPillH = with(density) { 30.dp.toPx() }
    val isLandscape = rootWidthPx >= rootHeightPx

    Box(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .testTag("live_scrub_timestamp_pill")
                .onSizeChanged { measured ->
                    if (measured.width > 0 && measured.height > 0) {
                        pillSizePx = measured
                    }
                }
                .graphicsLayer {
                    alpha = pillAlpha
                    scaleX = pillScale
                    scaleY = pillScale
                    val pillW = if (pillSizePx.width > 0) pillSizePx.width.toFloat() else fallbackPillW
                    val pillH = if (pillSizePx.height > 0) pillSizePx.height.toFloat() else fallbackPillH
                    val rootW = rootWidthPx.coerceAtLeast(1).toFloat()
                    val rootH = rootHeightPx.coerceAtLeast(1).toFloat()
                    val maxLeftPx = (rootW - pillW - safeRightPx).coerceAtLeast(safeLeftPx)

                    if (anchorAboveSeekBar) {
                        val currentPosMs = scrubPreviewPositionMsState.longValue.coerceIn(0L, safeDur)
                        val fraction = (currentPosMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
                        val trackLeft = sliderBoundsInRoot?.left ?: safeLeftPx
                        val trackWidth = sliderBoundsInRoot?.width?.takeIf { it > 1f }
                            ?: (rootW - safeLeftPx - safeRightPx).coerceAtLeast(1f)
                        val thumbCenterX = trackLeft + fraction * trackWidth
                        translationX = (thumbCenterX - pillW / 2f).coerceIn(safeLeftPx, maxLeftPx)

                        val anchorTopY = sliderBoundsInRoot?.top?.takeIf { it > 0f }
                            ?: (rootH - sliderTrackCenterFromBottomPx - fallbackSliderHalfHeightPx)
                        val minTopY = cutoutTopPx + minTopMarginPx
                        translationY = (anchorTopY - pillH - gapAboveBarPx).coerceAtLeast(minTopY)
                    } else {
                        translationX = ((rootW - pillW) * 0.5f).coerceIn(safeLeftPx, maxLeftPx)
                        translationY = if (isLandscape) {
                            maxOf(cutoutTopPx + portraitCutoutGapPx, landscapeTopMarginPx)
                        } else {
                            maxOf(cutoutTopPx + portraitCutoutGapPx, portraitMinTopMarginPx)
                        }
                    }
                }
                .clip(capsuleShape)
                .background(Color.Black.copy(alpha = 0.84f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), capsuleShape)
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            LiveScrubTimestampTextLeaf(
                scrubPreviewPositionMsState = scrubPreviewPositionMsState,
                dragStartPosMs = dragStartPosMs,
                safeDur = safeDur,
                accentColor = accentColor
            )
        }
    }
}

@Composable
private fun LiveScrubTimestampTextLeaf(
    scrubPreviewPositionMsState: androidx.compose.runtime.LongState,
    dragStartPosMs: Long,
    safeDur: Long,
    accentColor: Color
) {
    val targetSec by remember(safeDur) {
        androidx.compose.runtime.derivedStateOf {
            scrubPreviewPositionMsState.longValue.coerceIn(0L, safeDur) / 1000L
        }
    }
    val deltaSec by remember(safeDur, dragStartPosMs) {
        androidx.compose.runtime.derivedStateOf {
            (scrubPreviewPositionMsState.longValue.coerceIn(0L, safeDur) - dragStartPosMs) / 1000L
        }
    }
    val formattedTime = remember(targetSec) { formatDuration(targetSec * 1000L) }
    val formattedDelta = remember(deltaSec) { formatSignedSeekDelta(deltaSec * 1000L) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = formattedTime,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = Color.White,
            maxLines = 1
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = formattedDelta,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            color = accentColor,
            maxLines = 1
        )
    }
}

@Composable
private fun ThemedTransportCluster(
    theme: PlayerControlsTheme,
    isPlaying: Boolean,
    isPortrait: Boolean,
    accentColor: Color,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val playIcon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow
    val playContentDesc = stringResource(if (isPlaying) R.string.cd_pause else R.string.action_play)
    // Section 6: Prev and Next are identical 44.dp buttons with symmetric 18.dp spacing around the 60.dp Play/Pause button
    val centerSize = 60.dp
    val spacing = 18.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
    ) {
    when (theme) {
        PlayerControlsTheme.DEFAULT_ONYX_CLASSIC -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(0.7.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                        .testTag("previous_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous_video),
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(centerSize)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(onClick = onPlayPause)
                        .testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = playIcon,
                        contentDescription = playContentDesc,
                        tint = OledBlack,
                        modifier = Modifier.size(30.dp)
                    )
                }

                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(0.7.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                        .testTag("next_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_video),
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        PlayerControlsTheme.FROSTED_SQUIRCLE -> {
            val squircle = RoundedCornerShape(14.dp)
            val specularBorder = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.10f))
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(squircle)
                        .background(Color(0xDD1A1C24))
                        .border(0.9.dp, specularBorder, squircle)
                        .clickable(onClick = onPrevious)
                        .testTag("previous_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous_video),
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(centerSize)
                        .clip(squircle)
                        .background(Color(0xF0252834))
                        .border(1.2.dp, specularBorder, squircle)
                        .clickable(onClick = onPlayPause)
                        .testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = playIcon,
                        contentDescription = playContentDesc,
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(squircle)
                        .background(Color(0xDD1A1C24))
                        .border(0.9.dp, specularBorder, squircle)
                        .clickable(onClick = onNext)
                        .testTag("next_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_video),
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        PlayerControlsTheme.MINIMAL_WIREFRAME -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Transparent)
                        .border(1.3.dp, Color.White.copy(alpha = 0.72f), CircleShape)
                        .clickable(onClick = onPrevious)
                        .testTag("previous_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous_video),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(centerSize)
                        .clip(CircleShape)
                        .background(Color.Transparent)
                        .border(1.5.dp, accentColor, CircleShape)
                        .clickable(onClick = onPlayPause)
                        .testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = playIcon,
                        contentDescription = playContentDesc,
                        tint = accentColor,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Transparent)
                        .border(1.3.dp, Color.White.copy(alpha = 0.72f), CircleShape)
                        .clickable(onClick = onNext)
                        .testTag("next_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_video),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        PlayerControlsTheme.CINEMA_DOCK -> {
            // Unified floating smoked-glass stadium dock capsule (height = 66.dp, RoundedCornerShape(33.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(66.dp)
                    .clip(RoundedCornerShape(33.dp))
                    .background(Color(0xE814161E))
                    .border(1.dp, accentColor.copy(alpha = 0.42f), RoundedCornerShape(33.dp))
                    .padding(horizontal = 16.dp)
            ) {
                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .testTag("previous_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous_video),
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(centerSize)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(onClick = onPlayPause)
                        .testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = playIcon,
                        contentDescription = playContentDesc,
                        tint = OledBlack,
                        modifier = Modifier.size(28.dp)
                    )
                }

                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .testTag("next_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_video),
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        PlayerControlsTheme.SEGMENTED_PILL -> {
            // Matching horizontal stadium Play/Pause pill (74.dp x 52.dp) flanked by compact rounded-pill Prev & Next buttons
            val sidePillShape = RoundedCornerShape(18.dp)
            val centerPillShape = RoundedCornerShape(50)
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(48.dp)
                        .height(40.dp)
                        .clip(sidePillShape)
                        .background(Color(0xDE161822))
                        .border(0.9.dp, Color.White.copy(alpha = 0.22f), sidePillShape)
                        .clickable(onClick = onPrevious)
                        .testTag("previous_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous_video),
                        tint = TextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(74.dp)
                        .height(52.dp)
                        .clip(centerPillShape)
                        .background(Color.White)
                        .clickable(onClick = onPlayPause)
                        .testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = playIcon,
                        contentDescription = playContentDesc,
                        tint = OledBlack,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(48.dp)
                        .height(40.dp)
                        .clip(sidePillShape)
                        .background(Color(0xDE161822))
                        .border(0.9.dp, Color.White.copy(alpha = 0.22f), sidePillShape)
                        .clickable(onClick = onNext)
                        .testTag("next_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_video),
                        tint = TextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }

        PlayerControlsTheme.TACTILE_MATTE -> {
            // Deep opaque carbon-matte (#0B0B0E) buttons with dual concentric bevel rings (1.5dp outer dark border + 0.8dp inner accent ring)
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0B0B0E))
                        .border(1.5.dp, Color(0xFF282A34), CircleShape)
                        .padding(3.dp)
                        .border(0.8.dp, accentColor.copy(alpha = 0.55f), CircleShape)
                        .clickable(onClick = onPrevious)
                        .testTag("previous_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous_video),
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(centerSize)
                        .clip(CircleShape)
                        .background(Color(0xFF0B0B0E))
                        .border(1.5.dp, Color(0xFF2C2E3A), CircleShape)
                        .padding(4.dp)
                        .border(0.9.dp, accentColor, CircleShape)
                        .clickable(onClick = onPlayPause)
                        .testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = playIcon,
                        contentDescription = playContentDesc,
                        tint = accentColor,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0B0B0E))
                        .border(1.5.dp, Color(0xFF282A34), CircleShape)
                        .padding(3.dp)
                        .border(0.8.dp, accentColor.copy(alpha = 0.55f), CircleShape)
                        .clickable(onClick = onNext)
                        .testTag("next_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_video),
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        PlayerControlsTheme.DYNAMIC_ACCENT_GLOW -> {
            // Center Play/Pause button adopts active Curated Accent Color with soft radial outer glow
            val onAccentIconColor = if (
                (0.299f * accentColor.red + 0.587f * accentColor.green + 0.114f * accentColor.blue) > 0.58f
            ) OledBlack else Color.White

            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.18f))
                        .border(1.1.dp, accentColor.copy(alpha = 0.65f), CircleShape)
                        .clickable(onClick = onPrevious)
                        .testTag("previous_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous_video),
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .shadow(
                            elevation = 18.dp,
                            shape = CircleShape,
                            ambientColor = accentColor,
                            spotColor = accentColor
                        )
                        .size(centerSize)
                        .clip(CircleShape)
                        .background(accentColor)
                        .border(1.4.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                        .clickable(onClick = onPlayPause)
                        .testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = playIcon,
                        contentDescription = playContentDesc,
                        tint = onAccentIconColor,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.18f))
                        .border(1.1.dp, accentColor.copy(alpha = 0.65f), CircleShape)
                        .clickable(onClick = onNext)
                        .testTag("next_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_video),
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        PlayerControlsTheme.PURE_GLASS -> {
            // 8. Pure Glass: Curved optical-glass circular discs with directional specular rim,
            // subtle inner top crescent highlight & 120Hz–144Hz tactile spring press (0.93f)
            val glow = LocalOnyxThemeState.current.borderGlowIntensity.coerceIn(0f, 1f)
            val prevInteraction = remember { MutableInteractionSource() }
            val playInteraction = remember { MutableInteractionSource() }
            val nextInteraction = remember { MutableInteractionSource() }
            val prevPressed by prevInteraction.collectIsPressedAsState()
            val playPressed by playInteraction.collectIsPressedAsState()
            val nextPressed by nextInteraction.collectIsPressedAsState()
            val prevScale by animateFloatAsState(
                targetValue = if (prevPressed) 0.93f else 1f,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
                label = "pureGlassPrevScale"
            )
            val playScale by animateFloatAsState(
                targetValue = if (playPressed) 0.93f else 1f,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
                label = "pureGlassPlayScale"
            )
            val nextScale by animateFloatAsState(
                targetValue = if (nextPressed) 0.93f else 1f,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
                label = "pureGlassNextScale"
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .graphicsLayer {
                            scaleX = prevScale
                            scaleY = prevScale
                        }
                        .pureGlassHudDisc(
                            glowIntensity = glow,
                            isLit = false,
                            isPressed = prevPressed,
                            isHero = false,
                            accentColor = accentColor
                        )
                        .clickable(
                            interactionSource = prevInteraction,
                            indication = null,
                            onClick = onPrevious
                        )
                        .testTag("previous_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous_video),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(centerSize)
                        .graphicsLayer {
                            scaleX = playScale
                            scaleY = playScale
                        }
                        .pureGlassHudDisc(
                            glowIntensity = glow,
                            isLit = false,
                            isPressed = playPressed,
                            isHero = true,
                            accentColor = accentColor
                        )
                        .clickable(
                            interactionSource = playInteraction,
                            indication = null,
                            onClick = onPlayPause
                        )
                        .testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = playIcon,
                        contentDescription = playContentDesc,
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .graphicsLayer {
                            scaleX = nextScale
                            scaleY = nextScale
                        }
                        .pureGlassHudDisc(
                            glowIntensity = glow,
                            isLit = false,
                            isPressed = nextPressed,
                            isHero = false,
                            accentColor = accentColor
                        )
                        .clickable(
                            interactionSource = nextInteraction,
                            indication = null,
                            onClick = onNext
                        )
                        .testTag("next_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_video),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        PlayerControlsTheme.MATERIAL_EXPRESSIVE -> {
            // 9. Material Expressive: Android 16 Connected Button Group (Prev - Hero Play/Pause - Next)
            val m3Hint = LocalOnyxThemeState.current.m3Primary
            val m3 = remember(accentColor, m3Hint) { resolveM3eCinemaTokens(accentColor, m3Hint) }
            val heroWidth = 68.dp
            val heroHeight = 60.dp
            val sideWidth = 52.dp
            val sideHeight = 54.dp
            val heroCorner by animateDpAsState(
                targetValue = if (isPlaying) 18.dp else heroHeight / 2f,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
                label = "m3ePlayPauseCorner"
            )
            val prevShape = RoundedCornerShape(
                topStart = 28.dp,
                bottomStart = 28.dp,
                topEnd = 10.dp,
                bottomEnd = 10.dp
            )
            val nextShape = RoundedCornerShape(
                topStart = 10.dp,
                bottomStart = 10.dp,
                topEnd = 28.dp,
                bottomEnd = 28.dp
            )
            val prevInteraction = remember { MutableInteractionSource() }
            val playInteraction = remember { MutableInteractionSource() }
            val nextInteraction = remember { MutableInteractionSource() }
            val prevPressed by prevInteraction.collectIsPressedAsState()
            val playPressed by playInteraction.collectIsPressedAsState()
            val nextPressed by nextInteraction.collectIsPressedAsState()
            val prevScale by animateFloatAsState(
                targetValue = if (prevPressed) 0.93f else 1f,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
                label = "m3ePrevScale"
            )
            val playScale by animateFloatAsState(
                targetValue = if (playPressed) 0.93f else 1f,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
                label = "m3ePlayScale"
            )
            val nextScale by animateFloatAsState(
                targetValue = if (nextPressed) 0.93f else 1f,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
                label = "m3eNextScale"
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(sideWidth)
                        .height(sideHeight)
                        .graphicsLayer {
                            scaleX = prevScale
                            scaleY = prevScale
                        }
                        .clip(prevShape)
                        .background(M3eSoloButtonFill)
                        .clickable(
                            interactionSource = prevInteraction,
                            indication = ripple(bounded = true, color = Color.White),
                            onClick = onPrevious
                        )
                        .testTag("previous_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous_video),
                        tint = M3eSoloInactiveIcon,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(heroWidth)
                        .height(heroHeight)
                        .graphicsLayer {
                            scaleX = playScale
                            scaleY = playScale
                        }
                        .clip(RoundedCornerShape(heroCorner))
                        .background(m3.primary)
                        .clickable(
                            interactionSource = playInteraction,
                            indication = ripple(bounded = true, color = m3.onPrimary),
                            onClick = onPlayPause
                        )
                        .testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = playIcon,
                        contentDescription = playContentDesc,
                        tint = m3.onPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(sideWidth)
                        .height(sideHeight)
                        .graphicsLayer {
                            scaleX = nextScale
                            scaleY = nextScale
                        }
                        .clip(nextShape)
                        .background(M3eSoloButtonFill)
                        .clickable(
                            interactionSource = nextInteraction,
                            indication = ripple(bounded = true, color = Color.White),
                            onClick = onNext
                        )
                        .testTag("next_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_video),
                        tint = M3eSoloInactiveIcon,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        PlayerControlsTheme.ENDE -> {
            // 10. Ende: Phase 1 neutral twilight-navy transport cluster with antique gold rim
            val ende = com.example.ui.theme.DefaultEndeHudTokens
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(ende.capsuleFill)
                        .border(ende.capsuleBorderWidth, ende.capsuleBorder, CircleShape)
                        .testTag("previous_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous_video),
                        tint = ende.iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(centerSize)
                        .drawBehind {
                            val haloR = (size.minDimension / 2f) * 1.24f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0.00f to Color.Transparent,
                                    0.66f to ende.playHalo,
                                    1.00f to Color.Transparent,
                                    center = center,
                                    radius = haloR
                                ),
                                radius = haloR,
                                center = center
                            )
                        }
                        .clip(CircleShape)
                        .background(ende.capsuleFill)
                        .border(1.2.dp, ende.staffGold.copy(alpha = 0.72f), CircleShape)
                        .clickable(onClick = onPlayPause)
                        .testTag("play_pause_button")
                ) {
                    Icon(
                        imageVector = playIcon,
                        contentDescription = playContentDesc,
                        tint = ende.activeToggleFill,
                        modifier = Modifier.size(30.dp)
                    )
                }

                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(ende.capsuleFill)
                        .border(ende.capsuleBorderWidth, ende.capsuleBorder, CircleShape)
                        .testTag("next_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_video),
                        tint = ende.iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
    }
}

internal fun adaptiveTimelinePollIntervalMs(refreshRateHz: Float): Long {
    return if (refreshRateHz >= 120f) 32L else 50L
}

// ============================================================================
// SECTION 4: ZERO-JITTER SINGLE-AXIS CANVAS TIMELINE SCRUBBER (7 STYLES)
// ============================================================================

private fun findCubicTForX(
    x0: Float,
    x1: Float,
    x2: Float,
    x3: Float,
    targetX: Float
): Float {
    if (targetX <= x0) return 0f
    if (targetX >= x3) return 1f
    var lo = 0f
    var hi = 1f
    for (i in 0 until 10) {
        val mid = (lo + hi) * 0.5f
        val inv = 1f - mid
        val bx = inv * inv * inv * x0 +
            3f * inv * inv * mid * x1 +
            3f * inv * mid * mid * x2 +
            mid * mid * mid * x3
        if (bx < targetX) lo = mid else hi = mid
    }
    return (lo + hi) * 0.5f
}

private fun subdivideCubicBezier(
    out: FloatArray,
    x0: Float, y0: Float,
    x1: Float, y1: Float,
    x2: Float, y2: Float,
    x3: Float, y3: Float,
    t: Float,
    keepRight: Boolean
) {
    val x01 = x0 + (x1 - x0) * t
    val y01 = y0 + (y1 - y0) * t
    val x12 = x1 + (x2 - x1) * t
    val y12 = y1 + (y2 - y1) * t
    val x23 = x2 + (x3 - x2) * t
    val y23 = y2 + (y3 - y2) * t
    val x012 = x01 + (x12 - x01) * t
    val y012 = y01 + (y12 - y01) * t
    val x123 = x12 + (x23 - x12) * t
    val y123 = y12 + (y23 - y12) * t
    val x0123 = x012 + (x123 - x012) * t
    val y0123 = y012 + (y123 - y012) * t
    if (keepRight) {
        out[0] = x0123; out[1] = y0123
        out[2] = x123; out[3] = y123
        out[4] = x23; out[5] = y23
        out[6] = x3; out[7] = y3
    } else {
        out[0] = x0; out[1] = y0
        out[2] = x01; out[3] = y01
        out[4] = x012; out[5] = y012
        out[6] = x0123; out[7] = y0123
    }
}

/**
 * Builds an exact, allocation-free analytic cubic Bezier sine/cosine wave strictly spanning
 * `[startX, endX]` using de Casteljau endpoint subdivision so rounded stroke caps render cleanly
 * with zero flat-clipped stubs, zero polyline stair-stepping, and zero per-frame allocations.
 */
internal fun buildM3eCubicWavePath(
    path: Path,
    scratch: FloatArray,
    startX: Float,
    endX: Float,
    centerY: Float,
    wavelengthPx: Float,
    amplitudePx: Float,
    phaseCycles: Float
): Boolean {
    path.reset()
    if (endX <= startX + 0.5f) return false
    val safeWavelength = wavelengthPx.coerceAtLeast(4f)
    val halfWave = safeWavelength * 0.5f
    val ctrlOffset = 0.36338f * halfWave
    val normalizedPhase = ((phaseCycles % 1f) + 1f) % 1f
    var x = startX - normalizedPhase * safeWavelength
    var atCrest = true
    var started = false
    while (x < endX) {
        val nextX = x + halfWave
        if (nextX <= startX) {
            x = nextX
            atCrest = !atCrest
            continue
        }
        var sx0 = x
        var sy0 = if (atCrest) centerY - amplitudePx else centerY + amplitudePx
        var sx1 = x + ctrlOffset
        var sy1 = sy0
        var sx3 = nextX
        var sy3 = if (atCrest) centerY + amplitudePx else centerY - amplitudePx
        var sx2 = nextX - ctrlOffset
        var sy2 = sy3
        if (sx0 < startX) {
            val tStart = findCubicTForX(sx0, sx1, sx2, sx3, startX)
            subdivideCubicBezier(scratch, sx0, sy0, sx1, sy1, sx2, sy2, sx3, sy3, tStart, keepRight = true)
            sx0 = scratch[0]; sy0 = scratch[1]
            sx1 = scratch[2]; sy1 = scratch[3]
            sx2 = scratch[4]; sy2 = scratch[5]
            sx3 = scratch[6]; sy3 = scratch[7]
        }
        if (sx3 > endX) {
            val tEnd = findCubicTForX(sx0, sx1, sx2, sx3, endX)
            subdivideCubicBezier(scratch, sx0, sy0, sx1, sy1, sx2, sy2, sx3, sy3, tEnd, keepRight = false)
            sx0 = scratch[0]; sy0 = scratch[1]
            sx1 = scratch[2]; sy1 = scratch[3]
            sx2 = scratch[4]; sy2 = scratch[5]
            sx3 = scratch[6]; sy3 = scratch[7]
        }
        if (!started) {
            path.moveTo(sx0, sy0)
            started = true
        }
        path.cubicTo(sx1, sy1, sx2, sy2, sx3, sy3)
        x = nextX
        atCrest = !atCrest
    }
    return started
}

@Composable
private fun OnyxCapsuleTimelineScrubber(
    currentPositionMs: Long,
    durationMs: Long,
    bufferedPositionMs: Long? = null,
    sliderTheme: PlayerSliderTheme = PlayerSliderTheme.DEFAULT,
    isPlaying: Boolean = false,
    playedTrackColor: Color,
    accentColor: Color = Color.White,
    chapters: List<VideoChapter> = emptyList(),
    onSeekbarTouchStateChanged: (Boolean) -> Unit = {},
    onScrubStart: (Long) -> Unit = {},
    onScrubMove: (Long, Boolean) -> Unit = { _, _ -> },
    onScrubEnd: (Long, Boolean) -> Unit = { _, _ -> },
    onSeekTo: (Long) -> Unit,
    resolveSeekTargetMs: (Long) -> Long = { it },
    modifier: Modifier = Modifier
) {
    val safeDur = durationMs.coerceAtLeast(1L)
    val eraEnableStardust = !com.example.ui.components.rememberOnyxReducedMotion() &&
        LocalOnyxThemeState.current.enableFolderEffects
    var isDragging by remember { mutableStateOf(false) }
    var scrubPositionFloat by remember { mutableFloatStateOf(0f) }
    var lastPreviewSeekRealtimeMs by remember { mutableLongStateOf(0L) }

    val safeDurState by rememberUpdatedState(safeDur)
    val onSeekbarTouchStateChangedState by rememberUpdatedState(onSeekbarTouchStateChanged)
    val onScrubStartState by rememberUpdatedState(onScrubStart)
    val onScrubMoveState by rememberUpdatedState(onScrubMove)
    val onScrubEndState by rememberUpdatedState(onScrubEnd)
    val onSeekToState by rememberUpdatedState(onSeekTo)
    val resolveSeekTargetMsState by rememberUpdatedState(resolveSeekTargetMs)

    DisposableEffect(Unit) {
        onDispose {
            if (isDragging) {
                isDragging = false
                onSeekbarTouchStateChangedState(false)
                val finalMs = scrubPositionFloat.toLong().coerceIn(0L, safeDurState)
                onScrubEndState(finalMs, true)
            }
        }
    }

    val liveFraction = (currentPositionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
    val resolvedDragMs = resolveSeekTargetMsState(scrubPositionFloat.toLong().coerceIn(0L, safeDur))
    val dragFraction = (resolvedDragMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
    val displayFraction = if (isDragging) dragFraction else liveFraction

    // Smooth wave phase driven by withInfiniteAnimationFrameMillis ONLY for legacy WAVY / SQUIGGLY
    var wavePhase by remember { mutableFloatStateOf(0f) }
    val animateWave = isPlaying && !isDragging && (
        sliderTheme == PlayerSliderTheme.WAVY ||
            sliderTheme == PlayerSliderTheme.SQUIGGLY
        )

    LaunchedEffect(animateWave) {
        if (animateWave) {
            var prevMillis = -1L
            while (true) {
                withInfiniteAnimationFrameMillis { frameMillis ->
                    if (prevMillis >= 0L) {
                        val dtSec = (frameMillis - prevMillis).coerceIn(0L, 64L) / 1000f
                        wavePhase = (wavePhase + dtSec * 4.2f) % (2f * PI.toFloat())
                    }
                    prevMillis = frameMillis
                }
            }
        }
    }

    // Material Expressive ONLY: deferred draw-phase 144Hz wave clock + smooth pause/scrub flatten
    // (state objects are intentionally read strictly inside Canvas to guarantee 0 per-frame recompositions).
    val m3eWavePhaseState = remember { mutableFloatStateOf(0f) }
    val m3eAmplitudeTarget = if (
        sliderTheme == PlayerSliderTheme.MATERIAL_EXPRESSIVE &&
        isPlaying &&
        !isDragging
    ) 1f else 0f
    val m3eWaveAmplitudeFactorState = animateFloatAsState(
        targetValue = m3eAmplitudeTarget,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "m3eWaveAmplitude"
    )
    LaunchedEffect(sliderTheme, isPlaying, isDragging) {
        if (sliderTheme != PlayerSliderTheme.MATERIAL_EXPRESSIVE) return@LaunchedEffect
        val shouldRun = (isPlaying && !isDragging) || m3eWaveAmplitudeFactorState.value > 0.005f
        if (!shouldRun) return@LaunchedEffect
        val cyclesPerSecond = 21f / 26f // Calm ~21 dp/s phase drift for a 26 dp wavelength
        var prevNanos = -1L
        while (isPlaying && !isDragging || m3eWaveAmplitudeFactorState.value > 0.005f) {
            withFrameNanos { frameNanos ->
                if (prevNanos >= 0L) {
                    val dtSec = ((frameNanos - prevNanos).coerceIn(0L, 64_000_000L)) / 1_000_000_000f
                    m3eWavePhaseState.floatValue = (m3eWavePhaseState.floatValue + dtSec * cyclesPerSecond) % 1f
                }
                prevNanos = frameNanos
            }
        }
    }

    val slimThicknessDp by animateFloatAsState(
        targetValue = if (isDragging) 10f else 7f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
        label = "slimThickness"
    )

    val liquidCapsuleThicknessDp by animateFloatAsState(
        targetValue = if (isDragging) 14f else 7f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 460f),
        label = "liquidCapsuleThickness"
    )
    var liquidOverDragNorm by remember { mutableFloatStateOf(0f) }
    val animatedOverDragNorm by animateFloatAsState(
        targetValue = if (isDragging) liquidOverDragNorm else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 460f),
        label = "liquidOverDragNorm"
    )
    val scrubberContainerHeight = if (sliderTheme == PlayerSliderTheme.LIQUID_CAPSULE) 36.dp else 32.dp

    val reusableWavePath = remember { Path() }
    val reusableM3eBezierScratch = remember { FloatArray(8) }

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .fillMaxWidth()
            .height(scrubberContainerHeight)
            .pointerInput(Unit) {
                var wasPressed = false
                try {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val isPressedNow = event.changes.any { it.pressed }
                            if (isPressedNow != wasPressed) {
                                wasPressed = isPressedNow
                                onSeekbarTouchStateChangedState(isPressedNow)
                            }
                        }
                    }
                } finally {
                    if (wasPressed) {
                        wasPressed = false
                        onSeekbarTouchStateChangedState(false)
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val durNow = safeDurState
                    val widthPx = size.width.toFloat().coerceAtLeast(1f)
                    val tapFrac = (offset.x / widthPx).coerceIn(0f, 1f)
                    val targetMs = (tapFrac * durNow.toFloat()).toLong().coerceIn(0L, durNow)
                    onSeekToState(targetMs)
                }
            }
            .pointerInput(Unit) {
                var lastScrubDispatchX = 0f
                try {
                    detectHorizontalDragGestures(
                        onDragStart = { startOffset ->
                            val durNow = safeDurState
                            val widthPx = size.width.toFloat().coerceAtLeast(1f)
                            val startX = startOffset.x.coerceIn(0f, widthPx)
                            lastScrubDispatchX = startX
                            val startFrac = (startX / widthPx).coerceIn(0f, 1f)
                            scrubPositionFloat = (startFrac * durNow.toFloat()).coerceIn(0f, durNow.toFloat())
                            val startTargetMs = scrubPositionFloat.toLong().coerceIn(0L, durNow)
                            isDragging = true
                            onScrubStartState(startTargetMs)
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val durNow = safeDurState
                            val widthPx = size.width.toFloat().coerceAtLeast(1f)
                            val msPerPixel = durNow.toFloat() / widthPx
                            val rawAttemptMs = scrubPositionFloat + dragAmount * msPerPixel
                            liquidOverDragNorm = when {
                                rawAttemptMs < 0f -> ((rawAttemptMs / durNow.toFloat()) * 14f).coerceIn(-1f, 0f)
                                rawAttemptMs > durNow.toFloat() -> (((rawAttemptMs - durNow.toFloat()) / durNow.toFloat()) * 14f).coerceIn(0f, 1f)
                                else -> 0f
                            }
                            scrubPositionFloat = rawAttemptMs.coerceIn(0f, durNow.toFloat())
                            val targetMs = scrubPositionFloat.toLong().coerceIn(0L, durNow)
                            val currentX = change.position.x.coerceIn(0f, widthPx)
                            val shouldDispatchSeek = kotlin.math.abs(currentX - lastScrubDispatchX) >= 3.dp.toPx()
                            if (shouldDispatchSeek) {
                                lastScrubDispatchX = currentX
                            }
                            onScrubMoveState(targetMs, shouldDispatchSeek)
                        },
                        onDragEnd = {
                            liquidOverDragNorm = 0f
                            val finalMs = scrubPositionFloat.toLong().coerceIn(0L, safeDurState)
                            if (isDragging) {
                                isDragging = false
                                onScrubEndState(finalMs, false)
                            }
                        },
                        onDragCancel = {
                            liquidOverDragNorm = 0f
                            val finalMs = scrubPositionFloat.toLong().coerceIn(0L, safeDurState)
                            if (isDragging) {
                                isDragging = false
                                onScrubEndState(finalMs, true)
                            }
                        }
                    )
                } finally {
                    liquidOverDragNorm = 0f
                    if (isDragging) {
                        isDragging = false
                        onSeekbarTouchStateChangedState(false)
                        val finalMs = scrubPositionFloat.toLong().coerceIn(0L, safeDurState)
                        onScrubEndState(finalMs, true)
                    }
                }
            }
            .testTag("custom_capsule_scrubber")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(scrubberContainerHeight)
                .graphicsLayer {
                    if (sliderTheme == PlayerSliderTheme.LIQUID_CAPSULE) {
                        val absOver = kotlin.math.abs(animatedOverDragNorm)
                        scaleX = 1f + absOver * 0.015f
                        translationX = animatedOverDragNorm * 2.dp.toPx()
                    }
                }
                .testTag("scrubber_vertical_pill_thumb")
        ) {
            val centerY = size.height / 2f
            val totalW = size.width.coerceAtLeast(1f)
            val thumbX = (totalW * displayFraction).coerceIn(0f, totalW)
            val unplayedColor = Color.White.copy(alpha = 0.24f)
            val bufferedColor = Color.White.copy(alpha = 0.46f)
            val bufferedX = if (bufferedPositionMs != null && bufferedPositionMs > 0L && safeDur > 1L) {
                (totalW * (bufferedPositionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f))
                    .coerceIn(0f, totalW)
            } else {
                0f
            }

            when (sliderTheme) {
                PlayerSliderTheme.DEFAULT -> {
                    val trackH = 6.dp.toPx()
                    drawRoundRect(
                        color = unplayedColor,
                        topLeft = Offset(0f, centerY - trackH / 2f),
                        size = Size(totalW, trackH),
                        cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                    )
                    if (bufferedX > thumbX) {
                        drawRoundRect(
                            color = bufferedColor,
                            topLeft = Offset(0f, centerY - trackH / 2f),
                            size = Size(bufferedX, trackH),
                            cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                        )
                    }
                    if (thumbX > 0f) {
                        drawRoundRect(
                            color = playedTrackColor,
                            topLeft = Offset(0f, centerY - trackH / 2f),
                            size = Size(thumbX, trackH),
                            cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                        )
                    }
                    // Tiny end-dot on unplayed side
                    if (thumbX < totalW - 6.dp.toPx()) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.55f),
                            radius = 1.8.dp.toPx(),
                            center = Offset(totalW - 3.dp.toPx(), centerY)
                        )
                    }
                    // Crisp 4dp x 18dp vertical rounded pill thumb strictly centered at (thumbX, centerY)
                    val tw = 4.dp.toPx()
                    val th = 18.dp.toPx()
                    val clampedThumbX = thumbX.coerceIn(tw / 2f, totalW - tw / 2f)
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(clampedThumbX - tw / 2f, centerY - th / 2f),
                        size = Size(tw, th),
                        cornerRadius = CornerRadius(tw / 2f, tw / 2f)
                    )
                }

                PlayerSliderTheme.WAVY -> {
                    val amp = 3.5.dp.toPx()
                    val waveLen = 28.dp.toPx().coerceAtLeast(4f)
                    val strokeW = 3.dp.toPx()

                    // Unplayed straight line with end-dot
                    if (thumbX < totalW) {
                        drawLine(
                            color = unplayedColor,
                            start = Offset(thumbX, centerY),
                            end = Offset(totalW, centerY),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                        if (bufferedX > thumbX) {
                            drawLine(
                                color = bufferedColor,
                                start = Offset(thumbX, centerY),
                                end = Offset(bufferedX, centerY),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round
                            )
                        }
                        drawCircle(
                            color = Color.White.copy(alpha = 0.55f),
                            radius = 2.dp.toPx(),
                            center = Offset(totalW - 2.dp.toPx(), centerY)
                        )
                    }

                    // Played wave clipped cleanly between 0f and thumbX
                    if (thumbX > 1f) {
                        clipRect(left = 0f, top = 0f, right = thumbX, bottom = size.height) {
                            reusableWavePath.reset()
                            val startY = centerY + amp * sin(wavePhase)
                            reusableWavePath.moveTo(0f, startY)
                            var x = 2f
                            while (x <= thumbX + 2f) {
                                val y = centerY + amp * sin((2f * PI.toFloat() * x) / waveLen + wavePhase)
                                reusableWavePath.lineTo(x, y)
                                x += 2f
                            }
                            drawPath(
                                path = reusableWavePath,
                                color = playedTrackColor,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }
                    }

                    // 13dp solid circular thumb centered at (thumbX, centerY)
                    val radiusPx = 6.5.dp.toPx()
                    val clampedX = thumbX.coerceIn(radiusPx, totalW - radiusPx)
                    drawCircle(
                        color = Color.White,
                        radius = radiusPx,
                        center = Offset(clampedX, centerY)
                    )
                }

                PlayerSliderTheme.SLIM -> {
                    // Clean thumb-less 7dp continuous rounded capsule bar (expanding to 10dp while scrubbing)
                    val barH = slimThicknessDp.dp.toPx()
                    drawRoundRect(
                        color = unplayedColor,
                        topLeft = Offset(0f, centerY - barH / 2f),
                        size = Size(totalW, barH),
                        cornerRadius = CornerRadius(barH / 2f, barH / 2f)
                    )
                    if (bufferedX > thumbX) {
                        drawRoundRect(
                            color = bufferedColor,
                            topLeft = Offset(0f, centerY - barH / 2f),
                            size = Size(bufferedX.coerceAtLeast(barH), barH),
                            cornerRadius = CornerRadius(barH / 2f, barH / 2f)
                        )
                    }
                    if (thumbX > 0f) {
                        drawRoundRect(
                            color = playedTrackColor,
                            topLeft = Offset(0f, centerY - barH / 2f),
                            size = Size(thumbX.coerceAtLeast(barH), barH),
                            cornerRadius = CornerRadius(barH / 2f, barH / 2f)
                        )
                    }
                }

                PlayerSliderTheme.SQUIGGLY -> {
                    val amp = 4.dp.toPx()
                    val waveLen = 16.dp.toPx().coerceAtLeast(4f)
                    val strokeW = 3.dp.toPx()

                    if (thumbX < totalW) {
                        drawLine(
                            color = unplayedColor,
                            start = Offset(thumbX, centerY),
                            end = Offset(totalW, centerY),
                            strokeWidth = 2.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        if (bufferedX > thumbX) {
                            drawLine(
                                color = bufferedColor,
                                start = Offset(thumbX, centerY),
                                end = Offset(bufferedX, centerY),
                                strokeWidth = 2.5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    if (thumbX > 1f) {
                        clipRect(left = 0f, top = 0f, right = thumbX, bottom = size.height) {
                            reusableWavePath.reset()
                            val startY = centerY + amp * sin(wavePhase)
                            reusableWavePath.moveTo(0f, startY)
                            var x = 1.5f
                            while (x <= thumbX + 1.5f) {
                                val y = centerY + amp * sin((2f * PI.toFloat() * x) / waveLen + wavePhase)
                                reusableWavePath.lineTo(x, y)
                                x += 1.5f
                            }
                            drawPath(
                                path = reusableWavePath,
                                color = playedTrackColor,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }
                    }

                    // Crisp 3.5dp x 18dp vertical bar thumb centered at (thumbX, centerY)
                    val tw = 3.5.dp.toPx()
                    val th = 18.dp.toPx()
                    val clampedX = thumbX.coerceIn(tw / 2f, totalW - tw / 2f)
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(clampedX - tw / 2f, centerY - th / 2f),
                        size = Size(tw, th),
                        cornerRadius = CornerRadius(tw / 2f, tw / 2f)
                    )
                }

                PlayerSliderTheme.PRECISION_RING -> {
                    val trackH = 4.dp.toPx()
                    val ringRadius = 7.dp.toPx() // 14dp diameter
                    val clampedX = thumbX.coerceIn(ringRadius, totalW - ringRadius)

                    // Played line stops cleanly at left outer edge of ring
                    val playedEnd = (clampedX - ringRadius).coerceAtLeast(0f)
                    if (playedEnd > 0f) {
                        drawLine(
                            color = playedTrackColor,
                            start = Offset(0f, centerY),
                            end = Offset(playedEnd, centerY),
                            strokeWidth = trackH,
                            cap = StrokeCap.Round
                        )
                    }

                    // Unplayed line starts cleanly at right outer edge of ring
                    val unplayedStart = (clampedX + ringRadius).coerceAtMost(totalW)
                    if (unplayedStart < totalW) {
                        drawLine(
                            color = unplayedColor,
                            start = Offset(unplayedStart, centerY),
                            end = Offset(totalW, centerY),
                            strokeWidth = trackH,
                            cap = StrokeCap.Round
                        )
                        if (bufferedX > unplayedStart) {
                            drawLine(
                                color = bufferedColor,
                                start = Offset(unplayedStart, centerY),
                                end = Offset(bufferedX, centerY),
                                strokeWidth = trackH,
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // Hollow circular target-ring thumb (14dp diameter, 3dp stroke width, dark inner core)
                    drawCircle(
                        color = Color(0xFF0A0A0E),
                        radius = ringRadius,
                        center = Offset(clampedX, centerY)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = ringRadius,
                        center = Offset(clampedX, centerY),
                        style = Stroke(width = 3.dp.toPx())
                    )
                }

                PlayerSliderTheme.SEGMENTED -> {
                    // 5dp track divided into subtle equal micro-segments (2dp gaps every 24dp)
                    val trackH = 5.dp.toPx()
                    val segLen = 24.dp.toPx()
                    val gapLen = 2.dp.toPx()
                    var x = 0f
                    while (x < totalW) {
                        val segEnd = (x + segLen).coerceAtMost(totalW)
                        if (segEnd <= thumbX) {
                            drawLine(
                                color = playedTrackColor,
                                start = Offset(x, centerY),
                                end = Offset(segEnd, centerY),
                                strokeWidth = trackH,
                                cap = StrokeCap.Butt
                            )
                        } else if (x >= thumbX) {
                            val segColor = if (bufferedX > thumbX && segEnd <= bufferedX) {
                                bufferedColor
                            } else {
                                unplayedColor
                            }
                            if (bufferedX > x && bufferedX < segEnd) {
                                drawLine(
                                    color = bufferedColor,
                                    start = Offset(x, centerY),
                                    end = Offset(bufferedX, centerY),
                                    strokeWidth = trackH,
                                    cap = StrokeCap.Butt
                                )
                                drawLine(
                                    color = unplayedColor,
                                    start = Offset(bufferedX, centerY),
                                    end = Offset(segEnd, centerY),
                                    strokeWidth = trackH,
                                    cap = StrokeCap.Butt
                                )
                            } else {
                                drawLine(
                                    color = segColor,
                                    start = Offset(x, centerY),
                                    end = Offset(segEnd, centerY),
                                    strokeWidth = trackH,
                                    cap = StrokeCap.Butt
                                )
                            }
                        } else {
                            drawLine(
                                color = playedTrackColor,
                                start = Offset(x, centerY),
                                end = Offset(thumbX, centerY),
                                strokeWidth = trackH,
                                cap = StrokeCap.Butt
                            )
                            val remColor = if (bufferedX > thumbX && segEnd <= bufferedX) {
                                bufferedColor
                            } else {
                                unplayedColor
                            }
                            drawLine(
                                color = remColor,
                                start = Offset(thumbX, centerY),
                                end = Offset(segEnd, centerY),
                                strokeWidth = trackH,
                                cap = StrokeCap.Butt
                            )
                        }
                        x += segLen + gapLen
                    }

                    // 12dp rounded-diamond/squircle thumb centered at (thumbX, centerY)
                    val sq = 12.dp.toPx()
                    val clampedX = thumbX.coerceIn(sq / 2f, totalW - sq / 2f)
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(clampedX - sq / 2f, centerY - sq / 2f),
                        size = Size(sq, sq),
                        cornerRadius = CornerRadius(3.5.dp.toPx(), 3.5.dp.toPx())
                    )
                }

                PlayerSliderTheme.LASER_FILAMENT -> {
                    // Ultra-thin 2.5dp high-contrast filament line with soft accent halo glow along played path + 16dp x 6dp glider thumb
                    val filamentH = 2.5.dp.toPx()
                    drawLine(
                        color = unplayedColor,
                        start = Offset(thumbX, centerY),
                        end = Offset(totalW, centerY),
                        strokeWidth = filamentH,
                        cap = StrokeCap.Round
                    )
                    if (bufferedX > thumbX) {
                        drawLine(
                            color = bufferedColor,
                            start = Offset(thumbX, centerY),
                            end = Offset(bufferedX, centerY),
                            strokeWidth = filamentH,
                            cap = StrokeCap.Round
                        )
                    }
                    if (thumbX > 0f) {
                        // Soft accent halo glow along played path
                        drawLine(
                            color = accentColor.copy(alpha = 0.34f),
                            start = Offset(0f, centerY),
                            end = Offset(thumbX, centerY),
                            strokeWidth = 9.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = playedTrackColor,
                            start = Offset(0f, centerY),
                            end = Offset(thumbX, centerY),
                            strokeWidth = filamentH,
                            cap = StrokeCap.Round
                        )
                    }
                    // 16dp x 6dp horizontal capsule glider thumb centered at (thumbX, centerY)
                    val gw = 16.dp.toPx()
                    val gh = 6.dp.toPx()
                    val clampedX = thumbX.coerceIn(gw / 2f, totalW - gw / 2f)
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.45f),
                        topLeft = Offset(clampedX - (gw + 4.dp.toPx()) / 2f, centerY - (gh + 4.dp.toPx()) / 2f),
                        size = Size(gw + 4.dp.toPx(), gh + 4.dp.toPx()),
                        cornerRadius = CornerRadius((gh + 4.dp.toPx()) / 2f)
                    )
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(clampedX - gw / 2f, centerY - gh / 2f),
                        size = Size(gw, gh),
                        cornerRadius = CornerRadius(gh / 2f, gh / 2f)
                    )
                }

                PlayerSliderTheme.LIQUID_CAPSULE -> {
                    // Knobless dimensional frosted-glass capsule springing smoothly 7.dp <-> 14.dp with luminous bloom
                    val barH = liquidCapsuleThicknessDp.dp.toPx()
                    val topY = centerY - barH / 2f
                    val corner = CornerRadius(barH / 2f, barH / 2f)
                    val scrubFrac = ((liquidCapsuleThicknessDp - 7f) / 7f).coerceIn(0f, 1f)
                    val isCustomAccent = accentColor != Color.White &&
                        kotlin.math.abs(accentColor.red - accentColor.blue) +
                            kotlin.math.abs(accentColor.red - accentColor.green) > 0.08f
                    val bloomColor = if (isCustomAccent) {
                        androidx.compose.ui.graphics.lerp(Color.White, accentColor, 0.24f)
                    } else {
                        Color.White
                    }
                    val fillCoreColor = if (
                        kotlin.math.abs(playedTrackColor.red - playedTrackColor.blue) +
                        kotlin.math.abs(playedTrackColor.red - playedTrackColor.green) > 0.08f
                    ) {
                        playedTrackColor
                    } else {
                        Color(0xFFF2F6FF)
                    }
                    val fillBottomColor = if (
                        kotlin.math.abs(playedTrackColor.red - playedTrackColor.blue) +
                        kotlin.math.abs(playedTrackColor.red - playedTrackColor.green) > 0.08f
                    ) {
                        playedTrackColor
                    } else {
                        Color(0xFFD8E5F8)
                    }

                    // 1. Subtle recessed ground shadow so the glass capsule separates cleanly over bright skies/HDR frames
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.24f + scrubFrac * 0.14f),
                        topLeft = Offset(0f, topY + 1.2.dp.toPx()),
                        size = Size(totalW, barH + 1.2.dp.toPx()),
                        cornerRadius = CornerRadius((barH + 1.2.dp.toPx()) / 2f)
                    )

                    // 2. Recessed 3D frosted smoked-glass track (clipped cleanly inside pill)
                    val trackClipPath = Path().apply {
                        addRoundRect(
                            RoundRect(
                                left = 0f,
                                top = topY,
                                right = totalW,
                                bottom = topY + barH,
                                cornerRadius = corner
                            )
                        )
                    }
                    clipPath(trackClipPath) {
                        drawRect(
                            color = Color.Black.copy(alpha = 0.36f),
                            topLeft = Offset(0f, topY),
                            size = Size(totalW, barH)
                        )
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.00f to Color.White.copy(alpha = 0.10f),
                                0.45f to Color.White.copy(alpha = 0.15f),
                                1.00f to Color.White.copy(alpha = 0.18f),
                                startY = topY,
                                endY = topY + barH
                            ),
                            topLeft = Offset(0f, topY),
                            size = Size(totalW, barH)
                        )
                        // Subtle top inner trough shadow for genuine recessed glass depth
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.00f to Color.Black.copy(alpha = 0.26f),
                                1.00f to Color.Transparent,
                                startY = topY,
                                endY = topY + barH * 0.42f
                            ),
                            topLeft = Offset(0f, topY),
                            size = Size(totalW, barH * 0.42f)
                        )
                        // Buffered segment mist clipped smoothly inside the pill
                        if (bufferedX > thumbX) {
                            val bufW = bufferedX.coerceAtLeast(barH).coerceAtMost(totalW)
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.22f),
                                topLeft = Offset(0f, topY),
                                size = Size(bufW, barH),
                                cornerRadius = corner
                            )
                        }
                    }

                    // 3. Luminous liquid fill with multi-pass radiant outer glow / bloom (0.18f resting -> 0.42f scrubbing)
                    if (thumbX > 0f) {
                        val fillW = thumbX.coerceAtLeast(barH).coerceAtMost(totalW)
                        val outerPadY = (4.5f + scrubFrac * 3.5f).dp.toPx()
                        val outerPadX = (3.5f + scrubFrac * 2.5f).dp.toPx()
                        val outerLeft = (-outerPadX).coerceAtLeast(-6.dp.toPx())
                        val outerW = (fillW + outerPadX * 2f).coerceAtMost(totalW + outerPadX * 2f)
                        val midPadY = (2.0f + scrubFrac * 1.8f).dp.toPx()
                        val midPadX = (1.6f + scrubFrac * 1.2f).dp.toPx()

                        // Wide soft bloom halo
                        drawRoundRect(
                            color = bloomColor.copy(alpha = 0.08f + scrubFrac * 0.12f),
                            topLeft = Offset(outerLeft, topY - outerPadY),
                            size = Size(outerW, barH + outerPadY * 2f),
                            cornerRadius = CornerRadius((barH + outerPadY * 2f) / 2f)
                        )
                        // Inner concentrated aura halo
                        drawRoundRect(
                            color = bloomColor.copy(alpha = 0.10f + scrubFrac * 0.18f),
                            topLeft = Offset(-midPadX, topY - midPadY),
                            size = Size(fillW + midPadX * 2f, barH + midPadY * 2f),
                            cornerRadius = CornerRadius((barH + midPadY * 2f) / 2f)
                        )

                        // 3D glass liquid body clipped strictly inside capsule bounds
                        val fillClipPath = Path().apply {
                            addRoundRect(
                                RoundRect(
                                    left = 0f,
                                    top = topY,
                                    right = fillW,
                                    bottom = topY + barH,
                                    cornerRadius = corner
                                )
                            )
                        }
                        clipPath(fillClipPath) {
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    0.00f to Color.White.copy(alpha = 0.95f),
                                    0.46f to fillCoreColor.copy(alpha = 0.82f),
                                    1.00f to fillBottomColor.copy(alpha = 0.68f),
                                    startY = topY,
                                    endY = topY + barH
                                ),
                                topLeft = Offset(0f, topY),
                                size = Size(fillW, barH),
                                cornerRadius = corner
                            )
                            // Crisp thin 1.5.dp top specular reflection streak feathered cleanly along upper inner edge
                            val sheenH = (1.3f + scrubFrac * 0.5f).dp.toPx()
                            val sheenInsetX = (barH * 0.28f).coerceAtMost(fillW * 0.25f)
                            val sheenW = (fillW - sheenInsetX * 2f).coerceAtLeast(0f)
                            if (sheenW > 2f) {
                                val sheenTop = topY + (barH * 0.13f)
                                drawRoundRect(
                                    brush = Brush.horizontalGradient(
                                        0.00f to Color.White.copy(alpha = 0.42f + scrubFrac * 0.28f),
                                        0.16f to Color.White.copy(alpha = 0.85f + scrubFrac * 0.15f),
                                        0.84f to Color.White.copy(alpha = 0.90f + scrubFrac * 0.10f),
                                        1.00f to Color.White.copy(alpha = 0.50f + scrubFrac * 0.30f),
                                        startX = sheenInsetX,
                                        endX = sheenInsetX + sheenW
                                    ),
                                    topLeft = Offset(sheenInsetX, sheenTop),
                                    size = Size(sheenW, sheenH),
                                    cornerRadius = CornerRadius(sheenH / 2f, sheenH / 2f)
                                )
                            }
                            // Soft bottom cool-refraction bounce line
                            val bounceH = (0.9f + scrubFrac * 0.3f).dp.toPx()
                            val bounceInsetX = (barH * 0.32f).coerceAtMost(fillW * 0.28f)
                            val bounceW = (fillW - bounceInsetX * 2f).coerceAtLeast(0f)
                            if (bounceW > 2f) {
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.22f + scrubFrac * 0.14f),
                                    topLeft = Offset(bounceInsetX, topY + barH - bounceH - barH * 0.10f),
                                    size = Size(bounceW, bounceH),
                                    cornerRadius = CornerRadius(bounceH / 2f, bounceH / 2f)
                                )
                            }
                        }

                        // 4. Glowing leading-edge specular flare (pinpoint scrub precision without any round knob)
                        val tipCenterX = fillW.coerceIn(barH * 0.5f, totalW - barH * 0.5f)
                        val flareRadius = barH * (0.95f + scrubFrac * 0.55f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                0.00f to Color.White.copy(alpha = 0.28f + scrubFrac * 0.62f),
                                0.42f to bloomColor.copy(alpha = 0.12f + scrubFrac * 0.32f),
                                1.00f to Color.Transparent,
                                center = Offset(tipCenterX, centerY),
                                radius = flareRadius
                            ),
                            radius = flareRadius,
                            center = Offset(tipCenterX, centerY)
                        )
                        if (scrubFrac > 0.04f) {
                            val glintW = 2.2.dp.toPx()
                            val glintH = (barH * 0.72f)
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    0.00f to Color.Transparent,
                                    0.35f to Color.White.copy(alpha = 0.85f * scrubFrac),
                                    0.50f to Color.White.copy(alpha = 1.0f * scrubFrac),
                                    0.65f to Color.White.copy(alpha = 0.85f * scrubFrac),
                                    1.00f to Color.Transparent,
                                    startY = centerY - glintH / 2f,
                                    endY = centerY + glintH / 2f
                                ),
                                topLeft = Offset((tipCenterX - glintW / 2f).coerceIn(0f, totalW - glintW), centerY - glintH / 2f),
                                size = Size(glintW, glintH),
                                cornerRadius = CornerRadius(glintW / 2f, glintW / 2f)
                            )
                        }
                    }

                    // 5. Crisp 0.85.dp specular glass rim (0.32f resting -> 0.55f scrubbing) so inactive right side never disappears
                    val rimTopAlpha = 0.32f + scrubFrac * 0.23f
                    val rimMidAlpha = 0.18f + scrubFrac * 0.14f
                    val rimBottomAlpha = 0.24f + scrubFrac * 0.18f
                    val rimStroke = 0.85.dp.toPx()
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            0.00f to Color.White.copy(alpha = rimTopAlpha),
                            0.50f to Color.White.copy(alpha = rimMidAlpha),
                            1.00f to Color.White.copy(alpha = rimBottomAlpha),
                            startY = topY,
                            endY = topY + barH
                        ),
                        topLeft = Offset(0f, topY),
                        size = Size(totalW, barH),
                        cornerRadius = corner,
                        style = Stroke(width = rimStroke)
                    )
                }

                PlayerSliderTheme.MATERIAL_EXPRESSIVE -> {
                    // 9. Material Expressive: Animated wavy played track + gap + bold vertical pill handle + straight unplayed track with end-stop dot
                    val trackH = 4.dp.toPx()
                    val thumbW = 4.5.dp.toPx()
                    val thumbH = if (isDragging) 21.dp.toPx() else 18.dp.toPx()
                    val gapPx = 6.dp.toPx()
                    val clampedThumbX = thumbX.coerceIn(thumbW / 2f, totalW - thumbW / 2f)

                    // Unplayed straight track to the right of the thumb gap
                    val unplayedStart = (clampedThumbX + gapPx).coerceAtMost(totalW)
                    if (unplayedStart < totalW) {
                        drawLine(
                            color = Color.White.copy(alpha = 0.24f),
                            start = Offset(unplayedStart, centerY),
                            end = Offset(totalW, centerY),
                            strokeWidth = trackH,
                            cap = StrokeCap.Round
                        )
                        if (bufferedX > unplayedStart) {
                            drawLine(
                                color = bufferedColor,
                                start = Offset(unplayedStart, centerY),
                                end = Offset(bufferedX, centerY),
                                strokeWidth = trackH,
                                cap = StrokeCap.Round
                            )
                        }
                        // Crisp Material 3 end-stop dot
                        drawCircle(
                            color = Color.White.copy(alpha = 0.55f),
                            radius = trackH * 0.52f,
                            center = Offset(totalW - trackH * 0.5f, centerY)
                        )
                    }

                    // Played wavy track: exact analytic cubic Bezier curves with deferred 144Hz draw-phase motion
                    // and smooth 260ms flatten-to-line when paused or actively scrubbing.
                    val playedEnd = (clampedThumbX - gapPx).coerceAtLeast(0f)
                    if (playedEnd > 1f) {
                        val amp = 3.2.dp.toPx() * m3eWaveAmplitudeFactorState.value
                        if (amp > 0.08f) {
                            val wavelength = 26.dp.toPx()
                            val hasSegment = buildM3eCubicWavePath(
                                path = reusableWavePath,
                                scratch = reusableM3eBezierScratch,
                                startX = 0f,
                                endX = playedEnd,
                                centerY = centerY,
                                wavelengthPx = wavelength,
                                amplitudePx = amp,
                                phaseCycles = m3eWavePhaseState.floatValue
                            )
                            if (hasSegment) {
                                drawPath(
                                    path = reusableWavePath,
                                    color = playedTrackColor,
                                    style = Stroke(
                                        width = trackH,
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }
                        } else {
                            drawLine(
                                color = playedTrackColor,
                                start = Offset(0f, centerY),
                                end = Offset(playedEnd, centerY),
                                strokeWidth = trackH,
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // Bold vertical rounded pill handle
                    drawRoundRect(
                        color = playedTrackColor,
                        topLeft = Offset(clampedThumbX - thumbW / 2f, centerY - thumbH / 2f),
                        size = Size(thumbW, thumbH),
                        cornerRadius = CornerRadius(thumbW / 2f, thumbW / 2f)
                    )
                }

                PlayerSliderTheme.ERA -> {
                    val bufferedFrac = if (bufferedPositionMs != null && bufferedPositionMs > 0L && safeDur > 1L) {
                        (bufferedPositionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
                    } else {
                        displayFraction
                    }
                    drawEraSliderThumbAndTrack(
                        progress = displayFraction,
                        bufferedFraction = bufferedFrac,
                        isDragging = isDragging,
                        isLight = false,
                        trackHeightPx = 5.dp.toPx(),
                        thumbCenterY = centerY,
                        startX = 0f,
                        endX = totalW,
                        enableCometStardust = eraEnableStardust
                    )
                }
            }

            // Native MKV/MP4 Chapter Divider Ticks (drawn only when chapters are present, works across all 7 slider styles)
            if (chapters.isNotEmpty() && safeDur > 1L) {
                val tickOuterW = 3.dp.toPx()
                val tickInnerW = 1.6.dp.toPx()
                val tickHalfH = 5.dp.toPx()
                val thumbClearancePx = 4.dp.toPx()
                for (ch in chapters) {
                    if (ch.startMs <= 0L || ch.startMs >= safeDur) continue
                    val frac = (ch.startMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
                    val tickX = frac * totalW
                    if (kotlin.math.abs(tickX - thumbX) < thumbClearancePx) continue
                    drawLine(
                        color = Color(0xB8000000),
                        start = Offset(tickX, centerY - tickHalfH),
                        end = Offset(tickX, centerY + tickHalfH),
                        strokeWidth = tickOuterW,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.88f),
                        start = Offset(tickX, centerY - tickHalfH + 0.6.dp.toPx()),
                        end = Offset(tickX, centerY + tickHalfH - 0.6.dp.toPx()),
                        strokeWidth = tickInnerW,
                        cap = StrokeCap.Round
                    )
                }
            }

            // PERMANENT DESIGN RULE: Never draw A-B loop markers, pins, ticks, or highlighted A-B range overlays on the timeline slider. Keep the seekbar clean; A-B timestamps are displayed ONLY in the floating A-B Loop pill.
        }
    }
}

// ============================================================================
// SECTION 1 & 3: RIGHT-ANCHORED CONTINUOUS RIBBON TOOL ITEM (CONSTANT 48DP WIDTH, 7 STYLES)
// ============================================================================

private data class RibbonButtonSpec(
    val width: Dp,
    val height: Dp,
    val isRoundedRect: Boolean,
    val cornerRadius: Dp,
    val coreFill: Color,
    val rimColor: Color,
    val rimWidth: Dp,
    val coreInset: Dp,
    val iconTint: Color
)

@Composable
private fun resolveRibbonButtonSpec(
    controlsTheme: PlayerControlsTheme,
    isLit: Boolean,
    isAbPendingA: Boolean,
    isAbLoopActiveItem: Boolean,
    userAccentColor: Color,
    m3PrimaryHint: Color = Color.Unspecified
): RibbonButtonSpec {
    val isRoundedRect = controlsTheme == PlayerControlsTheme.FROSTED_SQUIRCLE ||
        controlsTheme == PlayerControlsTheme.SEGMENTED_PILL ||
        controlsTheme == PlayerControlsTheme.MATERIAL_EXPRESSIVE
    val cornerRadius = when (controlsTheme) {
        PlayerControlsTheme.FROSTED_SQUIRCLE -> 13.dp
        PlayerControlsTheme.SEGMENTED_PILL -> 17.dp
        PlayerControlsTheme.MATERIAL_EXPRESSIVE -> if (isLit || isAbPendingA || isAbLoopActiveItem) 13.dp else 20.dp
        else -> 20.dp
    }
    val width = if (controlsTheme == PlayerControlsTheme.SEGMENTED_PILL) 44.dp else 40.dp
    val height = if (controlsTheme == PlayerControlsTheme.SEGMENTED_PILL) 34.dp else 40.dp
    val m3Ribbon = if (controlsTheme == PlayerControlsTheme.MATERIAL_EXPRESSIVE) {
        remember(userAccentColor, m3PrimaryHint) { resolveM3eCinemaTokens(userAccentColor, m3PrimaryHint) }
    } else {
        null
    }

    val isAbActiveVisual = isAbPendingA || isAbLoopActiveItem
    val coreFill = if (isAbActiveVisual && controlsTheme != PlayerControlsTheme.PURE_GLASS) {
        if (m3Ribbon != null) m3Ribbon.primaryContainer else Color.White
    } else when (controlsTheme) {
        PlayerControlsTheme.DEFAULT_ONYX_CLASSIC ->
            if (isLit) Color(0xFFF5F7FA) else Color(0xD912141A)
        PlayerControlsTheme.FROSTED_SQUIRCLE ->
            if (isLit) Color(0xFFF5F7FA) else Color(0xD41A1D26)
        PlayerControlsTheme.MINIMAL_WIREFRAME ->
            if (isLit) Color.White else Color.Transparent
        PlayerControlsTheme.CINEMA_DOCK ->
            if (isLit) Color(0xFFF5F7FA) else Color.White.copy(alpha = 0.08f)
        PlayerControlsTheme.SEGMENTED_PILL ->
            if (isLit) Color.White else Color(0xDE161822)
        PlayerControlsTheme.TACTILE_MATTE ->
            if (isLit) Color(0xFFEEF1F6) else Color(0xF20B0B0E)
        PlayerControlsTheme.DYNAMIC_ACCENT_GLOW ->
            if (isLit) Color(0xFFF5F7FA) else Color(0xD912141A)
        PlayerControlsTheme.PURE_GLASS ->
            Color.Transparent // Optical lens + illuminated frosted glass layers drawn directly inside drawPureGlassDisc
        PlayerControlsTheme.MATERIAL_EXPRESSIVE ->
            if (isLit) m3Ribbon!!.primaryContainer else M3eSoloButtonFill
        PlayerControlsTheme.ENDE -> {
            val ende = com.example.ui.theme.DefaultEndeHudTokens
            if (isLit) ende.activeToggleFill else ende.capsuleFill
        }
    }

    val rimColor = when {
        controlsTheme == PlayerControlsTheme.MATERIAL_EXPRESSIVE -> Color.Transparent
        isAbActiveVisual && controlsTheme != PlayerControlsTheme.PURE_GLASS -> Color.White.copy(alpha = 0.55f)
        else -> when (controlsTheme) {
            PlayerControlsTheme.DEFAULT_ONYX_CLASSIC ->
                if (isLit) Color(0x52FFFFFF) else Color(0x2EFFFFFF)
            PlayerControlsTheme.FROSTED_SQUIRCLE ->
                if (isLit) Color(0x66FFFFFF) else Color(0x45FFFFFF)
            PlayerControlsTheme.MINIMAL_WIREFRAME ->
                Color(0xCCFFFFFF)
            PlayerControlsTheme.CINEMA_DOCK ->
                if (isLit) Color(0x66FFFFFF) else Color(0x22FFFFFF)
            PlayerControlsTheme.SEGMENTED_PILL ->
                if (isLit) Color(0x52FFFFFF) else Color(0x38FFFFFF)
            PlayerControlsTheme.TACTILE_MATTE ->
                if (isLit) Color(0x66D0D6E0) else Color(0xFF2B2E3A)
            PlayerControlsTheme.DYNAMIC_ACCENT_GLOW ->
                if (isLit) userAccentColor else userAccentColor.copy(alpha = 0.78f)
            PlayerControlsTheme.PURE_GLASS ->
                if (isLit) Color.White.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.52f)
            PlayerControlsTheme.MATERIAL_EXPRESSIVE ->
                Color.Transparent
            PlayerControlsTheme.ENDE -> {
                val ende = com.example.ui.theme.DefaultEndeHudTokens
                if (isAbActiveVisual) ende.rubyHighlight else ende.capsuleBorder
            }
        }
    }

    val iconTint = if (isAbActiveVisual && controlsTheme != PlayerControlsTheme.PURE_GLASS) {
        if (m3Ribbon != null) m3Ribbon.onPrimaryContainer else Color.Black
    } else when (controlsTheme) {
        PlayerControlsTheme.MINIMAL_WIREFRAME ->
            if (isLit) Color(0xFF0A0C10) else Color.White
        PlayerControlsTheme.TACTILE_MATTE ->
            if (isLit) Color(0xFF0B0B0F) else Color(0xFFF2F5FA)
        PlayerControlsTheme.PURE_GLASS ->
            Color.White
        PlayerControlsTheme.MATERIAL_EXPRESSIVE ->
            if (isLit) m3Ribbon!!.onPrimaryContainer else M3eSoloInactiveIcon
        PlayerControlsTheme.ENDE -> {
            val ende = com.example.ui.theme.DefaultEndeHudTokens
            if (isLit) ende.activeToggleContent else ende.iconTint
        }
        else ->
            if (isLit) Color(0xFF0A0C10) else Color(0xFFF2F5FA)
    }

    val rimWidth = if (controlsTheme == PlayerControlsTheme.MATERIAL_EXPRESSIVE) {
        0.dp
    } else if (isAbActiveVisual && controlsTheme != PlayerControlsTheme.PURE_GLASS) {
        1.5.dp
    } else when (controlsTheme) {
        PlayerControlsTheme.DEFAULT_ONYX_CLASSIC -> if (isLit) 1.5.dp else 1.dp
        PlayerControlsTheme.FROSTED_SQUIRCLE -> if (isLit) 1.4.dp else 1.1.dp
        PlayerControlsTheme.MINIMAL_WIREFRAME -> if (isLit) 1.dp else 1.2.dp
        PlayerControlsTheme.CINEMA_DOCK -> if (isLit) 1.4.dp else 0.8.dp
        PlayerControlsTheme.SEGMENTED_PILL -> if (isLit) 1.2.dp else 1.dp
        PlayerControlsTheme.TACTILE_MATTE -> if (isLit) 1.5.dp else 1.3.dp
        PlayerControlsTheme.DYNAMIC_ACCENT_GLOW -> if (isLit) 1.8.dp else 1.3.dp
        PlayerControlsTheme.PURE_GLASS -> if (isLit) 1.25.dp else 1.0.dp
        PlayerControlsTheme.MATERIAL_EXPRESSIVE -> 0.dp
        PlayerControlsTheme.ENDE -> com.example.ui.theme.DefaultEndeHudTokens.capsuleBorderWidth
    }

    val coreInset = if (controlsTheme == PlayerControlsTheme.MATERIAL_EXPRESSIVE) {
        0.dp
    } else if (isLit || isAbActiveVisual) {
        rimWidth
    } else {
        0.5.dp
    }

    return RibbonButtonSpec(
        width = width,
        height = height,
        isRoundedRect = isRoundedRect,
        cornerRadius = cornerRadius,
        coreFill = coreFill,
        rimColor = rimColor,
        rimWidth = rimWidth,
        coreInset = coreInset,
        iconTint = iconTint
    )
}

private fun Modifier.drawThemedRibbonButtonSurface(
    controlsTheme: PlayerControlsTheme,
    isRoundedRect: Boolean,
    cornerRadiusDp: Dp,
    coreFillColor: Color,
    rimColor: Color,
    rimWidthDp: Dp,
    coreInsetDp: Dp,
    isLit: Boolean,
    userAccentColor: Color,
    glowIntensity: Float = 0.35f,
    isPressed: Boolean = false
): Modifier = this.drawBehind {
    val rimPx = rimWidthDp.toPx()
    val halfRimPx = rimPx * 0.5f
    val coreInsetPx = coreInsetDp.toPx()
    val cornerPx = cornerRadiusDp.toPx()

    if (isRoundedRect) {
        // 1. Core fill strictly inset inside button bounds
        if (coreFillColor.alpha > 0.004f) {
            val insetCorner = (cornerPx - coreInsetPx).coerceAtLeast(2f)
            drawRoundRect(
                color = coreFillColor,
                topLeft = Offset(coreInsetPx, coreInsetPx),
                size = Size(
                    (size.width - coreInsetPx * 2f).coerceAtLeast(0f),
                    (size.height - coreInsetPx * 2f).coerceAtLeast(0f)
                ),
                cornerRadius = CornerRadius(insetCorner, insetCorner)
            )
        }
        // 2. Outer rim drawn strictly inside button bounds
        if (rimColor.alpha > 0.004f) {
            val strokeCorner = (cornerPx - halfRimPx).coerceAtLeast(2f)
            if (controlsTheme == PlayerControlsTheme.FROSTED_SQUIRCLE && !isLit) {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.42f),
                            Color.White.copy(alpha = 0.14f)
                        )
                    ),
                    topLeft = Offset(halfRimPx, halfRimPx),
                    size = Size(
                        (size.width - rimPx).coerceAtLeast(0f),
                        (size.height - rimPx).coerceAtLeast(0f)
                    ),
                    cornerRadius = CornerRadius(strokeCorner, strokeCorner),
                    style = Stroke(width = rimPx)
                )
            } else {
                drawRoundRect(
                    color = rimColor,
                    topLeft = Offset(halfRimPx, halfRimPx),
                    size = Size(
                        (size.width - rimPx).coerceAtLeast(0f),
                        (size.height - rimPx).coerceAtLeast(0f)
                    ),
                    cornerRadius = CornerRadius(strokeCorner, strokeCorner),
                    style = Stroke(width = rimPx)
                )
            }
        }
    } else {
        val outerRadius = size.minDimension / 2f
        // 1. Core circle fill strictly inset inside button bounds
        if (coreFillColor.alpha > 0.004f) {
            val coreRadius = (outerRadius - coreInsetPx).coerceAtLeast(0f)
            drawCircle(
                color = coreFillColor,
                radius = coreRadius,
                center = center
            )
            // Subtle accent glow tint for inactive Dynamic Accent Glow discs (including trailing `>`)
            if (controlsTheme == PlayerControlsTheme.DYNAMIC_ACCENT_GLOW && !isLit) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            userAccentColor.copy(alpha = 0.22f),
                            userAccentColor.copy(alpha = 0.06f)
                        ),
                        center = center,
                        radius = coreRadius.coerceAtLeast(1f)
                    ),
                    radius = coreRadius,
                    center = center
                )
            }
        }
        // 2. Precision concentric inner bevel ring for Tactile Matte discs (including trailing `>`)
        if (controlsTheme == PlayerControlsTheme.TACTILE_MATTE && !isLit) {
            val innerBezelStroke = 0.85.dp.toPx()
            val innerBezelRadius = (outerRadius - rimPx - 1.4.dp.toPx()).coerceAtLeast(0f)
            drawCircle(
                color = userAccentColor.copy(alpha = 0.36f),
                radius = innerBezelRadius,
                center = center,
                style = Stroke(width = innerBezelStroke)
            )
        }
        // 3. Outer rim / active halo ring drawn strictly inside button bounds
        if (controlsTheme == PlayerControlsTheme.PURE_GLASS) {
            drawPureGlassDisc(
                outerRadius = outerRadius,
                center = center,
                glowIntensity = glowIntensity,
                isLit = isLit,
                isPressed = isPressed,
                isHero = false,
                accentColor = userAccentColor
            )
        } else if (rimColor.alpha > 0.004f) {
            drawCircle(
                color = rimColor,
                radius = (outerRadius - halfRimPx).coerceAtLeast(0f),
                center = center,
                style = Stroke(width = rimPx)
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPureGlassDisc(
    outerRadius: Float,
    center: Offset,
    glowIntensity: Float,
    isLit: Boolean,
    isPressed: Boolean,
    isHero: Boolean,
    accentColor: Color = Color.White
) {
    val glow = glowIntensity.coerceIn(0f, 1f)
    val pressLift = if (isPressed) 0.14f else 0f
    val hasCustomAccent = accentColor != Color.White &&
        kotlin.math.abs(accentColor.red - accentColor.blue) +
            kotlin.math.abs(accentColor.red - accentColor.green) > 0.08f
    val litRimTop = if (hasCustomAccent) {
        androidx.compose.ui.graphics.lerp(Color.White, accentColor, 0.24f)
    } else {
        Color.White
    }
    val litRimEnd = if (hasCustomAccent) {
        androidx.compose.ui.graphics.lerp(Color.White, accentColor, 0.34f)
    } else {
        Color.White
    }

    // Soft outer glow halo for illuminated active glass buttons (never flat solid-white sticker)
    if (isLit) {
        val haloRadius = outerRadius * 1.24f
        drawCircle(
            brush = Brush.radialGradient(
                0.00f to litRimTop.copy(alpha = (0.18f + glow * 0.10f).coerceIn(0f, 0.30f)),
                0.68f to litRimTop.copy(alpha = (0.10f + glow * 0.06f).coerceIn(0f, 0.18f)),
                1.00f to Color.Transparent,
                center = center,
                radius = haloRadius
            ),
            radius = haloRadius,
            center = center
        )
    }

    val discClip = Path().apply {
        addOval(
            Rect(
                left = center.x - outerRadius,
                top = center.y - outerRadius,
                right = center.x + outerRadius,
                bottom = center.y + outerRadius
            )
        )
    }

    clipPath(discClip) {
        // Layer 0: Dark optical contrast backing so bright video frames keep crisp white icon readability
        drawCircle(
            color = Color.Black.copy(
                alpha = when {
                    isLit && isPressed -> 0.14f
                    isLit -> 0.18f
                    isPressed -> 0.22f
                    else -> 0.28f
                }
            ),
            radius = outerRadius,
            center = center
        )

        // Layer 1: Diagonal translucent optical lens body (visible & glassy even over pure #000000 letterbox bars)
        val diagStart = Offset(center.x - outerRadius, center.y - outerRadius)
        val diagEnd = Offset(center.x + outerRadius, center.y + outerRadius)
        if (isLit) {
            drawCircle(
                brush = Brush.linearGradient(
                    0.00f to Color.White.copy(alpha = (0.28f + if (isPressed) 0.06f else 0f).coerceIn(0f, 0.36f)),
                    0.50f to Color.White.copy(alpha = (0.20f + if (isPressed) 0.04f else 0f).coerceIn(0f, 0.28f)),
                    1.00f to Color.White.copy(alpha = (0.16f + if (isPressed) 0.06f else 0f).coerceIn(0f, 0.24f)),
                    start = diagStart,
                    end = diagEnd
                ),
                radius = outerRadius,
                center = center
            )
        } else {
            val pressSheen = if (isPressed) 0.08f else 0f
            drawCircle(
                brush = Brush.linearGradient(
                    0.00f to Color.White.copy(alpha = (0.14f + glow * 0.05f + pressSheen).coerceIn(0f, 0.28f)),
                    0.48f to Color.White.copy(alpha = (0.05f + pressSheen * 0.4f).coerceIn(0f, 0.14f)),
                    1.00f to Color.White.copy(alpha = (0.09f + glow * 0.03f + pressSheen * 0.5f).coerceIn(0f, 0.22f)),
                    start = diagStart,
                    end = diagEnd
                ),
                radius = outerRadius,
                center = center
            )
        }

        // Layer 2: Inner top-edge specular crescent (white 28% -> 0% over top ~30% of the circle, boosted when lit)
        val crescentHeight = outerRadius * 0.64f
        drawRect(
            brush = Brush.verticalGradient(
                0.00f to Color.White.copy(
                    alpha = (when {
                        isLit -> 0.42f
                        isHero -> 0.32f
                        else -> 0.28f
                    } + glow * 0.08f + if (isPressed) 0.06f else 0f).coerceIn(0f, 0.56f)
                ),
                0.55f to Color.White.copy(alpha = if (isLit) 0.14f else 0.07f),
                1.00f to Color.Transparent,
                startY = center.y - outerRadius,
                endY = center.y - outerRadius + crescentHeight
            ),
            topLeft = Offset(center.x - outerRadius, center.y - outerRadius),
            size = Size(outerRadius * 2f, crescentHeight)
        )
        val arcInset = if (isHero) 2.3.dp.toPx() else 1.8.dp.toPx()
        val arcD = (outerRadius * 2f - arcInset * 2f).coerceAtLeast(1f)
        drawArc(
            brush = Brush.horizontalGradient(
                0.00f to Color.Transparent,
                0.28f to Color.White.copy(alpha = if (isLit) 0.50f else 0.30f + glow * 0.12f),
                0.50f to Color.White.copy(alpha = if (isLit) 0.62f else 0.38f + glow * 0.14f),
                0.72f to Color.White.copy(alpha = if (isLit) 0.50f else 0.30f + glow * 0.12f),
                1.00f to Color.Transparent,
                startX = center.x - outerRadius + arcInset,
                endX = center.x + outerRadius - arcInset
            ),
            startAngle = 212f,
            sweepAngle = 116f,
            useCenter = false,
            topLeft = Offset(center.x - outerRadius + arcInset, center.y - outerRadius + arcInset),
            size = Size(arcD, arcD),
            style = Stroke(width = (if (isHero) 1.1f else 0.85f).dp.toPx(), cap = StrokeCap.Round)
        )
    }

    // Layer 3: Directional angled outer specular rim
    val rimPx = when {
        isLit -> 1.25.dp.toPx()
        isHero -> 1.2.dp.toPx()
        else -> 1.0.dp.toPx()
    }
    val diagStart = Offset(center.x - outerRadius, center.y - outerRadius)
    val diagEnd = Offset(center.x + outerRadius, center.y + outerRadius)
    drawCircle(
        brush = if (isLit) {
            Brush.linearGradient(
                0.00f to litRimTop.copy(alpha = (0.78f + glow * 0.14f).coerceIn(0f, 0.96f)),
                0.50f to Color.White.copy(alpha = (0.32f + glow * 0.10f).coerceIn(0f, 0.54f)),
                1.00f to litRimEnd.copy(alpha = (0.52f + glow * 0.14f).coerceIn(0f, 0.78f)),
                start = diagStart,
                end = diagEnd
            )
        } else {
            Brush.linearGradient(
                0.00f to Color.White.copy(alpha = (0.52f + glow * 0.24f + pressLift).coerceIn(0f, 0.94f)),
                0.50f to Color.White.copy(alpha = (0.14f + glow * 0.12f + pressLift * 0.5f).coerceIn(0f, 0.44f)),
                1.00f to Color.White.copy(alpha = (0.28f + glow * 0.18f + pressLift * 0.6f).coerceIn(0f, 0.68f)),
                start = diagStart,
                end = diagEnd
            )
        },
        radius = (outerRadius - rimPx * 0.5f).coerceAtLeast(0f),
        center = center,
        style = Stroke(width = rimPx)
    )
}

private fun Modifier.pureGlassHudDisc(
    glowIntensity: Float,
    isLit: Boolean,
    isPressed: Boolean = false,
    isHero: Boolean = false,
    accentColor: Color = Color.White
): Modifier = this.drawBehind {
    drawPureGlassDisc(
        outerRadius = size.minDimension / 2f,
        center = center,
        glowIntensity = glowIntensity,
        isLit = isLit,
        isPressed = isPressed,
        isHero = isHero,
        accentColor = accentColor
    )
}

@Composable
private fun ContinuousRibbonToolItem(
    item: QuickActionItem,
    isActive: Boolean,
    expandProgress: Float,
    isAccentHighlighted: Boolean = false,
    controlsTheme: PlayerControlsTheme = PlayerControlsTheme.DEFAULT_ONYX_CLASSIC,
    userAccentColor: Color = Color.White,
    playbackSpeed: Float,
    activeDecoderBadge: String,
    loopMode: LoopMode,
    isMuted: Boolean,
    abLoopState: Int = 0,
    onClick: () -> Unit,
    onDiscPositioned: ((LayoutCoordinates) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isAbPendingA = item == QuickActionItem.AB_REPEAT && abLoopState == 1
    val isAbLoopActiveItem = item == QuickActionItem.AB_REPEAT && abLoopState == 2
    val isLit = isActive || isAccentHighlighted || isAbPendingA || isAbLoopActiveItem

    val isM3eRibbonItem = controlsTheme == PlayerControlsTheme.MATERIAL_EXPRESSIVE
    val m3PrimaryHint = LocalOnyxThemeState.current.m3Primary
    val spec = resolveRibbonButtonSpec(
        controlsTheme = controlsTheme,
        isLit = isLit,
        isAbPendingA = isAbPendingA,
        isAbLoopActiveItem = isAbLoopActiveItem,
        userAccentColor = userAccentColor,
        m3PrimaryHint = m3PrimaryHint
    )

    val targetLabelColor = when {
        isAbPendingA || isAbLoopActiveItem || isLit -> Color.White
        else -> Color(0xFFD8DCE6)
    }

    val coreFillColor by animateColorAsState(
        targetValue = spec.coreFill,
        animationSpec = tween(durationMillis = 200),
        label = "ribbonDiscFill_${item.id}"
    )
    val rimColor by animateColorAsState(
        targetValue = spec.rimColor,
        animationSpec = tween(durationMillis = 200),
        label = "ribbonRim_${item.id}"
    )
    val iconTintColor by animateColorAsState(
        targetValue = spec.iconTint,
        animationSpec = tween(durationMillis = 200),
        label = "ribbonIconTint_${item.id}"
    )
    val labelColor by animateColorAsState(
        targetValue = targetLabelColor,
        animationSpec = tween(durationMillis = 200),
        label = "ribbonLabel_${item.id}"
    )

    val isPureGlass = controlsTheme == PlayerControlsTheme.PURE_GLASS
    val ribbonGlow = LocalOnyxThemeState.current.borderGlowIntensity.coerceIn(0f, 1f)
    val itemInteraction = remember { MutableInteractionSource() }
    val itemPressed by itemInteraction.collectIsPressedAsState()
    val itemPressScale by animateFloatAsState(
        targetValue = if ((isPureGlass || isM3eRibbonItem) && itemPressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
        label = "pureGlassRibbonScale_${item.id}"
    )

    val m3CornerRadius by animateDpAsState(
        targetValue = spec.cornerRadius,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
        label = "m3eRibbonCorner_${item.id}"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(48.dp)
            .clickable(
                interactionSource = itemInteraction,
                indication = if (isM3eRibbonItem) null else null,
                onClick = onClick
            )
            .testTag("ribbon_item_${item.id}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(spec.width)
                .height(spec.height)
                .graphicsLayer {
                    scaleX = itemPressScale
                    scaleY = itemPressScale
                }
                .then(
                    if (isM3eRibbonItem) Modifier.clip(RoundedCornerShape(m3CornerRadius)) else Modifier
                )
                .then(
                    if (onDiscPositioned != null) {
                        Modifier.onGloballyPositioned(onDiscPositioned)
                    } else {
                        Modifier
                    }
                )
                .drawThemedRibbonButtonSurface(
                    controlsTheme = controlsTheme,
                    isRoundedRect = spec.isRoundedRect,
                    cornerRadiusDp = if (isM3eRibbonItem) m3CornerRadius else spec.cornerRadius,
                    coreFillColor = coreFillColor,
                    rimColor = rimColor,
                    rimWidthDp = spec.rimWidth,
                    coreInsetDp = spec.coreInset,
                    isLit = isLit,
                    userAccentColor = userAccentColor,
                    glowIntensity = ribbonGlow,
                    isPressed = itemPressed
                )
                .then(
                    if (isM3eRibbonItem) {
                        Modifier.clickable(
                            interactionSource = itemInteraction,
                            indication = ripple(bounded = true, color = Color.White),
                            onClick = onClick
                        )
                    } else Modifier
                )
        ) {
            when (item) {
                QuickActionItem.SPEED -> {
                    Text(
                        text = formatSpeedLabel(playbackSpeed),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = iconTintColor
                    )
                }
                QuickActionItem.DECODER_BADGE -> {
                    Text(
                        text = activeDecoderBadge,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = iconTintColor
                    )
                }
                else -> {
                    QuickActionIconGraphic(
                        item = item,
                        loopMode = loopMode,
                        isMuted = isMuted,
                        abLoopState = abLoopState,
                        tint = iconTintColor,
                        modifier = Modifier.size(if (item == QuickActionItem.AB_REPEAT) 22.dp else 18.dp)
                    )
                }
            }
        }

        val labelProgress = expandProgress.coerceIn(0f, 1f)
        if (labelProgress > 0.005f) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .height(17.dp * labelProgress)
                    .clipToBounds()
                    .graphicsLayer {
                        alpha = ((labelProgress - 0.12f) / 0.88f).coerceIn(0f, 1f)
                    }
            ) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = if (item == QuickActionItem.AB_REPEAT) {
                        when (abLoopState) {
                            1 -> "A set"
                            2 -> "A↔B"
                            else -> "A-B"
                        }
                    } else {
                        shortRibbonLabel(item)
                    },
                    style = if (isM3eRibbonItem) {
                        TextStyle(
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.85f),
                                offset = Offset(0f, 1f),
                                blurRadius = 4f
                            )
                        )
                    } else {
                        TextStyle.Default
                    },
                    fontFamily = InterFontFamily,
                    fontWeight = if (isLit || isAbPendingA) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    color = labelColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun shortRibbonLabel(item: QuickActionItem): String {
    return when (item) {
        QuickActionItem.SPEED -> stringResource(R.string.ribbon_speed)
        QuickActionItem.SCREENSHOT -> stringResource(R.string.ribbon_shot)
        QuickActionItem.BACKGROUND_PLAY -> stringResource(R.string.ribbon_bg_play)
        QuickActionItem.SCREEN_ROTATION -> stringResource(R.string.ribbon_rotate)
        QuickActionItem.LOOP -> stringResource(R.string.ribbon_loop)
        QuickActionItem.NIGHT_MODE -> stringResource(R.string.ribbon_night)
        QuickActionItem.CUSTOMISE_ITEMS -> stringResource(R.string.ribbon_customize)
        QuickActionItem.SHUFFLE -> stringResource(R.string.ribbon_shuffle)
        QuickActionItem.MUTE -> stringResource(R.string.ribbon_mute)
        QuickActionItem.SLEEP_TIMER -> stringResource(R.string.ribbon_timer)
        QuickActionItem.AB_REPEAT -> "A-B"
        QuickActionItem.EQUALIZER -> stringResource(R.string.ribbon_equalizer)
        QuickActionItem.AUDIO_TRACK -> stringResource(R.string.ribbon_audio)
        QuickActionItem.SUBTITLES -> stringResource(R.string.ribbon_subtitle)
        QuickActionItem.DECODER_BADGE -> "HW+"
        QuickActionItem.SCREEN_LOCK -> stringResource(R.string.ribbon_lock)
        QuickActionItem.ASPECT_RATIO -> stringResource(R.string.ribbon_zoom)
        QuickActionItem.PIP_MODE -> "PiP"
        QuickActionItem.PLAYLISTS -> stringResource(R.string.ribbon_playlist)
    }
}

// ============================================================================
// SECTION 5.3: EMERALD GREEN DASHED OUTLINES (#22C55E) ON REPLACEABLE HUD SLOTS
// ============================================================================

private fun Modifier.dashedHudSlotOutline(
    enabled: Boolean = true,
    isHighlighted: Boolean = false
): Modifier {
    if (!enabled) return this
    return this.drawBehind {
        // Crisp Emerald Green (#22C55E) default dashed border; brightens to #4ADE80 when hovered/highlighted
        val strokeColor = if (isHighlighted) Color(0xFF4ADE80) else Color(0xFF22C55E)
        val strokeWidthPx = if (isHighlighted) 1.8.dp.toPx() else 1.2.dp.toPx()
        drawRoundRect(
            color = strokeColor,
            style = Stroke(
                width = strokeWidthPx,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            ),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
        )
    }
}

@Composable
private fun CustomizableHudSlotView(
    slotPosition: HudSlotPosition,
    assignedItem: QuickActionItem?,
    isCustomizeMode: Boolean,
    isSelectedTargetSlot: Boolean,
    isHoveredByDrag: Boolean = false,
    insideM3eCapsule: Boolean = false,
    activeDecoderBadge: String,
    playbackSpeed: Float,
    loopMode: LoopMode,
    isMuted: Boolean,
    isHighlighted: Boolean,
    abLoopState: Int = 0,
    buttonSize: androidx.compose.ui.unit.Dp,
    iconSize: androidx.compose.ui.unit.Dp,
    onBoundsChanged: (Rect) -> Unit = {},
    onExecuteItem: (QuickActionItem) -> Unit,
    onRemoveToRibbon: () -> Unit,
    onSelectEmptySlot: () -> Unit,
    onDragStartInRoot: (QuickActionItem, Offset) -> Unit = { _, _ -> },
    onDragMoveInRoot: (Offset) -> Unit = {},
    onDropAtRootPosition: (Offset) -> Unit = {}
) {
    val testTagName = when (assignedItem) {
        QuickActionItem.AUDIO_TRACK -> "audio_tracks_button"
        QuickActionItem.SUBTITLES -> "subtitle_tracks_button"
        QuickActionItem.DECODER_BADGE -> "decoder_badge_button"
        QuickActionItem.SCREEN_LOCK -> "lock_screen_button"
        QuickActionItem.ASPECT_RATIO -> "aspect_ratio_button"
        QuickActionItem.PIP_MODE -> "pip_button"
        QuickActionItem.PLAYLISTS -> "playlists_hud_button"
        null -> "empty_hud_slot_${slotPosition.name.lowercase(java.util.Locale.ROOT)}"
        else -> "hud_slot_${assignedItem.id}"
    }

    var slotBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    var dragOffset by remember(slotPosition, assignedItem, isCustomizeMode) { mutableStateOf(Offset.Zero) }
    var isDraggingSlot by remember(slotPosition, assignedItem, isCustomizeMode) { mutableStateOf(false) }

    val targetScale by animateFloatAsState(
        targetValue = when {
            isHoveredByDrag -> 1.15f
            isDraggingSlot -> 1.15f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "hudSlotScale"
    )
    val isSlotEmphasized = isSelectedTargetSlot || isHoveredByDrag

    if (assignedItem == null) {
        if (isCustomizeMode) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .size(buttonSize)
                    .onGloballyPositioned { coords ->
                        val rect = coords.boundsInRoot()
                        slotBoundsInRoot = rect
                        onBoundsChanged(rect)
                    }
                    .graphicsLayer {
                        scaleX = targetScale
                        scaleY = targetScale
                    }
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isSlotEmphasized) Color(0x334ADE80)
                        else Color(0x88141418)
                    )
                    .dashedHudSlotOutline(enabled = true, isHighlighted = isSlotEmphasized)
                    .clickable(onClick = onSelectEmptySlot)
                    .testTag(testTagName)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.cd_empty_hud_slot),
                    tint = if (isSlotEmphasized) Color(0xFF4ADE80) else Color(0xFF22C55E),
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            Spacer(modifier = Modifier.size(buttonSize))
        }
        return
    }

    val haptics = LocalHapticFeedback.current
    val activeControlsTheme = LocalOnyxThemeState.current.playerControlsTheme
    val activeBorderGlow = LocalOnyxThemeState.current.borderGlowIntensity.coerceIn(0f, 1f)
    val activeAccentColor = LocalOnyxThemeState.current.cinemaSafeAccent
    val activeM3Primary = LocalOnyxThemeState.current.m3Primary
    val isPureGlassSlot = !isCustomizeMode && activeControlsTheme == PlayerControlsTheme.PURE_GLASS
    val isM3eSlot = !isCustomizeMode && activeControlsTheme == PlayerControlsTheme.MATERIAL_EXPRESSIVE
    val m3SlotTokens = remember(activeAccentColor, activeM3Primary, isM3eSlot) {
        if (isM3eSlot) resolveM3eCinemaTokens(activeAccentColor, activeM3Primary) else null
    }
    val slotIsLit = isHighlighted || (assignedItem == QuickActionItem.AB_REPEAT && (abLoopState == 1 || abLoopState == 2))

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(horizontal = if (isPureGlassSlot) 0.dp else 2.dp)
            .zIndex(if (isDraggingSlot) 30f else 0f)
            .onGloballyPositioned { coords ->
                val rect = coords.boundsInRoot()
                slotBoundsInRoot = rect
                onBoundsChanged(rect)
            }
            .graphicsLayer {
                scaleX = targetScale
                scaleY = targetScale
                alpha = if (isDraggingSlot) 0.45f else 1f
            }
            .dashedHudSlotOutline(enabled = isCustomizeMode, isHighlighted = isSlotEmphasized)
            .then(
                if (isCustomizeMode) {
                    Modifier.pointerInput(slotPosition, assignedItem) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startPos = down.position
                            val touchSlopPx = viewConfiguration.touchSlop.coerceAtLeast(14f)
                            var movedBeforeHold = false
                            val releasedEarly = withTimeoutOrNull(500L) {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) {
                                        return@withTimeoutOrNull true
                                    }
                                    if ((change.position - startPos).getDistance() > touchSlopPx) {
                                        movedBeforeHold = true
                                        return@withTimeoutOrNull true
                                    }
                                }
                            }
                            if (releasedEarly == null && !movedBeforeHold) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                isDraggingSlot = true
                                dragOffset = Offset.Zero
                                val initialRootCenter = slotBoundsInRoot?.center ?: Offset.Zero
                                onDragStartInRoot(assignedItem, initialRootCenter)
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            change.consume()
                                            break
                                        }
                                        val dragDelta = change.positionChange()
                                        if (dragDelta != Offset.Zero) {
                                            change.consume()
                                            dragOffset += dragDelta
                                            val baseRect = slotBoundsInRoot
                                            if (baseRect != null) {
                                                onDragMoveInRoot(baseRect.center + dragOffset)
                                            }
                                        }
                                    }
                                    val baseRect = slotBoundsInRoot
                                    if (baseRect != null) {
                                        val dropCenter = baseRect.center + dragOffset
                                        onDropAtRootPosition(dropCenter)
                                    }
                                } finally {
                                    isDraggingSlot = false
                                    dragOffset = Offset.Zero
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
    ) {
        val slotInteraction = remember { MutableInteractionSource() }
        val slotPressed by slotInteraction.collectIsPressedAsState()
        val slotPressScale by animateFloatAsState(
            targetValue = if ((isPureGlassSlot || isM3eSlot) && slotPressed) 0.93f else 1f,
            animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
            label = "pureGlassSlotScale"
        )
        if (assignedItem == QuickActionItem.DECODER_BADGE) {
            if (isPureGlassSlot) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(
                            interactionSource = slotInteraction,
                            indication = null
                        ) {
                            onExecuteItem(assignedItem)
                        }
                        .testTag(testTagName)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(buttonSize)
                            .graphicsLayer {
                                scaleX = slotPressScale
                                scaleY = slotPressScale
                            }
                            .pureGlassHudDisc(
                                glowIntensity = activeBorderGlow,
                                isLit = slotIsLit,
                                isPressed = slotPressed,
                                isHero = false,
                                accentColor = activeAccentColor
                            )
                    ) {
                        Text(
                            text = activeDecoderBadge,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = Color.White
                        )
                    }
                }
            } else {
                val m3DecoderCorner by animateDpAsState(
                    targetValue = if (slotIsLit) 14.dp else 21.dp,
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
                    label = "m3eDecoderCorner"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(if (m3SlotTokens != null) 42.dp else buttonSize)
                        .widthIn(min = if (m3SlotTokens != null) 42.dp else buttonSize)
                        .graphicsLayer {
                            scaleX = slotPressScale
                            scaleY = slotPressScale
                        }
                        .clip(if (isM3eSlot) RoundedCornerShape(m3DecoderCorner) else RoundedCornerShape(10.dp))
                        .then(
                            if (m3SlotTokens != null) {
                                Modifier
                                    .background(if (slotIsLit) m3SlotTokens.primaryContainer else M3eSoloButtonFill)
                                    .padding(horizontal = 10.dp)
                            } else Modifier
                        )
                        .clickable(
                            interactionSource = slotInteraction,
                            indication = if (isM3eSlot) ripple(bounded = true, color = Color.White) else null
                        ) {
                            if (isCustomizeMode) onRemoveToRibbon() else onExecuteItem(assignedItem)
                        }
                        .testTag(testTagName)
                ) {
                    Text(
                        text = activeDecoderBadge,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isM3eSlot) 11.5.sp else 14.sp,
                        color = if (m3SlotTokens != null) {
                            if (slotIsLit) m3SlotTokens.onPrimaryContainer else M3eSoloInactiveIcon
                        } else Color.White
                    )
                }
            }
        } else if (assignedItem == QuickActionItem.SPEED) {
            if (isPureGlassSlot) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(
                            interactionSource = slotInteraction,
                            indication = null
                        ) {
                            onExecuteItem(assignedItem)
                        }
                        .testTag(testTagName)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(buttonSize)
                            .graphicsLayer {
                                scaleX = slotPressScale
                                scaleY = slotPressScale
                            }
                            .pureGlassHudDisc(
                                glowIntensity = activeBorderGlow,
                                isLit = slotIsLit,
                                isPressed = slotPressed,
                                isHero = false,
                                accentColor = activeAccentColor
                            )
                    ) {
                        Text(
                            text = formatSpeedLabel(playbackSpeed),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = Color.White
                        )
                    }
                }
            } else {
                val m3SpeedCorner by animateDpAsState(
                    targetValue = if (slotIsLit) 14.dp else 21.dp,
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
                    label = "m3eSpeedCorner"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(if (m3SlotTokens != null) 42.dp else buttonSize)
                        .widthIn(min = if (m3SlotTokens != null) 42.dp else buttonSize)
                        .graphicsLayer {
                            scaleX = slotPressScale
                            scaleY = slotPressScale
                        }
                        .clip(if (isM3eSlot) RoundedCornerShape(m3SpeedCorner) else RoundedCornerShape(10.dp))
                        .then(
                            if (m3SlotTokens != null) {
                                Modifier
                                    .background(if (slotIsLit) m3SlotTokens.primaryContainer else M3eSoloButtonFill)
                                    .padding(horizontal = 10.dp)
                            } else Modifier
                        )
                        .clickable(
                            interactionSource = slotInteraction,
                            indication = if (isM3eSlot) ripple(bounded = true, color = Color.White) else null
                        ) {
                            if (isCustomizeMode) onRemoveToRibbon() else onExecuteItem(assignedItem)
                        }
                        .testTag(testTagName)
                ) {
                    Text(
                        text = formatSpeedLabel(playbackSpeed),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isM3eSlot) 11.sp else 11.sp,
                        color = if (m3SlotTokens != null) {
                            if (slotIsLit) m3SlotTokens.onPrimaryContainer else M3eSoloInactiveIcon
                        } else TextPrimary
                    )
                }
            }
        } else {
            if (isPureGlassSlot) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(
                            interactionSource = slotInteraction,
                            indication = null
                        ) {
                            onExecuteItem(assignedItem)
                        }
                        .testTag(testTagName)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(buttonSize)
                            .graphicsLayer {
                                scaleX = slotPressScale
                                scaleY = slotPressScale
                            }
                            .pureGlassHudDisc(
                                glowIntensity = activeBorderGlow,
                                isLit = slotIsLit,
                                isPressed = slotPressed,
                                isHero = false,
                                accentColor = activeAccentColor
                            )
                    ) {
                        QuickActionIconGraphic(
                            item = assignedItem,
                            loopMode = loopMode,
                            isMuted = isMuted,
                            abLoopState = abLoopState,
                            tint = Color.White,
                            modifier = Modifier.size(if (assignedItem == QuickActionItem.AB_REPEAT) 22.dp else iconSize)
                        )
                    }
                }
            } else if (m3SlotTokens != null) {
                val m3SlotCorner by animateDpAsState(
                    targetValue = if (slotIsLit) 14.dp else 21.dp,
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
                    label = "m3eSlotCorner_${slotPosition.name}"
                )
                val m3SlotShape = RoundedCornerShape(m3SlotCorner)
                val m3SlotBg = if (slotIsLit) m3SlotTokens.primaryContainer else M3eSoloButtonFill
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(42.dp)
                        .graphicsLayer {
                            scaleX = slotPressScale
                            scaleY = slotPressScale
                        }
                        .clip(m3SlotShape)
                        .background(m3SlotBg)
                        .clickable(
                            interactionSource = slotInteraction,
                            indication = ripple(bounded = true, color = Color.White)
                        ) {
                            onExecuteItem(assignedItem)
                        }
                        .testTag(testTagName)
                ) {
                    QuickActionIconGraphic(
                        item = assignedItem,
                        loopMode = loopMode,
                        isMuted = isMuted,
                        abLoopState = abLoopState,
                        tint = if (slotIsLit) m3SlotTokens.onPrimaryContainer else M3eSoloInactiveIcon,
                        modifier = Modifier.size(if (assignedItem == QuickActionItem.AB_REPEAT) 20.dp else 20.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = {
                        if (isCustomizeMode) onRemoveToRibbon() else onExecuteItem(assignedItem)
                    },
                    interactionSource = slotInteraction,
                    modifier = Modifier
                        .size(buttonSize)
                        .testTag(testTagName)
                ) {
                    QuickActionIconGraphic(
                        item = assignedItem,
                        loopMode = loopMode,
                        isMuted = isMuted,
                        abLoopState = abLoopState,
                        tint = when {
                            assignedItem == QuickActionItem.AB_REPEAT && (abLoopState == 1 || abLoopState == 2) -> Color.White
                            isHighlighted -> Color.White
                            else -> Color(0xFFE0E0E6)
                        },
                        modifier = Modifier.size(if (assignedItem == QuickActionItem.AB_REPEAT) 22.dp else iconSize)
                    )
                }
            }
        }
    }
}

// ============================================================================
// SECTION 5 / SPEC 7: CENTERED "CUSTOMIZE HUD" MODAL WINDOW
// - Displays ribbon tools in the exact left-to-right sequence they appear in the Quick Ribbon
// - Long-press (500ms / 0.5s) & drag left/right inside the 2-row horizontal grid reorders Quick Ribbon order
// - Unified parent-level pointer tracking so reordering or moving across columns NEVER cancels or freezes the drag
// - Drag out of the modal onto green-dashed main HUD slots assigns to that HUD slot
// ============================================================================

private fun normalizeRibbonOrder(
    rawOrder: List<QuickActionItem>,
    hudSlots: Map<HudSlotPosition, QuickActionItem?>
): List<QuickActionItem> {
    val activeHudSet = hudSlots.values.filterNotNull().toSet()
    val cleaned = rawOrder
        .filter { it != QuickActionItem.DECODER_BADGE && it !in activeHudSet }
        .distinct()
        .toMutableList()
    QuickActionItem.entries.forEach { tool ->
        if (tool != QuickActionItem.DECODER_BADGE && tool !in activeHudSet && tool !in cleaned) {
            cleaned.add(tool)
        }
    }
    return cleaned
}

/**
 * Mirrors the exact left-to-right visual order rendered by the expanded Quick Ribbon:
 * [secondaryTools = drop(5)] + [primaryTools = take(5)].
 */
private fun toVisualRibbonOrder(underlying: List<QuickActionItem>): List<QuickActionItem> {
    val primary = underlying.take(5)
    val secondary = underlying.drop(5)
    return secondary + primary
}

/**
 * Exact inverse of [toVisualRibbonOrder]: translates a left-to-right visual ribbon sequence
 * back into the underlying persisted order ([last min(5, size) = primary] + [leading = secondary])
 * so the untouched Quick Ribbon displays the exact same left-to-right sequence.
 */
private fun fromVisualRibbonOrder(visual: List<QuickActionItem>): List<QuickActionItem> {
    val primaryCount = minOf(5, visual.size)
    val primary = visual.takeLast(primaryCount)
    val secondary = visual.dropLast(primaryCount)
    return primary + secondary
}

@Composable
private fun SwipeToDismissRightDrawerContainer(
    activeDrawer: ActiveRightDrawer,
    menuDismissSensitivity: Float,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val sensitivityState by rememberUpdatedState(menuDismissSensitivity.coerceIn(0.5f, 2.0f))
    val onDismissState by rememberUpdatedState(onDismiss)

    var menuWidthPx by remember { mutableFloatStateOf(0f) }
    var isDraggingDismiss by remember { mutableStateOf(false) }
    var isCommittingDismiss by remember { mutableStateOf(false) }
    var liveDragOffsetPx by remember { mutableFloatStateOf(0f) }
    val settledOffsetPx = remember { Animatable(0f) }
    val commitAlpha = remember { Animatable(1f) }

    LaunchedEffect(activeDrawer) {
        isDraggingDismiss = false
        isCommittingDismiss = false
        liveDragOffsetPx = 0f
        settledOffsetPx.snapTo(0f)
        commitAlpha.snapTo(1f)
    }

    Box(
        modifier = Modifier
            .onSizeChanged { size ->
                menuWidthPx = size.width.toFloat().coerceAtLeast(1f)
            }
            .pointerInput(activeDrawer) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val touchSlop = viewConfiguration.touchSlop
                    var lastPos = down.position
                    var totalDx = 0f
                    var totalDy = 0f
                    var abortedByChildOrVertical = false
                    var isLockedHorizontalDismiss = false
                    var lockStartDx = 0f
                    val velocityTracker = VelocityTracker()

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            if (isLockedHorizontalDismiss) {
                                change?.consume()
                            }
                            break
                        }

                        // Rule A: Child Slider/Switch protection — if a child already consumed this move, abort completely
                        if (!isLockedHorizontalDismiss && change.isConsumed) {
                            abortedByChildOrVertical = true
                            continue
                        }
                        if (abortedByChildOrVertical) {
                            continue
                        }

                        val delta = change.position - lastPos
                        lastPos = change.position
                        totalDx += delta.x
                        totalDy += delta.y

                        if (!isLockedHorizontalDismiss) {
                            // Rule B: Strict directional axis lock (vertical scroll protection & left-swipe rejection)
                            if (kotlin.math.abs(totalDy) > touchSlop &&
                                kotlin.math.abs(totalDy) >= totalDx * 0.75f
                            ) {
                                abortedByChildOrVertical = true
                                continue
                            }
                            if (totalDx < -touchSlop) {
                                abortedByChildOrVertical = true
                                continue
                            }
                            // Only enter horizontal dismiss on clearly intentional left-to-right swipe
                            if (totalDx > touchSlop * 1.4f &&
                                totalDx > kotlin.math.abs(totalDy) * 1.7f
                            ) {
                                isLockedHorizontalDismiss = true
                                lockStartDx = totalDx
                                isDraggingDismiss = true
                                isCommittingDismiss = false
                                liveDragOffsetPx = 0f
                                velocityTracker.resetTracking()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                change.consume()
                            }
                        } else {
                            // Rule C: Smooth 144Hz interactive follow
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            liveDragOffsetPx = (totalDx - lockStartDx).coerceAtLeast(0f)
                        }
                    }

                    if (isLockedHorizontalDismiss) {
                        val finalOffset = liveDragOffsetPx
                        val velocityX = velocityTracker.calculateVelocity().x
                        val sens = sensitivityState
                        val dismissDistanceThresholdPx = with(density) {
                            (115f / sens).coerceIn(58f, 200f).dp.toPx()
                        }
                        val flickVelocityThresholdPxPerSec = with(density) {
                            (950f / sens).coerceIn(520f, 1550f).dp.toPx()
                        }
                        val minFlickTravelPx = with(density) { 42.dp.toPx() }
                        val shouldDismiss = finalOffset >= dismissDistanceThresholdPx ||
                            (velocityX >= flickVelocityThresholdPxPerSec && finalOffset >= minFlickTravelPx)
                        val targetW = menuWidthPx.coerceAtLeast(size.width.toFloat().coerceAtLeast(1f))

                        scope.launch {
                            settledOffsetPx.snapTo(finalOffset)
                            val startAlpha = (1f - (finalOffset / (targetW * 1.15f))).coerceIn(0.25f, 1f)
                            commitAlpha.snapTo(startAlpha)
                            isDraggingDismiss = false

                            if (shouldDismiss) {
                                isCommittingDismiss = true
                                val slideJob = launch {
                                    settledOffsetPx.animateTo(
                                        targetValue = targetW,
                                        animationSpec = tween(durationMillis = 140)
                                    )
                                }
                                commitAlpha.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(durationMillis = 140)
                                )
                                slideJob.join()
                                onDismissState()
                            } else {
                                isCommittingDismiss = false
                                commitAlpha.snapTo(1f)
                                settledOffsetPx.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 520f)
                                )
                            }
                        }
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                val safeW = menuWidthPx.coerceAtLeast(size.width.coerceAtLeast(1f))
                val offsetX = if (isDraggingDismiss) liveDragOffsetPx else settledOffsetPx.value
                translationX = offsetX.coerceAtLeast(0f)
                alpha = when {
                    isCommittingDismiss -> commitAlpha.value.coerceIn(0f, 1f)
                    offsetX <= 0.5f -> 1f
                    else -> (1f - (offsetX / (safeW * 1.15f))).coerceIn(0.25f, 1f)
                }
            }
        ) {
            content()
        }
    }
}

@Composable
private fun CenteredCustomizeHudModalCard(
    draftSlots: Map<HudSlotPosition, QuickActionItem?>,
    draftRibbonOrder: List<QuickActionItem>,
    selectedEmptySlot: HudSlotPosition?,
    hudSlotBounds: Map<HudSlotPosition, Rect>,
    activeDecoderBadge: String,
    playbackSpeed: Float,
    loopMode: LoopMode,
    isMuted: Boolean,
    onReorderRibbon: (List<QuickActionItem>) -> Unit,
    onToggleItemOnHud: (QuickActionItem) -> Unit,
    onDragStartInRoot: (QuickActionItem, Offset) -> Unit,
    onDragMoveInRoot: (Offset) -> Unit,
    onDragEndInRoot: () -> Unit,
    onDropItemOnSlot: (QuickActionItem, HudSlotPosition) -> Unit,
    onCancel: () -> Unit,
    onApply: () -> Unit
) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isPortrait = !isLandscape
    val haptics = LocalHapticFeedback.current
    val draftOnScreenHudTools = remember(draftSlots) {
        HudSlotPosition.entries
            .mapNotNull { draftSlots[it] }
            .filter { it != QuickActionItem.DECODER_BADGE }
            .distinct()
    }
    val activeHudItems = remember(draftOnScreenHudTools) { draftOnScreenHudTools.toSet() }
    val cellBoundsInRootMap = remember { mutableStateMapOf<QuickActionItem, Rect>() }
    var modalBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    var gridBoxBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    var activelyDraggedCellItem by remember { mutableStateOf<QuickActionItem?>(null) }

    // 1:1 visual mirror of the expanded Quick Ribbon left-to-right order (excluding green HUD icons),
    // followed by green on-screen HUD icons permanently locked at the very end.
    val draftVisualRibbonOrder = remember(draftRibbonOrder, draftSlots) {
        toVisualRibbonOrder(normalizeRibbonOrder(draftRibbonOrder, draftSlots))
    }
    val modalItems = remember(draftVisualRibbonOrder, draftOnScreenHudTools) {
        draftVisualRibbonOrder + draftOnScreenHudTools
    }
    val currentVisualRibbonOrder by rememberUpdatedState(draftVisualRibbonOrder)
    val currentModalItems by rememberUpdatedState(modalItems)
    val hudSlotBoundsUpdated by rememberUpdatedState(hudSlotBounds)
    val selectedEmptySlotUpdated by rememberUpdatedState(selectedEmptySlot)
    val onReorderRibbonUpdated by rememberUpdatedState(onReorderRibbon)
    val onToggleItemOnHudUpdated by rememberUpdatedState(onToggleItemOnHud)
    val onDragStartInRootUpdated by rememberUpdatedState(onDragStartInRoot)
    val onDragMoveInRootUpdated by rememberUpdatedState(onDragMoveInRoot)
    val onDragEndInRootUpdated by rememberUpdatedState(onDragEndInRoot)
    val onDropItemOnSlotUpdated by rememberUpdatedState(onDropItemOnSlot)

    // Strict 4x2 page-wise shelves (8 icons per page):
    // Page 1: Top Row 0..3, Bottom Row 4..7 | Page 2: Top Row 8..11, Bottom Row 12..15 | Page 3: 16..
    val modalPages = remember(modalItems) { modalItems.chunked(8) }
    val pagerState = rememberPagerState(pageCount = { modalPages.size.coerceAtLeast(1) })
    val pagerCoroutineScope = rememberCoroutineScope()
    val currentPageItemSet by rememberUpdatedState(
        modalPages.getOrNull(pagerState.currentPage)?.toSet().orEmpty()
    )
    OnyxCenterPopupCard(
        isLandscape = isLandscape,
        modifier = Modifier
            .onGloballyPositioned { coords ->
                modalBoundsInRoot = coords.boundsInRoot()
            }
            .testTag("centered_customize_hud_modal")
    ) {
        // Compact Header Instruction
        Text(
            text = stringResource(R.string.hud_customize_hint),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = if (isPortrait) 10.5.sp else 11.sp,
            color = Color.White.copy(alpha = 0.72f),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
        )

        Spacer(modifier = Modifier.height(if (isLandscape) 4.dp else 6.dp))

        // Spec 7: Unified parent-level pointer tracking on the 2-row grid Box so reordering or dragging across cells NEVER freezes
        val pagerHeight = if (isLandscape) 106.dp else 124.dp
        Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(pagerHeight)
                    .onGloballyPositioned { coords ->
                        gridBoxBoundsInRoot = coords.boundsInRoot()
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startLocalPos = down.position
                            val baseGridRect = gridBoxBoundsInRoot ?: return@awaitEachGesture
                            val startRootPos = Offset(
                                x = baseGridRect.left + startLocalPos.x,
                                y = baseGridRect.top + startLocalPos.y
                            )
                            val pressedItem = cellBoundsInRootMap.entries.firstOrNull { (item, rect) ->
                                item in currentPageItemSet && rect.inflate(4f).contains(startRootPos)
                            }?.key ?: return@awaitEachGesture

                            val touchSlopPx = viewConfiguration.touchSlop.coerceAtLeast(14f)
                            var movedBeforeHold = false

                            // Spec 7.1: 0.5-second (500ms) hold threshold
                            val releasedBeforeHold = withTimeoutOrNull(500L) {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) {
                                        return@withTimeoutOrNull true
                                    }
                                    if ((change.position - startLocalPos).getDistance() > touchSlopPx) {
                                        movedBeforeHold = true
                                        return@withTimeoutOrNull true
                                    }
                                }
                            }

                            if (releasedBeforeHold == true && !movedBeforeHold) {
                                onToggleItemOnHudUpdated(pressedItem)
                            } else if (releasedBeforeHold == null && !movedBeforeHold) {
                                // 500ms hold triggered drag -> parent container owns the pointer until finger lifts
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                activelyDraggedCellItem = pressedItem
                                var currentRootPos = startRootPos
                                onDragStartInRootUpdated(pressedItem, currentRootPos)
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            change.consume()
                                            break
                                        }
                                        val delta = change.positionChange()
                                        change.consume()
                                        if (delta != Offset.Zero) {
                                            val latestGridRect = gridBoxBoundsInRoot ?: baseGridRect
                                            currentRootPos = Offset(
                                                x = latestGridRect.left + change.position.x,
                                                y = latestGridRect.top + change.position.y
                                            )
                                            onDragMoveInRootUpdated(currentRootPos)

                                            val insideModal = modalBoundsInRoot?.contains(currentRootPos) == true
                                            if (insideModal) {
                                                val hoveredTargetItem = cellBoundsInRootMap.entries.firstOrNull { (otherItem, rect) ->
                                                    otherItem != pressedItem &&
                                                        otherItem in currentPageItemSet &&
                                                        rect.inflate(6f).contains(currentRootPos)
                                                }?.key
                                                if (hoveredTargetItem != null) {
                                                    // Map each icon via globalIndex (= pageIndex * 8 + indexInPage) and
                                                    // strictly constrain reordering to active ribbon indices 0..draftVisualRibbonOrder.lastIndex
                                                    // so trailing green on-screen HUD icons remain permanently locked at the end.
                                                    val activeRibbonLastIdx = currentVisualRibbonOrder.lastIndex
                                                    val fromGlobalIdx = currentModalItems.indexOf(pressedItem)
                                                    val toGlobalIdx = currentModalItems.indexOf(hoveredTargetItem)
                                                    if (fromGlobalIdx in 0..activeRibbonLastIdx &&
                                                        toGlobalIdx in 0..activeRibbonLastIdx &&
                                                        fromGlobalIdx != toGlobalIdx
                                                    ) {
                                                        val mutableVisualRibbon = currentVisualRibbonOrder.toMutableList()
                                                        mutableVisualRibbon.removeAt(fromGlobalIdx)
                                                        mutableVisualRibbon.add(toGlobalIdx, pressedItem)
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        onReorderRibbonUpdated(mutableVisualRibbon)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Finger lifted -> evaluate drop target
                                    onDragEndInRootUpdated()
                                    val targetSlot = hudSlotBoundsUpdated.entries.firstOrNull { (_, rect) ->
                                        rect.inflate(28f).contains(currentRootPos)
                                    }?.key
                                    val droppedInsideModal = modalBoundsInRoot?.contains(currentRootPos) == true
                                    val emptySlot = selectedEmptySlotUpdated
                                    when {
                                        targetSlot != null -> {
                                            onDropItemOnSlotUpdated(pressedItem, targetSlot)
                                        }
                                        !droppedInsideModal && emptySlot != null -> {
                                            onDropItemOnSlotUpdated(pressedItem, emptySlot)
                                        }
                                    }
                                } finally {
                                    activelyDraggedCellItem = null
                                    onDragEndInRootUpdated()
                                }
                            }
                        }
                    }
            ) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = activelyDraggedCellItem == null,
                    beyondViewportPageCount = 0,
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(pagerHeight)
                        .padding(horizontal = if (isPortrait) 12.dp else 14.dp)
                        .testTag("customize_hud_two_row_scroller")
                ) { pageIndex ->
                    val pageItems = modalPages.getOrElse(pageIndex) { emptyList() }
                    val topRowItems = pageItems.take(4)
                    val bottomRowItems = pageItems.drop(4)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 8.dp, Alignment.Top),
                        horizontalAlignment = Alignment.Start,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            for (colIndex in 0 until 4) {
                                val item = topRowItems.getOrNull(colIndex)
                                if (item != null) {
                                    val globalIndex = pageIndex * 8 + colIndex
                                    val isPlacedOnHud = globalIndex >= draftVisualRibbonOrder.size || activeHudItems.contains(item)
                                    CustomizeHudGridCell(
                                        item = item,
                                        isPlacedOnHud = isPlacedOnHud,
                                        isBeingDragged = activelyDraggedCellItem == item,
                                        isCompactPortrait = isPortrait,
                                        activeDecoderBadge = activeDecoderBadge,
                                        playbackSpeed = playbackSpeed,
                                        loopMode = loopMode,
                                        isMuted = isMuted,
                                        onCellBoundsChanged = { rect ->
                                            cellBoundsInRootMap[item] = rect
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                        if (bottomRowItems.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                for (colIndex in 0 until 4) {
                                    val item = bottomRowItems.getOrNull(colIndex)
                                    if (item != null) {
                                        val globalIndex = pageIndex * 8 + 4 + colIndex
                                        val isPlacedOnHud = globalIndex >= draftVisualRibbonOrder.size || activeHudItems.contains(item)
                                        CustomizeHudGridCell(
                                            item = item,
                                            isPlacedOnHud = isPlacedOnHud,
                                            isBeingDragged = activelyDraggedCellItem == item,
                                            isCompactPortrait = isPortrait,
                                            activeDecoderBadge = activeDecoderBadge,
                                            playbackSpeed = playbackSpeed,
                                            loopMode = loopMode,
                                            isMuted = isMuted,
                                            onCellBoundsChanged = { rect ->
                                                cellBoundsInRootMap[item] = rect
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                if (pagerState.currentPage > 0) {
                    Icon(
                        imageVector = Icons.Default.ChevronLeft,
                        contentDescription = stringResource(R.string.cd_previous_icons_page),
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(16.dp)
                            .clickable {
                                pagerCoroutineScope.launch {
                                    pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                                }
                            }
                            .testTag("customize_hud_prev_chevron")
                    )
                }

                if (pagerState.currentPage < modalPages.lastIndex) {
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = stringResource(R.string.cd_next_icons_page),
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(16.dp)
                            .clickable {
                                pagerCoroutineScope.launch {
                                    pagerState.animateScrollToPage(
                                        (pagerState.currentPage + 1).coerceAtMost(modalPages.lastIndex)
                                    )
                                }
                            }
                            .testTag("customize_hud_swipe_chevron")
                    )
                }
            }

        Spacer(modifier = Modifier.height(if (isLandscape) 6.dp else 8.dp))

        // Bottom Action Row with full stadium monochrome pills (Cancel / Apply)
        val actionButtonHeight = if (isLandscape) 34.dp else 36.dp
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (isPortrait) 8.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(actionButtonHeight)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
                    .clickable(onClick = onCancel)
                    .testTag("customize_hud_cancel_button")
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = if (isPortrait) 11.5.sp else 12.sp,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(actionButtonHeight)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White)
                    .clickable(onClick = onApply)
                    .testTag("customize_hud_apply_button")
            ) {
                Text(
                    text = stringResource(R.string.action_apply),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isPortrait) 11.5.sp else 12.sp,
                    color = Color.Black,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun CustomizeHudGridCell(
    item: QuickActionItem,
    isPlacedOnHud: Boolean,
    isBeingDragged: Boolean = false,
    isCompactPortrait: Boolean = false,
    activeDecoderBadge: String,
    playbackSpeed: Float,
    loopMode: LoopMode,
    isMuted: Boolean,
    onCellBoundsChanged: (Rect) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val cellHeight = if (isCompactPortrait) 58.dp else 50.dp
    val outerBoxSize = if (isCompactPortrait) 38.dp else 34.dp
    val circleSize = if (isCompactPortrait) 36.dp else 32.dp
    val iconSize = if (isCompactPortrait) 16.dp else 15.dp
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .height(cellHeight)
            .onGloballyPositioned { coords ->
                onCellBoundsChanged(coords.boundsInRoot())
            }
            .graphicsLayer {
                alpha = if (isBeingDragged) 0.38f else 1f
            }
            .testTag("customize_grid_item_${item.id}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(outerBoxSize)
        ) {
            // Monochrome Pill Circle Icon
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(circleSize)
                    .clip(CircleShape)
                    .background(
                        if (isPlacedOnHud) Color.White.copy(alpha = 0.14f)
                        else Color.White.copy(alpha = 0.08f)
                    )
                    .border(
                        width = 1.dp,
                        color = if (isPlacedOnHud) Color(0xFF22C55E).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.22f),
                        shape = CircleShape
                    )
            ) {
                when (item) {
                    QuickActionItem.DECODER_BADGE -> {
                        Text(
                            text = activeDecoderBadge,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isCompactPortrait) 9.sp else 9.5.sp,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    QuickActionItem.SPEED -> {
                        Text(
                            text = formatSpeedLabel(playbackSpeed),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isCompactPortrait) 9.sp else 9.5.sp,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    else -> {
                        QuickActionIconGraphic(
                            item = item,
                            loopMode = loopMode,
                            isMuted = isMuted,
                            tint = Color.White,
                            modifier = Modifier.size(iconSize)
                        )
                    }
                }
            }

            // Active icons placed on main HUD show a small emerald/accent checkmark badge (✓) at top-right
            // and a tiny drag-hand indicator at bottom-right
            if (isPlacedOnHud) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF22C55E))
                        .border(1.dp, Color(0xFF202026), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = stringResource(R.string.cd_active_on_hud),
                        tint = OledBlack,
                        modifier = Modifier.size(8.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2C2C36))
                        .border(0.7.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.PanToolAlt,
                        contentDescription = stringResource(R.string.cd_hold_to_drag),
                        tint = Color.White,
                        modifier = Modifier.size(7.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(if (isCompactPortrait) 3.dp else 2.dp))

        Text(
            text = customizeGridLabel(item),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = if (isCompactPortrait) 11.sp else 10.sp,
            color = if (isPlacedOnHud) Color.White else Color.White.copy(alpha = 0.82f),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun customizeGridLabel(item: QuickActionItem): String {
    return when (item) {
        QuickActionItem.DECODER_BADGE -> stringResource(R.string.hud_tile_hw_accel)
        QuickActionItem.PLAYLISTS -> stringResource(R.string.tab_playlists)
        QuickActionItem.AUDIO_TRACK -> stringResource(R.string.ribbon_audio)
        QuickActionItem.SUBTITLES -> stringResource(R.string.hud_tile_subtitles)
        QuickActionItem.PIP_MODE -> stringResource(R.string.hud_tile_pip_window)
        QuickActionItem.ASPECT_RATIO -> stringResource(R.string.ribbon_zoom)
        QuickActionItem.SCREEN_ROTATION -> stringResource(R.string.hud_tile_rotation)
        QuickActionItem.SPEED -> stringResource(R.string.ribbon_speed)
        QuickActionItem.EQUALIZER -> stringResource(R.string.ribbon_equalizer)
        QuickActionItem.SLEEP_TIMER -> stringResource(R.string.ribbon_timer)
        QuickActionItem.BACKGROUND_PLAY -> stringResource(R.string.ribbon_bg_play)
        QuickActionItem.LOOP -> stringResource(R.string.ribbon_loop)
        else -> item.localizedLabel()
    }
}

@Composable
private fun LiveSubtitleOverlayCueBox(
    text: String,
    customization: SubtitleCustomization
) {
    // Point 5: Render live embedded (ExoPlayer onCues) and external (.srt/.ass/.vtt) subtitles
    // using the selected OnyxSubtitleStyle preset + live font size/opacity/color customization.
    OnyxStyledSubtitleCue(
        text = text,
        customization = customization
    )
}

/**
 * Point 3: Distinct custom monochrome vector/Canvas icon for "A-B Repeat":
 * Geometric bold micro-letters A (bottom-left) and B (bottom-right) linked across the top
 * by a sleek horizontal repeat bracket/arc with a crisp directional arrowhead looping from B back to A.
 */
@Composable
private fun AbRepeatGlyphIcon(
    tint: Color,
    abLoopState: Int = 0,
    modifier: Modifier = Modifier.size(22.dp)
) {
    val isPendingA = abLoopState == 1
    val letterBTint = if (isPendingA) tint.copy(alpha = 0.35f) else tint
    val abContentDesc = stringResource(
        when (abLoopState) {
            1 -> R.string.cd_ab_repeat_point_a_set
            2 -> R.string.cd_ab_repeat_active
            else -> R.string.cd_ab_repeat
        }
    )
    Canvas(
        modifier = modifier.semantics {
            contentDescription = abContentDesc
        }
    ) {
        val w = size.width
        val h = size.height
        val strokePx = 1.75.dp.toPx()
        val stroke = Stroke(
            width = strokePx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        // 1. Sleek top repeat bracket/arc looping from above B back toward A
        val topBracketPath = Path().apply {
            moveTo(w * 0.80f, h * 0.40f)
            lineTo(w * 0.80f, h * 0.30f)
            quadraticTo(w * 0.80f, h * 0.21f, w * 0.70f, h * 0.21f)
            lineTo(w * 0.22f, h * 0.21f)
        }
        drawPath(path = topBracketPath, color = tint, style = stroke)

        // Crisp left-pointing directional arrowhead at the A end of the top loop
        val arrowPath = Path().apply {
            moveTo(w * 0.34f, h * 0.11f)
            lineTo(w * 0.20f, h * 0.21f)
            lineTo(w * 0.34f, h * 0.31f)
        }
        drawPath(path = arrowPath, color = tint, style = stroke)

        // 2. Geometric bold micro-letter "A" (bottom-left)
        val letterAPath = Path().apply {
            moveTo(w * 0.15f, h * 0.88f)
            lineTo(w * 0.29f, h * 0.50f)
            lineTo(w * 0.43f, h * 0.88f)
            moveTo(w * 0.20f, h * 0.76f)
            lineTo(w * 0.38f, h * 0.76f)
        }
        drawPath(path = letterAPath, color = tint, style = stroke)

        // 3. Geometric bold micro-letter "B" (bottom-right)
        val letterBPath = Path().apply {
            moveTo(w * 0.58f, h * 0.50f)
            lineTo(w * 0.58f, h * 0.88f)
            moveTo(w * 0.58f, h * 0.50f)
            lineTo(w * 0.73f, h * 0.50f)
            cubicTo(
                w * 0.84f, h * 0.50f,
                w * 0.84f, h * 0.68f,
                w * 0.73f, h * 0.68f
            )
            lineTo(w * 0.58f, h * 0.68f)
            moveTo(w * 0.58f, h * 0.68f)
            lineTo(w * 0.75f, h * 0.68f)
            cubicTo(
                w * 0.87f, h * 0.68f,
                w * 0.87f, h * 0.88f,
                w * 0.75f, h * 0.88f
            )
            lineTo(w * 0.58f, h * 0.88f)
        }
        drawPath(path = letterBPath, color = letterBTint, style = stroke)
    }
}

@Composable
private fun QuickActionIconGraphic(
    item: QuickActionItem,
    loopMode: LoopMode,
    isMuted: Boolean,
    tint: Color,
    abLoopState: Int = 0,
    modifier: Modifier = Modifier
) {
    if (item == QuickActionItem.AB_REPEAT) {
        AbRepeatGlyphIcon(
            tint = tint,
            abLoopState = abLoopState,
            modifier = modifier
        )
    } else {
        Icon(
            imageVector = iconForQuickAction(item, loopMode, isMuted),
            contentDescription = item.localizedLabel(),
            tint = tint,
            modifier = modifier
        )
    }
}

private fun iconForQuickAction(
    item: QuickActionItem,
    loopMode: LoopMode,
    isMuted: Boolean
): ImageVector {
    return when (item) {
        QuickActionItem.SPEED -> Icons.Default.Speed
        QuickActionItem.SCREENSHOT -> Icons.Default.CameraAlt
        QuickActionItem.BACKGROUND_PLAY -> Icons.Default.Headphones
        QuickActionItem.SCREEN_ROTATION -> Icons.Default.ScreenRotation
        QuickActionItem.LOOP -> when (loopMode) {
            LoopMode.LOOP_ONE -> Icons.Default.RepeatOne
            else -> Icons.Default.Repeat
        }
        QuickActionItem.NIGHT_MODE -> Icons.Default.DarkMode
        QuickActionItem.CUSTOMISE_ITEMS -> Icons.Default.Tune
        QuickActionItem.SHUFFLE -> Icons.Default.Shuffle
        QuickActionItem.MUTE -> if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp
        QuickActionItem.SLEEP_TIMER -> Icons.Default.Timer
        QuickActionItem.AB_REPEAT -> Icons.Default.Repeat
        QuickActionItem.EQUALIZER -> Icons.Default.Equalizer
        QuickActionItem.AUDIO_TRACK -> Icons.Default.MusicNote
        QuickActionItem.SUBTITLES -> Icons.Default.Subtitles
        QuickActionItem.DECODER_BADGE -> Icons.Default.Memory
        QuickActionItem.SCREEN_LOCK -> Icons.Default.LockOpen
        QuickActionItem.ASPECT_RATIO -> Icons.Default.AspectRatio
        QuickActionItem.PIP_MODE -> Icons.Default.PictureInPictureAlt
        QuickActionItem.PLAYLISTS -> Icons.AutoMirrored.Filled.PlaylistPlay
    }
}

private fun isQuickActionHighlighted(
    item: QuickActionItem,
    playbackSpeed: Float,
    isBackgroundPlay: Boolean,
    loopMode: LoopMode,
    isNightMode: Boolean,
    isShuffle: Boolean,
    isMuted: Boolean,
    sleepActive: Boolean,
    abActive: Boolean,
    eqEnabled: Boolean,
    audioDrawerOpen: Boolean = false,
    subtitleDrawerOpen: Boolean = false
): Boolean {
    return when (item) {
        QuickActionItem.SPEED -> kotlin.math.abs(playbackSpeed - 1.0f) > 0.03f
        QuickActionItem.SCREENSHOT -> false
        QuickActionItem.BACKGROUND_PLAY -> isBackgroundPlay
        QuickActionItem.SCREEN_ROTATION -> false
        QuickActionItem.LOOP -> loopMode != LoopMode.OFF
        QuickActionItem.NIGHT_MODE -> isNightMode
        QuickActionItem.CUSTOMISE_ITEMS -> false
        QuickActionItem.SHUFFLE -> isShuffle
        QuickActionItem.MUTE -> isMuted
        QuickActionItem.SLEEP_TIMER -> sleepActive
        QuickActionItem.AB_REPEAT -> abActive
        QuickActionItem.EQUALIZER -> eqEnabled
        QuickActionItem.AUDIO_TRACK -> audioDrawerOpen
        QuickActionItem.SUBTITLES -> subtitleDrawerOpen
        QuickActionItem.DECODER_BADGE -> false
        QuickActionItem.SCREEN_LOCK -> false
        QuickActionItem.ASPECT_RATIO -> false
        QuickActionItem.PIP_MODE -> false
        QuickActionItem.PLAYLISTS -> false
    }
}

@Composable
private fun LiveDecoderTelemetryHud(
    telemetry: LiveDecoderTelemetry,
    decoderBadge: String,
    resolutionBadge: String
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xD90A0A10))
            .border(1.dp, NocturneEmerald.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("live_decoder_debug_overlay")
    ) {
        Text(
            text = stringResource(R.string.telemetry_onyx_header, decoderBadge),
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = NocturneEmerald
        )
        Spacer(modifier = Modifier.height(3.dp))
        val fpsDisplay = if (telemetry.fps > 0f) {
            String.format(Locale.US, "%.1f", telemetry.fps)
        } else {
            "—"
        }
        Text(
            text = stringResource(R.string.telemetry_fps_drops_res, fpsDisplay, telemetry.droppedFrames, resolutionBadge),
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = TextPrimary
        )
        Text(
            text = stringResource(R.string.telemetry_video_decoder_line, telemetry.videoCodecName),
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = NocturneCyan
        )
        Text(
            text = stringResource(R.string.telemetry_audio_decoder_line, telemetry.audioCodecName),
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = TextSecondary
        )
        Text(
            text = stringResource(
                R.string.telemetry_bitrate_buf_ram,
                telemetry.videoBitrateKbps,
                telemetry.bufferedDurationMs / 1000,
                telemetry.ramAllocatedMb
            ),
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            color = NocturneAmber
        )
    }
}

@Composable
private fun AskEveryTimeResumeBanner(
    positionMs: Long,
    onConfirmResume: () -> Unit,
    onStartOver: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .onyxPlayerGlassSurface(
                shape = CircleShape,
                fallbackFill = NocturneGlassStrong,
                fallbackBorderWidth = 1.dp,
                fallbackBorderColor = NocturneCyan
            )
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("ask_resume_banner")
    ) {
        Text(
            text = stringResource(R.string.player_resume_from_prompt, formatDuration(positionMs)),
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = TextPrimary
        )
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(NocturneEmerald)
                .clickable(onClick = onConfirmResume)
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text(
                text = stringResource(R.string.action_resume),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = OledBlack
            )
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .clickable(onClick = onStartOver)
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text(
                text = stringResource(R.string.action_start_over),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = TextSecondary
            )
        }
    }
}

private data class PlayerHudPillVisualTokens(
    val textColor: Color,
    val accentIconTint: Color,
    val speedChevronTint: Color,
    val textShadow: Shadow
)

private fun resolvePlayerHudPillTokens(
    controlsTheme: PlayerControlsTheme,
    accentColor: Color
): PlayerHudPillVisualTokens {
    val isWireframe = controlsTheme == PlayerControlsTheme.MINIMAL_WIREFRAME
    val shadow = Shadow(
        color = if (isWireframe) Color(0xD9000000) else Color(0xBF000000),
        offset = Offset(0f, 1.5f),
        blurRadius = if (isWireframe) 5f else 4f
    )
    return when (controlsTheme) {
        PlayerControlsTheme.DEFAULT_ONYX_CLASSIC -> PlayerHudPillVisualTokens(
            textColor = Color(0xFFF7F9FC),
            accentIconTint = accentColor,
            speedChevronTint = Color(0xFFF5F7FA),
            textShadow = shadow
        )
        PlayerControlsTheme.FROSTED_SQUIRCLE -> PlayerHudPillVisualTokens(
            textColor = Color(0xFFF7F9FC),
            accentIconTint = accentColor,
            speedChevronTint = Color.White,
            textShadow = shadow
        )
        PlayerControlsTheme.MINIMAL_WIREFRAME -> PlayerHudPillVisualTokens(
            textColor = Color(0xFFF7F9FC),
            accentIconTint = accentColor,
            speedChevronTint = accentColor,
            textShadow = shadow
        )
        PlayerControlsTheme.CINEMA_DOCK -> PlayerHudPillVisualTokens(
            textColor = Color(0xFFF7F9FC),
            accentIconTint = accentColor,
            speedChevronTint = accentColor,
            textShadow = shadow
        )
        PlayerControlsTheme.SEGMENTED_PILL -> PlayerHudPillVisualTokens(
            textColor = Color(0xFFF7F9FC),
            accentIconTint = accentColor,
            speedChevronTint = accentColor,
            textShadow = shadow
        )
        PlayerControlsTheme.TACTILE_MATTE -> PlayerHudPillVisualTokens(
            textColor = Color(0xFFF5F7FA),
            accentIconTint = accentColor,
            speedChevronTint = accentColor,
            textShadow = shadow
        )
        PlayerControlsTheme.DYNAMIC_ACCENT_GLOW -> PlayerHudPillVisualTokens(
            textColor = Color(0xFFF7F9FC),
            accentIconTint = accentColor,
            speedChevronTint = accentColor,
            textShadow = shadow
        )
        PlayerControlsTheme.PURE_GLASS -> PlayerHudPillVisualTokens(
            textColor = Color.White,
            accentIconTint = Color.White,
            speedChevronTint = Color.White,
            textShadow = shadow
        )
        PlayerControlsTheme.MATERIAL_EXPRESSIVE -> {
            val m3 = resolveM3eCinemaTokens(accentColor)
            PlayerHudPillVisualTokens(
                textColor = m3.onSurface,
                accentIconTint = m3.primary,
                speedChevronTint = m3.primary,
                textShadow = shadow
            )
        }
        PlayerControlsTheme.ENDE -> {
            val ende = com.example.ui.theme.DefaultEndeHudTokens
            PlayerHudPillVisualTokens(
                textColor = ende.iconTint,
                accentIconTint = ende.staffGold,
                speedChevronTint = ende.activeToggleFill,
                textShadow = shadow
            )
        }
    }
}

private fun resolveHudPillGlassAlpha(
    baseAlpha: Float,
    glassStyle: HudGlassStyle,
    minLegibleAlpha: Float
): Float {
    val factor = when (glassStyle) {
        HudGlassStyle.DEEP_OBSIDIAN,
        HudGlassStyle.SIMPLE_LIQUID_GLASS -> 1.00f
        HudGlassStyle.LIGHT_BLUR -> 0.94f
        HudGlassStyle.ULTRA_TRANSPARENT -> 0.84f
        HudGlassStyle.SUSPENDED_LIQUID_GLASS -> 0.78f
        HudGlassStyle.CRYSTAL_CLEAR_GLASS -> 0.72f
        HudGlassStyle.OBSIDIAN_ACRYLIC -> 0.92f
        HudGlassStyle.PURE_GLASS -> 0.76f
        HudGlassStyle.MATERIAL_TONAL -> 1.00f
        HudGlassStyle.STRAHL_GLASS -> 0.90f
    }
    return (baseAlpha * factor).coerceIn(minLegibleAlpha, 0.98f)
}

private fun resolveHudPillGlassSheenBrush(
    glassStyle: HudGlassStyle,
    accentColor: Color
): Brush? = when (glassStyle) {
    HudGlassStyle.DEEP_OBSIDIAN,
    HudGlassStyle.SIMPLE_LIQUID_GLASS,
    HudGlassStyle.ULTRA_TRANSPARENT,
    HudGlassStyle.MATERIAL_TONAL -> null
    HudGlassStyle.STRAHL_GLASS -> Brush.verticalGradient(
        0.00f to Color(0xFF8EC5E2).copy(alpha = 0.12f),
        0.32f to Color.Transparent,
        1.00f to Color.Transparent
    )
    HudGlassStyle.LIGHT_BLUR -> Brush.verticalGradient(
        0.00f to Color.White.copy(alpha = 0.11f),
        0.48f to Color.Transparent,
        1.00f to Color.Transparent
    )
    HudGlassStyle.SUSPENDED_LIQUID_GLASS -> Brush.verticalGradient(
        0.00f to Color.White.copy(alpha = 0.16f),
        0.45f to Color.Transparent,
        1.00f to Color.Transparent
    )
    HudGlassStyle.CRYSTAL_CLEAR_GLASS -> Brush.linearGradient(
        0.00f to Color.White.copy(alpha = 0.20f),
        0.50f to Color.Transparent,
        1.00f to accentColor.copy(alpha = 0.09f)
    )
    HudGlassStyle.OBSIDIAN_ACRYLIC -> Brush.verticalGradient(
        0.00f to Color.White.copy(alpha = 0.09f),
        0.42f to Color.Transparent,
        1.00f to Color.Transparent
    )
    HudGlassStyle.PURE_GLASS -> Brush.linearGradient(
        0.00f to Color.White.copy(alpha = 0.24f),
        0.48f to Color.White.copy(alpha = 0.04f),
        1.00f to Color.White.copy(alpha = 0.10f)
    )
}

/**
 * Theme-aware transient HUD notification pill shared by the 2.0x Speed hold pill,
 * Aspect Ratio / Zoom pill, and Unified Above-Slider Notification pill (Screen Locked / Unlocked, etc.).
 * Adapts to all 7 PlayerControlsTheme variants and HudGlassStyle surface finishes while keeping
 * every highlight/glow strictly clipped to the pill geometry (zero rectangular shadow clipping).
 */
@Composable
private fun ThemedPlayerHudPill(
    controlsTheme: PlayerControlsTheme,
    glassStyle: HudGlassStyle,
    accentColor: Color,
    horizontalPadding: Dp,
    verticalPadding: Dp,
    contentSpacing: Dp = 0.dp,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.(PlayerHudPillVisualTokens) -> Unit
) {
    val tokens = remember(controlsTheme, accentColor) {
        resolvePlayerHudPillTokens(controlsTheme, accentColor)
    }
    val glassSheen = remember(glassStyle, accentColor) {
        resolveHudPillGlassSheenBrush(glassStyle, accentColor)
    }
    val isBackdropGlass = glassStyle.isBackdropGlass

    val surfaceModifier = when (controlsTheme) {
        PlayerControlsTheme.DEFAULT_ONYX_CLASSIC -> {
            // 1. Default Onyx Classic: Smoked obsidian capsule with subtle top glass sheen & platinum rim
            val fillAlpha = resolveHudPillGlassAlpha(0.87f, glassStyle, minLegibleAlpha = 0.68f)
            val fallbackSheen = Brush.verticalGradient(
                0.00f to Color(0x18FFFFFF),
                0.55f to Color.Transparent,
                1.00f to Color.Transparent
            )
            Modifier
                .clip(CircleShape)
                .background(Color(0xFF11131A).copy(alpha = fillAlpha))
                .background(glassSheen ?: fallbackSheen)
                .border(
                    width = 1.dp,
                    color = if (isBackdropGlass) Color(0x4DFFFFFF) else Color(0x38FFFFFF),
                    shape = CircleShape
                )
        }

        PlayerControlsTheme.FROSTED_SQUIRCLE -> {
            // 2. Frosted Squircle: 14dp rounded squircle-pill with frosted gradient & top-to-bottom specular rim
            val squircleShape = RoundedCornerShape(14.dp)
            val topAlpha = resolveHudPillGlassAlpha(0.88f, glassStyle, minLegibleAlpha = 0.68f)
            val bottomAlpha = resolveHudPillGlassAlpha(0.85f, glassStyle, minLegibleAlpha = 0.64f)
            Modifier
                .clip(squircleShape)
                .background(
                    Brush.verticalGradient(
                        0.00f to Color(0xFF222634).copy(alpha = topAlpha),
                        1.00f to Color(0xFF12141C).copy(alpha = bottomAlpha)
                    )
                )
                .then(if (glassSheen != null) Modifier.background(glassSheen) else Modifier)
                .border(
                    width = 1.2.dp,
                    brush = Brush.verticalGradient(
                        0.00f to Color(0x78FFFFFF),
                        1.00f to Color(0x1CFFFFFF)
                    ),
                    shape = squircleShape
                )
        }

        PlayerControlsTheme.MINIMAL_WIREFRAME -> {
            // 3. Minimal Wireframe: Translucent smoked-glass capsule with razor-crisp accent wireframe outline
            val scrimAlpha = resolveHudPillGlassAlpha(0.56f, glassStyle, minLegibleAlpha = 0.46f)
            Modifier
                .clip(CircleShape)
                .background(Color(0xFF06070A).copy(alpha = scrimAlpha))
                .then(if (glassSheen != null) Modifier.background(glassSheen) else Modifier)
                .border(
                    width = 1.35.dp,
                    color = accentColor.copy(alpha = 0.90f),
                    shape = CircleShape
                )
        }

        PlayerControlsTheme.CINEMA_DOCK -> {
            // 4. Cinema Dock: Smoked studio dock capsule with accent rim & delicate end-cap studio ticks
            val fillAlpha = resolveHudPillGlassAlpha(0.92f, glassStyle, minLegibleAlpha = 0.72f)
            Modifier
                .clip(CircleShape)
                .background(Color(0xFF14161E).copy(alpha = fillAlpha))
                .then(if (glassSheen != null) Modifier.background(glassSheen) else Modifier)
                .drawBehind {
                    val cy = size.height / 2f
                    val tickInset = 6.5.dp.toPx()
                    val tickHalfH = (size.height * 0.16f).coerceIn(3.5.dp.toPx(), 5.dp.toPx())
                    val tickStroke = 1.35.dp.toPx()
                    val tickColor = accentColor.copy(alpha = 0.46f)
                    if (size.width > tickInset * 4f) {
                        drawLine(
                            color = tickColor,
                            start = Offset(tickInset, cy - tickHalfH),
                            end = Offset(tickInset, cy + tickHalfH),
                            strokeWidth = tickStroke,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = tickColor,
                            start = Offset(size.width - tickInset, cy - tickHalfH),
                            end = Offset(size.width - tickInset, cy + tickHalfH),
                            strokeWidth = tickStroke,
                            cap = StrokeCap.Round
                        )
                    }
                }
                .border(
                    width = 1.1.dp,
                    color = accentColor.copy(alpha = 0.50f),
                    shape = CircleShape
                )
        }

        PlayerControlsTheme.SEGMENTED_PILL -> {
            // 5. Segmented Pill: Stadium capsule with recessed dark core, hairline inner groove & side accent bars
            val shellAlpha = resolveHudPillGlassAlpha(0.92f, glassStyle, minLegibleAlpha = 0.74f)
            Modifier
                .clip(CircleShape)
                .background(Color(0xFF161822).copy(alpha = shellAlpha))
                .then(if (glassSheen != null) Modifier.background(glassSheen) else Modifier)
                .drawBehind {
                    val inset = 2.5.dp.toPx()
                    val innerW = (size.width - inset * 2f).coerceAtLeast(0f)
                    val innerH = (size.height - inset * 2f).coerceAtLeast(0f)
                    val innerCorner = (innerH / 2f).coerceAtLeast(4f)
                    drawRoundRect(
                        color = Color(0xB80C0D12),
                        topLeft = Offset(inset, inset),
                        size = Size(innerW, innerH),
                        cornerRadius = CornerRadius(innerCorner, innerCorner)
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.09f),
                        topLeft = Offset(inset, inset),
                        size = Size(innerW, innerH),
                        cornerRadius = CornerRadius(innerCorner, innerCorner),
                        style = Stroke(width = 0.65.dp.toPx())
                    )
                    val cy = size.height / 2f
                    val barInset = 6.5.dp.toPx()
                    val barHalfH = (size.height * 0.17f).coerceIn(3.5.dp.toPx(), 5.5.dp.toPx())
                    if (size.width > barInset * 4f) {
                        val barColor = accentColor.copy(alpha = 0.85f)
                        val barStroke = 2.dp.toPx()
                        drawLine(
                            color = barColor,
                            start = Offset(barInset, cy - barHalfH),
                            end = Offset(barInset, cy + barHalfH),
                            strokeWidth = barStroke,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = barColor,
                            start = Offset(size.width - barInset, cy - barHalfH),
                            end = Offset(size.width - barInset, cy + barHalfH),
                            strokeWidth = barStroke,
                            cap = StrokeCap.Round
                        )
                    }
                }
                .border(
                    width = 1.15.dp,
                    color = accentColor.copy(alpha = 0.76f),
                    shape = CircleShape
                )
        }

        PlayerControlsTheme.TACTILE_MATTE -> {
            // 6. Tactile Matte: Carbon-matte #0B0B0E capsule with machined outer bezel & concentric inner accent ring
            val fillAlpha = resolveHudPillGlassAlpha(0.96f, glassStyle, minLegibleAlpha = 0.80f)
            Modifier
                .clip(CircleShape)
                .background(Color(0xFF0B0B0E).copy(alpha = fillAlpha))
                .background(
                    Brush.verticalGradient(
                        0.00f to Color(0x18FFFFFF),
                        0.55f to Color.Transparent,
                        1.00f to Color.Transparent
                    )
                )
                .then(if (glassSheen != null) Modifier.background(glassSheen) else Modifier)
                .drawBehind {
                    val innerInset = 3.dp.toPx()
                    val innerW = (size.width - innerInset * 2f).coerceAtLeast(0f)
                    val innerH = (size.height - innerInset * 2f).coerceAtLeast(0f)
                    val innerCorner = (innerH / 2f).coerceAtLeast(4f)
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.82f),
                        topLeft = Offset(innerInset, innerInset),
                        size = Size(innerW, innerH),
                        cornerRadius = CornerRadius(innerCorner, innerCorner),
                        style = Stroke(width = 0.85.dp.toPx())
                    )
                }
                .border(
                    width = 1.35.dp,
                    color = if (isBackdropGlass) Color(0xFF3A3D4D) else Color(0xFF2C2E3A),
                    shape = CircleShape
                )
        }

        PlayerControlsTheme.DYNAMIC_ACCENT_GLOW -> {
            // 7. Dynamic Accent Glow: Clean dark interior with strictly capsule-clipped luminous inner rim glow
            // (zero Modifier.shadow / zero unclipped bleed -> zero rectangular clipping corners & zero position shift)
            val fillAlpha = resolveHudPillGlassAlpha(0.91f, glassStyle, minLegibleAlpha = 0.74f)
            Modifier
                .clip(CircleShape)
                .background(Color(0xFF11131B).copy(alpha = fillAlpha))
                .then(if (glassSheen != null) Modifier.background(glassSheen) else Modifier)
                .drawBehind {
                    val corner = size.height / 2f
                    // Edge-hugging luminous top/bottom accent wash (leaves center clean & dark)
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            0.00f to accentColor.copy(alpha = 0.24f),
                            0.28f to Color.Transparent,
                            0.72f to Color.Transparent,
                            1.00f to accentColor.copy(alpha = 0.20f),
                            startY = 0f,
                            endY = size.height
                        ),
                        cornerRadius = CornerRadius(corner, corner)
                    )
                    // Layered soft inner rim halo strictly inside the clipped capsule
                    val softBandStroke = 4.5.dp.toPx()
                    val softBandInset = softBandStroke * 0.5f
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.14f),
                        topLeft = Offset(softBandInset, softBandInset),
                        size = Size(
                            (size.width - softBandStroke).coerceAtLeast(0f),
                            (size.height - softBandStroke).coerceAtLeast(0f)
                        ),
                        cornerRadius = CornerRadius(
                            (corner - softBandInset).coerceAtLeast(2f),
                            (corner - softBandInset).coerceAtLeast(2f)
                        ),
                        style = Stroke(width = softBandStroke)
                    )
                    val innerRimStroke = 2.2.dp.toPx()
                    val innerRimInset = innerRimStroke * 0.5f
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.26f),
                        topLeft = Offset(innerRimInset, innerRimInset),
                        size = Size(
                            (size.width - innerRimStroke).coerceAtLeast(0f),
                            (size.height - innerRimStroke).coerceAtLeast(0f)
                        ),
                        cornerRadius = CornerRadius(
                            (corner - innerRimInset).coerceAtLeast(2f),
                            (corner - innerRimInset).coerceAtLeast(2f)
                        ),
                        style = Stroke(width = innerRimStroke)
                    )
                }
                .border(
                    width = 1.45.dp,
                    color = accentColor.copy(alpha = 0.92f),
                    shape = CircleShape
                )
        }

        PlayerControlsTheme.PURE_GLASS -> {
            // 8. Pure Glass: Curved optical-glass capsule with smoked translucent tint & directional specular rim
            val fillAlpha = resolveHudPillGlassAlpha(0.32f, glassStyle, minLegibleAlpha = 0.28f)
            Modifier
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = fillAlpha))
                .background(
                    Brush.linearGradient(
                        0.00f to Color.White.copy(alpha = 0.16f),
                        0.50f to Color.White.copy(alpha = 0.04f),
                        1.00f to Color.Transparent
                    )
                )
                .then(if (glassSheen != null) Modifier.background(glassSheen) else Modifier)
                .border(
                    width = 1.1.dp,
                    brush = Brush.linearGradient(
                        0.00f to Color.White.copy(alpha = 0.56f),
                        0.50f to Color.White.copy(alpha = 0.12f),
                        1.00f to Color.White.copy(alpha = 0.30f)
                    ),
                    shape = CircleShape
                )
        }

        PlayerControlsTheme.MATERIAL_EXPRESSIVE -> {
            // 9. Material Expressive: Borderless solid cinema-charcoal pill (zero hairline/blur/sheen)
            Modifier
                .clip(CircleShape)
                .background(M3eSoloButtonFill)
        }

        PlayerControlsTheme.ENDE -> {
            // 10. Ende: Twilight-slate capsule with antique-gold hairline rim
            val ende = com.example.ui.theme.DefaultEndeHudTokens
            Modifier
                .clip(CircleShape)
                .background(ende.capsuleFill)
                .border(ende.capsuleBorderWidth, ende.capsuleBorder, CircleShape)
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (contentSpacing > 0.dp) {
            Arrangement.spacedBy(contentSpacing)
        } else {
            Arrangement.Center
        },
        modifier = modifier
            .then(surfaceModifier)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        content = { content(tokens) }
    )
}

private val M3eSoloButtonFill = Color(0xFF1F2126).copy(alpha = 0.86f)
private val M3eSoloInactiveIcon = Color(0xFFF0F2F5)

@Composable
private fun RowScope.PortraitRightUtilitySlots(
    isM3e: Boolean,
    m3Tokens: M3eCinemaTokens?,
    isCustomizeMode: Boolean,
    effectiveHudSlots: Map<HudSlotPosition, QuickActionItem?>,
    selectedEmptySlot: HudSlotPosition?,
    hoveredHudSlot: HudSlotPosition?,
    activeDecoderBadge: String,
    playbackSpeed: Float,
    loopMode: LoopMode,
    isMuted: Boolean,
    buttonSize: Dp,
    onBoundsChanged: (HudSlotPosition, Rect) -> Unit,
    onExecuteItem: (QuickActionItem) -> Unit,
    onRemoveToRibbon: (HudSlotPosition) -> Unit,
    onSelectEmptySlot: (HudSlotPosition) -> Unit,
    onDragStartInRoot: (QuickActionItem, Offset) -> Unit,
    onDragMoveInRoot: (Offset) -> Unit,
    onDropAtRootPosition: (HudSlotPosition, Offset) -> Unit
) {
    val slotSpecs = listOf(
        HudSlotPosition.BOTTOM_RIGHT_SLOT_1 to (effectiveHudSlots[HudSlotPosition.BOTTOM_RIGHT_SLOT_1] ?: QuickActionItem.PIP_MODE),
        HudSlotPosition.BOTTOM_RIGHT_SLOT_2 to (effectiveHudSlots[HudSlotPosition.BOTTOM_RIGHT_SLOT_2] ?: QuickActionItem.SCREEN_ROTATION),
        HudSlotPosition.BOTTOM_RIGHT_SLOT_3 to (effectiveHudSlots[HudSlotPosition.BOTTOM_RIGHT_SLOT_3] ?: QuickActionItem.ASPECT_RATIO)
    )
    if (isM3e && !isCustomizeMode) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            slotSpecs.forEach { (slotPos, itemAssigned) ->
                val isUtilityLit = itemAssigned == QuickActionItem.SPEED &&
                    kotlin.math.abs(playbackSpeed - 1.0f) > 0.01f
                CustomizableHudSlotView(
                    slotPosition = slotPos,
                    assignedItem = itemAssigned,
                    isCustomizeMode = false,
                    isSelectedTargetSlot = selectedEmptySlot == slotPos,
                    isHoveredByDrag = hoveredHudSlot == slotPos,
                    insideM3eCapsule = false,
                    activeDecoderBadge = activeDecoderBadge,
                    playbackSpeed = playbackSpeed,
                    loopMode = loopMode,
                    isMuted = isMuted,
                    isHighlighted = isUtilityLit,
                    buttonSize = buttonSize,
                    iconSize = 20.dp,
                    onBoundsChanged = { rect -> onBoundsChanged(slotPos, rect) },
                    onExecuteItem = onExecuteItem,
                    onRemoveToRibbon = { onRemoveToRibbon(slotPos) },
                    onSelectEmptySlot = { onSelectEmptySlot(slotPos) }
                )
            }
        }
    } else {
        slotSpecs.forEach { (slotPos, itemAssigned) ->
            CustomizableHudSlotView(
                slotPosition = slotPos,
                assignedItem = itemAssigned,
                isCustomizeMode = isCustomizeMode,
                isSelectedTargetSlot = selectedEmptySlot == slotPos,
                isHoveredByDrag = hoveredHudSlot == slotPos,
                activeDecoderBadge = activeDecoderBadge,
                playbackSpeed = playbackSpeed,
                loopMode = loopMode,
                isMuted = isMuted,
                isHighlighted = false,
                buttonSize = buttonSize,
                iconSize = 22.dp,
                onBoundsChanged = { rect -> onBoundsChanged(slotPos, rect) },
                onExecuteItem = onExecuteItem,
                onRemoveToRibbon = { onRemoveToRibbon(slotPos) },
                onSelectEmptySlot = { onSelectEmptySlot(slotPos) },
                onDragStartInRoot = onDragStartInRoot,
                onDragMoveInRoot = onDragMoveInRoot,
                onDropAtRootPosition = { rootPoint -> onDropAtRootPosition(slotPos, rootPoint) }
            )
        }
    }
}

@Composable
private fun M3eTopBarIconButton(
    icon: ImageVector,
    contentDescription: String,
    accentColor: Color,
    m3PrimaryHint: Color = Color.Unspecified,
    interactionSource: MutableInteractionSource,
    scale: Float,
    iconSize: Dp,
    isLit: Boolean,
    insideCapsule: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    val m3 = remember(accentColor, m3PrimaryHint) { resolveM3eCinemaTokens(accentColor, m3PrimaryHint) }
    val cornerRadius by animateDpAsState(
        targetValue = if (isLit) 14.dp else 21.dp,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
        label = "m3eTopBarCorner"
    )
    val bgColor = if (isLit) m3.primaryContainer else M3eSoloButtonFill
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(42.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(cornerRadius))
            .background(bgColor)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = Color.White),
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isLit) m3.onPrimaryContainer else M3eSoloInactiveIcon,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun FloatingAbRepeatPill(
    visible: Boolean,
    abPointAMs: Long?,
    abPointBMs: Long?,
    isLandscape: Boolean,
    isM3e: Boolean,
    accentColor: Color,
    onSetPointA: () -> Unit,
    onSetPointB: () -> Unit,
    onClear: () -> Unit
) {
    AnimatedVisibility(visible = visible) {
        val isPointASet = abPointAMs != null
        val isPointBSet = abPointBMs != null
        val isAbPortrait = !isLandscape
        val m3Hint = LocalOnyxThemeState.current.m3Primary
        val m3Ab = remember(accentColor, m3Hint) { resolveM3eCinemaTokens(accentColor, m3Hint) }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isAbPortrait) 6.dp else 8.dp),
            modifier = Modifier
                .padding(top = 8.dp, start = 6.dp)
                .clip(CircleShape)
                .background(
                    when {
                        isM3e -> M3eSoloButtonFill
                        isAbPortrait -> Color(0xFF0E0E0E).copy(alpha = 0.88f)
                        else -> Color.Black.copy(alpha = 0.72f)
                    }
                )
                .then(
                    if (isM3e) Modifier
                    else Modifier.border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = if (isAbPortrait) 0.14f else 0.16f),
                        shape = CircleShape
                    )
                )
                .padding(
                    horizontal = if (isAbPortrait) 10.dp else 12.dp,
                    vertical = if (isAbPortrait) 5.dp else 6.dp
                )
        ) {
            Text(
                text = stringResource(R.string.player_ab_loop_prefix),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (isAbPortrait) 11.sp else 12.sp,
                color = if (isM3e) m3Ab.onSurface else Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                softWrap = false
            )
            AbPillActionChip(
                text = abPointAMs?.let { "A: ${formatDuration(it)}" } ?: stringResource(R.string.player_ab_set_a),
                isSet = isPointASet,
                isPortrait = isAbPortrait,
                isM3e = isM3e,
                m3 = m3Ab,
                isClear = false,
                onClick = onSetPointA
            )
            AbPillActionChip(
                text = abPointBMs?.let { "B: ${formatDuration(it)}" } ?: stringResource(R.string.player_ab_set_b),
                isSet = isPointBSet,
                isPortrait = isAbPortrait,
                isM3e = isM3e,
                m3 = m3Ab,
                isClear = false,
                onClick = onSetPointB
            )
            AbPillActionChip(
                text = stringResource(R.string.action_clear),
                isSet = false,
                isPortrait = isAbPortrait,
                isM3e = isM3e,
                m3 = m3Ab,
                isClear = true,
                onClick = onClear
            )
        }
    }
}

@Composable
private fun AbPillActionChip(
    text: String,
    isSet: Boolean,
    isPortrait: Boolean,
    isM3e: Boolean,
    m3: M3eCinemaTokens,
    isClear: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(
                when {
                    isM3e && isSet -> m3.primaryContainer
                    isM3e -> m3.surfaceContainerHighest
                    isSet -> Color.White
                    else -> Color.White.copy(alpha = 0.10f)
                }
            )
            .then(
                if (isM3e) {
                    Modifier
                } else {
                    Modifier.border(
                        width = 1.dp,
                        color = if (isSet) Color.White else Color.White.copy(alpha = 0.22f),
                        shape = CircleShape
                    )
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = if (isPortrait) 8.dp else 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            fontFamily = if (isClear) SpaceGroteskFontFamily else JetBrainsMonoFontFamily,
            fontWeight = if (isSet) FontWeight.Bold else FontWeight.Medium,
            fontSize = if (isPortrait) 10.5.sp else 11.sp,
            color = when {
                isM3e && isSet -> m3.onPrimaryContainer
                isM3e && isClear -> m3.onSurfaceVariant
                isM3e -> m3.onSurface
                isSet -> Color.Black
                else -> Color.White
            },
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Pure helper inspecting physical `DisplayCutout.boundingRects` against the two vertical bands
 * where landscape HUD controls live (Top: 0..34%, Bottom: 66..100%). Any cutout sitting strictly
 * inside the empty middle strip (e.g., center punch-hole or small teardrop) is ignored so both
 * sides expand symmetrically to 12.dp.
 */
internal fun resolveObstructedCutoutWidthsPx(
    boundingRects: List<android.graphics.Rect>,
    screenWidthPx: Int,
    screenHeightPx: Int
): Pair<Int, Int> {
    if (boundingRects.isEmpty() || screenWidthPx <= 0 || screenHeightPx <= 0) {
        return 0 to 0
    }
    val topBandBottom = screenHeightPx * 0.34f
    val bottomBandTop = screenHeightPx * 0.66f
    val leftEdgeThreshold = screenWidthPx / 4
    val rightEdgeThreshold = (screenWidthPx * 3) / 4
    var leftObstructedPx = 0
    var rightObstructedPx = 0
    for (rect in boundingRects) {
        if (rect.right <= rect.left || rect.bottom <= rect.top) {
            continue
        }
        if (rect.top >= topBandBottom && rect.bottom <= bottomBandTop) {
            continue
        }
        if (rect.left <= leftEdgeThreshold) {
            leftObstructedPx = maxOf(leftObstructedPx, rect.right.coerceAtLeast(0))
        }
        if (rect.right >= rightEdgeThreshold) {
            rightObstructedPx = maxOf(rightObstructedPx, (screenWidthPx - rect.left).coerceAtLeast(0))
        }
    }
    return leftObstructedPx to rightObstructedPx
}

/**
 * Pure helper computing side horizontal padding for landscape HUD controls when
 * `edgeAlignedLandscapeHud` is enabled, clearing obstructed display cutouts, waterfall edges,
 * and 3-button navigation bars on Android 7-16+.
 */
internal fun resolveEdgeAlignedHorizontalPadding(
    cutoutStart: Dp,
    cutoutEnd: Dp,
    waterfallStart: Dp,
    waterfallEnd: Dp,
    navBarStart: Dp,
    navBarEnd: Dp
): Pair<Dp, Dp> {
    val startEdgePad = maxOf(
        if (cutoutStart > 0.dp) cutoutStart + 4.dp else 0.dp,
        waterfallStart + 6.dp,
        navBarStart + 6.dp,
        12.dp
    )
    val endEdgePad = maxOf(
        if (cutoutEnd > 0.dp) cutoutEnd + 4.dp else 0.dp,
        waterfallEnd + 6.dp,
        navBarEnd + 6.dp,
        12.dp
    )
    return startEdgePad to endEdgePad
}

@Composable
private fun rememberEdgeAlignedLandscapePadding(enabled: Boolean): Pair<Dp, Dp> {
    if (!enabled) return 0.dp to 0.dp
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val view = LocalView.current
    // Read Compose configuration, cutout, waterfall, and navBar insets so this recomposes
    // immediately on orientation changes, window resizes, or inset updates.
    val config = LocalConfiguration.current
    val windowSize = LocalWindowInfo.current.containerSize
    val cutoutInsets = WindowInsets.displayCutout
    val waterfall = WindowInsets.waterfall
    val navBars = WindowInsets.navigationBars
    // Trigger Compose invalidation when cutout insets change (e.g., 90° <-> 270° rotation).
    val cutoutInsetStamp = with(density) {
        cutoutInsets.getLeft(this, layoutDirection) +
            cutoutInsets.getRight(this, layoutDirection) +
            cutoutInsets.getTop(this) +
            cutoutInsets.getBottom(this)
    }
    val rootView = view.rootView
    val screenWidthPx = rootView.width.takeIf { it > 0 }
        ?: view.width.takeIf { it > 0 }
        ?: windowSize.width.takeIf { it > 0 }
        ?: with(density) { config.screenWidthDp.dp.roundToPx() }
    val screenHeightPx = rootView.height.takeIf { it > 0 }
        ?: view.height.takeIf { it > 0 }
        ?: windowSize.height.takeIf { it > 0 }
        ?: with(density) { config.screenHeightDp.dp.roundToPx() }
    val boundingRects = remember(view, cutoutInsetStamp, config.orientation, screenWidthPx, screenHeightPx) {
        ViewCompat.getRootWindowInsets(view)?.displayCutout?.boundingRects.orEmpty()
    }
    val (leftObstructedPx, rightObstructedPx) = resolveObstructedCutoutWidthsPx(
        boundingRects = boundingRects,
        screenWidthPx = screenWidthPx,
        screenHeightPx = screenHeightPx
    )
    val (obstructedStartPx, obstructedEndPx) = if (layoutDirection == LayoutDirection.Ltr) {
        leftObstructedPx to rightObstructedPx
    } else {
        rightObstructedPx to leftObstructedPx
    }
    return with(density) {
        resolveEdgeAlignedHorizontalPadding(
            cutoutStart = obstructedStartPx.toDp(),
            cutoutEnd = obstructedEndPx.toDp(),
            waterfallStart = waterfall.getLeft(this, layoutDirection).toDp(),
            waterfallEnd = waterfall.getRight(this, layoutDirection).toDp(),
            navBarStart = navBars.getLeft(this, layoutDirection).toDp(),
            navBarEnd = navBars.getRight(this, layoutDirection).toDp()
        )
    }
}

@Composable
private fun LandscapeBottomControlsLayout(
    edgeAligned: Boolean,
    useCompactRowFallback: Boolean,
    startEdgePad: Dp,
    endEdgePad: Dp,
    leftContent: @Composable () -> Unit,
    centerContent: @Composable () -> Unit,
    rightContent: @Composable () -> Unit
) {
    if (edgeAligned && useCompactRowFallback) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = startEdgePad, end = endEdgePad),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            leftContent()
            centerContent()
            rightContent()
        }
    } else {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .then(if (edgeAligned) Modifier.padding(start = startEdgePad) else Modifier)
            ) {
                leftContent()
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.align(Alignment.Center)
            ) {
                centerContent()
            }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .then(if (edgeAligned) Modifier.padding(end = endEdgePad) else Modifier)
            ) {
                rightContent()
            }
        }
    }
}
