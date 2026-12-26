package com.example.ui.library

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.example.R
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.example.ui.components.OnyxFolderOverlayCheckbox
import com.example.ui.components.OnyxMotion
import com.example.ui.components.performSelectionToggleHaptic
import com.example.ui.components.rememberFolderSelectionProgress
import com.example.ui.components.rememberSelectionProgress
import com.example.ui.components.rememberUnselectedDimAlpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.data.OnyxThumbnailLoader
import com.example.model.AppBaseThemeMode
import com.example.model.AppUiTheme
import com.example.model.HudGlassStyle
import com.example.model.NocturneGlobalSettings
import com.example.model.VideoFolder
import com.example.model.VideoItem
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOnyxThemeState
import com.example.ui.theme.buildPureGlassDiagonalRimBrush
import com.example.ui.theme.buildPureGlassTopEdgeSheenBrush
import com.example.ui.theme.resolveM3eFolderPastelPair
import com.example.ui.theme.resolveSolidFallbackBorderColor
import com.example.ui.theme.resolveSolidFallbackSurfaceColor
import com.example.ui.theme.OnyxThemeState
import com.example.ui.theme.SpaceGroteskFontFamily
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dedicated 48x32 separately keyed cached blurred color-bleed bitmap strictly for the hidden
 * frosted pocket lip layer. Keyed under `"${thumbKey}_pocket_bleed"` so it never collides with
 * or downgrades any visible full-resolution thumbnail cache, and drawn with GPU bilinear
 * filtering ([FilterQuality.High]) with zero live RenderEffect / Modifier.blur() cost.
 */
internal object PocketColorBleedCache {
    private const val BLEED_W = 48
    private const val BLEED_H = 32
    private const val BLUR_RADIUS = 3
    private val cache = LruCache<String, ImageBitmap>(64)
    private val avgColorCache = LruCache<String, Int>(128)
    private val seedColorCache = LruCache<String, Int>(128)
    private val scratchBufA = ThreadLocal.withInitial { IntArray(BLEED_W * BLEED_H) }
    private val scratchBufB = ThreadLocal.withInitial { IntArray(BLEED_W * BLEED_H) }

    fun bleedKeyFor(thumbKey: String): String = "${thumbKey}_pocket_bleed"

    fun get(bleedKey: String): ImageBitmap? = synchronized(cache) { cache.get(bleedKey) }

    fun put(bleedKey: String, bitmap: ImageBitmap) {
        synchronized(cache) { cache.put(bleedKey, bitmap) }
    }

    fun getSeedColor(bleedKey: String): Color? {
        val packed = synchronized(seedColorCache) { seedColorCache.get(bleedKey) } ?: return null
        return Color(packed)
    }

    private fun findAnyCachedThumbInRam(video: VideoItem): ImageBitmap? {
        val sizes = arrayOf(
            320 to 180,
            360 to 240,
            320 to 240,
            260 to 180,
            240 to 160
        )
        for ((w, h) in sizes) {
            val key = OnyxThumbnailLoader.thumbKeyFor(video, w, h)
            val hit = OnyxThumbnailLoader.getFromRamCache(key, isVault = false)
            if (hit != null) return hit
        }
        return null
    }

    suspend fun warmForVideo(context: android.content.Context, video: VideoItem?) {
        if (video == null) return
        val thumbKey = OnyxThumbnailLoader.thumbKeyFor(video, 320, 180)
        val bleedKey = bleedKeyFor(thumbKey)
        val existingBleed = get(bleedKey)
        if (existingBleed != null) {
            if (getSeedColor(bleedKey) == null) {
                withContext(FrostedBlurCache.blurDispatcher) {
                    computeAndCacheSeedColor(bleedKey, existingBleed)
                }
            }
            return
        }
        val src = findAnyCachedThumbInRam(video)
            ?: OnyxThumbnailLoader.loadThumbnail(
                context = context,
                video = video,
                widthPx = 320,
                heightPx = 180,
                isVault = false
            ) ?: return
        val blurredBleed = withContext(FrostedBlurCache.blurDispatcher) {
            get(bleedKey)?.also { cached ->
                computeAndCacheSeedColor(bleedKey, cached)
            } ?: downsampleAndBlur(src)?.also {
                computeAndCacheAvgColor(bleedKey, it)
                computeAndCacheSeedColor(bleedKey, it)
            }
        }
        if (blurredBleed != null) {
            put(bleedKey, blurredBleed)
        }
    }

    /**
     * Zero-disk-I/O seed extraction strictly from an already-cached RAM thumbnail or bleed bitmap.
     */
    suspend fun warmSeedColorFromRam(video: VideoItem?): Color? {
        if (video == null) return null
        val thumbKey = OnyxThumbnailLoader.thumbKeyFor(video, 320, 180)
        val bleedKey = bleedKeyFor(thumbKey)
        getSeedColor(bleedKey)?.let { return it }
        get(bleedKey)?.let { cachedBleed ->
            return withContext(FrostedBlurCache.blurDispatcher) {
                computeAndCacheSeedColor(bleedKey, cachedBleed)
            }
        }
        val ramThumb = findAnyCachedThumbInRam(video) ?: return null
        return withContext(FrostedBlurCache.blurDispatcher) {
            val blurred = get(bleedKey) ?: downsampleAndBlur(ramThumb)?.also {
                put(bleedKey, it)
                computeAndCacheAvgColor(bleedKey, it)
            } ?: return@withContext null
            computeAndCacheSeedColor(bleedKey, blurred)
        }
    }

    fun downsampleAndBlur(source: ImageBitmap): ImageBitmap? {
        return runCatching {
            val rawSrc = source.asAndroidBitmap()
            if (rawSrc.isRecycled || rawSrc.width <= 0 || rawSrc.height <= 0) return null
            val safeSrc = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
                rawSrc.config == Bitmap.Config.HARDWARE
            ) {
                rawSrc.copy(Bitmap.Config.ARGB_8888, false) ?: return null
            } else {
                rawSrc
            }
            val scaled = Bitmap.createScaledBitmap(safeSrc, BLEED_W, BLEED_H, true)
            if (safeSrc !== rawSrc) safeSrc.recycle()
            val argb = if (scaled.config == Bitmap.Config.ARGB_8888) {
                scaled
            } else {
                scaled.copy(Bitmap.Config.ARGB_8888, false)
            }
            val bufA = scratchBufA.get() ?: IntArray(BLEED_W * BLEED_H)
            val bufB = scratchBufB.get() ?: IntArray(BLEED_W * BLEED_H)
            argb.getPixels(bufA, 0, BLEED_W, 0, 0, BLEED_W, BLEED_H)
            if (argb !== scaled) argb.recycle()
            if (scaled !== safeSrc && scaled !== rawSrc) scaled.recycle()

            boxBlurPass(bufA, bufB, BLEED_W, BLEED_H, BLUR_RADIUS, horizontal = true)
            boxBlurPass(bufB, bufA, BLEED_W, BLEED_H, BLUR_RADIUS, horizontal = false)
            boxBlurPass(bufA, bufB, BLEED_W, BLEED_H, BLUR_RADIUS, horizontal = true)
            boxBlurPass(bufB, bufA, BLEED_W, BLEED_H, BLUR_RADIUS, horizontal = false)

            val out = Bitmap.createBitmap(BLEED_W, BLEED_H, Bitmap.Config.ARGB_8888)
            out.setPixels(bufA, 0, BLEED_W, 0, 0, BLEED_W, BLEED_H)
            out.asImageBitmap()
        }.getOrNull()
    }

    private fun boxBlurPass(
        src: IntArray,
        dst: IntArray,
        width: Int,
        height: Int,
        radius: Int,
        horizontal: Boolean
    ) {
        val div = radius * 2 + 1
        if (horizontal) {
            for (y in 0 until height) {
                val row = y * width
                var aSum = 0
                var rSum = 0
                var gSum = 0
                var bSum = 0
                for (i in -radius..radius) {
                    val px = src[row + i.coerceIn(0, width - 1)]
                    aSum += (px ushr 24) and 0xFF
                    rSum += (px ushr 16) and 0xFF
                    gSum += (px ushr 8) and 0xFF
                    bSum += px and 0xFF
                }
                for (x in 0 until width) {
                    dst[row + x] =
                        ((aSum / div) shl 24) or
                            ((rSum / div) shl 16) or
                            ((gSum / div) shl 8) or
                            (bSum / div)
                    val outPx = src[row + (x - radius).coerceIn(0, width - 1)]
                    val inPx = src[row + (x + radius + 1).coerceIn(0, width - 1)]
                    aSum += ((inPx ushr 24) and 0xFF) - ((outPx ushr 24) and 0xFF)
                    rSum += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
                    gSum += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
                    bSum += (inPx and 0xFF) - (outPx and 0xFF)
                }
            }
        } else {
            for (x in 0 until width) {
                var aSum = 0
                var rSum = 0
                var gSum = 0
                var bSum = 0
                for (i in -radius..radius) {
                    val px = src[i.coerceIn(0, height - 1) * width + x]
                    aSum += (px ushr 24) and 0xFF
                    rSum += (px ushr 16) and 0xFF
                    gSum += (px ushr 8) and 0xFF
                    bSum += px and 0xFF
                }
                for (y in 0 until height) {
                    dst[y * width + x] =
                        ((aSum / div) shl 24) or
                            ((rSum / div) shl 16) or
                            ((gSum / div) shl 8) or
                            (bSum / div)
                    val outPx = src[(y - radius).coerceIn(0, height - 1) * width + x]
                    val inPx = src[(y + radius + 1).coerceIn(0, height - 1) * width + x]
                    aSum += ((inPx ushr 24) and 0xFF) - ((outPx ushr 24) and 0xFF)
                    rSum += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
                    gSum += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
                    bSum += (inPx and 0xFF) - (outPx and 0xFF)
                }
            }
        }
    }

    fun getAvgColor(bleedKey: String): Color? {
        val packed = synchronized(avgColorCache) { avgColorCache.get(bleedKey) } ?: return null
        return Color(packed)
    }

    fun computeAndCacheAvgColor(bleedKey: String, bleed: ImageBitmap): Color? {
        return runCatching {
            val bmp = bleed.asAndroidBitmap()
            if (bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return null
            var r = 0L
            var g = 0L
            var b = 0L
            var count = 0L
            for (y in 0 until bmp.height step 2) {
                for (x in 0 until bmp.width step 2) {
                    val px = bmp.getPixel(x, y)
                    r += android.graphics.Color.red(px)
                    g += android.graphics.Color.green(px)
                    b += android.graphics.Color.blue(px)
                    count++
                }
            }
            if (count == 0L) return null
            val packed = android.graphics.Color.rgb(
                (r / count).toInt().coerceIn(0, 255),
                (g / count).toInt().coerceIn(0, 255),
                (b / count).toInt().coerceIn(0, 255)
            )
            synchronized(avgColorCache) { avgColorCache.put(bleedKey, packed) }
            Color(packed)
        }.getOrNull()
    }

    /**
     * Chroma-weighted seed color extraction so vivid thumbnail accents (e.g., red logos, sunsets)
     * are not washed out to neutral grey by dark backgrounds, while pure B&W frames remain neutral.
     */
    fun computeAndCacheSeedColor(bleedKey: String, bleed: ImageBitmap): Color? {
        getSeedColor(bleedKey)?.let { return it }
        return runCatching {
            val bmp = bleed.asAndroidBitmap()
            if (bmp.isRecycled || bmp.width <= 0 || bmp.height <= 0) return null
            var wR = 0.0
            var wG = 0.0
            var wB = 0.0
            var totalW = 0.0
            var flatR = 0L
            var flatG = 0L
            var flatB = 0L
            var count = 0L
            for (y in 0 until bmp.height step 2) {
                for (x in 0 until bmp.width step 2) {
                    val px = bmp.getPixel(x, y)
                    val r = android.graphics.Color.red(px)
                    val g = android.graphics.Color.green(px)
                    val b = android.graphics.Color.blue(px)
                    flatR += r
                    flatG += g
                    flatB += b
                    count++
                    val maxC = maxOf(r, g, b)
                    val minC = minOf(r, g, b)
                    val chroma = maxC - minC
                    if (chroma >= 18) {
                        val lum = (maxC + minC) * 0.5
                        val midWeight = if (lum in 22.0..235.0) 1.0 else 0.45
                        val w = (chroma / 255.0) * (chroma / 255.0) * midWeight
                        wR += r * w
                        wG += g * w
                        wB += b * w
                        totalW += w
                    }
                }
            }
            if (count == 0L) return null
            val packed = if (totalW > 0.08) {
                android.graphics.Color.rgb(
                    (wR / totalW).toInt().coerceIn(0, 255),
                    (wG / totalW).toInt().coerceIn(0, 255),
                    (wB / totalW).toInt().coerceIn(0, 255)
                )
            } else {
                android.graphics.Color.rgb(
                    (flatR / count).toInt().coerceIn(0, 255),
                    (flatG / count).toInt().coerceIn(0, 255),
                    (flatB / count).toInt().coerceIn(0, 255)
                )
            }
            synchronized(seedColorCache) { seedColorCache.put(bleedKey, packed) }
            Color(packed)
        }.getOrNull()
    }
}

/**
 * Reactive thumbnail seed color lookup for Material 3 Expressive adaptive pastel tinting.
 * Immediately checks [PocketColorBleedCache] and already-loaded RAM thumbnails across all folder
 * sizes with zero disk I/O during scroll. Only when [allowDiskWarmIfMissing] is true (used strictly
 * for the single Resume FAB) will it trigger a one-time background thumbnail load if uncached.
 */
@Composable
internal fun rememberCachedThumbnailSeedColor(
    video: VideoItem?,
    enabled: Boolean,
    allowDiskWarmIfMissing: Boolean = false
): Color? {
    if (!enabled || video == null) return null
    val context = LocalContext.current
    val thumbKey = remember(
        video.uriString,
        video.path,
        video.sizeBytes,
        video.dateModifiedSec
    ) {
        OnyxThumbnailLoader.thumbKeyFor(video, 320, 180)
    }
    val bleedKey = remember(thumbKey) {
        PocketColorBleedCache.bleedKeyFor(thumbKey)
    }
    var seedColor by remember(bleedKey) {
        mutableStateOf(
            PocketColorBleedCache.getSeedColor(bleedKey)
                ?: PocketColorBleedCache.get(bleedKey)?.let { cachedBleed ->
                    PocketColorBleedCache.computeAndCacheSeedColor(bleedKey, cachedBleed)
                }
        )
    }
    LaunchedEffect(bleedKey, enabled, allowDiskWarmIfMissing) {
        if (seedColor != null) return@LaunchedEffect
        PocketColorBleedCache.getSeedColor(bleedKey)?.let {
            seedColor = it
            return@LaunchedEffect
        }
        val fromRam = PocketColorBleedCache.warmSeedColorFromRam(video)
        if (fromRam != null) {
            seedColor = fromRam
            return@LaunchedEffect
        }
        if (allowDiskWarmIfMissing) {
            PocketColorBleedCache.warmForVideo(context, video)
            seedColor = PocketColorBleedCache.getSeedColor(bleedKey)
                ?: PocketColorBleedCache.get(bleedKey)?.let { cachedBleed ->
                    PocketColorBleedCache.computeAndCacheSeedColor(bleedKey, cachedBleed)
                }
        } else {
            // Wait briefly for the card's own thumbnail loader to populate RAM, then sample from RAM only.
            kotlinx.coroutines.delay(240L)
            seedColor = PocketColorBleedCache.getSeedColor(bleedKey)
                ?: PocketColorBleedCache.warmSeedColorFromRam(video)
        }
    }
    return seedColor
}

