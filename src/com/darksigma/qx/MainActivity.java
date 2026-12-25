package com.darksigma.qx;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;
import android.view.Gravity;

public class MainActivity extends Activity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        TextView text = new TextView(this);
        text.setText("DARK SIGMA QX\n\nApp Build Test");
        text.setTextSize(28);
        text.setTextColor(0xFF00FF88);
        text.setBackgroundColor(0xFF101010);
        text.setGravity(Gravity.CENTER);

        setContentView(text);
    }
}
