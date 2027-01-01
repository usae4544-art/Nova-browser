## Nova Browser v1.0.28

### Google Doodle, Photos & Site Loading Fixes
- **Google New Year Doodle & CSS Background Photos — FIXED**:
  - Removed the aggressive `background-image: none !important;` rule from Dark Mode CSS (`injectUniversalDarkModeScript`) that was erasing Google's New Year Doodle, hero banners, and lazy-loaded background images on websites.
  - Whitelisted legitimate Google doodle/logo/branding paths (`/logos/`, `/doodles/`, `/images/branding/`, `/favicon.ico`), `blogger.googleusercontent.com/img/`, and `scholar.google.com` in `AdBlockEngine`.
- **Sites Not Opening / Blank Page Race — FIXED**:
  - Removed the async `document.body.innerHTML = ''` wipe inside `loadUrl()` that could erase fast/cached websites right after navigation.
  - Fixed overly aggressive redirect blocking: only true automatic redirects (`request.isRedirect`) are checked (no longer blocking normal JS link clicks), and same-brand families (`google.com` ↔ `google.co.in`, `youtube.com` ↔ `youtu.be`, `amazon.*`, `twitter.com` ↔ `x.com`, `facebook.com` ↔ `fb.com`, `instagram.com`, `reddit.com`, `wikipedia.org`) are never falsely blocked.
- **One-Tap Settings Recovery**:
  - Added **`Allow Photos & Reset Site Blocks`** button under **Settings → Privacy & Private Vault → Site Redirects** (turns Images **ON**, clears session-blocked popup/redirect hosts, and reloads the active page).
  - Updated Dark Mode webpage surface colors to crisp shadcn Zinc (`#09090B` / `#141418`).
