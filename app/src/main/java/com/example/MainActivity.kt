package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.webkit.PermissionRequest
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.BiometricHelper
import com.example.engine.UrlResolver
import com.example.engine.WebAppInstaller
import com.example.notifications.NovaNotificationHelper
import com.example.notifications.NovaNotificationSound
import com.example.ui.components.LiquidGlassFloatingToast
import com.example.ui.components.LocalSakugaVfx
import com.example.ui.components.NovaAdSlot
import com.example.ui.components.NovaHomeAdController
import com.example.ui.components.SakugaVfxCanvasOverlay
import com.example.ui.components.consumeAllTouches
import com.example.ui.components.rememberSakugaVfxController
import kotlinx.coroutines.delay
import com.example.ui.screens.AdBlockDashboardScreen
import com.example.ui.screens.AppUpdateLiquidGlassDialog
import com.example.ui.screens.BackgroundAudioAskBar
import com.example.ui.screens.PopupAskBar
import com.example.ui.screens.RedirectAskBar
import com.example.ui.screens.BookmarksScreen
import com.example.ui.screens.BrowserMainScreen
import com.example.ui.screens.BrowserMenuOverlay
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.IncognitoPinDialog
import com.example.ui.screens.IncognitoVaultLockOverlay
import com.example.ui.screens.InstallWebAppDialog
import com.example.ui.screens.LiveDownloadFloatingCard
import com.example.ui.screens.QrScannerScreen
import com.example.ui.screens.QuickNotesScreen
import com.example.ui.screens.ReadingModeScreen
import com.example.ui.screens.ReviewsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SitePermissionDialog
import com.example.ui.screens.SiteSecurityInspectorDialog
import com.example.ui.screens.SplashOverlay
import com.example.ui.screens.SslWarningDialog
import com.example.ui.screens.TabSwitcherScreen
import com.example.ui.screens.UnknownSourcesPermissionDialog
import com.example.ui.screens.SignatureConflictDialog
import com.example.ui.screens.UserAccountDialog
import com.example.ui.screens.VpnSettingsScreen
import com.example.ui.theme.NovaBrowserTheme
import com.example.ui.theme.resolveEffectiveDarkTheme
import com.example.viewmodel.BrowserOverlay
import com.example.viewmodel.BrowserViewModel
import com.example.viewmodel.SitePermissionPrompt

class MainActivity : ComponentActivity() {

    private val browserViewModel: BrowserViewModel by viewModels()
    private var suppressBackgroundLock: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            NovaBrowserApp(
                viewModel = browserViewModel,
                onSuppressNextBackgroundLock = { suppressBackgroundLock = true }
            )
        }
    }

    override fun onStart() {
        super.onStart()
        suppressBackgroundLock = false
        browserViewModel.onAppForegrounded()
    }

    override fun onResume() {
        super.onResume()
        browserViewModel.onActivityResume()
    }

    override fun onPause() {
        if (!isChangingConfigurations) {
            browserViewModel.onActivityPause(isInMultiWindow = isInMultiWindowMode)
        }
        super.onPause()
    }

    override fun onStop() {
        if (!isChangingConfigurations && !suppressBackgroundLock) {
            browserViewModel.onAppBackgrounded()
        }
        super.onStop()
    }

    override fun onDestroy() {
        if (isFinishing && !isChangingConfigurations && browserViewModel.settings.value.clearDataOnExit) {
            runCatching { browserViewModel.clearAllBrowsingData() }
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val url = intent.dataString
            if (!url.isNullOrBlank() && (url.startsWith("http://") || url.startsWith("https://"))) {
                browserViewModel.navigateFromExternalIntent(url)
                if (intent.getBooleanExtra(WebAppInstaller.EXTRA_STANDALONE_WEB_APP, false)) {
                    browserViewModel.emitMessage("Opened Installed Web App")
                }
            }
        }
    }
}