internal fun pureGlassBleedAlpha(onyxTheme: OnyxThemeState): Float {
    if (onyxTheme.appUiTheme != AppUiTheme.PURE_GLASS) return 1f
    val isLight = onyxTheme.isLightTheme
    return when (onyxTheme.glassStyle) {
        HudGlassStyle.PURE_GLASS -> if (isLight) 0.24f else 0.22f
        HudGlassStyle.CRYSTAL_CLEAR_GLASS -> if (isLight) 0.22f else 0.20f
        HudGlassStyle.SIMPLE_LIQUID_GLASS -> if (isLight) 0.30f else 0.28f
        HudGlassStyle.SUSPENDED_LIQUID_GLASS -> if (isLight) 0.36f else 0.34f
        HudGlassStyle.ULTRA_TRANSPARENT -> if (isLight) 0.42f else 0.38f
        HudGlassStyle.LIGHT_BLUR -> if (isLight) 0.54f else 0.50f
        HudGlassStyle.OBSIDIAN_ACRYLIC -> if (isLight) 0.62f else 0.58f
        HudGlassStyle.DEEP_OBSIDIAN -> if (isLight) 0.54f else 0.60f
        HudGlassStyle.MATERIAL_TONAL -> 1.0f
        HudGlassStyle.STRAHL_GLASS -> if (isLight) 0.84f else 0.78f
    }
}

internal fun pureGlassFrostedVeilBrush(onyxTheme: OnyxThemeState): Brush {
    val isLight = onyxTheme.isLightTheme
    val isAmoled = onyxTheme.baseThemeMode == AppBaseThemeMode.AMOLED
    if (onyxTheme.appUiTheme != AppUiTheme.PURE_GLASS) {
        return when {
            isLight -> Brush.verticalGradient(
                0.00f to Color(0xFFFFFFFF).copy(alpha = 0.48f),
                0.55f to Color(0xFFFFFFFF).copy(alpha = 0.52f),
                1.00f to Color(0xFFFFFFFF).copy(alpha = 0.56f)
            )
            isAmoled -> Brush.verticalGradient(
                0.00f to Color(0xFF080A0F).copy(alpha = 0.44f),
                0.55f to Color(0xFF080A0F).copy(alpha = 0.48f),
                1.00f to Color(0xFF080A0F).copy(alpha = 0.52f)
            )
            else -> Brush.verticalGradient(
                0.00f to Color(0xFF0C1018).copy(alpha = 0.42f),
                0.55f to Color(0xFF0C1018).copy(alpha = 0.46f),
                1.00f to Color(0xFF0C1018).copy(alpha = 0.50f)
            )
        }
    }

    val tintBase: Color
    val topAlpha: Float
    val midAlpha: Float
    val bottomAlpha: Float
    when (onyxTheme.glassStyle) {
        HudGlassStyle.PURE_GLASS -> {
            tintBase = if (isLight) Color(0xFFFFFFFF) else if (isAmoled) Color(0xFF070A10) else Color(0xFF0B111C)
            topAlpha = if (isLight) 0.16f else 0.08f
            midAlpha = if (isLight) 0.24f else 0.14f
            bottomAlpha = if (isLight) 0.48f else 0.44f
        }
        HudGlassStyle.CRYSTAL_CLEAR_GLASS -> {
            tintBase = if (isLight) Color(0xFFF3F8FF) else Color(0xFF08101C)
            topAlpha = if (isLight) 0.14f else 0.07f
            midAlpha = if (isLight) 0.22f else 0.12f
            bottomAlpha = if (isLight) 0.46f else 0.42f
        }
        HudGlassStyle.SIMPLE_LIQUID_GLASS -> {
            tintBase = if (isLight) Color(0xFFFFFFFF) else Color(0xFF0A101A)
            topAlpha = if (isLight) 0.24f else 0.16f
            midAlpha = if (isLight) 0.34f else 0.24f
            bottomAlpha = if (isLight) 0.54f else 0.50f
        }
        HudGlassStyle.SUSPENDED_LIQUID_GLASS -> {
            tintBase = if (isLight) Color(0xFFF7FAFF) else Color(0xFF0D1420)
            topAlpha = if (isLight) 0.32f else 0.22f
            midAlpha = if (isLight) 0.40f else 0.30f
            bottomAlpha = if (isLight) 0.60f else 0.54f
        }
        HudGlassStyle.ULTRA_TRANSPARENT -> {
            tintBase = if (isLight) Color(0xFFEEF2F8) else Color(0xFF0F141E)
            topAlpha = if (isLight) 0.40f else 0.32f
            midAlpha = if (isLight) 0.48f else 0.38f
            bottomAlpha = if (isLight) 0.62f else 0.56f
        }
        HudGlassStyle.LIGHT_BLUR -> {
            tintBase = if (isLight) Color(0xFFF6F9FF) else Color(0xFF101624)
            topAlpha = if (isLight) 0.52f else 0.44f
            midAlpha = if (isLight) 0.58f else 0.50f
            bottomAlpha = if (isLight) 0.72f else 0.64f
        }
        HudGlassStyle.OBSIDIAN_ACRYLIC -> {
            tintBase = if (isLight) Color(0xFFF3F6FB) else Color(0xFF0A0D14)
            topAlpha = if (isLight) 0.62f else 0.56f
            midAlpha = if (isLight) 0.68f else 0.62f
            bottomAlpha = if (isLight) 0.78f else 0.74f
        }
        HudGlassStyle.DEEP_OBSIDIAN -> {
            tintBase = if (isLight) Color(0xFFCBD4E2) else Color(0xFF090C11)
            topAlpha = if (isLight) 0.46f else 0.58f
            midAlpha = if (isLight) 0.56f else 0.64f
            bottomAlpha = if (isLight) 0.68f else 0.76f
        }
        HudGlassStyle.MATERIAL_TONAL -> {
            tintBase = onyxTheme.m3SurfaceContainerHigh
            topAlpha = 1f
            midAlpha = 1f
            bottomAlpha = 1f
        }
        HudGlassStyle.STRAHL_GLASS -> {
            tintBase = if (isLight) Color(0xFFFAF7F0) else Color(0xFF1B202E)
            topAlpha = if (isLight) 0.76f else 0.70f
            midAlpha = if (isLight) 0.84f else 0.78f
            bottomAlpha = if (isLight) 0.90f else 0.86f
        }
    }
    return Brush.verticalGradient(
        0.00f to tintBase.copy(alpha = topAlpha),
        0.52f to tintBase.copy(alpha = midAlpha),
        1.00f to tintBase.copy(alpha = bottomAlpha)
    )
}

internal fun pureGlassDirectionalRimBrush(onyxTheme: OnyxThemeState): Brush {
    if (onyxTheme.appUiTheme == AppUiTheme.PURE_GLASS) {
        return buildPureGlassDiagonalRimBrush(
            isLight = onyxTheme.isLightTheme,
            glow = onyxTheme.borderGlowIntensity,
            accent = onyxTheme.accentColor
        )
    }
    val isLight = onyxTheme.isLightTheme
    val glow = onyxTheme.borderGlowIntensity.coerceIn(0f, 1f)
    val extraGlow = ((glow - 0.35f).coerceAtLeast(0f) / 0.65f).coerceIn(0f, 1f)
    val accent = onyxTheme.accentColor
    val rimScale = (0.72f + glow * 0.56f).coerceIn(0.65f, 1.18f)

    val neutralTopLeft = if (isLight) {
        Color.White.copy(alpha = (0.90f * rimScale).coerceIn(0.65f, 0.98f))
    } else {
        Color.White.copy(alpha = (0.60f * rimScale).coerceIn(0.42f, 0.82f))
    }
    val neutralMid = if (isLight) {
        Color.White.copy(alpha = (0.35f * rimScale).coerceIn(0.20f, 0.55f))
    } else {
        Color.White.copy(alpha = (0.14f * rimScale).coerceIn(0.08f, 0.28f))
    }
    val neutralBottomRight = if (isLight) {
        Color.White.copy(alpha = (0.70f * rimScale).coerceIn(0.48f, 0.88f))
    } else {
        Color.White.copy(alpha = (0.36f * rimScale).coerceIn(0.22f, 0.56f))
    }

    val topLeft = if (glow <= 0.36f) {
        neutralTopLeft
    } else {
        lerp(
            neutralTopLeft,
            accent.copy(alpha = neutralTopLeft.alpha),
            (extraGlow * 0.28f).coerceIn(0f, 0.32f)
        )
    }
    val mid = if (glow <= 0.36f) {
        neutralMid
    } else {
        lerp(
            neutralMid,
            accent.copy(alpha = (neutralMid.alpha + extraGlow * 0.14f).coerceIn(0f, 0.45f)),
            (extraGlow * 0.34f).coerceIn(0f, 0.38f)
        )
    }
    val bottomRight = if (glow <= 0.36f) {
        neutralBottomRight
    } else {
        lerp(
            neutralBottomRight,
            accent.copy(alpha = (neutralBottomRight.alpha + extraGlow * 0.18f).coerceIn(0f, 0.65f)),
            (extraGlow * 0.38f).coerceIn(0f, 0.42f)
        )
    }

    return Brush.linearGradient(
        0.00f to topLeft,
        0.48f to mid,
        1.00f to bottomRight
    )
}

internal fun pureGlassTopLipBrush(onyxTheme: OnyxThemeState): Brush {
    if (onyxTheme.appUiTheme == AppUiTheme.PURE_GLASS) {
        return buildPureGlassTopEdgeSheenBrush(
            isLight = onyxTheme.isLightTheme,
            glow = onyxTheme.borderGlowIntensity
        )
    }
    val isLight = onyxTheme.isLightTheme
    val glow = onyxTheme.borderGlowIntensity.coerceIn(0f, 1f)
    val rimScale = (0.72f + glow * 0.56f).coerceIn(0.65f, 1.18f)
    return if (isLight) {
        Brush.horizontalGradient(
            0.00f to Color.Transparent,
            0.14f to Color.White.copy(alpha = (0.78f * rimScale).coerceIn(0.55f, 0.96f)),
            0.50f to Color.White.copy(alpha = (0.92f * rimScale).coerceIn(0.70f, 1.00f)),
            0.86f to Color.White.copy(alpha = (0.78f * rimScale).coerceIn(0.55f, 0.96f)),
            1.00f to Color.Transparent
        )
    } else {
        Brush.horizontalGradient(
            0.00f to Color.Transparent,
            0.14f to Color.White.copy(alpha = (0.38f * rimScale).coerceIn(0.24f, 0.58f)),
            0.50f to Color.White.copy(alpha = (0.58f * rimScale).coerceIn(0.40f, 0.78f)),
            0.86f to Color.White.copy(alpha = (0.38f * rimScale).coerceIn(0.24f, 0.58f)),
            1.00f to Color.Transparent
        )
    }
}

/**
 * Pure Glass pre-blurred own-thumbnail bleed-through layer clipped strictly behind frosted
 * front pocket lips. Uses the separately keyed 48x32 [PocketColorBleedCache] bitmap rendered
 * with GPU bilinear filtering ([FilterQuality.High]) — zero live per-card `Modifier.blur()`
 * or `RenderEffect` cost during 120Hz–144Hz scrolling and zero change to visible thumbnails.
 */
@Composable
internal fun rememberPureGlassBleedBitmap(video: VideoItem?): ImageBitmap? {
    if (!LocalOnyxThemeState.current.enableFolderEffects) return null
    val context = LocalContext.current
    val thumbKey = remember(
        video?.uriString,
        video?.path,
        video?.sizeBytes,
        video?.dateModifiedSec
    ) {
        video?.let { OnyxThumbnailLoader.thumbKeyFor(it, 320, 180) }
    }
    val bleedKey = remember(thumbKey) {
        thumbKey?.let { PocketColorBleedCache.bleedKeyFor(it) }
    }
    val syncBleed = remember(bleedKey) {
        bleedKey?.let { PocketColorBleedCache.get(it) }
    }
    return if (syncBleed != null) {
        syncBleed
    } else {
        var loadedBleed by remember(bleedKey) { mutableStateOf<ImageBitmap?>(null) }
        if (video != null && thumbKey != null && bleedKey != null && loadedBleed == null) {
            LaunchedEffect(bleedKey) {
                val cachedBleed = PocketColorBleedCache.get(bleedKey)
                if (cachedBleed != null) {
                    loadedBleed = cachedBleed
                    return@LaunchedEffect
                }
                PocketColorBleedCache.warmForVideo(context = context, video = video)
                loadedBleed = PocketColorBleedCache.get(bleedKey)
            }
        }
        loadedBleed
    }
}

@Composable
internal fun PureGlassBlurredThumbnailLayer(
    video: VideoItem?,
    fallbackTint: Color,
    modifier: Modifier = Modifier,
    alpha: Float = 1f,
    drawOpaqueBacking: Boolean = true
) {
    val bleedBitmap = rememberPureGlassBleedBitmap(video)

    Box(
        modifier = if (drawOpaqueBacking) modifier.background(fallbackTint) else modifier
    ) {
        if (bleedBitmap != null) {
            Image(
                bitmap = bleedBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.High,
                alpha = alpha,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.14f
                        scaleY = 1.14f
                    }
            )
        }
    }
}

/**
 * Lightweight feathered thumbnail-derived ambient color wash for Pure Glass list rows.
 * Reuses [PocketColorBleedCache] without creating offscreen compositing buffers so 120Hz scrolling
 * stays completely flat and jank-free.
 */
@Composable
internal fun PureGlassRowAmbientWash(
    video: VideoItem?,
    isLight: Boolean,
    modifier: Modifier = Modifier
) {
    if (!LocalOnyxThemeState.current.enableFolderEffects) return
    val context = LocalContext.current
    val thumbKey = remember(
        video?.uriString,
        video?.path,
        video?.sizeBytes,
        video?.dateModifiedSec
    ) {
        video?.let { OnyxThumbnailLoader.thumbKeyFor(it, 320, 180) }
    }
    val bleedKey = remember(thumbKey) {
        thumbKey?.let { PocketColorBleedCache.bleedKeyFor(it) }
    }
    var avgColor by remember(bleedKey) {
        mutableStateOf<Color?>(bleedKey?.let { PocketColorBleedCache.getAvgColor(it) })
    }
    if (video != null && thumbKey != null && bleedKey != null && avgColor == null) {
        LaunchedEffect(bleedKey) {
            PocketColorBleedCache.getAvgColor(bleedKey)?.let {
                avgColor = it
                return@LaunchedEffect
            }
            val cachedBleed = PocketColorBleedCache.get(bleedKey)
            val resolvedColor = if (cachedBleed != null) {
                withContext(FrostedBlurCache.blurDispatcher) {
                    PocketColorBleedCache.computeAndCacheAvgColor(bleedKey, cachedBleed)
                }
            } else {
                val src = OnyxThumbnailLoader.getFromRamCache(thumbKey, isVault = false)
                    ?: OnyxThumbnailLoader.loadThumbnail(
                        context = context,
                        video = video,
                        widthPx = 320,
                        heightPx = 180,
                        isVault = false
                    )
                if (src != null) {
                    withContext(FrostedBlurCache.blurDispatcher) {
                        val blurredBleed = PocketColorBleedCache.downsampleAndBlur(src)
                        if (blurredBleed != null) {
                            PocketColorBleedCache.put(bleedKey, blurredBleed)
                            PocketColorBleedCache.computeAndCacheAvgColor(bleedKey, blurredBleed)
                        } else null
                    }
                } else null
            }
            if (resolvedColor != null) {
                avgColor = resolvedColor
            }
        }
    }

    val tint = avgColor ?: return
    val peakAlpha = if (isLight) 0.14f else 0.19f
    val washBrush = remember(tint, peakAlpha) {
        Brush.horizontalGradient(
            0.00f to tint.copy(alpha = peakAlpha),
            0.42f to tint.copy(alpha = peakAlpha * 0.42f),
            0.78f to Color.Transparent,
            1.00f to Color.Transparent
        )
    }
    Box(modifier = modifier.background(washBrush))
}

private val FrostedPouchShape = RoundedCornerShape(20.dp)
private val FrostedThumbShape = RoundedCornerShape(12.dp)

// Matches unified Tabbed folder bottom corner radius (18.dp) so backplate and flap form one sleeve
private val TabbedFrontFlapShape = RoundedCornerShape(
    topStart = 12.dp,
    topEnd = 12.dp,
    bottomStart = 18.dp,
    bottomEnd = 18.dp
)
private val TabbedCardTopShape = RoundedCornerShape(
    topStart = 10.dp,
    topEnd = 10.dp,
    bottomStart = 4.dp,
    bottomEnd = 4.dp
)

