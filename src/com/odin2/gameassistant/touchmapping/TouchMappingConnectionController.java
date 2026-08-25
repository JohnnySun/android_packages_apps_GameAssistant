package com.odin2.gameassistant.touchmapping;

import java.util.Objects;

/** Event-driven connection owner with at most one bounded reconnect task. */
public final class TouchMappingConnectionController {
    public interface Callback {
        void onConnected();

        void onDisconnected();
    }

    public interface Connector {
        boolean bind(Callback callback);

        void unbind();

        /**
         * Whether the component exists at all. A component the package manager
         * has never heard of does not come back from waiting, so the controller
         * stops instead of retrying it forever.
         */
        default boolean isAvailable() {
            return true;
        }
    }

    public interface Cancellable {
        void cancel();
    }

    public interface Scheduler {
        Cancellable schedule(long delayMillis, Runnable action);
    }

    private final Connector connector;
    private final Scheduler scheduler;
    private final ReconnectBackoff backoff;
    private final Callback callback = new Callback() {
        @Override
        public void onConnected() {
            handleConnected();
        }

        @Override
        public void onDisconnected() {
            handleDisconnected();
        }
    };

    private boolean started;
    private boolean binding;
    private boolean connected;
    private Cancellable pendingRetry;

    public TouchMappingConnectionController(
            Connector connector, Scheduler scheduler, ReconnectBackoff backoff) {
        this.connector = Objects.requireNonNull(connector);
        this.scheduler = Objects.requireNonNull(scheduler);
        this.backoff = Objects.requireNonNull(backoff);
    }

    public synchronized void start() {
        if (started) {
            return;
        }
        started = true;
        connectNow();
    }

    public synchronized void stop() {
        if (!started) {
            return;
        }
        started = false;
        boolean hasConnection = binding || connected;
        binding = false;
        connected = false;
        cancelRetry();
        if (hasConnection) {
            connector.unbind();
        }
        backoff.reset();
    }

    public synchronized boolean isConnected() {
        return connected;
    }

    private void connectNow() {
        pendingRetry = null;
        if (!started) {
            return;
        }
        if (!connector.isAvailable()) {
            // This port does not ship the stock TouchMapping app, so the
            // component is absent rather than temporarily unreachable. Backing
            // off to a bind attempt a minute, forever, would never succeed.
            return;
        }
        binding = true;
        if (connector.bind(callback)) {
            return;
        }
        binding = false;
        scheduleRetry();
    }

    private synchronized void handleConnected() {
        if (!started) {
            return;
        }
        binding = false;
        connected = true;
        cancelRetry();
        backoff.reset();
    }

    private synchronized void handleDisconnected() {
        if (!started) {
            return;
        }
        if (!binding && !connected) {
            return;
        }
        binding = false;
        connected = false;
        connector.unbind();
        scheduleRetry();
    }

    private void scheduleRetry() {
        if (pendingRetry != null || !started) {
            return;
        }
        pendingRetry = scheduler.schedule(backoff.takeNextDelayMillis(), this::connectNow);
    }

    private void cancelRetry() {
        if (pendingRetry == null) {
            return;
        }
        pendingRetry.cancel();
        pendingRetry = null;
    }
}