@Composable
fun NovaBrowserApp(
    viewModel: BrowserViewModel,
    onSuppressNextBackgroundLock: () -> Unit = {}
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val tabPreviews by viewModel.tabPreviews.collectAsStateWithLifecycle()
    val hasPreviousTabInHistory by viewModel.hasPreviousTabInHistory.collectAsStateWithLifecycle()
    val activeOverlay by viewModel.activeOverlay.collectAsStateWithLifecycle()
    val userAccount by viewModel.userAccount.collectAsStateWithLifecycle()
    val googleWebSignedIn by viewModel.googleWebSignedIn.collectAsStateWithLifecycle()
    val googleDetectedEmail by viewModel.googleDetectedEmail.collectAsStateWithLifecycle()
    val accountAuthError by viewModel.accountAuthError.collectAsStateWithLifecycle()
    val vpnState by viewModel.vpnState.collectAsStateWithLifecycle()
    val onionVpnState by viewModel.onionVpnState.collectAsStateWithLifecycle()
    val findInPage by viewModel.findInPage.collectAsStateWithLifecycle()
    val isFullscreen by viewModel.isFullscreenMode.collectAsStateWithLifecycle()
    val fullscreenVideoView by viewModel.fullscreenVideoView.collectAsStateWithLifecycle()
    val sslWarning by viewModel.sslWarning.collectAsStateWithLifecycle()
    val sitePermissionPrompt by viewModel.sitePermissionPrompt.collectAsStateWithLifecycle()
    val readingArticle by viewModel.readingArticle.collectAsStateWithLifecycle()
    val incognitoUnlocked by viewModel.incognitoUnlocked.collectAsStateWithLifecycle()
    val isIncognitoVaultLocked by viewModel.isIncognitoVaultLocked.collectAsStateWithLifecycle()
    val biometricPromptNonce by viewModel.biometricPromptNonce.collectAsStateWithLifecycle()
    val incognitoPinChallenge by viewModel.incognitoPinChallenge.collectAsStateWithLifecycle()
    val activeDownloadBanner by viewModel.activeDownloadBanner.collectAsStateWithLifecycle()
    val pendingFileChooser by viewModel.pendingFileChooser.collectAsStateWithLifecycle()
    val barsHiddenByScroll by viewModel.barsHiddenByScroll.collectAsStateWithLifecycle()
    val pendingUnknownSourcesInstall by viewModel.pendingUnknownSourcesInstall.collectAsStateWithLifecycle()
    val availableAppUpdate by viewModel.availableAppUpdate.collectAsStateWithLifecycle()
    val isCheckingForUpdates by viewModel.isCheckingForUpdates.collectAsStateWithLifecycle()
    val pendingSignatureConflict by viewModel.pendingSignatureConflict.collectAsStateWithLifecycle()
    val activeInAppMedia by viewModel.activeInAppMedia.collectAsStateWithLifecycle()
    val pendingBackgroundAudioHost by viewModel.pendingBackgroundAudioHost.collectAsStateWithLifecycle()
    val pendingPopupPermission by viewModel.pendingPopupPermission.collectAsStateWithLifecycle()
    val pendingRedirectPermission by viewModel.pendingRedirectPermission.collectAsStateWithLifecycle()
    val updateDownload by viewModel.updateDownloadEntity.collectAsStateWithLifecycle()
    val homeAdDismissed by viewModel.homeAdBannerDismissed.collectAsStateWithLifecycle()
    val homeAdController = remember { NovaHomeAdController(NovaAdSlot.BANNER_320X50) }
    val nativeAdController = remember { NovaHomeAdController(NovaAdSlot.NATIVE_DISCOVER) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, homeAdController, nativeAdController) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    homeAdController.onResume()
                    nativeAdController.onResume()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    homeAdController.onPause()
                    nativeAdController.onPause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            homeAdController.destroy()
            nativeAdController.destroy()
        }
    }
    val biometricAvailable = remember(context) { BiometricHelper.isBiometricAvailable(context) }

    var activeToastMessage by remember { mutableStateOf<String?>(null) }
    var activeToastNonce by remember { mutableIntStateOf(0) }
    var showSplash by remember { mutableStateOf(true) }
    var showInstallWebAppDialog by remember { mutableStateOf(false) }
    var showSiteSecurityDialog by remember { mutableStateOf(false) }
    var showUserAccountDialog by remember { mutableStateOf(false) }

    // Trigger system Fingerprint / BiometricPrompt whenever requested by Private Vault
    LaunchedEffect(biometricPromptNonce) {
        if (biometricPromptNonce > 0) {
            val activity = context as? Activity ?: return@LaunchedEffect
            val launched = BiometricHelper.promptBiometricUnlock(
                activity = activity,
                onSuccess = viewModel::onBiometricUnlockSucceeded,
                onUsePinOrCancel = viewModel::onBiometricFallbackToPin,
                onError = viewModel::emitMessage
            )
            if (!launched) {
                viewModel.onBiometricFallbackToPin()
            }
        }
    }

    // Enterprise privacy: block screenshots, screen capture & Recent Apps preview in Stealth Vault (Incognito)
    val protectScreen = activeTab.isIncognito || (activeOverlay == BrowserOverlay.TabSwitcher && incognitoUnlocked)
    LaunchedEffect(protectScreen) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        if (protectScreen) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    LaunchedEffect(settings.keepScreenOn) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        if (settings.keepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Automatically sync ALL websites' Dark Mode with Phone System Dark Mode / Nova Theme
    val effectiveDarkTheme = resolveEffectiveDarkTheme(
        themeMode = settings.themeMode,
        isIncognito = activeTab.isIncognito
    )
    val shouldDarkenWebsites = effectiveDarkTheme && settings.autoDarkWebsites
    LaunchedEffect(shouldDarkenWebsites) {
        viewModel.updateEffectiveWebsiteDarkMode(shouldDarkenWebsites)
    }

    // Launches Android's official "Install unknown apps" Settings screen and auto-installs APK upon return
    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.resumePendingApkInstallAfterSettings()
    }

    // Collect Liquid Glass floating toast messages (auto-dismissing with spring+blur animation)
    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { msg ->
            activeToastMessage = msg
            activeToastNonce += 1
        }
    }
    LaunchedEffect(activeToastNonce) {
        if (activeToastNonce > 0) {
            delay(2500L)
            activeToastMessage = null
        }
    }

    val latestNotificationsEnabled by rememberUpdatedState(settings.notificationsEnabled)

    // Immediate in-app animated alert + optional OS notification on completed download
    LaunchedEffect(Unit) {
        viewModel.completedDownloads.collect { finished ->
            viewModel.emitMessage("Download ready: ${finished.fileName}")
            if (latestNotificationsEnabled) {
                viewModel.downloadManager.showDownloadCompletedNotification(finished.fileName)
            }
        }
    }

    // Zero-permission SAF file upload launcher for HTML <input type="file">
    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        viewModel.completeFileChooser(uris)
    }

    LaunchedEffect(pendingFileChooser) {
        val pending = pendingFileChooser ?: return@LaunchedEffect
        val mimeTypes = pending.second.filter { it.isNotBlank() }.ifEmpty { listOf("*/*") }.toTypedArray()
        onSuppressNextBackgroundLock()
        runCatching {
            fileChooserLauncher.launch(mimeTypes)
        }.onFailure {
            viewModel.completeFileChooser(null)
            viewModel.emitMessage("Could not open system file picker.")
        }
    }

    // Runtime permission launcher for Website Camera / Microphone / Location
    val runtimePermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        viewModel.resolveSitePermission(allGranted)
    }

    // SAF directory tree launcher so users can pick or create any phone folder for downloads
    val downloadFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { context.contentResolver.takePersistableUriPermission(treeUri, flags) }
            viewModel.setDownloadTreeFolder(treeUri)
        }
    }

    fun shareCurrentPage() {
        if (activeTab.isHome) {
            viewModel.emitMessage("Open a website to share it.")
            return
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, activeTab.title)
            putExtra(Intent.EXTRA_TEXT, activeTab.url)
        }
        runCatching {
            context.startActivity(Intent.createChooser(shareIntent, "Share via"))
        }.onFailure {
            viewModel.emitMessage("No app available to share.")
        }
    }

    NovaBrowserTheme(
        themeMode = settings.themeMode,
        isIncognito = activeTab.isIncognito
    ) {
        val sakugaVfx = rememberSakugaVfxController()

        CompositionLocalProvider(LocalSakugaVfx provides sakugaVfx) {
            val activity = context as? Activity
            BackHandler(
                enabled = activeOverlay == BrowserOverlay.None &&
                    !isIncognitoVaultLocked &&
                    !showSiteSecurityDialog &&
                    !showInstallWebAppDialog &&
                    !showUserAccountDialog &&
                    sslWarning == null &&
                    sitePermissionPrompt == null &&
                    incognitoPinChallenge == null &&
                    pendingUnknownSourcesInstall == null &&
                    pendingSignatureConflict == null &&
                    activeInAppMedia == null &&
                    availableAppUpdate == null
            ) {
                when {
                    pendingPopupPermission != null -> viewModel.dismissPendingPopupPrompt()
                    pendingBackgroundAudioHost != null ->
                        viewModel.dismissBackgroundAudioPrompt(pendingBackgroundAudioHost.orEmpty())
                    viewModel.hasActiveBackgroundMedia() -> activity?.moveTaskToBack(true)
                    else -> activity?.finish()
                }
            }
            Box(modifier = Modifier.fillMaxSize()) {
            BrowserMainScreen(
                activeTab = activeTab,
                tabCount = tabs.size,
                hasPreviousTabInHistory = hasPreviousTabInHistory,
                settings = settings,
                shortcutsFlow = viewModel.shortcuts,
                adBlockStatsFlow = viewModel.adBlockStats,
                vpnState = vpnState,
                onionVpnState = onionVpnState,
                chromiumInfo = viewModel.chromiumInfo,
                findInPage = findInPage,
                isFullscreenMode = isFullscreen,
                barsHiddenByScroll = barsHiddenByScroll,
                fullscreenVideoView = fullscreenVideoView,
                webViewManager = viewModel.webViewManager,
                hasOverlayOpen = activeOverlay != BrowserOverlay.None ||
                    isIncognitoVaultLocked ||
                    showSiteSecurityDialog ||
                    showInstallWebAppDialog ||
                    showUserAccountDialog ||
                    sslWarning != null ||
                    sitePermissionPrompt != null ||
                    incognitoPinChallenge != null ||
                    pendingUnknownSourcesInstall != null ||
                    pendingSignatureConflict != null ||
                    activeInAppMedia != null ||
                    availableAppUpdate != null,
                hideWebContent = isIncognitoVaultLocked && activeTab.isIncognito,
                homeAdController = homeAdController,
                nativeAdController = nativeAdController,
                homeAdDismissed = homeAdDismissed,
                onDismissHomeAd = viewModel::dismissHomeAdBanner,
                onNavigate = viewModel::navigateActiveTab,
                onBack = viewModel::goBack,
                onHome = { viewModel.goHome() },
                onNewTab = {
                    viewModel.captureTabPreview(activeTab.id, activity?.window)
                    viewModel.openNewTab(isIncognito = activeTab.isIncognito)
                },
                onReloadOrStop = viewModel::reloadOrStop,
                onOpenTabSwitcher = {
                    viewModel.captureTabPreview(activeTab.id, activity?.window)
                    viewModel.openOverlay(BrowserOverlay.TabSwitcher)
                },
                onOpenMenu = { viewModel.openOverlay(BrowserOverlay.Menu) },
                onOpenAdBlock = { viewModel.openOverlay(BrowserOverlay.AdBlockDashboard) },
                onInspectSiteSecurity = { showSiteSecurityDialog = true },
                onOpenVpn = { viewModel.openOverlay(BrowserOverlay.VpnSettings) },
                onOpenDownloads = { viewModel.openOverlay(BrowserOverlay.Downloads) },
                onOpenBookmarks = { viewModel.openOverlay(BrowserOverlay.Bookmarks) },
                onOpenHistory = { viewModel.openOverlay(BrowserOverlay.History) },
                onOpenNotes = { viewModel.openOverlay(BrowserOverlay.QuickNotes) },
                onOpenQrScanner = { viewModel.openOverlay(BrowserOverlay.QrScanner) },
                onOpenReviews = { viewModel.openOverlay(BrowserOverlay.Reviews) },
                onOpenAccount = { showUserAccountDialog = true },
                onOpenIncognitoTab = { viewModel.openNewTab(isIncognito = true) },
                onBurnIncognitoSession = viewModel::burnIncognitoSession,
                onAddShortcut = { title, url -> viewModel.addShortcut(title, url) },
                onDeleteShortcut = viewModel::deleteShortcut,
                onUpdateFindQuery = viewModel::updateFindQuery,
                onFindNext = viewModel::findNextMatch,
                onCloseFindInPage = viewModel::closeFindInPage,
                onExitFullscreen = viewModel::toggleFullscreenMode,
                onExitFullscreenVideo = viewModel::exitFullscreenVideo,
                onRestoreBottomBar = {
                    viewModel.setShowBottomBar(true)
                    viewModel.emitMessage("Bottom Floating Dock restored")
                },
                onSaveOrbPosition = viewModel::setFloatingOrbPosition
            )

            OverlayScrimLayer(
                activeOverlay = activeOverlay,
                effectiveDarkTheme = effectiveDarkTheme
            )

            // Crisp Pro Overlay Transitions (GPU-only tween for zero lag)
            AnimatedContent(
                targetState = activeOverlay,
                transitionSpec = {
                    if (targetState == BrowserOverlay.Menu) {
                        (slideInVertically(
                            animationSpec = tween(170, easing = FastOutSlowInEasing)
                        ) { it / 3 } + fadeIn(tween(150)))
                            .togetherWith(fadeOut(tween(120)))
                    } else if (initialState == BrowserOverlay.Menu && targetState == BrowserOverlay.None) {
                        fadeIn(tween(130))
                            .togetherWith(
                                slideOutVertically(tween(150, easing = FastOutSlowInEasing)) { it / 3 } +
                                    fadeOut(tween(130))
                            )
                    } else {
                        (fadeIn(tween(160, easing = FastOutSlowInEasing)) +
                            scaleIn(initialScale = 0.96f, animationSpec = tween(160, easing = FastOutSlowInEasing)))
                            .togetherWith(
                                fadeOut(tween(130)) + scaleOut(targetScale = 0.98f, animationSpec = tween(130))
                            )
                    }
                },
                label = "browser_overlay_transition"
            ) { overlay ->
                when (overlay) {
                    BrowserOverlay.None -> Unit
                    BrowserOverlay.TabSwitcher -> {
                        TabSwitcherScreen(
                            tabs = tabs,
                            activeTabId = activeTab.id,
                            tabPreviews = tabPreviews,
                            incognitoLockEnabled = settings.incognitoLockEnabled && settings.incognitoPinHash.isNotBlank(),
                            incognitoUnlocked = incognitoUnlocked,
                            incognitoPinChallengeOpen = incognitoPinChallenge != null,
                            onSelectTab = viewModel::selectTab,
                            onCloseTab = viewModel::closeTab,
                            onNewTab = { incognito -> viewModel.openNewTab(isIncognito = incognito) },
                            onCloseAll = viewModel::closeAllTabs,
                            onAddTabToGroup = viewModel::addTabToGroup,
                            onRemoveTabFromGroup = viewModel::removeTabFromGroup,
                            onUngroupTabGroup = viewModel::ungroupTabGroup,
                            onCloseTabGroup = viewModel::closeTabGroup,
                            onNewTabInGroup = viewModel::openNewTabInGroup,
                            onRequestUnlockIncognito = viewModel::requestUnlockIncognitoSection,
                            onSwitchToNormalSection = viewModel::onTabSwitcherNormalSectionSelected,
                            onDismiss = viewModel::closeOverlay
                        )
                    }
                    BrowserOverlay.Menu -> {
                        val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
                        val adBlockStats by viewModel.adBlockStats.collectAsStateWithLifecycle()
                        val isCurrentBookmarked = remember(bookmarks, activeTab.url) {
                            bookmarks.any { it.url == activeTab.url }
                        }
                        BrowserMenuOverlay(
                            activeTab = activeTab,
                            tabCount = tabs.size,
                            themeMode = settings.themeMode,
                            autoDarkWebsites = settings.autoDarkWebsites,
                            showTopBar = settings.showTopBar,
                            showBottomBar = settings.showBottomBar,
                            cookiesEnabled = settings.cookiesEnabled,
                            blockImagesEnabled = settings.blockImagesEnabled,
                            isBookmarked = isCurrentBookmarked,
                            adBlockEnabled = settings.adBlockEnabled,
                            blockedCount = adBlockStats.totalBlocked,
                            vpnMenuLabel = when {
                                onionVpnState.status == com.example.vpn.OnionVpnStatus.CONNECTED ->
                                    "${onionVpnState.selectedCountryFlag} VPN ${onionVpnState.selectedCountryCode}"
                                onionVpnState.isBusy ->
                                    "${onionVpnState.selectedCountryFlag} Connecting"
                                vpnState.status == com.example.vpn.VpnConnectionStatus.CONNECTED_LOCAL_TUN ->
                                    "VPN Shield"
                                else -> "VPN"
                            },
                            vpnActive = onionVpnState.isConnected ||
                                vpnState.status == com.example.vpn.VpnConnectionStatus.CONNECTED_LOCAL_TUN,
                            isFullscreen = isFullscreen,
                            onDismiss = viewModel::closeOverlay,
                            onUpdateTheme = { mode ->
                                viewModel.updateThemeMode(mode)
                                viewModel.emitMessage(
                                    if (activeTab.isIncognito && mode == com.example.ui.theme.AppThemeMode.LIGHT) {
                                        "Normal theme: Light (Stealth tabs stay Dark)"
                                    } else {
                                        "Theme: ${mode.label}"
                                    }
                                )
                            },
                            onToggleAutoDarkWebsites = {
                                val next = !settings.autoDarkWebsites
                                viewModel.setAutoDarkWebsites(next)
                                viewModel.emitMessage(
                                    if (next) "Dark Mode enabled for all websites"
                                    else "Website Dark Mode turned off"
                                )
                            },
                            onToggleShowTopBar = {
                                val next = !settings.showTopBar
                                viewModel.setShowTopBar(next)
                                viewModel.emitMessage(if (next) "Top Floating Bar shown" else "Top Floating Bar hidden")
                            },
                            onToggleShowBottomBar = {
                                val next = !settings.showBottomBar
                                viewModel.setShowBottomBar(next)
                                viewModel.emitMessage(if (next) "Bottom Floating Dock shown" else "Bottom Dock hidden · Drag orb anywhere")
                            },
                            onToggleCookies = {
                                viewModel.setCookiesEnabled(!settings.cookiesEnabled)
                            },
                            onToggleBlockImages = {
                                viewModel.setBlockImagesEnabled(!settings.blockImagesEnabled)
                            },
                            onGoHome = { viewModel.goHome() },
                            onOpenTabSwitcher = {
                                viewModel.captureTabPreview(activeTab.id, activity?.window)
                                viewModel.openOverlay(BrowserOverlay.TabSwitcher)
                            },
                            onForward = viewModel::goForward,
                            onReloadOrStop = viewModel::reloadOrStop,
                            onToggleBookmark = viewModel::toggleCurrentBookmark,
                            onShare = ::shareCurrentPage,
                            onNewTab = {
                                viewModel.captureTabPreview(activeTab.id, activity?.window)
                                viewModel.openNewTab(isIncognito = false)
                            },
                            onNewIncognitoTab = {
                                viewModel.captureTabPreview(activeTab.id, activity?.window)
                                viewModel.openNewTab(isIncognito = true)
                            },
                            onOpenBookmarks = { viewModel.openOverlay(BrowserOverlay.Bookmarks) },
                            onOpenHistory = { viewModel.openOverlay(BrowserOverlay.History) },
                            onOpenDownloads = { viewModel.openOverlay(BrowserOverlay.Downloads) },
                            onOpenAdBlock = { viewModel.openOverlay(BrowserOverlay.AdBlockDashboard) },
                            onOpenVpn = { viewModel.openOverlay(BrowserOverlay.VpnSettings) },
                            onOpenNotes = { viewModel.openOverlay(BrowserOverlay.QuickNotes) },
                            onOpenFindInPage = viewModel::openFindInPage,
                            onOpenReadingMode = viewModel::openReadingMode,
                            onTranslatePage = viewModel::translateCurrentPage,
                            onToggleDesktopMode = viewModel::toggleDesktopMode,
                            onToggleFullscreen = viewModel::toggleFullscreenMode,
                            onInstallWebApp = {
                                if (activeTab.isHome) {
                                    viewModel.emitMessage("Open any website first to install it to your Home Screen.")
                                } else {
                                    showInstallWebAppDialog = true
                                }
                            },
                            onOpenQrScanner = { viewModel.openOverlay(BrowserOverlay.QrScanner) },
                            onOpenSettings = { viewModel.openOverlay(BrowserOverlay.Settings) },
                            userAccount = userAccount,
                            googleWebSignedIn = googleWebSignedIn,
                            onOpenReviews = { viewModel.openOverlay(BrowserOverlay.Reviews) },
                            onOpenAccount = { showUserAccountDialog = true }
                        )
                    }
                    BrowserOverlay.Bookmarks -> {
                        val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
                        BookmarksScreen(
                            bookmarks = bookmarks,
                            isIncognito = activeTab.isIncognito,
                            onOpenUrl = viewModel::navigateActiveTab,
                            onDeleteBookmark = viewModel::deleteBookmark,
                            onBack = viewModel::closeOverlay
                        )
                    }
                    BrowserOverlay.History -> {
                        val history by viewModel.history.collectAsStateWithLifecycle()
                        HistoryScreen(
                            history = history,
                            isIncognito = activeTab.isIncognito,
                            onOpenUrl = viewModel::navigateActiveTab,
                            onDeleteItem = viewModel::deleteHistoryItem,
                            onClearAll = viewModel::clearAllBrowsingData,
                            onBack = viewModel::closeOverlay
                        )
                    }
                    BrowserOverlay.Downloads -> {
                        val downloads by viewModel.downloads.collectAsStateWithLifecycle()
                        DownloadsScreen(
                            downloads = downloads,
                            isIncognito = activeTab.isIncognito,
                            downloadFolderName = settings.downloadFolderName,
                            hasCustomSafFolder = settings.downloadTreeUri.isNotBlank(),
                            onSetDownloadFolderName = viewModel::setDownloadFolderName,
                            onPickDownloadTreeFolder = {
                                onSuppressNextBackgroundLock()
                                downloadFolderLauncher.launch(null)
                            },
                            onResetDownloadFolder = viewModel::resetDownloadFolderToDefault,
                            onStartDownloadUrl = { url -> viewModel.startFileDownload(url) },
                            onPause = viewModel::pauseDownload,
                            onResume = viewModel::resumeDownload,
                            onRetry = viewModel::retryDownload,
                            onOpen = viewModel::openDownloadedFile,
                            onShare = viewModel::shareDownloadedFile,
                            onDelete = viewModel::deleteDownload,
                            onBack = viewModel::closeOverlay
                        )
                    }
                    BrowserOverlay.AdBlockDashboard -> {
                        val adBlockStats by viewModel.adBlockStats.collectAsStateWithLifecycle()
                        val adBlockRules by viewModel.adBlockRules.collectAsStateWithLifecycle()
                        val currentHostAllowlisted = remember(adBlockRules, activeTab.url) {
                            val host = UrlResolver.extractHost(activeTab.url).removePrefix("www.")
                            host.isNotBlank() && viewModel.adBlockEngine.isHostAllowlisted(host)
                        }
                        AdBlockDashboardScreen(
                            adBlockEnabled = settings.adBlockEnabled,
                            trackerBlockEnabled = settings.trackerBlockEnabled,
                            stats = adBlockStats,
                            rules = adBlockRules,
                            currentSiteUrl = activeTab.url,
                            isCurrentSiteAllowlisted = currentHostAllowlisted,
                            isIncognito = activeTab.isIncognito,
                            onSetAdBlockEnabled = viewModel::setAdBlockEnabled,
                            onSetTrackerBlockEnabled = viewModel::setTrackerBlockEnabled,
                            onToggleCurrentSiteAllowlist = viewModel::toggleCurrentSiteAllowlist,
                            onAddRule = viewModel::addAdBlockRule,
                            onToggleRule = viewModel::toggleAdBlockRule,
                            onDeleteRule = viewModel::deleteAdBlockRule,
                            onBack = viewModel::closeOverlay
                        )
                    }
                    BrowserOverlay.VpnSettings -> {
                        val vpnPublicIp by viewModel.vpnPublicIp.collectAsStateWithLifecycle()
                        VpnSettingsScreen(
                            vpnState = vpnState,
                            onionVpnState = onionVpnState,
                            savedDns = settings.vpnDnsServer,
                            savedGateway = settings.vpnGatewayAddress,
                            netShieldEnabled = settings.vpnNetShieldEnabled,
                            dohEnabled = settings.vpnDohEnabled,
                            publicIpState = vpnPublicIp,
                            isIncognito = activeTab.isIncognito,
                            onSaveDns = viewModel::setVpnDnsServer,
                            onSaveGateway = viewModel::setVpnGatewayAddress,
                            onSetNetShield = viewModel::setVpnNetShieldEnabled,
                            onSetDohEnabled = viewModel::setVpnDohEnabled,
                            onCheckPublicIp = viewModel::checkVpnPublicIp,
                            onStartVpn = viewModel::startVpnConnection,
                            onStopVpn = viewModel::stopVpnConnection,
                            onConnectOnionVpn = { viewModel.connectOnionVpn() },
                            onDisconnectOnionVpn = viewModel::disconnectOnionVpn,
                            onSelectOnionCountry = viewModel::selectOnionCountry,
                            onRotateOnionCircuit = viewModel::rotateOnionCircuit,
                            onRefreshOnionCountries = viewModel::refreshOnionCountries,
                            onSetWebRtcGuard = viewModel::setVpnWebRtcGuardEnabled,
                            onSuppressNextBackgroundLock = onSuppressNextBackgroundLock,
                            onShowMessage = viewModel::emitMessage,
                            onBack = viewModel::closeOverlay
                        )
                    }
                    BrowserOverlay.QuickNotes -> {
                        val quickNotes by viewModel.quickNotes.collectAsStateWithLifecycle()
                        QuickNotesScreen(
                            notes = quickNotes,
                            currentPageUrl = activeTab.url,
                            isIncognito = activeTab.isIncognito,
                            onSaveNote = viewModel::saveQuickNote,
                            onDeleteNote = viewModel::deleteQuickNote,
                            onOpenUrl = viewModel::navigateActiveTab,
                            onBack = viewModel::closeOverlay
                        )
                    }
                    BrowserOverlay.QrScanner -> {
                        QrScannerScreen(
                            onCodeScanned = { code ->
                                viewModel.closeOverlay()
                                viewModel.navigateActiveTab(code)
                            },
                            onBack = viewModel::closeOverlay
                        )
                    }
                    BrowserOverlay.ReadingMode -> {
                        ReadingModeScreen(
                            article = readingArticle,
                            onBack = viewModel::closeOverlay
                        )
                    }
                    BrowserOverlay.Settings -> {
                        val siteNotificationRules by viewModel.siteNotificationRules.collectAsStateWithLifecycle()
                        SettingsScreen(
                            settings = settings,
                            vpnState = vpnState,
                            chromiumInfo = viewModel.chromiumInfo,
                            isIncognito = activeTab.isIncognito,
                            biometricAvailable = biometricAvailable,
                            siteNotificationRules = siteNotificationRules,
                            onUpdateTheme = { mode ->
                                viewModel.updateThemeMode(mode)
                                viewModel.emitMessage(
                                    if (activeTab.isIncognito && mode == com.example.ui.theme.AppThemeMode.LIGHT) {
                                        "Normal theme: Light (Stealth tabs stay Dark)"
                                    } else {
                                        "Theme: ${mode.label}"
                                    }
                                )
                            },
                            onUpdateSearchEngine = { engine ->
                                viewModel.updateSearchEngine(engine)
                                viewModel.emitMessage("Search Engine: ${engine.displayName}")
                            },
                            onUpdateCustomHomepage = viewModel::updateCustomHomepage,
                            onSetAutoDarkWebsites = { enabled ->
                                viewModel.setAutoDarkWebsites(enabled)
                                viewModel.emitMessage(
                                    if (enabled) "Dark Mode enabled for all websites"
                                    else "Website Dark Mode turned off"
                                )
                            },
                            onSetShowTopBar = { show ->
                                viewModel.setShowTopBar(show)
                                viewModel.emitMessage(if (show) "Top Floating Bar shown" else "Top Floating Bar hidden")
                            },
                            onSetShowBottomBar = { show ->
                                viewModel.setShowBottomBar(show)
                                viewModel.emitMessage(if (show) "Bottom Floating Dock shown" else "Bottom Floating Dock hidden")
                            },
                            onSetAutoShowBarsOnScroll = viewModel::setAutoShowBarsOnScroll,
                            onSetTextZoom = viewModel::setTextZoomPercent,
                            onSetAdBlock = { enabled ->
                                viewModel.setAdBlockEnabled(enabled)
                                viewModel.emitMessage(if (enabled) "Nova Shield active" else "Nova Shield paused")
                            },
                            onSetHttpsOnly = { enabled ->
                                viewModel.setHttpsOnlyMode(enabled)
                                viewModel.emitMessage(if (enabled) "HTTPS-Only Mode enabled" else "HTTPS-Only Mode disabled")
                            },
                            onSetCookies = viewModel::setCookiesEnabled,
                            onSetThirdPartyCookies = viewModel::setThirdPartyCookiesEnabled,
                            onSetDoNotTrack = viewModel::setDoNotTrackEnabled,
                            onSetBlockImages = viewModel::setBlockImagesEnabled,
                            onSetKeepScreenOn = viewModel::setKeepScreenOn,
                            onSetClearDataOnExit = viewModel::setClearDataOnExit,
                            onClearCookiesOnly = viewModel::clearCookiesOnly,
                            onClearAllBrowsingData = viewModel::clearAllBrowsingData,
                            onSetJavaScript = viewModel::setJavaScriptEnabled,
                            onSetPopupBlocking = viewModel::setPopupBlockingEnabled,
                            onSetPopupBlockMode = viewModel::setPopupBlockMode,
                            onSetRedirectBlockMode = viewModel::setRedirectBlockMode,
                            onResetSiteBlocks = viewModel::resetSiteBlocksAndReload,
                            onSetShowBlockedAlerts = viewModel::setShowBlockedAlerts,
                            onSetAllowCamera = viewModel::setAllowCameraSites,
                            onSetAllowMic = viewModel::setAllowMicSites,
                            onSetAllowLocation = viewModel::setAllowLocationSites,
                            onSetNotifications = viewModel::setNotificationsEnabled,
                            onSetSiteNotificationSound = { soundId ->
                                viewModel.setSiteNotificationSound(soundId)
                                NovaNotificationHelper.previewSound(
                                    context,
                                    NovaNotificationSound.fromId(soundId)
                                )
                            },
                            onToggleSiteNotificationRule = { host, allowed ->
                                viewModel.setSiteNotificationEnabled(host, allowed)
                            },
                            onDeleteSiteNotificationRule = viewModel::deleteSiteNotificationRule,
                            onTestNotificationSound = { soundId ->
                                viewModel.sendTestSiteNotification(soundId = soundId)
                            },
                            onSetIncognitoBiometric = { enabled ->
                                viewModel.setIncognitoBiometricEnabled(enabled)
                                viewModel.emitMessage(
                                    if (enabled) "Fingerprint Vault Unlock enabled"
                                    else "Fingerprint Vault Unlock disabled"
                                )
                            },
                            onSetupIncognitoPin = viewModel::setupIncognitoPin,
                            onRequestDisableIncognitoPin = viewModel::requestDisableIncognitoPin,
                            onOpenAdBlockDashboard = { viewModel.openOverlay(BrowserOverlay.AdBlockDashboard) },
                            onOpenVpnSettings = { viewModel.openOverlay(BrowserOverlay.VpnSettings) },
                            onOpenDownloads = { viewModel.openOverlay(BrowserOverlay.Downloads) },
                            onSuppressNextBackgroundLock = onSuppressNextBackgroundLock,
                            isCheckingForUpdates = isCheckingForUpdates,
                            onCheckForUpdates = { viewModel.checkForAppUpdates(silent = false) },
                            onSetBackgroundAudioMode = viewModel::setBackgroundAudioMode,
                            onResetBackgroundAudioSites = viewModel::resetBackgroundAudioSiteDecisions,
                            onToggleBuiltInExtension = viewModel::toggleBuiltInExtension,
                            onInstallUserExtensionFromCode = viewModel::installUserExtensionFromCode,
                            onInstallUserExtensionFromUrl = viewModel::installUserExtensionFromUrl,
                            onSaveCustomUserExtension = viewModel::saveCustomUserExtension,
                            onToggleUserExtension = viewModel::toggleUserExtension,
                            onDeleteUserExtension = viewModel::deleteUserExtension,
                            onShowMessage = viewModel::emitMessage,
                            onBack = viewModel::closeOverlay
                        )
                    }
                    BrowserOverlay.Reviews -> {
                        val reviews by viewModel.reviews.collectAsStateWithLifecycle()
                        val ownReview by viewModel.ownReview.collectAsStateWithLifecycle()
                        ReviewsScreen(
                            reviews = reviews,
                            ownReview = ownReview,
                            userAccount = userAccount,
                            isIncognito = activeTab.isIncognito,
                            onSubmitReview = viewModel::submitOwnReview,
                            onLikeReview = viewModel::likeReview,
                            onDeleteReview = viewModel::deleteReview,
                            onOpenAccount = { showUserAccountDialog = true },
                            onBack = viewModel::closeOverlay
                        )
                    }
                    BrowserOverlay.UserAccount -> {
                        LaunchedEffect(activeOverlay) {
                            showUserAccountDialog = true
                            viewModel.closeOverlay()
                        }
                    }
                }
            }

            // User Account Dialog
            if (showUserAccountDialog) {
                val savedAccounts by viewModel.allAccounts.collectAsStateWithLifecycle()
                UserAccountDialog(
                    currentAccount = userAccount,
                    savedAccounts = savedAccounts,
                    googleWebSignedIn = googleWebSignedIn,
                    googleDetectedEmail = googleDetectedEmail,
                    authError = accountAuthError,
                    onClearError = viewModel::clearAccountAuthError,
                    onDismiss = { showUserAccountDialog = false },
                    onRegister = viewModel::registerAccount,
                    onLoginWithPassword = viewModel::loginWithPassword,
                    onSwitchSavedAccount = viewModel::switchActiveAccount,
                    onLaunchGoogleSignIn = viewModel::launchGoogleSignInFlow,
                    onLaunchCreateGoogleAccount = viewModel::launchCreateGoogleAccountFlow,
                    onOpenGoogleAccountHub = viewModel::openGoogleAccountHub,
                    onSignOutGoogleWeb = viewModel::signOutGoogleWebSession,
                    onLogout = viewModel::logoutAccount,
                    onUpdateProfile = viewModel::updateAccountProfile
                )
            }

            // Animated Liquid Glass Live Download Card with Progress & Direct Jump to Downloads
            if (activeOverlay != BrowserOverlay.Downloads && !isIncognitoVaultLocked) {
                LiveDownloadFloatingCard(
                    download = activeDownloadBanner,
                    onPause = viewModel::pauseDownload,
                    onResume = viewModel::resumeDownload,
                    onOpen = viewModel::openDownloadedFile,
                    onOpenDownloads = {
                        viewModel.dismissDownloadBanner()
                        viewModel.openOverlay(BrowserOverlay.Downloads)
                    },
                    onDismiss = viewModel::dismissDownloadBanner,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = if (isFullscreen || !settings.showBottomBar) 16.dp else 88.dp
                        )
                )
            }

            // Fullscreen Liquid Glass Private Vault Lock Screen (when Incognito returned from background)
            IncognitoVaultLockOverlay(
                visible = isIncognitoVaultLocked && activeTab.isIncognito,
                hasPinSet = settings.incognitoLockEnabled && settings.incognitoPinHash.isNotBlank(),
                biometricAvailable = biometricAvailable && settings.incognitoBiometricEnabled,
                onUnlockWithFingerprint = viewModel::triggerVaultUnlockPrompt,
                onUnlockWithPin = viewModel::onBiometricFallbackToPin,
                onExitIncognito = viewModel::exitLockedIncognitoToNormalTab
            )

            // Chrome-Style Install Site Dialog
            if (showInstallWebAppDialog && !activeTab.isHome) {
                InstallWebAppDialog(
                    initialTitle = activeTab.title,
                    url = activeTab.url,
                    onInstall = { name ->
                        showInstallWebAppDialog = false
                        viewModel.installSiteAsWebApp(name, activeTab.url)
                    },
                    onDismiss = { showInstallWebAppDialog = false }
                )
            }

            // Built-in In-App Media & File Viewer (Video, Audio, Image, PDF, HTML, Text/Code)
            val mediaItem = activeInAppMedia
            if (mediaItem != null) {
                val viewerKind = remember(mediaItem.id, mediaItem.filePath) {
                    com.example.ui.screens.detectInAppViewerKind(mediaItem)
                        ?: com.example.ui.screens.InAppViewerKind.VIDEO
                }
                com.example.ui.screens.InAppMediaViewerScreen(
                    item = mediaItem,
                    viewerKind = viewerKind,
                    onClose = viewModel::closeInAppMedia,
                    onShare = { viewModel.shareDownloadedFile(mediaItem) },
                    onOpenExternal = {
                        viewModel.closeInAppMedia()
                        viewModel.openDownloadedFileExternally(mediaItem)
                    },
                    onShowMessage = viewModel::emitMessage
                )
            }

            // Security & Vault Dialogs
            sslWarning?.let { req ->
                SslWarningDialog(
                    request = req,
                    onCancel = viewModel::cancelSslConnection,
                    onProceedUnsafe = viewModel::proceedUnsafeSslConnection
                )
            }

            sitePermissionPrompt?.let { prompt ->
                SitePermissionDialog(
                    prompt = prompt,
                    onAllow = {
                        val needed = mutableListOf<String>()
                        when (prompt) {
                            is SitePermissionPrompt.WebMedia -> {
                                if (prompt.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) {
                                    if (!settings.allowCameraSites) {
                                        viewModel.resolveSitePermission(false)
                                        viewModel.emitMessage("Camera access for websites is disabled in Settings.")
                                        return@SitePermissionDialog
                                    }
                                    needed.add(Manifest.permission.CAMERA)
                                }
                                if (prompt.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) {
                                    if (!settings.allowMicSites) {
                                        viewModel.resolveSitePermission(false)
                                        viewModel.emitMessage("Microphone access for websites is disabled in Settings.")
                                        return@SitePermissionDialog
                                    }
                                    needed.add(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                            is SitePermissionPrompt.Geolocation -> {
                                if (!settings.allowLocationSites) {
                                    viewModel.resolveSitePermission(false)
                                    viewModel.emitMessage("Location access for websites is disabled in Settings.")
                                    return@SitePermissionDialog
                                }
                                needed.add(Manifest.permission.ACCESS_COARSE_LOCATION)
                            }
                            is SitePermissionPrompt.WebNotification -> {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    needed.add(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                        }

                        val missing = needed.filter {
                            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
                        }
                        if (missing.isEmpty()) {
                            viewModel.resolveSitePermission(true)
                        } else {
                            onSuppressNextBackgroundLock()
                            runtimePermissionsLauncher.launch(missing.toTypedArray())
                        }
                    },
                    onDeny = { viewModel.resolveSitePermission(false) }
                )
            }

            incognitoPinChallenge?.let { challenge ->
                IncognitoPinDialog(
                    challenge = challenge,
                    biometricAvailable = biometricAvailable && settings.incognitoBiometricEnabled,
                    onRequestBiometric = viewModel::triggerVaultUnlockPrompt,
                    onSubmit = viewModel::submitIncognitoPin,
                    onDismiss = viewModel::dismissIncognitoPinChallenge
                )
            }

            // Official Android "Install Unknown Apps" Permission Prompt for APKs
            pendingUnknownSourcesInstall?.let { apkItem ->
                UnknownSourcesPermissionDialog(
                    fileName = apkItem.fileName,
                    onOpenSettings = {
                        onSuppressNextBackgroundLock()
                        runCatching {
                            unknownSourcesLauncher.launch(
                                viewModel.downloadManager.createUnknownSourcesSettingsIntent()
                            )
                        }.onFailure {
                            viewModel.dismissUnknownSourcesPrompt()
                            viewModel.emitMessage("Open Android Settings -> Install unknown apps -> Allow Nova Browser")
                        }
                    },
                    onDismiss = viewModel::dismissUnknownSourcesPrompt
                )
            }

            // Signature Conflict Dialog — when downloaded APK has a different signing cert
            pendingSignatureConflict?.let { apkItem ->
                SignatureConflictDialog(
                    fileName = apkItem.fileName,
                    onUninstallAndInstall = {
                        viewModel.dismissSignatureConflictDialog()
                        runCatching {
                            context.startActivity(
                                viewModel.downloadManager.createUninstallSelfIntent()
                            )
                        }.onFailure {
                            viewModel.emitMessage("Go to Settings → Apps → Nova Browser → Uninstall, then install the update.")
                        }
                    },
                    onDismiss = viewModel::dismissSignatureConflictDialog
                )
            }

            // Live HTTPS & Site Security Inspector Dialog
            if (showSiteSecurityDialog && !activeTab.isHome) {
                val siteNotificationRules by viewModel.siteNotificationRules.collectAsStateWithLifecycle()
                val adBlockRules by viewModel.adBlockRules.collectAsStateWithLifecycle()
                val currentHostAllowlisted = remember(adBlockRules, activeTab.url) {
                    val host = UrlResolver.extractHost(activeTab.url).removePrefix("www.")
                    host.isNotBlank() && viewModel.adBlockEngine.isHostAllowlisted(host)
                }
                val certSummary = remember(activeTab.id, activeTab.url, activeTab.lastUpdatedAt) {
                    viewModel.getActiveSiteCertificateSummary()
                }
                val currentSiteRule = remember(siteNotificationRules, currentHostAllowlisted, activeTab.url) {
                    val host = UrlResolver.extractHost(activeTab.url).removePrefix("www.")
                    siteNotificationRules.firstOrNull { it.host == host }
                }
                SiteSecurityInspectorDialog(
                    summary = certSummary,
                    adBlockEnabled = settings.adBlockEnabled,
                    isHostAllowlisted = currentHostAllowlisted,
                    httpsOnlyMode = settings.httpsOnlyMode,
                    isIncognito = activeTab.isIncognito,
                    siteNotificationsAllowed = currentSiteRule?.allowed == true,
                    siteNotificationSoundId = currentSiteRule?.soundId ?: settings.siteNotificationSoundId,
                    onToggleAllowlist = viewModel::toggleCurrentSiteAllowlist,
                    onToggleHttpsOnly = viewModel::setHttpsOnlyMode,
                    onToggleSiteNotifications = { allowed ->
                        viewModel.setSiteNotificationEnabled(certSummary.host, allowed)
                    },
                    onSelectSiteSound = { soundId ->
                        viewModel.setSiteNotificationSoundForHost(certSummary.host, soundId)
                    },
                    onTestSiteNotification = {
                        val soundId = currentSiteRule?.soundId ?: settings.siteNotificationSoundId
                        viewModel.sendTestSiteNotification(certSummary.host, soundId)
                    },
                    onOpenShieldDashboard = { viewModel.openOverlay(BrowserOverlay.AdBlockDashboard) },
                    onDismiss = { showSiteSecurityDialog = false }
                )
            }

            // Animated Liquid Glass In-App GitHub Update Popup
            availableAppUpdate?.let { update ->
                AppUpdateLiquidGlassDialog(
                    updateInfo = update,
                    updateDownload = updateDownload,
                    onUpdateNow = { viewModel.startAppUpdateInstall(update) },
                    onLater = viewModel::dismissAvailableUpdate,
                    onOpenReleasePage = {
                        viewModel.dismissAvailableUpdate()
                        viewModel.navigateActiveTab(update.releasePageUrl)
                    }
                )
            }

            // Global Animated Liquid Glass Floating Toast (visible across Home, WebView, Menu & Settings)
            val density = LocalDensity.current
            val imeBottomPx = WindowInsets.ime.getBottom(density)
            val isDownloadCardShown = activeDownloadBanner != null &&
                activeOverlay != BrowserOverlay.Downloads &&
                !isIncognitoVaultLocked
            val toastBottomPadding = when {
                imeBottomPx > 0 -> 14.dp
                activeOverlay == BrowserOverlay.None && !isFullscreen && settings.showBottomBar ->
                    if (isDownloadCardShown) 186.dp else 88.dp
                isDownloadCardShown -> 122.dp
                else -> 22.dp
            }
            if (activeOverlay == BrowserOverlay.None && !isIncognitoVaultLocked) {
                val popupPrompt = pendingPopupPermission
                val redirectPrompt = pendingRedirectPermission
                if (redirectPrompt != null) {
                    RedirectAskBar(
                        host = redirectPrompt.third,
                        url = redirectPrompt.second,
                        onBlockOnce = viewModel::denyPendingRedirect,
                        onAllowOnce = viewModel::allowPendingRedirect,
                        onAlwaysBlockAll = viewModel::alwaysBlockRedirects,
                        onDismiss = viewModel::dismissPendingRedirectPrompt,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                bottom = if (isFullscreen || !settings.showBottomBar) 16.dp else 88.dp
                            )
                    )
                } else if (popupPrompt != null) {
                    PopupAskBar(
                        host = popupPrompt.second,
                        url = popupPrompt.first,
                        onBlockOnce = viewModel::denyPendingPopup,
                        onAllowOnce = viewModel::allowPendingPopup,
                        onAlwaysBlockAll = viewModel::alwaysBlockPopups,
                        onDismiss = viewModel::dismissPendingPopupPrompt,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                bottom = if (isFullscreen || !settings.showBottomBar) 16.dp else 88.dp
                            )
                    )
                } else {
                    pendingBackgroundAudioHost?.let { host ->
                        BackgroundAudioAskBar(
                            host = host,
                            onAllowSite = { viewModel.allowBackgroundAudioForHost(host) },
                            onAlwaysAllSites = {
                                viewModel.setBackgroundAudioMode(com.example.data.preferences.BackgroundAudioMode.ALWAYS)
                            },
                            onDeny = { viewModel.denyBackgroundAudioForHost(host) },
                            onDismiss = { viewModel.dismissBackgroundAudioPrompt(host) },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    bottom = if (isFullscreen || !settings.showBottomBar) 16.dp else 88.dp
                                )
                        )
                    }
                }
            }
            LiquidGlassFloatingToast(
                message = activeToastMessage,
                onDismiss = { activeToastMessage = null },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(start = 18.dp, end = 18.dp, bottom = toastBottomPadding)
            )

            // Global Sakuga VFX Particle Layer (non-touch-intercepting, theme-adaptive)
            SakugaVfxCanvasOverlay(controller = sakugaVfx)

            // Fast Liquid Glass Splash Reveal
            SplashOverlay(
                visible = showSplash,
                onFinished = { showSplash = false }
            )
        }
        }
    }
}

@Composable
private fun OverlayScrimLayer(
    activeOverlay: BrowserOverlay,
    effectiveDarkTheme: Boolean
) {
    // Keep Menu scrim subtle so the 18dp blurred homepage/website glows visibly behind it
    val overlayScrimAlphaState = animateFloatAsState(
        targetValue = when (activeOverlay) {
            BrowserOverlay.None -> 0f
            BrowserOverlay.Menu -> if (effectiveDarkTheme) 0.22f else 0.14f
            else -> 0.34f
        },
        animationSpec = tween(durationMillis = 220),
        label = "glass_overlay_scrim"
    )
    val scrimBaseColor = if (effectiveDarkTheme) Color(0xFF030712) else Color(0xFF0F172A)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayScrimAlphaState.value }
            .background(scrimBaseColor)
            .then(
                if (activeOverlay != BrowserOverlay.None) Modifier.consumeAllTouches()
                else Modifier
            )
    )
}
