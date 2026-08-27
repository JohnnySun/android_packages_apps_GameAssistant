package com.odin2.gameassistant.platform;

import android.content.Context;
import android.content.SharedPreferences;
import com.odin2.gameassistant.profile.GameProfile;
import com.odin2.gameassistant.profile.ProfileStore;

/**
 * Per-game settings, kept in device-protected preferences.
 *
 * <p>One file, keys namespaced by package name. The stock assistant uses
 * SQLite; see {@link ProfileStore} for why this does not.
 *
 * <p>Device-protected storage because the runtime starts on
 * LOCKED_BOOT_COMPLETED and applies a profile as soon as a game is in the
 * foreground, which can happen before the user has unlocked.
 */
public final class PreferencesProfileStore implements ProfileStore {
    private static final String PREFERENCES = "gameassistant_profiles";
    private static final String TOUCH_MAPPING = ".touch_mapping";
    private static final String PERFORMANCE = ".performance";

    private final Context context;

    public PreferencesProfileStore(Context context) {
        this.context = context.getApplicationContext();
    }

    @Override
    public GameProfile findByPackageName(String packageName) {
        if (packageName == null || packageName.isBlank()) {
            return null;
        }
        SharedPreferences preferences = preferences();
        // Absence of every key means the package was never configured, which is
        // not the same as a package configured to defaults. Returning a profile
        // here would make every game override whatever the last one set.
        if (!preferences.contains(packageName + PERFORMANCE)
                && !preferences.contains(packageName + TOUCH_MAPPING)) {
            return null;
        }
        return new GameProfile(
                packageName,
                preferences.getBoolean(packageName + TOUCH_MAPPING, false),
                preferences.getInt(packageName + PERFORMANCE, GameProfile.PERFORMANCE_UNSET));
    }

    @Override
    public void save(String packageName, GameProfile profile) {
        if (packageName == null || packageName.isBlank() || profile == null) {
            return;
        }
        preferences().edit()
                .putBoolean(packageName + TOUCH_MAPPING, profile.touchMappingEnabled())
                .putInt(packageName + PERFORMANCE, profile.performanceServiceValue())
                .apply();
    }

    private SharedPreferences preferences() {
        return context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }
}
