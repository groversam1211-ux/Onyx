package com.example.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.EOFException

/**
 * Lightweight 64 KB RAM read-ahead [DataSource] for local `file://` and `content://` playback.
 *
 * Media3's `MatroskaExtractor` / `DefaultEbmlReader` issues tens of thousands of tiny 1–8 byte
 * reads during MKV header and `Cues` parsing. Without read-ahead buffering, each tiny read crosses
 * FUSE / ContentResolver as its own syscall. This wrapper satisfies small reads straight out of a
 * 64 KB RAM buffer while:
 * - Leaving `http://`, `https://`, `rtsp://`, `asset://`, and other non-local schemes as a pure
 *   zero-overhead pass-through to [delegate].
 * - Bypassing the buffer on large reads (`length >= 64 KB`) to avoid an extra array copy.
 * - Resetting buffer state cleanly on every [open] and [close] (Media3 calls `close()` -> `open()`
 *   on every seek, so zero stale bytes are ever served).
 */
@UnstableApi
class BufferedLocalDataSource(
    private val delegate: DataSource,
    bufferSizeBytes: Int = DEFAULT_BUFFER_SIZE_BYTES
) : DataSource {

    class Factory(
        private val delegateFactory: DataSource.Factory,
        private val bufferSizeBytes: Int = DEFAULT_BUFFER_SIZE_BYTES
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource {
            return BufferedLocalDataSource(
                delegate = delegateFactory.createDataSource(),
                bufferSizeBytes = bufferSizeBytes
            )
        }
    }

    private val buffer = ByteArray(bufferSizeBytes.coerceAtLeast(4 * 1024))
    private var bufPos: Int = 0
    private var bufLimit: Int = 0
    private var upstreamEof: Boolean = false
    private var useLocalBuffer: Boolean = false

    private fun isEofOrOutOfRange(error: Throwable): Boolean {
        var cur: Throwable? = error
        var depth = 0
        while (cur != null && depth < 16) {
            if (cur is EOFException) return true
            if (cur is DataSourceException && cur.reason == DataSourceException.POSITION_OUT_OF_RANGE) {
                return true
            }
            val next = cur.cause
            if (next === cur) break
            cur = next
            depth++
        }
        return false
    }

    override fun addTransferListener(transferListener: TransferListener) {
        delegate.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        bufPos = 0
        bufLimit = 0
        upstreamEof = false
        val scheme = dataSpec.uri.scheme?.lowercase(java.util.Locale.ROOT)
        useLocalBuffer = scheme == null || scheme == "file" || scheme == "content"
        if (!useLocalBuffer) {
            return delegate.open(dataSpec)
        }
        return try {
            val bytesRemaining = delegate.open(dataSpec)
            if (bytesRemaining == 0L) {
                upstreamEof = true
            }
            bytesRemaining
        } catch (e: Exception) {
            if (isEofOrOutOfRange(e)) {
                upstreamEof = true
                0L
            } else {
                throw e
            }
        }
    }

    override fun read(target: ByteArray, offset: Int, length: Int): Int {
        if (!useLocalBuffer) {
            return delegate.read(target, offset, length)
        }
        if (length <= 0) {
            return 0
        }

        // 1. RAM Hit Fast Path (0 syscalls)
        val available = bufLimit - bufPos
        if (available > 0) {
            if (length == 1) {
                target[offset] = buffer[bufPos++]
                return 1
            }
            val toCopy = minOf(length, available)
            System.arraycopy(buffer, bufPos, target, offset, toCopy)
            bufPos += toCopy
            return toCopy
        }

        if (upstreamEof) {
            return C.RESULT_END_OF_INPUT
        }

        // 2. Large Read Fast Path (avoid double copy into RAM buffer)
        if (length >= buffer.size) {
            val bytesRead = try {
                delegate.read(target, offset, length)
            } catch (e: Exception) {
                if (isEofOrOutOfRange(e)) {
                    upstreamEof = true
                    return C.RESULT_END_OF_INPUT
                }
                throw e
            }
            if (bytesRead == C.RESULT_END_OF_INPUT || bytesRead == 0) {
                upstreamEof = true
                return C.RESULT_END_OF_INPUT
            }
            return bytesRead
        }

        // 3. Small Read Refill (1–8 byte EBML reads satisfied from one 64 KB upstream read)
        val filled = try {
            delegate.read(buffer, 0, buffer.size)
        } catch (e: Exception) {
            if (isEofOrOutOfRange(e)) {
                upstreamEof = true
                return C.RESULT_END_OF_INPUT
            }
            throw e
        }
        if (filled == C.RESULT_END_OF_INPUT || filled == 0) {
            upstreamEof = true
            return C.RESULT_END_OF_INPUT
        }
        if (filled < 0) {
            upstreamEof = true
            return C.RESULT_END_OF_INPUT
        }
        bufPos = 0
        bufLimit = filled

        if (length == 1) {
            target[offset] = buffer[0]
            bufPos = 1
            return 1
        }
        val toCopy = minOf(length, filled)
        System.arraycopy(buffer, 0, target, offset, toCopy)
        bufPos = toCopy
        return toCopy
    }

    override fun getUri(): Uri? = delegate.uri

    override fun getResponseHeaders(): Map<String, List<String>> = delegate.responseHeaders

    override fun close() {
        bufPos = 0
        bufLimit = 0
        upstreamEof = false
        useLocalBuffer = false
        delegate.close()
    }

    companion object {
        const val DEFAULT_BUFFER_SIZE_BYTES = 64 * 1024
    }
}
