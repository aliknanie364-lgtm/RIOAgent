package com.rioagent.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.util.DisplayMetrics;

import com.googlecode.tesseract.android.TessBaseAPI.PageIteratorLevel;
import com.googlecode.tesseract.android.ResultIterator;
import com.googlecode.tesseract.android.TessBaseAPI;
import android.view.WindowManager;

import androidx.core.app.NotificationCompat;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

public class CaptureService extends Service {
    public static final String ACTION_START = "com.rioagent.app.action.CAPTURE_START";
    public static final String ACTION_STOP = "com.rioagent.app.action.CAPTURE_STOP";
    public static final String ACTION_STATUS = "com.rioagent.app.action.CAPTURE_STATUS";
    public static final String ACTION_UPDATE = "com.rioagent.app.action.UPDATE";
    public static final String EXTRA_RESULT_CODE = "result_code";
    public static final String EXTRA_RESULT_DATA = "result_data";
    public static final String EXTRA_STATUS = "status";
    public static final String EXTRA_WIDTH = "width";
    public static final String EXTRA_HEIGHT = "height";
    public static final String EXTRA_FRAME = "frame_jpeg";
    public static final String EXTRA_OCR_TEXTS = "ocr_texts";
    public static final String EXTRA_OCR_BOUNDS = "ocr_bounds";
    public static final String EXTRA_OCR_CONFIDENCE = "ocr_confidence";
    public static final String EXTRA_FARM_MARKER = "farm_marker_bounds";
    public static final String EXTRA_FARM_MARKER_CONFIDENCE = "farm_marker_confidence";
    public static final String EXTRA_PLANT_CANDIDATES = "farm_plant_candidates";
    public static final String EXTRA_CONTROL_CANDIDATE = "farm_control_candidate";

    private static final String CHANNEL_ID = "rio_capture";
    private static final int NOTIFICATION_ID = 2708;
    private MediaProjection projection;
    private VirtualDisplay virtualDisplay;
    private ImageReader imageReader;
    private HandlerThread workerThread;
    private Handler worker;
    private int width, height, density;
    private final AtomicBoolean framePending = new AtomicBoolean(false);
    private long lastFrameAt;
    private MediaProjection.Callback projectionCallback;
    private TessBaseAPI tessBaseAPI;
    private volatile boolean ocrReady;
    private final FarmControlDetector.Stabilizer controlStabilizer = new FarmControlDetector.Stabilizer();

