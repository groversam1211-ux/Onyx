package com.example.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Real-time software PCM DSP processor extending Media3 [BaseAudioProcessor].
 *
 * Runs directly on decoded PCM frames inside ExoPlayer's [androidx.media3.exoplayer.audio.DefaultAudioSink],
 * completely bypassing unreliable OEM `android.media.audiofx` HALs across all decoders (MediaCodec
 * and NextLib FFmpeg), channel layouts (mono, stereo, 5.1, 7.1), and sample rates (44.1kHz, 48kHz, etc.).
 *
 * Signal chain per sample (all filter states pre-allocated in [onConfigure], zero per-frame allocations):
 * 1. 5-Band RBJ Audio EQ Cookbook Biquad IIR bank:
 *    - Band 0 (`60 Hz`): Low-Shelf
 *    - Band 1 (`230 Hz`): Peaking EQ (Q = 1.0)
 *    - Band 2 (`910 Hz`): Peaking EQ (Q = 1.0)
 *    - Band 3 (`3600 Hz`): Peaking EQ (Q = 1.0)
 *    - Band 4 (`14000 Hz`): High-Shelf
 * 2. Extra Bass Boost Low-Shelf at `80 Hz` (`0%` = `0 dB` .. `100%` = `+10 dB`).
 * 3. Smooth linked-channel Night Mode dynamic range compressor (when `eqEnabled && nightModeEnabled`):
 *    attack ~5ms, release ~120ms, threshold -22 dBFS, 4:1 ratio, +5 dB makeup gain.
 * 4. Volume Boost (`100%`–`200%`) linear gain (`1.0f..2.0f`) + C1-continuous `tanh` soft-clipper above `±0.95f`.
 *
 * Fast bulk buffer pass-through runs whenever `!eqEnabled && volumeBoostPercent <= 100`.
 */
@OptIn(UnstableApi::class)
class OnyxEqualizerAudioProcessor : BaseAudioProcessor() {

    private data class DspParams(
        val eqEnabled: Boolean = false,
        val band0Db: Float = 0f,
        val band1Db: Float = 0f,
        val band2Db: Float = 0f,
        val band3Db: Float = 0f,
        val band4Db: Float = 0f,
        val bassBoostPercent: Float = 0f, // 0f..100f -> 0..+10 dB Low-Shelf at 80 Hz
        val nightModeEnabled: Boolean = false,
        val volumeBoostPercent: Int = 100 // 100..200 -> 1.0f..2.0f linear gain
    )

    @Volatile
    private var targetParams: DspParams = DspParams()

    @Volatile
    private var paramsVersion: Int = 0

    var nightModeEnabled: Boolean
        get() = targetParams.nightModeEnabled
        set(value) {
            val cur = targetParams
            if (cur.nightModeEnabled != value) {
                targetParams = cur.copy(nightModeEnabled = value)
                paramsVersion++
            }
        }

    // Audio-thread-only cached parameters & RBJ biquad coefficients (6 filters: 5 EQ bands + 80Hz Bass Boost)
    private var appliedVersion: Int = -1
    private var coeffSampleRate: Int = 0
    private val b0 = FloatArray(FILTER_COUNT)
    private val b1 = FloatArray(FILTER_COUNT)
    private val b2 = FloatArray(FILTER_COUNT)
    private val a1 = FloatArray(FILTER_COUNT)
    private val a2 = FloatArray(FILTER_COUNT)
    private val filterBypass = BooleanArray(FILTER_COUNT) { true }

    // Pre-allocated Direct Form II Transposed filter states indexed as [filterIdx * channelCount + ch]
    private var z1 = FloatArray(0)
    private var z2 = FloatArray(0)
    private var frameScratch = FloatArray(0)
    private var configuredChannels: Int = 0

    // Audio-thread-only Night Mode compressor envelope & smoothing coefficients
    private var compressorEnvelope: Float = 0f
    private var attackCoeff: Float = 0f
    private var releaseCoeff: Float = 0f

    /**
     * Atomically updates all DSP parameters from the UI/main thread with zero locking on the audio thread.
     */
    fun updateParameters(
        eqEnabled: Boolean,
        bandLevelsDb: FloatArray,
        bassBoostPercent: Float,
        nightModeEnabled: Boolean,
        volumeBoostPercent: Int
    ) {
        val next = DspParams(
            eqEnabled = eqEnabled,
            band0Db = bandLevelsDb.getOrElse(0) { 0f }.coerceIn(MIN_BAND_DB, MAX_BAND_DB),
            band1Db = bandLevelsDb.getOrElse(1) { 0f }.coerceIn(MIN_BAND_DB, MAX_BAND_DB),
            band2Db = bandLevelsDb.getOrElse(2) { 0f }.coerceIn(MIN_BAND_DB, MAX_BAND_DB),
            band3Db = bandLevelsDb.getOrElse(3) { 0f }.coerceIn(MIN_BAND_DB, MAX_BAND_DB),
            band4Db = bandLevelsDb.getOrElse(4) { 0f }.coerceIn(MIN_BAND_DB, MAX_BAND_DB),
            bassBoostPercent = bassBoostPercent.coerceIn(0f, 100f),
            nightModeEnabled = nightModeEnabled,
            volumeBoostPercent = volumeBoostPercent.coerceIn(100, 200)
        )
        if (next != targetParams) {
            targetParams = next
            paramsVersion++
        }
    }

