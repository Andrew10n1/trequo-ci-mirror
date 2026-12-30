package com.pitchcraft.coach;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;

/**
 * Fetches a page from an allowlisted official source and records what it found (AGENTS.md section 3).
 *
 * <p>Every fetch is user-started by the caller, one URL at a time. Each redirect hop is checked against
 * the allowlist, so a redirect cannot leave it. The response is capped in size and must be HTML or plain
 * text. The record stores the URL, the retrieval date, a SHA-256 of the body and the quote checked.
 * Status is {@link #VERIFIED} only when the quote appears verbatim in the page; otherwise
 * {@link #CANDIDATE}. Nothing here sets {@code approved}, which stays an owner instruction.
 */
final class TrustedSourceFetcher {
    static final String VERIFIED = "source-verified";
    static final String CANDIDATE = "candidate";
    static final String REJECTED = "rejected";
    static final String STORE_KEY = "sources.v1";
    static final int MAX_STORED = 200;
    static final int MAX_BYTES = 1_000_000;
    static final int MAX_REDIRECTS = 3;

    private TrustedSourceFetcher() {
    }

    /** One HTTP response, without following redirects. */
    static final class Fetched {
        final int status;
        final String location;
        final String contentType;
        final String body;

        Fetched(int status, String location, String contentType, String body) {
            this.status = status;
            this.location = location == null ? "" : location;
            this.contentType = contentType == null ? "" : contentType;
            this.body = body == null ? "" : body;
        }
    }

    /** The network seam: tests pass fixtures, the app passes {@link UrlTransport}. */
    interface Transport {
        Fetched get(String url) throws IOException;
    }

    /** One fetch: what was asked, what came back, and whether the quote was found. */
    static final class Record {
        final String url;
        final String domain;
        final String date;
        final String sha256;
        final String quote;
        final String status;
        final String error;
        /** The claim this fetch supports, as the caller wrote it. Empty when none. */
        final String claim;

        Record(String url, String domain, String date, String sha256, String quote, String status, String error) {
            this(url, domain, date, sha256, quote, status, error, "");
        }

        Record(String url, String domain, String date, String sha256, String quote, String status, String error,
               String claim) {
            this.claim = claim == null ? "" : claim.trim();
            this.url = url == null ? "" : url;
            this.domain = domain == null ? "" : domain;
            this.date = date == null ? "" : date;
            this.sha256 = sha256 == null ? "" : sha256;
            this.quote = quote == null ? "" : quote;
            this.status = status == null ? REJECTED : status;
            this.error = error == null ? "" : error;
        }

        JSONObject toJson() throws JSONException {
            return new JSONObject().put("url", url).put("domain", domain).put("date", date)
                    .put("sha256", sha256).put("quote", quote).put("status", status).put("error", error).put("claim", claim);
        }

        static Record fromJson(JSONObject o) {
            return new Record(o.optString("url"), o.optString("domain"), o.optString("date"),
                    o.optString("sha256"), o.optString("quote"), o.optString("status", REJECTED),
                    o.optString("error"), o.optString("claim"));
        }
    }

    /**
     * Fetches one URL. A URL not on the allowlist is rejected before any request is made. Returns a
     * record in every case, so the caller can show why a fetch did not verify.
     */
    static Record fetch(TrustedSources list, Transport transport, String url, String quote, String today) {
        return fetch(list, transport, url, quote, today, "");
    }

    /** Same as fetch, recording the claim the page is cited for. */
    static Record fetch(TrustedSources list, Transport transport, String url, String quote, String today, String claim) {
        String domain = list == null ? null : list.matchedDomain(url);
        if (domain == null) return new Record(url, "", today, "", quote, REJECTED,
                "Not on the trusted-source list; not fetched.", claim);
        String current = url.trim();
        try {
            for (int hop = 0; ; hop++) {
                Fetched r = transport.get(current);
                if (r.status >= 300 && r.status < 400 && !r.location.isEmpty()) {
                    if (hop >= MAX_REDIRECTS) return reject(url, domain, today, quote, claim, "Too many redirects.");
                    String next = URI.create(current).resolve(r.location.trim()).toString();
                    if (!list.allows(next)) return reject(url, domain, today, quote, claim,
                            "Redirect left the trusted-source list; not followed.");
                    current = next;
                    continue;
                }
                if (r.status != HttpURLConnection.HTTP_OK) return reject(url, domain, today, quote, claim, "HTTP " + r.status + ".");
                String type = r.contentType.toLowerCase(java.util.Locale.ROOT);
                if (!type.startsWith("text/html") && !type.startsWith("text/plain")) {
                    return reject(url, domain, today, quote, claim, "Not an HTML or text page.");
                }
                if (r.body.length() > MAX_BYTES) return reject(url, domain, today, quote, claim, "Page too large.");
                String text = type.startsWith("text/html") ? SourceText.fromHtml(r.body) : SourceText.collapse(r.body);
                String status = SourceText.containsQuote(text, quote) ? VERIFIED : CANDIDATE;
                return new Record(url, domain, today, sha256(r.body), quote, status,
                        CANDIDATE.equals(status) ? "Quote not found verbatim on the page." : "", claim);
            }
        } catch (IOException | RuntimeException e) {
            return reject(url, domain, today, quote, claim, "Fetch failed: " + e.getClass().getSimpleName() + ".");
        }
    }

