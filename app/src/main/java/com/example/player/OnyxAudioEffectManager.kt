package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import com.example.model.EqBand
import com.example.model.EqPreset
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Snapshot of all audio DSP parameters applied atomically to the active Media3 audioSessionId.
 */
data class OnyxAudioEffectState(
    val eqEnabled: Boolean,
    val activePreset: EqPreset,
    val bands: List<EqBand>,
    val bassBoostStrength: Int,
    val virtualVolume: Float,
    val volumeBoostEnabled: Boolean,
    val dialogueDrcEnabled: Boolean,
    val isMuted: Boolean,
    val playbackSpeed: Float
)

/**
 * Dedicated Android audiofx DSP engine bound directly to ExoPlayer's live audioSessionId.
 *
 * Guarantees:
 * - Strictly ONE single LoudnessEnhancer, Equalizer, BassBoost, and optional API 28+
 *   DynamicsProcessing instance per audioSessionId (never competing instances).
 * - Frequency-matched mapping from Onyx's 5 UI bands (60Hz, 230Hz, 910Hz, 3.6kHz, 14kHz)
 *   to every hardware band on 5-, 7-, or 10-band OEM DSPs using logarithmic frequency distance.
 * - Live real-time application whenever Enable, preset, band levels, Bass Boost, or Volume Boost
 *   change, with zero seek or restart required.
 * - Night Mode acoustic curve + API 28+ Multi-Band Compressor (MBC) & Limiter safely guarded
 *   in runCatching so OEM HAL rejections gracefully keep the Night Mode EQ curve active.
 */
@OptIn(UnstableApi::class)
class OnyxAudioEffectManager {

    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var dynamicsProcessingUnsupportedForSession: Boolean = false

    val currentAttachedSessionId: Int
        get() = attachedSessionId