    @Override public void onCreate() {
        super.onCreate();
        DisplayMetrics metrics = new DisplayMetrics();
        WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        wm.getDefaultDisplay().getRealMetrics(metrics);
        width = metrics.widthPixels;
        height = metrics.heightPixels;
        density = metrics.densityDpi;
        workerThread = new HandlerThread("RIO-Capture");
        workerThread.start();
        worker = new Handler(workerThread.getLooper());
        worker.post(this::initializeArabicOcr);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "RIOAgent Screen Capture", NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) { stopCapture(); return START_NOT_STICKY; }
        if (ACTION_STOP.equals(intent.getAction())) { stopCapture(); return START_NOT_STICKY; }
        if (ACTION_START.equals(intent.getAction())) {
            int code = intent.getIntExtra(EXTRA_RESULT_CODE, 0);
            Intent data;
            if (Build.VERSION.SDK_INT >= 33) data = intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent.class);
            else { //noinspection deprecation
                data = intent.getParcelableExtra(EXTRA_RESULT_DATA);
            }
            if (data == null) { broadcastStatus("بيانات إذن الالتقاط غير موجودة"); stopCapture(); return START_NOT_STICKY; }
            Notification n = new NotificationCompat.Builder(this, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_menu_camera)
                    .setContentTitle("RIOAgent")
                    .setContentText("التقاط الشاشة نشط بموافقتك")
                    .setOngoing(true).build();
            if (Build.VERSION.SDK_INT >= 29)
                startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            else startForeground(NOTIFICATION_ID, n);
            startProjection(code, data);
        }
        return START_NOT_STICKY;
    }

    private void startProjection(int resultCode, Intent data) {
        try {
            MediaProjectionManager manager = (MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);
            projection = manager.getMediaProjection(resultCode, data);
            if (projection == null) { broadcastStatus("تعذر إنشاء جلسة الالتقاط"); stopCapture(); return; }
            projectionCallback = new MediaProjection.Callback() {
                @Override public void onStop() { if (projection != null) stopCapture(); }
            };
            projection.registerCallback(projectionCallback, worker);
            imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2);
            imageReader.setOnImageAvailableListener(reader -> {
                Image image = null;
                Bitmap padded = null;
                Bitmap frame = null;
                try {
                    image = reader.acquireLatestImage();
                    if (image == null) return;
                    long now = System.currentTimeMillis();
                    if (now - lastFrameAt < 700 || !framePending.compareAndSet(false, true)) return;
                    lastFrameAt = now;
                    Image.Plane plane = image.getPlanes()[0];
                    ByteBuffer buffer = plane.getBuffer();
                    int pixelStride = plane.getPixelStride();
                    int rowPadding = plane.getRowStride() - pixelStride * width;
                    padded = Bitmap.createBitmap(width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888);
                    buffer.rewind();
                    padded.copyPixelsFromBuffer(buffer);
                    frame = Bitmap.createBitmap(padded, 0, 0, width, height);
                    int targetWidth = Math.min(1280, width);
                    int targetHeight = Math.max(1, (int)((long)height * targetWidth / width));
                    Bitmap scaled = Bitmap.createScaledBitmap(frame, targetWidth, targetHeight, true);
                    FarmControlDetector.StableCandidate control = null;
                    if (ocrReady && tessBaseAPI != null) {
                        int[] controlPixels = new int[targetWidth * targetHeight];
                        scaled.getPixels(controlPixels, 0, targetWidth, 0, 0, targetWidth, targetHeight);
                        control = controlStabilizer.update(FarmControlDetector.detect(controlPixels, targetWidth, targetHeight));
                    }
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    scaled.compress(Bitmap.CompressFormat.JPEG, 55, out);
                    byte[] jpeg = out.toByteArray();
                    if (ocrReady && tessBaseAPI != null) {
                        try {
                            ArrayList<String> lines = new ArrayList<>();
                            ArrayList<Integer> coords = new ArrayList<>();
                            ArrayList<Integer> confidences = new ArrayList<>();
                            float sx = (float) width / targetWidth;
                            float sy = (float) height / targetHeight;
                            tessBaseAPI.setImage(scaled);
                            tessBaseAPI.getUTF8Text(); // force recognition before iterating text lines
                            ResultIterator iterator = tessBaseAPI.getResultIterator();
                            if (iterator != null) {
                                try {
                                    iterator.begin();
                                    do {
                                        String value = iterator.getUTF8Text(PageIteratorLevel.RIL_TEXTLINE);
                                        android.graphics.Rect b = iterator.getBoundingRect(PageIteratorLevel.RIL_TEXTLINE);
                                        if (value == null || value.trim().isEmpty() || b == null) continue;
                                        lines.add(value.trim());
                                        confidences.add(Math.round(iterator.confidence(PageIteratorLevel.RIL_TEXTLINE)));
                                        coords.add(Math.round(b.left * sx));
                                        coords.add(Math.round(b.top * sy));
                                        coords.add(Math.round(b.right * sx));
                                        coords.add(Math.round(b.bottom * sy));
                                    } while (iterator.next(PageIteratorLevel.RIL_TEXTLINE));
                                } finally { iterator.delete(); }
                            }
                            int[] bounds = new int[coords.size()];
                            for (int j = 0; j < coords.size(); j++) bounds[j] = coords.get(j);
                            int[] confidence = new int[confidences.size()];
                            for (int j = 0; j < confidences.size(); j++) confidence[j] = confidences.get(j);
                            Intent analyzed = new Intent(ACTION_STATUS);
                            analyzed.setPackage(getPackageName());
                            analyzed.putExtra(EXTRA_STATUS, "FRAME_ANALYZED");
                            analyzed.putStringArrayListExtra(EXTRA_OCR_TEXTS, lines);
                            analyzed.putExtra(EXTRA_OCR_BOUNDS, bounds);
                            analyzed.putExtra(EXTRA_OCR_CONFIDENCE, confidence);
                            java.util.List<FarmVision.PlantCandidate> plants = FarmVision.findPlantCandidates(scaled);
                            int[] plantData = new int[plants.size() * 9];
                            for (int pi = 0; pi < plants.size(); pi++) {
                                FarmVision.PlantCandidate plant = plants.get(pi);
                                int off = pi * 9;
                                plantData[off] = Math.round(plant.bounds.left * sx);
                                plantData[off + 1] = Math.round(plant.bounds.top * sy);
                                plantData[off + 2] = Math.round(plant.bounds.right * sx);
                                plantData[off + 3] = Math.round(plant.bounds.bottom * sy);
                                plantData[off + 4] = plant.greenPercent;
                                plantData[off + 5] = plant.yellowPercent;
                                plantData[off + 6] = plant.brownPercent;
                                plantData[off + 7] = plant.state.ordinal();
                                plantData[off + 8] = Math.round(plant.confidence * 100f);
                            }
                            analyzed.putExtra(EXTRA_PLANT_CANDIDATES, plantData);
                            if(control!=null && control.stable) analyzed.putExtra(EXTRA_CONTROL_CANDIDATE,new int[]{
                                    Math.round(control.x*10000f),Math.round(control.y*10000f),
                                    Math.round(control.radius*10000f),Math.round(control.confidence*10000f)});
                            FarmVision.Marker marker = FarmVision.findRedMarker(scaled);
                            if (marker != null) {
                                float markerScaleX = (float) width / targetWidth;
                                float markerScaleY = (float) height / targetHeight;
                                analyzed.putExtra(EXTRA_FARM_MARKER, new int[]{
                                        Math.round(marker.bounds.left * markerScaleX),
                                        Math.round(marker.bounds.top * markerScaleY),
                                        Math.round(marker.bounds.right * markerScaleX),
                                        Math.round(marker.bounds.bottom * markerScaleY)});
                                analyzed.putExtra(EXTRA_FARM_MARKER_CONFIDENCE, marker.confidence);
                            }
                            sendBroadcast(analyzed);
                        } catch (Throwable ocrError) {
                            broadcastStatus("تعذر تحليل النص العربي: " + ocrError.getClass().getSimpleName());
                        }
                    }
                    scaled.recycle();
                    Intent result = new Intent(ACTION_STATUS);
                    result.setPackage(getPackageName());
                    result.putExtra(EXTRA_STATUS, "FRAME_READY");
                    result.putExtra(EXTRA_WIDTH, targetWidth);
                    result.putExtra(EXTRA_HEIGHT, targetHeight);
                    result.putExtra(EXTRA_FRAME, jpeg);
                    sendBroadcast(result);
                } catch (Throwable t) {
                    broadcastStatus("خطأ في قراءة الإطار: " + t.getClass().getSimpleName());
                } finally {
                    if (frame != null) frame.recycle();
                    if (padded != null) padded.recycle();
                    if (image != null) image.close();
                    framePending.set(false);
                }
            }, worker);
            virtualDisplay = projection.createVirtualDisplay("RIOAgent-Capture", width, height, density,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, imageReader.getSurface(), null, worker);
            broadcastStatus("CAPTURE_STARTED");
        } catch (Throwable t) {
            broadcastStatus("فشل الالتقاط: " + t.getClass().getSimpleName());
            stopCapture();
        }
    }

    private void initializeArabicOcr() {
        try {
            File root = new File(getFilesDir(), "tesseract");
            File tessdata = new File(root, "tessdata");
            File model = new File(tessdata, "ara.traineddata");
            if (!model.exists() || model.length() < 1_000_000L) {
                if (!tessdata.exists() && !tessdata.mkdirs()) throw new IllegalStateException("تعذر إنشاء مجلد بيانات OCR");
                try (InputStream in = getAssets().open("tessdata/ara.traineddata");
                     FileOutputStream out = new FileOutputStream(model)) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
                }
            }
            tessBaseAPI = new TessBaseAPI();
            if (!tessBaseAPI.init(root.getAbsolutePath(), "ara")) {
                tessBaseAPI.recycle();
                tessBaseAPI = null;
                throw new IllegalStateException("تعذر تحميل نموذج اللغة العربية");
            }
            tessBaseAPI.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO);
            ocrReady = true;
            broadcastStatus("ARABIC_OCR_READY");
        } catch (Throwable error) {
            ocrReady = false;
            broadcastStatus("فشل تهيئة OCR العربي: " + error.getClass().getSimpleName());
        }
    }

    private void broadcastStatus(String value) {
        Intent i = new Intent(ACTION_STATUS);
        i.setPackage(getPackageName());
        i.putExtra(EXTRA_STATUS, value);
        sendBroadcast(i);
        Intent legacy = new Intent(ACTION_UPDATE);
        legacy.setPackage(getPackageName());
        legacy.putExtra("status", value);
        legacy.putExtra("analysis", "التقاط الشاشة: " + value);
        sendBroadcast(legacy);
    }

    private void stopCapture() {
        try {
            if (imageReader != null) { imageReader.setOnImageAvailableListener(null, null); imageReader.close(); imageReader = null; }
            if (virtualDisplay != null) { virtualDisplay.release(); virtualDisplay = null; }
            if (projection != null) {
                MediaProjection p = projection;
                projection = null;
                if (projectionCallback != null) try { p.unregisterCallback(projectionCallback); } catch (Exception ignored) {}
                p.stop();
            }
        } catch (Exception ignored) {}
        broadcastStatus("CAPTURE_STOPPED");
        stopForeground(true);
        stopSelf();
    }

    @Override public void onDestroy() {
        if (worker != null) {
            worker.post(() -> {
                controlStabilizer.reset();
                if (tessBaseAPI != null) { tessBaseAPI.recycle(); tessBaseAPI = null; }
                if (workerThread != null) workerThread.quitSafely();
            });
        } else if (workerThread != null) {
            workerThread.quitSafely();
        }
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
