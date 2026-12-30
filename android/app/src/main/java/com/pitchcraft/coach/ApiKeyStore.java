package com.pitchcraft.coach;

/**
 * Per-user API keys for the keyed search APIs (match search-and-import, 5 Dec 2026; see
 * docs/match-search/search-design-2026-12-05.md and RECORD-2026-12-05.md §7).
 *
 * <p>API keys NEVER ship in the app binary and are NEVER logged, never put in a test
 * fixture, and never sent anywhere except the provider's own endpoint (or the search
 * proxy, {@code api/match-search-proxy.js}, which holds the project key server-side the
 * way {@code api/tutor.js} holds the Coach K key). Keys live in
 * {@link SecureSecretStore} (AES-GCM/AndroidKeyStore, its own prefs file excluded
 * from Auto Backup and device transfer), never in the general {@code pitchcraft}
 * preferences that backup export and cloud sync snapshot (audit C-01). A legacy
 * plaintext {@code search.api_key.*} value found in the general store is migrated
 * into the secret store and removed on first read. An empty key
 * means "not configured": the search step that needs it is disabled with a plain-words
 * explanation, and the proxy path (when configured) is offered instead.
 *
 * <p>Keys handled here:
 * <ul>
 *   <li>API-Football — {@code x-apisports-key}, free tier 100 requests/day.</li>
 *   <li>football-data.org — {@code X-Auth-Token}, free forever, 10 calls/minute.</li>
 *   <li>YouTube Data API v3 — 10,000 quota units/day; search.list costs 100 units.</li>
 * </ul>
 *
 * <p>Pure Java on purpose: no Android classes, covered by a plain JUnit test with no
 * Robolectric runner.
 */
final class ApiKeyStore {
    static final String KEY_API_FOOTBALL = "search.api_key.api_football";
    static final String KEY_FOOTBALL_DATA = "search.api_key.football_data";
    static final String KEY_YOUTUBE = "search.api_key.youtube";
    /** The proxy URL (e.g. the deployed api/match-search-proxy.js), "" when unset. */
    static final String KEY_PROXY_URL = "search.proxy_url";
    /** Quota spend the app has made through the proxy today, as units (YouTube only). */
    static final String KEY_PROXY_UNITS_TODAY = "search.proxy_units_today";
    static final String KEY_PROXY_UNITS_DATE = "search.proxy_units_date";

    /** Encrypted secret storage (SecureSecretStore in the app, a fake in tests). */
    interface SecretBox {
        String get(String name) throws Exception;
        void put(String name, String value) throws Exception;
        /** Real removal (R-01): default clears; SecureSecretStore removes
            the entry so no empty tombstone remains in the secrets file. */
        default void remove(String name) throws Exception { put(name, ""); }
    }

    private static final String SECRET_API_FOOTBALL = "search.api_football";
    private static final String SECRET_FOOTBALL_DATA = "search.football_data";
    private static final String SECRET_YOUTUBE = "search.youtube";
    private static final String SECRET_PROXY_TOKEN = "search.proxy_token";

    private final KeyValueStore store;
    private final SecretBox secrets;

    ApiKeyStore(KeyValueStore store) {
        this(store, null);
    }

    ApiKeyStore(KeyValueStore store, SecretBox secrets) {
        this.store = store;
        this.secrets = secrets;
    }

    private String getKey(String legacyKey, String secretName) {
        if (secrets != null) {
            try {
                String v = secrets.get(secretName);
                if (v != null && !v.trim().isEmpty()) return v.trim();
            } catch (Exception ignored) {
                // Fall through to the legacy copy: a keystore failure must
                // not silently lose a configured key.
            }
        }
        String legacy = store.get(legacyKey, "");
        if (legacy == null) legacy = "";
        legacy = legacy.trim();
        if (!legacy.isEmpty() && secrets != null) {
            try {
                secrets.put(secretName, legacy);
                store.remove(legacyKey);
            } catch (Exception ignored) {
                // Migration failed; the legacy copy stays and the snapshot
                // exclusion (PitchCraftStore) still keeps it out of backups.
            }
        }
        return legacy;
    }

    private boolean setKey(String legacyKey, String secretName, String key) {
        String value = key == null ? "" : key.trim();
        if (value.isEmpty()) return clearKey(legacyKey, secretName);
        if (secrets != null) {
            try {
                secrets.put(secretName, value);
                store.remove(legacyKey);
                return true;
            } catch (Exception ignored) {
                // Fall back to the legacy slot rather than losing the key;
                // it is excluded from backup export/sync either way.
            }
        }
        store.put(legacyKey, value);
        return true;
    }

