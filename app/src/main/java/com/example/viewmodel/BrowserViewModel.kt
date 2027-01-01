package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.Window
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AdBlockRuleEntity
import com.example.data.local.BookmarkEntity
import com.example.data.local.DownloadEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.NovaDatabase
import com.example.data.local.QuickNoteEntity
import com.example.data.local.ReviewEntity
import com.example.data.local.ShortcutEntity
import com.example.data.local.SiteNotificationRuleEntity
import com.example.data.local.UserAccountEntity
import com.example.data.preferences.BackgroundAudioMode
import com.example.data.preferences.BrowserPreferences
import com.example.data.preferences.BrowserSettings
import com.example.data.preferences.PopupBlockMode
import com.example.data.preferences.RedirectBlockMode
import com.example.data.preferences.SearchEngine
import com.example.data.repository.BrowserRepository
import com.example.downloads.NovaDownloadManager
import com.example.downloads.OpenFileOutcome
import com.example.data.local.DownloadStatus
import com.example.engine.AdBlockEngine
import com.example.engine.AdBlockStats
import com.example.engine.AppUpdateInfo
import com.example.engine.BiometricHelper
import com.example.engine.BuiltInExtension
import com.example.engine.ChromiumEngineInfo
import com.example.engine.GitHubUpdateChecker
import com.example.engine.NovaExtensionEngine
import com.example.engine.NovaUserExtension
import com.example.engine.PageSecurityState
import com.example.engine.SecurityUtils
import com.example.engine.SiteCertificateSummary
import com.example.engine.TabWebEventCallbacks
import com.example.engine.TabWebViewManager
import com.example.engine.UrlResolver
import com.example.engine.WebAppInstaller
import com.example.media.NovaBackgroundAudioService
import com.example.notifications.NovaNotificationHelper
import com.example.notifications.NovaNotificationSound
import com.example.ui.components.NovaHomeAdConfig
import com.example.ui.theme.AppThemeMode
import com.example.vpn.NovaVpnService
import com.example.vpn.OnionVpnManager
import com.example.vpn.OnionVpnRuntimeState
import com.example.vpn.OnionVpnStateHolder
import com.example.vpn.OnionVpnStatus
import com.example.vpn.VpnConnectionStatus
import com.example.vpn.VpnRuntimeState
import com.example.vpn.VpnStateHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val database = NovaDatabase.getInstance(application)
    private val preferences = BrowserPreferences(application)
    val repository = BrowserRepository(database, preferences)
    val adBlockEngine = AdBlockEngine()
    val downloadManager = NovaDownloadManager(application, repository)
    val webViewManager = TabWebViewManager(application, adBlockEngine)
    val chromiumInfo: ChromiumEngineInfo = UrlResolver.detectChromiumWebViewInfo(application)

    val settings: StateFlow<BrowserSettings> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = BrowserSettings()
    )

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.bookmarks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val history: StateFlow<List<HistoryEntity>> = repository.history.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val downloads: StateFlow<List<DownloadEntity>> = repository.downloads.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val quickNotes: StateFlow<List<QuickNoteEntity>> = repository.quickNotes.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val adBlockRules: StateFlow<List<AdBlockRuleEntity>> = repository.adBlockRules.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val shortcuts: StateFlow<List<ShortcutEntity>> = repository.shortcuts.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = NovaDatabase.defaultShortcuts
    )

    val siteNotificationRules: StateFlow<List<SiteNotificationRuleEntity>> =
        repository.siteNotificationRules.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    val reviews: StateFlow<List<ReviewEntity>> = repository.reviews.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = NovaDatabase.defaultReviews
    )

    val ownReview: StateFlow<ReviewEntity?> = repository.ownReview.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    val userAccount: StateFlow<UserAccountEntity?> = repository.activeAccount.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = null
    )

    val allAccounts: StateFlow<List<UserAccountEntity>> = repository.allAccounts.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _googleWebSignedIn = MutableStateFlow(false)
    val googleWebSignedIn: StateFlow<Boolean> = _googleWebSignedIn.asStateFlow()

    private val _googleDetectedEmail = MutableStateFlow<String?>(null)
    val googleDetectedEmail: StateFlow<String?> = _googleDetectedEmail.asStateFlow()

    private val _accountAuthError = MutableStateFlow<String?>(null)
    val accountAuthError: StateFlow<String?> = _accountAuthError.asStateFlow()

    val adBlockStats: StateFlow<AdBlockStats> = adBlockEngine.stats
    val vpnState: StateFlow<VpnRuntimeState> = VpnStateHolder.state
    private val onionVpnManager = OnionVpnManager(application)
    val onionVpnState: StateFlow<OnionVpnRuntimeState> = OnionVpnStateHolder.state
    private val _vpnPublicIp = MutableStateFlow(VpnPublicIpState())
    val vpnPublicIp: StateFlow<VpnPublicIpState> = _vpnPublicIp.asStateFlow()
    private val vpnIpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .build()
    }
    val completedDownloads: SharedFlow<DownloadEntity> = downloadManager.completedDownloads

    private val _availableAppUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val availableAppUpdate: StateFlow<AppUpdateInfo?> = _availableAppUpdate.asStateFlow()

    private val _isCheckingForUpdates = MutableStateFlow(false)
    val isCheckingForUpdates: StateFlow<Boolean> = _isCheckingForUpdates.asStateFlow()

    private var autoInstallUpdateUrl: String? = null
    private var dismissedUpdateTagThisSession: String? = null

    private val initialTab = BrowserTab()
    private val _tabs = MutableStateFlow(listOf(initialTab))
    val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(initialTab.id)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private val _tabVisitHistory = MutableStateFlow<List<String>>(emptyList())
    val hasPreviousTabInHistory: StateFlow<Boolean> = combine(_tabVisitHistory, _tabs, _activeTabId) { stack, currentTabs, currentActiveId ->
        val validIds = currentTabs.map { it.id }.toSet()
        stack.any { it in validIds && it != currentActiveId }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = false
    )

    private val tabStateLock = Any()
    private val _activeTab = MutableStateFlow(initialTab)
    val activeTab: StateFlow<BrowserTab> = _activeTab.asStateFlow()

    private val _tabPreviews = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val tabPreviews: StateFlow<Map<String, Bitmap>> = _tabPreviews.asStateFlow()

    fun captureTabPreview(tabId: String, window: Window?) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        if (tab.isHome) {
            _tabPreviews.update { if (it.containsKey(tabId)) it - tabId else it }
            return
        }
        if (tab.isIncognito && !_incognitoUnlocked.value) return
        webViewManager.captureLowResBlurBitmap(
            tabId = tabId,
            window = window,
            fallbackColor = if (tab.isIncognito) 0xFF0C0A10.toInt() else 0xFF0E1014.toInt(),
            downsample = 4
        ) { bitmap ->
            if (bitmap != null) {
                if (tab.isIncognito && !_incognitoUnlocked.value) return@captureLowResBlurBitmap
                _tabPreviews.update { current ->
                    val trimmed = if (current.size >= 16 && !current.containsKey(tabId)) {
                        current - current.keys.first()
                    } else {
                        current
                    }
                    trimmed + (tabId to bitmap)
                }
            }
        }
    }

    private fun clearIncognitoPreviews() {
        val incognitoIds = _tabs.value.filter { it.isIncognito }.map { it.id }.toSet()
        if (incognitoIds.isNotEmpty()) {
            _tabPreviews.update { current -> current.filterKeys { it !in incognitoIds } }
        }
    }

    private fun setTabsAndActive(
        newTabs: List<BrowserTab>? = null,
        newActiveId: String? = null
    ) {
        synchronized(tabStateLock) {
            val resolvedTabs = newTabs ?: _tabs.value
            val resolvedActiveId = newActiveId ?: _activeTabId.value
            _tabs.value = resolvedTabs
            _activeTabId.value = resolvedActiveId
            _activeTab.value = resolvedTabs.firstOrNull { it.id == resolvedActiveId }
                ?: resolvedTabs.firstOrNull()
                ?: BrowserTab()
        }
    }

    private val _activeOverlay = MutableStateFlow<BrowserOverlay>(BrowserOverlay.None)
    val activeOverlay: StateFlow<BrowserOverlay> = _activeOverlay.asStateFlow()

    private val _isFullscreenMode = MutableStateFlow(false)
    val isFullscreenMode: StateFlow<Boolean> = _isFullscreenMode.asStateFlow()

    private val _findInPage = MutableStateFlow(FindInPageState())
    val findInPage: StateFlow<FindInPageState> = _findInPage.asStateFlow()

    private val _sslWarning = MutableStateFlow<SslWarningRequest?>(null)
    val sslWarning: StateFlow<SslWarningRequest?> = _sslWarning.asStateFlow()

    private val _sitePermissionPrompt = MutableStateFlow<SitePermissionPrompt?>(null)
    val sitePermissionPrompt: StateFlow<SitePermissionPrompt?> = _sitePermissionPrompt.asStateFlow()

    private val _readingArticle = MutableStateFlow(ReadingArticle())
    val readingArticle: StateFlow<ReadingArticle> = _readingArticle.asStateFlow()

    private val _incognitoUnlocked = MutableStateFlow(false)
    val incognitoUnlocked: StateFlow<Boolean> = _incognitoUnlocked.asStateFlow()

    private val _isIncognitoVaultLocked = MutableStateFlow(false)
    val isIncognitoVaultLocked: StateFlow<Boolean> = _isIncognitoVaultLocked.asStateFlow()

    private val _biometricPromptNonce = MutableStateFlow(0)
    val biometricPromptNonce: StateFlow<Int> = _biometricPromptNonce.asStateFlow()

    private val _incognitoPinChallenge = MutableStateFlow<IncognitoPinChallenge?>(null)
    val incognitoPinChallenge: StateFlow<IncognitoPinChallenge?> = _incognitoPinChallenge.asStateFlow()

    private val _homeAdBannerDismissed = MutableStateFlow(false)
    val homeAdBannerDismissed: StateFlow<Boolean> = _homeAdBannerDismissed.asStateFlow()

    private val _activeUpdateDownloadUrl = MutableStateFlow<String?>(null)
    val updateDownloadEntity: StateFlow<DownloadEntity?> = combine(
        downloads,
        _activeUpdateDownloadUrl
    ) { list, targetUrl ->
        if (targetUrl.isNullOrBlank()) null
        else list.firstOrNull { it.url == targetUrl }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    private val _activeDownloadBannerId = MutableStateFlow<Long?>(null)
    private val _downloadBannerDismissed = MutableStateFlow(false)
    val activeDownloadBanner: StateFlow<DownloadEntity?> = combine(
        downloads,
        _activeDownloadBannerId,
        _downloadBannerDismissed
    ) { list, targetId, dismissed ->
        if (dismissed) null
        else {
            val selected = targetId?.let { id -> list.firstOrNull { it.id == id } }
            selected ?: list.firstOrNull {
                it.downloadStatus == DownloadStatus.DOWNLOADING || it.downloadStatus == DownloadStatus.QUEUED
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )
    private var lastSeenTopDownloadId: Long = -1L

    private val _fullscreenVideoView = MutableStateFlow<View?>(null)
    val fullscreenVideoView: StateFlow<View?> = _fullscreenVideoView.asStateFlow()
    private var fullscreenVideoCallback: WebChromeClient.CustomViewCallback? = null

    private val _pendingFileChooser = MutableStateFlow<Pair<ValueCallback<Array<Uri>>, Array<String>>?>(null)
    val pendingFileChooser: StateFlow<Pair<ValueCallback<Array<Uri>>, Array<String>>?> = _pendingFileChooser.asStateFlow()

    private val _barsHiddenByScroll = MutableStateFlow(false)
    val barsHiddenByScroll: StateFlow<Boolean> = _barsHiddenByScroll.asStateFlow()

    private val _pendingUnknownSourcesInstall = MutableStateFlow<DownloadEntity?>(null)
    val pendingUnknownSourcesInstall: StateFlow<DownloadEntity?> = _pendingUnknownSourcesInstall.asStateFlow()

    private val _pendingSignatureConflict = MutableStateFlow<DownloadEntity?>(null)
    val pendingSignatureConflict: StateFlow<DownloadEntity?> = _pendingSignatureConflict.asStateFlow()

    private val _activeInAppMedia = MutableStateFlow<DownloadEntity?>(null)
    val activeInAppMedia: StateFlow<DownloadEntity?> = _activeInAppMedia.asStateFlow()

    private val _pendingBackgroundAudioHost = MutableStateFlow<String?>(null)
    val pendingBackgroundAudioHost: StateFlow<String?> = _pendingBackgroundAudioHost.asStateFlow()

    // (targetUrl, targetHost) waiting for user Allow/Block in PopupBlockMode.ASK
    private val _pendingPopupPermission = MutableStateFlow<Pair<String, String>?>(null)
    val pendingPopupPermission: StateFlow<Pair<String, String>?> = _pendingPopupPermission.asStateFlow()

    // Triple(tabId, targetUrl, targetHost) waiting for user Allow/Block in RedirectBlockMode.ASK
    private val _pendingRedirectPermission = MutableStateFlow<Triple<String, String, String>?>(null)
    val pendingRedirectPermission: StateFlow<Triple<String, String, String>?> = _pendingRedirectPermission.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var lastNavigationSignature: String = ""
    private var lastNavigationTimeMs: Long = 0L
    private var lastPopupToastMs: Long = 0L
    private val allowedAudioHostsSession = mutableSetOf<String>()
    private val deniedAudioHostsSession = mutableSetOf<String>()
    private val dismissedAudioPromptHosts = mutableSetOf<String>()
    private val bypassedSslHosts = ConcurrentHashMap<String, MutableSet<String>>()
    private var failedPinAttempts: Int = 0
    private var pinLockoutUntilMs: Long = 0L
    private var pendingAuthPurpose: IncognitoVaultPurpose? = null
    private var pendingAuthTabId: String? = null
    private var pendingAuthUrl: String = UrlResolver.NOVA_HOME_URL
    private var pendingAuthParentTabId: String? = null

    private fun isPrivateVaultConfigured(s: BrowserSettings = settings.value): Boolean =
        s.incognitoPinHash.isNotBlank() && s.incognitoPinSalt.isNotBlank()

    private fun clearPendingAuthAction() {
        pendingAuthPurpose = null
        pendingAuthTabId = null
        pendingAuthUrl = UrlResolver.NOVA_HOME_URL
        pendingAuthParentTabId = null
    }

    private fun lockIncognitoVault(lockOverlayIfActive: Boolean = false) {
        clearIncognitoPreviews()
        _incognitoUnlocked.value = false
        _isIncognitoVaultLocked.value = lockOverlayIfActive && activeTab.value.isIncognito
    }

    private fun requireIncognitoAuth(
        purpose: IncognitoVaultPurpose,
        pendingTabId: String? = null,
        pendingUrl: String = UrlResolver.NOVA_HOME_URL,
        pendingParentTabId: String? = null
    ) {
        val s = settings.value
        pendingAuthPurpose = purpose
        pendingAuthTabId = pendingTabId
        pendingAuthUrl = pendingUrl
        pendingAuthParentTabId = pendingParentTabId

        if (!isPrivateVaultConfigured(s)) {
            _incognitoPinChallenge.value = IncognitoPinChallenge(IncognitoVaultPurpose.SETUP_INCOGNITO_PIN)
            return
        }

        _incognitoPinChallenge.value = IncognitoPinChallenge(purpose)
        if (s.incognitoBiometricEnabled && BiometricHelper.isBiometricAvailable(getApplication())) {
            _biometricPromptNonce.update { it + 1 }
        }
    }

    private fun isSslBypassed(tabId: String, url: String): Boolean {
        val host = UrlResolver.extractHost(url)
        return host.isNotBlank() && bypassedSslHosts[tabId]?.contains(host) == true
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            adBlockEngine.loadBundledFilters(application)
        }
        NovaBackgroundAudioService.onTogglePlayPauseRequested = { play ->
            webViewManager.toggleMediaPlayback(play)
        }
        NovaBackgroundAudioService.onSeekByRequested = { deltaSeconds ->
            webViewManager.seekMediaBy(deltaSeconds)
        }
        NovaBackgroundAudioService.onSeekToRequested = { positionMs ->
            webViewManager.seekMediaToMs(positionMs)
        }
        NovaBackgroundAudioService.onStopRequested = {
            webViewManager.pauseAllMediaPlayback()
        }
        viewModelScope.launch {
            repository.ensureDefaultShortcuts()
            repository.ensureDefaultReviews()
        }

        // Automatically open Package Installer once an in-app GitHub APK update finishes downloading
        viewModelScope.launch {
            downloadManager.completedDownloads.collect { finished ->
                val targetUrl = autoInstallUpdateUrl
                if (targetUrl != null && finished.url == targetUrl) {
                    autoInstallUpdateUrl = null
                    _activeUpdateDownloadUrl.value = null
                    _availableAppUpdate.value = null
                    openDownloadedFile(finished)
                }
            }
        }

        // Non-blocking startup GitHub Release check after UI settles cleanly
        viewModelScope.launch {
            delay(1800L)
            checkForAppUpdates(silent = true)
        }

        // Automatically surface the animated Liquid Glass Live Download Card when any download starts
        viewModelScope.launch {
            repository.downloads.collect { list ->
                val newest = list.firstOrNull()
                if (newest != null && newest.id > lastSeenTopDownloadId) {
                    val isInitialLoad = lastSeenTopDownloadId == -1L
                    lastSeenTopDownloadId = newest.id
                    if (!isInitialLoad ||
                        newest.downloadStatus == DownloadStatus.DOWNLOADING ||
                        newest.downloadStatus == DownloadStatus.QUEUED
                    ) {
                        _activeDownloadBannerId.value = newest.id
                        _downloadBannerDismissed.value = false
                    }
                }
            }
        }

        // Sync settings & rules into AdBlockEngine and WebView pool continuously
        viewModelScope.launch {
            combine(repository.settings, repository.adBlockRules) { s, rules -> s to rules }
                .collect { (s, rules) ->
                    adBlockEngine.updateConfig(
                        adBlockOn = s.adBlockEnabled,
                        trackerBlockOn = s.trackerBlockEnabled,
                        rules = rules
                    )
                    webViewManager.updateGlobalSettings(s)
                    downloadManager.updateDownloadLocation(s.downloadFolderName, s.downloadTreeUri)
                    if (onionVpnState.value.status == OnionVpnStatus.DISCONNECTED) {
                        onionVpnManager.setSelectedCountry(s.vpnCountryCode)
                    }
                    onionVpnManager.setWebRtcGuardEnabled(s.vpnWebRtcGuardEnabled)
                    if (activeTab.value.isIncognito && !_incognitoUnlocked.value) {
                        _isIncognitoVaultLocked.value = true
                    }
                }
        }

        webViewManager.attachCallbacks(
            TabWebEventCallbacks(
                onPageStarted = { tabId, url ->
                    if (url.equals("about:blank", ignoreCase = true)) return@TabWebEventCallbacks
                    updateTab(tabId) { tab ->
                        tab.copy(
                            url = url,
                            isLoading = true,
                            progress = 12,
                            networkErrorMessage = null,
                            securityState = SecurityUtils.classifyUrlSecurity(
                                url = url,
                                hasSslError = isSslBypassed(tabId, url)
                            )
                        )
                    }
                },
                onPageFinished = { tabId, url, title, canBack, canForward ->
                    if (url.equals("about:blank", ignoreCase = true)) return@TabWebEventCallbacks
                    val current = _tabs.value.firstOrNull { it.id == tabId }
                    updateTab(tabId) { tab ->
                        tab.copy(
                            url = url,
                            title = title.ifBlank { UrlResolver.displayHostOrTitle(url, tab.title) },
                            isLoading = false,
                            progress = 100,
                            canGoBack = canBack,
                            canGoForward = canForward,
                            securityState = SecurityUtils.classifyUrlSecurity(
                                url = url,
                                hasSslError = isSslBypassed(tabId, url)
                            ),
                            lastUpdatedAt = System.currentTimeMillis()
                        )
                    }
                    if (current != null && !current.isIncognito && url != UrlResolver.NOVA_HOME_URL) {
                        viewModelScope.launch {
                            repository.recordHistory(title.ifBlank { url }, url)
                        }
                    }
                },
                onProgressChanged = { tabId, progress ->
                    updateTab(tabId) { tab ->
                        val loading = progress in 1..99
                        if (tab.isLoading == loading && loading && progress < 95 && kotlin.math.abs(progress - tab.progress) < 6) {
                            tab
                        } else {
                            tab.copy(
                                progress = progress,
                                isLoading = loading
                            )
                        }
                    }
                },
                onTitleChanged = { tabId, title ->
                    updateTab(tabId) { it.copy(title = title) }
                },
                onNavigationStateChanged = { tabId, url, canBack, canForward ->
                    val resolved = url.ifBlank { activeTab.value.url }
                    updateTab(tabId) { tab ->
                        val targetUrl = url.ifBlank { tab.url }
                        tab.copy(
                            url = targetUrl,
                            canGoBack = canBack,
                            canGoForward = canForward,
                            securityState = SecurityUtils.classifyUrlSecurity(
                                url = targetUrl,
                                hasSslError = isSslBypassed(tabId, resolved)
                            )
                        )
                    }
                },
                onNetworkError = { tabId, failingUrl, description ->
                    updateTab(tabId) { tab ->
                        tab.copy(
                            isLoading = false,
                            progress = 0,
                            url = failingUrl.ifBlank { tab.url },
                            networkErrorMessage = description
                        )
                    }
                },
                onSslError = { tabId, host, primaryError, handler ->
                    val prev = _sslWarning.value
                    if (prev != null && prev.handler !== handler) {
                        prev.handler.cancel()
                    }
                    updateTab(tabId) {
                        it.copy(securityState = PageSecurityState.CERT_ERROR, isLoading = false)
                    }
                    _sslWarning.value = SslWarningRequest(tabId, host, primaryError, handler)
                },
                onDownloadRequested = { url, userAgent, contentDisposition, mimeType ->
                    startFileDownload(url, userAgent, contentDisposition, mimeType, fromWebView = true)
                },
                onOpenNewTabUrl = { url, isIncognito ->
                    openNewTab(
                        isIncognito = isIncognito,
                        initialUrl = url,
                        parentTabId = _activeTabId.value
                    )
                },
                onFullscreenVideoShow = { view, callback ->
                    fullscreenVideoCallback?.onCustomViewHidden()
                    fullscreenVideoCallback = callback
                    _fullscreenVideoView.value = view
                },
                onFullscreenVideoHide = {
                    _fullscreenVideoView.value = null
                    fullscreenVideoCallback?.onCustomViewHidden()
                    fullscreenVideoCallback = null
                },
                onFileChooserRequested = { callback, acceptTypes ->
                    _pendingFileChooser.value?.first?.onReceiveValue(null)
                    _pendingFileChooser.value = callback to acceptTypes
                },
                onSitePermissionRequested = { origin, resources, request ->
                    _sitePermissionPrompt.value = SitePermissionPrompt.WebMedia(origin, resources, request)
                },
                onGeolocationRequested = { origin, callback ->
                    _sitePermissionPrompt.value = SitePermissionPrompt.Geolocation(origin, callback)
                },
                onFindMatchesUpdated = { activeOrdinal, totalMatches ->
                    _findInPage.update {
                        it.copy(
                            activeMatchIndex = if (totalMatches > 0) activeOrdinal + 1 else 0,
                            totalMatches = totalMatches
                        )
                    }
                },
                onExternalIntentError = { message ->
                    emitMessage(message)
                },
                onScrollDirectionChanged = { hideBars ->
                    if (settings.value.autoShowBarsOnScroll && !activeTab.value.isHome) {
                        _barsHiddenByScroll.value = hideBars
                    } else {
                        _barsHiddenByScroll.value = false
                    }
                },
                onSiteNotificationPermissionRequested = { tabId, origin, host, jsCallbackId ->
                    if (!settings.value.notificationsEnabled) {
                        webViewManager.resolveJsNotificationPermission(tabId, jsCallbackId, false)
                    } else {
                        _sitePermissionPrompt.value = SitePermissionPrompt.WebNotification(
                            origin = origin,
                            host = host,
                            tabId = tabId,
                            jsCallbackId = jsCallbackId
                        )
                    }
                },
                onSiteNotificationPosted = { host, title, body, url ->
                    val s = settings.value
                    if (!s.notificationsEnabled) return@TabWebEventCallbacks
                    val rule = siteNotificationRules.value.firstOrNull { it.host == host }
                    if (rule != null && rule.allowed) {
                        val sound = NovaNotificationSound.fromId(
                            rule.soundId.ifBlank { s.siteNotificationSoundId }
                        )
                        NovaNotificationHelper.showSiteNotification(
                            context = getApplication(),
                            host = host,
                            title = title,
                            body = body,
                            sound = sound,
                            targetUrl = url
                        )
                    }
                },
                getSiteNotificationAllowed = { host ->
                    if (!settings.value.notificationsEnabled) {
                        false
                    } else {
                        val clean = host.trim().lowercase().removePrefix("www.")
                        siteNotificationRules.value.firstOrNull { it.host == clean }?.allowed
                    }
                },
                onBlobDownloadReady = { dataUrl, filename, mime ->
                    downloadManager.saveBase64OrBlobDownload(
                        payload = dataUrl,
                        suggestedFileName = filename.ifBlank { null },
                        suggestedMime = mime.ifBlank { null },
                        onStarted = { name -> emitMessage("Downloaded $name") }
                    )
                },
                onGoogleWebAuthChanged = { isSignedIn, email, displayName ->
                    val previouslySignedIn = _googleWebSignedIn.value
                    _googleWebSignedIn.value = isSignedIn
                    if (!email.isNullOrBlank()) {
                        _googleDetectedEmail.value = email
                    } else if (!isSignedIn) {
                        _googleDetectedEmail.value = null
                    }
                    if (isSignedIn) {
                        val needsSync = userAccount.value == null ||
                            userAccount.value?.googleConnected != true ||
                            (!email.isNullOrBlank() && userAccount.value?.email != email)
                        if (needsSync) {
                            viewModelScope.launch {
                                repository.connectOrSyncGoogleAccount(
                                    email = email,
                                    displayName = displayName
                                )
                                if (!previouslySignedIn) {
                                    emitMessage("Google Account connected — active across Nova & websites!")
                                }
                            }
                        }
                    }
                },
                onPopupBlocked = { blockedHost ->
                    if (settings.value.showBlockedAlerts) {
                        val now = System.currentTimeMillis()
                        if (now - lastPopupToastMs > 1500L) {
                            lastPopupToastMs = now
                            emitMessage("Blocked popup ($blockedHost)")
                        }
                    }
                },
                onPopupPermissionRequested = { _, targetUrl, targetHost ->
                    if (_pendingPopupPermission.value == null) {
                        val hostLabel = targetHost.ifBlank { UrlResolver.extractHost(targetUrl).removePrefix("www.") }
                        _pendingPopupPermission.value = targetUrl to hostLabel
                    }
                },
                onRedirectPermissionRequested = { tabId, targetUrl, targetHost ->
                    if (_pendingRedirectPermission.value == null) {
                        val hostLabel = targetHost.ifBlank { UrlResolver.extractHost(targetUrl).removePrefix("www.") }
                        _pendingRedirectPermission.value = Triple(tabId, targetUrl, hostLabel)
                    }
                },
                onMediaPlaybackChanged = { _, host, title, playing, positionMs, durationMs ->
                    if (playing &&
                        settings.value.backgroundAudioMode == BackgroundAudioMode.ASK &&
                        !allowedAudioHostsSession.contains(host) &&
                        !deniedAudioHostsSession.contains(host) &&
                        !dismissedAudioPromptHosts.contains(host)
                    ) {
                        _pendingBackgroundAudioHost.value = host
                    } else if (!playing && _pendingBackgroundAudioHost.value == host) {
                        _pendingBackgroundAudioHost.value = null
                    }
                    val mode = settings.value.backgroundAudioMode
                    val hostAllowed = mode == BackgroundAudioMode.ALWAYS ||
                        (mode == BackgroundAudioMode.ASK && allowedAudioHostsSession.contains(host))
                    if (host.isNotBlank() && hostAllowed) {
                        NovaBackgroundAudioService.updateIfRunning(
                            context = getApplication(),
                            title = title.ifBlank { host },
                            host = host,
                            playing = playing,
                            positionMs = positionMs,
                            durationMs = durationMs
                        )
                    }
                }
            )
        )
        refreshGoogleAuthState()
    }

    fun refreshGoogleAuthState() {
        val hasCookies = runCatching { webViewManager.hasGoogleAuthCookies() }.getOrDefault(false)
        _googleWebSignedIn.value = hasCookies
    }

    fun updateEffectiveWebsiteDarkMode(enabled: Boolean) {
        webViewManager.updateWebsiteDarkMode(enabled)
    }

    fun revealFloatingBars() {
        _barsHiddenByScroll.value = false
    }

    fun onActivityResume() {
        NovaBackgroundAudioService.stop(getApplication())
        webViewManager.onActivityResume()
        refreshGoogleAuthState()
    }

    fun onActivityPause(isInMultiWindow: Boolean = false) {
        val playing = webViewManager.getActiveAllowedPlayingMedia()
        if (!isInMultiWindow && playing != null && settings.value.backgroundAudioMode != BackgroundAudioMode.NEVER) {
            val progress = webViewManager.getActiveMediaProgress()
            val isActuallyPlaying = progress.first || (progress.second == 0L && progress.third == 0L)
            NovaBackgroundAudioService.start(
                context = getApplication(),
                title = playing.second,
                host = playing.first,
                playing = isActuallyPlaying,
                positionMs = progress.second,
                durationMs = progress.third
            )
        }
        webViewManager.onActivityPause(keepVisibleMultiWindow = isInMultiWindow)
    }

    fun onAppBackgrounded() {
        val playing = webViewManager.getActiveAllowedPlayingMedia()
        if (playing != null && settings.value.backgroundAudioMode != BackgroundAudioMode.NEVER) {
            val progress = webViewManager.getActiveMediaProgress()
            val isActuallyPlaying = progress.first || (progress.second == 0L && progress.third == 0L)
            NovaBackgroundAudioService.start(
                context = getApplication(),
                title = playing.second,
                host = playing.first,
                playing = isActuallyPlaying,
                positionMs = progress.second,
                durationMs = progress.third
            )
        }
        webViewManager.onActivityPause(keepVisibleMultiWindow = false)
        // Always lock Private Vault whenever Nova moves to the background so re-entering Private requires auth
        lockIncognitoVault(lockOverlayIfActive = true)
    }

    fun onAppForegrounded() {
        NovaBackgroundAudioService.stop(getApplication())
        if (_isIncognitoVaultLocked.value && activeTab.value.isIncognito) {
            triggerVaultUnlockPrompt()
        }
    }

    fun triggerVaultUnlockPrompt() {
        requireIncognitoAuth(
            purpose = IncognitoVaultPurpose.UNLOCK_INCOGNITO_TABS,
            pendingTabId = activeTab.value.takeIf { it.isIncognito }?.id
        )
    }

    fun dismissDownloadBanner() {
        _downloadBannerDismissed.value = true
    }

    fun dismissHomeAdBanner() {
        _homeAdBannerDismissed.value = true
    }

    fun getActiveSiteCertificateSummary(): SiteCertificateSummary {
        val tab = activeTab.value
        val summary = webViewManager.getCertificateSummary(tab.id, tab.url)
        return if (tab.securityState == PageSecurityState.CERT_ERROR && summary.threatWarning == null) {
            summary.copy(threatWarning = "Warning: You proceeded past an untrusted TLS certificate on this host.")
        } else {
            summary
        }
    }

    fun emitMessage(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    fun openOverlay(overlay: BrowserOverlay) {
        _activeOverlay.value = overlay
    }

    fun closeOverlay() {
        val wasTabSwitcher = _activeOverlay.value == BrowserOverlay.TabSwitcher
        _activeOverlay.value = BrowserOverlay.None
        if (wasTabSwitcher && !activeTab.value.isIncognito) {
            lockIncognitoVault(lockOverlayIfActive = false)
        }
    }

    fun onTabSwitcherNormalSectionSelected() {
        if (!activeTab.value.isIncognito) {
            lockIncognitoVault(lockOverlayIfActive = false)
        }
    }

    /**
     * Immediately navigates the active tab to a URL or Search query.
     * Prevents accidental duplicate triggers within 250ms for identical inputs.
     */
    fun navigateActiveTab(rawInput: String) {
        if (NovaHomeAdConfig.isAdFreeUnlockQuery(rawInput)) {
            viewModelScope.launch { repository.setAdsDisabledForever(true) }
            _homeAdBannerDismissed.value = true
            _activeOverlay.value = BrowserOverlay.None
            _findInPage.value = FindInPageState()
            _barsHiddenByScroll.value = false
            emitMessage("Ad-free mode activated forever")
            return
        }
        val currentSettings = settings.value
        val resolved = UrlResolver.resolveInput(
            rawInput = rawInput,
            searchEngine = currentSettings.searchEngine,
            httpsOnlyMode = currentSettings.httpsOnlyMode
        )
        val tab = activeTab.value
        val signature = "${tab.id}:$resolved"
        val now = System.currentTimeMillis()
        if (signature == lastNavigationSignature && (now - lastNavigationTimeMs) < 250L) {
            return
        }
        lastNavigationSignature = signature
        lastNavigationTimeMs = now

        _activeOverlay.value = BrowserOverlay.None
        _findInPage.value = FindInPageState()
        _barsHiddenByScroll.value = false

        if (resolved == UrlResolver.NOVA_HOME_URL) {
            goHome()
            return
        }

        SecurityUtils.detectSuspiciousUrlWarning(resolved)?.let { warning ->
            emitMessage(warning)
        }

        updateTab(tab.id) {
            it.copy(
                url = resolved,
                title = UrlResolver.displayHostOrTitle(resolved, it.title),
                isLoading = true,
                progress = 10,
                networkErrorMessage = null,
                securityState = SecurityUtils.classifyUrlSecurity(resolved)
            )
        }
        webViewManager.loadUrl(tab.id, resolved, clearOldFrameFirst = true)
    }

    fun navigateFromExternalIntent(url: String) {
        if (url.isBlank()) return
        val current = activeTab.value
        if (current.isHome && !current.isIncognito) {
            navigateActiveTab(url)
        } else {
            openNewTab(isIncognito = false, initialUrl = url)
        }
    }

    /**
     * Deterministic Site-First Back Logic:
     * 1. First goes back inside the active website (skipping redirect loops & about:blank).
     * 2. If at the first page of a child tab opened from another tab, closes child tab & returns to parent tab.
     * 3. If currently on a website in a root tab, returns cleanly to NOVA Home.
     * 4. If already on NOVA Home and user came from another open tab, switches back to that previous tab.
     * Returns true if back navigation was consumed, false if system should exit app.
     */
    fun handleSystemBack(): Boolean {
        if (_fullscreenVideoView.value != null) {
            exitFullscreenVideo()
            return true
        }
        val tab = activeTab.value

        // Step 1: Go back inside current website first!
        if (!tab.isHome) {
            val result = webViewManager.goBackSmart(tab.id)
            if (result.handled) {
                updateTab(tab.id) { current ->
                    val nextUrl = result.targetUrl.ifBlank { current.url }
                    current.copy(
                        url = nextUrl,
                        title = result.targetTitle.ifBlank { UrlResolver.displayHostOrTitle(nextUrl, current.title) },
                        canGoBack = result.canGoBackAfter,
                        canGoForward = result.canGoForwardAfter,
                        networkErrorMessage = null,
                        securityState = SecurityUtils.classifyUrlSecurity(nextUrl)
                    )
                }
                return true
            }

            // Step 2: If this tab was spawned from a parent tab (e.g., link opened in new tab), return to parent tab
            val parentId = tab.parentTabId
            val parentTab = parentId?.let { id -> _tabs.value.firstOrNull { it.id == id } }
            if (parentTab != null) {
                closeTab(tab.id)
                switchToTabRespectingLock(parentTab.id)
                return true
            }

            // Step 3: Otherwise return to NOVA Home instead of exiting the browser
            goHome(forceNovaHome = true)
            return true
        }

        // Step 4: Already on NOVA Home — if there is a previous open tab in visit history, return to it
        val validIds = _tabs.value.map { it.id }.toSet()
        val lockedIncognitoIds = if (_incognitoUnlocked.value) emptySet()
        else _tabs.value.filter { it.isIncognito }.map { it.id }.toSet()
        val cleanedHistory = _tabVisitHistory.value.filter { it in validIds && it != tab.id && it !in lockedIncognitoIds }
        val previousTabId = cleanedHistory.lastOrNull()
        if (previousTabId != null) {
            _tabVisitHistory.value = cleanedHistory.dropLast(1)
            switchToTabRespectingLock(previousTabId)
            return true
        }

        return false
    }

    private fun switchToTabRespectingLock(targetId: String) {
        switchToTabRespectingLock(targetId, updatedTabs = null)
    }

    fun goBack() {
        handleSystemBack()
    }

    fun goForward() {
        val tab = activeTab.value
        if (!tab.isHome) {
            webViewManager.goForward(tab.id)
        }
    }

    fun reloadOrStop() {
        val tab = activeTab.value
        if (tab.isHome) return
        if (tab.isLoading) {
            webViewManager.stopLoading(tab.id)
            updateTab(tab.id) { it.copy(isLoading = false, progress = 0) }
        } else {
            updateTab(tab.id) { it.copy(networkErrorMessage = null, isLoading = true, progress = 15) }
            val existingWv = webViewManager.getExistingWebView(tab.id)
            if (existingWv != null && !existingWv.url.isNullOrBlank()) {
                webViewManager.reload(tab.id)
            } else {
                webViewManager.loadUrl(tab.id, tab.url)
            }
        }
    }

    fun goHome(forceNovaHome: Boolean = false) {
        val tab = activeTab.value
        _activeOverlay.value = BrowserOverlay.None
        _findInPage.value = FindInPageState()
        _barsHiddenByScroll.value = false
        val customHomeRaw = settings.value.customHomepageUrl.trim()
        val resolvedCustomHome = if (customHomeRaw.isNotEmpty()) {
            UrlResolver.resolveInput(customHomeRaw, settings.value.searchEngine, settings.value.httpsOnlyMode)
        } else {
            ""
        }
        if (!forceNovaHome &&
            resolvedCustomHome.startsWith("http") &&
            !tab.isHome &&
            !resolvedCustomHome.equals(tab.url, ignoreCase = true)
        ) {
            navigateActiveTab(resolvedCustomHome)
            return
        }
        webViewManager.clearTabViewToBlank(tab.id)
        webViewManager.markHomeAnchor(tab.id)
        updateTab(tab.id) {
            it.copy(
                url = UrlResolver.NOVA_HOME_URL,
                title = if (it.isIncognito) "Private Home" else "NOVA Home",
                isLoading = false,
                progress = 0,
                canGoBack = false,
                canGoForward = false,
                networkErrorMessage = null,
                securityState = PageSecurityState.NOVA_HOME
            )
        }
    }

    fun openNewTab(
        isIncognito: Boolean = false,
        initialUrl: String = UrlResolver.NOVA_HOME_URL,
        parentTabId: String? = null
    ) {
        if (isIncognito && !_incognitoUnlocked.value) {
            requireIncognitoAuth(
                purpose = IncognitoVaultPurpose.OPEN_INCOGNITO_TAB,
                pendingUrl = initialUrl,
                pendingParentTabId = parentTabId
            )
            return
        }
        createAndActivateTab(
            isIncognito = isIncognito,
            initialUrl = initialUrl,
            parentTabId = parentTabId
        )
    }

    private fun createAndActivateTab(
        isIncognito: Boolean,
        initialUrl: String = UrlResolver.NOVA_HOME_URL,
        parentTabId: String? = null
    ) {
        val previousId = _activeTabId.value
        val resolved = if (initialUrl == UrlResolver.NOVA_HOME_URL) {
            UrlResolver.NOVA_HOME_URL
        } else {
            UrlResolver.resolveInput(initialUrl, settings.value.searchEngine, settings.value.httpsOnlyMode)
        }
        val newTab = BrowserTab(
            parentTabId = parentTabId,
            title = if (resolved == UrlResolver.NOVA_HOME_URL) {
                if (isIncognito) "Private Home" else "NOVA Home"
            } else {
                UrlResolver.displayHostOrTitle(resolved, "Loading...")
            },
            url = resolved,
            isIncognito = isIncognito,
            isLoading = resolved != UrlResolver.NOVA_HOME_URL,
            progress = if (resolved != UrlResolver.NOVA_HOME_URL) 10 else 0,
            securityState = SecurityUtils.classifyUrlSecurity(resolved)
        )
        if (resolved != UrlResolver.NOVA_HOME_URL) {
            webViewManager.primeTabUrl(newTab.id, resolved)
        }
        _tabVisitHistory.update { (it.filterNot { id -> id == previousId } + previousId).takeLast(12) }
        setTabsAndActive(newTabs = _tabs.value + newTab, newActiveId = newTab.id)
        webViewManager.onActiveTabChanged(newTab.id)
        if (!isIncognito) {
            lockIncognitoVault(lockOverlayIfActive = false)
        } else {
            _isIncognitoVaultLocked.value = false
        }
        _activeOverlay.value = BrowserOverlay.None
        _findInPage.value = FindInPageState()
        _barsHiddenByScroll.value = false
    }

    fun selectTab(tabId: String) {
        val target = _tabs.value.firstOrNull { it.id == tabId } ?: return
        if (target.isIncognito && !_incognitoUnlocked.value) {
            requireIncognitoAuth(
                purpose = IncognitoVaultPurpose.UNLOCK_INCOGNITO_TABS,
                pendingTabId = tabId
            )
            return
        }
        val previousId = _activeTabId.value
        if (previousId != tabId) {
            _tabVisitHistory.update { (it.filterNot { id -> id == previousId } + previousId).takeLast(12) }
        }
        setTabsAndActive(newActiveId = tabId)
        webViewManager.onActiveTabChanged(tabId)
        if (!target.isIncognito) {
            lockIncognitoVault(lockOverlayIfActive = false)
        } else {
            _isIncognitoVaultLocked.value = false
        }
        _activeOverlay.value = BrowserOverlay.None
        _findInPage.value = FindInPageState()
        _barsHiddenByScroll.value = false
    }

    fun closeTab(tabId: String) {
        val currentList = _tabs.value
        val index = currentList.indexOfFirst { it.id == tabId }
        if (index < 0) return

        bypassedSslHosts.remove(tabId)
        _tabPreviews.update { it - tabId }
        webViewManager.destroyTab(tabId)
        _tabVisitHistory.update { it.filterNot { id -> id == tabId } }
        val remaining = currentList.filterNot { it.id == tabId }
        if (remaining.isEmpty()) {
            val fresh = BrowserTab()
            setTabsAndActive(newTabs = listOf(fresh), newActiveId = fresh.id)
            lockIncognitoVault(lockOverlayIfActive = false)
        } else {
            val nextActiveId = if (_activeTabId.value == tabId) {
                pickSafeNextActiveTabId(remaining, index)
            } else {
                _activeTabId.value
            }
            switchToTabRespectingLock(nextActiveId, updatedTabs = remaining)
            if (remaining.none { it.isIncognito }) {
                lockIncognitoVault(lockOverlayIfActive = false)
            }
        }
    }

    fun addTabToGroup(tabId: String, groupId: String?, groupName: String) {
        val cleanName = groupName.trim().ifBlank { "Group" }
        val targetGroupId = groupId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        val resolvedName = groupId?.let { id ->
            _tabs.value.firstOrNull { it.groupId == id && it.isIncognito == tab.isIncognito && !it.groupName.isNullOrBlank() }?.groupName
        } ?: cleanName
        updateTab(tabId) {
            it.copy(groupId = targetGroupId, groupName = resolvedName)
        }
        emitMessage("Added to \"$resolvedName\"")
    }

    fun removeTabFromGroup(tabId: String) {
        updateTab(tabId) { it.copy(groupId = null, groupName = null) }
    }

    fun ungroupTabGroup(groupId: String) {
        val updated = _tabs.value.map { tab ->
            if (tab.groupId == groupId) tab.copy(groupId = null, groupName = null) else tab
        }
        setTabsAndActive(newTabs = updated)
        emitMessage("Group unstacked")
    }

    fun closeTabGroup(groupId: String) {
        val toClose = _tabs.value.filter { it.groupId == groupId }
        if (toClose.isEmpty()) return
        val closedIds = toClose.map { it.id }.toSet()
        toClose.forEach {
            bypassedSslHosts.remove(it.id)
            webViewManager.destroyTab(it.id)
        }
        _tabPreviews.update { current -> current.filterKeys { it !in closedIds } }
        _tabVisitHistory.update { it.filterNot { id -> id in closedIds } }
        val remaining = _tabs.value.filterNot { it.id in closedIds }
        if (remaining.isEmpty()) {
            val fresh = BrowserTab()
            setTabsAndActive(newTabs = listOf(fresh), newActiveId = fresh.id)
            lockIncognitoVault(lockOverlayIfActive = false)
        } else {
            val nextActiveId = if (remaining.none { it.id == _activeTabId.value }) {
                pickSafeNextActiveTabId(remaining, 0)
            } else {
                _activeTabId.value
            }
            switchToTabRespectingLock(nextActiveId, updatedTabs = remaining)
            if (remaining.none { it.isIncognito }) {
                lockIncognitoVault(lockOverlayIfActive = false)
            }
        }
        emitMessage("Closed ${toClose.size} tabs")
    }

    fun openNewTabInGroup(groupId: String, groupName: String, isIncognito: Boolean) {
        val cleanName = groupName.trim().ifBlank { "Group" }
        val beforeIds = _tabs.value.map { it.id }.toSet()
        openNewTab(isIncognito = isIncognito)
        val created = _tabs.value.firstOrNull { it.id !in beforeIds && it.isIncognito == isIncognito }
        if (created != null) {
            updateTab(created.id) { it.copy(groupId = groupId, groupName = cleanName) }
        }
    }

    private fun pickSafeNextActiveTabId(remaining: List<BrowserTab>, closedIndex: Int): String {
        val remainingIds = remaining.map { it.id }.toSet()
        val lockedIncognitoIds = if (_incognitoUnlocked.value) emptySet()
        else remaining.filter { it.isIncognito }.map { it.id }.toSet()

        val recentSafeId = _tabVisitHistory.value.lastOrNull { it in remainingIds && it !in lockedIncognitoIds }
        if (recentSafeId != null) return recentSafeId

        val fallbackSafe = remaining.firstOrNull { it.id !in lockedIncognitoIds }
        if (fallbackSafe != null) return fallbackSafe.id

        val nextIndex = (closedIndex - 1).coerceAtLeast(0).coerceAtMost(remaining.lastIndex)
        return remaining[nextIndex].id
    }

    private fun switchToTabRespectingLock(targetId: String, updatedTabs: List<BrowserTab>? = null) {
        val pool = updatedTabs ?: _tabs.value
        val target = pool.firstOrNull { it.id == targetId } ?: return
        setTabsAndActive(newTabs = updatedTabs, newActiveId = targetId)
        webViewManager.onActiveTabChanged(targetId)
        if (target.isIncognito && !_incognitoUnlocked.value) {
            _isIncognitoVaultLocked.value = true
            requireIncognitoAuth(IncognitoVaultPurpose.UNLOCK_INCOGNITO_TABS, pendingTabId = targetId)
        } else if (!target.isIncognito) {
            lockIncognitoVault(lockOverlayIfActive = false)
        } else {
            _isIncognitoVaultLocked.value = false
        }
    }

    fun closeAllTabs(incognitoOnly: Boolean) {
        val toClose = _tabs.value.filter { it.isIncognito == incognitoOnly }
        val closedIds = toClose.map { it.id }.toSet()
        toClose.forEach {
            bypassedSslHosts.remove(it.id)
            webViewManager.destroyTab(it.id)
        }
        _tabPreviews.update { current -> current.filterKeys { it !in closedIds } }
        _tabVisitHistory.update { it.filterNot { id -> id in closedIds } }
        val remaining = _tabs.value.filterNot { it.isIncognito == incognitoOnly }
        if (incognitoOnly) {
            lockIncognitoVault(lockOverlayIfActive = false)
            webViewManager.clearIncognitoSessionArtifacts(clearPersistentIfSafe = true)
        }
        if (remaining.isEmpty()) {
            val fresh = BrowserTab()
            setTabsAndActive(newTabs = listOf(fresh), newActiveId = fresh.id)
            lockIncognitoVault(lockOverlayIfActive = false)
        } else {
            val nextActiveId = if (remaining.none { it.id == _activeTabId.value }) {
                pickSafeNextActiveTabId(remaining, 0)
            } else {
                _activeTabId.value
            }
            switchToTabRespectingLock(nextActiveId, updatedTabs = remaining)
        }
    }

    fun toggleDesktopMode() {
        val tab = activeTab.value
        val next = !tab.desktopMode
        updateTab(tab.id) { it.copy(desktopMode = next) }
        webViewManager.setDesktopMode(tab.id, next)
        emitMessage(if (next) "Desktop site enabled" else "Mobile site enabled")
    }

    fun toggleFullscreenMode() {
        _isFullscreenMode.update { !it }
    }

    fun exitFullscreenVideo() {
        _fullscreenVideoView.value = null
        fullscreenVideoCallback?.onCustomViewHidden()
        fullscreenVideoCallback = null
    }

    // Find in Page
    fun openFindInPage() {
        _activeOverlay.value = BrowserOverlay.None
        _findInPage.value = FindInPageState(isActive = true)
    }

    fun updateFindQuery(query: String) {
        _findInPage.update { it.copy(query = query) }
        webViewManager.findInPage(activeTab.value.id, query)
    }

    fun findNextMatch(forward: Boolean) {
        webViewManager.findNext(activeTab.value.id, forward)
    }

    fun closeFindInPage() {
        webViewManager.clearFindMatches(activeTab.value.id)
        _findInPage.value = FindInPageState()
    }

    // Reading Mode
    fun openReadingMode() {
        val tab = activeTab.value
        if (tab.isHome) {
            emitMessage("Open a webpage first to use Reading Mode.")
            return
        }
        _activeOverlay.value = BrowserOverlay.ReadingMode
        _readingArticle.value = ReadingArticle(isLoading = true, title = tab.title)
        webViewManager.extractReadableArticle(tab.id) { title, byline, paragraphs ->
            _readingArticle.value = ReadingArticle(
                isLoading = false,
                title = title,
                byline = byline,
                paragraphs = paragraphs
            )
        }
    }

    // Translate current webpage
    fun translateCurrentPage() {
        val tab = activeTab.value
        if (tab.isHome) {
            emitMessage("Open a webpage first to translate it.")
            return
        }
        val translateUrl = UrlResolver.buildTranslateUrl(tab.url)
        navigateActiveTab(translateUrl)
        emitMessage("Opening translated page...")
    }

    // Bookmarks & History & Shortcuts & Notes
    fun toggleCurrentBookmark() {
        val tab = activeTab.value
        if (tab.isHome) {
            emitMessage("Navigate to a website to bookmark it.")
            return
        }
        viewModelScope.launch {
            val added = repository.toggleBookmark(tab.title, tab.url)
            emitMessage(if (added) "Saved to Bookmarks" else "Removed from Bookmarks")
        }
    }

    fun deleteBookmark(id: Long) = viewModelScope.launch { repository.deleteBookmark(id) }

    fun deleteHistoryItem(id: Long) = viewModelScope.launch { repository.deleteHistoryItem(id) }

    fun clearCookiesOnly() {
        webViewManager.clearCookiesOnly()
        emitMessage("Browser cookies cleared")
    }

    fun clearAllBrowsingData() = viewModelScope.launch {
        repository.clearHistory()
        webViewManager.clearAllBrowsingData()
        adBlockEngine.resetStats()
        emitMessage("History, cache, and site cookies cleared")
    }

    fun addShortcut(title: String, rawUrl: String, accentHex: String = "#38BDF8") {
        val resolved = UrlResolver.resolveInput(rawUrl, settings.value.searchEngine, settings.value.httpsOnlyMode)
        viewModelScope.launch {
            repository.addShortcut(title.ifBlank { UrlResolver.displayHostOrTitle(resolved, "Site") }, resolved, accentHex)
            emitMessage("Shortcut added")
        }
    }

    fun deleteShortcut(id: Long) = viewModelScope.launch { repository.deleteShortcut(id) }

    fun saveQuickNote(id: Long = 0L, title: String, content: String, sourceUrl: String = "") {
        viewModelScope.launch {
            repository.saveQuickNote(
                QuickNoteEntity(
                    id = id,
                    title = title.trim().ifBlank { "Untitled Note" },
                    content = content.trim(),
                    sourceUrl = sourceUrl.trim(),
                    updatedAt = System.currentTimeMillis()
                )
            )
            emitMessage("Note saved")
        }
    }

    fun deleteQuickNote(id: Long) = viewModelScope.launch { repository.deleteQuickNote(id) }

    // Downloads
    fun startFileDownload(
        url: String,
        userAgent: String? = null,
        contentDisposition: String? = null,
        mimeType: String? = null,
        fromWebView: Boolean = false
    ) {
        val currentTab = activeTab.value
        val safeReferer = if (fromWebView && !currentTab.isIncognito) currentTab.url else null
        downloadManager.startDownload(
            url = url,
            userAgent = userAgent,
            contentDisposition = contentDisposition,
            mimeType = mimeType,
            refererUrl = safeReferer
        ) { statusMessage ->
            if (statusMessage.startsWith("Blob ") || statusMessage.startsWith("Unsupported ")) {
                emitMessage(statusMessage)
            } else {
                emitMessage("Downloading $statusMessage")
            }
        }
    }

    fun pauseDownload(id: Long) = downloadManager.pauseDownload(id)
    fun resumeDownload(id: Long) = downloadManager.resumeDownload(id)
    fun retryDownload(id: Long) = downloadManager.retryDownload(id)
    fun deleteDownload(id: Long) {
        downloadManager.deleteDownload(id) { deletedName ->
            emitMessage("Deleted $deletedName from device")
        }
    }

    fun openDownloadedFile(item: DownloadEntity) {
        val isApk = item.fileName.endsWith(".apk", ignoreCase = true) ||
            item.fileName.endsWith(".apks", ignoreCase = true) ||
            item.fileName.endsWith(".xapk", ignoreCase = true)
        if (!isApk && File(item.filePath).exists() && com.example.ui.screens.detectInAppViewerKind(item) != null) {
            _activeInAppMedia.value = item
            return
        }
        openDownloadedFileExternally(item)
    }

    fun openDownloadedFileExternally(item: DownloadEntity) {
        when (val outcome = downloadManager.openDownloadedFile(item)) {
            OpenFileOutcome.Opened -> Unit
            is OpenFileOutcome.NeedsUnknownSourcesPermission -> {
                _pendingUnknownSourcesInstall.value = outcome.item
            }
            is OpenFileOutcome.SignatureConflict -> {
                _pendingSignatureConflict.value = outcome.item
            }
            is OpenFileOutcome.Error -> emitMessage(outcome.message)
        }
    }

    fun closeInAppMedia() {
        _activeInAppMedia.value = null
    }

    fun dismissSignatureConflictDialog() {
        _pendingSignatureConflict.value = null
    }

    fun dismissUnknownSourcesPrompt() {
        _pendingUnknownSourcesInstall.value = null
    }

    fun resumePendingApkInstallAfterSettings() {
        val pending = _pendingUnknownSourcesInstall.value ?: return
        _pendingUnknownSourcesInstall.value = null
        if (downloadManager.canInstallUnknownApps()) {
            openDownloadedFile(pending)
        } else {
            emitMessage("Enable 'Allow from this source' in Settings to install ${pending.fileName}")
        }
    }

    fun shareDownloadedFile(item: DownloadEntity) {
        val res = downloadManager.shareDownloadedFile(item)
        res.onFailure { emitMessage(it.localizedMessage ?: "Unable to share file") }
    }

    fun setDownloadFolderName(folderName: String) {
        val sanitized = NovaDownloadManager.sanitizeFolderName(folderName)
        viewModelScope.launch {
            repository.setDownloadFolder(folderName = sanitized, treeUri = "")
            downloadManager.updateDownloadLocation(sanitized, "")
            emitMessage("Downloads will save in Download/$sanitized")
        }
    }

    fun setDownloadTreeFolder(treeUri: Uri) {
        val displayName = downloadManager.resolveTreeFolderDisplayName(treeUri)
        val uriString = treeUri.toString()
        viewModelScope.launch {
            repository.setDownloadFolder(folderName = displayName, treeUri = uriString)
            downloadManager.updateDownloadLocation(displayName, uriString)
            emitMessage("Downloads will save in folder: $displayName")
        }
    }

    fun resetDownloadFolderToDefault() {
        val defaultName = NovaDownloadManager.DEFAULT_DOWNLOAD_FOLDER
        viewModelScope.launch {
            repository.setDownloadFolder(folderName = defaultName, treeUri = "")
            downloadManager.updateDownloadLocation(defaultName, "")
            emitMessage("Download folder reset to Download/$defaultName")
        }
    }

    fun burnIncognitoSession() {
        closeAllTabs(incognitoOnly = true)
        emitMessage("Private session burned & cookies wiped")
    }

    fun installSiteAsWebApp(title: String, url: String) {
        val result = WebAppInstaller.installWebsiteToHomeScreen(getApplication(), title, url)
        result.onSuccess { pinned ->
            if (pinned) {
                emitMessage("Installing '$title' to Home Screen...")
            } else {
                addShortcut(title, url)
                emitMessage("Launcher pin unavailable — added '$title' to NOVA Quick Launch")
            }
        }.onFailure { err ->
            emitMessage(err.localizedMessage ?: "Unable to install website")
        }
    }

    // Ad Blocker
    fun setAdBlockEnabled(enabled: Boolean) = viewModelScope.launch {
        repository.setAdBlockEnabled(enabled)
        emitMessage(if (enabled) "Nova Ad Shield enabled" else "Nova Ad Shield paused")
    }

    fun setTrackerBlockEnabled(enabled: Boolean) = viewModelScope.launch {
        repository.setTrackerBlockEnabled(enabled)
    }

    fun toggleCurrentSiteAllowlist() {
        val host = UrlResolver.extractHost(activeTab.value.url).removePrefix("www.")
        if (host.isBlank()) return
        viewModelScope.launch {
            if (adBlockEngine.isHostAllowlisted(host)) {
                repository.removeAllowlistHost(host)
                emitMessage("Shield re-enabled on $host")
            } else {
                repository.addAdBlockRule(host, isAllowlist = true)
                emitMessage("Allowlisted $host")
            }
        }
    }

    fun addAdBlockRule(pattern: String, isAllowlist: Boolean) = viewModelScope.launch {
        repository.addAdBlockRule(pattern, isAllowlist)
    }

    fun toggleAdBlockRule(id: Long, enabled: Boolean) = viewModelScope.launch {
        repository.setAdBlockRuleEnabled(id, enabled)
    }

    fun deleteAdBlockRule(id: Long) = viewModelScope.launch {
        repository.deleteAdBlockRule(id)
    }

    // SSL Warning resolution
    fun cancelSslConnection() {
        _sslWarning.value?.handler?.cancel()
        _sslWarning.value = null
        emitMessage("Blocked untrusted HTTPS certificate")
    }

    fun proceedUnsafeSslConnection() {
        val req = _sslWarning.value ?: return
        bypassedSslHosts.getOrPut(req.tabId) { ConcurrentHashMap.newKeySet() }.add(req.host)
        updateTab(req.tabId) { it.copy(securityState = PageSecurityState.CERT_ERROR) }
        req.handler.proceed()
        _sslWarning.value = null
        emitMessage("Proceeding with unverified certificate")
    }

    // Site Permission Prompt resolution
    fun resolveSitePermission(granted: Boolean) {
        when (val prompt = _sitePermissionPrompt.value) {
            is SitePermissionPrompt.WebMedia -> {
                if (granted) prompt.request.grant(prompt.resources) else prompt.request.deny()
            }
            is SitePermissionPrompt.Geolocation -> {
                prompt.callback.invoke(prompt.origin, granted, false)
            }
            is SitePermissionPrompt.WebNotification -> {
                viewModelScope.launch {
                    repository.setSiteNotificationRule(
                        host = prompt.host,
                        allowed = granted,
                        soundId = settings.value.siteNotificationSoundId
                    )
                }
                if (prompt.tabId != null && prompt.jsCallbackId != null) {
                    webViewManager.resolveJsNotificationPermission(prompt.tabId, prompt.jsCallbackId, granted)
                }
                emitMessage(
                    if (granted) "Notifications enabled for ${prompt.host}"
                    else "Notifications blocked for ${prompt.host}"
                )
            }
            null -> Unit
        }
        _sitePermissionPrompt.value = null
    }

    fun setSiteNotificationEnabled(host: String, allowed: Boolean, soundId: String = settings.value.siteNotificationSoundId) {
        val clean = host.trim().lowercase().removePrefix("www.")
        if (clean.isEmpty()) return
        viewModelScope.launch {
            if (allowed && !settings.value.notificationsEnabled) {
                repository.setNotificationsEnabled(true)
            }
            repository.setSiteNotificationRule(clean, allowed, soundId)
            emitMessage(if (allowed) "Site notifications enabled for $clean" else "Site notifications disabled for $clean")
        }
    }

    fun setSiteNotificationSoundForHost(host: String, soundId: String) {
        val clean = host.trim().lowercase().removePrefix("www.")
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val current = siteNotificationRules.value.firstOrNull { it.host == clean }
            repository.setSiteNotificationRule(clean, current?.allowed ?: true, soundId)
            NovaNotificationHelper.previewSound(getApplication(), NovaNotificationSound.fromId(soundId))
        }
    }

    fun deleteSiteNotificationRule(host: String) = viewModelScope.launch {
        repository.deleteSiteNotificationRule(host)
    }

    fun sendTestSiteNotification(host: String = "nova.browser", soundId: String = settings.value.siteNotificationSoundId) {
        val sound = NovaNotificationSound.fromId(soundId)
        NovaNotificationHelper.previewSound(getApplication(), sound)
        NovaNotificationHelper.showSiteNotification(
            context = getApplication(),
            host = host,
            title = "Site Alert · $host",
            body = "Notifications active using ${sound.label} sound",
            sound = sound,
            targetUrl = "https://$host"
        )
    }

    // File chooser resolution
    fun completeFileChooser(uris: List<Uri>?) {
        val pending = _pendingFileChooser.value ?: return
        pending.first.onReceiveValue(uris?.toTypedArray())
        _pendingFileChooser.value = null
    }

    // Incognito PIN Vault
    fun requestUnlockIncognitoSection() {
        if (_incognitoUnlocked.value) return
        requireIncognitoAuth(IncognitoVaultPurpose.UNLOCK_INCOGNITO_TABS)
    }

    fun requestChangeIncognitoPin() {
        val s = settings.value
        if (!isPrivateVaultConfigured(s)) {
            clearPendingAuthAction()
            _incognitoPinChallenge.value = IncognitoPinChallenge(IncognitoVaultPurpose.SETUP_INCOGNITO_PIN)
            return
        }
        requireIncognitoAuth(IncognitoVaultPurpose.CHANGE_INCOGNITO_PIN)
    }

    fun requestDisableIncognitoPin() {
        val s = settings.value
        if (!isPrivateVaultConfigured(s)) {
            disableIncognitoPin()
            return
        }
        requireIncognitoAuth(IncognitoVaultPurpose.DISABLE_INCOGNITO_PIN)
    }

    fun onBiometricUnlockSucceeded() {
        failedPinAttempts = 0
        pinLockoutUntilMs = 0L
        val pendingPurpose = _incognitoPinChallenge.value?.purpose
        _incognitoPinChallenge.value = null
        completeAuthenticatedIncognitoAction(pendingPurpose)
    }

    fun onBiometricFallbackToPin() {
        val s = settings.value
        if (_incognitoPinChallenge.value == null) {
            _incognitoPinChallenge.value = IncognitoPinChallenge(
                if (isPrivateVaultConfigured(s)) IncognitoVaultPurpose.UNLOCK_INCOGNITO_TABS
                else IncognitoVaultPurpose.SETUP_INCOGNITO_PIN
            )
        }
    }

    fun exitLockedIncognitoToNormalTab() {
        val normal = _tabs.value.firstOrNull { !it.isIncognito }
        clearPendingAuthAction()
        _incognitoPinChallenge.value = null
        lockIncognitoVault(lockOverlayIfActive = false)
        if (normal != null) {
            setTabsAndActive(newActiveId = normal.id)
        } else {
            createAndActivateTab(isIncognito = false)
        }
    }

    fun submitIncognitoPin(pin: String) {
        val s = settings.value
        val challenge = _incognitoPinChallenge.value ?: IncognitoPinChallenge(
            if (isPrivateVaultConfigured(s)) IncognitoVaultPurpose.UNLOCK_INCOGNITO_TABS
            else IncognitoVaultPurpose.SETUP_INCOGNITO_PIN
        )
        if (challenge.purpose == IncognitoVaultPurpose.SETUP_INCOGNITO_PIN) {
            val trimmed = pin.trim()
            if (trimmed.length < 4) {
                _incognitoPinChallenge.value = challenge.copy(
                    errorMessage = "Password / PIN must be at least 4 characters."
                )
                return
            }
            viewModelScope.launch {
                val salt = SecurityUtils.generateSalt()
                val hash = SecurityUtils.hashPin(trimmed, salt)
                repository.setIncognitoPin(hash, salt)
                failedPinAttempts = 0
                pinLockoutUntilMs = 0L
                _incognitoPinChallenge.value = null
                if (pendingAuthPurpose == IncognitoVaultPurpose.OPEN_INCOGNITO_TAB ||
                    pendingAuthPurpose == IncognitoVaultPurpose.UNLOCK_INCOGNITO_TABS
                ) {
                    completeAuthenticatedIncognitoAction(pendingAuthPurpose)
                } else {
                    clearPendingAuthAction()
                    _incognitoUnlocked.value = activeTab.value.isIncognito
                    _isIncognitoVaultLocked.value = false
                }
                emitMessage("Private tab password / PIN lock enabled")
            }
            return
        }

        val now = System.currentTimeMillis()
        if (now < pinLockoutUntilMs) {
            val remainingSec = ((pinLockoutUntilMs - now) / 1000L).coerceAtLeast(1L)
            _incognitoPinChallenge.value = challenge.copy(
                errorMessage = "Too many attempts. Try again in ${remainingSec}s."
            )
            return
        }

        if (SecurityUtils.verifyPin(pin.trim(), s.incognitoPinHash, s.incognitoPinSalt)) {
            failedPinAttempts = 0
            pinLockoutUntilMs = 0L
            _incognitoPinChallenge.value = null
            completeAuthenticatedIncognitoAction(challenge.purpose)
        } else {
            failedPinAttempts++
            if (failedPinAttempts >= 5) {
                pinLockoutUntilMs = now + 30_000L
                failedPinAttempts = 0
                _incognitoPinChallenge.value = challenge.copy(
                    errorMessage = "Too many failed attempts. Wait 30 seconds."
                )
            } else {
                val left = 5 - failedPinAttempts
                _incognitoPinChallenge.value = challenge.copy(
                    errorMessage = "Incorrect password / PIN ($left attempts remaining)."
                )
            }
        }
    }

    private fun completeAuthenticatedIncognitoAction(purpose: IncognitoVaultPurpose?) {
        val targetPurpose = if (purpose == IncognitoVaultPurpose.CHANGE_INCOGNITO_PIN ||
            purpose == IncognitoVaultPurpose.DISABLE_INCOGNITO_PIN
        ) {
            purpose
        } else {
            pendingAuthPurpose ?: purpose
        }
        val targetTabId = pendingAuthTabId
        val targetUrl = pendingAuthUrl
        val targetParentTabId = pendingAuthParentTabId
        clearPendingAuthAction()

        when (targetPurpose) {
            IncognitoVaultPurpose.OPEN_INCOGNITO_TAB -> {
                _incognitoUnlocked.value = true
                _isIncognitoVaultLocked.value = false
                createAndActivateTab(
                    isIncognito = true,
                    initialUrl = targetUrl,
                    parentTabId = targetParentTabId
                )
                emitMessage("Private Vault unlocked")
            }
            IncognitoVaultPurpose.UNLOCK_INCOGNITO_TABS -> {
                _incognitoUnlocked.value = true
                _isIncognitoVaultLocked.value = false
                if (targetTabId != null &&
                    targetTabId != _activeTabId.value &&
                    _tabs.value.any { it.id == targetTabId }
                ) {
                    selectTab(targetTabId)
                }
                emitMessage("Private Vault unlocked")
            }
            IncognitoVaultPurpose.CHANGE_INCOGNITO_PIN -> {
                _incognitoPinChallenge.value = IncognitoPinChallenge(IncognitoVaultPurpose.SETUP_INCOGNITO_PIN)
            }
            IncognitoVaultPurpose.DISABLE_INCOGNITO_PIN -> {
                disableIncognitoPin()
            }
            else -> {
                _incognitoUnlocked.value = true
                _isIncognitoVaultLocked.value = false
                emitMessage("Private Vault unlocked")
            }
        }
    }

    fun dismissIncognitoPinChallenge() {
        clearPendingAuthAction()
        _incognitoPinChallenge.value = null
    }

    fun setupIncognitoPin(pin: String) {
        val trimmed = pin.trim()
        if (trimmed.length < 4) {
            emitMessage("Password / PIN must be at least 4 characters")
            return
        }
        viewModelScope.launch {
            val salt = SecurityUtils.generateSalt()
            val hash = SecurityUtils.hashPin(trimmed, salt)
            repository.setIncognitoPin(hash, salt)
            failedPinAttempts = 0
            pinLockoutUntilMs = 0L
            // Keep Private Vault locked on normal tabs so next Private entry immediately requires verification
            _incognitoUnlocked.value = activeTab.value.isIncognito
            _isIncognitoVaultLocked.value = false
            emitMessage("Private tab password / PIN lock enabled")
        }
    }

    private fun disableIncognitoPin() = viewModelScope.launch {
        repository.clearIncognitoPin()
        failedPinAttempts = 0
        pinLockoutUntilMs = 0L
        _incognitoUnlocked.value = activeTab.value.isIncognito
        _isIncognitoVaultLocked.value = false
        emitMessage("Private tab PIN reset — new PIN required on next Private access")
    }

    // VPN Controls
    fun startVpnConnection() {
        val s = settings.value
        NovaVpnService.startConnect(
            context = getApplication(),
            dnsServer = s.vpnDnsServer,
            gateway = s.vpnGatewayAddress,
            netShieldEnabled = s.vpnNetShieldEnabled,
            dohEnabled = s.vpnDohEnabled
        )
    }

    fun stopVpnConnection() {
        NovaVpnService.startDisconnect(getApplication())
    }

    fun setVpnNetShieldEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setVpnNetShieldEnabled(enabled)
            if (vpnState.value.status == VpnConnectionStatus.CONNECTED_LOCAL_TUN) {
                val s = settings.value
                NovaVpnService.startConnect(
                    context = getApplication(),
                    dnsServer = s.vpnDnsServer,
                    gateway = s.vpnGatewayAddress,
                    netShieldEnabled = enabled,
                    dohEnabled = s.vpnDohEnabled
                )
            }
            emitMessage(if (enabled) "VPN NetShield Ad & Tracker Filter enabled" else "VPN NetShield paused")
        }
    }

    fun setVpnDohEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setVpnDohEnabled(enabled)
            if (vpnState.value.status == VpnConnectionStatus.CONNECTED_LOCAL_TUN) {
                val s = settings.value
                NovaVpnService.startConnect(
                    context = getApplication(),
                    dnsServer = s.vpnDnsServer,
                    gateway = s.vpnGatewayAddress,
                    netShieldEnabled = s.vpnNetShieldEnabled,
                    dohEnabled = enabled
                )
            }
            emitMessage(if (enabled) "Encrypted DNS-over-HTTPS (DoH) enabled" else "Switched to standard UDP DNS")
        }
    }

    // Multi-Country Onion VPN Controls
    fun connectOnionVpn(countryCode: String = settings.value.vpnCountryCode) {
        _vpnPublicIp.value = VpnPublicIpState()
        viewModelScope.launch {
            repository.setVpnCountryCode(countryCode)
            onionVpnManager.connect(
                countryCode = countryCode,
                webrtcGuardEnabled = settings.value.vpnWebRtcGuardEnabled
            )
        }
    }

    fun selectOnionCountry(countryCode: String) {
        _vpnPublicIp.value = VpnPublicIpState()
        viewModelScope.launch {
            repository.setVpnCountryCode(countryCode)
            if (onionVpnState.value.isConnected) {
                onionVpnManager.switchCountry(countryCode)
            } else {
                onionVpnManager.connect(
                    countryCode = countryCode,
                    webrtcGuardEnabled = settings.value.vpnWebRtcGuardEnabled
                )
            }
        }
    }

    fun disconnectOnionVpn() {
        _vpnPublicIp.value = VpnPublicIpState()
        onionVpnManager.disconnect()
    }

    fun rotateOnionCircuit() {
        _vpnPublicIp.value = VpnPublicIpState()
        onionVpnManager.newIdentity()
        emitMessage("Rotating encrypted exit circuit...")
    }

    fun refreshOnionCountries() {
        onionVpnManager.refreshCountries()
    }

    fun setVpnWebRtcGuardEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setVpnWebRtcGuardEnabled(enabled)
            onionVpnManager.setWebRtcGuardEnabled(enabled)
            emitMessage(if (enabled) "WebRTC IP Leak Guard enabled" else "WebRTC IP Leak Guard disabled")
        }
    }

    fun checkVpnPublicIp() {
        if (_vpnPublicIp.value.isChecking) return
        if (OnionVpnStateHolder.isBootstrappingOrSwitching()) {
            _vpnPublicIp.value = VpnPublicIpState(
                isChecking = false,
                errorMessage = "Waiting for encrypted tunnel circuit to finish..."
            )
            return
        }
        val activeProxy = OnionVpnStateHolder.activeHttpProxy()
        if (OnionVpnStateHolder.isConnected() && activeProxy == null) {
            _vpnPublicIp.value = VpnPublicIpState(
                isChecking = false,
                errorMessage = "Tunnel port unavailable. Try Reconnecting."
            )
            return
        }
        _vpnPublicIp.update { it.copy(isChecking = true, errorMessage = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val client = if (activeProxy != null) {
                vpnIpClient.newBuilder()
                    .proxy(activeProxy)
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(15, TimeUnit.SECONDS)
                    .build()
            } else {
                vpnIpClient
            }
            val result = runCatching {
                val req = Request.Builder().url("https://ipwho.is/").build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    val json = JSONObject(body)
                    if (resp.isSuccessful && json.optBoolean("success", true)) {
                        val ip = json.optString("ip", "")
                        val country = json.optString("country", "")
                        val isp = json.optJSONObject("connection")?.optString("isp", "").orEmpty()
                        if (ip.isNotBlank()) {
                            return@runCatching VpnPublicIpState(
                                isChecking = false,
                                ipAddress = ip,
                                country = country,
                                isp = isp
                            )
                        }
                    }
                    null
                }
            }.getOrNull() ?: runCatching {
                val req = Request.Builder().url("https://api.ipify.org?format=json").build()
                client.newCall(req).execute().use { resp ->
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val ip = json.optString("ip", "")
                    if (resp.isSuccessful && ip.isNotBlank()) {
                        VpnPublicIpState(isChecking = false, ipAddress = ip)
                    } else null
                }
            }.getOrNull()

            _vpnPublicIp.value = result ?: VpnPublicIpState(
                isChecking = false,
                errorMessage = if (activeProxy != null) {
                    "Exit IP check timed out through tunnel. Try New Circuit or another country."
                } else {
                    "Unable to check exit IP right now. Verify internet connection."
                }
            )
        }
    }

    private fun installedAppVersionName(): String {
        val ctx = getApplication<Application>()
        return runCatching {
            val info = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                ctx.packageManager.getPackageInfo(
                    ctx.packageName,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            }
            info.versionName ?: "1.0.23"
        }.getOrDefault("1.0.23")
    }

    fun checkForAppUpdates(silent: Boolean = false) {
        if (_isCheckingForUpdates.value) return
        _isCheckingForUpdates.value = true
        viewModelScope.launch {
            val currentVersion = installedAppVersionName()
            val result = withContext(Dispatchers.IO) {
                GitHubUpdateChecker.fetchLatestUpdate(currentVersion)
            }
            _isCheckingForUpdates.value = false
            result.onSuccess { update ->
                if (update != null) {
                    if (!silent || dismissedUpdateTagThisSession != update.releaseTag) {
                        _availableAppUpdate.value = update
                    }
                } else if (!silent) {
                    emitMessage("Nova Browser v$currentVersion is already up to date")
                }
            }.onFailure {
                if (!silent) {
                    emitMessage("Could not check GitHub updates right now")
                }
            }
        }
    }

    fun dismissAvailableUpdate() {
        dismissedUpdateTagThisSession = _availableAppUpdate.value?.releaseTag
        _activeUpdateDownloadUrl.value = null
        autoInstallUpdateUrl = null
        _availableAppUpdate.value = null
    }

    fun startAppUpdateInstall(info: AppUpdateInfo) {
        val alreadyCompleted = downloads.value.firstOrNull {
            it.url == info.apkDownloadUrl &&
                it.downloadStatus == DownloadStatus.COMPLETED &&
                File(it.filePath).let { f -> f.exists() && f.length() > 500_000L }
        }
        if (alreadyCompleted != null) {
            _activeUpdateDownloadUrl.value = null
            autoInstallUpdateUrl = null
            _availableAppUpdate.value = null
            openDownloadedFile(alreadyCompleted)
            return
        }
        downloads.value.filter {
            it.url == info.apkDownloadUrl &&
                (it.downloadStatus == DownloadStatus.FAILED ||
                    it.downloadStatus == DownloadStatus.CANCELLED ||
                    (it.downloadStatus == DownloadStatus.COMPLETED && File(it.filePath).length() <= 500_000L))
        }.forEach { stale ->
            downloadManager.deleteDownload(stale.id)
        }
        val alreadyActive = downloads.value.firstOrNull {
            it.url == info.apkDownloadUrl &&
                (it.downloadStatus == DownloadStatus.DOWNLOADING ||
                    it.downloadStatus == DownloadStatus.QUEUED)
        }
        autoInstallUpdateUrl = info.apkDownloadUrl
        _activeUpdateDownloadUrl.value = info.apkDownloadUrl
        if (alreadyActive != null) {
            emitMessage("Downloading update ${alreadyActive.fileName}...")
            return
        }
        downloadManager.startDownload(
            url = info.apkDownloadUrl,
            mimeType = "application/vnd.android.package-archive",
            onStarted = { fileName ->
                emitMessage("Downloading update $fileName...")
            }
        )
    }

    // Settings updates
    fun updateThemeMode(mode: AppThemeMode) = viewModelScope.launch { repository.updateThemeMode(mode) }
    fun updateSearchEngine(engine: SearchEngine) = viewModelScope.launch { repository.updateSearchEngine(engine) }
    fun updateCustomHomepage(url: String) = viewModelScope.launch {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) {
            repository.updateCustomHomepage("")
            emitMessage("Homepage reset to NOVA Pro Home")
            return@launch
        }
        val resolved = UrlResolver.resolveInput(trimmed, settings.value.searchEngine, settings.value.httpsOnlyMode)
        if (!resolved.startsWith("http://") && !resolved.startsWith("https://")) {
            emitMessage("Enter a valid http:// or https:// website address")
            return@launch
        }
        repository.updateCustomHomepage(resolved)
        emitMessage("Custom homepage saved")
    }
    fun setHttpsOnlyMode(enabled: Boolean) = viewModelScope.launch { repository.setHttpsOnlyMode(enabled) }
    fun setCookiesEnabled(enabled: Boolean) = viewModelScope.launch {
        repository.setCookiesEnabled(enabled)
        emitMessage(if (enabled) "Cookies enabled" else "Cookies disabled")
    }
    fun setThirdPartyCookiesEnabled(enabled: Boolean) = viewModelScope.launch {
        repository.setThirdPartyCookiesEnabled(enabled)
        emitMessage(if (enabled) "Third-party cookies allowed" else "Third-party cookies blocked")
    }
    fun setDoNotTrackEnabled(enabled: Boolean) = viewModelScope.launch {
        repository.setDoNotTrackEnabled(enabled)
        emitMessage(if (enabled) "Do Not Track (DNT + GPC) ON" else "Do Not Track OFF")
    }
    fun setBlockImagesEnabled(enabled: Boolean) = viewModelScope.launch {
        repository.setBlockImagesEnabled(enabled)
        emitMessage(if (enabled) "Data Saver: images blocked" else "Images enabled")
    }
    fun setKeepScreenOn(enabled: Boolean) = viewModelScope.launch {
        repository.setKeepScreenOn(enabled)
        emitMessage(if (enabled) "Keep Screen On enabled" else "Keep Screen On disabled")
    }
    fun setClearDataOnExit(enabled: Boolean) = viewModelScope.launch {
        repository.setClearDataOnExit(enabled)
        emitMessage(if (enabled) "Auto-clear data on exit ON" else "Auto-clear data on exit OFF")
    }
    fun setJavaScriptEnabled(enabled: Boolean) = viewModelScope.launch { repository.setJavaScriptEnabled(enabled) }
    fun setPopupBlockingEnabled(enabled: Boolean) = viewModelScope.launch { repository.setPopupBlockingEnabled(enabled) }
    fun setPopupBlockMode(mode: PopupBlockMode) = viewModelScope.launch {
        repository.setPopupBlockMode(mode)
        _pendingPopupPermission.value = null
        val label = when (mode) {
            PopupBlockMode.ASK -> "Pop-ups set to Ask first"
            PopupBlockMode.AUTO_BLOCK -> "Pop-ups set to Auto Block"
            PopupBlockMode.OFF -> "Pop-up blocker turned Off"
        }
        emitMessage(label)
    }
    fun setShowBlockedAlerts(show: Boolean) = viewModelScope.launch { repository.setShowBlockedAlerts(show) }

    fun allowPendingPopup() {
        val pending = _pendingPopupPermission.value ?: return
        _pendingPopupPermission.value = null
        val (targetUrl, host) = pending
        webViewManager.allowPopupHostForSession(host)
        openNewTab(
            isIncognito = activeTab.value.isIncognito,
            initialUrl = targetUrl,
            parentTabId = activeTab.value.id
        )
    }

    fun denyPendingPopup() {
        val pending = _pendingPopupPermission.value ?: return
        _pendingPopupPermission.value = null
        webViewManager.denyPopupHostForSession(pending.second)
    }

    fun alwaysBlockPopups() {
        _pendingPopupPermission.value = null
        setPopupBlockMode(PopupBlockMode.AUTO_BLOCK)
    }

    fun dismissPendingPopupPrompt() {
        _pendingPopupPermission.value = null
    }

    fun setRedirectBlockMode(mode: RedirectBlockMode) = viewModelScope.launch {
        repository.setRedirectBlockMode(mode)
        _pendingRedirectPermission.value = null
        val label = when (mode) {
            RedirectBlockMode.ASK -> "Redirects set to Ask first"
            RedirectBlockMode.ALWAYS_BLOCK -> "Redirects always blocked (no popup)"
            RedirectBlockMode.OFF -> "Redirect blocker turned Off"
        }
        emitMessage(label)
    }

    fun allowPendingRedirect() {
        val pending = _pendingRedirectPermission.value ?: return
        _pendingRedirectPermission.value = null
        val (tabId, targetUrl, host) = pending
        webViewManager.allowRedirectHostForSession(host)
        webViewManager.loadUrl(tabId, targetUrl)
    }

    fun denyPendingRedirect() {
        val pending = _pendingRedirectPermission.value ?: return
        _pendingRedirectPermission.value = null
        webViewManager.denyRedirectHostForSession(pending.third)
    }

    fun alwaysBlockRedirects() {
        _pendingRedirectPermission.value = null
        setRedirectBlockMode(RedirectBlockMode.ALWAYS_BLOCK)
    }

    fun dismissPendingRedirectPrompt() {
        _pendingRedirectPermission.value = null
    }

    fun resetSiteBlocksAndReload() = viewModelScope.launch {
        webViewManager.resetSessionBlocks()
        repository.setBlockImagesEnabled(false)
        val tab = activeTab.value
        if (!tab.isHome) {
            webViewManager.reload(tab.id)
        }
        emitMessage("Images ON & blocked sites reset")
    }

    fun hasActiveBackgroundMedia(): Boolean {
        return settings.value.backgroundAudioMode != BackgroundAudioMode.NEVER &&
            webViewManager.hasActiveAllowedBackgroundMedia()
    }
    fun setAutoDarkWebsites(enabled: Boolean) = viewModelScope.launch { repository.setAutoDarkWebsites(enabled) }
    fun setShowTopBar(enabled: Boolean) = viewModelScope.launch {
        repository.setShowTopBar(enabled)
        _barsHiddenByScroll.value = false
    }
    fun setShowBottomBar(enabled: Boolean) = viewModelScope.launch {
        repository.setShowBottomBar(enabled)
        _barsHiddenByScroll.value = false
    }
    fun setAutoShowBarsOnScroll(enabled: Boolean) = viewModelScope.launch {
        repository.setAutoShowBarsOnScroll(enabled)
        if (!enabled) _barsHiddenByScroll.value = false
        emitMessage(if (enabled) "Auto-hide/show bars on scroll ON" else "Bars stay fixed on scroll")
    }
    fun setFloatingOrbPosition(xFraction: Float, yFraction: Float) = viewModelScope.launch {
        repository.setFloatingOrbPosition(xFraction, yFraction)
    }
    fun setTextZoomPercent(zoom: Int) = viewModelScope.launch { repository.setTextZoomPercent(zoom) }
    fun setAllowCameraSites(enabled: Boolean) = viewModelScope.launch { repository.setAllowCameraSites(enabled) }
    fun setAllowMicSites(enabled: Boolean) = viewModelScope.launch { repository.setAllowMicSites(enabled) }
    fun setAllowLocationSites(enabled: Boolean) = viewModelScope.launch { repository.setAllowLocationSites(enabled) }
    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch { repository.setNotificationsEnabled(enabled) }
    fun setSiteNotificationSound(soundId: String) = viewModelScope.launch { repository.setSiteNotificationSound(soundId) }
    fun setIncognitoBiometricEnabled(enabled: Boolean) = viewModelScope.launch { repository.setIncognitoBiometricEnabled(enabled) }
    fun setVpnDnsServer(dns: String) = viewModelScope.launch { repository.setVpnDnsServer(dns) }
    fun setVpnGatewayAddress(address: String) = viewModelScope.launch { repository.setVpnGatewayAddress(address) }

    fun setBackgroundAudioMode(mode: BackgroundAudioMode) = viewModelScope.launch {
        repository.setBackgroundAudioMode(mode)
        _pendingBackgroundAudioHost.value = null
        if (mode == BackgroundAudioMode.NEVER) {
            webViewManager.pauseAllMediaPlayback()
            NovaBackgroundAudioService.stop(getApplication())
            emitMessage("Background audio turned off")
        } else if (mode == BackgroundAudioMode.ALWAYS) {
            emitMessage("Background audio set to Always On")
        } else {
            emitMessage("Background audio set to Ask per site")
        }
    }

    fun allowBackgroundAudioForHost(host: String) {
        val clean = host.trim().lowercase().removePrefix("www.")
        if (clean.isNotBlank()) {
            deniedAudioHostsSession.remove(clean)
            allowedAudioHostsSession.add(clean)
            dismissedAudioPromptHosts.add(clean)
            webViewManager.updateBackgroundAudioHosts(allowedAudioHostsSession, deniedAudioHostsSession)
            emitMessage("Background sound active for $clean")
        }
        _pendingBackgroundAudioHost.value = null
    }

    fun denyBackgroundAudioForHost(host: String) {
        val clean = host.trim().lowercase().removePrefix("www.")
        if (clean.isNotBlank()) {
            allowedAudioHostsSession.remove(clean)
            deniedAudioHostsSession.add(clean)
            dismissedAudioPromptHosts.add(clean)
            webViewManager.updateBackgroundAudioHosts(allowedAudioHostsSession, deniedAudioHostsSession)
        }
        _pendingBackgroundAudioHost.value = null
    }

    fun dismissBackgroundAudioPrompt(host: String) {
        val clean = host.trim().lowercase().removePrefix("www.")
        if (clean.isNotBlank()) dismissedAudioPromptHosts.add(clean)
        _pendingBackgroundAudioHost.value = null
    }

    fun resetBackgroundAudioSiteDecisions() {
        allowedAudioHostsSession.clear()
        deniedAudioHostsSession.clear()
        dismissedAudioPromptHosts.clear()
        _pendingBackgroundAudioHost.value = null
        webViewManager.updateBackgroundAudioHosts(emptySet(), emptySet())
        emitMessage("Per-site background audio decisions reset")
    }

    fun toggleBuiltInExtension(extension: BuiltInExtension, enabled: Boolean) = viewModelScope.launch {
        val current = settings.value.enabledBuiltInExtensions.toMutableSet()
        if (enabled) current.add(extension) else current.remove(extension)
        repository.setEnabledBuiltInExtensionsRaw(NovaExtensionEngine.encodeEnabledBuiltIns(current))
        emitMessage(
            if (enabled) "Extension '${extension.title}' enabled"
            else "Extension '${extension.title}' paused"
        )
    }

    fun installUserExtensionFromCode(rawCode: String, fallbackName: String = "Custom Extension") =
        viewModelScope.launch {
            if (rawCode.isBlank()) {
                emitMessage("Extension script cannot be empty")
                return@launch
            }
            val parsed = NovaExtensionEngine.parseUserScript(rawCode, fallbackName)
            val current = settings.value.userExtensions.filterNot { it.name.equals(parsed.name, ignoreCase = true) }
            val updated = current + parsed
            repository.setUserExtensionsJson(NovaExtensionEngine.encodeUserExtensions(updated))
            emitMessage("Extension '${parsed.name}' installed & active")
        }

    fun installUserExtensionFromUrl(url: String) = viewModelScope.launch(Dispatchers.IO) {
        val result = NovaExtensionEngine.fetchUserScriptFromUrl(url)
        result.onSuccess { parsed ->
            val current = settings.value.userExtensions.filterNot { it.name.equals(parsed.name, ignoreCase = true) }
            val updated = current + parsed
            repository.setUserExtensionsJson(NovaExtensionEngine.encodeUserExtensions(updated))
            emitMessage("Extension '${parsed.name}' installed from URL")
        }.onFailure { err ->
            emitMessage(err.message ?: "Could not install extension from URL")
        }
    }

    fun saveCustomUserExtension(
        name: String,
        matchPattern: String,
        jsCode: String,
        cssCode: String,
        runAtStart: Boolean
    ) = viewModelScope.launch {
        val cleanName = name.trim().ifBlank { "Custom Script" }
        if (jsCode.isBlank() && cssCode.isBlank()) {
            emitMessage("Enter JavaScript or CSS code for the extension")
            return@launch
        }
        val patterns = matchPattern.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf("*://*/*") }
        val ext = NovaUserExtension(
            name = cleanName,
            version = "1.0",
            description = "User script (${patterns.joinToString(", ")})",
            matchPatterns = patterns,
            script = jsCode.trim(),
            css = cssCode.trim(),
            runAtDocumentStart = runAtStart,
            enabled = true
        )
        val updated = settings.value.userExtensions.filterNot { it.name.equals(cleanName, ignoreCase = true) } + ext
        repository.setUserExtensionsJson(NovaExtensionEngine.encodeUserExtensions(updated))
        emitMessage("Extension '${ext.name}' saved & active")
    }

    fun toggleUserExtension(id: String, enabled: Boolean) = viewModelScope.launch {
        val updated = settings.value.userExtensions.map {
            if (it.id == id) it.copy(enabled = enabled) else it
        }
        repository.setUserExtensionsJson(NovaExtensionEngine.encodeUserExtensions(updated))
    }

    fun deleteUserExtension(id: String) = viewModelScope.launch {
        val removed = settings.value.userExtensions.firstOrNull { it.id == id }
        val updated = settings.value.userExtensions.filterNot { it.id == id }
        repository.setUserExtensionsJson(NovaExtensionEngine.encodeUserExtensions(updated))
        if (removed != null) emitMessage("Removed extension '${removed.name}'")
    }

    private fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        synchronized(tabStateLock) {
            val current = _tabs.value
            var changed = false
            val updated = current.map { tab ->
                if (tab.id == tabId) {
                    val next = transform(tab)
                    if (next != tab) changed = true
                    next
                } else {
                    tab
                }
            }
            if (changed) {
                setTabsAndActive(newTabs = updated)
            }
        }
    }

    fun submitOwnReview(rating: Int, comment: String) {
        viewModelScope.launch {
            val account = userAccount.value
            val authorName = account?.displayName ?: account?.username ?: "Nova User"
            val authorAvatarHex = account?.avatarColorHex ?: "#8B5CF6"
            val authorId = account?.userId ?: "device_user"
            repository.addOrUpdateOwnReview(
                rating = rating,
                comment = comment,
                authorName = authorName,
                authorAvatarHex = authorAvatarHex,
                authorId = authorId
            )
            emitMessage("Review submitted! Thank you.")
        }
    }

    fun likeReview(id: Long) {
        viewModelScope.launch {
            repository.likeReview(id)
        }
    }

    fun deleteReview(id: Long) {
        viewModelScope.launch {
            repository.deleteReview(id)
            emitMessage("Review deleted")
        }
    }

    fun clearAccountAuthError() {
        _accountAuthError.value = null
    }

    fun registerAccount(
        email: String,
        username: String,
        displayName: String,
        password: String,
        avatarColorHex: String = "#8B5CF6",
        bio: String = "Nova Browser Explorer",
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _accountAuthError.value = null
            repository.registerAccount(email, username, displayName, password, avatarColorHex, bio)
                .onSuccess { acc ->
                    if (_googleWebSignedIn.value) {
                        repository.connectOrSyncGoogleAccount(
                            email = _googleDetectedEmail.value,
                            displayName = acc.displayName,
                            avatarColorHex = avatarColorHex
                        )
                    }
                    emitMessage("Account created & logged in as ${acc.displayName}")
                    onSuccess()
                }
                .onFailure { err ->
                    _accountAuthError.value = err.message ?: "Could not create account."
                }
        }
    }

    fun loginWithPassword(
        identifier: String,
        password: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _accountAuthError.value = null
            repository.loginWithPassword(identifier, password)
                .onSuccess { acc ->
                    emitMessage("Logged in as ${acc.displayName}")
                    onSuccess()
                }
                .onFailure { err ->
                    _accountAuthError.value = err.message ?: "Sign in failed."
                }
        }
    }

    fun switchActiveAccount(userId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _accountAuthError.value = null
            val acc = repository.switchActiveAccount(userId)
            if (acc != null) {
                emitMessage("Switched to ${acc.displayName}")
                onSuccess()
            } else {
                _accountAuthError.value = "Please enter your password to sign in to this account."
            }
        }
    }

    fun launchGoogleSignInFlow() {
        val url = "https://accounts.google.com/ServiceLogin?continue=https://myaccount.google.com/"
        closeOverlay()
        if (activeTab.value.isIncognito) {
            openNewTab(isIncognito = false, initialUrl = url)
        } else {
            navigateActiveTab(url)
        }
        emitMessage("Sign in with Google — works across all websites!")
    }

    fun launchCreateGoogleAccountFlow() {
        val url = "https://accounts.google.com/SignUp?continue=https://myaccount.google.com/"
        closeOverlay()
        if (activeTab.value.isIncognito) {
            openNewTab(isIncognito = false, initialUrl = url)
        } else {
            navigateActiveTab(url)
        }
        emitMessage("Create Google Account — stays logged in across Nova!")
    }

    fun openGoogleAccountHub() {
        val url = "https://myaccount.google.com/"
        closeOverlay()
        if (activeTab.value.isIncognito) {
            openNewTab(isIncognito = false, initialUrl = url)
        } else {
            navigateActiveTab(url)
        }
    }

    fun signOutGoogleWebSession() {
        webViewManager.clearGoogleAuthCookies()
        _googleWebSignedIn.value = false
        _googleDetectedEmail.value = null
        viewModelScope.launch {
            repository.disconnectGoogleAccount()
            emitMessage("Signed out of Google websites session")
        }
    }

    fun loginOrRegisterAccount(
        email: String,
        username: String,
        displayName: String,
        avatarColorHex: String = "#8B5CF6"
    ) {
        viewModelScope.launch {
            val acc = repository.loginOrRegisterAccount(email, username, displayName, avatarColorHex)
            emitMessage("Logged in as ${acc.displayName}")
        }
    }

    fun logoutAccount(alsoSignOutGoogle: Boolean = false) {
        viewModelScope.launch {
            repository.logoutAccount()
            if (alsoSignOutGoogle) {
                webViewManager.clearGoogleAuthCookies()
                _googleWebSignedIn.value = false
                _googleDetectedEmail.value = null
            }
            emitMessage("Signed out of Nova Account")
        }
    }

    fun updateAccountProfile(displayName: String, bio: String, avatarColorHex: String) {
        viewModelScope.launch {
            repository.updateAccountProfile(displayName, bio, avatarColorHex)
            emitMessage("Profile updated")
        }
    }

    override fun onCleared() {
        NovaBackgroundAudioService.onTogglePlayPauseRequested = null
        NovaBackgroundAudioService.onSeekByRequested = null
        NovaBackgroundAudioService.onSeekToRequested = null
        NovaBackgroundAudioService.onStopRequested = null
        NovaBackgroundAudioService.stop(getApplication())
        _tabPreviews.value = emptyMap()
        onionVpnManager.shutdown()
        webViewManager.destroyAll()
        super.onCleared()
    }
}
