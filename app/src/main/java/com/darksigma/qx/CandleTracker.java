package com.darksigma.qx;

public class CandleTracker {

    private int timeframeMinutes = 1;
    private long windowStart = -1;
    private long lastCaptureTime = -1;
    private int currentSamples = 0;
    private int completedWindows = 0;
    private int lastCompletedSamples = 0;

    public synchronized void setTimeframeMinutes(int minutes) {
        if (minutes != 1 && minutes != 2 && minutes != 5) return;

        if (timeframeMinutes != minutes) {
            timeframeMinutes = minutes;
            reset();
        }
    }

    public synchronized void addCapture(long timestamp) {
        if (timestamp <= 0 || timestamp <= lastCaptureTime) return;

        long duration = timeframeMinutes * 60_000L;
        long newWindow = (timestamp / duration) * duration;

        if (windowStart < 0) {
            windowStart = newWindow;
        } else if (newWindow > windowStart) {
            lastCompletedSamples = currentSamples;
            completedWindows++;
            currentSamples = 0;
            windowStart = newWindow;
        } else if (newWindow < windowStart) {
            return;
        }

        lastCaptureTime = timestamp;
        currentSamples++;
    }

    public synchronized String getStatus() {
        return "Sample timeframe: " + timeframeMinutes + "M"
            + "\nCurrent window samples: " + currentSamples
            + "\nCompleted sample windows: " + completedWindows
            + "\nLast completed window samples: " + lastCompletedSamples;
    }

    public synchronized void reset() {
        windowStart = -1;
        lastCaptureTime = -1;
        currentSamples = 0;
        completedWindows = 0;
        lastCompletedSamples = 0;
    }
}
