package com.example.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.ExtractorInput
import java.io.EOFException

/**
 * High-throughput 64 KB linear sliding-window [ExtractorInput] wrapper.
 *
 * Media3's `MatroskaExtractor` / `DefaultEbmlReader` / `VarintReader` issue millions of tiny
 * 1–8 byte `readFully` / `read` calls during large MKV `Cues` parsing. Wrapping the delegate
 * `ExtractorInput` in a 64 KB buffer collapses ~1.5M `ExtractorInput -> StatsDataSource` virtual
 * calls down to ~36 chunk refills while maintaining the strict Media3 [ExtractorInput] contract
 * for `read`, `readFully`, `peek`, `peekFully`, `advancePeekPosition`, `resetPeekPosition`,
 * `skip`, `skipFully`, `getPosition`, `getPeekPosition`, `getLength`, and `setRetryPosition`.
 */
@OptIn(UnstableApi::class)
internal class FastBufferedExtractorInput(
    private val delegate: ExtractorInput,
    initialBufferSize: Int = DEFAULT_BUFFER_SIZE_BYTES
) : ExtractorInput {

    private var buf: ByteArray = ByteArray(initialBufferSize.coerceAtLeast(MIN_BUFFER_SIZE_BYTES))
    private var bufReadPos: Int = 0
    private var bufPeekPos: Int = 0
    private var bufEnd: Int = 0
    private var position: Long = delegate.position
    private var _hasReachedUpstreamEof: Boolean = false

    val hasReachedUpstreamEof: Boolean
        get() = _hasReachedUpstreamEof

    val expectedDelegatePosition: Long
        get() = position + (bufEnd - bufReadPos).toLong()

    private fun copyBytes(src: ByteArray, srcPos: Int, dst: ByteArray, dstPos: Int, length: Int) {
        if (length == 1) {
            dst[dstPos] = src[srcPos]
        } else if (length <= 8) {
            for (i in 0 until length) {
                dst[dstPos + i] = src[srcPos + i]
            }
        } else {
            System.arraycopy(src, srcPos, dst, dstPos, length)
        }
    }

    private fun consumeRead(bytesConsumed: Int) {
        bufReadPos += bytesConsumed
        position += bytesConsumed.toLong()
        if (bufReadPos == bufEnd) {
            bufReadPos = 0
            bufPeekPos = 0
            bufEnd = 0
        } else {
            bufPeekPos = bufReadPos
        }
    }

    private fun fillBufferForRead(): Int {
        bufReadPos = 0
        bufPeekPos = 0
        bufEnd = 0
        val filled = try {
            delegate.read(buf, 0, buf.size)
        } catch (e: EOFException) {
            _hasReachedUpstreamEof = true
            throw e
        }
        if (filled > 0) {
            _hasReachedUpstreamEof = false
            bufEnd = filled
        } else if (filled == C.RESULT_END_OF_INPUT) {
            _hasReachedUpstreamEof = true
        }
        return filled
    }

    private fun ensurePeekCapacity(minBytesFromPeekPos: Int) {
        val requiredEnd = bufPeekPos + minBytesFromPeekPos
        if (requiredEnd <= buf.size) {
            return
        }
        val peekOffset = bufPeekPos - bufReadPos
        val unreadCount = bufEnd - bufReadPos
        if (peekOffset + minBytesFromPeekPos <= buf.size) {
            if (unreadCount > 0) {
                System.arraycopy(buf, bufReadPos, buf, 0, unreadCount)
            }
            bufReadPos = 0
            bufPeekPos = peekOffset
            bufEnd = unreadCount
            return
        }
        val newSize = maxOf(buf.size * 2, peekOffset + minBytesFromPeekPos)
        val newBuf = ByteArray(newSize)
        if (unreadCount > 0) {
            System.arraycopy(buf, bufReadPos, newBuf, 0, unreadCount)
        }
        buf = newBuf
        bufReadPos = 0
        bufPeekPos = peekOffset
        bufEnd = unreadCount
    }

    private fun fillBufferForPeek(minBytesFromPeekPos: Int, allowEndOfInput: Boolean): Boolean {
        if ((bufEnd - bufPeekPos) >= minBytesFromPeekPos) {
            return true
        }
        ensurePeekCapacity(minBytesFromPeekPos)
        while ((bufEnd - bufPeekPos) < minBytesFromPeekPos) {
            val space = buf.size - bufEnd
            val read = try {
                delegate.read(buf, bufEnd, space)
            } catch (e: EOFException) {
                _hasReachedUpstreamEof = true
                throw e
            }
            if (read == C.RESULT_END_OF_INPUT || read == 0) {
                if (read == C.RESULT_END_OF_INPUT) {
                    _hasReachedUpstreamEof = true
                }
                if (allowEndOfInput) {
                    return false
                }
                throw EOFException()
            }
            if (read > 0) {
                _hasReachedUpstreamEof = false
                bufEnd += read
            }
        }
        return true
    }

    override fun read(target: ByteArray, offset: Int, length: Int): Int {
        if (length <= 0) {
            bufPeekPos = bufReadPos
            return 0
        }
        val avail = bufEnd - bufReadPos
        if (avail > 0) {
            val toCopy = minOf(length, avail)
            copyBytes(buf, bufReadPos, target, offset, toCopy)
            consumeRead(toCopy)
            return toCopy
        }
        if (length >= buf.size) {
            bufReadPos = 0
            bufPeekPos = 0
            bufEnd = 0
            val read = try {
                delegate.read(target, offset, length)
            } catch (e: EOFException) {
                _hasReachedUpstreamEof = true
                throw e
            }
            if (read > 0) {
                _hasReachedUpstreamEof = false
                position += read.toLong()
            } else if (read == C.RESULT_END_OF_INPUT) {
                _hasReachedUpstreamEof = true
            }
            return read
        }
        val filled = fillBufferForRead()
        if (filled <= 0) {
            return filled
        }
        val toCopy = minOf(length, filled)
        copyBytes(buf, 0, target, offset, toCopy)
        consumeRead(toCopy)
        return toCopy
    }

    override fun readFully(
        target: ByteArray,
        offset: Int,
        length: Int,
        allowEndOfInput: Boolean
    ): Boolean {
        if (length <= 0) {
            bufPeekPos = bufReadPos
            return true
        }
        // Hot path: satisfied straight out of RAM buffer
        val initialAvail = bufEnd - bufReadPos
        if (initialAvail >= length) {
            copyBytes(buf, bufReadPos, target, offset, length)
            consumeRead(length)
            return true
        }
        var totalRead = 0
        while (totalRead < length) {
            val avail = bufEnd - bufReadPos
            if (avail > 0) {
                val toCopy = minOf(length - totalRead, avail)
                copyBytes(buf, bufReadPos, target, offset + totalRead, toCopy)
                consumeRead(toCopy)
                totalRead += toCopy
            } else {
                val remaining = length - totalRead
                if (remaining >= buf.size) {
                    bufReadPos = 0
                    bufPeekPos = 0
                    bufEnd = 0
                    val got = try {
                        delegate.read(target, offset + totalRead, remaining)
                    } catch (e: EOFException) {
                        _hasReachedUpstreamEof = true
                        throw e
                    }
                    if (got == C.RESULT_END_OF_INPUT || got == 0) {
                        if (got == C.RESULT_END_OF_INPUT) {
                            _hasReachedUpstreamEof = true
                        }
                        if (totalRead == 0 && allowEndOfInput) {
                            return false
                        }
                        throw EOFException()
                    }
                    if (got > 0) {
                        _hasReachedUpstreamEof = false
                        position += got.toLong()
                        totalRead += got
                    }
                } else {
                    val filled = fillBufferForRead()
                    if (filled == C.RESULT_END_OF_INPUT || filled == 0) {
                        if (totalRead == 0 && allowEndOfInput) {
                            return false
                        }
                        throw EOFException()
                    }
                }
            }
        }
        return true
    }

    override fun readFully(target: ByteArray, offset: Int, length: Int) {
        readFully(target, offset, length, allowEndOfInput = false)
    }

    override fun skip(length: Int): Int {
        if (length <= 0) {
            bufPeekPos = bufReadPos
            return 0
        }
        val avail = bufEnd - bufReadPos
        if (avail > 0) {
            val toSkip = minOf(length, avail)
            consumeRead(toSkip)
            return toSkip
        }
        if (length < buf.size) {
            val filled = fillBufferForRead()
            if (filled <= 0) {
                return filled
            }
            val toSkip = minOf(length, filled)
            consumeRead(toSkip)
            return toSkip
        }
        bufReadPos = 0
        bufPeekPos = 0
        bufEnd = 0
        val skipped = try {
            delegate.skip(length)
        } catch (e: EOFException) {
            _hasReachedUpstreamEof = true
            throw e
        }
        if (skipped > 0) {
            _hasReachedUpstreamEof = false
            position += skipped.toLong()
        } else if (skipped == C.RESULT_END_OF_INPUT) {
            _hasReachedUpstreamEof = true
        }
        return skipped
    }

    override fun skipFully(length: Int, allowEndOfInput: Boolean): Boolean {
        if (length <= 0) {
            bufPeekPos = bufReadPos
            return true
        }
        val avail = bufEnd - bufReadPos
        if (avail >= length) {
            consumeRead(length)
            return true
        }
        var totalSkipped = 0
        if (avail > 0) {
            consumeRead(avail)
            totalSkipped = avail
        }
        val remaining = length - totalSkipped
        val allowEof = (totalSkipped == 0) && allowEndOfInput
        val ok = try {
            delegate.skipFully(remaining, allowEof)
        } catch (e: EOFException) {
            _hasReachedUpstreamEof = true
            throw e
        }
        if (!ok) {
            _hasReachedUpstreamEof = true
            if (allowEof) {
                return false
            }
            throw EOFException()
        }
        if (remaining > 0) {
            _hasReachedUpstreamEof = false
        }
        position += remaining.toLong()
        return true
    }

    override fun skipFully(length: Int) {
        skipFully(length, allowEndOfInput = false)
    }

    override fun peek(target: ByteArray, offset: Int, length: Int): Int {
        if (length <= 0) {
            return 0
        }
        val avail = bufEnd - bufPeekPos
        if (avail > 0) {
            val toCopy = minOf(length, avail)
            copyBytes(buf, bufPeekPos, target, offset, toCopy)
            bufPeekPos += toCopy
            return toCopy
        }
        ensurePeekCapacity(minOf(length, buf.size))
        val space = buf.size - bufEnd
        val read = try {
            delegate.read(buf, bufEnd, space)
        } catch (e: EOFException) {
            _hasReachedUpstreamEof = true
            throw e
        }
        if (read == C.RESULT_END_OF_INPUT) {
            _hasReachedUpstreamEof = true
            return C.RESULT_END_OF_INPUT
        }
        if (read <= 0) {
            return read
        }
        _hasReachedUpstreamEof = false
        bufEnd += read
        val toCopy = minOf(length, bufEnd - bufPeekPos)
        copyBytes(buf, bufPeekPos, target, offset, toCopy)
        bufPeekPos += toCopy
        return toCopy
    }

    override fun peekFully(
        target: ByteArray,
        offset: Int,
        length: Int,
        allowEndOfInput: Boolean
    ): Boolean {
        if (length <= 0) {
            return true
        }
        if (!fillBufferForPeek(length, allowEndOfInput)) {
            return false
        }
        copyBytes(buf, bufPeekPos, target, offset, length)
        bufPeekPos += length
        return true
    }

    override fun peekFully(target: ByteArray, offset: Int, length: Int) {
        peekFully(target, offset, length, allowEndOfInput = false)
    }

    override fun advancePeekPosition(length: Int, allowEndOfInput: Boolean): Boolean {
        if (length <= 0) {
            return true
        }
        if (!fillBufferForPeek(length, allowEndOfInput)) {
            return false
        }
        bufPeekPos += length
        return true
    }

    override fun advancePeekPosition(length: Int) {
        advancePeekPosition(length, allowEndOfInput = false)
    }

    override fun resetPeekPosition() {
        bufPeekPos = bufReadPos
    }

    override fun getPeekPosition(): Long = position + (bufPeekPos - bufReadPos).toLong()

    override fun getPosition(): Long = position

    override fun getLength(): Long = delegate.length

    override fun <E : Throwable> setRetryPosition(position: Long, e: E) {
        bufReadPos = 0
        bufPeekPos = 0
        bufEnd = 0
        _hasReachedUpstreamEof = false
        this.position = position
        delegate.setRetryPosition(position, e)
    }

    companion object {
        const val DEFAULT_BUFFER_SIZE_BYTES = 64 * 1024
        private const val MIN_BUFFER_SIZE_BYTES = 4 * 1024
    }
}
