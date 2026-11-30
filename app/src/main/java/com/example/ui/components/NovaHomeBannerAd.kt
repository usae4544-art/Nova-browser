package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.SystemClock
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.roundToInt

object NovaHomeAdConfig {
    const val ADSTERRA_SITE_ID = "32581614"
    const val ADSTERRA_UNIT_KEY = "c57f7c3f38a024383985138b047e4a9c"
    const val ADSTERRA_SCRIPT_URL = "https://bicea.org/22/c57f7c3f38a024383985138b047e4a9c"
    const val ADSTERRA_BASE_URL = "https://bicea.org/"
    const val RETRY_COOLDOWN_MS = 60_000L

    fun shouldShowBanner(isIncognito: Boolean, isDismissed: Boolean, isReady: Boolean): Boolean =
        !isIncognito && !isDismissed && isReady

    fun isAllowedAdClick(url: String?, hasGesture: Boolean): Boolean {
        if (!hasGesture || url.isNullOrBlank()) return false
        return url.startsWith("http://", ignoreCase = true) ||
            url.startsWith("https://", ignoreCase = true)
    }

    fun buildBannerHtml(): String = """
        <!DOCTYPE html>
        <html>
        <head>
        <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0,user-scalable=no"/>
        <style>
          html, body {
            margin: 0;
            padding: 0;
            width: 100%;
            height: 50px;
            background: transparent;
            display: flex;
            align-items: center;
            justify-content: center;
            overflow: hidden;
          }
          iframe { max-width: 100%; border: 0; }
        </style>
        </head>
        <body>
        <script>
          atOptions = {
            'key' : '$ADSTERRA_UNIT_KEY',
            'format' : 'iframe',
            'height' : 50,
            'width' : 320,
            'params' : {}
          };
        </script>
        <script data-cfasync="false" src="$ADSTERRA_SCRIPT_URL"></script>
        </body>
        </html>
    """.trimIndent()
}

@Stable
class NovaHomeAdController {
    private var webView: WebView? = null
    private var loadedOnce = false
    private var isDestroyed = false
    private var lastAttemptElapsedMs = 0L
    private var onAdClickCallback: (String) -> Unit = {}

    var isReady by mutableStateOf(false)
        private set

    private var hasLoadError by mutableStateOf(false)

    fun updateOnAdClick(callback: (String) -> Unit) {
        onAdClickCallback = callback
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreateWebView(context: Context, onAdClick: (String) -> Unit): WebView {
        onAdClickCallback = onAdClick
        webView?.let { existing ->
            (existing.parent as? ViewGroup)?.removeView(existing)
            runCatching { existing.onResume() }
            return existing
        }

        isDestroyed = false
        val created = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(AndroidColor.TRANSPARENT)
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                useWideViewPort = true
                loadWithOverviewMode = true
                setSupportZoom(false)
                builtInZoomControls = false
                displayZoomControls = false
                setSupportMultipleWindows(false)
                javaScriptCanOpenWindowsAutomatically = false
                allowFileAccess = false
                allowContentAccess = false
                @Suppress("DEPRECATION")
                allowFileAccessFromFileURLs = false
                @Suppress("DEPRECATION")
                allowUniversalAccessFromFileURLs = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    safeBrowsingEnabled = true
                }
            }
            runCatching {
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            }
            webChromeClient = object : WebChromeClient() {
                override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: android.os.Message?
                ): Boolean = false

                override fun onJsAlert(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                    result?.cancel()
                    return true
                }

                override fun onJsConfirm(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                    result?.cancel()
                    return true
                }

