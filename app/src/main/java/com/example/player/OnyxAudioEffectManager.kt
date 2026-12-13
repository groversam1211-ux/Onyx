package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.media3.common.C
import com.example.model.EqBand
import com.example.model.EqPreset
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Snapshot of all audio DSP parameters applied to the active ExoPlayer [audioSessionId].
 */
data class OnyxAudioEffectState(
    val eqEnabled: Boolean,
    val activePreset: EqPreset,
    val bands: List<EqBand>,
    val bassBoostStrength: Int,
    val virtualVolume: Float,
    val isVolumeBoostEnabled: Boolean,
    val dialogueDrcEnabled: Boolean,
    val isMuted: Boolean,
    val playbackSpeed: Float
)

/**
 * Rock-solid native Android audio DSP engine attached directly to Media3 ExoPlayer's live
 * [audioSessionId].
 *
 * Manages:
 * - [Equalizer] (5-band UI dynamically mapped onto the device's hardware band count & millibel range)
 * - [BassBoost] (0..1000 strength)
 * - [LoudnessEnhancer] (100%–200% volume boost synced with swipe gesture + optional Dialogue DRC)
 * - [DynamicsProcessing] on API 28+ (true Night Mode dynamic range compression + peak limiter,
 *   with automatic safe EQ + gentle make-up gain fallback on API 24–27 or unsupported OEM HALs)
 *
 * Every native Audio HAL interaction is wrapped in [runCatching] so OEM driver quirks can never
 * interrupt or crash playback.
 */
class OnyxAudioEffectManager {

    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var dynamicsProcessingAvailable: Boolean = false

    val isAttached: Boolean
        get() = attachedSessionId != C.AUDIO_SESSION_ID_UNSET &&
            attachedSessionId > 0 &&
            (equalizer != null || loudnessEnhancer != null || bassBoost != null)

