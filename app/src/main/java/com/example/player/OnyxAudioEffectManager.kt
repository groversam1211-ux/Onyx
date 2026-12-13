package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.media3.common.C
import com.example.model.EqBand
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Snapshot of Onyx's real-time audio DSP parameters applied atomically to ExoPlayer's live
 * audioSessionId.
 */
data class OnyxAudioDspState(
    val eqEnabled: Boolean,
    val bands: List<EqBand>,
    val bassBoostStrength: Int, // 0..1000 (0%..100%)
    val nightModeActive: Boolean,
    val virtualVolume: Float, // 0f..2.0f (1.0f..2.0f -> 100%..200% boost)
    val isVolumeBoostEnabled: Boolean,
    val dialogueDrcEnabled: Boolean,
    val isMuted: Boolean,
    val playbackSpeed: Float
)

/**
 * Dedicated Android `audiofx` DSP engine bound directly to ExoPlayer's live `audioSessionId`.
 *
 * Guarantees:
 * - Strictly ONE `LoudnessEnhancer`, ONE `Equalizer`, ONE `BassBoost`, and (API 28+) ONE
 *   `DynamicsProcessing` instance per active `audioSessionId`.
 * - Never attaches when `audioSessionId <= 0` or `C.AUDIO_SESSION_ID_UNSET`.
 * - Re-binds cleanly whenever `audioSessionId` changes (e.g. decoder/track/AudioTrack recreation)
 *   and lazily retries any effect that was unavailable before audio output initialized.
 * - Matches each hardware EQ band by its real `getCenterFreq(band)` to the closest UI frequency
 *   (`60Hz`, `230Hz`, `910Hz`, `3.6kHz`, `14kHz`) in log-frequency space so 5-, 7-, and 10-band
 *   OEM HALs all respond audibly and accurately in real time.
 */
class OnyxAudioEffectManager {

    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var dynamicsProcessingUnsupportedOnSession: Boolean = false

    private var lastState: OnyxAudioDspState? = null

    /**
     * Attaches (or re-binds if `audioSessionId` changed) native `audiofx` handles and immediately
     * applies `state` to the live audio session.
     */
    fun attachOrSync(audioSessionId: Int, state: OnyxAudioDspState) {
        lastState = state
        if (!isValidSessionId(audioSessionId)) return

        if (audioSessionId != attachedSessionId) {
            releaseHandlesOnly()
            attachedSessionId = audioSessionId
            dynamicsProcessingUnsupportedOnSession = false
        }

        ensureCoreHandles(audioSessionId)
        applyAllEffects(audioSessionId, state)
    }

    /**
     * Immediately pushes updated DSP values to the currently attached session (attaching or
     * re-binding first if `currentSessionId` is valid and differs from the bound session).
     */
    fun applyState(state: OnyxAudioDspState, currentSessionId: Int) {
        lastState = state
        if (isValidSessionId(currentSessionId)) {
            if (currentSessionId != attachedSessionId) {
                attachOrSync(currentSessionId, state)
                return
            }
            ensureCoreHandles(currentSessionId)
            applyAllEffects(currentSessionId, state)
        } else if (isValidSessionId(attachedSessionId)) {
            applyAllEffects(attachedSessionId, state)
        }
    }

    /**
     * Cleanly releases all native Android `audiofx` handles (safe on player disposal or error).
     */
    fun release() {
        releaseHandlesOnly()
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
        dynamicsProcessingUnsupportedOnSession = false
    }

    private fun isValidSessionId(sessionId: Int): Boolean {
        return sessionId != C.AUDIO_SESSION_ID_UNSET && sessionId > 0
    }

    private fun ensureCoreHandles(sessionId: Int) {
        if (loudnessEnhancer == null) {
            loudnessEnhancer = runCatching { LoudnessEnhancer(sessionId) }.getOrNull()
        }
        if (equalizer == null) {
            equalizer = runCatching { Equalizer(0, sessionId) }.getOrNull()
        }
        if (bassBoost == null) {
            bassBoost = runCatching { BassBoost(0, sessionId) }.getOrNull()
        }
    }

