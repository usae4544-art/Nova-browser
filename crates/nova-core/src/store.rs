use crate::models::{
    AdBlockRule, BookmarkItem, BrowserSettings, BrowserTab, DownloadItem, HistoryEntry, QuickNote,
};
use serde::{Deserialize, Serialize};
use std::path::Path;

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
pub struct NovaSnapshot {
    pub next_id: u64,
    pub settings: BrowserSettings,
    pub tabs: Vec<BrowserTab>,
    pub active_tab_id: u64,
    pub bookmarks: Vec<BookmarkItem>,
    pub history: Vec<HistoryEntry>,
    pub notes: Vec<QuickNote>,
    pub downloads: Vec<DownloadItem>,
    pub adblock_rules: Vec<AdBlockRule>,
}

impl NovaSnapshot {
    pub fn with_defaults() -> Self {
        let now = now_ms();
        let home = BrowserTab::new_home(1, false, now);
        Self {
            next_id: 100,
            settings: BrowserSettings::default(),
            tabs: vec![home],
            active_tab_id: 1,
            bookmarks: vec![
                BookmarkItem {
                    id: 10,
                    title: "Google".into(),
                    url: "https://www.google.com".into(),
                    folder: "Favorites".into(),
                    created_ms: now,
                },
                BookmarkItem {
                    id: 11,
                    title: "GitHub — Nova Browser".into(),
                    url: "https://github.com/usae4544-art/Nova-browser".into(),
                    folder: "Favorites".into(),
                    created_ms: now,
                },
                BookmarkItem {
                    id: 12,
                    title: "DuckDuckGo Privacy".into(),
                    url: "https://duckduckgo.com".into(),
                    folder: "Privacy".into(),
                    created_ms: now,
                },
                BookmarkItem {
                    id: 13,
                    title: "Wikipedia".into(),
                    url: "https://en.m.wikipedia.org".into(),
                    folder: "Reading".into(),
                    created_ms: now,
                },
            ],
            history: vec![],
            notes: vec![QuickNote {
                id: 20,
                title: "Welcome to Nova Rust v2.0".into(),
                body: "Powered by pure Rust + Slint GPU-accelerated UI with 222K+ native AdBlock rules and zero-GC smooth animations.".into(),
                updated_ms: now,
            }],
            downloads: vec![],
            adblock_rules: vec![],
        }
    }

    pub fn alloc_id(&mut self) -> u64 {
        self.next_id += 1;
        self.next_id
    }

    pub fn record_history(&mut self, url: &str, title: &str, host: &str) {
        if url.is_empty() || url.eq_ignore_ascii_case(crate::models::NOVA_HOME_URL) {
            return;
        }
        let now = now_ms();
        if let Some(existing) = self.history.iter_mut().find(|h| h.url == url) {
            existing.visit_count += 1;
            existing.visited_ms = now;
            if !title.is_empty() {
                existing.title = title.to_string();
            }
            // Move deduplicated entry to front
            let updated = existing.clone();
            self.history.retain(|h| h.url != url);
            self.history.insert(0, updated);
            return;
        }
        let id = self.alloc_id();
        self.history.insert(
            0,
            HistoryEntry {
                id,
                title: if title.is_empty() {
                    host.to_string()
                } else {
                    title.to_string()
                },
                url: url.to_string(),
                host: host.to_string(),
                visited_ms: now,
                visit_count: 1,
            },
        );
        self.history.truncate(500);
    }

    /// Saves atomically via temp file + rename so crashes never corrupt user data.
    pub fn save_to_file(&self, path: &Path) -> std::io::Result<()> {
        if let Some(parent) = path.parent() {
            std::fs::create_dir_all(parent)?;
        }
        let tmp = path.with_extension("json.tmp");
        // Never persist private/incognito tabs to disk!
        let mut sanitized = self.clone();
        sanitized.tabs.retain(|t| !t.is_private);
        if sanitized.tabs.is_empty() {
            let home = BrowserTab::new_home(1, false, now_ms());
            sanitized.active_tab_id = 1;
            sanitized.tabs.push(home);
        } else if !sanitized.tabs.iter().any(|t| t.id == sanitized.active_tab_id) {
            sanitized.active_tab_id = sanitized.tabs[0].id;
        }
        let json = serde_json::to_string_pretty(&sanitized)
            .map_err(|e| std::io::Error::new(std::io::ErrorKind::InvalidData, e))?;
        std::fs::write(&tmp, json)?;
        std::fs::rename(&tmp, path)?;
        Ok(())
    }

    pub fn load_from_file(path: &Path) -> Self {
        std::fs::read_to_string(path)
            .ok()
            .and_then(|s| serde_json::from_str::<NovaSnapshot>(&s).ok())
            .filter(|snap| !snap.tabs.is_empty())
            .unwrap_or_else(Self::with_defaults)
    }
}

pub fn now_ms() -> u64 {
    use std::time::{SystemTime, UNIX_EPOCH};
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis() as u64)
        .unwrap_or(0)
}
