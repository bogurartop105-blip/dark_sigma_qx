package com.darksigma.qx;

public class CandleTracker {

    private static final long CANDLE_DURATION = 60_000L;

    private long candleStartTime = -1;
    private long lastCaptureTime = -1;
    private long completedCandleStartTime = -1;

    private int captureCount = 0;
    private int completedCaptureCount = 0;

    public synchronized void addCapture(long timestamp) {

        if (timestamp <= 0) return;

        if (lastCaptureTime >= 0 && timestamp <= lastCaptureTime) {
            return;
        }

        long windowStart =
            (timestamp / CANDLE_DURATION) * CANDLE_DURATION;

        if (candleStartTime < 0) {
            candleStartTime = windowStart;
        } else if (windowStart > candleStartTime) {
            completedCandleStartTime = candleStartTime;
            completedCaptureCount = captureCount;

            candleStartTime = windowStart;
            captureCount = 0;
        } else if (windowStart < candleStartTime) {
            return;
        }

        lastCaptureTime = timestamp;
        captureCount++;
    }

    public synchronized boolean isCandleWindowComplete(long timestamp) {
        return candleStartTime >= 0
            && timestamp >= candleStartTime + CANDLE_DURATION;
    }

    public synchronized int getCaptureCount() {
        return captureCount;
    }

    public synchronized int getCompletedCaptureCount() {
        return completedCaptureCount;
    }

    public synchronized long getCandleStartTime() {
        return candleStartTime;
    }

    public synchronized long getCompletedCandleStartTime() {
        return completedCandleStartTime;
    }

    public synchronized long getLastCaptureTime() {
        return lastCaptureTime;
    }

    public synchronized void reset() {
        candleStartTime = -1;
        lastCaptureTime = -1;
        completedCandleStartTime = -1;
        captureCount = 0;
        completedCaptureCount = 0;
    }
}
