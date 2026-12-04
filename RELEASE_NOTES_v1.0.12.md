## What's New in Nova Browser v1.0.12

- **True Network-Level Ad & Tracker Blocking (`adblock.turtlecute.org` Fix):** Nova Shield now aborts blocked subresources at the Chromium network layer (`ERR_FAILED`) and strips false-positive ad-network exceptions, bringing `adblock.turtlecute.org` blocking in line with Brave across all 126 ad/telemetry/tracker hosts.
- **YouTube Top Header & Back Navigation Fix:** Kept the top URL bar steady above a dedicated inset so YouTube's header & Search button are never covered, fixed YouTube SPA & return-from-Home back history, and kept YouTube background audio alive even when backing out to the launcher.
- **Pop-up & Auto-Redirect Modes (`Ask` / `Auto Block` / `Off`):** Added 3-way Pop-up protection in **Privacy & Security** Settings with an optional quiet **Show Blocked Pop-Up Alerts** toggle (off by default so repeating popup alerts stay silent).
- **Restored Vibrant Search & Bottom Dock Colors:** Restored cosmic cyan-to-violet gradient fill, glossy inner sheen, and luminous borders across the Search Bar and Bottom Navigation Dock with zero blur/shader lag.
- **Restored Animated Text Keystroke VFX:** Brought back popping colored letter & sparkle animations (`CharPopParticle` + `KiraParticle` + `TicksParticle`) on typing without white cursor glare.
