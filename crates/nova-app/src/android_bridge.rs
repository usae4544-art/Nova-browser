#![cfg(target_os = "android")]

use crate::controller::{global_adblock, AppController};
use crate::MainWindow;
use jni::objects::{GlobalRef, JByteArray, JClass, JString};
use jni::sys::{jboolean, jbyteArray, jint, jlong, jstring};
use jni::{JNIEnv, JavaVM};
use nova_core::{dns, magic, qr, BrowserSettings, DownloadItem};
use slint::ComponentHandle;
use std::cell::RefCell;
use std::rc::Rc;
use std::sync::OnceLock;

struct AndroidHandle {
    vm: JavaVM,
    activity: GlobalRef,
}

static ANDROID_HANDLE: OnceLock<AndroidHandle> = OnceLock::new();
static BACK_SHOULD_HANDLE: std::sync::atomic::AtomicBool =
    std::sync::atomic::AtomicBool::new(false);

pub fn set_back_should_handle(handle: bool) {
    BACK_SHOULD_HANDLE.store(handle, std::sync::atomic::Ordering::Relaxed);
}

thread_local! {
    static ACTIVE_CONTROLLER: RefCell<Option<Rc<RefCell<AppController>>>> = const { RefCell::new(None) };
}

pub fn init_handle(app: &android_activity::AndroidApp) {
    let vm = match unsafe { JavaVM::from_raw(app.vm_as_ptr() as *mut _) } {
        Ok(vm) => vm,
        Err(e) => {
            log::error!("Failed to attach JavaVM: {e:?}");
            return;
        }
    };
    let global_opt = {
        let Ok(env) = vm.attach_current_thread() else {
            return;
        };
        let obj = unsafe { jni::objects::JObject::from_raw(app.activity_as_ptr() as *mut _) };
        env.new_global_ref(obj).ok()
    };
    if let Some(global) = global_opt {
        let _ = ANDROID_HANDLE.set(AndroidHandle {
            vm,
            activity: global,
        });
    }
}

pub fn register_controller(ctrl: Rc<RefCell<AppController>>) {
    ACTIVE_CONTROLLER.with(|cell| {
        *cell.borrow_mut() = Some(ctrl);
    });
}

pub fn app_files_dir() -> std::path::PathBuf {
    with_env(|env, act| {
        let dir_obj = env
            .call_method(act, "getNovaFilesDir", "()Ljava/lang/String;", &[])
            .ok()?
            .l()
            .ok()?;
        let jstr = JString::from(dir_obj);
        let s: String = env.get_string(&jstr).ok()?.into();
        Some(std::path::PathBuf::from(s))
    })
    .unwrap_or_else(|| std::path::PathBuf::from("/data/local/tmp/nova_rust"))
}

pub fn load_url(url: &str, is_private: bool) {
    with_env(|env, act| {
        let jurl = env.new_string(url).ok()?;
        let _ = env.call_method(
            act,
            "loadUrlInWebView",
            "(Ljava/lang/String;Z)V",
            &[(&jurl).into(), (is_private as jboolean).into()],
        );
        Some(())
    });
}

pub fn set_webview_visible(visible: bool, is_private: bool, top_dp: f32, bottom_dp: f32) {
    with_env(|env, act| {
        let _ = env.call_method(
            act,
            "setWebViewVisible",
            "(ZZFF)V",
            &[
                (visible as jboolean).into(),
                (is_private as jboolean).into(),
                top_dp.into(),
                bottom_dp.into(),
            ],
        );
        Some(())
    });
}

pub fn go_back() {
    with_env(|env, act| {
        let _ = env.call_method(act, "webViewGoBack", "()V", &[]);
        Some(())
    });
}

pub fn go_forward() {
    with_env(|env, act| {
        let _ = env.call_method(act, "webViewGoForward", "()V", &[]);
        Some(())
    });
}

pub fn reload() {
    with_env(|env, act| {
        let _ = env.call_method(act, "webViewReload", "()V", &[]);
        Some(())
    });
}

pub fn stop_loading() {
    with_env(|env, act| {
        let _ = env.call_method(act, "webViewStop", "()V", &[]);
        Some(())
    });
}

pub fn apply_web_settings(settings: &BrowserSettings) {
    with_env(|env, act| {
        let _ = env.call_method(
            act,
            "applyWebSettings",
            "(ZZZI)V",
            &[
                (settings.javascript_enabled as jboolean).into(),
                (settings.desktop_mode as jboolean).into(),
                (settings.auto_dark_websites as jboolean).into(),
                (settings.text_zoom_percent as jint).into(),
            ],
        );
        Some(())
    });
}

