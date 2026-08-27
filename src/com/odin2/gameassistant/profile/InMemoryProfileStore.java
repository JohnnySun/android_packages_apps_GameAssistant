package com.odin2.gameassistant.profile;

import java.util.HashMap;
import java.util.Map;

/**
 * A store that forgets when the process does.
 *
 * <p>Exists so the resolver and the runtime can be tested without Android, and
 * so a build with no storage still runs rather than needing a null store.
 */
public final class InMemoryProfileStore implements ProfileStore {
    private final Map<String, GameProfile> profiles = new HashMap<>();

    @Override
    public synchronized GameProfile findByPackageName(String packageName) {
        return packageName == null ? null : profiles.get(packageName);
    }

    @Override
    public synchronized void save(String packageName, GameProfile profile) {
        if (packageName == null || packageName.isBlank() || profile == null) {
            return;
        }
        profiles.put(packageName, profile);
    }
}
