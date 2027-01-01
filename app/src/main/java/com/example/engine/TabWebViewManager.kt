package com.example.engine

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.PixelCopy
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SafeBrowsingResponse
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebViewDatabase
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.example.data.preferences.BackgroundAudioMode
import com.example.data.preferences.BrowserSettings
import com.example.data.preferences.PopupBlockMode
import com.example.data.preferences.RedirectBlockMode
import com.example.vpn.OnionVpnStateHolder
import org.json.JSONObject
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

data class TabWebEventCallbacks(
    val onPageStarted: (tabId: String, url: String) -> Unit,
    val onPageFinished: (tabId: String, url: String, title: String, canBack: Boolean, canForward: Boolean) -> Unit,
    val onProgressChanged: (tabId: String, progress: Int) -> Unit,
    val onTitleChanged: (tabId: String, title: String) -> Unit,
    val onNavigationStateChanged: (tabId: String, url: String, canBack: Boolean, canForward: Boolean) -> Unit,
    val onNetworkError: (tabId: String, failingUrl: String, description: String) -> Unit,
    val onSslError: (tabId: String, host: String, primaryError: Int, handler: SslErrorHandler) -> Unit,
    val onDownloadRequested: (url: String, userAgent: String, contentDisposition: String, mimeType: String) -> Unit,
    val onOpenNewTabUrl: (url: String, isIncognito: Boolean) -> Unit,
    val onFullscreenVideoShow: (view: View, callback: WebChromeClient.CustomViewCallback) -> Unit,
    val onFullscreenVideoHide: () -> Unit,
    val onFileChooserRequested: (filePathCallback: ValueCallback<Array<Uri>>, acceptTypes: Array<String>) -> Unit,
    val onSitePermissionRequested: (origin: String, resources: Array<String>, request: PermissionRequest) -> Unit,
    val onGeolocationRequested: (origin: String, callback: GeolocationPermissions.Callback) -> Unit,
    val onFindMatchesUpdated: (activeOrdinal: Int, totalMatches: Int) -> Unit,
    val onExternalIntentError: (message: String) -> Unit,
    val onScrollDirectionChanged: (hideBars: Boolean) -> Unit = {},
    val onSiteNotificationPermissionRequested: (tabId: String, origin: String, host: String, jsCallbackId: String) -> Unit = { _, _, _, _ -> },
    val onSiteNotificationPosted: (host: String, title: String, body: String, url: String) -> Unit = { _, _, _, _ -> },
    val getSiteNotificationAllowed: (host: String) -> Boolean? = { null },
    val onBlobDownloadReady: (dataUrl: String, filename: String, mimeType: String) -> Unit = { _, _, _ -> },
    val onGoogleWebAuthChanged: (isSignedIn: Boolean, email: String?, displayName: String?) -> Unit = { _, _, _ -> },
    val onPopupBlocked: (blockedHost: String) -> Unit = {},
    val onPopupPermissionRequested: (tabId: String, targetUrl: String, targetHost: String) -> Unit = { _, _, _ -> },
    val onRedirectPermissionRequested: (tabId: String, targetUrl: String, targetHost: String) -> Unit = { _, _, _ -> },
    val onMediaPlaybackChanged: (
        tabId: String,
        host: String,
        title: String,
        playing: Boolean,
        positionMs: Long,
        durationMs: Long
    ) -> Unit = { _, _, _, _, _, _ -> }
)

data class BackNavResult(
    val handled: Boolean,
    val targetUrl: String = "",
    val targetTitle: String = "",
    val canGoBackAfter: Boolean = false,
    val canGoForwardAfter: Boolean = false
)

