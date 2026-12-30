use crate::models::{AdBlockRule, AdBlockStats, BlockedRequestEntry};
use crate::url_resolver::extract_host;
use flate2::read::GzDecoder;
use std::collections::{HashMap, HashSet};
use std::io::{BufRead, BufReader, Read};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::RwLock;
use std::time::{SystemTime, UNIX_EPOCH};

const BUILT_IN_AD_DOMAINS: &[&str] = &[
    "doubleclick.net",
    "googlesyndication.com",
    "googleadservices.com",
    "adnxs.com",
    "adsystem.com",
    "advertising.com",
    "taboola.com",
    "outbrain.com",
    "popads.net",
    "popcash.net",
    "propellerads.com",
    "pubmatic.com",
    "rubiconproject.com",
    "criteo.com",
    "criteo.net",
    "moatads.com",
    "amazon-adsystem.com",
    "unityads.unity3d.com",
    "applovin.com",
    "vungle.com",
    "inmobi.com",
    "media.net",
    "revcontent.com",
    "mgid.com",
    "exoclick.com",
    "juicyads.com",
    "adcolony.com",
];

const BUILT_IN_TRACKER_DOMAINS: &[&str] = &[
    "google-analytics.com",
    "googletagmanager.com",
    "scorecardresearch.com",
    "quantserve.com",
    "hotjar.com",
    "mixpanel.com",
    "segment.io",
    "segment.com",
    "amplitude.com",
    "branch.io",
    "appsflyer.com",
    "adjust.com",
    "clarity.ms",
    "fullstory.com",
    "mouseflow.com",
    "newrelic.com",
    "nr-data.net",
    "sentry.io",
    "bugsnag.com",
    "omtrdc.net",
    "demdex.net",
    "bluekai.com",
    "krxd.net",
    "mathtag.com",
    "rlcdn.com",
    "tapad.com",
    "onesignal.com",
    "braze.com",
];

const PROTECTED_VIDEO_HOSTS: &[&str] = &[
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
    "bitmovin.com",
];

const PROTECTED_MEDIA_EXTENSIONS: &[&str] = &[
    ".mp4", ".m3u8", ".mpd", ".webm", ".m4s", ".m4v", ".m4a", ".mp3", ".ogg", ".ts",
];

const AD_PATH_KEYWORDS: &[&str] = &[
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
    "/prebid",
];

const YOUTUBE_AD_PATH_KEYWORDS: &[&str] = &[
    "/youtubei/v1/player/ad_break",
    "/get_midroll_info",
    "/pcs/activeview",
    "/api/stats/ads",
];

#[derive(Default)]
struct FilterLists {
    ad_domains: HashSet<Box<str>>,
    tracker_domains: HashSet<Box<str>>,
    third_party_domains: HashSet<Box<str>>,
    exception_domains: HashSet<Box<str>>,
    host_path_rules: HashMap<Box<str>, Vec<Box<str>>>,
    total_rules: u64,
}

#[derive(Default)]
struct CustomRules {
    allowlisted_hosts: HashSet<Box<str>>,
    domain_blocks: HashSet<Box<str>>,
    path_blocks: Vec<Box<str>>,
}

pub struct AdBlockEngine {
    ad_block_enabled: AtomicBool,
    tracker_block_enabled: AtomicBool,
    filters: RwLock<FilterLists>,
    custom: RwLock<CustomRules>,
    stats: RwLock<AdBlockStats>,
}

impl Default for AdBlockEngine {
    fn default() -> Self {
        Self::new()
    }
}

impl AdBlockEngine {
    pub fn new() -> Self {
        Self {
            ad_block_enabled: AtomicBool::new(true),
            tracker_block_enabled: AtomicBool::new(true),
            filters: RwLock::new(FilterLists::default()),
            custom: RwLock::new(CustomRules::default()),
            stats: RwLock::new(AdBlockStats::default()),
        }
    }

    pub fn set_enabled(&self, ads_on: bool, trackers_on: bool) {
        self.ad_block_enabled.store(ads_on, Ordering::Relaxed);
        self.tracker_block_enabled
            .store(trackers_on, Ordering::Relaxed);
    }

