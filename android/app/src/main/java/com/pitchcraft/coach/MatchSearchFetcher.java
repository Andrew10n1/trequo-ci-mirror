package com.pitchcraft.coach;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The network half of match search-and-import (5 Dec 2026): plain HTTP fetches and zip
 * extraction for the search activity. No Android classes — it mirrors the timeouts and
 * User-Agent convention of {@link StatsBombRefresh} (30 s, "trequo-...") and the
 * {@link StudyMatchVerification} oEmbed fetch.
 *
 * <p>Rules: every fetch is capped (never read an unbounded body), a non-200 is null, and
 * no exception ever escapes — the caller gets null and shows a plain-words failure line.
 * The 11footy zip is never written to disk and never fully extracted: only the five CSVs
 * the import needs are read out of the stream, each capped, and the rest is skipped.
 * Keys are passed in by the caller (from {@link ApiKeyStore} or the proxy) and are never
 * logged or stored here.
 */
final class MatchSearchFetcher {
    static final int CONNECT_TIMEOUT_MS = 30_000;
    static final int READ_TIMEOUT_MS = 30_000;
    /** Largest JSON body we will read (catalogue / fixture / video responses are small). */
    static final int MAX_JSON_BYTES = 10 * 1024 * 1024;
    /** Largest single CSV we will read out of an 11footy part. */
    static final int MAX_CSV_BYTES = 64 * 1024 * 1024;
    static final String USER_AGENT = "trequo-match-search";

    static final class Conditional {
        String body; String etag = ""; boolean notModified;
    }

