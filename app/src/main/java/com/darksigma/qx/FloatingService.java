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
            statusHandler.removeCallbacks(statusUpdater);
            if (panel != null) wm.removeView(panel);
            panel = null;
            status = null;
            panelOpen = false;
            return;
        }

        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(24, 20, 24, 20);
        panel.setBackgroundColor(Color.rgb(12, 16, 24));

        TextView title = new TextView(this);
        title.setText("DARK SIGMA QX");
        title.setTextColor(Color.GREEN);
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        panel.addView(title);

        status = new TextView(this);
        status.setText("SYSTEM READY\nChart Vision: Not connected");
        status.setTextColor(Color.WHITE);
        status.setTextSize(14);
        status.setPadding(0, 16, 0, 16);
        panel.addView(status);
        updateCaptureStatus();
        statusHandler.removeCallbacks(statusUpdater);
        statusHandler.post(statusUpdater);

        LinearLayout timeframeRow = new LinearLayout(this);
        timeframeRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView tf1 = new TextView(this);
        TextView tf2 = new TextView(this);
        TextView tf5 = new TextView(this);

        TextView[] timeframeButtons = {tf1, tf2, tf5};
        int[] timeframeValues = {1, 2, 5};

        for (int i = 0; i < timeframeButtons.length; i++) {
            final int minutes = timeframeValues[i];
            TextView button = timeframeButtons[i];

            button.setText(minutes + "M");
            button.setTextSize(17);
            button.setGravity(Gravity.CENTER);
            button.setPadding(12, 14, 12, 14);
            button.setTextColor(minutes == selectedTimeframeMinutes
                ? Color.GREEN : Color.WHITE);

            LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1
                );
            timeframeRow.addView(button, params);

            button.setOnClickListener(v -> {
                selectedTimeframeMinutes = minutes;
                ScreenCaptureService.setTimeframeMinutes(minutes);

                for (int j = 0; j < timeframeButtons.length; j++) {
                    timeframeButtons[j].setTextColor(
                        timeframeValues[j] == selectedTimeframeMinutes
                            ? Color.GREEN : Color.WHITE
                    );
                }

                updateCaptureStatus();
            });
        }

        panel.addView(timeframeRow);

        TextView signal = new TextView(this);
        signal.setText("SIGNAL");
        signal.setTextColor(Color.GREEN);
        signal.setTextSize(20);
        signal.setGravity(Gravity.CENTER);
        signal.setPadding(12, 18, 12, 18);
        panel.addView(signal);

        TextView signalResult = new TextView(this);
        signalResult.setText("WAITING FOR ANALYSIS");
        signalResult.setTextColor(Color.YELLOW);
        signalResult.setTextSize(14);
        signalResult.setGravity(Gravity.CENTER);
        signalResult.setPadding(12, 10, 12, 18);
        ScrollView resultScroll = new ScrollView(this);
        resultScroll.setFillViewport(true);
        resultScroll.setVerticalScrollBarEnabled(true);
        resultScroll.addView(signalResult);
        panel.addView(resultScroll,
            new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            ));

        signal.setOnClickListener(v -> {
            signal.setEnabled(false);
            signalResult.setText("CAPTURING CHART...");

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
                            && timeFile.lastModified() >= requestedAt) {
                        try {
                            Bitmap bitmap = BitmapFactory.decodeFile(
                                imageFile.getAbsolutePath());

                            if (bitmap == null) {
                                signalResult.setText("WAIT\nIMAGE ERROR");
                            } else {
                                String result = VisionAnalyzer.analyze(
                                    bitmap, selectedTimeframeMinutes);
                                bitmap.recycle();
                                signalResult.setText(result);
                            }
                        } catch (Exception e) {
                            signalResult.setText("WAIT\nANALYSIS ERROR");
                        }

                        panel.setVisibility(View.VISIBLE);
                        if (bubble != null)
                            bubble.setVisibility(View.VISIBLE);
                        signal.setEnabled(true);
                        return;
                    }

                    if (attempts >= 8) {
                        signalResult.setText("WAIT\nCAPTURE TIMEOUT");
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

        TextView close = new TextView(this);
        close.setText("CLOSE");
        close.setTextColor(Color.RED);
        close.setGravity(Gravity.CENTER);
        close.setPadding(12, 16, 12, 8);
        panel.addView(close);
        close.setOnClickListener(v -> togglePanel());

        TextView exit = new TextView(this);
        exit.setText("EXIT");
        exit.setTextColor(Color.RED);
        exit.setGravity(Gravity.CENTER);
        exit.setPadding(12, 16, 12, 12);
        panel.addView(exit);
        exit.setOnClickListener(v -> stopSelf());

        WindowManager.LayoutParams pp = new WindowManager.LayoutParams(
            300,
            (int) (getResources().getDisplayMetrics().heightPixels * 0.75f),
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
