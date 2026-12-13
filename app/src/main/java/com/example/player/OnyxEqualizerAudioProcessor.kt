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
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Software real-time 5-band RBJ biquad Equalizer, Bass Boost, Night Mode DRC, and
 * soft-clipped Volume Boost processor running directly on Media3 decoded PCM buffers.
 *
 * Bypasses broken OEM `android.media.audiofx` HAL implementations by processing
 * `C.ENCODING_PCM_16BIT` (and `C.ENCODING_PCM_FLOAT`) samples in-process for any
 * channel count (mono, stereo, 5.1, 7.1, etc.) and sample rate (44.1 kHz, 48 kHz, etc.)
 * with pre-allocated per-channel state arrays and zero per-frame allocations.
 */
@OptIn(UnstableApi::class)
class OnyxEqualizerAudioProcessor : BaseAudioProcessor() {

    private data class FilterParamsSnapshot(
        val version: Int,
        val eqEnabled: Boolean,
        val nightModeEnabled: Boolean,
        val band0Db: Float,
        val band1Db: Float,
        val band2Db: Float,
        val band3Db: Float,
        val band4Db: Float,
        val bassBoostPercent: Int,
        val volumeBoostPercent: Int
    )

    private val paramLock = Any()

    @Volatile
    private var pendingSnapshot = FilterParamsSnapshot(
        version = 0,
        eqEnabled = false,
        nightModeEnabled = false,
        band0Db = 0f,
        band1Db = 0f,
        band2Db = 0f,
        band3Db = 0f,
        band4Db = 0f,
        bassBoostPercent = 0,
        volumeBoostPercent = 100
    )

    var eqEnabled: Boolean
        get() = pendingSnapshot.eqEnabled
        set(value) {
            synchronized(paramLock) {
                val cur = pendingSnapshot
                if (cur.eqEnabled != value) {
                    pendingSnapshot = cur.copy(version = cur.version + 1, eqEnabled = value)
                }
            }
        }

    var nightModeEnabled: Boolean
        get() = pendingSnapshot.nightModeEnabled
        set(value) {
            synchronized(paramLock) {
                val cur = pendingSnapshot
                if (cur.nightModeEnabled != value) {
                    pendingSnapshot = cur.copy(version = cur.version + 1, nightModeEnabled = value)
                }
            }
        }

    var bassBoostPercent: Int
        get() = pendingSnapshot.bassBoostPercent
        set(value) {
            val clamped = value.coerceIn(0, 100)
            synchronized(paramLock) {
                val cur = pendingSnapshot
                if (cur.bassBoostPercent != clamped) {
                    pendingSnapshot = cur.copy(version = cur.version + 1, bassBoostPercent = clamped)
                }
            }
        }

    var volumeBoostPercent: Int
        get() = pendingSnapshot.volumeBoostPercent
        set(value) {
            val clamped = value.coerceIn(100, 200)
            synchronized(paramLock) {
                val cur = pendingSnapshot
                if (cur.volumeBoostPercent != clamped) {
                    pendingSnapshot = cur.copy(version = cur.version + 1, volumeBoostPercent = clamped)
                }
            }
        }

    fun setBandGainDb(bandIndex: Int, gainDb: Float) {
        if (bandIndex !in 0 until NUM_EQ_BANDS) return
        val clamped = gainDb.coerceIn(MIN_BAND_DB, MAX_BAND_DB)
        synchronized(paramLock) {
            val cur = pendingSnapshot
            val next = when (bandIndex) {
                0 -> if (cur.band0Db == clamped) cur else cur.copy(version = cur.version + 1, band0Db = clamped)
                1 -> if (cur.band1Db == clamped) cur else cur.copy(version = cur.version + 1, band1Db = clamped)
                2 -> if (cur.band2Db == clamped) cur else cur.copy(version = cur.version + 1, band2Db = clamped)
                3 -> if (cur.band3Db == clamped) cur else cur.copy(version = cur.version + 1, band3Db = clamped)
                4 -> if (cur.band4Db == clamped) cur else cur.copy(version = cur.version + 1, band4Db = clamped)
                else -> cur
            }
            pendingSnapshot = next
        }
    }

