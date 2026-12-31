use crate::{
    BlockedEntryModel, BookmarkModel, DownloadModel, HistoryModel, MainWindow, NoteModel,
    NovaTheme, RuleModel, ShortcutModel, TabModel,
};
use nova_core::{
    models::{
        AdBlockRule, BrowserTab, QuickNote, SearchEngine, SpeedDialShortcut, ThemeMode,
        NOVA_HOME_URL,
    },
    security, store::now_ms, url_resolver, AdBlockEngine, NovaSnapshot,
};
use slint::{Color, ComponentHandle, ModelRc, SharedString, Timer, TimerMode, VecModel};
use std::cell::RefCell;
use std::path::PathBuf;
use std::rc::Rc;
use std::sync::{Arc, OnceLock};
use std::time::Duration;

// Embed the real 222K+ gzipped filter lists straight into the native Rust binary for instant zero-IO loading
static AD_DOMAINS_GZ: &[u8] =
    include_bytes!("../../../app/src/main/assets/adblock/ad_domains.txt.gz");
static TRACKER_DOMAINS_GZ: &[u8] =
    include_bytes!("../../../app/src/main/assets/adblock/tracker_domains.txt.gz");
static THIRD_PARTY_GZ: &[u8] =
    include_bytes!("../../../app/src/main/assets/adblock/third_party_domains.txt.gz");
static EXCEPTIONS_GZ: &[u8] =
    include_bytes!("../../../app/src/main/assets/adblock/exception_domains.txt.gz");
static HOST_PATH_GZ: &[u8] =
    include_bytes!("../../../app/src/main/assets/adblock/host_path_rules.txt.gz");

static GLOBAL_ADBLOCK: OnceLock<Arc<AdBlockEngine>> = OnceLock::new();

pub fn global_adblock() -> Arc<AdBlockEngine> {
    GLOBAL_ADBLOCK
        .get_or_init(|| Arc::new(AdBlockEngine::new()))
        .clone()
}

pub struct AppController {
    pub ui: slint::Weak<MainWindow>,
    pub state: NovaSnapshot,
    pub adblock: Arc<AdBlockEngine>,
    pub store_path: PathBuf,
    pub system_is_dark: bool,
    pub pending_private_unlock: bool,
    pub vault_unlocked: bool,
    pub pulse_t: f32,
    pub last_wv_state: Option<(bool, bool, i32, i32)>,
}

impl AppController {
    pub fn new(ui: &MainWindow, store_path: PathBuf, has_native_webview: bool) -> Rc<RefCell<Self>> {
        let adblock = global_adblock();
        let state = NovaSnapshot::load_from_file(&store_path);
        adblock.set_enabled(
            state.settings.ad_block_enabled,
            state.settings.tracker_block_enabled,
        );
        adblock.update_custom_rules(&state.adblock_rules);

        ui.set_has_native_webview(has_native_webview);

        let shortcuts: Vec<ShortcutModel> = SpeedDialShortcut::defaults()
            .into_iter()
            .map(|s| ShortcutModel {
                label: s.label.into(),
                badge: s.badge.into(),
                url: s.url.into(),
                bg_color: color_from_rgb(s.color_hex),
            })
            .collect();
        ui.set_shortcuts(ModelRc::new(VecModel::from(shortcuts)));

        let ctrl = Rc::new(RefCell::new(Self {
            ui: ui.as_weak(),
            state,
            adblock: adblock.clone(),
            store_path,
            system_is_dark: true,
            pending_private_unlock: false,
            vault_unlocked: false,
            pulse_t: 0.0,
            last_wv_state: None,
        }));

        ctrl.borrow_mut().sync_all();
        Self::bind_callbacks(ui, &ctrl);
        Self::start_ambient_timers(ui, &ctrl);

        // Load 222K+ gzipped filter rules off the UI thread so Frame 1 renders instantaneously
        let weak_ui = ui.as_weak();
        let engine_bg = adblock;
        std::thread::spawn(move || {
            let count = engine_bg.load_bundled_gzip_slices(
                AD_DOMAINS_GZ,
                TRACKER_DOMAINS_GZ,
                THIRD_PARTY_GZ,
                EXCEPTIONS_GZ,
                HOST_PATH_GZ,
            );
            let _ = slint::invoke_from_event_loop(move || {
                if let Some(w) = weak_ui.upgrade() {
                    w.set_bundled_rules(count as i32);
                }
            });
        });

        ctrl
    }

    pub fn active_tab(&self) -> &BrowserTab {
        self.state
            .tabs
            .iter()
            .find(|t| t.id == self.state.active_tab_id)
            .unwrap_or(&self.state.tabs[0])
    }