    private fun applyAllEffects(sessionId: Int, state: OnyxAudioDspState) {
        applyEqualizer(state)
        applyBassBoost(state)
        applyLoudnessEnhancer(state)
        applyNightModeDynamics(sessionId, state)
    }

    private fun applyEqualizer(state: OnyxAudioDspState) {
        val eq = equalizer ?: return
        runCatching {
            pushMappedBands(eq, state.bands)
            eq.enabled = state.eqEnabled
            if (state.eqEnabled) {
                // Re-push right after enabling so OEM AudioFlinger HALs that ignore band writes
                // while bypassed immediately latch the live curve without seek/restart.
                pushMappedBands(eq, state.bands)
            }
        }
    }

    private fun pushMappedBands(eq: Equalizer, uiBands: List<EqBand>) {
        if (uiBands.isEmpty()) return
        val hwBandCount = eq.numberOfBands.toInt()
        if (hwBandCount <= 0) return

        val range = eq.bandLevelRange
        val minMb = range.getOrElse(0) { (-1500).toShort() }.toInt()
        val maxMb = range.getOrElse(1) { 1500.toShort() }.toInt()

        val targetFreqsHz = uiBands.map { it.centerFreqHz.coerceAtLeast(20).toDouble() }
        val targetLogFreqs = targetFreqsHz.map { ln(it) }

        for (hwIdx in 0 until hwBandCount) {
            val hwBandShort = hwIdx.toShort()
            val hwCenterMilliHz = runCatching { eq.getCenterFreq(hwBandShort) }.getOrDefault(0)
            val matchedUiBand = if (hwCenterMilliHz > 0) {
                val hwFreqHz = (hwCenterMilliHz / 1000.0).coerceAtLeast(20.0)
                val hwLog = ln(hwFreqHz)
                var bestIdx = 0
                var bestDist = Double.MAX_VALUE
                for (i in targetLogFreqs.indices) {
                    val dist = abs(hwLog - targetLogFreqs[i])
                    if (dist < bestDist) {
                        bestDist = dist
                        bestIdx = i
                    }
                }
                uiBands[bestIdx]
            } else {
                uiBands[hwIdx.coerceIn(0, uiBands.lastIndex)]
            }

            // Convert UI band level (in millibels = dB * 100) cleanly into hardware range.
            val dbValue = matchedUiBand.currentLevelMb / 100f
            val targetMb = (dbValue * 100f).roundToInt().coerceIn(minMb, maxMb).toShort()
            eq.setBandLevel(hwBandShort, targetMb)
        }
    }

    private fun applyBassBoost(state: OnyxAudioDspState) {
        val bb = bassBoost ?: return
        runCatching {
            val clampedStrength = state.bassBoostStrength.coerceIn(0, 1000)
            val shouldEnable = state.eqEnabled && clampedStrength > 0
            bb.setStrength(clampedStrength.toShort())
            bb.enabled = shouldEnable
            if (shouldEnable) {
                bb.setStrength(clampedStrength.toShort())
            }
        }
    }

    private fun applyLoudnessEnhancer(state: OnyxAudioDspState) {
        val enhancer = loudnessEnhancer ?: return
        runCatching {
            val boostFraction = (state.virtualVolume - 1.0f).coerceAtLeast(0f)
            val boostGainMb = if (state.isVolumeBoostEnabled) {
                (boostFraction * 1400f).roundToInt()
            } else {
                0
            }
            val drcGainMb = if (state.dialogueDrcEnabled) 500 else 0
            val totalGainMb = (boostGainMb + drcGainMb).coerceAtLeast(0)
            val shouldEnable = totalGainMb > 0 && !state.isMuted && state.playbackSpeed >= 0.25f
            enhancer.setTargetGain(totalGainMb)
            enhancer.enabled = shouldEnable
        }
    }

    private fun applyNightModeDynamics(sessionId: Int, state: OnyxAudioDspState) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val shouldCompress = state.eqEnabled && state.nightModeActive

        if (!shouldCompress) {
            runCatching {
                dynamicsProcessing?.enabled = false
            }
            return
        }

