package com.example.ui.player

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.example.data.NetworkStreamResolver
import com.example.model.AspectRatioMode
import com.example.model.LoopMode
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs

/**
 * Spec 1C — Engine B: Chromeless Hardware-Accelerated `<video>` Surface Bridge (`OnyxChromelessWebVideoEngine`).
 *
 * Renders at `zIndex = 0f` behind Onyx's native Compose HUD (`zIndex = 10f`).
 * Uses a full-screen `#000000` hardware-accelerated `WebView` that strips all webpage chrome via CSS
 * (`* { visibility: hidden !important; background: #000 !important; }` and
 * `video { visibility: visible !important; position: fixed !important; inset: 0 !important; width: 100vw !important; height: 100vh !important; object-fit: contain !important; z-index: 2147483647 !important; }`)
 * and connects a bi-directional `@JavascriptInterface` (`OnyxVideoBridge`) syncing `video.currentTime`,
 * `video.duration`, `video.paused`, `video.play()`, `video.pause()`, `video.playbackRate`, `video.muted`,
 * `video.loop`, and `video.style.objectFit` every `30ms` with Onyx's native HUD controls.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OnyxChromelessWebVideoEngine(
    webUrl: String,
    isPlayingDesired: Boolean,
    desiredPositionMs: Long,
    seekRequestGeneration: Long,
    playbackSpeed: Float,
    isMuted: Boolean,
    loopMode: LoopMode,
    aspectRatioMode: AspectRatioMode,
    videoZoomScale: Float,
    videoPanOffsetX: Float,
    videoPanOffsetY: Float,
    videoRotationDegrees: Float,
    isMirrorHorizontal: Boolean,
    onVideoDimensionsChanged: (Int, Int) -> Unit,
    onBridgeStateSynced: (positionMs: Long, durationMs: Long, isPlaying: Boolean) -> Unit,
    onVideoEnded: () -> Unit,
    onWebViewCreated: (WebView) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var lastAppliedSeekGen by remember { mutableLongStateOf(0L) }
    var bridgeReady by remember { mutableStateOf(false) }

    val targetLoadUrl = remember(webUrl) {
        buildOptimalEmbedUrl(webUrl)
    }

    val cssObjectFit = remember(aspectRatioMode) {
        when (aspectRatioMode) {
            AspectRatioMode.STRETCH -> "fill"
            AspectRatioMode.FILL_CROP -> "cover"
            AspectRatioMode.ORIGINAL_100 -> "none"
            else -> "contain"
        }
    }

    val cssAspectRatio = remember(aspectRatioMode) {
        when (aspectRatioMode) {
            AspectRatioMode.RATIO_16_9 -> "16 / 9"
            AspectRatioMode.RATIO_4_3 -> "4 / 3"
            AspectRatioMode.RATIO_21_9 -> "21 / 9"
            AspectRatioMode.RATIO_18_9 -> "18 / 9"
            AspectRatioMode.RATIO_1_1 -> "1 / 1"
            else -> "auto"
        }
    }

    // Apply explicit user seek requests immediately to the underlying HTML5 <video> element
    LaunchedEffect(seekRequestGeneration) {
        if (seekRequestGeneration != lastAppliedSeekGen && seekRequestGeneration > 0L) {
            lastAppliedSeekGen = seekRequestGeneration
            val sec = (desiredPositionMs.coerceAtLeast(0L)).toDouble() / 1000.0
            webViewRef?.evaluateJavascript(
                "window.__onyxSeekTo && window.__onyxSeekTo($sec);",
                null
            )
        }
    }

    // 30ms bi-directional synchronization loop between Onyx native HUD and HTML5 <video>
    LaunchedEffect(
        webViewRef,
        isPlayingDesired,
        playbackSpeed,
        isMuted,
        loopMode,
        cssObjectFit,
        cssAspectRatio,
        videoZoomScale,
        videoPanOffsetX,
        videoPanOffsetY,
        videoRotationDegrees,
        isMirrorHorizontal
    ) {
        val wv = webViewRef ?: return@LaunchedEffect
        while (true) {
            val effectiveMuted = isMuted || playbackSpeed < 0.25f
            val shouldLoop = loopMode == LoopMode.LOOP_ONE
            val scaleX = (if (isMirrorHorizontal) -1f else 1f) * videoZoomScale
            val scaleY = videoZoomScale
            val syncScript = """
                (function() {
                    if (window.__onyxSyncControlState) {
                        window.__onyxSyncControlState(
                            $isPlayingDesired,
                            ${playbackSpeed.coerceIn(0.1f, 5.0f)},
                            $effectiveMuted,
                            $shouldLoop,
                            '$cssObjectFit',
                            '$cssAspectRatio',
                            $scaleX,
                            $scaleY,
                            $videoPanOffsetX,
                            $videoPanOffsetY,
                            $videoRotationDegrees
                        );
                    }
                })();
            """.trimIndent()
            wv.evaluateJavascript(syncScript, null)
            delay(30L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                webViewRef?.stopLoading()
                webViewRef?.loadUrl("about:blank")
                webViewRef?.destroy()
            } catch (_: Throwable) {
            }
            webViewRef = null
        }
    }

    AndroidView(
        modifier = modifier
            .fillMaxSize()
            .zIndex(0f)
            .background(ComposeColor.Black),
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(Color.BLACK)
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                // Let Onyx's native Compose CrossScreenGestureLayer handle all touch physics
                isClickable = false
                isFocusable = false
                setOnTouchListener { _, _ -> false }

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    databaseEnabled = true
                    loadsImagesAutomatically = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    cacheMode = WebSettings.LOAD_DEFAULT
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    userAgentString = NetworkStreamResolver.MOBILE_SAFARI_USER_AGENT
                }

                try {
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                } catch (_: Throwable) {
                }

                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onVideoMetrics(
                            currentTimeSec: Double,
                            durationSec: Double,
                            paused: Boolean,
                            videoWidth: Int,
                            videoHeight: Int,
                            ended: Boolean
                        ) {
                            val posMs = (currentTimeSec * 1000.0).toLong().coerceAtLeast(0L)
                            val durMs = if (durationSec.isFinite() && durationSec > 0.0) {
                                (durationSec * 1000.0).toLong()
                            } else {
                                0L
                            }
                            if (videoWidth > 0 && videoHeight > 0) {
                                onVideoDimensionsChanged(videoWidth, videoHeight)
                            }
                            onBridgeStateSynced(posMs, durMs, !paused)
                            if (ended && loopMode != LoopMode.LOOP_ONE) {
                                onVideoEnded()
                            }
                            bridgeReady = true
                        }
                    },
                    "OnyxVideoBridge"
                )

                webChromeClient = object : WebChromeClient() {}

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val reqUrl = request?.url?.toString().orEmpty()
                        if (reqUrl.startsWith("http://") || reqUrl.startsWith("https://")) {
                            return false
                        }
                        // Block intent:// or custom app schemes from leaving Onyx
                        return true
                    }

                    override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        view?.evaluateJavascript(ONYX_CHROMELESS_INJECTION_SCRIPT, null)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        view?.evaluateJavascript(ONYX_CHROMELESS_INJECTION_SCRIPT, null)
                    }
                }

                webViewRef = this
                onWebViewCreated(this)

                val headers = mapOf(
                    "Referer" to "https://www.youtube.com/"
                )
                loadUrl(targetLoadUrl, headers)
            }
        },
        update = { view ->
            if (view.url != targetLoadUrl && targetLoadUrl.isNotBlank() && view.tag != targetLoadUrl) {
                view.tag = targetLoadUrl
                view.loadUrl(targetLoadUrl, mapOf("Referer" to "https://www.youtube.com/"))
            }
        }
    )
}

private fun buildOptimalEmbedUrl(rawUrl: String): String {
    val trimmed = rawUrl.trim()
    val ytId = NetworkStreamResolver.extractYoutubeVideoId(trimmed)
    if (ytId != null) {
        return "https://m.youtube.com/watch?v=$ytId&autoplay=1&playsinline=1"
    }
    val igCode = NetworkStreamResolver.extractInstagramShortcode(trimmed)
    if (igCode != null) {
        return "https://www.instagram.com/p/$igCode/embed/captioned/"
    }
    return trimmed
}

private val ONYX_CHROMELESS_INJECTION_SCRIPT = """
(function() {
    if (window.__onyxChromelessInstalled) return;
    window.__onyxChromelessInstalled = true;
    window.__onyxDesiredPlay = true;
    window.__onyxUserPaused = false;

    var styleId = '__onyx_chromeless_css';
    if (!document.getElementById(styleId)) {
        var style = document.createElement('style');
        style.id = styleId;
        style.innerHTML =
            '* { visibility: hidden !important; background: #000 !important; border: none !important; box-shadow: none !important; } ' +
            'html, body { margin: 0 !important; padding: 0 !important; width: 100vw !important; height: 100vh !important; overflow: hidden !important; background: #000 !important; } ' +
            'video { visibility: visible !important; position: fixed !important; inset: 0 !important; width: 100vw !important; height: 100vh !important; max-width: 100vw !important; max-height: 100vh !important; object-fit: contain !important; z-index: 2147483647 !important; background: #000 !important; margin: auto !important; pointer-events: none !important; }';
        (document.head || document.documentElement).appendChild(style);
    }

    function findPrimaryVideo() {
        var videos = document.querySelectorAll('video');
        if (!videos || videos.length === 0) return null;
        var best = videos[0];
        for (var i = 0; i < videos.length; i++) {
            var v = videos[i];
            if (v.readyState > 0 || v.currentSrc) {
                best = v;
                break;
            }
        }
        return best;
    }

    // Automatically trigger play on Instagram/YouTube overlay buttons if video hasn't started
    function autoTriggerEmbeddedPlay() {
        var v = findPrimaryVideo();
        if (!v) {
            var playBtn = document.querySelector('.EmbedVideo, .WatchOnInstagram, button[aria-label*="Play"], .ytp-large-play-button');
            if (playBtn) {
                try { playBtn.click(); } catch(e) {}
            }
            return;
        }
        v.setAttribute('playsinline', 'true');
        v.setAttribute('webkit-playsinline', 'true');
    }

    window.__onyxSeekTo = function(targetSec) {
        var v = findPrimaryVideo();
        if (v && isFinite(targetSec)) {
            try { v.currentTime = Math.max(0, targetSec); } catch(e) {}
        }
    };

    window.__onyxSyncControlState = function(
        shouldPlay,
        speed,
        muted,
        loop,
        objectFit,
        aspectRatio,
        scaleX,
        scaleY,
        panX,
        panY,
        rotDeg
    ) {
        autoTriggerEmbeddedPlay();
        var v = findPrimaryVideo();
        if (!v) return;

        if (v.style.objectFit !== objectFit) {
            v.style.setProperty('object-fit', objectFit, 'important');
        }
        if (aspectRatio && aspectRatio !== 'auto') {
            v.style.setProperty('aspect-ratio', aspectRatio, 'important');
        } else {
            v.style.removeProperty('aspect-ratio');
        }
        var transformStr = 'translate(' + panX + 'px, ' + panY + 'px) scale(' + scaleX + ', ' + scaleY + ') rotate(' + rotDeg + 'deg)';
        if (v.style.transform !== transformStr) {
            v.style.setProperty('transform', transformStr, 'important');
        }

        if (v.loop !== !!loop) {
            v.loop = !!loop;
        }
        if (v.muted !== !!muted) {
            v.muted = !!muted;
        }
        if (Math.abs((v.playbackRate || 1) - speed) > 0.02) {
            try { v.playbackRate = speed; } catch(e) {}
        }

        if (shouldPlay && v.paused && !v.ended) {
            var playPromise = v.play();
            if (playPromise && playPromise.catch) {
                playPromise.catch(function() {
                    // If unmuted autoplay is blocked on first frame, start muted then unmute
                    v.muted = true;
                    v.play().then(function() {
                        if (!muted) v.muted = false;
                    }).catch(function(){});
                });
            }
        } else if (!shouldPlay && !v.paused) {
            try { v.pause(); } catch(e) {}
        }

        if (window.OnyxVideoBridge && window.OnyxVideoBridge.onVideoMetrics) {
            window.OnyxVideoBridge.onVideoMetrics(
                v.currentTime || 0,
                v.duration || 0,
                !!v.paused,
                v.videoWidth || 1920,
                v.videoHeight || 1080,
                !!v.ended
            );
        }
    };

    setInterval(function() {
        var v = findPrimaryVideo();
        if (v && window.OnyxVideoBridge && window.OnyxVideoBridge.onVideoMetrics) {
            window.OnyxVideoBridge.onVideoMetrics(
                v.currentTime || 0,
                v.duration || 0,
                !!v.paused,
                v.videoWidth || 1920,
                v.videoHeight || 1080,
                !!v.ended
            );
        }
    }, 30);
})();
""".trimIndent()
