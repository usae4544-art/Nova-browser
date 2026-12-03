package com.example.engine

import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.util.UUID
import java.util.concurrent.TimeUnit

enum class BuiltInExtension(
    val id: String,
    val title: String,
    val subtitle: String,
    val defaultEnabled: Boolean
) {
    YOUTUBE_PRO_ENHANCER(
        id = "yt_pro_enhancer",
        title = "YouTube Shorts & Distraction Shield",
        subtitle = "Hides YouTube Shorts shelves, promo overlays, and merch clutter",
        defaultEnabled = true
    ),
    COOKIE_BANNER_DISMISS(
        id = "cookie_banner_dismiss",
        title = "Cookie Popup Auto-Reject",
        subtitle = "Automatically rejects or dismisses annoying cookie consent banners",
        defaultEnabled = true
    ),
    UNLOCK_RIGHT_CLICK_COPY(
        id = "unlock_copy",
        title = "Unlock Copy & Right-Click",
        subtitle = "Restores text selection, copy/paste, and right-click context menus",
        defaultEnabled = false
    ),
    CLEAN_TRACKING_URLS(
        id = "clean_urls",
        title = "Tracking Link Cleaner",
        subtitle = "Strips utm_*, fbclid, gclid, and ad tracking query parameters",
        defaultEnabled = true
    ),
    FOCUS_READABILITY(
        id = "focus_readability",
        title = "Crisp Focus Readability",
        subtitle = "Softens glare and boosts paragraph legibility on articles",
        defaultEnabled = false
    );

    companion object {
        fun fromId(rawId: String): BuiltInExtension? = entries.firstOrNull { it.id == rawId.trim() }
    }
}

data class NovaUserExtension(
    val id: String = "ext_" + UUID.randomUUID().toString().take(8),
    val name: String,
    val version: String = "1.0",
    val description: String = "",
    val matchPatterns: List<String> = listOf("*://*/*"),
    val script: String = "",
    val css: String = "",
    val runAtDocumentStart: Boolean = false,
    val enabled: Boolean = true
)

object NovaExtensionEngine {

    private const val MAX_SCRIPT_CHARS = 512_000

