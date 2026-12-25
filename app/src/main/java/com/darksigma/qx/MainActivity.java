package com.darksigma.qx;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.graphics.Color;
import android.view.Gravity;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ImageView;
import android.graphics.Bitmap;
import android.media.projection.MediaProjectionManager;
import android.content.Context;
import android.os.Build;
import java.io.File;

public class MainActivity extends Activity {

    private TextView status;
    private static final int CAPTURE_REQUEST = 2001;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(25, 30, 25, 30);
        layout.setBackgroundColor(Color.rgb(12, 12, 18));

        TextView title = new TextView(this);
        title.setText("DARK SIGMA QX");
        title.setTextSize(27);
        title.setTextColor(Color.GREEN);
        title.setGravity(Gravity.CENTER);
        layout.addView(title);

        status = new TextView(this);
        status.setText("SYSTEM READY");
        status.setTextColor(Color.WHITE);
        status.setTextSize(16);
        status.setGravity(Gravity.CENTER);
        status.setPadding(10, 35, 10, 35);
        layout.addView(status);

        Button start = new Button(this);
        start.setText("ENABLE FLOATING BUBBLE");
        layout.addView(start);
        start.setOnClickListener(v -> enableBubble());

        Button capture = new Button(this);
        capture.setText("START SCREEN CAPTURE");
        layout.addView(capture);
        capture.setOnClickListener(v -> requestScreenCapture());

        Button check = new Button(this);
        check.setText("PREVIEW CAPTURED CHART");
        layout.addView(check);

        ImageView preview = new ImageView(this);
        preview.setBackgroundColor(Color.BLACK);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);

        layout.addView(preview, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            (int) (260 * getResources().getDisplayMetrics().density)
        ));

        check.setOnClickListener(v -> {
            File image = new File(getFilesDir(), "latest_capture.png");

            if (image.exists() && image.length() > 0) {
                Bitmap bitmap = android.graphics.BitmapFactory.decodeFile(
                    image.getAbsolutePath()
                );

                if (bitmap != null) {
                    preview.setImageBitmap(bitmap);
                    status.setText("SCREENSHOT PREVIEW LOADED");
                } else {
                    status.setText("IMAGE DECODE FAILED");
                }
            } else {
                status.setText("NO SCREENSHOT FOUND YET");
            }
        });

        setContentView(layout);
    }

    private void enableBubble() {
        if (!Settings.canDrawOverlays(this)) {
            Intent intent = new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName())
            );
            startActivity(intent);
            return;
        }

        startService(new Intent(this, FloatingService.class));
        status.setText("FLOATING BUBBLE STARTED");
    }

    private void requestScreenCapture() {
        MediaProjectionManager manager =
            (MediaProjectionManager) getSystemService(
                Context.MEDIA_PROJECTION_SERVICE
            );

        startActivityForResult(
            manager.createScreenCaptureIntent(),
            CAPTURE_REQUEST
        );
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == CAPTURE_REQUEST) {
            if (resultCode == RESULT_OK && data != null) {
                Intent service = new Intent(this, ScreenCaptureService.class);
                service.putExtra(
                    ScreenCaptureService.EXTRA_RESULT_CODE, resultCode
                );
                service.putExtra(
                    ScreenCaptureService.EXTRA_RESULT_DATA, data
                );

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(service);
                } else {
                    startService(service);
                }

                Intent freeze = new Intent(this, ScreenCaptureService.class);
                freeze.setAction(ScreenCaptureService.ACTION_FREEZE);
                startService(freeze);

                status.setText("SCREEN CAPTURE PERMISSION GRANTED");
            } else {
                status.setText("SCREEN CAPTURE CANCELLED");
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();

        if (ScreenCaptureService.isRunning) {
            Intent intent = new Intent(this, ScreenCaptureService.class);
            intent.setAction(ScreenCaptureService.ACTION_CAPTURE);
            startService(intent);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (ScreenCaptureService.isRunning) {
            Intent intent = new Intent(this, ScreenCaptureService.class);
            intent.setAction(ScreenCaptureService.ACTION_FREEZE);
            startService(intent);
        }

        if (status != null && Settings.canDrawOverlays(this)) {
            status.setText("OVERLAY PERMISSION GRANTED");
        }
    }
}