    pub fn active_tab_mut(&mut self) -> &mut BrowserTab {
        let id = self.state.active_tab_id;
        if let Some(pos) = self.state.tabs.iter().position(|t| t.id == id) {
            &mut self.state.tabs[pos]
        } else {
            &mut self.state.tabs[0]
        }
    }

    pub fn save(&self) {
        let _ = self.state.save_to_file(&self.store_path);
    }

    pub fn show_toast(&self, msg: &str) {
        let Some(ui) = self.ui.upgrade() else {
            return;
        };
        ui.set_toast_text(msg.into());
        ui.set_toast_visible(true);
        let weak = ui.as_weak();
        Timer::single_shot(Duration::from_millis(2200), move || {
            if let Some(w) = weak.upgrade() {
                w.set_toast_visible(false);
            }
        });
    }

    pub fn sync_theme(&self, ui: &MainWindow) {
        let active_private = self.active_tab().is_private;
        let mode = self.state.settings.theme_mode;
        let effective_dark = if active_private {
            true
        } else {
            match mode {
                ThemeMode::Dark => true,
                ThemeMode::Light => false,
                ThemeMode::System => self.system_is_dark,
            }
        };
        let theme = ui.global::<NovaTheme>();
        theme.set_theme_mode(mode.as_index());
        theme.set_is_incognito(active_private);
        theme.set_is_dark(effective_dark);
        theme.set_reduced_motion(self.state.settings.reduced_motion);

        #[cfg(target_os = "android")]
        crate::android_bridge::sync_system_bars(effective_dark);
    }

    pub fn sync_all(&mut self) {
        let Some(ui) = self.ui.upgrade() else {
            return;
        };
        self.sync_theme(&ui);

        let active = self.active_tab();
        let is_web = !active.is_home();
        let sec = security::classify_url_security(&active.url, active.has_ssl_error);
        let warning = security::detect_suspicious_url_warning(&active.url).unwrap_or("");
        let is_bookmarked = is_web && self.state.bookmarks.iter().any(|b| b.url == active.url);

        ui.set_is_private_tab(active.is_private);
        ui.set_is_web_tab(is_web);
        ui.set_is_loading(active.is_loading);
        ui.set_load_progress(active.progress);
        ui.set_security_state(sec.as_code());
        ui.set_can_go_back(active.can_go_back);
        ui.set_can_go_forward(active.can_go_forward);
        ui.set_current_url(active.url.clone().into());
        ui.set_current_title(active.title.clone().into());
        ui.set_address_text(if is_web {
            active.url.clone().into()
        } else {
            SharedString::default()
        });
        ui.set_is_bookmarked(is_bookmarked);
        ui.set_suspicious_warning(warning.into());

        // Settings
        let s = &self.state.settings;
        ui.set_search_engine_name(s.search_engine.label().into());
        ui.set_search_engine_idx(s.search_engine.as_index());
        ui.set_ad_block_on(s.ad_block_enabled);
        ui.set_tracker_block_on(s.tracker_block_enabled);
        ui.set_strip_params_on(s.strip_tracking_params);
        ui.set_https_only_on(s.https_only_mode);
        ui.set_desktop_mode_on(s.desktop_mode);
        ui.set_javascript_on(s.javascript_enabled);
        ui.set_auto_dark_on(s.auto_dark_websites);
        ui.set_popup_block_on(s.popup_blocking);
        ui.set_vault_lock_on(s.incognito_lock_enabled);
        ui.set_text_zoom(s.text_zoom_percent);
        ui.set_vpn_dns(s.vpn_dns_server.clone().into());

        // Tabs
        let mut normal_count = 0i32;
        let mut private_count = 0i32;
        let tab_models: Vec<TabModel> = self
            .state
            .tabs
            .iter()
            .map(|t| {
                if t.is_private {
                    private_count += 1;
                } else {
                    normal_count += 1;
                }
                let host = url_resolver::display_host_or_title(&t.url, &t.title);
                let badge = host
                    .chars()
                    .next()
                    .map(|c| c.to_ascii_uppercase().to_string())
                    .unwrap_or_else(|| "N".into());
                TabModel {
                    id: t.id as i32,
                    title: t.title.clone().into(),
                    host: host.into(),
                    url: t.url.clone().into(),
                    is_private: t.is_private,
                    is_home: t.is_home(),
                    is_loading: t.is_loading,
                    progress: t.progress,
                    is_active: t.id == self.state.active_tab_id,
                    badge_letter: badge.into(),
                }
            })
            .collect();
        ui.set_normal_tab_count(normal_count);
        ui.set_private_tab_count(private_count);
        ui.set_tabs(ModelRc::new(VecModel::from(tab_models)));

        // Bookmarks
        let bm_models: Vec<BookmarkModel> = self
            .state
            .bookmarks
            .iter()
            .map(|b| BookmarkModel {
                id: b.id as i32,
                title: b.title.clone().into(),
                url: b.url.clone().into(),
                folder: b.folder.clone().into(),
            })
            .collect();
        ui.set_bookmarks(ModelRc::new(VecModel::from(bm_models)));

        // History
        let h_models: Vec<HistoryModel> = self
            .state
            .history
            .iter()
            .map(|h| HistoryModel {
                id: h.id as i32,
                title: h.title.clone().into(),
                url: h.url.clone().into(),
                host: h.host.clone().into(),
                visit_count: h.visit_count as i32,
            })
            .collect();
        ui.set_history(ModelRc::new(VecModel::from(h_models)));

        // Downloads
        let d_models: Vec<DownloadModel> = self
            .state
            .downloads
            .iter()
            .map(|d| DownloadModel {
                id: d.id as i32,
                filename: d.filename.clone().into(),
                local_path: d.local_path.clone().into(),
                media_kind: d.media_kind.clone().into(),
                size_label: d.size_label.clone().into(),
                progress: d.progress_percent,
                status: d.status.clone().into(),
            })
            .collect();
        ui.set_downloads(ModelRc::new(VecModel::from(d_models)));

        // Notes
        let n_models: Vec<NoteModel> = self
            .state
            .notes
            .iter()
            .map(|n| NoteModel {
                id: n.id as i32,
                title: n.title.clone().into(),
                body: n.body.clone().into(),
            })
            .collect();
        ui.set_notes(ModelRc::new(VecModel::from(n_models)));

        // Custom Rules
        let r_models: Vec<RuleModel> = self
            .state
            .adblock_rules
            .iter()
            .map(|r| RuleModel {
                id: r.id as i32,
                pattern: r.pattern.clone().into(),
                is_allowlist: r.is_allowlist,
                enabled: r.enabled,
            })
            .collect();
        ui.set_custom_rules(ModelRc::new(VecModel::from(r_models)));

        self.sync_stats_only(&ui);
        self.sync_webview_visibility(&ui);
    }