    private val trackingParams = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content", "utm_id",
        "fbclid", "gclid", "dclid", "gbraid", "wbraid", "msclkid", "yclid",
        "mc_cid", "mc_eid", "igshid", "_hsenc", "_hsmi", "ref_src", "ref_url"
    )

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    fun defaultBuiltInIdsJoined(): String =
        BuiltInExtension.entries.filter { it.defaultEnabled }.joinToString(",") { it.id }

    fun decodeEnabledBuiltIns(raw: String): Set<BuiltInExtension> {
        if (raw.isBlank()) return emptySet()
        return raw.split(',')
            .mapNotNull { BuiltInExtension.fromId(it) }
            .toSet()
    }

    fun encodeEnabledBuiltIns(set: Set<BuiltInExtension>): String =
        BuiltInExtension.entries.filter { it in set }.joinToString(",") { it.id }

    fun decodeUserExtensions(json: String): List<NovaUserExtension> {
        if (json.isBlank() || json.trim() == "[]") return emptyList()
        val parsed = GitHubUpdateChecker.parseJsonAny(json) as? List<*> ?: return emptyList()
        return parsed.mapNotNull { item ->
            val obj = item as? Map<*, *> ?: return@mapNotNull null
            val id = (obj["id"] as? String).orEmpty().ifBlank { "ext_" + UUID.randomUUID().toString().take(8) }
            val name = (obj["name"] as? String).orEmpty().trim()
            if (name.isBlank()) return@mapNotNull null
            val version = (obj["version"] as? String).orEmpty().ifBlank { "1.0" }
            val description = (obj["description"] as? String).orEmpty()
            val matches = (obj["matchPatterns"] as? List<*>)
                ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
                ?.ifEmpty { listOf("*://*/*") }
                ?: listOf("*://*/*")
            val script = (obj["script"] as? String).orEmpty()
            val css = (obj["css"] as? String).orEmpty()
            val runAtStart = (obj["runAtDocumentStart"] as? Boolean) ?: false
            val enabled = (obj["enabled"] as? Boolean) ?: true
            NovaUserExtension(
                id = id,
                name = name,
                version = version,
                description = description,
                matchPatterns = matches,
                script = script,
                css = css,
                runAtDocumentStart = runAtStart,
                enabled = enabled
            )
        }
    }

    fun encodeUserExtensions(extensions: List<NovaUserExtension>): String {
        val sb = StringBuilder("[")
        extensions.forEachIndexed { idx, ext ->
            if (idx > 0) sb.append(',')
            sb.append('{')
            sb.append("\"id\":\"").append(escapeJson(ext.id)).append("\",")
            sb.append("\"name\":\"").append(escapeJson(ext.name)).append("\",")
            sb.append("\"version\":\"").append(escapeJson(ext.version)).append("\",")
            sb.append("\"description\":\"").append(escapeJson(ext.description)).append("\",")
            sb.append("\"matchPatterns\":[")
            ext.matchPatterns.forEachIndexed { pIdx, pat ->
                if (pIdx > 0) sb.append(',')
                sb.append('"').append(escapeJson(pat)).append('"')
            }
            sb.append("],")
            sb.append("\"script\":\"").append(escapeJson(ext.script)).append("\",")
            sb.append("\"css\":\"").append(escapeJson(ext.css)).append("\",")
            sb.append("\"runAtDocumentStart\":").append(ext.runAtDocumentStart).append(',')
            sb.append("\"enabled\":").append(ext.enabled)
            sb.append('}')
        }
        sb.append(']')
        return sb.toString()
    }

    /**
     * Parses a standard Tampermonkey/Greasemonkey `.user.js` source file or raw JS snippet
     * into a ready-to-run [NovaUserExtension].
     */
    fun parseUserScript(
        rawCode: String,
        fallbackName: String = "Custom Extension"
    ): NovaUserExtension {
        val trimmed = rawCode.take(MAX_SCRIPT_CHARS).trim()
        var name = fallbackName.trim().ifBlank { "Custom Extension" }
        var version = "1.0"
        var description = ""
        var runAtStart = false
        val matches = mutableListOf<String>()

        val startIdx = trimmed.indexOf("==UserScript==")
        val endIdx = trimmed.indexOf("==/UserScript==")
        if (startIdx >= 0 && endIdx > startIdx) {
            val header = trimmed.substring(startIdx, endIdx)
            for (rawLine in header.lines()) {
                val line = rawLine.trim().removePrefix("//").trim()
                if (!line.startsWith("@")) continue
                val spaceIdx = line.indexOfFirst { it == ' ' || it == '\t' }
                if (spaceIdx <= 1) continue
                val key = line.substring(1, spaceIdx).trim().lowercase()
                val value = line.substring(spaceIdx + 1).trim()
                if (value.isEmpty()) continue
                when (key) {
                    "name" -> name = value.take(64)
                    "version" -> version = value.take(24)
                    "description" -> description = value.take(180)
                    "match", "include" -> matches.add(value)
                    "run-at" -> runAtStart = value.equals("document-start", ignoreCase = true)
                }
            }
        }

        return NovaUserExtension(
            name = name,
            version = version,
            description = description,
            matchPatterns = matches.distinct().ifEmpty { listOf("*://*/*") },
            script = trimmed,
            runAtDocumentStart = runAtStart,
            enabled = true
        )
    }

    fun fetchUserScriptFromUrl(url: String): Result<NovaUserExtension> = runCatching {
        val cleanUrl = url.trim()
        require(cleanUrl.startsWith("https://", ignoreCase = true) || cleanUrl.startsWith("http://", ignoreCase = true)) {
            "Enter a valid https:// or http:// .user.js URL"
        }
        val req = Request.Builder()
            .url(cleanUrl)
            .header("User-Agent", "NovaBrowser-Extensions/1.0")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code} while downloading extension")
            val body = resp.body?.string().orEmpty()
            require(body.isNotBlank()) { "Downloaded extension file is empty" }
            val guessedName = cleanUrl.substringAfterLast('/')
                .substringBefore('?')
                .removeSuffix(".user.js")
                .removeSuffix(".js")
                .ifBlank { "Remote Script" }
            parseUserScript(body, fallbackName = guessedName)
        }
    }

    fun matchesUrl(extension: NovaUserExtension, url: String?): Boolean {
        if (!extension.enabled || url.isNullOrBlank()) return false
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            return false
        }
        return extension.matchPatterns.any { matchesPattern(it, url) }
    }

    fun matchesPattern(patternRaw: String, url: String): Boolean {
        val pattern = patternRaw.trim()
        if (pattern.isEmpty()) return false
        if (pattern == "*" || pattern == "<all_urls>" || pattern == "*://*/*") return true

        val lowerUrl = url.lowercase()
        val lowerPat = pattern.lowercase()
        val patSchemeIdx = lowerPat.indexOf("://")
        val urlSchemeIdx = lowerUrl.indexOf("://")
        if (patSchemeIdx <= 0 || urlSchemeIdx <= 0) {
            return wildcardMatch(lowerPat, lowerUrl)
        }

        val patScheme = lowerPat.substring(0, patSchemeIdx)
        val urlScheme = lowerUrl.substring(0, urlSchemeIdx)
        if (patScheme != "*" && patScheme != urlScheme) return false

        val patRest = lowerPat.substring(patSchemeIdx + 3)
        val urlRest = lowerUrl.substring(urlSchemeIdx + 3)
        val patSlash = patRest.indexOf('/')
        val urlSlash = urlRest.indexOf('/')
        val patHost = if (patSlash >= 0) patRest.substring(0, patSlash) else patRest
        val urlHost = (if (urlSlash >= 0) urlRest.substring(0, urlSlash) else urlRest).substringBefore(':')
        val patPath = if (patSlash >= 0) patRest.substring(patSlash) else "/*"
        val urlPath = if (urlSlash >= 0) urlRest.substring(urlSlash) else "/"

        val hostMatched = when {
            patHost == "*" -> true
            patHost.startsWith("*.") -> {
                val base = patHost.removePrefix("*.")
                urlHost == base || urlHost.endsWith(".$base")
            }
            else -> wildcardMatch(patHost, urlHost)
        }
        if (!hostMatched) return false
        return patPath == "/*" || patPath == "*" || wildcardMatch(patPath, urlPath)
    }

    fun stripTrackingQueryParams(rawUrl: String): String {
        val qIdx = rawUrl.indexOf('?')
        if (qIdx < 0) return rawUrl
        val hashIdx = rawUrl.indexOf('#', startIndex = qIdx)
        val query = if (hashIdx >= 0) rawUrl.substring(qIdx + 1, hashIdx) else rawUrl.substring(qIdx + 1)
        if (query.isBlank()) return rawUrl
        val fragment = if (hashIdx >= 0) rawUrl.substring(hashIdx) else ""
        val kept = query.split('&').filter { pair ->
            if (pair.isEmpty()) return@filter false
            val key = pair.substringBefore('=').lowercase()
            !trackingParams.contains(key)
        }
        val base = rawUrl.substring(0, qIdx)
        val originalCount = query.split('&').count { it.isNotEmpty() }
        if (kept.size == originalCount) return rawUrl
        return if (kept.isEmpty()) base + fragment else "$base?${kept.joinToString("&")}$fragment"
    }

    fun buildBuiltInExtensionJs(
        enabledBuiltIns: Set<BuiltInExtension>,
        pageUrl: String
    ): String {
        val host = runCatching { URI(pageUrl).host?.lowercase()?.removePrefix("www.") }.getOrNull().orEmpty()
        val isYouTube = host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be"
        val sb = StringBuilder("(function(){ try {")

        if (isYouTube) {
            val ytActive = BuiltInExtension.YOUTUBE_PRO_ENHANCER in enabledBuiltIns
            sb.append(
                """
                var ytId='__nova_ext_yt_pro__';
                var ytStyle=document.getElementById(ytId);
                if($ytActive){
                    if(!ytStyle){
                        ytStyle=document.createElement('style');
                        ytStyle.id=ytId;
                        ytStyle.textContent='ytd-reel-shelf-renderer, ytm-reel-shelf-renderer, ytd-rich-section-renderer:has(ytd-rich-shelf-renderer[is-shorts]), ytm-pivot-bar-item-renderer:has(.pivot-shorts), a[title="Shorts"], ytd-merch-shelf-renderer, .ytp-ce-element, .ytp-cards-teaser { display: none !important; }';
                        (document.head||document.documentElement).appendChild(ytStyle);
                    }
                } else if(ytStyle){ ytStyle.remove(); }
                """.trimIndent()
            )
        }

        val cookieReject = BuiltInExtension.COOKIE_BANNER_DISMISS in enabledBuiltIns
        if (cookieReject) {
            sb.append(
                """
                if(!window.__novaCookieExtApplied){
                    window.__novaCookieExtApplied=true;
                    var dismissCookies=function(){
                        var selectors=['#onetrust-reject-all-handler','button[id*="reject" i]','button[data-testid*="reject" i]','.qc-cmp2-summary-buttons button[mode="secondary"]','button[aria-label*="Reject all" i]'];
                        for(var i=0;i<selectors.length;i++){
                            var btn=document.querySelector(selectors[i]);
                            if(btn&&btn.offsetParent!==null&&typeof btn.click==='function'){ btn.click(); break; }
                        }
                    };
                    dismissCookies();
                    setTimeout(dismissCookies,900);
                }
                """.trimIndent()
            )
        }

        val unlockCopy = BuiltInExtension.UNLOCK_RIGHT_CLICK_COPY in enabledBuiltIns
        sb.append(
            """
            var ucId='__nova_ext_unlock_copy__';
            var ucStyle=document.getElementById(ucId);
            if($unlockCopy){
                if(!ucStyle){
                    ucStyle=document.createElement('style');
                    ucStyle.id=ucId;
                    ucStyle.textContent='*, *::before, *::after { -webkit-user-select: text !important; user-select: text !important; }';
                    (document.head||document.documentElement).appendChild(ucStyle);
                }
                if(!window.__novaCopyUnlocked){
                    window.__novaCopyUnlocked=true;
                    ['contextmenu','copy','cut','selectstart','dragstart'].forEach(function(ev){
                        window.addEventListener(ev,function(e){ e.stopPropagation(); },true);
                        document.addEventListener(ev,function(e){ e.stopPropagation(); },true);
                    });
                }
            } else if(ucStyle){ ucStyle.remove(); }
            """.trimIndent()
        )

        val focusReadable = BuiltInExtension.FOCUS_READABILITY in enabledBuiltIns
        sb.append(
            """
            var frId='__nova_ext_focus_read__';
            var frStyle=document.getElementById(frId);
            if($focusReadable){
                if(!frStyle){
                    frStyle=document.createElement('style');
                    frStyle.id=frId;
                    frStyle.textContent='article p, main p { line-height: 1.72 !important; letter-spacing: 0.01em !important; } a { text-underline-offset: 2px; }';
                    (document.head||document.documentElement).appendChild(frStyle);
                }
            } else if(frStyle){ frStyle.remove(); }
            """.trimIndent()
        )

        sb.append("} catch(e){} })();")
        return sb.toString()
    }

    fun buildUserExtensionJs(ext: NovaUserExtension): String {
        val safeId = ext.id.replace(Regex("[^a-zA-Z0-9_]"), "_")
        val cssJson = "\"" + escapeJson(ext.css) + "\""
        val nameJson = "\"" + escapeJson(ext.name) + "\""
        val verJson = "\"" + escapeJson(ext.version) + "\""
        return """
            (function() {
                try {
                    if (window['__nova_uext_$safeId']) return;
                    window['__nova_uext_$safeId'] = true;
                    var GM_addStyle = function(cssText) {
                        if (!cssText) return null;
                        var st = document.createElement('style');
                        st.textContent = cssText;
                        (document.head || document.documentElement).appendChild(st);
                        return st;
                    };
                    var GM_getValue = function(k, def) {
                        try {
                            var raw = localStorage.getItem('__nova_gm_${safeId}_' + k);
                            return raw === null ? def : JSON.parse(raw);
                        } catch (e) { return def; }
                    };
                    var GM_setValue = function(k, val) {
                        try { localStorage.setItem('__nova_gm_${safeId}_' + k, JSON.stringify(val)); } catch (e) {}
                    };
                    var GM_deleteValue = function(k) {
                        try { localStorage.removeItem('__nova_gm_${safeId}_' + k); } catch (e) {}
                    };
                    var GM_info = { script: { name: $nameJson, version: $verJson }, scriptHandler: 'Nova Extensions' };
                    var unsafeWindow = window;
                    var customCss = $cssJson;
                    if (customCss) GM_addStyle(customCss);
                    ${ext.script}
                } catch (err) {
                    console.warn('Nova Extension [$nameJson] error:', err);
                }
            })();
        """.trimIndent()
    }

    private fun wildcardMatch(pattern: String, text: String): Boolean {
        var p = 0
        var t = 0
        var starIdx = -1
        var matchIdx = 0
        while (t < text.length) {
            if (p < pattern.length && (pattern[p] == text[t] || pattern[p] == '?')) {
                p++
                t++
            } else if (p < pattern.length && pattern[p] == '*') {
                starIdx = p
                matchIdx = t
                p++
            } else if (starIdx != -1) {
                p = starIdx + 1
                matchIdx++
                t = matchIdx
            } else {
                return false
            }
        }
        while (p < pattern.length && pattern[p] == '*') p++
        return p == pattern.length
    }

    private fun escapeJson(raw: String): String {
        val out = StringBuilder(raw.length + 16)
        for (ch in raw) {
            when (ch) {
                '\\' -> out.append("\\\\")
                '"' -> out.append("\\\"")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                '\b' -> out.append("\\b")
                '\u000C' -> out.append("\\f")
                else -> if (ch.code < 0x20) {
                    out.append(String.format("\\u%04x", ch.code))
                } else {
                    out.append(ch)
                }
            }
        }
        return out.toString()
    }
}
