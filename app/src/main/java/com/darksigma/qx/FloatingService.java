package com.darksigma.qx;

import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.IBinder;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.View;
import android.view.MotionEvent;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.widget.Toast;
import android.os.Handler;
import android.os.Looper;
import java.io.File;

public class FloatingService extends Service {

    private WindowManager wm;
    private TextView bubble;
    private LinearLayout panel;
    private boolean panelOpen = false;
    private int selectedTimeframeMinutes = 1;
    private TextView status;
    private final Handler statusHandler = new Handler(Looper.getMainLooper());

    private final Runnable statusUpdater = new Runnable() {
        @Override
        public void run() {
            updateCaptureStatus();
            statusHandler.postDelayed(this, 2000);
        }
    };

    private void updateCaptureStatus() {
        File image = new File(getFilesDir(), "latest_capture.png");
        File time = new File(getFilesDir(), "latest_capture_time.txt");

        boolean connected = image.exists() && image.length() > 0
            && time.exists() && System.currentTimeMillis() - time.lastModified() < 7000;

        if (status != null) {
            status.setText(
                (connected ? "SCREEN CAPTURE: CONNECTED" : "SCREEN CAPTURE: NOT CONNECTED")
                + "\nTimeframe: " + selectedTimeframeMinutes + "M"
                + "\nTap SIGNAL to analyze"
                + "\n\n" + ScreenCaptureService.getCandleTrackingStatus()
                + "\n" + ScreenCaptureService.getCandleHistoryStatus()
                + "\n" + ScreenCaptureService.getPriceScaleStatus()
            );
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();

        wm = (WindowManager) getSystemService(WINDOW_SERVICE);

        bubble = new TextView(this);
        bubble.setText("DS");
        bubble.setTextColor(Color.GREEN);
        bubble.setTextSize(18);
        bubble.setTypeface(null, Typeface.BOLD);
        bubble.setGravity(Gravity.CENTER);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(Color.rgb(15, 20, 25));
        circle.setStroke(3, Color.GREEN);
        bubble.setBackground(circle);
        bubble.setElevation(12);

        WindowManager.LayoutParams bp = new WindowManager.LayoutParams(
            65, 65,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        );

        bp.gravity = Gravity.TOP | Gravity.LEFT;
        bp.x = 30;
        bp.y = 250;

        wm.addView(bubble, bp);

        bubble.setOnClickListener(v -> togglePanel());

        bubble.setOnTouchListener(new View.OnTouchListener() {
            private int startX, startY;
            private float touchX, touchY;
            private boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    startX = bp.x;
                    startY = bp.y;
                    touchX = e.getRawX();
                    touchY = e.getRawY();
                    moved = false;
                    return true;
                }

                if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    int dx = (int)(e.getRawX() - touchX);
                    int dy = (int)(e.getRawY() - touchY);

                    if (Math.abs(dx) > 8 || Math.abs(dy) > 8) moved = true;

                    bp.x = startX + dx;
                    bp.y = startY + dy;
                    wm.updateViewLayout(bubble, bp);
                    return true;
                }

                if (e.getAction() == MotionEvent.ACTION_UP) {
                    if (!moved) togglePanel();
                    return true;
                }
                return true;
            }
        });
    }

    private void togglePanel() {
        if (panelOpen) {
            if (panel != null) {
                wm.removeView(panel);
                panel = null;
            }
            panelOpen = false;
            return;
        }

        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(18, 16, 18, 12);

        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.rgb(18, 18, 18));
        background.setCornerRadius(22);
        background.setStroke(2, Color.GREEN);
        panel.setBackground(background);

        TextView signalResult = new TextView(this);
        signalResult.setText("WAIT");
        signalResult.setTextColor(Color.YELLOW);
        signalResult.setTextSize(30);
        signalResult.setTypeface(null, Typeface.BOLD);
        signalResult.setGravity(Gravity.CENTER);
        signalResult.setPadding(8, 18, 8, 18);

        TextView analysisDetails = new TextView(this);
        analysisDetails.setText("ANALYSIS DETAILS\nWaiting for SIGNAL...");
        analysisDetails.setTextColor(Color.WHITE);
        analysisDetails.setTextSize(11);
        analysisDetails.setGravity(Gravity.START);
        analysisDetails.setPadding(10, 8, 10, 12);

        TextView signal = new TextView(this);
        signal.setText("SIGNAL");
        signal.setTextColor(Color.BLACK);
        signal.setTextSize(20);
        signal.setTypeface(null, Typeface.BOLD);
        signal.setGravity(Gravity.CENTER);
        signal.setPadding(12, 14, 12, 14);

        GradientDrawable signalBg = new GradientDrawable();
        signalBg.setColor(Color.GREEN);
        signalBg.setCornerRadius(14);
        signal.setBackground(signalBg);

        panel.addView(signal, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ));

        panel.addView(signalResult, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ));

        panel.addView(analysisDetails, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ));

        TextView close = new TextView(this);
        close.setText("CLOSE");
        close.setTextColor(Color.LTGRAY);
        close.setTextSize(14);
        close.setGravity(Gravity.CENTER);
        close.setPadding(8, 10, 8, 6);
        panel.addView(close);
        close.setOnClickListener(v -> togglePanel());

        TextView exit = new TextView(this);
        exit.setText("EXIT");
        exit.setTextColor(Color.RED);
        exit.setTextSize(14);
        exit.setGravity(Gravity.CENTER);
        exit.setPadding(8, 10, 8, 8);
        panel.addView(exit);
        exit.setOnClickListener(v -> stopSelf());

        signal.setOnClickListener(v -> {
            signal.setEnabled(false);
            signalResult.setText("WAIT");
            signalResult.setTextColor(Color.YELLOW);
            analysisDetails.setText("ANALYSIS DETAILS\nCapturing chart...");

            panel.setVisibility(View.INVISIBLE);
            if (bubble != null) bubble.setVisibility(View.INVISIBLE);

            long requestedAt = System.currentTimeMillis();

            Intent capture = new Intent(this, ScreenCaptureService.class);
            capture.setAction("com.darksigma.qx.CAPTURE_NOW");
            startService(capture);

            statusHandler.postDelayed(new Runnable() {
                int attempts = 0;

                @Override
                public void run() {
                    File imageFile = new File(
                        getFilesDir(), "latest_capture.png");
                    File timeFile = new File(
                        getFilesDir(), "latest_capture_time.txt");

                    attempts++;

                    if (imageFile.exists()
                            && timeFile.exists()
                            && timeFile.lastModified() >= requestedAt) {
                        try {
                            Bitmap bitmap = BitmapFactory.decodeFile(
                                imageFile.getAbsolutePath());

                            String result = bitmap == null
                                ? ""
                                : VisionAnalyzer.analyze(
                                    bitmap, selectedTimeframeMinutes);

                            if (bitmap != null) bitmap.recycle();

                            String upper = result == null
                                ? ""
                                : result.toUpperCase(java.util.Locale.US);

                            analysisDetails.setText(
                                "ANALYSIS DETAILS\n"
                                + (result == null || result.isEmpty()
                                    ? "No analysis result"
                                    : result)
                            );

                            if (upper.contains("SIGNAL: CALL")) {
                                signalResult.setText("CALL");
                                signalResult.setTextColor(Color.GREEN);
                            } else if (upper.contains("SIGNAL: PUT")) {
                                signalResult.setText("PUT");
                                signalResult.setTextColor(Color.RED);
                            } else {
                                signalResult.setText("WAIT");
                                signalResult.setTextColor(Color.YELLOW);
                            }
                        } catch (Exception e) {
                            analysisDetails.setText(
                                "ANALYSIS DETAILS\nERROR: " + e.getMessage());
                            signalResult.setText("WAIT");
                            signalResult.setTextColor(Color.YELLOW);
                        }

                        panel.setVisibility(View.VISIBLE);
                        if (bubble != null)
                            bubble.setVisibility(View.VISIBLE);
                        signal.setEnabled(true);
                        return;
                    }

                    if (attempts >= 8) {
                        analysisDetails.setText(
                            "ANALYSIS DETAILS\nCapture timeout - check screen capture.");
                        signalResult.setText("WAIT");
                        signalResult.setTextColor(Color.YELLOW);
                        panel.setVisibility(View.VISIBLE);
                        if (bubble != null)
                            bubble.setVisibility(View.VISIBLE);
                        signal.setEnabled(true);
                        return;
                    }

                    statusHandler.postDelayed(this, 500);
                }
            }, 1500);
        });

        WindowManager.LayoutParams pp = new WindowManager.LayoutParams(
            (int) (getResources().getDisplayMetrics().density * 230),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        );

        pp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        pp.y = 180;

        wm.addView(panel, pp);
        panelOpen = true;
    }

    @Override
    public void onDestroy() {
        statusHandler.removeCallbacks(statusUpdater);
        if (bubble != null) wm.removeView(bubble);
        if (panel != null) wm.removeView(panel);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
