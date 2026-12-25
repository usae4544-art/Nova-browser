package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ShortcutEntity
import com.example.data.preferences.SearchEngine
import com.example.engine.AdBlockStats
import com.example.engine.ChromiumEngineInfo
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.LocalSakugaVfx
import com.example.ui.components.NovaHomeAdController
import com.example.ui.components.NovaHomePartnerDiscoverCard
import com.example.ui.components.NovaHomeSponsoredBanner
import com.example.ui.components.rememberSakugaTypewriterTracker
import com.example.ui.components.sakugaSquashScale
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.IncognitoAccent
import com.example.ui.theme.LocalNovaGlassColors
import com.example.ui.theme.MintSecure
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.vpn.OnionVpnRuntimeState
import com.example.vpn.OnionVpnStatus
import com.example.vpn.VpnConnectionStatus
import com.example.vpn.VpnRuntimeState

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NovaHomeScreen(
    isIncognito: Boolean,
    searchEngine: SearchEngine,
    shortcuts: List<ShortcutEntity>,
    adBlockEnabled: Boolean,
    adBlockStats: AdBlockStats,
    vpnState: VpnRuntimeState,
    onionVpnState: OnionVpnRuntimeState = OnionVpnRuntimeState(),
    chromiumInfo: ChromiumEngineInfo,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    onNavigate: (String) -> Unit,
    onAddShortcut: (title: String, url: String) -> Unit,
    onDeleteShortcut: (Long) -> Unit,
    onOpenIncognitoTab: () -> Unit,
    onBurnIncognitoSession: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onOpenAdBlock: () -> Unit,
    onOpenVpn: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenReviews: () -> Unit = {},
    onOpenAccount: () -> Unit = {},
    homeAdController: NovaHomeAdController? = null,
    nativeAdController: NovaHomeAdController? = null,
    homeAdDismissed: Boolean = false,
    adsDisabledForever: Boolean = false,
    onDismissHomeAd: () -> Unit = {}
) {
    val glass = LocalNovaGlassColors.current
    val scrollState = rememberScrollState()
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val sakugaVfx = LocalSakugaVfx.current

    var homeQuery by remember { mutableStateOf(TextFieldValue("")) }
    var searchFocused by remember { mutableStateOf(false) }
    var showAddShortcutDialog by remember { mutableStateOf(false) }
    var shortcutToDelete by remember { mutableStateOf<ShortcutEntity?>(null) }

    val primaryAccent = if (isIncognito) IncognitoAccent else glass.accentEnd
    val secondaryAccent = if (isIncognito) glass.accentEnd else glass.accentStart

    fun submitHomeSearch() {
        val q = homeQuery.text.trim()
        if (q.isNotEmpty()) {
            keyboardController?.hide()
            focusManager.clearFocus()
            onNavigate(q)
            homeQuery = TextFieldValue("")
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(scrollState)
                .padding(
                    start = 18.dp,
                    end = 18.dp,
                    top = topContentPadding + 8.dp,
                    bottom = bottomContentPadding + 28.dp
                )
                .animateContentSize(
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
                )
        ) {
            // ─── 1. Minimal Top Utility Bar (Shield · Reviews · Account) ───
            var shieldPillCenter by remember { mutableStateOf(Offset.Zero) }
            var reviewsPillCenter by remember { mutableStateOf(Offset.Zero) }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .testTag("home_shield_pill")
                        .onGloballyPositioned { shieldPillCenter = it.boundsInRoot().center }
                        .shadow(
                            elevation = if (glass.isDark) 0.dp else 2.dp,
                            shape = RoundedCornerShape(50),
                            ambientColor = Color.Black.copy(alpha = 0.05f),
                            spotColor = Color.Black.copy(alpha = 0.07f)
                        )
                        .clip(RoundedCornerShape(50))
                        .background(glass.glassSurface)
                        .border(0.85.dp, glass.glassBorderTop, RoundedCornerShape(50))
                        .clickable {
                            sakugaVfx?.triggerChipAccent(shieldPillCenter)
                            onOpenAdBlock()
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    val shieldColor = when {
                        isIncognito -> IncognitoAccent
                        adBlockEnabled -> MintSecure
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(shieldColor)
                    )
                    Icon(
                        imageVector = if (isIncognito) Icons.Rounded.PrivacyTip else Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = shieldColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isIncognito) {
                            "Stealth · ${adBlockStats.totalBlocked}"
                        } else if (adBlockEnabled) {
                            "Shield · ${adBlockStats.totalBlocked}"
                        } else {
                            "Shield Off"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .testTag("home_reviews_pill")
                            .onGloballyPositioned { reviewsPillCenter = it.boundsInRoot().center }
                            .shadow(
                                elevation = if (glass.isDark) 0.dp else 2.dp,
                                shape = RoundedCornerShape(50),
                                ambientColor = Color.Black.copy(alpha = 0.05f),
                                spotColor = Color.Black.copy(alpha = 0.07f)
                            )
                            .clip(RoundedCornerShape(50))
                            .background(glass.glassSurface)
                            .border(0.85.dp, glass.glassBorderTop, RoundedCornerShape(50))
                            .clickable {
                                sakugaVfx?.triggerChipAccent(reviewsPillCenter)
                                onOpenReviews()
                            }
                            .padding(horizontal = 11.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = AmberWarning,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "4.9",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .shadow(
                                elevation = if (glass.isDark) 0.dp else 2.dp,
                                shape = CircleShape,
                                ambientColor = Color.Black.copy(alpha = 0.05f),
                                spotColor = Color.Black.copy(alpha = 0.07f)
                            )
                            .clip(CircleShape)
                            .background(glass.glassSurface)
                            .border(0.85.dp, glass.glassBorderTop, CircleShape)
                            .clickable(onClick = onOpenAccount)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = "Account",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(34.dp))

            // ─── 2. Flagship Calm Brand Mark (No cheap pulsing neon!) ───
            val emblemShape = RoundedCornerShape(22.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(72.dp)
                    .shadow(
                        elevation = if (glass.isDark) 14.dp else 10.dp,
                        shape = emblemShape,
                        ambientColor = Color.Black.copy(alpha = if (glass.isDark) 0.45f else 0.10f),
                        spotColor = Color.Black.copy(alpha = if (glass.isDark) 0.40f else 0.09f)
                    )
                    .clip(emblemShape)
                    .background(
                        Brush.verticalGradient(
                            if (isIncognito) listOf(Color(0xFF211A30), Color(0xFF120E1C))
                            else if (glass.isDark) listOf(Color(0xFF1B1F29), Color(0xFF101319))
                            else listOf(Color(0xFFFFFFFF), Color(0xFFEDF1F7))
                        )
                    )
                    .border(
                        width = 0.95.dp,
                        color = if (isIncognito) IncognitoAccent.copy(alpha = 0.55f) else glass.glassBorderTop,
                        shape = emblemShape
                    )
            ) {
                if (isIncognito) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = stringResource(R.string.cd_nova_logo),
                        tint = IncognitoAccent,
                        modifier = Modifier.size(34.dp)
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_nova_icon_fg),
                        contentDescription = stringResource(R.string.cd_nova_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = if (isIncognito) "PRIVATE VAULT" else "NOVA",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                letterSpacing = if (isIncognito) 3.sp else 7.sp,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (isIncognito) "Zero trace private browsing" else "Searching with ${searchEngine.displayName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            // ─── 3. Flagship Single Hero Search Capsule (Clean Icons!) ───
            val searchShape = RoundedCornerShape(28.dp)
            val searchBorderColor = if (searchFocused) {
                (if (isIncognito) IncognitoAccent else MaterialTheme.colorScheme.primary).copy(alpha = 0.72f)
            } else {
                glass.glassBorderTop
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .shadow(
                        elevation = if (glass.isDark) 0.dp else if (searchFocused) 6.dp else 3.dp,
                        shape = searchShape,
                        ambientColor = Color.Black.copy(alpha = 0.06f),
                        spotColor = Color.Black.copy(alpha = 0.08f)
                    )
                    .clip(searchShape)
                    .background(glass.glassSurface)
                    .border(
                        width = if (searchFocused) 1.35.dp else 0.95.dp,
                        color = searchBorderColor,
                        shape = searchShape
                    )
                    .padding(start = 10.dp, end = 8.dp)
            ) {
                // Crisp tinted circular search icon badge
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(secondaryAccent.copy(alpha = if (glass.isDark) 0.14f else 0.10f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = if (isIncognito) IncognitoAccent else secondaryAccent,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                val typewriter = rememberSakugaTypewriterTracker(homeQuery.text)

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (homeQuery.text.isEmpty()) {
                        Text(
                            text = if (isIncognito) "Private search or URL..." else "Search or enter URL...",
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = homeQuery,
                        onValueChange = { next ->
                            typewriter.onValueChange(previousText = homeQuery.text, next = next)
                            homeQuery = next
                        },
                        onTextLayout = { typewriter.onTextLayout(it) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { submitHomeSearch() },
                            onGo = { submitHomeSearch() },
                            onDone = { submitHomeSearch() }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { searchFocused = it.isFocused }
                            .onGloballyPositioned { typewriter.onPositioned(it) }
                            .testTag("home_search_input")
                    )
                }

                if (homeQuery.text.isNotEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable { homeQuery = TextFieldValue("") }
                            .testTag("home_search_clear")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_clear_search),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable { submitHomeSearch() }
                            .testTag("home_search_submit")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = stringResource(R.string.cd_search),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(onClick = onOpenQrScanner)
                            .testTag("home_qr_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = stringResource(R.string.cd_qr_scan),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // ─── 4. Incognito Stealth Protection Deck (Kept intact!) ───
            if (isIncognito) {
                Spacer(modifier = Modifier.height(18.dp))
                LiquidGlassSurface(
                    shape = RoundedCornerShape(20.dp),
                    strong = true,
                    accentBorder = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Private Stealth Protections",
                                style = MaterialTheme.typography.titleSmall,
                                color = IncognitoAccent
                            )
                            Text(
                                text = "ZERO TRACE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MintSecure
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            StealthBadgeCell(Icons.Rounded.History, "No History", Modifier.weight(1f))
                            StealthBadgeCell(Icons.Rounded.Cookie, "Cookie Wipe", Modifier.weight(1f))
                            StealthBadgeCell(Icons.Rounded.Shield, "Ad Shield", Modifier.weight(1f))
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        var burnBtnCenter by remember { mutableStateOf(Offset.Zero) }
                        var burnBtnWidth by remember { mutableStateOf(0f) }
                        Button(
                            onClick = {
                                sakugaVfx?.triggerImpactBurst(burnBtnCenter, burnBtnWidth)
                                onBurnIncognitoSession()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CoralDanger.copy(alpha = 0.88f),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .onGloballyPositioned {
                                    val b = it.boundsInRoot()
                                    burnBtnCenter = b.center
                                    burnBtnWidth = b.width
                                }
                                .testTag("burn_incognito_button")
                        ) {
                            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Burn Private Session & Wipe Data")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            // ─── 5. Clean Symmetric 4-Column Quick Tools (Zero Side Clipping!) ───
            val vpnChipActive = onionVpnState.isConnected ||
                vpnState.status == VpnConnectionStatus.CONNECTED_LOCAL_TUN
            val vpnChipLabel = when {
                onionVpnState.status == OnionVpnStatus.CONNECTED ->
                    "${onionVpnState.selectedCountryFlag} ${onionVpnState.selectedCountryCode}"
                onionVpnState.isBusy -> "Connecting"
                vpnState.status == VpnConnectionStatus.CONNECTED_LOCAL_TUN -> "VPN On"
                else -> "VPN"
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                QuickToolCard(
                    icon = Icons.Rounded.PrivacyTip,
                    label = "Incognito",
                    accent = IncognitoAccent,
                    active = isIncognito,
                    onClick = onOpenIncognitoTab,
                    testTagName = "chip_incognito",
                    modifier = Modifier.weight(1f)
                )
                QuickToolCard(
                    icon = Icons.Rounded.VpnLock,
                    label = vpnChipLabel,
                    accent = secondaryAccent,
                    active = vpnChipActive,
                    onClick = onOpenVpn,
                    testTagName = "chip_vpn",
                    modifier = Modifier.weight(1f)
                )
                QuickToolCard(
                    icon = Icons.Rounded.Shield,
                    label = "Ad Shield",
                    accent = MintSecure,
                    active = adBlockEnabled,
                    onClick = onOpenAdBlock,
                    testTagName = "chip_adblock",
                    modifier = Modifier.weight(1f)
                )
                QuickToolCard(
                    icon = Icons.Rounded.Download,
                    label = "Downloads",
                    accent = primaryAccent,
                    active = false,
                    onClick = onOpenDownloads,
                    testTagName = "chip_downloads",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                QuickToolCard(
                    icon = Icons.Rounded.Bookmarks,
                    label = "Bookmarks",
                    accent = primaryAccent,
                    active = false,
                    onClick = onOpenBookmarks,
                    testTagName = "chip_bookmarks",
                    modifier = Modifier.weight(1f)
                )
                QuickToolCard(
                    icon = Icons.Rounded.History,
                    label = "History",
                    accent = secondaryAccent,
                    active = false,
                    onClick = onOpenHistory,
                    testTagName = "chip_history",
                    modifier = Modifier.weight(1f)
                )
                QuickToolCard(
                    icon = Icons.Rounded.EditNote,
                    label = "Notes",
                    accent = primaryAccent,
                    active = false,
                    onClick = onOpenNotes,
                    testTagName = "chip_notes",
                    modifier = Modifier.weight(1f)
                )
                QuickToolCard(
                    icon = Icons.Rounded.QrCodeScanner,
                    label = "Scan QR",
                    accent = secondaryAccent,
                    active = false,
                    onClick = onOpenQrScanner,
                    testTagName = "chip_qr",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(26.dp))

            // ─── 6. Quick Launch Shortcuts Card ───
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp)
            ) {
                Text(
                    text = "Quick Launch",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(glass.glassSurface)
                        .border(0.8.dp, glass.glassBorderTop, RoundedCornerShape(50))
                        .clickable { showAddShortcutDialog = true }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = secondaryAccent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Add",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val columns = when {
                    maxWidth >= 560.dp -> 5
                    maxWidth >= 340.dp -> 4
                    else -> 3
                }
                val totalItems = shortcuts.size + 1
                val rows = (totalItems + columns - 1) / columns

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    for (r in 0 until rows) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            for (c in 0 until columns) {
                                val index = r * columns + c
                                if (index < shortcuts.size) {
                                    val item = shortcuts[index]
                                    ShortcutCleanTile(
                                        shortcut = item,
                                        onClick = { onNavigate(item.url) },
                                        onLongClick = { shortcutToDelete = item },
                                        modifier = Modifier.weight(1f)
                                    )
                                } else if (index == shortcuts.size) {
                                    AddShortcutCleanTile(
                                        onClick = { showAddShortcutDialog = true },
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            if (!isIncognito && !adsDisabledForever && homeAdController != null) {
                Spacer(modifier = Modifier.height(18.dp))
                NovaHomeSponsoredBanner(
                    controller = homeAdController,
                    isIncognito = false,
                    isDismissed = homeAdDismissed,
                    adsDisabledForever = false,
                    onDismiss = onDismissHomeAd,
                    onAdClick = onNavigate
                )
            }
            if (!isIncognito && !adsDisabledForever && nativeAdController != null) {
                Spacer(modifier = Modifier.height(12.dp))
                NovaHomePartnerDiscoverCard(
                    nativeController = nativeAdController,
                    isIncognito = false,
                    isDismissed = homeAdDismissed,
                    adsDisabledForever = false,
                    onDismiss = onDismissHomeAd,
                    onAdClick = onNavigate
                )
            }
        }
    }

    if (showAddShortcutDialog) {
        var titleInput by remember { mutableStateOf("") }
        var urlInput by remember { mutableStateOf("") }
        LiquidGlassModalDialog(onDismissRequest = { showAddShortcutDialog = false }) {
            Text("Add Website Shortcut", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = titleInput,
                onValueChange = { titleInput = it },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                label = { Text("Website URL (e.g. wikipedia.org)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = { showAddShortcutDialog = false },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        if (urlInput.isNotBlank()) {
                            onAddShortcut(titleInput, urlInput)
                            showAddShortcutDialog = false
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Add")
                }
            }
        }
    }

    shortcutToDelete?.let { item ->
        LiquidGlassModalDialog(onDismissRequest = { shortcutToDelete = null }) {
            Text("Remove Shortcut", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Remove ${item.title} from your NOVA homepage?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = { shortcutToDelete = null },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onDeleteShortcut(item.id)
                        shortcutToDelete = null
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Remove")
                }
            }
        }
    }
}

@Composable
private fun QuickToolCard(
    icon: ImageVector,
    label: String,
    accent: Color,
    active: Boolean,
    onClick: () -> Unit,
    testTagName: String,
    modifier: Modifier = Modifier
) {
    val glass = LocalNovaGlassColors.current
    val haptic = LocalHapticFeedback.current
    val sakugaVfx = LocalSakugaVfx.current
    var center by remember { mutableStateOf(Offset.Zero) }
    val shape = RoundedCornerShape(15.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .testTag(testTagName)
            .onGloballyPositioned { center = it.boundsInRoot().center }
            .shadow(
                elevation = if (glass.isDark) 0.dp else 2.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.04f),
                spotColor = Color.Black.copy(alpha = 0.06f)
            )
            .clip(shape)
            .background(
                if (active) accent.copy(alpha = if (glass.isDark) 0.14f else 0.10f)
                else glass.glassSurface
            )
            .border(
                width = if (active) 1.dp else 0.8.dp,
                color = if (active) accent.copy(alpha = 0.55f) else glass.glassBorderTop,
                shape = shape
            )
            .clickable {
                sakugaVfx?.triggerChipAccent(center)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(vertical = 10.dp, horizontal = 4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = if (glass.isDark) 0.14f else 0.11f))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun StealthBadgeCell(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    LiquidGlassSurface(
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = IncognitoAccent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShortcutCleanTile(
    shortcut: ShortcutEntity,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalNovaGlassColors.current
    val accent = remember(shortcut.accentHex) {
        runCatching { Color(android.graphics.Color.parseColor(shortcut.accentHex)) }
            .getOrDefault(Color(0xFF38BDF8))
    }
    val initial = shortcut.title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "W"
    val haptic = LocalHapticFeedback.current
    val sakugaVfx = LocalSakugaVfx.current
    var tileCenter by remember { mutableStateOf(Offset.Zero) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.89f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "shortcut_scale"
    )
    val (tileSqX, tileSqY) = sakugaSquashScale(scale, wideFactor = 0.45f)
    val tileShape = RoundedCornerShape(16.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .testTag("shortcut_${shortcut.title.lowercase()}")
            .onGloballyPositioned { tileCenter = it.boundsInRoot().center }
            .graphicsLayer {
                scaleX = tileSqX
                scaleY = tileSqY
            }
            .clip(tileShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    sakugaVfx?.triggerMicroSpark(tileCenter)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .padding(vertical = 4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .shadow(
                    elevation = if (glass.isDark) 0.dp else 2.dp,
                    shape = tileShape,
                    ambientColor = Color.Black.copy(alpha = 0.05f),
                    spotColor = Color.Black.copy(alpha = 0.07f)
                )
                .clip(tileShape)
                .background(glass.glassSurface)
                .border(0.9.dp, glass.glassBorderTop, tileShape)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (glass.isDark) 0.18f else 0.13f))
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    ),
                    color = accent
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = shortcut.title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun AddShortcutCleanTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalNovaGlassColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "add_shortcut_scale"
    )
    val tileShape = RoundedCornerShape(16.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .testTag("shortcut_add_button")
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(tileShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .padding(vertical = 4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .clip(tileShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(0.85.dp, glass.glassBorderTop, tileShape)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Add shortcut",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Add",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
