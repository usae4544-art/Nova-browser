## What's New in Nova Browser v1.0.15

- **Non-Debuggable Signed APK + Smooth 120fps Compose Runtime:** Built `app-debug.apk` with `isDebuggable = false` (keeping the persistent CI `debug.keystore` signature for seamless updates) so OEM frameworks (ColorOS/OxygenOS `Athena` & Vivo Funtouch OS) don't restrict floating/multi-window hooks on debuggable packages and Compose scrolling runs at full ART profile speed.
- **Cool-Blue Liquid Scroll & Soft Edge Fade in Settings:** Eliminated the hard top/bottom scroll cutoff in `GlassOverlayScaffold` using a GPU offscreen `DstIn` alpha fade with ocean-blue liquid meniscus glow plus scroll-driven smooth card scale/glide motion in Settings.
- **Nova Browser Official Website (`docs/`):** Launched an animated scroll-story website hosted on GitHub Pages with 1-click latest APK download synced automatically to GitHub Releases.
