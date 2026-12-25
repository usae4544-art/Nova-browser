# Nova Browser v1.0.20 — Tab Stacks, Live Previews, Inline Video & Media Controls

### What's New
- **Tab Groups / Tab Stacks**: Group multiple tabs inside one stacked card ("ek tab me bahut saare tabs"). Tap any stack to expand its tabs with smooth spring animations, add new tabs directly inside a group, ungroup, or close the whole stack.
- **Live Tab Previews**: Every visited tab now captures a crisp lightweight preview thumbnail so you can immediately see what is open inside each tab and inside stacked 2×2 group collages. Private Vault previews are strictly wiped whenever the vault locks or tabs close.
- **Background Media Controls Notification**: Upgraded to native Android `MediaSession` + `Notification.MediaStyle` with Play/Pause, Seek Back (`-10s`), Seek Forward (`+10s`), draggable SeekBar progress timeline, live Track Title/Host metadata, Playing/Paused status, and Stop controls from both the notification shade and lock screen.
- **Inline Video Playback Fix**: Fixed video thumbnails opening static images or hijacking streams (`.mp4`, `.m4v`, `.webm`, `.mov`, `.m3u8`, `.mpd`, `.mp3`, etc.) as blind downloads. Videos now play inline and fullscreen directly inside sites, and same-site video popups load smoothly in-tab.
- **Smart Back Navigation Fix**: Fixed predictive home-anchor corruption on failed/SPA navigations, kept query/video IDs distinct during back deduplication, and prioritized exiting fullscreen video on Back.
- **Upgraded Floating Dock & Live Layout Preview**: Richer `#2 Metallic Graphite` (Dark) / `#2 Brushed Silver` (Light) blue-amber dual accents, active tab glow indicators, elevated `+` action button, vertical flip tab count animation, and animated live layout preview with scrolling hero video card & status bar.
- **Stealth Incognito Unchanged**: Private Vault theme, PIN/Biometrics protection, and ad behavior remain completely untouched.
