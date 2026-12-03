package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.AdBlockRuleEntity
import com.example.engine.AdBlockStats
import com.example.engine.SecurityUtils
import com.example.engine.UrlResolver
import com.example.ui.components.GlassIconButton
import com.example.ui.components.GlassPillChip
import com.example.ui.components.LiquidEdgeBlurLazyRow
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.LiquidProgressBar
import com.example.ui.components.LocalSakugaVfx
import com.example.ui.components.sakugaSquashScale
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.LocalNovaGlassColors
import com.example.ui.theme.MintSecure
import com.example.viewmodel.VpnPublicIpState
import com.example.vpn.AUTO_COUNTRY_CODE
import com.example.vpn.NovaVpnService
import com.example.vpn.OnionVpnRuntimeState
import com.example.vpn.OnionVpnStatus
import com.example.vpn.VpnConnectionStatus
import com.example.vpn.VpnCountryNode
import com.example.vpn.VpnRuntimeState
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun AdBlockDashboardScreen(
    adBlockEnabled: Boolean,
    trackerBlockEnabled: Boolean,
    stats: AdBlockStats,
    rules: List<AdBlockRuleEntity>,
    currentSiteUrl: String,
    isCurrentSiteAllowlisted: Boolean,
    isIncognito: Boolean,
    onSetAdBlockEnabled: (Boolean) -> Unit,
    onSetTrackerBlockEnabled: (Boolean) -> Unit,
    onToggleCurrentSiteAllowlist: () -> Unit,
    onAddRule: (pattern: String, isAllowlist: Boolean) -> Unit,
    onToggleRule: (Long, Boolean) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onBack: () -> Unit
) {
    val glass = LocalNovaGlassColors.current
    val currentHost = remember(currentSiteUrl) {
        UrlResolver.extractHost(currentSiteUrl).removePrefix("www.")
    }
    var newRuleInput by remember { mutableStateOf("") }
    var newRuleIsAllowlist by remember { mutableStateOf(false) }

    GlassOverlayScaffold(
        title = "Privacy & Ad Shield",
        isIncognito = isIncognito,
        onBack = onBack
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Hero Shield Counter Card
            item {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    strong = true,
                    accentBorder = adBlockEnabled,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = if (adBlockEnabled) MintSecure else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = if (adBlockEnabled) "Nova Shield Active" else "Nova Shield Paused",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Intercepts known ad & tracker requests",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = adBlockEnabled,
                                onCheckedChange = onSetAdBlockEnabled,
                                modifier = Modifier.testTag("adblock_master_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            StatPillBox("Total Blocked", stats.totalBlocked.toString(), Modifier.weight(1f))
                            StatPillBox("Ads", stats.adsBlocked.toString(), Modifier.weight(1f))
                            StatPillBox("Trackers", stats.trackersBlocked.toString(), Modifier.weight(1f))
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Tracker Protection",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Block analytics scripts and cross-site pixels",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = trackerBlockEnabled,
                                onCheckedChange = onSetTrackerBlockEnabled,
                                modifier = Modifier.testTag("tracker_block_switch")
                            )
                        }
                    }
                }
            }

            // Current Website Allowlist Quick Toggle
            if (currentHost.isNotBlank()) {
                item {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentHost,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isCurrentSiteAllowlisted) "Shield paused on this site" else "Protected by Nova Shield",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = onToggleCurrentSiteAllowlist,
                                modifier = Modifier.testTag("toggle_current_site_allowlist")
                            ) {
                                Text(if (isCurrentSiteAllowlisted) "Enable Shield" else "Allowlist")
                            }
                        }
                    }
                }
            }

            // Add Custom Filter Rule / Allowlist Domain
            item {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Custom Filter & Allowlist Rules",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassPillChip(
                                label = "Block Rule",
                                active = !newRuleIsAllowlist,
                                onClick = { newRuleIsAllowlist = false }
                            )
                            GlassPillChip(
                                label = "Website Allowlist",
                                active = newRuleIsAllowlist,
                                onClick = { newRuleIsAllowlist = true }
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = newRuleInput,
                                onValueChange = { newRuleInput = it },
                                placeholder = {
                                    Text(if (newRuleIsAllowlist) "example.com" else "ads.domain.com or /banner/")
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_adblock_rule_input")
                            )
                            GlassIconButton(
                                icon = Icons.Rounded.Add,
                                contentDescription = "Add filter rule",
                                active = true,
                                onClick = {
                                    if (newRuleInput.isNotBlank()) {
                                        onAddRule(newRuleInput, newRuleIsAllowlist)
                                        newRuleInput = ""
                                    }
                                },
                                testTagName = "add_adblock_rule_button"
                            )
                        }
                    }
                }
            }

            // Active Custom Rules List
            if (rules.isNotEmpty()) {
                items(rules, key = { it.id }) { rule ->
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = tween(180),
                                fadeOutSpec = tween(160),
                                placementSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rule.pattern,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (rule.isAllowlist) "Allowlist" else "Custom Block",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (rule.isAllowlist) MintSecure else glass.accentStart
                                )
                            }
                            Switch(
                                checked = rule.enabled,
                                onCheckedChange = { onToggleRule(rule.id, it) }
                            )
                            GlassIconButton(
                                icon = Icons.Rounded.Delete,
                                contentDescription = stringResource(R.string.cd_delete),
                                onClick = { onDeleteRule(rule.id) },
                                iconSize = 18.dp
                            )
                        }
                    }
                }
            }

            // Recent Blocked Log
            if (stats.recentBlocked.isNotEmpty()) {
                item {
                    Text(
                        text = "Recent Blocked Requests",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                items(stats.recentBlocked.take(15)) { entry ->
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.host,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "On ${entry.pageHost}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = entry.reason,
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.accentStart
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatPillBox(label: String, value: String, modifier: Modifier = Modifier) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.animateContentSize()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 8.dp)
        ) {
            AnimatedContent(
                targetState = value,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(initialScale = 0.92f))
                        .togetherWith(fadeOut(tween(140)) + scaleOut(targetScale = 0.96f))
                },
                label = "stat_pill_$label"
            ) { v ->
                Text(
                    text = v,
                    style = MaterialTheme.typography.headlineMedium,
                    color = LocalNovaGlassColors.current.accentStart
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun VpnSettingsScreen(
    vpnState: VpnRuntimeState,
    onionVpnState: OnionVpnRuntimeState = OnionVpnRuntimeState(),
    savedDns: String,
    savedGateway: String,
    netShieldEnabled: Boolean = true,
    dohEnabled: Boolean = true,
    publicIpState: VpnPublicIpState = VpnPublicIpState(),
    isIncognito: Boolean,
    onSaveDns: (String) -> Unit,
    onSaveGateway: (String) -> Unit,
    onSetNetShield: (Boolean) -> Unit = {},
    onSetDohEnabled: (Boolean) -> Unit = {},
    onCheckPublicIp: () -> Unit = {},
    onStartVpn: () -> Unit,
    onStopVpn: () -> Unit,
    onConnectOnionVpn: () -> Unit = {},
    onDisconnectOnionVpn: () -> Unit = {},
    onSelectOnionCountry: (String) -> Unit = {},
    onRotateOnionCircuit: () -> Unit = {},
    onRefreshOnionCountries: () -> Unit = {},
    onSetWebRtcGuard: (Boolean) -> Unit = {},
    onSuppressNextBackgroundLock: () -> Unit = {},
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val glass = LocalNovaGlassColors.current
    val sakugaVfx = LocalSakugaVfx.current
    var dnsInput by remember(savedDns) { mutableStateOf(savedDns) }
    var gatewayInput by remember(savedGateway) { mutableStateOf(savedGateway) }
    var countrySearch by remember { mutableStateOf("") }
    var selectedRegion by remember { mutableStateOf("All") }
    var showDnsShieldAdvanced by remember { mutableStateOf(false) }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onStartVpn()
        } else {
            onShowMessage("Android VPN permission was denied.")
        }
    }

    val isOnionConnected = onionVpnState.status == OnionVpnStatus.CONNECTED
    val isOnionBusy = onionVpnState.isBusy
    val isDnsShieldConnected = vpnState.status == VpnConnectionStatus.CONNECTED_LOCAL_TUN

    var onionElapsedSec by remember { mutableLongStateOf(0L) }
    LaunchedEffect(onionVpnState.isConnected, onionVpnState.connectedSinceMs) {
        if (!onionVpnState.isConnected || onionVpnState.connectedSinceMs == null) {
            onionElapsedSec = 0L
        } else {
            while (true) {
                onionElapsedSec = ((System.currentTimeMillis() - onionVpnState.connectedSinceMs) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        }
    }

    var dnsElapsedSec by remember { mutableLongStateOf(0L) }
    LaunchedEffect(isDnsShieldConnected, vpnState.connectedSinceMs) {
        if (!isDnsShieldConnected || vpnState.connectedSinceMs == null) {
            dnsElapsedSec = 0L
        } else {
            while (true) {
                dnsElapsedSec = ((System.currentTimeMillis() - vpnState.connectedSinceMs) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        }
    }

    val onionStatusColor by animateColorAsState(
        targetValue = when (onionVpnState.status) {
            OnionVpnStatus.CONNECTED -> MintSecure
            OnionVpnStatus.BOOTSTRAPPING, OnionVpnStatus.SWITCHING_COUNTRY -> glass.accentStart
            OnionVpnStatus.ERROR -> CoralDanger
            OnionVpnStatus.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(260),
        label = "onion_status_color"
    )

    val haloTransition = rememberInfiniteTransition(label = "vpn_halo_pulse")
    val haloScale by haloTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = if (isOnionConnected || isOnionBusy) 1.14f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isOnionBusy) 750 else 1650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "vpn_halo_scale"
    )
    val haloAlpha by haloTransition.animateFloat(
        initialValue = if (isOnionConnected || isOnionBusy) 0.16f else 0.08f,
        targetValue = if (isOnionConnected || isOnionBusy) 0.42f else 0.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isOnionBusy) 750 else 1650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "vpn_halo_alpha"
    )

    val filteredCountries = remember(onionVpnState.exitCountries, countrySearch, selectedRegion) {
        val query = countrySearch.trim().lowercase(Locale.US)
        onionVpnState.exitCountries.filter { node ->
            val regionOk = selectedRegion == "All" || node.region.equals(selectedRegion, ignoreCase = true)
            val queryOk = query.isBlank() ||
                node.name.lowercase(Locale.US).contains(query) ||
                node.code.lowercase(Locale.US).contains(query) ||
                node.region.lowercase(Locale.US).contains(query)
            regionOk && queryOk
        }
    }

    val featuredCountryCodes = remember {
        listOf(AUTO_COUNTRY_CODE, "US", "NL", "DE", "GB", "FR", "CH", "CA", "JP", "SG", "IN")
    }
    val featuredCountries = remember(onionVpnState.exitCountries) {
        val byCode = onionVpnState.exitCountries.associateBy { it.code }
        featuredCountryCodes.mapNotNull { byCode[it] }
    }

    GlassOverlayScaffold(
        title = "Nova Multi-Country VPN",
        isIncognito = isIncognito,
        onBack = onBack
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. Hero Multi-Country Onion VPN Card (Animated Halo + Liquid Glass + 1-Tap Connect)
            item {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    strong = true,
                    accentBorder = isOnionConnected || isOnionBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(86.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(78.dp)
                                    .graphicsLayer {
                                        scaleX = haloScale
                                        scaleY = haloScale
                                    }
                                    .background(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                onionStatusColor.copy(alpha = haloAlpha),
                                                onionStatusColor.copy(alpha = 0f)
                                            )
                                        ),
                                        shape = CircleShape
                                    )
                            )
                            Surface(
                                shape = CircleShape,
                                color = onionStatusColor.copy(alpha = 0.16f),
                                modifier = Modifier.size(62.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    AnimatedContent(
                                        targetState = onionVpnState.selectedCountryFlag,
                                        transitionSpec = {
                                            (fadeIn(tween(220)) + scaleIn(initialScale = 0.85f))
                                                .togetherWith(fadeOut(tween(150)) + scaleOut(targetScale = 0.9f))
                                        },
                                        label = "hero_country_flag"
                                    ) { flag ->
                                        Text(
                                            text = flag,
                                            fontSize = 28.sp
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        AnimatedContent(
                            targetState = onionVpnState.status to onionVpnState.selectedCountryName,
                            transitionSpec = {
                                fadeIn(tween(220)).togetherWith(fadeOut(tween(160)))
                            },
                            label = "hero_vpn_status_title"
                        ) { (st, cName) ->
                            Text(
                                text = when (st) {
                                    OnionVpnStatus.DISCONNECTED -> "Ready · $cName"
                                    OnionVpnStatus.BOOTSTRAPPING -> "Connecting to $cName..."
                                    OnionVpnStatus.SWITCHING_COUNTRY -> "Switching to $cName..."
                                    OnionVpnStatus.CONNECTED -> "Protected · $cName"
                                    OnionVpnStatus.ERROR -> "Tunnel Notice"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = onionStatusColor
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "3-Hop Encrypted Onion Routing · Zero Accounts · Zero Logs",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.accentStart
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = onionVpnState.statusDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        AnimatedVisibility(
                            visible = isOnionBusy,
                            enter = fadeIn(tween(200)) + expandVertically(),
                            exit = fadeOut(tween(180)) + shrinkVertically()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                val animProgress by animateFloatAsState(
                                    targetValue = (onionVpnState.bootstrapPercent.coerceIn(5, 100)) / 100f,
                                    animationSpec = tween(320),
                                    label = "onion_bootstrap_progress"
                                )
                                LiquidProgressBar(progress = animProgress)
                            }
                        }

                        AnimatedVisibility(
                            visible = onionVpnState.isConnected,
                            enter = fadeIn(tween(220)) + expandVertically(),
                            exit = fadeOut(tween(180)) + shrinkVertically()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Spacer(modifier = Modifier.height(14.dp))
                                val mins = onionElapsedSec / 60L
                                val secs = onionElapsedSec % 60L
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    StatPillBox("Exit", onionVpnState.selectedCountryCode, Modifier.weight(1f))
                                    StatPillBox("Session", String.format(Locale.US, "%02d:%02d", mins, secs), Modifier.weight(1f))
                                    StatPillBox("Circuits", onionVpnState.circuitsBuiltCount.toString(), Modifier.weight(1f))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        var connectBtnCenter by remember { mutableStateOf(Offset.Zero) }
                        var connectBtnWidth by remember { mutableStateOf(0f) }
                        val connectInteraction = remember { MutableInteractionSource() }
                        val isConnectPressed by connectInteraction.collectIsPressedAsState()
                        val connectPressY by animateFloatAsState(
                            targetValue = if (isConnectPressed) 0.90f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "onion_connect_squash"
                        )
                        val (sqX, sqY) = sakugaSquashScale(connectPressY, wideFactor = 0.35f)

                        Button(
                            interactionSource = connectInteraction,
                            onClick = {
                                sakugaVfx?.triggerImpactBurst(connectBtnCenter, connectBtnWidth)
                                if (onionVpnState.isConnected || isOnionBusy) {
                                    onDisconnectOnionVpn()
                                } else {
                                    onConnectOnionVpn()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (onionVpnState.isConnected || isOnionBusy) CoralDanger else glass.accentStart
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .onGloballyPositioned {
                                    val b = it.boundsInRoot()
                                    connectBtnCenter = b.center
                                    connectBtnWidth = b.width
                                }
                                .graphicsLayer {
                                    scaleX = sqX
                                    scaleY = sqY
                                }
                                .testTag("onion_vpn_connect_button")
                        ) {
                            Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                when {
                                    onionVpnState.isConnected -> "Disconnect ${onionVpnState.selectedCountryName} VPN"
                                    isOnionBusy -> "Cancel Connecting"
                                    else -> "Connect ${onionVpnState.selectedCountryFlag} ${onionVpnState.selectedCountryName}"
                                }
                            )
                        }

                        if (isOnionConnected) {
                            Spacer(modifier = Modifier.height(10.dp))
                            var rotateCenter by remember { mutableStateOf(Offset.Zero) }
                            OutlinedButton(
                                onClick = {
                                    sakugaVfx?.triggerMicroSpark(rotateCenter)
                                    onRotateOnionCircuit()
                                },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { rotateCenter = it.boundsInRoot().center }
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("New IP / Rotate Exit Circuit")
                            }
                        }
                    }
                }
            }

            // 2. Quick Country Strip (USA & Popular Worldwide Countries - 1 Tap)
            item {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(vertical = 14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Text(
                                text = "Quick Switch (USA & Global)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${onionVpnState.exitCountries.size} Locations",
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.accentStart
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LiquidEdgeBlurLazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            edgeFadeWidth = 30.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(featuredCountries, key = { "quick_${it.code}" }) { node ->
                                GlassPillChip(
                                    label = "${node.flagEmoji} ${if (node.code == AUTO_COUNTRY_CODE) "Auto" else node.code}",
                                    active = onionVpnState.selectedCountryCode == node.code,
                                    onClick = { onSelectOnionCountry(node.code) }
                                )
                            }
                        }
                    }
                }
            }

            // 3. Live Exit IP Verification & WebRTC Leak Guard
            item {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = glass.accentStart,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Live Exit IP & Leak Guard", style = MaterialTheme.typography.titleMedium)
                            }
                            OutlinedButton(
                                onClick = onCheckPublicIp,
                                enabled = !publicIpState.isChecking,
                                shape = RoundedCornerShape(50)
                            ) {
                                if (publicIpState.isChecking) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (publicIpState.isChecking) "Checking..." else "Check IP")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        when {
                            publicIpState.ipAddress.isNotBlank() -> {
                                val meta = listOf(publicIpState.country, publicIpState.isp)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                Text(
                                    text = "Public IP: ${publicIpState.ipAddress}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MintSecure
                                )
                                if (meta.isNotBlank()) {
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            !publicIpState.errorMessage.isNullOrBlank() -> {
                                Text(
                                    text = publicIpState.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmberWarning
                                )
                            }
                            else -> {
                                Text(
                                    text = if (isOnionConnected) {
                                        "Tap Check IP to verify your real exit IP inside ${onionVpnState.selectedCountryName}."
                                    } else {
                                        "Tap Check IP to verify your external IP address and ISP/country."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = null,
                                    tint = if (onionVpnState.webrtcGuardEnabled) MintSecure else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("WebRTC IP Leak Guard", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "Blocks WebRTC STUN real-IP leaks & routes browsing + downloads through tunnel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            var webrtcSwitchCenter by remember { mutableStateOf(Offset.Zero) }
                            Switch(
                                checked = onionVpnState.webrtcGuardEnabled,
                                onCheckedChange = { enabled ->
                                    sakugaVfx?.triggerMicroSpark(webrtcSwitchCenter)
                                    onSetWebRtcGuard(enabled)
                                },
                                modifier = Modifier.onGloballyPositioned {
                                    webrtcSwitchCenter = it.boundsInRoot().center
                                }
                            )
                        }
                    }
                }
            }

            // 4. All Countries Server Directory (Search + Region Filter + Live Relay Refresh)
            item {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(vertical = 16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("All Server Countries", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Tap any country to connect directly inside Nova Browser",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = onRefreshOnionCountries,
                                enabled = !onionVpnState.isRefreshingCountries,
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                if (onionVpnState.isRefreshingCountries) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                                } else {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Sync", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = countrySearch,
                            onValueChange = { countrySearch = it },
                            label = { Text("Search country (USA, Germany, Japan...)") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (countrySearch.isNotEmpty()) {
                                    IconButton(onClick = { countrySearch = "" }) {
                                        Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        val regions = listOf("All", "Recommended", "Americas", "Europe", "Asia-Pacific", "Global")
                        LiquidEdgeBlurLazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            edgeFadeWidth = 28.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(regions, key = { "reg_$it" }) { region ->
                                GlassPillChip(
                                    label = region,
                                    active = selectedRegion == region,
                                    onClick = { selectedRegion = region }
                                )
                            }
                        }
                    }
                }
            }

            items(filteredCountries, key = { "country_${it.code}" }) { node ->
                CountryServerRow(
                    node = node,
                    isSelected = onionVpnState.selectedCountryCode == node.code,
                    isConnected = onionVpnState.isConnected && onionVpnState.selectedCountryCode == node.code,
                    isBusy = onionVpnState.isBusy && onionVpnState.selectedCountryCode == node.code,
                    onClick = { center ->
                        sakugaVfx?.triggerMicroSpark(center)
                        onSelectOnionCountry(node.code)
                    }
                )
            }

            // 5. System DNS Shield & Always-On VPN Settings (Collapsible, Preserves All Existing Controls)
            item {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    accentBorder = isDnsShieldConnected,
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showDnsShieldAdvanced = !showDnsShieldAdvanced }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VpnLock,
                                    contentDescription = null,
                                    tint = if (isDnsShieldConnected) MintSecure else glass.accentStart,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (isDnsShieldConnected) "System DNS Shield Active" else "System DNS Shield & Kill Switch",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Android VpnService DoH (TLS) + NetShield ad/tracker filter",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (showDnsShieldAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null
                            )
                        }

                        if (showDnsShieldAdvanced) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = vpnState.statusDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (isDnsShieldConnected) {
                                Spacer(modifier = Modifier.height(10.dp))
                                val dMins = dnsElapsedSec / 60L
                                val dSecs = dnsElapsedSec % 60L
                                Text(
                                    text = String.format(Locale.US, "DNS Shield Session %02d:%02d", dMins, dSecs),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MintSecure
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    StatPillBox("DNS Queries", vpnState.queriesForwarded.toString(), Modifier.weight(1f))
                                    StatPillBox("NetShield Blocked", vpnState.threatsBlocked.toString(), Modifier.weight(1f))
                                    StatPillBox("Protocol", if (vpnState.dohEnabled) "DoH TLS" else "UDP 53", Modifier.weight(1f))
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    if (isDnsShieldConnected) {
                                        onStopVpn()
                                    } else {
                                        val cleanDns = dnsInput.trim().ifBlank { "1.1.1.1" }
                                        if (!SecurityUtils.isValidIpAddress(cleanDns)) {
                                            onShowMessage("Enter a valid IPv4 or IPv6 DNS IP (e.g. 1.1.1.1).")
                                            return@Button
                                        }
                                        dnsInput = cleanDns
                                        onSaveDns(cleanDns)
                                        onSaveGateway(gatewayInput)
                                        val prepareIntent = NovaVpnService.prepareIntent(context)
                                        if (prepareIntent != null) {
                                            onSuppressNextBackgroundLock()
                                            vpnPermissionLauncher.launch(prepareIntent)
                                        } else {
                                            onStartVpn()
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDnsShieldConnected) CoralDanger else glass.accentStart
                                ),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("vpn_connect_button")
                            ) {
                                Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isDnsShieldConnected) "Disconnect System DNS Shield" else "Start System DNS Shield")
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("NetShield Ad & Tracker Blocker", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "Blocks ad/tracker domains at the DNS layer",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = netShieldEnabled,
                                    onCheckedChange = onSetNetShield
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Encrypted DNS-over-HTTPS (DoH)", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "Encrypts system DNS lookups via TLS 1.3",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = dohEnabled,
                                    onCheckedChange = onSetDohEnabled
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            val dnsPresets = listOf(
                                "1.1.1.1" to "Cloudflare",
                                "9.9.9.9" to "Quad9",
                                "8.8.8.8" to "Google",
                                "94.140.14.14" to "AdGuard"
                            )
                            LiquidEdgeBlurLazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(0.dp),
                                edgeFadeWidth = 24.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(dnsPresets, key = { it.first }) { (ip, label) ->
                                    GlassPillChip(
                                        label = label,
                                        active = dnsInput == ip,
                                        onClick = {
                                            dnsInput = ip
                                            onSaveDns(ip)
                                            if (isDnsShieldConnected) {
                                                onStartVpn()
                                            }
                                            onShowMessage("VPN DNS set to $label ($ip)")
                                        }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = dnsInput,
                                onValueChange = { dnsInput = it },
                                label = { Text("DNS IP Address") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        onSuppressNextBackgroundLock()
                                        context.startActivity(
                                            Intent(Settings.ACTION_VPN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }.onFailure {
                                        onShowMessage("System VPN settings unavailable on this device.")
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("open_system_vpn_settings")
                            ) {
                                Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Android System VPN Settings")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CountryServerRow(
    node: VpnCountryNode,
    isSelected: Boolean,
    isConnected: Boolean,
    isBusy: Boolean,
    onClick: (Offset) -> Unit
) {
    val glass = LocalNovaGlassColors.current
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "country_row_scale_${node.code}"
    )
    var center by remember { mutableStateOf(Offset.Zero) }

    LiquidGlassSurface(
        shape = RoundedCornerShape(18.dp),
        strong = isSelected,
        accentBorder = isConnected || isSelected,
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { center = it.boundsInRoot().center }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = { onClick(center) }
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Text(text = node.flagEmoji, fontSize = 24.sp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = node.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val relayDesc = if (node.activeExitCount > 0) {
                        "${node.region} · ${node.activeExitCount} exit relays"
                    } else {
                        node.region
                    }
                    Text(
                        text = relayDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            when {
                isBusy -> CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp)
                )
                isConnected -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Connected",
                        tint = MintSecure,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Active", style = MaterialTheme.typography.labelMedium, color = MintSecure)
                }
                isSelected -> Text(
                    text = "Selected",
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.accentStart
                )
                else -> Text(
                    text = "Connect",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
