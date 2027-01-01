package com.example.ui.screens

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.local.SiteNotificationRuleEntity
import com.example.data.preferences.BackgroundAudioMode
import com.example.data.preferences.BrowserSettings
import com.example.data.preferences.PopupBlockMode
import com.example.data.preferences.RedirectBlockMode
import com.example.data.preferences.SearchEngine
import com.example.engine.BuiltInExtension
import com.example.engine.ChromiumEngineInfo
import com.example.notifications.NovaNotificationSound
import com.example.ui.components.BrowserBarLayoutPreview
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassPillChip
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.NovaWallpaperBackground
import com.example.ui.components.consumeAllTouches
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.LocalNovaGlassColors
import com.example.vpn.VpnConnectionStatus
import com.example.vpn.VpnRuntimeState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: BrowserSettings,
    vpnState: VpnRuntimeState,
    chromiumInfo: ChromiumEngineInfo,
    isIncognito: Boolean,
    biometricAvailable: Boolean,
    siteNotificationRules: List<SiteNotificationRuleEntity>,
    onUpdateTheme: (AppThemeMode) -> Unit,
    onUpdateSearchEngine: (SearchEngine) -> Unit,
    onUpdateCustomHomepage: (String) -> Unit,
    onSetAutoDarkWebsites: (Boolean) -> Unit,
    onSetShowTopBar: (Boolean) -> Unit,
    onSetShowBottomBar: (Boolean) -> Unit,
    onSetAutoShowBarsOnScroll: (Boolean) -> Unit = {},
    onSetTextZoom: (Int) -> Unit,
    onSetAdBlock: (Boolean) -> Unit,
    onSetHttpsOnly: (Boolean) -> Unit,
    onSetCookies: (Boolean) -> Unit,
    onSetThirdPartyCookies: (Boolean) -> Unit,
    onSetDoNotTrack: (Boolean) -> Unit = {},
    onSetBlockImages: (Boolean) -> Unit = {},
    onSetKeepScreenOn: (Boolean) -> Unit = {},
    onSetClearDataOnExit: (Boolean) -> Unit = {},
    onClearCookiesOnly: () -> Unit = {},
    onClearAllBrowsingData: () -> Unit = {},
    onSetJavaScript: (Boolean) -> Unit,
    onSetPopupBlocking: (Boolean) -> Unit,
    onSetPopupBlockMode: (PopupBlockMode) -> Unit = { mode -> onSetPopupBlocking(mode != PopupBlockMode.OFF) },
    onSetRedirectBlockMode: (RedirectBlockMode) -> Unit = {},
    onResetSiteBlocks: () -> Unit = {},
    onSetShowBlockedAlerts: (Boolean) -> Unit = {},
    onSetAllowCamera: (Boolean) -> Unit,
    onSetAllowMic: (Boolean) -> Unit,
    onSetAllowLocation: (Boolean) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onSetSiteNotificationSound: (String) -> Unit,
    onToggleSiteNotificationRule: (host: String, allowed: Boolean) -> Unit,
    onDeleteSiteNotificationRule: (host: String) -> Unit,
    onTestNotificationSound: (String) -> Unit,
    onSetIncognitoBiometric: (Boolean) -> Unit,
    onSetupIncognitoPin: (String) -> Unit,
    onRequestDisableIncognitoPin: () -> Unit,
    onOpenAdBlockDashboard: () -> Unit,
    onOpenVpnSettings: () -> Unit,
    onOpenDownloads: () -> Unit,
    onSuppressNextBackgroundLock: () -> Unit = {},
    isCheckingForUpdates: Boolean = false,
    onCheckForUpdates: () -> Unit = {},
    onSetBackgroundAudioMode: (BackgroundAudioMode) -> Unit = {},
    onResetBackgroundAudioSites: () -> Unit = {},
    onToggleBuiltInExtension: (BuiltInExtension, Boolean) -> Unit = { _, _ -> },
    onInstallUserExtensionFromCode: (rawCode: String, fallbackName: String) -> Unit = { _, _ -> },
    onInstallUserExtensionFromUrl: (String) -> Unit = {},
    onSaveCustomUserExtension: (name: String, matchPattern: String, jsCode: String, cssCode: String, runAtStart: Boolean) -> Unit = { _, _, _, _, _ -> },
    onToggleUserExtension: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteUserExtension: (String) -> Unit = {},
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val glass = LocalNovaGlassColors.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var homepageInput by remember(settings.customHomepageUrl) { mutableStateOf(settings.customHomepageUrl) }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var showClearAllConfirmDialog by remember { mutableStateOf(false) }
    var showExtensionUrlDialog by remember { mutableStateOf(false) }
    var showCustomExtensionDialog by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showEngineDetails by remember { mutableStateOf(false) }

    // Clean accordion state: Appearance open first so the screen looks executive & uncluttered
    val expandedSections = remember {
        mutableStateMapOf(
            "appearance" to true,
            "audio" to false,
            "search" to false,
            "privacy" to false,
            "extensions" to false,
            "tools" to false,
            "permissions" to false
        )
    }

    var canInstallUnknownApps by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
            } else true
        )
    }

    val installedVersion = remember(context) {
        runCatching {
            val pkg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            pkg.versionName ?: "1.0.23"
        }.getOrDefault("1.0.23")
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                canInstallUnknownApps = runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onSetNotifications(granted)
        if (!granted) onShowMessage("Notification permission denied")
    }

    val defaultBrowserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        onShowMessage("Default browser settings updated")
    }

    val userScriptFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.onSuccess { code ->
                if (code.isBlank()) {
                    onShowMessage("Selected extension file is empty")
                } else {
                    val fileName = uri.lastPathSegment?.substringAfterLast('/')
                        ?.removeSuffix(".user.js")
                        ?.removeSuffix(".js")
                        ?.ifBlank { "Imported Script" } ?: "Imported Script"
                    onInstallUserExtensionFromCode(code, fileName)
                }
            }.onFailure {
                onShowMessage("Could not read selected .user.js file")
            }
        }
    }

    val queryNorm = searchQuery.trim().lowercase()
    fun matches(vararg keywords: String): Boolean =
        queryNorm.isEmpty() || keywords.any { it.contains(queryNorm) }

    fun isSectionOpen(key: String): Boolean =
        if (queryNorm.isNotEmpty()) true else (expandedSections[key] == true)

    fun toggleSection(key: String) {
        expandedSections[key] = !(expandedSections[key] == true)
    }

    val primaryAccent = if (isIncognito) glass.accentStart else glass.accentEnd
    val secondaryAccent = if (isIncognito) glass.accentEnd else glass.accentStart
    val vpnConnected = vpnState.status == VpnConnectionStatus.CONNECTED_LOCAL_TUN
    val vpnError = vpnState.status == VpnConnectionStatus.ERROR
    val hasPinSet = settings.incognitoLockEnabled && settings.incognitoPinHash.isNotBlank()

    BackHandler(onBack = {
        if (showSearchBar && searchQuery.isNotEmpty()) {
            searchQuery = ""
        } else if (showSearchBar) {
            showSearchBar = false
        } else {
            onBack()
        }
    })

    Box(modifier = Modifier.fillMaxSize()) {
        NovaWallpaperBackground(isIncognito = isIncognito)
        Box(modifier = Modifier.matchParentSize().consumeAllTouches())

        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = statusTop + 62.dp,
                bottom = navBottom + 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // ─── Header + Quick Stats + 1-Tap Tools Dock ───
            item(key = "settings_hero") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 2.dp, bottom = 12.dp)
                    ) {
                        Column {
                            Text(
                                text = if (isIncognito) "Private Settings" else "Settings",
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontSize = 31.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.7).sp
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = if (isIncognito) "Stealth vault controls" else "Customize look, privacy & engine",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(primaryAccent.copy(alpha = if (glass.isDark) 0.14f else 0.10f))
                                .border(0.85.dp, primaryAccent.copy(alpha = 0.42f), RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "v$installedVersion",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = primaryAccent
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showSearchBar,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(glass.glassSurface)
                                .border(0.9.dp, glass.glassBorderTop, RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 11.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = secondaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search settings...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(primaryAccent),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { searchQuery = "" }
                                )
                            }
                        }
                    }

                    // 3 Live Quick-Stat Bento Tiles
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        QuickStatCard(
                            icon = Icons.Rounded.Shield,
                            label = "Shield",
                            value = if (settings.adBlockEnabled) "ON" else "OFF",
                            accent = primaryAccent,
                            highlighted = settings.adBlockEnabled,
                            onClick = { onSetAdBlock(!settings.adBlockEnabled) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickStatCard(
                            icon = Icons.Rounded.VpnLock,
                            label = "VPN",
                            value = when {
                                vpnConnected -> "ON"
                                vpnError -> "ERR"
                                else -> "OFF"
                            },
                            accent = if (vpnError) CoralDanger else secondaryAccent,
                            highlighted = vpnConnected || vpnError,
                            onClick = onOpenVpnSettings,
                            modifier = Modifier.weight(1f)
                        )
                        QuickStatCard(
                            icon = Icons.Rounded.Search,
                            label = "${settings.textZoomPercent}%",
                            value = "Zoom",
                            accent = secondaryAccent,
                            highlighted = true,
                            onClick = {
                                val nextZoom = when {
                                    settings.textZoomPercent < 110 -> 125
                                    settings.textZoomPercent < 140 -> 150
                                    else -> 100
                                }
                                onSetTextZoom(nextZoom)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 1-Tap Tools Shortcut Strip
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        QuickToolPill(
                            icon = Icons.Rounded.Shield,
                            label = "Ad Rules",
                            accent = primaryAccent,
                            onClick = onOpenAdBlockDashboard,
                            modifier = Modifier.weight(1f)
                        )
                        QuickToolPill(
                            icon = Icons.Rounded.Download,
                            label = "Downloads",
                            accent = secondaryAccent,
                            onClick = onOpenDownloads,
                            modifier = Modifier.weight(1f)
                        )
                        QuickToolPill(
                            icon = Icons.Rounded.Lock,
                            label = if (hasPinSet) "Vault Lock" else "Set PIN",
                            accent = primaryAccent,
                            onClick = {
                                if (hasPinSet) onRequestDisableIncognitoPin()
                                else showPinSetupDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // ─── Section Group Label ───
            item(key = "grp_look") {
                GroupMicroLabel(if (isIncognito) "STEALTH DISPLAY" else "LOOK & EXPERIENCE")
            }

            // ─── 1. Appearance (Expanded by default with Visual Theme Thumbnails!) ───
            if (matches("appearance", "theme", "dark", "light", "system", "top bar", "bottom", "dock", "layout", "zoom", "text", "size", "homepage", "url")) {
                item(key = "sec_appearance") {
                    ExpandableSettingsCard(
                        title = "Appearance & Layout",
                        subtitle = "Theme, floating bars, zoom & homepage",
                        badgeText = settings.themeMode.label,
                        icon = Icons.Rounded.Palette,
                        accent = primaryAccent,
                        expanded = isSectionOpen("appearance"),
                        onToggle = { toggleSection("appearance") }
                    ) {
                        // Visual 3-Column Theme Thumbnail Cards
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AppThemeMode.entries.forEach { mode ->
                                ThemeThumbnailCard(
                                    mode = mode,
                                    selected = settings.themeMode == mode,
                                    accent = secondaryAccent,
                                    onClick = { onUpdateTheme(mode) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("theme_${mode.name.lowercase()}")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        BrowserBarLayoutPreview(
                            showTopBar = settings.showTopBar,
                            showBottomBar = settings.showBottomBar,
                            onSetShowTopBar = onSetShowTopBar,
                            onSetShowBottomBar = onSetShowBottomBar
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        InsetGroupBox {
                            SettingsToggleRow(
                                title = "Top Address Bar",
                                subtitle = "Show floating search & URL capsule",
                                checked = settings.showTopBar,
                                onCheckedChange = onSetShowTopBar,
                                switchTestTag = "settings_show_top_bar_switch"
                            )
                            InsetDivider()
                            SettingsToggleRow(
                                title = "Bottom Navigation Dock",
                                subtitle = "Quick thumb controls & floating orb",
                                checked = settings.showBottomBar,
                                onCheckedChange = onSetShowBottomBar,
                                switchTestTag = "settings_show_bottom_bar_switch"
                            )
                            InsetDivider()
                            SettingsToggleRow(
                                title = "Auto-Show/Hide Bars on Scroll",
                                subtitle = "Off keeps bars fixed even when scrolling up",
                                checked = settings.autoShowBarsOnScroll,
                                onCheckedChange = onSetAutoShowBarsOnScroll,
                                switchTestTag = "settings_auto_scroll_bars_switch"
                            )
                            InsetDivider()
                            SettingsToggleRow(
                                title = "Dark Mode on Websites",
                                subtitle = "Auto-darken pages in Dark theme",
                                checked = settings.autoDarkWebsites,
                                onCheckedChange = onSetAutoDarkWebsites
                            )
                            InsetDivider()
                            SettingsToggleRow(
                                title = "Keep Screen On",
                                subtitle = "Prevent screen sleep while reading or watching",
                                checked = settings.keepScreenOn,
                                onCheckedChange = onSetKeepScreenOn,
                                switchTestTag = "settings_keep_screen_on_switch"
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Website Text Size",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(primaryAccent.copy(alpha = 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "${settings.textZoomPercent}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = primaryAccent
                                )
                            }
                        }
                        Slider(
                            value = settings.textZoomPercent.toFloat(),
                            onValueChange = { onSetTextZoom((it / 5f).roundToInt() * 5) },
                            valueRange = 75f..200f,
                            steps = 24,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = primaryAccent,
                                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(0.85.dp, glass.glassBorderTop, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (homepageInput.isEmpty()) {
                                        Text(
                                            text = "Custom homepage URL (blank = NOVA)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = homepageInput,
                                        onValueChange = { homepageInput = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodySmall.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(primaryAccent),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            Button(
                                onClick = { onUpdateCustomHomepage(homepageInput) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp)
                            ) {
                                Text("Save", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            // ─── 2. Background Sound ───
            if (matches("background", "audio", "sound", "youtube", "music", "media", "screen off")) {
                item(key = "sec_audio") {
                    ExpandableSettingsCard(
                        title = "Background Sound",
                        subtitle = "YouTube & web audio when minimized",
                        badgeText = settings.backgroundAudioMode.label,
                        icon = Icons.Rounded.Headphones,
                        accent = primaryAccent,
                        expanded = isSectionOpen("audio"),
                        onToggle = { toggleSection("audio") }
                    ) {
                        SegmentedControlRow(
                            options = BackgroundAudioMode.entries.map { it to it.label },
                            selected = settings.backgroundAudioMode,
                            accent = primaryAccent,
                            testTagPrefix = "bg_audio_",
                            onSelect = onSetBackgroundAudioMode
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = when (settings.backgroundAudioMode) {
                                BackgroundAudioMode.ASK -> "Prompts once when a site plays sound so you stay in control."
                                BackgroundAudioMode.ALWAYS -> "YouTube, music & videos keep playing in background and screen off."
                                BackgroundAudioMode.NEVER -> "Audio pauses whenever you leave the tab or minimize Nova."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (settings.backgroundAudioMode == BackgroundAudioMode.ASK) {
                            Spacer(modifier = Modifier.height(10.dp))
                            TonalActionPill(
                                icon = Icons.Rounded.Delete,
                                label = "Reset Site Audio Choices",
                                accent = secondaryAccent,
                                onClick = onResetBackgroundAudioSites,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // ─── 3. Search Engine (2-Column Grid) ───
            if (matches("search", "engine", "google", "bing", "duckduckgo", "brave", "yahoo")) {
                item(key = "sec_search") {
                    ExpandableSettingsCard(
                        title = "Search Engine",
                        subtitle = "Default provider for address bar searches",
                        badgeText = settings.searchEngine.displayName,
                        icon = Icons.Rounded.Search,
                        accent = secondaryAccent,
                        expanded = isSectionOpen("search"),
                        onToggle = { toggleSection("search") }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SearchEngine.entries.chunked(2).forEach { pair ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    pair.forEach { engine ->
                                        EngineOptionTile(
                                            name = engine.displayName,
                                            selected = settings.searchEngine == engine,
                                            accent = secondaryAccent,
                                            onClick = { onUpdateSearchEngine(engine) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("search_engine_${engine.name.lowercase()}")
                                        )
                                    }
                                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // ─── Section Group Label ───
            item(key = "grp_sec") {
                GroupMicroLabel("PRIVACY & POWER")
            }

            // ─── 4. Privacy & Vault ───
            if (matches("privacy", "security", "https", "cookie", "dnt", "track", "gpc", "data saver", "image", "clear", "exit", "javascript", "popup", "pop-up", "redirect", "fingerprint", "biometric", "pin", "vault", "incognito", "private")) {
                item(key = "sec_privacy") {
                    ExpandableSettingsCard(
                        title = "Privacy & Private Vault",
                        subtitle = "HTTPS, cookies, pop-ups, fingerprint & PIN",
                        badgeText = if (hasPinSet) "Locked" else "Open",
                        icon = Icons.Rounded.Security,
                        accent = primaryAccent,
                        expanded = isSectionOpen("privacy"),
                        onToggle = { toggleSection("privacy") }
                    ) {
                        InsetGroupBox {
                            SettingsToggleRow(
                                title = "HTTPS-Only Upgrade",
                                subtitle = "Upgrade HTTP links to HTTPS automatically",
                                checked = settings.httpsOnlyMode,
                                onCheckedChange = onSetHttpsOnly
                            )
                            InsetDivider()
                            SettingsToggleRow(
                                title = "Cookies",
                                subtitle = "Allow sites to keep you signed in",
                                checked = settings.cookiesEnabled,
                                onCheckedChange = onSetCookies
                            )
                            InsetDivider()
                            SettingsToggleRow(
                                title = "Third-Party Cookies",
                                subtitle = "Off by default for stronger privacy",
                                checked = settings.thirdPartyCookiesEnabled,
                                onCheckedChange = onSetThirdPartyCookies
                            )
                            InsetDivider()
                            SettingsToggleRow(
                                title = "Do Not Track (DNT + GPC)",
                                subtitle = "Send privacy headers to websites",
                                checked = settings.doNotTrackEnabled,
                                onCheckedChange = onSetDoNotTrack,
                                switchTestTag = "settings_dnt_switch"
                            )
                            InsetDivider()
                            SettingsToggleRow(
                                title = "Data Saver (Hide Images)",
                                subtitle = "Turn Off so all photos & media load normally",
                                checked = settings.blockImagesEnabled,
                                onCheckedChange = onSetBlockImages,
                                switchTestTag = "settings_data_saver_switch"
                            )
                            InsetDivider()
                            SettingsToggleRow(
                                title = "Clear Data on Exit",
                                subtitle = "Auto-wipe history, cache & cookies on close",
                                checked = settings.clearDataOnExit,
                                onCheckedChange = onSetClearDataOnExit,
                                switchTestTag = "settings_clear_on_exit_switch"
                            )
                            InsetDivider()
                            SettingsToggleRow(
                                title = "JavaScript",
                                subtitle = "Needed by apps like YouTube & Google",
                                checked = settings.javascriptEnabled,
                                onCheckedChange = onSetJavaScript
                            )
                            InsetDivider()
                            SettingsToggleRow(
                                title = "Fingerprint Unlock (Vault)",
                                subtitle = if (biometricAvailable) {
                                    "Unlock Private tabs with Fingerprint or PIN"
                                } else {
                                    "No biometrics enrolled (uses PIN fallback)"
                                },
                                checked = settings.incognitoBiometricEnabled,
                                onCheckedChange = onSetIncognitoBiometric
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Pop-ups",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        SegmentedControlRow(
                            options = listOf(
                                PopupBlockMode.ASK to "Ask",
                                PopupBlockMode.AUTO_BLOCK to "Auto Block",
                                PopupBlockMode.OFF to "Off"
                            ),
                            selected = settings.popupBlockMode,
                            accent = secondaryAccent,
                            onSelect = { mode ->
                                onSetPopupBlockMode(mode)
                                onSetPopupBlocking(mode != PopupBlockMode.OFF)
                            }
                        )
                        if (settings.popupBlockMode == PopupBlockMode.AUTO_BLOCK) {
                            Spacer(modifier = Modifier.height(8.dp))
                            InsetGroupBox {
                                SettingsToggleRow(
                                    title = "Blocked Pop-Up Alerts",
                                    subtitle = "Quiet toast when a pop-up is stopped",
                                    checked = settings.showBlockedAlerts,
                                    onCheckedChange = onSetShowBlockedAlerts
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Site Redirects",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        SegmentedControlRow(
                            options = listOf(
                                RedirectBlockMode.ASK to "Ask",
                                RedirectBlockMode.ALWAYS_BLOCK to "Always",
                                RedirectBlockMode.OFF to "Off"
                            ),
                            selected = settings.redirectBlockMode,
                            accent = primaryAccent,
                            testTagPrefix = "redirect_mode_",
                            onSelect = onSetRedirectBlockMode
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = when (settings.redirectBlockMode) {
                                RedirectBlockMode.ASK -> "Asks before a site redirects you to another domain."
                                RedirectBlockMode.ALWAYS_BLOCK -> "Silently blocks cross-site redirects — zero popups."
                                RedirectBlockMode.OFF -> "Redirects open normally without asking."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        TonalActionPill(
                            icon = Icons.Rounded.Language,
                            label = "Allow Photos & Reset Site Blocks",
                            accent = primaryAccent,
                            onClick = onResetSiteBlocks,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_reset_site_blocks_button")
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TonalActionPill(
                                icon = Icons.Rounded.Cookie,
                                label = "Clear Cookies",
                                accent = secondaryAccent,
                                onClick = onClearCookiesOnly,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_clear_cookies_button")
                            )
                            TonalActionPill(
                                icon = Icons.Rounded.DeleteSweep,
                                label = "Clear All Data",
                                accent = CoralDanger,
                                onClick = { showClearAllConfirmDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_clear_all_data_button")
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        TonalActionPill(
                            icon = Icons.Rounded.Lock,
                            label = if (hasPinSet) "Reset Private Vault PIN" else "Set Private Vault PIN",
                            accent = primaryAccent,
                            onClick = {
                                if (hasPinSet) onRequestDisableIncognitoPin()
                                else showPinSetupDialog = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("incognito_pin_button")
                        )
                    }
                }
            }

            // ─── 5. Extensions & Userscripts ───
            if (matches("extension", "userscript", "script", "addon", "add-on", "css", "js", "tampermonkey")) {
                val enabledBuiltIns = settings.enabledBuiltInExtensions
                val userExtensions = settings.userExtensions
                val activeCount = enabledBuiltIns.size + userExtensions.count { it.enabled }
                item(key = "sec_extensions") {
                    ExpandableSettingsCard(
                        title = "Extensions & Userscripts",
                        subtitle = "Built-in add-ons & custom .user.js",
                        badgeText = "$activeCount active",
                        icon = Icons.Rounded.Extension,
                        accent = secondaryAccent,
                        expanded = isSectionOpen("extensions"),
                        onToggle = { toggleSection("extensions") }
                    ) {
                        InsetGroupBox {
                            BuiltInExtension.entries.forEachIndexed { idx, ext ->
                                if (idx > 0) InsetDivider()
                                SettingsToggleRow(
                                    title = ext.title,
                                    subtitle = ext.subtitle,
                                    checked = ext in enabledBuiltIns,
                                    onCheckedChange = { checked -> onToggleBuiltInExtension(ext, checked) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TonalActionPill(
                                icon = Icons.Rounded.FolderOpen,
                                label = "Import",
                                accent = secondaryAccent,
                                onClick = {
                                    onSuppressNextBackgroundLock()
                                    userScriptFileLauncher.launch(arrayOf("*/*"))
                                },
                                modifier = Modifier.weight(1f)
                            )
                            TonalActionPill(
                                icon = Icons.Rounded.Link,
                                label = "From URL",
                                accent = secondaryAccent,
                                onClick = { showExtensionUrlDialog = true },
                                modifier = Modifier.weight(1f)
                            )
                            TonalActionPill(
                                icon = Icons.Rounded.Add,
                                label = "New",
                                accent = primaryAccent,
                                filled = true,
                                onClick = { showCustomExtensionDialog = true },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (userExtensions.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            InsetGroupBox {
                                userExtensions.forEachIndexed { idx, ext ->
                                    if (idx > 0) InsetDivider()
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Code,
                                            contentDescription = null,
                                            tint = secondaryAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${ext.name} (v${ext.version})",
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = ext.matchPatterns.joinToString(", "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Switch(
                                            checked = ext.enabled,
                                            onCheckedChange = { enabled -> onToggleUserExtension(ext.id, enabled) },
                                            colors = novaSwitchColors(glass)
                                        )
                                        GlassIconButton(
                                            icon = Icons.Rounded.Delete,
                                            contentDescription = "Delete extension",
                                            onClick = { onDeleteUserExtension(ext.id) },
                                            iconSize = 18.dp
                                        )
                                    }
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Import a .user.js script or create your own JS/CSS add-on.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // ─── 6. Shield, VPN & Downloads ───
            if (matches("shield", "ad", "tracker", "block", "vpn", "download", "apk", "unknown", "install")) {
                item(key = "sec_tools") {
                    ExpandableSettingsCard(
                        title = "Shield, VPN & Downloads",
                        subtitle = "Ad rules, local TUN, files & APK sources",
                        badgeText = if (canInstallUnknownApps) "Ready" else "Setup",
                        icon = Icons.Rounded.Shield,
                        accent = secondaryAccent,
                        expanded = isSectionOpen("tools"),
                        onToggle = { toggleSection("tools") }
                    ) {
                        InsetGroupBox {
                            SettingsToggleRow(
                                title = "Nova Ad & Tracker Blocker",
                                subtitle = "Filter known ad networks & trackers",
                                checked = settings.adBlockEnabled,
                                onCheckedChange = onSetAdBlock
                            )
                            InsetDivider()
                            SettingsNavRow(
                                icon = Icons.Rounded.Shield,
                                title = "Ad Blocker & Custom Rules",
                                subtitle = "Allowlist, custom rules & blocked logs",
                                accent = primaryAccent,
                                onClick = onOpenAdBlockDashboard
                            )
                            InsetDivider()
                            SettingsNavRow(
                                icon = Icons.Rounded.VpnLock,
                                title = "VPN Settings",
                                subtitle = when (vpnState.status) {
                                    VpnConnectionStatus.CONNECTED_LOCAL_TUN -> "Local TUN active (${vpnState.dnsServer})"
                                    VpnConnectionStatus.ERROR -> "Error — tap to review"
                                    else -> "Disconnected · Configure VpnService"
                                },
                                accent = if (vpnError) CoralDanger else secondaryAccent,
                                onClick = onOpenVpnSettings
                            )
                            InsetDivider()
                            SettingsNavRow(
                                icon = Icons.Rounded.Download,
                                title = "Download Manager",
                                subtitle = "Active, paused & completed files",
                                accent = secondaryAccent,
                                onClick = onOpenDownloads
                            )
                            InsetDivider()
                            SettingsNavRow(
                                icon = Icons.Rounded.InstallMobile,
                                title = "Install Unknown Apps (APK)",
                                subtitle = if (canInstallUnknownApps) "Allowed · Direct installs enabled" else "Tap to allow in Android Settings",
                                accent = primaryAccent,
                                onClick = {
                                    runCatching {
                                        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            Intent(
                                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                                Uri.parse("package:${context.packageName}")
                                            )
                                        } else {
                                            Intent(Settings.ACTION_SECURITY_SETTINGS)
                                        }
                                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        onSuppressNextBackgroundLock()
                                        context.startActivity(intent)
                                    }.onFailure {
                                        onShowMessage("Unable to open Install Unknown Apps settings.")
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // ─── 7. Website Permissions & Notifications ───
            if (matches("permission", "camera", "mic", "microphone", "location", "notification", "sound", "chime", "alert")) {
                item(key = "sec_permissions") {
                    ExpandableSettingsCard(
                        title = "Permissions & Alerts",
                        subtitle = "Camera, mic, location & chimes",
                        badgeText = if (settings.notificationsEnabled) "Alerts ON" else "Muted",
                        icon = Icons.Rounded.Notifications,
                        accent = primaryAccent,
                        expanded = isSectionOpen("permissions"),
                        onToggle = { toggleSection("permissions") }
                    ) {
                        InsetGroupBox {
                            SettingsToggleRow(
                                title = "Camera Access",
                                subtitle = "Allow sites to request camera",
                                checked = settings.allowCameraSites,
                                onCheckedChange = onSetAllowCamera
                            )
                            InsetDivider()
                            SettingsToggleRow(
                                title = "Microphone Access",
                                subtitle = "Allow sites to request microphone",
                                checked = settings.allowMicSites,
                                onCheckedChange = onSetAllowMic
                            )
                            InsetDivider()
                            SettingsToggleRow(
                                title = "Location Access",
                                subtitle = "Allow sites to request location",
                                checked = settings.allowLocationSites,
                                onCheckedChange = onSetAllowLocation
                            )
                            InsetDivider()
                            SettingsToggleRow(
                                title = "Browser & Site Notifications",
                                subtitle = "Site pushes & download alerts",
                                checked = settings.notificationsEnabled,
                                onCheckedChange = { enable ->
                                    if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        onSuppressNextBackgroundLock()
                                        notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        onSetNotifications(enable)
                                    }
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Notification Chime Sound",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            NovaNotificationSound.entries.forEach { sound ->
                                GlassPillChip(
                                    label = sound.label,
                                    active = settings.siteNotificationSoundId == sound.id,
                                    onClick = { onSetSiteNotificationSound(sound.id) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        TonalActionPill(
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            label = "Preview Chime Sound",
                            accent = secondaryAccent,
                            onClick = { onTestNotificationSound(settings.siteNotificationSoundId) },
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (siteNotificationRules.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Site Rules",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            InsetGroupBox {
                                siteNotificationRules.forEachIndexed { idx, rule ->
                                    if (idx > 0) InsetDivider()
                                    val soundLabel = NovaNotificationSound.fromId(rule.soundId).label
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(text = rule.host, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                text = if (rule.allowed) "Allowed · $soundLabel" else "Blocked",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = rule.allowed,
                                            onCheckedChange = { onToggleSiteNotificationRule(rule.host, it) },
                                            colors = novaSwitchColors(glass)
                                        )
                                        GlassIconButton(
                                            icon = Icons.Rounded.Delete,
                                            contentDescription = "Remove rule",
                                            onClick = { onDeleteSiteNotificationRule(rule.host) },
                                            iconSize = 18.dp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ─── Hero About Nova Card (Always Visible & Flagship!) ───
            if (matches("default", "browser", "about", "version", "update", "github", "chromium", "engine", "nova")) {
                item(key = "sec_about") {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        elevation = if (glass.isDark) 0.dp else 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(if (glass.isDark) Color(0xFF0E1117) else Color(0xFFEEF2F6))
                                        .border(0.9.dp, glass.glassBorderTop, RoundedCornerShape(15.dp))
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_nova_icon_fg),
                                        contentDescription = stringResource(R.string.cd_nova_logo),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Nova Browser",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(secondaryAccent.copy(alpha = 0.14f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "v$installedVersion",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = secondaryAccent
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${chromiumInfo.engineName} · ${chromiumInfo.versionName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                TonalActionPill(
                                    icon = Icons.Rounded.Language,
                                    label = "Default App",
                                    accent = secondaryAccent,
                                    onClick = {
                                        runCatching {
                                            val launchedRole = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                                val roleManager = context.getSystemService(RoleManager::class.java)
                                                if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_BROWSER) &&
                                                    !roleManager.isRoleHeld(RoleManager.ROLE_BROWSER)
                                                ) {
                                                    onSuppressNextBackgroundLock()
                                                    defaultBrowserLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_BROWSER))
                                                    true
                                                } else false
                                            } else false
                                            if (!launchedRole) {
                                                onSuppressNextBackgroundLock()
                                                context.startActivity(
                                                    Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            }
                                        }.onFailure {
                                            onShowMessage("Unable to open default browser settings on this device.")
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                TonalActionPill(
                                    icon = Icons.Rounded.SystemUpdate,
                                    label = if (isCheckingForUpdates) "Checking..." else "Check Updates",
                                    accent = primaryAccent,
                                    filled = true,
                                    onClick = onCheckForUpdates,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showEngineDetails = !showEngineDetails }
                                    .padding(vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (showEngineDetails) "Hide engine details" else "Engine details & release info",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (showEngineDetails) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Package: ${chromiumInfo.packageName}\n${chromiumInfo.limitationsNote}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Whisper-soft top status-bar fade (zero harsh cut line!)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(statusTop + 26.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                            MaterialTheme.colorScheme.background.copy(alpha = 0.65f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Floating circular Back & Search buttons
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .shadow(
                        elevation = if (glass.isDark) 0.dp else 3.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.08f),
                        spotColor = Color.Black.copy(alpha = 0.10f)
                    )
                    .clip(CircleShape)
                    .background(glass.glassSurface)
                    .border(0.9.dp, glass.glassBorderTop, CircleShape)
                    .clickable(onClick = onBack)
                    .testTag("overlay_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .shadow(
                        elevation = if (glass.isDark) 0.dp else 3.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.08f),
                        spotColor = Color.Black.copy(alpha = 0.10f)
                    )
                    .clip(CircleShape)
                    .background(if (showSearchBar) glass.chipActiveBg else glass.glassSurface)
                    .border(
                        width = 0.9.dp,
                        color = if (showSearchBar) secondaryAccent.copy(alpha = 0.55f) else glass.glassBorderTop,
                        shape = CircleShape
                    )
                    .clickable {
                        showSearchBar = !showSearchBar
                        if (!showSearchBar) searchQuery = ""
                    }
            ) {
                Icon(
                    imageVector = if (showSearchBar) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = if (showSearchBar) "Close search" else "Search settings",
                    tint = if (showSearchBar) secondaryAccent else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }

    // ─── Dialogs (Preserved Intact) ───
    if (showClearAllConfirmDialog) {
        LiquidGlassModalDialog(onDismissRequest = { showClearAllConfirmDialog = false }) {
            Text("Clear All Browsing Data?", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "This wipes browsing history, cache, cookies, form data, site storage, and shield stats.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = { showClearAllConfirmDialog = false },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        showClearAllConfirmDialog = false
                        onClearAllBrowsingData()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoralDanger,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Clear All")
                }
            }
        }
    }

    if (showPinSetupDialog) {
        var pin by remember { mutableStateOf("") }
        var confirmPin by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }

        LiquidGlassModalDialog(onDismissRequest = { showPinSetupDialog = false }) {
            Text("Set Private Tab Password / PIN", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Stored using salted iterative SHA-256 hashing and never saved in plaintext.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { if (it.length <= 32) { pin = it; error = null } },
                label = { Text("Enter Password or PIN (min 4 chars)") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = confirmPin,
                onValueChange = { if (it.length <= 32) { confirmPin = it; error = null } },
                label = { Text("Confirm Password or PIN") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (error != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(error!!, color = CoralDanger, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = { showPinSetupDialog = false },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val trimmed = pin.trim()
                        when {
                            trimmed.length < 4 -> error = "Password / PIN must be at least 4 characters."
                            trimmed != confirmPin.trim() -> error = "Passwords / PINs do not match."
                            else -> {
                                onSetupIncognitoPin(trimmed)
                                showPinSetupDialog = false
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Enable Lock")
                }
            }
        }
    }

    if (showExtensionUrlDialog) {
        var scriptUrl by remember { mutableStateOf("") }
        LiquidGlassModalDialog(onDismissRequest = { showExtensionUrlDialog = false }) {
            Text("Install Userscript from URL", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Paste a direct .user.js or JavaScript extension link (e.g. GitHub Raw or GreasyFork).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = scriptUrl,
                onValueChange = { scriptUrl = it },
                label = { Text("https://.../script.user.js") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = { showExtensionUrlDialog = false }, modifier = Modifier.weight(1f)) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onInstallUserExtensionFromUrl(scriptUrl.trim())
                        showExtensionUrlDialog = false
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Install")
                }
            }
        }
    }

    if (showCustomExtensionDialog) {
        var extName by remember { mutableStateOf("") }
        var extMatch by remember { mutableStateOf("*://*/*") }
        var extJs by remember { mutableStateOf("") }
        var extCss by remember { mutableStateOf("") }
        var runAtStart by remember { mutableStateOf(false) }

        LiquidGlassModalDialog(onDismissRequest = { showCustomExtensionDialog = false }) {
            Text("Create Custom Extension", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = extName,
                onValueChange = { extName = it },
                label = { Text("Extension Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = extMatch,
                onValueChange = { extMatch = it },
                label = { Text("Match URLs (e.g. *://*/* or https://*.youtube.com/*)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = extJs,
                onValueChange = { extJs = it },
                label = { Text("JavaScript (supports ==UserScript== & GM_*)") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = extCss,
                onValueChange = { extCss = it },
                label = { Text("Optional CSS Rules") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
            SettingsToggleRow(
                title = "Run at document-start",
                subtitle = "Inject before page DOM finishes loading",
                checked = runAtStart,
                onCheckedChange = { runAtStart = it }
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = { showCustomExtensionDialog = false }, modifier = Modifier.weight(1f)) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onSaveCustomUserExtension(extName, extMatch, extJs, extCss, runAtStart)
                        showCustomExtensionDialog = false
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save")
                }
            }
        }
    }
}

// ─── Reusable Flagship Settings Components ───

@Composable
private fun GroupMicroLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp, top = 6.dp, bottom = 0.dp)
    )
}

@Composable
private fun QuickStatCard(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalNovaGlassColors.current
    val shape = RoundedCornerShape(16.dp)
    val borderColor = if (highlighted) {
        accent.copy(alpha = if (glass.isDark) 0.56f else 0.46f)
    } else {
        glass.glassBorderTop
    }
    Box(
        modifier = modifier
            .shadow(
                elevation = if (glass.isDark) 0.dp else 2.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.05f),
                spotColor = Color.Black.copy(alpha = 0.07f)
            )
            .clip(shape)
            .background(glass.glassSurface)
            .border(0.95.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (highlighted) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun QuickToolPill(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalNovaGlassColors.current
    val shape = RoundedCornerShape(13.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(shape)
            .background(glass.glassSurface)
            .border(0.85.dp, glass.glassBorderTop, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ExpandableSettingsCard(
    title: String,
    subtitle: String,
    badgeText: String,
    icon: ImageVector,
    accent: Color,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    val glass = LocalNovaGlassColors.current
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "settings_chevron"
    )
    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        accentBorder = false,
        elevation = if (glass.isDark) 0.dp else 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = if (glass.isDark) 0.14f else 0.11f))
                        .border(
                            width = 0.85.dp,
                            color = accent.copy(alpha = if (glass.isDark) 0.42f else 0.34f),
                            shape = RoundedCornerShape(12.dp)
                        )
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(0.7.dp, glass.glassBorderTop, RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (expanded) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(chevronRot)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                ) {
                    HorizontalDivider(
                        thickness = 0.7.dp,
                        color = glass.glassBorderTop.copy(alpha = 0.6f),
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    content()
                }
            }
        }
    }
}

@Composable
private fun ThemeThumbnailCard(
    mode: AppThemeMode,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalNovaGlassColors.current
    val outerShape = RoundedCornerShape(14.dp)
    val thumbShape = RoundedCornerShape(10.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(outerShape)
            .clickable(onClick = onClick)
            .background(
                if (selected) accent.copy(alpha = if (glass.isDark) 0.14f else 0.08f)
                else Color.Transparent
            )
            .border(
                width = if (selected) 1.5.dp else 0.8.dp,
                color = if (selected) accent else glass.glassBorderTop,
                shape = outerShape
            )
            .padding(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(thumbShape)
                .border(0.7.dp, glass.glassBorderTop.copy(alpha = 0.8f), thumbShape)
        ) {
            when (mode) {
                AppThemeMode.SYSTEM -> {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(Color(0xFF0E1014))
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(Color(0xFFF6F7FA))
                        )
                    }
                    MiniUiSkeleton(dark = false, modifier = Modifier.fillMaxSize().padding(7.dp), split = true)
                }
                AppThemeMode.DARK -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF0E1014))
                    ) {
                        MiniUiSkeleton(dark = true, modifier = Modifier.fillMaxSize().padding(7.dp))
                    }
                }
                AppThemeMode.LIGHT -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFF6F7FA))
                    ) {
                        MiniUiSkeleton(dark = false, modifier = Modifier.fillMaxSize().padding(7.dp))
                    }
                }
            }
            if (selected) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(accent)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = mode.label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun MiniUiSkeleton(dark: Boolean, modifier: Modifier = Modifier, split: Boolean = false) {
    val barColor = when {
        split -> Color(0xFF64748B).copy(alpha = 0.55f)
        dark -> Color(0xFF282E3A)
        else -> Color(0xFFDCE2EC)
    }
    val cardColor = when {
        split -> Color(0xFF94A3B8).copy(alpha = 0.35f)
        dark -> Color(0xFF1A1E26)
        else -> Color(0xFFFFFFFF)
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.55f)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(barColor)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(cardColor)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .height(12.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(cardColor)
        )
    }
}

@Composable
private fun InsetGroupBox(content: @Composable () -> Unit) {
    val glass = LocalNovaGlassColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (glass.isDark) Color(0xFF101319) else Color(0xFFF5F7FA)
            )
            .border(0.75.dp, glass.glassBorderTop.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        content()
    }
}

@Composable
private fun InsetDivider() {
    val glass = LocalNovaGlassColors.current
    HorizontalDivider(
        thickness = 0.65.dp,
        color = glass.glassBorderTop.copy(alpha = 0.55f)
    )
}

@Composable
private fun <T> SegmentedControlRow(
    options: List<Pair<T, String>>,
    selected: T,
    accent: Color,
    testTagPrefix: String? = null,
    onSelect: (T) -> Unit
) {
    val glass = LocalNovaGlassColors.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (glass.isDark) Color(0xFF0E1117) else Color(0xFFEAEEF4))
            .border(0.75.dp, glass.glassBorderTop, RoundedCornerShape(12.dp))
            .padding(3.dp)
    ) {
        options.forEach { (value, label) ->
            val isSel = value == selected
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (testTagPrefix != null) Modifier.testTag("$testTagPrefix${label.lowercase()}")
                        else Modifier
                    )
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isSel) glass.glassSurfaceStrong else Color.Transparent)
                    .border(
                        width = if (isSel) 0.85.dp else 0.dp,
                        color = if (isSel) accent.copy(alpha = 0.55f) else Color.Transparent,
                        shape = RoundedCornerShape(9.dp)
                    )
                    .clickable { onSelect(value) }
                    .padding(vertical = 8.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSel) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun EngineOptionTile(
    name: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalNovaGlassColors.current
    val shape = RoundedCornerShape(13.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) accent.copy(alpha = if (glass.isDark) 0.14f else 0.09f)
                else (if (glass.isDark) Color(0xFF101319) else Color(0xFFF5F7FA))
            )
            .border(
                width = if (selected) 1.2.dp else 0.75.dp,
                color = if (selected) accent else glass.glassBorderTop.copy(alpha = 0.8f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (selected) accent else MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Text(
                text = name.take(1).uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun TonalActionPill(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false
) {
    val glass = LocalNovaGlassColors.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(shape)
            .background(
                if (filled) MaterialTheme.colorScheme.primary
                else accent.copy(alpha = if (glass.isDark) 0.13f else 0.09f)
            )
            .border(
                width = 0.85.dp,
                color = if (filled) MaterialTheme.colorScheme.primary else accent.copy(alpha = 0.36f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (filled) MaterialTheme.colorScheme.onPrimary else accent,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (filled) MaterialTheme.colorScheme.onPrimary else accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun novaSwitchColors(glass: com.example.ui.theme.NovaGlassColors) = SwitchDefaults.colors(
    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
    checkedTrackColor = MaterialTheme.colorScheme.primary,
    uncheckedThumbColor = if (glass.isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280),
    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
    uncheckedBorderColor = glass.glassBorderTop
)

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String? = null
) {
    val glass = LocalNovaGlassColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = novaSwitchColors(glass),
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier
        )
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    accent: Color? = null
) {
    val resolvedTint = accent ?: LocalNovaGlassColors.current.accentStart
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = resolvedTint,
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp)
        )
    }
}