    pub fn sync_stats_only(&self, ui: &MainWindow) {
        let stats = self.adblock.stats_snapshot();
        ui.set_total_blocked(stats.total_blocked as i32);
        ui.set_ads_blocked(stats.ads_blocked as i32);
        ui.set_trackers_blocked(stats.trackers_blocked as i32);
        if stats.bundled_rule_count > 0 {
            ui.set_bundled_rules(stats.bundled_rule_count as i32);
        }
        let recent: Vec<BlockedEntryModel> = stats
            .recent_blocked
            .into_iter()
            .map(|e| BlockedEntryModel {
                host: e.host.into(),
                page_host: e.page_host.into(),
                reason: e.reason.into(),
                is_tracker: e.is_tracker,
            })
            .collect();
        ui.set_recent_blocked(ModelRc::new(VecModel::from(recent)));
    }

    pub fn sync_webview_visibility(&mut self, ui: &MainWindow) {
        let show = ui.get_active_route().as_str() == "web"
            && !ui.get_menu_open()
            && !ui.get_vault_prompt_open();
        #[cfg(target_os = "android")]
        {
            let should_handle_back = ui.get_menu_open()
                || ui.get_vault_prompt_open()
                || ui.get_active_route().as_str() != "home";
            crate::android_bridge::set_back_should_handle(should_handle_back);
            let top_px = ui.get_webview_top_px();
            let bottom_px = ui.get_webview_bottom_px();
            let key = (
                show,
                self.active_tab().is_private,
                top_px.round() as i32,
                bottom_px.round() as i32,
            );
            if self.last_wv_state != Some(key) {
                self.last_wv_state = Some(key);
                crate::android_bridge::set_webview_visible(
                    show,
                    self.active_tab().is_private,
                    top_px,
                    bottom_px,
                );
            }
        }
        #[cfg(not(target_os = "android"))]
        let _ = show;
    }

