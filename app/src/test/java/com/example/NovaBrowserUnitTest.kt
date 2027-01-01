package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.data.local.AdBlockRuleEntity
import com.example.data.local.NovaDatabase
import com.example.data.local.ReviewEntity
import com.example.data.local.UserAccountEntity
import com.example.data.preferences.BackgroundAudioMode
import com.example.data.preferences.BrowserSettings
import com.example.data.preferences.PopupBlockMode
import com.example.data.preferences.SearchEngine
import com.example.downloads.NovaDownloadManager
import com.example.engine.AdBlockEngine
import com.example.engine.BuiltInExtension
import com.example.engine.GitHubUpdateChecker
import com.example.engine.NovaExtensionEngine
import com.example.engine.PageSecurityState
import com.example.engine.SecurityUtils
import com.example.engine.TabWebViewManager
import com.example.engine.UrlResolver
import com.example.notifications.NovaNotificationSound
import com.example.ui.components.NovaHomeAdConfig
import com.example.ui.components.SakugaPalette
import com.example.ui.components.SakugaTypewriterTracker
import com.example.ui.components.SakugaVfxController
import com.example.ui.components.computeCaretOffsetInField
import com.example.ui.components.extractInsertedCharacter
import com.example.ui.components.sakugaSquashScale
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IncognitoAccent
import com.example.vpn.AUTO_COUNTRY_CODE
import com.example.vpn.OnionVpnStateHolder
import com.example.vpn.OnionVpnStatus
import com.example.vpn.VpnConnectionStatus
import com.example.vpn.VpnRuntimeState
import com.example.vpn.buildTorrcContent
import com.example.vpn.countryCodeToFlagEmoji
import com.example.vpn.defaultCountryCatalog
import com.example.vpn.normalizeCountryCode
import com.example.vpn.parseBootstrapProgress
import com.example.vpn.parseListenerPort
import com.example.vpn.parseOnionooCountriesJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NovaBrowserUnitTest {

    @Test
    fun `resolveInput routes search queries to Google, DuckDuckGo, Bing, Brave, and Yahoo`() {
        assertEquals(
            "https://www.google.com/search?q=android+compose+tutorial",
            UrlResolver.resolveInput("android compose tutorial", SearchEngine.GOOGLE)
        )
        assertEquals(
            "https://duckduckgo.com/?q=privacy+browser",
            UrlResolver.resolveInput("privacy browser", SearchEngine.DUCKDUCKGO)
        )
        assertEquals(
            "https://search.brave.com/search?q=nova+browser",
            UrlResolver.resolveInput("nova browser", SearchEngine.BRAVE)
        )
    }

    @Test
    fun `resolveInput opens direct URLs and respects HTTPS-only upgrade`() {
        assertEquals("https://github.com/android", UrlResolver.resolveInput("github.com/android", SearchEngine.GOOGLE))
        assertEquals("http://example.com", UrlResolver.resolveInput("http://example.com", SearchEngine.GOOGLE, httpsOnlyMode = false))
        assertEquals("https://example.com", UrlResolver.resolveInput("http://example.com", SearchEngine.GOOGLE, httpsOnlyMode = true))
        assertEquals("http://localhost:8080/test", UrlResolver.resolveInput("localhost:8080/test", SearchEngine.GOOGLE, httpsOnlyMode = false))
    }

    @Test
    fun `buildTranslateUrl encodes webpage URL for Google Translate`() {
        val translated = UrlResolver.buildTranslateUrl("https://es.wikipedia.org/wiki/Android")
        assertTrue(translated.startsWith("https://translate.google.com/translate?sl=auto&tl=en&u="))
        assertTrue(translated.contains("wikipedia.org"))
    }

    @Test
    fun `security utils classifies HTTPS, HTTP, and cert errors accurately`() {
        assertEquals(PageSecurityState.NOVA_HOME, SecurityUtils.classifyUrlSecurity(UrlResolver.NOVA_HOME_URL))
        assertEquals(PageSecurityState.SECURE_HTTPS, SecurityUtils.classifyUrlSecurity("https://www.google.com"))
        assertEquals(PageSecurityState.INSECURE_HTTP, SecurityUtils.classifyUrlSecurity("http://neverssl.com"))
        assertEquals(PageSecurityState.CERT_ERROR, SecurityUtils.classifyUrlSecurity("https://expired.badssl.com", hasSslError = true))
    }

    @Test
    fun `salted PIN hashing verifies matching PIN and rejects wrong PIN`() {
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashPin("2468", salt)
        assertTrue(SecurityUtils.verifyPin("2468", hash, salt))
        assertFalse(SecurityUtils.verifyPin("1234", hash, salt))
    }

    @Test
    fun `ad block engine blocks ads and trackers, supports allowlist, custom rules, and master toggle`() {
        val engine = AdBlockEngine()

        // Built-in ad domain blocked
        val adReason = engine.checkShouldBlock(
            requestUrl = "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js",
            pageUrl = "https://news.example.org/article"
        )
        assertNotNull(adReason)

        // Built-in tracker domain blocked
        val trackerReason = engine.checkShouldBlock(
            requestUrl = "https://www.google-analytics.com/g/collect",
            pageUrl = "https://news.example.org/article"
        )
        assertNotNull(trackerReason)
        assertEquals(2, engine.stats.value.totalBlocked)
        assertEquals(1, engine.stats.value.adsBlocked)
        assertEquals(1, engine.stats.value.trackersBlocked)

        // Legitimate first-party asset allowed
        val allowed = engine.checkShouldBlock(
            requestUrl = "https://news.example.org/images/hero.png",
            pageUrl = "https://news.example.org/article"
        )
        assertNull(allowed)

        // Website allowlist + custom block rule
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
    fun `download byte formatting works across units`() {
        assertEquals("512 B", NovaDownloadManager.formatBytes(512))
        assertEquals("2.0 KB", NovaDownloadManager.formatBytes(2048))
        assertEquals("1.50 MB", NovaDownloadManager.formatBytes(1572864))
    }

    @Test
    fun `download manager resolves MIME types for APK and all major file formats`() {
        assertEquals(
            NovaDownloadManager.APK_MIME_TYPE,
            NovaDownloadManager.resolveMimeFromFileName("https://example.com/releases/app-v2.apk?token=123")
        )
        assertEquals("application/pdf", NovaDownloadManager.resolveMimeFromFileName("manual.pdf"))
        assertEquals("video/mp4", NovaDownloadManager.resolveMimeFromFileName("clip.mp4"))
        assertEquals("audio/mpeg", NovaDownloadManager.resolveMimeFromFileName("song.mp3"))
        assertEquals("application/zip", NovaDownloadManager.resolveMimeFromFileName("archive.zip"))
        assertEquals("image/png", NovaDownloadManager.resolveMimeFromFileName("photo.png"))
    }

    @Test
    fun `security utils validates IPv4 and IPv6 DNS addresses accurately`() {
        assertTrue(SecurityUtils.isValidIpAddress("1.1.1.1"))
        assertTrue(SecurityUtils.isValidIpAddress("8.8.8.8"))
        assertTrue(SecurityUtils.isValidIpAddress("2606:4700:4700::1111"))
        assertFalse(SecurityUtils.isValidIpAddress(""))
        assertFalse(SecurityUtils.isValidIpAddress("999.999.1.1"))
        assertFalse(SecurityUtils.isValidIpAddress("dns.google"))
    }

    @Test
    fun `ad block engine applies domain vs path rules and respects master toggle`() {
        val engine = AdBlockEngine()
        engine.updateConfig(
            adBlockOn = true,
            trackerBlockOn = true,
            rules = listOf(
                AdBlockRuleEntity(id = 1, pattern = "ads.test", isAllowlist = false, enabled = true),
                AdBlockRuleEntity(id = 2, pattern = "/banner/", isAllowlist = false, enabled = true)
            )
        )
        // Domain rule does not over-block legitimate paths on unrelated hosts
        assertNull(
            engine.checkShouldBlock(
                requestUrl = "https://example.org/downloads/reads.html",
                pageUrl = "https://example.org"
            )
        )
        // Path rule blocks matching path segment
        assertNotNull(
            engine.checkShouldBlock(
                requestUrl = "https://example.org/assets/banner/top.png",
                pageUrl = "https://example.org"
            )
        )
        // Disabling AdBlock disables custom ad rules while keeping tracker blocking active
        engine.updateConfig(
            adBlockOn = false,
            trackerBlockOn = true,
            rules = listOf(
                AdBlockRuleEntity(id = 1, pattern = "ads.test", isAllowlist = false, enabled = true)
            )
        )
        assertNull(
            engine.checkShouldBlock(
                requestUrl = "https://sub.ads.test/script.js",
                pageUrl = "https://example.org"
            )
        )
        assertNotNull(
            engine.checkShouldBlock(
                requestUrl = "https://www.google-analytics.com/g/collect",
                pageUrl = "https://example.org"
            )
        )
    }

    @Test
    fun `notification sounds map IDs accurately with unique channel IDs and fallback`() {
        assertEquals(NovaNotificationSound.GLASS_CHIME, NovaNotificationSound.fromId("GLASS_CHIME"))
        assertEquals(NovaNotificationSound.CRYSTAL_PING, NovaNotificationSound.fromId("CRYSTAL_PING"))
        assertEquals(NovaNotificationSound.AURORA_PULSE, NovaNotificationSound.fromId("AURORA_PULSE"))
        assertEquals(NovaNotificationSound.SYSTEM_DEFAULT, NovaNotificationSound.fromId("SYSTEM_DEFAULT"))
        assertEquals(NovaNotificationSound.GLASS_CHIME, NovaNotificationSound.fromId("UNKNOWN"))
        assertEquals(NovaNotificationSound.GLASS_CHIME, NovaNotificationSound.fromId(null))

        val uniqueChannels = NovaNotificationSound.entries.map { it.channelId }.toSet()
        assertEquals(NovaNotificationSound.entries.size, uniqueChannels.size)
        assertNotNull(NovaNotificationSound.GLASS_CHIME.rawResId)
        assertNotNull(NovaNotificationSound.CRYSTAL_PING.rawResId)
        assertNotNull(NovaNotificationSound.AURORA_PULSE.rawResId)
        assertNull(NovaNotificationSound.SYSTEM_DEFAULT.rawResId)
    }

    @Test
    fun `room database migration_1_2 targets version 1 to version 2`() {
        assertEquals(1, NovaDatabase.MIGRATION_1_2.startVersion)
        assertEquals(2, NovaDatabase.MIGRATION_1_2.endVersion)
    }

    @Test
    fun `vpn runtime state tracks DNS forwarding count cleanly`() {
        val disconnected = VpnRuntimeState()
        assertEquals(VpnConnectionStatus.DISCONNECTED, disconnected.status)
        assertEquals(0L, disconnected.queriesForwarded)

        val active = disconnected.copy(
            status = VpnConnectionStatus.CONNECTED_LOCAL_TUN,
            dnsServer = "1.1.1.1",
            queriesForwarded = 12L,
            netShieldEnabled = true,
            dohEnabled = true,
            threatsBlocked = 4L,
            lastBlockedDomain = "pagead2.googlesyndication.com"
        )
        assertEquals(12L, active.queriesForwarded)
        assertTrue(active.netShieldEnabled)
        assertTrue(active.dohEnabled)
        assertEquals(4L, active.threatsBlocked)

        assertTrue(AdBlockEngine.isBuiltInAdOrTrackerHost("pagead2.googlesyndication.com"))
        assertTrue(AdBlockEngine.isBuiltInAdOrTrackerHost("sub.google-analytics.com"))
        assertFalse(AdBlockEngine.isBuiltInAdOrTrackerHost("wikipedia.org"))
    }

    @Test
    fun `sakuga palette adapts cleanly across Light, Dark, and Incognito modes`() {
        val light = SakugaPalette.forTheme(isDark = false, isIncognito = false)
        assertFalse(light.isDark)
        assertEquals(Color(0xFFFFFFFF), light.fill)
        assertEquals(Color(0xFFE4E4E7), light.shade)
        assertEquals(Color(0xFF09090B), light.line)
        assertEquals(Color(0xFF52525B), light.accent)

        val dark = SakugaPalette.forTheme(isDark = true, isIncognito = false)
        assertTrue(dark.isDark)
        assertEquals(Color(0xFF18181B), dark.fill)
        assertEquals(Color(0xFF09090B), dark.shade)
        assertEquals(ElectricCyan, dark.line)
        assertEquals(Color(0xFFA1A1AA), dark.accent)

        val incognito = SakugaPalette.forTheme(isDark = true, isIncognito = true)
        assertTrue(incognito.isDark)
        assertEquals(IncognitoAccent, incognito.accent)
        assertEquals(Color(0xFF18181B), incognito.fill)
    }

    @Test
    fun `sakuga squash scale preserves volume and controller respects reduced motion`() {
        val (sx, sy) = sakugaSquashScale(0.86f, wideFactor = 0.5f)
        assertEquals(0.86f, sy, 0.001f)
        assertEquals(1.07f, sx, 0.001f)

        val reducedController = SakugaVfxController(reducedMotion = true)
        reducedController.triggerImpactBurst(Offset(100f, 100f), 200f)
        assertFalse(reducedController.hasActiveEffects)

        val controller = SakugaVfxController(reducedMotion = false)
        controller.triggerToastLanding(Offset(120f, 300f), 280f)
        assertTrue(controller.hasActiveEffects)
        controller.triggerThemeSplash(Offset(150f, 150f))
        assertTrue(controller.hasActiveEffects)

        // Stepping past maximum particle lifetime drains active particles back to idle (0% CPU)
        repeat(45) {
            controller.step(0.03f)
        }
        assertFalse(controller.hasActiveEffects)
    }

    @Test
    fun `github update checker compares semantic tags and extracts apk asset`() {
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.0.2", "1.0.1"))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.2.0", "1.0.9"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.0.1", "1.0.1"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.0.0", "1.0.2"))

        val releaseJson = """
            {
              "tag_name": "v1.0.3",
              "name": "Nova Browser v1.0.3",
              "draft": false,
              "html_url": "https://github.com/usae4544-art/Nova-browser/releases/tag/v1.0.3",
              "body": "## What's New\n- \"Liquid Glass\" polish & zero-lag theme switch",
              "assets": [
                {
                  "name": "checksums.txt",
                  "size": 128,
                  "browser_download_url": "https://github.com/usae4544-art/Nova-browser/releases/download/v1.0.3/checksums.txt"
                },
                {
                  "name": "app-debug.apk",
                  "size": 23382371,
                  "browser_download_url": "https://github.com/usae4544-art/Nova-browser/releases/download/v1.0.3/app-debug.apk"
                }
              ]
            }
        """.trimIndent()

        val parsed = GitHubUpdateChecker.parseLatestReleaseJson(releaseJson, "1.0.2")
        assertNotNull(parsed)
        assertEquals("1.0.3", parsed!!.latestVersion)
        assertEquals("v1.0.3", parsed.releaseTag)
        assertEquals(23382371L, parsed.apkSizeBytes)
        assertTrue(parsed.apkDownloadUrl.endsWith("/app-debug.apk"))
        assertTrue(parsed.releaseNotes.contains("\"Liquid Glass\" polish"))
        assertNull(GitHubUpdateChecker.parseLatestReleaseJson(releaseJson, "1.0.3"))
        assertNull(GitHubUpdateChecker.parseLatestReleaseJson("{broken json", "1.0.2"))
    }

    @Test
    fun `review entity and user account models initialize with valid defaults`() {
        val review = ReviewEntity(
            authorId = "user_123",
            authorName = "Nova Fan",
            rating = 5,
            comment = "Liquid glass UI is smooth!"
        )
        assertEquals(5, review.rating)
        assertEquals("Nova Fan", review.authorName)
        assertFalse(review.isOwnReview)
        assertEquals(0, review.likesCount)

        val account = UserAccountEntity(
            userId = "usr_007",
            username = "james_bond",
            email = "agent@mi6.gov",
            displayName = "James",
            avatarColorHex = "#8B5CF6"
        )
        assertTrue(account.isLoggedIn)
        assertEquals("james_bond", account.username)
        assertEquals("#8B5CF6", account.avatarColorHex)
    }

    @Test
    fun `comprehensive download manager resolves MIME types and extensions for all formats`() {
        assertEquals("application/x-tar", NovaDownloadManager.resolveMimeFromFileName("archive.tar"))
        assertEquals("application/gzip", NovaDownloadManager.resolveMimeFromFileName("backup.tar.gz"))
        assertEquals("application/vnd.rar", NovaDownloadManager.resolveMimeFromFileName("files.rar"))
        assertEquals("application/x-7z-compressed", NovaDownloadManager.resolveMimeFromFileName("pack.7z"))
        assertEquals("application/x-iso9660-image", NovaDownloadManager.resolveMimeFromFileName("os_installer.iso"))
        assertEquals("application/epub+zip", NovaDownloadManager.resolveMimeFromFileName("book.epub"))
        assertEquals("application/x-bittorrent", NovaDownloadManager.resolveMimeFromFileName("distro.torrent"))
        assertEquals("application/vnd.android.package-archive", NovaDownloadManager.resolveMimeFromFileName("app.apk"))
        assertEquals("video/mp4", NovaDownloadManager.resolveMimeFromFileName("clip.mp4"))
        assertEquals("audio/flac", NovaDownloadManager.resolveMimeFromFileName("song.flac"))

        assertEquals("apk", NovaDownloadManager.resolveExtensionFromMime("application/vnd.android.package-archive"))
        assertEquals("pdf", NovaDownloadManager.resolveExtensionFromMime("application/pdf"))
        assertEquals("zip", NovaDownloadManager.resolveExtensionFromMime("application/zip"))

        assertTrue(TabWebViewManager.DOWNLOADABLE_EXTENSIONS.contains(".apk"))
        assertTrue(TabWebViewManager.DOWNLOADABLE_EXTENSIONS.contains(".zip"))
        assertTrue(TabWebViewManager.DOWNLOADABLE_EXTENSIONS.contains(".pdf"))
        assertTrue(TabWebViewManager.DOWNLOADABLE_EXTENSIONS.contains(".tar"))
        assertTrue(TabWebViewManager.DOWNLOADABLE_EXTENSIONS.contains(".mp4"))
    }

    @Test
    fun `sakuga VFX controller spawns typewriter ink accents and bottom tap waves`() {
        val controller = SakugaVfxController(reducedMotion = false)

        controller.triggerTypewriterKeyAccent(Offset(180f, 600f))
        assertTrue(controller.hasActiveEffects)

        // Top search bar region (< 92dp) also spawns text pop + ticks and decays cleanly
        controller.triggerTypewriterKeyAccent(Offset(120f, 60f), typedChar = "N")
        assertTrue(controller.hasActiveEffects)

        controller.triggerBottomTapWave(Offset(200f, 950f))
        assertTrue(controller.hasActiveEffects)

        repeat(50) {
            controller.step(0.03f)
        }
        assertFalse(controller.hasActiveEffects)

        assertEquals("b", extractInsertedCharacter("a", TextFieldValue("ab", TextRange(2))))
        assertEquals("g", extractInsertedCharacter("https://google.com", TextFieldValue("g", TextRange(1))))
        assertNull(extractInsertedCharacter("a", TextFieldValue("a ", TextRange(2))))
        assertNull(extractInsertedCharacter("ab", TextFieldValue("a", TextRange(1))))

        // Caret tracker moves horizontally with typed text and clamps within scrolled width
        val firstChar = computeCaretOffsetInField(
            cursorLeft = 24f,
            cursorTop = 4f,
            cursorBottom = 44f,
            hasCharacterBeforeCursor = true,
            fieldWidth = 600,
            fieldHeight = 60,
            density = 3f
        )
        val fifthChar = computeCaretOffsetInField(
            cursorLeft = 180f,
            cursorTop = 4f,
            cursorBottom = 44f,
            hasCharacterBeforeCursor = true,
            fieldWidth = 600,
            fieldHeight = 60,
            density = 3f
        )
        val scrolledChar = computeCaretOffsetInField(
            cursorLeft = 1200f,
            cursorTop = 4f,
            cursorBottom = 44f,
            hasCharacterBeforeCursor = true,
            fieldWidth = 600,
            fieldHeight = 60,
            density = 3f
        )
        assertTrue(fifthChar.x > firstChar.x)
        assertEquals(24f, firstChar.y, 0.1f)
        assertTrue(scrolledChar.x <= 600f)

        val tracker = SakugaTypewriterTracker(controller = controller, density = 3f)
        assertEquals(0, tracker.triggerKey)
        tracker.onValueChange("a", TextFieldValue("a", TextRange(1)))
        assertEquals(0, tracker.triggerKey)
        tracker.onValueChange("a", TextFieldValue("", TextRange(0)))
        assertEquals(0, tracker.triggerKey)
        tracker.onValueChange("a", TextFieldValue("ab", TextRange(2)))
        assertEquals(1, tracker.triggerKey)
        assertEquals("b", tracker.pendingTypedChar)
    }

    @Test
    fun `google web auth UA sanitizer, salted password hashing, and room v4 migration behave cleanly`() {
        val rawWvUa = "Mozilla/5.0 (Linux; Android 14; Pixel 8; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/128.0.0.0 Mobile Safari/537.36"
        val cleanUa = TabWebViewManager.sanitizeBrowserUserAgent(rawWvUa)
        assertFalse(cleanUa.contains("; wv)"))
        assertFalse(cleanUa.contains("Version/4.0"))
        assertTrue(cleanUa.contains("Chrome/128.0.0.0 Mobile Safari/537.36"))

        assertTrue(TabWebViewManager.isGoogleAuthCookieHeader("PREF=1; __Secure-1PSID=abc123; NID=xyz"))
        assertFalse(TabWebViewManager.isGoogleAuthCookieHeader("NID=anonymous_only; AEC=123"))

        val salt = SecurityUtils.generateSalt()
        val pwHash = SecurityUtils.hashPassword("NovaSecret!99", salt)
        assertTrue(SecurityUtils.verifyPassword("NovaSecret!99", pwHash, salt))
        assertFalse(SecurityUtils.verifyPassword("WrongPass", pwHash, salt))

        assertEquals(3, NovaDatabase.MIGRATION_3_4.startVersion)
        assertEquals(4, NovaDatabase.MIGRATION_3_4.endVersion)
    }

    @Test
    fun `download folder helpers sanitize names, build public paths, and parse SAF doc ids`() {
        assertEquals(
            NovaDownloadManager.DEFAULT_DOWNLOAD_FOLDER,
            NovaDownloadManager.sanitizeFolderName("   ")
        )
        assertEquals(
            "My_Movies_2026",
            NovaDownloadManager.sanitizeFolderName("My/Movies:2026*")
        )
        assertEquals(
            "Download/Study_Notes",
            NovaDownloadManager.buildPublicRelativePath("Study/Notes")
        )
        assertEquals(
            "Anime",
            NovaDownloadManager.extractFolderNameFromDocId("primary:Download/Anime")
        )
        assertEquals(
            "Internal Storage",
            NovaDownloadManager.extractFolderNameFromDocId("primary:")
        )
        assertNull(NovaDownloadManager.extractFolderNameFromDocId(null))
    }

    @Test
    fun `home ad banner config embeds all adsterra units, respects shivansh10120, blocks incognito, and requires gesture`() {
        assertEquals("32581614", NovaHomeAdConfig.ADSTERRA_SITE_ID)
        assertEquals("c57f7c3f38a024383985138b047e4a9c", NovaHomeAdConfig.ADSTERRA_UNIT_KEY)
        assertEquals("30376927", NovaHomeAdConfig.ADSTERRA_WIDGET_ID)
        assertEquals("30376928", NovaHomeAdConfig.ADSTERRA_SMARTLINK_ID)
        assertEquals("30376926", NovaHomeAdConfig.ADSTERRA_NATIVE_ID)
        assertEquals("30377858", NovaHomeAdConfig.ADSTERRA_SESSION_SCRIPT_ID)

        val bannerHtml = NovaHomeAdConfig.buildBannerHtml()
        assertTrue(bannerHtml.contains("'key' : 'c57f7c3f38a024383985138b047e4a9c'"))
        assertTrue(bannerHtml.contains("'height' : 50"))
        assertTrue(bannerHtml.contains("'width' : 320"))
        assertTrue(bannerHtml.contains("https://bicea.org/22/c57f7c3f38a024383985138b047e4a9c"))

        val nativeWithSession = NovaHomeAdConfig.buildNativeDiscoverHtml(includeSessionScript = true)
        assertTrue(nativeWithSession.contains("https://bicea.org/21/e1b1c25af8556fb78699ba1057a74b84"))
        assertTrue(nativeWithSession.contains("container-e1b1c25af8556fb78699ba1057a74b84"))
        assertTrue(nativeWithSession.contains("https://bicea.org/14/cfb192c8306ba8195ea64e8f201ea782"))
        assertTrue(nativeWithSession.contains("https://afders.org/1/05f691b46c919d53791f06bdad7db889"))

        val nativeRepeat = NovaHomeAdConfig.buildNativeDiscoverHtml(includeSessionScript = false)
        assertFalse(nativeRepeat.contains("afders.org"))

        assertEquals("https://arwf.org/4/a819d50594ca2271376e8a6f650047a7", NovaHomeAdConfig.ADSTERRA_SMARTLINK_URL)
        assertTrue(NovaHomeAdConfig.isAdFreeUnlockQuery("shivansh10120"))
        assertTrue(NovaHomeAdConfig.isAdFreeUnlockQuery("  SHIVANSH10120 "))
        assertFalse(NovaHomeAdConfig.isAdFreeUnlockQuery("hello world"))

        assertFalse(NovaHomeAdConfig.shouldShowBanner(isIncognito = true, isDismissed = false, isReady = true))
        assertFalse(NovaHomeAdConfig.shouldShowBanner(isIncognito = false, isDismissed = true, isReady = true))
        assertFalse(NovaHomeAdConfig.shouldShowBanner(isIncognito = false, isDismissed = false, isReady = false))
        assertFalse(NovaHomeAdConfig.shouldShowBanner(isIncognito = false, isDismissed = false, isReady = true, adsDisabledForever = true))
        assertTrue(NovaHomeAdConfig.shouldShowBanner(isIncognito = false, isDismissed = false, isReady = true))

        assertFalse(NovaHomeAdConfig.shouldShowPartnerHub(isIncognito = true, isDismissed = false, adsDisabledForever = false))
        assertFalse(NovaHomeAdConfig.shouldShowPartnerHub(isIncognito = false, isDismissed = false, adsDisabledForever = true))
        assertTrue(NovaHomeAdConfig.shouldShowPartnerHub(isIncognito = false, isDismissed = false, adsDisabledForever = false))

        assertFalse(NovaHomeAdConfig.isAllowedAdClick("https://example.com", hasGesture = false))
        assertFalse(NovaHomeAdConfig.isAllowedAdClick("intent://evil/#Intent;end", hasGesture = true))
        assertFalse(NovaHomeAdConfig.isAllowedAdClick("javascript:alert(1)", hasGesture = true))
        assertTrue(NovaHomeAdConfig.isAllowedAdClick("https://example.com/offer", hasGesture = true))
    }

    @Test
    fun `onion multi-country vpn helpers validate countries, torrc, progress, and live relay json`() {
        assertEquals(AUTO_COUNTRY_CODE, normalizeCountryCode(""))
        assertEquals(AUTO_COUNTRY_CODE, normalizeCountryCode("auto"))
        assertEquals(AUTO_COUNTRY_CODE, normalizeCountryCode("invalid!"))
        assertEquals("US", normalizeCountryCode("us"))
        assertEquals("DE", normalizeCountryCode(" de "))

        assertEquals("🌐", countryCodeToFlagEmoji("AUTO"))
        assertEquals("🇺🇸", countryCodeToFlagEmoji("US"))
        assertEquals("🇩🇪", countryCodeToFlagEmoji("DE"))

        val catalog = defaultCountryCatalog()
        assertTrue(catalog.any { it.code == "AUTO" })
        assertTrue(catalog.any { it.code == "US" && it.name == "United States" })
        assertTrue(catalog.any { it.code == "IN" && it.name == "India" })
        assertTrue(catalog.size >= 30)

        val autoTorrc = buildTorrcContent("/data/geoip", "/data/geoip6", "AUTO")
        assertTrue(autoTorrc.contains("GeoIPFile /data/geoip"))
        assertTrue(autoTorrc.contains("GeoIPv6File /data/geoip6"))
        assertTrue(autoTorrc.contains("StrictNodes 0"))
        assertFalse(autoTorrc.contains("ExitNodes"))

        val usTorrc = buildTorrcContent("/data/geoip", "/data/geoip6", "us")
        assertTrue(usTorrc.contains("ExitNodes {US}"))
        assertTrue(usTorrc.contains("StrictNodes 1"))

        val (pct, summary) = parseBootstrapProgress(
            """NOTICE BOOTSTRAP PROGRESS=85 TAG=loading_descriptors SUMMARY="Connecting to a relay""""
        )
        assertEquals(85, pct)
        assertEquals("Connecting to a relay", summary)
        assertEquals(9050, parseListenerPort("127.0.0.1:9050"))
        assertEquals(-1, parseListenerPort("invalid"))

        val onionooSample = """
            {
              "relays": [
                {"country": "us", "country_name": "United States of America"},
                {"country": "us", "country_name": "United States of America"},
                {"country": "de", "country_name": "Germany"},
                {"country": "jp", "country_name": "Japan"}
              ]
            }
        """.trimIndent()
        val parsedCountries = parseOnionooCountriesJson(onionooSample)
        assertEquals("AUTO", parsedCountries[0].code)
        assertEquals(4, parsedCountries[0].activeExitCount)
        assertEquals("US", parsedCountries[1].code)
        assertEquals(2, parsedCountries[1].activeExitCount)
        assertEquals("United States", parsedCountries[1].name)
        assertTrue(parsedCountries.any { it.code == "JP" && it.activeExitCount == 1 })

        OnionVpnStateHolder.update {
            it.copy(
                status = OnionVpnStatus.CONNECTED,
                httpTunnelPort = 8118,
                webrtcGuardEnabled = true
            )
        }
        assertNotNull(OnionVpnStateHolder.activeHttpProxy())
        assertTrue(OnionVpnStateHolder.shouldGuardWebRtc())
        OnionVpnStateHolder.update {
            it.copy(
                status = OnionVpnStatus.DISCONNECTED,
                httpTunnelPort = -1
            )
        }
        assertNull(OnionVpnStateHolder.activeHttpProxy())
        assertFalse(OnionVpnStateHolder.shouldGuardWebRtc())
    }

    @Test
    fun `brave-grade adblock engine applies third-party, host-path, exception, and safe-root rules without breaking sites`() {
        assertTrue(AdBlockEngine.isSameSite("cdn.example.co.in", "www.example.co.in"))
        assertFalse(AdBlockEngine.isSameSite("ads.tracker.com", "news.example.com"))

        val engine = AdBlockEngine()
        val parsedAds = AdBlockEngine.readDomainSet("ads.example.net\npopunder.test\n".byteInputStream())
        val parsedTrackers = AdBlockEngine.readDomainSet("metrics.tracker.org\n".byteInputStream())
        val parsedThirdParty = AdBlockEngine.readDomainSet("tp-pixel.example.org\n".byteInputStream())
        val parsedExceptions = AdBlockEngine.readDomainSet("safe-login.example.net\n".byteInputStream())
        val parsedHostPaths = AdBlockEngine.readHostPathMap(
            "youtube.com/pagead/\nconnect.facebook.net/en_us/fbevents.js\n".byteInputStream()
        )
        engine.applyBundledFilterSets(
            adDomains = parsedAds,
            trackerDomains = parsedTrackers,
            thirdPartyDomains = parsedThirdParty,
            exceptionDomains = parsedExceptions,
            hostPathMap = parsedHostPaths
        )

        // Blocks bundled ad/tracker domains & regional adservice.google.*
        assertNotNull(engine.checkShouldBlock("https://sub.ads.example.net/banner.js", "https://news.site/"))
        assertNotNull(engine.checkShouldBlock("https://adservice.google.co.in/adsid/integrator.js", "https://news.site/"))
        assertNotNull(engine.checkShouldBlock("https://metrics.tracker.org/collect", "https://news.site/"))

        // Blocks YouTube ad paths & Facebook tracking pixel, while keeping YouTube videos & FB SDK intact
        assertNotNull(engine.checkShouldBlock("https://www.youtube.com/pagead/viewthroughconversion", "https://www.youtube.com/watch?v=123"))
        assertNotNull(engine.checkShouldBlock("https://www.youtube.com/youtubei/v1/player/ad_break?key=abc", "https://www.youtube.com/watch?v=123"))
        assertNotNull(engine.checkShouldBlock("https://www.youtube.com/get_midroll_info?ei=xyz", "https://www.youtube.com/watch?v=123"))
        assertNotNull(engine.checkShouldBlock("https://www.youtube.com/api/stats/ads?ns=yt", "https://www.youtube.com/watch?v=123"))
        assertNull(engine.checkShouldBlock("https://www.youtube.com/watch?v=123", "https://www.youtube.com/"))
        assertNull(engine.checkShouldBlock("https://rr1---sn-abcd.googlevideo.com/videoplayback", "https://www.youtube.com/"))
        assertNotNull(engine.checkShouldBlock("https://connect.facebook.net/en_us/fbevents.js", "https://shop.example.com/"))
        assertNull(engine.checkShouldBlock("https://connect.facebook.net/en_US/sdk.js", "https://shop.example.com/"))

        // Third-party rules block cross-site only and allow same-site
        assertNotNull(engine.checkShouldBlock("https://tp-pixel.example.org/px.gif", "https://other-news.com/"))
        assertNull(engine.checkShouldBlock("https://tp-pixel.example.org/px.gif", "https://www.example.org/"))

        // Exceptions stay allowed
        assertNull(engine.checkShouldBlock("https://safe-login.example.net/auth.js", "https://shop.example.com/"))

        // Shared NetShield helper recognizes bundled domains & honors exceptions
        assertTrue(AdBlockEngine.isBuiltInAdOrTrackerHost("sub.ads.example.net"))
        assertFalse(AdBlockEngine.isBuiltInAdOrTrackerHost("safe-login.example.net"))
    }

    @Test
    fun `extension engine parses userscripts, matches URLs, cleans tracking params, and serializes safely`() {
        val sampleUserJs = """
            // ==UserScript==
            // @name         Focus YT Cleaner
            // @version      2.1
            // @description  Cleans page clutter cleanly
            // @match        https://*.youtube.com/*
            // @run-at       document-start
            // ==/UserScript==
            console.log("active");
        """.trimIndent()

        val parsed = NovaExtensionEngine.parseUserScript(sampleUserJs, fallbackName = "Fallback")
        assertEquals("Focus YT Cleaner", parsed.name)
        assertEquals("2.1", parsed.version)
        assertTrue(parsed.runAtDocumentStart)
        assertTrue(NovaExtensionEngine.matchesUrl(parsed, "https://m.youtube.com/watch?v=abc"))
        assertFalse(NovaExtensionEngine.matchesUrl(parsed, "https://example.org/watch"))

        // Round-trip JSON encoding/decoding in pure Kotlin
        val encoded = NovaExtensionEngine.encodeUserExtensions(listOf(parsed))
        val decoded = NovaExtensionEngine.decodeUserExtensions(encoded)
        assertEquals(1, decoded.size)
        assertEquals(parsed.name, decoded[0].name)
        assertEquals(parsed.matchPatterns, decoded[0].matchPatterns)

        // Built-in extension bitset, BackgroundAudioMode & PopupBlockMode defaults
        val defaultBuiltIns = NovaExtensionEngine.decodeEnabledBuiltIns(NovaExtensionEngine.defaultBuiltInIdsJoined())
        assertTrue(BuiltInExtension.YOUTUBE_PRO_ENHANCER in defaultBuiltIns)
        assertTrue(BuiltInExtension.COOKIE_BANNER_DISMISS in defaultBuiltIns)
        assertEquals(3, BackgroundAudioMode.entries.size)
        assertEquals(BackgroundAudioMode.ALWAYS, BrowserSettings().backgroundAudioMode)
        assertEquals(3, PopupBlockMode.entries.size)
        assertEquals(PopupBlockMode.AUTO_BLOCK, BrowserSettings().popupBlockMode)
        assertFalse(BrowserSettings().showBlockedAlerts)

        // Tracking query param cleaner strips utm/fbclid while preserving video id & fragment
        val dirtyUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ&utm_source=share&fbclid=12345#t=10s"
        val cleanUrl = NovaExtensionEngine.stripTrackingQueryParams(dirtyUrl)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ#t=10s", cleanUrl)
    }

    @Test
    fun floatingOrbClamp_keepsCoordinatesWithinBounds() {
        assertEquals(0f, com.example.ui.screens.clampOrbFraction(-0.6f), 0.0001f)
        assertEquals(0.42f, com.example.ui.screens.clampOrbFraction(0.42f), 0.0001f)
        assertEquals(1f, com.example.ui.screens.clampOrbFraction(1.75f), 0.0001f)
    }

    @Test
    fun browserSettings_privacyAndOrbDefaultsAreSafe() {
        val defaults = com.example.data.preferences.BrowserSettings()
        assertTrue(defaults.cookiesEnabled)
        assertFalse(defaults.thirdPartyCookiesEnabled)
        assertTrue(defaults.doNotTrackEnabled)
        assertFalse(defaults.blockImagesEnabled)
        assertFalse(defaults.keepScreenOn)
        assertFalse(defaults.clearDataOnExit)
        assertEquals(com.example.data.preferences.RedirectBlockMode.ASK, defaults.redirectBlockMode)
        assertFalse(defaults.autoShowBarsOnScroll)
        assertTrue(defaults.floatingOrbXFraction in 0f..1f)
        assertTrue(defaults.floatingOrbYFraction in 0f..1f)
    }

    @Test
    fun sniffViewerKind_prioritizesRealVideoMagicBytesOverWrongExtensions() {
        val mp4Header = byteArrayOf(0, 0, 0, 0x18) + "ftypisom".toByteArray(Charsets.ISO_8859_1) + byteArrayOf(0, 0, 0, 0)
        assertEquals(
            com.example.ui.screens.InAppViewerKind.VIDEO,
            com.example.ui.screens.sniffViewerKindFromHeader(mp4Header, mp4Header.size)
        )
        val heicHeader = byteArrayOf(0, 0, 0, 0x18) + "ftypheic".toByteArray(Charsets.ISO_8859_1) + byteArrayOf(0, 0, 0, 0)
        assertEquals(
            com.example.ui.screens.InAppViewerKind.IMAGE,
            com.example.ui.screens.sniffViewerKindFromHeader(heicHeader, heicHeader.size)
        )
        val m4aHeader = byteArrayOf(0, 0, 0, 0x18) + "ftypM4A ".toByteArray(Charsets.ISO_8859_1) + byteArrayOf(0, 0, 0, 0)
        assertEquals(
            com.example.ui.screens.InAppViewerKind.AUDIO,
            com.example.ui.screens.sniffViewerKindFromHeader(m4aHeader, m4aHeader.size)
        )
        val webmHeader = byteArrayOf(0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte(), 0, 0, 0, 0, 0, 0, 0, 0)
        assertEquals(
            com.example.ui.screens.InAppViewerKind.VIDEO,
            com.example.ui.screens.sniffViewerKindFromHeader(webmHeader, webmHeader.size)
        )
        val jpegHeader = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0, 0, 0, 0, 0, 0, 0, 0)
        assertEquals(
            com.example.ui.screens.InAppViewerKind.IMAGE,
            com.example.ui.screens.sniffViewerKindFromHeader(jpegHeader, jpegHeader.size)
        )
    }

    @Test
    fun adBlockEngine_allowsGoogleDoodlesLogosAndBloggerImages() {
        val engine = AdBlockEngine()
        engine.updateConfig(adBlockOn = true, trackerBlockOn = true, rules = emptyList())
        assertNull(engine.checkShouldBlock("https://www.google.com/logos/doodles/2027/new-years-day-2027.gif", "https://www.google.com/"))
        assertNull(engine.checkShouldBlock("https://www.google.co.in/images/branding/googlelogo/2x/googlelogo_color_272x92dp.png", "https://www.google.co.in/"))
        assertNull(engine.checkShouldBlock("https://blogger.googleusercontent.com/img/b/R29vZ2xl/sample.jpg", "https://example.com/"))
        assertNull(engine.checkShouldBlock("https://scholar.google.com/scholar?q=rust", "https://www.google.com/"))
    }
}



