package com.pitchcraft.coach;

/** Minimal string store so the decision and review engines run on a plain JVM (Nov 25 2026, Instinct). */
interface KeyValueStore {
    String get(String key, String fallback);

    void put(String key, String value);

    /** Remove a key. Default clears the value so map-backed test doubles keep
        working; StoreKeyValue overrides with a real SharedPreferences remove
        (a cleared-but-present key would still ride in a backup snapshot). */
    default void remove(String key) {
        put(key, "");
    }

    /** Stored key names; empty for map doubles that do not track them. */
    default java.util.Set<String> keys() {
        return java.util.Collections.emptySet();
    }

    /** Typed int read. The default parses the stored string, so map-backed test doubles keep
        working; StoreKeyValue overrides it with the typed SharedPreferences read. Callers must
        use this for int-typed keys (mastery, practice): reading them through get() asks
        SharedPreferences for a String, which throws ClassCastException and — via the store's
        drop() defence — DELETES the key. That is how every Home/Learn render used to wipe the
        learner's stored mastery and practice (Dec 2026, lane 5 deepening). */
    default int getInt(String key, int fallback) {
        try {
            return Integer.parseInt(get(key, String.valueOf(fallback)).trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    /** Typed int write, mirroring getInt: the default stores the decimal string, so map-backed
        test doubles keep working; StoreKeyValue overrides it with the typed
        SharedPreferences write, matching what LearnHub stores for practice.<id>. */
    default void putInt(String key, int value) {
        put(key, String.valueOf(value));
    }
}
