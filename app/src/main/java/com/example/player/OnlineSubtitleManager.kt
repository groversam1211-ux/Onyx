package com.example.player

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.example.BuildConfig
import com.example.data.NocturnePrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.nio.charset.StandardCharsets
import java.util.Locale
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLException
import javax.net.ssl.SSLSocketFactory

data class OnlineSubtitleLanguageOption(
    val code: String,
    val displayName: String,
    val shortLabel: String
)

data class OnlineSubtitleResult(
    val subtitleId: String,
    val fileId: Int,
    val fileName: String,
    val release: String,
    val language: String,
    val downloadCount: Int,
    val rating: Double,
    val isHashMatch: Boolean,
    val hearingImpaired: Boolean,
    val fps: Double,
    val featureTitle: String = "",
    val parentTitle: String = "",
    val featureYear: Int? = null,
    val relevanceTier: Int = 1,
    val tokenScore: Double = 0.0
)

data class ParsedSubtitleQuery(
    val titleOnly: String,
    val year: Int?,
    val seasonNumber: Int?,
    val episodeNumber: Int?
)

data class OnlineSubtitleSearchResponse(
    val results: List<OnlineSubtitleResult>,
    val movieHash: String?,
    val queryUsed: String
)

data class OnlineSubtitleDownloadResult(
    val localFile: File,
    val localUri: Uri,
    val fileName: String,
    val language: String,
    val remaining: Int?,
    val resetTimeUtc: String?
)

data class OpenSubtitlesLoginInfo(
    val token: String,
    val baseUrl: String,
    val allowedDownloads: Int,
    val userLevel: String,
    val username: String
)

sealed class OnlineSubtitleOutcome<out T> {
    data class Success<T>(val data: T) : OnlineSubtitleOutcome<T>()
    data class Error(val message: String, val statusCode: Int? = null) : OnlineSubtitleOutcome<Nothing>()
}

/**
 * Self-contained OpenSubtitles REST API v1 client + 64-bit Movie Hash calculator + Smart Filename Cleaner.
 * Uses only built-in HttpURLConnection, org.json, and Kotlin Coroutines on Dispatchers.IO.
 * Zero hardcoded API keys — uses the user's configured OpenSubtitles API key from NocturnePrefs.
 */