// Smooth vertical alpha masks (BlendMode.DstIn) guarantee zero hard horizontal thumbnail cutoff
// anywhere inside the frosted glass pouch/flap — including 1-video folders and rotated side cards.
private val FrostedDeckFadeMaskBrush = Brush.verticalGradient(
    0.00f to Color.Black,
    0.56f to Color.Black,
    0.69f to Color.Black.copy(alpha = 0.50f),
    0.81f to Color.Black.copy(alpha = 0.14f),
    0.92f to Color.Transparent,
    1.00f to Color.Transparent
)

private val TabbedDeckFadeMaskBrush = Brush.verticalGradient(
    0.00f to Color.Black,
    0.49f to Color.Black,
    0.62f to Color.Black.copy(alpha = 0.54f),
    0.78f to Color.Black.copy(alpha = 0.16f),
    0.92f to Color.Transparent,
    1.00f to Color.Transparent
)

@Immutable
private data class FrostedPocketThemeSpec(
    val frostScrimBrush: Brush,
    val specularBorderBrush: Brush,
    val topLipHighlightBrush: Brush,
    val topLipRimBrush: Brush,
    val ambientFallbackBrush: Brush,
    val bleedAlpha: Float,
    val backplateFill: Color,
    val backplateBorderColor: Color,
    val pocketMouthShadowBrush: Brush,
    val titleColor: Color,
    val subtitleColor: Color,
    val cardRimHighlight: Color
)

private fun resolveFrostedPocketThemeSpec(onyxTheme: OnyxThemeState): FrostedPocketThemeSpec {
    val palette = onyxTheme.appThemePalette
    val isLight = onyxTheme.isLightTheme
    val isWireframe = palette.isWireframe
    val isAmoled = onyxTheme.baseThemeMode == AppBaseThemeMode.AMOLED
    val isPureGlass = onyxTheme.isPureGlassActive
    val accent = onyxTheme.accentColor

    if (onyxTheme.isMaterialExpressive) {
        val rim = onyxTheme.m3OutlineVariant.copy(alpha = 0.25f)
        val transparentBrush = Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Transparent)
        return FrostedPocketThemeSpec(
            frostScrimBrush = transparentBrush,
            specularBorderBrush = Brush.verticalGradient(0f to rim, 1f to rim),
            topLipHighlightBrush = transparentBrush,
            topLipRimBrush = transparentBrush,
            ambientFallbackBrush = transparentBrush,
            bleedAlpha = 0f,
            backplateFill = onyxTheme.m3SurfaceContainer,
            backplateBorderColor = rim,
            pocketMouthShadowBrush = transparentBrush,
            titleColor = onyxTheme.m3OnSurface,
            subtitleColor = onyxTheme.m3OnSurfaceVariant,
            cardRimHighlight = rim
        )
    }

    if (isPureGlass) {
        return if (isLight) {
            FrostedPocketThemeSpec(
                frostScrimBrush = pureGlassFrostedVeilBrush(onyxTheme),
                specularBorderBrush = pureGlassDirectionalRimBrush(onyxTheme),
                topLipHighlightBrush = pureGlassTopLipBrush(onyxTheme),
                topLipRimBrush = Brush.verticalGradient(
                    0.00f to Color.White.copy(alpha = 0.85f),
                    0.16f to Color.White.copy(alpha = 0.35f),
                    0.34f to Color.Transparent
                ),
                ambientFallbackBrush = Brush.verticalGradient(
                    0.00f to lerp(Color(0xFFF0F4FA), accent, 0.12f).copy(alpha = 0.45f),
                    0.70f to Color.Transparent
                ),
                bleedAlpha = 0.55f,
                backplateFill = Color(0xFFE7EDF6),
                backplateBorderColor = Color(0xFF1B2433).copy(alpha = 0.20f),
                pocketMouthShadowBrush = Brush.verticalGradient(
                    0.00f to Color.Transparent,
                    1.00f to Color.Black.copy(alpha = 0.10f)
                ),
                titleColor = Color(0xFF111318),
                subtitleColor = Color(0xFF475061),
                cardRimHighlight = Color.White.copy(alpha = 0.85f)
            )
        } else {
            val backTint = if (isAmoled) Color(0xFF0A0D12) else Color(0xFF111724)
            FrostedPocketThemeSpec(
                frostScrimBrush = pureGlassFrostedVeilBrush(onyxTheme),
                specularBorderBrush = pureGlassDirectionalRimBrush(onyxTheme),
                topLipHighlightBrush = pureGlassTopLipBrush(onyxTheme),
                topLipRimBrush = Brush.verticalGradient(
                    0.00f to Color.White.copy(alpha = if (isAmoled) 0.28f else 0.34f),
                    0.16f to Color.White.copy(alpha = 0.10f),
                    0.34f to Color.Transparent
                ),
                ambientFallbackBrush = Brush.verticalGradient(
                    0.00f to lerp(backTint, accent, 0.18f).copy(alpha = 0.48f),
                    0.70f to Color.Transparent
                ),
                bleedAlpha = 0.62f,
                backplateFill = backTint,
                backplateBorderColor = Color.White.copy(alpha = if (isAmoled) 0.18f else 0.22f),
                pocketMouthShadowBrush = Brush.verticalGradient(
                    0.00f to Color.Transparent,
                    1.00f to Color.Black.copy(alpha = 0.32f)
                ),
                titleColor = Color(0xFFF6F7FB),
                subtitleColor = Color(0xFFBFC7D6),
                cardRimHighlight = Color.White.copy(alpha = 0.36f)
            )
        }
    }

    return if (isLight) {
        val milkyBase = onyxTheme.modalSurfaceColor.copy(alpha = 1f)
        val warmNeutralBase = palette.badgeFill.copy(alpha = 1f)
        val ambientTint = palette.themeAmbientTint.copy(alpha = 1f)
        val tintFallback = lerp(milkyBase, lerp(ambientTint, accent, 0.25f), 0.16f)
        // Theme-cohesive backplate derived strictly from active theme tonal surface palette
        // (warm sandy on Warm Cream, soft rose on Blush/Dynamic Cinema, sage/sky on Sage/Blue)
        val cohesiveBackplate = if (isWireframe) {
            Color(0xFFF3F4F7)
        } else {
            lerp(warmNeutralBase, ambientTint, 0.26f)
        }
        val cohesiveBorder = if (isWireframe) {
            onyxTheme.primaryTextColor.copy(alpha = 0.34f)
        } else {
            lerp(palette.dockBorderColor.copy(alpha = 1f), onyxTheme.primaryTextColor, 0.12f)
                .copy(alpha = 0.85f)
        }
        val shadowTint = lerp(Color(0xFF141210), ambientTint, 0.18f)

        FrostedPocketThemeSpec(
            frostScrimBrush = Brush.verticalGradient(
                0.00f to milkyBase.copy(alpha = 0.72f),
                0.38f to milkyBase.copy(alpha = 0.87f),
                0.76f to milkyBase.copy(alpha = 0.94f),
                1.00f to milkyBase.copy(alpha = 0.96f)
            ),
            specularBorderBrush = Brush.verticalGradient(
                0.00f to Color.White.copy(alpha = 0.94f),
                0.36f to Color.White.copy(alpha = 0.52f),
                1.00f to cohesiveBorder.copy(alpha = 0.75f)
            ),
            topLipHighlightBrush = Brush.horizontalGradient(
                0.00f to Color.Transparent,
                0.14f to Color.White.copy(alpha = 0.84f),
                0.50f to Color.White.copy(alpha = 0.98f),
                0.86f to Color.White.copy(alpha = 0.84f),
                1.00f to Color.Transparent
            ),
            topLipRimBrush = Brush.verticalGradient(
                0.00f to Color.White.copy(alpha = 0.96f),
                0.14f to Color.White.copy(alpha = 0.65f),
                0.32f to Color.Transparent
            ),
            ambientFallbackBrush = Brush.verticalGradient(
                0.00f to tintFallback.copy(alpha = 0.30f),
                0.58f to Color.Transparent
            ),
            bleedAlpha = 0.30f,
            backplateFill = cohesiveBackplate,
            backplateBorderColor = cohesiveBorder,
            pocketMouthShadowBrush = Brush.verticalGradient(
                0.00f to Color.Transparent,
                1.00f to shadowTint.copy(alpha = 0.12f)
            ),
            titleColor = onyxTheme.primaryTextColor,
            subtitleColor = onyxTheme.secondaryTextColor,
            cardRimHighlight = Color.White.copy(alpha = 0.82f)
        )
    } else {
        val baseDark = when {
            isWireframe -> Color(0xFF0E1015)
            isAmoled -> Color(0xFF0B0D12)
            else -> lerp(palette.surfaceCard.copy(alpha = 1f), Color(0xFF090B10), 0.28f)
        }
        val ambientTint = palette.themeAmbientTint.copy(alpha = 1f)
        val tintFallback = lerp(baseDark, ambientTint, 0.34f)
        val cohesiveBackplate = when {
            isWireframe -> Color(0xFF14171E)
            isAmoled -> lerp(Color(0xFF171A22), ambientTint, 0.22f)
            else -> lerp(palette.surfaceElevated.copy(alpha = 1f), ambientTint, 0.22f)
                .let { lerp(it, Color.White, 0.045f) }
        }
        val cohesiveBorder = if (isWireframe) {
            Color.White.copy(alpha = 0.28f)
        } else {
            lerp(palette.dockBorderColor.copy(alpha = 1f), Color.White, 0.16f)
                .copy(alpha = 0.24f)
        }

        FrostedPocketThemeSpec(
            frostScrimBrush = Brush.verticalGradient(
                0.00f to baseDark.copy(alpha = 0.68f),
                0.40f to baseDark.copy(alpha = 0.84f),
                0.78f to baseDark.copy(alpha = 0.92f),
                1.00f to baseDark.copy(alpha = 0.95f)
            ),
            specularBorderBrush = Brush.verticalGradient(
                0.00f to Color.White.copy(alpha = if (isWireframe) 0.46f else 0.38f),
                0.38f to Color.White.copy(alpha = if (isWireframe) 0.22f else 0.16f),
                1.00f to Color.White.copy(alpha = if (isWireframe) 0.14f else 0.08f)
            ),
            topLipHighlightBrush = Brush.horizontalGradient(
                0.00f to Color.Transparent,
                0.14f to Color.White.copy(alpha = 0.40f),
                0.50f to Color.White.copy(alpha = if (isWireframe) 0.66f else 0.58f),
                0.86f to Color.White.copy(alpha = 0.40f),
                1.00f to Color.Transparent
            ),
            topLipRimBrush = Brush.verticalGradient(
                0.00f to Color.White.copy(alpha = if (isWireframe) 0.60f else 0.52f),
                0.14f to Color.White.copy(alpha = 0.22f),
                0.32f to Color.Transparent
            ),
            ambientFallbackBrush = Brush.verticalGradient(
                0.00f to tintFallback.copy(alpha = 0.38f),
                0.58f to Color.Transparent
            ),
            bleedAlpha = 0.36f,
            backplateFill = cohesiveBackplate,
            backplateBorderColor = cohesiveBorder,
            pocketMouthShadowBrush = Brush.verticalGradient(
                0.00f to Color.Transparent,
                1.00f to Color.Black.copy(alpha = 0.36f)
            ),
            titleColor = Color(0xFFF6F7FB),
            subtitleColor = Color(0xFFB4B9C6),
            cardRimHighlight = Color.White.copy(alpha = 0.40f)
        )
    }
}

/**
 * Custom smooth notched folder backplate with a sleek compact top-left tab (~38% width)
 * rising only ~12.dp above the right shoulder with a short organic S-curve transition
 * and exact 18.dp bottom corners matching the frosted front flap.
 */
@Composable
private fun rememberNotchedFolderBackplateShape(
    tabHeightDp: Float = 12f,
    topLeftCornerDp: Float = 10f,
    topRightCornerDp: Float = 12f,
    bottomCornerDp: Float = 18f
): GenericShape {
    val density = LocalDensity.current
    return remember(density, tabHeightDp, topLeftCornerDp, topRightCornerDp, bottomCornerDp) {
        GenericShape { size, _ ->
            val w = size.width
            val h = size.height
            val tabH = with(density) { tabHeightDp.dp.toPx() }.coerceAtMost(h * 0.16f)
            val rLeft = with(density) { topLeftCornerDp.dp.toPx() }.coerceAtMost(tabH)
            val rRight = with(density) { topRightCornerDp.dp.toPx() }.coerceAtMost(h * 0.16f)
            val rBot = with(density) { bottomCornerDp.dp.toPx() }.coerceAtMost(h * 0.25f)
            val tabFlatEnd = w * 0.34f
            val shoulderEnd = w * 0.45f

            moveTo(0f, rLeft)
            // Rounded top-left tab corner
            arcTo(
                rect = Rect(0f, 0f, rLeft * 2f, rLeft * 2f),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false
            )
            // Flat top edge of tab
            lineTo(tabFlatEnd, 0f)
            // Short smooth organic S-curve shoulder into right upper edge
            cubicTo(
                x1 = tabFlatEnd + (shoulderEnd - tabFlatEnd) * 0.48f,
                y1 = 0f,
                x2 = tabFlatEnd + (shoulderEnd - tabFlatEnd) * 0.52f,
                y2 = tabH,
                x3 = shoulderEnd,
                y3 = tabH
            )
            // Right upper edge
            lineTo(w - rRight, tabH)
            // Top-right shoulder corner
            arcTo(
                rect = Rect(w - rRight * 2f, tabH, w, tabH + rRight * 2f),
                startAngleDegrees = 270f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false
            )
            // Right side down to bottom-right corner
            lineTo(w, h - rBot)
            arcTo(
                rect = Rect(w - rBot * 2f, h - rBot * 2f, w, h),
                startAngleDegrees = 0f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false
            )
            // Bottom edge to bottom-left corner
            lineTo(rBot, h)
            arcTo(
                rect = Rect(0f, h - rBot * 2f, rBot * 2f, h),
                startAngleDegrees = 90f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false
            )
            close()
        }
    }
}

/**
 * GPU-friendly translucent ambient color bleed concentrated near the top lip of a frosted pouch.
 * Stretches a cached 12x8 bitmap with bilinear filtering (FilterQuality.Low) instead of live blur.
 */
@Composable
private fun PocketAmbientColorBleedLayer(
    video: VideoItem?,
    spec: FrostedPocketThemeSpec,
    modifier: Modifier = Modifier
) {
    val folderEffectsEnabled = LocalOnyxThemeState.current.enableFolderEffects
    val context = LocalContext.current
    if (!folderEffectsEnabled) {
        Box(modifier = modifier.background(spec.frostScrimBrush))
        return
    }
    val thumbKey = remember(
        video?.uriString,
        video?.path,
        video?.sizeBytes,
        video?.dateModifiedSec
    ) {
        video?.let { OnyxThumbnailLoader.thumbKeyFor(it, 320, 180) }
    }
    val bleedKey = remember(thumbKey) {
        thumbKey?.let { PocketColorBleedCache.bleedKeyFor(it) }
    }
    val syncBleed = remember(bleedKey) {
        bleedKey?.let { PocketColorBleedCache.get(it) }
    }
    val bleedBitmap: ImageBitmap? = if (syncBleed != null) {
        syncBleed
    } else {
        var loadedBleed by remember(bleedKey) { mutableStateOf<ImageBitmap?>(null) }
        if (video != null && thumbKey != null && bleedKey != null && loadedBleed == null) {
            LaunchedEffect(bleedKey) {
                val cachedBleed = PocketColorBleedCache.get(bleedKey)
                if (cachedBleed != null) {
                    loadedBleed = cachedBleed
                    return@LaunchedEffect
                }
                val src = OnyxThumbnailLoader.getFromRamCache(thumbKey, isVault = false)
                    ?: OnyxThumbnailLoader.loadThumbnail(
                        context = context,
                        video = video,
                        widthPx = 320,
                        heightPx = 180,
                        isVault = false
                    )
                if (src != null) {
                    val blurredBleed = withContext(FrostedBlurCache.blurDispatcher) {
                        PocketColorBleedCache.downsampleAndBlur(src)
                    }
                    if (blurredBleed != null) {
                        PocketColorBleedCache.put(bleedKey, blurredBleed)
                        loadedBleed = blurredBleed
                    }
                }
            }
        }
        loadedBleed
    }

    Box(modifier = modifier.background(spec.ambientFallbackBrush)) {
        val bmp = bleedBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Low,
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.62f)
                    .align(Alignment.TopCenter)
                    .graphicsLayer { alpha = spec.bleedAlpha }
            )
        }
        // Smooth progressive vertical frost scrim guaranteeing sharp text legibility in lower half
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(spec.frostScrimBrush)
        )
    }
}

