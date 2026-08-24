package com.odin2.gameassistant.touchmapping;

public final class ReconnectBackoff {
    private final long initialDelayMillis;
    private final long maximumDelayMillis;
    private long nextDelayMillis;

    public ReconnectBackoff(long initialDelayMillis, long maximumDelayMillis) {
        if (initialDelayMillis <= 0 || maximumDelayMillis < initialDelayMillis) {
            throw new IllegalArgumentException("invalid reconnect delay bounds");
        }
        this.initialDelayMillis = initialDelayMillis;
        this.maximumDelayMillis = maximumDelayMillis;
        nextDelayMillis = initialDelayMillis;
    }

    public synchronized long takeNextDelayMillis() {
        long delay = nextDelayMillis;
        if (nextDelayMillis < maximumDelayMillis) {
            nextDelayMillis = Math.min(maximumDelayMillis, nextDelayMillis * 2);
        }
        return delay;
    }

    public synchronized void reset() {
        nextDelayMillis = initialDelayMillis;
    }
}
