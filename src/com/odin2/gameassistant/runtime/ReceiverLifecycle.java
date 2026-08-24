package com.odin2.gameassistant.runtime;

import java.util.Objects;

/** Owns one dynamic receiver registration and makes start/stop idempotent. */
public final class ReceiverLifecycle {
    public enum Visibility {
        NOT_EXPORTED,
        EXPORTED
    }

    public interface Registrar {
        void register(Visibility visibility);

        void unregister();
    }

    private final Registrar registrar;
    private boolean registered;

    public ReceiverLifecycle(Registrar registrar) {
        this.registrar = Objects.requireNonNull(registrar);
    }

    public synchronized void start(Visibility visibility) {
        Objects.requireNonNull(visibility);
        if (registered) {
            return;
        }
        registrar.register(visibility);
        registered = true;
    }

    public synchronized void stop() {
        if (!registered) {
            return;
        }
        registrar.unregister();
        registered = false;
    }

    public synchronized boolean isRegistered() {
        return registered;
    }
}