/**
 * 2-Column Translucent Glass Pouch (`Frosted` style under Glass Pockets).
 * Gently fanned thumbnails (~-7° / 0° / +7°) peek out behind a color-bleed frosted sleeve,
 * faded smoothly to 0f alpha so no hard horizontal thumbnail edge ever shows through.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FrostedPocketFolderCard(
    folder: VideoFolder,
    globalSettings: NocturneGlobalSettings,
    isSelected: Boolean,
    isPinned: Boolean,
    isMultiSelectMode: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?
) {
    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val deckSpec = remember(onyxTheme.isLightTheme, onyxTheme.baseThemeMode, onyxTheme.accentColor) {
        resolveFolderDeckVisualSpec(onyxTheme)
    }
    val frostSpec = remember(
        onyxTheme.appUiTheme,
        onyxTheme.glassStyle,
        onyxTheme.isLightTheme,
        onyxTheme.baseThemeMode,
        onyxTheme.accentColor,
        onyxTheme.modalSurfaceColor,
        onyxTheme.appThemePalette,
        onyxTheme.isPureGlassActive,
        onyxTheme.borderGlowIntensity
    ) {
        resolveFrostedPocketThemeSpec(onyxTheme)
    }
    val previewVideos = folder.previewVideos
    val frontVideo = previewVideos.firstOrNull()
    val secondVideo = if (folder.videoCount >= 2) previewVideos.getOrNull(1) else null
    val thirdVideo = if (folder.videoCount >= 3) previewVideos.getOrNull(2) else null

    val localizedCount = pluralStringResource(R.plurals.folder_video_count, folder.videoCount, folder.videoCount)
    val subtitleText = remember(
        localizedCount,
        folder.totalSizeBytes,
        globalSettings.showFolderVideoCount,
        globalSettings.showFolderTotalSize
    ) {
        formatFolderMetaSubtitle(
            folder = folder,
            showVideoCount = globalSettings.showFolderVideoCount,
            showTotalSize = globalSettings.showFolderTotalSize,
            compactUnits = false,
            localizedVideoCountLabel = localizedCount
        )
    }

    // Zero-recomposition GPU states read strictly inside graphicsLayer {} and drawWithContent {}
    val selectionProgressState = rememberFolderSelectionProgress(isSelected)
    val dimAlphaState = rememberUnselectedDimAlpha(isMultiSelectMode, isSelected)
    val latestIsSelected = rememberUpdatedState(isSelected)
    val isElevated by remember {
        derivedStateOf { latestIsSelected.value || selectionProgressState.value > 0.005f }
    }
    val interactionSource = remember { MutableInteractionSource() }
    val isFrostedPressed by interactionSource.collectIsPressedAsState()
    val isStrahlSheenEnabled = onyxTheme.glassStyle == HudGlassStyle.STRAHL_GLASS && onyxTheme.enableFolderEffects
    val strahlSheenProgress = rememberStrahlPressSheenProgress(
        isPressed = isFrostedPressed,
        enabled = isStrahlSheenEnabled
    )
    val accentColor = if (onyxTheme.isMaterialExpressive) onyxTheme.m3Primary else onyxTheme.accentColor
    val m3eEnabled = onyxTheme.isMaterialExpressive && onyxTheme.enableFolderEffects
    val m3eSeedColor = rememberCachedThumbnailSeedColor(
        video = frontVideo,
        enabled = m3eEnabled
    )
    val m3ePastels = remember(m3eSeedColor, onyxTheme, m3eEnabled, folder.bucketId, folder.name) {
        if (m3eEnabled) {
            resolveM3eFolderPastelPair(
                seedColor = m3eSeedColor,
                onyxTheme = onyxTheme,
                fallbackKey = folder.bucketId.ifBlank { folder.name }
            )
        } else null
    }
    val animatedM3eFront by androidx.compose.animation.animateColorAsState(
        targetValue = when {
            isSelected -> onyxTheme.m3SecondaryContainer
            m3ePastels != null -> m3ePastels.frontSurface
            onyxTheme.isLightTheme -> onyxTheme.m3SurfaceContainerLowest
            else -> onyxTheme.m3SurfaceContainerHigh
        },
        animationSpec = tween(260),
        label = "frostedPocketM3eFront"
    )
    val frostedSubtitleColor = when {
        onyxTheme.isMaterialExpressive && isSelected -> onyxTheme.m3OnSecondaryContainer.copy(alpha = 0.82f)
        m3ePastels != null -> m3ePastels.subtitleColor
        else -> frostSpec.subtitleColor
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(154.dp)
            .zIndex(if (isElevated) 20f else 0f)
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.ModulateAlpha
                clip = false
                val p = selectionProgressState.value
                val s = 1f + (OnyxMotion.SelectedFolderLiftScale - 1f) * p
                scaleX = s
                scaleY = s
                alpha = dimAlphaState.value
            }
            .combinedClickable(
                interactionSource = interactionSource,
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
            .testTag("folder_glass_pocket_${folder.bucketId}")
    ) {
        // Peeking fanned thumbnail deck (-7° left, 0° center, +7° right).
        // Bottom-only clipRect gives top/left/right infinite freedom with zero Offscreen layer clipping.
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(148.dp)
                .padding(start = 6.dp, end = 6.dp)
                .graphicsLayer { clip = false }
                .drawWithContent {
                    clipRect(
                        left = -500f,
                        top = -500f,
                        right = size.width + 500f,
                        bottom = size.height
                    ) {
                        this@drawWithContent.drawContent()
                    }
                }
        ) {
            PocketDeckSlotCard(
                video = thirdVideo,
                shape = FrostedThumbShape,
                spec = deckSpec,
                isFarBack = true,
                dimAlpha = 0.18f,
                modifier = Modifier
                    .fillMaxWidth(0.64f)
                    .height(112.dp)
                    .graphicsLayer {
                        clip = false
                        val p = selectionProgressState.value
                        translationX = (-17f - 12f * p).dp.toPx()
                        translationY = (18f - 28f * p).dp.toPx()
                        rotationZ = -7.0f - 12.0f * p
                    }
            )
            PocketDeckSlotCard(
                video = secondVideo,
                shape = FrostedThumbShape,
                spec = deckSpec,
                isFarBack = false,
                dimAlpha = 0.11f,
                modifier = Modifier
                    .fillMaxWidth(0.64f)
                    .height(112.dp)
                    .graphicsLayer {
                        clip = false
                        val p = selectionProgressState.value
                        translationX = (17f + 12f * p).dp.toPx()
                        translationY = (22f - 28f * p).dp.toPx()
                        rotationZ = 7.0f + 12.0f * p
                    }
            )
            PocketPrimaryFrontCard(
                video = frontVideo,
                shape = FrostedThumbShape,
                spec = deckSpec,
                isSelected = isSelected,
                accentColor = accentColor,
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .height(114.dp)
                    .graphicsLayer {
                        clip = false
                        val p = selectionProgressState.value
                        val s = 1f + 0.06f * p
                        scaleX = s
                        scaleY = s
                        translationY = (26f - 20f * p).dp.toPx()
                    }
            )
        }

        // Front translucent color-bleed frosted pouch covering lower ~57% (88.dp of 154.dp)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(88.dp)
                .clip(FrostedPouchShape)
                .border(1.dp, frostSpec.specularBorderBrush, FrostedPouchShape)
                .drawWithCache {
                    val cornerPx = 20.dp.toPx()
                    val stroke = Stroke(width = 1.8.dp.toPx())
                    val borderPath = Path().apply {
                        addRoundRect(
                            RoundRect(
                                left = 0f,
                                top = 0f,
                                right = size.width,
                                bottom = size.height,
                                cornerRadius = CornerRadius(cornerPx, cornerPx)
                            )
                        )
                    }
                    onDrawWithContent {
                        drawContent()
                        if (isStrahlSheenEnabled && strahlSheenProgress.value > 0.001f && strahlSheenProgress.value < 0.999f) {
                            drawStrahlDiagonalSheen(
                                progress = strahlSheenProgress.value,
                                isLight = onyxTheme.isLightTheme
                            )
                        }
                        val p = selectionProgressState.value
                        if (p > 0.001f) {
                            drawPath(borderPath, color = accentColor.copy(alpha = p), style = stroke)
                        }
                    }
                }
        ) {
            if (onyxTheme.isMaterialExpressive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(animatedM3eFront)
                )
            } else if (onyxTheme.isPureGlassActive) {
                val isPureGlassTheme = onyxTheme.appUiTheme == AppUiTheme.PURE_GLASS
                if (!onyxTheme.enableBackdropBlur) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(resolveSolidFallbackSurfaceColor(onyxTheme, isElevated = true))
                    )
                } else {
                    PureGlassBlurredThumbnailLayer(
                        video = frontVideo,
                        fallbackTint = if (onyxTheme.isLightTheme) Color(0xFFEEF3FA) else Color(0xFF0B0E14),
                        alpha = pureGlassBleedAlpha(onyxTheme),
                        drawOpaqueBacking = !isPureGlassTheme,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(frostSpec.frostScrimBrush)
                    )
                }
            } else {
                PocketAmbientColorBleedLayer(
                    video = frontVideo,
                    spec = frostSpec,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Crisp luminous top-edge specular lip highlight
            if (!onyxTheme.isMaterialExpressive && onyxTheme.enableFolderEffects && onyxTheme.enableBackdropBlur) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(1.1.dp)
                        .background(frostSpec.topLipHighlightBrush)
                )
            }

            // Title & metadata anchored cleanly in lower half of the pouch
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 13.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = folder.name,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        color = frostSpec.titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isPinned) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Icon(
                            imageVector = OnyxPinTopIcon,
                            contentDescription = stringResource(R.string.cd_pinned),
                            tint = frostedSubtitleColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitleText.ifEmpty { "Folder" },
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = frostedSubtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Compact top-right NEW / LAST badges cleanly clear of title and pouch text
        FolderOverlayStatusBadges(
            folder = folder,
            globalSettings = globalSettings,
            onDarkMedia = true,
            compact = true,
            extraCompact = false,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 6.dp, end = 6.dp)
        )

        OnyxFolderOverlayCheckbox(
            visible = isMultiSelectMode,
            isSelected = isSelected,
            contentDescription = stringResource(R.string.cd_select_folder),
            accentColor = accentColor,
            compact = false,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 6.dp, start = 6.dp)
        )
    }
}

// ============================================================================
// TABBED INTERLOCKING S-CURVE FROSTED FOLDER (Dedicated Helpers + Composable)
// ============================================================================

/**
 * Shared silky pre-blurred 32x32 thumbnail cache used by `Folio` and `Sleeve`.
 * Derived strictly in memory from already-decoded thumbnail bitmaps (never opens or decodes
 * video files on its own). Runs a fast 2-pass separable box blur (radius = 4) once off the main
 * thread (~4 KB, <0.15 ms) and caches the resulting blurred ImageBitmap in LruCache so scrolling
 * renders at 60–144Hz on Android 7–15 with zero live RenderEffect / Modifier.blur() cost.
 */
internal object FrostedBlurCache {
    private const val BLUR_SIZE = 32
    private const val BLUR_RADIUS = 4
    private val cache = LruCache<String, ImageBitmap>(64)

    @OptIn(ExperimentalCoroutinesApi::class)
    val blurDispatcher = Dispatchers.Default.limitedParallelism(2)

    private val scratchBufA = ThreadLocal.withInitial { IntArray(BLUR_SIZE * BLUR_SIZE) }
    private val scratchBufB = ThreadLocal.withInitial { IntArray(BLUR_SIZE * BLUR_SIZE) }

    fun blurKeyFor(video: VideoItem): String =
        "${video.uriString}|${video.sizeBytes}|${video.dateModifiedSec}"

    fun getFromMemorySync(key: String): ImageBitmap? = synchronized(cache) { cache.get(key) }

    fun get(key: String): ImageBitmap? = getFromMemorySync(key)

    fun put(key: String, bitmap: ImageBitmap) {
        synchronized(cache) { cache.put(key, bitmap) }
    }

    fun blurDownsample(source: ImageBitmap): ImageBitmap? {
        return runCatching {
            val rawSrc = source.asAndroidBitmap()
            if (rawSrc.isRecycled || rawSrc.width <= 0 || rawSrc.height <= 0) return null
            val safeSrc = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
                rawSrc.config == Bitmap.Config.HARDWARE
            ) {
                rawSrc.copy(Bitmap.Config.ARGB_8888, false) ?: return null
            } else {
                rawSrc
            }
            val scaled = Bitmap.createScaledBitmap(safeSrc, BLUR_SIZE, BLUR_SIZE, true)
            if (safeSrc !== rawSrc) safeSrc.recycle()
            val argb = if (scaled.config == Bitmap.Config.ARGB_8888) {
                scaled
            } else {
                scaled.copy(Bitmap.Config.ARGB_8888, false)
            }
            val bufA = scratchBufA.get() ?: IntArray(BLUR_SIZE * BLUR_SIZE)
            val bufB = scratchBufB.get() ?: IntArray(BLUR_SIZE * BLUR_SIZE)
            argb.getPixels(bufA, 0, BLUR_SIZE, 0, 0, BLUR_SIZE, BLUR_SIZE)
            if (argb !== scaled) argb.recycle()
            if (scaled !== safeSrc && scaled !== rawSrc) scaled.recycle()

            // Two-pass separable box blur produces a smooth Gaussian-like creamy diffusion
            boxBlurPass(bufA, bufB, BLUR_SIZE, BLUR_SIZE, BLUR_RADIUS, horizontal = true)
            boxBlurPass(bufB, bufA, BLUR_SIZE, BLUR_SIZE, BLUR_RADIUS, horizontal = false)
            boxBlurPass(bufA, bufB, BLUR_SIZE, BLUR_SIZE, BLUR_RADIUS, horizontal = true)
            boxBlurPass(bufB, bufA, BLUR_SIZE, BLUR_SIZE, BLUR_RADIUS, horizontal = false)

            val out = Bitmap.createBitmap(BLUR_SIZE, BLUR_SIZE, Bitmap.Config.ARGB_8888)
            out.setPixels(bufA, 0, BLUR_SIZE, 0, 0, BLUR_SIZE, BLUR_SIZE)
            out.asImageBitmap()
        }.getOrNull()
    }

    private fun boxBlurPass(
        src: IntArray,
        dst: IntArray,
        width: Int,
        height: Int,
        radius: Int,
        horizontal: Boolean
    ) {
        val div = radius * 2 + 1
        if (horizontal) {
            for (y in 0 until height) {
                val row = y * width
                var aSum = 0
                var rSum = 0
                var gSum = 0
                var bSum = 0
                for (i in -radius..radius) {
                    val px = src[row + i.coerceIn(0, width - 1)]
                    aSum += (px ushr 24) and 0xFF
                    rSum += (px ushr 16) and 0xFF
                    gSum += (px ushr 8) and 0xFF
                    bSum += px and 0xFF
                }
                for (x in 0 until width) {
                    dst[row + x] =
                        ((aSum / div) shl 24) or
                            ((rSum / div) shl 16) or
                            ((gSum / div) shl 8) or
                            (bSum / div)
                    val outPx = src[row + (x - radius).coerceIn(0, width - 1)]
                    val inPx = src[row + (x + radius + 1).coerceIn(0, width - 1)]
                    aSum += ((inPx ushr 24) and 0xFF) - ((outPx ushr 24) and 0xFF)
                    rSum += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
                    gSum += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
                    bSum += (inPx and 0xFF) - (outPx and 0xFF)
                }
            }
        } else {
            for (x in 0 until width) {
                var aSum = 0
                var rSum = 0
                var gSum = 0
                var bSum = 0
                for (i in -radius..radius) {
                    val px = src[i.coerceIn(0, height - 1) * width + x]
                    aSum += (px ushr 24) and 0xFF
                    rSum += (px ushr 16) and 0xFF
                    gSum += (px ushr 8) and 0xFF
                    bSum += px and 0xFF
                }
                for (y in 0 until height) {
                    dst[y * width + x] =
                        ((aSum / div) shl 24) or
                            ((rSum / div) shl 16) or
                            ((gSum / div) shl 8) or
                            (bSum / div)
                    val outPx = src[(y - radius).coerceIn(0, height - 1) * width + x]
                    val inPx = src[(y + radius + 1).coerceIn(0, height - 1) * width + x]
                    aSum += ((inPx ushr 24) and 0xFF) - ((outPx ushr 24) and 0xFF)
                    rSum += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
                    gSum += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
                    bSum += (inPx and 0xFF) - (outPx and 0xFF)
                }
            }
        }
    }
}

