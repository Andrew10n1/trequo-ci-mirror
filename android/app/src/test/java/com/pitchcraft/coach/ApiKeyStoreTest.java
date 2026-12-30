package com.pitchcraft.coach;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Per-user API keys: stored trimmed, never assumed, plain-words message when missing. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ApiKeyStoreTest {

    static final class MapStore implements KeyValueStore {
        final Map<String, String> map = new HashMap<>();
        public String get(String key, String fallback) { return map.containsKey(key) ? map.get(key) : fallback; }
        public void put(String key, String value) { map.put(key, value); }
    }

    @Test
    public void emptyByDefault() {
        ApiKeyStore keys = new ApiKeyStore(new MapStore());
        assertFalse(keys.hasApiFootballKey());
        assertFalse(keys.hasFootballDataKey());
        assertFalse(keys.hasYoutubeKey());
        assertFalse(keys.canSearchFixtures());
        assertFalse(keys.canSearchVideo());
        assertEquals("", keys.proxyUrl());
    }

    @Test
    public void setAndGetTrims() {
        MapStore kv = new MapStore();
        ApiKeyStore keys = new ApiKeyStore(kv);
        keys.setApiFootballKey("  af-key  ");
        keys.setFootballDataKey("fd-key");
        keys.setYoutubeKey("yt-key");
        assertEquals("af-key", keys.apiFootballKey());
        assertEquals("fd-key", keys.footballDataKey());
        assertEquals("yt-key", keys.youtubeKey());
        assertTrue(keys.hasApiFootballKey());
        assertTrue(keys.canSearchFixtures());
        assertTrue(keys.canSearchVideo());
        keys.setYoutubeKey(null);
        assertFalse(keys.hasYoutubeKey());
    }

    @Test
    public void proxyAloneEnablesSearch() {
        MapStore kv = new MapStore();
        ApiKeyStore keys = new ApiKeyStore(kv);
        keys.setProxyUrl("https://example.com/api/match-search-proxy");
        assertTrue(keys.canSearchFixtures());
        assertTrue(keys.canSearchVideo());
        assertEquals("https://example.com/api/match-search-proxy", keys.proxyUrl());
    }

    static final class MapSecrets implements ApiKeyStore.SecretBox {
        final Map<String, String> map = new HashMap<>();
        public String get(String name) { return map.containsKey(name) ? map.get(name) : ""; }
        public void put(String name, String value) { map.put(name, value); }
        public void remove(String name) { map.remove(name); }
    }

    @Test
    public void legacyPlaintextKeyMigratesToSecretStore() {
        MapStore kv = new MapStore();
        kv.put(ApiKeyStore.KEY_API_FOOTBALL, "legacy-key");
        MapSecrets secrets = new MapSecrets();
        ApiKeyStore keys = new ApiKeyStore(kv, secrets);
        assertEquals("legacy-key", keys.apiFootballKey());
        assertEquals("legacy-key", secrets.map.get("search.api_football"));
        assertEquals("legacy plaintext removed", "",
                kv.get(ApiKeyStore.KEY_API_FOOTBALL, ""));
        // New writes go to the secret store only.
        keys.setYoutubeKey("yt-secret");
        assertEquals("yt-secret", secrets.map.get("search.youtube"));
        assertEquals("", kv.get(ApiKeyStore.KEY_YOUTUBE, ""));
        assertEquals("yt-secret", keys.youtubeKey());
    }

    @Test
    public void apiKeysExcludedFromBackupSnapshot() {
        // Audit C-01: defence in depth even before migration runs.
        assertTrue(PitchCraftStore.isExcludedFromBackup("search.api_key.api_football"));
        assertTrue(PitchCraftStore.isExcludedFromBackup("search.api_key.youtube"));
        assertFalse(PitchCraftStore.isExcludedFromBackup("search.history"));
        assertFalse(PitchCraftStore.isExcludedFromBackup("session.blocks"));
    }

    @Test
    public void missingKeyMessageNamesTheApi() {
        String msg = ApiKeyStore.missingKeyMessage("YouTube Data API");
        assertTrue(msg.contains("YouTube Data API"));
        assertTrue(msg.contains("Settings"));
        assertTrue(msg.contains("ever shipped"));
    }
}
