package com.pitchcraft.coach;

import com.pitchcraft.coach.hub.HubStorage;

/** Connects the analysis hub's storage to the app's existing preferences store. */
final class HubStorageAdapter implements HubStorage {
    private final KeyValueStore keyValues;

    HubStorageAdapter(KeyValueStore keyValues) {
        this.keyValues = keyValues;
    }

    @Override
    public String get(String key, String fallback) {
        return keyValues.get(key, fallback);
    }

    @Override
    public void put(String key, String value) {
        keyValues.put(key, value);
    }
}
