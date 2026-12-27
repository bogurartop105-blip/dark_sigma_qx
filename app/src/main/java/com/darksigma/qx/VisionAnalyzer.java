package com.darksigma.qx;

import android.graphics.Bitmap;
import java.util.ArrayList;
import java.util.List;

public class VisionAnalyzer {

    public static class Candle {
        public int x1, x2, top, bottom;
        public int high, low, open, close;
        public boolean red;
        public boolean upperWick, lowerWick;
        public double bodyFill;
    }


    public static List<Candle> detectCandles(Bitmap bitmap) {
        List<Candle> candles = new ArrayList<>();
        if (bitmap == null || bitmap.getWidth() < 200
                || bitmap.getHeight() < 300) return candles;

        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int top = (int)(height * 0.17);
        int w = (int)(width * 0.86);
        int h = (int)(height * 0.69) - top;

        if (w <= 0 || h <= 0) return candles;

        int[] pixels = new int[w * h];
        bitmap.getPixels(pixels, 0, w, 0, top, w, h);

        detect(pixels, w, h, true, candles);
        detect(pixels, w, h, false, candles);
        // mergeFragments disabled for detector test
        removeDuplicates(candles);
        validateCandles(candles, w, h);

        for (Candle c : candles) {
            c.top += top;
            c.bottom += top;
            c.high += top;
            c.low += top;
            c.open += top;
            c.close += top;
        }

        candles.sort((a, b) -> Integer.compare(
            (a.x1 + a.x2) / 2, (b.x1 + b.x2) / 2));

        return candles;
    }

    private static boolean hasValidCandleSequence(
            List<Candle> candles, int overlaps, double averageGap) {

        if (candles.size() < 5) return false;
        if (overlaps > 0) return false;
        if (averageGap < 0 || averageGap > 30) return false;

        int validTransitions = 0;
        for (int i = 1; i < candles.size(); i++) {
            Candle previous = candles.get(i - 1);
            Candle current = candles.get(i);

            int distance = current.x1 - previous.x2 - 1;
            if (distance >= 0 && distance <= 30) {
                validTransitions++;
            }
        }

        return validTransitions >= 4;
    }

    private static double averageCandleGap(List<Candle> candles) {
        if (candles.size() < 2) return -1;

        int totalGap = 0;
        int count = 0;

        for (int i = 1; i < candles.size(); i++) {
            Candle previous = candles.get(i - 1);
            Candle current = candles.get(i);
            int gap = current.x1 - previous.x2 - 1;

            if (gap >= 0) {
                totalGap += gap;
                count++;
            }
        }

        return count == 0 ? -1 : totalGap / (double) count;
    }

    private static int countSequenceOverlaps(List<Candle> candles) {
        int overlaps = 0;
        for (int i = 1; i < candles.size(); i++) {
            if (candles.get(i).x1 <= candles.get(i - 1).x2) {
                overlaps++;
            }
        }
        return overlaps;
    }

    public static String analyze(Bitmap bitmap, int timeframeMinutes) {
        if (bitmap == null) return "WAIT\nIMAGE NOT AVAILABLE";

        if (bitmap.getWidth() < 200 || bitmap.getHeight() < 300) {
            return "WAIT\nIMAGE RESOLUTION TOO LOW";
        }

        int left = 0;
        int top = (int)(bitmap.getHeight() * 0.17);
        List<Candle> candles = detectCandles(bitmap);
        int sequenceOverlaps = countSequenceOverlaps(candles);
        double averageGap = averageCandleGap(candles);
        boolean sequenceValid = hasValidCandleSequence(candles, sequenceOverlaps, averageGap);

        int redCandidates = 0;
        int greenCandidates = 0;
        for (Candle c : candles) {
            if (c.red) redCandidates++;
            else greenCandidates++;
        }

        int upper = 0;
        int lower = 0;
        int verified = 0;

        for (Candle c : candles) {
            if (c.upperWick) upper++;
            if (c.lowerWick) lower++;
            if (c.upperWick && c.lowerWick) verified++;
        }

        StringBuilder positions = new StringBuilder();
        int redShown = 0;
        int greenShown = 0;

        for (Candle c : candles) {
            if (c.red && redShown < 4) {
                appendPosition(positions, c, "RED", 0, 0);
                redShown++;
            } else if (!c.red && greenShown < 4) {
                appendPosition(positions, c, "GREEN", 0, 0);
                greenShown++;
            }
        }

        String waitReason = !sequenceValid
                ? "CANDLE SEQUENCE NOT RELIABLE"
                : "OHLC HISTORY NOT VERIFIED";

        return "WAIT - ANALYSIS ONLY\n"
                + "Timeframe: " + timeframeMinutes + "M\n"
                + "Red body candidates: " + redCandidates + "\n"
                + "Green body candidates: " + greenCandidates + "\n"
                + "Detected bodies: " + candles.size() + "\n"
                + "Sequence overlaps: " + sequenceOverlaps + "\n"
                + "Sequence valid: " + sequenceValid + "\n"
                + "Average candle gap: " + String.format(java.util.Locale.US, "%.1f", averageGap) + "\n"
                + "Upper wick candidates: " + upper + "\n"
                + "Lower wick candidates: " + lower + "\n"
                + "Both wick candidates: " + verified + "\n"
                + "Body: CONNECTED CANDIDATES\n"
                + "Wick: CONNECTED CANDIDATES\n"
                + "CANDLE PIXEL OHLC (NOT PRICE):" + positions + "\n"
                + "Signal: WAIT\n"
                + "Reason: " + waitReason;
    }

