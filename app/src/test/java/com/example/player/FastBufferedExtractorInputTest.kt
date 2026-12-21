package com.example.player

import androidx.media3.common.C
import androidx.media3.extractor.ExtractorInput
import java.io.EOFException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class FastBufferedExtractorInputTest {

    private class ByteArrayExtractorInput(
        private val data: ByteArray,
        private val maxReadChunk: Int = Int.MAX_VALUE
    ) : ExtractorInput {
        private var readPos = 0
        private var peekPos = 0

        var delegateReadCalls = 0
            private set
        var delegateSkipCalls = 0
            private set
        var lastRetryPosition: Long = -1L
            private set

        override fun read(target: ByteArray, offset: Int, length: Int): Int {
            delegateReadCalls++
            if (length == 0) {
                peekPos = readPos
                return 0
            }
            val remaining = data.size - readPos
            if (remaining <= 0) {
                return C.RESULT_END_OF_INPUT
            }
            val toRead = minOf(length, remaining, maxReadChunk)
            System.arraycopy(data, readPos, target, offset, toRead)
            readPos += toRead
            peekPos = readPos
            return toRead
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
            delegateSkipCalls++
            if (length == 0) {
                peekPos = readPos
                return 0
            }
            val remaining = data.size - readPos
            if (remaining <= 0) {
                return C.RESULT_END_OF_INPUT
            }
            val toSkip = minOf(length, remaining)
            readPos += toSkip
            peekPos = readPos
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

        override fun peek(target: ByteArray, offset: Int, length: Int): Int {
            throw UnsupportedOperationException("FastBufferedExtractorInput should not call delegate.peek")
        }

        override fun peekFully(
            target: ByteArray,
            offset: Int,
            length: Int,
            allowEndOfInput: Boolean
        ): Boolean {
            throw UnsupportedOperationException("FastBufferedExtractorInput should not call delegate.peekFully")
        }

        override fun peekFully(target: ByteArray, offset: Int, length: Int) {
            throw UnsupportedOperationException("FastBufferedExtractorInput should not call delegate.peekFully")
        }

        override fun advancePeekPosition(length: Int, allowEndOfInput: Boolean): Boolean {
            throw UnsupportedOperationException("FastBufferedExtractorInput should not call delegate.advancePeekPosition")
        }

        override fun advancePeekPosition(length: Int) {
            throw UnsupportedOperationException("FastBufferedExtractorInput should not call delegate.advancePeekPosition")
        }

        override fun resetPeekPosition() {
            peekPos = readPos
        }

        override fun getPeekPosition(): Long = peekPos.toLong()

        override fun getPosition(): Long = readPos.toLong()

        override fun getLength(): Long = data.size.toLong()

        override fun <E : Throwable> setRetryPosition(position: Long, e: E) {
            lastRetryPosition = position
            readPos = position.toInt()
            peekPos = readPos
            throw e
        }
    }

    private fun patternBytes(size: Int): ByteArray =
        ByteArray(size) { i -> ((i * 31 + 17) and 0xFF).toByte() }

    @Test
    fun oneByteReadFullyCollapsesDelegateReadsAcross64KbBoundaries() {
        val size = 130 * 1024
        val data = patternBytes(size)
        val delegate = ByteArrayExtractorInput(data)
        val buffered = FastBufferedExtractorInput(delegate)
        val out = ByteArray(size)
        val oneByte = ByteArray(1)

        for (i in 0 until size) {
            buffered.readFully(oneByte, 0, 1)
            out[i] = oneByte[0]
        }

        assertArrayEquals(data, out)
        assertEquals(size.toLong(), buffered.position)
        assertEquals(size.toLong(), buffered.peekPosition)
        assertEquals(size.toLong(), buffered.length)
        assertTrue(
            "Expected <= 3 delegate reads for 130 KB of 1-byte reads, got ${delegate.delegateReadCalls}",
            delegate.delegateReadCalls <= 3
        )
    }

    @Test
    fun mixedReadAndReadFullyIncludingLargeBypass() {
        val size = 180_000
        val data = patternBytes(size)
        val delegate = ByteArrayExtractorInput(data, maxReadChunk = 40_000)
        val buffered = FastBufferedExtractorInput(delegate)
        val out = ByteArray(size)
        var offset = 0

        // 0-byte read
        assertEquals(0, buffered.read(ByteArray(4), 0, 0))
        // 1-byte, 5-byte, 8-byte, 12-byte reads
        val sizes = intArrayOf(1, 5, 8, 12, 3, 7, 1, 64, 4096)
        for (len in sizes) {
            buffered.readFully(out, offset, len)
            offset += len
        }
        // Drain rest of current 64 KB chunk via read()
        while (offset < 65_536) {
            val got = buffered.read(out, offset, minOf(100, 65_536 - offset))
            assertTrue(got > 0)
            offset += got
        }
        // Large read (>= 64 KB) bypasses buffer
        val largeLen = 70_000
        buffered.readFully(out, offset, largeLen)
        offset += largeLen

        // Remainder using mixed read()
        while (offset < size) {
            val got = buffered.read(out, offset, minOf(9_999, size - offset))
            assertTrue(got > 0)
            offset += got
        }

        assertEquals(C.RESULT_END_OF_INPUT, buffered.read(ByteArray(1), 0, 1))
        assertArrayEquals(data, out)
        assertEquals(size.toLong(), buffered.position)
    }

    @Test
    fun peekCompactionAndGrowthPreservePositionInvariants() {
        val size = 20_000
        val data = patternBytes(size)
        val delegate = ByteArrayExtractorInput(data)
        // Minimum buffer size is 4 KB
        val buffered = FastBufferedExtractorInput(delegate, initialBufferSize = 4096)

        // Advance readPos close to end of 4 KB buffer so peeking crosses buffer end -> compaction
        val prefix = ByteArray(3800)
        buffered.readFully(prefix, 0, prefix.size)
        assertEquals(3800L, buffered.position)
        assertEquals(3800L, buffered.peekPosition)

        val peekCross = ByteArray(600)
        buffered.peekFully(peekCross, 0, peekCross.size)
        assertArrayEquals(data.copyOfRange(3800, 4400), peekCross)
        assertEquals(3800L, buffered.position)
        assertEquals(4400L, buffered.peekPosition)

        // Peek larger than 4 KB initial buffer -> buffer growth
        buffered.advancePeekPosition(100)
        assertEquals(4500L, buffered.peekPosition)

        val peekLarge = ByteArray(6000)
        buffered.peekFully(peekLarge, 0, peekLarge.size)
        assertArrayEquals(data.copyOfRange(4500, 10500), peekLarge)
        assertEquals(3800L, buffered.position)
        assertEquals(10500L, buffered.peekPosition)

        // Reset peek position returns to readPos and reads match original bytes
        buffered.resetPeekPosition()
        assertEquals(3800L, buffered.peekPosition)

        val verify = ByteArray(1000)
        buffered.readFully(verify, 0, verify.size)
        assertArrayEquals(data.copyOfRange(3800, 4800), verify)
        assertEquals(4800L, buffered.position)
        assertEquals(4800L, buffered.peekPosition)

        // Partial peek() returns bytes and advances only peekPosition
        val smallPeek = ByteArray(16)
        val peeked = buffered.peek(smallPeek, 0, smallPeek.size)
        assertEquals(16, peeked)
        assertArrayEquals(data.copyOfRange(4800, 4816), smallPeek)
        assertEquals(4800L, buffered.position)
        assertEquals(4816L, buffered.peekPosition)
    }

    @Test
    fun skipAndSkipFullyAcrossBufferBoundariesAndEof() {
        val size = 140_000
        val data = patternBytes(size)
        val delegate = ByteArrayExtractorInput(data)
        val buffered = FastBufferedExtractorInput(delegate)

        // Prime buffer with 1 byte
        val first = ByteArray(1)
        buffered.readFully(first, 0, 1)
        assertEquals(data[0], first[0])

        // Skip within buffer
        buffered.skipFully(100)
        assertEquals(101L, buffered.position)

        // Skip across 64 KB buffer boundary
        buffered.skipFully(70_000)
        assertEquals(70_101L, buffered.position)

        val check = ByteArray(16)
        buffered.readFully(check, 0, check.size)
        assertArrayEquals(data.copyOfRange(70_101, 70_117), check)

        // Skip remaining using skip() + skipFully()
        val remaining = size - buffered.position.toInt()
        buffered.skipFully(remaining - 10)
        assertEquals((size - 10).toLong(), buffered.position)

        // Mid-skip EOF throws even with allowEndOfInput = true
        try {
            buffered.skipFully(20, allowEndOfInput = true)
            fail("Expected EOFException on partial skipFully")
        } catch (_: EOFException) {
            // Expected
        }

        // Fresh wrapper: exact remaining skip reaches EOF, then allowEndOfInput = true returns false
        val tailData = patternBytes(10)
        val tailBuffered = FastBufferedExtractorInput(ByteArrayExtractorInput(tailData))
        assertTrue(tailBuffered.skipFully(10, allowEndOfInput = true))
        assertEquals(tailData.size.toLong(), tailBuffered.position)
        assertFalse(tailBuffered.skipFully(10, allowEndOfInput = true))
        assertEquals(C.RESULT_END_OF_INPUT, tailBuffered.skip(5))
    }

    @Test
    fun readFullyAndPeekEofSemanticsAndPositionIntegrity() {
        val data = patternBytes(10)
        val delegate = ByteArrayExtractorInput(data)
        val buffered = FastBufferedExtractorInput(delegate)

        // Partial peekFully with allowEndOfInput = true returns false and preserves peekPosition
        assertFalse(buffered.peekFully(ByteArray(15), 0, 15, allowEndOfInput = true))
        assertEquals(0L, buffered.position)
        assertEquals(0L, buffered.peekPosition)

        // advancePeekPosition beyond EOF with allowEndOfInput = true returns false and preserves peekPosition
        assertTrue(buffered.advancePeekPosition(6, allowEndOfInput = true))
        assertEquals(6L, buffered.peekPosition)
        assertFalse(buffered.advancePeekPosition(5, allowEndOfInput = true))
        assertEquals(6L, buffered.peekPosition)

        // readFully partial bytes before EOF throws even when allowEndOfInput = true
        try {
            buffered.readFully(ByteArray(15), 0, 15, allowEndOfInput = true)
            fail("Expected EOFException on partial readFully")
        } catch (_: EOFException) {
            // Expected
        }

        // Consume all bytes cleanly from a fresh wrapper
        val fresh = FastBufferedExtractorInput(ByteArrayExtractorInput(data))
        val buf = ByteArray(10)
        assertTrue(fresh.readFully(buf, 0, 10, allowEndOfInput = true))
        assertArrayEquals(data, buf)

        // At exact EOF, allowEndOfInput = true returns false; false throws
        assertFalse(fresh.readFully(ByteArray(1), 0, 1, allowEndOfInput = true))
        try {
            fresh.readFully(ByteArray(1), 0, 1, allowEndOfInput = false)
            fail("Expected EOFException when allowEndOfInput = false at EOF")
        } catch (_: EOFException) {
            // Expected
        }
    }

    @Test
    fun setRetryPositionClearsBufferAndRethrowsExactThrowable() {
        val data = patternBytes(12_000)
        val delegate = ByteArrayExtractorInput(data)
        val buffered = FastBufferedExtractorInput(delegate)

        val head = ByteArray(16)
        buffered.readFully(head, 0, 16)
        buffered.advancePeekPosition(32)

        val sentinel = IllegalStateException("retry-marker")
        try {
            buffered.setRetryPosition(4L, sentinel)
            fail("Expected sentinel exception to be thrown")
        } catch (e: IllegalStateException) {
            assertSame(sentinel, e)
        }

        assertEquals(4L, delegate.lastRetryPosition)
        // Fresh wrapper at retried delegate position reads exact retried bytes
        val retried = FastBufferedExtractorInput(delegate)
        val retryRead = ByteArray(8)
        retried.readFully(retryRead, 0, 8)
        assertArrayEquals(data.copyOfRange(4, 12), retryRead)
    }

    @Test
    fun exactEofContractsForReadFullyPeekFullyAdvancePeekAndSkipFully() {
        val emptyDelegate = ByteArrayExtractorInput(ByteArray(0))
        val empty = FastBufferedExtractorInput(emptyDelegate)

        // Empty-buffer read() and skip() return C.RESULT_END_OF_INPUT cleanly
        assertEquals(C.RESULT_END_OF_INPUT, empty.read(ByteArray(16), 0, 16))
        assertEquals(C.RESULT_END_OF_INPUT, empty.read(ByteArray(70_000), 0, 70_000))
        assertEquals(C.RESULT_END_OF_INPUT, empty.skip(16))
        assertEquals(C.RESULT_END_OF_INPUT, empty.skip(70_000))
        assertEquals(C.RESULT_END_OF_INPUT, empty.peek(ByteArray(16), 0, 16))

        // Non-positive lengths are safe no-ops
        assertEquals(0, empty.read(ByteArray(4), 0, 0))
        assertEquals(0, empty.read(ByteArray(4), 0, -5))
        assertTrue(empty.readFully(ByteArray(4), 0, 0, allowEndOfInput = false))
        assertEquals(0, empty.skip(0))
        assertEquals(0, empty.skip(-3))
        assertTrue(empty.skipFully(0, allowEndOfInput = false))
        assertTrue(empty.peekFully(ByteArray(4), 0, 0, allowEndOfInput = false))
        assertTrue(empty.advancePeekPosition(0, allowEndOfInput = false))

        // allowEndOfInput = true returns false cleanly at exact EOF
        assertFalse(empty.readFully(ByteArray(8), 0, 8, allowEndOfInput = true))
        assertFalse(empty.readFully(ByteArray(70_000), 0, 70_000, allowEndOfInput = true))
        assertFalse(empty.peekFully(ByteArray(8), 0, 8, allowEndOfInput = true))
        assertFalse(empty.advancePeekPosition(8, allowEndOfInput = true))
        assertFalse(empty.skipFully(8, allowEndOfInput = true))
        assertEquals(0L, empty.position)
        assertEquals(0L, empty.peekPosition)

        // allowEndOfInput = false throws EOFException at exact EOF
        try {
            empty.readFully(ByteArray(8), 0, 8, allowEndOfInput = false)
            fail("Expected EOFException from readFully")
        } catch (_: EOFException) {
            // Expected
        }
        try {
            empty.peekFully(ByteArray(8), 0, 8, allowEndOfInput = false)
            fail("Expected EOFException from peekFully")
        } catch (_: EOFException) {
            // Expected
        }
        try {
            empty.advancePeekPosition(8, allowEndOfInput = false)
            fail("Expected EOFException from advancePeekPosition")
        } catch (_: EOFException) {
            // Expected
        }
        try {
            empty.skipFully(8, allowEndOfInput = false)
            fail("Expected EOFException from skipFully")
        } catch (_: EOFException) {
            // Expected
        }
    }

    @Test
    fun exactBufferDrainFollowedByEofAndZeroByteDelegateGuard() {
        val size = FastBufferedExtractorInput.DEFAULT_BUFFER_SIZE_BYTES
        val data = patternBytes(size)
        val buffered = FastBufferedExtractorInput(ByteArrayExtractorInput(data))
        val out = ByteArray(size)

        // Consume exact 64 KB buffer
        assertTrue(buffered.readFully(out, 0, size, allowEndOfInput = true))
        assertArrayEquals(data, out)
        assertEquals(size.toLong(), buffered.position)

        // Immediately at exact EOF with empty buffer
        assertEquals(C.RESULT_END_OF_INPUT, buffered.read(ByteArray(1), 0, 1))
        assertFalse(buffered.readFully(ByteArray(1), 0, 1, allowEndOfInput = true))
        assertFalse(buffered.peekFully(ByteArray(1), 0, 1, allowEndOfInput = true))
        assertFalse(buffered.skipFully(1, allowEndOfInput = true))

        // Zero-byte delegate read never spins infinitely
        val zeroDelegate = object : ExtractorInput by ByteArrayExtractorInput(ByteArray(0)) {
            private var calls = 0
            override fun read(target: ByteArray, offset: Int, length: Int): Int {
                calls++
                check(calls <= 10) { "Infinite loop detected on zero-byte delegate read" }
                return 0
            }
        }
        val zeroBuffered = FastBufferedExtractorInput(zeroDelegate)
        assertFalse(zeroBuffered.readFully(ByteArray(4), 0, 4, allowEndOfInput = true))
        assertFalse(zeroBuffered.peekFully(ByteArray(4), 0, 4, allowEndOfInput = true))
        try {
            zeroBuffered.readFully(ByteArray(4), 0, 4, allowEndOfInput = false)
            fail("Expected EOFException on zero-byte delegate read")
        } catch (_: EOFException) {
            // Expected
        }
    }
}
