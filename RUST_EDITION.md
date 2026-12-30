# Nova Browser v2.0 — Pure Rust + Slint Android Edition

Nova Browser has been rebuilt in **pure Rust** using **Slint 1.19** (GPU-accelerated native UI via `android-activity`) and a zero-GC Rust core (`nova-core`), keeping the original Kotlin `app/` untouched as backup.

## Architecture

- **`crates/nova-core/`** — Pure Rust browser core (zero C/OpenSSL deps, unit-tested):
  - `adblock.rs`: High-speed AdBlock & Tracker Shield loading all **222,947** bundled gzipped filter rules (`ad_domains`, `tracker_domains`, `third_party_domains`, `exception_domains`, `host_path_rules`), YouTube ad-break blocking, video CDN protection, custom block/allowlist rules, and live telemetry.
  - `url_resolver.rs`: Smart omnibox URL/search resolution (Google, DuckDuckGo, Bing, Brave, Yahoo), HTTPS-Only upgrade, and tracking parameter stripping (`utm_*`, `fbclid`, `gclid`, etc.).
  - `security.rs`: Anti-phishing URL heuristics, SHA-256 stretched Vault PIN hashing (10,000 rounds + constant-time verify), IPv4/IPv6 validation.
  - `dns.rs`: Zero-alloc DNS query parser & RFC 1035 `NXDOMAIN` synthesizer for NetShield.
  - `magic.rs`: Magic-byte file type detector (`ftyp`/MP4, EBML/MKV/WebM, PDF, JPEG/PNG/WEBP/GIF, ID3/MP3, FLAC, OGG, WAV, APK, HTML, Text).
  - `store.rs`: Atomic JSON persistence that automatically deduplicates history and **never** writes private tabs to disk.

- **`crates/nova-app/`** — Pure Rust **Slint 1.19** GPU-accelerated UI (`libnova_app.so` + Desktop binary):
  - `ui/theme.slint`: Metallic Graphite Dark, Brushed Silver Light, and Incognito Stealth palettes with bundled fonts (`Plus Jakarta Sans`, `Space Grotesk`, `JetBrains Mono`) and reduced-motion support.
  - `ui/components.slint`: Glassmorphic cards with specular highlights, gliding spring `SegmentedLens2`/`SegmentedLens3` controls (`cubic-bezier(0.22, 1.0, 0.36, 1.0)`), animated toggle switches, chips, and buttons.
  - `ui/home.slint`: Breathing Nova orb hero, Liquid Glass search capsule, sliding Quick Actions chips row, 8-site Speed Dial grid, and live Rust Shield telemetry card.
  - `ui/tabs.slint`: Tabs ↔ Private switcher with live progress bars, close buttons, and 1-tap `Burn All`.
  - `ui/menu.slint`: Slide-up Liquid Glass 3-dot Menu with theme lens, quick privacy/desktop toggles, and tool grid.
  - `ui/tools.slint`: Bookmarks, History, Downloads, Quick Notes, Privacy & Shield Dashboard, Settings, and Incognito Vault PIN Lock (`2580` default).
  - `src/android_bridge.rs`: Zero-copy JNI bridge connecting Android System `WebView` to Rust (`nativeShouldBlock` filters every request in microseconds with zero JVM GC pauses).

- **`android-rust/`** — Minimal `NativeActivity` Android packager (`NovaActivity.java` hosts System `WebView` behind the Slint chrome, syncs insets/theme/status bars, downloads, and hardware back button).

## Commands

Run core unit tests:
```bash
cargo test -p nova-core
```

Run desktop UI check:
```bash
cargo check -p nova-app
```

Build the signed `arm64-v8a` Android APK (outputs `android-rust/app/build/outputs/apk/debug/app-debug.apk`):
```bash
./build-rust-apk.sh
```

## Android-Native Subsystems Integrated (Zero AndroidX!)
- **`NovaVpnService.java`**: Real local `VpnService` DNS TUN forwarder backed by pure Rust IPv4/UDP parser + 222K+ rule `NXDOMAIN` synthesizer.
- **`NovaQrActivity.java`**: Native `Camera2` scanner decoded directly in pure Rust (`rqrr`).
- **`NovaActivity.java` BiometricPrompt**: Native API 28+ Fingerprint/Biometric unlock with Rust SHA-256 PIN fallback.
- **`NovaMediaViewerActivity.java`**: Built-in Video, Audio, pinch-zoom Image, multi-page `PdfRenderer`, HTML, and Text viewer powered by Rust magic-byte detection.
- **`NovaAudioService.java`**: Foreground `mediaPlayback` service for background WebView audio with 1-tap Stop.

## Remaining Legacy-Only Feature
- Tor Onion routing (`tor-android` JVM binary) remains in the legacy Kotlin `app/` only to keep the Rust APK ultra-small and fast.
