package com.example.ui.player

import android.graphics.ColorMatrix as AndroidColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.view.TextureView
import android.view.View
import androidx.annotation.RequiresApi
import com.example.model.VideoDisplaySettings
import kotlin.math.abs

/**
 * Single-pass GPU video color grading pipeline applied exclusively to the video [TextureView].
 *
 * - API 33+ (Android 13+): Uses an AGSL [RuntimeShader] via [RenderEffect.createRuntimeShaderEffect]
 *   with AMOLED black-floor anchoring, toe-preserving shadow/midtone lift, skin-tone-safe vibrance,
 *   highlight-safe brightness roll-off, and luminance-compensated Kelvin RGB white balance.
 * - API 24–32 (and safety fallback): Uses a calibrated multiplicative [AndroidColorMatrix] via
 *   [RenderEffect.createColorFilterEffect] (API 31–32) or hardware-layered [Paint] (API 24–30).
 * - Zero-overhead bypass: Clears all effects immediately when neutral (`Original` or Compare hold).
 */
internal object OnyxVideoColorPipeline {

    // Single-pass AGSL shader compiled once per shader holder; uniforms update live at 60–144fps.
    private const val AGSL_COLOR_GRADING_SOURCE = """
        uniform shader content;
        uniform float uBrightness;
        uniform float uContrast;
        uniform float uSaturation;
        uniform float uWarmth;
        uniform float uShadowLift;

        half4 main(float2 fragCoord) {
            half4 src = content.eval(fragCoord);
            float3 c = clamp(float3(src.rgb), 0.0, 1.0);

            // 1. AMOLED Black Anchor: keep pure #000000 & letterbox bars strictly untouched
            float maxOrig = max(c.r, max(c.g, c.b));
            float blackGuard = smoothstep(0.004, 0.032, maxOrig);

            // 2. Toe-Preserving Shadow / Midtone Lift (lifts dark detail, protects highlights & 0.0 black)
            if (uShadowLift > 0.001) {
                float luma0 = dot(c, float3(0.2126, 0.7152, 0.0722));
                float shadowWeight = blackGuard * pow(clamp(1.0 - luma0, 0.0, 1.0), 1.65);
                float liftDelta = uShadowLift * 0.44 * shadowWeight * (0.28 + 0.72 * sqrt(max(luma0, 0.0001)));
                float targetLuma = min(luma0 + liftDelta, 1.0);
                float ratio = targetLuma / max(luma0, 0.0001);
                // Softly roll off scale near highlights to prevent channel clipping
                float safeRatio = mix(1.0, min(ratio, 2.35), smoothstep(0.0, 0.02, luma0));
                c = clamp(c * safeRatio, 0.0, 1.0);
            }

            // 3. AMOLED-Safe Brightness (toe-anchored gamma/exposure lift; smooth highlight roll-off when negative)
            if (uBrightness > 0.001) {
                float invGamma = 1.0 / (1.0 + uBrightness * 1.15);
                float3 gammaLifted = pow(max(c, float3(0.0001)), float3(invGamma));
                float3 gained = clamp(gammaLifted * (1.0 + uBrightness * 0.22), 0.0, 1.0);
                c = mix(c, gained, blackGuard);
            } else if (uBrightness < -0.001) {
                float atten = clamp(1.0 + uBrightness * 1.25, 0.28, 1.0);
                float3 scaled = c * atten;
                // Gentle highlight shoulder compression for bedtime / low-light comfort
                float hi = smoothstep(0.60, 1.0, max(scaled.r, max(scaled.g, scaled.b)));
                float shoulder = 1.0 - (-uBrightness) * 0.24 * hi;
                c = clamp(scaled * shoulder, 0.0, 1.0);
            }

            // 4. Black-Anchored Micro-Contrast (never lifts #000000 to gray when contrast < 1.0)
            if (abs(uContrast - 1.0) > 0.001) {
                float pivot = 0.46;
                float3 contrasted = clamp((c - pivot) * uContrast + pivot, 0.0, 1.0);
                c = mix(c * min(uContrast, 1.0), contrasted, blackGuard);
            }

            // 5. Skin-Tone-Safe Vibrance & Saturation
            if (abs(uSaturation - 1.0) > 0.001) {
                float lumaSat = dot(c, float3(0.2126, 0.7152, 0.0722));
                if (uSaturation < 1.0) {
                    c = clamp(mix(float3(lumaSat), c, uSaturation), 0.0, 1.0);
                } else {
                    float maxC = max(c.r, max(c.g, c.b));
                    float minC = min(c.r, min(c.g, c.b));
                    float chromaSat = (maxC - minC) / max(maxC, 0.001);
                    // Smoothly detect human skin-tone quadrant (R > G > B, natural saturation band)
                    float skinRG = clamp((c.r - c.g) * 3.5, 0.0, 1.0);
                    float skinGB = clamp((c.g - c.b) * 3.5, 0.0, 1.0);
                    float skinLuma = smoothstep(0.08, 0.24, c.r);
                    float skinSatBand = 1.0 - smoothstep(0.62, 0.92, chromaSat);
                    float skinMask = skinRG * skinGB * skinLuma * skinSatBand;

                    float boost = uSaturation - 1.0;
                    float mutedBias = 1.0 - 0.46 * chromaSat;
                    float skinProtection = 1.0 - 0.54 * skinMask;
                    float effSat = 1.0 + boost * mutedBias * skinProtection;
                    c = clamp(mix(float3(lumaSat), c, effSat), 0.0, 1.0);
                }
            }

            // 6. True Kelvin White-Balance Warmth (luminance-compensated multiplicative RGB scaling)
            if (uWarmth > 0.001) {
                float rGain = 1.0 + uWarmth * 0.18;
                float gGain = 1.0 + uWarmth * 0.015;
                float bGain = 1.0 - uWarmth * 0.46;
                float wbLuma = 0.2126 * rGain + 0.7152 * gGain + 0.0722 * bGain;
                float3 wbScale = float3(rGain, gGain, bGain) / max(wbLuma, 0.001);
                c = clamp(c * wbScale, 0.0, 1.0);
            }

            return half4(half3(c), src.a);
        }
    """

