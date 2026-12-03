package com.example.vpn

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.os.IBinder
import androidx.core.content.ContextCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.engine.GitHubUpdateChecker
import okhttp3.OkHttpClient
import okhttp3.Request
import org.torproject.jni.TorService
import java.io.File
import java.io.FileOutputStream
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

enum class OnionVpnStatus {
    DISCONNECTED,
    BOOTSTRAPPING,
    CONNECTED,
    SWITCHING_COUNTRY,
    ERROR
}

data class VpnCountryNode(
    val code: String,
    val name: String,
    val flagEmoji: String,
    val region: String,
    val activeExitCount: Int = 0
)

data class OnionVpnRuntimeState(
    val status: OnionVpnStatus = OnionVpnStatus.DISCONNECTED,
    val selectedCountryCode: String = AUTO_COUNTRY_CODE,
    val selectedCountryName: String = "Auto (Fastest)",
    val selectedCountryFlag: String = "🌐",
    val bootstrapPercent: Int = 0,
    val statusDetail: String = "Disconnected. Select any country and tap Connect for encrypted 3-hop privacy routing.",
    val socksPort: Int = -1,
    val httpTunnelPort: Int = -1,
    val webViewProxyActive: Boolean = false,
    val webrtcGuardEnabled: Boolean = true,
    val connectedSinceMs: Long? = null,
    val circuitsBuiltCount: Int = 0,
    val exitCountries: List<VpnCountryNode> = defaultCountryCatalog(),
    val isRefreshingCountries: Boolean = false
) {
    val isConnected: Boolean
        get() = status == OnionVpnStatus.CONNECTED || status == OnionVpnStatus.SWITCHING_COUNTRY

    val isBusy: Boolean
        get() = status == OnionVpnStatus.BOOTSTRAPPING || status == OnionVpnStatus.SWITCHING_COUNTRY
}

const val AUTO_COUNTRY_CODE = "AUTO"

object OnionVpnStateHolder {
    private val _state = MutableStateFlow(OnionVpnRuntimeState())
    val state: StateFlow<OnionVpnRuntimeState> = _state.asStateFlow()

    fun update(transform: (OnionVpnRuntimeState) -> OnionVpnRuntimeState) {
        _state.value = transform(_state.value)
    }

    fun isConnected(): Boolean = _state.value.isConnected

    fun isBootstrappingOrSwitching(): Boolean = _state.value.isBusy

    fun shouldGuardWebRtc(): Boolean {
        val current = _state.value
        return current.webrtcGuardEnabled &&
            (current.status == OnionVpnStatus.CONNECTED ||
                current.status == OnionVpnStatus.BOOTSTRAPPING ||
                current.status == OnionVpnStatus.SWITCHING_COUNTRY)
    }

    fun activeHttpProxy(): Proxy? {
        val current = _state.value
        return if (current.isConnected && current.httpTunnelPort > 0) {
            Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", current.httpTunnelPort))
        } else {
            null
        }
    }
}

fun normalizeCountryCode(raw: String?): String {
    val clean = raw.orEmpty().trim().uppercase(Locale.US)
    if (clean.isBlank() || clean == AUTO_COUNTRY_CODE) return AUTO_COUNTRY_CODE
    return if (clean.length == 2 && clean.all { it in 'A'..'Z' }) clean else AUTO_COUNTRY_CODE
}

fun countryCodeToFlagEmoji(code: String): String {
    val normalized = normalizeCountryCode(code)
    if (normalized == AUTO_COUNTRY_CODE) return "🌐"
    val first = Character.codePointAt(normalized, 0) - 'A'.code + 0x1F1E6
    val second = Character.codePointAt(normalized, 1) - 'A'.code + 0x1F1E6
    return String(Character.toChars(first)) + String(Character.toChars(second))
}

