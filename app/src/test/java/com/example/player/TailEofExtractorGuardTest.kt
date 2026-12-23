package com.example.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import androidx.test.core.app.ApplicationProvider
import com.example.ui.player.mapPlaybackError
import java.io.EOFException
import java.io.IOException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TailEofExtractorGuardTest {

    private class NoOpTrackOutput : TrackOutput {
        override fun format(format: Format) = Unit
        override fun sampleData(
            input: DataReader,
            length: Int,
            allowEndOfInput: Boolean,
            sampleDataPart: Int
        ): Int = length
        override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) = Unit
        override fun sampleMetadata(
            timeUs: Long,
            flags: Int,
            size: Int,
            offset: Int,
            cryptoData: TrackOutput.CryptoData?
        ) = Unit
    }

    private class FakeExtractorOutput : ExtractorOutput {
        private val tracks = mutableMapOf<Int, TrackOutput>()
        override fun track(id: Int, type: Int): TrackOutput =
            tracks.getOrPut(id) { NoOpTrackOutput() }
        override fun endTracks() = Unit
        override fun seekMap(seekMap: SeekMap) = Unit
    }

    private class FakeExtractorInput(
        private var pos: Long,
        private val totalLength: Long,
        private val payload: ByteArray = ByteArray(0),
        private val payloadBaseOffset: Long = 0L
    ) : ExtractorInput {

        fun forcePosition(newPos: Long) {
            pos = newPos
        }

        override fun read(target: ByteArray, offset: Int, length: Int): Int {
            if (length <= 0) return 0
            val rel = (pos - payloadBaseOffset).toInt()
            if (rel < 0 || rel >= payload.size) {
                return C.RESULT_END_OF_INPUT
            }
            val toCopy = minOf(length, payload.size - rel)
            System.arraycopy(payload, rel, target, offset, toCopy)
            pos += toCopy.toLong()
            return toCopy
        }

        override fun readFully(
            target: ByteArray,
            offset: Int,
            length: Int,
            allowEndOfInput: Boolean
        ): Boolean {
            var total = 0
            while (total < length) {
                val read = read(target, offset + total, length - total)
                if (read == C.RESULT_END_OF_INPUT) {
                    if (total == 0 && allowEndOfInput) return false
                    throw EOFException()
                }
                total += read
            }
            return true
        }

        override fun readFully(target: ByteArray, offset: Int, length: Int) {
            readFully(target, offset, length, false)
        }

        override fun skip(length: Int): Int {
            val rel = (pos - payloadBaseOffset).toInt()
            if (rel < 0 || rel >= payload.size) return C.RESULT_END_OF_INPUT
            val toSkip = minOf(length, payload.size - rel)
            pos += toSkip.toLong()
            return toSkip
        }

        override fun skipFully(length: Int, allowEndOfInput: Boolean): Boolean {
            var total = 0
            while (total < length) {
                val skipped = skip(length - total)
                if (skipped == C.RESULT_END_OF_INPUT) {
                    if (total == 0 && allowEndOfInput) return false
                    throw EOFException()
                }
                total += skipped
            }
            return true
        }

        override fun skipFully(length: Int) {
            skipFully(length, false)
        }

        override fun peek(target: ByteArray, offset: Int, length: Int): Int =
            throw UnsupportedOperationException()

        override fun peekFully(
            target: ByteArray,
            offset: Int,
            length: Int,
            allowEndOfInput: Boolean
        ): Boolean = throw UnsupportedOperationException()

        override fun peekFully(target: ByteArray, offset: Int, length: Int) =
            throw UnsupportedOperationException()

        override fun advancePeekPosition(length: Int, allowEndOfInput: Boolean): Boolean =
            throw UnsupportedOperationException()

        override fun advancePeekPosition(length: Int) =
            throw UnsupportedOperationException()

        override fun resetPeekPosition() = Unit
        override fun getPeekPosition(): Long = pos
        override fun getPosition(): Long = pos
        override fun getLength(): Long = totalLength
        override fun <E : Throwable> setRetryPosition(position: Long, e: E) {
            pos = position
        }
    }

    private class ScriptedExtractor(
        private val onRead: (ExtractorInput, ExtractorOutput) -> Int
    ) : Extractor {
        private lateinit var extractorOutput: ExtractorOutput
        override fun sniff(input: ExtractorInput): Boolean = true
        override fun init(output: ExtractorOutput) {
            extractorOutput = output
        }
        override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int =
            onRead(input, extractorOutput)
        override fun seek(position: Long, timeUs: Long) = Unit
        override fun release() = Unit
    }

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun mkvWrapperConvertsTailEofAfterSeekMapAndSampleToEndOfInput() {
        val fileSize = 50L * 1024L * 1024L
        var step = 0
        val delegate = ScriptedExtractor { _, out ->
            if (step == 0) {
                step++
                val track = out.track(1, C.TRACK_TYPE_VIDEO)
                out.endTracks()
                out.seekMap(SeekMap.Unseekable(120_000_000L))
                track.sampleMetadata(1_000_000L, C.BUFFER_FLAG_KEY_FRAME, 100, 0, null)
                Extractor.RESULT_CONTINUE
            } else {
                throw EOFException("trailing MKV element past EOF")
            }
        }
        val wrapper = SeekableMkvFallbackExtractor(
            context = context,
            uri = Uri.parse("file:///movies/big_movie.mkv"),
            delegate = delegate
        )
        wrapper.init(FakeExtractorOutput())
        val input = FakeExtractorInput(pos = fileSize - 512L, totalLength = fileSize)
        val holder = PositionHolder()

        assertEquals(Extractor.RESULT_CONTINUE, wrapper.read(input, holder))
        assertEquals(Extractor.RESULT_END_OF_INPUT, wrapper.read(input, holder))
        wrapper.release()
    }

    @Test
    fun mkvWrapperConvertsEofWhenUpstreamReachedEofEvenIfLengthUnset() {
        var step = 0
        val delegate = ScriptedExtractor { input, out ->
            if (step == 0) {
                step++
                val track = out.track(1, C.TRACK_TYPE_VIDEO)
                out.endTracks()
                out.seekMap(SeekMap.Unseekable(60_000_000L))
                track.sampleMetadata(500_000L, C.BUFFER_FLAG_KEY_FRAME, 64, 0, null)
                Extractor.RESULT_CONTINUE
            } else {
                // Drain until FastBufferedExtractorInput hits upstream RESULT_END_OF_INPUT
                input.readFully(ByteArray(16), 0, 16)
                Extractor.RESULT_CONTINUE
            }
        }
        val wrapper = SeekableMkvFallbackExtractor(
            context = context,
            uri = Uri.parse("content://media/external/video/media/99"),
            delegate = delegate
        )
        wrapper.init(FakeExtractorOutput())
        val input = FakeExtractorInput(
            pos = 0L,
            totalLength = C.LENGTH_UNSET.toLong(),
            payload = ByteArray(8)
        )
        val holder = PositionHolder()

        assertEquals(Extractor.RESULT_CONTINUE, wrapper.read(input, holder))
        assertEquals(Extractor.RESULT_END_OF_INPUT, wrapper.read(input, holder))
        wrapper.release()
    }

    @Test
    fun mkvWrapperRethrowsEofBeforeSeekMapOrSamples() {
        val fileSize = 50L * 1024L * 1024L
        val delegate = ScriptedExtractor { _, out ->
            out.seekMap(SeekMap.Unseekable(120_000_000L))
            throw EOFException("truncated header")
        }
        val wrapper = SeekableMkvFallbackExtractor(
            context = context,
            uri = Uri.parse("file:///movies/corrupt.mkv"),
            delegate = delegate
        )
        wrapper.init(FakeExtractorOutput())
        val input = FakeExtractorInput(pos = fileSize - 1024L, totalLength = fileSize)

        try {
            wrapper.read(input, PositionHolder())
            fail("Expected EOFException before any media sample is delivered")
        } catch (_: EOFException) {
            // Expected
        }
        wrapper.release()
    }

    @Test
    fun mkvWrapperRethrowsEofMidFile() {
        val fileSize = 100L * 1024L * 1024L
        var step = 0
        val delegate = ScriptedExtractor { _, out ->
            if (step == 0) {
                step++
                val track = out.track(1, C.TRACK_TYPE_VIDEO)
                out.endTracks()
                out.seekMap(SeekMap.Unseekable(120_000_000L))
                track.sampleMetadata(1_000_000L, C.BUFFER_FLAG_KEY_FRAME, 100, 0, null)
                Extractor.RESULT_CONTINUE
            } else {
                throw EOFException("mid-file truncation")
            }
        }
        val wrapper = SeekableMkvFallbackExtractor(
            context = context,
            uri = Uri.parse("file:///movies/truncated_mid.mkv"),
            delegate = delegate
        )
        wrapper.init(FakeExtractorOutput())
        val input = FakeExtractorInput(pos = 10L * 1024L * 1024L, totalLength = fileSize)
        val holder = PositionHolder()

        assertEquals(Extractor.RESULT_CONTINUE, wrapper.read(input, holder))
        try {
            wrapper.read(input, holder)
            fail("Expected EOFException mid-file")
        } catch (_: EOFException) {
            // Expected
        }
        wrapper.release()
    }

    @Test
    fun mkvWrapperRecreatesBufferedInputWhenDelegateRepositionedExternally() {
        val data = ByteArray(16) { it.toByte() }
        val rawInput = FakeExtractorInput(pos = 0L, totalLength = data.size.toLong(), payload = data)
        val observed = ByteArray(4)
        var call = 0
        val delegate = ScriptedExtractor { input, _ ->
            call++
            input.readFully(observed, 0, 4)
            Extractor.RESULT_CONTINUE
        }
        val wrapper = SeekableMkvFallbackExtractor(
            context = context,
            uri = Uri.parse("file:///movies/reposition.mkv"),
            delegate = delegate
        )
        wrapper.init(FakeExtractorOutput())
        val holder = PositionHolder()

        wrapper.read(rawInput, holder)
        assertArrayEquals(byteArrayOf(0, 1, 2, 3), observed)

        // Externally reposition the SAME ExtractorInput instance without calling wrapper.seek()
        rawInput.forcePosition(8L)
        wrapper.read(rawInput, holder)
        assertArrayEquals(byteArrayOf(8, 9, 10, 11), observed)
        wrapper.release()
    }

    @Test
    fun fmp4WrapperConvertsTailEofAndRethrowsMidFileEof() {
        val fileSize = 60L * 1024L * 1024L
        var step = 0
        val delegate = ScriptedExtractor { _, out ->
            if (step == 0) {
                step++
                val track = out.track(1, C.TRACK_TYPE_AUDIO)
                out.endTracks()
                out.seekMap(SeekMap.Unseekable(90_000_000L))
                track.sampleMetadata(1_000_000L, C.BUFFER_FLAG_KEY_FRAME, 50, 0, null)
                Extractor.RESULT_CONTINUE
            } else {
                throw EOFException("truncated trailing atom")
            }
        }
        val wrapper = SeekableFmp4ExtractorWrapper(
            context = context,
            uri = Uri.parse("file:///movies/tail_truncated.mp4"),
            delegate = delegate
        )
        wrapper.init(FakeExtractorOutput())
        val tailInput = FakeExtractorInput(pos = fileSize - 2_048L, totalLength = fileSize)
        val holder = PositionHolder()

        assertEquals(Extractor.RESULT_CONTINUE, wrapper.read(tailInput, holder))
        assertEquals(Extractor.RESULT_END_OF_INPUT, wrapper.read(tailInput, holder))

        val midInput = FakeExtractorInput(pos = 5L * 1024L * 1024L, totalLength = fileSize)
        try {
            wrapper.read(midInput, holder)
            fail("Expected EOFException mid-file")
        } catch (_: EOFException) {
            // Expected
        }
        wrapper.release()
    }

    @Test
    fun fastBufferedInputTracksUpstreamEofAndExpectedDelegatePosition() {
        val data = ByteArray(10) { it.toByte() }
        val raw = FakeExtractorInput(pos = 0L, totalLength = data.size.toLong(), payload = data)
        val buffered = FastBufferedExtractorInput(raw)

        assertFalse(buffered.hasReachedUpstreamEof)
        val out = ByteArray(4)
        buffered.readFully(out, 0, 4)
        assertEquals(4L, buffered.position)
        assertEquals(10L, buffered.expectedDelegatePosition)
        assertEquals(raw.position, buffered.expectedDelegatePosition)

        assertFalse(buffered.skipFully(6, allowEndOfInput = true).not())
        assertEquals(10L, buffered.position)
        assertEquals(10L, buffered.expectedDelegatePosition)
        assertFalse(buffered.readFully(ByteArray(1), 0, 1, allowEndOfInput = true))
        assertTrue(buffered.hasReachedUpstreamEof)

        buffered.setRetryPosition(0L, IOException("retry"))
        assertFalse(buffered.hasReachedUpstreamEof)
        assertEquals(0L, buffered.expectedDelegatePosition)
    }

    @Test
    fun mapPlaybackErrorIncludesRootCauseClassName() {
        val root = EOFException("unexpected end of stream")
        val wrapped = IOException("loader failed", root)
        val playbackError = PlaybackException(
            "Source error",
            wrapped,
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED
        )

        val mapped = mapPlaybackError(playbackError)
        assertTrue(mapped.technicalDetails.contains("ERROR_CODE_IO_UNSPECIFIED"))
        assertTrue(mapped.technicalDetails.contains("EOFException: unexpected end of stream"))
    }
}