    /** Conditional GET with ETag: 304 => notModified (keep cached copy). */
    static Conditional fetchConditional(String url, String etag) {
        Conditional out = new Conditional();
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(CONNECT_TIMEOUT_MS);
            c.setReadTimeout(READ_TIMEOUT_MS);
            c.setRequestProperty("User-Agent", USER_AGENT);
            if (etag != null && !etag.isEmpty()) c.setRequestProperty("If-None-Match", etag);
            int code = c.getResponseCode();
            out.etag = c.getHeaderField("ETag") == null ? "" : c.getHeaderField("ETag");
            if (code == HttpURLConnection.HTTP_NOT_MODIFIED) { out.notModified = true; return out; }
            if (code != HttpURLConnection.HTTP_OK) return out;
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                byte[] chunk = new byte[8192]; int n;
                while ((n = in.read(chunk)) > 0) {
                    buf.write(chunk, 0, n);
                    if (buf.size() > MAX_JSON_BYTES) return new Conditional();
                }
                out.body = buf.toString(StandardCharsets.UTF_8.name());
            }
        } catch (Exception ignored) {
            return new Conditional();
        } finally {
            if (c != null) c.disconnect();
        }
        return out;
    }

    /** CSV file names the 11footy import reads (inside the part zip). */
    static final String[] FOOTY_CSVS = {
            "format_version.csv", "matches.csv", "teams.csv", "players.csv",
            "shots.csv", "match_events.csv"};

    private MatchSearchFetcher() {
    }

    /** GETs a URL as UTF-8 text. Null on any failure (network, non-200, too large). */
    static String fetchText(String url, Map<String, String> headers) {
        byte[] body = fetchBytes(url, headers, MAX_JSON_BYTES);
        return body == null ? null : new String(body, StandardCharsets.UTF_8);
    }

    /** Transient statuses worth one retry; other 4xx will not fix themselves. */
    static boolean isRetryableStatus(int status) {
        return status == 0 || status == 408 || status == 429 || status >= 500;
    }

    /**
     * GETs a URL as bytes, capped, with ONE retry on a transient failure
     * (network error, 408/429/5xx) after a short pause. Null on any failure.
     * Nothing is cached here: callers must not claim a result is cached
     * unless they actually stored it (imported matches are stored; search
     * results and catalogue lists are memory-only).
     */
    static byte[] fetchBytes(String url, Map<String, String> headers, int maxBytes) {
        int[] status = {0};
        byte[] body = fetchBytesOnce(url, headers, maxBytes, status);
        if (body != null || !isRetryableStatus(status[0])) return body;
        try { Thread.sleep(400); } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
        return fetchBytesOnce(url, headers, maxBytes, status);
    }

    private static byte[] fetchBytesOnce(String url, Map<String, String> headers,
                                         int maxBytes, int[] statusOut) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(CONNECT_TIMEOUT_MS);
            c.setReadTimeout(READ_TIMEOUT_MS);
            c.setRequestProperty("User-Agent", USER_AGENT);
            boolean sentHeaders = false;
            if (headers != null) {
                for (Map.Entry<String, String> h : headers.entrySet()) {
                    if (h.getKey() != null && h.getValue() != null) {
                        c.setRequestProperty(h.getKey(), h.getValue());
                        sentHeaders = true;
                    }
                }
            }
            // Headers here can carry a user API key; HttpURLConnection
            // forwards them across redirects to other hosts. A keyed
            // request must not be redirected, and must never ride plain
            // HTTP. Headerless fetches keep following redirects (open
            // catalogues rely on them).
            if (sentHeaders) {
                if (!"https".equalsIgnoreCase(new URL(url).getProtocol())) return null;
                c.setInstanceFollowRedirects(false);
            }
            statusOut[0] = c.getResponseCode();
            if (statusOut[0] != HttpURLConnection.HTTP_OK) return null;
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    if (out.size() > maxBytes) { statusOut[0] = -1; return null; }
                }
                return out.toByteArray();
            }
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /**
     * Downloads an 11footy part zip and extracts only the import CSVs via
     * the shared CappedZip reader (C-18). Empty on any failure/cap trip.
     */
    static Map<String, String> fetchFootyCsvs(String url) {
        HttpURLConnection c = null;
        try {
            c = openGet(url);
            if (c == null || c.getResponseCode() != HttpURLConnection.HTTP_OK) {
                return new LinkedHashMap<>();
            }
            return CappedZip.extract(c.getInputStream(), FOOTY_CSVS,
                    ElevenFooty.MAX_ZIP_BYTES, MAX_CSV_BYTES);
        } catch (Exception e) {
            return new LinkedHashMap<>();
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /**
     * Generic streamed zip-entry fetch (Wyscout matches.zip) via CappedZip
     * (R-03: this sibling previously skipped unwanted entries uncounted,
     * had no entry cap, overwrote duplicates and forced redirects on).
     * No credentials ride this request; redirects are left at the platform
     * default for the public figshare download, HTTPS only.
     */
    static Map<String, String> fetchZipEntries(String url, String[] wantedNames,
            int maxTotalBytes) {
        HttpURLConnection c = null;
        try {
            c = openGet(url);
            if (c == null || c.getResponseCode() != HttpURLConnection.HTTP_OK) {
                return new LinkedHashMap<>();
            }
            return CappedZip.extract(c.getInputStream(), wantedNames,
                    maxTotalBytes, maxTotalBytes);
        } catch (Exception e) {
            return new LinkedHashMap<>();
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** HTTPS-only GET opener for zip downloads; null for non-HTTPS. */
    private static HttpURLConnection openGet(String url) throws Exception {
        java.net.URL u = new URL(url);
        if (!"https".equalsIgnoreCase(u.getProtocol())) return null;
        HttpURLConnection c = (HttpURLConnection) u.openConnection();
        c.setConnectTimeout(CONNECT_TIMEOUT_MS);
        c.setReadTimeout(READ_TIMEOUT_MS);
        c.setRequestProperty("User-Agent", USER_AGENT);
        return c;
    }

    /**
     * POST to the search proxy (R-02). HTTPS only (ApiKeyStore validates
     * too), redirects refused so the Bearer token can never be forwarded
     * to another host, body capped during read. Null on any failure;
     * the token is never logged.
     */
    static String fetchProxy(String proxyUrl, String proxyToken, String jsonBody) {
        if (!ApiKeyStore.isValidProxyUrl(proxyUrl) || jsonBody == null) return null;
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(proxyUrl.trim()).openConnection();
            c.setRequestMethod("POST");
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(CONNECT_TIMEOUT_MS);
            c.setReadTimeout(READ_TIMEOUT_MS);
            c.setDoOutput(true);
            c.setRequestProperty("User-Agent", USER_AGENT);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            if (proxyToken != null && !proxyToken.trim().isEmpty()) {
                c.setRequestProperty("Authorization", "Bearer " + proxyToken.trim());
            }
            byte[] bytes = jsonBody.getBytes(StandardCharsets.UTF_8);
            c.setFixedLengthStreamingMode(bytes.length);
            try (java.io.OutputStream out = c.getOutputStream()) {
                out.write(bytes);
            }
            if (c.getResponseCode() != HttpURLConnection.HTTP_OK) return null;
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                byte[] chunk = new byte[8192];
                int n;
                while ((n = in.read(chunk)) > 0) {
                    buf.write(chunk, 0, n);
                    if (buf.size() > MAX_JSON_BYTES) return null;
                }
                return buf.toString(StandardCharsets.UTF_8.name());
            }
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static boolean wanted(String base) {
        for (String csv : FOOTY_CSVS) if (csv.equals(base)) return true;
        return false;
    }
}
