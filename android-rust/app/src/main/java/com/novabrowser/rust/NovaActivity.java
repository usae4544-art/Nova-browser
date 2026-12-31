package com.novabrowser.rust;

import android.app.DownloadManager;
import android.app.NativeActivity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.SslErrorHandler;
import android.webkit.URLUtil;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.util.Collections;

/**
 * Minimal NativeActivity host for the pure Rust Slint Nova Browser UI.
 * All UI rendering, animations, AdBlock filtering (222K+ rules), URL resolving,
 * Vault PIN crypto, history/bookmarks/notes state, and persistence live in Rust (libnova_app.so).
 */
public class NovaActivity extends NativeActivity {

    static {
        try {
            System.loadLibrary("nova_app");
        } catch (Throwable t) {
            android.util.Log.e("NovaRust", "Failed to load libnova_app.so", t);
        }
    }

    private WebView normalWebView;
    private WebView privateWebView;
    private FrameLayout webContainer;
    private volatile boolean currentIsPrivate = false;
    private volatile String currentPageUrl = "";
    private volatile boolean hasSslError = false;
    private volatile int lastProgress = 100;

    private static final int REQ_VPN = 4102;
    private static final int REQ_QR = 4103;
    private volatile String pendingVpnDns = "1.1.1.1";

    // Pure Rust JNI entry points
    private static native void nativeOnActivityReady();
    private static native String nativeShouldBlock(String requestUrl, String pageUrl);
    private static native void nativeOnPageEvent(
            String url,
            String title,
            int progress,
            boolean canGoBack,
            boolean canGoForward,
            boolean hasSslError
    );
    private static native void nativeOnInsetsAndTheme(int topDp, int bottomDp, boolean systemDark);
    private static native void nativeOnDownloadQueued(String filename, String url, String localPath, String sizeLabel);
    private static native void nativeOnQrScanned(String text);
    private static native void nativeOnBiometricResult(boolean ok);
    private static native boolean nativeHandleBack();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            Window window = getWindow();
            if (window != null) {
                try {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                        window.setStatusBarColor(Color.TRANSPARENT);
                        window.setNavigationBarColor(Color.TRANSPARENT);
                    }
                } catch (Throwable ignored) {
                }

                webContainer = new FrameLayout(this);
                webContainer.setVisibility(View.GONE);
                webContainer.setBackgroundColor(Color.parseColor("#0E1014"));

                FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        Gravity.TOP | Gravity.START
                );
                window.addContentView(webContainer, params);

                // Delay inset & theme sync until decor is attached — NEVER overwrite Slint's own OnApplyWindowInsetsListener!
                View decor = window.getDecorView();
                if (decor != null) {
                    decor.post(this::pushSafeInsetsAndTheme);
                }
            }
            nativeOnActivityReady();
            showPreviousCrashIfAny();
        } catch (Throwable t) {
            android.util.Log.e("NovaRust", "NovaActivity.onCreate error", t);
        }
    }

    private void pushSafeInsetsAndTheme() {
        try {
            Window window = getWindow();
            if (window == null) return;
            View decor = window.getDecorView();
            if (decor == null) return;
            float density = Math.max(1f, getResources().getDisplayMetrics().density);
            int topPx = 0;
            int bottomPx = 0;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowInsets wi = decor.getRootWindowInsets();
                if (wi != null) {
                    android.graphics.Insets sys = wi.getInsets(
                            WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                    topPx = sys.top;
                    bottomPx = sys.bottom;
                }
            } else {
                WindowInsets wi = decor.getRootWindowInsets();
                if (wi != null) {
                    topPx = wi.getStableInsetTop();
                    bottomPx = wi.getStableInsetBottom();
                }
            }
            int topDp = Math.round(topPx / density);
            int bottomDp = Math.round(bottomPx / density);
            boolean isDark = (getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            nativeOnInsetsAndTheme(topDp, bottomDp, isDark);
        } catch (Throwable t) {
            android.util.Log.e("NovaRust", "pushSafeInsetsAndTheme error", t);
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        pushSafeInsetsAndTheme();
    }

    private void showPreviousCrashIfAny() {
        try {
            java.io.File f = new java.io.File(getFilesDir(), "nova_last_crash.txt");
            if (!f.exists() || f.length() == 0) return;
            byte[] buf = new byte[(int) Math.min(f.length(), 8192)];
            try (java.io.FileInputStream fis = new java.io.FileInputStream(f)) {
                int n = fis.read(buf);
                String msg = new String(buf, 0, Math.max(0, n), java.nio.charset.StandardCharsets.UTF_8);
                f.delete();
                runOnUiThread(() -> new android.app.AlertDialog.Builder(this)
                        .setTitle("Nova Rust Previous Crash Log")
                        .setMessage(msg)
                        .setPositiveButton("Copy", (d, w) -> copyText(msg))
                        .setNegativeButton("Close", null)
                        .show());
            }
        } catch (Throwable ignored) {
        }
    }

    private WebView ensureWebView(boolean isPrivate) {
        if (isPrivate) {
            if (privateWebView == null) {
                privateWebView = createConfiguredWebView(true);
                webContainer.addView(privateWebView, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                ));
            }
            return privateWebView;
        } else {
            if (normalWebView == null) {
                normalWebView = createConfiguredWebView(false);
                webContainer.addView(normalWebView, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                ));
            }
            return normalWebView;
        }
    }

    private WebView activeWebView() {
        return currentIsPrivate ? privateWebView : normalWebView;
    }

    private WebView createConfiguredWebView(boolean isPrivate) {
        WebView wv = new WebView(this);
        WebSettings s = wv.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(!isPrivate);
        s.setDatabaseEnabled(!isPrivate);
        s.setSaveFormData(!isPrivate);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        s.setCacheMode(isPrivate ? WebSettings.LOAD_NO_CACHE : WebSettings.LOAD_DEFAULT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            s.setSafeBrowsingEnabled(true);
        }

        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, false);

        wv.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                String reqUrl = request.getUrl() != null ? request.getUrl().toString() : "";
                if (!reqUrl.isEmpty()) {
                    // Calls straight into pure Rust 222K+ rule AdBlockEngine!
                    String blockedReason = nativeShouldBlock(reqUrl, currentPageUrl);
                    if (blockedReason != null) {
                        return new WebResourceResponse(
                                "text/plain",
                                "utf-8",
                                204,
                                "Blocked by Nova Rust Shield",
                                Collections.emptyMap(),
                                new ByteArrayInputStream(new byte[0])
                        );
                    }
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                currentPageUrl = url != null ? url : "";
                hasSslError = false;
                lastProgress = 12;
                pushPageState(view);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                currentPageUrl = url != null ? url : "";
                lastProgress = 100;
                pushPageState(view);
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                hasSslError = true;
                handler.cancel();
                pushPageState(view);
            }
        });

        wv.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                lastProgress = newProgress;
                pushPageState(view);
            }

            @Override
            public void onReceivedTitle(WebView view, String title) {
                pushPageState(view);
            }
        });

        wv.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition,
                                        String mimeType, long contentLength) {
                if (url == null || !url.startsWith("http")) return;
                try {
                    String filename = URLUtil.guessFileName(url, contentDisposition, mimeType);
                    DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
                    req.setTitle(filename);
                    req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "NovaBrowser/" + filename);
                    DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                    if (dm != null) dm.enqueue(req);
                    java.io.File outDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                    String localPath = new java.io.File(outDir, "NovaBrowser/" + filename).getAbsolutePath();
                    String sizeLabel = contentLength > 0
                            ? String.format(java.util.Locale.US, "%.1f MB", contentLength / (1024f * 1024f))
                            : "Downloading";
                    nativeOnDownloadQueued(filename, url, localPath, sizeLabel);
                } catch (Exception e) {
                    Toast.makeText(NovaActivity.this, "Download failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            }
        });

        return wv;
    }

    private void pushPageState(WebView view) {
        if (view == null) return;
        String url = view.getUrl() != null ? view.getUrl() : currentPageUrl;
        String title = view.getTitle() != null ? view.getTitle() : "";
        nativeOnPageEvent(url, title, lastProgress, view.canGoBack(), view.canGoForward(), hasSslError);
    }

    // ---- Methods invoked FROM Pure Rust via JNI ----

    public String getNovaFilesDir() {
        return getFilesDir().getAbsolutePath();
    }

    public void loadUrlInWebView(String url, boolean isPrivate) {
        runOnUiThread(() -> {
            currentIsPrivate = isPrivate;
            WebView wv = ensureWebView(isPrivate);
            if (normalWebView != null) normalWebView.setVisibility(isPrivate ? View.GONE : View.VISIBLE);
            if (privateWebView != null) privateWebView.setVisibility(isPrivate ? View.VISIBLE : View.GONE);
            currentPageUrl = url;
            wv.loadUrl(url);
        });
    }

    public void setWebViewVisible(boolean visible, boolean isPrivate, float topDp, float bottomDp) {
        runOnUiThread(() -> {
            try {
                if (webContainer == null) return;
                currentIsPrivate = isPrivate;
                if (!visible) {
                    webContainer.setVisibility(View.GONE);
                    return;
                }
                float density = Math.max(1f, getResources().getDisplayMetrics().density);
                int topPx = Math.round(topDp * density);
                int bottomPx = Math.round(bottomDp * density);
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) webContainer.getLayoutParams();
                if (lp != null && (lp.topMargin != topPx || lp.bottomMargin != bottomPx)) {
                    lp.topMargin = topPx;
                    lp.bottomMargin = bottomPx;
                    webContainer.setLayoutParams(lp);
                }
                ensureWebView(isPrivate);
                if (normalWebView != null) normalWebView.setVisibility(isPrivate ? View.GONE : View.VISIBLE);
                if (privateWebView != null) privateWebView.setVisibility(isPrivate ? View.VISIBLE : View.GONE);
                webContainer.setVisibility(View.VISIBLE);
            } catch (Throwable t) {
                android.util.Log.e("NovaRust", "setWebViewVisible error", t);
            }
        });
    }

    public void webViewGoBack() {
        runOnUiThread(() -> {
            WebView wv = activeWebView();
            if (wv != null && wv.canGoBack()) wv.goBack();
        });
    }

    public void webViewGoForward() {
        runOnUiThread(() -> {
            WebView wv = activeWebView();
            if (wv != null && wv.canGoForward()) wv.goForward();
        });
    }

    public void webViewReload() {
        runOnUiThread(() -> {
            WebView wv = activeWebView();
            if (wv != null) wv.reload();
        });
    }

    public void webViewStop() {
        runOnUiThread(() -> {
            WebView wv = activeWebView();
            if (wv != null) wv.stopLoading();
        });
    }

    public void applyWebSettings(boolean jsEnabled, boolean desktopMode, boolean autoDark, int textZoom) {
        runOnUiThread(() -> {
            WebView[] list = new WebView[]{normalWebView, privateWebView};
            for (WebView wv : list) {
                if (wv == null) continue;
                WebSettings s = wv.getSettings();
                s.setJavaScriptEnabled(jsEnabled);
                s.setTextZoom(textZoom);
                if (desktopMode) {
                    s.setUserAgentString("Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36");
                } else {
                    s.setUserAgentString(null);
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    s.setAlgorithmicDarkeningAllowed(autoDark);
                }
            }
        });
    }

    public void burnPrivateSession() {
        runOnUiThread(() -> {
            if (privateWebView != null) {
                privateWebView.stopLoading();
                privateWebView.clearHistory();
                privateWebView.clearCache(true);
                privateWebView.clearFormData();
                webContainer.removeView(privateWebView);
                privateWebView.destroy();
                privateWebView = null;
            }
            CookieManager.getInstance().flush();
        });
    }

    public void copyText(String text) {
        runOnUiThread(() -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("Nova URL", text));
            }
        });
    }

    public void syncSystemBars(boolean isDark) {
        runOnUiThread(() -> {
            try {
                Window window = getWindow();
                if (window == null) return;
                View decor = window.getDecorView();
                if (decor == null) return;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowInsetsController ctrl = window.getInsetsController();
                    if (ctrl != null) {
                        int lightFlag = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                        ctrl.setSystemBarsAppearance(isDark ? 0 : lightFlag, lightFlag);
                    }
                } else {
                    int flags = decor.getSystemUiVisibility();
                    if (isDark) {
                        flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    } else {
                        flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    }
                    decor.setSystemUiVisibility(flags);
                }
                if (webContainer != null) {
                    webContainer.setBackgroundColor(Color.parseColor(isDark ? "#0E1014" : "#F3F4F6"));
                }
            } catch (Throwable t) {
                android.util.Log.e("NovaRust", "syncSystemBars error", t);
            }
        });
    }

    public void toggleVpnService(boolean enable, String dnsServer) {
        runOnUiThread(() -> {
            if (!enable) {
                Intent stop = new Intent(this, NovaVpnService.class).setAction(NovaVpnService.ACTION_STOP);
                startService(stop);
                return;
            }
            pendingVpnDns = (dnsServer != null && !dnsServer.trim().isEmpty()) ? dnsServer.trim() : "1.1.1.1";
            Intent prepare = android.net.VpnService.prepare(this);
            if (prepare != null) {
                startActivityForResult(prepare, REQ_VPN);
            } else {
                startVpnServiceNow();
            }
        });
    }

    private void startVpnServiceNow() {
        Intent start = new Intent(this, NovaVpnService.class)
                .setAction(NovaVpnService.ACTION_START)
                .putExtra(NovaVpnService.EXTRA_DNS, pendingVpnDns);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(start);
        } else {
            startService(start);
        }
    }

    public void openQrScanner() {
        runOnUiThread(() -> {
            Intent qr = new Intent(this, NovaQrActivity.class);
            startActivityForResult(qr, REQ_QR);
        });
    }

    public void promptBiometricUnlock() {
        runOnUiThread(() -> {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                return;
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    android.hardware.biometrics.BiometricManager bm =
                            getSystemService(android.hardware.biometrics.BiometricManager.class);
                    if (bm == null || bm.canAuthenticate(
                            android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
                                    | android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK)
                            != android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS) {
                        return;
                    }
                }
                android.os.CancellationSignal sig = new android.os.CancellationSignal();
                android.hardware.biometrics.BiometricPrompt.Builder builder =
                        new android.hardware.biometrics.BiometricPrompt.Builder(this)
                                .setTitle("Unlock Private Vault")
                                .setSubtitle("Verify fingerprint to open Incognito tabs")
                                .setNegativeButton("Use PIN", getMainExecutor(), (d, w) -> nativeOnBiometricResult(false));
                builder.build().authenticate(sig, getMainExecutor(),
                        new android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                            @Override
                            public void onAuthenticationSucceeded(android.hardware.biometrics.BiometricPrompt.AuthenticationResult result) {
                                nativeOnBiometricResult(true);
                            }

                            @Override
                            public void onAuthenticationError(int errorCode, CharSequence errString) {
                                nativeOnBiometricResult(false);
                            }
                        });
            } catch (Exception ignored) {
                nativeOnBiometricResult(false);
            }
        });
    }

    public void openMediaViewer(String filePath, String title) {
        runOnUiThread(() -> {
            if (filePath == null || filePath.trim().isEmpty()) {
                Toast.makeText(this, "File path not available", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent viewer = new Intent(this, NovaMediaViewerActivity.class)
                    .putExtra(NovaMediaViewerActivity.EXTRA_FILE_PATH, filePath)
                    .putExtra(NovaMediaViewerActivity.EXTRA_TITLE, title);
            startActivity(viewer);
        });
    }

    public void toggleBackgroundAudio(boolean enable, String title) {
        runOnUiThread(() -> {
            Intent svc = new Intent(this, NovaAudioService.class)
                    .setAction(enable ? NovaAudioService.ACTION_START : NovaAudioService.ACTION_STOP)
                    .putExtra(NovaAudioService.EXTRA_TITLE, title);
            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(svc);
            } else {
                startService(svc);
            }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_VPN && resultCode == RESULT_OK) {
            startVpnServiceNow();
        } else if (requestCode == REQ_QR && resultCode == RESULT_OK && data != null) {
            String qr = data.getStringExtra(NovaQrActivity.EXTRA_QR_RESULT);
            if (qr != null && !qr.isEmpty()) {
                nativeOnQrScanned(qr);
            }
        }
    }

    @Override
    public void onBackPressed() {
        boolean handled = false;
        try {
            handled = nativeHandleBack();
        } catch (Throwable t) {
            android.util.Log.e("NovaRust", "nativeHandleBack error", t);
        }
        if (!handled) {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (normalWebView != null) {
            normalWebView.destroy();
            normalWebView = null;
        }
        if (privateWebView != null) {
            privateWebView.destroy();
            privateWebView = null;
        }
        super.onDestroy();
    }
}