fun regionForCountryCode(code: String): String {
    return when (normalizeCountryCode(code)) {
        AUTO_COUNTRY_CODE -> "Recommended"
        "US", "CA", "BR", "MX", "CL", "PE", "PA", "VG" -> "Americas"
        "NL", "DE", "SE", "AT", "FR", "RO", "NO", "CH", "FI", "IT", "GB", "PL",
        "LU", "DK", "IS", "CZ", "BG", "HU", "UA", "ES", "MD", "BA", "RS", "HR",
        "IE", "BE", "PT", "GR", "LV", "LT", "EE", "SK", "SI" -> "Europe"
        "SG", "HK", "JP", "AU", "IN", "TW", "MY", "VN", "ID", "KR", "NZ", "TH", "PH" -> "Asia-Pacific"
        else -> "Global"
    }
}

fun buildTorrcContent(
    geoIpFilePath: String,
    geoIp6FilePath: String,
    countryCode: String
): String {
    val normalized = normalizeCountryCode(countryCode)
    return buildString {
        appendLine("AvoidDiskWrites 1")
        appendLine("KeepalivePeriod 60")
        appendLine("LearnCircuitBuildTimeout 1")
        appendLine("CircuitBuildTimeout 30")
        if (geoIpFilePath.isNotBlank()) {
            appendLine("GeoIPFile $geoIpFilePath")
        }
        if (geoIp6FilePath.isNotBlank()) {
            appendLine("GeoIPv6File $geoIp6FilePath")
        }
        if (normalized != AUTO_COUNTRY_CODE) {
            appendLine("ExitNodes {$normalized}")
            appendLine("StrictNodes 1")
        } else {
            appendLine("StrictNodes 0")
        }
    }
}

fun parseBootstrapProgress(statusLine: String?): Pair<Int, String> {
    if (statusLine.isNullOrBlank()) return 0 to ""
    val progressMatch = Regex("""PROGRESS=(\d+)""").find(statusLine)
    val percent = progressMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 100) ?: 0
    val summaryMatch = Regex("""SUMMARY="([^"]*)"""").find(statusLine)
    val summary = summaryMatch?.groupValues?.getOrNull(1).orEmpty().trim()
    return percent to summary
}

fun parseListenerPort(rawInfo: String?): Int {
    if (rawInfo.isNullOrBlank()) return -1
    val colonIdx = rawInfo.lastIndexOf(':')
    if (colonIdx < 0 || colonIdx + 1 >= rawInfo.length) return -1
    val portToken = rawInfo.substring(colonIdx + 1).trim().trim('"')
    return portToken.toIntOrNull()?.takeIf { it in 1..65535 } ?: -1
}

fun parseOnionooCountriesJson(
    jsonBody: String,
    fallbackCatalog: List<VpnCountryNode> = defaultCountryCatalog()
): List<VpnCountryNode> {
    val root = GitHubUpdateChecker.parseJsonObject(jsonBody) ?: return fallbackCatalog
    val relays = root["relays"] as? List<*> ?: return fallbackCatalog

    val counts = LinkedHashMap<String, Int>()
    val names = LinkedHashMap<String, String>()
    for (item in relays) {
        val relay = item as? Map<*, *> ?: continue
        val code = normalizeCountryCode(relay["country"] as? String)
        if (code == AUTO_COUNTRY_CODE) continue
        counts[code] = (counts[code] ?: 0) + 1
        val rawName = (relay["country_name"] as? String).orEmpty().trim()
        if (rawName.isNotBlank() && !names.containsKey(code)) {
            names[code] = shortenCountryName(code, rawName)
        }
    }
    if (counts.isEmpty()) return fallbackCatalog

    val totalExits = counts.values.sum()
    val fallbackMap = fallbackCatalog.associateBy { it.code }
    val dynamicNodes = counts.entries
        .sortedByDescending { it.value }
        .map { (code, count) ->
            val fallback = fallbackMap[code]
            val resolvedName = fallback?.name ?: names[code] ?: Locale("", code).displayCountry.ifBlank { code }
            VpnCountryNode(
                code = code,
                name = resolvedName,
                flagEmoji = countryCodeToFlagEmoji(code),
                region = regionForCountryCode(code),
                activeExitCount = count
            )
        }

    return buildList {
        add(
            VpnCountryNode(
                code = AUTO_COUNTRY_CODE,
                name = "Auto (Fastest)",
                flagEmoji = "🌐",
                region = "Recommended",
                activeExitCount = totalExits
            )
        )
        addAll(dynamicNodes)
    }
}

