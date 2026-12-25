package com.darksigma.qx;

import android.graphics.Bitmap;
import java.util.ArrayList;
import java.util.List;

public class VisionAnalyzer {

    private static class Candle {
        int x1, x2, top, bottom;
        boolean red;
        boolean upperWick, lowerWick;
        double bodyFill;
    }

    public static String analyze(Bitmap bitmap, int timeframeMinutes) {
        if (bitmap == null) return "WAIT\nIMAGE NOT AVAILABLE";

        int width = bitmap.getWidth();
        int height = bitmap.getHeight();

        if (width < 200 || height < 300) {
            return "WAIT\nIMAGE RESOLUTION TOO LOW";
        }

        int left = (int)(width * 0.04);
        int right = (int)(width * 0.96);
        int top = (int)(height * 0.16);
        int bottom = (int)(height * 0.70);

        int w = right - left;
        int h = bottom - top;

        int[] pixels = new int[w * h];
        bitmap.getPixels(pixels, 0, w, left, top, w, h);

        List<Candle> candles = new ArrayList<>();
        int redCandidates = detect(pixels, w, h, true, candles);
        int greenCandidates = detect(pixels, w, h, false, candles);

        int upper = 0;
        int lower = 0;
        int verified = 0;

        for (Candle c : candles) {
            if (c.upperWick) upper++;
            if (c.lowerWick) lower++;
            if (c.upperWick && c.lowerWick) verified++;
        }

        return "WAIT - ANALYSIS ONLY\n"
                + "Timeframe: " + timeframeMinutes + "M\n"
                + "Red body candidates: " + redCandidates + "\n"
                + "Green body candidates: " + greenCandidates + "\n"
                + "Detected bodies: " + candles.size() + "\n"
                + "Upper wick candidates: " + upper + "\n"
                + "Lower wick candidates: " + lower + "\n"
                + "Both wick candidates: " + verified + "\n"
                + "Body shape: FILTERED APPROXIMATION\n"
                + "Wick: CANDIDATE CHECKED\n"
                + "Signal: WAIT\n"
                + "Reason: OHLC HISTORY NOT VERIFIED";
    }

    private static boolean matches(int pixel, boolean red) {
        int r = (pixel >> 16) & 255;
        int g = (pixel >> 8) & 255;
        int b = pixel & 255;

        int max = Math.max(r, Math.max(g, b));
        int min = Math.min(r, Math.min(g, b));

        if (max - min < 45) return false;

        if (red) {
            return r > 105 && r > g * 1.30 && r > b * 1.20;
        }

        return g > 105 && g > r * 1.20 && g > b * 1.10;
    }

    private static int detect(
            int[] pixels, int w, int h,
            boolean red, List<Candle> output) {

        int count = 0;
        int start = -1;
        int gap = 0;

        for (int x = 0; x <= w; x++) {
            int colored = 0;

            if (x < w) {
                for (int y = 0; y < h; y++) {
                    if (matches(pixels[y * w + x], red)) {
                        colored++;
                    }
                }
            }

            if (colored >= 2) {
                if (start < 0) start = x;
                gap = 0;
            } else if (start >= 0) {
                gap++;
                if (gap > 1 || x == w) {
                    int end = x - gap;
                    Candle c = inspect(
                            pixels, w, h, start, end, red);

                    if (c != null) {
                        output.add(c);
                        count++;
                    }
                    start = -1;
                    gap = 0;
                }
            }
        }

        return count;
    }

    private static Candle inspect(
            int[] pixels, int w, int h,
            int x1, int x2, boolean red) {

        int width = x2 - x1 + 1;

        if (width < 2 || width > 18) return null;

        int[] rows = new int[h];
        int total = 0;

        for (int y = 0; y < h; y++) {
            for (int x = x1; x <= x2; x++) {
                if (matches(pixels[y * w + x], red)) {
                    rows[y]++;
                    total++;
                }
            }
        }

        int threshold = Math.max(2,
                (int)Math.ceil(width * 0.45));

        int bodyTop = -1;
        int bodyBottom = -1;

        for (int y = 0; y < h; y++) {
            if (rows[y] >= threshold) {
                if (bodyTop < 0) bodyTop = y;
                bodyBottom = y;
            }
        }

        if (bodyTop < 0) return null;

        int bodyHeight = bodyBottom - bodyTop + 1;
        if (bodyHeight < 3) return null;

        int bodyPixels = 0;
        for (int y = bodyTop; y <= bodyBottom; y++) {
            bodyPixels += rows[y];
        }

        double fill = bodyPixels /
                (double)(width * bodyHeight);

        if (fill < 0.45) return null;

        boolean upperWick = false;
        boolean lowerWick = false;

        for (int y = 0; y < bodyTop; y++) {
            if (rows[y] > 0) upperWick = true;
        }

        for (int y = bodyBottom + 1; y < h; y++) {
            if (rows[y] > 0) lowerWick = true;
        }

        Candle c = new Candle();
        c.x1 = x1;
        c.x2 = x2;
        c.top = bodyTop;
        c.bottom = bodyBottom;
        c.red = red;
        c.upperWick = upperWick;
        c.lowerWick = lowerWick;
        c.bodyFill = fill;

        return c;
    }
}
