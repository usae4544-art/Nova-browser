## Nova Browser v1.0.10

### What's New

- **🌍 Built-in Multi-Country Privacy VPN (USA & 30+ Global Countries)**:
  - Added genuine in-app 3-hop encrypted onion routing (`tor-android` 0.4.9.17 + official 2026 GeoIP databases) with **zero accounts, zero logs, and zero external website redirects**.
  - **One-Tap Country Switcher**: Quick chips for **Auto (Fastest)**, **USA**, **Netherlands**, **Germany**, **UK**, **France**, **Switzerland**, **Canada**, **Japan**, **Singapore**, **India**, plus live searchable directory & Onionoo relay sync across all active exit countries.
  - **Leak-Safe Routing & Liquid Glass Animations**: Routes WebView (`ProxyController`), Downloads, and Exit IP checks through the selected country's tunnel, blocks WebRTC real-IP leaks, adds circuit rotation (**New IP**), pulsing Liquid Glass status halo, and Sakuga tap animations.
- **🧭 Google & Website Top-Bar Overlap Fix**:
  - Properly inset Chromium `WebView` cleanly below the Android status bar and floating Top Liquid Omnibox so Google Search and sticky website headers (`position: fixed`) stay 100% visible and tappable.
- **✨ Typing Caret Flash Fix**:
  - Removed white caret pop/diamond flash overlays when typing in the search bar and sped up Dark Mode autocomplete styling (`16ms`) so typing feels clean and distraction-free.
