package com.example.ui.screens

import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import com.example.R
import com.example.engine.PageSecurityState
import com.example.engine.UrlResolver
import com.example.ui.components.GlassIconButton
import com.example.ui.components.IphoneLiquidGlassPill
import com.example.ui.components.LiquidGlassSegmentedTabs
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.LiquidSegmentTab
import com.example.ui.components.LocalSakugaVfx
import com.example.ui.components.NovaWallpaperBackground
import com.example.ui.components.consumeAllTouches
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.IncognitoAccent
import com.example.ui.theme.LocalNovaGlassColors
import com.example.ui.theme.MintSecure
import com.example.viewmodel.BrowserTab
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private sealed interface TabGridEntry {
    val key: String

    data class SingleTab(val tab: BrowserTab) : TabGridEntry {
        override val key: String = "single_${tab.id}"
    }

    data class TabGroupStack(
        val groupId: String,
        val groupName: String,
        val tabs: List<BrowserTab>
    ) : TabGridEntry {
        override val key: String = "group_$groupId"
    }
}

private fun buildTabGridEntries(tabs: List<BrowserTab>): List<TabGridEntry> {
    val result = mutableListOf<TabGridEntry>()
    val seenGroupIds = mutableSetOf<String>()
    val groupedById = tabs.filter { !it.groupId.isNullOrBlank() }.groupBy { it.groupId!! }
    for (tab in tabs) {
        val gId = tab.groupId
        if (gId.isNullOrBlank()) {
            result.add(TabGridEntry.SingleTab(tab))
        } else if (seenGroupIds.add(gId)) {
            val members = groupedById[gId].orEmpty()
            val name = members.firstOrNull { !it.groupName.isNullOrBlank() }?.groupName ?: "Group"
            result.add(TabGridEntry.TabGroupStack(groupId = gId, groupName = name, tabs = members))
        }
    }
    return result
}

