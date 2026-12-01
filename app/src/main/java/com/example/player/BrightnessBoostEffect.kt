package com.example.player

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram

/**
 * HDR-aware & SDR-aware real-time OpenGL brightness overdrive effect for Onyx (101%–150%).
 *
 * - Lazily attached ONLY the first time brightness exceeds 100% (preserving Media3's zero-copy
 *   hardware fast-path during startup, loadMedia(), prepare(), and normal 0%–100% playback).
 * - Thread-safe [boostNormalized] (0.0 at 100% -> 1.0 at 150%) updates the GLSL uniform per frame
 *   with ZERO shader recompilation.
 * - Explicit HDR path (`useHdr == true`, Linear BT.2020 RGBA16F): perceptual linear exposure lift
 *   (`pow(2.0, uBoost * 1.85)`, up to ~3.6x linear light) + black-bar-safe shadow toe lift +
 *   smooth high-peak soft-knee highlight protection (NEVER hard-clamps to 1.0).
 * - Explicit SDR path (`useHdr == false`, RGBA8): crisp perceptual shadow/midtone lift (~1.0x ->
 *   ~1.75x perceptual gain) with smooth Reinhard/Filmic highlight roll-off above 0.85.
 */
@UnstableApi
class BrightnessBoostEffect : GlEffect {

    /**
     * Active brightness percentage (`0f..150f`). Values `<= 100f` map to [boostNormalized] == 0f.
     */
    @Volatile
    var boostPercent: Float = 100f
        set(value) {
            val clamped = value.coerceIn(0f, 150f)
            field = clamped
            boostNormalized = ((clamped - 100f) / 50f).coerceIn(0f, 1f)
        }

    /**
     * Thread-safe normalized overdrive parameter (`0.0f` at 100% -> `1.0f` at 150%),
     * read directly inside the GL shader uniform on every frame.
     */
    @Volatile
    var boostNormalized: Float = 0f
        private set

    /**
     * Convenience normalized accessor (`0.0f..1.0f`) kept in sync with [boostPercent] and [boostNormalized].
     */
    var boostFactor: Float
        get() = boostNormalized
        set(value) {
            val clamped = value.coerceIn(0f, 1f)
            boostPercent = 100f + clamped * 50f
        }

    /**
     * Last boost factor actually rendered by the GL shader program onto the output frame.
     * Allows paused-frame commit logic to detect any pending visual delta (both boosting up
     * 100%->150% and lowering 150%->80%) while staying a strict no-op within 0%–100%.
     */
    @Volatile
    var lastRenderedBoostFactor: Float = 0f

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return BrightnessBoostShaderProgram(
            useHdr = useHdr,
            boostNormalizedProvider = { boostNormalized },
            onFrameDrawn = { drawnFactor -> lastRenderedBoostFactor = drawnFactor }
        )
    }

    /**
     * Minimize shader work when effect is attached and brightness is slid back down to <= 100%.
     */
    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = boostNormalized <= 0.001f
}

