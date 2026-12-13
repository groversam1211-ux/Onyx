package com.example.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import com.example.data.HEADER_LOCK_SIZE
import com.example.data.OnyxVaultHeaderLock
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

/**
 * Live zero-copy Media3 [DataSource] for Onyx Private Vault `.oxv` files.
 *
 * - When [vaultLookup] returns `null` (normal videos, network streams, or legacy v1.2.0 unscrambled
 *   vault files), delegates 100% directly to [fallbackFactory] with zero overhead.
 * - When [vaultLookup] returns a `vaultId` (header-locked `.oxv` file), opens the file directly via
 *   [RandomAccessFile], supports instant arbitrary seeking (scrubbing & A-B loop), and XOR-unmasks
 *   ONLY bytes at offset `< 4096` in RAM before returning. Bytes at offset `>= 4096` pass through
 *   untouched at native storage speed with zero temporary files written to disk.
 */
@UnstableApi
class OnyxVaultDataSource(
    private val fallbackFactory: DataSource.Factory,
    private val vaultLookup: (Uri) -> String?
) : DataSource {

    class Factory(
        private val fallbackFactory: DataSource.Factory,
        private val vaultLookup: (Uri) -> String?
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = OnyxVaultDataSource(fallbackFactory, vaultLookup)
    }

    private val transferListeners = mutableListOf<TransferListener>()
    private var activeFallback: DataSource? = null
    private var activeDataSpec: DataSpec? = null
    private var activeUri: Uri? = null
    private var raf: RandomAccessFile? = null
    private var headerMask: ByteArray? = null
    private var currentPos: Long = 0L
    private var bytesRemaining: Long = 0L
    private var opened: Boolean = false

    override fun addTransferListener(transferListener: TransferListener) {
        if (transferListener !in transferListeners) {
            transferListeners.add(transferListener)
        }
        activeFallback?.addTransferListener(transferListener)
    }

    @Throws(IOException::class)
    override fun open(dataSpec: DataSpec): Long {
        val vaultId = vaultLookup(dataSpec.uri)
        if (vaultId == null) {
            val fallback = fallbackFactory.createDataSource()
            for (i in transferListeners.indices) {
                fallback.addTransferListener(transferListeners[i])
            }
            activeFallback = fallback
            return fallback.open(dataSpec)
        }

        val filePath = dataSpec.uri.path
            ?: throw IOException("Vault URI has no file path: ${dataSpec.uri}")
        val file = File(filePath)
        if (!file.exists() || !file.isFile) {
            throw DataSourceException(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND)
        }

        for (i in transferListeners.indices) {
            transferListeners[i].onTransferInitializing(this, dataSpec, /* isNetwork = */ false)
        }

        val randomAccess = RandomAccessFile(file, "r")
        try {
            val fileLength = randomAccess.length()
            if (dataSpec.position < 0L || dataSpec.position > fileLength) {
                throw DataSourceException(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE)
            }
            randomAccess.seek(dataSpec.position)
            val availableFromPosition = fileLength - dataSpec.position
            bytesRemaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
                minOf(dataSpec.length, availableFromPosition)
            } else {
                availableFromPosition
            }
            raf = randomAccess
            headerMask = OnyxVaultHeaderLock.buildHeaderMask(vaultId)
            currentPos = dataSpec.position
            activeUri = dataSpec.uri
            activeDataSpec = dataSpec
            opened = true
        } catch (e: Throwable) {
            try {
                randomAccess.close()
            } catch (_: Throwable) {
            }
            if (e is IOException) throw e
            throw IOException("Failed to open header-locked vault file", e)
        }

        for (i in transferListeners.indices) {
            transferListeners[i].onTransferStart(this, dataSpec, /* isNetwork = */ false)
        }
        return bytesRemaining
    }

    @Throws(IOException::class)
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val fallback = activeFallback
        if (fallback != null) {
            return fallback.read(buffer, offset, length)
        }
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT

        val randomAccess = raf ?: throw IOException("OnyxVaultDataSource is not open")
        val toRead = minOf(length.toLong(), bytesRemaining).toInt()
        val bytesRead = randomAccess.read(buffer, offset, toRead)
        if (bytesRead <= 0) return C.RESULT_END_OF_INPUT

        val mask = headerMask
        if (mask != null && currentPos < HEADER_LOCK_SIZE) {
            val endPos = minOf(currentPos + bytesRead, HEADER_LOCK_SIZE.toLong())
            var pos = currentPos
            var bufIdx = offset
            while (pos < endPos) {
                buffer[bufIdx] = (buffer[bufIdx].toInt() xor mask[pos.toInt()].toInt()).toByte()
                pos++
                bufIdx++
            }
        }

        currentPos += bytesRead
        bytesRemaining -= bytesRead

        val spec = activeDataSpec
        if (spec != null) {
            for (i in transferListeners.indices) {
                transferListeners[i].onBytesTransferred(this, spec, /* isNetwork = */ false, bytesRead)
            }
        }
        return bytesRead
    }

    override fun getUri(): Uri? = activeFallback?.uri ?: activeUri

    override fun getResponseHeaders(): Map<String, List<String>> {
        return activeFallback?.responseHeaders ?: emptyMap()
    }

    @Throws(IOException::class)
    override fun close() {
        val fallback = activeFallback
        if (fallback != null) {
            activeFallback = null
            fallback.close()
            return
        }

        val spec = activeDataSpec
        val wasOpened = opened
        opened = false
        activeUri = null
        activeDataSpec = null
        headerMask = null
        currentPos = 0L
        bytesRemaining = 0L

        try {
            raf?.close()
        } finally {
            raf = null
            if (wasOpened && spec != null) {
                for (i in transferListeners.indices) {
                    transferListeners[i].onTransferEnd(this, spec, /* isNetwork = */ false)
                }
            }
        }
    }
}