    fun setBandGainsDb(gainsDb: FloatArray) {
        val g0 = gainsDb.getOrElse(0) { 0f }.coerceIn(MIN_BAND_DB, MAX_BAND_DB)
        val g1 = gainsDb.getOrElse(1) { 0f }.coerceIn(MIN_BAND_DB, MAX_BAND_DB)
        val g2 = gainsDb.getOrElse(2) { 0f }.coerceIn(MIN_BAND_DB, MAX_BAND_DB)
        val g3 = gainsDb.getOrElse(3) { 0f }.coerceIn(MIN_BAND_DB, MAX_BAND_DB)
        val g4 = gainsDb.getOrElse(4) { 0f }.coerceIn(MIN_BAND_DB, MAX_BAND_DB)
        synchronized(paramLock) {
            val cur = pendingSnapshot
            if (cur.band0Db != g0 || cur.band1Db != g1 || cur.band2Db != g2 ||
                cur.band3Db != g3 || cur.band4Db != g4
            ) {
                pendingSnapshot = cur.copy(
                    version = cur.version + 1,
                    band0Db = g0,
                    band1Db = g1,
                    band2Db = g2,
                    band3Db = g3,
                    band4Db = g4
                )
            }
        }
    }

    fun updateAll(
        enabled: Boolean,
        bandGainsDb: FloatArray,
        bassBoostPercent: Int,
        volumeBoostPercent: Int,
        nightModeEnabled: Boolean = this.nightModeEnabled
    ) {
        val g0 = bandGainsDb.getOrElse(0) { 0f }.coerceIn(MIN_BAND_DB, MAX_BAND_DB)
        val g1 = bandGainsDb.getOrElse(1) { 0f }.coerceIn(MIN_BAND_DB, MAX_BAND_DB)
        val g2 = bandGainsDb.getOrElse(2) { 0f }.coerceIn(MIN_BAND_DB, MAX_BAND_DB)
        val g3 = bandGainsDb.getOrElse(3) { 0f }.coerceIn(MIN_BAND_DB, MAX_BAND_DB)
        val g4 = bandGainsDb.getOrElse(4) { 0f }.coerceIn(MIN_BAND_DB, MAX_BAND_DB)
        val clampedBass = bassBoostPercent.coerceIn(0, 100)
        val clampedVol = volumeBoostPercent.coerceIn(100, 200)
        synchronized(paramLock) {
            val cur = pendingSnapshot
            if (cur.eqEnabled != enabled ||
                cur.nightModeEnabled != nightModeEnabled ||
                cur.band0Db != g0 ||
                cur.band1Db != g1 ||
                cur.band2Db != g2 ||
                cur.band3Db != g3 ||
                cur.band4Db != g4 ||
                cur.bassBoostPercent != clampedBass ||
                cur.volumeBoostPercent != clampedVol
            ) {
                pendingSnapshot = FilterParamsSnapshot(
                    version = cur.version + 1,
                    eqEnabled = enabled,
                    nightModeEnabled = nightModeEnabled,
                    band0Db = g0,
                    band1Db = g1,
                    band2Db = g2,
                    band3Db = g3,
                    band4Db = g4,
                    bassBoostPercent = clampedBass,
                    volumeBoostPercent = clampedVol
                )
            }
        }
    }

    // Audio-thread-only DSP state (pre-allocated in onConfigure, zero allocations in queueInput)
    private var configuredSampleRate: Int = 0
    private var configuredChannelCount: Int = 0
    private var configuredEncoding: Int = C.ENCODING_INVALID

    private var appliedSnapshotVersion: Int = -1
    private var coeffsDirty: Boolean = true
    private var wasProcessingActive: Boolean = false
    private var wasEqActive: Boolean = false

    // Normalized biquad coefficients for 6 stages (Bands 0..4 + 80 Hz Bass Boost)
    private val b0 = FloatArray(NUM_STAGES) { 1f }
    private val b1 = FloatArray(NUM_STAGES)
    private val b2 = FloatArray(NUM_STAGES)
    private val a1 = FloatArray(NUM_STAGES)
    private val a2 = FloatArray(NUM_STAGES)
    private val stageActive = BooleanArray(NUM_STAGES)

    // Per-channel Transposed Direct Form II delay states: indexed by [channel * NUM_STAGES + stage]
    private var z1 = FloatArray(0)
    private var z2 = FloatArray(0)
    private var frameSamples = FloatArray(0)