    /**
     * Attaches (or re-attaches when audioSessionId changes) all native audiofx engines
     * and immediately applies [state]. Safe to call on onAudioSessionIdChanged,
     * onPlaybackStateChanged(STATE_READY), onIsPlayingChanged(true), and live UI drags.
     */
    fun attachOrSync(audioSessionId: Int, state: OnyxAudioEffectState) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId <= 0) return

        if (audioSessionId != attachedSessionId) {
            releaseInternal()
            attachedSessionId = audioSessionId
            dynamicsProcessingUnsupportedForSession = false
        }

        if (loudnessEnhancer == null) {
            loudnessEnhancer = runCatching { LoudnessEnhancer(audioSessionId) }.getOrNull()
        }
        if (equalizer == null) {
            equalizer = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
        }
        if (bassBoost == null) {
            bassBoost = runCatching { BassBoost(0, audioSessionId) }.getOrNull()
        }

        applyState(state)
    }

    /**
     * Immediately pushes [state] to all currently attached native audiofx handles.
     */
    fun applyState(state: OnyxAudioEffectState) {
        if (attachedSessionId == C.AUDIO_SESSION_ID_UNSET || attachedSessionId <= 0) return

        applyEqualizerState(state)
        applyBassBoostState(state)
        applyLoudnessEnhancerState(state)
        applyNightModeDynamicsState(state)
    }

    private fun applyEqualizerState(state: OnyxAudioEffectState) {
        val eq = equalizer ?: return
        runCatching {
            val hwBandCount = eq.numberOfBands.toInt().coerceAtLeast(0)
            val range = eq.bandLevelRange
            val minMb = range.getOrElse(0) { (-1500).toShort() }.toInt()
            val maxMb = range.getOrElse(1) { (1500).toShort() }.toInt()

            if (state.eqEnabled && !eq.enabled) {
                eq.enabled = true
            }

            if (hwBandCount > 0 && state.bands.isNotEmpty()) {
                for (hwIdx in 0 until hwBandCount) {
                    val bandShort = hwIdx.toShort()
                    val hwCenterHz = runCatching {
                        (eq.getCenterFreq(bandShort) / 1000).coerceAtLeast(1)
                    }.getOrDefault(
                        state.bands.getOrElse(hwIdx.coerceAtMost(state.bands.lastIndex)) { state.bands.first() }.centerFreqHz
                    )
                    val matchedUiBand = findClosestUiBand(hwCenterHz, state.bands)
                    val targetMb = matchedUiBand.currentLevelMb.coerceIn(minMb, maxMb).toShort()
                    eq.setBandLevel(bandShort, targetMb)
                }
            }

            eq.enabled = state.eqEnabled
        }
    }

    private fun findClosestUiBand(hwCenterHz: Int, uiBands: List<EqBand>): EqBand {
        val hwLog = ln(hwCenterHz.coerceAtLeast(1).toDouble())
        var best = uiBands.first()
        var bestDist = Double.MAX_VALUE
        for (band in uiBands) {
            val uiLog = ln(band.centerFreqHz.coerceAtLeast(1).toDouble())
            val dist = abs(hwLog - uiLog)
            if (dist < bestDist) {
                bestDist = dist
                best = band
            }
        }
        return best
    }

    private fun applyBassBoostState(state: OnyxAudioEffectState) {
        val bb = bassBoost ?: return
        runCatching {
            val clampedStrength = state.bassBoostStrength.coerceIn(0, 1000)
            val shouldEnable = state.eqEnabled && clampedStrength > 0
            if (shouldEnable && !bb.enabled) {
                bb.enabled = true
            }
            if (bb.strengthSupported) {
                bb.setStrength(clampedStrength.toShort())
            } else if (clampedStrength > 0) {
                bb.setStrength(clampedStrength.toShort())
            }
            bb.enabled = shouldEnable
        }
    }

    private fun applyLoudnessEnhancerState(state: OnyxAudioEffectState) {
        val enhancer = loudnessEnhancer ?: return
        runCatching {
            val boostFraction = (state.virtualVolume - 1.0f).coerceAtLeast(0f)
            val boostGainMb = if (state.volumeBoostEnabled) {
                (boostFraction * 1400f).roundToInt()
            } else {
                0
            }
            val drcGainMb = if (state.dialogueDrcEnabled) 500 else 0
            val totalGainMb = boostGainMb + drcGainMb
            val shouldEnable = totalGainMb > 0 && !state.isMuted && state.playbackSpeed >= 0.25f
            enhancer.setTargetGain(totalGainMb)
            enhancer.enabled = shouldEnable
        }
    }

    private fun applyNightModeDynamicsState(state: OnyxAudioEffectState) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return

        val wantNightCompression = state.eqEnabled &&
            state.activePreset == EqPreset.NIGHT_MODE &&
            !state.isMuted &&
            state.playbackSpeed >= 0.25f

        if (!wantNightCompression) {
            runCatching { dynamicsProcessing?.enabled = false }
            return
        }

        if (dynamicsProcessingUnsupportedForSession) return

        if (dynamicsProcessing == null) {
            val created = createNightModeDynamicsProcessing(attachedSessionId)
            if (created == null) {
                dynamicsProcessingUnsupportedForSession = true
                return
            }
            dynamicsProcessing = created
        }

        runCatching {
            dynamicsProcessing?.enabled = true
        }.onFailure {
            dynamicsProcessingUnsupportedForSession = true
            runCatching { dynamicsProcessing?.release() }
            dynamicsProcessing = null
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun createNightModeDynamicsProcessing(audioSessionId: Int): DynamicsProcessing? {
        var created: DynamicsProcessing? = null
        return runCatching {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                1,
                false,
                0,
                true,
                3,
                false,
                0,
                true
            ).build()

            val dp = DynamicsProcessing(0, audioSessionId, config)
            created = dp

            // 3-band Multi-Band Compressor (MBC) tuned for Night Mode:
            // - Band 0 (<= 250 Hz): heavy compression + attenuation to tame explosions/rumble
            // - Band 1 (250 Hz – 3.5 kHz): lifts quiet dialogue while keeping shouts controlled
            // - Band 2 (> 3.5 kHz): smooths sharp transients without losing vocal clarity
            val mbc = DynamicsProcessing.Mbc(true, true, 3)

            mbc.getBand(0).apply {
                setEnabled(true)
                cutoffFrequency = 250f
                attackTime = 6f
                releaseTime = 140f
                ratio = 4.5f
                threshold = -24f
                kneeWidth = 6f
                noiseGateThreshold = -90f
                expanderRatio = 1f
                preGain = 0f
                postGain = -3.5f
            }

            mbc.getBand(1).apply {
                setEnabled(true)
                cutoffFrequency = 3500f
                attackTime = 8f
                releaseTime = 120f
                ratio = 3.0f
                threshold = -28f
                kneeWidth = 6f
                noiseGateThreshold = -90f
                expanderRatio = 1f
                preGain = 3.0f
                postGain = 2.5f
            }

            mbc.getBand(2).apply {
                setEnabled(true)
                cutoffFrequency = 20000f
                attackTime = 5f
                releaseTime = 100f
                ratio = 3.5f
                threshold = -22f
                kneeWidth = 6f
                noiseGateThreshold = -90f
                expanderRatio = 1f
                preGain = 0f
                postGain = -0.5f
            }

            dp.setMbcAllChannelsTo(mbc)

            // Gentle output limiter to prevent sudden loud peaks at night
            val limiter = DynamicsProcessing.Limiter(
                true,
                true,
                0,
                2.0f,
                60.0f,
                6.0f,
                -3.0f,
                0.0f
            )
            dp.setLimiterAllChannelsTo(limiter)
            dp.enabled = true
            dp
        }.onFailure {
            runCatching { created?.release() }
        }.getOrNull()
    }

    fun release() {
        releaseInternal()
    }

    private fun releaseInternal() {
        runCatching { equalizer?.release() }
        equalizer = null
        runCatching { bassBoost?.release() }
        bassBoost = null
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
        runCatching { dynamicsProcessing?.release() }
        dynamicsProcessing = null
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
        dynamicsProcessingUnsupportedForSession = false
    }
}
