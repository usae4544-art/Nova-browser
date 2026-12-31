slint::include_modules!();

pub mod controller;
#[cfg(target_os = "android")]
pub mod android_bridge;

use controller::AppController;
use std::path::PathBuf;

pub fn run_desktop() -> Result<(), slint::PlatformError> {
    let ui = MainWindow::new()?;
    let store_path = dirs_fallback().join("nova_browser_rust.json");
    let _ctrl = AppController::new(&ui, store_path, false);
    ui.run()
}

fn dirs_fallback() -> PathBuf {
    std::env::var_os("HOME")
        .map(PathBuf::from)
        .unwrap_or_else(std::env::temp_dir)
        .join(".nova-browser-rust")
}

#[cfg(target_os = "android")]
#[unsafe(no_mangle)]
fn android_main(app: slint::android::AndroidApp) {
    android_logger::init_once(
        android_logger::Config::default()
            .with_max_level(log::LevelFilter::Info)
            .with_tag("NovaRust"),
    );

    // Log & persist any Rust panic before aborting so crashes are never silent
    std::panic::set_hook(Box::new(|info| {
        let msg = format!("RUST PANIC: {info}");
        log::error!("{msg}");
        if let Some(dir) = android_bridge::cached_files_dir() {
            let _ = std::fs::write(dir.join("nova_last_crash.txt"), msg.as_bytes());
        }
    }));

    log::info!("android_main starting");
    android_bridge::init_handle(&app);

    let files_dir = android_bridge::app_files_dir();
    android_bridge::set_cached_files_dir(files_dir.clone());
    log::info!("files_dir={}", files_dir.display());

    if let Err(e) = slint::android::init(app) {
        let msg = format!("Failed to initialize Slint Android backend: {e:?}");
        log::error!("{msg}");
        let _ = std::fs::write(files_dir.join("nova_last_crash.txt"), msg.as_bytes());
        return;
    }
    log::info!("slint::android::init ok");

    let ui = match MainWindow::new() {
        Ok(u) => u,
        Err(e) => {
            let msg = format!("Failed to create MainWindow: {e:?}");
            log::error!("{msg}");
            let _ = std::fs::write(files_dir.join("nova_last_crash.txt"), msg.as_bytes());
            return;
        }
    };
    log::info!("MainWindow::new ok");

    let store_path = files_dir.join("nova_browser_rust.json");
    let ctrl = AppController::new(&ui, store_path, true);
    android_bridge::register_controller(ctrl);
    log::info!("AppController registered, entering ui.run()");

    if let Err(e) = ui.run() {
        let msg = format!("Slint event loop exited with error: {e:?}");
        log::error!("{msg}");
        let _ = std::fs::write(files_dir.join("nova_last_crash.txt"), msg.as_bytes());
    }
}