    // Night Mode dynamic range compressor state (linked-channel feed-forward)
    private var compAttackCoeff: Float = 0f
    private var compReleaseCoeff: Float = 0f
    private var gainSmoothCoeff: Float = 1f
    private var compEnvelope: Float = 0f
    private var currentCompGain: Float = 1f
    private var currentLinearGain: Float = 1f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val encoding = inputAudioFormat.encoding
        if ((encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT) ||
            inputAudioFormat.sampleRate <= 0 ||
            inputAudioFormat.channelCount <= 0
        ) {
            return AudioProcessor.AudioFormat.NOT_SET
        }

        configuredSampleRate = inputAudioFormat.sampleRate
        configuredChannelCount = inputAudioFormat.channelCount
        configuredEncoding = encoding

        val neededStates = configuredChannelCount * NUM_STAGES
        if (z1.size != neededStates) {
            z1 = FloatArray(neededStates)
            z2 = FloatArray(neededStates)
        } else {
            z1.fill(0f)
            z2.fill(0f)
        }
        if (frameSamples.size != configuredChannelCount) {
            frameSamples = FloatArray(configuredChannelCount)
        }

        val fs = configuredSampleRate.toDouble()
        compAttackCoeff = exp(-1.0 / (DRC_ATTACK_SEC * fs)).toFloat()
        compReleaseCoeff = exp(-1.0 / (DRC_RELEASE_SEC * fs)).toFloat()
        gainSmoothCoeff = (1.0 - exp(-1.0 / (GAIN_SMOOTH_SEC * fs))).toFloat()
        compEnvelope = 0f
        currentCompGain = 1f
        currentLinearGain = 1f
        wasProcessingActive = false
        wasEqActive = false
        coeffsDirty = true

        // Always stay active in the AudioProcessingPipeline so toggling EQ or dragging
        // any slider mid-playback takes effect immediately on the next PCM buffer.
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val position = inputBuffer.position()
        val limit = inputBuffer.limit()
        val remaining = limit - position
        if (remaining <= 0) return

        val snap = pendingSnapshot
        val eqActive = snap.eqEnabled
        val volBoostPercent = snap.volumeBoostPercent

