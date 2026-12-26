package com.example.data

/**
 * Point 1: Direct-Stream Network Resolver (`.mp4`, `.m3u8`, `.mkv`, `.webm`, `.ts`, `.mpd`).
 * Rejects webpage links (`youtube.com`, `youtu.be`, `instagram.com`) and plays direct media stream URLs immediately in ExoPlayer.
 */
object NetworkStreamResolver {

    const val DEFAULT_STREAM_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36"

    const val UNSUPPORTED_WEBPAGE_TOAST =
        "Direct media stream URLs only (.mp4, .m3u8, .mkv). Webpage links are not supported."

    private val DIRECT_MEDIA_EXTENSIONS = listOf(
        ".mp4", ".m3u8", ".mkv", ".webm", ".ts", ".mpd", ".mov", ".m4v", ".avi"
    )

    fun isUnsupportedWebpageUrl(url: String): Boolean {
        val lower = url.trim().lowercase(java.util.Locale.ROOT)
        return lower.contains("youtube.com") ||
            lower.contains("youtu.be") ||
            lower.contains("instagram.com") ||
            lower.contains("instagr.am")
    }

    fun isDirectPlayableMediaUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isBlank() || isUnsupportedWebpageUrl(trimmed)) return false
        val pathOnly = trimmed.substringBefore('?').substringBefore('#').lowercase(java.util.Locale.ROOT)
        if (DIRECT_MEDIA_EXTENSIONS.any { pathOnly.endsWith(it) }) {
            return true
        }
        val lower = trimmed.lowercase(java.util.Locale.ROOT)
        return lower.startsWith("http://") ||
            lower.startsWith("https://") ||
            lower.startsWith("rtsp://") ||
            lower.startsWith("content://") ||
            lower.startsWith("file://")
    }
}
