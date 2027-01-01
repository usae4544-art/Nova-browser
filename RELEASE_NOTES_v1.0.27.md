## Nova Browser v1.0.27

### Fixes & New Controls
- **Video Click Opening as Photo — FIXED**:
  - Fixed the `SRC_IMAGE_ANCHOR_TYPE` bug in `TabWebViewManager.onCreateWindow` where tapping a video thumbnail (`<a><img src="thumb.jpg"/></a>`) loaded the **thumbnail photo** instead of the real `<a href>` **video** page/stream.
  - Updated `InAppMediaViewerScreen.detectInAppViewerKind` to **sniff actual file magic bytes FIRST** before trusting extension or MIME type, properly distinguishing MP4/MOV/WebM/MKV/FLV/AVI videos from HEIC/AVIF/JPEG/PNG/WEBP images even when mislabeled.
- **Photo / Image Loading Fix**:
  - Explicitly ensured `loadsImagesAutomatically = true` in WebView settings.
  - Automatically reloads active webpages whenever **Images** are turned back **On** so previously skipped photos appear right away.
  - Renamed the quick Menu chip from `Data Saver: On/Off` to clear **`Images: On` / `Images: Off`**.
- **Site Redirect Blocker (Settings → Privacy & Private Vault → Site Redirects)**:
  - **Ask** (default): Prompts before a site redirects you to another domain (`Block` / `Allow` / `Always`).
  - **Always**: Silently blocks cross-site automatic redirects with **zero popup/toast**.
  - **Off**: Allows redirects normally without asking.
- **Scroll Bar Auto-Show/Hide Toggle (Settings → Appearance & Layout)**:
  - Added **`Auto-Show/Hide Bars on Scroll`** toggle (default **Off** so bars never pop back up unexpectedly when scrolling up).
- **Old Search Flashing Before New Search — FIXED**:
  - Clearing/returning Home now immediately blanks the WebView frame (`about:blank`, ignored by URL/history callbacks) and starting a new search clears any stale DOM frame first, so the previous search never flashes before the new page loads.