        // Fast pass-through when EQ is off and Volume Boost is at or below 100%
        if (!eqActive && volBoostPercent <= 100) {
            if (wasProcessingActive) {
                clearDspDelayStates()
                wasProcessingActive = false
                wasEqActive = false
            }
            val outputBuffer = replaceOutputBuffer(remaining)
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        val channels = configuredChannelCount
        val isFloat = configuredEncoding == C.ENCODING_PCM_FLOAT
        val bytesPerSample = if (isFloat) 4 else 2
        val frameBytes = channels * bytesPerSample
        if (channels <= 0 || frameBytes <= 0) {
            inputBuffer.position(limit)
            return
        }

        val frameCount = remaining / frameBytes
        if (frameCount <= 0) {
            inputBuffer.position(limit)
            return
        }

        if (wasEqActive && !eqActive) {
            clearBiquadDelayStates()
            compEnvelope = 0f
            currentCompGain = 1f
        }
        wasProcessingActive = true
        wasEqActive = eqActive

        if (coeffsDirty || appliedSnapshotVersion != snap.version) {
            recalculateCoefficients(snap)
            appliedSnapshotVersion = snap.version
            coeffsDirty = false
        }

        val processBytes = frameCount * frameBytes
        val end = position + processBytes
        val outputBuffer = replaceOutputBuffer(processBytes)

        val drcActive = eqActive && snap.nightModeEnabled
        val targetLinearGain = volBoostPercent.coerceIn(100, 200) / 100f
        val smoothCoeff = gainSmoothCoeff
        val attackCoeff = compAttackCoeff
        val releaseCoeff = compReleaseCoeff

        val b0Arr = b0
        val b1Arr = b1
        val b2Arr = b2
        val a1Arr = a1
        val a2Arr = a2
        val activeArr = stageActive
        val z1Arr = z1
        val z2Arr = z2
        val frameBuf = frameSamples

        var env = compEnvelope
        var compGain = currentCompGain
        var linGain = currentLinearGain
        var idx = position

        if (!isFloat) {
            while (idx < end) {
                var framePeak = 0f
                for (ch in 0 until channels) {
                    var sample = inputBuffer.getShort(idx + ch * 2).toFloat() * PCM16_TO_FLOAT
                    if (eqActive) {
                        val chBase = ch * NUM_STAGES
                        for (s in 0 until NUM_STAGES) {
                            if (activeArr[s]) {
                                val stateIdx = chBase + s
                                val y = b0Arr[s] * sample + z1Arr[stateIdx]
                                z1Arr[stateIdx] = b1Arr[s] * sample - a1Arr[s] * y + z2Arr[stateIdx]
                                z2Arr[stateIdx] = b2Arr[s] * sample - a2Arr[s] * y
                                sample = y
                            }
                        }
                    }
                    frameBuf[ch] = sample
                    if (drcActive) {
                        val absVal = abs(sample)
                        if (absVal > framePeak) framePeak = absVal
                    }
                }

                val targetCompGain = if (drcActive) {
                    val coeff = if (framePeak > env) attackCoeff else releaseCoeff
                    env = coeff * env + (1f - coeff) * framePeak
                    val reduction = if (env > DRC_THRESHOLD_LIN) {
                        val ratio = DRC_THRESHOLD_LIN / env
                        // 4:1 ratio -> exponent (1 - 1/4) = 0.75 -> sqrt(ratio * sqrt(ratio))
                        sqrt(ratio * sqrt(ratio))
                    } else {
                        1f
                    }
                    reduction * DRC_MAKEUP_LIN
                } else {
                    1f
                }

                compGain += smoothCoeff * (targetCompGain - compGain)
                linGain += smoothCoeff * (targetLinearGain - linGain)
                val totalGain = compGain * linGain

                for (ch in 0 until channels) {
                    val outSample = softClip(frameBuf[ch] * totalGain)
                    val pcm16 = (outSample * FLOAT_TO_PCM16).roundToInt().coerceIn(-32768, 32767)
                    outputBuffer.putShort(pcm16.toShort())
                }

                idx += frameBytes
            }
        } else {
            while (idx < end) {
                var framePeak = 0f
                for (ch in 0 until channels) {
                    var sample = inputBuffer.getFloat(idx + ch * 4)
                    if (eqActive) {
                        val chBase = ch * NUM_STAGES
                        for (s in 0 until NUM_STAGES) {
                            if (activeArr[s]) {
                                val stateIdx = chBase + s
                                val y = b0Arr[s] * sample + z1Arr[stateIdx]
                                z1Arr[stateIdx] = b1Arr[s] * sample - a1Arr[s] * y + z2Arr[stateIdx]
                                z2Arr[stateIdx] = b2Arr[s] * sample - a2Arr[s] * y
                                sample = y
                            }
                        }
                    }
                    frameBuf[ch] = sample
                    if (drcActive) {
                        val absVal = abs(sample)
                        if (absVal > framePeak) framePeak = absVal
                    }
                }

                val targetCompGain = if (drcActive) {
                    val coeff = if (framePeak > env) attackCoeff else releaseCoeff
                    env = coeff * env + (1f - coeff) * framePeak
                    val reduction = if (env > DRC_THRESHOLD_LIN) {
                        val ratio = DRC_THRESHOLD_LIN / env
                        sqrt(ratio * sqrt(ratio))
                    } else {
                        1f
                    }
                    reduction * DRC_MAKEUP_LIN
                } else {
                    1f
                }

                compGain += smoothCoeff * (targetCompGain - compGain)
                linGain += smoothCoeff * (targetLinearGain - linGain)
                val totalGain = compGain * linGain

                for (ch in 0 until channels) {
                    outputBuffer.putFloat(softClip(frameBuf[ch] * totalGain))
                }

                idx += frameBytes
            }
        }

        // Flush denormals once per buffer (zero branch cost per sample)
        compEnvelope = if (abs(env) < DENORMAL_FLOOR) 0f else env
        currentCompGain = compGain
        currentLinearGain = linGain
        for (i in z1Arr.indices) {
            if (abs(z1Arr[i]) < DENORMAL_FLOOR) z1Arr[i] = 0f
            if (abs(z2Arr[i]) < DENORMAL_FLOOR) z2Arr[i] = 0f
        }

        inputBuffer.position(end)
        outputBuffer.flip()
    }

    override fun onFlush() {
        super.onFlush()
        clearDspDelayStates()
        wasProcessingActive = false
        wasEqActive = false
    }

    override fun onReset() {
        super.onReset()
        clearDspDelayStates()
        wasProcessingActive = false
        wasEqActive = false
        configuredSampleRate = 0
        configuredChannelCount = 0
        configuredEncoding = C.ENCODING_INVALID
        coeffsDirty = true
    }

    private fun clearBiquadDelayStates() {
        z1.fill(0f)
        z2.fill(0f)
    }