@Composable
fun TabSwitcherScreen(
    tabs: List<BrowserTab>,
    activeTabId: String,
    incognitoLockEnabled: Boolean,
    incognitoUnlocked: Boolean,
    incognitoPinChallengeOpen: Boolean = false,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: (isIncognito: Boolean) -> Unit,
    onCloseAll: (incognitoOnly: Boolean) -> Unit,
    onRequestUnlockIncognito: () -> Unit,
    onSwitchToNormalSection: () -> Unit = {},
    onDismiss: () -> Unit,
    tabPreviews: Map<String, Bitmap> = emptyMap(),
    onAddTabToGroup: (tabId: String, groupId: String?, groupName: String) -> Unit = { _, _, _ -> },
    onRemoveTabFromGroup: (tabId: String) -> Unit = {},
    onUngroupTabGroup: (groupId: String) -> Unit = {},
    onCloseTabGroup: (groupId: String) -> Unit = {},
    onNewTabInGroup: (groupId: String, groupName: String, isIncognito: Boolean) -> Unit = { _, _, _ -> }
) {
    val activeTab = tabs.firstOrNull { it.id == activeTabId }
    var showIncognitoSection by remember(activeTab?.isIncognito, incognitoUnlocked) {
        mutableStateOf(activeTab?.isIncognito == true && incognitoUnlocked)
    }
    var pendingPrivateSwitch by remember { mutableStateOf(false) }
    var openGroupId by remember { mutableStateOf<String?>(null) }
    var groupDialogTab by remember { mutableStateOf<BrowserTab?>(null) }

    BackHandler {
        when {
            groupDialogTab != null -> groupDialogTab = null
            openGroupId != null -> openGroupId = null
            else -> onDismiss()
        }
    }

    LaunchedEffect(incognitoUnlocked, incognitoPinChallengeOpen) {
        if (incognitoUnlocked && pendingPrivateSwitch) {
            showIncognitoSection = true
            pendingPrivateSwitch = false
        } else if (!incognitoPinChallengeOpen && !incognitoUnlocked) {
            pendingPrivateSwitch = false
        }
    }

    val normalTabs = remember(tabs) { tabs.filter { !it.isIncognito } }
    val incognitoTabs = remember(tabs) { tabs.filter { it.isIncognito } }
    val displayedTabs = if (showIncognitoSection && incognitoUnlocked) incognitoTabs else normalTabs

    val openGroupTabs = remember(displayedTabs, openGroupId) {
        val gId = openGroupId
        if (gId == null) emptyList() else displayedTabs.filter { it.groupId == gId }
    }
    val openGroupName = remember(openGroupTabs) {
        openGroupTabs.firstOrNull { !it.groupName.isNullOrBlank() }?.groupName ?: "Group"
    }

    LaunchedEffect(openGroupId, openGroupTabs.size, showIncognitoSection) {
        if (openGroupId != null && openGroupTabs.isEmpty()) {
            openGroupId = null
        }
    }

    val glass = LocalNovaGlassColors.current
    val sakugaVfx = LocalSakugaVfx.current
    var closeAllBtnCenter by remember { mutableStateOf(Offset.Zero) }

    val availableGroupsInSection = remember(displayedTabs) {
        displayedTabs
            .filter { !it.groupId.isNullOrBlank() }
            .groupBy { it.groupId!! }
            .map { (id, list) ->
                id to (list.firstOrNull { !it.groupName.isNullOrBlank() }?.groupName ?: "Group")
            }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NovaWallpaperBackground(isIncognito = showIncognitoSection)
        Box(modifier = Modifier.matchParentSize().consumeAllTouches())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top bar switches cleanly between Overview segmented tabs and Expanded Group header
            AnimatedContent(
                targetState = openGroupId,
                transitionSpec = {
                    (fadeIn(tween(180)) + slideInHorizontally(tween(200)) { if (targetState != null) it / 4 else -it / 4 })
                        .togetherWith(fadeOut(tween(140)))
                },
                label = "tab_switcher_header"
            ) { expandedGid ->
                if (expandedGid != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        GlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to all tabs",
                            onClick = { openGroupId = null },
                            testTagName = "tab_group_back_button"
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                (if (showIncognitoSection) IncognitoAccent else glass.accentStart).copy(alpha = 0.28f),
                                                (if (showIncognitoSection) Color(0xFFEC4899) else glass.accentEnd).copy(alpha = 0.20f)
                                            )
                                        )
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Layers,
                                    contentDescription = null,
                                    tint = if (showIncognitoSection) IncognitoAccent else glass.accentStart,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = openGroupName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${openGroupTabs.size} tab${if (openGroupTabs.size == 1) "" else "s"} in stack",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        GlassIconButton(
                            icon = Icons.Rounded.DeleteSweep,
                            contentDescription = "Close all tabs in stack",
                            tint = CoralDanger,
                            onClick = {
                                onCloseTabGroup(expandedGid)
                                openGroupId = null
                            },
                            testTagName = "tab_group_close_all_button"
                        )
                        GlassIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            onClick = onDismiss,
                            testTagName = "tab_switcher_close"
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        LiquidGlassSegmentedTabs(
                            tabs = listOf(
                                LiquidSegmentTab("NORMAL", "Tabs (${normalTabs.size})", Icons.Rounded.Language, "tab_filter_normal"),
                                LiquidSegmentTab("PRIVATE", "Private (${incognitoTabs.size})", Icons.Rounded.PrivacyTip, "tab_filter_incognito")
                            ),
                            selectedId = if (showIncognitoSection) "PRIVATE" else "NORMAL",
                            onSelect = { selected ->
                                openGroupId = null
                                if (selected == "NORMAL") {
                                    showIncognitoSection = false
                                    pendingPrivateSwitch = false
                                    onSwitchToNormalSection()
                                } else {
                                    if (!incognitoUnlocked) {
                                        pendingPrivateSwitch = true
                                        onRequestUnlockIncognito()
                                    } else {
                                        showIncognitoSection = true
                                    }
                                }
                            },
                            accentGlow = showIncognitoSection,
                            modifier = Modifier.weight(1f)
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (displayedTabs.isNotEmpty() && (!showIncognitoSection || incognitoUnlocked)) {
                                GlassIconButton(
                                    icon = if (showIncognitoSection) Icons.Rounded.LocalFireDepartment else Icons.Rounded.DeleteSweep,
                                    contentDescription = if (showIncognitoSection) "Burn all private tabs" else "Close all tabs in group",
                                    tint = if (showIncognitoSection) CoralDanger else null,
                                    onClick = {
                                        if (showIncognitoSection) {
                                            sakugaVfx?.triggerImpactBurst(closeAllBtnCenter)
                                        }
                                        onCloseAll(showIncognitoSection)
                                    },
                                    modifier = Modifier.onGloballyPositioned { closeAllBtnCenter = it.boundsInRoot().center },
                                    testTagName = "close_all_tabs_button"
                                )
                            }
                            GlassIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_close),
                                onClick = onDismiss,
                                testTagName = "tab_switcher_close"
                            )
                        }
                    }
                }
            }

            if (displayedTabs.isNotEmpty() && openGroupId == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "Swipe to close · Tap folder to stack tabs",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val stackCount = remember(displayedTabs) {
                        displayedTabs.mapNotNull { it.groupId?.takeIf(String::isNotBlank) }.distinct().size
                    }
                    if (stackCount > 0) {
                        Text(
                            text = "$stackCount stack${if (stackCount == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (showIncognitoSection) IncognitoAccent else glass.accentStart
                        )
                    }
                }
            }

            // Tab Grid / Group View with directional spring transitions
            AnimatedContent(
                targetState = Triple(showIncognitoSection, openGroupId, incognitoUnlocked),
                transitionSpec = {
                    val enteringGroup = targetState.second != null && initialState.second == null
                    val leavingGroup = targetState.second == null && initialState.second != null
                    val dir = when {
                        enteringGroup -> 1
                        leavingGroup -> -1
                        targetState.first != initialState.first -> if (targetState.first) 1 else -1
                        else -> 1
                    }
                    (slideInHorizontally(
                        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                    ) { dir * it / 3 } +
                        fadeIn(tween(210)) +
                        scaleIn(initialScale = 0.96f, animationSpec = tween(220)))
                        .togetherWith(
                            slideOutHorizontally(tween(190)) { -dir * it / 3 } +
                                fadeOut(tween(160)) +
                                scaleOut(targetScale = 0.96f, animationSpec = tween(180))
                        )
                },
                label = "tab_section_switch",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { (isPrivateTabView, expandedGid, isUnlocked) ->
                val sectionTabs = if (isPrivateTabView) incognitoTabs else normalTabs
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val columns = if (maxWidth >= 600.dp) 3 else 2

                    if (isPrivateTabView && !isUnlocked) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            LiquidGlassSurface(
                                strong = true,
                                accentBorder = true,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = IncognitoAccent,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Private Vault Locked",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = if (incognitoLockEnabled) {
                                            "Enter your Nova Password / PIN to view private tabs."
                                        } else {
                                            "Set a Private Password / PIN to protect private tabs."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Button(onClick = onRequestUnlockIncognito) {
                                        Text(if (incognitoLockEnabled) "Unlock Vault" else "Set Password / PIN")
                                    }
                                }
                            }
                        }
                    } else if (sectionTabs.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = if (isPrivateTabView) Icons.Rounded.PrivacyTip else Icons.Rounded.Language,
                                    contentDescription = null,
                                    tint = if (isPrivateTabView) IncognitoAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(52.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (isPrivateTabView) "No Stealth Tabs Open" else "No Tabs Open",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(
                                    onClick = { onNewTab(isPrivateTabView) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isPrivateTabView) IncognitoAccent else glass.accentStart
                                    ),
                                    modifier = Modifier.testTag("empty_new_tab_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isPrivateTabView) "Open Stealth Tab" else "Open New Tab")
                                }
                            }
                        }
                    } else if (expandedGid != null) {
                        val groupMembers = sectionTabs.filter { it.groupId == expandedGid }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(groupMembers, key = { it.id }) { tab ->
                                AnimatedTabPreviewCard(
                                    tab = tab,
                                    previewBitmap = tabPreviews[tab.id],
                                    isActive = tab.id == activeTabId,
                                    onSelect = { onSelectTab(tab.id) },
                                    onClose = { onCloseTab(tab.id) },
                                    onManageGroup = { groupDialogTab = tab },
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = tween(220),
                                        fadeOutSpec = tween(180),
                                        placementSpec = spring(
                                            dampingRatio = Spring.DampingRatioLowBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                )
                            }
                        }
                    } else {
                        val entries = remember(sectionTabs) { buildTabGridEntries(sectionTabs) }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(entries, key = { it.key }) { entry ->
                                when (entry) {
                                    is TabGridEntry.SingleTab -> {
                                        AnimatedTabPreviewCard(
                                            tab = entry.tab,
                                            previewBitmap = tabPreviews[entry.tab.id],
                                            isActive = entry.tab.id == activeTabId,
                                            onSelect = { onSelectTab(entry.tab.id) },
                                            onClose = { onCloseTab(entry.tab.id) },
                                            onManageGroup = { groupDialogTab = entry.tab },
                                            modifier = Modifier.animateItem(
                                                fadeInSpec = tween(220),
                                                fadeOutSpec = tween(180),
                                                placementSpec = spring(
                                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            )
                                        )
                                    }
                                    is TabGridEntry.TabGroupStack -> {
                                        TabGroupStackCard(
                                            groupName = entry.groupName,
                                            tabs = entry.tabs,
                                            previews = tabPreviews,
                                            hasActiveTab = entry.tabs.any { it.id == activeTabId },
                                            isIncognito = isPrivateTabView,
                                            onExpand = { openGroupId = entry.groupId },
                                            onCloseStack = { onCloseTabGroup(entry.groupId) },
                                            modifier = Modifier.animateItem(
                                                fadeInSpec = tween(220),
                                                fadeOutSpec = tween(180),
                                                placementSpec = spring(
                                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Floating iPhone Liquid Glass Action Bar
            IphoneLiquidGlassPill(
                accentGlow = showIncognitoSection,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                if (openGroupId != null) {
                    val activeGid = openGroupId!!
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Button(
                            onClick = { onNewTabInGroup(activeGid, openGroupName, showIncognitoSection) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (showIncognitoSection) IncognitoAccent else glass.accentStart,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1.2f)
                                .height(46.dp)
                                .testTag("add_tab_in_group_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add to Stack", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                onUngroupTabGroup(activeGid)
                                openGroupId = null
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(0.9f)
                                .height(46.dp)
                                .testTag("ungroup_stack_button")
                        ) {
                            Text("Ungroup", maxLines = 1, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Button(
                            onClick = { onNewTab(false) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = glass.accentStart,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("new_tab_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New Tab", maxLines = 1)
                        }

                        Button(
                            onClick = { onNewTab(true) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = IncognitoAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .testTag("new_incognito_tab_button")
                        ) {
                            Icon(Icons.Rounded.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Stealth", maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    // Group Picker / Create Stack Dialog
    val targetTab = groupDialogTab
    if (targetTab != null) {
        TabGroupPickerDialog(
            tab = targetTab,
            existingGroups = availableGroupsInSection,
            isIncognito = targetTab.isIncognito,
            onAssignToGroup = { gId, gName ->
                onAddTabToGroup(targetTab.id, gId, gName)
                groupDialogTab = null
            },
            onRemoveFromGroup = {
                onRemoveTabFromGroup(targetTab.id)
                groupDialogTab = null
            },
            onDismiss = { groupDialogTab = null }
        )
    }
}

@Composable
private fun TabGroupStackCard(
    groupName: String,
    tabs: List<BrowserTab>,
    previews: Map<String, Bitmap>,
    hasActiveTab: Boolean,
    isIncognito: Boolean,
    onExpand: () -> Unit,
    onCloseStack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalNovaGlassColors.current
    val primaryAccent = if (isIncognito) IncognitoAccent else glass.accentStart
    val secondaryAccent = if (isIncognito) Color(0xFFEC4899) else glass.accentEnd

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(206.dp)
    ) {
        // Layered fanned back card #2
        if (tabs.size >= 3) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 10.dp, end = 4.dp, bottom = 10.dp)
                    .graphicsLayer {
                        rotationZ = 3.2f
                        translationY = 2f
                        alpha = 0.55f
                    }
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(primaryAccent.copy(alpha = 0.25f), secondaryAccent.copy(alpha = 0.22f))
                        )
                    )
                    .border(
                        width = 0.9.dp,
                        color = secondaryAccent.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(22.dp)
                    )
            )
        }
        // Layered fanned back card #1
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 5.dp, end = 5.dp, bottom = 6.dp)
                .graphicsLayer {
                    rotationZ = -2.2f
                    translationY = 4f
                    alpha = 0.76f
                }
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.90f))
                .border(
                    width = 1.dp,
                    color = primaryAccent.copy(alpha = 0.42f),
                    shape = RoundedCornerShape(22.dp)
                )
        )

        // Foreground Stack Card
        LiquidGlassSurface(
            shape = RoundedCornerShape(22.dp),
            strong = hasActiveTab,
            accentBorder = hasActiveTab,
            elevation = if (hasActiveTab) 12.dp else 6.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 6.dp)
                .clickable(onClick = onExpand)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    primaryAccent.copy(alpha = 0.28f),
                                    secondaryAccent.copy(alpha = 0.16f)
                                )
                            )
                        )
                        .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = primaryAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = groupName,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(primaryAccent.copy(alpha = 0.24f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${tabs.size}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    GlassIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close tab stack",
                        onClick = onCloseStack,
                        iconSize = 15.dp
                    )
                }

                // 2x2 Live Mini-Preview Collage
                val previewSlots = tabs.take(4)
                Column(
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 7.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        MiniStackPreviewTile(
                            tab = previewSlots.getOrNull(0),
                            bitmap = previewSlots.getOrNull(0)?.let { previews[it.id] },
                            accent = primaryAccent,
                            modifier = Modifier.weight(1f).fillMaxSize()
                        )
                        MiniStackPreviewTile(
                            tab = previewSlots.getOrNull(1),
                            bitmap = previewSlots.getOrNull(1)?.let { previews[it.id] },
                            accent = secondaryAccent,
                            modifier = Modifier.weight(1f).fillMaxSize()
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        MiniStackPreviewTile(
                            tab = previewSlots.getOrNull(2),
                            bitmap = previewSlots.getOrNull(2)?.let { previews[it.id] },
                            accent = secondaryAccent,
                            modifier = Modifier.weight(1f).fillMaxSize()
                        )
                        val overflowCount = (tabs.size - 3).coerceAtLeast(0)
                        if (overflowCount > 1) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                primaryAccent.copy(alpha = 0.28f),
                                                secondaryAccent.copy(alpha = 0.26f)
                                            )
                                        )
                                    )
                            ) {
                                Text(
                                    text = "+$overflowCount",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        } else {
                            MiniStackPreviewTile(
                                tab = previewSlots.getOrNull(3),
                                bitmap = previewSlots.getOrNull(3)?.let { previews[it.id] },
                                accent = primaryAccent,
                                modifier = Modifier.weight(1f).fillMaxSize()
                            )
                        }
                    }
                }

                // Footer label
                Text(
                    text = if (hasActiveTab) "Active stack · Tap to expand" else "${tabs.size} tabs · Tap to expand",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasActiveTab) primaryAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniStackPreviewTile(
    tab: BrowserTab?,
    bitmap: Bitmap?,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(
                if (tab == null) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
                else accent.copy(alpha = 0.14f)
            )
            .border(
                width = 0.6.dp,
                color = if (tab == null) Color.Transparent else accent.copy(alpha = 0.28f),
                shape = RoundedCornerShape(9.dp)
            )
    ) {
        if (tab != null && bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = tab.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (tab != null) {
            Text(
                text = tab.title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "N",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
        }
    }
}

@Composable
private fun AnimatedTabPreviewCard(
    tab: BrowserTab,
    previewBitmap: Bitmap?,
    isActive: Boolean,
    onSelect: () -> Unit,
    onClose: () -> Unit,
    onManageGroup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalNovaGlassColors.current
    val scope = rememberCoroutineScope()
    val primaryAccent = if (tab.isIncognito) IncognitoAccent else glass.accentStart
    val secondaryAccent = if (tab.isIncognito) Color(0xFFEC4899) else glass.accentEnd

    var isClosing by remember { mutableStateOf(false) }
    val dragOffsetX = remember { Animatable(0f) }

    val closeScale by animateFloatAsState(
        targetValue = if (isClosing) 0.72f else 1f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "tab_close_scale"
    )
    val closeAlpha by animateFloatAsState(
        targetValue = if (isClosing) 0f else (1f - (abs(dragOffsetX.value) / 360f)).coerceIn(0.25f, 1f),
        animationSpec = tween(210),
        label = "tab_close_alpha"
    )
    val closeRotation by animateFloatAsState(
        targetValue = if (isClosing) -7f else (dragOffsetX.value / 28f).coerceIn(-12f, 12f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tab_close_rotation"
    )

    fun triggerAnimatedClose(flingDirection: Float = 0f) {
        if (isClosing) return
        isClosing = true
        scope.launch {
            if (flingDirection != 0f) {
                dragOffsetX.animateTo(
                    targetValue = flingDirection * 420f,
                    animationSpec = tween(200, easing = FastOutSlowInEasing)
                )
            } else {
                delay(210L)
            }
            onClose()
        }
    }

    val dragBlurPx = if (isClosing) 14f else ((abs(dragOffsetX.value) - 22f).coerceAtLeast(0f) / 14f).coerceAtMost(12f)

    LiquidGlassSurface(
        shape = RoundedCornerShape(22.dp),
        strong = isActive,
        accentBorder = isActive,
        elevation = if (isActive) 12.dp else 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(206.dp)
            .zIndex(if (abs(dragOffsetX.value) > 2f || isClosing) 2f else 0f)
            .graphicsLayer {
                translationX = dragOffsetX.value
                scaleX = closeScale
                scaleY = closeScale
                rotationZ = closeRotation
                alpha = closeAlpha
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dragBlurPx > 0.5f) {
                    renderEffect = BlurEffect(dragBlurPx, dragBlurPx, TileMode.Decal)
                }
            }
            .pointerInput(tab.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (abs(dragOffsetX.value) > 120f) {
                            triggerAnimatedClose(if (dragOffsetX.value > 0f) 1f else -1f)
                        } else {
                            scope.launch {
                                dragOffsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            dragOffsetX.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                        }
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        scope.launch {
                            dragOffsetX.snapTo(dragOffsetX.value + dragAmount)
                        }
                    }
                )
            }
            .testTag("tab_card_${tab.id}")
            .clickable(enabled = !isClosing, onClick = onSelect)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Card Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                primaryAccent.copy(alpha = if (tab.isIncognito) 0.32f else 0.20f),
                                secondaryAccent.copy(alpha = if (tab.isIncognito) 0.14f else 0.12f)
                            )
                        )
                    )
                    .padding(start = 10.dp, end = 2.dp, top = 3.dp, bottom = 3.dp)
            ) {
                Icon(
                    imageVector = when {
                        tab.isIncognito -> Icons.Rounded.PrivacyTip
                        tab.securityState == PageSecurityState.SECURE_HTTPS -> Icons.Rounded.Lock
                        else -> Icons.Rounded.Language
                    },
                    contentDescription = null,
                    tint = when {
                        tab.isIncognito -> IncognitoAccent
                        tab.securityState == PageSecurityState.SECURE_HTTPS -> MintSecure
                        else -> primaryAccent
                    },
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = tab.title.ifBlank { if (tab.isIncognito) "Stealth Home" else "NOVA Home" },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                GlassIconButton(
                    icon = if (tab.groupId.isNullOrBlank()) Icons.Rounded.CreateNewFolder else Icons.Rounded.Folder,
                    contentDescription = "Add tab to stack",
                    tint = if (tab.groupId.isNullOrBlank()) null else primaryAccent,
                    onClick = onManageGroup,
                    iconSize = 15.dp,
                    testTagName = "group_tab_${tab.id}"
                )
                GlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close_tab),
                    onClick = { triggerAnimatedClose() },
                    iconSize = 15.dp,
                    testTagName = "close_tab_${tab.id}"
                )
            }

            // Live Visual Preview Body
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                primaryAccent.copy(alpha = if (glass.isDark) 0.12f else 0.08f),
                                secondaryAccent.copy(alpha = if (glass.isDark) 0.06f else 0.04f)
                            )
                        )
                    )
            ) {
                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = tab.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Bottom legibility scrim over live page snapshot
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(64.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.78f)
                                    )
                                )
                            )
                    )
                } else {
                    // Polished monogram fallback (Home tabs / unvisited tabs)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(72.dp)
                            .offset(x = 18.dp, y = (-18).dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(primaryAccent.copy(alpha = 0.22f), Color.Transparent)
                                )
                            )
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset(y = (-8).dp)
                            .size(46.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        primaryAccent.copy(alpha = 0.26f),
                                        secondaryAccent.copy(alpha = 0.18f)
                                    )
                                )
                            )
                            .border(
                                width = 0.9.dp,
                                color = primaryAccent.copy(alpha = 0.40f),
                                shape = RoundedCornerShape(15.dp)
                            )
                    ) {
                        Text(
                            text = tab.title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "N",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = primaryAccent
                        )
                    }
                }

                // Bottom Host URL & Active Pill
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = UrlResolver.displayHostOrTitle(tab.url, tab.title),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = if (previewBitmap != null) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isActive) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(primaryAccent)
                            )
                            Text(
                                text = if (tab.isIncognito) "Active Stealth" else "Active Tab",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (previewBitmap != null) Color.White.copy(alpha = 0.95f) else primaryAccent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabGroupPickerDialog(
    tab: BrowserTab,
    existingGroups: List<Pair<String, String>>,
    isIncognito: Boolean,
    onAssignToGroup: (groupId: String?, groupName: String) -> Unit,
    onRemoveFromGroup: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalNovaGlassColors.current
    val accent = if (isIncognito) IncognitoAccent else glass.accentStart
    var newGroupName by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassSurface(
            strong = true,
            accentBorder = true,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Tab Stack",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    GlassIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close",
                        onClick = onDismiss,
                        iconSize = 18.dp
                    )
                }

                Text(
                    text = "Put \"${tab.title.take(28)}\" into a new or existing stack.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                OutlinedTextField(
                    value = newGroupName,
                    onValueChange = { newGroupName = it.take(24) },
                    label = { Text("New stack name") },
                    placeholder = { Text("e.g. Videos, Work, Shopping") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = { onAssignToGroup(null, newGroupName.trim().ifBlank { "Group" }) },
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Create Stack")
                }

                if (existingGroups.isNotEmpty()) {
                    Text(
                        text = "Existing stacks",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth().height((existingGroups.size.coerceAtMost(3) * 46).dp)
                    ) {
                        items(existingGroups, key = { it.first }) { (gId, gName) ->
                            val isCurrent = tab.groupId == gId
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isCurrent) accent.copy(alpha = 0.22f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                    )
                                    .border(
                                        width = 0.9.dp,
                                        color = if (isCurrent) accent else Color.Transparent,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onAssignToGroup(gId, gName) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = gName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (isCurrent) {
                                    Text(
                                        text = "Current",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent
                                    )
                                }
                            }
                        }
                    }
                }

                if (!tab.groupId.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = onRemoveFromGroup,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) {
                        Text("Remove from Current Stack", color = CoralDanger)
                    }
                }
            }
        }
    }
}