    /**
     * Attaches (or re-attaches) native DSP effects to [audioSessionId] and applies [state].
     * Never instantiates effects when [audioSessionId] is unset or <= 0.
     * Avoids tearing down live HAL handles when already bound to the same [audioSessionId].
     */
    fun attachOrUpdate(audioSessionId: Int, state: OnyxAudioEffectState) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId <= 0) return

        val needsRebind = audioSessionId != attachedSessionId ||
            (equalizer == null && bassBoost == null && loudnessEnhancer == null)

        if (!needsRebind) {
            applyState(state)
            return
        }

        releaseAll()
        attachedSessionId = audioSessionId

        runCatching {
            loudnessEnhancer = LoudnessEnhancer(audioSessionId)
        }

        runCatching {
            equalizer = Equalizer(0, audioSessionId)
        }

        runCatching {
            bassBoost = BassBoost(0, audioSessionId)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            attachNightModeDynamicsProcessingApi28(audioSessionId)
        } else {
            dynamicsProcessingAvailable = false
        }

        applyState(state)
    }

    /**
     * Applies all DSP parameters to the currently attached native effects without re-creating them.
     */
    fun applyState(state: OnyxAudioEffectState) {
        applyEqualizer(state)
        applyBassBoost(state)
        applyNightModeCompression(state)
        applyLoudnessEnhancer(state)
    }

    fun applyLoudnessOnly(state: OnyxAudioEffectState) {
        applyLoudnessEnhancer(state)
    }

    fun applyEqualizerOnly(state: OnyxAudioEffectState) {
        applyEqualizer(state)
        applyNightModeCompression(state)
        applyLoudnessEnhancer(state)
    }

    fun applyBassBoostOnly(state: OnyxAudioEffectState) {
        applyBassBoost(state)
    }

    fun releaseAll() {
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null

        runCatching { equalizer?.release() }
        equalizer = null

        runCatching { bassBoost?.release() }
        bassBoost = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { dynamicsProcessing?.release() }
        }
        dynamicsProcessing = null
        dynamicsProcessingAvailable = false
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
    }

    private fun applyEqualizer(state: OnyxAudioEffectState) {
        val eq = equalizer ?: return
        runCatching {
            val deviceBandCount = eq.numberOfBands.toInt().coerceAtLeast(0)
            if (deviceBandCount > 0 && state.bands.isNotEmpty()) {
                val range = eq.bandLevelRange
                val minMb = range.getOrNull(0)?.toInt() ?: -1500
                val maxMb = range.getOrNull(1)?.toInt() ?: 1500

                if (deviceBandCount == state.bands.size) {
                    for (i in 0 until deviceBandCount) {
                        val targetMb = state.bands[i].currentLevelMb
                            .coerceIn(-1200, 1200)
                            .coerceIn(minMb, maxMb)
                        eq.setBandLevel(i.toShort(), targetMb.toShort())
                    }
                } else {
                    // Dynamically map the 5 UI bands onto non-5-band OEM hardware EQs via log-frequency interpolation
                    val uiBandsSorted = state.bands.sortedBy { it.centerFreqHz }
                    for (hwIdx in 0 until deviceBandCount) {
                        val hwFreqHz = (eq.getCenterFreq(hwIdx.toShort()) / 1000).coerceAtLeast(20)
                        val interpolatedMb = interpolateGainMbForFreq(hwFreqHz, uiBandsSorted)
                            .coerceIn(-1200, 1200)
                            .coerceIn(minMb, maxMb)
                        eq.setBandLevel(hwIdx.toShort(), interpolatedMb.toShort())
                    }
                }
            }
            eq.enabled = state.eqEnabled
        }
    }

    private fun applyBassBoost(state: OnyxAudioEffectState) {
        val bb = bassBoost ?: return
        runCatching {
            val clampedStrength = state.bassBoostStrength.coerceIn(0, 1000)
            val shouldEnable = state.eqEnabled && clampedStrength > 0
            if (bb.strengthSupported) {
                bb.setStrength(clampedStrength.toShort())
            }
            bb.enabled = shouldEnable
        }
    }

    private fun applyLoudnessEnhancer(state: OnyxAudioEffectState) {
        val enhancer = loudnessEnhancer ?: return
        runCatching {
            val boostFraction = (state.virtualVolume - 1.0f).coerceIn(0f, 1.0f)
            val boostGainMb = if (state.isVolumeBoostEnabled) {
                (boostFraction * 1400f).roundToInt()
            } else {
                0
            }
            val drcGainMb = if (state.dialogueDrcEnabled) 500 else 0
            // Safe Night Mode fallback make-up gain when DynamicsProcessing is unavailable (API 24–27 or OEM HAL)
            val nightFallbackGainMb = if (
                state.eqEnabled &&
                state.activePreset.enablesNightCompression &&
                !dynamicsProcessingAvailable
            ) {
                350
            } else {
                0
            }
            val totalGainMb = (boostGainMb + drcGainMb + nightFallbackGainMb).coerceIn(0, 2200)
            enhancer.setTargetGain(totalGainMb)
            enhancer.enabled = totalGainMb > 0 && !state.isMuted && state.playbackSpeed >= 0.25f
        }
    }

    private fun applyNightModeCompression(state: OnyxAudioEffectState) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val dp = dynamicsProcessing ?: return
        val shouldCompress = state.eqEnabled &&
            state.activePreset.enablesNightCompression &&
            !state.isMuted &&
            state.playbackSpeed >= 0.25f
        runCatching {
            dp.enabled = shouldCompress
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun attachNightModeDynamicsProcessingApi28(audioSessionId: Int) {
        dynamicsProcessingAvailable = false
        runCatching {
            // Broadband gentle dynamic range compressor: brings up quiet dialogue, tames sudden loud peaks
            val mbcBand = DynamicsProcessing.MbcBand(
                /* enabled = */ true,
                /* cutoffFrequency = */ 20_000f,
                /* attackTime = */ 8f,
                /* releaseTime = */ 180f,
                /* ratio = */ 4.0f,
                /* threshold = */ -22f,
                /* kneeWidth = */ 8f,
                /* noiseGateThreshold = */ -72f,
                /* expanderRatio = */ 1.0f,
                /* preGain = */ 5.5f,
                /* postGain = */ 1.5f
            )
            val mbcStage = DynamicsProcessing.Mbc(
                /* inUse = */ true,
                /* enabled = */ true,
                /* bandCount = */ 1
            ).apply {
                setBand(0, mbcBand)
            }

            // Peak safety limiter: keeps sudden explosions & transients completely free of distortion
            val limiter = DynamicsProcessing.Limiter(
                /* inUse = */ true,
                /* enabled = */ true,
                /* linkGroup = */ 0,
                /* attackTime = */ 2f,
                /* releaseTime = */ 60f,
                /* ratio = */ 10.0f,
                /* threshold = */ -2.0f,
                /* postGain = */ 0f
            )

            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                /* channelCount = */ 2,
                /* preEqInUse = */ false,
                /* preEqBandCount = */ 0,
                /* mbcInUse = */ true,
                /* mbcBandCount = */ 1,
                /* postEqInUse = */ false,
                /* postEqBandCount = */ 0,
                /* limiterInUse = */ true
            )
                .setMbcAllChannelsTo(mbcStage)
                .setLimiterAllChannelsTo(limiter)
                .build()

            val dp = DynamicsProcessing(0, audioSessionId, config)
            dp.setMbcAllChannelsTo(mbcStage)
            dp.setLimiterAllChannelsTo(limiter)
            dp.enabled = false

            dynamicsProcessing = dp
            dynamicsProcessingAvailable = true
        }
    }

    private fun interpolateGainMbForFreq(freqHz: Int, sortedUiBands: List<EqBand>): Int {
        if (sortedUiBands.isEmpty()) return 0
        if (freqHz <= sortedUiBands.first().centerFreqHz) return sortedUiBands.first().currentLevelMb
        if (freqHz >= sortedUiBands.last().centerFreqHz) return sortedUiBands.last().currentLevelMb

        val targetLog = ln(freqHz.toDouble())
        for (i in 0 until sortedUiBands.lastIndex) {
            val low = sortedUiBands[i]
            val high = sortedUiBands[i + 1]
            if (freqHz in low.centerFreqHz..high.centerFreqHz) {
                val lowLog = ln(low.centerFreqHz.toDouble())
                val highLog = ln(high.centerFreqHz.toDouble())
                val span = (highLog - lowLog).coerceAtLeast(1e-6)
                val fraction = ((targetLog - lowLog) / span).coerceIn(0.0, 1.0)
                return (low.currentLevelMb + (high.currentLevelMb - low.currentLevelMb) * fraction).roundToInt()
            }
        }
        return 0
    }
}