    pub fn update_custom_rules(&self, rules: &[AdBlockRule]) {
        let mut custom = CustomRules::default();
        for rule in rules {
            if !rule.enabled {
                continue;
            }
            let norm = rule.pattern.trim().to_ascii_lowercase();
            if norm.is_empty() {
                continue;
            }
            if rule.is_allowlist {
                let clean = norm.strip_prefix("www.").unwrap_or(&norm);
                custom.allowlisted_hosts.insert(clean.into());
            } else if norm.contains('/') {
                custom.path_blocks.push(norm.into());
            } else {
                let clean = norm.strip_prefix("www.").unwrap_or(&norm);
                custom.domain_blocks.insert(clean.into());
            }
        }
        if let Ok(mut guard) = self.custom.write() {
            *guard = custom;
        }
    }

    /// Loads gzipped bundled lists directly from byte slices (works identically on Android & Desktop).
    pub fn load_bundled_gzip_slices(
        &self,
        ad_domains_gz: &[u8],
        tracker_domains_gz: &[u8],
        third_party_gz: &[u8],
        exceptions_gz: &[u8],
        host_path_gz: &[u8],
    ) -> u64 {
        let ad_domains = parse_domain_set_gz(ad_domains_gz, 210_000);
        let tracker_domains = parse_domain_set_gz(tracker_domains_gz, 16_000);
        let third_party_domains = parse_domain_set_gz(third_party_gz, 2_000);
        let exception_domains = parse_domain_set_gz(exceptions_gz, 512);
        let (host_path_rules, hp_count) = parse_host_path_map_gz(host_path_gz);

        let total = (ad_domains.len()
            + tracker_domains.len()
            + third_party_domains.len()
            + exception_domains.len()
            + hp_count) as u64;

        if let Ok(mut guard) = self.filters.write() {
            *guard = FilterLists {
                ad_domains,
                tracker_domains,
                third_party_domains,
                exception_domains,
                host_path_rules,
                total_rules: total,
            };
        }
        if let Ok(mut s) = self.stats.write() {
            s.bundled_rule_count = total;
        }
        total
    }

    pub fn load_bundled_from_dir(&self, dir: &std::path::Path) -> u64 {
        let read_gz = |name: &str| std::fs::read(dir.join(name)).unwrap_or_default();
        self.load_bundled_gzip_slices(
            &read_gz("ad_domains.txt.gz"),
            &read_gz("tracker_domains.txt.gz"),
            &read_gz("third_party_domains.txt.gz"),
            &read_gz("exception_domains.txt.gz"),
            &read_gz("host_path_rules.txt.gz"),
        )
    }

    pub fn bundled_rule_count(&self) -> u64 {
        self.filters.read().map(|f| f.total_rules).unwrap_or(0)
    }

    pub fn is_dns_domain_blocked(&self, domain: &str) -> bool {
        let clean = domain.trim().trim_end_matches('.').to_ascii_lowercase();
        let clean = clean.strip_prefix("www.").unwrap_or(&clean);
        if clean.is_empty() {
            return false;
        }
        if let Ok(custom) = self.custom.read() {
            if matches_domain_set(clean, &custom.allowlisted_hosts) {
                return false;
            }
            if matches_domain_set(clean, &custom.domain_blocks) {
                return true;
            }
        }
        if matches_static_suffix(clean, BUILT_IN_AD_DOMAINS)
            || matches_static_suffix(clean, BUILT_IN_TRACKER_DOMAINS)
        {
            return true;
        }
        if let Ok(filters) = self.filters.read() {
            if matches_domain_set(clean, &filters.exception_domains) {
                return false;
            }
            return matches_domain_set(clean, &filters.ad_domains)
                || matches_domain_set(clean, &filters.tracker_domains);
        }
        false
    }

    /// Ultra-fast check designed to be invoked directly from WebView shouldInterceptRequest via JNI.
    pub fn check_should_block(&self, request_url: &str, page_url: &str) -> Option<&'static str> {
        let ads_on = self.ad_block_enabled.load(Ordering::Relaxed);
        let trackers_on = self.tracker_block_enabled.load(Ordering::Relaxed);
        if (!ads_on && !trackers_on) || request_url.is_empty() {
            return None;
        }

