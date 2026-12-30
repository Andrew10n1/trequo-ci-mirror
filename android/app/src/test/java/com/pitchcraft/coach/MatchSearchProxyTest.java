package com.pitchcraft.coach;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** R-02 proxy shaping + R-01 deletion + proxy URL validation. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MatchSearchProxyTest {

    @Test
    public void requestsMatchProxyContract() throws Exception {
        org.json.JSONObject fixtures = new org.json.JSONObject(
                MatchSearchProxy.fixturesRequest("football-data.org", null,
                        "2026-12-20", "2026-12-22"));
        assertEquals("fixtures", fixtures.getString("op"));
        assertEquals("2026-12-20", fixtures.getString("dateFrom"));
        org.json.JSONObject yt = new org.json.JSONObject(
                MatchSearchProxy.youtubeSearchRequest("Zamalek highlights", 500));
        assertEquals("youtube-search", yt.getString("op"));
        assertEquals(50, yt.getInt("maxResults"));
    }

    @Test
    public void unwrapDataOnly() {
        assertEquals("{\"matches\":[]}",
                MatchSearchProxy.unwrapData("{\"data\":{\"matches\":[]}}"));
        assertNull(MatchSearchProxy.unwrapData("{\"error\":\"upstream_failed\"}"));
        assertNull(MatchSearchProxy.unwrapData("not json"));
        assertNull(MatchSearchProxy.unwrapData(null));
    }

    @Test
    public void proxyUrlValidation() {
        assertTrue(ApiKeyStore.isValidProxyUrl("https://example.com/api/match-search-proxy"));
        assertFalse(ApiKeyStore.isValidProxyUrl("http://example.com/proxy"));
        assertFalse(ApiKeyStore.isValidProxyUrl("https://user:pw@example.com/proxy"));
        assertFalse(ApiKeyStore.isValidProxyUrl("https://example.com/proxy?token=x"));
        assertFalse(ApiKeyStore.isValidProxyUrl(""));
        assertFalse(ApiKeyStore.isValidProxyUrl(null));
    }

    @Test
    public void clearActuallyDeletes() {
        ApiKeyStoreTest.MapStore kv = new ApiKeyStoreTest.MapStore();
        ApiKeyStoreTest.MapSecrets secrets = new ApiKeyStoreTest.MapSecrets();
        ApiKeyStore keys = new ApiKeyStore(kv, secrets);
        keys.setApiFootballKey("af-key");
        assertTrue(keys.hasApiFootballKey());
        assertTrue(keys.clearApiFootballKey());
        assertFalse(keys.hasApiFootballKey());
        assertFalse(secrets.map.containsKey("search.api_football")
                && !secrets.map.get("search.api_football").isEmpty());
        // Empty set is deletion too, never a stored empty key.
        keys.setYoutubeKey("yt");
        keys.setYoutubeKey("");
        assertFalse(keys.hasYoutubeKey());
        // Invalid proxy URL is rejected, not stored.
        assertFalse(keys.setProxyUrl("http://example.com/proxy"));
        assertEquals("", keys.proxyUrl());
        assertFalse(keys.canSearchFixtures());
    }
}
