package com.novabrowser.rust;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Typeface;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.view.Gravity;
import android.view.ScaleGestureDetector;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.MediaController;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;

/**
 * Zero-AndroidX built-in all-format media & document viewer (Video, Audio, Image, PDF, HTML, Text).
 * Uses Rust magic-byte detection via JNI so extension-less downloaded videos play directly inside Nova.
 */
public class NovaMediaViewerActivity extends Activity {

    public static final String EXTRA_FILE_PATH = "file_path";
    public static final String EXTRA_TITLE = "title";

    private static native String nativeDetectMediaKind(byte[] header, String filename);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String path = getIntent().getStringExtra(EXTRA_FILE_PATH);
        String title = getIntent().getStringExtra(EXTRA_TITLE);
        if (path == null || path.isEmpty()) {
            finish();
            return;
        }
        File file = new File(path);
        if (!file.exists()) {
            Toast.makeText(this, "File not found: " + path, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        byte[] header = new byte[32];
        int read = 0;
        try (FileInputStream fis = new FileInputStream(file)) {
            read = fis.read(header);
        } catch (Exception ignored) {
        }
        byte[] headTrim = new byte[Math.max(0, read)];
        if (read > 0) System.arraycopy(header, 0, headTrim, 0, read);
        String kind = nativeDetectMediaKind(headTrim, file.getName());
        if (kind == null) kind = "File";

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0E1014"));

        // Compact Top Bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(24, 60, 24, 24);
        topBar.setBackgroundColor(Color.parseColor("#161920"));

        Button back = new Button(this);
        back.setText("←");
        back.setTextColor(Color.WHITE);
        back.setBackgroundColor(Color.parseColor("#1F242E"));
        back.setOnClickListener(v -> finish());
        topBar.addView(back);

        TextView titleView = new TextView(this);
        titleView.setText((title != null && !title.isEmpty() ? title : file.getName()) + "  [" + kind + "]");
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(14f);
        titleView.setSingleLine(true);
        titleView.setPadding(24, 0, 24, 0);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        topBar.addView(titleView, tlp);

        Button ext = new Button(this);
        ext.setText("Open");
        ext.setTextColor(Color.WHITE);
        ext.setBackgroundColor(Color.parseColor("#2563EB"));
        ext.setOnClickListener(v -> openExternally(file));
        topBar.addView(ext);

        root.addView(topBar);

        FrameLayout content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        switch (kind) {
            case "Video":
            case "Audio":
                attachVideoAudioPlayer(content, file);
                break;
            case "Image":
                attachImageViewer(content, file);
                break;
            case "PDF":
                attachPdfViewer(content, file);
                break;
            case "HTML":
                WebView wv = new WebView(this);
                wv.getSettings().setAllowFileAccess(true);
                wv.loadUrl(Uri.fromFile(file).toString());
                content.addView(wv);
                break;
            case "Text":
                attachTextViewer(content, file);
                break;
            default:
                openExternally(file);
                finish();
                return;
        }

        setContentView(root);
    }

    private void attachVideoAudioPlayer(FrameLayout content, File file) {
        VideoView vv = new VideoView(this);
        MediaController mc = new MediaController(this);
        mc.setAnchorView(vv);
        vv.setMediaController(mc);
        vv.setVideoURI(Uri.fromFile(file));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
        );
        content.addView(vv, lp);
        vv.setOnPreparedListener(mp -> {
            mp.setLooping(false);
            vv.start();
        });
    }

    private void attachImageViewer(FrameLayout content, File file) {
        Bitmap bmp = BitmapFactory.decodeFile(file.getAbsolutePath());
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.MATRIX);
        if (bmp != null) iv.setImageBitmap(bmp);

        final Matrix matrix = new Matrix();
        final float[] scale = {1f};
        ScaleGestureDetector detector = new ScaleGestureDetector(this,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(ScaleGestureDetector d) {
                        scale[0] = Math.max(0.5f, Math.min(scale[0] * d.getScaleFactor(), 5f));
                        matrix.setScale(scale[0], scale[0], d.getFocusX(), d.getFocusY());
                        iv.setImageMatrix(matrix);
                        return true;
                    }
                });
        iv.setOnTouchListener((v, e) -> {
            detector.onTouchEvent(e);
            return true;
        });
        content.addView(iv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void attachPdfViewer(FrameLayout content, File file) {
        ScrollView sv = new ScrollView(this);
        LinearLayout pages = new LinearLayout(this);
        pages.setOrientation(LinearLayout.VERTICAL);
        pages.setPadding(16, 16, 16, 16);
        try (ParcelFileDescriptor pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
             PdfRenderer renderer = new PdfRenderer(pfd)) {
            int maxPages = Math.min(renderer.getPageCount(), 25);
            for (int i = 0; i < maxPages; i++) {
                PdfRenderer.Page page = renderer.openPage(i);
                Bitmap bmp = Bitmap.createBitmap(page.getWidth() * 2, page.getHeight() * 2, Bitmap.Config.ARGB_8888);
                bmp.eraseColor(Color.WHITE);
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                page.close();

                ImageView iv = new ImageView(this);
                iv.setAdjustViewBounds(true);
                iv.setImageBitmap(bmp);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.bottomMargin = 20;
                pages.addView(iv, lp);
            }
        } catch (Exception e) {
            Toast.makeText(this, "PDF render error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
        sv.addView(pages);
        content.addView(sv);
    }

    private void attachTextViewer(FrameLayout content, File file) {
        ScrollView sv = new ScrollView(this);
        TextView tv = new TextView(this);
        tv.setTextColor(Color.parseColor("#F4F6FA"));
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setTextSize(12f);
        tv.setPadding(24, 24, 24, 24);
        tv.setTextIsSelectable(true);
        try (FileInputStream fis = new FileInputStream(file)) {
            int maxBytes = (int) Math.min(file.length(), 256 * 1024);
            byte[] buf = new byte[maxBytes];
            int n = fis.read(buf);
            tv.setText(new String(buf, 0, Math.max(0, n), StandardCharsets.UTF_8));
        } catch (Exception e) {
            tv.setText("Unable to read file: " + e.getMessage());
        }
        sv.addView(tv);
        content.addView(sv);
    }

    private void openExternally(File file) {
        try {
            Intent view = new Intent(Intent.ACTION_VIEW);
            view.setDataAndType(Uri.fromFile(file), "*/*");
            view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(Intent.createChooser(view, "Open with"));
        } catch (Exception e) {
            Toast.makeText(this, "No external app found", Toast.LENGTH_SHORT).show();
        }
    }
}
