package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.engine.BuiltInExtension
import com.example.engine.NovaExtensionEngine
import com.example.engine.NovaUserExtension
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.novaDataStore: DataStore<Preferences> by preferencesDataStore(name = "nova_browser_prefs")

enum class BackgroundAudioMode(val label: String) {
    ASK("Ask"),
    ALWAYS("Always"),
    NEVER("Off")
}

enum class PopupBlockMode(val label: String) {
    ASK("Ask"),
    AUTO_BLOCK("Always Block"),
    OFF("Off")
}

enum class RedirectBlockMode(val label: String) {
    ASK("Ask"),
    ALWAYS_BLOCK("Always"),
    OFF("Off")
}

enum class SearchEngine(
    val displayName: String,
    val searchUrlTemplate: String,
    val homeUrl: String
) {
    GOOGLE("Google", "https://www.google.com/search?q=%s", "https://www.google.com"),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=%s", "https://duckduckgo.com"),
    BING("Bing", "https://www.bing.com/search?q=%s", "https://www.bing.com"),
    BRAVE("Brave Search", "https://search.brave.com/search?q=%s", "https://search.brave.com"),
    YAHOO("Yahoo", "https://search.yahoo.com/search?p=%s", "https://search.yahoo.com")
}

data class BrowserSettings(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val customHomepageUrl: String = "",
    val adBlockEnabled: Boolean = true,
    val trackerBlockEnabled: Boolean = true,
    val httpsOnlyMode: Boolean = false,
    val cookiesEnabled: Boolean = true,
    val thirdPartyCookiesEnabled: Boolean = false,
    val doNotTrackEnabled: Boolean = true,
    val blockImagesEnabled: Boolean = false,
    val keepScreenOn: Boolean = false,
    val clearDataOnExit: Boolean = false,
    val javascriptEnabled: Boolean = true,
    val popupBlockingEnabled: Boolean = true,
    val redirectBlockMode: RedirectBlockMode = RedirectBlockMode.ASK,
    val autoDarkWebsites: Boolean = true,
    val showTopBar: Boolean = true,
    val showBottomBar: Boolean = true,
    val autoShowBarsOnScroll: Boolean = false,
    val floatingOrbXFraction: Float = 0.94f,
    val floatingOrbYFraction: Float = 0.88f,
    val textZoomPercent: Int = 100,
    val allowCameraSites: Boolean = true,
    val allowMicSites: Boolean = true,
    val allowLocationSites: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val siteNotificationSoundId: String = "GLASS_CHIME",
    val incognitoLockEnabled: Boolean = false,
    val incognitoBiometricEnabled: Boolean = true,
    val incognitoPinHash: String = "",
    val incognitoPinSalt: String = "",
    val vpnDnsServer: String = "1.1.1.1",
    val vpnGatewayAddress: String = "",
    val vpnNetShieldEnabled: Boolean = true,
    val vpnDohEnabled: Boolean = true,
    val vpnCountryCode: String = "AUTO",
    val vpnWebRtcGuardEnabled: Boolean = true,
    val downloadFolderName: String = "NovaBrowser",
    val downloadTreeUri: String = "",
    val adsDisabledForever: Boolean = false,
    val backgroundAudioMode: BackgroundAudioMode = BackgroundAudioMode.ALWAYS,
    val popupBlockMode: PopupBlockMode = PopupBlockMode.AUTO_BLOCK,
    val showBlockedAlerts: Boolean = false,
    val enabledBuiltInExtensionsRaw: String = NovaExtensionEngine.defaultBuiltInIdsJoined(),
    val userExtensionsJson: String = "[]"
) {
    val enabledBuiltInExtensions: Set<BuiltInExtension>
        get() = NovaExtensionEngine.decodeEnabledBuiltIns(enabledBuiltInExtensionsRaw)

    val userExtensions: List<NovaUserExtension>
        get() = NovaExtensionEngine.decodeUserExtensions(userExtensionsJson)
}

class BrowserPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val CUSTOM_HOMEPAGE = stringPreferencesKey("custom_homepage")
        val AD_BLOCK_ENABLED = booleanPreferencesKey("ad_block_enabled")
        val TRACKER_BLOCK_ENABLED = booleanPreferencesKey("tracker_block_enabled")
        val HTTPS_ONLY_MODE = booleanPreferencesKey("https_only_mode")
        val COOKIES_ENABLED = booleanPreferencesKey("cookies_enabled")
        val THIRD_PARTY_COOKIES = booleanPreferencesKey("third_party_cookies")
        val DO_NOT_TRACK = booleanPreferencesKey("do_not_track_enabled")
        val BLOCK_IMAGES = booleanPreferencesKey("block_images_enabled")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val CLEAR_DATA_ON_EXIT = booleanPreferencesKey("clear_data_on_exit")
        val JAVASCRIPT_ENABLED = booleanPreferencesKey("javascript_enabled")
        val POPUP_BLOCKING = booleanPreferencesKey("popup_blocking")
        val REDIRECT_BLOCK_MODE = stringPreferencesKey("redirect_block_mode")
        val AUTO_DARK_WEBSITES = booleanPreferencesKey("auto_dark_websites")
        val SHOW_TOP_BAR = booleanPreferencesKey("show_top_bar")
        val SHOW_BOTTOM_BAR = booleanPreferencesKey("show_bottom_bar")
        val AUTO_SHOW_BARS_ON_SCROLL = booleanPreferencesKey("auto_show_bars_on_scroll")
        val FLOATING_ORB_X = floatPreferencesKey("floating_orb_x_fraction")
        val FLOATING_ORB_Y = floatPreferencesKey("floating_orb_y_fraction")
        val TEXT_ZOOM = intPreferencesKey("text_zoom")
        val ALLOW_CAMERA = booleanPreferencesKey("allow_camera")
        val ALLOW_MIC = booleanPreferencesKey("allow_mic")
        val ALLOW_LOCATION = booleanPreferencesKey("allow_location")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val SITE_NOTIFICATION_SOUND = stringPreferencesKey("site_notification_sound")
        val INCOGNITO_LOCK = booleanPreferencesKey("incognito_lock_enabled")
        val INCOGNITO_BIOMETRIC = booleanPreferencesKey("incognito_biometric_enabled")
        val INCOGNITO_PIN_HASH = stringPreferencesKey("incognito_pin_hash")
        val INCOGNITO_PIN_SALT = stringPreferencesKey("incognito_pin_salt")
        val VPN_DNS_SERVER = stringPreferencesKey("vpn_dns_server")
        val VPN_GATEWAY = stringPreferencesKey("vpn_gateway")
        val VPN_NETSHIELD = booleanPreferencesKey("vpn_netshield_enabled")
        val VPN_DOH = booleanPreferencesKey("vpn_doh_enabled")
        val VPN_COUNTRY_CODE = stringPreferencesKey("vpn_country_code")
        val VPN_WEBRTC_GUARD = booleanPreferencesKey("vpn_webrtc_guard")
        val DOWNLOAD_FOLDER_NAME = stringPreferencesKey("download_folder_name")
        val DOWNLOAD_TREE_URI = stringPreferencesKey("download_tree_uri")
        val ADS_DISABLED_FOREVER = booleanPreferencesKey("ads_disabled_forever")
        val BACKGROUND_AUDIO_MODE = stringPreferencesKey("background_audio_mode")
        val POPUP_BLOCK_MODE = stringPreferencesKey("popup_block_mode")
        val SHOW_BLOCKED_ALERTS = booleanPreferencesKey("show_blocked_alerts")
        val BUILTIN_EXTENSIONS = stringPreferencesKey("builtin_extensions")
        val USER_EXTENSIONS_JSON = stringPreferencesKey("user_extensions_json")
    }

    val settingsFlow: Flow<BrowserSettings> = context.novaDataStore.data.map { prefs ->
        BrowserSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { AppThemeMode.valueOf(it) }.getOrNull()
            } ?: AppThemeMode.SYSTEM,
            searchEngine = prefs[Keys.SEARCH_ENGINE]?.let {
                runCatching { SearchEngine.valueOf(it) }.getOrNull()
            } ?: SearchEngine.GOOGLE,
            customHomepageUrl = prefs[Keys.CUSTOM_HOMEPAGE] ?: "",
            adBlockEnabled = prefs[Keys.AD_BLOCK_ENABLED] ?: true,
            trackerBlockEnabled = prefs[Keys.TRACKER_BLOCK_ENABLED] ?: true,
            httpsOnlyMode = prefs[Keys.HTTPS_ONLY_MODE] ?: false,
            cookiesEnabled = prefs[Keys.COOKIES_ENABLED] ?: true,
            thirdPartyCookiesEnabled = prefs[Keys.THIRD_PARTY_COOKIES] ?: false,
            doNotTrackEnabled = prefs[Keys.DO_NOT_TRACK] ?: true,
            blockImagesEnabled = prefs[Keys.BLOCK_IMAGES] ?: false,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: false,
            clearDataOnExit = prefs[Keys.CLEAR_DATA_ON_EXIT] ?: false,
            javascriptEnabled = prefs[Keys.JAVASCRIPT_ENABLED] ?: true,
            popupBlockingEnabled = prefs[Keys.POPUP_BLOCKING] ?: true,
            redirectBlockMode = prefs[Keys.REDIRECT_BLOCK_MODE]?.let {
                runCatching { RedirectBlockMode.valueOf(it) }.getOrNull()
            } ?: RedirectBlockMode.ASK,
            autoDarkWebsites = prefs[Keys.AUTO_DARK_WEBSITES] ?: true,
            showTopBar = prefs[Keys.SHOW_TOP_BAR] ?: true,
            showBottomBar = prefs[Keys.SHOW_BOTTOM_BAR] ?: true,
            autoShowBarsOnScroll = prefs[Keys.AUTO_SHOW_BARS_ON_SCROLL] ?: false,
            floatingOrbXFraction = (prefs[Keys.FLOATING_ORB_X] ?: 0.94f).coerceIn(0f, 1f),
            floatingOrbYFraction = (prefs[Keys.FLOATING_ORB_Y] ?: 0.88f).coerceIn(0f, 1f),
            textZoomPercent = (prefs[Keys.TEXT_ZOOM] ?: 100).coerceIn(75, 200),
            allowCameraSites = prefs[Keys.ALLOW_CAMERA] ?: true,
            allowMicSites = prefs[Keys.ALLOW_MIC] ?: true,
            allowLocationSites = prefs[Keys.ALLOW_LOCATION] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: false,
            siteNotificationSoundId = prefs[Keys.SITE_NOTIFICATION_SOUND] ?: "GLASS_CHIME",
            incognitoLockEnabled = prefs[Keys.INCOGNITO_LOCK] ?: false,
            incognitoBiometricEnabled = prefs[Keys.INCOGNITO_BIOMETRIC] ?: true,
            incognitoPinHash = prefs[Keys.INCOGNITO_PIN_HASH] ?: "",
            incognitoPinSalt = prefs[Keys.INCOGNITO_PIN_SALT] ?: "",
            vpnDnsServer = prefs[Keys.VPN_DNS_SERVER] ?: "1.1.1.1",
            vpnGatewayAddress = prefs[Keys.VPN_GATEWAY] ?: "",
            vpnNetShieldEnabled = prefs[Keys.VPN_NETSHIELD] ?: true,
            vpnDohEnabled = prefs[Keys.VPN_DOH] ?: true,
            vpnCountryCode = prefs[Keys.VPN_COUNTRY_CODE] ?: "AUTO",
            vpnWebRtcGuardEnabled = prefs[Keys.VPN_WEBRTC_GUARD] ?: true,
            downloadFolderName = prefs[Keys.DOWNLOAD_FOLDER_NAME]?.ifBlank { null } ?: "NovaBrowser",
            downloadTreeUri = prefs[Keys.DOWNLOAD_TREE_URI] ?: "",
            adsDisabledForever = prefs[Keys.ADS_DISABLED_FOREVER] ?: false,
            backgroundAudioMode = prefs[Keys.BACKGROUND_AUDIO_MODE]?.let {
                runCatching { BackgroundAudioMode.valueOf(it) }.getOrNull()
            } ?: BackgroundAudioMode.ALWAYS,
            popupBlockMode = prefs[Keys.POPUP_BLOCK_MODE]?.let {
                runCatching { PopupBlockMode.valueOf(it) }.getOrNull()
            } ?: if (prefs[Keys.POPUP_BLOCKING] == false) PopupBlockMode.OFF else PopupBlockMode.AUTO_BLOCK,
            showBlockedAlerts = prefs[Keys.SHOW_BLOCKED_ALERTS] ?: false,
            enabledBuiltInExtensionsRaw = prefs[Keys.BUILTIN_EXTENSIONS]
                ?: NovaExtensionEngine.defaultBuiltInIdsJoined(),
            userExtensionsJson = prefs[Keys.USER_EXTENSIONS_JSON] ?: "[]"
        )
    }

    suspend fun updateThemeMode(mode: AppThemeMode) {
        context.novaDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateSearchEngine(engine: SearchEngine) {
        context.novaDataStore.edit { it[Keys.SEARCH_ENGINE] = engine.name }
    }

    suspend fun updateCustomHomepage(url: String) {
        context.novaDataStore.edit { it[Keys.CUSTOM_HOMEPAGE] = url.trim() }
    }

    suspend fun setAdBlockEnabled(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.AD_BLOCK_ENABLED] = enabled }
    }

    suspend fun setTrackerBlockEnabled(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.TRACKER_BLOCK_ENABLED] = enabled }
    }

    suspend fun setHttpsOnlyMode(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.HTTPS_ONLY_MODE] = enabled }
    }

    suspend fun setCookiesEnabled(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.COOKIES_ENABLED] = enabled }
    }

    suspend fun setThirdPartyCookiesEnabled(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.THIRD_PARTY_COOKIES] = enabled }
    }

    suspend fun setDoNotTrackEnabled(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.DO_NOT_TRACK] = enabled }
    }

    suspend fun setBlockImagesEnabled(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.BLOCK_IMAGES] = enabled }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setClearDataOnExit(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.CLEAR_DATA_ON_EXIT] = enabled }
    }

    suspend fun setJavaScriptEnabled(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.JAVASCRIPT_ENABLED] = enabled }
    }

    suspend fun setPopupBlockingEnabled(enabled: Boolean) {
        context.novaDataStore.edit {
            it[Keys.POPUP_BLOCKING] = enabled
            it[Keys.POPUP_BLOCK_MODE] = if (enabled) PopupBlockMode.AUTO_BLOCK.name else PopupBlockMode.OFF.name
        }
    }

    suspend fun setPopupBlockMode(mode: PopupBlockMode) {
        context.novaDataStore.edit {
            it[Keys.POPUP_BLOCK_MODE] = mode.name
            it[Keys.POPUP_BLOCKING] = mode != PopupBlockMode.OFF
        }
    }

    suspend fun setRedirectBlockMode(mode: RedirectBlockMode) {
        context.novaDataStore.edit { it[Keys.REDIRECT_BLOCK_MODE] = mode.name }
    }

    suspend fun setShowBlockedAlerts(show: Boolean) {
        context.novaDataStore.edit { it[Keys.SHOW_BLOCKED_ALERTS] = show }
    }

    suspend fun setAutoDarkWebsites(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.AUTO_DARK_WEBSITES] = enabled }
    }

    suspend fun setShowTopBar(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.SHOW_TOP_BAR] = enabled }
    }

    suspend fun setShowBottomBar(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.SHOW_BOTTOM_BAR] = enabled }
    }

    suspend fun setAutoShowBarsOnScroll(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.AUTO_SHOW_BARS_ON_SCROLL] = enabled }
    }

    suspend fun setFloatingOrbPosition(xFraction: Float, yFraction: Float) {
        context.novaDataStore.edit {
            it[Keys.FLOATING_ORB_X] = xFraction.coerceIn(0f, 1f)
            it[Keys.FLOATING_ORB_Y] = yFraction.coerceIn(0f, 1f)
        }
    }

    suspend fun setTextZoomPercent(zoom: Int) {
        context.novaDataStore.edit { it[Keys.TEXT_ZOOM] = zoom.coerceIn(75, 200) }
    }

    suspend fun setAllowCameraSites(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.ALLOW_CAMERA] = enabled }
    }

    suspend fun setAllowMicSites(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.ALLOW_MIC] = enabled }
    }

    suspend fun setAllowLocationSites(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.ALLOW_LOCATION] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.NOTIFICATIONS] = enabled }
    }

    suspend fun setSiteNotificationSound(soundId: String) {
        context.novaDataStore.edit { it[Keys.SITE_NOTIFICATION_SOUND] = soundId }
    }

    suspend fun setIncognitoBiometricEnabled(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.INCOGNITO_BIOMETRIC] = enabled }
    }

    suspend fun setIncognitoPin(hash: String, salt: String) {
        context.novaDataStore.edit {
            it[Keys.INCOGNITO_PIN_HASH] = hash
            it[Keys.INCOGNITO_PIN_SALT] = salt
            it[Keys.INCOGNITO_LOCK] = true
        }
    }

    suspend fun clearIncognitoPin() {
        context.novaDataStore.edit {
            it[Keys.INCOGNITO_PIN_HASH] = ""
            it[Keys.INCOGNITO_PIN_SALT] = ""
            it[Keys.INCOGNITO_LOCK] = false
        }
    }

    suspend fun setVpnDnsServer(dns: String) {
        context.novaDataStore.edit { it[Keys.VPN_DNS_SERVER] = dns.trim() }
    }

    suspend fun setVpnGatewayAddress(address: String) {
        context.novaDataStore.edit { it[Keys.VPN_GATEWAY] = address.trim() }
    }

    suspend fun setVpnNetShieldEnabled(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.VPN_NETSHIELD] = enabled }
    }

    suspend fun setVpnDohEnabled(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.VPN_DOH] = enabled }
    }

    suspend fun setVpnCountryCode(countryCode: String) {
        context.novaDataStore.edit { it[Keys.VPN_COUNTRY_CODE] = countryCode.trim().uppercase().ifBlank { "AUTO" } }
    }

    suspend fun setVpnWebRtcGuardEnabled(enabled: Boolean) {
        context.novaDataStore.edit { it[Keys.VPN_WEBRTC_GUARD] = enabled }
    }

    suspend fun setDownloadFolder(folderName: String, treeUri: String) {
        context.novaDataStore.edit {
            it[Keys.DOWNLOAD_FOLDER_NAME] = folderName.ifBlank { "NovaBrowser" }
            it[Keys.DOWNLOAD_TREE_URI] = treeUri
        }
    }

    suspend fun setAdsDisabledForever(disabled: Boolean) {
        context.novaDataStore.edit { it[Keys.ADS_DISABLED_FOREVER] = disabled }
    }

    suspend fun setBackgroundAudioMode(mode: BackgroundAudioMode) {
        context.novaDataStore.edit { it[Keys.BACKGROUND_AUDIO_MODE] = mode.name }
    }

    suspend fun setEnabledBuiltInExtensionsRaw(raw: String) {
        context.novaDataStore.edit { it[Keys.BUILTIN_EXTENSIONS] = raw }
    }

    suspend fun setUserExtensionsJson(json: String) {
        context.novaDataStore.edit { it[Keys.USER_EXTENSIONS_JSON] = json }
    }
}