class OnlineSubtitleManager(
    private val context: Context,
    private val prefs: NocturnePrefs
) {
    companion object {
        private const val DEFAULT_API_HOST = "api.opensubtitles.com"
        private const val DEFAULT_BASE_URL = "https://api.opensubtitles.com/api/v1"
        private const val USER_AGENT = "OnyxPlayer v1.0"
        private const val HASH_CHUNK_BYTES = 65_536 // 64 KB
        private const val MIN_HASH_FILE_SIZE = 131_072L // 128 KB
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 20_000
        private const val WRITE_TIMEOUT_MS = 15_000
        private const val MAX_SUBTITLE_DOWNLOAD_BYTES = 8 * 1024 * 1024 // 8 MB safety cap

        val SUPPORTED_LANGUAGES: List<OnlineSubtitleLanguageOption> = listOf(
            OnlineSubtitleLanguageOption("en", "English", "EN"),
            OnlineSubtitleLanguageOption("hi", "Hindi", "HI"),
            OnlineSubtitleLanguageOption("es", "Spanish", "ES"),
            OnlineSubtitleLanguageOption("fr", "French", "FR"),
            OnlineSubtitleLanguageOption("de", "German", "DE"),
            OnlineSubtitleLanguageOption("ja", "Japanese", "JA"),
            OnlineSubtitleLanguageOption("ko", "Korean", "KO"),
            OnlineSubtitleLanguageOption("ar", "Arabic", "AR"),
            OnlineSubtitleLanguageOption("pt-pt,pt-br", "Portuguese", "PT"),
            OnlineSubtitleLanguageOption("ru", "Russian", "RU"),
            OnlineSubtitleLanguageOption("id", "Indonesian", "ID"),
            OnlineSubtitleLanguageOption("it", "Italian", "IT"),
            OnlineSubtitleLanguageOption("zh-cn", "Chinese", "ZH"),
            OnlineSubtitleLanguageOption("", "All Languages", "ALL")
        )

        fun languageOptionForCode(code: String): OnlineSubtitleLanguageOption {
            val normalized = code.trim().lowercase(Locale.ROOT)
            return SUPPORTED_LANGUAGES.firstOrNull { it.code.equals(normalized, ignoreCase = true) }
                ?: SUPPORTED_LANGUAGES.first()
        }

        private fun safeRegex(pattern: String, ignoreCase: Boolean = false): Regex? = runCatching {
            if (ignoreCase) Regex(pattern, RegexOption.IGNORE_CASE) else Regex(pattern)
        }.getOrNull()

        private fun String.replaceIfRegex(regex: Regex?, replacement: String): String {
            return if (regex != null) {
                runCatching { this.replace(regex, replacement) }.getOrDefault(this)
            } else {
                this
            }
        }

        private val VIDEO_EXTENSION_REGEX: Regex? by lazy {
            safeRegex(
                "\\.(mkv|mp4|avi|mov|m4v|webm|ts|m2ts|wmv|flv|3gp|mpg|mpeg|ogm|vob|rmvb)$",
                ignoreCase = true
            )
        }

        // Android ICU-safe bracket patterns: every literal [, ], (, ), {, } is explicitly escaped
        private val BRACKET_YEAR_REGEX: Regex? by lazy {
            safeRegex("(?:\\[|\\()\\s*((?:19|20)\\d{2})\\s*(?:\\]|\\))")
        }
        private val BRACKET_EPISODE_REGEX: Regex? by lazy {
            safeRegex(
                "(?:\\[|\\()\\s*(S\\d{1,2}E\\d{1,3}(?:-?E\\d{1,3})?)\\s*(?:\\]|\\))",
                ignoreCase = true
            )
        }
        private val BRACKET_BLOCK_REGEX: Regex? by lazy {
            safeRegex("\\[[^\\]]*\\]|\\([^\\)]*\\)|\\{[^\\}]*\\}")
        }

        // Strip trailing release group / piracy site domain suffixes like "-HDHub4u.Ms", "-YTS.MX", "-SPARKS"
        private val TRAILING_SITE_GROUP_REGEX: Regex? by lazy {
            safeRegex("-[A-Za-z0-9]+(?:\\.[A-Za-z0-9]{1,8})+$", ignoreCase = true)
        }
        private val TRAILING_TAG_GROUP_REGEX: Regex? by lazy {
            safeRegex(
                "(\\b(?:2160p|1080p|1080i|720p|576p|480p|360p|4k|8k|uhd|hdr10\\+?|hdr|sdr|dovi|dv|" +
                    "web-?dl|webrip|bluray|blu-?ray|bdrip|brrip|remux|hdtv|dvdrip|hdrip|" +
                    "hevc|avc|av1|x265|x264|h\\.?265|h\\.?264|10-?bit|8-?bit|" +
                    "aac\\d{0,2}(?:\\.\\d)?|ac3|e-?ac3|ddp\\d{0,2}(?:\\.\\d)?|dd\\d{0,2}(?:\\.\\d)?|dts(?:-?hd)?|atmos|truehd|" +
                    "esubs?|hindi|english|dual|multi))-[A-Za-z0-9._]{2,24}$",
                ignoreCase = true
            )
        }
        private val KNOWN_SITE_TOKEN_REGEX: Regex? by lazy {
            safeRegex(
                "(?:^|\\b)(?:www\\.)?(?:hdhub4u|vegamovies|moviesmod|filmyzilla|filmywap|katmoviehd|" +
                    "mkvcinemas|bollyflix|pagalworld|mp4moviez|tamilmv|tamilrockers|yts|yify|rarbg|" +
                    "torrentgalaxy|1337x|eztv)(?:\\.[a-z0-9]{2,6})?(?:\\b|$)",
                ignoreCase = true
            )
        }

        // Strip dot/hyphen compound specs BEFORE converting dots to spaces (e.g., DDP5.1, H.264, 4K-2160p, 5.1)
        private val PRE_SPLIT_SPEC_REGEX: Regex? by lazy {
            safeRegex(
                "(?:^|\\b)(" +
                    "(?:4k|8k|uhd)[-_. ]?(?:2160p|4320p)|" +
                    "(?:ddp|dd\\+|dd|e-?ac3|ac3|aac|dts(?:-?hd)?(?:\\s*ma)?|truehd|atmos|flac|opus)\\s*[257]\\.[01](?:\\.[24])?|" +
                    "[257]\\.[01](?:\\.[24])?|" +
                    "[hx]\\.?26[45]|" +
                    "web-?dl|blu-?ray|dts-?hd|dts-?x|e-?ac3|10-?bit|8-?bit|hdr10\\+" +
                    ")(?:\\b|$)",
                ignoreCase = true
            )
        }

        private val RELEASE_TAG_REGEX: Regex? by lazy {
            safeRegex(
                "(?:^|\\b)(" +
                    "4320p|2160p|1080p|1080i|720p|576p|480p|360p|4k|8k|uhd|fhd|hd|sd|" +
                    "bluray|blu-ray|bdrip|brrip|bdremux|remux|web-dl|webdl|webrip|web|hdrip|hdtv|dvdrip|dvdscr|camrip|hdcam|telesync|" +
                    "x264|x265|h264|h265|hevc|avc|av1|vp9|xvid|divx|mpeg2|" +
                    "hdr10plus|hdr10|hdr|dovi|dv|dolby\\s*vision|hlg|sdr|" +
                    "10bit|8bit|hi10p|hi10|" +
                    "dtshd|dtsx|dts|truehd|atmos|ddp5|ddp|dd5|dd\\+|eac3|ac3|aac|flac|alac|opus|mp3|lpcm|pcm|" +
                    "6ch|8ch|2ch|" +
                    "repack|proper|rerip|internal|extended(?:\\s*cut)?|director'?s?\\s*cut|unrated|theatrical|uncut|imax|hybrid|open\\s*matte|" +
                    "dual\\s*audio|multi\\s*audio|dual|audio|multi|esubs?|msubs?|hc|subbed|dubbed|subs?|" +
                    "amzn|amazon|nf|netflix|dsnp|disney\\+?|hmax|atvp|hulu|pcok|pmtp|jc|jiocinema|zee5|sonyliv|hotstar|ma|" +
                    "sparks|geckos|fgt|evo|psa|qxr|tigole|pahe|galaxyrg|cmrg|ntb|flux|bone|successfulcrab|playweb|framestor|epsilon|ctrlhd|don" +
                    ")(?:\\b|$)",
                ignoreCase = true
            )
        }

        // Language tags stripped when not the leading word of the title (no lookbehind; captures preceding space)
        private val TRAILING_LANGUAGE_TAG_REGEX: Regex? by lazy {
            safeRegex(
                "(\\s+)(?:hindi|english|eng|hin|tamil|telugu|malayalam|kannada|bengali|punjabi|marathi|" +
                    "korean|japanese|spanish|french|german|italian|russian|arabic|chinese)(?:\\b|$)",
                ignoreCase = true
            )
        }
        private val PROTECTED_NUMBER_PREFIXES = setOf(
            "part", "pt", "vol", "volume", "season", "episode", "chapter", "book", "act", "phase", "round", "stage"
        )
        private val DANGLING_HYPHEN_REGEX: Regex? by lazy { safeRegex("(?:^|\\s)-+(?:\\s|$)|-+$") }
        private val MULTI_SPACE_REGEX: Regex? by lazy { safeRegex("\\s+") }
        private val NON_ALNUM_FILE_REGEX: Regex? by lazy { safeRegex("[^A-Za-z0-9_-]") }

        // Android ICU-safe lazy regexes for structured title/year/season-episode query parsing & relevance scoring
        private val SEASON_EPISODE_SXXEXX_REGEX: Regex? by lazy {
            safeRegex("\\bS(\\d{1,2})\\s*E(\\d{1,3})\\b", ignoreCase = true)
        }
        private val SEASON_EPISODE_NXNN_REGEX: Regex? by lazy {
            safeRegex("\\b(\\d{1,2})x(\\d{2,3})\\b", ignoreCase = true)
        }
        private val YEAR_TOKEN_REGEX: Regex? by lazy {
            safeRegex("\\b((?:19|20)\\d{2})\\b")
        }
        private val WORD_TOKEN_REGEX: Regex? by lazy {
            safeRegex("[a-z0-9]+")
        }

        private fun sanitizeHeaderValue(raw: String): String =
            raw.trim().filter { it >= ' ' && it != '\u007F' }
    }

    fun hasBuiltInApiKey(): Boolean = sanitizeHeaderValue(BuildConfig.OPENSUBTITLES_API_KEY).isNotEmpty()

    fun resolveBaseUrl(): String {
        val configured = sanitizeHeaderValue(BuildConfig.OPENSUBTITLES_BASE_URL).trimEnd('/')
        return if (configured.startsWith("https://", ignoreCase = true) ||
            configured.startsWith("http://", ignoreCase = true)
        ) {
            configured
        } else {
            DEFAULT_BASE_URL
        }
    }

    private fun isUsingCustomProxyBaseUrl(): Boolean =
        !resolveBaseUrl().equals(DEFAULT_BASE_URL, ignoreCase = true)

    fun resolveEffectiveApiKey(explicitApiKey: String? = null): String {
        val userSavedApiKey = sanitizeHeaderValue(explicitApiKey ?: prefs.openSubtitlesApiKey)
        return userSavedApiKey.takeIf { it.isNotBlank() }
            ?: sanitizeHeaderValue(BuildConfig.OPENSUBTITLES_API_KEY)
    }

    fun hasConfiguredApiKey(): Boolean = resolveEffectiveApiKey().isNotBlank()

    fun isLoggedIn(): Boolean = prefs.openSubtitlesJwtToken.isNotBlank() && prefs.openSubtitlesUsername.isNotBlank()

    /**
     * Cleans raw video filenames into a focused OpenSubtitles search query while preserving
     * clean title, 4-digit release years, and SxxExx season/episode markers.
     */
    fun cleanFilenameForSearch(rawName: String): String = runCatching {
        val base = rawName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .trim()
            .replaceIfRegex(VIDEO_EXTENSION_REGEX, "")
            .trim()
        if (base.isEmpty()) return@runCatching ""

        // Preserve bracketed release years "(2023)" / "[2023]" and episode markers "(S01E02)"
        // before stripping all remaining [...] and (...) blocks.
        var working = base
            .replaceIfRegex(BRACKET_YEAR_REGEX, " $1 ")
            .replaceIfRegex(BRACKET_EPISODE_REGEX, " $1 ")
            .replaceIfRegex(BRACKET_BLOCK_REGEX, " ")
            .trim()

        // Strip trailing release-group / site suffixes (e.g. "-HDHub4u.Ms", "-YTS.MX", "-SPARKS")
        working = working
            .replaceIfRegex(TRAILING_SITE_GROUP_REGEX, "")
            .replaceIfRegex(TRAILING_TAG_GROUP_REGEX, "$1")
            .replaceIfRegex(KNOWN_SITE_TOKEN_REGEX, " ")

        // Strip dot/hyphen compound codec/audio/resolution tags before turning dots into spaces
        // (prevents "DDP5.1" from leaving a stray "1" or "4K-2160p" from leaving a stray "-")
        working = working.replaceIfRegex(PRE_SPLIT_SPEC_REGEX, " ")

        // Convert dots, underscores, and spaced hyphens to spaces
        working = working
            .replace('.', ' ')
            .replace('_', ' ')
            .replace(" - ", " ")

        val beforeTagStrip = working
        working = working
            .replaceIfRegex(RELEASE_TAG_REGEX, " ")
            .replaceIfRegex(TRAILING_LANGUAGE_TAG_REGEX, "$1")
            .replaceIfRegex(DANGLING_HYPHEN_REGEX, " ")
            .replaceIfRegex(MULTI_SPACE_REGEX, " ")
            .trim()

        val hadMetadataStripped = working != beforeTagStrip.replaceIfRegex(MULTI_SPACE_REGEX, " ").trim() ||
            working != base
        if (hadMetadataStripped) {
            val tokens = working.split(' ').filter { it.isNotEmpty() }.toMutableList()
            while (tokens.size >= 2) {
                val last = tokens.last().lowercase(Locale.ROOT)
                val prev = tokens[tokens.size - 2].lowercase(Locale.ROOT)
                if ((last == "1" && prev !in PROTECTED_NUMBER_PREFIXES) || last == "ms") {
                    tokens.removeAt(tokens.lastIndex)
                } else {
                    break
                }
            }
            working = tokens.joinToString(" ")
                .replaceIfRegex(DANGLING_HYPHEN_REGEX, " ")
                .replaceIfRegex(MULTI_SPACE_REGEX, " ")
                .trim()
        }

        working.ifBlank {
            base.replace('.', ' ').replace('_', ' ').replaceIfRegex(MULTI_SPACE_REGEX, " ").trim()
        }
    }.getOrElse {
        rawName.substringAfterLast('/').substringAfterLast('\\').substringBeforeLast('.').replace('.', ' ').trim()
    }

    /**
     * Standard OpenSubtitles 64-bit Movie Hash calculator:
     * hash = fileSize + sum(first 64KB as little-endian 64-bit longs) + sum(last 64KB as little-endian 64-bit longs)
     * formatted as 16-char lowercase hex ("%016x").
     * Returns null safely if URI is non-seekable, inaccessible, or smaller than 128 KB.
     */
    suspend fun computeOpenSubtitlesHash(videoUri: Uri?): String? = withContext(Dispatchers.IO) {
        if (videoUri == null) return@withContext null
        val scheme = videoUri.scheme?.lowercase(Locale.ROOT)
        if (scheme == "http" || scheme == "https" || scheme == "rtsp") return@withContext null

        var pfd: ParcelFileDescriptor? = null
        try {
            pfd = if (scheme == "file" && !videoUri.path.isNullOrBlank()) {
                val file = File(videoUri.path!!)
                if (!file.exists() || !file.canRead()) return@withContext null
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            } else {
                context.contentResolver.openFileDescriptor(videoUri, "r")
            } ?: return@withContext null

            FileInputStream(pfd.fileDescriptor).use { fis ->
                val channel = fis.channel
                val fileSize = channel.size()
                if (fileSize < MIN_HASH_FILE_SIZE) return@withContext null

                var hash: Long = fileSize
                val headBuf = readExactly(channel, 0L, HASH_CHUNK_BYTES) ?: return@withContext null
                hash += sumLittleEndianLongs(headBuf)

                val tailBuf = readExactly(channel, fileSize - HASH_CHUNK_BYTES, HASH_CHUNK_BYTES)
                    ?: return@withContext null
                hash += sumLittleEndianLongs(tailBuf)

                String.format(Locale.US, "%016x", hash)
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { pfd?.close() }
        }
    }

    private fun readExactly(channel: FileChannel, offset: Long, byteCount: Int): ByteBuffer? {
        channel.position(offset)
        val buffer = ByteBuffer.allocate(byteCount).order(ByteOrder.LITTLE_ENDIAN)
        while (buffer.hasRemaining()) {
            val read = channel.read(buffer)
            if (read <= 0) return null
        }
        buffer.flip()
        return buffer
    }

    private fun sumLittleEndianLongs(buffer: ByteBuffer): Long {
        var sum = 0L
        val longCount = buffer.remaining() / 8
        for (i in 0 until longCount) {
            sum += buffer.long
        }
        return sum
    }

    /**
     * Parses a cleaned search query (and optional original filename fallback) into structured
     * OpenSubtitles REST fields: titleOnly, year (1900..2099), seasonNumber, and episodeNumber.
     * Example: "Lust Stories 2 2023" -> titleOnly = "Lust Stories 2", year = 2023.
     */
    fun parseSearchQuery(query: String, originalFilename: String? = null): ParsedSubtitleQuery = runCatching {
        var working = query.trim()
        var seasonNumber: Int? = null
        var episodeNumber: Int? = null

        fun extractSeasonEpisode(source: String): Triple<Int, Int, IntRange>? {
            val sxe = SEASON_EPISODE_SXXEXX_REGEX?.find(source)
            if (sxe != null) {
                val s = sxe.groupValues.getOrNull(1)?.toIntOrNull()
                val e = sxe.groupValues.getOrNull(2)?.toIntOrNull()
                if (s != null && e != null) return Triple(s, e, sxe.range)
            }
            val nxn = SEASON_EPISODE_NXNN_REGEX?.find(source)
            if (nxn != null) {
                val s = nxn.groupValues.getOrNull(1)?.toIntOrNull()
                val e = nxn.groupValues.getOrNull(2)?.toIntOrNull()
                if (s != null && e != null) return Triple(s, e, nxn.range)
            }
            return null
        }

        val querySe = extractSeasonEpisode(working)
        if (querySe != null) {
            seasonNumber = querySe.first
            episodeNumber = querySe.second
            working = working.removeRange(querySe.third).trim()
        } else if (!originalFilename.isNullOrBlank()) {
            val fileSe = extractSeasonEpisode(originalFilename)
            if (fileSe != null) {
                seasonNumber = fileSe.first
                episodeNumber = fileSe.second
            }
        }

        var year: Int? = null
        val yearMatches = YEAR_TOKEN_REGEX?.findAll(working)?.toList().orEmpty()
        if (yearMatches.isNotEmpty()) {
            // Prefer the last 4-digit year token so titles containing years (e.g., "Blade Runner 2049 2017")
            // preserve the title and extract the release year cleanly.
            val candidateMatch = yearMatches.last()
            val candidateYear = candidateMatch.groupValues.getOrNull(1)?.toIntOrNull()
            val stripped = working.removeRange(candidateMatch.range)
                .replaceIfRegex(DANGLING_HYPHEN_REGEX, " ")
                .replaceIfRegex(MULTI_SPACE_REGEX, " ")
                .trim()
            if (candidateYear != null && candidateYear in 1900..2099 && stripped.isNotEmpty()) {
                year = candidateYear
                working = stripped
            }
        }

        val titleOnly = working
            .replaceIfRegex(DANGLING_HYPHEN_REGEX, " ")
            .replaceIfRegex(MULTI_SPACE_REGEX, " ")
            .trim()
            .ifEmpty { query.trim() }

        ParsedSubtitleQuery(
            titleOnly = titleOnly,
            year = year,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber
        )
    }.getOrElse {
        ParsedSubtitleQuery(
            titleOnly = query.trim(),
            year = null,
            seasonNumber = null,
            episodeNumber = null
        )
    }

    private fun tokenizeForMatch(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        val lower = text.lowercase(Locale.ROOT)
        val regex = WORD_TOKEN_REGEX
        return if (regex != null) {
            runCatching { regex.findAll(lower).map { it.value }.toList() }.getOrDefault(emptyList())
        } else {
            lower.split(' ', '.', '_', '-', ':', '/', '(', ')', '[', ']')
                .map { token -> token.filter { ch -> ch.isLetterOrDigit() } }
                .filter { it.isNotEmpty() }
        }
    }

    private fun computeTokenCoverage(queryTokens: Set<String>, candidateText: String): Double {
        if (queryTokens.isEmpty()) return 1.0
        if (candidateText.isBlank()) return 0.0
        val candidateTokens = tokenizeForMatch(candidateText).toSet()
        if (candidateTokens.isEmpty()) return 0.0
        val matched = queryTokens.count { it in candidateTokens }
        return matched.toDouble() / queryTokens.size.toDouble()
    }

    private fun parseAndRankResults(
        responseBody: String,
        cleanLang: String,
        parsedQuery: ParsedSubtitleQuery
    ): List<OnlineSubtitleResult> {
        val root = JSONObject(responseBody)
        val dataArray = root.optJSONArray("data") ?: return emptyList()
        val queryTokens = tokenizeForMatch(parsedQuery.titleOnly).toSet()

        val scored = mutableListOf<OnlineSubtitleResult>()
        for (i in 0 until dataArray.length()) {
            val item = dataArray.optJSONObject(i) ?: continue
            val attrs = item.optJSONObject("attributes") ?: continue
            val files = attrs.optJSONArray("files")
            val firstFile = files?.optJSONObject(0) ?: continue
            val fileId = firstFile.optInt("file_id", -1)
            if (fileId <= 0) continue

            val release = attrs.optString("release", "").trim()
            val fileName = firstFile.optString("file_name", "").trim()
                .ifEmpty { release.ifEmpty { "Subtitle_$fileId.srt" } }
            val lang = attrs.optString("language", cleanLang.ifEmpty { "und" }).trim()
            val downloadCount = attrs.optInt("download_count", 0)
            val rating = attrs.optDouble("ratings", 0.0).takeIf { !it.isNaN() } ?: 0.0
            val isHashMatch = attrs.optBoolean("moviehash_match", false)
            val hearingImpaired = attrs.optBoolean("hearing_impaired", false)
            val fps = attrs.optDouble("fps", 0.0).takeIf { !it.isNaN() } ?: 0.0

            val featureDetails = attrs.optJSONObject("feature_details")
            val featureTitle = featureDetails?.optString("title", "")?.trim().orEmpty()
            val parentTitle = featureDetails?.optString("parent_title", "")?.trim().orEmpty()
            val featureYear = featureDetails?.let { fd ->
                if (fd.has("year") && !fd.isNull("year")) {
                    fd.optInt("year", -1).takeIf { it in 1900..2099 }
                } else {
                    null
                }
            }

            val combinedFeatureTitle = listOf(parentTitle, featureTitle)
                .filter { it.isNotBlank() }
                .joinToString(" ")
            val featureCoverage = maxOf(
                computeTokenCoverage(queryTokens, featureTitle),
                computeTokenCoverage(queryTokens, parentTitle),
                computeTokenCoverage(queryTokens, combinedFeatureTitle)
            )
            val releaseCoverage = maxOf(
                computeTokenCoverage(queryTokens, release),
                computeTokenCoverage(queryTokens, fileName)
            )
            val bestCoverage = maxOf(featureCoverage, releaseCoverage)
            val effectiveFeatureCoverage = if (featureTitle.isBlank() && parentTitle.isBlank()) {
                releaseCoverage
            } else {
                featureCoverage
            }
            val yearMatches = parsedQuery.year == null || featureYear == null || featureYear == parsedQuery.year

            val tier = when {
                isHashMatch -> 3
                effectiveFeatureCoverage >= 0.80 && yearMatches -> 2
                bestCoverage >= 0.60 -> 1
                else -> 0
            }

            scored.add(
                OnlineSubtitleResult(
                    subtitleId = item.optString("id", fileId.toString()),
                    fileId = fileId,
                    fileName = fileName,
                    release = release.ifEmpty { fileName },
                    language = lang,
                    downloadCount = downloadCount,
                    rating = rating,
                    isHashMatch = isHashMatch,
                    hearingImpaired = hearingImpaired,
                    fps = fps,
                    featureTitle = featureTitle,
                    parentTitle = parentTitle,
                    featureYear = featureYear,
                    relevanceTier = tier,
                    tokenScore = bestCoverage
                )
            )
        }

        // Filter out Tier 0 unrelated junk (< 50% / below Tier 1) whenever at least 1 Tier 1-3 match exists
        val qualified = scored.filter { it.relevanceTier >= 1 }
        val finalPool = if (qualified.isNotEmpty()) {
            qualified
        } else {
            val nonJunk = scored.filter { it.tokenScore >= 0.50 }
            if (nonJunk.isNotEmpty()) nonJunk else scored
        }

        return finalPool.sortedWith(
            compareByDescending<OnlineSubtitleResult> { it.relevanceTier }
                .thenByDescending { it.tokenScore }
                .thenByDescending { it.downloadCount }
        )
    }

    /**
     * Searches OpenSubtitles REST API v1 using structured query parsing (titleOnly, year,
     * season_number, episode_number, type), alphabetically sorted parameters, automatic
     * no-year fallback, and 4-tier client-side relevance scoring.
     */
    suspend fun searchSubtitles(
        query: String,
        languageCode: String,
        videoUri: Uri? = null,
        explicitApiKey: String? = null,
        includeMovieHash: Boolean = true,
        originalFilename: String? = null
    ): OnlineSubtitleOutcome<OnlineSubtitleSearchResponse> = withContext(Dispatchers.IO) {
        val apiKey = resolveEffectiveApiKey(explicitApiKey)
        if (apiKey.isEmpty()) {
            return@withContext OnlineSubtitleOutcome.Error(
                "No OpenSubtitles API key configured. Add a free key in Settings -> Subtitles or enter it above."
            )
        }

        val cleanedQuery = query.trim()
        val movieHash = if (includeMovieHash) computeOpenSubtitlesHash(videoUri) else null
        if (cleanedQuery.isEmpty() && movieHash.isNullOrEmpty()) {
            return@withContext OnlineSubtitleOutcome.Error("Enter a movie or episode title to search.")
        }

        val parsedQuery = parseSearchQuery(
            query = cleanedQuery,
            originalFilename = if (includeMovieHash) originalFilename else null
        )
        val cleanLang = languageCode.trim().lowercase(Locale.ROOT)

        fun buildSearchEndpoint(includeYear: Boolean): String {
            // Strictly alphabetical lowercase query keys to prevent OpenSubtitles 301 redirects
            val sortedParams = sortedMapOf<String, String>()
            if (parsedQuery.episodeNumber != null) {
                sortedParams["episode_number"] = parsedQuery.episodeNumber.toString()
            }
            if (cleanLang.isNotEmpty()) {
                sortedParams["languages"] = cleanLang
            }
            if (!movieHash.isNullOrEmpty()) {
                sortedParams["moviehash"] = movieHash.lowercase(Locale.ROOT)
            }
            if (parsedQuery.titleOnly.isNotEmpty()) {
                sortedParams["query"] = parsedQuery.titleOnly.lowercase(Locale.ROOT)
            }
            if (parsedQuery.seasonNumber != null) {
                sortedParams["season_number"] = parsedQuery.seasonNumber.toString()
            }
            if (parsedQuery.seasonNumber != null && parsedQuery.episodeNumber != null) {
                sortedParams["type"] = "episode"
            }
            if (includeYear && parsedQuery.year != null) {
                sortedParams["year"] = parsedQuery.year.toString()
            }
            val queryString = sortedParams.entries.joinToString("&") { (key, value) ->
                "${key.lowercase(Locale.ROOT)}=${URLEncoder.encode(value, "UTF-8")}"
            }
            return "${resolveBaseUrl()}/subtitles?$queryString"
        }

        val searchedWithYear = parsedQuery.year != null
        var httpResp = executeJsonRequest(
            urlString = buildSearchEndpoint(includeYear = searchedWithYear),
            method = "GET",
            apiKey = apiKey,
            bearerToken = null,
            jsonBody = null
        )

        if (httpResp.exception != null) {
            return@withContext OnlineSubtitleOutcome.Error(mapNetworkException(httpResp.exception))
        }

        if (httpResp.statusCode !in 200..299) {
            return@withContext OnlineSubtitleOutcome.Error(
                message = mapHttpError(httpResp.statusCode, httpResp.body),
                statusCode = httpResp.statusCode
            )
        }

        return@withContext try {
            var ranked = parseAndRankResults(httpResp.body, cleanLang, parsedQuery)

            // Automatic fallback: if a search WITH year returns 0 results, retry ONCE without year
            // (in case OpenSubtitles catalogs the title under year +/- 1).
            if (ranked.isEmpty() && searchedWithYear) {
                val fallbackResp = executeJsonRequest(
                    urlString = buildSearchEndpoint(includeYear = false),
                    method = "GET",
                    apiKey = apiKey,
                    bearerToken = null,
                    jsonBody = null
                )
                if (fallbackResp.exception == null && fallbackResp.statusCode in 200..299) {
                    ranked = parseAndRankResults(fallbackResp.body, cleanLang, parsedQuery)
                }
            }

            OnlineSubtitleOutcome.Success(
                OnlineSubtitleSearchResponse(
                    results = ranked,
                    movieHash = movieHash,
                    queryUsed = cleanedQuery
                )
            )
        } catch (e: Exception) {
            OnlineSubtitleOutcome.Error("Could not parse OpenSubtitles response: ${e.localizedMessage ?: "Invalid JSON"}")
        }
    }

    /**
     * Optional login for 20/day free account or VIP quota.
     * Caches JWT token, base_url, and allowed_downloads in NocturnePrefs.
     */
    suspend fun login(
        username: String,
        password: String,
        explicitApiKey: String? = null
    ): OnlineSubtitleOutcome<OpenSubtitlesLoginInfo> = withContext(Dispatchers.IO) {
        val apiKey = resolveEffectiveApiKey(explicitApiKey)
        if (apiKey.isEmpty()) {
            return@withContext OnlineSubtitleOutcome.Error(
                "Please enter and save your OpenSubtitles API key before signing in."
            )
        }
        val cleanUser = username.trim()
        if (cleanUser.isEmpty() || password.isEmpty()) {
            return@withContext OnlineSubtitleOutcome.Error("Enter both username and password.")
        }

        val payload = JSONObject()
            .put("username", cleanUser)
            .put("password", password)
            .toString()

        val httpResp = executeJsonRequest(
            urlString = "${resolveBaseUrl()}/login",
            method = "POST",
            apiKey = apiKey,
            bearerToken = null,
            jsonBody = payload
        )

        if (httpResp.exception != null) {
            return@withContext OnlineSubtitleOutcome.Error(mapNetworkException(httpResp.exception))
        }

        if (httpResp.statusCode !in 200..299) {
            return@withContext OnlineSubtitleOutcome.Error(
                message = mapHttpError(httpResp.statusCode, httpResp.body, isLogin = true),
                statusCode = httpResp.statusCode
            )
        }

        return@withContext try {
            val root = JSONObject(httpResp.body)
            val token = root.optString("token", "").trim()
            if (token.isEmpty()) {
                return@withContext OnlineSubtitleOutcome.Error("Login succeeded without a session token.")
            }
            val rawBaseUrl = root.optString("base_url", DEFAULT_API_HOST).trim()
            val normalizedHost = normalizeHost(rawBaseUrl)
            val userObj = root.optJSONObject("user")
            val allowed = userObj?.optInt("allowed_downloads", 20) ?: 20
            val level = userObj?.optString("level", "Sub leecher")?.trim().orEmpty()

            prefs.openSubtitlesUsername = cleanUser
            prefs.openSubtitlesPassword = password
            prefs.openSubtitlesJwtToken = token
            prefs.openSubtitlesBaseUrl = normalizedHost
            prefs.openSubtitlesAllowedDownloads = allowed
            prefs.openSubtitlesUserLevel = level

            OnlineSubtitleOutcome.Success(
                OpenSubtitlesLoginInfo(
                    token = token,
                    baseUrl = normalizedHost,
                    allowedDownloads = allowed,
                    userLevel = level,
                    username = cleanUser
                )
            )
        } catch (e: Exception) {
            OnlineSubtitleOutcome.Error("Login response error: ${e.localizedMessage ?: "Invalid JSON"}")
        }
    }

    fun signOut() {
        prefs.clearOpenSubtitlesSession()
    }

    /**
     * Requests a download link from OpenSubtitles REST API v1, silently re-authenticates once on 401
     * if saved credentials exist, downloads the subtitle file, and stores it cleanly inside
     * context.filesDir/online_subtitles/<sanitizedVideoKey>_<lang>_<fileId>.srt.
     */
    suspend fun downloadSubtitle(
        result: OnlineSubtitleResult,
        videoKey: String
    ): OnlineSubtitleOutcome<OnlineSubtitleDownloadResult> = withContext(Dispatchers.IO) {
        val apiKey = resolveEffectiveApiKey()
        if (apiKey.isEmpty()) {
            return@withContext OnlineSubtitleOutcome.Error(
                "No OpenSubtitles API key configured. Add a free key in Settings -> Subtitles."
            )
        }

        val payload = JSONObject().put("file_id", result.fileId).toString()
        var token = prefs.openSubtitlesJwtToken.takeIf { it.isNotBlank() }
        var host = normalizeHost(prefs.openSubtitlesBaseUrl)
        val useProxy = isUsingCustomProxyBaseUrl()

        fun buildDownloadEndpoint(activeHost: String): String =
            if (useProxy) "${resolveBaseUrl()}/download" else "https://$activeHost/api/v1/download"

        var linkResp = executeJsonRequest(
            urlString = buildDownloadEndpoint(host),
            method = "POST",
            apiKey = apiKey,
            bearerToken = token,
            jsonBody = payload
        )

        // Silently re-login once on 401 if account credentials are saved
        if (linkResp.exception == null &&
            linkResp.statusCode == 401 &&
            prefs.openSubtitlesUsername.isNotBlank() &&
            prefs.openSubtitlesPassword.isNotBlank()
        ) {
            val relogin = login(prefs.openSubtitlesUsername, prefs.openSubtitlesPassword, apiKey)
            if (relogin is OnlineSubtitleOutcome.Success) {
                token = relogin.data.token
                host = relogin.data.baseUrl
                linkResp = executeJsonRequest(
                    urlString = buildDownloadEndpoint(host),
                    method = "POST",
                    apiKey = apiKey,
                    bearerToken = token,
                    jsonBody = payload
                )
            }
        }

        if (linkResp.exception != null) {
            return@withContext OnlineSubtitleOutcome.Error(mapNetworkException(linkResp.exception))
        }

        if (linkResp.statusCode !in 200..299) {
            updateQuotaFromErrorBody(linkResp.body)
            return@withContext OnlineSubtitleOutcome.Error(
                message = mapHttpError(linkResp.statusCode, linkResp.body),
                statusCode = linkResp.statusCode
            )
        }

        val downloadLink: String
        val serverFileName: String
        val remaining: Int?
        val resetTimeUtc: String?
        try {
            val root = JSONObject(linkResp.body)
            downloadLink = root.optString("link", "").trim()
            serverFileName = root.optString("file_name", result.fileName).trim()
                .ifEmpty { result.fileName }
            remaining = if (root.has("remaining") && !root.isNull("remaining")) {
                root.optInt("remaining", -1).takeIf { it >= 0 }
            } else {
                null
            }
            resetTimeUtc = root.optString("reset_time_utc", "").trim().takeIf { it.isNotEmpty() }
                ?: root.optString("reset_time", "").trim().takeIf { it.isNotEmpty() }

            if (remaining != null) {
                prefs.openSubtitlesRemainingDownloads = remaining
            }
            if (resetTimeUtc != null) {
                prefs.openSubtitlesResetTimeUtc = resetTimeUtc
            }
            if (downloadLink.isEmpty()) {
                return@withContext OnlineSubtitleOutcome.Error("OpenSubtitles did not return a download link.")
            }
        } catch (e: Exception) {
            return@withContext OnlineSubtitleOutcome.Error(
                "Invalid download response: ${e.localizedMessage ?: "Parse error"}"
            )
        }

        val subtitleBytes = downloadBinaryFile(downloadLink)
            ?: return@withContext OnlineSubtitleOutcome.Error(
                "Failed to download subtitle file from server. Check your internet connection."
            )

        if (subtitleBytes.isEmpty()) {
            return@withContext OnlineSubtitleOutcome.Error("Downloaded subtitle file was empty.")
        }

        return@withContext try {
            val outDir = File(context.filesDir, "online_subtitles").apply { mkdirs() }
            val sanitizedVideoKey = sanitizeKey(videoKey)
            val sanitizedLang = sanitizeKey(result.language.ifBlank { "und" }).take(10)
            val outFile = File(outDir, "${sanitizedVideoKey}_${sanitizedLang}_${result.fileId}.srt")
            outFile.writeBytes(subtitleBytes)

            OnlineSubtitleOutcome.Success(
                OnlineSubtitleDownloadResult(
                    localFile = outFile,
                    localUri = Uri.fromFile(outFile),
                    fileName = serverFileName,
                    language = result.language,
                    remaining = remaining,
                    resetTimeUtc = resetTimeUtc
                )
            )
        } catch (e: Exception) {
            OnlineSubtitleOutcome.Error("Could not save subtitle locally: ${e.localizedMessage ?: "Storage error"}")
        }
    }

    private data class RawHttpResponse(
        val statusCode: Int,
        val body: String,
        val exception: Throwable? = null
    )

    /**
     * IPv4-first SSLSocketFactory that prefers IPv4 DNS records before IPv6 (avoids broken 5G/NAT64 paths),
     * preserves TLS SNI + hostname verification via createSocket(plainSocket, host, port, true),
     * enforces explicit connect/read/write socket timeouts, and operates cleanly over HTTP/1.1.
     */
    private class Ipv4FirstSslSocketFactory(
        private val delegate: SSLSocketFactory,
        private val connectTimeoutMs: Int,
        private val readTimeoutMs: Int
    ) : SSLSocketFactory() {
        override fun getDefaultCipherSuites(): Array<String> = delegate.defaultCipherSuites
        override fun getSupportedCipherSuites(): Array<String> = delegate.supportedCipherSuites

        private fun createIpv4FirstSocket(host: String, port: Int): Socket {
            val addresses = runCatching { InetAddress.getAllByName(host) }.getOrNull()
            val ipv4 = addresses?.firstOrNull { it is Inet4Address }
            if (ipv4 != null) {
                val rawSocket = Socket()
                try {
                    rawSocket.soTimeout = readTimeoutMs
                    rawSocket.connect(InetSocketAddress(ipv4, port), connectTimeoutMs)
                    val sslSocket = delegate.createSocket(rawSocket, host, port, true)
                    sslSocket.soTimeout = readTimeoutMs
                    return sslSocket
                } catch (t: Throwable) {
                    runCatching { rawSocket.close() }
                    throw t
                }
            }
            return delegate.createSocket(host, port).apply { soTimeout = readTimeoutMs }
        }

        override fun createSocket(s: Socket?, host: String?, port: Int, autoClose: Boolean): Socket {
            if (!host.isNullOrBlank() && s?.inetAddress !is Inet4Address) {
                val ipv4Socket = runCatching { createIpv4FirstSocket(host, port) }.getOrNull()
                if (ipv4Socket != null) {
                    if (autoClose) {
                        runCatching { s?.close() }
                    }
                    return ipv4Socket
                }
            }
            return delegate.createSocket(s, host, port, autoClose).apply { soTimeout = readTimeoutMs }
        }

        override fun createSocket(host: String, port: Int): Socket =
            createIpv4FirstSocket(host, port)

        override fun createSocket(host: String, port: Int, localHost: InetAddress?, localPort: Int): Socket =
            delegate.createSocket(host, port, localHost, localPort).apply { soTimeout = readTimeoutMs }

        override fun createSocket(host: InetAddress, port: Int): Socket =
            delegate.createSocket(host, port).apply { soTimeout = readTimeoutMs }

        override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress?, localPort: Int): Socket =
            delegate.createSocket(address, port, localAddress, localPort).apply { soTimeout = readTimeoutMs }
    }

    private val ipv4SslSocketFactory: SSLSocketFactory by lazy {
        Ipv4FirstSslSocketFactory(
            delegate = HttpsURLConnection.getDefaultSSLSocketFactory(),
            connectTimeoutMs = CONNECT_TIMEOUT_MS,
            readTimeoutMs = READ_TIMEOUT_MS
        )
    }

    private fun isRetryableConnectionReset(t: Throwable): Boolean {
        if (t is SocketException || t is SSLException || t is EOFException) return true
        val msg = (t.message ?: t.localizedMessage).orEmpty().lowercase(Locale.ROOT)
        return msg.contains("connection reset") ||
            msg.contains("reset by peer") ||
            msg.contains("econnreset") ||
            msg.contains("broken pipe") ||
            msg.contains("unexpected end of stream") ||
            msg.contains("closed")
    }

    private fun executeJsonRequest(
        urlString: String,
        method: String,
        apiKey: String,
        bearerToken: String?,
        jsonBody: String?
    ): RawHttpResponse {
        val firstAttempt = executeJsonRequestAttempt(
            urlString = urlString,
            method = method,
            apiKey = apiKey,
            bearerToken = bearerToken,
            jsonBody = jsonBody,
            forceFreshCloseConnection = false,
            preferIpv4First = false
        )
        if (firstAttempt.exception != null && isRetryableConnectionReset(firstAttempt.exception)) {
            // Single clean retry with a fresh non-pooled HTTP/1.1 connection ("Connection: close")
            // and IPv4-first DNS lookup to recover from mobile/5G connection resets.
            return executeJsonRequestAttempt(
                urlString = urlString,
                method = method,
                apiKey = apiKey,
                bearerToken = bearerToken,
                jsonBody = jsonBody,
                forceFreshCloseConnection = true,
                preferIpv4First = true
            )
        }
        return firstAttempt
    }

    private fun executeJsonRequestAttempt(
        urlString: String,
        method: String,
        apiKey: String,
        bearerToken: String?,
        jsonBody: String?,
        forceFreshCloseConnection: Boolean,
        preferIpv4First: Boolean
    ): RawHttpResponse {
        val cleanApiKey = sanitizeHeaderValue(apiKey)
        val cleanBearer = bearerToken?.let { sanitizeHeaderValue(it) }
        var currentUrl = urlString
        var activeMethod = method
        val initialHost = runCatching { URL(urlString).host.lowercase(Locale.ROOT) }.getOrDefault("")

        for (hop in 0..4) {
            var connection: HttpURLConnection? = null
            try {
                val parsedUrl = URL(currentUrl)
                connection = (parsedUrl.openConnection() as HttpURLConnection).apply {
                    if (this is HttpsURLConnection && preferIpv4First) {
                        sslSocketFactory = ipv4SslSocketFactory
                    }
                    requestMethod = activeMethod
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = if (activeMethod == "POST") maxOf(READ_TIMEOUT_MS, WRITE_TIMEOUT_MS) else READ_TIMEOUT_MS
                    // Handle redirects manually so Api-Key, User-Agent, and Accept headers are preserved cleanly
                    instanceFollowRedirects = false
                    useCaches = false
                    setRequestProperty("Api-Key", cleanApiKey)
                    setRequestProperty("User-Agent", USER_AGENT)
                    setRequestProperty("Accept", "application/json")
                    if (forceFreshCloseConnection) {
                        setRequestProperty("Connection", "close")
                    }
                    val targetHost = parsedUrl.host.lowercase(Locale.ROOT)
                    if (!cleanBearer.isNullOrBlank() &&
                        (targetHost == initialHost || targetHost.endsWith("opensubtitles.com"))
                    ) {
                        setRequestProperty("Authorization", "Bearer $cleanBearer")
                    }
                    if (activeMethod == "POST") {
                        setRequestProperty("Content-Type", "application/json")
                        doOutput = true
                    }
                }

                if (activeMethod == "POST" && jsonBody != null) {
                    connection.outputStream.use { os ->
                        os.write(jsonBody.toByteArray(StandardCharsets.UTF_8))
                        os.flush()
                    }
                }

                val code = connection.responseCode
                if (code in 301..308 && code != 304) {
                    val location = connection.getHeaderField("Location")?.trim()
                    if (!location.isNullOrEmpty()) {
                        currentUrl = URL(parsedUrl, location).toString()
                        if (code == 303 || ((code == 301 || code == 302) && activeMethod == "POST")) {
                            activeMethod = "GET"
                        }
                        continue
                    }
                }

                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val bodyText = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
                return RawHttpResponse(statusCode = code, body = bodyText)
            } catch (t: Throwable) {
                return RawHttpResponse(statusCode = -1, body = "", exception = t)
            } finally {
                connection?.disconnect()
            }
        }
        return RawHttpResponse(
            statusCode = -1,
            body = "",
            exception = IOException("Too many redirects while contacting OpenSubtitles.")
        )
    }

    private fun downloadBinaryFile(downloadUrl: String): ByteArray? {
        val first = downloadBinaryFileAttempt(downloadUrl, forceFreshClose = false, preferIpv4First = false)
        if (first != null) return first
        return downloadBinaryFileAttempt(downloadUrl, forceFreshClose = true, preferIpv4First = true)
    }

    private fun downloadBinaryFileAttempt(
        downloadUrl: String,
        forceFreshClose: Boolean,
        preferIpv4First: Boolean
    ): ByteArray? {
        var currentUrl = downloadUrl
        for (hop in 0..4) {
            var conn: HttpURLConnection? = null
            try {
                val parsedUrl = URL(currentUrl)
                conn = (parsedUrl.openConnection() as HttpURLConnection).apply {
                    if (this is HttpsURLConnection && preferIpv4First) {
                        sslSocketFactory = ipv4SslSocketFactory
                    }
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = false
                    useCaches = false
                    setRequestProperty("User-Agent", USER_AGENT)
                    setRequestProperty("Accept", "*/*")
                    if (forceFreshClose) {
                        setRequestProperty("Connection", "close")
                    }
                }
                val code = conn.responseCode
                if (code in 301..308 && code != 304) {
                    val loc = conn.getHeaderField("Location")?.trim()
                    if (!loc.isNullOrEmpty()) {
                        currentUrl = URL(parsedUrl, loc).toString()
                        continue
                    }
                }
                if (code !in 200..299) return null
                BufferedInputStream(conn.inputStream).use { bis ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val n = bis.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > MAX_SUBTITLE_DOWNLOAD_BYTES) break
                        out.write(buf, 0, n)
                    }
                    return out.toByteArray()
                }
            } catch (_: Throwable) {
                return null
            } finally {
                conn?.disconnect()
            }
        }
        return null
    }

    private fun normalizeHost(rawHost: String?): String {
        val cleaned = rawHost?.trim().orEmpty()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore('/')
            .trim()
        return cleaned.ifEmpty { DEFAULT_API_HOST }
    }

    private fun sanitizeKey(raw: String): String {
        val trimmed = raw.trim()
        val tail = trimmed.substringAfterLast('/').substringAfterLast('\\')
        val clean = tail.replaceIfRegex(NON_ALNUM_FILE_REGEX, "_").trim('_')
        val hashSuffix = (trimmed.hashCode().toUInt()).toString(16)
        return if (clean.isNotEmpty()) "${clean.take(28)}_$hashSuffix" else "vid_$hashSuffix"
    }

    private fun updateQuotaFromErrorBody(body: String) {
        runCatching {
            if (body.isBlank()) return
            val obj = JSONObject(body)
            if (obj.has("remaining") && !obj.isNull("remaining")) {
                val rem = obj.optInt("remaining", -1)
                if (rem >= 0) prefs.openSubtitlesRemainingDownloads = rem
            }
            val reset = obj.optString("reset_time_utc", "").trim()
                .ifEmpty { obj.optString("reset_time", "").trim() }
            if (reset.isNotEmpty()) {
                prefs.openSubtitlesResetTimeUtc = reset
            }
        }
    }

    private fun mapHttpError(statusCode: Int, body: String, isLogin: Boolean = false): String {
        val serverMsg = runCatching {
            val obj = JSONObject(body)
            obj.optString("message", "").trim()
        }.getOrDefault("")
        val resetInfo = runCatching {
            val obj = JSONObject(body)
            obj.optString("reset_time_utc", "").trim()
                .ifEmpty { obj.optString("reset_time", "").trim() }
        }.getOrDefault("")

        return when (statusCode) {
            401 -> if (isLogin) {
                serverMsg.ifEmpty { "Invalid OpenSubtitles username, password, or API key (401)." }
            } else {
                "Unauthorized (401): Check your API key or enable \"Allow anonymous downloads\" in your OpenSubtitles key settings (or sign in under Settings -> Subtitles)."
            }
            403 -> "Access denied (403). Please verify your OpenSubtitles API key."
            406 -> buildString {
                append("Download quota reached (406).")
                if (resetInfo.isNotEmpty()) {
                    append(" Quota resets at $resetInfo.")
                } else if (serverMsg.isNotEmpty()) {
                    append(" $serverMsg")
                }
            }
            429 -> "Rate limit reached (429). Please wait a moment and try again."
            in 500..599 -> "OpenSubtitles service is temporarily unavailable ($statusCode). Try again shortly."
            else -> serverMsg.ifEmpty { "OpenSubtitles request failed (HTTP $statusCode)." }
        }
    }

    private fun mapNetworkException(t: Throwable): String {
        if (isRetryableConnectionReset(t)) {
            return "Connection reset by network/ISP (some mobile ISPs block api.opensubtitles.com). Try Wi-Fi, Private DNS, or VPN."
        }
        return when (t) {
            is UnknownHostException -> "Offline: Unable to reach api.opensubtitles.com. Check your internet connection."
            is SocketTimeoutException -> "Request timed out while contacting OpenSubtitles. Please try again."
            is IOException -> "Network error: ${t.localizedMessage ?: "Check your internet connection."}"
            else -> "Unexpected error: ${t.localizedMessage ?: "Please try again."}"
        }
    }
}
