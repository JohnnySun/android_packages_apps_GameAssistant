package com.odin2.gameassistant.profile;

/**
 * Where per-game settings live.
 *
 * <p>The stock assistant keeps these in SQLite with a row per package. This
 * port does not, and the reason is worth stating: the data is a handful of
 * enum values per package with no queries, no ordering and no relations, so
 * SQLite would be copying stock's implementation rather than its behaviour.
 * What was worth copying is the shape - keyed by package name, one set of
 * settings each - and that survives either way.
 */
public interface ProfileStore {
    /** The stored profile, or null when this package has never been configured. */
    GameProfile findByPackageName(String packageName);

    /** Remembers a profile for this package. */
    void save(String packageName, GameProfile profile);
}
