package com.odin2.gameassistant.profile;

/** Stage 1 default: no legacy database is assumed or migrated. */
public final class EmptyProfileStore implements ProfileStore {
    @Override
    public GameProfile findByPackageName(String packageName) {
        return null;
    }
}