    pub fn navigate_to(&mut self, raw_input: &str) {
        let mut resolved = url_resolver::resolve_input(
            raw_input,
            self.state.settings.search_engine,
            self.state.settings.https_only_mode,
        );
        if self.state.settings.strip_tracking_params {
            resolved = url_resolver::strip_tracking_params(&resolved);
        }
        let is_home = resolved.eq_ignore_ascii_case(NOVA_HOME_URL);
        let is_private = self.active_tab().is_private;
        let host = url_resolver::display_host_or_title(&resolved, "");

        let tab = self.active_tab_mut();
        tab.url = resolved.clone();
        tab.title = if is_home {
            if is_private {
                "Private Tab".into()
            } else {
                "Nova Home".into()
            }
        } else {
            host.clone()
        };
        tab.is_loading = !is_home;
        tab.progress = if is_home { 0 } else { 18 };
        tab.has_ssl_error = false;
        tab.last_active_ms = now_ms();

        if !is_home && !is_private {
            self.state
                .record_history(&resolved, &host, &url_resolver::extract_host(&resolved));
            self.save();
        }

        if let Some(ui) = self.ui.upgrade() {
            ui.set_active_route(if is_home { "home" } else { "web" }.into());
            ui.set_menu_open(false);
        }

        #[cfg(target_os = "android")]
        if !is_home {
            crate::android_bridge::load_url(&resolved, is_private);
        }

        self.sync_all();
    }

    pub fn create_new_tab(&mut self, is_private: bool) {
        if is_private && self.state.settings.incognito_lock_enabled && !self.vault_unlocked {
            self.pending_private_unlock = true;
            if let Some(ui) = self.ui.upgrade() {
                ui.set_vault_pin_entered("".into());
                ui.set_vault_pin_error("".into());
                ui.set_vault_prompt_open(true);
            }
            self.sync_all();
            #[cfg(target_os = "android")]
            crate::android_bridge::prompt_biometric();
            return;
        }
        let id = self.state.alloc_id();
        let tab = BrowserTab::new_home(id, is_private, now_ms());
        self.state.tabs.push(tab);
        self.state.active_tab_id = id;
        if let Some(ui) = self.ui.upgrade() {
            ui.set_active_route("home".into());
            ui.set_tab_switcher_mode(if is_private { 1 } else { 0 });
        }
        if !is_private {
            self.save();
        }
        self.sync_all();
    }

    pub fn select_tab(&mut self, id: u64) {
        if let Some(tab) = self.state.tabs.iter().find(|t| t.id == id) {
            let is_home = tab.is_home();
            let is_private = tab.is_private;
            let url = tab.url.clone();
            self.state.active_tab_id = id;
            if let Some(ui) = self.ui.upgrade() {
                ui.set_active_route(if is_home { "home" } else { "web" }.into());
            }
            #[cfg(target_os = "android")]
            if !is_home {
                crate::android_bridge::load_url(&url, is_private);
            }
            #[cfg(not(target_os = "android"))]
            let _ = (is_private, url);
            self.sync_all();
        }
    }

    pub fn close_tab(&mut self, id: u64) {
        if self.state.tabs.len() <= 1 {
            let home = BrowserTab::new_home(self.state.alloc_id(), false, now_ms());
            self.state.active_tab_id = home.id;
            self.state.tabs = vec![home];
        } else {
            self.state.tabs.retain(|t| t.id != id);
            if self.state.active_tab_id == id {
                self.state.active_tab_id = self.state.tabs.last().map(|t| t.id).unwrap_or(1);
            }
        }
        let is_home = self.active_tab().is_home();
        if let Some(ui) = self.ui.upgrade() {
            if ui.get_active_route().as_str() == "web" && is_home {
                ui.set_active_route("home".into());
            }
        }
        self.save();
        self.sync_all();
    }

    pub fn burn_private_tabs(&mut self) {
        self.state.tabs.retain(|t| !t.is_private);
        if self.state.tabs.is_empty() {
            let home = BrowserTab::new_home(self.state.alloc_id(), false, now_ms());
            self.state.active_tab_id = home.id;
            self.state.tabs.push(home);
        } else if !self
            .state
            .tabs
            .iter()
            .any(|t| t.id == self.state.active_tab_id)
        {
            self.state.active_tab_id = self.state.tabs[0].id;
        }
        self.vault_unlocked = false;
        #[cfg(target_os = "android")]
        crate::android_bridge::burn_private_session();
        if let Some(ui) = self.ui.upgrade() {
            ui.set_tab_switcher_mode(0);
            ui.set_active_route("home".into());
        }
        self.sync_all();
        self.show_toast("Private session wiped");
    }