    private fun clearDspDelayStates() {
        clearBiquadDelayStates()
        compEnvelope = 0f
        currentCompGain = 1f
        currentLinearGain = 1f
    }

    private fun recalculateCoefficients(snap: FilterParamsSnapshot) {
        val sampleRate = configuredSampleRate
        if (sampleRate <= 0) return
        val fs = sampleRate.toDouble()

        // Band 0 (60 Hz): Low-Shelf
        configureLowShelf(stage = 0, freqHz = BAND_0_FREQ_HZ, gainDb = snap.band0Db, fs = fs)
        // Band 1 (230 Hz): Peaking EQ (Q = 1.0)
        configurePeaking(stage = 1, freqHz = BAND_1_FREQ_HZ, gainDb = snap.band1Db, q = PEAKING_Q, fs = fs)
        // Band 2 (910 Hz): Peaking EQ (Q = 1.0)
        configurePeaking(stage = 2, freqHz = BAND_2_FREQ_HZ, gainDb = snap.band2Db, q = PEAKING_Q, fs = fs)
        // Band 3 (3600 Hz): Peaking EQ (Q = 1.0)
        configurePeaking(stage = 3, freqHz = BAND_3_FREQ_HZ, gainDb = snap.band3Db, q = PEAKING_Q, fs = fs)
        // Band 4 (14000 Hz): High-Shelf
        configureHighShelf(stage = 4, freqHz = BAND_4_FREQ_HZ, gainDb = snap.band4Db, fs = fs)
        // Extra Bass Boost (80 Hz): Low-Shelf (0% = 0 dB to 100% = +10 dB)
        val bassDb = (snap.bassBoostPercent.coerceIn(0, 100) / 100f) * MAX_BASS_BOOST_DB
        configureLowShelf(stage = BASS_BOOST_STAGE, freqHz = BASS_BOOST_FREQ_HZ, gainDb = bassDb, fs = fs)
    }

    private fun setIdentityStage(stage: Int) {
        val wasActive = stageActive[stage]
        stageActive[stage] = false
        b0[stage] = 1f
        b1[stage] = 0f
        b2[stage] = 0f
        a1[stage] = 0f
        a2[stage] = 0f
        if (wasActive && configuredChannelCount > 0) {
            for (ch in 0 until configuredChannelCount) {
                val stateIdx = ch * NUM_STAGES + stage
                if (stateIdx < z1.size) {
                    z1[stateIdx] = 0f
                    z2[stateIdx] = 0f
                }
            }
        }
    }

    private fun configurePeaking(stage: Int, freqHz: Double, gainDb: Float, q: Double, fs: Double) {
        if (abs(gainDb) < GAIN_EPSILON_DB) {
            setIdentityStage(stage)
            return
        }
        val maxFreq = (fs * 0.45).coerceAtLeast(20.0)
        val f0 = freqHz.coerceIn(20.0, maxFreq)
        val a = 10.0.pow(gainDb.toDouble() / 40.0)
        val w0 = 2.0 * PI * f0 / fs
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * q)

        val rawB0 = 1.0 + alpha * a
        val rawB1 = -2.0 * cosW0
        val rawB2 = 1.0 - alpha * a
        val rawA0 = 1.0 + alpha / a
        val rawA1 = -2.0 * cosW0
        val rawA2 = 1.0 - alpha / a

