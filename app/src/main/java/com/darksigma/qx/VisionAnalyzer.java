package com.darksigma.qx;

import android.graphics.Bitmap;

public class VisionAnalyzer {

    public static String analyze(Bitmap bitmap, int timeframeMinutes) {
        if (bitmap == null) {
            return "WAIT\nIMAGE NOT AVAILABLE";
        }

        int width = bitmap.getWidth();
        int height = bitmap.getHeight();

        if (width < 200 || height < 300) {
            return "WAIT\nIMAGE RESOLUTION TOO LOW";
        }

        // Approximate chart region based on the supplied Quotex screenshot.
        int left = (int) (width * 0.04);
        int right = (int) (width * 0.96);
        int top = (int) (height * 0.16);
        int bottom = (int) (height * 0.70);

        int[] redColumns = new int[right - left];
        int[] greenColumns = new int[right - left];

        long redPixels = 0;
        long greenPixels = 0;

        for (int y = top; y < bottom; y++) {
            for (int x = left; x < right; x++) {
                int pixel = bitmap.getPixel(x, y);

                int r = (pixel >> 16) & 0xff;
                int g = (pixel >> 8) & 0xff;
                int b = pixel & 0xff;

                if (r > 130 && r > g * 1.35 && r > b * 1.25) {
                    redColumns[x - left]++;
                    redPixels++;
                } else if (g > 130 && g > r * 1.25 && g > b * 1.15) {
                    greenColumns[x - left]++;
                    greenPixels++;
                }
            }
        }

        int redCandidates = countSegments(redColumns);
        int greenCandidates = countSegments(greenColumns);

        return "WAIT - ANALYSIS ONLY\n"
                + "Timeframe: " + timeframeMinutes + "M\n"
                + "Chart area: DETECTED\n"
                + "Red pixels: " + redPixels + "\n"
                + "Green pixels: " + greenPixels + "\n"
                + "Red candle candidates: " + redCandidates + "\n"
                + "Green candle candidates: " + greenCandidates
                + "\nBody/Wick: NOT VERIFIED";
    }

    private static int countSegments(int[] columns) {
        int segments = 0;
        boolean inside = false;

        for (int value : columns) {
            boolean active = value >= 2;

            if (active && !inside) {
                segments++;
            }

            inside = active;
        }

        return segments;
    }
}