    private static void mergeFragments(List<Candle> candles) {
        boolean changed;

        do {
            changed = false;

            for (int i = 0; i < candles.size() && !changed; i++) {
                Candle a = candles.get(i);

                for (int j = i + 1; j < candles.size(); j++) {
                    Candle b = candles.get(j);

                    if (a.red != b.red) continue;

                    int overlap = Math.min(a.x2, b.x2)
                            - Math.max(a.x1, b.x1) + 1;

                    int minWidth = Math.min(
                            a.x2 - a.x1 + 1,
                            b.x2 - b.x1 + 1);

                    int gap = 0;
                    if (a.bottom < b.top) {
                        gap = b.top - a.bottom - 1;
                    } else if (b.bottom < a.top) {
                        gap = a.top - b.bottom - 1;
                    }

                    int centerDistance = Math.abs(
                        (a.x1 + a.x2) - (b.x1 + b.x2)) / 2;

                    int combinedHeight = Math.max(a.bottom, b.bottom)
                            - Math.min(a.top, b.top) + 1;

                    if (overlap <= 0 ||
                        overlap < Math.ceil(minWidth * 0.80) ||
                        centerDistance > Math.max(2, minWidth * 0.15) ||
                        gap > 1 ||
                        combinedHeight > 80) continue;

                    a.x1 = Math.min(a.x1, b.x1);
                    a.x2 = Math.max(a.x2, b.x2);
                    a.top = Math.min(a.top, b.top);
                    a.bottom = Math.max(a.bottom, b.bottom);
                    a.high = Math.min(a.high, b.high);
                    a.low = Math.max(a.low, b.low);
                    a.open = a.red ? a.top : a.bottom;
                    a.close = a.red ? a.bottom : a.top;
                    a.upperWick |= b.upperWick;
                    a.lowerWick |= b.lowerWick;
                    a.bodyFill = Math.max(a.bodyFill, b.bodyFill);

                    candles.remove(j);
                    changed = true;
                    break;
                }
            }
        } while (changed);
    }

    private static void validateCandles(
            List<Candle> candles, int width, int height) {

        candles.removeIf(c -> {
            int bodyWidth = c.x2 - c.x1 + 1;
            int bodyHeight = c.bottom - c.top + 1;

            return c.x1 < 0 || c.x2 >= width
                || c.top < 0 || c.bottom >= height
                || bodyWidth < 4 || bodyWidth > 16
                || bodyHeight < 5 || bodyHeight > 80
                || Double.isNaN(c.bodyFill)
                || c.bodyFill < 0.55
                || c.high > c.top
                || c.low < c.bottom;
        });
    }

    private static void removeDuplicates(List<Candle> candles) {
        for (int i = 0; i < candles.size(); i++) {
            Candle a = candles.get(i);

            for (int j = candles.size() - 1; j > i; j--) {
                Candle b = candles.get(j);

                if (a.red != b.red) continue;

                int overlap = Math.min(a.x2, b.x2)
                        - Math.max(a.x1, b.x1) + 1;

                int minWidth = Math.min(
                        a.x2 - a.x1 + 1,
                        b.x2 - b.x1 + 1);

                int verticalDifference = Math.abs(a.top - b.top)
                        + Math.abs(a.bottom - b.bottom);

                if (overlap > 0 &&
                    overlap >= Math.ceil(minWidth * 0.80) &&
                    verticalDifference <= 4) {
                    candles.remove(j);
                }
            }
        }
    }

