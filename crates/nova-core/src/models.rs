use serde::{Deserialize, Serialize};

pub const NOVA_HOME_URL: &str = "nova://home";

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum ThemeMode {
    #[default]
    System,
    Dark,
    Light,
}

impl ThemeMode {
    pub fn as_index(self) -> i32 {
        match self {
            ThemeMode::System => 0,
            ThemeMode::Dark => 1,
            ThemeMode::Light => 2,
        }
    }

    pub fn from_index(index: i32) -> Self {
        match index {
            1 => ThemeMode::Dark,
            2 => ThemeMode::Light,
            _ => ThemeMode::System,
        }
    }

    pub fn label(self) -> &'static str {
        match self {
            ThemeMode::System => "System",
            ThemeMode::Dark => "Dark",
            ThemeMode::Light => "Light",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum SearchEngine {
    #[default]
    Google,
    DuckDuckGo,
    Bing,
    Brave,
    Yahoo,
}

impl SearchEngine {
    pub const ALL: [SearchEngine; 5] = [
        SearchEngine::Google,
        SearchEngine::DuckDuckGo,
        SearchEngine::Bing,
        SearchEngine::Brave,
        SearchEngine::Yahoo,
    ];

    pub fn label(self) -> &'static str {
        match self {
            SearchEngine::Google => "Google",
            SearchEngine::DuckDuckGo => "DuckDuckGo",
            SearchEngine::Bing => "Bing",
            SearchEngine::Brave => "Brave Search",
            SearchEngine::Yahoo => "Yahoo",
        }
    }

    pub fn search_url_template(self) -> &'static str {
        match self {
            SearchEngine::Google => "https://www.google.com/search?q=%s",
            SearchEngine::DuckDuckGo => "https://duckduckgo.com/?q=%s",
            SearchEngine::Bing => "https://www.bing.com/search?q=%s",
            SearchEngine::Brave => "https://search.brave.com/search?q=%s",
            SearchEngine::Yahoo => "https://search.yahoo.com/search?p=%s",
        }
    }

