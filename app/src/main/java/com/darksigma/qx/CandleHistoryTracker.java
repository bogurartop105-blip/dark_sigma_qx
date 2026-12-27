package com.darksigma.qx;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

public final class CandleHistoryTracker {

    private static final int MAX_CANDLES = 100;
    private static final ArrayDeque<Snapshot> history = new ArrayDeque<>();

    private static int timeframeMinutes = 1;
    private static long currentBucket = -1;
    private static int sampleCount = 0;

    private static int open = 0;
    private static int high = Integer.MAX_VALUE;
    private static int low = Integer.MIN_VALUE;
    private static int close = 0;
    private static boolean red;

    private CandleHistoryTracker() {}

    public static final class Snapshot {
        public final long timestamp;
        public final int timeframe;
        public final int open, high, low, close;
        public final int samples;
        public final boolean red;

        Snapshot(long timestamp, int timeframe, int open,
                 int high, int low, int close,
                 int samples, boolean red) {
            this.timestamp = timestamp;
            this.timeframe = timeframe;
            this.open = open;
            this.high = high;
            this.low = low;
            this.close = close;
            this.samples = samples;
            this.red = red;
        }
    }

    public static synchronized void setTimeframeMinutes(int minutes) {
        if (minutes < 1 || timeframeMinutes == minutes) return;

        timeframeMinutes = minutes;
        history.clear();
        resetCurrent();
    }

    private static void resetCurrent() {
        currentBucket = -1;
        sampleCount = 0;
        open = 0;
        high = Integer.MAX_VALUE;
        low = Integer.MIN_VALUE;
        close = 0;
    }

    public static synchronized void addSnapshot(
            long timestamp, List<VisionAnalyzer.Candle> candles) {

        if (candles == null || candles.isEmpty()) return;

        VisionAnalyzer.Candle latest = candles.get(candles.size() - 1);
        long duration = timeframeMinutes * 60_000L;
        long bucket = timestamp / duration;

        if (currentBucket != bucket) {
            if (currentBucket >= 0 && sampleCount > 0) {
                history.addLast(new Snapshot(
                    currentBucket * duration, timeframeMinutes,
                    open, high, low, close, sampleCount, red
                ));

                while (history.size() > MAX_CANDLES) {
                    history.removeFirst();
                }
            }

            currentBucket = bucket;
            sampleCount = 0;
            open = latest.open;
            high = Integer.MAX_VALUE;
            low = Integer.MIN_VALUE;
        }

        high = Math.min(high, latest.high);
        low = Math.max(low, latest.low);
        close = latest.close;
        red = latest.red;
        sampleCount++;
    }

    public static synchronized String getStatus() {
        return "Completed pixel candles: " + history.size()
            + "/" + MAX_CANDLES
            + " | Current minute samples: " + sampleCount
            + " | Timeframe: " + timeframeMinutes + "M"
            + " | PIXEL OHLC - NOT MARKET PRICE";
    }

    public static synchronized List<Snapshot> getHistory() {
        return new ArrayList<>(history);
    }
}