    private static Record reject(String url, String domain, String today, String quote, String claim, String why) {
        return new Record(url, domain, today, "", quote, REJECTED, why, claim);
    }

    static String sha256(String body) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(body.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) hex.append(String.format(java.util.Locale.ROOT, "%02x", b));
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            return "";
        }
    }

    /** Saves a record, replacing one with the same URL and quote; keeps the newest {@link #MAX_STORED}. */
    static void save(KeyValueStore kv, Record record) {
        if (kv == null || record == null) return;
        try {
            JSONArray out = new JSONArray();
            for (Record r : load(kv)) {
                if (!(r.url.equals(record.url) && r.quote.equals(record.quote) && r.claim.equals(record.claim))) out.put(r.toJson());
            }
            out.put(record.toJson());
            JSONArray trimmed = new JSONArray();
            int start = Math.max(0, out.length() - MAX_STORED);
            for (int i = start; i < out.length(); i++) trimmed.put(out.get(i));
            kv.put(STORE_KEY, trimmed.toString());
        } catch (JSONException ignored) {
            // nothing saved; the caller shows the fetch result it already has
        }
    }

    /**
     * The newest source-verified record cited for this claim, or null. Only VERIFIED records count:
     * a candidate never supports a claim. Matching is exact on the trimmed claim text.
     */
    static Record verifiedFor(KeyValueStore kv, String claim) {
        if (claim == null || claim.trim().isEmpty()) return null;
        Record found = null;
        for (Record r : load(kv)) {
            if (VERIFIED.equals(r.status) && r.claim.equals(claim.trim())) found = r;
        }
        return found;
    }

    /**
     * The citation line shown under a lesson source note: "Verified on fifa.com, 16 Dec 2026, quote found
     * on the page." Empty when no verified record supports the claim. The claim must match exactly.
     */
    static String citationLine(KeyValueStore kv, String claim) {
        Record r = verifiedFor(kv, claim);
        if (r == null) return "";
        return "Verified on " + r.domain + ", retrieved " + r.date + ", quote found on the page.";
    }

    /** All stored records, oldest first. Unreadable entries are skipped. */
    static List<Record> load(KeyValueStore kv) {
        List<Record> out = new ArrayList<>();
        if (kv == null) return out;
        try {
            JSONArray arr = new JSONArray(kv.get(STORE_KEY, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(Record.fromJson(o));
            }
        } catch (JSONException ignored) {
            // corrupt store: nothing trusted
        }
        return out;
    }

    /** Production transport: HttpURLConnection, no redirect following, size-capped body. */
    static final class UrlTransport implements Transport {
        static final int CONNECT_TIMEOUT_MS = 10_000;
        static final int READ_TIMEOUT_MS = 15_000;

        @Override
        public Fetched get(String url) throws IOException {
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            try {
                conn.setInstanceFollowRedirects(false);
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
                conn.setReadTimeout(READ_TIMEOUT_MS);
                conn.setRequestProperty("Accept", "text/html,text/plain");
                conn.setRequestProperty("User-Agent", UrlConnectionHttpGet.USER_AGENT);
                int status = conn.getResponseCode();
                String location = conn.getHeaderField("Location");
                String type = conn.getContentType();
                String body = "";
                if (status == HttpURLConnection.HTTP_OK) {
                    body = decode(readCapped(conn.getInputStream()), type);
                }
                return new Fetched(status, location, type, body);
            } finally {
                conn.disconnect();
            }
        }

        /**
         * Decodes with the charset the server declares, else the page's own meta charset, else UTF-8.
         * An unknown charset name falls back to UTF-8 rather than failing the fetch.
         */
        static String decode(byte[] bytes, String contentType) {
            String charset = null;
            if (contentType != null) {
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)charset=\\s*\"?([\\w.:-]+)")
                        .matcher(contentType);
                if (m.find()) charset = m.group(1);
            }
            if (charset == null) {
                String head = new String(bytes, 0, Math.min(bytes.length, 4096), StandardCharsets.ISO_8859_1);
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)<meta[^>]*charset\\s*=\\s*\"?([\\w.:-]+)")
                        .matcher(head);
                if (m.find()) charset = m.group(1);
            }
            try {
                return new String(bytes, charset == null ? StandardCharsets.UTF_8 : java.nio.charset.Charset.forName(charset));
            } catch (RuntimeException e) {
                return new String(bytes, StandardCharsets.UTF_8);
            }
        }

        private static byte[] readCapped(InputStream in) throws IOException {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            try (InputStream stream = in) {
                int n;
                while ((n = stream.read(chunk)) > 0) {
                    buf.write(chunk, 0, n);
                    // Over the cap fails outright: a truncated page must never be checked for quotes.
                    if (buf.size() > MAX_BYTES) throw new IOException("Page too large.");
                }
            }
            return buf.toByteArray();
        }
    }
}