private val TabbedTuckedCardShape = RoundedCornerShape(
    topStart = 8.dp,
    topEnd = 8.dp,
    bottomStart = 3.dp,
    bottomEnd = 3.dp
)

@Immutable
private data class TabbedInterlockThemeSpec(
    val backBaseColor: Color,
    val backWashOverlay: Brush,
    val backRimColor: Color,
    val frontFrostScrim: Brush,
    val frontGlowFallback: Brush,
    val lipSpecularBrush: Brush,
    val innerLipFrostGlowColor: Color,
    val mouthInnerShadowColor: Color,
    val folderDropShadowColor: Color,
    val titleColor: Color,
    val subtitleColor: Color,
    val cardEdgeStrokeColor: Color,
    val cardBackEdgeStrokeColor: Color,
    val cardShadowColor: Color
)

private fun resolveTabbedInterlockThemeSpec(onyxTheme: OnyxThemeState): TabbedInterlockThemeSpec {
    val palette = onyxTheme.appThemePalette
    val isLight = onyxTheme.isLightTheme
    val isWireframe = palette.isWireframe
    val isAmoled = onyxTheme.baseThemeMode == AppBaseThemeMode.AMOLED
    val isPureGlass = onyxTheme.isPureGlassActive
    val accent = onyxTheme.accentColor

    if (isPureGlass) {
        return if (isLight) {
            TabbedInterlockThemeSpec(
                backBaseColor = Color(0xFFE7EDF6),
                backWashOverlay = Brush.verticalGradient(
                    0.00f to Color(0xFFF8FAFF).copy(alpha = 0.56f),
                    1.00f to Color(0xFFEBF0F8).copy(alpha = 0.64f)
                ),
                backRimColor = Color(0xFF1B2433).copy(alpha = 0.22f),
                frontFrostScrim = pureGlassFrostedVeilBrush(onyxTheme),
                frontGlowFallback = Brush.verticalGradient(
                    0.35f to lerp(Color(0xFFEEF3FA), accent, 0.14f).copy(alpha = 0.45f),
                    1.00f to Color.Transparent
                ),
                lipSpecularBrush = pureGlassTopLipBrush(onyxTheme),
                innerLipFrostGlowColor = Color.White.copy(alpha = 0.40f),
                mouthInnerShadowColor = Color.Black.copy(alpha = 0.08f),
                folderDropShadowColor = Color.Black.copy(alpha = 0.14f),
                titleColor = Color(0xFF111318),
                subtitleColor = Color(0xFF475061),
                cardEdgeStrokeColor = Color.White.copy(alpha = 0.88f),
                cardBackEdgeStrokeColor = Color.White.copy(alpha = 0.66f),
                cardShadowColor = Color.Black.copy(alpha = 0.18f)
            )
        } else {
            val baseDark = if (isAmoled) Color(0xFF0A0D12) else Color(0xFF111724)
            TabbedInterlockThemeSpec(
                backBaseColor = baseDark,
                backWashOverlay = Brush.verticalGradient(
                    0.00f to baseDark.copy(alpha = 0.52f),
                    1.00f to baseDark.copy(alpha = 0.62f)
                ),
                backRimColor = Color.White.copy(alpha = if (isAmoled) 0.18f else 0.24f),
                frontFrostScrim = pureGlassFrostedVeilBrush(onyxTheme),
                frontGlowFallback = Brush.verticalGradient(
                    0.35f to lerp(baseDark, accent, 0.18f).copy(alpha = 0.44f),
                    1.00f to Color.Transparent
                ),
                lipSpecularBrush = pureGlassTopLipBrush(onyxTheme),
                innerLipFrostGlowColor = Color.White.copy(alpha = 0.14f),
                mouthInnerShadowColor = Color.Black.copy(alpha = 0.26f),
                folderDropShadowColor = Color.Black.copy(alpha = 0.46f),
                titleColor = Color(0xFFF6F7FB),
                subtitleColor = Color(0xFFBFC7D6),
                cardEdgeStrokeColor = Color.White.copy(alpha = 0.46f),
                cardBackEdgeStrokeColor = Color.White.copy(alpha = 0.28f),
                cardShadowColor = Color.Black.copy(alpha = 0.42f)
            )
        }
    }

    return if (isLight) {
        val milkyBase = onyxTheme.modalSurfaceColor.copy(alpha = 1f)
        // Richer/deeper than screen background so the notched top-left tab stands out crisply on all light themes
        val richBackTint = if (isWireframe) {
            Color(0xFFE9ECF2)
        } else {
            lerp(
                lerp(palette.badgeFill.copy(alpha = 1f), palette.themeAmbientTint.copy(alpha = 1f), 0.36f),
                onyxTheme.primaryTextColor,
                0.06f
            )
        }
        val glowFallbackTint = lerp(milkyBase, lerp(palette.themeAmbientTint.copy(alpha = 1f), accent, 0.24f), 0.26f)
        val backRim = if (isWireframe) {
            onyxTheme.primaryTextColor.copy(alpha = 0.36f)
        } else {
            lerp(palette.dockBorderColor.copy(alpha = 1f), onyxTheme.primaryTextColor, 0.16f)
                .copy(alpha = 0.56f)
        }

        TabbedInterlockThemeSpec(
            backBaseColor = richBackTint,
            // ~58-66% theme-tinted tonal overlay over the pre-blurred 48x48 bitmap
            backWashOverlay = Brush.verticalGradient(
                0.00f to richBackTint.copy(alpha = 0.58f),
                0.55f to richBackTint.copy(alpha = 0.62f),
                1.00f to richBackTint.copy(alpha = 0.66f)
            ),
            backRimColor = backRim,
            // Gradient stops aligned to actual S-curve lip (~0.375f): 46-50% luminous frost up top,
            // thickening smoothly to ~76% behind bottom-left dark text for razor-sharp readability.
            frontFrostScrim = Brush.verticalGradient(
                0.00f to milkyBase.copy(alpha = 0.44f),
                0.38f to milkyBase.copy(alpha = 0.46f),
                0.54f to milkyBase.copy(alpha = 0.52f),
                0.76f to milkyBase.copy(alpha = 0.68f),
                1.00f to milkyBase.copy(alpha = 0.76f)
            ),
            frontGlowFallback = Brush.verticalGradient(
                0.35f to glowFallbackTint.copy(alpha = 0.48f),
                0.75f to milkyBase.copy(alpha = 0.22f),
                1.00f to richBackTint.copy(alpha = 0.12f)
            ),
            lipSpecularBrush = Brush.horizontalGradient(
                0.00f to Color.White.copy(alpha = 0.62f),
                0.22f to Color.White.copy(alpha = 0.88f),
                0.52f to Color.White.copy(alpha = 0.94f),
                0.82f to Color.White.copy(alpha = 0.86f),
                1.00f to Color.White.copy(alpha = 0.58f)
            ),
            innerLipFrostGlowColor = Color.White.copy(alpha = 0.40f),
            mouthInnerShadowColor = Color.Black.copy(alpha = 0.08f),
            folderDropShadowColor = Color.Black.copy(alpha = 0.14f),
            titleColor = onyxTheme.primaryTextColor,
            subtitleColor = onyxTheme.secondaryTextColor,
            cardEdgeStrokeColor = Color.White.copy(alpha = 0.88f),
            cardBackEdgeStrokeColor = Color.White.copy(alpha = 0.66f),
            cardShadowColor = Color.Black.copy(alpha = 0.18f)
        )
    } else {
        val smokedBase = when {
            isWireframe -> Color(0xFF0E1015)
            isAmoled -> Color(0xFF0C0F16)
            else -> lerp(palette.surfaceCard.copy(alpha = 1f), Color(0xFF090B10), 0.24f)
        }
        // Distinctly elevated smoked charcoal backplate so folder edges never vanish on AMOLED / dark themes
        val richBackTint = when {
            isWireframe -> Color(0xFF1A1E28)
            isAmoled -> lerp(Color(0xFF1F232F), palette.themeAmbientTint.copy(alpha = 1f), 0.24f)
            else -> lerp(palette.surfaceElevated.copy(alpha = 1f), Color.White, 0.08f)
                .let { lerp(it, palette.themeAmbientTint.copy(alpha = 1f), 0.22f) }
        }
        val glowFallbackTint = lerp(smokedBase, palette.themeAmbientTint.copy(alpha = 1f), 0.44f)
        val backRim = Color.White.copy(alpha = if (isWireframe) 0.34f else 0.22f)

        TabbedInterlockThemeSpec(
            backBaseColor = richBackTint,
            // ~58-66% elevated smoked charcoal overlay over the pre-blurred 48x48 bitmap
            backWashOverlay = Brush.verticalGradient(
                0.00f to richBackTint.copy(alpha = 0.58f),
                0.55f to richBackTint.copy(alpha = 0.62f),
                1.00f to richBackTint.copy(alpha = 0.66f)
            ),
            backRimColor = backRim,
            // Gradient stops aligned to actual S-curve lip (~0.375f): 48-54% smoked acrylic up top,
            // thickening smoothly to ~80% behind crisp white bottom-left text.
            frontFrostScrim = Brush.verticalGradient(
                0.00f to smokedBase.copy(alpha = 0.46f),
                0.38f to smokedBase.copy(alpha = 0.48f),
                0.54f to smokedBase.copy(alpha = 0.54f),
                0.76f to smokedBase.copy(alpha = 0.72f),
                1.00f to smokedBase.copy(alpha = 0.80f)
            ),
            frontGlowFallback = Brush.verticalGradient(
                0.35f to glowFallbackTint.copy(alpha = 0.46f),
                0.75f to smokedBase.copy(alpha = 0.20f),
                1.00f to richBackTint.copy(alpha = 0.14f)
            ),
            lipSpecularBrush = Brush.horizontalGradient(
                0.00f to Color.White.copy(alpha = 0.20f),
                0.22f to Color.White.copy(alpha = 0.38f),
                0.52f to Color.White.copy(alpha = if (isWireframe) 0.48f else 0.42f),
                0.82f to Color.White.copy(alpha = 0.36f),
                1.00f to Color.White.copy(alpha = 0.18f)
            ),
            innerLipFrostGlowColor = Color.White.copy(alpha = 0.16f),
            mouthInnerShadowColor = Color.Black.copy(alpha = 0.26f),
            folderDropShadowColor = Color.Black.copy(alpha = 0.46f),
            titleColor = Color(0xFFF6F7FB),
            subtitleColor = Color(0xFFC2C7D4),
            cardEdgeStrokeColor = Color.White.copy(alpha = 0.46f),
            cardBackEdgeStrokeColor = Color.White.copy(alpha = 0.28f),
            cardShadowColor = Color.Black.copy(alpha = 0.42f)
        )
    }
}

private fun Path.buildTabbedBackTabPath(size: Size, density: Density) {
    val w = size.width
    val h = size.height
    val tabDrop = with(density) { 10.dp.toPx() }.coerceAtMost(h * 0.12f)
    val rLeft = with(density) { 14.dp.toPx() }.coerceAtMost(w * 0.16f)
    val rRight = with(density) { 14.dp.toPx() }.coerceAtMost(w * 0.16f)
    val rBot = with(density) { 16.dp.toPx() }.coerceAtMost(h * 0.25f)
    val tabFlatEnd = (w * 0.35f).coerceAtLeast(rLeft + 2f)
    val shoulderEnd = (w * 0.46f).coerceAtMost(w - rRight - 2f)

    moveTo(0f, rLeft)
    arcTo(
        rect = Rect(0f, 0f, rLeft * 2f, rLeft * 2f),
        startAngleDegrees = 180f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false
    )
    lineTo(tabFlatEnd, 0f)
    cubicTo(
        x1 = tabFlatEnd + (shoulderEnd - tabFlatEnd) * 0.48f,
        y1 = 0f,
        x2 = tabFlatEnd + (shoulderEnd - tabFlatEnd) * 0.52f,
        y2 = tabDrop,
        x3 = shoulderEnd,
        y3 = tabDrop
    )
    lineTo(w - rRight, tabDrop)
    arcTo(
        rect = Rect(w - rRight * 2f, tabDrop, w, tabDrop + rRight * 2f),
        startAngleDegrees = 270f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false
    )
    lineTo(w, h - rBot)
    arcTo(
        rect = Rect(w - rBot * 2f, h - rBot * 2f, w, h),
        startAngleDegrees = 0f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false
    )
    lineTo(rBot, h)
    arcTo(
        rect = Rect(0f, h - rBot * 2f, rBot * 2f, h),
        startAngleDegrees = 90f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false
    )
    close()
}

private fun Path.buildTabbedFrontFlapContour(
    size: Size,
    density: Density,
    lipOnly: Boolean
) {
    val w = size.width
    val h = size.height
    val leftY = h * 0.44f
    val rightY = h * 0.375f
    val rTop = with(density) { 10.dp.toPx() }.coerceAtMost(h * 0.14f)
    val rBot = with(density) { 16.dp.toPx() }.coerceAtMost(h * 0.25f)
    val curveStartX = (w * 0.37f).coerceAtLeast(rTop + 2f)
    val curveEndX = (w * 0.52f).coerceAtMost(w - rTop - 2f)

    moveTo(0f, leftY + rTop)
    // Top-left corner rising to lower left lip
    arcTo(
        rect = Rect(0f, leftY, rTop * 2f, leftY + rTop * 2f),
        startAngleDegrees = 180f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false
    )
    // Left lower lip flat run
    lineTo(curveStartX, leftY)
    // Sculpted upward cubic Bezier S-curve (~8-9.dp rise across 37%-52% width)
    cubicTo(
        x1 = curveStartX + (curveEndX - curveStartX) * 0.50f,
        y1 = leftY,
        x2 = curveStartX + (curveEndX - curveStartX) * 0.50f,
        y2 = rightY,
        x3 = curveEndX,
        y3 = rightY
    )
    // Raised right shoulder flat run
    lineTo(w - rTop, rightY)
    // Top-right rounded corner
    arcTo(
        rect = Rect(w - rTop * 2f, rightY, w, rightY + rTop * 2f),
        startAngleDegrees = 270f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false
    )

    if (!lipOnly) {
        lineTo(w, h - rBot)
        arcTo(
            rect = Rect(w - rBot * 2f, h - rBot * 2f, w, h),
            startAngleDegrees = 0f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )
        lineTo(rBot, h)
        arcTo(
            rect = Rect(0f, h - rBot * 2f, rBot * 2f, h),
            startAngleDegrees = 90f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )
        close()
    }
}

@Composable
private fun rememberTabbedBackTabShape(): GenericShape {
    val density = LocalDensity.current
    return remember(density) {
        GenericShape { size, _ -> buildTabbedBackTabPath(size, density) }
    }
}

@Composable
private fun rememberTabbedFrontFlapShape(): GenericShape {
    val density = LocalDensity.current
    return remember(density) {
        GenericShape { size, _ -> buildTabbedFrontFlapContour(size, density, lipOnly = false) }
    }
}

/**
 * Builds a ContentScale.Crop [ShaderBrush] backed by a cached [ImageShader] with a local
 * [android.graphics.Matrix] scaled strictly to [targetSize]. Allows `Folio` and `Sleeve`
 * to paint pre-blurred glass directly inside `drawPath(...)` with zero subtree clipping.
 */