        let req_host_raw = extract_host(request_url);
        let req_host = req_host_raw.strip_prefix("www.").unwrap_or(&req_host_raw);
        if req_host.is_empty() {
            return None;
        }
        let page_host_raw = extract_host(page_url);
        let page_host = page_host_raw.strip_prefix("www.").unwrap_or(&page_host_raw);

        let lower_url = request_url.to_ascii_lowercase();
        let clean_path = lower_url
            .split('?')
            .next()
            .unwrap_or(&lower_url)
            .split('#')
            .next()
            .unwrap_or(&lower_url);
        let after_scheme = lower_url
            .find("://")
            .map(|i| &lower_url[i + 3..])
            .unwrap_or(&lower_url);
        let path_and_query = after_scheme
            .find('/')
            .map(|i| &after_scheme[i..])
            .unwrap_or("/");
        let path_only = clean_path
            .find("://")
            .map(|i| &clean_path[i + 3..])
            .unwrap_or(clean_path);
        let path_only = path_only.find('/').map(|i| &path_only[i..]).unwrap_or("/");

        // Custom allowlist & block rules
        if let Ok(custom) = self.custom.read() {
            if !page_host.is_empty() && matches_domain_set(page_host, &custom.allowlisted_hosts) {
                return None;
            }
            if ads_on {
                if matches_domain_set(req_host, &custom.domain_blocks) {
                    self.record_block(req_host, page_host, "Custom rule", false);
                    return Some("Custom rule");
                }
                if custom.path_blocks.iter().any(|p| path_only.contains(p.as_ref())) {
                    self.record_block(req_host, page_host, "Custom path rule", false);
                    return Some("Custom path rule");
                }
            }
        }

        // Targeted host+path rules run before protected video hosts so YouTube ad breaks are stripped
        let filters = self.filters.read().ok()?;
        if matches_host_path_rule(req_host, path_and_query, &filters.host_path_rules) {
            let is_tracker = req_host.contains("facebook")
                || req_host.contains("analytics")
                || req_host.contains("stats");
            let reason = if is_tracker {
                "Tracker script"
            } else {
                "Ad path rule"
            };
            self.record_block(req_host, page_host, reason, is_tracker);
            return Some(reason);
        }

        if ads_on
            && (req_host == "youtube.com" || req_host.ends_with(".youtube.com"))
            && YOUTUBE_AD_PATH_KEYWORDS
                .iter()
                .any(|kw| path_and_query.contains(kw))
        {
            self.record_block(req_host, page_host, "YouTube ad break", false);
            return Some("YouTube ad break");
        }

        // Keep video segments & streaming CDNs untouched
        if matches_static_suffix(req_host, PROTECTED_VIDEO_HOSTS)
            || PROTECTED_MEDIA_EXTENSIONS
                .iter()
                .any(|ext| clean_path.ends_with(ext))
        {
            return None;
        }

        if matches_domain_set(req_host, &filters.exception_domains) {
            return None;
        }

        if ads_on {
            if matches_static_suffix(req_host, BUILT_IN_AD_DOMAINS)
                || matches_domain_set(req_host, &filters.ad_domains)
                || req_host.starts_with("adservice.google.")
            {
                self.record_block(req_host, page_host, "Ad network", false);
                return Some("Ad network");
            }
            if AD_PATH_KEYWORDS.iter().any(|kw| lower_url.contains(kw)) {
                self.record_block(req_host, page_host, "Ad script", false);
                return Some("Ad script");
            }
        }

        if trackers_on
            && (matches_static_suffix(req_host, BUILT_IN_TRACKER_DOMAINS)
                || matches_domain_set(req_host, &filters.tracker_domains))
        {
            self.record_block(req_host, page_host, "Tracker", true);
            return Some("Tracker");
        }

        if trackers_on
            && !page_host.is_empty()
            && !is_same_site(req_host, page_host)
            && matches_domain_set(req_host, &filters.third_party_domains)
        {
            self.record_block(req_host, page_host, "Third-party tracker", true);
            return Some("Third-party tracker");
        }

