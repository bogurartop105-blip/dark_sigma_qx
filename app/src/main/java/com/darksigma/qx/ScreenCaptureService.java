package com.darksigma.qx;

import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.provider.MediaStore;
import android.os.Build;
import android.net.Uri;
import android.database.Cursor;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.IBinder;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.WindowManager;
import android.view.Display;
import android.content.pm.ServiceInfo;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;

public class ScreenCaptureService extends Service {

    private long lastGalleryExportTime = 0;

    private static final CandleTracker candleTracker = new CandleTracker();

    private static volatile String priceScaleStatus = "PRICE SCALE: WAITING";

    public static String getPriceScaleStatus() {
        return priceScaleStatus;
    }


    public static void setTimeframeMinutes(int minutes) {
        candleTracker.setTimeframeMinutes(minutes);
        CandleHistoryTracker.setTimeframeMinutes(minutes);
    }

    public static String getCandleHistoryStatus() {
        return CandleHistoryTracker.getStatus();
    }

    public static String getCandleTrackingStatus() {
        return candleTracker.getStatus();
    }


    public static final String EXTRA_RESULT_CODE = "resultCode";
    public static final String EXTRA_RESULT_DATA = "resultData";
    public static final String ACTION_FREEZE = "com.darksigma.qx.FREEZE";
    public static final String ACTION_CAPTURE = "com.darksigma.qx.CAPTURE";
    public static volatile boolean isRunning = false;

    private volatile boolean captureEnabled = true;
    private final Handler captureHandler = new Handler(Looper.getMainLooper());
    private HandlerThread imageThread;
    private Handler imageHandler;
    private final Runnable enableCapture = () -> captureEnabled = true;

    private static final String CHANNEL_ID = "dark_sigma_capture";

    private MediaProjection projection;
    private VirtualDisplay virtualDisplay;
    private ImageReader imageReader;
    private long lastSavedTime = 0;
    private long lastOcrTime = 0;

    private static final long LIVE_SCAN_INTERVAL_MS = 500L;
    private long lastLiveScanTime = 0;
    private static volatile long liveFrameCount = 0;

