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
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.SiteNotificationRuleEntity
import com.example.data.preferences.BackgroundAudioMode
import com.example.data.preferences.BrowserSettings
import com.example.data.preferences.PopupBlockMode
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
    onSetTextZoom: (Int) -> Unit,
    onSetAdBlock: (Boolean) -> Unit,
    onSetHttpsOnly: (Boolean) -> Unit,
    onSetCookies: (Boolean) -> Unit,
    onSetThirdPartyCookies: (Boolean) -> Unit,
    onSetJavaScript: (Boolean) -> Unit,
    onSetPopupBlocking: (Boolean) -> Unit,
    onSetPopupBlockMode: (PopupBlockMode) -> Unit = { mode -> onSetPopupBlocking(mode != PopupBlockMode.OFF) },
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
    var homepageInput by remember(settings.customHomepageUrl) { mutableStateOf(settings.customHomepageUrl) }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var showExtensionUrlDialog by remember { mutableStateOf(false) }
    var showCustomExtensionDialog by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var canInstallUnknownApps by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
            } else true
        )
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

    val glass = LocalNovaGlassColors.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val queryNorm = searchQuery.trim().lowercase()
    fun matches(vararg keywords: String): Boolean =
        queryNorm.isEmpty() || keywords.any { it.contains(queryNorm) }

    val primaryAccent = if (isIncognito) glass.accentStart else glass.accentEnd
    val secondaryAccent = if (isIncognito) glass.accentEnd else glass.accentStart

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

        // Seamless edge-to-edge scrolling — zero hard top/bottom divider cuts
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
            // Bold scrolling header (seamless, no cut bar)
            item(key = "settings_header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (isIncognito) "Private Settings" else "Settings",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.6).sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(start = 2.dp, bottom = 12.dp)
                    )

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

                    // 3-Card Quick Stat Strip (#2 Metallic Graphite / Brushed Silver)
                    val vpnConnected = vpnState.status == VpnConnectionStatus.CONNECTED_LOCAL_TUN
                    val vpnError = vpnState.status == VpnConnectionStatus.ERROR
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp)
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
                }
            }

            // 1. Appearance
            if (matches("appearance", "theme", "dark", "light", "system", "top bar", "bottom", "dock", "layout", "zoom", "text", "size", "homepage", "url")) item {
                SettingsSectionCard(
                    title = "Appearance",
                    icon = Icons.Rounded.Palette,
                    accent = primaryAccent
                ) {
                    Text(
                        text = "Appearance Theme",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            GlassPillChip(
                                label = mode.label,
                                active = settings.themeMode == mode,
                                onClick = { onUpdateTheme(mode) },
                                testTagName = "theme_${mode.name.lowercase()}"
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

                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsToggleRow(
                        title = "Top Floating Address Bar",
                        subtitle = "Show or hide the top search and URL bar independently",
                        checked = settings.showTopBar,
                        onCheckedChange = onSetShowTopBar,
                        switchTestTag = "settings_show_top_bar_switch"
                    )
                    SettingsToggleRow(
                        title = "Bottom Floating Dock",
                        subtitle = "Show or hide the bottom navigation dock independently (corner menu stays accessible)",
                        checked = settings.showBottomBar,
                        onCheckedChange = onSetShowBottomBar,
                        switchTestTag = "settings_show_bottom_bar_switch"
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsToggleRow(
                        title = "Dark Mode on All Websites",
                        subtitle = "Automatically darkens every website whenever System Dark Mode or Dark Theme is active",
                        checked = settings.autoDarkWebsites,
                        onCheckedChange = onSetAutoDarkWebsites
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Website Text Size", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${settings.textZoomPercent}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = LocalNovaGlassColors.current.accentStart
                        )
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

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = homepageInput,
                            onValueChange = { homepageInput = it },
                            label = { Text("Custom Homepage URL (blank = NOVA)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = { onUpdateCustomHomepage(homepageInput) }) {
                            Text("Save")
                        }
                    }
                }
            }

            // 2. Background Audio (YouTube & All Websites)
            if (matches("background", "audio", "sound", "youtube", "music", "media", "screen off")) item {
                SettingsSectionCard(
                    title = "Background Sound (YouTube & Sites)",
                    icon = Icons.Rounded.Headphones,
                    accent = primaryAccent
                ) {
                    Text(
                        text = "Keep audio playing when switching tabs or minimizing app",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        BackgroundAudioMode.entries.forEach { mode ->
                            GlassPillChip(
                                label = mode.label,
                                active = settings.backgroundAudioMode == mode,
                                onClick = { onSetBackgroundAudioMode(mode) },
                                testTagName = "bg_audio_${mode.name.lowercase()}"
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = when (settings.backgroundAudioMode) {
                            BackgroundAudioMode.ASK -> "Ask mode: prompts once when a site plays sound so you control background playback."
                            BackgroundAudioMode.ALWAYS -> "Always mode: YouTube, music & video sites stay playing in the background and with screen off."
                            BackgroundAudioMode.NEVER -> "Off: audio pauses whenever you leave the tab or minimize Nova."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalNovaGlassColors.current.accentStart
                    )
                    if (settings.backgroundAudioMode == BackgroundAudioMode.ASK) {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = onResetBackgroundAudioSites,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text("Reset Site Audio Choices")
                        }
                    }
                }
            }

            // 3. Extensions & Userscripts (.user.js)
            if (matches("extension", "userscript", "script", "addon", "add-on", "css", "js", "tampermonkey")) item {
                val enabledBuiltIns = settings.enabledBuiltInExtensions
                val userExtensions = settings.userExtensions
                SettingsSectionCard(
                    title = "Extensions & Userscripts",
                    icon = Icons.Rounded.Extension,
                    accent = secondaryAccent
                ) {
                    Text(
                        text = "Built-in Browser Extensions",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    BuiltInExtension.entries.forEach { ext ->
                        SettingsToggleRow(
                            title = ext.title,
                            subtitle = ext.subtitle,
                            checked = ext in enabledBuiltIns,
                            onCheckedChange = { checked -> onToggleBuiltInExtension(ext, checked) }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Custom Userscripts (.user.js) & JS/CSS Add-ons",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = {
                                onSuppressNextBackgroundLock()
                                userScriptFileLauncher.launch(arrayOf("*/*"))
                            },
                            shape = RoundedCornerShape(50)
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Import .user.js")
                        }
                        OutlinedButton(
                            onClick = { showExtensionUrlDialog = true },
                            shape = RoundedCornerShape(50)
                        ) {
                            Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("From URL")
                        }
                        Button(
                            onClick = { showCustomExtensionDialog = true },
                            shape = RoundedCornerShape(50)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New Script")
                        }
                    }

                    if (userExtensions.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        userExtensions.forEach { ext ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Code,
                                    contentDescription = null,
                                    tint = LocalNovaGlassColors.current.accentStart,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${ext.name} (v${ext.version})",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = ext.matchPatterns.joinToString(", "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = ext.enabled,
                                    onCheckedChange = { enabled -> onToggleUserExtension(ext.id, enabled) }
                                )
                                GlassIconButton(
                                    icon = Icons.Rounded.Delete,
                                    contentDescription = "Delete extension",
                                    onClick = { onDeleteUserExtension(ext.id) },
                                    iconSize = 18.dp
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No custom extensions installed yet. Import a Tampermonkey/GreasyFork .user.js script or create your own.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 4. Search Engine
            if (matches("search", "engine", "google", "bing", "duckduckgo", "brave", "yahoo")) item {
                SettingsSectionCard(
                    title = "Search Engine",
                    icon = Icons.Rounded.Search,
                    accent = secondaryAccent
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SearchEngine.entries.chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { engine ->
                                    GlassPillChip(
                                        label = engine.displayName,
                                        active = settings.searchEngine == engine,
                                        onClick = { onUpdateSearchEngine(engine) },
                                        testTagName = "search_engine_${engine.name.lowercase()}"
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Privacy & Security
            if (matches("privacy", "security", "https", "cookie", "javascript", "popup", "pop-up", "redirect", "fingerprint", "biometric", "pin", "vault", "incognito", "private")) item {
                SettingsSectionCard(
                    title = "Privacy & Security",
                    icon = Icons.Rounded.Security,
                    accent = primaryAccent
                ) {
                    SettingsToggleRow(
                        title = "HTTPS-Only Upgrade",
                        subtitle = "Automatically upgrade HTTP links to HTTPS",
                        checked = settings.httpsOnlyMode,
                        onCheckedChange = onSetHttpsOnly
                    )
                    SettingsToggleRow(
                        title = "Cookies",
                        subtitle = "Allow websites to store login sessions",
                        checked = settings.cookiesEnabled,
                        onCheckedChange = onSetCookies
                    )
                    SettingsToggleRow(
                        title = "Third-Party Cookies",
                        subtitle = "Disabled by default for stronger tracking protection",
                        checked = settings.thirdPartyCookiesEnabled,
                        onCheckedChange = onSetThirdPartyCookies
                    )
                    SettingsToggleRow(
                        title = "JavaScript",
                        subtitle = "Required by modern web apps like YouTube and Google",
                        checked = settings.javascriptEnabled,
                        onCheckedChange = onSetJavaScript
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Pop-ups & Auto Redirects",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = when (settings.popupBlockMode) {
                            PopupBlockMode.ASK -> "Ask before allowing unknown pop-ups"
                            PopupBlockMode.AUTO_BLOCK -> "Auto Block silently drops ad & spam pop-ups"
                            PopupBlockMode.OFF -> "Allow websites to open pop-up tabs"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PopupBlockMode.entries.forEach { mode ->
                            val label = when (mode) {
                                PopupBlockMode.ASK -> "Ask"
                                PopupBlockMode.AUTO_BLOCK -> "Auto Block"
                                PopupBlockMode.OFF -> "Off"
                            }
                            GlassPillChip(
                                label = label,
                                active = settings.popupBlockMode == mode,
                                onClick = {
                                    onSetPopupBlockMode(mode)
                                    onSetPopupBlocking(mode != PopupBlockMode.OFF)
                                }
                            )
                        }
                    }
                    if (settings.popupBlockMode == PopupBlockMode.AUTO_BLOCK) {
                        SettingsToggleRow(
                            title = "Show Blocked Pop-Up Alerts",
                            subtitle = "Show a quiet toast each time a pop-up is blocked",
                            checked = settings.showBlockedAlerts,
                            onCheckedChange = onSetShowBlockedAlerts
                        )
                    }
                    SettingsToggleRow(
                        title = "Fingerprint Unlock (Private Vault)",
                        subtitle = if (biometricAvailable) {
                            "Auto-lock Incognito on background & unlock with Fingerprint or PIN"
                        } else {
                            "Biometric hardware not enrolled on this device (uses PIN fallback)"
                        },
                        checked = settings.incognitoBiometricEnabled,
                        onCheckedChange = onSetIncognitoBiometric
                    )

                    val hasPinSet = settings.incognitoLockEnabled && settings.incognitoPinHash.isNotBlank()
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            if (hasPinSet) onRequestDisableIncognitoPin()
                            else showPinSetupDialog = true
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("incognito_pin_button")
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (hasPinSet) "Reset PIN" else "Set PIN",
                            maxLines = 1
                        )
                    }
                }
            }

            // 6. Ad Blocker, VPN & Downloads Links
            if (matches("shield", "ad", "tracker", "block", "vpn", "download", "apk", "unknown", "install")) item {
                SettingsSectionCard(
                    title = "Shield, VPN & Downloads",
                    icon = Icons.Rounded.Shield,
                    accent = secondaryAccent
                ) {
                    SettingsToggleRow(
                        title = "Nova Ad & Tracker Blocker",
                        subtitle = "Filter known ad networks and trackers",
                        checked = settings.adBlockEnabled,
                        onCheckedChange = onSetAdBlock
                    )
                    SettingsNavRow(
                        icon = Icons.Rounded.Shield,
                        title = "Ad Blocker & Custom Rules",
                        subtitle = "Manage allowlist, custom rules, and blocked logs",
                        onClick = onOpenAdBlockDashboard
                    )
                    SettingsNavRow(
                        icon = Icons.Rounded.VpnLock,
                        title = "VPN Settings",
                        subtitle = when (vpnState.status) {
                            VpnConnectionStatus.CONNECTED_LOCAL_TUN -> "Local TUN Active (${vpnState.dnsServer})"
                            VpnConnectionStatus.ERROR -> "Error — tap to review"
                            else -> "Disconnected · Configure Android VpnService"
                        },
                        onClick = onOpenVpnSettings
                    )
                    SettingsNavRow(
                        icon = Icons.Rounded.Download,
                        title = "Download Manager",
                        subtitle = "Manage active, paused, and completed files",
                        onClick = onOpenDownloads
                    )
                    SettingsNavRow(
                        icon = Icons.Rounded.InstallMobile,
                        title = "Install Unknown Apps (APK Sources)",
                        subtitle = if (canInstallUnknownApps) {
                            "Allowed · Direct APK installation enabled"
                        } else {
                            "Not allowed yet · Tap to enable in Android Settings"
                        },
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

            // 7. Website Permissions & Notifications
            if (matches("permission", "camera", "mic", "microphone", "location", "notification", "sound", "chime", "alert")) item {
                SettingsSectionCard(
                    title = "Website Permissions & Notifications",
                    icon = Icons.Rounded.Notifications,
                    accent = primaryAccent
                ) {
                    SettingsToggleRow(
                        title = "Camera Access Prompt",
                        subtitle = "Allow websites to request camera permission",
                        checked = settings.allowCameraSites,
                        onCheckedChange = onSetAllowCamera
                    )
                    SettingsToggleRow(
                        title = "Microphone Access Prompt",
                        subtitle = "Allow websites to request microphone permission",
                        checked = settings.allowMicSites,
                        onCheckedChange = onSetAllowMic
                    )
                    SettingsToggleRow(
                        title = "Location Access Prompt",
                        subtitle = "Allow websites to request approximate location",
                        checked = settings.allowLocationSites,
                        onCheckedChange = onSetAllowLocation
                    )
                    SettingsToggleRow(
                        title = "Browser & Site Notifications",
                        subtitle = "Allow enabled websites and download alerts with distinct chime sounds",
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

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Site Notification Chime Sound",
                        style = MaterialTheme.typography.labelLarge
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
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onTestNotificationSound(settings.siteNotificationSoundId) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Preview & Test Notification Sound")
                    }

                    if (siteNotificationRules.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Enabled / Configured Websites",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        siteNotificationRules.forEach { rule ->
                            val soundLabel = NovaNotificationSound.fromId(rule.soundId).label
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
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
                                    onCheckedChange = { onToggleSiteNotificationRule(rule.host, it) }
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

            // 8. Default Browser & About NOVA
            if (matches("default", "browser", "about", "version", "update", "github", "chromium", "engine", "nova")) item {
                SettingsSectionCard(
                    title = "Default Browser & About",
                    icon = Icons.Rounded.Info,
                    accent = secondaryAccent
                ) {
                    SettingsNavRow(
                        icon = Icons.Rounded.Language,
                        title = "Set as Default Browser",
                        subtitle = "Open Android Default Browser selector",
                        onClick = {
                            runCatching {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    val roleManager = context.getSystemService(RoleManager::class.java)
                                    if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_BROWSER) &&
                                        !roleManager.isRoleHeld(RoleManager.ROLE_BROWSER)
                                    ) {
                                        onSuppressNextBackgroundLock()
                                        defaultBrowserLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_BROWSER))
                                        return@SettingsNavRow
                                    }
                                }
                                onSuppressNextBackgroundLock()
                                context.startActivity(
                                    Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }.onFailure {
                                onShowMessage("Unable to open default browser settings on this device.")
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))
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
                            pkg.versionName ?: "1.0.17"
                        }.getOrDefault("1.0.17")
                    }
                    Text(
                        text = "Nova Browser v$installedVersion",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Engine: ${chromiumInfo.engineName}\nPackage: ${chromiumInfo.packageName}\nChromium WebView Version: ${chromiumInfo.versionName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalNovaGlassColors.current.accentStart,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = chromiumInfo.limitationsNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsNavRow(
                        icon = Icons.Rounded.SystemUpdate,
                        title = if (isCheckingForUpdates) "Checking GitHub Releases..." else "Check for App Updates",
                        subtitle = "Checks usae4544-art/Nova-browser releases for new builds",
                        onClick = onCheckForUpdates
                    )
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
        accent.copy(alpha = if (glass.isDark) 0.58f else 0.48f)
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
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accent: Color? = null,
    content: @Composable () -> Unit
) {
    val glass = LocalNovaGlassColors.current
    val resolvedAccent = accent ?: glass.accentStart
    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        accentBorder = false,
        elevation = if (glass.isDark) 0.dp else 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(resolvedAccent.copy(alpha = if (glass.isDark) 0.14f else 0.11f))
                        .border(
                            width = 0.85.dp,
                            color = resolvedAccent.copy(alpha = if (glass.isDark) 0.42f else 0.34f),
                            shape = RoundedCornerShape(11.dp)
                        )
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = resolvedAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            HorizontalDivider(
                thickness = 0.7.dp,
                color = glass.glassBorderTop.copy(alpha = 0.65f),
                modifier = Modifier.padding(vertical = 12.dp)
            )
            content()
        }
    }
}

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
            .padding(vertical = 6.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = if (glass.isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280),
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                uncheckedBorderColor = glass.glassBorderTop
            ),
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier
        )
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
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
            tint = LocalNovaGlassColors.current.accentStart,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