        None
    }

    pub fn stats_snapshot(&self) -> AdBlockStats {
        self.stats.read().map(|s| s.clone()).unwrap_or_default()
    }

    pub fn reset_stats(&self) {
        if let Ok(mut s) = self.stats.write() {
            let count = s.bundled_rule_count;
            *s = AdBlockStats {
                bundled_rule_count: count,
                ..Default::default()
            };
        }
    }

    fn record_block(&self, host: &str, page_host: &str, reason: &str, is_tracker: bool) {
        if let Ok(mut s) = self.stats.write() {
            s.total_blocked += 1;
            if is_tracker {
                s.trackers_blocked += 1;
            } else {
                s.ads_blocked += 1;
            }
            s.recent_blocked.insert(
                0,
                BlockedRequestEntry {
                    host: host.to_string(),
                    page_host: if page_host.is_empty() {
                        "Web".to_string()
                    } else {
                        page_host.to_string()
                    },
                    reason: reason.to_string(),
                    is_tracker,
                    timestamp_ms: now_epoch_ms(),
                },
            );
            s.recent_blocked.truncate(40);
        }
    }
}

fn matches_domain_set(host: &str, set: &HashSet<Box<str>>) -> bool {
    if set.is_empty() {
        return false;
    }
    let mut candidate = host;
    loop {
        if set.contains(candidate) {
            return true;
        }
        match candidate.find('.') {
            Some(idx) => candidate = &candidate[idx + 1..],
            None => return false,
        }
    }
}

fn matches_static_suffix(host: &str, domains: &[&str]) -> bool {
    let mut candidate = host;
    loop {
        if domains.iter().any(|d| *d == candidate) {
            return true;
        }
        match candidate.find('.') {
            Some(idx) => candidate = &candidate[idx + 1..],
            None => return false,
        }
    }
}

fn matches_host_path_rule(
    req_host: &str,
    path_and_query: &str,
    map: &HashMap<Box<str>, Vec<Box<str>>>,
) -> bool {
    if map.is_empty() {
        return false;
    }
    let mut candidate = req_host;
    loop {
        if let Some(paths) = map.get(candidate) {
            if paths.iter().any(|p| path_and_query.contains(p.as_ref())) {
                return true;
            }
        }
        match candidate.find('.') {
            Some(idx) => candidate = &candidate[idx + 1..],
            None => return false,
        }
    }
}

fn is_same_site(a: &str, b: &str) -> bool {
    if a == b {
        return true;
    }
    let reg = |h: &str| {
        let parts: Vec<&str> = h.split('.').collect();
        if parts.len() >= 2 {
            format!("{}.{}", parts[parts.len() - 2], parts[parts.len() - 1])
        } else {
            h.to_string()
        }
    };
    reg(a) == reg(b)
}

fn parse_domain_set_gz(bytes: &[u8], capacity_hint: usize) -> HashSet<Box<str>> {
    let mut set = HashSet::with_capacity(capacity_hint);
    if bytes.is_empty() {
        return set;
    }
    let decoder = GzDecoder::new(bytes);
    let reader = BufReader::new(decoder);
    for line in reader.lines().map_while(Result::ok) {
        let trimmed = line.trim();
        if trimmed.is_empty() || trimmed.starts_with('#') || trimmed.starts_with('!') {
            continue;
        }
        let lower = trimmed.to_ascii_lowercase();
        let clean = lower.strip_prefix("www.").unwrap_or(&lower);
        set.insert(clean.into());
    }
    set
}

fn parse_host_path_map_gz(bytes: &[u8]) -> (HashMap<Box<str>, Vec<Box<str>>>, usize) {
    let mut map: HashMap<Box<str>, Vec<Box<str>>> = HashMap::new();
    let mut count = 0usize;
    if bytes.is_empty() {
        return (map, count);
    }
    let mut text = String::new();
    if GzDecoder::new(bytes).read_to_string(&mut text).is_err() {
        return (map, count);
    }
    for line in text.lines() {
        let trimmed = line.trim();
        if trimmed.is_empty() || trimmed.starts_with('#') || trimmed.starts_with('!') {
            continue;
        }
        let lower = trimmed.to_ascii_lowercase();
        if let Some(slash_idx) = lower.find('/') {
            let host = lower[..slash_idx].trim();
            let host = host.strip_prefix("www.").unwrap_or(host);
            let path = &lower[slash_idx..];
            if !host.is_empty() && !path.is_empty() {
                map.entry(host.into()).or_default().push(path.into());
                count += 1;
            }
        }
    }
    (map, count)
}

fn now_epoch_ms() -> u64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis() as u64)
        .unwrap_or(0)
}
