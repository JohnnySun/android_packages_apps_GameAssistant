package com.odin2.gameassistant.touchmapping;

import android.os.Handler;

public final class HandlerScheduler implements TouchMappingConnectionController.Scheduler {
    private final Handler handler;

    public HandlerScheduler(Handler handler) {
        this.handler = handler;
    }

    @Override
    public TouchMappingConnectionController.Cancellable schedule(
            long delayMillis, Runnable action) {
        handler.postDelayed(action, delayMillis);
        return () -> handler.removeCallbacks(action);
    }
}