    fn bind_callbacks(ui: &MainWindow, ctrl: &Rc<RefCell<Self>>) {
        {
            let c = ctrl.clone();
            ui.on_navigate_input(move |input| c.borrow_mut().navigate_to(input.as_str()));
        }
        {
            let c = ctrl.clone();
            ui.on_open_url(move |url| c.borrow_mut().navigate_to(url.as_str()));
        }
        {
            let c = ctrl.clone();
            ui.on_go_home(move || {
                let mut b = c.borrow_mut();
                if let Some(ui) = b.ui.upgrade() {
                    let route = ui.get_active_route();
                    if route.as_str() == "home" {
                        return;
                    }
                    ui.set_active_route("home".into());
                    ui.set_menu_open(false);
                }
                let tab = b.active_tab_mut();
                tab.url = NOVA_HOME_URL.into();
                tab.title = if tab.is_private {
                    "Private Tab".into()
                } else {
                    "Nova Home".into()
                };
                tab.is_loading = false;
                tab.progress = 0;
                b.sync_all();
            });
        }
        {
            let c = ctrl.clone();
            ui.on_go_back(move || {
                let mut b = c.borrow_mut();
                if let Some(ui) = b.ui.upgrade() {
                    let route = ui.get_active_route().to_string();
                    if route == "web" && b.active_tab().can_go_back {
                        #[cfg(target_os = "android")]
                        crate::android_bridge::go_back();
                        return;
                    }
                    if route != "home" {
                        let back_route = if route == "web" || b.active_tab().is_home() {
                            "home"
                        } else {
                            "web"
                        };
                        ui.set_active_route(back_route.into());
                        b.sync_webview_visibility(&ui);
                    }
                }
            });
        }
        {
            ui.on_go_forward(move || {
                #[cfg(target_os = "android")]
                crate::android_bridge::go_forward();
            });
        }
        {
            let c = ctrl.clone();
            ui.on_reload_or_stop(move || {
                let b = c.borrow();
                if b.active_tab().is_loading {
                    #[cfg(target_os = "android")]
                    crate::android_bridge::stop_loading();
                } else {
                    #[cfg(target_os = "android")]
                    crate::android_bridge::reload();
                }
                b.show_toast("Reloading page");
            });
        }
        {
            let c = ctrl.clone();
            ui.on_open_route(move |route| {
                let mut b = c.borrow_mut();
                if let Some(ui) = b.ui.upgrade() {
                    ui.set_active_route(route);
                    b.sync_stats_only(&ui);
                    b.sync_webview_visibility(&ui);
                }
            });
        }
        {
            let c = ctrl.clone();
            ui.on_select_tab(move |id| c.borrow_mut().select_tab(id as u64));
        }
        {
            let c = ctrl.clone();
            ui.on_close_tab(move |id| c.borrow_mut().close_tab(id as u64));
        }
        {
            let c = ctrl.clone();
            ui.on_new_tab(move |is_priv| c.borrow_mut().create_new_tab(is_priv));
        }
        {
            let c = ctrl.clone();
            ui.on_burn_private_tabs(move || c.borrow_mut().burn_private_tabs());
        }
        {
            let c = ctrl.clone();
            ui.on_toggle_private_quick(move || {
                let is_priv = c.borrow().active_tab().is_private;
                if is_priv {
                    let first_normal = c
                        .borrow()
                        .state
                        .tabs
                        .iter()
                        .find(|t| !t.is_private)
                        .map(|t| t.id);
                    if let Some(id) = first_normal {
                        c.borrow_mut().select_tab(id);
                    } else {
                        c.borrow_mut().create_new_tab(false);
                    }
                } else {
                    c.borrow_mut().create_new_tab(true);
                }
            });
        }
        {
            let c = ctrl.clone();
            ui.on_theme_changed(move |idx| {
                let mut b = c.borrow_mut();
                b.state.settings.theme_mode = ThemeMode::from_index(idx);
                b.save();
                b.sync_all();
            });
        }
        {
            let c = ctrl.clone();
            ui.on_search_engine_changed(move |idx| {
                let mut b = c.borrow_mut();
                b.state.settings.search_engine = SearchEngine::from_index(idx);
                b.save();
                b.sync_all();
            });
        }
        {
            let c = ctrl.clone();
            ui.on_toggle_adblock(move |on| {
                let mut b = c.borrow_mut();
                b.state.settings.ad_block_enabled = on;
                b.adblock
                    .set_enabled(on, b.state.settings.tracker_block_enabled);
                b.save();
                b.sync_all();
                b.show_toast(if on { "AdBlock ON" } else { "AdBlock Paused" });
            });
        }
        {
            let c = ctrl.clone();
            ui.on_toggle_trackers(move |on| {
                let mut b = c.borrow_mut();
                b.state.settings.tracker_block_enabled = on;
                b.adblock.set_enabled(b.state.settings.ad_block_enabled, on);
                b.save();
                b.sync_all();
            });
        }
        {
            let c = ctrl.clone();
            ui.on_toggle_strip_params(move |on| {
                let mut b = c.borrow_mut();
                b.state.settings.strip_tracking_params = on;
                b.save();
                b.sync_all();
            });
        }
        {
            let c = ctrl.clone();
            ui.on_toggle_https(move |on| {
                let mut b = c.borrow_mut();
                b.state.settings.https_only_mode = on;
                b.save();
                b.sync_all();
            });
        }
        {
            let c = ctrl.clone();
            ui.on_toggle_desktop(move |on| {
                let mut b = c.borrow_mut();
                b.state.settings.desktop_mode = on;
                b.save();
                #[cfg(target_os = "android")]
                crate::android_bridge::apply_web_settings(&b.state.settings);
                b.sync_all();
                b.show_toast(if on { "Desktop mode ON" } else { "Mobile mode ON" });
            });
        }
        {
            let c = ctrl.clone();
            ui.on_toggle_js(move |on| {
                let mut b = c.borrow_mut();
                b.state.settings.javascript_enabled = on;
                b.save();
                #[cfg(target_os = "android")]
                crate::android_bridge::apply_web_settings(&b.state.settings);
                b.sync_all();
            });
        }
        {
            let c = ctrl.clone();
            ui.on_toggle_auto_dark(move |on| {
                let mut b = c.borrow_mut();
                b.state.settings.auto_dark_websites = on;
                b.save();
                #[cfg(target_os = "android")]
                crate::android_bridge::apply_web_settings(&b.state.settings);
                b.sync_all();
            });
        }
        {
            let c = ctrl.clone();
            ui.on_toggle_popup(move |on| {
                let mut b = c.borrow_mut();
                b.state.settings.popup_blocking = on;
                b.save();
                b.sync_all();
            });
        }
        {
            let c = ctrl.clone();
            ui.on_toggle_reduced_motion(move |on| {
                let mut b = c.borrow_mut();
                b.state.settings.reduced_motion = on;
                b.save();
                b.sync_all();
            });
        }
        {
            let c = ctrl.clone();
            ui.on_toggle_vault_lock(move |on| {
                let mut b = c.borrow_mut();
                b.state.settings.incognito_lock_enabled = on;
                if on && b.state.settings.incognito_pin_hash.is_empty() {
                    let salt = security::generate_salt();
                    b.state.settings.incognito_pin_hash = security::hash_pin("2580", &salt);
                    b.state.settings.incognito_pin_salt = salt;
                }
                b.save();
                b.sync_all();
                b.show_toast(if on {
                    "Vault PIN enabled (2580)"
                } else {
                    "Vault PIN disabled"
                });
            });
        }
        {
            let c = ctrl.clone();
            ui.on_change_zoom(move |delta| {
                let mut b = c.borrow_mut();
                b.state.settings.text_zoom_percent =
                    (b.state.settings.text_zoom_percent + delta).clamp(70, 180);
                b.save();
                #[cfg(target_os = "android")]
                crate::android_bridge::apply_web_settings(&b.state.settings);
                b.sync_all();
            });
        }
        {
            let c = ctrl.clone();
            ui.on_toggle_bookmark(move || {
                let mut b = c.borrow_mut();
                let active = b.active_tab().clone();
                if active.is_home() {
                    return;
                }
                if let Some(pos) = b.state.bookmarks.iter().position(|x| x.url == active.url) {
                    b.state.bookmarks.remove(pos);
                    b.show_toast("Bookmark removed");
                } else {
                    let id = b.state.alloc_id();
                    b.state.bookmarks.insert(
                        0,
                        nova_core::BookmarkItem {
                            id,
                            title: active.title,
                            url: active.url,
                            folder: "Favorites".into(),
                            created_ms: now_ms(),
                        },
                    );
                    b.show_toast("Saved to Bookmarks");
                }
                b.save();
                b.sync_all();
            });
        }
        {
            let c = ctrl.clone();
            ui.on_delete_bookmark(move |id| {
                let mut b = c.borrow_mut();
                b.state.bookmarks.retain(|x| x.id != id as u64);
                b.save();
                b.sync_all();
            });
        }
        {
            let c = ctrl.clone();
            ui.on_clear_history(move || {
                let mut b = c.borrow_mut();
                b.state.history.clear();
                b.save();
                b.sync_all();
                b.show_toast("History cleared");
            });
        }
        {
            let c = ctrl.clone();
            ui.on_save_note(move |title, body| {
                let mut b = c.borrow_mut();
                let id = b.state.alloc_id();
                b.state.notes.insert(
                    0,
                    QuickNote {
                        id,
                        title: if title.trim().is_empty() {
                            "Untitled Note".into()
                        } else {
                            title.to_string()
                        },
                        body: body.to_string(),
                        updated_ms: now_ms(),
                    },
                );
                b.save();
                b.sync_all();
                b.show_toast("Note saved");
            });
        }
        {
            let c = ctrl.clone();
            ui.on_delete_note(move |id| {
                let mut b = c.borrow_mut();
                b.state.notes.retain(|n| n.id != id as u64);
                b.save();
                b.sync_all();
            });
        }
        {
            let c = ctrl.clone();
            ui.on_add_custom_rule(move |pattern, is_allowlist| {
                let mut b = c.borrow_mut();
                let clean = pattern.trim().to_ascii_lowercase();
                if clean.is_empty() {
                    return;
                }
                let id = b.state.alloc_id();
                b.state.adblock_rules.insert(
                    0,
                    AdBlockRule {
                        id,
                        pattern: clean,
                        is_allowlist,
                        enabled: true,
                    },
                );
                b.adblock.update_custom_rules(&b.state.adblock_rules);
                b.save();
                b.sync_all();
                b.show_toast(if is_allowlist {
                    "Site allowlisted"
                } else {
                    "Block rule added"
                });
            });
        }
        {
            let c = ctrl.clone();
            ui.on_delete_custom_rule(move |id| {
                let mut b = c.borrow_mut();
                b.state.adblock_rules.retain(|r| r.id != id as u64);
                b.adblock.update_custom_rules(&b.state.adblock_rules);
                b.save();
                b.sync_all();
            });
        }
        {
            let c = ctrl.clone();
            ui.on_reset_shield_stats(move || {
                let b = c.borrow();
                b.adblock.reset_stats();
                if let Some(ui) = b.ui.upgrade() {
                    b.sync_stats_only(&ui);
                }
                b.show_toast("Shield counters reset");
            });
        }
        {
            let c = ctrl.clone();
            ui.on_copy_current_url(move || {
                let b = c.borrow();
                #[cfg(target_os = "android")]
                crate::android_bridge::copy_to_clipboard(&b.active_tab().url);
                b.show_toast("URL copied");
            });
        }
        {
            let c = ctrl.clone();
            ui.on_vault_digit(move |digit| {
                let mut b = c.borrow_mut();
                let Some(ui) = b.ui.upgrade() else {
                    return;
                };
                let mut entered = ui.get_vault_pin_entered().to_string();
                if entered.len() >= 4 {
                    return;
                }
                entered.push_str(digit.as_str());
                ui.set_vault_pin_entered(entered.clone().into());
                ui.set_vault_pin_error("".into());
                if entered.len() == 4 {
                    let ok = security::verify_pin(
                        &entered,
                        &b.state.settings.incognito_pin_hash,
                        &b.state.settings.incognito_pin_salt,
                    );
                    if ok {
                        b.vault_unlocked = true;
                        ui.set_vault_prompt_open(false);
                        ui.set_vault_pin_entered("".into());
                        if b.pending_private_unlock {
                            b.pending_private_unlock = false;
                            b.create_new_tab(true);
                        }
                    } else {
                        ui.set_vault_pin_entered("".into());
                        ui.set_vault_pin_error("Incorrect PIN. Try again.".into());
                    }
                }
            });
        }
        {
            let c = ctrl.clone();
            ui.on_vault_backspace(move || {
                if let Some(ui) = c.borrow().ui.upgrade() {
                    let mut entered = ui.get_vault_pin_entered().to_string();
                    entered.pop();
                    ui.set_vault_pin_entered(entered.into());
                }
            });
        }
        {
            let c = ctrl.clone();
            ui.on_vault_cancel(move || {
                let mut b = c.borrow_mut();
                b.pending_private_unlock = false;
                if let Some(ui) = b.ui.upgrade() {
                    ui.set_vault_prompt_open(false);
                    ui.set_vault_pin_entered("".into());
                    b.sync_webview_visibility(&ui);
                }
            });
        }
        {
            let c = ctrl.clone();
            ui.on_toggle_vpn(move |enable| {
                let b = c.borrow();
                let dns = b.state.settings.vpn_dns_server.clone();
                #[cfg(target_os = "android")]
                crate::android_bridge::toggle_vpn(enable, &dns);
                #[cfg(not(target_os = "android"))]
                {
                    let _ = dns;
                    if let Some(ui) = b.ui.upgrade() {
                        ui.set_vpn_active(enable);
                    }
                }
                b.show_toast(if enable {
                    "Starting NetShield VPN…"
                } else {
                    "NetShield VPN stopped"
                });
            });
        }
        {
            let c = ctrl.clone();
            ui.on_set_vpn_dns(move |dns| {
                let mut b = c.borrow_mut();
                b.state.settings.vpn_dns_server = dns.to_string();
                b.save();
                b.sync_all();
                b.show_toast(&format!("DNS set to {dns}"));
            });
        }
        {
            let c = ctrl.clone();
            ui.on_toggle_bg_audio(move |enable| {
                let b = c.borrow();
                if let Some(ui) = b.ui.upgrade() {
                    ui.set_bg_audio_on(enable);
                }
                #[cfg(target_os = "android")]
                crate::android_bridge::toggle_background_audio(enable, &b.active_tab().title);
                b.show_toast(if enable {
                    "Background audio ON"
                } else {
                    "Background audio OFF"
                });
            });
        }
        {
            #[cfg(not(target_os = "android"))]
            let c = ctrl.clone();
            ui.on_open_qr(move || {
                #[cfg(target_os = "android")]
                crate::android_bridge::open_qr_scanner();
                #[cfg(not(target_os = "android"))]
                c.borrow().show_toast("QR Scanner requires Android camera");
            });
        }
        {
            #[cfg(not(target_os = "android"))]
            let c = ctrl.clone();
            ui.on_open_download(move |path, title| {
                #[cfg(target_os = "android")]
                crate::android_bridge::open_media_viewer(path.as_str(), title.as_str());
                #[cfg(not(target_os = "android"))]
                {
                    let _ = (path, title);
                    c.borrow().show_toast("Built-in viewer opens on Android");
                }
            });
        }
        {
            #[cfg(not(target_os = "android"))]
            let c = ctrl.clone();
            ui.on_biometric_unlock(move || {
                #[cfg(target_os = "android")]
                crate::android_bridge::prompt_biometric();
                #[cfg(not(target_os = "android"))]
                c.borrow().show_toast("Fingerprint prompt runs on Android");
            });
        }
    }