                override fun onJsPrompt(
                    view: WebView?,
                    url: String?,
                    message: String?,
                    defaultValue: String?,
                    result: JsPromptResult?
                ): Boolean {
                    result?.cancel()
                    return true
                }
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val targetUrl = request?.url?.toString()
                    val gesture = request?.hasGesture() == true
                    if (gesture) {
                        if (NovaHomeAdConfig.isAllowedAdClick(targetUrl, hasGesture = true)) {
                            onAdClickCallback(targetUrl!!)
                        }
                        return true
                    }
                    // Allow internal iframe creative subframes, block unrequested main-frame redirects
                    return request?.isForMainFrame != false
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true ||
                        request?.url?.host?.contains("bicea.org", ignoreCase = true) == true
                    ) {
                        hasLoadError = true
                        isReady = false
                    }
                }

                override fun onReceivedHttpError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    errorResponse: WebResourceResponse?
                ) {
                    val code = errorResponse?.statusCode ?: 0
                    if (code >= 400 && (request?.isForMainFrame == true ||
                            request?.url?.host?.contains("bicea.org", ignoreCase = true) == true)
                    ) {
                        hasLoadError = true
                        isReady = false
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    if (view != null && !hasLoadError && !isDestroyed) {
                        verifyAdContentRendered(view, retriesLeft = 3)
                    }
                }
            }
        }
        webView = created
        ensureLoadedIfNeeded()
        return created
    }

    private fun verifyAdContentRendered(view: WebView, retriesLeft: Int) {
        if (isDestroyed || hasLoadError || webView !== view) return
        val delayMs = when (retriesLeft) {
            3 -> 350L
            2 -> 800L
            else -> 1500L
        }
        view.postDelayed({
            if (isDestroyed || hasLoadError || webView !== view) return@postDelayed
            runCatching {
                view.evaluateJavascript(
                    "(function(){var b=document.body;return !!(b&&(b.querySelector('iframe,img,a,ins')||b.innerText.trim().length>0));})()"
                ) { raw ->
                    if (isDestroyed || hasLoadError) return@evaluateJavascript
                    if (raw == "true") {
                        isReady = true
                    } else if (retriesLeft > 1) {
                        verifyAdContentRendered(view, retriesLeft - 1)
                    }
                }
            }
        }, delayMs)
    }

    fun ensureLoadedIfNeeded() {
        val wv = webView ?: return
        if (isDestroyed) return
        if (loadedOnce && !hasLoadError) return
        val now = SystemClock.elapsedRealtime()
        if (loadedOnce && hasLoadError && (now - lastAttemptElapsedMs) < NovaHomeAdConfig.RETRY_COOLDOWN_MS) {
            return
        }
        loadedOnce = true
        hasLoadError = false
        lastAttemptElapsedMs = now
        wv.loadDataWithBaseURL(
            NovaHomeAdConfig.ADSTERRA_BASE_URL,
            NovaHomeAdConfig.buildBannerHtml(),
            "text/html",
            "utf-8",
            null
        )
    }

    fun onPause() {
        runCatching { webView?.onPause() }
    }

    fun onResume() {
        runCatching { webView?.onResume() }
    }

    fun destroy() {
        isDestroyed = true
        isReady = false
        loadedOnce = false
        val wv = webView
        webView = null
        if (wv != null) {
            runCatching {
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.stopLoading()
                wv.onPause()
                wv.removeAllViews()
                wv.destroy()
            }
        }
    }
}

@Composable
fun NovaHomeSponsoredBanner(
    controller: NovaHomeAdController,
    isIncognito: Boolean,
    isDismissed: Boolean,
    onDismiss: () -> Unit,
    onAdClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(isIncognito) {
        if (isIncognito) {
            controller.onPause()
        }
    }
    LaunchedEffect(isDismissed) {
        if (isDismissed) {
            controller.destroy()
        }
    }

    // Never render or load ads in Incognito or after user dismissal
    if (isIncognito || isDismissed) return

    val currentOnAdClick by rememberUpdatedState(onAdClick)
    val shouldReveal = NovaHomeAdConfig.shouldShowBanner(
        isIncognito = false,
        isDismissed = false,
        isReady = controller.isReady
    )
    val revealProgress by animateFloatAsState(
        targetValue = if (shouldReveal) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "home_ad_banner_reveal"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val animatedHeight = (placeable.height * revealProgress).roundToInt().coerceAtLeast(0)
                layout(placeable.width, animatedHeight) {
                    placeable.placeRelative(0, 0)
                }
            }
            .graphicsLayer {
                alpha = revealProgress
                val s = 0.96f + 0.04f * revealProgress
                scaleX = s
                scaleY = s
            }
            .testTag("home_ad_banner_container")
    ) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = "Sponsored",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(22.dp)
                            .testTag("home_ad_dismiss_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Hide ad",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                AndroidView(
                    factory = { ctx ->
                        controller.getOrCreateWebView(ctx) { url ->
                            currentOnAdClick(url)
                        }
                    },
                    update = {
                        controller.updateOnAdClick { url ->
                            currentOnAdClick(url)
                        }
                        controller.ensureLoadedIfNeeded()
                    },
                    onRelease = { wv ->
                        runCatching { wv.onPause() }
                        (wv.parent as? ViewGroup)?.removeView(wv)
                    },
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            }
        }
    }
}
