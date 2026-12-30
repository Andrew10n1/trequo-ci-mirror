package com.pitchcraft.coach;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * The production {@link HttpGet}: plain {@link HttpURLConnection}, no third-party
 * HTTP library, no API key anywhere (OpenLigaDB needs none; keyed sources go
 * through the Coach K proxy pattern and never ship a key in the binary).
 */
public final class UrlConnectionHttpGet implements HttpGet {

    static final int CONNECT_TIMEOUT_MS = 10_000;
    static final int READ_TIMEOUT_MS = 15_000;
    /** Catalogue/fixture JSON is far below this; never read unbounded. */
    static final int MAX_BYTES = 10 * 1024 * 1024;
    static final String USER_AGENT = "Trequo/1.0 (personal study app)";

    private final Map<String, String> extraHeaders;

    public UrlConnectionHttpGet() {
        this(Collections.<String, String>emptyMap());
    }

    /**
     * Extra headers (e.g. an API key). The map is copied; callers keep the key.
     * Never log the headers — a key in a log line is a key in the binary's
     * neighbourhood. Keys belong to the Coach K proxy / user settings.
     */
    public UrlConnectionHttpGet(Map<String, String> extraHeaders) {
        this.extraHeaders = extraHeaders == null
                ? Collections.<String, String>emptyMap()
                : Collections.unmodifiableMap(new HashMap<>(extraHeaders));
    }

    @Override
    public String get(String url) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
        conn.setReadTimeout(READ_TIMEOUT_MS);
        conn.setRequestProperty("Accept", "application/json");
        conn.setRequestProperty("User-Agent", USER_AGENT);
        for (Map.Entry<String, String> h : extraHeaders.entrySet()) {
            conn.setRequestProperty(h.getKey(), h.getValue());
        }
        // Extra headers can carry an API key. HttpURLConnection forwards
        // request properties across redirects, so a redirecting endpoint
        // could send the key to another host; refuse redirects then.
        // Headerless (open catalogue) fetches keep following them.
        if (!extraHeaders.isEmpty()) conn.setInstanceFollowRedirects(false);
        int status = conn.getResponseCode();
        if (status != HttpURLConnection.HTTP_OK) {
            conn.disconnect();
            throw new IOException("HTTP " + status + " for " + url);
        }
        StringBuilder out = new StringBuilder();
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            char[] buf = new char[8192];
            int read;
            while ((read = in.read(buf)) > 0) {
                out.append(buf, 0, read);
                if (out.length() > MAX_BYTES) {
                    throw new IOException("Response exceeds " + MAX_BYTES + " bytes for " + url);
                }
            }
        } finally {
            conn.disconnect();
        }
        return out.toString();
    }
}
