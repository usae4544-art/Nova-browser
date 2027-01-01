## Nova Browser v1.0.24

### What's New
- **Draggable Idle-Morphing Floating Orb (Bottom Bar OFF)**:
  - Zero reserved space at the bottom when Bottom Bar is turned off — full-screen web viewing!
  - Drag the floating Liquid Glass control anywhere on screen using smooth GPU-only translation (`graphicsLayer`, zero relayout lag). Position is saved automatically.
  - Auto-morphs with bouncy iOS spring physics into a tiny translucent circular orb ("gola") after 3 seconds idle.
  - Tap the orb (or `↑` on the expanded pill) to bring back the Bottom Bar immediately. Long-press the orb (or tap `⋯`) to open the Menu anytime.
- **Stunning Zero-Lag Dark & Light Mode Redesign**:
  - **Dark Mode (Obsidian Aurora)**: Deep cosmic navy-black base with GPU-cached electric cyan, sapphire, and luminous violet nebula glow and crisp dual specular glass rims.
  - **Light Mode (iOS 26 Pearl Frost)**: Airy porcelain-white canvas with soft sky-cyan & iris-lavender ambient glow, crisp white specular top rims, and vibrant sapphire accents.
  - **Incognito (Amethyst Void)**: Deeper velvet violet glass finish.
  - Zero `Modifier.blur()` overhead — locked smooth performance!
- **Cookies & Privacy Power Controls**:
  - Quick **Cookies: On / Off** and **Data Saver: On / Off** chips right in the 3-dot Menu.
  - Fixed **Third-Party Cookies** enforcement in `TabWebViewManager` so turning it off genuinely blocks 3rd-party cookies inside WebView.
  - Added **Do Not Track (DNT + GPC)** toggle (default ON), **Data Saver (Block Images)**, **Keep Screen On**, and **Clear Data on Exit** toggles in Settings.
  - Added one-tap **Clear Cookies** and **Clear All Data** (with Liquid Glass confirmation dialog) inside Privacy & Private Vault.
