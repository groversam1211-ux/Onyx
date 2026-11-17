package com.example.data

import android.content.Context
import com.example.model.DecoderMode
import com.example.model.ResolvedStreamMetadata

/**
 * Delegates all Network Stream operations to [OnyxNetworkResolver].
 */
object NetworkStreamResolver {

    const val DEFAULT_STREAM_USER_AGENT = OnyxNetworkResolver.DESKTOP_USER_AGENT

    fun extractYoutubeVideoId(url: String): String? = OnyxNetworkResolver.extractYoutubeVideoId(url)

    fun extractInstagramShortcode(url: String): String? = OnyxNetworkResolver.extractInstagramShortcode(url)

    fun isDirectPlayableMediaUrl(url: String): Boolean = OnyxNetworkResolver.isDirectPlayableMediaUrl(url)

    fun isMultiQualityCandidate(url: String): Boolean = OnyxNetworkResolver.isMultiQualityCandidate(url)

    suspend fun resolveStreamUrl(rawUrl: String, context: Context? = null): String? =
        OnyxNetworkResolver.resolveStreamUrl(rawUrl = rawUrl, context = context)

    suspend fun resolveStream(
        rawUrl: String,
        customTitle: String = "",
        overrideDecoder: DecoderMode? = null,
        context: Context? = null
    ): ResolvedStreamMetadata = OnyxNetworkResolver.resolveStream(
        rawUrl = rawUrl,
        customTitle = customTitle,
        overrideDecoder = overrideDecoder,
        context = context
    )
}