internal fun createCroppedImageShaderBrush(
    bitmap: ImageBitmap,
    targetSize: Size,
    extraScale: Float = 1f
): ShaderBrush? {
    if (targetSize.width <= 0f || targetSize.height <= 0f) return null
    val bw = bitmap.width.toFloat()
    val bh = bitmap.height.toFloat()
    if (bw <= 0f || bh <= 0f) return null
    val shader = ImageShader(bitmap, TileMode.Clamp, TileMode.Clamp)
    val scale = maxOf(targetSize.width / bw, targetSize.height / bh) * extraScale
    val dx = (targetSize.width - bw * scale) * 0.5f
    val dy = (targetSize.height - bh * scale) * 0.5f
    val matrix = android.graphics.Matrix()
    matrix.setScale(scale, scale)
    matrix.postTranslate(dx, dy)
    shader.setLocalMatrix(matrix)
    return ShaderBrush(shader)
}

/**
 * Returns the cached 32x32 blurred [ImageBitmap] synchronously on frame 1 when available,
 * or derives it strictly in memory from [sourceBitmap] / RAM cache on a cache miss.
 * Never opens video files or triggers duplicate disk/MediaMetadataRetriever decoding.
 */
@Composable
internal fun rememberFrostedBlurredThumbnail(
    video: VideoItem?,
    sourceBitmap: ImageBitmap? = null,
    targetWidthPx: Int = 220,
    targetHeightPx: Int = 140
): ImageBitmap? {
    if (!LocalOnyxThemeState.current.enableFolderEffects) return null
    val blurKey = remember(
        video?.uriString,
        video?.sizeBytes,
        video?.dateModifiedSec
    ) {
        video?.let { FrostedBlurCache.blurKeyFor(it) }
    }
    val syncCached = remember(blurKey) {
        blurKey?.let { FrostedBlurCache.getFromMemorySync(it) }
    }
    if (syncCached != null) {
        return syncCached
    }

    var glowBitmap by remember(blurKey) { mutableStateOf<ImageBitmap?>(null) }

    if (video != null && blurKey != null && glowBitmap == null) {
        val thumbKey = remember(blurKey, targetWidthPx, targetHeightPx) {
            OnyxThumbnailLoader.thumbKeyFor(video, targetWidthPx, targetHeightPx)
        }
        val inMemorySource = sourceBitmap
            ?: remember(thumbKey) { OnyxThumbnailLoader.getFromRamCache(thumbKey, isVault = false) }
        if (inMemorySource != null) {
            LaunchedEffect(blurKey, inMemorySource) {
                val cached = FrostedBlurCache.getFromMemorySync(blurKey)
                if (cached != null) {
                    if (glowBitmap !== cached) glowBitmap = cached
                    return@LaunchedEffect
                }
                val blurred = withContext(FrostedBlurCache.blurDispatcher) {
                    FrostedBlurCache.blurDownsample(inMemorySource)
                }
                if (blurred != null) {
                    FrostedBlurCache.put(blurKey, blurred)
                    glowBitmap = blurred
                }
            }
        }
    }
    return glowBitmap
}

/**
 * Deferred blur holder that NEVER triggers host-card recomposition or `drawWithCache` invalidation
 * when a cold blur completes. Callers read [Pair.first].value strictly inside `onDrawBehind { ... }`
 * and pass [Pair.second] directly to `VideoAsyncThumbnail(onBitmapReady = ...)`.
 */