class TabWebViewManager(
    private val appContext: Context,
    private val adBlockEngine: AdBlockEngine
) {
    private val webViewLock = Any()
    private val webViews: MutableMap<String, WebView> = Collections.synchronizedMap(
        LinkedHashMap<String, WebView>(8, 0.75f, true)
    )
    private val incognitoTabIds = ConcurrentHashMap.newKeySet<String>()
    private val currentPageUrls = ConcurrentHashMap<String, String>()
    private val homeAnchorIndices = ConcurrentHashMap<String, Int>()
    private val pendingHomeAnchorTabs = ConcurrentHashMap.newKeySet<String>()
    private val awaitingHomeCommitTabs = ConcurrentHashMap.newKeySet<String>()
    private val sessionAllowedPopupHosts = ConcurrentHashMap.newKeySet<String>()
    private val sessionDeniedPopupHosts = ConcurrentHashMap.newKeySet<String>()
    private val sessionAllowedRedirectHosts = ConcurrentHashMap.newKeySet<String>()
    private val sessionDeniedRedirectHosts = ConcurrentHashMap.newKeySet<String>()
    private val appliedSettingsCache = ConcurrentHashMap<String, Pair<BrowserSettings, Boolean>>()
    private val activeAudioTabs = ConcurrentHashMap<String, Pair<String, String>>()
    private val lastMediaProgress = ConcurrentHashMap<String, Triple<Boolean, Long, Long>>()
    private var lastActiveAudioTabId: String? = null
    private val allowedAudioHosts = ConcurrentHashMap.newKeySet<String>()
    private val deniedAudioHosts = ConcurrentHashMap.newKeySet<String>()
    private var callbacks: TabWebEventCallbacks? = null
    private var currentSettings: BrowserSettings = BrowserSettings()
    @Volatile
    private var effectiveWebsiteDarkMode: Boolean = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastResumedTabId: String? = null
    private val maxCachedWebViews = 12
    private val defaultVideoPosterBitmap: Bitmap by lazy {
        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
    }

    init {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.START_SAFE_BROWSING)) {
            runCatching { WebViewCompat.startSafeBrowsing(appContext) {} }
        }
    }

    private fun snapshotWebViews(): List<Pair<String, WebView>> = synchronized(webViewLock) {
        webViews.entries.map { it.key to it.value }
    }

    fun attachCallbacks(cb: TabWebEventCallbacks) {
        callbacks = cb
    }

    fun primeTabUrl(tabId: String, url: String) {
        if (url.isNotBlank()) {
            currentPageUrls[tabId] = url
        }
    }

    /**
     * Immediately updates Dark Mode across ALL open websites (both native WebView darkening
     * and universal smart CSS dark mode) whenever phone system theme, app theme, or Dark Sites toggles.
     */
    fun updateWebsiteDarkMode(enabled: Boolean) {
        if (effectiveWebsiteDarkMode == enabled) return
        effectiveWebsiteDarkMode = enabled
        snapshotWebViews().forEach { (_, webView) ->
            applyDarkModeToWebView(webView, enabled)
            injectUniversalDarkModeScript(webView, enabled)
        }
    }

    fun updateGlobalSettings(settings: BrowserSettings) {
        val barVisibilityChanged = currentSettings.showTopBar != settings.showTopBar ||
            currentSettings.showBottomBar != settings.showBottomBar
        val imagesReenabled = currentSettings.blockImagesEnabled && !settings.blockImagesEnabled
        currentSettings = settings
        val cookieManager = runCatching { CookieManager.getInstance() }.getOrNull()
        cookieManager?.setAcceptCookie(settings.cookiesEnabled)
        snapshotWebViews().forEach { (tabId, webView) ->
            val desktopMode = (webView.tag as? Boolean) == true
            applySettingsToWebView(
                webView = webView,
                settings = settings,
                isIncognito = incognitoTabIds.contains(tabId),
                desktopMode = desktopMode
            )
            appliedSettingsCache[tabId] = settings to desktopMode
            if (imagesReenabled) {
                val curUrl = currentPageUrls[tabId].orEmpty()
                if (curUrl.startsWith("http://") || curUrl.startsWith("https://")) {
                    runCatching { webView.reload() }
                }
            }
            if (barVisibilityChanged) {
                injectFloatingGlassSafeInsets(webView)
            }
            val url = currentPageUrls[tabId]
            injectCosmeticAdHideCss(webView, url)
            injectYouTubeAdBlockerScript(webView, url)
            injectBuiltInExtensions(webView, url)
            injectUserExtensions(webView, url, atStart = false)
            injectBackgroundMediaScript(webView, tabId, url)
        }
    }

    fun updateBackgroundAudioHosts(allowedHosts: Set<String>, deniedHosts: Set<String>) {
        allowedAudioHosts.clear()
        allowedAudioHosts.addAll(allowedHosts)
        deniedAudioHosts.clear()
        deniedAudioHosts.addAll(deniedHosts)
        snapshotWebViews().forEach { (tabId, webView) ->
            injectBackgroundMediaScript(webView, tabId, currentPageUrls[tabId])
        }
    }

    fun hasActiveAllowedBackgroundMedia(): Boolean {
        return activeAudioTabs.any { (_, hostTitle) ->
            isBackgroundAudioAllowedForHost(hostTitle.first)
        }
    }

    fun allowPopupHostForSession(host: String) {
        val clean = host.trim().lowercase().removePrefix("www.")
        if (clean.isNotBlank()) {
            sessionDeniedPopupHosts.remove(clean)
            sessionAllowedPopupHosts.add(clean)
        }
    }

    fun denyPopupHostForSession(host: String) {
        val clean = host.trim().lowercase().removePrefix("www.")
        if (clean.isNotBlank()) {
            sessionAllowedPopupHosts.remove(clean)
            sessionDeniedPopupHosts.add(clean)
        }
    }

    fun allowRedirectHostForSession(host: String) {
        val clean = host.trim().lowercase().removePrefix("www.")
        if (clean.isNotBlank()) {
            sessionDeniedRedirectHosts.remove(clean)
            sessionAllowedRedirectHosts.add(clean)
        }
    }

    fun denyRedirectHostForSession(host: String) {
        val clean = host.trim().lowercase().removePrefix("www.")
        if (clean.isNotBlank()) {
            sessionAllowedRedirectHosts.remove(clean)
            sessionDeniedRedirectHosts.add(clean)
        }
    }

    fun resetSessionBlocks() {
        sessionDeniedPopupHosts.clear()
        sessionDeniedRedirectHosts.clear()
    }

    fun getBackgroundAudioTabIds(): Set<String> {
        return activeAudioTabs.entries
            .filter { (_, hostTitle) -> isBackgroundAudioAllowedForHost(hostTitle.first) }
            .map { it.key }
            .toSet()
    }

    fun getActiveAllowedPlayingMedia(): Pair<String, String>? {
        val id = lastActiveAudioTabId
        if (id != null) {
            activeAudioTabs[id]?.let { entry ->
                if (isBackgroundAudioAllowedForHost(entry.first)) return entry
            }
        }
        return activeAudioTabs.values.firstOrNull { (host, _) ->
            isBackgroundAudioAllowedForHost(host)
        }
    }

    fun getActiveMediaProgress(): Triple<Boolean, Long, Long> {
        val id = lastActiveAudioTabId ?: activeAudioTabs.keys.firstOrNull()
        return if (id != null) lastMediaProgress[id] ?: Triple(false, 0L, 0L)
        else Triple(false, 0L, 0L)
    }

    fun toggleMediaPlayback(play: Boolean) {
        val targetId = lastActiveAudioTabId ?: activeAudioTabs.keys.firstOrNull()
        val wv = if (targetId != null) synchronized(webViewLock) { webViews[targetId] } else null
        if (wv != null) {
            val js = if (play) {
                "window.__novaManualPaused=false;var ms=document.querySelectorAll('video,audio');for(var i=0;i<ms.length;i++){var m=ms[i];if(!m.ended&&(!m.muted||ms.length===1)){try{var p=m.play();if(p&&p.catch)p.catch(function(){});}catch(e){}break;}}"
            } else {
                "window.__novaManualPaused=true;document.querySelectorAll('video,audio').forEach(function(m){try{if(!m.paused)m.pause();}catch(e){}});"
            }
            mainHandler.post { runCatching { wv.evaluateJavascript(js, null) } }
        } else if (!play) {
            pauseAllMediaPlayback()
        }
    }

    fun seekMediaBy(deltaSeconds: Int) {
        val targetId = lastActiveAudioTabId ?: activeAudioTabs.keys.firstOrNull() ?: return
        val wv = synchronized(webViewLock) { webViews[targetId] } ?: return
        val js = "(function(){var ms=document.querySelectorAll('video,audio');for(var i=0;i<ms.length;i++){var m=ms[i];if(!m.paused||m.currentTime>0){var d=isFinite(m.duration)&&m.duration>0?m.duration:1e9;m.currentTime=Math.max(0,Math.min(d,m.currentTime+($deltaSeconds)));break;}}})();"
        mainHandler.post { runCatching { wv.evaluateJavascript(js, null) } }
    }

    fun seekMediaToMs(positionMs: Long) {
        val targetId = lastActiveAudioTabId ?: activeAudioTabs.keys.firstOrNull() ?: return
        val wv = synchronized(webViewLock) { webViews[targetId] } ?: return
        val targetSec = (positionMs / 1000.0).coerceAtLeast(0.0)
        val js = "(function(){var ms=document.querySelectorAll('video,audio');for(var i=0;i<ms.length;i++){var m=ms[i];if(!m.paused||m.currentTime>0||ms.length===1){var d=isFinite(m.duration)&&m.duration>0?m.duration:1e9;m.currentTime=Math.max(0,Math.min(d,$targetSec));break;}}})();"
        mainHandler.post { runCatching { wv.evaluateJavascript(js, null) } }
    }

    fun pauseAllMediaPlayback() {
        snapshotWebViews().forEach { (_, wv) ->
            runCatching {
                wv.evaluateJavascript(
                    "window.__novaManualPaused=true;document.querySelectorAll('video,audio').forEach(function(m){try{if(!m.paused)m.pause();}catch(e){}});",
                    null
                )
            }
        }
        activeAudioTabs.clear()
        lastActiveAudioTabId = null
        lastMediaProgress.clear()
    }

    private fun shouldKeepBackgroundPlaybackForTab(tabId: String): Boolean {
        if (currentSettings.backgroundAudioMode == BackgroundAudioMode.NEVER) return false
        val playingHost = activeAudioTabs[tabId]?.first.orEmpty()
        if (playingHost.isNotBlank() && isBackgroundAudioAllowedForHost(playingHost)) {
            return true
        }
        val pageUrl = currentPageUrls[tabId] ?: return false
        return isBackgroundAudioAllowedForUrl(pageUrl) && isKnownMediaHost(pageUrl)
    }

    private fun isKnownMediaHost(pageUrl: String?): Boolean {
        val host = UrlResolver.extractHost(pageUrl).removePrefix("www.")
        if (host.isBlank()) return false
        return host.endsWith("youtube.com") ||
            host == "youtu.be" ||
            host.endsWith("youtube-nocookie.com") ||
            host.endsWith("twitch.tv") ||
            host.endsWith("vimeo.com") ||
            host.endsWith("soundcloud.com") ||
            host.endsWith("spotify.com") ||
            host.endsWith("jiosaavn.com") ||
            host.endsWith("gaana.com") ||
            host.endsWith("wynk.in") ||
            host.endsWith("dailymotion.com") ||
            host.endsWith("rumble.com")
    }

    fun onActiveTabChanged(activeTabId: String) {
        snapshotWebViews().forEach { (tabId, wv) ->
            if (tabId != activeTabId) {
                val host = UrlResolver.extractHost(currentPageUrls[tabId]).removePrefix("www.")
                if (!isBackgroundAudioAllowedForHost(host)) {
                    runCatching {
                        wv.evaluateJavascript(
                            "document.querySelectorAll('video,audio').forEach(function(m){try{if(!m.paused)m.pause();}catch(e){}});",
                            null
                        )
                    }
                    activeAudioTabs.remove(tabId)
                }
            } else {
                injectBackgroundMediaScript(wv, tabId, currentPageUrls[tabId])
            }
        }
    }

    private fun isBackgroundAudioAllowedForUrl(pageUrl: String?): Boolean {
        val host = UrlResolver.extractHost(pageUrl).removePrefix("www.")
        return isBackgroundAudioAllowedForHost(host)
    }

    private fun isBackgroundAudioAllowedForHost(host: String): Boolean {
        return when (currentSettings.backgroundAudioMode) {
            BackgroundAudioMode.ALWAYS -> true
            BackgroundAudioMode.NEVER -> false
            BackgroundAudioMode.ASK -> host.isNotBlank() && allowedAudioHosts.contains(host) && !deniedAudioHosts.contains(host)
        }
    }

    /**
     * Captures a lightweight downsampled backdrop snapshot of an active tab's WebView
     * using hardware-accurate PixelCopy (API 26+) with clean software fallback (API 24-25),
     * so floating overlays (3-dot Menu, Tab Switcher, Dialogs) can render true frosted blur
     * without attaching RenderEffect directly onto Chromium WebView hardware surfaces.
     */
    fun captureLowResBlurBitmap(
        tabId: String,
        window: Window?,
        fallbackColor: Int,
        downsample: Int = 10,
        onCaptured: (Bitmap?) -> Unit
    ) {
        val wv = synchronized(webViewLock) { webViews[tabId] }
        if (wv == null) {
            onCaptured(null)
            return
        }
        val w = wv.width
        val h = wv.height
        if (w <= 0 || h <= 0) {
            onCaptured(null)
            return
        }
        val factor = downsample.coerceIn(4, 16)
        val bw = (w / factor).coerceIn(48, 220)
        val bh = (h / factor).coerceIn(48, 380)

        fun fallbackSoftwareCapture(): Bitmap? = runCatching {
            val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bmp)
            canvas.drawColor(fallbackColor)
            canvas.scale(bw.toFloat() / w.toFloat(), bh.toFloat() / h.toFloat())
            canvas.translate(-wv.scrollX.toFloat(), -wv.scrollY.toFloat())
            wv.draw(canvas)
            bmp
        }.getOrNull()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && window != null) {
            val loc = IntArray(2)
            wv.getLocationInWindow(loc)
            val decor = window.decorView
            val left = loc[0].coerceIn(0, decor.width)
            val top = loc[1].coerceIn(0, decor.height)
            val right = (loc[0] + w).coerceIn(left, decor.width)
            val bottom = (loc[1] + h).coerceIn(top, decor.height)
            if (right - left > 4 && bottom - top > 4) {
                val srcRect = android.graphics.Rect(left, top, right, bottom)
                val dest = runCatching { Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888) }.getOrNull()
                if (dest != null) {
                    val requested = runCatching {
                        PixelCopy.request(
                            window,
                            srcRect,
                            dest,
                            { result ->
                                if (result == PixelCopy.SUCCESS) {
                                    onCaptured(dest)
                                } else {
                                    onCaptured(fallbackSoftwareCapture())
                                }
                            },
                            Handler(Looper.getMainLooper())
                        )
                    }.isSuccess
                    if (requested) return
                }
            }
        }
        onCaptured(fallbackSoftwareCapture())
    }

    fun getOrCreateWebView(
        context: Context,
        tabId: String,
        isIncognito: Boolean,
        desktopMode: Boolean
    ): WebView {
        synchronized(webViewLock) { webViews[tabId] }?.let { existing ->
            val desired = currentSettings to desktopMode
            if (appliedSettingsCache[tabId] != desired) {
                applySettingsToWebView(existing, currentSettings, isIncognito, desktopMode)
                appliedSettingsCache[tabId] = desired
            }
            if (lastResumedTabId != tabId) {
                lastResumedTabId = tabId
                runCatching { existing.onResume() }
            }
            return existing
        }

        evictOldestIfNeeded(excludeTabId = tabId)

        val webView = object : WebView(context) {
            override fun onWindowVisibilityChanged(visibility: Int) {
                val keepVisible = visibility != View.VISIBLE && shouldKeepBackgroundPlaybackForTab(tabId)
                super.onWindowVisibilityChanged(if (keepVisible) View.VISIBLE else visibility)
            }
        }.apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            tag = desktopMode
            isFocusable = true
            isFocusableInTouchMode = true
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            setBackgroundColor(
                if (effectiveWebsiteDarkMode) android.graphics.Color.parseColor("#09090B")
                else android.graphics.Color.WHITE
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                var accumulatedDelta = 0
                setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                    val dy = scrollY - oldScrollY
                    if (scrollY <= 36) {
                        accumulatedDelta = 0
                        callbacks?.onScrollDirectionChanged(false)
                    } else {
                        if ((dy > 0 && accumulatedDelta < 0) || (dy < 0 && accumulatedDelta > 0)) {
                            accumulatedDelta = 0
                        }
                        accumulatedDelta += dy
                        if (accumulatedDelta > 72) {
                            accumulatedDelta = 0
                            callbacks?.onScrollDirectionChanged(true)
                        } else if (accumulatedDelta < -44) {
                            accumulatedDelta = 0
                            callbacks?.onScrollDirectionChanged(false)
                        }
                    }
                }
            }
        }

        if (isIncognito) {
            incognitoTabIds.add(tabId)
        }

        webView.addJavascriptInterface(NovaNotifyJsBridge(isIncognito), "__novaNotifyBridge")
        webView.addJavascriptInterface(NovaMediaJsBridge(tabId), "__novaMediaBridge")
        webView.addJavascriptInterface(
            NovaBlobBridge { dataUrl, filename, mime ->
                callbacks?.onBlobDownloadReady?.invoke(dataUrl, filename, mime)
            },
            "__novaBlobBridge"
        )
        configureWebView(webView, tabId, isIncognito, desktopMode)
        appliedSettingsCache[tabId] = currentSettings to desktopMode
        lastResumedTabId = tabId
        synchronized(webViewLock) {
            webViews[tabId] = webView
        }
        return webView
    }

    fun getExistingWebView(tabId: String): WebView? = synchronized(webViewLock) { webViews[tabId] }

    fun getCertificateSummary(tabId: String, fallbackUrl: String): SiteCertificateSummary {
        val wv = synchronized(webViewLock) { webViews[tabId] }
        val url = wv?.url?.takeIf { it.isNotBlank() } ?: fallbackUrl
        return SecurityUtils.buildCertificateSummary(url, wv?.certificate)
    }

    fun onActivityResume() {
        snapshotWebViews().forEach { (_, wv) -> runCatching { wv.onResume(); wv.resumeTimers() } }
    }

    fun onActivityPause(keepVisibleMultiWindow: Boolean = false) {
        snapshotWebViews().forEach { (tabId, wv) ->
            val keepPlaying = keepVisibleMultiWindow || shouldKeepBackgroundPlaybackForTab(tabId)
            if (!keepPlaying) {
                runCatching { wv.onPause() }
            } else {
                runCatching {
                    wv.resumeTimers()
                    injectBackgroundMediaScript(wv, tabId, currentPageUrls[tabId])
                }
            }
        }
    }

    fun clearTabViewToBlank(tabId: String) {
        val wv = synchronized(webViewLock) { webViews[tabId] } ?: return
        currentPageUrls.remove(tabId)
        activeAudioTabs.remove(tabId)
        runCatching {
            wv.stopLoading()
            wv.loadUrl("about:blank")
        }
    }

    fun loadUrl(tabId: String, url: String, clearOldFrameFirst: Boolean = false) {
        currentPageUrls[tabId] = url
        if (pendingHomeAnchorTabs.remove(tabId)) {
            awaitingHomeCommitTabs.add(tabId)
        }
        val wv = synchronized(webViewLock) { webViews[tabId] } ?: return
        if (clearOldFrameFirst) {
            runCatching { wv.stopLoading() }
        }
        if (currentSettings.doNotTrackEnabled) {
            val privacyHeaders = mapOf(
                "DNT" to "1",
                "Sec-GPC" to "1"
            )
            wv.loadUrl(url, privacyHeaders)
        } else {
            wv.loadUrl(url)
        }
    }

    /**
     * Records the current WebView history index only as a pending Home floor;
     * the actual floor commits strictly when a new webpage starts/finishes loading from Home,
     * preventing corrupted Back floors on cancelled, failed, or SPA navigations.
     */
    fun markHomeAnchor(tabId: String) {
        val wv = synchronized(webViewLock) { webViews[tabId] } ?: return
        val historyList = wv.copyBackForwardList()
        // Safe non-destructive pending marker — committed when a fresh navigation starts
        homeAnchorIndices[tabId] = historyList.currentIndex.coerceAtLeast(0)
        pendingHomeAnchorTabs.add(tabId)
        awaitingHomeCommitTabs.remove(tabId)
    }

    fun canGoBackSmart(tabId: String): Boolean {
        val wv = synchronized(webViewLock) { webViews[tabId] } ?: return false
        return findPreviousDistinctHistoryIndex(wv, tabId) != null || wv.canGoBack()
    }

    /**
     * Navigates back inside the active website first, preserving query params (e.g. YouTube ?v=...),
     * skipping only true about:blank or exact duplicate redirect URLs.
     */
    fun goBackSmart(tabId: String): BackNavResult {
        val wv = synchronized(webViewLock) { webViews[tabId] } ?: return BackNavResult(handled = false)
        val historyList = wv.copyBackForwardList()
        val currentIndex = historyList.currentIndex
        val floor = (homeAnchorIndices[tabId] ?: 0).coerceAtLeast(0)
        val targetIndex = findPreviousDistinctHistoryIndex(wv, tabId)

        if (targetIndex != null && currentIndex >= 0 && targetIndex < currentIndex) {
            val steps = targetIndex - currentIndex
            val targetItem = historyList.getItemAtIndex(targetIndex)
            val targetUrl = targetItem?.url.orEmpty()
            val targetTitle = targetItem?.title.orEmpty()
            currentPageUrls[tabId] = targetUrl
            wv.goBackOrForward(steps)
            return BackNavResult(
                handled = true,
                targetUrl = targetUrl,
                targetTitle = targetTitle,
                canGoBackAfter = targetIndex > floor,
                canGoForwardAfter = true
            )
        }

        // Reliable fallback for SPA pushState history entries (YouTube, video sites, feeds)
        if (wv.canGoBack() && (currentIndex > floor || floor == 0)) {
            wv.goBack()
            val prevIdx = (currentIndex - 1).coerceAtLeast(0)
            val fallbackItem = if (prevIdx < historyList.size) historyList.getItemAtIndex(prevIdx) else null
            return BackNavResult(
                handled = true,
                targetUrl = fallbackItem?.url.orEmpty().ifBlank { wv.url.orEmpty() },
                targetTitle = fallbackItem?.title.orEmpty().ifBlank { wv.title.orEmpty() },
                canGoBackAfter = prevIdx > floor,
                canGoForwardAfter = true
            )
        }

        return BackNavResult(handled = false)
    }

    private fun findPreviousDistinctHistoryIndex(wv: WebView, tabId: String): Int? {
        val list = wv.copyBackForwardList()
        val currentIndex = list.currentIndex
        if (currentIndex <= 0) return null

        val floor = (homeAnchorIndices[tabId] ?: 0).coerceAtLeast(0).coerceAtMost(currentIndex)
        val currentUrl = normalizeUrlForCompare(list.currentItem?.url ?: wv.url)

        for (i in (currentIndex - 1) downTo floor) {
            val item = list.getItemAtIndex(i) ?: continue
            val candidate = item.url.orEmpty()
            if (candidate.isBlank() || candidate.equals("about:blank", ignoreCase = true)) continue
            val normalizedCandidate = normalizeUrlForCompare(candidate)
            // Only skip exact URL duplicates (preserving query strings & video IDs like ?v=...)
            if (normalizedCandidate == currentUrl && i > floor) continue
            return i
        }
        return null
    }

    private fun normalizeUrlForCompare(url: String?): String {
        if (url.isNullOrBlank()) return ""
        return url.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .removeSuffix("/")
            .lowercase()
    }

    fun goForward(tabId: String): Boolean {
        val wv = synchronized(webViewLock) { webViews[tabId] } ?: return false
        return if (wv.canGoForward()) {
            wv.goForward()
            true
        } else {
            false
        }
    }

    fun reload(tabId: String) {
        synchronized(webViewLock) { webViews[tabId] }?.reload()
    }

    fun stopLoading(tabId: String) {
        synchronized(webViewLock) { webViews[tabId] }?.stopLoading()
    }

    fun setDesktopMode(tabId: String, enabled: Boolean) {
        val wv = synchronized(webViewLock) { webViews[tabId] } ?: return
        wv.tag = enabled
        appliedSettingsCache[tabId] = currentSettings to enabled
        applyUserAgent(wv, enabled)
        wv.reload()
    }

    fun findInPage(tabId: String, query: String) {
        val wv = synchronized(webViewLock) { webViews[tabId] } ?: return
        if (query.isBlank()) {
            wv.clearMatches()
            callbacks?.onFindMatchesUpdated(0, 0)
        } else {
            wv.findAllAsync(query)
        }
    }

    fun findNext(tabId: String, forward: Boolean) {
        synchronized(webViewLock) { webViews[tabId] }?.findNext(forward)
    }

    fun clearFindMatches(tabId: String) {
        synchronized(webViewLock) { webViews[tabId] }?.clearMatches()
        callbacks?.onFindMatchesUpdated(0, 0)
    }

    fun extractReadableArticle(
        tabId: String,
        onResult: (title: String, byline: String, paragraphs: List<String>) -> Unit
    ) {
        val wv = synchronized(webViewLock) { webViews[tabId] }
        if (wv == null) {
            onResult("Reader View", "", emptyList())
            return
        }
        val script = """
            (function() {
                try {
                    var title = document.title || '';
                    var h1 = document.querySelector('h1');
                    if (h1 && h1.innerText && h1.innerText.trim().length > 4) {
                        title = h1.innerText.trim();
                    }
                    var root = document.querySelector('article') || document.querySelector('main') || document.body;
                    var nodes = root ? root.querySelectorAll('p, h2, h3, li') : [];
                    var blocks = [];
                    for (var i = 0; i < nodes.length && blocks.length < 80; i++) {
                        var t = (nodes[i].innerText || '').replace(/\s+/g, ' ').trim();
                        if (t.length >= 28) {
                            blocks.push(t);
                        }
                    }
                    return JSON.stringify({
                        title: title,
                        byline: window.location.hostname || '',
                        blocks: blocks
                    });
                } catch (e) {
                    return JSON.stringify({ title: document.title || 'Reader', byline: '', blocks: [] });
                }
            })();
        """.trimIndent()

        wv.evaluateJavascript(script) { raw ->
            try {
                if (raw.isNullOrBlank() || raw == "null") {
                    onResult(wv.title ?: "Reader View", "", emptyList())
                    return@evaluateJavascript
                }
                // evaluateJavascript returns a JSON-encoded string literal
                val unquoted = JSONObject("{\"v\":$raw}").getString("v")
                val json = JSONObject(unquoted)
                val title = json.optString("title", wv.title ?: "Reader View")
                val byline = json.optString("byline", "")
                val arr = json.optJSONArray("blocks")
                val list = mutableListOf<String>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optString(i)?.takeIf { it.isNotBlank() }?.let(list::add)
                    }
                }
                onResult(title, byline, list)
            } catch (_: Exception) {
                onResult(wv.title ?: "Reader View", "", emptyList())
            }
        }
    }

    fun destroyTab(tabId: String) {
        val wasIncognito = incognitoTabIds.remove(tabId)
        currentPageUrls.remove(tabId)
        homeAnchorIndices.remove(tabId)
        appliedSettingsCache.remove(tabId)
        activeAudioTabs.remove(tabId)
        if (lastResumedTabId == tabId) {
            lastResumedTabId = null
        }
        synchronized(webViewLock) { webViews.remove(tabId) }?.let { wv ->
            destroyWebViewSafely(wv, clearData = wasIncognito)
        }
        if (wasIncognito && incognitoTabIds.isEmpty()) {
            clearIncognitoSessionArtifacts(clearPersistentIfSafe = false)
        }
    }

    fun clearIncognitoSessionArtifacts(clearPersistentIfSafe: Boolean = false) {
        runCatching {
            val cookieManager = CookieManager.getInstance()
            cookieManager.removeSessionCookies(null)
            if (clearPersistentIfSafe && synchronized(webViewLock) { webViews.keys.none { !incognitoTabIds.contains(it) } }) {
                cookieManager.removeAllCookies(null)
                WebStorage.getInstance().deleteAllData()
            }
            cookieManager.flush()
            WebViewDatabase.getInstance(appContext).clearHttpAuthUsernamePassword()
            WebViewDatabase.getInstance(appContext).clearFormData()
        }
    }

    fun clearCookiesOnly() {
        runCatching {
            val cookieManager = CookieManager.getInstance()
            cookieManager.removeAllCookies(null)
            cookieManager.flush()
        }
    }

    fun clearAllBrowsingData() {
        snapshotWebViews().forEach { (_, wv) ->
            runCatching {
                wv.clearCache(true)
                wv.clearHistory()
                wv.clearFormData()
            }
        }
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
            WebViewDatabase.getInstance(appContext).clearHttpAuthUsernamePassword()
            WebViewDatabase.getInstance(appContext).clearFormData()
        }
    }

    fun destroyAll() {
        val entries = synchronized(webViewLock) {
            webViews.entries.map { it.key to it.value }.also { webViews.clear() }
        }
        val hadIncognito = incognitoTabIds.isNotEmpty()
        entries.forEach { (tabId, wv) ->
            destroyWebViewSafely(wv, clearData = incognitoTabIds.contains(tabId))
        }
        incognitoTabIds.clear()
        currentPageUrls.clear()
        homeAnchorIndices.clear()
        appliedSettingsCache.clear()
        activeAudioTabs.clear()
        if (hadIncognito) {
            clearIncognitoSessionArtifacts(clearPersistentIfSafe = false)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView(
        webView: WebView,
        tabId: String,
        isIncognito: Boolean,
        desktopMode: Boolean
    ) {
        applySettingsToWebView(webView, currentSettings, isIncognito, desktopMode)

        webView.setFindListener { activeMatchOrdinal, numberOfMatches, _ ->
            callbacks?.onFindMatchesUpdated(activeMatchOrdinal, numberOfMatches)
        }

        webView.setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
            if (url.startsWith("blob:", ignoreCase = true)) {
                triggerBlobFetch(webView, url, contentDisposition, mimetype)
            } else {
                callbacks?.onDownloadRequested(
                    url,
                    userAgent.orEmpty(),
                    contentDisposition.orEmpty(),
                    mimetype.orEmpty()
                )
            }
        }

        webView.webViewClient = object : WebViewClient() {

            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val reqUrl = request?.url?.toString() ?: return null
                // Never block top-level user navigations
                if (request.isForMainFrame) return null

                val pageUrl = currentPageUrls[tabId]
                val blockReason = adBlockEngine.checkShouldBlock(reqUrl, pageUrl)
                if (blockReason != null) {
                    // Abort subresource network load (net::ERR_FAILED) so ad probes (e.g. fetch no-cors)
                    // reject cleanly like Brave/uBlock instead of resolving HTTP 403.
                    return WebResourceResponse(null, null, null)
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return false
                val scheme = uri.scheme?.lowercase().orEmpty()

                if (scheme == "http" && currentSettings.httpsOnlyMode && request.isForMainFrame) {
                    val upgraded = uri.toString().replaceFirst("http://", "https://", ignoreCase = true)
                    view?.loadUrl(upgraded)
                    return true
                }

                // Block unsafe direct file/content URI navigations from web content
                if (scheme == "file" || scheme == "content") {
                    return true
                }

                // Intercept non-streamable direct file downloads (APK/ZIP/PDF/etc.) without hijacking
                // inline video/audio thumbnails & streams (.mp4/.webm/.mov/.m3u8/.mp3/etc.)!
                // Streamable files that actually want saving still trigger via setDownloadListener (Content-Disposition).
                val urlPath = uri.path?.lowercase().orEmpty()
                val isStreamableMedia = STREAMABLE_MEDIA_EXTENSIONS.any { ext -> urlPath.endsWith(ext) }
                val isDirectDownload = !isStreamableMedia && DOWNLOADABLE_EXTENSIONS.any { ext -> urlPath.endsWith(ext) }
                if (isDirectDownload && (scheme == "http" || scheme == "https")) {
                    callbacks?.onDownloadRequested(
                        uri.toString(),
                        view?.settings?.userAgentString.orEmpty(),
                        "",
                        ""
                    )
                    return true
                }

                if (scheme == "blob") {
                    if (view != null) {
                        triggerBlobFetch(view, uri.toString())
                    }
                    return true
                }

                // Always allow standard web & media streaming schemes inside WebView,
                // unless an automatic redirect or sneaky navigation targets a blocked ad/popunder domain.
                if (scheme == "http" || scheme == "https" || scheme == "about" ||
                    scheme == "data" || scheme == "javascript"
                ) {
                    if ((scheme == "http" || scheme == "https")) {
                        val pageUrl = currentPageUrls[tabId]
                        val targetStr = uri.toString()
                        val targetHost = UrlResolver.extractHost(targetStr).removePrefix("www.")
                        val pageHost = UrlResolver.extractHost(pageUrl).removePrefix("www.")
                        val isCrossSiteRedirect = request.isForMainFrame &&
                            pageHost.isNotBlank() &&
                            targetHost.isNotBlank() &&
                            !AdBlockEngine.isSameSite(targetHost, pageHost) &&
                            !isSameBrandFamily(targetHost, pageHost) &&
                            request.isRedirect

                        if (isCrossSiteRedirect && currentSettings.adBlockEnabled &&
                            adBlockEngine.checkShouldBlock(targetStr, pageUrl) != null
                        ) {
                            if (currentSettings.redirectBlockMode != RedirectBlockMode.ALWAYS_BLOCK) {
                                callbacks?.onPopupBlocked?.invoke(targetHost.ifBlank { "ad redirect" })
                            }
                            return true
                        }

                        if (isCrossSiteRedirect && !isSafeAuthHost(targetHost)) {
                            if (targetHost in sessionDeniedRedirectHosts) {
                                return true
                            }
                            if (targetHost !in sessionAllowedRedirectHosts) {
                                when (currentSettings.redirectBlockMode) {
                                    RedirectBlockMode.ALWAYS_BLOCK -> {
                                        // Silently block cross-site redirect with ZERO popup/toast
                                        return true
                                    }
                                    RedirectBlockMode.ASK -> {
                                        callbacks?.onRedirectPermissionRequested?.invoke(
                                            tabId,
                                            targetStr,
                                            targetHost
                                        )
                                        return true
                                    }
                                    RedirectBlockMode.OFF -> Unit
                                }
                            }
                        }
                    }
                    if ((scheme == "http" || scheme == "https") &&
                        request.isForMainFrame &&
                        BuiltInExtension.CLEAN_TRACKING_URLS in currentSettings.enabledBuiltInExtensions
                    ) {
                        val rawUrl = uri.toString()
                        val cleaned = NovaExtensionEngine.stripTrackingQueryParams(rawUrl)
                        if (cleaned != rawUrl) {
                            view?.loadUrl(cleaned)
                            return true
                        }
                    }
                    return false
                }

                // External app intents (mailto:, tel:, intent://, market://, etc.)
                return handleExternalUri(view, uri)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                val resolvedUrl = url ?: return
                if (resolvedUrl.equals("about:blank", ignoreCase = true)) return
                currentPageUrls[tabId] = resolvedUrl
                activeAudioTabs.remove(tabId)
                if (view != null) {
                    injectWebRtcLeakGuard(view, OnionVpnStateHolder.shouldGuardWebRtc())
                    injectYouTubeAdBlockerScript(view, resolvedUrl)
                    injectBackgroundMediaScript(view, tabId, resolvedUrl)
                    injectInlineVideoHelperScript(view, resolvedUrl)
                    injectUserExtensions(view, resolvedUrl, atStart = true)
                    applyDarkModeToWebView(view, effectiveWebsiteDarkMode)
                    injectUniversalDarkModeScript(view, effectiveWebsiteDarkMode)
                }
                callbacks?.onScrollDirectionChanged(false)
                callbacks?.onPageStarted(tabId, resolvedUrl)
            }

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                super.onPageCommitVisible(view, url)
                if (url.equals("about:blank", ignoreCase = true)) return
                if (view != null) {
                    val pageUrl = url ?: currentPageUrls[tabId]
                    injectWebRtcLeakGuard(view, OnionVpnStateHolder.shouldGuardWebRtc())
                    injectYouTubeAdBlockerScript(view, pageUrl)
                    injectBackgroundMediaScript(view, tabId, pageUrl)
                    injectFloatingGlassSafeInsets(view)
                    injectCosmeticAdHideCss(view, pageUrl)
                    injectBuiltInExtensions(view, pageUrl)
                    injectUserExtensions(view, pageUrl, atStart = false)
                    injectUniversalDarkModeScript(view, effectiveWebsiteDarkMode)
                    injectNotificationBridgeScript(view, tabId, isIncognito)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                val resolvedUrl = url ?: view?.url.orEmpty()
                if (resolvedUrl.equals("about:blank", ignoreCase = true)) return
                currentPageUrls[tabId] = resolvedUrl
                if (view != null) {
                    injectYouTubeAdBlockerScript(view, resolvedUrl)
                    injectBackgroundMediaScript(view, tabId, resolvedUrl)
                    injectInlineVideoHelperScript(view, resolvedUrl)
                    injectFloatingGlassSafeInsets(view)
                    injectCosmeticAdHideCss(view, resolvedUrl)
                    injectBuiltInExtensions(view, resolvedUrl)
                    injectUserExtensions(view, resolvedUrl, atStart = false)
                    injectUniversalDarkModeScript(view, effectiveWebsiteDarkMode)
                    injectNotificationBridgeScript(view, tabId, isIncognito)
                    if (!isIncognito && resolvedUrl.startsWith("https://", ignoreCase = true)) {
                        syncGoogleAuthSessionIfRelevant(view, resolvedUrl)
                    }
                }
                callbacks?.onPageFinished(
                    tabId,
                    resolvedUrl,
                    view?.title.orEmpty(),
                    view?.canGoBack() == true,
                    view?.canGoForward() == true
                )
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                super.doUpdateVisitedHistory(view, url, isReload)
                if (url.equals("about:blank", ignoreCase = true)) return
                if (awaitingHomeCommitTabs.remove(tabId) && view != null) {
                    val idx = view.copyBackForwardList().currentIndex
                    if (idx >= 0) {
                        homeAnchorIndices[tabId] = idx
                    }
                }
                val resolvedUrl = url ?: view?.url.orEmpty()
                currentPageUrls[tabId] = resolvedUrl
                if (view != null) {
                    injectBackgroundMediaScript(view, tabId, resolvedUrl)
                }
                callbacks?.onNavigationStateChanged(
                    tabId,
                    resolvedUrl,
                    view?.canGoBack() == true,
                    view?.canGoForward() == true
                )
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    val description = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        error?.description?.toString() ?: "Unable to reach server"
                    } else {
                        "Unable to reach server"
                    }
                    callbacks?.onNetworkError(
                        tabId,
                        request.url?.toString().orEmpty(),
                        description
                    )
                }
            }

            override fun onReceivedSslError(
                view: WebView?,
                handler: SslErrorHandler?,
                error: SslError?
            ) {
                if (handler == null) return
                val host = UrlResolver.extractHost(error?.url ?: view?.url)
                    .ifBlank { "Unknown host" }
                val primaryError = error?.primaryError ?: SslError.SSL_INVALID
                // Never blindly call handler.proceed(); delegate to explicit user warning dialog
                callbacks?.onSslError(tabId, host, primaryError, handler)
            }

            override fun onSafeBrowsingHit(
                view: WebView?,
                request: WebResourceRequest?,
                threatType: Int,
                callback: SafeBrowsingResponse?
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && callback != null) {
                    callback.showInterstitial(true)
                } else {
                    super.onSafeBrowsingHit(view, request, threatType, callback)
                }
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?
            ): Boolean {
                // Gracefully recover without crashing the app
                val wasIncognito = incognitoTabIds.contains(tabId)
                synchronized(webViewLock) { webViews.remove(tabId) }?.let {
                    destroyWebViewSafely(it, clearData = wasIncognito)
                }
                appliedSettingsCache.remove(tabId)
                callbacks?.onNetworkError(
                    tabId,
                    currentPageUrls[tabId].orEmpty(),
                    "The webpage renderer stopped unexpectedly. Tap Reload to recover."
                )
                return true
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun getDefaultVideoPoster(): Bitmap = defaultVideoPosterBitmap

            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                callbacks?.onProgressChanged(tabId, newProgress)
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    callbacks?.onTitleChanged(tabId, title)
                }
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view != null && callback != null) {
                    callbacks?.onFullscreenVideoShow(view, callback)
                }
            }

            override fun onHideCustomView() {
                callbacks?.onFullscreenVideoHide()
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                if (filePathCallback == null) return false
                val acceptTypes = fileChooserParams?.acceptTypes ?: arrayOf("*/*")
                callbacks?.onFileChooserRequested(filePathCallback, acceptTypes)
                return true
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request == null) return
                val resources = request.resources ?: emptyArray()
                // Auto-grant Widevine / EME Protected Media ID so HTML5 & streaming videos play seamlessly
                val onlyProtectedMedia = resources.isNotEmpty() &&
                    resources.all { it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID }
                if (onlyProtectedMedia) {
                    runCatching { request.grant(resources) }
                    return
                }
                val origin = request.origin?.toString().orEmpty()
                callbacks?.onSitePermissionRequested(origin, resources, request)
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                if (origin != null && callback != null) {
                    callbacks?.onGeolocationRequested(origin, callback)
                }
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val pageUrl = currentPageUrls[tabId]
                val pageHost = UrlResolver.extractHost(pageUrl).removePrefix("www.")
                val mode = currentSettings.popupBlockMode
                if (mode == PopupBlockMode.AUTO_BLOCK && (isDialog || !isUserGesture)) {
                    callbacks?.onPopupBlocked?.invoke(pageHost.ifBlank { "popup" })
                    return false
                }
                val hitResult = view?.hitTestResult
                val hitType = hitResult?.type ?: WebView.HitTestResult.UNKNOWN_TYPE
                val isRealLinkTap = hitType == WebView.HitTestResult.SRC_ANCHOR_TYPE ||
                    hitType == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
                val extraUrl = hitResult?.extra
                val extraPath = if (!extraUrl.isNullOrBlank()) {
                    runCatching { Uri.parse(extraUrl).path?.lowercase().orEmpty() }.getOrDefault("")
                } else ""
                val isThumbnailImageUrl = listOf(".jpg", ".jpeg", ".png", ".webp", ".gif", ".avif", ".bmp")
                    .any { extraPath.endsWith(it) }
                // CRITICAL: For SRC_IMAGE_ANCHOR_TYPE (a video thumbnail wrapped in <a><img/></a>),
                // hitResult.extra is the THUMBNAIL PHOTO src, NOT the <a href> video URL!
                // Skip extraUrl in that case so WebViewTransport delivers the real <a href> video page/stream.
                val canUseHitExtra = hitType == WebView.HitTestResult.SRC_ANCHOR_TYPE &&
                    !extraUrl.isNullOrBlank() &&
                    !isThumbnailImageUrl &&
                    (extraUrl.startsWith("http://") || extraUrl.startsWith("https://"))
                if (canUseHitExtra) {
                    val targetHost = UrlResolver.extractHost(extraUrl).removePrefix("www.")
                    val isVideoStreamLink = STREAMABLE_MEDIA_EXTENSIONS.any { extraPath.endsWith(it) }
                    if (currentSettings.adBlockEnabled && adBlockEngine.checkShouldBlock(extraUrl, pageUrl) != null) {
                        callbacks?.onPopupBlocked?.invoke(targetHost.ifBlank { "ad popup" })
                        return false
                    }
                    // If user taps a video stream or same-site media link, play it directly in-tab!
                    if (isUserGesture && (isVideoStreamLink || (pageHost.isNotBlank() && AdBlockEngine.isSameSite(targetHost, pageHost)))) {
                        view.loadUrl(extraUrl)
                        return true
                    }
                    val needsPromptOrBlock = !isRealLinkTap && !isSafeAuthHost(targetHost)
                    if (needsPromptOrBlock && targetHost in sessionDeniedPopupHosts) {
                        callbacks?.onPopupBlocked?.invoke(targetHost.ifBlank { "popup" })
                        return false
                    }
                    if (needsPromptOrBlock && targetHost !in sessionAllowedPopupHosts) {
                        if (mode == PopupBlockMode.AUTO_BLOCK) {
                            callbacks?.onPopupBlocked?.invoke(targetHost.ifBlank { "popup" })
                            return false
                        }
                        if (mode == PopupBlockMode.ASK) {
                            callbacks?.onPopupPermissionRequested?.invoke(tabId, extraUrl, targetHost)
                            return false
                        }
                    }
                    callbacks?.onOpenNewTabUrl(extraUrl, isIncognito)
                    return true
                }
                val transport = resultMsg?.obj as? WebView.WebViewTransport
                if (transport != null && view != null) {
                    val tempWebView = WebView(view.context).apply {
                        webViewClient = object : WebViewClient() {
                            private var dispatched = false
                            override fun shouldOverrideUrlLoading(
                                childView: WebView?,
                                childReq: WebResourceRequest?
                            ): Boolean {
                                val target = childReq?.url?.toString().orEmpty()
                                if (!dispatched && (target.startsWith("http://") || target.startsWith("https://"))) {
                                    dispatched = true
                                    val targetHost = UrlResolver.extractHost(target).removePrefix("www.")
                                    val blockedAsAd = currentSettings.adBlockEnabled &&
                                        adBlockEngine.checkShouldBlock(target, pageUrl) != null
                                    val isSuspicious = !isRealLinkTap &&
                                        !isSafeAuthHost(targetHost) &&
                                        ((isDialog || !isUserGesture) ||
                                            (pageHost.isNotBlank() && !AdBlockEngine.isSameSite(targetHost, pageHost)))
                                    when {
                                        blockedAsAd -> callbacks?.onPopupBlocked?.invoke(targetHost.ifBlank { "popunder" })
                                        isSuspicious && targetHost in sessionDeniedPopupHosts ->
                                            callbacks?.onPopupBlocked?.invoke(targetHost.ifBlank { "popunder" })
                                        isSuspicious && targetHost !in sessionAllowedPopupHosts && mode == PopupBlockMode.AUTO_BLOCK ->
                                            callbacks?.onPopupBlocked?.invoke(targetHost.ifBlank { "popunder" })
                                        isSuspicious && targetHost !in sessionAllowedPopupHosts && mode == PopupBlockMode.ASK ->
                                            callbacks?.onPopupPermissionRequested?.invoke(tabId, target, targetHost)
                                        else -> callbacks?.onOpenNewTabUrl(target, isIncognito)
                                    }
                                    childView?.let { wv ->
                                        wv.post { destroyWebViewSafely(wv, clearData = isIncognito) }
                                    }
                                }
                                return true
                            }
                        }
                    }
                    transport.webView = tempWebView
                    resultMsg.sendToTarget()
                    // Safety cleanup if JS never issues a navigation URL
                    tempWebView.postDelayed({ destroyWebViewSafely(tempWebView, clearData = isIncognito) }, 4000L)
                    return true
                }
                return false
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun applySettingsToWebView(
        webView: WebView,
        settings: BrowserSettings,
        isIncognito: Boolean,
        desktopMode: Boolean
    ) {
        webView.settings.apply {
            javaScriptEnabled = settings.javascriptEnabled
            // DOM Storage is required by modern HTML5 & YouTube/streaming video players
            domStorageEnabled = true
            databaseEnabled = !isIncognito
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = false
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = settings.popupBlockMode != PopupBlockMode.AUTO_BLOCK
            loadsImagesAutomatically = true
            blockNetworkImage = settings.blockImagesEnabled
            textZoom = settings.textZoomPercent
            mixedContentMode = if (settings.httpsOnlyMode) {
                WebSettings.MIXED_CONTENT_NEVER_ALLOW
            } else {
                WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }
            cacheMode = if (isIncognito) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT

            // Security hardening: disable unsafe local file access while preserving content media playback
            allowFileAccess = false
            allowContentAccess = true
            @Suppress("DEPRECATION")
            allowFileAccessFromFileURLs = false
            @Suppress("DEPRECATION")
            allowUniversalAccessFromFileURLs = false

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                safeBrowsingEnabled = true
            }
        }

        if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)) {
            runCatching { WebSettingsCompat.setSafeBrowsingEnabled(webView.settings, true) }
        }

        applyUserAgent(webView, desktopMode)

        runCatching {
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(settings.cookiesEnabled)
            cookieManager.setAcceptThirdPartyCookies(
                webView,
                settings.cookiesEnabled && settings.thirdPartyCookiesEnabled && !isIncognito
            )
            cookieManager.flush()
        }

        applyDarkModeToWebView(webView, effectiveWebsiteDarkMode)
    }

    @Suppress("DEPRECATION")
    private fun applyDarkModeToWebView(webView: WebView, darkEnabled: Boolean) {
        webView.setBackgroundColor(
            if (darkEnabled) android.graphics.Color.parseColor("#09090B")
            else android.graphics.Color.WHITE
        )

        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            runCatching {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, darkEnabled)
            }
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
            runCatching {
                WebSettingsCompat.setForceDark(
                    webView.settings,
                    if (darkEnabled) WebSettingsCompat.FORCE_DARK_ON else WebSettingsCompat.FORCE_DARK_OFF
                )
            }
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK_STRATEGY)) {
            runCatching {
                WebSettingsCompat.setForceDarkStrategy(
                    webView.settings,
                    WebSettingsCompat.DARK_STRATEGY_PREFER_WEB_THEME_OVER_USER_AGENT_DARKENING
                )
            }
        }
    }

    private fun injectBuiltInExtensions(webView: WebView, pageUrl: String?) {
        if (pageUrl.isNullOrBlank()) return
        if (!pageUrl.startsWith("http://", ignoreCase = true) && !pageUrl.startsWith("https://", ignoreCase = true)) return
        val js = NovaExtensionEngine.buildBuiltInExtensionJs(
            enabledBuiltIns = currentSettings.enabledBuiltInExtensions,
            pageUrl = pageUrl
        )
        runCatching { webView.evaluateJavascript(js, null) }
    }

    private fun injectUserExtensions(webView: WebView, pageUrl: String?, atStart: Boolean) {
        if (pageUrl.isNullOrBlank()) return
        val matching = currentSettings.userExtensions.filter { ext ->
            ext.enabled && ext.runAtDocumentStart == atStart && NovaExtensionEngine.matchesUrl(ext, pageUrl)
        }
        matching.forEach { ext ->
            runCatching {
                webView.evaluateJavascript(NovaExtensionEngine.buildUserExtensionJs(ext), null)
            }
        }
    }

    private fun injectBackgroundMediaScript(webView: WebView, tabId: String, pageUrl: String?) {
        val current = pageUrl ?: currentPageUrls[tabId].orEmpty()
        if (!current.startsWith("http://", ignoreCase = true) && !current.startsWith("https://", ignoreCase = true)) return
        val bgAllowed = isBackgroundAudioAllowedForUrl(current)
        val js = """
            (function() {
                try {
                    window.__novaBgAudioAllowed = $bgAllowed;
                    if (window.__novaMediaBridgeBound) return;
                    window.__novaMediaBridgeBound = true;
                    window.__novaManualPaused = false;
                    var lastBgEventAt = 0;
                    var lastReportAt = 0;

                    var origHiddenDesc = Object.getOwnPropertyDescriptor(Document.prototype, 'hidden') ||
                        Object.getOwnPropertyDescriptor(document, 'hidden');
                    var origVisDesc = Object.getOwnPropertyDescriptor(Document.prototype, 'visibilityState') ||
                        Object.getOwnPropertyDescriptor(document, 'visibilityState');
                    var origHasFocus = Document.prototype.hasFocus;

                    try {
                        Object.defineProperty(document, 'hidden', {
                            configurable: true,
                            get: function() {
                                if (window.__novaBgAudioAllowed) return false;
                                return origHiddenDesc && origHiddenDesc.get ? origHiddenDesc.get.call(document) : false;
                            }
                        });
                        Object.defineProperty(document, 'webkitHidden', {
                            configurable: true,
                            get: function() {
                                return document.hidden;
                            }
                        });
                        Object.defineProperty(document, 'visibilityState', {
                            configurable: true,
                            get: function() {
                                if (window.__novaBgAudioAllowed) return 'visible';
                                return origVisDesc && origVisDesc.get ? origVisDesc.get.call(document) : 'visible';
                            }
                        });
                        if (origHasFocus) {
                            document.hasFocus = function() {
                                if (window.__novaBgAudioAllowed) return true;
                                return origHasFocus.call(document);
                            };
                        }
                    } catch (e) {}

                    ['visibilitychange', 'webkitvisibilitychange', 'pagehide', 'freeze', 'blur'].forEach(function(evName) {
                        window.addEventListener(evName, function(e) {
                            lastBgEventAt = Date.now();
                            if (window.__novaBgAudioAllowed) {
                                e.stopImmediatePropagation();
                            }
                        }, true);
                        document.addEventListener(evName, function(e) {
                            lastBgEventAt = Date.now();
                            if (window.__novaBgAudioAllowed) {
                                e.stopImmediatePropagation();
                            }
                        }, true);
                    });

                    function reportMediaState() {
                        if (!window.__novaMediaBridge) return;
                        var list = document.querySelectorAll('video, audio');
                        var anyAudiblePlaying = false;
                        var activeMedia = null;
                        for (var i = 0; i < list.length; i++) {
                            var m = list[i];
                            if (!m.paused && !m.ended && !m.muted && (m.readyState >= 1 || m.currentTime > 0)) {
                                anyAudiblePlaying = true;
                                activeMedia = m;
                                break;
                            }
                            if (!activeMedia && m.currentTime > 0 && !m.ended) {
                                activeMedia = m;
                            }
                        }
                        var posMs = activeMedia && isFinite(activeMedia.currentTime) ? Math.floor(activeMedia.currentTime * 1000) : 0;
                        var durMs = activeMedia && isFinite(activeMedia.duration) && activeMedia.duration > 0 ? Math.floor(activeMedia.duration * 1000) : 0;
                        window.__novaMediaBridge.onPlaybackState(
                            window.location.href || '',
                            document.title || '',
                            anyAudiblePlaying,
                            posMs,
                            durMs
                        );
                    }

                    ['play', 'playing', 'canplay', 'loadeddata', 'loadedmetadata', 'seeked', 'pause', 'ended', 'emptied', 'volumechange'].forEach(function(ev) {
                        document.addEventListener(ev, function(e) {
                            var target = e && e.target;
                            if (!target || (target.tagName !== 'VIDEO' && target.tagName !== 'AUDIO')) return;
                            if (ev === 'play' || ev === 'playing') {
                                window.__novaManualPaused = false;
                            } else if (ev === 'pause' && window.__novaBgAudioAllowed && !window.__novaManualPaused) {
                                if (Date.now() - lastBgEventAt < 900 && !target.ended && !target.muted) {
                                    setTimeout(function() {
                                        try {
                                            if (target.paused && !target.ended && window.__novaBgAudioAllowed && !window.__novaManualPaused) {
                                                var p = target.play();
                                                if (p && p.catch) p.catch(function(){});
                                            }
                                        } catch (err) {}
                                    }, 120);
                                }
                            }
                            reportMediaState();
                        }, true);
                    });

                    document.addEventListener('timeupdate', function(e) {
                        var target = e && e.target;
                        if (!target || (target.tagName !== 'VIDEO' && target.tagName !== 'AUDIO')) return;
                        var now = Date.now();
                        if (now - lastReportAt >= 800) {
                            lastReportAt = now;
                            reportMediaState();
                        }
                    }, true);

                    reportMediaState();
                    setTimeout(reportMediaState, 400);
                } catch (e) {}
            })();
        """.trimIndent()
        runCatching { webView.evaluateJavascript(js, null) }
    }

    private inner class NovaMediaJsBridge(
        private val tabId: String
    ) {
        @JavascriptInterface
        fun onPlaybackState(url: String?, title: String?, playing: Boolean, positionMs: Long, durationMs: Long) {
            val host = UrlResolver.extractHost(url ?: currentPageUrls[tabId]).removePrefix("www.")
            if (host.isBlank()) return
            val cleanTitle = title?.trim().orEmpty().ifBlank { host }
            mainHandler.post {
                val safePos = positionMs.coerceAtLeast(0L)
                val safeDur = durationMs.coerceAtLeast(0L)
                if (playing) {
                    activeAudioTabs[tabId] = host to cleanTitle
                    lastActiveAudioTabId = tabId
                    lastMediaProgress[tabId] = Triple(true, safePos, safeDur)
                } else {
                    lastMediaProgress[tabId] = Triple(false, safePos, safeDur)
                    if (lastActiveAudioTabId != tabId) {
                        activeAudioTabs.remove(tabId)
                    }
                }
                callbacks?.onMediaPlaybackChanged?.invoke(tabId, host, cleanTitle, playing, safePos, safeDur)
            }
        }
    }

    /**
     * Ensures HTML5 video thumbnails play inline smoothly when tapped (instead of opening a static
     * poster image or hijacking playback), with full inline + fullscreen controls support.
     */
    private fun injectInlineVideoHelperScript(webView: WebView, pageUrl: String?) {
        if (pageUrl.isNullOrBlank()) return
        if (!pageUrl.startsWith("http://", ignoreCase = true) && !pageUrl.startsWith("https://", ignoreCase = true)) return
        val js = """
            (function() {
                try {
                    if (window.__novaVideoHelperBound) return;
                    window.__novaVideoHelperBound = true;

                    function tuneVideos(scope) {
                        var vids = (scope || document).querySelectorAll('video');
                        for (var i = 0; i < vids.length; i++) {
                            var v = vids[i];
                            v.setAttribute('playsinline', '');
                            v.setAttribute('webkit-playsinline', '');
                            if (!v.playsInline) v.playsInline = true;
                        }
                    }

                    tuneVideos(document);

                    // When user taps a poster/thumbnail sitting directly over a <video>, start playback cleanly
                    document.addEventListener('click', function(e) {
                        try {
                            var target = e.target;
                            if (!target || target.tagName !== 'IMG') return;
                            var link = target.closest('a[href]');
                            if (link) {
                                var href = (link.getAttribute('href') || '').toLowerCase();
                                if (/\.(jpg|jpeg|png|webp|gif)(\?.*)?$/.test(href)) {
                                    var wrap = target.closest('div, figure, section, article, .video, [class*="video"], [class*="player"]');
                                    var hiddenVid = wrap ? wrap.querySelector('video') : null;
                                    if (hiddenVid) {
                                        e.preventDefault();
                                        hiddenVid.setAttribute('controls', 'controls');
                                        hiddenVid.playsInline = true;
                                        var p = hiddenVid.play();
                                        if (p && p.catch) p.catch(function(){});
                                    }
                                }
                            }
                        } catch (err) {}
                    }, true);

                    if (document.body && typeof MutationObserver !== 'undefined') {
                        var mo = new MutationObserver(function(muts) {
                            for (var m = 0; m < muts.length; m++) {
                                var nodes = muts[m].addedNodes;
                                for (var n = 0; n < nodes.length; n++) {
                                    if (nodes[n].nodeType === 1) {
                                        if (nodes[n].tagName === 'VIDEO') {
                                            nodes[n].setAttribute('playsinline', '');
                                            nodes[n].setAttribute('webkit-playsinline', '');
                                        } else if (nodes[n].querySelectorAll) {
                                            tuneVideos(nodes[n]);
                                        }
                                    }
                                }
                            }
                        });
                        mo.observe(document.body, { childList: true, subtree: true });
                    }
                } catch (e) {}
            })();
        """.trimIndent()
        runCatching { webView.evaluateJavascript(js, null) }
    }

    private fun isSafeAuthHost(host: String): Boolean {
        val normalized = host.trim().lowercase().trimEnd('.')
        if (normalized.isEmpty()) return false
        val exactAuthHosts = setOf(
            "accounts.google.com",
            "accounts.youtube.com",
            "appleid.apple.com",
            "login.live.com",
            "login.microsoftonline.com",
            "github.com",
            "discord.com",
            "facebook.com",
            "m.facebook.com",
            "www.facebook.com",
            "x.com",
            "api.twitter.com",
            "paypal.com",
            "www.paypal.com",
            "checkout.stripe.com",
            "api.razorpay.com"
        )
        if (exactAuthHosts.contains(normalized)) return true
        return normalized.startsWith("accounts.") ||
            normalized.startsWith("auth.") ||
            normalized.startsWith("login.") ||
            normalized.startsWith("oauth.") ||
            normalized.startsWith("sso.") ||
            normalized.startsWith("signin.") ||
            normalized.contains(".oauth.") ||
            normalized.endsWith(".auth0.com") ||
            normalized.endsWith(".okta.com")
    }

    private fun isSameBrandFamily(hostA: String, hostB: String): Boolean {
        fun family(raw: String): String {
            val h = raw.trim().lowercase().removePrefix("www.").removePrefix("m.")
            return when {
                h == "google.com" || h.startsWith("google.") || h.contains(".google.") ||
                    h == "youtu.be" || h == "youtube.com" || h.endsWith(".youtube.com") ||
                    h.endsWith("gstatic.com") || h.endsWith("googleusercontent.com") -> "google"
                h == "amazon.com" || h.startsWith("amazon.") || h.contains(".amazon.") ||
                    h == "amzn.to" || h == "amzn.in" -> "amazon"
                h == "twitter.com" || h.endsWith(".twitter.com") ||
                    h == "x.com" || h.endsWith(".x.com") || h == "t.co" -> "x"
                h == "facebook.com" || h.endsWith(".facebook.com") ||
                    h == "fb.com" || h == "fb.watch" -> "meta"
                h == "instagram.com" || h.endsWith(".instagram.com") ||
                    h == "cdninstagram.com" || h.endsWith(".cdninstagram.com") -> "instagram"
                h == "reddit.com" || h.endsWith(".reddit.com") || h == "redd.it" -> "reddit"
                h == "wikipedia.org" || h.endsWith(".wikipedia.org") -> "wikipedia"
                else -> ""
            }
        }
        val fA = family(hostA)
        val fB = family(hostB)
        return fA.isNotEmpty() && fA == fB
    }

    /**
     * Blocks YouTube pre-roll/mid-roll/feed ads by pruning player ad JSON payloads,
     * hiding ad slots via CSS, and safely skipping any active ad playback fallback
     * without interfering with organic video playback or controls.
     */
    private fun injectYouTubeAdBlockerScript(webView: WebView, pageUrl: String?) {
        if (!currentSettings.adBlockEnabled) return
        val host = runCatching { android.net.Uri.parse(pageUrl)?.host?.lowercase()?.trimEnd('.') }.getOrNull().orEmpty()
        if (host != "youtube.com" && !host.endsWith(".youtube.com") && host != "youtu.be") return
        if (adBlockEngine.isHostAllowlisted(host)) return

        val js = """
            (function() {
                function ensureStyle() {
                    var styleId = 'nova-yt-ad-hide';
                    if (document.getElementById(styleId)) return;
                    var style = document.createElement('style');
                    style.id = styleId;
                    style.textContent =
                        'ytd-ad-slot-renderer, ytd-banner-promo-renderer, ytd-video-masthead-ad-v3-renderer,' +
                        ' ytd-primetime-promo-renderer, ytd-statement-banner-renderer, ytd-in-feed-ad-layout-renderer,' +
                        ' ytd-display-ad-renderer, ytd-promoted-sparkles-web-renderer, ytd-promoted-sparkles-text-search-renderer,' +
                        ' ytd-action-companion-ad-renderer, ytd-companion-slot-renderer,' +
                        ' ytm-promoted-sparkles-web-renderer, ytm-promoted-sparkles-text-search-renderer,' +
                        ' ytm-companion-ad-renderer, ytm-promoted-video-renderer, ytm-ad-slot-renderer, ad-slot-renderer,' +
                        ' #masthead-ad, #player-ads, .ytp-ad-overlay-container, .ytp-ad-image-overlay,' +
                        ' .ytp-ad-text-overlay, .ytp-ad-action-interstitial, ytm-mealbar-promo-renderer,' +
                        ' ytd-rich-item-renderer:has(ytd-ad-slot-renderer),' +
                        ' ytm-rich-item-renderer:has(ytm-ad-slot-renderer),' +
                        ' ytd-reel-video-renderer:has(ytd-ad-slot-renderer) {' +
                        ' display: none !important; visibility: hidden !important; height: 0 !important; min-height: 0 !important; }' +
                        ' .html5-video-player.ad-showing .ytp-ad-player-overlay,' +
                        ' .html5-video-player.ad-showing .ytp-ad-player-overlay-layout { opacity: 0 !important; }';
                    var target = document.head || document.documentElement;
                    if (target) target.appendChild(style);
                }

                function pruneAds(root) {
                    if (!root || typeof root !== 'object') return root;
                    var keys = ['adPlacements', 'playerAds', 'adSlots', 'adBreakHeartbeatParams'];
                    var stack = [root];
                    var seen = typeof Set === 'function' ? new Set() : null;
                    var steps = 0;
                    while (stack.length > 0 && steps < 400) {
                        steps++;
                        var cur = stack.pop();
                        if (!cur || typeof cur !== 'object') continue;
                        if (seen) {
                            if (seen.has(cur)) continue;
                            seen.add(cur);
                        }
                        for (var i = 0; i < keys.length; i++) {
                            var k = keys[i];
                            if (Object.prototype.hasOwnProperty.call(cur, k)) {
                                if (Array.isArray(cur[k])) {
                                    cur[k] = [];
                                } else {
                                    delete cur[k];
                                }
                            }
                        }
                        if (cur.playerResponse && typeof cur.playerResponse === 'object') {
                            stack.push(cur.playerResponse);
                        }
                        if (Array.isArray(cur)) {
                            for (var a = 0; a < cur.length && a < 12; a++) {
                                if (cur[a] && typeof cur[a] === 'object') stack.push(cur[a]);
                            }
                        }
                    }
                    return root;
                }

                function skipActiveAd() {
                    var player = document.querySelector('.html5-video-player.ad-showing, .html5-video-player.ad-interrupting');
                    var video = document.querySelector('.html5-video-player video, video.html5-main-video');
                    if (player && video) {
                        var skipBtn = document.querySelector(
                            '.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button, ' +
                            'button[id^="skip-button"], .ytp-ad-skip-button-container button, .ytm-skip-ad-button'
                        );
                        if (skipBtn && typeof skipBtn.click === 'function') {
                            skipBtn.click();
                        }
                        if (window.__novaAdMutedByUs === undefined) {
                            window.__novaAdWasMuted = !!video.muted;
                            window.__novaAdMutedByUs = true;
                        }
                        video.muted = true;
                        if (isFinite(video.duration) && video.duration > 0.35 && video.currentTime < video.duration - 0.15) {
                            video.currentTime = video.duration;
                        }
                        if (video.playbackRate < 8) {
                            video.playbackRate = 16;
                        }
                    } else if (video && window.__novaAdMutedByUs) {
                        video.muted = !!window.__novaAdWasMuted;
                        if (video.playbackRate > 4) {
                            video.playbackRate = 1;
                        }
                        window.__novaAdMutedByUs = undefined;
                    }
                    var enforcement = document.querySelector('ytd-enforcement-message-view-model');
                    if (enforcement) {
                        var dialog = enforcement.closest('tp-yt-paper-dialog');
                        if (dialog) dialog.style.display = 'none';
                        enforcement.style.display = 'none';
                        if (video && video.paused) {
                            try { video.play(); } catch (e) {}
                        }
                    }
                }

                ensureStyle();
                try {
                    if (window.ytInitialPlayerResponse) pruneAds(window.ytInitialPlayerResponse);
                } catch (e) {}

                if (window.__novaYtShieldActive) {
                    skipActiveAd();
                    return;
                }
                window.__novaYtShieldActive = true;

                try {
                    var origParse = JSON.parse;
                    JSON.parse = function(text, reviver) {
                        var parsed = origParse.apply(this, arguments);
                        if (parsed && typeof parsed === 'object') {
                            if ('adPlacements' in parsed || 'playerAds' in parsed || 'adSlots' in parsed || 'playerResponse' in parsed) {
                                pruneAds(parsed);
                            }
                        }
                        return parsed;
                    };
                } catch (e) {}

                try {
                    if (typeof Response !== 'undefined' && Response.prototype && Response.prototype.json) {
                        var origJson = Response.prototype.json;
                        Response.prototype.json = function() {
                            return origJson.apply(this, arguments).then(function(data) {
                                return pruneAds(data);
                            });
                        };
                    }
                } catch (e) {}

                try {
                    var storedPlayerResp = window.ytInitialPlayerResponse ? pruneAds(window.ytInitialPlayerResponse) : undefined;
                    Object.defineProperty(window, 'ytInitialPlayerResponse', {
                        configurable: true,
                        get: function() { return storedPlayerResp; },
                        set: function(v) { storedPlayerResp = pruneAds(v); }
                    });
                } catch (e) {}

                window.addEventListener('yt-navigate-finish', function() {
                    ensureStyle();
                    try {
                        if (window.ytInitialPlayerResponse) pruneAds(window.ytInitialPlayerResponse);
                    } catch (e) {}
                    skipActiveAd();
                }, true);

                setInterval(skipActiveAd, 350);
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    /**
     * Prevents WebRTC ICE/STUN requests from exposing the device's real IP while Multi-Country
     * Onion VPN is active.
     */
    private fun injectWebRtcLeakGuard(webView: WebView, guardEnabled: Boolean) {
        if (!guardEnabled) return
        val js = """
            (function() {
                try {
                    if (window.__novaWebRtcGuarded) return;
                    window.__novaWebRtcGuarded = true;
                    var blocked = function() {
                        throw new DOMException('WebRTC disabled by Nova Privacy VPN', 'NotAllowedError');
                    };
                    ['RTCPeerConnection', 'webkitRTCPeerConnection', 'mozRTCPeerConnection'].forEach(function(name) {
                        if (name in window) {
                            try {
                                Object.defineProperty(window, name, {
                                    configurable: true,
                                    writable: false,
                                    value: blocked
                                });
                            } catch (e) {
                                window[name] = blocked;
                            }
                        }
                    });
                } catch (e) {}
            })();
        """.trimIndent()
        runCatching { webView.evaluateJavascript(js, null) }
    }

    /**
     * Dynamically adapts full-bleed WebView top & bottom safe-area padding to the user's
     * Top Bar & Bottom Bar visibility preferences, updating in-place without reloading.
     */
    private fun injectCosmeticAdHideCss(webView: WebView, pageUrl: String?) {
        val pageHost = UrlResolver.extractHost(pageUrl).removePrefix("www.")
        val active = currentSettings.adBlockEnabled &&
            (pageHost.isBlank() || !adBlockEngine.isHostAllowlisted(pageHost))
        val js = if (!active) {
            """
            (function() {
                var el = document.getElementById('__nova_cosmetic_ad_hide__');
                if (el) el.remove();
            })();
            """.trimIndent()
        } else {
            """
            (function() {
                try {
                    var id = '__nova_cosmetic_ad_hide__';
                    var s = document.getElementById(id);
                    if (!s) {
                        s = document.createElement('style');
                        s.id = id;
                        s.textContent =
                            'ins.adsbygoogle, [data-ad-slot], [data-ad-client], ' +
                            'div[id^="div-gpt-ad"], iframe[id^="google_ads_iframe"], ' +
                            'iframe[src*="doubleclick.net"], iframe[src*="googlesyndication.com"], ' +
                            '.OUTBRAIN, [id^="taboola-"], .taboola-container, amp-ad, amp-sticky-ad { ' +
                            'display: none !important; height: 0 !important; min-height: 0 !important; ' +
                            'visibility: hidden !important; pointer-events: none !important; }';
                        (document.head || document.documentElement).appendChild(s);
                    }
                } catch (e) {}
            })();
            """.trimIndent()
        }
        runCatching { webView.evaluateJavascript(js, null) }
    }

    private fun injectFloatingGlassSafeInsets(webView: WebView) {
        // TopLiquidOmnibox sits in a dedicated steady 56dp inset above the WebView container,
        // so pages do not need extra top body padding (which breaks fixed headers like YouTube).
        val topPadCss = "0px"
        val scrollPadTopCss = if (currentSettings.showTopBar) "12px" else "8px"
        val bottomPadCss = if (currentSettings.showBottomBar) "84px" else "0px"
        val js = """
            (function() {
                try {
                    var id = '__nova_floating_safe_insets__';
                    var body = document.body;
                    if (!body) return;
                    var cs = getComputedStyle(body);
                    // Do not shift full-viewport locked web apps or video players
                    if (cs.overflowY === 'hidden' && document.documentElement.scrollHeight <= window.innerHeight + 20) {
                        var existingLocked = document.getElementById(id);
                        if (existingLocked) existingLocked.remove();
                        return;
                    }
                    var style = document.getElementById(id);
                    if (!style) {
                        style = document.createElement('style');
                        style.id = id;
                        (document.head || document.documentElement).appendChild(style);
                    }
                    // WebView container already starts below the Android status bar; apply subtle
                    // page-background top padding for the compact 44dp Liquid Glass pill with zero black gaps.
                    style.textContent =
                        'html { scroll-padding-top: $scrollPadTopCss !important; } ' +
                        'body { padding-top: $topPadCss !important; padding-bottom: $bottomPadCss !important; box-sizing: border-box !important; }';
                } catch (e) {}
            })();
        """.trimIndent()
        runCatching { webView.evaluateJavascript(js, null) }
    }

    /**
     * Video-safe Universal Dark Mode CSS + Smart Light-Surface Detector for ALL websites:
     * - NEVER uses `html { filter: invert(...) }` (which breaks HTML5 <video> players & position: fixed).
     * - Detects light-background containers (including dynamic SPA divs, cards, modals, menus, popups)
     *   and darkens them via MutationObserver so bright white patches never remain in Dark Mode.
     * - Leaves <video>, <audio>, <img>, <canvas>, <svg>, and <iframe> 100% untouched.
     */
    private fun injectUniversalDarkModeScript(webView: WebView, darkEnabled: Boolean) {
        val js = if (!darkEnabled) {
            """
            (function() {
                if (window.__novaDarkObserver) {
                    window.__novaDarkObserver.disconnect();
                    window.__novaDarkObserver = null;
                }
                var existing = document.getElementById('__nova_universal_dark_mode__');
                if (existing) existing.remove();
                var meta = document.getElementById('__nova_color_scheme_meta__');
                if (meta) meta.remove();
                if (document.documentElement) {
                    document.documentElement.removeAttribute('data-nova-dark');
                }
                document.querySelectorAll('[data-nova-dark-surface],[data-nova-dark-scanned]').forEach(function(el) {
                    el.removeAttribute('data-nova-dark-surface');
                    el.removeAttribute('data-nova-dark-scanned');
                });
            })();
            """.trimIndent()
        } else {
            """
            (function() {
                try {
                    var styleId = '__nova_universal_dark_mode__';
                    var root = document.documentElement;
                    if (!root) return;

                    if (!document.getElementById('__nova_color_scheme_meta__')) {
                        var meta = document.createElement('meta');
                        meta.id = '__nova_color_scheme_meta__';
                        meta.name = 'color-scheme';
                        meta.content = 'dark';
                        (document.head || root).appendChild(meta);
                    }

                    function parseRgbLum(bg) {
                        if (!bg || bg === 'transparent' || bg === 'rgba(0, 0, 0, 0)') return null;
                        var m = bg.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)(?:,\s*([\d.]+))?/);
                        if (!m) return null;
                        var alpha = m[4] !== undefined ? parseFloat(m[4]) : 1;
                        if (alpha < 0.12) return null;
                        var r = parseInt(m[1], 10) / 255;
                        var g = parseInt(m[2], 10) / 255;
                        var b = parseInt(m[3], 10) / 255;
                        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
                    }

                    function ensureDarkStyleAndRoot() {
                        var body = document.body;
                        var bodyLum = body ? parseRgbLum(getComputedStyle(body).backgroundColor) : null;
                        var rootLum = parseRgbLum(getComputedStyle(root).backgroundColor);
                        var baseLum = bodyLum !== null ? bodyLum : rootLum;

                        if (!document.getElementById(styleId)) {
                            var style = document.createElement('style');
                            style.id = styleId;
                            style.textContent =
                                ':root { color-scheme: dark !important; } ' +
                                'html[data-nova-dark="1"], html[data-nova-dark="1"] body { background-color: #09090B !important; color: #FAFAFA !important; } ' +
                                'html[data-nova-dark="1"] [data-nova-dark-surface="1"] { ' +
                                '  background-color: #141418 !important; color: #FAFAFA !important; border-color: rgba(255,255,255,0.12) !important; ' +
                                '} ' +
                                'html[data-nova-dark="1"] [data-nova-dark-surface="1"] * { color: #F4F4F5 !important; border-color: rgba(255,255,255,0.10) !important; } ' +
                                'html[data-nova-dark="1"] [data-nova-dark-surface="1"] a, html[data-nova-dark="1"] a { color: #93C5FD !important; } ' +
                                'html[data-nova-dark="1"] main, html[data-nova-dark="1"] article, html[data-nova-dark="1"] section, ' +
                                'html[data-nova-dark="1"] header, html[data-nova-dark="1"] nav, html[data-nova-dark="1"] footer, ' +
                                'html[data-nova-dark="1"] aside, html[data-nova-dark="1"] table, html[data-nova-dark="1"] tr, ' +
                                'html[data-nova-dark="1"] td, html[data-nova-dark="1"] th, html[data-nova-dark="1"] dialog { ' +
                                '  border-color: rgba(255,255,255,0.12) !important; ' +
                                '} ' +
                                'html[data-nova-dark="1"] p, html[data-nova-dark="1"] h1, html[data-nova-dark="1"] h2, html[data-nova-dark="1"] h3, ' +
                                'html[data-nova-dark="1"] h4, html[data-nova-dark="1"] h5, html[data-nova-dark="1"] h6, ' +
                                'html[data-nova-dark="1"] li, html[data-nova-dark="1"] label { color: #F4F4F5 !important; } ' +
                                'html[data-nova-dark="1"] input, html[data-nova-dark="1"] textarea, html[data-nova-dark="1"] select, ' +
                                'html[data-nova-dark="1"] [contenteditable="true"], html[data-nova-dark="1"] [role="listbox"], ' +
                                'html[data-nova-dark="1"] [role="combobox"], html[data-nova-dark="1"] .UUbT9, ' +
                                'html[data-nova-dark="1"] .aajZCb, html[data-nova-dark="1"] .sbct { ' +
                                '  background-color: #18181B !important; color: #FAFAFA !important; border-color: rgba(255,255,255,0.18) !important; ' +
                                '} ' +
                                'html[data-nova-dark="1"] video, html[data-nova-dark="1"] audio, html[data-nova-dark="1"] img, ' +
                                'html[data-nova-dark="1"] picture, html[data-nova-dark="1"] canvas, html[data-nova-dark="1"] svg, html[data-nova-dark="1"] iframe { ' +
                                '  filter: none !important; ' +
                                '}';
                            (document.head || root).appendChild(style);
                        }

                        if (baseLum === null || baseLum >= 0.34) {
                            root.setAttribute('data-nova-dark', '1');
                        }
                    }

                    function checkAndDarken(el) {
                        if (!el || el.nodeType !== 1) return;
                        if (el.hasAttribute('data-nova-dark-scanned') || el.hasAttribute('data-nova-dark-surface')) return;
                        el.setAttribute('data-nova-dark-scanned', '1');
                        var cs = getComputedStyle(el);
                        var lum = parseRgbLum(cs.backgroundColor);
                        var bgImg = cs.backgroundImage || '';
                        if (lum !== null && lum > 0.42 && bgImg.indexOf('url(') === -1) {
                            el.setAttribute('data-nova-dark-surface', '1');
                            root.setAttribute('data-nova-dark', '1');
                        }
                    }

                    var selector = 'div, section, article, aside, header, nav, footer, main, ul, ol, li, form, fieldset, table, td, th, pre, code, blockquote, details, summary, dialog, button, [role="dialog"], [role="menu"], [role="listbox"], [role="banner"]';
                    function scanRoot(scopeNode) {
                        if (!scopeNode || scopeNode.nodeType !== 1) return;
                        checkAndDarken(scopeNode);
                        var candidates = scopeNode.querySelectorAll(selector);
                        var limit = Math.min(candidates.length, 320);
                        for (var i = 0; i < limit; i++) {
                            checkAndDarken(candidates[i]);
                        }
                    }

                    ensureDarkStyleAndRoot();
                    if (document.body) {
                        scanRoot(document.body);
                        setTimeout(function() {
                            ensureDarkStyleAndRoot();
                            scanRoot(document.body);
                        }, 350);
                    }

                    if (!window.__novaDarkObserver && document.body) {
                        var pendingNodes = [];
                        var timerId = 0;
                        window.__novaDarkObserver = new MutationObserver(function(mutations) {
                            for (var m = 0; m < mutations.length && pendingNodes.length < 40; m++) {
                                var added = mutations[m].addedNodes;
                                for (var n = 0; n < added.length && pendingNodes.length < 40; n++) {
                                    if (added[n].nodeType === 1) pendingNodes.push(added[n]);
                                }
                            }
                            if (pendingNodes.length === 0 || timerId) return;
                            timerId = setTimeout(function() {
                                timerId = 0;
                                var batch = pendingNodes.splice(0, 40);
                                for (var b = 0; b < batch.length; b++) {
                                    scanRoot(batch[b]);
                                }
                            }, 16);
                        });
                        window.__novaDarkObserver.observe(document.body, { childList: true, subtree: true });
                    }
                } catch (e) {}
            })();
            """.trimIndent()
        }
        runCatching { webView.evaluateJavascript(js, null) }
    }

    fun resolveJsNotificationPermission(tabId: String, callbackId: String, granted: Boolean) {
        val wv = synchronized(webViewLock) { webViews[tabId] } ?: return
        val js = "window.__novaResolveNotifyPerm && window.__novaResolveNotifyPerm(${JSONObject.quote(callbackId)}, $granted);"
        runCatching { wv.evaluateJavascript(js, null) }
    }

    private fun injectNotificationBridgeScript(webView: WebView, tabId: String, isIncognito: Boolean) {
        val currentUrl = currentPageUrls[tabId].orEmpty()
        if (!currentUrl.startsWith("http://") && !currentUrl.startsWith("https://")) return
        val js = """
            (function() {
                try {
                    if (window.__novaNotifyPatched) return;
                    window.__novaNotifyPatched = true;
                    window.__novaNotifyCallbacks = {};
                    window.__novaResolveNotifyPerm = function(id, granted) {
                        var cb = window.__novaNotifyCallbacks[id];
                        if (cb) {
                            delete window.__novaNotifyCallbacks[id];
                            cb(granted ? 'granted' : 'denied');
                        }
                    };
                    var isIncog = $isIncognito;
                    function NovaWebNotification(title, options) {
                        var opts = options || {};
                        if (!isIncog && window.__novaNotifyBridge) {
                            window.__novaNotifyBridge.showNotification(window.location.href, String(title || ''), String(opts.body || ''));
                        }
                    }
                    Object.defineProperty(NovaWebNotification, 'permission', {
                        get: function() {
                            if (isIncog || !window.__novaNotifyBridge) return 'denied';
                            return window.__novaNotifyBridge.getPermissionState(window.location.href) || 'default';
                        }
                    });
                    NovaWebNotification.requestPermission = function(legacyCb) {
                        return new Promise(function(resolve) {
                            if (isIncog || !window.__novaNotifyBridge) {
                                if (typeof legacyCb === 'function') legacyCb('denied');
                                resolve('denied');
                                return;
                            }
                            var state = window.__novaNotifyBridge.getPermissionState(window.location.href);
                            if (state === 'granted' || state === 'denied') {
                                if (typeof legacyCb === 'function') legacyCb(state);
                                resolve(state);
                                return;
                            }
                            var id = 'np_' + Date.now() + '_' + Math.floor(Math.random() * 100000);
                            window.__novaNotifyCallbacks[id] = function(res) {
                                if (typeof legacyCb === 'function') legacyCb(res);
                                resolve(res);
                            };
                            window.__novaNotifyBridge.requestPermission(window.location.href, id);
                        });
                    };
                    window.Notification = NovaWebNotification;
                } catch (e) {}
            })();
        """.trimIndent()
        runCatching { webView.evaluateJavascript(js, null) }
    }

    private inner class NovaNotifyJsBridge(
        private val isIncognito: Boolean
    ) {
        @JavascriptInterface
        fun getPermissionState(url: String?): String {
            if (isIncognito) return "denied"
            val host = UrlResolver.extractHost(url).removePrefix("www.")
            if (host.isBlank()) return "denied"
            return when (callbacks?.getSiteNotificationAllowed(host)) {
                true -> "granted"
                false -> "denied"
                null -> "default"
            }
        }

        @JavascriptInterface
        fun requestPermission(url: String?, callbackId: String?) {
            val cbId = callbackId.orEmpty()
            if (isIncognito || url.isNullOrBlank()) {
                mainHandler.post {
                    snapshotWebViews().forEach { (id, _) ->
                        resolveJsNotificationPermission(id, cbId, false)
                    }
                }
                return
            }
            val host = UrlResolver.extractHost(url).removePrefix("www.")
            mainHandler.post {
                val matchingTabId = currentPageUrls.entries.firstOrNull {
                    UrlResolver.extractHost(it.value).removePrefix("www.") == host
                }?.key ?: lastResumedTabId.orEmpty()
                callbacks?.onSiteNotificationPermissionRequested(matchingTabId, url, host, cbId)
            }
        }

        @JavascriptInterface
        fun showNotification(url: String?, title: String?, body: String?) {
            if (isIncognito || url.isNullOrBlank()) return
            val host = UrlResolver.extractHost(url).removePrefix("www.")
            if (host.isBlank()) return
            mainHandler.post {
                callbacks?.onSiteNotificationPosted(host, title.orEmpty(), body.orEmpty(), url)
            }
        }
    }

    fun hasGoogleAuthCookies(): Boolean {
        val cm = runCatching { CookieManager.getInstance() }.getOrNull() ?: return false
        val combined = listOf(
            cm.getCookie("https://accounts.google.com").orEmpty(),
            cm.getCookie("https://www.google.com").orEmpty(),
            cm.getCookie("https://myaccount.google.com").orEmpty()
        ).joinToString("; ")
        return isGoogleAuthCookieHeader(combined)
    }

    fun clearGoogleAuthCookies() {
        runCatching {
            val cm = CookieManager.getInstance()
            val googleDomains = listOf(
                "https://accounts.google.com",
                "https://myaccount.google.com",
                "https://www.google.com",
                "https://google.com"
            )
            googleDomains.forEach { domainUrl ->
                val raw = cm.getCookie(domainUrl).orEmpty()
                raw.split(";").forEach { pair ->
                    val name = pair.substringBefore("=").trim()
                    if (name.isNotBlank()) {
                        cm.setCookie(domainUrl, "$name=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/")
                        cm.setCookie("https://.google.com", "$name=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Domain=.google.com; Path=/")
                    }
                }
            }
            cm.flush()
        }
        callbacks?.onGoogleWebAuthChanged(false, null, null)
    }

    private fun syncGoogleAuthSessionIfRelevant(webView: WebView, url: String) {
        val host = UrlResolver.extractHost(url)
        val isGoogleHost = host == "google.com" || host.endsWith(".google.com") || host == "youtube.com" || host.endsWith(".youtube.com")
        if (!isGoogleHost) return

        runCatching { CookieManager.getInstance().flush() }
        val signedIn = hasGoogleAuthCookies()
        if (!signedIn) {
            callbacks?.onGoogleWebAuthChanged(false, null, null)
            return
        }

        // Only inspect Google's own account identity elements on Google domains
        val js = """
            (function() {
                try {
                    var email = '';
                    var name = '';
                    var emailEl = document.querySelector('[data-email]');
                    if (emailEl) {
                        email = emailEl.getAttribute('data-email') || '';
                    }
                    if (!email) {
                        var m = (document.body ? document.body.innerText : '').match(/[a-zA-Z0-9._%+\-]+@[a-zA-Z0-9.\-]+\.[a-zA-Z]{2,}/);
                        if (m) email = m[0];
                    }
                    var nameEl = document.querySelector('[data-name]');
                    if (nameEl) name = nameEl.getAttribute('data-name') || '';
                    if (!name) {
                        var aria = document.querySelector('a[aria-label*="Google Account" i]');
                        if (aria) {
                            var label = aria.getAttribute('aria-label') || '';
                            var inner = label.replace(/.*Google Account\s*:\s*/i, '').trim();
                            var parenIdx = inner.indexOf('(');
                            if (parenIdx > 0) {
                                name = inner.substring(0, parenIdx).trim();
                                if (!email) {
                                    var emMatch = inner.match(/[a-zA-Z0-9._%+\-]+@[a-zA-Z0-9.\-]+\.[a-zA-Z]{2,}/);
                                    if (emMatch) email = emMatch[0];
                                }
                            }
                        }
                    }
                    return JSON.stringify({ email: email, name: name });
                } catch (e) {
                    return '{}';
                }
            })();
        """.trimIndent()

        runCatching {
            webView.evaluateJavascript(js) { rawJson ->
                val obj = runCatching {
                    val unwrapped = if (rawJson != null && rawJson.startsWith("\"")) {
                        org.json.JSONTokener(rawJson).nextValue()?.toString().orEmpty()
                    } else rawJson.orEmpty()
                    JSONObject(unwrapped)
                }.getOrNull()
                val email = obj?.optString("email")?.trim()?.takeIf { it.contains("@") }
                val name = obj?.optString("name")?.trim()?.takeIf { it.isNotBlank() }
                callbacks?.onGoogleWebAuthChanged(true, email, name)
            }
        }.onFailure {
            callbacks?.onGoogleWebAuthChanged(true, null, null)
        }
    }

    private fun applyUserAgent(webView: WebView, desktopMode: Boolean) {
        val defaultUa = WebSettings.getDefaultUserAgent(appContext)
        val targetUa = if (desktopMode) {
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
        } else {
            sanitizeBrowserUserAgent(defaultUa)
        }
        if (webView.settings.userAgentString != targetUa) {
            webView.settings.userAgentString = targetUa
        }
    }

    private fun handleExternalUri(view: WebView?, uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme.isBlank() || scheme == "file" || scheme == "content") {
            return true
        }
        return try {
            val intent = if (scheme == "intent") {
                Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).apply {
                    component = null
                    selector = null
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    flags = flags and (
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                            Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
                        ).inv()
                    if (`package` == appContext.packageName) {
                        `package` = null
                    }
                }
            } else {
                Intent(Intent.ACTION_VIEW, uri).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                }
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

            try {
                appContext.startActivity(intent)
            } catch (_: android.content.ActivityNotFoundException) {
                val fallback = if (scheme == "intent") intent.getStringExtra("browser_fallback_url") else null
                if (!fallback.isNullOrBlank() && (fallback.startsWith("http://") || fallback.startsWith("https://"))) {
                    view?.loadUrl(fallback)
                } else {
                    callbacks?.onExternalIntentError("No app installed to open $scheme link.")
                }
            }
            true
        } catch (_: Exception) {
            callbacks?.onExternalIntentError("No app installed to open $scheme link.")
            true
        }
    }

    private fun evictOldestIfNeeded(excludeTabId: String) {
        val evicted: Pair<String, WebView>? = synchronized(webViewLock) {
            if (webViews.size < maxCachedWebViews) return@synchronized null
            val oldestKey = webViews.keys.firstOrNull { it != excludeTabId } ?: return@synchronized null
            webViews.remove(oldestKey)?.let { oldestKey to it }
        }
        evicted?.let { (oldestKey, wv) ->
            val wasIncognito = incognitoTabIds.remove(oldestKey)
            appliedSettingsCache.remove(oldestKey)
            destroyWebViewSafely(wv, clearData = wasIncognito)
        }
    }

    private fun triggerBlobFetch(
        webView: WebView,
        blobUrl: String,
        contentDisposition: String? = null,
        mimeType: String? = null
    ) {
        val escapedUrl = blobUrl.replace("'", "\\'")
        val guessedName = (contentDisposition ?: "").replace("'", "\\'")
        val guessedMime = (mimeType ?: "").replace("'", "\\'")
        val script = """
            (function() {
                try {
                    var xhr = new XMLHttpRequest();
                    xhr.open('GET', '$escapedUrl', true);
                    xhr.responseType = 'blob';
                    xhr.onload = function() {
                        if (this.status === 200) {
                            var reader = new FileReader();
                            reader.onloadend = function() {
                                if (window.__novaBlobBridge) {
                                    window.__novaBlobBridge.receiveBlobData(reader.result, '$guessedName', '$guessedMime' || xhr.response.type);
                                }
                            };
                            reader.readAsDataURL(xhr.response);
                        }
                    };
                    xhr.send();
                } catch (e) {
                    console.error('Blob fetch failed', e);
                }
            })();
        """.trimIndent()
        webView.post {
            webView.evaluateJavascript(script, null)
        }
    }

    private fun destroyWebViewSafely(webView: WebView, clearData: Boolean) {
        runCatching {
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.stopLoading()
            if (clearData) {
                webView.clearCache(true)
                webView.clearHistory()
                webView.clearFormData()
            }
            webView.onPause()
            webView.removeAllViews()
            webView.destroy()
        }
    }

    class NovaBlobBridge(
        private val onBlobReady: (dataUrl: String, filename: String, mimeType: String) -> Unit
    ) {
        @JavascriptInterface
        fun receiveBlobData(dataUrl: String, filename: String, mimeType: String) {
            onBlobReady(dataUrl, filename, mimeType)
        }
    }

    companion object {
        fun sanitizeBrowserUserAgent(rawUa: String): String {
            return rawUa
                .replace("; wv)", ")")
                .replace(Regex("\\s*Version/\\d+(?:\\.\\d+)*"), "")
                .replace(Regex("\\s{2,}"), " ")
                .trim()
        }

        fun isGoogleAuthCookieHeader(cookieHeader: String): Boolean {
            if (cookieHeader.isBlank()) return false
            return listOf("SID=", "HSID=", "SSID=", "APISID=", "SAPISID=", "__Secure-1PSID=", "__Secure-3PSID=")
                .any { cookieHeader.contains(it) }
        }

        val STREAMABLE_MEDIA_EXTENSIONS = listOf(
            ".mp4", ".m4v", ".webm", ".mov", ".m3u8", ".mpd",
            ".mp3", ".m4a", ".ogg", ".wav", ".flac", ".aac", ".3gp"
        )

        val DOWNLOADABLE_EXTENSIONS = listOf(
            ".apk", ".apks", ".xapk",
            ".zip", ".rar", ".7z", ".tar", ".gz", ".bz2", ".xz", ".iso", ".dmg",
            ".pdf", ".epub", ".doc", ".docx", ".xls", ".xlsx", ".ppt", ".pptx", ".txt", ".csv", ".rtf",
            ".mp4", ".m4v", ".webm", ".mov", ".mkv", ".avi", ".flv", ".3gp",
            ".mp3", ".m4a", ".ogg", ".wav", ".flac", ".aac",
            ".bin", ".exe", ".msi", ".torrent"
        )
    }
}
