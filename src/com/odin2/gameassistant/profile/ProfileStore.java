package com.odin2.gameassistant.profile;

/** Storage boundary for a future per-game profile implementation. */
public interface ProfileStore {
    GameProfile findByPackageName(String packageName);
}
