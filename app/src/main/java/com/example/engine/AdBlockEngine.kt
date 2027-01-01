package com.example.engine

import android.content.Context
import com.example.data.local.AdBlockRuleEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.GZIPInputStream

data class BlockedRequestEntry(
    val host: String,
    val pageHost: String,
    val reason: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class AdBlockStats(
    val totalBlocked: Int = 0,
    val adsBlocked: Int = 0,
    val trackersBlocked: Int = 0,
    val recentBlocked: List<BlockedRequestEntry> = emptyList()
)

class AdBlockEngine {

    private val adBlockEnabled = AtomicBoolean(true)
    private val trackerBlockEnabled = AtomicBoolean(true)
    private val bundledLoaded = AtomicBoolean(false)

    private val allowlistedHosts = CopyOnWriteArraySet<String>()
    private val customDomainBlockRules = CopyOnWriteArraySet<String>()
    private val customPathBlockRules = CopyOnWriteArraySet<String>()

    private val _stats = MutableStateFlow(AdBlockStats())
    val stats: StateFlow<AdBlockStats> = _stats.asStateFlow()

    private val builtInAdDomains = BUILT_IN_AD_DOMAINS
    private val builtInTrackerDomains = BUILT_IN_TRACKER_DOMAINS

    @Volatile
    private var bundledAdDomains: Set<String> = emptySet()

    @Volatile
    private var bundledTrackerDomains: Set<String> = emptySet()

    @Volatile
    private var bundledThirdPartyDomains: Set<String> = emptySet()

    @Volatile
    private var bundledExceptionDomains: Set<String> = emptySet()

    @Volatile
    private var bundledHostPathMap: Map<String, List<String>> = emptyMap()

    private val adPathKeywords = listOf(
        "/pagead/",
        "/adserver/",
        "/ads/banner",
        "/sponsored_ads/",
        "/popunder",
        "doubleclick.net/gampad",
        "pagead/js/adsbygoogle",
        "show_ads.js",
        "/gpt.js",
        "/pubads_",
        "/prebid"
    )

    private val youtubeAdPathKeywords = listOf(
        "/youtubei/v1/player/ad_break",
        "/get_midroll_info",
        "/pcs/activeview",
        "/api/stats/ads"
    )

    // Never block video streaming CDNs or core media segment requests so HTML5/OTT videos play cleanly
    private val protectedVideoHosts = setOf(
        "googlevideo.com",
        "ytimg.com",
        "youtube.com",
        "youtu.be",
        "youtube-nocookie.com",
        "vimeo.com",
        "vimeocdn.com",
        "dailymotion.com",
        "dmcdn.net",
        "twitch.tv",
        "ttvnw.net",
        "jwpcdn.com",
        "jwplayer.com",
        "cloudflarestream.com",
        "mux.com",
        "brightcove.com",
        "bitmovin.com"
    )

    private val protectedMediaExtensions = listOf(
        ".mp4", ".m3u8", ".mpd", ".webm", ".m4s", ".m4v", ".m4a", ".mp3", ".ogg", ".ts"
    )

    /**
     * Loads the bundled OISD + AdGuard + EasyList + EasyPrivacy filter lists from assets off the
     * main thread. Safe to call repeatedly; loads once per engine instance.
     */
    fun loadBundledFilters(context: Context) {
        if (!bundledLoaded.compareAndSet(false, true)) return
        val appCtx = context.applicationContext
        runCatching {
            val ads = openAssetLines(appCtx, "adblock/ad_domains.txt", "adblock/ad_domains.txt.gz")
                ?.let { readDomainSet(it, 210_000) } ?: emptySet()
            val trackers = openAssetLines(appCtx, "adblock/tracker_domains.txt", "adblock/tracker_domains.txt.gz")
                ?.let { readDomainSet(it, 16_000) } ?: emptySet()
            val thirdParty = openAssetLines(appCtx, "adblock/third_party_domains.txt", "adblock/third_party_domains.txt.gz")
                ?.let { readDomainSet(it, 2_000) } ?: emptySet()
            val exceptions = openAssetLines(appCtx, "adblock/exception_domains.txt", "adblock/exception_domains.txt.gz")
                ?.let { readDomainSet(it, 512) } ?: emptySet()
            val hostPaths = openAssetLines(appCtx, "adblock/host_path_rules.txt", "adblock/host_path_rules.txt.gz")
                ?.let { readHostPathMap(it) } ?: emptyMap()

            applyBundledFilterSets(
                adDomains = ads,
                trackerDomains = trackers,
                thirdPartyDomains = thirdParty,
                exceptionDomains = exceptions,
                hostPathMap = hostPaths
            )
        }.onFailure {
            bundledLoaded.set(false)
        }
    }

    internal fun applyBundledFilterSets(
        adDomains: Set<String>,
        trackerDomains: Set<String>,
        thirdPartyDomains: Set<String>,
        exceptionDomains: Set<String>,
        hostPathMap: Map<String, List<String>>
    ) {
        bundledAdDomains = adDomains
        bundledTrackerDomains = trackerDomains
        bundledThirdPartyDomains = thirdPartyDomains
        bundledExceptionDomains = exceptionDomains
        bundledHostPathMap = hostPathMap

        sharedBundledAdDomains = adDomains
        sharedBundledTrackerDomains = trackerDomains
        sharedBundledExceptions = exceptionDomains
    }

    fun updateConfig(
        adBlockOn: Boolean,
        trackerBlockOn: Boolean,
        rules: List<AdBlockRuleEntity>
    ) {
        adBlockEnabled.set(adBlockOn)
        trackerBlockEnabled.set(trackerBlockOn)

        allowlistedHosts.clear()
        customDomainBlockRules.clear()
        customPathBlockRules.clear()
        for (rule in rules) {
            if (!rule.enabled) continue
            val normalized = rule.pattern.trim().lowercase()
            if (normalized.isEmpty()) continue
            if (rule.isAllowlist) {
                allowlistedHosts.add(normalized.removePrefix("www."))
            } else if (normalized.contains("/")) {
                customPathBlockRules.add(normalized)
            } else {
                customDomainBlockRules.add(normalized.removePrefix("www."))
            }
        }
    }

    fun isHostAllowlisted(pageHost: String): Boolean {
        val clean = pageHost.trim().lowercase().removePrefix("www.")
        if (clean.isEmpty()) return false
        return matchesDomainSet(clean, allowlistedHosts)
    }

    /**
     * Thread-safe, O(1) hash-indexed check invoked on WebView IO threads during shouldInterceptRequest.
     * Returns a non-null block reason if the request should be blocked, or null to allow.
     */
    fun checkShouldBlock(requestUrl: String, pageUrl: String?): String? {
        val adsOn = adBlockEnabled.get()
        val trackersOn = trackerBlockEnabled.get()
        if (!adsOn && !trackersOn) return null
        if (requestUrl.isBlank()) return null

        val reqHost = UrlResolver.extractHost(requestUrl).removePrefix("www.")
        if (reqHost.isBlank()) return null
        val pageHost = UrlResolver.extractHost(pageUrl).removePrefix("www.")

        // Respect website allowlist
        if (pageHost.isNotEmpty() && isHostAllowlisted(pageHost)) {
            return null
        }

        val lowerUrl = requestUrl.lowercase()
        val cleanPath = lowerUrl.substringBefore("?").substringBefore("#")
        val pathOnly = "/" + cleanPath.substringAfter("://", "").substringAfter("/", "")
        val pathAndQuery = "/" + lowerUrl.substringAfter("://", "").substringAfter("/", "")

        // Custom block rules respect the master AdBlock toggle and distinguish domain vs path patterns
        if (adsOn) {
            if (matchesDomainSet(reqHost, customDomainBlockRules)) {
                recordBlock(reqHost, pageHost, "Custom rule", isTracker = false)
                return "Custom rule"
            }
            for (pathPattern in customPathBlockRules) {
                if (pathOnly.contains(pathPattern)) {
                    recordBlock(reqHost, pageHost, "Custom rule: $pathPattern", isTracker = false)
                    return "Custom rule"
                }
            }
        }

        // Always allow legitimate Google doodles, logos, favicons, Blogger/Google photos & Scholar
        if ((reqHost == "google.com" || reqHost.endsWith(".google.com") || reqHost == "google.co.in" || reqHost.endsWith(".google.co.in")) &&
            (pathAndQuery.startsWith("/logos/") || pathAndQuery.startsWith("/images/branding/") || pathAndQuery.startsWith("/doodles/") || pathOnly == "/favicon.ico")
        ) {
            return null
        }
        if (reqHost == "blogger.googleusercontent.com" && pathAndQuery.startsWith("/img/")) {
            return null
        }
        if (reqHost == "scholar.google.com" || reqHost.endsWith(".scholar.google.com")) {
            return null
        }

        // Targeted host+path rules (e.g. youtube.com/pagead/, connect.facebook.net/en_us/fbevents.js)
        // run before protectedVideoHosts so ad endpoints are stripped while video segments stay intact.
        if (matchesHostPathRule(reqHost, pathAndQuery)) {
            val isTrackerPath = reqHost.contains("facebook") || reqHost.contains("analytics") || reqHost.contains("stats")
            recordBlock(reqHost, pageHost, if (isTrackerPath) "Tracker script" else "Ad path rule", isTracker = isTrackerPath)
            return if (isTrackerPath) "Tracker script" else "Ad path rule"
        }

        if (adsOn && (reqHost == "youtube.com" || reqHost.endsWith(".youtube.com")) &&
            youtubeAdPathKeywords.any { pathAndQuery.contains(it) }
        ) {
            recordBlock(reqHost, pageHost, "YouTube ad break", isTracker = false)
            return "YouTube ad break"
        }

        // Always allow video CDN segments & media files so HTML5/YouTube/streaming videos never stall
        if (matchesDomainSet(reqHost, protectedVideoHosts) ||
            protectedMediaExtensions.any { cleanPath.endsWith(it) }
        ) {
            return null
        }

        // Honor official exception list so login widgets, CDNs, and normal websites stay intact
        if (matchesDomainSet(reqHost, bundledExceptionDomains)) {
            return null
        }

        if (adsOn) {
            if (matchesDomainSet(reqHost, builtInAdDomains) ||
                matchesDomainSet(reqHost, bundledAdDomains) ||
                reqHost.startsWith("adservice.google.")
            ) {
                recordBlock(reqHost, pageHost, "Ad network", isTracker = false)
                return "Ad network"
            }
            if (adPathKeywords.any { lowerUrl.contains(it) }) {
                recordBlock(reqHost, pageHost, "Ad script", isTracker = false)
                return "Ad script"
            }
        }

        if (trackersOn) {
            if (matchesDomainSet(reqHost, builtInTrackerDomains) ||
                matchesDomainSet(reqHost, bundledTrackerDomains)
            ) {
                recordBlock(reqHost, pageHost, "Tracker", isTracker = true)
                return "Tracker"
            }
        }

        if (pageHost.isNotEmpty() && !isSameSite(reqHost, pageHost)) {
            if (matchesDomainSet(reqHost, bundledThirdPartyDomains)) {
                recordBlock(reqHost, pageHost, "Third-party tracker", isTracker = true)
                return "Third-party tracker"
            }
        }

        return null
    }

    fun resetStats() {
        _stats.value = AdBlockStats()
    }

    private fun matchesHostPathRule(reqHost: String, pathAndQuery: String): Boolean {
        val map = bundledHostPathMap
        if (map.isEmpty()) return false
        var candidate = reqHost.trim().lowercase().removePrefix("www.")
        while (candidate.isNotEmpty()) {
            val paths = map[candidate]
            if (paths != null) {
                for (prefix in paths) {
                    if (pathAndQuery.startsWith(prefix) || pathAndQuery.contains(prefix)) {
                        return true
                    }
                }
            }
            val dotIndex = candidate.indexOf('.')
            if (dotIndex < 0) break
            candidate = candidate.substring(dotIndex + 1)
        }
        return false
    }

    private fun recordBlock(host: String, pageHost: String, reason: String, isTracker: Boolean) {
        _stats.update { current ->
            val updatedList = (listOf(
                BlockedRequestEntry(
                    host = host,
                    pageHost = pageHost.ifBlank { "Web" },
                    reason = reason
                )
            ) + current.recentBlocked).take(40)
            AdBlockStats(
                totalBlocked = current.totalBlocked + 1,
                adsBlocked = current.adsBlocked + if (!isTracker) 1 else 0,
                trackersBlocked = current.trackersBlocked + if (isTracker) 1 else 0,
                recentBlocked = updatedList
            )
        }
    }

    private fun matchesDomainSet(host: String, domains: Set<String>): Boolean =
        hostMatchesDomainSet(host, domains)

    private fun openAssetLines(context: Context, rawAsset: String, gzipAsset: String): InputStream? {
        runCatching { return context.assets.open(rawAsset) }
        return runCatching { GZIPInputStream(context.assets.open(gzipAsset)) }.getOrNull()
    }

    companion object {
        @Volatile
        private var sharedBundledAdDomains: Set<String> = emptySet()

        @Volatile
        private var sharedBundledTrackerDomains: Set<String> = emptySet()

        @Volatile
        private var sharedBundledExceptions: Set<String> = emptySet()

        private val TWO_PART_TLDS = setOf(
            "co.in", "net.in", "org.in", "co.uk", "org.uk", "ac.uk", "com.au", "net.au",
            "org.au", "co.jp", "ne.jp", "or.jp", "com.br", "co.za", "co.kr", "com.mx",
            "com.tr", "com.sg", "com.hk", "com.tw", "co.id", "co.nz"
        )

        fun readDomainSet(input: InputStream, initialCapacity: Int = 1024): HashSet<String> {
            val set = HashSet<String>(initialCapacity)
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    val clean = line.trim().lowercase()
                    if (clean.isNotEmpty() && !clean.startsWith("#")) {
                        set.add(clean)
                    }
                    line = reader.readLine()
                }
            }
            return set
        }

        fun readHostPathMap(input: InputStream): Map<String, List<String>> {
            val map = HashMap<String, MutableList<String>>(2048)
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    val clean = line.trim().lowercase()
                    val slashIdx = clean.indexOf('/')
                    if (slashIdx > 0) {
                        val host = clean.substring(0, slashIdx).removePrefix("www.")
                        val path = clean.substring(slashIdx)
                        if (host.isNotEmpty() && path.length >= 2) {
                            map.getOrPut(host) { ArrayList(2) }.add(path)
                        }
                    }
                    line = reader.readLine()
                }
            }
            return map
        }

        fun extractSiteRoot(host: String): String {
            val clean = host.trim().lowercase().removePrefix("www.")
            if (clean.isBlank()) return ""
            val parts = clean.split('.')
            if (parts.size <= 2) return clean
            val lastTwo = "${parts[parts.size - 2]}.${parts[parts.size - 1]}"
            return if (lastTwo in TWO_PART_TLDS && parts.size >= 3) {
                "${parts[parts.size - 3]}.$lastTwo"
            } else {
                lastTwo
            }
        }

        fun isSameSite(hostA: String, hostB: String): Boolean {
            val rootA = extractSiteRoot(hostA)
            val rootB = extractSiteRoot(hostB)
            return rootA.isNotEmpty() && rootA == rootB
        }

        val BUILT_IN_AD_DOMAINS: Set<String> = setOf(
            "doubleclick.net",
            "googlesyndication.com",
            "googleadservices.com",
            "adservice.google.com",
            "pagead2.googlesyndication.com",
            "tpc.googlesyndication.com",
            "amazon-adsystem.com",
            "adnxs.com",
            "adsrvr.org",
            "advertising.com",
            "adroll.com",
            "adcolony.com",
            "applovin.com",
            "criteo.com",
            "criteo.net",
            "outbrain.com",
            "taboola.com",
            "pubmatic.com",
            "rubiconproject.com",
            "openx.net",
            "casalemedia.com",
            "indexww.com",
            "media.net",
            "moatads.com",
            "popads.net",
            "popcash.net",
            "propellerads.com",
            "revcontent.com",
            "mgid.com",
            "zedo.com",
            "smartadserver.com",
            "bidswitch.net",
            "sharethrough.com",
            "spotxchange.com",
            "teads.tv",
            "yieldmo.com",
            "unityads.unity3d.com",
            "vungle.com",
            "inmobi.com",
            "chartboost.com",
            "flurry.com",
            "ads.yahoo.com",
            "ads.twitter.com",
            "ads.linkedin.com",
            "ads.tiktok.com"
        )

        val BUILT_IN_TRACKER_DOMAINS: Set<String> = setOf(
            "google-analytics.com",
            "googletagmanager.com",
            "analytics.google.com",
            "pixel.facebook.com",
            "scorecardresearch.com",
            "quantserve.com",
            "hotjar.com",
            "hotjar.io",
            "mixpanel.com",
            "segment.io",
            "segment.com",
            "amplitude.com",
            "clarity.ms",
            "fullstory.com",
            "mouseflow.com",
            "crazyegg.com",
            "newrelic.com",
            "nr-data.net",
            "branch.io",
            "appsflyer.com",
            "adjust.com",
            "kochava.com",
            "omtrdc.net",
            "demdex.net",
            "krxd.net",
            "bluekai.com",
            "exelator.com",
            "rlcdn.com",
            "tapad.com",
            "chartbeat.com",
            "chartbeat.net",
            "parsely.com",
            "kissmetrics.com",
            "optimizely.com",
            "bugsnag.com",
            "doubleverify.com",
            "iasds01.com",
            "adsafeprotected.com"
        )

        fun hostMatchesDomainSet(host: String, domains: Set<String>): Boolean {
            if (domains.isEmpty() || host.isBlank()) return false
            var candidate = host.trim().lowercase().removePrefix("www.")
            while (candidate.isNotEmpty()) {
                if (domains.contains(candidate)) return true
                val dotIndex = candidate.indexOf('.')
                if (dotIndex < 0) return false
                candidate = candidate.substring(dotIndex + 1)
            }
            return false
        }

        fun isBuiltInAdOrTrackerHost(host: String): Boolean {
            if (hostMatchesDomainSet(host, sharedBundledExceptions)) return false
            return hostMatchesDomainSet(host, BUILT_IN_AD_DOMAINS) ||
                hostMatchesDomainSet(host, BUILT_IN_TRACKER_DOMAINS) ||
                hostMatchesDomainSet(host, sharedBundledAdDomains) ||
                hostMatchesDomainSet(host, sharedBundledTrackerDomains)
        }
    }
}
