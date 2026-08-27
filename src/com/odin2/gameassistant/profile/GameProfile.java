package com.odin2.gameassistant.profile;

import java.util.Objects;

/**
 * What a particular game should get when it comes to the foreground.
 *
 * <p>{@link #PERFORMANCE_UNSET} is not a mode. It means the game has no
 * opinion, so whatever the daemon is already holding stays. That is a
 * different thing from choosing system-managed, which is an opinion: it says
 * "let the platform decide for this game" and will pull the mode back from
 * whatever the previous game set.
 *
 * <p>Without the distinction, launching a game that was never configured would
 * silently undo the mode chosen for the last one.
 */
public final class GameProfile {
    /** The game has no stored performance preference. */
    public static final int PERFORMANCE_UNSET = -1;

    public static final GameProfile DEFAULT =
            new GameProfile("default", false, PERFORMANCE_UNSET);

    private final String id;
    private final boolean touchMappingEnabled;
    private final int performanceServiceValue;

    public GameProfile(String id, boolean touchMappingEnabled, int performanceServiceValue) {
        this.id = Objects.requireNonNull(id, "id");
        this.touchMappingEnabled = touchMappingEnabled;
        this.performanceServiceValue = performanceServiceValue;
    }

    public String id() {
        return id;
    }

    public boolean touchMappingEnabled() {
        return touchMappingEnabled;
    }

    /** The mode to apply, or {@link #PERFORMANCE_UNSET} to leave it alone. */
    public int performanceServiceValue() {
        return performanceServiceValue;
    }

    public boolean hasPerformancePreference() {
        return performanceServiceValue != PERFORMANCE_UNSET;
    }

    public GameProfile withPerformanceServiceValue(int value) {
        return new GameProfile(id, touchMappingEnabled, value);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof GameProfile)) {
            return false;
        }
        GameProfile that = (GameProfile) other;
        return touchMappingEnabled == that.touchMappingEnabled
                && performanceServiceValue == that.performanceServiceValue
                && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, touchMappingEnabled, performanceServiceValue);
    }

    @Override
    public String toString() {
        return "GameProfile{" + id + ", touchMapping=" + touchMappingEnabled
                + ", performance=" + performanceServiceValue + "}";
    }
}
