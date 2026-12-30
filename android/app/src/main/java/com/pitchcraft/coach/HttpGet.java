package com.pitchcraft.coach;

import java.io.IOException;

/**
 * One HTTP GET, injectable so every client in this feature can be unit-tested
 * against canned responses without any network. Production passes
 * {@link UrlConnectionHttpGet}; tests pass a lambda returning a fixture string.
 *
 * Implementations must throw {@link IOException} on any non-200 status or
 * transport failure — callers treat that as "fetch failed, fall back to cache".
 */
public interface HttpGet {
    String get(String url) throws IOException;

    /**
     * Bridges the framework's {@link StatsBombRefresh.Fetcher} (which returns null on
     * failure) to this interface (which throws {@link IOException} on failure), so the
     * fixture/video clients can run on the same fetch abstraction the core lane uses.
     * Integration seam, 5 Dec 2026: the two fetch types are one seam now, not two.
     */
    static HttpGet fromFetcher(final StatsBombRefresh.Fetcher fetcher) {
        if (fetcher == null) throw new IllegalArgumentException("fetcher must not be null");
        return new HttpGet() {
            @Override
            public String get(String url) throws IOException {
                String body;
                try {
                    body = fetcher.fetch(url);
                } catch (Exception e) {
                    throw new IOException("Fetch failed: " + url, e);
                }
                if (body == null) throw new IOException("Fetch failed (null body): " + url);
                return body;
            }
        };
    }
}
