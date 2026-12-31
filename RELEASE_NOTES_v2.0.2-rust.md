# Nova Browser v2.0.2-rust — Zero-Blur iPhone Liquid Glass Edition

Pure Rust + **Slint 1.19** GPU-accelerated Android edition (`com.novabrowser.rust`, `arm64-v8a`, `minSdk 26`, `targetSdk 36`).

### Highlights
- **Zero-Blur iPhone (iOS 26) Liquid Glass Animations**:
  - Removed all `drop-shadow-blur` haziness across every component for razor-sharp cut-glass surfaces with `1.2px` top specular meniscus & bottom caustic rims.
  - Elastic liquid spring physics (`cubic-bezier(0.22, 1.28, 0.32, 1.0)`): stretching droplet `ToggleSwitch`, gliding `SegmentedLens2` / `SegmentedLens3`, jelly-press buttons/chips with specular sheen sweep, Dynamic Island toast pill, and spring-loaded bottom menu sheet with drag-handle pill.
  - Continuous crisp liquid specular shimmer across the bottom pill dock (`Home` ↔ `Tabs`).
- **Cinematic VFX Portal Hero & 4-Pass Launch Splash**:
  - Deep Charcoal Void (`#0A0D12`), icy-cyan wireframe horizon grid, glowing Portal Orange (`#E86A24` → `#FFF3E0`) solar halo, bottom-left monospace technical HUD, and 10-segment progress indicator.
- **Full Rust + Android Native Subsystems**:
  - **222,947** bundled AdBlock & Tracker rules running in pure Rust via JNI (`shouldInterceptRequest`).
  - **Local VPN NetShield DNS (`NovaVpnService`)**: IPv4/UDP parser + Rust `NXDOMAIN` synthesizer with DNS selector (`1.1.1.1` / `9.9.9.9` / `8.8.8.8`).
  - **Camera2 + Pure Rust `rqrr` QR Scanner**, **Native `BiometricPrompt` + SHA-256 Vault PIN (`2580`)**, **Built-in All-Format Media Viewer** (Video/Audio/Image/PDF/HTML/Text via magic-byte detection), and **Background Audio Service**.
- **Startup Crash Hardening**:
  - `minSdk = 26` for Slint 1.19, `nativeOnActivityReady()` handshake, removed inset-listener conflict with `SlintAndroidJavaHelper`, JNI exception clearing + null guards, `ManuallyDrop` `GlobalRef` safety, and Rust `panic` hook with on-screen crash log dialog.

**APK SHA-256 (`app-debug.apk`):**
`bb1269c6745822f1dfd7ff655f2e500f2638fea864bba2bb5a62a2b6ab0253de`
