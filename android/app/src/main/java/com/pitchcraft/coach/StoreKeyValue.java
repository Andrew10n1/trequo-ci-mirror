package com.pitchcraft.coach;

/** Adapts PitchCraftStore (SharedPreferences) to KeyValueStore. */
final class StoreKeyValue implements KeyValueStore {
    private final PitchCraftStore store;

    StoreKeyValue(PitchCraftStore store) {
        this.store = store;
    }

    @Override
    public String get(String key, String fallback) {
        return store.get(key, fallback);
    }

    @Override
    public void put(String key, String value) {
        store.put(key, value);
    }

    @Override
    public void remove(String key) {
        store.remove(key);
    }

    @Override
    public java.util.Set<String> keys() {
        return store.keys();
    }

    /** Typed read, not a String parse: mastery and practice are stored as ints, and get() on an
        int-typed key would throw and delete it (see KeyValueStore). */
    @Override
    public int getInt(String key, int fallback) {
        return store.getInt(key, fallback);
    }

    /** Typed write, matching what LearnHub stores for practice.<id> (putInt). */
    @Override
    public void putInt(String key, int value) {
        store.putInt(key, value);
    }
}