    fn start_ambient_timers(ui: &MainWindow, ctrl: &Rc<RefCell<Self>>) {
        // Cinematic 4-pass VFX breakdown launch splash (Wireframe -> Engine -> Shield -> Portal Reveal)
        if ctrl.borrow().state.settings.reduced_motion {
            ui.set_splash_active(false);
        } else {
            let w1 = ui.as_weak();
            Timer::single_shot(Duration::from_millis(320), move || {
                if let Some(w) = w1.upgrade() {
                    w.set_splash_step(1);
                }
            });
            let w2 = ui.as_weak();
            Timer::single_shot(Duration::from_millis(640), move || {
                if let Some(w) = w2.upgrade() {
                    w.set_splash_step(2);
                }
            });
            let w3 = ui.as_weak();
            Timer::single_shot(Duration::from_millis(980), move || {
                if let Some(w) = w3.upgrade() {
                    w.set_splash_step(3);
                }
            });
            let w4 = ui.as_weak();
            Timer::single_shot(Duration::from_millis(1320), move || {
                if let Some(w) = w4.upgrade() {
                    w.set_splash_opacity(0.0);
                }
            });
            let w5 = ui.as_weak();
            Timer::single_shot(Duration::from_millis(1700), move || {
                if let Some(w) = w5.upgrade() {
                    w.set_splash_active(false);
                }
            });
        }

        // Smooth 30fps ambient orb pulse when Home screen is visible (pauses when reduced-motion is ON)
        let pulse_timer = Box::leak(Box::new(Timer::default()));
        let weak_ui = ui.as_weak();
        let c = ctrl.clone();
        pulse_timer.start(TimerMode::Repeated, Duration::from_millis(33), move || {
            let Some(w) = weak_ui.upgrade() else {
                return;
            };
            let mut b = c.borrow_mut();
            if b.state.settings.reduced_motion || w.get_active_route().as_str() != "home" {
                return;
            }
            b.pulse_t += 0.08;
            let phase = (b.pulse_t.sin() + 1.0) * 0.5;
            w.set_pulse_phase(phase);
        });

        // Periodic lightweight shield telemetry sync while browsing web pages
        let stats_timer = Box::leak(Box::new(Timer::default()));
        let weak_ui2 = ui.as_weak();
        let c2 = ctrl.clone();
        stats_timer.start(TimerMode::Repeated, Duration::from_millis(800), move || {
            let Some(w) = weak_ui2.upgrade() else {
                return;
            };
            let mut b = c2.borrow_mut();
            b.sync_stats_only(&w);
            b.sync_webview_visibility(&w);
        });
    }
}

fn color_from_rgb(hex: u32) -> Color {
    let r = ((hex >> 16) & 0xFF) as u8;
    let g = ((hex >> 8) & 0xFF) as u8;
    let b = (hex & 0xFF) as u8;
    Color::from_rgb_u8(r, g, b)
}