@UnstableApi
private class BrightnessBoostShaderProgram(
    private val useHdr: Boolean,
    private val boostNormalizedProvider: () -> Float,
    private val onFrameDrawn: (Float) -> Unit
) : BaseGlShaderProgram(
    /* useHighPrecisionColorComponents= */ useHdr,
    /* texturePoolCapacity= */ 1
) {
    private val glProgram: GlProgram

    init {
        try {
            glProgram = GlProgram(
                VERTEX_SHADER_GLSL,
                if (useHdr) HDR_BOOST_FRAGMENT_SHADER_GLSL else SDR_BOOST_FRAGMENT_SHADER_GLSL
            )
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        } catch (t: Throwable) {
            throw VideoFrameProcessingException(t)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            val appliedBoost = boostNormalizedProvider().coerceIn(0f, 1f)
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, /* texUnitIndex= */ 0)
            glProgram.setFloatUniform("uBoost", appliedBoost)
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, /* first= */ 0, /* count= */ 4)
            GlUtil.checkGlError()
            onFrameDrawn(appliedBoost)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    companion object {
        private const val VERTEX_SHADER_GLSL = """
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        // Linear BT.2020 (RGBA16F) HDR10 / HLG / Dolby Vision overdrive shader:
        // - Unmistakable perceptual linear exposure boost (up to ~3.6x linear light at 150%)
        // - Gentle near-black shadow toe lift with pure-black gate so letterbox bars stay 0.0
        // - High-peak soft-knee highlight protection (NEVER hard-clamps to 1.0!)
        private const val HDR_BOOST_FRAGMENT_SHADER_GLSL = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform sampler2D uTexSampler;
            uniform float uBoost;
            varying vec2 vTexSamplingCoord;
            void main() {
                vec4 texColor = texture2D(uTexSampler, vTexSamplingCoord);
                float boost = clamp(uBoost, 0.0, 1.0);
                if (boost <= 0.001) {
                    gl_FragColor = texColor;
                    return;
                }
                vec3 rgb = max(texColor.rgb, vec3(0.0));
                // BT.2020 linear optical luminance
                float luma = dot(rgb, vec3(0.2627, 0.6780, 0.0593));
                // Preserve pure black (0.0) letterbox bars & true OLED blacks
                float blackGate = smoothstep(0.0005, 0.015, luma);
                // Perceptual HDR exposure lift: pow(2.0, boost * 1.85) -> up to ~3.6x linear light
                float exposure = pow(2.0, boost * 1.85);
                // Subtle shadow toe lift for dark HDR scenes without turning black bars grey
                float shadowWeight = (1.0 - smoothstep(0.0, 0.25, luma)) * blackGate;
                vec3 lifted = rgb * mix(1.0, exposure, blackGate) + vec3(0.012 * boost * shadowWeight);
                // Smooth soft-knee roll-off ONLY on very high HDR peaks (preserves HDR headroom > 1.0)
                float knee = 3.5;
                float ceiling = 12.0;
                vec3 excess = max(lifted - vec3(knee), vec3(0.0));
                vec3 rolled = vec3(knee) + (excess * (ceiling - knee)) / (excess + vec3(ceiling - knee));
                vec3 outRgb = min(lifted, rolled);
                gl_FragColor = vec4(max(outRgb, vec3(0.0)), texColor.a);
            }
        """

        // SDR (RGBA8) overdrive shader:
        // - Crisp perceptual brightness + subtle shadow lift (~1.0x -> ~1.75x perceptual gain)
        // - Smooth Reinhard/Filmic highlight roll-off above 0.85 so faces/skies never blow out harshly
        private const val SDR_BOOST_FRAGMENT_SHADER_GLSL = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform sampler2D uTexSampler;
            uniform float uBoost;
            varying vec2 vTexSamplingCoord;
            void main() {
                vec4 texColor = texture2D(uTexSampler, vTexSamplingCoord);
                float boost = clamp(uBoost, 0.0, 1.0);
                if (boost <= 0.001) {
                    gl_FragColor = texColor;
                    return;
                }
                vec3 rgb = clamp(texColor.rgb, 0.0, 1.0);
                float luma = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
                // Preserve pure OLED blacks & letterbox bars
                float blackGate = smoothstep(0.006, 0.045, luma);
                // Perceptual shadow & midtone lift (~1.0x -> ~1.75x equivalent gain across 100%->150%)
                float gamma = mix(1.0, 0.72, boost);
                vec3 gammaLifted = mix(rgb, pow(max(rgb, vec3(0.0001)), vec3(gamma)), blackGate);
                float gain = 1.0 + 0.48 * boost * blackGate;
                float shadowToe = 0.025 * boost * (1.0 - smoothstep(0.0, 0.35, luma)) * blackGate;
                vec3 boosted = gammaLifted * gain + vec3(shadowToe);
                // Smooth Reinhard/Filmic highlight roll-off above 0.85 (prevents harsh clipping)
                vec3 over = max(boosted - vec3(0.85), vec3(0.0));
                vec3 rolled = vec3(0.85) + (over * 0.15) / (over + vec3(0.15));
                vec3 finalRgb = min(boosted, rolled);
                // Subtle saturation compensation for natural skin tones & vivid highlights
                float newLuma = dot(finalRgb, vec3(0.2126, 0.7152, 0.0722));
                finalRgb = mix(vec3(newLuma), finalRgb, 1.0 + 0.08 * boost);
                gl_FragColor = vec4(clamp(finalRgb, 0.0, 1.0), texColor.a);
            }
        """
    }
}
