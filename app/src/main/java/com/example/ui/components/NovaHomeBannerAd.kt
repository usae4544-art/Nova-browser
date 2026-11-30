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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.ui.theme.LocalNovaGlassColors
import kotlin.math.roundToInt

enum class NovaAdSlot {
    BANNER_320X50,
    NATIVE_DISCOVER
}

object NovaHomeAdConfig {
    const val AD_FREE_SECRET_CODE = "shivansh10120"

    const val ADSTERRA_SITE_ID = "32581614"
    const val ADSTERRA_UNIT_KEY = "c57f7c3f38a024383985138b047e4a9c"
    const val ADSTERRA_SCRIPT_URL = "https://bicea.org/22/c57f7c3f38a024383985138b047e4a9c"
    const val ADSTERRA_BASE_URL = "https://bicea.org/"

    const val ADSTERRA_WIDGET_ID = "30376927"
    const val ADSTERRA_WIDGET_SCRIPT_URL = "https://bicea.org/14/cfb192c8306ba8195ea64e8f201ea782"

    const val ADSTERRA_SMARTLINK_ID = "30376928"
    const val ADSTERRA_SMARTLINK_URL = "https://arwf.org/4/a819d50594ca2271376e8a6f650047a7"

    const val ADSTERRA_NATIVE_ID = "30376926"
    const val ADSTERRA_NATIVE_CONTAINER_ID = "container-e1b1c25af8556fb78699ba1057a74b84"
    const val ADSTERRA_NATIVE_SCRIPT_URL = "https://bicea.org/21/e1b1c25af8556fb78699ba1057a74b84"

    const val ADSTERRA_SESSION_SCRIPT_ID = "30377858"
    const val ADSTERRA_SESSION_SCRIPT_URL = "https://afders.org/1/05f691b46c919d53791f06bdad7db889"

    const val RETRY_COOLDOWN_MS = 60_000L

    fun isAdFreeUnlockQuery(rawQuery: String): Boolean =
        rawQuery.trim().equals(AD_FREE_SECRET_CODE, ignoreCase = true)

    fun shouldShowBanner(
        isIncognito: Boolean,
        isDismissed: Boolean,
        isReady: Boolean,
        adsDisabledForever: Boolean = false
    ): Boolean = !isIncognito && !adsDisabledForever && !isDismissed && isReady

    fun shouldShowPartnerHub(
        isIncognito: Boolean,
        isDismissed: Boolean,
        adsDisabledForever: Boolean = false
    ): Boolean = !isIncognito && !adsDisabledForever && !isDismissed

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

    fun buildNativeDiscoverHtml(includeSessionScript: Boolean = false): String {
        val sessionTag = if (includeSessionScript) {
            """<script data-cfasync="false" src="$ADSTERRA_SESSION_SCRIPT_URL"></script>"""
        } else {
            ""
        }
        return """
            <!DOCTYPE html>
            <html>
            <head>
            <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0,user-scalable=no"/>
            <style>
              html, body {
                margin: 0;
                padding: 0;
                width: 100%;
                background: transparent;
                overflow-x: hidden;
                font-family: sans-serif;
              }
              #$ADSTERRA_NATIVE_CONTAINER_ID {
                width: 100%;
                min-height: 1px;
              }
              iframe, img { max-width: 100%; border: 0; border-radius: 10px; }
            </style>
            </head>
            <body>
            <script async fetchpriority="high" data-cfasync="false" src="$ADSTERRA_NATIVE_SCRIPT_URL"></script>
            <div id="$ADSTERRA_NATIVE_CONTAINER_ID"></div>
            <script data-cfasync="false" src="$ADSTERRA_WIDGET_SCRIPT_URL"></script>
            $sessionTag
            </body>
            </html>
        """.trimIndent()
    }
}

