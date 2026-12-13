package com.example.data

import android.content.Context
import android.media.MediaDataSource
import android.net.Uri
import android.os.Environment
import com.example.model.VaultMediaEntry
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Instant 0-extra-space Vault 4 KB in-place header lock.
 *
 * Scrambles only the first [HEADER_LOCK_SIZE] (4,096) bytes of a vaulted `.oxv` file in place
 * using a deterministic SHA-256 counter-mode XOR keystream keyed by `vaultId`. Because XOR is
 * symmetric:
 * - Calling [OnyxVaultHeaderLock.toggleHeaderLockInPlace] once destroys MKV/MP4/AVI/WEBM container
 *   headers in ~1 ms so external players, file managers, and thumbnailers cannot parse the file
 *   even when "Show hidden files" is enabled and forced "Open as Video".
 * - Calling it again restores the exact original bytes bit-for-bit in ~1 ms.
 * - Playback ([com.example.player.OnyxVaultDataSource]) and RAM-only thumbnail extraction
 *   ([OnyxVaultMediaDataSource]) unmask bytes `[0, 4096)` on the fly in RAM with zero temp files.
 */
const val HEADER_LOCK_SIZE: Int = 4096

object OnyxVaultHeaderLock {

    const val PRIMARY_VAULT_DIR_NAME: String = ".OnyxVault"
    const val LEGACY_VAULT_DIR_NAME: String = ".onyx_vault"
    const val VAULT_FILE_EXTENSION: String = ".oxv"

    private const val SHA256_BLOCK_BYTES = 32
    private const val KEYSTREAM_DOMAIN = "ONYX_VAULT_V2"

    /**
     * Thread-safe O(1) lookup mapping absolute vault file paths and `file://` URIs
     * of header-locked (`isHeaderLocked == true`) entries to their `vaultId`.
     */
    private val headerLockedVaultIds = ConcurrentHashMap<String, String>()

    fun primaryVaultDir(): File = File(Environment.getExternalStorageDirectory(), PRIMARY_VAULT_DIR_NAME)

    fun legacyVaultDir(context: Context): File = File(context.filesDir, LEGACY_VAULT_DIR_NAME)

    fun ensurePrimaryVaultDir(): File {
        val dir = primaryVaultDir()
        if (!dir.exists()) {
            dir.mkdirs()
        }
        try {
            val noMedia = File(dir, ".nomedia")
            if (!noMedia.exists()) {
                noMedia.createNewFile()
            }
        } catch (_: Exception) {
        }
        return dir
    }

    /**
     * Returns true if [pathOrUri] resides in either the v2 same-volume `.OnyxVault` folder
     * or the legacy v1.2.0 app-private `.onyx_vault` folder.
     */
    fun isVaultPath(pathOrUri: String?): Boolean {
        if (pathOrUri.isNullOrBlank()) return false
        return pathOrUri.contains("/$PRIMARY_VAULT_DIR_NAME/") ||
            pathOrUri.contains("/$LEGACY_VAULT_DIR_NAME/")
    }

    /**
     * Generates the deterministic 4,096-byte XOR keystream for [vaultId] using SHA-256 counter blocks:
     * `SHA-256("ONYX_VAULT_V2:" + vaultId + ":" + blockIndex)`.
     */
    fun buildHeaderMask(vaultId: String): ByteArray {
        val mask = ByteArray(HEADER_LOCK_SIZE)
        val digest = MessageDigest.getInstance("SHA-256")
        var offset = 0
        var blockIndex = 0
        while (offset < HEADER_LOCK_SIZE) {
            digest.reset()
            val input = "$KEYSTREAM_DOMAIN:$vaultId:$blockIndex".toByteArray(Charsets.UTF_8)
            val block = digest.digest(input)
            val copyLen = minOf(SHA256_BLOCK_BYTES, block.size, HEADER_LOCK_SIZE - offset)
            System.arraycopy(block, 0, mask, offset, copyLen)
            offset += copyLen
            blockIndex++
        }
        return mask
    }

