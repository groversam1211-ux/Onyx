package com.example.player

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OnyxMp4BoxProberTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun box(type: String, payload: ByteArray): ByteArray {
        require(type.length == 4)
        val out = ByteArrayOutputStream(8 + payload.size)
        val dos = DataOutputStream(out)
        dos.writeInt(8 + payload.size)
        dos.writeBytes(type)
        dos.write(payload)
        return out.toByteArray()
    }

    private fun concat(vararg chunks: ByteArray): ByteArray {
        val total = chunks.sumOf { it.size }
        val out = ByteArrayOutputStream(total)
        for (c in chunks) out.write(c)
        return out.toByteArray()
    }

    private fun buildMvhd(timescale: Int, duration: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val dos = DataOutputStream(out)
        dos.writeInt(0) // version 0 + flags
        dos.writeInt(0) // creation_time
        dos.writeInt(0) // modification_time
        dos.writeInt(timescale)
        dos.writeInt(duration)
        dos.write(ByteArray(80)) // rate/volume/reserved/matrix/pre_defined/next_track_ID
        return box("mvhd", out.toByteArray())
    }

    private fun buildTrex(trackId: Int, defaultSampleDuration: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val dos = DataOutputStream(out)
        dos.writeInt(0) // version + flags
        dos.writeInt(trackId)
        dos.writeInt(1) // default_sample_description_index
        dos.writeInt(defaultSampleDuration)
        dos.writeInt(0) // default_sample_size
        dos.writeInt(0) // default_sample_flags
        return box("trex", out.toByteArray())
    }

    private fun buildTkhd(trackId: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val dos = DataOutputStream(out)
        dos.writeInt(0) // version 0 + flags
        dos.writeInt(0) // creation
        dos.writeInt(0) // modification
        dos.writeInt(trackId)
        dos.writeInt(0) // reserved
        dos.writeInt(0) // duration
        dos.write(ByteArray(60))
        return box("tkhd", out.toByteArray())
    }

    private fun buildMdhd(timescale: Int, duration: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val dos = DataOutputStream(out)
        dos.writeInt(0) // version 0 + flags
        dos.writeInt(0)
        dos.writeInt(0)
        dos.writeInt(timescale)
        dos.writeInt(duration)
        dos.writeInt(0) // language + pre_defined
        return box("mdhd", out.toByteArray())
    }

    private fun buildHdlr(handler: String): ByteArray {
        val out = ByteArrayOutputStream()
        val dos = DataOutputStream(out)
        dos.writeInt(0) // version + flags
        dos.writeInt(0) // pre_defined
        dos.writeBytes(handler)
        dos.write(ByteArray(12)) // reserved
        dos.writeByte(0) // empty name
        return box("hdlr", out.toByteArray())
    }

    private fun buildStts(sampleCount: Int, sampleDelta: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val dos = DataOutputStream(out)
        dos.writeInt(0) // version + flags
        dos.writeInt(1) // entry_count
        dos.writeInt(sampleCount)
        dos.writeInt(sampleDelta)
        return box("stts", out.toByteArray())
    }

    private fun buildTfhd(trackId: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val dos = DataOutputStream(out)
        dos.writeInt(0) // version + flags (no default_sample_duration -> falls back to trex)
        dos.writeInt(trackId)
        return box("tfhd", out.toByteArray())
    }

    private fun buildTfdtV1(baseMediaDecodeTime: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val dos = DataOutputStream(out)
        dos.writeInt(0x0100_0000) // version 1
        dos.writeLong(baseMediaDecodeTime)
        return box("tfdt", out.toByteArray())
    }

    private fun buildTrun(sampleCount: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val dos = DataOutputStream(out)
        dos.writeInt(0) // version + flags (uses default sample duration from trex)
        dos.writeInt(sampleCount)
        return box("trun", out.toByteArray())
    }

    private fun buildMoof(trackId: Int, baseDecodeTime: Long, sampleCount: Int): ByteArray {
        val traf = box("traf", concat(buildTfhd(trackId), buildTfdtV1(baseDecodeTime), buildTrun(sampleCount)))
        return box("moof", traf)
    }

    @Test
    fun probeSyntheticFragmentedMp4RecoversExactDurationFpsAndMoofOffsets() {
        val videoTimescale = 90_000
        val ticksPerFrame24Fps = 3_750 // 90_000 / 3_750 = 24.0 fps
        val framesPerFragment = 24 // 1.0 second per fragment

        val ftyp = box("ftyp", concat("isom".toByteArray(), ByteArray(4), "iso6".toByteArray(), "mp41".toByteArray()))
        val mvhd = buildMvhd(timescale = 1_000, duration = 0)
        val mvex = box("mvex", buildTrex(trackId = 1, defaultSampleDuration = ticksPerFrame24Fps))
        val mdia = box("mdia", concat(buildMdhd(videoTimescale, 0), buildHdlr("vide")))
        val trak = box("trak", concat(buildTkhd(trackId = 1), mdia))
        val moov = box("moov", concat(mvhd, trak, mvex))

        val moof0 = buildMoof(trackId = 1, baseDecodeTime = 0L, sampleCount = framesPerFragment)
        val mdat0 = box("mdat", ByteArray(2048))
        val moof1 = buildMoof(trackId = 1, baseDecodeTime = 90_000L, sampleCount = framesPerFragment)
        val mdat1 = box("mdat", ByteArray(4096))
        val moof2 = buildMoof(trackId = 1, baseDecodeTime = 180_000L, sampleCount = framesPerFragment)
        val mdat2 = box("mdat", ByteArray(1024))

        val expectedOffset0 = (ftyp.size + moov.size).toLong()
        val expectedOffset1 = expectedOffset0 + moof0.size + mdat0.size
        val expectedOffset2 = expectedOffset1 + moof1.size + mdat1.size

        val file = tempFolder.newFile("synthetic_fmp4.mp4")
        file.writeBytes(concat(ftyp, moov, moof0, mdat0, moof1, mdat1, moof2, mdat2))

        val result = OnyxMp4BoxProber.probe(file)
        assertNotNull(result)
        result!!
        assertTrue(result.isMp4Family)
        assertTrue(result.isFragmented)
        assertTrue(result.needsFmp4Repair)
        assertEquals(0L, result.mvhdDurationMs)
        assertEquals(3_000L, result.realDurationMs)
        assertEquals(24f, result.realFps, 0.01f)

        val seekIndex = result.seekIndex
        assertNotNull(seekIndex)
        seekIndex!!
        assertEquals(3_000_000L, seekIndex.totalDurationUs)
        assertEquals(3, seekIndex.timesUs.size)
        assertEquals(0L, seekIndex.timesUs[0])
        assertEquals(1_000_000L, seekIndex.timesUs[1])
        assertEquals(2_000_000L, seekIndex.timesUs[2])
        assertEquals(expectedOffset0, seekIndex.offsets[0])
        assertEquals(expectedOffset1, seekIndex.offsets[1])
        assertEquals(expectedOffset2, seekIndex.offsets[2])

        val seekMap = Fmp4SeekMap(seekIndex)
        assertTrue(seekMap.isSeekable)
        assertEquals(3_000_000L, seekMap.durationUs)
        val midSeek = seekMap.getSeekPoints(1_500_000L)
        assertEquals(1_000_000L, midSeek.first.timeUs)
        assertEquals(expectedOffset1, midSeek.first.position)
        assertEquals(2_000_000L, midSeek.second.timeUs)
        assertEquals(expectedOffset2, midSeek.second.position)
    }

    @Test
    fun probeNormalMp4TakesFastPathWithNoSeekIndex() {
        val ftyp = box("ftyp", concat("isom".toByteArray(), ByteArray(4), "mp42".toByteArray()))
        val mvhd = buildMvhd(timescale = 1_000, duration = 120_000)
        val stbl = box("stbl", buildStts(sampleCount = 3600, sampleDelta = 1_000))
        val minf = box("minf", stbl)
        val mdia = box("mdia", concat(buildMdhd(30_000, 3_600_000), buildHdlr("vide"), minf))
        val trak = box("trak", concat(buildTkhd(trackId = 1), mdia))
        val moov = box("moov", concat(mvhd, trak))
        val mdat = box("mdat", ByteArray(512))

        val file = tempFolder.newFile("normal_movie.mp4")
        file.writeBytes(concat(ftyp, moov, mdat))

        val result = OnyxMp4BoxProber.probe(file)
        assertNotNull(result)
        result!!
        assertTrue(result.isMp4Family)
        assertFalse(result.isFragmented)
        assertFalse(result.needsFmp4Repair)
        assertEquals(120_000L, result.realDurationMs)
        assertEquals(30f, result.realFps, 0.01f)
        assertNull(result.seekIndex)
    }
}