    private static void appendPosition(
            StringBuilder positions, Candle c,
            String color, int left, int top) {
        positions.append("\n")
            .append(color)
            .append(" X:").append(left + (c.x1 + c.x2) / 2)
            .append(" TOP:").append(top + c.top)
            .append(" BOTTOM:").append(top + c.bottom)
            .append(" HIGH:").append(top + c.high)
            .append(" LOW:").append(top + c.low)
            .append(" OPEN:").append(top + c.open)
            .append(" CLOSE:").append(top + c.close)
            .append(" WIDTH:").append(c.x2 - c.x1 + 1);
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

        boolean[] seen = new boolean[pixels.length];
        int[] queue = new int[pixels.length];
        int count = 0;

        for (int seed = 0; seed < pixels.length; seed++) {
            if (seen[seed] || !matches(pixels[seed], red))
                continue;

            int head = 0;
            int tail = 0;
            queue[tail++] = seed;
            seen[seed] = true;

            int x1 = w, x2 = 0;
            int y1 = h, y2 = 0;

            while (head < tail) {
                int pos = queue[head++];
                int x = pos % w;
                int y = pos / w;

                x1 = Math.min(x1, x);
                x2 = Math.max(x2, x);
                y1 = Math.min(y1, y);
                y2 = Math.max(y2, y);

                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dy == 0) continue;

                        int nx = x + dx;
                        int ny = y + dy;

                        if (nx < 0 || nx >= w ||
                            ny < 0 || ny >= h) continue;

                        int n = ny * w + nx;

                        if (!seen[n] &&
                            matches(pixels[n], red)) {
                            seen[n] = true;
                            queue[tail++] = n;
                        }
                    }
                }
            }

            int width = x2 - x1 + 1;

            int componentHeight = y2 - y1 + 1;

            if (width < 4 || width > 16 ||
                componentHeight < 4 || componentHeight > 80 ||
                tail < 12) continue;

            int[] rows = new int[y2 - y1 + 1];

            for (int i = 0; i < tail; i++) {
                int y = queue[i] / w;
                rows[y - y1]++;
            }

            int threshold = Math.max(
                2, (int)Math.ceil(width * 0.45));

            int bodyTop = -1;
            int bodyBottom = -1;
            int bestLength = 0;
            int runStart = -1;

            for (int i = 0; i <= rows.length; i++) {
                boolean filled = i < rows.length &&
                                 rows[i] >= threshold;

                if (filled && runStart < 0) {
                    runStart = i;
                } else if (!filled && runStart >= 0) {
                    int len = i - runStart;

                    if (len > bestLength) {
                        bestLength = len;
                        bodyTop = y1 + runStart;
                        bodyBottom = y1 + i - 1;
                    }

                    runStart = -1;
                }
            }

            if (bestLength < 5) continue;

            int bodyPixels = 0;

            for (int y = bodyTop; y <= bodyBottom; y++) {
                bodyPixels += rows[y - y1];
            }

            double fill = bodyPixels /
                (double)(width * bestLength);

            if (fill < 0.55) continue;

            int center = (x1 + x2) / 2;

            int upperLength = measureWick(
                pixels, w, h, center, bodyTop - 1, -1, red);

            int lowerLength = measureWick(
                pixels, w, h, center, bodyBottom + 1, 1, red);

            boolean upper = upperLength >= 2;
            boolean lower = lowerLength >= 2;

            Candle c = new Candle();
            c.x1 = x1;
            c.x2 = x2;
            c.top = bodyTop;
            c.bottom = bodyBottom;
            c.high = bodyTop - upperLength;
            c.low = bodyBottom + lowerLength;
            c.open = red ? bodyTop : bodyBottom;
            c.close = red ? bodyBottom : bodyTop;
            c.red = red;
            c.upperWick = upper;
            c.lowerWick = lower;
            c.bodyFill = fill;

            output.add(c);
            count++;
        }

        return count;
    }

    // Measure same-color wick pixels near the candle center.
    // Allows one missing row but stops after two consecutive empty rows.
    private static int measureWick(
            int[] pixels, int w, int h,
            int center, int startY, int direction, boolean red) {

        int length = 0;
        int emptyRows = 0;

        for (int y = startY; y >= 0 && y < h; y += direction) {
            boolean found = false;

            for (int x = Math.max(0, center - 1);
                 x <= Math.min(w - 1, center + 1); x++) {
                if (matches(pixels[y * w + x], red)) {
                    found = true;
                    break;
                }
            }

            if (found) {
                length++;
                emptyRows = 0;
            } else {
                emptyRows++;
                if (emptyRows >= 2) break;
            }
        }

        return length;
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
