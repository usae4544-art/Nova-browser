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
    android_bridge::init_handle(&app);
    if let Err(e) = slint::android::init(app) {
        log::error!("Failed to initialize Slint Android backend: {e:?}");
        return;
    }

    let ui = match MainWindow::new() {
        Ok(u) => u,
        Err(e) => {
            log::error!("Failed to create MainWindow: {e:?}");
            return;
        }
    };

    let store_path = android_bridge::app_files_dir().join("nova_browser_rust.json");
    let ctrl = AppController::new(&ui, store_path, true);
    android_bridge::register_controller(ctrl);

    if let Err(e) = ui.run() {
        log::error!("Slint event loop exited with error: {e:?}");
    }
}
