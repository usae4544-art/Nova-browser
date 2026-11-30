package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AdBlockRuleEntity
import com.example.downloads.NovaDownloadManager
import com.example.engine.AdBlockEngine
import com.example.engine.UrlResolver
import com.example.notifications.NovaNotificationSound
import com.example.viewmodel.BrowserOverlay
import com.example.viewmodel.BrowserViewModel
import com.example.viewmodel.IncognitoVaultPurpose
import com.example.vpn.VpnConnectionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NovaBrowserRobolectricTest {

    @Test
    fun `app name matches Nova Browser`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Nova Browser", context.getString(R.string.app_name))
    }

    @Test
    fun `ad block engine blocks known ad and tracker hosts and respects allowlist and custom rules`() {
        val engine = AdBlockEngine()

        // Blocks built-in ad network
        val adReason = engine.checkShouldBlock(
            requestUrl = "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js",
            pageUrl = "https://news.example.org/article"
        )
        assertNotNull(adReason)

        // Blocks built-in tracker
        val trackerReason = engine.checkShouldBlock(
            requestUrl = "https://www.google-analytics.com/g/collect",
            pageUrl = "https://news.example.org/article"
        )
        assertNotNull(trackerReason)
        assertEquals(2, engine.stats.value.totalBlocked)

        // Allows legitimate website asset
        val allowed = engine.checkShouldBlock(
            requestUrl = "https://news.example.org/images/hero.png",
            pageUrl = "https://news.example.org/article"
        )
        assertNull(allowed)

        // Respects website allowlist and custom block rules
        engine.updateConfig(
            adBlockOn = true,
            trackerBlockOn = true,
            rules = listOf(
                AdBlockRuleEntity(id = 1, pattern = "news.example.org", isAllowlist = true, enabled = true),
                AdBlockRuleEntity(id = 2, pattern = "custom-ads.test", isAllowlist = false, enabled = true)
            )
        )
        assertNull(
            engine.checkShouldBlock(
                requestUrl = "https://doubleclick.net/pixel.gif",
                pageUrl = "https://news.example.org/article"
            )
        )
        assertNotNull(
            engine.checkShouldBlock(
                requestUrl = "https://cdn.custom-ads.test/banner.js",
                pageUrl = "https://other.org"
            )
        )

        // Master OFF switch disables blocking
        engine.updateConfig(adBlockOn = false, trackerBlockOn = false, rules = emptyList())
        assertNull(
            engine.checkShouldBlock(
                requestUrl = "https://doubleclick.net/pixel.gif",
                pageUrl = "https://other.org"
            )
        )
    }

    @Test
    fun `viewModel supports multi-tab navigation, incognito isolation, overlays, and honest VPN default`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = BrowserViewModel(app)

        // Starts with 1 NOVA Home tab & disconnected VPN
        assertEquals(1, vm.tabs.value.size)
        assertTrue(vm.activeTab.value.isHome)
        assertEquals(VpnConnectionStatus.DISCONNECTED, vm.vpnState.value.status)

        // Search navigation updates active tab immediately
        vm.navigateActiveTab("kotlin coroutines")
        assertTrue(vm.activeTab.value.url.contains("google.com/search?q=kotlin+coroutines"))
        assertFalse(vm.activeTab.value.isHome)

        // Open second normal tab and switch back & forth
        val firstTabId = vm.activeTab.value.id
        vm.openNewTab(isIncognito = false, initialUrl = "wikipedia.org")
        assertEquals(2, vm.tabs.value.size)
        assertEquals("https://wikipedia.org", vm.activeTab.value.url)
        val secondTabId = vm.activeTab.value.id

        // Opening incognito tab before any PIN is configured immediately requires PIN/password setup
        vm.openNewTab(isIncognito = true)
        assertEquals(2, vm.tabs.value.size)
        assertFalse(vm.activeTab.value.isIncognito)
        assertEquals(
            IncognitoVaultPurpose.SETUP_INCOGNITO_PIN,
            vm.incognitoPinChallenge.value?.purpose
        )

        // Setting up PIN completes the pending incognito tab open
        vm.submitIncognitoPin("2580")
        waitUntil { vm.settings.value.incognitoLockEnabled && vm.activeTab.value.isIncognito }
        assertEquals(3, vm.tabs.value.size)
        assertTrue(vm.activeTab.value.isIncognito)
        assertEquals(UrlResolver.NOVA_HOME_URL, vm.activeTab.value.url)
        val incognitoTabId = vm.activeTab.value.id

        // Switching back to a normal tab immediately re-locks Private Vault
        vm.selectTab(firstTabId)
        assertEquals(firstTabId, vm.activeTab.value.id)
        assertTrue(vm.activeTab.value.url.contains("kotlin+coroutines"))
        assertFalse(vm.incognitoUnlocked.value)

        // Attempting to open Tab Switcher Private section or select the Private tab requires PIN immediately
        vm.requestUnlockIncognitoSection()
        assertEquals(
            IncognitoVaultPurpose.UNLOCK_INCOGNITO_TABS,
            vm.incognitoPinChallenge.value?.purpose
        )
        vm.dismissIncognitoPinChallenge()

        vm.selectTab(incognitoTabId)
        assertEquals(firstTabId, vm.activeTab.value.id)
        assertEquals(
            IncognitoVaultPurpose.UNLOCK_INCOGNITO_TABS,
            vm.incognitoPinChallenge.value?.purpose
        )
        vm.dismissIncognitoPinChallenge()

        // handleSystemBack() on NOVA Home skips locked incognito tab and returns to previous normal tab
        vm.goHome(forceNovaHome = true)
        assertTrue(vm.handleSystemBack())
        assertEquals(secondTabId, vm.activeTab.value.id)
        assertFalse(vm.activeTab.value.isIncognito)

        // Close second tab (never falls back into locked incognito tab when normal tab exists)
        vm.closeTab(secondTabId)
        assertEquals(2, vm.tabs.value.size)
        assertEquals(firstTabId, vm.activeTab.value.id)
        assertFalse(vm.activeTab.value.isIncognito)

        // With only firstTab (Home) + locked incognitoTab open, handleSystemBack() does not enter locked incognito
        vm.goHome(forceNovaHome = true)
        assertFalse(vm.handleSystemBack())
        assertFalse(vm.activeTab.value.isIncognito)

        // Overlay state transitions
        vm.openOverlay(BrowserOverlay.Settings)
        assertEquals(BrowserOverlay.Settings, vm.activeOverlay.value)
        vm.closeOverlay()
        assertEquals(BrowserOverlay.None, vm.activeOverlay.value)

        // Unlock with PIN, verify external intent never opens inside active incognito tab & re-locks
        vm.selectTab(incognitoTabId)
        vm.submitIncognitoPin("2580")
        assertTrue(vm.activeTab.value.isIncognito)
        vm.navigateFromExternalIntent("https://example.com")
        assertFalse(vm.activeTab.value.isIncognito)
        assertEquals("https://example.com", vm.activeTab.value.url)
        assertFalse(vm.incognitoUnlocked.value)

        // PIN lock verification challenge for disabling & changing PIN
        val oldHash = vm.settings.value.incognitoPinHash
        vm.setupIncognitoPin("Nova@2026")
        waitUntil { vm.settings.value.incognitoLockEnabled && vm.settings.value.incognitoPinHash != oldHash }
        assertFalse(vm.incognitoUnlocked.value)
        vm.requestChangeIncognitoPin()
        assertEquals(
            IncognitoVaultPurpose.CHANGE_INCOGNITO_PIN,
            vm.incognitoPinChallenge.value?.purpose
        )
        vm.submitIncognitoPin("Nova@2026")
        assertEquals(
            IncognitoVaultPurpose.SETUP_INCOGNITO_PIN,
            vm.incognitoPinChallenge.value?.purpose
        )
        val novaHash = vm.settings.value.incognitoPinHash
        vm.submitIncognitoPin("2580")
        waitUntil {
            vm.incognitoPinChallenge.value == null &&
                vm.settings.value.incognitoLockEnabled &&
                vm.settings.value.incognitoPinHash != novaHash
        }
        vm.requestDisableIncognitoPin()
        assertEquals(
            IncognitoVaultPurpose.DISABLE_INCOGNITO_PIN,
            vm.incognitoPinChallenge.value?.purpose
        )
        vm.dismissIncognitoPinChallenge()

        // Backgrounding while viewing an Incognito tab locks Private Vault; biometric unlock re-opens it
        vm.openNewTab(isIncognito = true)
        vm.submitIncognitoPin("2580")
        assertTrue(vm.activeTab.value.isIncognito)
        vm.onAppBackgrounded()
        assertTrue(vm.isIncognitoVaultLocked.value)
        assertFalse(vm.incognitoUnlocked.value)

        vm.onBiometricUnlockSucceeded()
        assertFalse(vm.isIncognitoVaultLocked.value)
        assertTrue(vm.incognitoUnlocked.value)

        // Account password auth cannot be bypassed via blank password, passwordless Google account, or saved-account switch
        val regResult = kotlinx.coroutines.runBlocking {
            vm.repository.registerAccount(
                email = "sec@nova.test",
                username = "sec_user",
                displayName = "Sec User",
                password = "StrongPassword!1"
            )
        }
        assertTrue(regResult.isSuccess)
        val createdAcc = regResult.getOrThrow()
        kotlinx.coroutines.runBlocking {
            vm.repository.logoutAccount()
            assertNull(vm.repository.switchActiveAccount(createdAcc.userId))
            assertTrue(vm.repository.loginWithPassword("sec_user", "").isFailure)
            assertTrue(vm.repository.loginWithPassword("sec_user", "wrong").isFailure)
            assertTrue(vm.repository.loginWithPassword("sec_user", "StrongPassword!1").isSuccess)

            val googleAcc = vm.repository.connectOrSyncGoogleAccount("googleuser@gmail.com", "G User")
            vm.repository.logoutAccount()
            assertTrue(vm.repository.loginWithPassword(googleAcc.email, "anything").isFailure)
        }

        // Per-site notification preference persists rule and sound selection
        vm.setSiteNotificationEnabled(
            host = "news.example.com",
            allowed = true,
            soundId = NovaNotificationSound.CRYSTAL_PING.id
        )
        waitUntil {
            vm.siteNotificationRules.value.any {
                it.host == "news.example.com" && it.allowed && it.soundId == NovaNotificationSound.CRYSTAL_PING.id
            }
        }
        val savedRule = vm.siteNotificationRules.value.firstOrNull { it.host == "news.example.com" }
        assertNotNull(savedRule)
        assertEquals(NovaNotificationSound.CRYSTAL_PING.id, savedRule?.soundId)
    }

    @Test
    fun `download folder preferences update and reset cleanly`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = BrowserViewModel(app)
        vm.setDownloadFolderName("Study/Docs:2026")
        waitUntil(timeoutMs = 3000L) { vm.settings.value.downloadFolderName == "Study_Docs_2026" }
        assertEquals("Study_Docs_2026", vm.settings.value.downloadFolderName)
        assertEquals("", vm.settings.value.downloadTreeUri)

        vm.resetDownloadFolderToDefault()
        waitUntil(timeoutMs = 3000L) {
            vm.settings.value.downloadFolderName == NovaDownloadManager.DEFAULT_DOWNLOAD_FOLDER
        }
        assertEquals(NovaDownloadManager.DEFAULT_DOWNLOAD_FOLDER, vm.settings.value.downloadFolderName)

        assertFalse(vm.homeAdBannerDismissed.value)
        vm.dismissHomeAdBanner()
        assertTrue(vm.homeAdBannerDismissed.value)

        // Secret code shivansh10120 disables ads permanently and keeps user on Home
        assertFalse(vm.settings.value.adsDisabledForever)
        vm.navigateActiveTab("shivansh10120")
        waitUntil(timeoutMs = 3000L) { vm.settings.value.adsDisabledForever }
        assertTrue(vm.settings.value.adsDisabledForever)
        assertTrue(vm.activeTab.value.isHome)
    }

    private fun waitUntil(timeoutMs: Long = 2000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!predicate() && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }
}
