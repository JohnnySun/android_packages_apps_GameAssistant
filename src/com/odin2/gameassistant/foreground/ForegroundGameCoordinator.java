package com.odin2.gameassistant.foreground;

import com.odin2.gameassistant.profile.GameProfile;
import com.odin2.gameassistant.profile.PerGameProfileResolver;
import java.util.Objects;

/** Converts task-stack events into deduplicated active-game/profile updates. */
public final class ForegroundGameCoordinator {
    public interface Listener {
        void onActiveProfileChanged(String packageName, GameProfile profile);
    }

    private final PerGameProfileResolver resolver;
    private final Listener listener;
    private String currentPackage;

    public ForegroundGameCoordinator(PerGameProfileResolver resolver, Listener listener) {
        this.resolver = Objects.requireNonNull(resolver);
        this.listener = Objects.requireNonNull(listener);
    }

    public synchronized void onForegroundPackageChanged(String packageName) {
        String normalized = packageName == null ? "" : packageName;
        if (Objects.equals(currentPackage, normalized)) {
            return;
        }
        currentPackage = normalized;
        listener.onActiveProfileChanged(normalized, resolver.resolve(normalized));
    }
}
