package com.odin2.gameassistant.runtime;

public final class RuntimeStateStore {
    private static volatile boolean enabled;

    private RuntimeStateStore() {}

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setEnabled(boolean newEnabled) {
        enabled = newEnabled;
    }
}