@Stable
class NovaHomeAdController(
    private val slot: NovaAdSlot = NovaAdSlot.BANNER_320X50
) {
    private var webView: WebView? = null
    private var loadedOnce = false
    private var sessionScriptLoadedOnce = false
    private var isDestroyed = false
    private var lastAttemptElapsedMs = 0L
    private var onAdClickCallback: (String) -> Unit = {}

    var isReady by mutableStateOf(false)
        private set

    var contentHeightDp by mutableIntStateOf(if (slot == NovaAdSlot.BANNER_320X50) 50 else 120)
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
                    // Allow iframe creatives inside slot; block unsolicited main-frame redirects
                    return request?.isForMainFrame != false
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    val host = request?.url?.host.orEmpty()
                    if (request?.isForMainFrame == true ||
                        host.contains("bicea.org", ignoreCase = true)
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
                    val host = request?.url?.host.orEmpty()
                    if (code >= 400 && (request?.isForMainFrame == true ||
                            host.contains("bicea.org", ignoreCase = true))
                    ) {
                        hasLoadError = true
                        isReady = false
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    if (view != null && !hasLoadError && !isDestroyed) {
                        verifyAdContentRendered(view, retriesLeft = 4)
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
            4 -> 350L
            3 -> 750L
            2 -> 1350L
            else -> 2200L
        }
        val checkScript = if (slot == NovaAdSlot.BANNER_320X50) {
            "(function(){var b=document.body;var ok=!!(b&&(b.querySelector('iframe,img,a,ins')||b.innerText.trim().length>0));return ok?'50':'0';})()"
        } else {
            "(function(){var c=document.getElementById('${NovaHomeAdConfig.ADSTERRA_NATIVE_CONTAINER_ID}');var b=document.body;var has=(c&&c.children.length>0)||(b&&b.querySelector('iframe,img,a,ins'));if(!has)return '0';var h=Math.max(c?c.scrollHeight:0,b?b.scrollHeight:0);return String(Math.min(Math.max(h,96),220));})()"
        }
        view.postDelayed({
            if (isDestroyed || hasLoadError || webView !== view) return@postDelayed
            runCatching {
                view.evaluateJavascript(checkScript) { raw ->
                    if (isDestroyed || hasLoadError) return@evaluateJavascript
                    val measured = raw?.trim('"', ' ')?.toIntOrNull() ?: 0
                    if (measured > 0) {
                        if (slot == NovaAdSlot.NATIVE_DISCOVER) {
                            contentHeightDp = measured.coerceIn(96, 220)
                        }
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

        val html = when (slot) {
            NovaAdSlot.BANNER_320X50 -> NovaHomeAdConfig.buildBannerHtml()
            NovaAdSlot.NATIVE_DISCOVER -> {
                val includeOnce = !sessionScriptLoadedOnce
                sessionScriptLoadedOnce = true
                NovaHomeAdConfig.buildNativeDiscoverHtml(includeSessionScript = includeOnce)
            }
        }
        wv.loadDataWithBaseURL(
            NovaHomeAdConfig.ADSTERRA_BASE_URL,
            html,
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
    adsDisabledForever: Boolean = false,
    onDismiss: () -> Unit,
    onAdClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val blockedByPolicy = isIncognito || adsDisabledForever
    LaunchedEffect(blockedByPolicy) {
        if (blockedByPolicy) {
            if (adsDisabledForever) controller.destroy() else controller.onPause()
        }
    }
    LaunchedEffect(isDismissed) {
        if (isDismissed) controller.destroy()
    }

    if (blockedByPolicy || isDismissed) return

    val currentOnAdClick by rememberUpdatedState(onAdClick)
    val shouldReveal = NovaHomeAdConfig.shouldShowBanner(
        isIncognito = false,
        isDismissed = false,
        isReady = controller.isReady,
        adsDisabledForever = false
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
                AdCardHeader(
                    label = "Sponsored",
                    onDismiss = onDismiss,
                    dismissTag = "home_ad_dismiss_button"
                )
                Spacer(modifier = Modifier.height(4.dp))
                AndroidView(
                    factory = { ctx ->
                        controller.getOrCreateWebView(ctx) { url -> currentOnAdClick(url) }
                    },
                    update = {
                        controller.updateOnAdClick { url -> currentOnAdClick(url) }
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

@Composable
fun NovaHomePartnerDiscoverCard(
    nativeController: NovaHomeAdController,
    isIncognito: Boolean,
    isDismissed: Boolean,
    adsDisabledForever: Boolean = false,
    onDismiss: () -> Unit,
    onAdClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val blockedByPolicy = isIncognito || adsDisabledForever
    LaunchedEffect(blockedByPolicy) {
        if (blockedByPolicy) {
            if (adsDisabledForever) nativeController.destroy() else nativeController.onPause()
        }
    }
    LaunchedEffect(isDismissed) {
        if (isDismissed) nativeController.destroy()
    }

    val visible = NovaHomeAdConfig.shouldShowPartnerHub(
        isIncognito = isIncognito,
        isDismissed = isDismissed,
        adsDisabledForever = adsDisabledForever
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(300)) + expandVertically(
            spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
        ),
        exit = fadeOut(tween(200)) + shrinkVertically(tween(220)),
        modifier = modifier
    ) {
        val glass = LocalNovaGlassColors.current
        val currentOnAdClick by rememberUpdatedState(onAdClick)
        val nativeHeightDp by animateDpAsState(
            targetValue = if (nativeController.isReady) nativeController.contentHeightDp.dp else 0.dp,
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            label = "native_ad_height"
        )
        val nativeAlpha by animateFloatAsState(
            targetValue = if (nativeController.isReady) 1f else 0f,
            animationSpec = tween(260),
            label = "native_ad_alpha"
        )

        LiquidGlassSurface(
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
                )
                .testTag("home_partner_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                AdCardHeader(
                    label = "Featured Partners",
                    onDismiss = onDismiss,
                    dismissTag = "home_partner_dismiss_button"
                )

                // Warm Native Banner + Widget container (collapses cleanly to 0dp unless loaded)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clipToBounds()
                        .height(nativeHeightDp)
                        .graphicsLayer { alpha = nativeAlpha }
                ) {
                    AndroidView(
                        factory = { ctx ->
                            nativeController.getOrCreateWebView(ctx) { url -> currentOnAdClick(url) }
                        },
                        update = {
                            nativeController.updateOnAdClick { url -> currentOnAdClick(url) }
                            nativeController.ensureLoadedIfNeeded()
                        },
                        onRelease = { wv ->
                            runCatching { wv.onPause() }
                            (wv.parent as? ViewGroup)?.removeView(wv)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(nativeController.contentHeightDp.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Non-intrusive Smartlink (30376928) opt-in Explore button
                OutlinedButton(
                    onClick = { currentOnAdClick(NovaHomeAdConfig.ADSTERRA_SMARTLINK_URL) },
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = glass.accentStart),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .testTag("home_smartlink_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Explore Partner Deals",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AdCardHeader(
    label: String,
    onDismiss: () -> Unit,
    dismissTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .size(22.dp)
                .testTag(dismissTag)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Hide",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