pub fn burn_private_session() {
    with_env(|env, act| {
        let _ = env.call_method(act, "burnPrivateSession", "()V", &[]);
        Some(())
    });
}

pub fn copy_to_clipboard(text: &str) {
    with_env(|env, act| {
        let jtxt = env.new_string(text).ok()?;
        let _ = env.call_method(act, "copyText", "(Ljava/lang/String;)V", &[(&jtxt).into()]);
        Some(())
    });
}

pub fn sync_system_bars(is_dark: bool) {
    with_env(|env, act| {
        let _ = env.call_method(
            act,
            "syncSystemBars",
            "(Z)V",
            &[(is_dark as jboolean).into()],
        );
        Some(())
    });
}

pub fn toggle_vpn(enable: bool, dns_server: &str) {
    with_env(|env, act| {
        let jdns = env.new_string(dns_server).ok()?;
        let _ = env.call_method(
            act,
            "toggleVpnService",
            "(ZLjava/lang/String;)V",
            &[(enable as jboolean).into(), (&jdns).into()],
        );
        Some(())
    });
}

pub fn open_qr_scanner() {
    with_env(|env, act| {
        let _ = env.call_method(act, "openQrScanner", "()V", &[]);
        Some(())
    });
}

pub fn prompt_biometric() {
    with_env(|env, act| {
        let _ = env.call_method(act, "promptBiometricUnlock", "()V", &[]);
        Some(())
    });
}

pub fn open_media_viewer(path: &str, title: &str) {
    with_env(|env, act| {
        let jpath = env.new_string(path).ok()?;
        let jtitle = env.new_string(title).ok()?;
        let _ = env.call_method(
            act,
            "openMediaViewer",
            "(Ljava/lang/String;Ljava/lang/String;)V",
            &[(&jpath).into(), (&jtitle).into()],
        );
        Some(())
    });
}

pub fn toggle_background_audio(enable: bool, title: &str) {
    with_env(|env, act| {
        let jtitle = env.new_string(title).ok()?;
        let _ = env.call_method(
            act,
            "toggleBackgroundAudio",
            "(ZLjava/lang/String;)V",
            &[(enable as jboolean).into(), (&jtitle).into()],
        );
        Some(())
    });
}

fn with_env<T, F>(f: F) -> Option<T>
where
    F: FnOnce(&mut JNIEnv, &jni::objects::JObject) -> Option<T>,
{
    let handle = ANDROID_HANDLE.get()?;
    let mut env = handle.vm.attach_current_thread().ok()?;
    f(&mut env, handle.activity.as_obj())
}

// ============================================================================
// JNI Entry Points invoked FROM Android Java -> INTO Pure Rust Core
// ============================================================================

