package com.example.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.FileDataSource
import androidx.media3.datasource.TransferListener
import java.io.EOFException
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BufferedLocalDataSourceTest {

    private class FakeDataSource(
        private val onOpen: () -> Long,
        private val onRead: (ByteArray, Int, Int) -> Int
    ) : DataSource {
        var readCalls = 0
            private set

        override fun addTransferListener(transferListener: TransferListener) = Unit

        override fun open(dataSpec: DataSpec): Long = onOpen()

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            readCalls++
            return onRead(buffer, offset, length)
        }

        override fun getUri(): Uri? = null

        override fun close() = Unit
    }

    @Test
    fun openReturningZeroBytesMarksImmediateEofWithoutUpstreamReads() {
        val fake = FakeDataSource(
            onOpen = { 0L },
            onRead = { _, _, _ -> C.RESULT_END_OF_INPUT }
        )
        val ds = BufferedLocalDataSource(fake)
        val spec = DataSpec(Uri.parse("file:///movies/sample.mkv"))

        assertEquals(0L, ds.open(spec))
        assertEquals(C.RESULT_END_OF_INPUT, ds.read(ByteArray(16), 0, 16))
        assertEquals(0, fake.readCalls)
        ds.close()
    }

    @Test
    fun openThrowingEofExceptionOnLocalContentReturnsZeroAndEofOnRead() {
        val fake = FakeDataSource(
            onOpen = { throw EOFException("seek at exact EOF") },
            onRead = { _, _, _ -> throw AssertionError("Should not read after EOF open") }
        )
        val ds = BufferedLocalDataSource(fake)
        val spec = DataSpec(Uri.parse("content://media/external/video/media/42"))

        assertEquals(0L, ds.open(spec))
        assertEquals(C.RESULT_END_OF_INPUT, ds.read(ByteArray(64), 0, 64))
        assertEquals(0, fake.readCalls)
        ds.close()
    }

    @Test
    fun readThrowingEofExceptionMapsCleanlyToEndOfInputForSmallAndLargeReads() {
        val smallFake = FakeDataSource(
            onOpen = { 10L },
            onRead = { _, _, _ -> throw EOFException("unexpected EOF") }
        )
        val smallDs = BufferedLocalDataSource(smallFake)
        assertEquals(10L, smallDs.open(DataSpec(Uri.parse("file:///movies/a.mkv"))))
        assertEquals(C.RESULT_END_OF_INPUT, smallDs.read(ByteArray(8), 0, 8))
        assertEquals(C.RESULT_END_OF_INPUT, smallDs.read(ByteArray(8), 0, 8))
        assertEquals(1, smallFake.readCalls)
        smallDs.close()

        val largeFake = FakeDataSource(
            onOpen = { 100_000L },
            onRead = { _, _, _ -> throw EOFException("unexpected EOF") }
        )
        val largeDs = BufferedLocalDataSource(largeFake)
        assertEquals(100_000L, largeDs.open(DataSpec(Uri.parse("file:///movies/b.mkv"))))
        assertEquals(C.RESULT_END_OF_INPUT, largeDs.read(ByteArray(70_000), 0, 70_000))
        assertEquals(C.RESULT_END_OF_INPUT, largeDs.read(ByteArray(16), 0, 16))
        assertEquals(1, largeFake.readCalls)
        largeDs.close()
    }

    @Test
    fun openThrowingPositionOutOfRangeReturnsZeroAndEofWithoutThrowing() {
        val fake = FakeDataSource(
            onOpen = { throw DataSourceException(DataSourceException.POSITION_OUT_OF_RANGE) },
            onRead = { _, _, _ -> throw AssertionError("Should not read after out-of-range open") }
        )
        val ds = BufferedLocalDataSource(fake)
        val spec = DataSpec(Uri.parse("file:///movies/end_seek.mp4"), 99_999L, C.LENGTH_UNSET.toLong())

        assertEquals(0L, ds.open(spec))
        assertEquals(C.RESULT_END_OF_INPUT, ds.read(ByteArray(32), 0, 32))
        assertEquals(0, fake.readCalls)
        ds.close()
    }

    @Test
    fun fileDataSourceExceptionWrappingEofMapsCleanlyOnOpenAndRead() {
        val openFake = FakeDataSource(
            onOpen = {
                throw FileDataSource.FileDataSourceException(
                    EOFException("past eof"),
                    DataSourceException.POSITION_OUT_OF_RANGE
                )
            },
            onRead = { _, _, _ -> throw AssertionError("Should not read after EOF open") }
        )
        val openDs = BufferedLocalDataSource(openFake)
        assertEquals(0L, openDs.open(DataSpec(Uri.parse("file:///movies/tail.mp4"))))
        assertEquals(C.RESULT_END_OF_INPUT, openDs.read(ByteArray(16), 0, 16))
        openDs.close()

        val readFake = FakeDataSource(
            onOpen = { 32L },
            onRead = { _, _, _ ->
                throw FileDataSource.FileDataSourceException(
                    EOFException("unexpected eof"),
                    DataSourceException.POSITION_OUT_OF_RANGE
                )
            }
        )
        val readDs = BufferedLocalDataSource(readFake)
        assertEquals(32L, readDs.open(DataSpec(Uri.parse("file:///movies/tail2.mp4"))))
        assertEquals(C.RESULT_END_OF_INPUT, readDs.read(ByteArray(16), 0, 16))
        assertEquals(C.RESULT_END_OF_INPUT, readDs.read(ByteArray(16), 0, 16))
        assertEquals(1, readFake.readCalls)
        readDs.close()
    }

    @Test
    fun zeroByteUpstreamReadOnPositiveRequestConvertsToEndOfInput() {
        val smallFake = FakeDataSource(
            onOpen = { 64L },
            onRead = { _, _, _ -> 0 }
        )
        val smallDs = BufferedLocalDataSource(smallFake)
        assertEquals(64L, smallDs.open(DataSpec(Uri.parse("file:///movies/zero_small.mp4"))))
        assertEquals(C.RESULT_END_OF_INPUT, smallDs.read(ByteArray(8), 0, 8))
        assertEquals(C.RESULT_END_OF_INPUT, smallDs.read(ByteArray(8), 0, 8))
        assertEquals(1, smallFake.readCalls)
        smallDs.close()

        val largeFake = FakeDataSource(
            onOpen = { 100_000L },
            onRead = { _, _, _ -> 0 }
        )
        val largeDs = BufferedLocalDataSource(largeFake)
        assertEquals(100_000L, largeDs.open(DataSpec(Uri.parse("file:///movies/zero_large.mp4"))))
        assertEquals(C.RESULT_END_OF_INPUT, largeDs.read(ByteArray(70_000), 0, 70_000))
        assertEquals(1, largeFake.readCalls)
        largeDs.close()
    }
}
