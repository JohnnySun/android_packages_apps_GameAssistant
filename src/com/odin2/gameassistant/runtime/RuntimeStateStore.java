package com.odin2.gameassistant.runtime;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Whether the runtime is switched on, remembered across reboots.
 *
 * <p>It used to be a static boolean, which meant the runtime never came back
 * after a reboot and the overlay chord stayed dead until someone found the tile
 * and toggled it twice. A setting the user chose is a setting, not a session.
 *
 * <p>The preferences live in device-protected storage - the app is
 * {@code directBootAware} and defaults there - so the answer is available
 * before the user has unlocked, which is when the boot receiver needs it.
 *
 * <p>The in-memory copy is kept as a cache rather than as the truth. The tile
 * asks on every render and reading a preference each time is wasteful, but the
 * cache is written through on every change so the two cannot disagree.
 */
public final class RuntimeStateStore {
    private static final String PREFERENCES = "gameassistant_runtime";
    private static final String KEY_ENABLED = "enabled";

    private static volatile Boolean cached;

    private RuntimeStateStore() {}

    public static boolean isEnabled(Context context) {
        Boolean known = cached;
        if (known != null) {
            return known;
        }
        boolean stored = preferences(context).getBoolean(KEY_ENABLED, false);
        cached = stored;
        return stored;
    }

    public static void setEnabled(Context context, boolean enabled) {
        cached = enabled;
        // Committed rather than applied: the runtime is stopped right after
        // this on the way down, and a write still in flight when the process
        // goes would lose the choice.
        preferences(context).edit().putBoolean(KEY_ENABLED, enabled).commit();
    }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }
}
