package com.darksigma.qx;

import android.graphics.Bitmap;

public class VisionAnalyzer {

    public static String analyze(Bitmap bitmap, int timeframeMinutes) {
        if (bitmap == null) {
            return "WAIT\nIMAGE NOT AVAILABLE";
        }

        int width = bitmap.getWidth();
        int height = bitmap.getHeight();

        if (width < 200 || height < 150) {
            return "WAIT\nIMAGE RESOLUTION TOO LOW";
        }

        long red = 0;
        long green = 0;

        for (int y = 0; y < height; y += 2) {
            for (int x = 0; x < width; x += 2) {
                int pixel = bitmap.getPixel(x, y);

                int r = (pixel >> 16) & 0xff;
                int g = (pixel >> 8) & 0xff;
                int b = pixel & 0xff;

                if (r > 150 && g < 120 && b < 120) {
                    red++;
                } else if (g > 140 && r < 130 && b < 130) {
                    green++;
                }
            }
        }

        return "WAIT - NO TRADE\n"
                + "Timeframe: " + timeframeMinutes + "M\n"
                + "Red pixels: " + red + " | Green pixels: " + green
                + "\nChart region: NOT CALIBRATED";
    }
}