#[no_mangle]
pub extern "system" fn Java_com_novabrowser_rust_NovaActivity_nativeShouldBlock(
    mut env: JNIEnv,
    _class: JClass,
    request_url: JString,
    page_url: JString,
) -> jstring {
    let req: String = env
        .get_string(&request_url)
        .map(|s| s.into())
        .unwrap_or_default();
    let page: String = env
        .get_string(&page_url)
        .map(|s| s.into())
        .unwrap_or_default();
    let engine = global_adblock();
    match engine.check_should_block(&req, &page) {
        Some(reason) => env
            .new_string(reason)
            .map(|s| s.into_raw())
            .unwrap_or(std::ptr::null_mut()),
        None => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_novabrowser_rust_NovaVpnService_nativeExtractDnsDomain(
    env: JNIEnv,
    _class: JClass,
    ipv4_packet: JByteArray,
) -> jstring {
    let Ok(bytes) = env.convert_byte_array(ipv4_packet) else {
        return std::ptr::null_mut();
    };
    let Some(parsed) = dns::parse_ipv4_udp_dns(&bytes) else {
        return std::ptr::null_mut();
    };
    let Some(domain) = dns::parse_dns_query_domain(parsed.dns_payload) else {
        return std::ptr::null_mut();
    };
    env.new_string(domain)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_novabrowser_rust_NovaVpnService_nativeFilterTunDns(
    env: JNIEnv,
    _class: JClass,
    ipv4_packet: JByteArray,
) -> jbyteArray {
    let Ok(bytes) = env.convert_byte_array(ipv4_packet) else {
        return std::ptr::null_mut();
    };
    let Some(parsed) = dns::parse_ipv4_udp_dns(&bytes) else {
        return std::ptr::null_mut();
    };
    let Some(domain) = dns::parse_dns_query_domain(parsed.dns_payload) else {
        return std::ptr::null_mut();
    };
    if !global_adblock().is_dns_domain_blocked(&domain) {
        return std::ptr::null_mut();
    }
    let Some(nx) = dns::build_nxdomain_response(parsed.dns_payload) else {
        return std::ptr::null_mut();
    };
    let reply = dns::build_ipv4_udp_reply(&parsed, &nx);
    env.byte_array_from_slice(&reply)
        .map(|a| a.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_novabrowser_rust_NovaVpnService_nativeOnVpnStats(
    mut env: JNIEnv,
    _class: JClass,
    active: jboolean,
    queries: jlong,
    blocked: jlong,
    last_blocked: JString,
) {
    let is_active = active != 0;
    let last: String = env
        .get_string(&last_blocked)
        .map(|s| s.into())
        .unwrap_or_default();
    let _ = slint::invoke_from_event_loop(move || {
        ACTIVE_CONTROLLER.with(|cell| {
            if let Some(ctrl_rc) = cell.borrow().as_ref() {
                if let Some(ui) = ctrl_rc.borrow().ui.upgrade() {
                    ui.set_vpn_active(is_active);
                    ui.set_vpn_queries(queries as i32);
                    ui.set_vpn_blocked(blocked as i32);
                    ui.set_vpn_last_blocked(last.into());
                }
            }
        });
    });
}

#[no_mangle]
pub extern "system" fn Java_com_novabrowser_rust_NovaQrActivity_nativeDecodeQr(
    env: JNIEnv,
    _class: JClass,
    luma: JByteArray,
    width: jint,
    height: jint,
) -> jstring {
    if width <= 0 || height <= 0 {
        return std::ptr::null_mut();
    }
    let Ok(bytes) = env.convert_byte_array(luma) else {
        return std::ptr::null_mut();
    };
    match qr::decode_qr_luma(&bytes, width as usize, height as usize) {
        Some(text) => env
            .new_string(text)
            .map(|s| s.into_raw())
            .unwrap_or(std::ptr::null_mut()),
        None => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_com_novabrowser_rust_NovaMediaViewerActivity_nativeDetectMediaKind(
    mut env: JNIEnv,
    _class: JClass,
    header: JByteArray,
    filename: JString,
) -> jstring {
    let bytes = env.convert_byte_array(header).unwrap_or_default();
    let name: String = env
        .get_string(&filename)
        .map(|s| s.into())
        .unwrap_or_default();
    let label = magic::detect_media_kind(&bytes, &name).label();
    env.new_string(label)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_novabrowser_rust_NovaActivity_nativeOnQrScanned(
    mut env: JNIEnv,
    _class: JClass,
    text: JString,
) {
    let decoded: String = env.get_string(&text).map(|s| s.into()).unwrap_or_default();
    if decoded.is_empty() {
        return;
    }
    let _ = slint::invoke_from_event_loop(move || {
        ACTIVE_CONTROLLER.with(|cell| {
            if let Some(ctrl_rc) = cell.borrow().as_ref() {
                ctrl_rc.borrow_mut().navigate_to(&decoded);
                ctrl_rc.borrow().show_toast("QR opened");
            }
        });
    });
}

#[no_mangle]
pub extern "system" fn Java_com_novabrowser_rust_NovaActivity_nativeOnBiometricResult(
    _env: JNIEnv,
    _class: JClass,
    ok: jboolean,
) {
    let success = ok != 0;
    let _ = slint::invoke_from_event_loop(move || {
        ACTIVE_CONTROLLER.with(|cell| {
            if let Some(ctrl_rc) = cell.borrow().as_ref() {
                let mut b = ctrl_rc.borrow_mut();
                if success {
                    b.vault_unlocked = true;
                    if let Some(ui) = b.ui.upgrade() {
                        ui.set_vault_prompt_open(false);
                        ui.set_vault_pin_entered("".into());
                    }
                    if b.pending_private_unlock {
                        b.pending_private_unlock = false;
                        b.create_new_tab(true);
                    }
                    b.show_toast("Vault unlocked");
                }
            }
        });
    });
}

#[no_mangle]
pub extern "system" fn Java_com_novabrowser_rust_NovaActivity_nativeOnPageEvent(
    mut env: JNIEnv,
    _class: JClass,
    url: JString,
    title: JString,
    progress: jint,
    can_go_back: jboolean,
    can_go_forward: jboolean,
    has_ssl_error: jboolean,
) {
    let url_s: String = env.get_string(&url).map(|s| s.into()).unwrap_or_default();
    let title_s: String = env.get_string(&title).map(|s| s.into()).unwrap_or_default();
    let is_loading = progress < 100;
    let back = can_go_back != 0;
    let fwd = can_go_forward != 0;
    let ssl_err = has_ssl_error != 0;

    let _ = slint::invoke_from_event_loop(move || {
        ACTIVE_CONTROLLER.with(|cell| {
            if let Some(ctrl_rc) = cell.borrow().as_ref() {
                let mut b = ctrl_rc.borrow_mut();
                let is_private = b.active_tab().is_private;
                let host = nova_core::url_resolver::extract_host(&url_s);
                {
                    let tab = b.active_tab_mut();
                    if !url_s.is_empty() {
                        tab.url = url_s.clone();
                    }
                    if !title_s.is_empty() {
                        tab.title = title_s.clone();
                    }
                    tab.progress = progress;
                    tab.is_loading = is_loading;
                    tab.can_go_back = back;
                    tab.can_go_forward = fwd;
                    tab.has_ssl_error = ssl_err;
                }
                if !is_loading && !is_private && !url_s.is_empty() {
                    b.state.record_history(&url_s, &title_s, &host);
                    b.save();
                }
                b.sync_all();
            }
        });
    });
}

#[no_mangle]
pub extern "system" fn Java_com_novabrowser_rust_NovaActivity_nativeOnInsetsAndTheme(
    _env: JNIEnv,
    _class: JClass,
    top_dp: jint,
    bottom_dp: jint,
    system_dark: jboolean,
) {
    let dark = system_dark != 0;
    let _ = slint::invoke_from_event_loop(move || {
        ACTIVE_CONTROLLER.with(|cell| {
            if let Some(ctrl_rc) = cell.borrow().as_ref() {
                let mut b = ctrl_rc.borrow_mut();
                b.system_is_dark = dark;
                if let Some(ui) = b.ui.upgrade() {
                    let theme = ui.global::<crate::NovaTheme>();
                    theme.set_safe_top(top_dp as f32);
                    theme.set_safe_bottom(bottom_dp as f32);
                    b.sync_theme(&ui);
                }
            }
        });
    });
}

#[no_mangle]
pub extern "system" fn Java_com_novabrowser_rust_NovaActivity_nativeOnDownloadQueued(
    mut env: JNIEnv,
    _class: JClass,
    filename: JString,
    url: JString,
    local_path: JString,
    size_label: JString,
) {
    let name: String = env
        .get_string(&filename)
        .map(|s| s.into())
        .unwrap_or_else(|_| "download".into());
    let u: String = env.get_string(&url).map(|s| s.into()).unwrap_or_default();
    let path: String = env
        .get_string(&local_path)
        .map(|s| s.into())
        .unwrap_or_default();
    let sz: String = env
        .get_string(&size_label)
        .map(|s| s.into())
        .unwrap_or_else(|_| "Saved".into());
    let kind = magic::detect_media_kind(&[], &name).label().to_string();

    let _ = slint::invoke_from_event_loop(move || {
        ACTIVE_CONTROLLER.with(|cell| {
            if let Some(ctrl_rc) = cell.borrow().as_ref() {
                let mut b = ctrl_rc.borrow_mut();
                let id = b.state.alloc_id();
                b.state.downloads.insert(
                    0,
                    DownloadItem {
                        id,
                        filename: name,
                        url: u,
                        local_path: path,
                        media_kind: kind,
                        size_label: sz,
                        progress_percent: 100,
                        status: "Completed".into(),
                        created_ms: nova_core::store::now_ms(),
                    },
                );
                b.save();
                b.sync_all();
                b.show_toast("Download saved");
            }
        });
    });
}

#[no_mangle]
pub extern "system" fn Java_com_novabrowser_rust_NovaActivity_nativeHandleBack(
    _env: JNIEnv,
    _class: JClass,
) -> jboolean {
    let handled = BACK_SHOULD_HANDLE.load(std::sync::atomic::Ordering::Relaxed);
    if handled {
        let _ = slint::invoke_from_event_loop(|| {
            ACTIVE_CONTROLLER.with(|cell| {
                if let Some(ctrl_rc) = cell.borrow().as_ref() {
                    let b = ctrl_rc.borrow();
                    if let Some(ui) = b.ui.upgrade() {
                        if ui.get_menu_open() {
                            ui.set_menu_open(false);
                        } else if ui.get_vault_prompt_open() {
                            ui.set_vault_prompt_open(false);
                        } else if ui.get_active_route().as_str() == "web"
                            && b.active_tab().can_go_back
                        {
                            go_back();
                        } else if ui.get_active_route().as_str() != "home" {
                            let target = if ui.get_active_route().as_str() == "web"
                                || b.active_tab().is_home()
                            {
                                "home"
                            } else {
                                "web"
                            };
                            ui.set_active_route(target.into());
                        }
                        b.sync_webview_visibility(&ui);
                    }
                }
            });
        });
    }
    handled as jboolean
}

#[allow(dead_code)]
fn _assert_main_window(_w: &MainWindow) {}
