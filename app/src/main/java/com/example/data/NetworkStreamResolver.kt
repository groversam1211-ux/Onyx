package com.example.data

import android.content.Context
import com.example.model.DecoderMode
import com.example.model.ResolvedStreamMetadata
import kotlinx.coroutines.flow.StateFlow

/**
 * Delegates all Network Stream operations to [OnyxYtDlpEngine].
 */
object NetworkStreamResolver {

    const val DEFAULT_STREAM_USER_AGENT = OnyxYtDlpEngine.DEFAULT_ANDROID_CHROME_UA

    val statusText: StateFlow<String>
        get() = OnyxYtDlpEngine.statusText

    fun extractYoutubeVideoId(url: String): String? = OnyxYtDlpEngine.extractYoutubeVideoId(url)

    fun extractInstagramShortcode(url: String): String? = OnyxYtDlpEngine.extractInstagramShortcode(url)

    fun isDirectPlayableMediaUrl(url: String): Boolean = OnyxYtDlpEngine.isDirectPlayableMediaUrl(url)

    fun isMultiQualityCandidate(url: String): Boolean = OnyxYtDlpEngine.isMultiQualityCandidate(url)

    suspend fun resolveStream(
        rawUrl: String,
        customTitle: String = "",
        overrideDecoder: DecoderMode? = null,
        context: Context? = null,
        onStatus: (String) -> Unit = {}
    ): ResolvedStreamMetadata = OnyxYtDlpEngine.resolveStream(
        rawUrl = rawUrl,
        customTitle = customTitle,
        overrideDecoder = overrideDecoder,
        context = context,
        onStatus = onStatus
    )
}