    pub fn home_url(self) -> &'static str {
        match self {
            SearchEngine::Google => "https://www.google.com",
            SearchEngine::DuckDuckGo => "https://duckduckgo.com",
            SearchEngine::Bing => "https://www.bing.com",
            SearchEngine::Brave => "https://search.brave.com",
            SearchEngine::Yahoo => "https://search.yahoo.com",
        }
    }

    pub fn as_index(self) -> i32 {
        match self {
            SearchEngine::Google => 0,
            SearchEngine::DuckDuckGo => 1,
            SearchEngine::Bing => 2,
            SearchEngine::Brave => 3,
            SearchEngine::Yahoo => 4,
        }
    }

    pub fn from_index(index: i32) -> Self {
        match index {
            1 => SearchEngine::DuckDuckGo,
            2 => SearchEngine::Bing,
            3 => SearchEngine::Brave,
            4 => SearchEngine::Yahoo,
            _ => SearchEngine::Google,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct BrowserTab {
    pub id: u64,
    pub url: String,
    pub title: String,
    pub is_private: bool,
    pub is_loading: bool,
    pub progress: i32,
    pub can_go_back: bool,
    pub can_go_forward: bool,
    pub has_ssl_error: bool,
    pub last_active_ms: u64,
}

impl BrowserTab {
    pub fn new_home(id: u64, is_private: bool, now_ms: u64) -> Self {
        Self {
            id,
            url: NOVA_HOME_URL.to_string(),
            title: if is_private {
                "Private Tab".to_string()
            } else {
                "Nova Home".to_string()
            },
            is_private,
            is_loading: false,
            progress: 0,
            can_go_back: false,
            can_go_forward: false,
            has_ssl_error: false,
            last_active_ms: now_ms,
        }
    }

    pub fn is_home(&self) -> bool {
        self.url.is_empty() || self.url.eq_ignore_ascii_case(NOVA_HOME_URL)
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct BookmarkItem {
    pub id: u64,
    pub title: String,
    pub url: String,
    pub folder: String,
    pub created_ms: u64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct HistoryEntry {
    pub id: u64,
    pub title: String,
    pub url: String,
    pub host: String,
    pub visited_ms: u64,
    pub visit_count: u32,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct QuickNote {
    pub id: u64,
    pub title: String,
    pub body: String,
    pub updated_ms: u64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct DownloadItem {
    pub id: u64,
    pub filename: String,
    pub url: String,
    #[serde(default)]
    pub local_path: String,
    pub media_kind: String,
    pub size_label: String,
    pub progress_percent: i32,
    pub status: String,
    pub created_ms: u64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct AdBlockRule {
    pub id: u64,
    pub pattern: String,
    pub is_allowlist: bool,
    pub enabled: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct BlockedRequestEntry {
    pub host: String,
    pub page_host: String,
    pub reason: String,
    pub is_tracker: bool,
    pub timestamp_ms: u64,
}

#[derive(Debug, Clone, Default, Serialize, Deserialize)]
pub struct AdBlockStats {
    pub total_blocked: u64,
    pub ads_blocked: u64,
    pub trackers_blocked: u64,
    pub bundled_rule_count: u64,
    pub recent_blocked: Vec<BlockedRequestEntry>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SpeedDialShortcut {
    pub label: String,
    pub badge: String,
    pub url: String,
    pub color_hex: u32,
}

impl SpeedDialShortcut {
    pub fn defaults() -> Vec<Self> {
        vec![
            Self {
                label: "Google".into(),
                badge: "G".into(),
                url: "https://www.google.com".into(),
                color_hex: 0x2563EB,
            },
            Self {
                label: "YouTube".into(),
                badge: "Y".into(),
                url: "https://m.youtube.com".into(),
                color_hex: 0xEF4444,
            },
            Self {
                label: "GitHub".into(),
                badge: "GH".into(),
                url: "https://github.com".into(),
                color_hex: 0x334155,
            },
            Self {
                label: "Reddit".into(),
                badge: "R".into(),
                url: "https://www.reddit.com".into(),
                color_hex: 0xEA580C,
            },
            Self {
                label: "Wikipedia".into(),
                badge: "W".into(),
                url: "https://en.m.wikipedia.org".into(),
                color_hex: 0x475569,
            },
            Self {
                label: "DuckDuckGo".into(),
                badge: "D".into(),
                url: "https://duckduckgo.com".into(),
                color_hex: 0xF97316,
            },
            Self {
                label: "X".into(),
                badge: "X".into(),
                url: "https://x.com".into(),
                color_hex: 0x1E293B,
            },
            Self {
                label: "News".into(),
                badge: "N".into(),
                url: "https://news.google.com".into(),
                color_hex: 0x0EA5E9,
            },
        ]
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct BrowserSettings {
    pub theme_mode: ThemeMode,
    pub search_engine: SearchEngine,
    pub ad_block_enabled: bool,
    pub tracker_block_enabled: bool,
    pub strip_tracking_params: bool,
    pub https_only_mode: bool,
    pub desktop_mode: bool,
    pub javascript_enabled: bool,
    pub third_party_cookies: bool,
    pub auto_dark_websites: bool,
    pub popup_blocking: bool,
    pub reduced_motion: bool,
    pub text_zoom_percent: i32,
    pub incognito_lock_enabled: bool,
    pub incognito_pin_hash: String,
    pub incognito_pin_salt: String,
    pub vpn_dns_server: String,
    pub vpn_doh_enabled: bool,
    pub vpn_netshield_enabled: bool,
}

impl Default for BrowserSettings {
    fn default() -> Self {
        Self {
            theme_mode: ThemeMode::System,
            search_engine: SearchEngine::Google,
            ad_block_enabled: true,
            tracker_block_enabled: true,
            strip_tracking_params: true,
            https_only_mode: false,
            desktop_mode: false,
            javascript_enabled: true,
            third_party_cookies: false,
            auto_dark_websites: true,
            popup_blocking: true,
            reduced_motion: false,
            text_zoom_percent: 100,
            incognito_lock_enabled: false,
            incognito_pin_hash: String::new(),
            incognito_pin_salt: String::new(),
            vpn_dns_server: "1.1.1.1".to_string(),
            vpn_doh_enabled: true,
            vpn_netshield_enabled: true,
        }
    }
}