    /** Delete a key everywhere it can live (R-01). Fail-closed: if the
        secret store refuses, the legacy slot is still removed and the
        caller is told deletion did not fully succeed. */
    private boolean clearKey(String legacyKey, String secretName) {
        boolean ok = true;
        if (secrets != null) {
            try { secrets.remove(secretName); } catch (Exception ex) { ok = false; }
        }
        store.remove(legacyKey);
        return ok;
    }

    /** Move any legacy plaintext keys into the secret store now (app start),
        so the general prefs file Auto Backup copies no longer contains them. */
    void migrateLegacyKeys() {
        apiFootballKey();
        footballDataKey();
        youtubeKey();
    }

    String apiFootballKey() {
        return getKey(KEY_API_FOOTBALL, SECRET_API_FOOTBALL);
    }

    String footballDataKey() {
        return getKey(KEY_FOOTBALL_DATA, SECRET_FOOTBALL_DATA);
    }

    String youtubeKey() {
        return getKey(KEY_YOUTUBE, SECRET_YOUTUBE);
    }

    String proxyUrl() {
        return store.get(KEY_PROXY_URL, "").trim();
    }

    /** Proxy bearer token (SEARCH_TOKEN on the deployed proxy), secret-stored
        like the provider keys; "" when unset (local/no-token proxy). */
    String proxyToken() {
        return getKey("search.api_key.proxy_token", SECRET_PROXY_TOKEN);
    }

    boolean hasProxyToken() { return !proxyToken().isEmpty(); }

    boolean setProxyToken(String token) {
        return setKey("search.api_key.proxy_token", SECRET_PROXY_TOKEN, token);
    }

    boolean clearProxyToken() {
        return clearKey("search.api_key.proxy_token", SECRET_PROXY_TOKEN);
    }

    /** R-02: a proxy is only usable over HTTPS with a real host and no
        embedded credentials/query/fragment (the bearer must never ride a
        redirect or a plaintext hop; MatchSearchFetcher also refuses). */
    static boolean isValidProxyUrl(String url) {
        if (url == null) return false;
        String u = url.trim();
        if (!u.startsWith("https://") || u.length() <= 8) return false;
        if (u.contains("@") || u.contains("?") || u.contains("#")
                || u.contains(" ") || u.contains("\\")) return false;
        String host = u.substring(8).split("/", 2)[0];
        return host.contains(".") || host.equals("localhost")
                || host.startsWith("localhost:");
    }

    boolean hasValidProxy() { return isValidProxyUrl(proxyUrl()); }

    boolean setApiFootballKey(String key) {
        return setKey(KEY_API_FOOTBALL, SECRET_API_FOOTBALL, key);
    }

    boolean setFootballDataKey(String key) {
        return setKey(KEY_FOOTBALL_DATA, SECRET_FOOTBALL_DATA, key);
    }

    boolean setYoutubeKey(String key) {
        return setKey(KEY_YOUTUBE, SECRET_YOUTUBE, key);
    }

    /** Stores the proxy URL only when empty (clears) or valid HTTPS;
        returns false and stores nothing for a rejected URL. */
    boolean setProxyUrl(String url) {
        String value = url == null ? "" : url.trim();
        if (!value.isEmpty() && !isValidProxyUrl(value)) return false;
        if (value.isEmpty()) store.remove(KEY_PROXY_URL);
        else store.put(KEY_PROXY_URL, value);
        return true;
    }

    boolean clearApiFootballKey() { return clearKey(KEY_API_FOOTBALL, SECRET_API_FOOTBALL); }
    boolean clearFootballDataKey() { return clearKey(KEY_FOOTBALL_DATA, SECRET_FOOTBALL_DATA); }
    boolean clearYoutubeKey() { return clearKey(KEY_YOUTUBE, SECRET_YOUTUBE); }

    boolean hasApiFootballKey() {
        return !apiFootballKey().isEmpty();
    }

    boolean hasFootballDataKey() {
        return !footballDataKey().isEmpty();
    }

    boolean hasYoutubeKey() {
        return !youtubeKey().isEmpty();
    }

    /** True when at least one fixture source can be queried (direct key or proxy). */
    boolean canSearchFixtures() {
        return hasApiFootballKey() || hasFootballDataKey() || hasValidProxy();
    }

    /** True when video search can run (direct key or proxy). */
    boolean canSearchVideo() {
        return hasYoutubeKey() || hasValidProxy();
    }

    /** Plain-words explanation shown when a step is disabled for want of a key. */
    static String missingKeyMessage(String apiName) {
        return "Add your free " + apiName + " key in Settings to search, or set up the "
                + "search proxy. No key is ever shipped with the app.";
    }
}