        storeNormalized(stage, rawB0, rawB1, rawB2, rawA0, rawA1, rawA2)
    }

    private fun configureLowShelf(stage: Int, freqHz: Double, gainDb: Float, fs: Double) {
        if (abs(gainDb) < GAIN_EPSILON_DB) {
            setIdentityStage(stage)
            return
        }
        val maxFreq = (fs * 0.45).coerceAtLeast(20.0)
        val f0 = freqHz.coerceIn(20.0, maxFreq)
        val a = 10.0.pow(gainDb.toDouble() / 40.0)
        val w0 = 2.0 * PI * f0 / fs
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        // RBJ Low-Shelf with shelf slope S = 1.0 -> alpha = sin(w0) / sqrt(2)
        val alpha = sinW0 / SQRT_2
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val rawB0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)
        val rawB1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
        val rawB2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)
        val rawA0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
        val rawA1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
        val rawA2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha

        storeNormalized(stage, rawB0, rawB1, rawB2, rawA0, rawA1, rawA2)
    }

    private fun configureHighShelf(stage: Int, freqHz: Double, gainDb: Float, fs: Double) {
        if (abs(gainDb) < GAIN_EPSILON_DB) {
            setIdentityStage(stage)
            return
        }
        val maxFreq = (fs * 0.45).coerceAtLeast(20.0)
        val f0 = freqHz.coerceIn(20.0, maxFreq)
        val a = 10.0.pow(gainDb.toDouble() / 40.0)
        val w0 = 2.0 * PI * f0 / fs
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        // RBJ High-Shelf with shelf slope S = 1.0 -> alpha = sin(w0) / sqrt(2)
        val alpha = sinW0 / SQRT_2
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val rawB0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)
        val rawB1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
        val rawB2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)
        val rawA0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
        val rawA1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
        val rawA2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha

        storeNormalized(stage, rawB0, rawB1, rawB2, rawA0, rawA1, rawA2)
    }

    private fun storeNormalized(
        stage: Int,
        rawB0: Double,
        rawB1: Double,
        rawB2: Double,
        rawA0: Double,
        rawA1: Double,
        rawA2: Double
    ) {
        if (abs(rawA0) < 1e-12 || !rawA0.isFinite()) {
            setIdentityStage(stage)
            return
        }
        val invA0 = 1.0 / rawA0
        b0[stage] = (rawB0 * invA0).toFloat()
        b1[stage] = (rawB1 * invA0).toFloat()
        b2[stage] = (rawB2 * invA0).toFloat()
        a1[stage] = (rawA1 * invA0).toFloat()
        a2[stage] = (rawA2 * invA0).toFloat()
        stageActive[stage] = true
    }

    /**
     * C1-continuous tanh soft-clipper: completely linear below ±0.95f and smoothly
     * asymptotic to ±1.0f above ±0.95f so boosted audio never hard-clips or crackles.
     */
    private fun softClip(sample: Float): Float {
        if (sample <= SOFT_CLIP_KNEE && sample >= -SOFT_CLIP_KNEE) {
            return sample
        }
        if (!sample.isFinite()) {
            return if (sample.isNaN()) 0f else if (sample > 0f) 1f else -1f
        }
        return if (sample > SOFT_CLIP_KNEE) {
            val excess = (sample - SOFT_CLIP_KNEE) * INV_SOFT_CLIP_HEADROOM
            SOFT_CLIP_KNEE + SOFT_CLIP_HEADROOM * tanh(excess)
        } else {
            val excess = (-sample - SOFT_CLIP_KNEE) * INV_SOFT_CLIP_HEADROOM
            -SOFT_CLIP_KNEE - SOFT_CLIP_HEADROOM * tanh(excess)
        }
    }

    companion object {
        private const val NUM_EQ_BANDS = 5
        private const val BASS_BOOST_STAGE = 5
        private const val NUM_STAGES = 6

        private const val BAND_0_FREQ_HZ = 60.0
        private const val BAND_1_FREQ_HZ = 230.0
        private const val BAND_2_FREQ_HZ = 910.0
        private const val BAND_3_FREQ_HZ = 3600.0
        private const val BAND_4_FREQ_HZ = 14000.0
        private const val BASS_BOOST_FREQ_HZ = 80.0
        private const val PEAKING_Q = 1.0
        private val SQRT_2 = sqrt(2.0)

        private const val MIN_BAND_DB = -15f
        private const val MAX_BAND_DB = 15f
        private const val MAX_BASS_BOOST_DB = 10f
        private const val GAIN_EPSILON_DB = 0.01f

        private const val DRC_ATTACK_SEC = 0.005
        private const val DRC_RELEASE_SEC = 0.120
        private const val GAIN_SMOOTH_SEC = 0.005
        private val DRC_THRESHOLD_LIN = 10.0.pow(-22.0 / 20.0).toFloat()
        private val DRC_MAKEUP_LIN = 10.0.pow(5.0 / 20.0).toFloat()

        private const val SOFT_CLIP_KNEE = 0.95f
        private const val SOFT_CLIP_HEADROOM = 1.0f - SOFT_CLIP_KNEE
        private const val INV_SOFT_CLIP_HEADROOM = 1.0f / SOFT_CLIP_HEADROOM

        private const val PCM16_TO_FLOAT = 1.0f / 32768.0f
        private const val FLOAT_TO_PCM16 = 32767.0f
        private const val DENORMAL_FLOOR = 1e-18f
    }
}
