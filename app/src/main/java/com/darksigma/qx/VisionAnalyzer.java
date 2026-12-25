package com.darksigma.qx;

import android.graphics.Bitmap;

public class VisionAnalyzer {

    public static String analyze(Bitmap bitmap, int timeframeMinutes) {
        if (bitmap == null) return "WAIT\nIMAGE NOT AVAILABLE";

        int width = bitmap.getWidth();
        int height = bitmap.getHeight();

        if (width < 200 || height < 300) {
            return "WAIT\nIMAGE RESOLUTION TOO LOW";
        }

        int left = (int) (width * 0.04);
        int right = (int) (width * 0.96);
        int top = (int) (height * 0.16);
        int bottom = (int) (height * 0.70);

        int w = right - left;
        int h = bottom - top;

        int[] pixels = new int[w * h];
        bitmap.getPixels(pixels, 0, w, left, top, w, h);

        int red = countBodies(pixels, w, h, true);
        int green = countBodies(pixels, w, h, false);

        return "WAIT - ANALYSIS ONLY\n"
                + "Timeframe: " + timeframeMinutes + "M\n"
                + "Red body candidates: " + red + "\n"
                + "Green body candidates: " + green + "\n"
                + "Body shape: APPROXIMATE\n"
                + "Wick: NOT VERIFIED";
    }

    private static boolean matches(int pixel, boolean red) {
        int r = (pixel >> 16) & 255;
        int g = (pixel >> 8) & 255;
        int b = pixel & 255;

        if (red) {
            return r > 130 && r > g * 1.35 && r > b * 1.25;
        }

        return g > 130 && g > r * 1.25 && g > b * 1.15;
    }

    private static int countBodies(
            int[] pixels, int w, int h, boolean red) {

        int count = 0;
        int start = -1;
        int minY = h;
        int maxY = -1;
        int colored = 0;

        for (int x = 0; x <= w; x++) {
            int colCount = 0;
            int colMin = h;
            int colMax = -1;

            if (x < w) {
                for (int y = 0; y < h; y++) {
                    if (matches(pixels[y * w + x], red)) {
                        colCount++;
                        colMin = Math.min(colMin, y);
                        colMax = Math.max(colMax, y);
                    }
                }
            }

            if (colCount >= 2) {
                if (start < 0) {
                    start = x;
                    minY = h;
                    maxY = -1;
                    colored = 0;
                }

                minY = Math.min(minY, colMin);
                maxY = Math.max(maxY, colMax);
                colored += colCount;

            } else if (start >= 0) {
                int bw = x - start;
                int bh = maxY - minY + 1;
                double fill = colored / (double) (bw * bh);

                if (bw >= 2 && bw <= 24
                        && bh >= 3 && fill >= 0.35) {
                    count++;
                }

                start = -1;
            }
        }

        return count;
    }
}