        if (dynamicsProcessingUnsupportedOnSession) return

        if (dynamicsProcessing == null) {
            val created = runCatching {
                createNightModeDynamicsProcessing(sessionId)
            }.getOrNull()
            if (created == null) {
                dynamicsProcessingUnsupportedOnSession = true
                return
            }
            dynamicsProcessing = created
        }

        runCatching {
            dynamicsProcessing?.enabled = true
        }.onFailure {
            dynamicsProcessingUnsupportedOnSession = true
            runCatching { dynamicsProcessing?.release() }
            dynamicsProcessing = null
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun createNightModeDynamicsProcessing(sessionId: Int): DynamicsProcessing {
        val config = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            /* channelCount = */ 2,
            /* preEqInUse = */ false,
            /* preEqBandCount = */ 0,
            /* mbcInUse = */ true,
            /* mbcBandCount = */ 3,
            /* postEqInUse = */ false,
            /* postEqBandCount = */ 0,
            /* limiterInUse = */ true
        ).build()

        val dp = DynamicsProcessing(0, sessionId, config)

        // 3-Band Multi-Band Compressor tuned for late-night viewing:
        // - Band 0 (<= 250 Hz): tames explosions & bass rumble
        // - Band 1 (250 Hz .. 4000 Hz): compresses loud shouts while lifting quiet spoken dialogue
        // - Band 2 (> 4000 Hz): controls harsh clatter/sibilance
        val mbc = DynamicsProcessing.Mbc(true, true, 3)

        val lowBand = DynamicsProcessing.MbcBand(
            /* enabled = */ true,
            /* cutoffFrequency = */ 250f,
            /* attackTime = */ 8f,
            /* releaseTime = */ 120f,
            /* ratio = */ 4.0f,
            /* threshold = */ -26f,
            /* kneeWidth = */ 6f,
            /* noiseGateThreshold = */ -60f,
            /* expanderRatio = */ 1.0f,
            /* preGain = */ -2.0f,
            /* postGain = */ -2.5f
        )
        val dialogueBand = DynamicsProcessing.MbcBand(
            /* enabled = */ true,
            /* cutoffFrequency = */ 4000f,
            /* attackTime = */ 10f,
            /* releaseTime = */ 140f,
            /* ratio = */ 3.2f,
            /* threshold = */ -28f,
            /* kneeWidth = */ 8f,
            /* noiseGateThreshold = */ -60f,
            /* expanderRatio = */ 1.0f,
            /* preGain = */ 3.0f,
            /* postGain = */ 4.0f
        )
        val highBand = DynamicsProcessing.MbcBand(
            /* enabled = */ true,
            /* cutoffFrequency = */ 20000f,
            /* attackTime = */ 8f,
            /* releaseTime = */ 110f,
            /* ratio = */ 3.5f,
            /* threshold = */ -24f,
            /* kneeWidth = */ 6f,
            /* noiseGateThreshold = */ -60f,
            /* expanderRatio = */ 1.0f,
            /* preGain = */ 0.0f,
            /* postGain = */ 0.5f
        )

        mbc.setBand(0, lowBand)
        mbc.setBand(1, dialogueBand)
        mbc.setBand(2, highBand)
        dp.setMbcAllChannelsTo(mbc)

        // Gentle peak limiter prevents sudden loud spikes (gunshots/explosions) from clipping
        val limiter = DynamicsProcessing.Limiter(
            /* inUse = */ true,
            /* enabled = */ true,
            /* linkGroup = */ 0,
            /* attackTime = */ 3f,
            /* releaseTime = */ 80f,
            /* ratio = */ 10.0f,
            /* threshold = */ -2.5f,
            /* postGain = */ 0.0f
        )
        dp.setLimiterAllChannelsTo(limiter)
        dp.enabled = true
        return dp
    }

    private fun releaseHandlesOnly() {
        runCatching { equalizer?.release() }
        equalizer = null
        runCatching { bassBoost?.release() }
        bassBoost = null
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
        runCatching { dynamicsProcessing?.release() }
        dynamicsProcessing = null
    }
}
