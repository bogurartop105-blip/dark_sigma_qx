package com.darksigma.qx;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {

    private TextView status;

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
        status.setText("SYSTEM INITIALIZING");
        status.setTextColor(Color.WHITE);
        status.setTextSize(16);
        status.setGravity(Gravity.CENTER);
        status.setPadding(10, 35, 10, 35);
        layout.addView(status);

        Button start = new Button(this);
        start.setText("ENABLE FLOATING BUBBLE");
        layout.addView(start);

        start.setOnClickListener(v -> enableBubble());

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

    @Override
    protected void onResume() {
        super.onResume();

        if (status != null && Settings.canDrawOverlays(this)) {
            status.setText("OVERLAY PERMISSION GRANTED");
        }
    }
}