private fun shortenCountryName(code: String, rawName: String): String {
    return when (code) {
        "US" -> "United States"
        "GB" -> "United Kingdom"
        "MD" -> "Moldova"
        "VN" -> "Vietnam"
        "TW" -> "Taiwan"
        "KR" -> "South Korea"
        else -> rawName
    }
}

fun defaultCountryCatalog(): List<VpnCountryNode> = listOf(
    VpnCountryNode(AUTO_COUNTRY_CODE, "Auto (Fastest)", "🌐", "Recommended", 2800),
    VpnCountryNode("US", "United States", countryCodeToFlagEmoji("US"), "Americas", 1068),
    VpnCountryNode("NL", "Netherlands", countryCodeToFlagEmoji("NL"), "Europe", 660),
    VpnCountryNode("DE", "Germany", countryCodeToFlagEmoji("DE"), "Europe", 389),
    VpnCountryNode("SE", "Sweden", countryCodeToFlagEmoji("SE"), "Europe", 169),
    VpnCountryNode("AT", "Austria", countryCodeToFlagEmoji("AT"), "Europe", 123),
    VpnCountryNode("FR", "France", countryCodeToFlagEmoji("FR"), "Europe", 65),
    VpnCountryNode("RO", "Romania", countryCodeToFlagEmoji("RO"), "Europe", 61),
    VpnCountryNode("NO", "Norway", countryCodeToFlagEmoji("NO"), "Europe", 40),
    VpnCountryNode("CH", "Switzerland", countryCodeToFlagEmoji("CH"), "Europe", 26),
    VpnCountryNode("LU", "Luxembourg", countryCodeToFlagEmoji("LU"), "Europe", 14),
    VpnCountryNode("FI", "Finland", countryCodeToFlagEmoji("FI"), "Europe", 14),
    VpnCountryNode("DK", "Denmark", countryCodeToFlagEmoji("DK"), "Europe", 13),
    VpnCountryNode("IT", "Italy", countryCodeToFlagEmoji("IT"), "Europe", 13),
    VpnCountryNode("CZ", "Czechia", countryCodeToFlagEmoji("CZ"), "Europe", 11),
    VpnCountryNode("BG", "Bulgaria", countryCodeToFlagEmoji("BG"), "Europe", 11),
    VpnCountryNode("UA", "Ukraine", countryCodeToFlagEmoji("UA"), "Europe", 11),
    VpnCountryNode("ZA", "South Africa", countryCodeToFlagEmoji("ZA"), "Global", 11),
    VpnCountryNode("GB", "United Kingdom", countryCodeToFlagEmoji("GB"), "Europe", 10),
    VpnCountryNode("IS", "Iceland", countryCodeToFlagEmoji("IS"), "Europe", 10),
    VpnCountryNode("PL", "Poland", countryCodeToFlagEmoji("PL"), "Europe", 9),
    VpnCountryNode("SG", "Singapore", countryCodeToFlagEmoji("SG"), "Asia-Pacific", 8),
    VpnCountryNode("HK", "Hong Kong", countryCodeToFlagEmoji("HK"), "Asia-Pacific", 7),
    VpnCountryNode("HU", "Hungary", countryCodeToFlagEmoji("HU"), "Europe", 6),
    VpnCountryNode("CA", "Canada", countryCodeToFlagEmoji("CA"), "Americas", 4),
    VpnCountryNode("MY", "Malaysia", countryCodeToFlagEmoji("MY"), "Asia-Pacific", 4),
    VpnCountryNode("AU", "Australia", countryCodeToFlagEmoji("AU"), "Asia-Pacific", 3),
    VpnCountryNode("ES", "Spain", countryCodeToFlagEmoji("ES"), "Europe", 3),
    VpnCountryNode("TW", "Taiwan", countryCodeToFlagEmoji("TW"), "Asia-Pacific", 3),
    VpnCountryNode("VN", "Vietnam", countryCodeToFlagEmoji("VN"), "Asia-Pacific", 3),
    VpnCountryNode("ID", "Indonesia", countryCodeToFlagEmoji("ID"), "Asia-Pacific", 3),
    VpnCountryNode("JP", "Japan", countryCodeToFlagEmoji("JP"), "Asia-Pacific", 2),
    VpnCountryNode("IN", "India", countryCodeToFlagEmoji("IN"), "Asia-Pacific", 1)
)

class OnionVpnManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var torService: TorService? = null

    @Volatile
    private var isBound = false

    @Volatile
    private var receiverRegistered = false

    private var bootstrapPollJob: Job? = null
    private var connectTimeoutJob: Job? = null

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as? TorService.LocalBinder ?: return
            torService = binder.getService()
            startBootstrapPolling()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            torService = null
            isBound = false
            clearWebViewProxy()
            OnionVpnStateHolder.update {
                it.copy(
                    status = OnionVpnStatus.DISCONNECTED,
                    bootstrapPercent = 0,
                    socksPort = -1,
                    httpTunnelPort = -1,
                    webViewProxyActive = false,
                    connectedSinceMs = null,
                    statusDetail = "Multi-country tunnel stopped."
                )
            }
        }
    }

    private val torStatusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            when (intent.action) {
                TorService.ACTION_STATUS -> {
                    val status = intent.getStringExtra(TorService.EXTRA_STATUS).orEmpty()
                    handleTorBroadcastStatus(status)
                }
                TorService.ACTION_ERROR -> {
                    val errorMsg = intent.getStringExtra(Intent.EXTRA_TEXT)
                        ?: "Encrypted tunnel failed to start."
                    handleConnectionFailure(errorMsg)
                }
            }
        }
    }

    fun setSelectedCountry(countryCode: String) {
        val node = findCountryNode(countryCode)
        OnionVpnStateHolder.update {
            it.copy(
                selectedCountryCode = node.code,
                selectedCountryName = node.name,
                selectedCountryFlag = node.flagEmoji
            )
        }
    }

    fun setWebRtcGuardEnabled(enabled: Boolean) {
        OnionVpnStateHolder.update { it.copy(webrtcGuardEnabled = enabled) }
    }

    fun connect(countryCode: String, webrtcGuardEnabled: Boolean) {
        val node = findCountryNode(countryCode)
        if (OnionVpnStateHolder.isConnected()) {
            switchCountry(node.code)
            return
        }
        if (OnionVpnStateHolder.isBootstrappingOrSwitching()) {
            return
        }

        bootstrapPollJob?.cancel()
        connectTimeoutJob?.cancel()

        OnionVpnStateHolder.update {
            it.copy(
                status = OnionVpnStatus.BOOTSTRAPPING,
                selectedCountryCode = node.code,
                selectedCountryName = node.name,
                selectedCountryFlag = node.flagEmoji,
                webrtcGuardEnabled = webrtcGuardEnabled,
                bootstrapPercent = 5,
                statusDetail = "Preparing encrypted ${node.name} circuit..."
            )
        }

        scope.launch {
            val prepResult = withContext(Dispatchers.IO) {
                runCatching {
                    val (geoIp, geoIp6) = ensureGeoIpFiles()
                    val torrcFile = TorService.getTorrc(appContext)
                    torrcFile.parentFile?.mkdirs()
                    torrcFile.writeText(
                        buildTorrcContent(
                            geoIpFilePath = geoIp.absolutePath,
                            geoIp6FilePath = geoIp6.absolutePath,
                            countryCode = node.code
                        )
                    )
                }
            }

            if (prepResult.isFailure) {
                handleConnectionFailure(
                    prepResult.exceptionOrNull()?.localizedMessage
                        ?: "Could not prepare GeoIP country database."
                )
                return@launch
            }

            registerStatusReceiver()
            startConnectWatchdog()

            val intent = Intent(appContext, TorService::class.java)
            if (isBound) {
                runCatching { appContext.unbindService(serviceConnection) }
                isBound = false
            }
            val bound = runCatching {
                appContext.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
            }.getOrDefault(false)

            if (!bound) {
                handleConnectionFailure("Android refused to bind internal Onion VPN service.")
                return@launch
            }
            isBound = true
        }
    }

    fun switchCountry(countryCode: String) {
        val node = findCountryNode(countryCode)
        val current = OnionVpnStateHolder.state.value
        if (!current.isConnected) {
            connect(node.code, current.webrtcGuardEnabled)
            return
        }

        OnionVpnStateHolder.update {
            it.copy(
                status = OnionVpnStatus.SWITCHING_COUNTRY,
                selectedCountryCode = node.code,
                selectedCountryName = node.name,
                selectedCountryFlag = node.flagEmoji,
                statusDetail = "Switching exit route to ${node.flagEmoji} ${node.name}..."
            )
        }

        scope.launch {
            val switchResult = withContext(Dispatchers.IO) {
                runCatching {
                    val (geoIp, geoIp6) = ensureGeoIpFiles()
                    val torrcFile = TorService.getTorrc(appContext)
                    torrcFile.writeText(
                        buildTorrcContent(
                            geoIpFilePath = geoIp.absolutePath,
                            geoIp6FilePath = geoIp6.absolutePath,
                            countryCode = node.code
                        )
                    )
                    val control = torService?.torControlConnection
                        ?: error("Tunnel control connection unavailable")
                    if (node.code == AUTO_COUNTRY_CODE) {
                        control.resetConf(listOf("ExitNodes", "StrictNodes"))
                    } else {
                        control.setConf(
                            mapOf(
                                "ExitNodes" to "{${node.code}}",
                                "StrictNodes" to "1"
                            )
                        )
                    }
                    control.signal("NEWNYM")
                    delay(1200L)
                }
            }

            if (switchResult.isFailure) {
                // Rebind cleanly if control socket was closed
                disconnectInternal(clearState = false)
                connect(node.code, OnionVpnStateHolder.state.value.webrtcGuardEnabled)
                return@launch
            }

            val socks = resolveSocksPort()
            val httpPort = resolveHttpTunnelPort()
            if (socks > 0) {
                applyWebViewProxy(socks)
            }
            OnionVpnStateHolder.update {
                it.copy(
                    status = OnionVpnStatus.CONNECTED,
                    selectedCountryCode = node.code,
                    selectedCountryName = node.name,
                    selectedCountryFlag = node.flagEmoji,
                    socksPort = socks,
                    httpTunnelPort = httpPort,
                    circuitsBuiltCount = it.circuitsBuiltCount + 1,
                    statusDetail = "Encrypted 3-hop tunnel active via ${node.flagEmoji} ${node.name}. WebView & Downloads routed."
                )
            }
        }
    }

    fun newIdentity() {
        val current = OnionVpnStateHolder.state.value
        if (!current.isConnected) return
        OnionVpnStateHolder.update {
            it.copy(
                status = OnionVpnStatus.SWITCHING_COUNTRY,
                statusDetail = "Rotating circuit for a fresh ${current.selectedCountryName} IP..."
            )
        }
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val control = torService?.torControlConnection
                        ?: error("Tunnel control connection unavailable")
                    control.signal("NEWNYM")
                    delay(1000L)
                }
            }
            if (result.isFailure) {
                handleConnectionFailure("Circuit rotation failed. Tap Connect to restart.")
                return@launch
            }
            val socks = resolveSocksPort()
            if (socks > 0) applyWebViewProxy(socks)
            OnionVpnStateHolder.update {
                it.copy(
                    status = OnionVpnStatus.CONNECTED,
                    circuitsBuiltCount = it.circuitsBuiltCount + 1,
                    statusDetail = "Fresh ${it.selectedCountryFlag} ${it.selectedCountryName} circuit active."
                )
            }
        }
    }

    fun disconnect() {
        disconnectInternal(clearState = true)
    }

    fun refreshCountries() {
        if (OnionVpnStateHolder.state.value.isRefreshingCountries) return
        OnionVpnStateHolder.update { it.copy(isRefreshingCountries = true) }
        scope.launch {
            val updated = withContext(Dispatchers.IO) {
                runCatching {
                    val builder = OkHttpClient.Builder()
                        .connectTimeout(8, TimeUnit.SECONDS)
                        .readTimeout(12, TimeUnit.SECONDS)
                    OnionVpnStateHolder.activeHttpProxy()?.let { builder.proxy(it) }
                    val client = builder.build()
                    val req = Request.Builder()
                        .url("https://onionoo.torproject.org/details?running=true&flag=Exit&fields=country,country_name&limit=3500")
                        .header("User-Agent", "NovaBrowser-Android")
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) error("HTTP ${resp.code}")
                        parseOnionooCountriesJson(resp.body?.string().orEmpty())
                    }
                }.getOrNull()
            }
            OnionVpnStateHolder.update { current ->
                val list = updated ?: current.exitCountries
                val selected = list.firstOrNull { it.code == current.selectedCountryCode }
                current.copy(
                    exitCountries = list,
                    selectedCountryName = selected?.name ?: current.selectedCountryName,
                    selectedCountryFlag = selected?.flagEmoji ?: current.selectedCountryFlag,
                    isRefreshingCountries = false
                )
            }
        }
    }

    fun shutdown() {
        disconnectInternal(clearState = true)
        scope.cancel()
    }

    private fun disconnectInternal(clearState: Boolean) {
        bootstrapPollJob?.cancel()
        connectTimeoutJob?.cancel()
        clearWebViewProxy()
        unregisterStatusReceiver()
        if (isBound) {
            runCatching { appContext.unbindService(serviceConnection) }
            isBound = false
        }
        runCatching { appContext.stopService(Intent(appContext, TorService::class.java)) }
        torService = null
        if (clearState) {
            OnionVpnStateHolder.update {
                it.copy(
                    status = OnionVpnStatus.DISCONNECTED,
                    bootstrapPercent = 0,
                    socksPort = -1,
                    httpTunnelPort = -1,
                    webViewProxyActive = false,
                    connectedSinceMs = null,
                    statusDetail = "Disconnected. Select any country and tap Connect for encrypted 3-hop privacy routing."
                )
            }
        }
    }

    private fun handleTorBroadcastStatus(status: String) {
        when (status) {
            TorService.STATUS_STARTING -> {
                OnionVpnStateHolder.update {
                    if (it.status == OnionVpnStatus.DISCONNECTED) it else it.copy(
                        status = OnionVpnStatus.BOOTSTRAPPING,
                        statusDetail = "Connecting to ${it.selectedCountryFlag} ${it.selectedCountryName} relays..."
                    )
                }
            }
            TorService.STATUS_ON -> {
                finalizeConnectedState()
            }
            TorService.STATUS_STOPPING, TorService.STATUS_OFF -> {
                if (OnionVpnStateHolder.state.value.status != OnionVpnStatus.ERROR) {
                    clearWebViewProxy()
                    OnionVpnStateHolder.update {
                        it.copy(
                            status = OnionVpnStatus.DISCONNECTED,
                            bootstrapPercent = 0,
                            socksPort = -1,
                            httpTunnelPort = -1,
                            webViewProxyActive = false,
                            connectedSinceMs = null,
                            statusDetail = "Multi-country tunnel disconnected."
                        )
                    }
                }
            }
        }
    }

    private fun startBootstrapPolling() {
        bootstrapPollJob?.cancel()
        bootstrapPollJob = scope.launch {
            while (isActive) {
                val svc = torService ?: break
                val info = withContext(Dispatchers.IO) {
                    runCatching { svc.getInfo("status/bootstrap-phase") }.getOrNull()
                }
                val (pct, summary) = parseBootstrapProgress(info)
                val socks = resolveSocksPort()
                val httpPort = resolveHttpTunnelPort()
                if (pct > 0) {
                    OnionVpnStateHolder.update { current ->
                        if (current.status == OnionVpnStatus.BOOTSTRAPPING) {
                            val desc = if (summary.isNotBlank()) summary else "Building encrypted circuit"
                            current.copy(
                                bootstrapPercent = maxOf(current.bootstrapPercent, pct),
                                socksPort = if (socks > 0) socks else current.socksPort,
                                httpTunnelPort = if (httpPort > 0) httpPort else current.httpTunnelPort,
                                statusDetail = "${maxOf(current.bootstrapPercent, pct)}% · $desc (${current.selectedCountryFlag} ${current.selectedCountryName})"
                            )
                        } else {
                            current
                        }
                    }
                }
                if (pct >= 100 && socks > 0) {
                    finalizeConnectedState()
                    break
                }
                delay(450L)
            }
        }
    }

    private fun startConnectWatchdog() {
        connectTimeoutJob?.cancel()
        connectTimeoutJob = scope.launch {
            delay(45_000L)
            val current = OnionVpnStateHolder.state.value
            if (current.status == OnionVpnStatus.BOOTSTRAPPING) {
                handleConnectionFailure(
                    "Timed out reaching ${current.selectedCountryName} relays. Try Auto (Fastest) or a high-capacity country like Germany, Netherlands, or USA."
                )
            }
        }
    }

    private fun finalizeConnectedState() {
        bootstrapPollJob?.cancel()
        connectTimeoutJob?.cancel()
        scope.launch {
            val currentState = OnionVpnStateHolder.state.value
            if (currentState.status == OnionVpnStatus.CONNECTED &&
                currentState.socksPort > 0 &&
                currentState.webViewProxyActive
            ) {
                return@launch
            }
            val (socks, httpPort) = withContext(Dispatchers.IO) {
                resolveSocksPort() to resolveHttpTunnelPort()
            }
            if (socks <= 0) {
                handleConnectionFailure("Tunnel bootstrapped, but local SOCKS5 listener did not open.")
                return@launch
            }
            val proxyApplied = applyWebViewProxy(socks)
            OnionVpnStateHolder.update { current ->
                current.copy(
                    status = OnionVpnStatus.CONNECTED,
                    bootstrapPercent = 100,
                    socksPort = socks,
                    httpTunnelPort = httpPort,
                    webViewProxyActive = proxyApplied,
                    connectedSinceMs = current.connectedSinceMs ?: System.currentTimeMillis(),
                    circuitsBuiltCount = current.circuitsBuiltCount + 1,
                    statusDetail = if (proxyApplied) {
                        "Encrypted 3-hop tunnel active via ${current.selectedCountryFlag} ${current.selectedCountryName}. WebView & Downloads routed."
                    } else {
                        "Tunnel active on SOCKS5 :$socks, but Android WebView ProxyOverride is unsupported on this device WebView."
                    }
                )
            }
        }
    }

    private fun handleConnectionFailure(message: String) {
        disconnectInternal(clearState = false)
        OnionVpnStateHolder.update {
            it.copy(
                status = OnionVpnStatus.ERROR,
                bootstrapPercent = 0,
                socksPort = -1,
                httpTunnelPort = -1,
                webViewProxyActive = false,
                connectedSinceMs = null,
                statusDetail = message
            )
        }
    }

    private fun resolveSocksPort(): Int {
        val svc = torService ?: return -1
        val direct = runCatching { svc.socksPort }.getOrDefault(-1)
        if (direct > 0) return direct
        return parseListenerPort(runCatching { svc.getInfo("net/listeners/socks") }.getOrNull())
    }

    private fun resolveHttpTunnelPort(): Int {
        val svc = torService ?: return -1
        val direct = runCatching { svc.httpTunnelPort }.getOrDefault(-1)
        if (direct > 0) return direct
        return parseListenerPort(runCatching { svc.getInfo("net/listeners/httptunnel") }.getOrNull())
    }

    private fun applyWebViewProxy(socksPort: Int): Boolean {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            return false
        }
        return runCatching {
            val config = ProxyConfig.Builder()
                .addProxyRule("socks5://127.0.0.1:$socksPort", ProxyConfig.MATCH_ALL_SCHEMES)
                .build()
            ProxyController.getInstance().setProxyOverride(
                config,
                ContextCompat.getMainExecutor(appContext)
            ) {}
            true
        }.getOrDefault(false)
    }

    private fun clearWebViewProxy() {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) return
        runCatching {
            ProxyController.getInstance().clearProxyOverride(
                ContextCompat.getMainExecutor(appContext)
            ) {}
        }
    }

    private fun findCountryNode(countryCode: String): VpnCountryNode {
        val normalized = normalizeCountryCode(countryCode)
        return OnionVpnStateHolder.state.value.exitCountries
            .firstOrNull { it.code == normalized }
            ?: defaultCountryCatalog().firstOrNull { it.code == normalized }
            ?: VpnCountryNode(
                code = normalized,
                name = Locale("", normalized).displayCountry.ifBlank { normalized },
                flagEmoji = countryCodeToFlagEmoji(normalized),
                region = regionForCountryCode(normalized)
            )
    }

    private fun ensureGeoIpFiles(): Pair<File, File> {
        val torDir = File(appContext.filesDir, "tor").apply { mkdirs() }
        val geoIp = extractAssetIfNeeded(
            rawAssetPath = "tor/geoip",
            gzipAssetPath = "tor/geoip.gz",
            target = File(torDir, "geoip")
        )
        val geoIp6 = extractAssetIfNeeded(
            rawAssetPath = "tor/geoip6",
            gzipAssetPath = "tor/geoip6.gz",
            target = File(torDir, "geoip6")
        )
        return geoIp to geoIp6
    }

    private fun extractAssetIfNeeded(
        rawAssetPath: String,
        gzipAssetPath: String,
        target: File
    ): File {
        if (target.exists() && target.length() > 100_000L) return target
        val temp = File(target.parentFile, "${target.name}.tmp")
        val copiedRaw = runCatching {
            appContext.assets.open(rawAssetPath).use { input ->
                FileOutputStream(temp).use { out ->
                    input.copyTo(out, bufferSize = 32 * 1024)
                }
            }
            true
        }.getOrDefault(false)
        if (!copiedRaw) {
            appContext.assets.open(gzipAssetPath).use { raw ->
                GZIPInputStream(raw).use { gz ->
                    FileOutputStream(temp).use { out ->
                        gz.copyTo(out, bufferSize = 32 * 1024)
                    }
                }
            }
        }
        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
        return target
    }

    private fun registerStatusReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(TorService.ACTION_STATUS)
            addAction(TorService.ACTION_ERROR)
        }
        LocalBroadcastManager.getInstance(appContext).registerReceiver(torStatusReceiver, filter)
        receiverRegistered = true
    }

    private fun unregisterStatusReceiver() {
        if (!receiverRegistered) return
        runCatching {
            LocalBroadcastManager.getInstance(appContext).unregisterReceiver(torStatusReceiver)
        }
        receiverRegistered = false
    }
}