    private val agslShaderCache = java.util.WeakHashMap<TextureView, Any>()

    @Volatile
    private var agslUnavailableOnDevice: Boolean = false

    fun applyColorGrading(
        videoView: TextureView,
        settings: VideoDisplaySettings
    ) {
        if (!settings.hasActiveColorGrading()) {
            clearColorGrading(videoView)
            return
        }

        val brightness = (settings.brightnessOffset / 100f).coerceIn(-0.50f, 0.50f)
        val contrast = (settings.contrastPercent / 100f).coerceIn(0.50f, 1.50f)
        val saturation = (settings.saturationPercent / 100f).coerceIn(0f, 2.0f)
        val warmth = (settings.warmthTint / 100f).coerceIn(0f, 1.0f)
        val shadowLift = (settings.shadowLiftPercent / 100f).coerceIn(0f, 0.50f)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !agslUnavailableOnDevice) {
            val appliedAgsl = tryApplyAgslRenderEffect(
                videoView = videoView,
                brightness = brightness,
                contrast = contrast,
                saturation = saturation,
                warmth = warmth,
                shadowLift = shadowLift
            )
            if (appliedAgsl) return
        }

        applyFallbackColorMatrix(
            videoView = videoView,
            brightness = brightness,
            contrast = contrast,
            saturation = saturation,
            warmth = warmth,
            shadowLift = shadowLift
        )
    }

    fun clearColorGrading(videoView: TextureView) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            videoView.setRenderEffect(null)
        } else if (videoView.layerType != View.LAYER_TYPE_NONE) {
            videoView.setLayerType(View.LAYER_TYPE_NONE, null)
        }
    }

    fun releaseResources(videoView: TextureView?) {
        if (videoView == null) return
        clearColorGrading(videoView)
        agslShaderCache.remove(videoView)
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun tryApplyAgslRenderEffect(
        videoView: TextureView,
        brightness: Float,
        contrast: Float,
        saturation: Float,
        warmth: Float,
        shadowLift: Float
    ): Boolean {
        return try {
            val shader = (agslShaderCache[videoView] as? RuntimeShader)
                ?: RuntimeShader(AGSL_COLOR_GRADING_SOURCE).also {
                    agslShaderCache[videoView] = it
                }
            shader.setFloatUniform("uBrightness", brightness)
            shader.setFloatUniform("uContrast", contrast)
            shader.setFloatUniform("uSaturation", saturation)
            shader.setFloatUniform("uWarmth", warmth)
            shader.setFloatUniform("uShadowLift", shadowLift)
            val effect = RenderEffect.createRuntimeShaderEffect(shader, "content")
            videoView.setRenderEffect(effect)
            true
        } catch (_: Throwable) {
            agslUnavailableOnDevice = true
            agslShaderCache.remove(videoView)
            false
        }
    }

    private fun applyFallbackColorMatrix(
        videoView: TextureView,
        brightness: Float,
        contrast: Float,
        saturation: Float,
        warmth: Float,
        shadowLift: Float
    ) {
        val colorMatrix = AndroidColorMatrix()

        // 1. Moderated saturation boost on fallback so skin tones don't clip excessively
        if (abs(saturation - 1f) >= 0.005f) {
            val fallbackSat = if (saturation > 1f) {
                1f + (saturation - 1f) * 0.80f
            } else {
                saturation
            }
            colorMatrix.setSaturation(fallbackSat.coerceIn(0f, 2f))
        }

        // 2. Contrast + AMOLED-safe exposure gain (prefer multiplicative scaling so #000000 stays dark)
        val exposureGain = when {
            brightness > 0f -> 1f + brightness * 0.68f
            brightness < 0f -> (1f + brightness * 1.15f).coerceAtLeast(0.32f)
            else -> 1f
        }
        val shadowGain = 1f + shadowLift * 0.58f
        val totalScale = (contrast * exposureGain * shadowGain).coerceIn(0.25f, 2.2f)
        // Only apply negative or tiny balanced translation so pure black doesn't turn muddy gray
        val contrastTranslate = if (contrast >= 1f) {
            (1f - contrast) * 116f
        } else {
            (1f - contrast) * 32f
        }
        val liftTranslate = (shadowLift * 14f) + (brightness.coerceAtLeast(0f) * 12f)
        val totalTranslate = (contrastTranslate + liftTranslate).coerceIn(-64f, 22f)

        // 3. Luminance-compensated Kelvin RGB channel scaling (pure multiplicative -> 0 stays 0)
        val rGain = 1f + warmth * 0.18f
        val gGain = 1f + warmth * 0.015f
        val bGain = 1f - warmth * 0.46f
        val wbLuma = (0.2126f * rGain + 0.7152f * gGain + 0.0722f * bGain).coerceAtLeast(0.001f)
        val rScale = (rGain / wbLuma) * totalScale
        val gScale = (gGain / wbLuma) * totalScale
        val bScale = (bGain / wbLuma) * totalScale

        val combinedMatrix = AndroidColorMatrix(
            floatArrayOf(
                rScale, 0f, 0f, 0f, totalTranslate * (rGain / wbLuma),
                0f, gScale, 0f, 0f, totalTranslate * (gGain / wbLuma),
                0f, 0f, bScale, 0f, totalTranslate * (bGain / wbLuma),
                0f, 0f, 0f, 1f, 0f
            )
        )
        colorMatrix.postConcat(combinedMatrix)

        val colorFilter = ColorMatrixColorFilter(colorMatrix)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            videoView.setRenderEffect(RenderEffect.createColorFilterEffect(colorFilter))
        } else {
            val paint = Paint().apply { this.colorFilter = colorFilter }
            videoView.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
        }
    }
}
