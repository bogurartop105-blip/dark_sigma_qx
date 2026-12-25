package com.darksigma.qx;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.TextView;

public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        TextView screen = new TextView(this);
        screen.setText("DARK SIGMA QX\n\nSYSTEM INITIALIZING");
        screen.setTextSize(26);
        screen.setTextColor(Color.GREEN);
        screen.setBackgroundColor(Color.rgb(12, 12, 18));
        screen.setGravity(Gravity.CENTER);

        setContentView(screen);
    }
}
