package com.example.data

import android.content.Context
import com.example.model.DecoderMode
import com.example.model.ResolvedStreamMetadata

/**
 * Delegates all Network Stream operations to [OnyxStreamEngine].
 */
object NetworkStreamResolver {

    const val DEFAULT_STREAM_USER_AGENT = OnyxStreamEngine.MOBILE_CHROME_USER_AGENT

    suspend fun ensureReady(context: Context): Boolean = OnyxStreamEngine.ensureReady(context)

    fun extractYoutubeVideoId(url: String): String? = OnyxStreamEngine.extractYoutubeVideoId(url)

    fun extractInstagramShortcode(url: String): String? = OnyxStreamEngine.extractInstagramShortcode(url)

    fun isDirectPlayableMediaUrl(url: String): Boolean = OnyxStreamEngine.isDirectPlayableMediaUrl(url)

    fun isMultiQualityCandidate(url: String): Boolean = OnyxStreamEngine.isMultiQualityCandidate(url)

    suspend fun resolveStream(
        rawUrl: String,
        customTitle: String = "",
        overrideDecoder: DecoderMode? = null,
        context: Context? = null
    ): ResolvedStreamMetadata = OnyxStreamEngine.resolveStream(
        rawUrl = rawUrl,
        customTitle = customTitle,
        overrideDecoder = overrideDecoder,
        context = context
    )
}