    fun setEqEnabled(enabled: Boolean) {
        val cur = targetParams
        if (cur.eqEnabled != enabled) {
            targetParams = cur.copy(eqEnabled = enabled)
            paramsVersion++
        }
    }

    fun setBandLevelDb(bandIndex: Int, gainDb: Float) {
        val clamped = gainDb.coerceIn(MIN_BAND_DB, MAX_BAND_DB)
        val cur = targetParams
        val next = when (bandIndex) {
            0 -> cur.copy(band0Db = clamped)
            1 -> cur.copy(band1Db = clamped)
            2 -> cur.copy(band2Db = clamped)
            3 -> cur.copy(band3Db = clamped)
            4 -> cur.copy(band4Db = clamped)
            else -> return
        }
        if (next != cur) {
            targetParams = next
            paramsVersion++
        }
    }

    fun setBassBoostPercent(percent: Float) {
        val clamped = percent.coerceIn(0f, 100f)
        val cur = targetParams
        if (cur.bassBoostPercent != clamped) {
            targetParams = cur.copy(bassBoostPercent = clamped)
            paramsVersion++
        }
    }

    fun setVolumeBoostPercent(percent: Int) {
        val clamped = percent.coerceIn(100, 200)
        val cur = targetParams
        if (cur.volumeBoostPercent != clamped) {
            targetParams = cur.copy(volumeBoostPercent = clamped)
            paramsVersion++
        }
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val encoding = inputAudioFormat.encoding
        if (encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        if (inputAudioFormat.channelCount <= 0 || inputAudioFormat.sampleRate <= 0) {
            return AudioProcessor.AudioFormat.NOT_SET
        }

        val ch = inputAudioFormat.channelCount
        if (ch != configuredChannels) {
            configuredChannels = ch
            z1 = FloatArray(FILTER_COUNT * ch)
            z2 = FloatArray(FILTER_COUNT * ch)
            frameScratch = FloatArray(ch)
        } else {
            z1.fill(0f)
            z2.fill(0f)
        }
        compressorEnvelope = 0f

        val sr = inputAudioFormat.sampleRate.toDouble()
        attackCoeff = exp(-1.0 / (NIGHT_ATTACK_SEC * sr)).toFloat()
        releaseCoeff = exp(-1.0 / (NIGHT_RELEASE_SEC * sr)).toFloat()

        // Force coefficient refresh on the next queueInput call for the new sample rate.
        coeffSampleRate = 0
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val position = inputBuffer.position()
        val limit = inputBuffer.limit()
        val remaining = limit - position
        if (remaining <= 0) return

        val params = targetParams
        val version = paramsVersion
        val sampleRate = inputAudioFormat.sampleRate
        val channelCount = inputAudioFormat.channelCount
        val isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT

        // Fast zero-overhead pass-through when EQ is OFF and Volume Boost is at 100%
        if (!params.eqEnabled && params.volumeBoostPercent <= 100) {
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        // Refresh biquad coefficients lock-free whenever any parameter or sample rate changed
        if (version != appliedVersion || coeffSampleRate != sampleRate) {
            recomputeCoefficients(params, sampleRate)
            appliedVersion = version
            coeffSampleRate = sampleRate
        }

        val bytesPerSample = if (isFloat) 4 else 2
        val frameBytes = channelCount * bytesPerSample
        if (frameBytes <= 0) {
            inputBuffer.position(limit)
            return
        }
        val frameCount = remaining / frameBytes
        if (frameCount <= 0) {
            inputBuffer.position(limit)
            return
        }

        val processBytes = frameCount * frameBytes
        val out = replaceOutputBuffer(processBytes)

        val runEq = params.eqEnabled
        val runNightComp = runEq && params.nightModeEnabled
        val volumeGain = (params.volumeBoostPercent / 100f).coerceIn(1.0f, 2.0f)
        val scratch = frameScratch

        var offset = position
        for (frame in 0 until frameCount) {
            var framePeak = 0f

            // 1. Read frame samples, run 5-band EQ + 80Hz Bass Boost biquads per channel
            for (ch in 0 until channelCount) {
                var sample = if (isFloat) {
                    inputBuffer.getFloat(offset)
                } else {
                    inputBuffer.getShort(offset).toFloat() * INV_SHORT_MAX
                }
                offset += bytesPerSample

                if (runEq) {
                    for (f in 0 until FILTER_COUNT) {
                        if (filterBypass[f]) continue
                        val stateIdx = f * channelCount + ch
                        val y = b0[f] * sample + z1[stateIdx]
                        z1[stateIdx] = b1[f] * sample - a1[f] * y + z2[stateIdx]
                        z2[stateIdx] = b2[f] * sample - a2[f] * y
                        sample = y
                    }
                }

                scratch[ch] = sample
                if (runNightComp) {
                    val absS = abs(sample)
                    if (absS > framePeak) framePeak = absS
                }
            }

            // 2. Smooth linked-channel Night Mode dynamic range compressor
            val compGain = if (runNightComp) {
                val env = if (framePeak > compressorEnvelope) {
                    attackCoeff * compressorEnvelope + (1f - attackCoeff) * framePeak
                } else {
                    releaseCoeff * compressorEnvelope + (1f - releaseCoeff) * framePeak
                }
                compressorEnvelope = env
                val envDb = 20f * log10(max(env, 1e-6f))
                val gainReductionDb = if (envDb > NIGHT_THRESHOLD_DB) {
                    (envDb - NIGHT_THRESHOLD_DB) * NIGHT_SLOPE
                } else {
                    0f
                }
                val totalDb = NIGHT_MAKEUP_DB - gainReductionDb
                10.0.pow((totalDb / 20.0)).toFloat()
            } else {
                1.0f
            }

            // 3. Apply compressor gain + Volume Boost linear gain + smooth tanh soft-clipping above ±0.95f
            val combinedGain = compGain * volumeGain
            for (ch in 0 until channelCount) {
                val boosted = scratch[ch] * combinedGain
                val clipped = softClip(boosted)
                if (isFloat) {
                    out.putFloat(clipped)
                } else {
                    val pcm16 = (clipped * SHORT_MAX_F)
                        .roundToInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()
                    out.putShort(pcm16)
                }
            }
        }

        inputBuffer.position(position + processBytes)
        out.flip()
    }

    override fun onFlush() {
        z1.fill(0f)
        z2.fill(0f)
        compressorEnvelope = 0f
    }

    override fun onReset() {
        z1 = FloatArray(0)
        z2 = FloatArray(0)
        frameScratch = FloatArray(0)
        configuredChannels = 0
        compressorEnvelope = 0f
        coeffSampleRate = 0
        appliedVersion = -1
    }

    private fun recomputeCoefficients(params: DspParams, sampleRate: Int) {
        val fs = sampleRate.coerceAtLeast(8000).toDouble()
        // Band 0 (60 Hz): Low-Shelf
        computeLowShelf(index = 0, freqHz = 60.0, gainDb = params.band0Db, fs = fs)
        // Band 1 (230 Hz): Peaking EQ (Q = 1.0)
        computePeakingEq(index = 1, freqHz = 230.0, q = 1.0, gainDb = params.band1Db, fs = fs)
        // Band 2 (910 Hz): Peaking EQ (Q = 1.0)
        computePeakingEq(index = 2, freqHz = 910.0, q = 1.0, gainDb = params.band2Db, fs = fs)
        // Band 3 (3600 Hz): Peaking EQ (Q = 1.0)
        computePeakingEq(index = 3, freqHz = 3600.0, q = 1.0, gainDb = params.band3Db, fs = fs)
        // Band 4 (14000 Hz): High-Shelf
        computeHighShelf(index = 4, freqHz = 14000.0, gainDb = params.band4Db, fs = fs)
        // Filter 5 (80 Hz): Extra Bass Boost Low-Shelf (0% = 0 dB .. 100% = +10 dB)
        val bassDb = (params.bassBoostPercent.coerceIn(0f, 100f) / 100f) * MAX_BASS_BOOST_DB
        computeLowShelf(index = 5, freqHz = 80.0, gainDb = bassDb, fs = fs)
    }

    private fun setBypass(index: Int) {
        filterBypass[index] = true
        b0[index] = 1f
        b1[index] = 0f
        b2[index] = 0f
        a1[index] = 0f
        a2[index] = 0f
    }

    private fun storeNormalized(index: Int, rawB0: Double, rawB1: Double, rawB2: Double, rawA0: Double, rawA1: Double, rawA2: Double) {
        if (abs(rawA0) < 1e-12) {
            setBypass(index)
            return
        }
        val invA0 = 1.0 / rawA0
        b0[index] = (rawB0 * invA0).toFloat()
        b1[index] = (rawB1 * invA0).toFloat()
        b2[index] = (rawB2 * invA0).toFloat()
        a1[index] = (rawA1 * invA0).toFloat()
        a2[index] = (rawA2 * invA0).toFloat()
        filterBypass[index] = false
    }

    private fun computePeakingEq(index: Int, freqHz: Double, q: Double, gainDb: Float, fs: Double) {
        if (abs(gainDb) < BYPASS_GAIN_EPS_DB) {
            setBypass(index)
            return
        }
        val safeFreq = min(freqHz, fs * 0.45)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * safeFreq / fs
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)

        storeNormalized(
            index = index,
            rawB0 = 1.0 + alpha * a,
            rawB1 = -2.0 * cosW0,
            rawB2 = 1.0 - alpha * a,
            rawA0 = 1.0 + alpha / a,
            rawA1 = -2.0 * cosW0,
            rawA2 = 1.0 - alpha / a
        )
    }

    private fun computeLowShelf(index: Int, freqHz: Double, gainDb: Float, fs: Double) {
        if (abs(gainDb) < BYPASS_GAIN_EPS_DB) {
            setBypass(index)
            return
        }
        val safeFreq = min(freqHz, fs * 0.45)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * safeFreq / fs
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        // Shelf slope S = 1.0 -> alpha = sin(w0) / sqrt(2)
        val alpha = sinW0 * INV_SQRT2
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
        val aPlus1 = a + 1.0
        val aMinus1 = a - 1.0

        storeNormalized(
            index = index,
            rawB0 = a * (aPlus1 - aMinus1 * cosW0 + twoSqrtAAlpha),
            rawB1 = 2.0 * a * (aMinus1 - aPlus1 * cosW0),
            rawB2 = a * (aPlus1 - aMinus1 * cosW0 - twoSqrtAAlpha),
            rawA0 = aPlus1 + aMinus1 * cosW0 + twoSqrtAAlpha,
            rawA1 = -2.0 * (aMinus1 + aPlus1 * cosW0),
            rawA2 = aPlus1 + aMinus1 * cosW0 - twoSqrtAAlpha
        )
    }

    private fun computeHighShelf(index: Int, freqHz: Double, gainDb: Float, fs: Double) {
        if (abs(gainDb) < BYPASS_GAIN_EPS_DB) {
            setBypass(index)
            return
        }
        val safeFreq = min(freqHz, fs * 0.45)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * safeFreq / fs
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 * INV_SQRT2
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
        val aPlus1 = a + 1.0
        val aMinus1 = a - 1.0

        storeNormalized(
            index = index,
            rawB0 = a * (aPlus1 + aMinus1 * cosW0 + twoSqrtAAlpha),
            rawB1 = -2.0 * a * (aMinus1 + aPlus1 * cosW0),
            rawB2 = a * (aPlus1 + aMinus1 * cosW0 - twoSqrtAAlpha),
            rawA0 = aPlus1 - aMinus1 * cosW0 + twoSqrtAAlpha,
            rawA1 = 2.0 * (aMinus1 - aPlus1 * cosW0),
            rawA2 = aPlus1 - aMinus1 * cosW0 - twoSqrtAAlpha
        )
    }

    /**
     * C1-continuous soft-clipper: linear below ±0.95f, smooth tanh knee mapping [0.95, +inf) -> [0.95, 1.0).
     */
    private fun softClip(sample: Float): Float {
        val absVal = abs(sample)
        if (absVal <= SOFT_CLIP_KNEE) return sample
        val excess = (absVal - SOFT_CLIP_KNEE) / (1.0f - SOFT_CLIP_KNEE)
        val shaped = SOFT_CLIP_KNEE + (1.0f - SOFT_CLIP_KNEE) * tanh(excess.toDouble()).toFloat()
        return if (sample >= 0f) shaped else -shaped
    }

    private companion object {
        const val FILTER_COUNT = 6 // 5 EQ bands (60, 230, 910, 3600, 14000 Hz) + 1 Bass Boost (80 Hz)
        const val MIN_BAND_DB = -15f
        const val MAX_BAND_DB = 15f
        const val MAX_BASS_BOOST_DB = 10f
        const val BYPASS_GAIN_EPS_DB = 0.05f
        const val SOFT_CLIP_KNEE = 0.95f
        const val SHORT_MAX_F = 32767f
        const val INV_SHORT_MAX = 1f / 32768f
        val INV_SQRT2 = 1.0 / sqrt(2.0)

        // Night Mode smooth dynamic range compressor constants
        const val NIGHT_ATTACK_SEC = 0.005 // ~5 ms
        const val NIGHT_RELEASE_SEC = 0.120 // ~120 ms
        const val NIGHT_THRESHOLD_DB = -22f
        const val NIGHT_RATIO = 4.0f
        const val NIGHT_SLOPE = 1.0f - (1.0f / NIGHT_RATIO) // 0.75 (4:1)
        const val NIGHT_MAKEUP_DB = 5.0f
    }
}
