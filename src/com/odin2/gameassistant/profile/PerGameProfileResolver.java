package com.odin2.gameassistant.profile;

import java.util.Objects;

public final class PerGameProfileResolver {
    private final ProfileStore store;

    public PerGameProfileResolver(ProfileStore store) {
        this.store = Objects.requireNonNull(store);
    }

    public GameProfile resolve(String packageName) {
        if (packageName == null || packageName.isBlank()) {
            return GameProfile.DEFAULT;
        }
        GameProfile stored = store.findByPackageName(packageName);
        return stored == null ? GameProfile.DEFAULT : stored;
    }
}