    public static long getLiveFrameCount() {
        return liveFrameCount;
    }


    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {

        if (intent == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        String action = intent.getAction();
        if (ACTION_FREEZE.equals(action)) {
            captureHandler.removeCallbacks(enableCapture);
            captureEnabled = false;
            Log.i("DARK_SIGMA", "Capture frozen - app visible");
            return START_NOT_STICKY;
        }
        if ("com.darksigma.qx.CAPTURE_NOW".equals(action)) {
            captureHandler.removeCallbacks(enableCapture);
            captureEnabled = true;
            lastSavedTime = 0;
            return START_NOT_STICKY;
        }

        if (ACTION_CAPTURE.equals(action)) {
            captureHandler.removeCallbacks(enableCapture);
            captureHandler.postDelayed(enableCapture, 30000);
            Log.i("DARK_SIGMA", "Capture starts 30 seconds after app leaves");
            return START_NOT_STICKY;
        }

        createNotificationChannel();

        Notification notification = new Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("DARK SIGMA QX")
            .setContentText("Screen capture is active")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setOngoing(true)
            .build();

        startForeground(
            101,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        );

        int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0);
        Intent resultData = intent.getParcelableExtra(EXTRA_RESULT_DATA);

        if (resultData == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        try {
            MediaProjectionManager manager =
                (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);

            projection = manager.getMediaProjection(resultCode, resultData);

            projection.registerCallback(new MediaProjection.Callback() {
                @Override
                public void onStop() {
                    Log.i("DARK_SIGMA", "Capture stopped");
                    stopSelf();
                }
            }, new Handler(Looper.getMainLooper()));

            isRunning = true;
            startImageCapture();

        } catch (Exception e) {
            Log.e("DARK_SIGMA", "Capture error", e);
            stopSelf();
        }

        return START_NOT_STICKY;
    }

    private void startImageCapture() {

        WindowManager wm =
            (WindowManager) getSystemService(WINDOW_SERVICE);

        Display display = wm.getDefaultDisplay();
        DisplayMetrics metrics = new DisplayMetrics();
        display.getRealMetrics(metrics);

        int width = metrics.widthPixels;
        int height = metrics.heightPixels;
        int density = metrics.densityDpi;

        imageReader = ImageReader.newInstance(
            width, height, PixelFormat.RGBA_8888, 2
        );

        imageThread = new HandlerThread("DARK_SIGMA_IMAGE_SCAN");
        imageThread.start();
        imageHandler = new Handler(imageThread.getLooper());

        imageReader.setOnImageAvailableListener(reader -> {
            Image image = null;
            Bitmap paddedBitmap = null;
            Bitmap finalBitmap = null;

            try {
                image = reader.acquireLatestImage();

                if (image == null) return;
                if (!captureEnabled) return;

                long now = SystemClock.elapsedRealtime();

                if (now - lastLiveScanTime < LIVE_SCAN_INTERVAL_MS) return;
                lastLiveScanTime = now;

                Image.Plane plane = image.getPlanes()[0];
                ByteBuffer buffer = plane.getBuffer();

                int pixelStride = plane.getPixelStride();
                int rowStride = plane.getRowStride();

                int rowPadding =
                    rowStride - pixelStride * width;

                int paddedWidth =
                    width + rowPadding / pixelStride;

                buffer.rewind();

                paddedBitmap = Bitmap.createBitmap(
                    paddedWidth,
                    height,
                    Bitmap.Config.ARGB_8888
                );

                paddedBitmap.copyPixelsFromBuffer(buffer);

                finalBitmap = Bitmap.createBitmap(
                    paddedBitmap, 0, 0, width, height
                );


                liveFrameCount++;

                java.util.List<VisionAnalyzer.Candle> detected =
                    VisionAnalyzer.detectCandles(finalBitmap);

                CandleHistoryTracker.addSnapshot(
                    System.currentTimeMillis(), detected
                );

                if (now - lastSavedTime >= 2000) {
                File output = new File(
                    getFilesDir(), "latest_capture.png"
                );

                try (FileOutputStream stream =
                    new FileOutputStream(output)) {

                    finalBitmap.compress(
                        Bitmap.CompressFormat.PNG, 100, stream
                    );

                    stream.flush();
                }

                File timeFile = new File(
                    getFilesDir(), "latest_capture_time.txt"
                );
                try (FileOutputStream timeStream =
                    new FileOutputStream(timeFile)) {
                    timeStream.write(
                        Long.toString(System.currentTimeMillis()).getBytes("UTF-8")
                    );
                }

                if (now - lastGalleryExportTime >= 5_000L) {
                    saveGalleryCopy(finalBitmap);
                    lastGalleryExportTime = now;
                }


                long captureTimestamp = System.currentTimeMillis();
                candleTracker.addCapture(captureTimestamp);


                }

                if (now - lastSavedTime >= 2000) {
                    lastSavedTime = now;
                }

                if (now - lastOcrTime >= 2000) {
                    lastOcrTime = now;
                    PriceScaleReader.read(finalBitmap, result ->
                        priceScaleStatus = result
                    );
                }
                Log.i(
                    "DARK_SIGMA",
                    "Live frame: " + liveFrameCount
                );

            } catch (Exception e) {
                Log.e("DARK_SIGMA", "Image save failed", e);
            } finally {
                if (finalBitmap != null) finalBitmap.recycle();
                if (paddedBitmap != null) paddedBitmap.recycle();
                if (image != null) image.close();
            }

        }, imageHandler);

        virtualDisplay = projection.createVirtualDisplay(
            "DARK_SIGMA_CAPTURE",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader.getSurface(),
            null,
            null
        );

        Log.i("DARK_SIGMA", "Screenshot capture started");
    }


    private void saveGalleryCopy(Bitmap bitmap) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return;

        try {
            String name = "DARK_SIGMA_latest.png";
            String path = "Pictures/DARK_SIGMA/";
            Uri collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
            Uri target = null;

            String[] projection = {MediaStore.Images.Media._ID};
            String selection = MediaStore.Images.Media.DISPLAY_NAME
                    + "=? AND " + MediaStore.Images.Media.RELATIVE_PATH + "=?";
            String[] args = {name, path};

            try (Cursor cursor = getContentResolver().query(
                    collection, projection, selection, args, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    long id = cursor.getLong(0);
                    target = Uri.withAppendedPath(collection, Long.toString(id));
                }
            }

            if (target == null) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                values.put(MediaStore.Images.Media.RELATIVE_PATH, path);
                values.put(MediaStore.Images.Media.IS_PENDING, 1);
                target = getContentResolver().insert(collection, values);
            }

            if (target == null) throw new Exception("Gallery insert failed");

            try (java.io.OutputStream stream =
                    getContentResolver().openOutputStream(target, "rwt")) {
                if (stream == null) throw new Exception("Gallery stream unavailable");
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) throw new Exception("PNG compression failed");
                stream.flush();
            }

            ContentValues ready = new ContentValues();
            ready.put(MediaStore.Images.Media.IS_PENDING, 0);
            getContentResolver().update(target, ready, null, null);

            Log.i("DARK_SIGMA", "Gallery screenshot updated: " + target);

        } catch (Exception e) {
            Log.e("DARK_SIGMA", "Gallery export failed", e);
        }
    }

    private void createNotificationChannel() {
        NotificationChannel channel = new NotificationChannel(
            CHANNEL_ID,
            "DARK SIGMA Screen Capture",
            NotificationManager.IMPORTANCE_LOW
        );

        NotificationManager manager =
            getSystemService(NotificationManager.class);

        manager.createNotificationChannel(channel);
    }

    @Override
    public void onDestroy() {
        isRunning = false;
        captureHandler.removeCallbacks(enableCapture);

        if (virtualDisplay != null) {
            virtualDisplay.release();
            virtualDisplay = null;
        }

        if (imageReader != null) {
            imageReader.setOnImageAvailableListener(null, null);
            imageReader.close();
            imageReader = null;
        }

        if (imageThread != null) {
            imageThread.quitSafely();
            imageThread = null;
            imageHandler = null;
        }

        if (projection != null) {
            projection.stop();
            projection = null;
        }

        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