@Composable
internal fun rememberDeferredFrostedBlur(
    video: VideoItem?,
    targetWidthPx: Int,
    targetHeightPx: Int,
    enabled: Boolean = true
): Pair<State<ImageBitmap?>, ((ImageBitmap) -> Unit)?> {
    val effectiveEnabled = enabled && LocalOnyxThemeState.current.enableFolderEffects
    val blurKey = remember(
        effectiveEnabled,
        video?.uriString,
        video?.sizeBytes,
        video?.dateModifiedSec
    ) {
        if (!effectiveEnabled) null else video?.let { FrostedBlurCache.blurKeyFor(it) }
    }
    val initialSyncGlow = remember(blurKey) {
        blurKey?.let { FrostedBlurCache.getFromMemorySync(it) }
    }
    val glowBitmapState = remember(blurKey) {
        mutableStateOf<ImageBitmap?>(initialSyncGlow)
    }
    val coroutineScope = rememberCoroutineScope()

    val onFrontBitmapReady: ((ImageBitmap) -> Unit)? = if (blurKey == null) {
        null
    } else {
        remember(blurKey, glowBitmapState, coroutineScope) {
            { bmp: ImageBitmap ->
                if (glowBitmapState.value == null) {
                    val cached = FrostedBlurCache.getFromMemorySync(blurKey)
                    if (cached != null) {
                        glowBitmapState.value = cached
                    } else {
                        coroutineScope.launch(FrostedBlurCache.blurDispatcher) {
                            val existing = FrostedBlurCache.getFromMemorySync(blurKey)
                            val resolved = existing ?: FrostedBlurCache.blurDownsample(bmp)?.also {
                                FrostedBlurCache.put(blurKey, it)
                            }
                            if (resolved != null) {
                                withContext(Dispatchers.Main.immediate) {
                                    if (glowBitmapState.value == null) {
                                        glowBitmapState.value = resolved
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Handle RAM-cache-hit front thumbnails where VideoAsyncThumbnail skips onBitmapReady.
    // Check plain val `initialSyncGlow` (never read glowBitmapState.value during composition).
    if (blurKey != null && video != null && initialSyncGlow == null) {
        val thumbKey = remember(blurKey, targetWidthPx, targetHeightPx) {
            OnyxThumbnailLoader.thumbKeyFor(video, targetWidthPx, targetHeightPx)
        }
        val ramSource = remember(thumbKey) {
            OnyxThumbnailLoader.getFromRamCache(thumbKey, isVault = false)
        }
        if (ramSource != null) {
            LaunchedEffect(blurKey, ramSource) {
                if (glowBitmapState.value != null) return@LaunchedEffect
                val cached = FrostedBlurCache.getFromMemorySync(blurKey)
                if (cached != null) {
                    glowBitmapState.value = cached
                    return@LaunchedEffect
                }
                val blurred = withContext(FrostedBlurCache.blurDispatcher) {
                    FrostedBlurCache.blurDownsample(ramSource)
                }
                if (blurred != null) {
                    FrostedBlurCache.put(blurKey, blurred)
                    if (glowBitmapState.value == null) {
                        glowBitmapState.value = blurred
                    }
                }
            }
        }
    }

    return glowBitmapState to onFrontBitmapReady
}

@Composable
private fun TabbedStackedSheetCard(
    video: VideoItem?,
    deckSpec: FolderDeckVisualSpec,
    edgeStrokeColor: Color,
    isFarBack: Boolean,
    dimAlpha: Float,
    shadowElevationDp: Float = 0f,
    shadowColor: Color = Color.Transparent,
    isSelected: Boolean = false,
    accentColor: Color = Color.Unspecified,
    modifier: Modifier = Modifier
) {
    val borderColor = if (isSelected && accentColor != Color.Unspecified) {
        accentColor
    } else {
        edgeStrokeColor
    }
    val borderWidth = if (isSelected && accentColor != Color.Unspecified) 1.5.dp else 1.dp

    Box(
        modifier = modifier
            .clip(TabbedTuckedCardShape)
            .background(
                if (video != null) {
                    deckSpec.cardFallbackBg
                } else if (isFarBack) {
                    deckSpec.ghostFarFillColor
                } else {
                    deckSpec.ghostMidFillColor
                }
            )
    ) {
        if (video != null) {
            VideoAsyncThumbnail(
                video = video,
                targetWidthPx = 320,
                targetHeightPx = 180,
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        drawContent()
                        if (dimAlpha > 0f) {
                            drawRect(Color.Black.copy(alpha = dimAlpha))
                        }
                    }
            )
        }
        // Crisp 1.dp luminous edge stroke along rounded top and sides
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(borderWidth, borderColor, TabbedTuckedCardShape)
        )
    }
}

/**
 * 2-Column Compact Interlocking S-Curve Frosted Folder (`Tabbed` style under Glass Pockets).
 * Landscape proportions (`aspectRatio(1.20f)`), opposing curved back tab + sculpted S-curve
 * frosted front wall with silky pre-blurred 48x48 diffusion, higher-transparency scrim,
 * tight nearly full-width 3-card stack clipped cleanly at the S-curve lip, crisp 1.25.dp
 * curved specular rim + 3.dp inner frost glow, and ultra-compact notch badges.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TabbedPocketFolderCard(
    folder: VideoFolder,
    globalSettings: NocturneGlobalSettings,
    isSelected: Boolean,
    isPinned: Boolean,
    isMultiSelectMode: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?
) {
    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val deckSpec = remember(onyxTheme.isLightTheme, onyxTheme.baseThemeMode, onyxTheme.accentColor) {
        resolveFolderDeckVisualSpec(onyxTheme)
    }
    val tabSpec = remember(
        onyxTheme.appUiTheme,
        onyxTheme.glassStyle,
        onyxTheme.isLightTheme,
        onyxTheme.baseThemeMode,
        onyxTheme.accentColor,
        onyxTheme.modalSurfaceColor,
        onyxTheme.appThemePalette,
        onyxTheme.isPureGlassActive,
        onyxTheme.borderGlowIntensity
    ) {
        resolveTabbedInterlockThemeSpec(onyxTheme)
    }
    val backTabShape = rememberTabbedBackTabShape()
    val frontFlapShape = rememberTabbedFrontFlapShape()

    val previewVideos = folder.previewVideos
    val frontVideo = previewVideos.firstOrNull()
    val secondVideo = if (folder.videoCount >= 2) previewVideos.getOrNull(1) else null
    val thirdVideo = if (folder.videoCount >= 3) previewVideos.getOrNull(2) else null
    val glowBitmap = rememberFrostedBlurredThumbnail(frontVideo)

    val localizedCount = pluralStringResource(R.plurals.folder_video_count, folder.videoCount, folder.videoCount)
    val subtitleText = formatFolderMetaSubtitle(
        folder = folder,
        showVideoCount = globalSettings.showFolderVideoCount,
        showTotalSize = globalSettings.showFolderTotalSize,
        compactUnits = false,
        localizedVideoCountLabel = localizedCount
    )

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val folderEffectsEnabled = onyxTheme.enableFolderEffects
    val isStrahlSheenEnabled = onyxTheme.glassStyle == HudGlassStyle.STRAHL_GLASS && folderEffectsEnabled
    val strahlSheenProgress = rememberStrahlPressSheenProgress(
        isPressed = isPressed,
        enabled = isStrahlSheenEnabled
    )
    val pressScale by animateFloatAsState(
        targetValue = if (folderEffectsEnabled && isPressed) 0.975f else 1f,
        animationSpec = if (folderEffectsEnabled) spring(stiffness = 620f, dampingRatio = 0.72f) else snap(),
        label = "tabbed_pocket_scale"
    )
    val thumbLiftDp by animateDpAsState(
        targetValue = if (folderEffectsEnabled && isPressed) (-3).dp else 0.dp,
        animationSpec = if (folderEffectsEnabled) spring(stiffness = 620f, dampingRatio = 0.72f) else snap(),
        label = "tabbed_pocket_lift"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.20f)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = if (onLongClick != null) {
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                } else null
            )
            .testTag("folder_glass_pocket_${folder.bucketId}")
    ) {
        // Unified interlocking folder sleeve
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(backTabShape)
                .background(tabSpec.backBaseColor)
        ) {
            // Rich diffused frosted-ambient back wall reusing cached pre-blurred 48x48 bitmap
            if (glowBitmap != null) {
                Image(
                    bitmap = glowBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Medium,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tabSpec.backWashOverlay)
            )

            // Tight, nearly full-width 3-card stack clipped cleanly RIGHT AT the S-curve lip
            // so zero sharp un-blurred bottom edge ever bleeds behind the translucent front glass.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val cachedFlapCutPath = Path().apply {
                            buildTabbedFrontFlapContour(size, density, lipOnly = false)
                        }
                        onDrawWithContent {
                            clipPath(path = cachedFlapCutPath, clipOp = ClipOp.Difference) {
                                this@onDrawWithContent.drawContent()
                            }
                        }
                    }
            ) {
                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(top = 15.dp, start = 6.dp, end = 6.dp)
                        .graphicsLayer { translationY = thumbLiftDp.toPx() }
                ) {
                    // Back card: 2.dp narrower per side than middle, 4.dp vertical step
                    TabbedStackedSheetCard(
                        video = thirdVideo,
                        deckSpec = deckSpec,
                        edgeStrokeColor = tabSpec.cardBackEdgeStrokeColor,
                        isFarBack = true,
                        dimAlpha = 0.22f,
                        modifier = Modifier
                            .padding(start = 4.dp, end = 4.dp)
                            .fillMaxWidth()
                            .fillMaxHeight(0.44f)
                    )
                    // Middle card: 2.dp narrower per side than front, 4.dp vertical step
                    TabbedStackedSheetCard(
                        video = secondVideo,
                        deckSpec = deckSpec,
                        edgeStrokeColor = tabSpec.cardBackEdgeStrokeColor,
                        isFarBack = false,
                        dimAlpha = 0.12f,
                        modifier = Modifier
                            .padding(top = 4.dp, start = 2.dp, end = 2.dp)
                            .fillMaxWidth()
                            .fillMaxHeight(0.44f)
                    )
                    // Front card: 6.dp folder horizontal inset
                    TabbedStackedSheetCard(
                        video = frontVideo,
                        deckSpec = deckSpec,
                        edgeStrokeColor = tabSpec.cardEdgeStrokeColor,
                        isFarBack = false,
                        dimAlpha = 0f,
                        isSelected = isSelected,
                        accentColor = onyxTheme.accentColor,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .fillMaxWidth()
                            .fillMaxHeight(0.44f)
                    )
                }
            }

            // Faint inner shadow hugging strictly behind the sculpted S-curve mouth lip onto tucked cards
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val cachedLipPath = Path().apply {
                            buildTabbedFrontFlapContour(size, density, lipOnly = true)
                        }
                        val lipShadowStroke = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                        onDrawBehind {
                            drawPath(
                                path = cachedLipPath,
                                color = tabSpec.mouthInnerShadowColor,
                                style = lipShadowStroke
                            )
                        }
                    }
            )

            // Silky translucent S-curve frosted glass front wall (pre-blurred 48x48 + higher-transparency scrim)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(frontFlapShape)
                    .drawWithContent {
                        drawContent()
                        if (isStrahlSheenEnabled && strahlSheenProgress.value > 0.001f && strahlSheenProgress.value < 0.999f) {
                            drawStrahlDiagonalSheen(
                                progress = strahlSheenProgress.value,
                                isLight = onyxTheme.isLightTheme
                            )
                        }
                    }
            ) {
                if (onyxTheme.isPureGlassActive) {
                    val isPureGlassTheme = onyxTheme.appUiTheme == AppUiTheme.PURE_GLASS
                    if (!onyxTheme.enableBackdropBlur) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(resolveSolidFallbackSurfaceColor(onyxTheme, isElevated = true))
                        )
                    } else {
                        PureGlassBlurredThumbnailLayer(
                            video = frontVideo,
                            fallbackTint = if (onyxTheme.isLightTheme) Color(0xFFEEF3FA) else Color(0xFF0B0E14),
                            alpha = pureGlassBleedAlpha(onyxTheme),
                            drawOpaqueBacking = !isPureGlassTheme,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Luminous translucent frosted scrim (starts at S-curve lip ~0.375f, thickens only behind text)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(tabSpec.frontFrostScrim)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(tabSpec.frontGlowFallback)
                    )
                    if (glowBitmap != null) {
                        Image(
                            bitmap = glowBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            filterQuality = FilterQuality.Medium,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    // Luminous translucent frosted scrim (starts at S-curve lip ~0.375f, thickens only behind text)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(tabSpec.frontFrostScrim)
                    )
                }

                // Soft 3.dp inner frost glow just beneath the S-curve lip (upper half clipped away cleanly)
                if (onyxTheme.enableFolderEffects && onyxTheme.enableBackdropBlur) {
                    Spacer(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithCache {
                                val cachedLipPath = Path().apply {
                                    buildTabbedFrontFlapContour(size, density, lipOnly = true)
                                }
                                val innerGlowStroke = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                                onDrawBehind {
                                    drawPath(
                                        path = cachedLipPath,
                                        color = tabSpec.innerLipFrostGlowColor,
                                        style = innerGlowStroke
                                    )
                                }
                            }
                    )
                }

                // Compact bottom-left title & metadata anchored cleanly in lower-left corner
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(start = 12.dp, bottom = 11.dp, end = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = folder.name,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp,
                            color = tabSpec.titleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isPinned) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = OnyxPinTopIcon,
                                contentDescription = stringResource(R.string.cd_pinned),
                                tint = tabSpec.subtitleColor.copy(alpha = 0.85f),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitleText.ifEmpty { "Folder" },
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = tabSpec.subtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Refined 1.25.dp luminous specular highlight tracing strictly along the S-curve top lip
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val cachedLipPath = Path().apply {
                            buildTabbedFrontFlapContour(size, density, lipOnly = true)
                        }
                        val specularStroke = Stroke(width = 1.25.dp.toPx(), cap = StrokeCap.Round)
                        onDrawBehind {
                            drawPath(
                                path = cachedLipPath,
                                brush = tabSpec.lipSpecularBrush,
                                style = specularStroke
                            )
                        }
                    }
            )
        }

        // Delicate 0.75.dp contrasting outer rim (or 1.8.dp accent when selected) so tab & edges never vanish
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = if (isSelected) 1.8.dp else 0.75.dp,
                    color = if (isSelected) onyxTheme.accentColor else tabSpec.backRimColor,
                    shape = backTabShape
                )
        )

        // Ultra-compact theme-native NEW / LAST badges flush in the open top-right notch
        FolderOverlayStatusBadges(
            folder = folder,
            globalSettings = globalSettings,
            onDarkMedia = false,
            compact = true,
            extraCompact = true,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 0.dp, end = 5.dp)
        )

        if (isMultiSelectMode) {
            FolderSelectionCheckboxBadge(
                isSelected = isSelected,
                compact = false,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 2.dp, start = 4.dp)
            )
        }
    }
}

// ============================================================================
// SLEEVE SIDE-PEEK FROSTED SLIPCASE (`Sleeve` style under Glass Pockets)
// ============================================================================

private val SleevePeekCardShape = RoundedCornerShape(
    topStart = 4.dp,
    bottomStart = 4.dp,
    topEnd = 10.dp,
    bottomEnd = 10.dp
)

@Immutable
private data class SleeveThemeSpec(
    val frostBaseColor: Color,
    val frostGlowFallback: Brush,
    val frostScrim: Brush,
    val outerBorderColor: Color,
    val rightLipSpecularBrush: Brush,
    val rightInnerGlowBrush: Brush,
    val sleeveShadowColor: Color,
    val cardEdgeStrokeColor: Color,
    val cardBackEdgeStrokeColor: Color,
    val cardShadowColor: Color,
    val placeholderFillMid: Color,
    val placeholderFillFar: Color,
    val titleColor: Color,
    val subtitleColor: Color
)

private fun resolveSleeveThemeSpec(onyxTheme: OnyxThemeState): SleeveThemeSpec {
    val palette = onyxTheme.appThemePalette
    val isLight = onyxTheme.isLightTheme
    val isWireframe = palette.isWireframe
    val isAmoled = onyxTheme.baseThemeMode == AppBaseThemeMode.AMOLED
    val isPureGlass = onyxTheme.isPureGlassActive
    val accent = onyxTheme.accentColor

    if (isPureGlass) {
        return if (isLight) {
            SleeveThemeSpec(
                frostBaseColor = Color(0xFFEBF0F8),
                frostGlowFallback = Brush.horizontalGradient(
                    0.00f to Color(0xFFF8FAFF).copy(alpha = 0.72f),
                    1.00f to lerp(Color(0xFFEEF3FA), accent, 0.14f).copy(alpha = 0.45f)
                ),
                frostScrim = pureGlassFrostedVeilBrush(onyxTheme),
                outerBorderColor = Color(0xFF1B2433).copy(alpha = 0.20f),
                rightLipSpecularBrush = Brush.verticalGradient(
                    0.00f to Color.White.copy(alpha = 0.56f),
                    0.24f to Color.White.copy(alpha = 0.85f),
                    0.50f to Color.White.copy(alpha = 0.90f),
                    0.76f to Color.White.copy(alpha = 0.85f),
                    1.00f to Color.White.copy(alpha = 0.52f)
                ),
                rightInnerGlowBrush = Brush.horizontalGradient(
                    0.00f to Color.Transparent,
                    1.00f to Color.White.copy(alpha = 0.32f)
                ),
                sleeveShadowColor = Color.Black.copy(alpha = 0.14f),
                cardEdgeStrokeColor = Color.White.copy(alpha = 0.88f),
                cardBackEdgeStrokeColor = Color.White.copy(alpha = 0.64f),
                cardShadowColor = Color.Black.copy(alpha = 0.18f),
                placeholderFillMid = Color(0xFFDDE4EF),
                placeholderFillFar = Color(0xFFD2DAE7),
                titleColor = Color(0xFF111318),
                subtitleColor = Color(0xFF475061)
            )
        } else {
            val baseDark = if (isAmoled) Color(0xFF08090C) else Color(0xFF0D1017)
            SleeveThemeSpec(
                frostBaseColor = baseDark,
                frostGlowFallback = Brush.horizontalGradient(
                    0.00f to baseDark.copy(alpha = 0.66f),
                    1.00f to lerp(baseDark, accent, 0.18f).copy(alpha = 0.42f)
                ),
                frostScrim = pureGlassFrostedVeilBrush(onyxTheme),
                outerBorderColor = Color.White.copy(alpha = if (isAmoled) 0.20f else 0.24f),
                rightLipSpecularBrush = Brush.verticalGradient(
                    0.00f to Color.White.copy(alpha = 0.12f),
                    0.24f to Color.White.copy(alpha = if (isAmoled) 0.26f else 0.32f),
                    0.50f to Color.White.copy(alpha = if (isAmoled) 0.30f else 0.36f),
                    0.76f to Color.White.copy(alpha = if (isAmoled) 0.26f else 0.32f),
                    1.00f to Color.White.copy(alpha = 0.12f)
                ),
                rightInnerGlowBrush = Brush.horizontalGradient(
                    0.00f to Color.Transparent,
                    1.00f to Color.White.copy(alpha = 0.12f)
                ),
                sleeveShadowColor = Color.Black.copy(alpha = 0.46f),
                cardEdgeStrokeColor = Color.White.copy(alpha = 0.46f),
                cardBackEdgeStrokeColor = Color.White.copy(alpha = 0.28f),
                cardShadowColor = Color.Black.copy(alpha = 0.42f),
                placeholderFillMid = if (isAmoled) Color(0xFF141821) else Color(0xFF1B2231),
                placeholderFillFar = if (isAmoled) Color(0xFF0F1219) else Color(0xFF151B27),
                titleColor = Color(0xFFF6F7FB),
                subtitleColor = Color(0xFFBFC7D6)
            )
        }
    }

    return if (isLight) {
        val milkyBase = onyxTheme.modalSurfaceColor.copy(alpha = 1f)
        val ambientTint = palette.themeAmbientTint.copy(alpha = 1f)
        val glowTint = lerp(milkyBase, lerp(ambientTint, accent, 0.24f), 0.26f)
        val outerBorder = if (isWireframe) {
            onyxTheme.primaryTextColor.copy(alpha = 0.34f)
        } else {
            lerp(palette.dockBorderColor.copy(alpha = 1f), onyxTheme.primaryTextColor, 0.14f)
                .copy(alpha = 0.58f)
        }
        val neutralSlot = lerp(palette.badgeFill.copy(alpha = 1f), ambientTint, 0.30f)

        SleeveThemeSpec(
            frostBaseColor = milkyBase,
            frostGlowFallback = Brush.horizontalGradient(
                0.00f to milkyBase.copy(alpha = 0.90f),
                0.55f to glowTint.copy(alpha = 0.65f),
                1.00f to glowTint.copy(alpha = 0.45f)
            ),
            // Thicker frost (~82%) behind left text, clearing to ~58% near the right opening lip
            frostScrim = Brush.horizontalGradient(
                0.00f to milkyBase.copy(alpha = 0.82f),
                0.54f to milkyBase.copy(alpha = 0.78f),
                0.82f to milkyBase.copy(alpha = 0.66f),
                1.00f to milkyBase.copy(alpha = 0.58f)
            ),
            outerBorderColor = outerBorder,
            rightLipSpecularBrush = Brush.verticalGradient(
                0.00f to Color.White.copy(alpha = 0.56f),
                0.24f to Color.White.copy(alpha = 0.92f),
                0.50f to Color.White.copy(alpha = 0.96f),
                0.76f to Color.White.copy(alpha = 0.90f),
                1.00f to Color.White.copy(alpha = 0.52f)
            ),
            rightInnerGlowBrush = Brush.horizontalGradient(
                0.00f to Color.Transparent,
                1.00f to Color.White.copy(alpha = 0.34f)
            ),
            sleeveShadowColor = Color.Black.copy(alpha = 0.16f),
            cardEdgeStrokeColor = Color.White.copy(alpha = 0.88f),
            cardBackEdgeStrokeColor = Color.White.copy(alpha = 0.64f),
            cardShadowColor = Color.Black.copy(alpha = 0.20f),
            placeholderFillMid = lerp(neutralSlot, onyxTheme.primaryTextColor, 0.06f),
            placeholderFillFar = lerp(neutralSlot, onyxTheme.primaryTextColor, 0.12f),
            titleColor = onyxTheme.primaryTextColor,
            subtitleColor = onyxTheme.secondaryTextColor
        )
    } else {
        val smokedBase = when {
            isWireframe -> Color(0xFF0E1015)
            isAmoled -> Color(0xFF0D1017)
            else -> lerp(palette.surfaceCard.copy(alpha = 1f), Color(0xFF090B10), 0.22f)
        }
        val ambientTint = palette.themeAmbientTint.copy(alpha = 1f)
        val glowTint = lerp(smokedBase, ambientTint, 0.42f)
        val outerBorder = Color.White.copy(alpha = if (isWireframe) 0.34f else 0.22f)
        val neutralSlot = when {
            isWireframe -> Color(0xFF1A1E28)
            isAmoled -> lerp(Color(0xFF1C202B), ambientTint, 0.20f)
            else -> lerp(palette.surfaceElevated.copy(alpha = 1f), ambientTint, 0.22f)
        }

        SleeveThemeSpec(
            frostBaseColor = smokedBase,
            frostGlowFallback = Brush.horizontalGradient(
                0.00f to smokedBase.copy(alpha = 0.92f),
                0.55f to glowTint.copy(alpha = 0.62f),
                1.00f to glowTint.copy(alpha = 0.46f)
            ),
            // Thicker smoked frost (~84%) behind left text, clearing to ~60% near the right opening lip
            frostScrim = Brush.horizontalGradient(
                0.00f to smokedBase.copy(alpha = 0.84f),
                0.54f to smokedBase.copy(alpha = 0.80f),
                0.82f to smokedBase.copy(alpha = 0.68f),
                1.00f to smokedBase.copy(alpha = 0.60f)
            ),
            outerBorderColor = outerBorder,
            rightLipSpecularBrush = Brush.verticalGradient(
                0.00f to Color.White.copy(alpha = 0.18f),
                0.24f to Color.White.copy(alpha = if (isWireframe) 0.50f else 0.42f),
                0.50f to Color.White.copy(alpha = if (isWireframe) 0.58f else 0.48f),
                0.76f to Color.White.copy(alpha = if (isWireframe) 0.48f else 0.40f),
                1.00f to Color.White.copy(alpha = 0.16f)
            ),
            rightInnerGlowBrush = Brush.horizontalGradient(
                0.00f to Color.Transparent,
                1.00f to Color.White.copy(alpha = 0.14f)
            ),
            sleeveShadowColor = Color.Black.copy(alpha = 0.48f),
            cardEdgeStrokeColor = Color.White.copy(alpha = 0.46f),
            cardBackEdgeStrokeColor = Color.White.copy(alpha = 0.28f),
            cardShadowColor = Color.Black.copy(alpha = 0.42f),
            placeholderFillMid = lerp(neutralSlot, Color.White, 0.05f),
            placeholderFillFar = lerp(neutralSlot, Color.White, 0.01f),
            titleColor = Color(0xFFF6F7FB),
            subtitleColor = Color(0xFFC2C7D4)
        )
    }
}

@Composable
private fun SleevePeekThumbnailCard(
    video: VideoItem?,
    fallbackFill: Color,
    edgeStrokeColor: Color,
    dimAlpha: Float,
    targetWidthPx: Int,
    targetHeightPx: Int,
    isSelected: Boolean = false,
    accentColor: Color = Color.Unspecified,
    onBitmapReady: ((ImageBitmap) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val borderColor = if (isSelected && accentColor != Color.Unspecified) {
        accentColor
    } else {
        edgeStrokeColor
    }
    val borderWidth = if (isSelected && accentColor != Color.Unspecified) 1.5.dp else 1.dp
    val dimOverlayColor = remember(dimAlpha) { Color.Black.copy(alpha = dimAlpha) }

    Box(
        modifier = modifier
            .clip(SleevePeekCardShape)
            .background(fallbackFill)
    ) {
        if (video != null) {
            VideoAsyncThumbnail(
                video = video,
                targetWidthPx = targetWidthPx,
                targetHeightPx = targetHeightPx,
                animateFadeIn = false,
                onBitmapReady = onBitmapReady,
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        drawContent()
                        if (dimAlpha > 0f) {
                            drawRect(dimOverlayColor)
                        }
                    }
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(borderWidth, borderColor, SleevePeekCardShape)
        )
    }
}

/**
 * 2-Column Horizontal Frosted Vinyl / Blu-ray Slipcase (`Sleeve` style under Glass Pockets).
 * Renders at most 2 real RGB_565 thumbnails (`360×240` front / `240×160` back) backed by a Canvas-drawn 3rd sheet,
 * with a direct GPU `drawPath` + `ShaderBrush(ImageShader)` frosted left slipcase
 * (zero `BoxWithConstraints`, zero custom-path subtree clip, zero `Modifier.shadow`,
 * zero `Offscreen`/`DstIn`, zero press-state recomposition coroutine).
 */
@Composable
internal fun SleevePocketFolderCard(
    folder: VideoFolder,
    globalSettings: NocturneGlobalSettings,
    isSelected: Boolean,
    isPinned: Boolean,
    isMultiSelectMode: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?
) {
    val previewVideos = folder.previewVideos
    val frontVideo = previewVideos.firstOrNull()
    val secondVideo = if (folder.videoCount >= 2) previewVideos.getOrNull(1) else null
    val thirdVideo = if (folder.videoCount >= 3) previewVideos.getOrNull(2) else null
    val localizedCount = pluralStringResource(R.plurals.folder_video_count, folder.videoCount, folder.videoCount)
    val fallbackFolderLabel = stringResource(R.string.detail_label_folder)
    val subtitleText = remember(
        localizedCount,
        folder.totalSizeBytes,
        globalSettings.showFolderVideoCount,
        globalSettings.showFolderTotalSize,
        fallbackFolderLabel
    ) {
        formatFolderMetaSubtitle(
            folder = folder,
            showVideoCount = globalSettings.showFolderVideoCount,
            showTotalSize = globalSettings.showFolderTotalSize,
            compactUnits = false,
            localizedVideoCountLabel = localizedCount
        ).ifEmpty { fallbackFolderLabel }
    }
    val showNew = globalSettings.showFolderNewTag && folder.newVideoCount > 0
    val showLast = globalSettings.highlightLastMediaInFolder && folder.containsLastPlayed

    SleevePocketFolderCardContent(
        bucketId = folder.bucketId,
        name = folder.name,
        subtitleText = subtitleText,
        frontVideo = frontVideo,
        secondVideo = secondVideo,
        thirdVideo = thirdVideo,
        showNew = showNew,
        showLast = showLast,
        isSelected = isSelected,
        isPinned = isPinned,
        isMultiSelectMode = isMultiSelectMode,
        onClick = onClick,
        onLongClick = onLongClick
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SleevePocketFolderCardContent(
    bucketId: String,
    name: String,
    subtitleText: String,
    frontVideo: VideoItem?,
    secondVideo: VideoItem?,
    thirdVideo: VideoItem?,
    showNew: Boolean,
    showLast: Boolean,
    isSelected: Boolean,
    isPinned: Boolean,
    isMultiSelectMode: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?
) {
    val onyxTheme = LocalOnyxThemeState.current
    val haptic = LocalHapticFeedback.current
    val sleeveSpec = remember(
        onyxTheme.appUiTheme,
        onyxTheme.glassStyle,
        onyxTheme.isLightTheme,
        onyxTheme.baseThemeMode,
        onyxTheme.accentColor,
        onyxTheme.modalSurfaceColor,
        onyxTheme.appThemePalette,
        onyxTheme.isPureGlassActive,
        onyxTheme.borderGlowIntensity
    ) {
        resolveSleeveThemeSpec(onyxTheme)
    }

    val (glowBitmapState, onFrontBitmapReady) = rememberDeferredFrostedBlur(
        video = frontVideo,
        targetWidthPx = 360,
        targetHeightPx = 240
    )
    val sleeveShaderBrushHolder = remember { FolioShaderBrushHolder() }

    val accentColor = if (onyxTheme.isMaterialExpressive) onyxTheme.m3Primary else onyxTheme.accentColor
    val m3eEnabled = onyxTheme.isMaterialExpressive && onyxTheme.enableFolderEffects
    val m3eSeedColor = rememberCachedThumbnailSeedColor(
        video = frontVideo,
        enabled = m3eEnabled
    )
    val m3ePastels = remember(m3eSeedColor, onyxTheme, m3eEnabled, bucketId, name) {
        if (m3eEnabled) {
            resolveM3eFolderPastelPair(
                seedColor = m3eSeedColor,
                onyxTheme = onyxTheme,
                fallbackKey = bucketId.ifBlank { name }
            )
        } else null
    }
    val animatedM3eSleeveFill by androidx.compose.animation.animateColorAsState(
        targetValue = when {
            isSelected -> onyxTheme.m3SecondaryContainer
            m3ePastels != null -> m3ePastels.frontSurface
            onyxTheme.isLightTheme -> onyxTheme.m3SurfaceContainerLowest
            else -> onyxTheme.m3SurfaceContainerHigh
        },
        animationSpec = tween(260),
        label = "sleevePocketM3eFront"
    )
    val sleeveSubtitleColor = when {
        onyxTheme.isMaterialExpressive && isSelected -> onyxTheme.m3OnSecondaryContainer.copy(alpha = 0.82f)
        m3ePastels != null -> m3ePastels.subtitleColor
        else -> sleeveSpec.subtitleColor
    }
    // Zero-recomposition GPU states read strictly inside graphicsLayer {} and onDrawBehind {}
    val selectionProgressState = rememberFolderSelectionProgress(isSelected)
    val dimAlphaState = rememberUnselectedDimAlpha(isMultiSelectMode, isSelected)
    val latestIsSelected = rememberUpdatedState(isSelected)
    val isElevated by remember {
        derivedStateOf { latestIsSelected.value || selectionProgressState.value > 0.005f }
    }
    val latestShowBack3Placeholder = rememberUpdatedState(thirdVideo == null)
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.20f)
            .zIndex(if (isElevated) 20f else 0f)
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.ModulateAlpha
                clip = false
                val p = selectionProgressState.value
                val s = 1f + (OnyxMotion.SelectedFolderLiftScale - 1f) * p
                scaleX = s
                scaleY = s
                alpha = dimAlphaState.value
            }
            .combinedClickable(
                interactionSource = interactionSource,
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
            .drawWithCache {
                // Canvas-only placeholder 3rd deepest peeking card when folder has <3 videos
                val endPadPx = 3.dp.toPx()
                val backW = size.width * 0.54f
                val backH = size.height * 0.72f
                val backLeft = size.width - endPadPx - backW - 8.dp.toPx()
                val backTop = (size.height - backH) * 0.5f - 3.5.dp.toPx()
                val smallCorner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                val largeCorner = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                val backCardPath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = backLeft,
                            top = backTop,
                            right = backLeft + backW,
                            bottom = backTop + backH,
                            topLeftCornerRadius = smallCorner,
                            bottomLeftCornerRadius = smallCorner,
                            topRightCornerRadius = largeCorner,
                            bottomRightCornerRadius = largeCorner
                        )
                    )
                }
                val backCardPivot = Offset(backLeft + backW * 0.5f, backTop + backH * 0.5f)
                val backStroke = Stroke(width = 1.dp.toPx())
                val slideOutXPx = 38.dp.toPx()
                val slideOutYPx = 9.dp.toPx()
                onDrawBehind {
                    if (!latestShowBack3Placeholder.value) return@onDrawBehind
                    val p = selectionProgressState.value
                    translate(left = slideOutXPx * p, top = slideOutYPx * p) {
                        rotate(degrees = 3.2f + 10f * p, pivot = backCardPivot) {
                            drawPath(backCardPath, color = sleeveSpec.placeholderFillFar)
                            drawPath(backCardPath, color = sleeveSpec.cardBackEdgeStrokeColor, style = backStroke)
                        }
                    }
                }
            }
            .testTag("folder_glass_pocket_$bucketId")
    ) {
        // 3rd deepest card (real RGB_565 thumbnail #3 capped at 240×160 when folder has 3+ videos)
        if (thirdVideo != null) {
            SleevePeekThumbnailCard(
                video = thirdVideo,
                fallbackFill = sleeveSpec.placeholderFillFar,
                edgeStrokeColor = sleeveSpec.cardBackEdgeStrokeColor,
                dimAlpha = 0.19f,
                targetWidthPx = 240,
                targetHeightPx = 160,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 3.dp)
                    .fillMaxWidth(0.54f)
                    .fillMaxHeight(0.72f)
                    .graphicsLayer {
                        clip = false
                        val p = selectionProgressState.value
                        translationX = (-8f + 38f * p).dp.toPx()
                        translationY = (-3.5f + 9f * p).dp.toPx()
                        rotationZ = 3.2f + 10f * p
                    }
            )
        }

        // 2nd card counter-tilted ~2.2° behind front card (real RGB_565 thumbnail #2 capped at 240×160)
        SleevePeekThumbnailCard(
            video = secondVideo,
            fallbackFill = sleeveSpec.placeholderFillMid,
            edgeStrokeColor = sleeveSpec.cardBackEdgeStrokeColor,
            dimAlpha = 0.12f,
            targetWidthPx = 240,
            targetHeightPx = 160,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 3.dp)
                .fillMaxWidth(0.58f)
                .fillMaxHeight(0.78f)
                .graphicsLayer {
                    clip = false
                    val p = selectionProgressState.value
                    translationX = (-3.5f + 32f * p).dp.toPx()
                    translationY = (3f - 10f * p).dp.toPx()
                    rotationZ = -2.2f - 9f * p
                }
        )

        // Front card extending furthest right (~24% exposed past frosted sleeve lip; real thumbnail #1 at 360×240)
        SleevePeekThumbnailCard(
            video = frontVideo,
            fallbackFill = sleeveSpec.placeholderFillMid,
            edgeStrokeColor = sleeveSpec.cardEdgeStrokeColor,
            dimAlpha = 0f,
            targetWidthPx = 360,
            targetHeightPx = 240,
            isSelected = isSelected,
            accentColor = accentColor,
            onBitmapReady = onFrontBitmapReady,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 3.dp)
                .fillMaxWidth(0.62f)
                .fillMaxHeight(0.84f)
                .graphicsLayer {
                    clip = false
                    val p = selectionProgressState.value
                    translationX = (24f * p).dp.toPx()
                    translationY = (-4f * p).dp.toPx()
                    rotationZ = 3.5f * p
                }
        )

        // Foreground frosted left slipcase
        if (onyxTheme.isPureGlassActive) {
            val sleeveShape = remember {
                RoundedCornerShape(
                    topStart = 18.dp,
                    bottomStart = 18.dp,
                    topEnd = 12.dp,
                    bottomEnd = 12.dp
                )
            }
            val pureRimBrush = remember(
                onyxTheme.appUiTheme,
                onyxTheme.isLightTheme,
                onyxTheme.baseThemeMode,
                onyxTheme.borderGlowIntensity,
                onyxTheme.accentColor
            ) {
                pureGlassDirectionalRimBrush(onyxTheme)
            }
            val pureLipBrush = remember(
                onyxTheme.appUiTheme,
                onyxTheme.isLightTheme,
                onyxTheme.baseThemeMode,
                onyxTheme.borderGlowIntensity
            ) {
                pureGlassTopLipBrush(onyxTheme)
            }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(0.76f)
                    .fillMaxHeight()
                    .clip(sleeveShape)
            ) {
                val isPureGlassTheme = onyxTheme.appUiTheme == AppUiTheme.PURE_GLASS
                if (onyxTheme.isMaterialExpressive) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(animatedM3eSleeveFill)
                    )
                } else if (!onyxTheme.enableBackdropBlur) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(resolveSolidFallbackSurfaceColor(onyxTheme, isElevated = true))
                    )
                } else {
                    PureGlassBlurredThumbnailLayer(
                        video = frontVideo,
                        fallbackTint = sleeveSpec.frostBaseColor,
                        alpha = pureGlassBleedAlpha(onyxTheme),
                        drawOpaqueBacking = !isPureGlassTheme,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(sleeveSpec.frostScrim)
                    )
                }
                if (onyxTheme.enableFolderEffects && onyxTheme.enableBackdropBlur) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(pureLipBrush)
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(sleeveSpec.rightLipSpecularBrush)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (onyxTheme.enableBackdropBlur) {
                                Modifier.border(1.25.dp, pureRimBrush, sleeveShape)
                            } else {
                                Modifier.border(1.dp, resolveSolidFallbackBorderColor(onyxTheme), sleeveShape)
                            }
                        )
                        .drawWithCache {
                            val leftRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                            val rightRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                            val sleevePath = Path().apply {
                                addRoundRect(
                                    RoundRect(
                                        left = 0f,
                                        top = 0f,
                                        right = size.width,
                                        bottom = size.height,
                                        topLeftCornerRadius = leftRadius,
                                        bottomLeftCornerRadius = leftRadius,
                                        topRightCornerRadius = rightRadius,
                                        bottomRightCornerRadius = rightRadius
                                    )
                                )
                            }
                            val selectedStroke = Stroke(width = 1.8.dp.toPx())
                            onDrawBehind {
                                val p = selectionProgressState.value
                                if (p > 0.001f) {
                                    drawPath(sleevePath, color = accentColor.copy(alpha = p), style = selectedStroke)
                                }
                            }
                        }
                )
                OnyxFolderOverlayCheckbox(
                    visible = isMultiSelectMode,
                    isSelected = isSelected,
                    contentDescription = stringResource(R.string.cd_select_folder),
                    accentColor = accentColor,
                    compact = false,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 8.dp, start = 8.dp)
                )

                if (showNew || showLast) {
                    FolioCompactStatusPills(
                        showNew = showNew,
                        showLast = showLast,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 8.dp, end = 8.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 10.dp, bottom = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = name,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp,
                            lineHeight = 17.sp,
                            color = sleeveSpec.titleColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isPinned) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = OnyxPinTopIcon,
                                contentDescription = stringResource(R.string.cd_pinned),
                                tint = sleeveSpec.subtitleColor.copy(alpha = 0.85f),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.5.dp))
                    Text(
                        text = subtitleText,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.5.sp,
                        color = sleeveSpec.subtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
        // Foreground frosted left slipcase drawn directly with GPU drawPath + ShaderBrush(ImageShader)
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth(0.76f)
                .fillMaxHeight()
                .drawWithCache {
                    val leftRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                    val rightRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                    val sleevePath = Path().apply {
                        addRoundRect(
                            RoundRect(
                                left = 0f,
                                top = 0f,
                                right = size.width,
                                bottom = size.height,
                                topLeftCornerRadius = leftRadius,
                                bottomLeftCornerRadius = leftRadius,
                                topRightCornerRadius = rightRadius,
                                bottomRightCornerRadius = rightRadius
                            )
                        )
                    }
                    val lipWidthPx = 1.dp.toPx()
                    val innerGlowWidthPx = 3.dp.toPx()
                    val lipTopInsetPx = rightRadius.y * 0.55f
                    val lipHeightPx = (size.height - lipTopInsetPx * 2f).coerceAtLeast(0f)
                    val bottomDepthPx = 14.dp.toPx()
                    val bottomDepthBrush = Brush.verticalGradient(
                        0f to Color.Transparent,
                        1f to sleeveSpec.sleeveShadowColor.copy(alpha = 0.16f),
                        startY = size.height - bottomDepthPx,
                        endY = size.height
                    )
                    val outerStroke = Stroke(width = 0.8.dp.toPx())
                    val selectedStroke = Stroke(width = 1.8.dp.toPx())
                    onDrawBehind {
                        if (onyxTheme.isMaterialExpressive) {
                            drawPath(sleevePath, color = animatedM3eSleeveFill)
                            drawPath(sleevePath, color = sleeveSpec.outerBorderColor, style = outerStroke)
                            val p = selectionProgressState.value
                            if (p > 0.001f) {
                                drawPath(sleevePath, color = accentColor.copy(alpha = p), style = selectedStroke)
                            }
                        } else {
                            val blurBrush = sleeveShaderBrushHolder.getOrCreate(glowBitmapState.value, size)
                            drawPath(sleevePath, color = sleeveSpec.frostBaseColor)
                            if (blurBrush != null) {
                                drawPath(sleevePath, brush = blurBrush)
                            } else {
                                drawPath(sleevePath, brush = sleeveSpec.frostGlowFallback)
                            }
                            drawPath(sleevePath, brush = sleeveSpec.frostScrim)
                            drawPath(sleevePath, brush = bottomDepthBrush)
                            drawRect(
                                brush = sleeveSpec.rightInnerGlowBrush,
                                topLeft = Offset(size.width - innerGlowWidthPx, lipTopInsetPx),
                                size = Size(innerGlowWidthPx, lipHeightPx)
                            )
                            drawRect(
                                brush = sleeveSpec.rightLipSpecularBrush,
                                topLeft = Offset(size.width - lipWidthPx, lipTopInsetPx),
                                size = Size(lipWidthPx, lipHeightPx)
                            )
                            drawPath(sleevePath, color = sleeveSpec.outerBorderColor, style = outerStroke)
                            val p = selectionProgressState.value
                            if (p > 0.001f) {
                                drawPath(sleevePath, color = accentColor.copy(alpha = p), style = selectedStroke)
                            }
                        }
                    }
                }
        ) {
            OnyxFolderOverlayCheckbox(
                visible = isMultiSelectMode,
                isSelected = isSelected,
                contentDescription = stringResource(R.string.cd_select_folder),
                accentColor = accentColor,
                compact = false,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 8.dp, start = 8.dp)
            )

            if (showNew || showLast) {
                FolioCompactStatusPills(
                    showNew = showNew,
                    showLast = showLast,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp, end = 8.dp)
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 10.dp, bottom = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = name,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        lineHeight = 17.sp,
                        color = sleeveSpec.titleColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isPinned) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = OnyxPinTopIcon,
                            contentDescription = stringResource(R.string.cd_pinned),
                            tint = sleeveSubtitleColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.5.dp))
                Text(
                    text = subtitleText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.5.sp,
                    color = sleeveSubtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        }
    }
}

@Composable
private fun rememberStrahlPressSheenProgress(
    isPressed: Boolean,
    enabled: Boolean
): Animatable<Float, *> {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(isPressed, enabled) {
        if (enabled && isPressed) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 280,
                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                )
            )
            progress.snapTo(0f)
        } else if (!enabled && progress.value != 0f) {
            progress.snapTo(0f)
        }
    }
    return progress
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStrahlDiagonalSheen(
    progress: Float,
    isLight: Boolean
) {
    val w = size.width
    val h = size.height
    val bandW = w * 0.42f
    val startX = -bandW + (w + bandW * 2f) * progress
    val slant = h * 0.45f
    val peakColor = if (isLight) Color(0x52FFF5DF) else Color(0x36F4E3B8)
    drawRect(
        brush = Brush.linearGradient(
            0.0f to Color.Transparent,
            0.5f to peakColor,
            1.0f to Color.Transparent,
            start = Offset(startX - slant * 0.5f, 0f),
            end = Offset(startX + bandW + slant * 0.5f, h)
        )
    )
}

