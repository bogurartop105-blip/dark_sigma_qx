package com.darksigma.qx;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

public final class CandleHistoryTracker {

    private static final int MAX_SNAPSHOTS = 120;
    private static final ArrayDeque<Snapshot> history = new ArrayDeque<>();

    private static int timeframeMinutes = 1;

    private CandleHistoryTracker() {}

    public static final class Snapshot {
        public final long timestamp;
        public final int timeframe;
        public final int candidateCount;
        public final List<VisionAnalyzer.Candle> candles;

        Snapshot(long timestamp, int timeframe,
                 List<VisionAnalyzer.Candle> candles) {
            this.timestamp = timestamp;
            this.timeframe = timeframe;
            this.candles = new ArrayList<>(candles);
            this.candidateCount = candles.size();
        }
    }

    public static synchronized void setTimeframeMinutes(int minutes) {
        if (minutes < 1) return;

        if (timeframeMinutes != minutes) {
            timeframeMinutes = minutes;
            history.clear();
        }
    }

    public static synchronized void addSnapshot(
            long timestamp, List<VisionAnalyzer.Candle> candles) {

        if (candles == null) return;

        history.addLast(new Snapshot(
                timestamp, timeframeMinutes, candles));

        while (history.size() > MAX_SNAPSHOTS) {
            history.removeFirst();
        }
    }

    public static synchronized String getStatus() {
        if (history.isEmpty()) {
            return "Visual history: WAITING FOR FIRST SNAPSHOT";
        }

        Snapshot latest = history.peekLast();

        return "Visual snapshots: " + history.size()
                + "/" + MAX_SNAPSHOTS
                + " | Latest candidates: " + latest.candidateCount
                + " | Timeframe: " + latest.timeframe + "M"
                + " | Status: PIXEL OBSERVATIONS - OHLC UNVERIFIED";
    }

    public static synchronized List<Snapshot> getHistory() {
        return new ArrayList<>(history);
    }
}
