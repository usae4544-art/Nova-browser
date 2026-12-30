package com.novabrowser.rust;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.media.Image;
import android.media.ImageReader;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Pure Android Camera2 QR scanner whose Y-plane grayscale frames are decoded
 * directly in pure Rust (`rqrr`) via JNI — zero CameraX or ZXing dependencies.
 */
public class NovaQrActivity extends Activity {

    public static final String EXTRA_QR_RESULT = "qr_result";
    private static final int REQ_CAMERA = 3201;

    private TextureView textureView;
    private CameraDevice cameraDevice;
    private CameraCaptureSession captureSession;
    private ImageReader imageReader;
    private HandlerThread bgThread;
    private Handler bgHandler;
    private final AtomicBoolean decoded = new AtomicBoolean(false);
    private long lastScanMs = 0;

    private static native String nativeDecodeQr(byte[] luma, int width, int height);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0E1014"));

        textureView = new TextureView(this);
        root.addView(textureView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        TextView hint = new TextView(this);
        hint.setText("Point at a QR code (Rust rqrr decoder)");
        hint.setTextColor(Color.WHITE);
        hint.setTextSize(14f);
        hint.setPadding(36, 20, 36, 20);
        hint.setBackgroundColor(Color.parseColor("#AA161920"));
        FrameLayout.LayoutParams hintLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL
        );
        hintLp.topMargin = 110;
        root.addView(hint, hintLp);

        Button cancel = new Button(this);
        cancel.setText("Close");
        cancel.setTextColor(Color.WHITE);
        cancel.setBackgroundColor(Color.parseColor("#CC2563EB"));
        cancel.setOnClickListener(v -> finish());
        FrameLayout.LayoutParams btnLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL
        );
        btnLp.bottomMargin = 120;
        root.addView(cancel, btnLp);

        setContentView(root);

        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
        } else {
            initCameraFlow();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_CAMERA && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            initCameraFlow();
        } else {
            Toast.makeText(this, "Camera permission required for QR scan", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void initCameraFlow() {
        bgThread = new HandlerThread("NovaQrCam");
        bgThread.start();
        bgHandler = new Handler(bgThread.getLooper());

        if (textureView.isAvailable()) {
            openCamera();
        } else {
            textureView.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
                @Override public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) { openCamera(); }
                @Override public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) {}
                @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { return true; }
                @Override public void onSurfaceTextureUpdated(SurfaceTexture st) {}
            });
        }
    }

    private void openCamera() {
        try {
            CameraManager cm = (CameraManager) getSystemService(CAMERA_SERVICE);
            if (cm == null) return;
            String backId = null;
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    backId = id;
                    break;
                }
            }
            if (backId == null && cm.getCameraIdList().length > 0) {
                backId = cm.getCameraIdList()[0];
            }
            if (backId == null) {
                finish();
                return;
            }

            imageReader = ImageReader.newInstance(640, 480, ImageFormat.YUV_420_888, 2);
            imageReader.setOnImageAvailableListener(reader -> {
                Image img = reader.acquireLatestImage();
                if (img == null) return;
                try {
                    long now = System.currentTimeMillis();
                    if (decoded.get() || now - lastScanMs < 180) return;
                    lastScanMs = now;

                    Image.Plane yPlane = img.getPlanes()[0];
                    ByteBuffer buf = yPlane.getBuffer();
                    int w = img.getWidth();
                    int h = img.getHeight();
                    int rowStride = yPlane.getRowStride();
                    byte[] luma = new byte[w * h];
                    if (rowStride == w) {
                        buf.get(luma);
                    } else {
                        for (int row = 0; row < h; row++) {
                            buf.position(row * rowStride);
                            buf.get(luma, row * w, Math.min(w, buf.remaining()));
                        }
                    }

                    String result = nativeDecodeQr(luma, w, h);
                    if (result != null && !result.isEmpty() && decoded.compareAndSet(false, true)) {
                        runOnUiThread(() -> {
                            Intent data = new Intent();
                            data.putExtra(EXTRA_QR_RESULT, result);
                            setResult(RESULT_OK, data);
                            finish();
                        });
                    }
                } finally {
                    img.close();
                }
            }, bgHandler);

            if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return;
            cm.openCamera(backId, new CameraDevice.StateCallback() {
                @Override
                public void onOpened(CameraDevice camera) {
                    cameraDevice = camera;
                    startPreview();
                }

                @Override
                public void onDisconnected(CameraDevice camera) {
                    camera.close();
                    cameraDevice = null;
                }

                @Override
                public void onError(CameraDevice camera, int error) {
                    camera.close();
                    cameraDevice = null;
                    finish();
                }
            }, bgHandler);
        } catch (Exception e) {
            Toast.makeText(this, "Camera unavailable", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void startPreview() {
        try {
            SurfaceTexture st = textureView.getSurfaceTexture();
            if (st == null || cameraDevice == null || imageReader == null) return;
            st.setDefaultBufferSize(1280, 720);
            Surface previewSurface = new Surface(st);
            Surface analysisSurface = imageReader.getSurface();

            CaptureRequest.Builder req = cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            req.addTarget(previewSurface);
            req.addTarget(analysisSurface);
            req.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);

            cameraDevice.createCaptureSession(Arrays.asList(previewSurface, analysisSurface),
                    new CameraCaptureSession.StateCallback() {
                        @Override
                        public void onConfigured(CameraCaptureSession session) {
                            captureSession = session;
                            try {
                                session.setRepeatingRequest(req.build(), null, bgHandler);
                            } catch (Exception ignored) {
                            }
                        }

                        @Override
                        public void onConfigureFailed(CameraCaptureSession session) {
                            finish();
                        }
                    }, bgHandler);
        } catch (Exception ignored) {
            finish();
        }
    }

    @Override
    protected void onDestroy() {
        try {
            if (captureSession != null) captureSession.close();
            if (cameraDevice != null) cameraDevice.close();
            if (imageReader != null) imageReader.close();
            if (bgThread != null) bgThread.quitSafely();
        } catch (Exception ignored) {
        }
        super.onDestroy();
    }
}
