package com.odin2.gameassistant.profile;

import java.util.Objects;

/** Immutable Stage 1 profile identity. Hardware policy is intentionally absent. */
public final class GameProfile {
    public static final GameProfile DEFAULT = new GameProfile("default", false);

    private final String id;
    private final boolean touchMappingEnabled;

    public GameProfile(String id, boolean touchMappingEnabled) {
        this.id = Objects.requireNonNull(id);
        this.touchMappingEnabled = touchMappingEnabled;
    }

    public String id() {
        return id;
    }

    public boolean touchMappingEnabled() {
        return touchMappingEnabled;
    }
}
