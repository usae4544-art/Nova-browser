package com.example.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.graphics.Bitmap
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.components.NovaHomeAdController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import kotlinx.coroutines.flow.StateFlow
import com.example.data.local.ShortcutEntity
import com.example.data.preferences.BrowserSettings
import com.example.engine.AdBlockStats
import com.example.engine.ChromiumEngineInfo
import com.example.engine.PageSecurityState
import com.example.engine.TabWebViewManager
import com.example.engine.UrlResolver
import com.example.ui.components.GlassIconButton
import com.example.ui.components.IphoneLiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.LiquidProgressBar
import com.example.ui.components.LocalSakugaVfx
import com.example.ui.components.NovaWallpaperBackground
import com.example.ui.components.rememberSakugaTypewriterTracker
import com.example.ui.components.sakugaSquashScale
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.IncognitoAccent
import com.example.ui.theme.LocalNovaGlassColors
import com.example.ui.theme.MintSecure
import com.example.viewmodel.BrowserTab
import com.example.viewmodel.FindInPageState
import com.example.vpn.OnionVpnRuntimeState
import com.example.vpn.VpnRuntimeState

@Composable
fun BrowserMainScreen(
    activeTab: BrowserTab,
    tabCount: Int,
    hasPreviousTabInHistory: Boolean,
    settings: BrowserSettings,
    shortcutsFlow: StateFlow<List<ShortcutEntity>>,
    adBlockStatsFlow: StateFlow<AdBlockStats>,
    vpnState: VpnRuntimeState,
    onionVpnState: OnionVpnRuntimeState = OnionVpnRuntimeState(),
    chromiumInfo: ChromiumEngineInfo,
    findInPage: FindInPageState,
    isFullscreenMode: Boolean,
    barsHiddenByScroll: Boolean,
    fullscreenVideoView: View?,
    webViewManager: TabWebViewManager,
    hasOverlayOpen: Boolean = false,
    hideWebContent: Boolean = false,
    homeAdController: NovaHomeAdController? = null,
    nativeAdController: NovaHomeAdController? = null,
    homeAdDismissed: Boolean = false,
    onDismissHomeAd: () -> Unit = {},
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onNewTab: () -> Unit,
    onReloadOrStop: () -> Unit,
    onOpenTabSwitcher: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenAdBlock: () -> Unit,
    onInspectSiteSecurity: () -> Unit,
    onOpenVpn: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenReviews: () -> Unit = {},
    onOpenAccount: () -> Unit = {},
    onOpenIncognitoTab: () -> Unit,
    onBurnIncognitoSession: () -> Unit,
    onAddShortcut: (String, String) -> Unit,
    onDeleteShortcut: (Long) -> Unit,
    onUpdateFindQuery: (String) -> Unit,
    onFindNext: (Boolean) -> Unit,
    onCloseFindInPage: () -> Unit,
    onExitFullscreen: () -> Unit,
    onExitFullscreenVideo: () -> Unit,
    onRestoreBottomBar: () -> Unit = {},
    onSaveOrbPosition: (Float, Float) -> Unit = { _, _ -> }
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    var isOmniboxFocused by remember { mutableStateOf(false) }
    var omniboxValue by remember {
        mutableStateOf(
            TextFieldValue(
                text = if (activeTab.isHome) "" else activeTab.url
            )
        )
    }

    LaunchedEffect(activeTab.id, activeTab.url, isOmniboxFocused) {
        if (!isOmniboxFocused) {
            val display = if (activeTab.isHome) "" else activeTab.url
            omniboxValue = TextFieldValue(display, TextRange(display.length))
        }
    }

    // Unified deterministic system back handler:
    // Priority: Fullscreen video -> Find-in-page -> Fullscreen UI -> Current Website Back -> Parent Tab / NOVA Home -> Previous Tab
    val shouldInterceptBack = fullscreenVideoView != null ||
        findInPage.isActive ||
        isFullscreenMode ||
        !activeTab.isHome ||
        hasPreviousTabInHistory

    BackHandler(enabled = shouldInterceptBack) {
        when {
            fullscreenVideoView != null -> onExitFullscreenVideo()
            findInPage.isActive -> onCloseFindInPage()
            isFullscreenMode -> onExitFullscreen()
            else -> onBack()
        }
    }

    fun submitOmnibox() {
        val query = omniboxValue.text.trim()
        keyboardController?.hide()
        focusManager.clearFocus()
        isOmniboxFocused = false
        if (query.isNotEmpty()) {
            onNavigate(query)
        }
    }

    // Smooth immersive system-bars control during fullscreen HTML5 video playback
    val view = LocalView.current
    DisposableEffect(fullscreenVideoView != null) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (fullscreenVideoView != null && controller != null) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (fullscreenVideoView != null && controller != null) {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val overlayDepthScaleState = animateFloatAsState(
        targetValue = if (hasOverlayOpen) 0.975f else 1f,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "overlay_depth_scale"
    )

    var expandCompactScrolledBars by remember(activeTab.id, barsHiddenByScroll) { mutableStateOf(false) }
    val barsVisible = !isFullscreenMode &&
        fullscreenVideoView == null &&
        (activeTab.isHome || !barsHiddenByScroll || expandCompactScrolledBars || isOmniboxFocused || findInPage.isActive)

    // Hide the duplicate top omnibox on NOVA Home (Home has its own hero search capsule).
    // Always show it on live websites, when focused, or during Find-in-Page.
    val showTopCapsule = !isFullscreenMode &&
        fullscreenVideoView == null &&
        ((!activeTab.isHome && settings.showTopBar) || isOmniboxFocused || findInPage.isActive)
    val showBottomCapsule = barsVisible && !isImeVisible && settings.showBottomBar
    val showCompactScrollBadge = false
    val isCompactWindowWidth = LocalConfiguration.current.screenWidthDp < 360
    val statusBarTopPadding = WindowInsets.statusBars.union(WindowInsets.captionBar)
        .asPaddingValues()
        .calculateTopPadding()

    Box(modifier = Modifier.fillMaxSize()) {
        if (activeTab.isHome || hasOverlayOpen || hideWebContent) {
            NovaWallpaperBackground(
                isIncognito = activeTab.isIncognito
            )
        }

        val statusSafeModifier = if (isFullscreenMode || fullscreenVideoView != null || activeTab.isHome) {
            Modifier
        } else {
            Modifier
                .background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.captionBar))
                .padding(top = if (settings.showTopBar) 56.dp else 0.dp)
        }

        // Persistent WebView Stage: keeps active tab visible AND keeps background-audio tabs attached cleanly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(statusSafeModifier)
        ) {
            WebViewHost(
                tabId = activeTab.id,
                tabUrl = activeTab.url,
                isHome = activeTab.isHome,
                hideWebContent = hideWebContent,
                isIncognito = activeTab.isIncognito,
                desktopMode = activeTab.desktopMode,
                webViewManager = webViewManager
            )
        }

        // Smooth GPU-safe Crossfade between NOVA Home and Full-Bleed Live Webpage
        // (avoids offscreen scale RenderNode layers over AndroidView(WebView) & video surfaces)
        AnimatedContent(
            targetState = activeTab.isHome,
            transitionSpec = {
                fadeIn(tween(190, easing = FastOutSlowInEasing))
                    .togetherWith(fadeOut(tween(150, easing = FastOutSlowInEasing)))
            },
            label = "site_open_pro_transition",
            modifier = Modifier.fillMaxSize()
        ) { showingHome ->
            if (showingHome) {
                val homeShortcuts by shortcutsFlow.collectAsStateWithLifecycle()
                val homeAdBlockStats by adBlockStatsFlow.collectAsStateWithLifecycle()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val s = overlayDepthScaleState.value
                            scaleX = s
                            scaleY = s
                        }
                ) {
                    NovaHomeScreen(
                        isIncognito = activeTab.isIncognito,
                        searchEngine = settings.searchEngine,
                        shortcuts = homeShortcuts,
                        adBlockEnabled = settings.adBlockEnabled,
                        adBlockStats = homeAdBlockStats,
                        vpnState = vpnState,
                        onionVpnState = onionVpnState,
                        chromiumInfo = chromiumInfo,
                        topContentPadding = statusBarTopPadding + if (isOmniboxFocused || findInPage.isActive) 62.dp else 10.dp,
                        bottomContentPadding = if (isFullscreenMode || isImeVisible || !settings.showBottomBar) 16.dp else 92.dp,
                        onNavigate = onNavigate,
                        onAddShortcut = onAddShortcut,
                        onDeleteShortcut = onDeleteShortcut,
                        onOpenIncognitoTab = onOpenIncognitoTab,
                        onBurnIncognitoSession = onBurnIncognitoSession,
                        onOpenQrScanner = onOpenQrScanner,
                        onOpenAdBlock = onOpenAdBlock,
                        onOpenVpn = onOpenVpn,
                        onOpenDownloads = onOpenDownloads,
                        onOpenBookmarks = onOpenBookmarks,
                        onOpenHistory = onOpenHistory,
                        onOpenNotes = onOpenNotes,
                        onOpenReviews = onOpenReviews,
                        onOpenAccount = onOpenAccount,
                        homeAdController = homeAdController,
                        nativeAdController = nativeAdController,
                        homeAdDismissed = homeAdDismissed,
                        adsDisabledForever = settings.adsDisabledForever,
                        onDismissHomeAd = onDismissHomeAd
                    )
                }
            } else {
                // Keep WebView chrome overlays cleanly layered above persistent WebView stage
                Box(modifier = Modifier.fillMaxSize()) {

                    // Subtle soft feathered fade only under the Android status bar icons
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.captionBar))
                            .height(14.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.36f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    // Graceful Network / Renderer Error Card Overlay
                    if (!activeTab.networkErrorMessage.isNullOrBlank()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.92f))
                                .padding(24.dp)
                        ) {
                            LiquidGlassSurface(
                                shape = RoundedCornerShape(24.dp),
                                strong = true,
                                modifier = Modifier.widthIn(max = 420.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WifiOff,
                                        contentDescription = null,
                                        tint = CoralDanger,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Page Couldn't Load",
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = activeTab.networkErrorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(onClick = onReloadOrStop) {
                                            Text("Reload")
                                        }
                                        Button(onClick = onHome) {
                                            Text("Home")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Clean GPU scrim veil over active webpage when 3-dot Menu / Overlays open
                    AnimatedVisibility(
                        visible = hasOverlayOpen,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(130)),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val glass = LocalNovaGlassColors.current
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    MaterialTheme.colorScheme.background.copy(
                                        alpha = if (glass.isDark) 0.56f else 0.46f
                                    )
                                )
                        )
                    }
                }
            }
        }

        // Top Floating Compact Omnibox Capsule (GPU-only tween for zero-lag scroll)
        AnimatedVisibility(
            visible = showTopCapsule,
            enter = slideInVertically(
                animationSpec = tween(150, easing = FastOutSlowInEasing)
            ) { -it } + fadeIn(tween(140)),
            exit = slideOutVertically(
                animationSpec = tween(130, easing = FastOutSlowInEasing)
            ) { -it } + fadeOut(tween(120)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.captionBar))
                .padding(horizontal = if (isCompactWindowWidth) 8.dp else 12.dp, vertical = 4.dp)
                .graphicsLayer {
                    val s = overlayDepthScaleState.value
                    scaleX = s
                    scaleY = s
                }
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 720.dp)
            ) {
                if (settings.showTopBar || isOmniboxFocused) {
                    TopLiquidOmnibox(
                        activeTab = activeTab,
                        omniboxValue = omniboxValue,
                        isFocused = isOmniboxFocused,
                        adBlockEnabled = settings.adBlockEnabled,
                        searchEngineName = settings.searchEngine.displayName,
                        onValueChange = { omniboxValue = it },
                        onFocusChanged = { focused ->
                            isOmniboxFocused = focused
                            if (focused) {
                                val currentText = if (activeTab.isHome) "" else activeTab.url
                                omniboxValue = TextFieldValue(
                                    text = currentText,
                                    selection = TextRange(0, currentText.length)
                                )
                            }
                        },
                        onSubmit = { submitOmnibox() },
                        onClear = { omniboxValue = TextFieldValue("") },
                        onShieldClick = {
                            if (activeTab.isHome) onOpenAdBlock() else onInspectSiteSecurity()
                        },
                        onReloadOrStop = onReloadOrStop,
                        onQrClick = onOpenQrScanner
                    )
                }

                AnimatedVisibility(visible = findInPage.isActive) {
                    FindInPageFloatingBar(
                        state = findInPage,
                        onQueryChange = onUpdateFindQuery,
                        onPrev = { onFindNext(false) },
                        onNext = { onFindNext(true) },
                        onClose = onCloseFindInPage,
                        modifier = Modifier.padding(top = if (settings.showTopBar || isOmniboxFocused) 8.dp else 0.dp)
                    )
                }
            }
        }

        // Compact Address Pill while scrolling down full-screen pages (tap to restore bars)
        AnimatedVisibility(
            visible = showCompactScrollBadge,
            enter = slideInVertically(
                animationSpec = tween(150, easing = FastOutSlowInEasing)
            ) { -it } + fadeIn(tween(140)),
            exit = slideOutVertically(
                animationSpec = tween(130, easing = FastOutSlowInEasing)
            ) { -it } + fadeOut(tween(120)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.captionBar))
                .padding(horizontal = 24.dp, vertical = 6.dp)
        ) {
            IphoneLiquidGlassPill(
                accentGlow = activeTab.isIncognito,
                modifier = Modifier
                    .widthIn(min = 140.dp, max = 230.dp)
                    .clickable { expandCompactScrolledBars = true }
                    .testTag("compact_scrolled_address_pill")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = if (activeTab.isIncognito) Icons.Rounded.PrivacyTip else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (activeTab.securityState == PageSecurityState.SECURE_HTTPS) MintSecure else LocalNovaGlassColors.current.accentStart,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = UrlResolver.displayHostOrTitle(activeTab.url, activeTab.title),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Bottom Floating Navigation Capsule Dock
        AnimatedVisibility(
            visible = showBottomCapsule,
            enter = slideInVertically(
                animationSpec = tween(160, easing = FastOutSlowInEasing)
            ) { it } + fadeIn(tween(140)),
            exit = slideOutVertically(
                animationSpec = tween(130, easing = FastOutSlowInEasing)
            ) { it } + fadeOut(tween(120)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = if (isCompactWindowWidth) 10.dp else 24.dp, vertical = if (isCompactWindowWidth) 8.dp else 12.dp)
                .graphicsLayer {
                    val s = overlayDepthScaleState.value
                    scaleX = s
                    scaleY = s
                }
        ) {
            IphoneFloatingLiquidDock(
                isHome = activeTab.isHome,
                tabCount = tabCount,
                isIncognito = activeTab.isIncognito,
                onHome = onHome,
                onNewTab = onNewTab,
                onTabsClick = onOpenTabSwitcher,
                onMenuClick = onOpenMenu
            )
        }

        // Zero-footprint Draggable iOS-style Liquid Glass Orb when Bottom Dock is hidden
        // Morphs smoothly into a tiny translucent circular orb ("gola") after 3s idle; drag anywhere, tap to restore dock!
        if (!showBottomCapsule && !isFullscreenMode && fullscreenVideoView == null && !isImeVisible) {
            DraggableFloatingGlassOrb(
                isIncognito = activeTab.isIncognito,
                initialXFraction = settings.floatingOrbXFraction,
                initialYFraction = settings.floatingOrbYFraction,
                onPositionSaved = onSaveOrbPosition,
                onRestoreBottomBar = {
                    if (!settings.showBottomBar) {
                        onRestoreBottomBar()
                    } else {
                        expandCompactScrolledBars = true
                    }
                },
                onOpenMenu = onOpenMenu,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Exit Fullscreen Floating Pill
        if (isFullscreenMode && fullscreenVideoView == null) {
            IphoneLiquidGlassPill(
                accentGlow = true,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(18.dp)
            ) {
                GlassIconButton(
                    icon = Icons.Rounded.FullscreenExit,
                    contentDescription = stringResource(R.string.cd_fullscreen),
                    onClick = onExitFullscreen,
                    testTagName = "exit_fullscreen_button"
                )
            }
        }

        // Fullscreen HTML5 / YouTube Video Host
        if (fullscreenVideoView != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { container ->
                        if (fullscreenVideoView.parent !== container) {
                            (fullscreenVideoView.parent as? ViewGroup)?.removeView(fullscreenVideoView)
                            container.removeAllViews()
                            container.addView(
                                fullscreenVideoView,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                IphoneLiquidGlassPill(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.captionBar))
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            GlassIconButton(
                                icon = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = "Picture in Picture",
                                onClick = {
                                    val activity = view.context as? Activity
                                    if (activity != null) {
                                        runCatching {
                                            activity.enterPictureInPictureMode(
                                                PictureInPictureParams.Builder().build()
                                            )
                                        }
                                    }
                                }
                            )
                        }
                        GlassIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Exit fullscreen video",
                            onClick = onExitFullscreenVideo
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WebViewHost(
    tabId: String,
    tabUrl: String,
    isHome: Boolean,
    hideWebContent: Boolean,
    isIncognito: Boolean,
    desktopMode: Boolean,
    webViewManager: TabWebViewManager
) {
    AndroidView(
        factory = { ctx ->
            FrameLayout(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
        },
        update = { container ->
            val bgAudioTabIds = webViewManager.getBackgroundAudioTabIds()
            val showActive = !isHome && !hideWebContent
            val activeWebView = if (showActive) {
                webViewManager.getOrCreateWebView(
                    context = container.context,
                    tabId = tabId,
                    isIncognito = isIncognito,
                    desktopMode = desktopMode
                )
            } else null

            // Detach views that are neither active nor actively playing background-allowed audio
            val keepViews = HashSet<android.webkit.WebView>()
            if (activeWebView != null) keepViews.add(activeWebView)
            bgAudioTabIds.forEach { bgId ->
                webViewManager.getExistingWebView(bgId)?.let { keepViews.add(it) }
            }

            for (i in container.childCount - 1 downTo 0) {
                val child = container.getChildAt(i) as? android.webkit.WebView ?: continue
                if (child !in keepViews) {
                    container.removeViewAt(i)
                }
            }

            keepViews.forEach { wv ->
                if (wv.parent !== container) {
                    (wv.parent as? ViewGroup)?.removeView(wv)
                    container.addView(
                        wv,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                }
                if (wv === activeWebView) {
                    wv.visibility = View.VISIBLE
                    wv.isFocusable = true
                    wv.bringToFront()
                } else {
                    wv.visibility = View.INVISIBLE
                    wv.isFocusable = false
                }
            }

            container.visibility = if (keepViews.isEmpty()) View.GONE else View.VISIBLE

            if (activeWebView != null && activeWebView.url.isNullOrBlank() && tabUrl.startsWith("http")) {
                webViewManager.loadUrl(tabId, tabUrl)
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .testTag("chromium_webview_container")
    )
}

@Composable
private fun TopLiquidOmnibox(
    activeTab: BrowserTab,
    omniboxValue: TextFieldValue,
    isFocused: Boolean,
    adBlockEnabled: Boolean,
    searchEngineName: String,
    onValueChange: (TextFieldValue) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    onShieldClick: () -> Unit,
    onReloadOrStop: () -> Unit,
    onQrClick: () -> Unit
) {
    val glass = LocalNovaGlassColors.current
    val pillShape = RoundedCornerShape(50)
    val activeAccent = if (activeTab.isIncognito) glass.accentStart else glass.accentEnd
    val borderColor = if (isFocused) {
        (if (activeTab.isIncognito) glass.accentStart else MaterialTheme.colorScheme.primary).copy(alpha = 0.65f)
    } else {
        glass.glassBorderTop
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(pillShape)
            .background(glass.glassSurfaceStrong)
            .border(width = if (isFocused) 1.25.dp else 0.9.dp, color = borderColor, shape = pillShape)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 7.dp)
            ) {
                val (secIcon, secTint) = when {
                    isFocused && omniboxValue.text.isNotEmpty() -> Icons.Rounded.Search to MaterialTheme.colorScheme.onSurfaceVariant
                    activeTab.isIncognito -> Icons.Rounded.PrivacyTip to glass.accentStart
                    activeTab.securityState == PageSecurityState.CERT_ERROR -> Icons.Rounded.Warning to CoralDanger
                    activeTab.securityState == PageSecurityState.INSECURE_HTTP -> Icons.Rounded.Warning to AmberWarning
                    activeTab.securityState == PageSecurityState.SECURE_HTTPS -> Icons.Rounded.Lock to MintSecure
                    else -> Icons.Rounded.Shield to if (adBlockEnabled) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(secTint.copy(alpha = if (glass.isDark) 0.14f else 0.11f))
                        .clickable(onClick = onShieldClick)
                        .testTag("omnibox_shield_button")
                ) {
                    Icon(
                        imageVector = secIcon,
                        contentDescription = stringResource(R.string.cd_shield),
                        tint = secTint,
                        modifier = Modifier.size(17.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp)
                ) {
                    if (!isFocused && activeTab.isHome) {
                        Text(
                            text = if (activeTab.isIncognito) "Private search or URL" else "Search $searchEngineName or type URL",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (!isFocused && !activeTab.isHome) {
                        Text(
                            text = UrlResolver.displayHostOrTitle(activeTab.url, activeTab.title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val displayedValue = if (isFocused) omniboxValue else TextFieldValue("")
                    val typewriter = rememberSakugaTypewriterTracker(displayedValue.text)

                    BasicTextField(
                        value = displayedValue,
                        onValueChange = { next ->
                            typewriter.onValueChange(previousText = displayedValue.text, next = next)
                            onValueChange(next)
                        },
                        onTextLayout = { typewriter.onTextLayout(it) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(
                            onGo = { onSubmit() },
                            onSearch = { onSubmit() },
                            onDone = { onSubmit() }
                        ),
                        decorationBox = { innerTextField ->
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 40.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onGloballyPositioned { typewriter.onPositioned(it) }
                                ) {
                                    innerTextField()
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 40.dp)
                            .onFocusChanged { onFocusChanged(it.isFocused) }
                            .testTag("omnibox_input")
                    )
                }

                if (isFocused) {
                    if (omniboxValue.text.isNotEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onClear)
                                .testTag("omnibox_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_search),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable(onClick = onSubmit)
                            .testTag("omnibox_search_button")
                    ) {
                        Icon(
                            imageVector = if (omniboxValue.text.isNotEmpty()) {
                                Icons.AutoMirrored.Rounded.ArrowForward
                            } else {
                                Icons.Rounded.Search
                            },
                            contentDescription = stringResource(R.string.cd_search),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else if (activeTab.isHome) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(onClick = onQrClick)
                            .testTag("omnibox_qr_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = stringResource(R.string.cd_qr_scan),
                            tint = glass.accentStart,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(onClick = onReloadOrStop)
                            .testTag("omnibox_reload_button")
                    ) {
                        Icon(
                            imageVector = if (activeTab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                            contentDescription = if (activeTab.isLoading) stringResource(R.string.cd_stop) else stringResource(R.string.cd_refresh),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            if (activeTab.isLoading && activeTab.progress in 1..99) {
                LiquidProgressBar(
                    progress = activeTab.progress / 100f,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .testTag("omnibox_progress")
                )
            }
        }
    }
}

@Composable
private fun FindInPageFloatingBar(
    state: FindInPageState,
    onQueryChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalNovaGlassColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        strong = true,
        accentBorder = true,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (state.query.isEmpty()) {
                    Text(
                        text = "Find in page...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BasicTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(glass.accentStart),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("find_in_page_input")
                )
            }
            if (state.query.isNotEmpty()) {
                Text(
                    text = "${state.activeMatchIndex}/${state.totalMatches}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }
            GlassIconButton(icon = Icons.Rounded.KeyboardArrowUp, contentDescription = "Previous match", onClick = onPrev, iconSize = 20.dp)
            GlassIconButton(icon = Icons.Rounded.KeyboardArrowDown, contentDescription = "Next match", onClick = onNext, iconSize = 20.dp)
            GlassIconButton(icon = Icons.Rounded.Close, contentDescription = "Close find in page", onClick = onClose, iconSize = 18.dp)
        }
    }
}

/**
 * Compact floating iPhone Liquid Glass bottom dock:
 * Removes the bottom back button completely (system back gesture handles site-first back),
 * leaving a crystal-clear floating glass capsule with Home, New Tab, Tabs badge, and Menu.
 */
@Composable
private fun IphoneFloatingLiquidDock(
    isHome: Boolean,
    tabCount: Int,
    isIncognito: Boolean,
    onHome: () -> Unit,
    onNewTab: () -> Unit,
    onTabsClick: () -> Unit,
    onMenuClick: () -> Unit
) {
    val glass = LocalNovaGlassColors.current
    val density = LocalDensity.current
    var homeSlotBounds by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var tabsSlotBounds by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    val targetBounds = if (isHome) homeSlotBounds else tabsSlotBounds

    val lensX by animateFloatAsState(
        targetValue = targetBounds?.first ?: 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "dock_liquid_lens_x"
    )
    val lensW by animateFloatAsState(
        targetValue = targetBounds?.second ?: 0f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 340f),
        label = "dock_liquid_lens_w"
    )
    val travelDist = if (targetBounds != null) abs(targetBounds.first - lensX) else 0f
    val stretchPx = (travelDist * 0.22f).coerceIn(0f, with(density) { 18.dp.toPx() })
    val stretchLeft = if (targetBounds != null && targetBounds.first < lensX) stretchPx * 0.5f else 0f
    val lensHeightLift = 1f + (stretchPx / with(density) { 80.dp.toPx() }).coerceIn(0f, 0.08f)

    IphoneLiquidGlassPill(
        accentGlow = true,
        modifier = Modifier
            .widthIn(min = 216.dp, max = 324.dp)
            .testTag("iphone_liquid_glass_dock")
    ) {
        val dockPrimary = if (isIncognito) IncognitoAccent else glass.accentStart
        val dockSecondary = if (isIncognito) Color(0xFF71717A) else glass.accentEnd
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            if (lensW > 2f) {
                val lensWidthDp = with(density) { (lensW + stretchPx).toDp() }
                Box(
                    modifier = Modifier.matchParentSize()
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset { IntOffset((lensX - stretchLeft).roundToInt(), 0) }
                            .size(width = lensWidthDp, height = 42.dp)
                            .graphicsLayer { scaleY = lensHeightLift }
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        dockPrimary.copy(alpha = if (glass.isDark) 0.26f else 0.16f),
                                        dockSecondary.copy(alpha = if (glass.isDark) 0.18f else 0.10f)
                                    )
                                )
                            )
                            .border(
                                width = 0.9.dp,
                                brush = Brush.linearGradient(
                                    listOf(
                                        dockPrimary.copy(alpha = if (glass.isDark) 0.62f else 0.48f),
                                        dockSecondary.copy(alpha = if (glass.isDark) 0.45f else 0.34f)
                                    )
                                ),
                                shape = RoundedCornerShape(50)
                            )
                    )
                }
            }

            val sakugaVfx = LocalSakugaVfx.current
            var homeBtnCenter by remember { mutableStateOf(Offset.Zero) }
            var newTabBtnCenter by remember { mutableStateOf(Offset.Zero) }
            var menuBtnCenter by remember { mutableStateOf(Offset.Zero) }

            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                GlassIconButton(
                    icon = Icons.Rounded.Home,
                    contentDescription = stringResource(R.string.cd_home),
                    onClick = {
                        sakugaVfx?.triggerBottomTapWave(homeBtnCenter)
                        onHome()
                    },
                    active = isHome,
                    testTagName = "nav_home_button",
                    modifier = Modifier.onGloballyPositioned { coords ->
                        homeBtnCenter = coords.boundsInRoot().center
                        val p = coords.positionInParent()
                        homeSlotBounds = p.x to coords.size.width.toFloat()
                    }
                )

                GlassIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.cd_new_tab),
                    onClick = {
                        sakugaVfx?.triggerBottomTapWave(newTabBtnCenter)
                        onNewTab()
                    },
                    testTagName = "nav_new_tab_button",
                    modifier = Modifier.onGloballyPositioned { coords ->
                        newTabBtnCenter = coords.boundsInRoot().center
                    }
                )

                // Clean Liquid Glass Tab Counter Pill Button with smooth vertical flip + bounce
                var tabsBtnCenter by remember { mutableStateOf(Offset.Zero) }
                val badgeScale = remember { Animatable(1f) }
                LaunchedEffect(tabCount) {
                    badgeScale.snapTo(1.24f)
                    badgeScale.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .testTag("nav_tabs_button")
                        .onGloballyPositioned { coords ->
                            tabsBtnCenter = coords.boundsInRoot().center
                            val p = coords.positionInParent()
                            tabsSlotBounds = p.x to coords.size.width.toFloat()
                        }
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = {
                            sakugaVfx?.triggerBottomTapWave(tabsBtnCenter)
                            onTabsClick()
                        })
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size((26f * badgeScale.value).dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                dockPrimary.copy(alpha = if (!isHome) 0.22f else 0.12f)
                            )
                            .border(
                                width = 1.25.dp,
                                color = if (!isHome) dockPrimary.copy(alpha = 0.85f)
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(8.dp)
                            )
                    ) {
                        AnimatedContent(
                            targetState = if (tabCount > 99) "99" else tabCount.toString(),
                            transitionSpec = {
                                (slideInVertically(tween(180)) { -it } + fadeIn(tween(160)))
                                    .togetherWith(slideOutVertically(tween(150)) { it } + fadeOut(tween(130)))
                            },
                            label = "dock_tab_count_flip"
                        ) { countLabel ->
                            Text(
                                text = countLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                GlassIconButton(
                    icon = Icons.Rounded.MoreHoriz,
                    contentDescription = stringResource(R.string.cd_menu),
                    onClick = {
                        sakugaVfx?.triggerBottomTapWave(menuBtnCenter)
                        onMenuClick()
                    },
                    testTagName = "nav_menu_button",
                    modifier = Modifier.onGloballyPositioned { coords ->
                        menuBtnCenter = coords.boundsInRoot().center
                    }
                )
            }
        }
    }
}

internal fun clampOrbFraction(value: Float): Float = value.coerceIn(0f, 1f)

/**
 * Zero-footprint iPhone AssistiveTouch-style floating Liquid Glass control when the Bottom Bar is hidden.
 * - Uses GPU-only graphicsLayer translation (zero relayout & zero lag while dragging).
 * - Can be dragged anywhere on screen and remembers its position across launches.
 * - Auto-morphs with bouncy iOS spring physics into a tiny translucent circular orb ("gola") after 3s idle.
 * - Tap the orb (or ↑ on the expanded pill) to bring back the Bottom Bar; long-press (or ⋯) for Menu.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DraggableFloatingGlassOrb(
    isIncognito: Boolean,
    initialXFraction: Float,
    initialYFraction: Float,
    onPositionSaved: (Float, Float) -> Unit,
    onRestoreBottomBar: () -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalNovaGlassColors.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var isIdle by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var interactionNonce by remember { mutableIntStateOf(0) }
    var xFraction by remember(initialXFraction) { mutableFloatStateOf(clampOrbFraction(initialXFraction)) }
    var yFraction by remember(initialYFraction) { mutableFloatStateOf(clampOrbFraction(initialYFraction)) }

    // Auto-morph smoothly into a tiny circular orb ("gola") after 3s without interaction
    LaunchedEffect(interactionNonce, isDragging) {
        if (isDragging) {
            isIdle = false
        } else {
            delay(3000L)
            isIdle = true
        }
    }

    val liquidSpring = spring<androidx.compose.ui.unit.Dp>(
        dampingRatio = 0.64f,
        stiffness = 380f
    )
    val orbWidth by animateDpAsState(
        targetValue = if (isIdle && !isDragging) 36.dp else 94.dp,
        animationSpec = liquidSpring,
        label = "floating_orb_width"
    )
    val orbHeight by animateDpAsState(
        targetValue = if (isIdle && !isDragging) 36.dp else 44.dp,
        animationSpec = liquidSpring,
        label = "floating_orb_height"
    )
    val orbAlpha by animateFloatAsState(
        targetValue = when {
            isDragging -> 1.0f
            isIdle -> 0.58f
            else -> 0.96f
        },
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "floating_orb_alpha"
    )
    val orbScale by animateFloatAsState(
        targetValue = if (isDragging) 1.12f else 1.0f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 420f),
        label = "floating_orb_scale"
    )

    val statusTopDp = WindowInsets.statusBars.union(WindowInsets.captionBar)
        .asPaddingValues()
        .calculateTopPadding()
    val edgeMarginPx = with(density) { 10.dp.toPx() }
    val safeTopPx = with(density) { (statusTopDp + 10.dp).toPx() }
    val safeBottomPx = with(density) { 12.dp.toPx() } +
        WindowInsets.navigationBars.getBottom(density).toFloat()

    val accentStart = if (isIncognito) IncognitoAccent else glass.accentStart
    val accentEnd = glass.accentEnd

    BoxWithConstraints(modifier = modifier) {
        val containerW = with(density) { maxWidth.toPx() }
        val containerH = with(density) { maxHeight.toPx() }
        val halfW = with(density) { orbWidth.toPx() / 2f }
        val halfH = with(density) { orbHeight.toPx() / 2f }

        val minCenterX = (edgeMarginPx + halfW).coerceAtMost(containerW / 2f)
        val maxCenterX = (containerW - edgeMarginPx - halfW).coerceAtLeast(minCenterX)
        val minCenterY = (safeTopPx + halfH).coerceAtMost(containerH / 2f)
        val maxCenterY = (containerH - safeBottomPx - halfH).coerceAtLeast(minCenterY)

        val spanX = (maxCenterX - minCenterX).coerceAtLeast(1f)
        val spanY = (maxCenterY - minCenterY).coerceAtLeast(1f)

        val latestMinX by androidx.compose.runtime.rememberUpdatedState(minCenterX)
        val latestMaxX by androidx.compose.runtime.rememberUpdatedState(maxCenterX)
        val latestMinY by androidx.compose.runtime.rememberUpdatedState(minCenterY)
        val latestMaxY by androidx.compose.runtime.rememberUpdatedState(maxCenterY)
        val latestSpanX by androidx.compose.runtime.rememberUpdatedState(spanX)
        val latestSpanY by androidx.compose.runtime.rememberUpdatedState(spanY)

        val centerX = minCenterX + spanX * xFraction
        val centerY = minCenterY + spanY * yFraction

        val pillShape = CircleShape
        val borderBrush = Brush.linearGradient(
            listOf(
                accentStart.copy(alpha = if (isIdle) 0.72f else 0.90f),
                if (glass.isDark) Color.White.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.98f),
                accentEnd.copy(alpha = if (isIdle) 0.60f else 0.80f)
            )
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = orbWidth, height = orbHeight)
                .graphicsLayer {
                    translationX = centerX - halfW
                    translationY = centerY - halfH
                    scaleX = orbScale
                    scaleY = orbScale
                    alpha = orbAlpha
                }
                .shadow(
                    elevation = if (isDragging) 10.dp else if (isIdle) 3.dp else 6.dp,
                    shape = pillShape,
                    ambientColor = accentStart.copy(alpha = if (glass.isDark) 0.34f else 0.20f),
                    spotColor = Color.Black.copy(alpha = if (glass.isDark) 0.42f else 0.16f)
                )
                .clip(pillShape)
                .background(
                    if (isIdle && !isDragging) {
                        glass.glassSurfaceStrong.copy(alpha = if (glass.isDark) 0.78f else 0.86f)
                    } else {
                        glass.glassSurfaceStrong
                    }
                )
                .drawWithCache {
                    val topRim = if (glass.isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.96f)
                    onDrawWithContent {
                        drawContent()
                        drawLine(
                            color = topRim,
                            start = Offset(x = size.width * 0.22f, y = 1.2f),
                            end = Offset(x = size.width * 0.78f, y = 1.2f),
                            strokeWidth = 1.4f
                        )
                    }
                }
                .border(
                    width = if (isDragging) 1.5.dp else 1.1.dp,
                    brush = borderBrush,
                    shape = pillShape
                )
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = {
                            isDragging = true
                            isIdle = false
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val nextCx = (latestMinX + latestSpanX * xFraction + dragAmount.x)
                                .coerceIn(latestMinX, latestMaxX)
                            val nextCy = (latestMinY + latestSpanY * yFraction + dragAmount.y)
                                .coerceIn(latestMinY, latestMaxY)
                            xFraction = clampOrbFraction((nextCx - latestMinX) / latestSpanX)
                            yFraction = clampOrbFraction((nextCy - latestMinY) / latestSpanY)
                        },
                        onDragEnd = {
                            isDragging = false
                            interactionNonce++
                            onPositionSaved(xFraction, yFraction)
                        },
                        onDragCancel = {
                            isDragging = false
                            interactionNonce++
                        }
                    )
                }
                .testTag("floating_quick_menu_handle")
        ) {
            if (isIdle && !isDragging) {
                // Idle sleek circular orb ("gola") — tap restores Bottom Bar immediately, long-press opens Menu
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .combinedClickable(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRestoreBottomBar()
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                interactionNonce++
                                isIdle = false
                                onOpenMenu()
                            }
                        )
                ) {
                    // Inner luminous droplet ring
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        accentStart.copy(alpha = 0.90f),
                                        accentEnd.copy(alpha = 0.45f)
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.65f),
                                shape = CircleShape
                            )
                    )
                }
            } else {
                // Expanded active pill: [↑ Restore Dock | ⋯ Menu]
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 4.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRestoreBottomBar()
                            }
                            .testTag("floating_orb_restore_dock")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Show Bottom Dock",
                            tint = accentStart,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(width = 1.dp, height = 18.dp)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                interactionNonce++
                                onOpenMenu()
                            }
                            .testTag("floating_orb_menu")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = stringResource(R.string.cd_menu),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

