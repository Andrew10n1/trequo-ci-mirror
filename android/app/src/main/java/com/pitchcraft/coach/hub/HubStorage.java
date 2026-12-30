package com.pitchcraft.coach.hub;

/**
 * Minimal string storage the hub needs. The app wires this to its existing preferences store;
 * tests use a map. Kept separate because the app's own KeyValueStore is package-private.
 */
public interface HubStorage {
    String get(String key, String fallback);

    void put(String key, String value);
}
