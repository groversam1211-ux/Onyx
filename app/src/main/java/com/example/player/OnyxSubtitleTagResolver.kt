package com.example.player

import androidx.media3.common.MimeTypes
import java.io.File
import java.net.URLDecoder
import java.util.Locale

/**
 * Lightweight, zero-blocking subtitle tag resolver for video thumbnail badges.
 *
 * Strictly uses normalized short labels: "SRT", "ASS", "VTT", "PGS", or "SUB".
 * Never probes container files (MKV/MP4) synchronously during scrolling.
 */
object OnyxSubtitleTagResolver {

    private val SIDECAR_PRIORITY: List<String> = listOf("SRT", "ASS", "VTT", "PGS", "SUB")

    fun normalizeExtensionToTag(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw
            .substringBefore('?')
            .substringBefore('#')
            .trim()
        if (cleaned.isEmpty()) return null
        val decoded = try {
            URLDecoder.decode(cleaned, Charsets.UTF_8.name())
        } catch (_: Exception) {
            cleaned
        }
        val leaf = decoded.substringAfterLast('/').substringAfterLast('\\').trim()
        val dotIdx = leaf.lastIndexOf('.')
        if (dotIdx < 0 || dotIdx == leaf.lastIndex) return null
        val ext = leaf.substring(dotIdx + 1).lowercase(Locale.US)
        return mapRawExtensionToTag(ext)
    }

    fun mapRawExtensionToTag(ext: String): String? = when (ext.lowercase(Locale.US)) {
        "srt" -> "SRT"
        "ass", "ssa" -> "ASS"
        "vtt" -> "VTT"
        "pgs", "sup" -> "PGS"
        "sub", "idx" -> "SUB"
        else -> null
    }

    fun normalizeMimeToTag(mimeType: String?): String? {
        val raw = mimeType?.trim()?.lowercase(Locale.US) ?: return null
        if (raw.isEmpty()) return null
        return when (raw) {
            MimeTypes.APPLICATION_SUBRIP, "application/x-subrip", "text/srt", "srt" -> "SRT"
            MimeTypes.TEXT_SSA, "text/x-ssa", "text/x-ass", "application/x-ass", "ass", "ssa", "ass / ssa" -> "ASS"
            MimeTypes.TEXT_VTT, "text/webvtt", "vtt", "webvtt" -> "VTT"
            MimeTypes.APPLICATION_PGS, "pgs", "pgs · image" -> "PGS"
            MimeTypes.APPLICATION_VOBSUB,
            MimeTypes.APPLICATION_DVBSUBS,
            MimeTypes.APPLICATION_TTML,
            MimeTypes.APPLICATION_TX3G,
            MimeTypes.APPLICATION_CEA608,
            MimeTypes.APPLICATION_CEA708,
            "vobsub", "vobsub · image", "sub", "dvb", "dvb · image", "ttml", "tx3g", "cc" -> "SUB"
            else -> when {
                raw.contains("subrip") || raw.contains("srt") -> "SRT"
                raw.contains("ssa") || raw.contains("ass") -> "ASS"
                raw.contains("vtt") -> "VTT"
                raw.contains("pgs") -> "PGS"
                raw.contains("vobsub") || raw.contains("dvbsub") || raw.contains("sub") ||
                    raw.contains("ttml") || raw.contains("tx3g") || raw.contains("cea") -> "SUB"
                else -> null
            }
        }
    }

    /**
     * Resolves a normalized tag from a manually chosen subtitle URI and optional label.
     */
    fun resolveExternalTag(externalUri: String?, trackLabel: String? = null): String? {
        return normalizeExtensionToTag(externalUri)
            ?: normalizeExtensionToTag(trackLabel)
            ?: normalizeMimeToTag(trackLabel)
    }

    /**
     * Extracts a clean lowercase base filename (no directory, no extension) for O(1) sidecar lookup.
     */
    fun videoBaseNameLower(pathOrDisplayName: String?): String? {
        if (pathOrDisplayName.isNullOrBlank()) return null
        val leaf = pathOrDisplayName.substringAfterLast('/').substringAfterLast('\\').trim()
        if (leaf.isEmpty()) return null
        val dotIdx = leaf.lastIndexOf('.')
        val base = if (dotIdx > 0) leaf.substring(0, dotIdx) else leaf
        return base.trim().lowercase(Locale.US).takeIf { it.isNotEmpty() }
    }

    /**
     * Indexes all sidecar subtitle files inside [folderPath] once on Dispatchers.IO.
     * Returns Map<lowercaseVideoBaseName, normalizedTag> ("SRT", "ASS", "VTT", "PGS", "SUB").
     */
    fun indexFolderSidecars(folderPath: String): Map<String, String> {
        val dir = File(folderPath)
        if (!dir.exists() || !dir.isDirectory) return emptyMap()
        val files = try {
            dir.listFiles()
        } catch (_: Exception) {
            null
        } ?: return emptyMap()

        val result = HashMap<String, String>()
        for (file in files) {
            if (!file.isFile) continue
            val name = file.name
            val dotIdx = name.lastIndexOf('.')
            if (dotIdx <= 0 || dotIdx == name.lastIndex) continue
            val ext = name.substring(dotIdx + 1)
            val tag = mapRawExtensionToTag(ext) ?: continue
            val rawBase = name.substring(0, dotIdx).trim().lowercase(Locale.US)
            if (rawBase.isEmpty()) continue
            recordWithPriority(result, rawBase, tag)

            // Also index "Movie.Name.en.srt" -> "movie.name" so common language-tagged sidecars match cleanly
            val langDotIdx = rawBase.lastIndexOf('.')
            if (langDotIdx > 0 && rawBase.length - langDotIdx - 1 in 2..3) {
                val stripped = rawBase.substring(0, langDotIdx).trim()
                if (stripped.isNotEmpty() && stripped !in result) {
                    result[stripped] = tag
                }
            }
        }
        return result
    }

    private fun recordWithPriority(map: MutableMap<String, String>, key: String, newTag: String) {
        val existing = map[key]
        if (existing == null) {
            map[key] = newTag
            return
        }
        val existingRank = SIDECAR_PRIORITY.indexOf(existing).let { if (it < 0) Int.MAX_VALUE else it }
        val newRank = SIDECAR_PRIORITY.indexOf(newTag).let { if (it < 0) Int.MAX_VALUE else it }
        if (newRank < existingRank) {
            map[key] = newTag
        }
    }

    /**
     * Strict priority resolution (O(1) map lookups only):
     * 1. Manually selected/persisted external subtitle
     * 2. Same-folder sidecar subtitle map
     * 3. Cached embedded subtitle track detected during playback
     */
    fun resolveSubtitleTag(
        videoUri: String,
        videoPath: String,
        displayName: String,
        manualExternalTags: Map<String, String>,
        folderSidecarMaps: Map<String, Map<String, String>>,
        cachedEmbeddedTags: Map<String, String>
    ): String? {
        manualExternalTags[videoUri]?.let { return it }

        val parentPath = if (videoPath.isNotBlank()) {
            val slashIdx = videoPath.lastIndexOf('/')
            if (slashIdx > 0) videoPath.substring(0, slashIdx) else ""
        } else {
            ""
        }
        if (parentPath.isNotEmpty()) {
            val sidecarMap = folderSidecarMaps[parentPath]
            if (!sidecarMap.isNullOrEmpty()) {
                val base = videoBaseNameLower(videoPath) ?: videoBaseNameLower(displayName)
                if (base != null) {
                    sidecarMap[base]?.let { return it }
                }
            }
        }

        cachedEmbeddedTags[videoUri]?.let { return it }
        return null
    }
}
