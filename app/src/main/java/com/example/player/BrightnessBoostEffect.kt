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
 * Zero-blink real-time OpenGL shadow/gamma lift effect for Onyx Brightness Boost (101%–150%).
 *
 * Pre-attached once before ExoPlayer.prepare() ONLY when the Brightness Boost setting is enabled.
 * Mutating [boostFactor] (0.0f..1.0f) updates the live GL uniform per frame without ever
 * recreating the shader program, MediaCodec surface, or VideoFrameProcessor.
 *
 * Native HDR/Dolby Vision streams (useHdr == true) run pure identity passthrough so HDR10/HLG/DV
 * color grading is never altered or washed out.
 */
@UnstableApi
class BrightnessBoostEffect : GlEffect {

    /**
     * Thread-safe live uniform factor:
     * - `0.0f` for 0%–100% brightness (bit-exact identity passthrough).
     * - `0.0f..1.0f` smoothly mapped across 101%–150% brightness boost on SDR videos.
     */
    @Volatile
    var boostFactor: Float = 0f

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
            boostFactorProvider = { boostFactor },
            onFrameDrawn = { drawnFactor -> lastRenderedBoostFactor = drawnFactor }
        )
    }

    /**
     * Always return false when attached so Media3 keeps the shader program instantiated and ready,
     * eliminating any surface/pipeline blink when crossing 100% -> 101%.
     */
    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = false
}

@UnstableApi
private class BrightnessBoostShaderProgram(
    private val useHdr: Boolean,
    private val boostFactorProvider: () -> Float,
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
                if (useHdr) HDR_PASSTHROUGH_FRAGMENT_SHADER_GLSL else SDR_BOOST_FRAGMENT_SHADER_GLSL
            )
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, /* texUnitIndex= */ 0)
            val appliedFactor = if (!useHdr) {
                val factor = boostFactorProvider().coerceIn(0f, 1f)
                glProgram.setFloatUniform("uBoostFactor", factor)
                factor
            } else {
                0f
            }
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, /* first= */ 0, /* count= */ 4)
            GlUtil.checkGlError()
            onFrameDrawn(appliedFactor)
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

        private const val HDR_PASSTHROUGH_FRAGMENT_SHADER_GLSL = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform sampler2D uTexSampler;
            varying vec2 vTexSamplingCoord;
            void main() {
                vec4 texColor = texture2D(uTexSampler, vTexSamplingCoord);
                gl_FragColor = texColor;
            }
        """

        private const val SDR_BOOST_FRAGMENT_SHADER_GLSL = """
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            uniform sampler2D uTexSampler;
            uniform float uBoostFactor;
            varying vec2 vTexSamplingCoord;
            void main() {
                vec4 texColor = texture2D(uTexSampler, vTexSamplingCoord);
                if (uBoostFactor <= 0.001) {
                    gl_FragColor = texColor;
                    return;
                }
                float boost = clamp(uBoostFactor, 0.0, 1.0);
                vec3 rgb = clamp(texColor.rgb, 0.0, 1.0);
                // 1) Perceptual Rec.709 luminance
                float luma = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
                // 2) Black-floor toe mask keeps OLED blacks & near-black compression noise pure black
                float toeMask = smoothstep(0.015, 0.085, luma);
                // 3) Smooth perceptual shadow/midtone lift weighted strictly by toeMask
                float gamma = mix(1.0, 0.72, boost);
                vec3 lifted = pow(max(rgb, vec3(0.0001)), vec3(gamma));
                vec3 boosted = mix(rgb, lifted, toeMask);
                // 4) Controlled midtone gain with highlight roll-off + subtle saturation preservation
                float gain = 1.0 + 0.14 * boost * toeMask;
                boosted = (boosted * gain) / (1.0 + 0.14 * boost * boosted);
                float newLuma = dot(boosted, vec3(0.2126, 0.7152, 0.0722));
                boosted = mix(vec3(newLuma), boosted, 1.0 + 0.06 * boost);
                gl_FragColor = vec4(clamp(boosted, 0.0, 1.0), texColor.a);
            }
        """
    }
}