    /**
     * Symmetrically scrambles or restores the first `min(4096, file.length())` bytes of [file]
     * in place and calls `raf.fd.sync()` to guarantee durability on storage.
     */
    fun toggleHeaderLockInPlace(file: File, vaultId: String) {
        RandomAccessFile(file, "rw").use { raf ->
            val fileLength = raf.length()
            if (fileLength <= 0L) return
            val n = minOf(HEADER_LOCK_SIZE.toLong(), fileLength).toInt()
            val header = ByteArray(n)
            raf.seek(0L)
            raf.readFully(header, 0, n)

            val mask = buildHeaderMask(vaultId)
            for (i in 0 until n) {
                header[i] = (header[i].toInt() xor mask[i].toInt()).toByte()
            }

            raf.seek(0L)
            raf.write(header, 0, n)
            raf.fd.sync()
        }
    }

    /**
     * Registers a header-locked `.oxv` file in the fast in-memory lookup map.
     */
    fun registerLockedFile(vaultFilePath: String, vaultId: String) {
        if (vaultFilePath.isBlank() || vaultId.isBlank()) return
        val file = File(vaultFilePath)
        val absPath = file.absolutePath
        headerLockedVaultIds[absPath] = vaultId
        headerLockedVaultIds[Uri.fromFile(file).toString()] = vaultId
        try {
            val canonical = file.canonicalPath
            if (canonical != absPath) {
                headerLockedVaultIds[canonical] = vaultId
                headerLockedVaultIds[Uri.fromFile(File(canonical)).toString()] = vaultId
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Removes a vault file from the in-memory header-lock lookup map (on restore or delete).
     */
    fun unregisterLockedFile(vaultFilePath: String) {
        if (vaultFilePath.isBlank()) return
        val file = File(vaultFilePath)
        headerLockedVaultIds.remove(file.absolutePath)
        headerLockedVaultIds.remove(Uri.fromFile(file).toString())
        try {
            val canonical = file.canonicalPath
            headerLockedVaultIds.remove(canonical)
            headerLockedVaultIds.remove(Uri.fromFile(File(canonical)).toString())
        } catch (_: Exception) {
        }
    }

    /**
     * Synchronizes the in-memory lookup table with persisted [VaultMediaEntry] records.
     * Legacy v1.2.0 entries (`isHeaderLocked == false`) are explicitly excluded so they
     * continue playing and thumbnailing untouched with zero XOR overhead.
     */
    fun syncRegistry(entries: List<VaultMediaEntry>) {
        val fresh = HashMap<String, String>(entries.size * 2)
        for (entry in entries) {
            if (!entry.isHeaderLocked) continue
            val path = entry.vaultFilePath
            if (path.isBlank()) continue
            val file = File(path)
            val vaultId = entry.id.ifBlank { file.nameWithoutExtension }
            if (vaultId.isBlank()) continue
            val absPath = file.absolutePath
            fresh[absPath] = vaultId
            fresh[Uri.fromFile(file).toString()] = vaultId
            try {
                val canonical = file.canonicalPath
                if (canonical != absPath) {
                    fresh[canonical] = vaultId
                    fresh[Uri.fromFile(File(canonical)).toString()] = vaultId
                }
            } catch (_: Exception) {
            }
        }
        headerLockedVaultIds.clear()
        headerLockedVaultIds.putAll(fresh)
    }

    /**
     * O(1) lookup for ExoPlayer (`OnyxVaultDataSource`), `OnyxThumbnailLoader`, and `SeekPreviewExtractor`.
     * Returns the `vaultId` ONLY if [uri] / [filePath] belongs to a header-locked `.oxv` entry;
     * returns `null` for normal videos, network streams, and legacy v1.2.0 unscrambled vault files.
     */
    fun lookupHeaderLockedVaultId(uri: Uri?, filePath: String? = null): String? {
        if (!filePath.isNullOrBlank()) {
            headerLockedVaultIds[filePath]?.let { return it }
            val normalized = File(filePath).absolutePath
            headerLockedVaultIds[normalized]?.let { return it }
        }
        if (uri != null) {
            val uriStr = uri.toString()
            headerLockedVaultIds[uriStr]?.let { return it }
            if (uri.scheme.equals("file", ignoreCase = true)) {
                val p = uri.path
                if (!p.isNullOrBlank()) {
                    headerLockedVaultIds[p]?.let { return it }
                    headerLockedVaultIds[File(p).absolutePath]?.let { return it }
                }
            }
        }
        return null
    }

    /**
     * Resolves `vaultId` using the O(1) in-memory map first, lazily syncing from [prefs] if needed
     * (e.g., immediately after cold process start before `applySortingAndGrouping` runs).
     */
    fun resolveHeaderLockedVaultId(
        uri: Uri?,
        prefs: NocturnePrefs,
        filePath: String? = null
    ): String? {
        lookupHeaderLockedVaultId(uri, filePath)?.let { return it }
        val candidatePath = filePath?.takeIf { it.isNotBlank() }
            ?: uri?.takeIf { it.scheme.equals("file", ignoreCase = true) }?.path
        if (!isVaultPath(candidatePath) && !isVaultPath(uri?.toString())) {
            return null
        }
        // Sync persisted entries once in case playback/thumbnail runs before ViewModel init completes
        syncRegistry(prefs.getVaultMediaEntries())
        return lookupHeaderLockedVaultId(uri, filePath)
    }

    /**
     * Context-based overload for callers without a direct [NocturnePrefs] reference
     * (e.g., [OnyxThumbnailLoader] and [com.example.player.SeekPreviewExtractor]).
     */
    fun resolveHeaderLockedVaultId(
        uri: Uri?,
        filePath: String?,
        context: Context?
    ): String? {
        lookupHeaderLockedVaultId(uri, filePath)?.let { return it }
        val candidatePath = filePath?.takeIf { it.isNotBlank() }
            ?: uri?.takeIf { it.scheme.equals("file", ignoreCase = true) }?.path
        if (!isVaultPath(candidatePath) && !isVaultPath(uri?.toString())) {
            return null
        }
        if (context != null) {
            try {
                syncRegistry(NocturnePrefs(context.applicationContext).getVaultMediaEntries())
            } catch (_: Exception) {
            }
        }
        return lookupHeaderLockedVaultId(uri, filePath)
    }

    /**
     * Startup sweeper: removes any orphaned `*.tmp` partial copy files from both the legacy
     * app-private `.onyx_vault` directory and the primary same-volume `.OnyxVault` directory.
     */
    fun sweepLeftoverTempFiles(context: Context) {
        val dirs = listOf(
            legacyVaultDir(context.applicationContext),
            primaryVaultDir()
        )
        for (dir in dirs) {
            try {
                if (!dir.exists() || !dir.isDirectory) continue
                val files = dir.listFiles() ?: continue
                for (child in files) {
                    if (child.isFile && child.name.endsWith(".tmp", ignoreCase = true)) {
                        try {
                            child.delete()
                        } catch (_: Exception) {
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
    }
}

/**
 * RAM-only [MediaDataSource] (API 23+, Onyx minSdk is 24+) that unmasks the first 4 KB of a
 * header-locked `.oxv` file on the fly so `MediaMetadataRetriever.setDataSource(...)` and
 * `MediaExtractor.setDataSource(...)` can decode Vault thumbnails without ever writing temp files
 * to disk.
 */
class OnyxVaultMediaDataSource(
    private val file: File,
    private val vaultId: String
) : MediaDataSource() {

    private val ioLock = Any()
    private val mask: ByteArray = OnyxVaultHeaderLock.buildHeaderMask(vaultId)
    private val raf: RandomAccessFile = RandomAccessFile(file, "r")
    private val fileLength: Long = raf.length()

    @Volatile
    private var closed: Boolean = false

    override fun getSize(): Long = fileLength

    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        synchronized(ioLock) {
            if (closed || position < 0L || position >= fileLength) return -1
            if (size <= 0) return 0

            val remaining = fileLength - position
            val toRead = minOf(size.toLong(), remaining).toInt()
            if (toRead <= 0) return -1

            raf.seek(position)
            val bytesRead = raf.read(buffer, offset, toRead)
            if (bytesRead <= 0) return -1

            if (position < HEADER_LOCK_SIZE) {
                val endPos = minOf(position + bytesRead, HEADER_LOCK_SIZE.toLong())
                var pos = position
                var bufIdx = offset
                while (pos < endPos) {
                    buffer[bufIdx] = (buffer[bufIdx].toInt() xor mask[pos.toInt()].toInt()).toByte()
                    pos++
                    bufIdx++
                }
            }
            return bytesRead
        }
    }

    override fun close() {
        synchronized(ioLock) {
            if (!closed) {
                closed = true
                try {
                    raf.close()
                } catch (_: Exception) {
                }
            }
        }
    }
}
